# Les interfaces en jeu : le cadre commun

Toutes les pages ouvertes en jeu ont la même disposition. Une page ne place rien elle-même : elle **décrit** son contenu,
et `kit/frame.js` + `kit/frame.css` le posent. Le menu Échap, l'accueil, le chargement, TAB, F3, le Sceau et le wiki n'en font pas partie.

- Ce qui a été validé, à regarder : `docs/maquettes/interfaces/index.html`. Pourquoi : `docs/superpowers/specs/2026-12-28-interfaces-design.md`.
- Exemples à imiter : `html/crew/` (liste et fiche), `html/borne/` (vraies cases), `html/warehouse_coupler/` (jeu visible).

## Les trois zones

| Zone | Rôle | Toujours là |
|---|---|---|
| Gauche | où je suis, où je peux aller | image, nom, état court, sous-pages avec leur compte, joueur et bourse, **sortie en bas** |
| Milieu | ce que je regarde | titre et outils en haut, contenu dessous ; ou le jeu visible (`live`) |
| Droite | ce que je vais faire | fiche du choix, sac, retour, actions secondaires, **une seule action orange tout en bas** |

## Règles

1. Une sous-page = une entrée de gauche. Jamais d'onglets ailleurs. Deux entrées au moins, sinon `nav` vide.
2. Au plus une action orange, l'action principale du moment. Les autres vont dans `alts` (deux au plus). Pas d'action orange pour un réglage : il s'applique tout de suite.
3. Ouvrir sur un choix utile déjà fait (le premier, le plus pressant). Rien à choisir : pas de fiche, le milieu s'élargit.
4. Irréversible ou coûteux : `sure: true` (deuxième clic). Jamais de fenêtre par-dessus.
5. Peu de texte : une icône ou une image, un nom, un chiffre. Aucune phrase d'explication à l'écran si une infobulle (`tip`) suffit. Un écran vide dit en une ligne quoi faire.
6. Un montant passe par `price()`, un objet par `icon()`, un joueur par `face()`. Orange = sélection et action ; vert = en ordre ou en ligne ; rouge = problème ou destruction ; or = argent. Rien d'autre.
7. Pas de majuscules forcées, pas d'arrondis, pas d'ombres, pas de dégradé décoratif. Cinzel (`.tt`) seulement pour les titres.
8. CSS de page : seulement ce qui n'existe pas dans `frame.css`, jamais de règle sur `.col .place .ents .foot .mid .bar .side .card .say .alts .go`. Les pièces manquantes et réutilisables se signalent, elles vont dans le cadre.
9. L'espace de travail fait 960 × 540 px CSS, en 1920 × 1080 comme en 1280 × 720 ; il grandit sur les écrans plus larges. Rien ne doit dépendre d'une largeur fixe du milieu (452 px avec une fiche, 724 sans).
10. Sécurité : textes par `h()` seulement (jamais `innerHTML`), aucune décision côté page, aucune adresse hors `mod://skyzer_beyond/`.

## Écrire une page

```html
<link rel="stylesheet" href="mod://skyzer_beyond/kit/cinzel.css">
<link rel="stylesheet" href="mod://skyzer_beyond/kit/frame.css">
<!-- puis la feuille de la page, s'il en faut une -->
<script src="mod://skyzer_beyond/kit/kit.js"></script>
<script src="mod://skyzer_beyond/kit/frame.js"></script>
<script src="mod://skyzer_beyond/<écran>/<écran>.js"></script>
```

Même balise CSP que les autres pages, corps vide. `kit.css` ne sert qu'aux pages hors du jeu.

```js
Frame.page({
  name: 'economy.borne.title',                          // clé de langue du titre ; ou view().name, déjà traduit
  art: 'mod://skyzer_beyond/kit/art/borne.webp', obj: true, // obj : objet détouré, pas un paysage
  ui: { at: 'withdraw' },                               // état local de la page ; ui.f = textes des champs, ui.at = sous-page
  ready: s => !!s,                                      // facultatif : attendre un état complet
  state(s, ui, patch) {},                               // à chaque état reçu : retours du serveur, choix disparus
  view(s, ui) { return { … }; },                        // la description ; aucun effet de bord
  after(s, ui) {}                                       // après le dessin : canevas
});
```

`view` rend un objet, tout est facultatif :

