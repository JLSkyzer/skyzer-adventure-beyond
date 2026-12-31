# Skyzer Adventure Beyond (`skyzer_beyond`)

Mod Forge **réservé au modpack Skyzer Adventure V2** de Killian : login (Sceau), économie (Éclats, Bornes),
commandes essentials, Comptoir (shop admin) et Messagers (drones), échanges entre joueurs, Chroniques, Contrats,
contenu de monde (ruines, Gardiens, système Skyzer via Ad Astra), spawn protégé, écrans hors jeu, interfaces MCEF.

## À lire avant tout
1. **`CAHIER_DES_CHARGES.md`** : la référence, validée par Killian le 2026-12-09. Tout ce qui y est marqué
   `[décidé]` ne se rediscute pas sans lui ; `[proposé]` = choix de l'agent, modifiable en le signalant.
   Le §0 donne le contexte (pack, serveur, projets de référence, notes BDC utiles), le §19 les jalons
   (ordre libre, socle MCEF dans M0), le §18 les critères d'acceptation.
2. `structures/spawn/CONCEPTION.md` : le spawn **validé**, son `.schem`, ses repères (`reperes.json`).
3. `tasks/lessons.md` et `tasks/todo.md` (à créer à la première session : chantier multi-étapes).

## Plans et contrats
- `docs/superpowers/plans/` : un plan par jalon, exécutable tel quel (index : `README.md` du dossier). Ne pas
  re-planifier le cahier actuel : exécuter le plan du jalon, tâche par tâche, dans l'ordre de ses dépendances.
- `docs/ARCHITECTURE.md` : contrats communs (paquets, noms, signatures). `docs/LANCER.md` : compiler, tester, lancer.

## Stack
- Minecraft **1.20.1**, Forge **47.4.20** (version du pack, ne pas compiler contre plus récent), Java 17,
  mappings `official`, ForgeGradle 6, `org.gradle.daemon=false`.
- `mod_id` `skyzer_beyond`, package `fr.eriniumgroup.skyzer`. Deux jars : le mod + le jar de service
  `skyzer_beyond-earlywindow` (écran de chargement, §13).
- Dépendances (détail et coordonnées Maven au §2.1) : Erinium Rank Renewed 1.0.1 (obligatoire),
  Erinium MCEF 1.1.0 (`erinium_mcef`, client, obligatoire ; notre fork, source `M:\srv\projet\erinium-mcef`), Ad Astra 1.15.21, Botania, Create 6.0.8, Curios 5.14.1 (obligatoires),
  OC2R (optionnelle, chargée derrière `ModList.get().isLoaded`).
- **Ad Astra est épinglé en 1.15.21** : les mixins des emplacements de combinaison spatiale ciblent ses
  classes internes.

## Chemins
| Quoi | Où |
|---|---|
| Instance du pack | `C:\Users\killi\curseforge\minecraft\Instances\Skyzer Adventure V2` (son `CLAUDE.md`, ses `docs/`) |
| Lore et DA (palette, formes, typo, GUI) | `<instance>\docs\LORE_ET_DA.md` |
| Registres du pack (blocs, items, entités, tags, recettes) | `<instance>\.pourclaude\dumpcontent\<modid>\*.json` |
| Assets de rendu de tous les blocs du pack | `<instance>\.pourclaude\assets_blocs\` (`index.json`, `LISEZMOI.md`) |
| Erinium Rank Renewed (modifiable, voir §0.2 bis) | `D:\Mods Minecraft\erinium_rank_renewed` (suivre son propre `CLAUDE.md`) |
| Référence MCEF, écran de chargement, F3 | `D:\Mods Minecraft\OneForAllSurvival` |

## Règles propres au projet
- **Langue** : échanges, docs et commits en français ; tout texte en jeu par clés `en_us.json` + `fr_fr.json`.
- **Interfaces** : tous les écrans passent par MCEF (§14 bis) ; pages locales `mod://skyzer_beyond/` seulement ;
  jamais de script construit par concaténation de texte joueur ; aucune décision de sécurité côté client.
- **Structures** : toutes en `.schem` Sponge, lecteur maison. WorldEdit est GPL v3 : le lire, **ne pas le copier**.
  Les autres structures sont à concevoir par l'agent, avec les blocs des mods du pack si besoin, et un
  **aperçu 3D validé par Killian avant intégration** (les outils de `structures/spawn/outils/` le font :
  `rendu.py` écrit le `.schem` et un GLB texturé, `viewer_template.html` l'affiche).
- **Spawn** : ne pas le redessiner. Une retouche passe par `structures/spawn/outils/spawn_gen.py` et une
  nouvelle validation de Killian. Les **Étals ne vont jamais au spawn**.
- **Jamais commiter** : les assets extraits des mods (`assets_blocs`, l'atlas, `apercu_spawn.html` qui embarque
  leurs textures — déjà dans `.gitignore`), jars, secrets, saves, logs.
- Données en transit (Messagers, trade, courrier) : dans une `SavedData` et nulle part ailleurs ; opérations
  argent + objets atomiques (§5.5). Argent en `long` de centimes.
- Pas de chargement forcé de chunks pour les Messagers : vols simulés côté serveur (§7).

## Vérifier et lancer
- Compiler ne suffit pas : `runServer` (et `runClient` pour tout ce qui s'affiche) avant de dire « ça marche ».
- **Tout lancement de Minecraft** (client, serveur, GameTests, capture), **tout build et tout test** passe par le lanceur
  commun `D:\verrou-minecraft\lancer-minecraft.ps1` (`-Build` pour un build ou des tests), heure de fin annoncée pour un
  essai long. Jamais d'écriture à la main dans les fichiers du verrou. Règles complètes, qui font foi :
  `D:\verrou-minecraft\REGLES.md` ; exemples dans `docs/LANCER.md`.
- Base de connaissances `D:\BDC` : la consulter avant de deviner une API Forge 47 (liste des notes utiles au §0.4
  du cahier) ; y verser la forme générale des pièges rencontrés.

## Git
- Branche `master`, dépôt **public** `https://github.com/JLSkyzer/skyzer-adventure-beyond` (remote `origin`) :
  pousser après chaque étape vérifiée. Dépôt public : jamais de secret, ni d'asset extrait d'un autre mod.
- Commits petits, en français, seulement les fichiers qu'on a modifiés (`git status` avant).
