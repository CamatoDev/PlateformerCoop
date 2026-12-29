package com.vortexmakers.plateformer.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.vortexmakers.plateformer.levels.LevelManager;
import com.vortexmakers.plateformer.levels.ProgressionManager;
import com.vortexmakers.plateformer.network.NetworkManager;
import com.vortexmakers.plateformer.network.listeners.NetworkListener;
import com.vortexmakers.plateformer.network.messages.*;
import com.vortexmakers.plateformer.utils.AssetManager;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.FontManager;
import com.vortexmakers.plateformer.utils.ParticleSystem;

import java.util.*;

/**
 * LEVELWINSCREEN - Écran de victoire avec podium et enchaînement multijoueur vers le niveau suivant.
 * Seul l'hôte peut lancer le niveau suivant ; tous les clients connectés suivent automatiquement.
 */
public class LevelWinScreen implements Screen, NetworkListener {

    private final PlateformerGame game;
    private OrthographicCamera camera;
    private SpriteBatch batch;
    private Stage stage;
    private final GlyphLayout layout;

    private BitmapFont titleFont;
    private BitmapFont podiumFont;
    private BitmapFont buttonFont;

    private Texture background;
    private Texture panelTex;
    private Texture btnMenuTex, btnMenuHovTex;
    private Texture btnNextTex, btnNextHovTex, btnDisabledTex;

    private final java.util.List<PlayerScore> rankedPlayers;
    private final NetworkManager networkManager;
    private final ProgressionManager.VictorySummary victorySummary;
    private ParticleSystem confettiParticles;
    private float animTimer = 0f;
    private boolean leaving = false;

    private static final int VW = 1080;
    private static final int VH = 720;

    private static final int PANEL_W = 730;
    private static final int PANEL_H = 415;
    private static final float PANEL_X = (VW - PANEL_W) / 2f;
    private static final float PANEL_Y = 122f;

    private static final Color COLOR_GOLD   = new Color(1.00f, 0.84f, 0.00f, 1f);
    private static final Color COLOR_SILVER = new Color(0.80f, 0.80f, 0.80f, 1f);
    private static final Color COLOR_BRONZE = new Color(0.85f, 0.52f, 0.22f, 1f);
    private static final Color COLOR_OTHER  = new Color(0.92f, 0.92f, 0.92f, 1f);

    private static class PlayerScore implements Comparable<PlayerScore> {
        int playerId;
        String playerName;
        int score;

        PlayerScore(int id, String name, int score) {
            this.playerId = id;
            this.playerName = name;
            this.score = score;
        }

        @Override
        public int compareTo(PlayerScore other) {
            return Integer.compare(other.score, this.score);
        }
    }

    public LevelWinScreen(PlateformerGame game, int localPlayerScore,
                          Map<Integer, Integer> remotePlayerScores) {
        this(game, localPlayerScore, remotePlayerScores, Collections.emptyMap(), 0, 3,
            NetworkManager.getInstance().getServerGameTimer());
    }

