# M30 — Entrepôt, étape 9 : machines de Create et recettes au hasard

**But :** `CAHIER_ENTREPOT.md` S18. Le joueur demande un objet ; l'Entrepôt sert les machines de Create comme les autres.
**Exécution :** par la session, à la suite de M29, sans attendre d'accord. Code préparé dans `build/m30`, intégré une fois M29 publié.

## Contraintes
- Une machine de plus reste un fichier de `data/skyzer_beyond/warehouse_machines/` ; le code ne connaît que des particularités
  (`fed`, `heat`, `wind`, `line`).
- Rien n'est créé : seul ce qui sort vraiment d'une machine compte.
- Un résultat au hasard n'est jamais promis : la page dit « environ N essais ».
- Create 6.0.8, version du pack. Textes en `en_us` et `fr_fr`.

## Pièges à couvrir par un essai
1. Une recette au hasard qui ne donne jamais rien : l'Entrepôt s'arrête avant d'user tout le stock.
2. La chance sourit plus tôt que prévu : les ingrédients non utilisés reviennent, rien ne reste dans la machine.
3. Deux ingrédients sur un dépôt : le second va dans la main du déployeur, pas dessous.
4. Un brûleur éteint : la commande dit « le brûleur ne chauffe pas », elle n'accuse pas la recette.
5. Une entrée sans sortie de la même couleur : dit tout de suite, aucun ingrédient ne part.

## Tâches

### 1. Le hasard
- `Card.odds` (1 par défaut), `runsFor` et `expected` en moyenne ; `Way.lucky` (objet, quantité, chance) ; `WayReader` garde les
  chances ; `Planner` compte 1/chance étapes, donc une recette sûre passe avant.
- `Order.left` relance tant que le compte n'y est pas. Coupleur : un essai est fini quand un résultat sort, ou quand ses ingrédients
  ont quitté la machine et que plus rien ne bouge pendant 5 s. Abandon après 12 fois le nombre moyen d'essais sans aucun succès.
- `WarehousePlans.known` : une carte dessinée à la main ou par le « + » de JEI apprend ses chances, ses vraies quantités et son feu.

### 2. Les chaînes
- `CouplerBlockEntity.Mode` : seul, entrée, sortie ; huit couleurs. La sortie porte la commande de l'entrée le temps qu'un Porteur
  vienne chercher le résultat. Une chaîne d'assemblage compte un raté pour chaque autre objet qui sort.
- Page du Coupleur : trois boutons, huit couleurs, et ce que fait la chaîne.

### 3. Les machines
| Machine | Où va le Coupleur |
|---|---|
| Meule, bassin + presse ou mélangeur, dépôt + presse, vidangeur | contre la machine, seul |
| Bassin + brûleur | contre le bassin ; le combustible part avec les ingrédients |
| Dépôt + déployeur, dépôt + bec verseur | contre le dépôt ; l'outil au-dessus est servi aussi |
| Dépôt dans le vent (eau, feu des âmes) | contre le dépôt |
| Assembleurs mécaniques | là où pointe la dernière flèche |
| Roues de broyage, scie, tapis | une entrée et une sortie de la même couleur |

`Contraptions` contient tout ce qui parle à Create : vent, brûleur, grille d'assembleurs.

### 4. Vérifier et montrer
- `WarehouseCreateGameTests` : une machine par essai, plus la carte sans espoir et la carte qui apprend.
- Film `entrepot-9`, une page de wiki par machine, « Étape 9 - Create.mp4 ».
