# Contrats (quêtes quotidiennes et hebdomadaires des trois Ordres)

Notice réécrite par le mod à chaque démarrage.

Recharger : `/skz contracts rebuild` (OP ou console : relit ces fichiers, `titles/`, `cosmetics/`, et reconstruit
les listes de cibles). `/skz contracts report` écrit les cibles écartées et pourquoi ; `/skz contracts why <id>`
l'explique pour une seule cible. Les contrats déjà tirés ne
changent pas. Un fichier invalide est signalé ; l'ancienne valeur est gardée (au démarrage : l'exemple du mod).

Ordres : `seve`, `engrenage`, `etoiles`. Types : `harvest`, `delivery`, `hunt`, `explore`. Difficultés : `easy`,
`medium`, `hard`. Les noms de fichiers sont fixes. Les champs absents prennent leur défaut, les inconnus sont ignorés.

## filters.json : ce qui peut être demandé

Listes d'ids : `blacklist_items`, `blacklist_blocks`, `blacklist_entities`, `blacklist_biomes`,
`blacklist_structures`, `blacklist_mods` (namespaces), `blacklist_tags`, `blacklist_regex` (expressions Java
cherchées dans l'id), `forbidden_words` (cherchés dans l'id et le nom), `allowed_dimensions`, `natural_blocks`,
`natural_block_tags`, `spawner_entities`, `boss_extra`, `extra_findable_entities`.
Tables : `mod_acts` (namespace : Acte 1 à 3), `default_act` (1 à 3, défaut 1), `dimension_acts` (dimension :
Acte), `order_mods` (Ordre : liste de namespaces), `boss_summons` (boss : liste d'objets d'invocation),
`boss_dimensions` (boss : dimension).

**Une liste absente est vide** (donc aucune dimension autorisée) : partez du fichier fourni.

<!-- test: filters -->
```json
{ "blacklist_items": ["minecraft:bedrock"], "allowed_dimensions": ["minecraft:overworld"], "mod_acts": { "create": 2 } }
```

## difficulty.json : quantités demandées

| champ | valeurs | défaut |
|---|---|---|
| `daily_by_depth` | profondeur de fabrication `"0"` à `"4"` : quantité (1 à 100000) | 32, 16, 8, 4, 2 |
| `weekly_multiplier` | 1 à 100 (quantités d'objets) | 4 |
| `hunt_daily` / `hunt_weekly` | 1 à 10000, pour un monstre facile ; la moitié en moyen, un cinquième en difficile | 10 / 30 |
| `hunt_medium_health` / `hunt_hard_health` | points de vie à partir desquels un monstre est moyen, puis difficile | 40 / 100 |
| `hunt_max_health` | au-delà, le monstre n'est jamais demandé (les boss ont leur propre liste) | 300 |
| `hunt_rare_share` | 0 à 1 : sous cette part des apparitions, un cran de difficulté en plus | 0.02 |
| `item_overrides` | id d'objet : quantité (1 à 100000) | aucun |
| `mod_multipliers` | namespace : 0.01 à 100 | aucun |
| `rarity_depth_bonus` | rareté (`common`...`epic`) : 0 à 8 | aucun |
| `loot_only_depth_bonus` | 0 à 8 | 4 |
| `origin_depths` | rareté selon l'origine : `chest`, `trade`, `gameplay`, `fishing_treasure`, `boss`, 0 à 8 | voir le fichier |
| `natural_depths` | rareté d'un bloc du monde (id ou `#tag` : 0 à 8) | voir le fichier |
| `biome_common_share` / `biome_rare_share` | part du monde : au-dessus, biome facile ; en dessous, semaine seulement | 0.02 / 0.004 |

<!-- test: difficulty -->
```json
{ "daily_by_depth": { "0": 64 }, "weekly_multiplier": 4, "item_overrides": { "minecraft:diamond": 3 } }
```

## rewards.json : barème

Ordre, puis type, puis difficulté : `eclats` (centimes), `xp` (points, 0 à 1000000), `reputation` (0 à 1000000),
chacun défaut 0. Une case absente ne paie rien. Autres champs : `weekly_multiplier` (1 à 100, défaut 5),
`item_value` (type : part du prix de rachat des objets demandés que le Contrat paie au moins, jamais plus que leur
prix d'achat ; défaut `delivery` 1.5, `harvest` 0.5),
`pool_rolls` (`daily` 0 à 16 défaut 0, `weekly` 0 à 16 défaut 1 : tirages dans `reward_pools/`), `type_weights`
(Ordre : type : poids), `categories` (nom de catégorie : même structure que la racine).

<!-- test: rewards_scale -->
```json
{
  "seve": { "harvest": { "easy": { "eclats": 1000, "xp": 20, "reputation": 10 } } },
  "pool_rolls": { "daily": 0, "weekly": 1 },
  "type_weights": { "seve": { "harvest": 40, "delivery": 30, "hunt": 15, "explore": 15 } }
}
```

## reward_pools/<ordre>.json : bonus tirés au hasard

`entries` : `weight` (1 à 1000000, défaut 1) et `rewards` (types dans `../chronicles/LISEZMOI.md`).

<!-- test: pool -->
```json
{ "entries": [ { "weight": 10, "rewards": [ { "type": "item", "item": "minecraft:emerald", "count": 2 } ] } ] }
```

## reputation.json : paliers

Ordre : liste de paliers `id`, `name` (texte), `min` (réputation requise), `titles` et `cosmetics` (ids débloqués,
facultatifs). Les `min` se suivent en croissant (voir le fichier fourni).

<!-- test: reputation -->
```json
{ "seve": [
  { "id": "inconnu", "name": { "fr_fr": "Inconnu", "en_us": "Stranger" }, "min": 0 },
  { "id": "allie", "name": { "fr_fr": "Allié", "en_us": "Ally" }, "min": 100, "titles": ["allie_seve"] }
] }
```

## English summary

Fixed file names: target filters, quantities, reward scale, random reward pools, reputation tiers. Reload with
`/skz contracts rebuild`. A missing filter list is empty, so edit the shipped files rather than starting over.
