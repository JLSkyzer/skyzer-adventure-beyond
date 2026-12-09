# M4 — Comptoir skyzéen, Messagers et terminaux manuels : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** livrer le Comptoir skyzéen (admin shop incassable, achat et rachat sur place, écran MCEF « style Amazon », catalogue JSON + éditeur staff), les Messagers (vols simulés en `SavedData`, sans aucun chunk forcé) et les deux terminaux **manuels** (commande, expédition) avec leur statut de vol.

**Architecture:** trois couches. (1) `shop` : catalogue immuable lu en JSON, `ShopService` qui décide de tout (prix, stock, limites, réputation, solde) et un `ShopLedger` (`SavedData`) pour l'état variable. (2) `messenger` : mathématiques de vol pures (`FlightMath`, testées en JUnit), un `MessengerService` (`SavedData`) qui tient registre des terminaux, files, vols et livraisons en attente, et qui avance par pas de 20 ticks **sans jamais lire le monde** hors des chunks déjà chargés. (3) Blocs, menus et pages MCEF par-dessus ; le Messager visible est un **rendu client** calculé à partir de la trajectoire envoyée aux joueurs proches (pas d'entité).

**Tech Stack:** Forge 47.4.20 (MC 1.20.1, mappings officiels, Java 17), `SavedData`, `Codec`/`JsonOps`, `ItemStackHandler`, `RenderLevelStageEvent`, MCEF via le socle M0b, JUnit 5, GameTests Forge.

**Spec:** `CAHIER_DES_CHARGES.md` §7.1, §7.2, §7.3, §7.4, §7.5 (terminaux manuels), §9.6 (Comptoir et terminaux), §16, §17, §18 n° 12-16 et 20. Contrat : `docs/ARCHITECTURE.md`.

**Dépendances :** M0a (`SkyzerServerConfig`, `DataDir`, `ModRegistries`, `SkyzerNetwork`/`PacketRegistrar`/`Guard`, `AtomicFiles`/`JsonFiles`/`SkyzerData`/`SaveOnStop`, `Perms`/`SkyzerPermissions`, `Texts`/`Formats`, `ProtectedBlock`/`OwnedBlockEntity`/`Ownership`, `MailService`/`Mail`/`MailKind`, `SkyzerOrder`/`ReputationService`) ; M0a `SkzRoot`, `DataDir.installDefaults` ; M0b (`WebScreens.declare`, `WebActionRouter`/`WebActionHandler`, `WebSessions`, `WebNet.open/push/close/openMenu`, `WebJson.item/text`, `HybridMenu`/`WebSlotZone`, `HybridWebScreen`, `WebI18n`, kit `html/kit/`) ; M2 (`EconomyService`, `TxResult`, `TxType`, `Money`). Consommé ensuite par : M5 (hooks `BuybackPricer`, `TrendProvider`, `TerminalCaps`, `MessengerService`), M10 (F3 : `MessengerService.flightsOf`), M12bis (pose du `comptoir` et du `terminal_commande` par les repères du spawn).

**Critères §18 :** 12, 13, 14, 15, 16, 20 (et 36 pour le démarrage du serveur avec ce système ; 28 partiellement : masquage des articles réservés, complété par M8).

## Global Constraints

