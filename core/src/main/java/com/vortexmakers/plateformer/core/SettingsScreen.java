package com.vortexmakers.plateformer.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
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
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.BackgroundRenderer;
import com.vortexmakers.plateformer.utils.ControlsManager;
import com.vortexmakers.plateformer.utils.ControlsManager.Action;
import com.vortexmakers.plateformer.utils.FontManager;

import java.util.EnumMap;
import java.util.Map;

/**
 * SETTINGSSCREEN - Menu Paramètres complet :
 * - Volumes Musique & Effets Sonores (SFX) persistants
 * - Plein écran
 * - Présets clavier 1-clic (AZERTY / QWERTY) & Rebinding libre touche par touche.
 */
public class SettingsScreen implements Screen {

    private static final int VW = 1080;
    private static final int VH = 720;

    public static float musicVolume = 0.8f;
    public static float sfxVolume = 1.0f;

    private final PlateformerGame game;
    private SpriteBatch batch;
    private Stage stage;
    private final Array<Texture> ownedTextures = new Array<>();

    private Texture background;
    private TextButton azertyPresetBtn;
    private TextButton qwertyPresetBtn;
    private final Map<Action, TextButton> actionBindButtons = new EnumMap<>(Action.class);
    private Label rebindHintLabel;

    private Action awaitingRebindAction = null;
    private TextButton.TextButtonStyle keyNormalStyle;
    private TextButton.TextButtonStyle keyCaptureStyle;
    private TextButton.TextButtonStyle presetActiveStyle;
    private TextButton.TextButtonStyle presetInactiveStyle;

    public SettingsScreen(PlateformerGame game) {
        this.game = game;
    }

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

