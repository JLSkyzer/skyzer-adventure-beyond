# M0a — Socle serveur : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Poser tous les services communs côté serveur que les autres plans consomment (config, registres, réseau, persistance, permissions, texte, journaux asynchrones, propriété des blocs protégés, cœur du courrier, progression partagée) et la base de GameTests.

**Architecture:** Un paquet par service sous `fr.eriniumgroup.skyzer.core.*`, plus `protection` (blocs protégés) et `mail` (cœur du Relais postal), exactement selon `docs/ARCHITECTURE.md` §3.1-§3.10. Tout est décidé côté serveur ; les paquets client sont des intentions passées par `Guard`. Logique pure testée en JUnit (`src/test/java`), logique serveur en GameTests (`src/main/java/.../gametest/`).

**Tech Stack:** Minecraft 1.20.1, Forge 47.4.20 (mappings `official`), Java 17, ForgeGradle 6, DataFixerUpper (`Codec`, `JsonOps`), Gson, Erinium Rank Renewed 1.0.1 (`fr.eriniumgroup.api`), JUnit 5.10.2.

**Spec:** `CAHIER_DES_CHARGES.md` §2, §5.5, §9.5 (cœur), §9.6 (base), §15, §16, §17 (règles générales) ; contrat `docs/ARCHITECTURE.md` §1-§3.10, §5.

**Dépendances :** aucune (premier plan). Produit les contrats §3.1-§3.10 consommés par tous les autres plans ; M0b s'exécute juste après.

**Critères §18 :** 36 (base : `runServer`, `-PsansOptionnels`, pack complet). Aucun autre critère n'appartient au socle ; les règles §5.5 et §16 qu'il pose sont prouvées par les GameTests de ce plan et rejouées par chaque plan.

## Global Constraints

