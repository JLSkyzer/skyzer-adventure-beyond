# Blasons d'Équipage : ajouter des formes et des motifs

*(English below)*

| Dossier | Contenu |
|---|---|
| `shapes/` | une image PNG par forme (l'écusson) |
| `patterns/` | une image PNG par motif (posé dessus, coupé au bord de la forme) |
| `examples/` | deux modèles à copier et à redessiner |

1. Dessine un PNG carré, 256 × 256, fond transparent (1024 × 1024 et 512 Kio au plus).
2. Peins avec **une seule couleur d'exemple**, la tienne, et ses ombres :
   - la couleur la plus présente devient la couleur choisie par le joueur ;
   - plus sombre : une ombre ;
   - plus clair : un reflet.
3. Nomme le fichier en minuscules, chiffres et `_` : `dragon.png`, `tete_de_loup.png`.
4. En jeu, sur le serveur : `/skz crew crests reload` (ou redémarre).

Le contour est ajouté par le jeu. Un fichier qui porte le nom d'un dessin du mod le remplace. Un fichier retiré n'efface
rien : le blason reprend l'hexagone jusqu'à son retour. En multijoueur, seul le serveur a besoin des fichiers : il les envoie
aux joueurs. 48 formes et 48 motifs ajoutés au plus.

---

# Crew crests: add shapes and patterns

| Folder | Content |
|---|---|
| `shapes/` | one PNG per shape (the badge) |
| `patterns/` | one PNG per pattern (drawn on top, cut at the edge of the shape) |
| `examples/` | two templates to copy and redraw |

1. Draw a square PNG, 256 × 256, transparent background (1024 × 1024 and 512 KiB at most).
2. Paint with **one sample colour**, your own, and its shades:
   - the most common colour becomes the colour picked by the player;
   - darker: a shadow;
   - lighter: a highlight.
3. Name the file with lowercase letters, digits and `_`: `dragon.png`, `wolf_head.png`.
4. In game, on the server: `/skz crew crests reload` (or restart).

The outline is added by the game. A file named like one of the mod's drawings replaces it. Removing a file erases nothing: the
crest falls back to the hexagon until it returns. In multiplayer only the server needs the files: it sends them to the players.
At most 48 added shapes and 48 added patterns.
