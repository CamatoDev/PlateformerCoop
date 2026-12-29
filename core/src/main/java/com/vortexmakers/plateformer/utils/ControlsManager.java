package com.vortexmakers.plateformer.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;

/**
 * CONTROLSMANAGER - Gestion centralisée des touches clavier (AZERTY, QWERTY et Rebinding personnalisé).
 * Sauvegarde localement les préférences du joueur tout en conservant les flèches directionnelles et Échap
 * en touches secondaires universelles pour garantir une ergonomie sans blocage.
 */
public class ControlsManager {

    private static final String PREFS_NAME = "KawaiiVerseControls";
    private static final String KEY_PRESET = "preset";
    private static final String KEY_LEFT   = "moveLeft";
    private static final String KEY_RIGHT  = "moveRight";
    private static final String KEY_JUMP   = "jump";
    private static final String KEY_PAUSE  = "pause";

    public static final String PRESET_AZERTY = "AZERTY";
    public static final String PRESET_QWERTY = "QWERTY";
    public static final String PRESET_CUSTOM = "PERSO";

    public enum Action {
        MOVE_LEFT,
        MOVE_RIGHT,
        JUMP,
        PAUSE
    }

    private static ControlsManager instance;

    public static ControlsManager getInstance() {
        if (instance == null) {
            instance = new ControlsManager();
        }
        return instance;
    }

    private String activePreset = PRESET_AZERTY;
    private int moveLeftKey  = Input.Keys.Q;
    private int moveRightKey = Input.Keys.D;
    private int jumpKey      = Input.Keys.SPACE;
    private int pauseKey     = Input.Keys.P;
    private boolean loaded   = false;

    private ControlsManager() {
        load();
    }

