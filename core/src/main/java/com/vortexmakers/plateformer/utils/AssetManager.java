package com.vortexmakers.plateformer.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Disposable;
import com.vortexmakers.plateformer.levels.BiomeTheme;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ASSETMANAGER - Gère le chargement et l'accès centralisé à toutes les ressources graphiques.
 */
public class AssetManager implements Disposable {

    public static class BiomeTiles {
        public Texture groundTopLeft;
        public Texture groundTopMid;
        public Texture groundTopRight;
        public Texture groundCenter;
        public Texture groundSingle;
        public Texture floatLeft;
        public Texture floatMid;
        public Texture floatRight;
        public Texture cloudLeft;
        public Texture cloudMid;
        public Texture cloudRight;
        public Texture backgroundLayer;
    }

    public static class EnemyTextures {
        public Texture rest;
        public Texture walkA;
        public Texture walkB;
        public Texture flat;
    }

    private static AssetManager instance;

    private final List<Texture> ownedTextures = new ArrayList<>();
    private Map<String, PlayerTextures> characterTextures;
    private Map<BiomeTheme, BiomeTiles> biomeTilesMap;
    private Map<String, EnemyTextures> enemyTexturesMap;

    // Plateformes génériques (compatibilité)
    private Texture platformBlock;
    private Texture platformTerrain;
    private Texture blockPlank;

    // Collectibles & Objets
    private Texture coinTexture;
    private Texture keyTexture;
    private Texture starTexture;
    private Texture[] gemTextures;
    private Texture heartPickupTexture;
    private Texture springIdleTexture;
    private Texture springOutTexture;

    // Pièges
    private Texture spikeTexture;

    // Drapeaux (Fin & Checkpoints)
    private Texture flagGreenA;
    private Texture flagGreenB;
    private Texture flagOff;
    private Texture flagBlueA;
    private Texture flagBlueB;

    // HUD Vies
    private Texture hudHeartFull;
    private Texture hudHeartHalf;
    private Texture hudHeartEmpty;

    // Backgrounds communs
    private Texture backgroundSky;
    private Texture backgroundHills;
    private Texture backgroundClouds;
    private Texture backgroundTrees;

    // Décorations visuelles non-collidantes (Phase B)
    private Texture decorSignRight;
    private Texture decorSignExit;
    private Texture decorBush;
    private Texture decorGrass;
    private Texture decorRock;
    private Texture decorCactus;
    private Texture decorSnow;
    private Texture decorMushroom;

    private boolean assetsLoaded = false;

    private AssetManager() {}

    public static AssetManager getInstance() {
        if (instance == null) {
            instance = new AssetManager();
        }
        return instance;
    }

    private Texture loadNearest(String path) {
        Texture tex = new Texture(Gdx.files.internal(path));
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        ownedTextures.add(tex);
        return tex;
    }

