# Kits

Notice réécrite par le mod à chaque démarrage.

Un fichier `<id>.json` par kit, nom = `id`. Recharger : `/skz kit reload` (OP ou console). En jeu :
`/skz kit save <id> [0|once|1h|1d12h]` crée un kit avec votre inventaire, `/skz kit delete <id>`, `/kits`, `/kit <id>`.

| champ | requis | valeurs | défaut |
|---|---|---|---|
| `id` | oui | `[a-z0-9_]`, 1 à 32 | |
| `rewards` | oui | liste de récompenses (types dans `../chronicles/LISEZMOI.md`) | |
| `name` | non | `{"fr_fr": "…", "en_us": "…"}` (textes, pas de clés) | vide |
| `icon` | non | `{"id": "minecraft:bread", "Count": 1}` (les deux ; `tag` facultatif en SNBT) | coffre |
| `cooldownSeconds` | non | 0 : sans délai ; négatif : une seule fois ; sinon secondes | 0 |
| `defaultAllowed` | non | permission `skyzer_beyond.kit.<id>` accordée par défaut | `true` |
| `starter` | non | indicatif : le kit de départ est choisi par `starterKit` (configuration serveur, `depart`) | `false` |
| `order` | non | tri à l'écran, croissant | 100 |

<!-- test: kit -->
```json
{
  "id": "outils",
  "name": { "fr_fr": "Outils", "en_us": "Tools" },
  "icon": { "id": "minecraft:stone_pickaxe", "Count": 1 },
  "rewards": [ { "type": "item", "item": "minecraft:stone_pickaxe", "count": 1 } ],
  "cooldownSeconds": 86400
}
```

Pièges : un champ **facultatif** mal écrit (type faux) est remplacé sans erreur par son défaut ; les noms de champs
sont en camelCase ; un champ inconnu est ignoré. Renommer un `id` remet les délais à zéro pour tous.

## English summary

One JSON per kit, file name = `id`. Reload: `/skz kit reload`. `cooldownSeconds` negative = once. A badly typed
optional field silently falls back to its default.
