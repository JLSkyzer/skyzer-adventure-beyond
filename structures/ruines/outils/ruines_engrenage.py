"""Ateliers de l'Engrenage : à demi enfouis. Chacun montre en surface son emblème (une roue dentée, des cheminées)
au-dessus de salles de machines.

La Ruine est posée « depth » blocs sous le sol : la surface est à y = depth. Au-dessus, seuls les blocs écrits
remplacent le monde ; en dessous, les cases non écrites restent du rocher.
"""
import math

from ruines_base import AIR, DIRS, Build, log, slab, stairs, state

WALL = [("minecraft:stone_bricks", 6), ("minecraft:cracked_stone_bricks", 3), ("minecraft:andesite", 2),
        ("minecraft:cobblestone", 1), ("minecraft:mossy_stone_bricks", 1)]
DARK = [("minecraft:deepslate_bricks", 4), ("minecraft:cracked_deepslate_bricks", 1), ("minecraft:cobbled_deepslate", 2)]
FLOOR = [("minecraft:polished_andesite", 5), ("minecraft:andesite", 2), ("minecraft:stone_bricks", 2),
         ("minecraft:cobblestone", 1)]
RUBBLE = [("minecraft:cobblestone", 3), ("minecraft:gravel", 1), ("minecraft:cobbled_deepslate", 2),
          ("minecraft:tuff", 1)]
BRICK = [("minecraft:bricks", 6), ("minecraft:granite", 1), ("minecraft:polished_granite", 1)]
COPPER = [("minecraft:oxidized_cut_copper", 3), ("minecraft:weathered_cut_copper", 2)]
TRIM = "minecraft:polished_deepslate"
RIM = "minecraft:waxed_cut_copper"
SPOKE = "minecraft:polished_deepslate"
CASING = "create:andesite_casing"
BRASS = "create:brass_casing"
ST, SL = "minecraft:stone_brick_stairs", "minecraft:stone_brick_slab"
CST = "create:oxidized_copper_shingle_stairs"
CSL = "create:oxidized_copper_shingle_slab"
GIRDER = "create:metal_girder"
BARS = "create:andesite_bars"


def barrel(b, x, y, z, facing="up"):
    b.put(x, y, z, state("barrel", facing=facing, open=False))


def cog(b, x, y, z, axis="y", large=False):
    b.put(x, y, z, state("create:large_cogwheel" if large else "create:cogwheel", axis=axis, waterlogged=False))


def shaft(b, x, y, z, axis):
    b.put(x, y, z, state("create:shaft", axis=axis, waterlogged=False))


def girder(b, x, y, z):
    b.put(x, y, z, state(GIRDER))


def furnace(b, x, y, z, facing, lit=False):
    b.put(x, y, z, state("blast_furnace", facing=facing, lit=lit))


def gear(b, cx, cy, cz, r, plane="xy", teeth=8, rim=RIM, spoke=SPOKE, hub=TRIM, ymin=None, broken=None, layers=1):
    """Roue dentée en blocs, dressée (plan « xy » ou « zy ») : jante fine, rayons, moyeu et dents bien détachées.

    broken = (angle début, angle fin) manquant.
    """
    cells = {}
    for u in range(-r - 1, r + 2):
        for v in range(-r - 1, r + 2):
            d = math.hypot(u, v)
            if d <= 1.2:
                cells[(u, v)] = hub
            elif r - 1.25 <= d < r + .45:
                cells[(u, v)] = rim
            elif d < r - .5 and (u == 0 or v == 0 or (r >= 6 and abs(u) == abs(v))):
                cells[(u, v)] = spoke
                if r >= 6 and u != 0 and v != 0:
                    cells[(u - (1 if u > 0 else -1), v)] = spoke
    for k in range(teeth):
        a = 2 * math.pi * k / teeth
        co, si = math.cos(a), math.sin(a)
        for step in (1.0, 1.9 if r >= 6 else 1.0):
            u, v = round((r + step) * co), round((r + step) * si)
            cells[(u, v)] = rim
            wide = [(u, v + 1), (u + 1, v)] if r >= 6 else []
            if u and v:
                cells[(u - (1 if u > 0 else -1), v)] = rim
            for w in wide:
                if abs(co) > .9 and w[0] == u or abs(si) > .9 and w[1] == v:
                    cells[w] = rim
    for (u, v), m in cells.items():
        a = math.atan2(v, u) % (2 * math.pi)
        if broken and broken[0] <= a <= broken[1] and math.hypot(u, v) > 1.6:
            continue
        if ymin is not None and cy + v < ymin:
            continue
        for k in range(layers):
            x, y, z = (cx + u, cy + v, cz + k) if plane == "xy" else (cx + k, cy + v, cz + u)
            b.put(x, y, z, m)


