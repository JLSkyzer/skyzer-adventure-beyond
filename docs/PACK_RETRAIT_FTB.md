# Retirer FTB du pack : le geste

Nos Équipages et nos Domaines remplacent FTB Teams et FTB Chunks. Essayé sur une **copie** du pack
(`docs/verifications/m21-pack-sans-ftb.md`). 

**Fait dans l'instance réelle le 2026-12-26** : les 8 mods retirés par Killian, `skyzer_beyond-0.1.0.jar` posé à sa demande.
Le même contenu (avec `webdisplays` et Erinium Rank) a été essayé avant sur la copie : démarrage et entrée dans une copie de
`New World`, sans plantage.

**Reste** : les deux scripts `ae_infinity_booster_rebind.js` de KubeJS, qui bloquaient le démarrage sur la copie. Killian a choisi de
ne pas y toucher pour le moment. Erinium Rank 1.0.1 est installé et le partage SecurityCraft (§3) activé, `New World` compris.

## 1. Avant
- Fermer le jeu et le lanceur.
- Copier `mods/` et `config/` de l'instance ailleurs (ou exporter le profil CurseForge).
- `skyzer_beyond` et `erinium_rank_renewed` ne sont pas encore dans l'instance : les ajouter **en même temps**. Sans eux, plus rien
  ne protège les bases.

## 2. Retirer ces 8 mods
| Fichier dans `mods/` | Remplacé par |
|---|---|
| `ftb-teams-forge-2001.3.2.jar` | Équipages |
| `ftb-chunks-forge-2001.3.9.jar` | Domaines |
| `ftb-chunks-modded-1.20+1.1.9.jar` | la garde des Domaines |
| `ftbchunkscompatibility-forge-1.20.1-1.0.1.jar` | idem |
| `ftbxaerocompat-forge-1.4.0-1.20.1.jar` | les Domaines sur la carte de Xaero |
| `ftb-xmod-compat-forge-2.1.3.jar` | rien : il ne reliait que des mods FTB absents |
| `FTB-Teams-Offline-Enabler-forge-1.20.1-1.0.0.jar` | rien. **Il fait planter un serveur dédié** à la première connexion d'un joueur |
| `Teams-Friendly-Fire-forge-0.2.0+1.20.1.jar` | le réglage « tirs entre membres » de l'Équipage |

Restent **deux** mods FTB : `ftb-library` et `ftb-ultimine` (le minage en veine, dont Create Ultimine a besoin).

## 3. Réglages
- SecurityCraft : `enable_team_ownership` à `true` dans `defaultconfigs/securitycraft-server.toml` et `<monde>/serverconfig/`. Facultatif :
  l'Équipage partage ses blocs **même à `false`** (notre pont répond avant ce réglage, essayé ainsi sur la copie). À `true`, les équipes
  vanilla (`/team`) partagent aussi les leurs ; dans le pack, aucun mod lu n'y met de joueurs de lui-même.
- Garder la règle `nofirespread` si elle est déjà en place.

Rien d'autre à nettoyer : les restes de FTB dans `options.txt`, `sidebar_buttons.json` et `local/ftbchunks` sont ignorés.

## 4. Ce qui se perd
Les équipes et claims FTB du monde solo `New World`. Pas de reprise : décidé au cahier (E2.4).

## 5. Revenir en arrière
Remettre les 8 fichiers. Les anciennes équipes et les anciens claims sont encore dans le monde (`ftbteams/`, `ftbchunks/`).
`skyzer_beyond` marche avec ou sans FTB.
