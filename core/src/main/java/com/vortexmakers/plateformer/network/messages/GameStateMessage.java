package com.vortexmakers.plateformer.network.messages;

import java.util.HashMap;
import java.util.Map;

public class GameStateMessage extends NetworkMessage {
    public Map<Integer, PlayerData> playerStates;
    public long serverTime;

    public GameStateMessage() {
        this.playerStates = new HashMap<>();
    }

    /**
     * DONNÉES D'UN JOUEUR - Position, vitesse, état, vies (cœurs), KO et score autoritaire.
     */
    public static class PlayerData {
        public float x, y;
        public float velocityX, velocityY;
        public boolean isGrounded;
        public String playerName;
        public int hp = 3;
        public int maxHp = 3;
        public boolean isDowned = false;
        public boolean isInvincible = false;
        public int score = 0;

        public PlayerData() {}

        public PlayerData(float x, float y, float velocityX, float velocityY,
                          boolean isGrounded, String playerName) {
            this.x = x;
            this.y = y;
            this.velocityX = velocityX;
            this.velocityY = velocityY;
            this.isGrounded = isGrounded;
            this.playerName = playerName;
        }
    }
}
