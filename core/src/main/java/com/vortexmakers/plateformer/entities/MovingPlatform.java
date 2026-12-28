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

        if (bounds.width <= tileSize + 1f) {
            batch.draw(tiles.cloudMid, bounds.x, bounds.y, bounds.width, bounds.height);
            return;
        }

        float capW = Math.min(tileSize, bounds.width / 2f);
        float leftX = bounds.x;
        float rightX = bounds.x + bounds.width - capW;
        float curX = leftX + capW;

        while (curX < rightX - 0.5f) {
            float segW = Math.min(tileSize, rightX - curX);
            int srcW = Math.max(1, Math.round(tiles.cloudMid.getWidth() * (segW / tileSize)));
            batch.draw(tiles.cloudMid, curX, bounds.y, segW, bounds.height, 0, 0, srcW, tiles.cloudMid.getHeight(), false, false);
            curX += segW;
        }

        batch.draw(tiles.cloudLeft, leftX, bounds.y, capW, bounds.height);
        batch.draw(tiles.cloudRight, rightX, bounds.y, capW, bounds.height);
    }

    @Override
    public Rectangle getBounds() {
        return bounds;
    }

    public void dispose() {
        assets = null;
    }
}
