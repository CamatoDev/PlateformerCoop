package com.vortexmakers.plateformer.network;

import com.badlogic.gdx.math.Rectangle;
import com.esotericsoftware.kryonet.Client;
import com.esotericsoftware.kryonet.Connection;
import com.esotericsoftware.kryonet.Listener;
import com.esotericsoftware.kryonet.Server;
import com.vortexmakers.plateformer.entities.CheckpointFlag;
import com.vortexmakers.plateformer.entities.Collectible;
import com.vortexmakers.plateformer.entities.FinishFlag;
import com.vortexmakers.plateformer.entities.GemPickup;
import com.vortexmakers.plateformer.entities.HeartPickup;
import com.vortexmakers.plateformer.entities.Spike;
import com.vortexmakers.plateformer.entities.SpringPad;
import com.vortexmakers.plateformer.levels.BiomeTheme;
import com.vortexmakers.plateformer.levels.LevelDefinition;
import com.vortexmakers.plateformer.levels.LevelManager;
import com.vortexmakers.plateformer.levels.ProgressionManager;
import com.vortexmakers.plateformer.network.listeners.NetworkListener;
import com.vortexmakers.plateformer.network.messages.*;
import com.vortexmakers.plateformer.utils.Constants;
import com.vortexmakers.plateformer.utils.PlayerProfileManager;

import java.io.IOException;
import java.util.*;

/**
 * NETWORKMANAGER - Gestionnaire réseau principal (Architecture Server-Authoritative).
 * Gère les niveaux JSON (P5), les Slimes (P4), les vies/KO/réanimation coop,
 * les plateformes mobiles, ressorts et checkpoints (P6).
 */
public class NetworkManager {
    private static NetworkManager instance;

    private static final int TCP_PORT = 54555;
    private static final int UDP_PORT = 54777;

    // Buffers KryoNet augmentés pour transporter confortablement les états de niveaux JSON riches
    private static final int WRITE_BUFFER_SIZE = 32768;
    private static final int OBJECT_BUFFER_SIZE = 32768;

    private Server server;
    private Client client;

    private boolean isHost = false;
    private boolean isConnected = false;
    private boolean soloMode = false;
    private int activeTcpPort = TCP_PORT;
    private int activeUdpPort = UDP_PORT;
    private NetworkListener networkListener;

    private int localPlayerId = -1;
    private String localPlayerName = "Explorateur";
    private String localPlayerCharacter = "beige";

    // NIVEAU ACTIF (SERVEUR & CLIENT)
    private String currentLevelId = "1-1";
    private String currentLevelDisplayName = "Monde 1-1 : Sentier d'Emeraude";
    private BiomeTheme currentBiomeTheme = BiomeTheme.GRASS;
    private int currentWorldWidth = Constants.WORLD_WIDTH;
    private float currentTargetTime = 75f;
    private float currentSpawnX = 60f;
    private float currentSpawnY = 110f;

    // ÉTAT SERVEUR AUTORITAIRE
    private final Map<Integer, ServerPlayer> serverPlayers = new HashMap<>();
    private final List<CollectibleStateMessage.CollectibleData> serverCollectibles = new ArrayList<>();
    private final List<PlatformStateMessage.PlatformData> serverPlatforms = new ArrayList<>();
    private final List<SpikeStateMessage.SpikeData> serverSpikes = new ArrayList<>();
    private final List<ServerEnemy> serverEnemies = new ArrayList<>();
    private final List<ServerMovingPlatform> serverMovingPlatforms = new ArrayList<>();
    private final List<LevelObjectsStateMessage.SpringData> serverSprings = new ArrayList<>();
    private final List<LevelObjectsStateMessage.CheckpointData> serverCheckpoints = new ArrayList<>();
    private final List<LevelObjectsStateMessage.HeartData> serverHearts = new ArrayList<>();
    private final List<LevelObjectsStateMessage.GemData> serverGems = new ArrayList<>();

    private float serverUpdateTimer = 0f;
    private int serverTickCounter = 0;

    private final Map<Integer, GameStateMessage.PlayerData> connectedPlayers = new HashMap<>();
    private final Map<Integer, Integer> lastReceivedSequence = new HashMap<>();
    private final Map<Integer, String> playerCharacters = new HashMap<>();
    private final Map<Integer, String> playerNames = new HashMap<>();
    private final Map<Integer, Boolean> playerReadyStates = new HashMap<>();

    // Timer & Fin de manche
    private float serverGameTimer = 0f;
    private float serverTimeLimit = 180f;
    private boolean serverTimerStarted = false;
    private boolean serverRoundEnded = false;

    // Drapeau de fin
    private float finishFlagX = 4760f;
    private float finishFlagY = 32f;
    private final Set<Integer> playersWhoFinished = new HashSet<>();

    // CACHE CÔTÉ CLIENT (pour initialisation instantanée de GameScreen)
    private GameStartMessage cachedGameStart;
    private PlatformStateMessage cachedPlatformState;
    private SpikeStateMessage cachedSpikeState;
    private CollectibleStateMessage cachedCollectibleState;
    private FinishFlagStateMessage cachedFinishFlagState;
    private EnemyStateMessage cachedEnemyState;
    private MovingPlatformStateMessage cachedMovingPlatformState;
    private LevelObjectsStateMessage cachedLevelObjectsState;
    private final Map<Integer, PlayerJoinMessage> cachedRemotePlayerJoins = new HashMap<>();

    private NetworkManager() {
        System.out.println("NetworkManager créé (Singleton)");
    }

    public static NetworkManager getInstance() {
        if (instance == null) {
            instance = new NetworkManager();
        }
        return instance;
    }

    public static void resetInstance() {
        if (instance != null) {
            instance.disconnect();
            instance = null;
        }
    }

    public void setLocalCharacter(String characterType) {
        this.localPlayerCharacter = characterType != null ? characterType : "beige";
    }

    public String getLocalCharacter() {
        return localPlayerCharacter;
    }

    public String getCurrentLevelId() {
        return currentLevelId;
    }

    public String getCurrentLevelDisplayName() {
        return currentLevelDisplayName;
    }

    public BiomeTheme getCurrentBiomeTheme() {
        return currentBiomeTheme;
    }

    public int getCurrentWorldWidth() {
        return currentWorldWidth;
    }

    public float getCurrentTargetTime() {
        return currentTargetTime;
    }

    public float getServerGameTimer() {
        return serverGameTimer;
    }

    public boolean isSoloMode() {
        return soloMode;
    }

    public void setSoloMode(boolean solo) {
        this.soloMode = solo;
    }

    public void setSelectedLevelId(String levelId) {
        if (levelId != null && !levelId.isEmpty()) {
            this.currentLevelId = levelId;
            if (isHost && server != null && !serverTimerStarted) {
                loadLevelOnServer(levelId);
                sendLobbyStateToAll();
            }
        }
    }

    public String getLocalPlayerName() {
        return localPlayerName;
    }

    public String getPlayerName(int playerId) {
        if (playerId == localPlayerId) return localPlayerName;
        return playerNames.getOrDefault(playerId, "Joueur " + playerId);
    }

    public void sendPlayerName(String name) {
        String clean = PlayerProfileManager.sanitizePseudo(name);
        this.localPlayerName = clean;
        if (localPlayerId != -1) {
            playerNames.put(localPlayerId, clean);
        }
        if (client != null && client.isConnected() && localPlayerId != -1) {
            client.sendTCP(new PlayerNameMessage(localPlayerId, clean));
        }
    }

    public void sendReadyState(boolean isReady) {
        if (client != null && client.isConnected()) {
            PlayerReadyMessage msg = new PlayerReadyMessage(localPlayerId, isReady);
            client.sendTCP(msg);
        }
    }

