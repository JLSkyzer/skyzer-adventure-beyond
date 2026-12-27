"""Entrepôt (M27) : Terminal d'enregistrement, Terminal distant, puce de lien, Tablette. Dessins originaux.

    py -I tools/art/m27_distance.py
"""
import importlib.util
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("m25", HERE / "m25_fabriquer.py")
b = importlib.util.module_from_spec(spec)
spec.loader.exec_module(b)
m = b.m
VIOLET, VIOLET_HI, GLOW = (168, 85, 247), (216, 180, 254), (99, 60, 170)


def textures():
    # --- Terminal d'enregistrement : un pupitre avec une fente où l'on pose la puce
    top = m.frame(m.plate(32, 32, seed=81), 3)
    d = ImageDraw.Draw(top)
    m.rect(d, m.INK, (6, 7, 20, 12))
    m.rect(d, m.GOLD_LO, (6, 19, 20, 1))
    m.rect(d, m.NAVY_HI, (8, 9, 16, 8))
    m.rect(d, m.INK, (10, 11, 12, 4))
    m.rect(d, m.CYAN, (9, 10, 1, 6), (22, 10, 1, 6))
    for i, c in enumerate((m.AMBER, m.GOLD_HI, m.GREEN, m.CYAN, VIOLET)):
        m.rect(d, c, (7 + i * 4, 23, 2, 3))
        m.rect(d, m.INK, (7 + i * 4, 26, 2, 1))
    b.save(top, "warehouse_registrar_top")
    side = m.frame(m.plate(32, 32, seed=82))
    d = ImageDraw.Draw(side)
    m.rect(d, m.INK, (7, 8, 18, 15))
    for y in (10, 14, 18):
        m.rect(d, m.NAVY_HI, (9, y, 14, 2))
        m.rect(d, m.CYAN, (20, y, 2, 1))
    m.rect(d, m.CYAN, (7, 26, 18, 1))
    b.save(side, "warehouse_registrar_side")

    # --- Terminal distant : une arche, un voile violet entre ses montants
    side = m.frame(m.plate(32, 32, seed=83), 3)
    d = ImageDraw.Draw(side)
    m.rect(d, m.INK, (9, 6, 14, 20))
    m.rect(d, GLOW, (11, 8, 10, 16))
    m.rect(d, VIOLET, (13, 10, 6, 12))
    m.rect(d, VIOLET_HI, (15, 12, 2, 8))
    b.save(side, "warehouse_remote_side")
    veil = Image.new("RGBA", (32, 32))
    for y in range(32):
        for x in range(32):
            # anneaux qui se resserrent vers le centre
            r = (((x - 15.5) ** 2 + (y - 15.5) ** 2) ** .5)
            k = (r * .9 + (x * 7 + y * 13) % 5 * .25) % 5
            c = VIOLET_HI if r < 3 else VIOLET if k < 1.4 else GLOW if k < 3 else m.shade(GLOW, .6)
            veil.putpixel((x, y), c + (255,))
    b.save(veil, "warehouse_remote_veil")
    top = m.frame(m.plate(32, 32, seed=84), 3)
    d = ImageDraw.Draw(top)
    for r, c in ((11, m.INK), (10, GLOW), (7, m.INK), (6, VIOLET), (3, VIOLET_HI)):
        d.ellipse([16 - r, 16 - r, 15 + r, 15 + r], fill=c)
    b.save(top, "warehouse_remote_top")

    # --- puce : la plaquette, puis ce qui prend sa couleur (blanc, teinté par le jeu)
    base = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(base)
    d.polygon([(2, 3), (10, 3), (13, 6), (13, 13), (2, 13)], fill=m.INK)
    d.polygon([(3, 4), (9, 4), (12, 7), (12, 12), (3, 12)], fill=m.NAVY)
    m.rect(d, m.NAVY_HI, (3, 4, 7, 1), (3, 5, 1, 7))
    m.rect(d, m.GOLD, (4, 13, 1, 2), (6, 13, 1, 2), (8, 13, 1, 2), (10, 13, 1, 2))
    m.rect(d, m.GOLD_HI, (4, 13, 1, 1), (8, 13, 1, 1))
    base.save(b.ITEMS / "warehouse_chip.png")
    tint = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(tint)
    m.rect(d, (255, 255, 255), (5, 7, 5, 4))
    m.rect(d, (190, 190, 190), (5, 10, 5, 1), (9, 7, 1, 4))
    m.rect(d, (225, 225, 225), (11, 9, 1, 1), (4, 9, 1, 1), (7, 6, 1, 1))
    tint.save(b.ITEMS / "warehouse_chip_tint.png")

    # --- Tablette : un cadre doré, le plan de l'Entrepôt à l'écran, la puce dans son coin
    base = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(base)
    m.rect(d, m.GOLD_LO, (1, 2, 14, 12))
    m.rect(d, m.GOLD, (1, 2, 14, 1), (1, 2, 1, 12))
    m.rect(d, m.GOLD_HI, (1, 2, 3, 1))
    m.rect(d, m.INK, (2, 3, 12, 10))
    m.rect(d, (22, 40, 62), (3, 4, 8, 8))
    m.rect(d, m.CYAN, (4, 5, 2, 1), (7, 5, 3, 1), (4, 8, 3, 1), (8, 8, 2, 1))
    m.rect(d, m.GREEN, (4, 10, 4, 1))
    m.rect(d, m.NAVY_HI, (12, 10, 1, 2))
    base.save(b.ITEMS / "warehouse_tablet.png")
    tint = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(tint)
    m.rect(d, (255, 255, 255), (12, 4, 1, 5))
    m.rect(d, (200, 200, 200), (12, 8, 1, 1))
    tint.save(b.ITEMS / "warehouse_tablet_tint.png")


