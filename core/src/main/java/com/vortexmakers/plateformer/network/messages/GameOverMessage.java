package com.vortexmakers.plateformer.network.messages;

/**
 * GAMEOVERMESSAGE - Diffusé par le serveur quand le timer expire ("TIMEOUT")
 * ou quand tous les joueurs sont simultanément KO à 0 cœur ("ALL_KO").
 */
public class GameOverMessage extends NetworkMessage {
    public String reason = "TIMEOUT"; // "TIMEOUT" ou "ALL_KO"
    public float elapsedTime = 0f;

    public GameOverMessage() {}

    public GameOverMessage(String reason, float elapsedTime) {
        this.reason = reason;
        this.elapsedTime = elapsedTime;
    }
}
