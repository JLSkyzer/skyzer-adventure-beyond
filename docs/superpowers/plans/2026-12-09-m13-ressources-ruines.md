# M13 — Ressources skyzéennes, Ruines et Sentinelles Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ajouter la Sève cristallisée (géodes de l'Overworld) et la Fusionite (minerai, brute, raffinée) avec leurs tags Forge, trois familles de Ruines skyzéennes en plusieurs tailles (`.schem` posés par `SchemStructure`, coffres compatibles Lootr, énigmes, un grand complexe par famille avec l'emplacement de l'arène du Gardien), et quatre Sentinelles GeckoLib neutres puis hostiles aux pilleurs.

**Architecture:** `world` (`SkyzerMaterials`, `WorldSetup`, géode), `world.ruin` (marqueurs des Ruines, porte à Sève, suivi exploration / pillage en `SavedData`, source de rumeur), `world.entity` (`SkyzerGeoEntity` commune, `ai.TickThrottle`), `world.sentinel` (quatre automates et leur IA à cadence fixe). Les Ruines sont **des données** : `.schem` générés par un script Python versionné (`structures/ruines/outils/ruines_gen.py`) et validés par Killian, déclarés en `worldgen/structure` de type `skyzer_beyond:schem` (M12bis) avec `structure_set`. Coffres, Sentinelles et cœur d'arène sont des **marqueurs** (`Metadata.SkyzerMarqueurs` du `.schem`) servis par `schem.SchemMarkers` (M12bis).

**Tech Stack:** Forge 47.4.20, worldgen par données (configured/placed feature `minecraft:geode`, biome modifiers Forge `forge:add_features`, `structure`, `structure_set` avec `exclusion_zone`), GeckoLib 4.8.6, Lootr 0.7.35 (dans le pack, jamais importé), Create 6.0.8 et Mekanism 10.4.16 (recettes JSON conditionnelles), JUnit 5, GameTests, Python (`structures/…/outils`), Blockbench (skills `blockbench-*`).

**Spec:** `CAHIER_DES_CHARGES.md` §14 ter (« Ressources skyzéennes », « Ruines skyzéennes », « Sentinelles »), §14 quater (« toutes les structures en `.schem` »), §15, §16, §17, §18 n° 41 ; contrat `docs/ARCHITECTURE.md` §3.15, §3.16 (`RumorSources`), §3.17 (`world.SkyzerMaterials`, `world.entity.SkyzerGeoEntity`, `codex.CodexItems.fragment`).

**Dépendances:** M0a (`ModRegistries` : `BLOCKS`, `ITEMS`, `ENTITY_TYPES`, `FEATURES`, `SOUNDS` ; `SkyzerServerConfig`, `SkyzerData`, `Texts`, `ProtectedBlock`, `core.command.SkzRoot`, `DataDir.installDefaults` + `defaults/skyzer_beyond/index.txt`, `TestPlayers`), M12bis (`SchemStructure` et son codec `pieces`/`height`/`terrain`/`avoid_other_structures`, `SchemReader`, `SchemPlacer`, `PlaceSettings`, `SchemMarkers.register(String, SchemMarkerHandler)`, convention `SkyzerMarqueurs` (`Type`, `Pos`, `Data`), `RumorSources`/`RumorSource`/`Rumor`, `RumorText.sector/roundTo`, `ZoneService.hasFlag`), M9 (règle par défaut de `config/skyzer_beyond/codex_loot.json` sur `skyzer_beyond:chests/**` : les fragments du Codex arrivent dans nos coffres **sans code ici** ; Lootr à l'exécution de développement ajouté par M9 Tâche 4), M12bis aussi pour `world.entity.SkyzerGeoEntity` et `world.entity.ai.TickThrottle` (Tâche 16 de M12bis) ; M2 (recette `data/skyzer_beyond/recipes/borne.json`, Tâche 8), M4 (ids `terminal_commande` et `shipping_terminal`, Tâche 9), M7 (format de quête, chapitre `prologue` des défauts, GameTest `demoDefinitionsLoadWithoutError`, Tâche 15) — tous trois exécutés avant M13 et modifiés par la Tâche 1 bis ; M15 (exécuté après : poignée du marqueur `arena_core`, Boussole de résonance — rien de M15 n'est appelé par le code de M13). Consommateurs : M14 (tags `skyzer_beyond:ruins` et `skyzer_beyond:sentinels`, `SkyzerGeoEntity`, Sève cristallisée), M15 (tags `guardian_complexes*`, marqueur `arena_core`, Fusionite), M16 (ids des Sentinelles, Fusionite et ses tags ; M16 ajoute `lunar_fusionite_ore` au tag `forge:ores/fusionite`).

**Critères §18:** 41 (et 36 pour le démarrage sans erreur).

## Global Constraints

