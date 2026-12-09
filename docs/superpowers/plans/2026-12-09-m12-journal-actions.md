# M12 — Journal des actions (consultation seule) : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** journaliser, façon CoreProtect, poses et cassages de blocs, ouvertures de conteneurs et objets pris/déposés, explosions (cause), morts de joueurs (tueur) et commandes staff, sans aucune écriture disque dans le tick, et les consulter par `/skz inspect` (clic) et `/skz lookup`.

**Architecture:** les écouteurs Forge (thread serveur) ne font que construire un `ActionRecord` et le déposer dans une file non bloquante ; un fil dédié regroupe les enregistrements par dimension, jour et région (512 × 512 blocs), les compresse en segments ajoutés à `<dim>/<jour>.dat` et inscrit chaque segment dans l'index `<dim>/<jour>.idx`. Les recherches lisent l'index (filtre par région et par temps) sur un exécuteur hors tick et rendent la main au thread serveur pour l'affichage. Une mesure intégrée (`ActionLogMetrics`) chronomètre chaque écouteur.

**Tech Stack:** Forge 47.4.20 / Minecraft 1.20.1 (mappings officiels), Java 17 (`java.util.zip.Deflater`, `FileChannel`), JUnit 5.10.2, GameTests Forge.

**Spec:** `CAHIER_DES_CHARGES.md` §6.2 (ligne « Journal des actions »), §6.3, §3.2 (pas de rollback), §15, §17, §18 n° 32 ; `docs/ARCHITECTURE.md`.

**Dépendances :** M0a (`SkyzerServerConfig`/`XxxConfig.define`, `WorldPaths.of(server, "actionlog")`, `Perms`, `Texts`, `Formats.duration`, `Guard.realPlayer`, `core.command.SkzRoot`) ; M3 (`core.text.Durations.parse`, `gametest.TestPlayers`, Tâche 1 de M3). Aucun écran MCEF : les résultats s'affichent dans le chat (ce n'est pas un écran ouvert).

**Critères §18 :** n° 32 ; part « journal » du n° 36 (`runServer` sans erreur).

## Global Constraints