    private boolean areAllPlayersReady() {
        if (playerReadyStates.isEmpty()) return false;
        if (playerReadyStates.size() < connectedPlayers.size()) return false;
        for (boolean ready : playerReadyStates.values()) {
            if (!ready) return false;
        }
        return true;
    }

    private void handlePlayerReady(PlayerReadyMessage message) {
        playerReadyStates.put(message.playerId, message.isReady);
        sendLobbyStateToAll();

        if (areAllPlayersReady() && ProgressionManager.getInstance().isLevelUnlocked(currentLevelId)) {
            System.out.println("[SERVEUR] Tous les joueurs sont prêts ! Lancement du niveau " + currentLevelId);
            sendGameStartToAll();
        }
    }

    // ============================================================
    // CHARGEMENT D'UN NIVEAU DEPUIS LEVELMANAGER (P5)
    // ============================================================

    private void loadLevelOnServer(String levelId) {
        LevelDefinition def = LevelManager.getInstance().getLevel(levelId);
        this.currentLevelId = def.id;
        this.currentLevelDisplayName = def.displayName;
        this.currentBiomeTheme = def.getBiomeTheme();
        this.currentWorldWidth = def.worldWidth;
        this.serverTimeLimit = def.timeLimit;
        this.currentTargetTime = def.targetTime;
        this.currentSpawnX = def.spawnX;
        this.currentSpawnY = def.spawnY;
        this.finishFlagX = def.finishFlagX;
        this.finishFlagY = def.finishFlagY;

        serverPlatforms.clear();
        for (LevelDefinition.PlatformDef p : def.platforms) {
            serverPlatforms.add(new PlatformStateMessage.PlatformData(p.x, p.y, p.width, p.height, p.type));
        }

        serverMovingPlatforms.clear();
        int mpId = 0;
        for (LevelDefinition.MovingPlatformDef mp : def.movingPlatforms) {
            serverMovingPlatforms.add(new ServerMovingPlatform(
                mpId++, mp.startX, mp.startY, mp.endX, mp.endY, mp.width, mp.height, mp.speed
            ));
        }

        serverSpikes.clear();
        for (LevelDefinition.PointDef sp : def.spikes) {
            serverSpikes.add(new SpikeStateMessage.SpikeData(sp.x, sp.y));
        }

        serverCollectibles.clear();
        int coinId = 0;
        for (LevelDefinition.PointDef c : def.coins) {
            serverCollectibles.add(new CollectibleStateMessage.CollectibleData(coinId++, c.x, c.y, false, -1));
        }

        serverEnemies.clear();
        int enemyId = 0;
        for (LevelDefinition.EnemyDef e : def.enemies) {
            serverEnemies.add(new ServerEnemy(enemyId++, e.type, e.x, e.y, e.minX, e.maxX, e.speed));
        }

        serverSprings.clear();
        int springId = 0;
        for (LevelDefinition.PointDef s : def.springs) {
            serverSprings.add(new LevelObjectsStateMessage.SpringData(springId++, s.x, s.y, 0));
        }

        serverCheckpoints.clear();
        int cpId = 0;
        for (LevelDefinition.PointDef cp : def.checkpoints) {
            serverCheckpoints.add(new LevelObjectsStateMessage.CheckpointData(cpId++, cp.x, cp.y, false, -1));
        }

        serverHearts.clear();
        int heartId = 0;
        for (LevelDefinition.PointDef h : def.hearts) {
            serverHearts.add(new LevelObjectsStateMessage.HeartData(heartId++, h.x, h.y, false, -1));
        }

        serverGems.clear();
        int gemId = 0;
        for (LevelDefinition.PointDef g : def.gems) {
            serverGems.add(new LevelObjectsStateMessage.GemData(gemId++, g.x, g.y, false, -1));
        }

        playersWhoFinished.clear();
        System.out.println("[SERVEUR] Niveau " + def.id + " construit : " +
            serverPlatforms.size() + " plateformes, " +
            serverMovingPlatforms.size() + " mobiles, " +
            serverEnemies.size() + " slimes, " +
            serverCollectibles.size() + " pièces.");
    }

    /**
     * LANCEMENT / ENCHAÎNEMENT D'UN NIVEAU PAR L'HÔTE (depuis LevelWinScreen ou GameOverScreen)
     * Sans déconnecter les joueurs !
     */
    public void hostStartLevel(String targetLevelId) {
        if (!isHost || server == null) return;
        loadLevelOnServer(targetLevelId);
        sendGameStartToAll();
    }

    private void resetServerGameState() {
        // Recharger le niveau courant pour restaurer ennemis, cœurs, checkpoints, pièces et plateformes mobiles
        loadLevelOnServer(currentLevelId);

        serverGameTimer = 0f;
        serverTimerStarted = false;
        serverRoundEnded = false;
        serverTickCounter = 0;
        playersWhoFinished.clear();
        playerReadyStates.clear();
        lastReceivedSequence.clear();

        int idx = 0;
        for (ServerPlayer player : serverPlayers.values()) {
            // Léger décalage horizontal pour que les joueurs n'apparaissent pas pile superposés
            float offsetX = (idx % 4) * 22f;
            player.resetForLevel(currentSpawnX + offsetX, currentSpawnY, currentWorldWidth);
            idx++;
        }
        updateConnectedPlayersFromServer();

        cachedPlatformState = null;
        cachedSpikeState = null;
        cachedCollectibleState = null;
        cachedFinishFlagState = null;
        cachedEnemyState = null;
        cachedMovingPlatformState = null;
        cachedLevelObjectsState = null;
        cachedRemotePlayerJoins.clear();
    }

    private void sendGameStartToAll() {
        if (server == null) return;

        resetServerGameState();
        serverTimerStarted = true;

        // 1. Envoyer l'état complet du niveau AVANT ou AVEC le signal de départ pour pré-remplir les caches clients
        sendPlatformStateToAll();
        sendSpikeStateToAll();
        sendCollectibleStateToAllTCP();
        sendEnemyStateToAllTCP();
        sendMovingPlatformStateToAll(true);
        sendLevelObjectsStateToAll();
        sendFinishFlagStateToAll();
        sendTimerStateToAll();

        // 2. Re-synchroniser la liste des joueurs connectés
        for (Connection conn : server.getConnections()) {
            int receiverId = conn.getID();
            for (Map.Entry<Integer, GameStateMessage.PlayerData> entry : connectedPlayers.entrySet()) {
                int playerId = entry.getKey();
                if (playerId == receiverId) continue;

                String character = playerCharacters.getOrDefault(playerId, "beige");
                GameStateMessage.PlayerData data = entry.getValue();
                PlayerJoinMessage joinMsg = new PlayerJoinMessage(
                    playerId, data.playerName, data.x, data.y, character
                );
                conn.sendTCP(joinMsg);
            }
        }

        // 3. Envoyer le signal GameStartMessage transportant levelId, nom, biome, worldWidth et targetTime
        GameStartMessage startMsg = new GameStartMessage(
            currentLevelId,
            currentLevelDisplayName,
            currentBiomeTheme.name(),
            currentWorldWidth,
            currentTargetTime
        );
        server.sendToAllTCP(startMsg);
        System.out.println("[SERVEUR] GameStartMessage envoyé pour le niveau " + currentLevelId);
    }

    // ============================================================
    // DÉMARRAGE SERVEUR
    // ============================================================

    public void startHost() {
        startHost(LevelManager.getInstance().getFirstLevelId());
    }

