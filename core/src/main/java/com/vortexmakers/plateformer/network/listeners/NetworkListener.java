package com.vortexmakers.plateformer.network.listeners;

import com.vortexmakers.plateformer.network.messages.*;

/**
 * INTERFACE POUR ÉCOUTER LES ÉVÉNEMENTS RÉSEAU
 */
public interface NetworkListener {
    void onPlayerJoined(PlayerJoinMessage message);
    void onPlayerCharacterChanged(PlayerCharacterMessage message);
    void onLobbyStateReceived(LobbyStateMessage message);
    void onPlayerLeft(PlayerLeaveMessage message);
    void onGameStateReceived(GameStateMessage message);
    void onPlatformStateReceived(PlatformStateMessage message);
    void onCollectibleStateReceived(CollectibleStateMessage message);
    void onGameTimerReceived(GameTimerMessage message);
    void onSpikeStateReceived(SpikeStateMessage message);
    void onPlayerRespawned(PlayerRespawnMessage message);
    void onFinishFlagStateReceived(FinishFlagStateMessage message);
    void onConnectedToServer();
    void onDisconnectedFromServer();
    void onConnectionFailed(String reason);
    void onPlayerReadyStateReceived(LobbyStateMessage message);
    void onGameStartReceived();

    /** Un joueur a ouvert / fermé son menu pause. */
    default void onPlayerPauseChanged(PlayerPauseMessage message) {}

    /** Réception de l'état des ennemis (Slimes). */
    default void onEnemyStateReceived(EnemyStateMessage message) {}

    /** Réception de l'état des plateformes mobiles. */
    default void onMovingPlatformStateReceived(MovingPlatformStateMessage message) {}

    /** Réception de l'état des objets interactifs (ressorts, checkpoints, cœurs). */
    default void onLevelObjectsStateReceived(LevelObjectsStateMessage message) {}

    /** Réception d'un Game Over déclenché par le serveur (temps écoulé ou toute l'équipe KO). */
    default void onGameOverReceived(GameOverMessage message) {}
}
