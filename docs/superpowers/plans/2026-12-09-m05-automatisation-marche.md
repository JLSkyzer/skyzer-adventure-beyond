# M5 — Terminaux automatiques, améliorations des Messagers, périphérique OC2R et marché vivant : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** ajouter les variantes **automatiques** des terminaux (achat déclenché, expédition à seuil, stockage voisin, énergie FE), les améliorations des Messagers (Vitesse, Soute, Essaim, Saut dimensionnel) avec leurs recettes, le périphérique OC2R des terminaux et le **marché vivant** qui fait varier les prix de rachat du Comptoir.

**Architecture:** tout s'appuie sur les services de M4. Le marché vivant est une `SavedData` (`LivingMarket`) qui implémente les hooks `BuybackPricer` et `TrendProvider` de `ShopService` ; son calcul est une fonction pure (`MarketMath`) testée en JUnit. Les améliorations se traduisent en `TerminalCaps` (pur, `UpgradeMath`) poussés dans `MessengerService.setCaps`. Les terminaux automatiques sont des block entities qui, toutes les 20 ticks et seulement quand leur chunk est chargé, lisent le stockage voisin par `IItemHandler`, vérifient leur FE et passent commande au `MessengerService` au nom de leur propriétaire. OC2R est isolé dans `compat.oc2r` et ne fait que déléguer à une API commune `TerminalApi`.

**Tech Stack:** Forge 47.4.20 (MC 1.20.1, Java 17), `ForgeCapabilities.ITEM_HANDLER` / `ENERGY`, `EnergyStorage`, `ItemHandlerHelper`, recettes `create:mechanical_crafting` et `mekanism:metallurgic_infusing` sous conditions `forge:mod_loaded` / `forge:not`, OC2R 2.2.13 (`BlockDeviceProvider`, `ObjectDevice`, `@Callback`), JUnit 5, GameTests.

**Spec:** `CAHIER_DES_CHARGES.md` §7.3 (améliorations, Essaim), §7.5 (variantes automatiques), §7.6, §8, §17, §18 n° 17-19. Contrat : `docs/ARCHITECTURE.md`. Plan précédent : `docs/superpowers/plans/2026-12-09-m04-comptoir-messagers.md`.

**Dépendances :** M4 (`ShopService` + `setBuybackPricer`/`setTrendProvider`/`buybackArticle`/`catalog`, `Article`, `Trend`, `CartLine`, `Buyback.accepts`, `MessengerService` + `placeOrder`/`ship`/`setCaps`/`statusOf`/`queueSize`/`freeMessengers`/`takePendingDelivery`/`addArrivalListener`, `TerminalCaps`, `TerminalKind`, `AbstractTerminalBlockEntity`, `TerminalMenu`, `TerminalStatusJson`, `CatalogJson`, `catalog.js`, `CatalogWriter`, éditeur `shop_editor`) ; M2 (`EconomyService.balance`, `Money`) ; M0a (config, registres, `SkzRoot`, `Perms`, `Guard`, `SkyzerData`, `ProtectedBlock`, `Ownership`, `IsolationTest`) ; M0b (`WebScreens.declare`, `WebActionRouter`, `WebSessions`, `WebNet.open/push/openMenu`, `WebJson.item/text`, `HybridMenu`/`WebSlotZone`, `HybridWebScreen`). Point d'extension consommé plus tard par **M15** (Tâche 15, améliorations « ultimes » en Fusionite) : `MessengerUpgrades.register(Supplier<? extends Item>, UpgradeEffect)` (signature exacte en Task 3).

**Critères §18 :** 17, 18, 19 (et 36 : démarrage du serveur avec et sans OC2R/AE2).

## Global Constraints

