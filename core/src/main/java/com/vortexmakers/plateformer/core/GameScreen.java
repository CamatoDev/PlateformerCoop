package com.vortexmakers.plateformer.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector3;
import com.vortexmakers.plateformer.entities.*;
import com.vortexmakers.plateformer.levels.BiomeTheme;
import com.vortexmakers.plateformer.network.NetworkManager;
import com.vortexmakers.plateformer.network.listeners.NetworkListener;
import com.vortexmakers.plateformer.network.messages.*;
import com.vortexmakers.plateformer.utils.AssetManager;
import com.vortexmakers.plateformer.utils.AudioManager;
import com.vortexmakers.plateformer.utils.Constants;
import com.vortexmakers.plateformer.utils.ControlsManager;
import com.vortexmakers.plateformer.utils.ControlsManager.Action;
import com.vortexmakers.plateformer.utils.FontManager;
import com.vortexmakers.plateformer.utils.ParticleSystem;

import java.util.*;

public class GameScreen implements Screen, NetworkListener {
    private final PlateformerGame game;
    private final OrthographicCamera gameCamera;
    private final OrthographicCamera uiCamera;
    private SpriteBatch batch;
    private final GlyphLayout glyphLayout = new GlyphLayout();

    // Réseau
    private final NetworkManager networkManager;
    private int localPlayerId = -1;
    private float networkUpdateTimer = 0f;
    private static int globalInputSequence = 1;
    private boolean jumpInputCaptured = false;

    // Joueurs & États
    private Player localPlayer;
    private final Map<Integer, Player> remotePlayers = new HashMap<>();
    private final Map<Integer, String> playerCharacters = new HashMap<>();
    private final List<PlayerJoinMessage> pendingJoinMessages = new ArrayList<>();

    private int localPlayerScore = 0;
    private int localHp = 3;
    private int localMaxHp = 3;
    private boolean localDowned = false;
    private boolean localPlayerInvincible = false;

    private final Map<Integer, Integer> remotePlayerScores = new HashMap<>();
    private final Map<Integer, Integer> remotePlayerHp = new HashMap<>();
    private final Map<Integer, Integer> remotePlayerMaxHp = new HashMap<>();
    private final Map<Integer, String> remotePlayerNames = new HashMap<>();
    private final Set<Integer> downedPlayers = new HashSet<>();
    private final Set<Integer> invincibleRemotePlayers = new HashSet<>();
    private final Vector3 tmpProjectVec = new Vector3();

    // Entités du niveau
    private final Map<Integer, Platform> clientPlatforms = new HashMap<>();
    private final Map<Integer, MovingPlatform> clientMovingPlatforms = new HashMap<>();
    private final Map<Integer, Collectible> clientCollectibles = new HashMap<>();
    private final Map<Integer, Spike> clientSpikes = new HashMap<>();
    private final Map<Integer, Enemy> clientEnemies = new HashMap<>();
    private final Map<Integer, SpringPad> clientSprings = new HashMap<>();
    private final Map<Integer, CheckpointFlag> clientCheckpoints = new HashMap<>();
    private final Map<Integer, HeartPickup> clientHearts = new HashMap<>();
    private final Map<Integer, GemPickup> clientGems = new HashMap<>();
    private final DecorationLayer decorationLayer = new DecorationLayer();
    private ParticleSystem particleSystem;
    private boolean decorationsDirty = true;

    private FinishFlag finishFlag;
    private Set<Integer> playersWhoFinishedLevel = new HashSet<>();
    private boolean allPlayersFinished = false;

    // Métadonnées du niveau actif
    private BiomeTheme biomeTheme = BiomeTheme.GRASS;
    private int levelWorldWidth = Constants.WORLD_WIDTH;
    private String levelDisplayName = "";
    private float levelTargetTime = 75f;

    // Rendu & Parallaxe
    private final AssetManager assets;
    private Texture backgroundSky;
    private Texture backgroundLayer;
    private Texture backgroundClouds;
    private float cloudOffset = 0f;
    private float flashTimer = 0f;

    private boolean gameReady = false;
    private float gameTimer = 0f;
    private float levelTimeLimit = 180f;
    private boolean timerStarted = false;

    // HUD & UI
    private final Map<String, Texture> hudPortraits = new HashMap<>();
    private final Map<String, Texture> hudCardsByTheme = new HashMap<>();
    private Texture hudCoinIcon;
    private Texture hudCardShadowTex;
    private Texture hudAvatarMedallionTex;
    private Texture hudCoinCapsuleTex;
    private Texture hudTagPillTex;
    private Texture hudDividerTex;
    private Texture hudTimerBg;
    private Texture hudLevelTitlePillTex;
    private Texture hudGemPillTex;
    private Texture overheadNamePillTex;
    private Texture rescueBubbleTex;
    private String localCharacterType = "beige";

    // Transitions
    private boolean transitioningToWin = false;
    private boolean transitioningToGameOver = false;
    private boolean wasGrounded = false;

    // Menu Pause
    private PauseMenu pauseMenu;
    private boolean paused = false;
    private boolean leaving = false;
    private final Set<Integer> pausedPlayers = new HashSet<>();
    private Texture hudPauseBtnBg;
    private Texture hudPauseBar;
    private Texture pauseBubbleBg;

    public GameScreen(PlateformerGame game, NetworkManager networkManager, String selectedCharacter) {
        this.game = game;
        this.networkManager = NetworkManager.getInstance();
        this.networkManager.setNetworkListener(this);
        this.localCharacterType = selectedCharacter != null ? selectedCharacter : "beige";
        this.localPlayerId = this.networkManager.getLocalPlayerId();
        this.playerCharacters.put(localPlayerId, this.localCharacterType);

        FontManager.getInstance().load();
        this.assets = AssetManager.getInstance();
        if (!assets.areAssetsLoaded()) {
            assets.loadAssets();
        }

        // Récupérer les métadonnées du niveau actif depuis NetworkManager
        this.levelTargetTime = this.networkManager.getCurrentTargetTime();
        applyLevelMetadata(
            this.networkManager.getCurrentBiomeTheme(),
            this.networkManager.getCurrentWorldWidth(),
            this.networkManager.getCurrentLevelDisplayName()
        );

        gameCamera = new OrthographicCamera();
        gameCamera.setToOrtho(false, Constants.GAME_WIDTH, Constants.GAME_HEIGHT);
        uiCamera = new OrthographicCamera();
        uiCamera.setToOrtho(false, Constants.SCREEN_WIDTH, Constants.SCREEN_HEIGHT);

        batch = new SpriteBatch();
        particleSystem = new ParticleSystem();
        backgroundSky = assets.getBackgroundSky();
        backgroundClouds = assets.getBackgroundClouds();

        localPlayer = new Player(60f, 110f, this.localCharacterType);

        initFromNetworkCache();
    }

    private void applyLevelMetadata(BiomeTheme theme, int worldWidth, String displayName) {
        this.biomeTheme = theme != null ? theme : BiomeTheme.GRASS;
        this.levelWorldWidth = worldWidth > 0 ? worldWidth : Constants.WORLD_WIDTH;
        this.levelDisplayName = displayName != null ? displayName : "";
        if (assets != null && assets.areAssetsLoaded()) {
            this.backgroundLayer = assets.getBiomeTiles(this.biomeTheme).backgroundLayer;
        }
        for (Platform p : clientPlatforms.values()) {
            p.setBiomeTheme(this.biomeTheme);
        }
        for (MovingPlatform mp : clientMovingPlatforms.values()) {
            mp.setBiomeTheme(this.biomeTheme);
        }
        decorationsDirty = true;
    }

    private void initFromNetworkCache() {
        GameStartMessage cachedStart = networkManager.getCachedGameStart();
        if (cachedStart != null) {
            if (cachedStart.targetTime > 0f) {
                this.levelTargetTime = cachedStart.targetTime;
            }
            applyLevelMetadata(
                BiomeTheme.fromName(cachedStart.biome),
                cachedStart.worldWidth,
                cachedStart.levelDisplayName
            );
        }

        PlatformStateMessage cachedPlatforms = networkManager.getCachedPlatformState();
        if (cachedPlatforms != null) onPlatformStateReceived(cachedPlatforms);

        MovingPlatformStateMessage cachedMoving = networkManager.getCachedMovingPlatformState();
        if (cachedMoving != null) onMovingPlatformStateReceived(cachedMoving);

        SpikeStateMessage cachedSpikes = networkManager.getCachedSpikeState();
        if (cachedSpikes != null) onSpikeStateReceived(cachedSpikes);

        CollectibleStateMessage cachedCollectibles = networkManager.getCachedCollectibleState();
        if (cachedCollectibles != null) onCollectibleStateReceived(cachedCollectibles);

        EnemyStateMessage cachedEnemies = networkManager.getCachedEnemyState();
        if (cachedEnemies != null) onEnemyStateReceived(cachedEnemies);

        LevelObjectsStateMessage cachedObjects = networkManager.getCachedLevelObjectsState();
        if (cachedObjects != null) onLevelObjectsStateReceived(cachedObjects);

        FinishFlagStateMessage cachedFlag = networkManager.getCachedFinishFlagState();
        if (cachedFlag != null) onFinishFlagStateReceived(cachedFlag);

        Map<Integer, PlayerJoinMessage> cachedJoins = networkManager.getCachedRemotePlayerJoins();
        for (PlayerJoinMessage joinMsg : cachedJoins.values()) {
            if (joinMsg.playerId == localPlayerId) continue;
            if (remotePlayers.containsKey(joinMsg.playerId)) continue;
            createRemotePlayer(joinMsg);
        }
    }

