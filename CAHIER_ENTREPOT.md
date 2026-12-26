# Cahier des charges — L'Entrepôt

> Brouillon du 2026-12-27, **à valider par Killian**. Rien n'est codé.
> `[décidé]` : demandé par Killian. `[proposé]` : choix de l'agent, appliqué sauf avis contraire.
> `[à trancher : Qn]` : question de S16. `[idée n]` : idée de S17, prise, changée ou refusée par Killian.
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

1. **Rien ne se téléporte.** Un objet passe d'un bloc à l'autre par un robot, physiquement. `[décidé]`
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
  le jar), avec accès sans fil. C'est la triche qu'AE2 représentait, en pire. Il est toujours fabricable. **Q1**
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
Ordre `[décidé]` : normal → cuivre → fer → or → diamant → netherite → émeraude. Capacités `[proposé]` :

| Palier | Piles par case | Objets par case (piles de 64) | Objets par rack |
|---|---|---|---|
| Normal | 8 | 512 | 2 048 |
| Cuivre | 16 | 1 024 | 4 096 |
| Fer | 24 | 1 536 | 6 144 |
| Or | 32 | 2 048 | 8 192 |
| Diamant | 48 | 3 072 | 12 288 |
| Netherite | 64 | 4 096 | 16 384 |
| Émeraude | 96 | 6 144 | 24 576 |

Repère : un coffre simple contient 27 piles, le rack normal 32, le rack en émeraude 384 (environ 14 coffres). Une allée
de 16 blocs, haute de 16, bordée des deux côtés, donne 512 racks, soit 2 048 cases. **Q2**

### S4.3 Cas particuliers `[proposé]`
- **Objets qui ne s'empilent pas** (armures, outils) : la limite compte en piles, donc 8 épées dans une case normale.
  Deux épées différentes prennent deux cases : voir le casier `[idée 1]`.
- **Objet contenant déjà un inventaire** (sac à dos, boîte de Shulker pleine) : accepté, jamais ouvert, une case par
  contenu différent.
- **Casser un rack plein** : refusé, avec le message « encore 3 412 objets ». Pas de rack transporté plein dans la
  poche, ce serait un stockage portable. Les explosions ne le détruisent pas. **Q3**
- **À la main** : **Q4**.
- **Rangement** : un robot complète d'abord une case du même objet, puis une case réservée à cet objet, puis la case
  vide la plus proche du Hub.

---

## S5. Rails et câbles

### S5.1 Rails `[décidé, formes proposées]`
- Rail propre au mod, posé comme un rail de Minecraft. Il se raccorde seul : droit, angle, T, croix.
- **Pentes** pour changer d'étage. Pas de virage arrondi : le robot pivote sur place.
- L'espace au-dessus du rail doit être libre jusqu'à la hauteur visitée. Un bloc qui gêne est signalé à l'écran, et les
  racks situés derrière sont dits « hors d'atteinte ».
- Un bloc est **desservi** s'il touche, sur le côté, la colonne libre au-dessus d'un rail, du niveau du rail (0) au
  niveau 15 : c'est la limite des **16 racks empilés**. `[décidé : 16]`

### S5.2 Câbles de données `[décidé]`
- Câble fin, six directions, posable contre un mur ou caché derrière une façade `[idée 2]`.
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
- Soute visible : on voit l'objet porté. `[proposé]`
- Aspect dans l'esprit Skyzer : coque sombre, filets dorés, lueur ambre de l'Engrenage. **Aperçu 3D validé par
  Killian avant intégration.**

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
- Il transporte de base **4 piles**, de types différents si besoin. Il groupe ses prises en une tournée. `[proposé]`
- Ordre des missions : demandes de joueurs, puis fabrications, puis rangement. `[proposé]`
- Chaque objet demandé est **réservé** : deux robots ou deux joueurs ne comptent jamais dessus deux fois.

### S6.4 Un geste à chaque bloc `[proposé]`
Le robot n'a pas toujours un objet à livrer. Il vient quand même brancher son bras :

| Bloc | Geste |
|---|---|
| Rack, Hub, Station, Coupleur, Terminal de dépôt, Quais | prendre ou poser un objet |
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

### S6.7 Énergie
**Q5**. Recommandation : de la **FE** apportée au Garage, partagée par les câbles, et des robots qui ralentissent sans
jamais s'arrêter quand elle manque.

---

## S7. Voir, déposer, prendre

