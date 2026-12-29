package com.vortexmakers.plateformer.utils;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

import java.util.Random;

/**
 * PARTICLESYSTEM - Moteur léger de particules procédurales Kawaii (pool pré-alloué sans GC).
 * Gère : poussière de saut/atterrissage, éclats dorés de pièces, éclats prismatiques de gemmes/cœurs,
 * pop d'écrasement de slimes et pluie de confettis pastel sur l'écran de victoire.
 */
public class ParticleSystem {

    private static final int MAX_PARTICLES = 200;

    private static class Particle {
        boolean active = false;
        boolean diamond = false;
        float x, y;
        float vx, vy;
        float gravity;
        float sizeStart, sizeEnd;
        float rotation, rotSpeed;
        float life, maxLife;
        float r, g, b, alphaStart;
    }

    private final Particle[] pool = new Particle[MAX_PARTICLES];
    private final Random rng = new Random();
    private Texture circleTex;
    private Texture diamondTex;
    private TextureRegion circleReg;
    private TextureRegion diamondReg;
    private float confettiSpawnTimer = 0f;

    private static final float[][] CONFETTI_PALETTE = {
        {1.00f, 0.62f, 0.76f}, // Rose bonbon
        {0.56f, 0.84f, 1.00f}, // Bleu ciel
        {1.00f, 0.90f, 0.42f}, // Jaune citron
        {0.52f, 0.92f, 0.66f}, // Menthe
        {0.78f, 0.64f, 1.00f}  // Lavande
    };

    public ParticleSystem() {
        for (int i = 0; i < MAX_PARTICLES; i++) {
            pool[i] = new Particle();
        }
        buildProceduralTextures();
    }

