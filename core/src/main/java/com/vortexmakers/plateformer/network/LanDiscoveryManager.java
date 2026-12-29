package com.vortexmakers.plateformer.network;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * LANDISCOVERYMANAGER - Auto-découverte UDP des salons multijoueurs LAN en 1 clic.
 * - Côté Hôte : répond aux requêtes de découverte avec le pseudo de l'hôte, le niveau choisi, le nombre de joueurs et les ports.
 * - Côté Client : diffuse sur 255.255.255.255, 127.0.0.1 et chaque adresse de broadcast des interfaces locales actives
 *   (contourne les adaptateurs virtuels Windows WSL/VirtualBox) et maintient la liste vivante des salons ouverts.
 */
public class LanDiscoveryManager {

    public static final int BASE_DISCOVERY_PORT = 54778;
    public static final int PORT_RANGE = 3; // 54778..54780 (permet même de tester 2-3 fenêtres sur le même PC)
    private static final String PROBE_MAGIC = "KV_DISCOVER_V1";
    private static final String REPLY_PREFIX = "KV_ROOM|";
    private static final long ROOM_EXPIRY_MS = 4200L;

    public interface HostInfoProvider {
        boolean isLobbyOpenForDiscovery();
        String getHostPseudo();
        String getLevelId();
        String getLevelDisplayName();
        int getConnectedPlayerCount();
        int getMaxPlayers();
        int getTcpPort();
        int getUdpPort();
    }

    public static class DiscoveredRoom {
        public final String key;
        public final String hostAddress;
        public String hostPseudo;
        public String levelId;
        public String levelDisplayName;
        public int playerCount;
        public int maxPlayers;
        public int tcpPort;
        public int udpPort;
        public long lastSeenMs;

        public DiscoveredRoom(String key, String hostAddress, String hostPseudo,
                              String levelId, String levelDisplayName,
                              int playerCount, int maxPlayers, int tcpPort, int udpPort) {
            this.key = key;
            this.hostAddress = hostAddress;
            this.hostPseudo = hostPseudo;
            this.levelId = levelId;
            this.levelDisplayName = levelDisplayName;
            this.playerCount = playerCount;
            this.maxPlayers = maxPlayers;
            this.tcpPort = tcpPort;
            this.udpPort = udpPort;
            this.lastSeenMs = System.currentTimeMillis();
        }
    }

    private static LanDiscoveryManager instance;

    public static synchronized LanDiscoveryManager getInstance() {
        if (instance == null) {
            instance = new LanDiscoveryManager();
        }
        return instance;
    }

    // État répondeur Hôte
    private volatile boolean responderRunning = false;
    private DatagramSocket responderSocket;
    private Thread responderThread;

    // État scanner Client
    private volatile boolean scannerRunning = false;
    private DatagramSocket scannerSocket;
    private Thread scannerListenThread;
    private Thread scannerBroadcastThread;
    private final Map<String, DiscoveredRoom> discoveredRooms = new ConcurrentHashMap<>();
    private final AtomicInteger revision = new AtomicInteger(1);

    private LanDiscoveryManager() {}

    // ============================================================
    // RÉPONDEUR CÔTÉ HÔTE
    // ============================================================

