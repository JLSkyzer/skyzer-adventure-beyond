# Cahier des charges — L'Entrepôt

> Écrit et **validé par Killian le 2026-12-27**. Jalons M22 à M28 (S15).
> `[décidé]` : demandé ou choisi par Killian. `[proposé]` : choix de l'agent, appliqué sauf avis contraire.
> Tous les chiffres sont des **exemples réglables**, aucun n'est mesuré.
> Maquette 3D du robot et page de tri : `docs/apercus/entrepot/index.html`.

---

## S1. Objectif

Un stockage de fin de partie où **tout se voit et tout se déplace**. AE2 est sorti du pack parce qu'il range trop
de choses dans trop peu de place. Ici, la place compte : un grand stock demande un grand bâtiment, et chaque objet
est porté par un robot, sur un rail, jusqu'à l'endroit où on l'attend.

**Réussi si** un joueur s'arrête pour regarder ses robots travailler.
**Raté si** l'on finit par obtenir un coffre infini dans un coin, ou une usine si lente que personne ne s'en sert.

### Les cinq règles

1. **Dans l'Entrepôt, rien ne se téléporte.** Un objet passe d'un bloc à l'autre par un robot, physiquement. Seule
   exception : l'échange avec un Terminal distant, payé très cher en énergie (S9.3). `[décidé]`
2. **Deux réseaux.** Les **rails** portent les objets, les **câbles** portent les données. `[décidé]`
3. **Tout bloc a besoin d'un rail à portée**, et le robot vient physiquement à lui. C'est vrai pour chaque bloc de ce
   cahier, sauf les rails et les câbles. `[décidé]` Une exception `[proposé]` : le Terminal distant, posé loin de
   l'Entrepôt (S9.3).
4. **Les blocs collés se passent les données** : une rangée de racks se câble par un seul bout. `[décidé]`
5. **L'écran montre, il ne donne pas.** Aucun objet ne sort d'un écran vers l'inventaire. `[décidé]`

### Lore [proposé]
Avant la Rupture, les Skyzer rangeaient leurs réserves dans des Entrepôts tenus par des **Porteurs**. Les Messagers
volent, les Porteurs roulent. C'est une technologie de l'**Ordre de l'Engrenage**.

---

## S2. État des lieux (relevé le 2026-12-27)

### S2.1 Ce que le mod a déjà et qui resservira
| Besoin | Existant |
|---|---|
| Lecture d'un stock par la Vigie | interface `vigie.StockSource`, indépendante d'AE2 : une nouvelle source suffit |
| Trajets calculés par le serveur, dessinés par le client | Messagers (`messenger.flight`, `ClientFlights`) |
| Chunks gardés chargés | amélioration Ancrage de la Balise (`DomainLoader`), 0 à 16 chunks |
| Droits d'accès | Équipages, Domaines, `ProtectedBlock` |
| Écrans en page web avec de vraies cases | `HybridWebScreen` |
| Lien avec JEI | `SkyzerJeiPlugin` |

La Vigie n'existe aujourd'hui que si AE2 est chargé (`VigieSetup.available()`) : cette condition saute.

### S2.2 Ce que JEI permet
Lu dans le jar du pack (15.75.0.244) : `createRecipeLayoutDrawable` dessine la fiche d'une recette, avec la
disposition de sa machine ; chaque case dit son rôle (entrée, sortie, catalyseur) et son contenu ;
`createRecipeCatalystLookup` donne les blocs associés à une recette. On peut donc **montrer la fiche de la machine
sans la recopier à la main**. JEI n'existe que chez le joueur : le serveur ne doit pas en dépendre.

### S2.3 Les recettes du pack
Fichiers de recettes livrés dans les jars : **35 856**, de **345 types**. Tous ne sont pas chargés en jeu (conditions,
scripts KubeJS).

| Famille | Fichiers | Part |
|---|---|---|
| Minecraft (établi, four, tailleur, forge…) | 24 957 | 70 % |
| Mekanism | 4 122 | 11 % |
| Create | 1 273 | 4 % |
| Immersive Engineering | 583 | 2 % |
| Les autres | 4 921 | 14 % |

Une recette de Create donne ses ingrédients par la méthode standard. **Celles de Mekanism, non** : il faut lire leur
API. Chaque famille importante a donc besoin d'un petit lecteur, et l'objectif « toutes les machines de tous les
mods, automatiquement » n'est pas tenable pour le mode intelligent (S8.3). Pour le mode exact, si.

### S2.4 Les autres stockages du pack
- **QIO de Mekanism** : un seul disque « supermassif » contient **16 milliards d'objets et 8 192 types** (lu dans
  le jar), avec accès sans fil. C'est la triche qu'AE2 représentait, en pire. **Retiré** `[décidé]` : ses recettes
  partent par KubeJS (`tools/pack/kubejs/sans_qio.js`), le reste de Mekanism ne change pas.
- **Sophisticated Storage** : contrôleur et améliorations de pile jusqu'au palier « oméga ». Capacité non relevée.
- **PackagedAuto** : servait surtout avec AE2, son utilité sans lui est à vérifier.

---

## S3. Vue d'ensemble