    public void startHost(String initialLevelId) {
        System.out.println("Démarrage du serveur (solo=" + soloMode + ", level=" + initialLevelId + ")...");
        if (server != null) {
            try { server.stop(); server.close(); } catch (Exception ignored) {}
            server = null;
        }

        isHost = true;
        currentLevelId = (initialLevelId != null && !initialLevelId.isEmpty())
            ? initialLevelId
            : LevelManager.getInstance().getFirstLevelId();

        try {
            server = new Server(WRITE_BUFFER_SIZE, OBJECT_BUFFER_SIZE);
            registerClasses(server.getKryo());

            server.start();
            activeTcpPort = TCP_PORT;
            activeUdpPort = UDP_PORT;
            try {
                server.bind(activeTcpPort, activeUdpPort);
            } catch (IOException bindErr) {
                // Repli automatique de port si un autre serveur local occupe déjà le port par défaut
                activeTcpPort = TCP_PORT + 10;
                activeUdpPort = UDP_PORT + 10;
                server.bind(activeTcpPort, activeUdpPort);
            }

            server.addListener(new Listener() {
                @Override
                public void connected(Connection connection) {
                    System.out.println("Client connecté: " + connection.getID());
                }

                @Override
                public void disconnected(Connection connection) {
                    System.out.println("Client déconnecté: " + connection.getID());
                    handlePlayerDisconnected(connection.getID());
                }

                @Override
                public void received(Connection connection, Object object) {
                    handleServerMessage(connection, object);
                }
            });

            loadLevelOnServer(currentLevelId);

            // Démarrer la balise d'auto-découverte LAN 1-clic uniquement pour les salons Multijoueur LAN
            if (!soloMode) {
                LanDiscoveryManager.getInstance().startHostResponder(new LanDiscoveryManager.HostInfoProvider() {
                    @Override
                    public boolean isLobbyOpenForDiscovery() {
                        return isHost && server != null && !soloMode && !serverTimerStarted;
                    }
                    @Override
                    public String getHostPseudo() {
                        return localPlayerName;
                    }
                    @Override
                    public String getLevelId() {
                        return currentLevelId;
                    }
                    @Override
                    public String getLevelDisplayName() {
                        return currentLevelDisplayName;
                    }
                    @Override
                    public int getConnectedPlayerCount() {
                        return Math.max(1, connectedPlayers.size());
                    }
                    @Override
                    public int getMaxPlayers() {
                        return 4;
                    }
                    @Override
                    public int getTcpPort() {
                        return activeTcpPort;
                    }
                    @Override
                    public int getUdpPort() {
                        return activeUdpPort;
                    }
                });
            }

            System.out.println("Serveur autoritaire démarré sur le port " + activeTcpPort);
        } catch (IOException e) {
            System.err.println("Erreur démarrage serveur: " + e.getMessage());
            isHost = false;
            if (networkListener != null) {
                networkListener.onConnectionFailed(e.getMessage());
            }
        }
    }

    // ============================================================
    // BOUCLE PHYSIQUE & LOGIQUE SERVEUR (30 Hz)
    // ============================================================

    public void updateServer(float delta) {
        if (!isHost || server == null) return;

        serverUpdateTimer += delta;
        if (serverUpdateTimer < Constants.SERVER_UPDATE_INTERVAL) return;
        serverUpdateTimer = 0f;
        serverTickCounter++;

        final float dt = Constants.SERVER_UPDATE_INTERVAL;

        if (!serverPlayers.isEmpty() && serverTimerStarted && !serverRoundEnded) {
            // 1. Timer de la manche
            serverGameTimer += dt;
            if (serverGameTimer >= serverTimeLimit) {
                serverGameTimer = serverTimeLimit;
                triggerServerGameOver("TIMEOUT");
                return;
            }

            // 2. Plateformes mobiles + transport des joueurs posés dessus
            for (ServerMovingPlatform mp : serverMovingPlatforms) {
                mp.update(dt);
                if (mp.lastDeltaX != 0f || mp.lastDeltaY != 0f) {
                    for (ServerPlayer sp : serverPlayers.values()) {
                        if (!sp.isDowned && sp.standingMovingPlatformId == mp.id) {
                            sp.x += mp.lastDeltaX;
                            sp.y += mp.lastDeltaY;
                            sp.updateBounds();
                        }
                    }
                }
            }

            // 3. Mise à jour des ennemis (Slimes)
            for (ServerEnemy enemy : serverEnemies) {
                enemy.update(dt);
            }

            // 4. Physique et collisions de chaque joueur
            for (ServerPlayer sp : serverPlayers.values()) {
                sp.applyServerPhysics(dt);
                checkServerPlatformCollisions(sp);

                if (sp.isDowned) continue;

                checkServerCollectibleCollisions(sp);
                checkServerInteractiveObjects(sp);
                checkServerEnemyCollisions(sp);
                if (serverRoundEnded || sp.isDowned) continue;

                checkServerSpikeCollisions(sp);
                if (serverRoundEnded || sp.isDowned) continue;

                checkServerFallDeath(sp);
                if (serverRoundEnded || sp.isDowned) continue;

                checkServerCoopRevive(sp);
                checkFinishFlagCollision(sp);
            }

            updateConnectedPlayersFromServer();

            // 5. Diffusions temps réel
            sendGameStateToAll();
            sendMovingPlatformStateToAll(false);
            if (serverTickCounter % 2 == 0) {
                sendEnemyStateToAllUDP();
            }
            if (serverTickCounter % 15 == 0) {
                sendTimerStateToAll();
            }
        } else if (!serverPlayers.isEmpty() && serverRoundEnded && !areAllPlayersDowned()) {
            // Célébration de victoire (transition 0.9s) : décélération douce et atterrissage naturel au sol !
            for (ServerPlayer sp : serverPlayers.values()) {
                if (sp.isDowned) continue;
                sp.currentInputX = 0f;
                sp.currentJumpPressed = false;
                sp.applyServerPhysics(dt);
                checkServerPlatformCollisions(sp);
            }
            updateConnectedPlayersFromServer();
            sendGameStateToAll();
        }
    }

    private void triggerServerGameOver(String reason) {
        if (serverRoundEnded) return;
        serverRoundEnded = true;
        serverTimerStarted = false;
        updateConnectedPlayersFromServer();
        sendGameStateToAll();

        GameOverMessage msg = new GameOverMessage(reason, serverGameTimer);
        System.out.println("[SERVEUR] Game Over (" + reason + ") à t=" + serverGameTimer);
        if (server != null) {
            server.sendToAllTCP(msg);
        }
    }

    // ============================================================
    // COLLISIONS PLATEFORMES (STATIQUES + MOBILES)
    // ============================================================

    private int resolvePlatformCollision(ServerPlayer sp, Rectangle platform) {
        Rectangle pb = sp.getBounds();

        float overlapLeft = pb.x + pb.width - platform.x;
        float overlapRight = platform.x + platform.width - pb.x;
        float overlapTop = platform.y + platform.height - pb.y;
        float overlapBottom = pb.y + pb.height - platform.y;

        if (overlapLeft <= 0 || overlapRight <= 0 || overlapTop <= 0 || overlapBottom <= 0) {
            return 0;
        }

        float minOverlap = Math.min(Math.min(overlapLeft, overlapRight), Math.min(overlapTop, overlapBottom));
        final float THRESHOLD = 0.5f;

        if (minOverlap == overlapTop && overlapTop > THRESHOLD && sp.velocityY <= 40f) {
            sp.y = platform.y + platform.height;
            sp.velocityY = 0f;
            sp.updateBounds();
            return 1; // Atterrissage sur le dessus
        } else if (minOverlap == overlapBottom && overlapBottom > THRESHOLD) {
            sp.y = platform.y - pb.height;
            if (sp.velocityY > 0) sp.velocityY = 0;
            sp.updateBounds();
            return -1;
        } else if (minOverlap == overlapLeft && overlapLeft > THRESHOLD) {
            sp.x = platform.x - pb.width;
            sp.velocityX = 0;
            sp.updateBounds();
            return -1;
        } else if (minOverlap == overlapRight && overlapRight > THRESHOLD) {
            sp.x = platform.x + platform.width;
            sp.velocityX = 0;
            sp.updateBounds();
            return -1;
        }
        return 0;
    }

