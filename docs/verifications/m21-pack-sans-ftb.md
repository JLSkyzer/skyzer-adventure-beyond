# M21 — Le pack sans FTB : ce qui a été essayé

Le 2026-12-26, sur une **copie** du pack mise au niveau de l'instance réelle (`tools/pack/synchroniser.js`), plus `skyzer_beyond` et
Erinium Rank. Serveur dédié, PC fixe. L'instance réelle n'a pas été modifiée.

| Essai | Avec FTB | Sans les 8 mods FTB |
|---|---|---|
| Démarrage du serveur | démarre | démarre, **aucune nouvelle erreur** (critère 72, partie serveur) |
| Démarrage du client | démarre | démarre, **aucune nouvelle erreur due au retrait** (critère 72, partie client) ; deux erreurs de FTB disparaissent |
| Un nouveau joueur se connecte | **plante** : `FTB-Teams-Offline-Enabler` charge une classe client | se connecte |
| Ponts vers les autres mods (`domain_bridges`) | 95 sur 95 accrochés | 95 sur 95, puis 150 sur 150 avec les créatures |
| Un étranger essaie 39 892 objets et 4 782 blocs (`domain_sweep`) | rien ne passe | rien ne passe |
| Banc du jeu de base, de Create et de Botania (57 cas) | nos Domaines : 1 trou (sable projeté), corrigé. FTB Chunks : **25 trous** | nos Domaines : **0 trou** |
| Essais Domaines et Équipages | — | 34 joués ; les 2 écarts du premier passage sont expliqués plus bas |

Blocs laissés ouverts à tous exprès : coffres Lootr (butin propre à chaque joueur), Waystones, coffre de l'Ender, nos services publics.

## Ce que ces essais ont fait corriger
- La configuration des ponts ne déclarait pas la refmap : la baguette de symétrie de Create et le bâton de terraformation de Botania
  passaient **dans le jar livré seulement**. Un test unitaire l'interdit désormais.
- Botania : bouteille d'air de l'End et boule de vignes.
- Electrodynamics : la carrière cassait et posait ses cadres chez le voisin.
- InsaneLib remplace la chute des blocs avant notre garde : du sable projeté passait. Nos gardes parlent maintenant en premier.

## Écarts du premier passage sans FTB
- « Feu venu de dehors » : bloqué même chez soi. C'est la règle du mod `nofirespread` du pack, pas la nôtre.
- Un changement « à retardement » pendant l'ouverture des blocs, vu une fois, **non reproduit** au passage suivant ; cause non établie.

## Charge (critère 74)
Scène `dev/DomainLoad` sur la copie sans FTB : 556 Domaines, **5 004 chunks liés, 20 joueurs** qui posent et cassent sans arrêt chez eux, entourés
d'entonnoirs, d'eau et de bêtes. Spark enregistre 1 800 ticks dans un fichier local, lu par `tools/pack/lire-spark.js`.

| | Mesuré | Objectif |
|---|---|---|
| Garde et Domaines, en moyenne | **0,087 ms par tick** (0,094 % du temps) | moins de 0,2 ms |

Mesure faite avant la garde des créatures (même jour), non refaite depuis.

### Trouvé au passage : le pack ralentit fortement avec 20 joueurs, sans rapport avec les Domaines
Le serveur tombait à **8 à 10 ticks par seconde** (médiane 70 ms). **47,6 %** du temps part dans `Stellarity-v2-0e.jar`, fonction
`stellarity:utils/custom_durability/handle_durability` : à chaque tick et pour chaque joueur, six `execute if data entity @s` recopient toutes
ses données, livre de recettes compris (presque tout le coût). Remède proposé, non fait : un petit datapack qui remplace cette fonction et ne la
joue que si le joueur porte un objet Stellarity. Les faux joueurs de l'essai grossissent peut-être l'effet : à confirmer avec de vrais joueurs.

### Client : les cartes de Xaero (critère 70)
Vu avec un vrai client sur la copie : le Domaine est coloré et bordé sur la grande carte et sur la mini-carte, son nom s'affiche au survol et
sous la mini-carte, le contour suit le sol. Un joueur déjà inscrit rentre sans ressaisir son mot de passe. Rejouable : scénario `packcarte`.
Deux Domaines de propriétaires différents n'ont pas été vus ensemble sur Xaero.

### Client : le détail de la comparaison
Comparaison avec le journal du 2026-12-11, message par message : 56 erreurs avec FTB, 49 sans. Les seules nouvelles viennent de packs de véhicules
(leurs modèles sont lus dans un ordre différent à chaque fois), d'une vérification de version en ligne de Xaero et de la première création d'un
fichier d'InControl.

Le client restait bloqué sur un écran d'erreur de KubeJS : `kubejs/startup_scripts/ae_infinity_booster_rebind.js` vise AEInfinityBooster, qui n'est
plus dans le pack. **C'est sans rapport avec FTB et l'instance réelle a le même script** : le retirer de `startup_scripts` et `client_scripts`.

## Limites
- 19 cas d'armes, d'outils et de machines du pack ont été joués un à un (`m19-banc.md`). Pour les autres mods, les ponts sont vérifiés
  (accrochés et appelés), pas leur effet en jeu.
- Un tuyau de bailleur posé contre une Parcelle **avant** le bail n'est pas vu (entonnoirs et tuyaux Mekanism le sont).
