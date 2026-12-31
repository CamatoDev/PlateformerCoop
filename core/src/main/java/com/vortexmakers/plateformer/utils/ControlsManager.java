package com.vortexmakers.plateformer.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;

import java.util.Locale;

/**
 * CONTROLSMANAGER - Gestion unifiée Clavier (AZERTY / QWERTY réel via pont OS GLFW) & Manette (Gamepad).
 * - Résout le décalage scancode GLFW sous AZERTY (Z s'affiche bien "Z", A s'affiche bien "A", Q s'affiche bien "Q").
 * - Garantit que ESPACE (ainsi que Flèche Haut) sert TOUJOURS à sauter en plus de la touche Saut configurée (Z / W / perso).
 * - Prend en charge les manettes Xbox / PlayStation / Switch / USB (stick analogique gauche + croix + rebinding des boutons).
 */
public class ControlsManager {

    private static final String PREFS_NAME = "KawaiiVerseControls";
    private static final String KEY_SCHEMA = "schemaVersion";
    private static final int CURRENT_SCHEMA = 2;

    private static final String KEY_PRESET = "preset";
    private static final String KEY_LEFT   = "moveLeft";
    private static final String KEY_RIGHT  = "moveRight";
    private static final String KEY_JUMP   = "jump";
    private static final String KEY_PAUSE  = "pause";

    private static final String KEY_PAD_LEFT  = "padLeft";
    private static final String KEY_PAD_RIGHT = "padRight";
    private static final String KEY_PAD_JUMP  = "padJump";
    private static final String KEY_PAD_PAUSE = "padPause";

    public static final String PRESET_AZERTY = "AZERTY";
    public static final String PRESET_QWERTY = "QWERTY";
    public static final String PRESET_CUSTOM = "PERSO";

    // Identifiants standardisés des boutons Manette (alignés sur GLFW_GAMEPAD_BUTTON_*)
    public static final int PAD_BTN_A           = 0;  // Croix (PS) / A (Xbox)
    public static final int PAD_BTN_B           = 1;  // Rond (PS) / B (Xbox)
    public static final int PAD_BTN_X           = 2;  // Carré (PS) / X (Xbox)
    public static final int PAD_BTN_Y           = 3;  // Triangle (PS) / Y (Xbox)
    public static final int PAD_BTN_LB          = 4;  // L1 / LB
    public static final int PAD_BTN_RB          = 5;  // R1 / RB
    public static final int PAD_BTN_BACK        = 6;  // Share / Select
    public static final int PAD_BTN_START       = 7;  // Options / Start
    public static final int PAD_BTN_GUIDE       = 8;
    public static final int PAD_BTN_LTHUMB      = 9;  // L3
    public static final int PAD_BTN_RTHUMB      = 10; // R3
    public static final int PAD_BTN_DPAD_UP     = 11;
    public static final int PAD_BTN_DPAD_RIGHT  = 12;
    public static final int PAD_BTN_DPAD_DOWN   = 13;
    public static final int PAD_BTN_DPAD_LEFT   = 14;
    public static final int PAD_BTN_COUNT       = 15;

    public static final float STICK_DEADZONE = 0.30f;

    public enum Action {
        MOVE_LEFT,
        MOVE_RIGHT,
        JUMP,
        PAUSE
    }

    /**
     * Pont injecté par le module lwjgl3 pour interroger les vrais noms de touches OS (glfwGetKeyName)
     * et l'état temps réel des manettes connectées sans coupler le module core à LWJGL.
     */
    public interface PlatformInputBridge {
        String getLocalizedKeyName(int gdxKeycode);
        void pollGamepads();
        boolean isGamepadConnected();
        String getGamepadName();
        boolean isGamepadButtonDown(int padButton);
        boolean isGamepadButtonJustPressed(int padButton);
        int getFirstJustPressedGamepadButton();
        float getLeftStickX();
        float getLeftStickY();
    }

    private static PlatformInputBridge platformBridge;
    private static ControlsManager instance;

    public static void setPlatformBridge(PlatformInputBridge bridge) {
        platformBridge = bridge;
        if (instance != null) {
            instance.onPlatformBridgeReady();
        }
    }

    public static PlatformInputBridge getPlatformBridge() {
        return platformBridge;
    }

