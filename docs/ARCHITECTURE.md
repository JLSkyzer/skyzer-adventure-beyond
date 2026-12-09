# Architecture de Skyzer Adventure Beyond

> Contrat commun à **tous** les plans de `docs/superpowers/plans/`. Un plan qui a besoin d'un service d'un autre
> plan utilise **exactement** les noms et signatures ci-dessous. Changer un contrat = modifier ce fichier **et**
> tous les plans qui le citent, dans le même commit.
>
> Référence fonctionnelle : `CAHIER_DES_CHARGES.md` (le « cahier », cité §N). Ce fichier ne le répète pas.

## 1. Conventions

- Paquet racine `fr.eriniumgroup.skyzer`, classe principale `SkyzerBeyond` (`MOD_ID = "skyzer_beyond"`,
  `SkyzerBeyond.id(String)`).
- **Identifiants de code en anglais** (classes, méthodes, champs, ids de registre), **commentaires, Javadoc, docs et
  commits en français**. Les noms de méthodes de test peuvent être des phrases françaises.
- Ids de registre en `snake_case` anglais **sauf** ceux fixés par `structures/spawn/reperes.json`
  (`comptoir`, `borne`, `tableau_contrats`, `plaque_ordre`, `pantheon`, `autel_recompenses`, `terminal_commande`,
  `relais_postal`, `presentoir_kits`, `arche_voyage`, `pupitre_accueil`, `pylone`, `aubergiste`,
  `tableau_rumeurs`, `enseigne_taverne`, `sentinelle`) : ceux-là sont repris tels quels, sans exception.
- Clés de traduction : `<type>.skyzer_beyond.<chemin>` pour les registres (règle vanilla), sinon
  `skyzer_beyond.<système>.<clé>`. Toute clé existe dans `en_us.json` **et** `fr_fr.json`.
- Permissions : `skyzer_beyond.<système>.<nœud>` ; commandes : `skyzer_beyond.command.<commande>` (règle d'Erinium,
  `docs/permissions.fr.md`). Les clés typées sont des `PermissionKey` enregistrées (§6).
- Un système = un paquet (voir les `package-info.java`). Un système ne lit jamais les classes internes d'un autre :
  il passe par les services de la section 3.
- Côté client : **tout** dans `fr.eriniumgroup.skyzer.client.*` (et `mixin.client`). Garde : `IsolationTest`.
- Mods optionnels : **tout** dans `compat.<mod>` (et `client.compat.<mod>`), chargé derrière
  `ModList.get().isLoaded("<modid>")`. Garde : `IsolationTest`. Les mods obligatoires (Ad Astra, Botania, Create,
  Curios, GeckoLib, Erinium) peuvent être nommés partout, mais leur code d'intégration vit de préférence dans
  `compat.<mod>` aussi.
- Mixins : un par besoin, en dernier recours, dans `mixin` (`mixin.client`, `mixin.adastra`…), déclarés dans
  `skyzer_beyond.mixins.json`. MixinExtras disponible (`@WrapOperation`, `@ModifyReturnValue`).
- Argent : `long` de **centimes**, jamais `double` ni `float`.
- Tout ce qui est décidé l'est **côté serveur**. Un paquet client est une **intention** (§5.5, §16).

## 2. Arborescence

```
src/main/java/fr/eriniumgroup/skyzer/
  SkyzerBeyond.java          point d'entrée : appelle XxxSetup.init(modBus) de chaque système
  core/                      socle (plan M0a)
    config/  registry/  network/  persistence/  permission/  text/  journal/  progress/
  sceau/ economy/ essentials/ actionlog/ protection/ shop/ messenger/ market/ exchange/ mail/
  chronicles/ contracts/ codex/ vigie/ web/ schem/ spawn/ world/ fusion/ relic/ space/
  compat/<mod>/              intégrations optionnelles
  mixin/                     mixins
  client/                    Dist.CLIENT uniquement (web/, web/mcef/, screen/, hud/, render/, <système>/)
src/main/resources/
  META-INF/mods.toml  skyzer_beyond.mixins.json  pack.mcmeta
  assets/skyzer_beyond/{lang,textures,models,blockstates,geo,animations,sounds,html,schem}/
  data/skyzer_beyond/{recipes,loot_tables,tags,worldgen,planets,forge/biome_modifier,loot_modifiers,structures}/
src/earlywindow/java/        jar de service de l'écran de chargement (plan M10)
src/test/java/               JUnit (logique pure)
src/main/java/.../gametest/  GameTests (`@GameTestHolder(SkyzerBeyond.MOD_ID)`), lancés par runGameTestServer
config/ (dans run*/)         données versionnées avec le pack : config/skyzer_beyond/<système>/
```