def chimney(b, x, z, y0, y1, smoke=False, jag=2):
    """Cheminée de brique 3 x 3, tête ébréchée."""
    cells = [(x + dx, z + dz) for dx, dz in ((-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0))]
    for i, (cx, cz) in enumerate(cells):
        top = y1 - b.rng.randint(0, jag)
        for y in range(y0, top + 1):
            b.put(cx, y, cz, TRIM if (y1 - y) % 6 == 3 else b.pick(BRICK))
    for y in range(y0, y1):
        b.put(x, y, z, AIR)
    if smoke:
        b.put(x, y1 - 4, z, b.pick(BRICK))
        b.put(x, y1 - 3, z, state("campfire", facing="north", lit=True, signal_fire=True, waterlogged=False))


def crane(b, x0, x1, y, z, hook_x, drop):
    """Pont roulant : poutrelle en travers, chaîne et caisse suspendue."""
    for x in range(x0, x1 + 1):
        girder(b, x, y, z)
    b.chain(hook_x, y - 1, z, y - drop)
    barrel(b, hook_x, y - drop - 1, z)


def bench_row(b, x, z, dz, facing):
    """Établis d'artisan le long d'un mur."""
    kinds = ["crafting_table", "smithing_table", f"grindstone[face=floor,facing={facing}]",
             f"anvil[facing={facing}]", f"stonecutter[facing={facing}]"]
    for i, k in enumerate(kinds):
        b.put(x, 1, z + dz * i, "minecraft:" + k)


def rubble_ramp(b, x, z0, dz, height, width=2):
    """Éboulis en gradins : on monte et on redescend sans bloc en main."""
    for i in range(height):
        for w in range(width):
            h = height - i
            zz = z0 + dz * i
            b.fill(x + w, 1, zz, x + w, h, zz, RUBBLE)
            b.air(x + w, h + 1, zz, x + w, height + 4, zz)


def spiral(b, cx, cz, y0, y1, radius=2):
    for y in range(y0 + 1, y1 + 1):
        for x in range(cx - radius, cx + radius + 1):
            for z in range(cz - radius, cz + radius + 1):
                b.put(x, y, z, AIR)
    steps = [(x, -radius) for x in range(-radius, radius + 1)]
    steps += [(radius, z) for z in range(-radius + 1, radius + 1)]
    steps += [(x, radius) for x in range(radius - 1, -radius - 1, -1)]
    steps += [(-radius, z) for z in range(radius - 1, -radius, -1)]
    treads = {}
    for i, y in enumerate(range(y0 + 1, y1 + 1)):
        for k in range(2):
            dx, dz = steps[(2 * i + k) % len(steps)]
            for w in range(radius):
                ix = dx - (w if dx > 0 else -w if dx < 0 else 0)
                iz = dz - (w if dz > 0 else -w if dz < 0 else 0)
                b.put(cx + ix, y, cz + iz, b.pick(FLOOR))
                treads.setdefault(y, set()).add((cx + ix, cz + iz))
    # palier de surface, ouvert au-dessus des dernières marches
    opening = set().union(*(treads.get(y1 - k, set()) for k in (1, 2, 3)))
    for x in range(cx - radius, cx + radius + 1):
        for z in range(cz - radius, cz + radius + 1):
            if (x, z) not in opening:
                b.put(x, y1, z, b.pick(FLOOR))
    b.column(cx, cz, y0, y1 - y0 + 1, DARK)


