# M23 — L'Entrepôt entier : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** une allée entière qui travaille : plusieurs robots, plusieurs étages, tous les paliers de racks, un Panneau pour tout voir.

**Architecture :** celle de M22 (le serveur calcule, le client dessine). Nouveau : une règle pure de circulation, `traffic`, dit
quelles cases un robot peut prendre ; le service ne lance un mouvement que sur des cases accordées. Le Panneau est une page
qui lit le réseau et n'y change que des réglages.

**Spec :** `CAHIER_ENTREPOT.md` S4.2, S5.1, S6.3, S6.5, S7.1, S13, S14 (critères de M23).

## Contraintes
- Rien ne se téléporte, rien ne se perd : le journal de M22 reste seul maître des quantités.
- **Un robot n'est jamais figé.** Tout blocage finit, au pire après 10 s d'immobilité générale.
- Deux robots ne sont jamais dans la même case, sauf le dernier recours écrit plus bas, compté et journalisé.
- Règles pures sans type Minecraft, en JUnit. Aucun accès à un chunk non chargé. Une seule écriture : le fil du serveur.
- Clés `en_us` et `fr_fr`. Peu de texte : une image, un nombre, un geste.

## Circulation
La première règle écrite (cases d'attente, puis dernier recours) laissait des blocages dans `TrafficTest`. Remplacée par
l'**algorithme du banquier** :
- Un robot ne roule que si **tout son chemin** est libre, et il le tient jusqu'à l'arrivée.
- Il ne part que si, une fois arrivé, **tous les robots peuvent encore rentrer chez eux, l'un après l'autre**. Il y en a donc
  toujours un qui peut bouger.
- Celui qui attend depuis 2 s reçoit la **priorité** : ceux qui le gênent se rangent, au pire dans leur Garage.
- Un passage en force reste écrit, compté et journalisé (`forced()`) ; les essais exigent zéro.
- Sens unique : le lien n'existe que dans un sens. Feu : au rouge, la case ne s'accorde pas.

## Points de relecture
1. Deux robots se croisent sur une voie unique, l'un chargé : les deux finissent, sans jamais partager une case.
2. Un Garage retiré, un rail cassé ou un chunk déchargé pendant qu'un robot tient des cases : elles sont rendues.
3. Deux robots pour une même demande, un même rack, une même place : aucun objet compté deux fois.
4. Entrepôt de 512 racks et 8 robots : le tick reste sous le budget de S13.
5. Amélioration d'un rack plein : même contenu, mêmes réservations ; arrêt brutal pendant l'amélioration.

## Interfaces
- `traffic.Traffic` : `put`, `drop`, `hold`, `ask(rails, robot, arrivée, now)` (le chemin accordé, ou vide), `untangle`, `forced`.
- `rail.RailMap` : une forme par case (`Shape` : pente, monte-charge, sens unique, feu, porte), liens orientés, `roundTrip`.
- `rail.RailPiece` : ce que chaque bloc de rail dit de sa forme.
- `porter.MotionPlanner(pose, route, bras)` : pentes et monte-charge dans `roll` ; `Motion.Frame.rise` pour la hauteur.
- `rack.RackKitItem`, `RackBlock.upgrade` : un kit par palier, contenu gardé.
- `garage.Duty(livrer, ranger, zone)` et `garage.GarageUpgradeItem`, portés par le Garage. Un réglage que personne ne remplit
  est ignoré : une demande n'attend jamais pour toujours.
- `panel.PanelBlock`, `PanelHandlers` (page `warehouse_panel`), `FloorPlan`, `StockFeed` (partagé avec le Hub), `S2CGlow`.

## Tâches

### 1. Circulation
- [x] `TrafficTest` : 2 à 8 robots au hasard sur 5 plans (ligne, L, T, croix, deux allées), 20 000 pas : jamais deux robots
  dans une case, aucun robot figé, dernier recours jamais utilisé.
- [x] `Traffic`, puis le service : plusieurs Garages, demande donnée au robot libre le plus proche.
- [x] GameTests : deux robots se croisent sur une voie unique ; Garage retiré en route ; même demande, un seul preneur.

### 2. Paliers
- [x] 10 paliers de plus, kits, amélioration sur place ; modèles, textures, recettes. JUnit : contenu identique.

### 3. Étages
- [x] Pentes, monte-charge, porte automatique, sens unique, feu. JUnit sur les chemins, GameTest sur un aller et retour d'étage.

### 4. Zones et améliorations
- [x] Zones par Garage, améliorations de vitesse et de bras.

### 5. Panneau
- [x] Stock et « où est-ce ? », plan en direct, robots et problèmes. Page MCEF, vue dans le navigateur puis en jeu.

### 6. Fin de lot
- [ ] Arrêt brutal à plusieurs robots, copie du pack, budget de tick, wiki, **vidéo finale de l'étape 2**, ménage.