def models():
    lit = {"block_light": 15, "sky_light": 15}
    n = "warehouse_registrar"
    tx = {"particle": "warehouse_plate", "top": f"{n}_top", "side": f"{n}_side", "plate": "warehouse_plate", "gold": "warehouse_gold", "steel": "warehouse_steel", "light": "warehouse_light"}
    sides = ("north", "south", "east", "west")
    parts = [m.el([2, 0, 2], [14, 10, 14], {s: m.f("side", [0, 4, 16, 16]) for s in sides} | {"down": m.f("plate", cull="down")}),
             m.full([.5, 0, .5], [15.5, 1.5, 15.5], "gold"),
             # le pupitre penche vers le joueur
             m.el([1, 10, 1], [15, 12, 15], {**{s: m.f("gold", [0, 0, 16, 2]) for s in sides}, "up": m.f("top"), "down": m.f("plate")},
                  rotation={"origin": [8, 11, 8], "axis": "x", "angle": -22.5}),
             m.full([3, 10, 12], [13, 13.5, 14], "steel")]
    m.model(n, tx, parts)
    m.facing(n)
    m.item(n, n)

    n = "warehouse_remote"
    tx = {"particle": "warehouse_plate", "side": f"{n}_side", "veil": f"{n}_veil", "top": f"{n}_top", "plate": "warehouse_plate", "gold": "warehouse_gold", "steel": "warehouse_steel"}
    veil = m.el([3, 3, 7], [13, 14, 9], {s: {**m.f("veil", [3, 2, 13, 13]), "forge_data": lit} for s in ("north", "south")})
    parts = [m.el([0, 0, 0], [16, 3, 16], {**{s: m.f("gold", [0, 0, 16, 3]) for s in sides}, "up": m.f("top"), "down": m.f("plate", cull="down")}),
             m.el([0, 3, 4], [3, 14, 12], {"north": m.f("steel"), "south": m.f("steel"), "west": m.f("side", [4, 3, 12, 14], "west"), "east": m.f("plate")}),
             m.el([13, 3, 4], [16, 14, 12], {"north": m.f("steel"), "south": m.f("steel"), "east": m.f("side", [4, 3, 12, 14], "east"), "west": m.f("plate")}),
             m.full([0, 14, 3.5], [16, 16, 12.5], "gold"), veil]
    m.model(n, tx, parts)
    m.facing(n)
    m.item(n, n)
    for name in ("warehouse_chip", "warehouse_tablet"):
        (m.ITEMS / f"{name}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {
            "layer0": f"skyzer_beyond:item/{name}", "layer1": f"skyzer_beyond:item/{name}_tint"}}, indent=1), "utf-8")


b.BLOCKS = ("registrar", "remote")


def recipes():
    def shaped(name, result, pattern, key, count=1):
        (b.DATA / f"skyzer_beyond/recipes/warehouse/{name}.json").write_text(json.dumps(
            {"type": "minecraft:crafting_shaped", "category": "redstone", "pattern": pattern, "key": key,
             "result": {"item": f"skyzer_beyond:{result}", **({"count": count} if count > 1 else {})}}, indent=2) + "\n", "utf-8")
    iron, tube, casing, cable = {"tag": "forge:plates/iron"}, {"item": "create:electron_tube"}, {"item": "create:andesite_casing"}, {"item": "skyzer_beyond:warehouse_cable"}
    pearl, gold, chip = {"tag": "forge:ender_pearls"}, {"tag": "forge:ingots/gold"}, {"item": "skyzer_beyond:warehouse_chip"}
    shaped("registrar", "warehouse_registrar", ["EPE", "ICI", "IRI"], {"I": iron, "E": tube, "P": pearl, "C": casing, "R": cable})
    shaped("chip", "warehouse_chip", ["GRG", "RPR", "GRG"], {"G": gold, "R": {"tag": "forge:dusts/redstone"}, "P": pearl}, 4)
    shaped("tablet", "warehouse_tablet", ["GEG", "PKP", "GCG"], {"G": gold, "E": tube, "P": {"tag": "forge:glass_panes"}, "K": {"item": "minecraft:ender_eye"}, "C": chip})
    shaped("remote", "warehouse_remote", ["GKG", "EOE", "GCG"], {"G": gold, "K": {"item": "minecraft:ender_eye"}, "E": tube, "O": {"item": "minecraft:obsidian"}, "C": casing})
    for n in b.BLOCKS:
        (b.DATA / f"skyzer_beyond/loot_tables/blocks/warehouse_{n}.json").write_text(
            (b.DATA / "skyzer_beyond/loot_tables/blocks/warehouse_hub.json").read_text("utf-8").replace("warehouse_hub", f"warehouse_{n}"), "utf-8")


