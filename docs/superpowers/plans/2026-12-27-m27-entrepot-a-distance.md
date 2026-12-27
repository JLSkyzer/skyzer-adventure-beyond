# M27 — L'Entrepôt à distance : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** voir son stock et lancer une fabrication de n'importe où, et recevoir des objets loin de l'Entrepôt contre beaucoup d'énergie.

**Architecture :** une **puce** désigne un **Terminal d'enregistrement** posé dans l'Entrepôt. La Tablette et le Terminal distant lisent
la puce, retrouvent l'Entrepôt, et rouvrent la page du Panneau sans son plan. Quand l'Entrepôt dort, ils montrent un **dernier état
connu** gardé dans `warehouse.dat`, et les demandes attendent dans la même donnée.

**Spec :** `CAHIER_ENTREPOT.md` S9, S11, S13, S14 (critères 81, 89, 91, 95).

## Contraintes
- La Tablette ne sort ni n'entre aucun objet. Son menu n'a qu'une case : celle de la puce.
- La puce ne contient que l'identifiant de l'enregistrement. Nom, couleur, lieu et révocation vivent côté serveur : une puce copiée ou
  modifiée ne donne rien de plus.
- Une puce ne donne aucun droit : `WarehouseAccess` est relu à chaque action, sur le Terminal d'enregistrement.
- Aucun chargement forcé de chunk. Un Entrepôt endormi reste endormi.
- 50 000 FE par pile dans la même dimension, 200 000 vers une autre. Toute la somme, ou rien ne part.
- Un transfert est une opération du registre (`Ledger`), notée des deux côtés : un arrêt brutal ne perd ni ne double rien, et ce qui a
  été débité correspond à ce qui est arrivé.
- Clés `en_us` et `fr_fr`, image d'abord.

## Points de relecture
1. L'Entrepôt s'endort entre la demande et le transfert : la demande attend, l'objet reste au Terminal d'enregistrement.
2. Le Terminal distant est cassé, ou plein, pendant qu'un robot apporte l'objet : il retourne dans les racks.
3. Deux Terminaux distants avec la même puce : chacun reçoit ce qu'il a demandé, jamais la part de l'autre.
4. Puce révoquée pendant que l'écran est ouvert : l'écran se ferme, l'action suivante est refusée.
5. Joueur retiré de l'Équipage : sa Tablette ne montre plus rien, pas même le dernier état connu.

## Interfaces
- `remote.Link(UUID id, UUID store, GlobalPos at, String name, int color, UUID by)`, gardé dans `WarehouseData.links`.
- `remote.ChipItem` : `static UUID id(ItemStack)` ; `static ItemStack of(Link)`. Une puce vierge n'a pas d'identifiant.
- `remote.RegistrarBlockEntity extends WarehouseBlockEntity` : `bin()` de 18 cases, desservi par les robots.
- `remote.RemoteBlockEntity extends WarehouseBlockEntity` : case de puce, `EnergyStorage` de 2 000 000 FE, `in()` et `out()` de 18 cases.
- `remote.Memory(Map<ItemKey, Long> stock, long at)` : dernier état connu, réécrit toutes les 100 ticks s'il a changé, et à la mise en
  sommeil. `WarehouseData.memories`, un par Entrepôt enregistré.
- `remote.Pending(UUID link, UUID player, ItemKey key, long count, @Nullable UUID remote)` : demande en attente du réveil ; 32 par Entrepôt.
- `remote.Teleport` (pur) : `long cost(long items, int maxStack, boolean sameDimension)` ; `long affordable(long energy, ...)`.

## Tâches

### 1. Enregistrer
- [x] GameTests : une puce vierge posée dans le Terminal est liée ; renommée, colorée ; révoquée, elle ne trouve plus rien ; un étranger ne
  peut ni lier ni révoquer.
- [x] `Link`, `ChipItem`, `RegistrarBlockEntity`, son écran (la liste des puces, un nom, une couleur, un bouton pour révoquer).

### 2. Tablette
- [ ] (essai à ajouter avec l'étape 7 ; seul l'envoi vers une autre dimension est essayé) GameTests : trois Entrepôts, trois puces, dont un dans une autre dimension (critère 89) ; aucun objet ne passe par elle (81).
- [x] `TabletItem`, son menu à une case, la page du Panneau sans le plan.

### 3. Entrepôt endormi
- [x] JUnit : `Memory` et `Pending` relus tels quels. GameTest : chunk déchargé, le dernier état est montré avec son heure, la demande
  part au réveil.

### 4. Terminal distant
- [x] JUnit `TeleportTest` : coût d'une pile, d'une pile entamée, d'objets non empilables, vers une autre dimension.
- [x] GameTests : énergie exacte débitée ; sans énergie, rien ne part (95) ; dépôt à distance rangé par un robot ; Terminal cassé en route.
- [x] `RemoteBlockEntity`, écran, transfert par le registre.

### 5. Preuves
- [x] Arrêt brutal avec des transferts en cours, entre deux dimensions.
- [x] Modèles, sons, recettes, wiki, **vidéo finale de l'étape 6**, ménage, note du réveil.
