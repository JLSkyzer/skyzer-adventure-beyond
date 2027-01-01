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
- Fichiers d'exemple : `src/main/resources/defaults/skyzer_beyond/<chemin>` listés dans
  `defaults/skyzer_beyond/index.txt` ; `DataDir.installDefaults()` les copie dans `config/skyzer_beyond/` sans jamais
  écraser. Chaque plan y dépose ses exemples.
- Données JSON éditables : `core.config.DataDir.root()` → `FMLPaths.CONFIGDIR/skyzer_beyond/` ;
  `DataDir.of(String system)` → sous-dossier (créé à la demande).

### 3.2 Registres — plan M0a
- `core.registry.ModRegistries` : `DeferredRegister` publics statiques `BLOCKS`, `ITEMS`, `BLOCK_ENTITIES`,
  `ENTITY_TYPES`, `MENUS`, `RECIPE_TYPES`, `RECIPE_SERIALIZERS`, `SOUNDS`, `CREATIVE_TABS`, `LOOT_MODIFIERS`
  (`ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS`), `STRUCTURE_TYPES`, `STRUCTURE_PIECES`, `FEATURES`,
  `CHUNK_GENERATORS` (`Registries.CHUNK_GENERATOR`), `BIOME_SOURCES` (`Registries.BIOME_SOURCE`, consommé par M17),
  `PARTICLES`, `FLUIDS`, `FLUID_TYPES` ;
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
- Envoi : `PacketRegistrar.send(ServerPlayer, M)`, `sendToServer(M)` ; `Guard.near(ServerPlayer, ResourceKey<Level>, BlockPos, double)`
  (surcharge avec dimension).
- Montants et quantités jamais dans une `DataSlot` (16 bits signés) : paquets dédiés.

### 3.4 Persistance — plan M0a
- `core.persistence.AtomicFiles.write(Path file, String content)` (temporaire dans le même dossier, `fsync`,
  `ATOMIC_MOVE` avec repli `REPLACE_EXISTING`) et `writeBytes(Path, byte[])`.
- `core.persistence.JsonFiles.read(Path file, Codec<T> codec)` → `Optional<T>` : fichier absent → vide ; JSON
  invalide → erreur au log, **le fichier n'est ni réécrit ni supprimé**, vide (§15).
  `JsonFiles.write(Path, Codec<T>, T)` passe par `AtomicFiles`.
- `core.persistence.WorldPaths.root(MinecraftServer)` → `<monde>/skyzer_beyond/` ; `WorldPaths.of(server, system)`.
- `core.persistence.SkyzerData.get(MinecraftServer server, String name, Function<CompoundTag, T> load, Supplier<T> create)`
  avec `T extends SavedData` (`name` `[a-z0-9_]{1,48}`) : **stockage maison sous `<monde>/skyzer_beyond/<name>.dat`**
  [proposé, M0a écart E12] (§15), et non dans `<monde>/data/` : NBT compressé `{DataVersion, data}` écrit par
  `SkyzerDataFiles` (temporaire dans le même dossier puis renommage atomique, §16) ; fichier illisible renommé
  `<name>.dat.illisible-<date>`, jamais écrasé. `SkyzerData.saveAll(MinecraftServer)` écrit les données sales sur
  `LevelEvent.Save` de l'Overworld (même instant que la sauvegarde du jeu, jamais dans le tick). Un plan qui écrit
  « `SavedData` `skyzer_beyond_<name>` » désigne le fichier `<monde>/skyzer_beyond/<name>.dat` ; le code consommateur
  ne change pas (`get`, `setDirty()`).
