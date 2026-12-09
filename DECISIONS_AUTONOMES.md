# Décisions prises en autonomie (sans Killian)

Pendant que Killian dort, chaque question qui se pose est tranchée par l'option **recommandée**, puis notée ici.
Killian relit au réveil et dit ce qu'il change. Format : date | jalon | question | choix fait | pourquoi | comment le changer.

| Date | Jalon | Question | Choix fait | Pourquoi | Pour changer |
|---|---|---|---|---|---|
| 2026-12-09 | tous | Tests et films : mods nécessaires seulement ou pack complet ? | Mods nécessaires du dev (serveur + client Forge de développement) ; pack complet seulement quand un plan l'exige | Rapide, reproductible, ne touche pas l'instance de Killian | Le dire : on filme sur une copie du pack |
| 2026-12-09 | M0a | Où mettre les films ? Commités ? | Dossier `videos/<jalon>.mp4` à la racine ; **non commités** (`.gitignore`, 18 Mo chacun, dépôt public) ; envoyés aussi dans la conversation | Retrouvables naturellement sans alourdir le dépôt | Retirer `videos/*.mp4` de `.gitignore` (ou Git LFS) |
| 2026-12-09 | M0a | Outil de film | Source set `devcontent` (jamais dans le jar) : automate client + scénario par jalon ; `tools/film/film.ps1 -Jalon <id>` fait serveur dédié + client + montage MP4 (encodeur Windows, sans ffmpeg) | Même principe que OneForAllSurvival, vérifié sur un vrai serveur dédié | — |
| 2026-12-09 | M0a | Textures / modèles 3D / structures (consignes de Killian reçues pendant la nuit) | Textures en SVG puis PNG ; modèles 3D dans Blockbench (resté ouvert, jamais fermé) ; structures en `.schem` + un site d'aperçu de tous les `.schem` | Demandé par Killian | — |
| 2026-12-09 | M0b T8 : police Cinzel téléchargée (Google Fonts officiel, OFL 1.1) : Killian a dit de ne plus attendre son accord | Fait |
| 2026-12-09 | M12bis T14 | `/skz spawn setradius` : persistance | La marge est écrite dans la config serveur (`ZONE_MARGIN`) **et** la zone `spawn` est remplacée aussitôt par une zone de même drapeaux | Une seule source de vérité relue au prochain démarrage, effet immédiat | Ne changer que la config et exiger un redémarrage |
| 2026-12-09 | M12bis T19 | Joueurs « cachés » des classements : cache `SavedData` prévu par le plan | Lecture directe par `RankAPI.hasPermission(UUID, …)` qui fonctionne hors ligne (déjà utilisée par `FortuneRanking`) ; pas de cache | Moins de code, aucune donnée à tenir à jour | Ajouter le cache si Erinium Rank devient lent hors ligne |
| 2026-12-09 | M12bis T15 | Repères d'un bloc de jalon pas encore livré | La lodestone du `.schem` reste et `MissingBlocks` écrit un seul avertissement ; les repères se remplissent d'eux-mêmes quand le bloc existe | Le spawn reste posable à chaque étape | Bloquer la pose |
| 2026-12-09 | M12bis T16-T19 | Modèles, textures, animations provisoires (Sentinelle, Arche, Panthéon) | Formes minimales générées par script en attendant la Tâche 17 (Blockbench + validation de Killian) | Permet de tester la logique maintenant | Attendre les visuels |
| 2026-12-09 | M12bis T22 | Infobulle du Pylône (liste des événements) | Clic droit : messages de chat (liste, état, dernier message du staff gardé 5 min) au lieu d'une vraie infobulle au survol, qui demanderait un rendu client dédié ; les particules « en cours » durent 10 s après une annonce |
| 2026-12-09 | M12bis T22 | Événement de démonstration `skyzer_beyond:demo_event` | Enregistré au démarrage du serveur si `taverne.demoEvent` (défaut vrai), à couper quand les vrais événements existent |
| 2026-12-09 | M12bis T24 | Config de la taverne | Groupe `taverne` (et non `spawn`) pour ne pas empiler deux groupes homonymes dans le fichier TOML ; durée d'effet max 1 200 ticks |
| 2026-12-09 | M12bis T20-T24 | Visuels (Présentoir, Pylône, Tableau, Pupitre, Enseigne, Aubergiste, boissons) | Provisoires générés par script, comme la Sentinelle ; la Tâche 17 (Blockbench + validation de Killian) les remplace |
