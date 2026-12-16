package com.vortexmakers.plateformer.network.messages;

import java.util.ArrayList;
import java.util.List;

/**
 * ENEMYSTATEMESSAGE - Synchronise la position et l'état (vivant / écrasé) des ennemis.
 */
public class EnemyStateMessage extends NetworkMessage {
    public List<EnemyData> enemies;

    public EnemyStateMessage() {
        this.enemies = new ArrayList<>();
    }

    public static class EnemyData {
        public int enemyId;
        public String type; // "slime_normal" ou "slime_spike"
        public float x;
        public float y;
        public float velocityX;
        public boolean alive;
        public int defeatedByPlayerId;

        public EnemyData() {}

        public EnemyData(int enemyId, String type, float x, float y,
                         float velocityX, boolean alive, int defeatedByPlayerId) {
            this.enemyId = enemyId;
            this.type = type;
            this.x = x;
            this.y = y;
            this.velocityX = velocityX;
            this.alive = alive;
            this.defeatedByPlayerId = defeatedByPlayerId;
        }
    }
}