```
        étage 2   ══════════════╗  rail en pente
                                ║
  ┌────┬────┬────┬────┬────┐    ║      ┌──────────┐
  │rack│rack│rack│rack│rack│    ║      │ machine  │
  ├────┼────┼────┼────┼────┤    ║      ├──────────┤
  │rack│rack│rack│rack│rack│    ║      │ Coupleur │
  └────┴────┴────┴────┴────┘    ║      └──────────┘
  ═══╦═════════ rail ═══════════╬═══════════╦══════════
     ║        [Porteur]→        ║           ║
  ┌──╨───┐                   ┌──╨───┐   ┌───╨─────┐
  │Garage│                   │ Hub  │   │ Station │
  └──┬───┘                   └──┬───┘   └───┬─────┘
     └───────── câble de données┴───────────┘
```

Un **Entrepôt** est l'ensemble des blocs reliés par les données. Il n'y a pas de bloc central à poser. Chaque bloc
affiche deux voyants : **données** (relié) et **rail** (desservi). Un bloc à qui il en manque un dit lequel, en clair,
quand on le regarde. `[proposé]`

---

## S4. Les racks

### S4.1 Règles
- Un rack est un bloc plein à **4 cases**, un type d'objet par case (même objet, même NBT). `[décidé]`
- La façade montre l'icône et la quantité de chaque case. Au-delà de quelques blocs, seulement l'icône. `[proposé]`
- Le rack de base se fabrique avec du fer. Il s'améliore **sur place, sans le vider**, avec un kit par palier.
  `[décidé pour les paliers, proposé pour le kit]`

### S4.2 Paliers
| Palier | Piles par case | Piles par rack | Objets par rack | En coffres simples |
|---|---|---|---|---|
| Normal | 8 | 32 | 2 048 | 1 |
| Cuivre | 16 | 64 | 4 096 | 2 |
| Fer | 24 | 96 | 6 144 | 4 |
| Or | 32 | 128 | 8 192 | 5 |
| Diamant | 48 | 192 | 12 288 | 7 |
| Netherite | 64 | 256 | 16 384 | 9 |
| Émeraude | 96 | 384 | 24 576 | 14 |

Ces sept paliers sont `[décidé]`. Au-dessus, quatre paliers moddés, chacun **le double du précédent** `[décidé : ×2]`,
matériaux `[décidé]` :

| Palier | Matériau | Mod | Pourquoi | Piles par rack | Objets par rack | En coffres simples |
|---|---|---|---|---|---|---|
| **Sève** | lingot de Terrasteel | Botania | mana et plaque terrestre | 768 | 49 152 | 28 |
| **Engrenage** | alliage atomique | Mekanism | toute la chaîne d'infusion | 1 536 | 98 304 | 57 |
| **Étoiles** | lingot de Calorite | Ad Astra | il faut aller sur Vénus | 3 072 | 196 608 | 114 |
| **Fusion** | Fusionite raffinée | notre mod | il faut aller sur la lune de la Cité Figée | 6 144 | 393 216 | 228 |

Les trois Ordres, puis la Fusion : l'ordre raconte l'histoire du pack. Deux mises en garde :
- Un rack Fusion contient 228 coffres dans un bloc. C'est beaucoup, donc le kit doit coûter **au moins un bloc entier** de
  matériau par rack, et chaque kit demande le palier précédent.
- Des quatre matériaux, seul le Terrasteel se cultive avec Mystical Agriculture (relevé dans les jars le 2026-12-27).

Une allée de 16 blocs, haute de 16, bordée des deux côtés, donne 512 racks, soit 2 048 cases.

### S4.3 Cas particuliers `[proposé]`
- **Objets qui ne s'empilent pas** (armures, outils) : la limite compte en piles, donc 8 épées dans une case normale.
  Deux épées différentes prennent deux cases : voir le Casier (S4.4).
- **Objet contenant déjà un inventaire** (sac à dos, boîte de Shulker pleine) : accepté, jamais ouvert, une case par
  contenu différent.
- **Casser un rack plein** : il **garde son contenu**, comme une boîte de Shulker `[décidé]`. Pas de limite de
  transport `[décidé]`. Comme une boîte de Shulker, il ne s'empile pas et n'entre ni dans un rack ni dans une boîte de
  Shulker : sans cela on emboîterait des racks à l'infini, et la sauvegarde ne tiendrait pas. Un rack vide s'empile. Son
  infobulle montre ses quatre objets.
- **À la main, sur la façade** `[décidé]` : clic droit dépose la pile tenue, clic gauche prend une pile, à portée de
  main. Une pile réservée par un robot ne se prend pas.
- **Case réservée** `[décidé]` : une case verrouillée sur un objet le reste, même vide.
- **Dépôt** : un robot complète d'abord une case du même objet, puis une case réservée à cet objet, puis une case vide
  du couloir de sa famille (S4.5).

### S4.4 Les autres racks `[décidé]`
| Bloc | Rôle | Détails `[proposé]` |
|---|---|---|
| **Casier** | ce qui ne s'empile pas : armures, outils, livres enchantés | 27 cases d'un objet ; 54, 81… avec les paliers |
| **Rack compacteur** | un seul matériau, vu en pépites, lingots et blocs à la fois | le compte est unique ; on demande la forme voulue |
| **Cuve** | un rack à fluides, 4 fluides | 1 pile vaut 4 seaux : 128 seaux au départ ; portée par un robot qui sort une citerne |

