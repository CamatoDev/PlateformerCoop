package com.vortexmakers.plateformer.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;

/**
 * BACKGROUNDRENDERER - Dessine un fond sur TOUTE la fenêtre, quelle que soit sa taille / son ratio.
 *
 * Les écrans de menu utilisent un FitViewport 1080x720 (interface centrée, jamais déformée).
 * Le fond, lui, doit couvrir 100 % de la fenêtre pour éviter les bandes vides ou l'image tronquée
 * lorsqu'on agrandit la fenêtre. Il est donc dessiné dans un repère en pixels fenêtre,
 * AVANT d'appliquer le viewport de l'interface.
 */
public final class BackgroundRenderer {

    private static final Matrix4 SCREEN_PROJECTION = new Matrix4();

    private BackgroundRenderer() {}

    public static void draw(SpriteBatch batch, Texture background) {
        draw(batch, background, 1f, 1f, 1f, 1f);
    }

    /**
     * @param r,g,b,a teinte appliquée au fond (1,1,1,1 = couleurs d'origine)
     */
    public static void draw(SpriteBatch batch, Texture background, float r, float g, float b, float a) {
        if (background == null) return;

        int w = Gdx.graphics.getBackBufferWidth();
        int h = Gdx.graphics.getBackBufferHeight();
        if (w <= 0 || h <= 0) return;

        Gdx.gl.glViewport(0, 0, w, h);
        SCREEN_PROJECTION.setToOrtho2D(0, 0, w, h);
        batch.setProjectionMatrix(SCREEN_PROJECTION);

        batch.begin();
        batch.setColor(r, g, b, a);
        batch.draw(background, 0, 0, w, h);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }
}
