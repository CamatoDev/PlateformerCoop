package com.vortexmakers.plateformer.lwjgl3;

import com.badlogic.gdx.Input;
import com.vortexmakers.plateformer.utils.ControlsManager;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/**
 * LWJGL3INPUTBRIDGE - Pont natif GLFW (LWJGL3) vers ControlsManager :
 * 1. Utilise GLFW.glfwGetKeyName(glfwKey, 0) pour afficher la VRAIE lettre gravée sur le clavier actif de Windows
 *    (corrige Z <-> W et A <-> Q sur les claviers AZERTY français).
 * 2. Interroge à chaque frame les manettes XInput / PlayStation / Switch / USB génériques via GLFWGamepadState
 *    (avec repli automatique sur glfwGetJoystickButtons / glfwGetJoystickAxes pour les manettes USB DirectInput).
 */
public class Lwjgl3InputBridge implements ControlsManager.PlatformInputBridge {

    private final GLFWGamepadState gamepadState = GLFWGamepadState.create();
    private final boolean[] currentButtons = new boolean[ControlsManager.PAD_BTN_COUNT];
    private final boolean[] previousButtons = new boolean[ControlsManager.PAD_BTN_COUNT];
    private final boolean[] justPressedButtons = new boolean[ControlsManager.PAD_BTN_COUNT];

    private boolean connected = false;
    private String connectedName = null;
    private float leftStickX = 0f;
    private float leftStickY = 0f;