    public synchronized void startHostResponder(final HostInfoProvider provider) {
        stopHostResponder();
        if (provider == null) return;

        DatagramSocket bound = null;
        for (int offset = 0; offset < PORT_RANGE; offset++) {
            try {
                DatagramSocket candidate = new DatagramSocket(null);
                candidate.setReuseAddress(false);
                candidate.bind(new InetSocketAddress(BASE_DISCOVERY_PORT + offset));
                bound = candidate;
                break;
            } catch (Exception ignored) {}
        }

        if (bound == null) {
            System.err.println("[LAN Discovery] Aucun port UDP libre pour le répondeur hôte.");
            return;
        }

        this.responderSocket = bound;
        this.responderRunning = true;

        this.responderThread = new Thread(() -> {
            byte[] buf = new byte[512];
            while (responderRunning && responderSocket != null && !responderSocket.isClosed()) {
                try {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    responderSocket.receive(packet);
                    String req = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8).trim();
                    if (!PROBE_MAGIC.equals(req)) continue;
                    if (!provider.isLobbyOpenForDiscovery()) continue;

                    String pseudo = sanitizeField(provider.getHostPseudo(), "Hote");
                    String lvlId = sanitizeField(provider.getLevelId(), "1-1");
                    String lvlName = sanitizeField(provider.getLevelDisplayName(), "Monde 1-1");

                    String payload = REPLY_PREFIX
                        + pseudo + "|"
                        + lvlId + "|"
                        + lvlName + "|"
                        + Math.max(1, provider.getConnectedPlayerCount()) + "|"
                        + Math.max(2, provider.getMaxPlayers()) + "|"
                        + provider.getTcpPort() + "|"
                        + provider.getUdpPort();

                    byte[] replyBytes = payload.getBytes(StandardCharsets.UTF_8);
                    DatagramPacket reply = new DatagramPacket(
                        replyBytes, replyBytes.length, packet.getAddress(), packet.getPort()
                    );
                    responderSocket.send(reply);
                } catch (Exception e) {
                    if (responderRunning) {
                        // Ignorer les fermetures transitoires
                    }
                }
            }
        }, "KV-LAN-HostResponder");
        this.responderThread.setDaemon(true);
        this.responderThread.start();
    }

    public synchronized void stopHostResponder() {
        responderRunning = false;
        if (responderSocket != null) {
            try { responderSocket.close(); } catch (Exception ignored) {}
            responderSocket = null;
        }
        responderThread = null;
    }

    // ============================================================
    // SCANNER CÔTÉ CLIENT (LOBBYSCREEN)
    // ============================================================

    public synchronized void startClientScanning() {
        if (scannerRunning) return;
        discoveredRooms.clear();
        revision.incrementAndGet();

        try {
            scannerSocket = new DatagramSocket();
            scannerSocket.setBroadcast(true);
            scannerSocket.setSoTimeout(600);
        } catch (Exception e) {
            System.err.println("[LAN Discovery] Impossible d'ouvrir le socket scanner : " + e.getMessage());
            return;
        }

        scannerRunning = true;

        scannerListenThread = new Thread(() -> {
            byte[] buf = new byte[512];
            while (scannerRunning && scannerSocket != null && !scannerSocket.isClosed()) {
                try {
                    DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                    scannerSocket.receive(pkt);
                    String msg = new String(pkt.getData(), pkt.getOffset(), pkt.getLength(), StandardCharsets.UTF_8).trim();
                    if (msg.startsWith(REPLY_PREFIX)) {
                        parseRoomReply(pkt.getAddress().getHostAddress(), msg);
                    }
                } catch (SocketTimeoutException timeout) {
                    pruneExpiredRooms();
                } catch (Exception ignored) {}
            }
        }, "KV-LAN-ScannerListen");
        scannerListenThread.setDaemon(true);
        scannerListenThread.start();

        scannerBroadcastThread = new Thread(() -> {
            while (scannerRunning && scannerSocket != null && !scannerSocket.isClosed()) {
                sendDiscoveryProbes();
                pruneExpiredRooms();
                try {
                    Thread.sleep(1300L);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }, "KV-LAN-ScannerBroadcast");
        scannerBroadcastThread.setDaemon(true);
        scannerBroadcastThread.start();
    }

    public synchronized void stopClientScanning() {
        scannerRunning = false;
        if (scannerSocket != null) {
            try { scannerSocket.close(); } catch (Exception ignored) {}
            scannerSocket = null;
        }
        scannerListenThread = null;
        scannerBroadcastThread = null;
        discoveredRooms.clear();
        revision.incrementAndGet();
    }

    public void sendImmediateProbe() {
        if (!scannerRunning) return;
        new Thread(this::sendDiscoveryProbes, "KV-LAN-InstantProbe").start();
    }

    private void sendDiscoveryProbes() {
        DatagramSocket sock = this.scannerSocket;
        if (sock == null || sock.isClosed()) return;

        byte[] probeBytes = PROBE_MAGIC.getBytes(StandardCharsets.UTF_8);
        Set<InetAddress> targets = collectBroadcastTargets();

        for (InetAddress addr : targets) {
            for (int offset = 0; offset < PORT_RANGE; offset++) {
                try {
                    DatagramPacket pkt = new DatagramPacket(
                        probeBytes, probeBytes.length, addr, BASE_DISCOVERY_PORT + offset
                    );
                    sock.send(pkt);
                } catch (Exception ignored) {}
            }
        }
    }

    private Set<InetAddress> collectBroadcastTargets() {
        Set<InetAddress> targets = new LinkedHashSet<>();
        try { targets.add(InetAddress.getByName("127.0.0.1")); } catch (Exception ignored) {}
        try { targets.add(InetAddress.getByName("255.255.255.255")); } catch (Exception ignored) {}

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress bcast = ia.getBroadcast();
                    if (bcast != null) {
                        targets.add(bcast);
                    }
                }
            }
        } catch (Exception ignored) {}
        return targets;
    }

    private void parseRoomReply(String senderIp, String raw) {
        try {
            String body = raw.substring(REPLY_PREFIX.length());
            String[] parts = body.split("\\|");
            if (parts.length < 7) return;

            String hostPseudo = parts[0];
            String levelId = parts[1];
            String levelName = parts[2];
            int pCount = Integer.parseInt(parts[3]);
            int maxP = Integer.parseInt(parts[4]);
            int tcpPort = Integer.parseInt(parts[5]);
            int udpPort = Integer.parseInt(parts[6]);

            String key = senderIp + ":" + tcpPort;
            DiscoveredRoom existing = discoveredRooms.get(key);
            boolean changed = false;

            if (existing == null) {
                discoveredRooms.put(key, new DiscoveredRoom(
                    key, senderIp, hostPseudo, levelId, levelName, pCount, maxP, tcpPort, udpPort
                ));
                changed = true;
            } else {
                if (!Objects.equals(existing.hostPseudo, hostPseudo)
                        || !Objects.equals(existing.levelId, levelId)
                        || existing.playerCount != pCount
                        || existing.tcpPort != tcpPort) {
                    changed = true;
                }
                existing.hostPseudo = hostPseudo;
                existing.levelId = levelId;
                existing.levelDisplayName = levelName;
                existing.playerCount = pCount;
                existing.maxPlayers = maxP;
                existing.tcpPort = tcpPort;
                existing.udpPort = udpPort;
                existing.lastSeenMs = System.currentTimeMillis();
            }

            if (changed) {
                revision.incrementAndGet();
            }
        } catch (Exception ignored) {}
    }

    private void pruneExpiredRooms() {
        long now = System.currentTimeMillis();
        boolean removed = false;
        Iterator<Map.Entry<String, DiscoveredRoom>> it = discoveredRooms.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().lastSeenMs > ROOM_EXPIRY_MS) {
                it.remove();
                removed = true;
            }
        }
        if (removed) {
            revision.incrementAndGet();
        }
    }

    public int getRevision() {
        return revision.get();
    }

    public List<DiscoveredRoom> getDiscoveredRooms() {
        List<DiscoveredRoom> list = new ArrayList<>(discoveredRooms.values());
        list.sort(Comparator.comparing(r -> r.hostPseudo != null ? r.hostPseudo : ""));
        return list;
    }

    private static String sanitizeField(String val, String fallback) {
        if (val == null || val.trim().isEmpty()) return fallback;
        return val.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
    }
}
