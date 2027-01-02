# Cahier des charges — Skyzer Adventure Beyond Mod

> **Validé par Killian le 2026-12-09.**
>
> Rédigé le 2026-12-09 avec Killian (JLSkyzer). Destiné à la session qui va **créer le mod** : il doit se
> suffire à lui-même. Les décisions prises avec Killian sont marquées **[décidé]** ; les choix laissés au
> développeur sont marqués **[à toi]** ; les propositions de la rédaction que Killian n'a pas tranchées sont
> marquées **[proposé]** (les appliquer sauf raison contraire, et le signaler).

---

## 0. Contexte à lire avant de commencer

### 0.1 Le modpack
- Instance CurseForge : `C:\Users\killi\curseforge\minecraft\Instances\Skyzer Adventure V2`
  (dépôt git `https://github.com/JLSkyzer/Skyzer-Adventure-V2`, branche `main`).
- **Minecraft 1.20.1, Forge 47.4.20** (lu dans `minecraftinstance.json`), Java 17, ~323 mods.
- À lire dans l'instance :
  - `CLAUDE.md` — règles de l'instance.
  - `docs/LORE_ET_DA.md` — **lore et direction artistique validés par Killian**. Tous les noms, couleurs,
    formes et styles de GUI du mod en découlent.
  - `docs/ANALYSE_ET_PROPOSITIONS.md` — état du pack, doublons, recettes cassées, risques serveur.
  - `.pourclaude/dumpcontent/<modid>/{item,block,recipe,tags,loottable,entities,biome,dimension}.json` —
    export des registres du pack (commande `/dumpcontent` de `kubejs/server_scripts/dumpcontent.js`).
    Utile pour tester le générateur de Contrats. Peut dater : regénérer au besoin.
  - `branding/background_4k.svg`, `branding/title.svg`, `branding/logo_128x128.svg`, `banner.svg` — sources
    graphiques à décliner.
- Mods du pack avec lesquels le mod cohabite ou s'intègre : **AE2 15.4.12** (+ae2wtlib, Applied Mekanistics,
  AE2 Crafting Tree), **Sophisticated Storage / Backpacks**, **OC2R 2.2.13** (OpenComputers II Reimagined),
  **FTB Teams / FTB Chunks**, **Lootr**, **Waystones**, **Corpse**, **Create 6.0.8** (+~20 addons),
  **Mekanism 10.4.16**, **Immersive Engineering**, **Botania**, **Ad Astra 1.15.21**, **TaCZ**, **CustomNPCs**
  (portage non officiel, fragile), **KubeJS 2001.6.5**, **Embeddium 0.3.31 + Oculus 1.8.0**, **JEI 15.75**, **Jade**.
- Aucun mod de quêtes, d'économie, de shop, de login ni d'essentials n'est installé : pas de doublon à gérer.
  FTB Quests a été retiré ; ses 17 chapitres orphelins (`config/ftbquests/`) **ne seront pas importés** [décidé].

### 0.2 Le futur serveur
- Serveur **en mode offline** (« crack ») [décidé], pas planifié tout de suite. Conséquences :
  - l'UUID d'un joueur est dérivé de son pseudo, **casse comprise** (`Steve` ≠ `steve`) ;
  - **la connexion n'est pas chiffrée** (le chiffrement de Minecraft n'existe qu'en mode online) ;
  - n'importe qui peut prendre n'importe quel pseudo : d'où le login.
- **PvP partout** [décidé] : tout ce qui touche à l'argent et aux objets doit résister aux abus.
- Le mod doit **aussi marcher en solo** ; le login n'est actif que sur un serveur dédié en mode offline [décidé].
- Hébergement : serveur loué chez un **hébergeur, connexion directe** [décidé] — pas de proxy ni de tunnel, le
  serveur voit la vraie IP des joueurs (sessions, limite de comptes et bans par IP fiables). Ne pas supposer le
  mini PC de Killian.
- Distribution : **un launcher maison plus tard** [décidé]. CurseForge ne sert qu'à gérer le catalogue de mods
  de l'instance : **ignorer ses règles de modpack**. Le launcher livrera le mod, son jar de service et
  `config/fml.toml`.

### 0.2 bis Décisions de production
- **Visuels** [décidé] : l'agent du mod crée lui-même textures et modèles (blocs, objets, Messager, Vigie 3D,
  pièces et billets, fragments, livre, toasts, **mobs, Gardiens, fusée tier 5, reliques**) **avec Blockbench** (serveur MCP Blockbench et skills
  `blockbench-*` disponibles), à la DA de `docs/LORE_ET_DA.md`. Killian valide et peut les remplacer.
- **Équilibrage** [décidé : moteur seul] : le mod livre les mécanismes et des fichiers de config **vides ou
  d'exemple** (quelques articles, un kit, une récompense). Remplir le catalogue, les prix, les récompenses de
  Contrats, les kits, les paliers de réputation et les récompenses de connexion est le travail de Killian.
- **Erinium Rank Renewed** [décidé] : l'agent du mod **peut le modifier** si son API manque de quelque chose
  (ex. préfixe ou titre par joueur), proprement, dans son dépôt (`D:\Mods Minecraft\erinium_rank_renewed`,
  ses propres `CLAUDE.md` et conventions), avec une version mineure et une republication sur
  `maven.eriniumlab.com`.
- **Comptoir sans staff (solo, serveur neuf)** [décidé le 2026-12-09] : réglé par le **spawn**, posé
  automatiquement dans tout monde (§14 quater). Il contient le Comptoir et 4 Bornes : chaque monde a donc son
  Comptoir dès la création, sans staff. Si le spawn est désactivé dans la config, un opérateur pose le Comptoir
  lui-même. Pas de Comptoir « endormi » dans les ruines.
- **Interfaces** [décidé] : **tous les écrans du mod passent par MCEF** (navigateur Chromium dans le jeu), sans
  repli natif ; voir §14 bis.
- **Contenu de monde** [décidé] : le mod n'est pas qu'un mod de systèmes. Il ajoute ressources, Ruines,
  Sentinelles, faune, montures, mini-boss, 3 Gardiens + boss final, la Fusion, une fusée Ad Astra tier 5, un
  nouveau système solaire (planète Cité Figée + sa lune + stations) et des reliques ; voir §14 ter.

### 0.3 Projets de référence (lire, ne pas copier aveuglément)
- `D:\Mods Minecraft\erinium_rank_renewed` — **dépendance obligatoire** (rangs et permissions, mod de Killian).
  Doc : `docs/api.fr.md`, `docs/permissions.fr.md`, `docs/getting-started.fr.md`.
- `D:\Mods Minecraft\OneForAllSurvival` — Forge 1.20.1, même auteur. Montre comment faire :
  - l'écran de chargement anticipé : jar de service séparé `ImmediateWindowProvider`
    (`src/earlywindow/java/dev/oneforallsurvival/earlywindow/LostIslandWindow.java`, tâche `earlyWindowJar`
    dans `build.gradle`, `config/fml.toml` → `earlyWindowProvider = "lostisland"`), relayé par
    `client/loading/LostIslandLoadingOverlay.java` ;
  - l'écran d'accueil : `client/title/TitleEvents.java` (`ScreenEvent.Opening`, remplace le `TitleScreen` de
    classe exacte) ;
  - le F3 : `client/debug/DebugHud.java` (`CustomizeGuiOverlayEvent.DebugText` en priorité `LOWEST`, vide les
    listes et dessine ses cartes) ;
  - ses pièges : `tasks/lessons.md` (état GL `GL_UNPACK_SKIP_ROWS`, vieux jar earlywindow resté dans `run/mods`…).
  - **le navigateur MCEF** : `src/main/java/dev/oneforallsurvival/client/web/` — interface `WebView` sans type
    MCEF, implémentation isolée dans `client/web/mcef/` (`McefWebView`, `McefHooks`, `McefProbe`), pages locales
    `mod://oneforallsurvival/` servies depuis `assets/oneforallsurvival/html/` (`WebPages` refuse tout autre
    chemin), pont page → jeu `WebBridge` / `WebMessage`, scripts jeu → page construits par `WebScript` (jamais par
    concaténation), `WebAvailability` (MCEF présent et prêt ?). Côté build : `build.gradle` (`mcef_version`,
    `-PwithMcef`, tâches `prepareMcefLibraries` / `ensureMcefSkipDownload` qui copient Chromium et posent
    `skip-download=true`).
  - Différence voulue : **pas de rendu Blender / 3D**, des animations de **calques d'images**.
- `D:\Mods Minecraft\skyzerfusioncore` — ancien mod du pack **en 1.12.2** : aucun code réutilisable, mais le
  schéma JSON des quêtes (`quest_system_data_structures.json`), la maquette d'interface
  (`quest_system_mockup.html`) et `cahier des charges/Quest System - Cahier des Charges.md` sont de bonnes
  références d'UX. **Ne pas reprendre** son serveur web embarqué.

### 0.4 Règles de travail (rappel de `C:\Users\killi\.claude\CLAUDE.md`)
- Lire `tasks/lessons.md` et `tasks/todo.md` du projet à chaque session ; les créer (chantier multi-étapes).
- **Lancer Minecraft (client, serveur, GameTests) uniquement par le lanceur commun**
  (`D:\verrou-minecraft\lancer-minecraft.ps1`, règles dans `D:\verrou-minecraft\REGLES.md`). Plusieurs sessions lancent le jeu sur ce PC.
- Base de connaissances `D:\BDC` : la consulter avant de deviner une API Forge 47. Notes directement utiles :
  - `Minecraft\Mixin, ModLauncher et chargement\Sous Forge 47 un jar du dossier mods peut remplacer la fenêtre de chargement anticipée par earlyWindowProvider.md`
  - `Minecraft\Rendu et OpenGL\Sous Forge 47 on remplace le texte du F3 en vidant les listes de CustomizeGuiOverlayEvent.DebugText en priorité LOWEST.md`
  - `Minecraft\Client, serveur et réseau\Sous Forge 47 un paquet de connexion d'un SimpleChannel retient le joueur jusqu'à ce que le client y réponde.md`
  - `Minecraft\Client, serveur et réseau\Sous Minecraft 1.20.1, un serveur qui refuse un client pendant la connexion doit cesser de lire et différer la fermeture, sinon le client perd le motif.md`
  - `Minecraft\Client, serveur et réseau\Sur Minecraft 1.20.1 GameProfileCache.get(String) invente un profil pour un nom inconnu et le mémorise.md`
  - `Minecraft\Inventaires et recettes\Sous Minecraft 1.20.1 écrire une SavedData qui garde des objets sortis d'inventaires sans les playerdata de leurs propriétaires les double après un arrêt brutal.md`
  - `Minecraft\Inventaires et recettes\Sur Minecraft 1.20.1 Inventory.add en mode créatif détruit ce qui ne rentre pas.md`
  - `Minecraft\Événements et API Forge\Sur Minecraft 1.20.1 getBlockState sur un chunk absent le charge, voire le génère, dans le tick.md`
  - `Minecraft\Événements et API Forge\Sur Forge 47 un mod garde un chunk par ForgeChunkManager et valide ses tickets au démarrage.md`
  - `Minecraft\Mods tiers et modpacks\Le faux joueur du déployeur de Create rend l'UUID du joueur qui a posé le déployeur.md`
  - `Minecraft\Mods tiers et modpacks\Lootr 0.7.35 réécrit ses conteneurs à chaque rechargement, leur NBT ne fait pas un aller-retour exact.md`
  - `Minecraft\Client, serveur et réseau\Sur Minecraft 1.20.1 une DataSlot est envoyée au client sur 16 bits signés.md`
- Commit + push après chaque étape vérifiée ; un mod Forge ne se valide pas à la compilation seule.

---

## 1. Objectif

Donner au modpack **son propre mod** : le socle d'un serveur offline (sécurité des comptes, économie,
commerce, commandes, modération) et un **gameplay de long terme propre au pack**, habillé du lore Skyzer
(les joueurs, les « Éveillés », ressuscitent la civilisation Skyzer, voir `docs/LORE_ET_DA.md`).

Critère de réussite global : un serveur peut ouvrir avec ce mod sans autre plugin d'administration, un
joueur a chaque jour une raison de se connecter (Contrats, récompense de connexion, marché, Codex), et le lore
existe **dans le monde** (Ruines, Gardiens, Fusion, voyage vers la Cité Figée) avec une fin à atteindre.

---

## 2. Identité technique

