# Suivi — Skyzer Adventure Beyond

Plans d'exécution : `docs/superpowers/plans/` (index et règles : `docs/superpowers/plans/README.md`).
Contrat commun : `docs/ARCHITECTURE.md`. Lancer Minecraft : `docs/LANCER.md` (verrou obligatoire).

## Exécution autonome — à lire avant de commencer
1. Exécuter les plans **dans l'ordre ci-dessous**, tâche par tâche. Ne pas re-planifier ; un vrai défaut de plan
   se corrige dans le plan (petit commit séparé), avec une ligne dans `tasks/lessons.md`.
2. Commit puis `git push origin master` après chaque tâche vérifiée (fichiers de la tâche seulement).
3. Une validation de Killian (visuel, structure, musique, police, décision) **ne bloque pas le reste** : poser le
   provisoire prévu par le plan, cocher la tâche « en attente de validation » ci-dessous, passer à la suite.
4. Jamais toucher l'instance du pack de Killian ; les essais « pack complet » se font sur une copie.
5. Tout lancement de Minecraft : verrou `C:\Users\killi\.claude\lancement-minecraft.txt` + file, heure de fin, rappel.
6. Tenir cette page à jour : cocher, noter les preuves courtes, les attentes de Killian et les écarts.

## État
- [x] Espace de travail Forge 47.4.20 (ForgeGradle 6, MixinGradle, MixinExtras, MCEF, jar earlywindow, JUnit,
      GameTests, dépendances exactes du pack) — build vert, chaîne des mixins prouvée en jeu par une sonde temporaire (refmap, application au runServer), retirée ensuite.
- [x] Plans M0a → M17 rédigés, audités contre le cahier (§0-§20, critères 1-58) et réconciliés (commit 0b7c151).

## Jalons, dans l'ordre d'exécution
- [ ] 1. M0a Socle serveur
- [ ] 2. M0b Socle MCEF
- [ ] 3. M1 Sceau
- [ ] 4. M2 Économie
- [ ] 5. M3 Commandes
- [ ] 6. M12bis .schem, spawn, zones (Tâche 28 : en attente de M8)
- [ ] 7. M4 Comptoir + Messagers manuels
- [ ] 8. M5 Automatisation + marché vivant
- [ ] 9. M7 Chroniques
- [ ] 10. M6 Échanges (Tâche 15 : en attente de M8)
- [ ] 11. M8 Contrats + Ordres
- [ ] 12. M9 Codex + connexion
- [ ] 13. M10 Écrans hors jeu (Tâche 16 « Intégration au pack » : chaque action sur l'accord de Killian)
- [ ] 14. M11 Vigie
- [ ] 15. M12 Journal des actions
- [ ] 16. M13 Ressources, Ruines, Sentinelles
- [ ] 17. M15 Gardiens, Fusion, reliques
- [ ] 18. M14 Faune, montures, mini-boss
- [ ] 19. M16 Espace
- [ ] 20. M17 Cité Figée
- [ ] Après M8 : M6 Tâche 15 et M12bis Tâche 28 (avatar et cadre de profil) ; `/skz spawn regenerate` ou monde neuf.

## En attente de Killian
- Décision M3 : cohérence des nœuds de commande avec Erinium (« Décision [à toi] »).
- Choix [proposé] à confirmer : données sous `<monde>/skyzer_beyond/` (M0a E12) ; rareté → difficulté des contrats
  (M8) ; Perle d'apnée obtenable par la Fusion (M17) ; contrats de la Cité débloqués dès l'arrivée dans le système,
  orbites comprises (M17).
- Validations listées dans `docs/superpowers/plans/README.md` (« Validations de Killian attendues »).
