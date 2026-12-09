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
5. Tout lancement de Minecraft : verrou `C:\Users\killi\.claude\lancement-minecraft.txt` + file, heure de fin, rappel.
6. Tenir cette page à jour : cocher, noter les preuves courtes, les attentes de Killian et les écarts.

## État
- [x] Espace de travail Forge 47.4.20 (ForgeGradle 6, MixinGradle, MixinExtras, MCEF, jar earlywindow, JUnit,
      GameTests, dépendances exactes du pack) — build vert, chaîne des mixins prouvée en jeu par une sonde temporaire (refmap, application au runServer), retirée ensuite.
- [x] Plans M0a → M17 rédigés, audités contre le cahier (§0-§20, critères 1-58) et réconciliés (commit 0b7c151).

## Jalons, dans l'ordre d'exécution
- [x] 1. M0a Socle serveur — FAIT le 2026-12-09 : 49 tests JUnit verts, `runGameTestServer` « All 30 required tests passed »,
      serveur dédié + client automate : film `videos/m0a.mp4` (17 étapes, aucun échec : /skz, bloc protégé posé, clic gauche
      maintenu sans effet, démontage accroupi + clic par le propriétaire, TNT sans effet, refus à un non-propriétaire).
      `world/skyzer_beyond/mail.dat` écrit, `serverconfig/skyzer_beyond-server.toml` ([core] journalFlushMillis = 1000),
      `config/skyzer_beyond/LISEZMOI.txt` installé, aucune ERREUR du mod au démarrage.
      Restent, non bloquants : `runServer -PsansOptionnels`, mesure `/forge tps` (dans un prochain créneau), et l'essai
      sur le **pack complet** — en attente de Killian (critère 36 non revendiqué).
      Côté modpack (à lui proposer, rien fait) : ajouter le jar d'Erinium Rank Renewed à l'instance et à `_liste_fichiers.txt` ;
      entrées `command_mapping.json` à compléter à l'étape M3.
- [ ] 2. M0b Socle MCEF
- [ ] 3. M1 Sceau
- [ ] 4. M2 Économie
- [ ] 5. M3 Commandes
- [x] 6. M12bis .schem, spawn, zones (tâches 1-16, 18-27 faites, 180 GameTests verts, spawn vérifié sur serveur dédié, preuves dans docs/verifications/m12bis-spawn.md ; reste 17 visuels définitifs (validation de Killian), 28 après M8)
- [ ] 7. M4 Comptoir + Messagers manuels
- [ ] 8. M5 Automatisation + marché vivant
- [ ] 9. M7 Chroniques
- [ ] 10. M6 Échanges (Tâche 15 : en attente de M8)
- [ ] 11. M8 Contrats + Ordres
- [ ] 12. M9 Codex + connexion
- [ ] 13. M10 Écrans hors jeu (Tâche 16 « Intégration au pack » : chaque action sur l'accord de Killian)
- [ ] 14. M11 Vigie
- [ ] 15. M12 Journal des actions
- [ ] 16. M13 Ressources, Ruines, Sentinelles
- [ ] 17. M15 Gardiens, Fusion, reliques
- [ ] 18. M14 Faune, montures, mini-boss
- [ ] 19. M16 Espace
- [ ] 20. M17 Cité Figée
- [ ] Après M8 : M6 Tâche 15 et M12bis Tâche 28 (avatar et cadre de profil) ; `/skz spawn regenerate` ou monde neuf.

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
