# Warps

Notice réécrite par le mod à chaque démarrage.

Un fichier `<name>.json` par warp. Le plus simple est en jeu : `/setwarp <nom> [coût] [public true|false]` (objet en
main = icône), `/skz warp image`, `/skz warp description`, `/delwarp <nom>`. Après une retouche à la main : `/skz warp reload` (OP ou console).

| champ | requis | valeurs | défaut |
|---|---|---|---|
| `name` | oui | `[a-z0-9_]`, 1 à 32, = nom du fichier | |
| `target` | oui | `dim`, `pos` `[x, y, z]`, `yaw`, `pitch` (tous requis) | |
| `icon` | oui | `{"id": "minecraft:compass", "Count": 1}` | |
| `description` | non | `{"fr_fr": "…", "en_us": "…"}` | vide |
| `costCents` | non | prix en centimes | 0 |
| `isPublic` | non | permission `skyzer_beyond.warp.<name>` accordée par défaut | `true` |
| `image` | non | un décor du mod : `marche`, `observatoire`, `jardins`, `palais`, `taverne`, `lune`, `borne`, `entrepot`, `atelier`, `pont` ; ou `nom.png` ajouté par un pack de ressources | aucune |

<!-- test: warp -->
```json
{
  "name": "mine",
  "target": { "dim": "minecraft:overworld", "pos": [100.5, 64.0, -20.5], "yaw": 90.0, "pitch": 0.0 },
  "icon": { "id": "minecraft:iron_pickaxe", "Count": 1 },
  "costCents": 500
}
```

Pièges : un champ facultatif mal typé est remplacé sans erreur par son défaut.

## English summary

One JSON per warp, file name = `name`. Easiest: `/setwarp` in game. Reload after hand edits: `/skz warp reload`.