- `core.persistence.SaveOnStop` : à `ServerStoppingEvent`, marque les `SavedData` du mod à sauvegarder pour la
  dernière sauvegarde du jeu (sans forcer d'écriture anticipée) et vide les journaux ; les ferme à
  `ServerStoppedEvent`. Une `SavedData` doit donc être cohérente à tout instant.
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

### 3.5 bis Commande `/skz` — plan M0a
- `core.command.SkzRoot.literal()` → `Commands.literal("skz")` sans `requires`, créée une seule fois. Chaque plan
  ajoute ses sous-commandes dans son propre `RegisterCommandsEvent` ; nœud `skyzer_beyond.command.skz.<sous-commande>`.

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
  `void setOwner(ServerPlayer)`, NBT `Owner`/`OwnerName`. Points d'extension de `ProtectedBlock` : `staffOnly()`,
  `canDismantle(...)`, `dismantleDrop(...)`, `onDismantle(...)`.
- `protection.ProtectedBlock` (classe abstraite, `BaseEntityBlock`) : dureté **-1** (incassable pour tous, machines,
  foreuses et déployeurs compris, car ils refusent les blocs de dureté négative), résistance aux explosions
  `3_600_000`, `PushReaction.BLOCK`. **Démontage** : clic gauche accroupi par le propriétaire ou le staff
  (`Ownership.canManage`) → le bloc tombe avec ses données (`DismantlePacket` validé par `Guard.near`). Utilisé par
  Borne, terminaux, Étal, Relais postal, Vigie, et (staff seulement) Comptoir et blocs du spawn.
- `protection.Ownership.canManage(ServerPlayer p, OwnedBlockEntity be)` → propriétaire ou `Perms.isStaff`.
- Les explosions ne détruisent jamais un `ProtectedBlock` (filtre `ExplosionEvent.Detonate` en plus de la résistance).
- Pose réservée au staff : **un seul mécanisme**, `ProtectedBlock.getStateForPlacement` qui rend `null` si `staffOnly()`
  et que le poseur n'est pas staff (M0a). Aucun `StaffOnlyBlockItem` ni permission de pose dédiée (M4, M8, M12bis).

### 3.9 Courrier (cœur du Relais postal) — plan M0a (§9.5)
- `mail.MailService.get(MinecraftServer)` (`SavedData` `mail`, fichier `<monde>/skyzer_beyond/mail.dat`) :
  - `void deliver(UUID to, Mail mail)` ;
  - `List<Mail> inbox(UUID owner)` ; `Optional<Mail> take(UUID owner, UUID mailId)` (retire le courrier) ;
  - `int unread(UUID owner)`, `markRead(UUID owner, UUID mailId)` ; notification du courrier à la connexion (M0a).
  - Ajouts de **M6** (même classe) : `takeItem`, `takeCents`, `delete`, `get`, `canAcceptMessage` (signatures : plan M6).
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
- `core.progress.ReputationChangedEvent` et `ReputationTiers` (paliers par défaut) : M0a ; M8 remplit les paliers.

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
- `Kit.money` (format monétaire dans les pages, `kit.js`) : ajouté par M2.
- `economy.TxResult` (record) : `boolean ok`, `long balanceAfter`, `Component error`.
- `economy.Currency` : objets monnaie (pièces et billets), `static long valueOf(ItemStack)`,
  `static List<ItemStack> change(long cents)` (coupures optimales).
- Récompenses génériques : `economy.reward.Reward` (interface, `Codec` dispatché par `type`),
  `RewardTypes.register(String type, Codec<? extends Reward>)`, `RewardGranter.grant(ServerPlayer, List<Reward>, String ref)`
  (objets → inventaire puis Relais postal si plein, jamais `Inventory.add` en créatif sans contrôle, cf. note BDC).
  Types fournis par M2 : `item`, `loot_table`, `eclats`, `xp`, `command`. Ajoutés par : M8 `reputation`, `title`,
  `cosmetic` ; M9 `codex_fragment` ; M7 `reward_table`.
  `interface Reward` : `String type()`, `void apply(ServerPlayer player, RewardContext ctx)`, `Component describe(Locale)`,
  `ItemStack icon()`.
- Ajouts de M2 (contrat) : `EconomyService.findByName(String) → Optional<UUID>`, `nameOf(UUID) → String`,
  `touch(ServerPlayer)`, `history(UUID) → List<TxRecord>`, `knownNames() → Collection<String>` ; `Money.MAX_CENTS`,
  `Money.locale(ServerPlayer)` ; `Currency.representable(long)`.
- **Livraison d'objets** (propriétaire unique M2) : `economy.reward.ItemDelivery.giveOrMail(ServerPlayer p,
  List<ItemStack> stacks, MailKind kind, Component subject, String ref) → int` (inventaire avec `instabuild` coupé,
  reste en un courrier). M6 (`exchange.common.ExchangeDelivery`) et M15 (`LootDelivery`) **délèguent** à cette méthode.
- `economy.FortuneRanking.top(MinecraftServer, int n) → List<BalanceEntry>` (M2) : données du classement `fortune`,
  que **M12bis** enregistre (M2 ne nomme jamais `spawn.board`).

### 3.12 Écrans MCEF — plans M0b (socle) et chaque système (pages)
Commun (pas de classe client) :
- `web.WebScreens.declare(String id, String... i18nPrefixes)` (id `[a-z0-9_]{1,32}`, appelé dans chaque `XxxSetup`
  avec des **littéraux**) : chaque écran déclare les préfixes de clés (complets, finissant par « . », ex.
  `"skyzer_beyond.book."`) que sa page reçoit ; une seconde déclaration du même id ajoute ses préfixes ;
  `isDeclared(String id)` ; `WebScreens.i18nPrefixes(String id) : List<String>` = `skyzer_beyond.web.kit.`,
  `skyzer_beyond.web.<id>.` puis les préfixes déclarés. Chaque plan qui ajoute un écran déclare ses préfixes.
- `WebActionRouter.registerOpen(String screen, BiConsumer<ServerPlayer, JsonObject>)` ; une action n'est acceptée que
  pour l'écran ouvert par ce joueur (`web.WebSessions.current(p)`, `pos(p)`) ; préfixe d'action `kit:` réservé ;
  limites : action ≤ 32 768 caractères, état ≤ 262 144 par paquet (plus long : découpé, voir
  « Gros états »), 20 actions/s/joueur.
- `web.WebJson.item(ItemStack)` (`$item`) et `WebJson.text(Component)` (`$text`), résolus côté client.
- `web.WebActionRouter.register(String screen, String action, WebActionHandler h)` ;
  `WebActionHandler.handle(ServerPlayer p, JsonObject payload)` — **le serveur décide** ; payload ≤ 32 Kio.
- Paquets (canal `web`) : `C2SWebAction(screen, action, json)`, `S2CWebOpen(screen, json initial, @Nullable BlockPos)`,
  `S2CWebState(screen, json)`, `S2CWebPatch(screen, json)`, `S2CWebClose(screen)`.
  `web.WebNet.open(ServerPlayer, String screen, JsonObject init, @Nullable BlockPos pos)`,
  `WebNet.push(ServerPlayer, String screen, JsonObject state)`, `WebNet.patch(ServerPlayer, String screen, JsonObject mergePatch)`,
  `WebNet.close(ServerPlayer, String screen)`, `WebNet.openMenu(...)` (écran avec cases).
- **Différences (§16)** : règle — **un état complet à l'ouverture** (`open` / `openMenu`), **des patches ensuite**
  (`WebNet.patch` → `S2CWebPatch`, JSON Merge Patch RFC 7386 : `null` supprime une clé, tableaux remplacés) ;
  `push` (état complet) seulement quand l'essentiel de l'état change. Fusion Java `web.WebJsonMergePatch.apply`
  (test JUnit `WebJsonMergePatchTest` : fusion, suppression par `null`, tableaux remplacés) ; côté page
  `Kit.onPatch(fn)` et `Kit._applyPatch(state, patch)` (même algorithme).
- **Gros états** : `WebNet` coupe seul un état trop long en morceaux (`web.WebParts`, `S2CWebPart`), recollés par le
  client ; rien n'est retiré. `WebNet.push(p, screen, state, String... keep)` laisse à la page les clés nommées sans les
  renvoyer. Le sommaire du livre suit l'ouverture, 1 000 quêtes par tick et par joueur (`chronicles.book.IndexFeed`).
  Preuve à 10 000 quêtes : `ChronicleScaleGameTests`, qui relit les vrais paquets.
- **Suivi des objectifs** : `ChronicleDefinitions` range les quêtes par type et par cible au chargement ;
  `chronicles.TeamView` garde en mémoire les quêtes ouvertes de chaque équipe. Un évènement ne regarde que les quêtes
  qui le concernent ; jamais de boucle sur toutes les quêtes dans un tick.
- Écrans avec cases : le menu (`AbstractContainerMenu`) implémente `web.HybridMenu { String webScreen(); int panelWidth();
  int panelHeight(); List<WebSlotZone> zones(); }`, `record WebSlotZone(String id, int x, int y, int columns, int rows)` ;
  côté client `client.web.HybridWebScreen<M extends AbstractContainerMenu & HybridMenu>` ;
  `client.web.WebScreenRegistry.register(String screen, WebScreenFactory f)` (défaut `PageWebScreen`).
Client :
- `client.web.WebView` (interface sans type MCEF), `client.web.mcef.McefWebView` (seule implémentation),
  `client.web.WebAvailability.isReady()`.
- `client.web.WebScreen` (abstrait, `Screen`) : page `mod://skyzer_beyond/<screen>/index.html`, reçoit l'état,
  renvoie les actions ; `client.web.HybridWebScreen<M extends AbstractContainerMenu>` (vraies cases + page autour,
  zones réservées décrites par le menu).