    @Override
    public void render(float delta) {
        if (!networkManager.isConnected()) {
            if (!leaving) {
                game.setScreen(new TitleScreen(game));
            }
            return;
        }

        if (!gameReady) {
            batch.setProjectionMatrix(uiCamera.combined);
            batch.begin();
            BitmapFont body = FontManager.getInstance().getBody();
            body.setColor(Color.WHITE);
            body.draw(batch, "Chargement du niveau...", Constants.SCREEN_WIDTH / 2f - 140f, Constants.SCREEN_HEIGHT / 2f);
            batch.end();
            return;
        }

        flashTimer += delta;
        updateBackground(delta);
        update(delta);
        updateCamera();

        if (decorationsDirty) {
            decorationLayer.rebuild(
                biomeTheme,
                clientPlatforms.values(),
                clientSpikes.values(),
                clientSprings.values(),
                clientCheckpoints.values(),
                finishFlag
            );
            decorationsDirty = false;
        }

        batch.setProjectionMatrix(gameCamera.combined);
        batch.begin();

        renderBackground();
        decorationLayer.render(batch);
        renderPlatforms();
        renderMovingPlatforms();
        renderInteractiveObjects();
        renderCollectibles();
        renderSpikes();
        renderEnemies();

        if (finishFlag != null) {
            finishFlag.render(batch);
        }

        renderPlayers();
        if (particleSystem != null) {
            particleSystem.render(batch);
        }

        batch.end();

        renderUI();

        if (paused && pauseMenu != null) {
            pauseMenu.render(delta);
        }

        updateCollectibles(delta);
    }

    private void updateBackground(float delta) {
        cloudOffset += Constants.CLOUD_SCROLL_SPEED * delta;
        if (cloudOffset > 256f * Constants.CLOUD_SCALE) {
            cloudOffset = 0f;
        }
    }

    private void update(float delta) {
        handlePauseInput();

        if (finishFlag != null) {
            finishFlag.update(delta);
        }

        for (MovingPlatform mp : clientMovingPlatforms.values()) {
            mp.update(delta);
        }
        for (SpringPad sp : clientSprings.values()) {
            sp.update(delta);
        }
        for (CheckpointFlag cp : clientCheckpoints.values()) {
            cp.update(delta);
        }
        for (HeartPickup hp : clientHearts.values()) {
            hp.update(delta);
        }
        for (GemPickup gp : clientGems.values()) {
            gp.update(delta);
        }
        if (particleSystem != null) {
            particleSystem.update(delta);
        }

        Iterator<Map.Entry<Integer, Enemy>> enemyIt = clientEnemies.entrySet().iterator();
        while (enemyIt.hasNext()) {
            Enemy e = enemyIt.next().getValue();
            e.update(delta);
            if (e.isFullyRemoved()) {
                e.dispose();
                enemyIt.remove();
            }
        }

        if (!localDowned) {
            localPlayer.updateAnimation(delta);
        }
        sendNetworkUpdates(delta);

        for (Map.Entry<Integer, Player> entry : remotePlayers.entrySet()) {
            if (!downedPlayers.contains(entry.getKey())) {
                entry.getValue().updateAnimation(delta);
            }
        }
    }

    private void sendNetworkUpdates(float delta) {
        boolean controlsBlocked = paused || localDowned;
        ControlsManager cm = ControlsManager.getInstance();

        if (!controlsBlocked && cm.isActionJustPressed(Action.JUMP)) {
            jumpInputCaptured = true;
            if (localPlayer.isGrounded()) {
                AudioManager.getInstance().playJump();
                if (particleSystem != null) {
                    particleSystem.spawnJumpDust(localPlayer.getPosition().x + 20f, localPlayer.getPosition().y);
                }
            }
        }

        networkUpdateTimer += delta;
        if (networkUpdateTimer >= Constants.NETWORK_UPDATE_INTERVAL) {
            networkUpdateTimer = 0f;

            if (networkManager.isConnected()) {
                boolean leftPressed = !controlsBlocked && cm.isActionPressed(Action.MOVE_LEFT);
                boolean rightPressed = !controlsBlocked && cm.isActionPressed(Action.MOVE_RIGHT);
                boolean jumpHeld = !controlsBlocked && cm.isActionPressed(Action.JUMP);
                boolean jumpPressed = !controlsBlocked && jumpInputCaptured;
                jumpInputCaptured = false;

                int currentSequence = globalInputSequence;
                globalInputSequence = (globalInputSequence + 1) % Constants.MAX_SEQUENCE;
                if (globalInputSequence <= 0) globalInputSequence = 1;

                networkManager.sendPlayerInput(leftPressed, rightPressed, jumpPressed, jumpHeld, currentSequence);
            }
        }

        boolean movingHorizontally = !controlsBlocked
            && (cm.isActionPressed(Action.MOVE_LEFT) || cm.isActionPressed(Action.MOVE_RIGHT));

        if (localPlayer.isGrounded() && movingHorizontally) {
            AudioManager.getInstance().playWalking(delta);
        } else {
            AudioManager.getInstance().resetWalkTimer();
        }
    }

    private void updateCamera() {
        float targetX = localPlayer.getPosition().x + Constants.CAMERA_LEAD;
        float minCameraX = Constants.GAME_WIDTH / 2f;
        float maxCameraX = Math.max(minCameraX, levelWorldWidth - Constants.GAME_WIDTH / 2f);
        targetX = Math.max(minCameraX, Math.min(targetX, maxCameraX));

        gameCamera.position.x = targetX;
        gameCamera.position.y = Constants.GAME_HEIGHT / 2f;
        gameCamera.update();
    }

    // ============================================================
    // RENDU MONDE & ENTITÉS
    // ============================================================

    private void renderBackground() {
        float camX = gameCamera.position.x;
        float camY = gameCamera.position.y;
        float screenLeft = camX - Constants.GAME_WIDTH / 2f;
        float screenBottom = camY - Constants.GAME_HEIGHT / 2f;
        float screenRight = camX + Constants.GAME_WIDTH / 2f;
        float screenTop = camY + Constants.GAME_HEIGHT / 2f;

        batch.setColor(biomeTheme.skyTint);
        renderSky(screenLeft, screenBottom, screenRight, screenTop);
        renderBiomeBackdrop(screenLeft, screenBottom, screenRight, screenTop);
        batch.setColor(1f, 1f, 1f, 1f);
        renderClouds(screenLeft, screenBottom, screenRight, screenTop);
    }

    private void renderSky(float screenLeft, float screenBottom, float screenRight, float screenTop) {
        float skyTileSize = 256f;
        int tilesX = (int) Math.ceil((screenRight - screenLeft) / skyTileSize) + 1;
        int tilesY = (int) Math.ceil((screenTop - screenBottom) / skyTileSize) + 1;
        float startX = (float) Math.floor(screenLeft / skyTileSize) * skyTileSize;
        float startY = (float) Math.floor(screenBottom / skyTileSize) * skyTileSize;

        for (int x = 0; x < tilesX; x++) {
            for (int y = 0; y < tilesY; y++) {
                batch.draw(backgroundSky, startX + x * skyTileSize, startY + y * skyTileSize, skyTileSize, skyTileSize);
            }
        }
    }

    private void renderBiomeBackdrop(float screenLeft, float screenBottom, float screenRight, float screenTop) {
        Texture layer = backgroundLayer != null ? backgroundLayer : assets.getBackgroundTrees();
        float tileSize = 256f;
        float layerY = screenBottom + (screenTop - screenBottom) * Constants.TREES_Y_POSITION;
        int tilesNeeded = (int) Math.ceil((screenRight - screenLeft) / tileSize) + 2;
        float startX = (float) Math.floor(screenLeft / tileSize) * tileSize;

        for (int i = 0; i < tilesNeeded; i++) {
            float tileX = startX + i * tileSize;
            if (tileX >= -tileSize && tileX < levelWorldWidth + tileSize) {
                batch.draw(layer, tileX, layerY, tileSize, tileSize);
            }
        }
    }

    private void renderClouds(float screenLeft, float screenBottom, float screenRight, float screenTop) {
        float cloudScaledSize = 256f * Constants.CLOUD_SCALE;
        float cloudsY = screenBottom + (screenTop - screenBottom) * Constants.CLOUD_Y_POSITION;
        int tilesNeeded = (int) Math.ceil((screenRight - screenLeft) / cloudScaledSize) + 2;
        float startX = (float) Math.floor((screenLeft + cloudOffset) / cloudScaledSize) * cloudScaledSize - cloudOffset;

        for (int i = 0; i < tilesNeeded; i++) {
            float tileX = startX + i * cloudScaledSize;
            if (tileX >= -cloudScaledSize && tileX < levelWorldWidth + cloudScaledSize) {
                batch.draw(backgroundClouds, tileX, cloudsY, cloudScaledSize, cloudScaledSize);
            }
        }
    }

    private void renderPlatforms() {
        for (Platform platform : clientPlatforms.values()) {
            platform.render(batch);
        }
    }

