package com.vortexmakers.plateformer.core;

import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.scenes.scene2d.*;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.*;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.vortexmakers.plateformer.levels.ProgressionManager;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.BackgroundRenderer;
import com.vortexmakers.plateformer.utils.FontManager;

/**
 * TITLESCREEN - Écran d'accueil de Kawaii Verse.
 * Propose l'accès direct au Mode Solo (Carte des Mondes), au Multijoueur LAN, aux Paramètres et à Quitter.
 */
public class TitleScreen implements Screen {

    private final PlateformerGame game;
    private SpriteBatch batch;
    private Stage stage;
    private GlyphLayout layout;

    private Texture background;
    private Texture starIconTex;
    private Texture btnSoloTex, btnSoloHoverTex, btnSoloDownTex;
    private Texture btnMultiTex, btnMultiHoverTex, btnMultiDownTex;
    private Texture btnSettingsTex, btnSettingsHoverTex;
    private Texture btnQuitTex, btnQuitHoverTex;

    private static final Color[] TITLE_COLORS = {
        new Color(1f, 0.55f, 0.7f, 1f),   // K
        new Color(0.55f, 0.8f, 1f, 1f),   // A
        new Color(1f, 0.87f, 0.35f, 1f),  // W
        new Color(1f, 0.55f, 0.7f, 1f),   // A
        new Color(0.55f, 0.8f, 1f, 1f),   // I
        new Color(1f, 0.87f, 0.35f, 1f),  // I
        new Color(1f, 1f, 1f, 1f),        // espace
        new Color(1f, 0.55f, 0.7f, 1f),   // V
        new Color(0.55f, 0.8f, 1f, 1f),   // E
        new Color(1f, 0.87f, 0.35f, 1f),  // R
        new Color(1f, 0.55f, 0.7f, 1f),   // S
        new Color(0.55f, 0.8f, 1f, 1f),   // E
    };

    private static final int VW = 1080;
    private static final int VH = 720;
    private static final int BTN_W = 370;
    private static final int BTN_H = 66;

    public TitleScreen(PlateformerGame game) {
        this.game = game;
    }

    private Texture createRoundedRect(int w, int h, Color color) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        px.setColor(color);
        int r = Math.min(h / 2, 26);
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
        batch = new SpriteBatch();
        stage = new Stage(new FitViewport(VW, VH));
        Gdx.input.setInputProcessor(stage);
        layout = new GlyphLayout();

        FontManager.getInstance().load();
        ProgressionManager.getInstance().load();
        AudioManager.getInstance().playMenuMusic();

        background = new Texture(Gdx.files.internal("Backgrounds/background_color_hills.png"));
        if (Gdx.files.internal("Tiles/star.png").exists()) {
            starIconTex = new Texture(Gdx.files.internal("Tiles/star.png"));
        }

        btnSoloTex      = createRoundedRect(BTN_W, BTN_H, new Color(0.46f, 0.86f, 0.58f, 1f));
        btnSoloHoverTex = createRoundedRect(BTN_W, BTN_H, new Color(0.60f, 0.92f, 0.70f, 1f));
        btnSoloDownTex  = createRoundedRect(BTN_W, BTN_H, new Color(0.38f, 0.76f, 0.49f, 1f));

        btnMultiTex      = createRoundedRect(BTN_W, BTN_H, new Color(1f, 0.71f, 0.78f, 1f));
        btnMultiHoverTex = createRoundedRect(BTN_W, BTN_H, new Color(1f, 0.84f, 0.90f, 1f));
        btnMultiDownTex  = createRoundedRect(BTN_W, BTN_H, new Color(0.90f, 0.60f, 0.68f, 1f));

        btnSettingsTex      = createRoundedRect(BTN_W, BTN_H, new Color(0.72f, 0.89f, 1f, 1f));
        btnSettingsHoverTex = createRoundedRect(BTN_W, BTN_H, new Color(0.85f, 0.95f, 1f, 1f));

        btnQuitTex      = createRoundedRect(BTN_W, BTN_H, new Color(0.79f, 0.72f, 1f, 1f));
        btnQuitHoverTex = createRoundedRect(BTN_W, BTN_H, new Color(0.90f, 0.85f, 1f, 1f));

        BitmapFont btnFont = FontManager.getInstance().getButton();

