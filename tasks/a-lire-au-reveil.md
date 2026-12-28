# À lire au réveil (nuit du 27/12/2026)

Choix pris seul, en prenant l'option recommandée. Tout se change encore : dis-moi juste lequel.

## Vidéos de l'Entrepôt
- **Étape 1 : prête**, dans `Vidéos\Skyzer Adventure Beyond\Entrepôt - étapes`. 139 Mo : à regarder sur le PC.
- **Étape 2 : prête**, même dossier, 125 Mo. Les premières prises, jetées, ont montré trois vrais défauts du jeu, tous corrigés.
- **Étape 3 : prête**, même dossier, 135 Mo : le tri, l'Importeur et l'Exporteur, la Vigie, les façades, le mode construction.
- **Étape 4 : prête**, même dossier : la Station de craft, le Coupleur sur des hauts fourneaux, les cartes de recette.
- **Étape 5 : prête**, même dossier : tu demandes une grande roue dentée, il part du bois brut et trouve les sept étapes seul.
- **Étape 6 : prête**, même dossier, 73 Mo : la puce, la Tablette, le Terminal distant du campement, la demande faite pendant qu'il dort.
- **Étape 7 : prête**, même dossier, 99 Mo : les Cuves, Mekanism, le blason, les écrans, la promenade, les Contrats, le journal.

- **Étape 8 : prête**, même dossier : la liste d'accès, le panier, « au plus 64 », le gyrophare du Garage.

- **Étape 9 : prête**, même dossier : treize façons de fabriquer avec Create, une chaîne d'assemblage, du lavage au hasard.

## Étape 9, « Create » : à savoir
- **Comment ça se branche** : un Coupleur contre la machine, et c'est tout. Pour les roues, la scie et les chaînes : un Coupleur à chaque
  bout, de la même couleur.
- **Au hasard** : l'écran annonce la chance avant de lancer, et l'Entrepôt recommence jusqu'au compte. Après douze fois le nombre moyen
  d'essais sans rien, il s'arrête et le dit.
- **Vrai défaut trouvé en filmant, corrigé** : dans ton pack, une scie connaît quinze recettes pour une même bûche et les alterne. Elle rendait
  des moules à canon. L'Entrepôt règle maintenant le filtre de la scie et du bassin, puis le vide. Un filtre posé par un joueur n'est jamais changé.
- **Trois lenteurs trouvées en filmant, corrigées** : la scie s'arrêtait 5 secondes sur 10 ; avec une machine à fluide, chaque Porteur partait
  pour un seul objet ; et un Porteur partait pour la 17e bûche seule quand un autre venait déjà chercher les 16 premières.
- **Zones protégées** : un feu allumé juste à côté pouvait apparaître un instant dedans, sans rien brûler. C'est bouché.
- **Pas pris en charge** : le papier de verre dans la main du déployeur, qui s'use. Le joueur le pose lui-même.

- **Essais** : 680 sur 680. **Ménage** : environ 11 Go libérés (images brutes des films et copies des vidéos déjà rangées).
- **Reste à mesurer** : les images par seconde devant 512 racks.

## Étape 8, « Confort » : à savoir
- **Qui a le droit** : sans Équipage, ta liste, avec cinq droits par joueur. En Équipage, les rangs décident, dans la page de l'Équipage.
- **Plus strict qu'avant** : un invité ou un allié de ton Domaine n'utilise plus ton Entrepôt s'il n'est ni sur ta liste, ni dans ton Équipage.
- **Une Recrue** dépose, mais ne reprend pas ce qu'elle a posé par erreur. Un clic dans les Droits suffit à changer ça.
- **Gardés pour plus tard** : la carte des bouchons et la colonne à vider. Dis-moi si tu les veux.
- **Deux défauts vus en relisant le film et corrigés** : le gyrophare avait de mauvaises couleurs sur ses côtés ; le coffre de l'Ender
  (EnderStorage) n'avait pas d'image dans les listes. La cause du premier touchait aussi les bords des racks et d'autres blocs : corrigée partout.

## Perte d'objets trouvée et corrigée cette nuit
En tuant le serveur en boucle, un essai sur quatre perdait 64 lingots : au redémarrage, l'Importeur récupérait plus que sa place et jetait
le reste au sol. Il le garde maintenant en réserve et le range dès qu'il peut.

