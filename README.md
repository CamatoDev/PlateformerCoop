# Kawaii Verse

> Jeu de plateforme 2D multijoueur coopératif en réseau local (LAN) — Développé en Java avec LibGDX & KryoNet.  
> Un univers coloré, compétitif et kawaii propulsé par la vision **Vortex Makers Studio** (*Life is Code*).

---

## 📌 Informations Générales

| Champ | Valeur |
|---|---|
| **Nom officiel** | Kawaii Verse |
| **Version actuelle** | v2.0.0 (Mise à jour Majeure : Audio, UI & Pause) |
| **Genre** | Platformer 2D Coopératif & Compétitif (LAN) |
| **Studio** | Vortex Makers Studio (Marco Tomba) |
| **Langage** | Java 17 |
| **Framework** | LibGDX 1.14.0 (FreeType font generation) |
| **Moteur Réseau** | KryoNet 2.22 (Architecture Server-Authoritative) |
| **Joueurs** | 2 joueurs et plus (réseau local / LAN) |
| **Résolution Virtuelle** | 1080 × 720 (FitViewport réactif) |
| **Plateforme cible** | Windows (exécutable autonome avec JRE embarqué) |

---

## 🌟 Présentation du Projet

**Kawaii Verse** est une expérience de plateforme 2D multijoueur où coordination, réflexes et esprit tactique se rencontrent. Deux explorateurs s'affrontent et coopèrent sur le même réseau local pour récolter un maximum de pièces, esquiver les obstacles mortels et atteindre l'arche d'arrivée avant la fin du temps imparti.

Conçu selon la philosophie **Life is Code**, ce projet explore et maîtrise :
- La simulation physique déterministe côté serveur (gravité, sauts, vélocité, friction).
- La synchronisation temps réel en réseau hybride **TCP/UDP** avec réconciliation de positions.
- Une typographie nette vectorielle (FreeType) et une interface kawaii pastel soignée.
- Une ambiance sonore dynamique à double partition (Menus vs Niveau) avec effets sonores spatialisés et jingles 8-bit.
- Un système de pause non bloquant adapté aux contraintes du multijoueur en temps réel.

---

## 🎮 Nouveautés de la Version 2.0.0 (Mise à jour Majeure)

