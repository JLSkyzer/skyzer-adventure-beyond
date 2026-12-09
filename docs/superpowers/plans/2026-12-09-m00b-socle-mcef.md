# M0b — Socle MCEF : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Donner à tous les écrans du mod un socle unique : pages locales `mod://skyzer_beyond/` affichées par MCEF 2.1.6, pont page ↔ serveur validé, état complet puis différences (JSON Merge Patch), icônes d'objets rendues par le jeu, traductions par préfixes déclarés, kit de pages à la DA, écrans hybrides (vraies cases + page), message natif si MCEF manque, écran de réglages client, et un écran de démonstration `/skz webtest` qui prouve tout le circuit.

**Architecture:** Protocole commun (paquets, routeur d'actions, sessions) dans `fr.eriniumgroup.skyzer.web` (aucune classe client). Côté client, `client.web` ne connaît que l'interface `WebView` ; seul `client.web.mcef` nomme MCEF/CEF (repris de OneForAllSurvival, `D:\Mods Minecraft\OneForAllSurvival\src\main\java\dev\oneforallsurvival\client\web\`). Un hôte de page partagé (`WebPageHost`) sert `WebScreen` (écran simple) et `HybridWebScreen` (sous-classe d'`AbstractContainerScreen`). Le serveur décide de tout ; une action de page n'est qu'une demande.

**Tech Stack:** Minecraft 1.20.1, Forge 47.4.20, MCEF 2.1.6 (CinemaMod, `com.cinemamod.mcef`, `org.cef`), Gson, HTML/CSS/JS sans framework, JUnit 5, GameTests.

**Spec:** `CAHIER_DES_CHARGES.md` §14 bis (en entier), §13.4 (Cinzel), §16, §17 (MCEF), §18 n° 37-40 ; contrat `docs/ARCHITECTURE.md` §3.12 ; DA `C:\Users\killi\curseforge\minecraft\Instances\Skyzer Adventure V2\docs\LORE_ET_DA.md` §2.

**Dépendances :** M0a (consomme `SkyzerNetwork`, `PacketRegistrar`, `Guard`, `Perms.command`, `SkzRoot`, `ModRegistries.MENUS`, `SkyzerClientConfig`, `Texts`, `TestPlayers`, gabarit `empty3x3x3`).

**Critères §18 :** 37, 38, 39, 40 (preuve sur l'écran de démonstration ; chaque plan qui ajoute un écran rejoue 37 et 38 pour ses écrans).

## Global Constraints

- **MCEF 2.1.6 obligatoire côté client, sans repli** : si MCEF n'est pas prêt, un message natif minimal, jamais une version native d'un écran (§14 bis, §3.2).
- Classes `com.cinemamod.*` et `org.cef.*` **seulement** dans `client.web.mcef` ; `client.web.mcef` nommé seulement depuis `client.*` (`IsolationTest`).
- Pages locales uniquement : `mod://skyzer_beyond/…` → `assets/skyzer_beyond/html/…` ; **aucune URL externe**, aucune ressource distante ; toute navigation hors du schéma refusée (§14 bis).
- Jeu → page : `WebScript.call` (JSON échappé), **jamais** de concaténation de texte joueur ; dans les pages, texte inséré par `textContent`, jamais `innerHTML` (§14 bis, critère 39).
- Page → jeu : message JSON validé côté client (taille, nom d'action) puis envoyé au serveur, qui valide encore et décide (§14 bis, §16).
- Aucun texte en dur dans le HTML : chaînes tirées des fichiers `lang` du mod (§14 bis, §2).
- Un navigateur par écran ouvert, fermé à la fermeture ; aucune page ne tourne écran fermé (§14 bis, §17).
- Pièges MCEF des notes `D:\BDC\Minecraft\MCEF et navigateur\` appliqués : `keyCode` et non `key`, zoom remis à chaque chargement, fermeture via `Minecraft.tell` jamais `execute`, routeur posé avant le premier navigateur, attente de la première peinture, `skip-download=true` (déjà dans `build.gradle`).
- Palette, formes et typo : `LORE_ET_DA.md` §2 (fond `#0d1117` à 92 %, bordure `#21262d`, ornement `#c9850a` / `#FAC775`, Sève `#1D9E75`/`#34d399`/`#059669`, Engrenage `#fb923c`/`#fbbf24`/`#d97706`, Étoiles `#a855f7`/`#7F77DD`/`#38bdf8`, erreur `#ef4444`, texte `#8b949e`/`#484f58`, dégradé signature `#a855f7 → #38bdf8 → #fb923c` réservé aux éléments forts).
- Réseau (§16, envoi de différences) : **un état complet à l'ouverture** (`WebNet.open` / `WebNet.openMenu`), **des patches ensuite** (`WebNet.patch`, JSON Merge Patch RFC 7386) ; `WebNet.push` (état complet) seulement quand l'essentiel de l'état change.
- Traductions des pages : chaque écran déclare les préfixes de clés que sa page reçoit (`WebScreens.declare(id, préfixes…)`, arguments **littéraux** : `WebResourcesTest` les lit dans les sources) ; la page reçoit `skyzer_beyond.web.kit.*`, `skyzer_beyond.web.<écran>.*` et ces préfixes, rien d'autre.
- Tout lancement de Minecraft suit `docs/LANCER.md`. Commits en français, fichiers modifiés seulement (`git status` avant) ; dépôt public `origin` (`https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : **commit puis `git push origin master` après chaque tâche vérifiée**.

## Review Focus

1. **Texte joueur hostile** (`</script>`, `<img onerror>`, U+2028, guillemets) dans un état envoyé à la page : affiché tel quel, rien n'est exécuté — `WebScriptTest.echappeLesSeparateursDeLigne` + `WebResourcesTest.aucunInnerHtml` (T2, T8) et critère 39 en jeu (T12).
2. **Client modifié qui envoie des actions en rafale ou trop grosses** (100 actions/s, 1 Mio) : refusées sans déconnexion du serveur ni gel du tick — `RateLimiterTest` (T1) et GameTest `actionTropGrosseRefusee` (T1).
3. **Action pour un écran que le joueur n'a pas ouvert** (page forgée qui appelle l'action « acheter » du Comptoir sans l'avoir ouvert) : refusée — GameTest `actionSansSessionRefusee` (T1).
4. **Clavier AZERTY : accents, pavé numérique, Retour arrière, flèches** dans un champ : saisie exacte — essai T11-A avec critère chiffré.
5. **Échelle d'interface changée écran ouvert** (fenêtre redimensionnée, GUI auto) : la page et les zones de cases restent alignées — GameTest `lesZonesCouvrentToutesLesCases` (T9) + essai visuel T12.

## Décisions [à toi] et essais

| # | Question | Décision | Si l'essai échoue |
|---|---|---|---|
| D1 | Servir les icônes d'objets par `mod://` alors que `ModScheme` de MCEF ne sert que des fichiers du classpath (lu par javap : `/assets/<mod>/html/<chemin>`, enregistré par `CefApp.registerSchemeHandlerFactory("mod", "", …)` dans `MCEF.initialize`) | Remplacer la fabrique `("mod", "")` par la nôtre (`SkyzerSchemeFactory`) après l'initialisation de MCEF ; elle sert le domaine `skyzer_beyond` (pages + icônes) et **délègue tout autre domaine à `new ModScheme(url)`** (constructeur public) : WebDisplays et les autres mods gardent le comportement de MCEF. Essai T11-C. | Icônes en `data:image/png;base64,…` produites par `WebStateResolver` sur le fil de rendu (CSP déjà ouverte à `data:` pour `img-src`) ; pages servies par `ModScheme`. |
| D2 | Un navigateur par écran **ou** petit groupe réutilisé (§14 bis) | Un navigateur par écran, créé à l'ouverture, fermé à la fermeture. Essai T11-B : médiane ≤ 300 ms et maximum ≤ 450 ms sur 10 ouvertures. | `WebViewPool` : un navigateur créé d'avance sur `about:blank` (aucune page ne tourne), pris à l'ouverture (`loadURL`), remis sur `about:blank` à la fermeture, fermé après 60 s d'inactivité ; remesurer ; si 300 ms reste hors d'atteinte, l'écrire tel quel à Killian avec les mesures. |
| D3 | Touches : MCEF passe le code GLFW comme code Windows (note BDC) | `KeyCodes.toWindows(int glfwKey)` traduit avant `sendKeyPress`/`sendKeyRelease` ; le texte passe par `charTyped` (accents composés par le système). Essai T11-A. | `kit.js` édite lui-même le champ ciblé sur `keydown` (codes 8, 46, 37, 39, 36, 35, 13) et la traduction reste pour `keyCode`. |
| D4 | Framework de pages [proposé : sans framework lourd] | Aucun framework : `kit.js` (vanilla, ~400 lignes) et `kit.css`. | — |
| D5 | Polices : Cinzel (§13.4) | Embarquée seulement après lecture de son `OFL.txt` (SIL Open Font License 1.1 attendue) ; fichier et licence dans `html/kit/fonts/`. | Si la licence n'est pas l'OFL : ne pas l'embarquer, titres en `serif` et le signaler à Killian. |
| D6 | Échelle des pages | Zoom de page = échelle d'interface de Minecraft × `web.scale` (client, défaut 1.0) : 1 pixel CSS = 1 unité d'interface ; les zones de cases s'expriment donc directement en coordonnées d'interface. | — |
| D7 | CSP des pages | `default-src mod:; style-src mod: 'unsafe-inline'; img-src mod: data:; font-src mod:; connect-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'` (pas de script en ligne). Essai T11-D : `executeJavaScript` du jeu n'est pas bloqué par `script-src`. | Si bloqué : `script-src mod: 'unsafe-inline'`, la garde contre l'injection restant `WebScript` + `textContent`. |

## Écarts au contrat (ARCHITECTURE.md non modifié, à reporter)

| # | Écart / ajout | Raison |
|---|---|---|
| F1 | `web.WebSessions` : écran web ouvert par joueur (`screen`, `@Nullable BlockPos`), posé par `WebNet.open`/`WebNet.openMenu`, retiré par l'action réservée `kit:close`, la fermeture du menu ou la déconnexion. Le routeur refuse une action pour un écran non ouvert. | Sans cela une page forgée appelle n'importe quel gestionnaire (Review Focus 3). |
| F2 | `WebActionRouter.registerOpen(String screen, BiConsumer<ServerPlayer, JsonObject> opener)` : un écran ouvert depuis le client (livre par une touche, bouton d'un autre écran) se demande au serveur par l'action réservée `kit:open` ; l'`opener` valide et appelle `WebNet.open`. | Toute session naît côté serveur. |
| F3 | `web.WebNet.openMenu(ServerPlayer p, MenuProvider provider, Consumer<FriendlyByteBuf> extra, String screen, JsonObject init, @Nullable BlockPos pos)` : `NetworkHooks.openScreen` + session + état initial. | Le contrat dit « menu ouvert par `NetworkHooks.openScreen` » sans dire comment la page reçoit son état. |
| F4 | `web.HybridMenu` (interface : `webScreen()`, `panelWidth()`, `panelHeight()`, `zones()`) et `web.WebSlotZone` (record) ; `web.HybridMenus.uncoveredSlots(AbstractContainerMenu)` pour les tests. | « zones réservées décrites par le menu » sans type défini. |
| F5 | `web.WebJson.item(ItemStack)` → `{"$item":{id,count,tag}}` et `web.WebJson.text(Component)` → `{"$text":<json>}` ; le client les résout (icône, nom et infobulle traduits) par `client.web.WebStateResolver` avant de donner l'état à la page. | Le serveur ne connaît pas la langue du joueur et ne rend pas d'icône ; la page ne doit pas recevoir de NBT. |
| F6 | `client.web.WebScreenRegistry.register(String screen, WebScreenFactory f)` ; défaut `PageWebScreen`. `web.WebScreens.declare(String id, String... i18nPrefixes)` / `isDeclared` / `i18nPrefixes(String id) : List<String>` (**reporté dans ARCHITECTURE §3.12**). | Le client doit savoir quelle classe ouvrir pour `S2CWebOpen` ; une page reçoit d'autres clés que `web.<écran>.*` (livre `skyzer_beyond.book.*`, contrats `skyzer_beyond.contracts.ui.*`, accueil `skyzer_beyond.screens.title.*`…). |
| F7 | `client.web.WebPageHost` (hôte partagé), `client.web.WebFailure`, `client.web.KeyCodes`, `client.web.mcef.SkyzerSchemeFactory`, `web.RateLimiter`. | Implémentation interne ; `HybridWebScreen` ne peut pas hériter de `WebScreen`. |
| F8 | `web.WebClientConfig` (section `web` de `SkyzerClientConfig` : `scale` 0.5..2.0, défaut 1.0) ; **M0b enregistre `SkyzerClientConfig`** (écart E3 de M0a). | §15 « échelle des GUI » côté client. |
| F9 | Limites : action page → serveur ≤ 32 768 caractères (`readUtf(32768)`), état serveur → page ≤ 262 144 caractères ; nom d'écran `[a-z0-9_]{1,32}`, nom d'action `[a-z0-9_:.-]{1,32}` ; actions réservées préfixées `kit:`. | « payload ≤ 32 Kio » précisé en caractères (`FriendlyByteBuf.readUtf(int)` lu par javap). |
| F10 | Différences : `WebNet.patch(ServerPlayer, String screen, JsonObject mergePatch)` → paquet `S2CWebPatch(screen, json)` ; `web.WebJsonMergePatch.apply` (RFC 7386, testé par `WebJsonMergePatchTest`) ; côté page `Kit.onPatch(fn)`, `Kit._patch(patch)`, `Kit._applyPatch(state, patch)`. **Reporté dans ARCHITECTURE §3.12.** | §16 « envoi de différences plutôt que d'états complets ». |
| F12 | Avatars : route `mod://skyzer_beyond/avatar/<32 hex>.png` (`WebPages.Route.Avatar(UUID)`), `client.web.mcef.AvatarResourceHandler` qui appelle un fournisseur enregistrable `client.web.WebAvatars.setProvider(Function<UUID, byte[]>)` (fourni par M8 : `client.profile.AvatarIcons.png(UUID)`) ; kit partagé `kit/avatar.js` (`Kit.renderAvatar`) et `kit/frames.css`. **Reporté dans ARCHITECTURE §3.12.** | Cadre de profil et tête du joueur dans les pages (M6 trade, M8, M12bis Panthéon) sans que chaque plan invente sa route ni son rendu. |
| F11 | Écran de réglages client `settings` (Tâche 7 bis) : `client.web.settings.ClientSettings.register(...)` ; M0b y inscrit `web.scale`, M10 `screens.loadingAnimations` et `screens.f3Cards`. **Reporté dans ARCHITECTURE §3.12.** | §14 bis : « réglages » est un écran MCEF ; §15 : `skyzer_beyond-client.toml` (animations de chargement, F3, échelle des GUI). |

## Fichiers

```
src/main/java/fr/eriniumgroup/skyzer/
  SkyzerBeyond.java                                   (ajoute WebSetup.init(modBus))
  web/{WebSetup,WebScreens,WebActionRouter,WebActionHandler,WebNet,WebSessions,WebJson,WebJsonMergePatch,RateLimiter,
       HybridMenu,WebSlotZone,HybridMenus,WebClientConfig,WebProtocol}.java
  web/packet/{C2SWebAction,S2CWebOpen,S2CWebState,S2CWebPatch,S2CWebClose}.java
  web/demo/{WebTestContent,WebTestCommand,WebTestMenu,WebTestActions}.java
  core/config/SkyzerClientConfig.java                 (ajoute WebClientConfig.define ; enregistrée par WebSetup)
  client/web/{WebView,WebAvailability,WebFailure,WebPages,WebScript,WebMessage,WebI18n,ItemIcons,WebAvatars,
              WebStateResolver,KeyCodes,WebPageHost,WebScreen,PageWebScreen,HybridWebScreen,
              WebUnavailableScreen,WebScreenRegistry,WebScreenFactory,ClientWebPackets,ClientWebSetup}.java
  client/web/mcef/{McefProbe,McefHooks,McefWebView,CreateGuard,SkyzerSchemeFactory,
                   ClasspathResourceHandler,IconResourceHandler,AvatarResourceHandler,OpenTimings}.java
  client/web/settings/{ClientSettings,ClientSetting,SettingValue,SettingsScreen,SettingsKeys}.java
  client/web/demo/WebTestHybridScreen.java
  gametest/WebGameTests.java
src/main/resources/assets/skyzer_beyond/
  html/kit/{kit.css,kit.js,avatar.js,frames.css,fonts/cinzel-wght.ttf,fonts/ofl.txt,img/hex.svg,img/rule.svg}
  html/webtest/{index.html,webtest.js,webtest.css}
  html/webtest_hybrid/{index.html,webtest_hybrid.js}
  html/settings/{index.html,settings.js,settings.css}
  lang/{en_us,fr_fr}.json
src/test/java/fr/eriniumgroup/skyzer/
  IsolationTest.java                                  (étendu)
  web/{WebProtocolTest,RateLimiterTest,WebSlotZoneTest,WebJsonMergePatchTest}.java
  client/web/{WebPagesTest,WebScriptTest,WebMessageTest,KeyCodesTest,WebStateResolverTest,WebI18nTest,
              ItemIconsKeyTest,WebResourcesTest}.java
  client/web/settings/SettingValueTest.java
  client/web/mcef/CreateGuardTest.java
build.gradle                                          (-PwithShaders : Embeddium + Oculus en dev ; propriété de test skyzer.mainJava)
gradle.properties                                     (embeddium_file, oculus_file)
```

---

### Tâche 1 : Protocole commun page ↔ serveur

**Files:**
- Create: `web/{WebSetup,WebScreens,WebActionRouter,WebActionHandler,WebNet,WebSessions,WebJson,WebJsonMergePatch,RateLimiter,WebProtocol}.java`, `web/packet/*.java`, `gametest/WebGameTests.java`
- Modify: `SkyzerBeyond.java` (`WebSetup.init(modBus)` après `MailSetup`)
- Test: `src/test/java/.../web/{WebProtocolTest,RateLimiterTest,WebJsonMergePatchTest}.java`

**Interfaces:**
- Consumes : `SkyzerNetwork.channel`, `PacketRegistrar.toServer/toClient/send`, `Guard.shortString`, `TestPlayers`.
- Produces :
  - `WebProtocol.validScreen(String)` (`[a-z0-9_]{1,32}`), `validAction(String)` (`[a-z0-9_:.-]{1,32}`), `MAX_ACTION_CHARS = 32_768`, `MAX_STATE_CHARS = 262_144`, `Optional<JsonObject> parseObject(String json, int maxChars)` (Gson strict, objet seul, rien après, profondeur ≤ 64).
  - `WebScreens` : `WEBTEST = "webtest"`, `WEBTEST_HYBRID = "webtest_hybrid"`, `WEBTEST_UNAVAILABLE = "webtest_unavailable"` (démonstration du message natif, sans page), `SETTINGS = "settings"` (Tâche 7 bis) ; `static void declare(String id, String... i18nPrefixes)` : valide le nom ; chaque préfixe doit vérifier `skyzer_beyond\.[a-z0-9_]+(\.[a-z0-9_]+)*\.` (complet, finissant par « . », ex. `"skyzer_beyond.book."`), sinon `IllegalArgumentException` ; une nouvelle déclaration du même id ajoute ses préfixes (idempotent, jamais d'exception) ; `static boolean isDeclared(String id)` ; `static List<String> i18nPrefixes(String id)` = `prefixesFor(id, préfixes déclarés)` ; `static List<String> prefixesFor(String id, List<String> declared)` (pur) = `["skyzer_beyond.web.kit.", "skyzer_beyond.web.<id>.", déclarés…]` sans doublon, dans cet ordre. Chaque plan déclare ses écrans **et leurs préfixes** dans son `XxxSetup`, avec des **littéraux** de chaîne (lus par `WebResourcesTest`, Tâche 8).
  - `@FunctionalInterface WebActionHandler { void handle(ServerPlayer p, JsonObject payload); }`.
  - `WebActionRouter.register(String screen, String action, WebActionHandler h)` (double enregistrement → `IllegalStateException` ; action commençant par `kit:` refusée) ; `registerOpen(String screen, BiConsumer<ServerPlayer, JsonObject> opener)` (F2) ; `static void dispatch(ServerPlayer p, C2SWebAction m)` : refus journalisé en `debug` (jamais d'exclusion) si écran non déclaré, action invalide, JSON invalide ou trop long, débit dépassé (`RateLimiter` 20 jetons, +20/s par joueur), ou écran ≠ `WebSessions.current(p)` (sauf `kit:open`) ; `kit:close` → `WebSessions.close(p, screen)` ; `kit:open` → `opener` s'il existe ; sinon gestionnaire, exception rattrapée et journalisée.
  - `record C2SWebAction(String screen, String action, String json)` (`readUtf(32)`, `readUtf(32)`, `readUtf(32_768)`), `record S2CWebOpen(String screen, String json, @Nullable BlockPos pos)` (booléen puis position), `record S2CWebState(String screen, String json)` (`readUtf(262_144)`), `record S2CWebPatch(String screen, String json)` (`readUtf(262_144)`, F10), `record S2CWebClose(String screen)` ; canal `SkyzerNetwork.channel("web", "1")`.
  - `WebNet.open(ServerPlayer p, String screen, JsonObject init, @Nullable BlockPos pos)`, `WebNet.push(ServerPlayer p, String screen, JsonObject state)` (ignoré si l'écran n'est pas la session courante), `WebNet.patch(ServerPlayer p, String screen, JsonObject mergePatch)` (F10 : `S2CWebPatch` ; ignoré si l'écran n'est pas la session courante ; patch vide `{}` → rien n'est envoyé), `WebNet.close(ServerPlayer p, String screen)`, `WebNet.openMenu(...)` (F3). Règle : un état complet à l'ouverture, des patches ensuite.
  - `WebJsonMergePatch.apply(JsonElement target, JsonElement patch)` → `JsonElement` (RFC 7386, nouvelle copie, entrées inchangées) : patch non objet → remplace tout (copie du patch) ; patch objet → cible non objet traitée comme `{}`, puis pour chaque clé : valeur `null` → clé supprimée, sinon `apply(cible[clé], valeur)` ; les tableaux sont **remplacés**, jamais fusionnés. Utilisé par le client (`WebPageHost`, Tâche 7) ; `Kit._applyPatch` (Tâche 8) reprend le même algorithme.
  - `WebSessions.current(ServerPlayer)` → `Optional<String>`, `pos(ServerPlayer)` → `Optional<BlockPos>`, `open(...)`, `close(...)` ; vidé à `PlayerLoggedOutEvent` et, pour un écran hybride, à `PlayerContainerEvent.Close`.
  - `WebJson.item(ItemStack)` → `{"$item":{"id":"ns:path","count":n[,"tag":"<SNBT>"]}}`, `WebJson.text(Component)` → `{"$text": Component.Serializer.toJsonTree(c)}` (**vérifier par javap** `Component$Serializer.toJsonTree` ; sinon `JsonParser.parseString(Component.Serializer.toJson(c))`).
  - Paquets client reçus par `client.web.ClientWebPackets` (Tâche 7).

- [ ] **Étape 1 : écrire les tests**

```java
// WebProtocolTest
@Test void nomsDEcran()   // "comptoir","webtest_hybrid" valides ; "", "Comptoir", "a/b", 33 caractères invalides
@Test void nomsDAction()  // "buy","kit:close","page.next" valides ; "BUY","a b","" invalides
@Test void jsonStrict()   // parseObject("{\"a\":1}") présent ; "[1]", "{\"a\":1} x", "{a:1}", 32_769 caractères, imbrication 65 -> vide
@Test void prefixesDesEcrans() // prefixesFor("book", ["skyzer_beyond.book.", "skyzer_beyond.web.kit."]) == ["skyzer_beyond.web.kit.", "skyzer_beyond.web.book.", "skyzer_beyond.book."] ;
                               // declare("x_test", "skyzer_beyond.book") (sans point final), "minecraft.x.", "skyzer_beyond." -> IllegalArgumentException ;
                               // declare("y_test", "skyzer_beyond.a.") puis declare("y_test", "skyzer_beyond.b.") -> i18nPrefixes("y_test") contient les deux
// WebJsonMergePatchTest (exemples de la RFC 7386, annexe A)
@Test void fusion()                    // {"a":"b","c":{"d":"e"}} + {"c":{"f":"g"}} -> {"a":"b","c":{"d":"e","f":"g"}}
@Test void suppressionParNull()        // {"a":"b","c":1} + {"a":null} -> {"c":1} ; {"c":1} + {"x":null} -> {"c":1}
@Test void tableauxRemplaces()         // {"a":[1,2]} + {"a":[3]} -> {"a":[3]} ; {"a":[{"b":"c"}]} + {"a":[1]} -> {"a":[1]}
@Test void patchNonObjetRemplaceTout() // {"a":"b"} + ["c"] -> ["c"] ; {"a":"foo"} + JsonNull -> JsonNull
@Test void cibleNonObjet()             // ["a"] + {"a":"b"} -> {"a":"b"}
@Test void entreesInchangees()         // cible et patch égaux à leurs copies (deepCopy) après apply
// RateLimiterTest (horloge en ms injectée)
@Test void vingtParSeconde()     // 20 acceptés d'un coup, le 21e refusé ; 1 000 ms plus tard 20 de nouveau
@Test void pasDeCumulAuDelaDeVingt() // 10 s d'attente -> toujours 20 max
// WebGameTests (TestPlayers ; gestionnaire de test sur l'écran "webtest", action "probe", compteur statique)
@GameTest void actionDeLEcranOuvertAcceptee(GameTestHelper h)   // WebNet.open puis dispatch(probe) -> compteur 1, payload reçu
@GameTest void actionSansSessionRefusee(GameTestHelper h)      // pas d'open -> compteur 0
@GameTest void actionTropGrosseRefusee(GameTestHelper h)       // json de 40 000 caractères -> compteur 0
@GameTest void rafaleLimitee(GameTestHelper h)                 // 100 dispatch dans le même tick -> compteur 20
@GameTest void kitCloseFermeLaSession(GameTestHelper h)        // après kit:close, probe refusé
```
- [ ] **Étape 2 :** `./gradlew test --tests '*WebProtocolTest' --tests '*RateLimiterTest' --tests '*WebJsonMergePatchTest'` → ÉCHEC.
- [ ] **Étape 3 :** implémenter.
- [ ] **Étape 4 :** JUnit → SUCCÈS ; `runGameTestServer` (verrou, `docs/LANCER.md`) → `All N required tests passed` avec N = total de M0a + 5.
- [ ] **Étape 5 : commit** `Web : protocole page-serveur, routeur d'actions, sessions, différences JSON Merge Patch`, puis `git push origin master`.

### Tâche 2 : Adresses, scripts et messages (client, logique pure)

**Files:**
- Create: `client/web/{WebPages,WebScript,WebMessage}.java`
- Test: `src/test/java/.../client/web/{WebPagesTest,WebScriptTest,WebMessageTest}.java`

**Interfaces:**
- Produces :
  - `WebPages.BASE = "mod://skyzer_beyond/"`, `RESOURCE_ROOT = "/assets/skyzer_beyond/html/"`.
  - `WebPages.page(String screen)` → `BASE + screen + "/index.html"` (`WebProtocol.validScreen`, sinon `IllegalArgumentException`).
  - `WebPages.isAllowed(String url)` : `about:blank`, ou `BASE` + chemin dont chaque caractère est dans `[a-z0-9_./-]`, sans `..`, sans `//` après la base, sans `\`, `%`, blanc ni caractère de contrôle ; requête permise seulement pour `icon/…` et seulement `?nbt=<16 hex minuscules>` ; `avatar/<32 hex minuscules>.png` (UUID sans tirets, F12) permis, sans requête.
  - `sealed interface WebPages.Route` : `record Page(String resourcePath)`, `record Icon(String namespace, String path, @Nullable String nbtHash)`, `record Avatar(UUID uuid)` (F12 : `avatar/<32 hex>.png` → UUID reconstruit ; tout autre nom sous `avatar/` → vide) ; `static String WebPages.avatarUrl(UUID)` → `BASE + "avatar/" + 32 hex minuscules + ".png"` ; `WebPages.route(String url)` → `Optional<Route>` (vide si `!isAllowed` ou `about:blank`) ; `icon/<ns>/<path>` avec `ns` `[a-z0-9_.-]+`.
  - `WebScript.call(String function, JsonElement... args)` (fonction `[A-Za-z_$][A-Za-z0-9_$.]*`, arguments par `new Gson()` sans `disableHtmlEscaping`, U+2028/U+2029 échappés) — repris de OneForAllSurvival.
  - `WebMessage.parse(String raw)` → `Optional<JsonObject>` : ≤ 32 768 caractères, objet strict, champ `"a"` chaîne validée par `WebProtocol.validAction`, champ `"p"` absent ou objet.

- [ ] **Étape 1 : écrire les tests**

```java
// WebPagesTest
@Test void pageDUnEcran()            // page("webtest") == "mod://skyzer_beyond/webtest/index.html" ; page("../x") -> exception
@Test void adressesPermises()        // about:blank ; …/kit/kit.css ; …/icon/minecraft/diamond_sword ; …/icon/create/cogwheel?nbt=0123456789abcdef
@Test void adressesRefusees()        // https://example.com ; mod://webdisplays/main.html ; …/../x ; …/a%2e%2e/x ; …/A.html ; …/a b ; …/a\\b ; …//x ; …/kit/kit.css?x=1 ; …/icon/minecraft/stone?nbt=XYZ
@Test void routes()                  // route(…/kit/kit.css) == Page("/assets/skyzer_beyond/html/kit/kit.css") ; route(icon create/cogwheel?nbt=…) == Icon("create","cogwheel","0123456789abcdef")
@Test void routeAvatar()             // u = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e") : avatarUrl(u) == "mod://skyzer_beyond/avatar/0f8fad5bd9cb469fa16570867728950e.png",
                                     // isAllowed vrai, route == Avatar(u) ; refusés : 31 ou 33 hex, majuscules, tirets, ".jpg", "?x=1", "avatar/../kit/kit.css"
// WebScriptTest
@Test void appelSimple()             // call("Kit._state", {"n":1}) == "Kit._state({\"n\":1})"
@Test void echappeLeHtml()           // chaîne "</script><img src=x onerror=alert(1)>" -> aucune occurrence de "<" ni ">" dans le résultat
@Test void echappeLesSeparateursDeLigne() // "\u2028\u2029" -> "\\u2028\\u2029"
@Test void refuseUnNomDeFonctionInvalide() // "alert(1);x" -> IllegalArgumentException
// WebMessageTest
@Test void messageValide()           // {"a":"buy","p":{"id":3}}
@Test void messagesRefuses()         // null, 32 769 caractères, "[]", {"a":5}, {"a":""}, {"a":"BUY"}, {"a":"buy","p":[1]}, "{\"a\":\"x\"} y"
```
- [ ] **Étape 2 :** lancer → ÉCHEC. **Étape 3 :** implémenter. **Étape 4 :** lancer → SUCCÈS.
- [ ] **Étape 5 : commit** `Web client : adresses mod://, scripts échappés, messages de page validés`, puis `git push origin master`.

### Tâche 3 : Traduction des touches

**Files:**
- Create: `client/web/KeyCodes.java` (constantes entières en dur, aucune dépendance à GLFW)
- Test: `src/test/java/.../client/web/KeyCodesTest.java`

**Interfaces:**
- Produces : `KeyCodes.toWindows(int glfwKey)` → code de touche Windows (`0` si inconnu : la touche n'est alors pas transmise en `sendKeyPress`, le caractère passe toujours par `charTyped`). Table :

| GLFW | Windows | GLFW | Windows |
|---|---|---|---|
| 32 espace, 48-57 chiffres, 65-90 lettres | identiques | 256 Échap | 27 |
| 257 Entrée, 335 Entrée du pavé | 13 | 258 Tab | 9 |
| 259 Retour arrière | 8 | 260 Insert | 45 |
| 261 Suppr | 46 | 262/263/264/265 → / ← / ↓ / ↑ | 39 / 37 / 40 / 38 |
| 266/267 Page préc./suiv. | 33 / 34 | 268/269 Début / Fin | 36 / 35 |
| 290-301 F1-F12 | 112-123 | 320-329 pavé 0-9 | 96-105 |
| 330 `.` pavé / 331 `/` / 332 `*` / 333 `-` / 334 `+` | 110 / 111 / 106 / 109 / 107 | 340/344 Maj, 341/345 Ctrl, 342/346 Alt | 16 / 17 / 18 |
| 39 `'` / 44 `,` / 45 `-` / 46 `.` / 47 `/` | 222 / 188 / 189 / 190 / 191 | 59 `;` / 61 `=` / 91 `[` / 92 `\` / 93 `]` / 96 `` ` `` | 186 / 187 / 219 / 220 / 221 / 192 |

- [ ] **Étape 1 : test** `@Test void table()` (chaque ligne ci-dessus, dont `toWindows(259) == 8`, `toWindows(320) == 96`, `toWindows(335) == 13`) et `@Test void inconnuDonneZero()` (`toWindows(-1)`, `toWindows(999)`).
- [ ] **Étape 2 :** ÉCHEC. **Étape 3 :** implémenter. **Étape 4 :** SUCCÈS.
- [ ] **Étape 5 : commit** `Web client : traduction des touches GLFW en codes Windows pour Chromium`, puis `git push origin master`.

### Tâche 4 : Navigateur MCEF isolé et schéma `mod://`

**Files:**
- Create: `client/web/{WebView,WebAvailability,WebFailure,WebAvatars}.java`, `client/web/mcef/{McefProbe,McefHooks,McefWebView,CreateGuard,SkyzerSchemeFactory,ClasspathResourceHandler,IconResourceHandler,AvatarResourceHandler,OpenTimings}.java`
- Modify: `src/test/java/fr/eriniumgroup/skyzer/IsolationTest.java`
- Test: `src/test/java/.../client/web/mcef/CreateGuardTest.java`

**Interfaces:**
- Consumes (lus par javap sur `mcef-x91l6OKB_mapped_official_1.20.1.jar`) : `MCEF.isInitialized()`, `MCEF.getClient()` → `MCEFClient` (`addLoadHandler`, `addDisplayHandler`, `getHandle()` → `CefClient.addMessageRouter`), `MCEF.getApp().getHandle()` → `CefApp.registerSchemeHandlerFactory(String, String, CefSchemeHandlerFactory)`, `new MCEFBrowser(MCEFClient, String, boolean)`, `setCloseAllowed()`, `createImmediately()`, `resize(int,int)`, `sendKeyPress(int, long, int)`, `sendKeyRelease(int, long, int)`, `sendKeyTyped(char, int)`, `sendMouseMove/Press/Release(int,int[,int])`, `sendMouseWheel(int,int,double,int)`, `setFocus(boolean)`, `setZoomLevel(double)`, `executeJavaScript(String,String,int)`, `onPaint(CefBrowser, boolean, Rectangle[], ByteBuffer, int, int)`, `getRenderer().getTextureID()`, `close()` ; `CefResourceHandler` (`processRequest(CefRequest, CefCallback)`, `getResponseHeaders(CefResponse, IntRef, StringRef)`, `readResponse(byte[], int, IntRef, CefCallback)`, `cancel()`) ; `CefSchemeHandlerFactory.create(CefBrowser, CefFrame, String, CefRequest)` ; `new ModScheme(String url)` (public) ; `CefMessageRouter.create(CefMessageRouterConfig, CefMessageRouterHandler)`.
- Produces :
  - `interface WebView` (aucun type MCEF) : `resize(int pixelW, int pixelH)`, `setScale(double)`, `draw(GuiGraphics g, int x, int y, int w, int h)`, `mouseMove(int,int)`, `mousePress(int,int,int)`, `mouseRelease(int,int,int)`, `mouseWheel(int,int,double)`, `keyPress(int key, int scan, int mods)`, `keyRelease(...)`, `charTyped(char, int)`, `focus(boolean)`, `run(String script)`, `boolean painted()`, `close()`.
  - `enum WebFailure { ABSENT, NOT_INITIALIZED, CREATE_FAILED, LOAD_ERROR, NO_READY }`, `translationKey()` → `skyzer_beyond.web.unavailable.reason.<nom en minuscules>`.
  - `WebAvailability.isReady()` (contrat) et `failure()` → `@Nullable WebFailure` : propriété système `skyzer_beyond.web.forceUnavailable=true` → `ABSENT` ; `!ModList.get().isLoaded("mcef")` → `ABSENT` ; `!McefProbe.initialized()` → `NOT_INITIALIZED`.
  - `McefWebView.create(String url, Consumer<JsonObject> onMessage, Consumer<WebFailure> onFailure)` → `McefWebView implements WebView` : comme OneForAllSurvival (`Browser extends MCEFBrowser` qui note la première peinture, inscription avant `createImmediately` défaite par `CreateGuard` si la création lève, alpha prémultiplié au dessin, molette sans modificateur, `zoomLevel = ln(s)/ln(1,2)`), et `keyPress`/`keyRelease` passent `KeyCodes.toWindows(key)` (rien si 0).
  - `McefHooks.install()` (une fois, sur le fil client, **avant** le premier navigateur) : gestionnaires de chargement (zoom remis à `onLoadStart` et `onLoadEnd`, `onLoadError` sauf `ERR_ABORTED` → `onFailure(LOAD_ERROR)` via `Minecraft.getInstance().tell`), d'affichage (`onAddressChange` vers une adresse non permise → `loadURL(startUrl)` via `tell` ; console des pages du mod → log `info`), routeur `skyzerQuery` / `skyzerQueryCancel` (cadre principal d'une vue inscrite, adresse permise, `WebMessage.parse`, remise via `tell`), puis `registerSchemeHandlerFactory("mod", "", new SkyzerSchemeFactory())` (D1). `static int liveViews()` pour la mesure §17.
  - `SkyzerSchemeFactory.create(...)` : URL commençant par `WebPages.BASE` → `WebPages.route` : `Page` → `ClasspathResourceHandler` (lecture de `SkyzerBeyond.class.getResourceAsStream(resourcePath)`, 404 si absente, type MIME par extension : `html` `text/html`, `js` `text/javascript`, `css` `text/css`, `json` `application/json`, `png` `image/png`, `svg` `image/svg+xml`, `ttf` `font/ttf`, `woff2` `font/woff2`, `ogg` `audio/ogg`, autre → 404) ; `Icon` → `IconResourceHandler` ; `Avatar` → `AvatarResourceHandler` (F12) ; route vide → `null` (requête refusée) ; tout autre domaine `mod://` → `new ModScheme(url)`.
  - `IconResourceHandler.processRequest` rend `true` et demande `ItemIcons.png(icon)` (Tâche 5) par `Minecraft.getInstance().tell` ; `callback.Continue()` quand les octets sont prêts ; PNG transparent 1×1 si l'objet est inconnu ; en-tête `Cache-Control: max-age=3600`.
  - `WebAvatars` (F12, client) : `static void setProvider(Function<UUID, byte[]> provider)` (un seul fournisseur ; un second appel remplace le premier avec un avertissement au log) ; `static byte[] png(UUID uuid)` → fournisseur sur le fil de rendu, PNG transparent 1×1 si aucun fournisseur, s'il rend `null` ou s'il lève (exception journalisée une fois par UUID). **M8 enregistre `client.profile.AvatarIcons::png`** ; M0b n'en fournit aucun.
  - `AvatarResourceHandler.processRequest` : comme `IconResourceHandler` (rend `true`, `WebAvatars.png(uuid)` demandé par `Minecraft.getInstance().tell`, `callback.Continue()` quand prêt), type `image/png`, `Cache-Control: max-age=300` (un changement de skin ou de cadre se voit vite).
  - `OpenTimings` : `begin(String screen)` (à `init`), `visible(String screen)` (première image dessinée après `kit:ready` et l'état initial) → log `[skyzer_beyond] écran {} visible en {} ms`.
- `IsolationTest` : ajouter `"org/cef/"` aux motifs réservés à `client/web/mcef/` et un test « `fr/eriniumgroup/skyzer/client/web/mcef/` n'est nommé que depuis `fr/eriniumgroup/skyzer/client/` ».

- [ ] **Étape 1 : `CreateGuardTest`** (repris de OneForAllSurvival) : `undo` appelé et erreur relancée telle quelle si `create` lève ; erreur de `undo` ajoutée en `suppressed` ; rien d'appelé en cas de succès.
- [ ] **Étape 2 :** ÉCHEC. **Étape 3 :** implémenter (code de référence : `OneForAllSurvival\src\main\java\dev\oneforallsurvival\client\web\mcef\`). **Étape 4 :** `./gradlew build` vert (`IsolationTest` compris).
- [ ] **Étape 5 : commit** `Web client : navigateur MCEF isolé, routeur skyzerQuery, schéma mod:// du mod`, puis `git push origin master`.

### Tâche 5 : Icônes d'objets et résolution de l'état

**Files:**
- Create: `client/web/{ItemIcons,WebStateResolver}.java`
- Test: `src/test/java/.../client/web/{ItemIconsKeyTest,WebStateResolverTest}.java`

**Interfaces:**
- Produces :
  - `ItemIcons.nbtHash(String snbt)` → 16 premiers caractères hexadécimaux minuscules du SHA-256 de `snbt` en UTF-8.
  - `ItemIcons.iconUrl(String id, @Nullable String hash)` → `mod://skyzer_beyond/icon/<ns>/<path>[?nbt=<hash>]`.
  - `ItemIcons.register(ItemStack stack)` → URL ; mémorise `hash → pile` (copie, au plus 4 096 entrées, les plus anciennes retirées).
  - `ItemIcons.png(WebPages.Route.Icon icon)` → `byte[]` (fil de rendu seulement) : cache LRU de 1 024 PNG par clé `ns:path#hash` ; un rendu par clé ; vidé au rechargement des ressources (`RegisterClientReloadListenersEvent`). Rendu 64 × 64 : `TextureTarget(64, 64, true, Minecraft.ON_OSX)`, `bindWrite(true)`, `setClearColor(0,0,0,0)`, `clear`, `RenderSystem.backupProjectionMatrix()`, `setProjectionMatrix(new Matrix4f().setOrtho(0, 16, 16, 0, 1000, 3000), VertexSorting.ORTHOGRAPHIC_Z)`, pile modèle-vue `translate(0,0,-2000)` + `applyModelViewMatrix`, `new GuiGraphics(mc, mc.renderBuffers().bufferSource())`, `renderItem(stack, 0, 0)`, `flush()`, `NativeImage(64, 64, false)`, `bindTexture(getColorTextureId())`, `downloadTexture(0, false)`, `flipY()`, `asByteArray()`, puis restauration (projection, pile, `mc.getMainRenderTarget().bindWrite(true)`, `destroyBuffers`). Signatures lues par javap (`TextureTarget`, `NativeImage`, `GuiGraphics`, `RenderSystem`). Objets moddés et enchantements rendus par le moteur d'objets du jeu (reflet compris).
  - `WebStateResolver.resolve(JsonElement in, Function<JsonObject, JsonObject> item, Function<JsonElement, String> text)` → `JsonElement` : copie récursive (profondeur ≤ 64) qui remplace tout objet dont la **seule** clé est `$item` par `item.apply(contenu)` et `$text` par une chaîne `text.apply(contenu)`. Résolveur client par défaut : objet `{"id","count","icon": ItemIcons.register(pile), "name": pile.getHoverName().getString(), "tooltip": [lignes de getTooltipLines(joueur, TooltipFlag.NORMAL)], "rarity": "common|uncommon|rare|epic"}` (pile reconstruite par `ItemStack.of` avec `TagParser.parseTag(tag)` ; id inconnu → `minecraft:barrier`) ; texte : `Component.Serializer.fromJson(...).getString()`.

- [ ] **Étape 1 : tests**

```java
// ItemIconsKeyTest
@Test void hashStable()   // nbtHash("{Damage:0}") == nbtHash("{Damage:0}"), 16 caractères [0-9a-f], ≠ nbtHash("{Damage:1}")
@Test void url()          // iconUrl("create:cogwheel", null) == "mod://skyzer_beyond/icon/create/cogwheel" ; avec hash -> "?nbt=" + hash ; WebPages.isAllowed(url) vrai
// WebStateResolverTest (fonctions factices : item -> {"icon":"I:"+id}, text -> "T")
@Test void remplaceLesObjetsEtTextes()   // {"a":[{"$item":{"id":"x:y"}}],"b":{"$text":{}}} -> {"a":[{"icon":"I:x:y"}],"b":"T"}
@Test void laisseLesObjetsMixtes()       // {"$item":{…},"autre":1} inchangé
@Test void neModifiePasLEntree()
@Test void profondeurBornee()            // 70 niveaux -> IllegalArgumentException
@Test void conserveLesNull()             // {"a":null,"b":{"$item":{"id":"x:y"}}} -> {"a":null,"b":{"icon":"I:x:y"}} (un patch garde ses suppressions)
```
- [ ] **Étape 2 :** ÉCHEC. **Étape 3 :** implémenter. **Étape 4 :** SUCCÈS.
- [ ] **Étape 5 : commit** `Web client : icônes d'objets rendues en PNG avec cache, résolution des objets et textes de l'état`, puis `git push origin master`.

### Tâche 6 : Traductions des pages

**Files:**
- Create: `client/web/WebI18n.java`
- Modify: lang (clés du kit)
- Test: `src/test/java/.../client/web/WebI18nTest.java`

**Interfaces:**
- Produces :
  - `WebI18n.select(Map<String,String> english, Map<String,String> current, List<String> prefixes)` → `Map<String,String>` (pur, testé) : clés commençant par l'un des `prefixes`, valeur de la langue courante sinon de l'anglais.
  - `WebI18n.select(String screen)` → `JsonObject` (contrat, ARCHITECTURE §3.12) : envoie `skyzer_beyond.web.kit.*` + `skyzer_beyond.web.<screen>.*` + les préfixes déclarés, soit `select(anglais, courante, WebScreens.i18nPrefixes(screen))` ; charge `skyzer_beyond:lang/en_us.json` et `skyzer_beyond:lang/<code>.json` (`Minecraft.getInstance().getLanguageManager().getSelected()`) par `getResourceManager().getResourceStack(...)` (packs de ressources compris, le dernier l'emporte), cache par langue vidé au rechargement. Seul point d'entrée utilisé par `WebPageHost` pour `Kit._init`.
- Clés du kit (fr / en) : `web.kit.loading` (Chargement… / Loading…), `web.kit.close` (Fermer / Close), `web.kit.confirm` (Confirmer / Confirm), `web.kit.cancel` (Annuler / Cancel), `web.kit.search` (Rechercher… / Search…), `web.kit.page` (Page %s / %s / Page %s / %s), `web.kit.previous` (Précédent / Previous), `web.kit.next` (Suivant / Next), `web.kit.empty` (Rien à afficher / Nothing to show), `web.kit.error` (Action refusée / Action refused) ; `web.unavailable.title` (Navigateur du jeu indisponible / In-game browser unavailable), `web.unavailable.body` (Les écrans de Skyzer passent par le navigateur du jeu (MCEF). Réinstallez le pack. / Skyzer screens use the in-game browser (MCEF). Please reinstall the pack.), `web.unavailable.reason.absent|not_initialized|create_failed|load_error|no_ready`, `web.unavailable.disconnect` (Se déconnecter / Disconnect), `web.unavailable.back` (Retour / Back). Toutes préfixées `skyzer_beyond.`.

- [ ] **Étape 1 : tests** `@Test void prefixesFiltres()` (préfixes `prefixesFor("webtest", [])` : une clé `skyzer_beyond.web.comptoir.x` absente), `@Test void prefixesDeclaresEnvoyes()` (préfixes `prefixesFor("book", ["skyzer_beyond.book."])` : `skyzer_beyond.book.tab.chronicles` et `skyzer_beyond.web.kit.close` présentes, `skyzer_beyond.contracts.ui.x` absente), `@Test void replisurLAnglais()` (clé absente du français → valeur anglaise), `@Test void langueCouranteDAbord()`.
- [ ] **Étape 2 :** ÉCHEC. **Étape 3 :** implémenter. **Étape 4 :** SUCCÈS (`LangParityTest` aussi).
- [ ] **Étape 5 : commit** `Web client : chaînes des pages tirées des fichiers lang, par préfixes déclarés`, puis `git push origin master`.

### Tâche 7 : Écran web, message natif, ouverture par le serveur

**Files:**
- Create: `client/web/{WebPageHost,WebScreen,PageWebScreen,WebUnavailableScreen,WebScreenRegistry,WebScreenFactory,ClientWebPackets,ClientWebSetup}.java`, `web/WebClientConfig.java`
- Modify: `core/config/SkyzerClientConfig.java` (`WebClientConfig.define(b)`), `web/WebSetup.java` (enregistre `SkyzerClientConfig.SPEC` en `ModConfig.Type.CLIENT`, branche `ClientWebSetup` par `DistExecutor`)

**Interfaces:**
- Consumes : T1-T6.
- Produces :
  - Protocole de page (implémenté par `kit.js`, Tâche 8) — jeu → page : `Kit._init({screen, lang, i18n, init, pos})` (`i18n` = `WebI18n.select(screen)`), `Kit._state(state)`, `Kit._patch(mergePatch)` (F10), `Kit._layout({gui:{w,h}, panel:{x,y,w,h}|null, zones:[{id,x,y,w,h}]})` ; page → jeu : `{"a": action, "p": payload}` ; actions réservées `kit:ready`, `kit:focus` (`{"on": bool}`), `kit:close`, `kit:open` (`{"screen": id, …}`), `kit:log` (`{"level","msg"}`, ≤ 512 caractères, journalisé), `kit:timing`.
  - `WebPageHost` (composition) : `WebPageHost(String screen, JsonObject init, @Nullable BlockPos pos, Consumer<String> onAction…)` ; `open(int pixelW, int pixelH, double scale)` (`WebAvailability.failure()` non nul → bascule vers `WebUnavailableScreen` via `minecraft.tell`) ; `ready` reçu → `Kit._init` puis `Kit._layout` ; état reçu avant `ready` mis en attente ; `state(JsonObject)` → `WebStateResolver.resolve` puis `Kit._state` ; `patch(JsonObject)` → `WebStateResolver.resolve` (les `null` sont gardés) puis `Kit._patch`, la copie locale de l'état étant tenue à jour par `WebJsonMergePatch.apply` (un patch reçu avant `ready` est fusionné dans l'état en attente : la page reçoit alors un seul `Kit._state` complet) ; `layout(...)` ; `draw(...)` (tant que la page n'a pas peint, appelle le dessin de fond fourni par l'écran — défaut : fond natif `#0d1117` à 92 %, note BDC) ; `boolean painted()` (= `WebView.painted()`) ; `NO_READY` après 100 ticks ; `boolean pageFocused()` (dernier `kit:focus`) ; `close()` (ferme la vue, envoie `kit:close` au serveur une fois, **seulement si** `Minecraft.getInstance().getConnection() != null` : un écran ouvert sans serveur — l'accueil de M10 — n'envoie rien).
  - `abstract class WebScreen extends Screen` : `protected WebScreen(String screen, JsonObject init, @Nullable BlockPos pos)` ; `String screenId()` ; `void onState(JsonObject)` ; `void onPatch(JsonObject)` (F10 ; `HybridWebScreen` a les mêmes) ; `protected final void send(String action, JsonObject payload)` ; `protected void onPageMessage(String action, JsonObject payload)` (défaut : `C2SWebAction` au serveur) ; `protected boolean pagePainted()` (vrai après la première image de la page) ; `protected void drawUnpaintedBackground(GuiGraphics g)` (dessiné tant que `!pagePainted()` ; défaut : fond `#0d1117` à 92 %, surchargé par l'accueil de M10) ; vue plein écran (`window.getWidth/Height` en pixels réels), échelle `window.getGuiScale() * WebClientConfig.SCALE.get()` (D6) ; souris, molette, clavier et caractères relayés à la page ; Échap ferme ; `isPauseScreen()` faux ; `removed()` ferme la vue (aucune page écran fermé).
  - `final class PageWebScreen extends WebScreen` (écran par défaut).
  - `WebUnavailableScreen(@Nullable Screen parent, WebFailure reason, @Nullable Runnable disconnect)` : écran natif (titre, corps, motif traduits) ; bouton `disconnect` si fourni (cas du Sceau : se déconnecter proprement), sinon `back` vers `parent`.
  - `WebScreenRegistry.register(String screen, WebScreenFactory f)` ; `interface WebScreenFactory { Screen create(String screen, JsonObject init, @Nullable BlockPos pos); }`.
  - `ClientWebPackets.open(S2CWebOpen)` (écran non déclaré ou JSON invalide → log, rien), `state(S2CWebState)` (si l'écran courant a cet id : `WebScreen.onState` ou `HybridWebScreen.onState`), `patch(S2CWebPatch)` (même règle : `onPatch`), `close(S2CWebClose)`.
  - **Points d'extension consommés par M10 (accueil) et par la Tâche 7 bis (réglages), écrans sans serveur** — à livrer tels quels : `WebScreen.onPageMessage(String, JsonObject)` surchargeable, `WebScreen.pagePainted()`, `WebScreen.drawUnpaintedBackground(GuiGraphics)` surchargeable, `WebPageHost.painted()`, `WebPageHost.close()` dont l'envoi de `kit:close` est **gardé** par `Minecraft.getInstance().getConnection() != null` (contrat ARCHITECTURE §3.18).
  - `WebClientConfig.define(Builder)` : section `web`, `enabled` (vrai ; si faux, `WebUnavailableScreen(ABSENT)` — utile en essai), `SCALE` (`DoubleValue` 1.0, 0.5..2.0).

- [ ] **Étape 1 :** essai de fumée en GameTest impossible (client) : écrire la vérification de la Tâche 12 ; ici `./gradlew build` → ÉCHEC tant que les classes manquent.
- [ ] **Étape 2 :** implémenter.
- [ ] **Étape 3 :** `./gradlew build` vert. La preuve en jeu du message natif (`web.enabled=false` dans `run/config/skyzer_beyond-client.toml`, puis `/skz webtest`) se fait à la Tâche 12, une fois la démonstration écrite.
- [ ] **Étape 4 : commit** `Web client : écran web, hôte de page, message natif sans navigateur`, puis `git push origin master`.

### Tâche 7 bis : Écran de réglages client `settings` (§14 bis « réglages », §15)

**Files:**
- Create: `client/web/settings/{ClientSettings,ClientSetting,SettingValue,SettingsScreen,SettingsKeys}.java`, `html/settings/{index.html,settings.js,settings.css}`
- Modify: `web/WebSetup.java` (`WebScreens.declare("settings")`, préfixes par défaut seulement), `client/web/ClientWebSetup.java` (touche, bouton « Config » de la liste des mods, inscription de `web.scale`), lang
- Test: `src/test/java/.../client/web/settings/SettingValueTest.java`

**Interfaces:**
- Consumes : `WebScreen` (T7 : `onPageMessage`, `pagePainted`, écran sans serveur), `WebClientConfig.SCALE` (T7), `ForgeConfigSpec.ConfigValue.set(T)` et `save()`, `RegisterKeyMappingsEvent`, `KeyMapping(String, InputConstants.Type, int, String)`, `ConfigScreenHandler.ConfigScreenFactory(BiFunction<Minecraft, Screen, Screen>)` et `ModLoadingContext.registerExtensionPoint` (**signatures lues par javap** sur Forge 47.4.20 avant d'écrire).
- Produces (F11) :
  - `enum ClientSetting.Kind { BOOL, DOUBLE }` ; `record ClientSetting(String id, Kind kind, String labelKey, double min, double max, double step, Supplier<Object> get, Consumer<Object> set, Object def)`.
  - `ClientSettings.register(String id, ForgeConfigSpec.BooleanValue value, String labelKey)` et `register(String id, ForgeConfigSpec.DoubleValue value, double min, double max, double step, String labelKey)` (id `[a-z0-9_.]{1,48}` sinon `IllegalArgumentException`, doublon → `IllegalStateException`) ; `List<ClientSetting> all()` (ordre d'inscription). M0b inscrit `web.scale` (0.5..2.0, pas 0.05, libellé `skyzer_beyond.web.settings.option.scale`) ; **M10 inscrit `screens.loadingAnimations` et `screens.f3Cards`** (M10 Tâche 2). Tout futur réglage client s'inscrit de la même façon.
  - `SettingValue.parse(ClientSetting.Kind kind, double min, double max, double step, JsonElement v)` → `Optional<Object>` (pur) : `BOOL` → booléen JSON seulement ; `DOUBLE` → nombre JSON fini dans `[min, max]`, arrondi au pas le plus proche ; tout le reste → vide.
  - `SettingsScreen extends WebScreen` (écran `settings`, **client seul, sans serveur**, comme l'accueil de M10) : `SettingsScreen(@Nullable Screen parent)` ; état `{settings:[{id, kind, label, value, def, min, max, step}]}` (`label` traduit côté client par `Component.translatable(labelKey).getString()`, affiché par `textContent`) ; surcharge `onPageMessage` sans jamais appeler `super` : `settings.set {id, value}` → `SettingValue.parse` puis `set` + `save()` ; `settings.reset {id}` → valeur par défaut ; valeur refusée → aucun changement et message `skyzer_beyond.web.kit.error` ; après chaque changement : nouvel état passé localement à `onState` ; un changement de `web.scale` rezoome la page ouverte aussitôt (les autres écrans à leur prochain `init`). Échap ou `kit:close` → retour à `parent`.
  - Ouverture (`SettingsKeys`) : touche `key.skyzer_beyond.settings` (catégorie `key.categories.skyzer_beyond`, **non assignée** par défaut : `InputConstants.UNKNOWN`, aucun conflit) lue sur `ClientTickEvent` END par `consumeClick()` → `mc.setScreen(new SettingsScreen(mc.screen))` ; bouton « Config » de la liste des mods de Forge : `ConfigScreenFactory((mc, parent) -> new SettingsScreen(parent))` inscrit dans `ClientWebSetup`.
  - Page `html/settings/` : une ligne par réglage (case à cocher pour `BOOL`, curseur + valeur pour `DOUBLE`, bouton « Valeur par défaut »), kit M0b, `Kit.el` seulement.
- Clés (fr / en) : `skyzer_beyond.web.settings.title` (Réglages de Skyzer / Skyzer settings), `.reset` (Valeur par défaut / Default value), `.saved` (Enregistré / Saved), `.option.scale` (Échelle des pages / Page scale) ; `key.skyzer_beyond.settings` (Réglages de Skyzer / Skyzer settings), `key.categories.skyzer_beyond` (Skyzer Adventure Beyond, les deux langues).

- [ ] **Étape 1 : `SettingValueTest`**

```java
@Test void booleen()          // BOOL : true -> true ; 1, "true", JsonNull -> vide
@Test void bornes()           // DOUBLE 0.5..2.0 pas 0.05 : 1.0 -> 1.0 ; 0.49, 2.01, NaN, Infinity, "1.0" -> vide
@Test void arrondiAuPas()     // 1.03 -> 1.05 ; 1.02 -> 1.0 (tolérance 1e-9)
@Test void idInvalideRefuse() // ClientSettings.register("Web Scale", …) -> IllegalArgumentException ; même id deux fois -> IllegalStateException
```
- [ ] **Étape 2 :** `./gradlew test --tests '*SettingValueTest'` → ÉCHEC. **Étape 3 :** implémenter. **Étape 4 :** SUCCÈS ; `./gradlew build` vert (`WebResourcesTest` couvre la page `settings`). L'essai en jeu est fait à la Tâche 12.
- [ ] **Étape 5 : commit** `Web client : écran de réglages client (échelle des pages, réglages inscrits par les systèmes)`, puis `git push origin master`.

### Tâche 8 : Kit de pages à la DA, Cinzel, gardes des ressources

**Files:**
- Create: `html/kit/{kit.css,kit.js,avatar.js,frames.css,img/hex.svg,img/rule.svg}`, `html/kit/fonts/{cinzel-wght.ttf,ofl.txt}`
- Test: `src/test/java/.../client/web/WebResourcesTest.java`

**Interfaces:**
- Produces (`kit.js`, objet global `Kit`) : `Kit.onInit(fn)`, `Kit.onState(fn)`, `Kit.onPatch(fn)` (F10 : `fn(patch, state)`), `Kit.state` (dernier état complet), `Kit._patch(patch)` (`Kit.state = Kit._applyPatch(Kit.state, patch)`, puis chaque `onPatch` ; si aucun `onPatch` n'est inscrit, les `onState` reçoivent l'état fusionné), `Kit._applyPatch(state, patch)` (RFC 7386, **même algorithme** que `web.WebJsonMergePatch`, avec un commentaire qui y renvoie ; tableaux remplacés, `null` supprime), `Kit.onLayout(fn)`, `Kit.send(action, payload)` (par `window.skyzerQuery({request, onSuccess, onFailure})` ; adresse finissant par `#mock` → console + `Kit.mock`), `Kit.t(key, ...args)` (`%s` et `%n$s`), `Kit.el(tag, attrs, ...children)` (enfants chaîne → `textContent` ; attributs `on*`, `href`, `src` hors `mod:`/`data:` refusés), `Kit.icon(item)` (`<img>` dont `src` = `item.icon`, `alt` = `item.name`), `Kit.i18nDom(root)` (remplit `[data-i18n]` par `textContent`, `[data-i18n-placeholder]`), `Kit.key(e)` (lit `e.keyCode`, jamais `e.key`), `Kit.zones()` (crée / place les `.kit-zone[data-zone]`), signal `kit:focus` émis à `focusin`/`focusout` d'un champ, `kit:ready` envoyé à `DOMContentLoaded`, menu contextuel bloqué, `window.open` neutralisé, clic sur un lien externe bloqué.
- `kit.css` : variables de la palette (Global Constraints), `@font-face` Cinzel (`mod://skyzer_beyond/kit/fonts/cinzel-wght.ttf`), classes `.kit-frame` (fond `#0d1117` 92 %, bordure 1 px `#21262d`, losanges dorés aux coins), `.kit-title` (Cinzel, capitales, `letter-spacing: .2em`, filet doré dessous), `.kit-rule` (double filet doré terminé par un losange), `.kit-hex` (hexagone double, point doré), `.kit-btn` + `.seve` (confirmer) / `.engrenage` (acheter, payer) / `.danger` (annuler) avec lueur au survol, `.kit-price` (`#fbbf24` suivi de `⟡`), `.kit-input`, `.kit-tabs`, `.kit-pager`, `.kit-card`, `.kit-zone` (cadre de case 18 px, fond transparent), `.kit-gradient` (dégradé signature, réservé aux titres forts).
- `kit/avatar.js` (F12, chargé par les pages qui affichent un joueur, après `kit.js`) : `Kit.renderAvatar(avatar, size)` → élément DOM pour un objet `{uuid, frame, name}` (forme produite par `contracts.profile.AvatarJson.of`, M8) : `uuid` validé par `/^[0-9a-f]{32}$/` (tirets retirés et minuscules d'abord ; invalide → `null`, rien n'est créé) ; construction **par `document.createElement` seulement** (`div.avatar-frame` > `img.avatar` dont `src` = `mod://skyzer_beyond/avatar/<uuid>.png`, `alt` et `title` = `name` par propriété, jamais `innerHTML`) ; `frame` n'est ajouté comme classe `frame-<id>` **que s'il figure dans `Kit.AVATAR_FRAMES`** (liste blanche ; M0b la crée avec `"none"`, M8 y ajoute ses cadres), sinon cadre par défaut ; `size` borné à 16..256 px.
- `kit/frames.css` (F12) : `.avatar-frame` (cadre de base à la DA : bordure `#21262d`, losange doré `#c9850a`), `img.avatar` (`image-rendering: pixelated`, carré, `object-fit: contain`) ; M8 y ajoute une règle `.avatar-frame.frame-<id>` par cadre de `CosmeticService`, et la même liste dans `Kit.AVATAR_FRAMES`.
- Cinzel (D5) : **demander l'accord de Killian** pour télécharger depuis le dépôt officiel Google Fonts (`https://github.com/google/fonts/tree/main/ofl/cinzel`, fichiers `Cinzel[wght].ttf` ≈ 100-200 Kio et `OFL.txt`), dans un dossier vide du scratchpad ; lire `OFL.txt` en entier (doit être « SIL Open Font License, Version 1.1 ») ; copier sous les noms `cinzel-wght.ttf` et `ofl.txt` (noms en minuscules imposés par `WebPages`).
- Chaque page HTML commence par la balise CSP de D7, charge `../kit/kit.css` et `../kit/kit.js`.

- [ ] **Étape 1 : écrire `WebResourcesTest`** (lit `System.getProperty("skyzer.mainResources") + "/assets/skyzer_beyond/html"` ; `build.gradle`, bloc `tasks.named('test')` : ajouter `systemProperty 'skyzer.mainJava', file('src/main/java').absolutePath`) :

```java
@Test void cheminsEnMinusculesEtExtensionsPermises() // texte : html js css json txt svg ; binaire : png ttf woff2 ogg ; rien d'autre
@Test void chaquePageACetteCsp()                     // chaque .html contient la balise CSP exacte de D7 hors commentaire
@Test void aucuneAdresseExterne()                    // aucun "http:", "https:", "//" en début d'URL (src=, href=, url(, @import) dans html/js/css
@Test void aucunInnerHtml()                          // aucun "innerHTML", "outerHTML", "insertAdjacentHTML", "document.write", "eval(", "new Function", "setTimeout(\"" dans les .js et .html
@Test void aucunTexteEnDur()                         // dans <body>, aucun nœud texte non blanc (hors <script>/<style>)
@Test void clesI18nExistantes()                      // chaque data-i18n / data-i18n-placeholder / Kit.t('…') / t('…') littéral existe dans en_us et fr_fr
@Test void clesCouvertesParLesPrefixesDeLEcran()     // pour chaque dossier html/<écran>/ (hors kit/) : chaque clé référencée par ses .html/.js
                                                     // (data-i18n, data-i18n-placeholder, Kit.t('…'), t('…')) commence par un préfixe de
                                                     // WebScreens.prefixesFor(<écran>, préfixes déclarés) ; les préfixes déclarés sont lus dans les sources
                                                     // (System.getProperty("skyzer.mainJava") : appels WebScreens.declare("<id>", "<préfixe>"…)) ;
                                                     // dossier sans déclaration, ou declare(...) aux arguments non littéraux -> échec qui nomme le fichier ;
                                                     // html/kit/ : préfixe skyzer_beyond.web.kit. seulement
@Test void lePontLitKeyCode()                        // kit.js contient "keyCode" et pas ".key ===" / ".key=="
@Test void avatarSansInjection()                     // kit/avatar.js : contient "createElement" et la regex /^[0-9a-f]{32}$/, aucun innerHTML (déjà couvert) ;
                                                     // chaque classe "frame-<id>" de frames.css figure dans Kit.AVATAR_FRAMES d'avatar.js et inversement
@Test void licenceDeLaPolice()                       // kit/fonts/ofl.txt contient "SIL OPEN FONT LICENSE Version 1.1" (casse ignorée)
```
- [ ] **Étape 2 :** ÉCHEC. **Étape 3 :** écrire le kit et obtenir la police. **Étape 4 :** SUCCÈS.
- [ ] **Étape 5 :** ouvrir `html/webtest/index.html#mock` (Tâche 10) dans un navigateur de bureau pour l'aperçu ; capture fournie à Killian avec la page de démonstration (validation de la DA, **bloquante** pour la Tâche 12).
- [ ] **Étape 6 : commit** `Web : kit de pages à la DA Skyzer, police Cinzel (OFL), gardes des ressources`, puis `git push origin master`.

### Tâche 9 : Écrans hybrides (vraies cases + page)

**Files:**
- Create: `web/{HybridMenu,WebSlotZone,HybridMenus}.java`, `client/web/HybridWebScreen.java`
- Test: `src/test/java/.../web/WebSlotZoneTest.java` ; GameTest `lesZonesCouvrentToutesLesCases` (dans `WebGameTests`, Tâche 10)

**Interfaces:**
- Produces :
  - `record WebSlotZone(String id, int x, int y, int columns, int rows)` : `x, y` = coin haut gauche du cadre de la première case (= `slot.x - 1`, `slot.y - 1`), cases de 18 × 18 ; `int width()` = `columns * 18`, `height()` = `rows * 18`, `boolean contains(int slotX, int slotY)`.
  - `interface HybridMenu { String webScreen(); int panelWidth(); int panelHeight(); List<WebSlotZone> zones(); }` (implémentée par l'`AbstractContainerMenu`).
  - `HybridMenus.uncoveredSlots(AbstractContainerMenu m)` → cases dont `(x, y)` n'est dans aucune zone (si `m` est un `HybridMenu`).
  - `abstract class HybridWebScreen<M extends AbstractContainerMenu & HybridMenu> extends AbstractContainerScreen<M>` : `imageWidth/Height` = `panelWidth/Height` ; un `WebPageHost` plein écran dessiné dans `renderBg` ; `renderLabels` vide (titres dans la page) ; puis cases, objets, objet porté et infobulles par le jeu ; `Kit._layout` envoyé à chaque `init` (redimensionnement compris) avec `panel = (leftPos, topPos, imageWidth, imageHeight)` et chaque zone en coordonnées d'interface (D6 : divisées par `web.scale`). Routage : clic, glisser, relâchement et molette vont au conteneur si le point est dans une zone **ou** si l'appui a commencé dans une zone **ou** si `isQuickCrafting` ; sinon à la page. `hasClickedOutside` = hors du rectangle du panneau (jeter un objet porté). Clavier : si `pageFocused()` → page ; sinon Échap / touche d'inventaire ferment, le reste au conteneur (échange 1-9, jeter, touches de JEI). Maj+clic, glisser-déposer et JEI restent ceux d'`AbstractContainerScreen`.

- [ ] **Étape 1 : `WebSlotZoneTest`** : `new WebSlotZone("inv", 7, 83, 9, 3)` : `width() == 162`, `height() == 54`, `contains(8, 84)` vrai, `contains(152, 120)` vrai, `contains(170, 84)` faux ; colonnes ou lignes ≤ 0 → `IllegalArgumentException`.
- [ ] **Étape 2 :** ÉCHEC. **Étape 3 :** implémenter. **Étape 4 :** SUCCÈS.
- [ ] **Étape 5 : commit** `Web : écrans hybrides, cases Minecraft réelles dans une page MCEF`, puis `git push origin master`.

### Tâche 10 : Démonstration `/skz webtest` (staff)

**Files:**
- Create: `web/demo/{WebTestContent,WebTestCommand,WebTestMenu,WebTestActions}.java`, `client/web/demo/WebTestHybridScreen.java`, `html/webtest/{index.html,webtest.js,webtest.css}`, `html/webtest_hybrid/{index.html,webtest_hybrid.js}`
- Modify: lang (`skyzer_beyond.web.webtest.*`, `skyzer_beyond.web.webtest_hybrid.*`, `container.skyzer_beyond.webtest`), `WebGameTests`

**Interfaces:**
- Consumes : `SkzRoot.literal()`, `Perms.command`, `WebNet`, `WebActionRouter`, `WebJson`, `ModRegistries.MENUS`, `Guard.shortString`.
- Produces :
  - `/skz webtest` → `WebNet.open(p, "webtest", init, null)` ; `/skz webtest hybrid` → `WebNet.openMenu(...)` ; `/skz webtest name <texte…>` (chaîne gloutonne) fixe le « nom hostile » affiché ; `/skz webtest unavailable` envoie au client un paquet de démonstration (`S2CWebOpen` de l'écran réservé `webtest_unavailable`, que `ClientWebPackets` traduit en `WebUnavailableScreen(null, ABSENT, () -> log "webtest : déconnexion demandée")`) ; `requires(Perms.command("skz.webtest", false))`.
  - État `webtest` : `{"counter": n, "lastEcho": "…", "hostileName": "<script>alert(1)</script><img src=x onerror=\"Kit.send('pwned')\">", "items": [WebJson.item(...) ×4], "title": WebJson.text(Texts.tr("web.webtest.server_title"))}` ; objets : épée en diamant Tranchant V renommée, `minecraft:diamond`, `create:cogwheel`, `botania:mana_pearl` (ids à vérifier dans `<instance>\.pourclaude\dumpcontent\` avant d'écrire).
  - Actions (`WebTestActions`) : `ping` → `counter++`, `WebNet.patch(p, "webtest", {"counter": n})` (F10 : la démonstration prouve le circuit des différences) ; `echo` (`{"text"}`, `Guard.shortString(text, 256)`) → log `[skyzer_beyond] webtest echo: {}` + `WebNet.patch(p, "webtest", {"lastEcho": text})` ; `selftest` (`{"fetch":"blocked|allowed","img":"blocked|allowed","csp":n,"timing":ms}`) → log ; `pwned` → log `ERROR` (ne doit **jamais** arriver : preuve négative du critère 39).
  - Page `webtest` : titre Cinzel (`Kit.t`), champ texte (accents) + bouton « Écho », champ numérique (pavé), compteur + bouton « Ping », liste des 4 icônes avec nom et infobulle, nom hostile affiché par `textContent`, panneau d'autotest (tentative `fetch("https://example.com")`, `<img src="https://example.com/x.png">` créée par script, compte des événements `securitypolicyviolation`) qui envoie `selftest`, temps d'ouverture affiché.
  - `WebTestMenu implements HybridMenu` (`MenuType` `webtest` par `IForgeMenuType.create`) : panneau 176 × 166, tampon 3 × 3 (`SimpleContainer(9)`) cases en (62, 17), inventaire (8, 84), barre (8, 142) ; zones `buffer` (61, 16, 3, 3), `inventory` (7, 83, 9, 3), `hotbar` (7, 141, 9, 1) ; `quickMoveStack` tampon ↔ inventaire ; `removed()` → `clearContainer(player, tampon)` (rien ne disparaît, rien ne se double).
  - `WebTestHybridScreen extends HybridWebScreen<WebTestMenu>` enregistré par `MenuScreens.register` dans `FMLClientSetupEvent.enqueueWork`.

- [ ] **Étape 1 : GameTests** (dans `WebGameTests`)

```java
@GameTest void lesZonesCouvrentToutesLesCases(GameTestHelper h)   // HybridMenus.uncoveredSlots(new WebTestMenu(0, inventaire d'un TestPlayers)) vide
@GameTest void fermerLeMenuRendLesObjets(GameTestHelper h)        // 5 diamants dans le tampon, menu.removed(p) -> 5 diamants dans l'inventaire, tampon vide
@GameTest void echoRefuseUnTexteTropLong(GameTestHelper h)        // 257 caractères -> lastEcho inchangé
```
- [ ] **Étape 2 :** ÉCHEC. **Étape 3 :** implémenter (pages en `Kit.el`, aucun `innerHTML`). **Étape 4 :** `./gradlew build` vert, `runGameTestServer` (verrou) → `All N required tests passed` (N = précédent + 3).
- [ ] **Étape 5 : commit** `Web : écran de démonstration /skz webtest, simple et hybride`, puis `git push origin master`.

### Tâche 11 : Essais qui tranchent D1, D2, D3, D7

Lancements `runClient` selon `docs/LANCER.md` (verrou, fin estimée +45 min, rappel). Chaque résultat noté tel quel dans le rapport et `tasks/todo.md`.

- [ ] **Essai A (D3, touches).** Clavier AZERTY. Dans le champ texte : taper `Éclat à 12,50 €, ça va ? ùÀ`, puis 3 × Retour arrière, ← ←, Suppr, Début, Fin ; dans le champ numérique au **pavé** : `1234.5`, Entrée. Critère : la ligne `webtest echo:` du log vaut exactement le texte attendu (`Éclat à 12,50 €, ça va` après les effacements prévus, à écrire avant l'essai) et le numérique `1234.5`. Réussi → garder D3. Échoué → suite planifiée de D3 (édition par `kit.js`), puis rejouer l'essai.
- [ ] **Essai B (D2, 300 ms).** 10 ouvertures de `/skz webtest` (fermer entre chaque) ; relever les 10 lignes `écran webtest visible en N ms`. Critère : médiane ≤ 300 et maximum ≤ 450. Réussi → un navigateur par écran. Échoué → implémenter `WebViewPool` (D2), remesurer, rapporter.
- [ ] **Essai C (D1, schéma).** Les 4 icônes s'affichent (capture), le log contient `[skyzer_beyond]` pour chaque rendu d'icône une seule fois (deuxième ouverture : aucun nouveau rendu), et aucun `Resource … NOT found!` de `ModScheme` pour `skyzer_beyond`. Dans la copie du pack (WebDisplays présent) : le minePad de WebDisplays ouvre toujours `mod://webdisplays/main.html`. Échoué → suite planifiée de D1.
- [ ] **Essai D (D7, CSP).** Avec la CSP sans `'unsafe-inline'` pour les scripts : le compteur `ping` et l'état arrivent dans la page (les appels `Kit._state` du jeu marchent). Échoué → suite planifiée de D7.

### Tâche 12 : Vérification en jeu des critères 37-40, Embeddium + Oculus, échelle

Préalable : validation de la DA du kit par Killian (Tâche 8, étape 5).

- [ ] **Étape 1 : shaders en développement.** `gradle.properties` : `embeddium_file=908741:5681725`, `oculus_file=581495:6020952` (lus dans `minecraftinstance.json` du pack le 2026-12-09) ; `build.gradle` : avec `-PwithShaders`, `runtimeOnly fg.deobf(curse('embeddium', embeddium_file))` et `curse('oculus', oculus_file)` ; copier `ComplementaryReimagined_r5.10.1.zip` de `<instance>\shaderpacks\` vers `run/shaderpacks/` (hors git). Commit `Lancements : -PwithShaders charge Embeddium et Oculus`.
- [ ] **Étape 2 :** `runServer` + `runClient -PwithShaders` (verrou, +60 min), shader activé.
  - **37** : `/skz webtest` s'ouvre en page MCEF ; saisie de l'essai A rejouée sous shaders ; preuve : lignes `webtest echo:` + capture.
  - **38** : `/skz webtest hybrid` : Maj+clic d'une pile de l'inventaire vers le tampon et retour ; glisser-déposer (répartition clic gauche maintenu) sur 3 cases ; survol d'un objet + `R` → recettes JEI ; preuve : captures avant/après.
  - **39** : `/skz webtest name </div><script>Kit.send('pwned')</script><b onmouseover=alert(1)>x` → affiché comme texte ; aucune ligne `pwned` au log ; capture.
  - **40** : panneau d'autotest : `fetch` et image externes `blocked`, compteur CSP > 0 ; log de `selftest` ; en plus, Moniteur de ressources Windows (onglet Réseau, processus `jcef_helper` / `java`) pendant 60 s page ouverte : aucune connexion hors celle du `.sha256` de MCEF au démarrage (note BDC) ; relever ce qui est vu.
  - Échelle : `guiScale` 1, 2, 3, 4 et auto, fenêtres 854 × 480 et 1920 × 1080 : texte net, zones de cases alignées sur les cases (capture zoomée par réglage) ; redimensionner écran hybride ouvert → réalignement.
  - Différences (F10) : 5 × « Ping » → le compteur de la page suit (1 à 5) sans rechargement, le reste (nom hostile, icônes, écho) reste affiché ; preuve : capture et, au journal `debug` du canal `web` (une ligne par paquet émis), aucun `S2CWebState` après l'ouverture, cinq `S2CWebPatch`.
  - Réglages (Tâche 7 bis) : assigner la touche « Réglages de Skyzer » (Options → Commandes) et l'appuyer → écran `settings` ; Mods → Skyzer Adventure Beyond → Config → même écran ; échelle des pages 1.0 → 1.5 → la page se rezoome aussitôt ; `run/config/skyzer_beyond-client.toml` contient `scale = 1.5` ; client relancé → valeur gardée ; « Valeur par défaut » → 1.0. Captures.
  - Message natif : `web.enabled=false` → `/skz webtest` affiche `WebUnavailableScreen` avec « Retour » ; `/skz webtest unavailable` affiche la variante « Se déconnecter » (clic → ligne `[skyzer_beyond] webtest : déconnexion demandée`, sans déconnecter) ; captures.
- [ ] **Étape 3 :** vider le verrou, prévenir la suivante de la file.

### Tâche 13 : Mesures §17 (MCEF)

- [ ] **Étape 1 :** ouverture : médiane et maximum de l'essai B (et, sous shaders, 10 ouvertures de plus).
- [ ] **Étape 2 :** navigateurs fermés : après fermeture de l'écran, ligne `[skyzer_beyond] navigateurs actifs : 0` (`McefHooks.liveViews()` journalisé à chaque fermeture).
- [ ] **Étape 3 :** coût d'affichage : méthode de la note BDC « Sans plafond d'images le bruit de mesure… » (sans plafond ni synchro verticale, 90 s de stabilisation, 3 passes ; images par seconde avant / page ouverte / après) ; écrire chaque passe telle quelle.
- [ ] **Étape 4 :** icônes : temps du premier rendu et d'une requête servie par le cache (log), nombre de rendus pour 3 ouvertures (attendu : 4).

### Tâche 14 : Suivi, leçons, base de connaissances, commit

- [ ] **Étape 1 :** `tasks/todo.md` : cocher « M0b Socle MCEF », résultats des essais A-D et décisions retenues ; rappel aux plans d'écrans : déclarer l'écran **et ses préfixes de clés** (`WebScreens.declare("<id>", "skyzer_beyond.<système>.…")`, littéraux), pages dans `html/<écran>/`, clés `skyzer_beyond.web.<écran>.*` ou sous un préfixe déclaré, état complet à l'ouverture puis `WebNet.patch`, réglages client par `ClientSettings.register`, rejouer 37/38.
- [ ] **Étape 2 :** `tasks/lessons.md` : pièges rencontrés.
- [ ] **Étape 3 :** `D:\BDC\Minecraft\MCEF et navigateur\` : compléter les notes existantes ou en créer (chercher d'abord ; `Conventions.md` ; `verifier.py`) pour ce qui est général et prouvé : remplacement de la fabrique `mod` avec délégation à `ModScheme`, effet de la traduction des touches, CSP et `executeJavaScript`, rendu d'objets en PNG hors écran.
- [ ] **Étape 4 :** `git status`, `git diff`, commit des seuls fichiers modifiés `M0b : suivi, essais et mesures`, puis `git push origin master` (sortie du push citée au rapport).

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Tous les écrans du mod en pages MCEF 2.1.6 (§14 bis Principe) | T7, T9 (socle) ; pages : plans de chaque système |
| Restent natifs : chargement, HUD, F3, toasts, rendus dans le monde (§14 bis) | hors socle (M10, M4, M11…) ; rien de ce plan ne les touche |
| MCEF obligatoire sans repli ; message natif minimal « réinstallez le pack » (§14 bis) | T4 (`WebAvailability`), T7 (`WebUnavailableScreen`), T12 |
| Pour le Sceau : se déconnecter proprement depuis ce message (§14 bis) | T7 (paramètre `disconnect`) ; appel par M1 |
| Écrans avec cases hybrides : vraies cases, glisser-déposer, Maj+clic, JEI, page autour, zones alignées (§14 bis) | T9, T10, T12 (critère 38) |
| `WebView` sans type MCEF, implémentation dans `client/web/mcef/` (§14 bis Architecture) | T4, `IsolationTest` |
| Pages locales `mod://skyzer_beyond/` dans `assets/skyzer_beyond/html/`, aucune URL externe ni ressource distante, navigation refusée (§14 bis) | T2, T4 (`SkyzerSchemeFactory`, `onAddressChange`), T8 (`WebResourcesTest`), T12 (critère 40) |
| Pont page → jeu : JSON validé côté client puis serveur qui décide (§14 bis) | T1, T2, T4 |
| Jeu → page : JSON échappé, jamais de concaténation (§14 bis) | T2 (`WebScript`), T8 (`textContent`), T12 (critère 39) |
| Icônes d'objets rendues côté client (enchantements, modèles de mods), servies par `mod://`, cache (§14 bis) | T5, T4, T11-C |
| Tête et cadre de profil des joueurs dans les pages (socle pour §11.4 cosmétiques, §9.1 trade, Panthéon) | T2 (`Route.Avatar`, `routeAvatar`), T4 (`AvatarResourceHandler`, `WebAvatars`), T8 (`avatar.js`, `frames.css`) ; fournisseur M8 |
| Pages sans framework lourd [proposé, appliqué] (§14 bis) | T8 (D4) |
| Kit commun : cadres, boutons, palette, Cinzel embarquée, `LORE_ET_DA.md` (§14 bis) | T8 |
| Traductions depuis les fichiers `lang`, pas de texte en dur (§14 bis) | T1 (`WebScreens.declare` avec préfixes), T6 (`WebI18n.select(screen)`), T8 (`aucunTexteEnDur`, `clesI18nExistantes`, `clesCouvertesParLesPrefixesDeLEcran`) |
| Un navigateur par écran, fermé à la fermeture, aucune page écran fermé (§14 bis, §17) | T7 (`removed`), T11-B (D2), T13 |
| Piège : code GLFW, pavé numérique, Retour arrière, Entrée ; lire `keyCode` (§14 bis) | T3, T4, T8, T11-A |
| Piège : zoom par hôte remis à chaque ouverture (§14 bis) | T4 (`onLoadStart`/`onLoadEnd`) |
| Piège : fermeture depuis un rappel CEF par `Minecraft.tell` (§14 bis) | T4 |
| Piège : routeur posé avant le premier navigateur (§14 bis) | T4 (`McefHooks.install` avant `createImmediately`) |
| Piège : texture existante avant la première peinture (§14 bis) | T4 (`onPaint`), T7 (fond natif) |
| Piège : `skip-download=true`, `.sha256` interrogé (§14 bis) | déjà dans `build.gradle` (`ensureMcefSkipDownload`) ; T12 (critère 40) |
| Développement : Chromium copié dans `run` (§14 bis) | déjà dans `build.gradle` (`prepareMcefLibraries`) |
| Page visible en moins de 300 ms, mesurée (§14 bis) | T4 (`OpenTimings`), T11-B, T13 |
| Saisie clavier complète (mot de passe, recherche, montants, accents) (§14 bis) | T3, T11-A, T12 (37) |
| Embeddium + Oculus avec shaders, échelle auto / HiDPI (§14 bis, §16) | T12 (étapes 1-2) |
| Cinzel : licence OFL vérifiée avant de l'embarquer (§13.4) | T8 (D5, `licenceDeLaPolice`) |
| Paquet client validé côté serveur (§16) | T1 (`WebActionRouter`, `RateLimiter`, `WebSessions`) |
| Séparation client / serveur (§16) | `IsolationTest` (T4), paquet `web` sans classe client |
| `SimpleChannel` par système, version (§16) | T1 (canal `web`, version `1`) |
| Envoi de différences plutôt que d'états complets (§16) | T1 (`WebNet.patch`, `WebJsonMergePatch`), T7 (`WebPageHost.patch`), T8 (`Kit._patch`, `Kit._applyPatch`), T10 (démonstration), T12 |
| Écran « réglages » en page MCEF (§14 bis, Principe) | T7 bis (`SettingsScreen`, touche, bouton Config), T12 |
| Échelle des GUI dans le TOML client (§15) | T7 (`WebClientConfig`, F8), T7 bis (réglage `web.scale` modifiable en jeu) ; animations de chargement et F3 : M10 (inscrits dans `ClientSettings`) |
| MCEF : navigateur seulement écran ouvert, icônes rendues une fois et en cache (§17) | T5, T7, T13 |
| Critère 37 | T12 (démonstration) ; chaque plan pour ses écrans |
| Critère 38 | T12 (démonstration) ; chaque plan hybride pour ses écrans |
| Critère 39 | T10, T12 ; rejoué par M6 sur un vrai nom d'Étal |
| Critère 40 | T8, T12 |
| Socle MCEF dans M0 (§19) | ce plan |
| `tasks/todo.md`, `lessons.md`, BDC, commit puis `git push origin master` (§0.4) | chaque tâche ; T14 |
