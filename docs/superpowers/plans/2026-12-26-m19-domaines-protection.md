# M19 — Domaines, acquérir et protéger : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** lier la terre avec la Balise de domaine et la protéger au moins aussi bien que FTB Chunks.

**Architecture :** `DomainRules` pur décide ; `DomainIndex` répond en lecture directe ; `TerrainGuard` est la seule porte
d'entrée des écouteurs Forge et des mixins, zones du serveur puis Domaines. Une machine agit au nom de son lieu.

**Spec :** `CAHIER_EQUIPAGES_DOMAINES.md` E4.1 à E4.3, E5, E9, E10, E11 (64 à 66, 68, 71). Contrat : ARCHITECTURE §3.20.
Relevé des mods : `docs/verifications/m19-releve-mods.md`.

## Contraintes
- Refus par défaut ; jamais de garde générale sur `Level.setBlock` ; aucune copie de code FTB.
- Achat : débit et attribution dans le même appel, ou rien.
- Fichier illisible : dernière copie saine, sinon construction bloquée hors staff.
- Valeurs d'exemple : base 10 000 cts, pas 5 %, remboursement 50 %, 64 et 256 chunks, distance 2 chunks.

## Points de relecture
1. Chunk à cheval sur une zone du serveur : la zone prime.
2. Faux joueur sans identité, ou portant celle d'un joueur absent : machine, ou droits de ce joueur.
3. Libération qui coupe le Domaine en deux : refusée.
4. Joueur enfermé dans un Domaine étranger : `/domaine sortir`, `/home`, `/spawn` marchent.
5. Bloc à inventaire au ras de la frontière : pose étrangère au contact refusée, des deux côtés.

## Tâches

### 1. Relevé des mods
- [x] `docs/verifications/m19-releve-mods.md` : pour chaque mod, l'événement ou le mixin retenu.

### 2. Modèle, règles, index
Fichiers : `domain/{Domain,DomainOwner,DomainAction,AccessLevel,DomainRules,DomainIndex,DomainData,DomainService,DomainConfig}.java`.
- [x] JUnit `DomainRulesTest` : prix, connexité après libération, droit par action et par rang, autorisation expirée, machines.
- [x] Copie de secours `domains.dat.sain` et mode « verrouillé » (E9.2).

### 3. Balise de domaine
- [x] Bloc `domain_beacon` (`ProtectedBlock`), recette d'Acte I, aperçu du contour avant la pose, refus motivé.
- [x] GameTests : critère 64 (sauvegarde relue), critère 68 (chaque raison).

### 4. Étendre et libérer
- [x] Achat multiple avec total, remboursement, plafonds, permissions. GameTests : critère 65.

### 5. Porte unique et écouteurs
- [x] `protection/guard/{Actor,TerrainGuard,GuardEvents}.java` ; `ZoneEvents` passe par eux pour le terrain.
- [x] Conteneurs, portes, entités, cadres, animaux, objets utilisés ; tags `domain/always_interact`, `never_interact`.
- [x] Une entrée au journal de diagnostic par refus de machine, avec le mod en cause (limitée).

### 6. Frontière
- [x] Pistons, liquides, feu, explosions, entonnoirs, distributeurs, pose au contact d'un inventaire.

### 7. Mods
- [x] Un mixin ou un écouteur par ligne « mixin requis » du relevé, isolé dans `compat.<mod>` ou `mixin.<mod>`, `require = 0` hors dépendances obligatoires.

### 8. Réglages du propriétaire
- [x] Niveaux par action, autorisations datées, verrous de conteneur, blocs du mod rendus à l'exclu (E5.5).

### 9. Staff et commandes
- [x] `/domaine` (`/domain`), `/skz domain bypass|info|give|release|transfer|setlimit|restore`. GameTests : critère 71.

### 10. Écran et contour
- [x] Écran `domain` : carte, coût, droits. Contour dans le monde par une touche. Maquettes envoyées à Killian.

### 11. Banc d'essai commun
- [x] `gametest/domain/BenchGameTests` : chaque ligne d'E5.2, étranger puis témoin propriétaire, derrière une interface `BenchTerritory` (FTB Chunks ou Domaines).
- [x] Rapport `docs/verifications/m19-banc.md` : FTB, puis nous. Règle de passage d'E10.

### 12. Fin de lot
- [x] Build, GameTests, `runServer`, `runClient`, film, wiki, `tasks/todo.md`.
