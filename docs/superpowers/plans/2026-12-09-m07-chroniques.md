# M7 — Chroniques (quêtes principales) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Livrer le moteur des Chroniques (§10) : définitions JSON, progression par équipe FTB Teams (ou par joueur), récompenses réclamées par joueur, tous les objectifs et récompenses du cahier, Actes I-III guidés, éditeur staff MCEF, livre « Chroniques » hub MCEF avec onglets, toast natif, chapitre d'introduction de démonstration.

**Architecture:** Paquet `fr.eriniumgroup.skyzer.chronicles` (modèle pur + codecs, dépôt JSON, `SavedData` de progression, trackers d'objectifs sur le bus Forge, commandes, gestionnaires d'actions web), intégration FTB Teams isolée dans `compat.ftbteams`, client dans `client.chronicles` et `client.toast`. Toute décision est prise côté serveur ; les pages `book` et `chronicles_editor` n'envoient que des intentions par `C2SWebAction`.

**Tech Stack:** Forge 47.4.20 (MC 1.20.1, mappings officiels, Java 17), DFU `Codec`, `SavedData`, MCEF 2.1.6 via le socle M0b, FTB Teams 2001.3.2 (optionnel), JUnit 5, GameTests Forge.

**Spec:** `CAHIER_DES_CHARGES.md` §10 (et §0.3, §2.1, §3.2, §14 bis, §15, §16, §17) ; contrat `docs/ARCHITECTURE.md` §3.10, §3.11, §3.12, §3.13.

**Dépendances :** M0a (`SkyzerServerConfig`, `DataDir`, `ModRegistries`, `SkyzerNetwork`/`PacketRegistrar`/`Guard`, `JsonFiles`/`AtomicFiles`/`SkyzerData`/`SaveOnStop`, `Perms`/`SkyzerPermissions`, `Texts`, `ActProvider`, `ReputationService`), M0b (`WebNet`, `WebActionRouter`, `WebScreen`, `WebPages`, `ItemIcons`, `WebI18n`, kit `html/kit/`), M2 (`economy.reward.Reward`, `RewardTypes.register`, `RewardGranter.grant`, types `item`, `loot_table`, `eclats`, `xp`, `command`). Les types de récompense `reputation`, `title` (M8) et `codex_fragment` (M9) s'utilisent dans les quêtes dès que ces plans sont exécutés (aucun code M7 ne les nomme).

**Critères §18 :** 25, 26 (et la part « Chroniques » de 37, 40).

## Global Constraints

