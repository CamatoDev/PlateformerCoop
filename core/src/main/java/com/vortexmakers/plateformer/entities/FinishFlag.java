package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.vortexmakers.plateformer.utils.AssetManager;

/**
 * DRAPEAU DE FIN DE NIVEAU
 * Anime entre deux textures pour créer un effet de mouvement
 */
public class FinishFlag implements GameEntity {
    private Vector2 position;
    private Rectangle bounds;
    private AssetManager assets;

    // Animation
    private Texture flagTextureA;
    private Texture flagTextureB;
    private Texture currentTexture;
    private float animationTimer = 0f;
    private static final float ANIMATION_SPEED = 0.3f; // Change toutes les 0.3s

    // Taille visuelle du drapeau (flag_green_a.png 64x64 -> 48x48 unités monde)
    public static final float FLAG_WIDTH = 48f;
    public static final float FLAG_HEIGHT = 48f;

    public FinishFlag(float x, float y) {
        this.position = new Vector2(x, y);
        this.bounds = computeHitbox(x, y);

        this.assets = AssetManager.getInstance();
        this.flagTextureA = assets.getFlagGreenA();
        this.flagTextureB = assets.getFlagGreenB();
        this.currentTexture = flagTextureA; // Commence avec A
    }

    /**
     * Hitbox recentrée sur le mât et l'étoffe du drapeau pour éviter un déclenchement prématuré à distance.
     */
    public static Rectangle computeHitbox(float x, float y) {
        return new Rectangle(x + 10f, y, 26f, 46f);
    }

    @Override
    public void update(float deltaTime) {
        // Animation : alterner entre les deux textures
        animationTimer += deltaTime;

        if (animationTimer >= ANIMATION_SPEED) {
            animationTimer = 0f;

            // Alterner la texture
            if (currentTexture == flagTextureA) {
                currentTexture = flagTextureB;
            } else {
                currentTexture = flagTextureA;
            }
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        if (currentTexture == null) return;
        batch.draw(currentTexture, position.x, position.y, FLAG_WIDTH, FLAG_HEIGHT);
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public Vector2 getPosition() {
        return position;
    }

    public void dispose() {
        // Ne pas disposer les textures, c'est AssetManager qui gère
        flagTextureA = null;
        flagTextureB = null;
        currentTexture = null;
        assets = null;
    }
}
