# M20 — Domaines, vivre : plan d'implémentation

> Exécution dans la session principale (`superpowers:executing-plans`), sans pause entre les tâches.

**But :** entretien, améliorations de la Balise, Parcelles louées ou vendues, carte Xaero.

**Architecture :** `UpkeepRules` et `PlotRules` purs avec un temps injecté ; un battement par minute dans `DomainTicker` ;
aucune horloge murale : le temps ne compte que serveur allumé.

**Spec :** `CAHIER_EQUIPAGES_DOMAINES.md` E4.4 à E4.6, E5.6, E6, E7.2, E11 (67, 69, 70, 74).

## Contraintes
- Le noyau n'est jamais perdu pour impayé. Entretien toujours coupé en solo.
- Pendant un bail, le bailleur n'ouvre ni ne casse rien dans la Parcelle.
- Xaero absent ou d'une autre version : l'affichage disparaît, jamais la protection.
- Ancrage : plafond global de chunks chargés, tous Domaines confondus.

## Points de relecture
1. Serveur éteint dix jours : aucun jour d'entretien compté.
2. Bailleur dont le Domaine est libéré : occupants prévenus, chunks loués libérés en dernier.
3. Locataire parti ou banni : fin de bail normale, affaires récupérables sept jours.
4. Paiement impossible (solde plein ou vide) : rien n'est à moitié fait.
5. Ancrage après redémarrage : les tickets de chargement sont reposés, jamais en double.

## Tâches

### 1. Entretien
- [x] `UpkeepRules` : montant, étapes, chunk libéré par jour, avance de treize semaines. JUnit et GameTest : critère 67.
- [x] Courrier à chaque étape ; montant affiché avant tout achat.

### 2. Inactivité
- [x] Coupée par défaut ; avertissements puis libération.

### 3. Améliorations
- [x] Veille, Ancrage (`ForgeChunkManager`), Voile, Seuil, Avant-poste ; coût en Éclats et matériaux.
- [x] Alerte d'intrusion : une par visiteur et par cinq minutes, rien pour un staff invisible.

### 4. Parcelles
- [x] Sélection par deux clics ou sur la carte, location, caution, vente, revente. GameTest : critère 69.
- [x] Annonces dans l'annuaire, signature sur place, aucune taxe.

### 5. Carte Xaero
- [ ] Domaines visibles colorés, nom au survol. Critère 70. (codé ; à voir dans le jeu avec Xaero, M21)

### 6. Écrans
- [x] Onglets améliorations, entretien, Parcelles, registre.

### 7. Mesures
- [x] Critère 74 : 5 000 chunks liés, mesuré et noté.

### 8. Fin de lot
- [ ] Build, GameTests, `runClient`, film, wiki, `tasks/todo.md`.

## Résultat (2026-12-26)
- Critère 67 : `entretienImpaye` ; critère 69 : `louer` ; retards, vente et revente : `impayesEtVente` ; fin avec locataire : `finAvecLocataire`.
- Critère 74 : 5 004 chunks liés (556 Domaines), sur le PC fixe, serveur de développement : **63 ns** par question de la garde, 0,58 ms pour
  un changement, 0,10 ms pour le passage d'une minute, 11 ms de relecture. La mesure Spark sur le pack est dans M21.
- `SweepGameTests` : un étranger essaie chaque objet et ouvre chaque bloc à entité ; il a trouvé deux projectiles de Botania non
  couverts (bouteille d'air de l'End, boule de vignes), fermés depuis.
- `BridgeGameTests` : chaque pont vers un autre mod est vraiment appelé dans la classe transformée.
- La première semaine d'entretien est offerte à l'achat : elle ne se rembourse pas. L'avance au-delà, si.