| Champ | Sens |
|---|---|
| `name`, `status`, `ok`, `bad`, `art` | en-tête de gauche ; `art` : adresse ou nœud (blason) |
| `at`, `nav` | sous-page affichée ; entrées `{ id, label, note, due, off, tip, icon, do }`, `'-'`, `{ head, color }`, ou un groupe qui se replie `{ fold, label, color, note, kids }` (longues listes : seul le groupe courant s'ouvre). Sans `do`, l'entrée change `ui.at` |
| `title`, `tools`, `lead`, `body`, `bodyKey` | milieu ; `lead` ne défile pas ; changer `bodyKey` remonte le défilement |
| `over: true` | le contenu remplit tout le milieu, titre et outils par-dessus (cartes, plans) |
| `live: 'texte'` | pas de milieu : le jeu reste visible, ce texte en haut |
| `card`, `cardKey` | la fiche |
| `bag: true` ou nœuds | le vrai sac du joueur (menus à cases) |
| `say: { text, bad }` | ligne de retour ; `Frame.say(texte, erreur)` pour la réponse d'une action |
| `alts` | `[{ label, do, bad, on, off, tip, sure }]`, les `null` sont ignorés |
| `go` | `{ label, note, do, off, sure, tip }`, l'action orange ; `note` à droite (un prix) ; Entrée la déclenche |

### Pièces (`Frame.*`)

`h(balise, { class, text, on:{click}, tip, item, key, style, keep, draw }, …enfants)`, `t(clé, …)`, `price(centimes ou texte)`, `icon(objet, ''|'m'|'l')`,
`face(avatar, taille)`, `head({icon,title,sub})`, `kv(libellé, valeur)`, `lab(texte)`, `gap()`, `bar(part, 'warm'|'gold'|'sky'|'bad')`, `none(texte, aide)`,
`rows(…)`, `row({ icon, name, sub, right, part, on, due, off, tip, item, key, do, menu })`, `grid(n, …)`, `tile({ icon, name, note, on, off, key, do, menu })` (sans `name` : petite),
`shot({ img, name, sub, on, do })` (carte illustrée), `chip(libellé, fn, { on, off, tip, bad })`, `chips(…)`, `flag(libellé, oui, fn)` (réglage), `toggle(oui, fn)`,
`field(nom, { hint, max, start, live, change, enter, area, cls })`, `find(nom, indice, fn)` (Entrée cherche, elle n'agit jamais), `step(valeur, fn, { min, max, by, show })`, `pile(objets, { n, least, each, on })` (objets montrés),
`slots(zone, colonnes, lignes)` (**vraies cases**), `bag()`, `short(12345)`, `pager(page, pages, fn)` (feuilleter, page à partir de 0), `when(ms)` (date et heure), `ago(minutes)` (« il y a… »), `url(adresse)`, `say(texte, erreur)`, `go(id)`, `redraw()`, `ui`.

- Le dessin est refait à chaque changement, mais seul ce qui diffère est remplacé. Donner une `key` à tout ce qui peut changer d'ordre.
- `keep: true` : le contenu de ce nœud appartient à la page (canevas, nuancier) ; il n'est créé qu'une fois par `key`.
- `draw: e => {}` : appelé après chaque dessin, pour remplir un canevas.
- Après une modification de `ui`, appeler `Frame.redraw()`.
- Classes utiles sans CSS : `.txt .sub .good .bad .warm .panel .flow .arr .line .picks .pick .dots .dot .amount .read .pic .drop .ic .fc .tt`.

### Vraies cases

La page dit où : `slots('output', 9, 3)` réserve la place, le jeu y dessine les cases du menu (`webZones()` côté Java donne les noms). Une zone absente de la page est cachée et ne se clique pas.
Le sac va toujours dans la fiche (`bag: true`). Une case fait 27 px CSS en 1080p ; ne jamais dessiner dessus, ne pas mettre de cases dans une zone qui défile.

### Textes

Clés dans `lang/fr_fr.json` et `en_us.json`, préfixe `skyzer_beyond.` (ajouté par `t`). On vouvoie partout. Pour ajouter ou changer : écrire `build/lang/<écran>.json`
= `{ "clé sans préfixe": ["français", "anglais"] }` ; le banc d'essai les lit, `py build/lang/fusion.py` les verse dans les deux fichiers.

## Essayer une page sans le jeu

```bash
py tools/pages/voir.py sortie.png "crew/?menu&etat=equipage&clic=1@.ents button|.go" 960 540
```

- États d'exemple : `tools/pages/etats/<écran>/<nom>.json`, au format envoyé par le serveur (`$item`, `$text` compris).
- `clic=` : sélecteurs cliqués l'un après l'autre ; `3@sel` = le quatrième ; `sel>>texte` écrit dans un champ ; `canvas!120,40` clique à cet endroit. La console du jeu s'affiche, avec chaque demande envoyée.
- `&menu` : ouverte depuis le menu Échap ; `&lang=en_us` ; `&fond=` une image de `kit/art`.
- Serveur à garder ouvert : `py tools/pages/servir.py`, puis http://localhost:8791/.

Regarder chaque page en 960 × 540, en 1280 × 540 (écran large) et en anglais.
