# Refonte des interfaces — plan

**But :** passer toutes les interfaces en jeu dans le cadre commun. **Conception :** `docs/superpowers/specs/2026-12-28-interfaces-design.md`.
**Référence visuelle :** `docs/maquettes/interfaces/`.

## Contraintes
- Minecraft 1.20.1, Forge 47.4.20, pages `mod://skyzer_beyond/` seulement, jamais de HTML construit avec du texte de joueur.
- Actions, charges utiles et droits inchangés. Textes par clés `en_us` + `fr_fr`. Peu de texte, l'image d'abord.
- Une page ne redéfinit ni colonne, ni fiche, ni bouton orange.

## À surveiller
1. Un état qui arrive pendant qu'on tape : le texte et le curseur restent.
2. Objet porté à la souris au-dessus de la page : il ne tombe pas par terre par erreur.
3. Fenêtre redimensionnée écran ouvert : les cases suivent.
4. Aller voir une recette dans JEI et revenir : page et cases intactes.
5. Nom de joueur, d'Équipage ou d'objet très long : coupé, jamais hors du cadre.

## Tâches
- [ ] 1. **Cadre** : `kit/frame.js`, `kit/frame.css`, contrat `docs/INTERFACES.md`, banc d'essai `tools/pages/` (pages servies dans un navigateur avec états d'exemple).
- [ ] 2. **Client** : échelle commune, cases qui suivent la page, relais d'une page à l'autre, retour au menu, bourse et visage pour toutes les pages, HUD caché.
- [ ] 3. **Pilotes** vus en jeu : Équipage (liste), Borne (cases), Coupleur (petit bloc).
- [ ] 4. **Pages du menu Échap** : Chroniques, Domaine, Contrats, Codex, Achats, Étals, Courrier, Connexion.
- [ ] 5. **Commerce et machines** : Comptoir et son éditeur, Étal, terminaux (4), Noyau de Fusion, Équipement spatial, Échange, Corbeille, inventaire d'un joueur.
- [ ] 6. **Petites pages** : destinations, kits, taverne, rumeurs, Panthéon, bienvenue, plaque d'Ordre, parcelle, énigme de la Cité, Vigie, réglages, éditeur des Chroniques.
- [ ] 7. **Entrepôt** : Hub, Panneau, Station, Automate, Sortie, Coupleur, ports, Registre, Tablette.
- [ ] 8. **Essais** : tests, passe complète, tous les écrans vus en jeu à trois tailles, films rejoués, corrections.
- [ ] 9. Vidéo, wiki (captures), ménage.