- Minecraft **1.20.1**, Forge **47.4.20**, Java 17, mappings `official` ; ne pas compiler contre plus récent.
- `mod_id` `skyzer_beyond`, paquet `fr.eriniumgroup.skyzer` ; identifiants de code en anglais, commentaires/Javadoc/commits en français.
- **Contenu écrit de zéro**, rangé par **Actes** (I. L'Éveil de la Sève, II. Le Règne de l'Engrenage, III. La Fusion des Étoiles) ; **guidé, pas bloquant** : aucun mod ni dimension n'est verrouillé (§10.1, §3.2).
- Progression **par équipe FTB Teams** (un joueur seul est sa propre équipe) ; récompenses **par joueur** (chacun réclame la sienne) (§10.1). FTB Teams optionnel : code dans `compat.ftbteams`, chargé derrière `ModList.get().isLoaded("ftbteams")` (§2.1).
- Définitions dans `config/skyzer_beyond/chronicles/` : `chapters/<id>/chapter.json`, `chapters/<id>/quests/<id>.json`, `reward_tables/<id>.json` (§10.2) ; progression dans une `SavedData` (§10.2, §15).
- Tout JSON invalide est signalé dans les logs et ignoré **sans écraser** le fichier ni effacer les données (§15).
- Tous les écrans ouverts passent par MCEF (pages `mod://skyzer_beyond/` seulement, aucune ressource distante, aucun script construit par concaténation de texte venu d'un joueur) ; toasts natifs (§14 bis).
- Tout texte visible par clé `en_us.json` + `fr_fr.json` (clés `skyzer_beyond.chronicles.*`) ; le contenu des quêtes est bilingue dans ses JSON (voir `LocalizedText`).
- Serveur autoritaire : chaque `C2SWebAction` est validée (permission, existence, bornes, taille ≤ 32 Kio) ; les faux joueurs (`Guard.realPlayer` faux) ne font jamais progresser un objectif (§16).
- Persistance : `SavedData` + `JsonFiles`/`AtomicFiles` (écriture atomique). `SaveOnStop` (M0a) ne force pas l'écriture : il marque les `SavedData` sales pour la dernière sauvegarde du jeu ; chaque `SavedData` doit donc rester cohérente à tout instant (`setDirty()` dans la même opération que la modification) (§16, §5.5).
- **Contrat M0a/M0b à jour (2026-12-09)** : sous-commandes ajoutées à `core.command.SkzRoot.literal()` dans notre propre `RegisterCommandsEvent`, jamais de racine `skz` à nous ; fichiers d'exemple dans `src/main/resources/defaults/skyzer_beyond/<chemin>` **et** une ligne par fichier dans `defaults/skyzer_beyond/index.txt` (copiés par `DataDir.installDefaults()`, jamais écrasés) ; chaque écran déclaré par `WebScreens.declare(String id, String... i18nPrefixes)` dans `ChroniclesSetup`, avec les préfixes de clés (complets, finissant par « . ») que sa page reçoit (`client.web.WebI18n.select(screen)` envoie `skyzer_beyond.web.kit.*`, `skyzer_beyond.web.<écran>.*` et ces préfixes ; `WebResourcesTest` de M0b vérifie que toute clé d'une page est couverte et existe en `en_us` et `fr_fr`) ; état complet à l'ouverture (`WebNet.open`), **différences ensuite** par `WebNet.patch(ServerPlayer, String screen, JsonObject mergePatch)` (JSON Merge Patch RFC 7386, paquet `S2CWebPatch`, côté page `Kit.onPatch(fn)`) ; une action n'est acceptée que pour l'écran ouvert par **ce** joueur (`WebSessions.current(p)`) ; objets et textes envoyés aux pages par `WebJson.item(ItemStack)` / `WebJson.text(Component)` ; limites : action ≤ 32 768 caractères, état ≤ 262 144, 20 actions/s/joueur.
- Aucune classe `net.minecraft.client.*` hors `client.*` (garde `IsolationTest`).
- Couleurs de la DA (`LORE_ET_DA.md`) : panneau `#0d1117` (~92 %), bordure `#21262d`, ornement `#c9850a` / `#FAC775`, Sève `#1D9E75`/`#34d399`, Engrenage `#fb923c`/`#fbbf24`, Étoiles `#a855f7`/`#38bdf8`, texte secondaire `#8b949e`, erreur `#ef4444`.
- Interrupteur `chronicles.enabled` (§15) : à `false`, le système est **inerte** sans rien effacer (effet exact : tâche 5).
- Lancement de Minecraft uniquement par le verrou de `docs/LANCER.md`.
- **Git** : dépôt public `origin` (`https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : chaque étape « Commit » est suivie de `git push origin master` (commit puis push après chaque tâche vérifiée).

## Review Focus

1. **Quête cachée qui fuit** : une quête `hidden_until_unlocked` encore verrouillée ne doit apparaître nulle part côté client (ni dans le JSON du livre, ni comme extrémité d'un lien de dépendance, ni dans le compte des quêtes du chapitre). Test : `bookJsonOmitsLockedHiddenQuestAndItsLinks` (tâche 10).
2. **Faux joueurs et objectifs** : un déployeur Create qui tue, pose, casse ou crafte ne fait progresser aucune équipe. Test : `fakePlayerKillDoesNotProgress` (tâche 8).
3. **Changement d'équipe et double réclamation** : un joueur qui a réclamé une quête dans l'équipe A puis rejoint l'équipe B où la même quête est finie ne peut pas la réclamer une seconde fois. Test : `claimIsPerPlayerAcrossTeams` (tâche 7).
4. **Deux membres du staff éditent la même quête** : la seconde sauvegarde fondée sur une révision périmée est refusée avec un message, rien n'est perdu en silence. Test : `staleRevisionIsRejected` (tâche 12).
5. **Fichier édité à la main et cassé** : le chapitre fautif est ignoré (log), les autres chargent, et l'éditeur refuse d'écrire par-dessus ce fichier tant qu'il n'est pas réparé. Test : `brokenChapterIsSkippedAndNeverOverwritten` (tâche 5).

## Écarts au contrat (ARCHITECTURE.md) — à signaler

- **Ajouts (pas de modification de signature)** :
  - `chronicles.book.BookTabs` : en plus de `register(String id, String screen, int order)` (contrat), `static List<BookTab> tabs()`, `static void openTab(ServerPlayer p, String id)` et `static JsonObject decorate(ServerPlayer p, String screen, JsonObject init)` (ajoute `bookTabs` et `activeTab` à l'état initial d'un écran d'onglet). Mécanisme d'ouverture des onglets (contrat pour M6, M8, M9) : `BookTabs.register(id, screen, order)` ne fait qu'**inscrire** l'onglet ; un clic sur un onglet envoie l'action réservée `kit:open` pour l'écran cible, que le routeur de M0b transmet à l'**ouvreur** `WebActionRouter.registerOpen(screen, BiConsumer<ServerPlayer, JsonObject>)` **enregistré par le système propriétaire de l'écran** (une page pure : `BookTabs.pageOpener(screen)` ; un écran à cases : son propre ouvreur qui appelle `WebNet.openMenu(...)` — cas du Courrier de M6, `MailScreens.open`, et de `OrderScreens.open`, ouverture de `etals`). Tout ouvreur d'onglet passe son état initial par `BookTabs.decorate(p, screen, init)` pour que la barre d'onglets s'affiche. Ajouts : `static BiConsumer<ServerPlayer, JsonObject> BookTabs.pageOpener(String screen)` = `(p, payload) -> WebNet.open(p, screen, decorate(p, screen, new JsonObject()), null)` (la page demande ensuite son état par l'action `init` que le système enregistre) ; à `ServerStartedEvent`, `BookTabs` journalise en erreur tout onglet dont l'écran n'est pas déclaré (`WebScreens.isDeclared`) **ou dont les préfixes déclarés ne couvrent pas `skyzer_beyond.book.tab.`** (`WebScreens.i18nPrefixes(screen)`).
  - **Préfixes i18n des écrans d'onglet (contrat pour M6, M8, M9)** : tout écran qui affiche la barre `BookTabs` (c'est-à-dire dont l'état passe par `BookTabs.decorate`) déclare le préfixe `skyzer_beyond.book.tab.` dans `WebScreens.declare(screen, …, "skyzer_beyond.book.tab.")` : les libellés `labelKey` des onglets (`skyzer_beyond.book.tab.<id>`) sont lus par `kit/booktabs.js` dans les chaînes de la page. L'écran `book` le couvre par `skyzer_beyond.book.`. Chaque propriétaire d'onglet ajoute sa clé `skyzer_beyond.book.tab.<id>` (fr + en).
  - Ordres des onglets (alignés sur M6 : Ordres 30, Annuaire 50, Courrier 60) : `chronicles` 0, `contracts` 10, `codex` 20, `orders` 30, `etals` 50, `mail` 60, `daily` 70 ; à égalité, tri par id.
  - Type de récompense **`reward_table`** (tables `chronicles/reward_tables/<id>.json`) ajouté par M7 via `RewardTypes.register` (§10.2 le demande ; absent de la liste du contrat §3.11).
  - `client.toast.SkyzerToast` (client, partagé) : toast natif à la DA réutilisé par M8 et M9 (`SkyzerToast.show(SkyzerToast.Kind kind, Component title, Component subtitle, ItemStack icon)`).
  - `chronicles.ChroniclesService.currentAct(UUID player)` est la source branchée sur `ActProvider.setSource` (contrat respecté) ; M10 (F3) peut aussi lire `ChroniclesService.get(server)`.
- **Contrats M0a/M0b utilisés tels que fixés** : GameTests par `gametest.TestPlayers.join(GameTestHelper, String)`, `TestPlayers.op(ServerPlayer)` et le gabarit `@GameTest(template = "empty3x3x3")` (M0a) ; écrans client par défaut `PageWebScreen` (aucune sous-classe à écrire, `client.web.WebScreenRegistry` seulement pour un écran hybride) ; méthodes abstraites de `economy.reward.Reward` (M2) à lire dans le code avant d'écrire, pas à deviner.
- **Fichiers par défaut** : par `DataDir.installDefaults()` (M0a) — exemples sous `src/main/resources/defaults/skyzer_beyond/chronicles/…`, une ligne par fichier dans `defaults/skyzer_beyond/index.txt`. **Conséquence à signaler** : M0a recopie au démarrage un fichier d'exemple supprimé ; une quête ou un chapitre de démonstration supprimé par l'éditeur (déplacé dans `.trash/`) **revient au démarrage suivant**. L'éditeur affiche donc, pour un chemin listé dans `index.txt`, l'avertissement `skyzer_beyond.chronicles.editor.demo_delete` (« Fichier d'exemple : il sera recopié au prochain démarrage ; videz-le ou marquez la quête facultative et cachée plutôt » / « Example file: it will be copied again on next start; empty it or mark the quest optional and hidden instead »).
- **Préfixes déclarés par M7** : `WebScreens.declare("book", "skyzer_beyond.book.", "skyzer_beyond.chronicles.ui.")` ; `WebScreens.declare("chronicles_editor", "skyzer_beyond.book.", "skyzer_beyond.chronicles.ui.", "skyzer_beyond.chronicles.editor.")` (l'éditeur réutilise le canevas et ses libellés, et affiche ses propres messages `…editor.*` : `stale`, `demo_delete`…).
- **Différences plutôt qu'état complet (§16)** : le livre reçoit un état complet à l'ouverture et à chaque navigation (`chapter.open` = nouvelle vue), puis la progression par `WebNet.patch` (tâche 10). L'état `chapter.quests` devient donc un **objet indexé par id de quête** (et non un tableau : une fusion RFC 7386 remplace les tableaux en entier), l'ordre d'affichage étant donné par `chapter.order` (liste d'ids).
- **Texte bilingue des données** : `chronicles.model.LocalizedText` (voir tâche 1), propriétaire M7 ; consommé par M8, M9, M14, M15, M17 (le `shop.catalog.CatalogText` de M4 est un autre type, propre au catalogue).

## Décisions prises par ce plan ([à toi] et points ouverts du cahier)

| Sujet | Décision | Raison |
|---|---|---|
| Clé de progression | `teamKey` = `Team.getId()` FTB si FTB Teams est chargé **et** son gestionnaire prêt, sinon l'UUID du joueur | Un joueur seul est sa propre équipe ; marche sans FTB |
| Changement d'équipe | Pas de fusion de progression : la progression de la nouvelle équipe s'applique ; les réclamations restent **par joueur** (jamais deux fois la même complétion d'une quête) | Fusionner ouvrirait un abus (finir seul puis rejoindre) ; FTB Quests fait de même |
| Acte courant | Acte de l'équipe = max des `sets_act` des quêtes terminées (min 1, max 3) ; `/skz chronicles setact` pour le staff | Guidé, pas bloquant : l'Acte ne verrouille rien, il oriente le livre et les Contrats (M8) |
| Guidage | Le livre ouvre le chapitre de l'Acte courant et marque « suggérée » chaque quête disponible dont toutes les dépendances sont faites ; les chapitres des Actes II/III restent visibles | §10.1 « guidé, pas bloquant » |
| Répétables | Après complétion, la quête redevient active quand `repeat_cooldown_seconds` est écoulé (compteurs remis à 0 à ce moment) ; chaque complétion se réclame une fois par joueur | Modèle du schéma skyzerfusioncore (`repeatable`, `cooldown`) |
| « Posséder / livrer » | Un seul type `item` avec `consume` : `false` = posséder (vérifié toutes les 20 ticks), `true` = livrer (bouton « Livrer » du livre, retire les objets) | Schéma skyzerfusioncore (`collect` + `consume`) |
| « Crafter » | Compte `ItemCraftedEvent` et, si `include_smelting` (défaut `true`), `ItemSmeltedEvent` | Le joueur s'attend à ce que la cuisson compte |
| Touche du livre | `K` (`GLFW_KEY_K`), catégorie `key.categories.skyzer_beyond` | Libre dans `options.txt` du pack (lu le 2026-12-09 : U, N, H, Y, O, G, ; pris ; K et J libres) |
| Objet de départ | `skyzer_beyond:chronicles_book`, donné une fois par joueur (drapeau dans la `SavedData`) à la première connexion | §10.2 « objet de départ » |
| Item picker de l'éditeur | Recherche **côté serveur** dans `BuiltInRegistries.ITEM` (id et clé de traduction), 48 résultats par page, plus « objet en main » | Pas de pont client local dans le contrat M0b ; les noms traduits ne sont pas connus du serveur dédié |
| Son du toast | `SoundEvents.AMETHYST_BLOCK_CHIME` (vanilla) | « Carillons cristallins » de la DA, aucun asset audio à produire |

---

## Arborescence des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/
  chronicles/
    ChroniclesSetup.java              init(modBus) : contenu, réseau, types de récompense, onglet, setSource
    ChroniclesConfig.java             section [chronicles] du toml serveur
    ChroniclesContent.java            objet chronicles_book, onglet créatif
    ChroniclesNetwork.java            canal "chronicles" (QuestToastPacket)
    ChroniclesCommands.java           /skz chronicles ...
    ChroniclesPermissions.java        nœuds et PermissionKey
    model/  LocalizedText, ChronicleIds, QuestShape, DependencyMode, Dependencies, QuestIcon,
            Quest, Chapter, ChapterGroup, RewardTable, RewardTableEntry, ChronicleDefinitions
    objective/ Objective (sealed), ObjectiveType, ItemObjective, CraftObjective, KillObjective,
            VisitBiomeObjective, VisitDimensionObjective, VisitStructureObjective, PlaceObjective,
            BreakObjective, AdvancementObjective, XpLevelObjective, CheckboxObjective, CommandObjective,
            ObjectiveCodecs
    progress/ QuestProgress, QuestStatus, QuestRules, ChroniclesData
    team/ TeamResolver, SoloTeamResolver, TeamResolvers
    reward/ RewardTableReward
    ChronicleRepository.java          chargement / écriture / index par type d'objectif
    ChroniclesService.java            API serveur de progression
    tracking/ ObjectiveEvents.java, VisitTicker.java, PossessionTicker.java
    book/ BookTabs.java, BookTab.java, BookJson.java, BookActions.java, StarterBook.java
    editor/ EditorActions.java, EditorValidation.java, ItemSearch.java
  compat/ftbteams/ FtbTeamResolver.java, FtbTeamEvents.java
  client/chronicles/ ChroniclesKeys.java, ChroniclesClientPackets.java
  client/toast/ SkyzerToast.java
  gametest/chronicles/ ChroniclesGameTests.java, ChroniclesEditorGameTests.java
src/main/resources/
  defaults/skyzer_beyond/chronicles/{groups.json, chapters/prologue/chapter.json, chapters/prologue/quests/*.json,
    reward_tables/prologue_cache.json}   (+ une ligne par fichier dans defaults/skyzer_beyond/index.txt)
  assets/skyzer_beyond/html/book/{index.html,book.css,book.js}
  assets/skyzer_beyond/html/chronicles/canvas.js          canevas commun livre + éditeur
  assets/skyzer_beyond/html/chronicles_editor/{index.html,editor.css,editor.js}
  assets/skyzer_beyond/html/kit/booktabs.js               barre d'onglets du livre (réutilisée par M6/M8/M9)
  assets/skyzer_beyond/textures/item/chronicles_book.png, models/item/chronicles_book.json
  assets/skyzer_beyond/lang/en_us.json, fr_fr.json        (ajouts)
src/test/java/fr/eriniumgroup/skyzer/chronicles/ LocalizedTextTest, ChronicleIdsTest, QuestCodecTest,
  ObjectiveCodecTest, QuestRulesTest, DependencyGraphTest
```

---

### Task 1: Texte bilingue et identifiants

**Files:**
- Create: `src/main/java/fr/eriniumgroup/skyzer/chronicles/model/LocalizedText.java`, `.../model/ChronicleIds.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/chronicles/LocalizedTextTest.java`, `ChronicleIdsTest.java`

**Interfaces:**
- Consumes: rien.
- Produces:
  - `record LocalizedText(Optional<String> key, Map<String, String> byLocale)` ; `static final Codec<LocalizedText> CODEC` (accepte une chaîne = clé de traduction, ou un objet `{"fr_fr": "...", "en_us": "..."}`, ou `{"key": "..."}`) ; `static LocalizedText literal(String fr, String en)` ; `String resolve(String locale)` (locale demandée → `en_us` → première valeur → clé) ; `Component toComponent(String locale)` (clé → `Component.translatable`, sinon `Component.literal(resolve(locale))` avec `§` retiré, note BDC « le signe de section… ouvre un code de couleur, même en Component.literal ») ; `JsonElement toJson()`.
  - `final class ChronicleIds` : `static final Pattern ID = Pattern.compile("[a-z0-9_]{1,48}")` ; `static boolean valid(String id)` ; `static final int MAX_TITLE = 96`, `MAX_DESCRIPTION = 2000`.

- [ ] **Step 1: Write the failing tests**

```java
@Test void chaineSeuleEstUneCle() { LocalizedText t = decode("\"skyzer_beyond.chronicles.demo\""); assertEquals(Optional.of("skyzer_beyond.chronicles.demo"), t.key()); }
@Test void objetBilingueResoutLaLocale() { LocalizedText t = decode("{\"fr_fr\":\"Éveil\",\"en_us\":\"Awakening\"}"); assertEquals("Éveil", t.resolve("fr_fr")); assertEquals("Awakening", t.resolve("de_de")); }
@Test void signeDeSectionRetire() { assertEquals("ab", LocalizedText.literal("a§b", "a§b").toComponent("fr_fr").getString()); }
@Test void allerRetourJson() { LocalizedText t = LocalizedText.literal("Éveil", "Awakening"); assertEquals(t, decode(t.toJson().toString())); }
@Test void idsValides() { assertTrue(ChronicleIds.valid("prologue_1")); assertFalse(ChronicleIds.valid("Prologue")); assertFalse(ChronicleIds.valid("a/b")); assertFalse(ChronicleIds.valid("x".repeat(49))); }
```

- [ ] **Step 2: Run** `./gradlew test --tests 'fr.eriniumgroup.skyzer.chronicles.LocalizedTextTest' --tests '*ChronicleIdsTest'` — Expected: FAIL (classes absentes).
- [ ] **Step 3: Implement** les deux classes (codec : `Codec.either(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.STRING))` puis conversion ; un objet `{"key": ...}` passe par la branche map).
- [ ] **Step 4: Run** la même commande — Expected: PASS.
- [ ] **Step 5: Commit** `git add` des 4 fichiers ; `git commit -m "Chroniques : texte bilingue des données et identifiants"`

---

### Task 2: Objectifs (modèle et codecs)

**Files:**
- Create: `chronicles/objective/*.java` (liste de l'arborescence)
- Test: `src/test/java/fr/eriniumgroup/skyzer/chronicles/ObjectiveCodecTest.java`

**Interfaces:**
- Consumes: `LocalizedText`.
- Produces:
  - `sealed interface Objective` : `ObjectiveType type()`, `Optional<String> id()` (identifiant local optionnel, `ChronicleIds`), `long required()` (cible du compteur, ≥ 1), `Optional<LocalizedText> label()`.
  - `enum ObjectiveType` (`String serializedName()`) : `ITEM("item")`, `CRAFT("craft")`, `KILL("kill")`, `VISIT_BIOME("visit_biome")`, `VISIT_DIMENSION("visit_dimension")`, `VISIT_STRUCTURE("visit_structure")`, `PLACE("place")`, `BREAK("break")`, `ADVANCEMENT("advancement")`, `XP_LEVEL("xp_level")`, `CHECKBOX("checkbox")`, `COMMAND("command")`.
  - Records (ids en `ResourceLocation`, résolus contre les registres à l'usage, jamais dans le codec) :
    - `ItemObjective(Optional<ResourceLocation> item, Optional<ResourceLocation> tag, Optional<CompoundTag> nbt, boolean strictNbt, long count, boolean consume, …)` — exactement un de `item`/`tag` ;
    - `CraftObjective(item|tag, long count, boolean includeSmelting)` (défaut `true`) ;
    - `KillObjective(Optional<ResourceLocation> entity, Optional<ResourceLocation> entityTag, long count)` ;
    - `VisitBiomeObjective(biome|biomeTag)`, `VisitDimensionObjective(ResourceLocation dimension)`, `VisitStructureObjective(structure|structureTag)` (required = 1) ;
    - `PlaceObjective(block|blockTag, long count)`, `BreakObjective(block|blockTag, long count)` ;
    - `AdvancementObjective(ResourceLocation advancement)`, `XpLevelObjective(int level)` (required = level), `CheckboxObjective()`, `CommandObjective()` (required = 1).
  - `ObjectiveCodecs.CODEC : Codec<Objective>` dispatché par le champ `type`.
  - Bornes : `count` 1..1 000 000 ; `level` 1..10 000.

- [ ] **Step 1: Write the failing tests** — un test par type, plus :

```java
@Test void itemPossederParDefaut() { Objective o = decode("{\"type\":\"item\",\"item\":\"minecraft:oak_log\",\"count\":16}"); assertEquals(16, o.required()); assertFalse(((ItemObjective) o).consume()); }
@Test void itemEtTagEnsembleRefuse() { assertTrue(decodeError("{\"type\":\"item\",\"item\":\"minecraft:oak_log\",\"tag\":\"minecraft:logs\",\"count\":1}")); }
@Test void craftCompteLaCuissonParDefaut() { assertTrue(((CraftObjective) decode("{\"type\":\"craft\",\"item\":\"minecraft:iron_ingot\",\"count\":1}")).includeSmelting()); }
@Test void niveauXpEstLaCible() { assertEquals(5, decode("{\"type\":\"xp_level\",\"level\":5}").required()); }
@Test void typeInconnuRefuse() { assertTrue(decodeError("{\"type\":\"walking\"}")); }
@Test void compteHorsBornesRefuse() { assertTrue(decodeError("{\"type\":\"kill\",\"entity\":\"minecraft:zombie\",\"count\":0}")); }
@Test void allerRetourDeChaqueType() { for (String json : EXEMPLES) assertEquals(decode(json), decode(encode(decode(json)))); }
```

- [ ] **Step 2: Run** `./gradlew test --tests '*ObjectiveCodecTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** les records et `ObjectiveCodecs` (`Codec.STRING.dispatch("type", …)` sur `ObjectiveType`, validations par `Codec.flatXmap`/`DataResult.error`).
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : objectifs et leurs codecs"`

---

### Task 3: Quêtes, chapitres, groupes, tables de récompenses

**Files:**
- Create: `chronicles/model/{QuestShape,DependencyMode,Dependencies,QuestIcon,Quest,Chapter,ChapterGroup,RewardTable,RewardTableEntry,ChronicleDefinitions}.java`, `chronicles/reward/RewardTableReward.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/chronicles/QuestCodecTest.java` ; GameTest `gametest/chronicles/ChroniclesGameTests#questWithRewardsRoundTrips`

**Interfaces:**
- Consumes: `LocalizedText`, `ChronicleIds`, `ObjectiveCodecs.CODEC`, `economy.reward.Reward` (codec dispatché de M2 — lire `economy/reward/` avant d'écrire pour connaître le nom du champ `Codec`).
- Produces:
  - `enum QuestShape { SQUARE, CIRCLE, DIAMOND, HEXAGON, GEAR, STAR, TRIANGLE }` (noms JSON en minuscules ; `HEXAGON` = forme emblème de la DA) ; `enum DependencyMode { ALL, ANY }` (JSON `all`/`any`).
  - `record Dependencies(DependencyMode mode, List<String> quests)` (défaut `ALL`, liste vide).
  - `record QuestIcon(ResourceLocation item, Optional<CompoundTag> nbt)`.
  - `record Quest(String id, LocalizedText title, LocalizedText description, QuestIcon icon, QuestShape shape, float size, String color, String borderColor, double x, double y, Dependencies dependencies, boolean hiddenUntilUnlocked, boolean optional, boolean repeatable, long repeatCooldownSeconds, int setsAct, List<Objective> objectives, List<Reward> rewards, int revision)` — JSON : `id`, `title`, `description`, `icon`, `shape` (défaut `square`), `size` (0.5..3, défaut 1), `color` (défaut `#1D9E75`), `border_color` (défaut `#c9850a`), `x`, `y`, `dependencies`, `hidden_until_unlocked`, `optional`, `repeatable`, `repeat_cooldown_seconds` (0..31 536 000), `sets_act` (0..3, 0 = aucun), `objectives` (1..16), `rewards` (0..16), `revision` (≥ 0). Couleurs : `#RRGGBB` validé.
  - `record Chapter(String id, LocalizedText title, LocalizedText description, QuestIcon icon, String group, int act, int order, boolean hidden, int revision)` (`act` 0..3, 0 = hors Acte).
  - `record ChapterGroup(String id, LocalizedText title, int order, String color)` — fichier unique `chronicles/groups.json` (liste).
  - `record RewardTableEntry(int weight, List<Reward> rewards)` ; `record RewardTable(String id, LocalizedText title, List<RewardTableEntry> entries)` (poids ≥ 1, 1..64 entrées).
  - `record ChronicleDefinitions(Map<String, ChapterGroup> groups, Map<String, Chapter> chapters, Map<String, Quest> quests, Map<String, String> chapterOfQuest, Map<String, RewardTable> rewardTables)` (immuable).
  - `record RewardTableReward(String table, int rolls)` implémente `Reward`, type `"reward_table"` (rolls 1..16) : tire `rolls` entrées pondérées dans la table du dépôt courant et passe leurs récompenses à `RewardGranter.grant(player, rewards, ref + "/table:" + table)` ; table absente = log d'avertissement, rien donné.

- [ ] **Step 1: Write the failing tests** (JUnit, récompenses vides pour ne pas dépendre des registres) :

```java
@Test void valeursParDefaut() { Quest q = decodeQuest(MINIMAL); assertEquals(QuestShape.SQUARE, q.shape()); assertEquals("#1D9E75", q.color()); assertEquals(DependencyMode.ALL, q.dependencies().mode()); assertFalse(q.repeatable()); }
@Test void couleurInvalideRefusee() { assertTrue(questError(MINIMAL.replace("\"x\"", "\"color\":\"vert\",\"x\""))); }
@Test void sansObjectifRefusee() { assertTrue(questError("{\"id\":\"a\",\"title\":\"t\",\"description\":\"d\",\"icon\":{\"item\":\"minecraft:book\"},\"x\":0,\"y\":0,\"objectives\":[]}")); }
@Test void dependancesOu() { assertEquals(DependencyMode.ANY, decodeQuest(MINIMAL_ANY).dependencies().mode()); }
@Test void chapitreActeHorsBornesRefuse() { assertTrue(chapterError("{\"id\":\"c\",\"title\":\"t\",\"description\":\"d\",\"icon\":{\"item\":\"minecraft:book\"},\"group\":\"acte_1\",\"act\":4}")); }
```
  GameTest `questWithRewardsRoundTrips` : une quête avec `[{"type":"xp",…},{"type":"reward_table","table":"prologue_cache","rolls":1}]` se décode puis se réencode à l'identique (`JsonOps.INSTANCE`).
- [ ] **Step 2: Run** `./gradlew test --tests '*QuestCodecTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** les records (`RecordCodecBuilder`), et `RewardTableReward` avec `RewardTypes.register("reward_table", RewardTableReward.CODEC)` appelé depuis `ChroniclesSetup.init` (implémenter les méthodes abstraites de `Reward` telles que M2 les définit ; si `Reward` a une méthode d'affichage, la renseigner avec la clé `skyzer_beyond.chronicles.reward.table` et le titre de la table).
- [ ] **Step 4: Run** JUnit — Expected: PASS (le GameTest passe à la tâche 16, avec la campagne GameTest).
- [ ] **Step 5: Commit** `git commit -m "Chroniques : quêtes, chapitres, groupes et tables de récompenses"`

---

### Task 4: Règles de progression pures

**Files:**
- Create: `chronicles/progress/QuestProgress.java`, `QuestStatus.java`, `QuestRules.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/chronicles/QuestRulesTest.java`

**Interfaces:**
- Consumes: `Quest`, `Dependencies`, `ChronicleDefinitions`.
- Produces:
  - `final class QuestProgress` (mutable, par équipe et par quête) : `long[] counters`, `int completions`, `long lastCompletedAt` (ms epoch), `boolean complete` ; `CompoundTag save()`, `static QuestProgress load(CompoundTag)`, `void ensureSize(int objectives)`.
  - `enum QuestStatus { HIDDEN, LOCKED, AVAILABLE, IN_PROGRESS, COMPLETE, COOLDOWN }`.
  - `final class QuestRules` (statique, sans état) :
    - `static boolean dependenciesMet(Quest q, Predicate<String> isComplete)` — `ALL` : toutes faites (liste vide = vrai) ; `ANY` : au moins une (liste vide = vrai) ;
    - `static QuestStatus status(Quest q, @Nullable QuestProgress p, Predicate<String> isComplete, long nowMs)` — dépendances non remplies → `HIDDEN` si `hiddenUntilUnlocked` sinon `LOCKED` ; `complete` et non répétable → `COMPLETE` ; répétable complète avant `lastCompletedAt + cooldown*1000` → `COOLDOWN`, après → `AVAILABLE` (compteurs à remettre à zéro par l'appelant, voir `shouldRestart`) ; compteur > 0 → `IN_PROGRESS` ;
    - `static boolean shouldRestart(Quest q, QuestProgress p, long nowMs)` ;
    - `static boolean objectivesDone(Quest q, QuestProgress p)` (chaque `counters[i] >= required`) ;
    - `static long add(long current, long delta, long required)` (borné à `required`, jamais négatif) ;
    - `static int actOf(Collection<Quest> completed)` = max(`setsAct`), borné 1..3.

- [ ] **Step 1: Write the failing tests**

```java
@Test void tousRequisSansDependanceEstDisponible() { assertEquals(QuestStatus.AVAILABLE, QuestRules.status(quest(ALL), null, id -> false, 0)); }
@Test void ouSuffitDUneDependance() { assertTrue(QuestRules.dependenciesMet(quest(ANY, "a", "b"), "b"::equals)); }
@Test void etExigeToutes() { assertFalse(QuestRules.dependenciesMet(quest(ALL, "a", "b"), "b"::equals)); }
@Test void cacheeTantQueVerrouillee() { assertEquals(QuestStatus.HIDDEN, QuestRules.status(hidden(ALL, "a"), null, id -> false, 0)); }
@Test void verrouilleeVisibleSiPasCachee() { assertEquals(QuestStatus.LOCKED, QuestRules.status(quest(ALL, "a"), null, id -> false, 0)); }
@Test void repetableEnAttenteDuDelai() { QuestProgress p = completedAt(1_000); assertEquals(QuestStatus.COOLDOWN, QuestRules.status(repeatable(60), p, x -> true, 1_000 + 59_999)); assertTrue(QuestRules.shouldRestart(repeatable(60), p, 1_000 + 60_000)); }
@Test void compteurBorne() { assertEquals(10, QuestRules.add(8, 5, 10)); assertEquals(0, QuestRules.add(0, -3, 10)); }
@Test void acteEstLeMaxBorne() { assertEquals(1, QuestRules.actOf(List.of())); assertEquals(3, QuestRules.actOf(List.of(setsAct(2), setsAct(3)))); }
```
- [ ] **Step 2: Run** `./gradlew test --tests '*QuestRulesTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** les trois classes.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : règles de progression (dépendances ET/OU, cachées, répétables)"`

---

### Task 5: Dépôt des définitions (chargement, écriture, défauts)

**Files:**
- Create: `chronicles/ChronicleRepository.java`, `chronicles/ChroniclesConfig.java` (exemples : tâche 15, par `DataDir.installDefaults()` de M0a)
- Modify: `lang/en_us.json`, `lang/fr_fr.json` (clé `skyzer_beyond.chronicles.disabled`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/chronicles/DependencyGraphTest.java` ; GameTests `brokenChapterIsSkippedAndNeverOverwritten`, `disabledChroniclesAreInert`

**Interfaces:**
- Consumes: `DataDir.of("chronicles")`, `JsonFiles.read/write`, `AtomicFiles`, codecs des tâches 1-3, `SkyzerServerConfig` (définit `ChroniclesConfig.define(b)` dans l'ordre de M0a).
- Produces:
  - `ChroniclesConfig` : section `chronicles` : `enabled` (true), `visit_check_interval_ticks` (20, 5..200), `possession_check_interval_ticks` (20, 5..200), `give_starter_book` (true), `book_page_size` (200 quêtes max par chapitre envoyées) ; `static boolean enabled()` (lu à chaque appel : un changement de la config serveur prend effet sans redémarrage).
  - **Effet de `enabled = false`** (système inerte, **aucune donnée effacée** : `ChroniclesData` et fichiers de définitions intacts, réactivation = tout revient) :
    - livre de départ **non donné** (`StarterBook.grantIfFirst` sort sans marquer le joueur : il le recevra à la réactivation) ;
    - toutes les sous-commandes `/skz chronicles …` répondent par le message `skyzer_beyond.chronicles.disabled` (« Les Chroniques sont désactivées sur ce serveur. » / « The Chronicles are disabled on this server. ») et rendent 0, **sauf** `reload` (le staff peut préparer le contenu) ;
    - ouverture du livre (touche K, clic droit sur l'objet, `kit:open` de l'onglet `chronicles`) et de l'éditeur refusée avec le même message (aucun `WebNet.open`) ; toute action `book` / `chronicles_editor` refusée ;
    - aucun objectif ne progresse : `ObjectiveEvents`, `VisitTicker`, `PossessionTicker` et `ChroniclesService.addProgress/setProgress` sortent avant tout calcul ; `claim` rend `NOT_COMPLETE` sans rien donner ; aucun toast ;
    - l'Acte n'est **pas** remis à 1 : `currentAct` continue de lire la progression enregistrée (les Contrats de M8 restent cohérents).
    Garde unique : `ChroniclesConfig.enabled()` testé en tête de chaque point d'entrée (pas de second interrupteur dispersé).
  - `final class ChronicleRepository` : `static ChronicleRepository get()` ; `ChronicleDefinitions definitions()` ; `LoadReport reload()` (relit tout `config/skyzer_beyond/chronicles/`) ; `Set<String> brokenFiles()` (chemins relatifs des fichiers refusés) ; `void saveQuest(String chapterId, Quest q)`, `void saveChapter(Chapter c)`, `void saveGroups(List<ChapterGroup>)`, `void saveRewardTable(RewardTable t)`, `void deleteQuest(String questId)`, `void deleteChapter(String chapterId)` (déplace le dossier en `chronicles/.trash/<id>-<horodatage>/`, jamais de suppression définitive) — toutes refusent (`IllegalStateException`) d'écrire un fichier listé dans `brokenFiles()` ; `List<Quest> questsWith(ObjectiveType t)` (index reconstruit à chaque `reload`).
  - `record LoadReport(int groups, int chapters, int quests, int rewardTables, List<String> errors, List<String> warnings)`.
  - `static List<List<String>> DependencyGraph.cycles(Map<String, List<String>> edges)` (classe `chronicles.model.DependencyGraph`, pure) : chaque cycle détecté ; au chargement, un cycle ou une dépendance vers une quête inconnue = avertissement (la quête reste chargée, la dépendance inconnue est ignorée).
  - `boolean ChronicleRepository.isExample(String relativePath)` : vrai si `chronicles/<relativePath>` figure dans `/defaults/skyzer_beyond/index.txt` (lu une fois sur le classpath) — sert à l'avertissement de l'éditeur (Écarts).
  - Règles de chargement : id de fichier ≠ champ `id` → erreur ; id de quête en double (deux chapitres) → la seconde est refusée (erreur) ; fichier illisible → erreur, fichier conservé tel quel.

- [ ] **Step 1: Write the failing tests**

```java
@Test void cycleSimpleDetecte() { assertEquals(List.of(List.of("a", "b")), DependencyGraph.cycles(Map.of("a", List.of("b"), "b", List.of("a")))); }
@Test void sansCycle() { assertTrue(DependencyGraph.cycles(Map.of("a", List.of(), "b", List.of("a"))).isEmpty()); }
```
  GameTest `brokenChapterIsSkippedAndNeverOverwritten` : écrire dans le dossier de config un chapitre `gt_ok` valide et un `gt_broken/chapter.json` contenant `{` ; `reload()` → `gt_ok` chargé, `brokenFiles()` contient `chapters/gt_broken/chapter.json`, `saveChapter(gt_broken…)` lève `IllegalStateException`, octets du fichier inchangés ; nettoyer les deux dossiers à la fin.
  GameTest `disabledChroniclesAreInert` (écrit ici, chaque assertion activée quand son point d'entrée existe : tâches 7, 8, 9, 10 ; **vert exigé à la tâche 10**) : config `enabled = false` (remise à `true` en fin de test, même en échec) → `StarterBook.grantIfFirst(p)` : aucun livre, `starterBookGiven` ne contient pas `p` ; `/skz chronicles force <p> prologue_eveil` par la source serveur → résultat 0, quête non complète ; `addProgress(p, KILL, …, 3)` → compteur 0 ; action `book` `init` → refusée ; `BookActions.openBook(p)` → `WebSessions.current(p)` vide ; puis `enabled = true` → `grantIfFirst(p)` donne le livre et la progression antérieure est intacte.
- [ ] **Step 2: Run** `./gradlew test --tests '*DependencyGraphTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** `DependencyGraph`, `ChronicleRepository`, `ChroniclesConfig` ; `reload()` appelé à `ServerStartingEvent` (les exemples sont déjà copiés par M0a au `FMLCommonSetupEvent`) et par `/skz chronicles reload`. Erreurs au log avec le chemin du fichier (`LOGGER.error("[Chroniques] {} : {}", chemin, message)`).
- [ ] **Step 4: Run** JUnit — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : dépôt JSON, défauts, détection de cycles"`

---

### Task 6: Équipes (FTB Teams optionnel) et source de l'Acte

**Files:**
- Create: `chronicles/team/TeamResolver.java`, `SoloTeamResolver.java`, `TeamResolvers.java`
- Create: `compat/ftbteams/FtbTeamResolver.java`, `compat/ftbteams/FtbTeamEvents.java`
- Modify: `chronicles/ChroniclesSetup.java`

**Interfaces:**
- Consumes: FTB Teams 2001.3.2, signatures lues par `javap` le 2026-12-09 : `FTBTeamsAPI.api()` → `FTBTeamsAPI$API` (`boolean isManagerLoaded()`, `TeamManager getManager()`) ; `TeamManager.getTeamForPlayerID(UUID)` → `Optional<Team>` ; `Team.getId()` → `UUID`, `Team.getMembers()` → `Set<UUID>`, `Team.getOnlineMembers()` → `Collection<ServerPlayer>` ; `TeamEvent.PLAYER_CHANGED` (`dev.architectury.event.Event<Consumer<PlayerChangedTeamEvent>>`, `register(Consumer)`) ; `PlayerChangedTeamEvent.getPlayerId()`, `getPlayer()`, `getPreviousTeam()`.
- Produces:
  - `interface TeamResolver` : `UUID teamOf(UUID player)` ; `Set<UUID> members(UUID teamKey)` (au moins le joueur lui-même si `teamKey` est un UUID de joueur) ; `Collection<ServerPlayer> onlineMembers(MinecraftServer s, UUID teamKey)`.
  - `SoloTeamResolver` (équipe = joueur).
  - `TeamResolvers.active()` → résolveur courant ; `TeamResolvers.select()` appelé à `ServerStartedEvent` : `ModList.get().isLoaded("ftbteams")` → `compat.ftbteams.FtbTeamResolver` (qui retombe sur l'UUID du joueur si `!isManagerLoaded()` ou équipe absente), sinon `SoloTeamResolver` ; `TeamResolvers.overrideForTest(@Nullable TeamResolver)`.
  - `FtbTeamEvents.register()` (appelé seulement si FTB est chargé) : à `PLAYER_CHANGED`, `ChroniclesService.get(server).onTeamChanged(playerId)` (re-synchronise le livre ouvert, réévalue possession/XP/advancements).
  - `ChroniclesSetup` appelle `ActProvider.setSource((server, uuid) -> ChroniclesService.get(server).currentAct(uuid))`.

- [ ] **Step 1: Write the failing test** — GameTest `soloResolverIsPlayerItself` : `new SoloTeamResolver().teamOf(u) == u` et `members(u) == Set.of(u)` ; GameTest `actProviderReadsChronicles` (après tâche 7) : sans quête finie `ActProvider.currentAct(server, u) == 1`.
- [ ] **Step 2: Run** `./gradlew compileJava` — Expected: échec de compilation (classes absentes).
- [ ] **Step 3: Implement** ; aucune classe `dev.ftb.*` hors `compat.ftbteams` (vérifié par `IsolationTest`).
- [ ] **Step 4: Run** `./gradlew build -PsansOptionnels` puis `./gradlew build` — Expected: BUILD SUCCESSFUL les deux fois (preuve que le mod compile et que l'isolation tient).
- [ ] **Step 5: Commit** `git commit -m "Chroniques : équipes FTB Teams optionnelles et source de l'Acte"`

---

### Task 7: Progression persistante et service

**Files:**
- Create: `chronicles/progress/ChroniclesData.java`, `chronicles/ChroniclesService.java`
- Test: `gametest/chronicles/ChroniclesGameTests.java` (méthodes ci-dessous)

**Interfaces:**
- Consumes: `SkyzerData.get`, `TeamResolvers.active()`, `ChronicleRepository`, `QuestRules`, `RewardGranter.grant(ServerPlayer, List<Reward>, String ref)`, `Guard.realPlayer`.
- Produces:
  - `ChroniclesData extends SavedData` (nom `skyzer_beyond_chronicles`) : `Map<UUID teamKey, Map<String questId, QuestProgress>>` ; `Map<UUID player, Map<String questId, Integer>> claimed` (nombre de complétions déjà réclamées) ; `Set<UUID> starterBookGiven` ; `Map<UUID teamKey, Integer> actOverride` ; `load(CompoundTag)`, `save(CompoundTag)`. Une quête supprimée des définitions garde ses données (orphelines, jamais effacées automatiquement).
  - `final class ChroniclesService` : `static ChroniclesService get(MinecraftServer)` ;
    - `int currentAct(UUID player)` (override staff sinon `QuestRules.actOf`) ; `void setActOverride(UUID player, int act)` (0 = retirer) ;
    - `QuestStatus status(UUID player, String questId)` ; `@Nullable QuestProgress progress(UUID player, String questId)` ;
    - `void addProgress(ServerPlayer actor, ObjectiveType type, Predicate<Objective> matches, long delta)` — pour chaque quête de `questsWith(type)` au statut `AVAILABLE`/`IN_PROGRESS` de l'équipe de `actor`, incrémente chaque objectif qui correspond ; ignore si `!Guard.realPlayer(actor)` ; appelle `checkCompletion` ;
    - `void setProgress(UUID teamKey, String questId, int objective, long value)` (possession, XP, advancement : valeur absolue, bornée) ;
    - `boolean completeCommandObjective(ServerPlayer p, String questId, @Nullable String objectiveIdOrIndex)` ; `void forceComplete(UUID player, String questId)` ; `void reset(UUID player, @Nullable String questId)` ;
    - `ClaimResult claim(ServerPlayer p, String questId)` — refuse si non complète ou si `claimed[p][quest] >= completions` ; sinon incrémente `claimed` **puis** appelle `RewardGranter.grant(p, quest.rewards(), "chronicles:" + questId + "#" + completions)` dans le même appel serveur, `setDirty()` ;
    - `int claimAll(ServerPlayer p)` ; `int unclaimedCount(UUID player)` ;
    - `void onTeamChanged(UUID player)` ; `void tick(MinecraftServer)` (répétables : `shouldRestart` → compteurs à 0, `complete=false`).
    - `checkCompletion` : objectifs faits → `complete=true`, `completions++`, `lastCompletedAt=now`, envoi du toast à chaque membre en ligne (tâche 14), rafraîchissement des livres ouverts (tâche 10), recalcul de l'Acte.
  - `enum ClaimResult { OK, NOT_COMPLETE, ALREADY_CLAIMED, UNKNOWN_QUEST }`.
  - Horloge : `ChroniclesService.setClockForTest(Clock)` (défaut `Clock.systemUTC()`).

- [ ] **Step 1: Write the failing GameTests** (définitions injectées par `ChronicleRepository.loadForTest(ChronicleDefinitions)`, résolveur d'équipe factice qui met `p1` et `p2` dans la même équipe `T`) :
  - `progressIsSharedInTeam` : `p1` tue (via `addProgress(p1, KILL, …, 3)`) → `progress(p2, "q").counters[0] == 3`.
  - `eachMemberClaimsOnce` : quête finie → `claim(p1) == OK`, `claim(p1) == ALREADY_CLAIMED`, `claim(p2) == OK` ; inventaires : chacun a reçu l'objet de récompense une fois.
  - `claimIsPerPlayerAcrossTeams` : `p1` réclame dans l'équipe `T`, passe dans l'équipe `U` où `q` est finie une fois → `claim(p1) == ALREADY_CLAIMED`.
  - `repeatableRestartsAfterCooldown` : `repeat_cooldown_seconds = 60`, horloge +59 s → `COOLDOWN`, +60 s puis `tick` → `AVAILABLE` et compteurs à 0 ; nouvelle complétion → `claim` possible une seconde fois.
  - `actFollowsSetsAct` : quête `sets_act = 2` finie → `currentAct == 2` et `ActProvider.currentAct(server, p1) == 2`.
  - `orphanProgressSurvivesReload` : progression sur `q`, définitions rechargées sans `q`, puis avec `q` → compteur intact.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` (verrou `docs/LANCER.md`) — Expected: échec des nouveaux tests (ou de compilation).
- [ ] **Step 3: Implement** `ChroniclesData` et `ChroniclesService` (service attaché à l'instance du serveur, vidé à `ServerStoppedEvent`).
- [ ] **Step 4: Run** `./gradlew runGameTestServer` — Expected: ligne `All N required tests passed` avec `N` = total attendu (note BDC : le code de sortie seul ne prouve rien).
- [ ] **Step 5: Commit** `git commit -m "Chroniques : progression par équipe et réclamation par joueur"`

---

### Task 8: Suivi des objectifs et commandes

**Files:**
- Create: `chronicles/tracking/ObjectiveEvents.java`, `VisitTicker.java`, `PossessionTicker.java`, `chronicles/ChroniclesCommands.java`, `chronicles/ChroniclesPermissions.java`
- Test: `gametest/chronicles/ChroniclesGameTests.java` (méthodes ci-dessous)

**Interfaces:**
- Consumes: `ChroniclesService`, `ChronicleRepository.questsWith`, `Perms.command`, `Perms.has`, événements Forge vérifiés par `javap` (Forge 47.4.20) : `PlayerEvent.ItemCraftedEvent#getCrafting()`, `PlayerEvent.ItemSmeltedEvent#getSmelting()`, `LivingDeathEvent`, `BlockEvent.EntityPlaceEvent#getEntity()/getPlacedBlock()`, `BlockEvent.BreakEvent#getPlayer()/getState()`, `AdvancementEvent.AdvancementEarnEvent#getAdvancement()`, `PlayerXpEvent.LevelChange#getLevels()`, `PlayerEvent.PlayerChangedDimensionEvent#getTo()`, `StructureManager.getStructureWithPieceAt(BlockPos, ResourceKey<Structure>)` / `(BlockPos, TagKey<Structure>)` → `StructureStart` (`isValid()`).
- Produces (comportement) :
  - `ObjectiveEvents` (`@Mod.EventBusSubscriber`) : craft (+ cuisson si `includeSmelting`) ; kill (tueur = `source.getEntity()` `ServerPlayer`, flèches comprises) ; place / break en priorité `LOWEST` et seulement si l'événement n'est pas annulé ; advancement ; niveau d'XP (`setProgress` = niveau atteint) ; changement de dimension. Tous ignorés si `!Guard.realPlayer`.
  - `VisitTicker` : toutes les `visit_check_interval_ticks`, pour chaque joueur en ligne dont l'équipe a une quête active de type `VISIT_*`, teste biome (`level.getBiome(pos)` + tag), dimension, structure (pièce à la position, chunk du joueur déjà chargé : aucun chargement de chunk) ; coût nul si aucun objectif de visite actif.
  - `PossessionTicker` : toutes les `possession_check_interval_ticks`, pour les objectifs `item` non consommés actifs, compte les piles correspondantes de l'inventaire (`item`/`tag`, NBT exact si `strictNbt`, sinon NBT inclus) → `setProgress` ; aussi à la connexion et à l'ouverture du livre.
  - Livraison (`consume = true`) : seulement par l'action `objective.deliver` du livre (tâche 10) : retire au plus `required - compteur` objets correspondants et ajoute le nombre retiré, dans le même appel.
  - Commandes : `SkzRoot.literal().then(Commands.literal("chronicles").then(…))` dans le `RegisterCommandsEvent` de `ChroniclesCommands` (jamais de racine `skz` propre), nœuds `skyzer_beyond.command.skz.chronicles.<sous-commande>` via `.requires(Perms.command("skz.chronicles.<sous>", défaut))` :
    | Commande | Défaut joueur | Effet |
    |---|---|---|
    | `/skz chronicles book` | true | ouvre le livre |
    | `/skz chronicles editor` | false | ouvre l'éditeur (aussi `skyzer_beyond.chronicles.edit`) |
    | `/skz chronicles reload` | false | `ChronicleRepository.reload()` + rapport en chat |
    | `/skz chronicles complete <joueurs> <quête> [objectif]` | false | objectif(s) de type `command` de la quête (console et blocs de commande acceptés : KubeJS, CustomNPCs) |
    | `/skz chronicles force <joueur> <quête>` | false | termine toute la quête |
    | `/skz chronicles reset <joueur> [quête]` | false | remet à zéro la progression de l'équipe (et ses réclamations) |
    | `/skz chronicles setact <joueur> <0-3>` | false | override de l'Acte (0 = retirer) |
  - `ChroniclesPermissions` : `skyzer_beyond.chronicles.edit` (`PermissionKey.bool`, défaut false, description « Éditer les Chroniques ») enregistrée dans `SkyzerPermissions`.
  - Messages de commande : clés `skyzer_beyond.chronicles.cmd.*` (fr/en).

- [ ] **Step 1: Write the failing GameTests**
  - `craftObjectiveCountsCraftAndSmelt` : poster `ItemCraftedEvent(p, new ItemStack(Items.CRAFTING_TABLE), container)` puis `ItemSmeltedEvent(p, new ItemStack(Items.IRON_INGOT, 2))` → compteurs 1 et 2.
  - `killObjectiveByArrowCounts` : zombie tué par une flèche dont le propriétaire est `p` → +1.
  - `fakePlayerKillDoesNotProgress` : même mort, source = `FakePlayerFactory.getMinecraft(level)` → compteur 0.
  - `cancelledPlaceDoesNotCount` : un écouteur de test annule l'`EntityPlaceEvent` → compteur 0.
  - `possessionTracksInventory` : 16 `oak_log` dans l'inventaire, tick du `PossessionTicker` → objectif `item` (16, non consommé) fait ; retirer les bûches n'annule pas une quête déjà complète.
  - `commandObjectiveCompletesOnlyCommandType` : `/skz chronicles complete <p> prologue_signal` exécutée par la source serveur → objectif `command` fait, objectif `kill` de la même quête inchangé.
  - `visitStructureNeedsPieceAtPosition` : sans structure à la position, rien ; `setProgress` jamais appelé (assertion sur un compteur à 0).
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: échec des nouveaux tests.
- [ ] **Step 3: Implement** les écouteurs, tickers (abonnés à `TickEvent.ServerTickEvent` phase `END`, compteur de ticks) et commandes (Brigadier ; `EntityArgument.players()` ; quête suggérée depuis les ids des définitions).
- [ ] **Step 4: Run** `./gradlew runGameTestServer` — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : suivi de tous les objectifs et commandes /skz chronicles"`

---

### Task 9: Réseau, objet de départ et touche du livre

**Files:**
- Create: `chronicles/ChroniclesNetwork.java`, `chronicles/ChroniclesContent.java`, `chronicles/book/StarterBook.java`, `client/chronicles/ChroniclesKeys.java`, `client/chronicles/ChroniclesClientPackets.java`
- Create: `assets/skyzer_beyond/models/item/chronicles_book.json` (texture provisoire = copie de `minecraft:item/written_book` jusqu'à la validation de la tâche 14)
- Modify: `lang/en_us.json`, `lang/fr_fr.json`

**Interfaces:**
- Consumes: `SkyzerNetwork.channel("chronicles", "1")`, `PacketRegistrar.toServer/toClient`, `ModRegistries.ITEMS`, `ModRegistries.MAIN_TAB`, `RegisterKeyMappingsEvent#register(KeyMapping)` (vérifié par `javap`).
- Produces:
  - Paquets : `QuestToastPacket(String questId, String titleJson, ItemStack icon, byte kind)` (S→C, `titleJson` = `LocalizedText.toJson()` sérialisé ; le client choisit la langue).
  - `ChroniclesContent.CHRONICLES_BOOK : RegistryObject<Item>` (`chronicles_book`, pile de 1) ; clic droit (serveur) → `BookActions.openBook`.
  - `StarterBook.grantIfFirst(ServerPlayer p)` : si `give_starter_book` et `p` absent de `starterBookGiven` → donne le livre (insertion qui ne détruit rien en créatif : passer par `RewardGranter.grant` avec une récompense `item`, sinon Relais postal) puis marque. Appelé à `sceau.SceauAuthenticatedEvent` (M1, bus Forge : `getPlayer()`, `isNewAccount()`, `viaSession()`), **jamais** à `PlayerLoggedInEvent` : le joueur n'est réellement entré qu'après le Sceau ; M1 publie aussi cet événement quand le Sceau est inactif (solo, LAN ; `sceauActive() = false`).
  - `ChroniclesKeys.OPEN_BOOK` : `KeyMapping("key.skyzer_beyond.open_book", GLFW.GLFW_KEY_K, "key.categories.skyzer_beyond")` ; à l'appui hors écran → demande d'ouverture de l'écran `book` par l'action réservée `kit:open` (`C2SWebAction("book", "kit:open", {})` envoyé par `PacketRegistrar.sendToServer`, ou l'aide client que M0b expose pour cela) ; le serveur répond par l'`opener` enregistré à la tâche 10.
  - Clés de langue : `item.skyzer_beyond.chronicles_book` (« Chroniques » / « Chronicles »), `key.skyzer_beyond.open_book` (« Ouvrir les Chroniques » / « Open the Chronicles »), `key.categories.skyzer_beyond` (« Skyzer Adventure Beyond »).

- [ ] **Step 1: Write the failing GameTests** `starterBookOnlyOnce` : `grantIfFirst(p)` deux fois → une seule pile `chronicles_book` dans l'inventaire ; `starterBookOnSceauEvent` : `MinecraftForge.EVENT_BUS.post(new SceauAuthenticatedEvent(p, true, false, false))` (constructeur `(ServerPlayer player, boolean sceauActive, boolean isNewAccount, boolean viaSession)`, M1 tâche 4) → livre reçu.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement** les classes ; les gestionnaires client restent dans `client.chronicles`.
- [ ] **Step 4: Run** `./gradlew build` puis `./gradlew runGameTestServer` — Expected: BUILD SUCCESSFUL, `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : livre de départ, touche K et canal réseau"`

---

### Task 10: Livre hub côté serveur (onglets, état, actions)

**Files:**
- Create: `chronicles/book/BookTabs.java`, `BookTab.java`, `BookJson.java`, `BookActions.java`
- Test: `gametest/chronicles/ChroniclesGameTests.java` (méthodes ci-dessous)

**Interfaces:**
- Consumes: `WebScreens.declare(String id, String... i18nPrefixes)`, `WebNet.open(ServerPlayer, String, JsonObject, @Nullable BlockPos)`, `WebNet.push`, `WebNet.patch(ServerPlayer, String screen, JsonObject mergePatch)` (M0b, RFC 7386, paquet `S2CWebPatch`), la fusion Java testée par `WebJsonMergePatchTest` (M0b : lire son nom exact de classe avant d'écrire), `WebActionRouter.register(String screen, String action, (ServerPlayer p, JsonObject payload) -> …)`, `WebActionRouter.registerOpen(String, BiConsumer<ServerPlayer, JsonObject>)`, `WebSessions.current(ServerPlayer)`, `WebJson.item(ItemStack)`, `ChroniclesService`, `ChronicleRepository`, `Perms.has`.
- Produces:
  - `record BookTab(String id, String screen, int order)` ; `BookTabs.register(String id, String screen, int order)` (contrat ; id `ChronicleIds`, doublon = `IllegalArgumentException`) ; `List<BookTab> tabs()` (triés par `order`) ; `void openTab(ServerPlayer, String id)` ; `JsonObject decorate(ServerPlayer, String screen, JsonObject init)` (ajoute `bookTabs: [{id, screen, order, labelKey: "skyzer_beyond.book.tab.<id>"}]`, `activeTab`).
  - `ChroniclesSetup` : `WebScreens.declare("book", "skyzer_beyond.book.", "skyzer_beyond.chronicles.ui.")`, `WebScreens.declare("chronicles_editor", "skyzer_beyond.book.", "skyzer_beyond.chronicles.ui.", "skyzer_beyond.chronicles.editor.")` (voir Écarts) ; M7 enregistre `BookTabs.register("chronicles", "book", 0)` et `WebActionRouter.registerOpen("book", (p, payload) -> BookActions.openBook(p))`. Icônes de quêtes et d'objets de récompense dans le JSON par `WebJson.item(...)` (`$item`, résolu par le client), jamais d'URL construite côté serveur.
  - `BookJson.forPlayer(ServerPlayer p, @Nullable String chapterId)` → `JsonObject` : `act`, `groups[]`, `chapters[]` (id, titre, icône, groupe, acte, nombre de quêtes visibles, nombre complètes), `chapter` (le chapitre demandé, sinon le premier chapitre de l'Acte courant) avec `order[]` (ids des quêtes visibles, ordre d'affichage), `quests` **objet indexé par id** (titre, description, icône, forme, taille, couleurs, x, y, statut, `suggested`, objectifs avec compteur/requis/type/libellé, récompenses (affichage M2), `claimable`) et `links[]` (paires de dépendances **dont les deux extrémités sont visibles**), `unclaimed`, `canEdit`. Les quêtes au statut `HIDDEN` ne figurent nulle part.
  - Actions (`WebActionRouter.register("book", …)`) : `init`, `chapter.open {chapter}`, `quest.claim {quest}`, `quest.claimAll {}`, `objective.check {quest, index}` (seulement type `checkbox`, quête disponible), `objective.deliver {quest, index}` (seulement `item` avec `consume`), `editor.open {}` (exige `skyzer_beyond.chronicles.edit`). Le changement d'onglet ne passe pas par une action de `book` : c'est `kit:open` sur l'écran cible. Chaque action valide ids (`ChronicleIds`), index (0..objectifs-1), statut ; réponse : `init` et `chapter.open` (nouvelle vue) par `WebNet.push(p, "book", BookJson.forPlayer(...))` (état complet), toutes les autres par `WebNet.patch(p, "book", BookJson.progressPatch(...))`.
  - `BookActions.openBook(ServerPlayer)` → `WebNet.open(p, "book", BookTabs.decorate(p, "book", BookJson.forPlayer(p, null)), null)`.
  - `static JsonObject BookJson.progressPatch(ServerPlayer p, String chapterId, Collection<String> changedQuests)` → JSON Merge Patch : `{"unclaimed": n, "act": a, "chapter": {"quests": {"<id>": {statut, suggested, objectifs, claimable}}, "order": [...], "links": [...]}}` — seulement les quêtes changées du chapitre affiché ; une quête cachée qui devient visible y entre en entier (avec `order` et `links`, tableaux remplacés en bloc) ; une quête qui redevient cachée (réinitialisation staff) vaut `null` (suppression RFC 7386). `chapters[]` (compteurs par chapitre) n'est inclus que si un compteur a changé.
  - Rafraîchissement : à chaque changement de progression de l'équipe, `WebNet.patch(p, "book", BookJson.progressPatch(...))` aux membres qui ont `book` ouvert (`WebSessions.current(p)` vaut `book`), **jamais un état complet** ; `BookActions` garde par joueur l'id du chapitre affiché (posé à `init`/`chapter.open`, retiré à la fermeture). Règle : état complet à l'ouverture et à `chapter.open` (nouvelle vue), patches ensuite ; les réponses aux actions `quest.claim`, `quest.claimAll`, `objective.check`, `objective.deliver` sont elles aussi des patches.

- [ ] **Step 1: Write the failing GameTests**
  - `bookJsonOmitsLockedHiddenQuestAndItsLinks` : quêtes `a` (visible) et `h` (cachée, dépend de `a`) → JSON sans `h`, sans lien `a→h`, compte du chapitre = 1 ; `a` finie → `h` présent et lien présent.
  - `deliverRemovesOnlyWhatIsNeeded` : objectif livrer 10 `iron_ingot`, 64 en inventaire, compteur 4 → action `objective.deliver` → inventaire 58, compteur 10.
  - `checkboxRejectedOnLockedQuest` : action `objective.check` sur une quête `LOCKED` → compteur inchangé.
  - `tabsAreSortedAndDecorated` : `register("zz", "zz", 99)` puis `decorate` → `bookTabs[0].id == "chronicles"` et dernier `== "zz"` (désenregistrer en fin de test par `BookTabs.unregisterForTest`).
  - `bookProgressPatchMatchesFullState` (critère §16 « différences ») : état complet `S0 = BookJson.forPlayer(p, "c")` ; `p` fait progresser `a` (2/5) → `P = progressPatch(p, "c", ["a"])` ; `P` ne contient que `unclaimed`, `act`, `chapter.quests.a` (pas les autres quêtes) ; fusion de `S0` et `P` par la classe de fusion de M0b `==` `BookJson.forPlayer(p, "c")` ; puis `a` finie qui révèle la cachée `h` → le patch contient `chapter.quests.h`, `order` et `links` à jour, et la fusion égale encore l'état complet.
  - `tabScreensDeclareTabPrefix` : pour chaque onglet de `BookTabs.tabs()`, un des préfixes de `WebScreens.i18nPrefixes(tab.screen())` est un préfixe de `skyzer_beyond.book.tab.` + `tab.id()` (vérifié après le chargement de tous les systèmes présents).
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement** les quatre classes.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : livre hub serveur, onglets et actions"`

---

### Task 11: Pages du livre (MCEF)

**Files:**
- Create: `assets/skyzer_beyond/html/book/{index.html,book.css,book.js}`, `assets/skyzer_beyond/html/chronicles/canvas.js`, `assets/skyzer_beyond/html/kit/booktabs.js`
- Modify: `lang/en_us.json`, `lang/fr_fr.json` (clés `skyzer_beyond.book.*`, `skyzer_beyond.chronicles.ui.*`)

**Interfaces:**
- Consumes: kit M0b (`html/kit/kit.css`, `kit.js` : fonctions d'envoi d'action et de réception d'état, i18n `WebI18n`, Cinzel embarquée), objets `$item` / textes `$text` déjà résolus par `client.web.WebStateResolver` (icône `mod://skyzer_beyond/icon/…` fournie par `ItemIcons`), JSON de `BookJson`.
- Produces:
  - `kit/booktabs.js` : `renderBookTabs(container, state)` — dessine les onglets de `state.bookTabs` (libellés par `labelKey` = `skyzer_beyond.book.tab.<id>`, présents dans les chaînes de la page seulement si l'écran a déclaré `skyzer_beyond.book.tab.` ou un préfixe qui le couvre : voir Écarts ; clé absente → id affiché et erreur en console), onglet actif `state.activeTab`, clic → action réservée `kit:open` pour l'écran de l'onglet (`screen`) ; aucune page n'affiche la barre si `bookTabs` est absent.
  - `chronicles/canvas.js` : `createCanvas(svgElement, {editable})` — rendu SVG des quêtes (formes `square`, `circle`, `diamond`, `hexagon`, `gear`, `star`, `triangle`, taille, couleur de fond et de bordure), liens (traits avec flèche, dorés `#c9850a` si dépendance faite, gris `#484f58` sinon, tiretés pour un mode `any`), zoom à la molette (0.25..4, centré sur le curseur), déplacement de la vue au glisser, bouton « recentrer » ; statuts : verrouillée (désaturée + cadenas), disponible, en cours (anneau de progression), complète (coche Sève), à réclamer (pulsation dorée), suggérée (halo de la couleur de l'Acte : Sève I, Engrenage II, Étoiles III).
  - `book/` : panneau gauche des groupes / chapitres (Acte courant mis en avant, filet doré + Cinzel pour le titre), canevas au centre, fiche de quête à droite au clic (description, objectifs avec compteurs, bouton « Livrer » pour `consume`, case à cocher pour `checkbox`, récompenses avec icônes, bouton « Réclamer »), bouton « Tout réclamer (n) » en en-tête, bouton « Éditer » si `canEdit`.
  - Mises à jour : la page s'abonne par `Kit.onPatch(fn)` (M0b) ; l'état local est fusionné par `Kit._applyPatch(state, patch)` puis seules les quêtes présentes dans `patch.chapter.quests` sont redessinées (et les liens si `links` est présent) ; `Kit.onState` (état complet) redessine tout.
  - Textes : tous par clés (`WebI18n`), **uniquement** sous les préfixes déclarés pour `book` : `skyzer_beyond.book.*` (dont `book.tab.*`) et `skyzer_beyond.chronicles.ui.*` (dont `chronicles.ui.objective.<type>`) ; le contenu des quêtes est un objet `LocalizedText` choisi dans la langue du client par `kit.js` ; aucune insertion par `innerHTML` d'un texte de données (utiliser `textContent`).
  - Saisie : aucune saisie de texte dans le livre ; échelle d'interface et HiDPI gérés par le kit M0b.

- [ ] **Step 1: Vérification préalable** : lire `html/kit/kit.js` (M0b) pour les noms exacts des fonctions d'envoi/réception et d'i18n ; les utiliser telles quelles.
- [ ] **Step 2: Implement** les trois fichiers de page, `canvas.js`, `booktabs.js`, les clés de langue (exemples : `skyzer_beyond.book.tab.chronicles` « Chroniques »/« Chronicles », `skyzer_beyond.chronicles.ui.claim` « Réclamer »/« Claim », `…ui.claim_all` « Tout réclamer (%s) »/« Claim all (%s) », `…ui.deliver` « Livrer »/« Deliver », `…ui.locked` « Verrouillée »/« Locked », `…ui.suggested` « Suggérée »/« Suggested », `…ui.act` « Acte %s »/« Act %s », `…ui.edit` « Éditer »/« Edit », `…ui.recenter` « Recentrer »/« Recenter », un libellé par type d'objectif `skyzer_beyond.chronicles.ui.objective.<type>`).
- [ ] **Step 3: Run** `./gradlew test --tests '*WebResourcesTest' --tests '*LangParityTest'` puis `./gradlew build` — Expected: PASS puis BUILD SUCCESSFUL : `WebResourcesTest` (M0b) vérifie que chaque clé lue par `html/book/*`, `html/chronicles/canvas.js` et `html/kit/booktabs.js` (attributs `data-i18n`, appels `t('…')`) est couverte par un préfixe envoyé à l'écran `book` et existe dans `en_us.json` et `fr_fr.json` ; une clé hors préfixe fait échouer le test (la corriger, ne pas élargir le préfixe à `skyzer_beyond.`).
- [ ] **Step 4: Vérifier en jeu** (verrou `docs/LANCER.md`, `./gradlew runClient`, monde solo avec les définitions de démonstration de la tâche 15 ou un chapitre d'essai) : touche K et clic droit du livre ouvrent la page ; zoom/glisser ; fiche, « Livrer », case, « Réclamer » ; capture d'écran enregistrée hors dépôt (dossier de travail de la session) et citée au rapport.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : pages MCEF du livre et barre d'onglets commune"`

---

### Task 12: Éditeur staff côté serveur

**Files:**
- Create: `chronicles/editor/EditorActions.java`, `EditorValidation.java`, `ItemSearch.java`
- Test: `gametest/chronicles/ChroniclesEditorGameTests.java`

**Interfaces:**
- Consumes: `ChronicleRepository.save*/delete*`, codecs, `Perms.has(p, "skyzer_beyond.chronicles.edit", false)`, `WebActionRouter`, `WebNet`.
- Produces:
  - Écran `chronicles_editor` ; `EditorActions.open(ServerPlayer)` → `WebNet.open(p, "chronicles_editor", EditorJson, null)` avec toutes les définitions **brutes** (quêtes cachées comprises), `brokenFiles`, listes des types d'objectif/récompense, palette de formes et couleurs.
  - Actions (`WebActionRouter.register("chronicles_editor", …)`), toutes refusées sans la permission (journal `WARN` avec le pseudo) et validées par `EditorValidation` (codec strict, ids `ChronicleIds`, payload ≤ 32 Kio, `revision` attendue) :
    `init`, `group.save {group}`, `group.delete {id}`, `chapter.create {id, group}`, `chapter.save {chapter}`, `chapter.delete {id}`, `quest.create {chapter, x, y}` (id libre généré `q_<n>`), `quest.save {chapter, quest}`, `quest.move {id, x, y, revision}`, `quest.delete {id}`, `link.add {from, to}` (refusé s'il crée un cycle : `DependencyGraph.cycles`), `link.remove {from, to}`, `link.mode {id, mode}`, `table.save {table}`, `table.delete {id}`, `items.search {query, page}`, `items.fromHand {}`.
  - Révision : chaque écriture exige `revision == révision stockée`, l'incrémente, sinon refus avec la clé `skyzer_beyond.chronicles.editor.stale` (« Quelqu'un a modifié cette quête, rechargez » / « Someone changed this quest, reload »).
  - Après chaque écriture réussie : `ChronicleRepository.reload()`, `push` de l'état à tous les éditeurs ouverts et rafraîchissement des livres ouverts.
  - `ItemSearch.search(String query, int page)` → 48 résultats max par page, correspondance insensible à la casse sur l'id (`namespace:path`) et la clé de traduction (`Item.getDescriptionId()`), filtre `@namespace` ; `items.fromHand` renvoie l'id et le NBT (SNBT) de la main principale.

- [ ] **Step 1: Write the failing GameTests**
  - `editorCreatesChapterAndLinkedQuestsThenReload` (critère 25) : avec un joueur staff, actions `chapter.create gt_editor`, `quest.create` ×2, `quest.save` (objectif `checkbox`), `link.add {from:q_1, to:q_2}` ; puis `ChronicleRepository.reload()` sur un dépôt neuf lisant le même dossier → chapitre, 2 quêtes, dépendance `q_2 → q_1` présents ; fichiers `config/skyzer_beyond/chronicles/chapters/gt_editor/…` existent. Nettoyage du dossier en fin de test.
  - `nonStaffCannotEdit` : même action sans permission → aucun fichier créé.
  - `staleRevisionIsRejected` : deux `quest.save` avec la même `revision` → le second refusé, fichier = contenu du premier.
  - `linkCreatingCycleIsRefused` : `a→b` puis `b→a` → refusé.
  - `searchPagesBy48` : `items.search {query:"minecraft:", page:0}` → 48 résultats, `page:1` différents.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : éditeur staff côté serveur (révisions, cycles, recherche d'objets)"`

---

### Task 13: Page de l'éditeur (MCEF)

**Files:**
- Create: `assets/skyzer_beyond/html/chronicles_editor/{index.html,editor.css,editor.js}` 
- Modify: `lang/*.json` (clés `skyzer_beyond.chronicles.editor.*`)

**Interfaces:**
- Consumes: `chronicles/canvas.js` (`editable: true`), kit M0b, actions de la tâche 12, icônes `mod://`.
- Produces (comportements exigés par §10.1, inspirés de `skyzerfusioncore/quest_system_mockup.html` et de son cahier) :
  - Canevas zoomable (molette), déplacement de la vue (glisser sur le vide), **déplacement des quêtes** (glisser une quête, aimantation à une grille de 0,5 unité désactivable par `Alt`, envoi `quest.move` au relâchement).
  - **Liens tracés à la souris** : glisser depuis la poignée d'une quête (ou `Maj`+glisser) jusqu'à la cible → `link.add {from: cible, to: source}` (la cible dépend de la source) ; clic droit sur un lien → supprimer ; bascule ET/OU par quête.
  - Menu contextuel sur le vide : « Nouvelle quête ici » ; sur une quête : forme, couleur (palette de la DA + saisie `#RRGGBB`), taille, cachée, optionnelle, répétable + délai, Acte fixé, supprimer.
  - Panneau d'édition de la quête : titre et description **fr_fr et en_us**, icône (sélecteur d'objets), objectifs (ajouter/supprimer/réordonner, formulaire propre à chaque type de la tâche 2 avec sélecteur d'objets, d'entités, de biomes, de dimensions, de structures, de blocs, d'advancements par saisie d'id), récompenses (types du registre M2 + `reward_table`, et ceux de M8/M9 s'ils sont enregistrés), boutons Enregistrer/Annuler.
  - **Sélecteur d'objets avec recherche** : champ de recherche (saisie complète au clavier, accents compris), grille d'icônes paginée (48), bouton « Objet en main ».
  - Panneau des chapitres et groupes (créer, renommer, réordonner, Acte du chapitre), panneau des tables de récompenses.
  - Fichiers cassés (`brokenFiles`) listés en rouge `#ef4444`, non éditables.
  - Toute valeur affichée vient de l'état serveur ; aucune insertion HTML de texte de données (`textContent`).

- [ ] **Step 1: Implement** la page (lire d'abord `kit.js`) ; textes seulement sous `skyzer_beyond.book.`, `skyzer_beyond.chronicles.ui.` et `skyzer_beyond.chronicles.editor.` (préfixes déclarés pour `chronicles_editor`, tâche 10).
- [ ] **Step 2: Run** `./gradlew test --tests '*WebResourcesTest'` puis `./gradlew build` — Expected: PASS (toute clé de `html/chronicles_editor/*` couverte et présente en fr/en) puis BUILD SUCCESSFUL.
- [ ] **Step 3: Vérifier en jeu** (verrou) avec un compte staff : créer un chapitre, deux quêtes, les lier à la souris, changer forme et couleur, ajouter un objectif `item` par le sélecteur (recherche « oak »), une récompense `eclats` ; saisir « Écluse » (accent) et un nombre au pavé numérique ; capture d'écran.
- [ ] **Step 4: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : page MCEF de l'éditeur (canevas, liens, sélecteur d'objets)"`

---

### Task 14: Toast natif à la DA et visuels (validation bloquante)

**Files:**
- Create: `client/toast/SkyzerToast.java` ; Modify: `client/chronicles/ChroniclesClientPackets.java`
- Create (après validation) : `assets/skyzer_beyond/textures/item/chronicles_book.png`

**Interfaces:**
- Consumes: `Toast` (vérifié par `javap` : `Visibility render(GuiGraphics, ToastComponent, long)`, `width()`, `height()`), `ToastComponent.addToast(Toast)`, `QuestToastPacket`.
- Produces:
  - `SkyzerToast implements Toast` ; `enum Kind { QUEST, CONTRACT, CODEX, DAILY }` (couleur d'accent : QUEST or `#FAC775`, CONTRACT Engrenage `#fbbf24`, CODEX Étoiles `#a855f7`, DAILY Sève `#34d399`) ; `static void show(Kind kind, Component title, Component subtitle, ItemStack icon)`. Rendu : 160×32, fond `#0d1117` à 92 %, bordure 1 px `#21262d`, losanges dorés `#c9850a` aux 4 coins, icône 16×16 à gauche, titre couleur d'accent, sous-titre `#8b949e`, durée 5 000 ms × `getNotificationDisplayTimeMultiplier()`, son `AMETHYST_BLOCK_CHIME` au premier rendu. Pas de texture : dessiné par `GuiGraphics.fill` (peu de rectangles, note BDC sur le coût des `fill`).
  - À la réception de `QuestToastPacket` : `show(QUEST, Texts…("skyzer_beyond.chronicles.toast.complete"), titre de la quête, icône)` ; clé `skyzer_beyond.chronicles.toast.complete` « Chronique accomplie » / « Chronicle completed ».

- [ ] **Step 1: Produire les visuels** avec Blockbench (skills `blockbench-mcp`, `blockbench-texturing`) à la DA : texture 16×16 de l'objet `chronicles_book` (reliure `#0d1117`, filets et hexagone dorés `#c9850a`/`#FAC775`, lueur Sève). Si le serveur MCP Blockbench ne répond pas, le signaler à Killian et attendre.
- [ ] **Step 2: Fournir l'aperçu à Killian** (PNG agrandi ×16 du livre + capture du toast en jeu obtenue à l'étape 4) — **ÉTAPE BLOQUANTE : ne pas intégrer la texture sans sa validation écrite** ; ses demandes de retouche repassent par l'étape 1.
- [ ] **Step 3: Implement** `SkyzerToast` et le gestionnaire client.
- [ ] **Step 4: Vérifier en jeu** (verrou) : `/skz chronicles force <soi> prologue_eveil` → toast affiché à la DA, son joué ; capture.
- [ ] **Step 5: Intégrer la texture validée, `./gradlew build`, commit** `git commit -m "Chroniques : toast natif à la DA et texture du livre"`

---

### Task 15: Chapitre d'introduction de démonstration et Actes

**Files:**
- Create: sous `src/main/resources/defaults/skyzer_beyond/chronicles/` : `groups.json`, `chapters/prologue/chapter.json`, `chapters/prologue/quests/<id>.json` (8 fichiers), `reward_tables/prologue_cache.json`
- Modify: `src/main/resources/defaults/skyzer_beyond/index.txt` (M0a) : une ligne par fichier
- Test: GameTest `demoDefinitionsLoadWithoutError`

**Interfaces:**
- Consumes: formats des tâches 1-3, types de récompense M2 (`item`, `eclats`, `xp`) et M7 (`reward_table`).
- Produces : contenu (textes exacts ci-dessous ; les chapitres réels des Actes sont un **chantier de contenu de Killian**, signalé dans `tasks/todo.md`) :
  - `groups.json` : `acte_1` « I. L'Éveil de la Sève » / « I. The Awakening of the Sap » (`#1D9E75`, ordre 1) ; `acte_2` « II. Le Règne de l'Engrenage » / « II. The Reign of the Gear » (`#fb923c`, 2) ; `acte_3` « III. La Fusion des Étoiles » / « III. The Fusion of the Stars » (`#a855f7`, 3).
  - `chapters/prologue/chapter.json` : « Prologue — Le Réveil » / « Prologue — The Awakening », groupe `acte_1`, `act` 1, icône `skyzer_beyond:chronicles_book`.
  - Quêtes (id — titre fr / en — objectif — dépendances — particularités — récompenses) :
    | id | Titre | Objectif | Dépend de | Notes | Récompenses |
    |---|---|---|---|---|---|
    | `prologue_eveil` | Le Sceau reconnu / The Seal Recognised | `checkbox` | — | forme `hexagon` | `xp` 10 |
    | `prologue_bois` | La forêt se souvient / The Forest Remembers | `item` `#minecraft:logs` ×16, `consume:false` | `prologue_eveil` | | `eclats` 5,00 ⟡ (500) |
    | `prologue_etabli` | Premier ouvrage / First Work | `craft` `minecraft:crafting_table` ×1 | `prologue_bois` | | `item` `minecraft:bread` ×4 |
    | `prologue_sentinelle` | Ce qui rôde la nuit / What Prowls at Night | `kill` `minecraft:zombie` ×3 | `prologue_eveil` | forme `diamond` | `xp` 30 |
    | `prologue_seuil` | Les deux voies / The Two Paths | `xp_level` 5 | `prologue_etabli`, `prologue_sentinelle` | `dependencies.mode = any` | `reward_table` `prologue_cache` ×1 |
    | `prologue_offrande` | L'offrande au Réseau / An Offering to the Network | `item` `minecraft:iron_ingot` ×8, `consume:true` | `prologue_seuil` | | `eclats` 20,00 ⟡ (2000) |
    | `prologue_signal` | Le signal des Archives / The Archives' Signal | `command` | `prologue_offrande` | cachée tant que verrouillée ; complétée par `/skz chronicles complete` (KubeJS/CustomNPCs) | `xp` 50 |
    | `prologue_ronde` | La ronde des Éveillés / The Awakened's Round | `kill` `#minecraft:skeletons` ×5 | `prologue_seuil` | répétable, délai 86 400 s, `optional` | `eclats` 2,00 ⟡ (200) |
    Descriptions : une phrase fr + en par quête, ton des Chroniques (`LORE_ET_DA.md` : Éveillés, Sève, Réseau des Comptoirs), à écrire par l'exécutant.
  - `reward_tables/prologue_cache.json` : « Cache des Éveillés » / « The Awakened's Cache » : poids 60 `item minecraft:iron_ingot ×4`, 30 `item minecraft:gold_ingot ×2`, 10 `item minecraft:diamond ×1`.
  - `defaults/skyzer_beyond/index.txt` : 11 lignes ajoutées, chemins relatifs à `config/skyzer_beyond/` (`chronicles/groups.json`, `chronicles/chapters/prologue/chapter.json`, …).

- [ ] **Step 1: Write the failing GameTest** `demoDefinitionsLoadWithoutError` : copier les défauts dans un dossier temporaire, charger → `LoadReport.errors().isEmpty()`, 3 groupes, 1 chapitre, 8 quêtes, 1 table, `prologue_signal.hiddenUntilUnlocked()`.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Write** les fichiers.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Chroniques : groupes des trois Actes et prologue de démonstration"`

---

### Task 16: Vérification en jeu (verrou obligatoire)

**Files:** aucun fichier de code (rapport dans `tasks/todo.md` à la tâche 18).

- [ ] **Step 1: Prendre le verrou** selon `docs/LANCER.md` : lire `C:\Users\killi\.claude\lancement-minecraft.txt` ; file si occupé (message à la session qui le tient) ; ligne `SKYZER_BEYOND — M7 GameTests + runServer + 2 clients + essai shaders — <heure> — fin estimée <heure+90 min>` ; programmer un rappel à l'heure de fin.
- [ ] **Step 2: GameTests** `./gradlew runGameTestServer` — preuve : ligne `All N required tests passed` (copier la ligne).
- [ ] **Step 3: Critère 25** : `./gradlew runServer` + `./gradlew runClient` (compte staff) : dans l'éditeur, créer le chapitre `essai_25`, deux quêtes liées ; arrêter le serveur (`stop`) ; relancer ; rouvrir l'éditeur → chapitre, quêtes, lien présents. Preuve : capture avant/après + contenu de `run-server/config/skyzer_beyond/chronicles/chapters/essai_25/` listé.
- [ ] **Step 4: Critère 26** (FTB Teams chargé, pas `-PsansOptionnels`) : `runClient` (`Dev`) + `runClient2` (`Dev2`) sur `runServer` ; `/ftbteams party create essai` par Dev, invitation et acceptation par Dev2 ; Dev fait progresser `prologue_sentinelle` (3 zombies) → le livre de Dev2 montre 3/3 ; chacun clique « Réclamer » et reçoit ses 30 XP ; un second clic de Dev → refusé. Preuve : captures des deux livres + lignes de log du serveur.
- [ ] **Step 5: Critères 37, 40 (part Chroniques)** : saisie d'accents et pavé numérique dans le sélecteur d'objets de l'éditeur ; aucune requête sortante (lire les requêtes réseau de la page si M0b fournit l'outil de débogage, sinon vérifier qu'aucune URL `http` n'apparaît dans `html/book/`, `html/chronicles*/` : `grep -r "http" src/main/resources/assets/skyzer_beyond/html/book src/main/resources/assets/skyzer_beyond/html/chronicles*` → aucune ligne).
- [ ] **Step 6: Sans FTB** : `./gradlew runServer -PsansOptionnels` → `Done (…)!`, aucune erreur `fr.eriniumgroup.skyzer`, livre utilisable en solo (progression par joueur).
- [ ] **Step 7: Shaders et échelle d'interface (§16, §14 bis)** : `./gradlew runClient -PwithShaders` (Embeddium + Oculus, M0b ; shader `ComplementaryReimagined` copié dans `run/shaderpacks/` et **activé**) : ouvrir le livre et l'éditeur → page affichée, lisible, sans écran noir ni scintillement ; puis, shaders actifs, `guiScale` **auto, 1, 2, 3, 4** (Options → Vidéo) : à chaque réglage, texte net, clic sur une quête et sur un onglet tombe sur l'élément visé, glisser d'une quête dans l'éditeur suit la souris. Preuve : une capture par réglage (5 + 1 sans shader), citées au rapport. Échec à un réglage = défaut à corriger avant la tâche 18.
- [ ] **Step 8: Libérer le verrou** (vider le fichier), prévenir la session suivante de la file.

---

### Task 17: Mesures de performance (§17, §14 bis)

- [ ] **Step 1: Ouverture d'écran** : chronométrer l'ouverture du livre (appui sur K → première peinture de la page, mesure par le journal de M0b s'il horodate la première peinture, sinon horodatage `System.nanoTime()` en `DEBUG` dans `client.chronicles` à l'envoi et à la première peinture) sur 10 ouvertures ; objectif < 300 ms (§14 bis). Noter les 10 valeurs.
- [ ] **Step 2: Coût des trackers** : serveur avec les 2 clients et le prologue actif, Spark si présent (`/spark profiler --timeout 60`) sinon `/forge tps` avant/après activation de quêtes de visite et de possession ; relever la part de `VisitTicker`/`PossessionTicker` (ms/tick). Aucune valeur non mesurée dans le rapport.
- [ ] **Step 3: Pagination** : vérifier que l'état envoyé au livre ne contient que le chapitre demandé (taille du JSON journalisée en `DEBUG`) ; noter la taille pour le prologue.

---

### Task 18: Suivi, leçons, base de connaissances, commit

- [ ] **Step 1:** `tasks/todo.md` : cocher M7, lister les preuves (lignes de log, captures), noter « Chantier de contenu (Killian) : chapitres des Actes I-III » et les écarts au contrat de ce plan.
- [ ] **Step 2:** `tasks/lessons.md` : une ligne par piège rencontré (format `[date] | ce qui a mal tourné | cause | règle`).
- [ ] **Step 3:** `D:\BDC` : forme générale de tout piège réutilisable (API FTB Teams, `Toast`, MCEF), selon `D:\BDC\Conventions.md`, puis `python D:\BDC\outils\verifier.py`.
- [ ] **Step 4:** `git status` ; `git add` des seuls fichiers de ce plan ; `git commit -m "M7 Chroniques : vérification en jeu et suivi"` ; `git push origin master` (dépôt public : relire le diff, aucun secret ni asset extrait d'un autre mod).

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Équivalent de FTB Quests (§10.1) | 2-13 |
| Progression par équipe FTB Teams, joueur seul = sa propre équipe (§10.1) | 6, 7 |
| FTB Teams optionnel, sans lui par joueur (§2.1) | 6, 16 (step 6) |
| Récompenses par joueur, chacun réclame la sienne (§10.1) | 7, 10 |
| Éditeur en jeu : canevas zoomable (§10.1) | 11 (canvas), 13 |
| Éditeur : déplacement des quêtes (§10.1) | 12 (`quest.move`), 13 |
| Éditeur : liens de dépendance tracés à la souris (§10.1) | 12 (`link.*`), 13 |
| Éditeur : formes et couleurs (§10.1) | 3, 13 |
| Éditeur : édition des objectifs et récompenses (§10.1) | 12, 13 |
| Éditeur : sélecteur d'objets avec recherche (§10.1) | 12 (`ItemSearch`), 13 |
| Contenu de zéro, rangé par Actes I-III (§10.1) | 15 (groupes), 18 (chantier de contenu signalé) |
| Guidé, pas bloquant, aucun verrou de mod/dimension (§10.1, §3.2) | Décisions, 7 (Acte sans verrou), 11 (suggestions) |
| Moteur + éditeur + chapitre d'introduction de démonstration (§10.1) | 2-15 |
| Définitions `chapters/<id>/chapter.json`, `quests/<id>.json`, `reward_tables/<id>.json` (§10.2) | 3, 5 |
| Groupes, chapitres, positions, formes (§10.2) | 3 |
| Dépendances ET / OU (§10.2) | 3, 4 |
| Quêtes cachées tant que verrouillées (§10.2) | 4, 10 |
| Répétables avec délai (§10.2) | 4, 7 |
| Progression dans une `SavedData` (§10.2) | 7 |
| Objectif posséder / livrer (id, tag, NBT) (§10.2) | 2, 8, 10 |
| Objectif crafter (§10.2) | 2, 8 |
| Objectif tuer (entité, tag) (§10.2) | 2, 8 |
| Objectif visiter biome / dimension / structure (§10.2) | 2, 8 |
| Objectif poser / casser (§10.2) | 2, 8 |
| Objectif advancement (§10.2) | 2, 8 |
| Objectif niveau d'XP (§10.2) | 2, 8 |
| Objectif case à cocher (§10.2) | 2, 10 |
| Objectif « commande » via `/skz chronicles complete` (KubeJS, CustomNPCs) (§10.2) | 2, 8 |
| Récompense objets (§10.2) | M2 `item` (utilisé tâche 15) |
| Récompense table de loot aléatoire (§10.2) | M2 `loot_table` ; M7 `reward_table` (3) |
| Récompense Éclats, XP, commande serveur (§10.2) | M2 `eclats`, `xp`, `command` |
| Récompense réputation d'un Ordre, titre (§10.2) | M8 (`reputation`, `title`), utilisables dans les quêtes |
| Récompense fragment du Codex (§10.2) | M9 (`codex_fragment`) |
| Livre « Chroniques » : objet de départ (§10.2) | 9 |
| Livre : touche (§10.2) | 9 |
| Livre = hub avec onglets Chroniques / Contrats / Ordres / Codex / Annuaire / Courrier (§10.2) | 10, 11 (Chroniques) ; M8 Contrats ; M6 Ordres, Annuaire, Courrier ; M9 Codex, Connexion |
| Toast d'achèvement à la DA (§10.2) | 14 |
| Toasts natifs, écrans MCEF (§14 bis) | 11, 13, 14 |
| ActProvider alimenté (contrat §3.10) | 6, 7 |
| JSON invalide signalé sans écrasement (§15) | 5 |
| Serveur autoritaire, faux joueurs exclus (§16) | 8, 10, 12 |
| Pas de `net.minecraft.client` hors client (§16) | 6 (`IsolationTest`), toutes |
| GUI paginées, pas de liste complète d'un coup (§17) | 10 (par chapitre), 12 (recherche par 48), 17 |
| Ouverture < 300 ms (§14 bis) | 17 |
| Interrupteur `enabled` par système (§15) | 5 (effet + GameTest `disabledChroniclesAreInert`) |
| Envoi de différences plutôt que d'états complets (§16) | 10 (`progressPatch`, `bookProgressPatchMatchesFullState`), 11 (`Kit.onPatch`) |
| Traductions des pages depuis les fichiers `lang` (§14 bis), préfixes déclarés par écran | 10 (`WebScreens.declare`), 11, 13 (`WebResourcesTest`) |
| Compatible Embeddium + Oculus avec shaders, échelle auto / HiDPI (§14 bis, §16) | 16 (step 7) |
| Visuels Blockbench validés par Killian (§0.2 bis) | 14 |
| **Critère 25** | 12 (GameTest), 16 (step 3) |
| **Critère 26** | 7 (GameTests), 16 (step 4) |
| Critères 37, 40 (part Chroniques) | 13, 16 (step 5) |
