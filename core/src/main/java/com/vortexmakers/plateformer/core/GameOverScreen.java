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
import com.vortexmakers.plateformer.network.NetworkManager;
import com.vortexmakers.plateformer.network.listeners.NetworkListener;
import com.vortexmakers.plateformer.network.messages.*;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.FontManager;

import java.util.*;

/**
 * GAMEOVERSCREEN - Fin de partie (Temps écoulé ou Équipe KO à 0 cœur).
 * Seul l'hôte peut cliquer sur "Réessayer" pour relancer immédiatement toute l'équipe.
 */
public class GameOverScreen implements Screen, NetworkListener {

    private final PlateformerGame game;
    private OrthographicCamera camera;
    private SpriteBatch batch;
    private Stage stage;
    private GlyphLayout layout;

    private BitmapFont titleFont;
    private BitmapFont smallFont;

    private Texture background;
    private Texture panelTex;
    private Texture btnMenuTex, btnMenuHovTex;
    private Texture btnRetryTex, btnRetryHovTex, btnDisabledTex;

    private final float timeElapsed;
    private final String gameOverReason; // "TIMEOUT" ou "ALL_KO"
    private final NetworkManager networkManager;
    private final java.util.List<PlayerScore> rankedPlayers;
    private boolean leaving = false;

    private static final int VW = 1080;
    private static final int VH = 720;

    private final int panelW = 680;
    private int panelH = 180;
    private float panelX, panelY;

    private static final float TITLE_Y = VH - 50f;
    private static final float SUB_Y = VH - 120f;
    private static final float BTN_Y = 75f;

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

    public GameOverScreen(PlateformerGame game, int localPlayerScore,
                          Map<Integer, Integer> remotePlayerScores, float timeElapsed) {
        this(game, localPlayerScore, remotePlayerScores, Collections.emptyMap(), timeElapsed, "TIMEOUT");
    }

    public GameOverScreen(PlateformerGame game, int localPlayerScore,
                          Map<Integer, Integer> remotePlayerScores, float timeElapsed, String reason) {
        this(game, localPlayerScore, remotePlayerScores, Collections.emptyMap(), timeElapsed, reason);
    }

    public GameOverScreen(PlateformerGame game, int localPlayerScore,
                          Map<Integer, Integer> remotePlayerScores,
                          Map<Integer, String> remotePlayerNames,
                          float timeElapsed, String reason) {
        this.game = game;
        this.networkManager = NetworkManager.getInstance();
        this.networkManager.setNetworkListener(this);
        this.timeElapsed = timeElapsed;
        this.gameOverReason = reason != null ? reason : "TIMEOUT";

        Map<Integer, PlayerScore> playerScoresMap = new HashMap<>();
        int localId = networkManager.getLocalPlayerId();
        String localPseudo = networkManager.getLocalPlayerName();
        String localLabel = (networkManager.isHost() && !networkManager.isSoloMode())
            ? localPseudo + " (Hote)"
            : localPseudo;
        playerScoresMap.put(localId, new PlayerScore(localId, localLabel, localPlayerScore));

        for (Map.Entry<Integer, Integer> e : remotePlayerScores.entrySet()) {
            int pid = e.getKey();
            String rName = (remotePlayerNames != null && remotePlayerNames.containsKey(pid))
                ? remotePlayerNames.get(pid)
                : networkManager.getPlayerName(pid);
            if (pid == 1 && !networkManager.isSoloMode() && !rName.contains("(Hote)")) {
                rName = rName + " (Hote)";
            }
            playerScoresMap.put(pid, new PlayerScore(pid, rName, e.getValue()));
        }

        rankedPlayers = new ArrayList<>(playerScoresMap.values());
        Collections.sort(rankedPlayers);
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

        camera = new OrthographicCamera();
        camera.setToOrtho(false, VW, VH);
        batch = new SpriteBatch();
        layout = new GlyphLayout();

        titleFont = FontManager.getInstance().getTitle();
        smallFont = FontManager.getInstance().getSmall();

        background = new Texture(Gdx.files.internal("Backgrounds/background_color_hills.png"));

        int maxDisplay = Math.min(rankedPlayers.size(), 5);
        panelH = Math.max(260, Math.min(420, 60 + 40 + (maxDisplay * 45) + 50));

        panelX = (VW - panelW) / 2f;
        float zoneTop = SUB_Y - 20f;
        float zoneBottom = BTN_Y + 90f;
        panelY = Math.max(zoneBottom, zoneBottom + (zoneTop - zoneBottom - panelH) / 2f);

        panelTex = roundRect(panelW, panelH, new Color(0.22f, 0.07f, 0.15f, 0.93f));
        btnMenuTex = roundRect(300, 66, new Color(1f, 0.71f, 0.78f, 1f));
        btnMenuHovTex = roundRect(300, 66, new Color(1f, 0.85f, 0.91f, 1f));
        btnRetryTex = roundRect(300, 66, new Color(0.50f, 0.85f, 0.50f, 1f));
        btnRetryHovTex = roundRect(300, 66, new Color(0.65f, 0.93f, 0.65f, 1f));
        btnDisabledTex = roundRect(300, 66, new Color(0.50f, 0.50f, 0.56f, 0.92f));

        stage = new Stage(new FitViewport(VW, VH));
        Gdx.input.setInputProcessor(stage);
        createButtonUI();

        AudioManager.getInstance().playGameOver();
    }

