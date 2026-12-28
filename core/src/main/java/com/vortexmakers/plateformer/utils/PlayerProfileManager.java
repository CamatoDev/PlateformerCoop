package com.vortexmakers.plateformer.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * PLAYERPROFILEMANAGER - Gère et sauvegarde localement le pseudo personnalisé
 * et le personnage favori du joueur entre les sessions.
 */
public class PlayerProfileManager {

    private static final String PREFS_NAME = "KawaiiVerseProfile";
    private static final String KEY_PSEUDO = "pseudo";
    private static final String KEY_CHARACTER = "favoriteCharacter";
    public static final int MAX_PSEUDO_LENGTH = 14;

    private static PlayerProfileManager instance;

    public static PlayerProfileManager getInstance() {
        if (instance == null) {
            instance = new PlayerProfileManager();
        }
        return instance;
    }

    private String pseudo = "Explorateur";
    private String favoriteCharacter = "beige";
    private boolean loaded = false;

    private PlayerProfileManager() {
        load();
    }

    public void load() {
        if (loaded) return;
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            pseudo = sanitizePseudo(prefs.getString(KEY_PSEUDO, "Explorateur"));
            favoriteCharacter = sanitizeCharacter(prefs.getString(KEY_CHARACTER, "beige"));
            loaded = true;
        } catch (Exception e) {
            System.err.println("[Profile] Impossible de charger le profil : " + e.getMessage());
        }
    }

    public static String sanitizePseudo(String raw) {
        if (raw == null) return "Explorateur";
        String cleaned = raw.trim().replaceAll("[\\r\\n\\t]", "");
        if (cleaned.isEmpty()) return "Explorateur";
        if (cleaned.length() > MAX_PSEUDO_LENGTH) {
            cleaned = cleaned.substring(0, MAX_PSEUDO_LENGTH).trim();
        }
        return cleaned.isEmpty() ? "Explorateur" : cleaned;
    }

    private static String sanitizeCharacter(String raw) {
        if (raw == null) return "beige";
        switch (raw.trim().toLowerCase()) {
            case "beige":
            case "green":
            case "pink":
            case "purple":
            case "yellow":
                return raw.trim().toLowerCase();
            default:
                return "beige";
        }
    }

    public String getPseudo() {
        load();
        return pseudo;
    }

    public void setPseudo(String newPseudo) {
        load();
        String sanitized = sanitizePseudo(newPseudo);
        if (!sanitized.equals(this.pseudo)) {
            this.pseudo = sanitized;
            save();
        }
    }

    public String getFavoriteCharacter() {
        load();
        return favoriteCharacter;
    }

    public void setFavoriteCharacter(String characterType) {
        load();
        String sanitized = sanitizeCharacter(characterType);
        if (!sanitized.equals(this.favoriteCharacter)) {
            this.favoriteCharacter = sanitized;
            save();
        }
    }

    private void save() {
        try {
            Preferences prefs = Gdx.app.getPreferences(PREFS_NAME);
            prefs.putString(KEY_PSEUDO, pseudo);
            prefs.putString(KEY_CHARACTER, favoriteCharacter);
            prefs.flush();
        } catch (Exception e) {
            System.err.println("[Profile] Impossible de sauvegarder le profil : " + e.getMessage());
        }
    }
}
