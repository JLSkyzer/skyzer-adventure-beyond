"""py tools/lang/structures.py : écrit les noms des structures du pack (Contrats « Explorer », Chroniques) dans les deux langues.

Le jeu et les mods ne nomment pas leurs structures ; une structure absente d'ici s'affiche avec son identifiant mis au propre.
"""
import json

FR = {
    'minecraft': '''village_plains=Village des plaines|village_desert=Village du désert|village_savanna=Village de la savane|village_snowy=Village enneigé|village_taiga=Village de la taïga
pillager_outpost=Avant-poste de pillards|mansion=Manoir des bois|jungle_pyramid=Temple de la jungle|desert_pyramid=Temple du désert|igloo=Igloo|swamp_hut=Cabane de sorcière|stronghold=Forteresse
monument=Monument sous-marin|fortress=Forteresse du Nether|bastion_remnant=Bastion en ruine|nether_fossil=Fossile du Nether|end_city=Cité de l'End|ancient_city=Cité antique|trail_ruins=Ruines enfouies
buried_treasure=Trésor enfoui|shipwreck=Épave|shipwreck_beached=Épave échouée|mineshaft=Mine abandonnée|mineshaft_mesa=Mine des badlands|ocean_ruin_cold=Ruines d'océan froid|ocean_ruin_warm=Ruines d'océan chaud
ruined_portal=Portail en ruine|ruined_portal_desert=Portail en ruine du désert|ruined_portal_jungle=Portail en ruine de la jungle|ruined_portal_mountain=Portail en ruine des montagnes
ruined_portal_nether=Portail en ruine du Nether|ruined_portal_ocean=Portail en ruine sous-marin|ruined_portal_swamp=Portail en ruine du marais''',
    'ad_astra': '''lunar_tower=Tour lunaire|lunarian_village=Village lunarien|mars_temple=Temple de Mars|moon_dungeon=Donjon lunaire|oil_well=Puits de pétrole|pygro_tower=Tour pygro|pygro_village=Village pygro
venus_bullet=Obus de Vénus''',
    'apotheosis': 'tower_leaf=Tour de feuillage|tower_main=Tour de sorcier|tower_sand=Tour de sable|tower_spruce=Tour de sapin',
    'arphex': '''altar_spawn=Autel des araignées|ant_hill=Fourmilière|crawling_castle=Château grouillant|layer_one_dungeon=Donjon, premier niveau|layer_two_dungeon=Donjon, deuxième niveau
layer_three_dungeon=Donjon, troisième niveau|spider_cave=Grotte aux araignées|termite_hill=Termitière''',
    'biomeswevegone': '''abandoned_prairie_house=Maison de prairie abandonnée|aspen_manor_1=Manoir des trembles|aspen_manor_2=Grand manoir des trembles|dripstone_arch=Arche de spéléothème
ironwood_gour_plateau=Plateau de bois de fer|large_cold_lake=Grand lac froid|lush_arch=Arche luxuriante|prairie_house=Maison de prairie|red_rock_arch=Arche de roche rouge|rugged_fossil=Fossile rocailleux
sharpened_rock=Rocher effilé|village/forgotten=Village oublié|village/pumpkin_patch=Village aux citrouilles|village/red_rock=Village de roche rouge|village/salem=Village de Salem
village/skyris=Village de skyris|village/swamp=Village du marais''',
    'born_in_chaos_v1': '''clown_caravan_plains=Caravane de clowns des plaines|clown_caravan_savanna=Caravane de clowns de la savane|clown_caravan_taiga=Caravane de clowns de la taïga
dark_tower_forest=Tour sombre de la forêt|dark_tower_plain=Tour sombre des plaines|dark_tower_taiga=Tour sombre de la taïga|farm=Ferme maudite|firewell=Puits de feu|infernal_pumpkin=Citrouille infernale
mound_of_hounds=Tertre des molosses|observation_tower_forest=Tour de guet de la forêt|observation_tower_plains=Tour de guet des plaines|gravecarrionexe=Tombe isolée''',
    'deeperdarker': 'ancient_temple=Temple antique',
    'dungeoncrawl': 'dungeon=Donjon profond',
    'dungeons_arise': '''abandoned_temple=Temple abandonné|aviary=Volière|bandit_towers=Tours des bandits|bandit_village=Village des bandits|bathhouse=Thermes|ceryneian_hind=Biche de Cérynie|coliseum=Colisée
fishing_hut=Cabane de pêcheur|foundry=Fonderie|giant_mushroom=Champignon géant|greenwood_pub=Taverne des bois verts|heavenly_challenger=Défieur céleste|heavenly_conqueror=Conquérant céleste
heavenly_rider=Cavalier céleste|illager_campsite=Campement illageois|illager_corsair=Corsaire illageois|illager_fort=Fort illageois|illager_galley=Galère illageoise|illager_windmill=Moulin illageois
infested_temple=Temple infesté|jungle_tree_house=Cabane dans la jungle|keep_kayra=Donjon de Kayra|lighthouse=Phare|mechanical_nest=Nid mécanique|merchant_campsite=Campement de marchands
mining_system=Réseau minier|monastery=Monastère|mushroom_house=Maison champignon|mushroom_mines=Mines aux champignons|mushroom_village=Village champignon|plague_asylum=Asile de la peste
scorched_mines=Mines calcinées|shiraz_palace=Palais de Shiraz|small_blimp=Petit dirigeable|small_prairie_house=Petite maison de prairie|thornborn_towers=Tours des ronces|typhon=Typhon
undead_pirate_ship=Navire pirate mort-vivant|wishing_well=Puits aux souhaits''',
    'dungeons_enhanced': '''black_citadel=Citadelle noire|castle=Château|deep_crypt=Crypte profonde|desert_temple=Grand temple du désert|desert_tomb=Tombeau du désert|druid_circle=Cercle de druides
dungeon_variant=Donjon|elders_temple=Temple des anciens|fishing_ship=Bateau de pêche|flying_dutchman=Hollandais volant|hay_storage=Grange à foin|ice_pit=Fosse de glace|jungle_monument=Monument de la jungle
large_dungeon=Grand donjon|miners_house=Maison de mineur|monster_maze=Labyrinthe aux monstres|mushroom_house=Maison champignon|pillager_camp=Camp de pillards|pirate_ship=Navire pirate|ruined_building=Bâtisse en ruine
stables=Écuries|sunken_shrine=Sanctuaire englouti|tall_witch_hut=Haute cabane de sorcière|tower_of_the_undead=Tour des morts-vivants|tree_house=Cabane perchée|watch_tower=Tour de guet|witch_tower=Tour de sorcière''',
    'ebwizardry': '''earth_obelisk=Obélisque de terre|earth_shrine=Sanctuaire de terre|fire_obelisk=Obélisque de feu|fire_shrine=Sanctuaire de feu|healing_obelisk=Obélisque de guérison|healing_shrine=Sanctuaire de guérison
ice_obelisk=Obélisque de glace|ice_shrine=Sanctuaire de glace|library_ruins=Bibliothèque en ruine|lightning_obelisk=Obélisque de foudre|lightning_shrine=Sanctuaire de foudre
necromancy_obelisk=Obélisque de nécromancie|necromancy_shrine=Sanctuaire de nécromancie|sorcery_obelisk=Obélisque de sorcellerie|sorcery_shrine=Sanctuaire de sorcellerie|wizard_tower=Tour de magicien''',
    'epic': '''ice_obelisk=Obélisque glacé|large_dungeon=Grand donjon|large_ice_dungeon=Grand donjon de glace|large_sand_dungeon=Grand donjon de sable|medium_ice_dungeon=Donjon de glace|medium_plains_dungeon=Donjon des plaines
medium_sand_dungeon=Donjon de sable|plains_obelisk=Obélisque des plaines|sand_obelisk=Obélisque de sable|small_ice_dungeon=Petit donjon de glace|small_plains_dungeon=Petit donjon des plaines|small_sand_dungeon=Petit donjon de sable''',
    'explorify': '''badlands_pyramid=Pyramide des badlands|black_spiral=Spirale noire|campsite=Campement|dark_forest_settlement=Hameau de la forêt noire|desert_shrine=Sanctuaire du désert|end_shipwreck=Épave de l'End
farmstead=Ferme isolée|guide_post_cold=Poteau indicateur enneigé|guide_post_warm=Poteau indicateur|mangrove_hut=Cabane de la mangrove|mausoleum=Mausolée|ruins=Ruines|supply_cache/birch=Réserve sous les bouleaux
supply_cache/dark=Réserve de la forêt noire|supply_cache/desert=Réserve du désert|supply_cache/forest=Réserve de la forêt|supply_cache/jungle=Réserve de la jungle|supply_cache/mangrove=Réserve de la mangrove
supply_cache/taiga=Réserve de la taïga|tavern=Taverne|watchtower/plains=Tour de guet des plaines|watchtower/savanna=Tour de guet de la savane|watchtower/taiga=Tour de guet de la taïga''',
    'fossil': '''anu_castle=Château d'Anu|aztec_temple=Temple aztèque|aztec_weapon_shop=Armurerie aztèque|egyptian_academy=Académie égyptienne|fossil_site_badlands=Fouilles des badlands|fossil_site_desert=Fouilles du désert
fossil_site_normal=Fouilles|fossil_site_snowy=Fouilles enneigées|hell_boat=Bateau des enfers|tar_site_large=Grande fosse de goudron|tar_site_large_snowy=Grande fosse de goudron enneigée|tar_site_small=Petite fosse de goudron
tar_site_small_snowy=Petite fosse de goudron enneigée|tar_site_tent=Camp de la fosse de goudron|tar_site_tent_snowy=Camp enneigé de la fosse de goudron|treasure_room=Salle du trésor''',
    'illagerinvasion': 'firecaller_hut=Cabane du pyromancien|illager_fort=Fort illageois|illusioner_tower=Tour de l\'illusionniste|labyrinth=Labyrinthe illageois|sorcerer_hut=Cabane du sorcier',
    'monsterexpansion': '''ignathos_structure=Repaire d'Ignathos|leivekilth_structure=Repaire de Leivekilth|rakoth_structure=Repaire de Rakoth|rhyza_structure=Repaire de Rhyza|skrythe_structure=Repaire de Skrythe''',
    'mowziesmobs': 'frostmaw_spawn=Tanière du Frostmaw|monastery=Monastère en ruine|umvuthana_grove=Bosquet des Umvuthana|wrought_chamber=Chambre du Ferrous',
    'pv': '''dungeon_deeperdarker_gloom=Donjon des ténèbres|dungeon_deeperdarker_hard=Donjon redoutable|dungeon_deeperdarker_sculk=Donjon de sculk|village_deeperdarker_echoing=Village des échos''',
    'skyzer_beyond': '''city_ruins=Ruines de la Cité|moon_messenger_wreck=Épave de Messager lunaire|moon_outpost=Avant-poste lunaire|ruins/engrenage/complex=Grande Ruine de l'Engrenage|ruins/engrenage/medium=Ruine de l'Engrenage
ruins/engrenage/small=Petite Ruine de l'Engrenage|ruins/etoiles/complex=Grande Ruine des Étoiles|ruins/etoiles/medium=Ruine des Étoiles|ruins/etoiles/small=Petite Ruine des Étoiles
ruins/seve/complex=Grande Ruine de la Sève|ruins/seve/medium=Ruine de la Sève|ruins/seve/small=Petite Ruine de la Sève''',
    'stellarity': '''campsite=Campement de l'End|chapel_of_light=Chapelle de lumière|fossil=Fossile de l'End|obsidian_spike=Pic d'obsidienne|old_stronghold=Vieille forteresse|return_gateways/base_flying=Passage de retour
return_gateways/bloody_flying=Passage de retour sanglant|return_gateways/snowy_flying=Passage de retour enneigé|village=Village de l'End''',
    'supplementaries': 'way_sign=Panneau de chemin',
}
# tombes qui portent le pseudo d'un joueur
GRAVES = {
    '2003wise': '2003wise', '2_dling': '2dling', 'd_4rk_devil_x': 'D4rkDevilX', 'darktitan': 'Darktitan', 'derivas': 'Derivas', 'euthymia': 'Euthymia', 'feral': 'Feral', 'fubuki_banzai': 'Fubuki Banzai',
    'memesus': 'Memesus', 'mike_and_rory': 'Mike et Rory', 'nino_4416': 'Nino4416', 'orion': 'Orion', 'petasi': 'Petasi', 'plug': 'Plug', 'rotborne': 'Rotborne', 'somfunambulist': 'Somfunambulist',
    'tem_187': 'Tem187', 'the_gentleman_frog': 'The Gentleman Frog',
}
# seulement là où l'identifiant mis au propre ne dit pas ce que c'est
EN = {
    'minecraft:village_plains': 'Plains village', 'minecraft:village_desert': 'Desert village', 'minecraft:village_savanna': 'Savanna village', 'minecraft:village_snowy': 'Snowy village',
    'minecraft:village_taiga': 'Taiga village', 'minecraft:mansion': 'Woodland mansion', 'minecraft:monument': 'Ocean monument', 'minecraft:fortress': 'Nether fortress',
    'minecraft:jungle_pyramid': 'Jungle temple', 'minecraft:desert_pyramid': 'Desert temple', 'minecraft:swamp_hut': 'Witch hut', 'minecraft:ruined_portal_nether': 'Ruined Nether portal',
    'apotheosis:tower_leaf': 'Leaf tower', 'apotheosis:tower_main': 'Wizard tower', 'apotheosis:tower_sand': 'Sand tower', 'apotheosis:tower_spruce': 'Spruce tower', 'arphex:altar_spawn': 'Spider altar',
    'biomeswevegone:aspen_manor_1': 'Aspen manor', 'biomeswevegone:aspen_manor_2': 'Large aspen manor', 'born_in_chaos_v1:gravecarrionexe': 'Lone grave', 'dungeons_enhanced:dungeon_variant': 'Dungeon',
    'mowziesmobs:frostmaw_spawn': 'Frostmaw lair', 'pv:dungeon_deeperdarker_gloom': 'Gloom dungeon', 'pv:dungeon_deeperdarker_hard': 'Fearsome dungeon', 'pv:dungeon_deeperdarker_sculk': 'Sculk dungeon',
    'pv:village_deeperdarker_echoing': 'Echoing village', 'skyzer_beyond:city_ruins': 'City ruins', 'stellarity:village': 'End village', 'stellarity:campsite': 'End campsite', 'stellarity:fossil': 'End fossil',
    'stellarity:return_gateways/base_flying': 'Return gateway', 'stellarity:return_gateways/bloody_flying': 'Bloody return gateway', 'stellarity:return_gateways/snowy_flying': 'Snowy return gateway',
}
ORDERS = {'engrenage': 'Gear', 'etoiles': 'Stars', 'seve': 'Sap'}
SIZES = {'complex': 'Large ', 'medium': '', 'small': 'Small '}


