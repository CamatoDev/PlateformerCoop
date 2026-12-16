package com.vortexmakers.plateformer.network.messages;

/**
 * MESSAGE DE RESPAWN / DÉGÂT / RÉANIMATION COOP
 */
public class PlayerRespawnMessage extends NetworkMessage {
    public float spawnX;
    public float spawnY;
    public boolean invincible;
    public boolean teleport = true; // false = dégât sur place (knockback), true = téléportation checkpoint
    public boolean revived = false; // true = réanimé par un coéquipier
    public boolean downed = false;  // true = vient de tomber KO en bulle (0 cœur)
    public int remainingHp = 3;

    public PlayerRespawnMessage() {}

    public PlayerRespawnMessage(int playerId, float spawnX, float spawnY, boolean invincible) {
        super(playerId);
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        this.invincible = invincible;
    }

    public PlayerRespawnMessage(int playerId, float spawnX, float spawnY, boolean invincible,
                                boolean teleport, boolean revived, boolean downed, int remainingHp) {
        super(playerId);
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        this.invincible = invincible;
        this.teleport = teleport;
        this.revived = revived;
        this.downed = downed;
        this.remainingHp = remainingHp;
    }
}
