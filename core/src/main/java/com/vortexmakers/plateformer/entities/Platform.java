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
        int rows = Math.max(1, (int) Math.ceil(bounds.height / tileSize));

        boolean isGround = (platformType == 0 && bounds.y <= 1f);
        boolean isBlock = (platformType == 1);

        for (int row = 0; row < rows; row++) {
            float drawY = bounds.y + row * tileSize;
            float drawH = Math.min(tileSize, bounds.y + bounds.height - drawY);
            boolean isTopRow = (row == rows - 1);

            if (isBlock) {
                int cols = Math.max(1, (int) Math.ceil(bounds.width / tileSize));
                Texture tex = assets.getPlatformBlock();
                for (int col = 0; col < cols; col++) {
                    float drawX = bounds.x + col * tileSize;
                    float drawW = Math.min(tileSize, bounds.x + bounds.width - drawX);
                    int srcW = Math.max(1, Math.round(tex.getWidth() * (drawW / tileSize)));
                    int srcH = Math.max(1, Math.round(tex.getHeight() * (drawH / tileSize)));
                    batch.draw(tex, drawX, drawY, drawW, drawH, 0, 0, srcW, srcH, false, false);
                }
                continue;
            }

            // Si la plateforme fait <= 1 tuile de large : tuile unique complète aux 2 bords arrondis
            if (bounds.width <= tileSize + 1f) {
                Texture single = isTopRow ? tiles.groundSingle : tiles.groundCenter;
                batch.draw(single, bounds.x, drawY, bounds.width, drawH);
                continue;
            }

            Texture leftTex;
            Texture midTex;
            Texture rightTex;
            if (!isTopRow) {
                leftTex = tiles.groundCenter;
                midTex = tiles.groundCenter;
                rightTex = tiles.groundCenter;
            } else if (isGround || rows > 1) {
                leftTex = tiles.groundTopLeft;
                midTex = tiles.groundTopMid;
                rightTex = tiles.groundTopRight;
            } else {
                leftTex = tiles.floatLeft;
                midTex = tiles.floatMid;
                rightTex = tiles.floatRight;
            }

            // Toujours dessiner les deux capuchons arrondis gauche et droit EN ENTIER (jamais coupés !)
            float capW = Math.min(tileSize, bounds.width / 2f);
            float leftX = bounds.x;
            float rightX = bounds.x + bounds.width - capW;
            float midStart = leftX + capW;
            float midTotalW = Math.max(0f, rightX - midStart);

            // Remplissage central (entre le capuchon gauche et le capuchon droit)
            float curX = midStart;
            while (curX < rightX - 0.5f) {
                float segW = Math.min(tileSize, rightX - curX);
                int srcW = Math.max(1, Math.round(midTex.getWidth() * (segW / tileSize)));
                int srcH = Math.max(1, Math.round(midTex.getHeight() * (drawH / tileSize)));
                batch.draw(midTex, curX, drawY, segW, drawH, 0, 0, srcW, srcH, false, false);
                curX += segW;
            }

            batch.draw(leftTex, leftX, drawY, capW, drawH);
            batch.draw(rightTex, rightX, drawY, capW, drawH);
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
