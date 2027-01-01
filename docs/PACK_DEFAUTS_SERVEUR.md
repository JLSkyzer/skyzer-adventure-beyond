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

## Ajouts du 26/12/2026

| # | Symptôme | Cause (observée) | Retouche |
|---|---|---|---|
| 4 | Le **client** s'arrête sur l'écran d'erreur de KubeJS à chaque démarrage | AEInfinityBooster a été retiré du pack, son script est resté | Supprimer `ae_infinity_booster_rebind.js` de `kubejs/startup_scripts/` **et** de `kubejs/client_scripts/` (règle aussi le n° 2). Vérifié sur la copie. |
| 5 | Le serveur dédié **plante** à la première connexion d'un joueur | `FTB-Teams-Offline-Enabler-forge-1.20.1-1.0.0.jar` charge une classe du client | Retirer ce mod (il part de toute façon avec FTB, voir `PACK_RETRAIT_FTB.md`). Vérifié sur la copie. |
| 6 | 8 à 10 ticks par seconde avec 20 joueurs simulés | `Stellarity-v2-0e.jar`, fonction `handle_durability` : 47,6 % du temps du serveur | Un petit datapack qui la remplace. **Proposé, pas fait.** À confirmer avec de vrais joueurs. |
| 7 | Le monde (solo ou serveur) **se fige pour toujours** en explorant l'océan | ArPhEx lit un bloc quand une morue ou un poisson tropical naît avec son morceau de terrain, pas encore prêt : le serveur s'attend lui-même. Tirage : 1 poisson sur 1 000 | Rien à faire dans le pack : **corrigé par notre mod** (`ArphexFishJoinMixin`). Même monde, tirage forcé : figé sans le correctif, vivant avec. |
| 8 | Le jeu **s'arrête** en entrant dans un monde, ou le serveur dès qu'un objet scripté de CustomNPCs existe (`StackOverflowError`) | Electroblob's Wizardry Redux 0.8.12.1 fabrique une pile neuve pour savoir si un objet s'enchante ; l'objet scripté de CustomNPCs relance alors la même question, sans fin. La 0.8.11 ne le faisait pas | Rien à faire dans le pack : **corrigé par notre mod** (`WizardryEnchantLoopMixin`). Sur la copie (Forge 47.4.20) : serveur planté sans le correctif ; serveur et client vivants avec. |
