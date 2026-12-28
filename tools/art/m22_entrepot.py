"""Entrepôt (M22) : textures et modèles des blocs, texture du Porteur. Dessins originaux, aucun asset repris.

    py -I tools/art/m22_entrepot.py
"""
import json
import random
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/skyzer_beyond"
BLOCK, ENTITY = ASSETS / "textures/block", ASSETS / "textures/entity"
MODELS, STATES, ITEMS = ASSETS / "models/block", ASSETS / "blockstates", ASSETS / "models/item"
NS = "skyzer_beyond:block/"

INK, NAVY, NAVY_HI, NAVY_LO = (17, 19, 31), (52, 56, 80), (69, 74, 102), (35, 38, 58)
GOLD, GOLD_HI, GOLD_LO = (201, 133, 10), (255, 217, 138), (130, 84, 16)
STEEL, STEEL_HI, STEEL_LO = (143, 150, 170), (205, 211, 226), (92, 98, 118)
AMBER, CYAN, GREEN, WOOD = (251, 146, 60), (56, 189, 248), (52, 211, 153), (90, 70, 54)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


def plate(w, h, c=NAVY, seed=1, grain=.05):
    """Tôle : léger grain, arête claire en haut à gauche, sombre en bas à droite."""
    r = random.Random(seed)
    im = Image.new("RGBA", (w, h))
    for y in range(h):
        for x in range(w):
            k = 1 + (r.random() - .5) * 2 * grain + (.04 if (y // 4) % 2 else 0)
            im.putpixel((x, y), shade(c, k) + (255,))
    d = ImageDraw.Draw(im)
    d.line([(0, 0), (w - 1, 0)], fill=shade(c, 1.35))
    d.line([(0, 0), (0, h - 1)], fill=shade(c, 1.25))
    d.line([(0, h - 1), (w - 1, h - 1)], fill=shade(c, .62))
    d.line([(w - 1, 0), (w - 1, h - 1)], fill=shade(c, .68))
    return im


def frame(im, t=2, c=GOLD):
    d = ImageDraw.Draw(im)
    w, h = im.size
    d.rectangle([0, 0, w - 1, h - 1], outline=shade(c, .62))
    d.rectangle([1, 1, w - 2, h - 2], outline=c)
    d.line([(1, 1), (w - 2, 1)], fill=GOLD_HI)
    if t > 2:
        d.rectangle([2, 2, w - 3, h - 3], outline=shade(c, .8))
    for x, y in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
        d.point((x, y), fill=GOLD_HI)
    return im


def rect(d, c, *boxes):
    for x, y, w, h in boxes:
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=c)


def textures():
    out = {}
    # rack : flancs, fond des cases, cadre de façade
    side = frame(plate(32, 32, seed=3))
    d = ImageDraw.Draw(side)
    rect(d, NAVY_LO, (6, 6, 20, 9), (6, 17, 20, 9))
    rect(d, NAVY_HI, (6, 15, 20, 1), (6, 26, 20, 1))
    for y in (8, 10, 12, 19, 21, 23):
        rect(d, INK, (9, y, 14, 1))
    out["warehouse_rack_side"] = side
    top = frame(plate(32, 32, seed=4))
    d = ImageDraw.Draw(top)
    rect(d, NAVY_LO, (7, 7, 18, 18))
    rect(d, NAVY_HI, (9, 9, 14, 14))
    rect(d, NAVY, (10, 10, 12, 12))
    rect(d, GOLD, (15, 7, 2, 2), (15, 23, 2, 2), (7, 15, 2, 2), (23, 15, 2, 2))
    out["warehouse_rack_top"] = top
    back = plate(32, 32, (30, 33, 52), 5, .07)
    d = ImageDraw.Draw(back)
    for y in range(3, 32, 4):
        rect(d, (24, 26, 42), (0, y, 32, 1))
    # plaquette sombre sous chaque objet : la quantité s'y lit
    for x in (3, 17):
        for y in (12, 26):
            rect(d, INK, (x, y, 12, 4))
            rect(d, GOLD_LO, (x, y - 1, 12, 1))
    out["warehouse_rack_niche"] = back
    out["warehouse_gold"] = plate(16, 16, GOLD, 6, .08)
    out["warehouse_steel"] = plate(16, 16, STEEL, 7, .05)
    out["warehouse_plate"] = plate(32, 32, seed=8)
    out["warehouse_dark"] = plate(16, 16, NAVY_LO, 9, .05)

    # rail : traverse, plaque tournante
    out["warehouse_sleeper"] = plate(16, 16, WOOD, 10, .10)
    t = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(t)
    d.ellipse([1, 1, 30, 30], fill=NAVY_LO, outline=GOLD_LO)
    d.ellipse([3, 3, 28, 28], fill=NAVY, outline=GOLD)
    d.ellipse([8, 8, 23, 23], fill=NAVY_LO, outline=STEEL_LO)
    d.ellipse([13, 13, 18, 18], fill=GOLD, outline=GOLD_HI)
    for x, y in ((15, 4), (15, 26), (4, 15), (26, 15)):
        rect(d, GOLD_HI, (x, y, 2, 2))
    out["warehouse_turntable"] = t
    # câble : gaine bleu nuit, filet cyan
    c = plate(16, 16, (47, 74, 104), 11, .05)
    d = ImageDraw.Draw(c)
    rect(d, CYAN, (0, 7, 16, 2))
    rect(d, (125, 220, 255), (2, 7, 2, 1), (9, 8, 2, 1))
    rect(d, (30, 48, 70), (0, 4, 16, 1), (0, 11, 16, 1))
    out["warehouse_cable"] = c
    core = frame(plate(16, 16, (47, 74, 104), 12, .05), c=CYAN)
    out["warehouse_cable_core"] = core

    # garage
    g = frame(plate(32, 32, seed=13))
    d = ImageDraw.Draw(g)
    for i in range(6):
        rect(d, NAVY_LO, (6, 8 + i * 3, 20, 2))
        rect(d, NAVY_HI, (6, 10 + i * 3, 20, 1))
    rect(d, CYAN, (13, 27, 6, 1))
    out["warehouse_garage_side"] = g
    out["warehouse_garage_inside"] = plate(32, 32, (40, 43, 63), 14, .06)
    top = frame(plate(32, 32, seed=15))
    d = ImageDraw.Draw(top)
    # éclair : l'énergie entre ici
    rect(d, INK, (7, 5, 18, 22))
    d.polygon([(18, 6), (10, 17), (15, 17), (13, 25), (22, 13), (17, 13), (20, 6)], fill=AMBER)
    out["warehouse_garage_top"] = top
    out["warehouse_light"] = Image.new("RGBA", (16, 16), (255, 205, 130, 255))

    # hub : flèche qui entre (vert), flèche qui sort (bleu)
    front = frame(plate(32, 32, (29, 32, 51), 16, .04), 3)
    d = ImageDraw.Draw(front)
    rect(d, INK, (5, 5, 22, 22))
    rect(d, GREEN, (8, 7, 4, 7), (6, 14, 8, 2), (7, 16, 6, 1), (8, 17, 4, 1), (9, 18, 2, 1), (6, 22, 8, 2))
    rect(d, CYAN, (20, 12, 4, 7), (18, 10, 8, 2), (19, 9, 6, 1), (20, 8, 4, 1), (21, 7, 2, 1), (18, 22, 8, 2))
    rect(d, (30, 36, 58), (15, 7, 2, 18))
    out["warehouse_hub_front"] = front
    hs = frame(plate(32, 32, seed=17))
    d = ImageDraw.Draw(hs)
    rect(d, INK, (7, 8, 18, 6), (7, 18, 18, 6))
    rect(d, GREEN, (7, 14, 18, 1))
    rect(d, CYAN, (7, 24, 18, 1))
    out["warehouse_hub_side"] = hs
    ht = frame(plate(32, 32, seed=18), 3)
    d = ImageDraw.Draw(ht)
    rect(d, NAVY_LO, (6, 6, 20, 20))
    rect(d, GOLD_LO, (6, 6, 20, 1), (6, 25, 20, 1), (6, 6, 1, 20), (25, 6, 1, 20))
    for i in range(4):
        rect(d, INK, (9, 9 + i * 4, 14, 2))
    out["warehouse_hub_top"] = ht

    for n, im in out.items():
        im.save(BLOCK / f"{n}.png")

    # Porteur : matières 16 x 16, 4 par rangée, dans l'ordre de PorterModel.Skin
    sheet = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    shell = plate(16, 16, (59, 66, 105), 21, .05)
    ImageDraw.Draw(shell).line([(0, 11), (15, 11)], fill=(43, 48, 79))
    crest = Image.new("RGBA", (16, 16), (26, 29, 46, 255))
    d = ImageDraw.Draw(crest)
    d.polygon([(8, 0), (15, 4), (15, 11), (8, 15), (1, 11), (1, 4)], fill=(251, 191, 36))
    d.polygon([(8, 2), (13, 5), (13, 10), (8, 13), (3, 10), (3, 5)], fill=(168, 85, 247))
    d.polygon([(8, 5), (10, 7), (8, 10), (5, 7)], fill=(255, 243, 200))
    skins = [shell, plate(16, 16, (196, 134, 34), 22, .07), plate(16, 16, (170, 178, 197), 23, .05), plate(16, 16, (222, 225, 235), 24, .03),
             plate(16, 16, (224, 122, 34), 25, .06), plate(16, 16, (20, 23, 38), 26, .04), Image.new("RGBA", (16, 16), (255, 200, 80, 255)),
             Image.new("RGBA", (16, 16), (255, 70, 55, 255)), crest]
    for i, s in enumerate(skins):
        sheet.paste(s, (i % 4 * 16, i // 4 * 16))
    sheet.save(ENTITY / "porter.png")


def fit(e):
    """Une face hors du bloc sans découpe lirait la texture voisine dans l'atlas : on ramène sa découpe automatique dans la sienne."""
    (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
    auto = {"down": (x1, 16 - z2, x2, 16 - z1), "up": (x1, z1, x2, z2), "north": (16 - x2, 16 - y2, 16 - x1, 16 - y1),
            "south": (x1, 16 - y2, x2, 16 - y1), "west": (z1, 16 - y2, z2, 16 - y1), "east": (16 - z2, 16 - y2, 16 - z1, 16 - y1)}
    for side, face in e["faces"].items():
        u1, v1, u2, v2 = auto[side]
        if "uv" in face or min(u1, v1) >= 0 and max(u2, v2) <= 16:
            continue

        def slide(lo, hi):
            if hi - lo >= 16:
                return 0, 16
            d = -lo if lo < 0 else min(0, 16 - hi)
            return round(lo + d, 3), round(hi + d, 3)

        (u1, u2), (v1, v2) = slide(u1, u2), slide(v1, v2)
        face["uv"] = [u1, v1, u2, v2]
    return e


def el(a, b, faces, **k):
    return fit({"from": a, "to": b, "faces": {s: dict(v) for s, v in faces.items()}, **k})


def f(tex, uv=None, cull=None):
    o = {"texture": "#" + tex}
    if uv:
        o["uv"] = uv
    if cull:
        o["cullface"] = cull
    return o


def full(a, b, tex, skip=()):
    return el(a, b, {s: f(tex) for s in ("north", "south", "east", "west", "up", "down") if s not in skip})


def model(name, textures, elements, **k):
    tx = {key: NS + v for key, v in textures.items()}
    (MODELS / f"{name}.json").write_text(json.dumps({"parent": "minecraft:block/block", "textures": tx, "elements": elements, **k}, indent=1), "utf-8")


def item(name, parent):
    (ITEMS / f"{name}.json").write_text(json.dumps({"parent": NS + parent}, indent=1), "utf-8")


def state(name, data):
    (STATES / f"{name}.json").write_text(json.dumps(data, indent=1), "utf-8")


ROT = {"north": 0, "east": 90, "south": 180, "west": 270}


def facing(name):
    state(name, {"variants": {f"facing={d}": {"model": NS + name, **({"y": y} if y else {})} for d, y in ROT.items()}})


def rotated(model_name, d):
    return {"model": NS + model_name, **({"y": ROT[d]} if ROT[d] else {})}


def models():
    # rack : un cube dont la façade nord est creusée de quatre cases
    shell = el([0, 0, 0], [16, 16, 16], {
        "south": f("side", cull="south"), "east": f("side", cull="east"), "west": f("side", cull="west"),
        "up": f("top", cull="up"), "down": f("top", cull="down")})
    niche = el([1, 1, 3], [15, 15, 3], {"north": f("niche", [1, 1, 15, 15])})
    bars = [full([0, 15, 0], [16, 16, 3], "gold", ("up", "east", "west", "south")), full([0, 0, 0], [16, 1, 3], "gold", ("down", "east", "west", "south")),
            full([0, 1, 0], [1, 15, 3], "gold", ("west", "south", "up", "down")), full([15, 1, 0], [16, 15, 3], "gold", ("east", "south", "up", "down")),
            full([7.5, 1, .3], [8.5, 15, 3], "steel", ("south", "up", "down")), full([1, 7.5, .3], [15, 8.5, 3], "steel", ("south", "east", "west"))]
    model("warehouse_rack", {"particle": "warehouse_plate", "side": "warehouse_rack_side", "top": "warehouse_rack_top", "niche": "warehouse_rack_niche",
                             "gold": "warehouse_gold", "steel": "warehouse_steel"}, [shell, niche] + bars)
    facing("warehouse_rack")
    item("warehouse_rack", "warehouse_rack")

    # rail : une demi-voie par raccord, une plaque tournante dès que le robot peut y pivoter
    rail_tx = {"particle": "warehouse_steel", "steel": "warehouse_steel", "wood": "warehouse_sleeper", "plate": "warehouse_turntable", "gold": "warehouse_gold"}
    rods = lambda z0, z1: [full([3, 1, z0], [4, 2.5, z1], "steel"), full([12, 1, z0], [13, 2.5, z1], "steel")]
    sleepers = [full([1.5, 0, 1], [14.5, 1, 3], "wood", ("down",)), full([1.5, 0, 5], [14.5, 1, 7], "wood", ("down",))]
    model("warehouse_rail_half", rail_tx, rods(0, 8) + sleepers)
    model("warehouse_rail_arm", rail_tx, rods(0, 3) + sleepers[:1])
    disc = el([.5, 0, .5], [15.5, 1.6, 15.5], {"up": f("plate", [0, 0, 16, 16])})
    model("warehouse_rail_plate", rail_tx, [disc, full([1.5, 0, 5.5], [14.5, 1.55, 10.5], "gold", ("up", "down")), full([5.5, 0, 1.5], [10.5, 1.55, 14.5], "gold", ("up", "down")),
                                        full([3.5, 0, 3.5], [12.5, 1.55, 12.5], "gold", ("up", "down"))])
    model("warehouse_rail_item", rail_tx, rods(0, 16) + [full([1.5, 0, z], [14.5, 1, z + 2], "wood") for z in (1, 5, 9, 13)],
          display={"gui": {"rotation": [30, 225, 0], "translation": [0, 3, 0], "scale": [.625, .625, .625]}})
    cable_tx = {"particle": "warehouse_cable", "wire": "warehouse_cable", "core": "warehouse_cable_core"}
    arm = lambda y0, y1, z1: el([6, y0, 0], [10, y1, z1], {
        "up": {**f("wire", [0, 6, z1, 10]), "rotation": 90}, "down": {**f("wire", [0, 6, z1, 10]), "rotation": 90},
        "east": f("wire", [0, 6, z1, 10]), "west": f("wire", [0, 6, z1, 10]), "north": f("core", [6, 6, 10, 10])})
    model("warehouse_rail_cable_arm", cable_tx, [arm(.1, 1.9, 6)])
    model("warehouse_rail_cable_core", cable_tx, [el([5.5, .1, 5.5], [10.5, 2, 10.5], {s: f("core") for s in ("north", "south", "east", "west", "up")})])
    dirs = list(ROT)
    corners = [{"north": "true", "east": "true"}, {"north": "true", "west": "true"}, {"south": "true", "east": "true"}, {"south": "true", "west": "true"}]
    no_corner = lambda axis, other: {axis[0]: "true", other[0]: "false", other[1]: "false"}
    parts = [{"when": {"OR": corners}, "apply": {"model": NS + "warehouse_rail_plate"}}]
    for d in dirs:
        parts.append({"when": {"OR": [{**c} for c in corners if d in c]}, "apply": rotated("warehouse_rail_arm", d)})
    ns, ew = ("north", "south"), ("east", "west")
    # voie droite, ou bout de voie : les deux moitiés sont dessinées
    for d in ns:
        parts.append({"when": {"OR": [no_corner(ns, ew), no_corner(ns[::-1], ew), {k: "false" for k in dirs}]}, "apply": rotated("warehouse_rail_half", d)})
    for d in ew:
        parts.append({"when": {"OR": [no_corner(ew, ns), no_corner(ew[::-1], ns)]}, "apply": rotated("warehouse_rail_half", d)})
    parts.append({"when": {"cable": "true"}, "apply": {"model": NS + "warehouse_rail_cable_core"}})
    for d in dirs:
        parts.append({"when": {f"cable_{d}": "true"}, "apply": rotated("warehouse_rail_cable_arm", d)})
    state("warehouse_rail", {"multipart": parts})
    item("warehouse_rail", "warehouse_rail_item")

    # câble
    model("warehouse_cable_core", cable_tx, [full([5.5, 5.5, 5.5], [10.5, 10.5, 10.5], "core")])
    model("warehouse_cable_arm", cable_tx, [arm(6, 10, 6)])
    model("warehouse_cable_item", cable_tx, [full([5.5, 5.5, 5.5], [10.5, 10.5, 10.5], "core"), arm(6, 10, 6),
                                              el([6, 6, 10], [10, 10, 16], {**{s: f("wire", [0, 6, 6, 10]) for s in ("east", "west")}, "south": f("core", [6, 6, 10, 10]),
                                                                           **{s: {**f("wire", [0, 6, 6, 10]), "rotation": 90} for s in ("up", "down")}})])
    state("warehouse_cable", {"multipart": [{"apply": {"model": NS + "warehouse_cable_core"}}]
                              + [{"when": {d: "true"}, "apply": rotated("warehouse_cable_arm", d)} for d in dirs]
                              + [{"when": {"up": "true"}, "apply": {"model": NS + "warehouse_cable_arm", "x": 270}},
                                 {"when": {"down": "true"}, "apply": {"model": NS + "warehouse_cable_arm", "x": 90}}]})
    item("warehouse_cable", "warehouse_cable_item")

    # garage : une niche ouverte au nord, des rails dedans
    gx = {"particle": "warehouse_plate", "side": "warehouse_garage_side", "in": "warehouse_garage_inside", "top": "warehouse_garage_top", "gold": "warehouse_gold",
          "steel": "warehouse_steel", "light": "warehouse_light"}
    g = [el([0, 15, 0], [16, 16, 16], {"up": f("top", cull="up"), "down": f("in"), "north": f("gold"), "south": f("gold"), "east": f("gold"), "west": f("gold")}),
         el([0, 0, 0], [16, 1, 16], {"up": f("in"), "down": f("in", cull="down"), "north": f("gold"), "south": f("gold"), "east": f("gold"), "west": f("gold")}),
         el([0, 1, 0], [1, 15, 16], {"west": f("side", [0, 1, 16, 15], "west"), "east": f("in"), "north": f("gold")}),
         el([15, 1, 0], [16, 15, 16], {"east": f("side", [0, 1, 16, 15], "east"), "west": f("in"), "north": f("gold")}),
         el([1, 1, 15], [15, 15, 16], {"south": f("side", [1, 1, 15, 15], "south"), "north": f("in")}),
         full([3, 1, 0], [4, 2.5, 15], "steel", ("south", "down")), full([12, 1, 0], [13, 2.5, 15], "steel", ("south", "down")),
         el([5, 14.8, 5], [11, 15, 11], {"down": {**f("light"), "forge_data": {"block_light": 15, "sky_light": 15}}}),
         el([4, 15.3, -.1], [12, 15.7, 0], {"north": {**f("light"), "forge_data": {"block_light": 15, "sky_light": 15}}})]
    model("warehouse_garage", gx, g)
    facing("warehouse_garage")
    item("warehouse_garage", "warehouse_garage")

    # hub : comptoir plein, façade au nord
    hx = {"particle": "warehouse_plate", "front": "warehouse_hub_front", "side": "warehouse_hub_side", "top": "warehouse_hub_top", "bottom": "warehouse_plate"}
    model("warehouse_hub", hx, [el([0, 0, 0], [16, 16, 16], {
        "north": f("front", cull="north"), "south": f("side", cull="south"), "east": f("side", cull="east"), "west": f("side", cull="west"),
        "up": f("top", cull="up"), "down": f("bottom", cull="down")})])
    facing("warehouse_hub")
    item("warehouse_hub", "warehouse_hub")


if __name__ == "__main__":
    textures()
    models()
    print("ok")
