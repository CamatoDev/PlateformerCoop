package com.vortexmakers.plateformer.network.messages;

import java.util.ArrayList;
import java.util.List;

/**
 * MOVINGPLATFORMSTATEMESSAGE - Positions et vitesses courantes des plateformes mobiles.
 */
public class MovingPlatformStateMessage extends NetworkMessage {
    public List<MovingPlatformData> platforms = new ArrayList<>();

    public MovingPlatformStateMessage() {}

    public static class MovingPlatformData {
        public int id;
        public float x, y, width, height;
        public float velocityX, velocityY;

        public MovingPlatformData() {}

        public MovingPlatformData(int id, float x, float y, float width, float height,
                                  float velocityX, float velocityY) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.velocityX = velocityX;
            this.velocityY = velocityY;
        }
    }
}
