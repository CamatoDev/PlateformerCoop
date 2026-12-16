package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.vortexmakers.plateformer.network.ServerEnemy;
import com.vortexmakers.plateformer.utils.AssetManager;

/**
 * ENEMY - Représentation client d'un Slime synchronisé avec le serveur.
 * Note : Le sprite Kenney regarde vers la GAUCHE par défaut -> flipX = true quand velocityX > 0.
 */
public class Enemy implements GameEntity {
    public static final float DRAW_SIZE = 32f;
    private static final float SQUASH_DURATION = 0.65f;
    private static final float ANIM_INTERVAL = 0.22f;

    private final int enemyId;
    private final String type;
    private final Vector2 position;
    private final Rectangle bounds;
    private float velocityX = 60f;
    private boolean alive = true;
    private float animTimer = 0f;
    private float squashTimer = 0f;
    private boolean fullyRemoved = false;

    private AssetManager.EnemyTextures textures;

    public Enemy(int enemyId, String type, float x, float y) {
        this.enemyId = enemyId;
        this.type = (type != null && !type.isEmpty()) ? type : "slime_normal";
        this.position = new Vector2(x, y);
        this.bounds = new Rectangle(
            x + ServerEnemy.HITBOX_OFFSET_X,
            y,
            ServerEnemy.HITBOX_WIDTH,
            ServerEnemy.HITBOX_HEIGHT
        );
        this.textures = AssetManager.getInstance().getEnemyTextures(this.type);
    }

    public void applyServerState(float serverX, float serverY, float serverVelX, boolean serverAlive) {
        this.position.set(serverX, serverY);
        this.velocityX = serverVelX;
        this.bounds.setPosition(serverX + ServerEnemy.HITBOX_OFFSET_X, serverY);

        if (this.alive && !serverAlive) {
            this.alive = false;
            this.squashTimer = 0f;
        }
    }

    public boolean isAlive() {
        return alive;
    }

    public boolean isFullyRemoved() {
        return fullyRemoved;
    }

    public int getEnemyId() {
        return enemyId;
    }

    @Override
    public void update(float deltaTime) {
        if (alive) {
            animTimer += deltaTime;
            // Prédiction locale légère entre deux paquets UDP
            position.x += velocityX * deltaTime;
            bounds.setPosition(position.x + ServerEnemy.HITBOX_OFFSET_X, position.y);
        } else if (!fullyRemoved) {
            squashTimer += deltaTime;
            if (squashTimer >= SQUASH_DURATION) {
                fullyRemoved = true;
            }
        }
    }

    @Override
    public void render(SpriteBatch batch) {
        if (fullyRemoved || textures == null) return;

        Texture frame;
        float alpha = 1f;
        if (!alive) {
            frame = textures.flat != null ? textures.flat : textures.rest;
            alpha = Math.max(0f, 1f - (squashTimer / SQUASH_DURATION));
        } else {
            boolean toggle = ((int) (animTimer / ANIM_INTERVAL) % 2) == 0;
            frame = toggle ? textures.walkA : textures.walkB;
        }

        boolean flipX = velocityX > 0f; // Sprite orienté à gauche nativement
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(
            frame,
            position.x,
            position.y,
            DRAW_SIZE,
            DRAW_SIZE,
            0, 0,
            frame.getWidth(),
            frame.getHeight(),
            flipX, false
        );
        batch.setColor(1f, 1f, 1f, 1f);
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public void dispose() {
        textures = null;
    }
}
