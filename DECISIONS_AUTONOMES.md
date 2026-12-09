# Décisions prises en autonomie (sans Killian)

Pendant que Killian dort, chaque question qui se pose est tranchée par l'option **recommandée**, puis notée ici.
Killian relit au réveil et dit ce qu'il change. Format : date | jalon | question | choix fait | pourquoi | comment le changer.

| Date | Jalon | Question | Choix fait | Pourquoi | Pour changer |
|---|---|---|---|---|---|
| 2026-12-09 | tous | Tests et films : mods nécessaires seulement ou pack complet ? | Mods nécessaires du dev (serveur + client Forge de développement) ; pack complet seulement quand un plan l'exige | Rapide, reproductible, ne touche pas l'instance de Killian | Le dire : on filme sur une copie du pack |
| 2026-12-09 | M0a | Où mettre les films ? Commités ? | Dossier `videos/<jalon>.mp4` à la racine ; **non commités** (`.gitignore`, 18 Mo chacun, dépôt public) ; envoyés aussi dans la conversation | Retrouvables naturellement sans alourdir le dépôt | Retirer `videos/*.mp4` de `.gitignore` (ou Git LFS) |
| 2026-12-09 | M0a | Outil de film | Source set `devcontent` (jamais dans le jar) : automate client + scénario par jalon ; `tools/film/film.ps1 -Jalon <id>` fait serveur dédié + client + montage MP4 (encodeur Windows, sans ffmpeg) | Même principe que OneForAllSurvival, vérifié sur un vrai serveur dédié | — |
| 2026-12-09 | M0a | Textures / modèles 3D / structures (consignes de Killian reçues pendant la nuit) | Textures en SVG puis PNG ; modèles 3D dans Blockbench (resté ouvert, jamais fermé) ; structures en `.schem` + un site d'aperçu de tous les `.schem` | Demandé par Killian | — |
| 2026-12-09 | M0b T8 : police Cinzel non téléchargée (le plan demande l'accord de Killian) ; titres en serif de repli, `kit.css` prête à charger `kit/fonts/cinzel-wght.ttf` | À valider au réveil |