## Coupures brutales : rien ne se perd, eau comprise
Six coupures avec de l'eau à bord d'un Porteur, quatre ordinaires : fer, or et eau exacts à chaque fois. Dans la nuit j'ai cru voir de l'eau
disparaître : c'était mon compteur qui oubliait celle en attente dans un Importeur ou un Exporteur. Le mod n'avait rien.

## Un très grand Entrepôt ne fait pas ramer le serveur
1 002 racks et 20 Porteurs au travail : 0,21 ms par tick en moyenne, tout le jeu compris, sur les 50 disponibles. L'objectif du cahier était 0,5.
Remesuré le 28/12 sur le mini PC, avec tout l'ajout de l'étape 7 : 0,37 ms.
Une seule secousse, à la pose des 1 002 racks d'un coup : 0,2 seconde.

## Wiki
Trois pages de plus : « Agrandir l'Entrepôt », « Il range tout seul », « La Vigie ». Images du jeu, peu de texte.

## Gnetum : installé par toi, rien à faire
Testé dans la copie du pack (version 2.5.2 pour Forge 1.20.1), mêmes scènes avec et sans. Télécharge-le sur CurseForge. Rien ne manque à
l'écran : minicarte, étiquettes, barre d'objets, Hub.

| Images par seconde (valeur du milieu) | Sans | Avec |
|---|---|---|
| Interface affichée | 237 | **485** |
| Hub ouvert | 204 | **356** |
| Coffre ordinaire ouvert | 151 | 218 |
| Interface cachée (F1) | 681 | 736 |

Les mesures bougent beaucoup d'une fois à l'autre : retiens « nettement mieux », pas le chiffre exact. Pas testé : barres de boss, cœurs en
survie, multijoueur.

## Pourquoi le film ramait, et les écrans
- **Le film** : l'enregistrement lui-même prend du temps, et la vidéo n'a que 25 images par seconde.
- **Les racks** : leur dessin est refait. 55 racks pleins ne se sentent plus dans la mesure, sans rien enlever.
- **Le Hub** : ce n'est ni MCEF ni CEF. Ouvert, il laisse autant d'images par seconde qu'un coffre ordinaire. Ce qui reste limité, c'est la fluidité
  *dans* la page : elle suit la cadence de MCEF. À monter avec ta version de MCEF.

## Choix faits
- **Plusieurs robots** : autant de robots que de Garages. Un gros dépôt se partage entre eux, type d'objet par type d'objet.
- **Croisement sur une voie unique** : un robot ne part que si tout son chemin est libre. Celui qui attend trop reçoit la
  priorité, les autres se rangent. C'est plus strict que « un robot par tronçon » du cahier (S6.5), mais prouvé sans blocage.

- **Étages** : la pente monte d'un bloc par bloc, le monte-charge dessert chaque hauteur où un rail le touche. La porte s'ouvre
  seule devant le Porteur, ou d'un clic.
- **Feu de rail** : c'est ta redstone qui le met au rouge. Il ne passe pas au rouge tout seul.
- **Zone d'un Porteur** : elle se trace à la souris sur le plan du Panneau. Elle compte pour ranger et pour livrer. Si aucun Porteur
  n'a le droit de faire un travail, n'importe lequel le fait : rien ne reste bloqué à cause d'un réglage.
- **Améliorations** : Moteur rapide et Bras rapide, trois de chaque par Garage, un tiers plus rapide à chaque fois. Un moteur plus
  rapide consomme plus. Elles suivent le Garage quand tu le déménages ; sa zone, non.
- **Panneau** : le cahier voulait que tu voies une maquette avant. Je l'ai codé directement pour ne pas attendre : une seule page,
  le stock à gauche, le plan en direct au milieu, les Porteurs à droite. Dis-moi ce que tu veux changer.
- **Tri** (étape 3) : les racks se rangent par famille, un couloir par famille ; un couloir trop long est coupé en deux.
  Le Porteur ne trie que quand rien d'autre n'attend. Bouton « Trier » du Panneau pour tout arrêter, et « Trier » par Porteur.
  On choisit la famille d'un couloir ; on ne renomme pas les familles.
