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
import com.vortexmakers.plateformer.network.LanDiscoveryManager;
import com.vortexmakers.plateformer.network.LanDiscoveryManager.DiscoveredRoom;
import com.vortexmakers.plateformer.network.NetworkManager;
import com.vortexmakers.plateformer.network.listeners.NetworkListener;
import com.vortexmakers.plateformer.network.messages.*;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.BackgroundRenderer;
import com.vortexmakers.plateformer.utils.FontManager;
import com.vortexmakers.plateformer.utils.PlayerProfileManager;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LOBBYSCREEN - Salon Multijoueur LAN (Disposition Proposition A) :
 * 1. Haut : Écrin Kawaii regroupant Retour, Titre, Pseudo arrondi, Étoiles et 5 piédestaux Héros.
 * 2. Milieu : Onglets des 3 Mondes + Carte Horizontale du Niveau (3 Étoiles, Objectifs, Déblocage synchronisé).
 * 3. Bas : Grand panneau (272 px) accueillant la Connexion LAN puis la Liste des Joueurs connectés + Prêt.
 */
public class LobbyScreen implements Screen, NetworkListener {

    private static final int VW = 1080;
    private static final int VH = 720;

    private static final String[] HERO_KEYS   = {"beige", "green", "pink", "purple", "yellow"};
    private static final String[] HERO_LABELS = {"Beige", "Vert", "Rose", "Violet", "Jaune"};

    private static final Color C_BEIGE  = new Color(0.88f, 0.73f, 0.50f, 1f);
    private static final Color C_GREEN  = new Color(0.45f, 0.82f, 0.48f, 1f);
    private static final Color C_PINK   = new Color(1.00f, 0.62f, 0.75f, 1f);
    private static final Color C_PURPLE = new Color(0.74f, 0.58f, 0.95f, 1f);
    private static final Color C_YELLOW = new Color(0.98f, 0.85f, 0.28f, 1f);

    public static String lastIp = "localhost";

    private final PlateformerGame game;
    private final NetworkManager networkManager;
    private SpriteBatch batch;
    private Stage stage;
    private final Array<Texture> ownedTextures = new Array<>();

    // Textures partagées de l'écran
    private Texture bgGrassTex;
    private Texture bgSandTex;
    private Texture bgSnowTex;
    private Texture starTex;
    private final Map<String, Texture> characterSprites = new HashMap<>();
    private final Map<String, Texture> characterHudHeads = new HashMap<>();

    // Textures réutilisables pour rafraîchir dynamiquement les cartes/listes sans fuite GPU
    private TextureRegionDrawable pedNormalBg;
    private final Map<String, TextureRegionDrawable> pedSelectedBg = new HashMap<>();
    private TextureRegionDrawable levelCardUnlockedBg;
    private TextureRegionDrawable levelCardLockedBg;
    private TextureRegionDrawable levelCardComingBg;
    private TextureRegionDrawable goalsBoxBg;
    private TextureRegionDrawable badgeUnlockedBg;
    private TextureRegionDrawable badgeLockedBg;
    private TextureRegionDrawable badgeComingBg;
    private TextureRegionDrawable playerRowBg;
    private TextureRegionDrawable discoveredRowBg;
    private TextureRegionDrawable readyPillGreenBg;
    private TextureRegionDrawable readyPillOrangeBg;
    private TextButton.TextButtonStyle arrowBtnStyle;
    private TextButton.TextButtonStyle hostActiveStyle;
    private TextButton.TextButtonStyle hostLockedStyle;
    private TextButton.TextButtonStyle readyGreenStyle;
    private TextButton.TextButtonStyle readyRedStyle;
    private TextButton.TextButtonStyle quickJoinBtnStyle;

    // États UI
    private String selectedCharacter = "beige";
    private int selectedWorldId = 1;
    private int selectedWorldLevelIdx = 0;

    private TextField pseudoField;
    private TextField ipField;
    private TextButton hostButton;
    private TextButton joinButton;
    private TextButton readyButton;
    private Label allReadyLabel;
    private Label salonHeaderLabel;
    private Label hostIpPillLabel;
    private Label statusLabel;

    private final Map<String, Table> heroPedestals = new HashMap<>();
    private final Map<String, TextButton> heroButtons = new HashMap<>();
    private final Map<Integer, TextButton> worldTabButtons = new HashMap<>();

    private Table levelCardContainer;
    private Stack bottomContentStack;
    private Table connectionView;
    private Table salonView;
    private Table playerListTable;
    private Table discoveredRoomsTable;
    private int lastDiscoveryRevision = -1;

    // États Réseau
    private final Map<Integer, LobbyStateMessage.LobbyPlayerData> lobbyPlayers = new LinkedHashMap<>();
    private boolean isLocalReady = false;
    private boolean allPlayersReady = false;
    private boolean isConnectedToServer = false;
    private boolean connectionCheckStarted = false;
    private boolean gameScreenCreated = false;
    private boolean gameStartSignalReceived = false;

    public LobbyScreen(PlateformerGame game) {
        this.game = game;
        this.networkManager = NetworkManager.getInstance();
        this.networkManager.setSoloMode(false);
        this.networkManager.setNetworkListener(this);
        this.selectedCharacter = PlayerProfileManager.getInstance().getFavoriteCharacter();
        this.networkManager.setLocalCharacter(this.selectedCharacter);
        this.networkManager.setLocalPlayerName(PlayerProfileManager.getInstance().getPseudo());
    }

    // ============================================================
    // GÉNÉRATEURS DE TEXTURES KAWAII SDF (ZÉRO ARTEFACT DE COINS)
    // ============================================================

