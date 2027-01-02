# Suivi — Skyzer Adventure Beyond

Plans d'exécution : `docs/superpowers/plans/` (index et règles : `docs/superpowers/plans/README.md`).
Contrat commun : `docs/ARCHITECTURE.md`. Lancer Minecraft : `docs/LANCER.md` (verrou obligatoire).

## Exécution autonome — à lire avant de commencer
1. Exécuter les plans **dans l'ordre ci-dessous**, tâche par tâche. Ne pas re-planifier ; un vrai défaut de plan
   se corrige dans le plan (petit commit séparé), avec une ligne dans `tasks/lessons.md`.
2. Commit puis `git push origin master` après chaque tâche vérifiée (fichiers de la tâche seulement).
3. Une validation de Killian (visuel, structure, musique, police, décision) **ne bloque pas le reste** : poser le
   provisoire prévu par le plan, cocher la tâche « en attente de validation » ci-dessous, passer à la suite.
4. Jamais toucher l'instance du pack de Killian ; les essais « pack complet » se font sur une copie.
5. Tout lancement de Minecraft : par le lanceur commun `D:\verrou-minecraft\lancer-minecraft.ps1` (voir `docs/LANCER.md`).
6. Tenir cette page à jour : cocher, noter les preuves courtes, les attentes de Killian et les écarts.

## État
- [x] Espace de travail Forge 47.4.20 (ForgeGradle 6, MixinGradle, MixinExtras, MCEF, jar earlywindow, JUnit,
      GameTests, dépendances exactes du pack) — build vert, chaîne des mixins prouvée en jeu par une sonde temporaire (refmap, application au runServer), retirée ensuite.
- [x] Plans M0a → M17 rédigés, audités contre le cahier (§0-§20, critères 1-58) et réconciliés (commit 0b7c151).

## Jalons, dans l'ordre d'exécution
Case cochée = code écrit, GameTests verts et vu en jeu (film). Ce qui reste est noté sur la ligne ; ce n'est pas sauté.
Les mentions « GameTests jamais lancés » des sections plus bas sont anciennes : 472/472 verts le 2026-12-10 (M0 à M13).
- [x] 1. M0a Socle serveur — FAIT le 2026-12-09 : 49 tests JUnit verts, `runGameTestServer` « All 30 required tests passed »,
      serveur dédié + client automate : film `videos/m0a.mp4` (17 étapes, aucun échec : /skz, bloc protégé posé, clic gauche
      maintenu sans effet, démontage accroupi + clic par le propriétaire, TNT sans effet, refus à un non-propriétaire).
      `world/skyzer_beyond/mail.dat` écrit, `serverconfig/skyzer_beyond-server.toml` ([core] journalFlushMillis = 1000),
      `config/skyzer_beyond/LISEZMOI.txt` installé, aucune ERREUR du mod au démarrage.
      Restent, non bloquants : `runServer -PsansOptionnels`, mesure `/forge tps` (dans un prochain créneau), et l'essai
      sur le **pack complet** — en attente de Killian (critère 36 non revendiqué).
      Côté modpack (à lui proposer, rien fait) : ajouter le jar d'Erinium Rank Renewed à l'instance et à `_liste_fichiers.txt` ;
      entrées `command_mapping.json` à compléter à l'étape M3.
