# M15 Gardiens et arènes : ce qui attend Killian

Rien n'a été vu en jeu. Les Gardiens ne se réveillent que si `guardians.enabled = true`
(`config/skyzer_beyond-world.toml`, `false` par défaut).

## À valider
| Quoi | Où | État |
|---|---|---|
| Arènes | les grands complexes de M13 (`ruins/<famille>/complex_1.schem`, marqueur `arena_core`) | M15 ne crée aucun `.schem` ; la validation est celle des structures M13 (`structures/ruines/CONCEPTION.md`) |
| Aperçus 3D | `structures/ruines/apercus/<famille>_complex_1.html` et `.glb` | locaux, jamais commités ; à régénérer avec `structures/spawn/outils/rendu.py` s'ils manquent |
| Modèles, textures, animations des trois Gardiens et du trait stellaire | `assets/skyzer_beyond/{geo,animations,textures}/entity/` | validé par Killian le 2026-12-10 (sources `art/modeles/entites/`), pas encore vus en jeu |
| Textures du Cœur d'arène et des Cœurs | `assets/skyzer_beyond/textures/` | Cœurs : validé par Killian le 2026-12-10 ; Cœur d'arène (bloc) provisoire |
| Chiffres | section `[guardian]` du fichier serveur | proposés, non équilibrés |
| Fragments `rupture`, collections `resonance` et `reliques_*` | `defaults/skyzer_beyond/codex/` | textes provisoires |

## Choix de l'agent, modifiables
- Gardien endormi invulnérable ; coups d'un joueur hors de l'arène ignorés.
- Un Gardien de mêlée qui n'atteint personne pendant 5 s riposte par un trait à distance ; hors de l'arène, il y revient.
- Participant mort ou déconnecté : butin au courrier.
- La Boussole ne cherche une structure non générée que si les Ruines sont activées.