- **Rack compacteur** : il prend l'objet choisi à la main. Maj + clic droit, vide, pour le libérer.
- **Importeur et Exporteur** : un filtre vide veut dire « tout » pour l'Importeur et « rien » pour l'Exporteur, pour qu'un
  Exporteur oublié ne vide pas ton Entrepôt. « Garder en stock » n'existe que sur l'Exporteur.
- **Vigie** : elle lit l'Entrepôt. Tout le code AE2 est supprimé, sa recette est refaite avec nos pièces.
- **Façade** : clic droit avec un bloc plein sur un câble. Maj + clic droit, main vide, pour l'enlever. Le bloc est rendu.
- **Mode construction** : touche J, un rack, un rail ou un câble en main. La touche est libre dans le pack.
- **Machine qui pousse seule ses résultats** (étape 4) : pose un deuxième Coupleur du côté où elle pousse. Un seul suffit pour les
  autres.
- **Carte de recette** : elle se remplit dans la Station d'automatisation, à la main ou avec le « + » de JEI. À l'étape 5, elle ne
  sert plus que pour les recettes que l'Entrepôt ne trouve pas seul.
- **Ce qui manque** (étape 5) : l'Entrepôt réclame d'abord ce que vend le Comptoir, puis des objets du jeu de base.
- **Acheter ce qui manque** : le prix s'affiche, tu acceptes, un Messager livre. Il faut un Terminal de commande à toi, collé à un Importeur
  à toi. L'offre n'apparaît que si le Comptoir vend tout ce qui manque.
- **Machine cassée ou carte fausse** : la commande s'arrête, dit pourquoi, et rend les ingrédients.
- **À distance** (étape 6) : une demande faite pendant que l'Entrepôt dort est notée ; elle part à son réveil, si toi, tu es connecté.
  Rien ne garde les chunks chargés.
- **Puce** : le nom et la couleur se changent au Terminal d'enregistrement. Une puce copiée ou perdue s'annule là-bas, d'un clic.
- **Tablette** : elle montre le stock et commande, elle ne transporte aucun objet. On change sa puce depuis sa page.
- **Terminal distant** : chaque envoi coûte de l'énergie, plus cher vers une autre dimension. Sans énergie, rien ne part.
- **Pince qui coupe un câble sur une face** : pas faite, elle n'était pas dans le plan de l'étape.
- **Porte et données** : une porte de Porteur laisse passer les données. Avant, elle coupait l'Entrepôt en deux.
- **MCEF** : notre mod demande maintenant Erinium MCEF au lieu de l'officiel. Quand tu mettras notre jar dans le vrai pack, il
  faudra échanger les deux MCEF en même temps. Je te dirai quand c'est prêt.
- **Bord d'un Domaine** : un Entrepôt ne passe plus une limite de Domaine, dans aucun sens. Avant, un inconnu pouvait brancher
  son Exporteur à ton câble depuis l'extérieur. Un Entrepôt à cheval sur la limite se coupe donc en deux.
- **Écran mural** : remis à une étape suivante (il n'est pas dans la liste de l'étape 2).

## Défauts trouvés en relisant l'étape 3, corrigés avant tout essai
- Objets en double après un arrêt brutal du serveur, autour d'un Importeur, d'un Exporteur, **et du Hub depuis l'étape 1** : tu
  retirais un objet juste livré, le serveur tombait, et les racks le reprenaient aussi. Un robot vient maintenant effacer le double.
- « Où est-ce ? » et le mode construction ne dessinaient rien dans le pack.
- Le vol à la limite d'un Domaine, ci-dessus.
- Un port posé au bord d'un chunk chargeait le chunk voisin.
- Un Casier cassé, plein d'objets à données, pouvait déconnecter les joueurs. En créatif seulement, un Casier très lourd
  (plus de 32 Ko) déplacé dans l'inventaire perd son contenu : à déplacer en survie.
- Et sept petits : livraison impossible retentée sans fin, seuil franchi avec un compacteur, calculs inutiles, clic à côté.