    private void createButtonUI() {
        TextButton.TextButtonStyle menuStyle = new TextButton.TextButtonStyle();
        menuStyle.font = smallFont;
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

        TextButton retryBtn;
        if (networkManager.isHost()) {
            TextButton.TextButtonStyle retryStyle = new TextButton.TextButtonStyle();
            retryStyle.font = smallFont;
            retryStyle.fontColor = Color.WHITE;
            retryStyle.up = new TextureRegionDrawable(new TextureRegion(btnRetryTex));
            retryStyle.over = new TextureRegionDrawable(new TextureRegion(btnRetryHovTex));
            retryStyle.down = new TextureRegionDrawable(new TextureRegion(btnRetryTex));

            retryBtn = new TextButton("Reessayer", retryStyle);
            retryBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent e, float x, float y) {
                    networkManager.hostStartLevel(networkManager.getCurrentLevelId());
                }
            });
            AudioManager.attachUiSounds(retryBtn);
        } else {
            TextButton.TextButtonStyle waitStyle = new TextButton.TextButtonStyle();
            waitStyle.font = smallFont;
            waitStyle.fontColor = new Color(0.90f, 0.90f, 0.95f, 1f);
            waitStyle.up = new TextureRegionDrawable(new TextureRegion(btnDisabledTex));

            retryBtn = new TextButton("En attente de l'hote...", waitStyle);
            retryBtn.setDisabled(true);
        }

        Table table = new Table();
        table.setFillParent(true);
        table.bottom().padBottom(40);
        table.add(menuBtn).width(300).height(66).padRight(30);
        table.add(retryBtn).width(300).height(66);
        stage.addActor(table);
    }

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0.2f, 0.1f, 0.15f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        com.vortexmakers.plateformer.utils.BackgroundRenderer.draw(batch, background);
        com.vortexmakers.plateformer.utils.BackgroundRenderer.draw(batch, background, 0.55f, 0.22f, 0.32f, 0.72f);

        stage.getViewport().apply();
        batch.setProjectionMatrix(stage.getViewport().getCamera().combined);
        batch.begin();

        boolean allKo = "ALL_KO".equalsIgnoreCase(gameOverReason);
        String title = allKo ? "EQUIPE KO !" : "TEMPS ECOULE !";
        String sub = allKo
            ? "Tous les joueurs ont perdu leurs 3 coeurs..."
            : "Vous n'avez pas termine a temps...";

        titleFont.setColor(0f, 0f, 0f, 0.55f);
        layout.setText(titleFont, title);
        float tx = (VW - layout.width) / 2f;
        titleFont.draw(batch, title, tx + 4, TITLE_Y + 4);
        titleFont.setColor(1f, 0.55f, 0.65f, 1f);
        titleFont.draw(batch, title, tx, TITLE_Y);

        smallFont.setColor(0.92f, 0.82f, 0.85f, 1f);
        layout.setText(smallFont, sub);
        smallFont.draw(batch, sub, (VW - layout.width) / 2f, SUB_Y);

        batch.setColor(0f, 0f, 0f, 0.4f);
        batch.draw(panelTex, panelX + 5, panelY - 5, panelW, panelH);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.draw(panelTex, panelX, panelY, panelW, panelH);

        renderScoresInsidePanel();

        batch.end();

        stage.act(delta);
        stage.draw();
    }

    private void renderScoresInsidePanel() {
        float innerLeft = panelX + 40f;
        float innerRight = panelX + panelW - 40f;
        float lineH = 45f;
        float curY = panelY + panelH - 25f;

        BitmapFont bodyFont = FontManager.getInstance().getBody();
        bodyFont.setColor(1f, 0.92f, 0.4f, 1f);
        layout.setText(bodyFont, "SCORES FINAUX");
        bodyFont.draw(batch, "SCORES FINAUX", panelX + (panelW - layout.width) / 2f, curY);
        curY -= 45f;

        smallFont.setColor(Color.ORANGE);
        String timeStr = "Temps ecoule : " + formatTime((int) timeElapsed);
        layout.setText(smallFont, timeStr);
        smallFont.draw(batch, timeStr, panelX + (panelW - layout.width) / 2f, curY);
        curY -= 20f;

        smallFont.setColor(new Color(0.4f, 0.2f, 0.3f, 0.8f));
        String sep = "-----------------------------------------";
        layout.setText(smallFont, sep);
        smallFont.draw(batch, sep, panelX + (panelW - layout.width) / 2f, curY);
        curY -= 35f;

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

            smallFont.setColor(rankColor);
            smallFont.draw(batch, rankLabel, innerLeft, curY);

            layout.setText(smallFont, ps.playerName);
            smallFont.draw(batch, ps.playerName, panelX + panelW / 2f - layout.width / 2f, curY);

            String scoreStr = ps.score + " pts";
            layout.setText(smallFont, scoreStr);
            smallFont.draw(batch, scoreStr, innerRight - layout.width, curY);

            curY -= lineH;
        }

        if (curY > panelY + 20f) {
            smallFont.setColor(Color.ORANGE);
            String enc = "Reessayez pour prendre votre revanche !";
            layout.setText(smallFont, enc);
            smallFont.draw(batch, enc, panelX + (panelW - layout.width) / 2f, panelY + 35f);
        }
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

    private String formatTime(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    // ============================================================
    // CALLBACKS RÉSEAU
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
        titleFont = null; smallFont = null;
        if (background != null) background.dispose();
        if (panelTex != null) panelTex.dispose();
        if (btnMenuTex != null) btnMenuTex.dispose();
        if (btnMenuHovTex != null) btnMenuHovTex.dispose();
        if (btnRetryTex != null) btnRetryTex.dispose();
        if (btnRetryHovTex != null) btnRetryHovTex.dispose();
        if (btnDisabledTex != null) btnDisabledTex.dispose();
    }
}