    private void checkServerPlatformCollisions(ServerPlayer sp) {
        if (sp.isDowned) return;

        boolean grounded = false;
        int standingMpId = -1;
        final float GROUND_TOLERANCE = 2.5f;

        // 1. Plateformes statiques
        for (PlatformStateMessage.PlatformData p : serverPlatforms) {
            Rectangle pr = new Rectangle(p.x, p.y, p.width, p.height);
            Rectangle pb = sp.getBounds();

            boolean nearTop = pb.y <= pr.y + pr.height + GROUND_TOLERANCE
                && pb.y >= pr.y + pr.height - 6f
                && pb.x + pb.width > pr.x + 2f
                && pb.x < pr.x + pr.width - 2f;

            if (pb.overlaps(pr)) {
                if (resolvePlatformCollision(sp, pr) == 1) {
                    grounded = true;
                }
            } else if (nearTop && sp.velocityY <= 10f) {
                sp.y = pr.y + pr.height;
                sp.updateBounds();
                grounded = true;
            }
        }

        // 2. Plateformes mobiles
        for (ServerMovingPlatform mp : serverMovingPlatforms) {
            Rectangle pr = mp.getBounds();
            Rectangle pb = sp.getBounds();

            boolean nearTop = pb.y <= pr.y + pr.height + GROUND_TOLERANCE + Math.abs(mp.lastDeltaY)
                && pb.y >= pr.y + pr.height - 8f
                && pb.x + pb.width > pr.x + 2f
                && pb.x < pr.x + pr.width - 2f;

            if (pb.overlaps(pr)) {
                if (resolvePlatformCollision(sp, pr) == 1) {
                    grounded = true;
                    standingMpId = mp.id;
                }
            } else if (nearTop && sp.velocityY <= 15f) {
                sp.y = pr.y + pr.height;
                sp.updateBounds();
                grounded = true;
                standingMpId = mp.id;
            }
        }

        sp.isGrounded = grounded;
        sp.standingMovingPlatformId = grounded ? standingMpId : -1;
        if (grounded && sp.velocityY < 0f) {
            sp.velocityY = 0f;
        }
    }

    // ============================================================
    // COLLECTIBLES, RESSORTS, CHECKPOINTS & CŒURS (P6)
    // ============================================================

    private void checkServerCollectibleCollisions(ServerPlayer sp) {
        boolean changed = false;
        // Corps visuel réel de l'alien (le haut du casque dans le sprite 128x128 culmine à y + 29px)
        Rectangle playerVisualBody = new Rectangle(sp.x + 6f, sp.y + 1f, 22f, 28f);
        for (CollectibleStateMessage.CollectibleData c : serverCollectibles) {
            if (!c.collected) {
                Rectangle cb = Collectible.computeHitbox(c.x, c.y);
                if (playerVisualBody.overlaps(cb)) {
                    c.collected = true;
                    c.collectedByPlayerId = sp.playerId;
                    sp.score += 1;
                    changed = true;
                }
            }
        }
        if (changed) {
            sendCollectibleStateToAllTCP();
        }
    }

    private void checkServerInteractiveObjects(ServerPlayer sp) {
        boolean dirty = false;
        Rectangle pb = sp.getBounds();

            // 1. Ressorts (Springs)
            for (LevelObjectsStateMessage.SpringData s : serverSprings) {
                Rectangle sb = new Rectangle(s.x + 2f, s.y, SpringPad.SIZE - 4f, 20f);
                if (pb.overlaps(sb) && sp.velocityY <= 40f) {
                    sp.y = s.y + 20f;
                    sp.velocityY = Constants.JUMP_FORCE * 1.55f;
                    sp.isGrounded = false;
                    sp.coyoteTimer = 0f;
                    sp.launchedBySpring = true;
                    sp.standingMovingPlatformId = -1;
                    sp.updateBounds();
                    s.triggerCount++;
                    dirty = true;
                }
            }

        // 2. Checkpoints intermédiaires (partagés avec toute l'équipe !)
        for (LevelObjectsStateMessage.CheckpointData cp : serverCheckpoints) {
            Rectangle cpb = new Rectangle(cp.x, cp.y, CheckpointFlag.SIZE, CheckpointFlag.SIZE);
            if (pb.overlaps(cpb)) {
                float targetSpawnX = cp.x + 4f;
                float targetSpawnY = cp.y + 16f;
                if (!cp.activated) {
                    cp.activated = true;
                    cp.activatedByPlayerId = sp.playerId;
                    dirty = true;
                }
                for (ServerPlayer ally : serverPlayers.values()) {
                    if (targetSpawnX > ally.checkpointX) {
                        ally.checkpointX = targetSpawnX;
                        ally.checkpointY = targetSpawnY;
                    }
                }
            }
        }

        // 3. Cœurs ramassables (consommés uniquement si le joueur a perdu au moins 1 cœur)
        for (LevelObjectsStateMessage.HeartData h : serverHearts) {
            if (!h.collected && sp.hp < sp.maxHp) {
                Rectangle hb = new Rectangle(h.x, h.y, HeartPickup.SIZE, HeartPickup.SIZE);
                if (pb.overlaps(hb)) {
                    h.collected = true;
                    h.collectedByPlayerId = sp.playerId;
                    sp.hp = Math.min(sp.maxHp, sp.hp + 1);
                    dirty = true;
                }
            }
        }

        // 4. Gemmes secrètes (partagées pour l'étoile d'équipe + bonus +5 pts au ramasseur)
        for (LevelObjectsStateMessage.GemData g : serverGems) {
            if (!g.collected) {
                Rectangle gb = new Rectangle(g.x, g.y, GemPickup.SIZE, GemPickup.SIZE);
                if (pb.overlaps(gb)) {
                    g.collected = true;
                    g.collectedByPlayerId = sp.playerId;
                    sp.score += 5;
                    dirty = true;
                }
            }
        }

        if (dirty) {
            sendLevelObjectsStateToAll();
        }
    }

    // ============================================================
    // ENNEMIS (SLIMES P4), SPIKES, CHUTES, VIES & RÉANIMATION COOP (P6 Option B)
    // ============================================================

    private void checkServerEnemyCollisions(ServerPlayer sp) {
        Rectangle pb = sp.getBounds();
        for (ServerEnemy enemy : serverEnemies) {
            if (!enemy.alive) continue;
            Rectangle eb = enemy.getBounds();
            if (!pb.overlaps(eb)) continue;

            // Condition d'écrasement (Stomp) : chute verticale au-dessus de la moitié du slime
            boolean isFallingOnTop = sp.velocityY < 0f && (pb.y >= eb.y + eb.height * 0.42f);
            if (enemy.canBeStomped() && isFallingOnTop) {
                enemy.alive = false;
                enemy.defeatedByPlayerId = sp.playerId;
                sp.velocityY = Constants.JUMP_FORCE * 0.78f;
                sp.isGrounded = false;
                sp.coyoteTimer = 0f;
                sp.launchedBySpring = true;
                sp.score += 3; // Bonus +3 pièces/points pour l'écrasement d'un slime !
                sp.invincibilityTimer = Math.max(sp.invincibilityTimer, 0.25f);
                sendEnemyStateToAllTCP();
                return;
            } else if (!sp.isInvincible()) {
                damageServerPlayer(sp, false);
                return;
            }
        }
    }

