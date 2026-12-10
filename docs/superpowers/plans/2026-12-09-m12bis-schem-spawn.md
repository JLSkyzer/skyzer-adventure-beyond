# M12bis — Structures `.schem`, spawn automatique, zones protégées, blocs et entités du spawn Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Lire et poser des `.schem` Sponge (génération du monde et pose précise avec terrassement), poser automatiquement le spawn « Le Seuil des Éveillés » au plus près du centre de tout nouveau monde, le protéger par un système générique de zones, et y faire vivre ses blocs et entités (Arche, Panthéon, Présentoir, Pupitre, Pylône, Sentinelles, Taverne).

**Architecture:** `schem` (lecteur maison d'après la spécification Sponge publique, pose répartie sur plusieurs ticks, type de structure de génération découpé par chunk, poignées de marqueurs), `spawn` (recherche d'emplacement en fonctions pures sur des échantillonneurs, mise en œuvre sans générer les chunks, terrassement, état `SavedData`, commandes, blocs du spawn, événements du monde, classements, taverne et rumeurs), `protection.zone` (zones en `SavedData`, règles par drapeau écoutées sur le bus Forge, deux mixins seulement : feu et liquides), `compat.ftbchunks` (refus de claim), `world.entity.SkyzerGeoEntity` (base GeckoLib commune).

**Tech Stack:** Forge 47.4.20 (événements `LevelEvent.CreateSpawnPosition`, `ServerStartedEvent`, `BlockEvent`, `ExplosionEvent`, `PistonEvent`, `MobSpawnEvent`, `LivingChangeTargetEvent`, `ProjectileImpactEvent`, `LivingAttackEvent`), worldgen 1.20.1 (`Structure`, `StructurePiece`, `TerrainAdjustment`, `ChunkGenerator.getBaseHeight`, `RandomState`, `StructurePlacement.isStructureChunk`), `NbtIo`, `BlockStateParser`, GeckoLib 4.8.6, FTB Chunks (optionnel, API `ClaimedChunkEvent`), Mixin + MixinExtras, JUnit 5, GameTests, Blockbench (skills `blockbench-*`), Python (outils de `structures/`).

**Spec:** `CAHIER_DES_CHARGES.md` §14 quater (en entier), §9.2 (Étal jamais au spawn), §6.1-6.2 (warps, kits, `/broadcast`), §12.2 (Autel), §11 (Tableau des Contrats, Plaques), §14 bis (écrans MCEF), §15, §16, §17 ; `structures/spawn/CONCEPTION.md`, `structures/spawn/reperes.json` ; contrat `docs/ARCHITECTURE.md` §3.14, §3.15, §3.16, §3.17.

