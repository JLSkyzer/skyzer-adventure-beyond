# Refonte des interfaces en jeu — conception

Demande de Killian du 2026-12-28, maquette validée le même jour : `docs/maquettes/interfaces/` (référence visuelle, elle fait foi).

## Pourquoi
Aucune logique entre les interfaces : ni la même disposition, ni le même format, ni le même style. Les pages partageaient les
couleurs, jamais le cadre. Désormais **chaque interface est une pièce du menu Échap**.

## Règle unique
Trois zones qui ne bougent jamais, dans un espace de 960 × 540 (comme le menu Échap) :
- **gauche, 236** : l'image du lieu, son nom, une ligne d'état ; ses pages ; le joueur et sa bourse ; la sortie, toujours en bas ;
- **milieu** : ce que je regarde (liste, objets, carte, machine), le jeu visible derrière. Vide pour un petit bloc : on voit le bloc travailler ;
- **droite, 272** : la fiche du choix, puis le sac s'il y a des objets à déplacer, une ligne de retour, les actions secondaires, et
  **une seule action orange, toujours tout en bas**. Un réglage appliqué aussitôt n'a pas de bouton orange. Rien à choisir : la fiche
  disparaît et le milieu s'élargit.

## Hors du chantier
Menu Échap, accueil, écran de chargement, TAB, F3, Sceau, wiki, boutons de l'inventaire. Aucun changement de règle de jeu, d'argent ou de
droits : le serveur reste maître, les actions des pages gardent leurs noms et leurs charges utiles.

## Comment (choix de l'agent)
1. Retoucher chaque page en CSS : rapide, mais la dérive recommence à la page suivante.
2. Une seule grande application web pour tous les écrans : un écran cassé les casse tous, et les menus à cases restent à part.
3. **Retenu : un cadre commun dans le kit** (`kit/frame.js`, `kit/frame.css`). Une page décrit son contenu, le cadre le place. Elle ne peut
   choisir ni sa taille, ni la place de son titre, de ses pages ou de son action.

### Cadre
`Frame.page({ art, view, … })` : `view(state, ui)` rend une description, le cadre dessine et ne remplace que ce qui a changé (texte en
cours de saisie, défilement et images restent). Tout texte passe par `textContent`.

### Vraies cases
La page pose `Frame.slots('inventory', 9, 3)` où elle veut ; le cadre envoie la place mesurée au client (`kit:slots`) ; l'écran y met les
vraies cases et dessine leur fond. Une zone absente de la page est rangée hors de l'écran. Une case mesure `18 × S` pixels réels,
`S = max(1, arrondi(hauteur / 360))` : même composition à toute échelle d'interface, objets nets. Ces positions ne vivent que sur le client.

### D'un écran à l'autre
La carte cliquée dans Échap devient l'en-tête de la page. L'ancienne page reste affichée jusqu'à la première image de la nouvelle : pas
d'éclair. Échap ramène au menu si l'on en vient, au jeu sinon.

### JEI
Les écrans prennent toute la fenêtre : la liste de JEI s'efface. Ses touches (recettes, usages) et son bouton « + » marchent toujours, sur
les cases et sur les objets des pages.

## C'est réussi si
- toute interface en jeu utilise le cadre, sans exception hors de la liste ci-dessus ;
- aucune fonction d'avant n'a disparu ;
- lisible en 1280 × 720, 1920 × 1080 et 854 × 480, aux échelles 1 à 4 ;
- essais serveur verts, chaque écran vu en jeu.