    private static float roundedBoxSdf(float px, float py, float halfW, float halfH, float r) {
        float qx = Math.abs(px) - (halfW - r);
        float qy = Math.abs(py) - (halfH - r);
        float outX = Math.max(qx, 0f);
        float outY = Math.max(qy, 0f);
        float outside = (float) Math.sqrt(outX * outX + outY * outY);
        float inside = Math.min(Math.max(qx, qy), 0f);
        return outside + inside - r;
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - edge0) / (edge1 - edge0)));
        return t * t * (3f - 2f * t);
    }

    private Texture makeRoundRect(int w, int h, int radius, Color c) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        float halfW = w / 2f;
        float halfH = h / 2f;
        float r = Math.min(radius, Math.min(halfW, halfH) - 0.5f);

        for (int y = 0; y < h; y++) {
            float cy = (y + 0.5f) - halfH;
            for (int x = 0; x < w; x++) {
                float cx = (x + 0.5f) - halfW;
                float d = roundedBoxSdf(cx, cy, halfW - 0.5f, halfH - 0.5f, r);
                float cov = 1f - smoothstep(-0.75f, 0.75f, d);
                if (cov > 0.004f) {
                    px.drawPixel(x, y, Color.rgba8888(c.r, c.g, c.b, c.a * cov));
                } else {
                    px.drawPixel(x, y, 0);
                }
            }
        }
        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        ownedTextures.add(t);
        return t;
    }

    private Texture makeKawaiiFrame(int w, int h, float radius, Color topCol, Color botCol, Color borderCol) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        float halfW = w / 2f;
        float halfH = h / 2f;
        float r = Math.min(radius, Math.min(halfW, halfH) - 1f);

        for (int y = 0; y < h; y++) {
            float v = y / (float) Math.max(1, h - 1);
            float cy = (y + 0.5f) - halfH;
            float gr = topCol.r + (botCol.r - topCol.r) * v;
            float gg = topCol.g + (botCol.g - topCol.g) * v;
            float gb = topCol.b + (botCol.b - topCol.b) * v;

            for (int x = 0; x < w; x++) {
                float cx = (x + 0.5f) - halfW;
                float d = roundedBoxSdf(cx, cy, halfW - 0.8f, halfH - 0.8f, r);
                float outerAlpha = 1f - smoothstep(-0.8f, 0.8f, d);
                if (outerAlpha <= 0.004f) {
                    px.drawPixel(x, y, 0);
                    continue;
                }
                float tAccent = 1f - smoothstep(-3.4f, -2.2f, d);
                float tFill = 1f - smoothstep(-5.6f, -4.4f, d);

                float cr = 1f + (borderCol.r - 1f) * tAccent;
                float cg = 1f + (borderCol.g - 1f) * tAccent;
                float cb = 1f + (borderCol.b - 1f) * tAccent;

                cr = cr + (gr - cr) * tFill;
                cg = cg + (gg - cg) * tFill;
                cb = cb + (gb - cb) * tFill;

                px.drawPixel(x, y, Color.rgba8888(cr, cg, cb, topCol.a * outerAlpha));
            }
        }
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

    private Color charColor(String ch) {
        switch (ch) {
            case "green":  return C_GREEN;
            case "pink":   return C_PINK;
            case "purple": return C_PURPLE;
            case "yellow": return C_YELLOW;
            default:       return C_BEIGE;
        }
    }

    private Color darken(Color c, float factor) {
        return new Color(c.r * factor, c.g * factor, c.b * factor, 1f);
    }

    private Color lighten(Color c, float add) {
        return new Color(Math.min(1f, c.r + add), Math.min(1f, c.g + add), Math.min(1f, c.b + add), 1f);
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

        for (String c : HERO_KEYS) {
            String idlePath = "Characters/character_" + c + "_idle.png";
            if (Gdx.files.internal(idlePath).exists()) {
                characterSprites.put(c, loadOwned(idlePath));
            }
            String headPath = "Tiles/hud_player_" + c + ".png";
            if (Gdx.files.internal(headPath).exists()) {
                characterHudHeads.put(c, loadOwned(headPath));
            }
        }

        // Sélectionner par défaut le dernier niveau débloqué du Monde 1
        List<LevelDefinition> w1 = LevelManager.getInstance().getLevelsForWorld(1);
        selectedWorldId = 1;
        selectedWorldLevelIdx = 0;
        for (int i = 0; i < w1.size(); i++) {
            if (ProgressionManager.getInstance().isLevelUnlocked(w1.get(i).id)) {
                selectedWorldLevelIdx = i;
            }
        }
        if (!w1.isEmpty()) {
            networkManager.setSelectedLevelId(w1.get(selectedWorldLevelIdx).id);
        }

        prepareSharedDrawables();
        buildUI();
        refreshHeroSelectionVisuals();
        selectWorldTab(selectedWorldId);

        LanDiscoveryManager.getInstance().startClientScanning();
        lastDiscoveryRevision = -1;
        refreshDiscoveredRoomsList();
    }

    private void prepareSharedDrawables() {
        BitmapFont smallFont = FontManager.getInstance().getSmall();

        pedNormalBg = drawable(makeKawaiiFrame(172, 118, 22f,
            new Color(1f, 1f, 1f, 0.72f),
            new Color(0.95f, 0.93f, 1f, 0.72f),
            new Color(0.82f, 0.76f, 0.94f, 1f)));

        for (String key : HERO_KEYS) {
            Color base = charColor(key);
            pedSelectedBg.put(key, drawable(makeKawaiiFrame(172, 118, 22f,
                new Color(Math.min(1f, base.r * 0.25f + 0.75f), Math.min(1f, base.g * 0.25f + 0.75f), Math.min(1f, base.b * 0.25f + 0.75f), 0.96f),
                new Color(Math.min(1f, base.r * 0.40f + 0.60f), Math.min(1f, base.g * 0.40f + 0.60f), Math.min(1f, base.b * 0.40f + 0.60f), 0.96f),
                darken(base, 0.85f))));
        }

        levelCardUnlockedBg = drawable(makeKawaiiFrame(960, 154, 28f,
            new Color(0.99f, 0.98f, 1.00f, 0.96f),
            new Color(0.93f, 0.91f, 0.99f, 0.96f),
            new Color(0.45f, 0.79f, 0.54f, 1f)));

        levelCardLockedBg = drawable(makeKawaiiFrame(960, 154, 28f,
            new Color(0.90f, 0.89f, 0.94f, 0.95f),
            new Color(0.82f, 0.81f, 0.88f, 0.95f),
            new Color(0.58f, 0.56f, 0.68f, 1f)));

        levelCardComingBg = drawable(makeKawaiiFrame(960, 154, 28f,
            new Color(0.24f, 0.17f, 0.40f, 0.95f),
            new Color(0.17f, 0.11f, 0.30f, 0.95f),
            new Color(0.72f, 0.60f, 0.95f, 1f)));

        goalsBoxBg      = drawable(makeRoundRect(410, 124, 20, new Color(0.20f, 0.13f, 0.35f, 0.95f)));
        badgeUnlockedBg = drawable(makeRoundRect(164, 26, 13, new Color(0.33f, 0.78f, 0.46f, 1f)));
        badgeLockedBg   = drawable(makeRoundRect(230, 26, 13, new Color(0.82f, 0.40f, 0.48f, 1f)));
        badgeComingBg   = drawable(makeRoundRect(430, 34, 17, new Color(0.48f, 0.34f, 0.78f, 1f)));
        playerRowBg     = drawable(makeRoundRect(574, 42, 14, new Color(0.24f, 0.16f, 0.42f, 0.92f)));
        discoveredRowBg = drawable(makeRoundRect(472, 36, 12, new Color(0.22f, 0.15f, 0.40f, 0.95f)));
        readyPillGreenBg  = drawable(makeRoundRect(88, 26, 13, new Color(0.34f, 0.80f, 0.45f, 1f)));
        readyPillOrangeBg = drawable(makeRoundRect(88, 26, 13, new Color(0.92f, 0.58f, 0.24f, 1f)));

        BitmapFont captionFont = FontManager.getInstance().getCaption();
        quickJoinBtnStyle = makeBtnStyle(captionFont, 98, 28, 12,
            new Color(0.38f, 0.82f, 0.48f, 1f), new Color(0.50f, 0.90f, 0.60f, 1f));

        arrowBtnStyle = makeBtnStyle(smallFont, 44, 52, 16,
            new Color(0.56f, 0.49f, 0.84f, 1f), new Color(0.68f, 0.62f, 0.92f, 1f));

        hostActiveStyle = makeBtnStyle(smallFont, 296, 62, 24,
            new Color(0.69f, 0.57f, 0.97f, 1f), new Color(0.80f, 0.70f, 1.00f, 1f));

        hostLockedStyle = makeBtnStyle(smallFont, 296, 62, 24,
            new Color(0.54f, 0.53f, 0.62f, 1f), new Color(0.54f, 0.53f, 0.62f, 1f));

        readyGreenStyle = makeBtnStyle(smallFont, 272, 60, 24,
            new Color(0.38f, 0.82f, 0.46f, 1f), new Color(0.52f, 0.90f, 0.58f, 1f));

        readyRedStyle = makeBtnStyle(smallFont, 272, 60, 24,
            new Color(0.95f, 0.48f, 0.54f, 1f), new Color(1.00f, 0.62f, 0.66f, 1f));
    }

    private TextButton.TextButtonStyle makeBtnStyle(BitmapFont font, int w, int h, int radius, Color up, Color over) {
        TextButton.TextButtonStyle st = new TextButton.TextButtonStyle();
        st.font = font;
        st.fontColor = Color.WHITE;
        st.up   = drawable(makeRoundRect(w, h, radius, up));
        st.over = drawable(makeRoundRect(w, h, radius, over));
        st.down = drawable(makeRoundRect(w, h, radius, darken(up, 0.86f)));
        return st;
    }

    private TextButton makeButton(String text, BitmapFont font, int w, int h, int radius, Color up, Color over) {
        TextButton btn = new TextButton(text, makeBtnStyle(font, w, h, radius, up, over));
        AudioManager.attachUiSounds(btn);
        return btn;
    }

    private TextButton makeWorldTab(String text, BitmapFont font, int w, int h, Color activeCol) {
        Color dim = new Color(activeCol.r * 0.68f, activeCol.g * 0.68f, activeCol.b * 0.68f, 0.85f);
        Color hov = lighten(activeCol, 0.08f);
        TextButton.TextButtonStyle st = new TextButton.TextButtonStyle();
        st.font = font;
        st.fontColor = Color.WHITE;
        st.up = drawable(makeRoundRect(w, h, 18, dim));
        st.over = drawable(makeRoundRect(w, h, 18, hov));
        st.checked = drawable(makeRoundRect(w, h, 18, activeCol));
        st.down = st.checked;
        TextButton btn = new TextButton(text, st);
        AudioManager.attachUiSounds(btn);
        return btn;
    }

    // ============================================================
    // CONSTRUCTION DE L'INTERFACE (PROPOSITION A — 3 BANDES HARMONIEUSES)
    // ============================================================

    private void buildUI() {
        FontManager fm = FontManager.getInstance();
        BitmapFont bodyFont = fm.getBody();
        BitmapFont smallFont = fm.getSmall();
        BitmapFont captionFont = fm.getCaption();
        ProgressionManager pm = ProgressionManager.getInstance();

        Table root = new Table();
        root.setFillParent(true);
        root.top().pad(8, 20, 4, 20);
        stage.addActor(root);

        // ============================================================
        // BANDE 1 : ÉCRIN SUPÉRIEUR PROFIL, PSEUDO & 5 PIÉDESTAUX HÉROS (960 x 190)
        // ============================================================
        Table topFrame = new Table();
        topFrame.setBackground(drawable(makeKawaiiFrame(960, 190, 30f,
            new Color(0.99f, 0.97f, 1.00f, 0.95f),
            new Color(0.94f, 0.90f, 1.00f, 0.95f),
            new Color(0.69f, 0.58f, 0.91f, 1f))));
        topFrame.top().pad(10, 16, 10, 16);

        // Barre d'en-tête dans le cadre supérieur
        Table headerBar = new Table();

        TextButton backBtn = makeButton("< Menu", smallFont, 118, 38, 18,
            new Color(0.60f, 0.56f, 0.76f, 1f), new Color(0.72f, 0.68f, 0.88f, 1f));
        backBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                saveProfile();
                LanDiscoveryManager.getInstance().stopClientScanning();
                networkManager.setNetworkListener(null);
                if (networkManager.isConnected() || networkManager.isHost()) {
                    networkManager.disconnect();
                }
                game.setScreen(new TitleScreen(game));
            }
        });
        headerBar.add(backBtn).width(118).height(38).padRight(16);

        headerBar.add(new Label("SALON MULTIJOUEUR LAN",
            new Label.LabelStyle(bodyFont, new Color(0.29f, 0.17f, 0.48f, 1f)))).padRight(18);

        headerBar.add().expandX();

        headerBar.add(new Label("Pseudo :",
            new Label.LabelStyle(smallFont, new Color(0.32f, 0.20f, 0.50f, 1f)))).padRight(8);

        Pixmap curPx = new Pixmap(2, 22, Pixmap.Format.RGBA8888);
        curPx.setColor(Color.WHITE);
        curPx.fill();
        Texture curTex = new Texture(curPx);
        curPx.dispose();
        ownedTextures.add(curTex);

        TextField.TextFieldStyle pseudoTfStyle = new TextField.TextFieldStyle();
        pseudoTfStyle.font = captionFont;
        pseudoTfStyle.fontColor = new Color(1f, 0.95f, 0.70f, 1f);
        pseudoTfStyle.background = drawable(makeRoundRect(198, 38, 16, new Color(0.14f, 0.09f, 0.26f, 0.96f)));
        pseudoTfStyle.background.setLeftWidth(14f);
        pseudoTfStyle.background.setRightWidth(12f);
        pseudoTfStyle.cursor = drawable(curTex);
        pseudoTfStyle.selection = drawable(makeRoundRect(4, 22, 2, new Color(0.55f, 0.45f, 0.90f, 0.55f)));

        pseudoField = new TextField(PlayerProfileManager.getInstance().getPseudo(), pseudoTfStyle);
        pseudoField.setMaxLength(PlayerProfileManager.MAX_PSEUDO_LENGTH);
        pseudoField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                PlayerProfileManager.getInstance().setPseudo(pseudoField.getText());
                networkManager.sendPlayerName(PlayerProfileManager.getInstance().getPseudo());
            }
        });
        headerBar.add(pseudoField).width(198).height(38).padRight(14);

        // Compteur d'étoiles global
        int maxAvailStars = Math.max(9, LevelManager.getInstance().getOrderedLevelIds().size() * 3);
        Table starsPill = new Table();
        starsPill.setBackground(drawable(makeRoundRect(126, 38, 18, new Color(0.30f, 0.20f, 0.50f, 0.96f))));
        starsPill.pad(4, 10, 4, 10);
        starsPill.add(new Image(starTex)).size(22, 22).padRight(6);
        starsPill.add(new Label(pm.getTotalStars() + " / " + maxAvailStars,
            new Label.LabelStyle(smallFont, new Color(1f, 0.94f, 0.52f, 1f))));
        headerBar.add(starsPill).width(126).height(38);

        topFrame.add(headerBar).growX().padBottom(6);
        topFrame.row();

        // Ligne séparatrice douce
        Image topDivider = new Image(drawable(makeRoundRect(920, 2, 1, new Color(0.70f, 0.60f, 0.88f, 0.35f))));
        topFrame.add(topDivider).width(920).height(2).padBottom(8);
        topFrame.row();

        // 5 Piédestaux de Héros (Bouton coloré + Sprite du personnage en dessous)
        Table heroesRow = new Table();
        for (int i = 0; i < HERO_KEYS.length; i++) {
            final String ch = HERO_KEYS[i];
            final String label = HERO_LABELS[i];
            Color base = charColor(ch);

            Table ped = new Table();
            ped.setBackground(pedNormalBg);
            ped.top().pad(7, 8, 5, 8);

            TextButton.TextButtonStyle hbs = new TextButton.TextButtonStyle();
            hbs.font = smallFont;
            hbs.fontColor = Color.WHITE;
            hbs.up      = drawable(makeRoundRect(150, 36, 17, base));
            hbs.over    = drawable(makeRoundRect(150, 36, 17, lighten(base, 0.09f)));
            hbs.down    = drawable(makeRoundRect(150, 36, 17, darken(base, 0.78f)));
            hbs.checked = drawable(makeRoundRect(150, 36, 17, darken(base, 0.78f)));

            TextButton hBtn = new TextButton(label, hbs);
            hBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    selectCharacter(ch);
                }
            });
            AudioManager.attachHoverSound(hBtn);
            heroButtons.put(ch, hBtn);

            ped.add(hBtn).width(150).height(36).padBottom(4);
            ped.row();

            Texture sprite = characterSprites.get(ch);
            if (sprite != null) {
                Image charImg = new Image(new TextureRegion(sprite));
                charImg.addListener(new ClickListener() {
                    @Override
                    public void clicked(InputEvent event, float x, float y) {
                        selectCharacter(ch);
                    }
                });
                ped.add(charImg).size(62, 62);
            } else {
                ped.add().size(62, 62);
            }

            heroPedestals.put(ch, ped);
            heroesRow.add(ped).size(172, 118).padLeft(5).padRight(5);
        }
        topFrame.add(heroesRow);

        root.add(topFrame).size(960, 190).padBottom(7);
        root.row();

        // ============================================================
        // BANDE 2 : ONGLETS DES 3 MONDES + CARTE HORIZONTALE DU NIVEAU (960 x 194)
        // ============================================================
        Table worldTabsRow = new Table();
        String[] wNames = {
            "Monde 1 : Plaines (" + pm.getWorldStars(1) + "/9)",
            "Monde 2 : Dunes (Bientot)",
            "Monde 3 : Glaces (Bientot)"
        };
        Color[] wCols = {
            new Color(0.39f, 0.78f, 0.49f, 1f),
            new Color(0.88f, 0.69f, 0.34f, 1f),
            new Color(0.46f, 0.72f, 0.92f, 1f)
        };
        for (int w = 1; w <= 3; w++) {
            final int wId = w;
            TextButton tab = makeWorldTab(wNames[w - 1], captionFont, 304, 34, wCols[w - 1]);
            tab.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    if (isConnectedToServer && !networkManager.isHost()) {
                        // Un client suit le niveau choisi par l'hôte
                        selectWorldTab(selectedWorldId);
                        return;
                    }
                    selectWorldTab(wId);
                }
            });
            worldTabButtons.put(wId, tab);
            worldTabsRow.add(tab).width(304).height(34).padLeft(6).padRight(6);
        }
        root.add(worldTabsRow).padBottom(5);
        root.row();

        levelCardContainer = new Table();
        root.add(levelCardContainer).size(960, 154).padBottom(7);
        root.row();

        // ============================================================
        // BANDE 3 : GRAND CADRE INFÉRIEUR CONNEXION / SALON JOUEURS (960 x 272)
        // ============================================================
        Table bottomFrame = new Table();
        bottomFrame.setBackground(drawable(makeKawaiiFrame(960, 272, 30f,
            new Color(0.22f, 0.15f, 0.37f, 0.95f),
            new Color(0.15f, 0.10f, 0.27f, 0.95f),
            new Color(0.65f, 0.54f, 0.89f, 1f))));
        bottomFrame.pad(12, 18, 12, 18);

        bottomContentStack = new Stack();
        connectionView = buildConnectionView(bodyFont, smallFont, captionFont, curTex);
        salonView = buildSalonView(bodyFont, smallFont, captionFont);
        salonView.setVisible(false);

        bottomContentStack.add(connectionView);
        bottomContentStack.add(salonView);
        bottomFrame.add(bottomContentStack).grow();

        root.add(bottomFrame).size(960, 272).padBottom(4);
        root.row();

        // Ligne d'état tout en bas
        statusLabel = new Label("Pret a jouer en reseau local (LAN).",
            new Label.LabelStyle(captionFont, new Color(0.18f, 0.10f, 0.32f, 1f)));
        root.add(statusLabel).left().padLeft(16);
    }

    private Table buildConnectionView(BitmapFont bodyFont, BitmapFont smallFont,
                                      BitmapFont captionFont, Texture cursorTex) {
        Table view = new Table();
        view.top();

        view.add(new Label("CONNEXION RESEAU LOCAL (LAN)",
            new Label.LabelStyle(bodyFont, new Color(1f, 0.94f, 0.68f, 1f)))).colspan(3).padBottom(8).padTop(2);
        view.row();

        // Colonne Gauche : Héberger le niveau affiché
        Table hostBox = new Table();
        hostBox.setBackground(drawable(makeRoundRect(350, 194, 22, new Color(0.28f, 0.20f, 0.46f, 0.85f))));
        hostBox.pad(14);

        hostBox.add(new Label("Creer un nouveau salon :",
            new Label.LabelStyle(captionFont, new Color(0.88f, 0.84f, 1f, 1f)))).padBottom(12);
        hostBox.row();

        hostButton = new TextButton("Heberger ce niveau", hostActiveStyle);
        hostButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (hostButton.isDisabled()) return;
                hostGame();
            }
        });
        AudioManager.attachUiSounds(hostButton);
        hostBox.add(hostButton).width(296).height(62).padBottom(12);
        hostBox.row();

        hostBox.add(new Label("Visible automatiquement sur le Wi-Fi",
            new Label.LabelStyle(captionFont, new Color(0.75f, 0.72f, 0.90f, 0.92f))));

        view.add(hostBox).size(350, 194);

        // Séparateur central "OU"
        view.add(new Label("OU", new Label.LabelStyle(bodyFont, new Color(0.86f, 0.80f, 1f, 1f))))
            .padLeft(14).padRight(14);

        // Colonne Droite : Auto-Découverte LAN 1-clic + Secours IP Manuelle
        Table joinBox = new Table();
        joinBox.setBackground(drawable(makeRoundRect(514, 194, 22, new Color(0.28f, 0.20f, 0.46f, 0.85f))));
        joinBox.top().pad(10, 14, 10, 14);

        Table discHeader = new Table();
        discHeader.add(new Label("Salons LAN detectes (rejoindre en 1 clic) :",
            new Label.LabelStyle(captionFont, new Color(0.88f, 0.96f, 0.86f, 1f)))).left().expandX();
        TextButton refreshBtn = makeButton("Actualiser", captionFont, 98, 26, 12,
            new Color(0.50f, 0.44f, 0.78f, 1f), new Color(0.62f, 0.56f, 0.88f, 1f));
        refreshBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                LanDiscoveryManager.getInstance().sendImmediateProbe();
            }
        });
        discHeader.add(refreshBtn).size(98, 26).right();
        joinBox.add(discHeader).growX().padBottom(6);
        joinBox.row();

        // Liste scrollable des salons auto-découverts
        Table discListFrame = new Table();
        discListFrame.setBackground(drawable(makeRoundRect(486, 92, 14, new Color(0.11f, 0.07f, 0.22f, 0.95f))));
        discListFrame.top().pad(6, 6, 6, 6);

        discoveredRoomsTable = new Table();
        discoveredRoomsTable.top();
        ScrollPane discScroll = new ScrollPane(discoveredRoomsTable);
        discScroll.setFadeScrollBars(false);
        discScroll.setScrollingDisabled(true, false);
        discListFrame.add(discScroll).grow();

        joinBox.add(discListFrame).size(486, 92).padBottom(8);
        joinBox.row();

        // Ligne compacte de secours : IP Manuelle + Rejoindre IP
        Table manualIpRow = new Table();
        manualIpRow.add(new Label("IP :", new Label.LabelStyle(captionFont, new Color(0.84f, 0.80f, 0.96f, 1f)))).padRight(8);

        TextField.TextFieldStyle ipTfStyle = new TextField.TextFieldStyle();
        ipTfStyle.font = captionFont;
        ipTfStyle.fontColor = Color.WHITE;
        ipTfStyle.background = drawable(makeRoundRect(236, 40, 14, new Color(0.11f, 0.07f, 0.22f, 0.98f)));
        ipTfStyle.background.setLeftWidth(12f);
        ipTfStyle.background.setRightWidth(10f);
        ipTfStyle.cursor = drawable(cursorTex);
        ipTfStyle.selection = drawable(makeRoundRect(4, 20, 2, new Color(0.55f, 0.45f, 0.90f, 0.55f)));

        ipField = new TextField(lastIp, ipTfStyle);
        manualIpRow.add(ipField).width(236).height(40).padRight(10);

        joinButton = makeButton("Rejoindre IP", captionFont, 198, 40, 16,
            new Color(1.00f, 0.64f, 0.75f, 1f), new Color(1.00f, 0.78f, 0.86f, 1f));
        joinButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (joinButton.isDisabled()) return;
                joinGame();
            }
        });
        manualIpRow.add(joinButton).width(198).height(40);

        joinBox.add(manualIpRow).growX();
        view.add(joinBox).size(514, 194);

        return view;
    }

    private Table buildSalonView(BitmapFont bodyFont, BitmapFont smallFont, BitmapFont captionFont) {
        Table view = new Table();
        view.top();

        // Barre supérieure du salon : Titre Équipage + Pastille IP à partager
        Table topRow = new Table();
        salonHeaderLabel = new Label("EQUIPAGE DANS LE SALON (1 joueur)",
            new Label.LabelStyle(smallFont, new Color(1f, 0.94f, 0.68f, 1f)));
        topRow.add(salonHeaderLabel).left();
        topRow.add().expandX();

        Table ipPill = new Table();
        ipPill.setBackground(drawable(makeRoundRect(390, 32, 16, new Color(0.35f, 0.25f, 0.58f, 0.96f))));
        ipPill.pad(4, 14, 4, 14);
        hostIpPillLabel = new Label("Salon LAN connecte",
            new Label.LabelStyle(captionFont, new Color(0.95f, 0.92f, 1f, 1f)));
        ipPill.add(hostIpPillLabel);
        topRow.add(ipPill).height(32).right();

        view.add(topRow).growX().padBottom(8);
        view.row();

        // Corps en 2 colonnes : Liste scrollable des joueurs à gauche (604 x 202) + Actions Prêt / Quitter à droite (298 x 202)
        Table bodyRow = new Table();

        Table listFrame = new Table();
        listFrame.setBackground(drawable(makeRoundRect(604, 202, 20, new Color(0.11f, 0.07f, 0.22f, 0.94f))));
        listFrame.top().pad(8, 10, 8, 10);

        playerListTable = new Table();
        playerListTable.top();
        ScrollPane scrollPane = new ScrollPane(playerListTable);
        scrollPane.setFadeScrollBars(false);
        scrollPane.setScrollingDisabled(true, false);
        listFrame.add(scrollPane).grow();

        bodyRow.add(listFrame).size(604, 202).padRight(16);

        // Colonne droite : Statut + Bouton Prêt + Bouton Quitter le salon
        Table actionsCol = new Table();
        actionsCol.setBackground(drawable(makeRoundRect(298, 202, 20, new Color(0.27f, 0.19f, 0.45f, 0.88f))));
        actionsCol.pad(12);

        allReadyLabel = new Label("En attente que tous soient prets...",
            new Label.LabelStyle(captionFont, new Color(1f, 0.82f, 0.44f, 1f)));
        allReadyLabel.setWrap(true);
        allReadyLabel.setAlignment(Align.center);
        actionsCol.add(allReadyLabel).width(268).padBottom(12);
        actionsCol.row();

        readyButton = new TextButton("Je suis PRET !", readyGreenStyle);
        readyButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (readyButton.isDisabled()) return;
                toggleReady();
            }
        });
        AudioManager.attachHoverSound(readyButton);
        actionsCol.add(readyButton).width(272).height(60).padBottom(10);
        actionsCol.row();

        TextButton leaveSalonBtn = makeButton("Quitter le salon", captionFont, 220, 40, 18,
            new Color(0.86f, 0.46f, 0.54f, 1f), new Color(0.95f, 0.58f, 0.65f, 1f));
        leaveSalonBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                leaveCurrentSalon();
            }
        });
        actionsCol.add(leaveSalonBtn).width(220).height(40);

        bodyRow.add(actionsCol).size(298, 202);
        view.add(bodyRow);

        updatePlayerList();
        return view;
    }

    // ============================================================
    // CARTE HORIZONTALE DU NIVEAU & LOGIQUE DE DÉBLOCAGE
    // ============================================================

    private void selectWorldTab(int worldId) {
        this.selectedWorldId = worldId;
        for (Map.Entry<Integer, TextButton> e : worldTabButtons.entrySet()) {
            e.getValue().setChecked(e.getKey() == worldId);
        }

        List<LevelDefinition> lvls = LevelManager.getInstance().getLevelsForWorld(worldId);
        if (!lvls.isEmpty()) {
            selectedWorldLevelIdx = Math.max(0, Math.min(selectedWorldLevelIdx, lvls.size() - 1));
            syncHostSelectedLevelIfAllowed(lvls.get(selectedWorldLevelIdx).id);
        }
        rebuildHorizontalLevelCard();
        refreshActionButtonsForLevelLock();
    }

    private void cycleLevelInCurrentWorld(int delta) {
        if (isConnectedToServer && !networkManager.isHost()) return;
        List<LevelDefinition> lvls = LevelManager.getInstance().getLevelsForWorld(selectedWorldId);
        if (lvls.isEmpty()) return;

        selectedWorldLevelIdx = (selectedWorldLevelIdx + delta + lvls.size()) % lvls.size();
        String newLevelId = lvls.get(selectedWorldLevelIdx).id;
        syncHostSelectedLevelIfAllowed(newLevelId);
        rebuildHorizontalLevelCard();
        refreshActionButtonsForLevelLock();
    }

    private void syncHostSelectedLevelIfAllowed(String levelId) {
        if (!isConnectedToServer || networkManager.isHost()) {
            if (ProgressionManager.getInstance().isLevelUnlocked(levelId)) {
                networkManager.setSelectedLevelId(levelId);
            }
        }
    }

    private LevelDefinition getDisplayedLevelOrNull() {
        List<LevelDefinition> lvls = LevelManager.getInstance().getLevelsForWorld(selectedWorldId);
        if (lvls.isEmpty()) return null;
        int idx = Math.max(0, Math.min(selectedWorldLevelIdx, lvls.size() - 1));
        return lvls.get(idx);
    }

    private boolean isDisplayedLevelPlayable() {
        // Un client qui rejoint un hôte peut toujours cliquer sur Prêt sur le niveau valide de l'hôte
        if (isConnectedToServer && !networkManager.isHost()) {
            return true;
        }
        LevelDefinition def = getDisplayedLevelOrNull();
        if (def == null) return false;
        return ProgressionManager.getInstance().isLevelUnlocked(def.id);
    }

    private void rebuildHorizontalLevelCard() {
        if (levelCardContainer == null) return;
        levelCardContainer.clear();

        FontManager fm = FontManager.getInstance();
        BitmapFont bodyFont = fm.getBody();
        BitmapFont smallFont = fm.getSmall();
        BitmapFont captionFont = fm.getCaption();
        ProgressionManager pm = ProgressionManager.getInstance();

        LevelDefinition def = getDisplayedLevelOrNull();
        if (def == null) {
            // Monde 2 ou Monde 3 fermé jusqu'à la Mise à jour Phase C (Option 2)
            levelCardContainer.setBackground(levelCardComingBg);
            levelCardContainer.pad(14, 26, 14, 26);

            String wTitle = selectedWorldId == 2
                ? "MONDE 2 : DUNES DOREES (DESERT)"
                : "MONDE 3 : PICS GLACES (NEIGE & GLACE)";
            levelCardContainer.add(new Label(wTitle,
                new Label.LabelStyle(bodyFont, new Color(1f, 0.94f, 0.60f, 1f)))).padBottom(8);
            levelCardContainer.row();

            Table pill = new Table();
            pill.setBackground(badgeComingBg);
            pill.pad(4, 16, 4, 16);
            pill.add(new Label("BIENTOT DISPONIBLE (Mise a jour Phase C)",
                new Label.LabelStyle(captionFont, new Color(1f, 0.96f, 0.75f, 1f))));
            levelCardContainer.add(pill).width(430).height(34).padBottom(8);
            levelCardContainer.row();

            String sub = "Ce monde est actuellement ferme. Revenez sur l'onglet Monde 1 : Plaines pour choisir un niveau a heberger !";
            levelCardContainer.add(new Label(sub,
                new Label.LabelStyle(captionFont, new Color(0.86f, 0.88f, 1f, 1f))));
            return;
        }

        // Pour un client connecté, le niveau envoyé par l'hôte est toujours jouable dans ce salon
        boolean unlocked = (isConnectedToServer && !networkManager.isHost()) || pm.isLevelUnlocked(def.id);
        ProgressionManager.LevelRecord rec = pm.getRecord(def.id);

        levelCardContainer.setBackground(unlocked ? levelCardUnlockedBg : levelCardLockedBg);
        levelCardContainer.pad(12, 18, 12, 18);

        boolean canChangeLevel = !isConnectedToServer || networkManager.isHost();

        // Flèche Gauche <
        if (canChangeLevel) {
            TextButton prevBtn = new TextButton("<", arrowBtnStyle);
            prevBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    cycleLevelInCurrentWorld(-1);
                }
            });
            AudioManager.attachUiSounds(prevBtn);
            levelCardContainer.add(prevBtn).size(44, 52).padRight(16);
        } else {
            levelCardContainer.add().width(20);
        }

        // Colonne Gauche de la Carte : Titre + Badge Débloqué/Verrouillé + 3 Étoiles + Record
        Table leftInfo = new Table();
        leftInfo.left();

        String shortName = def.displayName.contains(":")
            ? def.displayName.substring(def.displayName.indexOf(':') + 1).trim()
            : def.displayName;
        Color titleCol = unlocked ? new Color(0.24f, 0.14f, 0.42f, 1f) : new Color(0.34f, 0.33f, 0.42f, 1f);
        leftInfo.add(new Label("NIVEAU " + def.id + " : " + shortName,
            new Label.LabelStyle(bodyFont, titleCol))).left().padBottom(4);
        leftInfo.row();

        Table lockBadge = new Table();
        if (unlocked) {
            lockBadge.setBackground(badgeUnlockedBg);
            String badgeTxt = (isConnectedToServer && !networkManager.isHost()) ? "CHOISI PAR L'HOTE" : "DEBLOQUE";
            lockBadge.add(new Label(badgeTxt, new Label.LabelStyle(captionFont, Color.WHITE)));
            leftInfo.add(lockBadge).width(164).height(26).left().padBottom(6);
        } else {
            String prevId = def.worldId + "-" + Math.max(1, def.levelNumber - 1);
            lockBadge.setBackground(badgeLockedBg);
            lockBadge.add(new Label("VERROUILLE (Finir " + prevId + ")", new Label.LabelStyle(captionFont, Color.WHITE)));
            leftInfo.add(lockBadge).width(230).height(26).left().padBottom(6);
        }
        leftInfo.row();

        // Ligne Étoiles + Record côte à côte pour garder une hauteur ultra-propre
        Table starsAndRecord = new Table();
        boolean[] starFlags = {rec.starFinish, rec.starGems, rec.starTime};
        for (int i = 0; i < 3; i++) {
            Image st = new Image(starTex);
            if (!starFlags[i]) {
                st.setColor(0.22f, 0.18f, 0.32f, 0.32f);
            }
            starsAndRecord.add(st).size(36, 36).padRight(6);
        }
        String bestTimeStr = rec.bestTimeSeconds > 0f ? formatTime((int) Math.ceil(rec.bestTimeSeconds)) : "--:--";
        starsAndRecord.add(new Label("  Record : " + bestTimeStr + "  |  " + rec.bestScore + " pts",
            new Label.LabelStyle(captionFont, new Color(0.32f, 0.22f, 0.48f, 1f)))).padLeft(6);

        leftInfo.add(starsAndRecord).left();
        levelCardContainer.add(leftInfo).expandX().left().padRight(14);

        // Colonne Droite de la Carte : Encadré des 3 Conditions de Complétion (comme en Mode Solo !)
        Table goalsBox = new Table();
        goalsBox.setBackground(goalsBoxBg);
        goalsBox.left().pad(10, 16, 10, 16);

        goalsBox.add(new Label("CONDITIONS DE COMPLETION :",
            new Label.LabelStyle(captionFont, new Color(1f, 0.92f, 0.54f, 1f)))).left().padBottom(4);
        goalsBox.row();

        int totalGems = Math.max(3, def.gems.size());
        addGoalLine(goalsBox, captionFont, rec.starFinish, "1. Atteindre le drapeau final");
        addGoalLine(goalsBox, captionFont, rec.starGems,   "2. Gemmes secretes : " + rec.maxGemsFound + " / " + totalGems);
        addGoalLine(goalsBox, captionFont, rec.starTime,   "3. Chrono cible < " + formatTime((int) def.targetTime));

        levelCardContainer.add(goalsBox).size(410, 124).right();

        // Flèche Droite >
        if (canChangeLevel) {
            TextButton nextBtn = new TextButton(">", arrowBtnStyle);
            nextBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    cycleLevelInCurrentWorld(1);
                }
            });
            AudioManager.attachUiSounds(nextBtn);
            levelCardContainer.add(nextBtn).size(44, 52).padLeft(16);
        } else {
            levelCardContainer.add().width(20);
        }
    }

    private void addGoalLine(Table table, BitmapFont font, boolean done, String text) {
        Color c = done ? new Color(0.56f, 0.96f, 0.66f, 1f) : new Color(0.88f, 0.86f, 0.96f, 0.94f);
        String prefix = done ? "[OK]  " : "[  ]  ";
        table.add(new Label(prefix + text, new Label.LabelStyle(font, c))).left().padBottom(2);
        table.row();
    }

    private void refreshActionButtonsForLevelLock() {
        boolean playable = isDisplayedLevelPlayable();

        if (hostButton != null && !connectionCheckStarted) {
            hostButton.setDisabled(!playable);
            hostButton.setStyle(playable ? hostActiveStyle : hostLockedStyle);
            if (selectedWorldId != 1) {
                hostButton.setText("Monde bientot dispo");
            } else {
                hostButton.setText(playable ? "Heberger ce niveau" : "Niveau verrouille");
            }
        }

        if (readyButton != null && isConnectedToServer && networkManager.isHost()) {
            readyButton.setDisabled(!playable);
            if (!playable) {
                readyButton.setStyle(hostLockedStyle);
                readyButton.setText("Niveau verrouille");
            } else {
                readyButton.setStyle(isLocalReady ? readyRedStyle : readyGreenStyle);
                readyButton.setText(isLocalReady ? "Pas encore pret..." : "Je suis PRET !");
            }
        }
    }

    // ============================================================
    // GESTION DU PROFIL, DES PERSONNAGES & DU SALON RÉSEAU
    // ============================================================

    private void saveProfile() {
        if (pseudoField != null) {
            PlayerProfileManager.getInstance().setPseudo(pseudoField.getText());
        }
        PlayerProfileManager.getInstance().setFavoriteCharacter(selectedCharacter);
    }

    private void selectCharacter(String ch) {
        selectedCharacter = ch;
        PlayerProfileManager.getInstance().setFavoriteCharacter(ch);
        AudioManager.getInstance().playSwitch();
        networkManager.setLocalCharacter(ch);
        if (networkManager.isConnected()) {
            networkManager.sendCharacterChoice(ch);
        }
        refreshHeroSelectionVisuals();
    }

    private void refreshHeroSelectionVisuals() {
        for (int i = 0; i < HERO_KEYS.length; i++) {
            String key = HERO_KEYS[i];
            boolean sel = key.equals(selectedCharacter);
            TextButton btn = heroButtons.get(key);
            if (btn != null) {
                btn.setChecked(sel);
                btn.setText(sel ? "> " + HERO_LABELS[i] + " <" : HERO_LABELS[i]);
            }
            Table ped = heroPedestals.get(key);
            if (ped != null) {
                ped.setBackground(sel ? pedSelectedBg.get(key) : pedNormalBg);
            }
        }
    }

    private void hostGame() {
        LevelDefinition def = getDisplayedLevelOrNull();
        if (def == null || !ProgressionManager.getInstance().isLevelUnlocked(def.id)) {
            setStatus("Selectionnez d'abord un niveau debloque pour heberger !");
            return;
        }

        saveProfile();
        LanDiscoveryManager.getInstance().stopClientScanning();
        setStatus("Demarrage du salon LAN sur le niveau " + def.id + "...");
        hostButton.setDisabled(true);
        joinButton.setDisabled(true);

        networkManager.setSoloMode(false);
        networkManager.setLocalPlayerName(PlayerProfileManager.getInstance().getPseudo());
        networkManager.setLocalCharacter(selectedCharacter);
        networkManager.startHost(def.id);

        new Thread(() -> {
            try {
                Thread.sleep(350);
                Gdx.app.postRunnable(() -> {
                    connectionCheckStarted = true;
                    networkManager.connectToHost("localhost");
                });
            } catch (InterruptedException ignored) {}
        }).start();
    }

    private void joinGame() {
        String ip = ipField != null ? ipField.getText().trim() : "";
        if (ip.isEmpty()) {
            setStatus("Veuillez saisir l'adresse IP de l'hote.");
            return;
        }
        lastIp = ip;
        saveProfile();
        LanDiscoveryManager.getInstance().stopClientScanning();
        setStatus("Connexion au salon " + ip + "...");
        hostButton.setDisabled(true);
        joinButton.setDisabled(true);

        networkManager.setSoloMode(false);
        networkManager.setLocalPlayerName(PlayerProfileManager.getInstance().getPseudo());
        networkManager.setLocalCharacter(selectedCharacter);
        connectionCheckStarted = true;
        networkManager.connectToHost(ip);
    }

    private void joinDiscoveredRoom(DiscoveredRoom room) {
        if (room == null || connectionCheckStarted) return;
        lastIp = room.hostAddress;
        if (ipField != null) ipField.setText(room.hostAddress);
        saveProfile();
        LanDiscoveryManager.getInstance().stopClientScanning();

        setStatus("Connexion directe au salon de " + room.hostPseudo + " (" + room.hostAddress + ")...");
        if (hostButton != null) hostButton.setDisabled(true);
        if (joinButton != null) joinButton.setDisabled(true);

        networkManager.setSoloMode(false);
        networkManager.setLocalPlayerName(PlayerProfileManager.getInstance().getPseudo());
        networkManager.setLocalCharacter(selectedCharacter);
        connectionCheckStarted = true;
        networkManager.connectToHost(room.hostAddress, room.tcpPort, room.udpPort);
    }

    private void refreshDiscoveredRoomsList() {
        if (discoveredRoomsTable == null) return;
        discoveredRoomsTable.clear();
        BitmapFont captionFont = FontManager.getInstance().getCaption();

        List<DiscoveredRoom> rooms = LanDiscoveryManager.getInstance().getDiscoveredRooms();
        if (rooms.isEmpty()) {
            Label empty = new Label("Recherche automatique de salons ouverts sur le reseau local...",
                new Label.LabelStyle(captionFont, new Color(0.72f, 0.70f, 0.90f, 0.90f)));
            discoveredRoomsTable.add(empty).pad(18);
            return;
        }

        for (final DiscoveredRoom room : rooms) {
            Table row = new Table();
            row.setBackground(discoveredRowBg);
            row.pad(3, 10, 3, 6);

            String info = "Salon de " + room.hostPseudo + "  |  Niv. " + room.levelId
                + " (" + room.playerCount + "/" + room.maxPlayers + ")";
            row.add(new Label(info, new Label.LabelStyle(captionFont, Color.WHITE))).left().expandX();

            TextButton qJoin = new TextButton("Rejoindre", quickJoinBtnStyle);
            qJoin.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    joinDiscoveredRoom(room);
                }
            });
            AudioManager.attachUiSounds(qJoin);
            row.add(qJoin).size(98, 28).right();

            discoveredRoomsTable.add(row).size(472, 36).padBottom(4);
            discoveredRoomsTable.row();
        }
    }

    private void showSalonView() {
        connectionView.setVisible(false);
        salonView.setVisible(true);
        isLocalReady = false;

        if (networkManager.isHost()) {
            try {
                String ip = InetAddress.getLocalHost().getHostAddress();
                hostIpPillLabel.setText("IP Hote a partager : " + ip);
                setStatus("Salon ouvert ! Donnez l'IP " + ip + " a vos amis.");
            } catch (Exception e) {
                hostIpPillLabel.setText("Hote du salon LAN");
                setStatus("Salon ouvert ! Partagez votre IP locale avec vos amis.");
            }
        } else {
            hostIpPillLabel.setText("Connecte au salon de " + lastIp);
            setStatus("Connecte ! Choisissez votre heros et cliquez sur Je suis PRET !");
        }
        rebuildHorizontalLevelCard();
        refreshActionButtonsForLevelLock();
    }

    private void leaveCurrentSalon() {
        networkManager.setNetworkListener(null);
        if (networkManager.isConnected() || networkManager.isHost()) {
            networkManager.disconnect();
        }
        networkManager.setNetworkListener(this);

        isConnectedToServer = false;
        connectionCheckStarted = false;
        isLocalReady = false;
        allPlayersReady = false;
        lobbyPlayers.clear();
        updatePlayerList();

        salonView.setVisible(false);
        connectionView.setVisible(true);
        if (joinButton != null) joinButton.setDisabled(false);
        rebuildHorizontalLevelCard();
        refreshActionButtonsForLevelLock();
        LanDiscoveryManager.getInstance().startClientScanning();
        lastDiscoveryRevision = -1;
        refreshDiscoveredRoomsList();
        setStatus("Vous avez quitte le salon.");
    }

    private void toggleReady() {
        if (networkManager.isHost() && !isDisplayedLevelPlayable()) {
            setStatus("Ce niveau est verrouille ! Choisissez un niveau debloque avec < >.");
            return;
        }
        AudioManager.getInstance().playSwitch();
        isLocalReady = !isLocalReady;
        readyButton.setStyle(isLocalReady ? readyRedStyle : readyGreenStyle);
        readyButton.setText(isLocalReady ? "Pas encore pret..." : "Je suis PRET !");
        networkManager.sendReadyState(isLocalReady);
    }

    private void updatePlayerList() {
        if (playerListTable == null) return;
        playerListTable.clear();
        BitmapFont captionFont = FontManager.getInstance().getCaption();

        int count = lobbyPlayers.size();
        if (salonHeaderLabel != null) {
            salonHeaderLabel.setText("EQUIPAGE DANS LE SALON (" + count + " joueur" + (count > 1 ? "s" : "") + ")");
        }

        if (lobbyPlayers.isEmpty()) {
            playerListTable.add(new Label("En attente de la liste des joueurs...",
                new Label.LabelStyle(captionFont, new Color(0.80f, 0.78f, 0.96f, 1f)))).pad(16);
            return;
        }

        for (LobbyStateMessage.LobbyPlayerData p : lobbyPlayers.values()) {
            Table row = new Table();
            row.setBackground(playerRowBg);
            row.pad(4, 12, 4, 12);

            Texture head = characterHudHeads.get(p.characterType != null ? p.characterType : "beige");
            if (head != null) {
                row.add(new Image(new TextureRegion(head))).size(30, 30).padRight(10);
            } else {
                row.add().size(30, 30).padRight(10);
            }

            String nm = (p.playerName != null ? p.playerName : ("Joueur " + p.playerId))
                + (p.isHost ? " [Hote]" : "");
            row.add(new Label(nm, new Label.LabelStyle(captionFont, Color.WHITE)))
                .width(230).left().padRight(10);

            row.add(new Label("Heros : " + charDisplayName(p.characterType),
                new Label.LabelStyle(captionFont, charColor(p.characterType))))
                .expandX().left();

            Table statusPill = new Table();
            statusPill.setBackground(p.isReady ? readyPillGreenBg : readyPillOrangeBg);
            statusPill.add(new Label(p.isReady ? "PRET !" : "Attente",
                new Label.LabelStyle(captionFont, Color.WHITE)));
            row.add(statusPill).size(88, 26).right();

            playerListTable.add(row).size(574, 42).padBottom(5);
            playerListTable.row();
        }
    }

    private String charDisplayName(String t) {
        if (t == null) return "Beige";
        switch (t) {
            case "beige":  return "Beige";
            case "green":  return "Vert";
            case "pink":   return "Rose";
            case "purple": return "Violet";
            case "yellow": return "Jaune";
            default:       return t;
        }
    }

    private void setStatus(String msg) {
        if (statusLabel != null) {
            statusLabel.setText(msg);
        }
    }

    private String formatTime(int seconds) {
        int s = Math.max(0, seconds);
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    // ============================================================
    // BOUCLE DE RENDU & CALLBACKS KRYONET
    // ============================================================

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0.58f, 0.80f, 0.97f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        if (gameStartSignalReceived && !gameScreenCreated) {
            gameScreenCreated = true;
            LanDiscoveryManager.getInstance().stopClientScanning();
            game.setScreen(new GameScreen(game, networkManager, selectedCharacter));
            return;
        }

        if (!isConnectedToServer && !connectionCheckStarted) {
            int rev = LanDiscoveryManager.getInstance().getRevision();
            if (rev != lastDiscoveryRevision) {
                lastDiscoveryRevision = rev;
                refreshDiscoveredRoomsList();
            }
        }

        if (connectionCheckStarted && networkManager.isConnected() && !isConnectedToServer) {
            isConnectedToServer = true;
            showSalonView();
        }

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

    @Override
    public void onLobbyStateReceived(LobbyStateMessage message) {
        Gdx.app.postRunnable(() -> {
            // Synchroniser la carte du niveau chez les clients quand l'hôte change de niveau
            if (!networkManager.isHost() && message.selectedLevelId != null) {
                LevelDefinition hostLvl = LevelManager.getInstance().getLevelOrNull(message.selectedLevelId);
                if (hostLvl != null) {
                    selectedWorldId = hostLvl.worldId;
                    List<LevelDefinition> wLvls = LevelManager.getInstance().getLevelsForWorld(selectedWorldId);
                    for (int i = 0; i < wLvls.size(); i++) {
                        if (wLvls.get(i).id.equals(hostLvl.id)) {
                            selectedWorldLevelIdx = i;
                            break;
                        }
                    }
                    for (Map.Entry<Integer, TextButton> e : worldTabButtons.entrySet()) {
                        e.getValue().setChecked(e.getKey() == selectedWorldId);
                    }
                    rebuildHorizontalLevelCard();
                }
            }

            lobbyPlayers.clear();
            LobbyStateMessage.LobbyPlayerData host = null;
            for (LobbyStateMessage.LobbyPlayerData p : message.players.values()) {
                if (p.isHost) host = p;
            }
            if (host != null) lobbyPlayers.put(host.playerId, host);
            for (LobbyStateMessage.LobbyPlayerData p : message.players.values()) {
                if (!p.isHost) lobbyPlayers.put(p.playerId, p);
            }

            allPlayersReady = message.allPlayersReady;
            updatePlayerList();

            if (allReadyLabel != null) {
                BitmapFont cf = FontManager.getInstance().getCaption();
                if (allPlayersReady) {
                    allReadyLabel.setText("Tous prets ! Lancement imminent...");
                    allReadyLabel.setStyle(new Label.LabelStyle(cf, new Color(0.48f, 0.96f, 0.58f, 1f)));
                } else {
                    allReadyLabel.setText("En attente que tous les joueurs soient prets...");
                    allReadyLabel.setStyle(new Label.LabelStyle(cf, new Color(1f, 0.82f, 0.44f, 1f)));
                }
            }
        });
    }

    @Override public void onPlayerReadyStateReceived(LobbyStateMessage message) {}

    @Override
    public void onGameStartReceived() {
        Gdx.app.postRunnable(() -> gameStartSignalReceived = true);
    }

    @Override public void onConnectedToServer() {}
    @Override public void onPlayerJoined(PlayerJoinMessage message) {}
    @Override public void onPlayerLeft(PlayerLeaveMessage message) {}
    @Override public void onGameStateReceived(GameStateMessage message) {}

    @Override
    public void onDisconnectedFromServer() {
        Gdx.app.postRunnable(() -> {
            isConnectedToServer = false;
            connectionCheckStarted = false;
            gameScreenCreated = false;
            isLocalReady = false;
            lobbyPlayers.clear();
            updatePlayerList();

            if (salonView != null) salonView.setVisible(false);
            if (connectionView != null) connectionView.setVisible(true);
            if (joinButton != null) joinButton.setDisabled(false);
            rebuildHorizontalLevelCard();
            refreshActionButtonsForLevelLock();
            LanDiscoveryManager.getInstance().startClientScanning();
            lastDiscoveryRevision = -1;
            refreshDiscoveredRoomsList();
            setStatus("Deconnecte du salon.");
        });
    }

    @Override
    public void onConnectionFailed(String reason) {
        Gdx.app.postRunnable(() -> {
            isConnectedToServer = false;
            connectionCheckStarted = false;
            gameScreenCreated = false;
            if (joinButton != null) joinButton.setDisabled(false);
            refreshActionButtonsForLevelLock();
            LanDiscoveryManager.getInstance().startClientScanning();
            lastDiscoveryRevision = -1;
            refreshDiscoveredRoomsList();
            setStatus("Echec de connexion : " + reason);
        });
    }

    @Override public void onPlatformStateReceived(PlatformStateMessage message) {}
    @Override public void onCollectibleStateReceived(CollectibleStateMessage message) {}
    @Override public void onGameTimerReceived(GameTimerMessage message) {}
    @Override public void onFinishFlagStateReceived(FinishFlagStateMessage message) {}
    @Override public void onSpikeStateReceived(SpikeStateMessage message) {}
    @Override public void onPlayerRespawned(PlayerRespawnMessage message) {}
    @Override public void onPlayerCharacterChanged(PlayerCharacterMessage message) {}

    @Override
    public void resize(int w, int h) {
        stage.getViewport().update(w, h, true);
    }

    @Override public void pause() {}
    @Override public void resume() {}
    @Override public void hide() {
        LanDiscoveryManager.getInstance().stopClientScanning();
    }

    @Override
    public void dispose() {
        LanDiscoveryManager.getInstance().stopClientScanning();
        if (batch != null) batch.dispose();
        if (stage != null) stage.dispose();
        for (Texture t : ownedTextures) {
            if (t != null) t.dispose();
        }
        ownedTextures.clear();
        characterSprites.clear();
        characterHudHeads.clear();
    }
}
