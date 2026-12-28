package com.vortexmakers.plateformer.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.vortexmakers.plateformer.levels.LevelDefinition;
import com.vortexmakers.plateformer.levels.LevelManager;
import com.vortexmakers.plateformer.levels.ProgressionManager;
import com.vortexmakers.plateformer.network.NetworkManager;
import com.vortexmakers.plateformer.network.listeners.NetworkListener;
import com.vortexmakers.plateformer.network.messages.*;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.BackgroundRenderer;
import com.vortexmakers.plateformer.utils.FontManager;
import com.vortexmakers.plateformer.utils.PlayerProfileManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * WORLDSELECTSCREEN - Carte de sélection des Mondes & Niveaux (Mode Solo 1-Clic).
 * Permet également d'éditer son Pseudo, de choisir son personnage et d'observer ses Étoiles & Gemmes.
 */
public class WorldSelectScreen implements Screen, NetworkListener {

    private static final int VW = 1080;
    private static final int VH = 720;

    private final PlateformerGame game;
    private final NetworkManager networkManager;
    private SpriteBatch batch;
    private Stage stage;
    private final Array<Texture> ownedTextures = new Array<>();

    private Texture bgGrassTex;
    private Texture bgSandTex;
    private Texture bgSnowTex;
    private Texture starTex;
    private Texture coinTex;
    private Texture gemTex;
    private final Map<String, Texture> charPortraits = new HashMap<>();

    private int selectedWorldId = 1;
    private String selectedCharacter = "beige";
    private TextField pseudoField;
    private final Map<String, Button> charButtons = new HashMap<>();
    private final Map<Integer, TextButton> worldTabButtons = new HashMap<>();
    private Table cardsContainer;
    private Label statusLabel;

    private boolean launchingSolo = false;
    private boolean gameStarted = false;

    public WorldSelectScreen(PlateformerGame game) {
        this.game = game;
        this.networkManager = NetworkManager.getInstance();
        this.selectedCharacter = PlayerProfileManager.getInstance().getFavoriteCharacter();
    }

