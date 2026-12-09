# Leçons du dépôt skyzer_beyond

Format : [date] | ce qui a mal tourné | cause | règle pour l'éviter

- [2026-12-09] | `replace('\', '/')` écrit dans un heredoc bash est arrivé en `'\'` dans le .java | le contenu est passé
  par plusieurs couches d'échappement (outil → bash) | écrire le Java avec l'outil Write/Edit, ou éviter les
  antislashs littéraux (`File.separatorChar`).
- [2026-12-09] | `echo stop | ./gradlew runServer` n'a pas arrêté le serveur, il a fallu tuer sa JVM | la tâche de
  lancement de ForgeGradle ne lit pas l'entrée standard par défaut | `standardInput = System.in` sur runServer /
  runGameTestServer (build.gradle) ; à défaut, arrêter **sa** JVM (ligne de commande contenant
  `skyzer_adventure_beyond` et `forgeserveruserdev`), jamais une autre.
- [2026-12-09] | Film : le démontage « clic gauche accroupi » ne partait pas | Forge ne déclenche `LeftClickBlock` START
  qu'au premier clic sur une cible ; un clic **maintenu** n'envoie ensuite que `CLIENT_HOLD` | un geste de joueur
  « maintenir » se gère sur START **et** CLIENT_HOLD (limité côté client) ; ne jamais ne tester que START.
- [2026-12-09] | Film : un clic maintenu par l'automate continuait après la disparition du bloc et cassait le support |
  l'automate n'avait pas relâché | un scénario relâche le clic dès que sa condition est atteinte.
- [2026-12-09] | Film : le client se connectait à un serveur zombie d'un essai précédent (port 25565 occupé) | le « stop »
  arrivait avec un BOM (U+FEFF) par l'entrée standard redirigée de PowerShell, donc jamais exécuté | écrire « 
stop
 »
  en octets sur `StandardInput.BaseStream` ; le script film.ps1 tue ses propres JVM (critère : dossier du projet dans la
  ligne de commande) avant et après.
- [2026-12-09] | Deux `gradlew` lancés en même temps sur le même dossier ont verrouillé un fichier (« un autre processus
  en a verrouillé une partie ») | une tâche de fond précédente tournait encore | vérifier qu'aucune JVM du projet ne
  tourne avant de lancer (même commande de nettoyage que film.ps1).
- [2026-12-09] | `cmd /c gradlew.bat …` : « n'est pas reconnu » depuis Process.Start | chemin relatif non résolu | passer le
  chemin complet entre guillemets, la ligne entière entre guillemets pour `cmd /c`.
[2026-12-09] | NPE à la négociation Forge (Erinium `playerData`) | en mode hors ligne `GameProfile.getId()` est null pendant `PlayerNegotiationEvent` | calculer `UUIDUtil.createOfflinePlayerUUID(nom)` avant tout appel qui indexe par UUID.
[2026-12-09] | Touches du film sans effet dans la page MCEF (Tab, Entrée) | `keyPressed(key, 0, 0)` : MCEF a besoin du scancode | passer `GLFW.glfwGetKeyScancode(key)` ; ne pas conclure que la touche est perdue.
[2026-12-09] | Écran de connexion vu comme « échec » par le film | limite d'étape 45 s < délai Sceau 60 s | limite d'étape 90 s ; les films de connexion démarrent à la phase CONNEXION (`FilmScenario.login()`).
[2026-12-09] | test du plan M2 T2 faux (116 510 cts décomposé sans le 50 ⟡) | arithmétique du plan non vérifiée | recalculer à la main les valeurs attendues d'un plan avant de les copier.
[2026-12-09] | j'ai écrasé le verrou d'une autre session (lu la ligne, écrit la mienne) | cat et écriture dans deux commandes, sans condition | prendre le verrou par un seul test conditionnel : [ -s fichier ] => s'inscrire en file, sinon écrire.

