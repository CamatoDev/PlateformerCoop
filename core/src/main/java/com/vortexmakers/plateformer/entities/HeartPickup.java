package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.vortexmakers.plateformer.utils.AssetManager;

/**
 * HEARTPICKUP - Cœur bonus flottant dans le niveau (+1 vie jusqu'à 3).
 */
public class HeartPickup implements GameEntity {
    public static final float SIZE = 28f;

    private final int id;
    private final Rectangle bounds;
    private final float baseY;
    private boolean collected = false;
    private float bobTimer = 0f;
    private Texture heartTex;

    public HeartPickup(int id, float x, float y) {
        this.id = id;
        this.baseY = y;
        this.bounds = new Rectangle(x, y, SIZE, SIZE);
        this.heartTex = AssetManager.getInstance().getHeartPickupTexture();
    }

    public boolean markCollected(boolean serverCollected) {
        boolean newly = !this.collected && serverCollected;
        this.collected = serverCollected;
        return newly;
    }

    public boolean isCollected() {
        return collected;
    }

    @Override
    public void update(float deltaTime) {
        if (!collected) {
            bobTimer += deltaTime * 3.2f;
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        if (collected || heartTex == null) return;
        float bobOffset = (float) Math.sin(bobTimer) * 4f;
        batch.draw(heartTex, bounds.x, baseY + bobOffset, SIZE, SIZE);
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public int getId() {
        return id;
    }

    public void dispose() {
        heartTex = null;
    }
}
