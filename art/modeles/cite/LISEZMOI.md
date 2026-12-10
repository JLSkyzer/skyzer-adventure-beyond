# Cité Figée (M17) : modèles, textures et structures proposés

Statut : **validé par Killian le 2026-12-10** (sept planches) et intégré dans `src`. La Cité reste coupée par
défaut (`city.enabled`, qui demande aussi `space.enabled`). Rien n'a été essayé en jeu.
Tout est généré par code : aucune image de Minecraft, d'un mod ou de l'ancien pack n'est lue.

Retouches faites à l'intégration, dans le même style : maisons du marché et ruines avec chaînages en calcite,
charpente en épicéa écorcé et toits en cuivre oxydé ciré ; jardins avec buttes de neige (une marche au plus entre
deux cases, arène et allées plates) et arbres de verre de 12 à 17 blocs de fût. Les planches validées sont d'avant
ces retouches.

## Générer

    py art/modeles/cite/generer.py [dossier des planches] [--sans-planches] [--planches=1,5]

Planches (par défaut dans `videos/planches_m17/`, jamais commitées) : 1 créatures hostiles, 2 boss et faune,
3 blocs, objets et ciel, 4 palais, 5 marché et atelier (la même tâche écrit aussi la planche 6, observatoire
et jardins), 7 ruines.

| Fichier | Rôle |
|---|---|
| `cite_formes.py` | les six créatures en boîtes et leurs animations (noms appelés par le code) |
| `cite_pixels.py` | textures 16×16 des blocs et objets, anneaux et aurores |
| `structures.py` | les huit structures et leurs repères |
| `geo/`, `animations/`, `textures/` | sorties GeckoLib et PNG |
| `schem/city/` | les huit `.schem` |
| `a_integrer/` | structure de monde des ruines et ciel de la Cité |

## Conception des structures

Repère commun : (0, 0, 0) est la case centrale au niveau du dessus de l'île (y = 100 en jeu), on marche à
y = 101. `QuarterPlacer` pose chaque quartier à son ancre ; aucune case non écrite ne touche l'île.
Demi-largeur 48 au plus (le palais s'arrête à 47, l'aire d'arrivée est à x = 56).

| Structure | Contenu | Repères |
|---|---|---|
| `palace` | quatre portes, quatre tours, rotonde et coupole en suspens, autel, sanctuaire au nord de sa porte | `boss`, `sanctum` |
| `market` | huit étals, maisons à arcades, charrette, pupitre | phare |
| `workshop` | halle, forge, deux cuves de fusion en cuivre, dalle d'épreuve 21 × 21 | 8 `wave` |
| `observatory` | rotonde vitrée, coupole fendue, lunette, carte des étoiles, pupitre | phare |
| `gardens` | cercle de rayon 14, ronces, bassins, arbres de verre, gloriette | `warden` |
| `ruin_small_a`, `ruin_small_b`, `frozen_house` | ruines de monde, 1 ou 2 coffres | `loot_chest` (`chests/city_ruin`) |

Aucun coffre des `.schem` n'est prérempli : le butin vient de la table au premier pillage (Lootr si présent).
Blocs de Minecraft employés (aucun fichier copié, seuls les identifiants) : neige, glaces, laines, cuivre ciré,
épicéa, calcite, cuivre oxydé ciré, coffres, tonneaux, pupitres, bibliothèques, enclumes, chaînes, lanternes.

## Intégrer

    py art/modeles/cite/integrer.py

Régénère puis copie `geo/`, `animations/`, `textures/` et `schem/` dans `src/main/resources/assets/skyzer_beyond/`,
et `a_integrer/` dans `src/main/resources/`. Ne pas retoucher ces copies à la main : elles seraient écrasées.

Ruines de monde : refusées au-dessus du vide, sur les îles des quartiers et en travers des ponts
(`SchemStructure`, porte `city`), et là où le dénivelé sous l'emprise dépasse 6 blocs.
