# Compiler, tester, lancer

## Sans Minecraft (libre, à tout moment)
| Commande | Effet |
|---|---|
| `./gradlew build` | compile le mod et le jar earlywindow, JUnit, `IsolationTest`, `reobfJar` |
| `./gradlew test --tests '<Classe>'` | un test JUnit |
| `./gradlew compileJava` | compilation seule (rapide) |

## Avec Minecraft : **verrou obligatoire**
Plusieurs sessions, et d'autres IA, partagent ce PC et le mini PC. Le verrou est commun, dans `D:\verrou-minecraft` ; ses règles
complètes, qui font foi, sont dans `D:\verrou-minecraft\REGLES.md`. Résumé :
1. Toujours passer par le lanceur, pour le jeu comme pour un build ou des tests (`-Build`). Il prend la place et la rend tout seul :

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "D:\verrou-minecraft\lancer-minecraft.ps1" -Projet skyzer_beyond -Dossier "D:\Mods Minecraft\skyzer_adventure_beyond" -Commande ".\gradlew.bat runGameTestServer"
```

2. `-Sensible` pour un film, une capture ou une mesure ; `-Machine minipc` et un dossier en `C:\...` pour le mini PC.
3. Code 75 : pas de place. Attendre en arrière-plan et prévenir la session qui la tient.
4. Ne jamais écrire dans les fichiers du verrou à la main, ni arrêter le lancement d'un autre projet.
5. Essai long : annoncer une heure de fin et vérifier à cette heure qu'il avance.

Un sous-agent qui lance Minecraft reçoit cette procédure dans son brief.

## Lancements
| Commande | Dossier | Usage |
|---|---|---|
| `./gradlew runServer` | `run-server/` | serveur dédié (taper `stop` ou fermer pour arrêter). Pour le Sceau : `online-mode=false` dans `run-server/server.properties` |
| `./gradlew runClient [-Ppseudo=Steve]` | `run/` | client ; Erinium MCEF et Chromium (copié de `EriniumRoleplay\build\mcef-libraries`, sinon de l'instance du pack) chargés automatiquement |
| `./gradlew runClient2 [-Ppseudo2=Dev2]` | `run-client2/` | second joueur (trade, PvP, Sceau) |
| `./gradlew runGameTestServer` | `run-gametest/` | GameTests du mod puis arrêt ; code de sortie = nombre d'échecs |
| `./gradlew runGameTestServer -Pessais=crew,domain` | | seulement les essais dont le lot ou le nom contient un de ces mots |
| `./gradlew runData` | `run-data/` | générateurs de données → `src/generated/resources` |
| `-PsansOptionnels` | | sans JEI ni les autres mods optionnels : preuve que le mod démarre sans ses dépendances optionnelles |
| `-PwithOc2r` | | ajoute OC2R (périphérique des terminaux) |
| `-PjvmXmx=4G` | | plafond du tas du jeu |
| `./gradlew installEarlyWindow` | | copie le jar de l'écran de chargement dans `run/mods` (essais du §13) |
| `-PsansEarlyWindow` | | retire le jar earlywindow de `run/mods` mais laisse `fml.toml` le nommer : essai du repli (le mod répare `fml.toml` pour le lancement suivant) |
| `-PearlyWindowFail=init` ou `render` | | force l'échec de la fenêtre Skyzer : repli sur celle de Forge |
| `./gradlew earlywindowTest` | | tests du jar de service (aussi lancés par `test`) |

Premier lancement d'un dossier : accepter l'EULA (`eula=true` dans `run-server/eula.txt`, idem `run-gametest/`).

## Preuves attendues
- `runServer` : `Done (…)!` dans la console, aucune erreur ni exception venant de `fr.eriniumgroup.skyzer`.
- Copier les extraits de log qui prouvent un critère du §18 dans le rapport de fin de tâche.
- Le pack complet (323 mods) : copier `build/libs/skyzer_beyond-<ver>.jar` (et le jar earlywindow) dans une
  **copie** de l'instance, jamais dans l'instance de Killian sans son accord.

## Le client du pack sur le mini PC
Une session SSH n'a pas de bureau : la fenêtre s'ouvre par une tâche planifiée dans la session ouverte. `tools/pack/client-distant.ps1` s'en
charge, attend la fin du jeu et rend son code. Il se lance **par le lanceur partagé**, depuis le PC fixe :

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "D:\verrou-minecraft\lancer-minecraft.ps1" -Sensible -Projet skyzer_beyond -Machine minipc -Dossier "C:\srv\projet\skyzer_adventure_beyond" -Commande "powershell -NoProfile -ExecutionPolicy Bypass -File tools\pack\client-distant.ps1 C:\srv\projet\skyzer-pack-test\client --xmx 10G -Dskyzer.film=<film>"
```

- Il lui faut `C:\srv\projet\skyzer-pack-test\client` (la copie du pack) et `...\install` (`libraries`, `assets`, `versions` de l'installation CurseForge,
  jamais les comptes).
- **10 Go de mémoire** : avec 8, le pack complet s'est arrêté au bout de dix minutes, mémoire pleine (constaté le 27/12/2026).
## Installer dans le vrai pack

Seulement avec l'accord de Killian, jeu et CurseForge fermés, après une sauvegarde hors de `Instances`.

- Quatre jars dans `mods` : `skyzer_beyond`, `skyzer_beyond-earlywindow`, `skyzer_beyond-mcef-bridge` (tous dans `build/libs` après
  `build`) et `erinium_mcef` 1.1.1 ou plus. Jamais le jar `-essais`.
- **Le MCEF officiel (`mcef-forge-…`) doit sortir de `mods`** : les deux embarquent `org.cef`, le jeu refuse de démarrer avec les deux.
  Le pont (`src/mcefbridge`, id `mcef`) répond à sa place et sert WebDisplays avec Erinium MCEF.
- `mods/mcef-libraries` doit être celui d'Erinium MCEF, et `skip-download=true` dans `config/mcef/mcef.properties`.
- Essai du pont : film `interfaces-webdisplays` (vrai écran WebDisplays, page d'Internet, Borne par-dessus, écran cassé, écran resté
  allumé à la fermeture du jeu). À refaire à chaque nouvelle version d'Erinium MCEF ou de WebDisplays.
- Défauts connus, étrangers au pont : Stellarity remplace le shader `position_tex_color` et tourne toute image non carrée dessinée dans
  le monde, dont les écrans WebDisplays ; WebDisplays laisse vivre la page d'un écran cassé.
