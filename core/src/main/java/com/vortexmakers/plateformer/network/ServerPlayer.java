package com.vortexmakers.plateformer.network;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.vortexmakers.plateformer.utils.Constants;

/**
 * JOUEUR SERVEUR - Représentation physique et d'état autoritaire côté serveur.
 */
public class ServerPlayer {
    public static final int DEFAULT_MAX_HP = 3;

    public float x, y;
    public float velocityX, velocityY;
    public boolean isGrounded;
    public int playerId;

    // Vies, invincibilité, KO coop, checkpoints et score
    public int maxHp = DEFAULT_MAX_HP;
    public int hp = DEFAULT_MAX_HP;
    public boolean isDowned = false;
    public float invincibilityTimer = 0f;
    public float checkpointX = 60f;
    public float checkpointY = 110f;
    public int score = 0;
    public int worldWidth = Constants.WORLD_WIDTH;
    public int standingMovingPlatformId = -1;

    // Inputs courants
    public float currentInputX = 0;
    public boolean currentJumpPressed = false;

    private final Rectangle bounds;

    private int jumpBufferFrames = 0;
    private static final int JUMP_BUFFER_DURATION = 4;

    public ServerPlayer(float startX, float startY, int playerId) {
        this.x = startX;
        this.y = startY;
        this.checkpointX = startX;
        this.checkpointY = startY;
        this.velocityX = 0;
        this.velocityY = 0;
        this.isGrounded = false;
        this.playerId = playerId;
        this.bounds = new Rectangle(x, y, Constants.PLAYER_WIDTH, Constants.PLAYER_HEIGHT);
    }

    public void resetForLevel(float spawnX, float spawnY, int levelWorldWidth) {
        this.x = spawnX;
        this.y = spawnY;
        this.checkpointX = spawnX;
        this.checkpointY = spawnY;
        this.worldWidth = levelWorldWidth;
        this.velocityX = 0f;
        this.velocityY = 0f;
        this.isGrounded = false;
        this.hp = maxHp;
        this.isDowned = false;
        this.invincibilityTimer = 0f;
        this.score = 0;
        this.standingMovingPlatformId = -1;
        this.currentInputX = 0f;
        this.currentJumpPressed = false;
        this.jumpBufferFrames = 0;
        updateBounds();
    }

    public boolean isInvincible() {
        return invincibilityTimer > 0f;
    }

    public void updateBounds() {
        bounds.setPosition(x, y);
    }

    public Rectangle getBounds() {
        return bounds;
    }

    public Vector2 getPosition() {
        return new Vector2(x, y);
    }

    public void applyServerPhysics(float delta) {
        if (invincibilityTimer > 0f) {
            invincibilityTimer = Math.max(0f, invincibilityTimer - delta);
        }

        // Joueur KO (0 cœur) : flotte immobile dans sa bulle de secours en attendant un allié
        if (isDowned) {
            velocityX = 0f;
            velocityY = 0f;
            currentJumpPressed = false;
            jumpBufferFrames = 0;
            standingMovingPlatformId = -1;
            updateBounds();
            return;
        }

        // Gravité
        if (!isGrounded) {
            velocityY += Constants.GRAVITY * delta;
        } else if (velocityY < 0f) {
            velocityY = 0f;
        }

        // Mouvement horizontal
        float targetVelocityX = currentInputX * Constants.MAX_PLAYER_SPEED;
        float controlFactor = isGrounded ? 1.0f : Constants.AIR_CONTROL_FACTOR;

        if (currentInputX != 0) {
            if (velocityX < targetVelocityX) {
                velocityX = Math.min(velocityX + Constants.PLAYER_ACCELERATION * delta * controlFactor, targetVelocityX);
            } else if (velocityX > targetVelocityX) {
                velocityX = Math.max(velocityX - Constants.PLAYER_ACCELERATION * delta * controlFactor, targetVelocityX);
            }
        } else {
            if (velocityX > 0) {
                velocityX = Math.max(velocityX - Constants.PLAYER_DECELERATION * delta, 0);
            } else if (velocityX < 0) {
                velocityX = Math.min(velocityX + Constants.PLAYER_DECELERATION * delta, 0);
            }
            if (Math.abs(velocityX) < 10f) {
                velocityX = 0;
            }
        }

        // Buffer de saut
        if (currentJumpPressed) {
            jumpBufferFrames = JUMP_BUFFER_DURATION;
            currentJumpPressed = false;
        }
        if (jumpBufferFrames > 0) {
            jumpBufferFrames--;
        }
        if (jumpBufferFrames > 0 && isGrounded) {
            velocityY = Constants.JUMP_FORCE;
            isGrounded = false;
            standingMovingPlatformId = -1;
            jumpBufferFrames = 0;
        }

        // Application du déplacement
        x += velocityX * delta;
        y += velocityY * delta;

        // Limites horizontales du niveau actif (pas de sol de secours à Y=0 pour laisser fonctionner les trous !)
        if (x < 0) {
            x = 0;
            velocityX = 0;
        }
        if (x > worldWidth - Constants.PLAYER_WIDTH) {
            x = worldWidth - Constants.PLAYER_WIDTH;
            velocityX = 0;
        }

        updateBounds();
    }
}
