# M9 — Codex des Skyzer et récompense de connexion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Livrer §12 en entier : fragments du Codex placés dans les coffres de structures par un loot modifier global configurable (compatible Lootr), collections et leurs quatre récompenses (pages de lore, titre/cosmétique, plan, Éclats/XP), mémoire des fragments lus, une collection de démonstration, la Boussole de résonance (objet du Codex, recherche d'arène branchée par M15), le type de récompense `codex_fragment`, et la récompense de connexion (série, cycle, jour manqué, `daily_rewards.json`, onglet du livre, rappel, `/daily`, Autel des récompenses animé).

**Architecture:** Paquet `fr.eriniumgroup.skyzer.codex` (collections, fragments, loot modifier, `SavedData` du Codex, écran `codex`) et sous-paquet `codex.daily` (logique pure de série, `SavedData`, `/daily`, écran `daily`, bloc `autel_recompenses` GeckoLib). Client dans `client.codex`. Toute décision côté serveur ; pages MCEF via M0b ; onglets via `BookTabs` (M7).

**Tech Stack:** Forge 47.4.20 (MC 1.20.1, officiel), Java 17, Global Loot Modifiers Forge, GeckoLib 4.8.6, DFU `Codec`, `SavedData`, `java.time`, JUnit 5 + GameTests ; Lootr 0.7.35 en exécution de développement seulement (compatibilité, aucune compilation contre lui).

**Spec:** `CAHIER_DES_CHARGES.md` §12 (12.1, 12.2), §14 ter (Boussole de résonance), §14 quater (Autel des récompenses), §15, §16, §17, §18 n° 29-30 ; contrat `docs/ARCHITECTURE.md` §3.2, §3.11, §3.12, §3.13, §3.17 (`codex.CodexItems.fragment(String collection, int index)`).

**Dépendances :** M0a (config, registres dont `LOOT_MODIFIERS`, réseau, persistance, `Perms`, `ProtectedBlock`/`OwnedBlockEntity`), M0b (écrans MCEF, icônes), M2 (`Reward`, `RewardTypes.register`, `RewardGranter.grant`, types `item`, `eclats`, `xp`), M7 (`BookTabs`, `client.toast.SkyzerToast`, `LocalizedText`), M8 (types de récompense `title` et `cosmetic`, fichier `titles/titles.json`). Consommateurs futurs : M13 (coffres des Ruines `skyzer_beyond:chests/**`), M15 (`ResonanceCompass.setLocator`), M12bis (repère `autel_recompenses` du spawn).

