# À lire au réveil (nuit du 27/12/2026)

Choix pris seul, en prenant l'option recommandée. Tout se change encore : dis-moi juste lequel.

## Gnetum : oui, on peut le mettre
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
- **Écran mural** : remis à une étape suivante (il n'est pas dans la liste de l'étape 2).

## Questions pour toi
(aucune pour l'instant)

## Attention
- **Ne mets pas encore EriPerf** dans le vrai pack : avec Immersive Petroleum, 1 création de monde sur 4 a refusé le joueur. Le correctif est
  en cours côté EriPerf ; je le testerai en créant plusieurs mondes de suite.
