# M19 — Banc d'essai : FTB Chunks, puis nos Domaines

Joué le 2026-12-26 par `gametest/domain/BenchGameTests` (`bash build/gt.sh domain_bench`), avec FTB Chunks 2001.3.9 et nos Domaines côte à côte.
Chaque cas : un **étranger** tente depuis dehors, puis le **propriétaire** fait la même chose chez lui (témoin : il doit réussir).
Règle de passage (E10) : nos Domaines arrêtent tout ce que FTB Chunks arrête, et les cas d'E5.2 et E5.3 en plus.

## Jeu de base

| Cas | Domaines : étranger | Domaines : propriétaire | FTB Chunks : étranger | FTB Chunks : propriétaire |
|---|---|---|---|---|
| casser un bloc | bloqué | réussit | bloqué | réussit |
| poser un bloc | bloqué | réussit | bloqué | réussit |
| poser depuis dehors, contre la frontière | bloqué | réussit | bloqué | réussit |
| vider un seau | bloqué | réussit | bloqué | réussit |
| remplir un seau | bloqué | réussit | bloqué | réussit |
| piétiner une culture | bloqué | réussit | bloqué | réussit |
| récolter une culture | bloqué | réussit | bloqué | réussit |
| ouvrir un coffre | bloqué | réussit | bloqué | réussit |
| tirer un levier | bloqué | réussit | bloqué | réussit |
| ouvrir une porte | bloqué | réussit | bloqué | réussit |
| allumer un feu | bloqué | réussit | bloqué | réussit |
| poudre d'os | bloqué | réussit | bloqué | réussit |
| écorcer à la hache | bloqué | réussit | bloqué | réussit |
| poser un support d'armure | bloqué | réussit | bloqué | réussit |
| tondre un mouton | bloqué | réussit | bloqué | réussit |
| nommer une bête | bloqué | réussit | bloqué | réussit |
| mettre en laisse | bloqué | réussit | bloqué | réussit |
| ouvrir un wagon-coffre | bloqué | réussit | bloqué | réussit |
| frapper une vache | bloqué | réussit | **passe** | réussit |
| casser un support d'armure | bloqué | réussit | **passe** | réussit |
| vider un cadre | bloqué | réussit | bloqué | réussit |
| flèche sur une vache | bloqué | réussit | **passe** | réussit |
| flèche enflammée sur une TNT | bloqué | réussit | **passe** | réussit |
| potion jetable | bloqué | réussit | **passe** | réussit |
| explosion provoquée par un joueur | bloqué | réussit | bloqué | **bloqué** |
| TNT sans auteur | bloqué | réussit | bloqué | **bloqué** |
| wagon de TNT | bloqué | réussit | bloqué | **bloqué** |
| creeper | bloqué | sans objet | bloqué | sans objet |
| piston | bloqué | réussit | bloqué | réussit |
| piston collant qui tire | bloqué | réussit | bloqué | réussit |
| piston et bloc de slime | bloqué | réussit | bloqué | réussit |
| eau venue de dehors | bloqué | réussit | **passe** | réussit |
| feu venu de dehors | bloqué | réussit | **passe** | réussit |
| entonnoir qui pousse | bloqué | réussit | **passe** | réussit |
| dropper | bloqué | réussit | **passe** | réussit |
| distributeur et seau de lave | bloqué | réussit | **passe** | réussit |
| wagon-entonnoir sous un coffre | bloqué | réussit | **passe** | réussit |
| entonnoir posé contre un coffre | bloqué | réussit | **passe** | réussit |
| sable projeté | bloqué | réussit | **passe** | réussit |
| faux joueur sans nom | bloqué | réussit | bloqué | **bloqué** |
| faux joueur au nom d'un joueur | bloqué | réussit | bloqué | réussit |

## Create

| Cas | Domaines : étranger | Domaines : propriétaire | FTB Chunks : étranger | FTB Chunks : propriétaire |
|---|---|---|---|---|
| Create : foreuse | bloqué | réussit | **passe** | réussit |
| Create : scie sur un arbre à cheval | bloqué | réussit | **passe** | réussit |
| Create : foreuse sur un engin | bloqué | réussit | **passe** | réussit |
| Create : engin démonté chez le voisin | bloqué | réussit | **passe** | réussit |
| Create : piston mécanique | bloqué | réussit | **passe** | réussit |
| Create : bras mécanique | bloqué | réussit | **passe** | réussit |
| Create : tuyau ouvert | bloqué | réussit | **passe** | réussit |
| Create : déployeur | bloqué | réussit | bloqué | **bloqué** |
| Create : entonnoir sur un coffre | bloqué | réussit | **passe** | réussit |

## Botania

