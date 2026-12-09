# Kit de pages MCEF — mise en page des écrans hybrides

Le jeu envoie à la page un **layout** (`Kit._layout`) : cadre du conteneur, zones de cases, panneau latéral, `cell` (pixels CSS d'une cellule de 18).
`kit.js` applique ensuite la mise en page **déclarative** (`Kit.place`). Toutes les valeurs sont en **unités d'interface**, jamais en pixels.

| Attribut | Effet |
|---|---|
| `#panel` | cadre placé sur celui du jeu |
| `data-at="x,y,w,h"` | position/taille dans le cadre |
| `data-anchor="zone"` + `data-side="left\|right\|above\|below"`, `data-gap`, `data-w`, `data-h` | colle à une zone de cases (hauteur 18 par défaut à gauche/droite) |
| `data-font="n"` | corps du texte |
| `data-kit="side"` | panneau latéral, à gauche du cadre (la paire est centrée), réduit si la fenêtre est étroite et borné à sa hauteur (le contenu défile) ; placement calculé par `HybridPlacement` ; JEI s'en écarte (`SideAreaScreen`). Un écran hybride tient dans 320 x 240 unités, panneau compris |

Règles apprises (voir `tasks/lessons.md`) : la cellule d'une case (18) commence **1 unité avant** l'origine de son objet (16), la zone dessinée en tient compte ;
un `zoom` CSS multiplie aussi `left`/`top` ; une page lit ses données dans `Kit.onState`, pas `onInit` ; fonds de panneau **opaques**.
Exemple complet : `html/borne/index.html`.
