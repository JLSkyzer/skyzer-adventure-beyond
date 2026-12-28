# Plans d'implémentation — index

Un plan par jalon du cahier (`CAHIER_DES_CHARGES.md` §19). Les contrats partagés (noms, signatures, propriétaire)
sont dans `docs/ARCHITECTURE.md` §3 ; en cas de doute, **ARCHITECTURE.md fait foi** sur un plan, et le cahier sur
les deux. Les plans ont été réconciliés le 2026-12-09 : chaque classe, fichier ou id partagé a **un** propriétaire.

## Ordre d'exécution recommandé

Aucun plan n'y consomme un contrat d'un plan placé après lui (seules les dépendances « facultatives », marquées comme
telles dans les plans, regardent vers l'avant).

| # | Plan | Fichier | Sections du cahier | Critères §18 | Dépend de | Tâches |
|---|---|---|---|---|---|---|
| 1 | M0a | `2026-12-09-m00a-socle-serveur.md` | §2, §15, §16, §9.6 base, §9.5 cœur | 36 | — | 14 |
| 2 | M0b | `2026-12-09-m00b-socle-mcef.md` | §14 bis, §13.4 | 37, 38, 39, 40 | M0a | 15 (dont 7 bis : écran `settings`) |
| 3 | M1 | `2026-12-09-m01-sceau.md` | §4 | 1-7 (+ part de 36, 37) | M0a, M0b | 14 |
| 4 | M2 | `2026-12-09-m02-economie.md` | §5, récompenses génériques | 8-11 (+ part de 36-38) | M0a, M0b | 15 |
| 5 | M3 | `2026-12-09-m03-commandes.md` | §6.1, §6.2, kits | 31 (+ part de 36-38) | M0a, M0b, M1, M2 | 20 |
| 6 | M12bis | `2026-12-09-m12bis-schem-spawn.md` | §14 quater | 55-58 (+ 36) | M0a, M0b, M1, M2, M3 ; M7 facultatif ; M8 pour la Tâche 28 seulement | 28 |
| 7 | M4 | `2026-12-09-m04-comptoir-messagers.md` | §7.1-7.4 | 12-16, 20 (+ 36) | M0a, M0b, M2, M12bis | 13 |
| 8 | M5 | `2026-12-09-m05-automatisation-marche.md` | §7.5 auto, §7.6, §8 | 17-19 (+ 36) | M0a, M0b, M2, M4 | 10 |
| 9 | M7 | `2026-12-09-m07-chroniques.md` | §10 | 25, 26 (+ part de 37, 40) | M0a, M0b, M1, M2 | 18 |
| 10 | M6 | `2026-12-09-m06-echanges.md` | §9 | 21-24 (+ part de 36-40) | M0a, M0b, M2, M3, M7, M12bis ; M8 pour la Tâche 15 seulement | 15 |
| 11 | M8 | `2026-12-09-m08-contrats-ordres.md` | §11 | 27, 28 (+ 58) | M0a, M0b, M1, M2, M4, M7, M12bis | 21 |
| 12 | M9 | `2026-12-09-m09-codex-connexion.md` | §12 | 29, 30 (+ 58) | M0a, M0b, M1, M2, M5, M7, M8, M12bis | 13 |
| 13 | M10 | `2026-12-09-m10-ecrans.md` | §13, §20 (Tâche 16 : intégration au pack) | 33, 34 (+ 36) | M0a, M0b, M2, M4, M8 | 16 |
| 14 | M11 | `2026-12-09-m11-vigie.md` | §14 | 35 (+ 36) | M0a, M0b | 8 |
| 15 | M12 | `2026-12-09-m12-journal-actions.md` | §6.3 | 32 | M0a, M3 | 10 |
| 16 | M13 | `2026-12-09-m13-ressources-ruines.md` | §14 ter (ressources, Ruines, Sentinelles) | 41 (+ 36) | M0a, M2, M4, M7, M9, M12bis | 18 |
| 17 | M15 | `2026-12-09-m15-gardiens-fusion-reliques.md` | §14 ter (Gardiens, Fusion, reliques) | 42, 43, 46 | M0a, M0b, M2, M5, M8, M9, M12bis, M13 | 20 |
| 18 | M14 | `2026-12-09-m14-faune-montures.md` | §14 ter (faune, montures, compagnon, mini-boss) | 47 | M0a, M8, M9, M12bis, M13, M15 | 14 |
| 19 | M16 | `2026-12-09-m16-espace.md` | §14 ter (Équipement spatial, fusée, système Skyzer, lune, météores) | 44, 50, 51, 53, 54 (+ part de 36-38, 40) | M0a, M0b, M3, M5, M9, M12bis, M13, M15 | 23 |
| 20 | M17 | `2026-12-09-m17-cite-figee.md` | §14 ter (Cité Figée, boss final, tempête, Résonance) | 45, 48, 49, 52 (+ part de 36, 37, 47) | M0a, M0b, M1, M2, M3, M7, M8, M9, M12bis, M13, M15, M16 | 25 |
| 21 | M18 | `2026-12-26-m18-equipages.md` | E3, E7.1, E8 | 59-63 | M0a, M0b, M2, M3, M7, M8 | 10 |
| 22 | M19 | `2026-12-26-m19-domaines-protection.md` | E4.1-E4.3, E5, E10 | 64-66, 68, 71 | M12bis, M18 | 12 |
| 23 | M20 | `2026-12-26-m20-domaines-vie.md` | E4.4-E4.6, E6, E7.2 | 67, 69, 70, 74 | M19 | 8 |
| 24 | M21 | `2026-12-26-m21-retrait-ftb.md` | E2.1, E12 | 72, 73 | M20 | 4 |
| 25 | M22 | `2026-12-27-m22-entrepot-premier-trajet.md` | `CAHIER_ENTREPOT.md` S1 à S7 | 75, 76, 78, 79, 80, 86, 88, 91, 92 | — | 8 |
| 26 | M23 | `2026-12-27-m23-entrepot-plusieurs-robots.md` | `CAHIER_ENTREPOT.md` S4 à S8 | voir le plan | M22 | 7 |
| 27 | M24 | `2026-12-27-m24-entrepot-ranger.md` | `CAHIER_ENTREPOT.md` S4.3 à S4.5, S5.2, S7.4, S10, S12.2 | 90, 93, 94 | M23 | 7 |
| 28 | M25 | `2026-12-27-m25-entrepot-fabriquer.md` | `CAHIER_ENTREPOT.md` S7.3, S8.1 à S8.3, S8.5 | 82, 83, 84, 86 | M24 | 8 |
| 29 | M26 | `2026-12-27-m26-entrepot-intelligence.md` | `CAHIER_ENTREPOT.md` S8.3 à S8.5 | 85, 86 | M25 | 7 |
| 30 | M27 | `2026-12-27-m27-entrepot-a-distance.md` | `CAHIER_ENTREPOT.md` S9, S11 | 81, 89, 91, 95 | M26 | 5 |
| 31 | M28 | `2026-12-27-m28-entrepot-finitions.md` | `CAHIER_ENTREPOT.md` S4.4, S6.1, S7.1, S12.3 | 75, 88, 91, 97 | M27 | 6 |
| 32 | M29 | `2026-12-27-m29-entrepot-confort.md` | `CAHIER_ENTREPOT.md` S11, S17 | — | M28 | 6 |
| 33 | M30 | `2026-12-27-m30-entrepot-create.md` | `CAHIER_ENTREPOT.md` S18 | — | M29 | 7 |

M18 à M21 : sections notées E, de `CAHIER_EQUIPAGES_DOMAINES.md`.

Pourquoi pas l'ordre numérique : M12bis tôt (propriétaire de `SkyzerGeoEntity`, `TickThrottle`, zones, classements,
`.schem`) ; M7 avant M6 (M6 inscrit ses onglets avec `BookTabs`) ; M15 avant M14 (M14 réutilise `GuardianFight`).
Le détail de chaque dépendance (classes et signatures) est dans l'en-tête **Dépendances** du plan.