- Forge **47.4.20**, Minecraft **1.20.1**, Java **17**, mappings `official` ; aucune signature 1.21 / NeoForge (§16).
- `mod_id` `skyzer_beyond`, paquet `fr.eriniumgroup.skyzer`, identifiants de code en anglais, commentaires / Javadoc / commits en français (ARCHITECTURE §1).
- Argent : `long` de centimes, jamais `double`/`float` (§5.1).
- Aucune classe `net.minecraft.client.*` hors `fr.eriniumgroup.skyzer.client.*` (`IsolationTest`, §16).
- Tout paquet client est une intention validée côté serveur (`Guard`) : distance, permission, propriétaire, quantités positives, bornes (§16).
- Objets en transit **uniquement** dans une `SavedData` ; opération argent + objets dans un seul appel sur le fil serveur (§5.5).
- Écriture de fichiers : temporaire dans le même dossier puis renommage atomique (§16) ; un JSON invalide est signalé et **jamais** réécrit ni supprimé (§15).
- Aucune écriture disque dans le tick (§6.3, §17) : journaux par `AsyncJournal`.
- Tout texte visible : clé dans `en_us.json` **et** `fr_fr.json` (§2).
- Faux joueurs (Create, Mekanism…) refusés **avant** toute comparaison d'UUID (note BDC « Le faux joueur du déployeur de Create rend l'UUID du joueur qui a posé le déployeur »).
- Tout lancement de Minecraft (y compris `runGameTestServer`) suit `docs/LANCER.md` (verrou, heure de fin, rappel).
- Commits en français, seulement les fichiers modifiés (`git status` avant). Le dépôt a un remote public (`origin`, `https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : **commit puis `git push origin master` après chaque tâche vérifiée** ; jamais de secret, de jar ni d'asset extrait d'un autre mod.

## Review Focus

1. **Fichier JSON tronqué ou à moitié écrit** (coupure pendant une édition à la main) : `JsonFiles.read` le signale et le laisse intact octet pour octet — test `fichierInvalideJamaisReecrit` (Tâche 2).
2. **Faux joueur portant l'UUID du propriétaire** (déployeur Create) qui démonte une Borne : refusé — GameTest `fauxJoueurDuProprietaireRefuse` (Tâche 9).
3. **Paquet de démontage forgé à distance** (client modifié, bloc à 50 blocs ou dans un chunk non chargé) : refusé sans charger le chunk — GameTest `demontageHorsDePorteeRefuse` (Tâche 9) et `Guard.near` testé sur chunk non chargé (Tâche 7).
4. **Arrêt du serveur pendant que le journal a des lignes en file** : rien n'est perdu, le fichier est fermé après la dernière sauvegarde du monde — test `closeEcritToutCeQuiAttend` (Tâche 3) + `SaveOnStop` ferme à `ServerStoppedEvent` (Tâche 6).
5. **Courrier avec objets enchantés / NBT lourd relu après redémarrage** : aller-retour NBT exact — GameTest `courrierAllerRetourNbt` (Tâche 10).
6. **Coupure de courant pendant l'écriture d'une `SavedData`, ou fichier `.dat` abîmé** : jamais de fichier à moitié écrit (temporaire + renommage), un fichier illisible est mis de côté et jamais écrasé — tests `aucunTemporaireApresEcriture` et `fichierIllisibleMisDeCote` (Tâche 6).

## Écarts au contrat (ARCHITECTURE.md non modifié, à reporter)

| # | Écart / ajout | Raison |
|---|---|---|
| E1 | `SaveOnStop` **ne force pas** l'écriture des `SavedData` : à `ServerStoppingEvent` il appelle `setDirty()` sur celles du mod (la sauvegarde finale du jeu, qui suit l'événement, les écrit avec les joueurs et les chunks) et vide les journaux (`flush`) ; il les **ferme** à `ServerStoppedEvent`. | Note BDC « écrire une SavedData… sans les playerdata… les double après un arrêt brutal » (toute écriture forcée partielle mélange deux instants) et note BDC « ServerStoppingEvent précède la dernière sauvegarde du monde ». Le but du contrat (rien de perdu à l'arrêt) est tenu. |
| E2 | Section `core` du TOML serveur **sans** `enabled` (le socle ne se désactive pas). | Un interrupteur sans effet tromperait Killian. Chaque système garde son `enabled`. |
| E3 | `SkyzerClientConfig` est créée ici mais **enregistrée par M0b**, qui y ajoute la première section (`web`). | Pas de fichier client vide ni de spécification vide enregistrée. |
| E4 | Ajouts : `DataDir.installDefaults()` (copie au démarrage, sans jamais écraser, des fichiers d'exemple listés dans `src/main/resources/defaults/skyzer_beyond/index.txt`). Chaque plan dépose ses exemples dans `defaults/skyzer_beyond/<système>/` et les ajoute à `index.txt`. | §0.2 bis « config vides ou d'exemple » : un monde solo ou un serveur neuf a des fichiers d'exemple sans le launcher. |
| E5 | Ajouts : `Guard.near(ServerPlayer, ResourceKey<Level>, BlockPos, double)` (surcharge avec dimension) ; `PacketRegistrar.send(ServerPlayer, Object)` et `PacketRegistrar.sendToServer(Object)`. | Le contrat ne donne pas d'envoi ; « même dimension » demande la dimension de la cible. |
| E6 | Ajout : `core.command.SkzRoot.literal()` → `Commands.literal("skz")` **sans** `requires`. Chaque plan enregistre `SkzRoot.literal().then(...)` dans son propre `RegisterCommandsEvent` (Brigadier fusionne les nœuds littéraux de même nom) ; chaque sous-commande porte `.requires(Perms.command("skz.<sous-commande>", <défaut>))`. Nouveau paquet `core.command`. | Le contrat ne dit pas qui possède `/skz`, utilisé par M0b, M4, M8, M12, M12bis… |
| E7 | Ajouts : `MailService.markRead(UUID owner, UUID mailId)` ; notification « N courriers » à la connexion faite ici (cœur). | `unread` exige un état lu ; §9.5 « notification à la connexion » ne dépend ni du bloc ni de l'écran. |
| E8 | Ajouts : `core.progress.ReputationTiers` (`set`, `thresholds`, `tierOf`) et `core.progress.ReputationChangedEvent`. | Le contrat dit « paliers configurables, M8 les remplit » et nomme l'événement sans le définir. |
| E9 | Ajouts : `ProtectedBlock.staffOnly()`, `ProtectedBlock.canDismantle(ServerPlayer, OwnedBlockEntity)`, `ProtectedBlock.dismantleDrop(...)`, `ProtectedBlock.onDismantle(...)`. | Comptoir et blocs du spawn « staff seulement » (§7.1, §14 quater) ; contenu d'un bloc démonté décidé par chaque système. |
| E10 | Gabarit de GameTest `data/skyzer_beyond/structures/empty3x3x3.nbt` (NBT vanilla, pas `.schem`). | C'est une **fixture de test** exigée par le cadre GameTest de Minecraft, pas une structure du monde (§14 quater ne vise que les structures du mod). |
| E11 | Bloc de développement `skyzer_beyond:test_protected` (+ objet, + entité de bloc) enregistré **seulement si `!FMLEnvironment.production`**. | Seul moyen de tester `ProtectedBlock` avant M2 ; absent du jar livré. |
| E12 | **[validé par Killian le 2026-12-09]** Les `SavedData` du mod sont stockées **sous `<monde>/skyzer_beyond/<name>.dat`** par un stockage maison (`SkyzerDataFiles` : NBT compressé, temporaire dans le même dossier puis renommage atomique), écrites sur `LevelEvent.Save` de l'Overworld, et **non** dans le `DimensionDataStorage` (`<monde>/data/skyzer_beyond_<name>.dat`). Signature de `SkyzerData.get` inchangée. **Reporté dans ARCHITECTURE §3.4.** | §15 « données du monde : `<monde>/skyzer_beyond/` » ; §16 « écriture atomique (temporaire puis renommage) », que `DimensionDataStorage` ne fait pas en 1.20.1. Aucun plan consommateur ne change de code ; un plan qui cite « `SavedData` `skyzer_beyond_<name>` » désigne désormais le fichier `<monde>/skyzer_beyond/<name>.dat`. Modifiable par Killian (choix de l'agent). |

## Fichiers

```
src/main/java/fr/eriniumgroup/skyzer/
  SkyzerBeyond.java                          (modifié : branche CoreSetup, ProtectionSetup, MailSetup)
  core/CoreSetup.java
  core/config/{SkyzerServerConfig,SkyzerClientConfig,CoreConfig,DataDir}.java
  core/registry/ModRegistries.java
  core/network/{SkyzerNetwork,PacketRegistrar,Guard}.java
  core/persistence/{AtomicFiles,JsonFiles,WorldPaths,SkyzerData,SkyzerDataFiles,SaveOnStop}.java
  core/permission/{Perms,SkyzerPermissions}.java
  core/command/{SkzRoot,package-info}.java
  core/text/{Texts,Formats}.java
  core/journal/AsyncJournal.java
  core/progress/{package-info,SkyzerOrder,ReputationService,ReputationTiers,ReputationMath,ReputationChangedEvent,ActProvider}.java
  protection/{ProtectionSetup,ProtectionContent,ProtectionEvents,OwnedBlockEntity,ProtectedBlock,Ownership,DismantlePacket}.java
  protection/dev/{TestProtectedBlock,TestProtectedBlockEntity}.java
  mail/{MailSetup,MailEvents,Mail,MailKind,MailService}.java
  client/protection/DismantleClient.java
  gametest/{package-info,TestPlayers,ProbeData,PersistenceGameTests,PermissionGameTests,GuardGameTests,ProtectionGameTests,MailGameTests,ProgressGameTests}.java
src/main/resources/
  assets/skyzer_beyond/lang/{en_us,fr_fr}.json                (clés ajoutées)
  assets/skyzer_beyond/blockstates/test_protected.json
  assets/skyzer_beyond/models/item/test_protected.json
  data/skyzer_beyond/structures/empty3x3x3.nbt                (généré, Tâche 6)
  defaults/skyzer_beyond/{index.txt,LISEZMOI.txt}
src/test/java/fr/eriniumgroup/skyzer/
  core/config/DataDirTest.java
  core/persistence/{AtomicFilesTest,JsonFilesTest,SkyzerDataFilesTest}.java
  core/journal/AsyncJournalTest.java
  core/text/{FormatsTest,TextsTest,LangParityTest}.java
  core/network/GuardTest.java
  core/progress/{ReputationTiersTest,ReputationMathTest,ActProviderTest}.java
outils/gametest/gabarit_vide.py
build.gradle                                                (propriété skyzer.mainResources pour les tests)
tasks/todo.md
```

---

### Tâche 1 : Configuration, dossier de données, branchement

**Files:**
- Create: `core/CoreSetup.java`, `core/config/SkyzerServerConfig.java`, `core/config/SkyzerClientConfig.java`, `core/config/CoreConfig.java`, `core/config/DataDir.java`, `src/main/resources/defaults/skyzer_beyond/index.txt`, `.../LISEZMOI.txt`
- Modify: `SkyzerBeyond.java`, `build.gradle` (bloc `tasks.named('test')`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/core/config/DataDirTest.java`

**Interfaces:**
- Produces :
  - `SkyzerServerConfig.SPEC` (`ForgeConfigSpec`, type SERVER) : bloc statique `Builder b = new Builder(); CoreConfig.define(b); SPEC = b.build();` — chaque plan ajoute **une ligne** `XxxConfig.define(b);` à la suite.
  - `CoreConfig.define(ForgeConfigSpec.Builder b)` ; `CoreConfig.JOURNAL_FLUSH_MILLIS` (`IntValue`, défaut 1000, bornes 100..60000), section `core` (écart E2).
  - `SkyzerClientConfig.SPEC` : même schéma, type CLIENT ; **non enregistrée ici** (écart E3).
  - `DataDir.root()` → `Path` (`FMLPaths.CONFIGDIR.get().resolve("skyzer_beyond")`), `DataDir.of(String system)` → `Path` créé à la demande ; `system` doit valoir `[a-z0-9_]{1,32}` sinon `IllegalArgumentException`.
  - `DataDir.installDefaults()` (écart E4) et, testable, `static int copyMissing(Path root, List<String> entries, Function<String, InputStream> opener) throws IOException` (package-private) : copie chaque entrée absente de `root`, n'écrase jamais, refuse (ignore + log) une entrée vide, absolue, contenant `..`, `\` ou `:` ; rend le nombre de fichiers copiés.
  - `CoreSetup.init(IEventBus modBus)` : `ModRegistries.register(modBus)` (Tâche 8), `ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SkyzerServerConfig.SPEC)`, écoute `FMLCommonSetupEvent` → `SkyzerPermissions.init()` (Tâche 7) puis `DataDir.installDefaults()`.
  - `SkyzerBeyond()` appelle dans l'ordre `CoreSetup.init(modBus)`, `ProtectionSetup.init(modBus)`, `MailSetup.init(modBus)` ; chaque plan ajoute son `XxxSetup.init(modBus)` à la suite.

- [ ] **Étape 1 : écrire `DataDirTest`**

```java
@Test void copieLesFichiersAbsents(@TempDir Path root)        // entries ["LISEZMOI.txt","shop/a.json"] -> 2 copiés, contenus égaux à l'opener
@Test void nEcraseJamaisUnFichierExistant(@TempDir Path root) // "shop/a.json" pré-écrit "MAIN" -> rend 0 et le contenu reste "MAIN"
@Test void refuseLesCheminsQuiSortent(@TempDir Path root)    // ["../x.txt","/abs.txt","a\\b.txt","c:x.txt",""] -> 0 copié, aucun fichier hors de root
@Test void ofRefuseUnNomInvalide()                           // DataDir.of("Shop") et DataDir.of("../x") -> IllegalArgumentException (validation avant FMLPaths)
```
`build.gradle`, dans `tasks.named('test', Test)` : ajouter `systemProperty 'skyzer.mainResources', file('src/main/resources').absolutePath` (sert aussi à `LangParityTest`, Tâche 4).

- [ ] **Étape 2 :** `./gradlew test --tests 'fr.eriniumgroup.skyzer.core.config.DataDirTest'` → ÉCHEC (classe absente).
- [ ] **Étape 3 : implémenter** les classes ci-dessus. `index.txt` : une entrée par ligne, lignes vides et `#…` ignorées ; contenu initial `LISEZMOI.txt`. `LISEZMOI.txt` (texte FR puis EN) : rôle du dossier, « fichiers d'exemple copiés une fois, jamais écrasés ; supprimer un fichier le fait recopier au prochain démarrage ; les données de chaque système sont décrites dans leur plan ». `installDefaults` lit les ressources par `SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/" + entrée)`.
- [ ] **Étape 4 :** relancer le test → SUCCÈS ; `./gradlew build` → vert (`IsolationTest` compris).
- [ ] **Étape 5 : commit** `git add` des fichiers de la tâche ; message `Socle : configuration serveur, dossier de données et fichiers d'exemple`.

### Tâche 2 : Écriture atomique et JSON tolérant

**Files:**
- Create: `core/persistence/AtomicFiles.java`, `core/persistence/JsonFiles.java`
- Test: `src/test/java/.../core/persistence/AtomicFilesTest.java`, `JsonFilesTest.java`

**Interfaces:**
- Produces :
  - `AtomicFiles.write(Path file, String content) throws IOException` (UTF-8) et `AtomicFiles.writeBytes(Path file, byte[] content) throws IOException` : crée le dossier parent, écrit un temporaire `Files.createTempFile(dossier, "." + nom + ".", ".tmp")`, `FileChannel.force(true)`, `Files.move(tmp, file, ATOMIC_MOVE, REPLACE_EXISTING)` avec repli `REPLACE_EXISTING` seul sur `AtomicMoveNotSupportedException` ; supprime le temporaire en cas d'échec.
  - `JsonFiles.read(Path file, Codec<T> codec)` → `Optional<T>` : absent → vide sans log ; JSON invalide, BOM UTF-8 retiré avant lecture, ou décodage du codec en erreur → `SkyzerBeyond.LOGGER.error("[skyzer_beyond] JSON invalide ignoré, fichier conservé : {} ({})", file, cause)`, vide, **aucune** écriture ni suppression.
  - `JsonFiles.write(Path file, Codec<T> codec, T value) throws IOException` : `codec.encodeStart(JsonOps.INSTANCE, value)` (erreur → `IOException`), Gson `setPrettyPrinting().disableHtmlEscaping()`, puis `AtomicFiles.write`.

- [ ] **Étape 1 : écrire les tests**

```java
// AtomicFilesTest
@Test void ecritPuisRelit(@TempDir Path d)                 // "Éclats ⟡ 1 234,50" relu identique (UTF-8)
@Test void remplaceUnFichierExistant(@TempDir Path d)
@Test void neLaisseAucunTemporaire(@TempDir Path d)        // après 20 écritures : Files.list(d) == [cible]
@Test void creeLeDossierParent(@TempDir Path d)            // d/a/b/c.json
// JsonFilesTest (codec de test : RecordCodecBuilder d'un record Sample(String name, int count))
@Test void absentDonneVide(@TempDir Path d)
@Test void allerRetour(@TempDir Path d)                    // Sample("fer", 64)
@Test void fichierInvalideJamaisReecrit(@TempDir Path d)   // contenu "{ \"name\": \"fer\", " : vide, octets et lastModifiedTime inchangés
@Test void codecEnErreurJamaisReecrit(@TempDir Path d)     // {"name": 5} : vide, octets inchangés
@Test void accepteUnBomUtf8(@TempDir Path d)               // EF BB BF + {"name":"or","count":1} -> Sample("or",1)
```
- [ ] **Étape 2 :** `./gradlew test --tests '*AtomicFilesTest' --tests '*JsonFilesTest'` → ÉCHEC.
- [ ] **Étape 3 :** implémenter.
- [ ] **Étape 4 :** relancer → SUCCÈS.
- [ ] **Étape 5 : commit** `Socle : écriture atomique et lecture JSON qui n'écrase jamais un fichier invalide`.

### Tâche 3 : Journal asynchrone

**Files:**
- Create: `core/journal/AsyncJournal.java`
- Test: `src/test/java/.../core/journal/AsyncJournalTest.java`

**Interfaces:**
- Produces :
  - `public AsyncJournal(Path dir, String prefix)` ; constructeur package-private `AsyncJournal(Path dir, String prefix, Clock clock, long flushMillis)` (le public prend `Clock.systemDefaultZone()` et `CoreConfig.JOURNAL_FLUSH_MILLIS.get()` si la config est chargée, sinon 1000).
  - `void append(String line)` : non bloquant (file `LinkedBlockingQueue`), date du fichier = date de l'appel (horloge), `\r` et `\n` de la ligne remplacés par une espace.
  - Fil démon `skyzer-journal-<prefix>` : écrit par lots toutes les `flushMillis` ou dès 1024 lignes en attente, dans `<dir>/<prefix>-AAAA-MM-JJ.log` (`CREATE`, `APPEND`, UTF-8), une ligne par entrée.
  - `void flush()` : bloque jusqu'à ce que tout ce qui était en file à l'appel soit écrit. `void close()` : `flush` puis arrêt du fil ; idempotent ; un `append` après `close` est ignoré avec un seul avertissement au log.
  - `static void flushAll()` et `static void closeAll()` : tous les journaux ouverts (registre statique), appelés par `SaveOnStop` (Tâche 6, écart E1).

- [ ] **Étape 1 : écrire les tests** (horloge de test mutable `MutableClock extends Clock`)

```java
@Test void lesLignesSontEcritesDansLOrdre(@TempDir Path d)       // 3 lignes, flush -> fichier "tx-2026-12-09.log" = "a\nb\nc\n"
@Test void unChangementDeJourOuvreUnNouveauFichier(@TempDir Path d) // 23:59 "x", 00:01 "y" -> deux fichiers d'une ligne
@Test void unSautDeLigneNeCreePasDeLigne(@TempDir Path d)        // "a\nb\rc" -> une ligne "a b c"
@Test void closeEcritToutCeQuiAttend(@TempDir Path d)            // 10 000 lignes puis close -> 10 000 lignes relues
@Test void appendApresCloseEstIgnore(@TempDir Path d)            // pas d'exception, fichier inchangé
@Test void appendNeBloquePas(@TempDir Path d)                    // 100 000 append < 2 000 ms ; durée imprimée (System.out) pour le rapport §17
```
- [ ] **Étape 2 :** `./gradlew test --tests '*AsyncJournalTest'` → ÉCHEC.
- [ ] **Étape 3 :** implémenter.
- [ ] **Étape 4 :** relancer → SUCCÈS ; noter la durée imprimée par `appendNeBloquePas` pour la Tâche 13.
- [ ] **Étape 5 : commit** `Socle : journal asynchrone par lots, un fichier par jour`.

### Tâche 4 : Texte, formats, parité des langues

**Files:**
- Create: `core/text/Texts.java`, `core/text/Formats.java`
- Modify: `assets/skyzer_beyond/lang/en_us.json`, `fr_fr.json`
- Test: `src/test/java/.../core/text/{TextsTest,FormatsTest,LangParityTest}.java`

**Interfaces:**
- Produces :
  - `Texts.tr(String key, Object... args)` → `MutableComponent` = `Component.translatable("skyzer_beyond." + key, args)`.
  - `Formats.duration(long millis)` → `MutableComponent` : au plus deux unités, la seconde omise si nulle, troncature : ≥ 1 j → jours (+ heures) ; ≥ 1 h → heures (+ minutes) ; ≥ 1 min → minutes (+ secondes) ; sinon secondes ; négatif → 0 s. Clés `format.duration.days` (`%s j` / `%s d`), `.hours` (`%s h`), `.minutes` (`%s min`), `.seconds` (`%s s`), `.pair` (`%s %s`).
  - `Formats.approxPos(BlockPos p, int grid)` → `BlockPos`, chaque coordonnée (x, y et z) = `Math.floorDiv(c + grid / 2, grid) * grid` ; `grid <= 0` → `IllegalArgumentException`.

- [ ] **Étape 1 : écrire les tests**

```java
// TextsTest
@Test void prefixeLaCle()   // ((TranslatableContents) Texts.tr("mail.unread", 3).getContents()).getKey() == "skyzer_beyond.mail.unread", args == [3]
// FormatsTest (lire clé et arguments par TranslatableContents)
@Test void zero()                 // duration(0) -> seconds(0) ; duration(-5) -> seconds(0)
@Test void secondes()             // 59_999 -> seconds(59)
@Test void minutesEtSecondes()    // 61_000 -> pair(minutes(1), seconds(1))
@Test void heureRonde()           // 3_600_000 -> hours(1) seul
@Test void joursEtHeures()        // 90_061_000 -> pair(days(1), hours(1))
@Test void positionApprochee()    // approxPos((1000,64,-1000),16) == (1008,64,-992) ; ((7,0,8),16) == (0,0,16)
@Test void grilleInvalide()       // approxPos(ORIGIN, 0) -> IllegalArgumentException
// LangParityTest (lit System.getProperty("skyzer.mainResources") + "/assets/skyzer_beyond/lang/")
@Test void memesClesDansLesDeuxLangues()
@Test void aucuneValeurVide()
@Test void memesMarqueursDeFormat()   // même nombre de %s / %n$s pour chaque clé
```
- [ ] **Étape 2 :** lancer les trois tests → ÉCHEC.
- [ ] **Étape 3 :** implémenter ; ajouter les clés `skyzer_beyond.format.duration.*` dans les deux langues (fr : `%s j`, `%s h`, `%s min`, `%s s` ; en : `%s d`, `%s h`, `%s min`, `%s s`).
- [ ] **Étape 4 :** relancer → SUCCÈS.
- [ ] **Étape 5 : commit** `Socle : textes traduits, durées, positions approchées, parité des langues`.

### Tâche 5 : Réseau et garde des intentions

**Files:**
- Create: `core/network/SkyzerNetwork.java`, `core/network/PacketRegistrar.java`, `core/network/Guard.java`
- Test: `src/test/java/.../core/network/GuardTest.java`

**Interfaces:**
- Produces :
  - `SkyzerNetwork.channel(String system, String protocolVersion)` → `SimpleChannel` = `NetworkRegistry.newSimpleChannel(SkyzerBeyond.id(system), () -> v, v::equals, v::equals)` (signature lue par javap) ; un même `system` deux fois → `IllegalStateException`.
  - `new PacketRegistrar(SimpleChannel channel)` ; index interne croissant à partir de 0.
  - `<M> void toServer(Class<M> type, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec, BiConsumer<M, ServerPlayer> handler)` : `messageBuilder(type, i, NetworkDirection.PLAY_TO_SERVER).encoder(enc).decoder(dec).consumerMainThread(...)`. Le gestionnaire n'est appelé que si `ctx.getSender() != null && Guard.realPlayer(sender)` ; une `RuntimeException` du gestionnaire est journalisée (`[skyzer_beyond] paquet {type} de {joueur} refusé`) sans exclure le joueur ; `setPacketHandled(true)` toujours.
  - `<M> void toClient(Class<M> type, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec, Consumer<M> handler)` : `PLAY_TO_CLIENT`, `ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> handler.accept(msg)))`. Le `handler` passé par un système commun est un lambda qui appelle une méthode statique d'une classe `client.*` (jamais une classe `net.minecraft.client` dans le paquet commun).
  - `void send(ServerPlayer p, Object msg)` (`PacketDistributor.PLAYER.with(() -> p)`), `void sendToServer(Object msg)` (écart E5).
  - `Guard` : `near(ServerPlayer p, BlockPos pos, double maxDist)` (dimension du joueur) et `near(ServerPlayer p, ResourceKey<Level> dim, BlockPos pos, double maxDist)` : vrai si `!p.isRemoved()`, même dimension, `p.serverLevel().hasChunkAt(pos)` (sans charger), `p.position().distanceToSqr(Vec3.atCenterOf(pos)) <= maxDist * maxDist`. Usage courant : 8.0.
  - `positive(long v)` (`v > 0`), `between(long v, long min, long max)` (inclusif), `shortString(String s, int max)` (non nul, 1..`max` caractères, aucun `Character.isISOControl`), `realPlayer(Player p)` : `p instanceof ServerPlayer sp && !(p instanceof FakePlayer) && sp.connection != null && sp.server.getPlayerList().getPlayer(sp.getUUID()) == sp`.
- Montants et quantités jamais dans une `DataSlot` (Javadoc de `PacketRegistrar`, ARCHITECTURE §3.3).

- [ ] **Étape 1 : écrire `GuardTest`** (parties pures)

```java
@Test void positif()        // positive(1) vrai ; positive(0), positive(-1) faux
@Test void bornesIncluses() // between(5,5,10), between(10,5,10) vrais ; between(4,5,10), between(11,5,10), between(Long.MIN_VALUE,0,1) faux
@Test void texteCourt()     // shortString("Steve",16) vrai ; null, "", 17 caractères, "a\nb", "a\u0000" faux ; "Éclat ⟡" (7) vrai
```
`near` et `realPlayer` sont testés en GameTest (Tâche 7).
- [ ] **Étape 2 :** `./gradlew test --tests '*GuardTest'` → ÉCHEC.
- [ ] **Étape 3 :** implémenter.
- [ ] **Étape 4 :** relancer → SUCCÈS ; `./gradlew build` vert.
- [ ] **Étape 5 : commit** `Socle : canaux réseau par système et garde des intentions`.

### Tâche 6 : Persistance du monde et base des GameTests

**Files:**
- Create: `core/persistence/WorldPaths.java`, `SkyzerData.java`, `SkyzerDataFiles.java`, `SaveOnStop.java` ; `gametest/package-info.java`, `gametest/TestPlayers.java`, `gametest/ProbeData.java`, `gametest/PersistenceGameTests.java` ; `outils/gametest/gabarit_vide.py` ; `src/main/resources/data/skyzer_beyond/structures/empty3x3x3.nbt`
- Test: `src/test/java/.../core/persistence/SkyzerDataFilesTest.java` ; GameTests de `PersistenceGameTests`

**Interfaces:**
- Produces :
  - `WorldPaths.root(MinecraftServer server)` → `server.getWorldPath(LevelResource.ROOT).resolve("skyzer_beyond")` créé ; `WorldPaths.of(MinecraftServer server, String system)` (même validation de nom que `DataDir`).
  - `SkyzerData.get(MinecraftServer server, String name, Function<CompoundTag, T> load, Supplier<T> create)` avec `T extends SavedData` (signature du contrat, inchangée) → une instance par `name` (`[a-z0-9_]{1,48}`, sinon `IllegalArgumentException`), gardée dans un registre statique (vidé à `ServerStoppedEvent`). **Stockage maison sous `<monde>/skyzer_beyond/<name>.dat`** (écart E12, [proposé]) : au premier appel, `SkyzerDataFiles.read(WorldPaths.root(server).resolve(name + ".dat"))` présent → `load.apply(racine.getCompound("data"))`, sinon `create.get()`. Appel hors du fil serveur → `IllegalStateException`. Rien n'est écrit dans `<monde>/data/`.
  - `SkyzerDataFiles` (package-private, logique testable en JUnit) : racine NBT `{DataVersion: SharedConstants.getCurrentVersion().getDataVersion().getVersion(), data: <save>}` ; `static Optional<CompoundTag> read(Path file)` : absent → vide sans log ; illisible (`NbtIo.readCompressed` lève, ou racine sans compound `data`) → le fichier est **renommé** `<name>.dat.illisible-<epochMillis>` dans le même dossier (jamais supprimé ni écrasé), `LOGGER.error("[skyzer_beyond] données illisibles mises de côté : {} ({})", file, cause)`, vide ; `static void write(Path file, CompoundTag root) throws IOException` : `NbtIo.writeCompressed(root, ByteArrayOutputStream)` puis `AtomicFiles.writeBytes(file, octets)` (temporaire dans le même dossier, `fsync`, renommage atomique, §16).
  - `SkyzerData.saveAll(MinecraftServer server)` : pour chaque `SavedData` du registre telle que `isDirty()` : racine construite sur le fil serveur (`data.save(new CompoundTag())`), `SkyzerDataFiles.write`, puis `setDirty(false)` ; une `IOException` est journalisée en `ERROR` et laisse la donnée sale (réessai à la sauvegarde suivante) sans interrompre les autres.
  - `SaveOnStop` (`@Mod.EventBusSubscriber`) : `LevelEvent.Save` dont le niveau est l'Overworld côté serveur (`e.getLevel() instanceof ServerLevel l && l.dimension() == Level.OVERWORLD`) → `SkyzerData.saveAll(l.getServer())` : même instant que la sauvegarde du jeu (autosauvegarde, `/save-all`, arrêt), donc cohérent avec les playerdata, et jamais dans le tick ; `ServerStoppingEvent` → `setDirty()` sur chaque `SavedData` du registre puis `AsyncJournal.flushAll()` ; `ServerStoppedEvent` → `AsyncJournal.closeAll()`, vidage du registre (écart E1). **Vérifier en lisant `ServerLevel.save` (sources Forge 47.4.20 décompilées par ForgeGradle)** que `LevelEvent.Save` y est posté, y compris pour la sauvegarde finale de `MinecraftServer.stopServer`, et pas sous `/save-off` ; citer la ligne lue dans le rapport. S'il ne l'est pas à l'arrêt : `ServerStoppedEvent` appelle aussi `saveAll` **avant** de vider le registre (plus aucun tick à ce moment, état cohérent).
  - GameTests : toute classe de test porte `@GameTestHolder(SkyzerBeyond.MOD_ID)` et `@PrefixGameTestTemplate(false)` ; gabarit `@GameTest(template = "empty3x3x3")` (→ `skyzer_beyond:empty3x3x3`, résolution lue dans `ForgeGameTestHooks`). Première couche du gabarit en y = 1 (note BDC).
  - `TestPlayers.join(GameTestHelper h, String name)` → `ServerPlayer` réel sur `EmbeddedChannel` : `Connection(PacketFlow.SERVERBOUND)`, `new EmbeddedChannel(connection)`, attribut de version réseau de Forge posé à `"FML3"` (**vérifier par javap** `net.minecraftforge.network.NetworkConstants` le nom de la clé `AttributeKey`, `FML_NETVERSION` attendu), `PlayerList.placeNewPlayer`, téléporté en `h.absolutePos(new BlockPos(1, 2, 1))` ; UUID `UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(UTF_8))` (identique au mode offline). Pourquoi : `makeMockServerPlayerInLevel` échoue sous Forge 47 (note BDC « faute de canal réseau »).
  - `TestPlayers.op(ServerPlayer p)` : `ServerOpListEntry` niveau 2 puis `PlayerList.sendPlayerPermissionLevel(p)` (note BDC « PlayerList.op n'y donne pas le niveau 2 »).
  - `TestPlayers.leaveAll(ServerLevel l)` en `@AfterBatch(batch = "defaultBatch")` dans `TestPlayers` (classe `@GameTestHolder`) : `connection.disconnect(...)` de chaque joueur restant.
  - `ProbeData extends SavedData` : un `int counter`, `load(CompoundTag)` / `save`.

- [ ] **Étape 1 : générer le gabarit.** Écrire `outils/gametest/gabarit_vide.py` (Python 3, sans dépendance) qui écrit en NBT gzip un `CompoundTag` racine sans nom : `DataVersion` int 3465 (1.20.1), `size` liste d'int `[3,3,3]`, `palette` liste avec un compound `{Name:"minecraft:air"}`, `blocks` liste vide de compounds, `entities` liste vide. Lancer `python outils/gametest/gabarit_vide.py src/main/resources/data/skyzer_beyond/structures/empty3x3x3.nbt`. Attendu : fichier < 200 octets, `python -c "import gzip;print(gzip.open(...).read()[:3])"` affiche `b'\n\x00\x00'`.
- [ ] **Étape 2 : écrire `SkyzerDataFilesTest` (JUnit) et les GameTests** (`PersistenceGameTests`)

```java
// SkyzerDataFilesTest
@Test void absentDonneVide(@TempDir Path d)                 // read(d/"probe.dat") vide, aucun fichier créé
@Test void allerRetour(@TempDir Path d)                     // {DataVersion:3465, data:{counter:7, name:"Éclat ⟡"}} écrit puis relu : CompoundTag égal
@Test void aucunTemporaireApresEcriture(@TempDir Path d)    // 20 écritures : Files.list(d) == [probe.dat]
@Test void fichierIllisibleMisDeCote(@TempDir Path d)       // octets "pas du nbt" : read vide ; probe.dat absent ;
                                                            // un seul probe.dat.illisible-* aux mêmes octets ; aucun fichier supprimé
// PersistenceGameTests
@GameTest(template = "empty3x3x3") void skyzerDataRendLaMemeInstance(GameTestHelper h)
  // a = SkyzerData.get(server,"gametest_probe",ProbeData::load,ProbeData::new); b = idem ; a == b
@GameTest(template = "empty3x3x3") void skyzerDataEcritSousLeDossierDuMonde(GameTestHelper h)
  // a.counter++ ; a.setDirty() ; server.overworld().save(null, false, false) (signature lue par javap ; poste LevelEvent.Save) ;
  // <monde>/skyzer_beyond/gametest_probe.dat existe ; <monde>/data/skyzer_beyond_gametest_probe.dat n'existe pas ;
  // a.isDirty() faux ; aucun fichier *.tmp dans <monde>/skyzer_beyond/
@GameTest(template = "empty3x3x3") void probeDataAllerRetour(GameTestHelper h)
  // ProbeData.load(a.save(new CompoundTag())).counter == a.counter
@GameTest(template = "empty3x3x3") void worldPathsCreeLeDossier(GameTestHelper h)
  // WorldPaths.of(server,"sceau") se termine par skyzer_beyond/sceau et Files.isDirectory
@GameTest(template = "empty3x3x3") void unJoueurDeTestEntreEnJeu(GameTestHelper h)
  // p = TestPlayers.join(h,"Essai") ; server.getPlayerList().getPlayer(p.getUUID()) == p ; p.connection != null
```
- [ ] **Étape 3 :** `./gradlew test --tests '*SkyzerDataFilesTest'` → ÉCHEC ; lancer `./gradlew runGameTestServer` **selon `docs/LANCER.md`** (verrou, fin estimée +10 min, rappel). Attendu : ÉCHEC de compilation ou tests rouges (classes absentes).
- [ ] **Étape 4 :** implémenter `WorldPaths`, `SkyzerDataFiles`, `SkyzerData`, `SaveOnStop`, `TestPlayers`, `ProbeData` ; `./gradlew test --tests '*SkyzerDataFilesTest'` → SUCCÈS.
- [ ] **Étape 5 :** `./gradlew build` puis `runGameTestServer` (verrou) → lire dans `run-gametest/logs/latest.log` la ligne `All 5 required tests passed` (le code de sortie seul ne prouve rien, note BDC). Libérer le verrou.
- [ ] **Étape 6 : commit** `Socle : SavedData du mod sous <monde>/skyzer_beyond, dossiers du monde, sauvegarde à l'arrêt, base des GameTests`.

### Tâche 7 : Permissions, racine `/skz`, garde en jeu

**Files:**
- Create: `core/permission/Perms.java`, `core/permission/SkyzerPermissions.java`, `core/command/SkzRoot.java`, `core/command/package-info.java`, `gametest/PermissionGameTests.java`, `gametest/GuardGameTests.java`
- Modify: lang (aucune clé nouvelle sauf si un message est ajouté)

**Interfaces:**
- Consumes : `RankAPI.hasPermission(Player, String, boolean)`, `RankAPI.get(Player, PermissionKey<T>)`, `PermissionKeys.register(PermissionKey<T>)`, `PermissionKey.bool(String, boolean, String)` (lus par javap sur `erinium_rank_renewed` en cache, API 1.1.0) ; `TestPlayers` (Tâche 6).
- Produces :
  - `Perms.has(ServerPlayer p, String node, boolean def)` → `RankAPI.hasPermission(p, node, def)`.
  - `Perms.get(ServerPlayer p, PermissionKey<T> key)` → `RankAPI.get(p, key)`.
  - `Perms.isStaff(ServerPlayer p)` → `has(p, "skyzer_beyond.staff", p.hasPermissions(2))`.
  - `Perms.command(String name, boolean playerDefault)` → `Predicate<CommandSourceStack>` : source joueur → `has(p, "skyzer_beyond.command." + name, playerDefault || p.hasPermissions(2))` ; autre source (console, rcon, bloc de commande) → `src.hasPermission(2)` (la console a 4 : elle passe toujours).
  - `SkyzerPermissions.STAFF = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.staff", false, "Staff de Skyzer Adventure Beyond"))` ; `SkyzerPermissions.init()` (force le chargement de la classe). Chaque plan y ajoute ses clés.
  - `SkzRoot.literal()` → `LiteralArgumentBuilder<CommandSourceStack>` = `Commands.literal("skz")` sans `requires` (écart E6). Nœuds de sous-commande : `skyzer_beyond.command.skz.<sous-commande>`.
- Note Erinium (`docs/permissions.fr.md`) : son filtre de commandes racine utilise `command_mapping.json` (défaut `minecraft`) ; nos commandes restent gardées par `Perms.command` dans `requires`, ce qui filtre aussi l'arbre envoyé au client. L'ajout des commandes racine du mod à `command_mapping.json` du pack (`"skz": "skyzer_beyond"`, puis chaque racine ajoutée par les plans) est listé pour l'intégration au pack (Tâche 14).

- [ ] **Étape 1 : écrire les GameTests**

```java
// PermissionGameTests
@GameTest(template="empty3x3x3") void unJoueurOrdinaireNEstPasStaff(GameTestHelper h)   // TestPlayers.join -> Perms.isStaff faux
@GameTest(template="empty3x3x3") void unOpNiveau2EstStaff(GameTestHelper h)             // TestPlayers.op(p) -> Perms.isStaff vrai
@GameTest(template="empty3x3x3") void commandeOuverteAuxJoueursParDefaut(GameTestHelper h)
  // Perms.command("skz.test", true).test(p.createCommandSourceStack()) vrai ; ("skz.test2", false) faux ; après op -> vrai
@GameTest(template="empty3x3x3") void laConsolePasseToujours(GameTestHelper h)          // Perms.command("x", false).test(server.createCommandSourceStack()) vrai
// GuardGameTests
@GameTest(template="empty3x3x3") void procheDansLaPortee(GameTestHelper h)    // joueur en (1,2,1), bloc en (1,2,3) : near(...,8.0) vrai ; bloc à 20 blocs : faux
@GameTest(template="empty3x3x3") void autreDimensionRefusee(GameTestHelper h) // near(p, Level.NETHER, pos, 8.0) faux
@GameTest(template="empty3x3x3") void chunkNonChargeRefuseSansLeCharger(GameTestHelper h)
  // pos = (3_000_000, 64, 3_000_000) : near faux ET p.serverLevel().hasChunkAt(pos) toujours faux après l'appel
@GameTest(template="empty3x3x3") void fauxJoueurRefuse(GameTestHelper h)      // FakePlayerFactory.get(level, profil d'un vrai joueur) -> realPlayer faux ; TestPlayers.join -> vrai
```
- [ ] **Étape 2 :** `./gradlew compileJava` → ÉCHEC (classes absentes).
- [ ] **Étape 3 :** implémenter.
- [ ] **Étape 4 :** `runGameTestServer` (verrou) → `All 13 required tests passed`.
- [ ] **Étape 5 : commit** `Socle : permissions Erinium, racine /skz, garde testée en jeu`.

### Tâche 8 : Registres et onglet créatif

**Files:**
- Create: `core/registry/ModRegistries.java`
- Modify: `core/CoreSetup.java`

**Interfaces:**
- Produces : `ModRegistries` avec, publics statiques, `BLOCKS` (`ForgeRegistries.BLOCKS`), `ITEMS`, `BLOCK_ENTITIES` (`BLOCK_ENTITY_TYPES`), `ENTITY_TYPES`, `MENUS` (`MENU_TYPES`), `RECIPE_TYPES`, `RECIPE_SERIALIZERS`, `SOUNDS` (`SOUND_EVENTS`), `CREATIVE_TABS` (`Registries.CREATIVE_MODE_TAB`), `LOOT_MODIFIERS` (`ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS`), `STRUCTURE_TYPES` (`Registries.STRUCTURE_TYPE`), `STRUCTURE_PIECES` (`Registries.STRUCTURE_PIECE`), `FEATURES`, `CHUNK_GENERATORS` (`Registries.CHUNK_GENERATOR`), `PARTICLES` (`PARTICLE_TYPES`), `FLUIDS`, `FLUID_TYPES` (`ForgeRegistries.Keys.FLUID_TYPES`), `BIOME_SOURCES` (`Registries.BIOME_SOURCE`, utilisé par M17) ; tous en `SkyzerBeyond.MOD_ID`.
  - `ModRegistries.MAIN_TAB` : `RegistryObject<CreativeModeTab>` `"main"`, titre `Component.translatable("itemGroup.skyzer_beyond")` (clé déjà présente), icône `Items.AMETHYST_SHARD` (remplaçable par M2 par une pièce d'Éclat).
  - `static void register(IEventBus modBus)` : `register(modBus)` de chaque `DeferredRegister`.
  - Règle (ARCHITECTURE §3.2) : chaque système a son `XxxContent` (champs `RegistryObject` statiques) chargé depuis `XxxSetup.init`, et remplit l'onglet par `BuildCreativeModeTabContentsEvent` filtré sur `MAIN_TAB.getKey()`.

- [ ] **Étape 1 :** test de fumée : ajouter à `PersistenceGameTests` `@GameTest void lOngletPrincipalEstEnregistre(GameTestHelper h)` : `BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(SkyzerBeyond.id("main"))`.
- [ ] **Étape 2 :** `./gradlew compileJava` → ÉCHEC.
- [ ] **Étape 3 :** implémenter ; brancher `ModRegistries.register(modBus)` en tête de `CoreSetup.init`.
- [ ] **Étape 4 :** `./gradlew build` vert ; le GameTest passe à l'exécution groupée de la Tâche 9.
- [ ] **Étape 5 : commit** `Socle : registres différés et onglet créatif Skyzer`.

### Tâche 9 : Blocs protégés (propriétaire + staff)

**Files:**
- Create: `protection/{ProtectionSetup,ProtectionContent,ProtectionEvents,OwnedBlockEntity,ProtectedBlock,Ownership,DismantlePacket}.java`, `protection/dev/{TestProtectedBlock,TestProtectedBlockEntity}.java`, `client/protection/DismantleClient.java`, `gametest/ProtectionGameTests.java`, `assets/skyzer_beyond/blockstates/test_protected.json` (modèle `minecraft:block/bedrock`), `assets/skyzer_beyond/models/item/test_protected.json` (parent `minecraft:block/bedrock`)
- Modify: lang (clés ci-dessous)

**Interfaces:**
- Consumes : `Perms.isStaff`, `Guard.realPlayer`, `Guard.near`, `SkyzerNetwork`, `PacketRegistrar`, `Texts.tr`, `ModRegistries`, `TestPlayers`.
- Produces (ARCHITECTURE §3.8 + écart E9) :
  - `abstract class OwnedBlockEntity extends BlockEntity` : constructeur `(BlockEntityType<?>, BlockPos, BlockState)` ; `@Nullable UUID owner()`, `String ownerName()` (`""` si aucun), `void setOwner(ServerPlayer p)` (`setChanged()`), NBT `Owner` (`putUUID`) et `OwnerName` dans `saveAdditional`/`load` ; `getUpdateTag()` contient `OwnerName` (affichage client), jamais `Owner`.
  - `abstract class ProtectedBlock extends BaseEntityBlock` : constructeur `protected ProtectedBlock(BlockBehaviour.Properties p)` qui force `strength(-1.0F, 3_600_000.0F)` et `pushReaction(PushReaction.BLOCK)` ; `getRenderShape` → `RenderShape.MODEL` (celui de `BaseEntityBlock` est `INVISIBLE`) ; `protected boolean staffOnly()` (défaut `false`) ; `public boolean canDismantle(ServerPlayer p, OwnedBlockEntity be)` = `staffOnly() ? Guard.realPlayer(p) && Perms.isStaff(p) : Ownership.canManage(p, be)` ; `protected ItemStack dismantleDrop(ServerLevel l, BlockPos pos, BlockState s, OwnedBlockEntity be)` (défaut : `new ItemStack(this)` puis `be.saveToItem(stack)`) ; `protected void onDismantle(ServerLevel l, BlockPos pos, OwnedBlockEntity be, ServerPlayer by)` (défaut : rien ; un système y vide ses tampons vers le joueur ou le Relais postal) ; `setPlacedBy` : `be.setOwner(sp)` si le poseur est un `ServerPlayer` réel ; `getStateForPlacement` → `null` côté serveur si le joueur est absent, un `FakePlayer`, ou (`staffOnly()` et non staff).
  - `Ownership.canManage(ServerPlayer p, OwnedBlockEntity be)` → `Guard.realPlayer(p) && (p.getUUID().equals(be.owner()) || Perms.isStaff(p))` ; `owner() == null` → staff seulement.
  - `record DismantlePacket(BlockPos pos)` ; canal `SkyzerNetwork.channel("protection", "1")` ; `static void handle(DismantlePacket m, ServerPlayer p)` (public, appelé aussi par les GameTests) : refus silencieux (message `protection.not_owner` dans la barre d'action pour un refus de droit) si `!Guard.near(p, m.pos(), 8.0)`, `p.isSpectator()`, bloc non `ProtectedBlock`, entité non `OwnedBlockEntity`, `!canDismantle`, ou plus de 4 demandes par seconde du joueur ; sinon `onDismantle`, `stack = dismantleDrop`, `level.removeBlock(pos, false)`, `Block.popResource(level, pos, stack)`, message `protection.dismantled`.
  - `ProtectionEvents` (`@Mod.EventBusSubscriber`) : `ExplosionEvent.Detonate` → `getAffectedBlocks().removeIf(pos -> level.getBlockState(pos).getBlock() instanceof ProtectedBlock)` ; `BlockEvent.BreakEvent` sur un `ProtectedBlock` → annulé sauf joueur réel, staff **et** en créatif (nettoyage par l'admin).
  - `client.protection.DismantleClient` (`Dist.CLIENT`) : `PlayerInteractEvent.LeftClickBlock`, côté client, action `START`, joueur accroupi, bloc `ProtectedBlock` → envoi `DismantlePacket`, `setCanceled(true)` ; au plus un envoi par 250 ms.
  - Bloc de développement (écart E11) : `ProtectionContent.TEST_PROTECTED` (+ `BlockItem`, + `BlockEntityType` `test_protected`) enregistrés seulement si `!FMLEnvironment.production`, hors onglet créatif.
- Clés : `protection.not_owner` (« Seul son propriétaire ou le staff peut démonter ce bloc. » / « Only its owner or staff can dismantle this block. »), `protection.dismantled` (« Bloc démonté. » / « Block dismantled. »), `block.skyzer_beyond.test_protected` (« Bloc protégé d'essai » / « Test protected block »).

- [ ] **Étape 1 : écrire `ProtectionGameTests`** (bloc posé en `(1,2,1)`, propriétaire fixé par `setOwner`)

```java
@GameTest void explosionNeCassePasUnBlocProtege(GameTestHelper h)
  // pierre témoin en (2,2,1) ; level.explode(null, centre de (1,3,1), 4f, Level.ExplosionInteraction.TNT)
  // -> test_protected toujours en (1,2,1), témoin détruit
@GameTest void lePistonNeLePoussePas(GameTestHelper h)     // piston collant alimenté contre le bloc : bloc immobile
@GameTest void demontageParLeProprietaire(GameTestHelper h)
  // DismantlePacket.handle(...) -> air en (1,2,1) ; une ItemEntity test_protected dont BlockEntityTag contient OwnerName
@GameTest void demontageRefuseAUnAutreJoueur(GameTestHelper h)  // bloc intact, aucun ItemEntity
@GameTest void fauxJoueurDuProprietaireRefuse(GameTestHelper h) // FakePlayerFactory.get(level, GameProfile(UUID du propriétaire, "Proprio")) -> Ownership.canManage faux
@GameTest void demontageHorsDePorteeRefuse(GameTestHelper h)    // propriétaire téléporté à 20 blocs -> bloc intact
@GameTest void leStaffDemonteLeBlocDUnAutre(GameTestHelper h)   // TestPlayers.op(autre) -> canManage vrai, handle -> air
@GameTest void cassageNormalAnnule(GameTestHelper h)            // autre.gameMode.destroyBlock(pos) -> faux, bloc intact
```
- [ ] **Étape 2 :** `./gradlew compileJava` → ÉCHEC.
- [ ] **Étape 3 :** implémenter ; `ProtectionSetup.init(modBus)` crée le canal et enregistre `DismantlePacket` par `toServer`.
- [ ] **Étape 4 :** `./gradlew build` puis `runGameTestServer` (verrou) → `All 22 required tests passed` (5 + 8 + 1 + 8).
- [ ] **Étape 5 : commit** `Protection : blocs du mod incassables, démontage par le propriétaire ou le staff`.

### Tâche 10 : Courrier (cœur du Relais postal)

**Files:**
- Create: `mail/{MailSetup,MailEvents,Mail,MailKind,MailService}.java`, `gametest/MailGameTests.java`
- Modify: lang

**Interfaces:**
- Consumes : `SkyzerData.get`, `Texts.tr`, `TestPlayers`.
- Produces (ARCHITECTURE §3.9 + écart E7) :
  - `enum MailKind { MESSAGE, ORDER, DELIVERY, TERMINAL_LOST, REWARD, SALE_NOTICE, SYSTEM }`.
  - `record Mail(UUID id, long createdAt, MailKind kind, String senderName, Component subject, String body, List<ItemStack> items, long cents)` : constructeur compact qui copie chaque pile (`ItemStack.copy`), retire les piles vides, rend la liste immuable, refuse `cents < 0`, `senderName` > 64 ou `body` > 4096 caractères (`IllegalArgumentException`) ; `static Mail create(MailKind kind, String senderName, Component subject, String body, List<ItemStack> items, long cents)` (id aléatoire, `System.currentTimeMillis()`) ; `CompoundTag toTag()` / `static Mail fromTag(CompoundTag t)` (sujet par `Component.Serializer.toJson` / `fromJson`, piles par `ItemStack.save` / `ItemStack.of`).
  - `MailService extends SavedData` : `static MailService get(MinecraftServer server)` = `SkyzerData.get(server, "mail", MailService::load, MailService::new)` ; `void deliver(UUID to, Mail mail)` (ajout, `setDirty`, si le destinataire est en ligne : message `mail.received` avec `senderName`) ; `List<Mail> inbox(UUID owner)` (copie immuable, plus récent d'abord) ; `Optional<Mail> take(UUID owner, UUID mailId)` (retire, `setDirty`) ; `int unread(UUID owner)` ; `void markRead(UUID owner, UUID mailId)`.
  - Le versement des objets et de l'argent au retrait, la capacité, le bloc, `/mail` et l'écran sont au plan M6 ; aucun objet n'expire (§9.5).
  - `MailEvents` : `PlayerEvent.PlayerLoggedInEvent` → si `unread > 0`, `Texts.tr("mail.unread", n)`.
- Clés : `mail.unread` (« Relais postal : %s courrier(s) en attente. » / « Postal relay: %s mail(s) waiting. »), `mail.received` (« Nouveau courrier de %s au Relais postal. » / « New mail from %s at the postal relay. »).

- [ ] **Étape 1 : écrire `MailGameTests`** (UUID aléatoires : le monde de GameTests est sauvegardé d'un lancement à l'autre, note BDC)

```java
@GameTest void deliverPuisTake(GameTestHelper h)        // inbox(u).size()==1 ; take(u,id).isPresent() ; inbox vide ; take répété -> vide
@GameTest void nonLusEtMarquage(GameTestHelper h)       // 3 courriers -> unread 3 ; markRead(un) -> 2 ; take d'un non lu -> 1
@GameTest void courrierAllerRetourNbt(GameTestHelper h)
  // épée de diamant Tranchant V renommée + 64 fer, cents 123_450, sujet Texts.tr("mail.unread", 2)
  // MailService.load(s.save(new CompoundTag())) : mêmes id, kind, senderName, body, cents ; piles égales par ItemStack.matches ; sujet même getString()
@GameTest void lesPilesSontCopiees(GameTestHelper h)    // modifier la pile source après create ne change pas le courrier
@GameTest void montantNegatifRefuse(GameTestHelper h)   // Mail.create(..., -1) -> IllegalArgumentException
```
- [ ] **Étape 2 :** `./gradlew compileJava` → ÉCHEC.
- [ ] **Étape 3 :** implémenter ; `MailSetup.init(modBus)` charge la classe (aucun registre ici).
- [ ] **Étape 4 :** `runGameTestServer` (verrou) → `All 27 required tests passed`.
- [ ] **Étape 5 : commit** `Courrier : cœur du Relais postal en SavedData, notification à la connexion`.

### Tâche 11 : Progression partagée (Ordres, réputation, Acte)

**Files:**
- Create: `core/progress/{package-info,SkyzerOrder,ReputationService,ReputationTiers,ReputationMath,ReputationChangedEvent,ActProvider}.java`, `gametest/ProgressGameTests.java`
- Test: `src/test/java/.../core/progress/{ReputationTiersTest,ReputationMathTest,ActProviderTest}.java`

**Interfaces:**
- Produces (ARCHITECTURE §3.10 + écart E8) :
  - `enum SkyzerOrder { SEVE, ENGRENAGE, ETOILES }`, `String id()` (`seve`, `engrenage`, `etoiles`), `static Optional<SkyzerOrder> byId(String)`.
  - `ReputationMath.addClamped(long current, long delta)` → somme saturée (`Math.addExact` rattrapé → `Long.MAX_VALUE`/`MIN_VALUE`), plancher 0.
  - `ReputationTiers.set(SkyzerOrder o, long[] thresholds)` (strictement croissants, ≥ 0, sinon `IllegalArgumentException` ; copie défensive), `long[] thresholds(SkyzerOrder o)` (défaut vide), `static int tierOf(long value, long[] thresholds)` = nombre de seuils ≤ `value`. M8 appelle `set` au chargement de sa config.
  - `ReputationChangedEvent extends Event` (non annulable) : `UUID player()`, `SkyzerOrder order()`, `long oldValue()`, `long newValue()`, `String reason()` ; posté sur `MinecraftForge.EVENT_BUS`.
  - `ReputationService extends SavedData` (`SkyzerData` nom `reputation`) : `static get(MinecraftServer)`, `long get(UUID, SkyzerOrder)`, `void add(UUID player, SkyzerOrder o, long delta, String reason)` (valeur = `addClamped` ; si elle change : `setDirty`, événement), `int tier(UUID, SkyzerOrder)` = `tierOf(get, ReputationTiers.thresholds(o))`.
  - `ActProvider.currentAct(MinecraftServer server, UUID player)` → source (si posée) bornée à `[1, 3]`, `null` → 1 ; sans source → 1. `ActProvider.setSource(BiFunction<MinecraftServer, UUID, Integer> source)` (M7).

- [ ] **Étape 1 : écrire les tests**

```java
// ReputationTiersTest
@Test void sansPalier()        // tierOf(0, {}) == 0 ; tierOf(1_000_000, {}) == 0
@Test void paliers()           // seuils {100, 500} : 99->0, 100->1, 499->1, 500->2, 10_000->2
@Test void seuilsNonCroissants() // set(SEVE, {500,100}) et {100,100} et {-1} -> IllegalArgumentException
@Test void copieDefensive()    // modifier le tableau passé à set ne change pas thresholds(SEVE)
// ReputationMathTest
@Test void plancherZero()      // addClamped(5,-10) == 0
@Test void saturation()        // addClamped(Long.MAX_VALUE - 1, 10) == Long.MAX_VALUE
@Test void somme()             // addClamped(10,5) == 15
// ActProviderTest (serveur null accepté : la source de test ne le lit pas ; remettre la source à null en @AfterEach)
@Test void parDefautActeUn()   // currentAct(null, u) == 1
@Test void sourceBornee()      // source -> 7 : 3 ; -> 0 : 1 ; -> null : 1 ; -> 2 : 2
// ProgressGameTests
@GameTest void ajoutEtLecture(GameTestHelper h)        // add(u,SEVE,150,"test") -> get 150 ; tier avec set(SEVE,{100}) -> 1
@GameTest void evenementPoste(GameTestHelper h)        // écouteur statique de test : old 0, new 150, raison "test" ; delta qui ne change rien (0, ou -5 à 0) -> aucun événement
@GameTest void reputationAllerRetourNbt(GameTestHelper h)
```
- [ ] **Étape 2 :** lancer JUnit → ÉCHEC.
- [ ] **Étape 3 :** implémenter.
- [ ] **Étape 4 :** JUnit → SUCCÈS ; `runGameTestServer` (verrou) → `All 30 required tests passed`.
- [ ] **Étape 5 : commit** `Progression : Ordres, réputation à paliers, Acte courant`.

### Tâche 12 : Vérification en jeu

**Files:** aucun (sauf correctifs).

Critère §18 vérifié : **36** (base). Tous les lancements selon `docs/LANCER.md` : lire le verrou, s'inscrire si pris (SendMessage à la session qui le tient), écrire `SKYZER_BEYOND — <lancement> — <heure> — fin estimée <heure>`, programmer un rappel à l'heure de fin, **vider** le verrou à la fin.

- [ ] **Étape 0 : jars produits et `mods.toml` (§2, §2.1).** `./gradlew build` → `build/libs/` contient `skyzer_beyond-<ver>.jar` **et** `skyzer_beyond-earlywindow-<ver>.jar` (`<ver>` = `mod_version` de `gradle.properties`, `0.1.0`) ; `jar tf build/libs/skyzer_beyond-earlywindow-<ver>.jar | grep mods.toml` → vide (jar de service, §13.1). Le `mods.toml` traité (`build/resources/main/META-INF/mods.toml`) porte `license="All Rights Reserved"`, aucun `${…}` non remplacé (`grep -F '${'` → vide), et les dépendances du §2.1 : obligatoires `erinium_rank_renewed` (`[1.0.1,)`), `mcef` (`[2.1.6,2.2)`, `side="CLIENT"`), `ad_astra` (`[1.15.21]`), `botania`, `create`, `curios` ; optionnelles (`mandatory=false`) `ftbteams`, `ae2`, `oc2r`. Coller ces sorties dans le rapport.
- [ ] **Étape 1 : `./gradlew runServer`** (fin estimée +15 min). Preuves : `Done (…)!` ; `grep -E "ERROR|Exception" run-server/logs/latest.log | grep -i skyzer` vide ; `run-server/world/serverconfig/skyzer_beyond-server.toml` contient `[core]` et `journalFlushMillis = 1000` ; `run-server/config/skyzer_beyond/LISEZMOI.txt` existe ; `/skz` reconnu en console (« Unknown or incomplete command » et non « Unknown command »). Taper `stop`.
- [ ] **Étape 2 : `./gradlew runServer -PsansOptionnels`** : mêmes preuves (le mod démarre sans FTB, AE2, JEI).
- [ ] **Étape 3 : `./gradlew runServer` + `./gradlew runClient`** (pseudo `Dev`, op) puis `runClient2` (`Dev2`, non op) (fin estimée +30 min). `Dev` pose le bloc `test_protected` (`/give Dev skyzer_beyond:test_protected`), `Dev2` le frappe accroupi → message « Seul son propriétaire… », bloc intact ; `Dev2` allume une TNT à côté → bloc intact ; `Dev` (propriétaire) clic gauche accroupi → le bloc tombe, ramassé, reposé avec propriétaire conservé. Captures `captures/m0a-*.png` (hors git) citées au rapport.
- [ ] **Étape 4 : pack complet (critère 36).** Copier l'instance (`robocopy` vers `D:\Mods Minecraft\skyzer_adventure_beyond\run-pack\`, à ajouter au `.gitignore`), y ajouter `erinium_rank_renewed-1.0.1.jar` et `build/libs/skyzer_beyond-0.1.0.jar` (jamais dans l'instance de Killian). Demander à Killian de lancer cette copie (CurseForge ne se pilote pas d'ici) **ou**, s'il l'autorise, la lancer soi-même ; preuve : `run-pack/logs/latest.log` sans nouvelle erreur par rapport à un lancement de la même copie **sans** le mod (comparer les lignes `ERROR`). Si Killian ne peut pas le faire maintenant : l'écrire dans `tasks/todo.md` comme vérification en attente, sans déclarer le critère 36 tenu.

### Tâche 13 : Mesures §17

- [ ] **Étape 1 :** reporter la durée de `AsyncJournalTest.appendNeBloquePas` (100 000 lignes) dans le rapport, telle que mesurée.
- [ ] **Étape 2 :** sur `runServer` à vide, monde neuf, 2 minutes après `Done` : `/forge tps` trois fois ; noter les trois valeurs (référence pour les plans suivants). Aucun chiffre non mesuré n'est écrit.

### Tâche 14 : Suivi, leçons, base de connaissances, commit

- [ ] **Étape 1 :** `tasks/todo.md` : cocher « M0a Socle serveur » avec la date, lister les vérifications en attente (pack complet si non fait) et, pour l'intégration au pack (§20), une section **« Côté modpack »** avec : (a) « ajouter `erinium_rank_renewed-1.0.1.jar` à l'instance (`mods/`) et à `mods/_liste_fichiers.txt`, **au plus tard avec le premier jar du mod** (§2.1 : il n'est pas encore dans le pack) » ; (b) « ajouter `"skz": "skyzer_beyond"` et chaque racine de commande du mod à `config/erinium_rank_renewed/command_mapping.json` ». Ces deux actions sont **proposées à Killian** dans le rapport : ne jamais toucher l'instance `C:\Users\killi\curseforge\minecraft\Instances\Skyzer Adventure V2` sans son accord explicite (elles sont reprises par la tâche finale « Intégration au pack » de M10).
- [ ] **Étape 2 :** `tasks/lessons.md` : une ligne par piège rencontré (format `[date] | … | … | …`).
- [ ] **Étape 3 :** `D:\BDC` : seulement si un piège général a été constaté (chercher d'abord une note existante, suivre `Conventions.md`, `python D:\BDC\outils\verifier.py`).
- [ ] **Étape 4 :** `git status`, `git diff`, commit des seuls fichiers modifiés : `M0a : suivi et vérifications`, puis `git push origin master` (vérifier la sortie du push et la citer au rapport).

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| `mod_id`, paquet, Forge 47.4.20, Java 17, mappings officiels, `en_us` + `fr_fr` (§2) | Contraintes globales ; T4 (`LangParityTest`) |
| Jars produits, licence ARR [proposé, appliqué], dépendances §2.1 | déjà en place (`build.gradle`, `mods.toml`) ; vérifiés T12 étape 0 (deux jars, `mods.toml` traité) |
| Erinium Rank Renewed « pas encore dans le pack : l'y ajouter avec le mod » (§2.1) | T14 étape 1 (action proposée à Killian) ; M10 tâche « Intégration au pack » |
| Dépendance optionnelle ne fait jamais planter (§2.1) | T12 étape 2 (`-PsansOptionnels`), `IsolationTest` |
| Opération argent + objets atomique, transit en `SavedData` seulement, intentions client (§5.5) | T6 (`SkyzerData`), T10 (`MailService`), T5 (`PacketRegistrar`/`Guard`) ; règles appliquées par M2, M4, M6 |
| Relais postal : reçoit messages, objets, notifications (§9.5) | T10 (`Mail`, `MailKind`) |
| Objets jamais supprimés sans action du joueur (§9.5) | T10 (aucune expiration) |
| Notification à la connexion « 3 courriers » (§9.5) | T10 (`MailEvents`) |
| Capacité configurable, bloc craftable, `/mail` (§9.5) | Plan M6 |
| Blocs du mod cassables / configurables seulement par propriétaire et staff, quelle que soit la zone (§9.6) | T9 (`Ownership`, `ProtectedBlock`, `BreakEvent`) |
| Explosions, machines, faux joueurs ne les cassent pas (§9.6) | T9 (dureté -1, filtre `Detonate`, `PushReaction.BLOCK`, refus `FakePlayer`) |
| Comptoir cassable par le staff seulement (§9.6, §7.1) | T9 (`staffOnly()`), appliqué par M4 |
| `skyzer_beyond-server.toml`, un `enabled` par système (§15) | T1 (écart E2 pour `core`) |
| Données versionnées `config/skyzer_beyond/…` (§15) | T1 (`DataDir`, `installDefaults`, écart E4) ; contenus par M2-M9 |
| Données du monde `<monde>/skyzer_beyond/` (§15) | T6 (`WorldPaths`, `SkyzerData` sous `<monde>/skyzer_beyond/<name>.dat`, écart E12) |
| Client `skyzer_beyond-client.toml` (§15) | T1 (classe) ; enregistrement M0b (écart E3) |
| JSON invalide signalé, ignoré, jamais écrasé (§15) | T2 |
| Valeurs par défaut décidées (session 12 h, 3 comptes, taxe 0 %, TP 3 s, 3+3 contrats, 1 reroll, 1 Messager) (§15) | Plans M1, M2, M3, M8, M4 (définies dans leurs `XxxConfig`) |
| Vérifier chaque API Forge 47 (§16) | Tous (javap cités) |
| Séparation client / serveur, `runServer` (§16) | `IsolationTest`, T9 (`client.protection`), T12 |
| Serveur autoritaire, validation de chaque paquet (§16) | T5, T9 |
| `SimpleChannel` par système, version de protocole, pas de `DataSlot` pour les montants (§16) | T5 |
| Persistance atomique + sauvegarde à l'arrêt (§16) | T2, T6 (`SkyzerDataFiles` : temporaire + renommage ; écarts E1, E12) |
| Mixins en dernier recours (§16) | aucune mixin ici (sonde déjà retirée) |
| Mode offline : rien indexé sur un UUID Mojang (§16) | T6 (`TestPlayers` en UUID offline), règle des plans |
| Faux joueurs refusés (§16) | T5 (`Guard.realPlayer`), T9 |
| Journaux écrits en asynchrone par lots, aucune écriture dans le tick (§17, §6.3) | T3 |
| Mesurer, jamais supposer (§17) | T13 |
| Critère 36 (`runServer`, pack complet) | T12 |
| Tests JUnit minimaux du §18 (monnaie, vols, marché, contrats, Vigie, mot de passe) | Plans M2, M4, M5, M8, M11, M1 |
| Réputation par Ordre, paliers configurables (§11.3, socle) | T11 ; contenu M8 |
| Acte du joueur pour les Contrats (§11.1, socle) | T11 (`ActProvider`) ; source M7 |
| Jalon M0 : squelette, dépendance Erinium, réseau, persistance (§19) | T1-T11 ; kit GUI dans M0b |
| `tasks/todo.md`, `lessons.md`, BDC, commit puis `git push origin master` (§0.4) | chaque tâche ; T14 |
