package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.vortexmakers.plateformer.utils.AssetManager;

/**
 * SPRINGPAD - Ressort / tremplin propulsant le joueur en hauteur.
 */
public class SpringPad implements GameEntity {
    public static final float SIZE = 32f;
    private static final float EXTEND_DURATION = 0.28f;

    private final int id;
    private final Rectangle bounds;
    private int lastTriggerCount = 0;
    private float extendTimer = 0f;
    private Texture idleTex;
    private Texture outTex;

    public SpringPad(int id, float x, float y) {
        this.id = id;
        this.bounds = new Rectangle(x + 2f, y, SIZE - 4f, 20f);
        AssetManager assets = AssetManager.getInstance();
        this.idleTex = assets.getSpringIdleTexture();
        this.outTex = assets.getSpringOutTexture();
    }

    public boolean syncTriggerCount(int serverTriggerCount) {
        if (serverTriggerCount > lastTriggerCount) {
            lastTriggerCount = serverTriggerCount;
            extendTimer = EXTEND_DURATION;
            return true;
        }
        lastTriggerCount = serverTriggerCount;
        return false;
    }

    @Override
    public void update(float deltaTime) {
        if (extendTimer > 0f) {
            extendTimer = Math.max(0f, extendTimer - deltaTime);
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        Texture tex = extendTimer > 0f ? outTex : idleTex;
        if (tex != null) {
            batch.draw(tex, bounds.x - 2f, bounds.y, SIZE, SIZE);
        }
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public int getId() {
        return id;
    }

    public void dispose() {
        idleTex = null;
        outTex = null;
    }
}