- [x] 2. M0b Socle MCEF (film m0b). Reste : temps d'ouverture, clavier AZERTY, shaders (critères 37-40), mesures §17.
- [x] 3. M1 Sceau (films m1, m1b). Reste : deux clients, vrai monde solo, mesure < 300 ms.
- [x] 4. M2 Économie (film m2). Reste : critères 9 à 11 en jeu (relance, PvP, arrêt brutal), mesures.
- [x] 5. M3 Commandes (film m3). Reste : critère 31 à deux clients, /rtp avec claims FTB, mesures.
- [x] 6. M12bis .schem, spawn, zones (tâches 1-16, 18-27 faites, 180 GameTests verts, spawn vérifié sur serveur dédié, preuves dans docs/verifications/m12bis-spawn.md ; reste 17 pour les blocs du spawn (Sentinelle du spawn, Aubergiste et objets de taverne : validé par Killian le 2026-12-10), 28 après M8)
- [x] 7. M4 Comptoir + Messagers manuels (film videos/m4.mp4 à valider par Killian ; réserves ci-dessous « M4 — bilan »)
- [x] 8. M5 Automatisation + marché (film lot3). Reste : redstone et énergie des terminaux, OC2R, mesures.
- [x] 9. M7 Chroniques (film lot3). Reste : équipe FTB à deux clients, saisie à la souris dans l'éditeur, mesures.
- [x] 10. M6 Échanges (film lot4). Reste : deux vrais clients, plantage réel pendant un échange.
- [x] 11. M8 Contrats + Ordres (film lot4). Reste : mesures §17.
- [x] 12. M9 Codex + connexion (film lot5). Reste : Lootr, mesures.
- [x] 13. M10 Écrans hors jeu (film lot5). Reste : écran de chargement de démarrage en vrai, mesures, Tâche 16 (accord de Killian).
- [x] 14. M11 Vigie (film lot4). Reste : AE2 en jeu, sans AE2, mesures.
- [x] 15. M12 Journal des actions (film lot3). Reste : coffre pillé à deux clients, arrêt brutal puis relecture.
- [x] 16. M13 Ressources, Ruines, Sentinelles (film lot6, 518 GameTests verts). Génération en vrai relief **vue en jeu** (film lot7, 2026-12-11 : 9 Ruines et une géode). **Activé par défaut** (validé par Killian le 2026-12-11). À juger : le grand complexe de l'Engrenage filmé est en grande partie sous la colline.
- [x] 17. M15 Gardiens, Fusion, reliques (film lot6, 518 GameTests verts ; Ruines des Étoiles vues en vrai relief, film lot7). **Activé par défaut** (validé par Killian le 2026-12-11). Reste : difficulté réelle des combats.
- [x] 18. M14 Faune, montures, mini-boss : **vu en jeu** (film lot7, 2026-12-11, 196/196 étapes, `videos/lot7.mp4`, images relues). **Activé par défaut** (validé par Killian le 2026-12-11). Reste : difficulté réelle des mini-boss.
- [x] 19. M16 Espace : **vu en jeu** (film lot8, 2026-12-11, 125/125 étapes, `videos/lot8.mp4`, images relues ; textes d'Ad Astra en français, Fusionite au fond du cratère). **Activé par défaut** (validé par Killian le 2026-12-11).
- [x] 20. M17 Cité Figée : **vu en jeu** (film lot9, 2026-12-11, 135/135 étapes, `videos/lot9.mp4`, images relues). **Activé par défaut** (validé par Killian le 2026-12-11). Reste : à juger par lui : la raie du vide peut pousser un joueur hors d'un pont large de 3 blocs.
- [x] Après M8 : M6 Tâche 15 et M12bis Tâche 28 codées. Reste `/skz spawn regenerate` ou monde neuf.

## Décisions de Killian (2026-12-10)
- Musique de la taverne : les 7 morceaux CC0 proposés sont retenus. **Intégrés** ; le démarrage en jeu est confirmé au journal client (film lot7), personne ne l'a encore écoutée.
- Jalons M13 à M17 : **activés par défaut** le 2026-12-11. Un `skyzer_beyond-world.toml` déjà écrit garde ses anciennes valeurs : le supprimer ou passer les clés à `true`.
- Visuels et structures de M14, M16, M17 : **s'arrêter à chaque planche**, rien intégré avant son accord (la logique sans visuel peut avancer).
- M13 et M15 : activés avec les autres le 2026-12-11.
- Comptoir : refuser à l'enregistrement un prix de rachat supérieur au prix de vente. **Fait** : refus aussi entre articles
  d'un même objet, et rachat plafonné au plus bas prix d'achat pour un JSON incohérent (`ShopCatalog.buyback`).
- Vigie : ne lit que le réseau AE2 de son propriétaire ou de son équipe. **Codé** (`vigie.logic.NetworkAccess` : poseurs
  des contrôleurs, sinon de tous les nœuds) ; javac et JUnit 533/533, `ShopGameTests` et `Ae2VigieGameTests` (dont
  `leReseauDUnAutreNEstPasLu`) non lancés.

## Décisions de Killian (2026-12-09)
- M3 : le mod complète `command_mapping.json` d'Erinium (nœuds `skyzer_beyond.command.<nom>`), sans toucher Erinium
  ni une entrée existante ; `/ban`, `/kick`, `/msg`, `/tell`, `/w` vanilla remplacés ; `/ignore` = canaux privés seulement.
- M0a E12 : données sous `<monde>/skyzer_beyond/` (écriture atomique).
- M8 : la rareté et l'origine « butin seulement » relèvent la difficulté des contrats.
- M17 : Perle d'apnée obtenable aussi par la Fusion (ressources de la Cité) ; contrats de la Cité débloqués dès
  l'arrivée dans le système Skyzer, orbites comprises.

## En attente de Killian
- Validations listées dans `docs/superpowers/plans/README.md` (« Validations de Killian attendues »).

## Wiki (consigne de Killian, nuit du 2026-12-09)
- Règle permanente : chaque jalon livré ajoute/maj ses articles dans `wiki/data/fr.json` ET `en.json`, avec vraies captures (frames des films), rien d'inventé.
- ✔ Section Staff (commandes, permissions, fichiers) FR+EN ajoutée au wiki ; chaque jalon doit la mettre à jour.
- Fait : moteur + 3 articles (blocs protégés, écrans web, feuille de route). Pages activées via workflow `.github/workflows/wiki.yml`.

## M1 — Sceau : décision d'architecture (2026-12-09)
**Architecture A retenue** (essai en jeu, films `videos/m1.mp4` et `videos/m1b.mp4`, serveur dédié offline) :
1. écran Sceau affiché pendant la connexion (~4 s après le lancement du client, avec chargement MCEF) : oui ;
2. saisie avec accents (`éàç`) dans le champ masqué, clic de champ, Entrée : oui (Tab non éprouvé : touches du film passées sans scancode au premier essai, voir lessons) ;
3. 70 s sans saisie : coupure par le Sceau à 60 s, motif « Login timed out. » (traduction `kick.timeout`), pas de `slow_login` : oui ;
4. inscription puis entrée ; reconnexion même IP : pas d'écran (journal `ACCEPT_SESSION`) : oui ;
5. `sessionHours = 0` : mauvais mot de passe → nouveau défi (4 essais) ; 5 échecs → `trop d'échecs` + déconnexion ; reconnexion immédiate → `REFUSE_IP_LOCKED` ; après 65 s → défi de nouveau : oui ;
6. un seul mixin (`slow_login`), aucun access transformer : oui.
Tâches 8B, 9B, 10B : sans objet (A retenue).
Reste M1 : tâche 11 (`/sceau password`, bouton Échap), 12 (critères §18 n° 4-7 restants : pseudo en double, casse, limite IP, grep du mot de passe, solo/LAN), 13 (mesures), 14.

## Points ouverts (2026-12-09, après M0b / M1)
- **Icônes d'objets de la page web (M0b)** : `ItemIcons.render` rend 0 pixel non transparent (journal DEBUG « icône rendue : 0 pixels ») malgré
  projection/pile de matrices/états GL posés ; les cases de la démonstration restent vides. À résoudre avant M3 (Comptoir) : essayer le rendu
  dans le framebuffer principal puis lecture, ou `Screenshot.takeScreenshot` sur la cible.
- **Film** : au premier lancement la connexion peut se bloquer 30 s (« Failed to connect ») ; `film.ps1` relance le client une fois.
- **M0b** : essais D2 (temps d'ouverture), D3 (AZERTY/keyCode), shaders Embeddium + Oculus (critères 37-40), mesures §17 : restent à faire.
- **M1** : critères §18 n° 4, 5 (second client même pseudo / casse / limite IP) couverts par les tests unitaires de `SceauGate`, pas encore en jeu
  à deux clients ; n° 7 solo/LAN : les GameTests (connexion mémoire) montrent `activeFor = false`, pas encore un vrai monde solo ;
  tâche 13 (mesures < 300 ms) non faite ; `command_mapping.json` d'Erinium : ajouter `"sceau": "skyzer_beyond"` côté pack.

## M2 — avancement (2026-12-09)
- ✔ T1–T4 (Money, CurrencyMath, PaymentMath, journal, EconomyService, PaymentService), T6 (objets Éclats + textures SVG→PNG), T7 (/balance /pay /baltop /eco) : 63 GameTests passent.
- Côté modpack : `command_mapping.json` Erinium → `"balance"`, `"pay"`, `"baltop"`, `"eco"` : `skyzer_beyond`.
- Reste : T5 modèle Borne (Blockbench), T8 Borne (bloc/menu), T9 page MCEF, T10 récompenses, T11 intégrité, T12 classement, T13 film m2 + wiki, T14 mesures, T15 BDC.
- GameTest flaky constaté : ProtectionGameTests.demontageParLeProprietaire (« objet non rendu ») a échoué 1 fois sur 3 lancements ; à stabiliser (attente de l'entité objet).
- ✔ T8–T12 faits ; film `m2` (videos/m2.mp4, envoyé) : Borne en jeu, dépôt Maj+clic, « Tout déposer », retrait 155,60 → 205,70 − 155,60 = 50,10 ⟡ ; `/balance`, `/baltop`. Article wiki « Les Éclats et la Borne » FR+EN.
- Corrigé en passant : `HybridWebScreen` ne transmettait pas à la page les clics hors du cadre 176×166 (cartes latérales) ; modèle de bloc `scale` doit être un tableau.
- Reste M2 : n°9 (taxe 5 %, relance serveur), n°10 (PvP/Corpse, pack complet), n°11 (arrêt brutal), n°36 pack, T14 mesures, T15 BDC.

## M3 — avancement (2026-12-09)
- ✔ T1–T16 codées et poussées ; GameTests essentials (joueurs, téléportation, homes, warps, tpa, back, rtp, msg/ignore, nick, utilitaires, kits, sanctions, inspection, broadcast/sudo) : 122 verts avant ajout de invsee/broadcast/sudo (relance en attente du verrou).
- ✔ T17 contrôle des traductions : `LangParityTest` et `WebResourcesTest` verts, aucun texte rédigé en dur hors données saisies.
- Reste : relance des GameTests complets, T18 vérification en jeu (`runServer` + 2 clients : critère 31, `command_mapping.json` côté pack, `/rtp` avec claims FTB, `runServer -PsansOptionnels`), film `m3` (scénario écrit : `M3Scenario`), T19 mesures `/forge tps`, article wiki M3 FR+EN, notes BDC (retrait d'une commande vanilla par réflexion Brigadier ; mixin `Entity.broadcastToPlayer` ; `ServerTickEvent` des délais).
- Simplifications notées : cooldown de `/tpa` appliqué à l'arrivée du demandeur (pas à l'envoi) ; la barre d'action de décompte envoie un message système chaque seconde.
- ✔ M3 clos (2026-12-09) : 125/125 GameTests verts ; `runServer` « Done (1.9 s) » sans erreur skyzer, `runServer -PsansOptionnels` « Done (2.4 s) » ; `command_mapping.json` contient home, warp, tpa, msg, ban, sudo, kit, invsee, vanish → `skyzer_beyond` ; film `videos/m3.mp4` envoyé ; wiki FR+EN ; 3 notes BDC.
- Non vérifié en jeu (reporté) : critère 31 à deux clients (coups pendant /tpa, `rank perm set`), `/rtp` avec claims FTB réels, mesures `/forge tps`, écrans `/invsee` avec Maj+clic, capture wiki.

## M4 — bilan (2026-12-09 / 10)
- Preuves en jeu (film `videos/m4.mp4`, 6 min 48, relu par planches d'images) : achat direct puis vente au Comptoir, solde et historique ; éditeur du catalogue (JSON réécrit sur disque : `buyPrice` du desh 1500 -> 300) ; commande à ~3 000 blocs avec statut ALLER/RETOUR et « No forced chunk in any dimension » aux trois relevés ; tampon rempli puis vidé ; Messager visible à l'arrivée au Comptoir ; frais inter-dimension plus élevés (6,01 contre 3,99) ; non-staff : pose refusée (« Only staff can place a Counter. »), clic gauche maintenu et TNT sans effet.
- Redémarrage en plein vol (critère 15) : prouvé par les données, pas à l'écran. Serveur arrêté pendant l'ALLER (`m4r1`), relancé : à l'arrêt suivant `messenger.dat` n'a plus de vol et le terminal détient en attente les 5 lingots. Le client de `m4r2` n'a pas réussi à se connecter (deux passages), donc aucune image de la reprise.
- Mesures (GameTest `mesureDuPasAvecMilleVols`, 1 000 vols, 20 pas) : moyenne 110 puis 118 µs, max 319 puis 684 µs (deux passes). `/forge tps`, taille du JSON des pages et temps d'ouverture : non mesurés.
- GameTests : 231, monde neuf : 230 verts, 1 rouge `rtparrivesurunsolsec` (instable connu, délai 1800 ticks). Sur un `run-gametest/world` non effacé, `checkoututilise…` et `etatposeapresdemarrage` échouent aussi (état persistant) : effacer le monde avant la suite.
- Non vérifié : éclat violet inter-dimension (jamais visible à l'image), décollage du Messager (à peine visible), deux clients (non-staff simulé par `/deop`), shaders Embeddium + Oculus, pack complet.
- Visuels du Comptoir, des terminaux et du Messager : validé par Killian le 2026-12-10, modèles définitifs intégrés (`art/modeles/blocs/`).
- Icônes des améliorations de Messager : validé par Killian le 2026-12-10, intégrées.
- A voir par Killian : l'éditeur accepte un prix de rachat supérieur au prix d'achat (desh du film : achat 3,00, rachat 6,00, 0 avertissement) : argent infini si le staff se trompe. Corrigé (décision du 2026-12-10, ci-dessus).


### M4 — retouches du 2026-12-10, À VÉRIFIER EN JEU puis refilmer
Faites et vérifiées par compilation et JUnit seulement (Killian jouait : aucun Minecraft lancé, GameTests compris).
- [ ] GameTests sur un monde neuf (nouveau cas `sell_above_buy` dans `ShopGameTests` ; cases de l'éditeur déplacées).
- [ ] Écrans hybrides en jeu, image plein format, à 854x480, 1280x720, 1920x1080 et échelles 1 à 4 : terminaux
      (liste latérale qui défile, lisibilité à zoom réduit), Borne, éditeur (240 unités : 12 lignes, formulaire, cases).
- [ ] Refilmer m4 (`tools/film/film.ps1 -Jalon m4 -ArgsGradle '-PsansOptionnels'`), fenêtre sur le second écran,
      verrou §11. Scénario réécrit et jamais joué : caméra qui suit le Messager, terminal à 60 blocs, salle du Nether,
      refus du rachat dans l'éditeur. Contrôler chaque légende sur les images (éclat violet, décollage, arrivée) et
      les durées (jambes de 60 s au plus).
- [ ] `m4r1` / `m4r2` : durées changées (8 blocs/s, jambes de 60 s) ; reconnexion du client après relance non
      diagnostiquée (poignée de main FML commencée côté serveur, aucune réponse du client journalisée avant l'abandon).
- [ ] Le film `videos/m4.mp4` actuel date d'avant ces retouches : ne pas l'envoyer.

## M12 — avancement (2026-12-10)
- ✔ T1–T7 codées (paquet `actionlog`), T8 : GameTest de charge écrit. JUnit du paquet et compilation : voir le dernier commit M12.
- [ ] `runGameTestServer` : 15 nouveaux GameTests (`gametest/actionlog`), dont `ContainerClickMixin` (coffre partagé) à prouver.
- [ ] T8 : relever la ligne `ACTIONLOG_LOAD` du journal ; objectif < 0,5 ms/tick. **Aucun chiffre mesuré à ce jour.**
- [ ] T9 en jeu : coffre pillé à deux clients (critère 32), arrêt brutal puis relecture, `/skz actionlog stats` et `/forge tps`.
- [ ] Boutons de page cliquables du chat et lisibilité des lignes, à voir en jeu. Aucun visuel (pas d'écran).
- Relecture (2026-12-10) : prises et dépôts mesurés geste par geste (clic, bouton de menu, livre de recettes, fermeture) ;
  seaux journalisés et bloqués en inspection ; un groupe d'écriture en échec ne bloque plus les autres. GameTests ajoutés :
  entonnoir, coffre cassé, table d'enchantement à deux, pupitre, livre de recettes, seaux, seau en inspection (à lancer).
- Limites connues : feu, pistons, chaudrons non journalisés ; transferts sans clic d'autres mods (JEI, tri d'inventaire)
  non mesurés ; contenu des
  réseaux AE2 invisible.

## M7 Chroniques — avancement (2026-12-10)
- ✔ Tâches 1 à 15 codées : paquet `chronicles` (modèle, dépôt JSON, progression par équipe, suivi des 12 objectifs,
  commandes `/skz chronicles`, livre et onglets, éditeur), pages `book` et `chronicles_editor`, toast, prologue de
  démonstration (8 quêtes), wiki FR+EN. `./gradlew test` : 361 tests, 0 échec. Pages rendues hors du jeu dans Edge sans
  fenêtre avec un faux état : aucune erreur JavaScript (ce n'est pas un essai en jeu).
- [ ] `runGameTestServer` : 26 nouveaux GameTests (`ChronicleGameTests` 21, `ChroniclesEditorGameTests` 5), jamais lancés.
- [ ] Démarrage serveur avec et sans FTB Teams (`-PsansOptionnels` : build non lancé non plus).
- [ ] T16 en jeu : touche K et livre donné, clic sur quête, case, livraison, réclamation, toast et son, éditeur à la
      souris (créer, lier par Maj+glisser, clic droit, sélecteur « oak », accents, pavé numérique), captures.
- [ ] T17 : deux clients dans une équipe FTB (critère 26), mesures de charge (`/forge tps` avec les contrôles chaque
      seconde). **Aucun chiffre mesuré.**
- [x] Icône du livre des Chroniques : validé par Killian le 2026-12-10, intégrée.
- [ ] Visuel provisoire, à valider par Killian : texture du toast (dessiné en rectangles).
- Reste pour Killian / contenu : les chapitres des Actes I à III (seul le prologue de démonstration existe).
- Écarts au plan : voir `DECISIONS_AUTONOMES.md` (lignes M7).

## M5 — avancement (2026-12-10)
- ✔ Tâches 1 à 7 et 9 codées ; compilation et `./gradlew test` verts (361 tests JUnit, 0 échec). Rien n'a été lancé en jeu.
- [ ] `runGameTestServer` : 33 nouveaux GameTests (`MarketGameTests` 5, `UpgradeGameTests` 4, `AutoTerminalGameTests` 16,
      `TerminalApiGameTests` 6, `AutoPerfGameTests` 2). `UpgradeGameTests` et `TerminalGameTests` (compte les cases
      d'amélioration) touchent M4 : relancer toute la passe.
- [ ] Démarrages `runServer`, `runServer -PwithOc2r`, `runServer -PsansOptionnels` (critère 36, jamais fait pour M5).
- [ ] Critère 17 : redstone vers une interface AE2, FE vide, puis coffre Sophisticated Storage sur une copie du pack.
- [ ] Critère 18 : expédition auto, 255 ne part pas, 256 part, pas de second Messager avant le retour.
- [ ] Critère 19 : `marketHourTicks = 1200` le temps de l'essai (remettre 72000), 1 000 fer, ▼ puis ▲, `/skz market`.
- [ ] Écrans à voir en jeu : terminaux automatiques (les deux), bouton « Marché » de l'éditeur du Comptoir, cases
      d'amélioration, case « Autoriser le pilotage par ordinateur » (onglet Statut des terminaux manuels).
- [ ] OC2R : ordinateur relié, `getBalance()` puis `buy("minecraft:iron_ingot", 4)`, refus si la case est décochée.
- [ ] Mesures §17 : lire les lignes `auto.step` et `market.snapshotPass` du journal, puis `/forge tps` avec 20 terminaux.
      **Aucun chiffre mesuré à ce jour.**
- [x] Icônes des 8 améliorations : validé par Killian le 2026-12-10, intégrées.
- [x] Visuels des 2 terminaux automatiques : validé par Killian le 2026-12-10, modèles définitifs intégrés (`art/modeles/blocs/`).
- Recettes Mekanism : format relevé dans le jar du pack, jamais chargé (Mekanism absent du dev) ; à vérifier sur la copie du pack.
- Serveur Linux : `oc2rnet.dll` (réseau d'OC2R) est natif Windows ; le périphérique des terminaux utilise le bus local et
  n'en dépend pas (non vérifié sur Linux).

## Passe de fin de lot M5 + M7 + M12 (2026-12-10)

- GameTests : 305 sur 305 verts (monde et config effacés, 05:11). Seul correctif : le test de charge M12 vide son volume.
- `ACTIONLOG_LOAD` : 0,007 ms/tick en moyenne, 0,11 au maximum, 20 joueurs fictifs (cible < 0,5).
- Reste : relecture du code des trois lots, essais en jeu, build `-PsansOptionnels`.

## Relecture M5 : terminaux (2026-12-10)

- Corrigé : reprise d'un terminal par un autre joueur (identifiant neuf, ancien remboursé et servi au Relais postal) ;
  terminal jamais reposé soldé après `messenger.removedTerminalGraceSeconds` (600 s, [proposé]) ; expédition filtrée par la
  réputation et suspendue après un voyage entièrement refusé ; maj-clic partiel enregistré ; déclenchement impossible
  retiré ; « seuil de stock » refusé sans stockage lisible ; index de rachat par objet.
- [ ] `runGameTestServer` : `TerminalHandoverGameTests` (8 essais), compilés mais jamais lancés.
- [ ] Limite connue : une sortie à cases toujours vides (tuyau « aveugle ») reste comptée comme vide en « seuil de stock ».

- Vu en jeu (1280x720) : bas du panneau latéral des terminaux automatiques coupé. Rangée fixe `#foot` (case ordinateur, Enregistrer) ; rendu vérifié hors jeu dans Edge (427x240 et 320x240, FR et EN), pas encore en jeu.
- `/skz market` affiche le nom de l’article, plus son identifiant.

## M7 — correctifs de relecture (2026-12-10)

- ✔ Ids de quête jamais réutilisés ; droits « command » ; délai minimum des répétables ; réclamation non marquée si une
  récompense manque ; compteurs par clé d'objectif et réévaluation après rechargement ; réclamations par équipe ;
  `reset` limité à sa progression ; taille d'état bornée ; brouillon de l'éditeur fusionné ; petites fenêtres ; texte d'XP.
- [ ] `runGameTestServer` : 9 nouveaux GameTests (`ChronicleGameTests` 6, `ChroniclesEditorGameTests` 3), jamais lancés.
- [ ] En jeu : éditeur (ET/OU ou déplacement pendant une saisie non enregistrée), livre et éditeur en petite fenêtre.
- 2026-12-10 06:06 : relecture des trois lots (défauts bloquants dans les trois, corrigés), puis GameTests 330 sur 330 sur monde plat.
- Essai en jeu `lot3` (06:23) : livre, éditeur, terminaux automatiques, marché et journal vus à l'écran, un seul client, sans les mods optionnels. Non essayés : redstone et énergie des terminaux, OC2R, deux joueurs, FTB Teams, saisie à la souris dans l'éditeur.
- À regarder : à la première arrivée, le joueur peut apparaître collé à un mur du spawn (supposé : rayon d'apparition vanilla).

## M8 — contrats et Ordres (2026-12-10)

- ✔ Tâches 2 à 18 codées (générateur, contrats, rerolls, réputation, titres, cosmétiques, classements, catégories,
  écrans « contracts » et « plaque_ordre », blocs, commandes `/skz contracts report|rebuild`, wiki FR+EN).
- ✔ `javac` de main, test et devcontent, et les 404 tests JUnit, passés sans Gradle (verrou tenu par un autre projet).
- ✔ Pages rendues hors jeu à 320x240 avec un faux état (navigateur, pas MCEF) : boutons atteignables, liste défilante.
- ✔ Gradle `compileJava compileTestJava compileDevcontentJava test` : BUILD SUCCESSFUL, 404 tests, 0 échec.
- [ ] `runGameTestServer` : `ContractsGameTests` et `GeneratorGameTests`, écrits et compilés, jamais lancés.
- [ ] Tâches 19 et 20 (essais en jeu, mesures §17) : rien n'est fait, aucun chiffre mesuré. Relever la durée de la
      ligne `[Contrats] pools : … collecte … ms` (la collecte se fait sur le thread serveur).
- [x] Tâche 1 : visuels du Tableau et des plaques validés par Killian le 2026-12-10, modèles définitifs intégrés.
- **Chantier de Killian** : barèmes (`rewards.json`), pools de récompenses (un seul lot d'exemple : 4 fioles
  d'expérience), paliers (500 / 2 000), titres et cosmétiques, mots interdits et listes noires.
- Écarts au plan : reroll refusé sur une livraison commencée (`STARTED`) ; objets renommés non livrables ;
  Overworld hors des cibles d'exploration ; cadres d'avatar ajoutés à `Kit.AVATAR_FRAMES` (le plan et M0b ne
  concordaient pas) ; pools non construits sur le serveur de GameTests ; `contractsProgressIsPatched` remplacé par
  `progressNotifiesTouchedContracts` (écouteur, pas de lecture des paquets) ; `titleStripsSectionSign` vérifie le
  texte, pas un fichier de titres.
- Limites connues : boss compté au seul tueur ; une récompense d'un mod retiré est sautée (journal).
- ✔ Correctifs de relecture (2026-12-10) : récolte comptée à la création seulement (butin de mob, pêche, atelier,
  four), livraison des seuls objets neufs sans données, Acte lié à la dimension, mort ignorée, structures sans biome
  écartées, exploration jamais tirée sur place, cosmétique de genre changé, `reroll_prices = ","`.
- Restes : l'Acte des butins de coffre et du troc se devine au nom de la table ; les cultures et le minage ne sont
  plus proposés en récolte ; un objet de mod qui porte toujours des données ne peut pas être livré (liste noire).

## M6 Échanges — avancement
- [x] Tâches 1 à 12 : réglages, correspondance et remise d'objets, échange à distance, Étals, annuaire, ordres d'achat,
  Relais postal, pages web, recettes, wiki FR/EN (Staff compris).
- [x] `compileJava compileTestJava compileDevcontentJava test` sur l'arbre fusionné avec M8 : 415 tests JUnit verts.
  Recherche d'annuaire mesurée en JUnit (hors jeu, 1 000 Étals de 12 offres) : 1,3 ms sans texte, 2,3 ms avec.
- [ ] GameTests `gametest/exchange/` écrits, **jamais lancés** (dont `DIRECTORY_SEARCH`, tâche 13).
- [x] Relecture : reprise après plantage (`TradeRecovery`), correspondance d’objets stricte, Étal refusant mort et
  spectateur, délai et limite de non lus des messages (JUnit ; GameTests ajoutés, à lancer).
- [ ] Essais en jeu : aucun (écrans à 320x240 et grande échelle, deux clients pour l'échange, Étal contre un coffre
  Create/AE2, objets des mods).
- [x] Visuels de l'Étal et du Relais postal : validé par Killian le 2026-12-10, modèles définitifs intégrés (`art/modeles/blocs/`).
- [x] Tâche 15 (avatar et cadre de profil dans l'échange) : codée, voir « Avatar et cadre de profil ».
- Limites connues : récolte gonflable en posant et recassant un bloc, par des recettes réversibles ou en cassant un
  conteneur ; un objet jeté qui fusionne avec une pile naturelle perd sa marque ; boss compté au seul tueur ;
  exploration validée aussitôt si le joueur est déjà sur place ; une récompense d'un mod retiré est sautée (journal).

## M11 Vigie — avancement (2026-12-10)
- [x] T1 logique pure et JUnit ; T3 bloc, redstone ; T4 nœud AE2 (1 canal), stock, recette conditionnelle ; T5 écran MCEF
      et écran de face ; T7 GameTest de charge écrit. Page rendue hors jeu dans Edge à 320x240 et 640x480 (faux état).
- [x] T2 modèle 3D de la Vigie : validé par Killian le 2026-12-10, modèles définitifs intégrés (`art/modeles/blocs/`).
- [ ] `runGameTestServer` : `VigieGameTests` (11), `VigiePerfGameTests` (1, ligne `vigie.step` à relever),
      `Ae2VigieGameTests` (3) : écrits, jamais lancés. `findFuzzy` : retenu sur lecture du bytecode d'AE2 15.4.12
      (variantes d'un objet non endommageable toutes rendues), à confirmer par `variantesNbtCompteesSelonLaCorrespondance`.
- [ ] `runServer -PsansOptionnels` (critère 36) et chargement d'un monde avec une Vigie sans AE2.
- [ ] T6 en jeu (critère 35, shaders, échelles 1 à 4, saisie pavé et accents), `/forge tps` avec 20 Vigies, 10 ouvertures
      d'écran chronométrées. **Aucun chiffre mesuré.**
- Limites connues : l'onglet « Tous les objets » cherche sur l'identifiant et le nom anglais (le serveur ne connaît pas la
  langue du joueur) ; l'onglet « Réseau » filtre aussi les noms traduits sur les 300 premiers objets par quantité.
- Article de BDC à écrire après la preuve en jeu : nœud AE2 par la capability `IN_WORLD_GRID_NODE_HOST`, et cache
  d'inventaire d'AE2 recalculé au plus une fois par tick et par réseau.

## Fin de lot M6, M8, M11 (2026-12-10)
- Trois relectures indépendantes, défauts corrigés ; GameTests 411 sur 411 (08:52, monde plat, sans le pack complet).
- Trouvé par les essais : l'accueil du spawn fermait un échange en cours (corrigé).
- Film `videos/lot4.mp4` (09:18, aucun blocage) ; relu : noms du Panthéon et texte d'un courrier illisibles, corrigés, seconde prise.
- Non essayé : deux vrais clients, plantage réel pendant un échange, FTB Teams et FTB Chunks, pack complet, mesures de performance (hors `ACTIONLOG_LOAD` et collecte des pools : 366 ms au premier calcul, 240 ms de calcul).
- En attente de Killian : visuels de l'Étal, du Relais, du Tableau, des plaques et de la Vigie ; la Vigie sur le réseau AE2 d'un autre (réglé le 2026-12-10) ; minage retiré de la « récolte » des Contrats (les cultures mûres comptent).
- M6 Tâches 14 et 15 : faites le 2026-12-10 (section « Avatar et cadre de profil »).

## Avatar et cadre de profil — M6 T15 et M12bis T28 (2026-12-10)
- [x] Échange : tête et cadre en tête de chaque colonne (`me.avatar`, `partner.avatar`). Panthéon : `avatar` sur chaque
      entrée, tête affichée pour les trois premiers de chaque classement ; le rang affiché suit enfin la page (11, 12…).
- [x] `javac` (main, devcontent, test) et 439 tests JUnit verts sans Gradle. Pages rendues hors jeu dans Edge avec un
      faux état (échange à 320x240, Panthéon à 960x540 et 640x480) : ce n'est pas un essai en jeu.
- [ ] GameTests `cadreDuPartenaireDansLEtat` et `pantheonPorteLeCadre` : compilés, jamais lancés.
- [ ] En jeu : cadres vus des deux côtés avec deux clients, têtes au Panthéon (vraies peaux), captures.
- [x] M6 Tâche 14 : formes générales versées dans la BDC (reprise après arrêt brutal, contenant rempli).
- À faire : M6 Tâche 15 (M8 est là), M6 Tâche 14 (note BDC).

## M10 Écrans hors jeu — avancement (2026-12-10)
- [x] Tâches 1-11 : code, ressources, tests. `javac` direct + JUnit (verrou pris, pas de Gradle) : 470/470 verts, dont le jar de service ; `node --test tools/branding/test_derive_layers.mjs` vert (RMSE 0,029 avec background_4k.png). Page d’accueil rendue hors jeu avec Edge à 320x240 et 427x240.
- [ ] À faire dès que le verrou est libre : `./gradlew build` (build.gradle modifié, jamais exécuté), `runGameTestServer` (ScreensGameTests jamais lancés).
- [ ] Tâches 12-14 : serveur dédié, vérification en jeu (critères 33, 34), mesures. Rien n’est lancé, aucun chiffre.
- [ ] Tâche 16 : non commencée (accord de Killian par action ; aucun fichier de l’instance modifié, `branding/` seulement lu).
- Visuels en attente de validation : calques `art/loading/` (aperçu `art/loading/apercu.html`), citations, palette. Scène redessinée de zéro le 2026-12-10 (consigne de Killian : rien du pack ; `tools/branding/scene.html`). Les cartes F3 suivent la palette d’IDENTITE.
- Écarts au plan : calques dessinés (plus dérivés du pack) ; logo en Cinzel dans le calque `logo.png`, pas de second logo HTML ; repli de l’overlay sur celui de vanilla (pas Forge) ; accueil en échec -> `TitleScreen` vanilla (l’écran « navigateur indisponible » n’a ni Solo ni Multi) ; la page reçoit le manifeste par son état initial (`connect-src 'none'`) et ne voit pas les calques remplacés du dossier config ; identifiants de réglages `screens.loading_animations` / `screens.f3_cards` (majuscules refusées par ClientSettings).

## M9 Codex + connexion — avancement (2026-12-10)
- [x] Tâches 2 à 10 : code, ressources, pages `codex` et `daily`, wiki FR+EN avec la partie Staff.
- [x] `javac` (main + jar de service, devcontent, test) et 481 tests JUnit verts, sans Gradle (verrou pris). Pages
      rendues hors jeu dans Edge à 320x240 et 427x240 avec un faux état : ce n'est pas un essai en jeu.
- [ ] Verrou libre : `./gradlew build` puis `runGameTestServer` (GameTests `gametest/codex/*` compilés, jamais lancés).
- [ ] Lootr : ajouté **à la demande** (`-PavecLootr`), jamais lancé. Vérifier qu'un coffre Lootr reçoit des
      fragments par joueur, puis décider s'il rejoint les lancements de développement par défaut (écart au plan).
- [ ] Tâches 1 (visuels des blocs et des Fragments, Plans et Boussole : validé par Killian le 2026-12-10, intégrés), 11 (en jeu), 12 (mesures), 13 étape 0 (spawn revérifié
      avec l'Autel).
- Contenu à écrire par Killian : textes des collections, taux de chute, récompenses des 28 jours.
- Pour M14, M15, M17 : collection = `defaults/skyzer_beyond/codex/<id>.json` + ligne dans `index.txt`, quatre familles
  exigées, index de fragment à partir de 0 ; textes du code commun par `codex.CodexText` ; M15 implémente
  `codex.ResonanceLocator` (l'objet Boussole appartient à M9).
- Corrigé : `archiviste_skyzer` est dans `titles/titles_codex.json`, copié aussi sur une installation existante.
- Film `videos/lot4.mp4` refait à 10:42 et envoyé : Panthéon et courrier lisibles, banc de film adapté à l'accueil Skyzer.

## M9, M10, avatar et cadre (2026-12-10)
- Codés, relus, dix défauts corrigés. GameTests 440 sur 440 (avant les correctifs de relecture). Aucun film propre à M9 et M10 : à faire.

## M13 Ressources, Ruines, Sentinelles — avancement (2026-12-10)

Livré et compilé, 513 essais JUnit réussis (javac + lanceur JUnit, sans Gradle). **GameTests écrits, jamais lancés.
Rien d'essayé en jeu** (ni serveur, ni client).

- Fait : Sève et Fusionite (blocs, objets, tags, recettes), géodes, porte et socle à Sève, 12 `.schem` et leurs
  aperçus 3D (`structures/ruines/`), butin, 9 structures et ensembles, suivi exploré/pillé, 4 Sentinelles, rumeur,
  `/skz ruins`, wiki.
- Modèles, textures et animations des quatre Sentinelles, œufs et objets de Sève et de Fusionite : validé par Killian le 2026-12-10, intégrés
  (sources `art/modeles/`).
- **En attente de validation de Killian** : structures (`structures/ruines/CONCEPTION.md`), textures des blocs encore
  provisoires, chiffres des Sentinelles, textes de la quête et des rumeurs. Rien ne se génère tant que `ruins.generate` et `sapGeodes.generate` sont à `false`.
- Non fait : essais en jeu (T15), mesures (T16), essai avec Lootr, visuel du rayon (particules vanilla à la place).
- Serveurs déjà installés : `codex_loot.json` n'est pas réécrit, la règle des grands complexes est à ajouter à la main.
- Défauts corrigés après relecture (2026-12-10) : évitement par tag `ruins_avoid` (plus de « all », que
  `ironwood_gour_plateau`, spacing 4, rendait toujours vrai), repli à la vitre des deux terminaux, rumeur qui écarte les
  Ruines absentes des chunks générés, provocateur ciblable à 32 blocs, porte et socle de joueur rendus. GameTests du
  plan écrits (`WorldGameTests`, `rumeurNommeUneRuine`), toujours jamais lancés.

## Fin de lot M9, M10, M13 (2026-12-10, midi)
- Film `videos/lot5.mp4` envoyé (M9, M10, avatar et cadre) : relu. Corrigés en route : le dernier plan du Codex détruisait ce qu'il donnait ; notification coupée ; « 1 jours ».
- M13 : codé, relu (BLOCK), cinq défauts corrigés. Génération des Ruines et géodes coupée : attend la validation des aperçus 3D et des visuels (aperçus à régénérer, `structures/ruines/apercus` absent).
- M13 non fait : essai Lootr, vérification en jeu, mesures, aucun film.
- À signaler à Killian : une Sentinelle ignore désormais les dégâts d'un joueur à plus de 32 blocs de son poste.

## M15 Gardiens, Fusion, reliques — avancement (2026-12-10)

Livré et compilé (javac), 540 essais JUnit et 19 du jar de chargement réussis. **GameTests écrits
(`GuardianGameTests`, `FusionGameTests`, `RelicGameTests`), jamais lancés. Rien d'essayé en jeu.**

- Fait : trois Gardiens, arènes et butin par participant, Boussole, Panthéon, rumeur, `/skz guardian` ; multiblock de
  Fusion, ports, recettes, écran, JEI, améliorations ultimes ; onze reliques ; textes FR/EN ; wiki.
- Coupé par défaut : `guardians.enabled` et `fusion.enabled` (`skyzer_beyond-world.toml`).
- Trois Gardiens et trait stellaire, Cœurs, alliages, composants, reliques, emplacement Curios : validé par Killian le 2026-12-10, intégrés
  (Gardiens à environ 3,5 blocs, boîte portée à 3,5 de haut).
- **En attente de validation de Killian** (reste) : `docs/apercus/m15-gardiens.md` et
  `docs/apercus/m15-fusion-reliques.md` (blocs, chiffres, textes).
- [x] `./gradlew compileJava compileTestJava compileDevcontentJava test` : BUILD SUCCESSFUL (extraction de Ponder et Flywheel
      comprise).
- [x] `runGameTestServer` : 508/508.
- [ ] Essais en jeu (T18), mesures (T19), film.
- [x] Relecture M15 (2026-12-10) : riposte à travers un abri, pas d’éveil en Paisible, fusion gardée quand une entrée manque,
      contenu des ports mana/énergie gardé au démontage, port refusé à un second Noyau, participation sur les dégâts réels.
      Deux échecs GameTest corrigés (Boussole, kit de départ des joueurs d’essai). **GameTests à relancer.**
- 2026-12-10 : direction visuelle (scène d'accueil) validée par Killian ; déclinaisons du pack dans `art/pack/` (non installées dans l'instance : accord à demander).
- 2026-12-10 : planches M14 (`art/planches/m14/`) **validées** par Killian (« parfait ! ») : les modèles en jeu doivent les reproduire.
- 2026-12-10 : Killian **valide les films** M4, lot3, lot4 et lot5 (M4 à M12, M9, M10).

## M14 Faune, monture, compagnon, mini-boss — avancement (2026-12-10)

- [x] Modèles, textures et animations convertis des planches validées (`art/planches/m14/convertir.py --verifier`, écart de rendu simulé 0,001 %) ; icônes et œufs neufs (`icones.py`).
- [x] Faune, Planeur, Glaneur, mini-boss, restauration de Ruine, recensement, données, wiki FR+EN.
- [x] javac des quatre jeux de sources + JUnit direct : 549/549 (le verrou était pris, Gradle non lancé).
- [ ] `./gradlew compileJava compileTestJava compileDevcontentJava test` quand le verrou est libre.
- [ ] Lancer les GameTests (`FaunaGameTests`, `MountGameTests`, `MiniBossGameTests`).
- [ ] En jeu : rendu des modèles et animations, vol du Planeur à deux, Glaneur, trois mini-boss, apparitions, critère 47 (`outils/essai-faune`).
- [ ] Film pour validation, puis activation par Killian.
- 2026-12-10 : planches des visuels provisoires (`videos/planches_a_valider/`) validées sur le principe ; **validation définitive seulement sur les vrais modèles 3D et textures** (Killian).
- 2026-12-10 : Killian **valide les douze Ruines retouchées** (`f76b71c`), les créatures, icônes et blocs. Génération toujours coupée jusqu’à la vidéo M13/M15 ; terrain autour des ruines Engrenage à voir en jeu.

## Modèles de blocs et drone Messager (2026-12-10)

- [x] Validé par Killian le 2026-12-10, modèles définitifs intégrés (`art/modeles/blocs/`) : modèles, textures, blockstates, icônes des cristaux, Autel (64 x 64 + glowmask), Messager.
- [x] Occlusion, formes de sélection, voile de l'Arche, écran de la Vigie, hauteur des icônes du Présentoir ; générateurs provisoires des blocs retirés.
- [ ] En jeu : chaque bloc posé contre des voisins (trous, ombres dans les creux), orientation des quatre côtés, écrans (Vigie, Panthéon, Présentoir), Autel, Messager en vol, icônes des blocs hauts (Pylône, Vigie) qui peuvent déborder de leur case.

## M16 Espace — reste à faire (2026-12-10)
- [x] 2026-12-10 : les 8 planches `videos/planches_m16/` validées par Killian ; intégrées dans `src` (`py art/modeles/espace/integrer.py` régénère modèles, textures, armure, ciels et `.schem`). Sols lunaires en variantes aléatoires ; épaves retouchées (cuivre ciré, proue, dérive à balise, ailes), même style.
- [x] Structures posées : `schem/moon/`, `moon_outpost` et `moon_messenger_wreck` (`gate: space`, `max_slope`), ensembles 40/16/716253 et 24/8/716254, plans du Codex dans le butin. Le grand avant-poste garde son pupitre vide (repère `plan` retiré : aucun effet en jeu).
- [ ] Lancer les GameTests (m16*), puis les vérifications en jeu des tâches 21 et 22 du plan : écran Équipement, jauge d’oxygène d’Ad Astra, apparence, parachute, propulseur, Fusion, fusée, voyage aller-retour, Lune, météores, faune ; serveur dédié.
- [x] Masque, harnais, réservoirs, propulseur et doublure dessinés sur le joueur (apparence « combinaison »), liserés lumineux de la Fusion.
- [ ] En jeu, à regarder : placement de l'équipement sur le joueur (nu et en armure, accroupi), fusée (monde, main, icône), météore, couronne du soleil, avant-postes et épaves dans le relief, épaves lisibles.

## M17 Cité Figée — avancement (2026-12-10)

- [x] Générateur d'îles, ponts, quartiers, défis, boss final, Contrats, événements, mobs, données, écran d'énigme ; coupé par défaut (`city.enabled` et `space.enabled`).
- [x] Modèles, textures, ciels et huit structures (`art/modeles/cite/`, notice `LISEZMOI.md`) ; sept planches dans `videos/planches_m17/`.
- [x] GameTests écrits (`City*GameTests`), JUnit des structures ; javac des cinq jeux de sources + JUnit direct : 615/615 (le conteneur `LisezMoiTest` ne démarre pas hors Gradle).
- [x] Wiki FR et EN (article `cite-figee`, section Staff).
- [x] 2026-12-10 : les sept planches **validées par Killian** et intégrées dans `src` (`py art/modeles/cite/integrer.py` régénère et recopie). Retouches à l'intégration : accents de matière sur les ruines et maisons, relief et grands arbres aux Jardins Gelés. Ruines de monde refusées au-dessus du vide, sur les quartiers et sur les ponts.
- [ ] En jeu, à regarder : ruines posées sur les îles (aucune au bas du monde), jardins (marches des buttes, combat de la Gardienne), lueurs des six créatures, ciel (anneaux, aurores), Sentinelle d'élite (modèle de 3,6 blocs pour une boîte de 2,8).
- [ ] `./gradlew compileJava compileTestJava compileDevcontentJava test` quand le verrou est libre.
- [ ] Lancer les GameTests (`m17*`), avec et sans Lootr ; puis les vérifications en jeu des tâches 23 et 24 du plan.
- Écarts au plan : interrupteur dans `WorldFlags` ; structures préparées sous `art/modeles/cite/` ; protection de l'arrivée au-dessus du vide ajoutée ; recettes ultimes des Messagers doublées (`forge:not` Cité) pour qu'aucune recette ne soit sans source.

## Essais sur le pack complet (11/12)
Outils : `tools/pack/` (serveur et client sur une copie du pack), `/skzpacktests [noms]` (jar `./gradlew jarEssais reobfJarEssais`).
Serveur d'essai en `online-mode=true` (hors ligne, le Sceau bloque les faux joueurs) et 8 Go.
- 536 GameTests passent la mémoire une fois les files de paquets des faux joueurs vidées (sinon `Java heap space`).
- Corrigé : DimThread arrêtait le serveur (`DimThreadCompat`) ; `knowledge_book` pouvait être réclamé par les Contrats.
- Restent en échec avec le pack, à cause du pack ou de l'essai : bloc de test absent en production (8, `TEST_PROTECTED`), 
  butin ajouté aux Gardiens par d'autres mods (2), dégâts modifiés (2),
  table d'enchantement qui garde le lapis (1).
- Monde normal + vrai client + spark (essai du 11/12, 18:14, serveur dédié du pack, un joueur) : le spawn se pose en (-112, -480)
  après une recherche de 11 s (« aucun emplacement valable dans 512 blocs », relief retenu) et s'affiche correctement.
  Spark (moteur Java intégré, 60 s, échantillon 4 ms, un joueur immobile au spawn) : notre mod = 164 ms sur 60 000 ms du fil serveur (0,27 %) ;
  TPS 20, tick médian 10 ms avec un joueur (0,8 ms sans), le reste vient des autres mods et du monde.
- Défauts trouvés par ce vrai client et corrigés : (1) mixin de délai de connexion exigé, en conflit avec Connectivity : plus aucune connexion ;
  (2) un refus du Sceau laissait le joueur entrer ; (3) page MCEF couchée sur le côté avec les mods de rendu du pack.
- Défauts du PACK (pas du mod, non corrigés dans le pack réel) : `arphex:warp_wayfinder` casse l'envoi des recettes à cause d'AllTheLeaks
  (`ingredientDedupe`) : personne ne peut rejoindre un serveur dédié ; script KubeJS `ae_infinity_booster_rebind.js` empêche le démarrage serveur ;
  `webdisplays` exige le même mod côté serveur.
- 5 échecs du pack (argent, taverne, reprise) expliqués et corrigés dans les OUTILS d'essai (12/12, 6/6 verts sur le pack avec `paletteAvecModAbsent`) : le marché vivant est branché sur un serveur de production (pas sur le serveur de GameTests) → `PackTests.lancer` le débranche ; les faux joueurs reçoivent des objets d'autres mods du pack à la connexion → `TestPlayers.joinInner` vide l'inventaire. Les deux correctifs sont posés ensemble : on ne sait pas lequel des deux règle `tavernAchatAtomique` et `repriseNeRedonneQueLeSurplus`.
- 12/12 : `PackTests` n'enregistre plus `ProtectionGameTests` quand le bloc d'essai est absent (production) : compilé, PAS encore rejoué sur le pack (suite complète à relancer : les 8 `TEST_PROTECTED` ne doivent plus apparaître).
- Suite complète du pack (12/12, 529 essais, `-Xmx8G` ; avec 6 Go la JVM manquait de mémoire) : 18 échecs au premier passage. 5 venaient de la charge (rejoués seuls : verts), 11 de l'état du monde d'essai (le serveur de production garde argent, courrier et échanges d'un passage à l'autre : soldes 200 000 puis 300 000) → `lancer-serveur.js --etat-neuf` met `<monde>/skyzer_beyond` de côté ; sur état neuf 6 sur 8 passent.
  Restent 2 essais qui dépendent du monde d'essai, pas du mod : `rumeurCoupeeAvecLesRuines` (suppose qu'aucune Ruine n'existe ; les Ruines sont actives et le monde du pack en a) et `mortEnvoieAuCourrier` (`UNAVAILABLE` : un des deux joueurs n'est pas utilisable à son point d'apparition dans le monde du pack ; cause exacte non établie).
- Décisions de Killian (12/12) : Ruines déjà actives par défaut (11/12) ; aperçus M15 validés tels quels ; correctif des défauts du pack préparé dans `docs/PACK_DEFAUTS_SERVEUR.md` (rien modifié dans l'instance réelle).
- Deux connexions sur huit restées muettes (client sans réponse du serveur, 90 s) : cause inconnue, abandonné (Killian, 12/12).

## Équipages et Domaines (remplacer FTB Teams et FTB Chunks) — 2026-12-26
- [x] Inventaire FTB du pack et cahier `CAHIER_EQUIPAGES_DOMAINES.md`.
- [x] **Validé par Killian le 2026-12-26** (« je valide le cahier des charges tu peux le faire ») : recommandations d'E13 retenues.
- [x] Reporté dans le cahier principal, contrats (ARCHITECTURE §3.19 et §3.20), plans M18 à M21.
- [x] M18 Équipages (code, essais, vus en jeu : film lot 10).
- [x] M19 Domaines : protéger (code, banc, vus en jeu).
- [x] M20 Domaines : vivre (code, essais, balayage, vus en jeu ; Parcelles et annuaire compris).
- [x] M21 Retrait de FTB : essayé sur la copie, serveur et client (`docs/verifications/m21-pack-sans-ftb.md`).
- [x] Armes, outils, machines et créatures du pack essayés sur la copie (`docs/verifications/m19-banc.md`) : 19 cas, 150 ponts, balayage complet.
- [x] FTB retiré du pack réel par Killian le 26/12, jar du mod mis à jour.
- Essais sur le PC fixe, autorisés par Killian le 26/12.

## Wiki en retard (constaté le 2026-12-26)
- En ligne : https://jlskyzer.github.io/skyzer-adventure-beyond/
- [x] Refonte du 26/12, demandée par Killian (« trop de trucs à lire ») : accueil = une image et six tuiles, un article =
  une image et trois étapes, le reste replié ; recherche ; 27 articles FR et EN, 78 images ; textes périmés corrigés
  (contenu activé le 11/12, relique de l'Écho, réglages `true` par défaut) ; articles Sceau et Spawn ajoutés.
  Règles d'écriture : `wiki/README.md`.
- [ ] Refilmer un jour les écrans encore montrés en anglais (Borne, Comptoir, Chroniques, Contrats, échange, Étal) et la
  Vigie avec son modèle définitif.

## Retours de Killian en jeu — 2026-12-26
- [x] Écran de chargement du mod dès l'ouverture de la fenêtre (jar `skyzer_beyond-earlywindow` + `fml.toml`).
- [x] Menu Échap refait, tous les menus de Minecraft habillés, liste des joueurs (solo compris) : cahier §13.5 à §13.7.
- [x] Commandes en anglais (`/crew`, `/domain`, `/stalls`, `/orders`, `/seal`), journaux et configuration en anglais.
- [x] Spawn : plaques, statues et maisons corrigées ; `structures/spawn/outils/verif.py` compte les défauts (0).
- [x] Inventaire survie et créatif habillés, tiroir de boutons ; cases vides de l'Équipement spatial avec silhouette ; TAB plus riche avec
  la charge de chaque monde (remplace Server Tab Info) ; blasons : dossier de formes et couleur libre (cahier §13.7, §13.8, E3).
- [ ] Killian : `/skz spawn regenerate` dans son monde pour voir le spawn corrigé.

## L'Entrepôt — idée de Killian du 2026-12-27 (remplace AE2)
- [x] Cahier écrit : `CAHIER_ENTREPOT.md`, maquette 3D et page de tri `docs/apercus/entrepot/index.html`.
- [x] Tri de Killian reporté dans le cahier : 32 idées prises, 4 refusées, paliers moddés au-dessus de l'émeraude (S4.2).
- [x] QIO de Mekanism retiré du pack réel (`tools/pack/kubejs/sans_qio.js`, 10 recettes, essayé sur la copie).
- [x] Film 3D de présentation, demandé par Killian (`docs/apercus/entrepot/film/`).
- [x] Cahier validé en bloc par Killian le 27/12 ; M22 à M28 au cahier principal, plan de M22 écrit.
- Une vidéo finale par étape, demandée par Killian : `Videos/Skyzer Adventure Beyond/Entrepôt - étapes/`, hors rotation.
- [x] M22, étape 1 sur 7, « Premier trajet » : code, sons, arrêts brutaux, vidéo, wiki.
- [x] M23, étape 2, « Toute une allée » : plusieurs Porteurs, étages, paliers, Panneau, vidéo, wiki.
- [x] M24, étape 3, « Il range tout seul » : Casier, compacteur, tri, ports, Vigie, façades, mode construction, vidéo, wiki.
- [x] Mesure S13.3, serveur : 1 002 racks, 20 Porteurs, 0,214 ms par tick en moyenne au travail contre 0,067 sans Entrepôt (PC fixe, 27/12).
- [ ] Mesure S13.3, client : images par seconde devant 512 racks.
- [x] M25, étape 4, « Fabriquer » : Station de craft, Coupleur, Station d'automatisation, cartes, commandes, vidéo, wiki.
- [x] M26, étape 5, « Intelligence » : l'Entrepôt trouve les étapes seul, minimums, interdits, achat au Comptoir, icônes en volume, vidéo, wiki.
- [x] M27, étape 6, « À distance » : puces, Tablette, Terminal distant, Entrepôt endormi, coupures brutales exactes, vidéo, wiki.
- [x] M28, étape 7, « Finitions » : Cuves, écrans muraux, promenade, Contrats, journal, OC2R, blason, favoris, vidéo, wiki. 81 GameTests, 10 coupures brutales exactes.
  - [x] Critère 89 : une Tablette, trois puces, trois Entrepôts dont un dans une autre dimension.
  - [x] Recherche « Coffre » : la case vide était le coffre de l'Ender d'EnderStorage, dessiné par CodeChickenLib. Corrigé et vu dans le film 8.
  - [x] Demandé par Killian le 27/12 (appel vocal) : montrer des machines de Mekanism automatisées dans la vidéo de l'étape 7.
  - [x] Demandé le 27/12 : dans la Station d'automatisation, la liste des machines reliées (au lieu d'un clic qui passe à la suivante) ; choisir une machine ouvre ses recettes dans JEI, « + » remplit la carte. Écrit dans `build/m28` le 27/12, essais en jeu à passer avec l'étape 7.
  - [x] Demandé le 27/12 : carte intelligente, chercher parmi tous les objets du pack (aujourd'hui la Station ne cherche que dans le stock ; le Panneau et la Tablette cherchent partout). Écrit dans `build/m28` le 27/12, essais en jeu à passer avec l'étape 7.
  - [x] Défauts trouvés par la relecture du 27/12, à corriger à l'étape 7 : la récolte des machines passe avant les demandes des joueurs (`WarehouseService.nextTrip`, contraire à S6.3) ; le stock envoyé s'arrête aux 1 500 types les plus nombreux, les objets rares disparaissent du Hub (`StockFeed.MAX_TYPES`). Écrit dans `build/m28` le 27/12, essais en jeu à passer avec l'étape 7.
  - [x] Promis `[décidé]` et absents, à faire à l'étape 7 : favoris à relancer d'un clic (S7.1) ; nom, couleur et blason d'Équipage sur le Porteur (S6).
- [x] M29, étape 8, « Confort » (S17 et S11 du cahier) : droits par liste ou par rang, panier, « au plus » et « sauf » des ports, gyrophare, alertes, vidéo, wiki.
  - [ ] Gardées pour plus tard, pas encore montrées en détail à Killian : carte des bouchons, colonne à vider.
- [x] M30, étape 9, « Create » (demandée par Killian le 27/12, appel vocal) : rendre l'Entrepôt compatible avec les machines de Create, puis une page de wiki par type de machine (la monter, la relier, l'automatiser) et une vidéo. Treize façons de fabriquer, 17 essais en jeu.
  - [x] Essais en jeu de ce qui est seulement déclaré (`data/.../warehouse_machines/create.json`) : meule, bassin + mélangeur, bassin + presse, dépôt + presse.
  - [x] « + » de JEI sur une recette de presse : bassin et dépôt portent le même outil, c'est la machine choisie dans la Station qui tranche ; envoyer plutôt le type de recette.
  - [x] Entrée et sortie séparées, un Coupleur à chaque bout : roues de concassage, scie, ventilateur (lavage, hantise, cuisson), établis mécaniques, chaîne d'assemblage.
  - [x] Bras déployeur (deux entrées : dépôt et main) ; bec verseur, vidangeur et recettes à fluide avec les Cuves de l'étape 7 ; recettes à chaud (brûleur).
  - [x] Résultats au hasard (précisé par Killian le 27/12) : lire la chance de la recette, prévoir le nombre moyen d'essais et sa matière, l'afficher avant de lancer (« environ 8 essais »), relancer jusqu'au compte demandé ; un essai raté n'est ni une panne ni « rien n'est sorti ». S'arrêter en le disant si la matière manque. Ranger les ratés et les sous-produits. Carte intelligente : lire les types ajoutés quand la machine est reconnue.
  - [x] Trouvé en filmant : une scie ou un bassin sans filtre enchaîne toutes ses recettes (quinze pour une bûche dans le pack). Le Coupleur règle le filtre, sans toucher à celui d'un joueur.

## Refonte de toutes les interfaces en jeu — demande de Killian du 2026-12-28
Règle : rien dans le mod avant sa validation de la maquette. Le menu Échap ne change pas, c'est la référence.
- [x] Constat : 51 dossiers de pages, couleurs et boutons communs (`kit.css`), mais aucun cadre commun ; neuf largeurs de fenêtre, onglets et action placés page par page.
- [x] Maquette cliquable (artifact privé « Interfaces de Skyzer », source `build/maquette/`, hors git) : 18 scènes, une colonne, le jeu au milieu, une fiche à droite, une seule action orange.
- [x] **Validée par Killian le 2026-12-28.** Copie gardée dans `docs/maquettes/interfaces/`. Artifact à supprimer seulement s'il le demande.
- [x] Cadre commun `kit/frame.js` + `frame.css` (contrat : `docs/INTERFACES.md`), les 40 écrans en jeu portés, vouvoiement partout, clés mortes retirées.
- [x] JUnit verts, GameTests 680/680, premier passage en jeu de tous les écrans (film `interfaces`, 112 vues relues).
- [x] Deuxième passage : tailles et échelles, JEI, films de l’Entrepôt, noms français de 276 lieux ; GameTests 680/680.
- [x] Images du wiki (40) et vidéo finale (`Videos\Skyzer Adventure Beyond\2026-12-28 Les interfaces, refaites.mp4`).
- [ ] Rumeurs : le premier qui ouvre le tableau de la journée fige le serveur environ 1 s (recherche de Ruine sur le fil du serveur, mesuré le 2026-12-28) ; la faire en tâche de fond.

## Audit du mod, corrections — réponses de Killian du 2026-12-28
**Toutes ses réponses, une case par point : `prive/audit/REPONSES.md`** (hors git, comme les fiches `prive/audit/fiches/`) ; y cocher chaque point corrigé. Ordre voulu : tout ce qui est grave d'abord, dans tous les systèmes.
Tout est accepté, sauf : c9 (la récompense de connexion ne change pas), a13 (pas de changement de prix d'une offre d'Étal).

Décisions :
- Acte 2 en entrant dans le Nether, Acte 3 en arrivant dans l'espace.
- Prime de la Cité gardée telle quelle (z3), alors que c6 est coché « Corriger » : les deux se contredisent, le lui demander avant d'y toucher.
- Rejoindre quelqu'un sur la Lune : seulement après y être allé une fois en fusée (w5).
- Fermes : limite de vente par joueur, par jour et par article (a15).
- Combat : pas de fuite, et le personnage reste 60 s sur place après une déconnexion ; permission pour passer outre (s18).
- Récompenses d'un exclu d'Équipage : dans son courrier (q6).
- Messages privés : le staff peut les lire par `/spyprivate`, et c'est écrit dans les règles.
- a14 : Killian demande si ce n'est pas au modpack de remplir le Comptoir. À trancher avec lui.
- Les limites de Balises et de chunks par défaut ne changent pas ; les 9 chunks gratuits par Balise non plus.

Lots :
- [x] A1. Les 9 défauts graves : s1, s2, s3, t1, a1, e1, q1, c1, w1.
- [x] A2. Connexion, staff, combat (s4 à s28, `/spyprivate`).
- [x] A3. Équipages et territoires (t2 à t27).
- [x] A4. Argent et commerce (a2 à a20).
- [x] A5. Quêtes (q2 à q30).
- [x] A6. Contrats, réputation, Codex (c2 à c20).
- [x] A7. Ruines, Gardiens, espace (w2 à w21). w22 (Ruines plus vivantes) : aperçu 3D envoyé, attend l'accord de Killian.
- [x] A8. Entrepôt et Vigie (e2 à e24). e18 : pas de glisser depuis JEI, sa liste n'a pas la place à côté d'une page plein écran.
- [x] A9. Écrans et réglages (i1 à i22). i9 (Maj, Alt, double-clic) : passe par la page en attendant la prochaine version de MCEF.
- [x] Une seule vidéo à la fin des lots (scénario `interfaces`, tous les écrans retouchés) ; elle sert aussi à refaire les images du wiki. Les textes du wiki suivent chaque lot.
## Installation dans le vrai pack (29/12/2026)

- [x] Pont entre WebDisplays et Erinium MCEF, essayé dans la copie du pack avec Canary.
- [x] Installé dans le vrai pack ; sauvegarde dans `curseforge/minecraft/Sauvegardes/2026-12-29 avant Skyzer Beyond`.
- [ ] Écrans WebDisplays tournés par Stellarity : à régler si Killian le veut.

## Livre de quêtes à 10 000 quêtes (01/01/2027)

- [x] Envoi du livre et de l'éditeur en morceaux, sans limite ni texte coupé ; sommaire envoyé à la suite. Preuve : `ChronicleScaleGameTests`.
- [x] Suivi des objectifs par index : chaque évènement ne regarde que les quêtes concernées.
- [x] Groupes repliables et recherche dans tout le livre (livre et éditeur).
- [x] Quêtes de démonstration retirées ; les copies déjà installées et jamais retouchées s'effacent au démarrage. Restent les trois groupes des Actes.
- Format des fichiers de quêtes : inchangé. Le changer seulement après l'avoir dit à Killian.
- Version 0.2.0. Passe du 02/01/2027 : 768 essais en jeu, essais unitaires, film `livre-immense` dans la copie du pack.

## Comptoir : le prix d'achat bouge aussi (02/01/2027)

Demande de Killian, transmise par la session des configs du pack : « pour la vente / achat je veux zéro limite, si le prix change avec l'influence du commerce ».

- [x] L'achat monte avec le volume acheté (`PurchaseMath`), plafond 500 % par défaut, puis redescend. Devis, panier, terminaux et Entrepôt au même calcul.
- [x] Acheter puis revendre perd toujours ; une commande annulée efface son effet sur le cours.
- [x] Si le prix a monté depuis l'affichage, le paiement est refusé et le nouveau prix montré.
- Champs facultatifs ajoutés aux articles : `market.buyReferenceVolume`, `market.buyCapPercent` ; réglage serveur `market.buyCapPercent`.
- Version 0.3.0. 770 essais en jeu, essais unitaires.

## Livre de quêtes : les fils rejoignent les quêtes (02/01/2027)

- [x] Le calque des fils faisait 1 px : le navigateur du jeu l'arrondit à un nombre entier de pixels (2,52 → 3, soit 1,19 fois trop loin). Il fait maintenant 8192 px.
- [x] Essai `livre-fils` sur le mini PC : ancien tracé décalé, nouveau juste à quatre tailles de fenêtre, livre et éditeur.
- Essais du 02/01/2027 : films sur le mini PC, rien sur le PC fixe (demande de Killian).