W = "skyzer_beyond.warehouse."
b.TEXTS = {
    "block.skyzer_beyond.warehouse_registrar": ("Terminal d'enregistrement", "Registration Terminal"),
    "block.skyzer_beyond.warehouse_remote": ("Terminal distant", "Remote Terminal"),
    "item.skyzer_beyond.warehouse_chip": ("Puce de lien", "Link Chip"),
    "item.skyzer_beyond.warehouse_tablet": ("Tablette", "Tablet"),
    W + "title.registrar": ("Puces de l'Entrepôt", "Warehouse Chips"),
    W + "title.remote": ("Terminal distant", "Remote Terminal"),
    W + "chip.blank": ("Vierge : clique sur un Terminal d'enregistrement.", "Blank: click a Registration Terminal."),
    W + "chip.linked": ("Liée à un Entrepôt", "Linked to a Warehouse"),
    W + "chip.unnamed": ("Entrepôt sans nom", "Unnamed Warehouse"),
    W + "chip.link": ("Lier une puce", "Link a chip"),
    W + "chip.empty": ("Clique sur le bloc avec une puce vierge pour la lier.", "Click the block with a blank chip to link it."),
    W + "chip.none": ("Tu n'as pas de puce vierge.", "You have no blank chip."),
    W + "chip.taken": ("Cette puce est déjà liée.", "This chip is already linked."),
    W + "chip.many": ("Trop de puces pour cet Entrepôt.", "Too many chips for this Warehouse."),
    W + "chip.done": ("Puce liée.", "Chip linked."),
    W + "chip.color": ("Changer la couleur", "Change the colour"),
    W + "chip.name": ("Nom de l'Entrepôt", "Warehouse name"),
    W + "chip.revoke": ("Couper", "Cut off"),
    W + "chip.sure": ("Sûr ?", "Sure?"),
    W + "remote.arrives": ("Ce qui arrive", "Arriving"),
    W + "remote.leaves": ("À envoyer à l'Entrepôt", "To send to the Warehouse"),
    W + "remote.ready": ("Prêt", "Ready"),
    W + "remote.price": ("%s FE la pile", "%s FE per stack"),
    W + "away.plain": ("%s", "%s"),
    W + "away.seen": ("vu à %s", "seen at %s"),
    W + "away.asleep": ("Il dort. Stock vu à %s.", "It is asleep. Stock seen at %s."),
    W + "away.swap": ("Mettre cette puce", "Use this chip"),
    W + "away.no_chip": ("Ta Tablette n'a pas de puce.", "Your Tablet has no chip."),
    W + "away.many": ("Trop de demandes attendent déjà son réveil.", "Too many requests are already waiting for it."),
    W + "away.later": ("Noté : ce sera fait à son réveil.", "Noted: it will be done when it wakes up."),
    W + "away.woke": ("L'Entrepôt s'est réveillé", "The Warehouse woke up"),
    W + "status.no_chip": ("Mets une puce liée.", "Insert a linked chip."),
    W + "status.blank": ("Cette puce est vierge : lie-la à un Terminal d'enregistrement.", "This chip is blank: link it at a Registration Terminal."),
    W + "status.revoked": ("Cette puce a été coupée.", "This chip was cut off."),
    W + "status.denied": ("Tu n'as pas accès à cet Entrepôt.", "You cannot access this Warehouse."),
    W + "status.asleep": ("L'Entrepôt dort.", "The Warehouse is asleep."),
    W + "status.hold_energy": ("Pas assez d'énergie pour cet envoi.", "Not enough energy for this transfer."),
    W + "status.hold_room": ("Plus de place : vide ce qui est arrivé.", "No room left: take what arrived."),
    W + "wish.asleep": ("À son réveil", "When it wakes up"),
    W + "cause.asleep": ("Attend le réveil de l'Entrepôt", "Waiting for the Warehouse to wake up"),
}


if __name__ == "__main__":
    if "textes" not in sys.argv:
        textures()
        models()
        recipes()
        b.tags()
    b.texts()
    print("ok")