    @Override
    public String getLocalizedKeyName(int gdxKeycode) {
        try {
            int glfwKey = gdxToGlfwKey(gdxKeycode);
            if (glfwKey <= 0) return null;
            String name = GLFW.glfwGetKeyName(glfwKey, 0);
            if (name != null && !name.trim().isEmpty()) {
                return sanitizeKeyLabel(name.trim());
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String sanitizeKeyLabel(String label) {
        // Filtrer uniquement les caractères imprimables supportés par la police Fredoka
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < label.length(); i++) {
            char c = label.charAt(i);
            if (Character.isLetterOrDigit(c) || "!?.,;:+-*/=()[]'&_<>^".indexOf(c) >= 0) {
                sb.append(c);
            }
        }
        return sb.length() > 0 ? sb.toString() : null;
    }

    @Override
    public void pollGamepads() {
        System.arraycopy(currentButtons, 0, previousButtons, 0, ControlsManager.PAD_BTN_COUNT);
        for (int i = 0; i < ControlsManager.PAD_BTN_COUNT; i++) {
            currentButtons[i] = false;
            justPressedButtons[i] = false;
        }
        leftStickX = 0f;
        leftStickY = 0f;
        connected = false;
        connectedName = null;

        try {
            for (int jid = GLFW.GLFW_JOYSTICK_1; jid <= GLFW.GLFW_JOYSTICK_8; jid++) {
                if (!GLFW.glfwJoystickPresent(jid)) continue;

                if (GLFW.glfwJoystickIsGamepad(jid) && GLFW.glfwGetGamepadState(jid, gamepadState)) {
                    connected = true;
                    connectedName = GLFW.glfwGetGamepadName(jid);
                    ByteBuffer btns = gamepadState.buttons();
                    int limit = Math.min(ControlsManager.PAD_BTN_COUNT, btns.remaining());
                    for (int b = 0; b < limit; b++) {
                        currentButtons[b] = (btns.get(b) == GLFW.GLFW_PRESS);
                    }
                    FloatBuffer axes = gamepadState.axes();
                    if (axes.remaining() > GLFW.GLFW_GAMEPAD_AXIS_LEFT_X) {
                        leftStickX = axes.get(GLFW.GLFW_GAMEPAD_AXIS_LEFT_X);
                    }
                    if (axes.remaining() > GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y) {
                        leftStickY = axes.get(GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y);
                    }
                    break;
                } else {
                    // Repli générique DirectInput / manette USB non mappée SDL
                    ByteBuffer rawBtns = GLFW.glfwGetJoystickButtons(jid);
                    FloatBuffer rawAxes = GLFW.glfwGetJoystickAxes(jid);
                    if (rawBtns != null) {
                        connected = true;
                        connectedName = GLFW.glfwGetJoystickName(jid);
                        int limit = Math.min(ControlsManager.PAD_BTN_COUNT, rawBtns.remaining());
                        for (int b = 0; b < limit; b++) {
                            currentButtons[b] = (rawBtns.get(b) == GLFW.GLFW_PRESS);
                        }
                        ByteBuffer hats = GLFW.glfwGetJoystickHats(jid);
                        if (hats != null && hats.remaining() > 0) {
                            byte hat = hats.get(0);
                            if ((hat & GLFW.GLFW_HAT_UP) != 0)    currentButtons[ControlsManager.PAD_BTN_DPAD_UP] = true;
                            if ((hat & GLFW.GLFW_HAT_RIGHT) != 0) currentButtons[ControlsManager.PAD_BTN_DPAD_RIGHT] = true;
                            if ((hat & GLFW.GLFW_HAT_DOWN) != 0)  currentButtons[ControlsManager.PAD_BTN_DPAD_DOWN] = true;
                            if ((hat & GLFW.GLFW_HAT_LEFT) != 0)  currentButtons[ControlsManager.PAD_BTN_DPAD_LEFT] = true;
                        }
                        if (rawAxes != null && rawAxes.remaining() >= 2) {
                            leftStickX = rawAxes.get(0);
                            leftStickY = rawAxes.get(1);
                        }
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {}

        for (int i = 0; i < ControlsManager.PAD_BTN_COUNT; i++) {
            justPressedButtons[i] = currentButtons[i] && !previousButtons[i];
        }
    }

    @Override
    public boolean isGamepadConnected() {
        return connected;
    }

    @Override
    public String getGamepadName() {
        return connectedName;
    }

    @Override
    public boolean isGamepadButtonDown(int padButton) {
        return padButton >= 0 && padButton < ControlsManager.PAD_BTN_COUNT && currentButtons[padButton];
    }

    @Override
    public boolean isGamepadButtonJustPressed(int padButton) {
        return padButton >= 0 && padButton < ControlsManager.PAD_BTN_COUNT && justPressedButtons[padButton];
    }

    @Override
    public int getFirstJustPressedGamepadButton() {
        for (int i = 0; i < ControlsManager.PAD_BTN_COUNT; i++) {
            if (i == ControlsManager.PAD_BTN_GUIDE) continue;
            if (justPressedButtons[i]) return i;
        }
        return -1;
    }

    @Override
    public float getLeftStickX() {
        return leftStickX;
    }

    @Override
    public float getLeftStickY() {
        return leftStickY;
    }

    private static int gdxToGlfwKey(int gdxKey) {
        if (gdxKey >= Input.Keys.A && gdxKey <= Input.Keys.Z) {
            return GLFW.GLFW_KEY_A + (gdxKey - Input.Keys.A);
        }
        if (gdxKey >= Input.Keys.NUM_0 && gdxKey <= Input.Keys.NUM_9) {
            return GLFW.GLFW_KEY_0 + (gdxKey - Input.Keys.NUM_0);
        }
        if (gdxKey >= Input.Keys.NUMPAD_0 && gdxKey <= Input.Keys.NUMPAD_9) {
            return GLFW.GLFW_KEY_KP_0 + (gdxKey - Input.Keys.NUMPAD_0);
        }
        switch (gdxKey) {
            case Input.Keys.SEMICOLON:    return GLFW.GLFW_KEY_SEMICOLON;
            case Input.Keys.COMMA:        return GLFW.GLFW_KEY_COMMA;
            case Input.Keys.PERIOD:       return GLFW.GLFW_KEY_PERIOD;
            case Input.Keys.SLASH:        return GLFW.GLFW_KEY_SLASH;
            case Input.Keys.APOSTROPHE:   return GLFW.GLFW_KEY_APOSTROPHE;
            case Input.Keys.LEFT_BRACKET: return GLFW.GLFW_KEY_LEFT_BRACKET;
            case Input.Keys.RIGHT_BRACKET:return GLFW.GLFW_KEY_RIGHT_BRACKET;
            case Input.Keys.BACKSLASH:    return GLFW.GLFW_KEY_BACKSLASH;
            case Input.Keys.MINUS:        return GLFW.GLFW_KEY_MINUS;
            case Input.Keys.EQUALS:       return GLFW.GLFW_KEY_EQUAL;
            case Input.Keys.GRAVE:        return GLFW.GLFW_KEY_GRAVE_ACCENT;
            default:                      return -1;
        }
    }
}
