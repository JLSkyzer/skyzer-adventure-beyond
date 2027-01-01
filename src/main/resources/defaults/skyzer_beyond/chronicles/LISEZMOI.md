# Chroniques (livre de quêtes)

Notice réécrite par le mod à chaque démarrage : n'y notez rien.

## Fichiers

```
chronicles/
  groups.json                          liste des groupes de chapitres
  chapters/<chapitre>/chapter.json     un chapitre (le dossier porte son id)
  chapters/<chapitre>/quests/<id>.json une quête par fichier (le fichier porte son id)
  reward_tables/<id>.json              tables de récompenses tirées au hasard
  .trash/                              ce que l'éditeur en jeu a supprimé (il sait le restaurer)
```

Seuls les `.json` sont lus. UTF-8 (BOM accepté), JSON strict : ni commentaire ni virgule finale.

Recharger : `/skz chronicles reload` (permission `skyzer_beyond.command.skz.chronicles.reload`, OP ou console). La
commande affiche le nombre de groupes, chapitres, quêtes et tables, puis les erreurs et avertissements : lisez-les.
Éditeur en jeu : `/skz chronicles editor` (il réécrit les fichiers ; rechargez après une retouche à la main).
Où en est un joueur, même absent : `/skz chronicles info <joueur> [quête]`.

Mises à jour du mod : un fichier livré que vous n'avez pas touché est remplacé par sa nouvelle version ; retouché, il
est gardé ; supprimé, il ne revient pas. Les groupes des trois Actes sont livrés, mais aucune quête :
tout est à écrire. Les quêtes de démonstration des anciennes versions s'effacent seules, sauf un chapitre retouché.

## Règles d'écriture

- **Identifiants** (groupe, chapitre, quête, table, objectif) : `[a-z0-9_]`, 1 à 48 caractères.
- **Un id de quête est unique dans TOUS les chapitres.** Préfixez-le par son chapitre (`mine_01_fer`).
- **Ne renommez jamais l'id d'une quête déjà publiée** : la progression des joueurs est rangée sous cet id.
- Un fichier invalide est ignoré (signalé, jamais écrasé) ; les autres chargent.
- Un **champ inconnu** (faute de frappe : `cout` au lieu de `count`) est ignoré sans erreur : le défaut s'applique.
- Un id d'objet, d'entité, de biome... inexistant **ne provoque pas d'erreur au chargement** : l'objectif n'avance
  jamais. L'éditeur en jeu le signale et propose des noms proches (F3 + H affiche l'id des objets). Sans `namespace:`, c'est `minecraft:`.
- Les tags s'écrivent **sans** `#` (`"tag": "minecraft:logs"`).

### Textes (`title`, `description`, `label`)