- `client.web.WebPages` (schéma `mod://skyzer_beyond/` → `assets/skyzer_beyond/html/`, refuse tout le reste),
  `client.web.WebScript.call(String function, JsonElement arg)` (JSON échappé, jamais de concaténation),
  `client.web.ItemIcons` (`mod://skyzer_beyond/icon/<namespace>/<path>[?nbt=<hash>]` → PNG mis en cache),
  `client.web.WebI18n.select(String screen)` : chaînes du fichier `lang` envoyées à la page = `skyzer_beyond.web.kit.*`
  + `skyzer_beyond.web.<screen>.*` + les préfixes déclarés par `WebScreens.declare`, rien d'autre.
- Garde : `WebResourcesTest` (M0b) vérifie que toute clé référencée par une page (attributs `data-i18n` et appels
  `t('…')` de ses `.html`/`.js`) est couverte par un préfixe envoyé à cet écran et existe dans `en_us.json` et `fr_fr.json`.
- Réglages client : écran MCEF `settings` (client seul, sans serveur) ; `client.web.settings.ClientSettings.register(String id,
  ForgeConfigSpec.BooleanValue, String labelKey)` et `register(String id, ForgeConfigSpec.DoubleValue, double min, double max,
  double step, String labelKey)`. Inscrits : `web.scale` (M0b), `screens.loadingAnimations`, `screens.f3Cards` (M10).
  Ouverture : touche `key.skyzer_beyond.settings` (non assignée par défaut) et bouton « Config » de la liste des mods.
- Kit de pages : `assets/skyzer_beyond/html/kit/` (`kit.css`, `kit.js`, police Cinzel OFL, `avatar.js`, `frames.css`) ;
  chaque écran a son dossier `html/<screen>/`.
- Avatars (M0b) : route `mod://skyzer_beyond/avatar/<32 hex>.png` (`client.web.WebPages.Route.Avatar(UUID)`, permise par
  `WebPages.isAllowed`, servie par `SkyzerSchemeFactory` → `client.web.mcef.AvatarResourceHandler`) ; l'image vient d'un
  fournisseur enregistrable `client.web.WebAvatars.setProvider(Function<UUID, byte[]>)` (PNG transparent sans fournisseur),
  fourni par **M8** : `client.profile.AvatarIcons.png(UUID)`. Pages : `kit/avatar.js` (`Kit.renderAvatar({uuid, frame, name},
  size)` : uuid validé `[0-9a-f]{32}`, DOM par `createElement`, classe de cadre seulement si elle est dans
  `Kit.AVATAR_FRAMES`) et `kit/frames.css` (`.avatar-frame`, `img.avatar`, une règle `.frame-<id>` par cadre, ajoutée par M8).
- Si MCEF n'est pas prêt : `client.web.WebUnavailableScreen` (message natif minimal, §14 bis).

### 3.13 Livre des Chroniques (hub) — plan M7
- `chronicles.book.BookTabs.register(String id, String screen, int order)` : onglet du livre (Chroniques, Contrats
  M8, Ordres M6, Codex M9, Annuaire M6, Courrier M6, Connexion M9). Le livre est l'écran MCEF `book`.