    public LevelWinScreen(PlateformerGame game, int localPlayerScore,
                          Map<Integer, Integer> remotePlayerScores,
                          Map<Integer, String> remotePlayerNames,
                          int gemsCollected, int totalGems, float elapsedTime) {
        this.game = game;
        this.networkManager = NetworkManager.getInstance();
        this.networkManager.setNetworkListener(this);
        this.layout = new GlyphLayout();

        Map<Integer, PlayerScore> playerScores = new HashMap<>();
        int localId = networkManager.getLocalPlayerId();
        String localPseudo = networkManager.getLocalPlayerName();
        String localLabel = (networkManager.isHost() && !networkManager.isSoloMode())
            ? localPseudo + " (Hote)"
            : localPseudo;
        playerScores.put(localId, new PlayerScore(localId, localLabel, localPlayerScore));

        for (Map.Entry<Integer, Integer> e : remotePlayerScores.entrySet()) {
            int pid = e.getKey();
            String rName = (remotePlayerNames != null && remotePlayerNames.containsKey(pid))
                ? remotePlayerNames.get(pid)
                : networkManager.getPlayerName(pid);
            if (pid == 1 && !networkManager.isSoloMode() && !rName.contains("(Hote)")) {
                rName = rName + " (Hote)";
            }
            playerScores.put(pid, new PlayerScore(pid, rName, e.getValue()));
        }

        rankedPlayers = new ArrayList<>(playerScores.values());
        Collections.sort(rankedPlayers);

        float safeElapsed = elapsedTime > 0.01f ? elapsedTime : Math.max(1f, networkManager.getServerGameTimer());
        this.victorySummary = ProgressionManager.getInstance().recordLevelVictory(
            networkManager.getCurrentLevelId(),
            localPlayerScore,
            gemsCollected,
            Math.max(3, totalGems),
            safeElapsed,
            networkManager.getCurrentTargetTime()
        );
    }

