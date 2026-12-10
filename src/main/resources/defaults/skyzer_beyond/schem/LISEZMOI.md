# Structures (.schem)

Notice réécrite par le mod à chaque démarrage.

Fichiers `.schem` (format Sponge) facultatifs. Le nom est le chemin sans extension, `[a-z0-9_/]`, 64 au plus
(`ruines/tour.schem` : `ruines/tour`). Un fichier de ce dossier **remplace** la structure du même nom livrée dans le
mod (ex. `spawn_seuil_des_eveilles`).

Commandes (OP ou console) : `/skz schem reload` après un changement,
`/skz schem place <nom> <x y z> [none|cw90|cw180|ccw90] [none|left_right|front_back]`.

Pièges : un fichier illisible est signalé au journal et **la structure du mod n'est pas reprise** ; un nom hors de la
règle est ignoré ; remplacer le fichier ne reconstruit rien de ce qui est déjà posé.

## English summary

Optional Sponge `.schem` files; a file here overrides the built-in structure of the same name. Reload with
`/skz schem reload`, place with `/skz schem place`.
