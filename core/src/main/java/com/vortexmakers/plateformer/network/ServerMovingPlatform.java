package com.vortexmakers.plateformer.network;

import com.badlogic.gdx.math.Rectangle;

/**
 * SERVERMOVINGPLATFORM - Plateforme mobile autoritaire côté serveur.
 * Calcule deltaX et deltaY à chaque tick afin d'entraîner tout joueur posé sur elle.
 */
public class ServerMovingPlatform {
    public int id;
    public float startX, startY;
    public float endX, endY;
    public float x, y;
    public float width, height;
    public float speed;
    public boolean forward = true;

    public float velocityX;
    public float velocityY;
    public float lastDeltaX;
    public float lastDeltaY;

    private final Rectangle bounds;

    public ServerMovingPlatform(int id, float startX, float startY, float endX, float endY,
                                float width, float height, float speed) {
        this.id = id;
        this.startX = startX;
        this.startY = startY;
        this.endX = endX;
        this.endY = endY;
        this.x = startX;
        this.y = startY;
        this.width = width;
        this.height = height;
        this.speed = Math.max(20f, speed);
        this.bounds = new Rectangle(x, y, width, height);
    }

    public void reset() {
        this.x = startX;
        this.y = startY;
        this.forward = true;
        this.lastDeltaX = 0f;
        this.lastDeltaY = 0f;
        this.bounds.setPosition(x, y);
    }

    public void update(float delta) {
        float targetX = forward ? endX : startX;
        float targetY = forward ? endY : startY;

        float dx = targetX - x;
        float dy = targetY - y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);

        if (dist < 0.5f) {
            forward = !forward;
            lastDeltaX = 0f;
            lastDeltaY = 0f;
            velocityX = 0f;
            velocityY = 0f;
            return;
        }

        float step = speed * delta;
        if (step >= dist) {
            lastDeltaX = dx;
            lastDeltaY = dy;
            x = targetX;
            y = targetY;
            forward = !forward;
        } else {
            float nx = dx / dist;
            float ny = dy / dist;
            lastDeltaX = nx * step;
            lastDeltaY = ny * step;
            x += lastDeltaX;
            y += lastDeltaY;
        }

        velocityX = delta > 0f ? lastDeltaX / delta : 0f;
        velocityY = delta > 0f ? lastDeltaY / delta : 0f;
        bounds.setPosition(x, y);
    }

    public Rectangle getBounds() {
        return bounds;
    }
}