### 🎵 1. Système Audio Complet (`AudioManager`)
- **Double bande sonore immersive :**
  - Menu & Lobby : *"Pixel Dash"* (boucle douce et rythmée, persistante entre les écrans).
  - En jeu : *"Rainbow Sprint"* (rythme survitaminé dès l'entrée dans le niveau).
- **Plus de 10 bruitages dédiés :**
  - **Interface :** Rollover/hover dynamique au survol des boutons, clics nets, son de sélection de héros (`switch`).
  - **Gameplay :** Saut léger, tintement de carillon pour les pièces, bruits de pas cadencés au sol (cooldown optimisé), atterrissage lourd, chute/dégâts.
  - **Événements :** Ding de checkpoint au passage du drapeau, jingle de victoire triomphant 8-bit, jingle de défaite mélancolique, pré-intégration des impacts ennemis.
- **Persistance des préférences :** Sauvegarde automatique des volumes musique et effets dans les paramètres système.

### ⏸️ 2. Menu Pause Multijoueur In-Game (`PauseMenu`)
- **Accès rapide :** Touche `Échap`, touche `P` ou bouton cliquable dédié `||` directement dans le HUD.
- **Temps réel préservé :** En multijoueur, le jeu continue pour les autres concurrents. La pause bloque instantanément les contrôles du joueur local tout en le laissant vulnérable aux dangers du niveau.
- **Indicateur visuel synchronisé :** Une bulle animée violette "En pause" flotte au-dessus du joueur sur les écrans de tous les autres participants (`PlayerPauseMessage`).
- **Options en direct :** Ajustement des volumes musique/SFX en temps réel, bascule plein écran, rappel des commandes.
- **Déconnexion sécurisée :** Confirmation pour quitter avec avertissement spécifique si l'hôte quitte (fermeture de session) ou si un client quitte (maintien de la partie pour les joueurs restants avec recalcul automatique des conditions de victoire).

### 🎨 3. Refonte Visuelle & Typographie Vectorielle
- **Intégration FreeType (`FontManager`) :** Remplacement des anciennes polices bitmap pixelisées par la police arrondie **Fredoka One**, rendue avec contours et ombres douces à plusieurs résolutions.
- **Écran Titre :** Logo multicolore signature, boutons pastel aux coins arrondis et effets de survol interactifs.
- **Lobby Screen optimisé :** Sélecteur visuel pour les 5 personnages aliens (Beige, Green, Pink, Purple, Yellow), indicateurs d'état "Prêt / En attente", mémorisation automatique de l'IP du serveur.
- **HUD haute fidélité :** Panneau de score personnalisé avec portrait du héros, affichage en temps réel des scores rivaux, timer d'alerte coloré.
- **Écrans de Fin (Podium) :** Affichage hiérarchique avec couleurs olympiques (Or, Argent, Bronze, Blanc) et retour fluide sans conflit réseau.

### 📐 4. Précision Gameplay
- **Hitbox Spikes recalibrée :** Réduction des marges injustes pour une précision de saut irréprochable.
- **Déconnexion dynamique :** Retrait automatique d'un joueur déconnecté du compteur d'objectifs de fin de niveau.

---

## 🕹️ Contrôles du Jeu

| Touche | Action |
|---|---|
| **← / →** ou **A / D** | Déplacement latéral |
| **Espace** / **↑** / **W** | Saut |
| **Échap** ou **P** | Menu de pause |
| **Clic souris** | Interaction avec l'UI & Bouton pause HUD |

---

## 🌐 Architecture Réseau & Messages (12)

Le jeu repose sur un modèle **Server-Authoritative** opéré via **KryoNet** : l'hôte exécute la physique et valide les collisions à 30 Hz, puis diffuse l'état du monde à 20 Hz.

| Message | Utilisation |
|---|---|
| `PlayerJoinMessage` | Connexion et initialisation d'un participant |
| `PlayerLeaveMessage` | Déconnexion propre d'un joueur |
| `PlayerInputMessage` | Envoi haute fréquence des commandes client (UDP) |
| `GameStateMessage` | Diffusion des positions et vélocités autoritaires (UDP) |
| `PlatformStateMessage` | Géométrie et disposition des plateformes |
| `CollectibleStateMessage` | État des pièces (collectées / disponibles) |
| `SpikeStateMessage` | Emplacement des zones de pièges |
| `PlayerRespawnMessage` | Téléportation après dégât avec période d'invincibilité |
| `GameTimerMessage` | Synchronisation de l'horloge de niveau |
| `FinishFlagStateMessage` | Détection et validation des franchissements du drapeau |
| `GameStartMessage` | Déclenchement coordonné du lancement du niveau |
| `PlayerPauseMessage` | **(Nouveau)** Diffusion de l'état de pause du joueur |

---

## 👾 Personnages Jouables

Cinq héros extraterrestres aux palettes distinctes :
- 🟡 **Beige Alien**
- 🟢 **Green Alien**
- 🌸 **Pink Alien**
- 🟣 **Purple Alien**
- ⚡ **Yellow Alien**

Chaque personnage possède ses propres frames d'animation (Idle, Walk, Jump, Fall, Run) issues du pack pixel-art de [Kenney](https://kenney.nl/) (Licence CC0).

---

## 📁 Structure du Code Source

```
core/
├── entities/
│   ├── Player.java             # Entité locale et distante avec animations
│   ├── Platform.java           # Plateformes statiques du monde
│   ├── Collectible.java        # Pièces animées
│   ├── Spike.java              # Pièges mortels avec hitbox ajustée
│   └── FinishFlag.java         # Arche d'arrivée animée
├── systems/
│   └── PhysicsSystem.java      # Système physique AABB et collisions
├── core/
│   ├── PlateformerGame.java    # Point d'entrée principal LibGDX
│   ├── TitleScreen.java        # Menu d'accueil et navigation
│   ├── SettingsScreen.java     # Paramètres audio et affichage
│   ├── LobbyScreen.java        # Salle d'attente LAN et choix de perso
│   ├── GameScreen.java         # Boucle de jeu, HUD et gestion réseau
│   ├── PauseMenu.java          # Menu pause superposé en temps réel
│   ├── LevelWinScreen.java     # Écran de victoire et podium
│   └── GameOverScreen.java     # Écran de fin de temps et scores
├── network/
│   ├── NetworkManager.java     # Singleton serveur/client KryoNet
│   ├── ServerPlayer.java       # Modèle joueur physique côté serveur
│   ├── listeners/              # Interface NetworkListener
│   └── messages/               # 12 messages réseau sérialisés Kryo
└── utils/
    ├── AudioManager.java       # Gestionnaire audio, musiques & SFX persistants
    ├── FontManager.java        # Moteur FreeType (Fredoka One multi-tailles)
    ├── AssetManager.java       # Chargement des textures et atlases
    └── Constants.java          # Constantes d'équilibrage et de résolution
```

---

## 🚀 Compilation & Lancement

### Prérequis
- **JDK 17** (recommandé : Eclipse Temurin 17)
- **IntelliJ IDEA** ou ligne de commande Gradle

### Lancement en mode développement
```bash
./gradlew lwjgl3:run
```

### Génération de l'exécutable Windows autonome (.exe)
```bash
./gradlew packageWindowsExe
```
L'exécutable autonome est produit dans `lwjgl3/build/windows-package/KawaiiVerseCoop/`. Il intègre son propre runtime Java et ne nécessite aucune installation préalable sur la machine cible.

---

## 🌌 À Propos de Vortex Makers Studio

Projet conçu et développé par **Marco Tomba** dans le cadre du studio indépendant **Vortex Makers**.  
Retrouvez les coulisses, devlogs et autres créations sur nos canaux officiels :

- 🌍 **Itch.io :** [vortex-makers.itch.io](https://vortex-makers.itch.io/)
- 📢 **Telegram :** [t.me/+fWeCodWQ42k2N2Vk](https://t.me/+fWeCodWQ42k2N2Vk)
- 💬 **Discord :** [discord.gg/vffYxk8h](https://discord.gg/vffYxk8h)
- 🎥 **YouTube :** [@Vortex_Makers](http://www.youtube.com/@Vortex_Makers)
- 💻 **GitHub :** [CamatoDev](https://github.com/CamatoDev)

> *Life is Code. Enter the Vortex.* 🚀