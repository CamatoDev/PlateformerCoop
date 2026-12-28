package com.vortexmakers.plateformer.levels;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.utils.Json;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PROGRESSIONMANAGER - Sauvegarde locale de la progression d'aventure :
 * - 3 Étoiles par niveau (Complétion, 3 Gemmes secrètes, Chrono cible)
 * - Meilleur temps (Speedrun), meilleur score et gemmes trouvées
 * - Banque totale de pièces et règles de déblocage des Mondes 1, 2 et 3.
 */
public class ProgressionManager {

    private static final String PREFS_NAME = "KawaiiVerseProgression";
    private static final String KEY_JSON = "saveDataJson";

    public static final int STARS_REQUIRED_WORLD_2 = 5;
    public static final int STARS_REQUIRED_WORLD_3 = 11;

    private static ProgressionManager instance;

    public static ProgressionManager getInstance() {
        if (instance == null) {
            instance = new ProgressionManager();
        }
        return instance;
    }

    public static class LevelRecord {
        public boolean completed = false;
        public boolean starFinish = false;
        public boolean starGems = false;
        public boolean starTime = false;
        public int maxGemsFound = 0;
        public int bestScore = 0;
        public float bestTimeSeconds = 0f; // 0 = aucun temps enregistré

        public LevelRecord() {}

        public int getStarsCount() {
            return (starFinish ? 1 : 0) + (starGems ? 1 : 0) + (starTime ? 1 : 0);
        }
    }

    public static class SaveData {
        public int totalCoinsBank = 0;
        public HashMap<String, LevelRecord> levels = new HashMap<>();

        public SaveData() {}
    }

    public static class VictorySummary {
        public boolean runEarnedFinish;
        public boolean runEarnedGems;
        public boolean runEarnedTime;
        public int totalStarsForLevel;
        public int newlyEarnedStars;
        public boolean isNewBestTime;
        public float completionTime;
        public float targetTime;
        public int gemsCollected;
        public int totalGems;
    }

    private SaveData saveData = new SaveData();
    private boolean loaded = false;

    private ProgressionManager() {
        load();
    }

    private Json createJson() {
        Json json = new Json();
        json.setIgnoreUnknownFields(true);
        json.setElementType(SaveData.class, "levels", LevelRecord.class);
        return json;
    }

    public void load() {
        if (loaded) return;
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            String raw = prefs.getString(KEY_JSON, "");
            if (raw != null && !raw.trim().isEmpty()) {
                SaveData parsed = createJson().fromJson(SaveData.class, raw);
                if (parsed != null) {
                    if (parsed.levels == null) parsed.levels = new HashMap<>();
                    this.saveData = parsed;
                }
            }
            loaded = true;
        } catch (Exception e) {
            System.err.println("[Progression] Erreur lecture sauvegarde : " + e.getMessage());
            this.saveData = new SaveData();
            loaded = true;
        }
    }

    public void save() {
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            prefs.putString(KEY_JSON, createJson().toJson(saveData));
            prefs.flush();
        } catch (Exception e) {
            System.err.println("[Progression] Erreur écriture sauvegarde : " + e.getMessage());
        }
    }

    public LevelRecord getRecord(String levelId) {
        load();
        LevelRecord rec = saveData.levels.get(levelId);
        return rec != null ? rec : new LevelRecord();
    }

    public int getTotalStars() {
        load();
        int sum = 0;
        for (LevelRecord r : saveData.levels.values()) {
            if (r != null) sum += r.getStarsCount();
        }
        return sum;
    }

    public int getWorldStars(int worldId) {
        load();
        int sum = 0;
        String prefix = worldId + "-";
        for (Map.Entry<String, LevelRecord> e : saveData.levels.entrySet()) {
            if (e.getKey() != null && e.getKey().startsWith(prefix) && e.getValue() != null) {
                sum += e.getValue().getStarsCount();
            }
        }
        return sum;
    }

    public int getTotalCoinsBank() {
        load();
        return saveData.totalCoinsBank;
    }

    public int getRequiredStarsForWorld(int worldId) {
        switch (worldId) {
            case 1: return 0;
            case 2: return STARS_REQUIRED_WORLD_2;
            case 3: return STARS_REQUIRED_WORLD_3;
            default: return (worldId - 1) * 6;
        }
    }

    public boolean isWorldUnlocked(int worldId) {
        return getTotalStars() >= getRequiredStarsForWorld(worldId);
    }

    public boolean isLevelUnlocked(String levelId) {
        load();
        if (levelId == null || levelId.isEmpty()) return false;
        if ("1-1".equals(levelId)) return true;

        LevelDefinition def = LevelManager.getInstance().getLevelOrNull(levelId);
        if (def == null) return false;
        if (!isWorldUnlocked(def.worldId)) return false;

        if (def.levelNumber <= 1) {
            return true;
        }
        String prevId = def.worldId + "-" + (def.levelNumber - 1);
        LevelRecord prevRec = saveData.levels.get(prevId);
        if (prevRec != null && prevRec.completed) {
            return true;
        }

        // Secours sur l'ordre séquentiel global
        List<String> ordered = LevelManager.getInstance().getOrderedLevelIds();
        int idx = ordered.indexOf(levelId);
        if (idx <= 0) return idx == 0;
        LevelRecord seqPrev = saveData.levels.get(ordered.get(idx - 1));
        return seqPrev != null && seqPrev.completed;
    }

    public VictorySummary recordLevelVictory(String levelId, int score,
                                             int gemsCollected, int totalGemsInLevel,
                                             float elapsedSeconds, float targetTimeSeconds) {
        load();
        LevelRecord rec = saveData.levels.get(levelId);
        if (rec == null) {
            rec = new LevelRecord();
            saveData.levels.put(levelId, rec);
        }

        int starsBefore = rec.getStarsCount();

        boolean earnedFinish = true;
        boolean earnedGems = (totalGemsInLevel <= 0) || (gemsCollected >= totalGemsInLevel);
        boolean earnedTime = (targetTimeSeconds > 0f) && (elapsedSeconds <= targetTimeSeconds);

        boolean newBestTime = (rec.bestTimeSeconds <= 0f) || (elapsedSeconds < rec.bestTimeSeconds);

        rec.completed = true;
        rec.starFinish = rec.starFinish || earnedFinish;
        rec.starGems = rec.starGems || earnedGems;
        rec.starTime = rec.starTime || earnedTime;
        rec.maxGemsFound = Math.max(rec.maxGemsFound, gemsCollected);
        rec.bestScore = Math.max(rec.bestScore, score);
        if (newBestTime && elapsedSeconds > 0f) {
            rec.bestTimeSeconds = elapsedSeconds;
        }

        saveData.totalCoinsBank += Math.max(0, score);
        save();

        VictorySummary summary = new VictorySummary();
        summary.runEarnedFinish = earnedFinish;
        summary.runEarnedGems = earnedGems;
        summary.runEarnedTime = earnedTime;
        summary.totalStarsForLevel = rec.getStarsCount();
        summary.newlyEarnedStars = Math.max(0, rec.getStarsCount() - starsBefore);
        summary.isNewBestTime = newBestTime;
        summary.completionTime = elapsedSeconds;
        summary.targetTime = targetTimeSeconds;
        summary.gemsCollected = gemsCollected;
        summary.totalGems = totalGemsInLevel;
        return summary;
    }
}