- Paquet `fr.eriniumgroup.skyzer.actionlog` ; code en anglais, commentaires et commits en français.
- Actions journalisées (§6.3) : bloc posé, bloc cassé, conteneur ouvert, objets pris / déposés dans un conteneur, explosion (cause), mort d'un joueur (tueur), commande staff exécutée. **Consultation seule** : aucun rollback (§3.2).
- Écriture **asynchrone, par lots**, fichiers **par dimension et par jour**, **index par région** ; **aucune écriture disque dans le tick** (§6.3, §17).
- Purge configurable, **défaut 30 jours** (§6.3).
- Objectif : **< 0,5 ms par tick en moyenne avec 20 joueurs actifs, mesuré** ; taille et coût mesurés avant d'annoncer la fonction terminée ; aucun chiffre présenté comme mesuré s'il ne l'a pas été (§6.3, §17).
- Données dans `<monde>/skyzer_beyond/actionlog/` (§15) via `WorldPaths.of(server, "actionlog")`.
- Commandes : `/skz inspect`, `/skz lookup <joueur|rayon|durée|action>` (§6.2), nœuds `skyzer_beyond.command.skz.inspect`, `skyzer_beyond.command.skz.lookup`, `skyzer_beyond.command.skz.actionlog` (staff, défaut OP 2).
- Tout texte visible par clé `skyzer_beyond.actionlog.*` en `en_us` et `fr_fr`.
- Aucune classe client ; aucun mod optionnel nommé.
- **Commit puis `git push origin master` après chaque tâche vérifiée** : dépôt **public** `origin` (https://github.com/JLSkyzer/skyzer-adventure-beyond), branche `master` ; seulement les fichiers de la tâche (`git status` et `git diff` relus avant), jamais de secret, de jar ni d'asset extrait d'un autre mod. Chaque étape « Commit » de ce plan est suivie de ce `git push`.

## Review Focus

1. **Arrêt du serveur avec une file non vide** → tout ce qui est en file est écrit avant la fin de `ServerStoppingEvent` (sinon les dernières actions d'un pillage disparaissent). Test : `ActionLogWriterTest.closeEcritToutLeReste` (Tâche 3).
2. **Arrêt brutal pendant l'écriture d'un segment** (segment tronqué en fin de `.dat`, entrée d'index absente ou pointant au-delà de la taille) → la lecture ignore le segment incomplet sans exception et le reste du jour reste lisible. Test : `ActionLogStoreTest.segmentTronqueIgnore` (Tâche 2).
3. **Conteneur ouvert sans clic sur un bloc** (sac à dos, `/enderchest`, `/invsee`, Lootr, menu d'une entité) → pas de position : aucune ligne « prise/dépôt » rattachée à un faux bloc ; les conteneurs de bloc (dont Lootr) sont suivis. Test : `ContainerTrackerGameTest.menuSansBlocIgnore` (Tâche 5).
4. **Recherche très large** (`/skz lookup t:30d` sans autre filtre sur un gros serveur) → exécutée hors tick, plafonnée à `maxResults`, résultat paginé ; le tick ne ralentit pas. Test : `LookupGameTest.rechercheLargeHorsTick` (Tâche 7).
5. **Changement de jour pendant un lot** (enregistrements de 23:59:59 et 00:00:01 dans le même lot) → chacun dans le fichier de son jour. Test : `ActionLogWriterTest.lotACheval` (Tâche 3).

---

### Tâche 1 : Modèle d'enregistrement et codec binaire

**Files:**
- Create: `src/main/java/fr/eriniumgroup/skyzer/actionlog/ActionType.java`, `ActionRecord.java`, `ActionRecordCodec.java`, `Regions.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/actionlog/ActionRecordCodecTest.java`

**Interfaces:**
- Produces :
  - `enum ActionType` : `BLOCK_PLACE(0,"place")`, `BLOCK_BREAK(1,"break")`, `CONTAINER_OPEN(2,"open")`, `ITEM_TAKE(3,"take")`, `ITEM_PUT(4,"put")`, `EXPLOSION(5,"explosion")`, `PLAYER_DEATH(6,"death")`, `STAFF_COMMAND(7,"command")` ; `byte code()`, `String alias()`, `static Optional<ActionType> byCode(byte)`, `static Set<ActionType> parseAliases(String)` (accepte aussi les groupes `block` = place+break, `container` = open+take+put).
  - `record ActionRecord(long time, ActionType type, int x, int y, int z, @Nullable UUID actorId, String actor, String target, int count, String extra)` — `actor` = pseudo, ou `#<type d'entité>` / `#console` / `#unknown` ; `target` = id de bloc, id d'objet, tueur ou commande ; `extra` = cause d'explosion, type de dégât, `nbt` si l'objet porte un tag, `fake` pour un faux joueur.
  - `ActionRecordCodec.write(DataOutput, ActionRecord)` / `read(DataInput) -> ActionRecord` (UUID nul codé par un octet de présence ; chaînes en `writeUTF`, tronquées à 256 caractères à l'écriture).
  - `Regions.key(int x, int z) -> long` (`((long)(x >> 9) << 32) | ((z >> 9) & 0xFFFFFFFFL)`), `Regions.keysAround(int x, int z, int radius) -> LongSet` (`it.unimi.dsi.fastutil`, fourni par Minecraft).

- [ ] **Step 1 : test qui échoue**

```java
class ActionRecordCodecTest {
    @Test void allerRetour() throws IOException {
        ActionRecord r = new ActionRecord(1_765_000_000_000L, ActionType.ITEM_TAKE, -1234, 70, 98765,
                UUID.fromString("00000000-0000-0000-0000-000000000001"), "Steve", "minecraft:iron_ingot", 12, "nbt");
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        ActionRecordCodec.write(new DataOutputStream(b), r);
        assertEquals(r, ActionRecordCodec.read(new DataInputStream(new ByteArrayInputStream(b.toByteArray()))));
    }
    @Test void acteurSansUuid() throws IOException { /* actorId null, actor "#minecraft:creeper" → aller-retour égal */ }
    @Test void chaineTronquee() throws IOException { /* target de 1000 'a' → relu de longueur 256 */ }
    @Test void regions() {
        assertEquals(Regions.key(0, 0), Regions.key(511, 511));
        assertNotEquals(Regions.key(511, 0), Regions.key(512, 0));
        assertNotEquals(Regions.key(-1, 0), Regions.key(0, 0));
        assertEquals(4, Regions.keysAround(512, 512, 10).size()); // coin de 4 régions
    }
    @Test void alias() {
        assertEquals(EnumSet.of(ActionType.CONTAINER_OPEN, ActionType.ITEM_TAKE, ActionType.ITEM_PUT), ActionType.parseAliases("container"));
        assertEquals(EnumSet.of(ActionType.BLOCK_BREAK, ActionType.PLAYER_DEATH), ActionType.parseAliases("break,death"));
        assertTrue(ActionType.parseAliases("inconnu").isEmpty());
    }
}
```

- [ ] **Step 2 :** `./gradlew test --tests '*ActionRecordCodecTest'` → FAIL.
- [ ] **Step 3 :** implémenter les quatre classes.
- [ ] **Step 4 :** relancer → PASS.
- [ ] **Step 5 : commit** — `git commit -m "M12 : enregistrement d'action, codec binaire, régions"`.

---

### Tâche 2 : Stockage par dimension, jour et région (segments + index)

**Files:**
- Create: `actionlog/store/Segment.java`, `IndexEntry.java`, `ActionLogStore.java`, `StoreQuery.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/actionlog/store/ActionLogStoreTest.java`

**Interfaces:**
- Produces :
  - Disposition : `<root>/<namespace>/<path>/<AAAA-MM-JJ>.dat` et `.idx` (ex. `actionlog/minecraft/overworld/2026-12-09.dat`), jour = fuseau du serveur (`ZoneId.systemDefault()`, comme les réinitialisations du §11.1).
  - `Segment.encode(List<ActionRecord>) -> byte[]` : en-tête `int magic 0x534B4131` (« SKA1 »), `int count`, `int rawLength`, puis charge `Deflater` (niveau 6) ; `Segment.decode(byte[]) -> List<ActionRecord>` (lève `IOException` si magic ou longueur faux).
  - `record IndexEntry(long regionKey, long offset, int length, long minTime, long maxTime, int count)` ; 36 octets fixes, `write(DataOutput)`, `read(DataInput)`.
  - `ActionLogStore(Path root)` : `void append(String dimId, LocalDate day, long regionKey, List<ActionRecord> records) throws IOException` (écrit le segment à la fin du `.dat` **puis** l'entrée d'index à la fin du `.idx`, canaux gardés ouverts par (dimension, jour) et fermés au changement de jour ou à `close()`) ; `List<ActionRecord> read(StoreQuery q, int limit) throws IOException` ; `int purge(LocalDate today, int retentionDays) throws IOException` (supprime les paires de fichiers dont le jour < `today - retentionDays`, rend le nombre supprimé) ; `long sizeOnDisk()` ; `void close()`.
  - `record StoreQuery(@Nullable String dimId, long fromMillis, long toMillis, @Nullable LongSet regions, Predicate<ActionRecord> filter)` : `regions` nul = toutes ; lecture des jours de `from` à `to`, entrées d'index filtrées par région et par intervalle `[minTime, maxTime]`, segments décodés, filtre appliqué, tri par temps décroissant, arrêt à `limit`.
  - Robustesse : une entrée d'index dont `offset + length` dépasse la taille du `.dat`, ou un segment qui ne se décode pas, est **ignoré** (log `debug`), jamais d'exception vers l'appelant ; un `.idx` dont la taille n'est pas multiple de 36 est lu jusqu'au dernier enregistrement complet.

- [ ] **Step 1 : tests qui échouent** (`@TempDir Path dir`)
  - `ecritureEtLectureParRegion` : 3 segments (régions A, B, A) → `read(query regions={A})` rend les enregistrements des 2 segments A, triés du plus récent au plus ancien.
  - `filtreTemporelParIndex` : segments à t=1000-2000 et t=5000-6000 → requête `[4000, 7000]` ne décode que le second (compter les décodages par un compteur de test exposé par `Segment`).
  - `segmentTronqueIgnore` : après deux `append`, tronquer le `.dat` de 10 octets → `read` rend les enregistrements du premier segment, sans exception.
  - `purgeTrenteJours` : fichiers des jours J-31, J-30, J-1 ; `purge(J, 30)` supprime J-31 seulement (rend 1) ; les autres restent.
  - `jourEtDimensionSepares` : `append("minecraft:the_nether", J, …)` crée `minecraft/the_nether/<J>.dat`.
- [ ] **Step 2 :** lancer → FAIL. **Step 3 :** implémenter. **Step 4 :** relancer → PASS.
- [ ] **Step 5 : commit** — `git commit -m "M12 : stockage en segments compressés par dimension, jour et région, avec index et purge"`.

---

### Tâche 3 : Écrivain asynchrone par lots et mesure du coût

**Files:**
- Create: `actionlog/ActionLogWriter.java`, `actionlog/ActionLogMetrics.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/actionlog/ActionLogWriterTest.java`, `ActionLogMetricsTest.java`

**Interfaces:**
- Consumes : `ActionLogStore` (Tâche 2).
- Produces :
  - `ActionLogWriter(ActionLogStore store, int flushIntervalMillis, int maxBatch, Clock clock)` : `void submit(String dimId, ActionRecord r)` — **seul appel fait depuis le tick** : `ConcurrentLinkedQueue.offer` + compteur atomique, aucun verrou, aucune E/S ; un fil démon `skyzer-actionlog` vide la file toutes les `flushIntervalMillis` (2 000) ou dès `maxBatch` (2 048) enregistrements, regroupe par (dimension, jour du `time` de chaque enregistrement, région) et appelle `store.append` ; `void flush()` (bloquant, attend le vidage complet) ; `void close()` (flush puis arrêt du fil et `store.close()`) ; `long pending()`, `long written()`, `long bytesWritten()` ; une `IOException` d'écriture est journalisée (erreur) et le lot reste en tête de file pour l'essai suivant (jamais perdu en silence, jamais de boucle serrée : attente d'un intervalle).
  - `ActionLogMetrics` : `void add(long nanos)` (appelé par chaque écouteur, thread serveur seulement, champ `long` simple), `void endTick()` (fenêtre glissante des 1 200 derniers ticks, tableau circulaire), `double avgMsPerTick()`, `double maxMsPerTick()`, `long events()`.

- [ ] **Step 1 : tests qui échouent**
  - `submitNEcritPasDansLAppelant` : avec un `ActionLogStore` de test qui enregistre le nom du fil appelant, après `submit` + `flush`, tous les appels à `append` viennent du fil `skyzer-actionlog`.
  - `parLots` : 5 000 `submit` sur une même région → `append` appelé au plus 3 fois (lots de 2 048).
  - `closeEcritToutLeReste` : 10 `submit` puis `close()` immédiat → 10 enregistrements relus dans le store.
  - `lotACheval` : deux enregistrements de 23:59:59 et 00:00:01 (fuseau fixe `Europe/Paris` via `Clock`) → deux fichiers de jours différents.
  - `erreurDEcritureNePerdRien` : store qui lève une fois `IOException` puis réussit → après deux intervalles, les enregistrements sont écrits une seule fois.
  - `ActionLogMetricsTest.moyenneGlissante` : 1 200 ticks à 0,2 ms puis 1 200 ticks à 0,4 ms → `avgMsPerTick() == 0.4 ± 1e-9`, `maxMsPerTick() == 0.4`.
- [ ] **Step 2 :** lancer → FAIL. **Step 3 :** implémenter. **Step 4 :** relancer → PASS.
- [ ] **Step 5 : commit** — `git commit -m "M12 : écrivain asynchrone par lots, aucune E/S dans le tick, mesure intégrée"`.

---

### Tâche 4 : Service, configuration et cycle de vie

**Files:**
- Create: `actionlog/ActionLogSetup.java`, `ActionLogConfig.java`, `ActionLogService.java`, `ActionLogLifecycle.java`
- Modify: `SkyzerBeyond.java` (`ActionLogSetup.init(modBus)`), `core/config/SkyzerServerConfig.java` (`ActionLogConfig.define(b)`)
- Test: `src/main/java/fr/eriniumgroup/skyzer/gametest/actionlog/ActionLogServiceGameTest.java`

**Interfaces:**
- Produces :
  - `ActionLogConfig` (section `actionlog`) : `enabled` (`true`), `retentionDays` (`30`, §6.3), `flushIntervalSeconds` (`2`), `maxBatch` (`2048`), `lookupMaxRadius` (`100`), `lookupDefaultTime` (`"3d"`), `maxResults` (`1000`), `pageSize` (`10`), `staffCommands` (`["gamemode","give","tp","teleport","kill","effect","enchant","xp","experience","op","deop","ban","ban-ip","pardon","pardon-ip","kick","whitelist","clear","fill","setblock","summon","time","weather","gamerule","rank","eco","skz","sceau","mute","unmute","tempban","unban","warn","freeze","invsee","ecsee","vanish","god","fly","heal","feed","setspawn","setwarp","delwarp","broadcast","sudo"]`), `logAllCommandsOfStaff` (`true`).
  - `ActionLogService.get(MinecraftServer) -> Optional<ActionLogService>` (vide si `enabled` est faux ou serveur arrêté) : `void record(ResourceKey<Level> dim, ActionRecord r)` (→ `writer.submit(dim.location().toString(), r)`), `CompletableFuture<List<ActionRecord>> query(StoreQuery q)` (exécuteur à un fil `skyzer-actionlog-lookup`, jamais le thread serveur), `ActionLogMetrics metrics()`, `ActionLogWriter writer()`, `ActionLogStore store()`.
  - `ActionLogLifecycle` : `ServerStartedEvent` → crée le service sur `WorldPaths.of(server, "actionlog")` et lance une purge (`retentionDays`) sur l'exécuteur de recherche ; purge relancée toutes les 24 h (compteur de ticks, 1 728 000) ; `ServerStoppingEvent` → `writer.close()` (vide la file) ; `TickEvent.ServerTickEvent` phase `END` → `metrics.endTick()`.

- [ ] **Step 1 : GameTest qui échoue** — `enregistrementRelu` : `record(overworld, r)` → `writer().flush()` (autorisé dans un test) → `query(...)` contient `r` ; `desactiveNeCreeRien` : avec `enabled=false` (posé par `ConfigValue.set` puis remis — note BDC : réécrit le toml et recharge, à remettre en fin de test), `get()` vide.
- [ ] **Step 2 :** `runGameTestServer` (verrou) → FAIL. **Step 3 :** implémenter. **Step 4 :** relancer → PASS (ligne `All N required tests passed`).
- [ ] **Step 5 : commit** — `git commit -m "M12 : service du journal des actions, configuration, purge à 30 jours"`.

---

### Tâche 5 : Écouteurs (blocs, conteneurs, explosions, morts, commandes staff)

**Files:**
- Create: `actionlog/capture/BlockCapture.java`, `ContainerTracker.java`, `ExplosionCapture.java`, `DeathCapture.java`, `CommandCapture.java`, `Actors.java`
- Test: `gametest/actionlog/CaptureGameTest.java`, `gametest/actionlog/ContainerTrackerGameTest.java`

**Interfaces:**
- Consumes : `ActionLogService.record`, `ActionLogMetrics.add`, `Perms.isStaff`, `Guard.realPlayer`.
- Produces : `Actors.of(@Nullable Entity e) -> (UUID id, String name)` : joueur → (uuid, pseudo) ; `FakePlayer` → (uuid rendu par le faux joueur, `[` + nom du profil + `]`) avec `extra` `fake` (note BDC : le faux joueur du déployeur de Create rend l'UUID du poseur) ; autre entité → (null, `#` + id du type) ; nul → (null, `#unknown`).
- Chaque écouteur : `@SubscribeEvent(priority = EventPriority.LOWEST)` (on journalise ce qui a réellement eu lieu, après les protections), ignore les événements annulés, côté serveur uniquement (`level.isClientSide()` → retour), mesure `System.nanoTime()` autour de son corps et l'ajoute à `metrics`.
  - `BlockCapture` : `BlockEvent.BreakEvent` → `BLOCK_BREAK`, `target` = id du bloc cassé ; `BlockEvent.EntityPlaceEvent` → `BLOCK_PLACE`, `target` = id du bloc posé (`getPlacedBlock()`), acteur = `getEntity()` ; `BlockEvent.EntityMultiPlaceEvent` → une ligne par bloc (`getReplacedBlockSnapshots()`).
  - `ContainerTracker` :
    - `PlayerInteractEvent.RightClickBlock` (serveur, non annulé) : si le bloc a une `BlockEntity`, mémorise (joueur → dimension, position, `server.getTickCount()`).
    - `PlayerContainerEvent.Open` : si le dernier clic du joueur date du tick courant ou du précédent → `CONTAINER_OPEN` (`target` = id du bloc) et **instantané** des cases du menu qui n'appartiennent pas à l'inventaire du joueur (`slot.container != player.getInventory()`) : `Map<ItemKey, Integer>` (`ItemKey` = id d'objet + `hashCode` du tag, et une copie de la pile pour le nom) ; sinon (sac à dos, ender chest, invsee, entité) rien n'est suivi.
    - `PlayerContainerEvent.Close` (déclenché aussi à la déconnexion : `Player.remove` → `doCloseContainer` → `PlayerContainerEvent.Close`, vérifié par `javap -c`) : nouvel instantané, différence par clé → `ITEM_TAKE` (quantité diminuée) ou `ITEM_PUT` (augmentée), `target` = id d'objet, `count`, `extra` = `nbt` si tag ; puis oubli de l'instantané.
  - `ExplosionCapture` : `ExplosionEvent.Detonate` → une ligne `EXPLOSION` par position de `getAffectedBlocks()` dont l'état n'est pas de l'air, `target` = id du bloc, acteur = `Actors.of(explosion.getIndirectSourceEntity())` (le joueur qui a allumé la TNT), `extra` = cause (`#` + type de `explosion.getExploder()`, ou `extra` = `getDamageSource().getMsgId()` si pas d'exploseur) — méthodes vérifiées par `javap` (`getIndirectSourceEntity()`, `getExploder()`, `getDamageSource()`).
  - `DeathCapture` : `LivingDeathEvent` d'un `ServerPlayer` → `PLAYER_DEATH`, acteur = le mort, `target` = tueur (`Actors.of(source.getEntity())`, pseudo ou `#type`), `extra` = `source.getMsgId()`.
  - `CommandCapture` : `CommandEvent` (non annulé, `getException() == null`) dont la source est un joueur réel avec `Perms.isStaff` (si `logAllCommandsOfStaff`) **ou** dont la racine (`getParseResults().getContext().getNodes().get(0)`) est dans `staffCommands`, ou la console (`#console`) → `STAFF_COMMAND`, `target` = commande complète (256 caractères), position = celle de la source.

- [ ] **Step 1 : GameTests qui échouent** (`TestPlayers.join`, actions par `player.gameMode.useItemOn(...)` et `player.gameMode.destroyBlock(pos)`, qui déclenchent les vrais événements — vérifié par `javap -c` de `ServerPlayerGameMode` : `ForgeHooks.onRightClickBlock`, `ForgeHooks.onBlockBreakEvent`) ; après chaque action `writer().flush()` puis `query` :
  - `poseEtCassage` : pose d'une pierre puis cassage → `BLOCK_PLACE` et `BLOCK_BREAK` à la position, acteur = pseudo.
  - `coffrePille` (critère 32) : coffre contenant 20 lingots de fer ; le joueur clique le coffre (`useItemOn` sur le coffre), prend 12 lingots par `menu.clicked(slot, 0, ClickType.PICKUP, p)` + dépôt dans son inventaire, dépose 3 pierres, ferme → `CONTAINER_OPEN`, `ITEM_TAKE minecraft:iron_ingot × 12`, `ITEM_PUT minecraft:stone × 3`, tous à la position du coffre.
  - `deconnexionMenuOuvert` : prendre 5 lingots puis `TestPlayers.leave` sans fermer → `ITEM_TAKE × 5` journalisé.
  - `menuSansBlocIgnore` : `/enderchest` (ou `p.openMenu` d'un `ChestMenu` sur l'ender chest) puis prise → aucune ligne `ITEM_TAKE`.
  - `explosionAvecCause` : TNT allumée par le joueur (`PrimedTnt(level, x, y, z, joueur)`) → lignes `EXPLOSION` avec acteur = pseudo et `extra` = `#minecraft:tnt`.
  - `mortAvecTueur` : un zombie (`EntityType.ZOMBIE`) tue le joueur (`hurt(damageSources().mobAttack(zombie), 1000)`) → `PLAYER_DEATH`, `target` = `#minecraft:zombie`.
  - `commandeStaff` : joueur OP 2 exécute `/time set day` → `STAFF_COMMAND` ; joueur non staff exécute `/home` → rien.
- [ ] **Step 2 :** lancer → FAIL. **Step 3 :** implémenter. **Step 4 :** relancer → PASS.
- [ ] **Step 5 : commit** — `git commit -m "M12 : capture des poses, cassages, conteneurs, explosions, morts et commandes staff"`.

---

### Tâche 6 : Requête `/skz lookup` (analyse des paramètres)

**Files:**
- Create: `actionlog/lookup/LookupQuery.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/actionlog/lookup/LookupQueryTest.java`

**Interfaces:**
- Consumes : `Durations.parse` (M3), `ActionType.parseAliases`, `Regions.keysAround`.
- Produces : `record LookupQuery(@Nullable String player, int radius /* -1 = aucun */, long sinceMillis, Set<ActionType> actions /* vide = toutes */)` ; `static Result parse(String args, long defaultSinceMillis, int maxRadius)` avec `record Result(@Nullable LookupQuery query, @Nullable String errorKey)` ; `StoreQuery toStoreQuery(@Nullable String dimId, @Nullable BlockPos center, long now)` (rayon → régions autour du centre + filtre de distance cubique ; joueur → filtre `actor` insensible à la casse).
- Syntaxe [à toi, tranché : celle de CoreProtect, connue des staffs] : jetons séparés par des espaces `u:<joueur>`, `r:<rayon>`, `t:<durée>`, `a:<action>[,<action>]` dans n'importe quel ordre ; au moins un de `u:`, `r:`, `a:` ; `t:` absent → `lookupDefaultTime` (3 jours) ; `r:` exige un exécutant positionné (pas la console) et est borné à `lookupMaxRadius` (100).

- [ ] **Step 1 : tests qui échouent**

```java
class LookupQueryTest {
    static final long J3 = 3 * 86_400_000L;
    @Test void complet() {
        var q = LookupQuery.parse("u:Steve r:10 t:2h a:container", J3, 100).query();
        assertEquals("Steve", q.player()); assertEquals(10, q.radius()); assertEquals(7_200_000L, q.sinceMillis());
        assertEquals(EnumSet.of(ActionType.CONTAINER_OPEN, ActionType.ITEM_TAKE, ActionType.ITEM_PUT), q.actions());
    }
    @Test void tempsParDefaut() { assertEquals(J3, LookupQuery.parse("u:Steve", J3, 100).query().sinceMillis()); }
    @Test void rayonBorne() { assertEquals("skyzer_beyond.actionlog.lookup.radius_too_large", LookupQuery.parse("r:500", J3, 100).errorKey()); }
    @Test void aucunFiltre() { assertEquals("skyzer_beyond.actionlog.lookup.need_filter", LookupQuery.parse("t:1d", J3, 100).errorKey()); }
    @Test void jetonInconnu() { assertEquals("skyzer_beyond.actionlog.lookup.bad_token", LookupQuery.parse("x:1", J3, 100).errorKey()); }
    @Test void actionInconnue() { assertEquals("skyzer_beyond.actionlog.lookup.bad_action", LookupQuery.parse("a:voler", J3, 100).errorKey()); }
    @Test void dureeInvalide() { assertEquals("skyzer_beyond.actionlog.lookup.bad_time", LookupQuery.parse("u:A t:0s", J3, 100).errorKey()); }
}
```

- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter. **Step 4 :** PASS.
- [ ] **Step 5 : commit** — `git commit -m "M12 : analyse des paramètres de /skz lookup (u:, r:, t:, a:)"`.

---

### Tâche 7 : Commandes `/skz inspect`, `/skz lookup`, `/skz actionlog` et affichage paginé

**Files:**
- Create: `actionlog/lookup/InspectMode.java`, `LookupCommands.java`, `ResultFormatter.java`, `LookupPages.java`
- Modify: `assets/skyzer_beyond/lang/en_us.json`, `fr_fr.json`
- Test: `gametest/actionlog/LookupGameTest.java`, `src/test/java/fr/eriniumgroup/skyzer/actionlog/lookup/ResultFormatterTest.java`

**Interfaces:**
- Consumes : `ActionLogService.query`, `LookupQuery`, `Formats.duration`, `Texts.tr`, `Perms.command("skz.inspect"|"skz.lookup"|"skz.actionlog", false)`, `core.command.SkzRoot.literal()` (M0a).
- Produces :
  - `/skz inspect` : bascule le mode clic du staff (`InspectMode`, ensemble d'UUID en mémoire, retiré à la déconnexion). En mode actif : `PlayerInteractEvent.LeftClickBlock` → événement annulé (rien n'est cassé) et historique **du bloc** à cette position (types `BLOCK_PLACE`, `BLOCK_BREAK`, `EXPLOSION`) ; `PlayerInteractEvent.RightClickBlock` → annulé ; si le bloc a une `BlockEntity` : historique **du conteneur** (`CONTAINER_OPEN`, `ITEM_TAKE`, `ITEM_PUT`) à cette position, sinon historique du bloc de la face visée (`pos.relative(face)`, pour voir qui a posé un bloc contre). Période : `retentionDays` entiers.
  - `/skz lookup <paramètres>` (argument `greedyString`) → `LookupQuery.parse` → `query` asynchrone → `server.execute(...)` pour stocker le résultat (`LookupPages`, par staff, en mémoire) et afficher la page 1 ; `/skz lookup page <n>`.
  - `/skz actionlog stats` : `avgMsPerTick`, `maxMsPerTick` (fenêtre de 1 200 ticks), enregistrements en file, écrits, octets écrits, taille sur disque (`store.sizeOnDisk()` calculée hors tick) ; `/skz actionlog purge` : purge immédiate (hors tick).
  - `ResultFormatter.line(ActionRecord r, long now) -> Component` : « il y a %s — %s a pris %s × %s (%s %s %s) » etc., une clé par type (`skyzer_beyond.actionlog.line.take`, `.put`, `.open`, `.place`, `.break`, `.explosion`, `.death`, `.command`) ; nom d'objet/bloc = `Component.translatable(descriptionId)` si l'id existe dans le registre, sinon l'id en texte ; pseudo et commande en `Component.literal` (données) ; en-tête « Page 1/4 — 37 résultats » avec boutons cliquables `◂` `▸` (`/skz lookup page n±1`).
- Racine `/skz` : jamais créée ici ; les sous-commandes `inspect`, `lookup`, `actionlog` sont ajoutées dans le `RegisterCommandsEvent` de ce système par `SkzRoot.literal().then(Commands.literal("inspect").requires(Perms.command("skz.inspect", false))…)` (contrat M0a).

- [ ] **Step 1 : tests qui échouent** — `ResultFormatterTest.prise` (ligne `ITEM_TAKE` → clé `skyzer_beyond.actionlog.line.take` avec arguments dans l'ordre temps, acteur, quantité 12, objet). GameTests : `inspectClicGaucheNeCassePas` (mode actif, `destroyBlock` → bloc toujours là, message reçu par `TestPlayers.systemMessages` contenant le pseudo du poseur) ; `inspectCoffre` (critère 32 : après le scénario `coffrePille`, clic droit du staff sur le coffre → messages contenant « Steve », « 12 » et la clé de l'objet fer, et une durée « il y a ») ; `lookupParJoueur` ; `rechercheLargeHorsTick` (10 000 enregistrements écrits, `/skz lookup a:break t:30d` : la commande rend la main dans le même tick sans résultat, le résultat arrive dans les 100 ticks suivants, plafonné à `maxResults`).
- [ ] **Step 2 :** FAIL. **Step 3 :** implémenter (+ clés FR/EN : en-tête, lignes, erreurs de la Tâche 6, mode activé/désactivé, stats). **Step 4 :** PASS ; `LangParityTest` PASS.
- [ ] **Step 5 : commit** — `git commit -m "M12 : /skz inspect (mode clic), /skz lookup paginé, /skz actionlog stats"`.

---

### Tâche 8 : Mesure de charge réelle (20 joueurs actifs) et taille sur disque

**Files:**
- Create: `gametest/actionlog/ActionLogLoadGameTest.java`
- Create (si absent) : gabarit `data/skyzer_beyond/structures/actionlog_arena.nbt` (dalle 48 × 48, 20 coffres de 27 cases pleins de pierre)

**Méthode [décidée ici] :** le coût du journal sur le tick est la somme du temps passé dans ses écouteurs plus `submit` (le seul travail fait sur le thread serveur ; l'écriture est sur un autre fil). On le mesure **réellement** : `ActionLogMetrics` chronomètre chaque écouteur par `System.nanoTime()` pendant une charge jouée par 20 vrais `ServerPlayer` (`TestPlayers`), via les vrais chemins de jeu qui déclenchent les événements Forge. Charge par joueur, choisie volontairement au-dessus d'un joueur actif ordinaire (hypothèse, à noter comme telle) : une pose et un cassage toutes les 10 ticks (4 actions de bloc par seconde), une ouverture de coffre avec 3 déplacements de piles et fermeture toutes les 100 ticks, une explosion de TNT de ~50 blocs toutes les 600 ticks dans un coin de l'arène ; durée 2 400 ticks (2 minutes de jeu). Le serveur de GameTests ne bride pas son tick (note BDC) : la mesure porte sur le temps CPU des écouteurs, pas sur le TPS.

- [ ] **Step 1 : écrire le GameTest** `vingtJoueursSousUneDemiMilliseconde` (`timeoutTicks = 3000`, lot `actionlog_load` à part, `@AfterBatch` de `TestPlayers` pour le nettoyage) : à la fin, `metrics.avgMsPerTick() < 0.5` ; journaliser au niveau `INFO` une ligne `ACTIONLOG_LOAD avg=<ms> max=<ms> events=<n> records=<n> bytes=<n> bytesPerRecord=<x>` (après `writer().flush()`, octets = `store.sizeOnDisk()` delta) ; vérifier aussi que le nombre d'enregistrements relus égale le nombre d'actions jouées (aucune perte).
- [ ] **Step 2 :** `runGameTestServer` (verrou, fin estimée annoncée, rappel programmé) → PASS ; copier la ligne `ACTIONLOG_LOAD` dans le rapport et dans `tasks/todo.md`, en la présentant comme mesure du GameTest de charge (pas comme mesure en production).
- [ ] **Step 3 :** si `avg ≥ 0,5 ms` : ne pas annoncer la fonction terminée ; profiler l'écouteur dominant (chronométrage par type exposé dans `stats`), optimiser (instantanés de conteneur par `ItemKey` compacts, pas d'allocation de `Component` dans le tick), remesurer.
- [ ] **Step 4 : commit** — `git commit -m "M12 : mesure de charge à 20 joueurs (GameTest) et taille par enregistrement"`.

---

### Tâche 9 : Vérification en jeu (critère 32) et mesure en serveur réel

- [ ] **Step 1 : verrou** selon `docs/LANCER.md` (`SKYZER_BEYOND — M12 runServer + 2 clients — <heure> — fin estimée <heure+40 min>`, rappel programmé).
- [ ] **Step 2 : `./gradlew runServer`** → `Done (…)!`, aucune erreur de `fr.eriniumgroup.skyzer`.
- [ ] **Step 3 : critère 32** : `runClient -Ppseudo=Dev` (OP) et `runClient2 -Ppseudo2=Dev2` ; Dev pose un coffre et y met 20 lingots de fer ; Dev2 l'ouvre, prend 12 lingots, ferme ; Dev tape `/skz inspect` puis clic droit sur le coffre → l'historique montre « Dev2 a pris 12 × Lingot de fer » avec « il y a … » ; clic gauche sur le coffre → historique de pose, le coffre n'est pas cassé. Preuve : capture du chat. `/skz lookup u:Dev2 t:1h a:container` → mêmes lignes.
- [ ] **Step 4 :** arrêt brutal (fermer la fenêtre du serveur, pas `stop`) juste après une prise, redémarrage → les lignes écrites avant le dernier lot (2 s) sont lisibles, aucune exception à la lecture (segment tronqué toléré).
- [ ] **Step 5 : mesure en jeu** : 10 minutes de jeu à deux joueurs, puis `/skz actionlog stats` et `/forge tps` ; relever `avg`, `max`, taille sur disque. Chiffres notés comme mesurés à 2 joueurs ; l'objectif à 20 joueurs est porté par la Tâche 8.
- [ ] **Step 6 :** libérer le verrou, prévenir la session suivante.

### Tâche 10 : Suivi, leçons, commit

- [ ] **Step 1 :** `tasks/todo.md` : cocher M12 avec les chiffres mesurés (Tâches 8 et 9) et la taille par enregistrement.
- [ ] **Step 2 :** `tasks/lessons.md` si piège ; forme générale dans `D:\BDC` (ex. « PlayerContainerEvent.Close est déclenché à la déconnexion par Player.remove » si constaté en jeu) après recherche de doublon, `python D:\BDC\outils\verifier.py`.
- [ ] **Step 3 :** `git status`, `git diff`, commit des seuls fichiers modifiés (`git commit -m "M12 : suivi, mesures et leçons"`) ; puis `git push origin master`.

---

## Écarts au contrat (ARCHITECTURE.md)

1. `core.journal.AsyncJournal` (lignes texte) n'est pas utilisé : ARCHITECTURE §3.7 prévoit que M12 « a son propre format indexé » ; `ActionLogWriter` en reprend les principes (file non bloquante, fil dédié, ajout seul).
2. `SaveOnStop` (M0a) vide et ferme les `AsyncJournal` mais ne connaît pas l'écrivain de M12 : M12 vide le sien sur `ServerStoppingEvent` (Tâche 4) ; `close` idempotent.
3. Consomme `core.text.Durations` (M3) et `gametest.TestPlayers` (M0a, `leave` ajouté par M3).

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Bloc posé (§6.3) | 5 |
| Bloc cassé (§6.3) | 5 |
| Conteneur ouvert (§6.3) | 5 |
| Objets pris / déposés dans un conteneur (§6.3) | 5 |
| Explosion (cause) (§6.3) | 5 |
| Mort d'un joueur (tueur) (§6.3) | 5 |
| Commande staff exécutée (§6.3) | 5 |
| Écriture asynchrone par lots (§6.3, §17) | 3 |
| Fichiers par dimension et par jour (§6.3) | 2 |
| Index par région (§6.3) | 1, 2 |
| Aucune écriture disque dans le tick (§6.3) | 3 (test `submitNEcritPasDansLAppelant`), 4 (recherche et purge hors tick) |
| Purge configurable, défaut 30 jours (§6.3) | 2, 4 |
| Taille et coût mesurés, < 0,5 ms/tick avec 20 joueurs, mesuré (§6.3, §17) | 3, 8, 9 |
| `/skz inspect` (mode clic) (§6.2) | 7 |
| `/skz lookup <joueur\|rayon\|durée\|action>` (§6.2) | 6, 7 |
| Consultation seule, pas de rollback (§3.2) | aucune commande d'annulation (choix de conception, toutes tâches) |
| Données dans `<monde>/skyzer_beyond/` (§15) | 4 |
| Interrupteur `enabled` (§15) | 4 |
| Textes FR/EN (§2) | 7 |
| GUI paginées, aucune liste complète d'un coup (§17) | 7 |
| **Critère 32** : `/skz inspect` sur un coffre pillé montre qui a pris quoi et quand | 5, 7, 9 |
| Critère 36 (`runServer` sans erreur) | 9 |
| Commit puis `git push origin master` après chaque tâche vérifiée (dépôt public) | Global Constraints, 10 |