[2026-12-09] | GameTests M3 : tous les tests d'économie cassés d'un coup | le kit de départ (écouteur de `SceauAuthenticatedEvent`, publié aussi quand le Sceau est inactif) donnait pain et 10,00 ⟡ à chaque joueur d'essai | tout système qui agit « à l'entrée réelle » doit pouvoir être coupé dans les joueurs d'essai (`TestPlayers.starterKit`), sinon il fausse les soldes et inventaires de tous les tests.
[2026-12-09] | Test de délai de mute (1 s) qui ne passait pas en GameTest | les ticks du serveur de GameTests ne sont pas calés sur l'horloge murale | pour une durée en millisecondes, attendre en temps réel (sleep court) ou injecter l'horloge ; ne jamais convertir des ticks de test en secondes.
[2026-12-09] | `EssentialsConfig.ENABLED.get()` plantait à `RegisterCommandsEvent` (« Cannot get config value before config is loaded ») | sur serveur dédié la config serveur n'est pas encore chargée à l'enregistrement des commandes | lire la config dans l'exécution des commandes, ou capturer `IllegalStateException` avec une valeur par défaut.
[2026-12-09] | Téléportation d'essai annulée « parce que le joueur a bougé » | le joueur fictif tombait d'un bloc juste après son placement (tolérance verticale dépassée) | laisser le joueur d'essai se poser (15 ticks) avant de démarrer un test sensible au mouvement.
[2026-12-09] | `p.hurt(...)` renvoyait faux sur un joueur d'essai | protections/invulnérabilité de joueur fraîchement connecté | pour tester la réaction à un coup, poster directement `LivingHurtEvent` ; le vrai coup se vérifie en jeu.
[2026-12-09] | Killian a trouvé à la main : grille de cases désalignée, bouton Déposer pas aligné sur la case, filet de titre traversant la grille (corbeille), panneau latéral translucide, panneau sur icônes HUD | j'avais regardé les films en entier sans zoomer ni analyser ; tailles de page en px CSS fixes au lieu de dériver de `18 × k` ; zoom CSS qui multiplie left/top | avant tout envoi : recadrer chaque écran, vérifier axes/alignements/chevauchements/transparence/collisions à deux tailles ; fournir la taille de case (`layout.cell`) et ne jamais coder de px en dur dans les pages hybrides ; diviser les positions par le zoom CSS.
[2026-12-09] | Alignements récurrents des écrans hybrides (grille décalée, bouton hors axe, panneau sur HUD) | chaque page recalculait seule ses positions en px ; cellule de case (18) ≠ origine de l'objet (16) | `Kit.place` : mise en page déclarative en unités d'interface (`data-at`, `data-anchor`, `data-kit=side`), voir `docs/GUI_KIT.md` ; toute nouvelle page hybride passe par là, aucun px en dur.
[2026-12-09] | Run de GameTests planté (`ClassNotFoundException` d'une classe du mod) | j'ai lancé `./gradlew compileJava test` pendant que `runGameTestServer` tournait : Gradle réécrit `build/classes` et le serveur en cours perd ses classes | pendant un lancement de GameTests (ou de tout client/serveur du dev), ne lancer AUCUN Gradle ; éditer sans compiler, ou attendre la fin.
[2026-12-09] | `@Inject(method = "tryCatchFire")` refusé à la compilation (« Unable to locate obfuscation mapping ») | `FireBlock.tryCatchFire(Level, BlockPos, int, RandomSource, int, Direction)` est ajoutée par Forge : absente de la table de remappage officielle | pour une méthode ajoutée par Forge, `remap = false` ; vérifier avec `javap -p -s` et `build/createSrgToMcp/output.srg`.
[2026-12-09] | `WebResourcesTest.clesCouvertesParLesPrefixesDeLEcran` en échec | `WebScreens.declare(SCREEN, …)` : le test lit les sources et exige des arguments littéraux | toujours `WebScreens.declare("id", "préfixe.")` avec des chaînes littérales.
[2026-12-09] | Codecs dépendant des registres impossibles à tester en JUnit | JUnit n'amorce pas Minecraft (`Bootstrap`, `Registries`, `ResourceKey`) | tester les codecs à registres en GameTest ; garder en JUnit la logique pure (positions, entiers, chaînes).
[2026-12-09] | GameTests de zones qui échouent au hasard (TNT, Blaze, onde de répulsion) | les `@GameTest` sans `batch` tournent tous en parallèle ; mes plateformes de 25 × 25 à y = 150 se chevauchent (modèle 3×3×3 espacé de quelques blocs) et le `nettoyer` d'un test efface la scène du voisin | tout test qui écrit au-delà de son modèle reçoit un `batch` unique (un lot = exécution séquentielle)
[2026-12-09] | Réaction de la Sentinelle jamais déclenchée (`repelCount` = 0) | `lastRepelTick = Long.MIN_VALUE` puis `now - lastRepelTick < 20` : la soustraction déborde et donne un négatif | initialiser un « dernier instant » à `-1000` (ou comparer avec `now < last + n`), jamais à `Long.MIN_VALUE`
[2026-12-09] | Une arche (`entityInside`) ne s'ouvre pas en GameTest avec un faux joueur téléporté | `entityInside` est appelé par `Entity.move`/`checkInsideBlocks`, pas par `teleportTo` | appeler `p.move(MoverType.SELF, Vec3.ZERO)` après la téléportation
[2026-12-09] | Recherche d'emplacement du spawn : 150 s par monde normal | chaque candidat évaluait finement des centaines de points (≈ 1,5 ms l'appel au générateur) | chercher en deux étages (grossier sans structure, puis fin seulement si le grossier passe), plafonner les évaluations fines, sonder les structures par chunk avec cache, élargir une fois si rien de valable
[2026-12-09] | `/skz spawn check` annonçait des centaines de marches et des milliers de vides sur des sites corrects | le contrôle comptait arbres (heightmap), murs de la structure, lisière raccordée au terrain naturel, et du « vide » sous les cases hors emprise ou sous le plancher du monde | mesurer le sol sous la végétation, la distance réelle à l'emprise (masque), et ne juger que la couronne intérieure ; vérifier l'outil de mesure avant de soupçonner le code mesuré
[2026-12-09] | Run de vérification qui attendait le verrou pour rien | une ligne périmée de ma propre file (essai arrêté) bloquait « en tête de file » | retirer sa ligne de la file quand on arrête un lancement ; une réservation de créneau négociée avec l'autre session (accord écrit, heure de fin, libération anticipée) tient dans la règle du verrou
[2026-12-09] | `Codec.longRange` introuvable (1.20.1) ; regex `"\p{M}"` écrite par heredoc refusée (« illegal escape ») | DFU de 1.20.1 n'a que `intRange`/`floatRange`/`doubleRange` ; les antislashs passent mal par bash | pour un long borné : `Codec.LONG.comapFlatMap` ; regex avec antislash : outil Edit/Write, jamais un heredoc.

[2026-12-09] | Écrans MCEF du Comptoir et de l'éditeur : plusieurs pièges de rendu et de test | (1) `#panel .kit-title` n'existe que dans borne.css : une nouvelle page doit définir ses propres règles ; (2) `WebResourcesTest` extrait les clés par regex `Kit.t('...'` / `data-i18n` : une clé composée doit venir d'une variable (préfixe + valeur), et ses valeurs possibles se testent à part (CatalogPageKeysTest) ; (3) pas de `<select>` (popups OSR de MCEF) : boutons cycliques ; (4) pas de `<` `>` en dur dans le HTML (aucunTexteEnDur) : poser les glyphes depuis le JS ; (5) un composant partagé (html/catalog) n'est pas un écran : l'ajouter aux préfixes autorisés de WebResourcesTest | Règle : avant d'écrire une page, lire WebResourcesTest ; vérifier le rendu dans le navigateur avec un harnais (Kit simulé) avant de lancer Minecraft.
[2026-12-09] | SavedData lu hors du thread serveur au chargement d'un BlockEntity | `onLoad` peut s'exécuter hors thread serveur | Règle : si le thread courant n'est pas celui du serveur, passer par `server.execute(...)` avant de toucher SkyzerData.