    private Texture makeRoundRect(int w, int h, int radius, Color c) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        px.setColor(c);
        int r = Math.min(radius, Math.min(w, h) / 2);
        px.fillRectangle(r, 0, w - 2 * r, h);
        px.fillRectangle(0, r, w, h - 2 * r);
        px.fillCircle(r, r, r);
        px.fillCircle(w - r, r, r);
        px.fillCircle(r, h - r, r);
        px.fillCircle(w - r, h - r, r);
        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        ownedTextures.add(t);
        return t;
    }

    private Texture loadOwned(String path) {
        Texture t = new Texture(Gdx.files.internal(path));
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        ownedTextures.add(t);
        return t;
    }

    private TextureRegionDrawable drawable(Texture t) {
        return new TextureRegionDrawable(new TextureRegion(t));
    }

    @Override
    public void show() {
        FontManager.getInstance().load();
        LevelManager.getInstance().loadLevels();
        ProgressionManager.getInstance().load();
        AudioManager.getInstance().playMenuMusic();

        batch = new SpriteBatch();
        stage = new Stage(new FitViewport(VW, VH));
        Gdx.input.setInputProcessor(stage);

        bgGrassTex = loadOwned("Backgrounds/background_color_hills.png");
        bgSandTex  = loadOwned("Backgrounds/background_color_desert.png");
        bgSnowTex  = loadOwned("Backgrounds/background_fade_hills.png");
        starTex    = loadOwned("Tiles/star.png");
        coinTex    = loadOwned("Tiles/hud_coin.png");
        gemTex     = loadOwned("Tiles/gem_blue.png");

        for (String c : new String[]{"beige", "green", "pink", "purple", "yellow"}) {
            String p = "Tiles/hud_player_" + c + ".png";
            if (Gdx.files.internal(p).exists()) {
                charPortraits.put(c, loadOwned(p));
            }
        }

        buildUI();
        selectWorld(selectedWorldId);
    }

    private Color charColor(String ch) {
        switch (ch) {
            case "green":  return new Color(0.45f, 0.82f, 0.52f, 1f);
            case "pink":   return new Color(1.00f, 0.62f, 0.75f, 1f);
            case "purple": return new Color(0.74f, 0.58f, 0.95f, 1f);
            case "yellow": return new Color(0.96f, 0.82f, 0.28f, 1f);
            default:       return new Color(0.88f, 0.73f, 0.50f, 1f);
        }
    }

    private void buildUI() {
        FontManager fm = FontManager.getInstance();
        BitmapFont subtitleFont = fm.getSubtitle();
        BitmapFont bodyFont = fm.getBody();
        BitmapFont smallFont = fm.getSmall();

        Table root = new Table();
        root.setFillParent(true);
        root.top().pad(14, 22, 12, 22);
        stage.addActor(root);

        // ============================================================
        // 1. BARRE SUPÉRIEURE : Retour | Pseudo | Choix Perso | Étoiles
        // ============================================================
        Table topBar = new Table();
        topBar.setBackground(drawable(makeRoundRect(1036, 64, 24, new Color(0.18f, 0.12f, 0.32f, 0.84f))));
        topBar.pad(8, 14, 8, 14);

        TextButton backBtn = makeTextButton("< Menu", smallFont, 126, 44,
            new Color(0.62f, 0.58f, 0.78f, 1f), new Color(0.75f, 0.72f, 0.90f, 1f));
        backBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (launchingSolo) return;
                saveProfileInputs();
                game.setScreen(new TitleScreen(game));
            }
        });
        topBar.add(backBtn).width(126).height(44).padRight(14);

        // Champ Pseudo
        Label.LabelStyle whiteSmall = new Label.LabelStyle(smallFont, new Color(0.92f, 0.90f, 1f, 1f));
        topBar.add(new Label("Pseudo :", whiteSmall)).padRight(8);

        Pixmap cursorPx = new Pixmap(2, 24, Pixmap.Format.RGBA8888);
        cursorPx.setColor(Color.WHITE);
        cursorPx.fill();
        Texture cursorTex = new Texture(cursorPx);
        cursorPx.dispose();
        ownedTextures.add(cursorTex);

        TextField.TextFieldStyle tfStyle = new TextField.TextFieldStyle();
        tfStyle.font = smallFont;
        tfStyle.fontColor = new Color(1f, 0.96f, 0.75f, 1f);
        tfStyle.background = drawable(makeRoundRect(175, 40, 14, new Color(0.10f, 0.07f, 0.20f, 0.95f)));
        tfStyle.background.setLeftWidth(12f);
        tfStyle.background.setRightWidth(10f);
        tfStyle.cursor = drawable(cursorTex);
        tfStyle.selection = drawable(makeRoundRect(4, 24, 2, new Color(0.55f, 0.45f, 0.90f, 0.55f)));

        pseudoField = new TextField(PlayerProfileManager.getInstance().getPseudo(), tfStyle);
        pseudoField.setMaxLength(PlayerProfileManager.MAX_PSEUDO_LENGTH);
        pseudoField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                PlayerProfileManager.getInstance().setPseudo(pseudoField.getText());
            }
        });
        topBar.add(pseudoField).width(175).height(40).padRight(16);

        // Mini-boutons de choix du personnage
        topBar.add(new Label("Heros :", whiteSmall)).padRight(6);
        for (final String ch : new String[]{"beige", "green", "pink", "purple", "yellow"}) {
            Color base = charColor(ch);
            Button.ButtonStyle bs = new Button.ButtonStyle();
            bs.up = drawable(makeRoundRect(44, 44, 14, new Color(base.r * 0.65f, base.g * 0.65f, base.b * 0.65f, 0.85f)));
            bs.over = drawable(makeRoundRect(44, 44, 14, base));
            bs.checked = drawable(makeRoundRect(44, 44, 14, new Color(1f, 0.95f, 0.60f, 1f)));

            Button b = new Button(bs);
            Texture portrait = charPortraits.get(ch);
            if (portrait != null) {
                b.add(new Image(new TextureRegion(portrait))).size(34, 34);
            }
            b.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    AudioManager.getInstance().playSwitch();
                    selectedCharacter = ch;
                    PlayerProfileManager.getInstance().setFavoriteCharacter(ch);
                    refreshCharSelection();
                }
            });
            AudioManager.attachHoverSound(b);
            charButtons.put(ch, b);
            topBar.add(b).size(44, 44).padRight(5);
        }
        refreshCharSelection();

        topBar.add().expandX();

        // Compteur global d'étoiles et pièces
        ProgressionManager pm = ProgressionManager.getInstance();
        int maxAvailStars = Math.max(9, LevelManager.getInstance().getOrderedLevelIds().size() * 3);
        Table statsPill = new Table();
        statsPill.setBackground(drawable(makeRoundRect(188, 42, 18, new Color(0.30f, 0.20f, 0.50f, 0.95f))));
        statsPill.pad(4, 10, 4, 10);
        statsPill.add(new Image(starTex)).size(24, 24).padRight(4);
        Label.LabelStyle goldSmall = new Label.LabelStyle(smallFont, new Color(1f, 0.94f, 0.50f, 1f));
        statsPill.add(new Label(pm.getTotalStars() + "/" + maxAvailStars, goldSmall)).padRight(12);
        statsPill.add(new Image(coinTex)).size(22, 22).padRight(4);
        statsPill.add(new Label(String.valueOf(pm.getTotalCoinsBank()), goldSmall));
        topBar.add(statsPill).height(42);

        root.add(topBar).width(1036).height(64).padBottom(12);
        root.row();

        // ============================================================
        // 2. TITRE & ONGLETS DES 3 MONDES
        // ============================================================
        Label.LabelStyle headerStyle = new Label.LabelStyle(subtitleFont, new Color(1f, 0.97f, 0.78f, 1f));
        root.add(new Label("CARTE DES MONDES - AVENTURE SOLO", headerStyle)).padBottom(8);
        root.row();

        Table worldTabs = new Table();
        String[] worldNames = {
            "Monde 1 : Plaines (" + pm.getWorldStars(1) + "/9)",
            "Monde 2 : Dunes (Bientot)",
            "Monde 3 : Glaces (Bientot)"
        };
        Color[] worldCols = {
            new Color(0.42f, 0.80f, 0.52f, 1f),
            new Color(0.92f, 0.72f, 0.34f, 1f),
            new Color(0.48f, 0.76f, 0.96f, 1f)
        };

        for (int w = 1; w <= 3; w++) {
            final int worldId = w;
            Color col = worldCols[w - 1];
            TextButton tab = makeCheckableTab(worldNames[w - 1], smallFont, 326, 50, col);
            tab.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    selectWorld(worldId);
                }
            });
            worldTabButtons.put(worldId, tab);
            worldTabs.add(tab).width(326).height(50).padLeft(6).padRight(6);
        }
        root.add(worldTabs).padBottom(14);
        root.row();

        // ============================================================
        // 3. ZONE DES CARTES DE NIVEAUX
        // ============================================================
        cardsContainer = new Table();
        root.add(cardsContainer).expand().fill().padBottom(6);
        root.row();

        statusLabel = new Label("Choisissez un niveau pour partir a l'aventure !",
            new Label.LabelStyle(smallFont, new Color(0.20f, 0.12f, 0.34f, 1f)));
        root.add(statusLabel).padBottom(4);
    }

    private void refreshCharSelection() {
        for (Map.Entry<String, Button> e : charButtons.entrySet()) {
            e.getValue().setChecked(e.getKey().equals(selectedCharacter));
        }
    }

    private void selectWorld(int worldId) {
        this.selectedWorldId = worldId;
        for (Map.Entry<Integer, TextButton> e : worldTabButtons.entrySet()) {
            e.getValue().setChecked(e.getKey() == worldId);
        }
        rebuildLevelCards();
    }

    private void rebuildLevelCards() {
        cardsContainer.clear();
        FontManager fm = FontManager.getInstance();
        BitmapFont bodyFont = fm.getBody();
        BitmapFont smallFont = fm.getSmall();
        ProgressionManager pm = ProgressionManager.getInstance();

        List<LevelDefinition> levels = LevelManager.getInstance().getLevelsForWorld(selectedWorldId);
        if (levels.isEmpty()) {
            // Monde 2 ou Monde 3 fermé explicitement jusqu'à la Mise à jour Phase C (Option 2 validée)
            Table preview = new Table();
            preview.setBackground(drawable(makeRoundRect(760, 330, 32, new Color(0.20f, 0.14f, 0.36f, 0.94f))));
            preview.pad(28);

            String wTitle = selectedWorldId == 2
                ? "Monde 2 : Dunes Dorees (Desert)"
                : "Monde 3 : Pics Glaces (Neige & Glace)";

            preview.add(new Label(wTitle, new Label.LabelStyle(fm.getSubtitle(), new Color(1f, 0.94f, 0.60f, 1f)))).padBottom(14);
            preview.row();

            Table comingPill = new Table();
            comingPill.setBackground(drawable(makeRoundRect(460, 44, 20, new Color(0.46f, 0.32f, 0.74f, 1f))));
            comingPill.pad(6, 18, 6, 18);
            comingPill.add(new Label("BIENTOT DISPONIBLE (Mise a jour Phase C)",
                new Label.LabelStyle(smallFont, new Color(1f, 0.96f, 0.72f, 1f))));
            preview.add(comingPill).width(460).height(44).padBottom(18);
            preview.row();

            String desc = selectedWorldId == 2
                ? "Ce monde est actuellement ferme. Ses 3 niveaux desertiques (tapis roulants, cactus et portes cooperatives) arriveront dans la Mise a jour Phase C !"
                : "Ce monde est actuellement ferme. Ses 3 niveaux glaces (physique de glisse sur glace, scies circulaires et interrupteurs coop) arriveront dans la Mise a jour Phase C !";
            Label dLbl = new Label(desc, new Label.LabelStyle(smallFont, new Color(0.88f, 0.90f, 1f, 1f)));
            dLbl.setWrap(true);
            dLbl.setAlignment(Align.center);
            preview.add(dLbl).width(650);

            cardsContainer.add(preview).size(760, 330);
            return;
        }

        for (final LevelDefinition def : levels) {
            ProgressionManager.LevelRecord rec = pm.getRecord(def.id);
            boolean unlocked = pm.isLevelUnlocked(def.id);

            Color cardBg = unlocked
                ? new Color(0.97f, 0.95f, 1.00f, 0.95f)
                : new Color(0.76f, 0.76f, 0.82f, 0.90f);

            Table card = new Table();
            card.setBackground(drawable(makeRoundRect(324, 415, 28, cardBg)));
            card.top().pad(18, 18, 16, 18);

            // Titre du niveau
            Color titleCol = unlocked ? new Color(0.24f, 0.14f, 0.42f, 1f) : new Color(0.35f, 0.35f, 0.42f, 1f);
            card.add(new Label("NIVEAU " + def.id, new Label.LabelStyle(bodyFont, titleCol))).padBottom(2);
            card.row();

            String shortName = def.displayName.contains(":")
                ? def.displayName.substring(def.displayName.indexOf(':') + 1).trim()
                : def.displayName;
            card.add(new Label(shortName, new Label.LabelStyle(smallFont, new Color(0.42f, 0.30f, 0.62f, 1f)))).padBottom(12);
            card.row();

            // Ligne des 3 Étoiles
            Table starsRow = new Table();
            boolean[] flags = {rec.starFinish, rec.starGems, rec.starTime};
            for (int i = 0; i < 3; i++) {
                Image st = new Image(starTex);
                if (!flags[i]) {
                    st.setColor(0.22f, 0.18f, 0.32f, 0.35f);
                }
                starsRow.add(st).size(46, 46).padLeft(5).padRight(5);
            }
            card.add(starsRow).padBottom(14);
            card.row();

            // Objectifs détaillés des 3 étoiles
            Table goals = new Table();
            goals.setBackground(drawable(makeRoundRect(284, 130, 18, new Color(0.22f, 0.15f, 0.36f, 0.90f))));
            goals.pad(10, 14, 10, 14);

            addGoalLine(goals, smallFont, rec.starFinish, "1. Atteindre le drapeau");
            int totalGems = Math.max(3, def.gems.size());
            addGoalLine(goals, smallFont, rec.starGems, "2. Gemmes : " + rec.maxGemsFound + " / " + totalGems);
            addGoalLine(goals, smallFont, rec.starTime, "3. Chrono < " + formatTime((int) def.targetTime));

            card.add(goals).width(284).height(130).padBottom(10);
            card.row();

            // Record personnel
            String bestTimeStr = rec.bestTimeSeconds > 0f ? formatTime((int) Math.ceil(rec.bestTimeSeconds)) : "--:--";
            String bestLine = "Record : " + bestTimeStr + "  |  " + rec.bestScore + " pts";
            card.add(new Label(bestLine, new Label.LabelStyle(smallFont, new Color(0.32f, 0.22f, 0.48f, 1f)))).padBottom(12);
            card.row();

            // Bouton Jouer / Verrouillé
            if (unlocked) {
                TextButton playBtn = makeTextButton("JOUER !", bodyFont, 250, 54,
                    new Color(0.42f, 0.84f, 0.54f, 1f), new Color(0.56f, 0.92f, 0.66f, 1f));
                playBtn.addListener(new ClickListener() {
                    @Override
                    public void clicked(InputEvent event, float x, float y) {
                        startSoloLevel(def.id);
                    }
                });
                card.add(playBtn).width(250).height(54);
            } else {
                String prevId = def.worldId + "-" + (def.levelNumber - 1);
                TextButton lockedBtn = makeTextButton("Finir " + prevId, smallFont, 250, 54,
                    new Color(0.55f, 0.55f, 0.62f, 1f), new Color(0.55f, 0.55f, 0.62f, 1f));
                lockedBtn.setDisabled(true);
                card.add(lockedBtn).width(250).height(54);
            }

            cardsContainer.add(card).size(324, 415).padLeft(10).padRight(10);
        }
    }

    private void addGoalLine(Table table, BitmapFont font, boolean done, String text) {
        Color c = done ? new Color(0.56f, 0.96f, 0.64f, 1f) : new Color(0.86f, 0.84f, 0.94f, 0.92f);
        String prefix = done ? "[OK] " : "[  ] ";
        table.add(new Label(prefix + text, new Label.LabelStyle(font, c))).left().expandX().padBottom(4);
        table.row();
    }

    private void saveProfileInputs() {
        if (pseudoField != null) {
            PlayerProfileManager.getInstance().setPseudo(pseudoField.getText());
        }
        PlayerProfileManager.getInstance().setFavoriteCharacter(selectedCharacter);
    }

    private void startSoloLevel(final String levelId) {
        if (launchingSolo) return;
        launchingSolo = true;
        saveProfileInputs();

        String cleanPseudo = PlayerProfileManager.getInstance().getPseudo();
        statusLabel.setText("Lancement de l'aventure Solo (" + levelId + ")...");

        networkManager.setNetworkListener(null);
        if (networkManager.isConnected() || networkManager.isHost()) {
            networkManager.disconnect();
        }

        networkManager.setSoloMode(true);
        networkManager.setLocalPlayerName(cleanPseudo);
        networkManager.setLocalCharacter(selectedCharacter);
        networkManager.setNetworkListener(this);
        networkManager.startHost(levelId);

        new Thread(() -> {
            try {
                Thread.sleep(120);
                Gdx.app.postRunnable(() -> networkManager.connectToHost("127.0.0.1"));
            } catch (InterruptedException ignored) {}
        }).start();
    }

    private TextButton makeTextButton(String label, BitmapFont font, int w, int h, Color up, Color over) {
        TextButton.TextButtonStyle st = new TextButton.TextButtonStyle();
        st.font = font;
        st.fontColor = Color.WHITE;
        st.up = drawable(makeRoundRect(w, h, 22, up));
        st.over = drawable(makeRoundRect(w, h, 22, over));
        st.down = drawable(makeRoundRect(w, h, 22, new Color(up.r * 0.85f, up.g * 0.85f, up.b * 0.85f, 1f)));
        TextButton btn = new TextButton(label, st);
        AudioManager.attachUiSounds(btn);
        return btn;
    }

    private TextButton makeCheckableTab(String label, BitmapFont font, int w, int h, Color activeCol) {
        Color dimCol = new Color(activeCol.r * 0.65f, activeCol.g * 0.65f, activeCol.b * 0.65f, 0.82f);
        Color hovCol = new Color(Math.min(1f, activeCol.r + 0.10f), Math.min(1f, activeCol.g + 0.10f), Math.min(1f, activeCol.b + 0.10f), 0.95f);
        TextButton.TextButtonStyle st = new TextButton.TextButtonStyle();
        st.font = font;
        st.fontColor = Color.WHITE;
        st.up = drawable(makeRoundRect(w, h, 22, dimCol));
        st.over = drawable(makeRoundRect(w, h, 22, hovCol));
        st.checked = drawable(makeRoundRect(w, h, 22, activeCol));
        st.down = st.checked;
        TextButton btn = new TextButton(label, st);
        AudioManager.attachUiSounds(btn);
        return btn;
    }

    private String formatTime(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0.55f, 0.78f, 0.96f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        if (selectedWorldId == 2) {
            BackgroundRenderer.draw(batch, bgSandTex);
        } else if (selectedWorldId == 3) {
            BackgroundRenderer.draw(batch, bgSnowTex, 0.82f, 0.93f, 1.0f, 1f);
        } else {
            BackgroundRenderer.draw(batch, bgGrassTex);
        }

        stage.act(delta);
        stage.draw();
    }

    // ============================================================
    // CALLBACKS RÉSEAU POUR LE LANCEMENT SOLO 1-CLIC
    // ============================================================
    @Override
    public void onGameStartReceived() {
        Gdx.app.postRunnable(() -> {
            if (gameStarted) return;
            gameStarted = true;
            game.setScreen(new GameScreen(game, networkManager, selectedCharacter));
        });
    }

    @Override
    public void onConnectionFailed(String reason) {
        Gdx.app.postRunnable(() -> {
            launchingSolo = false;
            statusLabel.setText("Erreur lancement local : " + reason);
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
    @Override public void onDisconnectedFromServer() {}
    @Override public void onPlayerReadyStateReceived(LobbyStateMessage message) {}

    @Override
    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    @Override public void pause() {}
    @Override public void resume() {}
    @Override public void hide() {}

    @Override
    public void dispose() {
        if (batch != null) batch.dispose();
        if (stage != null) stage.dispose();
        for (Texture t : ownedTextures) {
            if (t != null) t.dispose();
        }
        ownedTextures.clear();
        charPortraits.clear();
    }
}