| Élément | Valeur |
|---|---|
| Nom | **Skyzer Adventure Beyond** [décidé] |
| `mod_id` | `skyzer_beyond` [décidé] |
| Dossier projet | `D:\Mods Minecraft\skyzer_adventure_beyond\` [décidé] (ce fichier y est) |
| Package racine | `fr.eriniumgroup.skyzer` [décidé] |
| Minecraft / Forge | 1.20.1 / 47.4.x — compiler contre la version du pack (47.4.20) ou une version 47.4 inférieure ou égale |
| Java / mappings | 17 / `official` |
| Build | ForgeGradle 6, MDK Forge ; daemon Gradle comme chez Killian (`org.gradle.daemon=false`) |
| Diffusion | **Réservé au pack** [décidé], distribué par le launcher maison : pas de publication CurseForge/Modrinth, pas d'API publique à stabiliser |
| Licence | All Rights Reserved par défaut [proposé] (mod privé du pack) |
| Langues | `en_us.json` + `fr_fr.json`, **tout** texte visible passe par une clé de traduction |
| Jars produits | `skyzer_beyond-<ver>.jar` (le mod) + `skyzer_beyond-earlywindow-<ver>.jar` (jar de service de l'écran de chargement, voir §13) |

### 2.1 Dépendances
| Mod | Type | Usage |
|---|---|---|
| Erinium Rank Renewed ≥ 1.0.1 (API 1.1.0) | **obligatoire** | toutes les permissions (`RankAPI.hasPermission`, `PermissionKey`) |
| ~~FTB Teams~~ | retirée | remplacée par les **Équipages** (`CAHIER_EQUIPAGES_DOMAINES.md`, E3) ; FTB Teams et FTB Chunks quittent le pack en M21 |
| ~~AE2~~ | retirée | hors du pack depuis le 2026-12-26 ; la Vigie lit l'Entrepôt (`CAHIER_ENTREPOT.md` S10) et le code AE2 est supprimé |
| OC2R | optionnelle | périphérique des terminaux (§7.6) |
| Lootr | aucune (compat) | les fragments du Codex passent par des loot modifiers globaux, qui marchent avec Lootr |
| **Erinium MCEF 1.1.0** (`erinium_mcef`, notre fork de MCEF 2.1.6) | **obligatoire côté client** | tous les écrans (§14 bis). Remplace l'officiel, incompatible avec lui. Source `M:\srv\projet\erinium-mcef` ; Gradle : Maven local, sinon les Releases du dépôt. Le serveur dédié n'en a pas besoin : `side="CLIENT"` dans `mods.toml` |
| **Ad Astra 1.15.21** | **obligatoire** | fusée tier 5, système solaire Skyzer, planète, lune, stations (§14 ter) |
| **Botania** (1.20.1-456) | **obligatoire** | entrée de mana du Noyau de Fusion |
| **Create 6.0.8** | **obligatoire** | entrée de rotation du Noyau de Fusion, recettes |
| **Curios 5.14.1** | **obligatoire** | emplacements des reliques |

Erinium Rank Renewed : `maven { url 'https://maven.eriniumlab.com/releases'; content { includeGroup 'fr.eriniumgroup' } }`
puis `implementation fg.deobf('fr.eriniumgroup:erinium_rank_renewed:1.0.1')`, et la dépendance dans `mods.toml`.
**Il n'est pas encore dans le pack** : l'y ajouter avec le mod.

Une dépendance optionnelle ne doit jamais faire planter le chargement quand le mod est absent : classes
d'intégration isolées, chargées derrière `ModList.get().isLoaded(...)`.

---

## 3. Périmètre

### 3.1 Dans le périmètre (v1)
1. **Sceau** — login / mot de passe (§4)
2. **Économie** — Éclats physiques et numériques, Bornes (ATM), `/pay`, journal (§5)
3. **Commandes essentials** joueur et staff, kits, journal des actions (§6)
4. **Comptoir** (admin shop physique), **Messagers** (drones), **terminaux** d'achat et d'expédition manuels et
   automatiques, améliorations de Messager (§7)
5. **Marché vivant** (prix de rachat dynamiques) (§8)
6. **Échanges entre joueurs** : trade, Étal + annuaire, ordres d'achat, Relais postal (courrier) (§9)
7. **Chroniques** — quêtes principales avec éditeur en jeu (§10)
8. **Contrats** journaliers / hebdomadaires générés + **réputation des trois Ordres** (§11)
9. **Codex des Skyzer** et **récompense de connexion** (§12)
10. **Écrans hors jeu** : chargement animé, accueil, F3 (§13)
11. **Vigie** — émetteur de redstone selon le stock (§14), et **l'Entrepôt** à robots (`CAHIER_ENTREPOT.md`)
12. **Interfaces MCEF** pour tous les écrans (§14 bis)
13. **Contenu de monde** : ressources, Ruines, Sentinelles, faune, montures, mini-boss, Gardiens, boss final,
    Fusion, fusée tier 5, système Skyzer (planète, lune, stations), reliques (§14 ter)
14. **Équipages** — équipes, Caisse commune, rangs, alliances (`CAHIER_EQUIPAGES_DOMAINES.md`, E3)
15. **Domaines** — terrain protégé, entretien, améliorations, Parcelles (même document, E4 à E7)

### 3.2 Hors périmètre (v1)
- Grands Ouvrages / objectifs communautaires (proposé, **refusé** par Killian)
- Import des chapitres FTB Quests existants [décidé : on repart de zéro]
- Contrats de type « production machine » (non retenus)
- Messagers attaquables ou interceptables [décidé : intouchables]
- Taxes sur les échanges entre joueurs (Étal, ordres, trade) [décidé : aucune] — seule `/pay` garde une taxe
  configurable, à 0 % par défaut
- Achat à distance depuis l'annuaire des Étals [décidé : sur place]
- Verrouillage dur des machines / dimensions par Acte [décidé : Actes guidés, pas bloquants]
- Retour arrière (rollback) des actions journalisées : la v1 **consulte** seulement
- Base de données externe (MySQL), lien Discord, site web
- Publication publique, API pour d'autres mods
- Écran de chargement en rendu 3D
- Repli natif des écrans quand MCEF n'est pas disponible [décidé : MCEF obligatoire]
- Le soleil du système Skyzer n'est pas visitable [décidé]

---

## 4. Sceau (login)

### 4.1 Comportement [décidé sauf mention]
- Actif uniquement si le serveur est dédié **et** `online-mode=false` (config pour forcer on/off).
- À la première connexion : écran GUI **« Sceau »** à la DA du pack, choix du mot de passe + confirmation.
  Ensuite : saisie du mot de passe. Champ masqué. Pas de commandes `/login` `/register` en chat.
- **Session** : pas de mot de passe si même IP **et** reconnexion dans les 12 h (configurable).
- **Mot de passe oublié** : reset par le staff (`/seal reset <joueur>`), qui reçoit un code à lui donner ; le joueur en rechoisit un au
  prochain login.
- **Comptes par IP** : 3 au maximum par défaut, 0 = illimité, contournable par permission staff.
- **Pseudo verrouillé** [proposé, indispensable en offline] : un pseudo enregistré ne peut pas être pris avec
  une autre casse (`steve` refusé si `Steve` existe) ; pseudos invalides refusés (`[A-Za-z0-9_]{3,16}`).
- Anti-force brute [proposé] : 5 essais puis déconnexion ; verrou IP progressif (1 min, 5 min, 30 min) ;
  délai maximum pour se connecter (config, 60 s) puis déconnexion.
- Changer son mot de passe : depuis le menu du jeu (bouton dans l'écran Échap ou `/seal password`, qui ouvre le GUI).

### 4.2 Tant que le joueur n'est pas authentifié
Rien ne doit être possible : ni bouger, ni voir son inventaire, ni être vu, ni subir de dégâts, ni
exécuter de commande, ni chatter, ni interagir, ni ramasser. Ses données (inventaire, position) ne doivent
pas être exposées à un usurpateur.

### 4.3 Deux architectures possibles [à toi, après un essai]
- **A. Pendant la phase de connexion** (préférée si elle tient) : paquet de connexion d'un `SimpleChannel`
  (`NetworkDirection.LOGIN_TO_CLIENT`) — le serveur n'achève pas la connexion avant la réponse du client
  (note BDC citée en §0.4). Le joueur **n'entre jamais dans le monde** sans être authentifié : rien à
  geler. À vérifier : le délai maximum de la phase de connexion vanilla (le serveur coupe un client trop
  long à se connecter) face au temps de saisie humain, et la possibilité d'afficher un écran pendant cette
  phase côté client.
- **B. Dans le monde, en « limbe »** : le joueur entre, mais est immobilisé, invisible, invulnérable,
  aveugle, inventaire masqué (sauvegardé à part et rendu après), commandes et chat bloqués, jusqu'à
  authentification. Plus classique (façon AuthMe) mais beaucoup de fuites possibles (mods qui lisent
  l'inventaire, Jade, minimap, voice chat…).

### 4.4 Sécurité du secret
- **La connexion n'est pas chiffrée en offline** : le mot de passe ne doit jamais circuler en clair à chaque
  connexion. Exiger un échange défi-réponse (sel + nonce envoyés par le serveur ; le client répond avec une
  preuve dérivée) ou SRP-6a [à toi]. À l'inscription, le vérifieur circule une fois : l'accepter en le
  documentant.
- Stockage : dérivation lente (PBKDF2-HMAC-SHA256 du JDK, ≥ 210 000 itérations, sel aléatoire par compte),
  jamais de mot de passe en clair ni réversible, jamais dans les logs.
- Fichier des comptes dans le monde (`<monde>/skyzer_beyond/sceau/accounts.json` ou `SavedData`), écriture atomique.

### 4.5 Permissions
`skyzer_beyond.sceau.bypass_ip_limit`, `skyzer_beyond.command.seal.reset`, `skyzer_beyond.command.seal.unregister`, `skyzer_beyond.command.seal.info`.

---

## 5. Économie — les Éclats (⟡)

### 5.1 Monnaie [décidé]
- Une seule monnaie, l'**Éclat**, avec **2 décimales**. Stockage en **entier long de centimes** (jamais de
  `double`), affichage `1 234,50 ⟡` (fr) / `1,234.50 ⟡` (en).
- Deux formes : **physique** (objets) et **numérique** (solde du compte).
- Objets : **pièces + billets-cristaux** [décidé]. Proposition de coupures [proposé] : pièces 0,10 / 0,50 / 1 /
  5 / 10 / 50, billets 100 / 500 / 1 000. Les objets sont fixes ; leur **valeur** est configurable.
- Mort : **le solde ne bouge pas** ; les objets monnaie de l'inventaire tombent comme le reste (Corpse) [décidé].
  En PvP partout, porter de l'argent physique est donc un risque assumé.
- Faux-monnayage : les objets monnaie n'ont **aucune recette** et ne sortent que du système (Borne, récompenses).
  Les retirer des tables de loot de tout autre mod n'est pas nécessaire, mais vérifier qu'aucun mod (KubeJS,
  Create, duplicateurs de Mekanism, AE2) ne permet de les dupliquer [à toi : liste noire de duplication si un
  mod en offre une].

### 5.2 Borne du Réseau (ATM) [décidé : craftable par les joueurs]
- Bloc **fabriqué par les joueurs** (recette au niveau Create early/mid [proposé]).
- GUI : solde, déposer (glisser des pièces/billets, ou « tout déposer »), retirer (montant → coupures
  optimales), virement vers un joueur, historique paginé des 50 dernières opérations.
- Protégée : seuls le propriétaire et le staff la cassent (§9.6). Tout joueur peut l'utiliser.

### 5.3 Commandes
- `/balance [joueur]`, `/pay <joueur> <montant>` (taxe configurable, défaut 0 %, détruite), `/baltop`.
- Staff : `/eco give|take|set <joueur> <montant>`, `/eco history <joueur>`.

### 5.4 Journal des transactions [proposé, obligatoire en pratique]
Toute variation de solde écrit une ligne : horodatage, type (`PAY`, `SHOP_BUY`, `SHOP_SELL`, `ETAL`, `ORDER`,
`TRADE`, `DEPOSIT`, `WITHDRAW`, `REWARD`, `ADMIN`, `FEE`, `TAX`), joueurs, montant, solde après, référence
(id de commande, d'Étal…). Fichiers par jour, ajout seul. Sert aux litiges et à repérer les duplications.

### 5.5 Règles d'intégrité
- Une opération qui touche argent **et** objets est **atomique** : on retire puis on crédite dans le même tick
  serveur, ou rien. Pas d'état intermédiaire écrit sur disque où l'argent existe deux fois.
- Les objets « en transit » (Messagers, trade, ordres, courrier) vivent dans une `SavedData` **et nulle part
  ailleurs** (voir la note BDC sur la duplication après arrêt brutal).
- Tout est décidé **côté serveur** ; le client n'envoie que des intentions (« acheter l'article X × 3 »), jamais
  des prix ni des soldes.

---

## 6. Commandes essentials et modération [décidé : tous les groupes]

Toutes les commandes passent par des nœuds `skyzer_beyond.command.<nom>` vérifiés avec Erinium Rank
(l'absence de nœud donne le comportement par défaut indiqué). Les valeurs typées (nombre de homes, délais)
sont des `PermissionKey` enregistrées pour apparaître dans `/rank`. Vérifier dans `docs/permissions.fr.md`
d'Erinium comment ses wrappers Brigadier nomment les commandes d'un mod tiers et rester cohérent avec.

### 6.1 Joueurs
| Groupe | Commandes |
|---|---|
| Téléportation | `/home [nom]`, `/sethome [nom]`, `/delhome`, `/homes` (nombre max = `skyzer_beyond.home.max`, int), `/spawn`, `/warp <nom>`, `/warps`, `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny`, `/back`, `/rtp` |
| Communication | `/msg`, `/r`, `/ignore`, `/mail` (Relais postal §9.5), `/nick` (couleurs selon permission) |
| Utilitaires | `/hat`, `/craft`, `/enderchest`, `/trash`, `/near`, `/seen`, `/playtime` |
| Kits | `/kit <nom>`, `/kits` (délai et permission par kit, kit de départ automatique) |

Règles de téléportation [décidé] : **3 s immobile** (annulé si on bouge ou subit un dégât), **cooldown**
configurable par commande, contournables par permission. `/rtp` : rayon min/max et dimensions autorisées
configurables, jamais dans un Domaine ni dans un liquide. Waystones reste dans le pack (voyage
joueur) ; `/warp` sert aux lieux du serveur [décidé].

### 6.2 Staff
| Groupe | Commandes |
|---|---|
| Modération | `/mute [durée] [motif]`, `/tempban`, `/ban`, `/unban`, `/kick`, `/warn`, historique `/sanctions <joueur>`, `/freeze` |
| Inspection | `/invsee`, `/ecsee`, `/vanish`, `/god`, `/fly`, `/heal`, `/feed` |
| Gestion monde | `/setspawn`, `/setwarp`, `/delwarp`, `/broadcast`, `/sudo` |
| Journal des actions | `/skz inspect` (mode clic pour voir l'historique d'un bloc), `/skz lookup <joueur|rayon|durée|action>` |

Les bans passent par le pseudo **et** l'IP (option), puisque l'UUID offline dépend du pseudo.

### 6.3 Journal des actions (type CoreProtect, consultation seule) [décidé]
- Actions journalisées : bloc posé, bloc cassé, conteneur ouvert, objets pris / déposés dans un conteneur,
  explosion (cause), mort d'un joueur (tueur), commande staff exécutée.
- Écriture **asynchrone**, par lots, fichiers par dimension et par jour, index par région ; aucune écriture
  disque dans le tick.
- Purge configurable (défaut 30 jours).
- Taille et coût mesurés avant d'annoncer la fonction terminée (objectif : < 0,5 ms par tick en moyenne
  avec 20 joueurs actifs — à mesurer, pas à supposer).

---

## 7. Comptoir, Messagers et terminaux

### 7.1 Le Comptoir skyzéen (admin shop)
- Bloc posé **par le staff uniquement** (permission), **incassable** pour tout autre (dureté infinie,
  résistance aux explosions, refus des cassages par machine, déployeur Create, foreuses, etc.).
- Ouvert sur place, il donne le magasin **en achat direct** (objets dans l'inventaire, pas de Messager).
- Plusieurs Comptoirs peuvent exister ; ils partagent le même catalogue.
- **GUI « style Amazon »** [décidé], habillée de la DA (voir `docs/LORE_ET_DA.md`) :
  ```
  ┌───────────────────────────────────────────────────────────────┐
  │ ⬡ COMPTOIR SKYZÉEN   [ rechercher…            🔍]   ⟡ 1 250,00 │
  ├────────────┬──────────────────────────────────────────────────┤
  │ Catégories │ [icône] Lingot de fer    [icône] Cuivre ×64      │
  │ ▸ Matériaux│  2,50 ⟡  ▲              12,00 ⟡  ▼  stock 340   │
  │ ▸ Magie    │ [icône] …                [icône] …               │
  │ ▸ Tech     │                                                  │
  │ ▸ Espace   │            ◂ 1 2 3 ▸                             │
  ├────────────┴──────────────────────────────────────────────────┤
  │ Onglets : Acheter | Vendre | Panier (3) | Mes commandes        │
  └───────────────────────────────────────────────────────────────┘
  ```
  Fiche produit au clic (description, quantité, total, frais de port, réputation requise), panier,
  historique des commandes, tri (prix, nom, tendance). Flèches ▲▼ = tendance du marché vivant (§8).

### 7.2 Catalogue [décidé : éditeur en jeu + JSON]
- Fichiers JSON dans `config/skyzer_beyond/shop/` (versionnés avec le pack) : catégories, articles.
- Article : objet (id + NBT optionnel, correspondance stricte ou id seul), prix d'achat (ou désactivé), prix
  de rachat (ou désactivé), stock optionnel, limite par joueur et par jour optionnelle [décidé : stock
  optionnel], réputation requise auprès d'un Ordre (§11.4), catégorie, ordre d'affichage.
- Éditeur en jeu pour le staff : glisser un objet, régler les champs, enregistrer → JSON réécrit et
  rechargé. `/skz shop reload` recharge les fichiers édités à la main.
- Objets endommagés ou enchantés refusés au rachat sauf article qui le prévoit.

### 7.3 Les Messagers (drones)
**Principe [décidé]** : quand un joueur commande depuis un terminal, un Messager part du terminal, va au
Comptoir le plus proche, et revient. Il est **intouchable** et doit fonctionner **même à travers des chunks
non chargés**.

**Exigence technique [proposé, fortement recommandé]** : ne **jamais** forcer le chargement des chunks
survolés. Le trajet est **simulé** : le serveur garde dans une `SavedData` l'état de chaque vol (origine,
destination, heure de départ, durée, phase, cargaison) et calcule la position à partir du temps. La partie
visible est **cosmétique** : soit une entité qui n'existe que dans les chunks déjà chargés, soit (plus léger)
un rendu côté client à partir de la trajectoire envoyée aux joueurs proches [à toi]. Le résultat d'un vol ne
dépend jamais de la présence de joueurs ni du chargement des chunks.

- Durée [décidé] : distance / vitesse (blocs/s, améliorable), **plafonnée** par une durée maximale configurable.
- Inter-dimension [décidé] : Comptoir de la même dimension en priorité ; sinon le plus proche dans une autre
  dimension, avec **temps et frais supplémentaires** configurables (par paire de dimensions ou forfait).
  Visuellement, le Messager disparaît dans un éclat et réapparaît.
- Frais de port [décidé] : fixe + par distance, configurables, détruits (puits de monnaie).
- Nombre de Messagers par terminal [décidé] : **1**, +1 par amélioration « Essaim » (maximum configurable).
  Un terminal sans Messager disponible met la commande en file.
- Capacité de soute de base [proposé] : 9 piles ; une commande plus grosse part en plusieurs voyages.
- Améliorations [décidé : drones améliorables] (objets à insérer dans le terminal, recettes Create puis
  Mekanism [proposé]) : Vitesse I-III, Soute I-III, Essaim, Saut dimensionnel (réduit la pénalité inter-dimension).
- Le Messager survit à un redémarrage serveur : le vol reprend où il en était (le temps continue à courir
  pendant l'arrêt, ou se fige — [à toi], le documenter).
- Si le Comptoir visé disparaît pendant le vol : redirection vers le plus proche, sinon retour et remboursement.
- Si le terminal d'origine disparaît : la cargaison et l'argent sont envoyés au **Relais postal** du propriétaire (§9.5).

### 7.4 Statut du Messager (dans les deux terminaux) [décidé]
- Parti depuis (durée)
- Coordonnées approximatives (arrondies à ±16 blocs) et dimension
- Phase **ALLER** : distance restante jusqu'au Comptoir, temps restant
- Phase **RETOUR** : distance restante jusqu'au terminal, temps restant
- Plus [proposé] : contenu de la soute, Comptoir visé, barre de progression

### 7.5 Terminaux joueurs
| Terminal | Manuel | Automatique |
|---|---|---|
| **De commande** (achat) | Ouvre le catalogue ; le joueur paie (prix + port) ; le Messager rapporte les objets dans le tampon du terminal | Le joueur configure une liste d'articles + quantités ; à chaque **déclenchement**, le terminal achète et dépose dans le stockage collé (ou le câble de transport) |
| **D'expédition** (vente) | Le joueur dépose des objets du catalogue de rachat et envoie le Messager | Tire les objets d'un stockage collé ; envoie le Messager **dès que possible** ou quand **un objet** ou **le total** atteint X (config du terminal) |

- Déclenchement des terminaux auto [décidé] : signal **redstone** (front montant ou niveau, au choix), stockage
  (seuil), ou **ordinateur OC2R**.
- Stockages : par la capability Forge `IItemHandler` du bloc voisin (couvre coffres, Sophisticated Storage,
  interface AE2, tiroirs, routeurs, convoyeurs) [décidé].
- Énergie [décidé] : les variantes **automatiques** consomment de la **FE** (capacité, coût par trajet
  configurables) ; les manuelles non.
- Le prix de vente est fixé **à l'arrivée au Comptoir** (marché vivant, §8) ; le solde est crédité à ce moment.
- Paiement des achats auto sur le compte du **propriétaire** du terminal ; solde insuffisant = achat annulé,
  statut « solde insuffisant », aucun Messager ne part.
- Un seul Messager à la fois par emplacement (on attend son retour) [décidé], sauf Essaim.
- Protection : seuls le propriétaire et le staff cassent ou configurent un terminal (§9.6).

### 7.6 Périphérique OC2R [décidé : dépendance optionnelle]
Méthodes [proposé] : `getCatalog()`, `getBalance()`, `buy(item, count)`, `sell()`, `getDroneStatus()`,
`getQueue()`. Charge seulement si OC2R est présent. Attention : `oc2rnet.dll` est natif Windows, un serveur
Linux peut ne pas avoir le réseau OC2R (voir `docs/ANALYSE_ET_PROPOSITIONS.md`).

---

## 8. Marché vivant [décidé]

- Les **deux prix** du Comptoir bougent [décidé le 2027-01-02, avec « zéro limite » d'achat et de vente] ; le staff fixe les prix de base.
- Le prix d'**achat** **monte** avec le volume acheté par tout le serveur : `(ref + volume) / ref`, plafond réglable (défaut 500 %
  [proposé]), puis redescend avec le temps. Chaque objet se paie à son propre cours, devis et paiement identiques ; une commande
  annulée efface son effet. L'achat n'est jamais sous le prix de base, le rachat jamais au-dessus : acheter puis revendre perd toujours.
- Chaque article a un multiplicateur de rachat qui **baisse** avec le volume vendu par tout le serveur sur une
  fenêtre glissante, et **remonte** lentement avec le temps. Plancher configurable (défaut 30 % [proposé]).
- Paramètres par article ou globaux : volume de référence (au besoin un autre pour l'achat), vitesse de récupération, plancher,
  plafond d'achat, désactivation.
- La tendance (▲ ▼ =) est visible dans le catalogue ; `/skz market <objet>` donne l'historique au staff.
- Objectif : empêcher qu'une ferme automatique (terminal d'expédition auto) crée de l'argent sans limite.

---

## 9. Échanges entre joueurs

### 9.1 Trade [décidé : à distance]
- `/trade <joueur>` ou clic accroupi sur un joueur ; portée configurable (défaut : partout, même dimension ou non).
- Fenêtre à deux colonnes, Éclats inclus (montant), **double validation** ; toute modification d'une offre
  annule les validations et impose un délai de 3 s avant de pouvoir revalider.
- Les objets proposés sont retenus côté serveur pendant l'échange ; déconnexion, mort ou fermeture = tout
  revient à son propriétaire.
- Aucune taxe [décidé].

### 9.2 Étal (distributeur de vente)
- Bloc craftable, posé par un joueur, **lié** à un stockage collé ou à un réseau via un câble de transport
  (capability `IItemHandler` d'une face choisie) [décidé].
- Le propriétaire définit des offres : objet (id + NBT optionnel), lot, prix par lot. Le stock affiché est lu
  dans le stockage lié.
- Les acheteurs achètent **sur place** en cliquant l'Étal [décidé] ; l'argent va au propriétaire même
  hors ligne ; ses ventes sont notifiées à la connexion et via le Relais postal.
- **Annuaire global** [décidé] : `/stalls` (et onglet dans le livre) — recherche par objet, prix, propriétaire,
  coordonnées et dimension. Pas d'achat à distance.
- Variante d'achat [proposé, si simple] : l'Étal peut aussi **racheter** (le propriétaire paie, les objets vont
  dans son stockage). Sinon les ordres d'achat (§9.3) couvrent ce besoin.
- Aucune taxe [décidé].
- **Jamais au spawn** [décidé le 2026-12-09] : un Étal se pose à la base du joueur. Sa pose est refusée
  dans toute zone protégée (spawn et futures zones), même pour un porteur de `skyzer_beyond.spawn.bypass`.
  Le spawn ne contient aucun Étal ni emplacement de location.

### 9.3 Ordres d'achat [décidé]
- « J'achète N × objet à P ⟡ l'unité » : la somme totale est **bloquée** à la création.
- N'importe quel joueur honore l'ordre en tout ou en partie depuis le GUI des ordres (livre, Borne, `/orders`) ;
  il est payé immédiatement, les objets partent au Relais postal de l'acheteur.
- Annulation : la somme restante revient à l'acheteur. Expiration configurable (défaut 7 jours).
- Aucune taxe [décidé].

### 9.4 Récapitulatif des canaux
| Canal | Où | À distance | Taxe |
|---|---|---|---|
| `/pay` | partout | oui | configurable, défaut 0 % |
| Trade | partout | oui | non |
| Étal | sur place | annuaire en lecture | non |
| Ordre d'achat | GUI | oui | non |
| Comptoir | sur place / terminal | via Messager | frais de port |

### 9.5 Relais postal (courrier) [décidé]
- Boîte personnelle accessible par `/mail` et par un bloc **Relais postal** craftable.
- Reçoit : messages entre joueurs, objets (ordres d'achat, terminal détruit, récompenses quand l'inventaire est
  plein, livraisons), notifications de vente.
- Capacité configurable ; les objets ne disparaissent jamais sans action du joueur (pas d'expiration des objets par défaut).
- Notification à la connexion (« 3 courriers »).

### 9.6 Protection des blocs du mod [décidé : propriétaire + staff]
Étal, terminaux, Borne, Relais postal : cassables et configurables seulement par leur propriétaire et le staff
(permission), **quelle que soit la zone**, en plus des Domaines. Les explosions, machines et faux
joueurs (déployeur Create, BlockBreaker…) ne les cassent pas. Le Comptoir n'est cassable que par le staff.

---

## 10. Chroniques (quêtes principales)

### 10.1 Fonctionnement [décidé]
- Équivalent de FTB Quests. Progression **par Équipage** (un joueur seul est sa propre équipe ; règles d'arrivée et de départ : E3.6) ;
  récompenses **par joueur** (chacun réclame la sienne).
- **Éditeur en jeu** pour le staff : canvas zoomable, déplacement des quêtes, liens de dépendance tracés à la
  souris, formes et couleurs, édition des objectifs et récompenses, sélecteur d'objets avec recherche.
- **Contenu écrit de zéro** [décidé], rangé par **Actes** (I. L'Éveil de la Sève, II. Le Règne de l'Engrenage,
  III. La Fusion des Étoiles) ; **guidé, pas bloquant** : aucun mod ni dimension n'est verrouillé.
- Le contenu (quêtes) n'est pas l'objet de ce cahier des charges : le mod fournit le moteur, l'éditeur et un
  chapitre d'introduction de démonstration ; l'écriture des chapitres est un chantier de contenu séparé.

### 10.2 Modèle [proposé]
- Définitions dans `config/skyzer_beyond/chronicles/` (versionnées avec le pack) : `chapters/<id>/chapter.json`,
  `chapters/<id>/quests/<id>.json`, `reward_tables/<id>.json`. S'inspirer du schéma de
  `skyzerfusioncore/quest_system_data_structures.json` (groupes, chapitres, positions, formes, dépendances
  ET / OU, quêtes cachées tant que verrouillées, répétables avec délai).
- Progression dans le monde (`SavedData`).
- Objectifs : posséder / livrer un objet (id, tag, NBT), crafter, tuer (entité, tag), visiter biome /
  dimension / structure, poser / casser, obtenir un advancement, atteindre un niveau d'XP, case à cocher,
  objectif « commande » (déclenché par `/skz chronicles complete`, pour KubeJS ou CustomNPCs).
- Récompenses : objets, table de loot aléatoire, Éclats, XP, réputation d'un Ordre, fragment du Codex,
  commande serveur, titre.
- GUI joueur : livre « Chroniques » (objet de départ + touche), onglets Chroniques / Contrats / Ordres /
  Codex / Annuaire des Étals / Courrier [proposé : le livre est le hub du joueur].
- Notification (toast) à l'achèvement, à la DA.

---

## 11. Contrats et réputation des trois Ordres

### 11.1 Contrats [décidé]
- **3 contrats par jour et 3 par semaine** et par joueur : un par Ordre (Sève, Engrenage, Étoiles).
- **Tirés pour chaque joueur**, adaptés à sa progression (Acte atteint dans les Chroniques).
- **Reroll** : 1 gratuit par jour, puis payant (prix croissant, configurable).
- Types d'objectifs : **récolte / livraison** (obtenir ou apporter X objets), **chasse** (tuer X d'un type ;
  pool de boss séparé), **exploration** (visiter un biome, une dimension, une structure).
- Récompenses : Éclats, XP, réputation, et objets d'un **pool configuré par le serveur** [décidé].
- Réinitialisation : quotidienne et hebdomadaire à une heure configurable (fuseau du serveur).
- Consultables dans le livre et sur un bloc décoratif **Tableau des Contrats** posé au spawn [décidé].

### 11.2 Générateur — validation des cibles [décidé, détail proposé]
Au démarrage du serveur (et à `/skz contracts rebuild`), construire et mettre en cache les pools valides :
- **Listes noires** configurables : objets, blocs, entités, biomes, structures, **mods entiers**, tags, et
  motifs (regex) sur l'id.
- **Mots interdits** dans l'id ou le nom : `creative`, `debug`, `admin`, `command`, `barrier`, `structure_void`,
  `spawn_egg`, `infinite`, `test`, `dummy`… (liste configurable).
- **Objet obtenable** : calcul en point fixe — un objet est obtenable s'il sort d'une table de loot de bloc,
  d'entité ou de coffre, de la pêche, d'un échange de villageois, ou d'une recette (tous types : atelier,
  four, Create, Mekanism…) dont tous les ingrédients sont obtenables. Les recettes cassées (ingrédient
  inconnu, tag vide : il y en a des centaines dans le pack, voir `docs/ANALYSE_ET_PROPOSITIONS.md`) ne comptent pas.
- **Mob trouvable** : apparaît naturellement dans un biome **réellement généré** par une dimension autorisée,
  ou sort d'un spawner de structure, ou est invoqué à partir d'objets obtenables (boss).
- **Biome trouvable** : présent dans la source de biomes d'une dimension autorisée.
- **Dimension** : liste blanche configurable (la détection automatique d'accessibilité est peu fiable).
- **Structure** : présente dans les `structure_set` d'une dimension autorisée.
- Difficulté : quantité demandée selon la profondeur de recette / la rareté (valeurs par défaut +
  surcharges par objet ou par mod) ; Acte de l'objet déduit d'une table mod → Acte configurable.
- Montant des récompenses : **réglé par la config** (barème par Ordre, type d'objectif et difficulté), pas
  par une valeur économique calculée de chaque objet [décidé : moteur seul].
- Un rapport `/skz contracts report` liste les pools et les exclusions, pour que le staff vérifie.
- Test : utiliser `.pourclaude/dumpcontent/` pour écrire des tests unitaires du filtre hors jeu.

### 11.3 Réputation des trois Ordres [décidé]
- Réputation par joueur et par Ordre, avec paliers (noms et seuils configurables, ex. Inconnu → Allié → Gardien).
- Gagnée surtout par les Contrats, aussi par des quêtes des Chroniques.
- Débloque : articles du Comptoir réservés (§7.2), titres, cosmétiques.

### 11.4 Titres et cosmétiques
- Titres affichés dans le chat / TAB : Erinium Rank gère déjà préfixes et suffixes par rang via
  `PlayerEvent.NameFormat`. Si son API ne permet pas un titre par joueur, **l'étendre dans Erinium**
  (autorisé, §0.2 bis) plutôt que de se battre avec son format par Mixin. Ne pas annuler `ServerChatEvent` (chat signé).
- Cosmétiques [proposé] : particules légères autour du joueur, cadre de profil dans les GUI.

---

## 12. Codex des Skyzer et récompense de connexion

### 12.1 Codex [décidé]
- **Fragments** (objets) ajoutés aux coffres de structures par **loot modifier global** (liste de tables de
  loot / de structures et probabilités configurables) — compatible Lootr, chaque joueur a ses propres coffres.
- Fragments regroupés en **collections** ; chaque collection complétée donne [décidé, les quatre] :
  pages de **lore** dans le livre, **titre / cosmétique**, **plan** (amélioration de Messager ou objet unique),
  **Éclats / XP**.
- Lore des pages : à écrire à partir de `docs/LORE_ET_DA.md` (chantier de contenu ; fournir 1 collection de démonstration).
- Les fragments déjà lus restent dans le Codex même si l'objet est perdu.

### 12.2 Récompense de connexion [décidé]
- Série de jours consécutifs ; récompenses configurables par jour (cycle de 7 ou 28 jours [proposé]).
- Un jour manqué : retour au début ou recul d'un palier (config).
- Réclamation dans le livre (onglet) avec rappel à la connexion.

---

## 13. Écrans hors jeu [décidé]

Reprendre la **technique** de OneForAllSurvival (§0.3), pas son code tel quel ni son style.

### 13.1 Écran de chargement
- **Dès le lancement**, avant les mods [décidé] : jar de service séparé
  (`ImmediateWindowProvider`, sans `mods.toml`) + `config/fml.toml` du pack réglé sur son nom, puis relais par
  un `LoadingOverlay` du mod pendant le chargement des ressources, puis passage sans couture à l'accueil.
- Scène : **calques d'images dérivés des SVG** de `branding/` [décidé] (fond étoilé, planète annelée, ruines,
  lueur de la Sève, étoile filante), animés par code (scintillement, rotation lente, pulsation, défilement
  léger). Barre de progression au dégradé signature `#a855f7 → #38bdf8 → #fb923c`, citations du lore.
