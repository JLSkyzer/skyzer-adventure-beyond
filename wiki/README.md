# Wiki Skyzer Adventure Beyond

Site statique (FR/EN), publié par GitHub Pages depuis ce dossier (`.github/workflows/wiki.yml`).

- Contenu : `data/fr.json` et `data/en.json` (même structure : `ui`, `home`, `articles`). Blocs : `hero`, `h2`, `steps`, `states`, `numbers`, `problems`, `text`, `planned`.
- Règles : rien d'inventé (chaque affirmation vérifiée dans le code ou le film), vraies captures seulement
  (une image manquante = bloc `hero` avec `todo`), les deux langues mises à jour ensemble.
- Aperçu local : `python -m http.server -d wiki 8000`.
- Blocs : `table` en plus (`head`, `rows`).
- Section Staff (groupe « Staff » : `staff-commandes`, `staff-permissions`, `staff-fichiers`) : **chaque jalon livré met à jour la section Staff (commandes, permissions, fichiers)**, relevés dans le code, FR et EN ensemble.
