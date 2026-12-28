package com.vortexmakers.plateformer.network.messages;

/**
 * MESSAGE DE LANCEMENT DE PARTIE
 * Transporte les métadonnées du niveau chargé par l'hôte (id, nom, biome, largeur, temps cible étoile).
 */
public class GameStartMessage extends NetworkMessage {
    public String levelId = "1-1";
    public String levelDisplayName = "Monde 1-1 : Sentier d'Emeraude";
    public String biome = "GRASS";
    public int worldWidth = 3200;
    public float targetTime = 75f;

    public GameStartMessage() {}

    public GameStartMessage(String levelId, String levelDisplayName, String biome, int worldWidth, float targetTime) {
        this.levelId = levelId;
        this.levelDisplayName = levelDisplayName;
        this.biome = biome;
        this.worldWidth = worldWidth;
        this.targetTime = targetTime;
    }
}
