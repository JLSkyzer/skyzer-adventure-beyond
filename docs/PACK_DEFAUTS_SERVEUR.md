# Défauts du pack qui empêchent un serveur dédié (relevés le 11/12/2026)

Trouvés en lançant un serveur dédié sur une **copie** du pack (`tools/pack/`). Le mod `skyzer_beyond` n'en est pas la cause.
Rien n'est modifié dans l'instance réelle : voici les trois retouches, à appliquer par Killian (ou sur son accord).
Tous les chemins sont relatifs à `Instances/Skyzer Adventure V2`.

| # | Symptôme | Cause (observée) | Retouche |
|---|---|---|---|
| 1 | Personne ne peut rejoindre : `EncoderException ATLUnsupportedOperation` à l'envoi des recettes | AllTheLeaks (`ingredientDedupe`) rend la liste d'ingrédients non modifiable, et `arphex:warp_wayfinder` la modifie pendant la synchronisation | `config/alltheleaks.json` : `"ingredientDedupe": false` (valeur actuelle `true`). Coût : un peu plus de mémoire, pas de perte de contenu. |
| 2 | Le serveur ne démarre pas : `ReferenceError: "ClientEvents" is not defined` | `kubejs/startup_scripts/ae_infinity_booster_rebind.js` appelle `ClientEvents`, absent côté serveur (le même script existe déjà dans `client_scripts/`) | Déplacer `kubejs/startup_scripts/ae_infinity_booster_rebind.js` hors du dossier pour le serveur (ou le garder seulement côté client). |
| 3 | Client refusé : `mismatched mod list`, canal `webdisplays` absent | `webdisplays` a un canal réseau : il doit être présent des **deux** côtés | Soit l'ajouter au serveur, soit le retirer du pack ; ne pas le mettre d'un seul côté. |

Les deux premières ont été vérifiées sur la copie (serveur démarré, vrai client connecté). Les effets sur le pack réel ne sont pas testés.