- Ajouts M7 : `record BookTab(String id, String screen, int order)`, `static List<BookTab> tabs()`,
  `static void openTab(ServerPlayer, String id)`, `static JsonObject decorate(ServerPlayer, String screen, JsonObject init)`,
  `static BiConsumer<ServerPlayer, JsonObject> pageOpener(String screen)`. Un onglet s'ouvre par l'action réservée
  `kit:open` → ouvreur `WebActionRouter.registerOpen` du système propriétaire de l'écran.
- Ordres des onglets : chronicles 0, contracts 10, codex 20, orders 30, etals 50, mail 60, daily 70.
- Règle : **tout écran qui affiche la barre `BookTabs` déclare le préfixe `skyzer_beyond.book.tab.`** dans son
  `WebScreens.declare(...)` (libellés des onglets ; garde `WebResourcesTest`).
- Autres contrats M7 : `chronicles.model.LocalizedText` (texte bilingue des données, consommé par M8, M9, M14, M15,
  M17 ; distinct de `shop.catalog.CatalogText` de M4), `client.toast.SkyzerToast.show(SkyzerToast.Kind, Component,
  Component, ItemStack)` (client seulement ; `Kind` : `QUEST`, `CONTRACT`, `CODEX`, `DAILY`),
  `ChroniclesService.completeCommandObjective(ServerPlayer, String questId, String objectiveId)`,
  `ChronicleRepository.reload()` → `LoadReport`.

### 3.14 Zones protégées — plan M12bis (§14 quater)
- `protection.zone.ZoneService.get(MinecraftServer)` : `Optional<Zone> at(ResourceKey<Level> dim, BlockPos pos)`,
  `boolean isProtected(Level level, BlockPos pos)`, `void put(Zone)`, `void remove(String id)`.
- `protection.zone.Zone` (record) : `String id`, `ResourceKey<Level> dim`, `BoundingBox box`, `Set<ZoneFlag> flags`.
- `ZoneFlag` : `NO_PVP`, `NO_BUILD`, `NO_EXPLOSION`, `NO_FIRE_SPREAD`, `NO_FLUID_INFLOW`, `NO_HOSTILE_SPAWN`,
  `REPEL_HOSTILES`, `NO_HOSTILE_TARGET`, `STOP_PROJECTILES`, `NO_CLAIM`, `NO_ETAL`.
- Contournement : `skyzer_beyond.spawn.bypass` (sauf `NO_ETAL`, jamais contournable).
- M6 refuse l'Étal dans **toute** zone (`at(dim, pos).isPresent()`, cahier §9.2).

### 3.15 Structures `.schem` — plan M12bis
- `schem.SchemReader.read(InputStream in)` → `SchemFile` (Sponge v2 et v3).
- `schem.SchemFile` : taille, `offset`, palette, `BlockState stateAt(int x, int y, int z)`, block entities,
  entités, métadonnées.
- `schem.SchemPlacer.place(ServerLevel level, SchemFile file, BlockPos origin, PlaceSettings settings)` →
  `PlacementTask` (pose répartie sur plusieurs ticks, `boolean done()`, `CompletableFuture<Void> future()`).
- `schem.PlaceSettings` : `Rotation`, `Mirror`, `TerrainMode` (`BURIED`, `BEARD`, `ENCAPSULATED`, `NONE`),
  `Map<BlockPos, Consumer<ServerLevel>> markers` (remplacement des lodestones).
- `schem.SchemStructure` : type de structure de génération qui pose un ou plusieurs `.schem` (`data/.../worldgen`).
- Marqueurs nommés : `schem.SchemMarkers.register(String type, SchemMarkerHandler h)` (un second `register` du même type lève `IllegalStateException`), `SchemMarkers.isRegistered(String type) : boolean`,
  `interface SchemMarkerHandler { void apply(WorldGenLevel, BlockPos worldPos, Rotation, CompoundTag data, RandomSource); }`
  (métadonnées `SkyzerMarqueurs` du `.schem`). Poignées : M13 `loot_chest`, `sentinel` ; M15 `arena_core`.
- Fichiers : `assets/skyzer_beyond/schem/<nom>.schem` (sous-dossiers `ruins/`, `moon/`, `city/`), surcharge possible
  dans `config/skyzer_beyond/schem/` (`SchemLibrary.get`). Outil Python partagé (propriétaire **M13** Tâche 5) :
  `structures/outils_communs/rendu_lib.py` + `structures/spawn/outils/rendu.py --gen <module>`.
- Bloc absent → bloc de repli configurable + un seul avertissement par id (§14 quater).

### 3.16 Événements du monde, classements, rumeurs — plan M12bis
- `spawn.event.WorldEventRegistry.register(WorldEventType type)` ; `WorldEventType` : `String id`,
  `ResourceKey<Level> dimension`, `void start(ServerLevel)`, `boolean running()`, `long nextStartTick()`.
  `WorldEventRegistry.statuses()` pour le Pylône et les rumeurs ; `/skz event start <id>`. Types fournis par M16
  (`meteor_shower`) et M17 (`frost_storm`, `resonance`).