### S7.1 Panneau de gestion `[décidé]`
Écran de tout le stock : recherche, tri, quantités. **On n'y prend ni n'y dépose rien.** On y lance des fabrications
(S8.5). `[proposé]` en plus : état des robots, liste des problèmes, plan vu de dessus avec les robots en direct
`[idée 3]`, et le bouton « où est-ce ? » qui fait briller le rack concerné `[idée 4]`.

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

### S7.4 Quais `[proposé, indispensable]`
Sans eux, rien n'entre ni ne sort sans un joueur.
- **Quai d'arrivée** : tout tuyau, entonnoir ou tapis de Create y pousse des objets, un robot les range.
- **Quai de départ** : garni en permanence d'objets choisis, qu'un tuyau vient prendre.

---

## S8. Fabriquer

### S8.1 Station de craft `[décidé]`
- Table 3 × 3. On prend les objets **du stockage**, on les pose dans les cases, le résultat s'affiche. Valider lance
  une **demande**, pas un craft immédiat.
- Les robots apportent les ingrédients à la Station, elle assemble sous nos yeux, un robot porte le résultat au
  Terminal de dépôt. **Q6** (qui assemble ?)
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
(Mekanism) doit avoir ses faces ouvertes ; les fluides, gaz et l'énergie restent à amener par le joueur.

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
Comment les objets voyagent : **Q7**. Recommandation : par les **Messagers**, depuis un **Quai d'envol** desservi par les
robots. Il garde la règle « rien ne se téléporte », même entre deux dimensions.

### S9.4 Entrepôt endormi
Un Entrepôt dont les chunks ne sont pas chargés ne travaille pas. À distance, on voit alors son **dernier état connu**,
avec l'heure, et les demandes attendent son réveil. Pour qu'il travaille toujours : l'**Ancrage** de la Balise de
domaine. Aucun chargement forcé en plus. **Q8**

---

## S10. La Vigie `[décidé]`

Elle revient, reliée à l'Entrepôt au lieu d'AE2 : conditions ET / OU, sortie redstone tout ou rien ou proportionnelle,
écran sur sa face. Recette à refaire sans AE2, page du wiki à remettre. Elle gagne `[idée 5]` : lancer une fabrication
quand un stock descend trop bas.

---

## S11. Droits et protection `[proposé]`

- Un Entrepôt appartient au joueur ou à l'Équipage du Domaine où il est. Hors Domaine : au poseur et à son Équipage.
- Quatre droits réglables par rang : **voir**, **déposer et prendre**, **fabriquer**, **gérer** (cartes, puces, racks).
- Rails et câbles ne franchissent pas la frontière d'un Domaine étranger, même quand les blocs se touchent.
- Un tuyau étranger ne tire rien d'un Quai : règle existante « vol par la frontière » (E5.3).
- Entrées, sorties et fabrications écrites au journal des actions (§6.3).

---

## S12. Écrans

Tous en MCEF, en français et en anglais, dans le style du mod. **Peu de texte, l'image d'abord.** Maquettes à montrer à
Killian avant le code pour : Panneau, Hub, Station de craft, Station d'automatisation, arbre de fabrication, Tablette.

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
92. Mesures de S13.3 faites et notées, quel que soit le résultat.

---

## S15. Jalons

| # | Jalon | Contenu | Ce que tu vois |
|---|---|---|---|
| M22 | Premier trajet | essai d'arrêt brutal, rack, rail, câble, Garage, robot, Hub | un robot cherche un objet et te l'apporte |
| M23 | L'Entrepôt | paliers, étages, plusieurs robots, circulation, Panneau, Quais, Vigie | une allée entière qui travaille |
| M24 | Fabriquer | Station de craft, Terminal de dépôt, Coupleur, cartes exactes, suivi | une usine pilotée par cartes |
| M25 | Intelligence | carte intelligente, lecteurs de recettes, arbre complet | « je veux ça », et ça se fabrique |
| M26 | À distance | puces, Tablette, Terminal distant, Messagers | ta base au bout des doigts |

Les idées retenues de S17 se répartissent dans ces jalons. Chaque jalon finit par une vidéo. **M22 est court exprès** :
si le robot n'est pas beau à regarder, on corrige avant de bâtir dessus.

### Hors périmètre
Fluides, gaz et énergie transportés par les robots ; créatures portées ; reprise du contenu d'anciens réseaux AE2.

---

## S16. Questions à trancher

