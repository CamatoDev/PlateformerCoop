package com.vortexmakers.plateformer.lwjgl3;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Window;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import com.vortexmakers.plateformer.core.PlateformerGame;
import com.vortexmakers.plateformer.utils.ControlsManager;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;
import org.lwjgl.system.windows.User32;

import java.nio.ByteBuffer;
import java.util.Locale;

public class Lwjgl3Launcher {

    private static final String[] ICON_PATHS = new String[]{
        "Icons/kawaii_icon_256.png",
        "Icons/kawaii_icon_128.png",
        "Icons/kawaii_icon_64.png",
        "Icons/kawaii_icon_48.png",
        "Icons/kawaii_icon_32.png",
        "Icons/kawaii_icon_16.png"
    };

    public static void main(String[] arg) {
        if (StartupHelper.startNewJvmIfRequired()) return;

        final boolean isWindows = System.getProperty("os.name", "")
            .toLowerCase(Locale.ROOT).contains("win");

        if (isWindows) {
            // Détache la fenêtre de l'icône générique de java.exe dans la barre des tâches Windows 10/11
            applyWindowsAppUserModelId("VortexMakers.KawaiiVerse");
        }

        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setForegroundFPS(60);
        config.setTitle("Kawaii Verse");
        config.useVsync(true);
        config.setWindowedMode(1080, 720);
        config.setWindowIcon(Files.FileType.Internal, ICON_PATHS);
        config.setResizable(true);

        final Lwjgl3InputBridge inputBridge = new Lwjgl3InputBridge();
        config.setWindowListener(new Lwjgl3WindowAdapter() {
            private Lwjgl3Window mainWindow;
            private boolean refreshedAfterFocus = false;

            @Override
            public void created(Lwjgl3Window window) {
                this.mainWindow = window;
                // Une fois la fenêtre GLFW créée, glfwGetKeyName et les manettes GLFW sont 100% opérationnels
                ControlsManager.setPlatformBridge(inputBridge);
                if (isWindows) {
                    enforceWindowsTaskbarIcon(window);
                }
            }

            @Override
            public void focusGained() {
                if (isWindows && !refreshedAfterFocus && mainWindow != null) {
                    refreshedAfterFocus = true;
                    enforceWindowsTaskbarIcon(mainWindow);
                }
            }
        });

        new Lwjgl3Application(new PlateformerGame(), config);
    }

    private static void applyWindowsAppUserModelId(String appId) {
        try (SharedLibrary shell32 = APIUtil.apiCreateLibrary("shell32");
             MemoryStack stack = MemoryStack.stackPush()) {
            long fn = shell32.getFunctionAddress("SetCurrentProcessExplicitAppUserModelID");
            if (fn != MemoryUtil.NULL) {
                ByteBuffer wideAppId = stack.UTF16(appId);
                JNI.callPI(MemoryUtil.memAddress(wideAppId), fn);
            }
        } catch (Throwable t) {
            System.err.println("[Launcher] Impossible de définir AppUserModelID : " + t.getMessage());
        }
    }

    private static void enforceWindowsTaskbarIcon(Lwjgl3Window window) {
        try {
            if (Gdx.files != null) {
                com.badlogic.gdx.graphics.Pixmap[] pixmaps = new com.badlogic.gdx.graphics.Pixmap[ICON_PATHS.length];
                try {
                    for (int i = 0; i < ICON_PATHS.length; i++) {
                        pixmaps[i] = new com.badlogic.gdx.graphics.Pixmap(Gdx.files.internal(ICON_PATHS[i]));
                    }
                    window.setIcon(pixmaps);
                } finally {
                    for (com.badlogic.gdx.graphics.Pixmap pm : pixmaps) {
                        if (pm != null) pm.dispose();
                    }
                }
            }

            long glfwHandle = window.getWindowHandle();
            if (glfwHandle == MemoryUtil.NULL) return;

            long hwnd = GLFWNativeWin32.glfwGetWin32Window(glfwHandle);
            if (hwnd == MemoryUtil.NULL) return;

            long sendMsgFn = User32.Functions.SendMessage;
            long hIconBig = JNI.callPPPP(hwnd, User32.WM_GETICON, 1L, 0L, sendMsgFn);
            long hIconSmall = JNI.callPPPP(hwnd, User32.WM_GETICON, 0L, 0L, sendMsgFn);

            if (hIconBig != MemoryUtil.NULL) {
                User32.SetClassLongPtr(hwnd, User32.GCL_HICON, hIconBig);
                User32.SendMessage(hwnd, User32.WM_SETICON, 1L, hIconBig);
            }
            if (hIconSmall != MemoryUtil.NULL) {
                User32.SetClassLongPtr(hwnd, User32.GCL_HICONSM, hIconSmall);
                User32.SendMessage(hwnd, User32.WM_SETICON, 0L, hIconSmall);
            }
        } catch (Throwable t) {
            System.err.println("[Launcher] Impossible de synchroniser l'icône barre des tâches : " + t.getMessage());
        }
    }
}