- `spawn.board.Leaderboards.register(String id, LeaderboardProvider p)` ; `LeaderboardProvider.top(MinecraftServer, int n)`
  → `List<LeaderboardEntry(UUID, String name, long value)>`. `Leaderboards.register(String, LeaderboardProvider,
  ValueFormat)` avec `spawn.board.Leaderboards.ValueFormat { NUMBER, MONEY, DATE }` (imbriquée ; forme à deux
  arguments = `NUMBER`). Enregistrés par : M12bis `fortune` (`MONEY`, données de `economy.FortuneRanking`), M8
  `contracts_week`, `contracts_total` (`NUMBER`), M15 `guardian_<ordre>` (`DATE`), M17 `final_boss` (`DATE`).
- `spawn.tavern.RumorSources.register(RumorSource s)`, `interface RumorSource { String id(); List<Rumor>
  rumors(ServerLevel spawnLevel, BlockPos boardPos, RandomSource random); }` ; fournis par M13 (ruine la plus proche),
  M15 (Gardien invaincu), M12bis (prochain événement).
- Page d'accueil (M12bis) : bouton « Entrer dans l'Acte I » = `kit:open {"screen":"book"}`, affiché seulement si
  `WebScreens.isDeclared("book")` ; ouverture à `sceau.SceauAuthenticatedEvent`.

### 3.17 Contenu du monde — plans M13 à M17
- `world.SkyzerMaterials` (M13) : Sève cristallisée, Fusionite (minerai, brute, raffinée), tags `forge:ores/…`,
  `forge:gems/…`, `forge:raw_materials/…`, `forge:ingots/…`.
