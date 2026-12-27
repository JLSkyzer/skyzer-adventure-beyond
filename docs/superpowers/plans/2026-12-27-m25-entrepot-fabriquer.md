# M25 — L'Entrepôt fabrique : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** demander un objet et le voir fabriqué : Station de craft, Terminal de dépôt, Coupleur collé à une machine, cartes de
recette exactes, commandes partagées entre machines, suivi et alertes.

**Architecture :** deux **postes de travail** (`craft.WorkBlockEntity`) : la Station assemble une grille 3 × 3, le Coupleur sert
une machine. Une **commande** (`craft.Order`) vit dans `warehouse.dat`, à côté des robots. Le service donne à chaque poste libre un
lot de tours ; des tournées ordinaires apportent les ingrédients et remportent ce qui sort.

**Spec :** `CAHIER_ENTREPOT.md` S7.3, S8.1 à S8.3, S8.5, S14 (critères 82, 83, 84, 86).

## Contraintes
- Tout objet passe par un robot et par le journal (`ledger.begin`, puis `apply`). Un poste qui transforme le fait dans son bloc,
  donc dans un seul chunk. Une livraison annulée après coupure devient une dette (`WarehouseBlockEntity.owe`).
- **L'avancement ne se compte qu'à un endroit** : quand un robot prend le résultat au poste, dans le fichier du registre. Le reste
  à faire se recalcule : `tours − faits − tenus par les postes − en route`. Aucun compteur en double à réconcilier.
- La page n'envoie que « telle carte, telle quantité ». Le serveur relit la recette et le stock. Aucune case d'écran ne contient
  une vraie pile.
- On ne compte que ce qui sort vraiment de la machine. Une carte fausse ne crée rien.
- Règles pures sans type Minecraft, en JUnit. Aucun accès à un chunk non chargé. Clés `en_us` et `fr_fr`. JEI jamais requis
  côté serveur.

## Points de relecture
1. Recette qui rend un objet (seau de lait) : le seau vide sort avec le résultat et retourne au stock.
2. Coupure pendant un assemblage : ingrédients déjà consommés, livraison annulée. Total exact, commande qui se termine.
3. Machine cassée ou remplacée pendant un lot : ce qui est dans le Coupleur revient en stock, la commande cherche un autre poste.
4. Deux commandes sur le même stock insuffisant : la première passe, l'autre dit ce qui manque et attend (critère 86).
5. Combustible qui est aussi un ingrédient (charbon) : il va dans la case d'entrée, jamais dans celle du feu.

## Interfaces
- `craft.Card<K>` (pur) : `machine` (identifiant du bloc, vide pour la grille), `inputs` (case → objet, n), `outputs`
  (objet, n ; le premier est le résultat voulu), `flagged` (« à vérifier »). `needs()` : objet → n par tour.
- `craft.Lots` (pur) : `share(reste, postesLibres, placeEnTours)` ; `possible(stock, needs)` : tours faisables ;
  `missing(stock, needs, tours)`.
- `craft.Order` : `id, player, card, runs, made, priority, paused, cause` ; `save()/load()`.
- `craft.WorkBlockEntity extends WarehouseBlockEntity` : `ticket()` (commande, carte, tours restants), `assign(ticket)`,
  `suits(card)`, `held(order)` : tours tenus, `work(net)` à chaque battement, `cause()`.
- `craft.CraftStationBlockEntity`, `craft.CouplerBlockEntity`, `craft.OutputBlockEntity` (Terminal de dépôt, 27 cases).
- `craft.SlotProbe` : `probe(inventaire par face, échantillons)` → `List<Slot(face, index, Role)>`, `Role` = `INPUT`, `OUTPUT`,
  `FUEL`, `RESERVED`, `UNKNOWN`. Corrections du joueur gardées par le Coupleur.
- `craft.AutomationBlockEntity` : cartes vierges, 36 cartes écrites. Item `recipe_card`, vierge sans données.
- `trip.Trip.Kind` : `SUPPLY` et `HARVEST` ; `Trip.order` (facultatif).
- `WarehouseService` : `order(player, net, card, runs)`, `orders(net)`, `cancel`, `pause`, `priority`.
- Ordre des missions : dettes, demandes au Hub, récolte, ingrédients, dépôts, Exporteurs, tri.

## Tâches

### 1. Règles
- [x] JUnit `LotsTest` : 64 tours sur 4 fours → 16 chacun ; stock pour 10 tours sur 64 → 10 lancés, manque annoncé ; reste jamais
  négatif ; au hasard, somme des lots = tours demandés.
- [x] `Card`, `Lots`, `Order`, aller-retour d'enregistrement.

### 2. Terminal de dépôt
- [x] Bloc, menu de 27 cases en sortie seule, écran sur le modèle du Hub. GameTest : dépôt refusé à la main et par tuyau, plein →
  le reste va dans les racks et l'écran le dit.

### 3. Station de craft
- [x] GameTests : 64 planches → 16 établis comptés au Terminal ; gâteau : 3 seaux vides reviennent ; recette supprimée → la
  commande se bloque avec sa cause, ingrédients rendus.
- [x] Bloc et modèle, assemblage visible (les objets posés sur la table, un geste, le résultat), son.

### 4. Commandes
- [x] GameTests : deux commandes sur un stock insuffisant ; pause, priorité, annulation (rien de perdu) ; Station cassée en route.
- [x] Service : lots, tournées, alertes « prêt » et « bloqué », réglage pour couper le message.

### 5. Coupleur
- [x] GameTests : four vanilla reconnu sans réglage (entrée, feu, sortie) ; 4 fours se partagent 64 minerais ; carte fausse :
  rien de créé, carte « à vérifier », ingrédients rendus ; charbon ingrédient et combustible.
- [x] Bloc, détection, correction à la main, combustible choisi. Causes : refusé, sortie pleine, rien ne sort, machine absente.

### 6. Station d'automatisation et cartes
- [x] Clic avec une carte : elle entre ; bouton pour la reprendre. Écriture : objets choisis dans la page ou **bouton + de JEI**
  (`IUniversalRecipeTransferHandler`), qui remplit entrées, sorties et machine.
- [x] Refus d'un paquet forgé : carte vide, quantité nulle ou énorme, objet inconnu, station d'un autre joueur.

### 7. Écrans
- [x] Station : stock à gauche, grille au milieu, résultat à droite. Panneau : objets fabricables même à zéro, fenêtre de commande
  (quantité, ingrédients pris et manquants, postes, durée), onglet « En cours ».
- [x] Essai du critère 82 : Maj + clic, touches 1 à 9, lâcher, double clic, paquets forgés.

### 8. Fin de lot
- [x] Arrêt brutal avec Station et Coupleur au travail, tous les cycles exacts.
- [x] Copie du pack : haut fourneau, broyeur de Mekanism, concasseur d'Immersive Engineering (critère 83).
- [x] Wiki, **vidéo finale de l'étape 4**, ménage, note du réveil.