Conséquence de M12bis placé tôt : les repères du spawn dont le bloc n'existe pas encore (`comptoir`,
`terminal_commande`, `relais_postal`, `tableau_contrats`, `plaque_ordre`, `autel_recompenses`) restent des lodestones.
Après M4, M6, M8 et M9 : monde neuf, ou `/skz spawn regenerate` (staff), pour que le spawn reçoive ces blocs.

## Règles d'exécution

1. **Ne pas re-planifier.** Exécuter le plan du jalon tâche par tâche, dans l'ordre, avec
   `superpowers:subagent-driven-development` (un sous-agent par tâche, revue entre deux) ou `superpowers:executing-plans`.
2. Avant chaque plan : relire `tasks/lessons.md`, `tasks/todo.md`, l'en-tête du plan et ARCHITECTURE.md §3. Un
   contrat consommé absent du code = **STOP** et signaler (ne jamais le recréer dans le plan consommateur).
3. Une classe partagée n'est créée que par son propriétaire (ARCHITECTURE §3, colonne « Propriétaire » de §3.18) ;
   un autre plan l'**étend** ou y **ajoute** des méthodes, comme écrit dans son plan.
4. **Tout lancement de Minecraft** (`runServer`, `runClient`, `runGameTestServer`, captures, pack complet) suit
   `docs/LANCER.md` : verrou partagé, file d'attente, heure de fin annoncée et rappel programmé.