    private Texture makeCircle(int diameter, Color c) {
        Pixmap px = new Pixmap(diameter, diameter, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        px.setColor(c);
        px.fillCircle(diameter / 2, diameter / 2, diameter / 2 - 1);
        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        ownedTextures.add(t);
        return t;
    }

    private TextureRegionDrawable drawable(Texture t) {
        return new TextureRegionDrawable(new TextureRegion(t));
    }

    private TextButton.TextButtonStyle makeBtnStyle(BitmapFont font, int w, int h, int r, Color up, Color over, Color fontCol) {
        TextButton.TextButtonStyle st = new TextButton.TextButtonStyle();
        st.font = font;
        st.fontColor = fontCol;
        st.up = drawable(makeRoundRect(w, h, r, up));
        st.over = drawable(makeRoundRect(w, h, r, over));
        st.down = drawable(makeRoundRect(w, h, r, new Color(up.r * 0.86f, up.g * 0.86f, up.b * 0.86f, 1f)));
        return st;
    }

    @Override
    public void show() {
        FontManager fm = FontManager.getInstance();
        fm.load();
        ControlsManager.getInstance().load();
        final AudioManager audio = AudioManager.getInstance();
        audio.playMenuMusic();

        batch = new SpriteBatch();
        stage = new Stage(new FitViewport(VW, VH));
        Gdx.input.setInputProcessor(stage);

        background = new Texture(Gdx.files.internal("Backgrounds/background_color_hills.png"));
        ownedTextures.add(background);

        BitmapFont subtitleFont = fm.getSubtitle();
        BitmapFont bodyFont     = fm.getBody();
        BitmapFont smallFont    = fm.getSmall();
        BitmapFont captionFont  = fm.getCaption();

        keyNormalStyle = makeBtnStyle(smallFont, 154, 42, 16,
            new Color(0.24f, 0.16f, 0.44f, 1f), new Color(0.35f, 0.25f, 0.60f, 1f),
            new Color(1f, 0.95f, 0.68f, 1f));

        keyCaptureStyle = makeBtnStyle(smallFont, 154, 42, 16,
            new Color(0.95f, 0.68f, 0.22f, 1f), new Color(0.98f, 0.76f, 0.34f, 1f),
            Color.WHITE);

        presetActiveStyle = makeBtnStyle(captionFont, 210, 38, 18,
            new Color(0.38f, 0.80f, 0.48f, 1f), new Color(0.48f, 0.88f, 0.58f, 1f),
            Color.WHITE);

        presetInactiveStyle = makeBtnStyle(captionFont, 210, 38, 18,
            new Color(0.54f, 0.48f, 0.78f, 0.92f), new Color(0.66f, 0.60f, 0.88f, 1f),
            Color.WHITE);

        buildUI(subtitleFont, bodyFont, smallFont, captionFont, audio);
        installKeyCaptureListener();
        refreshControlsUI();
    }

    private void buildUI(BitmapFont subtitleFont, BitmapFont bodyFont,
                         BitmapFont smallFont, BitmapFont captionFont,
                         final AudioManager audio) {
        Table root = new Table();
        root.setFillParent(true);
        root.center();
        stage.addActor(root);

        Table panel = new Table();
        panel.setBackground(drawable(makeKawaiiFrame(780, 624, 34f,
            new Color(0.96f, 0.97f, 1.00f, 0.96f),
            new Color(0.88f, 0.92f, 1.00f, 0.96f),
            new Color(0.56f, 0.72f, 0.96f, 1f))));
        panel.top().pad(20, 34, 20, 34);

        Label.LabelStyle headerStyle = new Label.LabelStyle(subtitleFont, new Color(0.24f, 0.16f, 0.46f, 1f));
        Label.LabelStyle sectionStyle = new Label.LabelStyle(smallFont, new Color(0.34f, 0.22f, 0.58f, 1f));
        Label.LabelStyle labelStyle = new Label.LabelStyle(smallFont, new Color(0.20f, 0.14f, 0.36f, 1f));
        Label.LabelStyle valStyle = new Label.LabelStyle(smallFont, new Color(0.36f, 0.24f, 0.62f, 1f));

        panel.add(new Label("PARAMETRES DU JEU", headerStyle)).colspan(3).padBottom(14);
        panel.row();

        // ============================================================
        // 1. AUDIO & AFFICHAGE
        // ============================================================
        Table audioCard = new Table();
        audioCard.setBackground(drawable(makeRoundRect(710, 174, 22, new Color(1f, 1f, 1f, 0.72f))));
        audioCard.pad(12, 22, 12, 22);

        Slider.SliderStyle ss = new Slider.SliderStyle();
        ss.background = drawable(makeRoundRect(270, 12, 6, new Color(0.75f, 0.80f, 0.94f, 1f)));
        ss.knobBefore = drawable(makeRoundRect(270, 12, 6, new Color(0.62f, 0.50f, 0.92f, 1f)));
        ss.knob = drawable(makeCircle(26, new Color(0.34f, 0.22f, 0.58f, 1f)));

        final Slider musicSlider = new Slider(0f, 1f, 0.05f, false, ss);
        musicSlider.setValue(audio.getMusicVolume());
        final Label musicValLbl = new Label(Math.round(audio.getMusicVolume() * 100f) + "%", valStyle);
        musicSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                musicVolume = musicSlider.getValue();
                audio.setMusicVolume(musicVolume);
                musicValLbl.setText(Math.round(musicVolume * 100f) + "%");
            }
        });

        final Slider sfxSlider = new Slider(0f, 1f, 0.05f, false, ss);
        sfxSlider.setValue(audio.getSfxVolume());
        final Label sfxValLbl = new Label(Math.round(audio.getSfxVolume() * 100f) + "%", valStyle);
        sfxSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                sfxVolume = sfxSlider.getValue();
                audio.setSfxVolume(sfxVolume);
                sfxValLbl.setText(Math.round(sfxVolume * 100f) + "%");
            }
        });

        audioCard.add(new Label("Volume Musique", labelStyle)).left().width(210).padBottom(8);
        audioCard.add(musicSlider).width(290).height(30).padBottom(8);
        audioCard.add(musicValLbl).width(70).right().padBottom(8);
        audioCard.row();

        audioCard.add(new Label("Effets Sonores (SFX)", labelStyle)).left().width(210).padBottom(10);
        audioCard.add(sfxSlider).width(290).height(30).padBottom(10);
        audioCard.add(sfxValLbl).width(70).right().padBottom(10);
        audioCard.row();

        audioCard.add(new Label("Mode Plein Ecran", labelStyle)).left().width(210);
        final TextButton fsBtn = new TextButton(
            Gdx.graphics.isFullscreen() ? "DESACTIVER" : "ACTIVER",
            makeBtnStyle(captionFont, 170, 38, 18,
                new Color(0.52f, 0.72f, 0.96f, 1f), new Color(0.65f, 0.82f, 1.00f, 1f), Color.WHITE)
        );
        fsBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (Gdx.graphics.isFullscreen()) {
                    Gdx.graphics.setWindowedMode(1080, 720);
                    fsBtn.setText("ACTIVER");
                } else {
                    Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
                    fsBtn.setText("DESACTIVER");
                }
            }
        });
        AudioManager.attachUiSounds(fsBtn);
        audioCard.add(fsBtn).width(170).height(38).left().colspan(2);

        panel.add(audioCard).size(710, 174).colspan(3).padBottom(14);
        panel.row();

        // ============================================================
        // 2. CONFIGURATION CLAVIER (PRÉSETS AZERTY / QWERTY + REBINDING)
        // ============================================================
        Table controlsCard = new Table();
        controlsCard.setBackground(drawable(makeRoundRect(710, 266, 22, new Color(1f, 1f, 1f, 0.78f))));
        controlsCard.top().pad(12, 20, 10, 20);

        // Barre de titre + Présets rapides 1 clic
        Table presetRow = new Table();
        presetRow.add(new Label("CONTROLES CLAVIER :", sectionStyle)).left().padRight(18);

        azertyPresetBtn = new TextButton("Preset AZERTY (Q/D/Z)", presetActiveStyle);
        azertyPresetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                awaitingRebindAction = null;
                ControlsManager.getInstance().applyAzertyPreset();
                AudioManager.getInstance().playSwitch();
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(azertyPresetBtn);

        qwertyPresetBtn = new TextButton("Preset QWERTY (A/D/W)", presetInactiveStyle);
        qwertyPresetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                awaitingRebindAction = null;
                ControlsManager.getInstance().applyQwertyPreset();
                AudioManager.getInstance().playSwitch();
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(qwertyPresetBtn);

        presetRow.add(azertyPresetBtn).size(210, 38).padRight(10);
        presetRow.add(qwertyPresetBtn).size(210, 38);

        controlsCard.add(presetRow).growX().padBottom(14);
        controlsCard.row();

        // Grille 2x2 des 4 actions rebindables
        Table grid = new Table();
        addRebindCell(grid, Action.MOVE_LEFT,  "Aller a gauche", captionFont);
        addRebindCell(grid, Action.MOVE_RIGHT, "Aller a droite", captionFont);
        grid.row().padTop(10);
        addRebindCell(grid, Action.JUMP,       "Sauter",         captionFont);
        addRebindCell(grid, Action.PAUSE,      "Pause",          captionFont);

        controlsCard.add(grid).padBottom(12);
        controlsCard.row();

        rebindHintLabel = new Label(
            "Cliquez sur une touche pour la modifier (les Fleches et Echap restent toujours actifs).",
            new Label.LabelStyle(captionFont, new Color(0.36f, 0.28f, 0.56f, 1f))
        );
        controlsCard.add(rebindHintLabel);

        panel.add(controlsCard).size(710, 266).colspan(3).padBottom(16);
        panel.row();

        // ============================================================
        // 3. BOUTON RETOUR AU MENU
        // ============================================================
        TextButton returnBtn = new TextButton("< Retour au menu",
            makeBtnStyle(bodyFont, 270, 58, 26,
                new Color(1.00f, 0.66f, 0.76f, 1f), new Color(1.00f, 0.80f, 0.86f, 1f), Color.WHITE));
        returnBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                awaitingRebindAction = null;
                game.setScreen(new TitleScreen(game));
            }
        });
        AudioManager.attachUiSounds(returnBtn);
        panel.add(returnBtn).size(270, 58).colspan(3);

        root.add(panel).size(780, 624);
    }

    private void addRebindCell(Table grid, final Action action, String actionLabel, BitmapFont captionFont) {
        Table cell = new Table();
        cell.setBackground(drawable(makeRoundRect(326, 56, 16, new Color(0.91f, 0.89f, 0.98f, 0.95f))));
        cell.pad(6, 14, 6, 10);

        cell.add(new Label(actionLabel,
            new Label.LabelStyle(captionFont, new Color(0.24f, 0.16f, 0.42f, 1f)))).left().expandX();

        TextButton keyBtn = new TextButton("", keyNormalStyle);
        keyBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                AudioManager.getInstance().playClick();
                if (awaitingRebindAction == action) {
                    awaitingRebindAction = null;
                } else {
                    awaitingRebindAction = action;
                }
                refreshControlsUI();
            }
        });
        AudioManager.attachHoverSound(keyBtn);
        actionBindButtons.put(action, keyBtn);
        cell.add(keyBtn).size(154, 42).right();

        grid.add(cell).size(326, 56).padLeft(7).padRight(7);
    }

    private void installKeyCaptureListener() {
        stage.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (awaitingRebindAction == null) {
                    if (keycode == Input.Keys.ESCAPE) {
                        game.setScreen(new TitleScreen(game));
                        return true;
                    }
                    return false;
                }

                if (keycode == Input.Keys.ESCAPE) {
                    // Annuler la capture en cours
                    awaitingRebindAction = null;
                    AudioManager.getInstance().playClick();
                    refreshControlsUI();
                    return true;
                }

                if (ControlsManager.getInstance().setKey(awaitingRebindAction, keycode)) {
                    awaitingRebindAction = null;
                    AudioManager.getInstance().playSwitch();
                    refreshControlsUI();
                } else {
                    rebindHintLabel.setText("Cette touche est reservee — choisissez une autre touche (ou Echap pour annuler).");
                }
                return true;
            }
        });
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

        for (Map.Entry<Action, TextButton> entry : actionBindButtons.entrySet()) {
            Action act = entry.getKey();
            TextButton btn = entry.getValue();
            if (act == awaitingRebindAction) {
                btn.setStyle(keyCaptureStyle);
                btn.setText("Appuyez...");
            } else {
                btn.setStyle(keyNormalStyle);
                btn.setText(ControlsManager.formatKeyName(cm.getKey(act)));
            }
        }

        if (rebindHintLabel != null) {
            if (awaitingRebindAction != null) {
                rebindHintLabel.setText("Appuyez sur la nouvelle touche souhaitee (ou Echap pour annuler)...");
            } else {
                rebindHintLabel.setText("Cliquez sur une touche pour la modifier (les Fleches et Echap restent toujours actifs).");
            }
        }
    }

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0.55f, 0.76f, 0.96f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        BackgroundRenderer.draw(batch, background);

        stage.getViewport().apply();
        stage.act(delta);
        stage.draw();
    }

    @Override
    public void resize(int w, int h) {
        stage.getViewport().update(w, h, true);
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
    }
}