## Choix faits à l'étape 7, à changer si tu veux
- **Ordinateurs (OC2R)** : coupés au départ. Le propriétaire les autorise en s'accroupissant et en cliquant main vide sur le Panneau.
- **Porteur monté** : s'il porte des objets, il finit sa livraison quand tu descends.
- **Contrats** : la livraison marche depuis n'importe lequel de tes Entrepôts chargés, s'il a un Terminal de dépôt.
- **Blason** : le sigle de l'Équipage est sur la coque, pas son nom entier, illisible à cette taille.
- **Favoris** : partagés par tout l'Entrepôt, pas un jeu par joueur.
- **Fluides** : le Hub et le Terminal distant les refusent. Ils passent par les Cuves, les ports et les Coupleurs.

## Défauts trouvés à l'étape 6, corrigés
- Puce liée en main, le Terminal d'enregistrement ne s'ouvrait pas : vu au premier film.
- Après une coupure brutale, un envoi déjà parti pouvait être envoyé une seconde fois, et une dette du Terminal distant restait impayée.
- Une reprise pouvait créer de l'énergie au Terminal distant au lieu de rendre l'objet.
- De deux demandes faites pendant que l'Entrepôt dort, la seconde pouvait être oubliée à son réveil.
- Une puce volée permettait de déposer dans l'Entrepôt d'un autre.
- Un Terminal distant dont la puce est coupée pendant qu'il dort gardait sa place au quai pour toujours.

## Captures EriPulse et Forge 47.4.23 (27/12, 14 h 30)
- Rapports dans `C:\Users\killi\Downloads\EriPulse - Skyzer Adventure V2\`. Le serveur tombe à environ 5 ticks/s avec 8 faux joueurs dispersés :
  des fonctions de datapack relisent toutes les données des joueurs. Même sujet que Stellarity.
- Forge 47.4.23 : bon pour le pack. Serveur essayé en 47.4.23, jeu en 47.4.28 ; les erreurs du journal existaient déjà en 47.4.20.
  Pour lancer la copie avec une autre version installée : `MC_FORGE=47.4.23`.

## Défauts trouvés à l'étape 5, corrigés
- **Icônes des pages** : les blocs s'affichaient comme un carré de texture plate, sur toutes nos pages. Ils ont maintenant leur vraie
  icône, en volume, comme dans l'inventaire.
- **Lenteur** : chaque petite étape était coupée entre deux Stations, donc deux fois plus de voyages. Un petit travail reste sur un poste.
- **Achat** : un Importeur ne pouvait rien prendre dans un Terminal de commande.

## Défauts trouvés à l'étape 4, corrigés
- **Regarder une recette dans JEI vidait nos écrans à cases** : au retour, la page avait disparu. Cela touchait toutes nos pages avec des
  cases (Borne, Terminal, courrier, Échange, Fusion, Stations). Le « + » de JEI est vérifié dans le pack : établi, haut fourneau, Mekanism.
- **Les fourneaux s'allumaient en retard** : le charbon venait dans un second voyage. Il part maintenant avec le premier minerai, et une
  petite commande sert plusieurs machines en une seule tournée.
- **Un robot par lingot** : un Porteur venait pour chaque lingot sorti du four. Il attend maintenant un lot de 16, la fin du travail, ou
  20 secondes.

## Erinium MCEF
Le vrai pack garde l'ancien réglage de MCEF, avec l'adresse du site officiel. Notre MCEF l'aurait suivie et n'aurait pas trouvé ses fichiers.
Corrigé dans `erinium-mcef` : **prends la version 1.1.1**, pas la 1.1.0.

## Questions pour toi
(aucune pour l'instant)

## Attention
- **Plantage en créant plusieurs mondes de suite : c'est « Brute force Rendering Culling »** (0.5.12), avec Embeddium. Même essai, six mondes
  par série : avec lui, 3 séries sur 3 plantent ; sans lui, 12 mondes sur 12 passent. **Je conseille de l'enlever du pack.** Je n'ai pas
  touché au vrai pack.
- **EriPerf n'y est pour rien** : le plantage arrive aussi sans lui. Dans la copie, la version 0.1.1 a passé 12 mondes sur 12, joueur accepté
  à chaque fois. Tu peux la mettre.
- Après ce plantage, la fenêtre reste figée au lieu de se fermer : le jeu attend un verrou de la carte de Xaero.
