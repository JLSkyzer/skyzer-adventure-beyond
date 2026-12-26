# Spawn « Le Seuil des Éveillés » — validé par Killian le 2026-12-09

Révision du même jour : le Marché aux 18 Étals est retiré (décision de Killian : **les Étals sont aux bases
des joueurs, jamais au spawn**), remplacé par la **Taverne des Éveillés** (salle commune, comptoir, mezzanine, terrasse) et des maisons.

Fichier : `spawn_seuil_des_eveilles.schem` (Sponge v2, DataVersion 3465 = 1.20.1), 133 × 54 × 133.
- `Offset` = (-66, -6, -66) : le centre de la place est en (0, 0) du schematic, **le sol du spawn est
  en y = 0** (on marche en y = 1), les fondations descendent jusqu'à y = -6. Métadonnée `SkyzerSolY` = 6
  (index de la couche du sol dans le volume).
- `minecraft:structure_void` = « ne rien poser » (hors de l'octogone). `minecraft:air` = dégager le
  terrain (dans l'emprise, au-dessus du sol). Le lecteur du mod doit respecter cette distinction.
- Aucune block entity enregistrée : coffres, tonneaux, pupitres sont recréés vides par le jeu.
- **Ne pas redessiner.** Les retouches passent par `outils/spawn_gen.py` puis une nouvelle validation de Killian.

## Repères (`reperes.json`)
Les blocs du mod n'existaient pas encore : leur emplacement est tenu par une **pierre d'aimant (lodestone)**
dans le `.schem`. À la pose, le mod remplace chaque lodestone listée dans `reperes.json` par le bloc indiqué
(coordonnées relatives au centre (0, 0), sol y = 0). Repères sans lodestone : `plaque_ordre` (contre l'obélisque),
`pupitre_accueil` (à la place des piliers de la porte sud), `pantheon` (le mur), `point_apparition` (plaque de
pression), `arche_voyage` (le portail est le vide de l'arche), `pylone` (le pied de la flèche), `sentinelle`
(remplace la statue de blocs).

| Repère | Nb | Rôle |
|---|---|---|
| `point_apparition` | 1 | point de réapparition du monde (0, 1, 10), regard vers le nord (Pylône) |
| `skyzer_beyond:comptoir` | 1 | Comptoir, sous la coupole, avenue nord |
| `skyzer_beyond:borne` | 4 | Bornes autour du Comptoir |
| `skyzer_beyond:tableau_contrats` | 2 | dans le Hall des Ordres et sur la place |
| `skyzer_beyond:plaque_ordre` | 3 | pied des obélisques Sève / Engrenage / Étoiles |
| `skyzer_beyond:pantheon` | 1 | mur des classements face à la place |
| `skyzer_beyond:autel_recompenses` | 1 | sanctuaire des Jardins de la Sève |
| `skyzer_beyond:terminal_commande` | 1 | aire d'atterrissage des Messagers (Atelier) |
| `skyzer_beyond:relais_postal` | 1 | Relais postal |
| `skyzer_beyond:presentoir_kits` | 1 | pavillon des kits (Atelier) |
| `skyzer_beyond:arche_voyage` | 2 | arches de voyage, porte sud |
| `skyzer_beyond:pupitre_accueil` | 2 | porte sud (anciens panneaux Règles / Infos) |
| `skyzer_beyond:pylone` | 1 | Pylône central rendu actif (§14 quater du cahier) |
| `skyzer_beyond:aubergiste` | 1 | PNJ derrière le comptoir de la Taverne (lodestone) |
| `skyzer_beyond:tableau_rumeurs` | 1 | mur sud intérieur de la Taverne (lodestone) |
| `skyzer_beyond:enseigne_taverne` | 1 | façade est de la Taverne (décor à créer, sans lodestone) |
| `musique_taverne` | 1 | jukebox : source de la musique d'ambiance |
| `skyzer_beyond:sentinelle` | 4 | entités qui remplacent les statues des portes est et ouest |

## Vérifier
`python -I outils/verif.py` : rien ne flotte (hors Pylône), aucune lanterne ni pot sans support, chaque panneau a son mur
et son devant libre. Doit dire « 0 défaut(s) » avant toute régénération. Un repère mural porte son côté (`facing`) dans
`reperes.json` ; sans lui, le mod tourne le bloc vers la place. Dans un monde déjà créé : `/skz spawn regenerate`.

Retouche du 2026-12-26 (demande de Killian) : plaques contre les obélisques, statues de blocs retirées sous les Sentinelles,
maisons refaites (vraies portes, meubles, étage), arc de la porte sud, flèches des tours et coupole raccordées, panneaux au mur.

## Quartiers
Place centrale (Pylône à planète annelée, 3 obélisques d'Ordre, fontaine, douves), avenues pavées en croix,
enceinte octogonale (pierre, 10 tours, 4 portes dont la grande porte sud), Comptoir (nord), Taverne des Éveillés et maisons (nord-ouest),
Hall des Ordres à colombages (nord-est), Jardins de la Sève (sud-est), Atelier de l'Engrenage (sud-ouest),
Porte des Voyageurs avec waystone (sud), Sentinelles géantes (portes est et ouest), maisons.

## Mods utilisés dans le schematic
create (casings, roue à eau), botania (livingrock, fleurs mystiques), waystones, blocksyouneed_luna (auvents).
Les rendre dépendances obligatoires, ou prévoir le bloc de repli (§14 quater du cahier).

## Régénérer
`outils/` : `spawn_gen.py` (la conception, bloc par bloc), `rendu.py` (écrit le `.schem` + un GLB texturé à
partir de `.pourclaude/assets_blocs` du pack), `viewer_template.html` (aperçu three.js).
```
python -I outils/rendu.py "<instance>/.pourclaude/assets_blocs" sortie
```
puis injecter `spawn.glb` (base64) et `reperes.json` dans le gabarit pour obtenir `apercu_spawn.html`.
