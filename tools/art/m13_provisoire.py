"""Visuels PROVISOIRES de M13 (en attente de validation de Killian) : textures, modèles, modèles GeckoLib et
animations. Tout est dessiné ici, rien n'est extrait d'un autre mod.

Usage : python tools/art/m13_provisoire.py   (depuis n'importe où ; PIL requis)

PÉRIMÉ : les visuels des entités et des objets (art/modeles/) sont validés par Killian le 2026-12-10 et plusieurs
blocs ont été retouchés depuis. Le script n'écrit plus que les fichiers absents : il n'écrase jamais rien.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/skyzer_beyond"
NS = "skyzer_beyond:"

SAP = (29, 158, 117)
SAP_LIGHT = (126, 224, 184)
SAP_DARK = (15, 92, 70)
STONE = (86, 90, 92)
STONE_PALE = (156, 154, 142)
BRASS = (201, 133, 10)
FUSION = (139, 92, 246)
FUSION_BLUE = (120, 205, 235)
DEEP = (62, 62, 68)


def out_json(path, data):
    if path.exists():
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def save(img, path):
    # les textures de blocs sont définitives (art/modeles/blocs/) : ne jamais en recréer
    if path.exists() or path.parent.name == "block":
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def shade(c, d):
    return tuple(max(0, min(255, v + d)) for v in c)


def noise(color, size=16, amp=10, seed=0, border=True):
    rng = random.Random(seed)
    img = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            d = rng.randint(-amp, amp)
            if border and (x in (0, size - 1) or y in (0, size - 1)):
                d -= 18
            img.putpixel((x, y), shade(color, d) + (255,))
    return img


def facets(color, light, dark, seed):
    img = noise(color, seed=seed, amp=8)
    d = ImageDraw.Draw(img)
    rng = random.Random(seed * 7 + 1)
    for _ in range(6):
        x, y = rng.randint(1, 11), rng.randint(1, 11)
        d.polygon([(x, y + 3), (x + 2, y), (x + 4, y + 3)], fill=light + (255,))
        d.line([(x, y + 3), (x + 4, y + 3)], fill=dark + (255,))
    return img


def spikes(height, count):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    xs = {1: [8], 2: [6, 10], 3: [4, 8, 12], 4: [3, 7, 10, 13]}[count]
    for i, x in enumerate(xs):
        h = height - (0 if x in (7, 8) else 2)
        d.polygon([(x - 2, 15), (x - 1, 16 - h + 2), (x, 16 - h), (x + 1, 16 - h + 2), (x + 2, 15)], fill=SAP + (255,))
        d.line([(x - 1, 14), (x - 1, 16 - h + 2)], fill=SAP_LIGHT + (255,))
        d.line([(x + 1, 14), (x + 1, 16 - h + 3)], fill=SAP_DARK + (255,))
    return img


def ore():
    img = noise(DEEP, seed=11, amp=12, border=False)
    d = ImageDraw.Draw(img)
    for x, y in [(2, 3), (9, 2), (11, 9), (4, 10), (7, 6)]:
        d.rectangle([x, y, x + 2, y + 1], fill=FUSION + (255,))
        d.point((x + 1, y), fill=FUSION_BLUE + (255,))
    return img


def gem(color, light, dark):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(8, 1), (13, 6), (10, 14), (5, 14), (3, 6)], fill=color + (255,), outline=dark + (255,))
    d.line([(8, 2), (6, 7), (7, 13)], fill=light + (255,))
    return img


def lump(color, light, dark, seed):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(4, 4), (9, 2), (13, 6), (14, 11), (9, 14), (3, 12), (2, 8)], fill=color + (255,), outline=dark + (255,))
    rng = random.Random(seed)
    for _ in range(10):
        d.point((rng.randint(4, 11), rng.randint(4, 11)), fill=light + (255,))
    return img


def ingot(color, light, dark):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(1, 10), (5, 5), (15, 5), (11, 10)], fill=light + (255,), outline=dark + (255,))
    d.polygon([(1, 10), (11, 10), (11, 13), (1, 13)], fill=color + (255,), outline=dark + (255,))
    d.polygon([(11, 10), (15, 5), (15, 8), (11, 13)], fill=shade(color, -30) + (255,), outline=dark + (255,))
    return img


def door(opened):
    if opened:
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for i in range(2, 16, 5):
            img.putpixel((i, i), SAP_LIGHT + (255,))
        return img
    img = noise(STONE, seed=21, amp=7)
    d = ImageDraw.Draw(img)
    d.line([(8, 0), (8, 15)], fill=SAP + (255,))
    d.line([(4, 3), (8, 8), (12, 3)], fill=SAP + (255,))
    d.line([(4, 13), (8, 8), (12, 13)], fill=SAP_DARK + (255,))
    return img


def socket(kind, charged):
    img = noise(STONE_PALE, seed=31, amp=8)
    d = ImageDraw.Draw(img)
    core = SAP_LIGHT if charged else SAP_DARK
    if kind == "top":
        d.ellipse([4, 4, 11, 11], outline=BRASS + (255,), fill=core + (255,))
    elif kind == "front":
        d.rectangle([5, 4, 10, 11], outline=BRASS + (255,), fill=core + (255,))
    else:
        d.rectangle([2, 11, 13, 12], fill=BRASS + (255,))
        d.rectangle([7, 4, 8, 10], fill=core + (255,))
    return img


def blocks():
    tex, models, states = ASSETS / "textures", ASSETS / "models", ASSETS / "blockstates"
    cubes = {
        "sap_crystal_block": facets(SAP, SAP_LIGHT, SAP_DARK, 1),
        "budding_sap_crystal": facets(SAP_DARK, SAP_LIGHT, (8, 50, 38), 2),
        "fusionite_ore": ore(),
        "raw_fusionite_block": facets((98, 70, 150), FUSION, (55, 38, 90), 3),
        "fusionite_block": facets((86, 170, 200), FUSION_BLUE, (45, 100, 130), 4),
    }
    for name, img in cubes.items():
        save(img, tex / f"block/{name}.png")
        out_json(models / f"block/{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + f"block/{name}"}})
        out_json(states / f"{name}.json", {"variants": {"": {"model": NS + f"block/{name}"}}})
        out_json(models / f"item/{name}.json", {"parent": NS + f"block/{name}"})

    rotations = {"down": {"x": 180}, "east": {"x": 90, "y": 90}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
                 "up": {}, "west": {"x": 90, "y": 270}}
    for name, height, count in [("small_sap_bud", 5, 2), ("medium_sap_bud", 8, 3), ("large_sap_bud", 11, 3),
                                ("sap_crystal_cluster", 15, 4)]:
        save(spikes(height, count), tex / f"block/{name}.png")
        out_json(models / f"block/{name}.json", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                                                 "textures": {"cross": NS + f"block/{name}"}})
        out_json(states / f"{name}.json", {"variants": {f"facing={f}": {"model": NS + f"block/{name}", **r}
                                                        for f, r in rotations.items()}})
        out_json(models / f"item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": NS + f"block/{name}"}})

    for opened in (False, True):
        name = "sap_door_open" if opened else "sap_door"
        save(door(opened), tex / f"block/{name}.png")
        face = {"texture": "#all"}
        model = {"parent": "minecraft:block/block", "textures": {"all": NS + f"block/{name}", "particle": NS + "block/sap_door"},
                 "elements": [{"from": [0, 0, 5], "to": [16, 16, 11],
                               "faces": {f: face for f in ("north", "south", "east", "west", "up", "down")}}]}
        if opened:
            model["render_type"] = "minecraft:cutout"
        out_json(models / f"block/{name}.json", model)
    out_json(states / "sap_door.json", {"variants": {
        f"axis={axis},open={str(o).lower()}": {"model": NS + ("block/sap_door_open" if o else "block/sap_door"),
                                               **({"y": 90} if axis == "z" else {})}
        for axis in ("x", "z") for o in (False, True)}})
    out_json(models / "item/sap_door.json", {"parent": NS + "block/sap_door"})

    for charged in (False, True):
        suffix = "_charged" if charged else ""
        for kind in ("top", "front", "side"):
            save(socket(kind, charged), tex / f"block/sap_socket_{kind}{suffix}.png")
        out_json(models / f"block/sap_socket{suffix}.json", {"parent": "minecraft:block/orientable", "textures": {
            "top": NS + f"block/sap_socket_top{suffix}", "front": NS + f"block/sap_socket_front{suffix}",
            "side": NS + f"block/sap_socket_side{suffix}"}})
    facing = {"north": 0, "east": 90, "south": 180, "west": 270}
    out_json(states / "sap_socket.json", {"variants": {
        f"charged={str(c).lower()},facing={f}": {"model": NS + ("block/sap_socket_charged" if c else "block/sap_socket"),
                                                **({"y": y} if y else {})}
        for c in (False, True) for f, y in facing.items()}})
    out_json(models / "item/sap_socket.json", {"parent": NS + "block/sap_socket"})

    for name, img in [("sap_crystal", gem(SAP, SAP_LIGHT, SAP_DARK)),
                      ("raw_fusionite", lump((98, 70, 150), FUSION_BLUE, (55, 38, 90), 5)),
                      ("refined_fusionite", ingot((86, 170, 200), FUSION_BLUE, (45, 100, 130)))]:
        save(img, tex / f"item/{name}.png")
        out_json(models / f"item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": NS + f"item/{name}"}})
    for kind in ("warden", "sapcaster", "drone", "colossus"):
        out_json(models / f"item/sentinel_{kind}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})


# --- Sentinelles : os et cubes (origine, taille, couleur) en pixels, la tête regarde vers -Z --------------------

def bone(name, pivot, cubes, parent=None):
    return {"name": name, "pivot": pivot, "cubes": cubes, "parent": parent}


def warden():
    return 128, [
        bone("root", [0, 0, 0], []),
        bone("body", [0, 14, 0], [((-6, 14, -3), (12, 14, 6), STONE_PALE), ((-3, 18, -4), (6, 6, 1), SAP)], "root"),
        bone("head", [0, 28, 0], [((-4, 28, -4), (8, 8, 8), STONE_PALE), ((-3, 31, -5), (6, 2, 1), SAP_LIGHT)], "body"),
        bone("right_arm", [-6, 26, 0], [((-10, 12, -2), (4, 16, 4), STONE)], "body"),
        bone("left_arm", [6, 26, 0], [((6, 12, -2), (4, 16, 4), STONE), ((7, 10, -7), (2, 18, 12), BRASS)], "body"),
        bone("right_leg", [-3, 14, 0], [((-5, 0, -2), (4, 14, 4), STONE)], "root"),
        bone("left_leg", [3, 14, 0], [((1, 0, -2), (4, 14, 4), STONE)], "root"),
    ]


def sapcaster():
    return 128, [
        bone("root", [0, 0, 0], []),
        bone("body", [0, 12, 0], [((-4, 12, -2), (8, 12, 4), STONE), ((-2, 15, -3), (4, 4, 1), SAP)], "root"),
        bone("head", [0, 24, 0], [((-4, 24, -4), (8, 7, 8), STONE_PALE), ((-1, 27, -5), (2, 2, 1), SAP_LIGHT),
                                  ((-1, 31, -1), (2, 3, 2), SAP)], "body"),
        bone("right_arm", [-4, 22, 0], [((-7, 12, -1), (3, 11, 3), STONE)], "body"),
        bone("left_arm", [4, 22, 0], [((4, 12, -1), (3, 11, 3), STONE), ((4, 8, -2), (4, 4, 5), SAP)], "body"),
        bone("right_leg", [-2, 12, 0], [((-4, 0, -2), (3, 12, 3), STONE)], "root"),
        bone("left_leg", [2, 12, 0], [((1, 0, -2), (3, 12, 3), STONE)], "root"),
    ]


def drone():
    return 32, [
        bone("root", [0, 0, 0], []),
        bone("body", [0, 4, 0], [((-3, 1, -3), (6, 6, 6), BRASS), ((-1, 3, -4), (2, 2, 1), SAP_LIGHT)], "root"),
        bone("right_wing", [-3, 5, 0], [((-7, 5, -2), (4, 1, 4), STONE_PALE)], "body"),
        bone("left_wing", [3, 5, 0], [((3, 5, -2), (4, 1, 4), STONE_PALE)], "body"),
    ]


def colossus():
    return 256, [
        bone("root", [0, 0, 0], []),
        bone("body", [0, 30, 0], [((-14, 30, -8), (28, 30, 16), STONE_PALE), ((-6, 40, -10), (12, 12, 2), SAP),
                                  ((-10, 24, -5), (20, 6, 10), STONE)], "root"),
        bone("head", [0, 60, -2], [((-8, 60, -9), (16, 14, 14), STONE_PALE), ((-6, 66, -10), (12, 3, 1), SAP_LIGHT),
                                   ((-9, 74, -3), (4, 6, 4), SAP), ((5, 74, -3), (4, 6, 4), SAP)], "body"),
        bone("right_arm", [-14, 56, 0], [((-24, 26, -5), (10, 32, 10), STONE), ((-25, 14, -6), (12, 12, 12), BRASS)], "body"),
        bone("left_arm", [14, 56, 0], [((14, 26, -5), (10, 32, 10), STONE), ((13, 14, -6), (12, 12, 12), BRASS)], "body"),
        bone("right_leg", [-7, 30, 0], [((-13, 0, -5), (10, 30, 10), STONE)], "root"),
        bone("left_leg", [7, 30, 0], [((3, 0, -5), (10, 30, 10), STONE)], "root"),
    ]


def entity(name, spec):
    size, bones = spec
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    rng = random.Random(name)
    x = y = row = 0
    out = []
    top = 0
    for b in bones:
        cubes = []
        for origin, dims, color in b["cubes"]:
            w, h, dp = dims
            bw, bh = 2 * (w + dp), dp + h
            if x + bw > size:
                x, y, row = 0, y + row, 0
            assert y + bh <= size, f"{name} : texture {size} trop petite"
            for fx, fy, fw, fh, light in [(x + dp, y, w, dp, 18), (x + dp + w, y, w, dp, -30), (x, y + dp, dp, h, -12),
                                          (x + dp, y + dp, w, h, 0), (x + dp + w, y + dp, dp, h, -18),
                                          (x + 2 * dp + w, y + dp, w, h, -24)]:
                for py in range(fy, fy + fh):
                    for px in range(fx, fx + fw):
                        edge = -14 if fw > 2 and fh > 2 and (px in (fx, fx + fw - 1) or py in (fy, fy + fh - 1)) else 0
                        img.putpixel((px, py), shade(color, light + edge + rng.randint(-6, 6)) + (255,))
            cubes.append({"origin": list(origin), "size": list(dims), "uv": [x, y]})
            top = max(top, origin[1] + h)
            x += bw
            row = max(row, bh)
        entry = {"name": b["name"], "pivot": b["pivot"]}
        if b["parent"]:
            entry["parent"] = b["parent"]
        if cubes:
            entry["cubes"] = cubes
        out.append(entry)
    del d
    save(img, ASSETS / f"textures/entity/{name}.png")
    height = math.ceil(top / 16) + 1
    out_json(ASSETS / f"geo/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.{name}", "texture_width": size, "texture_height": size,
                        "visible_bounds_width": height + 1, "visible_bounds_height": height,
                        "visible_bounds_offset": [0, height / 2, 0]},
        "bones": out}]})


# --- animations -----------------------------------------------------------------------------------------------

def frames(**tracks):
    """frames(right_arm__rotation={0: [0,0,0], 0.5: [-90,0,0]})"""
    bones = {}
    for key, values in tracks.items():
        b, channel = key.split("__")
        bones.setdefault(b, {})[channel] = {str(float(t)): v for t, v in values.items()}
    return bones


def anim(length, bones, loop=False):
    a = {"animation_length": length, "bones": bones}
    if loop:
        a["loop"] = True
    return a


def walker(extra):
    base = {
        "idle": anim(3.0, frames(body__position={0: [0, 0, 0], 1.5: [0, 0.4, 0], 3: [0, 0, 0]}), True),
        "walk": anim(1.2, frames(right_leg__rotation={0: [25, 0, 0], 0.6: [-25, 0, 0], 1.2: [25, 0, 0]},
                                 left_leg__rotation={0: [-25, 0, 0], 0.6: [25, 0, 0], 1.2: [-25, 0, 0]},
                                 right_arm__rotation={0: [-18, 0, 0], 0.6: [18, 0, 0], 1.2: [-18, 0, 0]},
                                 left_arm__rotation={0: [18, 0, 0], 0.6: [-18, 0, 0], 1.2: [18, 0, 0]}), True),
        "dormant": anim(1.0, frames(body__rotation={0: [18, 0, 0]}, head__rotation={0: [28, 0, 0]},
                                    right_arm__rotation={0: [-8, 0, 0]}, left_arm__rotation={0: [-8, 0, 0]}), True),
        "wake": anim(0.8, frames(body__rotation={0: [18, 0, 0], 0.8: [0, 0, 0]},
                                 head__rotation={0: [28, 0, 0], 0.4: [-8, 0, 0], 0.8: [0, 0, 0]})),
    }
    base.update(extra)
    return base


def animations():
    sets = {
        "sentinel_warden": walker({
            "attack": anim(0.6, frames(right_arm__rotation={0: [0, 0, 0], 0.2: [-130, 0, 0], 0.4: [-40, 0, 0], 0.6: [0, 0, 0]}))}),
        "sentinel_sapcaster": walker({
            "charge": anim(1.5, frames(left_arm__rotation={0: [0, 0, 0], 0.5: [-90, 0, 0], 1.5: [-90, 0, 0]},
                                       head__position={0: [0, 0, 0], 1.5: [0, 1, 0]})),
            "fire": anim(0.5, frames(left_arm__rotation={0: [-90, 0, 0], 0.1: [-110, 0, 0], 0.5: [0, 0, 0]}))}),
        "sentinel_drone": {
            "fly": anim(0.4, frames(right_wing__rotation={0: [0, 0, 25], 0.2: [0, 0, -25], 0.4: [0, 0, 25]},
                                    left_wing__rotation={0: [0, 0, -25], 0.2: [0, 0, 25], 0.4: [0, 0, -25]},
                                    body__position={0: [0, 0, 0], 0.2: [0, 0.5, 0], 0.4: [0, 0, 0]}), True),
            "dive": anim(0.5, frames(body__rotation={0: [0, 0, 0], 0.2: [40, 0, 0], 0.5: [0, 0, 0]})),
            "dormant": anim(1.0, frames(right_wing__rotation={0: [0, 0, -70]}, left_wing__rotation={0: [0, 0, 70]}), True),
            "wake": anim(0.5, frames(body__position={0: [0, -2, 0], 0.5: [0, 0, 0]}))},
        "sentinel_colossus": walker({
            "sweep": anim(1.0, frames(left_arm__rotation={0: [0, 0, 0], 0.4: [-100, -40, 0], 0.7: [-80, 50, 0], 1.0: [0, 0, 0]})),
            "slam": anim(1.2, frames(right_arm__rotation={0: [0, 0, 0], 0.5: [-170, 0, 0], 0.7: [-45, 0, 0], 1.2: [0, 0, 0]},
                                     left_arm__rotation={0: [0, 0, 0], 0.5: [-170, 0, 0], 0.7: [-45, 0, 0], 1.2: [0, 0, 0]},
                                     body__rotation={0: [0, 0, 0], 0.5: [-12, 0, 0], 0.7: [25, 0, 0], 1.2: [0, 0, 0]}))}),
    }
    for name, anims in sets.items():
        out_json(ASSETS / f"animations/entity/{name}.animation.json", {"format_version": "1.8.0", "animations": anims})


if __name__ == "__main__":
    blocks()
    for n, s in [("sentinel_warden", warden()), ("sentinel_sapcaster", sapcaster()), ("sentinel_drone", drone()),
                 ("sentinel_colossus", colossus())]:
        entity(n, s)
    animations()
    print("ok")