    public void loadAssets() {
        if (assetsLoaded) return;
        try {
            ownedTextures.clear();

            // 1. Personnages (128x128)
            characterTextures = new HashMap<>();
            characterTextures.put("beige", loadCharacterTextures("character_beige"));
            characterTextures.put("green", loadCharacterTextures("character_green"));
            characterTextures.put("pink", loadCharacterTextures("character_pink"));
            characterTextures.put("purple", loadCharacterTextures("character_purple"));
            characterTextures.put("yellow", loadCharacterTextures("character_yellow"));

            // 2. Tuiles multi-biomes (3-slices sol, plateformes flottantes, nuages mobiles, décor)
            biomeTilesMap = new EnumMap<>(BiomeTheme.class);
            for (BiomeTheme theme : BiomeTheme.values()) {
                biomeTilesMap.put(theme, loadBiomeTiles(theme));
            }

            // Compatibilité plateformes de base
            platformBlock = loadNearest("Tiles/block_empty.png");
            platformTerrain = biomeTilesMap.get(BiomeTheme.GRASS).groundTopMid;
            blockPlank = loadNearest("Tiles/block_planks.png");

            // 3. Ennemis (Slimes normaux et à piques)
            enemyTexturesMap = new HashMap<>();
            enemyTexturesMap.put("slime_normal", loadEnemyTextures("slime_normal"));
            enemyTexturesMap.put("slime_spike", loadEnemyTextures("slime_spike"));

            // 4. Drapeaux (Fin + Checkpoints intermédiaires)
            flagGreenA = loadNearest("Tiles/Double/flag_red_a.png");
            flagGreenB = loadNearest("Tiles/Double/flag_red_b.png");
            flagOff = loadNearest("Tiles/flag_off.png");
            flagBlueA = loadNearest("Tiles/flag_blue_a.png");
            flagBlueB = loadNearest("Tiles/flag_blue_b.png");

            // 5. Collectibles & Objets interactifs
            coinTexture = loadNearest("Tiles/coin_gold.png");
            keyTexture = loadNearest("Tiles/key_yellow.png");
            starTexture = loadNearest("Tiles/star.png");
            gemTextures = new Texture[]{
                loadNearest("Tiles/gem_blue.png"),
                loadNearest("Tiles/gem_green.png"),
                loadNearest("Tiles/gem_red.png"),
                loadNearest("Tiles/gem_yellow.png")
            };
            heartPickupTexture = loadNearest("Tiles/heart.png");
            springIdleTexture = loadNearest("Tiles/spring.png");
            springOutTexture = loadNearest("Tiles/spring_out.png");

            // 6. HUD Vies
            hudHeartFull = loadNearest("Tiles/hud_heart.png");
            hudHeartHalf = loadNearest("Tiles/hud_heart_half.png");
            hudHeartEmpty = loadNearest("Tiles/hud_heart_empty.png");

            // 7. Pièges
            spikeTexture = loadNearest("Tiles/spikes.png");

            // 8. Backgrounds
            backgroundSky = loadNearest("Backgrounds/background_solid_sky.png");
            backgroundHills = loadNearest("Backgrounds/background_color_hills.png");
            backgroundClouds = loadNearest("Backgrounds/background_clouds.png");
            backgroundTrees = loadNearest("Backgrounds/background_color_trees.png");

            // 9. Décorations visuelles légères sans collision (Phase B)
            decorSignRight = loadNearest("Tiles/sign_right.png");
            decorSignExit  = loadNearest("Tiles/sign_exit.png");
            decorBush      = loadNearest("Tiles/bush.png");
            decorGrass     = loadNearest("Tiles/grass.png");
            decorRock      = loadNearest("Tiles/rock.png");
            decorCactus    = loadNearest("Tiles/cactus.png");
            decorSnow      = loadNearest("Tiles/snow.png");
            decorMushroom  = loadNearest("Tiles/mushroom_red.png");

            assetsLoaded = true;
            System.out.println("Assets chargés avec succès (" + ownedTextures.size() + " textures) !");
        } catch (Exception e) {
            System.err.println("Erreur lors du chargement des assets: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private BiomeTiles loadBiomeTiles(BiomeTheme theme) {
        String p = "Tiles/terrain_" + theme.tilePrefix + "_";
        BiomeTiles bt = new BiomeTiles();
        bt.groundTopLeft = loadNearest(p + "block_top_left.png");
        bt.groundTopMid = loadNearest(p + "block_top.png");
        bt.groundTopRight = loadNearest(p + "block_top_right.png");
        bt.groundCenter = loadNearest(p + "block_center.png");
        bt.groundSingle = loadNearest(p + "block.png");
        bt.floatLeft = loadNearest(p + "horizontal_left.png");
        bt.floatMid = loadNearest(p + "horizontal_middle.png");
        bt.floatRight = loadNearest(p + "horizontal_right.png");
        bt.cloudLeft = loadNearest(p + "cloud_left.png");
        bt.cloudMid = loadNearest(p + "cloud_middle.png");
        bt.cloudRight = loadNearest(p + "cloud_right.png");
        bt.backgroundLayer = loadNearest(theme.backgroundPath);
        return bt;
    }

    private EnemyTextures loadEnemyTextures(String prefix) {
        String base = "Enemies/Default/" + prefix + "_";
        EnemyTextures et = new EnemyTextures();
        et.rest = loadNearest(base + "rest.png");
        et.walkA = loadNearest(base + "walk_a.png");
        et.walkB = loadNearest(base + "walk_b.png");
        et.flat = loadNearest(base + "flat.png");
        return et;
    }

    private PlayerTextures loadCharacterTextures(String characterName) {
        Texture idle = new Texture(Gdx.files.internal("Characters/" + characterName + "_idle.png"));
        Texture jump = new Texture(Gdx.files.internal("Characters/" + characterName + "_jump.png"));
        Texture walkA = new Texture(Gdx.files.internal("Characters/" + characterName + "_walk_a.png"));
        Texture walkB = new Texture(Gdx.files.internal("Characters/" + characterName + "_walk_b.png"));
        Texture hit = new Texture(Gdx.files.internal("Characters/" + characterName + "_hit.png"));

        idle.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        jump.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        walkA.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        walkB.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        hit.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);

        return new PlayerTextures(idle, jump, walkA, walkB, hit);
    }

    public PlayerTextures getCharacterTextures(String characterType) {
        checkAssetsLoaded();
        PlayerTextures textures = characterTextures.get(characterType);
        if (textures == null) {
            return characterTextures.get("beige");
        }
        return textures;
    }

    public boolean hasCharacter(String characterType) {
        return characterTextures != null && characterTextures.containsKey(characterType);
    }

    public String[] getAvailableCharacters() {
        return new String[]{"beige", "green", "pink", "purple", "yellow"};
    }

    public BiomeTiles getBiomeTiles(BiomeTheme theme) {
        checkAssetsLoaded();
        BiomeTiles bt = biomeTilesMap.get(theme != null ? theme : BiomeTheme.GRASS);
        return bt != null ? bt : biomeTilesMap.get(BiomeTheme.GRASS);
    }

    public EnemyTextures getEnemyTextures(String enemyType) {
        checkAssetsLoaded();
        EnemyTextures et = enemyTexturesMap.get(enemyType);
        return et != null ? et : enemyTexturesMap.get("slime_normal");
    }

    public Texture getPlatformBlock() { checkAssetsLoaded(); return platformBlock; }
    public Texture getPlatformTerrain() { checkAssetsLoaded(); return platformTerrain; }
    public Texture getBlockPlank() { checkAssetsLoaded(); return blockPlank; }
    public Texture getCoinTexture() { checkAssetsLoaded(); return coinTexture; }
    public Texture getStarTexture() { checkAssetsLoaded(); return starTexture; }
    public Texture getGemTexture(int index) {
        checkAssetsLoaded();
        if (gemTextures == null || gemTextures.length == 0) return coinTexture;
        int safeIdx = Math.abs(index) % gemTextures.length;
        return gemTextures[safeIdx];
    }
    public Texture getSpikeTexture() { checkAssetsLoaded(); return spikeTexture; }
    public Texture getKeyTexture() { checkAssetsLoaded(); return keyTexture; }
    public Texture getHeartPickupTexture() { checkAssetsLoaded(); return heartPickupTexture; }
    public Texture getSpringIdleTexture() { checkAssetsLoaded(); return springIdleTexture; }
    public Texture getSpringOutTexture() { checkAssetsLoaded(); return springOutTexture; }
    public Texture getFlagGreenA() { checkAssetsLoaded(); return flagGreenA; }
    public Texture getFlagGreenB() { checkAssetsLoaded(); return flagGreenB; }
    public Texture getFlagOff() { checkAssetsLoaded(); return flagOff; }
    public Texture getFlagBlueA() { checkAssetsLoaded(); return flagBlueA; }
    public Texture getFlagBlueB() { checkAssetsLoaded(); return flagBlueB; }
    public Texture getHudHeartFull() { checkAssetsLoaded(); return hudHeartFull; }
    public Texture getHudHeartHalf() { checkAssetsLoaded(); return hudHeartHalf; }
    public Texture getHudHeartEmpty() { checkAssetsLoaded(); return hudHeartEmpty; }
    public Texture getBackgroundSky() { checkAssetsLoaded(); return backgroundSky; }
    public Texture getBackgroundHills() { checkAssetsLoaded(); return backgroundHills; }
    public Texture getBackgroundClouds() { checkAssetsLoaded(); return backgroundClouds; }
    public Texture getBackgroundTrees() { checkAssetsLoaded(); return backgroundTrees; }

    public Texture getDecorSignRight() { checkAssetsLoaded(); return decorSignRight; }
    public Texture getDecorSignExit()  { checkAssetsLoaded(); return decorSignExit; }
    public Texture getDecorBush()      { checkAssetsLoaded(); return decorBush; }
    public Texture getDecorGrass()     { checkAssetsLoaded(); return decorGrass; }
    public Texture getDecorRock()      { checkAssetsLoaded(); return decorRock; }
    public Texture getDecorCactus()    { checkAssetsLoaded(); return decorCactus; }
    public Texture getDecorSnow()      { checkAssetsLoaded(); return decorSnow; }
    public Texture getDecorMushroom()  { checkAssetsLoaded(); return decorMushroom; }

    private void checkAssetsLoaded() {
        if (!assetsLoaded) {
            throw new IllegalStateException("Assets non chargés ! Appeler loadAssets() d'abord.");
        }
    }

    @Override
    public void dispose() {
        if (characterTextures != null) {
            for (PlayerTextures textures : characterTextures.values()) {
                if (textures != null) textures.dispose();
            }
            characterTextures.clear();
        }
        for (Texture t : ownedTextures) {
            if (t != null) t.dispose();
        }
        ownedTextures.clear();
        if (biomeTilesMap != null) biomeTilesMap.clear();
        if (enemyTexturesMap != null) enemyTexturesMap.clear();
        assetsLoaded = false;
        System.out.println("Assets libérés de la mémoire");
    }

    public boolean areAssetsLoaded() {
        return assetsLoaded;
    }
}