    private void buildProceduralTextures() {
        int size = 24;
        float c = size / 2f;

        // 1. Cercle doux anti-aliasé (poussière & bulles)
        Pixmap cPx = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        cPx.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5f) - c;
                float dy = (y + 0.5f) - c;
                float dist = (float) Math.sqrt(dx * dx + dy * dy) / (c - 1f);
                if (dist <= 1f) {
                    float a = 1f - dist * dist;
                    cPx.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
                } else {
                    cPx.drawPixel(x, y, 0);
                }
            }
        }
        circleTex = new Texture(cPx);
        circleTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        cPx.dispose();
        circleReg = new TextureRegion(circleTex);

        // 2. Étoile / losange scintillant (pièces, gemmes & confettis)
        Pixmap dPx = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        dPx.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = Math.abs((x + 0.5f) - c) / (c - 1f);
                float dy = Math.abs((y + 0.5f) - c) / (c - 1f);
                float manhattan = dx + dy;
                if (manhattan <= 1.05f) {
                    float a = Math.max(0f, 1f - (manhattan / 1.05f));
                    dPx.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, Math.min(1f, a * 1.35f)));
                } else {
                    dPx.drawPixel(x, y, 0);
                }
            }
        }
        diamondTex = new Texture(dPx);
        diamondTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        dPx.dispose();
        diamondReg = new TextureRegion(diamondTex);
    }

    private Particle acquire() {
        for (Particle p : pool) {
            if (!p.active) {
                p.active = true;
                return p;
            }
        }
        return null;
    }

    public void clear() {
        for (Particle p : pool) {
            p.active = false;
        }
    }

    // ============================================================
    // ÉMETTEURS DE GAMEPLAY (ESPACE MONDE)
    // ============================================================

    public void spawnJumpDust(float centerX, float feetY) {
        for (int i = 0; i < 6; i++) {
            Particle p = acquire();
            if (p == null) return;
            p.diamond = false;
            p.x = centerX + (rng.nextFloat() - 0.5f) * 14f;
            p.y = feetY + 2f + rng.nextFloat() * 4f;
            p.vx = (rng.nextFloat() - 0.5f) * 75f;
            p.vy = 18f + rng.nextFloat() * 36f;
            p.gravity = -45f;
            p.sizeStart = 10f + rng.nextFloat() * 4f;
            p.sizeEnd = 2f;
            p.rotation = 0f;
            p.rotSpeed = 0f;
            p.maxLife = 0.28f + rng.nextFloat() * 0.12f;
            p.life = 0f;
            p.r = 1.0f;
            p.g = 0.99f;
            p.b = 0.95f;
            p.alphaStart = 0.82f;
        }
    }

    public void spawnLandingDust(float centerX, float feetY) {
        for (int i = 0; i < 7; i++) {
            Particle p = acquire();
            if (p == null) return;
            p.diamond = false;
            float dir = (i % 2 == 0) ? -1f : 1f;
            p.x = centerX + dir * (3f + rng.nextFloat() * 8f);
            p.y = feetY + 2f;
            p.vx = dir * (30f + rng.nextFloat() * 65f);
            p.vy = 10f + rng.nextFloat() * 24f;
            p.gravity = -35f;
            p.sizeStart = 9f + rng.nextFloat() * 4f;
            p.sizeEnd = 2f;
            p.rotation = 0f;
            p.rotSpeed = 0f;
            p.maxLife = 0.26f + rng.nextFloat() * 0.10f;
            p.life = 0f;
            p.r = 0.98f;
            p.g = 0.97f;
            p.b = 0.92f;
            p.alphaStart = 0.78f;
        }
    }

    public void spawnSpringBurst(float centerX, float baseY) {
        for (int i = 0; i < 10; i++) {
            Particle p = acquire();
            if (p == null) return;
            p.diamond = (i % 2 == 0);
            p.x = centerX + (rng.nextFloat() - 0.5f) * 20f;
            p.y = baseY + 12f;
            p.vx = (rng.nextFloat() - 0.5f) * 95f;
            p.vy = 85f + rng.nextFloat() * 115f;
            p.gravity = -220f;
            p.sizeStart = 11f;
            p.sizeEnd = 3f;
            p.rotation = rng.nextFloat() * 360f;
            p.rotSpeed = (rng.nextFloat() - 0.5f) * 260f;
            p.maxLife = 0.36f + rng.nextFloat() * 0.14f;
            p.life = 0f;
            p.r = 0.58f;
            p.g = 0.88f;
            p.b = 1.00f;
            p.alphaStart = 0.95f;
        }
    }

    public void spawnCoinSparkles(float centerX, float centerY) {
        for (int i = 0; i < 9; i++) {
            Particle p = acquire();
            if (p == null) return;
            double angle = (Math.PI * 2.0 * i) / 9.0 + (rng.nextDouble() - 0.5) * 0.35;
            float spd = 48f + rng.nextFloat() * 58f;
            p.diamond = true;
            p.x = centerX;
            p.y = centerY;
            p.vx = (float) Math.cos(angle) * spd;
            p.vy = (float) Math.sin(angle) * spd + 24f;
            p.gravity = -140f;
            p.sizeStart = 11f + rng.nextFloat() * 3f;
            p.sizeEnd = 2f;
            p.rotation = rng.nextFloat() * 360f;
            p.rotSpeed = 220f;
            p.maxLife = 0.34f + rng.nextFloat() * 0.12f;
            p.life = 0f;
            p.r = 1.00f;
            p.g = 0.88f + rng.nextFloat() * 0.10f;
            p.b = 0.26f;
            p.alphaStart = 0.98f;
        }
    }

    public void spawnGemSparkles(float centerX, float centerY, int gemId) {
        float cr = 0.35f, cg = 0.86f, cb = 1.0f;
        if (gemId % 3 == 1) { cr = 0.42f; cg = 0.96f; cb = 0.62f; }
        else if (gemId % 3 == 2) { cr = 1.00f; cg = 0.46f; cb = 0.62f; }

        for (int i = 0; i < 14; i++) {
            Particle p = acquire();
            if (p == null) return;
            double angle = (Math.PI * 2.0 * i) / 14.0;
            float spd = 55f + rng.nextFloat() * 75f;
            p.diamond = true;
            p.x = centerX;
            p.y = centerY;
            p.vx = (float) Math.cos(angle) * spd;
            p.vy = (float) Math.sin(angle) * spd + 30f;
            p.gravity = -130f;
            p.sizeStart = 13f + rng.nextFloat() * 4f;
            p.sizeEnd = 2f;
            p.rotation = rng.nextFloat() * 360f;
            p.rotSpeed = 280f;
            p.maxLife = 0.44f + rng.nextFloat() * 0.14f;
            p.life = 0f;
            p.r = cr;
            p.g = cg;
            p.b = cb;
            p.alphaStart = 1.0f;
        }
    }

    public void spawnHeartSparkles(float centerX, float centerY) {
        for (int i = 0; i < 10; i++) {
            Particle p = acquire();
            if (p == null) return;
            double angle = (Math.PI * 2.0 * i) / 10.0;
            float spd = 45f + rng.nextFloat() * 55f;
            p.diamond = true;
            p.x = centerX;
            p.y = centerY;
            p.vx = (float) Math.cos(angle) * spd;
            p.vy = (float) Math.sin(angle) * spd + 25f;
            p.gravity = -110f;
            p.sizeStart = 12f;
            p.sizeEnd = 2f;
            p.rotation = rng.nextFloat() * 360f;
            p.rotSpeed = 200f;
            p.maxLife = 0.38f + rng.nextFloat() * 0.12f;
            p.life = 0f;
            p.r = 1.00f;
            p.g = 0.52f;
            p.b = 0.68f;
            p.alphaStart = 0.96f;
        }
    }

    public void spawnSlimePop(float centerX, float centerY) {
        for (int i = 0; i < 12; i++) {
            Particle p = acquire();
            if (p == null) return;
            double angle = (Math.PI * 2.0 * i) / 12.0;
            float spd = 55f + rng.nextFloat() * 70f;
            p.diamond = (i % 2 == 0);
            p.x = centerX;
            p.y = centerY;
            p.vx = (float) Math.cos(angle) * spd;
            p.vy = Math.abs((float) Math.sin(angle) * spd) + 35f;
            p.gravity = -240f;
            p.sizeStart = 12f;
            p.sizeEnd = 3f;
            p.rotation = rng.nextFloat() * 360f;
            p.rotSpeed = 240f;
            p.maxLife = 0.36f + rng.nextFloat() * 0.12f;
            p.life = 0f;
            if (i % 3 == 0) {
                p.r = 1.0f; p.g = 0.92f; p.b = 0.42f;
            } else {
                p.r = 0.84f; p.g = 0.62f; p.b = 1.0f;
            }
            p.alphaStart = 0.95f;
        }
    }

    // ============================================================
    // PLUIE DE CONFETTIS PASTEL (ESPACE ÉCRAN 1080x720 — LEVELWINSCREEN)
    // ============================================================

    public void updateConfetti(float delta, float viewportW, float viewportH) {
        confettiSpawnTimer += delta;
        while (confettiSpawnTimer >= 0.045f) {
            confettiSpawnTimer -= 0.045f;
            Particle p = acquire();
            if (p == null) break;
            float[] col = CONFETTI_PALETTE[rng.nextInt(CONFETTI_PALETTE.length)];
            p.diamond = true;
            p.x = rng.nextFloat() * viewportW;
            p.y = viewportH + 16f;
            p.vx = (rng.nextFloat() - 0.5f) * 55f;
            p.vy = -(95f + rng.nextFloat() * 85f);
            p.gravity = -12f;
            p.sizeStart = 14f + rng.nextFloat() * 6f;
            p.sizeEnd = 10f;
            p.rotation = rng.nextFloat() * 360f;
            p.rotSpeed = (rng.nextFloat() - 0.5f) * 260f;
            p.maxLife = 4.2f;
            p.life = 0f;
            p.r = col[0];
            p.g = col[1];
            p.b = col[2];
            p.alphaStart = 0.88f;
        }
        update(delta);
    }

    public void update(float delta) {
        for (Particle p : pool) {
            if (!p.active) continue;
            p.life += delta;
            if (p.life >= p.maxLife) {
                p.active = false;
                continue;
            }
            p.vy += p.gravity * delta;
            p.x += p.vx * delta;
            p.y += p.vy * delta;
            p.rotation += p.rotSpeed * delta;
        }
    }

    public void render(SpriteBatch batch) {
        if (circleReg == null || diamondReg == null) return;
        for (Particle p : pool) {
            if (!p.active) continue;
            float t = Math.min(1f, p.life / Math.max(0.001f, p.maxLife));
            float size = p.sizeStart + (p.sizeEnd - p.sizeStart) * t;
            float alpha = p.alphaStart * (1f - t * t);

            TextureRegion reg = p.diamond ? diamondReg : circleReg;
            batch.setColor(p.r, p.g, p.b, alpha);
            batch.draw(
                reg,
                p.x - size / 2f, p.y - size / 2f,
                size / 2f, size / 2f,
                size, size,
                1f, 1f,
                p.rotation
            );
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }

    public void dispose() {
        if (circleTex != null) { circleTex.dispose(); circleTex = null; }
        if (diamondTex != null) { diamondTex.dispose(); diamondTex = null; }
        circleReg = null;
        diamondReg = null;
    }
}
