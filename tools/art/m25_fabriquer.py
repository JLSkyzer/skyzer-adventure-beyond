"""Entrepôt (M25) : Station de craft, Coupleur, Terminal de dépôt, Station d'automatisation, carte de recette. Dessins originaux.

    py -I tools/art/m25_fabriquer.py
"""
import sys
import importlib.util
import json
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("m22", HERE / "m22_entrepot.py")
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)
ITEMS = m.ASSETS / "textures/item"
VIOLET = (168, 85, 247)
TURN = {d: (m.ROT[d], d) for d in m.ROT}


def save(im, name):
    im.save(m.BLOCK / f"{name}.png")


def textures():
    # --- Station de craft : établi, grille 3 × 3 creusée dans le plateau
    top = m.frame(m.plate(32, 32, m.shade(m.WOOD, 1.25), 61, .09), 3)
    d = ImageDraw.Draw(top)
    for y in (9, 16, 23):
        m.rect(d, m.shade(m.WOOD, .95), (3, y, 26, 1))
    m.rect(d, m.GOLD_LO, (6, 6, 20, 20))
    for i in range(9):
        x, y = 7 + i % 3 * 6 + i % 3 // 2, 7 + i // 3 * 6 + i // 3 // 2
        m.rect(d, m.INK, (x, y, 5, 5))
        m.rect(d, m.NAVY, (x, y + 4, 5, 1))
    save(top, "warehouse_craft_station_top")
    side = m.frame(m.plate(32, 32, seed=62))
    d = ImageDraw.Draw(side)
    m.rect(d, m.shade(m.WOOD, 1.15), (2, 2, 28, 5))
    m.rect(d, m.shade(m.WOOD, .7), (2, 7, 28, 1))
    # râtelier : clé, marteau, tournevis
    m.rect(d, m.INK, (5, 11, 22, 15))
    m.rect(d, m.GOLD_LO, (5, 26, 22, 1))
    m.rect(d, m.STEEL, (8, 13, 2, 11), (7, 13, 1, 3), (10, 13, 1, 3))
    m.rect(d, m.STEEL_HI, (14, 13, 6, 3))
    m.rect(d, m.shade(m.WOOD, 1.5), (16, 16, 2, 8))
    m.rect(d, m.AMBER, (22, 13, 3, 5))
    m.rect(d, m.STEEL, (23, 18, 1, 6))
    save(side, "warehouse_craft_station_side")

    # --- Coupleur : une pince ouverte vers la machine
    front = m.frame(m.plate(32, 32, seed=63))
    d = ImageDraw.Draw(front)
    m.rect(d, m.INK, (6, 5, 20, 14))
    m.rect(d, m.shade(m.AMBER, .28), (7, 6, 18, 12))
    # roue dentée entre une flèche qui entre et une qui sort
    m.rect(d, m.GREEN, (8, 11, 4, 2), (11, 10, 1, 4))
    m.rect(d, m.CYAN, (20, 11, 4, 2), (23, 10, 1, 4))
    m.rect(d, m.AMBER, (14, 9, 4, 6), (13, 10, 6, 4), (15, 8, 2, 8), (12, 11, 8, 2))
    m.rect(d, m.INK, (15, 11, 2, 2))
    m.rect(d, m.INK, (6, 22, 9, 6), (17, 22, 9, 6))
    m.rect(d, m.GREEN, (6, 28, 9, 1))
    m.rect(d, m.CYAN, (17, 28, 9, 1))
    save(front, "warehouse_coupler_front")
    side = m.frame(m.plate(32, 32, seed=64))
    d = ImageDraw.Draw(side)
    m.rect(d, m.INK, (8, 8, 16, 16))
    for i in range(4):
        m.rect(d, m.STEEL_LO, (9, 9 + i * 4, 14, 2))
        m.rect(d, m.STEEL, (9, 9 + i * 4, 14, 1))
    m.rect(d, m.AMBER, (8, 25, 16, 1))
    save(side, "warehouse_coupler_side")
    ring = m.plate(16, 16, m.STEEL, 65, .05)
    d = ImageDraw.Draw(ring)
    m.rect(d, m.INK, (3, 3, 10, 10))
    m.rect(d, m.shade(m.GREEN, .8), (4, 4, 4, 8))
    m.rect(d, m.shade(m.CYAN, .8), (8, 4, 4, 8))
    m.rect(d, m.AMBER, (7, 3, 2, 10))
    save(ring, "warehouse_coupler_mouth")

    # --- Terminal de dépôt : un comptoir, une pile de colis derrière une vitre
    front = m.frame(m.plate(32, 32, (29, 32, 51), 66, .04), 3)
    d = ImageDraw.Draw(front)
    m.rect(d, m.INK, (5, 5, 22, 16))
    for x, y, w, h, k in ((7, 13, 8, 7, 1.2), (16, 14, 8, 6, 1.45), (10, 7, 9, 6, 1.6)):
        c = m.shade(m.WOOD, k)
        m.rect(d, c, (x, y, w, h))
        m.rect(d, m.shade(c, 1.3), (x, y, w, 1))
        m.rect(d, m.shade(c, .65), (x, y + h - 1, w, 1))
        m.rect(d, m.GOLD, (x + w // 2 - 1, y, 2, h))
    m.rect(d, m.NAVY_LO, (5, 23, 22, 5))
    m.rect(d, m.GREEN, (11, 24, 8, 2), (17, 23, 1, 4), (18, 23, 1, 4), (19, 24, 1, 2))
    save(front, "warehouse_output_front")
    side = m.frame(m.plate(32, 32, seed=67))
    d = ImageDraw.Draw(side)
    m.rect(d, m.INK, (7, 7, 18, 14))
    for y in (9, 13, 17):
        m.rect(d, m.NAVY_HI, (9, y, 14, 2))
    m.rect(d, m.GREEN, (7, 24, 18, 1))
    save(side, "warehouse_output_side")

    # --- Station d'automatisation : pupitre à fentes, chaque carte dépasse
    front = m.frame(m.plate(32, 32, seed=68), 3)
    d = ImageDraw.Draw(front)
    m.rect(d, m.INK, (5, 5, 22, 9))
    m.rect(d, m.shade(VIOLET, .3), (6, 6, 20, 7))
    m.rect(d, VIOLET, (8, 8, 3, 3), (21, 8, 3, 3))
    m.rect(d, m.shade(VIOLET, 1.3), (12, 9, 7, 1), (17, 8, 1, 3))
    for i in range(3):
        y = 17 + i * 4
        m.rect(d, m.INK, (6, y, 20, 3))
        for j, c in enumerate((m.AMBER, m.GREEN, m.CYAN, VIOLET)):
            if (i + j) % 4 != 3:
                m.rect(d, m.STEEL_HI, (7 + j * 5, y, 3, 2))
                m.rect(d, c, (7 + j * 5, y, 3, 1))
    save(front, "warehouse_automation_front")
    side = m.frame(m.plate(32, 32, seed=69))
    d = ImageDraw.Draw(side)
    m.rect(d, m.INK, (7, 7, 18, 18))
    m.rect(d, m.shade(VIOLET, .55), (9, 9, 14, 1), (9, 9, 1, 14), (22, 9, 1, 14), (9, 22, 14, 1), (13, 13, 6, 6))
    m.rect(d, VIOLET, (14, 14, 4, 4), (9, 15, 4, 1), (19, 16, 4, 1))
    save(side, "warehouse_automation_side")

    # --- carte de recette, vierge et écrite
    for name, full in (("recipe_card", False), ("recipe_card_written", True)):
        c = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        d = ImageDraw.Draw(c)
        m.rect(d, m.GOLD_LO, (2, 1, 12, 14))
        m.rect(d, m.GOLD, (3, 1, 10, 1), (2, 2, 1, 12))
        m.rect(d, (226, 229, 238), (3, 2, 10, 12))
        m.rect(d, (190, 196, 212), (3, 13, 10, 1), (12, 2, 1, 12))
        for i in range(9):
            col = [m.AMBER, m.AMBER, m.NAVY_HI, m.AMBER, VIOLET, m.NAVY_HI, m.NAVY_HI, VIOLET, m.NAVY_HI][i] if full else (206, 211, 224)
            m.rect(d, col, (4 + i % 3 * 2, 4 + i // 3 * 2, 1, 1))
        m.rect(d, m.GREEN if full else (206, 211, 224), (4, 11, 4, 2))
        m.rect(d, m.NAVY if full else (206, 211, 224), (10, 6, 2, 1))
        m.rect(d, m.GOLD, (9, 10, 3, 3))
        m.rect(d, m.GOLD_HI, (9, 10, 1, 1))
        c.save(ITEMS / f"{name}.png")


def cube(front, side, top):
    return [m.el([0, 0, 0], [16, 16, 16], {"north": m.f(front, cull="north"), "south": m.f(side, cull="south"), "east": m.f(side, cull="east"),
                                           "west": m.f(side, cull="west"), "up": m.f(top, cull="up"), "down": m.f("bottom", cull="down")})]


def models():
    # établi : plateau épais, pied en retrait, deux montants qui tiennent la lampe
    tx = {"particle": "warehouse_plate", "top": "warehouse_craft_station_top", "side": "warehouse_craft_station_side", "plate": "warehouse_plate", "gold": "warehouse_gold",
          "steel": "warehouse_steel", "light": "warehouse_light"}
    parts = [m.el([1, 0, 1], [15, 11, 15], {s: m.f("side", [0, 4, 16, 16]) for s in ("north", "south", "east", "west")} | {"down": m.f("plate", cull="down")}),
             m.el([0, 11, 0], [16, 13, 16], {**{s: m.f("gold", [0, 0, 16, 2]) for s in ("north", "south", "east", "west")}, "up": m.f("top"), "down": m.f("plate")}),
             m.full([.5, 13, 14], [2, 22, 15.5], "steel"), m.full([14, 13, 14], [15.5, 22, 15.5], "steel"), m.full([.5, 21, 10], [15.5, 22.5, 15.5], "gold"),
             m.el([2, 20.8, 10.5], [14, 21, 13.5], {"down": {**m.f("light"), "forge_data": {"block_light": 15, "sky_light": 15}}})]
    m.model("warehouse_craft_station", tx, parts, display={"gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [.52, .52, .52]}})
    m.facing("warehouse_craft_station")
    m.item("warehouse_craft_station", "warehouse_craft_station")

    n = "warehouse_coupler"
    tx = {"particle": "warehouse_plate", "front": f"{n}_front", "side": f"{n}_side", "top": "warehouse_rack_top", "plate": "warehouse_plate", "gold": "warehouse_gold"}
    body = m.el([1, 0, 1], [15, 15, 15], {"north": m.f("front"), "south": m.f("side"), "east": m.f("side"), "west": m.f("side"), "up": m.f("top"), "down": m.f("plate", cull="down")})
    feet = [m.full(a, b, "gold", ("up",)) for a, b in (([.5, 0, .5], [3, 2, 3]), ([13, 0, .5], [15.5, 2, 3]), ([.5, 0, 13], [3, 2, 15.5]), ([13, 0, 13], [15.5, 2, 15.5]))]
    m.model(n, tx, [body] + feet)
    m.model(f"{n}_item", tx, [body] + feet)
    # quatre griffes serrent la machine, la bouche au milieu
    claws = [m.full([x, y, -1.5], [x + 2, y + 2, 1.5], "gold") for x in (2.5, 11.5) for y in (2.5, 11.5)]
    mouth = m.el([4, 4, -1], [12, 12, 1], {"north": m.f("mouth", [0, 0, 16, 16]), **{s: m.f("steel", [0, 0, 16, 4]) for s in ("up", "down", "east", "west")}})
    m.model(f"{n}_mouth", {"particle": "warehouse_plate", "steel": "warehouse_steel", "gold": "warehouse_gold", "mouth": f"{n}_mouth"}, claws + [mouth])
    ways = {**{d: {"y": y} if y else {} for d, y in m.ROT.items()}, "up": {"x": 270}, "down": {"x": 90}}
    m.state(n, {"multipart": [{"when": {"facing": d}, "apply": m.rotated(n, d)} for d in m.ROT] + [{"when": {"to": d}, "apply": {"model": f"{m.NS}{n}_mouth", **r}} for d, r in ways.items()]})
    m.item(n, f"{n}_item")

    for n in ("warehouse_output", "warehouse_automation"):
        m.model(n, {"particle": "warehouse_plate", "front": f"{n}_front", "side": f"{n}_side", "top": "warehouse_hub_top", "bottom": "warehouse_plate"}, cube("front", "side", "top"))
        m.facing(n)
        m.item(n, n)
    for name in ("recipe_card", "recipe_card_written"):
        o = {"parent": "minecraft:item/generated", "textures": {"layer0": f"skyzer_beyond:item/{name}"}}
        if name == "recipe_card":
            o["overrides"] = [{"predicate": {"skyzer_beyond:written": 1}, "model": "skyzer_beyond:item/recipe_card_written"}]
        (m.ITEMS / f"{name}.json").write_text(json.dumps(o, indent=1), "utf-8")


DATA = m.ASSETS.parents[1] / "data"
BLOCKS = ("craft_station", "coupler", "output", "automation")


def recipes():
    def shaped(name, result, pattern, key, count=1):
        (DATA / f"skyzer_beyond/recipes/warehouse/{name}.json").write_text(json.dumps(
            {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pattern, "key": key,
             "result": {"item": f"skyzer_beyond:{result}", **({"count": count} if count > 1 else {})}}, indent=2) + "\n", "utf-8")
    iron, tube, casing, cable = {"tag": "forge:plates/iron"}, {"item": "create:electron_tube"}, {"item": "create:andesite_casing"}, {"item": "skyzer_beyond:warehouse_cable"}
    shaped("craft_station", "warehouse_craft_station", ["ETE", "ICI", "IRI"], {"I": iron, "E": tube, "T": {"item": "minecraft:crafting_table"}, "C": casing, "R": cable})
    shaped("coupler", "warehouse_coupler", ["PEP", "ICI", "IRI"], {"I": iron, "E": tube, "P": {"item": "minecraft:sticky_piston"}, "C": casing, "R": cable})
    shaped("output", "warehouse_output", ["IBI", "ECE", "IRI"], {"I": iron, "E": tube, "B": {"tag": "forge:chests/wooden"}, "C": casing, "R": cable})
    shaped("automation", "warehouse_automation", ["ELE", "ICI", "IRI"], {"I": iron, "E": tube, "L": {"item": "minecraft:lectern"}, "C": casing, "R": cable})
    shaped("recipe_card", "recipe_card", ["PPP", "PGP", "PPP"], {"P": {"item": "minecraft:paper"}, "G": {"tag": "forge:ingots/gold"}}, 8)
    for n in BLOCKS:
        (DATA / f"skyzer_beyond/loot_tables/blocks/warehouse_{n}.json").write_text(
            (DATA / "skyzer_beyond/loot_tables/blocks/warehouse_hub.json").read_text("utf-8").replace("warehouse_hub", f"warehouse_{n}"), "utf-8")


W = "skyzer_beyond.warehouse."
TEXTS = {
    "block.skyzer_beyond.warehouse_craft_station": ("Station de craft", "Crafting Station"),
    "block.skyzer_beyond.warehouse_coupler": ("Coupleur", "Coupler"),
    "block.skyzer_beyond.warehouse_output": ("Terminal de dépôt", "Output Terminal"),
    "block.skyzer_beyond.warehouse_automation": ("Station d'automatisation", "Automation Station"),
    "item.skyzer_beyond.recipe_card": ("Carte de recette", "Recipe Card"),
    W + "title.craft": ("Station de craft", "Crafting Station"),
    W + "title.coupler": ("Coupleur", "Coupler"),
    W + "title.output": ("Terminal de dépôt", "Output Terminal"),
    W + "title.automation": ("Automatisation", "Automation"),
    W + "output.made": ("Fabriqué pour toi", "Made for you"),
    W + "order.make": ("Fabriquer", "Craft"),
    W + "order.max": ("Max", "Max"),
    W + "order.max.tip": ("Tout ce que le stock permet", "As many as the stock allows"),
    W + "order.clear": ("Effacer", "Clear"),
    W + "order.pick": ("Choisis un objet, puis une case.", "Pick an item, then a slot."),
    W + "order.nothing": ("Aucune fabrication en cours.", "Nothing is being crafted."),
    W + "order.running": ("En cours", "Running"),
    W + "order.pause": ("Mettre en pause", "Pause"),
    W + "order.resume": ("Reprendre", "Resume"),
    W + "order.first": ("Faire passer devant", "Move to the front"),
    W + "order.stop": ("Annuler", "Cancel"),
    W + "order.sent": ("C'est parti.", "On its way."),
    W + "order.bad": ("Cette recette ne donne rien.", "This recipe makes nothing."),
    W + "order.many": ("Trop de fabrications en cours.", "Too many crafts are running."),
    W + "card.blank": ("Vierge : écris-la dans la Station d'automatisation.", "Blank: write it in the Automation Station."),
    W + "card.blanks": ("Cartes vierges : clique pour les reprendre", "Blank cards: click to take them back"),
    W + "card.cards": ("Cartes", "Cards"),
    W + "card.write": ("Écrire la carte", "Write the card"),
    W + "card.written": ("Carte écrite.", "Card written."),
    W + "card.bad": ("Dessine d'abord ce qui entre et ce qui sort.", "First draw what goes in and what comes out."),
    W + "card.none": ("Il faut une carte vierge.", "A blank card is needed."),
    W + "card.full": ("Plus de place pour une carte.", "No room for another card."),
    W + "card.empty": ("Clique sur le bloc avec des cartes vierges, puis dessine une recette ou prends-la dans JEI avec +.",
                       "Click the block with blank cards, then draw a recipe or take one from JEI with +."),
    W + "card.flagged": ("à vérifier, rien n'est sorti", "needs checking, nothing came out"),
    W + "card.copy": ("Copier", "Copy"),
    W + "card.copy.tip": ("La redessiner à gauche", "Draw it again on the left"),
    W + "card.erase": ("Effacer", "Erase"),
    W + "card.erase.tip": ("Elle redevient vierge", "It becomes blank again"),
    W + "card.take": ("Prendre", "Take"),
    W + "card.take.tip": ("La sortir de la Station", "Take it out of the Station"),
    W + "cause.none": ("Tout va bien.", "All good."),
    W + "cause.missing": ("Il manque", "Missing"),
    W + "cause.no_place": ("Aucune machine pour cette recette.", "No machine for this recipe."),
    W + "cause.busy": ("Attend une machine libre", "Waiting for a free machine"),
    W + "cause.no_recipe": ("Cette recette n'existe plus.", "This recipe no longer exists."),
    W + "cause.refused": ("La machine refuse un ingrédient.", "The machine refuses an ingredient."),
    W + "cause.no_output": ("Rien ne sort de la machine : est-elle allumée ?", "Nothing comes out of the machine: is it powered?"),
    W + "cause.output_full": ("Plus de place où poser le résultat.", "No room to put the result."),
    W + "cause.no_machine": ("Colle-le à une machine.", "Place it against a machine."),
    W + "cause.paused": ("En pause", "Paused"),
    W + "alert.made": ("Fabrication terminée", "Crafting finished"),
    W + "coupler.ok": ("Machine reconnue", "Machine recognised"),
    W + "coupler.mouth": ("Reçoit ce que la machine pousse", "Takes what the machine pushes out"),
    W + "coupler.fuel": ("Combustible", "Fuel"),
    W + "role.input": ("Entrée", "Input"),
    W + "role.reserved": ("Entrée réservée", "Reserved input"),
    W + "role.output": ("Sortie", "Output"),
    W + "role.fuel": ("Combustible", "Fuel"),
    W + "role.unknown": ("Pas utilisée", "Not used"),
    W + "face.all": ("Partout", "Everywhere"),
    W + "face.up": ("Dessus", "Top"),
    W + "face.down": ("Dessous", "Bottom"),
    W + "face.north": ("Nord", "North"),
    W + "face.south": ("Sud", "South"),
    W + "face.east": ("Est", "East"),
    W + "face.west": ("Ouest", "West"),
    W + "jei.unknown": ("Cette recette ne tient pas sur une carte.", "This recipe does not fit on a card."),
    W + "jei.no_machine": ("Colle un Coupleur à cette machine d'abord.", "Place a Coupler against this machine first."),
}


def tags():
    ids = [f"skyzer_beyond:warehouse_{n}" for n in BLOCKS]
    for p in ("minecraft/tags/blocks/mineable/pickaxe.json", "create/tags/blocks/non_movable.json", "mekanism/tags/blocks/cardboard_blacklist.json"):
        raw = (DATA / p).read_bytes().decode("utf-8")
        eol = "\r\n" if "\r\n" in raw else "\n"
        t = json.loads(raw)
        t["values"] += [i for i in ids if i not in t["values"]]
        (DATA / p).write_bytes((json.dumps(t, indent=2, ensure_ascii=False) + "\n").replace("\n", eol).encode("utf-8"))


def texts():
    """Ajoute les textes qui manquent, garde le reste tel quel."""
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


if __name__ == "__main__":
    if "textes" not in sys.argv:
        textures()
        models()
        recipes()
        tags()
    texts()
    print("ok")