- Toutes les Ruines en Sponge `.schem` posées par `SchemStructure` (M12bis) ; **pas** de gabarits `.nbt` ni de jigsaw (§14 quater, plus précis et plus récent, l'emporte sur la mention « gabarits NBT par jigsaw » du §14 ter — décision ci-dessous).
- Chaque Ruine est **conçue par l'agent** avec les blocs du pack (vanilla, Create, Botania, Ad Astra, et ceux du mod) et passe par un **aperçu 3D validé par Killian** avant intégration (`rendu.py` + `viewer_template.html`). Les assets extraits (`assets_blocs`, atlas, aperçus qui embarquent leurs textures) ne sont **jamais** commités.
- Coffres : `minecraft:chest` avec table de loot `skyzer_beyond:chests/ruins/<famille>/<taille>` (Lootr les convertit, à vérifier en Tâche 8) ; fragments du Codex fournis par la règle de M9 ; jamais de coffre pré-rempli d'objets.
- Sentinelles : n'apparaissent **que** dans les Ruines (aucun biome modifier, aucune règle d'apparition naturelle) ; IA sans recherche de chemin à chaque tick (`TickThrottle`, recalcul ≥ 20 ticks) ; inactives sans joueur à 48 blocs.
- `SkyzerGeoEntity`, `TickThrottle` : fournis par **M12bis** (Tâche 16, propriétaire unique), consommés sans modification.
- Ids de structure : `skyzer_beyond:ruins/<famille>/<taille>` avec familles `seve`, `engrenage`, `etoiles` et tailles `small`, `medium`, `complex`.
- Fréquences et tailles : **propositions** (§14 ter), toutes configurables par datapack (JSON de `structure_set` et `placed_feature`).
- Tout texte visible : clés `en_us` + `fr_fr`. Lancement de Minecraft uniquement par `docs/LANCER.md`.
- Commits en français, seulement les fichiers modifiés ; **commit puis `git push origin master` après chaque tâche vérifiée** (dépôt public `origin`, `https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : chaque étape « commit » ci-dessous est suivie du push.

## Décisions [à toi]

| Sujet | Décision | Raison |
|---|---|---|
| Forme de la Sève | **Géodes** (pas de veines) : cœur `sap_crystal_block`, bourgeonnants `budding_sap_crystal`, grappes `small/medium/large_sap_bud`, `sap_crystal_cluster` → objet `sap_crystal` | Le cahier laisse le choix ; la géode lit « Sève cristallisée » d'un coup d'œil, et réutilise le comportement vanilla de l'améthyste |
| Rareté de la géode | `rarity_filter` 1 chunk sur **64** (améthyste vanilla : 24), Y uniforme **-16..40**, biomes `#minecraft:is_overworld` | « Rare, profondeur moyenne » |
| Fusionite dans l'Overworld | **Seulement** dans les Ruines d'Étoiles (blocs `fusionite_ore` posés dans les `.schem` + objets en coffre) ; la lune (M16) a `lunar_fusionite_ore` | Cahier : « minerai rare de la lune et des Ruines d'Étoiles » |
| Raffinage | Aucune recette de fusion au four : la Fusionite raffinée vient du Noyau de Fusion (M15) ; ici seulement concassage Create et enrichissement Mekanism du minerai → brute | « raffinée par le Noyau de Fusion » |
| Assemblage des Ruines | Plusieurs `.schem` par famille et taille, tirés au hasard (`pieces` à places fixes de `SchemStructure`) ; pas de jigsaw | §14 quater |
| Tailles et fréquences | `small` : spacing 36 / separation 12 ; `medium` : 72 / 28 ; `complex` : 640 / 220 (≈ 1 par région de 10 km², « unique par région ») ; `exclusion_zone` contre `minecraft:villages` (8 chunks) ; `avoid_other_structures` tous ensembles hors `skyzer_beyond`, rayon 3 chunks | Rare, sans chevauchement (critère 41) |
| Biomes | Sève : `#minecraft:is_forest`, `#minecraft:is_jungle` ; Engrenage : `#minecraft:is_mountain`, `#minecraft:is_hill` (enfoui `below_surface`) ; Étoiles : `#minecraft:is_badlands`, `#forge:is_desert`, `#minecraft:is_mountain` (sommets) — tags de biome du mod `skyzer_beyond:has_structure/ruins_<famille>` | Familles du §14 ter |
| Pillage | Une Ruine est **pillée par un joueur** quand il ouvre un de ses coffres-marqueurs ou casse un bloc de son emprise (hors Sentinelle) ; ses Sentinelles deviennent hostiles **envers ce joueur** (et son équipe FTB Teams si présente) pour toujours, et l'alerte de la Ruine dure 600 ticks pour les Sentinelles proches | « Neutres tant qu'on ne pille pas » |
| Explorée | Un joueur est entré dans l'emprise (contrôle toutes les 40 ticks) | Rumeur « ruine non explorée » |
| Sentinelles (4) | `sentinel_warden` (mêlée), `sentinel_sapcaster` (rayon de Sève), `sentinel_drone` (essaim de 3-5), `sentinel_colossus` (rare : grands complexes seulement) | « 2 à 4 automates » |
| Boussole de résonance | Objet possédé par **M9** (Codex), recherche d'arène par le localisateur de **M15 (Tâche 7)** ; M13 fournit les tags `guardian_complexes*` qu'elle cherche | Un seul propriétaire par id |
| « Ruine restaurée » | Définie par M14 (`RuinRestoredEvent`) ; M13 ne publie pas d'événement de restauration | Coordination entre plans |

## Review Focus

1. **Ruine générée dans un chunk au bord d'une structure d'un autre mod** (When Dungeons Arise, YUNG's…) → attendu : aucune pièce ne chevauche (évitement à 3 chunks de tout départ d'ensemble étranger) ; vérifié par `RuinOverlapCheck` en jeu (Tâche 15).
2. **Lootr ne convertit pas les coffres posés par `SchemPiece`** (il ne s'accroche peut-être qu'aux pièces vanilla) → attendu : la Tâche 8 l'établit par un essai ; repli : le marqueur pose directement `lootr:lootr_chest` (par son id de registre, sans importer Lootr) avec la même table de loot.
3. **Sentinelles en masse dans un grand complexe chargé sans joueur** → attendu : `aiStep` réduit à rien hors de 48 blocs d'un joueur ; mesuré (Tâche 16).
4. **Coffre ouvert par un faux joueur / un entonnoir** → l'entonnoir n'est pas un pillage (pas de joueur) ; un faux joueur (déployeur) l'est pour l'UUID du poseur ; documenté et testé (`RuinGameTests.entonnoirNePillePas`).
5. **Marqueur de Sentinelle dans un chunk généré loin de tout joueur** → l'entité est créée par la génération (persistante), pas de chargement de chunk forcé.

---

## Structure des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/world/
  WorldSetup.java  WorldConfig.java  SkyzerMaterials.java                         (T1)
  block/BuddingSapCrystalBlock.java                                                (T2)
  (entity/SkyzerGeoEntity.java, entity/ai/TickThrottle.java : fournis par M12bis, consommés)
  ruin/RuinMarkers.java  ruin/LootChestMarker.java                                (T8)
  ruin/SapDoorBlock.java  ruin/SapSocketBlock.java  ruin/SapSocketBlockEntity.java (T7)
  ruin/RuinKey.java  ruin/RuinTracker.java  ruin/RuinEvents.java                  (T10)
  ruin/RuinRumorSource.java  ruin/RuinLocator.java                                (T13)
  sentinel/SentinelBase.java  SentinelWarden.java  SentinelSapcaster.java  SentinelDrone.java  SentinelColossus.java
  sentinel/SentinelHostility.java  sentinel/SapBeam.java  sentinel/SentinelMarker.java (T12)
src/main/java/fr/eriniumgroup/skyzer/client/world/SentinelRenderers.java  SapBeamRenderer.java (T12)
src/main/resources/data/skyzer_beyond/
  worldgen/configured_feature/sap_geode.json  worldgen/placed_feature/sap_geode.json
  forge/biome_modifier/sap_geode.json                                             (T2)
  worldgen/structure/ruins/<famille>/<taille>.json  worldgen/structure_set/ruins_<famille>_<taille>.json (T9)
  tags/worldgen/structure/ruins.json  ruins/{seve,engrenage,etoiles}.json
  tags/worldgen/structure/guardian_complexes.json  guardian_complexes/{seve,engrenage,etoiles}.json
  tags/worldgen/biome/has_structure/ruins_{seve,engrenage,etoiles}.json            (T9)
  tags/entity_types/sentinels.json                                                 (T12)
  loot_tables/chests/ruins/<famille>/<taille>.json  loot_tables/blocks/*.json      (T1, T8)
  recipes/*.json                                                                   (T1)
  recipes/borne.json (M2, modifié)  recipes/terminal_commande.json  recipes/shipping_terminal.json (T1 bis)
src/main/resources/defaults/skyzer_beyond/chronicles/chapters/prologue/quests/prologue_seve.json (T1 bis)
src/main/resources/data/forge/tags/{blocks,items}/...                              (T1)
src/main/resources/assets/skyzer_beyond/schem/ruins/<famille>/<taille>_<n>.schem  (T6)
structures/outils_communs/rendu_lib.py   (T5 : cœur de rendu.py rendu réutilisable)
structures/ruines/outils/ruines_gen.py  structures/ruines/CONCEPTION.md  structures/ruines/apercus/ (T6)
```

---

### Tâche 1 : Matériaux skyzéens et tags Forge

**Files:**
- Create: `world/WorldSetup.java`, `WorldConfig.java`, `SkyzerMaterials.java` ; Modify: `SkyzerBeyond.java` (`WorldSetup.init(modBus)`), `SkyzerServerConfig` (`WorldConfig.define`)
- Create: blockstates, modèles, loot tables des blocs, `lang` (FR/EN) ; tags `data/forge/tags/blocks|items/ores/fusionite.json`, `gems/sap_crystal.json`, `raw_materials/fusionite.json`, `ingots/fusionite.json`, `storage_blocks/{sap_crystal,raw_fusionite,fusionite}.json`, `data/minecraft/tags/blocks/mineable/pickaxe.json`, `needs_iron_tool.json`, `needs_diamond_tool.json`
- Create: recettes `sap_crystal_block` (4 → 1, pas d'inverse : comme l'améthyste), `raw_fusionite_block` ⇄ 9 brute, `fusionite_block` ⇄ 9 raffinée ; `create/crushing/fusionite_ore.json` ; `mekanism/enriching/fusionite_ore.json` (condition `forge:mod_loaded` `mekanism`)
- Test: GameTest `WorldGameTests.tagsDesMateriaux`, `.minerauLacheBrute`

**Interfaces:**
- Produces (contrat §3.17) : `final class SkyzerMaterials` — `RegistryObject` publics : blocs `SAP_CRYSTAL_BLOCK`, `BUDDING_SAP_CRYSTAL`, `SMALL_SAP_BUD`, `MEDIUM_SAP_BUD`, `LARGE_SAP_BUD`, `SAP_CRYSTAL_CLUSTER`, `FUSIONITE_ORE`, `RAW_FUSIONITE_BLOCK`, `FUSIONITE_BLOCK` ; objets `SAP_CRYSTAL` (« Sève cristallisée » / « Crystallized Sap »), `RAW_FUSIONITE` (« Fusionite brute »), `REFINED_FUSIONITE` (« Fusionite raffinée ») + objets de bloc ; tags publics `TagKey<Item>` : `GEMS_SAP_CRYSTAL` (`forge:gems/sap_crystal`), `ORES_FUSIONITE` (`forge:ores/fusionite`), `RAW_FUSIONITE_TAG` (`forge:raw_materials/fusionite`), `INGOTS_FUSIONITE` (`forge:ingots/fusionite`) ; `static void register()` appelé par `WorldSetup`.
  - `fusionite_ore` : pierre skyzéenne sombre à veines violet-cyan, dureté 4,5, résistance 6, pioche de diamant, lâche 1 `raw_fusionite` (Fortune applicable, Silk Touch → bloc), lumière 3. Pas d'objet « Éclat » ni de recette qui en donne (§14 ter).
  - Recette de concassage Create (format lu dans `create-1.20.1-6.0.8.jar` : `type create:crushing`, `ingredients`, `processingTime`, `results` avec `chance`) : `fusionite_ore` → 1 `raw_fusionite` + 0,5 `raw_fusionite` + 0,75 `create:experience_nugget`, `processingTime` 300. Enrichissement Mekanism (format lu dans `Mekanism-1.20.1-10.4.16.80.jar` : `{"type":"mekanism:enriching","input":{"ingredient":{"tag":…}},"output":{…}}`) : `#forge:ores/fusionite` → 2 `raw_fusionite`.
- [ ] **Step 1 : GameTests qui échouent** : `tagsDesMateriaux` (`SAP_CRYSTAL` dans `forge:gems/sap_crystal`, `FUSIONITE_ORE` (objet) dans `forge:ores/fusionite`, `RAW_FUSIONITE` dans `forge:raw_materials/fusionite`, `REFINED_FUSIONITE` dans `forge:ingots/fusionite`) ; `minerauLacheBrute` (casser `fusionite_ore` avec une pioche de diamant par `Block.getDrops` → 1 `raw_fusionite`) ; `recettesChargees` (`RecipeManager` contient `skyzer_beyond:create/crushing/fusionite_ore`).
- [ ] **Step 2 :** `./gradlew runGameTestServer` (verrou) → FAIL. **Step 3 :** implémenter (textures provisoires unies jusqu'à la Tâche 3). **Step 4 :** → PASS ; `./gradlew build -PsansOptionnels` vert (la recette Mekanism est ignorée sans erreur : condition `forge:mod_loaded`).
- [ ] **Step 5 : commit** — `git commit -m "M13 : Sève cristallisée et Fusionite, tags Forge, recettes Create et Mekanism"`.

---

### Tâche 1 bis : la Sève dans les recettes de la Borne et des terminaux, et dans l'Acte I

Cahier §14 ter : la Sève cristallisée est « ingrédient de l'Acte I et des Bornes / terminaux ». M2, M4 et M7 sont exécutés **avant** M13 : cette tâche modifie leurs fichiers existants (lire leur état réel avant d'écrire ; ne rien changer d'autre).

**Files:**
- Modify: `src/main/resources/data/skyzer_beyond/recipes/borne.json` (M2 Tâche 8)
- Modify: `src/main/resources/data/skyzer_beyond/recipes/terminal_commande.json`, `recipes/shipping_terminal.json` (créées par M4 Tâche 9 ; y remplacer la seule clé réservée à la Sève, motif conservé)
- Create: `src/main/resources/defaults/skyzer_beyond/chronicles/chapters/prologue/quests/prologue_seve.json` ; Modify: `src/main/resources/defaults/skyzer_beyond/index.txt` (une ligne `chronicles/chapters/prologue/quests/prologue_seve.json`)
- Modify: GameTest M7 `demoDefinitionsLoadWithoutError` (le prologue passe de 8 à **9** quêtes ; seule assertion touchée)
- Test: GameTest `WorldGameTests.seveDansLesRecettes`, `.queteDeLaSeveSeCharge`

**Interfaces:**
- Consumes: recette M2 `borne.json` (établi 3×3, motif `["SGS","TCT","SPS"]`, `S = #forge:plates/brass`, `G = #forge:glass_panes`, `T = create:electron_tube`, `C = create:brass_casing`, `P = create:polished_rose_quartz` ; **case réservée à la Sève : la clé `G`**, seule occurrence) ; recettes M4 Tâche 9 `terminal_commande.json` (`["GEG","BCB","BPB"]`, `G = #forge:glass_panes`, `E = create:electron_tube`, `B = #forge:plates/brass`, `C = create:brass_casing`, `P = create:propeller`) et `shipping_terminal.json` (même motif, `P = create:chute`) ; **case réservée : la clé `G`** (deux coins du haut) ; recettes M5 des terminaux automatiques (`terminal_commande` / `shipping_terminal` + mécanisme : elles héritent de la Sève par leur terminal de base, non modifiées) ; format de quête M7 (Tâche 2 : `id`, `title`, `description`, `icon`, `x`, `y`, `dependencies`, `objectives`, `rewards`, objectif `item` `{tag, count, consume}`, récompense `eclats` en centimes) ; tag `forge:gems/sap_crystal` (Tâche 1).
- Produces (valeurs [proposé], équilibrage = Killian) :
  - `borne.json` : clé `G` → `#forge:gems/sap_crystal` (motif et autres clés inchangés).
  - `terminal_commande.json` et `shipping_terminal.json` : clé `G` → `#forge:gems/sap_crystal` (motif et autres clés inchangés).
  - Quête `prologue_seve` (chapitre `prologue`, groupe `acte_1`) : « La Sève sous la roche » / « The Sap Beneath the Stone », objectif `item` `#forge:gems/sap_crystal` ×4, `consume:false`, dépend de `prologue_seuil`, forme `hexagon`, couleur `#1D9E75`, icône `skyzer_beyond:sap_crystal`, récompense `eclats` 10,00 ⟡ (`1000`) ; description d'une phrase fr + en au ton des Chroniques (géodes de Sève en profondeur), écrite par l'exécutant. Position `x`/`y` à côté de `prologue_offrande` sans chevauchement.
- [ ] **Step 1 : GameTests qui échouent** : `seveDansLesRecettes` (pour chacun des ids `skyzer_beyond:borne`, `skyzer_beyond:terminal_commande`, `skyzer_beyond:shipping_terminal` : `RecipeManager.byKey` présent et au moins un `Ingredient` de la recette accepte `new ItemStack(SkyzerMaterials.SAP_CRYSTAL.get())`) ; `queteDeLaSeveSeCharge` (défauts copiés dans un dossier temporaire, `ChronicleRepository.reload()` → `LoadReport.errors().isEmpty()`, quête `prologue_seve` présente, objectif `item` dont le tag est `forge:gems/sap_crystal`, dépendance `prologue_seuil`).
- [ ] **Step 2 :** `./gradlew runGameTestServer` (verrou, `docs/LANCER.md`) → FAIL.
- [ ] **Step 3 :** modifier / créer les recettes et la quête ; ligne dans `index.txt` ; assertion « 9 quêtes » dans `demoDefinitionsLoadWithoutError`.
- [ ] **Step 4 :** → `All N required tests passed` (dont `aucuneRecetteNeProduitDEclat` de M2 et `demoDefinitionsLoadWithoutError` de M7, toujours verts).
- [ ] **Step 5 : commit** — `git commit -m "M13 : Sève cristallisée dans la Borne, les terminaux et l'Acte I"` puis `git push origin master`.

---

### Tâche 2 : Géodes de Sève

**Files:**
- Create: `world/block/BuddingSapCrystalBlock.java`
- Create: `data/skyzer_beyond/worldgen/configured_feature/sap_geode.json`, `placed_feature/sap_geode.json`, `forge/biome_modifier/sap_geode.json`
- Test: GameTest `WorldGameTests.bourgeonFaitPousser`, `.geodePosable`

**Interfaces:**
- Consumes: `BuddingAmethystBlock(Properties)` et `randomTick(BlockState, ServerLevel, BlockPos, RandomSource)`, `AmethystClusterBlock(int height, int aabbOffset, Properties)` (vérifiés par `javap`) ; feature `minecraft:geode` (format JSON vanilla 1.20.1 : `blocks{filling_provider, inner_layer_provider, alternate_inner_layer_provider, middle_layer_provider, outer_layer_provider, inner_placements, cannot_replace, invalid_blocks}`, `layers`, `crack`, …) ; biome modifier `forge:add_features` (`biomes`, `features`, `step`).
- Produces:
  - `BuddingSapCrystalBlock extends BuddingAmethystBlock` : `randomTick` — 1 chance sur 5, face au hasard, fait progresser `small_sap_bud` → `medium_sap_bud` → `large_sap_bud` → `sap_crystal_cluster` (même règle que l'améthyste, sur nos blocs) ; `PushReaction.DESTROY` ; ne lâche rien (même en Silk Touch).
  - Grappes : `AmethystClusterBlock(3,4)`, `(4,3)`, `(5,3)`, `(7,3)` ; lumière 1 / 2 / 4 / 5 ; `sap_crystal_cluster` lâche 4 `sap_crystal` à la pioche (2 sinon), table de loot calquée sur `amethyst_cluster` (`match_tool` `#minecraft:cluster_max_harvestables`).
  - `sap_geode.json` : `filling_provider` air, `inner_layer_provider` `sap_crystal_block`, `alternate_inner_layer_provider` `budding_sap_crystal`, `middle_layer_provider` `minecraft:calcite`, `outer_layer_provider` `minecraft:smooth_basalt`, `inner_placements` les 4 grappes, `use_alternate_layer0_chance` 0,083, `placements_require_layer0_alternate` true ; `placed_feature` : `rarity_filter` 64, `in_square`, `height_range` uniforme -16..40, `biome`.
- [ ] **Step 1 :** GameTests : `bourgeonFaitPousser` (bloc bourgeonnant entouré d'air, 2 000 appels de `randomTick` avec une graine fixe → au moins une grappe adjacente) ; `geodePosable` (`ConfiguredFeature` `sap_geode` placé par `place(level, generator, random, pos)` dans un bloc de pierre du gabarit → au moins un `sap_crystal_block`).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `git commit -m "M13 : géodes de Sève cristallisée"`.

---

### Tâche 3 : Textures et modèles des matériaux (validation de Killian)

**Files:** `assets/skyzer_beyond/textures/block/{sap_crystal_block,budding_sap_crystal,small_sap_bud,medium_sap_bud,large_sap_bud,sap_crystal_cluster,fusionite_ore,raw_fusionite_block,fusionite_block}.png`, `textures/item/{sap_crystal,raw_fusionite,refined_fusionite}.png`, modèles ; `structures/ruines/apercus/materiaux.html` (hors jar)

- [ ] **Step 1 :** lire `LORE_ET_DA.md` et les skills `blockbench-texturing`, `blockbench-minecraft-java`. Sève : vert `#1D9E75` / `#34d399` / `#059669`, translucide, reflets ; Fusionite : violet-cyan `#a855f7` → `#38bdf8`, brute terne, raffinée en lingot hexagonal à filet doré `#c9850a`. 16 × 16, style vanilla (contraste et ombrage comparables à l'améthyste et au diamant, vérifiés côte à côte dans l'aperçu).
- [ ] **Step 2 : validation bloquante par Killian** : `materiaux.html` (grille des textures à côté de leurs équivalents vanilla tirés de `assets_blocs`, non commité) et captures en jeu ; reprendre selon ses remarques.
- [ ] **Step 3 :** commit `"M13 : textures des matériaux skyzéens (validées par Killian)"`.

---

### Tâche 4 : vérifier `TickThrottle` et `SkyzerGeoEntity` (fournis par M12bis)

**Files:**
- Aucune création : `world/entity/ai/TickThrottle.java` et `world/entity/SkyzerGeoEntity.java` appartiennent à **M12bis** (Tâche 16, propriétaire unique) et ne sont ni recréés ni modifiés ici.

**Interfaces consommées (M12bis Tâche 16 — lire le code existant d'abord) :**
- `final class TickThrottle` : `TickThrottle(int intervalTicks)` ; `boolean ready(long gameTime)` (vrai au premier appel puis au plus une fois tous les `intervalTicks`) ; `void reset()`.
- `public abstract class SkyzerGeoEntity extends PathfinderMob implements GeoEntity` : cache GeckoLib, `protected abstract void registerAnimations(AnimatableManager.ControllerRegistrar)`, `getAnimatableInstanceCache()`, `static AttributeSupplier.Builder createAttributes()` (`Mob.createMobAttributes()` + vie 20, vitesse 0,25, `ATTACK_DAMAGE` 2, `FOLLOW_RANGE` 16).
- [ ] **Step 1 :** vérifier dans le code que les deux classes existent avec ces signatures. Absentes ou différentes → **STOP** : M12bis n'est pas exécuté (ou diverge) ; le signaler, ne pas les créer ici.
- [ ] **Step 2 :** rien à commiter.

---

### Tâche 5 : Outil de rendu `.schem` réutilisable (sans changer le spawn)

**Files:**
- Create: `structures/outils_communs/rendu_lib.py` (fonctions de `structures/spawn/outils/rendu.py` rendues importables : écriture `.schem` Sponge v2, export GLB texturé, lecture de `assets_blocs`)
- Modify: `structures/spawn/outils/rendu.py` (devient une fine couche : `main()` sous `if __name__ == "__main__"`, options `--gen <module>`, règle d'air fournie par le générateur, nouvelle option d'écriture des marqueurs dans `Metadata.SkyzerMarqueurs` et `SkyzerTerrain`)

**Interfaces:**
- Produces: `rendu_lib.write_schem(path, blocks: dict[(x,y,z)] -> str, origin_offset, air_rule: Callable[[x,y,z], bool], metadata: dict, markers: list[dict])` ; `rendu_lib.write_glb(path, blocks, assets_dir)` ; un générateur expose `build() -> (blocks, markers)` et `air_rule(x, y, z) -> bool`.
- [ ] **Step 1 : test de non-régression (doit passer avant et après)** : `python -I structures/spawn/outils/rendu.py <assets_blocs> <dossier temporaire>` puis `certutil -hashfile` (ou `python -c "import hashlib…"`) du `.schem` produit = SHA-256 de `structures/spawn/spawn_seuil_des_eveilles.schem` actuel. Noter le hash avant de toucher au code.
- [ ] **Step 2 :** refactoriser ; spawn : `air_rule` = règle actuelle (`wy >= 1 and in_oct(wx, wz, R_in)`), aucun marqueur écrit (le spawn n'en a pas).
- [ ] **Step 3 :** relancer → **même SHA-256** (preuve copiée dans le message de commit). Sinon, annuler le refactor et l'écrire dans le compte rendu.
- [ ] **Step 4 : commit** — `git add structures/outils_communs structures/spawn/outils/rendu.py` ; `"M13 : bibliothèque de rendu .schem partagée (spawn inchangé, SHA-256 identique)"`.

---

### Tâche 6 : Conception des trois familles de Ruines (validation de Killian)

**Files:**
- Create: `structures/ruines/outils/ruines_gen.py`, `structures/ruines/CONCEPTION.md`, `structures/ruines/reperes_ruines.json`
- Create (après validation) : `src/main/resources/assets/skyzer_beyond/schem/ruins/<famille>/<taille>_<n>.schem` (12 fichiers : `small_1`, `small_2`, `medium_1`, `complex_1` par famille)
- Create (hors git) : `structures/ruines/apercus/*.html`, `*.glb`

**Interfaces:**
- Consumes: `rendu_lib` (Tâche 5) ; `<instance>\.pourclaude\assets_blocs\index.json` et `dumpcontent\<modid>\*.json` (choix des blocs ; ne garder que des blocs présents dans le pack) ; `LORE_ET_DA.md`.
- Produces: `.schem` Sponge v2 (DataVersion 3465) avec `Metadata` : `SkyzerSolY` (couche du sol), `Nom`, `SkyzerTerrain` (`BEARD`, `BURIED` pour l'Engrenage, `ENCAPSULATED` pour les salles enterrées), `SkyzerMarqueurs` — types :
  - `loot_chest` `{table: "skyzer_beyond:chests/ruins/<famille>/<taille>", facing}` (Tâche 8) ;
  - `sentinel` `{kind: "warden"|"sapcaster"|"drone"|"colossus", count: n}` (Tâche 12) ;
  - `arena_core` `{family: "seve"|"engrenage"|"etoiles"}` — **un et un seul** par `complex_1`, au centre du sol de l'arène, avec une `minecraft:lodestone` à cette case dans le `.schem` (repère visible tant que la poignée de M15 n'existe pas) ; la poignée de ce marqueur est enregistrée **par M15** (`SchemMarkers.register("arena_core", …)`) qui pose `skyzer_beyond:arena_core[family=…]` ; tant que M15 n'existe pas, la lodestone reste et un avertissement unique est écrit (M12bis).
- Cahier de conception (à écrire dans `CONCEPTION.md`, proposition) :

| Famille | Taille | Emprise (x × y × z) | Contenu |
|---|---|---|---|
| Sanctuaires de la Sève (forêts, jungles) | small ×2 | ≈ 11 × 9 × 11 | autel envahi (mousse, `botania:livingrock`, feuilles, lianes), 1 coffre |
| | medium | ≈ 23 × 14 × 23 | nef à colonnes, bassin, 2 coffres, énigme : 3 leviers dans l'ordre → porte de pistons ; 2 `warden` |
| | complex | ≈ 61 × 30 × 61 | temple à hexagone central, jardins, porte à Sève, 4 coffres, 4 `warden` + 2 `sapcaster` + 1 `colossus`, **arène** circulaire de 25 blocs de diamètre |
| Ateliers de l'Engrenage (montagnes, sous-sol, à demi enfouis) | small ×2 | ≈ 13 × 8 × 13 | atelier effondré (`create:andesite_casing`, roues dentées décoratives, cuivre oxydé), 1 coffre |
| | medium | ≈ 25 × 16 × 25 | salle des machines (arbres de transmission Create **décoratifs non alimentés**), plaques de pression → trappe, 2 coffres, 1 essaim `drone` |
| | complex | ≈ 57 × 34 × 57 | forge enterrée, passerelles, porte à Sève, 4 coffres, `warden`, 2 essaims, 1 `colossus`, **arène** carrée 25 × 25 |
| Observatoires des Étoiles (hauteurs, déserts) | small ×2 | ≈ 9 × 14 × 9 | tour effondrée, lunette brisée (verre teinté violet, `ad_astra` si présent dans `dumpcontent`, sinon vanilla), 1 coffre, 2-4 `fusionite_ore` |
| | medium | ≈ 21 × 26 × 21 | observatoire à coupole, cadran au sol, énigme : leviers des « constellations », 2 coffres, `sapcaster` ×2, 6-10 `fusionite_ore` |
| | complex | ≈ 55 × 42 × 55 | citadelle stellaire, coupole effondrée, porte à Sève, 4 coffres, `sapcaster` ×3 + `drone` + `colossus`, **arène** sous la coupole (diamètre 25), filon de 12-20 `fusionite_ore` |

  Coffres et énigmes : les récompenses fortes (coffre du fond) sont derrière l'énigme ou la porte à Sève. Aucune redstone qui tourne en boucle (pas de coût au tick).
- [ ] **Step 1 :** écrire `ruines_gen.py` (un module par famille, paramètres de taille, variantes par graine fixe ; fonctions de construction maison, pas de copie de `spawn_gen.py` hormis l'usage de `rendu_lib`) ; générer les 12 `.schem` et leurs aperçus 3D (`viewer_template.html`).
- [ ] **Step 2 : validation bloquante par Killian**, famille par famille (chemins absolus des aperçus HTML, captures) ; reprendre selon ses remarques ; **ne rien copier dans `src/main/resources` avant son accord écrit**.
- [ ] **Step 3 :** copier les 12 `.schem` validés ; `SchemReaderTest` (M12bis) étendu par un test paramétré `ruinesSeLisent` : chaque fichier se lit, `SkyzerSolY` présent, chaque `complex_1` a exactement un marqueur `arena_core` avec la bonne famille, au moins un `loot_chest` par fichier.
- [ ] **Step 4 :** `./gradlew test` → PASS ; commit `"M13 : trois familles de Ruines (12 .schem validés par Killian) et leur générateur"` (sans `apercus/`).

---

### Tâche 7 : Porte à Sève et socle (énigme)

**Files:**
- Create: `world/ruin/SapDoorBlock.java`, `SapSocketBlock.java`, `SapSocketBlockEntity.java` ; modèles, textures (validées avec la Tâche 11), `lang`
- Test: GameTests `RuinGameTests.socleOuvreLaPorte`, `.porteIncassable`

**Interfaces:**
- Produces:
  - `SapSocketBlock` (`sap_socket`) : clic droit avec `sap_crystal` → consomme 1 cristal (sauf créatif), état `charged=true` pour 200 ticks (puis retombe), émet un signal de redstone 15 ; accepte aussi un signal de redstone entrant (énigmes à leviers) ; dureté −1 dans une Ruine (bloc posé par le `.schem`), cassable normalement s'il est posé par un joueur (propriété `natural`).
  - `SapDoorBlock` (`sap_door`, 3 × 4 blocs, bloc maître + parties) : s'ouvre (parties en `open=true`, sans collision) tant qu'un socle adjacent à son cadre (rayon 3) est `charged` ou qu'elle reçoit un signal ; se referme 40 ticks après ; incassable (`ProtectedBlock` de M0a, `staffOnly()`), résistance aux explosions 3 600 000.
- [ ] **Step 1-4 :** GameTests (`socleOuvreLaPorte` : cristal sur le socle → porte ouverte au tick suivant, fermée 240 ticks après ; `porteIncassable` : `destroyBlock` par un joueur de test → bloc présent) → FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `"M13 : porte à Sève et socle des énigmes"`.

---

### Tâche 8 : Coffres des Ruines (tables de loot, marqueur, compatibilité Lootr)

**Files:**
- Create: `world/ruin/RuinMarkers.java`, `LootChestMarker.java` ; `data/skyzer_beyond/loot_tables/chests/ruins/{seve,engrenage,etoiles}/{small,medium,complex}.json`
- Test: GameTest `RuinGameTests.coffreAvecTable`

**Interfaces:**
- Consumes: `SchemMarkers.register(String, SchemMarkerHandler)` (M12bis : `apply(WorldGenLevel, BlockPos, Rotation, CompoundTag, RandomSource)`), `RandomizableContainerBlockEntity.setLootTable(BlockGetter, RandomSource, BlockPos, ResourceLocation)` (vérifié), `ModList.get().isLoaded("lootr")`, `ForgeRegistries.BLOCKS.getValue(new ResourceLocation("lootr", "lootr_chest"))` (pas d'import Lootr : la classe `LootrChestBlockEntity extends ChestBlockEntity` — vérifié par `javap` sur `lootr-forge-1.20-0.7.35.94.jar` — donc `setLootTable` s'applique).
- Produces:
  - `RuinMarkers.register()` (appelé par `WorldSetup` sur `FMLCommonSetupEvent`) : `loot_chest`, `sentinel` (Tâche 12).
  - `loot_chest` : pose `minecraft:chest[facing=<facing tourné par la rotation>]` puis `setLootTable(table, seed)` ; **Suite B** (si l'essai échoue) : pose `lootr:lootr_chest` à la place quand Lootr est chargé.
  - Tables (propositions ; poids et quantités dans les JSON) : ressources de la famille (Sève : `sap_crystal` 1-4, graines, `botania:manasteel_ingot` rare ; Engrenage : `create:brass_ingot`, `create:andesite_alloy`, `create:precision_mechanism` rare ; Étoiles : `raw_fusionite` 1-3, `sap_crystal`, `ad_astra:desh_ingot` si présent dans `dumpcontent`), vanilla (or, fer, émeraudes, livres enchantés pour `medium`/`complex`) ; jamais d'Éclats ; les fragments du Codex viennent de la règle M9 sur `skyzer_beyond:chests/**` (0,08 par défaut ; `complex` : ajouter une règle, placée avant la règle générale, au fichier d'exemple de M9 `src/main/resources/defaults/skyzer_beyond/codex_loot.json` — `"tables": ["skyzer_beyond:chests/ruins/*/complex"]`, `"chance": 0.5`, `"collections": {"archives_skyzer": 1}` (M9 est exécuté avant ce plan)).
- [ ] **Step 1 :** GameTest `coffreAvecTable` (pose d'un `.schem` de test à un marqueur `loot_chest` par `SchemPlacer` → `ChestBlockEntity` dont `lootTable` = la table attendue).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS.
- [ ] **Step 5 : essai Lootr (décision)** — verrou ; `runClient` **avec Lootr** : Lootr est à l'exécution de développement depuis **M9** (Tâche 4 : `lootr_file` dans `gradle.properties`, `runtimeOnly` hors `-PsansOptionnels` ; ce plan ne modifie pas `build.gradle`) ; monde neuf, `/place structure skyzer_beyond:ruins/seve/small` puis ouvrir le coffre. **Critère** : l'icône Lootr apparaît (coffre converti, contenu par joueur) → Suite A, rien à changer. Sinon → Suite B (pose directe de `lootr:lootr_chest`), refaire l'essai. Noter la suite dans `tasks/todo.md` et les preuves (captures) dans `docs/verifications/m13-ruines.md`. Note BDC : Lootr 0.7.35 réécrit le NBT de ses conteneurs — ne pas s'appuyer sur un NBT maison dans le coffre.
- [ ] **Step 6 : commit** — `"M13 : coffres des Ruines (tables de loot, compatibilité Lootr)"`.

---

### Tâche 9 : Déclaration des structures, espacement, évitement, tags

**Files:**
- Create: `data/skyzer_beyond/worldgen/structure/ruins/<famille>/<taille>.json` (9), `worldgen/structure_set/ruins_<famille>_<taille>.json` (9)
- Create: tags de structure `ruins.json` (les 9), `ruins/seve.json`, `ruins/engrenage.json`, `ruins/etoiles.json`, `guardian_complexes.json` (les 3 `complex`), `guardian_complexes/seve.json`, `/engrenage.json`, `/etoiles.json` (**M13 est le propriétaire unique** de ces tags ; M14, M15 et M17 les consomment) ; tags de biome `has_structure/ruins_{seve,engrenage,etoiles}.json`
- Test: GameTests `RuinGameTests.structuresDeclarees`, `.placeStructurePose`

**Interfaces:**
- Consumes: codec `SchemStructure` (M12bis Tâche 6 : `pieces[{schem, offset, weight, slot}]`, `rotation`, `height{type, value}`, `terrain`, `avoid_other_structures{radius_chunks, all, sets}` + réglages communs `biomes`, `step`, `spawn_overrides`, `terrain_adaptation`) ; `structure_set` vanilla (`random_spread`, `spacing`, `separation`, `salt`, `exclusion_zone{other_set, chunk_count}`).
- Produces (valeurs proposées, configurables par datapack) :
  - `small` : `pieces` = `small_1` et `small_2` (poids égaux), `height` `surface` (Sève, Étoiles) / `below_surface` 6 (Engrenage), `terrain` `beard_thin` (Engrenage : `bury`) ; set `spacing` 36, `separation` 12.
  - `medium` : `medium_1` ; set 72 / 28.
  - `complex` : `complex_1`, `rotation` `random` ; set **640 / 220** ; `exclusion_zone` `minecraft:villages` 8.
  - Tous : `avoid_other_structures` `{radius_chunks: 3, all: true}` (refus si un départ d'un ensemble hors `skyzer_beyond` tombe à ≤ 3 chunks) ; `salt` distincts (`1311 0001` … `1311 0009`) ; `spawn_overrides` vides (aucune apparition naturelle de mobs propre à la structure).
  - Biomes : Sève `#minecraft:is_forest`, `#minecraft:is_jungle` ; Engrenage `#minecraft:is_mountain`, `#minecraft:is_hill` ; Étoiles `#minecraft:is_badlands`, `#forge:is_desert`, `#minecraft:is_mountain` — vérifier l'existence de `#forge:is_desert` dans `dumpcontent\forge\` (ou les tags du jar Forge) avant d'écrire, sinon `minecraft:desert` en liste explicite.
- [ ] **Step 1 :** GameTests : `structuresDeclarees` (les 9 ids existent dans `Registries.STRUCTURE`, le tag `skyzer_beyond:ruins` en contient 9, `guardian_complexes` 3, chaque sous-tag 1) ; `placeStructurePose` (commande `place structure skyzer_beyond:ruins/seve/small` exécutée dans le gabarit → au moins un coffre avec une table `skyzer_beyond:chests/ruins/seve/small` dans la boîte).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `"M13 : structures des Ruines, espacement, évitement des autres mods, tags"`.

---

### Tâche 10 : Suivi des Ruines (explorées, pillées)

**Files:**
- Create: `world/ruin/RuinKey.java`, `RuinTracker.java`, `RuinEvents.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/ruin/RuinKeyTest.java` ; GameTests `RuinGameTests.ouvrirUnCoffrePille`, `.entonnoirNePillePas`, `.entreeExplore`

**Interfaces:**
- Consumes: `StructureManager.getStructureWithPieceAt(BlockPos, TagKey<Structure>)`, `StructureStart.getChunkPos()`, `getBoundingBox()` (vérifiés), `PlayerInteractEvent.RightClickBlock`, `BlockEvent.BreakEvent`, `TickEvent.PlayerTickEvent`, `SkyzerData.get`, `TickThrottle`.
- Produces:
  - `record RuinKey(ResourceKey<Level> dim, ChunkPos start)` + codec ; `static Optional<RuinKey> RuinKey.at(ServerLevel, BlockPos)` (structure du tag `skyzer_beyond:ruins` contenant une pièce à cette position) ; `static Optional<BoundingBox> box(ServerLevel, RuinKey)`.
  - `RuinTracker` (`SavedData` `skyzer_beyond_ruins`, `setDirty()` à chaque mutation) : `boolean isExplored(RuinKey)`, `void markExplored(RuinKey)`, `boolean isPillager(RuinKey, UUID)`, `void markPillaged(RuinKey, UUID, long gameTime)`, `long alertUntil(RuinKey)`, `Set<RuinKey> explored()`.
  - Règles : ouverture d'un conteneur dont la position est dans une Ruine par un joueur (faux joueurs : UUID porté) → `markPillaged` ; cassage d'un bloc dans l'emprise → idem ; entonnoir / tube : aucun événement de joueur → rien ; entrée dans l'emprise (contrôle toutes les 40 ticks par joueur, seulement si le chunk du joueur contient une référence de structure du tag : `level.structureManager()` sur la position, pas de recherche par rayon) → `markExplored`.
  - Événement Forge publié : `world.ruin.RuinPillagedEvent(ServerLevel, RuinKey, ServerPlayer)` (M14 peut s'en servir ; « restaurée » reste à M14).
- [ ] **Step 1 :** `RuinKeyTest.codecAllerRetour` ; GameTests (ruine de test posée par `/place structure`, Tâche 9) : `ouvrirUnCoffrePille`, `entonnoirNePillePas` (entonnoir sous le coffre 100 ticks → `isPillager` faux pour tous), `entreeExplore`.
- [ ] **Step 2-4 :** FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `"M13 : suivi des Ruines explorées et pillées"`.

---

### Tâche 11 : Visuels des Sentinelles et des blocs d'énigme (Blockbench, validation de Killian)

**Files:** `assets/skyzer_beyond/geo/entity/sentinel_{warden,sapcaster,drone,colossus}.geo.json`, `animations/entity/sentinel_*.animation.json`, `textures/entity/sentinel_*.png`, modèle du rayon `textures/entity/sap_beam.png`, modèles et textures `sap_door`, `sap_socket` ; sources `.bbmodel` dans `assets_src/m13/` (commitées, non chargées) ; `structures/ruines/apercus/sentinelles.html` (hors git)

- [ ] **Step 1 :** lire les skills `blockbench-mcp`, `blockbench-modeling`, `blockbench-texturing`, `blockbench-animation`, `blockbench-minecraft-java` ; style commun : automates de pierre skyzéenne et cuivre, joints dorés `#c9850a`, œil à la couleur de la famille de leur Ruine (une texture par variante de couleur n'est pas nécessaire : couleur de l'œil par couche émissive teintée côté rendu).
  - `warden` (≈ 1,1 × 2,4) : bouclier-bras, animations `idle`, `walk`, `attack`, `dormant` (repli, yeux éteints), `wake`.
  - `sapcaster` (≈ 0,9 × 2,0) : bras-lentille, `idle`, `walk`, `charge`, `fire`, `dormant`, `wake`.
  - `drone` (≈ 0,5 × 0,5) : hélices, `fly`, `dive`.
  - `colossus` (≈ 2,6 × 5,0) : `idle`, `walk`, `slam`, `sweep`, `dormant`, `wake`.
  - Porte à Sève (cadre hexagonal, voile vert), socle (vasque à cristal).
- [ ] **Step 2 : validation bloquante par Killian** (captures face, 3/4, animations ; aperçu HTML) ; reprendre ; **pas d'intégration sans accord écrit**.
- [ ] **Step 3 :** commit `"M13 : modèles et animations des Sentinelles et des blocs d'énigme (validés par Killian)"`.

---

### Tâche 12 : Les quatre Sentinelles

**Files:**
- Create: `world/sentinel/SentinelBase.java`, `SentinelWarden.java`, `SentinelSapcaster.java`, `SentinelDrone.java`, `SentinelColossus.java`, `SentinelHostility.java`, `SapBeam.java`, `SentinelMarker.java`
- Create: `client/world/SentinelRenderers.java`, `SapBeamRenderer.java` ; `data/skyzer_beyond/tags/entity_types/sentinels.json` (les 4 ids ; **pas** `skyzer_beyond:sentinelle` du spawn) ; tables de loot `entities/sentinel_*.json` ; `lang`
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/sentinel/SentinelHostilityTest.java` ; GameTests `SentinelGameTests.*`

**Interfaces:**
- Consumes: `SkyzerGeoEntity`, `TickThrottle` (Tâche 4), `RuinTracker`, `RuinKey` (Tâche 10), `Mob.finalizeSpawn(ServerLevelAccessor, DifficultyInstance, MobSpawnType, SpawnGroupData, CompoundTag)`, `setPersistenceRequired()`, `ServerLevelAccessor.addFreshEntityWithPassengers(Entity)`, `WorldGenLevel.getLevel()` (vérifiés), GeckoLib (`triggerableAnim`, `AnimationController`).
- Produces:
  - `SentinelHostility` (pur) : `static boolean shouldTarget(boolean isPillager, boolean alertActive, boolean attackedBySelf, boolean creativeOrSpectator)` → vrai si non créatif/spectateur et (pillard ou s'il a frappé une Sentinelle) ; `alertActive` augmente seulement la portée de détection (16 → 32).
  - `public abstract class SentinelBase extends SkyzerGeoEntity` (publique : M17 l'étend pour ses gardiens de la Cité) : NBT `Home` (position d'apparition), `Ruin` (`RuinKey`, résolue paresseusement au premier tick serveur où le chunk est chargé) ; `requiresCustomPersistence` vrai, `removeWhenFarAway` faux ; **sommeil** : aucun joueur à 48 blocs (vérifié toutes les 40 ticks par `TickThrottle`) → `setNoAi(true)`, animation `dormant` ; réveil inverse (`wake`) ; cible relue toutes les 20 ticks (`TickThrottle(20)`) : joueur le plus proche dans la portée pour lequel `shouldTarget` est vrai ; retour au `Home` s'il s'en éloigne de plus de 24 blocs ; déplacement par `getNavigation().moveTo` **au plus toutes les 20 ticks** ; immunisé à la chute de 3 blocs ou moins, ne se noie pas, `canBeLeashed` faux ; ne ramasse rien ; n'est jamais créé par une apparition naturelle (aucune règle d'apparition enregistrée : `SpawnPlacements` non déclaré, et `MobSpawnEvent.FinalizeSpawn` annulé pour les types `NATURAL`/`CHUNK_GENERATION`).
  - Statistiques (propositions, dans `WorldConfig` section `sentinels`) :

| Id | Nom FR / EN | PV | Armure | Dégâts | Vitesse | Comportement | Butin |
|---|---|---|---|---|---|---|---|
| `sentinel_warden` | Sentinelle gardienne / Warden Sentinel | 40 | 8 | 7 | 0,24 | mêlée, bloque les projectiles de face (50 %) | 0-2 `sap_crystal`, 1-3 cuivre |
| `sentinel_sapcaster` | Sentinelle à Sève / Sapcaster Sentinel | 28 | 4 | 6 (rayon) | 0,22 | garde 8-14 blocs, charge 30 ticks puis **rayon** (`SapBeam` : lancer de rayon `level.clip` de 16 blocs, dégâts magiques, lent 2 s), recharge 80 ticks | 1-3 `sap_crystal` |
| `sentinel_drone` | Drone sentinelle / Sentinel Drone | 6 | 0 | 2 | vol 0,45 | groupe de 3-5 (le marqueur `sentinel{kind:drone,count}`), plonge sur la cible, `FlyingMoveControl`, retour au nid | 0-1 `create:iron_sheet` |
| `sentinel_colossus` | Colosse sentinelle / Sentinel Colossus | 180 | 14 | 16 | 0,2 | seulement dans `complex` ; `slam` (onde 4 blocs, recul) toutes les 120 ticks, `sweep` en mêlée ; résistance au recul 1,0 ; barre de boss locale (`ServerBossEvent`, joueurs à 32 blocs) | 1 `raw_fusionite`, 3-6 `sap_crystal` |

  - `SentinelMarker` (`sentinel`, poignée de la Tâche 8) : crée `count` (défaut 1) entités du type `kind` à la position du marqueur (+ jitter de 1 pour les drones), `finalizeSpawn(…, MobSpawnType.STRUCTURE, …)`, `setPersistenceRequired`, `Home` = position, `addFreshEntityWithPassengers` ; aussi utilisable par M16 (avant-postes lunaires) et M17.
- [ ] **Step 1 : tests qui échouent** : `SentinelHostilityTest` (`shouldTarget(false, true, false, false) == false`, `shouldTarget(true, false, false, false) == true`, `shouldTarget(true, true, false, true) == false`, `shouldTarget(false, false, true, false) == true`) ; GameTests : `neutreSansPillage` (joueur à 4 blocs d'une `warden` pendant 100 ticks → `getTarget() == null`), `hostileApresPillage` (`markPillaged` → cible ce joueur avant 40 ticks), `dortSansJoueur` (aucun joueur à 48 blocs → `isNoAi()` après 60 ticks), `rayonTouche` (`sapcaster` et joueur pillard en ligne de vue à 10 blocs → dégâts reçus avant 200 ticks), `pasDApparitionNaturelle` (`EntityType.spawn(..., MobSpawnType.NATURAL)` → `null` ou entité retirée), `marqueurCreeUnEssaim` (`sentinel{kind:drone,count:4}` → 4 drones).
- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter ; attributs par `EntityAttributeCreationEvent` ; rendus par `EntityRenderersEvent.RegisterRenderers` (client). **Step 4 :** PASS.
- [ ] **Step 5 : commit** — `"M13 : quatre Sentinelles des Ruines (neutres puis hostiles aux pilleurs)"`.

---

### Tâche 13 : Rumeur « ruine non explorée la plus proche »

**Files:**
- Create: `world/ruin/RuinRumorSource.java`, `RuinLocator.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/ruin/RuinLocatorTest.java` ; GameTest `RuinGameTests.rumeurNommeUneRuine`

**Interfaces:**
- Consumes: `RumorSources.register(RumorSource)`, `RumorSource.rumors(ServerLevel spawnLevel, BlockPos boardPos, RandomSource)`, `Rumor(String sourceId, Component vague, @Nullable Component precise, long preciseCostCents)`, `RumorText.sector`, `RumorText.roundTo` (M12bis Tâche 23) ; `ChunkGeneratorStructureState`, `RandomSpreadStructurePlacement.getPotentialStructureChunk(long seed, int cx, int cz)`, `spacing()`, `Structure.findValidGenerationPoint(GenerationContext)`, `StructureStates.of(ChunkGenerator)` (M12bis), `RuinTracker`.
- Produces:
  - `RuinLocator` : `static List<Candidate> cells(int originCx, int originCz, int spacing, int rings)` (pur : cellules de la grille de `random_spread` autour de l'origine, triées par distance) ; `Optional<Found> nearestUnexplored(ServerLevel level, BlockPos from, int maxRings)` : pour chaque cellule (anneaux 0..`maxRings` = 4), `getPotentialStructureChunk` puis vérification **sans générer** (`findValidGenerationPoint` évalue biome et hauteur par le générateur, comme `/locate`) ; saute les `RuinKey` de `RuinTracker.explored()` ; ordre : `small` puis `medium` (les `complex` restent à la Boussole) ; résultat mis en cache par jour.
  - `RuinRumorSource` (`id` = `ruin`) : une rumeur, `vague` = « On dit qu'une ruine de la <famille> dort vers le <secteur>, à environ <distance arrondie à 250> blocs », `precise` = secteur au degré arrondi à 15° + distance arrondie à 50 ; coût laissé au réglage du Tableau (M12bis).
- [ ] **Step 1 :** `RuinLocatorTest.cellulesTrieesParDistance` (origine (0,0), spacing 36, 1 anneau → 9 cellules, la première est (0,0)) ; GameTest `rumeurNommeUneRuine` (monde de test : la source rend 1 rumeur dont le texte contient une clé de famille ; une ruine marquée explorée n'est plus proposée).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `"M13 : rumeur de la ruine non explorée la plus proche"`.

---

### Tâche 14 : Commande de développement `/skz ruins`

**Files:** Create: `world/ruin/RuinCommands.java` ; Modify: `lang`

**Interfaces:**
- Consumes: `SkzRoot.literal().then(Commands.literal("ruins").requires(Perms.command("skz.ruins", false))…)` (nœud `skyzer_beyond.command.skz.ruins`).
- Produces: `/skz ruins info` (ruine sous le joueur : id, `RuinKey`, explorée, pilleurs) ; `/skz ruins reset` (oublie exploration et pillage de la ruine sous le joueur) ; `/skz ruins overlap <rayon en chunks>` (outil de la Tâche 15 : parcourt les chunks **déjà générés** du rayon, liste les `StructureStart` de chaque chunk par `level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS, false)` — `false` : aucun chargement de chunk non généré — et signale toute boîte d'une Ruine qui intersecte la boîte d'une structure d'un autre espace de noms).
- [ ] GameTest `ruinsInfoRepond` → implémenter → PASS ; commit `"M13 : commande /skz ruins (info, reset, overlap)"`.

---

### Tâche 15 : Vérification en jeu (critère 41)

**Files:** `docs/verifications/m13-ruines.md`

Procédure `docs/LANCER.md` (verrou ; ligne `SKYZER_BEYOND — runClient (M13 ruines) — <heure> — fin estimée <heure + 90 min>` ; rappel ; libérer à la fin). Essai sur une **copie** de l'instance du pack (tous les mods de structures présents) avec les jars du mod.

- [ ] **Génération** : monde neuf ; pour chaque famille, `/locate structure skyzer_beyond:ruins/<famille>/small`, `medium`, `complex` → trouvées ; s'y rendre, captures ; noter les graines et coordonnées.
- [ ] **Pas de chevauchement** : pré-générer un carré de 2 048 × 2 048 blocs (outil de pré-génération du pack s'il existe — Chunky — sinon trajet en spectateur) ; `/skz ruins overlap 64` → **0** chevauchement ; noter le nombre de Ruines rencontrées.
- [ ] **Coffres Lootr et fragments** : ouvrir 10 coffres de Ruines (icône Lootr) → au moins un fragment du Codex dans les `complex` (règle à 0,5) ; deux joueurs (`runClient2` sur la copie en serveur) → contenus indépendants.
- [ ] **Énigmes** : leviers et porte à Sève d'un `medium` et d'un `complex` fonctionnent.
- [ ] **Sentinelles** : neutres à l'arrivée, hostiles après ouverture d'un coffre ; endormies quand on s'éloigne ; colosse avec barre de boss ; aucune Sentinelle hors des Ruines après 3 nuits (`/execute if entity @e[type=#skyzer_beyond:sentinels]` comparé aux Ruines proches).
- [ ] **Géodes** : trouver une géode de Sève (pré-génération + spectateur, ou `/place feature skyzer_beyond:sap_geode`) ; minage des grappes.
- [ ] **Arène** : dans chaque `complex`, lodestone (ou `arena_core` si M15 existe) au centre de l'arène.
- [ ] Preuves dans `docs/verifications/m13-ruines.md` ; commit.

---

### Tâche 16 : Mesures (§17)

- [ ] **Coût de génération** (note BDC « Un gros modpack ne génère pas deux fois le même monde à graine égale » : comparer des **durées**, pas des contenus) : sur la copie du pack, même graine, même zone (carré de 41 × 41 chunks autour de (0, 0), pré-génération), avec et sans les `structure_set` des Ruines (datapack de test qui les désactive par `"replace"`), 3 essais chacun ; temps total noté tel quel (pas de moyenne présentée comme exacte s'il y a de la dispersion : noter les trois valeurs).
- [ ] **Sentinelles** : profileur `/debug start` 60 s près d'un `complex` chargé, joueur à 100 blocs (Sentinelles endormies), puis au cœur du complexe (éveillées) : temps des entités `skyzer_beyond:sentinel_*` relevé.
- [ ] **Géode** : aucun coût au tick hors des bourgeons (`randomTick` vanilla) — rien à mesurer au-delà du profil général.
- [ ] Reporter dans `docs/verifications/m13-ruines.md` ; commit.

---

### Tâche 17 : Suivi, leçons, base de connaissances, commit final

- [ ] `tasks/todo.md` : cocher M13 ; suite Lootr retenue (A/B) ; règle M9 `complex` ajoutée ou à reporter ; contenu narratif (noms et textes des Ruines au Codex) = chantier de Killian.
- [ ] `tasks/lessons.md` : pièges rencontrés.
- [ ] `D:\BDC` (lire `Accueil.md`, `Conventions.md`, chercher avant de créer) : forme générale de ce qui a été établi (ex. « Lootr convertit / ne convertit pas les coffres posés par un `StructurePiece` maison », avec la preuve de la Tâche 8 ; coût de génération mesuré) ; `python D:\BDC\outils\verifier.py`.
- [ ] Commit des seuls fichiers modifiés (`git status` avant) puis `git push origin master`.

---

## Écarts au contrat

1. **`SkyzerGeoEntity` et `TickThrottle`** : propriétaire unique M12bis (Tâche 16) ; ARCHITECTURE §3.17 mis à jour en conséquence.
2. **Marqueurs de `.schem`** (convention de M12bis) : types `loot_chest`, `sentinel` (poignées ici, réutilisables par M16/M17), `arena_core` (poignée de M15).
3. **Tags publics** : structure `skyzer_beyond:ruins` (+ `ruins/<famille>`), `skyzer_beyond:guardian_complexes` (+ `/seve`, `/engrenage`, `/etoiles`) ; entités `skyzer_beyond:sentinels` (4 Sentinelles des Ruines, sans la Sentinelle du spawn).
4. **`world.ruin.RuinPillagedEvent`** (nouveau, bus Forge) et `RuinTracker` ; la « ruine restaurée » reste à M14 (`RuinRestoredEvent`).
5. **Boussole de résonance** : attribuée à M13 par le cahier (§19) ; objet possédé par M9 (Tâche 6), localisateur par M15 (Tâche 7) ; M13 fournit ses tags.
6. **Règle de fragments des `complex`** : ajout d'une règle au fichier d'exemple de M9 (`src/main/resources/defaults/skyzer_beyond/codex_loot.json`, format `{"rules":[{"tables":[…],"chance":…,"collections":{…}}]}`).
7. **Jigsaw abandonné** au profit de `.schem` à places fixes (§14 quater).
8. **Fichiers d'autres plans modifiés (Tâche 1 bis)** : `borne.json` (M2, clé `G` → `#forge:gems/sap_crystal`), recettes des terminaux de M4 (clé `G` réservée par M4 Tâche 9), quête d'exemple `prologue_seve` ajoutée aux défauts de M7 et assertion de `demoDefinitionsLoadWithoutError` portée à 9 quêtes.

## Couverture du cahier

| Exigence (§14 ter sauf mention) | Tâche |
|---|---|
| Sève cristallisée : cristal de l'Overworld, géodes ou veines rares, profondeur moyenne | 1, 2 |
| Sève : ingrédient de l'Acte I, des Bornes et terminaux | 1 (objet et tag), **1 bis** (recettes `borne`, `terminal_commande`, `shipping_terminal` ; quête `prologue_seve` de l'Acte I ; GameTests) |
| Fusionite : minerai rare de la lune | M16 (`lunar_fusionite_ore`), 1 (objets, tags) |
| Fusionite : présente dans les Ruines d'Étoiles | 6, 8 |
| Fusionite raffinée par le Noyau de Fusion ; fusée, reliques, Messagers | M15, M16, M5 (objets fournis en 1) |
| Tags Forge (`forge:ores/…`, `forge:gems/…`) pour Create, Mekanism, AE2 | 1 |
| Pas de recette d'Éclats | 1, 8 (Global Constraints) |
| Textures validées | 3, 11 |
| Trois familles (Sève, Engrenage, Étoiles) et leurs biomes | 6, 9 |
| Plusieurs tailles par famille (petite fréquente → grand complexe rare) | 6, 9 |
| Structures déclarées par données ; `.schem` (§14 quater) au lieu de NBT/jigsaw | 6, 9 (décision) |
| Conception par l'agent avec les blocs du pack, aperçu 3D validé par Killian (§0.2 bis, CLAUDE.md) | 5, 6 |
| Coffres compatibles Lootr avec fragments du Codex et ressources | 8, 15 (+ M9) |
| Sentinelles dans les Ruines | 6, 12 |
| Énigmes simples : leviers, plaques, portes à Sève cristallisée | 6, 7 |
| Un grand complexe par famille, rare, unique par région, abrite l'arène du Gardien | 6, 9 (+ M15 `arena_core`) |
| Boussole de résonance | M9 Tâche 6 (objet) + M15 Tâche 7 (localisateur) ; tags fournis en 9 |
| Cohabitation avec les mods de structures : espacement, `exclusion_zone`, pas de chevauchement | 9, 14, 15 |
| Coût de génération mesuré (§17) | 16 |
| Sentinelles : 2 à 4 automates (mêlée, rayon de Sève, essaim de drones, colosse rare) | 11, 12 |
| Neutres tant qu'on ne pille pas, hostiles ensuite | 10, 12 |
| N'apparaissent que dans les Ruines | 12 |
| GeckoLib, modèles Blockbench validés (§14 ter, §0.2 bis) | 4, 11, 12 |
| `SkyzerGeoEntity` commune ; IA sans recherche de chemin à chaque tick (§3.17, §17) | 4, 12, 16 |
| RumorSource « ruine non explorée la plus proche » (§14 quater, Tableau des rumeurs) | 13 |
| Fréquences configurables (§14 ter) | 2, 9, 12 (`WorldConfig`, datapack) |
| Texte visible FR/EN | 1, 7, 12, 13 |
| Critère 41 | 8, 9, 15 |
| Critère 36 (partie M13) | 15 |
