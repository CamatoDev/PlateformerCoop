package com.vortexmakers.plateformer.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.ControlsManager;
import com.vortexmakers.plateformer.utils.ControlsManager.Action;
import com.vortexmakers.plateformer.utils.FontManager;

import java.util.EnumMap;
import java.util.Map;

/**
 * PAUSEMENU - Menu Pause In-Game harmonisé au style Kawaii de SettingsScreen :
 * - Réglages en direct : Musique, SFX, Plein Écran
 * - Reconfiguration complète Clavier (AZERTY / QWERTY / Touches libres) & Manette en pleine partie !
 * - Boutons Reprendre & Quitter la partie (avec dialogue de confirmation sécurisé).
 */
public class PauseMenu {

    public interface Callbacks {
        void onResume();
        void onQuitConfirmed();
    }

    private static final int PANEL_W = 836;
    private static final int PANEL_H = 656;
    private static final int CONFIRM_W = 540;
    private static final int CONFIRM_H = 300;

    private final Callbacks callbacks;
    private final boolean isHost;

    private Stage stage;
    private final Array<Texture> textures = new Array<>();

    private Image dim;
    private Table confirmLayer;
    private boolean confirmVisible = false;

    private Slider musicSlider, sfxSlider;
    private Label musicValue, sfxValue;
    private TextButton fullscreenBtn;
    private boolean syncing = false;

    // Rebinding Clavier & Manette en direct dans la pause
    private TextButton azertyPresetBtn;
    private TextButton qwertyPresetBtn;
    private Table gamepadStatusPill;
    private Label gamepadStatusLabel;
    private TextureRegionDrawable padConnectedPillBg;
    private TextureRegionDrawable padDisconnectedPillBg;
    private boolean lastPadConnectedState = false;

    private final Map<Action, TextButton> keyBindButtons = new EnumMap<>(Action.class);
    private final Map<Action, TextButton> padBindButtons = new EnumMap<>(Action.class);
    private Label rebindHintLabel;

    private Action awaitingKeyAction = null;
    private Action awaitingPadAction = null;

    private TextButton.TextButtonStyle keyNormalStyle;
    private TextButton.TextButtonStyle padNormalStyle;
    private TextButton.TextButtonStyle captureActiveStyle;
    private TextButton.TextButtonStyle presetActiveStyle;
    private TextButton.TextButtonStyle presetInactiveStyle;

    public PauseMenu(Callbacks callbacks, boolean isHost) {
        this.callbacks = callbacks;
        this.isHost = isHost;
        build();
    }