| # | Question | Recommandation |
|---|---|---|
| Q1 | Le QIO de Mekanism reste-t-il fabricable ? | Non : recettes retirées par KubeJS, le reste de Mekanism intact |
| Q2 | Taille des racks : 32 piles au départ, 384 à la fin ? | Oui, c'est réglable |
| Q3 | Casser un rack plein ? | Refusé |
| Q4 | Prendre et déposer à la main sur la façade d'un rack ? | Déposer et prendre une pile, à portée de main |
| Q5 | Les robots consomment-ils de l'énergie ? | Oui, de la FE au Garage ; sans courant ils ralentissent |
| Q6 | Qui assemble un craft 3 × 3 ? | La Station, avec une animation |
| Q7 | Comment un objet voyage-t-il jusqu'au Terminal distant ? | Par Messager |
| Q8 | Un Entrepôt loin de tout joueur travaille-t-il ? | Seulement avec l'Ancrage du Domaine |

---

## S17. Idées à trier

Aucune n'est comprise dans S4 à S11 tant que Killian ne l'a pas prise. ★ : recommandée.

**Rangement**
1. ★ **Casier** : un rack à 27 petites cases pour les objets qui ne s'empilent pas (armures, livres enchantés).
2. **Façades** : cacher un câble derrière n'importe quel bloc.
3. ★ **Plan en direct** : vue de dessus dans le Panneau, avec les robots qui bougent.
4. ★ **Où est-ce ?** : cliquer sur un objet fait briller son rack.
5. ★ **Stock minimum** : « garde toujours 256 verres », la fabrication se lance seule.
6. ★ **Case réservée** : verrouiller une case sur un objet, même vide.
7. **Rack compacteur** : 9 lingots deviennent un bloc, et inversement à la demande.
8. ★ **Trop-plein** : au-delà d'une limite, vendre au Comptoir ou détruire.
9. **Rangement de nuit** : les robots libres regroupent les cases à moitié vides et rapprochent ce qui sert souvent.
10. **Cuves** : un rack à fluides, avec un robot citerne.

**Robots**
11. ★ **Améliorations** : vitesse, soute, bras rapide.
12. ★ **Noms et couleurs** : chaque robot a un nom, une couleur, le blason de l'Équipage.
13. **Personnalité** : petits sons, regard qui suit le joueur, salut au passage.
14. **Monter dessus** : s'asseoir sur un robot et visiter son Entrepôt.
15. ★ **Rail à sens unique et feux** : pour régler la circulation des grands Entrepôts.
16. ★ **Monte-charge** : un rail vertical, pour changer d'étage sans longue pente.
17. **Portes automatiques** : elles s'ouvrent devant un robot et se referment derrière.
18. **Zones de robots** : tel robot ne s'occupe que des machines, tel autre que du Hub.
19. **Usure** : un robot se répare de temps en temps. Déconseillé, une corvée de plus.

**Fabrication**
20. ★ **Machines en parallèle** : quatre fours identiques se partagent la commande.
21. ★ **Dès que possible** : une demande sans ingrédients attend et part toute seule.
22. ★ **Prévenir** : message et son quand c'est prêt, même loin de la base.
23. **Acheter ce qui manque** : l'ingrédient absent se commande au Comptoir, avec ton accord.
24. **Bibliothèque de cartes** : copier une carte, la donner à un ami, la vendre à l'Étal.
25. **Favoris et répétition** : relancer sa dernière fabrication d'un clic.
26. **Déclenchement redstone** : une carte qui part sur un signal.

**Liens avec le mod**
27. ★ **Contrats** : livrer un Contrat directement depuis l'Entrepôt.
28. ★ **Étal branché** : ta boutique se remplit seule depuis l'Entrepôt.
29. **Terminaux branchés** : commandes et ventes automatiques passent par un Quai.
30. ★ **Chapitre des Chroniques** : une suite de quêtes qui apprend l'Entrepôt pas à pas.
31. **Ruine d'Entrepôt skyzéen** : un lieu à explorer, avec un vieux Porteur à réparer.
32. **OC2R** : lire le stock et lancer une fabrication depuis un ordinateur.

**Confort**
33. ★ **Mode construction** : aperçu fantôme de ce qui est à portée d'un rail, et de ce qui manque.
34. ★ **Historique** : qui a pris quoi, et quand.
35. **Statistiques** : ce qui entre, ce qui sort, ce qui va manquer.
36. **Écran mural** : un grand affichage du stock ou des fabrications, à poser au mur.
