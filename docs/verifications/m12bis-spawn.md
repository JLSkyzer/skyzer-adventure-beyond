# M12bis — vérification du spawn (critère 55)

Serveur dédié, monde neuf par essai, `/skz spawn info` puis `/skz spawn check` (extraits dans `srv/`).

| Monde | Site | Recherche | Pose | Contrôle (marches > 2, vides) |
|---|---|---|---|---|
| plat | valable, relief 0 | 29 ms | 0,8 s | 0 / 0 |
| graine 31337 | valable, relief 11 | 8,5 s | 1,3 s | 12 / 0 (couronne, hors 8 derniers blocs) |
| graine 2024 | valable après élargissement à 1024 | 46 s | 1,1 s | mesuré avant ajustement du contrôle : 0 vide |
| graine 42 | aucun site valable (relief 42), le moins mauvais retenu | 27 s | 1,7 s | 0 vide |

Constats : le contrôle a d'abord compté les arbres, les murs de la structure et la lisière raccordée au terrain naturel ; il mesure maintenant le sol, de 2 à 16 blocs de l'emprise.
Tolérance : une marche de 2 blocs reste admise (colonnes de végétation ou d'eau). 12 marches restantes sur la graine 31337, non analysées une à une.
Limites : graines 42 et 2024 non re-contrôlées avec la version finale du contrôle ; les graines sans site valable (42) sont posées sur le moins mauvais emplacement, avec un avertissement dans le journal.