**Critères §18 :** 29, 30 (et 58 pour « l'Autel donne la récompense du jour une seule fois »).

## Global Constraints

- Fragments ajoutés aux coffres de structures par **loot modifier global** (liste de tables / de structures et probabilités configurables), **compatible Lootr**, chaque joueur a ses propres coffres (§12.1, §2.1).
- Chaque collection complétée donne **les quatre** : pages de **lore** dans le livre, **titre / cosmétique**, **plan** (amélioration de Messager ou objet unique), **Éclats / XP** [décidé] (§12.1).
- Lore des pages à partir de `docs/LORE_ET_DA.md` ; **1 collection de démonstration** ; le reste = chantier de contenu (§12.1).
- Les fragments déjà lus restent dans le Codex même si l'objet est perdu (§12.1).
- Connexion : série de jours consécutifs, récompenses configurables par jour, cycle de 7 ou 28 jours [proposé], jour manqué : retour au début **ou** recul d'un palier (config), réclamation dans le livre (onglet) avec rappel à la connexion (§12.2) ; `/daily` reste disponible et l'**Autel des récompenses** du spawn affiche série, récompense du jour et des suivantes, avec animation (§14 quater).
- Données versionnées : `config/skyzer_beyond/codex/`, `config/skyzer_beyond/daily_rewards.json` (§15) ; équilibrage = fichiers d'exemple, à remplir par Killian (§0.2 bis).
- Fragments, livre, Autel : visuels Blockbench à la DA, **validés par Killian** avant intégration (§0.2 bis).
- Tout texte visible par clé `en_us` + `fr_fr` ; écrans MCEF ; toasts natifs ; JSON invalide signalé sans écrasement ; serveur autoritaire (§14 bis, §15, §16).
- Interrupteurs `codex.enabled` et `codex.daily.enabled` (§15) : à `false`, le sous-système concerné est inerte sans rien effacer (effet exact : tâche 2).
- Lancement de Minecraft uniquement par le verrou de `docs/LANCER.md`.
- **Git** : dépôt public `origin` (`https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : chaque étape « Commit » est suivie de `git push origin master` (commit puis push après chaque tâche vérifiée).
- **Contrat M0a/M0b à jour (2026-12-09)** : sous-commandes ajoutées à `core.command.SkzRoot.literal()` dans notre propre `RegisterCommandsEvent` (jamais de racine `skz` à nous), nœuds `skyzer_beyond.command.skz.<sous>` par `Perms.command("skz.<sous>", défaut)` ; fichiers d'exemple sous `src/main/resources/defaults/skyzer_beyond/<chemin>` **et** une ligne par fichier dans `defaults/skyzer_beyond/index.txt` (`DataDir.installDefaults()`, jamais d'écrasement, un fichier supprimé est recopié au démarrage suivant) ; écrans déclarés par `WebScreens.declare(String id, String... i18nPrefixes)` dans `CodexSetup` avec les préfixes de clés que leur page reçoit (`codex` : `skyzer_beyond.codex.ui.`, `skyzer_beyond.book.tab.` ; `daily` : `skyzer_beyond.daily.ui.`, `skyzer_beyond.book.tab.` — tous deux écrans d'onglet du livre ; `WebResourcesTest` de M0b vérifie la couverture) ; état complet à l'ouverture, différences ensuite par `WebNet.patch(ServerPlayer, String, JsonObject)` (RFC 7386) ; actions acceptées seulement pour l'écran ouvert par ce joueur (`WebSessions.current(p)`, `WebSessions.pos(p)`) ; objets et textes des états par `WebJson.item` / `WebJson.text` ; `SaveOnStop` ne force pas l'écriture : `CodexData` et `DailyData` restent cohérentes à tout instant ; « connexion » = `sceau.SceauAuthenticatedEvent` (M1 : `getPlayer()`, `isNewAccount()`, `viaSession()`), jamais `PlayerLoggedInEvent`.

## Review Focus

1. **Coffre ouvert sans joueur** (entonnoir, wagonnet, Lootr qui remplit sans `THIS_ENTITY`) : un fragment tombe quand même, choisi au hasard, sans plantage. Test : `fragmentWithoutPlayerContext` (tâche 4).
2. **Fragment forgé** (`/give` avec collection inconnue ou index hors bornes) : lecture refusée avec un message, rien n'est inscrit. Test : `forgedFragmentIsRefused` (tâche 3).
3. **Horloge reculée ou réclamation à la frontière de 6 h** : jamais deux réclamations pour le même jour. Tests : `clockBackIsRefused` (tâche 7), `claimTwiceSameDayRefused` (tâche 8).
4. **Inventaire plein à la réclamation** (Autel, `/daily`, collection) : les objets partent au Relais postal, rien n'est perdu. Test : `fullInventoryGoesToMail` (tâche 8).
5. **Collection modifiée après coup** (fragment ajouté) : une récompense déjà donnée ne se redonne pas ; le joueur voit la collection incomplète. Test : `collectionRewardNeverTwice` (tâche 3).
6. **Collection d'un autre plan mal formée** (M14, M15 déposent leurs fichiers au format ci-dessous) : refusée au chargement avec la raison, sans plantage ni écrasement ; ses fragments déjà en jeu restent des objets inertes (`UNKNOWN`). Test : `quatreFamillesExigees` (tâche 2).

## Écarts au contrat (ARCHITECTURE.md) — à signaler

- **Boussole de résonance (contrat pour M15)** : **M9 possède l'objet** `skyzer_beyond:resonance_compass` (`codex.ResonanceCompassItem`, NBT `Target` {`dimension`, `pos`} et `Filter`, `static @Nullable GlobalPos target(ItemStack)`, aiguille client, refroidissement) ; **M15 implémente la recherche d'arène** par `codex.ResonanceLocator` et l'installe par `codex.ResonanceCompass.setLocator(ResonanceLocator)` (tâche 6). M15 (tâche 7) ne fournit que le localisateur `world.guardian.compass.GuardianResonanceLocator` (recherche `findNearestMapStructure`, filtres `all`, `seve`, `engrenage`, `etoiles`) ; il ne crée ni objet ni texture de boussole. Sans localisateur, la boussole répond « aucune résonance ».
- **`CodexItems.fragment(String collection, int index)`** (contrat §3.17) : renvoie une `ItemStack` ; **index à partir de 0** (0 ≤ index < nombre de fragments), comme l'utilise déjà M15 (`rupture` : seve 0, engrenage 1, etoiles 2) ; M14 (`echos_errants`) doit suivre.
- **Collections d'autres plans** : `rupture` et `resonance` (M15), `reliques_seve_lens`, `reliques_breath_pearl`, `reliques_wanderer_ring` (M15), `echos_errants` (M14), `cite_figee` (M17) — toutes au format fixé plus bas, **avec les quatre familles de récompense** (sinon refusées) : M14, M15 et M17 fournissent les quatre familles (pages de lore, titre ou cosmétique, plan — la relique ou la boussole **en plan**, champ `plan` —, Éclats/XP). La collection de démonstration de M9 s'appelle donc `archives_skyzer` (l'id `rupture` appartient à M15).
- **Titre de démonstration** : M9 ajoute l'entrée `archiviste_skyzer` au fichier d'exemple `defaults/skyzer_beyond/titles/titles.json` créé par M8.
- **Locale côté client pour les textes de données en ligne** : `codex.CodexText.setClientLocale(Supplier<String>)` posé par `client.codex` (les noms et infobulles des objets sont calculés dans du code commun ; aucune classe client n'y est nommée). Les textes de la démonstration passent par des **clés de langue** et n'en dépendent pas.
- **Défauts** : par `DataDir.installDefaults()` (M0a) : `defaults/skyzer_beyond/codex/archives_skyzer.json`, `defaults/skyzer_beyond/codex_loot.json`, `defaults/skyzer_beyond/daily_rewards.json`, trois lignes dans `defaults/skyzer_beyond/index.txt`.
- **Blocs staff** : `autel_recompenses` surcharge `ProtectedBlock.staffOnly()` → `true` (démontage, M0a E9) ; la pose est réservée au staff par le même point d'extension (`ProtectedBlock.getStateForPlacement` de M0a, `staffOnly()` et non staff → refus).
- **Build** : ajout de Lootr à l'exécution de développement (`lootr_file=361276:7263076` dans `gradle.properties`, `runtimeOnly` dans le bloc non `-PsansOptionnels` de `build.gradle`) — identifiants lus dans `minecraftinstance.json` du pack le 2026-12-09 (`lootr-forge-1.20-0.7.35.94.jar`).

## Format d'une collection du Codex (contrat pour M14, M15 et le contenu de Killian)

- **Chemin** : `config/skyzer_beyond/codex/<id>.json` (un fichier par collection, à plat ; `<id>` = `[a-z0-9_]{1,48}` et égal au champ `id`). Fichier d'exemple livré par un plan : `src/main/resources/defaults/skyzer_beyond/codex/<id>.json` + la ligne `codex/<id>.json` dans `defaults/skyzer_beyond/index.txt`. Rechargé par `/skz codex reload`.
- **Placement dans les coffres** : `config/skyzer_beyond/codex_loot.json` (hors du dossier `codex/`, voir tâche 4) ; un plan qui veut distribuer sa collection dans ses coffres ajoute une règle à son fichier d'exemple ou le documente pour Killian (M13, M15, M17 : voir tâche 4).
- **Textes** : `LocalizedText` de M7 (chaîne = clé de traduction ; ou `{"fr_fr": "…", "en_us": "…"}` ; ou `{"key": "…"}`).
- **Champs** (inconnus = erreur ; tous obligatoires sauf mention) :

```json
{
  "id": "archives_skyzer",
  "title": "skyzer_beyond.codex.archives_skyzer.title",
  "theme": "etoiles",
  "fragments": [
    { "title": "skyzer_beyond.codex.archives_skyzer.f0.title", "text": "skyzer_beyond.codex.archives_skyzer.f0.text" }
  ],
  "rewards": {
    "lore_pages": [ { "title": "…", "text": "…" } ],
    "title": "archiviste_skyzer",
    "cosmetic": "frame_etoiles",
    "plan": { "item": "skyzer_beyond:messenger_speed_upgrade_1", "count": 1, "nbt": "{}" },
    "eclats": 5000,
    "xp": 100,
    "extra": [ { "type": "item", "item": "minecraft:diamond", "count": 1 } ]
  }
}
```
  - `theme` : `seve` | `engrenage` | `etoiles` | `neutre` (texture du fragment) ; `fragments` : 1..64 entrées, index = position **à partir de 0** ; `title` et `text` d'un fragment ≤ 96 et ≤ 2000 caractères une fois résolus.
  - `rewards` — **les quatre familles sont exigées** (§12.1 [décidé]) : `lore_pages` (1..16) ; au moins un de `title` (id de `titles/titles.json`) / `cosmetic` (id de `cosmetics/cosmetics.json`) ; `plan` (`item` id enregistré, `count` 1..64 facultatif défaut 1, `nbt` SNBT facultatif) ; `eclats` (centimes, ≥ 0) et `xp` (points, ≥ 0) dont au moins un > 0. `extra` (facultatif) : liste de `Reward` de M2.

## Décisions prises par ce plan

| Sujet | Décision | Raison |
|---|---|---|
| Cycle de connexion (§12.2 [proposé] 7 ou 28) | **28 jours** par défaut, avec un palier tous les 7 jours (jours 7, 14, 21, 28 plus généreux) ; la longueur du cycle = nombre d'entrées de `days` (1..56), donc 7 jours se règle sans code | Objectif mensuel + jalons hebdomadaires ; reste configurable |
| Jour manqué | `miss_policy` : `reset` (retour au jour 1) ou `step_back` (retour au **début du palier précédent**, palier = `tier_length` jours, défaut 7) ; défaut `step_back` | « recul d'un palier » sans être punitif |
| Frontière de jour | `reset_time` `06:00`, fuseau du serveur (surcharge `timezone`), comme les Contrats | Cohérence pour le joueur |
| Lecture d'un fragment | clic droit : inscrit le fragment au Codex du joueur et ouvre la page ; l'objet **n'est pas consommé** (`consume_on_read`, défaut `false`) | « restent dans le Codex même si l'objet est perdu » implique que l'objet survit à la lecture ; il peut s'échanger |
| Choix du fragment tiré | collection tirée par poids ; index tiré parmi les fragments **non lus** du joueur qui ouvre (Lootr : chaque joueur a son coffre) ; tous lus ou pas de joueur → index au hasard | Progression sans doublons inutiles |
| « Plan » | objet `codex_plan` portant `Result` (pile) ; clic droit = le plan se consomme et donne `Result` (par `RewardGranter`, Relais postal si plein) ; démonstration : `skyzer_beyond:messenger_speed_upgrade_1` (M5) | Plan échangeable, déchiffré par le joueur ; « amélioration de Messager ou objet unique » |
| Boussole de résonance | objet du Codex possédé par M9 ; donnée en **plan** par la collection `resonance` de M15 ; aiguille par `CompassItemPropertyFunction` sur la cible gardée en NBT ; recherche fournie par M15 (`ResonanceLocator`) | Objet du Codex (§14 ter) ; une seule classe pour un id |
| Autel | GeckoLib (`GeoBlockEntity`), animations `idle`, `ready` (récompense disponible pour **le joueur local**), `claim` ; particules serveur à la réclamation | « avec animation » ; l'état « prêt » est personnel, donc rendu client |
| Rappel à la connexion | message en chat avec lien cliquable `[Réclamer]` (`/daily`) + toast `DAILY` | §12.2 « rappel à la connexion » |

---

## Arborescence des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/codex/
  CodexSetup.java  CodexConfig.java  CodexContent.java  CodexNetwork.java  CodexCommands.java
  CodexText.java  CodexItems.java  CodexCollection.java  CodexFragmentDef.java  CodexCollections.java
  CodexData.java  CodexService.java  CodexFragmentItem.java  CodexPlanItem.java
  loot/ CodexLootRule.java  CodexLootConfig.java  CodexLootModifier.java  LootGlob.java  FragmentPicker.java
  reward/ CodexFragmentReward.java
  ResonanceLocator.java  ResonanceCompass.java  ResonanceCompassItem.java
  web/ CodexScreen.java
  daily/ DailyConfig.java  DailyRewards.java  StreakState.java  DailyStreak.java  DailyPeriod.java
         DailyData.java  DailyService.java  DailyCommands.java  DailyScreen.java  DailyLoginEvents.java
         AutelRecompensesBlock.java  AutelRecompensesBlockEntity.java
src/main/java/fr/eriniumgroup/skyzer/client/codex/ CodexClientSetup.java  DailyClientState.java
  AutelRenderer.java  AutelModel.java
src/main/java/fr/eriniumgroup/skyzer/gametest/codex/ CodexGameTests.java  DailyGameTests.java
src/main/resources/
  defaults/skyzer_beyond/{codex/archives_skyzer.json, codex_loot.json, daily_rewards.json}  (+ 3 lignes dans defaults/skyzer_beyond/index.txt)
  data/skyzer_beyond/loot_modifiers/codex_fragments.json  data/forge/loot_modifiers/global_loot_modifiers.json
  data/skyzer_beyond/loot_tables/blocks/autel_recompenses.json
  assets/skyzer_beyond/html/codex/{index.html,codex.css,codex.js}  html/daily/{index.html,daily.css,daily.js}
  assets/skyzer_beyond/textures/item/{codex_fragment_seve,codex_fragment_engrenage,codex_fragment_etoiles,
    codex_fragment_neutre,codex_plan}.png, textures/item/resonance_compass_00..31.png
  assets/skyzer_beyond/models/item/{codex_fragment*,codex_plan,resonance_compass*}.json
  assets/skyzer_beyond/geo/autel_recompenses.geo.json  animations/autel_recompenses.animation.json
  assets/skyzer_beyond/textures/block/autel_recompenses.png  blockstates/autel_recompenses.json
src/test/java/fr/eriniumgroup/skyzer/codex/ CodexCollectionCodecTest, LootGlobTest, CodexLootRuleTest,
  FragmentPickerTest, DailyStreakTest, DailyPeriodTest, DailyRewardsCodecTest
```

---

### Task 1: Visuels du Codex et de l'Autel (validation bloquante)

**Files:**
- Create (après validation) : textures et modèles listés dans l'arborescence.

- [ ] **Step 1: Produire avec Blockbench** (skills `blockbench-mcp`, `blockbench-texturing`, `blockbench-modeling`, `blockbench-animation`, `blockbench-minecraft-java`) à la DA (`LORE_ET_DA.md`) :
  - 4 textures 16×16 de fragment (éclat de tablette de pierre gravée, lueur de la couleur : Sève `#34d399`, Engrenage `#fbbf24`, Étoiles `#a855f7`, neutre `#8b949e`) ;
  - `codex_plan` 16×16 (rouleau bleuté aux filets dorés `#c9850a`, hexagone) ;
  - `resonance_compass` : fond + aiguille, puis 32 images `resonance_compass_00..31` (aiguille tournée de 360/32° par image, comme la boussole vanilla ; l'assemblage des 32 images peut se faire par un petit script dans le dossier de travail de la session, non versionné) ;
  - `autel_recompenses` (GeckoLib, Blockbench « GeckoLib Animated Model ») : socle de pierre skyzéenne à colonnes, cristal de Sève flottant au-dessus ; animations `idle` (cristal qui tourne lentement et flotte, boucle), `ready` (cristal plus lumineux, pulsation, boucle), `claim` (éclat et rotation rapide, une fois, ~1,5 s).
  - Si le serveur MCP Blockbench ne répond pas : le dire à Killian et attendre.
- [ ] **Step 2: Fournir les aperçus à Killian** (PNG ×16 des objets, captures de l'Autel et vidéo ou suite d'images de ses 3 animations) — **ÉTAPE BLOQUANTE : rien n'est intégré sans sa validation écrite** ; retouches → étape 1. Les tâches 2-12 avancent avec des textures provisoires (`minecraft:item/paper`, `minecraft:item/map`, `minecraft:item/compass_00..31`, modèle d'autel = cube).
- [ ] **Step 3: Intégrer** les fichiers validés (modèles d'objet avec `overrides` : fragment par prédicat `skyzer_beyond:theme` 0/0.25/0.5/0.75, boussole par `angle`).
- [ ] **Step 4: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `git commit -m "Codex : visuels validés des fragments, du plan, de la boussole et de l'Autel"`

---

### Task 2: Collections et configuration du Codex

**Files:**
- Create: `codex/{CodexConfig,CodexText,CodexFragmentDef,CodexCollection,CodexCollections}.java`, `src/main/resources/defaults/skyzer_beyond/codex/archives_skyzer.json`
- Modify: `lang/en_us.json`, `lang/fr_fr.json`, `src/main/resources/defaults/skyzer_beyond/titles/titles.json` (ajout `archiviste_skyzer`), `src/main/resources/defaults/skyzer_beyond/index.txt` (ligne `codex/archives_skyzer.json`)
- Test: `src/test/java/fr/eriniumgroup/skyzer/codex/CodexCollectionCodecTest.java` ; GameTests `disabledCodexIsInert`, `disabledDailyIsInert` (`gametest/codex/CodexGameTests.java`, `DailyGameTests.java`)

**Interfaces:**
- Consumes: `LocalizedText` (M7), codec `Reward` (M2), `DataDir.of("codex")`, `JsonFiles`.
- Produces:
  - `CodexConfig` (section `codex` du toml serveur) : `enabled` true ; `consume_on_read` false ; `compass_cooldown_ticks` 100 ; sous-section `daily` : `enabled` true, `reset_time` `"06:00"`, `timezone` `""`, `reminder_on_login` true ; `static boolean enabled()`, `static boolean dailyEnabled()` lus à chaque appel.
  - **Effet de `codex.enabled = false`** (aucune donnée effacée : `CodexData` intacte) : `CodexLootModifier` n'ajoute **aucun** fragment (sortie avant toute règle) ; clic droit d'un fragment → message `skyzer_beyond.codex.disabled` (« Le Codex est désactivé sur ce serveur. » / « The Codex is disabled on this server. »), rien inscrit, objet conservé ; clic droit d'un plan → même message, plan conservé ; récompense `codex_fragment` → rien donné, avertissement au log (la récompense qui la contient donne le reste) ; onglet `codex` : l'ouvreur répond le même message ; actions `codex` refusées ; `/skz codex give|reset` répondent le même message (`reload` reste permis). La **Boussole de résonance n'est pas concernée** (recherche d'arène de M15, régie par la config de M15).
  - **Effet de `codex.daily.enabled = false`** (aucune donnée effacée : `DailyData` intacte ; à la réactivation, la série suit la règle normale `miss_policy` — les jours désactivés comptent comme manqués, choix simple documenté pour le staff dans `tasks/todo.md`) : `/daily` et `/daily claim` répondent `skyzer_beyond.daily.disabled` (« Les récompenses de connexion sont désactivées. » / « Login rewards are disabled. ») ; `DailyService.claim` rend `DISABLED` ; aucun rappel ni toast à la connexion ; **Autel inerte** : clic droit → même message, aucun écran, animation `idle` seulement (`DailyStatusPacket(false, …)`) ; onglet `daily` refusé.
  - `enum CodexTheme { SEVE, ENGRENAGE, ETOILES, NEUTRE }` (prédicat de modèle 0 / 0.25 / 0.5 / 0.75).
  - `record CodexFragmentDef(LocalizedText title, LocalizedText text)`.
  - `record CodexCollection(String id, LocalizedText title, CodexTheme theme, List<CodexFragmentDef> fragments, List<CodexFragmentDef> lorePages, Optional<String> titleReward, Optional<String> cosmeticReward, ItemStack planResult, long eclats, int xp, List<Reward> extraRewards)` — format exact : section « Format d'une collection du Codex » ; refus au chargement si une des quatre familles manque, si `id` ≠ nom du fichier, ou si `plan.item` n'est pas enregistré.
  - `CodexCollections` : `static Map<String, CodexCollection> all()`, `static Optional<CodexCollection> get(String id)`, `LoadReport reload()` (lecture de `config/skyzer_beyond/codex/*.json`, un fichier par collection, erreurs au log avec chemin et raison, fichiers jamais réécrits).
  - `CodexText` : `static void setClientLocale(Supplier<String>)` ; `static Component of(LocalizedText t)` (clé → `Component.translatable` ; texte en ligne → langue fournie, défaut `en_us`).
  - Collection de démonstration `archives_skyzer` (thème `etoiles`), **textes en clés de langue** (fragments `f0`…`f4`, index 0 à 4) :
    | Clé (`skyzer_beyond.codex.archives_skyzer.…`) | fr_fr | en_us |
    |---|---|---|
    | `title` | Les Archives des Skyzer | The Skyzer Archives |
    | `f0.title` / `f0.text` | Les deux forces / Avant nous, les Skyzer unirent la Sève, magie vivante des fleurs et du mana, et l'Engrenage, la vapeur puis l'atome. Tout les opposait ; ils en firent une seule main. | The Two Forces / Before us, the Skyzer joined the Sap, the living magic of flowers and mana, and the Gear, steam and then the atom. Everything set them apart; they made of them a single hand. |
    | `f1.*` | La Fusion / De cette union naquit la Fusion. Elle leur ouvrit les Étoiles : des cités s'élevèrent sur la Lune, sur Mars, et plus loin encore. | The Fusion / From that union the Fusion was born. It opened the Stars to them: cities rose on the Moon, on Mars, and further still. |
    | `f2.*` | Le Réseau / Les Comptoirs ne dormaient jamais. Les Messagers volaient de l'un à l'autre, petits automates portant l'Éclat d'une cité à l'autre. | The Network / The Counters never slept. Messengers flew from one to the next, small automatons carrying the Shard from city to city. |
    | `f3.*` | La nuit de la Rupture / Le cœur de la Fusion se brisa. En une nuit, les cités s'éteignirent et les Skyzer disparurent. Nul ne sait ni comment ni pourquoi. | The Night of the Rupture / The heart of the Fusion shattered. In a single night the cities went dark and the Skyzer vanished. No one knows how, or why. |
    | `f4.*` | La Cité Figée / Regarde le ciel : la planète annelée est leur dernière cité, figée dans l'instant de la Rupture. Quelque chose y attend encore. | The Frozen City / Look at the sky: the ringed planet is their last city, frozen in the instant of the Rupture. Something still waits there. |
    | `lore1.*` | Aux Éveillés / Vous qui lisez ces fragments, vous êtes les Éveillés. Le Sceau vous a reconnus ; la Sève, l'Engrenage et les Étoiles attendent que vous rallumiez ce qui fut. | To the Awakened / You who read these fragments are the Awakened. The Seal has recognised you; the Sap, the Gear and the Stars wait for you to rekindle what once was. |
    Récompenses : `lore_pages` [`lore1`], `title` `archiviste_skyzer` (« Archiviste des Skyzer » / « Archivist of the Skyzer », `#a855f7`, ajouté à `titles.json`), `plan` → `skyzer_beyond:messenger_speed_upgrade_1` ×1 (amélioration de Messager de M5, exécuté avant ce plan), `eclats` 5000 (50,00 ⟡), `xp` 100.

- [ ] **Step 1: Write the failing tests**

```java
@Test void demoValide() { CodexCollection c = decode(resource("/defaults/skyzer_beyond/codex/archives_skyzer.json")); assertEquals(5, c.fragments().size()); assertEquals(5000, c.eclats()); assertEquals(Optional.of("archiviste_skyzer"), c.titleReward()); }
@Test void demoListeeDansIndex() { assertTrue(lines(resource("/defaults/skyzer_beyond/index.txt")).contains("codex/archives_skyzer.json")); }
@Test void quatreFamillesExigees() { assertTrue(decodeError(DEMO.replace("\"lore_pages\"", "\"x_lore\""))); assertTrue(decodeError(withoutPlan(DEMO))); assertTrue(decodeError(withoutTitleAndCosmetic(DEMO))); assertTrue(decodeError(withZeroEclatsAndXp(DEMO))); }
@Test void themeInconnuRefuse() { assertTrue(decodeError(DEMO.replace("\"etoiles\"", "\"lune\""))); }
```
  GameTests (écrits ici, chaque assertion activée quand son point d'entrée existe — tâches 3, 4, 8, 9, 10 ; **verts exigés à la tâche 10**) : `disabledCodexIsInert` — `codex.enabled = false` (remis à `true` en fin de test, même en échec) : table `SIMPLE_DUNGEON` avec la règle de test à `chance` 1.0 → aucun fragment ; lecture de `fragment("archives_skyzer", 0)` → `readOf` vide, objet toujours en main ; `/skz codex give` → résultat 0 ; ouvreur de l'onglet `codex` → `WebSessions.current(p)` vide ; réactivation → la lecture inscrit le fragment. `disabledDailyIsInert` — dernière réclamation la veille, puis `codex.daily.enabled = false` : `claim(p) == DISABLED`, solde inchangé ; clic sur un Autel posé → aucun écran ; `SceauAuthenticatedEvent` → aucun rappel ; réactivation le même jour → `claim == OK` (index suivant), `DailyData` d'avant la désactivation intacte.
- [ ] **Step 2: Run** `./gradlew test --tests '*CodexCollectionCodecTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** (clés `skyzer_beyond.codex.disabled` et `skyzer_beyond.daily.disabled` en fr/en ; le codec de `planResult` passe par `ItemStack.CODEC` : si son décodage exige les registres en JUnit, déplacer l'assertion `planResult` dans le GameTest de la tâche 3 et garder les autres en JUnit).
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Codex : collections, quatre récompenses exigées, collection de démonstration"`

---

### Task 3: Fragments, plan, Codex du joueur et récompenses de collection

**Files:**
- Create: `codex/{CodexContent,CodexItems,CodexFragmentItem,CodexPlanItem,CodexData,CodexService,CodexCommands}.java`, `codex/reward/CodexFragmentReward.java`, `client/codex/CodexClientSetup.java`
- Test: `gametest/codex/CodexGameTests.java`

**Interfaces:**
- Consumes: `ModRegistries.ITEMS`, `SkyzerData.get`, `RewardGranter.grant`, `RewardTypes.register`, types `title`/`cosmetic` (M8) et la classe du type `item` de M2 (lire `economy/reward/` pour construire une récompense objet), `Perms.command`, `ItemProperties.register(Item, ResourceLocation, ItemPropertyFunction)` (client, vérifié par `javap`).
- Produces:
  - Objets : `codex_fragment` (NBT `Collection` : string, `Index` : int ≥ 0), `codex_plan` (NBT `Result` : pile sérialisée), pile max 16 pour les fragments, 1 pour le plan.
  - `CodexItems.fragment(String collection, int index) → ItemStack` (contrat ; index à partir de 0 ; aucune validation à la création : une collection inconnue donne un fragment refusé à la lecture) ; `CodexItems.plan(ItemStack result) → ItemStack`.
  - `CodexFragmentItem` : nom = `Component.translatable("item.skyzer_beyond.codex_fragment.named", CodexText.of(titre de la collection), index, total)` (« Fragment du Codex : %s (%s/%s) » / « Codex Fragment: %s (%s/%s) », affiché `index + 1`) ; infobulle « Lu » / « Non lu » envoyée par le serveur dans l'état du Codex (pas dans le NBT) ; clic droit serveur → `CodexService.read(player, stack)`.
  - `CodexPlanItem` : infobulle « Plan : %s » ; clic droit → la pile se consomme, `RewardGranter.grant(p, [item(Result)], "codex:plan")`.
  - `CodexData extends SavedData` (`skyzer_beyond_codex`) : par joueur `Set<String> read` (`"<collection>#<index>"`, index à partir de 0), `Set<String> rewarded` (collections dont la récompense est donnée).
  - `CodexService.get(server)` : `enum ReadResult { NEW, ALREADY_READ, UNKNOWN }` ; `ReadResult read(ServerPlayer p, ItemStack fragment)` (collection inconnue ou index hors 0..taille-1 → `UNKNOWN`, message `skyzer_beyond.codex.unknown_fragment`) ; nouveau fragment → inscrit (`setDirty` dans le même appel), toast `CODEX`, ouverture de l'écran `codex` sur ce fragment (`WebNet.open(p, "codex", BookTabs.decorate(p, "codex", CodexScreen.state(p, focus)), null)`), puis `checkCollection` ; si `consume_on_read`, retire un exemplaire ;
    `boolean checkCollection(ServerPlayer p, String collection)` : tous les index lus et collection absente de `rewarded` → l'ajoute **puis** `RewardGranter.grant(p, [plan(planResult), eclats, xp, title, cosmetic, …extra], "codex:" + id)` dans le même appel ; jamais deux fois (même si la collection change ensuite) ;
    `Set<String> readOf(UUID)`, `boolean isComplete(UUID, String collection)`.
  - Type de récompense **`codex_fragment`** (`RewardTypes.register`) : `{"collection": id, "index": 0..63?}` (index absent = un fragment **non lu** du joueur au hasard, sinon au hasard) → donne la pile par `RewardGranter`.
  - Commandes staff (`CodexCommands`, `SkzRoot.literal().then(Commands.literal("codex").then(…))`, chaque sous-commande `.requires(Perms.command("skz.codex.<sous>", false))`) : `/skz codex give <joueur> <collection> [index]` (`skyzer_beyond.command.skz.codex.give`), `/skz codex reset <joueur> [collection]` (`…skz.codex.reset`), `/skz codex reload` (`…skz.codex.reload` ; relit collections, `codex_loot.json` et `daily_rewards.json`).
  - Client : `CodexClientSetup` enregistre le prédicat `skyzer_beyond:theme` (thème de la collection lu dans un cache client des thèmes envoyé à la connexion par `CodexNetwork`, défaut neutre) et `CodexText.setClientLocale(() -> Minecraft.getInstance().getLanguageManager().getSelected())`.

- [ ] **Step 1: Write the failing GameTests**
  - `readingRegistersOnceAndKeepsItem` : lire `fragment("archives_skyzer", 2)` → `NEW`, l'objet reste dans la main ; relire → `ALREADY_READ` ; jeter l'objet → `readOf` contient toujours `archives_skyzer#2`.
  - `forgedFragmentIsRefused` : `fragment("inconnue", 0)`, `fragment("archives_skyzer", 5)` et `fragment("archives_skyzer", -1)` → `UNKNOWN`, rien inscrit.
  - `completingCollectionGrantsAllFour` (critère 29, partie récompenses) : lire 0..4 → solde +5 000 centimes, +100 XP, titre `archiviste_skyzer` débloqué (`TitleService`), une pile `codex_plan` dont `Result` = le `plan` de la collection ; `isComplete` vrai.
  - `collectionRewardNeverTwice` : `rewarded` contient `archives_skyzer`, collection rechargée avec 6 fragments puis le fragment 5 lu → aucune récompense de plus.
  - `planGivesResult` : clic droit d'un plan → plan consommé, objet `Result` reçu.
  - `codexFragmentRewardPrefersUnread` : 4 fragments lus, récompense `{"type":"codex_fragment","collection":"archives_skyzer"}` → la pile reçue a `Index` = le seul non lu.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` (verrou) — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Codex : fragments, plans, mémoire des fragments lus, récompenses de collection"`

---

### Task 4: Loot modifier global (tables, structures, probabilités)

**Files:**
- Create: `codex/loot/{LootGlob,CodexLootRule,CodexLootConfig,FragmentPicker,CodexLootModifier}.java`, `defaults/skyzer_beyond/codex_loot.json` (+ ligne dans `defaults/skyzer_beyond/index.txt`), `data/skyzer_beyond/loot_modifiers/codex_fragments.json`, `data/forge/loot_modifiers/global_loot_modifiers.json`
- Test: `LootGlobTest.java`, `CodexLootRuleTest.java`, `FragmentPickerTest.java` ; GameTests `fragmentInChestTable`, `fragmentWithoutPlayerContext`, `noFragmentInBlockLoot`

**Interfaces:**
- Consumes (vérifié par `javap`, Forge 47.4.20) : `LootModifier(LootItemCondition[])`, `LootModifier.codecStart(RecordCodecBuilder.Instance)`, `doApply(ObjectArrayList<ItemStack>, LootContext)`, `IGlobalLootModifier.codec()`, `LootContext.getQueriedLootTableId()`, `getParamOrNull(LootContextParams.ORIGIN)`, `getParamOrNull(LootContextParams.THIS_ENTITY)`, `getLevel()`, `getRandom()`, `StructureManager.getStructureWithPieceAt(BlockPos, ResourceKey<Structure>)` / `(BlockPos, TagKey<Structure>)` ; `ModRegistries.LOOT_MODIFIERS`.
- Produces:
  - `LootGlob.matches(String pattern, ResourceLocation id)` : `ns:chemin` ; `*` = n'importe quels caractères sauf `/`, `**` = n'importe quoi ; namespace `*` accepté.
  - `record CodexLootRule(List<String> tables, List<String> structures, boolean onlyChests, double chance, Map<String, Integer> collections)` ; règle vraie si (table correspond à un motif) **ou** (la position d'origine est dans une pièce d'une structure listée, `#tag` accepté) ; `onlyChests` (défaut `true`) exige `/chests/` dans le chemin de la table ; `chance` 0..1 ; `collections` = poids (au moins une).
  - Fichier : `config/skyzer_beyond/codex_loot.json` = `{"rules": [ … ]}` (hors de `codex/`, réservé aux collections). Par défaut : une règle `tables` [`minecraft:chests/*`, `minecraft:chests/**`, `skyzer_beyond:chests/**`], `chance` 0.08, `collections` {`archives_skyzer`: 1} (M13 ajoute avant elle une règle `skyzer_beyond:chests/ruins/*/complex` à 0.5 ; M15 ajoute `resonance` aux poids ; M17 ajoute une règle `skyzer_beyond:chests/city_ruin` — tous dans ce même fichier d'exemple).
  - `FragmentPicker.pick(Map<String,Integer> weights, Map<String,Integer> sizes, Set<String> readByOpener, RandomGenerator r) → Optional<Map.Entry<String,Integer>>` (collection, index à partir de 0) : collection par poids parmi celles qui existent ; index parmi les non lus de l'ouvreur, sinon uniforme.
  - `CodexLootModifier extends LootModifier` (id `skyzer_beyond:codex_fragments`, conditions vides) : pour la **première** règle qui correspond, tirage `chance` ; succès → ajoute `CodexItems.fragment(...)` ; ouvreur = `THIS_ENTITY` s'il est un `ServerPlayer`.
  - JSON de données : `codex_fragments.json` = `{"type":"skyzer_beyond:codex_fragments","conditions":[]}` ; `global_loot_modifiers.json` = `{"replace":false,"entries":["skyzer_beyond:codex_fragments"]}`.

- [ ] **Step 1: Write the failing tests**

```java
@Test void etoileUnSegment() { assertTrue(LootGlob.matches("minecraft:chests/*", rl("minecraft:chests/simple_dungeon"))); assertFalse(LootGlob.matches("minecraft:chests/*", rl("minecraft:chests/village/village_armorer"))); }
@Test void doubleEtoile() { assertTrue(LootGlob.matches("minecraft:chests/**", rl("minecraft:chests/village/village_armorer"))); }
@Test void blocExcluParOnlyChests() { assertFalse(rule("minecraft:**", true).matchesTable(rl("minecraft:blocks/stone"))); }
@Test void indexNonLuPrefere() { assertEquals(Optional.of(Map.entry("archives_skyzer", 2)), FragmentPicker.pick(Map.of("archives_skyzer",1), Map.of("archives_skyzer",5), Set.of("archives_skyzer#0","archives_skyzer#1","archives_skyzer#3","archives_skyzer#4"), new Random(1))); }
@Test void toutLuUniforme() { assertTrue(FragmentPicker.pick(Map.of("archives_skyzer",1), Map.of("archives_skyzer",5), allRead(), new Random(1)).isPresent()); }
@Test void collectionInconnueIgnoree() { assertTrue(FragmentPicker.pick(Map.of("x",1), Map.of(), Set.of(), new Random(1)).isEmpty()); }
```
  GameTests (règle de test `chance` 1.0 injectée par `CodexLootConfig.setForTest`) :
  - `fragmentInChestTable` : `server.getLootData().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON).getRandomItems(params avec ORIGIN et THIS_ENTITY = joueur)` → contient un `codex_fragment`.
  - `fragmentWithoutPlayerContext` : mêmes paramètres sans `THIS_ENTITY` → contient un fragment, aucune exception.
  - `noFragmentInBlockLoot` : table `minecraft:blocks/stone` → aucun fragment.
- [ ] **Step 2: Run** JUnit (`./gradlew test --tests 'fr.eriniumgroup.skyzer.codex.*'`) puis GameTests — Expected: FAIL.
- [ ] **Step 3: Implement** ; enregistrer le codec dans `ModRegistries.LOOT_MODIFIERS` (`codex_fragments`).
- [ ] **Step 4: Run** — Expected: PASS ; `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Codex : loot modifier global configurable des fragments"`

---

### Task 5: Lootr à l'exécution de développement et vérification de compatibilité

**Files:**
- Modify: `gradle.properties` (`lootr_file=361276:7263076` avec commentaire ASCII `# Lootr 0.7.35 (compat only, dev runtime)`), `build.gradle` (dans `if (!project.hasProperty('sansOptionnels'))` : `runtimeOnly fg.deobf(curse('lootr', lootr_file))`)

- [ ] **Step 1: Modifier** les deux fichiers (`gradle.properties` est lu en ISO-8859-1 : aucun accent, note BDC).
- [ ] **Step 2: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Essai en jeu** (verrou, `runClient`, monde solo neuf, `codex_loot.json` de test : règle `minecraft:chests/**` à `chance` 1.0) : `/place structure minecraft:village_plains ~ ~ ~` (ou une ruine M13 si elle existe), ouvrir un coffre **Lootr** (icône Lootr) → **critère de décision** : un `codex_fragment` y est.
  - **Si oui** : rien à faire, noter la preuve (capture).
  - **Si non** alors qu'un coffre vanilla de la même table en reçoit un (`/setblock` d'un coffre avec `{LootTable:"minecraft:chests/village/village_plains_house"}`, Lootr désactivé pour ce coffre par `/lootr` ou en le posant après génération) : lire par `javap -c` le jar `<instance>\mods\lootr-forge-1.20-0.7.35.94.jar` (noms SRG) pour trouver comment il remplit ses inventaires ; seconde voie planifiée : ajouter `compat.lootr.LootrFragmentHook` qui écoute l'événement de remplissage exposé par Lootr (classe d'API repérée à cette lecture) et appelle `FragmentPicker` + règles (mêmes probabilités), chargé derrière `ModList.get().isLoaded("lootr")`, avec un GameTest équivalent à `fragmentInChestTable` ; noter la décision dans `tasks/lessons.md` et `D:\BDC`.
- [ ] **Step 4: Remettre** `codex_loot.json` d'exemple (0.08) ; `./gradlew build`.
- [ ] **Step 5: Commit** `git commit -m "Codex : Lootr en exécution de développement, compatibilité vérifiée"`

---

### Task 6: Boussole de résonance (objet du Codex, interface de recherche implémentée par M15)

**Files:**
- Create: `codex/{ResonanceLocator,ResonanceCompass,ResonanceCompassItem}.java` ; Modify: `client/codex/CodexClientSetup.java`, `lang/*.json`
- Test: GameTests `compassWithoutLocatorIsSilent`, `compassStoresTarget`, `sneakUseGoesToLocator`

**Interfaces:**
- Consumes: `CompassItemPropertyFunction(CompassItemPropertyFunction.CompassTarget)` et `CompassTarget.getPos(ClientLevel, ItemStack, Entity) → GlobalPos` (client, vérifiés par `javap`), `GlobalPos`, `ItemProperties.register`.
- Produces:
  - Contrat (M15 implémente, M9 appelle) :
    ```java
    public interface ResonanceLocator {
        /** Arène la plus proche pour ce joueur et ce filtre ; appelé sur le thread serveur, au plus une fois par refroidissement. */
        Optional<GlobalPos> locate(ServerPlayer player, ItemStack compass, String filter);
        /** Filtres proposés, dans l'ordre du cycle (M15 : "all", "seve", "engrenage", "etoiles"). */
        default List<String> filters() { return List.of("all"); }
    }
    ```
    `ResonanceCompass.setLocator(ResonanceLocator l)` (appelé par M15 à `FMLCommonSetupEvent`) ; `static Optional<ResonanceLocator> locator()` ; `static void setLocatorForTest(@Nullable ResonanceLocator l)`.
  - `ResonanceCompassItem` (`resonance_compass`, pile 1 ; **seul enregistrement de cet id**) : NBT `Target` {`dimension` : string, `pos` : long `BlockPos.asLong`} et `Filter` (string, défaut premier de `filters()`) ; `static @Nullable GlobalPos target(ItemStack)`.
    - Clic droit serveur, refroidissement `compass_cooldown_ticks` (100) par `ItemCooldowns` : localisateur absent ou résultat vide → message `skyzer_beyond.codex.compass.silent` (« La boussole reste muette : aucune résonance. » / « The compass stays silent: no resonance. ») et `Target` retiré ; sinon `Target` écrit + message `skyzer_beyond.codex.compass.found` (« La boussole vibre : une résonance à environ %s blocs. » / « The compass hums: a resonance about %s blocks away. », distance arrondie à la centaine ; **jamais les coordonnées exactes**).
    - Accroupi + clic droit : `Filter` suivant dans `filters()`, message `skyzer_beyond.codex.compass.filter` (« Résonance recherchée : %s » / « Seeking resonance: %s », libellé `skyzer_beyond.codex.compass.filter.<filtre>` ; M15 ajoute les clés de ses filtres).
  - Client : propriété `angle` = `new CompassItemPropertyFunction((level, stack, entity) -> ResonanceCompassItem.target(stack))` dans `FMLClientSetupEvent.enqueueWork` (cible d'une autre dimension : `CompassItemPropertyFunction` fait tourner l'aiguille au hasard, comme la boussole vanilla).

- [ ] **Step 1: Write the failing GameTests** : `compassWithoutLocatorIsSilent` (aucun localisateur → `Target` absent, message `silent`) ; `compassStoresTarget` (localisateur de test qui rend `(overworld, 100, 64, -200)` → `target(stack)` = cette position ; second clic avant 100 ticks → ignoré) ; `sneakUseGoesToLocator` (localisateur aux filtres `all, seve` : accroupi + clic → `Filter` = `seve`, puis `all`).
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Codex : Boussole de résonance et interface de localisation pour M15"`

---

### Task 7: Récompense de connexion — logique pure

**Files:**
- Create: `codex/daily/{StreakState,DailyStreak,DailyPeriod,DailyRewards,DailyConfig}.java`, `src/main/resources/defaults/skyzer_beyond/daily_rewards.json` (+ ligne `daily_rewards.json` dans `defaults/skyzer_beyond/index.txt`)
- Test: `DailyStreakTest.java`, `DailyPeriodTest.java`, `DailyRewardsCodecTest.java`

**Interfaces:**
- Produces:
  - `record StreakState(long lastClaimDay, int lastIndex)` (`NONE = (-1, -1)`).
  - `enum MissPolicy { RESET, STEP_BACK }` ; `enum ClaimOutcome { OK, ALREADY_CLAIMED, CLOCK_BACK }`.
  - `record ClaimPlan(ClaimOutcome outcome, int index, boolean streakBroken)` ; `static ClaimPlan DailyStreak.plan(StreakState s, long today, int cycle, MissPolicy policy, int tierLength)` :
    - `today == s.lastClaimDay` → `ALREADY_CLAIMED` ; `today < s.lastClaimDay` → `CLOCK_BACK` ;
    - `s == NONE` → index 0 ; `today == lastClaimDay + 1` → `(lastIndex + 1) % cycle` ;
    - sinon (jour manqué, `streakBroken = true`) : `RESET` → 0 ; `STEP_BACK` → `max(0, (lastIndex / tierLength) * tierLength - tierLength)`.
  - `static long DailyPeriod.dayKey(Instant now, ZoneId zone, LocalTime resetTime)` = date locale de la dernière réinitialisation ≤ `now`, en `toEpochDay()` (heure locale inexistante décalée par `ZonedDateTime.of`).
  - `record DailyRewards(MissPolicy missPolicy, int tierLength, List<List<Reward>> days)` — `daily_rewards.json` = `{"miss_policy":"step_back","tier_length":7,"days":[{"rewards":[…]}, …]}` ; `days` 1..56 entrées ; `tier_length` 1..28.
  - `daily_rewards.json` par défaut (exemple, 28 jours) : jour n non multiple de 7 → `eclats` n × 100 centimes ; jours 7, 14, 21, 28 → `eclats` 2 000 × (n/7) et `item` `minecraft:experience_bottle` × (4 × n/7).
  - `DailyConfig` : lit la sous-section `codex.daily` (tâche 2) et le JSON (`DataDir.root()/daily_rewards.json`).

- [ ] **Step 1: Write the failing tests**

```java
@Test void premierJour() { assertEquals(0, plan(NONE, 100).index()); }
@Test void jourSuivant() { assertEquals(5, plan(new StreakState(99, 4), 100).index()); }
@Test void finDeCycleRevientAuDebut() { assertEquals(0, plan(new StreakState(99, 27), 100).index()); }
@Test void dejaReclame() { assertEquals(ClaimOutcome.ALREADY_CLAIMED, plan(new StreakState(100, 3), 100).outcome()); }
@Test void clockBackIsRefused() { assertEquals(ClaimOutcome.CLOCK_BACK, plan(new StreakState(101, 3), 100).outcome()); }
@Test void manqueRetourAuDebut() { assertEquals(0, DailyStreak.plan(new StreakState(97, 20), 100, 28, MissPolicy.RESET, 7).index()); }
@Test void manqueReculDUnPalier() { ClaimPlan p = DailyStreak.plan(new StreakState(97, 16), 100, 28, MissPolicy.STEP_BACK, 7); assertEquals(7, p.index()); assertTrue(p.streakBroken()); }
@Test void reculDepuisLePremierPalier() { assertEquals(0, DailyStreak.plan(new StreakState(97, 3), 100, 28, MissPolicy.STEP_BACK, 7).index()); }
@Test void cycleDeSept() { assertEquals(0, DailyStreak.plan(new StreakState(99, 6), 100, 7, MissPolicy.RESET, 7).index()); }
@Test void frontiereSixHeures() { ZoneId z = ZoneId.of("Europe/Paris"); assertEquals(LocalDate.of(2026,12,8).toEpochDay(), DailyPeriod.dayKey(instant("2026-12-09T05:59"), z, LocalTime.of(6,0))); assertEquals(LocalDate.of(2026,12,9).toEpochDay(), DailyPeriod.dayKey(instant("2026-12-09T06:00"), z, LocalTime.of(6,0))); }
```
  `DailyRewardsCodecTest` : le fichier par défaut se décode avec 28 jours, `STEP_BACK`, `tierLength` 7 (récompenses vides acceptées en JUnit si le codec M2 exige les registres : sinon déplacer ce test en GameTest).
- [ ] **Step 2: Run** `./gradlew test --tests '*DailyStreakTest' --tests '*DailyPeriodTest' --tests '*DailyRewardsCodecTest'` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `git commit -m "Connexion : série, cycle de 28 jours, recul d'un palier (logique pure)"`

---

### Task 8: Récompense de connexion — service, `/daily`, rappel

**Files:**
- Create: `codex/daily/{DailyData,DailyService,DailyCommands,DailyLoginEvents}.java`, `codex/CodexNetwork.java` (paquet `DailyStatusPacket`), `client/codex/DailyClientState.java`
- Test: `gametest/codex/DailyGameTests.java`

**Interfaces:**
- Consumes: `DailyStreak`, `DailyPeriod`, `DailyRewards`, `RewardGranter.grant`, `SkyzerData.get`, `Perms.command`, `SkzRoot.literal()`, `sceau.SceauAuthenticatedEvent` (M1), `SkyzerToast` (M7), `SkyzerNetwork.channel("codex", "1")`, `PacketRegistrar.send(ServerPlayer, Object)`.
- Produces:
  - `DailyData extends SavedData` (`skyzer_beyond_daily`) : par joueur `StreakState`, `int bestStreak`.
  - `DailyService.get(server)` : `boolean claimable(UUID)` ; `enum DailyResult { OK, ALREADY_CLAIMED, CLOCK_BACK, DISABLED }` ; `DailyResult claim(ServerPlayer p)` — calcule `ClaimPlan`, met à jour l'état **puis** `RewardGranter.grant(p, days[index], "daily:" + dayKey)` dans le même appel (inventaire plein → Relais postal par `RewardGranter`) ; envoie `DailyStatusPacket(false, index)` ; `JsonObject view(UUID)` (série en cours, index du jour, récompense du jour, 6 suivantes, palier, politique, prochaine réinitialisation) ; horloge `setClockForTest(Clock)` ; `void setLastClaimDaysAgo(UUID, int daysAgo)` (staff, essais).
  - `DailyStatusPacket(boolean claimable, int nextIndex)` (S→C) → `DailyClientState` (lu par le rendu de l'Autel).
  - `DailyLoginEvents` : à `sceau.SceauAuthenticatedEvent` (M1 ; jamais `PlayerLoggedInEvent` : le joueur n'est entré qu'après le Sceau ; M1 le publie aussi Sceau inactif, `sceauActive() = false`), si `reminder_on_login` et `claimable` → message `skyzer_beyond.daily.reminder` (« Votre récompense de connexion vous attend. » / « Your login reward is waiting. ») suivi d'un composant cliquable `[Réclamer]` / `[Claim]` (`ClickEvent.RUN_COMMAND "/daily"`) + toast `DAILY` + `DailyStatusPacket(true, …)`.
  - Commandes : `/daily` (racine propre, `.requires(Perms.command("daily", true))` → `skyzer_beyond.command.daily`) ouvre l'écran `daily` ; `/daily claim` (même nœud) réclame directement ; `/skz daily setlast <joueur> <jours>` (`SkzRoot.literal().then(Commands.literal("daily")…)`, `Perms.command("skz.daily.setlast", false)`) pour les essais du critère 30.

- [ ] **Step 1: Write the failing GameTests** (horloge fixe `Europe/Paris`, `06:00`)
  - `claimTwoConsecutiveDays` (critère 30) : jour J `claim == OK` (index 0), J `claim == ALREADY_CLAIMED`, J+1 `OK` (index 1) ; solde = 100 + 200 centimes.
  - `claimTwiceSameDayRefused` : 05:59 puis 06:00 le même matin → deux jours différents (OK, OK) ; 06:00 puis 23:00 → OK, `ALREADY_CLAIMED`.
  - `missedDayStepBack` : état (index 16) réclamé il y a 3 jours, `step_back` → index 7 ; avec `reset` → index 0.
  - `fullInventoryGoesToMail` : inventaire plein, récompense du jour 7 (bouteilles) → `MailService.inbox(p)` contient un courrier `REWARD` avec les objets.
  - `reminderOnlyWhenClaimable` : `SceauAuthenticatedEvent` publié pour un joueur qui a déjà réclamé → aucun message de rappel ; pour un joueur qui peut réclamer → un message.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** — Expected: `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Connexion : service, /daily, rappel à la connexion"`

---

### Task 9: Autel des récompenses (bloc animé, écran)

**Files:**
- Create: `codex/daily/{AutelRecompensesBlock,AutelRecompensesBlockEntity,DailyScreen}.java`, `client/codex/{AutelRenderer,AutelModel}.java`, `blockstates/autel_recompenses.json`, `data/skyzer_beyond/loot_tables/blocks/autel_recompenses.json`, `assets/skyzer_beyond/html/daily/*`
- Modify: `codex/CodexContent.java`, `lang/*.json`
- Test: GameTests `altarClaimsOnceAndOpensScreen`, `nonStaffCannotPlaceAltar`

**Interfaces:**
- Consumes: `ProtectedBlock` (`staffOnly()` → `true`), `OwnedBlockEntity`, `Ownership.canManage`, `Guard.near(p, dim, pos, 8.0)`, `WebScreens.declare(String id, String... i18nPrefixes)`, `WebNet.patch`, `WebSessions.pos`, `BookTabs.pageOpener`, GeckoLib (vérifiés par `javap` sur `geckolib-388172-9842853` : `GeoBlockEntity` (`triggerAnim(String controller, String anim)`), `GeoBlockRenderer(GeoModel<T>)`), `WebNet.open/push`, `WebActionRouter.register`, `BookTabs.register`/`decorate`.
- Produces:
  - `autel_recompenses` (`ProtectedBlock`, `facing`, lumière 7) + `AutelRecompensesBlockEntity extends OwnedBlockEntity implements GeoBlockEntity` : contrôleur `main` (boucle `idle`, ou `ready` si `DailyClientState.claimable` côté client), animation déclenchée `claim`.
  - Clic droit → `WebNet.open(p, "daily", BookTabs.decorate(p, "daily", DailyService.view(uuid)), pos)`.
  - Écran `daily` (`WebScreens.declare("daily", "skyzer_beyond.daily.ui.", "skyzer_beyond.book.tab.")` — écran d'onglet : il affiche la barre `BookTabs` ; la page ne lit aucune autre clé, les récompenses arrivent en `WebJson.item`/`WebJson.text` ; onglet `BookTabs.register("daily", "daily", 70)` + `WebActionRouter.registerOpen("daily", BookTabs.pageOpener("daily"))`) : série en cours, frise des jours du cycle (récompense de chaque jour avec icônes, jour courant en évidence, paliers marqués d'un losange doré), bouton « Réclamer » ; actions `init`, `claim` — si l'écran a été ouvert depuis l'Autel (`WebSessions.pos(p)` présent), `claim` exige `Guard.near(p, dim, pos, 8.0)` et que le bloc à `pos` soit un `autel_recompenses` ; récompenses du jour et des suivantes envoyées par `WebJson.item` / `WebJson.text` ; réussite → `triggerAnim("main", "claim")` sur l'Autel, particules serveur `ParticleTypes.END_ROD` (20, rayon 0,6) et son `AMETHYST_BLOCK_CHIME`, et **patch** de l'écran (`WebNet.patch(p, "daily", {"claimable": false, "streak": n, "today": i, "nextReset": …})`, jamais l'état complet).
  - Pose réservée (`skyzer_beyond.daily.place_altar` bool défaut false, ou `skyzer_beyond.spawn.bypass`).
  - Clés : `block.skyzer_beyond.autel_recompenses` (« Autel des récompenses » / « Altar of Rewards »), `skyzer_beyond.book.tab.daily` (« Connexion » / « Login »), `skyzer_beyond.daily.ui.*` — `…ui.streak` (« Série : %s jours » / « Streak: %s days »), `…ui.day` (« Jour %s » / « Day %s »), `…ui.claim` (« Réclamer » / « Claim »), `…ui.claimed` (« Déjà réclamée — prochaine dans %s » / « Already claimed — next in %s »), `…ui.milestone` (« Palier » / « Milestone ») —, `skyzer_beyond.daily.toast` (natif) (« Récompense de connexion disponible » / « Login reward available »).

- [ ] **Step 1: Write the failing GameTests**
  - `altarClaimsOnceAndOpensScreen` (critère 58, part Autel) : clic sur l'Autel puis action `claim` → `OK` ; seconde action `claim` → refus, solde inchangé.
  - `nonStaffCannotPlaceAltar` : pose refusée sans permission.
  - `claimFromAltarRequiresProximity` : écran ouvert à l'Autel, joueur téléporté à 20 blocs, `claim` → refusé.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement** serveur, rendu GeckoLib, page.
- [ ] **Step 4: Run** `./gradlew test --tests '*WebResourcesTest' --tests '*LangParityTest'`, `./gradlew build` puis `./gradlew runGameTestServer` — Expected: PASS (clés de `html/daily/*` couvertes par les préfixes déclarés et présentes en fr/en) ; BUILD SUCCESSFUL ; `All N required tests passed`.
- [ ] **Step 5: Commit** `git commit -m "Connexion : Autel des récompenses animé et écran de la série"`

---

### Task 10: Onglet Codex du livre

**Files:**
- Create: `codex/web/CodexScreen.java`, `assets/skyzer_beyond/html/codex/*` ; Modify: `lang/*.json`
- Test: GameTests `codexStateHidesUnreadText`, `codexReadIsPatched`

**Interfaces:**
- Consumes: `WebScreens.declare("codex", "skyzer_beyond.codex.ui.", "skyzer_beyond.book.tab.")` (écran d'onglet), `WebNet.patch`, `BookTabs.register("codex", "codex", 20)` + `WebActionRouter.registerOpen("codex", BookTabs.pageOpener("codex"))`, `BookTabs.decorate`, `WebNet`, `WebActionRouter`, `WebJson.text`, `CodexService`, `CodexCollections`.
- Produces:
  - `static JsonObject CodexScreen.state(ServerPlayer p, @Nullable String focus)` ; état `codex` : collections (titre, thème, `lus/total`, complète, récompense reçue), pour la collection ouverte : fragments lus (titre + texte par `WebJson.text(CodexText.of(...))` : une clé de langue comme celles de `archives_skyzer` est résolue **côté client** par `WebStateResolver`, la page n'a donc besoin d'aucun préfixe `skyzer_beyond.codex.<collection>.` ; titres de collection de même), fragments non lus = **« ??? » sans texte** (le texte n'est jamais envoyé avant lecture), pages de lore débloquées (complète seulement), récompenses annoncées ; paramètre `focus` (`collection#index`) pour ouvrir sur un fragment qu'on vient de lire.
  - Actions : `init`, `collection.open {id}` (id validé, existant ; nouvelle vue → état complet). Lecture d'un fragment pendant que l'onglet est ouvert → `WebNet.patch` de l'entrée lue, du compteur `lus/total` et, si la collection se complète, de `complete`, `rewarded` et `lorePages` (`static JsonObject CodexScreen.patchFor(ServerPlayer, String fragmentRef)`).
  - Page : cartes de collection à la DA (hexagone de l'Ordre du thème, filets dorés), lecteur de fragment façon parchemin, Cinzel pour les titres, texte par `textContent`.
  - Clés : `skyzer_beyond.book.tab.codex` (« Codex » / « Codex »), `skyzer_beyond.codex.ui.*` (« Fragments lus : %s/%s » / « Fragments read: %s/%s », « Collection complète » / « Collection complete », « Pages de lore » / « Lore pages », « Récompenses » / « Rewards », « Fragment inconnu » / « Unknown fragment »), `skyzer_beyond.codex.toast.read` (« Fragment déchiffré » / « Fragment deciphered »), `skyzer_beyond.codex.unknown_fragment`.

- [ ] **Step 1: Write the failing GameTests** `codexStateHidesUnreadText` : fragments 0 et 2 lus → état de `archives_skyzer` : entrées 1, 3, 4 sans champ `text` ni `title` ; `lorePages` absent tant que la collection n'est pas complète. `codexReadIsPatched` : onglet ouvert sur `archives_skyzer`, lecture du fragment 1 → `CodexScreen.patchFor(p, "archives_skyzer#1")` ne contient que l'entrée 1 (avec `title`/`text`) et le compteur ; fusion de l'état d'ouverture et du patch (classe de fusion de M0b) `==` `CodexScreen.state(p, null)`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement**.
- [ ] **Step 4: Run** `./gradlew test --tests '*WebResourcesTest' --tests '*LangParityTest'` puis `./gradlew runGameTestServer` — Expected: PASS (clés de `html/codex/*` couvertes et présentes en fr/en) ; `All N required tests passed` (dont `disabledCodexIsInert` et `disabledDailyIsInert` de la tâche 2, désormais complets).
- [ ] **Step 5: Commit** `git commit -m "Codex : onglet du livre (collections, fragments lus, pages de lore)"`

---

### Task 11: Vérification en jeu (verrou obligatoire)

- [ ] **Step 1: Verrou** selon `docs/LANCER.md` (ligne `SKYZER_BEYOND — M9 GameTests + client + essai shaders — <heure> — fin estimée <heure+90 min>`, rappel programmé).
- [ ] **Step 2: GameTests** `./gradlew runGameTestServer` — preuve : `All N required tests passed`.
- [ ] **Step 3: Critère 29** (`runClient`, Lootr chargé) : avec la règle d'essai `chance` 1.0 (puis remettre 0.08), trouver un fragment dans un coffre **Lootr** d'une structure ; le lire (toast, onglet Codex ouvert sur le fragment) ; obtenir les 4 autres par `/skz codex give @s archives_skyzer <n>` (n de 0 à 4) ; à la lecture du dernier : pages de lore visibles dans l'onglet, titre `[Archiviste des Skyzer]` visible dans le chat, `codex_plan` reçu (clic droit → l'objet du plan), +50,00 ⟡ (journal des transactions `REWARD`), +100 XP. Jeter un fragment lu : l'onglet le montre toujours lu. Preuves : captures + ligne du journal des transactions.
- [ ] **Step 4: Critère 30** : `/daily` → écran, « Réclamer » (jour 1) ; `/skz daily setlast @s 1` → réclamer (jour 2) ; `/skz daily setlast @s 3` → réclamer : avec `step_back`, retour au début du palier précédent ; passer `miss_policy` à `reset`, `/skz codex reload` (relit aussi `daily_rewards.json`), `/skz daily setlast @s 3` → jour 1. Rappel en chat à la reconnexion quand c'est réclamable. Preuves : captures de l'écran à chaque étape.
- [ ] **Step 5: Critère 58 (part Autel)** : poser un Autel (compte staff), le clic ouvre l'écran ; animation `ready` visible quand c'est réclamable, `claim` jouée à la réclamation ; un second clic n'en redonne pas. Capture ou courte vidéo.
- [ ] **Step 6: Boussole** : `/give @s skyzer_beyond:resonance_compass` ; sans M15, clic droit → « aucune résonance » ; avec M15, recherche vérifiée par le plan M15.
- [ ] **Step 7: Sans optionnels** : `./gradlew runServer -PsansOptionnels` → `Done (…)!`, aucune erreur `fr.eriniumgroup.skyzer`.
- [ ] **Step 7 bis: Shaders et échelle d'interface (§16, §14 bis)** : `./gradlew runClient -PwithShaders` (Embeddium + Oculus de M0b, shader `ComplementaryReimagined` **activé**) : onglets Codex et Connexion, écran de l'Autel → pages lisibles, pas d'écran noir ; animation de l'Autel visible sous shader ; shaders actifs, `guiScale` **auto, 1, 2, 3, 4** : texte net, cartes de collection, frise des jours et bouton « Réclamer » cliquables à l'endroit affiché. Preuve : une capture par réglage.
- [ ] **Step 8: Libérer le verrou**, prévenir la file.

---

### Task 12: Mesures de performance (§17)

- [ ] **Step 1:** coût du loot modifier : Spark sur la génération et l'ouverture de 50 coffres (ou `/forge tps` avant/après) ; rapporter la mesure (la règle est évaluée à chaque table de loot : vérifier qu'elle sort au premier test de motif pour les tables non `chests/`).
- [ ] **Step 2:** ouverture des écrans `codex` et `daily` < 300 ms (10 mesures, méthode de M7 tâche 17).
- [ ] **Step 3:** rendu de l'Autel : FPS avec et sans 10 Autels à l'écran (Embeddium + Oculus avec un shader actif, §16) ; noter les valeurs mesurées.

---

### Task 13: Re-vérification au spawn, suivi, leçons, base de connaissances, commit

- [ ] **Step 0: Re-vérification au spawn (critère 58, part Autel ; verrou obligatoire)** — le spawn de M12bis pose l'Autel d'après son repère `autel_recompenses` de `reperes.json` : verrou selon `docs/LANCER.md` (ligne `SKYZER_BEYOND — M9 re-vérification au spawn — <heure> — fin estimée <heure+30 min>`, rappel programmé) ; `./gradlew runServer` sur un **monde neuf** + `runClient` (compte non staff) ; à l'Autel du spawn : (a) il est présent, incassable par le joueur ; (b) animation `ready` visible tant que la récompense est réclamable ; (c) clic droit → écran `daily` qui montre la **série** en cours, la **récompense du jour** et **les suivantes** (frise, paliers marqués) ; (d) « Réclamer » → récompense reçue, animation `claim` jouée, puis `idle` ; (e) second clic puis « Réclamer » → refus (« Déjà réclamée »), solde et inventaire inchangés (**une seule réclamation**) ; (f) `/skz daily setlast @s 1` (staff) puis réclamation à l'Autel → jour 2. Preuves : captures ou courte vidéo de `ready`/`claim`, solde avant/après. Libérer le verrou, prévenir la file. Si M12bis n'est pas encore exécuté : noter « re-vérification au spawn à faire après M12bis » dans `tasks/todo.md` (critère 58 non coché).
- [ ] **Step 1:** `tasks/todo.md` : cocher M9, preuves, écarts (objet `resonance_compass` possédé par M9 et `ResonanceLocator` à implémenter par M15, format des collections et index à partir de 0 pour M14/M15, `CodexText`, Lootr en développement), « Chantier de contenu de Killian : collections du Codex (lore), récompenses de connexion ».
- [ ] **Step 2:** `tasks/lessons.md` si piège rencontré.
- [ ] **Step 3:** `D:\BDC` : forme générale réutilisable (compatibilité GLM + Lootr constatée, animation GeckoLib d'une block entity déclenchée par le serveur…), `python D:\BDC\outils\verifier.py`.
- [ ] **Step 4:** `git status`, `git add` des fichiers du plan, `git commit -m "M9 Codex et connexion : vérification en jeu et suivi"` ; `git push origin master` (dépôt public : relire le diff, aucun secret ni asset extrait d'un autre mod).

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Fragments = objets (§12.1) | 1, 3 |
| Textures des fragments validées (§0.2 bis) | 1 |
| Loot modifier global, liste de tables / structures et probabilités configurables (§12.1) | 4 |
| Compatible Lootr, chaque joueur a ses coffres (§12.1, §2.1) | 4 (choix par ouvreur), 5, 11 (step 3) |
| Collections (§12.1) | 2, 3 |
| Récompense : pages de lore dans le livre (§12.1) | 2, 3, 10 |
| Récompense : titre / cosmétique (§12.1) | 2, 3 (types M8) |
| Récompense : plan (amélioration de Messager ou objet unique) (§12.1) | 2, 3 (`codex_plan`) |
| Récompense : Éclats / XP (§12.1) | 2, 3 |
| Les quatre exigées pour chaque collection (§12.1) | 2 (validation) |
| Lore à partir de `LORE_ET_DA.md`, 1 collection de démonstration (§12.1) | 2 ; reste = chantier (13) |
| Fragments lus conservés même si l'objet est perdu (§12.1) | 3 |
| Boussole de résonance, objet du Codex, direction de l'arène la plus proche (§14 ter) | 6 (objet + `ResonanceLocator`) ; recherche : M15 |
| Type de récompense `codex_fragment` (contrat §3.11) | 3 |
| `CodexItems.fragment(collection, index)` (contrat §3.17), index à partir de 0 | 3 |
| Format des collections pour M14, M15 et Killian (`config/skyzer_beyond/codex/<id>.json`) | Format, 2 |
| Série de jours consécutifs (§12.2) | 7, 8 |
| Récompenses configurables par jour, cycle 7 ou 28 (§12.2) | Décisions, 7 |
| Jour manqué : retour au début ou recul d'un palier (config) (§12.2) | 7, 8 |
| `daily_rewards.json` (§15) | 7 |
| Réclamation dans le livre (onglet) (§12.2) | 9 (onglet `daily`) |
| Rappel à la connexion (§12.2) | 8 |
| `/daily` disponible (§14 quater) | 8 |
| Autel des récompenses : série, récompense du jour et suivantes, animation (§14 quater) | 1, 9 |
| Autel incassable au spawn, posable ailleurs par le staff (§14 quater) | 9 ; pose au spawn : M12bis |
| Toast natif (§14 bis) | 3, 8 (M7 `SkyzerToast`) |
| JSON invalide signalé sans écrasement (§15) | 2, 7 |
| Serveur autoritaire (§16) | 3, 9, 10 |
| Mesures (§17) | 12 |
| Interrupteurs `enabled` (§15) | 2 (effets + `disabledCodexIsInert`, `disabledDailyIsInert`), 10 |
| Différences plutôt qu'états complets (§16) | 9 (patch de l'Autel), 10 (`codexReadIsPatched`) |
| Pages traduites depuis `lang`, préfixes déclarés par écran (§14 bis) | 9, 10 (`WebScreens.declare`, `WebResourcesTest`) |
| Compatible Embeddium + Oculus avec shaders, échelle auto (§14 bis, §16) | 11 (step 7 bis), 12 (step 3) |
| **Critère 29** | 3, 4, 5, 11 (step 3) |
| **Critère 30** | 7, 8, 11 (step 4) |
| Critère 58 (part Autel) | 9, 11 (step 5), 13 (step 0, re-vérification au spawn) |