### S4.5 Rangement automatique `[décidé]`
Les robots libres **trient les racks tout seuls**.
- Un **couloir** est une portion de rail entre deux intersections. Chaque couloir reçoit une famille : minerais, bois et
  pierre, nourriture, magie, machines, outils… Le joueur peut choisir ou renommer la famille d'un couloir.
- Ils regroupent les cases à moitié vides et rapprochent du Hub ce qui est souvent demandé.
- Ils ne touchent ni une case réservée, ni une case dont une mission a besoin. Une case n'est déplacée qu'une fois par jour
  au plus, pour ne pas les voir s'agiter sans fin. Un bouton coupe le tri.

---

## S5. Rails et câbles

### S5.1 Rails `[décidé, formes proposées]`
- Rail propre au mod, posé comme un rail de Minecraft. Il se raccorde seul : droit, angle, T, croix.
- **Pentes** pour changer d'étage. Pas de virage arrondi : le robot pivote sur place.
- L'espace au-dessus du rail doit être libre jusqu'à la hauteur visitée. Un bloc qui gêne est signalé à l'écran, et les
  racks situés derrière sont dits « hors d'atteinte ».
- Un rail sert les blocs **à sa gauche, à sa droite, et en face** quand il finit en cul-de-sac `[décidé]`.
- Un bloc est **desservi** s'il touche, d'un de ces côtés, la colonne libre au-dessus d'un rail, du niveau du rail (0) au
  niveau 15 : c'est la limite des **16 racks empilés**. `[décidé : 16]`
- **Rail à sens unique et feux** `[décidé]` : pour régler la circulation des grands Entrepôts.
- **Monte-charge** `[décidé]` : rail vertical, pour changer d'étage sans longue pente.
- **Porte automatique** `[décidé]` : elle s'ouvre devant un robot et se referme derrière lui. Un joueur n'y passe que s'il a
  le droit d'entrer.

### S5.2 Câbles de données `[décidé]`
- Câble fin, six directions, posable contre un mur ou caché derrière une **façade**, qui prend l'aspect de
  n'importe quel bloc plein `[décidé]`.
- **Tout bloc de l'Entrepôt fait câble** avec ses six voisins : racks, Hubs, stations, Coupleurs, Garages.
- Un câble **passe sous un rail** : les deux tiennent dans le même bloc, sinon aucun Entrepôt un peu grand ne pourrait
  se câbler. `[proposé]`
- Les rails ne portent pas les données, sinon les câbles ne serviraient à rien. `[proposé]`
- Deux Entrepôts dont les blocs se touchent fusionnent. Une pince coupe le passage sur une face. `[proposé]`
- Câble coupé : la partie isolée n'est plus vue par l'écran. Le robot en route finit sa livraison en cours.

---

## S6. Les Porteurs (robots)

### S6.1 Le corps
- Base d'un bloc, sur le rail. **Mât télescopique** qui monte jusqu'à **16 blocs**, doucement. `[décidé]`
- **Bras en tube** qui s'étend jusqu'à se coller au rack, prend l'objet, se replie. `[décidé]`
- Soute visible : on voit jusqu'à 3 des objets portés. `[proposé]`
- **Nom, couleur et blason** de l'Équipage sur la coque `[décidé]`.
- **Personnalité** `[décidé]` : petits sons, tête qui suit le joueur du regard, salut au passage.
- **On peut monter dessus** `[décidé]` : clic droit, on visite son Entrepôt assis. Le robot ne déploie pas son mât tant
  qu'il porte quelqu'un ; Maj pour descendre.
- Aspect `[décidé]` : le robot de la maquette en plus détaillé. Chariot sombre à filets dorés, mât gris, tête à ventouse
  orange, visage lumineux, blason.

### S6.2 Le mouvement `[décidé, durées proposées]`
| Geste | Durée de départ |
|---|---|
| Rouler | 3 blocs/s, avec accélération et freinage |
| Tourner | ralentit, **s'arrête**, pivote en 0,6 s, repart |
| Monter ou descendre le mât | 2 blocs/s |
| Étendre puis replier le bras | 0,5 s + 0,5 s |

Repère calculé : un rack à 20 blocs et 8 de haut demande environ 24 s aller et retour, avant tout virage.
Le mât est replié avant de rouler. Il peut rester levé pour deux racks de la même colonne.

### S6.3 Les missions
- Le robot loge dans un **Garage** relié aux données et au rail. Pas de Garage, pas de robot. `[proposé]`
- **Soute illimitée** `[décidé]` : un seul robot peut prendre toute une commande, en une tournée. Pour que ce ne soit pas
  un coffre infini caché `[proposé]` : il réserve la place d'arrivée **avant** de prendre, ne garde rien une fois sa
  mission finie, et rapporte au rack ce qu'il ne peut pas livrer.
- **Zones** `[décidé]` : un robot peut être réservé à un travail (Hub, machines, rangement) ou à des couloirs.
- **Améliorations** `[décidé]` : vitesse et bras rapide. Pas de soute, elle est déjà illimitée.
- Ordre des missions : demandes de joueurs, puis fabrications, puis rangement. `[proposé]`
- Chaque objet demandé est **réservé** : deux robots ou deux joueurs ne comptent jamais dessus deux fois.