5. Vérifier avant de cocher : `./gradlew build`, GameTests, puis `runServer`/`runClient` pour tout ce qui s'affiche,
   et les critères §18 du plan vérifiés en jeu (ARCHITECTURE §5).
6. **Commit puis `git push origin master` après chaque tâche vérifiée** (remote public `origin`,
   `https://github.com/JLSkyzer/skyzer-adventure-beyond`) : seulement les fichiers de la tâche (`git status` avant),
   message en français, jamais d'asset extrait d'un autre mod, de jar ou de secret (dépôt public). Vérifier la sortie
   du push avant d'annoncer qu'il est fait.
7. Mettre à jour `tasks/todo.md` à chaque tâche (fait, en attente de validation, vérification restante) et
   `tasks/lessons.md` après toute correction significative.
8. Une étape **BLOQUANTE** (validation de Killian) arrête l'intégration de ce visuel ou de cette structure : continuer
   les tâches qui n'en dépendent pas, noter l'attente dans `tasks/todo.md`.
9. **Tâches différées** : M6 Tâche 15 et M12bis Tâche 28 (avatar et cadre de profil) ne s'exécutent qu'une fois M8
   terminé ; jusque-là, les laisser décochées avec la mention « en attente de M8 » dans `tasks/todo.md`.

## Validations de Killian attendues

| Quoi | Plans |
|---|---|
| Visuels (textures, modèles Blockbench, animations, GUI) avant intégration | M2 (Borne, monnaie), M4 (terminaux, Comptoir), M5 (terminaux automatiques), M7 (livre, toast), M8 (tableau, plaques), M9 (objets du Codex, Autel), M11 (Vigie), M14, M15, M16, M17 |
| Structures `.schem` : aperçu 3D (`rendu.py` + `viewer_template.html`) | M13 (Ruines, complexes), M15 (arènes), M16 (avant-postes, épaves), M17 (quartiers de la Cité) ; toute retouche du spawn (M12bis : `spawn_gen.py`, nouvelle validation) |
| Musique d'ambiance de la taverne | M12bis |
| Téléchargement de la police Cinzel (licence OFL lue avant) | M0b |
| ~~Cohérence des nœuds de commande Erinium~~ — **tranché par Killian le 2026-12-09** : table `command_mapping.json`, Erinium inchangé | M3 |
| Essai sur une **copie** du pack complet (jamais l'instance de Killian) | M0a, M2, M8, M10, M12bis, M14 (critère 47), M16, M17 |
| Intégration au pack (§20) : chaque action sur l'instance (jars, `fml.toml`, `_liste_fichiers.txt`, `command_mapping.json`, données de config, description CurseForge, bannière, nettoyage `ANALYSE_ET_PROPOSITIONS.md` §3), accord par action | M10 (Tâche 16) ; M0a (Tâche 14 : Erinium à ajouter au pack) |