    public void load() {
        if (loaded) return;
        if (Gdx.app == null) {
            loaded = true;
            return;
        }
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            activePreset = prefs.getString(KEY_PRESET, PRESET_AZERTY);
            int defLeft = PRESET_QWERTY.equals(activePreset) ? Input.Keys.A : Input.Keys.Q;
            moveLeftKey  = prefs.getInteger(KEY_LEFT, defLeft);
            moveRightKey = prefs.getInteger(KEY_RIGHT, Input.Keys.D);
            jumpKey      = prefs.getInteger(KEY_JUMP, Input.Keys.SPACE);
            pauseKey     = prefs.getInteger(KEY_PAUSE, Input.Keys.P);
            loaded = true;
        } catch (Exception e) {
            loaded = true;
        }
    }

    public void save() {
        if (Gdx.app == null) return;
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            prefs.putString(KEY_PRESET, activePreset);
            prefs.putInteger(KEY_LEFT, moveLeftKey);
            prefs.putInteger(KEY_RIGHT, moveRightKey);
            prefs.putInteger(KEY_JUMP, jumpKey);
            prefs.putInteger(KEY_PAUSE, pauseKey);
            prefs.flush();
        } catch (Exception ignored) {}
    }

    public void applyAzertyPreset() {
        activePreset = PRESET_AZERTY;
        moveLeftKey  = Input.Keys.Q;
        moveRightKey = Input.Keys.D;
        jumpKey      = Input.Keys.SPACE;
        pauseKey     = Input.Keys.P;
        save();
    }

    public void applyQwertyPreset() {
        activePreset = PRESET_QWERTY;
        moveLeftKey  = Input.Keys.A;
        moveRightKey = Input.Keys.D;
        jumpKey      = Input.Keys.SPACE;
        pauseKey     = Input.Keys.P;
        save();
    }

    public String getActivePreset() {
        load();
        return activePreset;
    }

    public int getKey(Action action) {
        load();
        switch (action) {
            case MOVE_LEFT:  return moveLeftKey;
            case MOVE_RIGHT: return moveRightKey;
            case JUMP:       return jumpKey;
            case PAUSE:      return pauseKey;
            default:         return Input.Keys.UNKNOWN;
        }
    }

    /**
     * Assigne une nouvelle touche à une action (avec échange automatique si la touche était déjà utilisée ailleurs).
     * @return true si la touche est valide et a été assignée.
     */
    public boolean setKey(Action action, int newKeyCode) {
        load();
        if (!isBindableKey(newKeyCode)) {
            return false;
        }

        int previousKey = getKey(action);
        // Si une autre action utilisait déjà newKeyCode, lui transférer previousKey pour éviter tout doublon
        for (Action other : Action.values()) {
            if (other != action && getKey(other) == newKeyCode) {
                assignRaw(other, previousKey);
            }
        }

        assignRaw(action, newKeyCode);
        activePreset = detectMatchingPreset();
        save();
        return true;
    }

    private void assignRaw(Action action, int keycode) {
        switch (action) {
            case MOVE_LEFT:  moveLeftKey = keycode; break;
            case MOVE_RIGHT: moveRightKey = keycode; break;
            case JUMP:       jumpKey = keycode; break;
            case PAUSE:      pauseKey = keycode; break;
        }
    }

    private String detectMatchingPreset() {
        if (moveLeftKey == Input.Keys.Q && moveRightKey == Input.Keys.D
                && jumpKey == Input.Keys.SPACE && pauseKey == Input.Keys.P) {
            return PRESET_AZERTY;
        }
        if (moveLeftKey == Input.Keys.A && moveRightKey == Input.Keys.D
                && jumpKey == Input.Keys.SPACE && pauseKey == Input.Keys.P) {
            return PRESET_QWERTY;
        }
        return PRESET_CUSTOM;
    }

    public static boolean isBindableKey(int keycode) {
        if (keycode <= Input.Keys.UNKNOWN) return false;
        if (keycode == Input.Keys.ESCAPE) return false; // Échap réservé à l'annulation / menu universel
        if (keycode == Input.Keys.BACK || keycode == Input.Keys.MENU) return false;
        if (keycode == Input.Keys.SYM || keycode == Input.Keys.CAPS_LOCK || keycode == Input.Keys.NUM_LOCK) return false;
        return true;
    }

    public boolean isActionPressed(Action action) {
        load();
        if (Gdx.input == null) return false;
        switch (action) {
            case MOVE_LEFT:
                return Gdx.input.isKeyPressed(moveLeftKey)
                    || Gdx.input.isKeyPressed(Input.Keys.LEFT);
            case MOVE_RIGHT:
                return Gdx.input.isKeyPressed(moveRightKey)
                    || Gdx.input.isKeyPressed(Input.Keys.RIGHT);
            case JUMP:
                int extraJumpKey = PRESET_AZERTY.equals(activePreset) ? Input.Keys.Z
                    : (PRESET_QWERTY.equals(activePreset) ? Input.Keys.W : -1);
                return Gdx.input.isKeyPressed(jumpKey)
                    || Gdx.input.isKeyPressed(Input.Keys.UP)
                    || (extraJumpKey > 0 && Gdx.input.isKeyPressed(extraJumpKey));
            case PAUSE:
                return Gdx.input.isKeyPressed(pauseKey)
                    || Gdx.input.isKeyPressed(Input.Keys.ESCAPE);
            default:
                return false;
        }
    }

    public boolean isActionJustPressed(Action action) {
        load();
        if (Gdx.input == null) return false;
        switch (action) {
            case MOVE_LEFT:
                return Gdx.input.isKeyJustPressed(moveLeftKey)
                    || Gdx.input.isKeyJustPressed(Input.Keys.LEFT);
            case MOVE_RIGHT:
                return Gdx.input.isKeyJustPressed(moveRightKey)
                    || Gdx.input.isKeyJustPressed(Input.Keys.RIGHT);
            case JUMP:
                int extraJumpKey = PRESET_AZERTY.equals(activePreset) ? Input.Keys.Z
                    : (PRESET_QWERTY.equals(activePreset) ? Input.Keys.W : -1);
                return Gdx.input.isKeyJustPressed(jumpKey)
                    || Gdx.input.isKeyJustPressed(Input.Keys.UP)
                    || (extraJumpKey > 0 && Gdx.input.isKeyJustPressed(extraJumpKey));
            case PAUSE:
                return Gdx.input.isKeyJustPressed(pauseKey)
                    || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE);
            default:
                return false;
        }
    }

    public static String formatKeyName(int keycode) {
        switch (keycode) {
            case Input.Keys.SPACE:       return "ESPACE";
            case Input.Keys.LEFT:        return "FLECHE G.";
            case Input.Keys.RIGHT:       return "FLECHE D.";
            case Input.Keys.UP:          return "FLECHE H.";
            case Input.Keys.DOWN:        return "FLECHE B.";
            case Input.Keys.ESCAPE:      return "ECHAP";
            case Input.Keys.ENTER:       return "ENTREE";
            case Input.Keys.SHIFT_LEFT:  return "MAJ G.";
            case Input.Keys.SHIFT_RIGHT: return "MAJ D.";
            case Input.Keys.CONTROL_LEFT:  return "CTRL G.";
            case Input.Keys.CONTROL_RIGHT: return "CTRL D.";
            case Input.Keys.ALT_LEFT:    return "ALT G.";
            case Input.Keys.ALT_RIGHT:   return "ALT D.";
            case Input.Keys.TAB:         return "TAB";
            default:
                String raw = Input.Keys.toString(keycode);
                return raw != null ? raw.toUpperCase() : ("TOUCHE " + keycode);
        }
    }

    public String getControlsSummaryMovement() {
        load();
        return "Deplacement : " + formatKeyName(moveLeftKey) + " / " + formatKeyName(moveRightKey) + " (ou Fleches)";
    }

    public String getControlsSummaryActions() {
        load();
        String jumpExtra = PRESET_AZERTY.equals(activePreset) ? ", Z"
            : (PRESET_QWERTY.equals(activePreset) ? ", W" : "");
        return "Saut : " + formatKeyName(jumpKey) + jumpExtra + " ou Haut  |  Pause : " + formatKeyName(pauseKey) + " / Echap";
    }
}
