"""Entrepôt (M24) : Importeur et Exporteur. Textures, modèles, recettes, étiquettes, textes. Dessins originaux.

    py -I tools/art/m24_ports.py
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
COLOR = {"importer": m.GREEN, "exporter": m.CYAN}


def arrow(d, c, x, y, up):
    """Flèche de 10 × 11 points, pointe en haut ou en bas."""
    rows = [(4, 2), (3, 4), (2, 6), (1, 8), (0, 10), (3, 4), (3, 4), (3, 4), (3, 4), (3, 4)]
    for i, (o, w) in enumerate(rows if up else rows[::-1]):
        m.rect(d, c, (x + o, y + i, w, 1))


def textures():
    for name, c in COLOR.items():
        face = m.frame(m.plate(32, 32, seed=51 if name == "importer" else 52))
        d = ImageDraw.Draw(face)
        m.rect(d, m.INK, (6, 5, 20, 15))
        m.rect(d, m.shade(c, .28), (7, 6, 18, 13))
        arrow(d, m.shade(c, .55), 11, 8 if name == "exporter" else 7, name == "exporter")
        arrow(d, c, 11, 7 if name == "exporter" else 8, name == "exporter")
        # trois cases du tampon sous l'écran
        for x in (6, 13, 20):
            m.rect(d, m.INK, (x, 22, 6, 6))
            m.rect(d, m.GOLD_LO, (x, 28, 6, 1))
            m.rect(d, m.shade(m.WOOD, 1.25) if name == "importer" else m.STEEL, (x + 1, 23, 4, 4))
        face.save(m.BLOCK / f"warehouse_{name}_front.png")
        # flanc : deux ouïes et un liseré de la couleur du sens
        side = m.frame(m.plate(32, 32, seed=53))
        d = ImageDraw.Draw(side)
        for y in (9, 13, 17, 21):
            m.rect(d, m.INK, (8, y, 16, 2))
            m.rect(d, m.NAVY_HI, (8, y + 2, 16, 1))
        m.rect(d, m.shade(c, .6), (8, 25, 16, 2))
        m.rect(d, c, (8, 25, 16, 1))
        side.save(m.BLOCK / f"warehouse_{name}_side.png")
        # bouche collée à l'inventaire
        ring = m.plate(16, 16, m.STEEL, 54, .05)
        d = ImageDraw.Draw(ring)
        m.rect(d, m.INK, (4, 4, 8, 8))
        m.rect(d, m.shade(c, .5), (5, 5, 6, 6))
        m.rect(d, c, (6, 6, 4, 4))
        ring.save(m.BLOCK / f"warehouse_{name}_mouth.png")


def models():
    for name in COLOR:
        body = m.el([1, 0, 1], [15, 15, 15], {"north": m.f("front"), "south": m.f("side"), "east": m.f("side"), "west": m.f("side"), "up": m.f("top"), "down": m.f("plate", cull="down")})
        feet = [m.full(a, b, "gold", ("up",)) for a, b in (([.5, 0, .5], [3, 2, 3]), ([13, 0, .5], [15.5, 2, 3]), ([.5, 0, 13], [3, 2, 15.5]), ([13, 0, 13], [15.5, 2, 15.5]))]
        tx = {"particle": "warehouse_plate", "front": f"warehouse_{name}_front", "side": f"warehouse_{name}_side", "top": "warehouse_rack_top", "plate": "warehouse_plate", "gold": "warehouse_gold"}
        m.model(f"warehouse_{name}", tx, [body] + feet)
        # la bouche regarde le nord ; elle déborde d'un point pour toucher un coffre
        mouth = [m.full([4, 4, 0], [12, 12, 1.2], "steel", ("north", "south")), m.el([3, 3, -1], [13, 13, 0], {
            "north": m.f("mouth", [0, 0, 16, 16]), **{s: m.f("steel", [0, 0, 16, 2]) for s in ("up", "down", "east", "west")}, "south": m.f("steel", [0, 0, 16, 16])})]
        m.model(f"warehouse_{name}_mouth", {"particle": "warehouse_plate", "steel": "warehouse_steel", "mouth": f"warehouse_{name}_mouth"}, mouth)
        m.model(f"warehouse_{name}_item", {**tx, "steel": "warehouse_steel", "mouth": f"warehouse_{name}_mouth"}, [body] + feet)
        ways = {**{d: {"y": y} if y else {} for d, y in m.ROT.items()}, "up": {"x": 270}, "down": {"x": 90}}
        m.state(f"warehouse_{name}", {"multipart": [{"when": {"facing": d}, "apply": m.rotated(f"warehouse_{name}", d)} for d in m.ROT]
                                      + [{"when": {"to": d}, "apply": {"model": f"{m.NS}warehouse_{name}_mouth", **r}} for d, r in ways.items()]})
        m.item(f"warehouse_{name}", f"warehouse_{name}_item")


def recipes():
    for n, tool in (("importer", "minecraft:hopper"), ("exporter", "minecraft:dropper")):
        (DATA / f"skyzer_beyond/recipes/warehouse/{n}.json").write_text(json.dumps(
            {"type": "minecraft:crafting_shaped", "category": "building", "pattern": ["IHI", "ECE", "IRI"],
             "key": {"I": {"tag": "forge:plates/iron"}, "H": {"item": tool}, "E": {"item": "create:electron_tube"}, "C": {"item": "create:andesite_casing"},
                     "R": {"item": "skyzer_beyond:warehouse_cable"}},
             "result": {"item": f"skyzer_beyond:warehouse_{n}"}}, indent=2) + "\n", "utf-8")
        (DATA / f"skyzer_beyond/loot_tables/blocks/warehouse_{n}.json").write_text(
            (DATA / "skyzer_beyond/loot_tables/blocks/warehouse_hub.json").read_text("utf-8").replace("warehouse_hub", f"warehouse_{n}"), "utf-8")


TEXTS = {
    "block.skyzer_beyond.warehouse_importer": ("Importeur", "Importer"),
    "block.skyzer_beyond.warehouse_exporter": ("Exporteur", "Exporter"),
    "skyzer_beyond.warehouse.port.importer": ("Importeur", "Importer"),
    "skyzer_beyond.warehouse.port.exporter": ("Exporteur", "Exporter"),
    "skyzer_beyond.warehouse.port.filter": ("Objets choisis", "Chosen items"),
    "skyzer_beyond.warehouse.port.everything": ("Tout", "Everything"),
    "skyzer_beyond.warehouse.port.buffer": ("En attente", "Waiting"),
    "skyzer_beyond.warehouse.port.keep": ("Garder en stock", "Keep in stock"),
    "skyzer_beyond.warehouse.port.mode.0": ("Toujours", "Always"),
    "skyzer_beyond.warehouse.port.mode.1": ("Avec un signal", "With a signal"),
    "skyzer_beyond.warehouse.port.mode.2": ("Sans signal", "Without a signal"),
    "skyzer_beyond.warehouse.port.state.ok": ("En marche", "Running"),
    "skyzer_beyond.warehouse.port.state.no_inventory": ("Colle-le à un coffre ou à une machine.", "Place it against a chest or a machine."),
    "skyzer_beyond.warehouse.port.state.foreign": ("Cet inventaire est à quelqu'un d'autre.", "This inventory belongs to someone else."),
    "skyzer_beyond.warehouse.port.state.paused": ("Arrêté par la redstone", "Stopped by redstone"),
    "skyzer_beyond.warehouse.port.state.no_filter": ("Choisis un objet.", "Choose an item."),
    "skyzer_beyond.warehouse.port.state.loop": ("Un Importeur reprend ces objets ici.", "An Importer takes these items back here."),
    "skyzer_beyond.warehouse.port.state.blocked": ("L'inventaire est plein.", "The inventory is full."),
}


def lists():
    """Étiquettes et textes : ajoute ce qui manque, garde le reste tel quel."""
    ids = ["skyzer_beyond:warehouse_importer", "skyzer_beyond:warehouse_exporter"]
    for p in ("minecraft/tags/blocks/mineable/pickaxe.json", "create/tags/blocks/non_movable.json", "mekanism/tags/blocks/cardboard_blacklist.json"):
        raw = (DATA / p).read_bytes().decode("utf-8")
        eol = "\r\n" if "\r\n" in raw else "\n"
        t = json.loads(raw)
        t["values"] += [i for i in ids if i not in t["values"]]
        (DATA / p).write_bytes((json.dumps(t, indent=2, ensure_ascii=False) + "\n").replace("\n", eol).encode("utf-8"))
    for col, lang in enumerate(("fr_fr", "en_us")):
        p = m.ASSETS / f"lang/{lang}.json"
        raw = p.read_bytes().decode("utf-8")
        eol = "\r\n" if "\r\n" in raw else "\n"
        have = json.loads(raw)
        lines = "".join(f"  {json.dumps(k)}: {json.dumps(v[col], ensure_ascii=False)},{eol}" for k, v in TEXTS.items() if k not in have)
        mark = '  "block.skyzer_beyond.warehouse_rail"'
        assert raw.count(mark) == 1
        raw = raw.replace(mark, lines + mark)
        json.loads(raw)
        p.write_bytes(raw.encode("utf-8"))


textures()
models()
recipes()
lists()
print("ok")
