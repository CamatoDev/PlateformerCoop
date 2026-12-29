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

    // Inputs courants & Game Feel (Phase B : Coyote Time + Saut à hauteur variable)
    public static final float COYOTE_TIME_DURATION = 0.12f;

    public float currentInputX = 0;
    public boolean currentJumpPressed = false;
    public boolean currentJumpHeld = true;
    public float coyoteTimer = 0f;
    public boolean jumpCutApplied = false;
    public boolean launchedBySpring = false;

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
        this.currentJumpHeld = false;
        this.coyoteTimer = 0f;
        this.jumpCutApplied = false;
        this.launchedBySpring = false;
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

        // Gravité & Coyote Time (tolérance après avoir quitté un rebord de plateforme)
        boolean hadCoyoteGrace = (coyoteTimer > 0f);
        if (!isGrounded) {
            coyoteTimer = Math.max(0f, coyoteTimer - delta);
            velocityY += Constants.GRAVITY * delta;
        } else {
            coyoteTimer = COYOTE_TIME_DURATION;
            hadCoyoteGrace = true;
            launchedBySpring = false;
            jumpCutApplied = false;
            if (velocityY < 0f) {
                velocityY = 0f;
            }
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

        // Buffer de saut + Coyote Time
        if (currentJumpPressed) {
            jumpBufferFrames = JUMP_BUFFER_DURATION;
            currentJumpPressed = false;
        }
        if (jumpBufferFrames > 0) {
            jumpBufferFrames--;
        }
        boolean canJumpNow = isGrounded || (hadCoyoteGrace && velocityY <= 20f);
        if (jumpBufferFrames > 0 && canJumpNow) {
            velocityY = Constants.JUMP_FORCE;
            isGrounded = false;
            coyoteTimer = 0f;
            launchedBySpring = false;
            jumpCutApplied = false;
            standingMovingPlatformId = -1;
            jumpBufferFrames = 0;
        }

        // Saut à hauteur variable : relâcher la touche tôt adoucit l'ascension (sans jamais couper un ressort !)
        if (!isGrounded && velocityY > 135f && !launchedBySpring && !currentJumpHeld && !jumpCutApplied) {
            velocityY *= 0.55f;
            jumpCutApplied = true;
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
