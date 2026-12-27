# M26 — L'Entrepôt trouve tout seul : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** « je veux ça » suffit. Le joueur donne un objet ; l'Entrepôt cherche comment le faire avec ses machines et son stock,
tient des stocks minimums, et propose d'acheter ce qui manque.

**Architecture :** des **lecteurs** traduisent les recettes du serveur en une forme commune (`smart.Way`). Un **calcul pur**
(`smart.Planner`) choisit les étapes. Un **souhait** (`smart.Wish`), gardé dans `warehouse.dat`, lance les étapes comme des
commandes ordinaires de M25 et recalcule quand elles s'arrêtent. Aucun nouvel échange d'objets : tout passe par M25.

**Spec :** `CAHIER_ENTREPOT.md` S8.3 à S8.5, S13.3, S14 (critères 85, 86).

## Écarts décidés en écrivant (ils remplacent ce qui suit)
- Pas de classe `Wish` : la commande de l'objet voulu porte `smart`, ses étapes portent `group` = son identifiant. Annuler, mettre en
  pause ou avancer la tête vaut pour ses étapes. Un stock minimum est une commande `quiet`, rangée dans les racks, sans alerte.
- Pas de lecteur par mod : un seul `WayReader`, et une table `data/skyzer_beyond/warehouse_machines/<mod>.json` (type de recette,
  blocs, noms des champs d'entrée et de sortie). Ajouter une machine = une ligne de datapack.
- Le tailleur de pierre et la table de forge n'ont pas d'inventaire : un Coupleur ne peut pas les servir. Ils ne sont pas lus.
- Pas lus non plus : presse à métal d'Immersive Engineering, chimie de Mekanism, autel d'infusion de Mystical Agriculture.
- Carte intelligente : `Card` dont la machine est `*`, un seul objet, aucun ingrédient.
- Minimum et interdit : `Rule`, par Entrepôt, réglés au Panneau.
- Achat : `Purchases` et `WishFeed`. La livraison arrive au Terminal de commande du joueur collé à un Importeur. L'offre n'apparaît que si le
  Comptoir vend **tout** ce qui manque, et ne vaut que pour le prix affiché.
- Ce qui manque est ce qu'il y a de plus simple à trouver : vendu au Comptoir, puis du jeu de base, puis d'un mod. Une forme compacte
  (un bloc pour faire ses propres lingots) n'est jamais réclamée. Sans cela, une pioche demandait un bloc de fer ou du minerai de Lune.
- Un terminal simple n'ouvre ses cases à aucune machine : un Importeur du même propriétaire vide un Terminal de commande, un Exporteur
  remplit un Terminal d'expédition (S7.4, manquait à M24).

## Contraintes
- Le souhait ne compte rien lui-même : ce qui est fait se lit dans ses commandes. Une coupure ne peut donc rien fausser.
- Un résultat au hasard ne compte que pour sa part garantie. Un objet interdit n'est jamais pris par un calcul, même en stock.
- Calcul hors du fil du serveur, sur une copie du stock et des recettes ; au plus 64 étapes et 20 000 essais, sinon « trop
  d'étapes ». Un seul calcul à la fois par Entrepôt.
- Un lecteur vit derrière `ModList.isLoaded` ; une recette illisible est ignorée, jamais une panne.
- Achat : prix affiché, accord explicite du joueur, compte du demandeur, jamais un achat automatique.
- Clés `en_us` et `fr_fr`. Peu de texte : l'arbre est en images.

## Points de relecture
1. Boucle lingot ↔ bloc, ou recette dont le résultat est aussi l'ingrédient : le calcul finit et ne la prend pas.
2. Deux branches qui veulent le même stock : il n'est compté qu'une fois.
3. Un joueur retire un ingrédient pendant la fabrication : le souhait recalcule au lieu d'attendre pour toujours.
4. Une étape intermédiaire va dans les racks, pas au Terminal de dépôt ; seul le résultat voulu y va.
5. Stock minimum : jamais deux souhaits pour le même objet, et rien si l'objet est déjà en route.

## Interfaces
- `craft.smart.Way<K>` (pur) : `machine`, `inputs` (liste de `Need(any: List<K>, count)` ; neuf cases pour la grille, `null` si
  vide), `outputs` (sûrs). `card(choix)` rend une `Card<K>` exacte.
- `craft.smart.Planner<K>` (pur) : `plan(goal, wanted, stock, ways(K), usable(Way), banned)` →
  `Plan(steps: List<Step(card, runs)>, taken: Map<K, Long>, missing: Map<K, Long>, Outcome)` ; `Outcome` = `OK`, `MISSING`,
  `NO_WAY`, `TOO_LONG`. Ordre des étapes : les ingrédients avant ce qui s'en sert.
- `craft.smart.WayReader` : `List<Way<ItemKey>> read(RecipeManager, RegistryAccess)` ; `smart.Ways` les garde par résultat, refait
  à chaque rechargement des données.
- Lecteurs : `VanillaWays` (établi, four, haut fourneau, fumoir, tailleur de pierre, forge) ; `compat.create.CreateWays`,
  `compat.mekanism.MekanismWays`, `compat.immersive.ImmersiveWays`, `compat.mystical.MysticalWays`.
- Machines d'un type de recette : `data/skyzer_beyond/warehouse_machines/<nom>.json` (`{"type": "minecraft:smelting",
  "blocks": ["minecraft:furnace"]}`), modifiables par datapack.
- `craft.smart.Wish` : `id, player, goal, wanted, orders` ; `Order.wish` (facultatif), `Order.inner` (rangé dans les racks).
- `craft.AutomationBlockEntity` : cartes intelligentes, objets interdits, minimums.

## Tâches

### 1. Le calcul
- [x] JUnit `PlannerTest` : objet en stock, rien à faire ; trois étapes dans l'ordre ; le chemin le plus court gagne ; à longueur
  égale, l'ingrédient le plus abondant ; boucle lingot ↔ bloc ; stock partagé par deux branches ; objet interdit ; surplus d'une
  étape réutilisé ; ce qui manque est nommé ; 5 000 recettes sous 50 ms ; limite atteinte → `TOO_LONG`.
- [x] `Way`, `Planner`.

### 2. Lire les recettes
- [x] GameTest : établi, four, tailleur de pierre lus ; une recette à variantes garde ses variantes.
- [x] `VanillaWays`, table des machines, puis les quatre mods. Essai dans la copie du pack : nombre de recettes lues par mod.

### 3. Le souhait
- [x] GameTests : objet à trois étapes ; ingrédient retiré en route ; annulation (rien de perdu) ; redémarrage au milieu.
- [x] `Wish`, étapes rangées dans les racks, alerte seulement à la fin.

### 4. Minimums et interdits
- [x] GameTests : le minimum lance une seule fabrication, s'arrête au seuil ; l'objet interdit n'est pas pris.
- [x] Réglage depuis le Panneau, objet par objet.

### 5. Acheter ce qui manque
- [x] GameTest : prix montré, refusé → rien ; accepté → un Messager livre à un Terminal de l'Entrepôt, la fabrication repart.

### 6. Écrans
- [x] Panneau : tout objet faisable se demande, même sans carte. L'arbre des étapes en images avant de valider.
- [x] Station d'automatisation : carte intelligente (un seul objet, pas de machine).

### 7. Preuves
- [x] Arrêt brutal avec un souhait en cours. Copie du pack : objet à trois étapes sur deux mods (critère 85).
- [x] Wiki, **vidéo finale de l'étape 5**, ménage, note du réveil.
