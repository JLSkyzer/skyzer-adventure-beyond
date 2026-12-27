"""Entrepôt (M24) : Casier et Rack compacteur, à tous les paliers. Textures, modèles, recettes, étiquettes. Dessins originaux.

    py -I tools/art/m24_etageres.py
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
GLOW = ("seve", "engrenage", "etoiles", "fusion")
TIERS = ("base", "copper", "iron", "gold", "diamond", "netherite", "emerald") + GLOW
LIT = {"forge_data": {"block_light": 15, "sky_light": 15}}


def textures():
    # porte du Casier : tôle bleu nuit, ouïes, étiquette, serrure
    door = m.plate(32, 32, m.NAVY_HI, 41, .05)
    d = ImageDraw.Draw(door)
    d.rectangle([1, 1, 30, 30], outline=m.NAVY_LO)
    for y in (5, 8, 11):
        m.rect(d, m.INK, (7, y, 18, 1))
        m.rect(d, m.shade(m.NAVY_HI, 1.25), (7, y + 1, 18, 1))
    m.rect(d, m.GOLD_LO, (8, 16, 11, 7))
    m.rect(d, (232, 222, 196), (9, 17, 9, 5))
    m.rect(d, (150, 138, 112), (10, 18, 7, 1), (10, 20, 5, 1))
    m.rect(d, m.STEEL_LO, (22, 15, 5, 10))
    m.rect(d, m.STEEL, (23, 16, 3, 8))
    m.rect(d, m.INK, (24, 21, 1, 2))
    door.save(m.BLOCK / "warehouse_locker_door.png")
    # fond du compacteur : une grande case en haut, deux petites en bas
    back = m.plate(32, 32, (30, 33, 52), 5, .07)
    d = ImageDraw.Draw(back)
    for y in range(3, 32, 4):
        m.rect(d, (24, 26, 42), (0, y, 32, 1))
    for x, y, w in ((10, 12, 12), (3, 26, 12), (17, 26, 12)):
        m.rect(d, m.INK, (x, y, w, 4))
        m.rect(d, m.GOLD_LO, (x, y - 1, w, 1))
    back.save(m.BLOCK / "warehouse_compactor_niche.png")
    # mâchoire de presse : acier rayé ambre
    jaw = m.plate(16, 16, m.STEEL, 43, .05)
    d = ImageDraw.Draw(jaw)
    for y in range(16):
        for x in range(16):
            if ((x + y) // 3) % 2:
                d.point((x, y), fill=m.shade(m.AMBER, .95) if 0 < x < 15 and 0 < y < 15 else m.shade(m.AMBER, .7))
    jaw.save(m.BLOCK / "warehouse_jaw.png")
    # cadenas d'une case réservée
    p = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(p)
    d.rectangle([4, 1, 11, 8], outline=m.INK, width=1)
    d.rectangle([5, 2, 10, 8], outline=m.STEEL_HI, width=1)
    d.rectangle([6, 3, 9, 8], outline=m.INK, width=1)
    d.rectangle([2, 7, 13, 14], fill=m.INK)
    d.rectangle([3, 8, 12, 13], fill=m.GOLD)
    d.line([(3, 8), (12, 8)], fill=m.GOLD_HI)
    d.rectangle([7, 10, 8, 12], fill=m.INK)
    p.save(m.BLOCK / "warehouse_padlock.png")


def shell():
    return m.el([0, 0, 0], [16, 16, 16], {
        "south": m.f("side", cull="south"), "east": m.f("side", cull="east"), "west": m.f("side", cull="west"),
        "up": m.f("top", cull="up"), "down": m.f("top", cull="down")})


def rim():
    return [m.full([0, 15, 0], [16, 16, 3], "gold", ("up", "east", "west", "south")), m.full([0, 0, 0], [16, 1, 3], "gold", ("down", "east", "west", "south")),
            m.full([0, 1, 0], [1, 15, 3], "gold", ("west", "south", "up", "down")), m.full([15, 1, 0], [16, 15, 3], "gold", ("east", "south", "up", "down"))]


def locker():
    out = [shell(), m.el([1, 1, 1.4], [15, 15, 1.4], {"north": m.f("dark")})] + rim()
    s = 14 / 3
    for i in range(3):
        for j in range(3):
            x, y = 1 + i * s, 1 + j * s
            a, b = [round(x + .25, 3), round(y + .25, 3), .5], [round(x + s - .25, 3), round(y + s - .25, 3), 1.4]
            o = m.full(a, b, "door", ("south",))
            for k, v in o["faces"].items():
                v["uv"] = [0, 0, 16, 16] if k == "north" else [0, 0, 16, 2]
            out.append(o)
            # poignée
            out.append(m.full([round(x + .75, 3), round(y + 1.5, 3), 0], [round(x + 1.35, 3), round(y + 3.1, 3), .5], "steel", ("south",)))
    return out


def compactor():
    out = [shell(), m.el([1, 1, 3], [15, 15, 3], {"north": m.f("niche", [1, 1, 15, 15])})] + rim()
    out += [m.full([1, 7.5, .3], [15, 8.5, 3], "steel", ("south", "east", "west")), m.full([7.5, 1, .3], [8.5, 7.5, 3], "steel", ("south", "up", "down"))]
    for x0, x1, r0, r1 in ((3.2, 4.4, 1, 3.2), (11.6, 12.8, 12.8, 15)):
        out.append(m.full([x0, 9.4, .6], [x1, 14.1, 3], "jaw", ("south",)))
        out.append(m.full([r0, 11, 1.2], [r1, 12.5, 2.7], "steel", ("south", "east", "west")))
    return out


def corners(n):
    a, boxes = .1, []
    for x0, x1 in ((a, 4.5), (11.5, 16 - a)):
        for y0, y1 in ((a, 1.3), (14.7, 16 - a)):
            boxes.append(([x0, y0, -.35], [x1, y1, 1]))
    for x0, x1 in ((a, 1.3), (14.7, 16 - a)):
        for y0, y1 in ((1.3, 4.5), (11.5, 14.7)):
            boxes.append(([x0, y0, -.35], [x1, y1, 1]))
    boxes.append(([6.5, 14.6, -.45], [9.5, 15.9, 1]))
    out = [m.full(p, q, "tier", ("south",)) for p, q in boxes]
    if n in GLOW:
        for b in out[:-1]:
            b["faces"]["north"].update(LIT)
        for v in out[-1]["faces"].values():
            v.update(LIT)
    return out


def models():
    for name, elements, tx in (("warehouse_locker", locker(), {"door": "warehouse_locker_door", "dark": "warehouse_dark"}),
                               ("warehouse_compactor", compactor(), {"niche": "warehouse_compactor_niche", "jaw": "warehouse_jaw"})):
        variants, overrides = {}, []
        for i, n in enumerate(TIERS):
            suffix = "" if n == "base" else "_" + n
            m.model(name + suffix, {
                "particle": "warehouse_plate" if n == "base" else "warehouse_tier" + suffix, "side": "warehouse_rack_side" + suffix, "top": "warehouse_rack_top" + suffix,
                "gold": "warehouse_gold", "steel": "warehouse_steel", **tx, **({} if n == "base" else {"tier": "warehouse_tier" + suffix})},
                elements + ([] if n == "base" else corners(n)))
            for d, y in m.ROT.items():
                variants[f"facing={d},tier={n}"] = m.rotated(name + suffix, d)
            if i:
                m.item(name + suffix, name + suffix)
                overrides.append({"predicate": {"skyzer_beyond:tier": i}, "model": f"skyzer_beyond:item/{name}{suffix}"})
        m.state(name, {"variants": variants})
        (m.ITEMS / f"{name}.json").write_text(json.dumps({"parent": m.NS + name, "overrides": overrides}, indent=1), "utf-8")


def recipes():
    for n, pattern, key in (
            ("locker", ["ITI", "TRT", "ITI"], {"I": {"tag": "forge:ingots/iron"}, "T": {"item": "minecraft:iron_trapdoor"}, "R": {"item": "skyzer_beyond:warehouse_rack"}}),
            ("compactor", ["IPI", "BRB", "IPI"], {"I": {"tag": "forge:ingots/iron"}, "P": {"item": "minecraft:piston"}, "B": {"tag": "forge:storage_blocks/iron"},
                                                  "R": {"item": "skyzer_beyond:warehouse_rack"}})):
        (DATA / f"skyzer_beyond/recipes/warehouse/{n}.json").write_text(json.dumps(
            {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pattern, "key": key,
             "result": {"item": f"skyzer_beyond:warehouse_{n}"}}, indent=2) + "\n", "utf-8")


TEXTS = {
    "block.skyzer_beyond.warehouse_locker": ("Casier", "Locker"),
    "block.skyzer_beyond.warehouse_compactor": ("Rack compacteur", "Compacting Rack"),
    "skyzer_beyond.warehouse.tier.name": ("%s (%s)", "%s (%s)"),
    "skyzer_beyond.warehouse.tier.copper": ("cuivre", "Copper"),
    "skyzer_beyond.warehouse.tier.iron": ("fer", "Iron"),
    "skyzer_beyond.warehouse.tier.gold": ("or", "Gold"),
    "skyzer_beyond.warehouse.tier.diamond": ("diamant", "Diamond"),
    "skyzer_beyond.warehouse.tier.netherite": ("Netherite", "Netherite"),
    "skyzer_beyond.warehouse.tier.emerald": ("émeraude", "Emerald"),
    "skyzer_beyond.warehouse.tier.seve": ("Sève", "Sap"),
    "skyzer_beyond.warehouse.tier.engrenage": ("Engrenage", "Gear"),
    "skyzer_beyond.warehouse.tier.etoiles": ("Étoiles", "Stars"),
    "skyzer_beyond.warehouse.tier.fusion": ("Fusion", "Fusion"),
    "skyzer_beyond.warehouse.locker.capacity": ("%s objets qui ne s'empilent pas", "%s items that don't stack"),
    "skyzer_beyond.warehouse.locker.used": ("%s / %s", "%s / %s"),
    "skyzer_beyond.warehouse.locker.stacks": ("Le Casier ne prend que ce qui ne s'empile pas.", "The Locker only takes items that don't stack."),
    "skyzer_beyond.warehouse.compactor.capacity": ("%s piles de la plus grande forme", "%s stacks of the largest form"),
    "skyzer_beyond.warehouse.compactor.no": ("Cet objet ne se compacte pas.", "This item doesn't compact."),
    "skyzer_beyond.warehouse.compactor.free": ("Compacteur libéré.", "Compacting Rack released."),
    "skyzer_beyond.warehouse.rack.locked": ("Case réservée.", "Slot reserved."),
    "skyzer_beyond.warehouse.rack.unlocked": ("Case libérée.", "Slot released."),
}


def lists():
    """Étiquettes et textes : ajoute ce qui manque, garde le reste tel quel."""
    ids = ["skyzer_beyond:warehouse_locker", "skyzer_beyond:warehouse_compactor"]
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


if __name__ == "__main__":
    textures()
    models()
    recipes()
    lists()
    print("ok")
