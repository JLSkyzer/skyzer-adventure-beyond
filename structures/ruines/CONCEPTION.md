# Ruines skyzéennes (M13) — conception

**Statut : proposé, en attente de validation de Killian.** Les `.schem` sont embarqués dans le mod mais rien ne se
génère tant que `ruins.generate = false` (`config/skyzer_beyond-world.toml`, valeur par défaut).

## Fabriquer et regarder

```
python -I structures/ruines/outils/ruines_gen.py src/main/resources/assets/skyzer_beyond/schem/ruins ^
    "<instance>/.pourclaude/assets_blocs" structures/ruines/apercus
```

Les aperçus (`structures/ruines/apercus/*.html`, un par structure) s'ouvrent dans un navigateur. Ils embarquent les
textures du pack : **jamais commités**. Les blocs du mod (porte et socle à Sève, amas, Fusionite) n'y apparaissent pas,
l'atlas ne les contient pas. Repères de chaque structure : `reperes_ruines.json`.

## Les douze structures

| Structure | Dimensions (X × Y × Z) | Ce qu'on y voit |
|---|---|---|
| Sève, petite 1 | 11 × 11 × 14 | l'autel au vieil arbre : autel à degrés, deux arches, arbre qui reprend la place |
| Sève, petite 2 | 11 × 12 × 11 | la chapelle effondrée : pignon à porte et oculus, charpente tombée, bassin |
| Sève, moyenne | 24 × 19 × 24 | nef avec rosace, clocher éventré, arcades, abside à énigme |
| Sève, complexe | 61 × 27 × 62 | arène incrustée, colonnade, enceinte, porte monumentale, Arbre-Mère |
| Engrenage, petite 1 | 13 × 19 × 13 | le puits à poulie : chevalement, grande roue, cheminée au-dessus du sol |
| Engrenage, petite 2 | 13 × 18 × 13 | la fonderie : dôme de cuivre, deux cheminées, fosse de coulée |
| Engrenage, moyenne | 26 × 28 × 25 | atelier à toit en dents de scie, presses, pont roulant, loge d'accès |
| Engrenage, complexe | 57 × 43 × 57 | halle à arène, Colosses inachevés, roue géante à demi enterrée, donjon d'accès |
| Étoiles, petite 1 | 11 × 17 × 12 | la lunette : tourelle blanche, demi-dôme à fente, lunette pointée |
| Étoiles, petite 2 | 13 × 10 × 13 | la coupole tombée : tour brisée, dôme couché à côté, cratère |
| Étoiles, moyenne | 23 × 25 × 23 | tambour à fenêtres, dôme crevé, grande lunette, planétaire |
| Étoiles, complexe | 55 × 42 × 55 | grand dôme éventré, planétaire suspendu, quatre tours différentes |

Biomes : Sève en forêts et jungles ; Engrenage en montagnes et collines, enterré (6, 12 et 28 blocs sous le sol, la
partie haute dépasse) ; Étoiles en badlands, désert et montagnes. Palettes : pierre moussue et livingrock (Sève) ;
pierre, brique, cuivre et pièces Create (Engrenage) ; calcite, ardoise et cuivre oxydé (Étoiles).

Les générateurs sont dans `outils/` : `ruines_base.py` (outils communs et contrôles de jeu), un fichier par famille.
`ruines_gen.py` refuse d'écrire si un coffre, un socle ou un cœur d'arène est inaccessible, si une Sentinelle est
enfermée ou si l'arène est encombrée.

## Jeu

- Petites : un coffre, pas de Sentinelle. Moyennes : deux coffres, une énigme et quelques Sentinelles. Grands
  complexes : quatre coffres, une arène avec son `arena_core` (réservé à M15) et un Colosse.
- Énigmes : porte à Sève ouverte par un socle. Sans code, un cristal de Sève l'active (10 s). Avec code, trois leviers
  autour du socle à tirer dans l'ordre indiqué par le nombre de bougies sous chacun (une, deux, trois).
- Pièges de l'Engrenage : plaque de pression et trappe voisine au-dessus d'une fosse à toiles, sans câblage.

## Écarts au plan, à valider

- Les Ruines de l'Engrenage dépassent maintenant du sol (cheminées, roues, toits). L'adaptation du terrain
  (`bury`) avec ces parties hautes n'a pas été vue en jeu.
- La moyenne Ruine de Sève utilise la porte à Sève au lieu d'une porte à pistons.
- Les copies `.schem` sont déjà dans les ressources : la génération reste coupée par le réglage.
