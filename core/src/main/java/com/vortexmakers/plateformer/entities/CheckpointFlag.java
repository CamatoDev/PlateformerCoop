package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.vortexmakers.plateformer.utils.AssetManager;

/**
 * CHECKPOINTFLAG - Drapeau de sauvegarde intermédiaire dans le niveau.
 * Inactif = flag_off.png ; Actif = animation flag_blue_a / flag_blue_b.
 */
public class CheckpointFlag implements GameEntity {
    public static final float SIZE = 40f;
    private static final float ANIM_SPEED = 0.28f;

    private final int id;
    private final Rectangle bounds;
    private boolean activated = false;
    private float animTimer = 0f;

    private Texture offTex;
    private Texture blueATex;
    private Texture blueBTex;

    public CheckpointFlag(int id, float x, float y) {
        this.id = id;
        this.bounds = new Rectangle(x, y, SIZE, SIZE);
        AssetManager assets = AssetManager.getInstance();
        this.offTex = assets.getFlagOff();
        this.blueATex = assets.getFlagBlueA();
        this.blueBTex = assets.getFlagBlueB();
    }

    public boolean setActivated(boolean serverActivated) {
        boolean newlyActivated = !this.activated && serverActivated;
        this.activated = serverActivated;
        return newlyActivated;
    }

    public boolean isActivated() {
        return activated;
    }

    @Override
    public void update(float deltaTime) {
        if (activated) {
            animTimer += deltaTime;
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        Texture tex;
        if (!activated) {
            tex = offTex;
        } else {
            boolean toggle = ((int) (animTimer / ANIM_SPEED) % 2) == 0;
            tex = toggle ? blueATex : blueBTex;
        }
        if (tex != null) {
            batch.draw(tex, bounds.x, bounds.y, SIZE, SIZE);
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
        offTex = null;
        blueATex = null;
        blueBTex = null;
    }
}
