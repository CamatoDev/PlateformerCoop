package com.vortexmakers.plateformer.levels;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LEVELMANAGER - Charge et indexe les niveaux définis en JSON dans assets/Levels/.
 * Ordonne la progression par monde et par niveau.
 */
public class LevelManager {

    private static LevelManager instance;

    public static LevelManager getInstance() {
        if (instance == null) {
            instance = new LevelManager();
        }
        return instance;
    }

    private static final String[] ORDERED_LEVEL_FILES = new String[]{
        "Levels/world1_level1.json",
        "Levels/world1_level2.json",
        "Levels/world1_level3.json"
    };

    private final Map<String, LevelDefinition> levelsById = new LinkedHashMap<>();
    private final List<String> orderedIds = new ArrayList<>();
    private boolean loaded = false;

    private LevelManager() {}

    public void loadLevels() {
        if (loaded) return;
        levelsById.clear();
        orderedIds.clear();

        Json json = createConfiguredJson();
        for (String path : ORDERED_LEVEL_FILES) {
            try {
                FileHandle fh = Gdx.files.internal(path);
                if (fh.exists()) {
                    LevelDefinition def = json.fromJson(LevelDefinition.class, fh);
                    if (def != null && def.id != null) {
                        levelsById.put(def.id, def);
                        orderedIds.add(def.id);
                        System.out.println("[LevelManager] Niveau chargé : " + def.id + " (" + def.displayName + ")");
                    }
                } else {
                    System.err.println("[LevelManager] Fichier niveau introuvable : " + path);
                }
            } catch (Exception e) {
                System.err.println("[LevelManager] Erreur chargement " + path + " : " + e.getMessage());
                e.printStackTrace();
            }
        }

        if (levelsById.isEmpty()) {
            LevelDefinition fallback = new LevelDefinition();
            fallback.id = "1-1";
            fallback.platforms.add(new LevelDefinition.PlatformDef(0, 0, 1200, 32, 0));
            fallback.finishFlagX = 1000f;
            fallback.finishFlagY = 32f;
            levelsById.put(fallback.id, fallback);
            orderedIds.add(fallback.id);
        }

        loaded = true;
    }

    private Json createConfiguredJson() {
        Json json = new Json();
        json.setIgnoreUnknownFields(true);
        json.setElementType(LevelDefinition.class, "platforms", LevelDefinition.PlatformDef.class);
        json.setElementType(LevelDefinition.class, "movingPlatforms", LevelDefinition.MovingPlatformDef.class);
        json.setElementType(LevelDefinition.class, "spikes", LevelDefinition.PointDef.class);
        json.setElementType(LevelDefinition.class, "coins", LevelDefinition.PointDef.class);
        json.setElementType(LevelDefinition.class, "gems", LevelDefinition.PointDef.class);
        json.setElementType(LevelDefinition.class, "hearts", LevelDefinition.PointDef.class);
        json.setElementType(LevelDefinition.class, "springs", LevelDefinition.PointDef.class);
        json.setElementType(LevelDefinition.class, "checkpoints", LevelDefinition.PointDef.class);
        json.setElementType(LevelDefinition.class, "enemies", LevelDefinition.EnemyDef.class);
        return json;
    }

    public String getFirstLevelId() {
        loadLevels();
        return orderedIds.get(0);
    }

    public LevelDefinition getLevel(String levelId) {
        loadLevels();
        if (levelId != null && levelsById.containsKey(levelId)) {
            return levelsById.get(levelId);
        }
        return levelsById.get(orderedIds.get(0));
    }

    public LevelDefinition getLevelOrNull(String levelId) {
        loadLevels();
        return levelId != null ? levelsById.get(levelId) : null;
    }

    public List<LevelDefinition> getLevelsForWorld(int worldId) {
        loadLevels();
        List<LevelDefinition> result = new ArrayList<>();
        for (LevelDefinition def : levelsById.values()) {
            if (def.worldId == worldId) {
                result.add(def);
            }
        }
        return result;
    }

    public boolean hasNextLevel(String currentLevelId) {
        loadLevels();
        int idx = orderedIds.indexOf(currentLevelId);
        return idx >= 0 && idx + 1 < orderedIds.size();
    }

    public String getNextLevelId(String currentLevelId) {
        loadLevels();
        int idx = orderedIds.indexOf(currentLevelId);
        if (idx >= 0 && idx + 1 < orderedIds.size()) {
            return orderedIds.get(idx + 1);
        }
        return orderedIds.get(0);
    }

    public List<String> getOrderedLevelIds() {
        loadLevels();
        return Collections.unmodifiableList(orderedIds);
    }
}