    public static ControlsManager getInstance() {
        if (instance == null) {
            instance = new ControlsManager();
        }
        return instance;
    }

    private String activePreset = PRESET_AZERTY;
    // Sur LWJGL3 + clavier AZERTY français : Q physique = Input.Keys.A, Z physique = Input.Keys.W
    private int moveLeftKey  = Input.Keys.A;
    private int moveRightKey = Input.Keys.D;
    private int jumpKey      = Input.Keys.W;
    private int pauseKey     = Input.Keys.P;

    private int padLeftBtn   = PAD_BTN_DPAD_LEFT;
    private int padRightBtn  = PAD_BTN_DPAD_RIGHT;
    private int padJumpBtn   = PAD_BTN_A;
    private int padPauseBtn  = PAD_BTN_START;

    private boolean loaded = false;
    private boolean initializedFromPrefs = false;

    private ControlsManager() {
        load();
    }

    private void onPlatformBridgeReady() {
        if (!initializedFromPrefs) {
            if (isOsAzertyLayout()) {
                applyAzertyPreset();
            } else {
                applyQwertyPreset();
            }
        }
    }

    /**
     * Détecte si la disposition clavier active du système d'exploitation est AZERTY
     * (la touche physique GLFW_KEY_A porte la lettre "Q" ou GLFW_KEY_W porte la lettre "Z").
     */
    public boolean isOsAzertyLayout() {
        if (platformBridge != null) {
            String lblA = platformBridge.getLocalizedKeyName(Input.Keys.A);
            String lblW = platformBridge.getLocalizedKeyName(Input.Keys.W);
            if ("Q".equalsIgnoreCase(lblA) || "Z".equalsIgnoreCase(lblW)) {
                return true;
            }
            if ("A".equalsIgnoreCase(lblA) && "W".equalsIgnoreCase(lblW)) {
                return false;
            }
        }
        // Secours si GLFW n'est pas encore initialisé : se baser sur la locale système française
        String lang = Locale.getDefault().getLanguage();
        return "fr".equalsIgnoreCase(lang);
    }

    /**
     * Recherche le keycode LibGDX dont l'étiquette physique réelle sur le clavier de l'utilisateur
     * correspond à la lettre demandée (ex. "Z", "Q", "A", "W", "D", "P").
     */
    public int findKeyCodeForLabel(String targetLabel, int fallbackGdxKey) {
        if (targetLabel == null || targetLabel.isEmpty()) return fallbackGdxKey;
        int[] candidateKeys = {
            Input.Keys.A, Input.Keys.B, Input.Keys.C, Input.Keys.D, Input.Keys.E,
            Input.Keys.F, Input.Keys.G, Input.Keys.H, Input.Keys.I, Input.Keys.J,
            Input.Keys.K, Input.Keys.L, Input.Keys.M, Input.Keys.N, Input.Keys.O,
            Input.Keys.P, Input.Keys.Q, Input.Keys.R, Input.Keys.S, Input.Keys.T,
            Input.Keys.U, Input.Keys.V, Input.Keys.W, Input.Keys.X, Input.Keys.Y,
            Input.Keys.Z, Input.Keys.SEMICOLON, Input.Keys.COMMA, Input.Keys.PERIOD
        };
        for (int candidate : candidateKeys) {
            if (targetLabel.equalsIgnoreCase(formatKeyName(candidate))) {
                return candidate;
            }
        }
        return fallbackGdxKey;
    }

