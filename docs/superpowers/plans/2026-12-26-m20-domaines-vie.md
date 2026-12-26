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
- [ ] `UpkeepRules` : montant, étapes, chunk libéré par jour, avance de treize semaines. JUnit et GameTest : critère 67.
- [ ] Courrier à chaque étape ; montant affiché avant tout achat.

### 2. Inactivité
- [ ] Coupée par défaut ; avertissements puis libération.

### 3. Améliorations
- [ ] Veille, Ancrage (`ForgeChunkManager`), Voile, Seuil, Avant-poste ; coût en Éclats et matériaux.
- [ ] Alerte d'intrusion : une par visiteur et par cinq minutes, rien pour un staff invisible.

### 4. Parcelles
- [ ] Sélection par deux clics ou sur la carte, location, caution, vente, revente. GameTest : critère 69.
- [ ] Annonces dans l'annuaire, signature sur place, aucune taxe.

### 5. Carte Xaero
- [ ] Domaines visibles colorés, nom au survol. Critère 70.

### 6. Écrans
- [ ] Onglets améliorations, entretien, Parcelles, registre.

### 7. Mesures
- [ ] Critère 74 : 5 000 chunks liés, mesuré et noté.

### 8. Fin de lot
- [ ] Build, GameTests, `runClient`, film, wiki, `tasks/todo.md`.