    private void renderMovingPlatforms() {
        for (MovingPlatform mp : clientMovingPlatforms.values()) {
            mp.render(batch);
        }
    }

    private void renderInteractiveObjects() {
        for (CheckpointFlag cp : clientCheckpoints.values()) {
            cp.render(batch);
        }
        for (SpringPad sp : clientSprings.values()) {
            sp.render(batch);
        }
        for (HeartPickup hp : clientHearts.values()) {
            hp.render(batch);
        }
        for (GemPickup gp : clientGems.values()) {
            gp.render(batch);
        }
    }

    private void renderCollectibles() {
        for (Collectible c : clientCollectibles.values()) {
            c.render(batch);
        }
    }

    private void renderSpikes() {
        for (Spike spike : clientSpikes.values()) {
            spike.render(batch);
        }
    }

    private void renderEnemies() {
        for (Enemy enemy : clientEnemies.values()) {
            enemy.render(batch);
        }
    }

    private void updateCollectibles(float delta) {
        Iterator<Map.Entry<Integer, Collectible>> iterator = clientCollectibles.entrySet().iterator();
        while (iterator.hasNext()) {
            Collectible collectible = iterator.next().getValue();
            collectible.update(delta);
            if (collectible.isFullyCollected()) {
                collectible.dispose();
                iterator.remove();
            }
        }
    }

    private void renderPlayers() {
        // Joueur local
        renderSinglePlayer(localPlayer, localDowned, localPlayerInvincible);

        // Joueurs distants
        for (Map.Entry<Integer, Player> entry : remotePlayers.entrySet()) {
            int pid = entry.getKey();
            Player rp = entry.getValue();
            boolean isRemoteDowned = downedPlayers.contains(pid);
            boolean isRemoteInv = invincibleRemotePlayers.contains(pid);
            renderSinglePlayer(rp, isRemoteDowned, isRemoteInv);

            if (pausedPlayers.contains(pid)) {
                renderPauseBubble(rp);
            }
        }
    }

    private void renderSinglePlayer(Player p, boolean isDowned, boolean isInvincible) {
        if (isDowned) {
            float bob = (float) Math.sin(flashTimer * 3.5f) * 4f;
            float origY = p.getPosition().y;
            p.setPosition(p.getPosition().x, origY + bob);

            // Bulle de sauvetage pastel autour du joueur KO
            if (rescueBubbleTex != null) {
                batch.setColor(1f, 0.55f, 0.72f, 0.52f);
                batch.draw(rescueBubbleTex, p.getPosition().x - 8f, p.getPosition().y - 6f, 56f, 56f);
            }
            batch.setColor(1f, 0.75f, 0.85f, 0.85f);
            p.render(batch);
            batch.setColor(1f, 1f, 1f, 1f);

            // Petit cœur clignotant au-dessus de la bulle pour appeler à l'aide
            Texture emptyHeart = assets.getHudHeartEmpty();
            if (emptyHeart != null) {
                float pulse = 16f + (float) Math.sin(flashTimer * 7f) * 2.5f;
                batch.draw(emptyHeart, p.getPosition().x + 20f - pulse / 2f, p.getPosition().y + 48f, pulse, pulse);
            }
            p.setPosition(p.getPosition().x, origY);
            return;
        }

        if (isInvincible) {
            boolean visible = ((int) (flashTimer * 12f) % 2 == 0);
            if (visible) {
                batch.setColor(0.6f, 0.88f, 1.0f, 0.85f);
                p.render(batch);
                batch.setColor(1f, 1f, 1f, 1f);
            }
        } else {
            p.render(batch);
        }
    }

    // ============================================================
    // HUD & UI (Cœurs P6 + Pièces + Niveau P5 + Bouton Pause)
    // ============================================================

