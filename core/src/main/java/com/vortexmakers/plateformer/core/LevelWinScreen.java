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
import com.vortexmakers.plateformer.network.NetworkManager;
import com.vortexmakers.plateformer.network.listeners.NetworkListener;
import com.vortexmakers.plateformer.network.messages.*;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.FontManager;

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
    private boolean leaving = false;

    private static final int VW = 1080;
    private static final int VH = 720;

    private static final int PANEL_W = 700;
    private static final int PANEL_H = 370;
    private static final float PANEL_X = (VW - PANEL_W) / 2f;
    private static final float PANEL_Y = 140f;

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
        this.game = game;
        this.networkManager = NetworkManager.getInstance();
        this.networkManager.setNetworkListener(this);
        this.layout = new GlyphLayout();

        Map<Integer, PlayerScore> playerScores = new HashMap<>();
        int localId = networkManager.getLocalPlayerId();
        playerScores.put(localId, new PlayerScore(
            localId,
            networkManager.isHost() ? "Vous (Hote)" : "Vous",
            localPlayerScore
        ));

        for (Map.Entry<Integer, Integer> e : remotePlayerScores.entrySet()) {
            playerScores.put(e.getKey(), new PlayerScore(
                e.getKey(), "Joueur " + e.getKey(), e.getValue()
            ));
        }

        rankedPlayers = new ArrayList<>(playerScores.values());
        Collections.sort(rankedPlayers);
    }

    private Texture roundRect(int w, int h, Color color) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setColor(color);
        int r = Math.min(h / 2, 24);
        px.fillRectangle(r, 0, w - 2 * r, h);
        px.fillRectangle(0, r, w, h - 2 * r);
        px.fillCircle(r, r, r);
        px.fillCircle(w - r, r, r);
        px.fillCircle(r, h - r, r);
        px.fillCircle(w - r, h - r, r);
        Texture t = new Texture(px);
        px.dispose();
        return t;
    }

    @Override
    public void show() {
        FontManager.getInstance().load();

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

        TextButton menuBtn = new TextButton("Retour au menu", menuStyle);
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
        table.bottom().padBottom(42);
        table.add(menuBtn).width(280).height(65).padRight(28);
        table.add(nextBtn).width(280).height(65);
        stage.addActor(table);
    }

    @Override
    public void render(float delta) {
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
        titleFont.draw(batch, title, tx + 4, VH - 52 + 4);
        titleFont.setColor(1f, 0.97f, 0.45f, 1f);
        titleFont.draw(batch, title, tx, VH - 52);

        renderPodiumInsidePanel();

        batch.end();

        stage.act(delta);
        stage.draw();
    }

    private void renderPodiumInsidePanel() {
        float innerLeft = PANEL_X + 50f;
        float innerRight = PANEL_X + PANEL_W - 50f;
        float lineH = 52f;
        float curY = PANEL_Y + PANEL_H - 22f;

        String header = "PODIUM - " + networkManager.getCurrentLevelDisplayName();
        BitmapFont bodyFont = FontManager.getInstance().getBody();
        bodyFont.setColor(new Color(0.12f, 0.45f, 0.08f, 1f));
        layout.setText(bodyFont, header);
        bodyFont.draw(batch, header, PANEL_X + (PANEL_W - layout.width) / 2f, curY);
        curY -= 46f;

        podiumFont.setColor(new Color(0.3f, 0.65f, 0.25f, 0.8f));
        String sep = "------------------------------------------";
        layout.setText(podiumFont, sep);
        podiumFont.draw(batch, sep, PANEL_X + (PANEL_W - layout.width) / 2f, curY);
        curY -= 28f;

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

    private void returnToMenu() {
        if (leaving) return;
        leaving = true;
        networkManager.setNetworkListener(null);
        if (networkManager.isConnected()) networkManager.disconnect();
        new Thread(() -> {
            try {
                Thread.sleep(200);
                Gdx.app.postRunnable(() -> game.setScreen(new TitleScreen(game)));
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
    }
}