def english(ns, path):
    parts = path.split('/')
    if ns == 'skyzer_beyond' and parts[0] == 'ruins':
        return (SIZES[parts[2]] + 'ruin of the ' + ORDERS[parts[1]]).replace('ruin', 'ruin' if SIZES[parts[2]] else 'Ruin', 1)
    if parts[0] in ('village', 'supply_cache', 'watchtower'):
        name = parts[1] + ' ' + parts[0]
    elif path.endswith('_structure'):
        return path[:-10].capitalize() + "'s lair"
    else:
        name = parts[-1]
    name = name.replace('_', ' ')
    return name[0].upper() + name[1:]


fr, en = {}, {}
for ns, text in FR.items():
    for entry in text.replace('\n', '|').split('|'):
        path, name = entry.split('=')
        key = 'skyzer_beyond.structure.%s.%s' % (ns, path)
        fr[key] = name.strip()
        en[key] = EN.get(ns + ':' + path) or english(ns, path)
for path, who in GRAVES.items():
    key = 'skyzer_beyond.structure.born_in_chaos_v1.grave_' + path
    fr[key] = ("Tombe d'" if who[0] in 'EO' else 'Tombe de ') + who
    en[key] = 'Grave of ' + who.replace(' et ', ' and ')
for code, names in (('fr_fr', fr), ('en_us', en)):
    file = 'src/main/resources/assets/skyzer_beyond/lang/%s.json' % code
    lang = {k: v for k, v in json.load(open(file, encoding='utf8')).items() if not k.startswith('skyzer_beyond.structure.')}
    lang.update(names)
    open(file, 'w', encoding='utf8', newline='\n').write(json.dumps(lang, ensure_ascii=False, indent=2) + '\n')
print(len(fr), 'structures')