Trois formes : `{"fr_fr": "…", "en_us": "…"}` (à utiliser), `"ma.cle.de.traduction"` ou `{"key": "ma.cle"}`.
**Une simple chaîne est une clé de traduction**, pas un texte libre. Maximum 4 000 caractères par langue
(l'éditeur en jeu limite à 96 pour un titre, 2 000 pour une description).

Une description accepte `**gras**`, `*italique*`, des lignes `- liste`, `[texte](quest:id)`, `[texte](wiki:fiche)` et,
seule sur sa ligne, une image du mod : `![](img:nom)` parmi `chronicles`, `codex`, `contracts`, `daily`, `domain`,
`etals`, `mail`, `orders`.

### Icône

`{"item": "minecraft:book"}`, plus `"nbt"` facultatif en SNBT dans une chaîne (`"{Damage:1}"`).

## groups.json (0 à 64 groupes)

| champ | requis | valeurs | défaut |
|---|---|---|---|
| `id` | oui | identifiant | |
| `title` | oui | texte | |
| `order` | non | -10000 à 10000 | 0 |
| `color` | non | `#RRGGBB` | `#ff7a45` |

<!-- test: groups -->
```json
[
  { "id": "acte_1", "title": { "fr_fr": "Acte I", "en_us": "Act I" }, "order": 1, "color": "#1D9E75" }
]
```

## chapter.json

| champ | requis | valeurs | défaut |
|---|---|---|---|
| `id` | oui | = nom du dossier | |
| `title`, `description` | oui | texte | |
| `icon` | oui | icône | |
| `group` | oui | id d'un groupe de `groups.json` | |
| `act` | non | 0 (hors Acte) à 3 ; sert à choisir le chapitre ouvert par défaut | 0 |
| `order` | non | -10000 à 10000 (tri dans le groupe) | 0 |
| `hidden` | non | `true` : absent du livre tant qu'aucune de ses quêtes n'est finie | `false` |
| `revision` | non | réservé à l'éditeur en jeu, ne pas l'écrire | 0 |

<!-- test: chapter -->
```json
{
  "id": "mine",
  "title": { "fr_fr": "La mine", "en_us": "The mine" },
  "description": { "fr_fr": "Descendre.", "en_us": "Dig down." },
  "icon": { "item": "minecraft:iron_pickaxe" },
  "group": "acte_1",
  "act": 1,
  "order": 2
}
```

Un dossier de `chapters/` sans `chapter.json` est ignoré.

## Quête

| champ | requis | valeurs | défaut |
|---|---|---|---|
| `id` | oui | = nom du fichier sans `.json` | |
| `title`, `description` | oui | texte | |
| `icon` | oui | icône | |
| `x`, `y` | oui | nombres (décimaux admis), -10000 à 10000, voir Placement | |
| `objectives` | oui | 1 à 16 objectifs | |
| `rewards` | non | 0 à 16 récompenses | aucune |
| `shape` | non | `square`, `circle`, `diamond`, `hexagon`, `gear`, `star`, `triangle` | `square` |
| `size` | non | 0.5 à 3 | 1 |
| `color` | non | `#RRGGBB` (fond) | `#1D9E75` |
| `border_color` | non | `#RRGGBB` (bord) | `#ff7a45` |
| `dependencies` | non | `{"mode": "all", "any" ou "count", "quests": [ids], "count": N}`, 32 ids au plus | aucune (`all`) |
| `draft` | non | `true` : brouillon, invisible pour les joueurs | `false` |
| `hidden_until_unlocked` | non | invisible tant que verrouillée | `false` |
| `optional` | non | n'est plus mise en avant comme quête suggérée | `false` |
| `repeatable` | non | recommençable | `false` |
| `repeat_cooldown_seconds` | non | 0 à 31536000 ; **jamais moins de 60 s appliquées** | 0 |
| `sets_act` | non | 0 à 3 : finir la quête fait passer l'équipe à cet Acte (jamais en arrière) | 0 |
| `revision` | non | réservé à l'éditeur, ne pas l'écrire | 0 |

<!-- test: quest -->
```json
{
  "id": "mine_01_fer",
  "title": { "fr_fr": "Du fer", "en_us": "Iron" },
  "description": { "fr_fr": "Rapporte seize lingots.", "en_us": "Bring sixteen ingots." },
  "icon": { "item": "minecraft:iron_ingot" },
  "x": 0,
  "y": 0,
  "objectives": [ { "type": "item", "item": "minecraft:iron_ingot", "count": 16 } ],
  "rewards": [ { "type": "eclats", "cents": 500 } ]
}
```

La quête suivante : `"dependencies": { "mode": "all", "quests": ["mine_01_fer"] }`.

- `all` : toutes les dépendances finies ; `any` : au moins une ; `count` : au moins `count` d'entre elles. Les liens
  sont dessinés tout seuls.
- Une dépendance vers un id inexistant garde la quête verrouillée (avertissement). Un **cycle** (A attend B qui attend A) laisse
  les quêtes bloquées à jamais (avertissement).
- Les dépendances peuvent viser une quête d'un autre chapitre (le trait n'est alors pas dessiné).
- Une quête répétable repart de zéro après son délai. Pour les objectifs d'état (posséder, niveau, progrès,
  lieu), il faut d'abord ne plus remplir la condition pour qu'elle recompte.
