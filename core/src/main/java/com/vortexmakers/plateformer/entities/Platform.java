package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.vortexmakers.plateformer.levels.BiomeTheme;
import com.vortexmakers.plateformer.utils.AssetManager;
import com.vortexmakers.plateformer.utils.Constants;

/**
 * PLATFORM - Plateforme statique rendue en tuiles 3-slices (bord gauche, centre, bord droit)
 * adaptées au BiomeTheme courant (sol plein à Y<=0, plateforme flottante à Y>0, ou bloc).
 */
public class Platform implements GameEntity {
    private final Rectangle bounds;
    private final int platformType; // 0 = terrain (sol ou flottant), 1 = bloc maçonné
    private BiomeTheme biomeTheme;
    private AssetManager assets;

    public Platform(float x, float y, float width) {
        this(x, y, width, Constants.PLATFORM_HEIGHT, 0, BiomeTheme.GRASS);
    }

    public Platform(float x, float y, float width, float height) {
        this(x, y, width, height, 1, BiomeTheme.GRASS);
    }

    public Platform(float x, float y, float width, float height, int type, BiomeTheme theme) {
        this.bounds = new Rectangle(x, y, width, height);
        this.platformType = type;
        this.biomeTheme = theme != null ? theme : BiomeTheme.GRASS;
        this.assets = AssetManager.getInstance();
    }

    public void setBiomeTheme(BiomeTheme theme) {
        if (theme != null) this.biomeTheme = theme;
    }

    @Override
    public void update(float deltaTime) {
        // Statique
    }

    @Override
    public void render(SpriteBatch batch) {
        if (assets == null) return;
        AssetManager.BiomeTiles tiles = assets.getBiomeTiles(biomeTheme);
        float tileSize = Constants.PLATFORM_HEIGHT; // 32px monde
        int cols = Math.max(1, (int) Math.ceil(bounds.width / tileSize));
        int rows = Math.max(1, (int) Math.ceil(bounds.height / tileSize));

        boolean isGround = (platformType == 0 && bounds.y <= 1f);
        boolean isBlock = (platformType == 1);

        for (int row = 0; row < rows; row++) {
            float drawY = bounds.y + row * tileSize;
            float drawH = Math.min(tileSize, bounds.y + bounds.height - drawY);
            boolean isTopRow = (row == rows - 1);

            for (int col = 0; col < cols; col++) {
                float drawX = bounds.x + col * tileSize;
                float drawW = Math.min(tileSize, bounds.x + bounds.width - drawX);

                Texture tex;
                if (isBlock) {
                    tex = assets.getPlatformBlock();
                } else if (cols == 1) {
                    tex = isTopRow ? tiles.groundSingle : tiles.groundCenter;
                } else if (isGround || rows > 1) {
                    if (!isTopRow) {
                        tex = tiles.groundCenter;
                    } else if (col == 0) {
                        tex = tiles.groundTopLeft;
                    } else if (col == cols - 1) {
                        tex = tiles.groundTopRight;
                    } else {
                        tex = tiles.groundTopMid;
                    }
                } else {
                    // Plateforme flottante 3-slices (extrémités arrondies)
                    if (col == 0) {
                        tex = tiles.floatLeft;
                    } else if (col == cols - 1) {
                        tex = tiles.floatRight;
                    } else {
                        tex = tiles.floatMid;
                    }
                }

                float uvRatioW = drawW / tileSize;
                float uvRatioH = drawH / tileSize;
                int srcW = Math.max(1, Math.round(tex.getWidth() * uvRatioW));
                int srcH = Math.max(1, Math.round(tex.getHeight() * uvRatioH));

                batch.draw(tex, drawX, drawY, drawW, drawH, 0, 0, srcW, srcH, false, false);
            }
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