        TextButton soloBtn = buildButton("Mode Solo", btnFont, btnSoloTex, btnSoloHoverTex, btnSoloDownTex);
        soloBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent e, float x, float y) {
                game.setScreen(new WorldSelectScreen(game));
            }
        });

        TextButton multiBtn = buildButton("Multijoueur LAN", btnFont, btnMultiTex, btnMultiHoverTex, btnMultiDownTex);
        multiBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent e, float x, float y) {
                game.setScreen(new LobbyScreen(game));
            }
        });

        TextButton settingsBtn = buildButton("Parametres", btnFont, btnSettingsTex, btnSettingsHoverTex, btnSettingsTex);
        settingsBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent e, float x, float y) {
                game.setScreen(new SettingsScreen(game));
            }
        });

        TextButton quitBtn = buildButton("Quitter", btnFont, btnQuitTex, btnQuitHoverTex, btnQuitTex);
        quitBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent e, float x, float y) {
                Gdx.app.exit();
            }
        });

        Table table = new Table();
        table.setFillParent(true);
        table.bottom().padBottom(68);
        table.add(soloBtn).width(BTN_W).height(BTN_H).padBottom(14);
        table.row();
        table.add(multiBtn).width(BTN_W).height(BTN_H).padBottom(14);
        table.row();
        table.add(settingsBtn).width(BTN_W).height(BTN_H).padBottom(14);
        table.row();
        table.add(quitBtn).width(BTN_W).height(BTN_H);
        stage.addActor(table);
    }

    private TextButton buildButton(String label, BitmapFont font, Texture up, Texture over, Texture down) {
        TextButton.TextButtonStyle st = new TextButton.TextButtonStyle();
        st.font = font;
        st.fontColor = Color.WHITE;
        st.up = new TextureRegionDrawable(new TextureRegion(up));
        st.over = new TextureRegionDrawable(new TextureRegion(over));
        st.down = new TextureRegionDrawable(new TextureRegion(down));
        TextButton btn = new TextButton(label, st);
        AudioManager.attachUiSounds(btn);
        return btn;
    }

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0.5f, 0.7f, 0.9f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        BackgroundRenderer.draw(batch, background);

        stage.getViewport().apply();
        batch.setProjectionMatrix(stage.getViewport().getCamera().combined);
        batch.begin();

        BitmapFont titleFont    = FontManager.getInstance().getTitle();
        BitmapFont subtitleFont = FontManager.getInstance().getSubtitle();
        BitmapFont smallFont    = FontManager.getInstance().getSmall();

        drawMulticolorTitle(titleFont, "KAWAII VERSE", VH - 78);

        String sub = "The Ultimate Cute Adventure !";
        subtitleFont.setColor(new Color(0.25f, 0.20f, 0.35f, 1f));
        layout.setText(subtitleFont, sub);
        subtitleFont.draw(batch, sub, (VW - layout.width) / 2f, VH - 156);

        int totalStars = ProgressionManager.getInstance().getTotalStars();
        if (starIconTex != null) {
            batch.draw(starIconTex, 20f, 14f, 28f, 28f);
        }
        smallFont.setColor(1f, 0.97f, 0.70f, 0.98f);
        smallFont.draw(batch, totalStars + " Etoile" + (totalStars > 1 ? "s" : ""), 54f, 35f);

        smallFont.setColor(0.9f, 0.95f, 1f, 0.92f);
        smallFont.draw(batch, "v2.1", VW - 70, 35);

        batch.end();

        stage.act(delta);
        stage.draw();
    }

    private void drawMulticolorTitle(BitmapFont font, String text, float y) {
        font.setColor(Color.WHITE);
        layout.setText(font, text);
        float totalWidth = layout.width;
        float startX = (VW - totalWidth) / 2f;

        float curX = startX;
        int colorIndex = 0;

        for (int i = 0; i < text.length(); i++) {
            String letter = String.valueOf(text.charAt(i));
            if (letter.equals(" ")) {
                layout.setText(font, " ");
                curX += layout.width;
                colorIndex++;
                continue;
            }

            Color c = TITLE_COLORS[Math.min(colorIndex, TITLE_COLORS.length - 1)];
            font.setColor(c);
            layout.setText(font, letter);
            font.draw(batch, letter, curX, y);

            curX += layout.width;
            colorIndex++;
        }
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
        if (background != null) background.dispose();
        if (starIconTex != null) starIconTex.dispose();
        if (btnSoloTex != null) btnSoloTex.dispose();
        if (btnSoloHoverTex != null) btnSoloHoverTex.dispose();
        if (btnSoloDownTex != null) btnSoloDownTex.dispose();
        if (btnMultiTex != null) btnMultiTex.dispose();
        if (btnMultiHoverTex != null) btnMultiHoverTex.dispose();
        if (btnMultiDownTex != null) btnMultiDownTex.dispose();
        if (btnSettingsTex != null) btnSettingsTex.dispose();
        if (btnSettingsHoverTex != null) btnSettingsHoverTex.dispose();
        if (btnQuitTex != null) btnQuitTex.dispose();
        if (btnQuitHoverTex != null) btnQuitHoverTex.dispose();
    }
}