Chaque système expose une classe `XxxSetup` avec `public static void init(IEventBus modBus)` appelée par
`SkyzerBeyond`. Les écouteurs du bus Forge sont des classes `@Mod.EventBusSubscriber` du paquet du système.

## 3. Services partagés (contrats)

Les signatures ci-dessous sont **obligatoires**. « Plan » = le plan qui les crée.

### 3.1 Configuration — plan M0a
- `core.config.SkyzerServerConfig` : `public static final ForgeConfigSpec SPEC` (type `SERVER`, fichier
  `serverconfig/skyzer_beyond-server.toml` du monde) bâti dans un bloc statique qui appelle, dans l'ordre,
  `XxxConfig.define(ForgeConfigSpec.Builder b)` de chaque système. Chaque `XxxConfig` ouvre sa section
  (`b.push("<système>")`), y met **toujours** `enabled` (`BooleanValue`), puis `b.pop()`.
- `core.config.SkyzerClientConfig` : idem, type `CLIENT` (`skyzer_beyond-client.toml`).
- Données JSON éditables : `core.config.DataDir.root()` → `FMLPaths.CONFIGDIR/skyzer_beyond/` ;
  `DataDir.of(String system)` → sous-dossier (créé à la demande).

### 3.2 Registres — plan M0a
- `core.registry.ModRegistries` : `DeferredRegister` publics statiques `BLOCKS`, `ITEMS`, `BLOCK_ENTITIES`,
  `ENTITY_TYPES`, `MENUS`, `RECIPE_TYPES`, `RECIPE_SERIALIZERS`, `SOUNDS`, `CREATIVE_TABS`, `LOOT_MODIFIERS`
  (`ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS`), `STRUCTURE_TYPES`, `STRUCTURE_PIECES`, `FEATURES`,
  `CHUNK_GENERATORS` (`Registries.CHUNK_GENERATOR`), `PARTICLES`, `FLUIDS`, `FLUID_TYPES` ;
  `static void register(IEventBus modBus)`.
- Chaque système déclare ses objets dans `XxxContent` (champs `RegistryObject<…>` statiques) et force le chargement
  de la classe depuis `XxxSetup.init`.
- Un seul onglet créatif `skyzer_beyond:main` (`ModRegistries.MAIN_TAB`) ; chaque `XxxContent` ajoute ses objets
  via `BuildCreativeModeTabContentsEvent`.

### 3.3 Réseau — plan M0a
- `core.network.SkyzerNetwork.channel(String system, String protocolVersion)` → `SimpleChannel` nommé
  `skyzer_beyond:<system>` (un canal par système, §16), client et serveur exigent la même version.
- `core.network.PacketRegistrar` (enveloppe un canal, numérote les messages) :
  - `<M> void toServer(Class<M> type, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec, BiConsumer<M, ServerPlayer> handler)`
    — le gestionnaire tourne sur le thread serveur, jamais avec un `ServerPlayer` nul ;
  - `<M> void toClient(Class<M> type, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec, Consumer<M> handler)`
    — `handler` appelé via `DistExecutor` sur le thread client ; le code client vit dans `client.*`.