    public void load() {
        if (loaded) return;
        if (Gdx.app == null) {
            loaded = true;
            applyDefaultForDetectedLayout(false);
            return;
        }
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            int schema = prefs.getInteger(KEY_SCHEMA, 0);
            if (schema < CURRENT_SCHEMA) {
                // Migration propre vers le schéma v2 tenant compte du vrai mapping physique AZERTY/QWERTY
                loaded = true;
                initializedFromPrefs = false;
                applyDefaultForDetectedLayout(true);
                return;
            }

            initializedFromPrefs = true;
            activePreset = prefs.getString(KEY_PRESET, isOsAzertyLayout() ? PRESET_AZERTY : PRESET_QWERTY);
            moveLeftKey  = prefs.getInteger(KEY_LEFT, Input.Keys.A);
            moveRightKey = prefs.getInteger(KEY_RIGHT, Input.Keys.D);
            jumpKey      = prefs.getInteger(KEY_JUMP, Input.Keys.W);
            pauseKey     = prefs.getInteger(KEY_PAUSE, Input.Keys.P);

            padLeftBtn   = prefs.getInteger(KEY_PAD_LEFT, PAD_BTN_DPAD_LEFT);
            padRightBtn  = prefs.getInteger(KEY_PAD_RIGHT, PAD_BTN_DPAD_RIGHT);
            padJumpBtn   = prefs.getInteger(KEY_PAD_JUMP, PAD_BTN_A);
            padPauseBtn  = prefs.getInteger(KEY_PAD_PAUSE, PAD_BTN_START);
            loaded = true;
        } catch (Exception e) {
            loaded = true;
            applyDefaultForDetectedLayout(false);
        }
    }

    private void applyDefaultForDetectedLayout(boolean persist) {
        if (isOsAzertyLayout()) {
            activePreset = PRESET_AZERTY;
            moveLeftKey  = findKeyCodeForLabel("Q", Input.Keys.A);
            moveRightKey = findKeyCodeForLabel("D", Input.Keys.D);
            jumpKey      = findKeyCodeForLabel("Z", Input.Keys.W);
            pauseKey     = findKeyCodeForLabel("P", Input.Keys.P);
        } else {
            activePreset = PRESET_QWERTY;
            moveLeftKey  = findKeyCodeForLabel("A", Input.Keys.A);
            moveRightKey = findKeyCodeForLabel("D", Input.Keys.D);
            jumpKey      = findKeyCodeForLabel("W", Input.Keys.W);
            pauseKey     = findKeyCodeForLabel("P", Input.Keys.P);
        }
        padLeftBtn  = PAD_BTN_DPAD_LEFT;
        padRightBtn = PAD_BTN_DPAD_RIGHT;
        padJumpBtn  = PAD_BTN_A;
        padPauseBtn = PAD_BTN_START;
        if (persist) save();
    }

    public void save() {
        if (Gdx.app == null) return;
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            prefs.putInteger(KEY_SCHEMA, CURRENT_SCHEMA);
            prefs.putString(KEY_PRESET, activePreset);
            prefs.putInteger(KEY_LEFT, moveLeftKey);
            prefs.putInteger(KEY_RIGHT, moveRightKey);
            prefs.putInteger(KEY_JUMP, jumpKey);
            prefs.putInteger(KEY_PAUSE, pauseKey);

            prefs.putInteger(KEY_PAD_LEFT, padLeftBtn);
            prefs.putInteger(KEY_PAD_RIGHT, padRightBtn);
            prefs.putInteger(KEY_PAD_JUMP, padJumpBtn);
            prefs.putInteger(KEY_PAD_PAUSE, padPauseBtn);
            prefs.flush();
            initializedFromPrefs = true;
        } catch (Exception ignored) {}
    }

    /**
     * Préset AZERTY : assigne les vraies touches portant les lettres Q (Gauche), D (Droite), Z (Saut) et P (Pause).
     * Espace reste TOUJOURS actif en alternative permanente de saut !
     */
    public void applyAzertyPreset() {
        activePreset = PRESET_AZERTY;
        int fallbackQ = isOsAzertyLayout() ? Input.Keys.A : Input.Keys.Q;
        int fallbackZ = isOsAzertyLayout() ? Input.Keys.W : Input.Keys.Z;
        moveLeftKey  = findKeyCodeForLabel("Q", fallbackQ);
        moveRightKey = findKeyCodeForLabel("D", Input.Keys.D);
        jumpKey      = findKeyCodeForLabel("Z", fallbackZ);
        pauseKey     = findKeyCodeForLabel("P", Input.Keys.P);
        save();
    }

    /**
     * Préset QWERTY : assigne les vraies touches portant les lettres A (Gauche), D (Droite), W (Saut) et P (Pause).
     * Espace reste TOUJOURS actif en alternative permanente de saut !
     */
    public void applyQwertyPreset() {
        activePreset = PRESET_QWERTY;
        int fallbackA = isOsAzertyLayout() ? Input.Keys.Q : Input.Keys.A;
        int fallbackW = isOsAzertyLayout() ? Input.Keys.Z : Input.Keys.W;
        moveLeftKey  = findKeyCodeForLabel("A", fallbackA);
        moveRightKey = findKeyCodeForLabel("D", Input.Keys.D);
        jumpKey      = findKeyCodeForLabel("W", fallbackW);
        pauseKey     = findKeyCodeForLabel("P", Input.Keys.P);
        save();
    }

    public void resetGamepadDefaults() {
        load();
        padLeftBtn  = PAD_BTN_DPAD_LEFT;
        padRightBtn = PAD_BTN_DPAD_RIGHT;
        padJumpBtn  = PAD_BTN_A;
        padPauseBtn = PAD_BTN_START;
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

    public int getGamepadButton(Action action) {
        load();
        switch (action) {
            case MOVE_LEFT:  return padLeftBtn;
            case MOVE_RIGHT: return padRightBtn;
            case JUMP:       return padJumpBtn;
            case PAUSE:      return padPauseBtn;
            default:         return PAD_BTN_A;
        }
    }

    public boolean setKey(Action action, int newKeyCode) {
        load();
        if (!isBindableKey(newKeyCode)) {
            return false;
        }

        int previousKey = getKey(action);
        for (Action other : Action.values()) {
            if (other != action && getKey(other) == newKeyCode) {
                assignRawKey(other, previousKey);
            }
        }

        assignRawKey(action, newKeyCode);
        activePreset = detectMatchingPreset();
        save();
        return true;
    }

    public boolean setGamepadButton(Action action, int newPadBtn) {
        load();
        if (newPadBtn < 0 || newPadBtn >= PAD_BTN_COUNT || newPadBtn == PAD_BTN_GUIDE) {
            return false;
        }

        int prevBtn = getGamepadButton(action);
        for (Action other : Action.values()) {
            if (other != action && getGamepadButton(other) == newPadBtn) {
                assignRawPad(other, prevBtn);
            }
        }

        assignRawPad(action, newPadBtn);
        save();
        return true;
    }

    private void assignRawKey(Action action, int keycode) {
        switch (action) {
            case MOVE_LEFT:  moveLeftKey = keycode; break;
            case MOVE_RIGHT: moveRightKey = keycode; break;
            case JUMP:       jumpKey = keycode; break;
            case PAUSE:      pauseKey = keycode; break;
        }
    }

    private void assignRawPad(Action action, int padBtn) {
        switch (action) {
            case MOVE_LEFT:  padLeftBtn = padBtn; break;
            case MOVE_RIGHT: padRightBtn = padBtn; break;
            case JUMP:       padJumpBtn = padBtn; break;
            case PAUSE:      padPauseBtn = padBtn; break;
        }
    }

    private String detectMatchingPreset() {
        String l = formatKeyName(moveLeftKey);
        String r = formatKeyName(moveRightKey);
        String j = formatKeyName(jumpKey);
        String p = formatKeyName(pauseKey);
        if ("Q".equalsIgnoreCase(l) && "D".equalsIgnoreCase(r)
                && ("Z".equalsIgnoreCase(j) || "ESPACE".equalsIgnoreCase(j)) && "P".equalsIgnoreCase(p)) {
            return PRESET_AZERTY;
        }
        if ("A".equalsIgnoreCase(l) && "D".equalsIgnoreCase(r)
                && ("W".equalsIgnoreCase(j) || "ESPACE".equalsIgnoreCase(j)) && "P".equalsIgnoreCase(p)) {
            return PRESET_QWERTY;
        }
        return PRESET_CUSTOM;
    }

    public static boolean isBindableKey(int keycode) {
        if (keycode <= Input.Keys.UNKNOWN) return false;
        if (keycode == Input.Keys.ESCAPE) return false; // Échap réservé à l'annulation / pause universelle
        if (keycode == Input.Keys.BACK || keycode == Input.Keys.MENU) return false;
        if (keycode == Input.Keys.SYM || keycode == Input.Keys.CAPS_LOCK || keycode == Input.Keys.NUM_LOCK) return false;
        return true;
    }

    // ============================================================
    // POLLING MANETTE & LECTURE UNIFIÉE (CLAVIER + MANETTE)
    // ============================================================

    public void pollControllerFrame() {
        if (platformBridge != null) {
            platformBridge.pollGamepads();
        }
    }

    public boolean isGamepadConnected() {
        return platformBridge != null && platformBridge.isGamepadConnected();
    }

    public String getConnectedGamepadName() {
        if (platformBridge == null || !platformBridge.isGamepadConnected()) {
            return null;
        }
        String n = platformBridge.getGamepadName();
        return (n != null && !n.trim().isEmpty()) ? n.trim() : "Manette USB";
    }

    public int pollJustPressedGamepadButton() {
        if (platformBridge == null || !platformBridge.isGamepadConnected()) {
            return -1;
        }
        return platformBridge.getFirstJustPressedGamepadButton();
    }

    public boolean isActionPressed(Action action) {
        load();
        boolean kb = false;
        if (Gdx.input != null) {
            switch (action) {
                case MOVE_LEFT:
                    kb = Gdx.input.isKeyPressed(moveLeftKey) || Gdx.input.isKeyPressed(Input.Keys.LEFT);
                    break;
                case MOVE_RIGHT:
                    kb = Gdx.input.isKeyPressed(moveRightKey) || Gdx.input.isKeyPressed(Input.Keys.RIGHT);
                    break;
                case JUMP:
                    // ESPACE et Flèche Haut servent TOUJOURS d'alternatives permanentes de saut !
                    kb = Gdx.input.isKeyPressed(jumpKey)
                      || Gdx.input.isKeyPressed(Input.Keys.SPACE)
                      || Gdx.input.isKeyPressed(Input.Keys.UP);
                    break;
                case PAUSE:
                    kb = Gdx.input.isKeyPressed(pauseKey) || Gdx.input.isKeyPressed(Input.Keys.ESCAPE);
                    break;
            }
        }
        if (kb) return true;

        if (platformBridge != null && platformBridge.isGamepadConnected()) {
            switch (action) {
                case MOVE_LEFT:
                    return platformBridge.isGamepadButtonDown(padLeftBtn)
                        || platformBridge.getLeftStickX() < -STICK_DEADZONE;
                case MOVE_RIGHT:
                    return platformBridge.isGamepadButtonDown(padRightBtn)
                        || platformBridge.getLeftStickX() > STICK_DEADZONE;
                case JUMP:
                    return platformBridge.isGamepadButtonDown(padJumpBtn);
                case PAUSE:
                    return platformBridge.isGamepadButtonDown(padPauseBtn);
            }
        }
        return false;
    }

    public boolean isActionJustPressed(Action action) {
        load();
        boolean kb = false;
        if (Gdx.input != null) {
            switch (action) {
                case MOVE_LEFT:
                    kb = Gdx.input.isKeyJustPressed(moveLeftKey) || Gdx.input.isKeyJustPressed(Input.Keys.LEFT);
                    break;
                case MOVE_RIGHT:
                    kb = Gdx.input.isKeyJustPressed(moveRightKey) || Gdx.input.isKeyJustPressed(Input.Keys.RIGHT);
                    break;
                case JUMP:
                    // ESPACE et Flèche Haut déclenchent TOUJOURS le saut même si une autre touche (Z/W) est assignée !
                    kb = Gdx.input.isKeyJustPressed(jumpKey)
                      || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
                      || Gdx.input.isKeyJustPressed(Input.Keys.UP);
                    break;
                case PAUSE:
                    kb = Gdx.input.isKeyJustPressed(pauseKey) || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE);
                    break;
            }
        }
        if (kb) return true;

        if (platformBridge != null && platformBridge.isGamepadConnected()) {
            switch (action) {
                case MOVE_LEFT:
                    return platformBridge.isGamepadButtonJustPressed(padLeftBtn);
                case MOVE_RIGHT:
                    return platformBridge.isGamepadButtonJustPressed(padRightBtn);
                case JUMP:
                    return platformBridge.isGamepadButtonJustPressed(padJumpBtn);
                case PAUSE:
                    return platformBridge.isGamepadButtonJustPressed(padPauseBtn);
            }
        }
        return false;
    }

    // ============================================================
    // FORMATAGE LISIBLE DES TOUCHES (AVEC VRAI LABEL CLAVIER OS) & BOUTONS MANETTE
    // ============================================================

    public static String formatKeyName(int keycode) {
        switch (keycode) {
            case Input.Keys.SPACE:         return "ESPACE";
            case Input.Keys.LEFT:          return "FLECHE G.";
            case Input.Keys.RIGHT:         return "FLECHE D.";
            case Input.Keys.UP:            return "FLECHE H.";
            case Input.Keys.DOWN:          return "FLECHE B.";
            case Input.Keys.ESCAPE:        return "ECHAP";
            case Input.Keys.ENTER:         return "ENTREE";
            case Input.Keys.SHIFT_LEFT:    return "MAJ G.";
            case Input.Keys.SHIFT_RIGHT:   return "MAJ D.";
            case Input.Keys.CONTROL_LEFT:  return "CTRL G.";
            case Input.Keys.CONTROL_RIGHT: return "CTRL D.";
            case Input.Keys.ALT_LEFT:      return "ALT G.";
            case Input.Keys.ALT_RIGHT:     return "ALT D.";
            case Input.Keys.TAB:           return "TAB";
            case Input.Keys.BACKSPACE:     return "RETOUR";
        }

        // 1. Interroger en priorité le vrai nom de la touche dans la disposition OS active (ex. GLFW sous Windows FR)
        if (platformBridge != null) {
            String osName = platformBridge.getLocalizedKeyName(keycode);
            if (osName != null && !osName.trim().isEmpty()) {
                return osName.trim().toUpperCase(Locale.ROOT);
            }
        }

        // 2. Repli intelligent si la locale est française (AZERTY) en environnement sans fenêtre GLFW
        if ("fr".equalsIgnoreCase(Locale.getDefault().getLanguage())) {
            switch (keycode) {
                case Input.Keys.A:         return "Q";
                case Input.Keys.Q:         return "A";
                case Input.Keys.W:         return "Z";
                case Input.Keys.Z:         return "W";
                case Input.Keys.SEMICOLON: return "M";
                case Input.Keys.M:         return ",";
            }
        }

        String raw = Input.Keys.toString(keycode);
        return raw != null ? raw.toUpperCase(Locale.ROOT) : ("TOUCHE " + keycode);
    }

    public static String formatGamepadButtonName(int padButton) {
        switch (padButton) {
            case PAD_BTN_A:          return "A / Croix";
            case PAD_BTN_B:          return "B / Rond";
            case PAD_BTN_X:          return "X / Carre";
            case PAD_BTN_Y:          return "Y / Triangle";
            case PAD_BTN_LB:         return "LB / L1";
            case PAD_BTN_RB:         return "RB / R1";
            case PAD_BTN_BACK:       return "Select / Share";
            case PAD_BTN_START:      return "Start / Options";
            case PAD_BTN_LTHUMB:     return "Stick G. (L3)";
            case PAD_BTN_RTHUMB:     return "Stick D. (R3)";
            case PAD_BTN_DPAD_UP:    return "Croix Haut";
            case PAD_BTN_DPAD_RIGHT: return "Croix Droite";
            case PAD_BTN_DPAD_DOWN:  return "Croix Bas";
            case PAD_BTN_DPAD_LEFT:  return "Croix Gauche";
            default:                 return "Bouton " + (padButton + 1);
        }
    }

    public String getControlsSummaryMovement() {
        load();
        String base = "Deplacement : " + formatKeyName(moveLeftKey) + " / " + formatKeyName(moveRightKey) + " (ou Fleches)";
        if (isGamepadConnected()) {
            base += "  |  Manette : Stick G. / " + formatGamepadButtonName(padLeftBtn);
        }
        return base;
    }

    public String getControlsSummaryActions() {
        load();
        String jumpLbl = formatKeyName(jumpKey);
        String jumpPart = "ESPACE".equalsIgnoreCase(jumpLbl) ? "ESPACE / Haut" : (jumpLbl + ", ESPACE ou Haut");
        String base = "Saut : " + jumpPart + "  |  Pause : " + formatKeyName(pauseKey) + " / Echap";
        if (isGamepadConnected()) {
            base += " (" + formatGamepadButtonName(padJumpBtn) + " / " + formatGamepadButtonName(padPauseBtn) + ")";
        }
        return base;
    }
}
