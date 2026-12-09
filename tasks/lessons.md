# Leçons du dépôt skyzer_beyond

Format : [date] | ce qui a mal tourné | cause | règle pour l'éviter

- [2026-12-09] | `replace('\', '/')` écrit dans un heredoc bash est arrivé en `'\'` dans le .java | le contenu est passé
  par plusieurs couches d'échappement (outil → bash) | écrire le Java avec l'outil Write/Edit, ou éviter les
  antislashs littéraux (`File.separatorChar`).
- [2026-12-09] | `echo stop | ./gradlew runServer` n'a pas arrêté le serveur, il a fallu tuer sa JVM | la tâche de
  lancement de ForgeGradle ne lit pas l'entrée standard par défaut | `standardInput = System.in` sur runServer /
  runGameTestServer (build.gradle) ; à défaut, arrêter **sa** JVM (ligne de commande contenant
  `skyzer_adventure_beyond` et `forgeserveruserdev`), jamais une autre.