    private static float roundedBoxSdf(float px, float py, float halfW, float halfH, float r) {
        float qx = Math.abs(px) - (halfW - r);
        float qy = Math.abs(py) - (halfH - r);
        float outX = Math.max(qx, 0f);
        float outY = Math.max(qy, 0f);
        float outside = (float) Math.sqrt(outX * outX + outY * outY);
        float inside = Math.min(Math.max(qx, qy), 0f);
        return outside + inside - r;
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - edge0) / (edge1 - edge0)));
        return t * t * (3f - 2f * t);
    }

    /**
     * Génère un rectangle arrondi anti-aliasé sans aucun artefact de chevauchement (Blending.None + SDF).
     */
    private Texture createRoundedRect(int w, int h, Color color) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);

        float halfW = w / 2f;
        float halfH = h / 2f;
        float r = Math.min(Math.min(halfW, halfH), 22f);

        for (int y = 0; y < h; y++) {
            float cy = (y + 0.5f) - halfH;
            for (int x = 0; x < w; x++) {
                float cx = (x + 0.5f) - halfW;
                float d = roundedBoxSdf(cx, cy, halfW - 0.5f, halfH - 0.5f, r);
                float cov = 1f - smoothstep(-0.75f, 0.75f, d);
                if (cov > 0.004f) {
                    px.drawPixel(x, y, Color.rgba8888(color.r, color.g, color.b, color.a * cov));
                } else {
                    px.drawPixel(x, y, 0);
                }
            }
        }

        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        return t;
    }

    /**
     * Génère une carte joueur Kawaii pastel avec double bordure (sticker blanc + liseré couleur),
     * dégradé vertical doux et léger reflet bonbon sur la partie supérieure.
     */
    private Texture createKawaiiCardTexture(int w, int h, float radius,
                                            Color topCol, Color botCol, Color accentBorder) {
        Pixmap px = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);

        float halfW = w / 2f;
        float halfH = h / 2f;
        float r = Math.min(radius, Math.min(halfW, halfH) - 1f);

        for (int y = 0; y < h; y++) {
            // y=0 est en haut dans un Pixmap LibGDX
            float v = y / (float) Math.max(1, h - 1);
            float cy = (y + 0.5f) - halfH;

            float gradR = topCol.r + (botCol.r - topCol.r) * v;
            float gradG = topCol.g + (botCol.g - topCol.g) * v;
            float gradB = topCol.b + (botCol.b - topCol.b) * v;

            // Léger reflet glossy sur le tiers supérieur
            if (v < 0.36f) {
                float gloss = (1f - (v / 0.36f)) * 0.10f;
                gradR = Math.min(1f, gradR + gloss);
                gradG = Math.min(1f, gradG + gloss);
                gradB = Math.min(1f, gradB + gloss);
            }

            for (int x = 0; x < w; x++) {
                float cx = (x + 0.5f) - halfW;
                float d = roundedBoxSdf(cx, cy, halfW - 0.8f, halfH - 0.8f, r);
                float outerAlpha = 1f - smoothstep(-0.8f, 0.8f, d);
                if (outerAlpha <= 0.004f) {
                    px.drawPixel(x, y, 0);
                    continue;
                }

                // Transition bordure blanche externe (3.2px) -> liseré pastel (2px) -> intérieur dégradé
                float tAccent = 1f - smoothstep(-3.8f, -2.5f, d);
                float tFill = 1f - smoothstep(-5.8f, -4.5f, d);

                float cr = 1f;
                float cg = 1f;
                float cb = 1f;

                cr = cr + (accentBorder.r - cr) * tAccent;
                cg = cg + (accentBorder.g - cg) * tAccent;
                cb = cb + (accentBorder.b - cb) * tAccent;

                cr = cr + (gradR - cr) * tFill;
                cg = cg + (gradG - cg) * tFill;
                cb = cb + (gradB - cb) * tFill;

                px.drawPixel(x, y, Color.rgba8888(cr, cg, cb, 0.96f * outerAlpha));
            }
        }

        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        return t;
    }

    private Texture createCircleTexture(int diameter, Color fill, Color ring) {
        Pixmap px = new Pixmap(diameter, diameter, Pixmap.Format.RGBA8888);
        px.setBlending(Pixmap.Blending.None);
        float c = diameter / 2f;
        float maxR = c - 0.8f;

        for (int y = 0; y < diameter; y++) {
            float dy = (y + 0.5f) - c;
            for (int x = 0; x < diameter; x++) {
                float dx = (x + 0.5f) - c;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float outerCov = 1f - smoothstep(maxR - 0.8f, maxR + 0.8f, dist);
                if (outerCov <= 0.004f) {
                    px.drawPixel(x, y, 0);
                    continue;
                }
                float innerT = 1f - smoothstep(maxR - 4.2f, maxR - 2.8f, dist);
                float cr = ring.r + (fill.r - ring.r) * innerT;
                float cg = ring.g + (fill.g - ring.g) * innerT;
                float cb = ring.b + (fill.b - ring.b) * innerT;
                float ca = (ring.a + (fill.a - ring.a) * innerT) * outerCov;
                px.drawPixel(x, y, Color.rgba8888(cr, cg, cb, ca));
            }
        }

        Texture t = new Texture(px);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        px.dispose();
        return t;
    }

    private Texture getHudCardTexture(String charType, boolean isKo) {
        String key = isKo ? "ko" : ((charType != null && !charType.isEmpty()) ? charType.toLowerCase() : "beige");
        Texture cached = hudCardsByTheme.get(key);
        if (cached != null) return cached;

        Color top, bot, border;
        switch (key) {
            case "ko":
                top = new Color(1.00f, 0.84f, 0.88f, 1f);
                bot = new Color(1.00f, 0.67f, 0.74f, 1f);
                border = new Color(0.91f, 0.36f, 0.48f, 1f);
                break;
            case "green":
                top = new Color(0.86f, 0.99f, 0.93f, 1f);
                bot = new Color(0.68f, 0.94f, 0.82f, 1f);
                border = new Color(0.38f, 0.80f, 0.63f, 1f);
                break;
            case "pink":
                top = new Color(1.00f, 0.89f, 0.94f, 1f);
                bot = new Color(1.00f, 0.75f, 0.86f, 1f);
                border = new Color(0.93f, 0.53f, 0.70f, 1f);
                break;
            case "purple":
                top = new Color(0.93f, 0.89f, 1.00f, 1f);
                bot = new Color(0.83f, 0.75f, 1.00f, 1f);
                border = new Color(0.64f, 0.53f, 0.92f, 1f);
                break;
            case "yellow":
                top = new Color(1.00f, 0.98f, 0.82f, 1f);
                bot = new Color(1.00f, 0.92f, 0.56f, 1f);
                border = new Color(0.89f, 0.75f, 0.27f, 1f);
                break;
            case "beige":
            default:
                top = new Color(1.00f, 0.96f, 0.87f, 1f);
                bot = new Color(0.98f, 0.87f, 0.68f, 1f);
                border = new Color(0.86f, 0.69f, 0.43f, 1f);
                break;
        }

        Texture card = createKawaiiCardTexture(336, 96, 26f, top, bot, border);
        hudCardsByTheme.put(key, card);
        return card;
    }

    private Texture getHudPortrait(String charType) {
        String key = (charType != null && !charType.isEmpty()) ? charType : "beige";
        Texture cached = hudPortraits.get(key);
        if (cached != null) return cached;

        String path = "Tiles/hud_player_" + key + ".png";
        if (Gdx.files.internal(path).exists()) {
            Texture t = new Texture(Gdx.files.internal(path));
            t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            hudPortraits.put(key, t);
            return t;
        }
        return null;
    }

    private void loadHudTextures() {
        getHudPortrait(localCharacterType);
        getHudCardTexture(localCharacterType, false);

        if (Gdx.files.internal("Tiles/hud_coin.png").exists()) {
            hudCoinIcon = new Texture(Gdx.files.internal("Tiles/hud_coin.png"));
            hudCoinIcon.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        }

        hudCardShadowTex = createRoundedRect(336, 96, new Color(0.14f, 0.08f, 0.24f, 0.24f));
        hudAvatarMedallionTex = createCircleTexture(66, new Color(1f, 1f, 1f, 0.82f), new Color(1f, 1f, 1f, 0.98f));
        hudCoinCapsuleTex = createKawaiiCardTexture(
            106, 34, 17f,
            new Color(0.28f, 0.19f, 0.45f, 1f),
            new Color(0.20f, 0.13f, 0.34f, 1f),
            new Color(0.45f, 0.34f, 0.68f, 1f)
        );
        hudTagPillTex = createRoundedRect(64, 22, Color.WHITE);

        Pixmap divPx = new Pixmap(4, 2, Pixmap.Format.RGBA8888);
        divPx.setColor(new Color(0.24f, 0.14f, 0.38f, 0.16f));
        divPx.fill();
        hudDividerTex = new Texture(divPx);
        divPx.dispose();

        hudTimerBg = createRoundedRect(200, 60, Color.WHITE);
        hudLevelTitlePillTex = createKawaiiCardTexture(
            344, 28, 14f,
            new Color(0.22f, 0.13f, 0.38f, 1f),
            new Color(0.16f, 0.09f, 0.29f, 1f),
            new Color(0.74f, 0.64f, 0.95f, 1f)
        );
        hudGemPillTex = createKawaiiCardTexture(
            288, 36, 18f,
            new Color(0.19f, 0.11f, 0.34f, 1f),
            new Color(0.13f, 0.08f, 0.25f, 1f),
            new Color(0.68f, 0.56f, 0.92f, 1f)
        );
        overheadNamePillTex = createRoundedRect(128, 22, new Color(0.14f, 0.08f, 0.25f, 0.78f));
        rescueBubbleTex = createCircleTexture(64, new Color(1f, 0.85f, 0.92f, 0.55f), Color.WHITE);

        hudPauseBtnBg = createRoundedRect(60, 60, Color.WHITE);
        pauseBubbleBg = createRoundedRect(44, 30, Color.WHITE);
        Pixmap barPx = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
        barPx.setColor(Color.WHITE);
        barPx.fill();
        hudPauseBar = new Texture(barPx);
        barPx.dispose();
    }

    private void renderPauseBubble(Player p) {
        if (pauseBubbleBg == null || hudPauseBar == null) return;
        float bob = (float) Math.sin(System.currentTimeMillis() / 250.0) * 2.5f;
        float bw = 44f, bh = 30f;
        float x = p.getPosition().x + 20f - bw / 2f;
        float y = p.getPosition().y + 42f + 6f + bob;

        batch.setColor(0f, 0f, 0f, 0.25f);
        batch.draw(pauseBubbleBg, x + 2, y - 2, bw, bh);
        batch.setColor(0.60f, 0.55f, 0.90f, 0.95f);
        batch.draw(pauseBubbleBg, x, y, bw, bh);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.draw(hudPauseBar, x + 14f, y + 7f, 6f, 16f);
        batch.draw(hudPauseBar, x + 24f, y + 7f, 6f, 16f);
    }

    private void renderPlayerHudCard(float x, float y, String charType, String playerName,
                                     String roleTag, int score, int hp, int maxHp, boolean isKo) {
        final float panelW = 336f, panelH = 96f;
        final float medallionSize = 66f, portraitSize = 54f;

        BitmapFont bodyFont = FontManager.getInstance().getBody();
        BitmapFont captionFont = FontManager.getInstance().getCaption();

        // 1. Ombre portée douce + Carte pastel aux couleurs du personnage
        if (hudCardShadowTex != null) {
            batch.draw(hudCardShadowTex, x + 3f, y - 5f, panelW, panelH);
        }
        Texture cardTex = getHudCardTexture(charType, isKo);
        if (cardTex != null) {
            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(cardTex, x, y, panelW, panelH);
        }

        // 2. Médaillon circulaire blanc + Portrait de l'alien à gauche
        float medX = x + 12f;
        float medY = y + (panelH - medallionSize) / 2f;
        if (hudAvatarMedallionTex != null) {
            batch.draw(hudAvatarMedallionTex, medX, medY, medallionSize, medallionSize);
        }
        Texture portrait = getHudPortrait(charType);
        if (portrait != null) {
            float pOffset = (medallionSize - portraitSize) / 2f;
            if (isKo) batch.setColor(0.85f, 0.65f, 0.72f, 0.9f);
            batch.draw(portrait, medX + pOffset, medY + pOffset, portraitSize, portraitSize);
            batch.setColor(1f, 1f, 1f, 1f);
        }

        // 3. Ligne supérieure : Pseudo complet (Fredoka-SemiBold 16pt) + Pastille rôle / statut
        float contentX = x + 88f;
        String safeName = (playerName != null && !playerName.trim().isEmpty()) ? playerName.trim() : "Explorateur";
        String badgeText = isKo ? "KO !" : roleTag;

        float pillW = 0f;
        if (badgeText != null) {
            glyphLayout.setText(captionFont, badgeText);
            pillW = Math.max(50f, glyphLayout.width + 16f);
        }

        glyphLayout.setText(captionFont, safeName);
        captionFont.setColor(isKo ? new Color(0.52f, 0.11f, 0.20f, 1f) : new Color(0.20f, 0.11f, 0.34f, 1f));
        captionFont.draw(batch, safeName, contentX, y + 79f);

        if (badgeText != null && hudTagPillTex != null) {
            Color badgeCol;
            if (isKo) {
                badgeCol = new Color(0.92f, 0.28f, 0.42f, 0.96f);
            } else if ("SOLO".equals(badgeText)) {
                badgeCol = new Color(0.32f, 0.72f, 0.62f, 0.94f);
            } else {
                badgeCol = new Color(0.53f, 0.42f, 0.88f, 0.95f);
            }

            glyphLayout.setText(captionFont, badgeText);
            float pillH = 22f;
            float pillX = x + panelW - pillW - 14f;
            float pillY = y + 61f;

            batch.setColor(badgeCol);
            batch.draw(hudTagPillTex, pillX, pillY, pillW, pillH);
            batch.setColor(1f, 1f, 1f, 1f);

            captionFont.setColor(Color.WHITE);
            captionFont.draw(batch, badgeText,
                pillX + (pillW - glyphLayout.width) / 2f,
                pillY + (pillH + glyphLayout.height) / 2f + 1f);
        }

        // Fine ligne séparatrice kawaii
        if (hudDividerTex != null) {
            batch.draw(hudDividerTex, contentX, y + 52f, panelW - 102f, 2f);
        }

        // 4. Ligne inférieure gauche : 3 Cœurs (avec pulsation douce s'il ne reste qu'1 cœur !)
        Texture heartFull = assets.getHudHeartFull();
        Texture heartEmpty = assets.getHudHeartEmpty();
        int totalHearts = Math.max(1, maxHp);
        float baseHeartSize = 27f;
        boolean lastHeartAlert = (!isKo && hp == 1);

        for (int i = 0; i < totalHearts; i++) {
            boolean filled = (i < hp && !isKo);
            Texture hTex = filled ? heartFull : heartEmpty;
            if (hTex == null) continue;

            float pulse = (filled && lastHeartAlert)
                ? (float) Math.sin(flashTimer * 8f) * 2.2f
                : 0f;
            float drawSize = baseHeartSize + pulse;
            float hx = contentX + i * (baseHeartSize + 5f) - pulse / 2f;
            float hy = y + 14f - pulse / 2f;

            if (!filled) batch.setColor(1f, 1f, 1f, 0.72f);
            batch.draw(hTex, hx, hy, drawSize, drawSize);
            batch.setColor(1f, 1f, 1f, 1f);
        }

        // 5. Ligne inférieure droite : Capsule sombre/prune dédiée aux pièces d'or
        float capW = 106f, capH = 34f;
        float capX = x + panelW - capW - 12f;
        float capY = y + 11f;
        if (hudCoinCapsuleTex != null) {
            batch.draw(hudCoinCapsuleTex, capX, capY, capW, capH);
        }
        if (hudCoinIcon != null) {
            batch.draw(hudCoinIcon, capX + 8f, capY + (capH - 22f) / 2f, 22f, 22f);
        }
        String scoreText = String.valueOf(score);
        bodyFont.setColor(1f, 0.95f, 0.56f, 1f);
        glyphLayout.setText(bodyFont, scoreText);
        float textAreaLeft = capX + 34f;
        float textAreaWidth = capW - 42f;
        float scoreX = textAreaLeft + Math.max(0f, (textAreaWidth - glyphLayout.width) / 2f);
        float scoreY = capY + (capH + glyphLayout.height) / 2f + 1f;
        bodyFont.draw(batch, scoreText, scoreX, scoreY);
    }

    private void renderUI() {
        batch.setProjectionMatrix(uiCamera.combined);
        batch.begin();

        final float W = Constants.SCREEN_WIDTH;
        final float H = Constants.SCREEN_HEIGHT;
        final float TOP = H - 10f;
        final float panelW = 336f, panelH = 96f;

        BitmapFont hudFont = FontManager.getInstance().getHUD();
        BitmapFont smallFont = FontManager.getInstance().getSmall();
        BitmapFont captionFont = FontManager.getInstance().getCaption();

        // 0. Pseudos flottants au-dessus des personnages (projetés en espace UI net)
        renderOverheadPlayerNames(captionFont);

        // 1. Carte joueur local (haut gauche)
        String localRoleTag = networkManager.isSoloMode()
            ? "SOLO"
            : (networkManager.isHost() ? "HOTE" : null);
        renderPlayerHudCard(
            15f, TOP - panelH,
            localCharacterType,
            networkManager.getLocalPlayerName(),
            localRoleTag,
            localPlayerScore, localHp, localMaxHp, localDowned
        );

        // 2. Cartes joueurs distants (haut droite)
        float remoteX = W - panelW - 15f;
        float remoteY = TOP - panelH;
        for (Integer pid : remotePlayers.keySet()) {
            String rChar = playerCharacters.getOrDefault(pid, "beige");
            int rScore = remotePlayerScores.getOrDefault(pid, 0);
            int rHp = remotePlayerHp.getOrDefault(pid, 3);
            int rMaxHp = remotePlayerMaxHp.getOrDefault(pid, 3);
            boolean rKo = downedPlayers.contains(pid);
            renderPlayerHudCard(
                remoteX, remoteY, rChar,
                resolveRemoteName(pid),
                pid == 1 ? "HOTE" : null,
                rScore, rHp, rMaxHp, rKo
            );
            remoteY -= (panelH + 10f);
        }

        // 3. Timer central
        String timerText = !timerStarted ? "--:--"
            : formatTime(Math.max(0, (int) Math.ceil(levelTimeLimit - gameTimer)));
        float timeLeft = levelTimeLimit - gameTimer;
        Color timerCol = timeLeft < 30f
            ? new Color(1f, 0.42f, 0.45f, 0.92f)
            : new Color(0.79f, 0.72f, 1f, 0.90f);

        if (hudTimerBg != null) {
            batch.setColor(0f, 0f, 0f, 0.30f);
            batch.draw(hudTimerBg, (W - 200f) / 2f + 3f, TOP - 60f - 3f, 200f, 60f);
            batch.setColor(timerCol);
            batch.draw(hudTimerBg, (W - 200f) / 2f, TOP - 60f, 200f, 60f);
            batch.setColor(1f, 1f, 1f, 1f);
        }

        hudFont.setColor(Color.WHITE);
        glyphLayout.setText(hudFont, timerText);
        hudFont.draw(batch, timerText, (W - glyphLayout.width) / 2f, TOP - 17f);

        // Nom du niveau actif dans sa pastille prune contrastée sous le timer
        if (levelDisplayName != null && !levelDisplayName.isEmpty()) {
            glyphLayout.setText(captionFont, levelDisplayName);
            float titlePillW = Math.max(260f, Math.min(370f, glyphLayout.width + 36f));
            float titlePillH = 28f;
            float titlePillX = (W - titlePillW) / 2f;
            float titlePillY = TOP - 94f;

            if (hudLevelTitlePillTex != null) {
                batch.setColor(0f, 0f, 0f, 0.22f);
                batch.draw(hudLevelTitlePillTex, titlePillX + 2f, titlePillY - 2f, titlePillW, titlePillH);
                batch.setColor(1f, 1f, 1f, 0.94f);
                batch.draw(hudLevelTitlePillTex, titlePillX, titlePillY, titlePillW, titlePillH);
                batch.setColor(1f, 1f, 1f, 1f);
            }

            captionFont.setColor(1f, 0.96f, 0.74f, 1f);
            captionFont.draw(batch, levelDisplayName,
                (W - glyphLayout.width) / 2f,
                titlePillY + (titlePillH + glyphLayout.height) / 2f + 1f);
        }

        // Capsule élargie des 3 Gemmes secrètes + Objectif Chrono 3e Étoile
        renderHudObjectivesCapsule(W, TOP, captionFont);

        // Message d'alerte KO / Sauvetage coopératif
        if (localDowned) {
            String alert = "VOUS ETES KO ! Un coequipier doit toucher votre bulle !";
            smallFont.setColor(1f, 0.55f, 0.65f, 1f);
            glyphLayout.setText(smallFont, alert);
            smallFont.draw(batch, alert, (W - glyphLayout.width) / 2f, TOP - 148f);
        } else if (!downedPlayers.isEmpty()) {
            String alert = "ALLIE KO ! Touchez sa bulle rose pour le sauver !";
            smallFont.setColor(1f, 0.92f, 0.45f, 1f);
            glyphLayout.setText(smallFont, alert);
            smallFont.draw(batch, alert, (W - glyphLayout.width) / 2f, TOP - 148f);
        }

        // 4. Bouton Pause (à droite du timer)
        if (hudPauseBtnBg != null && hudPauseBar != null) {
            com.badlogic.gdx.math.Rectangle r = hudPauseRect();
            boolean hover = !paused && r.contains(mouseInUi());
            batch.setColor(0f, 0f, 0f, 0.30f);
            batch.draw(hudPauseBtnBg, r.x + 3f, r.y - 3f, r.width, r.height);
            if (hover) batch.setColor(1f, 0.85f, 0.90f, 0.95f);
            else       batch.setColor(1f, 0.71f, 0.78f, 0.92f);
            batch.draw(hudPauseBtnBg, r.x, r.y, r.width, r.height);
            batch.setColor(1f, 1f, 1f, 1f);
            float barW = 10f, barH = 26f, gap = 8f;
            float bx = r.x + (r.width - (2f * barW + gap)) / 2f;
            float by = r.y + (r.height - barH) / 2f;
            batch.draw(hudPauseBar, bx, by, barW, barH);
            batch.draw(hudPauseBar, bx + barW + gap, by, barW, barH);
        }

        batch.end();
    }

    private void renderHudObjectivesCapsule(float screenW, float topY, BitmapFont captionFont) {
        float capW = 288f;
        float capH = 36f;
        float capX = (screenW - capW) / 2f;
        float capY = topY - 136f;

        if (hudGemPillTex != null) {
            batch.setColor(0f, 0f, 0f, 0.22f);
            batch.draw(hudGemPillTex, capX + 2f, capY - 2f, capW, capH);
            batch.setColor(1f, 1f, 1f, 0.94f);
            batch.draw(hudGemPillTex, capX, capY, capW, capH);
            batch.setColor(1f, 1f, 1f, 1f);
        }

        // 3 emplacements de gemmes secrètes à gauche
        int totalGemSlots = 3;
        float gemSize = 22f;
        float gemStartX = capX + 18f;
        float gemY = capY + (capH - gemSize) / 2f;

        for (int i = 0; i < totalGemSlots; i++) {
            Texture gTex = assets.getGemTexture(i);
            if (gTex == null) continue;
            boolean found = isGemSlotCollected(i);
            if (found) {
                batch.setColor(1f, 1f, 1f, 1f);
            } else {
                batch.setColor(0.10f, 0.07f, 0.18f, 0.48f);
            }
            batch.draw(gTex, gemStartX + i * 28f, gemY, gemSize, gemSize);
        }
        batch.setColor(1f, 1f, 1f, 1f);

        // Séparateur vertical subtil
        if (hudPauseBar != null) {
            batch.setColor(1f, 1f, 1f, 0.28f);
            batch.draw(hudPauseBar, capX + 112f, capY + 8f, 2f, capH - 16f);
            batch.setColor(1f, 1f, 1f, 1f);
        }

        // Objectif chrono 3e étoile à droite (largement contenu dans le cadre 288 px)
        Texture starTex = assets.getStarTexture();
        boolean onPace = (levelTargetTime <= 0f) || (gameTimer <= levelTargetTime);
        float rightStartX = capX + 126f;
        if (starTex != null) {
            if (onPace) batch.setColor(1f, 1f, 1f, 1f);
            else batch.setColor(0.45f, 0.42f, 0.52f, 0.65f);
            batch.draw(starTex, rightStartX, capY + (capH - 20f) / 2f, 20f, 20f);
            batch.setColor(1f, 1f, 1f, 1f);
        }

        String targetStr = formatTime(Math.max(0, (int) gameTimer)) + " / " + formatTime(Math.max(1, (int) levelTargetTime));
        captionFont.setColor(onPace ? new Color(0.68f, 1.0f, 0.80f, 1f) : new Color(0.84f, 0.78f, 0.90f, 0.90f));
        glyphLayout.setText(captionFont, targetStr);
        captionFont.draw(batch, targetStr, rightStartX + 26f, capY + (capH + glyphLayout.height) / 2f + 1f);
    }

    private boolean isGemSlotCollected(int slotIndex) {
        GemPickup direct = clientGems.get(slotIndex);
        if (direct != null) {
            return direct.isCollectedOrPopping();
        }
        return slotIndex < countCollectedGems();
    }

    private int countCollectedGems() {
        int count = 0;
        for (GemPickup gp : clientGems.values()) {
            if (gp != null && gp.isCollectedOrPopping()) {
                count++;
            }
        }
        return count;
    }

    private String resolveRemoteName(int playerId) {
        String cached = remotePlayerNames.get(playerId);
        if (cached != null && !cached.trim().isEmpty()) {
            return cached.trim();
        }
        return networkManager.getPlayerName(playerId);
    }

    private void renderOverheadPlayerNames(BitmapFont smallFont) {
        if (localPlayer != null) {
            float localOffsetY = localDowned ? 68f : 44f;
            drawSingleOverheadName(localPlayer, networkManager.getLocalPlayerName(), localOffsetY, true, smallFont);
        }
        for (Map.Entry<Integer, Player> entry : remotePlayers.entrySet()) {
            int pid = entry.getKey();
            Player rp = entry.getValue();
            if (rp == null) continue;
            float offsetY = pausedPlayers.contains(pid) ? 80f : (downedPlayers.contains(pid) ? 68f : 44f);
            drawSingleOverheadName(rp, resolveRemoteName(pid), offsetY, false, smallFont);
        }
    }

    private void drawSingleOverheadName(Player p, String name, float worldOffsetY,
                                        boolean isLocal, BitmapFont smallFont) {
        if (name == null || name.trim().isEmpty()) return;
        tmpProjectVec.set(p.getPosition().x + 20f, p.getPosition().y + worldOffsetY, 0f);
        gameCamera.project(tmpProjectVec);

        float scaleX = uiCamera.viewportWidth / (float) Math.max(1, Gdx.graphics.getWidth());
        float scaleY = uiCamera.viewportHeight / (float) Math.max(1, Gdx.graphics.getHeight());
        float uiX = tmpProjectVec.x * scaleX;
        float uiY = tmpProjectVec.y * scaleY;

        // Ne pas dessiner si hors écran ou sous les cartes HUD tout en haut
        if (uiX < -80f || uiX > uiCamera.viewportWidth + 80f || uiY < 0f || uiY > uiCamera.viewportHeight - 105f) {
            return;
        }

        glyphLayout.setText(smallFont, name);
        float pillW = glyphLayout.width + 18f;
        float pillH = 22f;
        float px = uiX - pillW / 2f;
        float py = uiY;

        if (overheadNamePillTex != null) {
            batch.setColor(1f, 1f, 1f, 1f);
            batch.draw(overheadNamePillTex, px, py, pillW, pillH);
        }

        smallFont.setColor(isLocal
            ? new Color(1.0f, 0.96f, 0.72f, 0.98f)
            : new Color(0.95f, 0.97f, 1.0f, 0.98f));
        smallFont.draw(batch, name, uiX - glyphLayout.width / 2f, py + (pillH + glyphLayout.height) / 2f + 1f);
    }

    private String formatTime(int seconds) {
        int minutes = seconds / 60;
        int secs = seconds % 60;
        return String.format("%02d:%02d", minutes, secs);
    }

    // ============================================================
    // GESTION DES JOUEURS DISTANTS & MENU PAUSE
    // ============================================================

    private void createRemotePlayer(PlayerJoinMessage message) {
        String characterType = message.characterType != null ? message.characterType : "beige";
        playerCharacters.put(message.playerId, characterType);
        if (message.playerName != null && !message.playerName.trim().isEmpty()) {
            remotePlayerNames.put(message.playerId, message.playerName.trim());
        }
        Player remotePlayer = new Player(message.startX, message.startY, characterType);
        remotePlayers.put(message.playerId, remotePlayer);
        remotePlayerScores.putIfAbsent(message.playerId, 0);
        remotePlayerHp.putIfAbsent(message.playerId, 3);
        remotePlayerMaxHp.putIfAbsent(message.playerId, 3);
    }

    private void processPendingPlayerJoin(PlayerJoinMessage message) {
        if (message.playerId == localPlayerId) return;
        if (remotePlayers.containsKey(message.playerId)) return;
        createRemotePlayer(message);
    }

    @Override
    public void onPlayerJoined(PlayerJoinMessage message) {
        Gdx.app.postRunnable(() -> {
            if (localPlayerId == -1) {
                if (message.playerId != -1) {
                    localPlayerId = message.playerId;
                    if (message.characterType != null) {
                        playerCharacters.put(message.playerId, message.characterType);
                    }
                    if (!pendingJoinMessages.isEmpty()) {
                        for (PlayerJoinMessage pendingMsg : pendingJoinMessages) {
                            processPendingPlayerJoin(pendingMsg);
                        }
                        pendingJoinMessages.clear();
                    }
                    return;
                } else {
                    pendingJoinMessages.add(message);
                    return;
                }
            }
            if (message.playerId == localPlayerId) return;
            if (remotePlayers.containsKey(message.playerId)) return;
            createRemotePlayer(message);
        });
    }

    @Override
    public void onPlayerLeft(PlayerLeaveMessage message) {
        Gdx.app.postRunnable(() -> {
            Player leaver = remotePlayers.remove(message.playerId);
            if (leaver != null) leaver.dispose();
            pausedPlayers.remove(message.playerId);
            downedPlayers.remove(message.playerId);
            invincibleRemotePlayers.remove(message.playerId);
            remotePlayerScores.remove(message.playerId);
            remotePlayerHp.remove(message.playerId);
            remotePlayerMaxHp.remove(message.playerId);
            remotePlayerNames.remove(message.playerId);
            playersWhoFinishedLevel.remove(message.playerId);
        });
    }

    @Override
    public void onPlayerPauseChanged(PlayerPauseMessage message) {
        Gdx.app.postRunnable(() -> {
            if (message.playerId == localPlayerId) return;
            if (message.paused) pausedPlayers.add(message.playerId);
            else pausedPlayers.remove(message.playerId);
        });
    }

    private void setPaused(boolean value) {
        if (paused == value) return;
        if (value && (!gameReady || transitioningToWin || transitioningToGameOver)) return;

        paused = value;
        jumpInputCaptured = false;
        networkUpdateTimer = Constants.NETWORK_UPDATE_INTERVAL;
        AudioManager.getInstance().resetWalkTimer();

        if (networkManager.isConnected()) networkManager.sendPauseState(value);

        if (pauseMenu != null) {
            if (value) pauseMenu.show();
            else pauseMenu.hide();
        }
    }

    private com.badlogic.gdx.math.Rectangle hudPauseRect() {
        final float W = Constants.SCREEN_WIDTH;
        final float TOP = Constants.SCREEN_HEIGHT - 10f;
        return new com.badlogic.gdx.math.Rectangle(W / 2f + 115f, TOP - 60f, 60f, 60f);
    }

    private com.badlogic.gdx.math.Vector2 mouseInUi() {
        float mx = Gdx.input.getX() * (Constants.SCREEN_WIDTH / (float) Gdx.graphics.getWidth());
        float my = (Gdx.graphics.getHeight() - Gdx.input.getY()) * (Constants.SCREEN_HEIGHT / (float) Gdx.graphics.getHeight());
        return new com.badlogic.gdx.math.Vector2(mx, my);
    }

    private void handlePauseInput() {
        if (paused && (transitioningToWin || transitioningToGameOver)) {
            setPaused(false);
            return;
        }

        // Si le joueur est en train d'assigner une touche ou un bouton manette dans le menu pause, ne pas fermer la pause !
        if (paused && pauseMenu != null && pauseMenu.isCapturingBinding()) {
            return;
        }

        boolean key = ControlsManager.getInstance().isActionJustPressed(Action.PAUSE);
        if (key) {
            if (paused) {
                if (pauseMenu == null || !pauseMenu.handleBack()) setPaused(false);
            } else {
                setPaused(true);
            }
            return;
        }

        if (!paused && Gdx.input.justTouched() && hudPauseRect().contains(mouseInUi())) {
            AudioManager.getInstance().playClick();
            setPaused(true);
        }
    }

    private void leaveGame() {
        if (leaving) return;
        leaving = true;
        boolean wasSolo = networkManager.isSoloMode();
        if (pauseMenu != null) pauseMenu.hide();
        networkManager.setNetworkListener(null);
        if (networkManager.isConnected() || networkManager.isHost()) networkManager.disconnect();
        game.setScreen(wasSolo ? new WorldSelectScreen(game) : new TitleScreen(game));
    }

    // ============================================================
    // CALLBACKS RÉSEAU (ÉTATS SERVEUR)
    // ============================================================

    @Override
    public void onPlayerCharacterChanged(PlayerCharacterMessage message) {
        Gdx.app.postRunnable(() -> {
            playerCharacters.put(message.playerId, message.characterType);
            if (message.playerId != localPlayerId) {
                Player rp = remotePlayers.get(message.playerId);
                if (rp != null) {
                    float x = rp.getPosition().x;
                    float y = rp.getPosition().y;
                    rp.dispose();
                    remotePlayers.put(message.playerId, new Player(x, y, message.characterType));
                }
            }
        });
    }

    @Override
    public void onGameStateReceived(GameStateMessage message) {
        Gdx.app.postRunnable(() -> {
            for (Map.Entry<Integer, GameStateMessage.PlayerData> entry : message.playerStates.entrySet()) {
                int pid = entry.getKey();
                GameStateMessage.PlayerData pd = entry.getValue();

                if (pid == localPlayerId) {
                    boolean justLanded = !wasGrounded && pd.isGrounded && !pd.isDowned;
                    localPlayer.setGrounded(pd.isGrounded);
                    localPlayer.setPosition(pd.x, pd.y);
                    localPlayer.setVelocity(pd.velocityX, pd.velocityY);
                    localHp = pd.hp;
                    localMaxHp = pd.maxHp;
                    localDowned = pd.isDowned;
                    localPlayerInvincible = pd.isInvincible;
                    localPlayerScore = pd.score;

                    if (justLanded) {
                        AudioManager.getInstance().playLand();
                        if (particleSystem != null) {
                            particleSystem.spawnLandingDust(pd.x + 20f, pd.y);
                        }
                    }
                    wasGrounded = pd.isGrounded;
                } else {
                    Player rp = remotePlayers.get(pid);
                    if (rp == null) {
                        String cType = networkManager.getPlayerCharacter(pid);
                        createRemotePlayer(new PlayerJoinMessage(pid, pd.playerName, pd.x, pd.y, cType));
                        rp = remotePlayers.get(pid);
                    }
                    if (rp != null) {
                        rp.setGrounded(pd.isGrounded);
                        rp.setPosition(pd.x, pd.y);
                        rp.setVelocity(pd.velocityX, pd.velocityY);
                    }
                    remotePlayerHp.put(pid, pd.hp);
                    remotePlayerMaxHp.put(pid, pd.maxHp);
                    remotePlayerScores.put(pid, pd.score);
                    if (pd.playerName != null && !pd.playerName.trim().isEmpty()) {
                        remotePlayerNames.put(pid, pd.playerName.trim());
                    }
                    if (pd.isDowned) downedPlayers.add(pid);
                    else downedPlayers.remove(pid);
                    if (pd.isInvincible) invincibleRemotePlayers.add(pid);
                    else invincibleRemotePlayers.remove(pid);
                }
            }
        });
    }

    @Override
    public void onPlatformStateReceived(PlatformStateMessage message) {
        Gdx.app.postRunnable(() -> {
            for (Platform p : clientPlatforms.values()) p.dispose();
            clientPlatforms.clear();

            for (int i = 0; i < message.platforms.size(); i++) {
                PlatformStateMessage.PlatformData pd = message.platforms.get(i);
                Platform platform = new Platform(pd.x, pd.y, pd.width, pd.height, pd.type, biomeTheme);
                clientPlatforms.put(i, platform);
            }
            decorationsDirty = true;
            gameReady = true;
        });
    }

    @Override
    public void onMovingPlatformStateReceived(MovingPlatformStateMessage message) {
        Gdx.app.postRunnable(() -> {
            for (MovingPlatformStateMessage.MovingPlatformData mpd : message.platforms) {
                MovingPlatform mp = clientMovingPlatforms.get(mpd.id);
                if (mp == null) {
                    mp = new MovingPlatform(mpd.id, mpd.x, mpd.y, mpd.width, mpd.height, biomeTheme);
                    clientMovingPlatforms.put(mpd.id, mp);
                } else {
                    mp.applyServerState(mpd.x, mpd.y, mpd.velocityX, mpd.velocityY);
                }
            }
        });
    }

    @Override
    public void onCollectibleStateReceived(CollectibleStateMessage message) {
        Gdx.app.postRunnable(() -> {
            for (CollectibleStateMessage.CollectibleData cd : message.collectibles) {
                Collectible collectible = clientCollectibles.get(cd.collectibleId);
                if (collectible == null && !cd.collected) {
                    collectible = new Collectible(cd.x, cd.y);
                    clientCollectibles.put(cd.collectibleId, collectible);
                }
                if (collectible != null && cd.collected) {
                    if (!collectible.isFullyCollected() && !collectible.isCollecting()) {
                        collectible.collect();
                        if (particleSystem != null) {
                            particleSystem.spawnCoinSparkles(cd.x + 24f, cd.y + 24f);
                        }
                        if (cd.collectedByPlayerId == localPlayerId) {
                            AudioManager.getInstance().playCoin();
                        }
                    }
                }
            }
        });
    }

    @Override
    public void onSpikeStateReceived(SpikeStateMessage message) {
        Gdx.app.postRunnable(() -> {
            for (Spike s : clientSpikes.values()) s.dispose();
            clientSpikes.clear();
            for (int i = 0; i < message.spikes.size(); i++) {
                SpikeStateMessage.SpikeData sd = message.spikes.get(i);
                clientSpikes.put(i, new Spike(sd.x, sd.y));
            }
            decorationsDirty = true;
        });
    }

    @Override
    public void onEnemyStateReceived(EnemyStateMessage message) {
        Gdx.app.postRunnable(() -> {
            for (EnemyStateMessage.EnemyData ed : message.enemies) {
                Enemy enemy = clientEnemies.get(ed.enemyId);
                if (enemy == null) {
                    if (ed.alive) {
                        enemy = new Enemy(ed.enemyId, ed.type, ed.x, ed.y);
                        enemy.applyServerState(ed.x, ed.y, ed.velocityX, true);
                        clientEnemies.put(ed.enemyId, enemy);
                    }
                } else {
                    boolean wasAlive = enemy.isAlive();
                    enemy.applyServerState(ed.x, ed.y, ed.velocityX, ed.alive);
                    if (wasAlive && !ed.alive) {
                        AudioManager.getInstance().playEnemyHit();
                        if (particleSystem != null) {
                            particleSystem.spawnSlimePop(ed.x + 16f, ed.y + 12f);
                        }
                    }
                }
            }
        });
    }

    @Override
    public void onLevelObjectsStateReceived(LevelObjectsStateMessage message) {
        Gdx.app.postRunnable(() -> {
            // Ressorts
            for (LevelObjectsStateMessage.SpringData sd : message.springs) {
                SpringPad sp = clientSprings.get(sd.id);
                if (sp == null) {
                    sp = new SpringPad(sd.id, sd.x, sd.y);
                    sp.syncTriggerCount(sd.triggerCount);
                    clientSprings.put(sd.id, sp);
                    decorationsDirty = true;
                } else if (sp.syncTriggerCount(sd.triggerCount)) {
                    AudioManager.getInstance().playJump();
                    if (particleSystem != null) {
                        particleSystem.spawnSpringBurst(sd.x + 16f, sd.y);
                    }
                }
            }

            // Checkpoints intermédiaires
            for (LevelObjectsStateMessage.CheckpointData cpd : message.checkpoints) {
                CheckpointFlag cp = clientCheckpoints.get(cpd.id);
                if (cp == null) {
                    cp = new CheckpointFlag(cpd.id, cpd.x, cpd.y);
                    cp.setActivated(cpd.activated);
                    clientCheckpoints.put(cpd.id, cp);
                    decorationsDirty = true;
                } else if (cp.setActivated(cpd.activated)) {
                    AudioManager.getInstance().playCheckpoint();
                    if (particleSystem != null) {
                        particleSystem.spawnGemSparkles(cpd.x + 18f, cpd.y + 28f, 0);
                    }
                }
            }

            // Cœurs ramassables
            for (LevelObjectsStateMessage.HeartData hd : message.hearts) {
                HeartPickup hp = clientHearts.get(hd.id);
                if (hp == null && !hd.collected) {
                    clientHearts.put(hd.id, new HeartPickup(hd.id, hd.x, hd.y));
                } else if (hp != null && hp.markCollected(hd.collected)) {
                    AudioManager.getInstance().playCoin();
                    if (particleSystem != null) {
                        particleSystem.spawnHeartSparkles(hd.x + 14f, hd.y + 14f);
                    }
                }
            }

            // Gemmes secrètes (3 par niveau)
            if (message.gems != null) {
                for (LevelObjectsStateMessage.GemData gd : message.gems) {
                    GemPickup gp = clientGems.get(gd.id);
                    if (gp == null) {
                        gp = new GemPickup(gd.id, gd.x, gd.y);
                        if (gd.collected) {
                            gp.markCollected(true);
                        }
                        clientGems.put(gd.id, gp);
                    } else if (gp.markCollected(gd.collected)) {
                        AudioManager.getInstance().playCheckpoint();
                        if (particleSystem != null) {
                            particleSystem.spawnGemSparkles(gd.x + 15f, gd.y + 15f, gd.id);
                        }
                    }
                }
            }
        });
    }

    @Override
    public void onPlayerRespawned(PlayerRespawnMessage message) {
        Gdx.app.postRunnable(() -> {
            if (message.playerId == localPlayerId) {
                localHp = message.remainingHp;
                localDowned = message.downed;
                localPlayerInvincible = message.invincible;
                if (message.teleport) {
                    localPlayer.setPosition(message.spawnX, message.spawnY);
                    localPlayer.setVelocity(0f, 0f);
                    localPlayer.setGrounded(false);
                }
                if (message.revived) {
                    AudioManager.getInstance().playCheckpoint();
                    if (particleSystem != null) {
                        particleSystem.spawnHeartSparkles(localPlayer.getPosition().x + 20f, localPlayer.getPosition().y + 20f);
                    }
                } else {
                    AudioManager.getInstance().playFall();
                }
            } else {
                remotePlayerHp.put(message.playerId, message.remainingHp);
                if (message.downed) downedPlayers.add(message.playerId);
                else downedPlayers.remove(message.playerId);

                Player rp = remotePlayers.get(message.playerId);
                if (rp != null && message.teleport) {
                    rp.setPosition(message.spawnX, message.spawnY);
                    rp.setVelocity(0f, 0f);
                    rp.setGrounded(false);
                }
                if (message.revived) {
                    AudioManager.getInstance().playCheckpoint();
                }
            }
        });
    }

    @Override
    public void onFinishFlagStateReceived(FinishFlagStateMessage message) {
        Gdx.app.postRunnable(() -> {
            if (finishFlag == null) {
                finishFlag = new FinishFlag(message.flagX, message.flagY);
                decorationsDirty = true;
            } else {
                finishFlag.getPosition().set(message.flagX, message.flagY);
                finishFlag.getBounds().setPosition(message.flagX, message.flagY);
                decorationsDirty = true;
            }

            if (message.playersWhoFinished != null
                    && !playersWhoFinishedLevel.containsAll(message.playersWhoFinished)) {
                AudioManager.getInstance().playCheckpoint();
            }

            playersWhoFinishedLevel = new HashSet<>(message.playersWhoFinished);
            allPlayersFinished = message.allPlayersFinished;

            if (allPlayersFinished && !transitioningToWin && !transitioningToGameOver) {
                transitioningToWin = true;
                final int gemsFound = countCollectedGems();
                final int totalGems = Math.max(3, clientGems.size());
                final float finalElapsed = gameTimer > 0.01f ? gameTimer : networkManager.getServerGameTimer();
                final Map<Integer, Integer> scoresCopy = new HashMap<>(remotePlayerScores);
                final Map<Integer, String> namesCopy = new HashMap<>(remotePlayerNames);
                new Thread(() -> {
                    try {
                        Thread.sleep(900);
                        Gdx.app.postRunnable(() -> game.setScreen(
                            new LevelWinScreen(game, localPlayerScore, scoresCopy, namesCopy, gemsFound, totalGems, finalElapsed)
                        ));
                    } catch (InterruptedException ignored) {}
                }).start();
            }
        });
    }

    @Override
    public void onGameOverReceived(GameOverMessage message) {
        Gdx.app.postRunnable(() -> {
            if (transitioningToGameOver || transitioningToWin) return;
            transitioningToGameOver = true;
            final String reason = message.reason;
            final float elapsed = message.elapsedTime;
            final Map<Integer, Integer> scoresCopy = new HashMap<>(remotePlayerScores);
            final Map<Integer, String> namesCopy = new HashMap<>(remotePlayerNames);

            new Thread(() -> {
                try {
                    Thread.sleep(600);
                    Gdx.app.postRunnable(() -> game.setScreen(
                        new GameOverScreen(game, localPlayerScore, scoresCopy, namesCopy, elapsed, reason)
                    ));
                } catch (InterruptedException ignored) {}
            }).start();
        });
    }

    @Override
    public void onGameTimerReceived(GameTimerMessage message) {
        Gdx.app.postRunnable(() -> {
            gameTimer = message.currentTime;
            levelTimeLimit = message.timeLimit;
            timerStarted = message.timerStarted;
        });
    }

    @Override
    public void onGameStartReceived() {
        Gdx.app.postRunnable(() -> {
            // Relance / passage au niveau suivant initié par l'hôte
            game.setScreen(new GameScreen(game, networkManager, localCharacterType));
        });
    }

    @Override public void onConnectedToServer() {}

    @Override
    public void onDisconnectedFromServer() {
        Gdx.app.postRunnable(() -> {
            if (leaving) return;
            leaving = true;
            game.setScreen(new TitleScreen(game));
        });
    }

    @Override
    public void onConnectionFailed(String reason) {
        Gdx.app.postRunnable(() -> game.setScreen(new LobbyScreen(game)));
    }

    @Override public void onLobbyStateReceived(LobbyStateMessage message) {}
    @Override public void onPlayerReadyStateReceived(LobbyStateMessage message) {}

    @Override
    public void resize(int width, int height) {
        Constants.SCREEN_WIDTH = width;
        Constants.SCREEN_HEIGHT = height;
        uiCamera.setToOrtho(false, width, height);
        if (pauseMenu != null) pauseMenu.resize(width, height);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(null);
        loadHudTextures();
        AudioManager.getInstance().playGameMusic();
        pauseMenu = new PauseMenu(new PauseMenu.Callbacks() {
            @Override public void onResume() { setPaused(false); }
            @Override public void onQuitConfirmed() { leaveGame(); }
        }, networkManager.isHost());
        pauseMenu.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override public void pause() {}
    @Override public void resume() {}
    @Override public void hide() {}

    @Override
    public void dispose() {
        for (Texture t : hudPortraits.values()) {
            if (t != null) t.dispose();
        }
        hudPortraits.clear();
        for (Texture t : hudCardsByTheme.values()) {
            if (t != null) t.dispose();
        }
        hudCardsByTheme.clear();
        if (hudCoinIcon != null) hudCoinIcon.dispose();
        if (hudCardShadowTex != null) hudCardShadowTex.dispose();
        if (hudAvatarMedallionTex != null) hudAvatarMedallionTex.dispose();
        if (hudCoinCapsuleTex != null) hudCoinCapsuleTex.dispose();
        if (hudTagPillTex != null) hudTagPillTex.dispose();
        if (hudDividerTex != null) hudDividerTex.dispose();
        if (hudTimerBg != null) hudTimerBg.dispose();
        if (hudLevelTitlePillTex != null) hudLevelTitlePillTex.dispose();
        if (hudGemPillTex != null) hudGemPillTex.dispose();
        if (overheadNamePillTex != null) overheadNamePillTex.dispose();
        if (rescueBubbleTex != null) rescueBubbleTex.dispose();
        if (hudPauseBtnBg != null) hudPauseBtnBg.dispose();
        if (hudPauseBar != null) hudPauseBar.dispose();
        if (pauseBubbleBg != null) pauseBubbleBg.dispose();
        if (pauseMenu != null) { pauseMenu.dispose(); pauseMenu = null; }
        if (particleSystem != null) { particleSystem.dispose(); particleSystem = null; }
        decorationLayer.clear();
        if (batch != null) { batch.dispose(); batch = null; }

        if (localPlayer != null) { localPlayer.dispose(); localPlayer = null; }
        for (Player rp : remotePlayers.values()) if (rp != null) rp.dispose();
        remotePlayers.clear();

        for (Platform p : clientPlatforms.values()) p.dispose();
        clientPlatforms.clear();
        for (MovingPlatform mp : clientMovingPlatforms.values()) mp.dispose();
        clientMovingPlatforms.clear();
        for (Collectible c : clientCollectibles.values()) c.dispose();
        clientCollectibles.clear();
        for (Spike s : clientSpikes.values()) s.dispose();
        clientSpikes.clear();
        for (Enemy e : clientEnemies.values()) e.dispose();
        clientEnemies.clear();
        for (SpringPad sp : clientSprings.values()) sp.dispose();
        clientSprings.clear();
        for (CheckpointFlag cp : clientCheckpoints.values()) cp.dispose();
        clientCheckpoints.clear();
        for (HeartPickup hp : clientHearts.values()) hp.dispose();
        clientHearts.clear();
        for (GemPickup gp : clientGems.values()) gp.dispose();
        clientGems.clear();

        if (finishFlag != null) { finishFlag.dispose(); finishFlag = null; }

        transitioningToWin = false;
        transitioningToGameOver = false;
    }
}