### S6.4 Un geste à chaque bloc `[proposé]`
Le robot n'a pas toujours un objet à livrer. Il vient quand même brancher son bras :

| Bloc | Geste |
|---|---|
| Rack, Hub, Station, Coupleur, Terminal de dépôt, Importeur, Exporteur | prendre ou poser un objet |
| Station d'automatisation | lire la carte avant de lancer une fabrication |
| Terminal d'enregistrement | graver la puce |
| Panneau, Vigie | passage de relevé de temps en temps, quand il est libre ; l'affichage ne l'attend pas |

### S6.5 La circulation `[proposé]`
C'est la partie la plus délicate avec les recettes. Règles simples et vérifiables :
- **Un seul robot par tronçon** entre deux intersections ; il réserve le suivant avant de quitter le sien.
- Un robot sans mission rentre au Garage et libère la voie.
- **Face à face** sur une voie unique : le robot qui n'a pas de charge recule jusqu'à l'intersection précédente, à
  défaut celui qui a le trajet le plus court.
- Personne ne bouge depuis 10 s : l'Entrepôt annule une réservation et recalcule. Il ne reste jamais figé.
- Un joueur ou un animal sur la voie : le robot ralentit, s'arrête, émet un bip. Il ne pousse et ne blesse personne.

### S6.6 Ce qui ne se perd jamais
- Un robot n'est pas une créature : il ne se tue pas, ne se pousse pas, ne disparaît pas. `[proposé]`
- Rail cassé sous lui : il s'arrête là, garde sa charge, repart quand la voie est réparée.
- Garage cassé : robot et charge rendus au propriétaire.
- Arrêt du serveur, chunk déchargé : la mission reprend où elle en était.

### S6.7 Énergie `[décidé]`
De la **FE** apportée à un Garage, partagée par les câbles. Sans courant, les robots **ralentissent** (au quart de leur
vitesse `[proposé]`) mais ne s'arrêtent jamais. Pas d'usure ni de réparation.

---

## S7. Voir, déposer, prendre

### S7.1 Panneau de gestion `[décidé]`
Écran de tout le stock : recherche, tri, quantités. **On n'y prend ni n'y dépose rien.** On y lance des fabrications
(S8.5). Ses pages :
- **Stock**, avec « **où est-ce ?** » : clic sur un objet, son rack se met à briller `[décidé]` ;
- **Plan en direct** : l'Entrepôt vu de dessus, robots en mouvement `[décidé]` ;
- **Fabrications** en cours, avec les **favoris** à relancer d'un clic `[décidé]` ;
- **Historique** (qui a pris quoi, quand) et **statistiques** (ce qui entre, ce qui sort, ce qui va manquer) `[décidé]` ;
- **Robots et problèmes** : état de chacun, liste de ce qui bloque `[proposé]`.

**Écran mural** `[décidé]` : un grand affichage, de 1 × 1 à 5 × 3 blocs, posé au mur, qui montre au choix le stock, les
fabrications ou le plan.

### S7.2 Hub d'échange `[décidé]`
- **Déposer** : 27 cases. Un robot vient les vider et range.
- **Demander** : on choisit un objet et une quantité ; un robot l'apporte dans les cases de sortie (27).
- Chaque demande est au nom d'un joueur : lui seul la retire pendant 5 minutes, puis tous ceux qui ont le droit de
  prendre. `[proposé]`
- L'écran annonce le temps estimé. Hub plein : le robot attend, l'écran le dit.
- Plusieurs Hubs possibles, la demande arrive à celui où l'on se trouve.

### S7.3 Terminal de dépôt `[décidé]`
Reçoit ce que les robots sortent après une fabrication. 27 cases, sortie seulement. Plein : la fabrication suivante est
rangée dans les racks et l'écran le signale. `[proposé]`

### S7.4 Importeur et Exporteur `[décidé]`
Sur le modèle de Refined Storage, mais servis par un robot. On les colle à un inventaire (coffre, machine, terminal).
- **Importeur** : prend les objets de l'inventaire collé, un robot les range. Un tuyau, un entonnoir ou un tapis peut
  aussi y pousser des objets.
- **Exporteur** : un robot lui apporte les objets choisis, il les pousse dans l'inventaire collé.
- Réglages : filtre de 9 objets, « garder au moins N dans le stock », et **marche** : toujours, avec signal de
  redstone, sans signal.
- **Avec la Vigie** : « pierre > 10 000 » allume un signal, l'Exporteur envoie le surplus au Terminal d'expédition (vendu
  au Comptoir) ou dans une poubelle. C'est le **trop-plein**. Une poubelle existe déjà dans le pack (Cyclic).
- **Terminaux et Étal branchés** `[décidé]` : l'Exporteur remplit un Étal ou un Terminal d'expédition, l'Importeur vide un
  Terminal de commande.

---

## S8. Fabriquer

### S8.1 Station de craft `[décidé]`
- Table 3 × 3. On prend les objets **du stockage**, on les pose dans les cases, le résultat s'affiche. Valider lance
  une **demande**, pas un craft immédiat.
- Les robots apportent les ingrédients à la Station, elle assemble sous nos yeux, un robot porte le résultat au
  Terminal de dépôt. `[décidé]`