    private void checkServerSpikeCollisions(ServerPlayer sp) {
        if (sp.isInvincible()) return;
        Rectangle pb = sp.getBounds();
        for (SpikeStateMessage.SpikeData spike : serverSpikes) {
            Rectangle spikeBounds = Spike.computeHitbox(spike.x, spike.y);
            if (pb.overlaps(spikeBounds)) {
                damageServerPlayer(sp, false);
                return;
            }
        }
    }

    private void checkServerFallDeath(ServerPlayer sp) {
        if (sp.y < -50f) {
            damageServerPlayer(sp, true);
        }
    }

    private boolean areAllPlayersDowned() {
        if (serverPlayers.isEmpty()) return false;
        for (ServerPlayer sp : serverPlayers.values()) {
            if (!sp.isDowned && sp.hp > 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * GESTION DES DÉGÂTS & OPTION B (KO EN BULLE + GAME OVER SI TOUTE L'ÉQUIPE EST KO)
     */
    private void damageServerPlayer(ServerPlayer sp, boolean fellInVoid) {
        if (sp.isDowned) return;

        sp.hp = Math.max(0, sp.hp - 1);
        System.out.println("[SERVEUR] Joueur " + sp.playerId + " blessé (void=" + fellInVoid + ") -> HP=" + sp.hp);

        if (sp.hp > 0) {
            sp.invincibilityTimer = 2.0f;
            boolean teleport;
            if (fellInVoid) {
                sp.x = sp.checkpointX;
                sp.y = sp.checkpointY;
                sp.velocityX = 0f;
                sp.velocityY = 0f;
                sp.isGrounded = false;
                sp.standingMovingPlatformId = -1;
                sp.updateBounds();
                teleport = true;
            } else {
                sp.velocityY = 235f;
                sp.isGrounded = false;
                sp.standingMovingPlatformId = -1;
                sp.updateBounds();
                teleport = false;
            }

            if (server != null) {
                server.sendToAllTCP(new PlayerRespawnMessage(
                    sp.playerId, sp.x, sp.y, true, teleport, false, false, sp.hp
                ));
            }
            return;
        }

        // 0 CŒUR -> État KO !
        sp.isDowned = true;
        sp.velocityX = 0f;
        sp.velocityY = 0f;
        sp.isGrounded = false;
        sp.standingMovingPlatformId = -1;
        sp.invincibilityTimer = 0f;

        if (areAllPlayersDowned()) {
            // Solo ou toute l'équipe est KO -> Game Over immédiat !
            if (server != null) {
                server.sendToAllTCP(new PlayerRespawnMessage(
                    sp.playerId, sp.x, sp.y, false, false, false, true, 0
                ));
            }
            triggerServerGameOver("ALL_KO");
        } else {
            // Au moins un coéquipier est encore debout : placement de la bulle de sauvetage
            if (fellInVoid) {
                sp.x = sp.checkpointX;
                sp.y = sp.checkpointY + 20f;
            } else {
                sp.y = sp.y + 18f;
            }
            sp.updateBounds();

            if (server != null) {
                server.sendToAllTCP(new PlayerRespawnMessage(
                    sp.playerId, sp.x, sp.y, false, true, false, true, 0
                ));
            }
        }
    }

    /**
     * RÉANIMATION COOPÉRATIVE : un joueur vivant touche la bulle d'un allié KO.
     */
    private void checkServerCoopRevive(ServerPlayer rescuer) {
        if (rescuer.isDowned) return;
        Rectangle rb = rescuer.getBounds();

        for (ServerPlayer ally : serverPlayers.values()) {
            if (ally.playerId == rescuer.playerId || !ally.isDowned) continue;

            Rectangle rescueZone = new Rectangle(
                ally.x - 10f, ally.y - 10f,
                Constants.PLAYER_WIDTH + 20f, Constants.PLAYER_HEIGHT + 20f
            );
            if (rb.overlaps(rescueZone)) {
                ally.isDowned = false;
                ally.hp = 1;
                ally.invincibilityTimer = 2.5f;
                ally.velocityX = 0f;
                ally.velocityY = 120f;
                ally.updateBounds();

                // Si le sauveur avait déjà fini au drapeau, non applicable ; sinon message de réanimation !
                System.out.println("[SERVEUR] Joueur " + rescuer.playerId + " a réanimé le joueur " + ally.playerId + " !");
                if (server != null) {
                    server.sendToAllTCP(new PlayerRespawnMessage(
                        ally.playerId, ally.x, ally.y, true, false, true, false, ally.hp
                    ));
                }
            }
        }
    }

    private void checkFinishFlagCollision(ServerPlayer sp) {
        if (sp.isDowned) return;
        Rectangle flagBounds = FinishFlag.computeHitbox(finishFlagX, finishFlagY);

        if (sp.getBounds().overlaps(flagBounds)) {
            if (!playersWhoFinished.contains(sp.playerId)) {
                playersWhoFinished.add(sp.playerId);
                System.out.println("[SERVEUR] Joueur " + sp.playerId + " a atteint le drapeau (" +
                    playersWhoFinished.size() + "/" + serverPlayers.size() + ")");

                if (playersWhoFinished.size() >= serverPlayers.size() && !serverPlayers.isEmpty()) {
                    serverRoundEnded = true;
                    serverTimerStarted = false;
                    updateConnectedPlayersFromServer();
                    sendGameStateToAll();
                    System.out.println("[SERVEUR] VICTOIRE ! Niveau " + currentLevelId + " terminé.");
                }
                sendFinishFlagStateToAll();
            }
        }
    }

    private void updateConnectedPlayersFromServer() {
        for (Map.Entry<Integer, ServerPlayer> entry : serverPlayers.entrySet()) {
            int playerId = entry.getKey();
            ServerPlayer sp = entry.getValue();

            GameStateMessage.PlayerData pd = connectedPlayers.get(playerId);
            if (pd == null) {
                pd = new GameStateMessage.PlayerData();
                connectedPlayers.put(playerId, pd);
            }

            pd.x = sp.x;
            pd.y = sp.y;
            pd.velocityX = sp.velocityX;
            pd.velocityY = sp.velocityY;
            pd.isGrounded = sp.isGrounded;
            pd.playerName = playerNames.getOrDefault(playerId, "Joueur " + playerId);
            pd.hp = sp.hp;
            pd.maxHp = sp.maxHp;
            pd.isDowned = sp.isDowned;
            pd.isInvincible = sp.isInvincible();
            pd.score = sp.score;
        }
    }

    // ============================================================
    // ENVOIS SERVEUR -> CLIENTS
    // ============================================================

    public void sendCharacterChoice(String characterType) {
        this.localPlayerCharacter = characterType != null ? characterType : "beige";
        if (client != null && client.isConnected()) {
            client.sendTCP(new PlayerCharacterMessage(localPlayerId, this.localPlayerCharacter));
        }
    }

    private void sendPlatformStateToAll() {
        if (server == null) return;
        PlatformStateMessage msg = new PlatformStateMessage();
        msg.platforms.addAll(serverPlatforms);
        server.sendToAllTCP(msg);
    }

    private void sendCollectibleStateToAllTCP() {
        if (server == null) return;
        CollectibleStateMessage msg = new CollectibleStateMessage();
        msg.collectibles.addAll(serverCollectibles);
        server.sendToAllTCP(msg);
    }

    private void sendSpikeStateToAll() {
        if (server == null) return;
        SpikeStateMessage msg = new SpikeStateMessage();
        msg.spikes.addAll(serverSpikes);
        server.sendToAllTCP(msg);
    }

    private EnemyStateMessage buildEnemyStateMessage() {
        EnemyStateMessage msg = new EnemyStateMessage();
        for (ServerEnemy e : serverEnemies) {
            msg.enemies.add(new EnemyStateMessage.EnemyData(
                e.enemyId, e.type, e.x, e.y, e.velocityX, e.alive, e.defeatedByPlayerId
            ));
        }
        return msg;
    }

    private void sendEnemyStateToAllTCP() {
        if (server == null) return;
        server.sendToAllTCP(buildEnemyStateMessage());
    }

    private void sendEnemyStateToAllUDP() {
        if (server == null) return;
        server.sendToAllUDP(buildEnemyStateMessage());
    }

    private MovingPlatformStateMessage buildMovingPlatformStateMessage() {
        MovingPlatformStateMessage msg = new MovingPlatformStateMessage();
        for (ServerMovingPlatform mp : serverMovingPlatforms) {
            msg.platforms.add(new MovingPlatformStateMessage.MovingPlatformData(
                mp.id, mp.x, mp.y, mp.width, mp.height, mp.velocityX, mp.velocityY
            ));
        }
        return msg;
    }

    private void sendMovingPlatformStateToAll(boolean reliableTcp) {
        if (server == null || serverMovingPlatforms.isEmpty()) return;
        MovingPlatformStateMessage msg = buildMovingPlatformStateMessage();
        if (reliableTcp) server.sendToAllTCP(msg);
        else server.sendToAllUDP(msg);
    }

    private LevelObjectsStateMessage buildLevelObjectsStateMessage() {
        LevelObjectsStateMessage msg = new LevelObjectsStateMessage();
        msg.springs.addAll(serverSprings);
        msg.checkpoints.addAll(serverCheckpoints);
        msg.hearts.addAll(serverHearts);
        msg.gems.addAll(serverGems);
        return msg;
    }

    private void sendLevelObjectsStateToAll() {
        if (server == null) return;
        server.sendToAllTCP(buildLevelObjectsStateMessage());
    }

    private void sendFinishFlagStateToAll() {
        if (server == null) return;
        boolean allFinished = (playersWhoFinished.size() >= serverPlayers.size()) && !serverPlayers.isEmpty();
        FinishFlagStateMessage flagMessage = new FinishFlagStateMessage(
            finishFlagX, finishFlagY, new HashSet<>(playersWhoFinished), allFinished
        );
        server.sendToAllTCP(flagMessage);
    }

    private void sendTimerStateToAll() {
        if (server == null) return;
        GameTimerMessage timerMessage = new GameTimerMessage(
            serverGameTimer, serverTimeLimit, serverTimerStarted
        );
        server.sendToAllUDP(timerMessage);
    }

    private void sendInitialGameStateToPlayer(Connection connection) {
        PlatformStateMessage platformState = new PlatformStateMessage();
        platformState.platforms.addAll(serverPlatforms);
        connection.sendTCP(platformState);

        CollectibleStateMessage collectibleState = new CollectibleStateMessage();
        collectibleState.collectibles.addAll(serverCollectibles);
        connection.sendTCP(collectibleState);

        SpikeStateMessage spikeState = new SpikeStateMessage();
        spikeState.spikes.addAll(serverSpikes);
        connection.sendTCP(spikeState);

        connection.sendTCP(buildEnemyStateMessage());
        connection.sendTCP(buildMovingPlatformStateMessage());
        connection.sendTCP(buildLevelObjectsStateMessage());

        GameStateMessage gameState = new GameStateMessage();
        gameState.serverTime = System.currentTimeMillis();
        gameState.playerStates.putAll(connectedPlayers);
        connection.sendTCP(gameState);

        sendFinishFlagStateToAll();
    }

    // ============================================================
    // CONNEXION CLIENT & SÉRIALISATION KRYO
    // ============================================================

    public void connectToHost(String hostAddress) {
        int defaultTcp = isHost ? activeTcpPort : TCP_PORT;
        int defaultUdp = isHost ? activeUdpPort : UDP_PORT;
        connectToHost(hostAddress, defaultTcp, defaultUdp);
    }

    public void connectToHost(String hostAddress, int customTcpPort, int customUdpPort) {
        System.out.println("Connexion à: " + hostAddress + ":" + customTcpPort);

        if (client != null) {
            try { client.stop(); client.close(); } catch (Exception ignored) {}
            client = null;
        }
        localPlayerId = -1;

        try {
            client = new Client(WRITE_BUFFER_SIZE, OBJECT_BUFFER_SIZE);
            registerClasses(client.getKryo());

            client.addListener(new Listener() {
                @Override
                public void connected(Connection connection) {
                    isConnected = true;
                    sendJoinMessage();
                    if (networkListener != null) {
                        networkListener.onConnectedToServer();
                    }
                }

                @Override
                public void disconnected(Connection connection) {
                    isConnected = false;
                    if (networkListener != null) {
                        networkListener.onDisconnectedFromServer();
                    }
                }

                @Override
                public void received(Connection connection, Object object) {
                    handleClientMessage(object);
                }
            });

            client.start();
            client.connect(5000, hostAddress, customTcpPort, customUdpPort);
        } catch (IOException e) {
            System.err.println("Erreur connexion: " + e.getMessage());
            isConnected = false;
            if (networkListener != null) {
                networkListener.onConnectionFailed(e.getMessage());
            }
        }
    }

    private void registerClasses(com.esotericsoftware.kryo.Kryo kryo) {
        kryo.register(NetworkMessage.class);

        kryo.register(LobbyStateMessage.class);
        kryo.register(LobbyStateMessage.LobbyPlayerData.class);

        kryo.register(PlayerJoinMessage.class);
        kryo.register(PlayerInputMessage.class);
        kryo.register(GameStateMessage.class);
        kryo.register(GameStateMessage.PlayerData.class);
        kryo.register(PlayerLeaveMessage.class);
        kryo.register(PlayerCharacterMessage.class);

        kryo.register(CollectibleStateMessage.class);
        kryo.register(CollectibleStateMessage.CollectibleData.class);
        kryo.register(java.util.ArrayList.class);

        kryo.register(PlatformStateMessage.class);
        kryo.register(PlatformStateMessage.PlatformData.class);

        kryo.register(GameTimerMessage.class);

        kryo.register(FinishFlagStateMessage.class);
        kryo.register(java.util.HashSet.class);
        kryo.register(HashMap.class);

        kryo.register(SpikeStateMessage.class);
        kryo.register(SpikeStateMessage.SpikeData.class);

        kryo.register(PlayerRespawnMessage.class);
        kryo.register(PlayerReadyMessage.class);
        kryo.register(GameStartMessage.class);
        kryo.register(PlayerPauseMessage.class);

        // Nouveaux messages P4 / P5 / P6
        kryo.register(EnemyStateMessage.class);
        kryo.register(EnemyStateMessage.EnemyData.class);

        kryo.register(MovingPlatformStateMessage.class);
        kryo.register(MovingPlatformStateMessage.MovingPlatformData.class);

        kryo.register(LevelObjectsStateMessage.class);
        kryo.register(LevelObjectsStateMessage.SpringData.class);
        kryo.register(LevelObjectsStateMessage.CheckpointData.class);
        kryo.register(LevelObjectsStateMessage.HeartData.class);
        kryo.register(LevelObjectsStateMessage.GemData.class);

        kryo.register(GameOverMessage.class);
        kryo.register(PlayerNameMessage.class);
    }

    private void sendLobbyStateToAll() {
        if (server == null || !isHost) return;

        LobbyStateMessage lobbyState = new LobbyStateMessage();
        lobbyState.allPlayersReady = areAllPlayersReady();
        lobbyState.selectedLevelId = currentLevelId;

        List<Integer> orderedIds = new ArrayList<>();
        for (Integer id : playerCharacters.keySet()) {
            if (id == 1) orderedIds.add(0, id);
            else orderedIds.add(id);
        }

        for (Integer playerId : orderedIds) {
            String characterType = playerCharacters.get(playerId);
            String pName = playerNames.getOrDefault(playerId, "Joueur " + playerId);
            boolean isHostPlayer = (playerId == 1);
            boolean isReady = playerReadyStates.getOrDefault(playerId, false);

            lobbyState.players.put(playerId, new LobbyStateMessage.LobbyPlayerData(
                playerId, pName, characterType, isHostPlayer, isReady
            ));
        }

        server.sendToAllTCP(lobbyState);
    }

    private void sendJoinMessage() {
        PlayerJoinMessage joinMessage = new PlayerJoinMessage(
            -1, localPlayerName, currentSpawnX, currentSpawnY, localPlayerCharacter
        );
        client.sendTCP(joinMessage);
    }

    public void sendPlayerInput(boolean leftPressed, boolean rightPressed,
                                boolean jumpPressed, int inputSequence) {
        sendPlayerInput(leftPressed, rightPressed, jumpPressed, jumpPressed, inputSequence);
    }

    public void sendPlayerInput(boolean leftPressed, boolean rightPressed,
                                boolean jumpPressed, boolean jumpHeld, int inputSequence) {
        if (client != null && client.isConnected()) {
            PlayerInputMessage inputMessage = new PlayerInputMessage(
                localPlayerId, leftPressed, rightPressed, jumpPressed, jumpHeld, inputSequence
            );
            client.sendUDP(inputMessage);
        }
    }

    public void sendPauseState(boolean paused) {
        if (client != null && client.isConnected()) {
            client.sendTCP(new PlayerPauseMessage(localPlayerId, paused));
        }
    }

    // ============================================================
    // RÉCEPTION SERVEUR
    // ============================================================

    private void handleServerMessage(Connection connection, Object object) {
        if (object instanceof PlayerJoinMessage) {
            handlePlayerJoin(connection, (PlayerJoinMessage) object);
        } else if (object instanceof PlayerInputMessage) {
            handlePlayerInput((PlayerInputMessage) object);
        } else if (object instanceof PlayerCharacterMessage) {
            handlePlayerCharacter((PlayerCharacterMessage) object);
        } else if (object instanceof PlayerReadyMessage) {
            handlePlayerReady((PlayerReadyMessage) object);
        } else if (object instanceof PlayerNameMessage) {
            handlePlayerName((PlayerNameMessage) object);
        } else if (object instanceof PlayerPauseMessage) {
            if (server != null) server.sendToAllTCP(object);
        }
    }

    private void handlePlayerJoin(Connection connection, PlayerJoinMessage message) {
        int newPlayerId = connection.getID();
        String cleanName = PlayerProfileManager.sanitizePseudo(message.playerName);
        message.playerId = newPlayerId;
        message.playerName = cleanName;
        message.startX = currentSpawnX;
        message.startY = currentSpawnY;

        playerNames.put(newPlayerId, cleanName);

        GameStateMessage.PlayerData playerData = new GameStateMessage.PlayerData(
            currentSpawnX, currentSpawnY, 0, 0, false, cleanName
        );
        connectedPlayers.put(newPlayerId, playerData);

        ServerPlayer serverPlayer = new ServerPlayer(currentSpawnX, currentSpawnY, newPlayerId);
        serverPlayer.worldWidth = currentWorldWidth;
        serverPlayers.put(newPlayerId, serverPlayer);

        String characterType = message.characterType != null ? message.characterType : "beige";
        playerCharacters.put(newPlayerId, characterType);
        playerReadyStates.put(newPlayerId, soloMode);

        connection.sendTCP(message);

        try { Thread.sleep(30); } catch (InterruptedException ignored) {}

        for (Map.Entry<Integer, GameStateMessage.PlayerData> entry : connectedPlayers.entrySet()) {
            if (entry.getKey() != newPlayerId) {
                String existingChar = playerCharacters.getOrDefault(entry.getKey(), "beige");
                String existingName = playerNames.getOrDefault(entry.getKey(), entry.getValue().playerName);
                PlayerJoinMessage existingMsg = new PlayerJoinMessage(
                    entry.getKey(), existingName,
                    entry.getValue().x, entry.getValue().y, existingChar
                );
                connection.sendTCP(existingMsg);
            }
        }

        for (Connection conn : server.getConnections()) {
            if (conn.getID() != newPlayerId) {
                conn.sendTCP(message);
            }
        }

        sendInitialGameStateToPlayer(connection);
        sendLobbyStateToAll();

        // En mode Solo 1-clic, démarrer la manche immédiatement dès la connexion locale !
        if (soloMode && isHost) {
            sendGameStartToAll();
        }
    }

    private void handlePlayerName(PlayerNameMessage message) {
        String cleanName = PlayerProfileManager.sanitizePseudo(message.playerName);
        playerNames.put(message.playerId, cleanName);
        GameStateMessage.PlayerData pd = connectedPlayers.get(message.playerId);
        if (pd != null) pd.playerName = cleanName;
        message.playerName = cleanName;
        if (server != null) {
            server.sendToAllTCP(message);
        }
        sendLobbyStateToAll();
    }

    private void handlePlayerInput(PlayerInputMessage message) {
        ServerPlayer sp = serverPlayers.get(message.playerId);
        if (sp == null) return;

        Integer lastSeq = lastReceivedSequence.get(message.playerId);
        // Si inputSequence repart à zéro (nouveau GameScreen) ou dépassement circulaire, accepter immédiatement
        if (lastSeq != null && message.inputSequence > 2) {
            int diff = message.inputSequence - lastSeq;
            if (diff < -500000) diff += Constants.MAX_SEQUENCE;
            if (diff < 0) return;
        }
        lastReceivedSequence.put(message.playerId, message.inputSequence);

        if (sp.isDowned) {
            sp.currentInputX = 0;
            sp.currentJumpPressed = false;
            sp.currentJumpHeld = false;
            return;
        }

        sp.currentInputX = 0;
        if (message.leftPressed) sp.currentInputX -= 1;
        if (message.rightPressed) sp.currentInputX += 1;
        if (message.jumpPressed) sp.currentJumpPressed = true;
        sp.currentJumpHeld = message.jumpHeld;
    }

    private void handlePlayerCharacter(PlayerCharacterMessage message) {
        playerCharacters.put(message.playerId, message.characterType);
        if (server != null) {
            server.sendToAllTCP(message);
        }
        sendLobbyStateToAll();
    }

    private void sendGameStateToAll() {
        if (server == null) return;
        GameStateMessage gameState = new GameStateMessage();
        gameState.serverTime = System.currentTimeMillis();
        gameState.playerStates.putAll(connectedPlayers);
        server.sendToAllUDP(gameState);
    }

    private void handlePlayerDisconnected(int playerId) {
        connectedPlayers.remove(playerId);
        serverPlayers.remove(playerId);
        lastReceivedSequence.remove(playerId);
        playerReadyStates.remove(playerId);
        playerCharacters.remove(playerId);
        playerNames.remove(playerId);
        playersWhoFinished.remove(playerId);

        if (server != null) {
            server.sendToAllTCP(new PlayerLeaveMessage(playerId));
        }
        sendGameStateToAll();
        sendLobbyStateToAll();

        if (!serverPlayers.isEmpty() && serverTimerStarted && !serverRoundEnded) {
            if (areAllPlayersDowned()) {
                triggerServerGameOver("ALL_KO");
            } else if (!playersWhoFinished.isEmpty()) {
                if (playersWhoFinished.size() >= serverPlayers.size()) {
                    serverRoundEnded = true;
                    serverTimerStarted = false;
                }
                sendFinishFlagStateToAll();
            }
        }
    }

    // ============================================================
    // RÉCEPTION CLIENT
    // ============================================================

    private void handleClientMessage(Object object) {
        if (object instanceof PlayerJoinMessage) {
            PlayerJoinMessage message = (PlayerJoinMessage) object;
            if (message.playerName != null && !message.playerName.isEmpty()) {
                playerNames.put(message.playerId, message.playerName);
            }
            if (localPlayerId == -1) {
                localPlayerId = message.playerId;
                playerNames.put(localPlayerId, localPlayerName);
                if (networkListener != null) networkListener.onPlayerJoined(message);
                return;
            }
            if (message.playerId == localPlayerId) return;

            playerCharacters.put(message.playerId, message.characterType);
            cachedRemotePlayerJoins.put(message.playerId, message);
            if (networkListener != null) networkListener.onPlayerJoined(message);

        } else if (object instanceof GameStartMessage) {
            GameStartMessage start = (GameStartMessage) object;
            cachedGameStart = start;
            currentLevelId = start.levelId != null ? start.levelId : "1-1";
            currentLevelDisplayName = start.levelDisplayName != null ? start.levelDisplayName : "";
            currentBiomeTheme = BiomeTheme.fromName(start.biome);
            currentWorldWidth = start.worldWidth > 0 ? start.worldWidth : Constants.WORLD_WIDTH;
            currentTargetTime = start.targetTime > 0f ? start.targetTime : 75f;
            if (networkListener != null) networkListener.onGameStartReceived();

        } else if (object instanceof GameStateMessage) {
            if (networkListener != null) networkListener.onGameStateReceived((GameStateMessage) object);

        } else if (object instanceof PlayerLeaveMessage) {
            PlayerLeaveMessage leave = (PlayerLeaveMessage) object;
            cachedRemotePlayerJoins.remove(leave.playerId);
            if (networkListener != null) networkListener.onPlayerLeft(leave);

        } else if (object instanceof PlatformStateMessage) {
            cachedPlatformState = (PlatformStateMessage) object;
            if (networkListener != null) networkListener.onPlatformStateReceived(cachedPlatformState);

        } else if (object instanceof SpikeStateMessage) {
            cachedSpikeState = (SpikeStateMessage) object;
            if (networkListener != null) networkListener.onSpikeStateReceived(cachedSpikeState);

        } else if (object instanceof CollectibleStateMessage) {
            cachedCollectibleState = (CollectibleStateMessage) object;
            if (networkListener != null) networkListener.onCollectibleStateReceived(cachedCollectibleState);

        } else if (object instanceof FinishFlagStateMessage) {
            cachedFinishFlagState = (FinishFlagStateMessage) object;
            if (networkListener != null) networkListener.onFinishFlagStateReceived(cachedFinishFlagState);

        } else if (object instanceof EnemyStateMessage) {
            cachedEnemyState = (EnemyStateMessage) object;
            if (networkListener != null) networkListener.onEnemyStateReceived(cachedEnemyState);

        } else if (object instanceof MovingPlatformStateMessage) {
            cachedMovingPlatformState = (MovingPlatformStateMessage) object;
            if (networkListener != null) networkListener.onMovingPlatformStateReceived(cachedMovingPlatformState);

        } else if (object instanceof LevelObjectsStateMessage) {
            cachedLevelObjectsState = (LevelObjectsStateMessage) object;
            if (networkListener != null) networkListener.onLevelObjectsStateReceived(cachedLevelObjectsState);

        } else if (object instanceof GameOverMessage) {
            if (networkListener != null) networkListener.onGameOverReceived((GameOverMessage) object);

        } else if (object instanceof GameTimerMessage) {
            if (networkListener != null) networkListener.onGameTimerReceived((GameTimerMessage) object);

        } else if (object instanceof PlayerRespawnMessage) {
            if (networkListener != null) networkListener.onPlayerRespawned((PlayerRespawnMessage) object);

        } else if (object instanceof PlayerPauseMessage) {
            if (networkListener != null) networkListener.onPlayerPauseChanged((PlayerPauseMessage) object);

        } else if (object instanceof PlayerCharacterMessage) {
            PlayerCharacterMessage pcm = (PlayerCharacterMessage) object;
            playerCharacters.put(pcm.playerId, pcm.characterType);
            if (networkListener != null) networkListener.onPlayerCharacterChanged(pcm);

        } else if (object instanceof PlayerNameMessage) {
            PlayerNameMessage pnm = (PlayerNameMessage) object;
            if (pnm.playerName != null) {
                playerNames.put(pnm.playerId, pnm.playerName);
            }
        } else if (object instanceof LobbyStateMessage) {
            LobbyStateMessage lsm = (LobbyStateMessage) object;
            if (lsm.selectedLevelId != null && !lsm.selectedLevelId.isEmpty()) {
                this.currentLevelId = lsm.selectedLevelId;
            }
            if (networkListener != null) {
                networkListener.onLobbyStateReceived(lsm);
                networkListener.onPlayerReadyStateReceived(lsm);
            }
        }
    }

    // ============================================================
    // GETTERS & DÉCONNEXION PROPRE
    // ============================================================

    public void setNetworkListener(NetworkListener listener) {
        this.networkListener = listener;
    }

    public void setLocalPlayerName(String name) {
        this.localPlayerName = PlayerProfileManager.sanitizePseudo(name);
    }

    public int getLocalPlayerId() {
        return localPlayerId;
    }

    public boolean isHost() {
        return isHost;
    }

    public boolean isConnected() {
        return isConnected;
    }

    public String getPlayerCharacter(int playerId) {
        return playerCharacters.getOrDefault(playerId, "beige");
    }

    public GameStartMessage getCachedGameStart() { return cachedGameStart; }
    public PlatformStateMessage getCachedPlatformState() { return cachedPlatformState; }
    public SpikeStateMessage getCachedSpikeState() { return cachedSpikeState; }
    public CollectibleStateMessage getCachedCollectibleState() { return cachedCollectibleState; }
    public FinishFlagStateMessage getCachedFinishFlagState() { return cachedFinishFlagState; }
    public EnemyStateMessage getCachedEnemyState() { return cachedEnemyState; }
    public MovingPlatformStateMessage getCachedMovingPlatformState() { return cachedMovingPlatformState; }
    public LevelObjectsStateMessage getCachedLevelObjectsState() { return cachedLevelObjectsState; }

    public Map<Integer, PlayerJoinMessage> getCachedRemotePlayerJoins() {
        return Collections.unmodifiableMap(cachedRemotePlayerJoins);
    }

    public void disconnect() {
        System.out.println("DISCONNECT appelé - Host: " + isHost + ", Connecté: " + isConnected);

        LanDiscoveryManager.getInstance().stopHostResponder();
        serverTimerStarted = false;
        serverRoundEnded = false;

        if (client != null) {
            try { client.stop(); client.close(); } catch (Exception ignored) {}
            client = null;
        }
        if (server != null) {
            try { server.stop(); server.close(); } catch (Exception ignored) {}
            server = null;
        }

        isConnected = false;
        isHost = false;
        soloMode = false;
        localPlayerId = -1;

        connectedPlayers.clear();
        serverPlayers.clear();
        playerReadyStates.clear();
        playerCharacters.clear();
        playerNames.clear();
        lastReceivedSequence.clear();
        playersWhoFinished.clear();
        cachedRemotePlayerJoins.clear();

        cachedGameStart = null;
        cachedPlatformState = null;
        cachedSpikeState = null;
        cachedCollectibleState = null;
        cachedFinishFlagState = null;
        cachedEnemyState = null;
        cachedMovingPlatformState = null;
        cachedLevelObjectsState = null;
    }
}
