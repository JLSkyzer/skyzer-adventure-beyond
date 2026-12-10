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

| Famille | Biomes | Petite (2 variantes) | Moyenne | Grand complexe |
|---|---|---|---|---|
| Sève | forêts, jungles | 11 × 9 × 11 | nef en ruine, 23 × 13 × 23 | temple hexagonal, arène, colonnade, jardins, 61 × 30 × 61 |
| Engrenage | montagnes, collines (enterrée) | 13 × 8 × 13, 6 blocs sous le sol | atelier, 25 × 19 × 25, 12 blocs | 57 × 34 × 57, 28 blocs |
| Étoiles | badlands, désert, montagnes | observatoires, 9 × 13 × 10 | 21 × 26 × 21 | dôme et tours, 55 × 42 × 55 |

## Jeu

- Petites : un coffre, pas de Sentinelle. Moyennes : deux coffres, une énigme et quelques Sentinelles. Grands
  complexes : quatre coffres, une arène avec son `arena_core` (réservé à M15) et un Colosse.
- Énigmes : porte à Sève ouverte par un socle. Sans code, un cristal de Sève l'active (10 s). Avec code, trois leviers
  autour du socle à tirer dans l'ordre indiqué par le nombre de bougies sous chacun (une, deux, trois).
- Pièges de l'Engrenage : plaque de pression et trappe voisine au-dessus d'une fosse à toiles, sans câblage.

## Écarts au plan, à valider

- La moyenne Ruine de Sève utilise la porte à Sève au lieu d'une porte à pistons.
- Les copies `.schem` sont déjà dans les ressources : la génération reste coupée par le réglage.
