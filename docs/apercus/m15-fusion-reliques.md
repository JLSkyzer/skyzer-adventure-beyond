# M15 Fusion et reliques : ce qui attend Killian

Rien n'a été vu en jeu. Les recettes d'établi de la Fusion n'existent que si `fusion.enabled = true`
(`config/skyzer_beyond-world.toml`, `false` par défaut).

## À valider
| Quoi | Où | État |
|---|---|---|
| Textures des sept blocs de Fusion, des alliages, composants, reliques et de l'emplacement Curios | `assets/skyzer_beyond/textures/` | alliages, composants, reliques et emplacement Curios : validé par Killian le 2026-12-10 ; blocs provisoires |
| Écran du Noyau (panneau 176x166 et volet 150) | `assets/skyzer_beyond/html/fusion/` | jamais affiché, y compris en 320x240 |
| Recettes de Fusion (mana, FE, tours/minute, durées) | `data/skyzer_beyond/recipes/fusion/` | proposées, non équilibrées |
| Effets des reliques | section `[relic]` du fichier serveur | valeurs par défaut du plan |
| Textes des collections `reliques_*` | `defaults/skyzer_beyond/codex/` | provisoires |

## À savoir
- La Fusionite brute n'a aucune source tant que les Ruines et les géodes sont coupées : la chaîne de Fusion ne démarre
  pas avec la configuration par défaut.
- Les recettes d'établi demandent de la Sève cristallisée si les géodes sont activées, une émeraude sinon.
- Les recettes d'alliage stellaire et au-delà exigent les trois Cœurs : sans les Gardiens (`guardians.enabled`), elles
  sont infaisables même si la Fusion est activée.
- Couronne de l'Écho, Épine du Roncier, Noyau dévoyé et Plume du Héraut n'ont pas de source avant M14 et M17.
- Un serveur déjà installé ne reçoit pas les nouvelles lignes de `codex_loot.json` ni de `titles_codex.json`.
