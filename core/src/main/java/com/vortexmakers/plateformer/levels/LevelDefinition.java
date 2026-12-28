package com.vortexmakers.plateformer.levels;

import java.util.ArrayList;

/**
 * LEVELDEFINITION - Modèle de données complet d'un niveau, désérialisé depuis assets/Levels/*.json.
 * Intègre nativement worldId et BiomeTheme pour préparer l'architecture multi-mondes du Plan 2.
 */
public class LevelDefinition {
    public String id = "1-1";
    public int worldId = 1;
    public int levelNumber = 1;
    public String displayName = "Plaines Emeraude 1-1";
    public String biome = "GRASS";
    public int worldWidth = 5000;
    public float timeLimit = 180f;
    public float targetTime = 85f;
    public float spawnX = 60f;
    public float spawnY = 120f;
    public float finishFlagX = 4750f;
    public float finishFlagY = 32f;

    public ArrayList<PlatformDef> platforms = new ArrayList<>();
    public ArrayList<MovingPlatformDef> movingPlatforms = new ArrayList<>();
    public ArrayList<PointDef> spikes = new ArrayList<>();
    public ArrayList<PointDef> coins = new ArrayList<>();
    public ArrayList<PointDef> gems = new ArrayList<>();
    public ArrayList<PointDef> hearts = new ArrayList<>();
    public ArrayList<PointDef> springs = new ArrayList<>();
    public ArrayList<PointDef> checkpoints = new ArrayList<>();
    public ArrayList<EnemyDef> enemies = new ArrayList<>();

    public BiomeTheme getBiomeTheme() {
        return BiomeTheme.fromName(biome);
    }

    public static class PlatformDef {
        public float x;
        public float y;
        public float width;
        public float height = 32f;
        public int type = 0; // 0 = terrain, 1 = bloc

        public PlatformDef() {}

        public PlatformDef(float x, float y, float width, float height, int type) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.type = type;
        }
    }

    public static class MovingPlatformDef {
        public float startX;
        public float startY;
        public float endX;
        public float endY;
        public float width = 128f;
        public float height = 32f;
        public float speed = 85f;

        public MovingPlatformDef() {}
    }

    public static class PointDef {
        public float x;
        public float y;

        public PointDef() {}

        public PointDef(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    public static class EnemyDef {
        public String type = "slime_normal"; // "slime_normal" ou "slime_spike"
        public float x;
        public float y;
        public float minX;
        public float maxX;
        public float speed = 65f;

        public EnemyDef() {}
    }
}
