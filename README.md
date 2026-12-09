# Skyzer Adventure Beyond

Mod Forge **1.20.1** (Forge 47.4.20) réservé au modpack **Skyzer Adventure V2** : comptes (Sceau), économie
(Éclats, Bornes), commandes essentials, Comptoir et Messagers, échanges entre joueurs, Chroniques, Contrats et
réputation des trois Ordres, Codex, écrans MCEF, et le monde Skyzer (Ruines, Gardiens, Fusion, système Skyzer pour
Ad Astra).

## Documents
| Document | Rôle |
|---|---|
| [`CAHIER_DES_CHARGES.md`](CAHIER_DES_CHARGES.md) | la référence fonctionnelle, validée |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | paquets et contrats communs à tous les systèmes |
| [`docs/superpowers/plans/`](docs/superpowers/plans/) | plans d'implémentation, un par jalon |
| [`docs/LANCER.md`](docs/LANCER.md) | compiler, tester, lancer |
| [`structures/spawn/CONCEPTION.md`](structures/spawn/CONCEPTION.md) | le spawn validé |

## Compiler
Java 17 requis.
```
./gradlew build
```
Produit `build/libs/skyzer_beyond-<ver>.jar` (le mod) et `skyzer_beyond-earlywindow-<ver>.jar` (écran de
chargement, jar de service).

## Licence
All Rights Reserved — voir [`LICENSE`](LICENSE).
