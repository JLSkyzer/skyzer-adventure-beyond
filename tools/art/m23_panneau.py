"""Entrepôt (M23) : Panneau de gestion, moteur rapide, bras rapide. Textures, modèles, recettes, étiquettes, noms. Dessins originaux.

    py -I tools/art/m23_panneau.py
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
ITEM_TX = m.ASSETS / "textures/item"
LIT = {"forge_data": {"block_light": 15, "sky_light": 15}}
P = "skyzer_beyond.warehouse."

NAMES = {
    "block.skyzer_beyond.warehouse_panel": ("Panneau de gestion", "Control Panel"),
    "item.skyzer_beyond.warehouse_motor": ("Moteur rapide", "Fast Motor"),
    "item.skyzer_beyond.warehouse_arm": ("Bras rapide", "Fast Arm"),
    P + "upgrade.max": ("Ce Garage en a déjà trois.", "This Garage already has three."),
    P + "panel.stock": ("Stock", "Stock"), P + "panel.plan": ("Plan", "Map"), P + "panel.robots": ("Porteurs", "Porters"),
    P + "panel.show": ("Montrer", "Show me"), P + "panel.robot": ("Porteur %s", "Porter %s"),
    P + "panel.by_name": ("Trié par nom", "Sorted by name"), P + "panel.by_count": ("Trié par quantité", "Sorted by amount"),
    P + "panel.fetch": ("Livrer", "Deliver"), P + "panel.store": ("Ranger", "Store"),
    P + "panel.everywhere": ("Partout", "Everywhere"), P + "panel.zone": ("Sa zone", "Its zone"),
    P + "panel.paint": ("Glisse pour ajouter des racks, clic droit pour en retirer", "Drag to add racks, right-drag to remove"),
    P + "panel.speed": ("Moteur", "Motor"), P + "panel.arm": ("Bras", "Arm"),
    P + "panel.idle": ("En attente", "Waiting for work"), P + "panel.waiting": ("Laisse passer", "Giving way"),
    P + "panel.delivering": ("En livraison", "Delivering"), P + "panel.storing": ("En rangement", "Storing"),
    P + "panel.slow": ("Sans courant", "No power"),
}
PLATE, TUBE = {"tag": "forge:plates/iron"}, {"item": "create:electron_tube"}
RECIPES = {
    "panel": (["PGP", "TCT", "PLP"], {"P": PLATE, "G": {"tag": "forge:glass_panes"}, "T": TUBE, "C": {"item": "create:brass_casing"}, "L": {"item": "skyzer_beyond:warehouse_cable"}}),
    "motor": (["PSP", "RTR", "PSP"], {"P": PLATE, "S": {"item": "create:shaft"}, "R": {"tag": "forge:dusts/redstone"}, "T": TUBE}),
    "arm": (["PIP", "RTR", "PIP"], {"P": PLATE, "I": {"item": "minecraft:piston"}, "R": {"tag": "forge:dusts/redstone"}, "T": TUBE}),
}


def textures():
    # écran : un petit plan de l'Entrepôt, deux rangées de racks, le rail au milieu et un Porteur
    s = Image.new("RGBA", (32, 32), (10, 19, 34, 255))
    d = ImageDraw.Draw(s)
    for i in range(0, 32, 4):
        d.line([(i, 0), (i, 31)], fill=(16, 30, 52))
        d.line([(0, i), (31, i)], fill=(16, 30, 52))
    for i, fill in enumerate((4, 2, 4, 3, 1)):
        for y in (4, 22):
            x = 3 + i * 5
            m.rect(d, (51, 64, 106), (x, y, 4, 6))
            h = fill if y == 4 else 5 - fill
            m.rect(d, m.AMBER, (x + 1, y + 5 - h, 2, h))
    m.rect(d, (143, 163, 196), (2, 14, 28, 1), (2, 17, 28, 1))
    m.rect(d, m.CYAN, (17, 13, 5, 6))
    m.rect(d, (10, 19, 34), (19, 15, 1, 2))
    m.rect(d, m.GREEN, (28, 13, 3, 6))
    s.save(m.BLOCK / "warehouse_screen.png")

    ITEM_TX.mkdir(exist_ok=True)
    motor = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(motor)
    m.rect(d, m.shade(m.NAVY, .55), (2, 3, 10, 10))
    m.rect(d, m.NAVY_HI, (3, 4, 8, 8))
    for x in (4, 6, 8):
        m.rect(d, m.NAVY_LO, (x, 4, 1, 8))
    m.rect(d, m.GOLD, (2, 3, 1, 10), (11, 3, 1, 10))
    m.rect(d, m.GOLD_HI, (2, 3, 1, 3), (11, 3, 1, 3))
    m.rect(d, m.STEEL, (12, 7, 3, 2))
    m.rect(d, m.STEEL_LO, (12, 8, 3, 1))
    m.rect(d, m.CYAN, (5, 1, 4, 1), (6, 2, 2, 1))
    m.rect(d, m.shade(m.NAVY, .55), (3, 13, 3, 1), (8, 13, 3, 1))
    motor.save(ITEM_TX / "warehouse_motor.png")
    arm = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(arm)
    m.rect(d, m.shade(m.NAVY, .55), (1, 11, 6, 4))
    m.rect(d, m.NAVY_HI, (2, 11, 4, 3))
    for i in range(7):
        m.rect(d, m.GOLD, (4 + i, 10 - i, 2, 2))
        m.rect(d, m.GOLD_LO, (5 + i, 11 - i, 1, 1))
    m.rect(d, m.STEEL, (10, 2, 3, 3), (12, 1, 3, 1), (14, 2, 1, 2), (9, 0, 1, 3), (13, 5, 2, 1))
    m.rect(d, m.CYAN, (11, 3, 1, 1), (3, 12, 2, 1))
    arm.save(ITEM_TX / "warehouse_arm.png")


def models():
    def tilt(e):
        return {**e, "rotation": {"origin": [8, 11.5, 8], "axis": "x", "angle": -22.5}}
    foot = [m.full([3, 0, 3], [13, 1.5, 13], "dark"), m.full([4.5, 1.5, 4.5], [11.5, 2.2, 11.5], "gold", ("down",)),
            m.full([6.2, 2.2, 6.8], [9.8, 11, 10.4], "plate", ("down",)), m.full([7.4, 2.2, 10.4], [8.6, 9.5, 11], "light", ("down",))]
    # pupitre incliné, écran vers le nord (le joueur)
    desk = [m.full([0, 10, 1], [16, 12.4, 15], "plate"), m.el([1.2, 12.41, 2.2], [14.8, 12.45, 13.8], {"up": {**m.f("screen", [16, 16, 0, 0]), **LIT}})]
    desk += [m.full(a, b, "gold", ("down",)) for a, b in (([0, 12.4, 1], [16, 13, 2.2]), ([0, 12.4, 13.8], [16, 13, 15]), ([0, 12.4, 2.2], [1.2, 13, 13.8]), ([14.8, 12.4, 2.2], [16, 13, 13.8]))]
    m.model("warehouse_panel", {"particle": "warehouse_plate", "plate": "warehouse_plate", "dark": "warehouse_dark", "gold": "warehouse_gold", "light": "warehouse_cable", "screen": "warehouse_screen"},
            foot + [tilt(e) for e in desk], display={"gui": {"rotation": [30, 215, 0], "translation": [0, -.5, 0], "scale": [.68, .68, .68]}})
    m.facing("warehouse_panel")
    m.item("warehouse_panel", "warehouse_panel")
    for n in ("motor", "arm"):
        (m.ITEMS / f"warehouse_{n}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"skyzer_beyond:item/warehouse_{n}"}}, indent=1), "utf-8")


def edit(p, fn):
    raw = p.read_bytes().decode("utf-8")
    eol = "\r\n" if "\r\n" in raw else "\n"
    p.write_bytes(fn(raw, eol).encode("utf-8"))


def data():
    for n, (pattern, key) in RECIPES.items():
        (DATA / f"skyzer_beyond/recipes/warehouse/{n}.json").write_text(json.dumps({"type": "minecraft:crafting_shaped", "category": "building" if n == "panel" else "misc", "pattern": pattern, "key": key,
            "result": {"item": f"skyzer_beyond:warehouse_{n}"}}, indent=2), "utf-8")
    (DATA / "skyzer_beyond/loot_tables/blocks/warehouse_panel.json").write_text(json.dumps({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": "skyzer_beyond:warehouse_panel"}]}]}, indent=2), "utf-8")

    def tag(raw, eol):
        t = json.loads(raw)
        if "skyzer_beyond:warehouse_panel" not in t["values"]:
            t["values"].append("skyzer_beyond:warehouse_panel")
        return (json.dumps(t, indent=2, ensure_ascii=False) + "\n").replace("\n", eol)
    edit(DATA / "minecraft/tags/blocks/mineable/pickaxe.json", tag)

    for lang, col in (("fr_fr", 0), ("en_us", 1)):
        def names(raw, eol):
            have = json.loads(raw)
            mark = '  "block.skyzer_beyond.warehouse_rail"'
            assert raw.count(mark) == 1
            raw = raw.replace(mark, "".join(f"  {json.dumps(k)}: {json.dumps(v[col], ensure_ascii=False)},{eol}" for k, v in NAMES.items() if k not in have) + mark)
            json.loads(raw)
            return raw
        edit(m.ASSETS / f"lang/{lang}.json", names)


textures()
models()
data()
print("ok")
