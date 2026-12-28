"""Entrepôt (M28) : Cuve à fluides, à tous les paliers, et écran mural. Dessins originaux.

    py -I tools/art/m28_finitions.py
"""
import importlib.util
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent


def load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


b = load("m25_fabriquer")
m = b.m
GLOW = ("seve", "engrenage", "etoiles", "fusion")
TIERS = ("base", "copper", "iron", "gold", "diamond", "netherite", "emerald") + GLOW
LIT = {"forge_data": {"block_light": 15, "sky_light": 15}}


def textures():
    # fond d'une Cuve vide : tôle sombre, graduations
    back = m.plate(32, 32, (20, 28, 44), 91, .06)
    d = ImageDraw.Draw(back)
    for y in range(3, 32, 4):
        m.rect(d, (52, 66, 92), (2, y, 5 if (y - 3) % 8 else 9, 1))
    b.save(back, "warehouse_tank_back")
    # reflet du verre : quelques points clairs, le reste vide
    shine = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(shine)
    for x, y, h in ((2, 2, 6), (3, 2, 3), (5, 2, 2)):
        m.rect(d, (226, 240, 255), (x, y, 1, h))
    b.save(shine, "warehouse_tank_shine")
    # écran mural éteint, ou posé seul dans l'inventaire : cadre doré, trois lignes de stock
    wall = m.plate(32, 32, (10, 19, 34), 92, .03)
    d = ImageDraw.Draw(wall)
    m.rect(d, (201, 138, 58), (0, 0, 32, 1), (0, 31, 32, 1), (0, 0, 1, 32), (31, 0, 1, 32))
    for y, w, c in ((4, 17, (52, 211, 153)), (13, 11, (251, 191, 36)), (22, 14, (255, 122, 69))):
        m.rect(d, (24, 35, 60), (3, y, 26, 7))
        m.rect(d, c, (5, y + 2, 3, 3), (10, y + 3, w, 1))
        m.rect(d, (255, 227, 176), (10, y + 1, 7, 1))
    b.save(wall, "warehouse_wall_screen")


def shell():
    return m.el([0, 0, 0], [16, 16, 16], {
        "south": m.f("side", cull="south"), "east": m.f("side", cull="east"), "west": m.f("side", cull="west"),
        "up": m.f("top", cull="up"), "down": m.f("top", cull="down")})


def tank():
    out = [shell(), m.full([0, 15, 0], [16, 16, 3], "gold", ("up", "east", "west", "south")), m.full([0, 0, 0], [16, 1, 3], "gold", ("down", "east", "west", "south")),
           m.full([0, 1, 0], [1, 15, 3], "gold", ("west", "south", "up", "down")), m.full([15, 1, 0], [16, 15, 3], "gold", ("east", "south", "up", "down")),
           m.full([7.5, 1, .3], [8.5, 15, 3], "steel", ("south", "up", "down")), m.full([1, 7.5, .3], [15, 8.5, 3], "steel", ("south", "east", "west"))]
    for x0, x1 in ((1, 7.5), (8.5, 15)):
        for y0, y1, y2 in ((1, 3.3, 7.5), (8.5, 10.5, 15)):
            # étiquette sous le hublot, hublot cerclé, coins rabattus, reflet
            out.append(m.full([x0, y0, .7], [x1, y1, 3], "dark", ("south", "east", "west", "down")))
            out.append(m.el([x0, y1, 2.6], [x1, y2, 2.6], {"north": m.f("back", [0, 0, 16, 11])}))
            for a, c in ((x0, x0 + .7), (x1 - .7, x1)):
                out.append(m.full([a, y1, .8], [c, y2, 2.6], "steel", ("south", "up", "down")))
            for y, z in ((y1, y1 + .5), (y2 - .6, y2)):
                out.append(m.full([x0 + .7, y, .8], [x1 - .7, z, 2.6], "steel", ("south", "east", "west")))
            for a, c in ((x0 + .7, x0 + 1.4), (x1 - 1.4, x1 - .7)):
                for y, z in ((y1 + .5, y1 + 1.1), (y2 - 1.2, y2 - .6)):
                    out.append(m.full([round(a, 3), round(y, 3), .8], [round(c, 3), round(z, 3), 2.6], "steel", ("south",)))
            out.append(m.el([x0 + 1.4, y1 + .5, .95], [x1 - 1.4, y2 - .6, .95], {"north": m.f("shine", [0, 0, 16, 12])}))
    return out


