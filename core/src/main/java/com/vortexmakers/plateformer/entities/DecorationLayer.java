package com.vortexmakers.plateformer.entities;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.vortexmakers.plateformer.levels.BiomeTheme;
import com.vortexmakers.plateformer.utils.AssetManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * DECORATIONLAYER - Calque léger d'éléments décoratifs purement visuels (zéro collision).
 * Ajoute délicatement un panneau fléché au départ, un panneau de sortie sur l'esplanade finale,
 * et quelques touches végétales/minérales adaptées au biome loin de tout piège ou objet interactif.
 */
public class DecorationLayer {

    private static class Prop {
        final Texture tex;
        final float x;
        final float y;
        final float size;

        Prop(Texture tex, float x, float y, float size) {
            this.tex = tex;
            this.x = x;
            this.y = y;
            this.size = size;
        }
    }

    private final List<Prop> props = new ArrayList<>();

    public void clear() {
        props.clear();
    }

    public void rebuild(BiomeTheme biome,
                        Collection<Platform> platforms,
                        Collection<Spike> spikes,
                        Collection<SpringPad> springs,
                        Collection<CheckpointFlag> checkpoints,
                        FinishFlag finishFlag) {
        props.clear();
        AssetManager assets = AssetManager.getInstance();
        if (assets == null || !assets.areAssetsLoaded() || platforms == null || platforms.isEmpty()) {
            return;
        }

        Texture signRight = assets.getDecorSignRight();
        Texture signExit  = assets.getDecorSignExit();
        Texture primaryFlora;
        Texture secondaryFlora;

        BiomeTheme theme = biome != null ? biome : BiomeTheme.GRASS;
        switch (theme) {
            case SAND:
                primaryFlora = assets.getDecorCactus();
                secondaryFlora = assets.getDecorRock();
                break;
            case SNOW:
                primaryFlora = assets.getDecorSnow();
                secondaryFlora = assets.getDecorRock();
                break;
            case PURPLE:
                primaryFlora = assets.getDecorMushroom();
                secondaryFlora = assets.getDecorRock();
                break;
            case STONE:
                primaryFlora = assets.getDecorRock();
                secondaryFlora = assets.getDecorRock();
                break;
            case GRASS:
            default:
                primaryFlora = assets.getDecorBush();
                secondaryFlora = assets.getDecorGrass();
                break;
        }

        // 1. Panneau directionnel "->" sur la prairie de départ
        Platform startGround = null;
        for (Platform p : platforms) {
            Rectangle b = p.getBounds();
            if (b.y <= 1f && b.x <= 64f && b.width >= 224f) {
                startGround = p;
                break;
            }
        }
        if (startGround != null && signRight != null) {
            float sx = 104f;
            float sy = startGround.getBounds().y + startGround.getBounds().height;
            if (isSafeForProp(sx, sy, spikes, springs, checkpoints, finishFlag)) {
                props.add(new Prop(signRight, sx, sy, 32f));
            }
        }

        // 2. Panneau "EXIT" à l'entrée de l'esplanade finale avant le drapeau
        if (finishFlag != null && signExit != null) {
            float fx = finishFlag.getPosition().x;
            float fy = finishFlag.getPosition().y;
            float exitSignX = fx - 210f;
            if (isSupportedByGround(exitSignX, fy, platforms)
                    && isSafeForProp(exitSignX, fy, spikes, springs, checkpoints, finishFlag)) {
                props.add(new Prop(signExit, exitSignX, fy, 32f));
            }
        }

        // 3. Quelques touches végétales légères et espacées sur les grandes prairies (sans jamais approcher d'un piège)
        int index = 0;
        for (Platform p : platforms) {
            Rectangle b = p.getBounds();
            if (b.y > 1f || b.width < 320f) continue;

            float topY = b.y + b.height;
            for (float px = b.x + 168f; px <= b.x + b.width - 176f; px += 352f) {
                if (!isSafeForProp(px, topY, spikes, springs, checkpoints, finishFlag)) {
                    continue;
                }
                Texture chosen = (index % 2 == 0) ? primaryFlora : secondaryFlora;
                index++;
                if (chosen != null) {
                    float drawSize = (chosen == assets.getDecorGrass()) ? 26f : 30f;
                    props.add(new Prop(chosen, px, topY, drawSize));
                }
            }
        }
    }

    private boolean isSupportedByGround(float x, float topY, Collection<Platform> platforms) {
        for (Platform p : platforms) {
            Rectangle b = p.getBounds();
            if (Math.abs((b.y + b.height) - topY) < 2f && x >= b.x + 24f && x + 32f <= b.x + b.width - 24f) {
                return true;
            }
        }
        return false;
    }

    private boolean isSafeForProp(float x, float y,
                                  Collection<Spike> spikes,
                                  Collection<SpringPad> springs,
                                  Collection<CheckpointFlag> checkpoints,
                                  FinishFlag finishFlag) {
        if (spikes != null) {
            for (Spike sp : spikes) {
                if (Math.abs(sp.getBounds().x - x) < 92f && Math.abs(sp.getBounds().y - y) < 40f) return false;
            }
        }
        if (springs != null) {
            for (SpringPad sp : springs) {
                if (Math.abs(sp.getBounds().x - x) < 92f && Math.abs(sp.getBounds().y - y) < 40f) return false;
            }
        }
        if (checkpoints != null) {
            for (CheckpointFlag cp : checkpoints) {
                if (Math.abs(cp.getBounds().x - x) < 88f && Math.abs(cp.getBounds().y - y) < 40f) return false;
            }
        }
        if (finishFlag != null) {
            if (Math.abs(finishFlag.getPosition().x - x) < 120f) return false;
        }
        for (Prop existing : props) {
            if (Math.abs(existing.x - x) < 110f && Math.abs(existing.y - y) < 32f) return false;
        }
        return true;
    }

    public void render(SpriteBatch batch) {
        if (props.isEmpty()) return;
        batch.setColor(1f, 1f, 1f, 0.90f);
        for (Prop p : props) {
            if (p.tex != null) {
                batch.draw(p.tex, p.x, p.y, p.size, p.size);
            }
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }
}
