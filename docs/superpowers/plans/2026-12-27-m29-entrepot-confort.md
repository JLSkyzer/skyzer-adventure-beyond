# M29 — Entrepôt, étape 8 : Confort et droits

**But :** les neuf idées de `CAHIER_ENTREPOT.md` S17 et les droits de S11.
**Exécution :** par la session, à la suite de M28, sans attendre d'accord (autonomie de Killian). Code préparé dans `build/m29`,
intégré à `src` une fois M28 publié.

## Contraintes
- Le serveur décide de tout ; la page ne fait que cacher ce qui serait refusé.
- Textes en jeu par clés `en_us` et `fr_fr`. Peu de texte, l'image d'abord.
- Aucun chunk chargé pour ces fonctions. Rien de transitoire hors de `WarehouseData`.
- Les réglages ajoutés sont absents des anciennes sauvegardes : une valeur manquante garde le comportement d'avant.

## Pièges à couvrir par un essai
1. Un Équipage déjà créé, chargé après la mise à jour : ses rangs ont les droits de départ, pas zéro.
2. Une recrue pose un objet au Hub mais ne peut rien en sortir, ni par la case, ni par « Demander », ni à la main sur un rack.
3. Le propriétaire entre dans un Équipage puis le quitte : sa liste resservira telle quelle.
4. « Jusqu'à N » avec un Porteur en route : l'Entrepôt ne dépasse pas N.
5. « Tout sauf » avec un filtre vide : l'Exporteur envoie tout, l'Importeur prend tout ; aucun aller-retour sans fin entre les deux.

## Tâches

### 1. Droits
- `warehouse/WarehouseRight` : `SEE, DEPOSIT, TAKE, CRAFT, MANAGE`, chacun lié à un `CrewRight` ajouté **à la fin** de l'énumération
  (`WAREHOUSE_SEE`…), car les rangs sont enregistrés par numéro. `Crew` écrit `rightsVersion` = 1 ; une version plus ancienne reçoit
  les droits de départ de l'Entrepôt.
- `WarehouseAccess.may(joueur, bloc, droit)` remplace `may(joueur, bloc)` : aucun appel sans droit nommé.
- À qui est l'Entrepôt : l'occupant de la Parcelle, sinon le propriétaire du Domaine, sinon le poseur. Un joueur seul : liste blanche
  (`WarehouseData.guests`). Un joueur dans un Équipage, ou un Équipage : le rang. Le verrou d'un conteneur de Domaine reste au-dessus.
- « Voir » est compris dans les quatre autres.
- Page : onglet « Accès » du Panneau. Page de l'Équipage : cinq droits de plus.

| Geste | Droit |
|---|---|
| Ouvrir Hub, Panneau, Terminal de dépôt, Terminal distant, monter sur un Porteur, porte | voir |
| Case de dépôt, rack à la main | déposer |
| Case de retrait, « Demander », prendre à la main, Terminal de dépôt, livraison d'un Contrat | prendre |
| Fabriquer, annuler, mettre en pause, favoris | fabriquer |
| Cartes, postes, ports, Garage, puces, écrans, familles, zones, minimums, interdits, liste | gérer |

### 2. Panier du Hub
- `WarehouseService.ask(joueur, hub, Map<ItemKey, Long>)` : une seule tournée. `Trip.basket` garde la liste pour l'affichage.
- Paniers enregistrés par joueur (`WarehouseData.baskets`) : 8 au plus, 18 objets chacun, nom de 16 lettres.

### 3. Racks pleins
- État `FULL` de l'Importeur ; jauge des cases prises au Panneau ; alerte à 90 %, réarmée sous 85 %, à ceux qui gèrent.

### 4. « Jusqu'à N » et filtres
- `PortBlockEntity.upTo` (0 : sans limite), `anyWear`, `except`. Le compte de l'Importeur inclut racks, tampon et soutes.

### 5. Machine manquante
- `WarehousePlans.machineFor(objet)` : la première machine connue du serveur qui sait faire cet objet et qui n'est pas reliée.

### 6. Gyrophare
- État de bloc `beacon` du Garage : `off`, `waiting`, `stuck`. Textures animées et lumineuses, aucun rendu ajouté.

### 7. Résumé au retour
- `WarehouseData.away` : ce qui a été fabriqué pour un joueur absent. À la connexion : trois messages au plus (fabriqué, bloqué, bientôt vide).

### 8. Terminal le plus proche
- `Order.output` : le Terminal de dépôt le plus proche du joueur au moment de la commande ; il brille quand la commande est finie.

### Fin
GameTests par tâche, passe complète `warehouse`, film `entrepot-8`, wiki, commit et push.
