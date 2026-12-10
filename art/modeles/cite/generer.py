#!/usr/bin/env python3
"""Génère tous les visuels de M17 (Cité Figée) et leurs planches. Aucune image extérieure n'est lue.

Usage : py art/modeles/cite/generer.py [dossier des planches] [--sans-planches] [--planches=4,5]
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
ENTITES = HERE.parent / "entites"
for p in (str(HERE), str(ENTITES)):
    sys.path.insert(0, p)

import commun  # noqa: E402
import boites  # noqa: E402
import cite_formes  # noqa: E402
import cite_pixels as pixels  # noqa: E402
import structures  # noqa: E402

eg = commun.charger("eg", ENTITES / "generer.py")
m14g, m14c = eg.m14g, eg.m14c
W = 1600
SORTIE = Path("D:/Mods Minecraft/skyzer_adventure_beyond/videos/planches_m17")
AURORE, AUBE, TEXTE, CIEL, VIOLET = boites.AURORE, boites.AUBE, boites.TEXTE, (56, 189, 248), (186, 124, 255)
ICONES = ("eternal_frost_shard", "memory_crystal")


def ecrire_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


# ------------------------------------------------------------------ exports

def exporter_creatures():
    for sub in ("geo/entity", "textures/entity", "animations/entity"):
        (HERE / sub).mkdir(parents=True, exist_ok=True)
    for name, fabrique in cite_formes.MODELES.items():
        model = fabrique()
        parts = {}
        for bone, (parent, pivot) in model.bones.items():
            parts[bone] = m14c.bone(parent, pivot, [i for i, c in enumerate(model.cubes) if c[4] == bone])
        for i, c in enumerate(model.cubes):
            if c[4] == "root":
                model.cubes[i] = c[:4] + (None,)
        m14c.MODELS[name] = lambda: model
        m14c.PARTS[name] = parts
        geo, base, mask = m14c.convert(name)
        (HERE / f"geo/entity/{name}.geo.json").write_text(json.dumps(geo, separators=(",", ":")) + "\n",
                                                          encoding="utf-8", newline="\n")
        Image.fromarray(base, "RGBA").save(HERE / f"textures/entity/{name}.png", optimize=True)
        if mask[..., 3].any():
            Image.fromarray(mask, "RGBA").save(HERE / f"textures/entity/{name}_glowmask.png", optimize=True)
        bones = {b["name"] for b in geo["minecraft:geometry"][0]["bones"]}
        anims = {}
        for key, spec in cite_formes.ANIMATIONS[name].items():
            assert not set(spec["bones"]) - bones, (name, key, set(spec["bones"]) - bones)
            anims[key] = spec
        (HERE / f"animations/entity/{name}.animation.json").write_text(
            json.dumps({"format_version": "1.8.0", "animations": anims}, separators=(",", ":")) + "\n",
            encoding="utf-8", newline="\n")
        # le fichier GeckoLib, recuit, doit redonner l'image du modèle
        faces = [(p, n, t, (g >= m14c.GLOW_MIN).astype(np.float32)) for p, n, t, g in boites.build_faces(fabrique())]
        game = m14c.baked_faces(geo, (base, mask))
        lo, hi = boites.projected_bounds(faces, -38, 20)
        center, scale = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2), 360 / max(hi[0] - lo[0], hi[1] - lo[1])
        a, _ = boites.render(faces, -38, 20, scale, 400, 400, center)
        b, _ = boites.render(game, -38, 20, scale, 400, 400, center)
        ecart = float((np.abs(np.asarray(a, np.float32) - np.asarray(b, np.float32)).max(2) > 40).mean())
        print(f"{name:18s} atlas {base.shape[1]}x{base.shape[0]}  écart de cuisson {ecart:.3%}")
        assert ecart < .012, (name, ecart)


def exporter_textures():
    for sub in ("textures/block", "textures/item", "textures/environment"):
        (HERE / sub).mkdir(parents=True, exist_ok=True)
    for name in pixels.BLOCS:
        pixels.bloc(name).save(HERE / f"textures/block/{name}.png")
    for name in ICONES:
        pixels.icone(name).save(HERE / f"textures/item/{name}.png")
    pixels.anneaux().save(HERE / "textures/environment/city_rings.png", optimize=True)
    pixels.aurore().save(HERE / "textures/environment/city_aurora.png", optimize=True)


def exporter_donnees():
    """Structure de monde des ruines et ciel : préparés ici, à copier dans src après validation."""
    data = HERE / "a_integrer/data/skyzer_beyond"
    ecrire_json(data / "worldgen/structure/city_ruins.json", {
        "type": "skyzer_beyond:schem", "biomes": "#skyzer_beyond:has_structure/city_ruins",
        "step": "surface_structures", "terrain_adaptation": "none", "spawn_overrides": {}, "max_slope": 6,
        "pieces": [{"schem": f"city/{n}", "offset": [0, 0, 0], "weight": w, "slot": "main"}
                   for n, w in (("ruin_small_a", 3), ("ruin_small_b", 2), ("frozen_house", 3))],
        "rotation": "random", "height": {"type": "surface"}, "gate": "city"})
    ecrire_json(data / "worldgen/structure_set/city_ruins.json", {
        "structures": [{"structure": "skyzer_beyond:city_ruins", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 12, "separation": 4, "salt": 917311}})
    ecrire_json(data / "tags/worldgen/biome/has_structure/city_ruins.json", {
        "replace": False, "values": ["skyzer_beyond:collapsed_quarters", "skyzer_beyond:frozen_gardens"]})
    src = HERE.parents[2] / "src/main/resources/assets/skyzer_beyond/planet_renderers/frozen_city.json"
    ciel = json.loads(src.read_text(encoding="utf-8"))
    ciel["sky_renderables"] = [r for r in ciel["sky_renderables"]
                               if not r["texture"].endswith(("city_rings.png", "city_aurora.png"))]
    for texture, scale, rot in (("city_rings", 55, [-55, 20, 0]), ("city_aurora", 80, [0, 0, 62])):
        ciel["sky_renderables"].append({
            "back_light_color": -1, "back_light_scale": 0, "blend": True, "global_rotation": rot,
            "local_rotation": [0, 0, 0], "movement_type": "STATIC", "scale": scale,
            "texture": f"skyzer_beyond:textures/environment/{texture}.png"})
    ecrire_json(HERE / "a_integrer/assets/skyzer_beyond/planet_renderers/frozen_city.json", ciel)


# ------------------------------------------------------------------ rendu des structures

def _plat(color, grain, motif=None, seed=0, alpha=255):
    rng = np.random.default_rng(seed)
    a = np.zeros((16, 16, 4), np.float32)
    a[..., :3] = np.array(color, np.float32) + rng.integers(-grain, grain + 1, (16, 16))[..., None]
    a[..., 3] = alpha
    if motif == "bords":
        a[[0, 15], :, :3] *= .7
        a[:, [0, 15], :3] *= .7
    elif motif == "planches":
        a[3::4, :, :3] *= .68
    elif motif == "livres":
        for y in (1, 9):
            for x in range(1, 15):
                c = ((150, 90, 200), (70, 120, 200), (214, 120, 80), (200, 200, 220))[(x * 7 + y) % 4]
                a[y:y + 6, x, :3] = c
        a[[0, 7, 8, 15], :, :3] = (112, 82, 54)
    return np.clip(a, 0, 255)


def textures():
    tex = {structures.M + n: np.asarray(pixels.bloc(n), np.float32) for n in pixels.BLOCS}
    for alias, de in (("skyzer_brick_stairs", "skyzer_bricks"), ("skyzer_brick_slab", "skyzer_bricks"),
                      ("skyzer_brick_wall", "skyzer_bricks"), ("fusion_glass_pane", "fusion_glass")):
        tex[structures.M + alias] = tex[structures.M + de]
    mc = {
        "snow_block": _plat((186, 202, 232), 6), "snow": _plat((186, 202, 232), 6),
        "orange_wool": _plat((226, 118, 56), 9), "white_wool": _plat((214, 220, 232), 7),
        "cyan_wool": _plat((44, 158, 200), 9), "purple_wool": _plat((130, 76, 188), 9),
        "waxed_cut_copper": _plat((188, 112, 84), 9, "bords"), "waxed_copper_block": _plat((200, 124, 90), 9),
        "waxed_cut_copper_slab": _plat((188, 112, 84), 9, "bords"),
        "spruce_slab": _plat((134, 100, 66), 6, "planches"), "spruce_stairs": _plat((120, 88, 58), 6, "planches"),
        "orange_carpet": _plat((226, 118, 56), 9), "purple_carpet": _plat((130, 76, 188), 9),
        "packed_ice": _plat((150, 186, 232), 10), "blue_ice": _plat((116, 164, 232), 10),
        "iron_bars": _plat((120, 128, 150), 8), "chain": _plat((86, 94, 118), 8),
        "lectern": _plat((150, 112, 76), 6, "bords"), "anvil": _plat((74, 78, 92), 6, "bords"),
        "bookshelf": _plat((150, 112, 76), 5, "livres"), "smithing_table": _plat((88, 70, 68), 8, "bords"),
        "blast_furnace": _plat((96, 100, 114), 8, "bords"), "soul_lantern": _plat((110, 220, 236), 14, "bords"),
        "barrel": _plat((128, 96, 62), 6, "planches"), "chest": _plat((158, 110, 54), 6, "bords"),
        "calcite": _plat((222, 224, 220), 8), "stripped_spruce_log": _plat((142, 108, 70), 7, "planches"),
        "waxed_oxidized_cut_copper": _plat((82, 160, 132), 11, "bords"),
        "waxed_oxidized_cut_copper_stairs": _plat((82, 160, 132), 11, "bords"),
        "waxed_oxidized_cut_copper_slab": _plat((82, 160, 132), 11, "bords"),
    }
    tex.update({"minecraft:" + k: v for k, v in mc.items()})
    return tex


CROIX = {"crystal_grass", "crystal_fern", "frozen_bloom", "memory_crystal_cluster"}
EMISSIFS = {"memory_crystal_cluster": 1.0, "frozen_bloom": 1.0, "soul_lantern": 1.0, "city_lamp_lit": 1.0}


def _formes(bid, props):
    """Boîtes (en seizièmes) qui dessinent un état ; None = cube plein."""
    nom = bid.split(":")[1]
    if nom.endswith("_carpet"):
        return [(0, 0, 0, 16, 1, 16)]
    if nom.endswith("_slab"):
        return [(0, 8, 0, 16, 16, 16) if props.get("type") == "top" else (0, 0, 0, 16, 8, 16)]
    if nom.endswith("_stairs"):
        f, haut = props["facing"], props.get("half") == "top"
        base, marche = ((0, 8, 16), (0, 0, 8)) if haut else ((0, 0, 8), (0, 8, 16))
        demi = {"north": (0, 0, 16, 8), "south": (0, 8, 16, 16), "west": (0, 0, 8, 16), "east": (8, 0, 16, 16)}[f]
        y0, y1 = (8, 16) if haut else (0, 8)
        z0, z1 = (0, 8) if haut else (8, 16)
        del base, marche
        return [(0, y0, 0, 16, y1, 16), (demi[0], z0, demi[1], demi[2], z1, demi[3])]
    if nom in ("skyzer_brick_wall", "fusion_glass_pane", "iron_bars"):
        mur = nom == "skyzer_brick_wall"
        a, b, h = (4, 12, 16) if mur else (7, 9, 16)
        out = [(a, 0, a, b, h, b)] if (not mur or props.get("up") != "false") else []
        c, d, hb = (5, 11, 14) if mur else (7, 9, 16)
        bras = {"north": (c, 0, 0, d, hb, a), "south": (c, 0, b, d, hb, 16), "west": (0, 0, c, a, hb, d),
                "east": (b, 0, c, 16, hb, d)}
        out += [box for k, box in bras.items() if props.get(k) not in (None, "false", "none")]
        return out or [(a, 0, a, b, h, b)]
    if nom == "snow":
        return [(0, 0, 0, 16, 2 * int(props.get("layers", 1)), 16)]
    if nom == "chain":
        return [(7, 0, 7, 9, 16, 9)]
    if nom == "soul_lantern":
        return [(5, 7, 5, 11, 14, 11), (7, 14, 7, 9, 16, 9)]
    if nom == "lectern":
        return [(1, 0, 1, 15, 2, 15), (4, 2, 4, 12, 13, 12), (0, 13, 2, 16, 16, 14)]
    if nom == "anvil":
        return [(2, 0, 2, 14, 4, 14), (5, 4, 6, 11, 10, 10), (0, 10, 4, 16, 16, 12)]
    if nom == "chest":
        return [(1, 0, 1, 15, 14, 15)]
    return None


def _etat(state):
    bid, _, rest = state.partition("[")
    props = dict(kv.split("=") for kv in rest.rstrip("]").split(",")) if rest else {}
    return bid, props


def faces_de(blocks, tex, allume=False):
    etats = {}
    for pos, state in blocks.items():
        if state == structures.AIR:
            continue
        bid, props = _etat(state)
        if allume and bid.endswith(":city_lamp"):
            bid = bid + "_lit"
        etats[pos] = (bid, _formes(bid, props))
    verres = {structures.VERRE}
    plein = {p for p, (bid, f) in etats.items() if f is None and bid not in verres and bid.split(":")[1] not in CROIX}
    sommet = {}
    for (x, y, z) in plein:
        sommet[(x, z)] = max(y, sommet.get((x, z), -99))
    cache, out = {}, []

    def peinture(bid, ombre):
        key = (bid, ombre)
        if key not in cache:
            t = tex[bid].copy()
            nom = bid.split(":")[1]
            glow = np.zeros((16, 16), np.float32)
            if nom in EMISSIFS:
                glow[:] = EMISSIFS[nom]
                if nom == "city_lamp_lit":
                    glow = (t[..., 2] > 200).astype(np.float32)
            elif nom == "quarter_beacon":
                glow = (t[..., 0] > 225).astype(np.float32)
            elif nom in ("rupture_altar", "sanctum_door", "chiseled_skyzer_stone"):
                glow = ((t[..., 0] > 230) & (t[..., 2] < 150)).astype(np.float32) * .8
            if ombre:
                t[..., :3] *= np.where(glow[..., None] > 0, 1.0, .66)
            cache[key] = (t, glow)
        return cache[key]

    def quad(pts, n, bid, ombre):
        t, glow = peinture(bid, ombre)
        out.append((np.array(pts, float), np.array(n, float), t, glow))

    for (x, y, z), (bid, formes) in etats.items():
        ox, oy, oz = x * 16, y * 16, z * 16
        if bid.split(":")[1] in CROIX:
            ombre = sommet.get((x, z), -99) > y
            for (ax, az, bx, bz) in ((1, 1, 15, 15), (15, 1, 1, 15)):
                for (px, pz, qx, qz) in ((ax, az, bx, bz), (bx, bz, ax, az)):
                    n = np.array((qz - pz, 0, px - qx), float)
                    quad([(ox + px, oy + 16, oz + pz), (ox + qx, oy + 16, oz + qz), (ox + qx, oy, oz + qz),
                          (ox + px, oy, oz + pz)], n / np.linalg.norm(n), bid, ombre)
            continue
        for box in formes or [(0, 0, 0, 16, 16, 16)]:
            low, high = (ox + box[0], oy + box[1], oz + box[2]), (ox + box[3], oy + box[4], oz + box[5])
            for name, (a, b, c, d, _, _, n) in boites.FACES.items():
                nb = (x + n[0], y + n[1], z + n[2])
                axe = next(i for i in range(3) if n[i])
                au_bord = (high[axe] - (ox, oy, oz)[axe] == 16) if n[axe] > 0 else (low[axe] == (ox, oy, oz)[axe])
                if au_bord and (nb in plein or (bid in verres and etats.get(nb, ("",))[0] in verres)):
                    continue
                dehors = nb if au_bord else (x, y, z)
                ombre = sommet.get((dehors[0], dehors[2]), -99) > dehors[1]
                quad([[high[k] if corner[k] else low[k] for k in range(3)] for corner in (a, b, c, d)], n, bid, ombre)
    return out


def vue(faces, yaw, pitch, w, h):
    lo, hi = boites.projected_bounds(faces, yaw, pitch)
    scale = min(w * .96 / (hi[0] - lo[0]), h * .96 / (hi[1] - lo[1]))
    center = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
    img, glow = boites.render(faces, yaw, pitch, scale * 2, w * 2, h * 2, center)
    return img.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA"), glow.resize((w, h), Image.LANCZOS)


# ------------------------------------------------------------------ planches

def toile(sous_titre, height):
    canvas = m14g.degrade(W, height, (7, 10, 20), boites.NUIT).convert("RGBA")
    d = ImageDraw.Draw(canvas)
    d.text((28, 18), "SKYZER ADVENTURE BEYOND", font=m14g.titre(42, 800), fill=TEXTE)
    d.text((30, 76), sous_titre, font=m14g.texte(24), fill=m14g.GRIS)
    d.text((W - 28, 44), "PROPOSITION À VALIDER — le jeu n'a que des aplats provisoires", font=m14g.texte(22, True),
           fill=AUBE, anchor="rm")
    for i in range(W - 56):
        t = i / (W - 57)
        d.line([(28 + i, 114), (28 + i, 117)], fill=tuple(int(AUBE[k] + (AURORE[k] - AUBE[k]) * t) for k in range(3)))
    return canvas


def cadre(canvas, box, nom, accent, categorie=None):
    x, y, w, h = box
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle([x, y, x + w, y + h], 16, outline=m14g.BORD, width=2)
    d.polygon([(x, y + 24), (x + 12, y + 12), (x + 24, y + 24), (x + 12, y + 36)], fill=accent)
    d.text((x + 34, y + 10), nom, font=m14g.titre(30), fill=TEXTE)
    if categorie:
        fb = m14g.texte(18, True)
        tw = d.textlength(categorie, font=fb)
        d.rounded_rectangle([x + w - tw - 38, y + 14, x + w - 14, y + 46], 16, outline=accent, width=2)
        d.text((x + w - 26, y + 30), categorie, font=fb, fill=accent, anchor="rm")


def paragraphe(canvas, x, y, w, texte, taille=20, couleur=TEXTE):
    d = ImageDraw.Draw(canvas)
    f = m14g.texte(taille)
    lignes = m14g.lignes(d, texte, f, w)
    for i, line in enumerate(lignes):
        d.text((x, y + i * int(taille * 1.35)), line, font=f, fill=couleur)
    return len(lignes)


def sauver(canvas, glowmap, out, nom):
    path = out / nom
    (m14g.lueur(canvas, glowmap) if glowmap else canvas.convert("RGB")).save(path, optimize=True)
    print(path, path.stat().st_size // 1024, "Ko", flush=True)


def planche_creatures(out, nom, sous_titre, cartes, height):
    eg.MODELES.update(cite_formes.MODELES)
    canvas = toile(sous_titre, height)
    glowmap = Image.new("RGB", canvas.size)
    for spec, box in cartes:
        eg.carte(canvas, glowmap, spec, *box)
    sauver(canvas, glowmap, out, nom)


def p_gardiens(out):
    cartes = [
        (dict(nom="Sentinelle d'élite", categorie="HOSTILE · ARÈNE", accent=CIEL, modele="elite_sentinel",
              vues=eg.vues3(-32, 14), pied=130,
              role="La garde de la Cité : pavois de givre qui arrête les traits (la contourner ou frapper après "
                   "son coup), hallebarde, cristaux dorsaux. Elle dort debout jusqu'à ce qu'on l'approche."),
         (28, 134, 1544, 720)),
        (dict(nom="Gardienne des jardins gelés", categorie="MINI-BOSS", accent=VIOLET, modele="frost_warden",
              vues=eg.vues3(-32, 12), pied=130,
              role="La jardinière restée avec ses fleurs : couronne de branches, robe de ronces, griffes de givre. "
                   "Ronces, pluie d'éclats, appel de brouteurs."), (28, 870, 1544, 860)),
        (dict(nom="Écho", categorie="HOSTILE", accent=VIOLET, modele="echo", vues=eg.vues3(-30, 10), pied=130,
              role="Un habitant resté à moitié là : masque lisse, robe qui s'efface, éclats de mémoire en orbite. "
                   "Se déplace par à-coups ; laisse parfois un cristal de mémoire."), (28, 1746, 1544, 640)),
    ]
    planche_creatures(out, "cite_1_creatures.png", "Les habitants hostiles de la Cité Figée", cartes, 2402)


def p_boss(out):
    cartes = [
        (dict(nom="Écho de la Rupture", categorie="BOSS FINAL", accent=AUBE, modele="echo_of_rupture", vole=True,
              vues=eg.vues3(-30, 8), pied=150,
              role="Le dernier habitant, fendu en deux le jour de la Rupture : masque brisé (une moitié ciel, une "
                   "moitié aube), néant au cœur, halo d'éclats, un bras entier et un bras en morceaux. Trois phases : "
                   "rayon de mémoire, appel des Échos, onde de rupture."), (28, 134, 1544, 940)),
        (dict(nom="Raie du vide", categorie="NEUTRE · SOUS LES ÎLES", accent=CIEL, modele="void_ray", vole=True,
              vues=[("de face", 0, 14, 1), ("de trois quarts", -40, 34, 1.15), ("de dessus", 180, 78, 1)], pied=130,
              role="Plane entre les îles et pique sur qui s'attarde au bord. Aile en deux segments, cornes, longue "
                   "queue à dard de givre."), (28, 1090, 1544, 640)),
        (dict(nom="Brouteur de cristal", categorie="PAISIBLE", accent=AURORE, modele="crystal_grazer",
              vues=eg.vues3(-42, 16), pied=130,
              role="Cerf trapu des jardins : pelage de givre, bois et grappes de cristal violet sur l'échine. Charge "
                   "s'il est attaqué."), (28, 1746, 1544, 620)),
    ]
    planche_creatures(out, "cite_2_boss_faune.png", "L'Écho de la Rupture et la faune des îles", cartes, 2382)


NOMS_BLOCS = {
    "skyzer_stone": "Pierre skyzéenne", "polished_skyzer_stone": "Pierre polie", "skyzer_bricks": "Briques",
    "cracked_skyzer_bricks": "Briques fendues", "chiseled_skyzer_stone": "Pierre sculptée",
    "eternal_frost": "Givre éternel", "fusion_glass": "Verre de fusion", "crystal_grass": "Herbe de cristal",
    "crystal_fern": "Fougère de cristal", "frozen_bloom": "Fleur figée", "memory_crystal_cluster": "Amas de mémoire",
    "city_lamp": "Lampe éteinte", "city_lamp_lit": "Lampe rallumée", "light_bridge_segment": "Pont de lumière",
    "light_bridge_segment_off": "Pont éteint", "light_bridge_anchor": "Ancre de pont",
    "quarter_beacon": "Phare de quartier", "rupture_altar": "Autel de la Rupture", "sanctum_door": "Porte scellée",
}


def p_blocs(out):
    canvas = toile("Blocs, objets et ciel de la Cité (textures 16 × 16 agrandies, rendu des blocs en jeu)", 1990)
    glowmap = Image.new("RGB", canvas.size)
    tex = textures()
    cadre(canvas, (28, 134, 1544, 1120), "Blocs", AURORE, f"{len(NOMS_BLOCS)} textures")
    d = ImageDraw.Draw(canvas)
    for i, (nom, titre) in enumerate(NOMS_BLOCS.items()):
        col, row = i % 5, i // 5
        x, y = 56 + col * 302, 196 + row * 262
        d.rounded_rectangle([x, y, x + 282, y + 244], 12, fill=(18, 26, 48))
        im = pixels.bloc(nom).resize((128, 128), Image.NEAREST)
        canvas.alpha_composite(im, (x + 12, y + 44))
        bid = structures.M + nom
        local = dict(tex)
        if nom == "light_bridge_segment_off":
            local[bid] = np.asarray(pixels.bloc(nom), np.float32)
        state = structures.CRISTAL if nom == "memory_crystal_cluster" else bid
        img, glow = vue(faces_de({(0, 0, 0): state}, local), -42, 30, 120, 130)
        if nom in pixels.LUISANTS:
            m14g.coller(canvas, glowmap, (img, glow), (x + 152, y + 44))
        else:
            canvas.alpha_composite(img, (x + 152, y + 44))
        d = ImageDraw.Draw(canvas)
        d.text((x + 141, y + 214), titre, font=m14g.texte(19, True), fill=TEXTE, anchor="mm")
    cadre(canvas, (28, 1270, 420, 690), "Objets", AUBE)
    d = ImageDraw.Draw(canvas)
    for i, (nom, titre) in enumerate(zip(ICONES, ("Éclat de givre éternel", "Cristal de mémoire"))):
        y = 1340 + i * 300
        canvas.alpha_composite(pixels.icone(nom).resize((224, 224), Image.NEAREST), (126, y))
        d.text((238, y + 250), titre, font=m14g.texte(20, True), fill=TEXTE, anchor="mm")
    cadre(canvas, (464, 1270, 1108, 690), "Ciel de la Cité", VIOLET, "anneaux et aurores")
    fond = m14g.degrade(1068, 600, (6, 8, 20), (30, 26, 66)).convert("RGBA")
    rng = np.random.default_rng(4)
    fd = ImageDraw.Draw(fond)
    for _ in range(420):
        px, py = int(rng.integers(1068)), int(rng.integers(600))
        fd.point((px, py), fill=(232, 238, 252, int(rng.integers(80, 255))))
    fond.alpha_composite(pixels.aurore().resize((1068, 400), Image.BICUBIC), (0, 190))
    fond.alpha_composite(pixels.anneaux().resize((760, 760), Image.BICUBIC).rotate(-16, Image.BICUBIC), (150, -190))
    canvas.alpha_composite(fond, (484, 1332))
    sauver(canvas, glowmap, out, "cite_3_blocs_ciel.png")


def fiche(canvas, glowmap, tex, construits, nom, titre, role, box, vues):
    """vues = [(légende, yaw, pitch, largeur relative, hauteur de coupe ou None, lampes allumées)]."""
    c, info = construits[nom]
    x, y, w, h = box
    lx, ly, lz = info["taille"]
    cadre(canvas, box, titre, AURORE, f"{lx} × {ly} × {lz} blocs")
    pied = 100
    vh = h - 62 - pied
    total = sum(v[3] for v in vues)
    cx = x + 14
    for label, yaw, pitch, part, coupe, allume in vues:
        vw = int((w - 28) * part / total)
        blocs = c.blocks if coupe is None else {k: v for k, v in c.blocks.items() if k[1] <= coupe}
        img, glow = vue(faces_de(blocs, tex, allume), yaw, pitch, vw, vh - 30)
        canvas.paste(m14g.degrade(vw - 8, vh - 4, (22, 32, 60), (44, 56, 92)), (cx + 4, y + 56))
        m14g.coller(canvas, glowmap, (img, glow), (cx, y + 58))
        ImageDraw.Draw(canvas).text((cx + vw // 2, y + 58 + vh - 12), label, font=m14g.texte(19), fill=m14g.GRIS,
                                    anchor="mm")
        cx += vw
    coffres = sum(m["type"] == "loot_chest" for m in c.markers)
    extra = f"  Coffres à butin : {coffres}." if coffres else ""
    paragraphe(canvas, x + 20, y + h - pied + 14, w - 40, role + extra, 21)


def p_structures(out, tex, construits, nom_fichier, sous_titre, fiches, height):
    canvas = toile(sous_titre, height)
    glowmap = Image.new("RGB", canvas.size)
    for args in fiches:
        fiche(canvas, glowmap, tex, construits, *args)
    sauver(canvas, glowmap, out, nom_fichier)


APERCU = "(aperçu : blocs de Minecraft imités par des aplats)"


def p_palais(out, tex, construits):
    c, info = construits["palace"]
    canvas = toile(f"Le Palais de l'Écho, île centrale {APERCU}", 2560)
    glowmap = Image.new("RGB", canvas.size)
    fiche(canvas, glowmap, tex, construits, "palace", "Palais de l'Écho",
          "Quatre portes face aux ponts, quatre tours, la rotonde à demi effondrée dont la coupole reste suspendue "
          "au-dessus de l'autel de la Rupture, et au nord le sanctuaire scellé de l'Écho.",
          (28, 134, 1544, 1180), [("figé, vu du sud-est", -40, 30, 1, None, False)])
    fiche(canvas, glowmap, tex, construits, "palace", "Libéré, et vu en coupe",
          "À gauche, les lampes rallumées après la victoire. À droite, le plan au sol : arène de 22 blocs de rayon, "
          "autel au centre, sanctuaire de 11 × 11 au nord avec son pupitre.",
          (28, 1330, 1544, 810), [("lampes rallumées, du nord-ouest", 138, 24, 1.15, None, True),
                                  ("plan (coupe à 3 blocs)", 0, 90, 1, 3, False)])
    sanctuaire = {k: v for k, v in c.blocks.items() if -12 <= k[0] <= 12 and -41 <= k[2] <= -24}
    cadre(canvas, (28, 2156, 1544, 384), "Le sanctuaire", VIOLET, "porte scellée")
    for i, (label, blocs, yaw, pitch) in enumerate((
            ("façade", sanctuaire, 0, 6), ("trois quarts", sanctuaire, -36, 20),
            ("intérieur (coupe)", {k: v for k, v in sanctuaire.items() if k[1] <= 6 and k[0] <= 8}, -26, 52))):
        img, glow = vue(faces_de(blocs, tex), yaw, pitch, 490, 290)
        m14g.coller(canvas, glowmap, (img, glow), (50 + i * 504, 2206))
        ImageDraw.Draw(canvas).text((295 + i * 504, 2516), label, font=m14g.texte(19), fill=m14g.GRIS, anchor="mm")
    sauver(canvas, glowmap, out, "cite_4_palais.png")


def p_quartiers(out, tex, construits):
    trois = lambda a, b, c, coupe=3, pitch=62: [(a, -42, 38, 1.1, None, False), (b, 138, 38, 1.1, None, True),
                                                 (c, 0 if pitch == 90 else -22, pitch, 1.1, coupe, False)]
    p_structures(out, tex, construits, "cite_5_marche_atelier.png", f"Le Marché et l'Atelier {APERCU}", [
        ("market", "Marché Figé",
         "La place marchande arrêtée en pleine vente : huit étals aux auvents, la charrette renversée, les maisons à "
         "arcades tout autour et le phare du quartier au centre.", (28, 134, 1544, 650),
         trois("figé", "libéré, lampes rallumées", "coupe : les étals", 4)),
        ("workshop", "Atelier de Fusion",
         "La grande halle des artisans : forge à deux cheminées, enclumes, pont roulant, roues d'engrenage et, au "
         "milieu, la dalle d'épreuve de 21 × 21 où montent les vagues.", (28, 800, 1544, 690),
         trois("figé", "libéré, lampes rallumées", "coupe : la halle", 6)),
    ], 1510)
    p_structures(out, tex, construits, "cite_6_observatoire_jardins.png", f"L'Observatoire et les Jardins {APERCU}", [
        ("observatory", "Observatoire",
         "Rotonde vitrée sous une coupole fendue, la grande lunette encore pointée, la carte des six étoiles au sol, "
         "bibliothèques en mezzanine et pupitre de l'énigme.", (28, 134, 1544, 750),
         trois("figé", "libéré, par la fente", "coupe : la salle", 11, 48)),
        ("gardens", "Jardins Gelés",
         "Parterres de cristal, arbres de verre, bassins pris, pergolas, la gloriette de la jardinière et le cercle "
         "d'épreuve de 14 blocs de rayon bordé de ronces.", (28, 900, 1544, 640),
         trois("figés", "libérés, lampes rallumées", "plan", 8, 90)),
    ], 1560)


def p_ruines(out, tex, construits):
    vues = lambda coupe: [("sud-est", -40, 26, 1, None, False), ("nord-ouest", 140, 26, 1, None, False),
                          ("intérieur (coupe)", -24, 55, 1, coupe, False)]
    p_structures(out, tex, construits, "cite_7_ruines.png", f"Les ruines des îles {APERCU}", [
        ("frozen_house", "Maison figée",
         "Restée entière, le repas interrompu : table dressée et chaises restées de travers, foyer pris par le givre, lit, "
         "bibliothèque.", (28, 134, 1544, 640), vues(2)),
        ("ruin_small_a", "Maison effondrée",
         "Deux pans de murs, la cheminée debout, le toit tombé dans la pièce.", (28, 790, 1544, 580), vues(3)),
        ("ruin_small_b", "Tour de guet éventrée",
         "Escalier intérieur, plancher à moitié tenu, un second coffre à l'étage.", (28, 1386, 1544, 640), vues(7)),
    ], 2042)


def planches(out, construits, choix):
    out.mkdir(parents=True, exist_ok=True)
    tex = textures()
    taches = {1: lambda: p_gardiens(out), 2: lambda: p_boss(out), 3: lambda: p_blocs(out),
              4: lambda: p_palais(out, tex, construits), 5: lambda: p_quartiers(out, tex, construits),
              7: lambda: p_ruines(out, tex, construits)}
    for n, tache in taches.items():
        if not choix or n in choix:
            tache()


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    choix = {int(n) for a in sys.argv[1:] if a.startswith("--planches=") for n in a.split("=")[1].split(",")}
    exporter_creatures()
    exporter_textures()
    exporter_donnees()
    construits = structures.exporter(HERE)
    if "--sans-planches" not in sys.argv:
        planches(Path(args[0]) if args else SORTIE, construits, choix)


if __name__ == "__main__":
    main()