- `world.entity.SkyzerGeoEntity` et `world.entity.ai.TickThrottle` : propriétaire **M12bis Tâche 16** (premier plan
  qui a besoin d'une entité GeckoLib, le Fantôme de la taverne) ; base GeckoLib commune, IA sans recherche de chemin
  à chaque tick. M13 Tâche 4 vérifie seulement leur présence ; M13 à M17 les étendent.
- Tags de structures (propriétaire **M13**) : `skyzer_beyond:ruins*`, `skyzer_beyond:guardian_complexes*` ; entités
  `sentinel_*` ; `public abstract class world.sentinel.SentinelBase extends SkyzerGeoEntity` (M17 l'étend).
- `world.ruin.RuinPillagedEvent(ServerLevel, RuinKey, ServerPlayer)` (M13) ; `world.ruin.RuinRestoredEvent(ServerLevel,
  BoundingBox, ResourceLocation, ServerPlayer)` (M14).
- `world.guardian.GuardianFight` (M15 Tâche 2) : `GuardianFight(LivingEntity boss, FightSettings settings)`,
  `tick(ServerLevel, BlockPos center)`, `adjustIncomingDamage(DamageSource, float)`, `adjustOutgoingDamage(float)`,
  `players()`, `participants()`, `List<UUID> finish(ServerLevel)`, `discard()`, `static @Nullable GuardianFight of(Entity)` ;
  `record FightSettings(Component title, BossEvent.BossBarColor color, double radius, ScalingRule scaling,
  double minDamageShare, @Nullable ResourceLocation lootTable, BiFunction<ServerPlayer, RandomSource, List<ItemStack>> extraLoot)` ;
  `record ScalingRule(double hpPerExtraPlayer, double damagePerExtraPlayer, int maxPlayers)` ;
  `LootDelivery.give(MinecraftServer, UUID, List<ItemStack>, Component)`. Réutilisé par M14 (mini-boss) et M17.
- `codex.CodexItems.fragment(String collection, int index) → ItemStack` (M9 ; index à partir de **0**). Collections :
  fichiers `defaults/skyzer_beyond/codex/<id>.json` (format M9), chacune avec 4 familles de récompenses. Règles de butin
  à fragments : `defaults/skyzer_beyond/codex_loot.json` (M9) — seule la **première** règle qui correspond s'applique,
  les règles ajoutées par M13 (complexes), M16 (`moon_outpost`), M17 (`city_ruin`) vont **avant** la règle générale.
- Boussole de Résonance : objet `resonance_compass` et `codex.ResonanceLocator { Optional<GlobalPos> locate(ServerPlayer,
  ItemStack, String filter); default List<String> filters(); }` + `ResonanceCompass.setLocator(ResonanceLocator)` (M9) ;
  seul localisateur : `GuardianResonanceLocator` (M15, filtres `all`, `seve`, `engrenage`, `etoiles`).
- `fusion.FusionRecipe` (M15), type de recette `skyzer_beyond:fusion`, catégorie JEI dans `client.compat.jei`.
- Améliorations de Messager (M5) : `messenger.upgrade.MessengerUpgrades.register(Supplier<? extends Item>, UpgradeEffect)`,
  `record UpgradeEffect(UpgradeKind kind, int level, ToDoubleFunction<UpgradeSettings> amount)`,
  `enum UpgradeKind { SPEED, CARGO, SWARM, DIM_JUMP }`, `record UpgradeSettings(...)` ; M15 y ajoute les ultimes
  (niveau 4) via `UltimateUpgrades.register()`.
- `space.equipment.SpaceEquipment` (M16) : capability joueur (emplacements de l'Équipement spatial),
  `static Optional<SpaceEquipment> of(Player)` ; `space.system.SkyzerDimensions` (clés) et
  `space.equipment.ThermalProtection.coldLevel(Player)` (0-3), consommés par M17.
- Fusée tier 5 (M16) : **sous-classe** `space.rocket.SkyzerRocket extends Rocket` d'Ad Astra 1.15.21 (+
  `SkyzerRocketItem extends RocketItem`) : `ROCKET_TO_PROPERTIES` d'Ad Astra est immuable, on ne l'étend pas.

### 3.19 Équipages — plan M18 (`CAHIER_EQUIPAGES_DOMAINES.md` E3)
- `crew.CrewService.get(MinecraftServer)` (`SavedData` `crews`) : `Optional<Crew> of(UUID player)`, `byId(UUID)`,
  `byName(String)` (casse et accents ignorés), `Collection<Crew> all()`, `boolean can(UUID player, CrewRight)` ;
  opérations (`found`, `invite`, `accept`, `leave`, `kick`, `promote`, `transfer`, `dissolve`, `deposit`, `withdraw`,
  `ally`…) → `CrewResult` (clé de message, succès ou non). Toute vérification de droit est **dans le service**.
- `crew.CrewIndex` : instantané lisible hors du fil serveur (tourelles, SecurityCraft) : `static @Nullable UUID
  crewOf(UUID player)`, `static boolean sameCrew(UUID, UUID)`, `static boolean allied(UUID, UUID)` (joueurs).
- `crew.CrewRank` : `RECRUIT` < `MEMBER` < `SECOND` < `CAPTAIN`. `crew.CrewRight` : `OPEN`, `BUILD`, `DEPOSIT`, `WITHDRAW`,
  `INVITE`, `KICK`, `DOMAIN`, `MANAGE`. Le Capitaine a tous les droits, sans exception réglable.
- `crew.Crest(shape, pattern, primary, secondary)` : deux noms de dessin et deux couleurs RVB. `crew.crest.CrestLibrary` (`SERVER`,
  `CLIENT`) : dessins du mod et du pack, `checked(Crest)` ramène un dessin disparu à l'hexagone ; `CrestNet` envoie ceux du pack.
  Côté client : `client.web.CrestImages.texture(Crest)` (dessin natif) et `Kit.crest(blason, taille)` (pages).
- `crew.CrewEvent` (bus Forge) : `crew()`, `kind()` (`FOUNDED`, `JOINED`, `LEFT`, `DISSOLVED`, `CHANGED`), `@Nullable player()` ;
  posté **après** la mise à jour des données, dans le même appel.
- `crew.CrewTeamResolver` est la source de `TeamResolvers.active()` si `crew.enabled` ; sinon FTB Teams, sinon par joueur.
- Caisse : `EconomyService.openShared(UUID, String)`, `renameShared`, `closeShared`, `isShared(UUID)` ; un compte partagé
  n'apparaît ni dans `top`, ni dans `findByName`, ni dans `knownNames`. `TxType` : `CREW`, `DOMAIN`, `RENT` ajoutés à la fin.
- Chroniques : `ChroniclesService.foundTeam(UUID founder, UUID team)`, `joinTeam(UUID player, UUID team)`,
  `leaveTeam(UUID player, UUID team)`, `dropTeam(UUID team)`.

### 3.20 Domaines — plans M19 et M20 (E4 à E7)
- `domain.DomainService.get(MinecraftServer)` (`SavedData` `domains`) : seul à modifier un Domaine ; `all()`, `byId(UUID)`,
  `of(DomainOwner)`, `homesOf(UUID player)`, `atBeacon(ServerLevel, BlockPos)`, `ownerFor(ServerPlayer, boolean crew)`.
  Toute opération rend un `DomainResult` (clé `skyzer_beyond.domain.ui.msg.*`) ; les prix montrés au joueur repassent en
  paramètre (`expected`) : s'ils ont changé, rien ne se fait.
- `domain.DomainIndex.at(ResourceKey<Level>, int chunkX, int chunkZ)` → `@Nullable Domain` : lecture directe, sûre hors du
  fil serveur, coût indépendant du nombre de Domaines.
- `domain.DomainAction` : `BUILD`, `INTERACT`, `CONTAINER`, `ENTITY`, `ITEM`. `domain.DomainRules` : règles pures (JUnit).
- `protection.guard.TerrainGuard` : **point d'entrée unique** des écouteurs et des mixins, zones du serveur d'abord, Domaine
  ensuite, Parcelle prise avant son Domaine : `allows(LevelReader, BlockPos, Actor, DomainAction)`, `machine(LevelReader, BlockPos
  from, BlockPos to, DomainAction, String source)` ; `Actor.of(Entity)`, `Actor.machine(Level, BlockPos, String source)`.
  Ajouter un cas = appeler `TerrainGuard`, jamais relire les Domaines soi-même.
- `protection.guard.MachineScope` : la machine en train d'agir, posée autour de son tick par un mixin de `mixin.bridge` ; ce
  qu'elle fait plus loin se juge depuis sa place. `ModBridge` : lecture prudente des champs d'un mod.
- **Temps** : `DomainService.clock()` n'avance que serveur allumé ; entretien, baux et sursis ne lisent qu'elle.
  `pass(long millis)` le fait avancer dans les essais. `UpkeepRules` et `Plot.next(long)` : règles pures (JUnit).
- `domain.DomainUpkeep` (étapes, chunk libéré par jour, avance), `DomainUpgrades` (achat, choix des chunks, visite),
  `DomainPlots` (Parcelles : créer, offrir, signer, quitter), `DomainLoader` (Ancrage : seul à poser des tickets, jetés et
  reposés à chaque démarrage), `DomainWatch` (alerte et registre). `Domain.active(Upgrade)` vaut 0 quand l'entretien est
  suspendu : l'employer, jamais `level(Upgrade)`, pour un effet.
- Écrans `domain` et `parcelle` ; annonces dans l'annuaire des Étals (`PlotJson.announcements`).
- `essentials.rtp.ClaimCheck.current()` interroge les Domaines **et** FTB Chunks tant que celui-ci est présent.
- Ponts : `compat.securitycraft`, `compat.taczturrets`, `compat.tacz`, `compat.xaero` (coéquipiers), `client.compat.xaero`
  (Domaines colorés), `mixin.bridge` (Create, Botania, Mekanism… ; tous `require = 0` : une version inattendue coûte un pont, pas
  le démarrage).

### 3.21 Entrepôt — plan M22 (`CAHIER_ENTREPOT.md`)

Paquet `warehouse` (serveur) et `client.warehouse` (dessin). **Le serveur calcule, le client dessine** : un robot n'est pas
une entité, c'est un `Porter` dans la sauvegarde `warehouse` ; le client reçoit son trajet daté et l'interpole.

| Classe | Rôle |
|---|---|
| `ItemKey` | un type d'objet (id + NBT) ; `token()` est son nom vers les pages |
| `WarehouseService` | registre des blocs, réseaux, réservations, demandes, pas des robots |
| `net.WarehouseNet` / `NetBuilder` | réseau de données, recalculé seulement après un changement de bloc |
| `rail.RailMap` | rails et desserte par colonne (16 blocs de haut) |
| `porter.MotionPlanner` | mouvement pur : freiner, pivoter à l'arrêt, replier le mât avant de rouler |
| `trip.Trip` | tournée : prendre, poser, dans l'ordre du trajet |
| `journal.Ledger` / `StoreLog` | mouvements numérotés, écrits des deux côtés |

Règles à garder :
- **Un objet n'est qu'à un endroit.** Tout passage entre un bloc et un robot est un mouvement numéroté, noté dans la
  sauvegarde des robots **et** dans le bloc. Au chargement du chunk, le côté en retard rejoue ce qui lui manque. Un
  mouvement ne s'oublie qu'une fois connu des deux fichiers **sur le disque**.
- Un nouveau bloc de stockage hérite de `WarehouseBlockEntity` et passe par ce journal, jamais par un transfert direct.
- Une main ou une demande ne prend jamais un objet ou une place promis (`WarehouseService.handExtract`, `handInsert`).
- Droits : `WarehouseAccess.may(joueur, bloc)`, à l'ouverture **et** à chaque action.
- Un rack plein garde son contenu en objet, sans limite de transport ; il n'entre dans aucun autre contenant.
- Textures et modèles : `tools/art/m22_entrepot.py` ; aperçu sans lancer le jeu : `tools/art/voir_modeles.py`.
- **Sons** : tous fabriqués par `tools/son/entrepot.py` (aucun échantillon), qui écrit aussi `sounds.json` et les sous-titres ;
  ne pas les retoucher à la main. Un nouveau son s'ajoute dans `WarehouseSounds` et dans ce script.
- Un son d'Entrepôt porte le préfixe `warehouse.` : `SoundVolumeMixin` lui applique le curseur « robots », ou le curseur
  « alertes » s'il est dans `WarehouseSounds.ALERTS`. Curseurs dans Options → Musique et sons (`WarehouseVolumes`), valeurs
  dans `WarehouseClientConfig`. Un bruit qui dure et se déplace passe par `client.sound.FollowingLoop`.
- Prévenir un joueur : `WarehouseService.alert` (paquet `S2CAlert`, message court plus son), jamais la barre d'action.

### 3.18 Autres contrats entre plans
| Contrat | Propriétaire | Consommateurs |
|---|---|---|
| `sceau.SceauAuthenticatedEvent(ServerPlayer, boolean sceauActive, boolean isNewAccount, boolean viaSession)` : `getPlayer()`, `sceauActive()`, `isNewAccount()`, `viaSession()` ; posté aussi Sceau inactif. **Seul** signal « joueur réellement entré » (jamais `PlayerLoggedInEvent`) | M1 | M3 (kit de départ), M7, M8, M9 (connexion), M12bis (accueil), M17 |
| `gametest.TestPlayers.join(GameTestHelper, String)`, `op`, `leaveAll` | M0a | tous ; M3 ajoute `leave(ServerPlayer)`, `systemMessages(ServerPlayer)` |
| `core.text.LangParityTest` (parité `en_us`/`fr_fr`) | M0a | tous (aucun second test) |
| `core.command.SkzRoot.literal()` | M0a | tous les `/skz <sous>` |
| `core.text.Durations` ; `essentials.IgnoreService` ; `PlayerRecords` ; `EriniumCommandMapping` | M3 | M6, M12 |
| `essentials.teleport.TeleportService.start(ServerPlayer, TeleportTarget, String cooldownKey, boolean cancelOnMove) → boolean`, `record TeleportTarget(ResourceKey<Level>, Vec3, float, float)` | M3 | M12bis (Arche) |
| `essentials.warp.WarpService` / `Warp` / `WarpScreen.open(p, pos)` ; `essentials.kit.KitService` / `KitScreens.open(p, pos)` | M3 | M12bis |
| `essentials.world.BroadcastEvent` (`message()`, `senderName()`, `gameTime()`) | M3 | M12bis (Pylône) |
| `essentials.rtp.ClaimCheck.current().isClaimed(ResourceKey<Level>, ChunkPos)` (FTB Chunks derrière `isLoaded`) | M3 | M16, M17 |
| `shop.ShopService` (`setBuybackPricer`, `setTrendProvider`, `buybackArticle`, `catalog()`), `BuybackPricer`, `enum Trend`, `TrendProvider`, `Article`, `CartLine` ; `messenger.MessengerService` (`placeOrder`, `ship`, `setCaps`, `statusOf`, `queueSize`, `freeMessengers`, `takePendingDelivery`, `addArrivalListener`, `flightsOf(UUID, long now)` : vols en l'air seulement, jamais null), commande staff `/skz messenger chunks` (aucun chunk forcé), `record TerminalCaps(int messengers, int cargoStacks, double speedMultiplier, int interDimPercent)` | M4 | M5, M10 |
| `market.LivingMarket implements BuybackPricer, TrendProvider` ; `messenger.auto.TerminalApi` (OC2R) | M5 | M10, M15 |
| `messenger.upgrade.MessengerUpgrades.register(Supplier<? extends Item>, UpgradeEffect)` (améliorations ultimes), `messenger.auto.AbstractAutoTerminalBlockEntity` ; `AbstractTerminalBlockEntity.allowComputer()` ; `MessengerService.ArrivalListener.onSaleArrived(UUID terminalId, UUID owner, SaleResult, long now)` | M5 | M10, M15 |
| `contracts.ContractService.get(server).summary(UUID) → ContractSummary(int active, int completedToday, int completedWeek)` : **lecture seule** (aucun tirage, rien de marqué dirty) ; `contracts.category.ContractCategory`, `DrawContext`, `ContractDraft`, `ContractCategories.register` ; `TitleService` (`unlock`, `unlocked`, `setActive`, `activeTitle`), `CosmeticService` ; `titles.json` | M8 | M9, M10, M14, M15, M17 |
| `debug.DebugSummaryProviders` (+ fournisseurs `balance`, `messengers_in_flight`, `contracts_active`) | M10 | — |
| `web.WebScreen.onPageMessage(String, JsonObject)` (surchargeable), `pagePainted()`, `drawUnpaintedBackground(GuiGraphics)` ; `WebPageHost.painted()`, `WebPageHost.close()` (`kit:close` envoyé seulement si une connexion existe) | M0b | M10 (accueil), M0b (écran `settings`) |
| `client.web.settings.ClientSettings.register(...)` (réglages client de l'écran `settings`) | M0b | M10 |
| `exchange.common.ExchangeDelivery` (délègue à `ItemDelivery.giveOrMail`) | M6 | — |
| `contracts.profile.AvatarJson.of(...)` → `{uuid, frame, name}` (objet lu par `Kit.renderAvatar`) ; `client.profile.AvatarIcons` (`png(UUID)`, enregistré par `WebAvatars.setProvider`) | M8 | M6, M12bis |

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
| M18 | `2026-12-26-m18-equipages.md` | Équipages (E3) |
| M19 | `2026-12-26-m19-domaines-protection.md` | Domaines : acquérir et protéger (E4.1-E4.3, E5, E10) |
| M20 | `2026-12-26-m20-domaines-vie.md` | Domaines : entretien, améliorations, Parcelles, Xaero (E4.4-E4.6, E6, E7.2) |
| M21 | `2026-12-26-m21-retrait-ftb.md` | retrait de FTB du pack (E2.1, E12) |
| M22 | `2026-12-27-m22-entrepot-premier-trajet.md` | Entrepôt : racks, rails, câbles, Garage, Hub, premier robot |
| M23 | `2026-12-27-m23-entrepot-plusieurs-robots.md` | Entrepôt : plusieurs Porteurs, étages, paliers, zones, Panneau |
| M24 | `2026-12-27-m24-entrepot-ranger.md` | Entrepôt : Casier, compacteur, tri, ports, Vigie, façades, mode construction |

L'ordre d'exécution est libre (§19) sauf dépendances : chaque plan les liste dans son en-tête. **Ordre recommandé**
(aucun plan n'y consomme un contrat d'un plan placé après lui ; une classe partagée a **un** propriétaire, jamais
« le premier plan exécuté ») :

M0a → M0b → M1 → M2 → M3 → M12bis → M4 → M5 → M7 → M6 → M8 → M9 → M10 → M11 → M12 → M13 → M15 → M14 → M16 → M17 → M18 → M19 → M20 → M21 → M22 → M23 → M24

Raisons des écarts à l'ordre numérique : M12bis tôt (propriétaire de `SkyzerGeoEntity`, `TickThrottle`, zones,
classements, `.schem`) ; M7 avant M6 (M6 ouvre ses onglets par `BookTabs`) ; M15 avant M14 (M14 réutilise
`GuardianFight`). Index détaillé : `docs/superpowers/plans/README.md`.

## 5. Vérification (commune à tous les plans)

- `./gradlew build` (compile + JUnit + `IsolationTest`) avant chaque commit.
- **Commit puis `git push origin master` après chaque tâche vérifiée** (dépôt public `origin`,
  `https://github.com/JLSkyzer/skyzer-adventure-beyond`) : seulement les fichiers de la tâche (`git status` avant),
  message en français, jamais de secret, de jar ni d'asset extrait d'un autre mod.
- Logique serveur : GameTests (`./gradlew runGameTestServer`).
- **Aucun** système n'est « terminé » sans `runServer` (et `runClient` s'il affiche quelque chose) et les critères
  du §18 concernés vérifiés en jeu. Tout lancement de Minecraft suit `docs/LANCER.md` (verrou partagé).
- Mesures de performance : uniquement mesurées (Spark ou `/forge tps`), jamais supposées (§17).
- Visuels (textures, modèles, `.schem`) : produits par l'agent avec Blockbench (skills `blockbench-*`) ou
  `structures/spawn/outils/`, **aperçu validé par Killian avant intégration** (§0.2 bis, CLAUDE.md).