**Dépendances:** M0a (config, registres dont `STRUCTURE_TYPES` / `STRUCTURE_PIECES`, réseau, `Guard`, `SkyzerData`, `Perms`, `Texts`, `ProtectedBlock`, `DataDir`, `JsonFiles`), M0b (`WebNet`, `WebActionRouter`, `WebScreens`, `WebScreen`, kit), M2 (`EconomyService`, `Money`, `economy.FortuneRanking.top` — le classement `fortune` est enregistré **ici**, Tâche 19), M0a (`core.command.SkzRoot.literal()` : racine `/skz` commune — chaque sous-commande de ce plan est ajoutée par `SkzRoot.literal().then(...)` dans le `RegisterCommandsEvent` du système, avec `.requires(Perms.command("skz.<sous>", false))` → nœud `skyzer_beyond.command.skz.<sous>` ; `DataDir.installDefaults()` et `src/main/resources/defaults/skyzer_beyond/index.txt` pour les fichiers d'exemple ; `Guard.near(p, dim, pos, max)`), M0b (`WebScreens.declare`, `WebNet.open(p, screen, init, @Nullable pos)`, `WebNet.push`, `WebActionRouter.register(screen, action, (ServerPlayer p, JsonObject payload) -> …)`, `WebSessions.current(p)` / `pos(p)`, `WebJson.item` / `text`), M1 (`sceau.SceauAuthenticatedEvent` : `getPlayer()`, `isNewAccount()`, `viaSession()`), M3 (`essentials.warp.WarpScreen.open(ServerPlayer, @Nullable BlockPos)` qui contrôle lui-même la proximité de l'Arche par `WebSessions.pos`, `WarpService.get(server).visibleTo(ServerPlayer)`, `essentials.teleport.TeleportService.start(ServerPlayer, TeleportTarget, String cooldownKey, boolean cancelOnMove)`, `essentials.kit.KitScreens.open(ServerPlayer, @Nullable BlockPos)`, `KitService.get(server).all()` / `allowedFor(ServerPlayer)`, `essentials.world.BroadcastEvent`), M7 facultatif (livre ouvert par l'action réservée `kit:open` `{"screen":"book"}`, sans nommer de classe de M7), M8 facultatif (**Tâche 28 seulement**, exécutée après M8 : `contracts.profile.AvatarJson.of(...)` → `{uuid, frame, name}` ; M0b : `mod://skyzer_beyond/avatar/<32hex>.png`, `html/kit/avatar.js` `renderAvatar`, `html/kit/frames.css`), (`world.entity.ai.TickThrottle` et `world.entity.SkyzerGeoEntity` sont **créés ici**, Tâche 16, propriétaire unique). Blocs **seulement posés** ici, définis ailleurs : `comptoir`, `terminal_commande` (M4), `borne` (M2), `relais_postal` (M6), `tableau_contrats`, `plaque_ordre` (M8), `autel_recompenses` (M9). Un bloc d'un plan non encore exécuté reste lodestone (Tâche 15). Fournisseurs facultatifs : M13 (rumeur « ruine »), M15 (rumeur « Gardien », classements `guardian_<id>`), M16/M17 (événements), M8 (classements `contracts_week`, `contracts_total`), M17 (`final_boss`).

**Critères §18:** 55, 56, 57, 58 (et 36 pour le démarrage sans erreur).

## Global Constraints

- Format `.schem` **Sponge v2 et v3** ; pas de `.nbt` vanilla ni `.schematic`. WorldEdit (GPL v3) : **ne pas le copier** ; implémenter d'après la spécification publique Sponge (`SpongePowered/Schematic-Specification`, fichiers `versions/schematic-2.md` et `schematic-3.md`).
- Bloc absent au chargement → **bloc de repli configurable** (défaut `minecraft:stone`) + **un seul** avertissement par id ; jamais de crash.
- `minecraft:air` du `.schem` = dégager ; `minecraft:structure_void` = ne rien toucher.
- Spawn : `structures/spawn/spawn_seuil_des_eveilles.schem` (v2, DataVersion 3465, 133 × 54 × 133, `Offset` (-66, -6, -66), métadonnée `SkyzerSolY` = 6, 128 entrées de palette, 13 lodestones, 679 465 air, 156 624 structure_void) — **ne pas le redessiner** ; sol du spawn en y = 0 du repère, on marche en y = 1.
- Recherche : spirale par pas de **16** blocs autour du centre (défaut 0, 0) jusqu'à **512** blocs ; terrain évalué **sans générer de chunk** (`getBaseHeight(..., WORLD_SURFACE_WG, ...)` + source de biomes) ; refus si un échantillon est dans `#minecraft:is_ocean`, `#minecraft:is_river`, `#minecraft:is_deep_ocean` ou sous le niveau de la mer ; dénivelé (quantile 90 % − quantile 10 %) ≤ **12** ; aucun départ de structure majeure dans l'emprise + marge ; sinon **le moins mauvais** + avertissement.
- Hauteur de pose = **médiane** des hauteurs sous l'emprise ; comblement des vides jusqu'à **16** blocs sous le sol ; couronne de **24** blocs sans marche de plus d'**un** bloc ; avenues prolongées en `minecraft:dirt_path` ; état « posé » écrit **après** la pose complète ; tout est posé **avant** l'entrée du premier joueur.
- Zone protégée = emprise + **32** blocs (configurable), couvre la couronne. Permission de contournement `skyzer_beyond.spawn.bypass` (sauf `NO_ETAL`, jamais contournable). Les **Étals ne vont jamais au spawn**.
- Ids de registre fixés par `reperes.json` repris tels quels : `arche_voyage`, `pantheon`, `presentoir_kits`, `pupitre_accueil`, `pylone`, `aubergiste`, `tableau_rumeurs`, `enseigne_taverne`, `sentinelle` (+ ceux des autres plans).
- Tous les écrans par MCEF ; tout texte visible par clés `en_us` + `fr_fr` (les contenus d'administration — Pupitre, rumeurs de lore, catalogue de la taverne — sont des données FR/EN éditées par le staff, pas des clés).
- Argent en `long` de centimes ; achat à la taverne atomique (débit puis remise dans le même appel serveur) ; paquets validés côté serveur (`Guard.near`, `Guard.realPlayer`, bornes).
- Aucun chargement forcé de chunk hors de la pose du spawn ; jamais de `getBlockState` sur un chunk absent dans une boucle de tick (note BDC).
- Mixins : un par besoin (feu, liquides), en dernier recours.
- Lancement de Minecraft uniquement par `docs/LANCER.md`.
- Traductions des pages (contrat i18n de M0b) : chaque écran du spawn est déclaré avec ses préfixes — `WebScreens.declare("pantheon", "skyzer_beyond.spawn.pantheon.")`, `declare("welcome", "skyzer_beyond.spawn.welcome.")`, `declare("rumeurs", "skyzer_beyond.spawn.rumeurs.")`, `declare("taverne", "skyzer_beyond.spawn.taverne.")` (dans `SpawnSetup.declareScreens()`) ; toute clé lue par une page (`data-i18n`, `Kit.t('…')`) est sous son préfixe, `skyzer_beyond.web.kit.` ou `skyzer_beyond.web.<écran>.` (`WebResourcesTest` de M0b) ; noms de classements, d'événements et contenus d'administration arrivent déjà rendus (`WebJson.text`, données FR/EN). Aucun écran de ce plan ne pousse d'état périodique : `WebNet.push` en réponse aux actions, pas de `WebNet.patch`.
- **Commit puis `git push origin master` après chaque tâche vérifiée** : dépôt **public** `origin` (https://github.com/JLSkyzer/skyzer-adventure-beyond), branche `master` ; seulement les fichiers de la tâche (`git status` et `git diff` relus avant), jamais de secret, de jar ni d'asset extrait d'un autre mod. Chaque étape « Commit » de ce plan est suivie de ce `git push`.

## Review Focus

1. **Mod qui casse ou pose sans publier d'événement Forge** (foreuse, mineur numérique, canon de Create Big Cannons à projectile propre, armes TaCZ à explosion maison) → attendu : la zone tient pour tout ce qui passe par `BreakEvent`, `EntityPlaceEvent`, `ExplosionEvent`, `PistonEvent`, `ProjectileImpactEvent` ; les autres cas sont essayés en jeu (Tâche 25) et toute brèche constatée est notée dans `tasks/todo.md` avec le mod et l'outil (test `ZoneGameTests.deployeurCreateRefuse`, Tâche 12).
2. **Arrêt brutal pendant la pose du spawn** → attendu : au redémarrage l'état n'est pas « posé », la pose reprend depuis le début au même emplacement mémorisé (test `SpawnStateTest.reprendApresCrash`, Tâche 10).
3. **Monde dont tout le rayon est océan ou montagne** → attendu : emplacement le moins mauvais (hors eau si possible), avertissement au log, `/skz spawn info` l'indique (tests `SpawnSiteFinderTest.oceanPartout`, `.montagnes`, Tâche 8).
4. **`.schem` corrompu, tronqué ou d'une version inconnue fourni par le staff** → attendu : `SchemFormatException` au message clair, commande qui répond une erreur, rien de posé (test `SchemReaderTest.tronqueRefuse`, Tâche 1).
5. **Joueur qui se connecte pendant que le spawn n'est pas encore posé** (serveur dédié lent) → attendu : impossible, la pose se fait dans `ServerStartedEvent` avant le premier tick qui traite les connexions ; vérifié en jeu (Tâche 25) et protégé par `SpawnBootstrapGameTest.etatPoseApresDemarrage`.

---

## Structure des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/schem/
  SchemSetup.java  SchemConfig.java
  SchemFile.java  SchemReader.java  SchemFormatException.java  Varints.java        (T1)
  SchemPalette.java  MissingBlocks.java                                            (T2)
  SchemTransform.java                                                              (T3)
  SchemPlacer.java  PlacementTask.java  PlaceSettings.java  TerrainMode.java
  SchemMarkers.java  SchemMarkerHandler.java                                        (T4)
  terrain/HeightGrid.java  terrain/TerrainShaper.java  terrain/RingPlan.java  terrain/TerrainApplier.java (T5)
  SchemStructure.java  SchemPiece.java  StructureStates.java                       (T6)
  SchemLibrary.java  SchemCommands.java                                            (T7)
src/main/java/fr/eriniumgroup/skyzer/spawn/
  SpawnSetup.java  SpawnConfig.java
  site/HeightSampler.java  site/BiomeSampler.java  site/SpawnSiteFinder.java  site/SiteResult.java (T8)
  site/WorldSamplers.java  site/StructureAvoidance.java                            (T9)
  SpawnState.java  SpawnBootstrap.java  SpawnFootprint.java                        (T10)
  SpawnCommands.java                                                               (T14)
  markers/Reperes.java  markers/SpawnMarkers.java                                  (T15)
  block/SpawnBlocks.java (XxxContent)  block/*                                     (T17-T24)
  board/Leaderboards.java  board/LeaderboardProvider.java  board/LeaderboardEntry.java  board/PantheonBlock*.java (T19)
  welcome/WelcomeContent.java  welcome/PupitreBlock*.java                          (T21)
  event/WorldEventRegistry.java  event/WorldEventType.java  event/WorldEventStatus.java  event/PylonBlock*.java (T22)
  tavern/RumorSources.java  tavern/RumorSource.java  tavern/Rumor.java  tavern/RumorBoard*.java (T23)
  tavern/TavernCatalog.java  tavern/TavernEffectRules.java  tavern/Aubergiste.java  tavern/TavernItems.java (T24)
src/main/java/fr/eriniumgroup/skyzer/protection/zone/
  Zone.java  ZoneFlag.java  ZoneService.java  ZoneRules.java  ZoneEvents.java  ZoneRepel.java (T11-T12)
src/main/java/fr/eriniumgroup/skyzer/mixin/zone/FireBlockMixin.java  FlowingFluidMixin.java (T12)
src/main/java/fr/eriniumgroup/skyzer/compat/ftbchunks/FtbChunksZoneGuard.java     (T13)
src/main/java/fr/eriniumgroup/skyzer/world/entity/SkyzerGeoEntity.java            (T16, propriétaire unique)
src/main/java/fr/eriniumgroup/skyzer/world/entity/ai/TickThrottle.java           (T16, propriétaire unique)
src/main/java/fr/eriniumgroup/skyzer/spawn/entity/SpawnSentinel.java              (T16)
src/main/java/fr/eriniumgroup/skyzer/client/spawn/...  (rendus, son de taverne, infobulle du Pylône)
src/main/resources/assets/skyzer_beyond/schem/spawn_seuil_des_eveilles.schem  (copie du fichier validé)
src/main/resources/assets/skyzer_beyond/schem/test/mini_v2.schem  mini_v3.schem  (T1, écrits par l'outil)
src/main/resources/data/skyzer_beyond/spawn/reperes.json  (copie de structures/spawn/reperes.json)
structures/outils_communs/schem_fixtures.py  (T1)
src/test/java/fr/eriniumgroup/skyzer/schem/...  spawn/...  protection/zone/...
src/main/java/fr/eriniumgroup/skyzer/gametest/SchemGameTests.java  ZoneGameTests.java  SpawnGameTests.java  SpawnBlocksGameTests.java
```

Chaque système a son `XxxSetup.init(IEventBus)` appelé par `SkyzerBeyond` ; ses objets sont dans `XxxContent` ; sa config par `XxxConfig.define(b)` appelée par `SkyzerServerConfig`.

---

### Tâche 1 : Lecteur `.schem` (v2 et v3)

**Files:**
- Create: `schem/SchemFile.java`, `SchemReader.java`, `SchemFormatException.java`, `Varints.java`
- Create: `structures/outils_communs/schem_fixtures.py` (écrit `mini_v2.schem` et `mini_v3.schem` dans `src/main/resources/assets/skyzer_beyond/schem/test/`)
- Copy: `structures/spawn/spawn_seuil_des_eveilles.schem` → `src/main/resources/assets/skyzer_beyond/schem/spawn_seuil_des_eveilles.schem` (copie binaire, comparer le SHA-256)
- Test: `src/test/java/fr/eriniumgroup/skyzer/schem/SchemReaderTest.java`, `VarintsTest.java`

**Interfaces:**
- Consumes: `NbtIo.readCompressed(InputStream)` (vérifié).
- Produces:
  - `SchemReader.read(InputStream in) -> SchemFile` (contrat §3.15), lève `SchemFormatException` (sous-classe d'`IOException`) avec un message qui nomme le champ.
  - `SchemFile` : `int width()`, `int height()`, `int length()`, `int version()`, `int dataVersion()`, `BlockPos offset()` (décalage effectif, voir règle), `List<String> palette()` (états en texte, index = id de palette), `int paletteIndexAt(int x, int y, int z)`, `String stateStringAt(int x, int y, int z)`, `BlockState stateAt(int x, int y, int z)` (contrat ; résolution par `SchemPalette`, Tâche 2), `List<SchemBlockEntity> blockEntities()`, `List<SchemEntity> entities()`, `CompoundTag metadata()`, `List<SchemMarker> markers()`.
  - `record SchemBlockEntity(BlockPos pos, String id, CompoundTag data)` (v2 : données à plat sans `Pos`/`Id` ; v3 : compound `Data`) ; `record SchemEntity(Vec3 pos, String id, CompoundTag data)` ; `record SchemMarker(String type, BlockPos pos, CompoundTag data)` lus dans `Metadata.SkyzerMarqueurs` (liste de compounds `Type` (string), `Pos` (int[3]), `Data` (compound facultatif)).
  - `Varints.decode(byte[] data, int expectedCount) -> int[]` (varints LEB128 non signés ; erreur si le compte diffère).
  - Règle d'indice : `index = x + z * width + y * width * length`. Règle de décalage : si `Metadata` contient `WEOffsetX/Y/Z` (fichiers de WorldEdit) → `offset = (WEOffsetX, WEOffsetY, WEOffsetZ)` ; sinon `offset = Offset` (fichiers du mod). Une case (x, y, z) du fichier va en `ancre + offset + (x, y, z)` avant rotation.
  - Racines acceptées : v2 = compound racine nommé `Schematic` portant `Version` 2 ; v3 = compound racine contenant un compound `Schematic` portant `Version` 3 (`Blocks{Palette, Data, BlockEntities}`, `Entities`). Toute autre version → `SchemFormatException("Version")`.
- Contenu des fixtures (même contenu en v2 et v3, 3 × 3 × 3, `Offset` (-1, 0, -1)) : y = 0 tout `minecraft:stone` sauf (1,0,1) `minecraft:lodestone` ; y = 1 : (0,1,0) `minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]`, (2,1,0) `minecraft:chest[facing=north,type=single,waterlogged=false]` avec block entity `{Items:[{Slot:0b,id:"minecraft:diamond",Count:1b}]}`, (0,1,2) `waystones:waystone[facing=north,half=lower,waterlogged=false]`, (2,1,2) `minecraft:structure_void`, reste `minecraft:air` ; y = 2 tout `minecraft:structure_void` ; une entité `minecraft:armor_stand` en (1,5 ; 1,0 ; 1,5) ; marqueur `{Type:"test", Pos:[1,1,1], Data:{k:"v"}}`.

- [ ] **Step 1 : tests qui échouent**

```java
@Test void leVraiSpawnSeLit() throws IOException {
    SchemFile f = SchemReader.read(res("/assets/skyzer_beyond/schem/spawn_seuil_des_eveilles.schem"));
    assertEquals(2, f.version()); assertEquals(3465, f.dataVersion());
    assertEquals(133, f.width()); assertEquals(54, f.height()); assertEquals(133, f.length());
    assertEquals(new BlockPos(-66, -6, -66), f.offset());
    assertEquals(6, f.metadata().getInt("SkyzerSolY"));
    assertEquals(128, f.palette().size());
    assertEquals(13, compter(f, "minecraft:lodestone")); assertEquals(679_465, compter(f, "minecraft:air"));
    assertEquals(156_624, compter(f, "minecraft:structure_void"));
    // le Comptoir : repère (0, 2, -40) du centre → case (66, 8, 26)
    assertEquals("minecraft:lodestone", f.stateStringAt(66, 8, 26));
    assertTrue(f.blockEntities().isEmpty());
}
@Test void v2EtV3DonnentLeMemeContenu() { /* mêmes stateStringAt sur les 27 cases, même block entity (pos (2,1,0), id minecraft:chest, diamant), même entité, même marqueur */ }
@Test void weOffsetPrioritaire() { /* fixture v2 réécrite en mémoire avec Metadata WEOffsetX=-5,WEOffsetY=0,WEOffsetZ=-5 → offset (-5,0,-5) */ }
@Test void versionInconnueRefusee() { /* Version 4 → SchemFormatException dont le message contient "Version" */ }
@Test void tronqueRefuse() { /* 100 premiers octets du gzip → SchemFormatException (pas d'EOFException brute) */ }
@Test void blockDataDeMauvaiseLongueur() { /* BlockData avec 26 varints pour 27 cases → SchemFormatException contenant "BlockData" */ }
// VarintsTest
@Test void varints() { assertArrayEquals(new int[]{0, 127, 128, 300}, Varints.decode(new byte[]{0, 0x7f, (byte) 0x80, 1, (byte) 0xac, 2}, 4)); }
```

- [ ] **Step 2 :** écrire `schem_fixtures.py` (encodeur NBT minimal, varints, gzip, même style que `structures/spawn/outils/rendu.py` mais sans en copier le module), le lancer `python -I structures/outils_communs/schem_fixtures.py src/main/resources/assets/skyzer_beyond/schem/test` ; `./gradlew test --tests '*SchemReaderTest' --tests '*VarintsTest'` → FAIL.
- [ ] **Step 3 :** implémenter (`stateAt` délègue à `SchemPalette.shared()` de la Tâche 2 ; jusqu'à la Tâche 2, elle lève `UnsupportedOperationException` — non testée ici).
- [ ] **Step 4 :** → PASS.
- [ ] **Step 5 : commit** — `git add src/main/java/fr/eriniumgroup/skyzer/schem src/test/java/fr/eriniumgroup/skyzer/schem structures/outils_communs src/main/resources/assets/skyzer_beyond/schem` ; `git commit -m "M12bis : lecteur .schem Sponge v2/v3 maison"`.

---

### Tâche 2 : Résolution de la palette, bloc de repli, avertissement unique

**Files:**
- Create: `schem/SchemPalette.java`, `MissingBlocks.java`, `SchemConfig.java`, `SchemSetup.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/schem/MissingBlocksTest.java` ; GameTest `SchemGameTests.paletteAvecModAbsent`

**Interfaces:**
- Consumes: `BlockStateParser.parseForBlock(HolderLookup<Block>, String, boolean)` (vérifié), `BuiltInRegistries.BLOCK.asLookup()`.
- Produces:
  - `SchemConfig.define(b)` : section `schem` — `enabled`, `fallbackBlock` (`"minecraft:stone"`), `ticksBudgetMillis` (`20` : budget de pose par tick serveur), `maxBlocksPerTick` (`20000`).
  - `SchemPalette` : `static SchemPalette resolve(List<String> palette, HolderLookup<Block> blocks, BlockState fallback, MissingBlocks report)` ; `BlockState state(int index)` ; `boolean isVoid(int index)` (`minecraft:structure_void`) ; `boolean isAir(int index)`. Un état dont le **bloc** existe mais dont une propriété est inconnue → état par défaut du bloc + avertissement ; bloc inconnu → `fallback` + avertissement.
  - `MissingBlocks` : `boolean report(String blockId, String context)` → vrai la première fois par id pour toute la durée du serveur (un seul `LOGGER.warn` : `"[schem] bloc absent <id> dans <context> : remplacé par <fallback>"`), `Set<String> seen()`, `void clear()` (au `ServerStoppedEvent`).
- [ ] **Step 1 :** `MissingBlocksTest` : `unSeulAvertissementParId` (`report("waystones:waystone","a")` vrai, second appel faux, autre id vrai) ; GameTest `paletteAvecModAbsent` : résout `mini_v2` → index de `waystones:waystone[...]` donne `minecraft:stone` (environnement de dev : Waystones absent), `seen()` contient `waystones:waystone`.
- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter (`SchemFile.stateAt` utilise désormais une palette résolue paresseusement avec la config courante). **Step 4 :** `./gradlew test` et `runGameTestServer` (verrou) → PASS.
- [ ] **Step 5 : commit** — `git commit -m "M12bis : palette .schem, bloc de repli et avertissement unique"`.

---

### Tâche 3 : Transformations (rotation, miroir)

**Files:**
- Create: `schem/SchemTransform.java` ; Test: `SchemTransformTest.java`

**Interfaces:**
- Produces: `static BlockPos SchemTransform.apply(BlockPos rel, Rotation r, Mirror m)` — miroir appliqué **avant** la rotation, autour de l'ancre (0, 0, 0) du repère (comme `StructureTemplate.calculateRelativePosition`) : `Mirror.LEFT_RIGHT` inverse z, `FRONT_BACK` inverse x ; rotation horaire vue de dessus : `CLOCKWISE_90` (x, z) → (−z, x), `CLOCKWISE_180` → (−x, −z), `COUNTERCLOCKWISE_90` → (z, −x) ; `static BoundingBox bounds(SchemFile f, BlockPos anchor, Rotation r, Mirror m)` ; états : `state.mirror(m).rotate(r)` (vérifiés sur `BlockStateBase`).
- [ ] **Step 1 :** tests : `rotations` (`(1,0,2)` → CW90 `(-2,0,1)`, CW180 `(-1,0,-2)`, CCW90 `(2,0,-1)`), `miroirAvantRotation` (`(1,0,2)`, `FRONT_BACK` puis CW90 → `(-2,0,-1)`), `boiteDuSpawnSansRotation` (`bounds(spawn, (0,64,0), NONE, NONE)` = de (-66,58,-66) à (66,111,66)).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : rotation et miroir des .schem"`.

---

### Tâche 4 : Pose précise sur plusieurs ticks (`SchemPlacer`, `PlacementTask`, marqueurs)

**Files:**
- Create: `schem/SchemPlacer.java`, `PlacementTask.java`, `PlaceSettings.java`, `TerrainMode.java`, `SchemMarkers.java`, `SchemMarkerHandler.java`
- Test: GameTests `SchemGameTests.poseMiniV2`, `.poseRotee`, `.airDegageVoidPreserve`, `.blockEntityEtEntite`, `.marqueurAppele`, `.poseRepartieSurPlusieursTicks`

**Interfaces:**
- Consumes: Tâches 1-3 ; `BlockEntity.loadStatic(BlockPos, BlockState, CompoundTag)` et `EntityType.create(CompoundTag, Level)` (vérifiés).
- Produces (contrat §3.15, complété) :
  - `record PlaceSettings(Rotation rotation, Mirror mirror, TerrainMode terrain, Map<BlockPos, Consumer<ServerLevel>> markers)` (clés de `markers` = positions **relatives** au repère du `.schem`, avant rotation) ; `PlaceSettings.DEFAULT`.
  - `enum TerrainMode { BURIED, BEARD, ENCAPSULATED, NONE }`.
  - `SchemPlacer.place(ServerLevel level, SchemFile file, BlockPos origin, PlaceSettings settings) -> PlacementTask` (contrat) — la tâche est enregistrée auprès d'un ordonnanceur (`TickEvent.ServerTickEvent` END) qui appelle `step` avec `ticksBudgetMillis`.
  - `PlacementTask` : `boolean done()`, `CompletableFuture<Void> future()` (contrat) ; **ajouts** : `boolean step(long nanosBudget)` (pose dans l'ordre : terrassement préalable (Tâche 5) → blocs couche par couche du bas vers le haut → block entities → entités → marqueurs du `PlaceSettings` → marqueurs `SkyzerMarqueurs` via `SchemMarkers` ; rend `true` quand fini), `void runToCompletion()` (boucle `step` sans budget, pour la pose bloquante du spawn), `double progress()`.
  - Pose d'un bloc : `structure_void` → rien ; `air` → `setBlock(air)` seulement si le bloc présent n'est pas déjà de l'air ; autres → `setBlock(state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)` (pas de mise à jour des voisins pendant la pose ; une passe finale `updateNeighbourShapes` couche par couche pour les escaliers, vitres et barrières) ; les chunks touchés sont chargés par `level.getChunk(cx, cz)` **au moment de la pose** (pose précise uniquement).
  - `SchemMarkers.register(String type, SchemMarkerHandler h)` (double enregistrement → `IllegalStateException`) ; **`static boolean isRegistered(String name)`** (vrai si un gestionnaire est enregistré pour ce type ; consommé par M15 pour n'enregistrer `arena_core` qu'une fois et vérifier sa présence) ; `interface SchemMarkerHandler { void apply(WorldGenLevel level, BlockPos worldPos, Rotation rotation, CompoundTag data, RandomSource random); }` — même poignée pour la pose précise et la génération (Tâche 6) ; type inconnu → un avertissement par type.
- [ ] **Step 1 : GameTests qui échouent** (gabarit vide 16 × 8 × 16 du projet ; si M0a n'en fournit pas, créer `data/skyzer_beyond/structures/gametest/empty16.nbt` avec l'outil `structure_block` d'un monde de test ou un script Python NBT, première couche en y = 1 — note BDC) : `poseMiniV2` (après `runToCompletion`, (ancre+(-1,0,-1)) = pierre, lodestone au centre, coffre contenant un diamant, escalier `facing=north`) ; `poseRotee` (CW90 : escalier `facing=east`, coffre à la position tournée) ; `airDegageVoidPreserve` (bloc de laine placé avant la pose sur la case `air` → disparu ; laine sur la case `structure_void` → intacte) ; `blockEntityEtEntite` (un `ArmorStand` à ±0,1 de la position attendue) ; `marqueurAppele` (`SchemMarkers.register("test", …)` appelé une fois avec `data.getString("k") == "v"`) ; `marqueurEnregistreConnu` (`isRegistered("test_connu")` faux, puis `register("test_connu", …)` → vrai ; `isRegistered("inconnu")` faux ; second `register("test_connu", …)` → `IllegalStateException`) ; `poseRepartieSurPlusieursTicks` (`maxBlocksPerTick` = 5 → `done()` faux au premier tick, vrai avant 10 ticks).
- [ ] **Step 2 :** `runGameTestServer` → FAIL. **Step 3 :** implémenter. **Step 4 :** → PASS (lire `All N required tests passed`).
- [ ] **Step 5 : commit** — `"M12bis : pose précise des .schem sur plusieurs ticks, marqueurs"`.

---

### Tâche 5 : Adaptation au terrain de la pose précise (remblai, dégagement, raccord)

**Files:**
- Create: `schem/terrain/HeightGrid.java`, `TerrainShaper.java`, `RingPlan.java`, `TerrainApplier.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/schem/terrain/TerrainShaperTest.java` ; GameTest `SchemGameTests.remblaiSousLaStructure`

**Interfaces:**
- Produces:
  - `final class HeightGrid` : grille `int[w][l]` avec origine monde (`minX`, `minZ`) ; `int at(int x, int z)` ; `boolean inside(int x, int z)`.
  - `boolean[][] TerrainShaper.footprint(SchemFile f, int solIndexY)` : colonnes dont au moins une case de y ≤ `solIndexY` n'est pas `structure_void`.
  - `RingPlan TerrainShaper.planRing(HeightGrid natural, boolean[][] footprint, int baseY, int ringWidth)` → `int target(int x, int z)` pour chaque colonne de la couronne : distance `d` au bord de l'emprise (distance de Tchebychev en colonnes), `t = d / ringWidth`, `s = t*t*(3-2t)`, `target = round(baseY + (natural - baseY) * s)` ; puis **relaxation** : répéter jusqu'à stabilité « une colonne ne diffère pas de plus de 1 de ses 4 voisines » en rapprochant d'abord les colonnes les plus proches de l'emprise (la colonne d'emprise vaut `baseY`, la colonne extérieure `natural`) ; `List<int[]> violations()` (colonnes du bord extérieur où |natural − voisine| > 1 reste inévitable — journalisé).
  - Remblai et déblai : `TerrainApplier.apply(ServerLevel, PlacementPlan)` — sous l'emprise : comblement de toute case non solide (air, eau, lave, `cave_air`) de `baseY − 16` à `baseY − 1` hors cases du `.schem` non void ; colonnes sous `baseY − 6` (sous les fondations) remplies depuis le sol naturel jusqu'aux fondations (cahier §14 quater étape 3 : « pierre, puis les blocs de surface du biome en dessus ») : `minecraft:stone` en bas, puis les **4** cases du haut de la colonne comblée = blocs du biome — la plus haute = bloc de **surface** de la colonne (lu à l'ancienne surface naturelle de cette colonne ; si elle n'en a pas, la colonne naturelle la plus proche hors emprise ; repli `grass_block`), les 3 dessous = **sous-surface** (même source ; repli `dirt`) ; colonne comblée de moins de 4 cases → seulement les cases de biome, du haut vers le bas ; découpage pur `TerrainShaper.fillLayers(int naturalTop, int fillTop, int surfaceDepth = 1, int subDepth = 3) → List<FillLayer>` (`record FillLayer(int fromY, int toY, LayerKind kind)`, `LayerKind { STONE, SUBSURFACE, SURFACE }`) ; au-dessus de l'emprise : terrain au-dessus du sommet du `.schem` retiré (air) ; couronne : remblai jusqu'à `target` (bloc de surface = bloc de surface d'origine de la même colonne, sous-surface = les 3 blocs sous l'ancienne surface, repli `grass_block` / `dirt` / `stone`), déblai au-dessus de `target` (air) ; végétation : tout arbre dont un tronc (`#minecraft:logs`) touche une colonne modifiée est retiré entièrement (remplissage par voisinage des `#logs` et `#leaves` non persistants, au plus 2 000 blocs) ; plantes au-dessus d'une colonne abaissée retirées avec elle.
  - Modes : `BEARD` = tout ce qui précède ; `BURIED` = pas de couronne, pas de dégagement au-dessus, seulement le comblement sous l'emprise ; `ENCAPSULATED` = `BEARD` + coque de `minecraft:stone` d'épaisseur 1 autour des faces non void exposées à l'air sous `baseY` ; `NONE` = rien.
- [ ] **Step 1 : tests qui échouent**

```java
@Test void couronneSansMarche() {   // colline : naturel = 70 + 0,3 × distance au centre, emprise carrée 20 × 20 au centre, base 70, couronne 24
    RingPlan p = TerrainShaper.planRing(colline(80, 80), carre(20), 70, 24);
    assertMaxStep(p, 1);
    assertEquals(70, p.target(bordInterieurX, z0));
    assertEquals(naturel(bordExterieurX, z0), p.target(bordExterieurX, z0));
}
@Test void plat() { /* naturel 64 partout, base 64 → target = 64 partout */ }
@Test void falaiseSignalee() { /* naturel 100 au bord extérieur, base 64, couronne 24 → violations() non vide */ }
@Test void emprisDuSpawn() { /* footprint(spawn, 6) : (66,66) vrai, (0,0) faux (coin de l'octogone hors emprise) */ }
@Test void remplissagePierrePuisSurface() {
    // sol naturel 60, haut du comblement 70 → STONE 61..66, SUBSURFACE 67..69, SURFACE 70
    assertEquals(List.of(new FillLayer(61, 66, STONE), new FillLayer(67, 69, SUBSURFACE), new FillLayer(70, 70, SURFACE)),
                 TerrainShaper.fillLayers(60, 70, 1, 3));
    // comblement de 2 cases → SUBSURFACE 61, SURFACE 62 ; aucun STONE
    assertEquals(List.of(new FillLayer(61, 61, SUBSURFACE), new FillLayer(62, 62, SURFACE)), TerrainShaper.fillLayers(60, 62, 1, 3));
}
```

- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter ; brancher le terrassement en tête de `PlacementTask` selon `PlaceSettings.terrain`. **Step 4 :** JUnit PASS ; GameTest `remblaiSousLaStructure` (mini_v2 posé 3 blocs au-dessus d'un sol de terre avec un trou d'air → trou comblé, aucune case d'air entre le sol et la structure) PASS ; GameTests `remblaiSurfaceDuBiomeHerbe` (sol naturel d'herbe sur terre sur pierre, mini_v2 posé 10 blocs au-dessus → sous la structure, de bas en haut : pierre, 3 `dirt`, 1 `grass_block`) et `remblaiSurfaceDuBiomeSable` (sol de `sand` sur `sandstone` → bloc du haut `sand`, sous-surface `sandstone`) PASS.
- [ ] **Step 5 : commit** — `"M12bis : terrassement de la pose précise (remblai, dégagement, couronne)"`.

---

### Tâche 6 : Type de structure de génération `SchemStructure` (découpé par chunk)

**Files:**
- Create: `schem/SchemStructure.java`, `SchemPiece.java`, `StructureStates.java`
- Create: `src/main/resources/data/skyzer_beyond/worldgen/structure/debug/schem_demo.json` (dans **aucun** `structure_set` : posée seulement par `/place structure`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/schem/SchemStructureCodecTest.java` ; GameTest `SchemGameTests.pieceSeDecoupeParChunk`

**Interfaces:**
- Consumes: `ModRegistries.STRUCTURE_TYPES`, `STRUCTURE_PIECES` (M0a) ; `Structure(StructureSettings)`, `findGenerationPoint(GenerationContext)`, `GenerationStub(BlockPos, Consumer<StructurePiecesBuilder>)`, `StructurePiece(StructurePieceType, int, BoundingBox)`, `StructurePiece(StructurePieceType, CompoundTag)`, `postProcess(WorldGenLevel, StructureManager, ChunkGenerator, RandomSource, BoundingBox, ChunkPos, BlockPos)`, `addAdditionalSaveData(StructurePieceSerializationContext, CompoundTag)`, `StructurePieceType.ContextlessType` (tous vérifiés) ; `ChunkGeneratorStructureState`, `StructurePlacement.isStructureChunk(state, cx, cz)` (vérifiés) ; `TerrainAdjustment` (`NONE`, `BURY`, `BEARD_THIN`, `BEARD_BOX` — vérifié : pas d'`ENCAPSULATE` en 1.20.1).
- Produces:
  - `SchemStructure extends Structure` (contrat §3.15), codec : réglages communs (`Structure.settingsCodec`) + `pieces` : liste de `{ "schem": "<nom>", "offset": [x,y,z], "weight": n, "slot": "<nom de place>" }` (une pièce tirée au hasard par `slot`, pondérée), `rotation` (`"random"` ou valeur fixe), `height` : `{ "type": "surface" | "fixed" | "below_surface", "value": n }` (`surface` = médiane de `getBaseHeight(WORLD_SURFACE_WG)` sur les 4 coins et le centre de l'emprise), `terrain` (`TerrainMode`), `avoid_other_structures` : `{ "radius_chunks": n, "all": bool, "sets": [...] }`.
  - **Décision (cohérence §14 ter / §14 quater)** : les Ruines ne sont **pas** assemblées par jigsaw ni stockées en `.nbt` ; §14 quater, plus récent et explicite (« toutes en `.schem` »), prévaut. Un « ensemble de pièces » = la liste `pieces` à places fixes ci-dessus.
  - Correspondance `TerrainMode` → `terrainAdaptation` vanilla écrite dans le JSON (champ `terrain_adaptation` des réglages) : `BURIED` → `bury`, `BEARD` → `beard_thin`, `ENCAPSULATED` → `beard_box`, `NONE` → `none` ; le mode du mod sert en plus au marqueur de couche de fondation.
  - `SchemPiece extends StructurePiece` : NBT `Schem` (nom), `Rot`, `Mir`, `Anchor` ; `postProcess` pose **seulement** les cases dans la `BoundingBox` du chunk reçue (`chunkBox`), puis les block entities et entités dont la position est dans ce chunk, puis les marqueurs `SkyzerMarqueurs` de ce chunk via `SchemMarkers` (avec `WorldGenLevel`) ; les `.schem` sont mis en cache par `SchemLibrary` (Tâche 7).
  - `StructureStates` : `static void capture(ServerLevel)` (`LevelEvent.Load` : association générateur de chunks → `ChunkGeneratorStructureState`) ; `static Optional<ChunkGeneratorStructureState> of(ChunkGenerator)`. `findGenerationPoint` refuse le point si `avoid_other_structures` trouve, dans le rayon, un chunk où `placement.isStructureChunk(state, cx, cz)` est vrai pour un `structure_set` autre que ceux du mod (`all = true` → tous les `possibleStructureSets()` hors espace `skyzer_beyond`).
- [ ] **Step 1 :** `SchemStructureCodecTest.allerRetour` (JSON de `schem_demo.json` décodé puis réencodé → égal ; décodage **sans** registres : tester seulement le sous-codec `PieceSpec` et `HeightSpec`) ; GameTest `pieceSeDecoupeParChunk` (une `SchemPiece` de `mini_v2` à cheval sur deux chunks : `postProcess` avec la boîte du premier chunk ne pose rien hors de cette boîte).
- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter ; `schem_demo.json` pose `test/mini_v2` en surface, `BEARD`. **Step 4 :** PASS.
- [ ] **Step 5 : commit** — `"M12bis : type de structure de génération .schem découpé par chunk"`.

---

### Tâche 7 : Bibliothèque de `.schem` et commande `/skz schem place`

**Files:**
- Create: `schem/SchemLibrary.java`, `SchemCommands.java` ; Modify: `lang` (`skyzer_beyond.schem.*`)
- Test: GameTests `SchemGameTests.commandePlace`, `.nomInconnu`, `.nomInvalide`

**Interfaces:**
- Consumes: `SkzRoot.literal().then(Commands.literal("schem").requires(Perms.command("skz.schem", false))…)` (nœud `skyzer_beyond.command.skz.schem` ; jamais de racine `skz` propre), `DataDir.of("schem")`.
- Produces:
  - `SchemLibrary.get(String name) -> Optional<SchemFile>` : nom `[a-z0-9_/]{1,64}` sans `..` ; cherche `config/skyzer_beyond/schem/<name>.schem` puis la ressource `/assets/skyzer_beyond/schem/<name>.schem` ; cache par nom (vidé par `/skz schem reload`) ; `List<String> names()` (suggestions).
  - `/skz schem place <nom> <x y z> [rotation] [miroir]` : rotation `none|cw90|cw180|ccw90`, miroir `none|left_right|front_back` ; mode de terrain : celui de la métadonnée `SkyzerTerrain` du fichier si présente, sinon `NONE` ; message de début, progression toutes les 10 %, message de fin avec le nombre de blocs et la durée ; `/skz schem reload`.
- [ ] **Step 1 :** GameTests : `commandePlace` (`skz schem place test/mini_v2 ~ ~ ~ cw90` exécutée par la console de test → blocs présents après fin de tâche), `nomInconnu` (message d'erreur `skyzer_beyond.schem.unknown`, rien posé), `nomInvalide` (`../x` refusé).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : commande /skz schem place et bibliothèque de .schem"`.

---

### Tâche 8 : Recherche de l'emplacement du spawn (fonctions pures)

**Files:**
- Create: `spawn/site/HeightSampler.java`, `BiomeSampler.java`, `SpawnSiteFinder.java`, `SiteResult.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/site/SpawnSiteFinderTest.java`

**Interfaces:**
- Produces:
  - `interface HeightSampler { int groundY(int x, int z); }` (y du dernier bloc solide) ; `interface BiomeSampler { boolean isWater(int x, int z); }` (océan, rivière, océan profond) ; `interface StructureProbe { boolean hasMajorStart(int chunkX, int chunkZ); }`.
  - `record SiteParams(int centerX, int centerZ, int radius, int step, int footprintHalf, int ringWidth, int zoneMargin, int maxRelief, int seaLevel, int sampleStep)` — défauts : 0, 0, **512**, **16**, 66, **24**, **32**, **12**, niveau de la mer du générateur, **4**.
  - `record SiteResult(int x, int z, int baseY, int relief, boolean valid, boolean water, String reason)`.
  - `SiteResult SpawnSiteFinder.find(SiteParams p, HeightSampler h, BiomeSampler b, StructureProbe s, boolean[][] footprint)` :
    1. candidats : tous les (cx + 16i, cz + 16j) à distance euclidienne ≤ `radius` du centre, **triés par distance croissante** (égalité : angle croissant depuis l'est) ;
    2. échantillons d'un candidat : une grille de pas `sampleStep` (4) couvrant l'emprise (133 × 133, masquée par `footprint`) **plus** la couronne (`ringWidth`) ; hauteurs mémorisées par position absolue (les candidats voisins partagent leurs échantillons) ;
    3. valable si : aucun échantillon `isWater` ni `groundY < seaLevel` ; `q90 − q10 ≤ maxRelief` sur les échantillons de l'emprise (quantiles par rang : `q(p) = trié[floor(p × (n − 1))]`) ; aucun `hasMajorStart` pour les chunks qui recouvrent l'emprise + `zoneMargin` ;
    4. premier valable → `valid = true`, `baseY` = **médiane** des hauteurs de l'emprise (`trié[(n − 1) / 2]`) ;
    5. aucun valable → candidat de score minimal, `score = (eau ? 1 000 000 : 0) + (structure ? 10 000 : 0) + relief` (égalité : le plus proche), `valid = false`, `reason` lisible (« relief 31 », « eau », « structure »).
  - Décision : pas d'échantillonnage **4** blocs (et non 1) sur la grille 133 × 133 : les biomes sont de toute façon résolus par quart de chunk (4 blocs) et la mémoïsation rend le coût total borné (environ 90 000 hauteurs pour le rayon maximal), mesuré en Tâche 26.
- [ ] **Step 1 : tests qui échouent** (terrains synthétiques)

```java
@Test void plat() { var r = find(h(64), noWater(), noStruct()); assertTrue(r.valid()); assertEquals(0, r.x()); assertEquals(0, r.z()); assertEquals(64, r.baseY()); }
@Test void collinesAuCentre() { /* h = 64 + 40·exp(-(x²+z²)/120²) : (0,0) refusé (relief > 12), retenu = premier candidat valable par distance ; assert distance(r) > 0 et relief ≤ 12 */ }
@Test void oceanAuCentre() { /* eau si x < 300 : retenu x ≥ 300 + 66 + 24 arrondi au pas de 16 (= 400), z = 0 */ }
@Test void oceanPartout() { /* eau partout → valid false, water true, reason contient "eau" */ }
@Test void montagnes() { /* h = 64 + 30·sin(x/20)·cos(z/20) → valid false, relief minimal parmi les candidats, reason contient "relief" */ }
@Test void structureEvitee() { /* départ majeur au chunk (0,0) → (0,0) refusé ; retenu hors emprise + 32 */ }
@Test void medianeEtQuantiles() { /* 101 hauteurs 0..100 : q10 = 10, q90 = 90, médiane = 50 */ }
@Test void sousLeNiveauDeLaMer() { /* h = 60, mer 63 → invalide (pas d'eau mais sous la mer) */ }
```

- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : recherche pure de l'emplacement du spawn"`.

---

### Tâche 9 : Échantillonneurs du monde (sans générer de chunk) et structures à éviter

**Files:**
- Create: `spawn/site/WorldSamplers.java`, `StructureAvoidance.java`
- Create: `src/main/resources/data/skyzer_beyond/tags/worldgen/structure_set/spawn_avoid.json` (`minecraft:villages`, `minecraft:pillager_outposts`, `minecraft:woodland_mansions`, `minecraft:desert_pyramids`, `minecraft:jungle_temples`, `minecraft:swamp_huts`, `minecraft:igloos`, `minecraft:ocean_monuments`, `minecraft:ancient_cities`, `minecraft:trail_ruins`, entrées `{"id": "<mod>:<set>", "required": false}` pour les ensembles majeurs des mods du pack lus dans `<instance>\.pourclaude\dumpcontent\` (villages et donjons de surface : When Dungeons Arise, Dungeons Enhanced, YUNG's, Explorify, Dungeon Crawl, Epic Structures) — liste établie à l'exécution à partir des fichiers du dump et recopiée dans ce JSON)
- Test: GameTest `SpawnGameTests.echantillonnageNeGenereRien`

**Interfaces:**
- Consumes: `ChunkGenerator.getBaseHeight(int, int, Heightmap.Types, LevelHeightAccessor, RandomState)`, `getBiomeSource().getNoiseBiome(int, int, int, Climate.Sampler)` (coordonnées en quarts : `QuartPos.fromBlock`), `ServerChunkCache.randomState()`, `getGeneratorState()`, `ChunkGeneratorStructureState.possibleStructureSets()`, `StructurePlacement.isStructureChunk`, `BiomeTags.IS_OCEAN`, `IS_RIVER`, `IS_DEEP_OCEAN` (tous vérifiés).
- Produces: `static HeightSampler WorldSamplers.heights(ServerLevel)` (`getBaseHeight(x, z, WORLD_SURFACE_WG, level, randomState) − 1`) ; `static BiomeSampler WorldSamplers.water(ServerLevel)` (biome à y = niveau de la mer) ; `static StructureProbe StructureAvoidance.probe(ServerLevel)` (ensembles du tag `#skyzer_beyond:spawn_avoid`).
- [ ] **Step 1 :** GameTest : appeler `heights(level).groundY` et `water(level).isWater` sur 200 positions à 20 000 blocs de toute zone chargée → `level.hasChunk(cx, cz)` reste faux pour chacune (note BDC `getBlockState` / `hasChunk`).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : échantillonnage du terrain sans génération et structures évitées"`.

---

### Tâche 10 : Pose automatique du spawn à la création du monde

**Files:**
- Create: `spawn/SpawnSetup.java`, `SpawnConfig.java`, `SpawnState.java`, `SpawnBootstrap.java`, `SpawnFootprint.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/SpawnStateTest.java` ; GameTest `SpawnGameTests.etatPoseApresDemarrage`

**Interfaces:**
- Consumes: `LevelEvent.CreateSpawnPosition` (**annulable**, vérifié dans les sources : `@Cancelable` ; posté par `MinecraftServer.setInitialSpawn` seulement à la création du monde) ; `ServerStartedEvent` (posté par `runServer` **avant** la boucle de ticks et avant que `isReady` ne passe à vrai — vérifié par `javap -c MinecraftServer.runServer` : le client solo et les connexions du serveur dédié n'avancent pas tant que ce gestionnaire tourne) ; `ServerLevel.setDefaultSpawnPos(BlockPos, float)` (vérifié) ; Tâches 4, 5, 8, 9 ; `SkyzerData.get` (M0a) ; `ZoneService` (Tâche 11) ; `SpawnMarkers` (Tâche 15).
- Produces:
  - `SpawnConfig.define(b)` : section `spawn` — `enabled` (vrai), `centerX` (0), `centerZ` (0), `schem` (`"spawn_seuil_des_eveilles"`), `searchRadius` (512), `maxRelief` (12), `ringWidth` (24), `zoneMargin` (32).
  - `SpawnState extends SavedData` (`skyzer_beyond_spawn`) : `enum Phase { NONE, SITE_CHOSEN, PLACED }` ; `Phase phase()`, `BlockPos anchor()` (centre de la place, y = sol), `SiteResult site()`, `long placedAt()`, `void chooseSite(SiteResult)`, `void markPlaced(long)` ; NBT `Phase`, `Anchor`, `Valid`, `Water`, `Relief`, `Reason`, `PlacedAt`.
  - `SpawnBootstrap` :
    - `onCreateSpawn(LevelEvent.CreateSpawnPosition e)` (Overworld seulement, `spawn.enabled`) : `SpawnSiteFinder.find(...)` avec les échantillonneurs de la Tâche 9 ; `SpawnState.chooseSite` ; `settings.setSpawn(anchor + (0, 1, 10), 180f)` ; `e.setCanceled(true)` (le monde garde notre point, vanilla ne cherche pas le sien) ; avertissement si `!valid` (`"[spawn] aucun emplacement valable dans <r> blocs : <reason> ; retenu (<x>, <z>)"`).
    - `onServerStarted(ServerStartedEvent e)` : si `phase == SITE_CHOSEN` → pose **bloquante** : génère les chunks de l'emprise + couronne + 1 (`level.getChunk(cx, cz)` dans l'ordre), `SchemPlacer.place(..., PlaceSettings(NONE, NONE, BEARD, marqueurs du spawn))` puis `runToCompletion()`, journalise la progression toutes les 10 % et la durée totale ; puis avenues (Tâche 10 bis ci-dessous), zone (`ZoneService.put`, Tâche 11), point de réapparition `setDefaultSpawnPos(anchor + (0,1,10), 180f)`, **puis** `markPlaced`. `phase == PLACED` → rien. Exception pendant la pose → log d'erreur, état laissé à `SITE_CHOSEN` (reprise au prochain démarrage, au même emplacement).
    - Avenues : sur chaque axe (N, S, E, O), bande de largeur 7 (|axe| ≤ 3, comme les avenues du `.schem`) de la sortie de l'emprise au bord extérieur de la couronne : bloc de surface remplacé par `minecraft:dirt_path`, plantes au-dessus retirées.
  - Décision : pose **bloquante dans `ServerStartedEvent`** plutôt que répartie entre des ticks : c'est le seul moment où l'on est sûr qu'aucun joueur n'est entré (solo : `doWorldLoad` attend `isReady` ; dédié : les connexions sont traitées dans les ticks) ; la répartition sur plusieurs ticks reste offerte par `PlacementTask` pour `/skz schem place` et `/skz spawn regenerate`. Durée mesurée en Tâche 26.
- [ ] **Step 1 : tests** : `SpawnStateTest.allerRetourNbt`, `SpawnStateTest.reprendApresCrash` (`chooseSite` sans `markPlaced`, sauvegarde/relecture → `SITE_CHOSEN`, même `anchor`) ; GameTest `etatPoseApresDemarrage` (sur le serveur de GameTests, `spawn.enabled` vrai : `SpawnState.phase() == PLACED`, le bloc à `anchor + (0,1,10)` est la plaque de pression du `.schem`, `level.getSharedSpawnPos()` égal à `anchor + (0,1,10)`). Note BDC : le serveur de GameTests ouvre le monde de `server.properties` et le sauvegarde → supprimer `run-gametest/world` avant l'essai pour avoir un monde neuf.
- [ ] **Step 2-4 :** FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `"M12bis : pose automatique du spawn à la création du monde"`.

---

### Tâche 11 : Système générique de zones (contrat §3.14)

**Files:**
- Create: `protection/zone/Zone.java`, `ZoneFlag.java`, `ZoneService.java`, `ZoneRules.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/protection/zone/ZoneRulesTest.java`

**Interfaces:**
- Produces (contrat, à l'identique) :
  - `record Zone(String id, ResourceKey<Level> dim, BoundingBox box, Set<ZoneFlag> flags)` + `Codec<Zone>`.
  - `enum ZoneFlag { NO_PVP, NO_BUILD, NO_EXPLOSION, NO_FIRE_SPREAD, NO_FLUID_INFLOW, NO_HOSTILE_SPAWN, REPEL_HOSTILES, NO_HOSTILE_TARGET, STOP_PROJECTILES, NO_CLAIM, NO_ETAL }`.
  - `ZoneService.get(MinecraftServer)` (`SavedData` `skyzer_beyond_zones`) : `Optional<Zone> at(ResourceKey<Level> dim, BlockPos pos)`, `boolean isProtected(Level level, BlockPos pos)`, `void put(Zone)`, `void remove(String id)` ; **ajouts** : `List<Zone> all()`, `boolean has(Level level, BlockPos pos, ZoneFlag flag)`, et un accès statique sans serveur pour les mixins : `static boolean hasFlag(LevelAccessor level, BlockPos pos, ZoneFlag flag)` (lit un instantané immuable par dimension republié à chaque `put`/`remove`, sûr depuis les fils de génération).
  - `ZoneRules` (pur) : `static boolean bypass(boolean hasBypassPermission, ZoneFlag flag)` (`NO_ETAL` → jamais) ; `static boolean contains(BoundingBox box, int x, int y, int z)`.
  - Zone du spawn : id `spawn`, Overworld, boîte = emprise ± `zoneMargin`, de `level.getMinBuildHeight()` à `level.getMaxBuildHeight()`, **tous** les drapeaux.
- [ ] **Step 1 :** `ZoneRulesTest` : `etalJamaisContourne` (`bypass(true, NO_ETAL) == false`, `bypass(true, NO_BUILD) == true`, `bypass(false, NO_BUILD) == false`), `bordsInclus` (boîte (0,0,0)-(10,10,10) contient (10,10,10), pas (11,0,0)), `codecAllerRetour`.
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : système générique de zones protégées"`.

---

### Tâche 12 : Règles de la zone protégée

**Files:**
- Create: `protection/zone/ZoneEvents.java`, `ZoneRepel.java`, `mixin/zone/FireBlockMixin.java`, `mixin/zone/FlowingFluidMixin.java`
- Modify: `src/main/resources/skyzer_beyond.mixins.json` (deux mixins communs)
- Modify: `lang` (`skyzer_beyond.zone.denied.build|pvp|claim|etal`)
- Test: GameTests `ZoneGameTests.*`

**Interfaces:**
- Consumes: `ZoneService` (Tâche 11), `Perms.has(p, "skyzer_beyond.spawn.bypass", false)`, `Guard.realPlayer` ; événements vérifiés par `javap` : `BlockEvent.BreakEvent`, `EntityPlaceEvent`, `EntityMultiPlaceEvent`, `BlockToolModificationEvent`, `FarmlandTrampleEvent`, `FluidPlaceBlockEvent`, `FillBucketEvent`, `PistonEvent.Pre` (`getStructureHelper()`), `ExplosionEvent.Start` / `Detonate` (`getAffectedBlocks()`, `getAffectedEntities()`), `LivingAttackEvent`, `AttackEntityEvent`, `MobSpawnEvent.PositionCheck` / `FinalizeSpawn` (`setSpawnCancelled`), `LivingChangeTargetEvent` (`setNewTarget`), `ProjectileImpactEvent` (annulable), `LivingDestroyBlockEvent`, `EntityMobGriefingEvent` ; `FireBlock.tick(BlockState, ServerLevel, BlockPos, RandomSource)`, `FireBlock.tryCatchFire(Level, BlockPos, int, RandomSource, int, Direction)` (privée, patchée par Forge), `FlowingFluid.spreadTo(LevelAccessor, BlockPos, BlockState, Direction, FluidState)` (vérifiés).
- Produces (règles, chacune sauf contournement par `skyzer_beyond.spawn.bypass` pour les actions d'un joueur réel) :
  - `NO_BUILD` : annule `BreakEvent` et `EntityPlaceEvent` / `EntityMultiPlaceEvent` dans la zone, **faux joueurs compris** (un faux joueur n'a jamais le contournement ; déployeur de Create : son faux joueur porte l'UUID du poseur — note BDC — mais `Guard.realPlayer` le reconnaît comme faux, donc refusé) ; `BlockToolModificationEvent` (écorcer, chemin, labour), `FarmlandTrampleEvent`, `FillBucketEvent` (seaux) ; `LivingDestroyBlockEvent` ; `EntityMobGriefingEvent` → `DENY` dans la zone ; `PistonEvent.Pre` : annulé si une case déplacée, détruite ou de destination (`resolve()` puis `getToPush()`, `getToDestroy()`, plus la direction) est dans la zone ; interactions (portes, boutons, leviers, coffres, sièges, PNJ, blocs du mod) **non** touchées : seul ce qui modifie des blocs est filtré.
  - `NO_PVP` : `LivingAttackEvent` annulé si la victime est un joueur et que la source (entité directe ou son propriétaire) est un joueur, l'un des deux étant dans la zone ; `AttackEntityEvent` idem.
  - `NO_EXPLOSION` : `Start` annulé si le centre est dans la zone ; `Detonate` : retire de `getAffectedBlocks()` les cases de la zone et de `getAffectedEntities()` les entités de la zone (aucun dégât de terrain ni de souffle).
  - `NO_FIRE_SPREAD` : `FireBlockMixin` — `@Inject(method = "tick", at = @At("HEAD"), cancellable = true)` : feu dans la zone → remplacé par air, annulation ; `@Inject(method = "tryCatchFire", at = @At("HEAD"), cancellable = true)` : case cible dans la zone → annulation ; `@WrapOperation` sur l'appel `setBlock` de `tick` qui allume une case voisine → ignoré si la case est dans la zone (les cibles exactes : lire `javap -c -p FireBlock` avant d'écrire, noter les descripteurs en commentaire). Briquet / boule de feu : couverts par `EntityPlaceEvent` s'il est publié ; sinon par `tick`.
  - `NO_FLUID_INFLOW` : `FlowingFluidMixin` — `@Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)` : case cible dans la zone et case source (`pos.relative(direction.getOpposite())`) hors zone → annulation ; `FluidPlaceBlockEvent` dans la zone → nouvel état = état d'origine.
  - `NO_HOSTILE_SPAWN` : `PositionCheck` → `Result.DENY` et `FinalizeSpawn` → `setSpawnCancelled(true)` pour toute entité `Enemy` dans la zone, types d'apparition `NATURAL`, `CHUNK_GENERATION`, `SPAWNER`, `STRUCTURE`, `PATROL`, `REINFORCEMENT`, `EVENT`, `JOCKEY`, `MOB_SUMMONED`, `TRIGGERED`, `CONVERSION` ; autorisés : `COMMAND`, `SPAWN_EGG`, `BUCKET`, `BREEDING`, `DISPENSER`.
  - `REPEL_HOSTILES` (`ZoneRepel`, toutes les **10** ticks, seulement si un joueur est à moins de 128 blocs de la zone) : pour chaque `Enemy` dans la boîte gonflée de 4 : à l'intérieur ou à moins de 2 blocs du bord → vitesse horizontale vers l'extérieur 0,8 bloc/tick (`setDeltaMovement`, `hurtMarked = true`) ; plus de 1 bloc à l'intérieur → `teleportTo` sur la case libre la plus proche à 2 blocs hors du bord ; publie `ZoneRepel.Repelled(Mob, BlockPos edge)` pour l'effet des Sentinelles (Tâche 16) ; cible remise à `null` si c'est un joueur de la zone.
  - `NO_HOSTILE_TARGET` : `LivingChangeTargetEvent` — attaquant `Enemy`, nouvelle cible joueur dans la zone → `setNewTarget(null)`.
  - `STOP_PROJECTILES` : `ProjectileImpactEvent` — point d'impact dans la zone et (propriétaire absent ou hors zone) → `setCanceled(true)` et `projectile.discard()`.
  - `NO_CLAIM` : Tâche 13. `NO_ETAL` : lu par M6 (`ZoneService.has(level, pos, NO_ETAL)`) — refus **même** avec le contournement.
- [ ] **Step 1 : GameTests qui échouent** (zone de test posée sur la boîte du gabarit, retirée en fin de test) : `cassageRefuse`, `poseRefusee`, `contournementPermet` (permission posée par l'API d'Erinium ou un `Perms` simulé de M0a), `deployeurCreateRefuse` (déployeur de Create orienté vers la zone, outil pioche, alimenté par une manivelle créative → le bloc cible est intact après 100 ticks), `pistonRefuse` (piston hors zone qui pousse dans la zone → rien ne bouge), `tntSansDegats` (TNT allumée dans la zone → blocs intacts, joueur de test sans dégât), `creeperSansDegats`, `feuNeSePropagePas` (feu posé hors zone contre des planches de la zone → planches intactes après 400 ticks), `eauNEntrePas` (source d'eau hors zone au bord → aucune eau dans la zone après 100 ticks), `pasDApparitionHostile` (`MobSpawnEvent` simulé par `EntityType.ZOMBIE.spawn(level, pos, MobSpawnType.NATURAL)` dans la zone → `null` ou entité retirée), `zombieRepousse` (zombie posé 3 blocs dans la zone → hors de la boîte après 40 ticks), `pasDeCible` (zombie hors zone, joueur dans la zone → `getTarget() == null` après 40 ticks), `flecheArretee` (squelette hors zone tirant vers le joueur dans la zone → santé intacte), `pvpAnnule` (joueur A frappe B dans la zone → santé de B intacte), `bouleDeFeuDeGhastSansDegats` (`LargeFireball` d'`explosionPower` 1 lancée de l'extérieur vers un mur de la zone → blocs intacts, aucun feu), `bouleDeFeuDeBlazeSansFeu` (`SmallFireball` tirée de l'extérieur sur des planches de la zone → aucun bloc de feu ni bloc modifié après 100 ticks), `etalToujoursRefuse` (`has(level, pos, NO_ETAL)` vrai et `ZoneRules.bypass(true, NO_ETAL)` faux).
- [ ] **Step 2 :** `runGameTestServer` (verrou) → FAIL. **Step 3 :** implémenter. **Step 4 :** → PASS.
- [ ] **Step 5 : commit** — `"M12bis : règles de la zone protégée (PvP, construction, explosions, feu, liquides, hostiles, projectiles)"`.

---

### Tâche 13 : Pas de claim FTB Chunks dans une zone

**Files:**
- Create: `compat/ftbchunks/FtbChunksZoneGuard.java` ; Modify: `protection/zone/ZoneEvents.java` (branchement derrière `ModList.get().isLoaded("ftbchunks")`)

**Interfaces:**
- Consumes (vérifié sur `ftb-chunks-314906-8216874`) : `ClaimedChunkEvent.BEFORE_CLAIM` (`dev.architectury.event.Event<Before>`), `Before.before(CommandSourceStack, ClaimedChunk) -> CompoundEventResult<ClaimResult>`, `ClaimedChunk.getPos() : ChunkDimPos` (`dimension()`, `x()`, `z()`), `ClaimResult.customProblem(String)`, `CompoundEventResult.interruptFalse(T)` / `pass()`.
- Produces: `static void FtbChunksZoneGuard.register()` : refuse (`interruptFalse(customProblem("skyzer_beyond.zone.denied.claim"))`) tout claim d'un chunk qui recoupe une zone `NO_CLAIM` ; aucun contournement (un admin claim n'a pas de sens dans la zone).
- [ ] **Step 1 :** vérification en jeu seulement (FTB Chunks en dev : `runClient` sans `-PsansOptionnels`) — prévue en Tâche 25 ; `./gradlew build` (IsolationTest : `dev/ftb/mods/ftbchunks/` seulement sous `compat/ftbchunks/`) → vert ; `./gradlew build -PsansOptionnels` → vert.
- [ ] **Step 2 : commit** — `"M12bis : refus des claims FTB Chunks dans les zones protégées"`.

---

### Tâche 14 : Commandes `/skz spawn info|setradius|regenerate`

**Files:**
- Create: `spawn/SpawnCommands.java` ; Modify: `lang` (`skyzer_beyond.spawn.info.*`, `.setradius.done`, `.regenerate.confirm|started|done|expired`)
- Test: GameTests `SpawnGameTests.info`, `.setradius`, `.regenerateDemandeConfirmation`

**Interfaces:**
- Consumes: `SkzRoot.literal().then(Commands.literal("spawn").requires(Perms.command("skz.spawn", false))…)` (nœud `skyzer_beyond.command.skz.spawn`), `SpawnState`, `ZoneService`, `SpawnConfig`.
- Produces: `/skz spawn info` → coordonnées de l'ancre, y, emplacement valable ou non + raison, dénivelé, date de pose, marge de zone ; `/skz spawn setradius <r>` (0 ≤ r ≤ 256) → met à jour `zoneMargin` (config) **et** la zone `spawn` immédiatement ; `/skz spawn regenerate` → message avec un code à 4 chiffres valable 60 s ; `/skz spawn regenerate confirm <code>` → repose le `.schem` au même emplacement (pose répartie sur plusieurs ticks, `PlaceSettings` du spawn, marqueurs compris), sans déplacer la zone ni le point d'apparition.
- [ ] **Step 1-4 :** GameTests (`info` contient les coordonnées de `SpawnState.anchor()` ; `setradius 40` → boîte de zone élargie de 8 de chaque côté ; `regenerate` sans `confirm` ne pose rien, mauvais code refusé, code expiré refusé) → FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `"M12bis : commandes /skz spawn"`.

---

### Tâche 15 : Remplacement des repères (`reperes.json`)

**Files:**
- Copy: `structures/spawn/reperes.json` → `src/main/resources/data/skyzer_beyond/spawn/reperes.json`
- Create: `spawn/markers/Reperes.java`, `SpawnMarkers.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/markers/ReperesTest.java` ; GameTest `SpawnGameTests.reperesRemplaces`

**Interfaces:**
- Produces:
  - `record Repere(String bloc, BlockPos pos, String note)` ; `static List<Repere> Reperes.load(InputStream)`.
  - `static Map<BlockPos, Consumer<ServerLevel>> SpawnMarkers.build(BlockPos anchor, List<Repere> reperes)` (positions relatives au centre, sol y = 0 ; clé = position relative dans le repère du `.schem` attendue par `PlaceSettings.markers`) ; règles par repère :
    - `point_apparition` → rien (la plaque reste ; sert au point de réapparition) ; `musique_taverne` → rien (le jukebox reste en décor) ;
    - `skyzer_beyond:<id>` → si `BuiltInRegistries.BLOCK.containsKey` : pose de l'état par défaut, orienté vers la place centrale si le bloc a une propriété `facing` horizontale (direction du repère vers (0, 0), axe dominant), puis `OwnedBlockEntity.setOwner` **non** appelé (blocs du serveur : propriétaire nul = staff seulement, §9.6) ; sinon la lodestone reste et un avertissement unique (`MissingBlocks`) ;
    - `plaque_ordre` : propriété `order` posée selon la note du repère (`seve`, `engrenage`, `etoiles` lus entre parenthèses dans `note`) si le bloc de M8 la déclare ; sinon état par défaut + avertissement ;
    - `sentinelle` → retire la statue de blocs (x ± 1, y 1..12, z ± 3 autour du repère : air) puis fait apparaître l'entité `skyzer_beyond:sentinelle` (Tâche 16), tournée vers l'extérieur de l'enceinte ;
    - `aubergiste` → retire la lodestone (air) et fait apparaître l'entité `skyzer_beyond:aubergiste` (Tâche 24) tournée vers la salle ;
    - `arche_voyage` → bloc cœur au repère + remplissage de l'ouverture de l'arche (x − 1..x + 1, y 1..7, z du repère) par le même bloc en état `core=false` (Tâche 18) ;
    - `pylone` → remplace le bloc de la flèche en (0, 3, 0) par le bloc `pylone` (Tâche 22) ;
    - `pantheon` → bloc maître du mur (Tâche 19) ; `pupitre_accueil` → remplace le pilier (−6/6, 2, 53) ; `enseigne_taverne` → enseigne (Tâche 24).
- [ ] **Step 1 :** `ReperesTest.lecture` (29 repères ; 4 `borne` ; `sentinelle` × 4 ; `comptoir` en (0,2,−40)) ; GameTest `reperesRemplaces` (pose du spawn complet **dans un GameTest à gabarit vide** trop grand → à la place : pose de `mini_v2` avec un repère `skyzer_beyond:pylone` sur sa lodestone → bloc `pylone` posé ; repère d'un id inexistant → lodestone conservée + `MissingBlocks.seen()` le contient).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : remplacement des repères du spawn par les blocs du mod"`.

---

### Tâche 16 : Base `SkyzerGeoEntity` et Sentinelles animées du spawn

**Files:**
- Create (**M12bis est le propriétaire unique** de ces deux classes ; M13, M14, M15, M16 et M17 les consomment sans les recréer ni les modifier) : `world/entity/SkyzerGeoEntity.java`, `world/entity/ai/TickThrottle.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/entity/ai/TickThrottleTest.java`
- Create: `spawn/entity/SpawnSentinel.java`, `client/spawn/SpawnSentinelRenderer.java`, `client/spawn/SpawnSentinelModel.java`
- Assets (Tâche 17) : `assets/skyzer_beyond/geo/sentinelle.geo.json`, `animations/sentinelle.animation.json`, `textures/entity/sentinelle.png`
- Test: GameTests `SpawnBlocksGameTests.sentinelleInvulnerable`, `.sentinelleImmobile`, `.ondeDeRepulsion`

**Interfaces:**
- Consumes: GeckoLib 4.8.6 (vérifié) — `GeoEntity`, `GeckoLibUtil.createInstanceCache(GeoAnimatable)`, `AnimatableManager.ControllerRegistrar.add(AnimationController...)`, `RawAnimation.begin().thenLoop(String)`, `DefaultedEntityGeoModel(ResourceLocation, boolean turnsHead)`, `GeoEntityRenderer(Context, GeoModel)` ; `ZoneRepel.Repelled` (Tâche 12).
- Produces:
  - `public abstract class SkyzerGeoEntity extends PathfinderMob implements GeoEntity` (contrat §3.17) : cache d'animation, `protected abstract void registerAnimations(AnimatableManager.ControllerRegistrar)`, `getAnimatableInstanceCache()` ; règle IA : aucun `goalSelector` qui lance une recherche de chemin à chaque tick (les sous-classes recalculent un chemin au plus toutes les 20 ticks, cadence par `world.entity.ai.TickThrottle`, créée ici : `public final class TickThrottle` — `TickThrottle(int intervalTicks)`, `boolean ready(long gameTime)` (vrai au premier appel puis au plus une fois tous les `intervalTicks`), `void reset()` ; test `TickThrottleTest.auPlusUneFoisParIntervalle` : `new TickThrottle(20)` → `ready(0)` vrai, `ready(19)` faux, `ready(20)` vrai ; `reset()` → `ready(21)` vrai) ; attributs par défaut (`static AttributeSupplier.Builder createAttributes()` : `Mob.createMobAttributes()` + vie 20, vitesse 0,25, `ATTACK_DAMAGE` 2, `FOLLOW_RANGE` 16 — les sous-classes qui combattent (Sentinelles de M13, Gardiens de M15) ajoutent `MeleeAttackGoal` ou leurs capacités sans autre base) ; signature figée : M13/M14/M15/M16/M17 la consomment telle quelle.
  - `SpawnSentinel extends SkyzerGeoEntity` (`skyzer_beyond:sentinelle`, `MobCategory.MISC`, boîte 2,4 × 12) : `isInvulnerable` vrai (sauf `/kill` : `DamageTypes.FELL_OUT_OF_WORLD` et `GENERIC_KILL`), `isPushable` faux, `push` sans effet, `setNoAi(false)` mais aucun déplacement (vitesse 0), regard : `LookAtPlayerGoal` portée 16 ; jamais de despawn (`removeWhenFarAway` faux, `requiresCustomPersistence` vrai) ; écoute `ZoneRepel.Repelled` : la Sentinelle la plus proche (≤ 64 blocs) joue l'animation `repel` et envoie aux joueurs à 64 blocs des particules `minecraft:sonic_boom` sur le segment Sentinelle → mob et `minecraft:end_rod` en anneau au point du mob, au plus une fois par mob et par seconde.
  - Animations : `idle` (boucle), `look` (tête suit le joueur : `turnsHead = true`), `repel`.
- [ ] **Step 1 :** JUnit `TickThrottleTest` (ci-dessus) ; GameTests : `sentinelleInvulnerable` (`hurt(level.damageSources().playerAttack(p), 1000)` → vie inchangée), `sentinelleImmobile` (poussée par un autre mob pendant 40 ticks → position à ±0,01), `ondeDeRepulsion` (zombie repoussé à côté → compteur d'animations `repel` de la Sentinelle = 1).
- [ ] **Step 2-4 :** FAIL → implémenter (modèle provisoire : cube GeckoLib minimal jusqu'à la Tâche 17) → PASS. **Step 5 :** commit `"M12bis : base SkyzerGeoEntity et Sentinelles du spawn"`.

---

### Tâche 17 : Visuels du spawn — produire avec Blockbench à la DA, puis validation de Killian

**Files:**
- Create: `assets/skyzer_beyond/geo/sentinelle.geo.json`, `aubergiste.geo.json`, `animations/sentinelle.animation.json`, `aubergiste.animation.json`, `textures/entity/sentinelle.png`, `aubergiste.png` ; modèles et textures des blocs `arche_voyage`, `pantheon`, `presentoir_kits`, `pupitre_accueil`, `pylone`, `tableau_rumeurs`, `enseigne_taverne` (`models/block/`, `blockstates/`, `textures/block/`, `models/item/`) ; objets de la taverne `tavern_drink`, `tavern_meal` ; son `sounds/taverne_ambiance.ogg` + `sounds.json`
- Create: `structures/spawn/apercus/visuels_m12bis.html` (aperçu des modèles, hors jar)

- [ ] **Step 1 :** lire les skills `blockbench-mcp`, `blockbench-minecraft-java`, `blockbench-modeling`, `blockbench-texturing`, `blockbench-animation` et `LORE_ET_DA.md` (palette, hexagones, filets dorés, Cinzel). Sentinelle : colosse de pierre sombre et cuivre (silhouette de la statue du `.schem` : jambes, torse, tête à œil lumineux `#38bdf8`), ~12 blocs de haut, animations `idle`, `look`, `repel`. Aubergiste : Éveillé en tablier, palette chaude (ambre `#fb923c`), animations `idle`, `serve`. Blocs : pierre skyzéenne, filets dorés `#c9850a`, lueurs aux couleurs des Ordres. Pylône : cœur hexagonal, émissif selon l'état (Tâche 22). Export GeckoLib (entités) et Java Block (blocs) ; textures 16 px par bloc (32 px pour les entités).
- [ ] **Step 2 :** musique d'ambiance de la taverne : boucle de 60 à 90 s, ambiance d'auberge calme (cordes pincées, bourdon doux) ; si aucun outil de composition n'est disponible, produire une boucle synthétisée par un script Python (`structures/spawn/outils/taverne_son.py` : WAV) encodée en OGG Vorbis par `ffmpeg` s'il est installé ; **sinon** demander le fichier à Killian (le son est alors un chantier de contenu signalé dans `tasks/todo.md`) — dans tous les cas, `sounds.json` déclare `skyzer_beyond:taverne_ambiance` (`"stream": true`).
- [ ] **Step 3 : validation bloquante par Killian** : captures de chaque modèle (vue de face, 3/4, animations en GIF ou suite d'images) et `visuels_m12bis.html` ; **ne pas intégrer** sans son accord écrit ; reprendre selon ses remarques.
- [ ] **Step 4 :** remplacer les modèles provisoires ; `./gradlew build` ; commit `"M12bis : modèles, textures, animations et son du spawn validés par Killian"`.

---

### Tâche 18 : Arche de voyage

**Files:**
- Create: `spawn/block/ArcheVoyageBlock.java`, `ArcheVoyageEvents.java` ; Modify: `SpawnBlocks.java` (contenu `arche_voyage`)
- Test: GameTests `SpawnBlocksGameTests.archeOuvreLesWarps`, `.voyageRefuseLoin`, `.degatHorsSpawnAnnule`

**Interfaces:**
- Consumes (M3) : `WarpScreen.open(ServerPlayer p, @Nullable BlockPos pos)` — ouvert **avec la position de l'Arche** : l'action `warps/travel` de M3 voit alors `WebSessions.pos(p)` non nul, exige `Guard.near(p, dim, pos, 8)` et que le bloc à `pos` soit `skyzer_beyond:arche_voyage`, puis `travel(p, name, false)` (délai annulé seulement par les dégâts) ; `WarpService.get(server).visibleTo(ServerPlayer)` (rien à ouvrir si la liste est vide : message `skyzer_beyond.spawn.arch.no_warp`) ; `Guard.realPlayer`. **Ce plan n'enregistre aucune action `warps/*`** : M3 les possède.
- Produces:
  - `ArcheVoyageBlock extends ProtectedBlock` (`staffOnly()` vrai : démontage par le staff seulement), propriété `core` (booléen) ; forme de collision vide, forme visuelle plein bloc translucide (voile violet animé) ; `entityInside` (joueur réel, côté serveur, au plus une fois toutes les 40 ticks par joueur via `TickThrottle`) → particules `minecraft:portal` + son `minecraft:block.amethyst_block.resonate`, puis `WarpScreen.open(p, posDuCoeur)` (position du bloc `core=true` de cette arche : les blocs `core=false` portent la même id, ce qui satisfait le contrôle de M3) ; au départ effectif (écoute de l'événement de téléportation de M3 s'il en publie un, sinon rien) : particules `minecraft:reverse_portal` au départ et à l'arrivée.
  - Délai annulé par les dégâts **hors spawn** : M3 annule déjà toute attente sur dégât (`LivingHurtEvent`) ; dans la zone du spawn aucun dégât n'arrive des joueurs ni des mobs (Tâche 12) — rien à ajouter ; vérifié par `degatHorsSpawnAnnule`.
- [ ] **Step 1-4 :** GameTests (entrer dans l'arche → un `S2CWebOpen` avec l'écran `warps` et la position de l'arche est envoyé, lu sur l'`EmbeddedChannel` ; action `warps/travel` alors que le joueur est à 20 blocs → refus par M3 ; dégât pendant le délai hors zone → téléportation annulée) → FAIL → implémenter → PASS.
- [ ] **Step 5 : commit** — `"M12bis : Arche de voyage (warps, effet de passage)"`.

---

### Tâche 19 : Classements et Panthéon

**Files:**
- Create: `spawn/board/Leaderboards.java`, `LeaderboardProvider.java`, `LeaderboardEntry.java`, `PantheonBlock.java`, `PantheonBlockEntity.java`, `PantheonScreen.java`, `client/spawn/PantheonRenderer.java`
- Create: `assets/skyzer_beyond/html/pantheon/index.html`, `pantheon.js`, `pantheon.css`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/board/LeaderboardsTest.java` ; GameTest `SpawnBlocksGameTests.pantheonRafraichit`

**Interfaces:**
- Produces (contrat §3.16) : `Leaderboards.register(String id, LeaderboardProvider p)` ; `interface LeaderboardProvider { List<LeaderboardEntry> top(MinecraftServer server, int n); }` ; `record LeaderboardEntry(UUID player, String name, long value)` ; **ajouts** : `static List<String> ids()`, `static List<LeaderboardEntry> topVisible(MinecraftServer, String id, int n)` (retire les joueurs « cachés » : nœud `skyzer_beyond.leaderboard.hidden` vrai, lu par `Perms.has` sur le joueur en ligne ou, hors ligne, dans un cache `SavedData` `skyzer_beyond_leaderboard_hidden` mis à jour à chaque connexion), `static String displayKey(String id)` = `skyzer_beyond.leaderboard.<id>`.
  - **Format des valeurs par classement** : `public enum ValueFormat { NUMBER, MONEY, DATE }` **imbriquée** dans `Leaderboards` (nom complet `spawn.board.Leaderboards.ValueFormat`) ; `Leaderboards.register(String id, LeaderboardProvider p, ValueFormat f)` (la forme à deux arguments du contrat reste, avec `NUMBER`) ; `static ValueFormat format(String id)` ; rendu : `NUMBER` → entier groupé, `MONEY` → `Money.format(value)` (centimes), `DATE` → `value` = horodatage en **millisecondes** (epoch) affiché comme date `Formats` du jour (fuseau du serveur), pas comme un nombre.
  - **Enregistré ici** (M2 est exécuté avant ce plan) : `Leaderboards.register("fortune", (server, n) -> FortuneRanking.top(server, n).stream().map(e -> new LeaderboardEntry(e.uuid(), e.name(), e.cents())).toList(), ValueFormat.MONEY)` dans `SpawnSetup` (M2 : `economy.FortuneRanking.top(MinecraftServer, int)` → `List<BalanceEntry(UUID uuid, String name, long cents)>`) ; GameTest `fortuneEnregistre` (`Leaderboards.ids()` contient `fortune`, `format("fortune") == MONEY`).
  - Fournisseurs attendus des plans suivants : `contracts_week`, `contracts_total` (M8, `NUMBER`), `guardian_<id>` (M15 : premiers vainqueurs, `value` = horodatage ms de la première victoire → `DATE`, ordre chronologique croissant), `final_boss` (M17, `DATE`). Id absent → colonne non affichée.
  - Panthéon : `PantheonBlock extends ProtectedBlock` (maître) avec propriété `facing` ; largeur configurable `spawn.pantheonWidth` (défaut 7 blocs, de 3 à 15), hauteur 3 ; à la pose, le maître occupe le centre du mur et des blocs `pantheon_part` (même registre `pantheon` en état `part=true`) remplissent la largeur ; le `PantheonBlockEntity` (maître) garde un instantané des 5 premiers de chaque classement, **rafraîchi au plus toutes les 60 s** (seulement si un joueur est à moins de 48 blocs) et le synchronise (paquet de block entity) ; rendu `BlockEntityRenderer` : colonnes Fortune (`Money.format`, or `#fbbf24`), Contrats semaine / total, Gardiens et boss (nom du premier vainqueur) ; clic → écran MCEF `pantheon` (`WebScreens.declare("pantheon", "skyzer_beyond.spawn.pantheon.")`, `WebNet.open(p, "pantheon", init, pos)`, état `{boards:[{id, label: WebJson.text, format, entries:[{uuid, name, value, valueText}]}]}` — `uuid` sert à la Tâche 28 (avatar et cadre, après M8) — `valueText` mis en forme **côté serveur** selon `ValueFormat`, 50 entrées, pagination côté page) ; orientation : face à la place (le mur en (20, 4, −27) ; vérifier sur `structures/spawn/apercu_spawn.html` la face libre et poser `facing` en conséquence, noté dans le code).
- [ ] **Step 1 :** `LeaderboardsTest` : `cachesExclus`, `idInconnuVide`, `ordreDesIds`, `formatParDefautNumber`, `dateRendueCommeDate` (`format("guardian_seve") == DATE` après `register(..., DATE)` ; `valueText` de `1_765_238_400_000L` = la date du 2025-12-09 dans le fuseau UTC du test, jamais le nombre) ; GameTest `pantheonRafraichit` (fournisseur de test, deux appels à 30 s d'écart → un seul calcul ; à 61 s → deux).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : classements et Panthéon"`.

---

### Tâche 20 : Présentoir à kits

**Files:**
- Create: `spawn/block/PresentoirKitsBlock.java` ; Modify: `SpawnBlocks.java`
- Test: GameTest `SpawnBlocksGameTests.presentoirOuvreKits`

**Interfaces:**
- Consumes (M3) : `KitScreens.open(ServerPlayer p, @Nullable BlockPos pos)` (cartes filtrées par rang, contenu, délai restant ; action `kits/claim` possédée par M3), `KitService.get(server).all()` / `allowedFor(ServerPlayer)`, `Guard.near(p, dim, pos, 8)`.
- Produces: `PresentoirKitsBlock extends ProtectedBlock` ; clic droit (joueur réel, côté serveur, à portée) → `KitScreens.open(p, pos)` ; présentoir décoratif (icônes `Kit.icon` des 3 premiers kits de `KitService.all()` par `order`, synchronisées dans le paquet de block entity, en rotation au-dessus du bloc par un `BlockEntityRenderer`).
- [ ] **Step 1-4 :** GameTest (clic → écran `kits` envoyé ; joueur à 20 blocs → rien) → implémenter → PASS. **Step 5 :** commit `"M12bis : Présentoir à kits"`.

---

### Tâche 21 : Pupitre d'accueil

**Files:**
- Create: `spawn/welcome/WelcomeContent.java`, `PupitreBlock.java`, `WelcomeScreen.java`, `WelcomeEvents.java`
- Create: `assets/skyzer_beyond/html/welcome/index.html`, `welcome.js`, `welcome.css`
- Create (exemples livrés, copiés dans `config/skyzer_beyond/accueil/` par `DataDir.installDefaults()` de M0a, jamais écrasés) : `src/main/resources/defaults/skyzer_beyond/accueil/accueil.fr_fr.json`, `accueil.en_us.json` + deux lignes `accueil/accueil.fr_fr.json`, `accueil/accueil.en_us.json` dans `src/main/resources/defaults/skyzer_beyond/index.txt`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/welcome/WelcomeContentTest.java` ; GameTests `SpawnBlocksGameTests.pupitrePremiereConnexion`, `.pupitreEditionStaff`

**Interfaces:**
- Consumes: `DataDir.of("accueil")`, `JsonFiles`, `WebScreens.declare("welcome", "skyzer_beyond.spawn.welcome.")`, `WebNet.open`, `WebActionRouter.register("welcome", …)`, `Perms.isStaff`, `WebScreens.isDeclared("book")`, action réservée `kit:open` de M0b (ouvreur `book` enregistré par M7 : **aucune classe de M7 nommée ici**, M7 s'exécute après ce plan), `SceauAuthenticatedEvent` (M1), `SkyzerData`.
- Produces:
  - `record WelcomePage(String title, List<Section> sections, List<Link> links)` ; `record Section(String id, String title, String body)` (ids : `rules`, `guide`, `act1`) ; `record Link(String label, String url)` (https seulement) ; `WelcomeContent.get(server).page(String lang)` (repli `en_us`) ; `void save(String lang, WelcomePage)` (écriture atomique, puis relecture) ; JSON invalide → log, fichier intact, contenu précédent gardé.
  - Écran `welcome` : sections, liens (ouverts côté client après confirmation de lien), bouton « Entrer dans l'Acte I » → la page envoie l'action réservée `kit:open` `{"screen":"book"}` (l'ouvreur `WebActionRouter.registerOpen("book", …)` de M7 ouvre le livre) ; le bouton n'est affiché que si l'état initial porte `bookAvailable = WebScreens.isDeclared("book")` (faux tant que M7 n'est pas exécuté) ; mode staff (`Perms.isStaff`) : édition des sections et liens dans la page → action `welcome/save {lang, page}` (taille ≤ 32 Kio, chaînes ≤ 4 000 caractères, au plus 12 sections et 8 liens) → `save`.
  - Ouverture automatique à la **première connexion après le Sceau** : abonnement à `sceau.SceauAuthenticatedEvent` (M1, bus Forge ; **pas** `PlayerLoggedInEvent`) ; `SavedData` `skyzer_beyond_welcome_seen` (UUID vus, `setDirty()` à chaque ajout) : ouverture si l'UUID n'y est pas (quel que soit `isNewAccount()` : un compte créé avant l'installation du mod voit aussi l'accueil une fois). Ouverture différée de 40 ticks (laisser charger le client) par `WebNet.open(p, "welcome", init, null)`.
  - `PupitreBlock extends ProtectedBlock` (`pupitre_accueil`) : clic → écran `welcome`.
- [ ] **Step 1 :** `WelcomeContentTest` (exemples FR/EN se lisent ; lien `javascript:` refusé ; JSON invalide → ancien contenu) ; GameTests (`SceauAuthenticatedEvent` posté pour un joueur de test → `S2CWebOpen("welcome")` après 40 ticks, second événement → rien ; `PlayerLoggedInEvent` seul → rien ; non-staff `welcome/save` → refusé, staff → fichier réécrit).
- [ ] **Step 2-4 :** FAIL → implémenter (exemples : règles de base du serveur, guide du débutant en 5 points, présentation de l'Acte I « L'Éveil de la Sève » tirée de `LORE_ET_DA.md` ; le vrai texte est un chantier de contenu de Killian) → PASS.
- [ ] **Step 5 : commit** — `"M12bis : Pupitre d'accueil (contenu FR/EN éditable, première connexion)"`.

---

### Tâche 22 : Événements du monde, `/skz event`, Pylône actif

**Files:**
- Create: `spawn/event/WorldEventRegistry.java`, `WorldEventType.java`, `WorldEventStatus.java`, `EventCommands.java`, `PylonBlock.java`, `PylonBlockEntity.java`, `PylonNet.java`, `client/spawn/PylonTooltip.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/event/WorldEventStatusTest.java` ; GameTests `SpawnBlocksGameTests.pyloneAnnonceUnEvenement`, `.broadcastRelaye`

**Interfaces:**
- Consumes: `essentials.world.BroadcastEvent` (M3 : `message()`, `senderName()`, `gameTime()`), `SkzRoot.literal().then(Commands.literal("event").requires(Perms.command("skz.event", false))…)`.
- Produces (contrat §3.16) :
  - `interface WorldEventType { String id(); ResourceKey<Level> dimension(); void start(ServerLevel level); boolean running(); long nextStartTick(); }` ; `WorldEventRegistry.register(WorldEventType)` ; `static List<WorldEventStatus> statuses()` ; **ajouts** : `static Optional<WorldEventType> get(String id)`, `record WorldEventStatus(String id, String dimension, State state, long ticksUntilStart)` avec `enum State { CALM, IMMINENT, RUNNING }` ; `IMMINENT` si `0 < nextStartTick − now ≤ 6 000` (5 min) ; `static WorldEventStatus.State overall(List<WorldEventStatus>)` (le plus « fort » : RUNNING > IMMINENT > CALM).
  - Type de démonstration fourni ici : `skyzer_beyond:demo_event` (Overworld, `start` = message global + durée 1 200 ticks), **seulement** pour le critère 58 tant que M16/M17 n'ont pas livré `meteor_shower`, `frost_storm`, `resonance` ; désactivable (`spawn.demoEvent`, vrai par défaut, à mettre à faux quand M16 existe).
  - **Rôle du registre** : lister et consulter seulement (Pylône, rumeur `next_event`, compte à rebours) ; il **ne planifie ni ne déclenche** aucun démarrage automatique — chaque type (M16 `skyzer_beyond:meteor_shower` sur la lune, M17 `skyzer_beyond:frost_storm` et `skyzer_beyond:resonance` sur la Cité Figée) planifie lui-même son démarrage dans son propre `ServerTickEvent` et expose `nextStartTick()` / `running()`. Ids complets de forme `skyzer_beyond:<id>` ; double enregistrement → `IllegalStateException`.
  - `/skz event start <id>` (sous `SkzRoot`, suggestions = ids) : `ServerLevel level = server.getLevel(type.dimension())` ; `null` (dimension absente) → message d'erreur `skyzer_beyond.event.no_dimension`, rien lancé ; `type.running()` → message `…already_running` ; sinon **`type.start(level)`** puis message de confirmation (le Pylône passe à `RUNNING` au relevé suivant, critère 58) ; `/skz event list` → `statuses()` (id, dimension, état, délai).
  - Pylône : `PylonBlock extends ProtectedBlock` (cœur en (0, 3, 0)) ; `PylonBlockEntity` lit `overall(statuses())` toutes les 20 ticks : `CALM` → lumière 10, particules `minecraft:end_rod` rares (1 / s) autour de la flèche ; `IMMINENT` → lumière 15, particules `minecraft:electric_spark` (5 / s), pulsation ; `RUNNING` → lumière 15, `minecraft:soul_fire_flame` en spirale (10 / s) ; état synchronisé au client (couleur émissive du modèle).
  - Infobulle : client — regard sur un bloc de la boîte de la flèche (centre ± 1, y 3..43 relatifs) à moins de 32 blocs, ou clic droit (serveur : `PlayerInteractEvent.RightClickBlock` dans cette boîte → paquet `S2CPylonInfo`) → overlay HUD natif près du réticule : nom de chaque événement (clé `skyzer_beyond.event.<id>`), état, compte à rebours `Formats.duration`, et la dernière annonce staff (5 min).
  - Annonces : abonné à `BroadcastEvent` → texte gardé 5 min, particules `RUNNING` pendant 10 s.
- [ ] **Step 1 :** `WorldEventStatusTest` (imminent à 6 000 ticks, calme à 6 001, `overall`) ; GameTest `startAppelleLeType` (type de test enregistré sur l'Overworld : `/skz event start` appelle `start` une fois avec le `ServerLevel` de l'Overworld ; type sur une dimension inconnue → rien appelé, message d'erreur ; aucun appel à `start` sans commande pendant 200 ticks même si `nextStartTick()` est dépassé) ; GameTests (`skz event start skyzer_beyond:demo_event` → `PylonBlockEntity.state() == RUNNING` après 20 ticks ; `BroadcastEvent` posté → dernière annonce mémorisée).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : événements du monde, /skz event et Pylône actif"`.

---

### Tâche 23 : Rumeurs et Tableau des rumeurs

**Files:**
- Create: `spawn/tavern/RumorSources.java`, `RumorSource.java`, `Rumor.java`, `RumorBoard.java` (`SavedData`), `RumorBoardBlock.java`, `RumorScreen.java`, `NextEventRumor.java`
- Create: `assets/skyzer_beyond/html/rumeurs/index.html`, `rumeurs.js`, `rumeurs.css` ; exemple `src/main/resources/defaults/skyzer_beyond/taverne/rumeurs_lore.json` + ligne `taverne/rumeurs_lore.json` dans `defaults/skyzer_beyond/index.txt`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/tavern/RumorTextTest.java` ; GameTests `SpawnBlocksGameTests.rumeursDuJour`, `.indicePayant`

**Interfaces:**
- Produces (contrat §3.16) : `RumorSources.register(RumorSource s)` ; `interface RumorSource { String id(); List<Rumor> rumors(ServerLevel spawnLevel, BlockPos boardPos, RandomSource random); }` ; `record Rumor(String sourceId, Component vague, @Nullable Component precise, long preciseCostCents)` (« vague » : direction cardinale à 8 secteurs + distance arrondie à 250 blocs ; « précis » : direction en degrés arrondis à 15° + distance arrondie à 50 blocs — **jamais** de coordonnées).
  - Utilitaires purs : `static String RumorText.sector(int dx, int dz)` (`north`, `north_east`, …) ; `static int RumorText.roundTo(int distance, int step)`.
  - Sources : `next_event` (ici : prochain événement de `WorldEventRegistry`, nom + délai) ; `lore` (ici : rumeurs de `config/skyzer_beyond/taverne/rumeurs_lore.json`, `[{fr_fr, en_us}]`, 3 tirées par jour) ; `ruin` (M13) ; `guardian` (M15).
  - `RumorBoard` : renouvellement **chaque jour** à minuit (fuseau du serveur) — tirage de 6 rumeurs au plus (toutes sources), mémorisé (`SavedData` `skyzer_beyond_rumors`) ; indices précis : action `rumeurs/buy {index}` → `EconomyService.debit(uuid, cost, TxType.FEE, "rumor:<jour>:<index>")` puis révélation **pour ce joueur seulement** (mémorisée pour la journée) ; coût par défaut 5,00 ⟡ (`spawn.rumorPreciseCost` = 500 centimes).
  - `RumorBoardBlock extends ProtectedBlock` (`tableau_rumeurs`) : clic → `WebNet.open(p, "rumeurs", init, pos)` (écran déclaré par `WebScreens.declare("rumeurs", "skyzer_beyond.spawn.rumeurs.")`) ; l'action `rumeurs/buy` exige `WebSessions.pos(p)` non nul et `Guard.near(p, dim, pos, 8)`.
- [ ] **Step 1 :** `RumorTextTest` (`sector(0, -10) == "north"`, `sector(10, 10) == "south_east"`, `roundTo(1130, 250) == 1000`, `roundTo(1130, 50) == 1150`) ; GameTests (`rumeursDuJour` : deux lectures le même jour → mêmes rumeurs ; après changement de jour simulé → nouvelles ; `indicePayant` : solde 10,00 → 5,00, `precise` visible pour ce joueur seulement ; solde 1,00 → refus, rien révélé).
- [ ] **Step 2-4 :** FAIL → implémenter → PASS. **Step 5 :** commit `"M12bis : Tableau des rumeurs et sources de rumeurs"`.

---

### Tâche 24 : Taverne des Éveillés (Aubergiste, catalogue, effets bornés, musique, enseigne)

**Files:**
- Create: `spawn/tavern/TavernCatalog.java`, `TavernEffectRules.java`, `TavernItems.java`, `Aubergiste.java`, `TavernScreen.java`, `EnseigneBlock.java`, `client/spawn/TavernMusic.java`, `client/spawn/AubergisteRenderer.java`
- Create: `assets/skyzer_beyond/html/taverne/index.html`, `taverne.js`, `taverne.css` ; exemple `src/main/resources/defaults/skyzer_beyond/taverne.json` + ligne `taverne.json` dans `defaults/skyzer_beyond/index.txt`
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/tavern/TavernEffectRulesTest.java`, `TavernCatalogTest.java` ; GameTests `SpawnBlocksGameTests.achatTaverne`, `.aubergisteInvulnerable`

**Interfaces:**
- Consumes: `EconomyService.debit(UUID, long, TxType.SHOP_BUY, "tavern:<id>")`, `Money.format`, `RewardGranter.grant` (objets → inventaire puis Relais postal), `JsonFiles`, `DataDir.root()` (fichier `config/skyzer_beyond/taverne.json`, chemin du cahier), `Perms.isStaff`, `Guard.near`, `Guard.realPlayer`, `BuiltInRegistries.POTION`.
- Produces:
  - `TavernItems` : `tavern_drink` (animation boire) et `tavern_meal` (manger) ; NBT `TavernId`, `Name` (`{fr_fr, en_us}`), `Nutrition`, `Saturation`, `Effects` (liste `{id, amplifier, duration}`) ; à la consommation, effets appliqués **après** une nouvelle validation par `TavernEffectRules` (un objet ancien ou modifié ne dépasse jamais la règle).
  - `record TavernEntry(String id, Map<String,String> name, String kind, long priceCents, int nutrition, float saturation, List<EffectSpec> effects)` ; `record EffectSpec(ResourceLocation effect, int amplifier, int durationTicks)` ; `TavernCatalog.get(server)` : `List<TavernEntry> entries()`, `void save(List<TavernEntry>)` (staff, atomique), JSON invalide → log, fichier intact.
  - `TavernEffectRules` (pur) : `static Optional<String> violation(EffectSpec e, Map<ResourceLocation, List<int[]>> vanillaPotions, int maxDurationTicks)` — `vanillaPotions` = pour chaque effet, la liste `[amplifier, durée]` des potions vanilla qui le donnent ; **refus** si aucun potion vanilla ne donne cet effet, si `amplifier` > amplificateur maximal vanilla, ou si `duration` > durée maximale vanilla **à cet amplificateur**, ou si `duration > maxDurationTicks` (« durée courte », config `spawn.tavernMaxEffectTicks` = **1 200**, 60 s) ; une entrée en violation est **ignorée** (log, non vendue).
  - `Aubergiste extends SkyzerGeoEntity` (`aubergiste`) : invulnérable, immobile, non poussable, persistant ; regard vers le joueur proche ; clic → `WebNet.open(p, "taverne", init, aubergiste.blockPosition())` (écran déclaré par `WebScreens.declare("taverne", "skyzer_beyond.spawn.taverne.")` ; objets en `WebJson.item`, noms en `WebJson.text` ; catalogue, prix, effets lisibles ; mode staff : édition des entrées → action `taverne/save`) ; action `taverne/buy {id, count ≤ 16}` → `Guard.near(p, dim, WebSessions.pos(p), 8)`, entrée valide, **débit puis remise dans le même appel** (`RewardGranter`) ; solde insuffisant → refus, rien donné.
  - Musique : `TavernMusic` (client) — instance de son en boucle `skyzer_beyond:taverne_ambiance` (catégorie `RECORDS`, volume 0,6) jouée tant que le joueur est dans la boîte intérieure de la taverne (repère relatif : x −42..−24, y 1..11, z −40..−26 autour de l'ancre du spawn, transmise au client à la connexion par un petit paquet `S2CSpawnInfo(anchor)`), arrêtée avec un fondu de 1 s dès qu'il en sort.
  - `EnseigneBlock` (`enseigne_taverne`, `ProtectedBlock`) : enseigne murale décorative (texte « Taverne des Éveillés » par clé de traduction dessiné par un `BlockEntityRenderer`).
- [ ] **Step 1 : tests qui échouent**

```java
@Test void forceRefuseeAuDelaDeLaPotionForte() { // potions vanilla : force 0 / 3600, 0 / 9600, 1 / 1800
    assertTrue(TavernEffectRules.violation(spec("strength", 2, 200), POTIONS, 1200).isPresent());
    assertTrue(TavernEffectRules.violation(spec("strength", 1, 1200), POTIONS, 1200).isEmpty());
}
@Test void dureeCourte() { assertTrue(TavernEffectRules.violation(spec("speed", 0, 1201), POTIONS, 1200).isPresent()); }
@Test void effetSansPotionRefuse() { assertTrue(TavernEffectRules.violation(spec("haste", 0, 100), POTIONS, 1200).isPresent()); }
@Test void exempleDuCatalogueValide() { /* taverne.json livré : toutes les entrées sans violation (pain de l'auberge, bière ambrée : vitesse I 30 s, infusion de Sève : régénération I 20 s) */ }
```
  `POTIONS` est construit dans le test à partir des valeurs vanilla 1.20.1 (force 3600/9600 à 0, 1800 à I ; vitesse 3600/9600 à 0, 1800 à I ; régénération 900/1800 à 0, 450 à I) ; en jeu, la table est construite depuis `BuiltInRegistries.POTION`.
- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter ; GameTests `achatTaverne` (solde 20,00, bière 3,50 × 2 → solde 13,00, deux objets reçus ; solde 1,00 → rien) et `aubergisteInvulnerable`. **Step 4 :** PASS.
- [ ] **Step 5 : commit** — `"M12bis : Taverne des Éveillés (Aubergiste, catalogue, effets bornés, musique, enseigne)"`.

---

### Tâche 25 : Vérification en jeu (critères 55 à 58)

**Files:** `docs/verifications/m12bis-spawn.md` (preuves).

Procédure `docs/LANCER.md` (verrou ; ligne `SKYZER_BEYOND — runClient/runServer (M12bis spawn) — <heure> — fin estimée <heure + 2 h>` ; rappel programmé ; libérer à chaque fin de lancement). Les mondes de test sont créés dans `run/saves/` (solo) et `run-server/` (dédié, `world` supprimé avant chaque graine).

- [ ] **Critère 55** — quatre graines (noter chaque graine choisie après essai dans `docs/verifications/m12bis-spawn.md`) : **plate** (type de monde « plat » ou graine connue pour une plaine au centre), **vallonnée** (collines au centre), **océan en (0, 0)**, **montagneuse**. Pour chacune, en solo **et** sur serveur dédié pour au moins une : `/skz spawn info` (coordonnées, valable/raison), le joueur apparaît sur la plaque (0, 1, 10), capture aérienne (mode spectateur à 80 blocs) ; vérifications : pas de marche > 1 bloc dans la couronne (commande de contrôle de développement `/skz spawn check` — ajoutée **ici** dans `SpawnCommands`, nœud `skz.spawn`, qui parcourt la couronne et compte les marches > 1 et les cases d'air sous l'emprise jusqu'à 16 blocs : attendu 0 et 0, sauf le cas « moins mauvais » qui indique sa raison), pas de caverne sous le spawn, avenues en `dirt_path` jusqu'au bord ; montagne : avertissement présent dans `logs/latest.log`.
- [ ] **Critère 56** — dans la zone : coup d'épée entre deux joueurs (`runClient` + `runClient2` sur `runServer`) sans effet ; cassage et pose refusés ; **déployeur de Create** (pioche) orienté vers un bloc de la zone : rien ne casse ; TNT et creeper (`/summon` hors zone qui s'approche, et TNT posée par un admin) : aucun dégât ; boule de feu de **ghast** (`/summon minecraft:fireball` hors zone, `power` vers la zone) et de **blaze** (`minecraft:small_fireball`) : aucun bloc détruit, aucun feu ; **explosions des mods**, chacune seulement si le mod est chargé (`ModList.get().isLoaded(...)` vrai, sinon ligne « non essayé : mod absent ») — dans le lancement de dev s'il y est, sinon dans la **copie du pack complet** (jamais l'instance de Killian) : obus explosif de **Create Big Cannons** (`createbigcannons:he_shell` tiré par un canon monté hors zone vers la zone, `isLoaded("createbigcannons")`), arme à munition explosive de **TaCZ** (`tacz:modern_kinetic_gun` d'un `GunId` explosif du pack par défaut, ex. lance-roquettes, tiré vers la zone, `isLoaded("tacz")`), **Mekanism** (`isLoaded("mekanism")` : lance-flammes `mekanism:flamethrower` dirigé vers des blocs inflammables de la zone → aucun feu ; explosion de réacteur de Mekanism Generators seulement si praticable en essai, sinon noté « non essayé : non praticable ») ; pour chaque essai : capture avant/après et bloc cible intact ; toute brèche est notée dans `tasks/todo.md` avec le mod, l'outil et l'événement manquant (Review Focus 1) ; aucun mob hostile n'apparaît la nuit (observer 3 nuits accélérées `/time add`, compter les hostiles dans la boîte par `/execute if entity`) ni n'entre ; admin avec `skyzer_beyond.spawn.bypass` (`/rank perm set` d'Erinium) construit librement ; claim FTB Chunks refusé dans la zone ; Étal (si M6 existe) refusé même pour l'admin.
- [ ] **Critère 57** — `.schem` du spawn posé en dev : Waystones et `blocksyouneed_luna` sont absents du dev → bloc de repli + **un** avertissement par id dans `logs/latest.log` (copier les lignes) ; idem `/skz schem place test/mini_v2 …`.
- [ ] **Critère 58** — passer une Arche → menu des warps (créer un warp par `/setwarp`) → téléportation ; Panthéon affiche le baltop à jour (après un `/eco give`, ≤ 60 s) ; Autel (si M9) donne la récompense du jour une seule fois ; chaque Plaque d'Ordre (si M8) affiche la réputation ; Présentoir ne montre que les kits du rang ; Pupitre s'ouvre à la première connexion (nouveau pseudo) ; Pylône annonce `skz event start skyzer_beyond:demo_event` (lumière, particules, infobulle au regard) ; un zombie poussé (`/summon` + coups) vers une Sentinelle est repoussé à la frontière avec l'onde visible. Les éléments dépendant d'un plan non encore exécuté sont notés « en attente de Mx » dans les preuves.
- [ ] **Taverne** : achat d'une boisson, effet appliqué et borné, musique qui démarre en entrant et se coupe en sortant ; rumeurs lisibles, indice précis payant.
- [ ] **Pack complet (critère 36)** : copie de l'instance, monde neuf : le spawn se pose avec les vrais blocs de Waystones / BYN, aucune nouvelle erreur du mod.
- [ ] Commit des preuves : `"M12bis : preuves de vérification en jeu (critères 55-58)"`.

---

### Tâche 26 : Mesures (§17)

- [ ] **Recherche d'emplacement** : durée de `SpawnSiteFinder.find` (nanoTime) sur les quatre graines, nombre d'échantillons de hauteur calculés (compteur) — valeurs notées telles quelles.
- [ ] **Pose du spawn** : durée totale de `onServerStarted` (génération des chunks + pose + terrassement) en solo et en dédié, une mesure par graine.
- [ ] **Zones** : `/forge tps` (ou Spark si présent) au spawn avec 2 joueurs et 20 zombies poussés pendant 2 minutes, comparé à la même scène hors zone ; coût moyen de `ZoneRepel` (nanoTime cumulé / nombre d'appels).
- [ ] **Génération de structures** (`SchemStructure`, pour M13) : préparer la mesure de la note BDC « Un gros modpack ne génère pas deux fois le même monde à graine égale » — comparer des **durées**, pas des blocs : temps de génération d'un carré de 21 × 21 chunks (`/forceload` interdit : utiliser la pré-génération par téléportation ou `ChunkMap` en développement) avec et sans `schem_demo` dans un `structure_set` de test ; noter.
- [ ] Reporter dans `docs/verifications/m12bis-spawn.md` (mesuré ou non) ; commit.

---

### Tâche 27 : Suivi, leçons, base de connaissances, commit final

- [ ] `tasks/todo.md` : cocher M12bis ; lister les repères restés lodestone faute de plan exécuté, la musique si elle attend Killian, `spawn.demoEvent` à couper quand M16 livre ses événements.
- [ ] `tasks/lessons.md` : pièges rencontrés.
- [ ] `D:\BDC` (lire `Accueil.md`, `Conventions.md`, chercher avant de créer) : forme générale des faits établis — par exemple « `LevelEvent.CreateSpawnPosition` annulé + pose dans `ServerStartedEvent` passe avant l'entrée de tout joueur » (avec la preuve de la Tâche 25), « `getBaseHeight(WORLD_SURFACE_WG)` évalue le terrain sans générer de chunk » (preuve de la Tâche 9), coût mesuré ; `python D:\BDC\outils\verifier.py`.
- [ ] Commit des seuls fichiers modifiés ; `git push origin master`.

---

### Tâche 28 : Avatar et cadre de profil au Panthéon (**à exécuter après M8**)

Dépendances : **M8** (exécuté après ce plan, README) produit `contracts.profile.AvatarJson.of(...)` → `{uuid (32 hex), frame, name}` et `client.profile.AvatarIcons` ; **M0b** fournit la route `mod://skyzer_beyond/avatar/<32hex>.png`, `html/kit/avatar.js` (`renderAvatar`) et `html/kit/frames.css`. **Option retenue (la plus simple)** : une tâche différée qui appelle directement `AvatarJson.of`, plutôt qu'une détection de classe par réflexion. Tant que M8 n'est pas exécuté, cette tâche reste non cochée dans `tasks/todo.md` (« en attente de M8 ») et le Panthéon affiche les noms sans avatar ; si `AvatarJson` est absent du code au moment de l'exécuter : **STOP**, ne pas le recréer (README, règle 2).

**Files:**
- Modify: `spawn/board/PantheonScreen.java` (état), `assets/skyzer_beyond/html/pantheon/{index.html,pantheon.js,pantheon.css}`, lang (`skyzer_beyond.spawn.pantheon.*` si un libellé s'ajoute)
- Test: `src/test/java/fr/eriniumgroup/skyzer/spawn/board/PantheonPageTest.java` ; GameTest `SpawnBlocksGameTests.pantheonPorteLeCadre`

**Interfaces:**
- Consumes: `AvatarJson.of(...)` (M8), `html/kit/avatar.js` `renderAvatar`, `html/kit/frames.css` et la route d'avatar (M0b).
- Produces: chaque entrée de l'état `pantheon` porte en plus `avatar` = `AvatarJson.of(...)` (`{uuid, frame, name}`), calculé côté serveur à l'ouverture pour les 50 entrées envoyées ; la page charge `../kit/avatar.js` et `../kit/frames.css` et affiche `renderAvatar(entry.avatar)` pour le podium (3 premiers de chaque classement) — la classe du cadre est choisie par le kit dans sa liste blanche, jamais insérée telle quelle.
- [ ] **Step 1 : tests qui échouent** — GameTest `pantheonPorteLeCadre` (cadre `frame_seve` actif pour le joueur A par `CosmeticService.setActiveFrame` → l'état `pantheon` contient pour A `avatar.frame == "seve"` — nom court rendu par `AvatarJson` —, pour B `avatar.frame == "none"`) ; JUnit `PantheonPageTest.avatarParLeKit` (`pantheon.js` appelle `renderAvatar` et ne construit aucune classe ni URL d'avatar lui-même ; `index.html` charge `avatar.js` et `frames.css`, aucune URL `http`).
- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter. **Step 4 :** PASS ; essai en jeu (verrou `docs/LANCER.md`) : cadre visible autour de l'avatar au Panthéon, capture.
- [ ] **Step 5 : commit** — `"M12bis : avatar et cadre de profil au Panthéon (après M8)"` puis `git push origin master`.

---

## Écarts au contrat

1. **`PlacementTask`** : ajout de `boolean step(long nanosBudget)`, `void runToCompletion()`, `double progress()` (le contrat ne disait pas comment la tâche avance ; la pose bloquante du spawn en a besoin).
2. **`SchemFile`** : ajout de `paletteIndexAt`, `stateStringAt`, `palette()`, `version()`, `dataVersion()`, `markers()` (tests hors jeu sans registres ; marqueurs en métadonnée `SkyzerMarqueurs`).
3. **Nouveau point d'extension `schem.SchemMarkers.register(String, SchemMarkerHandler)`** et convention de métadonnée `SkyzerMarqueurs` (`Type`, `Pos`, `Data`) : utilisés par M13 (coffres, Sentinelles, énigmes, arènes) et M15-M17 (arènes, quartiers).
4. **`schem.TerrainMode`** (nom inchangé) traduit vers le `TerrainAdjustment` vanilla : 1.20.1 n'a pas d'`ENCAPSULATE` ; `ENCAPSULATED` est rendu par `beard_box` en génération + coque de pierre en pose précise.
5. **`ZoneService`** : ajouts `all()`, `has(Level, BlockPos, ZoneFlag)` et `static hasFlag(LevelAccessor, BlockPos, ZoneFlag)` (lecture sûre depuis les mixins et les fils de génération). M6 refuse l'Étal dans **toute** zone (`ZoneService.get(server).at(dim, pos).isPresent()`, cahier §9.2 « toute zone protégée ») ; `NO_ETAL` reste posé sur le spawn et n'est jamais contournable.
6. **`Leaderboards`** : ajouts `ids()`, `topVisible(...)`, `displayKey(...)`, `ValueFormat` (NUMBER/MONEY/DATE) et `register(id, provider, format)` (M15 fournit des horodatages ms pour `guardian_<id>`, affichés en date), nœud `skyzer_beyond.leaderboard.hidden` (« joueurs hidden du classement » : le cahier ne dit pas d'où vient ce statut).
7. **`WorldEventRegistry`** : ajouts `get(String)`, `WorldEventStatus` (états CALM / IMMINENT / RUNNING) ; type de démonstration `skyzer_beyond:demo_event` en attendant M16/M17.
8. **`RumorSource`** : signature précisée `rumors(ServerLevel, BlockPos boardPos, RandomSource)` → `List<Rumor>` ; `Rumor` à deux niveaux (vague / précis payant). M13 et M15 l'implémentent.
9. **`plaque_ordre`** (bloc de M8) : ce plan pose la propriété de blockstate **`order`** (`seve`, `engrenage`, `etoiles`) ; **M8 doit la déclarer** sous ce nom (sinon état par défaut + avertissement).
10. **Bloc `pantheon`** en plusieurs cases (`part`), largeur configurable `spawn.pantheonWidth`.
11. **`world.entity.SkyzerGeoEntity` et `world.entity.ai.TickThrottle`** : propriétaire unique **M12bis** (Tâche 16 ; premier utilisateur dans l'ordre d'exécution : Sentinelles du spawn) ; M13, M14, M15, M16, M17 les consomment sans les recréer (ARCHITECTURE §3.17).
12. **Ouverture du Pupitre « après le Sceau »** : sur `sceau.SceauAuthenticatedEvent` de M1 (ajout au contrat porté par M1).
13. **Écrans MCEF du spawn** déclarés ici, avec leurs préfixes de clés (`WebScreens.declare(id, "skyzer_beyond.spawn.<id>.")`) : `pantheon`, `welcome`, `rumeurs`, `taverne` ; `warps` et `kits` restent à M3 (ouverts avec la position du bloc).
14. **Sentinelle du spawn ≠ Sentinelles des Ruines** : `skyzer_beyond:sentinelle` (spawn, invulnérable) **n'entre pas** dans le tag d'entités `skyzer_beyond:sentinels` de M13 (utilisé par M14 pour la « ruine restaurée »).
15. **`SchemMarkers.isRegistered(String)`** : ajout (Tâche 4), consommé par M15.
16. **Tâche 28 différée après M8** (cadre de profil au Panthéon) : appel direct de `CosmeticService.frameOf`, sans détection de classe ; à reporter dans l'index des plans (non modifié ici).

## Couverture du cahier

| Exigence (§14 quater sauf mention) | Tâche |
|---|---|
| Toutes les structures en Sponge `.schem` v2/v3, pas de `.nbt` ni `.schematic` | 1, 6 |
| Lecteur maison : palette par nom, `BlockData` en varints, `BlockEntities`, `Entities`, `Offset`, métadonnées | 1, 4 |
| WorldEdit GPL : lu, pas copié ; spécification publique ; pas une dépendance | 1 (Global Constraints) |
| Blocs des autres mods utilisables ; absent → repli configurable + avertissement unique, pas de crash | 2, 25 |
| Génération : type de structure qui charge un `.schem` ou un ensemble de pièces, déclaré par données, découpé par chunk | 6 |
| Pose précise : `/skz schem place <nom> <x y z> [rotation] [miroir]` + API interne | 4, 7 |
| Grosses structures sur plusieurs ticks | 4, 7, 14 |
| Adaptation au terrain par structure : enterrée, remblai (`beard_box`/`beard_thin`), encapsulée | 5, 6 |
| Terrassement de la pose précise : remplir sous la structure (talus doux), dégager au-dessus, raccorder les bords | 5 |
| Assets de rendu du pack pour choisir les blocs et faire des aperçus, jamais commités | 17 (aperçus) ; règle `.gitignore` existante |
| Spawn posé à la création de tout monde (solo ou serveur), au plus près du centre, une seule fois (état mémorisé) | 10 |
| Config : activer, centre de recherche, `.schem` utilisé | 10 (`SpawnConfig`) |
| Étape 1 : spirale 16 → 512 (configurable), sans générer de chunk, `getBaseHeight(WORLD_SURFACE_WG)` + source de biomes, grille 133 × 133 + couronne | 8, 9 |
| Critères : océan/rivière/océan profond, sous le niveau de la mer ; dénivelé q90 − q10 ≤ 12 ; pas de départ de structure majeure dans l'emprise + marge | 8, 9 |
| Le moins mauvais + avertissement ; coordonnées mémorisées et affichées par `/skz spawn info` | 8, 10, 14 |
| Étape 2 : hauteur = médiane ; sol (y = 0 du `.schem`) à cette hauteur | 8, 10 |
| Étape 3 : remplir sous les fondations jusqu'au sol (pierre puis surface du biome) ; combler les cavernes jusqu'à 16 blocs | 5 (`fillLayers`, `remblaiSurfaceDuBiomeHerbe`, `…Sable`), 10 |
| Étape 4 : l'air dégage, `structure_void` ne touche à rien | 4 |
| Étape 5 : couronne 24 (configurable), pente douce adoucie, pas de marche > 1, remblai/déblai, végétation coupée proprement, avenues en `dirt_path` | 5, 10, 25 |
| Étape 6 : chunks générés puis posés avant le premier joueur, plusieurs ticks si besoin, état écrit après la pose complète ; zone couvre la couronne | 10, 11 |
| `.schem` du spawn conçu par Killian, non redessiné, chargé depuis les ressources | 1 (copie), 10 |
| Zone protégée = emprise + 32 (configurable) | 10, 11, 14 |
| Pas de PvP | 12 |
| Pas de cassage ni de pose (joueurs, machines, faux joueurs, pistons) | 12, 25 |
| Interactions autorisées (portes, boutons, leviers, coffres publics, blocs du mod, sièges, PNJ) | 12 |
| Pas d'explosions (TNT, creepers, boules de feu, Create Big Cannons, TaCZ, Mekanism) ni dégâts de terrain | 12 (dont `bouleDeFeuDeGhastSansDegats`, `bouleDeFeuDeBlazeSansFeu`), 25 (essais explicites Create Big Cannons, TaCZ, Mekanism, chacun derrière `isLoaded`, pack complet si absents du dev), Review Focus 1 |
| Pas de propagation du feu, pas d'écoulement de liquides depuis l'extérieur | 12 |
| Mobs hostiles : pas d'apparition, repoussés à la frontière, pas de ciblage ; projectiles extérieurs arrêtés | 12 |
| Pas de claim FTB Chunks | 13 |
| Permission `skyzer_beyond.spawn.bypass` | 11, 12 |
| `/skz spawn info`, `setradius <r>`, `regenerate` (avec confirmation) | 14 |
| Repères `reperes.json` : lodestones remplacées par les blocs du mod | 15 |
| Blocs du spawn incassables dans la zone, posables ailleurs par le staff, écrans MCEF | 15, 18-24 (`ProtectedBlock`) |
| Arche de voyage : menu des warps (image, description, coût, permission `skyzer_beyond.warp.<nom>`), effet de passage, délai annulé par dégâts hors spawn | 18 (+ M3) |
| Panthéon : mur multi-blocs de largeur configurable, fortunes, Contrats semaine/total, premiers vainqueurs Gardiens et boss, clic → classement complet, ≤ 60 s, joueurs `hidden` exclus | 19 (+ fournisseurs M2/M8/M15/M17) |
| Autel des récompenses (bloc de M9) : seulement le placer | 15 (bloc de M9) |
| Plaques d'Ordre (bloc de M8) : seulement les placer | 15 (bloc de M8, Écart 9) |
| Présentoir à kits : kits du rang, contenu, délai restant | 20 (+ M3) |
| Pupitre d'accueil : règles, liens, guide, entrée Acte I ; première connexion après le Sceau ; éditable en jeu et en fichier `config/skyzer_beyond/accueil/` FR/EN | 21 |
| Pylône actif : bloc multiple (flèche du `.schem`), annonce les événements avec compte à rebours (clic ou regard → infobulle), lumière/particules selon calme/imminent/en cours, diffuse `/broadcast` | 22 (+ M3 `BroadcastEvent`) |
| `WorldEventRegistry` (§3.16), `/skz event` | 22 |
| Sentinelles animées GeckoLib/Blockbench aux portes est et ouest : immobiles, invulnérables, non déplaçables, tête vers les joueurs, onde de répulsion ; logique serveur, animation client | 15, 16, 17 |
| Taverne : Aubergiste PNJ GeckoLib invulnérable et immobile ; nourriture et boissons à effets (courts, jamais plus forts que les potions vanilla) contre Éclats ; `config/skyzer_beyond/taverne.json` éditable en jeu ; écran MCEF | 24, 17 |
| Tableau des rumeurs : ruine non explorée la plus proche (direction/distance approximatives), Gardien invaincu, prochain événement, rumeurs de lore de Killian ; renouvelées chaque jour ; indices précis payants | 23 (+ M13 `ruin`, M15 `guardian`) |
| Musique d'ambiance en boucle, coupée hors de la taverne | 24, 17 |
| Salle commune, cheminée, tables, mezzanine, terrasse : décor du `.schem` | (déjà dans le `.schem` validé) |
| Enseigne de la taverne | 24, 17 |
| Système générique de zones réutilisable (quartiers, arènes) | 11 |
| Étal jamais au spawn, refus même avec bypass (§9.2) | 11, 12 (`NO_ETAL`) + M6 |
| Comptoir sans staff réglé par le spawn (§0.2 bis) | 15 (pose du Comptoir de M4) |
| Config `enabled` par système (§15), JSON invalide sans écrasement | 2, 10, 21, 23, 24 |
| Performances : pas de chunk forcé, génération mesurée, IA sans recherche de chemin coûteuse (§17) | 9, 16, 26 |
| Critère 55 | 8, 10, 25 |
| Critère 56 | 12, 13, 25 |
| Critère 57 | 2, 25 |
| Critère 58 | 16, 18-24, 25 |
| Critère 36 (partie M12bis) | 25 |
| Cadre de profil (cosmétique des Ordres, §11) autour des avatars du Panthéon | 28 (après M8) |
| Clés des pages couvertes par les préfixes déclarés (contrat i18n M0b) | Global Constraints, 19, 21, 23, 24 |
| `SchemMarkers.isRegistered` (consommé par M15) | 4 (`marqueurEnregistreConnu`) |
| Commit puis `git push origin master` après chaque tâche vérifiée (dépôt public) | Global Constraints, 27 |