- Les calques doivent être **remplaçables** par Killian (dossier de ressources + manifeste).
- Repli obligatoire : si le jar de service ou ses ressources manquent, la fenêtre de Forge, jamais un écran noir
  ou un crash. Attention au réglage `fml.toml` qui nomme un fournisseur absent (Forge désactive alors toute
  fenêtre anticipée, note BDC).
- Taille du jar earlywindow raisonnable (OneForAllSurvival en est à 57 Mio : viser beaucoup moins).

### 13.2 Écran d'accueil
- Remplace le `TitleScreen` de classe exacte (`ScreenEvent.Opening`) par un écran **MCEF** [décidé, §14 bis] :
  même scène que le chargement (rejouée en HTML/CSS/canvas à partir des mêmes calques), logo SKYZER en Cinzel,
  boutons à la DA, boutons des autres mods rendus accessibles (liste ou menu « Mods »).
- Transition chargement → accueil : le chargement est natif (MCEF n'existe pas encore). Faire coïncider la
  dernière image du chargement et la première de la page (mêmes calques, même position de l'animation) ;
  tant que la page n'a pas peint (note BDC : une texture MCEF existe avant la première peinture), garder la
  scène native affichée.
- Bouton direct vers le serveur (adresse configurable) [proposé], lien Discord / site configurable.

### 13.3 F3 (natif)
- Reste dessiné par Minecraft [décidé] : `CustomizeGuiOverlayEvent.DebugText` en `LOWEST` : cartes translucides à la palette (Position, Monde,
  Performances, Cible, Mods) + carte **Skyzer** : solde, contrats en cours, Messagers en vol, réputation.
- Respecter `reducedDebugInfo`. Ne jamais afficher une information que le serveur ne veut pas donner.

### 13.4 Police
Cinzel pour les titres : vérifier sa licence (OFL attendue) avant de l'embarquer.

### 13.5 Menu Échap [décidé le 2026-12-26]
- Refait de zéro en page MCEF (`html/pause/`) : c'est l'entrée principale du mod. À gauche, tous les boutons de Minecraft ;
  à droite, les onglets du livre, allumés quand quelque chose attend le joueur ; en bas, les boutons que les autres mods
  ajoutent à ce menu, dessinés par le jeu.
- Un bouton de la page presse le vrai bouton d'origine : ce que les autres mods lui font reste valable.
- Le **wiki** s'y ouvre en jeu, sans navigateur ni réseau (`html/wiki/`) : mêmes textes, mêmes images et même moteur que le site,
  embarqués à la compilation depuis `wiki/`. Échap ferme la recherche, puis ramène au menu.
- Toutes les pages du livre ont le même cadre (`.kit-book`) : les onglets ne bougent pas quand on en change. Le Courrier garde le
  sien, il contient de vrais emplacements d'inventaire.
- Panne de la page : menu de Minecraft pour la session. Réglage `pauseEnabled` de la configuration client.

### 13.6 Menus de Minecraft [décidé le 2026-12-26]
- Options, touches, packs, langue, sons, mondes, serveurs, mods, messages… : tous habillés aux couleurs du mod. L'écran vidéo
  reste à Embeddium.
- [proposé] Habillage natif, pas des pages MCEF : les réglages et les ajouts des autres mods (Controlling, chat vocal…) restent
  ceux d'origine, seul le dessin change (`client/screens/skin/MenuSkin`). Fond : la scène du chargement, assombrie
  (`tools/fond-menus.py`) ; en jeu, le monde reste visible derrière. Inventaires, livres et panneaux ne changent pas.

### 13.7 Liste des joueurs [décidé le 2026-12-26]
- Touche Tab, **en solo aussi**. Natif (HUD). L'ordre, les noms, l'en-tête et le pied envoyés par le serveur restent les siens.
- En haut : joueurs, jour et heure, TPS, ping. Au milieu, chaque joueur avec son blason, l'étiquette de son Équipage, le monde
  où il est et son niveau ; des lignes plus petites, puis des colonnes, quand il y a du monde. En bas, ses propres chiffres :
  solde, Contrats, Messagers, réputation auprès des trois Ordres.
- **Ctrl** : la charge de chaque monde (TPS, millisecondes par tour, joueurs présents), du plus chargé au moins chargé. Remplace les
  deux listes de Server Tab Info, qui ne s'affichent plus que si la nôtre est coupée (`tabEnabled`).
- [proposé] Réglage serveur `showServerLoad` (vrai par défaut) : à faux, seul le staff voit la charge. Un joueur invisible n'est
  envoyé qu'à ceux qui ont le droit de le voir.

### 13.8 Inventaire [décidé le 2026-12-26]
- Inventaire de survie et inventaire créatif habillés aux couleurs du mod, écrans d'origine conservés : cases, boutons et ajouts
  des autres mods (Curios, armures cosmétiques, tri de Quark, onglets de CustomNPCs, livre de recettes) restent à leur place.
- Un **tiroir** collé au panneau : un bouton par onglet du livre, plus l'Équipement spatial. Au survol, le nom et l'état (« 2 récompenses
  à prendre ») ; un losange orange quand quelque chose attend le joueur ; le blason de son Équipage sur le bouton Équipage. Il passe
  à droite quand la gauche est prise. Le solde est écrit dans l'inventaire de survie.
- [proposé] Images de Minecraft redessinées par `tools/inventaire.py` ; celles des autres mods sont recolorées en mémoire chez le
  joueur, rien n'est copié. Réglage client `inventoryEnabled`. Coffres, fours et machines ne changent pas.

### 13.9 Langue [décidé le 2026-12-26]
- Commandes, permissions, journaux et commentaires de configuration en **anglais**, neutres ; tout texte vu en jeu passe par une
  clé, en anglais et en français.

---

## 14. Vigie — bloc émetteur AE2 [décidé]

> AE2 est sorti du pack le 2026-12-26. La Vigie se branche désormais sur l'Entrepôt : `CAHIER_ENTREPOT.md` S10.

- Bloc avec **modèle 3D** et **écran** sur sa face (rendu de bloc) qui affiche en direct l'objet surveillé et sa quantité.
- Se connecte au réseau AE2 (nœud de grille, 1 canal).
- Configuration : **plusieurs conditions** (objet + quantité + opérateur `<`, `≤`, `=`, `≥`, `>`)
  combinées en **ET / OU**.
- Deux modes de sortie : **tout ou rien** (15 / 0) ou **analogique** (0-15 proportionnel à la quantité entre
  deux bornes).
- Doit apporter ce que le Level Emitter d'AE2 n'a pas : c'est sa raison d'être.
- Lecture du stock limitée (toutes les N ticks, configurable) pour ne pas peser sur les gros réseaux.
- Module chargé seulement si AE2 est présent ; vérifier l'API AE2 **15.4.x** (pas une version 1.21).

---

## 14 bis. Interfaces : tout par MCEF [décidé]

### Principe
- **Tous les écrans ouverts** du mod sont des pages web affichées par **Erinium MCEF** : Sceau (login), accueil,
  livre des Chroniques (et ses onglets Contrats, Ordres, Codex, Annuaire, Courrier, Connexion), Comptoir,
  éditeurs staff (catalogue, Chroniques), terminaux, Borne, trade, Étal, ordres d'achat, Relais postal, Vigie,
  Noyau de Fusion, kits, réglages.
- **Restent natifs** [décidé] : l'écran de chargement (avant MCEF), le **HUD**, le **F3**, les **toasts**, et
  tout rendu dans le monde (écran de la Vigie, Messagers, blocs).
- **MCEF obligatoire, sans repli** [décidé] : le launcher maison livre Chromium avec le pack. Si MCEF n'est
  pourtant pas prêt, afficher un **message d'erreur natif minimal** (« navigateur du jeu indisponible,
  réinstallez le pack ») au lieu d'un écran vide ; c'est un message, pas une version de secours des écrans.
  Pour le Sceau, ce message doit laisser le joueur se déconnecter proprement.
- **Écrans avec cases d'inventaire : hybrides** [décidé] — les cases (inventaire du joueur, tampons des
  terminaux, dépôt à la Borne, offres du trade, Relais postal) sont de **vraies cases Minecraft** dessinées par
  le jeu (glisser-déposer, Maj+clic, JEI) ; la page MCEF occupe le reste de l'écran autour. Les deux doivent
  partager une mise en page commune (la page réserve des zones vides alignées sur les cases).