def models():
    corners = load("m24_etageres").corners
    name, tx = "warehouse_tank", {"dark": "warehouse_dark", "back": "warehouse_tank_back", "shine": "warehouse_tank_shine"}
    variants, overrides = {}, []
    for i, n in enumerate(TIERS):
        suffix = "" if n == "base" else "_" + n
        m.model(name + suffix, {
            "particle": "warehouse_plate" if n == "base" else "warehouse_tier" + suffix, "side": "warehouse_rack_side" + suffix, "top": "warehouse_rack_top" + suffix,
            "gold": "warehouse_gold", "steel": "warehouse_steel", **tx, **({} if n == "base" else {"tier": "warehouse_tier" + suffix})},
            tank() + ([] if n == "base" else corners(n)), render_type="minecraft:cutout")
        for d in m.ROT:
            variants[f"facing={d},tier={n}"] = m.rotated(name + suffix, d)
        if i:
            m.item(name + suffix, name + suffix)
            overrides.append({"predicate": {"skyzer_beyond:tier": i}, "model": f"skyzer_beyond:item/{name}{suffix}"})
    m.state(name, {"variants": variants})
    (m.ITEMS / f"{name}.json").write_text(json.dumps({"parent": m.NS + name, "overrides": overrides}, indent=1), "utf-8")
    # le fluide lui-même : une plaque que le jeu habille de sa texture et de sa couleur
    faces = {s: {"texture": "#still", "tintindex": 0, "uv": [0, 0, 16, 16]} for s in ("north", "south", "east", "west", "up", "down")}
    (m.ITEMS / "warehouse_drop.json").write_text(json.dumps({
        "gui_light": "front", "textures": {"still": "minecraft:block/water_still", "particle": "minecraft:block/water_still"},
        "elements": [m.el([0, 0, 7], [16, 16, 9], faces)],
        "display": {"gui": {"scale": [.8, .8, .8]}, "ground": {"scale": [.4, .4, .4]}}}, indent=1), "utf-8")


def wall_screen():
    name = "warehouse_wall_screen"
    m.model(name, {"particle": "warehouse_dark", "dark": "warehouse_dark", "steel": "warehouse_steel", "front": name}, [
        m.el([0, 0, 13], [16, 16, 16], {"north": m.f("front", [0, 0, 16, 16]), "south": m.f("steel", cull="south"), **{s: m.f("dark") for s in ("east", "west", "up", "down")}})])
    m.state(name, {"variants": {f"facing={d}": m.rotated(name, d) for d in m.ROT}})
    m.item(name, name)


b.BLOCKS = ("tank", "wall_screen")


def recipes():
    (b.DATA / "skyzer_beyond/recipes/warehouse/tank.json").write_text(json.dumps(
        {"type": "minecraft:crafting_shaped", "category": "building", "pattern": ["IGI", "BRB", "IGI"],
         "key": {"I": {"tag": "forge:ingots/iron"}, "G": {"tag": "forge:glass"}, "B": {"item": "minecraft:bucket"}, "R": {"item": "skyzer_beyond:warehouse_rack"}},
         "result": {"item": "skyzer_beyond:warehouse_tank"}}, indent=2) + "\n", "utf-8")


    (b.DATA / "skyzer_beyond/recipes/warehouse/wall_screen.json").write_text(json.dumps(
        {"type": "minecraft:crafting_shaped", "category": "building", "pattern": ["III", "GCG", "III"],
         "key": {"I": {"tag": "forge:ingots/iron"}, "G": {"tag": "forge:glass_panes"}, "C": {"item": "skyzer_beyond:warehouse_cable"}},
         "result": {"item": "skyzer_beyond:warehouse_wall_screen", "count": 3}}, indent=2) + "\n", "utf-8")
    # la Cuve se rend par le code, avec ce qu'elle contient
    hub = (b.DATA / "skyzer_beyond/loot_tables/blocks/warehouse_hub.json").read_text("utf-8")
    (b.DATA / "skyzer_beyond/loot_tables/blocks/warehouse_wall_screen.json").write_text(hub.replace("warehouse_hub", "warehouse_wall_screen"), "utf-8")