- Minecraft 1.20.1, Forge **47.4.20**, Java 17, mappings `official` ; aucune API 1.21/NeoForge.
- Argent : `long` de **centimes**, jamais `double`/`float` pour un montant ; affichage par `Money.format` (`1 234,50 ⟡` / `1,234.50 ⟡`).
- Tout texte visible par une clé présente dans `en_us.json` **et** `fr_fr.json` (`skyzer_beyond.shop.*`, `skyzer_beyond.messenger.*`, `block.skyzer_beyond.*`). Seul le contenu du catalogue (noms, descriptions écrits par Killian) est une donnée JSON par langue (voir « Écarts »).
- Ids de registre imposés par `reperes.json` : `comptoir`, `terminal_commande` (tels quels). Autres ids en anglais `snake_case` : `shipping_terminal`.
- Écrans : **tous** en MCEF (M0b), pages dans `assets/skyzer_beyond/html/<screen>/`, aucune ressource distante. Chaque écran est déclaré par `WebScreens.declare("<id>", préfixes…)` dans `ShopSetup`/`MessengerSetup`, avec les préfixes de clés que sa page reçoit (contrat i18n de M0b : `WebI18n.select` envoie `skyzer_beyond.web.kit.*`, `skyzer_beyond.web.<id>.*` et les préfixes déclarés) — `comptoir` : `skyzer_beyond.shop.ui.` ; `shop_editor` : `skyzer_beyond.shop.editor.` ; `terminal_commande` : `skyzer_beyond.shop.ui.`, `skyzer_beyond.messenger.terminal.`, `skyzer_beyond.messenger.status.`, `skyzer_beyond.messenger.phase.` ; `shipping_terminal` : les mêmes (aperçu de rachat par `catalog.js`) ; toute clé lue par une page (`data-i18n`, `Kit.t('…')`, y compris dans le composant partagé `html/catalog/catalog.js`) est couverte (`WebResourcesTest` de M0b, `CatalogPageKeysTest` en Task 6) ; actions par `WebActionRouter.register(screen, action, (ServerPlayer p, JsonObject payload) -> …)` (acceptées seulement pour l'écran ouvert par ce joueur) ; le bloc visé est **toujours** `WebSessions.pos(p)`, jamais une position lue dans le payload ; état complet à l'ouverture (`init` de `WebNet.open`/`openMenu`), réponse à une action par `WebNet.push(p, screen, state)`, et **poussées fréquentes en différences** : `WebNet.patch(p, screen, mergePatch)` (JSON Merge Patch RFC 7386, paquet `S2CWebPatch`, page abonnée par `Kit.onPatch(fn)`) — c'est le cas du statut des Messagers toutes les 20 ticks (Task 9) ; objets et textes envoyés aux pages par `WebJson.item(ItemStack)` / `WebJson.text(Component)` (le client résout icône et nom). Écrans avec cases : menu qui implémente `web.HybridMenu` (`webScreen()`, `panelWidth()`, `panelHeight()`, `zones()` en `WebSlotZone(id, x, y, columns, rows)`), ouvert par `WebNet.openMenu(...)`, écran client `extends HybridWebScreen<M>` enregistré par `MenuScreens.register` ; écrans sans case : `WebNet.open(p, screen, init, pos)`, écran client par défaut (`PageWebScreen`). Limites du socle : action ≤ 32 768 caractères, état ≤ 262 144, 20 actions/s/joueur.
- Chaque action reçue d'un client : `Guard.realPlayer`, `Guard.near(p, pos, 8.0)` si un bloc est en jeu, quantités `Guard.between(count, 1, 4096)`, chaînes `Guard.shortString(s, 64)`, payload ≤ 32 Kio. Le client n'envoie jamais un prix ni un solde.
- Objets en transit (cargaisons, livraisons en attente) **uniquement** dans la `SavedData` `skyzer_beyond_messenger` ; aucune écriture forcée d'une `SavedData` hors de la sauvegarde du jeu (note BDC « SavedData … arrêt brutal »).
- **Aucun chunk forcé**, aucune lecture de bloc hors chunk chargé (`level.hasChunk(cx, cz)` avant tout `getBlockEntity`) ; simulation des vols toutes les **20 ticks**, coût indépendant du nombre de chunks.
- 1 Messager par terminal (`TerminalCaps.BASE`), soute de base **9 piles**, coordonnées de statut arrondies à **±16 blocs** (`Formats.approxPos(pos, 16)`).
- DA (`LORE_ET_DA.md`) : panneaux `#0d1117` à ~92 %, bordure `#21262d` 1 px, coins losange doré `#c9850a`, titres Cinzel, prix en or `#fbbf24` suivi de `⟡`, Sève `#1D9E75` = confirmer, Engrenage `#fb923c` = acheter/payer, erreur `#ef4444`, tendance ▲ `#34d399`, ▼ `#ef4444`, = `#8b949e`.
- Faux joueurs (déployeur Create, Mekanism) : refusés **avant** toute comparaison d'UUID (note BDC déployeur).
- Tout lancement de Minecraft suit `docs/LANCER.md` (verrou partagé, heure de fin, rappel).
- **Commit puis `git push origin master` après chaque tâche vérifiée** : dépôt **public** `origin` (https://github.com/JLSkyzer/skyzer-adventure-beyond), branche `master` ; seulement les fichiers de la tâche (`git status` et `git diff` relus avant), jamais de secret, de jar ni d'asset extrait d'un autre mod. Chaque étape « Commit » de ce plan est suivie de ce `git push`.

## Décisions [à toi] tranchées

1. **Partie visible du Messager : rendu client depuis la trajectoire, aucune entité.** Raison : une entité devrait naître et mourir à chaque frontière de chunk chargé, serait sauvegardée dans les chunks (risque de doublon d'état avec la `SavedData`), exposée aux commandes `/kill`, aux nettoyeurs d'entités, à Jade et aux plafonds d'apparition ; le rendu client est intouchable par construction (§3.2 « Messagers intouchables ») et ne coûte rien au serveur quand personne ne regarde. Le serveur envoie aux joueurs proches la jambe de vol (départ, arrivée, tick de début, durée) ; le client interpole.
2. **Redémarrage : le temps du vol est figé pendant l'arrêt.** Les vols sont datés en ticks de jeu (`server.overworld().getGameTime()`), qui ne courent pas serveur éteint. Raison : résultat déterministe (un arrêt de maintenance ne livre pas tout d'un coup ni ne double rien), même base de temps que les GameTests et que la `SavedData`. Documenté dans le commentaire du réglage `messenger.timeBase` du `.toml` et dans la Javadoc de `FlightMath`.
3. **Inter-dimension** : distance horizontale après mise à l'échelle par `DimensionType.coordinateScale()` (comme un portail du Nether), plus un temps et des frais supplémentaires : forfait (`interDimExtraSeconds` = 60, `interDimFeeCents` = 500) ou surcharge par paire non ordonnée (`interDimPairs`, lignes `dimA|dimB|secondes|centimes`). La première moitié de la jambe se passe dans la dimension de départ, la seconde dans celle d'arrivée ; à mi-parcours le client montre l'éclat de disparition puis de réapparition.
4. **Paiement d'une commande par terminal** : prix + frais de port débités **à la commande** (même mise en file) ; la cargaison est un gabarit d'objets figé à la commande (un article retiré du catalogue pendant le vol n'annule rien). **Frais d'une expédition** : débités au départ ; solde insuffisant = refus. Remboursement (Comptoir disparu sans autre Comptoir) = prix + frais.
5. **Terminal sans propriétaire** (posé par le spawn ou par le staff en « public ») : utilisable par tous, chaque commande appartient à l'acheteur et est livrée à **son** Relais postal (`MailKind.DELIVERY`) ; le tampon n'est pas utilisé (pas de vol entre joueurs). Le terminal d'expédition public n'existe pas : un `shipping_terminal` exige un propriétaire.
6. **Limite par joueur et par jour** : compte les achats seulement, remise à zéro à minuit du fuseau du serveur (`ZoneId.systemDefault()`). **Stock** : décrémenté par les achats, jamais remonté par les ventes (admin shop) ; réglable par l'éditeur ou `/skz shop stock`.

## Écarts au contrat (`docs/ARCHITECTURE.md`)

1. **Commande `/skz`** : réglé par M0a (écart E6 de son plan) — la racine vient de `core.command.SkzRoot.literal()` ; ce plan n'enregistre jamais sa propre racine et ajoute `SkzRoot.literal().then(Commands.literal("shop").requires(Perms.command("skz.shop", false))…)` (nœud `skyzer_beyond.command.skz.shop`) et `…then(Commands.literal("terminal").requires(Perms.command("skz.terminal", false))…)` dans ses propres `RegisterCommandsEvent`. Plus d'écart.
2. **Pas de `TxType` de remboursement** : un remboursement est un `credit` du même type que la dépense (`SHOP_BUY` pour le prix, `FEE` pour le port) avec la référence `refund:<orderId>`. À reporter en §3.11 (ou ajouter `REFUND`).
3. **Nouveaux contrats produits par ce plan**, à ajouter en §3 : `shop.ShopService`, `shop.BuybackPricer`, `shop.TrendProvider`, `shop.Trend`, `messenger.MessengerService` (dont `flightsOf(UUID owner, long now)` : **M10 enregistre lui-même** le fournisseur F3 `messengers_in_flight` = `MessengerService.get(server).flightsOf(p.getUUID(), server.overworld().getGameTime()).size()` dans son `ScreensSetup` ; M4 n'enregistre rien dans `DebugSummaryProviders`), `messenger.TerminalCaps`, `messenger.flight.FlightStatus`.
4. **Textes du catalogue** : les noms et descriptions de catégories/articles sont des tables `{"fr_fr": "…", "en_us": "…"}` dans les JSON (contenu de Killian, modifiable sans rebâtir le jar), repli sur `en_us` puis sur le nom de l'objet. Tous les textes du mod restent des clés de traduction.
5. **Comptoir « staff seulement »** : réglé par M0a (écart E9) — `ComptoirBlock` surcharge `ProtectedBlock.staffOnly()` → `true`. Plus d'écart.
6. **Ids** : `shipping_terminal` (règle §1, anglais) alors que le terminal de commande garde `terminal_commande` (imposé par `reperes.json`).

## Review Focus

1. **Inventaire plein ou joueur en créatif à l'achat direct** : l'achat doit être refusé en entier, argent intact ; en créatif, `Inventory.add` détruit ce qui ne rentre pas (note BDC) — `PlayerInventorySink` simule puis insère avec `instabuild` coupé. Test : `achatRefuseSiInventairePlein`, `achatEnCreatifNePerdRien` (Task 2).
2. **Panier forgé par un client modifié** : même article sur deux lignes pour contourner la limite du jour, quantité 0, négative ou 99 999, id inconnu, 200 lignes. Les quantités se cumulent par article avant contrôle ; tout hors bornes rejette le panier entier. Test : `panierCumuleLesLignesDuMemeArticle`, `panierHorsBornesRefuse` (Task 2).
3. **Terminal public du spawn** : un joueur commande sur le terminal du spawn ; les objets ne doivent pas atterrir dans un tampon commun. Test : `terminalPublicLivreAuRelaisDeLAcheteur` (Task 9).
4. **Comptoir retiré pendant des vols** : redirection vers le plus proche, sinon retour et remboursement prix + port, cargaison de vente rendue. Tests : `comptoirRetireRedirigeLeVol`, `dernierComptoirRetireRembourse` (Task 8).
5. **Terminal dont le chunk est déchargé au retour, ou terminal démonté puis reposé ailleurs** : la livraison attend dans la `SavedData` sans charger le chunk, puis entre dans le tampon au chargement, ou suit le terminal reposé. Tests : `livraisonAttendLeChargementDuTerminal` (Task 8), `terminalReposeRecoitSaLivraison` (Task 9).

---

## Structure des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/
  shop/
    ShopSetup.java  ShopContent.java  ShopConfig.java  ShopPermissions.java
    catalog/  CatalogText.java  ItemMatch.java  RepRequirement.java  Category.java  Article.java
              ShopCatalog.java  ShopQuery.java  ShopSort.java  CatalogPage.java  CatalogLoader.java  CatalogWriter.java
    ShopService.java  ShopLedger.java  CartLine.java  ShopCarts.java  ItemSink.java  PlayerInventorySink.java
    Quote.java  PurchaseResult.java  Reservation.java  SaleResult.java  Buyback.java
    OrderRecord.java  OrderLine.java  OrderChannel.java  OrderStatus.java
    BuybackPricer.java  TrendProvider.java  Trend.java
    block/  ComptoirBlock.java  ComptoirBlockEntity.java  ComptoirItem.java
    web/    ComptoirHandlers.java  ShopEditorMenu.java  ShopEditorHandlers.java  CatalogJson.java
    command/ShopCommands.java
  messenger/
    MessengerSetup.java  MessengerContent.java  MessengerConfig.java
    flight/  Waypoint.java  LegKind.java  Leg.java  FlightMath.java  InterDimRules.java  ComptoirPicker.java
             FlightSettings.java  FlightKind.java  Flight.java  FlightPhase.java  FlightStatus.java
    MessengerService.java  TerminalRef.java  TerminalCaps.java  QueuedJob.java  OrderResult.java  ShipResult.java
    terminal/ AbstractTerminalBlock.java  AbstractTerminalBlockEntity.java  OrderTerminalBlock.java
              OrderTerminalBlockEntity.java  ShippingTerminalBlock.java  ShippingTerminalBlockEntity.java
              TerminalMenu.java  TerminalHandlers.java  TerminalStatusJson.java
    net/      MessengerNet.java  S2CFlightTracks.java
  client/shop/ShopClient.java
  client/messenger/ MessengerClient.java  ClientFlights.java  MessengerRenderer.java  MessengerModel.java
  gametest/ ShopGameTests.java  ComptoirGameTests.java  MessengerGameTests.java  TerminalGameTests.java  MessengerPerfGameTests.java
src/main/resources/assets/skyzer_beyond/
  html/comptoir/{index.html,comptoir.css,comptoir.js}  html/catalog/catalog.js (composant partagé)
  html/shop_editor/…  html/terminal_commande/…  html/shipping_terminal/…
  blockstates/ models/block/ models/item/ textures/block/ textures/entity/messenger.png
src/test/java/fr/eriniumgroup/skyzer/
  shop/catalog/CatalogTest.java   messenger/flight/FlightMathTest.java  messenger/flight/InterDimRulesTest.java
  messenger/flight/ComptoirPickerTest.java
```

---

### Task 1 : Catalogue — modèle, lecture JSON, requête paginée

**Files:**
- Create: `shop/catalog/CatalogText.java`, `ItemMatch.java`, `RepRequirement.java`, `Category.java`, `Article.java`, `ShopCatalog.java`, `ShopQuery.java`, `ShopSort.java`, `CatalogPage.java`, `CatalogLoader.java`, `CatalogWriter.java`
- Create: `shop/ShopConfig.java` (+ appel `ShopConfig.define(b)` ajouté dans `SkyzerServerConfig`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/shop/catalog/CatalogTest.java`

**Interfaces:**
- Consumes: `DataDir.of("shop")`, `JsonFiles.read/write`, `AtomicFiles.write`, `SkyzerOrder`.
- Produces :
  - `record CatalogText(Map<String,String> byLocale)` (nom distinct de `chronicles.model.LocalizedText` de M7, qui porte en plus une clé de traduction ; ne pas confondre) ; `String resolve(String locale)` (locale exacte → `en_us` → `""`) ; `CODEC`.
  - `enum ItemMatch { STRICT, ID }` (JSON `"strict"`/`"id"`).
  - `record RepRequirement(SkyzerOrder order, int tier)` ; `CODEC` (`{"order":"seve","tier":2}`).
  - `record Category(String id, CatalogText name, int order, String icon)` (`icon` = id d'objet) ; `CODEC`.
  - `record Article(String id, ResourceLocation item, Optional<CompoundTag> nbt, ItemMatch match, OptionalLong buyPrice, OptionalLong sellPrice, OptionalLong stock, OptionalInt dailyLimit, Optional<RepRequirement> reputation, String category, int order, CatalogText name, CatalogText description, boolean acceptDamaged, boolean acceptEnchanted)` ; `CODEC` ; `boolean buyable()`, `boolean sellable()`.
  - `final class ShopCatalog` (immuable) : `List<Category> categories()`, `Optional<Article> article(String id)`, `List<Article> articles()`, `CatalogPage query(ShopQuery q, Predicate<Article> visible, Function<Article,Long> sortPrice, Function<Article,Trend> trend, String locale)`.
  - `record ShopQuery(String text, String category, ShopSort sort, int page, boolean sellTab)` ; `enum ShopSort { PRICE_ASC, PRICE_DESC, NAME, TREND }`.
  - `record CatalogPage(List<Article> items, int page, int pages, int total)`.
  - `CatalogLoader.load(Path dir) → LoadReport(ShopCatalog catalog, List<String> warnings)`.
  - Fichiers d'exemple (contrat M0a, `DataDir.installDefaults`) : `src/main/resources/defaults/skyzer_beyond/shop/categories.json` et `defaults/skyzer_beyond/shop/articles/{materiaux,magie,tech,espace}.json`, **chacun listé sur sa ligne** dans `src/main/resources/defaults/skyzer_beyond/index.txt` (`shop/categories.json`, `shop/articles/materiaux.json`, …) ; copiés dans `config/skyzer_beyond/shop/` au démarrage sans jamais écraser. Aucun code d'écriture d'exemples dans ce plan.
  - `CatalogWriter.saveArticle(Path dir, Article a)`, `deleteArticle(Path dir, String id)`, `saveCategories(Path dir, List<Category>)`.
  - `ShopConfig` : `enabled` (true), `pageSize` (12, bornes 4-48), `maxCartLines` (32), `ordersHistory` (50).

Format des fichiers (décidé ici) : `config/skyzer_beyond/shop/categories.json` (liste de `Category`) et `config/skyzer_beyond/shop/articles/<category>.json` (liste d'`Article` de cette catégorie). Prix en **centimes** dans le JSON (`"buyPrice": 250` = 2,50 ⟡) ; `null`/absent = désactivé. `nbt` en SNBT (`TagParser.parseTag`).

- [ ] **Step 1 : écrire le test qui échoue**

```java
class CatalogTest {
    @TempDir Path dir;

    @Test void lArticleCompletSeLitAvecTousSesChamps() {
        // fichier articles/materiaux.json avec un article portant tous les champs §7.2
        Article a = load(ARTICLE_COMPLET).article("fer").orElseThrow();
        assertEquals(new ResourceLocation("minecraft", "iron_ingot"), a.item());
        assertEquals(ItemMatch.ID, a.match());
        assertEquals(OptionalLong.of(250), a.buyPrice());
        assertEquals(OptionalLong.of(120), a.sellPrice());
        assertEquals(OptionalLong.of(340), a.stock());
        assertEquals(OptionalInt.of(64), a.dailyLimit());
        assertEquals(Optional.of(new RepRequirement(SkyzerOrder.ENGRENAGE, 2)), a.reputation());
        assertEquals("materiaux", a.category());
        assertEquals("Lingot de fer", a.name().resolve("fr_fr"));
        assertFalse(a.acceptDamaged());
    }
    @Test void unPrixAbsentDesactiveLAchatOuLeRachat() { /* buyPrice absent → !buyable() ; sellPrice null → !sellable() */ }
    @Test void unFichierInvalideEstSignaleIgnoreEtNonReecrit() {
        // articles/tech.json = "{ pas du json" ; octets et date du fichier identiques après load ; warnings.size() == 1 ;
        // les articles des autres fichiers sont chargés
    }
    @Test void unIdEnDoubleGardeLePremierEtAvertit() {}
    @Test void laRechercheIgnoreCasseEtAccents() { /* "LINGOT", "lingot" et "lingôt" trouvent "Lingot de fer" ; "iron_ingot" aussi (id d'objet) */ }
    @Test void laPaginationDonneDouzeParPage() { /* 30 articles, pageSize 12 → pages == 3, page 2 contient 6 articles */ }
    @Test void leTriParPrixEtParNom() { /* PRICE_ASC, PRICE_DESC, NAME (ordre de la locale fr_fr) ; ex-aequo départagés par order puis id */ }
    @Test void unArticleInvisibleNeSortNiEnListeNiEnRecherche() { /* visible = a -> !a.id().equals("reserve") */ }
    @Test void lesFichiersDExempleSeLisentEtSontListes() {
        // load(Path.of("src/main/resources/defaults/skyzer_beyond/shop")) : 4 catégories materiaux, magie, tech, espace ;
        // au moins 3 articles ; warnings vide ; chaque fichier de ce dossier figure dans defaults/skyzer_beyond/index.txt
    }
    @Test void lEditeurReecritLeFichierDeLaCategorieEtLeRelit() { /* saveArticle puis load → article égal */ }
}
```

- [ ] **Step 2 : lancer — doit échouer** : `./gradlew test --tests 'fr.eriniumgroup.skyzer.shop.catalog.CatalogTest'` → échec de compilation (classes absentes).
- [ ] **Step 3 : implémenter** les types ci-dessus. Recherche : normaliser par `Normalizer.Form.NFD` + suppression des diacritiques + `toLowerCase(Locale.ROOT)`, sur le nom résolu et l'id d'objet. `sortPrice` reçu en paramètre (prix d'achat dans l'onglet Acheter, prix de rachat courant dans l'onglet Vendre, fourni par `ShopService`). Un objet inconnu au registre n'est **pas** filtré ici (test sans registre) : `ShopService` le fera (Task 2).
- [ ] **Step 4 : lancer — doit passer** (même commande) : 10 tests verts.
- [ ] **Step 5 : commit** — `git add src/main/java/fr/eriniumgroup/skyzer/shop/catalog src/main/java/fr/eriniumgroup/skyzer/shop/ShopConfig.java src/main/java/fr/eriniumgroup/skyzer/core/config/SkyzerServerConfig.java src/test/java/fr/eriniumgroup/skyzer/shop` puis `git commit -m "Comptoir : modèle du catalogue JSON, recherche, tri et pagination"`.

---

### Task 2 : `ShopService` et `ShopLedger` — achat direct, rachat, stock, limites, réputation

**Files:**
- Create: `shop/ShopService.java`, `ShopLedger.java`, `CartLine.java`, `ShopCarts.java`, `ItemSink.java`, `PlayerInventorySink.java`, `Quote.java`, `PurchaseResult.java`, `Reservation.java`, `SaleResult.java`, `Buyback.java`, `OrderRecord.java`, `OrderLine.java`, `OrderChannel.java`, `OrderStatus.java`, `BuybackPricer.java`, `TrendProvider.java`, `Trend.java`, `ShopSetup.java`, `ShopPermissions.java`
- Create: `gametest/ShopGameTests.java`
- Modify: `SkyzerBeyond.java` (appel `ShopSetup.init(modBus)`)

**Interfaces:**
- Consumes: `EconomyService.get(server).balance/debit/destroy/credit`, `TxType.SHOP_BUY/SHOP_SELL/FEE`, `ReputationService.get(server).tier(UUID, SkyzerOrder)`, `SkyzerData.get(server, "shop", ShopLedger::load, ShopLedger::new)`, Task 1.
- Produces (utilisés par Task 4, 7, 8 et par M5) :
  - `record CartLine(String articleId, int count)`.
  - `interface ItemSink { boolean canAccept(List<ItemStack> stacks); void accept(List<ItemStack> stacks); }` ; `PlayerInventorySink(ServerPlayer)`.
  - `record Quote(long itemsCents, long feeCents, long totalCents, List<OrderLine> lines, Optional<Component> error)`.
  - `record PurchaseResult(boolean ok, String orderId, long totalCents, Component message)`.
  - `record Reservation(String orderId, UUID buyer, List<OrderLine> lines, List<ItemStack> goods, long itemsCents, long feeCents)`.
  - `record SaleResult(long creditedCents, List<ItemStack> rejected, List<OrderLine> sold)`.
  - `record OrderLine(String articleId, ResourceLocation item, int count, long cents)` ; `enum OrderChannel { COMPTOIR, TERMINAL }` ; `enum OrderStatus { DELIVERED, QUEUED, IN_FLIGHT, AWAITING_PICKUP, MAILED, REFUNDED, SOLD }` ; `record OrderRecord(String id, long epochMillis, OrderChannel channel, boolean sale, List<OrderLine> lines, long totalCents, long feeCents, OrderStatus status)`.
  - `interface BuybackPricer { long quote(Article a, int count, long nowTick); long commit(Article a, int count, long nowTick); }` — total en centimes pour `count` unités ; `commit` enregistre la vente (M5 y branche le marché vivant). Défaut : `sellPrice × count` sans état.
  - `enum Trend { UP, DOWN, FLAT }` ; `interface TrendProvider { Trend trend(Article a, long nowTick); }` — défaut `FLAT`.
  - `ShopService` :
    - `static ShopService get(MinecraftServer server)` ; `static void setBuybackPricer(BuybackPricer p)` ; `static void setTrendProvider(TrendProvider t)` ;
    - `ShopCatalog catalog()` ; `LoadReport reload()` (garde l'ancien catalogue si le dossier est illisible) ;
    - `boolean visibleTo(UUID viewer, Article a)` (réputation : `ReputationService.tier ≥ a.reputation().tier`) ;
    - `CatalogPage query(UUID viewer, ShopQuery q, String locale)` ;
    - `long buybackUnitPrice(Article a, long nowTick)` (= `pricer.quote(a, 1, now)`), `Trend trend(Article a, long nowTick)` ;
    - `Quote quote(UUID buyer, List<CartLine> lines, long feeCents)` ;
    - `PurchaseResult purchase(UUID buyer, List<CartLine> lines, ItemSink sink, OrderChannel channel)` — achat direct ;
    - `Either<Reservation, Component> reserve(UUID buyer, List<CartLine> lines, long feeCents)` — achat par terminal : débite, réserve stock et limite, rend le gabarit d'objets (`com.mojang.datafixers.util.Either`) ;
    - `void refund(Reservation r)` — rend prix + port (`credit` `SHOP_BUY` et `FEE`, ref `refund:<orderId>`), remet stock et compteur du jour ;
    - `SaleResult sell(UUID seller, List<ItemStack> goods, long nowTick, OrderChannel channel)` ;
    - `Optional<Article> buybackArticle(ItemStack s)` ;
    - `void registerComptoir(GlobalPos p)`, `void unregisterComptoir(GlobalPos p)`, `Set<GlobalPos> comptoirs()` ;
    - `List<OrderRecord> orders(UUID player, int page)` (10 par page, 50 gardées), `void setOrderStatus(UUID player, String orderId, OrderStatus s)` ;
    - `void setStock(String articleId, OptionalLong remaining)`.
  - `ShopCarts` (mémoire, non persisté) : `List<CartLine> get(UUID)`, `void set(UUID, String articleId, int count)` (0 = retire), `void clear(UUID)`.
  - `Buyback.accepts(Article a, ItemStack s)` : correspondance (`STRICT` = id et NBT égaux, absent = absent ; `ID` = id seul), puis refus si `s.isDamaged() && !a.acceptDamaged()` ou `s.isEnchanted() && !a.acceptEnchanted()`.
  - `ShopPermissions` : `EDIT = "skyzer_beyond.shop.edit"` (défaut faux, le staff passe par `Perms.isStaff`). Pas de nœud de pose : la pose du Comptoir est réservée au staff par le mécanisme **unique** de M0a (`ProtectedBlock.getStateForPlacement` → `null` si `staffOnly()` et poseur non staff, ou poseur absent / `FakePlayer`).

Règles fixées : le panier est rejeté **entier** si une ligne est invalide ; les lignes du même article sont **cumulées** avant les contrôles ; bornes `1 ≤ count ≤ 4096` par ligne, ≤ `maxCartLines` lignes ; un article dont l'objet n'existe pas au registre est écarté au `reload` avec un avertissement ; contrôles dans l'ordre : article achetable → visible (réputation) → stock → limite du jour → place (`sink.canAccept`) → solde (`balance ≥ total`) ; puis, dans le même appel serveur : `debit(SHOP_BUY)` du prix, `destroy(FEE)` du port s'il y en a, stock, compteur, `sink.accept`, historique. `ShopLedger` (`SavedData` `skyzer_beyond_shop`) : stock restant par article, compteurs du jour `(LocalDate, UUID, articleId) → n` (purgés au changement de date), registre des Comptoirs, historique des commandes par joueur.

`PlayerInventorySink` : `canAccept` simule sur une **copie** des 36 cases ; `accept` insère avec `player.getAbilities().instabuild` mis à faux dans un `try/finally` (note BDC « Inventory.add en créatif »), ce qui ne rentre pas (impossible après `canAccept`) part au Relais postal (`MailKind.DELIVERY`) plutôt que d'être perdu.

- [ ] **Step 1 : écrire les GameTests qui échouent** (`@GameTestHolder(SkyzerBeyond.MOD_ID)`, gabarit vide fourni par M0a ; acheteur = UUID fixe crédité par `EconomyService.credit(…, TxType.ADMIN, "test")` ; `ItemSink` de test = `SimpleContainer` de 9 cases ; catalogue injecté par `ShopService.get(server).reloadFrom(ShopCatalog)` — méthode de test publique documentée comme telle, qui ne touche pas aux fichiers)

```java
@GameTest void achatDirectDebiteEtLivre(GameTestHelper h) {
    // solde 1 000,00 ⟡ ; article fer buyPrice 250 ; panier fer × 10
    // → ok, solde == 100000 - 2500, sink contient 10 iron_ingot, historique: 1 OrderRecord COMPTOIR DELIVERED total 2500
}
@GameTest void achatRefuseSiSoldeInsuffisant(GameTestHelper h) { /* solde 10,00 ; fer × 10 → ok=false, solde 1000, sink vide */ }
@GameTest void achatRefuseSiInventairePlein(GameTestHelper h) { /* sink plein → refus, solde intact, stock intact */ }
@GameTest void achatEnCreatifNePerdRien(GameTestHelper h) { /* PlayerInventorySink, joueur créatif inventaire plein → refus, rien détruit */ }
@GameTest void panierCumuleLesLignesDuMemeArticle(GameTestHelper h) { /* dailyLimit 64 ; lignes fer×40 + fer×40 → refus (80 > 64) */ }
@GameTest void panierHorsBornesRefuse(GameTestHelper h) { /* count 0, -5, 5000, id inconnu, 33 lignes → refus, aucun débit */ }
@GameTest void stockDecrementeEtEpuise(GameTestHelper h) { /* stock 15 ; fer×10 ok → reste 5 ; fer×10 refus "stock" */ }
@GameTest void limiteDuJourParJoueur(GameTestHelper h) { /* dailyLimit 16 ; A achète 16 ok, A achète 1 refus, B achète 16 ok */ }
@GameTest void articleReserveInvisibleSousLePalier(GameTestHelper h) {
    // reputation ETOILES tier 1 ; tier(acheteur)=0 → query ne le liste pas, purchase refusé ;
    // ReputationService.add(acheteur, ETOILES, …) jusqu'au palier 1 → listé (critère 28, paliers de M8 ou défaut de M0a)
}
@GameTest void rachatRefuseEndommageOuEnchanteSaufArticle(GameTestHelper h) {
    // épée en fer endommagée : article acceptDamaged=false → rejected ; acceptDamaged=true → vendue ;
    // pioche enchantée : acceptEnchanted=false → rejected
}
@GameTest void venteDirecteCrediteAuPrixDuPricer(GameTestHelper h) { /* sellPrice 120 ; vend 10 → +1200, SHOP_SELL ; pricer de test qui rend la moitié → +600 */ }
@GameTest void reservationPuisRemboursementRendTout(GameTestHelper h) {
    // reserve fer×10 port 400 → solde -2900, stock -10 ; refund → solde initial, stock initial, compteur du jour initial
}
```

- [ ] **Step 2 : lancer — doit échouer** : `./gradlew runGameTestServer` (verrou `docs/LANCER.md`) → compilation en échec. Lire la ligne `All N required tests passed` ou la liste des échecs (note BDC : le code de sortie seul ne prouve rien).
- [ ] **Step 3 : implémenter** les types ci-dessus. Identifiant de commande : `"C" + Long.toString(gameTime, 36) + "-" + 4 caractères aléatoires`. `ShopSetup.init` : `ShopContent` (Task 4), écouteur `ServerStartedEvent` (`reload` ; les exemples sont déjà copiés par `DataDir.installDefaults` de M0a), `declareScreens()` (statique, testable sans Forge : `WebScreens.declare("comptoir", "skyzer_beyond.shop.ui.")`, `declare("shop_editor", "skyzer_beyond.shop.editor.")`), `RegisterCommandsEvent` (Task 5), routes web (Task 6).
- [ ] **Step 4 : relancer** `./gradlew build` puis `./gradlew runGameTestServer` → les 12 tests verts, ligne `All … required tests passed` présente.
- [ ] **Step 5 : commit** — `git add` des fichiers listés, `git commit -m "Comptoir : service d'achat et de rachat atomique, stock, limites, réputation"`.

---

### Task 3 : Visuels Blockbench — Comptoir, terminaux, Messager (validation bloquante)

**Files:**
- Create (après validation seulement) : `assets/skyzer_beyond/blockstates/{comptoir,terminal_commande,shipping_terminal}.json`, `models/block/*.json`, `models/item/*.json`, `textures/block/*.png`, `textures/entity/messenger.png`, `client/messenger/MessengerModel.java` (code `LayerDefinition` exporté)
- Sources de travail (non commitées si elles embarquent des textures de mods) : `C:\Users\killi\AppData\Local\Temp\claude\…\scratchpad\blockbench\*.bbmodel`

**Interfaces:**
- Produces : `MessengerModel` (`public static final ModelLayerLocation LAYER = new ModelLayerLocation(SkyzerBeyond.id("messenger"), "main")`, `static LayerDefinition createLayer()`, parties nommées `body`, `rotor_left`, `rotor_right` pour l'animation par code) ; modèles de blocs `skyzer_beyond:block/comptoir`, `…/terminal_commande`, `…/shipping_terminal`.

- [ ] **Step 1 :** charger les skills `blockbench-mcp`, `blockbench-modeling`, `blockbench-texturing`, `blockbench-minecraft-java` ; lire les notes BDC `Blender et 3D/Blockbench/` (format Java Block **1.9.0**, rotations limitées à un axe et à -45/-22,5/0/22,5/45, export « Modded Entity » sans animation).
- [ ] **Step 2 :** modéliser à la DA : **Comptoir** (relique de pierre sombre, plateau de comptoir, hexagone double avec point doré, filets dorés `#c9850a`, lueur cyan `#38bdf8`) ; **Terminal de commande** (pupitre avec écran hexagonal et petite aire d'atterrissage, accent Engrenage `#fb923c`) ; **Terminal d'expédition** (même famille, trappe d'envoi, accent Sève `#1D9E75`) ; **Messager** (petit automate volant, corps hexagonal, deux rotors, œil cyan ; 32×32 ou 64×64 px). Textures en 16 px/bloc.
- [ ] **Step 3 : aperçu pour Killian** — captures (face, 3/4, dessus) de chaque modèle + l'export `.json`/`.java`, rassemblés dans un aperçu (images dans le scratchpad, ou artefact privé) ; **ÉTAPE BLOQUANTE** : attendre la validation explicite de Killian (ou ses retouches) avant le Step 4. En attendant, les Tasks 4-10 utilisent un modèle provisoire `minecraft:block/lodestone` et un cube 6×6 blanc pour le Messager.
- [ ] **Step 4 :** intégrer les fichiers validés ; vérifier chaque champ `rotation` exporté contre l'intention (note BDC) ; `./gradlew build`.
- [ ] **Step 5 : commit** — `git commit -m "Comptoir, terminaux et Messager : modèles et textures validés par Killian"` (fichiers d'assets du mod seulement).

---

### Task 4 : Bloc Comptoir — staff seul, incassable, plusieurs Comptoirs, ouverture de l'écran

**Files:**
- Create: `shop/ShopContent.java`, `shop/block/ComptoirBlock.java`, `ComptoirBlockEntity.java`, `ComptoirItem.java`
- Create: `gametest/ComptoirGameTests.java`
- Modify: `assets/skyzer_beyond/lang/en_us.json`, `fr_fr.json`

**Interfaces:**
- Consumes: `ProtectedBlock`, `OwnedBlockEntity`, `Ownership`, `Perms.isStaff/has`, `Guard.realPlayer`, `WebNet.open`, `ShopService.registerComptoir/unregisterComptoir`.
- Produces : `ShopContent.COMPTOIR` (`RegistryObject<Block>`, id `comptoir`), `ShopContent.COMPTOIR_ITEM`, `ShopContent.COMPTOIR_BE` ; `ComptoirBlockEntity.globalPos()`.

Règles : dureté et résistance héritées de `ProtectedBlock` (dureté **-1**, résistance `3_600_000`, `PushReaction.BLOCK`, filtre d'explosion) ; gestion (démontage, réglages) **staff seulement** (`ComptoirBlock.staffOnly()` → `true`, point d'extension de `ProtectedBlock` livré par M0a) ; `ComptoirItem` est un `BlockItem` ordinaire : la pose réservée au staff vient de `ProtectedBlock.getStateForPlacement` (M0a, `staffOnly()` → `true`) ; `ComptoirItem.place` ajoute seulement, en cas de refus par un joueur réel, le message `skyzer_beyond.shop.comptoir.place_denied` ; `ComptoirBlockEntity.onLoad` et `ComptoirBlock.onPlace` appellent `registerComptoir`, `onRemove` (bloc réellement changé) appelle `unregisterComptoir` — couvre la pose par `/setblock` et par le `.schem` du spawn (M12bis). `use` : faux joueur refusé, sinon `WebNet.open(player, "comptoir", init, pos)` (Task 6).

- [ ] **Step 1 : GameTests qui échouent**

```java
@GameTest void leComptoirResisteALaTnt(GameTestHelper h) {
    // pose comptoir en (1,2,1) ; level.explode(null, centre, 8f, Level.ExplosionInteraction.TNT) ; aussi une PrimedTnt amorcée à côté
    // attendre 100 ticks → h.assertBlockPresent(ShopContent.COMPTOIR.get(), 1, 2, 1)
}
@GameTest void leComptoirEstIncassable(GameTestHelper h) {
    // state.getDestroySpeed(level, pos) == -1f ; level.destroyBlock(pos, true, null) appelé par un faux joueur → bloc présent
}
@GameTest void unJoueurNonStaffNePeutPasPoser(GameTestHelper h) {
    // h.makeMockSurvivalPlayer() (pas un ServerPlayer) utilise ComptoirItem sur le sol → InteractionResult.FAIL, aucun bloc posé
}
@GameTest void deuxComptoirsPartagentLeCatalogueEtSontEnregistres(GameTestHelper h) {
    // pose 2 comptoirs → ShopService.comptoirs() contient les 2 GlobalPos ; retire l'un par setBlock(AIR) → 1
}
```

- [ ] **Step 2 : lancer `./gradlew runGameTestServer`** (verrou) → échec attendu.
- [ ] **Step 3 : implémenter** ; clés : `block.skyzer_beyond.comptoir` (« Comptoir skyzéen » / « Skyzer Counter »), `skyzer_beyond.shop.comptoir.place_denied`, `skyzer_beyond.shop.comptoir.manage_denied`.
- [ ] **Step 4 : relancer** → 4 tests verts (+ ceux de Task 2).
- [ ] **Step 5 : commit** — `git commit -m "Comptoir : bloc staff, incassable, registre des Comptoirs"`.

---

### Task 5 : Éditeur du catalogue (staff) et `/skz shop`

**Files:**
- Create: `shop/web/ShopEditorMenu.java`, `shop/web/ShopEditorHandlers.java`, `shop/command/ShopCommands.java`
- Create: `assets/skyzer_beyond/html/shop_editor/{index.html,shop_editor.css,shop_editor.js}`
- Create: `client/shop/ShopEditorScreen.java` (`extends HybridWebScreen<ShopEditorMenu>`)
- Modify: `gametest/ShopGameTests.java`, `client/shop/ShopClient.java` (`MenuScreens.register(ShopContent.EDITOR_MENU.get(), ShopEditorScreen::new)` dans `FMLClientSetupEvent.enqueueWork`), lang (toutes les clés de la page sous `skyzer_beyond.shop.editor.*`, préfixe déclaré en Task 2)

**Interfaces:**
- Consumes: `HybridMenu`, `WebSlotZone`, `WebNet.openMenu`, `HybridWebScreen`, `WebActionRouter.register("shop_editor", …)`, `CatalogWriter`, `ShopService.reload/setStock`, `SkzRoot.literal()`, `Perms.command("skz.shop", false)`.
- Produces : `ShopContent.EDITOR_MENU` (`MenuType<ShopEditorMenu>`) ; `ShopEditorMenu extends AbstractContainerMenu implements HybridMenu` : `webScreen()` = `"shop_editor"`, `panelWidth()` 420, `panelHeight()` 260, `zones()` = `[WebSlotZone("template", 12, 40, 1, 1), WebSlotZone("inventory", 130, 172, 9, 4)]` (valeurs à ajuster à la page, cases du menu placées aux mêmes coordonnées) ; ouverture `WebNet.openMenu(p, provider, buf -> {}, "shop_editor", init, pos)` ; actions de page `shop_editor` : `list {page,text}`, `load {id}`, `save {article}`, `delete {id}`, `save_categories {categories}`.

Comportement : le staff (`Perms.isStaff` ou `ShopPermissions.EDIT`) ouvre l'éditeur par clic accroupi-droit sur un Comptoir ou `/skz shop edit`. Menu hybride : **1 case « modèle »** (glisser un objet : id + NBT relus côté serveur depuis la case, jamais depuis la page) + inventaire du joueur ; la page autour montre la liste paginée (12) et le formulaire de tous les champs de `Article` (correspondance stricte / id seul, prix d'achat et de rachat avec case « désactivé », stock optionnel, limite/jour optionnelle, Ordre + palier requis, catégorie, ordre d'affichage, nom et description FR/EN, accepte endommagé/enchanté). `save` : validation serveur (id `[a-z0-9_]{1,48}`, prix ≥ 0 saisis et affichés par `Kit.money` (kit.js, ajouté par M2) côté page, relus et bornés en centimes côté serveur, catégorie existante) → `CatalogWriter.saveArticle` → `ShopService.reload()` → `WebNet.push` aux écrans `comptoir`, `terminal_commande` et `shop_editor` ouverts (`{"catalogChanged":true}`). Commande, enregistrée par `SkzRoot.literal().then(Commands.literal("shop").requires(Perms.command("skz.shop", false)).then(…))` : `/skz shop reload` (recharge les fichiers, renvoie le nombre d'articles et d'avertissements), `/skz shop stock <article> <n|unlimited>`, `/skz shop edit`.

- [ ] **Step 1 : GameTests qui échouent**

```java
@GameTest void lEditeurEcritLeJsonEtRecharge(GameTestHelper h) {
    // ShopEditorHandlers.save(staffUuid, payload article "cuivre" + pile modèle copper_ingot) →
    // fichier articles/materiaux.json contient "cuivre" ; ShopService.catalog().article("cuivre") présent
}
@GameTest void lEditeurRefuseUnNonStaff(GameTestHelper h) { /* save par non-staff → refus, fichier inchangé */ }
@GameTest void lEditeurRefuseDesValeursInvalides(GameTestHelper h) { /* prix -1, id "A B", catégorie inconnue → refus */ }
@GameTest void reloadRelitUnFichierEditeALaMain(GameTestHelper h) {
    // écrire un JSON à la main dans DataDir.of("shop")/articles/test.json puis exécuter "/skz shop reload" depuis la console → article présent
}
```

- [ ] **Step 2 : `./gradlew runGameTestServer`** → échec attendu.
- [ ] **Step 3 : implémenter.** Les handlers prennent `(ServerPlayer p, JsonObject payload)` et appellent une méthode `static … save(UUID actor, boolean staff, JsonObject payload, ItemStack template, ShopService s)` testable sans joueur réseau.
- [ ] **Step 4 : relancer** → verts.
- [ ] **Step 5 : commit** — `git commit -m "Comptoir : éditeur staff en jeu et /skz shop"`.

---

### Task 6 : Écran du Comptoir « style Amazon » (MCEF)

**Files:**
- Create: `shop/web/ComptoirHandlers.java`, `shop/web/CatalogJson.java`
- Create: `assets/skyzer_beyond/html/catalog/catalog.js` (composant réutilisé par les terminaux), `html/comptoir/{index.html,comptoir.css,comptoir.js}`
- Modify: lang (`skyzer_beyond.shop.ui.*` : **toutes** les clés de `comptoir.*` et du composant partagé `catalog.js`, préfixe déclaré en Task 2 et repris par les terminaux), `gametest/ShopGameTests.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/shop/web/CatalogPageKeysTest.java`

**Interfaces:**
- Consumes: `WebActionRouter.register("comptoir", action, (ServerPlayer p, JsonObject payload) -> …)`, `WebSessions.pos(p)` (le Comptoir visé), `WebNet.open/push`, `WebI18n`, `WebJson.item(ItemStack)` (icône et nom résolus par le client), `Money.format`, `ShopService`, `ShopCarts`.
- Produces : `CatalogJson.page(CatalogPage, ShopService, UUID viewer, String locale, long nowTick, OptionalLong feePerOrder) → JsonObject` et `CatalogJson.product(Article, …) → JsonObject` (réutilisés par Task 9).

Actions (`screen = "comptoir"`, toutes : `Guard.realPlayer`, `Guard.near(p, pos, 8.0)`, bornes) :
| Action | Payload | Effet / réponse (`WebNet.push`) |
|---|---|---|
| `query` | `text`(≤64), `category`(≤64), `sort` (`price_asc`,`price_desc`,`name`,`trend`), `page` (0..999), `tab` (`buy`/`sell`) | page d'articles : `id, name, item, nbt, buy, sell, stock, trend (up/down/flat), limitLeft`, `page, pages`, `balance`, `categories`, `cartCount` |
| `product` | `id` | fiche : description, prix, stock, limite restante, réputation requise (nom de l'Ordre + palier), frais de port (absent au Comptoir) |
| `cart_set` | `id`, `count` (0..4096) | panier serveur, renvoie le panier et son total (`ShopService.quote`) |
| `cart_clear` | — | panier vidé |
| `checkout` | — | `ShopService.purchase(p.getUUID(), carts.get(uuid), new PlayerInventorySink(p), COMPTOIR)` ; panier vidé si `ok` ; message |
| `sell_list` | — | objets vendables de l'inventaire regroupés par article (`Buyback.accepts`), prix unitaire courant |
| `sell` | `lines: [{id,count}]` | retire de l'inventaire les piles acceptées jusqu'à `count`, puis `ShopService.sell` ; rendu des rejetés à l'inventaire |
| `orders` | `page` | « Mes commandes » : 10 par page |

Page (DA) : en-tête « ⬡ COMPTOIR SKYZÉEN » en Cinzel + filet doré, barre de recherche, solde à droite (`#fbbf24` + ⟡) ; colonne Catégories ; grille de cartes (icône et nom venant de `WebJson.item`, `Kit.icon(item)`, prix or, flèche de tendance ▲▼=, stock) ; pagination ◂ 1 2 3 ▸ ; onglets **Acheter | Vendre | Panier (n) | Mes commandes** ; fiche produit au clic avec sélecteur de quantité et total ; tri prix / nom / tendance. Aucune chaîne en dur : toutes par `WebI18n`. Aucune donnée joueur insérée par `innerHTML` (texte par `textContent`).

- [ ] **Step 1 : GameTests qui échouent** (appel direct des handlers avec un `JsonObject` et un `ServerPlayer` de GameTest selon la note BDC « EmbeddedChannel » ; si M0a fournit une aide de joueur de test, l'utiliser)

```java
@GameTest void queryRendDouzeArticlesEtLeNombreDePages(GameTestHelper h) { /* 30 articles → items.size()==12, pages==3 */ }
@GameTest void queryLoinDuComptoirEstIgnore(GameTestHelper h) { /* joueur à 20 blocs → aucune réponse, aucun effet */ }
@GameTest void checkoutUtiliseLePanierServeurEtPasLaPage(GameTestHelper h) {
    // payload checkout portant un champ "price": 0 → ignoré ; débit = prix du catalogue
}
@GameTest void venteDepuisLInventaireRetireEtCredite(GameTestHelper h) { /* 10 fer en inventaire, sell fer×10 → 0 fer, +1200 */ }
@GameTest void unFauxJoueurNOuvrePasLeComptoir(GameTestHelper h) { /* FakePlayer use → pas d'S2CWebOpen */ }
```
```java
class CatalogPageKeysTest {   // JUnit : catalog.js vit hors du dossier de l'écran, on ne compte pas sur le suivi des <script src>
    @Test void clesDuCatalogueSousShopUi() {
        // clés Kit.t('…') / data-i18n de html/catalog/catalog.js et html/comptoir/* :
        // chacune commence par skyzer_beyond.web.kit. ou skyzer_beyond.shop.ui. et existe dans en_us.json ET fr_fr.json
    }
    @Test void ecransQuiChargentLeCatalogueDeclarentShopUi() {
        // ShopSetup.declareScreens() + MessengerSetup.declareScreens() :
        // i18nPrefixes("comptoir"), ("terminal_commande"), ("shipping_terminal") contiennent "skyzer_beyond.shop.ui."
    }
}
```

- [ ] **Step 2 : `./gradlew runGameTestServer`** → échec attendu.
- [ ] **Step 3 : implémenter** handlers + page.
- [ ] **Step 4 : relancer** → verts ; puis contrôle visuel dans Task 11 (critère 12).
- [ ] **Step 5 : commit** — `git commit -m "Comptoir : écran MCEF style Amazon (recherche, catégories, fiche, panier, commandes, vente)"`.

---

### Task 7 : Mathématiques de vol (JUnit : durée et position)

**Files:**
- Create: `messenger/flight/Waypoint.java`, `LegKind.java`, `Leg.java`, `FlightMath.java`, `InterDimRules.java`, `ComptoirPicker.java`, `FlightSettings.java`
- Create: `messenger/MessengerConfig.java` (+ `SkyzerServerConfig`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/messenger/flight/FlightMathTest.java`, `InterDimRulesTest.java`, `ComptoirPickerTest.java`

**Interfaces:**
- Produces (aucun type Minecraft sauf `ResourceLocation` absent : les dimensions sont des `String`) :
  - `record Waypoint(String dim, double x, double y, double z)`.
  - `enum LegKind { OUTBOUND, RETURN }`.
  - `record Leg(LegKind kind, Waypoint from, Waypoint to, double fromScale, double toScale, long startTick, long durationTicks, double distance)` ; `boolean interDim()` ; `long endTick()`.
  - `FlightMath` :
    - `static double distance(Waypoint a, double scaleA, Waypoint b, double scaleB)` — même dimension : distance 3D ; sinon distance **horizontale** entre `a` ramené à l'échelle de `b` (`x·scaleA/scaleB`, `z·scaleA/scaleB`) et `b` ;
    - `static long legTicks(double distance, double speedBlocksPerSecond, long maxLegTicks, long extraTicks)` = `max(20, min(ceil(distance·20/speed), maxLegTicks)) + extraTicks` ;
    - `static Waypoint position(Leg leg, long now)` — `p = clamp((now-start)/duration, 0, 1)` ; même dimension : interpolation linéaire ; inter-dimension : `p < 0,5` → dans `from.dim`, interpolation de `from` vers `to` ramené dans l'échelle de départ, au paramètre `p` ; `p ≥ 0,5` → dans `to.dim`, de `from` ramené dans l'échelle d'arrivée vers `to`, au paramètre `p` ;
    - `static int progressPermille(Leg leg, long now)` ; `static double remainingDistance(Leg leg, long now)` = `distance·(1-p)` ; `static long remainingTicks(Leg leg, long now)` = `max(0, endTick-now)` ;
    - `static long shippingFee(double distance, long fixedCents, long centsPer100Blocks, long interDimCents)` = `fixed + floor(distance·centsPer100/100) + interDim` (calcul en `long` : `(long) Math.floor(distance) * centsPer100 / 100`).
  - `record InterDimRule(long extraTicks, long extraCents)` ; `InterDimRules.parse(List<String> lines, long defaultSeconds, long defaultCents) → InterDimRules` (lignes invalides ignorées + avertissement) ; `InterDimRule resolve(String dimA, String dimB)` (paire non ordonnée, sinon forfait ; même dimension → `(0,0)`).
  - `ComptoirPicker.nearest(Waypoint from, double fromScale, Collection<Waypoint> comptoirs, ToDoubleFunction<String> scaleOf) → Optional<Waypoint>` — même dimension en priorité (le plus proche), sinon le plus proche des autres dimensions par `FlightMath.distance`.
  - `record FlightSettings(double speedBlocksPerSecond, long maxLegTicks, long feeFixedCents, long feeCentsPer100Blocks, InterDimRules interDim, int baseCargoStacks, int maxQueue, int stepIntervalTicks, int trackRadius)` ; `static FlightSettings fromConfig()`.
  - `MessengerConfig` : `enabled` (true), `speedBlocksPerSecond` (8.0, 0.5-1000), `maxLegSeconds` (300), `feeFixedCents` (100), `feeCentsPer100Blocks` (10), `interDimExtraSeconds` (60), `interDimFeeCents` (500), `interDimPairs` (liste vide), `baseCargoStacks` (9), `maxQueuePerTerminal` (16), `stepIntervalTicks` (20), `trackRadiusBlocks` (160), `timeBase` (commentaire seul : « temps de jeu ; figé serveur arrêté », décision 2).

- [ ] **Step 1 : tests qui échouent**

```java
class FlightMathTest {
    static final Waypoint O = new Waypoint("minecraft:overworld", 0, 64, 0);
    static final Waypoint X800 = new Waypoint("minecraft:overworld", 800, 64, 0);
    static final Waypoint X3000 = new Waypoint("minecraft:overworld", 3000, 64, 0);

    @Test void dureeEgaleDistanceSurVitesse() { assertEquals(2000, FlightMath.legTicks(800, 8, 6000, 0)); }
    @Test void dureePlafonnee() { assertEquals(6000, FlightMath.legTicks(3000, 8, 6000, 0)); }
    @Test void supplementInterDimensionApresLePlafond() { assertEquals(7200, FlightMath.legTicks(3000, 8, 6000, 1200)); }
    @Test void dureeMinimaleUneSeconde() { assertEquals(20, FlightMath.legTicks(0.5, 8, 6000, 0)); }
    @Test void distanceMemeDimension() { assertEquals(3000.0, FlightMath.distance(O, 1, X3000, 1), 1e-9); }
    @Test void distanceDepuisLeNether() {
        Waypoint n = new Waypoint("minecraft:the_nether", 100, 64, 0);
        assertEquals(800.0, FlightMath.distance(n, 8, O, 1), 1e-9);
    }
    @Test void positionAMiChemin() {
        Leg l = new Leg(LegKind.OUTBOUND, O, X800, 1, 1, 1000, 2000, 800);
        assertEquals(new Waypoint("minecraft:overworld", 400, 64, 0), FlightMath.position(l, 2000));
        assertEquals(O, FlightMath.position(l, 500));
        assertEquals(X800, FlightMath.position(l, 9999));
        assertEquals(500, FlightMath.progressPermille(l, 2000));
        assertEquals(400.0, FlightMath.remainingDistance(l, 2000), 1e-9);
        assertEquals(1000, FlightMath.remainingTicks(l, 2000));
    }
    @Test void positionInterDimension() {
        Waypoint n = new Waypoint("minecraft:the_nether", 100, 64, 0);
        Leg l = new Leg(LegKind.OUTBOUND, n, O, 8, 1, 0, 1000, 800);
        Waypoint q1 = FlightMath.position(l, 250);
        assertEquals("minecraft:the_nether", q1.dim()); assertEquals(75.0, q1.x(), 1e-9);
        Waypoint q3 = FlightMath.position(l, 750);
        assertEquals("minecraft:overworld", q3.dim()); assertEquals(200.0, q3.x(), 1e-9);
    }
    @Test void distanceEtTempsRestantsDecroissentStrictement() {
        // critère 14 : pour now = 1000, 1100, …, 3000 sur le Leg ci-dessus, chaque valeur < la précédente jusqu'à 0
    }
    @Test void fraisDePort() {
        assertEquals(400, FlightMath.shippingFee(3000, 100, 10, 0));
        assertEquals(900, FlightMath.shippingFee(3000, 100, 10, 500));
        assertEquals(105, FlightMath.shippingFee(55, 100, 10, 0));
    }
}
class InterDimRulesTest {
    @Test void forfaitParDefaut() { /* parse([],60,500).resolve(ow,nether) == (1200, 500) ; resolve(ow,ow) == (0,0) */ }
    @Test void surchargeParPaireNonOrdonnee() {
        // "minecraft:overworld|minecraft:the_nether|30|200" → resolve(nether, ow) == (600, 200)
    }
    @Test void ligneInvalideIgnoree() { /* "a|b|x|1" → forfait */ }
}
class ComptoirPickerTest {
    @Test void memeDimensionPrioritaireMemeSiPlusLoin() { /* comptoir ow à 5000, comptoir nether à 10 (scale 8) → ow */ }
    @Test void sinonLePlusProcheAilleurs() { /* aucun en ow ; nether (100,0) et end (0,0) scale 1 depuis (900,0) ow → nether (100*8=800 → 100) */ }
    @Test void aucunComptoir() { /* vide → Optional.empty() */ }
}
```

- [ ] **Step 2 : `./gradlew test --tests 'fr.eriniumgroup.skyzer.messenger.flight.*'`** → échec de compilation.
- [ ] **Step 3 : implémenter.** Javadoc de `FlightMath` : base de temps = ticks de jeu, figée serveur arrêté (décision 2).
- [ ] **Step 4 : relancer** → tous verts.
- [ ] **Step 5 : commit** — `git commit -m "Messagers : durée, position, frais et choix du Comptoir (logique pure testée)"`.

---

### Task 8 : `MessengerService` — vols simulés, files, livraisons, redémarrage, Comptoir ou terminal disparus

**Files:**
- Create: `messenger/MessengerService.java`, `TerminalRef.java`, `TerminalCaps.java`, `QueuedJob.java`, `OrderResult.java`, `ShipResult.java`, `flight/Flight.java`, `FlightKind.java`, `FlightPhase.java`, `FlightStatus.java`, `MessengerSetup.java`, `messenger/command/MessengerCommands.java` (`/skz messenger chunks`)
- Create: `gametest/MessengerGameTests.java`

**Interfaces:**
- Consumes: Task 2 (`ShopService.reserve/refund/sell/comptoirs/setOrderStatus`), Task 7, `EconomyService.destroy/balance`, `MailService.deliver`, `Mail`, `MailKind.DELIVERY/TERMINAL_LOST`, `SkyzerData.get(server, "messenger", …)`, `Formats.approxPos`, `ForgeChunkManager.hasForcedChunks(ServerLevel)` (tests et `/skz messenger chunks`), `ServerLevel.getForcedChunks()` (chunks forcés vanilla), `SkzRoot.literal()`, `Perms.command("skz.messenger", false)`.
- Produces (M5 et M10 s'y branchent) :
  - `enum TerminalKind { ORDER, SHIPPING, AUTO_ORDER, AUTO_SHIPPING }` (dans `TerminalRef.java`) ; `record TerminalRef(UUID id, GlobalPos pos, @Nullable UUID owner, TerminalKind kind)`.
  - `record TerminalCaps(int messengers, int cargoStacks, double speedMultiplier, int interDimPercent)` ; `static final TerminalCaps BASE = new TerminalCaps(1, 9, 1.0, 100)` (cargo de base lu dans la config au démarrage).
  - `enum FlightKind { PURCHASE, SALE }` ; `enum FlightPhase { QUEUED, OUTBOUND, RETURN, AWAITING_PICKUP }`.
  - `record FlightStatus(UUID flightId, FlightKind kind, FlightPhase phase, long departedTicks, String approxPos, String dimension, double remainingBlocks, long remainingTicks, int progressPermille, List<ItemStack> cargo, @Nullable GlobalPos targetComptoir, String orderId)`.
  - `record OrderResult(boolean ok, String orderId, long totalCents, long feeCents, Component message)` ; `record ShipResult(boolean ok, String orderId, long feeCents, Component message)`.
  - `MessengerService` :
    - `static MessengerService get(MinecraftServer)` ;
    - `void registerTerminal(TerminalRef t)` (ajout ou déplacement : même `id`, nouvelle position) ; `void markTerminalRemoved(UUID terminalId)` ; `Optional<TerminalRef> terminal(UUID id)` ;
    - `void setCaps(UUID terminalId, TerminalCaps caps)` (M5 : améliorations) ; `TerminalCaps caps(UUID terminalId)` ;
    - `OrderResult placeOrder(UUID terminalId, UUID buyer, List<CartLine> lines)` ;
    - `ShipResult ship(UUID terminalId, UUID owner, List<ItemStack> goods)` ;
    - `long quoteFee(UUID terminalId)` (port pour le Comptoir qui serait choisi maintenant ; `-1` si aucun) ;
    - `List<FlightStatus> statusOf(UUID terminalId, long now)` ; `List<FlightStatus> flightsOf(UUID owner, long now)` — **consommé par M10** (fournisseur F3 `messengers_in_flight`, qui l'appelle sur le fil serveur avec `now = server.overworld().getGameTime()` et n'en lit que `size()`) : vols **en l'air** seulement (phases `OUTBOUND` et `RETURN`, jamais `QUEUED` ni `AWAITING_PICKUP`) dont `owner` est l'acheteur (`PURCHASE`) ou le propriétaire du terminal expéditeur (`SALE`), tous terminaux confondus ; joueur sans vol → liste vide (jamais `null`) ; coût O(vols de ce joueur) par un index `UUID → vols` tenu à jour à chaque changement de phase (pas de parcours de tous les vols : M10 l'appelle à chaque demande F3) ; `int queueSize(UUID terminalId)` ; `int freeMessengers(UUID terminalId)` ;
    - `List<ItemStack> takePendingDelivery(UUID terminalId, int maxStacks)` ;
    - `void step(MinecraftServer server, long now)` (appelé toutes les `stepIntervalTicks` par un écouteur `TickEvent.ServerTickEvent` phase `END` avec `now = server.overworld().getGameTime()`).
    - `static void addArrivalListener(ArrivalListener l)` — `interface ArrivalListener { void onSaleArrived(UUID owner, SaleResult r, long now); }` (M5 s'en sert pour le statut des terminaux auto).

Algorithme de `step` (fixé ici, il n'est pas dicté par les signatures) :
```
pour chaque terminal : tant que freeMessengers > 0 et file non vide → lancer le job de tête :
    cible = ComptoirPicker.nearest(terminal, comptoirs) ; aucune → job PURCHASE : refund + statut REFUNDED ; SALE : rendre au tampon (pending)
    Leg OUTBOUND (durée legTicks(distance, speed·caps.speedMultiplier, maxLeg, extra·caps.interDimPercent/100))
pour chaque vol dont la jambe se termine (now ≥ endTick) :
    OUTBOUND terminée :
        Comptoir cible absent du registre → nouvelle cible depuis la position courante ; trouvée : nouvelle jambe OUTBOUND (sans frais) ;
            sinon : PURCHASE → ShopService.refund(reservation), cargaison vide ; SALE → cargaison gardée pour retour ; jambe RETURN
        présent : PURCHASE → cargaison = gabarit réservé ; SALE → ShopService.sell(owner, cargo, now, TERMINAL) ;
            cargaison = rejetés ; prévenir les ArrivalListener ; jambe RETURN
    RETURN terminée :
        terminal retiré → MailService.deliver(owner ou acheteur, Mail TERMINAL_LOST avec cargaison et montant remboursé)
        terminal public (owner null) → Mail DELIVERY à l'acheteur
        sinon → livraison en attente (pending) du terminal ; phase AWAITING_PICKUP
pour chaque vol en OUTBOUND dont la cible n'est plus au registre → redirection immédiate (même règle, depuis FlightMath.position(now))
pending : si le chunk du terminal est chargé (level.hasChunk) et le BE présent → insérer dans le tampon ; le reste attend
```
Aucune lecture du monde dans `step` hors du test `hasChunk` + `getBlockEntity` d'un chunk déjà chargé. Mesure : `step` accumule `System.nanoTime()` dans un compteur lu par Task 12.

Commande staff `/skz messenger chunks` (critère 13, relevé des tickets) : `SkzRoot.literal().then(Commands.literal("messenger").requires(Perms.command("skz.messenger", false)).then(Commands.literal("chunks").executes(…)))`, enregistrée dans le `RegisterCommandsEvent` de `MessengerSetup` (nœud `skyzer_beyond.command.skz.messenger`) : pour **chaque** `ServerLevel` de `server.getAllLevels()`, lit `ForgeChunkManager.hasForcedChunks(level)` (tickets Forge de tous les mods) et `level.getForcedChunks().size()` (chunks forcés vanilla, `/forceload`) ; tout à faux / zéro → `skyzer_beyond.messenger.chunks.none` (« Aucun chunk forcé dans aucune dimension (N vols en cours) ») ; sinon une ligne par dimension concernée `skyzer_beyond.messenger.chunks.forced` (dimension, nombre vanilla, tickets Forge oui/non). Lecture seule, ne charge rien ; aussi journalisé en `debug` à chaque appel.

Persistance (`SavedData` `skyzer_beyond_messenger`) : terminaux, `caps`, files (`QueuedJob` : `orderId`, acheteur, `Reservation` ou cargaison), vols (`Flight` : id, kind, terminal, acheteur, jambes courantes, cargaison en `ItemStack.save`, réservation, montant remboursé), livraisons en attente. `setDirty()` à chaque changement, **jamais** de `save` forcé.

- [ ] **Step 1 : GameTests qui échouent** (`now` passé à la main à `step` : le test ne dépend pas du rythme du serveur ; Comptoir = entrée du registre `ShopService.registerComptoir`, terminal = `registerTerminal` à une position **non chargée**)

```java
@GameTest void commandeA3000BlocsRevientSansChunkForce(GameTestHelper h) {
    // critère 13 : Comptoir en (0,64,0) ow, terminal en (3000,64,0) ow, aucun joueur ; solde 1000 ⟡
    // placeOrder(fer×10) → ok, fee == 400 (100 + 3000·10/100) ; step(now=t0) → OUTBOUND
    // step(t0+6000) → RETURN ; step(t0+12000) → AWAITING_PICKUP, takePendingDelivery → 10 iron_ingot
    // assertFalse(level.hasChunk(3000>>4, 0)) ; assertTrue(level.getForcedChunks().isEmpty()) ;
    // assertFalse(ForgeChunkManager.hasForcedChunks(level))
}
@GameTest void statutAllerPuisRetourDecroissant(GameTestHelper h) {
    // critère 14 : statusOf à t0+1000, t0+3000 (OUTBOUND, remainingBlocks et remainingTicks décroissants) puis
    // t0+7000, t0+9000 (RETURN, décroissants) ; approxPos multiple de 16 ; targetComptoir == comptoir ; cargo listée
}
@GameTest void volSurvitAUnRechargementDeLaSavedData(GameTestHelper h) {
    // critère 15 (partie logique) : save(CompoundTag) puis load dans une nouvelle instance au milieu de l'ALLER ;
    // step jusqu'à la fin → livraison identique, aucun objet en double
}
@GameTest void commandeInterDimensionPlusLongueEtPlusChere(GameTestHelper h) {
    // critère 16 : terminal en (100,64,0) nether, seul Comptoir en ow → fee == 100 + 80 + 500 ;
    // durée de l'ALLER == legTicks(800, 8, 6000, 1200)
}
@GameTest void unSeulMessagerParTerminalLaSecondeCommandeAttend(GameTestHelper h) {
    // deux placeOrder → statusOf : 1 OUTBOUND + 1 QUEUED ; la seconde part au step qui suit le retour
}
@GameTest void grosseCommandeEnPlusieursVoyages(GameTestHelper h) { /* fer × 640 (10 piles) → 2 vols successifs, 9 piles puis 1 */ }
@GameTest void comptoirRetireRedirigeLeVol(GameTestHelper h) { /* 2 Comptoirs, retrait de la cible en vol → nouvelle cible = l'autre, pas de frais en plus */ }
@GameTest void dernierComptoirRetireRembourse(GameTestHelper h) { /* seul Comptoir retiré en ALLER → solde initial (prix + port rendus), REFUNDED */ }
@GameTest void terminalDisparuEnvoieAuRelaisPostal(GameTestHelper h) {
    // markTerminalRemoved pendant le RETOUR → MailService.inbox(acheteur) contient un Mail TERMINAL_LOST avec les 10 fer
}
@GameTest void venteCrediteALArriveeAuComptoir(GameTestHelper h) {
    // ship(fer×10) : solde inchangé (hors port) jusqu'à la fin de l'ALLER ; à l'arrivée +1200 (prix au moment de l'arrivée)
}
@GameTest void livraisonAttendLeChargementDuTerminal(GameTestHelper h) {
    // terminal T enregistré à (3000,64,0), chunk jamais chargé ; vol jusqu'au retour → AWAITING_PICKUP,
    // takePendingDelivery non appelé, assertFalse(level.hasChunk(187, 0)) ;
    // puis un vrai terminal_commande posé dans le gabarit reçoit le même terminalId (registerTerminal, même id) →
    // au step suivant, son tampon contient la livraison et la file d'attente de livraison est vide
}
@GameTest void fileBorneeA16(GameTestHelper h) { /* 17e commande en file → refus, aucun débit */ }
@GameTest void flightsOfNeCompteQueLesVolsEnLAir(GameTestHelper h) {
    // contrat consommé par M10 (messengers_in_flight) : acheteur A, deux commandes sur le même terminal (1 Messager)
    // → flightsOf(A, t0).size() == 1 (l'une OUTBOUND, l'autre QUEUED non comptée) ; vente de A depuis un 2e terminal → 2 ;
    // au retour, AWAITING_PICKUP → plus comptée ; joueur B sans vol → liste vide (pas null)
}
@GameTest void commandeChunksRepondAucun(GameTestHelper h) {
    // vol en cours vers un terminal à (3000,64,0) ; exécuter "/skz messenger chunks" depuis la console de test
    // → réponse = clé skyzer_beyond.messenger.chunks.none ; puis level.setChunkForced(0, 0, true) → réponse
    // skyzer_beyond.messenger.chunks.forced pour l'Overworld ; setChunkForced(0, 0, false) en fin de test
}
```

- [ ] **Step 2 : `./gradlew runGameTestServer`** → échec attendu.
- [ ] **Step 3 : implémenter** `MessengerService` et types. `MessengerSetup.init` : `MessengerContent` (Task 9), écouteur de tick, réseau (Task 10).
- [ ] **Step 4 : relancer** → tous verts, puis `./gradlew build`.
- [ ] **Step 5 : commit** — `git commit -m "Messagers : vols simulés en SavedData, files, redirection, remboursement, Relais postal"`.

---

### Task 9 : Terminaux manuels — blocs, tampons, menus hybrides, statut

**Files:**
- Create: `messenger/MessengerContent.java`, `messenger/terminal/*.java` (liste de la structure), `client/messenger/{MessengerClient,TerminalScreen}.java` (`TerminalScreen extends HybridWebScreen<TerminalMenu>`, `MenuScreens.register` dans `FMLClientSetupEvent.enqueueWork`)
- Create: `assets/skyzer_beyond/html/terminal_commande/{index.html,terminal_commande.css,terminal_commande.js}`, `html/shipping_terminal/{…}`
- Create: `data/skyzer_beyond/recipes/terminal_commande.json`, `data/skyzer_beyond/recipes/shipping_terminal.json`
- Create: `gametest/TerminalGameTests.java` ; Modify: lang

**Interfaces:**
- Consumes: `ProtectedBlock`, `OwnedBlockEntity`, `Ownership.canManage`, `HybridMenu`, `WebSlotZone`, `WebNet.openMenu/push`, `WebSessions.pos`, `HybridWebScreen`, `WebActionRouter`, `SkzRoot.literal()`, `CatalogJson` (Task 6), `MessengerService` (Task 8).
- Produces (M5 étend ces classes) :
  - `AbstractTerminalBlockEntity extends OwnedBlockEntity` : `UUID terminalId()` (créé à la première pose, gardé dans le NBT et dans le `BlockEntityTag` de l'objet démonté — note BDC « BlockEntityTag »), `ItemStackHandler buffer()`, `abstract TerminalKind kind()`, `boolean isPublic()` (`owner() == null`), `onLoad` → `registerTerminal` + `takePendingDelivery`, `setRemoved` non dû au déchargement → `markTerminalRemoved`, tick serveur toutes les 20 ticks → `takePendingDelivery` si le tampon a de la place.
  - `OrderTerminalBlockEntity` (`terminal_commande`, tampon **18** cases, extraction seule) ; `ShippingTerminalBlockEntity` (`shipping_terminal`, tampon **18** cases, insertion limitée aux objets `ShopService.buybackArticle(s).isPresent()` et acceptés par `Buyback.accepts`).
  - `TerminalMenu extends AbstractContainerMenu implements HybridMenu` : `webScreen()` = `"terminal_commande"` ou `"shipping_terminal"` selon le bloc, `panelWidth()` 420, `panelHeight()` 260, `zones()` = `[WebSlotZone("buffer", 12, 150, 9, 2), WebSlotZone("inventory", 130, 172, 9, 4)]` (tampon masqué pour un terminal public : zone absente, cases désactivées) ; M5 ajoute la zone `upgrades` ; ouverture `WebNet.openMenu(p, provider, buf -> buf.writeBlockPos(pos), webScreen, init, pos)` ; `WebScreens.declare("terminal_commande", "skyzer_beyond.shop.ui.", "skyzer_beyond.messenger.terminal.", "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.")` et `declare("shipping_terminal", <mêmes préfixes>)` dans `MessengerSetup.declareScreens()` ; `MessengerContent.ORDER_TERMINAL`, `SHIPPING_TERMINAL`, `ORDER_TERMINAL_BE`, `SHIPPING_TERMINAL_BE`, `TERMINAL_MENU`.
  - `TerminalStatusJson.of(List<FlightStatus>, int queueSize, String locale) → JsonArray` : « Parti depuis » (`Formats.duration(departedTicks·50)`), coordonnées approximatives et dimension, phase ALLER (distance restante jusqu'au Comptoir, temps restant) / RETOUR (distance restante jusqu'au terminal, temps restant), contenu de la soute, Comptoir visé, barre de progression (`progressPermille`), file d'attente.

Règles : ouvrir, configurer, démonter = propriétaire ou staff (`Ownership.canManage`) ; terminal **public** = `terminal_commande` sans propriétaire : posé par le spawn (repère de M12bis, pose sans joueur) ou par un staff avec l'objet que donne `/skz terminal public` (NBT `BlockEntityTag.Public = 1`, commande `SkzRoot.literal().then(Commands.literal("terminal").requires(Perms.command("skz.terminal", false))…)`, enregistrée dans `MessengerSetup`) : ouverture pour tous, livraison au Relais postal de l'acheteur, tampon masqué. Un `terminal_commande` posé par un joueur a ce joueur pour propriétaire. Faux joueurs refusés. Les deux blocs sont des `ProtectedBlock` (incassables, explosions et machines sans effet).

Actions de page `terminal_commande` : `query`, `product` (fiche avec **frais de port** `MessengerService.quoteFee`), `cart_set`, `cart_clear`, `order` (→ `placeOrder`), `status`, `orders`. Actions `shipping_terminal` : `quote` (prix de rachat courant des piles du tampon), `send` (→ retire du tampon jusqu'à la capacité restante de la file, `ship`), `status`. Statut (§16 « différences plutôt qu'état complet ») : l'**état complet** (catalogue, statut, file) part dans l'`init` de `WebNet.openMenu` ; ensuite, toutes les 20 ticks tant que l'écran est ouvert, le serveur recalcule `{"status": TerminalStatusJson.of(...), "queue": n}` et, **seulement s'il diffère** du dernier envoi (mémorisé par joueur, oublié à la fermeture), envoie `WebNet.patch(p, screen, ce patch)` — JSON Merge Patch RFC 7386 : le tableau `status` est remplacé en entier, les autres champs de l'état restent ; aucune poussée si rien n'a changé. Les réponses aux actions (`query`, `order`, `send`…) restent des `WebNet.push`. Les pages s'abonnent par `Kit.onPatch(fn)` (le kit fusionne par `Kit._applyPatch`) et réaffichent le panneau « Messager » depuis l'état fusionné.

Recettes [proposé, niveau Create early/mid comme la Borne ; ids vérifiés dans `dumpcontent/create/item.json` le 2026-12-09] : `skyzer_beyond:terminal_commande` (fichier `data/skyzer_beyond/recipes/terminal_commande.json`, établi) motif `["GEG","BCB","BPB"]`, `G = #forge:glass_panes`, `E = create:electron_tube`, `B = #forge:plates/brass`, `C = create:brass_casing`, `P = create:propeller` ; `skyzer_beyond:shipping_terminal` (`shipping_terminal.json`) même motif avec `P = create:chute`. La Sève cristallisée y sera ajoutée par **M13** (ingrédient des terminaux, cahier §14 ter) : ces deux ids sont ceux que M13 modifie. **Case réservée à la Sève** (M13 Tâche 1 bis) : la clé `G` (deux coins du haut, seules occurrences de `G`) → `#forge:gems/sap_crystal`, dans les deux fichiers.

- [ ] **Step 1 : GameTests qui échouent**

```java
@GameTest void commandeDepuisLeTerminalArriveDansLeTampon(GameTestHelper h) {
    // terminal_commande posé dans le gabarit (chargé), Comptoir enregistré à 100 blocs ; order fer×10 ; step jusqu'au retour
    // → buffer contient 10 fer ; statut AWAITING_PICKUP disparu une fois tout inséré
}
@GameTest void expeditionRetireDuTamponEtPart(GameTestHelper h) { /* 20 fer au tampon, send → tampon vide, 1 vol SALE */ }
@GameTest void leTamponDExpeditionRefuseUnObjetNonRachetable(GameTestHelper h) { /* insertItem(dirt) → rendu intact */ }
@GameTest void terminalPublicLivreAuRelaisDeLAcheteur(GameTestHelper h) { /* owner null, acheteur B → inbox(B) contient la livraison, tampon vide */ }
@GameTest void terminalReposeRecoitSaLivraison(GameTestHelper h) {
    // démonter (objet avec BlockEntityTag terminalId), vol en cours, reposer ailleurs → livraison au nouvel emplacement
}
@GameTest void unAutreJoueurNOuvreNiNeCasse(GameTestHelper h) { /* use par non-propriétaire non staff → refus ; explosion → bloc présent */ }
@GameTest void statutEnvoyeEnPatchSeulementSIlChange(GameTestHelper h) {
    // joueur de test (EmbeddedChannel) avec l'écran terminal_commande ouvert, vol OUTBOUND :
    // passage des 20 ticks → un S2CWebPatch dont le JSON ne contient que "status"/"queue" (pas le catalogue) ;
    // passage suivant sans changement visible → aucun paquet ; passage en RETURN → un nouveau patch ; écran fermé → plus rien
}
@GameTest void lesRecettesDesTerminauxExistent(GameTestHelper h) {
    // RecipeManager contient skyzer_beyond:terminal_commande et skyzer_beyond:shipping_terminal,
    // résultats = objets terminal_commande et shipping_terminal
}
```

- [ ] **Step 2 : `./gradlew runGameTestServer`** → échec attendu.
- [ ] **Step 3 : implémenter** blocs, BE, menu, handlers, pages (même composant `catalog.js` que le Comptoir ; panneau « Messager » avec la barre de progression au dégradé `#a855f7 → #38bdf8 → #fb923c`). Clés : `block.skyzer_beyond.terminal_commande` (« Terminal de commande » / « Order Terminal »), `block.skyzer_beyond.shipping_terminal` (« Terminal d'expédition » / « Shipping Terminal »), `skyzer_beyond.messenger.status.*`, `skyzer_beyond.messenger.phase.outbound|return|queued|awaiting_pickup`, libellés propres aux pages des terminaux sous `skyzer_beyond.messenger.terminal.*` (préfixes déclarés ci-dessus ; catalogue par `skyzer_beyond.shop.ui.*`).
- [ ] **Step 4 : relancer** → verts.
- [ ] **Step 5 : commit** — `git commit -m "Terminaux de commande et d'expédition manuels : tampons, écrans hybrides, statut des Messagers"`.

---

### Task 10 : Rendu client du Messager (trajectoire, éclat inter-dimension)

**Files:**
- Create: `messenger/net/MessengerNet.java`, `messenger/net/S2CFlightTracks.java`, `client/messenger/ClientFlights.java`, `client/messenger/MessengerRenderer.java`
- Modify: `client/messenger/MessengerClient.java` (`EntityRenderersEvent.RegisterLayerDefinitions` → `MessengerModel.LAYER`)

**Interfaces:**
- Consumes: `SkyzerNetwork.channel("messenger", "1")`, `PacketRegistrar.toClient`, `FlightMath.position` (code commun, sans classe client), `MessengerModel` (Task 3).
- Produces : `record S2CFlightTracks(long serverTick, List<Track> added, List<UUID> removed)` avec `record Track(UUID flightId, Leg leg)` ; `ClientFlights.apply(S2CFlightTracks)`, `ClientFlights.visible(String dim)`.

Règles : toutes les 40 ticks, pour chaque joueur, le serveur calcule les vols dont la jambe courante passe à moins de `trackRadiusBlocks` (160) de lui **dans sa dimension** (distance point-segment, en tenant compte des deux moitiés d'une jambe inter-dimension) et envoie la **différence** avec l'envoi précédent (ensemble mémorisé par joueur, vidé à la déconnexion). Le client interpole avec `serverTick + (ticks client écoulés)` ; il dessine en `RenderLevelStageEvent.Stage.AFTER_ENTITIES` le `MessengerModel` orienté vers sa destination, avec un arc vertical cosmétique `+24·sin(π·p)` blocs et la rotation des rotors par le temps ; à la bascule inter-dimension (`p = 0,5`) : gerbe de particules `DustParticleOptions` violet `#a855f7` (disparition côté départ, réapparition côté arrivée). Rien n'est envoyé ni dessiné pour un vol en file ou en attente de retrait.

- [ ] **Step 1 : test qui échoue** — ajouter à `MessengerGameTests` : `lesTrajectoiresNeSontEnvoyeesQuAuxJoueursProches` (joueur EmbeddedChannel à 100 blocs du trajet → reçoit 1 `Track` ; à 1 000 blocs → rien ; second envoi sans changement → paquet absent).
- [ ] **Step 2 : `./gradlew runGameTestServer`** → échec attendu.
- [ ] **Step 3 : implémenter** ; `IsolationTest` doit rester vert (rien de `net.minecraft.client` hors `client.*`).
- [ ] **Step 4 : relancer** `./gradlew build` et `runGameTestServer` → verts ; le rendu se vérifie en jeu (Task 11).
- [ ] **Step 5 : commit** — `git commit -m "Messagers : rendu client depuis la trajectoire, éclat inter-dimension"`.

---

### Task 11 : Vérification en jeu (§18 n° 12-16, 20, 36)

**Files:** aucun fichier de code ; extraits de logs et captures pour le rapport.

- [ ] **Step 1 : verrou** — suivre `docs/LANCER.md` : lire `C:\Users\killi\.claude\lancement-minecraft.txt` ; libre et en tête → écrire `SKYZER_BEYOND — runServer + runClient M4 — <heure> — fin estimée <heure+60 min>`, programmer le rappel à l'heure de fin, prévenir la file ; occupé → s'inscrire, prévenir, surveiller en arrière-plan.
- [ ] **Step 2 : `./gradlew runServer`** → preuve : `Done (…)!` et aucune erreur `fr.eriniumgroup.skyzer` (critère 36). Puis `./gradlew runClient` connecté au serveur, joueur `Dev` OP et `Dev2` (`runClient2`) non staff.
- [ ] **Step 3 : critères** (preuve attendue entre parenthèses) :
  - **12** : `/eco give Dev 1000` ; Comptoir posé par `Dev` ; achat de fer × 10 dans l'écran → objets reçus, solde débité (capture de l'écran avant/après + `/balance`).
  - **20** : `Dev2` tente de poser un Comptoir (message de refus), de le casser (rien), TNT amorcée à côté (Comptoir intact) (captures).
  - **13** : `terminal_commande` de `Dev` posé à x = 3000, Comptoir au spawn, **aucun joueur près du Comptoir** ; commander, rester au terminal ; au retour le tampon contient les objets ; pendant le vol `/forceload query` dans chaque dimension → « aucun chunk forcé » (copie console) **et** `/skz messenger chunks` (tickets Forge de tous les mods, `ForgeChunkManager.hasForcedChunks` sur chaque niveau) → réponse « aucun » (copie du chat), relevée au départ, à mi-ALLER et pendant le RETOUR ; ligne de log debug de `step` montrant le vol.
  - **14** : écran du terminal ouvert pendant l'ALLER puis le RETOUR : distance et temps décroissants, coordonnées multiples de 16 (2 captures par phase).
  - **15** : `stop` du serveur pendant l'ALLER, relance, le vol reprend où il en était (temps figé) et se termine (captures avant/après).
  - **16** : terminal dans le Nether, seul Comptoir dans l'Overworld : fiche produit = frais plus élevés (forfait 5,00 ⟡ + port) et durée plus longue (+60 s) ; à mi-parcours, éclat violet visible côté Nether (capture).
  - Rendu : le Messager visible qui part du terminal, monte en arc, tourne ses rotors ; avec Embeddium + Oculus et un shader actif l'écran du Comptoir reste lisible (§16).
- [ ] **Step 4 : libérer le verrou** (vider le fichier, prévenir la suivante de la file), même en cas d'échec ; un critère en échec → diagnostic et correction dans la tâche concernée avant de continuer.

---

### Task 12 : Mesures de performance (§17)

**Files:**
- Create: `gametest/MessengerPerfGameTests.java`

- [ ] **Step 1 :** GameTest `mesureDuPasAvecMilleVols` : 1 000 vols en cours (terminaux et Comptoirs au registre, positions jamais chargées), 20 appels de `step` ; log `messenger.step : 1000 vols, moyenne X µs, max Y µs`. Seuil d'alerte (pas une affirmation de performance) : si la moyenne dépasse 2 000 µs, profiler et corriger avant de clore.
- [ ] **Step 2 :** en jeu (pendant Task 11) : `/forge tps` relevé avant puis pendant 20 commandes simultanées ; noter les deux valeurs **mesurées**.
- [ ] **Step 3 :** pages paginées : mesurer la taille du JSON d'une page `query` (12 articles) et l'ouverture du Comptoir (temps ouverture → première peinture, instrumentation du socle M0b ; objectif < 300 ms §14 bis) sur la machine de Killian ; consigner les chiffres mesurés dans `tasks/todo.md`.
- [ ] **Step 4 : commit** — `git commit -m "Messagers : mesure du pas de simulation"`.

---

### Task 13 : Suivi, leçons, base de connaissances, commit final

- [ ] **Step 1 :** `tasks/todo.md` : cocher M4, chiffres mesurés de Task 12, réserves éventuelles (ex. critère vérifié partiellement).
- [ ] **Step 2 :** `tasks/lessons.md` : une ligne `[date] | problème | cause | règle` par piège rencontré.
- [ ] **Step 3 :** `D:\BDC` (lire `Accueil.md` et `Conventions.md`, chercher avant de créer) : forme générale réutilisable d'un piège rencontré (ex. rendu client d'un objet volant sans entité, fusion des nœuds Brigadier `skz`) avec `statut`, `source`, parent, puis `python D:\BDC\outils\verifier.py`.
- [ ] **Step 4 :** `git status`, `git diff` relus ; commit des seuls fichiers de M4 (`git commit -m "M4 : Comptoir, Messagers et terminaux manuels vérifiés en jeu"`). `git push origin master`.

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Comptoir posé par le staff seulement (permission) §7.1 | 4 |
| Incassable : dureté infinie, explosions, machines, déployeur, foreuses §7.1, §9.6 | 4 (via `ProtectedBlock` M0a) |
| Ouvert sur place : achat direct dans l'inventaire, sans Messager §7.1 | 2, 6 |
| Plusieurs Comptoirs, même catalogue §7.1 | 4 |
| GUI « style Amazon » à la DA : recherche, solde, catégories, grille avec icônes, pagination §7.1 | 6 |
| Fiche produit (description, quantité, total, frais de port, réputation requise) §7.1 | 6, 9 (port) |
| Panier, historique des commandes, tri prix/nom/tendance, flèches ▲▼ §7.1 | 6 (flèches alimentées par M5 via `TrendProvider`) |
| Onglets Acheter / Vendre / Panier / Mes commandes §7.1 | 6 |
| JSON `config/skyzer_beyond/shop/` : catégories, articles §7.2 | 1 |
| Article : id + NBT, strict ou id seul, prix achat/rachat désactivables, stock optionnel, limite/jour, réputation requise, catégorie, ordre §7.2 | 1, 2 |
| Éditeur en jeu staff : glisser un objet, champs, enregistrer → JSON réécrit et rechargé §7.2 | 5 |
| `/skz shop reload` §7.2 | 5 |
| Rachat refusé des objets endommagés/enchantés sauf article §7.2 | 2 |
| Réputation requise auprès d'un Ordre (ReputationService) §7.2, §11.3 | 2 |
| Messager : part du terminal, va au Comptoir le plus proche, revient §7.3 | 8 |
| Intouchable, fonctionne à travers des chunks non chargés §7.3 | 8 (simulation), 10 (rendu sans entité) |
| Jamais de chunk forcé ; état du vol en `SavedData` ; position calculée par le temps §7.3, §17 | 7, 8 |
| Partie visible cosmétique [à toi] : rendu client depuis la trajectoire §7.3 | Décision 1, 10 |
| Résultat indépendant des joueurs et du chargement §7.3 | 8 |
| Durée = distance / vitesse, plafonnée §7.3 | 7 |
| Inter-dimension : même dimension prioritaire, temps et frais en plus par paire ou forfait, disparition/réapparition §7.3 | 7, 8, 10 |
| Frais de port fixe + distance, détruits §7.3 | 7, 2 (`destroy FEE`) |
| 1 Messager par terminal ; file d'attente §7.3 | 8 |
| Essaim (+1 par amélioration, max configurable) §7.3 | M5 (via `TerminalCaps`, produit en 8) |
| Soute 9 piles ; commande plus grosse en plusieurs voyages §7.3 | 8 |
| Améliorations Vitesse, Soute, Essaim, Saut dimensionnel ; recettes §7.3 | M5 |
| Survit au redémarrage ; temps figé [à toi], documenté §7.3 | Décision 2, 7, 8, 11 |
| Comptoir disparu : redirection, sinon retour et remboursement §7.3 | 8 |
| Terminal disparu : cargaison et argent au Relais postal §7.3 | 8 |
| Statut : parti depuis, coordonnées ±16 + dimension, ALLER/RETOUR distance et temps restants §7.4 | 8, 9 |
| Statut : contenu de la soute, Comptoir visé, barre de progression §7.4 | 9 |
| Terminal de commande manuel : catalogue, paie prix + port, livraison au tampon §7.5 | 9 |
| Terminal d'expédition manuel : dépôt des objets du catalogue de rachat, envoi §7.5 | 9 |
| Prix de vente fixé à l'arrivée au Comptoir, crédit à ce moment §7.5 | 8 |
| Un seul Messager à la fois par emplacement sauf Essaim §7.5 | 8 (Essaim : M5) |
| Terminaux : propriétaire et staff seuls cassent / configurent §7.5, §9.6 | 9 |
| Variantes automatiques, FE, déclencheurs, IItemHandler, OC2R §7.5, §7.6 | M5 |
| Marché vivant §8 | M5 (hooks `BuybackPricer`, `TrendProvider` posés en 2) |
| Faux joueurs exclus du Comptoir §16 | 4, 6 |
| Serveur autoritaire, Guard, bornes §16 | 2, 5, 6, 9 |
| Données en transit en `SavedData`, opérations atomiques §5.5 | 2, 8 |
| GUI paginées, aucune liste complète §17 | 1, 6 |
| Simulation des vols pas à chaque tick, coût indépendant des chunks §17 | 8, 12 |
| JSON invalide signalé, ignoré, non réécrit §15 | 1 |
| Textes par clés en_us + fr_fr §2 | 4, 6, 9 |
| Modèles Blockbench validés par Killian (Comptoir, terminaux, Messager) §0.2 bis | 3 |
| Tests JUnit de durée et position d'un vol §18 | 7 |
| Critère 12 (achat direct) | 2, 6, 11 |
| Critère 13 (3 000 blocs, aucun chunk forcé) | 8 (`/skz messenger chunks`, `commandeChunksRepondAucun`), 11 |
| Critère 14 (statut décroissant, coordonnées approximatives) | 7, 8, 11 |
| Critère 15 (redémarrage pendant un vol) | 8, 11 |
| Critère 16 (inter-dimension plus long et plus cher) | 7, 8, 11 |
| Critère 20 (non-staff ni pose ni casse, TNT) | 4, 11 |
| Critère 36 (runServer sans erreur) | 11 |
| Mesures §17 | 12 |
| F3 « messagers en vol » (§13.3) : `flightsOf(UUID, long)` consommé par le fournisseur `messengers_in_flight` de M10 | 8 (`flightsOfNeCompteQueLesVolsEnLAir`) ; enregistrement : **M10** |
| §16 différences plutôt qu'état complet (statut des Messagers) | 9 (`WebNet.patch`, `statutEnvoyeEnPatchSeulementSIlChange`) |
| Clés des pages couvertes par les préfixes déclarés (contrat i18n M0b) | Global Constraints, 2, 6 (`CatalogPageKeysTest`), 9 |
| Terminaux craftables par les joueurs (§7.5 « terminaux joueurs ») ; Sève ajoutée par M13 | 9 (recettes `terminal_commande`, `shipping_terminal`) |
| Commit puis `git push origin master` après chaque tâche vérifiée (dépôt public) | Global Constraints, 13 |