- `core.network.Guard` (validation des intentions) : `static boolean near(ServerPlayer p, BlockPos pos, double maxDist)`
  (défaut d'usage 8.0, même dimension, chunk chargé), `static boolean positive(long v)`,
  `static boolean between(long v, long min, long max)`, `static boolean shortString(String s, int max)`,
  `static boolean realPlayer(Player p)` (faux si `FakePlayer`, si `connection == null`, ou faux joueur de Create /
  Mekanism, cf. note BDC du déployeur de Create).
- Montants et quantités jamais dans une `DataSlot` (16 bits signés) : paquets dédiés.

### 3.4 Persistance — plan M0a
- `core.persistence.AtomicFiles.write(Path file, String content)` (temporaire dans le même dossier, `fsync`,
  `ATOMIC_MOVE` avec repli `REPLACE_EXISTING`) et `writeBytes(Path, byte[])`.
- `core.persistence.JsonFiles.read(Path file, Codec<T> codec)` → `Optional<T>` : fichier absent → vide ; JSON
  invalide → erreur au log, **le fichier n'est ni réécrit ni supprimé**, vide (§15).
  `JsonFiles.write(Path, Codec<T>, T)` passe par `AtomicFiles`.
- `core.persistence.WorldPaths.root(MinecraftServer)` → `<monde>/skyzer_beyond/` ; `WorldPaths.of(server, system)`.
- `core.persistence.SkyzerData.get(MinecraftServer server, String name, Function<CompoundTag, T> load, Supplier<T> create)`
  avec `T extends SavedData` : stockage de l'Overworld, nom `skyzer_beyond_<name>`.
- `core.persistence.SaveOnStop` : à `ServerStoppingEvent`, force l'écriture des `SavedData` du mod et vide les
  journaux asynchrones.
- Règle (§5.5) : objets en transit **uniquement** dans une `SavedData` ; jamais d'état disque intermédiaire où un
  objet ou de l'argent existe deux fois. Une opération argent + objets s'exécute entièrement dans un même appel sur
  le thread serveur.

### 3.5 Permissions — plan M0a
- `core.permission.Perms` :
  - `static boolean has(ServerPlayer p, String node, boolean def)` → `RankAPI.hasPermission` ;
  - `static <T> T get(ServerPlayer p, PermissionKey<T> key)` ;
  - `static boolean isStaff(ServerPlayer p)` → nœud `skyzer_beyond.staff` (défaut : `p.hasPermissions(2)`) ;
  - `static Predicate<CommandSourceStack> command(String name, boolean playerDefault)` pour `.requires(...)` de
    Brigadier, nœud `skyzer_beyond.command.<name>` ; défaut : `playerDefault` pour un joueur, niveau OP 2 sinon.
    La console passe toujours.
- `core.permission.SkyzerPermissions` : toutes les `PermissionKey` du mod, enregistrées par
  `PermissionKeys.register` ; chaque plan y ajoute les siennes.

### 3.6 Texte — plan M0a
- `core.text.Texts.tr(String key, Object... args)` → `MutableComponent` (clé `skyzer_beyond.<key>`).
- `core.text.Formats.duration(long millis)`, `Formats.approxPos(BlockPos p, int grid)` (arrondi à `grid`, 16 pour
  les Messagers).

### 3.7 Journaux asynchrones — plan M0a
- `core.journal.AsyncJournal(Path dir, String prefix)` : `void append(String line)` (non bloquant, file mémoire),
  écriture par lots sur un thread dédié dans `<dir>/<prefix>-AAAA-MM-JJ.log` (ajout seul), `void flush()`,
  `void close()`. Aucune écriture disque dans le tick (§6.3, §17). Utilisé par le journal des transactions (M2)
  et le journal des actions (M12, qui a son propre format indexé).

### 3.8 Propriété des blocs protégés — plan M0a (§9.6)
- `protection.OwnedBlockEntity` (classe abstraite, `BlockEntity`) : `UUID owner()`, `String ownerName()`,
  `void setOwner(ServerPlayer)`, NBT `Owner`/`OwnerName`.
- `protection.ProtectedBlock` (classe abstraite, `BaseEntityBlock`) : dureté **-1** (incassable pour tous, machines,
  foreuses et déployeurs compris, car ils refusent les blocs de dureté négative), résistance aux explosions
  `3_600_000`, `PushReaction.BLOCK`. **Démontage** : clic gauche accroupi par le propriétaire ou le staff
  (`Ownership.canManage`) → le bloc tombe avec ses données (`DismantlePacket` validé par `Guard.near`). Utilisé par
  Borne, terminaux, Étal, Relais postal, Vigie, et (staff seulement) Comptoir et blocs du spawn.
- `protection.Ownership.canManage(ServerPlayer p, OwnedBlockEntity be)` → propriétaire ou `Perms.isStaff`.
- Les explosions ne détruisent jamais un `ProtectedBlock` (filtre `ExplosionEvent.Detonate` en plus de la résistance).

### 3.9 Courrier (cœur du Relais postal) — plan M0a (§9.5)
- `mail.MailService.get(MinecraftServer)` (`SavedData` `skyzer_beyond_mail`) :
  - `void deliver(UUID to, Mail mail)` ;
  - `List<Mail> inbox(UUID owner)` ; `Optional<Mail> take(UUID owner, UUID mailId)` (retire le courrier) ;
  - `int unread(UUID owner)`.
- `mail.Mail` (record) : `UUID id`, `long createdAt`, `MailKind kind` (`MESSAGE`, `ORDER`, `DELIVERY`,
  `TERMINAL_LOST`, `REWARD`, `SALE_NOTICE`, `SYSTEM`), `String senderName`, `Component subject`, `String body`,
  `List<ItemStack> items`, `long cents` (argent joint, versé au retrait).
- Capacité, block Relais postal, `/mail`, écran : plan M6. Les objets n'expirent jamais (§9.5).

### 3.10 Progression partagée — plan M0a
- `core.progress.SkyzerOrder` (enum) : `SEVE`, `ENGRENAGE`, `ETOILES` (`id()` = `seve`, `engrenage`, `etoiles`).
- `core.progress.ReputationService.get(MinecraftServer)` : `long get(UUID player, SkyzerOrder o)`,
  `void add(UUID player, SkyzerOrder o, long delta, String reason)`, `int tier(UUID, SkyzerOrder)` (paliers
  configurables, plan M8 les remplit), écoute `ReputationChangedEvent` (bus Forge).
- `core.progress.ActProvider` : `static int currentAct(MinecraftServer, UUID player)` → 1 par défaut ; le plan M7
  l'alimente via `ActProvider.setSource(BiFunction<MinecraftServer, UUID, Integer>)`.

### 3.11 Économie — plan M2 (§5)
- `economy.Money` : `static String format(long cents, Locale locale)` (`1 234,50 ⟡` / `1,234.50 ⟡`),
  `static OptionalLong parse(String text)` (accepte `,` et `.`, 2 décimales max, refuse négatif et débordement).
- `economy.TxType` (enum) : `PAY`, `SHOP_BUY`, `SHOP_SELL`, `ETAL`, `ORDER`, `TRADE`, `DEPOSIT`, `WITHDRAW`,
  `REWARD`, `ADMIN`, `FEE`, `TAX`.
- `economy.EconomyService.get(MinecraftServer)` :
  - `long balance(UUID)` ;
  - `TxResult credit(UUID to, long cents, TxType type, String ref)` ;
  - `TxResult debit(UUID from, long cents, TxType type, String ref)` — refuse si solde insuffisant ;
  - `TxResult transfer(UUID from, UUID to, long cents, TxType type, String ref)` ;
  - `TxResult destroy(UUID from, long cents, TxType type, String ref)` — puits de monnaie (frais, taxes) ;
  - chaque variation écrit une ligne du journal des transactions (§5.4).
- `economy.TxResult` (record) : `boolean ok`, `long balanceAfter`, `Component error`.
- `economy.Currency` : objets monnaie (pièces et billets), `static long valueOf(ItemStack)`,
  `static List<ItemStack> change(long cents)` (coupures optimales).
- Récompenses génériques : `economy.reward.Reward` (interface, `Codec` dispatché par `type`),
  `RewardTypes.register(String type, Codec<? extends Reward>)`, `RewardGranter.grant(ServerPlayer, List<Reward>, String ref)`
  (objets → inventaire puis Relais postal si plein, jamais `Inventory.add` en créatif sans contrôle, cf. note BDC).
  Types fournis par M2 : `item`, `loot_table`, `eclats`, `xp`, `command`. Ajoutés par : M8 `reputation`, `title` ;
  M9 `codex_fragment`.

### 3.12 Écrans MCEF — plans M0b (socle) et chaque système (pages)
Commun (pas de classe client) :
- `web.WebScreens` : ids d'écran (`String`, ex. `"sceau"`, `"comptoir"`).
- `web.WebActionRouter.register(String screen, String action, WebActionHandler h)` ;
  `WebActionHandler.handle(ServerPlayer p, JsonObject payload)` — **le serveur décide** ; payload ≤ 32 Kio.
- Paquets (canal `web`) : `C2SWebAction(screen, action, json)`, `S2CWebOpen(screen, json initial, @Nullable BlockPos)`,
  `S2CWebState(screen, json)`, `S2CWebClose(screen)`. `web.WebNet.open(ServerPlayer, String screen, JsonObject init, BlockPos pos)`,
  `WebNet.push(ServerPlayer, String screen, JsonObject state)`.
- Écrans avec cases : un `AbstractContainerMenu` normal ouvert par `NetworkHooks.openScreen`, et côté client un
  `client.web.HybridWebScreen<M>`.
Client :
- `client.web.WebView` (interface sans type MCEF), `client.web.mcef.McefWebView` (seule implémentation),
  `client.web.WebAvailability.isReady()`.
- `client.web.WebScreen` (abstrait, `Screen`) : page `mod://skyzer_beyond/<screen>/index.html`, reçoit l'état,
  renvoie les actions ; `client.web.HybridWebScreen<M extends AbstractContainerMenu>` (vraies cases + page autour,
  zones réservées décrites par le menu).
- `client.web.WebPages` (schéma `mod://skyzer_beyond/` → `assets/skyzer_beyond/html/`, refuse tout le reste),
  `client.web.WebScript.call(String function, JsonElement arg)` (JSON échappé, jamais de concaténation),
  `client.web.ItemIcons` (`mod://skyzer_beyond/icon/<namespace>/<path>[?nbt=<hash>]` → PNG mis en cache),
  `client.web.WebI18n` (chaînes du fichier `lang` envoyées à la page).
- Kit de pages : `assets/skyzer_beyond/html/kit/` (`kit.css`, `kit.js`, police Cinzel OFL) ; chaque écran a son
  dossier `html/<screen>/`.
- Si MCEF n'est pas prêt : `client.web.WebUnavailableScreen` (message natif minimal, §14 bis).

### 3.13 Livre des Chroniques (hub) — plan M7
- `chronicles.book.BookTabs.register(String id, String screen, int order)` : onglet du livre (Chroniques, Contrats
  M8, Ordres M6, Codex M9, Annuaire M6, Courrier M6, Connexion M9). Le livre est l'écran MCEF `book`.

### 3.14 Zones protégées — plan M12bis (§14 quater)
- `protection.zone.ZoneService.get(MinecraftServer)` : `Optional<Zone> at(ResourceKey<Level> dim, BlockPos pos)`,
  `boolean isProtected(Level level, BlockPos pos)`, `void put(Zone)`, `void remove(String id)`.
- `protection.zone.Zone` (record) : `String id`, `ResourceKey<Level> dim`, `BoundingBox box`, `Set<ZoneFlag> flags`.
- `ZoneFlag` : `NO_PVP`, `NO_BUILD`, `NO_EXPLOSION`, `NO_FIRE_SPREAD`, `NO_FLUID_INFLOW`, `NO_HOSTILE_SPAWN`,
  `REPEL_HOSTILES`, `NO_HOSTILE_TARGET`, `STOP_PROJECTILES`, `NO_CLAIM`, `NO_ETAL`.
- Contournement : `skyzer_beyond.spawn.bypass` (sauf `NO_ETAL`, jamais contournable).

### 3.15 Structures `.schem` — plan M12bis
- `schem.SchemReader.read(InputStream in)` → `SchemFile` (Sponge v2 et v3).
- `schem.SchemFile` : taille, `offset`, palette, `BlockState stateAt(int x, int y, int z)`, block entities,
  entités, métadonnées.
- `schem.SchemPlacer.place(ServerLevel level, SchemFile file, BlockPos origin, PlaceSettings settings)` →
  `PlacementTask` (pose répartie sur plusieurs ticks, `boolean done()`, `CompletableFuture<Void> future()`).
- `schem.PlaceSettings` : `Rotation`, `Mirror`, `TerrainMode` (`BURIED`, `BEARD`, `ENCAPSULATED`, `NONE`),
  `Map<BlockPos, Consumer<ServerLevel>> markers` (remplacement des lodestones).
- `schem.SchemStructure` : type de structure de génération qui pose un ou plusieurs `.schem` (`data/.../worldgen`).
- Bloc absent → bloc de repli configurable + un seul avertissement par id (§14 quater).

### 3.16 Événements du monde, classements, rumeurs — plan M12bis
- `spawn.event.WorldEventRegistry.register(WorldEventType type)` ; `WorldEventType` : `String id`,
  `ResourceKey<Level> dimension`, `void start(ServerLevel)`, `boolean running()`, `long nextStartTick()`.
  `WorldEventRegistry.statuses()` pour le Pylône et les rumeurs ; `/skz event start <id>`. Types fournis par M16
  (`meteor_shower`) et M17 (`frost_storm`, `resonance`).
- `spawn.board.Leaderboards.register(String id, LeaderboardProvider p)` ; `LeaderboardProvider.top(MinecraftServer, int n)`
  → `List<LeaderboardEntry(UUID, String name, long value)>`. Fournis par : M2 `fortune`, M8 `contracts_week`,
  `contracts_total`, M15 `guardian_<id>` (premiers vainqueurs), M17 `final_boss`.
- `spawn.tavern.RumorSources.register(RumorSource s)` ; fournis par M13 (ruine la plus proche), M15 (Gardien
  invaincu), M12bis (prochain événement).

### 3.17 Contenu du monde — plans M13 à M17
- `world.SkyzerMaterials` (M13) : Sève cristallisée, Fusionite (minerai, brute, raffinée), tags `forge:ores/…`,
  `forge:gems/…`, `forge:raw_materials/…`, `forge:ingots/…`.
- `world.entity.SkyzerGeoEntity` (M13) : base GeckoLib commune ; IA sans recherche de chemin à chaque tick.
- `world.guardian.GuardianFight` (M15) : participants, mise à l'échelle par joueurs proches, butin par participant ;
  réutilisé par mini-boss (M14), défis de quartier et boss final (M17).
- `world.CodexHooks` → voir M9 : `codex.CodexItems.fragment(String collection, int index)`.
- `fusion.FusionRecipe` (M15), type de recette `skyzer_beyond:fusion`, catégorie JEI dans `compat.jei`.
- `space.equipment.SpaceEquipment` (M16) : capability joueur (emplacements de l'Équipement spatial),
  `static Optional<SpaceEquipment> of(Player)`.

## 4. Répartition entre plans

| Plan | Fichier | Contenu (sections du cahier) |
|---|---|---|
| M0a | `2026-12-09-m00a-socle-serveur.md` | config, registres, réseau, persistance, permissions, texte, journaux, propriété, courrier (cœur), progression (§2, §15, §16, §9.6 base, §9.5 cœur) |
| M0b | `2026-12-09-m00b-socle-mcef.md` | navigateur, schéma, pont, icônes, kit DA, écrans hybrides, Cinzel (§14 bis, §13.4) |
| M1 | `2026-12-09-m01-sceau.md` | §4 |
| M2 | `2026-12-09-m02-economie.md` | §5, récompenses génériques |
| M3 | `2026-12-09-m03-commandes.md` | §6.1, §6.2, kits |
| M4 | `2026-12-09-m04-comptoir-messagers.md` | §7.1-7.4, terminaux manuels |
| M5 | `2026-12-09-m05-automatisation-marche.md` | §7.5 auto, §7.6, §8 |
| M6 | `2026-12-09-m06-echanges.md` | §9 |
| M7 | `2026-12-09-m07-chroniques.md` | §10 |
| M8 | `2026-12-09-m08-contrats-ordres.md` | §11 |
| M9 | `2026-12-09-m09-codex-connexion.md` | §12 |
| M10 | `2026-12-09-m10-ecrans.md` | §13 |
| M11 | `2026-12-09-m11-vigie.md` | §14 |
| M12 | `2026-12-09-m12-journal-actions.md` | §6.3 |
| M12bis | `2026-12-09-m12bis-schem-spawn.md` | §14 quater |
| M13 | `2026-12-09-m13-ressources-ruines.md` | §14 ter : ressources, Ruines, Sentinelles |
| M14 | `2026-12-09-m14-faune-montures.md` | §14 ter : faune, montures, compagnon, mini-boss |
| M15 | `2026-12-09-m15-gardiens-fusion-reliques.md` | §14 ter : Gardiens, Noyau de Fusion, reliques |
| M16 | `2026-12-09-m16-espace.md` | §14 ter : Équipement spatial, fusée tier 5, système Skyzer, combinaison, lune, stations, météores |
| M17 | `2026-12-09-m17-cite-figee.md` | §14 ter : Cité Figée, ponts, quartiers, boss final, tempête, Résonance, Contrats de la Cité |

L'ordre d'exécution est libre (§19) sauf dépendances : chaque plan les liste dans son en-tête. M0a et M0b passent
avant tout le reste.

## 5. Vérification (commune à tous les plans)

- `./gradlew build` (compile + JUnit + `IsolationTest`) avant chaque commit.
- Logique serveur : GameTests (`./gradlew runGameTestServer`).
- **Aucun** système n'est « terminé » sans `runServer` (et `runClient` s'il affiche quelque chose) et les critères
  du §18 concernés vérifiés en jeu. Tout lancement de Minecraft suit `docs/LANCER.md` (verrou partagé).
- Mesures de performance : uniquement mesurées (Spark ou `/forge tps`), jamais supposées (§17).
- Visuels (textures, modèles, `.schem`) : produits par l'agent avec Blockbench (skills `blockbench-*`) ou
  `structures/spawn/outils/`, **aperçu validé par Killian avant intégration** (§0.2 bis, CLAUDE.md).