### Architecture (reprendre OneForAllSurvival, §0.3)
- Interface `WebView` sans aucun type MCEF ; implémentation isolée dans un sous-paquet `client/web/mcef/`.
- Pages locales uniquement : schéma `mod://skyzer_beyond/`, fichiers dans
  `src/main/resources/assets/skyzer_beyond/html/`. **Aucune URL externe**, aucune ressource distante (polices,
  scripts, images) : tout est embarqué. Refuser toute navigation hors du schéma.
- Pont page → jeu : messages JSON validés côté client puis envoyés au **serveur, qui décide** (un message de
  page n'est qu'une demande, comme un clic). Jeu → page : scripts construits en JSON échappé, jamais par
  concaténation de texte venu d'un joueur (pseudo, nom d'Étal, message de courrier : risque d'injection de script).
- **Icônes d'objets** dans les pages : rendre les objets (rendu d'item Minecraft, enchantements et modèles de
  mods compris) en images côté client, servies par le schéma `mod://`, avec cache. Indispensable pour le
  Comptoir « style Amazon », l'annuaire et les Chroniques.
- Pages : HTML/CSS/JS sans framework lourd [proposé] ; un kit commun (cadres, boutons, palette, Cinzel
  embarquée) appliquant `docs/LORE_ET_DA.md`. Traductions : les pages reçoivent les chaînes depuis les fichiers
  `lang` du mod (pas de texte en dur dans le HTML).