    private Texture roundRect(int w, int h, Color color) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        px.setColor(color);
        int r = Math.min(h / 2, 24);
        px.fillRectangle(r, 0, w - 2 * r, h);
        px.fillRectangle(0, r, w, h - 2 * r);
        px.fillCircle(r, r, r);
        px.fillCircle(w - r, r, r);
        px.fillCircle(r, h - r, r);
        px.fillCircle(w - r, h - r, r);
        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        return t;
    }

    @Override
    public void show() {
        FontManager.getInstance().load();
        if (!AssetManager.getInstance().areAssetsLoaded()) {
            AssetManager.getInstance().loadAssets();
        }

        camera = new OrthographicCamera();
        camera.setToOrtho(false, VW, VH);
        batch = new SpriteBatch();

        titleFont = FontManager.getInstance().getTitle();
        podiumFont = FontManager.getInstance().getSmall();
        buttonFont = FontManager.getInstance().getSmall();

        background = new Texture(Gdx.files.internal("Backgrounds/background_color_hills.png"));
        panelTex = roundRect(PANEL_W, PANEL_H, new Color(0.45f, 0.82f, 0.38f, 0.94f));
        btnMenuTex = roundRect(280, 65, new Color(1f, 0.71f, 0.78f, 1f));
        btnMenuHovTex = roundRect(280, 65, new Color(1f, 0.85f, 0.91f, 1f));
        btnNextTex = roundRect(280, 65, new Color(0.45f, 0.78f, 0.98f, 1f));
        btnNextHovTex = roundRect(280, 65, new Color(0.62f, 0.86f, 1f, 1f));
        btnDisabledTex = roundRect(280, 65, new Color(0.68f, 0.68f, 0.74f, 0.92f));

        stage = new Stage(new FitViewport(VW, VH));
        Gdx.input.setInputProcessor(stage);
        createButtonUI();
        confettiParticles = new ParticleSystem();

        AudioManager.getInstance().playVictory();
    }

    private void createButtonUI() {
        // 1. Bouton "Retour au menu"
        TextButton.TextButtonStyle menuStyle = new TextButton.TextButtonStyle();
        menuStyle.font = buttonFont;
        menuStyle.fontColor = Color.WHITE;
        menuStyle.up = new TextureRegionDrawable(new TextureRegion(btnMenuTex));
        menuStyle.over = new TextureRegionDrawable(new TextureRegion(btnMenuHovTex));
        menuStyle.down = new TextureRegionDrawable(new TextureRegion(btnMenuTex));

        String backLabel = networkManager.isSoloMode() ? "Carte des mondes" : "Retour au menu";
        TextButton menuBtn = new TextButton(backLabel, menuStyle);
        menuBtn.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { returnToMenu(); }
        });
        AudioManager.attachUiSounds(menuBtn);

        // 2. Bouton "Niveau suivant" (actif pour l'hôte, "En attente de l'hote..." pour les clients)
        TextButton nextBtn;
        String currentLevelId = networkManager.getCurrentLevelId();
        final boolean hasNext = LevelManager.getInstance().hasNextLevel(currentLevelId);
        final String targetLevelId = hasNext
            ? LevelManager.getInstance().getNextLevelId(currentLevelId)
            : LevelManager.getInstance().getFirstLevelId();

        if (networkManager.isHost()) {
            TextButton.TextButtonStyle nextStyle = new TextButton.TextButtonStyle();
            nextStyle.font = buttonFont;
            nextStyle.fontColor = Color.WHITE;
            nextStyle.up = new TextureRegionDrawable(new TextureRegion(btnNextTex));
            nextStyle.over = new TextureRegionDrawable(new TextureRegion(btnNextHovTex));
            nextStyle.down = new TextureRegionDrawable(new TextureRegion(btnNextTex));

            String label = hasNext ? "Niveau suivant >" : "Rejouer (1-1)";
            nextBtn = new TextButton(label, nextStyle);
            nextBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent e, float x, float y) {
                    networkManager.hostStartLevel(targetLevelId);
                }
            });
            AudioManager.attachUiSounds(nextBtn);
        } else {
            TextButton.TextButtonStyle waitStyle = new TextButton.TextButtonStyle();
            waitStyle.font = buttonFont;
            waitStyle.fontColor = new Color(0.92f, 0.92f, 0.95f, 1f);
            waitStyle.up = new TextureRegionDrawable(new TextureRegion(btnDisabledTex));

            nextBtn = new TextButton("En attente de l'hote...", waitStyle);
            nextBtn.setDisabled(true);
        }

        Table table = new Table();
        table.setFillParent(true);
        table.bottom().padBottom(32);
        table.add(menuBtn).width(280).height(64).padRight(28);
        table.add(nextBtn).width(280).height(64);
        stage.addActor(table);
    }

    @Override
    public void render(float delta) {
        animTimer += delta;
        Gdx.gl.glClearColor(0.4f, 0.7f, 0.3f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        com.vortexmakers.plateformer.utils.BackgroundRenderer.draw(batch, background, 0.82f, 0.96f, 0.72f, 1f);

        stage.getViewport().apply();
        batch.setProjectionMatrix(stage.getViewport().getCamera().combined);
        batch.begin();

        batch.setColor(0f, 0f, 0f, 0.30f);
        batch.draw(panelTex, PANEL_X + 5, PANEL_Y - 5, PANEL_W, PANEL_H);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.draw(panelTex, PANEL_X, PANEL_Y, PANEL_W, PANEL_H);

        String title = "VICTOIRE !";
        titleFont.setColor(0f, 0f, 0f, 0.5f);
        layout.setText(titleFont, title);
        float tx = (VW - layout.width) / 2f;
        titleFont.draw(batch, title, tx + 4, VH - 36 + 4);
        titleFont.setColor(1f, 0.97f, 0.45f, 1f);
        titleFont.draw(batch, title, tx, VH - 36);

        renderPodiumInsidePanel();

        if (confettiParticles != null) {
            confettiParticles.updateConfetti(delta, VW, VH);
            confettiParticles.render(batch);
        }

        batch.end();

        stage.act(delta);
        stage.draw();
    }

    private void renderPodiumInsidePanel() {
        float innerLeft = PANEL_X + 46f;
        float innerRight = PANEL_X + PANEL_W - 46f;
        float curY = PANEL_Y + PANEL_H - 18f;

        String header = networkManager.getCurrentLevelDisplayName();
        if (header == null || header.isEmpty()) header = "PODIUM DU NIVEAU";
        BitmapFont bodyFont = FontManager.getInstance().getBody();
        bodyFont.setColor(new Color(0.10f, 0.40f, 0.08f, 1f));
        layout.setText(bodyFont, header);
        bodyFont.draw(batch, header, PANEL_X + (PANEL_W - layout.width) / 2f, curY);
        curY -= 34f;

        // Affichage des 3 Étoiles d'objectifs (Complétion, 3 Gemmes, Chrono)
        renderVictoryStars(curY);
        curY -= 114f;

        // Mention nouveau record ou nouvelles étoiles gagnées
        if (victorySummary != null && (victorySummary.isNewBestTime || victorySummary.newlyEarnedStars > 0)) {
            String recMsg = "";
            if (victorySummary.newlyEarnedStars > 0) {
                recMsg += "+" + victorySummary.newlyEarnedStars + " ETOILE"
                    + (victorySummary.newlyEarnedStars > 1 ? "S ! " : " ! ");
            }
            if (victorySummary.isNewBestTime) {
                recMsg += "NOUVEAU RECORD CHRONO (" + formatTime((int) victorySummary.completionTime) + ") !";
            }
            podiumFont.setColor(new Color(1f, 0.97f, 0.48f, 1f));
            layout.setText(podiumFont, recMsg.trim());
            podiumFont.draw(batch, recMsg.trim(), PANEL_X + (PANEL_W - layout.width) / 2f, curY);
        }
        curY -= 20f;

        podiumFont.setColor(new Color(0.24f, 0.56f, 0.20f, 0.85f));
        String sep = "----------------------------------------------";
        layout.setText(podiumFont, sep);
        podiumFont.draw(batch, sep, PANEL_X + (PANEL_W - layout.width) / 2f, curY);
        curY -= 24f;

        float lineH = 34f;
        int maxDisplay = Math.min(rankedPlayers.size(), 5);
        for (int i = 0; i < maxDisplay; i++) {
            PlayerScore ps = rankedPlayers.get(i);
            Color rankColor;
            String rankLabel;
            switch (i) {
                case 0: rankColor = COLOR_GOLD;   rankLabel = "1er"; break;
                case 1: rankColor = COLOR_SILVER; rankLabel = "2e";  break;
                case 2: rankColor = COLOR_BRONZE; rankLabel = "3e";  break;
                default: rankColor = COLOR_OTHER; rankLabel = (i + 1) + "e"; break;
            }

            podiumFont.setColor(rankColor);
            podiumFont.draw(batch, rankLabel, innerLeft, curY);

            layout.setText(podiumFont, ps.playerName);
            podiumFont.draw(batch, ps.playerName, PANEL_X + PANEL_W / 2f - layout.width / 2f, curY);

            String scoreStr = ps.score + " pts";
            layout.setText(podiumFont, scoreStr);
            podiumFont.draw(batch, scoreStr, innerRight - layout.width, curY);

            curY -= lineH;
            if (curY < PANEL_Y + 14f) break;
        }
    }

    private void renderVictoryStars(float topAnchorY) {
        Texture starTex = AssetManager.getInstance().getStarTexture();
        if (starTex == null || victorySummary == null) return;

        boolean[] earned = new boolean[]{
            victorySummary.runEarnedFinish,
            victorySummary.runEarnedGems,
            victorySummary.runEarnedTime
        };
        String[] labels = new String[]{
            "Arrivee",
            "Gemmes " + victorySummary.gemsCollected + "/" + victorySummary.totalGems,
            formatTime((int) victorySummary.completionTime) + " / " + formatTime((int) victorySummary.targetTime)
        };

        float colSpacing = 210f;
        float centerX = PANEL_X + PANEL_W / 2f;
        float starBaseSize = 54f;

        for (int i = 0; i < 3; i++) {
            float cx = centerX + (i - 1) * colSpacing;
            float pulse = earned[i] ? (float) Math.sin(animTimer * 4.2f + i * 0.9f) * 3.2f : 0f;
            float size = starBaseSize + pulse;
            float sx = cx - size / 2f;
            float sy = topAnchorY - 58f - pulse / 2f;

            if (earned[i]) {
                batch.setColor(0f, 0f, 0f, 0.22f);
                batch.draw(starTex, sx + 2f, sy - 3f, size, size);
                batch.setColor(1f, 1f, 1f, 1f);
            } else {
                batch.setColor(0.12f, 0.30f, 0.10f, 0.45f);
            }
            batch.draw(starTex, sx, sy, size, size);
            batch.setColor(1f, 1f, 1f, 1f);

            podiumFont.setColor(earned[i]
                ? new Color(1f, 0.98f, 0.80f, 1f)
                : new Color(0.18f, 0.40f, 0.14f, 0.95f));
            layout.setText(podiumFont, labels[i]);
            podiumFont.draw(batch, labels[i], cx - layout.width / 2f, topAnchorY - 68f);
        }
    }

    private String formatTime(int seconds) {
        int s = Math.max(0, seconds);
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    private void returnToMenu() {
        if (leaving) return;
        leaving = true;
        final boolean wasSolo = networkManager.isSoloMode();
        networkManager.setNetworkListener(null);
        if (networkManager.isConnected() || networkManager.isHost()) networkManager.disconnect();
        new Thread(() -> {
            try {
                Thread.sleep(200);
                Gdx.app.postRunnable(() -> game.setScreen(
                    wasSolo ? new WorldSelectScreen(game) : new TitleScreen(game)
                ));
            } catch (InterruptedException ignored) {}
        }).start();
    }

    // ============================================================
    // CALLBACKS RÉSEAU (Suivi automatique du lancement par l'hôte)
    // ============================================================
    @Override
    public void onGameStartReceived() {
        Gdx.app.postRunnable(() -> {
            if (leaving) return;
            leaving = true;
            game.setScreen(new GameScreen(game, networkManager, networkManager.getLocalCharacter()));
        });
    }

    @Override
    public void onDisconnectedFromServer() {
        Gdx.app.postRunnable(() -> {
            if (leaving) return;
            leaving = true;
            game.setScreen(new TitleScreen(game));
        });
    }

    @Override public void onPlayerJoined(PlayerJoinMessage message) {}
    @Override public void onPlayerCharacterChanged(PlayerCharacterMessage message) {}
    @Override public void onLobbyStateReceived(LobbyStateMessage message) {}
    @Override public void onPlayerLeft(PlayerLeaveMessage message) {}
    @Override public void onGameStateReceived(GameStateMessage message) {}
    @Override public void onPlatformStateReceived(PlatformStateMessage message) {}
    @Override public void onCollectibleStateReceived(CollectibleStateMessage message) {}
    @Override public void onGameTimerReceived(GameTimerMessage message) {}
    @Override public void onSpikeStateReceived(SpikeStateMessage message) {}
    @Override public void onPlayerRespawned(PlayerRespawnMessage message) {}
    @Override public void onFinishFlagStateReceived(FinishFlagStateMessage message) {}
    @Override public void onConnectedToServer() {}
    @Override public void onConnectionFailed(String reason) {}
    @Override public void onPlayerReadyStateReceived(LobbyStateMessage message) {}

    @Override public void resize(int w, int h) { stage.getViewport().update(w, h, true); }
    @Override public void pause() {}
    @Override public void resume() {}
    @Override public void hide() {}

    @Override
    public void dispose() {
        if (batch != null) batch.dispose();
        if (stage != null) stage.dispose();
        titleFont = null; podiumFont = null; buttonFont = null;
        if (background != null) background.dispose();
        if (panelTex != null) panelTex.dispose();
        if (btnMenuTex != null) btnMenuTex.dispose();
        if (btnMenuHovTex != null) btnMenuHovTex.dispose();
        if (btnNextTex != null) btnNextTex.dispose();
        if (btnNextHovTex != null) btnNextHovTex.dispose();
        if (btnDisabledTex != null) btnDisabledTex.dispose();
        if (confettiParticles != null) { confettiParticles.dispose(); confettiParticles = null; }
    }
}