# ====================================================================================== petites
def engrenage_small_1():
    """Le puits à poulie : toit à deux pans crevé, chevalement et grande poulie au-dessus du trou."""
    b = Build("engrenage_small_1", "engrenage", "small", 2101, "BURIED", surface=False, depth=6)
    b.fill(-6, 0, -6, 6, 0, 6, FLOOR)
    b.walls(-6, 1, -6, 6, 6, 6, WALL)
    b.air(-5, 1, -5, 5, 6, 5)
    # contreforts qui dépassent du sol
    for x in (-6, 6):
        for z in (-6, 0, 6):
            h = 9 if (x, z) != (6, 6) else 7
            b.column(x, z, 1, h, TRIM, slab("minecraft:deepslate_tile_slab"))
    # toit à deux pans, combles creux
    for x in range(-5, 6):
        for z in range(-6, 7):
            y = 7 + (6 - abs(z)) // 3
            for yy in range(7, y):
                b.put(x, yy, z, AIR)
            if abs(x) == 5:
                for yy in range(7, y):
                    b.put(x, yy, z, b.pick(WALL))
            if z != 0 and (6 - abs(z)) % 3 == 0:
                b.put(x, y, z, stairs(CST, "south" if z < 0 else "north"))
            else:
                b.put(x, y, z, b.pick(COPPER))
    # effondrement : le trou d'entrée et son éboulis
    for x in range(-4, 1):
        for z in range(-2, 6):
            if x in (-4, 0) and b.rng.random() < .4:
                continue
            b.air(x, 7, z, x, 11, z)
    rubble_ramp(b, -3, 5, -1, 6)
    # chevalement et poulie
    for z in (-3, 1):
        for x in (-4, 3):
            b.column(x, z, 7 if x > 0 else 1, 9 if x > 0 else 15, state("stripped_dark_oak_log", axis="y"))
    for z in (-3, 1):
        b.fill(-4, 15, z, 3, 15, z, log("stripped_dark_oak_log", "x"))
    b.fill(-1, 15, -3, -1, 15, 1, log("stripped_dark_oak_log", "z"))
    gear(b, 1, 13, -1, 4, plane="zy", teeth=8)
    b.fill(-1, 13, -1, 0, 13, -1, log("stripped_dark_oak_log", "x"))
    b.chain(-1, 8, -1, 12)
    barrel(b, -1, 7, -1)
    # cheminée de la petite forge
    chimney(b, 3, -4, 1, 14, smoke=True, jag=1)
    furnace(b, 2, 1, -4, "west")
    furnace(b, 3, 1, -3, "south")
    # atelier
    bench_row(b, 5, -1, 1, "west")
    for z in (-5, -4):
        barrel(b, -5, 1, z, "east")
    barrel(b, -5, 2, -5, "east")
    for y in (4,):
        for z in range(-5, 3):
            b.put(5, y, z, slab("minecraft:dark_oak_slab", top=True))
    barrel(b, 5, 5, -4)
    barrel(b, 5, 5, 1)
    for z in range(-5, 5):
        b.put(1, 1, z, state("rail", shape="north_south", waterlogged=False))
    for z in (-2, 0, 2):
        cog(b, -5, 3, z, "x")
    shaft(b, -5, 3, -1, "z")
    shaft(b, -5, 3, 1, "z")
    b.hang_lantern(3, 8, 2, length=3, soul=True)
    b.cobweb([(-5, 6, 5), (5, 6, 5), (5, 6, -5), (-4, 6, -5)])
    b.rubble(4, 5, 2, 10, RUBBLE, (ST,), (SL,), 2)
    b.chest(-1, 1, -4, "south")
    return b.finish()


