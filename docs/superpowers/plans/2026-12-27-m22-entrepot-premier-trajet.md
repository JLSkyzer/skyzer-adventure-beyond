# M22 — L'Entrepôt, premier trajet : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** un robot va chercher un objet dans un rack et l'apporte au Hub ; il range aussi ce qu'on y dépose.

**Architecture :** le serveur calcule, le client dessine (approche B du cahier). Le contenu des racks et du Hub vit dans leur
bloc ; tout ce qui bouge (soute, tournées, réservations) vit dans une seule `SavedData`. Un journal d'opérations numérotées,
tenu des deux côtés, réconcilie les deux après un arrêt brutal. Le robot suit des images clés (`Motion`) envoyées au client.

**Spec :** `CAHIER_ENTREPOT.md` S3 à S7.2, S11, S13, S14 (75 à 80, 86, 88, 91, 92).

## Contraintes
- Paquet `fr.eriniumgroup.skyzer.warehouse`, client dans `client.warehouse`. Règles pures sans type Minecraft, en JUnit.
- Rien ne se téléporte. Aucune capability d'objets sur les racks : un entonnoir ne vide pas un rack.
- Quantités en `long`. Aucun accès à un chunk non chargé. Une seule écriture : le fil du serveur.
- Un rail dessert les 4 côtés où il n'y a pas de rail (donc gauche, droite, et en face au bout), niveaux 0 à 15, si la
  colonne au-dessus du rail est libre. Un câble passe sous un rail. Les rails ne portent pas les données.
- Vitesses : 3 blocs/s ; pivot 0,6 s à l'arrêt ; mât 2 blocs/s ; bras 0,5 s. Sans courant : 4 fois plus lent.
- M22 fait rouler **un robot par Entrepôt**. Un second Garage est accepté et le dit ; la circulation est M23.
- Aucun lancement de Minecraft tant que Killian joue : compilation et JUnit seulement.

## Points de relecture
1. Arrêt brutal entre la sauvegarde d'un chunk et celle de la `SavedData`, dans un sens et dans l'autre : compte exact.
2. Rack cassé pendant qu'un robot vient y prendre : la tournée s'adapte, rien n'est créé.
3. Hub plein ou racks pleins : le robot garde sa charge et l'écran le dit.
4. Rail cassé sous le robot ou devant lui, chunk déchargé : il s'arrête, puis repart.
5. Deux joueurs demandent le même stock : le second est refusé avec ce qui reste vraiment.

## Interfaces
- `journal.OpId(long session, long seq)`, `journal.Op<K>(OpId id, UUID store, K key, long delta)` ; `delta > 0` : entre dans le bloc.
- `journal.StoreLog<K>` : opérations appliquées, gardées par le bloc.
- `journal.Ledger<K>` : `begin(store, key, delta)`, `missing(store, log)`, `orphans(log)`, `persisted(store, ids)`,
  `mayForget(OpId)`, `written()`.
- `rack.RackTier` (11 paliers), `ItemKey(Item, tag)`, `rack.RackStorage` : `insert`, `extract`, `room`, `count`.
- `porter.Pose(x, y, z, yaw, mast, armYaw, arm)`, `porter.Motion(start, frames)`, `porter.MotionPlanner`, `rail.RailMap`.
- `trip.Trip(id, kind, player, stops)`, `trip.Stop(store, key, count, take)`, `trip.TripPlanner`.
- `WarehouseData` (`SavedData` « warehouse »), `WarehouseService` (tick), `net.WarehouseNet` (blocs reliés, rails, stock).
- `net.WarehouseBlockEntity` : `storeId()`, `apply(Op)`, `available(key)` ; parent de rack, Hub, Garage.

## Tâches

### 1. Journal contre l'arrêt brutal
- [ ] `JournalCrashTest` : 3 blocs, un robot, opérations au hasard, sauvegardes indépendantes, coupure n'importe où, reprise ; total
  par objet toujours égal. 5 000 parties. Un essai témoin sans journal doit, lui, échouer.
- [ ] `Ledger`, `StoreLog`.

### 2. Racks
- [ ] `RackTier`, `RackStorage` (JUnit : 4 types, 5e refusé, capacité exacte, objets non empilables comptés en piles).
- [ ] Bloc, entité, objet : contenu gardé à la casse, infobulle, pas d'emboîtement. Main sur la façade.

### 3. Rails, câbles, réseau
- [ ] `RailMap` : plus court chemin (le moins de virages à longueur égale), desserte par colonne. JUnit.
- [ ] Rail (câble dessous possible), câble, `WarehouseNet` recalculé seulement après un changement.

### 4. Le robot
- [ ] `MotionPlanner` : accélère, freine, s'arrête avant de pivoter, replie le mât avant de rouler. JUnit sur la continuité.
- [ ] `TripPlanner`, réservations, `WarehouseService`, Garage, énergie.

### 5. Hub
- [ ] 27 cases de dépôt, 27 de retrait au nom du demandeur pendant 5 minutes, page de stock, recherche, demande, état.

### 6. Rendu
- [ ] Modèle du robot, mât, bras, objet porté, façades des racks, blocs, recettes, langues.

### 7. Essais
- [ ] GameTests : 75, 76, 78, 79, 80, 86, 88, 91, 92. Arrêt brutal réel du serveur d'essai. Pack complet.

### 8. Fin de lot
- [ ] Film en jeu, relecture des images, page de wiki, `docs/ARCHITECTURE.md`, `tasks/todo.md`, ménage.
