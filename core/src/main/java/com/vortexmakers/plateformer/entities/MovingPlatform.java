package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.vortexmakers.plateformer.levels.BiomeTheme;
import com.vortexmakers.plateformer.utils.AssetManager;
import com.vortexmakers.plateformer.utils.Constants;

/**
 * MOVINGPLATFORM - Plateforme mobile synchronisée avec le serveur.
 * Utilise les tuiles "cloud" 3-slices du biome pour être immédiatement identifiable en jeu.
 */
public class MovingPlatform implements GameEntity {
    private final int id;
    private final Rectangle bounds;
    private float velocityX;
    private float velocityY;
    private BiomeTheme biomeTheme;
    private AssetManager assets;

    public MovingPlatform(int id, float x, float y, float width, float height, BiomeTheme theme) {
        this.id = id;
        this.bounds = new Rectangle(x, y, width, height);
        this.biomeTheme = theme != null ? theme : BiomeTheme.GRASS;
        this.assets = AssetManager.getInstance();
    }

    public void applyServerState(float x, float y, float vx, float vy) {
        this.bounds.setPosition(x, y);
        this.velocityX = vx;
        this.velocityY = vy;
    }

    public void setBiomeTheme(BiomeTheme theme) {
        if (theme != null) this.biomeTheme = theme;
    }

    public int getId() {
        return id;
    }

    @Override
    public void update(float deltaTime) {
        // Interpolation fluide entre les mises à jour réseau
        bounds.x += velocityX * deltaTime;
        bounds.y += velocityY * deltaTime;
    }

    @Override
    public void render(SpriteBatch batch) {
        if (assets == null) return;
        AssetManager.BiomeTiles tiles = assets.getBiomeTiles(biomeTheme);
        float tileSize = Constants.PLATFORM_HEIGHT;
        int cols = Math.max(1, (int) Math.ceil(bounds.width / tileSize));

        for (int col = 0; col < cols; col++) {
            float drawX = bounds.x + col * tileSize;
            float drawW = Math.min(tileSize, bounds.x + bounds.width - drawX);

            Texture tex;
            if (cols == 1) {
                tex = tiles.cloudMid;
            } else if (col == 0) {
                tex = tiles.cloudLeft;
            } else if (col == cols - 1) {
                tex = tiles.cloudRight;
            } else {
                tex = tiles.cloudMid;
            }

            int srcW = Math.max(1, Math.round(tex.getWidth() * (drawW / tileSize)));
            batch.draw(tex, drawX, bounds.y, drawW, bounds.height, 0, 0, srcW, tex.getHeight(), false, false);
        }
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public void dispose() {
        assets = null;
    }
}
