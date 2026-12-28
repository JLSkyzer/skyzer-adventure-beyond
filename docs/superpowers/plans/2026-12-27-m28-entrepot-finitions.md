# M28 — L'Entrepôt, les finitions : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** relier l'Entrepôt au reste du mod : fluides, écran au mur, historique et statistiques, promenade sur un Porteur, Contrats,
Étal, Chroniques, ordinateurs.

**Architecture :** un fluide se range comme un objet : l'`ItemKey` d'une **goutte** (`fluid_drop`, 1 goutte = 1 mB). Réservations, soutes,
registre et reprise après coupure servent donc tels quels. Tout le reste lit ce que `WarehouseService` sait déjà.

**Spec :** `CAHIER_ENTREPOT.md` S4.4, S6.1, S7.1, S7.4, S8.2, S12.3, S14 (75, 88, 91, 97).

## Contraintes
- La goutte n'est **jamais** entre les mains de quelqu'un : hors onglets créatifs et hors JEI, refusée par le Hub, les racks, la main,
  l'Importeur et le Terminal distant ; tombée au sol, elle disparaît ; dans un inventaire de joueur, elle s'efface.
- Cuve : 4 fluides, 4 seaux par pile du palier (128 seaux au départ).
- L'écran mural ne passe pas par MCEF : il est dessiné dans le monde, et son contenu n'est envoyé qu'aux joueurs à moins de 32 blocs,
  une fois par seconde au plus, seulement s'il a changé.
- Historique : 300 lignes par Entrepôt, statistiques : 7 jours. Rien de plus sur le disque.
- Le siège d'un Porteur est une entité sans collision, jamais enregistrée ; le Porteur, lui, n'en devient pas une.
- Contrats : les règles de `ContractService.deliverable` ne changent pas ; livrer prend dans le Terminal de dépôt, pas dans les racks.
- Clés `en_us` et `fr_fr`, image d'abord.

## Points de relecture
1. Garage cassé pendant qu'un Porteur transporte du fluide : le fluide retourne aux Cuves, ou se perd s'il n'y a plus de place, mais
   aucune goutte ne tombe au sol.
2. Une carte intelligente ne doit jamais choisir une goutte comme ingrédient d'une recette d'objets.
3. Porteur dont le rail est cassé sous un joueur assis : le joueur reste assis, et Maj le descend à côté, jamais dans un bloc.
4. Contrat terminé ou renouvelé pendant qu'un Porteur apporte les objets : ils restent au Terminal de dépôt, à leur nom.
5. Deux écrans muraux collés de tailles différentes : ils ne se mélangent pas.

## Interfaces
- `rack.DropItem` : `static ItemKey key(FluidStack)`, `static FluidStack fluid(ItemKey, long mb)`, `static boolean is(ItemKey)`.
- `rack.TankBlockEntity extends ShelfBlockEntity` : `Shelf<ItemKey>` de 4 cases, `SHOWN` = 4, capacité `tier.stacks() * 4000` par case.
- `panel.History` : `record Line(long at, UUID player, String name, Act act, ItemKey key, long count)` ;
  `enum Act { TAKE, PUT, CRAFT }` ; anneau de 300.
- `panel.Flow` (pur) : `void add(K key, long delta, long day)` ; `long in(K)`, `long out(K)` sur 7 jours ;
  `OptionalLong daysLeft(K, long stock)` : vide si le stock ne baisse pas.
- `panel.ScreenBlockEntity` : maître en bas à gauche, `size()` jusqu'à 5 × 3, `mode` STOCK, ORDERS ou PLAN.
- `porter.SeatEntity` : suit `Porter.id` ; `WarehouseService.ridden(UUID)` : le mât ne monte pas, ses missions passent aux autres.

## Tâches

### 1. Cuve
- [x] JUnit `TankStorageTest` : 4 fluides, capacité exacte, 5e refusé. GameTests : seau versé et repris ; Importeur et Exporteur collés à un
  réservoir ; Garage cassé avec du fluide ; goutte refusée partout où la contrainte le dit.
- [x] `DropItem`, `TankBlock`, `TankBlockEntity`, façade avec la couleur du fluide et son niveau, citerne dessinée sur le Porteur.
- [x] Coupleur : un ingrédient fluide d'une recette vient d'une Cuve quand la machine a un réservoir standard.

### 2. Historique et statistiques
- [x] JUnit `FlowTest` : 7 jours glissants, un jour vide, `daysLeft`.
- [x] Onglet « Historique » du Panneau : qui, quoi, combien, quand ; en haut, ce qui va manquer et ce qui monte.

### 3. Écran mural
- [x] GameTests : 5 × 3 posé bloc par bloc donne un seul écran ; un bloc retiré le coupe en deux ; un étranger ne le règle pas.
- [x] Dessin des trois vues, réglage d'un clic.

### 4. Monter sur un Porteur
- [x] GameTests : assis, il visite sans lever le mât ; Maj descend sur une case libre ; le siège disparaît une fois descendu (chunk quitté : non essayé).
- [x] `SeatEntity`, clic droit sur un Porteur, promenade d'un bout à l'autre des rails.

### 5. Contrats, Étal, ordinateurs, Chroniques
- [x] GameTests : Contrat livré par un Porteur, compte exact ; Contrat clos en route ; Exporteur collé à un Étal remplit son stockage.
- [x] Bouton « Livrer depuis l'Entrepôt » sur la page des Contrats.
- [x] OC2R, sur le Panneau : `getStock()`, `find(item)`, `craft(item, count)`, `getPorters()`, `getOrders()` ; mêmes droits que le propriétaire.
- [x] Un chapitre « L'Entrepôt » : dix quêtes, du premier rack à la première fabrication sans carte.

### 6. Preuves
- [x] Arrêt brutal avec du fluide en voyage : 6 coupures (`arret-eau`), eau à bord à chaque fois, compte exact ; 4 coupures ordinaires exactes.
  Mesures de S13.3 avec un écran mural : écrites dans le cahier.
- [x] Modèles, recettes, wiki, **vidéo finale de l'étape 7**, ménage, note du réveil.
