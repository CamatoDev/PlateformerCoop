package com.vortexmakers.plateformer.network.messages;

/**
 * PLAYERNAMEMESSAGE - Synchronise le pseudo personnalisé d'un joueur dans le lobby et en jeu.
 */
public class PlayerNameMessage extends NetworkMessage {
    public String playerName;

    public PlayerNameMessage() {}

    public PlayerNameMessage(int playerId, String playerName) {
        super(playerId);
        this.playerName = playerName;
    }
}