    // ============================================================
    // OUTILS GRAPHIQUES SDF KAWAII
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
        textures.add(t);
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
        textures.add(t);
        return t;
    }

    private Texture circle(int d, Color c) {
        Pixmap px = new Pixmap(d, d, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        px.setColor(c);
        px.fillCircle(d / 2, d / 2, d / 2 - 1);
        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        textures.add(t);
        return t;
    }

    private Texture solid(Color c) {
        Pixmap px = new Pixmap(2, 2, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        px.setColor(c);
        px.fill();
        Texture t = new Texture(px);
        px.dispose();
        textures.add(t);
        return t;
    }

    private TextureRegionDrawable drawable(Texture t) {
        return new TextureRegionDrawable(new TextureRegion(t));
    }

    private TextButton.TextButtonStyle makeBtnStyle(BitmapFont font, int w, int h, int r, Color up, Color over, Color fontCol) {
        TextButton.TextButtonStyle s = new TextButton.TextButtonStyle();
        s.font = font;
        s.fontColor = fontCol;
        s.up   = drawable(makeRoundRect(w, h, r, up));
        s.over = drawable(makeRoundRect(w, h, r, over));
        s.down = drawable(makeRoundRect(w, h, r, new Color(up.r * 0.85f, up.g * 0.85f, up.b * 0.85f, 1f)));
        return s;
    }

    private TextButton button(String text, BitmapFont font, int w, int h, Color up, Color over) {
        TextButton b = new TextButton(text, makeBtnStyle(font, w, h, 24, up, over, Color.WHITE));
        AudioManager.attachUiSounds(b);
        return b;
    }

    // ============================================================
    // CONSTRUCTION DU PANNEAU PAUSE HARMONISÉ
    // ============================================================
    private void build() {
        stage = new Stage(new ExtendViewport(1080, 720));

        FontManager fm = FontManager.getInstance();
        BitmapFont titleFont   = fm.getSubtitle();
        BitmapFont bodyFont    = fm.getBody();
        BitmapFont smallFont   = fm.getSmall();
        BitmapFont captionFont = fm.getCaption();

        final AudioManager audio = AudioManager.getInstance();

        keyNormalStyle = makeBtnStyle(captionFont, 184, 36, 14,
            new Color(0.24f, 0.16f, 0.44f, 1f), new Color(0.35f, 0.25f, 0.60f, 1f),
            new Color(1f, 0.95f, 0.68f, 1f));

        padNormalStyle = makeBtnStyle(captionFont, 198, 36, 14,
            new Color(0.18f, 0.36f, 0.54f, 1f), new Color(0.26f, 0.48f, 0.70f, 1f),
            new Color(0.78f, 0.96f, 1f, 1f));

        captureActiveStyle = makeBtnStyle(captionFont, 198, 36, 14,
            new Color(0.95f, 0.66f, 0.20f, 1f), new Color(0.98f, 0.75f, 0.32f, 1f),
            Color.WHITE);

        presetActiveStyle = makeBtnStyle(captionFont, 168, 34, 16,
            new Color(0.38f, 0.80f, 0.48f, 1f), new Color(0.48f, 0.88f, 0.58f, 1f),
            Color.WHITE);

        presetInactiveStyle = makeBtnStyle(captionFont, 168, 34, 16,
            new Color(0.54f, 0.48f, 0.78f, 0.92f), new Color(0.66f, 0.60f, 0.88f, 1f),
            Color.WHITE);

        padConnectedPillBg = drawable(makeRoundRect(220, 32, 16, new Color(0.26f, 0.72f, 0.46f, 0.95f)));
        padDisconnectedPillBg = drawable(makeRoundRect(220, 32, 16, new Color(0.46f, 0.44f, 0.62f, 0.90f)));

        // Voile sombre derrière le panneau
        dim = new Image(drawable(solid(new Color(0.05f, 0.03f, 0.14f, 0.64f))));
        dim.setSize(1080, 720);
        stage.addActor(dim);

        // ---------- PANNEAU PRINCIPAL (Style Kawaii identique à SettingsScreen) ----------
        Table panel = new Table();
        panel.setBackground(drawable(makeKawaiiFrame(PANEL_W, PANEL_H, 34f,
            new Color(0.96f, 0.97f, 1.00f, 0.97f),
            new Color(0.88f, 0.91f, 1.00f, 0.97f),
            new Color(0.62f, 0.54f, 0.92f, 1f))));
        panel.top().pad(16, 28, 16, 28);

        Label.LabelStyle headerStyle = new Label.LabelStyle(titleFont, new Color(0.26f, 0.16f, 0.48f, 1f));
        Label.LabelStyle labelStyle  = new Label.LabelStyle(captionFont, new Color(0.20f, 0.14f, 0.36f, 1f));
        Label.LabelStyle valStyle    = new Label.LabelStyle(smallFont, new Color(0.36f, 0.24f, 0.62f, 1f));

        // 1. Barre d'en-tête : PAUSE + Plein écran
        Table topHeader = new Table();
        topHeader.add(new Label("PAUSE - OPTIONS & CONTROLES", headerStyle)).left().expandX();
        topHeader.add(new Label("Plein Ecran :", labelStyle)).padRight(8);

        fullscreenBtn = new TextButton("NON",
            makeBtnStyle(captionFont, 130, 36, 17,
                new Color(0.50f, 0.70f, 0.95f, 1f), new Color(0.62f, 0.80f, 1.00f, 1f), Color.WHITE));
        fullscreenBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent e, float x, float y) {
                if (Gdx.graphics.isFullscreen()) {
                    Gdx.graphics.setWindowedMode(1080, 720);
                    fullscreenBtn.setText("NON");
                } else {
                    Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
                    fullscreenBtn.setText("OUI");
                }
            }
        });
        AudioManager.attachUiSounds(fullscreenBtn);
        topHeader.add(fullscreenBtn).size(130, 36).right();

        panel.add(topHeader).width(770).padBottom(10);
        panel.row();

        // 2. Carte Audio (770 x 106)
        Table audioCard = new Table();
        audioCard.setBackground(drawable(makeRoundRect(770, 106, 20, new Color(1f, 1f, 1f, 0.76f))));
        audioCard.pad(10, 22, 10, 22);

        Slider.SliderStyle ss = new Slider.SliderStyle();
        ss.background = drawable(makeRoundRect(340, 12, 6, new Color(0.75f, 0.80f, 0.94f, 1f)));
        ss.knobBefore = drawable(makeRoundRect(340, 12, 6, new Color(0.62f, 0.50f, 0.92f, 1f)));
        ss.knob       = drawable(circle(24, new Color(0.34f, 0.22f, 0.58f, 1f)));

        musicSlider = new Slider(0f, 1f, 0.05f, false, ss);
        musicValue  = new Label("", valStyle);
        musicSlider.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                musicValue.setText(Math.round(musicSlider.getValue() * 100) + "%");
                if (!syncing) audio.setMusicVolume(musicSlider.getValue());
            }
        });

        sfxSlider = new Slider(0f, 1f, 0.05f, false, ss);
        sfxValue  = new Label("", valStyle);
        sfxSlider.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                sfxValue.setText(Math.round(sfxSlider.getValue() * 100) + "%");
                if (!syncing) audio.setSfxVolume(sfxSlider.getValue());
            }
        });

        audioCard.add(new Label("Volume Musique", labelStyle)).left().width(210).padBottom(6);
        audioCard.add(musicSlider).width(390).height(28).padBottom(6);
        audioCard.add(musicValue).width(80).right().padBottom(6);
        audioCard.row();

        audioCard.add(new Label("Effets Sonores (SFX)", labelStyle)).left().width(210);
        audioCard.add(sfxSlider).width(390).height(28);
        audioCard.add(sfxValue).width(80).right();

        panel.add(audioCard).size(770, 106).padBottom(12);
        panel.row();

        // 3. Carte Reconfiguration Clavier & Manette en Direct (770 x 364)
        Table controlsCard = new Table();
        controlsCard.setBackground(drawable(makeRoundRect(770, 364, 22, new Color(1f, 1f, 1f, 0.82f))));
        controlsCard.top().pad(12, 18, 10, 18);

        Table presetRow = new Table();

        azertyPresetBtn = new TextButton("AZERTY (Q/D/Z)", presetActiveStyle);
        azertyPresetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                cancelCapture();
                ControlsManager.getInstance().applyAzertyPreset();
                AudioManager.getInstance().playSwitch();
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(azertyPresetBtn);

        qwertyPresetBtn = new TextButton("QWERTY (A/D/W)", presetInactiveStyle);
        qwertyPresetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                cancelCapture();
                ControlsManager.getInstance().applyQwertyPreset();
                AudioManager.getInstance().playSwitch();
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(qwertyPresetBtn);

        TextButton resetPadBtn = new TextButton("Reset Manette",
            makeBtnStyle(captionFont, 146, 34, 16,
                new Color(0.42f, 0.58f, 0.80f, 1f), new Color(0.54f, 0.70f, 0.90f, 1f), Color.WHITE));
        resetPadBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                cancelCapture();
                ControlsManager.getInstance().resetGamepadDefaults();
                AudioManager.getInstance().playSwitch();
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(resetPadBtn);

        gamepadStatusPill = new Table();
        gamepadStatusPill.setBackground(padDisconnectedPillBg);
        gamepadStatusPill.pad(4, 10, 4, 10);
        gamepadStatusLabel = new Label("Manette : Aucune", new Label.LabelStyle(captionFont, Color.WHITE));
        gamepadStatusPill.add(gamepadStatusLabel);

        presetRow.add(azertyPresetBtn).size(168, 34).padRight(8);
        presetRow.add(qwertyPresetBtn).size(168, 34).padRight(8);
        presetRow.add(resetPadBtn).size(146, 34).padRight(10);
        presetRow.add(gamepadStatusPill).size(226, 32).right();

        controlsCard.add(presetRow).growX().padBottom(10);
        controlsCard.row();

        Label.LabelStyle colHead = new Label.LabelStyle(captionFont, new Color(0.38f, 0.26f, 0.62f, 1f));
        Table headerCols = new Table();
        headerCols.pad(0, 12, 2, 12);
        headerCols.add(new Label("Action en jeu", colHead)).width(310).left();
        headerCols.add(new Label("Touche Clavier", colHead)).width(196).center();
        headerCols.add(new Label("Bouton Manette", colHead)).width(206).center();
        controlsCard.add(headerCols).growX().padBottom(4);
        controlsCard.row();

        Table rowsTable = new Table();
        addDualBindRow(rowsTable, Action.MOVE_LEFT,  "Aller a gauche (+ Fleche G. / Stick)", captionFont);
        addDualBindRow(rowsTable, Action.MOVE_RIGHT, "Aller a droite (+ Fleche D. / Stick)", captionFont);
        addDualBindRow(rowsTable, Action.JUMP,       "Sauter (+ ESPACE & Fleche Haut)",      captionFont);
        addDualBindRow(rowsTable, Action.PAUSE,      "Menu Pause (+ Echap)",                 captionFont);

        controlsCard.add(rowsTable).padBottom(8);
        controlsCard.row();

        rebindHintLabel = new Label(
            "Cliquez sur une case Clavier ou Manette pour la modifier en direct (ESPACE saute toujours !).",
            new Label.LabelStyle(captionFont, new Color(0.34f, 0.26f, 0.54f, 1f))
        );
        controlsCard.add(rebindHintLabel);

        panel.add(controlsCard).size(770, 364).padBottom(14);
        panel.row();

        // 4. Ligne inférieure : Reprendre & Quitter côte à côte
        Table bottomBtns = new Table();
        TextButton resumeBtn = button("Reprendre la partie", bodyFont, 310, 52,
            new Color(0.42f, 0.82f, 0.48f, 1f), new Color(0.54f, 0.90f, 0.60f, 1f));
        resumeBtn.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) {
                cancelCapture();
                callbacks.onResume();
            }
        });

        TextButton quitBtn = button("Quitter la partie", bodyFont, 310, 52,
            new Color(0.96f, 0.52f, 0.62f, 1f), new Color(1.00f, 0.66f, 0.74f, 1f));
        quitBtn.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) {
                cancelCapture();
                showConfirm(true);
            }
        });

        bottomBtns.add(resumeBtn).size(310, 52).padRight(24);
        bottomBtns.add(quitBtn).size(310, 52);
        panel.add(bottomBtns);

        Table mainLayer = new Table();
        mainLayer.setFillParent(true);
        mainLayer.add(panel).size(PANEL_W, PANEL_H);
        stage.addActor(mainLayer);

        // ---------- CONFIRMATION "QUITTER ?" ----------
        confirmLayer = new Table();
        confirmLayer.setFillParent(true);
        confirmLayer.setBackground(drawable(solid(new Color(0.03f, 0.02f, 0.10f, 0.58f))));
        confirmLayer.setTouchable(Touchable.enabled);

        Table confirmPanel = new Table();
        confirmPanel.setBackground(drawable(makeKawaiiFrame(CONFIRM_W, CONFIRM_H, 32f,
            new Color(1.00f, 0.92f, 0.95f, 0.99f),
            new Color(1.00f, 0.84f, 0.89f, 0.99f),
            new Color(0.92f, 0.48f, 0.60f, 1f))));
        confirmPanel.top().pad(22, 28, 22, 28);

        Label.LabelStyle confirmTitle = new Label.LabelStyle(titleFont, new Color(0.58f, 0.16f, 0.30f, 1f));
        confirmPanel.add(new Label("Quitter la partie ?", confirmTitle)).colspan(2).padBottom(14);
        confirmPanel.row();

        String msg = isHost
            ? "Vous etes l'hote : quitter arretera la partie pour TOUS les joueurs !"
            : "Vous retournerez au menu. Les autres joueurs continuent la course.";
        Label msgLabel = new Label(msg, new Label.LabelStyle(smallFont, new Color(0.32f, 0.16f, 0.28f, 1f)));
        msgLabel.setWrap(true);
        msgLabel.setAlignment(Align.center);
        confirmPanel.add(msgLabel).colspan(2).width(CONFIRM_W - 70).padBottom(24);
        confirmPanel.row();

        TextButton yesBtn = button("Oui, quitter", bodyFont, 214, 50,
            new Color(0.95f, 0.42f, 0.55f, 1f), new Color(1.00f, 0.58f, 0.68f, 1f));
        yesBtn.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { callbacks.onQuitConfirmed(); }
        });
        TextButton noBtn = button("Non, rester", bodyFont, 214, 50,
            new Color(0.42f, 0.82f, 0.48f, 1f), new Color(0.55f, 0.90f, 0.60f, 1f));
        noBtn.addListener(new ClickListener() {
            @Override public void clicked(InputEvent e, float x, float y) { showConfirm(false); }
        });
        confirmPanel.add(yesBtn).size(214, 50).padRight(16);
        confirmPanel.add(noBtn).size(214, 50);

        confirmLayer.add(confirmPanel).size(CONFIRM_W, CONFIRM_H);
        confirmLayer.setVisible(false);
        stage.addActor(confirmLayer);

        installCaptureInputListener();
        syncFromSettings();
    }

    private void addDualBindRow(Table container, final Action action, String actionText, BitmapFont captionFont) {
        Table row = new Table();
        row.setBackground(drawable(makeRoundRect(732, 46, 14, new Color(0.92f, 0.90f, 0.98f, 0.95f))));
        row.pad(4, 14, 4, 10);

        row.add(new Label(actionText,
            new Label.LabelStyle(captionFont, new Color(0.22f, 0.14f, 0.40f, 1f)))).width(308).left();

        TextButton keyBtn = new TextButton("", keyNormalStyle);
        keyBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                AudioManager.getInstance().playClick();
                awaitingPadAction = null;
                awaitingKeyAction = (awaitingKeyAction == action) ? null : action;
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(keyBtn);
        keyBindButtons.put(action, keyBtn);
        row.add(keyBtn).size(184, 36).padRight(14);

        TextButton padBtn = new TextButton("", padNormalStyle);
        padBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                AudioManager.getInstance().playClick();
                awaitingKeyAction = null;
                awaitingPadAction = (awaitingPadAction == action) ? null : action;
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(padBtn);
        padBindButtons.put(action, padBtn);
        row.add(padBtn).size(198, 36);

        container.add(row).size(732, 46).padBottom(6);
        container.row();
    }

    private void installCaptureInputListener() {
        stage.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (awaitingPadAction != null) {
                    if (keycode == Input.Keys.ESCAPE) {
                        cancelCapture();
                        AudioManager.getInstance().playClick();
                        refreshControlsUI();
                        return true;
                    }
                    return false;
                }

                if (awaitingKeyAction == null) {
                    return false;
                }

                if (keycode == Input.Keys.ESCAPE) {
                    cancelCapture();
                    AudioManager.getInstance().playClick();
                    refreshControlsUI();
                    return true;
                }

                if (ControlsManager.getInstance().setKey(awaitingKeyAction, keycode)) {
                    awaitingKeyAction = null;
                    AudioManager.getInstance().playSwitch();
                    refreshControlsUI();
                } else {
                    rebindHintLabel.setText("Touche reservee — choisissez une autre touche (ou Echap pour annuler).");
                }
                return true;
            }
        });
    }

    private void cancelCapture() {
        awaitingKeyAction = null;
        awaitingPadAction = null;
    }

    public boolean isCapturingBinding() {
        return awaitingKeyAction != null || awaitingPadAction != null;
    }

    private void showConfirm(boolean visible) {
        confirmVisible = visible;
        confirmLayer.setVisible(visible);
    }

    private void syncFromSettings() {
        AudioManager audio = AudioManager.getInstance();
        syncing = true;
        musicSlider.setValue(audio.getMusicVolume());
        sfxSlider.setValue(audio.getSfxVolume());
        syncing = false;
        musicValue.setText(Math.round(audio.getMusicVolume() * 100) + "%");
        sfxValue.setText(Math.round(audio.getSfxVolume() * 100) + "%");
        fullscreenBtn.setText(Gdx.graphics.isFullscreen() ? "OUI" : "NON");
        refreshControlsUI();
    }

    private void refreshControlsUI() {
        ControlsManager cm = ControlsManager.getInstance();
        String preset = cm.getActivePreset();

        if (azertyPresetBtn != null) {
            azertyPresetBtn.setStyle(ControlsManager.PRESET_AZERTY.equals(preset) ? presetActiveStyle : presetInactiveStyle);
        }
        if (qwertyPresetBtn != null) {
            qwertyPresetBtn.setStyle(ControlsManager.PRESET_QWERTY.equals(preset) ? presetActiveStyle : presetInactiveStyle);
        }

        refreshGamepadStatusBadge();

        for (Action act : Action.values()) {
            TextButton kb = keyBindButtons.get(act);
            if (kb != null) {
                if (act == awaitingKeyAction) {
                    kb.setStyle(captureActiveStyle);
                    kb.setText("Touche...");
                } else {
                    kb.setStyle(keyNormalStyle);
                    kb.setText(ControlsManager.formatKeyName(cm.getKey(act)));
                }
            }

            TextButton pb = padBindButtons.get(act);
            if (pb != null) {
                if (act == awaitingPadAction) {
                    pb.setStyle(captureActiveStyle);
                    pb.setText("Bouton manette...");
                } else {
                    pb.setStyle(padNormalStyle);
                    pb.setText(ControlsManager.formatGamepadButtonName(cm.getGamepadButton(act)));
                }
            }
        }

        if (rebindHintLabel != null) {
            if (awaitingKeyAction != null) {
                rebindHintLabel.setText("Appuyez sur la touche clavier souhaitee (ou Echap pour annuler)...");
            } else if (awaitingPadAction != null) {
                rebindHintLabel.setText(cm.isGamepadConnected()
                    ? "Appuyez sur un bouton de votre manette (ou Echap pour annuler)..."
                    : "Branchez une manette et appuyez sur un bouton (ou Echap pour annuler)...");
            } else {
                rebindHintLabel.setText("Cliquez sur une case Clavier ou Manette pour la modifier en direct (ESPACE saute toujours !).");
            }
        }
    }

    private void refreshGamepadStatusBadge() {
        ControlsManager cm = ControlsManager.getInstance();
        boolean padConn = cm.isGamepadConnected();
        lastPadConnectedState = padConn;
        if (gamepadStatusPill != null && gamepadStatusLabel != null) {
            gamepadStatusPill.setBackground(padConn ? padConnectedPillBg : padDisconnectedPillBg);
            if (padConn) {
                String name = cm.getConnectedGamepadName();
                if (name != null && name.length() > 14) name = name.substring(0, 14) + "..";
                gamepadStatusLabel.setText("Manette : " + (name != null ? name : "Active"));
            } else {
                gamepadStatusLabel.setText("Manette : Aucune");
            }
        }
    }

    // ============================================================
    // API PUBLIQUE
    // ============================================================

    public void show() {
        cancelCapture();
        showConfirm(false);
        syncFromSettings();
        Gdx.input.setInputProcessor(stage);
    }

    public void hide() {
        cancelCapture();
        showConfirm(false);
        if (Gdx.input.getInputProcessor() == stage) Gdx.input.setInputProcessor(null);
    }

    public boolean handleBack() {
        if (isCapturingBinding()) {
            cancelCapture();
            refreshControlsUI();
            return true;
        }
        if (confirmVisible) {
            showConfirm(false);
            return true;
        }
        return false;
    }

    public void render(float delta) {
        ControlsManager cm = ControlsManager.getInstance();
        if (cm.isGamepadConnected() != lastPadConnectedState) {
            refreshGamepadStatusBadge();
        }
        if (awaitingPadAction != null) {
            int pressedPadBtn = cm.pollJustPressedGamepadButton();
            if (pressedPadBtn >= 0 && cm.setGamepadButton(awaitingPadAction, pressedPadBtn)) {
                awaitingPadAction = null;
                AudioManager.getInstance().playSwitch();
                refreshControlsUI();
            }
        }

        stage.getViewport().apply();
        stage.act(delta);
        stage.draw();
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
        dim.setSize(stage.getWidth(), stage.getHeight());
    }

    public void dispose() {
        if (stage != null) { stage.dispose(); stage = null; }
        for (Texture t : textures) {
            if (t != null) t.dispose();
        }
        textures.clear();
    }
}
