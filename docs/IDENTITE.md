# Identité visuelle de Skyzer Adventure Beyond

Décision autonome du 2026-12-09 : l'ancien branding du pack (or `#c9850a`, hexagones, sève verte) est **périmé**
pour ce mod. Killian jugera à son réveil ; changer = modifier les variables de `html/kit/kit.css`.

- **Idée** : un monde au-delà de l'horizon — une orbite inclinée autour d'une étincelle à quatre branches.
- **Palette** : nuit `#0b0f1a` / `#070a14→#0f1830` ; bordure `#263042` ; **aube** `#ff7a45` (accent chaud, titres,
  filets) ; **aurore** `#3ee6c4` (validation, succès) ; texte `#e8eefc` / `#8b949e` ; erreur `#ef4444`.
- **Signature** : dégradé aube → aurore (`--signature`).
- **Typo** : Cinzel (titres, OFL), système sans-serif (corps).
- **Logo** : `branding/logo.svg` (aussi `kit/img/hex.svg` et `sceau/seal.svg`).
- **Formes** : cadres à losanges aux coins opposés, double filet — conservés (lisibilité).

## Règle (Killian, 2026-12-10) : tout est neuf
Le design du mod **et** du modpack repart de zéro. Aucune image, texture ni couleur de l'ancien pack n'est reprise ou
dérivée, y compris quand un plan le demande ; le `branding/` de l'instance n'est pas une source.

## Scène d'accueil et de chargement
Vue de très haut : horizon courbe d'un monde éteint (liseré aurore → aube), grande orbite inclinée du logo avec
l'étincelle, îles suspendues, obélisque et **Arche brisée** figée à la Rupture, planète annelée au loin.
Dessinée par `tools/branding/scene.html` ; rendu : `node tools/branding/render_scene.mjs` → `art/loading/`.
