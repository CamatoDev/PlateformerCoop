package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.vortexmakers.plateformer.utils.AssetManager;

/**
 * GEMPICKUP - Gemme secrète d'exploration (3 par niveau pour débloquer la 2e Étoile).
 */
public class GemPickup implements GameEntity {
    public static final float SIZE = 30f;
    private static final float POP_DURATION = 0.32f;

    private final int id;
    private final Rectangle bounds;
    private final float baseY;
    private boolean collected = false;
    private boolean popping = false;
    private float animTimer = 0f;
    private float popTimer = 0f;
    private Texture gemTex;

    public GemPickup(int id, float x, float y) {
        this.id = id;
        this.baseY = y;
        this.bounds = new Rectangle(x, y, SIZE, SIZE);
        this.gemTex = AssetManager.getInstance().getGemTexture(id);
    }

    public boolean markCollected(boolean serverCollected) {
        if (!this.collected && !this.popping && serverCollected) {
            this.popping = true;
            this.popTimer = 0f;
            return true;
        }
        if (serverCollected && !this.popping) {
            this.collected = true;
        }
        return false;
    }

    public boolean isCollectedOrPopping() {
        return collected || popping;
    }

    @Override
    public void update(float deltaTime) {
        animTimer += deltaTime * 3.6f;
        if (popping) {
            popTimer += deltaTime;
            if (popTimer >= POP_DURATION) {
                popping = false;
                collected = true;
            }
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        if (collected || gemTex == null) return;

        if (popping) {
            float p = Math.min(1f, popTimer / POP_DURATION);
            float scale = 1f + p * 0.65f;
            float drawSize = SIZE * scale;
            float offset = (drawSize - SIZE) / 2f;
            batch.setColor(1f, 1f, 1f, 1f - p);
            batch.draw(gemTex, bounds.x - offset, baseY + p * 22f - offset, drawSize, drawSize);
            batch.setColor(1f, 1f, 1f, 1f);
            return;
        }

        float bob = (float) Math.sin(animTimer + id * 1.1f) * 4.5f;
        float pulse = 1f + (float) Math.sin(animTimer * 1.6f) * 0.06f;
        float drawSize = SIZE * pulse;
        float offset = (drawSize - SIZE) / 2f;
        batch.draw(gemTex, bounds.x - offset, baseY + bob - offset, drawSize, drawSize);
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public int getId() {
        return id;
    }

    public void dispose() {
        gemTex = null;
    }
}
