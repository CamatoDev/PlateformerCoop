package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.vortexmakers.plateformer.utils.AssetManager;

/**
 * SPIKE - Piège au sol / sur plateforme qui blesse le joueur.
 *
 * Le sprite spikes.png (64x64) contient les pointes métalliques dans sa moitié basse.
 * Rendu : 32x32 unités monde.
 * Hitbox : centrée uniquement sur les pointes métalliques en bas (22x13 px).
 */
public class Spike implements GameEntity {
    private final Vector2 position;
    private final Rectangle bounds;
    private AssetManager assets;
    private Texture spikeTexture;

    public static final float SPIKE_SIZE = 32f;
    public static final float HITBOX_OFFSET_X = 5f;
    public static final float HITBOX_OFFSET_Y = 0f;
    public static final float HITBOX_WIDTH = 22f;
    public static final float HITBOX_HEIGHT = 13f;

    public Spike(float x, float y) {
        this.position = new Vector2(x, y);
        this.bounds = computeHitbox(x, y);
        this.assets = AssetManager.getInstance();
        this.spikeTexture = assets.getSpikeTexture();
    }

    public static Rectangle computeHitbox(float x, float y) {
        return new Rectangle(
            x + HITBOX_OFFSET_X,
            y + HITBOX_OFFSET_Y,
            HITBOX_WIDTH,
            HITBOX_HEIGHT
        );
    }

    @Override
    public void update(float deltaTime) {
        // Statique
    }

    @Override
    public void render(SpriteBatch batch) {
        if (spikeTexture != null) {
            batch.draw(spikeTexture, position.x, position.y, SPIKE_SIZE, SPIKE_SIZE);
        }
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public Vector2 getPosition() {
        return position;
    }

    public boolean isCollidingWith(Rectangle playerBounds) {
        return bounds.overlaps(playerBounds);
    }

    public void dispose() {
        spikeTexture = null;
        assets = null;
    }
}
