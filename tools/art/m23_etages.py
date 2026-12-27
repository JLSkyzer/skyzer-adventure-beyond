"""Entrepôt (M23) : pente, monte-charge, porte automatique, rail à sens unique, feu. Textures, modèles, recettes, étiquettes, noms.
Dessins originaux.

    py -I tools/art/m23_etages.py
"""
import importlib.util
import json
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("m22", HERE / "m22_entrepot.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)
DATA = m.ASSETS.parents[1] / "data"
RED, GREEN = (255, 74, 60), (66, 226, 140)
LIT = {"forge_data": {"block_light": 15, "sky_light": 15}}
CUT = {"render_type": "minecraft:cutout"}
PLATE = m.NS + "warehouse_plate"

NAMES = {
    "warehouse_slope": ("Rail en pente", "Sloped Rail"),
    "warehouse_lift": ("Monte-charge", "Freight Lift"),
    "warehouse_door": ("Porte automatique", "Automatic Door"),
    "warehouse_one_way": ("Rail à sens unique", "One-way Rail"),
    "warehouse_signal": ("Feu de rail", "Rail Signal"),
}
TEXTS = {
    "skyzer_beyond.warehouse.status.no_return": ("Un rail à sens unique empêche le Porteur de revenir.", "A one-way rail stops the Porter from coming back."),
}
IRON, STEEL_PLATE, RAIL = {"tag": "forge:ingots/iron"}, {"tag": "forge:plates/iron"}, {"item": "skyzer_beyond:warehouse_rail"}
RECIPES = {
    "slope": (["  R", " RI", "RII"], {"R": RAIL, "I": IRON}, 3),
    "lift": (["I I", "PCP", "I I"], {"I": IRON, "P": STEEL_PLATE, "C": {"item": "minecraft:chain"}}, 4),
    "door": (["PRP", "PTP", "PLP"], {"P": STEEL_PLATE, "R": {"tag": "forge:dusts/redstone"}, "T": {"item": "create:electron_tube"}, "L": RAIL}, 1),
    "one_way": (["R", "A"], {"R": RAIL, "A": {"item": "minecraft:arrow"}}, 1),
    "signal": (["T", "R"], {"R": RAIL, "T": {"item": "minecraft:redstone_torch"}}, 1),
}


def textures():
    # chevrons du sens unique : ils pointent vers le nord
    a = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(a)
    for y in (3, 13, 23):
        for k in range(6):
            for w in range(3):
                c = m.CYAN if w < 2 else m.shade(m.CYAN, .6)
                d.point([(15 - k, y + k + w - 1), (16 + k, y + k + w - 1)], fill=c)
    a.save(m.BLOCK / "warehouse_arrow.png")
    for n, c in (("red", RED), ("green", GREEN)):
        s = m.plate(16, 16, c, 41, .05)
        ImageDraw.Draw(s).rectangle([5, 5, 10, 10], fill=m.shade(c, 1.35))
        s.save(m.BLOCK / f"warehouse_signal_{n}.png")
    # battants de la porte : deux vantaux bleu nuit, joint au centre, bandes de danger dorées au bas
    full = m.plate(32, 64, (58, 63, 92), 42, .05)
    d = ImageDraw.Draw(full)
    for x0 in (0, 16):
        d.rectangle([x0 + 2, 4, x0 + 13, 25], fill=m.NAVY_LO, outline=m.shade(m.NAVY_LO, .7))
        d.rectangle([x0 + 4, 8, x0 + 11, 20], fill=(24, 38, 58), outline=m.GOLD_LO)
        d.line([(x0 + 5, 18), (x0 + 10, 10)], fill=(70, 130, 170))
        d.rectangle([x0 + 2, 30, x0 + 13, 48], fill=m.NAVY, outline=m.NAVY_LO)
        d.line([(x0 + 2, 30), (x0 + 13, 30)], fill=m.NAVY_HI)
    for y in range(52, 62):
        for x in range(32):
            full.putpixel((x, y), (m.GOLD if (x + y) // 4 % 2 else m.INK) + (255,))
    d.line([(15, 0), (15, 63)], fill=m.INK)
    d.line([(16, 0), (16, 63)], fill=m.GOLD_LO)
    full.crop((0, 0, 32, 32)).save(m.BLOCK / "warehouse_door_upper.png")
    full.crop((0, 32, 32, 64)).save(m.BLOCK / "warehouse_door_lower.png")


ROD = {"steel": "warehouse_steel", "wood": "warehouse_sleeper"}
GUI = {"gui": {"rotation": [30, 225, 0], "translation": [0, 3, 0], "scale": [.625, .625, .625]}}


def track():
    return [m.full([x, 1, 0], [x + 1, 2.5, 16], "steel", ("down",)) for x in (3, 12)] + [m.full([1.5, 0, z], [14.5, 1, z + 2], "wood", ("down",)) for z in (1, 5, 9, 13)]


def tilted(a, b, tex):
    """Pièce couchée le long de la pente : y est la hauteur au-dessus de la diagonale, z va du haut vers le bas."""
    return {**m.full([a[0], 8 + a[1], a[2]], [b[0], 8 + b[1], b[2]], tex), "rotation": {"origin": [8, 8, 8], "axis": "x", "angle": 45, "rescale": True}}


def models():
    # pente : monte vers le nord
    parts = [tilted([3, .5, -.9], [4, 1.25, 15.1], "steel"), tilted([12, .5, -.9], [13, 1.25, 15.1], "steel")]
    parts += [tilted([1.5, 0, z], [14.5, .5, z + 1.4], "wood") for z in (.6, 4.6, 8.6, 12.6)]
    parts += [tilted([1, -.5, 0], [2, .1, 16], "gold"), tilted([14, -.5, 0], [15, .1, 16], "gold"), tilted([2, -.5, 0], [14, 0, 16], "plate")]
    parts += [m.full([1.1, 0, 14 - 2 * i], [14.9, 2 * i, 16 - 2 * i], "plate", ("down",) if i == 7 else ("down", "north")) for i in range(1, 8)]
    m.model("warehouse_slope", {"particle": "warehouse_plate", "plate": "warehouse_plate", "gold": "warehouse_gold", **ROD}, parts, display={
        "gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [.6, .6, .6]}})
    m.facing("warehouse_slope")

    # monte-charge : quatre montants à crémaillère ; au pied, une assise et des rails dans les deux sens
    posts = []
    for x in (0, 14.5):
        for z in (0, 14.5):
            posts.append(m.full([x, 0, z], [x + 1.5, 16, z + 1.5], "gold", ("up", "down")))
            cx, cz = (1.5 if x == 0 else 14), (1.5 if z == 0 else 14)
            posts += [m.full([cx, y, cz], [cx + .5, y + 1, cz + .5], "steel") for y in (1, 5, 9, 13)]
    ring = [m.full([1.5, 0, 0], [14.5, .5, .5], "steel"), m.full([1.5, 0, 15.5], [14.5, .5, 16], "steel"),
            m.full([0, 0, 1.5], [.5, .5, 14.5], "steel"), m.full([15.5, 0, 1.5], [16, .5, 14.5], "steel")]
    foot = [m.full([1.5, 0, 1.5], [14.5, .6, 14.5], "dark", ("down",)), m.el([2, 0, 2], [14, 1, 14], {"up": m.f("disc", [0, 0, 16, 16])})]
    foot += [m.full([x, 1, z], [x + 1, 2.5, z + 3], "steel", ("down",)) for x in (3, 12) for z in (0, 13)]
    foot += [m.full([x, 1, z], [x + 3, 2.5, z + 1], "steel", ("down",)) for z in (3, 12) for x in (0, 13)]
    tx = {"particle": "warehouse_gold", "gold": "warehouse_gold", "steel": "warehouse_steel", "dark": "warehouse_dark", "disc": "warehouse_turntable"}
    m.model("warehouse_lift", tx, posts + ring, **CUT)
    m.model("warehouse_lift_foot", tx, posts + foot, **CUT)
    m.state("warehouse_lift", {"variants": {"foot=false": {"model": m.NS + "warehouse_lift"}, "foot=true": {"model": m.NS + "warehouse_lift_foot"}}})

    # sens unique et feu : un rail droit, plus son signe
    sign = m.el([4.2, 1.2, 0], [11.8, 1.2, 16], {"up": {**m.f("arrow", [4.2, 0, 11.8, 16]), **LIT}})
    m.model("warehouse_one_way", {"particle": "warehouse_steel", "arrow": "warehouse_arrow", **ROD}, track() + [sign], **CUT, display=GUI)
    m.state("warehouse_one_way", {"variants": {f"facing={d}": m.rotated("warehouse_one_way", d) for d in m.ROT}})
    for n in ("red", "green"):
        lamp = {s: {**m.f("lamp"), **LIT} for s in ("north", "south", "east", "west", "up")}
        post = [m.full([14.4, 0, 7.2], [15.6, 9, 8.8], "dark", ("down",)), m.full([14, 9, 6.6], [16, 13.4, 9.4], "dark"),
                m.el([14.3, 9.6, 6.3], [15.7, 12.8, 9.7], lamp), m.full([13.7, 13.2, 6.2], [16, 13.8, 9.8], "gold"),
                m.el([5, 1.2, 7], [11, 1.4, 9], lamp)]
        m.model(f"warehouse_signal_{n}", {"particle": "warehouse_steel", "lamp": f"warehouse_signal_{n}", "dark": "warehouse_dark", "gold": "warehouse_gold", **ROD}, track() + post, display=GUI)
    m.state("warehouse_signal", {"variants": {f"facing={d},powered={p}": m.rotated("warehouse_signal_" + ("red" if p == "true" else "green"), d) for d in m.ROT for p in ("true", "false")}})

    # porte : battants dans l'axe est-ouest, on passe du nord au sud
    variants = {}
    for half in ("lower", "upper"):
        y0, y1 = (2.6, 16) if half == "lower" else (0, 14)
        frame = [m.full([x, 0, 5.5], [x + 1.5, 16, 10.5], "gold", ("up",) if half == "lower" else ("down",)) for x in (0, 14.5)]
        if half == "lower":
            frame += track()
        else:
            frame += [m.full([0, 14, 5], [16, 16, 11], "gold")]
            frame += [m.el([6, 14.5, z], [10, 15.5, z], {s: {**m.f("light"), **LIT}}) for z, s in ((4.9, "north"), (11.1, "south"))]
        for slide in range(4):
            sh = slide * 6.5 / 3
            leaves = []
            if slide < 3:
                v = [16 - y1, 16 - y0]
                edge = 8 - sh
                leaves = [m.el([1.5, y0, 6.8], [edge, y1, 9.2], {"south": m.f("leaf", [1.5 + sh, v[0], 8, v[1]]), "north": m.f("leaf", [8, v[0], 14.5 - sh, v[1]]),
                                                                    "east": m.f("dark"), "down": m.f("dark")}),
                          m.el([16 - edge, y0, 6.8], [14.5, y1, 9.2], {"south": m.f("leaf", [8, v[0], 14.5 - sh, v[1]]), "north": m.f("leaf", [1.5 + sh, v[0], 8, v[1]]),
                                                                         "west": m.f("dark"), "down": m.f("dark")})]
            name = f"warehouse_door_{half}_{slide}"
            m.model(name, {"particle": "warehouse_plate", "gold": "warehouse_gold", "dark": "warehouse_dark", "light": "warehouse_light",
                           "leaf": f"warehouse_door_{half}", **ROD}, frame + leaves)
            for d in m.ROT:
                variants[f"facing={d},half={half},slide={slide}"] = m.rotated(name, d)
    m.state("warehouse_door", {"variants": variants})

    for n, p in (("warehouse_slope", "warehouse_slope"), ("warehouse_lift", "warehouse_lift_foot"), ("warehouse_one_way", "warehouse_one_way"), ("warehouse_signal", "warehouse_signal_green")):
        m.item(n, p)
    # dans la main, la porte entière, à moitié de sa taille
    halves = [json.loads((m.MODELS / f"warehouse_door_{h}_0.json").read_text("utf-8")) for h in ("lower", "upper")]
    els = []
    for i, h in enumerate(halves):
        for e in h["elements"]:
            e = json.loads(json.dumps(e).replace('"#leaf"', f'"#leaf{i}"'))
            for k in ("from", "to"):
                e[k] = [4 + e[k][0] / 2, (e[k][1] + 16 * i) / 2, 4 + e[k][2] / 2]
            if i == 0 and e["faces"].get("up", {}).get("texture") in ("#steel", "#wood"):
                continue
            els.append(e)
    tx = {**halves[0]["textures"], "leaf0": m.NS + "warehouse_door_lower", "leaf1": m.NS + "warehouse_door_upper"}
    tx.pop("leaf")
    (m.ITEMS / "warehouse_door.json").write_text(json.dumps({"parent": "minecraft:block/block", "textures": tx, "elements": els, "display": {
        "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}}, indent=1), "utf-8")


def data():
    for n, (pattern, key, count) in RECIPES.items():
        (DATA / f"skyzer_beyond/recipes/warehouse/{n}.json").write_text(json.dumps({"type": "minecraft:crafting_shaped", "category": "building", "pattern": pattern, "key": key,
            "result": {"item": f"skyzer_beyond:warehouse_{n}", **({"count": count} if count > 1 else {})}}, indent=2), "utf-8")
    for n in NAMES:
        entry = {"type": "minecraft:item", "name": f"skyzer_beyond:{n}"}
        if n == "warehouse_door":
            entry["conditions"] = [{"condition": "minecraft:block_state_property", "block": f"skyzer_beyond:{n}", "properties": {"half": "lower"}}]
        (DATA / f"skyzer_beyond/loot_tables/blocks/{n}.json").write_text(json.dumps({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [entry]}]}, indent=2), "utf-8")
    p = DATA / "minecraft/tags/blocks/mineable/pickaxe.json"
    raw = p.read_bytes().decode("utf-8")
    eol = "\r\n" if "\r\n" in raw else "\n"
    t = json.loads(raw)
    t["values"] += [f"skyzer_beyond:{n}" for n in NAMES if f"skyzer_beyond:{n}" not in t["values"]]
    p.write_bytes((json.dumps(t, indent=2, ensure_ascii=False) + "\n").replace("\n", eol).encode("utf-8"))
    for lang, col in (("fr_fr", 0), ("en_us", 1)):
        p = m.ASSETS / f"lang/{lang}.json"
        raw = p.read_bytes().decode("utf-8")
        eol = "\r\n" if "\r\n" in raw else "\n"
        have = json.loads(raw)
        new = {**{f"block.skyzer_beyond.{n}": v[col] for n, v in NAMES.items()}, **{k: v[col] for k, v in TEXTS.items()}}
        lines = "".join(f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)},{eol}" for k, v in new.items() if k not in have)
        mark = '  "block.skyzer_beyond.warehouse_rail"'
        assert raw.count(mark) == 1
        raw = raw.replace(mark, lines + mark)
        json.loads(raw)
        p.write_bytes(raw.encode("utf-8"))


textures()
models()
data()
print("ok")