def engrenage_small_2():
    """La fonderie : rotonde octogonale à coupole de cuivre et deux cheminées."""
    b = Build("engrenage_small_2", "engrenage", "small", 2102, "BURIED", surface=False, depth=6)

    def octo(x, z, r):
        return max(abs(x), abs(z), (abs(x) + abs(z)) * 5 // 7) <= r

    cells = [(x, z) for x in range(-6, 7) for z in range(-6, 7) if octo(x, z, 6)]
    for x, z in cells:
        b.put(x, 0, z, b.pick(FLOOR))
        if not octo(x, z, 5):
            for y in range(1, 7):
                b.put(x, y, z, b.pick(DARK if y < 3 else WALL))
            b.put(x, 7, z, TRIM)
        else:
            b.air(x, 1, z, x, 6, z)
    # pilastres aux huit angles
    for x, z in ((-6, -2), (-6, 2), (6, -2), (6, 2), (-2, -6), (2, -6), (-2, 6), (2, 6)):
        b.column(x, z, 1, 8, TRIM, slab("minecraft:deepslate_tile_slab"))
    # coupole à degrés : la clé s'est effondrée vers le sud-ouest
    for x, z in cells:
        d = math.hypot(x, z)
        top = 7 + max(0, min(5, int((6.6 - d) * 1.0)))
        broken = x - z < -1 and d < 5.8
        for y in range(7, top):
            if octo(x, z, 5):
                b.put(x, y, z, AIR)
        if broken:
            b.put(x, top, z, AIR)
            continue
        rib = x == 0 or z == 0 or abs(x) == abs(z)
        b.put(x, top, z, RIM if rib else b.pick(COPPER))
        if octo(x, z, 5) and top > 8 and not rib and d > 3:
            b.put(x, top - 1, z, AIR)
        # bord raccordé en 6-connexité
        if top > 7 and int((6.6 - d)) >= 1:
            b.put(x, top - 1, z, b.pick(COPPER) if octo(x, z, 5) else b.pick(WALL))
    # escalier d'éboulis vers la brèche
    rubble_ramp(b, -3, 4, -1, 6)
    # fosse de coulée au centre, sous grille
    for x in range(0, 3):
        for z in range(-2, 1):
            b.put(x, 0, z, "minecraft:magma_block")
    for x in range(-1, 4):
        for z in range(-3, 2):
            if x in (-1, 3) or z in (-3, 1):
                b.put(x, 1, z, slab("minecraft:deepslate_brick_slab"))
    b.put(1, 1, -1, state("cauldron"))
    crane(b, -4, 4, 6, -1, 1, 2)
    for z in (-2, 0, 2):
        furnace(b, 5, 1, z, "west", lit=False)
        b.put(5, 2, z, "minecraft:bricks")
        b.column(5, z, 3, 3, BRICK)
    for z in (-1, 1):
        b.put(5, 1, z, state("cauldron"))
    for x, z in ((-5, -1), (-5, 0), (-4, -3)):
        barrel(b, x, 1, z)
    b.put(-5, 2, -1, state("lantern", hanging=False, waterlogged=False))
    b.put(-2, 1, -5, "minecraft:anvil[facing=east]")
    b.put(-1, 1, -5, "minecraft:smithing_table")
    b.put(3, 1, -4, "minecraft:raw_iron_block")
    chimney(b, 5, -4, 1, 17, smoke=True, jag=1)
    chimney(b, 4, 4, 1, 11, jag=3)
    # la tête de la seconde cheminée gît sur la coupole et le sol
    b.rubble(5, 5, 2, 14, BRICK, ("minecraft:brick_stairs",), ("minecraft:brick_slab",), 3)
    gear(b, 0, 4, -6, 2, plane="xy", teeth=6)
    shaft(b, 0, 4, -5, "z")
    b.hang_lantern(-2, 9, 1, length=2, soul=True)
    b.cobweb([(-5, 6, 2), (2, 6, 5), (-2, 6, -5)])
    b.chest(2, 1, -5, "south")
    return b.finish()


# ====================================================================================== moyenne
def engrenage_medium():
    """L'atelier à toit en dents de scie : grande roue au mur, chaîne de montage, pont roulant, loge d'accès."""
    b = Build("engrenage_medium_1", "engrenage", "medium", 2200, "BURIED", surface=False, depth=12)
    b.fill(-12, 0, -12, 12, 0, 12, FLOOR)
    b.walls(-12, 1, -12, 12, 11, 12, WALL)
    b.air(-11, 1, -11, 11, 11, 11)
    for x in (-12, -6, 0, 6, 12):
        for z in (-12, 12):
            b.column(x, z, 1, 12, TRIM)
    for z in (-6, 0, 6):
        for x in (-12, 12):
            b.column(x, z, 1, 12, TRIM)
    # toit en dents de scie : trois sheds, verrières au sud, le deuxième crevé
    for z in range(-12, 13):
        local = (z + 12) % 8 if z < 12 else 7
        y = 12 + local // 2
        for x in range(-12, 13):
            edge = abs(x) == 12
            for yy in range(12, y):
                if edge or local == 7:
                    pane = (not edge) and x % 4 != 0
                    b.put(x, yy, z, state("create:ornate_iron_window_pane") if pane else b.pick(WALL))
                else:
                    b.put(x, yy, z, AIR)
            b.put(x, y, z, stairs(CST, "south") if local % 2 == 0 else b.pick(COPPER))
    # effondrement au sud-ouest : le toit est tombé dans l'atelier
    for x in range(-10, -2):
        for z in range(0, 11):
            if (x + 6) ** 2 / 17 + (z - 6) ** 2 / 26 < 1:
                b.air(x, 11, z, x, 16, z)
    b.rubble(-6, 7, 4, 120, RUBBLE, (ST,), (SL,), 5)
    b.rubble(-7, 6, 3, 30, COPPER, (CST,), (CSL,), 6)
    b.line((-11, 6, 4), (-3, 1, 8), state("stripped_dark_oak_log", axis="x"))
    # la grande roue contre le mur nord et sa transmission
    gear(b, 0, 6, -11, 5, plane="xy", teeth=8)
    shaft(b, 0, 6, -10, "z")
    cog(b, 0, 6, -9, "z", large=True)
    for x in range(-8, 9):
        if abs(x) > 5:
            shaft(b, x, 9, -11, "x")
    for x in (-9, 9):
        cog(b, x, 9, -11, "x")
    # chaîne de montage : tapis, rouages et deux presses
    for x in range(-7, 8):
        b.put(x, 1, 0, slab("minecraft:smooth_stone_slab", top=True) if x % 3 else CASING)
        if x % 3 == 1:
            cog(b, x, 1, 1, "z")
            cog(b, x, 1, -1, "z")
    for px in (-3, 3):
        for dz in (-2, 2):
            b.column(px, dz, 1, 5, state(GIRDER))
        for dz in range(-2, 3):
            girder(b, px, 6, dz)
        b.put(px, 5, 0, state("piston", extended=False, facing="down"))
    barrel(b, -7, 2, 0)
    b.put(1, 2, 0, "minecraft:iron_block")
    # pont roulant
    for z in (3,):
        crane(b, -11, 11, 9, z, 6, 4)
    # forge à l'ouest, établis et rayonnages à l'est
    for z in (-6, -4, -2):
        furnace(b, -11, 1, z, "east")
        b.put(-11, 2, z, "minecraft:bricks")
        b.column(-11, z, 3, 9, BRICK)
    for z in (-5, -3):
        b.put(-11, 1, z, state("cauldron"))
    bench_row(b, 11, -7, 1, "west")
    for y in (3, 5):
        for z in range(0, 6):
            b.put(11, y, z, slab("minecraft:dark_oak_slab", top=True))
            if (z + y) % 3:
                barrel(b, 11, y + 1, z, "west")
    for z in range(0, 6, 2):
        barrel(b, 11, 1, z, "west")
    # coursive nord-est, échelle d'accès
    for x in range(4, 12):
        for z in (-8, -7):
            b.put(x, 5, z, slab("create:andesite_alloy_block") if False else slab("minecraft:smooth_stone_slab", top=True))
        if x != 4:
            b.put(x, 6, -7, state(BARS))
    for x in (4, 8):
        b.column(x, -7, 1, 4, state(GIRDER))
    b.column(5, -7, 1, 5, state("create:andesite_ladder", facing="south", waterlogged=False))
    b.column(5, -8, 1, 4, CASING)
    # pièges : la plaque ouvre la trappe voisine au-dessus d'une fosse à toiles
    for x, z in ((-3, 5), (3, -5)):
        b.fill(x - 1, -3, z - 1, x + 2, -1, z + 1, "minecraft:cobbled_deepslate")
        b.air(x, 1, z, x + 1, 2, z)
        b.put(x, 0, z, b.pick(FLOOR))
        b.air(x + 1, -2, z, x + 1, -1, z)
        b.put(x + 1, -2, z, "minecraft:cobweb")
        b.put(x + 1, 0, z, state("iron_trapdoor", facing="east", half="top", open=False, powered=False,
                                  waterlogged=False))
        b.put(x, 1, z, state("polished_blackstone_pressure_plate", powered=False))
    for x, z in ((-8, -8), (8, 8), (-8, 2), (0, 7), (0, -6)):
        y = 12 + (((z + 12) % 8) // 2)
        b.hang_lantern(x, y, z, length=y - 9, soul=True)
    # accès : escalier tournant, loge en surface (ruinée) et son emblème
    spiral(b, 9, 9, 0, 12, radius=2)
    b.walls(6, 13, 6, 12, 17, 12, WALL)
    for i, (x, z) in enumerate(b.ring_cells(9, 9, 3, 1)):
        pass
    for x in range(6, 13):
        for z in range(6, 13):
            if x in (6, 12) or z in (6, 12):
                if (x - 6) + (z - 6) > 7 and b.rng.random() < .7:
                    b.air(x, 15 + b.rng.randint(0, 1), z, x, 17, z)
            else:
                b.air(x, 13, z, x, 17, z)
    spiral(b, 9, 9, 0, 12, radius=2)
    b.air(6, 13, 8, 6, 15, 10)
    for x in (6, 12):
        for z in (6, 12):
            b.column(x, z, 13, 6 if (x, z) != (12, 12) else 3, TRIM, slab("minecraft:deepslate_tile_slab"))
    gear(b, 9, 20, 6, 3, plane="xy", teeth=8, ymin=17)
    b.fill(6, 17, 6, 12, 17, 6, TRIM)
    chimney(b, -10, -10, 12, 21, smoke=True, jag=1)
    chimney(b, -10, 10, 12, 18, jag=3)
    b.chest(-10, 1, -10, "south")
    b.chest(10, 1, -10, "south")
    b.sentinel(0, 4, 0, "drone", 4)
    return b.finish()


# ====================================================================================== grand complexe
def _statue(b, x, z, parts):
    """Colosse inachevé sur son socle de montage : on voit comment les Sentinelles étaient fabriquées."""
    b.fill(x - 2, 1, z - 2, x + 2, 1, z + 2, slab("minecraft:deepslate_tile_slab"))
    for dz in (-1, 1):
        b.column(x, z + dz, 1, 3, "minecraft:polished_andesite")
    b.fill(x, 4, z - 1, x, 4, z + 1, TRIM)
    if parts >= 2:
        b.fill(x, 5, z - 1, x, 6, z + 1, "minecraft:iron_block" if parts == 3 else "minecraft:polished_andesite")
        b.put(x - 1, 5, z, state("redstone_lamp", lit=False))
        for dz in (-2, 2):
            b.column(x, z + dz, 4 if parts == 3 or dz < 0 else 6, 3 if parts == 3 or dz < 0 else 1, CASING)
            b.put(x, 6, z + dz, CASING)
    if parts >= 3:
        b.put(x, 7, z, BRASS)
        b.put(x, 8, z, slab("minecraft:smooth_stone_slab"))
    # échafaudage et chaîne de levage
    b.column(x + 2, z - 2, 1, 11, state(GIRDER))
    b.column(x + 2, z + 2, 1, 11, state(GIRDER))
    for dz in range(-2, 3):
        girder(b, x + 2, 12, z + dz)
    girder(b, x + 1, 12, z)
    girder(b, x, 12, z)
    b.chain(x, 11, z, {1: 5, 2: 7, 3: 9}[parts])


def engrenage_complex():
    """La grande forge : arène du Gardien sur une roue incrustée, chaîne des colosses, fonderie, et en surface la roue
    géante à demi enterrée, la porterie et les cheminées."""
    b = Build("engrenage_complex_1", "engrenage", "complex", 2300, "BURIED", surface=False, depth=28)
    b.fill(-28, 0, -28, 28, 0, 28, FLOOR)
    b.walls(-28, 1, -28, 28, 12, 28, WALL)
    b.air(-27, 1, -27, 27, 12, 27)
    b.fill(-28, 13, -28, 28, 13, 28, DARK)
    for v in range(-28, 29, 7):
        for x, z in ((v, -28), (v, 28), (-28, v), (28, v)):
            b.column(x, z, 1, 13, TRIM)
    # arène : une roue dentée incrustée dans le sol
    b.disc(0, 0, 0, 13, [("minecraft:polished_deepslate", 5), ("minecraft:deepslate_tiles", 3)])
    for x in range(-14, 15):
        for z in range(-14, 15):
            d = math.hypot(x, z)
            a = math.atan2(z, x) % (math.pi / 6)
            if 11.4 <= d <= 12.6 or (12.6 < d <= 14.4 and a < math.pi / 14):
                b.put(x, 0, z, RIM)
            elif 5.5 <= d <= 6.6 or (6.6 < d < 11.4 and (abs(x) <= 0 or abs(z) <= 0 or abs(abs(x) - abs(z)) <= 0)):
                b.put(x, 0, z, SPOKE)
    b.arena_core(0, 0)
    # colonnes, arcs et plafond de poutrelles
    posts = [(x, z) for x in (-15, 15) for z in (-15, -7, 7, 15)] + [(x, z) for x in (-7, 7) for z in (-15, 15)]
    for x, z in posts:
        b.fill(x - 1, 1, z - 1, x + 1, 1, z + 1, slab("minecraft:deepslate_tile_slab"))
        b.column(x, z, 1, 11, TRIM)
        for d, (dx, dz) in DIRS.items():
            b.put(x + dx, 11, z + dz, stairs("minecraft:polished_deepslate_stairs",
                                             {"north": "south", "south": "north", "east": "west", "west": "east"}[d],
                                             top=True))
    for v in (-15, -7, 7, 15):
        for x in range(-27, 28):
            girder(b, x, 12, v)
        for z in range(-27, 28):
            if abs(v) == 15 or abs(z) > 12:
                girder(b, v, 12, z)
    for x, z in posts:
        b.put(x, 12, z, TRIM)
    for x, z in ((-11, -11), (11, -11), (-11, 11), (11, 11), (0, -15), (0, 15), (-15, 0), (15, 0)):
        b.hang_lantern(x, 12 if (abs(x) != 11) else 13, z, length=3 if abs(x) != 11 else 4, soul=True)
    # fonderie à l'ouest : fours, canal de coulée sous grille, cuves
    for z in range(-18, 19, 6):
        b.fill(-27, 1, z - 2, -26, 4, z + 2, BRICK)
        furnace(b, -26, 1, z, "east", lit=False)
        b.put(-26, 2, z, state("iron_bars"))
        b.column(-27, z, 5, 8, BRICK)
        b.put(-24, 1, z, state("cauldron"))
        b.column(-26, z - 2, 5, 3, state(GIRDER))
    for z in range(-18, 19):
        b.put(-22, 0, z, "minecraft:magma_block")
        for x in (-23, -21):
            b.put(x, 1, z, slab("minecraft:deepslate_brick_slab"))
    crane(b, -27, -17, 9, 3, -22, 5)
    # chaîne des colosses à l'est
    for z, parts in ((-14, 3), (0, 2), (14, 1)):
        _statue(b, 22, z, parts)
    for z in range(-20, 21):
        b.put(26, 1, z, slab("minecraft:smooth_stone_slab", top=True))
        if z % 3 == 0:
            cog(b, 26, 2, z, "x")
    for z in range(-18, 19, 9):
        gear(b, 27, 7, z, 3, plane="zy", teeth=8)
    # grande roue au-dessus de la réserve et au mur sud
    gear(b, 0, 9, -17, 3, plane="xy", teeth=8, ymin=7)
    gear(b, 0, 7, 27, 5, plane="xy", teeth=10)
    for x in (-9, 9):
        gear(b, x, 7, 27, 3, plane="xy", teeth=8)
        shaft(b, x, 7, 26, "z")
    # archives au sud-ouest : rayonnages
    for x in (-20, -16, -12):
        for z in range(18, 25):
            barrel(b, x, 1, z, "east")
            b.put(x, 2, z, state("bookshelf") if z % 3 else CASING)
            b.put(x, 3, z, slab("minecraft:dark_oak_slab"))
    b.put(-9, 1, 21, state("lectern", facing="east", has_book=False, powered=False))
    # plafond effondré au sud-est
    for x in range(5, 19):
        for z in range(17, 27):
            if (x - 12) ** 2 / 38 + (z - 22) ** 2 / 22 < 1:
                b.air(x, 12, z, x, 13, z)
    b.rubble(12, 22, 7, 520, RUBBLE, (ST,), (SL,), 9)
    b.rubble(11, 21, 5, 90, DARK, ("minecraft:deepslate_brick_stairs",), ("minecraft:deepslate_brick_slab",), 10)
    # coursives hautes
    for x in range(-27, 28):
        for z in (-23, -22):
            if abs(x) > 8:
                b.put(x, 6, z, slab("minecraft:smooth_stone_slab", top=True))
        if abs(x) > 8 and x % 5 == 0:
            b.column(x, -22, 1, 5, state(GIRDER))
        if abs(x) > 8:
            b.put(x, 7, -22, state(BARS))
    b.column(10, -21, 1, 6, state("create:andesite_ladder", facing="south", waterlogged=False))
    b.column(10, -22, 1, 5, CASING)
    b.put(10, 7, -22, AIR)
    b.cobweb([(x, 12, z) for x in (-27, 27) for z in (-27, -26, 26, 27)])
    # réserve du nord (cristal sur le socle)
    cx, cz = b.vault(-4, -26, 4, -20, 5, WALL, TRIM)
    # ---- surface : la roue géante à demi enterrée
    gear(b, -3, 29, 13, 9, plane="xy", teeth=10, ymin=24, broken=(0.62, 0.98), layers=2)
    for x in (-6, -5, -1, 0):
        b.fill(x, 25, 13, x, 27, 14, DARK)
    # son éclat tombé devant elle
    for x, y, z in ((9, 29, 17), (10, 29, 17), (10, 29, 18), (11, 29, 18), (11, 29, 19), (9, 29, 16), (12, 29, 19),
                    (10, 30, 17), (13, 29, 19)):
        b.put(x, y, z, RIM)
        b.put(x, 28, z, b.pick(RUBBLE))
    # cheminées
    chimney(b, -21, -12, 13, 39, smoke=True, jag=1)
    chimney(b, -21, 6, 13, 35, jag=4)
    chimney(b, 19, -15, 13, 32, jag=5)
    b.rubble(19, -12, 2, 6, BRICK, ("minecraft:brick_stairs",), ("minecraft:brick_slab",), 1)
    # porterie au-dessus de la tour d'escalier
    for y in range(14, 29):
        b.walls(19, y, 19, 27, y, 27, WALL)
    b.air(20, 14, 20, 26, 28, 26)
    spiral(b, 23, 23, 0, 28, radius=3)
    b.air(19, 1, 21, 19, 4, 25)
    b.walls(19, 29, 19, 27, 35, 27, WALL)
    b.air(20, 29, 20, 26, 36, 26)
    for x in range(19, 28):
        for z in range(19, 28):
            if x in (19, 27) or z in (19, 27):
                cut = 36 - max(0, (x - 19) + (z - 19) - 8) // 2 - b.rng.randint(0, 2)
                if cut < 36:
                    b.air(x, cut, z, x, 36, z)
    b.air(19, 29, 21, 19, 33, 25)
    for z in (21, 25):
        b.put(19, 33, z, stairs(ST, "north" if z == 21 else "south", top=True))
    for x in (19, 27):
        for z in (19, 27):
            h = {(19, 19): 10, (19, 27): 8, (27, 19): 9, (27, 27): 4}[(x, z)]
            b.column(x, z, 29, h, TRIM, slab("minecraft:deepslate_tile_slab"))
    for z in (20, 26):
        b.hang_lantern(18, 34, z, length=1, soul=True)
        b.put(18, 34, z, stairs(ST, "east", top=True))
    gear(b, 18, 38, 23, 3, plane="zy", teeth=8, ymin=34)
    b.fill(19, 34, 21, 19, 35, 25, TRIM)
    # accès au bas de la tour
    b.air(17, 1, 21, 19, 4, 25)
    b.chest(cx - 2, 1, cz - 1, "south")
    b.chest(cx + 2, 1, cz - 1, "south")
    b.chest(-24, 1, 24, "north")
    b.chest(24, 1, -24, "south")
    for x, z in ((-18, -8), (-18, 8), (18, 0)):
        b.sentinel(x, 1, z, "warden")
    b.sentinel(-8, 7, 17, "drone", 4)
    b.sentinel(8, 7, -17, "drone", 4)
    b.sentinel(0, 1, -7, "colossus")
    return b.finish()


def builds():
    return [engrenage_small_1(), engrenage_small_2(), engrenage_medium(), engrenage_complex()]