- La progression est partagée par équipe (FTB Teams s'il est présent) ; chaque joueur réclame sa récompense
  dans le livre.

## Objectifs

Tous acceptent `"id"` (facultatif, identifiant) et `"label"` (texte facultatif ; sinon libellé généré).
« A | B » = **exactement un** des deux champs. `count` : 1 à 1000000, défaut 1.

| `type` | champs | compte quoi |
|---|---|---|
| `item` | `item` \| `tag` ; `count` ; `consume` (`false`) ; `nbt` (SNBT en chaîne) ; `strict_nbt` (`false` : le NBT demandé doit être inclus ; `true` : identique) | `consume: false` : posséder (inventaire ; le meilleur total vu reste acquis) ; `true` : livrer via le bouton du livre (objets retirés) |
| `craft` | `item` \| `tag` ; `count` ; `include_smelting` (`true`) | fabriquer (et cuire) |
| `kill` | `entity` \| `entity_tag` ; `count` | entités tuées par le joueur lui-même |
| `place` | `block` \| `block_tag` ; `count` | blocs posés, y compris avant la quête |
| `break` | `block` \| `block_tag` ; `count` | blocs cassés |
| `visit_dimension` | `dimension` (requis) | être dans la dimension |
| `visit_biome` | `biome` \| `biome_tag` | être dans le biome |
| `visit_structure` | `structure` \| `structure_tag` | être dans une pièce de la structure |
| `advancement` | `advancement` (requis) | progrès (advancement) obtenu |
| `xp_level` | `level` (requis, 1 à 10000) | niveau d'expérience atteint |
| `event` | `event` (requis, liste ci-dessous) ; `count` | une action dans le mod |
| `fluid` | `fluid` \| `fluid_tag` ; `amount` (mB, défaut 1000) | fluide porté (seaux, réservoirs) |
| `energy` | `amount` (requis, FE) | énergie portée |
| `zone` | `dimension`, `x`, `y`, `z` (requis) ; `radius` (1 à 512, défaut 8) | être à cet endroit |
| `stat` | `stat` (requis, ex. `minecraft:jump`), `value` (requis) | statistique du joueur |
| `checkbox` | aucun | le joueur coche la case dans le livre |
| `command` | aucun | validé par `/skz chronicles complete <joueurs> <quête> [id ou rang de l'objectif, à partir de 0]` |

Événements : `borne_used`, `shop_sold`, `shop_bought`, `contract_done`, `daily_claimed`, `crew_joined`,
`domain_created`, `codex_read`, `ruin_found`, `ruin_restored`, `mini_boss_defeated`, `guardian_defeated`,
`messenger_received`, `stall_opened`, `trade_done`, `city_quarter`, `city_boss`.

<!-- test: objectives -->
```json
[
  { "type": "item", "tag": "minecraft:logs", "count": 16 },
  { "type": "item", "item": "minecraft:iron_ingot", "count": 8, "consume": true },
  { "type": "craft", "item": "minecraft:crafting_table" },
  { "type": "kill", "entity_tag": "minecraft:skeletons", "count": 5 },
  { "type": "place", "block": "minecraft:torch", "count": 32 },
  { "type": "break", "block_tag": "minecraft:logs", "count": 64 },
  { "type": "visit_dimension", "dimension": "minecraft:the_nether" },
  { "type": "visit_biome", "biome": "minecraft:desert" },
  { "type": "visit_structure", "structure_tag": "minecraft:village" },
  { "type": "advancement", "advancement": "minecraft:story/mine_diamond" },
  { "type": "xp_level", "level": 30 },
  { "type": "event", "event": "contract_done", "count": 3 },
  { "type": "fluid", "fluid": "minecraft:lava", "amount": 4000 },
  { "type": "energy", "amount": 100000 },
  { "type": "zone", "dimension": "minecraft:overworld", "x": 0, "y": 80, "z": 0, "radius": 16 },
  { "type": "stat", "stat": "minecraft:jump", "value": 500 },
  { "type": "checkbox", "id": "lu", "label": { "fr_fr": "J'ai lu", "en_us": "I read it" } },
  { "type": "command", "id": "valide_par_pnj" }
]
```

Le compteur d'un objectif est rangé sous son `id` ou, à défaut, sous son type et sa cible : changer `count` ou le
libellé garde l'avancement, changer la cible le remet à zéro. Donnez un `id` aux objectifs que vous risquez de
retoucher.

## Récompenses

Valables aussi dans les kits, les tables, la connexion quotidienne, le Codex et les pools de contrats.

| `type` | champs |
|---|---|
| `item` | `item`, `count` (1 à 6400, requis), `nbt` (SNBT, facultatif) |
| `eclats` | `cents` (requis, 100 = 1 Éclat) ; `crew` (`true` : versé dans la Caisse de l'Équipage, une seule fois) |
| `xp` | `points` (0 à 1000000) et/ou `levels` (0 à 1000) ; au moins un > 0 |
| `loot_table` | `table`, `rolls` (1 à 16, défaut 1) |
| `reward_table` | `table` (id d'une table de `reward_tables/`), `rolls` (1 à 16, défaut 1) |
| `choice` | `table` : le joueur choisit lui-même un lot de cette table (quêtes seulement) |
| `command` | `command` (256 caractères au plus ; `{player}`, `{uuid}` ; exécutée par le serveur, niveau 4) |
| `reputation` | `order` (`seve`, `engrenage`, `etoiles`), `amount` (1 à 1000000) |
| `title` | `id` (titre défini dans `titles/`) |
| `cosmetic` | `id` (défini dans `cosmetics/cosmetics.json`) |
| `codex_fragment` | `collection` (id du Codex), `index` (0 à 63, facultatif : sinon au choix du Codex) |

<!-- test: rewards -->
```json
[
  { "type": "item", "item": "minecraft:diamond", "count": 2 },
  { "type": "eclats", "cents": 1500 },
  { "type": "xp", "levels": 2 },
  { "type": "loot_table", "table": "minecraft:chests/simple_dungeon" },
  { "type": "reward_table", "table": "cache_mine", "rolls": 2 },
  { "type": "choice", "table": "cache_mine" },
  { "type": "command", "command": "say {player} a fini" },
  { "type": "reputation", "order": "seve", "amount": 50 },
  { "type": "title", "id": "allie_seve" },
  { "type": "cosmetic", "id": "frame_seve" },
  { "type": "codex_fragment", "collection": "resonance" }
]
```

Si un objet, une table, un titre ou un cosmétique d'une récompense n'existe pas, la réclamation est refusée en
entier (rien n'est perdu : elle réussira une fois le fichier corrigé). Une récompense `command` ne peut être
modifiée dans l'éditeur en jeu que par un OP.

## Tables de récompenses (`reward_tables/<id>.json`)

`id` (= nom du fichier), `title`, `entries` (1 à 64) : chacune `weight` (1 à 1000000, requis) et `rewards`
(1 à 16). Une table ne peut pas en tirer une autre.

<!-- test: reward_table -->
```json
{
  "id": "cache_mine",
  "title": { "fr_fr": "Cache du mineur", "en_us": "Miner's cache" },
  "entries": [
    { "weight": 90, "rewards": [ { "type": "item", "item": "minecraft:iron_ingot", "count": 4 } ] },
    { "weight": 10, "rewards": [ { "type": "item", "item": "minecraft:diamond", "count": 1 } ] }
  ]
}
```

## Placement (`x`, `y`)

L'unité est la **case** : 56 pixels au zoom 1 ; une quête de taille 1 fait 40 pixels de large. `x` croît vers la
droite, `y` **vers le bas**. L'éditeur aimante à la demi-case. Le livre se centre seul : partez de `0,0`.

Conseil (pas une règle du mod) : 2 cases entre colonnes, 1.5 à 2 entre lignes, jamais moins de 1.5 autour d'une
quête de taille 1.5 ou plus ; progression de gauche à droite.

## Écrire beaucoup de quêtes

- Aucune limite de nombre : le livre est essayé avec 10 000 quêtes dans 100 chapitres. Conseil : 20 à 50 quêtes par
  chapitre (la carte reste lisible), et des groupes de 10 à 15 chapitres (ils se replient dans la liste).
- Ids stables, préfixés et numérotés : `chapitre_NN_sujet`.
- Générez par lot, puis `/skz chronicles reload` et visez **0 erreur, 0 avertissement**.

## English summary

One JSON file per quest in `chapters/<chapter>/quests/<id>.json`; file/folder names must match `id`; quest ids are
global and must never be renamed (player progress). Reload with `/skz chronicles reload`. A plain string is a
translation key: use `{"fr_fr","en_us"}`. Unknown fields and unknown registry ids are silently ignored. `x`/`y` are
grid cells (56 px at zoom 1), y goes down. All objective and reward types are listed above.