- Un navigateur par écran ouvert, fermé à la fermeture (ou petit groupe réutilisé) ; aucune page ne tourne
  écran fermé.

### Pièges connus (notes BDC, dossier `D:\BDC\Minecraft\MCEF et navigateur\`)
- Touches : MCEF 2.1.6 transmet le code GLFW ; pavé numérique, Retour arrière, Entrée à traduire ; dans la page,
  lire `keyCode`, pas `key`.
- Zoom gardé par hôte : remettre le zoom à chaque ouverture.
- Fermer un navigateur depuis un rappel de CEF : passer par `Minecraft.tell`, jamais `execute` (plantage JVM).
- Poser le routeur de messages sur le `CefClient` partagé **avant** de créer le premier navigateur.
- Une texture MCEF existe dès la construction : attendre la première peinture avant d'afficher.
- MCEF télécharge Chromium au premier lancement sauf `skip-download=true` dans `config/mcef/mcef.properties`
  (le launcher le pose) ; il interroge quand même un petit `.sha256` à chaque démarrage.
- Développement : copier Chromium dans le dossier `run` comme le fait le `build.gradle` de OneForAllSurvival.

### Exigences
- Ouverture d'un écran : page visible en moins de 300 ms sur la machine de Killian (à mesurer).
- Saisie au clavier complète dans les champs (mot de passe, recherche, montants, accents français).
- Compatible Embeddium + Oculus avec shaders, et échelle d'interface automatique / HiDPI.

---

## 14 ter. Contenu du monde [décidé]

Tout le contenu suit le lore et la DA (`docs/LORE_ET_DA.md`) et s'inscrit dans les Actes des Chroniques.
Modèles, textures et animations : Blockbench, par l'agent (§0.2 bis) ; entités animées avec GeckoLib
(présent dans le pack, `geckolib-forge-1.20.1-4.8.6`) [proposé]. Les nombres ci-dessous sont des
**propositions** à affiner en jeu ; toutes les fréquences d'apparition sont configurables.

### Ressources skyzéennes [décidé]
- **Sève cristallisée** [proposé] : cristal de l'Overworld (géodes ou veines rares, profondeur moyenne),
  ingrédient de l'Acte I et des Bornes / terminaux.
- **Fusionite** [proposé] : minerai rare de la **lune** du système Skyzer et des Ruines d'Étoiles ; raffinée par
  le Noyau de Fusion, matériau de la fusée tier 5, des reliques et des améliorations ultimes des Messagers.
- Ajouter les tags Forge (`forge:ores/...`, `forge:gems/...`) pour que Create, Mekanism et AE2 les traitent.
- Ne pas confondre avec la monnaie : les Éclats (monnaie) n'ont aucune recette.

### Ruines skyzéennes [décidé]
- Trois familles, une par Acte [proposé] : **Sanctuaires de la Sève** (temples envahis de végétation, forêts et
  jungles), **Ateliers de l'Engrenage** (salles mécaniques à demi enfouies, montagnes et sous-sol),
  **Observatoires des Étoiles** (tours effondrées, hauteurs et déserts).
- Plusieurs tailles par famille (petite ruine fréquente → grand complexe rare) ; structures en gabarits NBT
  assemblés par jigsaw, déclarées par données (`worldgen/structure`, `structure_set`, `template_pool`).
- Contenu : coffres (compatibles Lootr) avec fragments du Codex et ressources, Sentinelles, énigmes simples
  (leviers, plaques, portes à Sève cristallisée) [proposé].
- Un **grand complexe par famille** abrite l'**arène de son Gardien** (rare, unique par région). Un objet du
  Codex (« Boussole de résonance ») indique la direction de l'arène la plus proche.
- Cohabitation avec les nombreux mods de structures du pack (When Dungeons Arise, Dungeons Enhanced, YUNG's,
  Explorify…) : espacement suffisant, pas de chevauchement (`exclusion_zone`), coût de génération mesuré.

### Sentinelles [décidé]
- 2 à 4 automates skyzéens [proposé] qui gardent les Ruines : un gardien de mêlée, un tireur à rayon de Sève,
  un essaim de petits drones, un colosse rare. Neutres tant qu'on ne pille pas, hostiles ensuite [proposé].
- N'apparaissent que dans les Ruines (pas de spawn naturel ailleurs).

### Faune liée au lore [décidé]
- Créatures nées de la Sève et de la Rupture dans les biomes de l'Overworld : 2-3 passives (ressources
  propres) et 2-3 hostiles [proposé].
- Le pack contient déjà beaucoup de mobs (Alex's Mobs, Mowzie's, Born in Chaos, 3 mods de zombies…) : ajouter
  par biome modifiers, avec poids faibles, et vérifier qu'on ne sature pas les plafonds d'apparition.

### Montures et compagnons [décidé]
- 1 monture (ex. un planeur skyzéen vivant ou un destrier mécanique) et 1 compagnon utile (ex. un petit
  automate qui ramasse ou éclaire) [proposé], apprivoisables avec des objets du mod.

### Mini-boss errants [décidé]
- 2-3 ennemis rares qui errent dans le monde (nuit, biomes précis, ou après la restauration d'une ruine),
  avec barre de vie et butin notable (fragments rares, matériaux). Fréquence configurable, annonce optionnelle.

### Les trois Gardiens de la Rupture [décidé]
- Un par Acte, dans l'Overworld, chacun au cœur du grand complexe de sa famille de Ruines [décidé].
- Difficulté croissante (Acte I → III) ; mécaniques par phases, barre de boss, adaptés au **multijoueur et au
  PvP** : vie et dégâts selon le nombre de joueurs proches [proposé] ; butin attribué **à chaque joueur ayant
  participé** [proposé], pour qu'un tiers ne puisse pas voler la victoire d'un autre.
- Butin : le **Cœur** de son Ordre (Cœur de Sève, Cœur d'Engrenage, Cœur stellaire), nécessaire à la Fusion,
  plus reliques et fragments.
- Réapparition : l'arène se réarme après un délai configurable (serveur multijoueur : chaque joueur doit
  pouvoir obtenir son Cœur).

### Boss final [décidé]
- Sur la planète **Cité Figée**, au cœur de la cité : l'entité née de la Rupture [proposé : « l'Écho de la
  Rupture »]. Fin narrative des Chroniques : le vaincre « rallume » la Cité (récompense, titre, relique ultime).

### La Fusion — Noyau de Fusion [décidé]
- **Multibloc** (structure à construire, contrôleur + blocs de bordure), dont le contrôleur ouvre un écran MCEF.
- Entrées : **mana Botania** (récepteur de mana, API Botania), **énergie FE** et **rotation Create** (bloc
  cinétique, API Create), plus les matériaux.
- Sorties : Fusionite raffinée, alliages de fusion, composants de la fusée tier 5, des reliques, améliorations
  ultimes des Messagers. Les **trois Cœurs des Gardiens** sont nécessaires aux recettes de l'Acte III.
- Recettes en données (type de recette propre au mod), visibles dans JEI (catégorie JEI).
- C'est le fil rouge magie + technique annoncé par le pack depuis toujours.

### Fusée tier 5 et système Skyzer (Ad Astra) [décidé]
- **Fusée tier 5** exclusive, fabriquée avec les produits du Noyau de Fusion. Vérifié par `javap` sur
  `ad_astra-forge-1.20.1-1.15.21.jar` : `Rocket.ROCKET_TO_PROPERTIES` est une `Map` publique statique
  (`EntityType` → `RocketProperties`), `RocketProperties(int tier, Item, float, TagKey<Fluid>)` et
  `Rocket(EntityType, Level, RocketProperties)` sont publics → enregistrer son propre type d'entité fusée.
  Modèle et rendu de la fusée : les nôtres (Blockbench). Carburant : un fluide d'Ad Astra ou un fluide du mod.
