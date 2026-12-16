package com.vortexmakers.plateformer.levels;

import com.badlogic.gdx.graphics.Color;

/**
 * BIOMETHEME - Identité visuelle d'un Monde / Niveau.
 * Chaque thème pointe vers les tuiles terrain_<prefix>_* et un décor dédié dans assets/.
 */
public enum BiomeTheme {
    GRASS(
        "grass",
        "Plaines Emeraude",
        "Backgrounds/background_color_trees.png",
        new Color(1f, 1f, 1f, 1f)
    ),
    SAND(
        "sand",
        "Dunes Dorees",
        "Backgrounds/background_color_desert.png",
        new Color(1f, 0.96f, 0.86f, 1f)
    ),
    SNOW(
        "snow",
        "Pics Glaces",
        "Backgrounds/background_fade_hills.png",
        new Color(0.86f, 0.95f, 1f, 1f)
    ),
    PURPLE(
        "purple",
        "Foret Crepusculaire",
        "Backgrounds/background_color_mushrooms.png",
        new Color(0.92f, 0.84f, 1f, 1f)
    ),
    STONE(
        "stone",
        "Citadelle de Briques",
        "Backgrounds/background_fade_hills.png",
        new Color(0.76f, 0.78f, 0.86f, 1f)
    );

    public final String tilePrefix;
    public final String displayName;
    public final String backgroundPath;
    public final Color skyTint;

    BiomeTheme(String tilePrefix, String displayName, String backgroundPath, Color skyTint) {
        this.tilePrefix = tilePrefix;
        this.displayName = displayName;
        this.backgroundPath = backgroundPath;
        this.skyTint = skyTint;
    }

    public static BiomeTheme fromName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return GRASS;
        try {
            return BiomeTheme.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return GRASS;
        }
    }
}
