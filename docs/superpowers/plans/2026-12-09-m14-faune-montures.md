# M14 — Faune, monture, compagnon, mini-boss errants : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Peupler l'Overworld de créatures nées de la Sève et de la Rupture (3 passives à ressources propres, 3 hostiles), ajouter une monture (le Planeur skyzéen, aussi utilisable entre les îles de la Cité Figée), un compagnon utile (le Glaneur) et 3 mini-boss errants, sans saturer les plafonds d'apparition du pack.

**Architecture:** `world.fauna` (créatures, ressources, modificateurs de biome, recensement), `world.mount` (Planeur), `world.companion` (Glaneur), `world.miniboss` (trois mini-boss, directeur d'apparition, suivi des ruines restaurées). Toutes les entités sont GeckoLib ; les mini-boss portent un `GuardianFight` (contrat de M15) pour la barre de vie, la mise à l'échelle et le butin par participant. Aucune IA ne recalcule un chemin à chaque tick (`TickThrottle` de M12bis).

**Tech Stack:** Forge 47.4.20 (Minecraft 1.20.1, mappings officiels, Java 17), GeckoLib 4.8.6, biome modifiers Forge (`forge:add_spawns`), Ad Astra 1.15.21 (tags d'entité), JUnit 5, GameTests Forge.

**Spec:** `CAHIER_DES_CHARGES.md` §14 ter (« Faune liée au lore », « Montures et compagnons », « Mini-boss errants », et « Déplacement entre les îles » de « La Cité Figée »), §17, §18 n° 47 ; contrat `docs/ARCHITECTURE.md` §3.17.

**Dépendances :** M0a (`core.command.SkzRoot`, `DataDir.installDefaults` et `defaults/skyzer_beyond/index.txt`, `SkyzerServerConfig`, `ModRegistries`, `SkyzerData`, `Perms`, `Texts`, `Guard`, `AtomicFiles`, `WorldPaths`) ; M12bis (`ZoneService.isProtected`) ; M12bis aussi pour `world.entity.SkyzerGeoEntity` et `world.entity.ai.TickThrottle` (Tâche 16) ; M13 (`world.SkyzerMaterials`, structures des Ruines, Sentinelles, tags `skyzer_beyond:ruins` / `skyzer_beyond:sentinels`, `world.ruin.RuinPillagedEvent`) ; **M15** (`world.guardian.GuardianFight`, `FightSettings`, `ScalingRule`, `GuardianPhases`, `AbilityClock`, `ApproxDirection`, `StarBolt`, reliques `bramble_thorn`, `rogue_core`, `herald_plume`) ; M9 (`codex.CodexItems.fragment(String, int)` — index à partir de 0, format des collections) ; M8 (fichier d'exemple `defaults/skyzer_beyond/titles/titles.json`, type de récompense `title`).

**Critères §18 :** 47.

**GuardianFight [à trancher dans le brief] :** **réutilisé, défini par M15**, conformément à ARCHITECTURE §3.17 ; M15 s'exécute donc **avant** M14. Les mini-boss n'ajoutent rien au contrat.

## Global Constraints

- Minecraft 1.20.1, Forge **47.4.20** exactement, Java 17, mappings `official` ; aucune signature 1.21 ni NeoForge (§16).
- `mod_id` `skyzer_beyond`, paquet `fr.eriniumgroup.skyzer` ; identifiants de code en anglais, commentaires, Javadoc et commits en français.
- Tout texte visible par clé présente dans `en_us.json` **et** `fr_fr.json`.
- Aucune classe `net.minecraft.client.*` hors de `client.*` (garde `IsolationTest`) ; rendus GeckoLib dans `client.world.*`.
- Ajout de faune **par biome modifiers, poids faibles** ; toutes les fréquences configurables (§14 ter) ; section de config avec `enabled`.
- IA des créatures : aucune recherche de chemin à chaque tick (§17) — `MeleeAttackGoal` vanilla (qui recalcule souvent) interdit ; repath au plus toutes les 20 ticks par `TickThrottle` ; vols par `MoveControl` direct, sans navigation.
- Objets remis à un joueur : jamais `Inventory.add` sans contrôle ; le butin des mini-boss passe par `GuardianFight.finish` (inventaire puis courrier).
- Visuels : Blockbench (skills `blockbench-*`), DA `LORE_ET_DA.md`, **aperçu validé par Killian avant intégration** ; si le serveur MCP Blockbench ne répond pas, s'arrêter et le signaler.
- Tout lancement de Minecraft suit `docs/LANCER.md` (verrou, heure de fin, rappel) ; lire `All N required tests passed` dans `run-gametest/logs/latest.log`.
- Critère 47 jugé **dans une copie du pack complet** (323 mods, `docs/LANCER.md` « Preuves attendues »), jamais dans l'instance de Killian.
- Commandes : sous-commandes ajoutées à la racine commune `SkzRoot.literal().then(...)` dans le `RegisterCommandsEvent` du système, jamais de racine `skz` propre ; nœud `skyzer_beyond.command.skz.<sous-commande>` par `Perms.command("skz.<sous>", false)`.
- Fichiers d'exemple de config (collection du Codex `echos_errants`) : dans `src/main/resources/defaults/skyzer_beyond/<chemin>` **et** une ligne dans `defaults/skyzer_beyond/index.txt` ; `DataDir.installDefaults()` les copie sans écraser.
- `SaveOnStop` (M0a) ne fait que marquer sales les `SavedData` : `RestoredRuins` et `MiniBossRegistry` appellent `setDirty()` à chaque mutation et restent cohérentes à tout instant.
- Commits en français, seulement les fichiers modifiés ; **commit puis `git push origin master` après chaque tâche vérifiée** (dépôt public `origin`, `https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : chaque étape « Commit » ci-dessous est suivie du push.

## Review Focus

1. **Un joueur monte le Planeur d'un autre** : refusé (seul le propriétaire monte) → GameTest `seulLeProprietaireMonte` (Tâche 7).
2. **Le Glaneur ramasse un objet lancé à un autre joueur ou encore sous délai de ramassage** : il ne le prend pas, la règle vanilla de `ItemEntity.playerTouch` (cible, délai, événement de ramassage Forge) s'applique → GameTest `glaneurRespecteLeDelaiDeRamassage` (Tâche 8).
3. **Inventaire plein du propriétaire du Glaneur** : l'objet reste au sol, rien n'est détruit → GameTest `inventairePleinLObjetReste` (Tâche 8).
4. **Un mini-boss abandonné (joueur parti, chunk déchargé)** : il ne s'accumule pas ; à son rechargement hors registre, il est retiré → GameTest `miniBossOrphelinRetireAuChargement` (Tâche 11).
5. **Chute en Planeur ou en descendant** : ni le Planeur ni son cavalier ne subissent de dégâts de chute en vol plané → GameTest `pasDeDegatsDeChuteEnPlane` (Tâche 7).

## Écarts au contrat (à signaler)

- **Notion de « ruine restaurée »** : M13 ne publie que `world.ruin.RuinPillagedEvent` ; M14 définit la restauration (Tâche 10) : la dernière Sentinelle vivante d'une Ruine tuée par un joueur, et publie `world.miniboss.RuinRestoredEvent(ServerLevel level, BoundingBox box, ResourceLocation structureId, ServerPlayer player)` sur le bus Forge.
- **Tags de M13** (propriétaire unique) : `skyzer_beyond:ruins` (tag de structure de toutes les Ruines) et `skyzer_beyond:sentinels` (tag d'entité des 4 Sentinelles des Ruines, sans la Sentinelle du spawn) ; consommés, jamais recréés.
- **Base des créatures** : ARCHITECTURE fait de `SkyzerGeoEntity` (M12bis) la « base GeckoLib commune ». Les hostiles et les mini-boss l'étendent ; les passives, la monture et le compagnon doivent étendre `Animal` / `AmbientCreature` / `TamableAnimal` (reproduction, apprivoisement) et implémentent donc `GeoEntity` directement.
- **Collection du Codex `echos_errants`** (3 fragments, un par mini-boss) créée ici au format de M9.

## Décisions prises ici ([à toi] et [proposé] du cahier)

| Sujet | Décision | Raison |
|---|---|---|
| Faune [proposé 2-3 + 2-3] | 3 passives (une par Ordre) + 3 hostiles (tableau Tâche 3/4) | Une ressource propre par Ordre, cohérente avec le lore |
| Monture [proposé] | **Planeur skyzéen** (`sky_glider`), vol plané + battements d'ailes limités | Le cahier le cite aussi pour la Cité Figée |
| Compagnon [proposé « ramasse ou éclaire »] | **Glaneur** (`gleaner`) : **ramasse** les objets autour de son maître ; il n'éclaire pas | Éclairer exige de poser des blocs de lumière (risques dans les claims et zones protégées) ; ramasser passe proprement par `ItemEntity.playerTouch` |
| Apprivoisement | Planeur : Friandise de Sève (25 % par essai) ; Glaneur : Noyau d'éveil (100 %, consommé) ; seul le propriétaire monte / commande | « Apprivoisables avec des objets du mod » ; PvP partout : pas de vol de monture |
| Mini-boss [proposé 2-3] | 3 : Roncier (nuit, forêts), Automate dévoyé (montagnes/badlands), Héraut (après restauration d'une ruine) | Couvre les trois déclencheurs du cahier |
| Fréquence par défaut des mini-boss | Contrôle toutes les 600 ticks par joueur éligible ; chances 0,02 / 0,015 ; Héraut 0,35 par ruine restaurée ; 3 actifs au plus | Rares (cahier) ; tout est configurable |
| Annonce [optionnelle] | Activée par défaut, rayon 256 blocs, direction approximative (jamais de coordonnées) | Interrupteur `miniboss.announce` |
| Survie sur la Cité Figée | Planeur et Glaneur ajoutés à `ad_astra:lives_without_oxygen` et `ad_astra:can_survive_extreme_cold` (tags lus dans le jar d'Ad Astra) | Sinon Ad Astra les asphyxie dans une dimension sans air |
| Essai du critère 47 | Deux références (faune neutralisée par un datapack de monde qui remplace nos modificateurs par `forge:none`) + un candidat, même graine, même zone | Note BDC « Trois exécutions bruitées se comparent par l'intrus » et « Un gros modpack Forge ne génère pas deux fois le même monde » |

## Carte des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/
  world/fauna/{FaunaConfig,FaunaSetup,FaunaContent,FaunaSpawnRules}.java              (T1)
  world/fauna/{SapGrazer,BrassBeetle,StarMoth}.java                                   (T3)
  world/fauna/{RuptureWraith,CrystalProwler,CogMite,ThrottledMeleeGoal,DirectFlightGoal}.java (T4)
  world/fauna/census/{CensusReport,CensusComparison,FaunaCommands}.java               (T5)
  world/mount/{GliderPhysics,FlapStamina,SkyGlider,MountConfig}.java                  (T7)
  world/companion/{Gleaner,GleanGoal}.java                                            (T8)
  world/miniboss/{MiniBossConfig,MiniBossEntity,RuptureBramble,RogueAutomaton,RuptureHerald}.java (T9)
  world/miniboss/{RuinRestoredEvent,RuinRestorationTracker,RestoredRuins}.java        (T10)
  world/miniboss/{MiniBossDirector,MiniBossRegistry,MiniBossCommands}.java            (T11)
  client/world/{FaunaRenderers,MountRenderers,MiniBossRenderers}.java
  gametest/{FaunaGameTests,MountGameTests,MiniBossGameTests}.java
src/main/resources/
  assets/skyzer_beyond/{geo,animations,textures}/entity/<id>.*
  data/skyzer_beyond/forge/biome_modifier/<id>.json
  data/skyzer_beyond/loot_tables/entities/<id>.json  data/skyzer_beyond/recipes/*.json
  data/ad_astra/tags/entity_types/{lives_without_oxygen,can_survive_extreme_cold}.json
  data/forge/tags/entity_types/bosses.json
src/test/java/fr/eriniumgroup/skyzer/world/{fauna,mount,miniboss}/*Test.java
outils/essai-faune/fauna_off/  (datapack de monde des références du critère 47)
```

---

### Task 1: Socle M14 — configs, contenus, règles d'apparition pures

**Files:**
- Create: `world/fauna/{FaunaConfig,FaunaSetup,FaunaContent,FaunaSpawnRules}.java`, `world/mount/MountConfig.java`, `world/miniboss/MiniBossConfig.java`
- Modify: `core/config/SkyzerServerConfig.java` (appels `FaunaConfig.define`, `MountConfig.define`, `MiniBossConfig.define`), `SkyzerBeyond.java` (`FaunaSetup.init(modBus)` qui charge aussi `MountContent`, `CompanionContent`, `MiniBossContent`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/fauna/FaunaSpawnRulesTest.java`

**Interfaces:**
- Produces:
  - `FaunaConfig` (section `fauna`) : `enabled` (true) ; pour chaque id de créature des Tâches 3-4 : `<id>.enabled` (true), `<id>.spawnChance` (1.0, 0–1) ; `sap_grazer.regrowTicks` (6 000) ; `brass_beetle.shedTicks` (12 000) ; `star_moth.dustCooldownTicks` (6 000).
  - `MountConfig` (section `companions`) : `enabled` (true) ; `glider.tameChance` (0.25, 0–1) ; `glider.glideSpeed` (0.5 bloc/tick, 0.1–1.5) ; `glider.sinkRate` (0.06, 0.01–0.5) ; `glider.maxFlaps` (5, 1–20) ; `glider.flapRecoveryTicks` (60) ; `gleaner.pickupRadius` (6, 1–16) ; `gleaner.maxOwnerDistance` (24, 4–64).
  - `MiniBossConfig` (section `miniboss`) : `enabled` (true), `checkIntervalTicks` (600), `maxActive` (3, 0–20), `minDistanceFromSpawn` (512), `playerCooldownTicks` (24 000), `announce` (true), `announceRadius` (256, 0 = toute la dimension), `despawnAfterEmptyTicks` (6 000), `maxLifetimeTicks` (48 000), `relicChance` (0.10, 0–1) ; par type : `rupture_bramble.chance` (0.02), `rogue_automaton.chance` (0.015), `rupture_herald.chanceAfterRuin` (0.35) ; stats des Tâche 9.
  - `FaunaSpawnRules` (pur) : `static boolean passesChance(double chance, double roll)` (`roll < chance`) ; `static boolean isNightTime(long dayTime)` (`dayTime % 24000` dans `[13000, 23000)`) ; `static boolean underground(int y, int maxY, boolean seesSky)`.
- [ ] **Step 1: Test qui échoue** — `passesChance(0.0, 0.0)` faux, `passesChance(1.0, 0.999)` vrai ; `isNightTime(13000)` vrai, `isNightTime(23000)` faux, `isNightTime(37000)` vrai ; `underground(40, 48, false)` vrai, `underground(40, 48, true)` faux, `underground(50, 48, false)` faux.
- [ ] **Step 2: Lancer** `./gradlew test --tests 'fr.eriniumgroup.skyzer.world.fauna.*'` ; Expected: FAIL.
- [ ] **Step 3: Implémenter** configs et règles ; `./gradlew build`.
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M14 : configs de la faune, des compagnons et des mini-boss"`.

---

### Task 2: Visuels de la faune (Blockbench, validation bloquante)

**Files:**
- Create: `assets/skyzer_beyond/geo/entity/{sap_grazer,brass_beetle,star_moth,rupture_wraith,crystal_prowler,cog_mite}.geo.json`, `animations/entity/<id>.animation.json`, `textures/entity/<id>.png`, textures d'objets `seve_moss`, `brass_chitin`, `astral_dust`, `rupture_residue`, `sap_treat`, `glider_harness`, `awakening_core`, œufs d'apparition (couleurs) ; sources `assets_src/m14/`
- Create: `docs/apercus/m14-faune.md`

**Interfaces:**
- Produces: chemins GeckoLib (`geo/entity/<id>.geo.json`, `animations/entity/<id>.animation.json`, `textures/entity/<id>.png`, vérifiés par javap sur `DefaultedGeoModel`) ; animations `idle`, `walk` (ou `fly`), `attack` (hostiles), `graze` (Brouteur), `shed` (Scarabée).

- [ ] **Step 1: Lire les skills** `blockbench-mcp`, `blockbench-modeling`, `blockbench-texturing`, `blockbench-animation`, `blockbench-minecraft-java`.
- [ ] **Step 2: Produire** à la DA (nature envahie par la Sève, mécanique ancienne, éclats d'étoile ; contraste pierre sombre / lueur saturée) :
  - **Brouteur de Sève** : herbivore trapu à toison de mousse lumineuse `#34d399` ; état tondu (texture sans mousse, via un os masqué).
  - **Scarabée d'airain** : coléoptère à carapace de bronze `#d97706`, engrenage gravé sur l'élytre.
  - **Phalène astrale** : papillon de nuit aux ailes violet `#a855f7` piquetées de cyan `#38bdf8`, faible lueur.
  - **Spectre de la Rupture** : silhouette flottante déchirée, cœur fêlé violet.
  - **Rôdeur cristallin** : prédateur quadrupède hérissé d'éclats de Sève cristallisée.
  - **Mite d'engrenage** : petite bête mécanique rouillée, yeux ambre.
- [ ] **Step 3: Aperçu** (captures face/profil/animation) dans `docs/apercus/m14-faune.md`.
- [ ] **Step 4: BLOQUANT — validation de Killian**, retours appliqués ; rien n'est intégré avant.
- [ ] **Step 5: Commit** — `git commit -m "M14 : visuels de la faune (validés par Killian)"`.

---

### Task 3: Faune passive (3 créatures, ressources propres)

**Files:**
- Create: `world/fauna/{SapGrazer,BrassBeetle,StarMoth}.java`, `client/world/FaunaRenderers.java`
- Create: `data/skyzer_beyond/forge/biome_modifier/{sap_grazer,brass_beetle,star_moth}.json`, `loot_tables/entities/{sap_grazer,brass_beetle,star_moth}.json`
- Modify: `FaunaContent.java` (types, objets, œufs `ForgeSpawnEggItem`), lang
- Test: `gametest/FaunaGameTests.java`

**Interfaces:**
- Consumes: GeckoLib (`GeoEntity`, `GeckoLibUtil.createInstanceCache`, `AnimationController`, `RawAnimation`, `GeoEntityRenderer`, `DefaultedEntityGeoModel`) ; Forge `SpawnPlacementRegisterEvent.register(EntityType, SpawnPlacements.Type, Heightmap.Types, SpawnPredicate, Operation)`, `EntityAttributeCreationEvent.put`, `IForgeShearable` (`isShearable`, `onSheared`), `Animal.checkAnimalSpawnRules` ; biome modifier `forge:add_spawns` (`biomes`, `spawners` : `type`, `weight`, `minCount`, `maxCount` — `ForgeBiomeModifiers$AddSpawnsBiomeModifier(HolderSet<Biome>, List<SpawnerData>)` lu par javap). Tags de biome : `#minecraft:is_forest`, `#minecraft:is_savanna`, `#minecraft:is_badlands` (vanilla), `#forge:is_plains` (présent dans le jar Forge 47).
- Produces:

| id | Nom fr / en | Classe de base | Catégorie | Biomes | Poids, groupe | Ressource |
|---|---|---|---|---|---|---|
| `sap_grazer` | Brouteur de Sève / Sap Grazer | `Animal implements GeoEntity, IForgeShearable` | `CREATURE` | `#minecraft:is_forest` | 3, 1–2 | cisaille → 1–2 `seve_moss` (« Mousse de Sève »), repousse après `regrowTicks` ; reproduction : baies sucrées ou lumineuses |
| `brass_beetle` | Scarabée d'airain / Brass Beetle | `Animal implements GeoEntity` | `CREATURE` | `#forge:is_plains`, `#minecraft:is_savanna`, `#minecraft:is_badlands` | 3, 1–3 | mue : 1 `brass_chitin` (« Chitine d'airain ») toutes les `shedTicks` ± 20 % ; 0–2 à la mort ; reproduction : cuivre brut |
| `star_moth` | Phalène astrale / Star Moth | `AmbientCreature implements GeoEntity` | `AMBIENT` | `#forge:is_plains`, `#minecraft:is_forest` | 4, 1–3 | clic droit avec une fiole vide → 1 `astral_dust` (« Poussière astrale »), fiole gardée, délai `dustCooldownTicks` |

  - Prédicats (enregistrés `Operation.AND`) : `config.enabled && <id>.enabled && passesChance(<id>.spawnChance, random)` **et** règle de base (`Animal.checkAnimalSpawnRules` ; Phalène : `isNightTime(dayTime)` et ciel visible).
  - `seve_moss` compostable (chance 0,65 via `ComposterBlock.COMPOSTABLES` dans `FMLCommonSetupEvent.enqueueWork`).
  - IA : `RandomStrollGoal` (chemin calculé une fois par promenade), `PanicGoal`, `BreedGoal`, `TemptGoal` ; Phalène : `DirectFlightGoal` (Tâche 4) en errance, sans navigation.
- [ ] **Step 1: GameTests qui échouent** :
  - `tondreLeBrouteurDonneDeLaMousse` : `onSheared` → 1 à 2 `seve_moss`, puis `isShearable` faux ; après `regrowTicks` (config d'essai 100) → vrai.
  - `scarabeeMue` : avec `shedTicks` = 100, au tick 140 une `brass_chitin` est au sol à ≤ 2 blocs.
  - `phaleneEtFiole` : interaction avec fiole vide → +1 `astral_dust`, fiole toujours en main ; second essai immédiat → rien.
  - `apparitionDesactiveeParConfig` : `fauna.sap_grazer.enabled=false` → le prédicat rend faux sur un bloc d'herbe éclairé (appel direct du `SpawnPredicate`).
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter** entités, attributs (Brouteur 12 PV, vitesse 0.22 ; Scarabée 8 PV, 0.2 ; Phalène 4 PV), objets, tables de loot, modificateurs de biome, rendus.
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M14 : faune passive et ses ressources"`.

---

### Task 4: Faune hostile (3 créatures nées de la Rupture)

**Files:**
- Create: `world/fauna/{RuptureWraith,CrystalProwler,CogMite,ThrottledMeleeGoal,DirectFlightGoal}.java`
- Create: `data/skyzer_beyond/forge/biome_modifier/{rupture_wraith,crystal_prowler,cog_mite}.json`, `loot_tables/entities/{rupture_wraith,crystal_prowler,cog_mite}.json`
- Modify: `FaunaContent.java`, `client/world/FaunaRenderers.java`, lang
- Test: `gametest/FaunaGameTests.java`, `src/test/java/fr/eriniumgroup/skyzer/world/fauna/ThrottledMeleeGoalTest.java` (si la logique de cadence est extraite en pur)

**Interfaces:**
- Consumes: `SkyzerGeoEntity` (M12bis Tâche 16), `TickThrottle(int)` (M12bis Tâche 16), `Monster.checkMonsterSpawnRules`.
- Produces:

| id | Nom fr / en | Catégorie | Biomes | Poids, groupe | Conditions | Comportement | Butin |
|---|---|---|---|---|---|---|---|
| `rupture_wraith` | Spectre de la Rupture / Rupture Wraith | `MONSTER` | `#minecraft:is_overworld` | 5, 1 | règles de monstre, ciel visible, refus si `#forge:is_mushroom` | vole (sans gravité, `DirectFlightGoal`), coup = Faiblesse I 100 ticks ; 16 PV, 4 dégâts | 0–1 `rupture_residue` (« Résidu de Rupture ») |
| `crystal_prowler` | Rôdeur cristallin / Crystal Prowler | `MONSTER` | `#minecraft:is_forest`, `#minecraft:is_jungle`, `#minecraft:is_taiga` | 5, 1–2 | règles de monstre | `ThrottledMeleeGoal`, bond vers la cible toutes les 80 ticks ; 24 PV, 5 dégâts | 0–2 `rupture_residue`, 10 % Sève cristallisée (id lu dans `SkyzerMaterials`) |
| `cog_mite` | Mite d'engrenage / Cog Mite | `MONSTER` | `#minecraft:is_mountain`, `#minecraft:is_badlands` | 4, 2–3 | règles de monstre **et** `underground(y, 48, seesSky)` | petite (0,5 bloc), rapide (0.32), 6 PV, 2 dégâts | 0–2 `minecraft:iron_nugget`, 5 % `brass_chitin` |

  - `ThrottledMeleeGoal(PathfinderMob mob, double speed, int repathTicks = 20)` : recalcule le chemin vers la cible au plus une fois tous les `repathTicks` (`TickThrottle`), attaque au contact avec la cadence vanilla de 20 ticks.
  - `DirectFlightGoal(Mob mob, double speed, int retargetTicks = 40)` : choisit un point (errance) ou la cible, avance par `getMoveControl().setWantedPosition`, jamais `getNavigation()`.
- [ ] **Step 1: GameTests qui échouent** :
  - `miteRefuseeEnSurface` : prédicat de `cog_mite` faux à ciel ouvert y = 70, vrai dans une cavité y = 30 sans lumière.
  - `spectreRefuseDansLesChampignons` : position dans un biome `#forge:is_mushroom` → faux.
  - `rodeurNeRecalculePasAChaqueTick` : rôdeur poursuivant un joueur simulé 100 ticks ; compteur d'appels de `ThrottledMeleeGoal` à `createPath` (compteur de test exposé) ≤ 6.
  - `coupDuSpectreAffaiblit` : coup porté → le joueur a Faiblesse.
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M14 : faune hostile de la Rupture"`.

---

### Task 5: Recensement des apparitions (outil du critère 47)

**Files:**
- Create: `world/fauna/census/{CensusReport,CensusComparison,FaunaCommands}.java`
- Create: `outils/essai-faune/fauna_off/pack.mcmeta`, `outils/essai-faune/fauna_off/data/skyzer_beyond/forge/biome_modifier/<chacun des 6 ids>.json` (`{"type":"forge:none"}` — type présent dans Forge 47, `NoneBiomeModifier`), `outils/essai-faune/LISEZMOI.md` (protocole)
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/fauna/census/{CensusReportTest,CensusComparisonTest}.java`

**Interfaces:**
- Consumes: `ServerChunkCache.getLastSpawnState()` → `NaturalSpawner.SpawnState.getMobCategoryCounts()`, `getSpawnableChunkCount()`, `MobCategory.getMaxInstancesPerChunk()` (javap) ; plafond global vanilla = `max × spawnableChunks / 289` ; `Perms.command("skz.fauna", false)` ; `AtomicFiles.write`, `WorldPaths.of(server, "fauna")`.
- Produces:
  - `CensusReport` (pur) : `void add(String category, String namespace)` ; `int count(String category, boolean ours)` (`ours` = espace de noms `skyzer_beyond`) ; `String toCsvLine(long gameTime)`.
  - `CensusComparison.verdict(CensusReport ref1, CensusReport ref2, CensusReport candidate, String category, double tolerance, double maxShare)` → `record Verdict(boolean ok, String reason)` : ok si `candidate.count(category,false) ≥ tolerance × min(ref1, ref2)` (défaut 0.9) **et** `candidate.count(category,true) ≤ maxShare × total candidat` (défaut 0.10).
  - Commande `/skz fauna census [rayon]` (défaut 128, max 512), ajoutée par `SkzRoot.literal().then(Commands.literal("fauna").requires(Perms.command("skz.fauna", false))…)` dans le `RegisterCommandsEvent` de `FaunaCommands` : par catégorie, compte global (dernier état d'apparition) / plafond global, puis compte local dans le rayon (nos mobs / autres) ; écrit une ligne CSV dans `<monde>/skyzer_beyond/fauna/census.csv` (ajout).
- [ ] **Step 1: Tests qui échouent** — `CensusComparisonTest` : refs autres = 100 et 96, candidat autres = 87 → ok (0,9 × 96 = 86,4) ; candidat 80 → non ok, raison citant la catégorie ; candidat nos mobs = 12 sur 99 → non ok (> 10 %). `CensusReportTest` : 3 `add("monster","minecraft")` + 1 `add("monster","skyzer_beyond")` → `count("monster", false) == 3`, `true == 1`.
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter** classes, commande, datapack et protocole (`LISEZMOI.md` : trois copies du même monde neuf, même graine ; références = datapack `fauna_off` dans `datapacks/` du monde ; aller au même point (forêt + plaine), `/time set 13000`, attendre 6 000 ticks, `/skz fauna census 128` toutes les 1 200 ticks, cinq relevés ; juger chaque catégorie `monster`, `creature`, `ambient` par `CensusComparison` et par l'intrus : le candidat n'est pas l'exécution la plus basse dans la majorité des relevés).
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M14 : recensement des apparitions et protocole du critère 47"`.

---

### Task 6: Visuels de la monture et du compagnon (Blockbench, validation bloquante)

**Files:**
- Create: `geo|animations|textures/entity/{sky_glider,gleaner}.*`, état sellé (harnais) du Planeur, sources `assets_src/m14/`
- Create: `docs/apercus/m14-monture-compagnon.md`

- [ ] **Step 1: Produire** : **Planeur skyzéen** — grand planeur vivant, membranes d'ailes translucides violet/cyan sur une ossature claire, harnais doré visible quand sellé ; animations `idle`, `walk`, `glide`, `flap`, `sit`. **Glaneur** — petit automate volant (≈ 0,6 bloc), coque bronze, œil unique ambre `#fbbf24`, petites hélices ; animations `idle`, `fly`, `grab`, `sit`.
- [ ] **Step 2: Aperçu** dans `docs/apercus/m14-monture-compagnon.md`.
- [ ] **Step 3: BLOQUANT — validation de Killian.**
- [ ] **Step 4: Commit** — `git commit -m "M14 : visuels du Planeur et du Glaneur (validés par Killian)"`.

---

### Task 7: Monture — le Planeur skyzéen

**Files:**
- Create: `world/mount/{GliderPhysics,FlapStamina,SkyGlider}.java`, `client/world/MountRenderers.java`
- Create: `data/skyzer_beyond/forge/biome_modifier/sky_glider.json` (`#minecraft:is_mountain`, poids 2, groupe 1), `loot_tables/entities/sky_glider.json`, recettes `sap_treat` et `glider_harness`, `data/ad_astra/tags/entity_types/{lives_without_oxygen,can_survive_extreme_cold}.json` (`"replace": false`, `sky_glider` et `gleaner`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/mount/{GliderPhysicsTest,FlapStaminaTest}.java`, `gametest/MountGameTests.java`

**Interfaces:**
- Consumes (javap) : `TamableAnimal(EntityType, Level)` (`tame(Player)`, `getOwnerUUID()`, `isOrderedToSit()`), `PlayerRideableJumping` (`onPlayerJump(int)`, `canJump()`, `handleStartJump(int)`, `handleStopJump()`), `Saddleable` (`isSaddleable()`, `equipSaddle(SoundSource)`, `isSaddled()`), `LivingEntity.tickRidden(Player, Vec3)`, `getRiddenInput(Player, Vec3)`, `getRiddenSpeed(Player)`, `causeFallDamage(float, float, DamageSource)` ; tags Ad Astra `ad_astra:lives_without_oxygen`, `ad_astra:can_survive_extreme_cold` (fichiers présents dans le jar 1.15.21).
- Produces:
  - `GliderPhysics` (pur) : `static double nextVerticalSpeed(double vy, double gravity, double sinkRate)` = `max(vy − gravity, −sinkRate)` ; `static double flapImpulse(int jumpPower)` = `0.4 + 0.6 × clamp(jumpPower, 0, 100) / 100` ; `static double glideDistance(double height, double glideSpeed, double gravity, double sinkRate)` (simulation tick par tick, pour les tests et l'aide en jeu).
  - `FlapStamina(int max, int recoveryTicks)` : `boolean tryFlap()` ; `void tickOnGround()` (+1 battement tous les `recoveryTicks`) ; `int remaining()`.
  - `SkyGlider extends TamableAnimal implements GeoEntity, PlayerRideableJumping, Saddleable` (`skyzer_beyond:sky_glider`, « Planeur skyzéen » / « Skyzer Glider », 30 PV, vitesse au sol 0.25) :
    - sauvage : errance au sol `RandomStrollGoal` et `PanicGoal` ; apprivoisement par `sap_treat` (« Friandise de Sève ») avec `glider.tameChance` ; reproduction : `sap_treat` entre deux planeurs apprivoisés ;
    - sellage : `glider_harness` (« Harnais de vol ») par le propriétaire ;
    - montée : **propriétaire seulement** (les autres reçoivent `skyzer_beyond.mount.not_owner`), sellé, non assis ;
    - vol : en l'air, vitesse horizontale `glideSpeed` dans la direction du regard ; descente par `nextVerticalSpeed(vy, 0.08, sinkRate)` ; regarder vers le bas plonge (vitesse verticale `−glideSpeed × sin(pitch)` si `pitch > 30°`) ; saut chargé = battement `flapImpulse(power)` si `FlapStamina.tryFlap()` ; au sol, récupération ;
    - aucun dégât de chute pour lui (`causeFallDamage` → `false`) ni pour son cavalier (`fallDistance` du cavalier remis à 0 à chaque tick monté).
  - Recettes : `sap_treat` ×2 = 2 `seve_moss` + 1 `astral_dust` + 1 Sève cristallisée (tag de M13) ; `glider_harness` = 3 `brass_chitin` + 2 cuir + 1 `astral_dust` + 2 ficelles.
- [ ] **Step 1: Tests qui échouent** — JUnit : `nextVerticalSpeed(0, 0.08, 0.06) == -0.06` ; `nextVerticalSpeed(0.5, 0.08, 0.06) == 0.42` ; `flapImpulse(0) == 0.4`, `flapImpulse(100) == 1.0`, `flapImpulse(150) == 1.0` ; `glideDistance(40, 0.5, 0.08, 0.06) >= 300` ; `FlapStamina(5, 60)` : 5 `tryFlap` vrais puis faux ; 60 `tickOnGround` → `remaining() == 1`. GameTests : `apprivoiseAvecFriandise` (`tameChance = 1.0` → `getOwnerUUID()` = joueur) ; `seulLeProprietaireMonte` (joueur B → pas passager, message) ; `pasDeDegatsDeChuteEnPlane` (planeur monté lâché à 30 blocs → cavalier et planeur à pleine vie à l'atterrissage) ; `planeurDansLesTagsAdAstra` (`EntityType.is(ModEntityTypeTags.LIVES_WITHOUT_OXYGEN)` vrai).
- [ ] **Step 2: Lancer** (JUnit puis GameTests sous verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M14 : Planeur skyzéen (apprivoisement, harnais, vol plané)"`.

---

### Task 8: Compagnon — le Glaneur

**Files:**
- Create: `world/companion/{Gleaner,GleanGoal}.java`, rendus dans `client/world/MountRenderers.java`
- Create: `data/skyzer_beyond/forge/biome_modifier/gleaner.json` (`#forge:is_plains`, `#minecraft:is_forest`, poids 1, groupe 1), recette `awakening_core`, lang
- Test: `gametest/MountGameTests.java`

**Interfaces:**
- Consumes (javap) : `ItemEntity.playerTouch(Player)` (règles vanilla : délai, cible, `EntityItemPickupEvent`), `ItemEntity.hasPickUpDelay()`, `FollowOwnerGoal(TamableAnimal, double, float, float, boolean)` (recalcul vanilla toutes les 10 ticks, pas à chaque tick), `FlyingMoveControl(Mob, int, boolean)`, `FlyingPathNavigation(Mob, Level)`.
- Produces:
  - `Gleaner extends TamableAnimal implements GeoEntity` (`skyzer_beyond:gleaner`, « Glaneur » / « Gleaner », 10 PV, vol) : sauvage, flotte près du sol ; apprivoisé par `awakening_core` (« Noyau d'éveil », consommé, 100 %) ; accroupi + clic droit du propriétaire : assis / debout ; suit son propriétaire (`FollowOwnerGoal(this, 1.2, 6, 2, true)`).
  - `GleanGoal` : toutes les 20 ticks (`TickThrottle`), si le propriétaire est en ligne, même dimension, à ≤ `maxOwnerDistance` : cible l'`ItemEntity` vivante la plus proche à ≤ `pickupRadius` **du propriétaire**, sans délai de ramassage ; vole vers elle (`MoveControl` direct) ; à ≤ 1,5 bloc : `item.playerTouch(owner)` (tout ce qui ne rentre pas reste au sol, rien n'est détruit) ; abandonne une cible après 100 ticks.
  - Recette `awakening_core` = 4 `brass_chitin` + 2 `rupture_residue` + 1 bloc de redstone + 1 Sève cristallisée (tag M13) + 1 `astral_dust`.
- [ ] **Step 1: GameTests qui échouent** : `glaneurRamassePourSonMaitre` (pierre lâchée à 4 blocs du maître → dans l'inventaire du maître ≤ 100 ticks) ; `glaneurRespecteLeDelaiDeRamassage` (objet avec `setPickUpDelay(200)` → toujours au sol au tick 100) ; `inventairePleinLObjetReste` (inventaire plein → l'objet reste, même nombre) ; `glaneurAssisNeRamassePas`.
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M14 : Glaneur, compagnon qui ramasse pour son maître"`.

---

### Task 9: Mini-boss errants — visuels puis entités

**Files:**
- Create: visuels `geo|animations|textures/entity/{rupture_bramble,rogue_automaton,rupture_herald}.*`, `docs/apercus/m14-mini-boss.md`
- Create: `world/miniboss/{MiniBossEntity,RuptureBramble,RogueAutomaton,RuptureHerald}.java`, `client/world/MiniBossRenderers.java`, `loot_tables/entities/{rupture_bramble,rogue_automaton,rupture_herald}.json`, `data/forge/tags/entity_types/bosses.json` (`"replace": false`)
- Create: collection de Codex `echos_errants` (3 fragments, index 0 = Roncier, 1 = Automate, 2 = Héraut) au format de M9 : `src/main/resources/defaults/skyzer_beyond/codex/echos_errants.json` + ligne `codex/echos_errants.json` dans `defaults/skyzer_beyond/index.txt`, avec un texte de démonstration d'une phrase par fragment (lore complet = chantier de Killian) ; les quatre familles de récompense exigées par M9 : `lore_pages` (1 page), `title` `chasseur_d_echos` (entrée ajoutée au fichier d'exemple `defaults/skyzer_beyond/titles/titles.json` de M8), `plan` (`{"item": "skyzer_beyond:glider_harness", "count": 1}`, harnais du Planeur de la Tâche 7), `eclats`/`xp`
- Test: `gametest/MiniBossGameTests.java`

**Interfaces:**
- Consumes: M15 `GuardianFight(LivingEntity, FightSettings)`, `FightSettings(Component title, BossBarColor color, double radius, ScalingRule scaling, double minDamageShare, ResourceLocation lootTable, BiFunction<ServerPlayer, RandomSource, List<ItemStack>> extraLoot)`, `tick(ServerLevel, BlockPos)`, `finish(ServerLevel)`, `discard()`, `GuardianPhases.phaseFor`, `AbilityClock`, `TickThrottle`, `StarBolt` ; reliques M15 `bramble_thorn`, `rogue_core`, `herald_plume` ; `CodexItems.fragment(String, int)`.
- Produces:
  - `abstract class MiniBossEntity extends SkyzerGeoEntity` : `abstract MiniBossKind kind()` ; crée son `GuardianFight` à la première apparition (`radius` 32, `ScalingRule(0.5, 0.2, 4)`, `minDamageShare` 0.05, table `skyzer_beyond:entities/<id>`, `extraLoot` = `CodexItems.fragment("echos_errants", index)` + relique avec `miniboss.relicChance`) ; `fight.tick(level, blockPosition())` toutes les 20 ticks ; `die` → `fight.finish(level)` ; `shouldDropLoot()` → `false` (le butin ne passe que par les participants) ; `removeWhenFarAway` → `false` ; `shouldBeSaved()` → vrai (le registre de la Tâche 11 décide de sa survie).
  - `enum MiniBossKind { RUPTURE_BRAMBLE(0), ROGUE_AUTOMATON(1), RUPTURE_HERALD(2) }` (index de fragment).

| id | Nom fr / en | PV | Dégâts | Armure | Barre | Capacités (phase 1 à ≤ 50 %) | Butin (table) | Relique |
|---|---|---|---|---|---|---|---|---|
| `rupture_bramble` | Roncier de la Rupture / Rupture Bramble | 120 | 9 | 6 | `GREEN` | *Ronces* /140 ticks : 6 dégâts + Lenteur I 60 ticks à ≤ 4 blocs ; phase 1 *Enracinement* /200 ticks : attire les joueurs à ≤ 8 blocs | 4–8 `seve_moss`, 2–4 Sève cristallisée | `bramble_thorn` |
| `rogue_automaton` | Automate dévoyé / Rogue Automaton | 160 | 11 | 12 | `YELLOW` | *Charge* /160 ticks en ligne droite ; phase 1 *Surtension* /220 ticks : 6 dégâts + poussée verticale 0.5 à ≤ 5 blocs | 4–8 `brass_chitin`, 2–5 `create:brass_ingot` | `rogue_core` |
| `rupture_herald` | Héraut de la Rupture / Rupture Herald | 140 | 10 | 8 | `PURPLE` | vole (`DirectFlightGoal`) ; *Traits* `StarBolt` /50 ticks ; phase 1 *Appel* une fois : 2 `rupture_wraith` | 4–8 `astral_dust`, 1–2 Fusionite brute (M13) | `herald_plume` |

- [ ] **Step 1: Visuels** — skills `blockbench-*` ; Roncier : masse de ronces et de pierre fendue lumineuse ; Automate : automate skyzéen corrompu, plaques arrachées, veines violettes ; Héraut : silhouette ailée de cristal sombre, auréole fêlée ; aperçu dans `docs/apercus/m14-mini-boss.md`.
- [ ] **Step 2: BLOQUANT — validation de Killian.**
- [ ] **Step 3: GameTests qui échouent** : `miniBossAUneBarreDeVie` (joueur à 10 blocs → `fight.players() == 1` et barre visible) ; `butinParParticipant` (deux joueurs à 40 % chacun → chacun reçoit 1 fragment `echos_errants` ; aucune `ItemEntity` au sol hors XP) ; `reliqueSelonLaConfig` (`relicChance = 1.0` → `bramble_thorn` à chacun) ; `miniBossDansForgeBosses`.
- [ ] **Step 4: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 5: Implémenter** entités, capacités, tables, collection.
- [ ] **Step 6: Relancer** ; Expected: PASS.
- [ ] **Step 7: Commit** — `git commit -m "M14 : trois mini-boss errants (visuels validés, combat partagé, butin par participant)"`.

---

### Task 10: Ruines restaurées (déclencheur du Héraut)

**Files:**
- Create: `world/miniboss/{RuinRestoredEvent,RuinRestorationTracker,RestoredRuins}.java`
- **Ne pas créer** les tags `skyzer_beyond:ruins` (structure) et `skyzer_beyond:sentinels` (entités) : propriétaire M13, consommés ici.
- Test: `gametest/MiniBossGameTests.java`

**Interfaces:**
- Consumes: `StructureManager.getStructureWithPieceAt(BlockPos, TagKey<Structure>)`, `StructureStart.getBoundingBox()`, `getChunkPos()`, `LevelReader.hasChunksAt(int, int, int, int)` (javap) ; `SkyzerData`.
- Produces:
  - `RuinRestoredEvent(ServerLevel level, BoundingBox box, ResourceLocation structureId, ServerPlayer player)` (événement du bus Forge).
  - `RestoredRuins` (`SavedData` `skyzer_beyond_restored_ruins`) : `boolean markRestored(ResourceKey<Level>, ChunkPos start)` (faux si déjà restaurée).
  - `RuinRestorationTracker` (décidé : M13 ne publie que `world.ruin.RuinPillagedEvent`, pas de « restauration » — la restauration est définie ici) : `LivingDeathEvent` d'une entité du tag `skyzer_beyond:sentinels` tuée par un joueur (source → `ServerPlayer`) ; structure du tag `skyzer_beyond:ruins` qui contient sa position ; si tous les chunks de la boîte sont chargés (`hasChunksAt`) et qu'aucune autre Sentinelle vivante n'est dans la boîte (+4 blocs) → `markRestored` puis `RuinRestoredEvent` ; chunks non tous chargés → rien (la ruine sera jugée à la mort d'une Sentinelle suivante).
- [ ] **Step 1:** (rien à décider : voir `RuinRestorationTracker` ci-dessus.)
- [ ] **Step 2: GameTests qui échouent** : `derniereSentinelleRestaureLaRuine` (ruine de test posée par `SchemPlacer`, deux Sentinelles ; tuer la première → pas d'événement ; la seconde → un `RuinRestoredEvent`) ; `ruineRestaureeUneSeuleFois` (re-tuer une Sentinelle invoquée ensuite → pas de second événement).
- [ ] **Step 3: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 4: Implémenter** `RuinRestoredEvent`, `RestoredRuins`, `RuinRestorationTracker`.
- [ ] **Step 5: Relancer** ; Expected: PASS.
- [ ] **Step 6: Commit** — `git commit -m "M14 : détection des ruines restaurées"`.

---

### Task 11: Directeur des mini-boss (fréquence, conditions, plafond, annonce, nettoyage)

**Files:**
- Create: `world/miniboss/{MiniBossDirector,MiniBossRegistry,MiniBossCommands}.java`, lang
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/miniboss/MiniBossRulesTest.java`, `gametest/MiniBossGameTests.java`

**Interfaces:**
- Consumes: `ZoneService.get(server).isProtected(Level, BlockPos)` (M12bis), `ApproxDirection.eightWind`, `roundDistance` (M15), `Guard.realPlayer`, `Perms.command("skz.miniboss", false)`.
- Produces:
  - `MiniBossRegistry` (`SavedData` `skyzer_beyond_minibosses`) : `record Active(UUID entity, MiniBossKind kind, ResourceKey<Level> dim, BlockPos pos, long spawnTick)` ; `List<Active> active()` ; `void add(Active)` ; `void remove(UUID)` ; `long lastSpawnFor(UUID player)` ; `void setLastSpawnFor(UUID, long)` ; `void purgeOlderThan(long gameTime, long maxLifetime)`.
  - `MiniBossRules` (pur, dans `MiniBossDirector`) : `static boolean eligible(boolean night, boolean biomeOk, boolean protectedZone, double distFromSpawn, int activeCount, int maxActive, long ticksSincePlayerSpawn, long cooldown, double nearestOtherBoss)` — vrai si biome et (nuit pour le Roncier) bons, hors zone protégée, `distFromSpawn ≥ minDistanceFromSpawn`, `activeCount < maxActive`, délai joueur écoulé, aucun autre mini-boss à < 256 blocs.
  - `MiniBossDirector` (`TickEvent.ServerTickEvent`, toutes les `checkIntervalTicks`) : pour chaque joueur réel de l'Overworld, pour le Roncier (nuit, `#minecraft:is_forest|is_jungle|is_taiga`) et l'Automate (`#minecraft:is_mountain|is_badlands`) : si `eligible` et `random < chance` → point à 32–64 blocs du joueur, chunk déjà chargé (`level.hasChunkAt`, jamais de génération), surface `Heightmap.Types.MOTION_BLOCKING_NO_LEAVES`, position non protégée → apparition, `add`, `setLastSpawnFor`. Abonné à `RuinRestoredEvent` : avec `rupture_herald.chanceAfterRuin`, Héraut à la surface au centre de la ruine, 200 ticks plus tard (s'il reste ≥ 1 joueur à ≤ 64 blocs).
  - Annonce (si `announce`) : `skyzer_beyond.miniboss.announce` (« Un %1$s s'éveille, à environ %2$s blocs vers %3$s. ») à chaque joueur de la dimension à ≤ `announceRadius` (0 = tous).
  - Nettoyage : un mini-boss sans joueur à ≤ 128 blocs pendant `despawnAfterEmptyTicks` → `fight.discard()`, retiré, `remove` ; `EntityJoinLevelEvent` d'un mini-boss absent du registre → retiré (orphelin) ; `purgeOlderThan` à chaque contrôle.
  - Commandes `/skz miniboss list|spawn <type>|clear` : `SkzRoot.literal().then(Commands.literal("miniboss").requires(Perms.command("skz.miniboss", false))…)` dans le `RegisterCommandsEvent` de `MiniBossCommands` (nœud `skyzer_beyond.command.skz.miniboss`).
- [ ] **Step 1: Tests qui échouent** — JUnit `MiniBossRulesTest` : cas nominal vrai ; `protectedZone` → faux ; `distFromSpawn = 300` → faux ; `activeCount = 3, maxActive = 3` → faux ; autre mini-boss à 100 blocs → faux. GameTests : `miniBossOrphelinRetireAuChargement` ; `pasDApparitionEnZoneProtegee` (zone `NO_HOSTILE_SPAWN` posée sur le gabarit → `spawn` refusé) ; `heroutApresRuineRestauree` (`chanceAfterRuin = 1.0`, événement publié → un `rupture_herald` au tick 220) ; `abandonneSansJoueur` (config d'essai 100 ticks → retiré).
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M14 : directeur des mini-boss (conditions, fréquence, annonce, nettoyage)"`.

---

### Task 12: Vérification en jeu (critère §18 n° 47 et contenu §14 ter)

Procédure `docs/LANCER.md` (verrou, fin estimée ≈ 3 h pour les trois mondes du critère 47, rappel programmé, verrou vidé à la fin).

- [ ] **Step 1: `./gradlew runServer`** — `Done (…)!`, aucune erreur de `fr.eriniumgroup.skyzer` (copier les lignes).
- [ ] **Step 2: Contenu** (`runClient`, monde de test) : œufs d'apparition de chaque créature → modèles et animations corrects ; tondre un Brouteur, fiole sur une Phalène, mue d'un Scarabée ; apprivoiser un Planeur (Friandise), le seller, planer depuis une falaise de 40 blocs (distance > 300 blocs relevée par F3), battre des ailes 5 fois puis plus ; apprivoiser un Glaneur, lâcher des objets → ramassés ; `/skz miniboss spawn rupture_bramble` à deux joueurs (`runClient2`) → barre, butin à chacun. Captures.
- [ ] **Step 3: Planeur sur une dimension sans air** : sur la Lune d'Ad Astra (`/execute in ad_astra:moon run tp …`), le Planeur ne suffoque pas et plane (preuve de l'usage entre les îles de la Cité Figée ; l'essai sur la Cité elle-même appartient à M17).
- [ ] **Step 4: Critère 47** dans une **copie** du pack complet (jar du mod copié dans `mods/` de la copie) : suivre `outils/essai-faune/LISEZMOI.md` ; trois mondes (deux références avec le datapack `fauna_off`, un candidat), relevés `census.csv` joints ; verdict `CensusComparison` par catégorie `monster`, `creature`, `ambient` et méthode de l'intrus. Preuve : les trois CSV et le tableau de verdict dans `tasks/todo.md`.
- [ ] **Step 5: Libérer le verrou**, prévenir la session suivante.

### Task 13: Mesures de performance (§17)

- [ ] **Step 1:** Monde de test, 30 créatures de chaque type de la faune + 2 planeurs + 2 glaneurs autour d'un joueur, `/debug start` 60 s puis `/debug stop` : relever dans `debug/profile-results-*.txt` le temps par type `skyzer_beyond:*` (le profileur de `ServerLevel.tickNonPassenger` pousse l'id du type, vu par javap) ; comparer avec un type vanilla de même nombre (vache, zombie).
- [ ] **Step 2:** Un mini-boss en combat : temps de son entité.
- [ ] **Step 3:** Directeur : temps de `MiniBossDirector` sur 20 contrôles avec 4 joueurs (mesure `System.nanoTime` journalisée en DEBUG pendant l'essai, retirée ensuite).
- [ ] **Step 4:** Chiffres **mesurés** (date, conditions) dans `tasks/todo.md` ; rien d'estimé présenté comme mesuré.

### Task 14: Suivi, leçons, base de connaissances, commit final

- [ ] **Step 1:** `tasks/todo.md` : M14 coché, suites retenues (Tâche 10), verdict du critère 47, mesures.
- [ ] **Step 2:** `tasks/lessons.md` si un piège a coûté du temps.
- [ ] **Step 3:** `D:\BDC` (lire `Accueil.md`, `Conventions.md`, chercher avant de créer) : forme générale réutilisable, par exemple « une entrée `forge:add_spawns` dont le prédicat refuse consomme quand même un tirage du générateur » si constaté, ou le protocole de recensement des catégories ; `python D:\BDC\outils\verifier.py`.
- [ ] **Step 4: Commit** — `git status`, fichiers du périmètre seulement, `git commit -m "M14 : vérification en jeu, mesures, suivi"` puis `git push origin master`.

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Créatures nées de la Sève et de la Rupture, biomes de l'Overworld (§14 ter Faune) | 3, 4 |
| 2-3 passives avec ressources propres | 3 |
| 2-3 hostiles | 4 |
| Ajout par biome modifiers | 3, 4, 7, 8 |
| Poids faibles | 3, 4 (poids 3–5 ; planeur 2 ; glaneur 1) |
| Vérifier qu'on ne sature pas les plafonds d'apparition | 5, 12 |
| Fréquences d'apparition configurables (§14 ter, intro) | 1, 3, 4, 11 |
| 1 monture (planeur skyzéen vivant) (§14 ter Montures) | 7 |
| Monture utilisable entre les îles de la Cité Figée (§14 ter Cité, déplacement) | 7 (tags Ad Astra, vol plané), 12 (essai sans air) ; essai sur la Cité → M17 |
| 1 compagnon utile | 8 |
| Apprivoisables avec des objets du mod | 7 (Friandise, Harnais), 8 (Noyau d'éveil) |
| 2-3 mini-boss rares errants (§14 ter Mini-boss) | 9, 11 |
| Déclencheurs : nuit, biomes précis, après la restauration d'une ruine | 10, 11 |
| Barre de vie | 9 (`GuardianFight`) |
| Butin notable : fragments rares, matériaux | 9 |
| Relique de mini-boss (§14 ter Reliques, sources) | 9 (reliques définies par M15) |
| Fréquence configurable | 1, 11 |
| Annonce optionnelle | 11 |
| Réutiliser `GuardianFight` (ARCHITECTURE §3.17) | 9 |
| GeckoLib, modèles/textures/animations Blockbench validés par Killian (§0.2 bis, §14 ter) | 2, 6, 9 |
| IA sans recherche de chemin coûteuse à chaque tick (§17) | 4, 7, 8, 9, 13 |
| Mesurer avant de déclarer terminé (§17) | 13 |
| Critère §18 n° 47 | 5, 12 |
| Critère §18 n° 36 (pour ce périmètre) | 12 |
