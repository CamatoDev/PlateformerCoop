package com.vortexmakers.plateformer.network;

import com.badlogic.gdx.math.Rectangle;

/**
 * SERVERENEMY - Logique d'un ennemi (Slime) simulée côté serveur à 30 Hz.
 */
public class ServerEnemy {
    public static final float WIDTH = 32f;
    public static final float HITBOX_WIDTH = 26f;
    public static final float HITBOX_HEIGHT = 20f;
    public static final float HITBOX_OFFSET_X = 3f;

    public int enemyId;
    public String type; // "slime_normal" ou "slime_spike"
    public float x;
    public float y;
    public float minX;
    public float maxX;
    public float speed;
    public float velocityX;
    public boolean alive = true;
    public int defeatedByPlayerId = -1;

    private final Rectangle bounds;

    public ServerEnemy(int enemyId, String type, float x, float y, float minX, float maxX, float speed) {
        this.enemyId = enemyId;
        this.type = (type != null && !type.isEmpty()) ? type : "slime_normal";
        this.x = x;
        this.y = y;
        this.minX = Math.min(minX, maxX);
        this.maxX = Math.max(minX, maxX);
        this.speed = Math.max(20f, speed);
        this.velocityX = this.speed;
        this.bounds = new Rectangle(x + HITBOX_OFFSET_X, y, HITBOX_WIDTH, HITBOX_HEIGHT);
    }

    public boolean canBeStomped() {
        return !"slime_spike".equalsIgnoreCase(type);
    }

    public void update(float delta) {
        if (!alive) return;

        x += velocityX * delta;
        if (x <= minX) {
            x = minX;
            velocityX = Math.abs(speed);
        } else if (x >= maxX) {
            x = maxX;
            velocityX = -Math.abs(speed);
        }
        updateBounds();
    }

    public void updateBounds() {
        bounds.setPosition(x + HITBOX_OFFSET_X, y);
    }

    public Rectangle getBounds() {
        return bounds;
    }
}
