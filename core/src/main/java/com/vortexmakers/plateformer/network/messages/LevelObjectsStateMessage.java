package com.vortexmakers.plateformer.network.messages;

import java.util.ArrayList;
import java.util.List;

/**
 * LEVELOBJECTSSTATEMESSAGE - Synchronise les ressorts, checkpoints intermédiaires et cœurs bonus.
 */
public class LevelObjectsStateMessage extends NetworkMessage {
    public List<SpringData> springs = new ArrayList<>();
    public List<CheckpointData> checkpoints = new ArrayList<>();
    public List<HeartData> hearts = new ArrayList<>();

    public LevelObjectsStateMessage() {}

    public static class SpringData {
        public int id;
        public float x, y;
        public int triggerCount;

        public SpringData() {}

        public SpringData(int id, float x, float y, int triggerCount) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.triggerCount = triggerCount;
        }
    }

    public static class CheckpointData {
        public int id;
        public float x, y;
        public boolean activated;
        public int activatedByPlayerId;

        public CheckpointData() {}

        public CheckpointData(int id, float x, float y, boolean activated, int activatedByPlayerId) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.activated = activated;
            this.activatedByPlayerId = activatedByPlayerId;
        }
    }

    public static class HeartData {
        public int id;
        public float x, y;
        public boolean collected;
        public int collectedByPlayerId;

        public HeartData() {}

        public HeartData(int id, float x, float y, boolean collected, int collectedByPlayerId) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.collected = collected;
            this.collectedByPlayerId = collectedByPlayerId;
        }
    }
}