- Minecraft 1.20.1, Forge **47.4.20**, Java 17, mappings `official` ; API OC2R et AE2 relues par `javap` sur les jars du cache (voir « API vérifiées »).
- Argent en `long` de centimes ; multiplicateurs du marché en **points de base** (`int`, 10 000 = 100 %), calculs de montant en `BigInteger` puis bornés à `Long.MAX_VALUE` ; aucun `double` pour un montant.
- Seuls les **prix de rachat** bougent ; les prix d'achat restent ceux du catalogue (§8).
- Plancher par défaut **30 %** ; paramètres globaux **et** par article (volume de référence, vitesse de récupération, plancher, désactivation) (§8).
- Simulation du marché et des terminaux automatiques : **jamais à chaque tick** (terminaux toutes les 20 ticks, marché paresseux + passe toutes les 1 200 ticks) (§17).
- Paiement des achats automatiques sur le compte du **propriétaire** ; solde insuffisant = achat annulé, statut « solde insuffisant », **aucun Messager ne part** (§7.5).
- Variantes automatiques : consomment de la **FE** (capacité et coût par trajet configurables) ; sans FE, rien ne part. Les manuelles n'en consomment pas (§7.5).
- Un seul Messager à la fois par emplacement, sauf Essaim ; Essaim plafonné par la config (§7.3, §7.5).
- Stockages voisins uniquement par `ForgeCapabilities.ITEM_HANDLER` ; jamais de lecture d'un voisin dont le chunk n'est pas chargé (`level.isLoaded(pos)` d'abord).
- OC2R : tout ce qui nomme `li.cil.oc2` vit dans `compat.oc2r`, chargé derrière `ModList.get().isLoaded("oc2r")` (garde `IsolationTest`).
- Ids anglais `snake_case` : `auto_order_terminal`, `auto_shipping_terminal`, `messenger_speed_upgrade_1..3`, `messenger_cargo_upgrade_1..3`, `messenger_swarm_upgrade`, `messenger_dimensional_jump_upgrade`.
- Écrans MCEF hybrides (cases d'améliorations et de tampon = vraies cases), textes par clés `en_us` + `fr_fr`, DA de `LORE_ET_DA.md` (barre FE au dégradé Engrenage `#fb923c → #fbbf24`, statut d'erreur `#ef4444`).
- Traductions des pages (contrat i18n de M0b) : `WebScreens.declare("auto_order_terminal", "skyzer_beyond.shop.ui.", "skyzer_beyond.messenger.auto.", "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.")` (sélecteur d'articles par `catalog.js` de M4) et `WebScreens.declare("auto_shipping_terminal", "skyzer_beyond.messenger.auto.", "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.")` ; toute clé lue par une page est sous l'un de ces préfixes, `skyzer_beyond.web.kit.` ou `skyzer_beyond.web.<écran>.` (`WebResourcesTest` de M0b).
- État des écrans des terminaux automatiques : complet à l'ouverture (`init` de `WebNet.openMenu`), puis **différences** `WebNet.patch(p, screen, mergePatch)` (JSON Merge Patch RFC 7386, paquet `S2CWebPatch`, `Kit.onPatch` côté page) pour statut, énergie, file de déclenchements et vols, au plus une fois par pas de 20 ticks et seulement si quelque chose a changé (§16) ; `WebNet.push` seulement en réponse à une action.
- Un terminal sans Messager disponible **met la commande en file** (§7.3), automatiques compris : file de déclenchements bornée par `messenger.maxQueuePerTerminal` (Décision 3, Task 4).
- Tout lancement de Minecraft suit `docs/LANCER.md`.
- **Commit puis `git push origin master` après chaque tâche vérifiée** : dépôt **public** `origin` (https://github.com/JLSkyzer/skyzer-adventure-beyond), branche `master` ; seulement les fichiers de la tâche (`git status` et `git diff` relus avant), jamais de secret, de jar ni d'asset extrait d'un autre mod. Chaque étape « Commit » de ce plan est suivie de ce `git push`.

## API vérifiées (javap, 2026-12-09)

- OC2R 2.2.13 (`oc2r-1037738-8005156_mapped_official_1.20.1.jar`) : `li.cil.oc2.api.util.Registries.BLOCK_DEVICE_PROVIDER` (`ResourceKey<Registry<BlockDeviceProvider>>`) ; `BlockDeviceProvider.getDevice(BlockDeviceQuery) → Invalidatable<Device>` (+ `unmount` par défaut) ; `BlockDeviceQuery.getLevel()/getQueryPosition()/getQuerySide()` ; `ObjectDevice(Object, String...)` ; annotation `@Callback(name, description, returnValueDescription, synchronize = true par défaut)` → appel sur le thread serveur ; `@Parameter(value, description)` ; `Invalidatable.of(T)`, `Invalidatable.empty()`. OC2R enregistre lui-même un fournisseur « item_handler » sur les block entities : le tampon du terminal sera aussi vu comme inventaire par l'ordinateur (sans conséquence).
- Forge : `ForgeCapabilities.ITEM_HANDLER`, `ForgeCapabilities.ENERGY`, `EnergyStorage(int capacity, int maxReceive, int maxExtract)`, `Level.hasNeighborSignal(BlockPos)`, `Block.neighborChanged(...)`.
- Conditions de recette : `forge:mod_loaded` (champ `modid`), `forge:not` (champ `value`) — lus dans `ModLoadedCondition`/`NotCondition` de Forge 47.4.20.
- Recettes : `create:mechanical_crafting` (format lu dans `data/create/recipes/mechanical_crafting/extendo_grip.json` de Create 6.0.8) ; `mekanism:metallurgic_infusing` (`chemicalInput {amount, tag}`, `itemInput {ingredient}`, `output`, lu dans `data/mekanism/recipes/metallurgic_infusing/alloy/atomic.json` de Mekanism 10.4.16) ; tags d'infusion existants `mekanism:redstone`, `mekanism:gold`, `mekanism:diamond`, `mekanism:refined_obsidian`. Objets vérifiés dans `.pourclaude/dumpcontent` : `create:propeller`, `create:precision_mechanism`, `create:electron_tube`, `create:brass_casing`, `create:item_vault`, `create:chute`, `mekanism:advanced_control_circuit`, `mekanism:teleportation_core`.
- **À vérifier avant d'écrire Task 7** : la façon dont `ObjectDevice` sérialise les valeurs de retour d'un `@Callback` (`javap -c -p` sur `li.cil.oc2.api.bus.device.object.Callbacks$ObjectRPCMethod`) : si seuls les types Gson simples passent, renvoyer des `Map<String,Object>`/tableaux de primitives ; sinon adapter.

## Décisions tranchées (le cahier laisse le détail)

1. **Algorithme du marché vivant** (§8) : volume vendu par tout le serveur rangé en **seaux horaires** sur une fenêtre glissante de `windowHours` (12) ; cible `T = max(plancher, 10 000 · ref / (ref + V))` ; une vente fait **tomber** le multiplicateur immédiatement à `min(M, T)` et se paie au **multiplicateur moyen** entre avant et après la vente (fractionner une vente ne rapporte pas plus) ; à chaque heure écoulée le multiplicateur **remonte** d'au plus `recoveryPercentPerHour` (10 %) vers `T`. « Heure » = `marketHourTicks` ticks de jeu (72 000 par défaut ; réglable pour les essais), temps figé serveur arrêté comme les Messagers.
2. **Tendance** : ▼ si le multiplicateur a baissé dans la dernière heure de marché, ▲ s'il est sous sa cible (il remonte), = sinon. Un article sans rachat ou au marché désactivé est toujours =.
3. **Déclencheurs du terminal d'achat auto** : `REDSTONE_RISING` (un achat par front montant), `REDSTONE_LEVEL` (tant que le signal est présent, un achat dès qu'un Messager est libre), `STORAGE_THRESHOLD` (achat quand le stockage voisin contient moins de `threshold` de l'article de la **première** ligne), `COMPUTER` (seulement par `buy()` d'OC2R). **File bornée** (cahier §7.3 « Un terminal sans Messager disponible met la commande en file », qui vaut aussi pour les terminaux automatiques) : un déclenchement **discret** (front montant en `REDSTONE_RISING`, appel `buy()` en `COMPUTER`) qui arrive quand aucun Messager n'est libre est mémorisé dans la file `pending` du block entity (`List<QueuedTrigger>`, `record QueuedTrigger(List<CartLine> lines, String source)` : lignes des réglages copiées au front montant, ligne `(article, quantité)` de l'appel pour `buy()` ; NBT : survit au déchargement du chunk et au redémarrage), borné par `messenger.maxQueuePerTerminal` (réglage de M4, défaut 16 ; au-delà le déclenchement est ignoré, statut `QUEUE_FULL`) ; la file est **consommée au retour** d'un Messager (premier pas où `freeMessengers > 0`), un déclenchement par Messager libre. Énergie, solde et Comptoir sont contrôlés et le paiement fait **au départ**, jamais au déclenchement : solde insuffisant ou aucun Comptoir au départ → déclenchement retiré de la file, achat annulé, statut `INSUFFICIENT_FUNDS` / `NO_COMPTOIR`, aucun Messager ne part (§7.5) ; FE insuffisante → déclenchement gardé en tête, statut `NO_ENERGY`. Les modes **de niveau** (`REDSTONE_LEVEL`, `STORAGE_THRESHOLD`) ne mettent rien en file : leur condition est réévaluée à chaque pas et repart d'elle-même au retour du Messager. La file de `MessengerService` (M4, paiement à la commande) n'est pas utilisée par les terminaux automatiques : elle débiterait avant de savoir si l'énergie suffira au départ. *(Corrigé le 2026-12-09 : la version précédente disait « ne mettent pas en file », contraire au §7.3.)*
4. **Expédition auto** : `ASAP` (dès qu'au moins un objet vendable est disponible), `ITEM_THRESHOLD` (dès qu'**un** objet vendable atteint `threshold` : on envoie cet objet), `TOTAL_THRESHOLD` (dès que le total vendable atteint `threshold` : on envoie dans l'ordre des cases jusqu'à la capacité de la soute). Rien ne part sous le seuil.
5. **Améliorations** : Vitesse et Soute = le palier le plus haut présent compte (pas de cumul) ; Essaim = un Messager de plus par objet, total plafonné par `swarmMaxMessengers` (4) ; Saut dimensionnel = la pénalité inter-dimension (temps et frais) est ramenée à `dimJumpPercent` (50 %). 4 cases d'amélioration sur **tous** les terminaux (manuels compris, §7.3 « objets à insérer dans le terminal »).
6. **Ordinateur OC2R** : le périphérique agit au nom du propriétaire ; il n'est actif que si le propriétaire a coché « autoriser l'ordinateur » (défaut : non), pour qu'un joueur ayant accès à l'ordinateur ne dépense pas l'argent d'un autre à son insu.
7. **Recettes** : palier I en Create (`create:mechanical_crafting`), paliers II-III, Essaim et Saut en Mekanism (`mekanism:metallurgic_infusing` ou atelier avec objets Mekanism) [proposé, appliqué] ; chaque recette Mekanism a une jumelle Create sous `forge:not` + `forge:mod_loaded mekanism`, pour que le pack sans Mekanism garde les améliorations. Valeurs d'équilibrage = travail de Killian.

## Écarts au contrat (`docs/ARCHITECTURE.md`)

1. **Nouveaux contrats** à ajouter en §3 : `market.LivingMarket` (via les hooks de M4), `messenger.upgrade.MessengerUpgrades.register(Supplier<? extends Item>, UpgradeEffect)` + `UpgradeEffect`/`UpgradeKind`/`UpgradeSettings` (consommés par M15 pour les améliorations ultimes), `messenger.auto.TerminalApi` (OC2R).
2. **`shop.catalog.Article` reçoit un champ `Optional<ArticleMarket> market`** (record de `shop.catalog`, JSON `"market": {...}`) : contrat interne M4/M5, sans effet sur les autres plans ; `market` le lit par l'API publique `Article.market()`.
3. (Résolu par M0a, plus un écart) commande ajoutée sous la racine commune : `SkzRoot.literal().then(Commands.literal("market").requires(Perms.command("skz.market", false))…)` dans le `RegisterCommandsEvent` de `MarketSetup` ; jamais de racine `skz` propre.
4. Les GameTests propres à OC2R ne sont pas possibles sans OC2R au lancement ; la logique est testée par `TerminalApi` (sans type OC2R) et le branchement en jeu avec `-PwithOc2r`.

## Review Focus

1. **Ferme qui vend juste sous le seuil puis fractionne** : vendre 1 000 objets en 10 envois de 100 ne doit pas rapporter plus qu'un envoi de 1 000. Test : `fractionnerNeRapportePasPlus` (Task 1).
2. **Propriétaire à solde nul avec un terminal en `REDSTONE_LEVEL`** : aucun débit, aucun départ, statut « solde insuffisant » répété sans spam de log ni de file. Test : `soldeInsuffisantRienNePart` (Task 4).
3. **Stockage voisin plein ou retiré pendant la livraison** : les objets restent dans le tampon interne du terminal (puis la livraison en attente de M4), jamais détruits. Test : `sortieBloqueeGardeLesObjets` (Task 4).
4. **Améliorations retirées pendant que plusieurs Messagers d'Essaim sont en vol** : les vols en cours finissent ; aucun nouveau départ tant que le nombre en vol dépasse la nouvelle capacité. Test : `retirerLEssaimNAnnulePasLesVols` (Task 3).
5. **Ordinateur OC2R d'un autre joueur branché sur un terminal** : sans la case « autoriser l'ordinateur », `buy` et `sell` refusent ; avec, les montants et quantités sont bornés comme une action de page. Test : `apiRefuseSiOrdinateurNonAutorise`, `apiBorneLesQuantites` (Task 7).

---

## Structure des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/
  market/   MarketSetup.java  MarketConfig.java  MarketParams.java  MarketMath.java  MarketState.java
            SaleQuote.java  LivingMarket.java  MarketCommands.java
  shop/catalog/ArticleMarket.java   (modif. Article.java)
  messenger/upgrade/  UpgradeKind.java  UpgradeEffect.java  UpgradeSettings.java  UpgradeMath.java
            MessengerUpgrades.java  UpgradeItem.java  UpgradeContent.java
  messenger/auto/  AutoTriggerMode.java  ShippingMode.java  AutoStatus.java  AutoOrderSettings.java
            AutoShippingSettings.java  AutoLogic.java  TerminalEnergy.java  AutoOrderTerminalBlock.java
            AutoOrderTerminalBlockEntity.java  AutoShippingTerminalBlock.java  AutoShippingTerminalBlockEntity.java
            AutoTerminalMenu.java  AutoTerminalHandlers.java  TerminalApi.java  AutoContent.java
  compat/oc2r/  Oc2rCompat.java  TerminalDeviceProvider.java  TerminalPeripheral.java
  gametest/  MarketGameTests.java  UpgradeGameTests.java  AutoTerminalGameTests.java  TerminalApiGameTests.java  AutoPerfGameTests.java
src/main/resources/
  assets/skyzer_beyond/html/{auto_order_terminal,auto_shipping_terminal}/…  (+ modif. terminal_commande, shipping_terminal, shop_editor)
  data/skyzer_beyond/recipes/messenger/*.json
src/test/java/fr/eriniumgroup/skyzer/
  market/MarketMathTest.java  messenger/upgrade/UpgradeMathTest.java  messenger/auto/AutoLogicTest.java
```

---

### Task 1 : Marché vivant — calcul pur (JUnit)

**Files:**
- Create: `market/MarketParams.java`, `MarketState.java`, `SaleQuote.java`, `MarketMath.java`, `MarketConfig.java` (+ `SkyzerServerConfig`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/market/MarketMathTest.java`

**Interfaces:**
- Consumes: `shop.Trend` (M4).
- Produces :
  - `record MarketParams(long referenceVolume, int recoveryBpPerHour, int floorBp, int windowHours, boolean disabled)` ; `MarketParams withOverrides(OptionalLong referenceVolume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent, boolean disabled)` (pourcentages ×100 → points de base) ; `static MarketParams fromConfig()` (lit `MarketConfig`, hors JUnit).
  - `record MarketState(int multiplierBp, long lastHour, long[] buckets, long lastDropHour)` ; `static MarketState fresh(int windowHours, long hour)` (10 000 bp, seaux à 0, `lastDropHour = Long.MIN_VALUE`) ; `CompoundTag save()` / `static MarketState load(CompoundTag)`.
  - `record SaleQuote(long totalCents, MarketState after)`.
  - `MarketMath` : `static int target(long referenceVolume, long volume, int floorBp)` ; `static MarketState advance(MarketState s, long nowHour, MarketParams p)` ; `static SaleQuote sale(MarketState s, long count, long unitCents, long nowHour, MarketParams p)` ; `static Trend trend(MarketState s, long nowHour, MarketParams p)` ; `static long volume(MarketState s)`.
  - `MarketConfig` (section `market`) : `enabled` (true), `windowHours` (12, 1-168), `referenceVolume` (1000, ≥1), `recoveryPercentPerHour` (10, 1-100), `floorPercent` (30, 0-100), `marketHourTicks` (72000, 20-72000 ; commentaire : « durée d'une heure de marché ; baisser seulement pour un essai »), `snapshotIntervalTicks` (1200).

Algorithme (non dicté par les signatures) :
```
target(ref, V, floor) = max(floor, (int) (10000L * ref / (ref + V)))
advance(s, h, p):
    si h <= s.lastHour : rendre s
    si h - s.lastHour > p.windowHours + ceil(10000 / p.recoveryBpPerHour) + 1 :
        rendre état stable (seaux à 0, multiplicateur 10000, lastHour = h, lastDropHour inchangé)
    m = s.multiplierBp ; b = copie(s.buckets)
    pour k = s.lastHour + 1 .. h :
        b[k mod W] = 0                       // l'heure k commence vide : l'heure k-W sort de la fenêtre
        T = target(ref, somme(b), floor)
        m = min(T, m + recoveryBpPerHour)
    rendre (m, h, b, s.lastDropHour)
sale(s, n, unit, h, p):
    si p.disabled : rendre (unit·n, s)
    s = advance(s, h, p) ; Mb = s.m
    b[h mod W] += n ; Ta = target(ref, somme(b), floor) ; Ma = min(Mb, Ta)
    total = floor(unit · n · (Mb + Ma) / 20000)        // BigInteger, borné à Long.MAX_VALUE
    rendre (total, (Ma, h, b, Ma < Mb ? h : s.lastDropHour))
trend(s, h, p):
    si p.disabled : FLAT ; s = advance(s, h, p)
    si s.lastDropHour == h : DOWN ; si s.m < target(ref, somme(s.b), floor) : UP ; sinon FLAT
```

- [ ] **Step 1 : tests qui échouent** (paramètres de référence : `P = new MarketParams(1000, 1000, 3000, 12, false)`, prix unitaire 200 centimes)

```java
class MarketMathTest {
    @Test void cibleSelonLeVolume() {
        assertEquals(10000, MarketMath.target(1000, 0, 3000));
        assertEquals(5000, MarketMath.target(1000, 1000, 3000));
        assertEquals(3000, MarketMath.target(1000, 10000, 3000));   // 909 → plancher 30 %
    }
    @Test void venteDeMilleAuMultiplicateurMoyen() {
        SaleQuote q = MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, P);
        assertEquals(150_000, q.totalCents());
        assertEquals(5000, q.after().multiplierBp());
    }
    @Test void venteMassiveTombeAuPlancher() {
        SaleQuote q = MarketMath.sale(MarketState.fresh(12, 0), 10_000, 200, 0, P);
        assertEquals(1_300_000, q.totalCents());
        assertEquals(3000, q.after().multiplierBp());
    }
    @Test void fractionnerNeRapportePasPlus() {
        // dix ventes de 100 à l'heure 0 : somme des totalCents <= 150_000
    }
    @Test void remonteeLenteApresLaFenetre() {
        MarketState s = MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, P).after();
        assertEquals(5000, MarketMath.advance(s, 11, P).multiplierBp());
        assertEquals(6000, MarketMath.advance(s, 12, P).multiplierBp());
        assertEquals(7000, MarketMath.advance(s, 13, P).multiplierBp());
        assertEquals(10000, MarketMath.advance(s, 16, P).multiplierBp());
        assertEquals(10000, MarketMath.advance(s, 500, P).multiplierBp());
    }
    @Test void advanceEstIncremental() { /* advance(advance(s,5),13) == advance(s,13) */ }
    @Test void tendance() {
        MarketState s = MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, P).after();
        assertEquals(Trend.DOWN, MarketMath.trend(s, 0, P));
        assertEquals(Trend.FLAT, MarketMath.trend(s, 1, P));
        assertEquals(Trend.UP, MarketMath.trend(s, 12, P));
        assertEquals(Trend.FLAT, MarketMath.trend(s, 16, P));
    }
    @Test void marcheDesactive() {
        MarketParams off = new MarketParams(1000, 1000, 3000, 12, true);
        assertEquals(200_000, MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, off).totalCents());
        assertEquals(Trend.FLAT, MarketMath.trend(MarketState.fresh(12, 0), 0, off));
    }
    @Test void surchargeParArticle() {
        MarketParams o = P.withOverrides(OptionalLong.of(4000), OptionalInt.of(25), OptionalInt.empty(), false);
        assertEquals(4000, o.referenceVolume()); assertEquals(2500, o.recoveryBpPerHour()); assertEquals(3000, o.floorBp());
        assertEquals(8000, MarketMath.target(o.referenceVolume(), 1000, o.floorBp()));
    }
    @Test void pasDeDebordement() { /* unit = Long.MAX_VALUE / 2, n = 1000 → totalCents == Long.MAX_VALUE, pas d'exception */ }
    @Test void etatSauveEtRelu() { /* load(save(s)) égal champ à champ, seaux compris */ }
}
```

- [ ] **Step 2 : `./gradlew test --tests 'fr.eriniumgroup.skyzer.market.MarketMathTest'`** → échec de compilation.
- [ ] **Step 3 : implémenter** selon l'algorithme.
- [ ] **Step 4 : relancer** → 11 tests verts.
- [ ] **Step 5 : commit** — `git commit -m "Marché vivant : calcul des multiplicateurs de rachat (seaux horaires, plancher, remontée)"`.

---

### Task 2 : Marché vivant branché sur le Comptoir, réglages par article, `/skz market`

**Files:**
- Create: `market/LivingMarket.java`, `market/MarketCommands.java`, `market/MarketSetup.java`, `shop/catalog/ArticleMarket.java`, `gametest/MarketGameTests.java`
- Modify: `shop/catalog/Article.java` (champ `Optional<ArticleMarket> market`, `CODEC`), `src/test/.../shop/catalog/CatalogTest.java` (lecture du champ), `shop/web/ShopEditorHandlers.java` + `html/shop_editor/*` (4 champs du marché), `SkyzerBeyond.java` (`MarketSetup.init`), lang

**Interfaces:**
- Consumes: `ShopService.setBuybackPricer`, `ShopService.setTrendProvider`, `ShopService.catalog()`, Task 1, `SkyzerData.get(server, "market", …)`.
- Produces :
  - `record ArticleMarket(OptionalLong referenceVolume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent, boolean disabled)` + `CODEC` (dans `shop.catalog` : c'est une donnée du catalogue ; JSON `"market": {"referenceVolume": 4000, "recoveryPercentPerHour": 25, "floorPercent": 40, "disabled": false}`, champs facultatifs) ; test ajouté à `CatalogTest` : `leChampMarketSeLit`.
  - `LivingMarket implements BuybackPricer, TrendProvider` (`SavedData` `skyzer_beyond_market`) : `static LivingMarket get(MinecraftServer)` ; `long quote(Article a, int count, long nowTick)` ; `long commit(Article a, int count, long nowTick)` ; `Trend trend(Article a, long nowTick)` ; `int multiplierBp(Article a, long nowTick)` ; `List<Snapshot> history(String articleId)` avec `record Snapshot(long hour, int multiplierBp, long volume)` (48 dernières heures) ; `void snapshotPass(long nowTick)`.
  - `/skz market <objet>` (`ItemArgument`), enregistré par `SkzRoot.literal().then(Commands.literal("market").requires(Perms.command("skz.market", false)).then(Commands.argument("item", ItemArgument.item(ctx))…))` (nœud `skyzer_beyond.command.skz.market`) → pour chaque article de rachat de cet objet : prix de base, multiplicateur courant (%), cible, volume dans la fenêtre, tendance, puis les 24 dernières heures (`heure, multiplicateur, volume`) ; réservé au staff.

Règles : `nowHour = nowTick / marketHourTicks` ; état créé à la première vente ; `commit` appelle `setDirty()` ; `snapshotPass` (toutes les `snapshotIntervalTicks` par `ServerTickEvent` END) n'agit que si l'heure a changé : avance chaque état et ajoute un `Snapshot` (anneau de 48). `MarketSetup` branche les hooks à `ServerStartedEvent` si `market.enabled`, sinon laisse le pricer par défaut de M4 (prix fixe).

- [ ] **Step 1 : GameTests qui échouent**

```java
@GameTest void venteMassiveBaissePuisRemonte(GameTestHelper h) {
    // critère 19 (logique) : article fer sellPrice 200, market par défaut ; ShopService.sell(vendeur, 1000 fer, t0) → +150 000 ;
    // multiplierBp(fer, t0) == 5000 ; quote(fer, 1, t0) == 99 ;
    // multiplierBp à t0 + 12·marketHourTicks == 6000 ; quote(fer, 1, même instant) == 120 ;
    // multiplierBp à t0 + 16·marketHourTicks == 10000
}
@GameTest void prixDAchatInchange(GameTestHelper h) { /* après la vente massive, ShopService.quote achat fer == buyPrice */ }
@GameTest void tendanceDansLaPageDuComptoir(GameTestHelper h) { /* CatalogJson.page juste après la vente → "trend":"down" */ }
@GameTest void marketDesactiveParArticle(GameTestHelper h) { /* market.disabled → crédit = 200·n */ }
@GameTest void commandeMarketAfficheLHistorique(GameTestHelper h) { /* exécuter /skz market minecraft:iron_ingot (console) → sortie contient "50 %" */ }
```

- [ ] **Step 2 : `./gradlew runGameTestServer`** (verrou) → échec attendu.
- [ ] **Step 3 : implémenter** ; clés `skyzer_beyond.market.*`.
- [ ] **Step 4 : relancer** → verts ; `./gradlew build`.
- [ ] **Step 5 : commit** — `git commit -m "Marché vivant : prix de rachat dynamiques au Comptoir, tendance, /skz market"`.

---

### Task 3 : Améliorations des Messagers — effets, cases, point d'extension

**Files:**
- Create: `messenger/upgrade/UpgradeKind.java`, `UpgradeEffect.java`, `UpgradeSettings.java`, `UpgradeMath.java`, `MessengerUpgrades.java`, `UpgradeItem.java`, `UpgradeContent.java`
- Modify: `messenger/terminal/AbstractTerminalBlockEntity.java` (4 cases `upgrades()`), `TerminalMenu.java` (4 cases d'amélioration + `WebSlotZone("upgrades", 380, 40, 1, 4)` ajoutée à `zones()`), `MessengerConfig.java`, pages `terminal_commande` et `shipping_terminal` (zone réservée des 4 cases), lang
- Test: `src/test/java/fr/eriniumgroup/skyzer/messenger/upgrade/UpgradeMathTest.java`, `gametest/UpgradeGameTests.java`

**Interfaces:**
- Consumes: `TerminalCaps` (M4), `MessengerService.setCaps`.
- Produces :
  - **Point d'extension (contrat, consommé par M15 Tâche 15)** — paquet `fr.eriniumgroup.skyzer.messenger.upgrade` :
    ```java
    public enum UpgradeKind { SPEED, CARGO, SWARM, DIM_JUMP }

    /** amount(s) selon kind : SPEED = multiplicateur de vitesse (double, > 0) ; CARGO = piles de soute (arrondi vers le bas, ≥ 1) ;
     *  SWARM = Messagers en plus par objet ; DIM_JUMP = pourcentage de la pénalité inter-dimension conservé (0-100, 0 = aucune pénalité).
     *  level : 1-3 pour les paliers de M5, 4 pour les « ultimes » de M15 (1-9 accepté). */
    public record UpgradeEffect(UpgradeKind kind, int level, ToDoubleFunction<UpgradeSettings> amount) {
        public static UpgradeEffect tier(UpgradeKind kind, int level);   // paliers de M5, valeur lue dans UpgradeSettings (config)
    }

    public record UpgradeSettings(double[] speedMultipliers, int[] cargoStacks, int baseCargoStacks,
                                  int swarmMaxMessengers, int dimJumpPercent) {
        public static UpgradeSettings fromConfig();
    }

    public final class MessengerUpgrades {
        /** Appelable dès le constructeur du mod (XxxSetup.init) ; l'objet est résolu à la première lecture.
         *  Deux enregistrements pour le même objet → IllegalStateException à la résolution. */
        public static void register(Supplier<? extends Item> item, UpgradeEffect effect);
        public static Optional<UpgradeEffect> effectOf(ItemStack stack);
        public static TerminalCaps capsFor(IItemHandler upgrades);
    }
    ```
    Valeurs de `tier` : SPEED → `speedMultipliers[level-1]`, CARGO → `cargoStacks[level-1]`, SWARM → 1, DIM_JUMP → `dimJumpPercent`.
    Règle de cumul (`UpgradeMath`) : pour SPEED, CARGO et DIM_JUMP, l'effet de **plus haut `level`** présent s'applique seul ; SWARM s'additionne (`1 + Σ amount × nombre`), plafonné par `swarmMaxMessengers`.
    Branchement attendu de M15 (suite A de sa Tâche 15, à recopier tel quel) : `MessengerUpgrades.register(FusionContent.MESSENGER_UPGRADE_SPEED_ULTIMATE, new UpgradeEffect(UpgradeKind.SPEED, 4, s -> s.speedMultipliers()[2] * 1.5))` ; `…CARGO_ULTIMATE, new UpgradeEffect(UpgradeKind.CARGO, 4, s -> s.cargoStacks()[2] + 9)` ; `…DIMENSIONAL_ULTIMATE, new UpgradeEffect(UpgradeKind.DIM_JUMP, 4, s -> 0)`. Les entrées de ses recettes sont les objets de M5 `skyzer_beyond:messenger_speed_upgrade_3`, `skyzer_beyond:messenger_cargo_upgrade_3`, `skyzer_beyond:messenger_dimensional_jump_upgrade`.
  - `UpgradeMath.caps(List<Map.Entry<UpgradeEffect,Integer>> effectsWithCount, UpgradeSettings s) → TerminalCaps` (pur, sans registre).
  - `UpgradeContent` : `SPEED_1..3`, `CARGO_1..3`, `SWARM`, `DIM_JUMP` (`UpgradeItem`, pile max 1 sauf `SWARM` : 16), enregistrés par `MessengerUpgrades.register(UpgradeContent.SPEED_1, UpgradeEffect.tier(SPEED, 1))`, etc., depuis `MessengerSetup.init`.
  - Config `messenger` : `speedMultipliers` (`[1.5, 2.0, 3.0]`), `cargoStacks` (`[18, 27, 36]`), `swarmMaxMessengers` (4, 1-16), `dimJumpPercent` (50, 0-100).

Règles : case d'amélioration n'accepte que `effectOf(s).isPresent()` ; à chaque changement **réel** du contenu (comparaison au tick suivant, note BDC « SlotItemHandler ») → `MessengerService.setCaps(terminalId, capsFor(upgrades))`. `MessengerService` (M4) lance un vol seulement si `vols en cours < caps.messengers()` : retirer un Essaim n'annule rien.

- [ ] **Step 1 : tests qui échouent**

```java
class UpgradeMathTest {
    static final UpgradeSettings S = new UpgradeSettings(new double[]{1.5, 2.0, 3.0}, new int[]{18, 27, 36}, 9, 4, 50);
    @Test void sansAmelioration() { assertEquals(new TerminalCaps(1, 9, 1.0, 100), UpgradeMath.caps(List.of(), S)); }
    @Test void vitesseLePlusHautPalier() { /* SPEED 1 + SPEED 3 → speedMultiplier 3.0 */ }
    @Test void soutePalier2() { /* CARGO 2 → cargoStacks 27 */ }
    @Test void essaimPlafonne() { /* SWARM ×5 → messengers 4 ; SWARM ×2 → 3 */ }
    @Test void sautDimensionnel() { /* DIM_JUMP → interDimPercent 50 */ }
    @Test void ultimesDeM15() {
        // effets écrits comme M15 les enregistre :
        // SPEED_III + new UpgradeEffect(SPEED, 4, s -> s.speedMultipliers()[2] * 1.5) → speedMultiplier 4.5
        // new UpgradeEffect(CARGO, 4, s -> s.cargoStacks()[2] + 9) → cargoStacks 45
        // DIM_JUMP + new UpgradeEffect(DIM_JUMP, 4, s -> 0) → interDimPercent 0
    }
    @Test void plusHautNiveauGagne() { /* CARGO level 4 (45) + CARGO 1 (18) → 45, pas de cumul */ }
}
```
```java
@GameTest void essaimFaitPartirDeuxMessagers(GameTestHelper h) { /* 1 SWARM, deux commandes → deux vols OUTBOUND simultanés */ }
@GameTest void vitesseRaccourcitLeVol(GameTestHelper h) { /* SPEED 2 → durée de l'ALLER = legTicks(d, 16, …) */ }
@GameTest void retirerLEssaimNAnnulePasLesVols(GameTestHelper h) { /* 2 vols en cours, retrait → les 2 finissent, la commande suivante attend */ }
@GameTest void sautDimensionnelReduitLaPenalite(GameTestHelper h) { /* frais inter-dim 500 → 250 ; +1200 ticks → +600 */ }
```

- [ ] **Step 2 : lancer** `./gradlew test --tests '*UpgradeMathTest'` puis `runGameTestServer` → échecs attendus.
- [ ] **Step 3 : implémenter.**
- [ ] **Step 4 : relancer** → verts (7 JUnit, 4 GameTests).
- [ ] **Step 5 : commit** — `git commit -m "Messagers : améliorations Vitesse, Soute, Essaim, Saut dimensionnel et point d'extension"`.

---

### Task 4 : Terminal d'achat automatique

**Files:**
- Create: `messenger/auto/AutoTriggerMode.java`, `AutoStatus.java`, `AutoOrderSettings.java`, `AutoLogic.java`, `TerminalEnergy.java`, `AutoOrderTerminalBlock.java`, `AutoOrderTerminalBlockEntity.java`, `AutoContent.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/messenger/auto/AutoLogicTest.java`, `gametest/AutoTerminalGameTests.java`
- Modify: `MessengerConfig.java`, lang

**Interfaces:**
- Consumes: `AbstractTerminalBlockEntity` (M4, kind `AUTO_ORDER`), `MessengerService.placeOrder/freeMessengers/takePendingDelivery/caps`, `EconomyService.balance`, `ForgeCapabilities.ITEM_HANDLER/ENERGY`, `ItemHandlerHelper.insertItem`.
- Produces :
  - `enum AutoTriggerMode { REDSTONE_RISING, REDSTONE_LEVEL, STORAGE_THRESHOLD, COMPUTER }`.
  - `enum AutoStatus { IDLE, WAITING_TRIGGER, IN_FLIGHT, QUEUED, QUEUE_FULL, NO_ENERGY, INSUFFICIENT_FUNDS, NO_COMPTOIR, OUTPUT_BLOCKED, BELOW_THRESHOLD, COMPUTER_DISABLED }` (clé `skyzer_beyond.messenger.auto.status.<nom en minuscules>`).
  - `record AutoOrderSettings(List<CartLine> lines, AutoTriggerMode trigger, int threshold, Direction outputFace, boolean allowComputer)` + `CODEC` (≤ 9 lignes, `1 ≤ count ≤ 4096`).
  - `AutoLogic.shouldOrder(AutoTriggerMode m, boolean poweredNow, boolean poweredBefore, long storedCount, int threshold, boolean messengerFree) → boolean` (modes de niveau ; pour un mode discret, le départ se décide par la file ci-dessous).
  - `AutoLogic.isDiscrete(AutoTriggerMode m) → boolean` (`REDSTONE_RISING`, `COMPUTER`) ; `AutoLogic.risingEdge(boolean poweredNow, boolean poweredBefore) → boolean` (indépendant de la disponibilité du Messager) ; `AutoLogic.enqueue(int pending, int max) → int` (`min(pending + 1, max)`, `max ≤ 0` → `0`).
  - `TerminalEnergy extends EnergyStorage` (réception seule ; `boolean tryConsume(int fe)`).
  - `AutoOrderTerminalBlockEntity` : `AutoOrderSettings settings()`, `void applySettings(ServerPlayer actor, AutoOrderSettings s)`, `AutoStatus status()`, `TerminalEnergy energy()`, tampon interne de **9** cases exposé en **extraction** sur toutes les faces (câbles de transport), FE en réception sur toutes les faces ; `OrderResult orderNow(String source)` (appelé par la logique et par `TerminalApi`) ; `int pendingTriggers()` (taille de la file `pending`) ; `boolean trigger(List<CartLine> lines, String source)` (front montant ou `TerminalApi.buy` : ajoute un `QueuedTrigger` si `AutoLogic.enqueue(taille, max) > taille`, sinon `false` et statut `QUEUE_FULL` ; le pas suivant fait partir la tête de file si un Messager est libre).
  - Config `messenger` : `autoEnergyCapacity` (100 000 FE), `autoEnergyMaxReceive` (1 000 FE/t), `autoEnergyPerTrip` (2 000 FE), `autoStepTicks` (20).

Pas de simulation (toutes les `autoStepTicks`, chunk chargé) : (1) vider la livraison en attente (`takePendingDelivery`) dans le tampon interne ; (2) pousser le tampon vers `outputFace` si le voisin est chargé et expose `ITEM_HANDLER` (sinon `OUTPUT_BLOCKED` tant que le tampon est plein) ; (3) déclencheurs : mode discret → un front montant mémorisé (ou un `buy()` reçu) appelle `trigger(...)` avec `maxQueuePerTerminal` pour borne (statut `QUEUED`, ou `QUEUE_FULL` si déjà au maximum) ; mode de niveau → `shouldOrder(...)` ; (4) départ si un Messager est libre **et** (file `pending` non vide en mode discret — on commande les lignes de sa tête —, `shouldOrder` vrai sinon) : nombre de voyages `ceil(piles / caps.cargoStacks)`, énergie `voyages × autoEnergyPerTrip` sinon `NO_ENERGY` ; `balance(owner) < quote` → `INSUFFICIENT_FUNDS` ; aucun Comptoir → `NO_COMPTOIR` ; sinon `placeOrder(terminalId, owner, lines)` puis `tryConsume` (dans cet ordre : l'énergie n'est retirée que si la commande est acceptée) ; en mode discret, un départ accepté retire un déclenchement de la file, `INSUFFICIENT_FUNDS` et `NO_COMPTOIR` en retirent un aussi (achat annulé), `NO_ENERGY` le garde. `neighborChanged` mémorise le front montant (`hasNeighborSignal`) pour le pas suivant. Statut, énergie ou file changés → `setChanged()` et `WebNet.patch` aux écrans ouverts (Task 6).

- [ ] **Step 1 : tests qui échouent**

```java
class AutoLogicTest {
    @Test void frontMontant() {
        assertTrue(AutoLogic.shouldOrder(REDSTONE_RISING, true, false, 0, 0, true));
        assertFalse(AutoLogic.shouldOrder(REDSTONE_RISING, true, true, 0, 0, true));
    }
    @Test void niveau() { assertTrue(AutoLogic.shouldOrder(REDSTONE_LEVEL, true, true, 0, 0, true)); }
    @Test void seuilDeStock() {
        assertTrue(AutoLogic.shouldOrder(STORAGE_THRESHOLD, false, false, 10, 32, true));
        assertFalse(AutoLogic.shouldOrder(STORAGE_THRESHOLD, false, false, 32, 32, true));
    }
    @Test void ordinateurJamaisSeul() { assertFalse(AutoLogic.shouldOrder(COMPUTER, true, false, 0, 99, true)); }
    @Test void messagerOccupe() { assertFalse(AutoLogic.shouldOrder(REDSTONE_LEVEL, true, true, 0, 0, false)); }
    @Test void fileBornee() {
        assertEquals(1, AutoLogic.enqueue(0, 16));
        assertEquals(16, AutoLogic.enqueue(16, 16));
        assertEquals(0, AutoLogic.enqueue(3, 0));
        assertTrue(AutoLogic.isDiscrete(REDSTONE_RISING) && AutoLogic.isDiscrete(COMPUTER));
        assertFalse(AutoLogic.isDiscrete(REDSTONE_LEVEL) || AutoLogic.isDiscrete(STORAGE_THRESHOLD));
        assertTrue(AutoLogic.risingEdge(true, false)); assertFalse(AutoLogic.risingEdge(true, true));
    }
}
```
```java
@GameTest(timeoutTicks = 600) void achatAutoParFrontRedstoneDansLeCoffre(GameTestHelper h) {
    // critère 17 (vanilla) : terminal + coffre sur outputFace, Comptoir à 10 blocs, 10 000 FE, solde 1 000 ⟡,
    // ligne fer×16, REDSTONE_RISING ; poser un bloc de redstone → succeedWhen : coffre contient 16 fer ; énergie == 8 000
}
@GameTest(timeoutTicks = 200) void sansFERienNePart(GameTestHelper h) { /* énergie 0 → statut NO_ENERGY, aucun vol, solde intact */ }
@GameTest(timeoutTicks = 200) void soldeInsuffisantRienNePart(GameTestHelper h) { /* solde 0, REDSTONE_LEVEL → INSUFFICIENT_FUNDS, aucun vol ni débit, FE intacte */ }
@GameTest(timeoutTicks = 600) void seuilDeStockRemplitLeCoffre(GameTestHelper h) { /* coffre 10 fer, seuil 32, ligne fer×16 → 2 commandes puis arrêt à 42 */ }
@GameTest(timeoutTicks = 600) void sortieBloqueeGardeLesObjets(GameTestHelper h) { /* coffre plein → 16 fer dans le tampon interne, OUTPUT_BLOCKED */ }
@GameTest(timeoutTicks = 600) void unCableTireDuTampon(GameTestHelper h) { /* trémie sous le terminal → reçoit le fer du tampon */ }
@GameTest(timeoutTicks = 1200) void frontMontantPendantUnVolAchatAuRetour(GameTestHelper h) {
    // §7.3 « en file » : REDSTONE_RISING, 1 Messager, Comptoir à 10 blocs, solde 1 000 ⟡, 10 000 FE, ligne fer×16 ;
    // 1er front → vol OUTBOUND ; 2e front pendant ce vol → pendingTriggers == 1, statut QUEUED, aucun 2e vol, solde
    // débité une seule fois ; au retour du Messager → 2e départ au pas suivant, pendingTriggers == 0 ;
    // succeedWhen : coffre = 32 fer, énergie == 6 000, deux débits au journal
}
@GameTest(timeoutTicks = 1200) void fileBorneeAuMax(GameTestHelper h) {
    // limite injectée à 2 (AutoTerminalTesting.queueLimit(2), jamais ConfigValue.set en cours de route — note BDC) ;
    // 5 fronts pendant le premier vol → pendingTriggers == 2, statut QUEUE_FULL ; ensuite exactement 2 départs, puis plus rien
}
@GameTest(timeoutTicks = 800) void soldeInsuffisantAuDepartRetireLeDeclenchement(GameTestHelper h) {
    // 2e front mis en file pendant le vol, solde vidé avant le retour → au retour : INSUFFICIENT_FUNDS,
    // pendingTriggers == 0, aucun vol ni débit, FE intacte
}
```

- [ ] **Step 2 : lancer** JUnit puis `runGameTestServer` → échecs attendus.
- [ ] **Step 3 : implémenter** (bloc `ProtectedBlock` comme M4, propriétaire + staff seuls).
- [ ] **Step 4 : relancer** → verts.
- [ ] **Step 5 : commit** — `git commit -m "Terminal d'achat automatique : déclencheurs redstone, seuil, FE, paiement du propriétaire"`.

---

### Task 5 : Terminal d'expédition automatique

**Files:**
- Create: `messenger/auto/ShippingMode.java`, `AutoShippingSettings.java`, `AutoShippingTerminalBlock.java`, `AutoShippingTerminalBlockEntity.java`
- Modify: `AutoLogic.java`, `AutoLogicTest.java`, `AutoTerminalGameTests.java`, lang

**Interfaces:**
- Consumes: `MessengerService.ship/freeMessengers/caps/addArrivalListener`, `ShopService.buybackArticle`, `Buyback.accepts`, `TerminalEnergy`.
- Produces :
  - `enum ShippingMode { ASAP, ITEM_THRESHOLD, TOTAL_THRESHOLD }` ; `record AutoShippingSettings(ShippingMode mode, int threshold, Direction inputFace, boolean allowComputer)` + `CODEC` (`1 ≤ threshold ≤ 1 000 000`).
  - `AutoLogic.pickShipment(ShippingMode m, int threshold, List<Stock> sellable, int capacityItems) → List<Stock>` avec `record Stock(String key, int slot, int count, int maxStack)` (`key` = id + NBT : sans type Minecraft, testable) ; liste vide = rien ne part.
  - `AutoShippingTerminalBlockEntity` : tampon interne de **9** cases (insertion par câble, objets vendables seulement), tire en plus du voisin `inputFace` ; `ShipResult shipNow(String source)`.

Pas : candidats = tampon interne + voisin `inputFace` (s'il est chargé), objets vendables seulement (comptés par `simulate`) ; `pickShipment` ; si non vide et Messager libre et FE ≥ `autoEnergyPerTrip` et `balance ≥ port` → extraire réellement les quantités choisies (tampon d'abord, puis voisin), `ship(...)`, consommer la FE. Prix de vente fixé à l'arrivée (M4) ; à l'arrivée, l'`ArrivalListener` met le statut à jour (« vendu X ⟡ »).

- [ ] **Step 1 : tests qui échouent**

```java
@Test void totalSousLeSeuilRienNePart() { /* TOTAL 256, 255 fer → vide */ }
@Test void totalAuSeuilPart() { /* TOTAL 256, 256 fer → 256 */ }
@Test void totalPlafonneParLaSoute() { /* TOTAL 256, 1000 fer, capacité 576 → 576 */ }
@Test void seuilParObjet() { /* ITEM 64 : 63 fer + 63 or → vide ; 64 fer + 10 or → 64 fer seulement */ }
@Test void desQuePossible() { /* ASAP : 1 fer → 1 */ }
```
```java
@GameTest(timeoutTicks = 800) void expeditionAutoPartA256EtPasAvant(GameTestHelper h) {
    // critère 18 : coffre voisin 255 fer, TOTAL 256 → 60 ticks sans vol ; +1 fer → un vol SALE de 256, coffre vide ;
    // +300 fer immédiatement → aucun second vol tant que le premier n'est pas revenu (sans Essaim) ;
    // après le retour → second départ ; solde crédité à chaque arrivée au Comptoir
}
@GameTest(timeoutTicks = 200) void expeditionSansFERienNePart(GameTestHelper h) {}
@GameTest(timeoutTicks = 200) void lesObjetsNonRachetablesRestentDansLeCoffre(GameTestHelper h) { /* terre + fer → seul le fer part */ }
```

- [ ] **Step 2 : lancer** → échecs attendus.
- [ ] **Step 3 : implémenter.**
- [ ] **Step 4 : relancer** → verts.
- [ ] **Step 5 : commit** — `git commit -m "Terminal d'expédition automatique : seuils par objet ou total, stockage voisin, FE"`.

---

### Task 6 : Écrans des terminaux automatiques, recettes, visuels

**Files:**
- Create: `messenger/auto/AutoTerminalMenu.java`, `AutoTerminalHandlers.java`, `client/messenger/AutoTerminalScreen.java` (`extends HybridWebScreen<AutoTerminalMenu>`), `html/auto_order_terminal/*`, `html/auto_shipping_terminal/*`, `data/skyzer_beyond/recipes/messenger/*.json` (tableau ci-dessous), assets des 2 blocs et 8 objets (après validation)
- Modify: `client/messenger/MessengerClient.java` (`MenuScreens.register(AutoContent.AUTO_TERMINAL_MENU.get(), AutoTerminalScreen::new)`), `MessengerSetup.java` (`WebScreens.declare("auto_order_terminal", "skyzer_beyond.shop.ui.", "skyzer_beyond.messenger.auto.", "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.")`, `declare("auto_shipping_terminal", "skyzer_beyond.messenger.auto.", "skyzer_beyond.messenger.status.", "skyzer_beyond.messenger.phase.")`), lang (libellés des pages sous `skyzer_beyond.messenger.auto.*`, statuts `skyzer_beyond.messenger.auto.status.*`)

**Interfaces:**
- Consumes: `HybridMenu`, `WebSlotZone`, `WebNet.openMenu/push`, `WebSessions.pos`, `WebJson.item`, `HybridWebScreen`, `WebActionRouter.register(screen, action, (ServerPlayer p, JsonObject payload) -> …)`, `CatalogJson`, `catalog.js`, `TerminalStatusJson` (M4).
- Produces : `AutoTerminalMenu extends AbstractContainerMenu implements HybridMenu` (`webScreen()` = `"auto_order_terminal"` ou `"auto_shipping_terminal"`, `panelWidth()` 420, `panelHeight()` 260, `zones()` = `[WebSlotZone("buffer", 12, 150, 9, 1), WebSlotZone("upgrades", 380, 40, 1, 4), WebSlotZone("inventory", 130, 172, 9, 4)]`), ouvert par `WebNet.openMenu(p, provider, buf -> buf.writeBlockPos(pos), webScreen, init, pos)` ; écrans `auto_order_terminal` (actions `settings_load`, `settings_save {lines, trigger, threshold, outputFace, allowComputer}`, `catalog_query`, `status`) et `auto_shipping_terminal` (`settings_load`, `settings_save {mode, threshold, inputFace, allowComputer}`, `status`) ; enregistrement serveur : terminal visé = `WebSessions.pos(p)` (jamais lu dans le payload), propriétaire ou staff seulement (`Ownership.canManage`), `Guard.near(p, pos, 8.0)`, bornes de Task 4/5 ; articles et objets envoyés à la page par `WebJson.item`. État : complet dans l'`init` de `WebNet.openMenu` ; ensuite, à chaque pas de 20 ticks où il a changé, `WebNet.patch(p, screen, {"status": …, "energy": …, "pending": n, "flights": [...]})` (seuls les champs changés ; tableau `flights` remplacé en entier, RFC 7386) ; page abonnée par `Kit.onPatch(fn)`.

Page (DA) : liste d'articles + quantités (sélecteur depuis le catalogue paginé), mode de déclenchement, seuil, faces (sélecteur des 6 faces), barre FE au dégradé Engrenage, statut (couleur d'erreur `#ef4444`), vols en cours (statut §7.4 de M4), case « autoriser l'ordinateur » ; zones réservées alignées sur les 4 cases d'amélioration et les 9 cases du tampon.

Recettes [proposé] (chaque recette Mekanism a sa jumelle Create sous `forge:not mod_loaded mekanism`) :
| Objet | Recette principale | Jumelle sans Mekanism |
|---|---|---|
| `messenger_speed_upgrade_1` | `create:mechanical_crafting` ` P `/`BMB`/` E ` (P `create:propeller`, B `#forge:ingots/brass`, M `create:precision_mechanism`, E `create:electron_tube`) | — |
| `messenger_speed_upgrade_2` | `mekanism:metallurgic_infusing` : `speed_upgrade_1` + `mekanism:redstone` ×80 | mechanical_crafting `PUP` + `MEM` (U = palier 1) |
| `messenger_speed_upgrade_3` | infusing : palier 2 + `mekanism:diamond` ×80 | mechanical_crafting avec `#forge:gems/diamond` |
| `messenger_cargo_upgrade_1` | mechanical_crafting `BCB`/`CVC`/`BCB` (V `create:item_vault`, C `create:chute`, B `#forge:ingots/brass`) | — |
| `messenger_cargo_upgrade_2` | infusing : palier 1 + `mekanism:gold` ×80 | mechanical_crafting avec `#forge:ingots/gold` |
| `messenger_cargo_upgrade_3` | infusing : palier 2 + `mekanism:refined_obsidian` ×80 | mechanical_crafting avec `#forge:obsidian` |
| `messenger_swarm_upgrade` | `minecraft:crafting_shaped` `CPC`/`PBP`/`CPC` (C `mekanism:advanced_control_circuit`, P `create:propeller`, B `create:brass_casing`) sous `forge:mod_loaded mekanism` | mechanical_crafting avec `create:precision_mechanism` à la place des circuits |
| `messenger_dimensional_jump_upgrade` | crafting_shaped `ETE`/`TMT`/`ETE` (T `mekanism:teleportation_core`, E `minecraft:ender_pearl`, M `create:precision_mechanism`) sous condition Mekanism | mechanical_crafting avec `minecraft:ender_eye` |
| `auto_order_terminal` / `auto_shipping_terminal` | atelier : `terminal_commande` / `shipping_terminal` + `create:precision_mechanism` + `create:electron_tube` + `minecraft:redstone_block` | — |

- [ ] **Step 1 : visuels** — skills `blockbench-*` : 2 blocs (variantes « automatiques » des terminaux de M4 avec câblage et voyant FE) et 8 icônes d'amélioration (hexagone doré, chiffre romain, couleur par famille : Vitesse cyan `#38bdf8`, Soute ambre `#fb923c`, Essaim violet `#a855f7`, Saut `#7F77DD`) ; aperçu à Killian ; **ÉTAPE BLOQUANTE : validation de Killian avant intégration** (modèle provisoire en attendant).
- [ ] **Step 2 : GameTests qui échouent** : `lesRecettesExistentAvecEtSansMekanism` (le gestionnaire de recettes du serveur de test contient chaque id de sortie au moins une fois — Mekanism absent du lancement de dev : ce sont les jumelles Create qui doivent être chargées), `reglagesRefusesAUnAutreJoueur`, `reglagesHorsBornesRefuses` (12 lignes, seuil 0, face inconnue), `etatEnPatchSeulementAuChangement` (écran ouvert pour un joueur de test : changement d'énergie → un `S2CWebPatch` ne contenant que `energy` ; pas suivant sans changement → aucun paquet ; nouveau déclenchement en file → patch avec `pending`).
- [ ] **Step 3 : `./gradlew runGameTestServer`** → échec attendu ; **Step 4 : implémenter** handlers, pages, recettes ; relancer → verts.
- [ ] **Step 5 : commit** — `git commit -m "Terminaux automatiques : écrans, recettes Create et Mekanism, modèles validés"`.

---

### Task 7 : `TerminalApi` et périphérique OC2R

**Files:**
- Create: `messenger/auto/TerminalApi.java`, `compat/oc2r/Oc2rCompat.java`, `compat/oc2r/TerminalDeviceProvider.java`, `compat/oc2r/TerminalPeripheral.java`, `gametest/TerminalApiGameTests.java`
- Modify: `MessengerSetup.java` (`if (ModList.get().isLoaded("oc2r")) Oc2rCompat.init(modBus)`)

**Interfaces:**
- Consumes: terminaux de M4 et de Tasks 4-5, `ShopService`, `EconomyService.balance`, `MessengerService.statusOf/queueSize`.
- Produces :
  - `TerminalApi` (sans type OC2R) : `static List<Map<String,Object>> catalog(AbstractTerminalBlockEntity t)` (articles visibles du propriétaire : `id`, `item`, `name`, `buyPrice`, `sellPrice` en centimes, `trend`) ; `static long balance(t)` ; `static Map<String,Object> buy(t, String itemOrArticleId, int count)` ; `static Map<String,Object> sell(t)` ; `static List<Map<String,Object>> droneStatus(t)` ; `static List<Map<String,Object>> queue(t)`. Sur un terminal **automatique** en mode `COMPUTER`, `buy` passe par `trigger(List.of(ligne), "computer")` (file bornée de la Task 4) et répond `{"ok":true,"queued":true,"pending":n}` si aucun Messager n'est libre, `{"ok":false,"error":"queue_full"}` si la file est pleine ; sur un `terminal_commande` manuel, `buy` appelle `MessengerService.placeOrder` (file de M4, paiement à la commande). Refus (`{"ok":false,"error":<clé>}`) si `allowComputer` est faux, si le terminal n'est pas du bon genre (`buy` : commande, `sell` : expédition), si `count` hors `1..4096`.
  - `TerminalPeripheral` : méthodes `@Callback` `getCatalog()`, `getBalance()`, `buy(@Parameter("item") String item, @Parameter("count") int count)`, `sell()`, `getDroneStatus()`, `getQueue()` qui délèguent à `TerminalApi` ; nom de périphérique `skyzer_terminal`.
  - `TerminalDeviceProvider implements BlockDeviceProvider` : `getDevice(query)` → si `query.getLevel().getBlockEntity(query.getQueryPosition()) instanceof AbstractTerminalBlockEntity t` : `Invalidatable.of(new ObjectDevice(new TerminalPeripheral(t), "skyzer_terminal"))`, sinon `Invalidatable.empty()`.
  - `Oc2rCompat.init(IEventBus)` : `DeferredRegister.create(li.cil.oc2.api.util.Registries.BLOCK_DEVICE_PROVIDER, SkyzerBeyond.MOD_ID)`, entrée `terminal` → `TerminalDeviceProvider::new`, `register(modBus)`.

Note pour le serveur (à écrire dans le commentaire du réglage `messenger.oc2r` et dans `tasks/todo.md`) : `oc2rnet.dll` est natif Windows ; sur un serveur Linux le **réseau** OC2R peut manquer (`ANALYSE_ET_PROPOSITIONS.md`) ; le périphérique des terminaux n'en dépend pas (bus de périphériques local).

- [ ] **Step 0 : vérifier** par `javap -c -p` la sérialisation des retours (`Callbacks$ObjectRPCMethod`), voir « API vérifiées » ; ajuster les types de retour si besoin.
- [ ] **Step 1 : GameTests qui échouent** (sur `TerminalApi`, sans OC2R) : `apiRefuseSiOrdinateurNonAutorise`, `apiBorneLesQuantites` (`count` 0 et 5000 refusés), `apiBuyPaieAvecLeCompteDuProprietaire` (solde du propriétaire débité, pas celui d'un autre), `apiSellSurTerminalDeCommandeRefuse`, `apiCatalogueMasqueLesArticlesReserves`, `modeOrdinateurNeDeclencheQueParBuy`.
- [ ] **Step 2 : `runGameTestServer`** → échec ; **Step 3 : implémenter** ; **Step 4 : relancer** → verts ; `./gradlew build` (`IsolationTest` : `li/cil/oc2/` seulement dans `compat/oc2r/`) ; puis `./gradlew runServer -PwithOc2r` et `./gradlew runServer -PsansOptionnels` démarrent sans erreur du mod.
- [ ] **Step 5 : commit** — `git commit -m "Terminaux : API commune et périphérique OC2R optionnel"`.

---

### Task 8 : Vérification en jeu (§18 n° 17-19, 36)

- [ ] **Step 1 : verrou** selon `docs/LANCER.md` (ligne `SKYZER_BEYOND — vérification M5 — <heure> — fin estimée <heure+90 min>`, rappel programmé, file prévenue).
- [ ] **Step 2 : `runServer` + `runClient`** (AE2 présent en dev) ; `run-server/serverconfig/skyzer_beyond-server.toml` : `marketHourTicks = 1200` **pour l'essai seulement** (remis à 72000 après).
- [ ] **Step 3 : critères** :
  - **17** : terminal d'achat auto, redstone (levier puis bouton) → objets déposés dans une **interface AE2** reliée à un réseau (visibles dans le terminal ME) ; vider la FE → rien ne part, statut « énergie insuffisante ». Le coffre **Sophisticated Storage** n'est pas dans le lancement de dev : copier `build/libs/skyzer_beyond-<ver>.jar` (et Erinium) dans une **copie** de l'instance du pack (`docs/LANCER.md`), refaire l'essai avec `sophisticatedstorage:chest` à côté du terminal (captures).
  - **18** : terminal d'expédition auto, seuil total 256 : 255 → rien, 256 → départ, pas de second Messager avant le retour (captures du statut).
  - **19** : vendre 1 000 fer au Comptoir : le prix de rachat affiché baisse (▼), puis remonte (▲) au fil des « heures » de 1 200 ticks ; `/skz market minecraft:iron_ingot` montre l'historique (copie console).
  - **36** : `runServer`, `runServer -PwithOc2r`, `runServer -PsansOptionnels` : `Done (…)!` sans erreur du mod ; avec OC2R, un ordinateur relié au terminal appelle `getBalance()` puis `buy("minecraft:iron_ingot", 4)` (syntaxe du manuel en jeu d'OC2R) quand « autoriser l'ordinateur » est coché, et reçoit un refus sinon.
- [ ] **Step 4 : remettre** `marketHourTicks = 72000`, **libérer le verrou**, prévenir la file.

---

### Task 9 : Mesures de performance (§17)

- [ ] **Step 1 :** `gametest/AutoPerfGameTests.java` : 100 terminaux automatiques chargés (moitié achat, moitié expédition, coffres voisins remplis) ; 400 ticks ; temps cumulé des pas mesuré par `System.nanoTime()` dans les BE ; log `auto.step : 100 terminaux, moyenne X µs/tick`. Même test pour `LivingMarket.snapshotPass` avec 1 000 articles.
- [ ] **Step 2 :** en jeu, `/forge tps` avant et pendant 20 terminaux auto actifs ; consigner les valeurs **mesurées** dans `tasks/todo.md`.
- [ ] **Step 3 : commit** — `git commit -m "Terminaux automatiques et marché : mesures du coût par tick"`.

---

### Task 10 : Suivi, leçons, base de connaissances, commit final

- [ ] **Step 1 :** `tasks/todo.md` (M5 coché, mesures, note `oc2rnet.dll`) ; `tasks/lessons.md` si piège ; `D:\BDC` : forme générale réutilisable (ex. « un `BlockDeviceProvider` d'OC2R 2.2.13 s'enregistre par `Registries.BLOCK_DEVICE_PROVIDER` », recettes conditionnelles Mekanism/Create) après lecture de `Accueil.md`/`Conventions.md`, recherche de doublon, `python D:\BDC\outils\verifier.py`.
- [ ] **Step 2 :** `git status` + `git diff` relus, commit des seuls fichiers de M5 (`git commit -m "M5 : automatisation des terminaux, améliorations, OC2R et marché vivant vérifiés en jeu"`) ; puis `git push origin master`.

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Terminal de commande auto : liste d'articles + quantités, achat à chaque déclenchement, dépôt dans le stockage collé ou le câble §7.5 | 4, 6 |
| Terminal d'expédition auto : tire d'un stockage collé ; envoi dès que possible, ou quand un objet / le total atteint X §7.5 | 5, 6 |
| Déclenchement : redstone front montant ou niveau, seuil de stockage, ordinateur OC2R §7.5 | 4, 7 |
| Terminal sans Messager disponible : la commande est mise en file (§7.3), aussi pour les terminaux automatiques — file bornée `maxQueuePerTerminal`, consommée au retour | Décision 3, 4 (`fileBornee`, `frontMontantPendantUnVolAchatAuRetour`, `fileBorneeAuMax`) |
| Stockages par `IItemHandler` du voisin (coffres, Sophisticated Storage, interface AE2, tiroirs, câbles) §7.5 | 4, 5, 8 |
| FE : capacité et coût par trajet configurables ; manuelles sans FE §7.5 | 4, 5 |
| Prix de vente fixé à l'arrivée au Comptoir, crédit à ce moment §7.5 | M4 Task 8 (repris par 5) |
| Paiement sur le compte du propriétaire ; solde insuffisant = statut, rien ne part §7.5 | 4, 7 |
| Un seul Messager par emplacement sauf Essaim §7.5 | 3, 5 |
| Protection propriétaire + staff des terminaux §7.5, §9.6 | 4, 5, 6 |
| Améliorations Vitesse I-III, Soute I-III, Essaim (max configurable), Saut dimensionnel, insérées dans le terminal §7.3 | 3 |
| Recettes Create puis Mekanism [proposé] §7.3 | 6 |
| Améliorations ultimes en Fusionite (point d'extension) §14 ter | 3 (`MessengerUpgrades.register(Supplier<? extends Item>, UpgradeEffect)`, test `ultimesDeM15`), réalisées par M15 Tâche 15 |
| Périphérique OC2R : `getCatalog`, `getBalance`, `buy`, `sell`, `getDroneStatus`, `getQueue` §7.6 | 7 |
| OC2R optionnel, chargé seulement s'il est présent §7.6, §2.1 | 7 |
| Note `oc2rnet.dll` (serveur Linux) §7.6 | 7, 10 |
| Seuls les prix de rachat bougent §8 | 1, 2 |
| Multiplicateur par article, baisse avec le volume du serveur sur fenêtre glissante, remonte lentement §8 | 1, 2 |
| Plancher configurable, défaut 30 % §8 | 1 |
| Paramètres par article ou globaux : volume de référence, récupération, plancher, désactivation §8 | 1, 2 |
| Tendance ▲▼= dans le catalogue §8, §7.1 | 1, 2 |
| `/skz market <objet>` : historique pour le staff §8 | 2 |
| Empêcher une ferme automatique de créer de l'argent sans limite §8 | 1 (`fractionnerNeRapportePasPlus`), 2 |
| Simulation des terminaux auto pas à chaque tick ; coût indépendant des chunks §17 | 4, 5, 9 |
| Tests JUnit du marché vivant §18 | 1 |
| Critère 17 | 4, 8 |
| Critère 18 | 5, 8 |
| Critère 19 | 1, 2, 8 |
| Critère 36 (avec et sans optionnels) | 7, 8 |
| Mesures §17 | 9 |
| §16 différences plutôt qu'état complet (écrans des terminaux automatiques) | Global Constraints, 6 (`etatEnPatchSeulementAuChangement`) |
| Clés des pages couvertes par les préfixes déclarés (contrat i18n M0b) | Global Constraints, 6 |
| Commit puis `git push origin master` après chaque tâche vérifiée (dépôt public) | Global Constraints, 10 |