| Cas | Domaines : étranger | Domaines : propriétaire | FTB Chunks : étranger | FTB Chunks : propriétaire |
|---|---|---|---|---|
| Botania : lentille de perçage | bloqué | réussit | **passe** | réussit |
| Botania : lentille de feu | bloqué | réussit | **passe** | réussit |
| Botania : bâton de permutation | bloqué | réussit | **passe** | réussit |
| Botania : bâton de terraformation | bloqué | réussit | **passe** | réussit |
| Botania : cor de la nature | bloqué | réussit | **passe** | réussit |
| Botania : Hopperhock | bloqué | réussit | **passe** | réussit |
| Botania : Orechid | bloqué | réussit | **passe** | **bloqué** |

## Mods qui ne sont pas dans l'environnement de développement

Leurs ponts ne s'essaient que sur une copie du pack. Fait le 2026-12-26 : 95 ponts sur 95 accrochés, et le même banc rejoué dans le pack
sans FTB, 0 trou (`m21-pack-sans-ftb.md`). InsaneLib, présent dans le pack, y laissait d'abord passer le sable projeté : corrigé.
Le même jour, avec la garde des créatures : 150 accroches sur 150.

Leurs armes, outils et machines, joués un à un sur la copie du pack (`gametest/domain/BenchPack`) :

| Cas | Domaines : étranger | Domaines : propriétaire |
|---|---|---|
| TaCZ : balle sur une vache | bloqué | réussit |
| TaCZ : balle dans une vitre | bloqué | réussit |
| TaCZ : roquette | bloqué | réussit |
| Construction Wand : rangée prolongée | bloqué | réussit |
| Building Gadgets : construire | bloqué | réussit |
| Building Gadgets : échanger | bloqué | réussit |
| Building Gadgets : détruire | bloqué | réussit |
| Building Gadgets : annuler une destruction | bloqué | réussit |
| FTB Ultimine : rangée cassée d'un coup | bloqué | réussit |
| Apotheosis : casse en rayon | bloqué | réussit |
| Mekanism : mineur numérique | bloqué | réussit |
| Create Big Cannons : obus explosif | bloqué | réussit |
| SecurityCraft : mine (témoin hors du Domaine) | bloqué | réussit |
| Supplementaries : lumisène qui coule | bloqué | réussit |
| Born in Chaos : toiles de la Mère araignée (témoin hors du Domaine) | bloqué | réussit |
| Born in Chaos : neige du Krampus qui apparaît (témoin hors du Domaine) | bloqué | réussit |
| OC2R : robot qui casse | bloqué | réussit |
| OC2R : robot qui pose | bloqué | réussit |
| Immersive Vehicles : bloc écrasé | bloqué | réussit |

« Témoin hors du Domaine » : l'objet n'a pas de maître connu, il serait refusé chez son propriétaire aussi ; on vérifie qu'il agit bien dehors.

Trous trouvés par ces essais, et bouchés :
- **Building Gadgets 2** demandait la permission à une position relative, donc près de l'origine du monde : refusé partout si le spawn est à
  l'origine, permis partout sinon. L'annulation d'une destruction ne demandait rien (`GadgetPlaceMixin`, `GadgetUndoMixin`).
- **Lumisène de Supplementaries** : un liquide qui n'est pas un `FlowingFluid`, il traversait la frontière (`FiniteFluidMixin`).
- **Créatures** : beaucoup ne lisent que la règle `mobGriefing`, sans l'événement de Forge. Elle vaut « non » pour une créature à moins de
  4 blocs d'un Domaine où elle n'a pas le droit d'agir (`MobGriefingRuleMixin`).
- **Créatures qui ne demandent rien** (Born in Chaos, ArPhEx, Alex's Mobs, Fossil, Mutant Monsters, Monster Expansion) : 52 classes nommées
  (`MobTerrainMixin`, `MobEntityTerrainMixin`, `KrampusArrivalMixin`). Accroche vérifiée pour toutes ; effet joué pour deux d'entre elles.

## Ce qui reste possible, en connaissance de cause

- Botania : les fleurs autres que l'Hopperhock et l'Orechid (portée de quelques blocs) ; elles poussent ou nourrissent, elles ne cassent pas.
- Create : un ventilateur souffle par-dessus la frontière (il pousse des entités, il ne prend rien).
- Portail du Nether : la sortie peut se creuser dans un Domaine étranger si aucun portail n'existe dans le rayon.
- Créatures tolérées (`domain/may_grief` : mouton, villageois, golem de neige, renard…) : on ne sait pas d'où elles viennent. Un golem de neige né
  dehors peut entrer et laisser une trace de neige, qui ne remplace que du vide.
- Quark (aimants), Little Logistics, Advanced Electricity : non couverts, non prouvés gênants.
- Alex's Mobs : pontes, Toucan qui plante, crevette-mante qui cuit le riz, colibri à sa mangeoire ; Fossil : portail et décor du combat d'Anu :
  non gardés.
