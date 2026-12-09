# M8 — Contrats et réputation des trois Ordres Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Livrer §11 en entier : Contrats journaliers et hebdomadaires tirés par joueur et par Ordre selon l'Acte, générateur aux cibles validées (listes noires, mots interdits, obtenabilité en point fixe, mobs/biomes/structures trouvables, dimensions autorisées) mis en cache au démarrage, reroll, réinitialisation à heure fixe, réputation à paliers, titres, cosmétiques, Tableau des Contrats, Plaque d'Ordre, classements et point d'extension « Contrats de la Cité ».

**Architecture:** Paquet `fr.eriniumgroup.skyzer.contracts` : un **cœur pur** (`contracts.gen`, testé en JUnit sur un jeu d'essai extrait de `.pourclaude/dumpcontent/`) qui calcule les pools à partir d'un `ContentSnapshot` ; un **collecteur** serveur qui fabrique ce snapshot depuis les registres, le `RecipeManager`, les JSON bruts de loot et de recettes, les échanges de villageois et la génération du monde ; le résolveur tourne hors du thread serveur et publie les pools atomiquement. Les Contrats tirés vivent dans une `SavedData` par joueur ; réputation par `ReputationService` (M0a), titres et cosmétiques dans `contracts.profile`.

**Tech Stack:** Forge 47.4.20 (MC 1.20.1, officiel), Java 17, DFU `Codec`, `SavedData`, `java.time` (fuseau du serveur), MCEF via M0b, JUnit 5 + GameTests.

**Spec:** `CAHIER_DES_CHARGES.md` §11 (11.1 à 11.4), §14 quater (Tableau des Contrats, Plaque d'Ordre), §15, §16, §17, §18 n° 27-28 ; contrat `docs/ARCHITECTURE.md` §3.3-§3.6, §3.10, §3.11, §3.12, §3.13, §3.16.

**Dépendances :** M0a (config, registres, réseau, `Guard`, persistance, `Perms`, `Texts`, `ReputationService`, `ReputationChangedEvent`, `SkyzerOrder`, `ActProvider`, `ProtectedBlock`/`OwnedBlockEntity`/`Ownership`), M0b (écrans MCEF), M2 (`EconomyService.destroy`, `TxType.FEE`, `Money.format`, `Reward`/`RewardTypes`/`RewardGranter`), M7 (`ActProvider.setSource` branché, `BookTabs.register`, `client.toast.SkyzerToast`). Vérification du critère 28 : M4 (article réservé du Comptoir). Placement au spawn des blocs `tableau_contrats` et `plaque_ordre` : M12bis (repères), `Leaderboards.register` : M12bis (§3.16).

**Critères §18 :** 27, 28 (et 58 pour « chaque Plaque d'Ordre affiche la réputation »).

## Global Constraints

- **3 contrats par jour et 3 par semaine et par joueur : un par Ordre (Sève, Engrenage, Étoiles)** ; tirés pour chaque joueur selon l'Acte atteint dans les Chroniques (§11.1).
- **Reroll : 1 gratuit par jour, puis payant (prix croissant, configurable)** (§11.1) ; valeurs par défaut décidées : 3 + 3 contrats, 1 reroll gratuit / jour (§15).
- Types : **récolte / livraison**, **chasse** (pool de boss séparé), **exploration** (biome, dimension, structure) (§11.1).
- Récompenses : Éclats, XP, réputation, objets d'un **pool configuré par le serveur** ; montants **réglés par la config** (barème par Ordre, type d'objectif et difficulté), jamais par une valeur économique calculée [décidé : moteur seul] (§11.1, §11.2).
- Réinitialisation quotidienne et hebdomadaire à une heure configurable, **fuseau du serveur** (§11.1).
- Générateur : calcul **au démarrage et à `/skz contracts rebuild`**, en cache, tirage instantané (§11.2, §17).
- Mots interdits par défaut : `creative`, `debug`, `admin`, `command`, `barrier`, `structure_void`, `spawn_egg`, `infinite`, `test`, `dummy` (liste configurable) (§11.2).
- Ne pas annuler `ServerChatEvent` (chat signé) ; titres par Erinium ou par extension d'Erinium, pas de Mixin de son format (§11.4).
- Argent en `long` de centimes ; frais de reroll détruits (`EconomyService.destroy`, `TxType.FEE`) ; aucun prix ni solde venant du client (§5.5).
- Ids de registre `tableau_contrats` et `plaque_ordre` repris tels quels (ARCHITECTURE §1).
- Tout texte visible par clé `en_us` + `fr_fr` ; écrans MCEF ; JSON invalide signalé sans écrasement ; faux joueurs exclus de toute progression (§14 bis, §15, §16).
- Équilibrage [décidé : moteur seul] : fichiers de config **d'exemple** ; les remplir est le travail de Killian (§0.2 bis).
- Interrupteur `contracts.enabled` (§15) : à `false`, système inerte sans rien effacer (effet exact : tâche 2).
- Lancement de Minecraft uniquement par le verrou de `docs/LANCER.md`.
- **Git** : dépôt public `origin` (`https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : chaque étape « Commit » est suivie de `git push origin master` (commit puis push après chaque tâche vérifiée).
- **Contrat M0a/M0b à jour (2026-12-09)** : sous-commandes ajoutées à `core.command.SkzRoot.literal()` dans notre propre `RegisterCommandsEvent` (jamais de racine `skz` à nous), nœuds `skyzer_beyond.command.skz.contracts.<sous>` par `Perms.command("skz.contracts.<sous>", false)` ; fichiers d'exemple sous `src/main/resources/defaults/skyzer_beyond/<chemin>` **et** une ligne par fichier dans `defaults/skyzer_beyond/index.txt` (copie par `DataDir.installDefaults()`, jamais d'écrasement ; un fichier supprimé est recopié au démarrage suivant) ; écrans déclarés par `WebScreens.declare(String id, String... i18nPrefixes)` dans `ContractsSetup` avec les préfixes de clés que leur page reçoit (tâche 18 ; `WebResourcesTest` de M0b vérifie la couverture) ; état complet à l'ouverture, différences ensuite par `WebNet.patch(ServerPlayer, String, JsonObject)` (RFC 7386) ; actions acceptées seulement pour l'écran ouvert par ce joueur (`WebSessions.current(p)`, position par `WebSessions.pos(p)`) ; objets et textes dans les états par `WebJson.item` / `WebJson.text` ; `SaveOnStop` ne force pas l'écriture : `ContractsData` et `ProfileData` restent cohérentes à tout instant ; « connexion » = `sceau.SceauAuthenticatedEvent` (M1), jamais `PlayerLoggedInEvent`.

## Review Focus

1. **Pool vide** (petit monde, config stricte, Acte sans cible) : le slot affiche « aucun contrat disponible pour cet Ordre », aucun plantage, le rapport le signale. Test : `emptyPoolGivesEmptySlotNotCrash` (tâche 10).
2. **Ramassage répété du même objet** (jeter puis reprendre, ou mourir puis reprendre ses objets) ne fait pas progresser une récolte. Test : `tossedOrDeathDropsDoNotCountAsHarvest` (tâche 11).
3. **Frontière de période et changement d'heure** : un serveur arrêté pendant la réinitialisation, ou le passage à l'heure d'été, ne donne ni deux tirages ni aucun. Tests : `dstGapShiftsResetForward`, `downtimeAcrossBoundaryDrawsOnce` (tâches 9, 11).
4. **Reroll abusif** : reroll d'un contrat terminé refusé ; solde insuffisant = rien ne change ; prix remis au premier palier au jour suivant. Test : `rerollRules` (tâche 12).
5. **Titre piégé** : un titre de config contenant `§` ou un balisage HTML n'injecte ni code de couleur dans le chat ni script dans une page. Test : `titleStripsSectionSign` (tâche 14) + page en `textContent` (tâche 18).

## Écarts au contrat (ARCHITECTURE.md) — à signaler

- **Paliers de réputation** : fournis par M0a (`core.progress.ReputationTiers.set(SkyzerOrder, long[])`, `thresholds(SkyzerOrder)`, `static int tierOf(long value, long[] thresholds)` = **nombre** de seuils ≤ valeur ; `ReputationService.tier(UUID, SkyzerOrder)`). M8 n'ajoute rien au paquet `core` : au chargement de `reputation.json`, il passe à `ReputationTiers.set` les `min` des paliers **au-delà du premier** (palier 0 = `inconnu`, min 0 implicite) — exemple `{500, 2000}` → `allie` = 1, `gardien` = 2.
- **Nouveaux types de récompense** : `reputation`, `title` (contrat) **et `cosmetic`** (ajout, nécessaire au §12.1 « titre / cosmétique » de M9 et aux paliers §11.3).
- **Nouveaux services partagés** (ajouts) : `contracts.profile.TitleService` (`unlock`, `activeTitle`), `contracts.profile.CosmeticService` (`unlock`, `frameOf(UUID) → Optional<String>` : classe CSS du cadre de profil, à utiliser par tout écran qui montre un avatar : trade M6, Panthéon M12bis) ; `contracts.ContractService.summary(UUID) → ContractSummary` pour le F3 (M10).
- **F3 (`contracts_active`)** : vérifié dans le plan M10 (tâche 11 et décision 2) : **M10 enregistre lui-même** le fournisseur `DebugSummaryProviders.register("contracts_active", p -> ContractService.get(server).summary(p.getUUID()).active())` ; M8 n'enregistre rien et ne nomme pas `debug.*`. Signature consommée, figée par ce plan (tâche 11) : `ContractService.get(MinecraftServer).summary(UUID player) → record ContractSummary(int active, int completedToday, int completedWeek)`, **lecture seule** (ne déclenche aucun tirage, ne marque pas la `SavedData` sale), thread serveur, coût O(contrats du joueur).
- **Avatar en page et cadre de profil** (tâche 15) : M0b fournit la route `mod://skyzer_beyond/avatar/<uuid 32 hex>.png` (`WebPages.Route.Avatar(UUID)`, `WebPages.avatarUrl(UUID)`, `AvatarResourceHandler`), le point d'injection `client.web.WebAvatars.setProvider(Function<UUID, byte[]>)`, `kit/avatar.js` (`Kit.renderAvatar({uuid, frame, name}, size)`, liste autorisée `Kit.AVATAR_FRAMES`, qui ne contient que `"none"` dans M0b) et `kit/frames.css` (`.avatar-frame`, `img.avatar`). **M8 n'en crée rien** : il fournit les données (`AvatarJson.of`), le rendu de la tête (`AvatarIcons.png`, branché par `WebAvatars.setProvider`) et ajoute ses trois cadres d'Ordre **à la fois** dans `frames.css` et dans `Kit.AVATAR_FRAMES` (`WebResourcesTest.avatarSansInjection` de M0b exige la correspondance). Consommateurs : `plaque_ordre` et `contracts` (M8), l'écran de trade de **M6**, le **Panthéon de M12bis**.
- **Rareté dans la difficulté (§11.2)** : `ItemInfo` porte la rareté (`Item.getRarity`) et l'obtenabilité distingue les objets « loot seulement » ; tous deux relèvent la difficulté et la quantité (tâches 4, 6, 7).
- **Point d'extension M17** : `contracts.category.ContractCategory` + `ContractCategories.register(ContractCategory)` (tâche 17) — à reprendre tel quel par le plan M17 pour « Contrats de la Cité ».
- **Bloc `plaque_ordre`** : propriété de blockstate `order` (`seve|engrenage|etoiles`) + `facing` horizontal. M12bis doit poser la bonne valeur d'après la note de `reperes.json` (« Plaque de l'Ordre (seve) »…).
- **Bloc réservé au staff** : les deux blocs surchargent `ProtectedBlock.staffOnly()` → `true` (démontage réservé au staff, M0a E9). La **pose** aussi est réservée au staff par ce même point d'extension : `ProtectedBlock.getStateForPlacement` (M0a) rend `null` si `staffOnly()` et le poseur n'est pas staff (`Perms.isStaff`), ou est absent / `FakePlayer`. Mécanisme **unique** pour tous les blocs « staff seulement » (Comptoir M4, blocs du spawn M12bis, M8, Autel M9, `arena_core` M15) : aucun `BlockItem` de pose spécial, aucun nœud de pose propre.
- **Lien avec le Comptoir (M4)** pour lister les « articles réservés » sur la Plaque : si le catalogue de M4 expose une requête des articles par Ordre et palier, l'afficher ; sinon la Plaque n'affiche que titres et cosmétiques et l'écart est noté dans `tasks/todo.md`. Le critère 28 lui-même se vérifie au Comptoir (M4).
- **Fichiers de données** : en plus de `config/skyzer_beyond/contracts/` (§15), ce plan crée `config/skyzer_beyond/titles/titles.json` et `config/skyzer_beyond/cosmetics/cosmetics.json` (titres et cosmétiques sont partagés par M7, M8, M9, M17), tous livrés en exemples par `DataDir.installDefaults()` (M0a).

## Décisions prises par ce plan

| Sujet | Décision | Raison |
|---|---|---|
| Titres et Erinium (§11.4) | **Pas d'extension d'Erinium.** Le titre s'ajoute par nos écouteurs `PlayerEvent.NameFormat` et `PlayerEvent.TabListNameFormat` en priorité `EventPriority.LOW`, qui préfixent `[Titre] ` au nom **déjà formé** par Erinium (`ChatTabHandler`, priorité `NORMAL`, lu dans `D:\Mods Minecraft\erinium_rank_renewed\src\main\java\fr\eriniumgroup\chat\ChatTabHandler.java`) | Composition d'événements Forge, ni Mixin ni annulation de `ServerChatEvent` ; Erinium reste intact (pas de version mineure à publier) |
| Récolte vs livraison | `HARVEST` = objets **obtenus** après le tirage (ramassage, craft, cuisson), non retirés ; `DELIVERY` = objets **remis** par le bouton « Livrer » (retirés) | §11.1 « obtenir ou apporter » |
| Objets comptés en récolte | Ramassage ignoré si l'entité-objet a été jetée par un joueur (`ItemTossEvent`) ou lâchée à la mort d'un joueur (`LivingDropsEvent`) : marque `skyzer_beyond:no_harvest` dans `getPersistentData()` | Empêche la boucle jeter/reprendre |
| Objets livrables | même id, non endommagés, non enchantés (NBT ignoré sinon) | Comme le rachat du Comptoir (§7.2) |
| Affinité Ordre → cibles | Récolte/livraison : objets des mods listés pour l'Ordre (`order_mods`) + `minecraft` ; liste vide = tous ; chasse et exploration : pool commun ; poids de type par Ordre (Sève : récolte 40 / livraison 30 / chasse 15 / exploration 15 ; Engrenage : livraison 45 / récolte 35 / chasse 10 / exploration 10 ; Étoiles : exploration 45 / chasse 30 / récolte 15 / livraison 10) | Le lore donne magie / industrie / exploration |
| Acte d'une cible | namespace → Acte (`mod_acts`, défaut `default_act` = 1) ; dimension → Acte (`dimension_acts`) pour l'exploration ; une cible n'est tirée que si son Acte ≤ Acte du joueur | §11.2 « table mod → Acte configurable » |
| Difficulté | profondeur **effective** = profondeur de recette (point fixe) + bonus de rareté ; 0-1 = `easy`, 2-3 = `medium`, ≥ 4 = `hard` ; bonus = max(rareté de l'objet : `uncommon` +1, `rare` +2, `epic` +4 ; « loot seulement » (aucune recette, aucun bloc naturel, aucun mob, aucun échange : seulement des tables de coffre, pêche, archéologie, gameplay) +4), surchargeables dans `difficulty.json` ; chasse : `easy` (hostile commun), `hard` (boss) ; exploration : `easy` (Overworld), `medium` (autre dimension ou structure) | §11.2 « profondeur de recette / rareté » |
| Quantités par défaut | récolte/livraison quotidien par profondeur **effective** 0:32, 1:16, 2:8, 3:4, ≥4:2 (un objet rare ou « loot seulement » est donc demandé en petite quantité) ; hebdomadaire ×4 ; chasse 10 / 30 ; boss 1 ; surcharges par objet et par mod | Valeurs d'exemple (moteur seul) |
| Boss | pool séparé (`#forge:bosses` + `boss_extra`), seulement en hebdomadaire, chance `boss_weekly_chance` 0,25 | §11.1 « pool de boss séparé » |
| Reroll | 1 gratuit / jour / joueur, puis prix `500, 1000, 2000, 4000` centimes (le dernier se répète), compteur remis à zéro à la réinitialisation quotidienne ; un contrat terminé ne se reroll pas | §11.1 |
| Réinitialisation | `reset_time = "06:00"`, `weekly_reset_day = "MONDAY"`, fuseau `ZoneId.systemDefault()` (surcharge `timezone`) ; contrats tirés paresseusement au premier accès après la frontière | Personne n'est connecté à 6 h en général ; aucun travail à heure fixe |
| Fin d'un contrat | récompenses données automatiquement à l'achèvement (`RewardGranter`, Relais postal si inventaire plein) | Pas d'étape de réclamation à oublier |
| Recettes à ingrédients cachés (Mekanism) | si `Recipe.getIngredients()` est vide, lecture du JSON brut `data/<ns>/recipes/…` : objets `{"item"}`/`{"tag"}` hors des clés de sortie ; tag connu d'objets = ingrédient ; tag de fluide ou inconnu = entrée non-objet ignorée, sauf sous une clé contenant `item` (inconnu = recette cassée) | Mekanism (`itemInput.ingredient.tag`, `chemicalInput.tag`) lu dans `Mekanism-1.20.1-10.4.16.80.jar` |
| Blocs « naturels » | blocs nommés dans les features configurées des biomes des dimensions autorisées et dans leurs `NoiseGeneratorSettings` (encodés en JSON par leurs codecs, clés `Name`), + `natural_block_tags` / `natural_blocks` de la config | Une table de loot de bloc ne compte que si le bloc existe dans le monde ou s'obtient |
| Échanges de villageois | `VillagerTrades.TRADES` et `WANDERING_TRADER_TRADES` lus après `ServerAboutToStartEvent` (Forge y a déjà appliqué ses événements : `VillagerTradingManager.loadTrades`, source lue) ; chaque `ItemListing.getOffer` appelé 8 fois avec un villageois non ajouté au monde, exceptions ignorées | §11.2 « échange de villageois » |

---

## Arborescence des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/contracts/
  ContractsSetup.java  ContractsConfig.java  ContractsContent.java  ContractsNetwork.java
  ContractsCommands.java  ContractsPermissions.java
  gen/   (pur, sans Minecraft sauf ResourceLocation) ContentSnapshot, RecipeEntry, InputSpec, LootSource,
         LootKind, WorldInfo, FilterConfig, Exclusion, ExclusionReason, ContractFilter, RawRecipeScanner,
         ObtainabilitySolver, FindabilitySolver, DifficultyConfig, DifficultyScale, PoolBuilder, ContractPools,
         PoolTarget, PoolReport
  collect/ ContentSnapshotCollector, WorldgenBlockScanner, TradeScanner, ContractPoolCache
  model/ ContractPeriod, ContractType, TargetKind, Difficulty, Contract, ContractDraft, ContractSummary
  draw/ ResetClock, RerollPricing, RewardScale, RewardPools, ContractDrawer, DrawRequest
  ContractsData.java  ContractService.java  tracking/ContractEvents.java  tracking/ExploreTicker.java
  reputation/ TierMath, ReputationConfig, ReputationUnlocks   (paliers : core.progress.ReputationTiers de M0a)
  reward/ ReputationReward, TitleReward, CosmeticReward
  profile/ ProfileData, TitleService, TitleDefinition, CosmeticService, CosmeticDefinition, NameFormatEvents,
           CosmeticTicker
  category/ ContractCategory, ContractCategories, DrawContext, OrdersCategory
  board/ ContractLeaderboards
  block/ TableauContratsBlock, TableauContratsBlockEntity, PlaqueOrdreBlock, PlaqueOrdreBlockEntity,
  web/ ContractsScreen, PlaqueScreen
  client/ → src/main/java/fr/eriniumgroup/skyzer/client/contracts/ ContractsClientPackets, ContractsClientSetup ; client/profile/ AvatarIcons
  gametest/contracts/ ContractsGameTests, GeneratorGameTests
src/main/resources/
  defaults/skyzer_beyond/contracts/{filters.json, difficulty.json, rewards.json, reputation.json,
    reward_pools/seve.json, reward_pools/engrenage.json, reward_pools/etoiles.json}
  defaults/skyzer_beyond/titles/titles.json  defaults/skyzer_beyond/cosmetics/cosmetics.json
  defaults/skyzer_beyond/index.txt   (M0a ; 9 lignes ajoutées : contracts/filters.json, …, titles/titles.json, cosmetics/cosmetics.json)
  assets/skyzer_beyond/html/contracts/{index.html,contracts.css,contracts.js}
  assets/skyzer_beyond/html/plaque_ordre/{index.html,plaque.css,plaque.js}
  assets/skyzer_beyond/html/kit/frames.css
  assets/skyzer_beyond/{blockstates,models/block,models/item,textures/block}/tableau_contrats*, plaque_ordre*
  data/skyzer_beyond/loot_tables/blocks/{tableau_contrats,plaque_ordre}.json
src/test/java/fr/eriniumgroup/skyzer/contracts/ FilterConfigTest, ContractFilterTest, RawRecipeScannerTest,
  ObtainabilitySolverTest, FindabilitySolverTest, DifficultyScaleTest, PoolBuilderTest, ResetClockTest,
  RerollPricingTest, ContractDrawerTest, RewardScaleTest, TierMathTest, ContractCategoriesTest,
  FixtureLoader
src/test/resources/contracts/fixture/{items.json,item_tags.json,fluid_tags.json,recipes.json,loot.json,
  world.json,filters.json, raw_recipes/mekanism/metallurgic_infusing/enriched_iron.json}
```

---

### Task 1: Visuels du Tableau des Contrats et de la Plaque d'Ordre (validation bloquante)

**Files:**
- Create (après validation) : `assets/skyzer_beyond/models/block/tableau_contrats.json`, `textures/block/tableau_contrats.png`, `models/block/plaque_ordre_{seve,engrenage,etoiles}.json`, `textures/block/plaque_ordre_{seve,engrenage,etoiles}.png`, `models/item/*.json`

- [ ] **Step 1: Produire avec Blockbench** (skills `blockbench-mcp`, `blockbench-minecraft-java`, `blockbench-texturing`), modèles de bloc Java 1.20.1 à la DA :
  - `tableau_contrats` : panneau mural 16×16×2 en pierre skyzéenne sombre, cadre doré `#c9850a`, trois parchemins épinglés aux couleurs des Ordres (Sève `#1D9E75`, Engrenage `#fb923c`, Étoiles `#a855f7`), hexagone central ; orientable (`facing`).
  - `plaque_ordre` : plaque de pierre inclinée au pied d'un obélisque, emblème hexagonal double incrusté de la couleur de l'Ordre ; 3 variantes de texture (`order`).
  - Si le serveur MCP Blockbench ne répond pas : le dire à Killian et attendre.
- [ ] **Step 2: Fournir l'aperçu à Killian** (captures Blockbench des 4 modèles sous deux angles) — **ÉTAPE BLOQUANTE : aucun asset intégré sans sa validation écrite** ; retouches → étape 1. Les tâches 2 à 17 peuvent avancer avec des modèles provisoires (cube texturé `minecraft:block/chiseled_stone_bricks`).
- [ ] **Step 3: Intégrer** les fichiers validés (blockstates écrits à la tâche 18).
- [ ] **Step 4: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `git commit -m "Contrats : modèles validés du Tableau des Contrats et de la Plaque d'Ordre"`

---

### Task 2: Configuration et fichiers de données

**Files:**
- Create: `contracts/ContractsConfig.java`, `contracts/gen/FilterConfig.java`, `contracts/gen/DifficultyConfig.java`, `contracts/draw/RewardScale.java`, `contracts/draw/RewardPools.java`, `contracts/reputation/ReputationConfig.java`, `contracts/profile/TitleDefinition.java`, `contracts/profile/CosmeticDefinition.java`, fichiers `defaults/skyzer_beyond/…` listés
- Modify: `src/main/resources/defaults/skyzer_beyond/index.txt` (une ligne par fichier d'exemple)
- Test: `src/test/java/fr/eriniumgroup/skyzer/contracts/FilterConfigTest.java` ; GameTest `disabledContractsAreInert` (`gametest/contracts/ContractsGameTests.java`)

**Interfaces:**
- Consumes: `SkyzerServerConfig` (ajouter `ContractsConfig.define(b)`), `DataDir.of("contracts")`, `DataDir.of("titles")`, `DataDir.of("cosmetics")`, `JsonFiles.read`, `LocalizedText` (M7, `chronicles.model`) — si un type équivalent existe dans `core.text`, l'utiliser.
- Produces:
  - `ContractsConfig` (section `contracts`) : `enabled` true ; `reset_time` `"06:00"` (validé `HH:mm`) ; `weekly_reset_day` `"MONDAY"` ; `timezone` `""` (vide = fuseau du serveur) ; `free_rerolls_per_day` 1 (0..10) ; `reroll_prices` `"500,1000,2000,4000"` (centimes) ; `daily_per_order` 1 (0..3) ; `weekly_per_order` 1 (0..3) ; `boss_weekly_chance` 0.25 (0..1) ; `explore_check_interval_ticks` 20 ; `cosmetic_interval_ticks` 10 (5..100) ; `static boolean enabled()` lu à chaque appel.
  - **Effet de `enabled = false`** (système inerte, **aucune donnée effacée** : `ContractsData`, `ProfileData`, réputation intactes) :
    - **pas de tirage** : `ContractService.contractsOf(p)` rend la liste enregistrée **sans** tirer ni remplacer (aucune période consommée : à la réactivation, le tirage paresseux reprend normalement) ; `ContractPoolCache.rebuild` n'est pas lancé au démarrage (`pools()` = `EMPTY`) ;
    - aucune progression (`ContractEvents`, `ExploreTicker`, `addProgress`, `deliver` sortent d'emblée) ; `reroll` rend `UNKNOWN` sans débit ; aucun rappel à la connexion, aucun toast ;
    - **Plaque d'Ordre et Tableau des Contrats inertes** : clic droit → message `skyzer_beyond.contracts.disabled` (« Les Contrats sont désactivés sur ce serveur. » / « Contracts are disabled on this server. »), aucun écran ; onglet `contracts` du livre : l'ouvreur répond le même message ; toute action `contracts` / `plaque_ordre` refusée ;
    - `/skz contracts report|rebuild` répondent le même message ;
    - `summary(uuid)` rend `(0, 0, 0)` (le F3 de M10 affiche 0) ; titres et cosmétiques **déjà débloqués restent actifs** (affichage, particules) : ils relèvent du profil, pas du tirage.
    Garde unique : `ContractsConfig.enabled()` en tête de chaque point d'entrée.
  - `record FilterConfig(Set<String> blacklistItems, Set<String> blacklistBlocks, Set<String> blacklistEntities, Set<String> blacklistBiomes, Set<String> blacklistStructures, Set<String> blacklistMods, Set<String> blacklistTags, List<Pattern> blacklistRegex, List<String> forbiddenWords, Set<String> allowedDimensions, Map<String, Integer> modActs, int defaultAct, Map<String, Integer> dimensionActs, Map<SkyzerOrder, Set<String>> orderMods, Set<String> naturalBlocks, Set<String> naturalBlockTags, Set<String> spawnerEntities, Map<String, List<String>> bossSummons, Set<String> bossExtra, Map<String, String> bossDimensions, Set<String> extraFindableEntities)` ; `Codec<FilterConfig> CODEC` ; regex compilées au décodage (regex invalide = erreur de décodage, fichier conservé).
  - `filters.json` par défaut : `forbidden_words` = les 10 mots de §11.2 ; `allowed_dimensions` = `minecraft:overworld`, `minecraft:the_nether`, `minecraft:the_end` ; `mod_acts` = `minecraft` 1, `botania` 1, `mysticalagriculture` 1, `create` 2, `mekanism` 2, `immersiveengineering` 2, `ae2` 2, `ad_astra` 3, `skyzer_beyond` 3 ; `dimension_acts` = `minecraft:the_nether` 2, `minecraft:the_end` 3 ; `order_mods` = seve [`botania`, `mysticalagriculture`, `apotheosis`, `ars_nouveau`], engrenage [`create`, `mekanism`, `immersiveengineering`, `ae2`], etoiles [`ad_astra`] ; `natural_block_tags` = [`minecraft:base_stone_overworld`, `minecraft:base_stone_nether`, `minecraft:dirt`, `minecraft:sand`, `minecraft:logs`, `minecraft:leaves`, `minecraft:flowers`, `forge:ores`] ; `spawner_entities` = [`minecraft:cave_spider`, `minecraft:silverfish`, `minecraft:blaze`] ; `boss_summons` = {`minecraft:wither`: [`minecraft:wither_skeleton_skull`, `minecraft:soul_sand`]} ; `boss_extra` = [`minecraft:ender_dragon`] ; `boss_dimensions` = {`minecraft:ender_dragon`: `minecraft:the_end`} (un boss qui n'apparaît ni par biome ni par structure est trouvable si sa dimension est autorisée).
  - `record DifficultyConfig(Map<Integer, Integer> dailyByDepth, int weeklyMultiplier, int huntDaily, int huntWeekly, Map<String, Integer> itemOverrides, Map<String, Double> modMultipliers, Map<String, Integer> rarityDepthBonus, int lootOnlyDepthBonus)` — `difficulty.json` : `{0:32,1:16,2:8,3:4,4:2}`, 4, 10, 30, `rarity_depth_bonus` `{"common":0,"uncommon":1,"rare":2,"epic":4}`, `loot_only_depth_bonus` 4 (bonus 0..8).
  - `RewardScale` : `rewards.json` = `{ "<order>": { "<type>": { "easy|medium|hard": {"eclats": <centimes>, "xp": <points>, "reputation": <n>} } }, "weekly_multiplier": 3, "pool_rolls": {"daily": 0, "weekly": 1} }` ; exemple identique pour les 3 Ordres et 4 types : easy 1000/20/10, medium 2000/40/20, hard 4000/80/40 ; `Entry lookup(SkyzerOrder, ContractType, Difficulty, ContractPeriod)` (multiplicateur hebdomadaire appliqué).
  - `RewardPools` : `reward_pools/<order>.json` = `{"entries":[{"weight": n, "rewards":[Reward…]}]}` (exemple : `minecraft:experience_bottle ×4` poids 1) ; `List<Reward> roll(SkyzerOrder, int rolls, RandomSource)`.
  - `ReputationConfig` : `reputation.json` = `{"<order>": [{"id","name": LocalizedText,"min": long,"titles":[id],"cosmetics":[id]}]}` ; exemple par Ordre : `inconnu` 0 ; `allie` 500 (titre `allie_<ordre>`) ; `gardien` 2000 (titre `gardien_<ordre>`, cosmétiques `particles_<ordre>`, `frame_<ordre>`). Noms fr/en : Inconnu/Unknown, Allié/Ally, Gardien/Guardian.
  - `TitleDefinition(String id, LocalizedText text, String color)` ; `titles.json` d'exemple : `allie_seve` « Allié de la Sève »/« Ally of the Sap » `#34d399`, `gardien_seve` « Gardien de la Sève »/« Guardian of the Sap », idem `engrenage` (« de l'Engrenage »/« of the Gear », `#fbbf24`) et `etoiles` (« des Étoiles »/« of the Stars », `#38bdf8`).
  - `CosmeticDefinition(String id, CosmeticKind kind /* PARTICLE, FRAME */, Optional<ResourceLocation> particle, int count, Optional<String> css, LocalizedText name)` ; `cosmetics.json` d'exemple : `particles_seve` (`minecraft:happy_villager`, 1), `particles_engrenage` (`minecraft:small_flame`, 1), `particles_etoiles` (`minecraft:end_rod`, 1), `frame_seve|engrenage|etoiles` (css `frame-seve`…).
  - Chargement de tous ces fichiers à `ServerStartingEvent` et à `/skz contracts rebuild` ; fichier invalide = log + valeurs précédentes (ou vides) conservées, fichier jamais réécrit.

- [ ] **Step 1: Write the failing tests**

```java
@Test void motsInterditsParDefaut() { assertEquals(List.of("creative","debug","admin","command","barrier","structure_void","spawn_egg","infinite","test","dummy"), defaults().forbiddenWords()); }
@Test void regexInvalideRefusee() { assertTrue(decodeError("{\"blacklist_regex\":[\"([\"]}")); }
@Test void dimensionsParDefaut() { assertEquals(Set.of("minecraft:overworld","minecraft:the_nether","minecraft:the_end"), defaults().allowedDimensions()); }
@Test void bonusDeRareteParDefaut() { DifficultyConfig d = difficultyDefaults(); assertEquals(2, d.rarityDepthBonus().get("rare")); assertEquals(4, d.lootOnlyDepthBonus()); }
@Test void baremeHebdoMultiplie() { assertEquals(3000, scale().lookup(SkyzerOrder.SEVE, ContractType.HARVEST, Difficulty.EASY, ContractPeriod.WEEKLY).eclats()); }
```
  GameTest `disabledContractsAreInert` (écrit ici, chaque assertion activée quand son point d'entrée existe — tâches 8, 11, 12, 18 ; **vert exigé à la tâche 18**) : `enabled = false` (remis à `true` en fin de test, même en échec) ; joueur sans contrat → `contractsOf(p)` vide et `ContractsData` sans entrée pour `p` ; `addProgress` sans effet ; `reroll` → `UNKNOWN`, solde inchangé ; clic sur une `plaque_ordre` posée → aucun `WebSessions.current(p)`, message reçu ; `/skz contracts report` → résultat 0 ; `summary` = `(0,0,0)` ; puis `enabled = true` → `contractsOf(p)` rend 6 contrats.
- [ ] **Step 2: Run** `./gradlew test --tests '*FilterConfigTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** les codecs et écrire les fichiers d'exemple sous `defaults/skyzer_beyond/` + leurs lignes dans `defaults/skyzer_beyond/index.txt` (chemins relatifs à `config/skyzer_beyond/`) ; clé `skyzer_beyond.contracts.disabled` (fr/en).
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Contrats : configuration et fichiers d'exemple"`

---

### Task 3: Jeu d'essai extrait de dumpcontent

**Files:**
- Create: `src/test/resources/contracts/fixture/*` (liste de l'arborescence), `src/test/java/fr/eriniumgroup/skyzer/contracts/FixtureLoader.java`

**Interfaces:**
- Produces: `FixtureLoader.snapshot() → ContentSnapshot` (tâche 4), `FixtureLoader.filters() → FilterConfig`.
- Formats (tous versionnés, petits ; **jamais** les fichiers entiers de `dumpcontent`) :
  - `items.json` : `{"<id>": {"name": "<display_name du dump>", "tags": [...], "rarity": "common|uncommon|rare|epic"}}` (`rarity` absent = `common` ; valeurs vanilla 1.20.1 vérifiées par `javap -c` sur `Items` avant d'écrire) ;
  - `item_tags.json`, `fluid_tags.json` : `{"<tag>": ["<id>"…]}` ;
  - `recipes.json` : `[{"id","type","outputs":["<id>"],"inputs":[{"items":[…]} | {"tag":"…"} | {"fluid_tag":"…"}], "raw": "<chemin raw_recipes/…>"?}]` (`inputs` vide + `raw` = recette lue en JSON brut) ;
  - `loot.json` : `[{"table","kind":"block|entity|chest|fishing|gameplay|archaeology","owner":"<bloc ou entité>","items":[…],"tags":[…],"tables":[…]}]` (le dump n'a pas le contenu des tables : écrit à la main d'après les tables vanilla) ;
  - `world.json` : `{"dimensions": {"<dim>": {"biomes":[…], "structure_sets": {"<set>": ["<structure>"]}, "natural_blocks":[…]}}, "biome_spawns": {"<biome>": ["<entité>"]}, "structure_spawns": {"<structure>": ["<entité>"]}, "entities": {"<id>": {"category":"MONSTER|CREATURE|…","boss":bool}}, "trades": ["<id>"], "registered_biomes":[…], "registered_structures":[…]}`.
- Contenu minimal exigé (ids réels relevés dans `<instance>\.pourclaude\dumpcontent\` le 2026-12-09, sauf `skyzer_test:*` fictifs) :
  - objets : `minecraft:iron_ore`, `raw_iron`, `iron_ingot`, `iron_block`, `iron_nugget`, `oak_log`, `oak_planks`, `crafting_table`, `command_block`, `debug_stick`, `zombie_spawn_egg`, `barrier`, `structure_void`, `knowledge_book`, `wither_skeleton_skull`, `soul_sand`, `rotten_flesh`, `blaze_rod`, `create:creative_motor`, `create:andesite_alloy`, `minecraft:andesite`, `mekanism:enriched_iron`, `securitycraft:reinforced_stone`, `skyzer_test:orphan_gear`, `skyzer_test:acid_gadget`, `skyzer_test:mystery_block`, `minecraft:heart_of_the_sea` (rareté vanilla `uncommon`, seulement dans `chests/buried_treasure`), `skyzer_test:rare_gem` (rareté `rare`, fictif) ;
  - tags d'objets : `forge:ingots/iron` = [`minecraft:iron_ingot`], `minecraft:logs` = [`minecraft:oak_log`], `forge:plates/zinc` = [] ; tag de fluide `forge:redstone_acid` = [`immersiveengineering:redstone_acid`] ;
  - recettes : `raw_iron → iron_ingot` (fourneau), `iron_ingot ×9 → iron_block`, `oak_log → oak_planks`, `oak_planks ×4 → crafting_table`, `andesite + iron_nugget → create:andesite_alloy` (type `create:mixing`), `iron_ingot → iron_nugget`, `iron_ingot → skyzer_test:rare_gem` (profondeur 2), `skyzer_test:orphan_gear` ← tag `forge:plates/zinc`, `skyzer_test:acid_gadget` ← `iron_ingot` + `fluid_tag forge:redstone_acid`, `mekanism:enriched_iron` (inputs vides, `raw` = `raw_recipes/mekanism/metallurgic_infusing/enriched_iron.json`) ;
  - `raw_recipes/mekanism/metallurgic_infusing/enriched_iron.json` : copie exacte de `data/mekanism/recipes/processing/iron/enriched.json` extraite de `<instance>\mods\Mekanism-1.20.1-10.4.16.80.jar` (contenu au 2026-12-09 : `{"type":"mekanism:metallurgic_infusing","chemicalInput":{"amount":10,"tag":"mekanism:carbon"},"itemInput":{"ingredient":{"tag":"forge:ingots/iron"}},"output":{"item":"mekanism:enriched_iron"}}`) ;
  - loot : bloc `minecraft:iron_ore` → `raw_iron` ; bloc `minecraft:oak_log` → `oak_log` ; bloc `create:creative_motor` → `create:creative_motor` ; bloc `skyzer_test:mystery_block` → `skyzer_test:mystery_block` ; bloc `minecraft:andesite` → `andesite` ; entité `minecraft:zombie` → `rotten_flesh` ; entité `minecraft:wither_skeleton` → `wither_skeleton_skull` ; entité `minecraft:blaze` → `blaze_rod` ; coffre `minecraft:chests/buried_treasure` → `heart_of_the_sea` ;
  - monde : dimensions `minecraft:overworld` (biomes `plains`, `forest` ; set `minecraft:villages` → `minecraft:village_plains` ; naturels `iron_ore`, `oak_log`, `andesite`), `minecraft:the_nether` (biome `nether_wastes` ; set `minecraft:nether_complexes` → `minecraft:fortress` ; naturel `soul_sand`), `minecraft:the_end` (biome `the_end` ; set `minecraft:end_cities` → `minecraft:end_city`) ; spawns `plains` → `zombie` ; structure `fortress` → `blaze`, `wither_skeleton` ; entités `zombie` MONSTER, `blaze` MONSTER, `wither_skeleton` MONSTER, `wither` MONSTER boss, `ender_dragon` MONSTER boss, `twilightforest:naga` MONSTER boss ; biomes enregistrés en plus : `biomesoplenty:unused_biome` ; structures enregistrées en plus : `skyzer_test:lost_tower`.
  - `filters.json` d'essai : défauts + `allowed_dimensions` = [`minecraft:overworld`, `minecraft:the_nether`], `blacklist_mods` = [`securitycraft`], `blacklist_regex` = [`^skyzer_test:acid.*`] (désactivé dans le test qui le teste à part).
- [ ] **Step 1:** écrire les fichiers et `FixtureLoader` (lecture Gson).
- [ ] **Step 2: Run** `./gradlew compileTestJava` — Expected: échec tant que `ContentSnapshot` n'existe pas (tâche 4) ; c'est attendu.
- [ ] **Step 3: Commit** avec la tâche 4.

---

### Task 4: Filtre des cibles (listes noires, mots interdits)

**Files:**
- Create: `contracts/gen/{ContentSnapshot,RecipeEntry,InputSpec,LootSource,LootKind,WorldInfo,Exclusion,ExclusionReason,ContractFilter}.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/contracts/ContractFilterTest.java`

**Interfaces:**
- Produces:
  - `record ContentSnapshot(Map<String, ItemInfo> items /* id → (descriptionId ou nom, tags, rareté) */, Map<String, Set<String>> itemTags, Set<String> fluidTags, List<RecipeEntry> recipes, List<LootSource> loot, WorldInfo world, Set<String> tradeResults, Map<String, String> blockItem /* bloc → objet */)` ; `record ItemInfo(String name, Set<String> tags, String rarity)` (`rarity` en minuscules : `common`, `uncommon`, `rare`, `epic` ; constructeur à deux arguments = `common`).
  - `sealed interface InputSpec` : `Items(Set<String> ids)`, `ItemTag(String tag)`, `FluidTag(String tag)`, `NonItem(String description)`.
  - `record RecipeEntry(String id, String type, Set<String> outputs, List<InputSpec> inputs)`.
  - `record LootSource(String table, LootKind kind, @Nullable String owner, Set<String> items, Set<String> tags, Set<String> tables)` ; `enum LootKind { BLOCK, ENTITY, CHEST, FISHING, GAMEPLAY, ARCHAEOLOGY, OTHER }`.
  - `record WorldInfo(Map<String, DimensionInfo> dimensions, Map<String, Set<String>> biomeSpawns, Map<String, Set<String>> structureSpawns, Map<String, EntityInfo> entities, Set<String> registeredBiomes, Set<String> registeredStructures)` ; `record DimensionInfo(Set<String> biomes, Map<String, Set<String>> structureSets, Set<String> naturalBlocks)` ; `record EntityInfo(String category, boolean boss)`.
  - `enum ExclusionReason { BLACKLIST_ID, BLACKLIST_MOD, BLACKLIST_TAG, BLACKLIST_REGEX, FORBIDDEN_WORD, NOT_OBTAINABLE, BROKEN_RECIPE_ONLY, NOT_FINDABLE, DIMENSION_NOT_ALLOWED, NOT_GENERATED }` ; `record Exclusion(String id, ExclusionReason reason, String detail)`.
  - `final class ContractFilter` : `ContractFilter(FilterConfig cfg)` ; `Optional<Exclusion> checkItem(String id, ItemInfo info)` ; `checkEntity(String id, Set<String> tags)` ; `checkBiome(String id)` ; `checkStructure(String id)` ; `checkBlock(String id)` — ordre des tests : id en liste noire → mod (namespace) → tag → regex → mot interdit (sous-chaîne, insensible à la casse, dans l'id **et** dans le nom / la clé de traduction ; `detail` = le mot).

- [ ] **Step 1: Write the failing tests**

```java
@Test void commandBlockParMot() { assertEquals(FORBIDDEN_WORD, reason("minecraft:command_block")); assertEquals("command", detail("minecraft:command_block")); }
@Test void debugStick() { assertEquals(FORBIDDEN_WORD, reason("minecraft:debug_stick")); }
@Test void oeufDApparition() { assertEquals(FORBIDDEN_WORD, reason("minecraft:zombie_spawn_egg")); }
@Test void moteurCreatif() { assertEquals(FORBIDDEN_WORD, reason("create:creative_motor")); }
@Test void barriereEtVide() { assertEquals(FORBIDDEN_WORD, reason("minecraft:barrier")); assertEquals(FORBIDDEN_WORD, reason("minecraft:structure_void")); }
@Test void modEntierEnListeNoire() { assertEquals(BLACKLIST_MOD, reason("securitycraft:reinforced_stone")); }
@Test void regex() { assertEquals(BLACKLIST_REGEX, reason("skyzer_test:acid_gadget")); }
@Test void lingotDeFerPasse() { assertTrue(filter().checkItem("minecraft:iron_ingot", info("minecraft:iron_ingot")).isEmpty()); }
@Test void motDansLeNomSeul() { assertEquals(FORBIDDEN_WORD, filter().checkItem("x:y", new ItemInfo("Debug Widget", Set.of())).get().reason()); }
```
- [ ] **Step 2: Run** `./gradlew test --tests '*ContractFilterTest'` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git add src/test/resources/contracts src/test/java/fr/eriniumgroup/skyzer/contracts src/main/java/fr/eriniumgroup/skyzer/contracts/gen` ; `git commit -m "Contrats : jeu d'essai extrait du pack et filtre des cibles"`

---

### Task 5: Lecture des recettes en JSON brut

**Files:**
- Create: `contracts/gen/RawRecipeScanner.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/contracts/RawRecipeScannerTest.java`

**Interfaces:**
- Produces: `static RawScan RawRecipeScanner.scan(JsonObject recipe, Predicate<String> isItemTag, Predicate<String> isFluidTag)` → `record RawScan(Set<String> outputs, List<InputSpec> inputs, boolean broken)`. Règles : clés de sortie `result`, `results`, `output`, `outputs`, `mainOutput`, `secondaryOutput`, `itemOutput` → objets `{"item"}` en sorties ; partout ailleurs, chaque objet portant `item` → `Items({id})`, portant `tag` → `ItemTag` si `isItemTag`, `FluidTag` si `isFluidTag`, sinon `NonItem` ; un tag inconnu dont le chemin de clés contient `item` (insensible à la casse) → `broken = true` ; un objet `{"fluid": …}` → `NonItem`.

- [ ] **Step 1: Write the failing tests**

```java
@Test void mekanismInfusion() { RawScan s = scan(FixtureLoader.raw("mekanism/metallurgic_infusing/enriched_iron.json")); assertEquals(Set.of("mekanism:enriched_iron"), s.outputs()); assertTrue(s.inputs().contains(new InputSpec.ItemTag("forge:ingots/iron"))); assertTrue(s.inputs().contains(new InputSpec.NonItem("mekanism:carbon"))); assertFalse(s.broken()); }
@Test void tagObjetInconnuSousCleItemCasse() { assertTrue(scan(parse("{\"itemInput\":{\"ingredient\":{\"tag\":\"forge:nope\"}},\"output\":{\"item\":\"a:b\"}}")).broken()); }
@Test void tagDeFluide() { assertTrue(scan(parse("{\"fluidInput\":{\"tag\":\"forge:redstone_acid\"},\"output\":{\"item\":\"a:b\"}}")).inputs().contains(new InputSpec.FluidTag("forge:redstone_acid"))); }
```
- [ ] **Step 2: Run** `./gradlew test --tests '*RawRecipeScannerTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** (parcours récursif Gson avec pile du chemin de clés).
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Contrats : lecture des recettes Mekanism et autres en JSON brut"`

---

### Task 6: Obtenabilité en point fixe et trouvabilité

**Files:**
- Create: `contracts/gen/ObtainabilitySolver.java`, `contracts/gen/FindabilitySolver.java`
- Test: `ObtainabilitySolverTest.java`, `FindabilitySolverTest.java`

**Interfaces:**
- Consumes: `ContentSnapshot`, `FilterConfig`.
- Produces:
  - `record Findability(Set<String> entities, Set<String> bosses, Set<String> biomes, Set<String> structures, Set<String> dimensions, Map<String, ExclusionReason> excluded)` ; `static Findability FindabilitySolver.solve(ContentSnapshot s, FilterConfig cfg, Predicate<String> itemObtainable)`.
  - `record Obtainability(Map<String, Integer> depth /* objet → profondeur minimale */, Set<String> brokenOnly, Set<String> naturalBlocks, Set<String> lootOnly)` ; `static Obtainability ObtainabilitySolver.solve(ContentSnapshot s, FilterConfig cfg)`.
- Algorithme (non déterminé par les signatures, à suivre exactement) :
  1. `dimensions` = `allowedDimensions` ∩ dimensions du snapshot ; `biomes` = union des biomes de ces dimensions ; `structures` = union des structures de leurs `structure_set`.
  2. `naturalBlocks` = `naturalBlocks` des dimensions autorisées ∪ `cfg.naturalBlocks` ∪ blocs des `cfg.naturalBlockTags` (tags d'objet du bloc via `blockItem`, sinon id).
  3. Sources de profondeur 0 : objets des tables `CHEST`, `FISHING`, `GAMEPLAY`, `ARCHAEOLOGY`, `OTHER` ; `tradeResults` ; objets de tables `BLOCK` dont le propriétaire est naturel. Les tags d'une table sont développés par `itemTags` ; les tables référencées (`tables`) sont suivies (visites mémorisées, pas de boucle).
  4. Mobs trouvables (point fixe avec 5) : entités des `biomeSpawns` des biomes autorisés ∪ `structureSpawns` des structures autorisées ∪ `spawnerEntities` ∪ `extraFindableEntities`.
  5. Boucle jusqu'à stabilité : (a) recette non cassée dont chaque entrée `Items`/`ItemTag` a au moins un objet obtenable (les `FluidTag`/`NonItem` comptent comme satisfaites ; une `ItemTag` vide ou un `Items` vide = recette cassée) → sorties obtenables, profondeur = 1 + max(profondeur minimale de l'alternative la moins profonde de chaque entrée) ; (b) table `BLOCK` dont l'objet du bloc est devenu obtenable → ses objets (profondeur de l'objet du bloc) ; (c) table `ENTITY` d'un mob trouvable → ses objets, profondeur 0 ; (d) boss de `bossSummons` dont tous les objets sont obtenables → trouvable.
  6. `bosses` = trouvables ∩ (`boss` du snapshot ∪ `bossExtra`), seulement si la dimension de leur biome ou structure est autorisée, ou via `bossSummons` ; un boss de `bossExtra` doit lui aussi être trouvable (spawn ou invocation) — un boss de `bossDimensions` est trouvable si sa dimension est autorisée (`ender_dragon` → `minecraft:the_end`).
  7. `brokenOnly` = objets qui sont sortie d'au moins une recette, toutes cassées, et pas obtenables autrement.
  8. `lootOnly` = objets obtenables dont **toutes** les sources sont des tables `CHEST`, `FISHING`, `GAMEPLAY`, `ARCHAEOLOGY` ou `OTHER` (aucune recette valide qui les produit, aucune table `BLOCK` d'un bloc naturel ou obtenable, aucune table `ENTITY`, absents de `tradeResults`) — rareté « sans recette / loot » du §11.2.

- [ ] **Step 1: Write the failing tests** (jeu d'essai de la tâche 3)

```java
@Test void minerauFerProfondeur0() { assertEquals(0, solve().depth().get("minecraft:raw_iron")); }
@Test void lingotProfondeur1() { assertEquals(1, solve().depth().get("minecraft:iron_ingot")); }
@Test void blocDeFerProfondeur2() { assertEquals(2, solve().depth().get("minecraft:iron_block")); }
@Test void mekanismParJsonBrut() { assertEquals(2, solve().depth().get("mekanism:enriched_iron")); }
@Test void fluideIgnore() { assertTrue(solve().depth().containsKey("skyzer_test:acid_gadget")); }
@Test void tagVideCasse() { assertFalse(solve().depth().containsKey("skyzer_test:orphan_gear")); assertTrue(solve().brokenOnly().contains("skyzer_test:orphan_gear")); }
@Test void blocQuiSeLachePasNaturel() { assertFalse(solve().depth().containsKey("skyzer_test:mystery_block")); }
@Test void coeurDeLaMerLootSeul() { assertTrue(solve().lootOnly().contains("minecraft:heart_of_the_sea")); assertFalse(solve().lootOnly().contains("minecraft:iron_ingot")); assertFalse(solve().lootOnly().contains("minecraft:raw_iron")); }
@Test void livreDeSavoirIntrouvable() { assertFalse(solve().depth().containsKey("minecraft:knowledge_book")); }
@Test void zombieEtBlaze() { Findability f = find(); assertTrue(f.entities().containsAll(Set.of("minecraft:zombie","minecraft:blaze","minecraft:wither_skeleton"))); }
@Test void witherInvocable() { assertTrue(find().bosses().contains("minecraft:wither")); }
@Test void dragonExcluSansEnd() { assertFalse(find().bosses().contains("minecraft:ender_dragon")); }
@Test void bossDUnModSansSpawn() { assertEquals(NOT_FINDABLE, find().excluded().get("twilightforest:naga")); }
@Test void biomeNonGenere() { assertEquals(NOT_GENERATED, find().excluded().get("biomesoplenty:unused_biome")); }
@Test void biomeDeDimensionInterdite() { assertEquals(DIMENSION_NOT_ALLOWED, find().excluded().get("minecraft:the_end")); }
@Test void structures() { assertTrue(find().structures().contains("minecraft:village_plains")); assertFalse(find().structures().contains("minecraft:end_city")); }
```
- [ ] **Step 2: Run** `./gradlew test --tests '*ObtainabilitySolverTest' --tests '*FindabilitySolverTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** les deux solveurs.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Contrats : obtenabilité en point fixe et trouvabilité des mobs, biomes, structures"`

---

### Task 7: Difficulté, Acte et construction des pools

**Files:**
- Create: `contracts/gen/{DifficultyScale,PoolBuilder,ContractPools,PoolTarget,PoolReport}.java`, `contracts/model/{ContractPeriod,ContractType,TargetKind,Difficulty}.java`
- Test: `DifficultyScaleTest.java`, `PoolBuilderTest.java`

**Interfaces:**
- Produces:
  - `enum ContractPeriod { DAILY, WEEKLY }` ; `enum ContractType { HARVEST, DELIVERY, HUNT, EXPLORE }` ; `enum TargetKind { ITEM, ENTITY, BIOME, DIMENSION, STRUCTURE }` ; `enum Difficulty { EASY, MEDIUM, HARD }`.
  - `record PoolTarget(TargetKind kind, String id, int act, Difficulty difficulty, int depth, boolean boss, String namespace)` — pour un objet, `depth` = profondeur effective et `difficulty = ofDepth(depth)` (rareté et « loot seulement » comprises) ; la profondeur brute reste lisible dans le rapport (`PoolReport.lines()` ajoute `depth=<brute>+<bonus>` pour les objets relevés).
  - `DifficultyScale` : `static Difficulty ofDepth(int depth)` (0-1 EASY, 2-3 MEDIUM, ≥4 HARD) ; `static int effectiveDepth(DifficultyConfig c, int depth, String rarity, boolean lootOnly)` = `depth + max(rarityDepthBonus[rarity] (absent = 0), lootOnly ? lootOnlyDepthBonus : 0)` ; `static long quantity(DifficultyConfig c, PoolTarget t, ContractType type, ContractPeriod p)` — objet : `itemOverrides[id]` sinon `dailyByDepth[min(t.depth(),4)]` (`t.depth()` = profondeur **effective**) × `modMultipliers[namespace]` (arrondi, ≥ 1) puis ×`weeklyMultiplier` en hebdo ; chasse : `huntDaily`/`huntWeekly`, boss = 1 ; exploration = 1.
  - `record ContractPools(List<PoolTarget> items, List<PoolTarget> entities, List<PoolTarget> bosses, List<PoolTarget> biomes, List<PoolTarget> dimensions, List<PoolTarget> structures, Map<SkyzerOrder, List<PoolTarget>> itemsByOrder, PoolReport report, long builtAtMs, long buildMillis)` ; `static ContractPools EMPTY`.
  - `record PoolReport(Map<String, Integer> counts, List<Exclusion> exclusions, List<String> warnings)` ; `List<String> lines()` (texte du rapport, une exclusion par ligne `id raison détail`, triée).
  - `static ContractPools PoolBuilder.build(ContentSnapshot s, FilterConfig cfg)` : filtre (tâche 4) puis solveurs (tâche 6) ; objets obtenables et non exclus → `items` ; mobs trouvables non boss de catégorie `MONSTER` → `entities` ; `bosses` ; biomes/structures/dimensions trouvables et non exclus ; Acte = `modActs[namespace]` sinon `defaultAct` (dimensions : `dimensionActs`, défaut 1 ; biome/structure : max(Acte du namespace, Acte de sa dimension)) ; `itemsByOrder` = objets dont le namespace est dans `orderMods[ordre]` ou vaut `minecraft` (liste vide = tous).

- [ ] **Step 1: Write the failing tests**

```java
@Test void profondeurs() { assertEquals(Difficulty.EASY, DifficultyScale.ofDepth(1)); assertEquals(Difficulty.MEDIUM, DifficultyScale.ofDepth(3)); assertEquals(Difficulty.HARD, DifficultyScale.ofDepth(4)); }
@Test void quantiteQuotidienneEtHebdo() { assertEquals(16, qty(item(1), HARVEST, DAILY)); assertEquals(64, qty(item(1), HARVEST, WEEKLY)); }
@Test void rareteReleveLaDifficulte() { assertEquals(Difficulty.HARD, target(build(), "minecraft:heart_of_the_sea").difficulty()); assertEquals(2, qty(target(build(), "minecraft:heart_of_the_sea"), HARVEST, DAILY)); assertEquals(4, target(build(), "skyzer_test:rare_gem").depth()); assertEquals(Difficulty.EASY, target(build(), "minecraft:iron_ingot").difficulty()); }
@Test void bonusConfigurable() { assertEquals(3, DifficultyScale.effectiveDepth(withRarityBonus("rare", 1), 2, "rare", false)); assertEquals(1, DifficultyScale.effectiveDepth(diff(), 1, "inconnue", false)); }
@Test void surchargeParObjet() { assertEquals(4, qty(itemWithOverride("minecraft:diamond", 4), DELIVERY, DAILY)); }
@Test void bossUn() { assertEquals(1, qty(boss(), HUNT, WEEKLY)); }
@Test void rapportListeLesExclusions() { ContractPools p = build(); assertTrue(p.report().lines().stream().anyMatch(l -> l.startsWith("minecraft:command_block FORBIDDEN_WORD"))); }
@Test void aucunObjetCreatifNiIncraftable() { ContractPools p = build(); assertTrue(p.items().stream().noneMatch(t -> t.id().contains("creative") || t.id().equals("skyzer_test:orphan_gear") || t.id().equals("minecraft:knowledge_book"))); }
@Test void acteParMod() { assertEquals(2, target(build(), "create:andesite_alloy").act()); assertEquals(1, target(build(), "minecraft:iron_ingot").act()); }
@Test void netherActe2() { assertEquals(2, dim(build(), "minecraft:the_nether").act()); }
```
- [ ] **Step 2: Run** `./gradlew test --tests '*DifficultyScaleTest' --tests '*PoolBuilderTest'` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Contrats : difficulté, Acte des cibles et pools avec rapport"`

---

### Task 8: Collecte en jeu, cache au démarrage, report et rebuild

**Files:**
- Create: `contracts/collect/{ContentSnapshotCollector,WorldgenBlockScanner,TradeScanner,ContractPoolCache}.java`, `contracts/ContractsCommands.java` (partie report/rebuild), `contracts/ContractsPermissions.java`
- Test: `gametest/contracts/GeneratorGameTests.java`

**Interfaces:**
- Consumes (signatures lues par `javap` sur `forge-1.20.1-47.4.20_mapped_official_1.20.1.jar`) : `MinecraftServer.getRecipeManager()`, `RecipeManager.getRecipes()`, `Recipe.getIngredients()`, `Recipe.getResultItem(RegistryAccess)`, `Recipe.isSpecial()`, `Ingredient.getItems()` (une étiquette vide rend une **barrière** : à exclure, note BDC « Sous Forge 47 un ingrédient dont l'étiquette est vide rend une barrière dans getItems »), `MinecraftServer.getResourceManager().listResources(String, Predicate<ResourceLocation>)`, `Registry.getTags()`, `BlockBehaviour.getLootTable()`, `EntityType.getDefaultLootTable()`, `EntityType.getCategory()`, `Tags.EntityTypes.BOSSES`, `ServerLevel.getChunkSource().getGeneratorState().possibleStructureSets()` (`List<Holder<StructureSet>>`), `StructureSet.structures()` → `StructureSelectionEntry.structure()`, `Structure.spawnOverrides()` → `StructureSpawnOverride.spawns()`, `ChunkGenerator.getBiomeSource().possibleBiomes()`, `Biome.getMobSettings().getMobs(MobCategory)`, `Biome.getGenerationSettings().features()` → `PlacedFeature.feature()` → `ConfiguredFeature.DIRECT_CODEC`, `NoiseBasedChunkGenerator.generatorSettings()` + `NoiseGeneratorSettings.DIRECT_CODEC`, `VillagerTrades.TRADES` / `WANDERING_TRADER_TRADES`, `VillagerTrades.ItemListing.getOffer(Entity, RandomSource)`.
- Produces:
  - `ContentSnapshotCollector.collect(MinecraftServer) → ContentSnapshot` (thread serveur ; durée journalisée) :
    - objets (`BuiltInRegistries.ITEM`, nom = `getDescriptionId()`, rareté = `item.getRarity(new ItemStack(item)).name().toLowerCase(Locale.ROOT)` — `Item.getRarity(ItemStack)` à vérifier par `javap`, une rareté de mod inconnue (`Rarity.create`) compte comme `rare`), tags d'objets et de fluides ;
    - recettes : `getIngredients()` non vide → `InputSpec.Items(ids hors barrière)` par ingrédient (vide → `Items(∅)` = cassée) ; vide et non `isSpecial()` → `RawRecipeScanner.scan` sur `data/<ns>/recipes/<path>.json` lu par le `ResourceManager` ; sorties = `getResultItem` (et sorties du JSON brut) ;
    - loot : `listResources("loot_tables", .json)` lus en JSON, parcours récursif des entrées `minecraft:item` (`name`), `minecraft:tag` (`name`), `minecraft:loot_table` (`name`) ; `kind`/`owner` par les registres (table d'un bloc = `getLootTable()`, d'une entité = `getDefaultLootTable()`), sinon par le chemin (`chests/`, `gameplay/fishing`, `gameplay/`, `archaeology/`) ;
    - monde : pour chaque `ServerLevel` (toutes dimensions, l'autorisation est appliquée par le solveur) : biomes possibles, spawns par biome (toutes catégories), structure sets et structures, spawns de structure, blocs naturels par `WorldgenBlockScanner` ; biomes/structures enregistrés depuis `registryAccess()` ;
    - `TradeScanner.scan(ServerLevel)` : villageois créé par `EntityType.VILLAGER.create(level)` (jamais ajouté au monde), 8 appels `getOffer` par listing, résultats non vides.
  - `WorldgenBlockScanner.scan(ServerLevel) → Set<String>` : encode chaque `ConfiguredFeature` des biomes possibles et les `NoiseGeneratorSettings` par leurs `DIRECT_CODEC` vers `JsonOps.INSTANCE` (échec d'encodage = feature ignorée, compteur au rapport) et relève toute valeur de clé `Name` qui est un bloc enregistré.
  - `ContractPoolCache` : `static ContractPools pools()` (jamais nul : `EMPTY` tant que rien n'est prêt) ; `static CompletableFuture<ContractPools> rebuild(MinecraftServer)` : collecte sur le thread serveur, `PoolBuilder.build` sur un thread `skyzer-contracts-gen`, publication atomique (`volatile`), log `"[Contrats] pools : {} objets, {} mobs, {} boss, {} biomes, {} structures, {} dimensions — collecte {} ms, calcul {} ms"` ; appelé à `ServerStartedEvent` (après le chargement des échanges de Forge) et par `/skz contracts rebuild`.
  - Commandes (`ContractsCommands`, `RegisterCommandsEvent` : `SkzRoot.literal().then(Commands.literal("contracts").then(…))`, chaque sous-commande `.requires(Perms.command("skz.contracts.<sous>", false))`) : `/skz contracts report` (`skyzer_beyond.command.skz.contracts.report`, staff) écrit `PoolReport.lines()` dans `<monde>/skyzer_beyond/contracts/report-AAAA-MM-JJ-HHmm.txt` (`WorldPaths.of(server, "contracts")`, `AtomicFiles.write`) et affiche en chat les compteurs, le nombre d'exclusions par raison et le chemin ; `/skz contracts rebuild` (`…skz.contracts.rebuild`) relit les JSON de config puis reconstruit, message à la fin.

- [ ] **Step 1: Write the failing GameTests**
  - `poolsExcludeCreativeAndCommand` : attendre `rebuild(server).join()` → `items` contient `minecraft:iron_ingot`, ne contient ni `minecraft:command_block`, ni `minecraft:debug_stick`, ni aucun id contenant `spawn_egg` ou `creative` ; `bosses` contient `minecraft:wither`.
  - `reportFileIsWritten` : exécuter `/skz contracts report` par la source serveur → fichier créé, contient une ligne `minecraft:command_block FORBIDDEN_WORD command`.
  - `buildIsTimed` : `pools().buildMillis() >= 0` et le log contient « [Contrats] pools ».
- [ ] **Step 2: Run** `./gradlew runGameTestServer` (verrou) — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed` ; relever dans `run-gametest/logs/latest.log` la ligne « [Contrats] pools » (durées réelles, à reporter à la tâche 20).
- [ ] **Step 5: Commit** `git commit -m "Contrats : collecte en jeu, cache au démarrage, /skz contracts report et rebuild"`

---

### Task 9: Horloge des périodes et prix des rerolls

**Files:**
- Create: `contracts/draw/ResetClock.java`, `contracts/draw/RerollPricing.java`
- Test: `ResetClockTest.java`, `RerollPricingTest.java`

**Interfaces:**
- Produces:
  - `ResetClock(ZoneId zone, LocalTime resetTime, DayOfWeek weeklyDay)` ; `ZonedDateTime periodStart(ContractPeriod p, Instant now)` (dernier instant de réinitialisation ≤ `now` ; heure locale inexistante (heure d'été) décalée par `ZonedDateTime.of`) ; `ZonedDateTime nextReset(ContractPeriod p, Instant now)` ; `long periodKey(ContractPeriod p, Instant now)` = `periodStart(...).toLocalDate().toEpochDay()`.
  - `RerollPricing(int freePerDay, long[] prices)` ; `long priceOf(int rerollsAlreadyToday)` (`< free` → 0 ; sinon `prices[min(n - free, len-1)]`).

- [ ] **Step 1: Write the failing tests** (fuseau `Europe/Paris`, `06:00`, `MONDAY`)

```java
@Test void avantSixHeuresVeille() { assertEquals(zdt("2026-12-08T06:00"), clock().periodStart(DAILY, instant("2026-12-09T05:59"))); }
@Test void aSixHeuresPile() { assertEquals(zdt("2026-12-09T06:00"), clock().periodStart(DAILY, instant("2026-12-09T06:00"))); }
@Test void semaineDepuisLundi() { assertEquals(zdt("2026-12-07T06:00"), clock().periodStart(WEEKLY, instant("2026-12-09T12:00"))); /* 2026-12-09 est un mercredi */ }
@Test void lundiAvantSixHeures() { assertEquals(zdt("2026-11-30T06:00"), clock().periodStart(WEEKLY, instant("2026-12-07T05:00"))); }
@Test void dstGapShiftsResetForward() { ResetClock c = new ResetClock(ZoneId.of("Europe/Paris"), LocalTime.of(2, 30), DayOfWeek.MONDAY); assertEquals(LocalTime.of(3, 30), c.periodStart(DAILY, instant("2026-03-29T12:00")).toLocalTime()); }
@Test void prix() { RerollPricing r = new RerollPricing(1, new long[]{500,1000,2000,4000}); assertEquals(0, r.priceOf(0)); assertEquals(500, r.priceOf(1)); assertEquals(4000, r.priceOf(4)); assertEquals(4000, r.priceOf(9)); }
```
- [ ] **Step 2: Run** `./gradlew test --tests '*ResetClockTest' --tests '*RerollPricingTest'` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Contrats : périodes au fuseau du serveur et prix des rerolls"`

---

### Task 10: Tirage

**Files:**
- Create: `contracts/draw/ContractDrawer.java`, `contracts/draw/DrawRequest.java`, `contracts/model/ContractDraft.java`
- Test: `ContractDrawerTest.java`

**Interfaces:**
- Consumes: `ContractPools`, `DifficultyConfig`, `RewardScale`, `RewardPools`, `ContractsConfig`.
- Produces:
  - `record DrawRequest(SkyzerOrder order, ContractPeriod period, int act, Set<String> excludeTargets, double bossChance, Map<ContractType, Integer> typeWeights)`.
  - `record ContractDraft(SkyzerOrder order, ContractPeriod period, ContractType type, TargetKind kind, String target, long required, Difficulty difficulty, boolean boss, int act)`.
  - `static Optional<ContractDraft> ContractDrawer.draw(ContractPools pools, DifficultyConfig diff, DrawRequest req, RandomGenerator rng)` : type tiré selon `typeWeights` parmi les types dont le pool filtré (Acte ≤ `act`, hors `excludeTargets`) n'est pas vide ; HARVEST/DELIVERY dans `itemsByOrder[order]` ; HUNT : en hebdo, boss avec la probabilité `bossChance` si le pool de boss filtré n'est pas vide ; EXPLORE : biome, structure ou dimension (poids égaux parmi les non vides) ; aucun type possible → `Optional.empty()`.
  - Poids de type par Ordre (constantes par défaut, surchargées par `rewards.json` → `type_weights`) : voir le tableau des décisions.

- [ ] **Step 1: Write the failing tests** (pools construits à partir du jeu d'essai)

```java
@Test void respecteActe() { for (int i = 0; i < 200; i++) assertTrue(draw(SEVE, DAILY, 1, seed(i)).orElseThrow().act() <= 1); }
@Test void jamaisDeBossEnQuotidien() { for (int i = 0; i < 200; i++) assertFalse(draw(ETOILES, DAILY, 3, seed(i)).map(ContractDraft::boss).orElse(false)); }
@Test void bossPossibleEnHebdo() { assertTrue(IntStream.range(0, 400).anyMatch(i -> drawWithBossChance(1.0, seed(i)).map(ContractDraft::boss).orElse(false))); }
@Test void exclutCiblesDejaTirees() { assertNotEquals("minecraft:iron_ingot", drawExcluding(Set.of("minecraft:iron_ingot"), onlyIronPool()).map(ContractDraft::target).orElse("")); }
@Test void emptyPoolGivesEmptySlotNotCrash() { assertTrue(ContractDrawer.draw(ContractPools.EMPTY, diff(), req(SEVE, DAILY, 1), new Random(1)).isEmpty()); }
@Test void deterministeAGraineEgale() { assertEquals(draw(SEVE, WEEKLY, 2, seed(7)), draw(SEVE, WEEKLY, 2, seed(7))); }
```
- [ ] **Step 2: Run** `./gradlew test --tests '*ContractDrawerTest'` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Contrats : tirage par Ordre, période et Acte"`

---

### Task 11: Contrats des joueurs, progression et récompenses

**Files:**
- Create: `contracts/model/Contract.java`, `contracts/model/ContractSummary.java`, `contracts/ContractsData.java`, `contracts/ContractService.java`, `contracts/tracking/ContractEvents.java`, `contracts/tracking/ExploreTicker.java`, `contracts/ContractsNetwork.java`, `client/contracts/ContractsClientPackets.java`
- Test: `gametest/contracts/ContractsGameTests.java`

**Interfaces:**
- Consumes: `ContractPoolCache.pools()`, `ContractDrawer`, `ResetClock`, `ActProvider.currentAct(server, uuid)`, `RewardScale`, `RewardPools`, `RewardGranter.grant`, `ReputationService.add`, `Guard.realPlayer`, `SkyzerData.get`, `SkyzerNetwork.channel("contracts", "1")`, `SkyzerToast` (M7, client), événements Forge : `PlayerEvent.ItemPickupEvent#getStack()/getOriginalEntity()`, `PlayerEvent.ItemCraftedEvent`, `PlayerEvent.ItemSmeltedEvent`, `LivingDeathEvent#getSource()`, `ItemTossEvent` et `LivingDropsEvent` (vérifier par `javap` leurs accesseurs avant d'écrire), `PlayerEvent.PlayerLoggedInEvent`.
- Produces:
  - `record Contract(UUID id, String category, ContractPeriod period, long periodKey, SkyzerOrder order, ContractType type, TargetKind kind, String target, long required, long progress, Difficulty difficulty, boolean boss, int act, List<Reward> rewards, boolean completed)` (NBT : `save()`/`load()` ; `rewards` encodées par le codec de M2).
  - `ContractsData extends SavedData` (`skyzer_beyond_contracts`) : par joueur : contrats courants, `rerollsToday` + `rerollDayKey`, `completedTotal`, `completedWeek` + `weekKey`.
  - `ContractService.get(MinecraftServer)` :
    - `List<Contract> contractsOf(ServerPlayer p)` — tire paresseusement ce qui manque pour la période courante (une seule fois par `periodKey` : un contrat d'une période passée est remplacé ; contrats manquants tirés avec `excludeTargets` = cibles déjà tirées pour ce joueur dans la période) ; les récompenses sont calculées au tirage (`RewardScale.lookup` → `eclats`, `xp`, `reputation` (type `reputation` de la tâche 13) + `RewardPools.roll(order, pool_rolls[period])`) ;
    - `void addProgress(ServerPlayer p, ContractType type, TargetKind kind, String id, long delta)` (ignoré si `!Guard.realPlayer(p)`) ; à `progress >= required` : `completed = true`, `RewardGranter.grant(p, rewards, "contracts:" + id)` dans le même appel, compteurs semaine/total, toast (`ContractToastPacket`) ;
    - `int deliver(ServerPlayer p, UUID contractId)` : retire au plus `required - progress` objets de l'id cible, non endommagés et non enchantés, puis `addProgress` ;
    - `ContractSummary summary(UUID player)` (`record ContractSummary(int active, int completedToday, int completedWeek)`) pour le F3 (M10, qui enregistre lui-même `contracts_active` → `summary(uuid).active()`, voir Écarts) : `active` = contrats de la période **courante** (toutes catégories) non terminés ; un contrat d'une période révolue ne compte pas ; `completedToday` = contrats terminés dont le `periodKey` quotidien est celui du jour ; `completedWeek` = compteur de la semaine courante (`weekKey`). **Lecture seule** : n'appelle pas `contractsOf`, ne tire rien, ne fait pas `setDirty()` ; joueur inconnu → `(0, 0, 0)` ;
    - horloge injectable `setClockForTest(Clock)`.
  - `ContractEvents` : récolte = ramassage (sauf entité-objet marquée `skyzer_beyond:no_harvest`, posée par `ItemTossEvent` et par `LivingDropsEvent` d'un joueur) + craft + cuisson ; chasse = mort par un joueur réel (projectiles compris) ; à `sceau.SceauAuthenticatedEvent` (M1, jamais `PlayerLoggedInEvent`) : `contractsOf` (tirage) + rappel en chat s'il reste des contrats.
  - `ExploreTicker` : toutes les `explore_check_interval_ticks`, joueurs ayant un contrat EXPLORE actif : biome, dimension, pièce de structure à la position (aucun chargement de chunk).

- [ ] **Step 1: Write the failing GameTests** (pools injectés par `ContractPoolCache.setForTest(ContractPools)`, horloge fixe)
  - `threeDailyAndThreeWeeklyOnePerOrder` (critère 27) : `contractsOf(p)` → 6 contrats ; 3 `DAILY` et 3 `WEEKLY` ; chaque période a exactement un contrat par `SkyzerOrder`.
  - `downtimeAcrossBoundaryDrawsOnce` : horloge avant la frontière → 6 contrats ; avancer de 2 jours ; `contractsOf` deux fois → les 3 quotidiens remplacés une seule fois (mêmes ids au second appel), hebdomadaires inchangés.
  - `harvestCountsPickupCraftSmelt` : contrat HARVEST `iron_ingot ×4` : ramassage de 2, cuisson de 2 → terminé, récompenses reçues une fois.
  - `tossedOrDeathDropsDoNotCountAsHarvest` : entité-objet marquée → aucun progrès.
  - `deliverConsumesOnlyNeeded` : DELIVERY `oak_log ×10`, 64 en inventaire → 54 restent, contrat terminé.
  - `huntIgnoresFakePlayer` : mort causée par un `FakePlayer` → 0.
  - `actLimitsTargets` : Acte 1 → aucune cible d'Acte > 1.
  - `summaryCountsActiveWithoutDrawing` (contrat F3 de M10) : joueur neuf → `summary == (0,0,0)` et `ContractsData` toujours sans entrée pour lui (aucun tirage) ; après `contractsOf` (6) et un contrat terminé → `(5, 1, 1)` ; horloge +2 jours sans appel à `contractsOf` → `active` ne compte plus les 3 quotidiens révolus (`3`), `completedToday == 0`.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement** ; toast côté client : `SkyzerToast.show(CONTRACT, Texts…("skyzer_beyond.contracts.toast.complete"), <libellé du contrat>, <icône>)`.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Contrats : contrats par joueur, progression, récompenses automatiques"`

---

### Task 12: Reroll

**Files:**
- Modify: `contracts/ContractService.java`
- Test: `ContractsGameTests#rerollRules`

**Interfaces:**
- Consumes: `RerollPricing`, `EconomyService.get(server).destroy(UUID, long, TxType.FEE, String)`, `Money.format`.
- Produces: `enum RerollResult { OK_FREE, OK_PAID, COMPLETED, UNKNOWN, INSUFFICIENT_FUNDS, NO_ALTERNATIVE }` ; `RerollResult reroll(ServerPlayer p, UUID contractId)` : refus si terminé ou inconnu ; prix = `priceOf(rerollsToday)` (compteur remis à 0 quand `rerollDayKey` ≠ clé quotidienne courante) ; prix > 0 → `destroy(…, TxType.FEE, "contracts:reroll:" + contractId)` qui doit réussir **avant** de remplacer le contrat ; nouveau tirage même Ordre/période, cible différente ; aucun tirage possible → `NO_ALTERNATIVE` et **remboursement** non nécessaire car le débit n'a lieu qu'après un tirage réussi (tirer d'abord, débiter, puis remplacer, le tout dans le même appel) ; `long nextRerollPrice(UUID player)` pour l'affichage.

- [ ] **Step 1: Write the failing GameTest** `rerollRules` : 1er reroll gratuit (`OK_FREE`, solde inchangé) ; 2e : solde 0 → `INSUFFICIENT_FUNDS`, contrat inchangé ; créditer 10,00 ⟡ → `OK_PAID`, solde 5,00 ⟡ (500 détruits) ; contrat terminé → `COMPLETED` ; jour suivant → `nextRerollPrice == 0`.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Contrats : reroll gratuit puis payant"`

---

### Task 13: Réputation (paliers, déblocages, types de récompense)

**Files:**
- Create: `contracts/reputation/{TierMath,ReputationUnlocks}.java`, `contracts/reward/{ReputationReward,TitleReward,CosmeticReward}.java`
- Test: `TierMathTest.java` ; GameTest `reputationUnlocksTitleAndCosmetic`

**Interfaces:**
- Consumes: `ReputationService.get(server)` (`get`, `add`, `tier`), `core.progress.ReputationTiers` (`set`, `thresholds`, `tierOf`), `ReputationChangedEvent`, `ReputationConfig`, `RewardTypes.register`.
- Produces:
  - `TierMath` (pur) : `static long[] thresholdsOf(List<Long> tierMins)` (retire le premier palier, dont le min doit valoir 0, sinon `IllegalArgumentException`) ; `static OptionalLong nextThreshold(long reputation, long[] thresholds)` (premier seuil > valeur).
  - Au chargement de `reputation.json` : `ReputationTiers.set(order, TierMath.thresholdsOf(mins))` pour chaque Ordre ; nom du palier = `tiers[ReputationService.tier(uuid, order)]`.
  - `ReputationUnlocks` : à `ReputationChangedEvent` (et à `sceau.SceauAuthenticatedEvent`), débloque titres et cosmétiques de tous les paliers atteints (`TitleService.unlock`, `CosmeticService.unlock`) ; message en chat au franchissement d'un palier (clé `skyzer_beyond.contracts.reputation.tier_up` « Vous êtes désormais %s de l'Ordre %s » / « You are now %s of the Order of %s »).
  - Types de récompense (`RewardTypes.register`) : `reputation` `{"order": "seve|engrenage|etoiles", "amount": 1..1000000}` → `ReputationService.add(uuid, order, amount, ref)` ; `title` `{"id"}` → `TitleService.unlock` ; `cosmetic` `{"id"}` → `CosmeticService.unlock`. Implémenter les méthodes de `Reward` selon M2.

- [ ] **Step 1: Write the failing tests**

```java
@Test void seuilsSansPremierPalier() { assertArrayEquals(new long[]{500, 2000}, TierMath.thresholdsOf(List.of(0L, 500L, 2000L))); }
@Test void premierPalierNonNulRefuse() { assertThrows(IllegalArgumentException.class, () -> TierMath.thresholdsOf(List.of(10L, 500L))); }
@Test void accordAvecM0a() { long[] t = TierMath.thresholdsOf(List.of(0L, 500L, 2000L)); assertEquals(0, ReputationTiers.tierOf(499, t)); assertEquals(1, ReputationTiers.tierOf(500, t)); assertEquals(2, ReputationTiers.tierOf(99999, t)); }
@Test void prochainSeuil() { assertEquals(OptionalLong.of(2000), TierMath.nextThreshold(600, new long[]{500,2000})); assertTrue(TierMath.nextThreshold(2000, new long[]{500,2000}).isEmpty()); }
```
  GameTest `reputationUnlocksTitleAndCosmetic` : `add(p, SEVE, 2000)` → `ReputationService.tier == 2`, `TitleService.unlocked(p)` contient `allie_seve` et `gardien_seve`, `CosmeticService.unlocked(p)` contient `particles_seve`.
- [ ] **Step 2: Run** JUnit puis GameTests — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: PASS / `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Ordres : paliers de réputation, déblocages, récompenses reputation/title/cosmetic"`

---

### Task 14: Titres dans le chat et le TAB

**Files:**
- Create: `contracts/profile/{ProfileData,TitleService,NameFormatEvents}.java`
- Test: GameTests `titleShownInDisplayName`, `titleStripsSectionSign`

**Interfaces:**
- Consumes: `PlayerEvent.NameFormat` (`getDisplayname()`, `setDisplayname(Component)`), `PlayerEvent.TabListNameFormat` (`getDisplayName()`, `setDisplayName(Component)`), `ServerPlayer.refreshDisplayName()`, `ServerPlayer.refreshTabListName()` (vérifiés par `javap`), `TitleDefinition`.
- Produces:
  - `ProfileData extends SavedData` (`skyzer_beyond_profile`) : par joueur : titres débloqués, titre actif, cosmétiques débloqués, particule active, cadre actif.
  - `TitleService.get(server)` : `void unlock(UUID, String id)` (id inconnu de `titles.json` : conservé, simplement non affiché) ; `Set<String> unlocked(UUID)` ; `boolean setActive(ServerPlayer p, @Nullable String id)` (doit être débloqué) ; `Optional<TitleDefinition> activeTitle(UUID)` ; après chaque changement : `refreshDisplayName()` + `refreshTabListName()`.
  - `NameFormatEvents` (`EventPriority.LOW`, après `ChatTabHandler` d'Erinium en `NORMAL`) : préfixe `[<titre>] ` (texte de la langue du joueur concerné `ServerPlayer.getLanguage()`, couleur `color`, `§` retiré) au nom reçu, dans le chat et le TAB.

- [ ] **Step 1: Write the failing GameTests**
  - `titleShownInDisplayName` : débloquer et activer `allie_seve` → `p.getDisplayName().getString()` commence par `[Allié de la Sève] ` (langue `fr_fr`) ou `[Ally of the Sap] ` (`en_us`) et contient le pseudo.
  - `titleStripsSectionSign` : titre de test `{"fr_fr":"§cRouge"}` → affichage `[cRouge] ` sans style rouge.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Ordres : titres par joueur dans le chat et le TAB, sans toucher Erinium"`

---

### Task 15: Cosmétiques (particules légères, cadre de profil, avatar en page)

**Files:**
- Create: `contracts/profile/{CosmeticService,CosmeticTicker}.java`, `contracts/profile/AvatarJson.java`, `client/profile/AvatarIcons.java`
- Modify (fichiers de kit fournis par M0b) : `assets/skyzer_beyond/html/kit/frames.css` (ajout des 3 classes de cadre), `assets/skyzer_beyond/html/kit/avatar.js` (ajout des 3 cadres à `Kit.AVATAR_FRAMES`)
- Create: `client/contracts/ContractsClientSetup.java` (`FMLClientSetupEvent` : `WebAvatars.setProvider(AvatarIcons::png)`)
- Test: GameTests `activeCosmeticMustBeUnlocked`, `avatarJsonCarriesFrame` ; JUnit `WebResourcesTest` (M0b, dont `avatarSansInjection`) relancé

**Interfaces:**
- Consumes: `ServerLevel.sendParticles(T, double, double, double, int, double, double, double, double)` (vérifié par `javap`), `CosmeticDefinition` ; de M0b : `client.web.WebAvatars.setProvider(Function<UUID, byte[]>)`, `WebPages.avatarUrl(UUID)`, `Kit.renderAvatar({uuid, frame, name}, size)`, `Kit.AVATAR_FRAMES`, `kit/frames.css` (`.avatar-frame`, `img.avatar`), cible de rendu hors écran de `ItemIcons` ; lire d'abord ces fichiers de M0b pour leurs noms exacts.
- Produces:
  - `CosmeticService.get(server)` : `unlock(UUID, String)`, `Set<String> unlocked(UUID)`, `boolean setActiveParticle(ServerPlayer, @Nullable String)`, `boolean setActiveFrame(ServerPlayer, @Nullable String)`, `Optional<String> frameOf(UUID)` (classe CSS).
  - `CosmeticTicker` : toutes les `cosmetic_interval_ticks`, pour chaque joueur avec une particule active, **non invisible, non spectateur** : `sendParticles(type, x, y + 1.0, z, count, 0.3, 0.5, 0.3, 0.0)` (seuls les `SimpleParticleType` sont acceptés au chargement de `cosmetics.json`).
  - Cadres (ajouts aux fichiers de kit de M0b, rien d'autre n'y change) : dans `frames.css`, `.frame-seve`, `.frame-engrenage`, `.frame-etoiles` — double hexagone (droit + tourné de 30°) autour de l'avatar, bordure de la couleur de l'Ordre, point doré central `#FAC775` (DA « Formes ») ; dans `avatar.js`, `Kit.AVATAR_FRAMES` = `["none", "frame-seve", "frame-engrenage", "frame-etoiles"]`. Un cadre est toujours ajouté **aux deux endroits** ; un cadre de `cosmetics.json` dont la classe `css` n'est pas dans cette liste est refusé au chargement (log, cosmétique ignoré).
  - **Données d'avatar** (contrat pour M6 trade, M12bis Panthéon et les écrans de M8) : `static JsonObject AvatarJson.of(MinecraftServer s, UUID player)` → `{"uuid": "<32 hex minuscules sans tirets>", "frame": "frame-seve" | "none", "name": <WebJson.text du dernier pseudo connu>}` (`frame` = `CosmeticService.frameOf(uuid)`, `"none"` sans cadre actif) ; un écran met cet objet dans son état (champ `avatar`, ou `avatar` de chaque entrée d'une liste) et la page l'affiche par `Kit.renderAvatar(avatar, 64)` de M0b.
  - **Tête du skin** : `client.profile.AvatarIcons.png(UUID) → byte[]` (PNG 64×64 ; appelé par le gestionnaire de M0b sur le fil client) : visage 8×8 + calque du chapeau, dessinés par `PlayerFaceRenderer.draw(GuiGraphics, ResourceLocation skin, int x, int y, int size)` (vérifier par `javap`) dans la même cible hors écran que `ItemIcons` ; skin = `Minecraft.getInstance().getConnection().getPlayerInfo(uuid).getSkinLocation()` si le joueur est connu du client, sinon `DefaultPlayerSkin.getDefaultSkin(uuid)` (serveur hors ligne : pas de requête Mojang) ; cache par UUID vidé à la déconnexion. Enregistré au setup client de M8 (`FMLClientSetupEvent`) par `WebAvatars.setProvider(AvatarIcons::png)`.
  - Consommateurs déclarés : `plaque_ordre` et panneau « Profil » de `contracts` (M8, tâche 18), écran de trade (**M6**), Panthéon (**M12bis**).

- [ ] **Step 1: Write the failing tests** : GameTest `activeCosmeticMustBeUnlocked` : `setActiveParticle(p, "particles_seve")` sans déblocage → `false` ; après `unlock` → `true`. GameTest `avatarJsonCarriesFrame` : sans cadre → `frame == "none"` et `uuid` = 32 hex minuscules ; `frame_seve` débloqué et activé → `frame == "frame-seve"` ; chaque `frame` rendu par `AvatarJson.of` figure dans `Kit.AVATAR_FRAMES` (liste lue dans `kit/avatar.js`).
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement** (ajouts aux deux fichiers de kit, `AvatarJson`, `AvatarIcons`, enregistrement du fournisseur).
- [ ] **Step 4: Run** `./gradlew test --tests '*WebResourcesTest'` puis `./gradlew runGameTestServer` — Expected: PASS (dont `avatarSansInjection` : classes de `frames.css` = `Kit.AVATAR_FRAMES`) ; `All N required tests passed`. L'affichage réel de l'avatar et de son cadre se vérifie en jeu à la tâche 19 (step 6).
- [ ] **Step 5: Commit** `git commit -m "Ordres : cosmétiques (particules légères, cadres de profil, avatar en page)"`

---

### Task 16: Classements `contracts_week` et `contracts_total`

**Files:**
- Create: `contracts/board/ContractLeaderboards.java`
- Test: GameTest `leaderboardsCountCompletions`

**Interfaces:**
- Consumes: `spawn.board.Leaderboards.register(String id, LeaderboardProvider p)`, `LeaderboardProvider.top(MinecraftServer, int n)` → `List<LeaderboardEntry(UUID, String name, long value)>` (M12bis, exécuté avant ce plan), `Leaderboards.ValueFormat.NUMBER`.
- Produces: `Leaderboards.register("contracts_week", …, ValueFormat.NUMBER)` (contrats terminés dans la semaine courante, `weekKey` comparé à la clé hebdomadaire courante) et `"contracts_total"` (total), triés décroissants, nom = dernier pseudo connu.

- [ ] **Step 1: Write the failing GameTest** `leaderboardsCountCompletions` : p1 termine 2 contrats, p2 1 → `top(server, 10)` de `contracts_week` = [p1:2, p2:1] ; semaine suivante → `contracts_week` vide, `contracts_total` inchangé.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Contrats : classements de la semaine et du total pour le Panthéon"`

---

### Task 17: Point d'extension « Contrats de la Cité » (M17)

**Files:**
- Create: `contracts/category/{ContractCategory,ContractCategories,DrawContext,OrdersCategory}.java`
- Modify: `contracts/ContractService.java`
- Test: `ContractCategoriesTest.java` ; GameTest `extraCategoryAddsContractsWhenUnlocked`

**Interfaces:**
- Produces (contrat à reprendre par M17) :
  - `interface ContractCategory` : `String id()` ; `boolean unlocked(ServerPlayer p)` ; `int count(ContractPeriod period)` ; `Optional<ContractDraft> draw(DrawContext ctx)` ; `LocalizedText title()`.
  - `record DrawContext(UUID player, int act, ContractPeriod period, SkyzerOrder order, Set<String> excludeTargets, RandomGenerator random, ContractPools pools)` — `order` = Ordre auquel la catégorie rattache le contrat (rotation Sève → Engrenage → Étoiles selon l'index du contrat dans la catégorie).
  - `ContractCategories.register(ContractCategory c)` (id unique, `IllegalArgumentException` sinon) ; `List<ContractCategory> all()` ; `OrdersCategory` (id `orders`, 1 par Ordre et par période : les 3 + 3 du cahier) enregistrée par M8.
  - `ContractService.contractsOf` tire pour chaque catégorie débloquée `count(period)` contrats en plus ; les récompenses d'une catégorie autre que `orders` suivent le barème de `rewards.json` section `"categories": {"<id>": {…même forme…}}` (absente = barème des Ordres).

- [ ] **Step 1: Write the failing tests** : JUnit `doublonRefuse` (`register` deux fois le même id → exception) ; GameTest `extraCategoryAddsContractsWhenUnlocked` : catégorie de test (`unlocked` vrai, `count(DAILY) = 2`) → 8 contrats au lieu de 6 ; `unlocked` faux → 6.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: PASS / `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Contrats : catégories extensibles (point d'entrée des Contrats de la Cité)"`

---

### Task 18: Écrans, onglet du livre, Tableau des Contrats et Plaque d'Ordre

**Files:**
- Create: `contracts/web/{ContractsScreen,PlaqueScreen}.java`, `contracts/block/*.java`, `contracts/ContractsContent.java`, `assets/skyzer_beyond/html/contracts/*`, `assets/skyzer_beyond/html/plaque_ordre/*`, `blockstates/tableau_contrats.json`, `blockstates/plaque_ordre.json`, `data/skyzer_beyond/loot_tables/blocks/{tableau_contrats,plaque_ordre}.json`
- Modify: `lang/en_us.json`, `lang/fr_fr.json`
- Test: GameTests `contractsScreenStateHasSixAndPrices`, `plaqueShowsOrderReputation`, `nonStaffCannotPlaceBoard`

**Interfaces:**
- Consumes: `BookTabs.register`, `BookTabs.decorate`, `BookTabs.pageOpener` (M7), `WebScreens.declare(String id, String... i18nPrefixes)`, `WebNet.open/push/patch`, `AvatarJson.of` (tâche 15) + `Kit.renderAvatar` / `kit/frames.css` (M0b, cadres d'Ordre ajoutés à la tâche 15), `WebActionRouter.register`/`registerOpen`, `WebSessions.current/pos`, `WebJson.item/text`, `Guard.near(p, dim, pos, 8.0)`, `ProtectedBlock` (`staffOnly()` → `true`), `OwnedBlockEntity`, `Ownership.canManage`, `Perms.has`, `Money.format`, `CosmeticService.frameOf`, `TitleService`, `ReputationService`, `ReputationConfig`.
- Produces:
  - `ContractsSetup` : `WebScreens.declare("contracts", "skyzer_beyond.contracts.ui.", "skyzer_beyond.order.", "skyzer_beyond.book.tab.")` (écran d'onglet : il affiche la barre `BookTabs`) et `WebScreens.declare("plaque_ordre", "skyzer_beyond.contracts.ui.", "skyzer_beyond.order.")` (ouvert sans `BookTabs.decorate`, pas de barre d'onglets). Ces pages ne lisent **aucune** autre clé : noms des paliers, titres, cosmétiques et cibles arrivent comme données (`LocalizedText` résolu côté serveur en `WebJson.text`, objets en `WebJson.item`).
  - Mises à jour : après `reroll`, `deliver`, `title.set`, `particle.set`, `frame.set`, et à chaque progression d'un contrat d'un joueur qui a `contracts` ou `plaque_ordre` ouvert, `WebNet.patch(p, "contracts", ContractsScreen.patchFor(p, changed))` (`static JsonObject ContractsScreen.state(ServerPlayer)` = état complet, `static JsonObject patchFor(ServerPlayer, Collection<UUID> changedContracts)` = seules parties changées, plus `reputation`/`profile`/`nextRerollPrice` s'ils ont changé ; même principe pour `PlaqueScreen`) ; les contrats sont donc un **objet indexé par id** de contrat dans l'état (`contracts: {"<uuid>": {…}}`, ordre par `order[]`), pas un tableau. État complet seulement à l'ouverture. Onglet `BookTabs.register("contracts", "contracts", 10)` + `WebActionRouter.registerOpen("contracts", BookTabs.pageOpener("contracts"))` ; écran `contracts` : état = Contrats par période et par Ordre (libellé, cible : objet par `WebJson.item`, entité/biome/structure/dimension par `WebJson.text` de leur nom traduit, progression, récompenses, difficulté, Acte), heure des prochaines réinitialisations, prix du prochain reroll (`Money.format` dans la langue du joueur), réputation par Ordre (valeur, palier, prochain seuil), catégories supplémentaires débloquées, panneau « Profil » (avatar du joueur `AvatarJson.of` entouré du cadre actif, titres et cosmétiques débloqués, actifs). Actions : `init`, `reroll {contract}`, `deliver {contract}`, `title.set {id|null}`, `particle.set {id|null}`, `frame.set {id|null}` — ids validés (UUID, `[a-z0-9_]{1,48}`).
  - `tableau_contrats` (`ContractsContent.TABLEAU_CONTRATS`, `ProtectedBlock` + `TableauContratsBlockEntity extends OwnedBlockEntity`, `facing`) : clic droit → `WebNet.open(p, "contracts", BookTabs.decorate(p, "contracts", état), pos)` ; pose réservée au staff (`staffOnly()`, mécanisme de M0a `ProtectedBlock.getStateForPlacement`) ; démontage staff seulement (`staffOnly()`).
  - `plaque_ordre` (`ContractsContent.PLAQUE_ORDRE`, propriétés `order` + `facing`, même protection) : clic droit → écran `plaque_ordre` : nom et emblème de l'Ordre, réputation du joueur, palier et barre vers le suivant, ce que chaque palier débloque (titres, cosmétiques, articles réservés si M4 le permet — voir Écarts), Contrats de l'Ordre du joueur (quotidien + hebdomadaire avec boutons Livrer/Reroll), avatar entouré du cadre actif (champ `avatar` = `AvatarJson.of(server, uuid)`, rendu par `Kit.renderAvatar(avatar, 64)` de M0b avec `frames.css`). Ouverture : `WebNet.open(p, "plaque_ordre", état, pos)` ; ses actions (`init`, `reroll`, `deliver`) lisent l'Ordre dans le blockstate à `WebSessions.pos(p)` après `Guard.near(p, dim, pos, 8.0)`, jamais dans le payload.
  - Clés de langue — natives : `block.skyzer_beyond.tableau_contrats` (« Tableau des Contrats » / « Contract Board »), `block.skyzer_beyond.plaque_ordre` (« Plaque d'Ordre » / « Order Plaque »), `skyzer_beyond.contracts.toast.complete` (« Contrat rempli » / « Contract fulfilled ») ; **pages** (sous les préfixes déclarés) : `skyzer_beyond.order.seve|engrenage|etoiles` (« Ordre de la Sève » / « Order of the Sap », « Ordre de l'Engrenage » / « Order of the Gear », « Ordre des Étoiles » / « Order of the Stars »), `skyzer_beyond.book.tab.contracts` (« Contrats » / « Contracts »), `skyzer_beyond.contracts.ui.*` dont `skyzer_beyond.contracts.ui.type.harvest|delivery|hunt|explore` (« Récolte/Harvest », « Livraison/Delivery », « Chasse/Hunt », « Exploration/Exploration »), `skyzer_beyond.contracts.ui.difficulty.easy|medium|hard`, `skyzer_beyond.contracts.ui.reroll_free` (« Reroll gratuit »/« Free reroll »), `skyzer_beyond.contracts.ui.reroll_paid` (« Reroll : %s »/« Reroll: %s »), `skyzer_beyond.contracts.ui.none` (« Aucun contrat disponible pour cet Ordre » / « No contract available for this Order »).
  - Pages : couleurs des Ordres de la DA, prix en or `#fbbf24` suivi de ⟡, texte de données par `textContent` uniquement.

- [ ] **Step 1: Write the failing GameTests**
  - `contractsScreenStateHasSixAndPrices` : l'état JSON de `contracts` contient 6 contrats et `nextRerollPrice == 0`.
  - `plaqueShowsOrderReputation` : plaque `order=engrenage`, réputation 600 → état `order == "engrenage"`, `reputation == 600`, `tier == "allie"`, `next == 2000`.
  - `nonStaffCannotPlaceBoard` : joueur sans permission → la pose est refusée (bloc absent).
  - `contractsProgressIsPatched` : écran `contracts` ouvert, `addProgress` de 2 sur un contrat → le patch (`ContractsScreen.patchFor(p, changed)`) ne contient que `contracts.<id>.progress` (et `completed` s'il change) ; fusion de l'état d'ouverture et du patch (classe de fusion de M0b) `==` `ContractsScreen.state(p)`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement** serveur, blocs, pages et clés.
- [ ] **Step 4: Run** `./gradlew test --tests '*WebResourcesTest' --tests '*LangParityTest'`, `./gradlew build` puis `./gradlew runGameTestServer` — Expected: PASS (toute clé de `html/contracts/*` et `html/plaque_ordre/*` couverte par les préfixes déclarés et présente en fr/en) ; BUILD SUCCESSFUL ; `All N required tests passed` (dont `disabledContractsAreInert` de la tâche 2, désormais complet).
- [ ] **Step 5: Commit** `git commit -m "Contrats : onglet du livre, Tableau des Contrats et Plaque d'Ordre"`

---

### Task 19: Vérification en jeu (verrou obligatoire)

- [ ] **Step 1: Verrou** selon `docs/LANCER.md` (ligne `SKYZER_BEYOND — M8 GameTests + runServer + client + copie du pack + essai shaders — <heure> — fin estimée <heure+120 min>`, rappel programmé).
- [ ] **Step 2: GameTests** `./gradlew runGameTestServer` — preuve : `All N required tests passed`.
- [ ] **Step 3: Critère 27** (`runServer` + `runClient`) : livre → onglet Contrats : 3 quotidiens + 3 hebdomadaires, un par Ordre ; `/skz contracts report` : ouvrir le fichier, vérifier qu'aucune cible du pool ne contient `creative`, qu'aucun objet de `brokenOnly` n'est dans le pool, qu'aucun biome hors des dimensions autorisées n'apparaît ; reroll gratuit puis payant (solde avant/après). Preuves : capture de l'onglet, extrait du rapport, lignes du journal des transactions (`FEE`).
- [ ] **Step 4: Critère 27 sur le pack complet** : copier `build/libs/skyzer_beyond-<ver>.jar` (+ Erinium) dans une **copie** de l'instance (jamais l'instance de Killian), lancer son serveur, `/skz contracts report` → relever les compteurs et la ligne « [Contrats] pools … collecte X ms, calcul Y ms » ; vérifier par `grep -i -E "creative|debug|spawn_egg" report-*.txt` que ces ids ne figurent que dans les exclusions.
- [ ] **Step 5: Critère 28** (exige M4) : article du Comptoir réservé à « Engrenage palier 1 » ; joueur à 0 → article absent ; `/skz` staff : donner 500 de réputation Engrenage (récompense `reputation` par `/skz chronicles force` d'une quête d'essai, ou commande de M0a si elle existe) → article visible. Preuve : deux captures. Si M4 n'est pas exécuté : noter le critère comme non vérifiable dans `tasks/todo.md`.
- [ ] **Step 6: Critère 58 (part Plaque)** : les trois Plaques affichent la réputation de chaque Ordre ; avatar (tête du skin) entouré du cadre actif sur la Plaque et dans le panneau « Profil » (sans cadre puis `frame_seve` activé) ; titre actif visible dans le chat et le TAB d'un second client (`runClient2`) ; particules visibles par l'autre joueur.
- [ ] **Step 6 bis: Shaders et échelle d'interface (§16, §14 bis)** : `./gradlew runClient -PwithShaders` (Embeddium + Oculus de M0b, shader `ComplementaryReimagined` **activé**) : onglet Contrats, Tableau des Contrats et une Plaque → pages lisibles, pas d'écran noir ; shaders actifs, `guiScale` **auto, 1, 2, 3, 4** : texte net, boutons Livrer / Reroll et onglets cliquables à l'endroit affiché, avatar et cadre nets (pixelisé sans flou). Preuve : une capture par réglage.
- [ ] **Step 7: Sans optionnels** : `./gradlew runServer -PsansOptionnels` → `Done (…)!`, pools construits.
- [ ] **Step 8: Libérer le verrou**, prévenir la file.

---

### Task 20: Mesures de performance (§17)

- [ ] **Step 1:** temps de collecte et de calcul des pools sur le pack complet (ligne de log de la tâche 19, step 4) — rapporter les valeurs mesurées.
- [ ] **Step 2:** temps de tirage : journaliser en `DEBUG` la durée de `contractsOf` lors d'un tirage complet (6 contrats) ; relever 10 valeurs (objectif « tirage instantané » : quelques millisecondes au plus, valeur mesurée et non supposée).
- [ ] **Step 3:** coût de l'`ExploreTicker` et du `CosmeticTicker` : Spark (`/spark profiler --timeout 60`) avec 2 joueurs dont un contrat EXPLORE actif et une particule active ; sinon `/forge tps` avant/après.
- [ ] **Step 4:** ouverture de l'onglet Contrats < 300 ms (10 mesures, méthode de M7 tâche 17).

---

### Task 21: Re-vérification au spawn, suivi, leçons, base de connaissances, commit

- [ ] **Step 0: Re-vérification au spawn (critère 58, part Plaques ; verrou obligatoire)** — le spawn de M12bis pose les blocs de ce plan d'après `reperes.json` : verrou selon `docs/LANCER.md` (ligne `SKYZER_BEYOND — M8 re-vérification au spawn — <heure> — fin estimée <heure+30 min>`, rappel programmé) ; `./gradlew runServer` sur un **monde neuf** + `runClient` ; au spawn : (a) les **3 Plaques d'Ordre** existent, chacune avec la bonne propriété `order` (F3 → blockstate ; comparer à la note de son repère « Plaque de l'Ordre (seve|engrenage|etoiles) ») ; (b) clic droit sur chacune → écran de **son** Ordre avec la réputation du joueur (donner 600 de réputation Engrenage par une récompense `reputation` d'une quête d'essai → la Plaque Engrenage affiche 600, palier `allie`, prochain seuil 2000 ; les deux autres 0) ; (c) le Tableau des Contrats ouvre l'onglet Contrats avec la barre d'onglets ; (d) un joueur non staff ne casse aucun des quatre blocs. Preuves : captures + lignes F3. Libérer le verrou, prévenir la file. Si M12bis n'est pas encore exécuté : noter « re-vérification au spawn à faire après M12bis » dans `tasks/todo.md` (critère 58 non coché).
- [ ] **Step 1:** `tasks/todo.md` : cocher M8, preuves, écarts (types `cosmetic`, services de profil, `ContractCategory`, `order` de la plaque pour M12bis, `AvatarJson.of` et cadres d'Ordre dans `Kit.AVATAR_FRAMES` pour M6 et M12bis, `summary` en lecture seule pour le F3 de M10), « Chantier de Killian : barèmes, pools de récompenses, paliers, titres, cosmétiques ».
- [ ] **Step 2:** `tasks/lessons.md` si piège rencontré.
- [ ] **Step 3:** `D:\BDC` : forme générale réutilisable (par exemple : lecture des recettes Mekanism dont `getIngredients` est vide ; encodage des features configurées pour trouver les blocs naturels ; composition de titre avec `NameFormat` en priorité basse), puis `python D:\BDC\outils\verifier.py`.
- [ ] **Step 4:** `git status`, `git add` des fichiers du plan, `git commit -m "M8 Contrats et Ordres : vérification en jeu et suivi"` ; `git push origin master` (dépôt public : relire le diff, aucun secret ni asset extrait d'un autre mod).

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| 3 par jour et 3 par semaine et par joueur, un par Ordre (§11.1) | 10, 11 (`threeDailyAndThreeWeeklyOnePerOrder`), 17 (`OrdersCategory`) |
| Tirés pour chaque joueur, selon l'Acte des Chroniques (§11.1) | 7 (Acte des cibles), 10, 11 (`actLimitsTargets`) ; source : M7 |
| Reroll 1 gratuit/jour puis payant croissant configurable (§11.1, §15) | 2, 9, 12 |
| Types récolte / livraison (§11.1) | 10, 11 |
| Chasse, pool de boss séparé (§11.1) | 6, 7, 10 |
| Exploration biome / dimension / structure (§11.1) | 6, 10, 11 (`ExploreTicker`) |
| Récompenses Éclats, XP, réputation, objets d'un pool serveur (§11.1) | 2 (`RewardScale`, `RewardPools`), 11, 13 |
| Réinitialisation quotidienne et hebdo à heure configurable, fuseau du serveur (§11.1) | 2, 9, 11 |
| Consultables dans le livre (§11.1) | 18 (onglet) |
| Bloc décoratif Tableau des Contrats au spawn (§11.1, §14 quater) | 1, 18 ; pose au spawn : M12bis |
| Pools construits au démarrage et à `/skz contracts rebuild`, en cache (§11.2, §17) | 8 |
| Listes noires objets, blocs, entités, biomes, structures, mods entiers, tags, regex (§11.2) | 2, 4 |
| Mots interdits configurables (§11.2) | 2, 4 |
| Objet obtenable en point fixe : loot bloc/entité/coffre, pêche, villageois, recettes tous types (Create, Mekanism…) (§11.2) | 5, 6, 8 |
| Recettes cassées ignorées (§11.2) | 5, 6, 8 |
| Mob trouvable : biome réellement généré d'une dimension autorisée, spawner de structure, boss invoqué (§11.2) | 6, 8 |
| Biome trouvable dans la source de biomes d'une dimension autorisée (§11.2) | 6, 8 |
| Dimension en liste blanche (§11.2) | 2, 6 |
| Structure présente dans les `structure_set` d'une dimension autorisée (§11.2) | 6, 8 |
| Difficulté par profondeur de recette / rareté, défauts + surcharges objet/mod (§11.2) | 2, 6 (`lootOnly`), 7 (`effectiveDepth`, `rareteReleveLaDifficulte`), 8 (rareté collectée) |
| Acte de l'objet par table mod → Acte (§11.2) | 2, 7 |
| Barème par Ordre, type, difficulté, pas de valeur économique calculée (§11.2) | 2, 11 |
| `/skz contracts report` (§11.2) | 8 |
| Tests unitaires du filtre sur `dumpcontent` (§11.2, §18) | 3-7 |
| Réputation par joueur et par Ordre, paliers configurables (§11.3) | 2, 13 |
| Gagnée par les Contrats et par des quêtes des Chroniques (§11.3) | 11 ; type `reputation` (13) utilisable dans M7 |
| Débloque articles réservés du Comptoir (§11.3, §7.2) | 13 (paliers) ; affichage au Comptoir : M4 ; vérif. 19 step 5 |
| Débloque titres, cosmétiques (§11.3) | 13 |
| Titres dans chat / TAB via Erinium ou extension, pas de Mixin, pas d'annulation de `ServerChatEvent` (§11.4) | Décisions, 14 |
| Cosmétiques : particules légères, cadre de profil **dans les GUI** (§11.4) | 15 (`AvatarJson`, `AvatarIcons` via `WebAvatars.setProvider`, cadres dans `frames.css` + `Kit.AVATAR_FRAMES` ; route et kit : M0b), 18, 19 (step 6) ; consommateurs M6 (trade), M12bis (Panthéon) |
| F3 « Contrats en cours » (contrat §3 ARCHITECTURE, M10) | 11 (`summary` lecture seule, `summaryCountsActiveWithoutDrawing`) ; fournisseur `contracts_active` enregistré par M10 |
| Interrupteur `enabled` (§15) | 2 (effet + `disabledContractsAreInert`), 18 |
| Différences plutôt qu'états complets (§16) | 18 (`WebNet.patch`, `contractsProgressIsPatched`) |
| Pages traduites depuis `lang`, préfixes déclarés par écran (§14 bis) | 18 (`WebScreens.declare`, `WebResourcesTest`) |
| Compatible Embeddium + Oculus avec shaders, échelle auto (§14 bis, §16) | 19 (step 6 bis) |
| Plaque d'Ordre (§14 quater) : réputation, palier, déblocages, Contrats de l'Ordre | 1, 18 |
| Types de récompense `reputation`, `title` (contrat §3.11) | 13 |
| Classements `contracts_week`, `contracts_total` (contrat §3.16) | 16 |
| Point d'extension « Contrats de la Cité » (§14 ter → M17) | 17 |
| Équilibrage par fichiers d'exemple (§0.2 bis) | 2, 21 |
| JSON invalide signalé sans écrasement (§15) | 2 |
| Serveur autoritaire, faux joueurs exclus (§16) | 11, 12, 18 |
| Mesures (§17) | 20 |
| Visuels validés par Killian (§0.2 bis) | 1 |
| **Critère 27** | 8, 11, 12, 19 (steps 3-4) |
| **Critère 28** | 13, 19 (step 5, avec M4) |
| Critère 58 (part Plaque d'Ordre) | 18, 19 (step 6), 21 (step 0, re-vérification au spawn) |