- **Sécurité** : les cases sont des images dans une page, jamais de vraies piles d'objets. Aucun clic, Maj + clic,
  touche ou lâcher ne peut faire passer un objet entre l'inventaire et la grille, dans les deux sens. Le serveur ne
  reçoit que « telle recette, telle quantité » et vérifie tout lui-même.

### S8.2 Le Coupleur `[décidé, nom proposé]`
C'est « le bloc dont je ne connais pas le nom ». On le colle à une machine ; un robot le remplit et le vide.

**Détection automatique**, faite par le serveur en testant sans rien déplacer :
1. il lit les cases de la machine par la capability Forge standard, depuis ses six faces ;
2. il essaie en simulation d'y mettre et d'y prendre des objets, et classe chaque case : **entrée**, **sortie**,
   **combustible**, **entrée réservée** (n'accepte que certains objets), **inconnue** ;
3. il montre le résultat ; le joueur peut corriger une case à la main, et la correction est retenue.

Limites à connaître : une machine sans inventaire standard n'est pas reconnue ; une machine aux faces réglables
(Mekanism) doit avoir ses faces ouvertes ; les gaz et l'énergie restent à amener par le joueur. Les fluides
viennent des Cuves quand la machine a un réservoir standard `[proposé]`.

### S8.3 Station d'automatisation `[décidé]`
On y met une **carte de recette vierge** et on enregistre une recette, de deux façons :

| | Carte exacte | Carte intelligente |
|---|---|---|
| On donne | la machine, les entrées, la sortie | seulement l'objet voulu |
| Le système | refait exactement ça | cherche un chemin avec les machines et le stock |
| Marche avec | **toute machine** acceptée par le Coupleur | les familles de recettes que le serveur sait lire |

- La fiche de la machine est **dessinée par JEI** avec ses cases et son résultat (S2.2). Bouton « remplir depuis JEI ».
  Machine sans fiche JEI : grille simple, entrées et sorties à la main.
- **Une carte fausse ne peut rien dupliquer** : le système met de vrais objets dans une vraie machine et ne compte
  que ce qui en sort vraiment.
- Familles lues au départ pour la carte intelligente `[proposé]` : Minecraft (établi, fours, tailleur, forge),
  Create, Mekanism, Immersive Engineering, Mystical Agriculture. Les autres passent par une carte exacte. Un mod de
  plus = un lecteur de plus. Machines d'un type : liste modifiable en fichier de données.

### S8.4 Le choix du chemin `[proposé]`
- Ordre : ce qui est déjà en stock, puis le moins d'étapes, puis les ingrédients les plus abondants.
- Un ingrédient peut être **interdit** par le joueur (ne jamais fondre mes blocs de netherite). Les boucles
  (lingot ↔ bloc) sont détectées.
- Résultat au hasard (broyage de Create, scierie) : seul le résultat garanti est compté, le reste est un bonus rangé.
- Calcul hors du fil du serveur, sur une copie du stock, avec une limite d'étapes. Trop long : « trop d'étapes ».

### S8.5 Demander et suivre `[décidé]`
- **Machines en parallèle** : quatre fours identiques se partagent la commande.
- **Dès que possible** : sans ingrédients, la demande attend et part toute seule quand ils arrivent.
- **Stock minimum** : « garde toujours 256 verres », la fabrication se lance seule. Réglé objet par objet.
- **Acheter ce qui manque** : l'ingrédient absent se commande au Comptoir par Messager, après accord sur le prix. Le compte
  débité est celui du demandeur.
- **Prévenir** : message et son quand c'est prêt, même loin. Deux curseurs dans **Options → Musique et sons** de Minecraft
  (« Entrepôt : robots » et « Entrepôt : alertes »), de 0 à 100 %, et une case pour couper le message.
- On demande depuis la Station d'automatisation, ou en cliquant sur un objet du Panneau, **même à zéro en stock**.
- Avant de valider : quantité, **arbre des sous-fabrications**, ingrédients pris, ingrédients manquants, machines
  utilisées, durée estimée.
- **En cours** : chaque étape avec son état, la machine, le robot. Pause, priorité, annulation (ce qui n'est pas
  transformé revient en stock).
- Un blocage dit sa cause : machine éteinte, sortie pleine, face fermée, voie coupée. Jamais un simple « erreur ».
- Au premier essai d'une carte exacte, un échec la marque « à vérifier » au lieu de boucler. `[proposé]`

---

## S9. À distance

### S9.1 Tablette `[décidé]`
Voir le stock et demander des fabrications, de partout, y compris d'une autre dimension. **Ni dépôt ni retrait.** Le
résultat attend au Terminal de dépôt.

### S9.2 Puces `[décidé]`
- **Terminal d'enregistrement** : posé dans l'Entrepôt, il lie une puce vierge à cet Entrepôt.
- La puce va dans la Tablette ou dans le Terminal distant, et se change : trois Entrepôts, trois puces.
- `[proposé]` La puce porte un nom et une couleur. L'Entrepôt garde la liste de ses puces et peut en **révoquer** une.
  Avoir une puce ne donne pas de droits en plus : ceux de l'Équipage s'appliquent (S11).

### S9.3 Terminal de commandement et d'échange à distance `[décidé]`
Bloc posé ailleurs, avec une puce, sans rail ni câble. Il montre le stock, lance des fabrications et **échange des objets**.
Les objets sont **téléportés, contre beaucoup d'énergie** `[décidé]`, y compris vers une autre dimension. `[proposé]` :
- Dans l'Entrepôt, un robot apporte d'abord l'objet au **Terminal d'enregistrement**, qui sert de point de départ et
  d'arrivée. Pas de bloc de plus.
- Le Terminal distant paie : 50 000 FE par pile, quatre fois plus vers une autre dimension. Pas assez d'énergie : la
  demande attend, rien ne part à moitié.

### S9.4 Entrepôt endormi
Un Entrepôt dont les chunks ne sont pas chargés ne travaille pas. À distance, on voit alors son **dernier état connu**,
avec l'heure, et les demandes attendent son réveil. Pour qu'il travaille toujours : l'**Ancrage** de la Balise de
domaine. Aucun chargement forcé en plus. `[décidé]`

---

## S10. La Vigie `[décidé]`

Elle revient, reliée à l'Entrepôt au lieu d'AE2 : conditions ET / OU, sortie redstone tout ou rien ou proportionnelle,
écran sur sa face. Son signal commande les Importeurs et les Exporteurs (S7.4). Recette à refaire sans AE2, page du
wiki à remettre.

---

## S11. Droits et protection

- Un Entrepôt appartient au joueur ou à l'Équipage du Domaine où il est. Hors Domaine : au poseur et à son Équipage. `[proposé]`
- **Propriétaire sans Équipage : liste blanche.** Il choisit les joueurs qui ont accès, les autres sont refusés. `[décidé le 27/12]`
- **Propriétaire dans un Équipage : les permissions des rangs**, réglées dans la page de l'Équipage. `[décidé le 27/12]`
- Cinq droits, donnés à un joueur de la liste ou à un rang : **voir**, **déposer**, **prendre**, **fabriquer**, **gérer** (cartes,
  puces, racks, liste). Déposer et prendre sont séparés, pour qu'une recrue puisse aider sans se servir. `[proposé]`
- Départ : Recrue voit et dépose ; Équipier dépose, prend et fabrique ; Second et Capitaine ont tout. Un joueur ajouté à la liste voit,
  dépose et prend. Les Équipages déjà créés reçoivent ces réglages. `[proposé]`
- Ces droits sont séparés de « déposer » et « retirer » de l'Équipage, qui concernent l'argent de la caisse.
- Entré dans un Équipage, le propriétaire garde sa liste, en sommeil : elle resservira s'il le quitte. `[proposé]`
- Le serveur vérifie chaque action, y compris par la Tablette et le Terminal distant, et à la main sur la façade d'un rack.
- Rails et câbles ne franchissent pas la frontière d'un Domaine étranger, même quand les blocs se touchent.
- Un tuyau étranger ne tire rien d'un Exporteur : règle existante « vol par la frontière » (E5.3).
- Entrées, sorties et fabrications écrites au journal des actions (§6.3).

---

## S12. Écrans et liens avec le mod

### S12.1 Écrans
Tous en MCEF, en français et en anglais, dans le style du mod. **Peu de texte, l'image d'abord.** Maquettes à montrer à
Killian avant le code pour : Panneau, Hub, Station de craft, Station d'automatisation, arbre de fabrication, Tablette.

### S12.2 Mode construction `[décidé]`
Rail, câble ou rack en main, une touche affiche un aperçu : colonnes desservies par chaque rail, blocs sans données en
rouge, blocs sans rail en orange, emplacements conseillés en fantôme.

### S12.3 Liens `[décidé]`
- **Contrats** : livrer un Contrat directement depuis l'Entrepôt ; un robot porte les objets au Terminal de dépôt, qui les
  remet.
- **Chroniques** : un chapitre qui apprend l'Entrepôt pas à pas, du premier rack au premier objet « intelligent ».
- **OC2R** : lire le stock, demander une fabrication, connaître l'état des robots depuis un ordinateur.

---

## S13. Technique `[proposé]`

### S13.1 Trois approches pour les robots
| Approche | Pour | Contre |
|---|---|---|
| A. Vraies entités | simple au départ | chargées, poussées, tuées, dupliquées par d'autres mods ; coûteuses à 50 |
| **B. Calcul serveur, dessin client** | **léger, rien à tuer, déjà fait pour les Messagers** | circulation à écrire nous-mêmes |
| C. Animation seule, objets déplacés tout de suite | très léger | triche : casser le rail ne changerait rien |

**Retenue : B.** Le serveur décide de la position et du moment de chaque prise. Le client reçoit un trajet, pas une
position à chaque tick.

### S13.2 Données
- Le contenu d'un rack vit dans le bloc. Les objets **en transit** (robot, fabrication) vivent dans une `SavedData`, et
  nulle part ailleurs.
- Bloc et `SavedData` ne sont pas toujours écrits au même instant : un arrêt brutal pourrait doubler ou perdre une
  charge. Chaque prise porte un numéro, noté des deux côtés, pour reconnaître au redémarrage ce qui a déjà bougé.
  **À prouver par un essai d'arrêt brutal, avant tout le reste.**
- Quantités en `long`. Aucun accès à un chunk non chargé.
- DimThread est neutralisé par le mod (`DimThreadCompat`) : le travail se fait sur le fil du serveur.

### S13.3 Performances
- Graphe des rails et des données recalculé seulement quand un bloc change, et seulement sur la partie touchée.
- Index du stock tenu à jour à chaque mouvement, jamais recompté.
- Écrans par pages. Façades des racks et robots lointains simplifiés.
- Objectif **à mesurer** avec Spark : 20 robots et 1 000 racks sous 0,5 ms par tick en moyenne côté serveur, et moins de
  5 % d'images par seconde perdues devant une allée de 512 racks.
- Mesuré le 28/12 sur le mini PC (critère 97) : 1 002 racks, 20 Porteurs, 95 demandes. **0,365 ms par tick** en moyenne, tout le jeu
  compris (0,094 sans Entrepôt), 99 % sous 1,4 ms. Un écran mural de 5 × 3 se recalcule une fois par seconde, et seulement près d'un
  joueur : 0,15 ms pour le stock, moins de 0,01 pour les fabrications, 1,6 pour le plan, soit 0,08 ms par tick au plus. La pose des
  1 002 racks d'un coup coûte un tick de 0,33 s. Les images par seconde devant 512 racks ne sont pas mesurées.
- Le tri automatique ne travaille que si le temps de tick le permet.

### S13.4 Paquets
`warehouse` : `rack`, `rail`, `cable`, `porter`, `traffic`, `craft`, `machine`, `remote`, `web`. Règles pures (circulation,
choix du chemin, capacités) sans type Minecraft, testées en JUnit. Lecteurs de recettes dans `compat.<mod>`.

---

## S14. Critères d'acceptation

75. Rack normal : 4 types, capacité du palier exacte, 5e type refusé. Kit posé sur un rack plein : rien de perdu.
76. 16 racks empilés : le robot sert le plus haut ; le 17e est dit « hors d'atteinte ».
77. Au virage : ralentit, s'arrête, pivote, repart. Mât et bras visibles et fluides, vérifié sur vidéo.
78. Bloc sans rail, ou sans données : ne travaille pas et dit ce qui lui manque.
79. Dix racks collés, un seul câblé : les dix sont vus. Câble coupé : ils disparaissent de l'écran.
80. Hub : 1 000 objets déposés puis redemandés, compte exact, chacun passé par un robot.
81. Panneau et Tablette : aucune manipulation ne sort ou n'entre un objet.
82. Station de craft : essais de Maj + clic, touches 1 à 9, lâcher, double clic et paquets forgés : rien ne passe.
83. Coupleur : four, haut fourneau, broyeur de Mekanism, concasseur d'Immersive Engineering reconnus sans réglage.
84. Carte exacte : fonctionne sur une machine sans lecteur. Carte volontairement fausse : aucun objet créé.
85. Carte intelligente : un objet à trois étapes sur deux mods est fabriqué ; un ingrédient interdit n'est pas utilisé.
86. Deux demandes sur le même stock insuffisant : une seule passe, l'autre dit ce qui manque.
87. 10 robots, une voie unique, une heure : aucun blocage définitif.
88. Rail cassé sous un robot chargé, chunk déchargé, arrêt brutal du serveur : compte exact après reprise.
89. Trois Entrepôts, trois puces, dont un dans une autre dimension : chacun joignable. Puce révoquée : refusée.
90. Vigie : les critères du §18 (35), sans AE2 dans le pack.
91. Un étranger au Domaine ne voit, ne prend et ne commande rien.
92. Rack plein cassé puis reposé : contenu intact ; refusé dans un rack et dans une boîte de Shulker.
93. Tri automatique : 200 cases mélangées finissent par famille et par couloir, compte exact, puis les robots se calment.
94. Exporteur commandé par une Vigie : le surplus part, le stock s'arrête au seuil.
95. Terminal distant dans une autre dimension : énergie exacte débitée ; sans énergie, rien ne part et rien ne se perd.
96. Curseurs de son à 0 : silence total de l'Entrepôt, les autres sons ne changent pas.
97. Mesures de S13.3 faites et notées, quel que soit le résultat.

---

## S15. Jalons

| # | Jalon | Contenu | Ce que tu vois |
|---|---|---|---|
| M22 | Premier trajet | essai d'arrêt brutal, rack, main sur la façade, rail, câble, Garage, énergie, robot, Hub | un robot cherche un objet et te l'apporte |
| M23 | L'Entrepôt | 11 paliers, étages, monte-charge, portes, feux, plusieurs robots, zones, Panneau, plan, « où est-ce ? » | une allée entière qui travaille |
| M24 | Ranger | Casier, compacteur, tri automatique, Importeur, Exporteur, Vigie, façades, mode construction | un entrepôt qui se range seul |
| M25 | Fabriquer | Station de craft, Terminal de dépôt, Coupleur, cartes exactes, machines en parallèle, suivi, alertes | une usine pilotée par cartes |
| M26 | Intelligence | carte intelligente, lecteurs de recettes, stock minimum, dès que possible, achat au Comptoir | « je veux ça », et ça se fabrique |
| M27 | À distance | puces, Tablette, Terminal distant, téléportation | ta base au bout des doigts |
| M28 | Finitions | Cuves, écran mural, statistiques, historique, monter sur un robot, Contrats, Étal, Chroniques, OC2R | tout est relié au reste du mod |
| M29 | Confort | panier du Hub, « racks pleins », « jusqu'à N », droits (S11), machine manquante, filtres souples, gyrophare, résumé au retour (S17) | on s'en sert sans se poser de questions |
| M30 | Create | machines de Create, entrée et sortie séparées, recettes au hasard, pages de wiki par machine | tes lignes Create travaillent pour l'Entrepôt |

Chaque jalon finit par une vidéo. **M22 est court exprès** : si le robot n'est pas beau à regarder, on corrige avant de
bâtir dessus.

### Hors périmètre
Gaz de Mekanism et énergie portés par les robots ; créatures portées ; reprise d'anciens réseaux AE2 ou QIO ; et les
quatre idées refusées ci-dessous.

---

## S16. Choix de Killian (2026-12-27)

| Question | Réponse |
|---|---|
| QIO de Mekanism | retiré, le reste de Mekanism reste |
| Taille des racks | 32 à 384 piles, puis paliers moddés en ×2 |
| Rack plein cassé | garde son contenu |
| Main sur la façade | déposer et prendre une pile |
| Énergie | oui, sans courant ils ralentissent |
| Assemblage 3 × 3 | la Station, animée |
| Échange à distance | téléporté, contre beaucoup d'énergie |
| Entrepôt sans joueur | seulement avec l'Ancrage du Domaine |
| Soute des robots | illimitée |
| Tri | automatique, par couloir |
| Paliers moddés | les quatre : Terrasteel, alliage atomique, Calorite, Fusionite |
| Transport d'un rack plein | sans limite, comme une boîte de Shulker |
| Aspect du robot | celui de la maquette, plus détaillé |

**Idées prises** (32) : toutes celles de la page de tri, dont deux modifiées. Le trop-plein devient l'Importeur et
l'Exporteur (S7.4) ; les alertes ont leurs curseurs de son (S8.5).
**Idées refusées** (4) : usure des robots, bibliothèque de cartes, déclenchement d'une carte par redstone, ruine d'Entrepôt.

---

## S17. Confort `[décidé le 27/12]`

Idées de la relecture du 27/12, prises par Killian. **Refusé** : retirer des objets depuis la Tablette.

1. **Panier du Hub** : cocher plusieurs objets et leurs quantités, une seule demande, une seule tournée quand un Porteur suffit. Le
   panier s'enregistre sous un nom (« départ en mine ») et se redemande d'un clic.
2. **« Racks pleins »** : état propre à l'Importeur, jauge de remplissage au Panneau, alerte à 90 %.
3. **« Jusqu'à N »** : l'Exporteur garde N objets dans l'inventaire collé ; l'Importeur s'arrête quand l'Entrepôt en a N.
4. **Droits** : liste blanche ou rangs de l'Équipage (S11).
5. **Machine manquante** : quand aucune machine reliée ne sait faire l'objet, montrer l'image de celle qu'il faut poser.
6. **Filtres** : « ignorer l'usure » et « tout sauf », sur les deux ports.
7. **Gyrophare** du Garage : éteint quand tout va bien, orange si une tâche attend, rouge si elle est bloquée.
8. **Résumé au retour** : à la connexion, ce qui a été fabriqué, ce qui est bloqué, ce qui sera bientôt vide.
9. **Terminal de dépôt le plus proche du joueur** qui commande, et il brille à l'arrivée. `[proposé]`

---

## S18. Machines de Create et recettes au hasard `[demandé par Killian le 27/12]`

1. **Toutes les machines de Create** servies par le Coupleur : meule, roues de broyage, scie, presse, mélangeur, compactage, bassin
   chauffé, déployeur, bec verseur, vidangeur, ventilateur (lavage, hantise), assembleurs mécaniques, chaîne d'assemblage.
2. **Recettes au hasard** : l'Entrepôt recommence jusqu'à avoir le compte. L'écran annonce la chance et le nombre d'essais probable,
   jamais une promesse. Une recette sûre passe toujours avant une recette au hasard. Sans aucun succès après douze fois le nombre
   moyen d'essais, la commande s'arrête et le dit.
3. **Chaînes** `[proposé]` : un Coupleur d'entrée et un Coupleur de sortie de la même couleur encadrent plusieurs machines. Le joueur
   choisit sur l'entrée ce que fait la chaîne.
4. **Feu** `[proposé]` : sous un bassin, le brûleur est allumé et nourri avec les ingrédients ; un gâteau de blaze seulement quand la
   recette veut un feu surchauffé.
5. **Filtre** `[proposé]` : une scie ou un bassin sans filtre enchaîne toutes les recettes de l'ingrédient (quinze pour une bûche dans ce
   pack). L'Entrepôt règle ce filtre le temps de la commande, puis le vide. Un filtre posé par un joueur reste : ce qu'il refuse n'est
   pas demandé à cette machine.
6. **Wiki** : une page par machine, une image et trois étapes.

**Hors de cette étape** : un outil qui s'use dans la main du déployeur (papier de verre) n'est pas un ingrédient ; le joueur le pose.