- **Nouveau système solaire** `skyzer_beyond:skyzer_system` : un **soleil** (non visitable [décidé]), **une
  planète** et **sa lune**. Ad Astra décrit les planètes en données : `data/<ns>/planets/<id>.json`
  (`dimension`, `orbit`, `gravity`, `oxygen`, `temperature`, `solar_power`, `solar_system`, `tier`) — Glacio
  est déjà dans un autre système (`ad_astra:proxima_centauri`), donc un système supplémentaire est prévu par
  le format. Rendu du ciel : `assets/<ns>/planet_renderers/<id>.json`. **À vérifier en jeu** : que l'écran de
  sélection de planète d'Ad Astra affiche correctement un système de plus.
- **Planète « Cité Figée »** et **lune** (tier 5, toutes deux visitables, avec un vrai contenu [décidé]) :
  détail dans la sous-section « Le système Skyzer en détail » ci-dessous.
- **Stations spatiales** autour de la planète **et** de la lune [décidé] : dimensions d'orbite
  (`..._orbit`) et recettes de station (`SpaceStationRecipe` d'Ad Astra, une par dimension d'orbite).
- Valeurs exactes de gravité, oxygène, température : [à toi], dans le cadre fixé ci-dessous.

### Reliques [décidé]
- Objets portés dans des emplacements **Curios**, effets passifs uniques [proposé : 8 à 12 reliques].
- Sources : collections du Codex, Gardiens (une relique par Gardien), boss final (relique ultime), mini-boss.
- Équilibrage PvP : effets plafonnés et désactivables par config (serveur PvP partout).

### Le système Skyzer en détail [décidé le 2026-12-09]

Progression : la **lune** est l'étape intermédiaire (on y mine, on s'y équipe), la **Cité Figée** est la fin de
partie (quartiers, boss final) et le lieu où l'on revient ensuite.

#### Combinaison de Fusion [décidé]
- Nouvelle combinaison spatiale **compatible Ad Astra**, fabriquée au Noyau de Fusion. Vérifié par `javap` :
  `SpaceSuitItem(ArmorMaterial, ArmorItem.Type, long tankSize, Item.Properties)` est public ; Ad Astra
  reconnaît les protections par tags d'objets (`ad_astra:space_suit_items`, `ad_astra:freeze_resistant_armor`,
  `ad_astra:heat_resistant_armor`, `ad_astra:jet_suit_items`) et expose `OxygenApi`, `TemperatureApi`,
  `GravityApi`. Étendre `SpaceSuitItem` et ajouter la combinaison aux tags voulus.
- **Meilleure, pas exclusive** [décidé] : les combinaisons d'Ad Astra suffisent pour survivre sur la lune et la
  Cité ; celle de Fusion apporte en plus : grande réserve d'oxygène, protection contre le froid renforcé des
  tempêtes de givre, **vol plané et courts sauts propulsés** (déplacement entre les îles) [décidé], rendu à la DA.
- Emplacements : la combinaison se porte dans l'**Équipement spatial** (ci-dessous), pas dans l'armure.
- Équilibrage PvP : bonus plafonnés, désactivables par config.

#### Équipement spatial — emplacements dédiés, façon Galacticraft [décidé le 2026-12-09]
**Pourquoi** : dans Ad Astra, une combinaison occupe les 4 emplacements d'armure vanilla ; dans l'espace on ne
peut donc pas porter d'armure de combat, ce qui bride le joueur face aux mobs puissants des planètes et en PvP.
Killian veut, comme dans Galacticraft 1.12.2, des **emplacements propres à la combinaison** : la combinaison
garantit la survie, l'armure normale reste portée pour se battre.

**Règle** [décidé] : une combinaison (celles d'**Ad Astra** comme celle de Fusion) ne protège **que** portée dans
l'Équipement spatial. Portée dans l'armure vanilla, elle ne protège plus de rien dans l'espace. S'applique à
**toutes** les planètes, celles d'Ad Astra comme celles du mod.

**Menu** [décidé] : un **bouton « Équipement spatial »** du tiroir de l'inventaire (§13.8) ouvre un menu dédié (écran hybride :
vraies cases Minecraft + page MCEF autour, §14 bis). Emplacements [décidé] :
| Emplacement | Rôle |
|---|---|
| Casque, plastron, jambières, bottes de combinaison (4) | protection contre le vide, le froid et la chaleur (selon la combinaison) |
| Masque à oxygène | relie les réservoirs à la respiration |
| Harnais à oxygène | idem, porte les réservoirs |
| Réservoirs d'oxygène (2) | séparés, rechargeables (distributeur / chargeur d'oxygène d'Ad Astra) et échangeables à chaud |
| Modules (3 [proposé]) | **parachute** (atterrissage sans Lander / chute), **propulseur** (déplacement, remplace le vol du jet suit), **rembourrage thermique** (froid / chaleur extrêmes) |

Respiration = masque + harnais + au moins un réservoir non vide + combinaison complète. Les pièces d'Ad Astra
(combinaison, combinaison en netherite, jet suit) s'y équipent ; leur oxygène interne est soit utilisé, soit
remplacé par les réservoirs [à toi, le documenter].

**Apparence** [décidé : choix du joueur] : une bascule dans le menu choisit ce qui est dessiné sur le joueur
(combinaison ou armure). Prévoir une couche de rendu du joueur pour dessiner la combinaison hors des
emplacements d'armure (modèles d'Ad Astra pour ses pièces, les nôtres pour la Fusion). Le choix est
synchronisé pour que les autres joueurs voient la même chose.

**Intégration avec Ad Astra 1.15.21** — vérifié par `javap` sur le jar :
- `OxygenApiImpl.entityTick` et `TemperatureApiImpl.entityTick` / `freezeEntity` décident de la survie en appelant
  `SpaceSuitItem.hasFullSet(LivingEntity, TagKey)` (tags `SPACE_RESISTANT_ARMOR`, `OXYGEN_SUPPLYING_ARMOR`,
  `HEAT_RESISTANT_ARMOR`, `FREEZE_RESISTANT_ARMOR`), `SpaceSuitItem.hasFullSet(LivingEntity)` et
  `SpaceSuitItem.hasOxygen(Entity)` ; `hasFullSet` parcourt `LivingEntity.getArmorSlots()`.
