# Essai de la faune (critère 47)

`fauna_off/` est un datapack qui neutralise les apparitions de la faune (`forge:none` sur chaque modificateur de
biomes). Copié dans `<monde>/datapacks/`, il donne la référence.

1. Même monde, même graine, même endroit, la nuit, `doDaylightCycle` à `false`, `fauna.enabled = true`.
2. Deux passes avec `fauna_off` (références), une sans (candidat). Attendre le même temps à chaque passe.
3. `/skz fauna census 128` à la fin de chaque passe ; les lignes vont dans `<monde>/skyzer_beyond/fauna/census.csv`.
4. Verdict (`CensusComparison`) par catégorie : les mobs des autres mods restent au moins à 90 % de la plus basse des
   deux références, et les nôtres pèsent au plus 10 %.

Pas encore fait : aucun essai en jeu.