W = "skyzer_beyond.warehouse."
b.TEXTS = {
    "block.skyzer_beyond.warehouse_tank": ("Cuve", "Tank"),
    "item.skyzer_beyond.warehouse_drop": ("Fluide", "Fluid"),
    W + "tank.capacity": ("%s seaux, quatre fluides", "%s buckets, four fluids"),
    W + "tank.items": ("La Cuve ne prend que des fluides.", "The Tank only takes fluids."),
    W + "tank.none": ("Ce hublot est vide.", "This window is empty."),
    W + "tank.no": ("Clique avec un seau.", "Click with a bucket."),
    W + "tank.locked": ("Hublot réservé à ce fluide.", "Window reserved for this fluid."),
    W + "tank.line": ("%s seaux × ", "%s buckets × "),
    W + "tank.buckets": ("%s seaux", "%s buckets"),
    "block.skyzer_beyond.warehouse_wall_screen": ("Écran mural", "Wall Screen"),
    W + "screen.stock": ("Écran : le stock", "Screen: stock"),
    W + "screen.orders": ("Écran : les fabrications", "Screen: crafting"),
    W + "screen.plan": ("Écran : le plan", "Screen: map"),
    W + "screen.pinned": ("%s reste affiché.", "%s stays on screen."),
    W + "screen.unpinned": ("%s n'est plus affiché.", "%s is off the screen."),
    W + "seat.taken": ("Quelqu'un est déjà assis dessus.", "Someone is already sitting on it."),
    "entity.skyzer_beyond.warehouse_seat": ("Siège de Porteur", "Porter Seat"),
    W + "panel.computers.on": ("Un ordinateur relié peut lire le stock et commander en ton nom.", "A connected computer can read the stock and order in your name."),
    W + "panel.computers.off": ("Les ordinateurs n'ont plus accès.", "Computers no longer have access."),
    "skyzer_beyond.contracts.ui.warehouse": ("Depuis l'Entrepôt : %s", "From the Warehouse: %s"),
    "skyzer_beyond.contracts.ui.warehouse.coming": ("%s en route", "%s on the way"),
    "skyzer_beyond.contracts.ui.warehouse.sent": ("Un Porteur s'en occupe.", "A Porter is on it."),
    "skyzer_beyond.contracts.ui.warehouse.none": ("L'Entrepôt n'en a plus.", "The Warehouse has none left."),
    W + "panel.ridden": ("En promenade", "Out for a ride"),
    W + "journal": ("Journal", "Journal"),
    W + "order.star": ("Garder en favori", "Keep as a favourite"),
    W + "order.unstar": ("Enlever des favoris", "Remove from favourites"),
    W + "order.again": ("Refaire %s × %s", "Make %s × %s again"),
    W + "journal.soon": ("Bientôt vide", "Running out"),
    W + "journal.more": ("Ça monte", "Going up"),
    W + "journal.min": ("%s min", "%s min"),
    W + "journal.h": ("%s h", "%s h"),
    W + "journal.d": ("%s j", "%s d"),
    W + "journal.take": ("%s a pris %s × %s", "%s took %s × %s"),
    W + "journal.put": ("%s a posé %s × %s", "%s added %s × %s"),
    W + "journal.craft": ("%s a fait fabriquer %s × %s", "%s had %s × %s made"),
    W + "journal.none": ("Rien pour l'instant. Prends un objet, il s'inscrira ici.", "Nothing yet. Take an item and it will show up here."),
    W + "tank.bucket": ("Un fluide ne se livre pas au Hub : prends-le au seau à la Cuve.", "Fluids can't be delivered to the Hub: take them with a bucket at the Tank."),
}


if __name__ == "__main__":
    if "textes" not in sys.argv:
        textures()
        models()
        wall_screen()
        recipes()
        b.tags()
    b.texts()
    print("ok")
