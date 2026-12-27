# M24 — L'Entrepôt se range seul : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** un Entrepôt qui se remplit, se trie et se vide sans joueur : Casier, Rack compacteur, tri par familles, Importeur,
Exporteur, Vigie, façades de câble, mode construction.

**Architecture :** celle de M22 et M23. Nouveau : une **étagère** (`rack.Shelf`), règle pure commune au rack, au Casier et au
compacteur, que le service manipule sans savoir laquelle c'est. Le tri est une règle pure (`sort`) qui propose **un**
déplacement ; le service en fait une tournée ordinaire, la moins prioritaire de toutes.

**Spec :** `CAHIER_ENTREPOT.md` S4.3 à S4.5, S5.2, S7.4, S10, S12.2, S14 (critères 90, 93, 94).

## Contraintes
- Rien ne se téléporte, rien ne se perd : tout mouvement passe par le journal (`ledger.begin`, puis `apply`).
- Le journal compte en objets de la clé demandée. Le compacteur convertit chez lui ; il n'écrit jamais une autre clé.
- Ordre des missions : demandes, dépôts et Importeurs, Exporteurs, puis tri.
- Le tri ne prend une case ni réservée ni promise, et une case au plus une fois par jour de jeu (24 000 ticks).
- Règles pures sans type Minecraft, en JUnit. Aucun accès à un chunk non chargé. Clés `en_us` et `fr_fr`.

## Points de relecture
1. Compacteur : 9 pépites promises puis le lingot demandé. Les deux formes partagent un seul compte, jamais promis deux fois.
2. Recette qui ne se défait pas (4 sables en grès) : jamais compactée.
3. Tri avec tous les racks pleins : aucun déplacement, aucun robot qui tourne sans fin.
4. Inventaire collé à l'Importeur ou à l'Exporteur retiré, plein, ou d'un autre Domaine : rien ne sort, l'écran le dit.
5. Importeur et Exporteur sur le même coffre avec le même filtre : pas de boucle sans fin.

## Interfaces
- `rack.Shelf<K>` : `accepts(K)`, `count(K)`, `insert(K, n)`, `extract(K, n)`, `forceInsert(K, n)`, `copy()`, `isEmpty()`,
  `contents()` (forme → quantité disponible). `RackStorage`, `LockerStorage(cases)`, `CompactStorage` l'implémentent.
- `rack.ShelfBlockEntity` : base commune ; `shelf()`, `free(clé, promis)`, `family()`, `locked(case)`.
- `rack.Compacting` : chaîne d'un objet (`pépite 1, lingot 9, bloc 81`), lue dans les recettes 3 × 3 et 2 × 2 qui se défont.
- `sort.Family` et `sort.Families.of(objet)` ; `sort.Aisles` : couloirs d'un plan de rails ; `sort.Sorter.next(...)` :
  `Move(de, vers, clé, n)` ou rien.
- `port.ImporterBlock`, `port.ExporterBlock`, `port.PortBlockEntity` : tampon de 9 cases, filtre de 9, seuil, marche.
- `vigie.StockSource` reçoit une source « Entrepôt » ; la Vigie devient un `DataNode`.
- `net.CableBlock` prend un `CableBlockEntity` seulement quand il porte une façade.

## Tâches

### 1. Étagères
- [x] JUnit : Casier (27 objets, 54 au palier suivant, refuse ce qui s'empile), compacteur (81 pépites = 9 lingots = 1 bloc,
  prise d'un lingot dans un bloc, reste exact), au hasard : somme en pépites constante.
- [x] `Shelf`, `LockerStorage`, `CompactStorage` ; le service et le Panneau passent de `RackStorage` à `Shelf`.
- [x] Blocs, façades, kits communs, recettes. GameTest : lingots déposés, blocs demandés, compte exact.

### 2. Case réservée
- [x] Maj + clic droit, main vide, sur une case : cadenas. JUnit : une case verrouillée vide n'accepte que son objet.

### 3. Tri par familles
- [x] JUnit : familles, couloirs d'un plan en T, 200 cases mélangées finissent par famille et le tri s'arrête (critère 93).
- [x] Le service lance le tri quand rien d'autre n'attend, et seulement si le tick moyen est sous 40 ms.
- [x] Panneau : couleur de famille sur le plan, choix à la main, bouton « Trier ».

### 4. Importeur et Exporteur
- [x] GameTests : coffre vidé puis rangé ; coffre rempli jusqu'au seuil ; signal de redstone ; voisin d'un autre Domaine refusé.
- [x] Blocs, écran (filtre, seuil, marche), Étal, Terminaux et trop-plein.

### 5. Vigie
- [x] La Vigie existe sans AE2 et lit l'Entrepôt. GameTests repris (critères 90 et 94), recette, wiki.

### 6. Façades et mode construction
- [x] Façade : clic droit d'un bloc plein sur un câble ; rendu du bloc copié, rendu à la casse.
- [x] Mode construction : touche, colonnes desservies, blocs sans données en rouge, sans rail en orange.

### 7. Fin de lot
- [x] Arrêt brutal, copie du pack, budget de tick, wiki, **vidéo finale de l'étape 3**, ménage.
