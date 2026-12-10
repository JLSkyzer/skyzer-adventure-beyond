# Espace (M16)

Notice réécrite par le mod à chaque démarrage. Aucun fichier à poser dans ce dossier : tout se règle ailleurs.

## Activer
`config/skyzer_beyond-world.toml`, `space.enabled = true` (`false` par défaut), puis **redémarrer**. Éteint : pas
d'onglet Équipement, recettes absentes, combinaisons d'Ad Astra inchangées, système Skyzer inaccessible (sauf OP,
créatif et spectateur), pas de faune lunaire ni de météores. Les objets restent dans l'onglet créatif.

## Régler
Section `[space]` du fichier serveur `skyzer_beyond-server.toml` :

| réglage | effet | défaut |
|---|---|---|
| `equipment.oxygen_interval_ticks` | ticks entre deux millibuckets d'oxygène consommés | 12 |
| `equipment.distributor_recharge_mb_per_second` | recharge près d'un distributeur d'oxygène | 5 |
| `equipment.fusion_transfer_mb_per_second` | la réserve du plastron de Fusion remplit les réservoirs | 10 |
| `parachute.deploy_fall`, `max_fall_speed` | hauteur de chute qui l'ouvre, vitesse sous voile | 4, 0,3 |
| `propulsor.energy_capacity`, `energy_per_tick` | batterie et consommation du propulseur | 100000, 40 |
| `fusion_suit.mobility_enabled`, `mobility_in_pvp` | planer et saut propulsé ; autorisés ou non en combat | `true`, `false` |
| `meteor_shower.enabled`, `min_interval_ticks`, `max_interval_ticks` | pluie de météores sur la Lune | `true`, 72000, 144000 |

Lancer une pluie à la main : `/skz event start skyzer_beyond:meteor_shower` (au moins un joueur sur la Lune).
Les cratères n'entament ni les claims ni les zones protégées.

## Structures lunaires
Avant-postes abandonnés (deux tailles) et épaves de Messagers (deux formes) : coffres, Sentinelles (si les ruines
les autorisent) et plans du Codex. Ils ne se génèrent que `space.enabled = true`, dans les chunks neufs de la Lune
Skyzer ; `/locate structure skyzer_beyond:moon_outpost` ou `moon_messenger_wreck`. Écartement : ensembles
`moon_outposts` et `moon_wrecks` (datapack).

## Recettes
Les tenues de Fusion se font au réacteur de Fusion et la fusée de rang 5 demande des pièces de Fusion : sans
`fusion.enabled = true`, elles ne sont pas fabricables.
