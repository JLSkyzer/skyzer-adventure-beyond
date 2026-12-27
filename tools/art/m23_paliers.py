"""Entrepôt (M23) : paliers de racks et leurs kits. Textures, modèles, recettes, étiquettes. Dessins originaux.

    py -I tools/art/m23_paliers.py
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
TEX_ITEM = m.ASSETS / "textures/item"

# couleur, matière au centre du kit, matière autour, motif 8 x 8, brille, noms
GLYPH = {
    "copper": ["........", ".##.....", ".####...", "...####.", ".....##.", "........", "........", "........"],
    "iron": ["........", ".######.", "........", ".######.", "........", ".######.", "........", "........"],
    "gold": ["........", "..####..", ".######.", ".######.", ".######.", "..####..", "........", "........"],
    "diamond": ["...##...", "..####..", ".######.", "########", ".######.", "..####..", "...##...", "........"],
    "netherite": ["##....##", "###..###", ".######.", "..####..", ".######.", "###..###", "##....##", "........"],
    "emerald": ["..####..", ".##..##.", ".#....#.", ".#....#.", ".#....#.", ".##..##.", "..####..", "........"],
    "seve": [".....###", "...#####", "..####.#", ".####.##", ".###.##.", "..#.###.", ".#.###..", "#......."],
    "engrenage": ["..#..#..", ".######.", "###..###", ".#....#.", ".#....#.", "###..###", ".######.", "..#..#.."],
    "etoiles": ["...##...", "...##...", ".######.", "########", ".######.", "..####..", ".##..##.", ".#....#."],
    "fusion": [".######.", "#......#", "#.####.#", "#.#..#.#", "#.#..#.#", "#.####.#", "#......#", ".######."],
}
TIERS = {
    "copper": ((206, 110, 74), "forge:ingots/copper", None, False, "Rack en cuivre", "Copper Rack"),
    "iron": ((214, 218, 226), "forge:ingots/iron", None, False, "Rack en fer", "Iron Rack"),
    "gold": ((255, 214, 64), "forge:ingots/gold", None, False, "Rack en or", "Gold Rack"),
    "diamond": ((94, 226, 224), "forge:gems/diamond", None, False, "Rack en diamant", "Diamond Rack"),
    "netherite": ((132, 112, 124), "forge:ingots/netherite", None, False, "Rack en Netherite", "Netherite Rack"),
    "emerald": ((46, 204, 104), "forge:gems/emerald", None, False, "Rack en émeraude", "Emerald Rack"),
    "seve": ((132, 224, 62), "botania:terrasteel_ingot", "botania:terrasteel_block", True, "Rack de la Sève", "Sap Rack"),
    "engrenage": ((214, 104, 236), "mekanism:alloy_atomic", "mekanism:steel_casing", True, "Rack de l'Engrenage", "Gear Rack"),
    "etoiles": ((255, 120, 74), "ad_astra:calorite_ingot", "ad_astra:calorite_block", True, "Rack des Étoiles", "Star Rack"),
    "fusion": ((86, 214, 255), "skyzer_beyond:refined_fusionite", "skyzer_beyond:fusionite_block", True, "Rack de Fusion", "Fusion Rack"),
}


def glyph(d, name, x, y, c):
    for j, row in enumerate(GLYPH[name]):
        for i, v in enumerate(row):
            if v == "#":
                d.point((x + i, y + j), fill=m.shade(c, 1.15 - j * .05))


def textures():
    side, top = Image.open(m.BLOCK / "warehouse_rack_side.png"), Image.open(m.BLOCK / "warehouse_rack_top.png")
    for n, (c, _, _, glow, _, _) in TIERS.items():
        # matière des cornières : bandes de lumière, deux points de rivet
        t = m.plate(16, 16, c, 31, .06)
        d = ImageDraw.Draw(t)
        for i in range(-16, 16, 6):
            d.line([(i, 15), (i + 15, 0)], fill=m.shade(c, 1.18))
        d.point((2, 2), fill=m.shade(c, .5))
        d.point((13, 13), fill=m.shade(c, .5))
        t.save(m.BLOCK / f"warehouse_tier_{n}.png")
        s = side.copy()
        d = ImageDraw.Draw(s)
        d.rectangle([10, 10, 21, 21], fill=m.INK, outline=c)
        glyph(d, n, 12, 12, c)
        for x, y in ((2, 2), (26, 2), (2, 26), (26, 26)):
            d.rectangle([x, y, x + 3, y + 3], fill=c, outline=m.shade(c, .7))
        s.save(m.BLOCK / f"warehouse_rack_side_{n}.png")
        s = top.copy()
        d = ImageDraw.Draw(s)
        m.rect(d, c, (15, 7, 2, 2), (15, 23, 2, 2), (7, 15, 2, 2), (23, 15, 2, 2), (2, 2, 4, 4), (26, 2, 4, 4), (2, 26, 4, 4), (26, 26, 4, 4))
        s.save(m.BLOCK / f"warehouse_rack_top_{n}.png")
        # kit : quatre cornières attachées par une sangle, le motif au centre
        k = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(k)
        for sx, sy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            box = lambda x, y, w, h, col: d.rectangle([31 - x - w + 1 if sx else x, 31 - y - h + 1 if sy else y,
                                                       31 - x if sx else x + w - 1, 31 - y if sy else y + h - 1], fill=col)
            box(2, 2, 12, 6, m.INK)
            box(2, 2, 6, 12, m.INK)
            box(3, 3, 10, 4, c)
            box(3, 3, 4, 10, c)
            box(3, 3, 10, 1, m.shade(c, 1.3) if not sy else m.shade(c, .7))
            box(4, 4, 1, 1, m.shade(c, .5))
        d.rectangle([9, 9, 22, 22], fill=m.INK, outline=m.GOLD)
        d.rectangle([10, 10, 21, 21], outline=m.GOLD_LO)
        glyph(d, n, 12, 12, c)
        k.save(TEX_ITEM / f"warehouse_kit_{n}.png")


def models():
    base = json.loads((m.MODELS / "warehouse_rack.json").read_text("utf-8"))["elements"]
    a = .1
    corner = []
    for x0, x1 in ((a, 4.5), (11.5, 16 - a)):
        for y0, y1 in ((a, 1.3), (14.7, 16 - a)):
            corner.append([[x0, y0, -.35], [x1, y1, 1]])
    for x0, x1 in ((a, 1.3), (14.7, 16 - a)):
        for y0, y1 in ((1.3, 4.5), (11.5, 14.7)):
            corner.append([[x0, y0, -.35], [x1, y1, 1]])
    for n, (c, _, _, glow, _, _) in TIERS.items():
        lit = {"forge_data": {"block_light": 15, "sky_light": 15}} if glow else {}
        boxes = [m.full(p, q, "tier", ("south",)) for p, q in corner]
        gem = m.full([6.5, 14.6, -.45], [9.5, 15.9, 1], "tier", ("south",))
        gem["faces"] = {k: {**v, **lit} for k, v in gem["faces"].items()}
        if glow:
            for b in boxes:
                b["faces"]["north"].update(lit)
        m.model(f"warehouse_rack_{n}", {
            "particle": f"warehouse_tier_{n}", "side": f"warehouse_rack_side_{n}", "top": f"warehouse_rack_top_{n}", "niche": "warehouse_rack_niche",
            "gold": "warehouse_gold", "steel": "warehouse_steel", "tier": f"warehouse_tier_{n}"}, base + boxes + [gem])
        m.facing(f"warehouse_rack_{n}")
        m.item(f"warehouse_rack_{n}", f"warehouse_rack_{n}")
        (m.ITEMS / f"warehouse_kit_{n}.json").write_text(json.dumps(
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"skyzer_beyond:item/warehouse_kit_{n}"}}, indent=1), "utf-8")


def recipes():
    for n, (_, around, center, _, _, _) in TIERS.items():
        key = {"M": {"tag": around} if ":" in around and "/" in around else {"item": around}, "C": {"item": center or "minecraft:iron_bars"}}
        r = {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["MMM", "MCM", "MMM"], "key": key,
             "result": {"item": f"skyzer_beyond:warehouse_kit_{n}"}}
        if n == "netherite":
            r["pattern"], r["key"]["G"] = ["GMG", "MCM", "GMG"], {"tag": "forge:ingots/gold"}
        if n == "engrenage":
            r = {"conditions": [{"type": "forge:mod_loaded", "modid": "mekanism"}], **r}
        (DATA / f"skyzer_beyond/recipes/warehouse/kit_{n}.json").write_text(json.dumps(r, indent=2), "utf-8")


def lists():
    """Étiquettes et textes : ajoute ce qui manque, garde le reste tel quel."""
    ids = [f"skyzer_beyond:warehouse_rack_{n}" for n in TIERS]
    for p in ("minecraft/tags/blocks/mineable/pickaxe.json", "create/tags/blocks/non_movable.json", "mekanism/tags/blocks/cardboard_blacklist.json"):
        raw = (DATA / p).read_bytes().decode("utf-8")
        eol = "\r\n" if "\r\n" in raw else "\n"
        t = json.loads(raw)
        t["values"] += [i for i in ids if i not in t["values"]]
        (DATA / p).write_bytes((json.dumps(t, indent=2, ensure_ascii=False) + "\n").replace("\n", eol).encode("utf-8"))
    for lang, col, kit in (("fr_fr", 4, "Kit : %s"), ("en_us", 5, "Kit: %s")):
        p = m.ASSETS / f"lang/{lang}.json"
        raw = p.read_bytes().decode("utf-8")
        eol = "\r\n" if "\r\n" in raw else "\n"
        have = json.loads(raw)
        new = {}
        for n, v in TIERS.items():
            new[f"block.skyzer_beyond.warehouse_rack_{n}"] = v[col]
            new[f"item.skyzer_beyond.warehouse_kit_{n}"] = kit % (v[col][0].lower() + v[col][1:] if lang == "fr_fr" else v[col])
        new["skyzer_beyond.warehouse.kit.use"] = "Clic droit sur : %s" if lang == "fr_fr" else "Right-click on: %s"
        new["skyzer_beyond.warehouse.kit.wrong"] = "Ce kit va sur : %s" if lang == "fr_fr" else "This kit goes on: %s"
        lines = "".join(f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)},{eol}" for k, v in new.items() if k not in have)
        mark = '  "block.skyzer_beyond.warehouse_rail"'
        assert raw.count(mark) == 1
        raw = raw.replace(mark, lines + mark)
        json.loads(raw)
        p.write_bytes(raw.encode("utf-8"))


textures()
models()
recipes()
lists()
sheet = Image.new("RGBA", (len(TIERS) * 104, 208), (24, 26, 40, 255))
for i, n in enumerate(TIERS):
    for j, p in enumerate((m.BLOCK / f"warehouse_rack_side_{n}.png", TEX_ITEM / f"warehouse_kit_{n}.png")):
        im = Image.open(p).convert("RGBA").resize((96, 96), Image.NEAREST)
        sheet.alpha_composite(im, (i * 104 + 4, j * 104 + 4))
sheet.save(HERE.parents[1] / "build/m23-paliers.png")
print("ok")