- Autres lecteurs de ces méthodes : `JetSuitItem`, `Rocket`, `Lander`, `PlanetHandler`, `OverlayScreen` (HUD
  d'oxygène), `MobMixin`, `ServerLevelMixin`, `ServerGamePacketListenerImplMixin`, `DetectorBlockEntity`,
  `OxygenDistributorBlockEntity`.
- API d'événements publique `earth.terrarium.adastra.api.events.AdAstraEvents` : `EntityOxygenEvent`
  (`hasOxygen(Entity, boolean)`), `OxygenTickEvent`, `TemperatureTickEvent`, `Cold/HotTemperatureTickEvent`,
  `EntityGravityEvent`…
- Approche [à toi] : rediriger `hasFullSet` / `hasOxygen` / `getOxygenAmount` / `consumeOxygen` vers
  l'Équipement spatial (Mixin ciblé sur `SpaceSuitItem`, un par besoin), et utiliser les événements d'Ad Astra
  là où ils suffisent. Vérifier chaque lecteur listé ci-dessus (HUD d'oxygène compris) et que les mobs
  (`MobMixin`) ne sont pas affectés à tort.
- Mort : l'Équipement spatial suit la règle de mort du pack (tombe avec le reste, compatible Corpse) [proposé].

#### La Cité Figée (planète) [décidé]
- **Terrain : îles flottantes** au-dessus du vide [décidé] — fragments de la cité suspendus, reliés par des
  ponts brisés. Générateur propre (îles de tailles variées, denses au centre, plus rares en périphérie) ;
  ciel nocturne avec le soleil Skyzer et la lune visibles (`planet_renderers`).
- Climat : sans air, très froid (le givre fige les ruines), faible gravité [proposé].
- **Biomes** [proposé, 4] : îles de givre (périphérie, ressources), jardins figés (Sève cristallisée, faune),
  quartiers effondrés (ruines denses, Sentinelles), cœur de la cité (palais, boss final).
- **Blocs propres** [proposé] : pierre skyzéenne (variantes taillées, briques, piliers — aussi pour la déco des
  joueurs), givre éternel, verre de Fusion, végétation cristallisée, lampes skyzéennes éteintes / rallumées.
- **Déplacement entre les îles** [décidé, les quatre] :
  - **Ponts de lumière** : ponts skyzéens brisés qu'on réactive avec de la Fusionite ou de la Sève
    cristallisée ; une fois rallumés, ils restent allumés **pour tous** (ce sont des chemins, pas un objectif
    communautaire) ;
  - **combinaison de Fusion** (vol plané, sauts propulsés) ;
  - **monture** du mod (planeur vivant) ;
  - **construction** : les joueurs peuvent bâtir leurs propres ponts.
- **Chute dans le vide = mort** [décidé] (comme l'End ; les objets suivent la règle de mort du pack, Corpse).
- **Quartiers à rallumer** [décidé] : plusieurs grands quartiers [proposé : Marché, Atelier, Observatoire,
  Jardins, Palais] ; chacun propose un **défi par joueur** (énigme, vagues de Sentinelles, mini-boss) ; le
  réussir donne sa récompense au joueur (relique, plan, ressources rares, titre) et le quartier **se réarme** ;
  rien ne change pour les autres joueurs [décidé]. La progression de chaque joueur sur les quartiers est suivie
  (Chroniques).
- **Boss final** au Palais, au cœur de la cité ; sa défaite est **personnelle** [décidé] : le joueur « rallume »
  la cité pour lui (fin des Chroniques, récompenses, accès à une salle réservée du Palais [proposé]) ; le boss
  reste disponible pour les autres.
- **Ressources exclusives** [décidé] : matériaux que l'on ne trouve que là [proposé : Givre éternel, Cristal
  de mémoire] pour les améliorations ultimes des Messagers, des reliques, et un jeu de blocs décoratifs skyzéens.
- **Contrats de la Cité** [décidé] : une catégorie de Contrats de fin de partie (planète et lune), débloquée en
  atteignant le système Skyzer, avec un générateur et un barème propres.
- **Colonisation** [décidé] : on peut s'installer, construire et protéger (Domaines) sur les îles. Les
  quartiers, ponts et arènes sont **protégés** (non cassables, non claimables).
- **Mobs** [proposé, 3-4] : Sentinelles d'élite, « Échos » (spectres des Skyzer, actifs pendant les tempêtes),
  une créature volante du vide, une faune cristalline passive.

#### La lune — avant-poste minier [décidé]
- Surface grise et bleutée à cratères, faible gravité, sans air ; les combinaisons Ad Astra suffisent.
- **Cratères de Fusionite** [décidé] : gisements en surface et en profondeur.
- **Avant-postes skyzéens** [décidé] : bases abandonnées avec butin (compatible Lootr), fragments du Codex,
  Sentinelles, plans d'améliorations.
- **Épaves de Messagers** [décidé] : drones séculaires écrasés, à démonter pour des pièces d'amélioration.
- **Faune lunaire** [décidé] : 2-3 mobs, dont une **menace nocturne** [proposé].
- Les joueurs peuvent s'y installer comme ailleurs (base minière).

#### Événements récurrents [décidé, les trois]
- **Pluie de météores** (lune) : de temps en temps, annoncée aux joueurs présents ; des météores de Fusionite
  tombent et se récoltent. Fréquence, durée, zone configurables. Aucun dégât de terrain dans les claims.
- **Tempête de givre** (Cité) : visibilité réduite, froid accru (la combinaison de Fusion protège mieux), plus
  de mobs (Échos), meilleur butin.
- **Résonance** (Cité) : un quartier s'illumine brièvement et offre un **défi bonus** aux joueurs présents.
- Ces événements n'existent que dans le système Skyzer ; ils ne tournent pas si aucun joueur n'est présent
  dans la dimension.

---

## 14 quater. Structures en `.schem` et spawn protégé [décidé le 2026-12-09]

### Toutes les structures en `.schem`
- **Toutes** les structures du mod (Ruines, arènes des Gardiens, avant-postes lunaires, épaves, quartiers et
  palais de la Cité Figée, spawn) sont stockées au format **Sponge Schematic `.schem`** (v2 ou v3, le format de
  WorldEdit depuis 1.13) [décidé]. Pas de `.nbt` vanilla ni de `.schematic` (ancien format à identifiants
  numériques, inadapté aux blocs moddés).
- Le mod contient son propre **lecteur de `.schem`** (palette de blockstates par nom, `BlockData` en varints,
  `BlockEntities`, `Entities`, `Offset`) et les pose lui-même. **WorldEdit est open source mais sous GPL v3** : on
  peut lire son code pour comprendre, **pas le copier** (le mod deviendrait GPL) ; réimplémenter d'après la
  spécification publique du format Sponge. WorldEdit n'est pas une dépendance.
- Les structures **peuvent utiliser les blocs des autres mods du pack** (Create, Macaw's, Supplementaries,
  Chipped, Rechiseled, FramedBlocks…) [décidé] : un bloc absent au chargement est remplacé par un bloc de
  repli configurable et signalé une fois dans le log, jamais un crash.
- **Deux modes de pose** [décidé] :
  - **génération automatique** dans le monde : type de structure du mod qui charge un `.schem` (ou un ensemble
    de pièces), déclaré par données (`worldgen/structure`, `structure_set`), découpé par chunk ;
  - **pose à une position précise** : commande staff `/skz schem place <nom> <x y z> [rotation] [miroir]` et
    API interne (spawn, quartiers, arènes). Grosses structures posées sur plusieurs ticks.
- **Adaptation automatique au terrain** [décidé] : chaque structure déclare son mode — enterrée, posée avec
  remblai (talus sous la structure et dégagement au-dessus, comme `beard_box` / `beard_thin` de la génération
  vanilla, `StructureTerrainAdaptation`), ou encapsulée. Pour la pose précise, le mod fait lui-même le
  terrassement : remplir sous la structure jusqu'au sol avec les blocs du biome (talus en pente douce), dégager
  au-dessus, raccorder les bords au terrain environnant.
- **Assets de rendu** : les blockstates, modèles et textures des blocs du pack (mods + vanilla) sont extraits
  dans l'instance, `C:\Users\killi\curseforge\minecraft\Instances\Skyzer Adventure V2\.pourclaude\assets_blocs\`
  (`index.json` : id de bloc → mod, blockstate ; voir le `LISEZMOI.md` du dossier). S'en servir pour choisir les
  blocs d'une structure et pour produire des aperçus 3D à faire valider par Killian avant d'intégrer une
  structure. Ces fichiers appartiennent aux auteurs des mods : **jamais commités ni publiés**.

### Le spawn [décidé]
- À la **création de tout monde** (solo ou serveur), le mod pose le **spawn** au plus près du centre de la carte,
  avec adaptation au terrain, et y place le point de réapparition du monde. Une seule fois par monde (état
  mémorisé). Config : activer/désactiver, centre de recherche (défaut 0, 0), `.schem` utilisé.

#### Choix de l'emplacement et adaptation au terrain du spawn [décidé le 2026-12-09]
1. **Recherche de l'emplacement** : on cherche l'endroit valable **le plus proche du centre** [décidé], en
   spirale autour de (0, 0) par pas de 16 blocs, jusqu'à un rayon de **512 blocs** (configurable). Le terrain
   est évalué **sans générer les chunks** (`ChunkGenerator.getBaseHeight(..., WORLD_SURFACE_WG, ...)` et la
   source de biomes), sur une grille d'échantillons couvrant l'emprise (133 × 133) plus la couronne de
   transition. Un emplacement est valable si :
   - aucun échantillon n'est dans un biome océan, rivière ou plage profonde (tags `is_ocean`, `is_river`,
     `is_deep_ocean`), ni sous le niveau de la mer ;
   - le **dénivelé** sous l'emprise (écart entre les quantiles 10 % et 90 % des hauteurs) est au plus de
     **12 blocs** (configurable) ;
   - aucun départ de structure vanilla ou moddée majeure (village, avant-poste, manoir…) n'est dans l'emprise
     plus la marge de protection [proposé].
   Si rien n'est valable dans le rayon, on prend l'emplacement **le moins mauvais** (dénivelé minimal, hors
   eau si possible), avec un avertissement dans le log. Les coordonnées retenues sont mémorisées et affichées
   par `/skz spawn info`.
2. **Hauteur de pose** = la **médiane** des hauteurs du terrain sous l'emprise, jamais la hauteur d'un point
   isolé. Le sol du spawn (y = 0 du `.schem`, voir `CONCEPTION.md`) est posé à cette hauteur.
3. **Sous la structure** : si le terrain est plus bas que les 6 couches de fondation, remplir jusqu'au sol
   naturel (pierre, puis les blocs de surface du biome en dessus) ; aucune caverne ouverte ne doit déboucher
   sous le spawn (combler les vides dans l'emprise jusqu'à 16 blocs sous le sol).
4. **Au-dessus** : l'air du `.schem` dégage tout dans l'octogone ; le `structure_void` ne touche à rien.
5. **Couronne de transition** de **24 blocs** (configurable) autour de l'enceinte : le terrain y est remodelé en
   pente douce entre la hauteur du spawn (au pied du mur) et la hauteur naturelle (au bord extérieur de la
   couronne), avec une courbe adoucie (pas de marches de plus d'un bloc entre colonnes voisines) ; remblai avec
   les blocs de surface et de sous-surface du biome, déblai en retirant les colonnes en trop, végétation
   coupée proprement (pas d'arbre flottant, pas de feuilles orphelines). Les quatre avenues se prolongent par un
   chemin (`dirt_path`) jusqu'au bord de la couronne.
6. **Exécution** : chunks de l'emprise et de la couronne générés puis posés **avant** l'entrée du premier joueur
   (écran de chargement du monde en solo, démarrage du serveur en multijoueur), répartis sur plusieurs ticks si
   besoin ; l'état « spawn posé » n'est écrit qu'une fois la pose complète (reprise propre après un crash).
   La zone protégée (emprise + 32 blocs) couvre aussi la couronne.
- Le `.schem` du spawn est **conçu et validé par Killian** : `structures/spawn/` dans ce dossier projet
  (fichier `.schem` + notes de conception). Ne pas le redessiner ; le mod le charge depuis ses ressources.
- **Zone protégée** = l'emprise du spawn **plus une marge** autour (défaut : emprise + 32 blocs [proposé],
  configurable). Dans la zone :
  - **pas de PvP** ;
  - **pas de cassage ni de pose de blocs** (joueurs, machines, faux joueurs, pistons qui entrent dans la zone) ;
  - **interactions autorisées** : portes, boutons, leviers, coffres publics, blocs du mod (Comptoir, Borne,
    Tableau des Contrats…), sièges, PNJ ;
  - **pas d'explosions** (TNT, creepers, boules de feu, Create Big Cannons, TaCZ, Mekanism…) ni de dégâts de
    terrain, pas de propagation du feu, pas d'écoulement de liquides depuis l'extérieur ;
  - **mobs hostiles** : n'apparaissent pas dans la zone, ne la traversent pas (repoussés à la frontière), et ne
    prennent pas pour cible un joueur qui s'y trouve ; les projectiles venus de l'extérieur sont arrêtés ;
  - pas de Domaine possible sur la zone.
- **Permission admin** `skyzer_beyond.spawn.bypass` (Erinium Rank) : le porteur peut tout faire dans la zone.
  Commandes staff : `/skz spawn info`, `/skz spawn setradius <r>`, `/skz spawn regenerate` (repose le `.schem`,
  avec confirmation).
- Contenu du spawn validé et emplacement de chaque bloc du mod : `structures/spawn/CONCEPTION.md` et
  `reperes.json` (les lodestones du `.schem` sont remplacées par les blocs du mod à la pose).

### Blocs et entités du spawn [décidé le 2026-12-09]
Tous sont incassables dans la zone protégée, posables ailleurs par le staff (`skyzer_beyond.spawn.bypass` ou
permission propre), et leurs écrans passent par MCEF (§14 bis).
- **Arche de voyage** : portail de pierre ; on y entre → menu des warps du serveur (les mêmes que `/warp`, §6),
  chacun avec image, description, coût éventuel en Éclats et permission `skyzer_beyond.warp.<nom>`. Effet
  visuel de passage ; délai de téléportation annulé si l'on reçoit des dégâts (hors spawn).
- **Panthéon** : bloc mural multi-blocs (largeur configurable) qui affiche en direct les classements — fortunes
  (`/baltop`), Contrats accomplis (semaine / total), premiers vainqueurs de chaque Gardien et du boss final.
  Clic → classement complet. Rafraîchi au plus toutes les 60 s ; les joueurs `hidden` du classement exclus.
- **Autel des récompenses** : on y réclame la récompense de connexion (§12.2) ; affiche la série de jours, la
  récompense du jour et des suivantes, avec animation. `/daily` reste disponible.
- **Plaque d'Ordre** (une par Ordre : Sève, Engrenage, Étoiles) : clic → réputation du joueur auprès de
  l'Ordre, palier, ce qu'il débloque, Contrats propres à l'Ordre (§11).
- **Présentoir à kits** : clic → kits auxquels le rang du joueur donne droit, contenu, délai restant (§6, `/kit`).
- **Pupitre d'accueil** : règles du serveur, liens (Discord…), guide du débutant, entrée dans l'Acte I des
  Chroniques (§10). S'ouvre automatiquement à la **première connexion** (après le Sceau) ; contenu éditable en jeu
  par le staff et en fichier (`config/skyzer_beyond/accueil/`), FR/EN.
- **Pylône actif** : le Pylône central est un bloc multiple dont la flèche décorative est dans le `.schem`. Il
  annonce les événements du monde (pluie de météores, tempête de givre, Résonance — §14 ter) avec compte à
  rebours (clic ou regard → infobulle), et change de lumière / particules selon l'état : calme, événement
  imminent, événement en cours. Diffuse aussi les annonces staff (`/broadcast`).
- **Sentinelles animées** (entités GeckoLib, Blockbench) : remplacent les 4 statues de blocs aux portes est et
  ouest. Immobiles, invulnérables, non déplaçables ; tournent la tête vers les joueurs proches ; quand un mob
  hostile approche de la frontière de la zone protégée, effet visible de répulsion (rayon / onde) qui le
  repousse. Purement côté serveur pour la logique, l'animation côté client.

- **Taverne des Éveillés** [décidé le 2026-12-09] (quart nord-ouest du spawn) — le lieu social du spawn :
  - **Aubergiste** (PNJ GeckoLib, invulnérable, immobile derrière son comptoir) : vend nourriture et boissons à
    effets (durée courte, jamais plus fortes que les potions vanilla de même effet) contre Éclats ; catalogue et
    prix dans `config/skyzer_beyond/taverne.json`, éditable en jeu par le staff ; écran MCEF.
  - **Tableau des rumeurs** : rumeurs générées depuis l'état du monde — ruine non explorée la plus proche
    (direction et distance approximatives, jamais les coordonnées exactes), Gardien encore invaincu, prochain
    événement (repris du Pylône), plus des rumeurs de lore écrites par Killian. Renouvelées chaque jour ; les
    indices précis peuvent coûter quelques Éclats [proposé].
  - **Musique d'ambiance** jouée dans la salle (son du mod, en boucle, coupée hors de la taverne).
  - Salle commune avec cheminée, tables, mezzanine et terrasse : décor dans le `.schem`.
- La protection est un **système générique de zones** [proposé] (le spawn en est la première), réutilisable pour
  les quartiers et arènes de la Cité Figée.

---

## 15. Configuration

- `config/skyzer_beyond-server.toml` (ou `serverconfig` du monde) : réglages par système, chacun avec un
  interrupteur `enabled`.
- Données versionnées avec le pack : `config/skyzer_beyond/shop/`, `chronicles/`, `contracts/`
  (pools, listes noires, récompenses), `kits/`, `codex/`, `daily_rewards.json`.
- Données du monde : `<monde>/skyzer_beyond/` (comptes Sceau, soldes, journal, vols, courrier, Étals, ordres,
  progression, réputation, journal des actions).
- Client : `skyzer_beyond-client.toml` (animations de chargement, F3, échelle des GUI).
- Tout fichier JSON invalide est signalé dans les logs et ignoré **sans écraser** le fichier ni effacer les données.

Valeurs par défaut décidées : session 12 h, 3 comptes / IP, taxe `/pay` 0 %, TP 3 s, 3 + 3 contrats, 1 reroll
gratuit / jour, 1 Messager par terminal.

---

## 16. Contraintes techniques

- Forge 1.20.1 / 47.4.x, Java 17, mappings officiels. **Vérifier chaque API** dans les sources Forge 47 /
  Minecraft 1.20.1 (pas de signature 1.21 ni NeoForge).
- **Séparation client / serveur** : aucune classe `net.minecraft.client.*` hors des classes `Dist.CLIENT`. Le
  jar doit démarrer sur un serveur dédié (tester `runServer`).
- **Serveur autoritaire** : chaque paquet client est validé (distance au bloc, permission, propriétaire,
  quantités positives, bornes). Partir du principe qu'un client est modifié.
- Réseau : `SimpleChannel` par système, version de protocole, envoi de différences plutôt que d'états
  complets ; attention aux `DataSlot` limitées à 16 bits signés (montants, quantités → paquets dédiés).
- Persistance : `SavedData` ou JSON avec écriture atomique (fichier temporaire puis renommage) ; sauvegarde
  aussi à l'arrêt (`ServerStoppingEvent`).
- Mixins : en dernier recours, un par besoin.
- Mode offline : ne rien indexer sur un UUID Mojang ; tenir compte des pseudos verrouillés par le Sceau.
- Compatibilité visuelle : tester les GUI avec **Embeddium + Oculus** (shaders actifs) et avec l'échelle
  d'interface automatique.
- Faux joueurs (Create, Mekanism) : ne pas leur permettre d'utiliser Comptoir, Borne, Étal, trade.

## 17. Performances

- Aucun chargement forcé de chunk pour les Messagers.
- Simulation des vols et des terminaux auto : pas à chaque tick (ex. toutes les 20 ticks), coût indépendant
  du nombre de chunks.
- Générateur de Contrats : calcul au démarrage, en cache ; tirage instantané.
- Journal des actions et journal des transactions : écriture asynchrone par lots.
- GUI paginées (catalogue, annuaire, historique) ; aucune liste complète envoyée d'un coup.
- Vigie : lecture du stock espacée.
- MCEF : un navigateur seulement pendant qu'un écran est ouvert ; icônes d'objets rendues une fois et en cache.
- Structures : génération mesurée (temps de génération des chunks avant/après sur une même graine et zone).
- Entités : IA des Sentinelles et de la faune sans recherche de chemin coûteuse à chaque tick ; Gardiens et
  boss inactifs quand aucun joueur n'est dans l'arène.
- Dimensions du système Skyzer : générateurs simples (îles, surface lunaire), pas de bruit de terrain lourd.
- Mesurer (profileur Spark si disponible, ou `/forge tps`) avant de déclarer un système terminé ; aucun chiffre
  présenté comme mesuré s'il ne l'a pas été.

---

## 18. Critères d'acceptation (vérifiables en jeu)

**Sceau**
1. Serveur dédié offline : un nouveau joueur voit l'écran Sceau, choisit un mot de passe, entre en jeu.
2. Reconnexion depuis la même IP dans les 12 h : pas de demande ; après 12 h ou autre IP : demande.
3. Mauvais mot de passe 5 fois : déconnexion, puis verrou IP.
4. Un client qui prend le pseudo d'un compte existant ne voit ni son inventaire, ni sa position, ni ne peut agir.
5. `steve` refusé si `Steve` existe. Une 4ᵉ inscription depuis la même IP est refusée.
6. Le mot de passe n'apparaît en clair ni dans les fichiers, ni dans les logs, ni sur le réseau après l'inscription.
7. En solo, aucun écran Sceau.

**Économie**
8. Dépôt puis retrait à la Borne : le solde et les objets correspondent au centime près.
9. `/pay` avec taxe à 0 % puis 5 % : montants corrects, journal écrit.
10. Mort en PvP : solde intact, pièces tombées récupérables par le tueur.
11. Arrêt brutal du serveur (kill) pendant une transaction : ni argent ni objet dupliqué au redémarrage.

**Comptoir et Messagers**
12. Achat direct au Comptoir : objets reçus, solde débité.
13. Commande depuis un terminal à 3 000 blocs, aucun joueur près du Comptoir : le Messager revient avec
    les objets, sans aucun chunk forcé (vérifier la liste des chunks forcés).
14. Statut ALLER puis RETOUR cohérent (distance et temps décroissants), coordonnées approximatives.
15. Redémarrage du serveur pendant un vol : le vol se termine correctement.
16. Commande inter-dimension : temps et frais plus élevés selon la config.
17. Terminal d'achat auto déclenché par redstone : objets déposés dans un coffre Sophisticated Storage voisin
    et dans une interface AE2 ; sans FE, rien ne part.
18. Terminal d'expédition auto avec seuil de 256 : part à 256, pas avant ; pas de second Messager avant le retour
    (sans Essaim).
19. Vente massive d'un même objet : le prix de rachat baisse, puis remonte avec le temps.
20. Un joueur non staff ne peut ni casser ni poser un Comptoir ; une explosion de TNT ne le casse pas.

**Échanges**
21. Trade : modifier une offre annule les validations ; déconnexion en plein trade = objets rendus.
22. Étal lié à un réseau AE2 par câble : achat sur place, argent versé au vendeur hors ligne, entrée dans l'annuaire.
23. Ordre d'achat honoré en partie : vendeur payé, objets au Relais postal de l'acheteur, reste bloqué.
24. Un autre joueur ne casse pas un Étal hors de tout Domaine.

**Quêtes**
25. Éditeur : créer un chapitre, deux quêtes liées, recharger le serveur : tout est conservé.
26. Deux joueurs d'un même Équipage : la progression est partagée, chacun réclame sa récompense.
27. Contrats : 3 jour + 3 semaine par joueur, aucun objet « creative » ni incraftable, aucun biome absent
    (vérifier `/skz contracts report`). Reroll gratuit puis payant.
28. Réputation : un article réservé apparaît une fois le palier atteint.

**Codex et connexion**
29. Un fragment trouvé dans un coffre Lootr ; collection complète → pages, titre, plan et Éclats reçus.
30. Récompense de connexion réclamée deux jours de suite ; jour manqué = règle de config appliquée.

**Commandes**
31. `/home` limité par `skyzer_beyond.home.max` donné via `/rank perm set` ; `/tpa` avec 3 s immobile annulé par un coup.
32. `/skz inspect` sur un coffre pillé montre qui a pris quoi et quand.

**Écrans**
33. Lancement du client : l'écran Skyzer apparaît dès la première seconde et reste jusqu'au menu, sans écran
    Forge ni Mojang entre les deux ; sans le jar de service, repli propre.
34. F3 : cartes Skyzer lisibles, avec Oculus et un shader actif.

**Vigie**
35. Conditions « fer > 1000 ET or < 64 » : redstone conforme ; mode analogique proportionnel ; l'écran du
    bloc affiche la bonne quantité.

**Interfaces MCEF**
37. Chaque écran du mod s'ouvre en page MCEF, saisie clavier complète (accents, pavé numérique, Retour arrière).
38. Écrans hybrides : Maj+clic et glisser-déposer marchent dans les cases ; JEI affiche ses recettes au survol.
39. Un nom d'Étal contenant `<script>` s'affiche comme du texte, sans exécution.
40. Aucune requête réseau sortante des pages (hors le `.sha256` de MCEF lui-même).

**Contenu du monde**
41. Les trois familles de Ruines se génèrent, sans chevaucher les structures des autres mods ; leurs coffres
    Lootr contiennent des fragments.
42. Chaque Gardien se trouve avec la Boussole de résonance, se bat à plusieurs, et donne son Cœur à chaque
    participant ; l'arène se réarme.
43. Le Noyau de Fusion se forme, accepte mana Botania + FE + rotation Create, et produit sa recette ; JEI l'affiche.
44. La fusée tier 5 décolle vers le système Skyzer ; l'écran d'Ad Astra montre le système ; atterrissage sur la
    lune et sur la Cité Figée ; une station se construit en orbite des deux.
45. Le boss final se trouve et se bat sur la Cité Figée ; sa défaite met fin aux Chroniques du joueur et le boss
    reste disponible pour un autre joueur.
48. Cité Figée : îles générées sans trou ni coupure de chunk ; un pont de lumière réactivé reste allumé après
    redémarrage et pour un autre joueur ; une chute dans le vide tue.
49. Un défi de quartier réussi donne sa récompense, puis se réarme ; un second joueur peut le refaire.
50. Combinaison de Fusion : reconnue par Ad Astra (oxygène, froid), vol plané et sauts fonctionnels ; une
    combinaison Ad Astra seule permet aussi de survivre.
51. Lune : cratères de Fusionite, avant-postes, épaves et faune présents ; une pluie de météores se déclenche
    et dépose de la Fusionite.
52. Tempête de givre et Résonance se déclenchent sur la Cité et respectent leur config.
53. Équipement spatial : sur la Lune d'Ad Astra puis sur la Cité Figée, un joueur en armure de netherite avec
    une combinaison Ad Astra complète + masque + harnais + réservoir dans l'onglet survit ; réservoirs vides ou
    combinaison dans l'armure vanilla seulement = il suffoque. Le HUD d'oxygène d'Ad Astra affiche la bonne réserve.
54. Parachute, propulseur et rembourrage thermique font leur effet ; la bascule d'apparence est vue par les
    autres joueurs.
46. Les reliques s'équipent dans Curios et leurs effets se désactivent par la config.
47. Les apparitions de la faune ne font pas chuter les autres mobs du pack (comparer les comptes par catégorie
    avant/après sur une même zone).

**Spawn et structures**
55. Nouveau monde solo et nouveau serveur : le spawn apparaît au plus près du centre, raccordé au terrain sans
    falaise ni trou, et le joueur y réapparaît. Testé sur au moins : une graine plate, une graine vallonnée
    (collines au centre), une graine où (0, 0) est en océan (le spawn est déplacé sur la terre la plus proche),
    et une graine montagneuse (emplacement le moins mauvais + avertissement si rien n'est valable). Vérifier :
    pas de marche de plus d'un bloc dans la couronne, pas de caverne sous le spawn, avenues prolongées.
56. Dans la zone : coup d'épée entre joueurs sans effet, cassage et pose refusés (y compris par un déployeur
    Create), TNT et creeper sans dégâts, aucun mob hostile n'y apparaît ni n'y entre ; un admin avec
    `skyzer_beyond.spawn.bypass` construit librement.
57. Un `.schem` contenant un bloc d'un mod absent se pose avec le bloc de repli et un avertissement.
58. Au spawn : passer une Arche ouvre les warps et téléporte ; le Panthéon affiche le baltop à jour ; l'Autel
    donne la récompense du jour une seule fois ; chaque Plaque d'Ordre affiche la réputation ; le Présentoir ne
    montre que les kits du rang ; le Pupitre s'ouvre à la première connexion ; le Pylône annonce un événement
    lancé par `/skz event` ; un zombie poussé vers une Sentinelle est repoussé à la frontière.

**Général**
36. `runServer` démarre sans erreur du mod ; le pack complet (323 mods) démarre avec le mod, sans nouvelle
    erreur dans `logs/latest.log`.

**Équipages et Domaines** : critères 59 à 74, dans `CAHIER_EQUIPAGES_DOMAINES.md` (E11).

Les tests unitaires (JUnit) couvrent au minimum : calculs monétaires, durée et position d'un vol, marché
vivant, filtre du générateur de Contrats, combinaison de conditions de la Vigie, dérivation de mot de passe.

---

## 19. Jalons

L'ordre est **laissé au développeur** [décidé]. Proposition, du socle vers la vitrine :

| # | Jalon | Contenu |
|---|---|---|
| M0 | Squelette | Projet, dépendance Erinium, réseau, persistance, kit GUI à la DA (cadres, boutons, police) |
| M1 | Sceau | §4 (commencer par un essai de l'architecture A) |
| M2 | Économie | §5 : monnaie, Borne, `/pay`, journal |
| M3 | Commandes | §6.1, §6.2, kits |
| M4 | Comptoir + Messagers manuels | §7.1-7.4, terminaux manuels |
| M5 | Automatisation | §7.5 auto, FE, améliorations, OC2R, §8 marché vivant |
| M6 | Échanges | §9 : trade, Étal, annuaire, ordres, Relais postal, protection |
| M7 | Chroniques | §10 : moteur, éditeur, livre hub |
| M8 | Contrats + Ordres | §11 |
| M9 | Codex + connexion | §12 |
| M10 | Écrans | §13 |
| M11 | Vigie | §14 |
| M12 | Journal des actions | §6.3 |
| M12 bis | Lecteur `.schem`, pose avec adaptation au terrain, spawn auto + zone protégée, blocs et Sentinelles du spawn | §14 quater (tôt : le spawn est la vitrine du monde) |
| M13 | Ressources + Ruines + Sentinelles | §14 ter (structures, Codex dans les coffres) |
| M14 | Faune, montures, mini-boss | §14 ter |
| M15 | Gardiens + Noyau de Fusion + reliques | §14 ter |
| M16 | Équipement spatial (onglet, emplacements, intégration Ad Astra) + fusée tier 5 + système Skyzer + combinaison de Fusion + lune complète + stations | §14 ter |
| M17 | Cité Figée : îles, ponts de lumière, quartiers, boss final, événements, Contrats de la Cité | §14 ter |
| M18 | Équipages | `CAHIER_EQUIPAGES_DOMAINES.md` E3, ponts SecurityCraft, tourelles, Xaero (coéquipiers) |
| M19 | Domaines : protéger | E4.1 à E4.3, E5, banc d'essai commun (E10) |
| M20 | Domaines : vivre | E4.4 à E4.6, Parcelles (E6), carte Xaero |
| M21 | Retrait de FTB | essais du pack complet sur la copie, puis pack réel avec l'accord de Killian |
| M22 à M28 | L'Entrepôt | `CAHIER_ENTREPOT.md` : racks, rails, robots, fabrication, accès à distance (remplace AE2) |

Le socle MCEF (kit de pages, schéma `mod://`, pont, icônes d'objets) fait partie de M0 : tous les écrans en dépendent.

Chaque jalon se termine par : build vert, `runServer` démarré, critères du §18 concernés vérifiés en jeu
(via la procédure de verrou), commit + push, `tasks/todo.md` à jour.

## 20. Côté modpack (hors code du mod, à faire à l'intégration)

- Ajouter au pack : `erinium_rank_renewed-<ver>.jar`, `skyzer_beyond-*.jar`, `skyzer_beyond-earlywindow-*.jar`,
  `config/fml.toml` (`earlyWindowProvider`), mettre à jour `mods/_liste_fichiers.txt`. À terme, le launcher
  maison les distribue.
- Ranger les données de config du mod (shop, chroniques, contrats, kits) dans le dépôt du pack.
- Corriger la description CurseForge et la bannière (mods cités absents), en présentant les systèmes du mod.
- Voir `docs/ANALYSE_ET_PROPOSITIONS.md` §3 pour le nettoyage du pack (restes, recettes cassées, mods client
  à retirer du serveur, threading à tester).
