package com.vortexmakers.plateformer.network.messages;

public class PlayerInputMessage extends NetworkMessage {
    public boolean leftPressed;
    public boolean rightPressed;
    public boolean jumpPressed;
    public boolean jumpHeld = true;
    public int inputSequence;

    public PlayerInputMessage() {
        // Constructeur vide requis par Kryo
    }

    public PlayerInputMessage(int playerId, boolean leftPressed, boolean rightPressed,
                              boolean jumpPressed, int inputSequence) {
        this(playerId, leftPressed, rightPressed, jumpPressed, jumpPressed, inputSequence);
    }

    public PlayerInputMessage(int playerId, boolean leftPressed, boolean rightPressed,
                              boolean jumpPressed, boolean jumpHeld, int inputSequence) {
        super(playerId);
        this.leftPressed = leftPressed;
        this.rightPressed = rightPressed;
        this.jumpPressed = jumpPressed;
        this.jumpHeld = jumpHeld;
        this.inputSequence = inputSequence;
    }
}
