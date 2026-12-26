# Wiki Skyzer Adventure Beyond

Site statique (FR/EN), publié par GitHub Pages depuis ce dossier (`.github/workflows/wiki.yml`).
En ligne : https://jlskyzer.github.io/skyzer-adventure-beyond/ — aperçu local : `python -m http.server -d wiki 8000`.

**Ce dossier sert deux fois** : en ligne, et dans le jeu (menu Échap, carte « Wiki »). La compilation du mod embarque `app.js`,
`style.css`, `media/` et les deux `data/*.json` ; `app.js` reconnaît le jeu à `window.WikiGame` (pas de `fetch`, d'adresse ni de
`localStorage` là-bas). Noms d'images en minuscules, sans espace : les autres ne sont pas servis en jeu.

## La règle : l'image d'abord, peu de texte
Killian, le 26/12/2026 : « trop de trucs à lire, trop d'infos d'un coup ». Un joueur doit comprendre une page sans lire un pavé.

- **Accueil** : une image, une question, six sujets. Rien d'autre.
- **Sujet** : une tuile par article (image, titre, `short` de 72 caractères au plus).
- **Article** : `lead` (160 caractères environ), image, puis **une seule partie ouverte** (trois ou quatre étapes courtes).
  Tout le reste est replié.
- Ne rien supprimer pour faire court : replier. Ne rien inventer : chaque affirmation se vérifie dans le code ou un film.
- Vraies images seulement : images de film recadrées, ou rendus des modèles validés pour les blocs. Une image manquante =
  bloc `hero` avec `todo`. Regarder chaque image à côté de sa légende avant de publier.
- Les deux langues ensemble, joueur tutoyé, noms officiels des fichiers de langue. Relire à 1280 et à 390 px de large.

## Données : `data/fr.json` et `data/en.json` (même structure)
- `ui`, `home`, `topics` (`id`, `title`, `cover` ; le sujet sans image, Staff, n'est lié qu'en bas de page).
- `articles` : `id`, `topic`, `title`, `short`, `lead`, `cover`, `caption`, `blocks`, `staff`. L'ordre fait le lien « Ensuite ».

## Ce que fait le moteur (`app.js`)
- Le premier titre `h2` reste ouvert s'il ouvre l'article ; chaque `h2` suivant devient un volet (`"open": true` pour l'ouvrir).
- Une étape de plus de 130 caractères garde ses premières phrases ; la suite va dans « Plus de détails ».
- Un `text` de plus de 240 caractères devient une liste, une phrase par ligne.
- Blocs : `hero` (`src`, `caption`, `marks` = repères numérotés en %), `h2`, `text`, `steps`, `tiles` (image, titre, phrase ;
  `small` pour des icônes), `numbers`, `states`, `table`, `problems`. `steps` = une vraie suite ; une liste de commandes = `numbers`.

## Staff
Sujet `staff` : **chaque jalon livré met à jour commandes, permissions et fichiers**, relevés dans le code, FR et EN ensemble.

La Vigie n'a pas de page depuis le 26/12/2026 : AE2 est sorti du pack et le bloc n'existe qu'avec lui. Son article est dans
l'historique (`git log -- wiki/media/vigie.webp`), à remettre si AE2 revient.
