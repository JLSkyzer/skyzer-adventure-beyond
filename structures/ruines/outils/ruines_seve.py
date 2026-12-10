"""Sanctuaires de la Sève : temples éventrés que la forêt reprend. Pierre-vive claire, bois-vivant, feuillage.

Chaque structure a sa silhouette : l'autel sous le vieil arbre, la chapelle au pignon debout, la nef à rosace et
clocher brisé, le grand sanctuaire dominé par l'Arbre-Mère.
"""
import math

from ruines_base import AIR, DIRS, Build, log, slab, stairs, state

BRICKS = [("botania:livingrock_bricks", 5), ("botania:mossy_livingrock_bricks", 3), ("minecraft:mossy_stone_bricks", 3),
          ("botania:cracked_livingrock_bricks", 1)]
OLD = [("minecraft:mossy_stone_bricks", 4), ("minecraft:mossy_cobblestone", 2), ("botania:mossy_livingrock_bricks", 2),
       ("minecraft:cracked_stone_bricks", 1)]
FLOOR = [("minecraft:moss_block", 4), ("minecraft:mossy_cobblestone", 2), ("botania:livingrock", 2),
         ("minecraft:rooted_dirt", 1)]
PAVE = [("botania:livingrock_bricks", 5), ("botania:mossy_livingrock_bricks", 3), ("botania:cracked_livingrock_bricks", 1),
        ("minecraft:moss_block", 2)]
CHISEL = "botania:chiseled_livingrock_bricks"
PILLAR = "botania:polished_livingrock"
ST, SL = "botania:livingrock_bricks_stairs", "botania:livingrock_bricks_slab"
MST, MSL = "minecraft:mossy_stone_brick_stairs", "minecraft:mossy_stone_brick_slab"
WALL = "botania:livingrock_bricks_wall"
WOOD, GLOW = "botania:livingwood_log", "botania:glimmering_livingwood_log"
WOODST = "botania:livingwood_stairs"
CAPS = (ST, SL, MSL, WALL)
PLANTS = [("minecraft:fern", 4), ("minecraft:grass", 5), ("minecraft:azalea", 1), ("minecraft:allium", 1)]


def crystal(b, x, y, z):
    b.put(x, y, z, "skyzer_beyond:sap_crystal_cluster[facing=up,waterlogged=false]")


def arch_x(b, x0, x1, y, z, mix=BRICKS, thick=True):
    """Arc entre deux piliers x0 et x1 : naissance en marches renversées à y, clé au-dessus."""
    b.put(x0 + 1, y, z, stairs(ST, "west", top=True))
    b.put(x1 - 1, y, z, stairs(ST, "east", top=True))
    for x in range(x0 + 2, x1 - 1):
        b.put(x, y, z, slab(SL, top=True))
    if thick:
        for x in range(x0 + 1, x1):
            b.put(x, y + 1, z, b.pick(mix))


def arch_z(b, z0, z1, y, x, mix=BRICKS, thick=True):
    b.put(x, y, z0 + 1, stairs(ST, "north", top=True))
    b.put(x, y, z1 - 1, stairs(ST, "south", top=True))
    for z in range(z0 + 2, z1 - 1):
        b.put(x, y, z, slab(SL, top=True))
    if thick:
        for z in range(z0 + 1, z1):
            b.put(x, y + 1, z, b.pick(mix))


def pillar(b, x, z, height, broken=False):
    """Colonne à base moulurée et chapiteau ; brisée, elle finit en moignon."""
    b.column(x, z, 1, height, PILLAR)
    b.put(x, 1, z, CHISEL)
    if broken:
        b.put(x, height + 1, z, slab(SL))
    else:
        b.put(x, height, z, CHISEL)


def fallen_column(b, x, z, direction, length):
    """Tambours d'une colonne couchée, avec un éclat manquant."""
    dx, dz = DIRS[direction]
    gap = length // 2 + 1
    for i in range(length):
        if i != gap:
            b.put(x + dx * i, 1, z + dz * i, PILLAR if i % 3 else CHISEL)
    b.put(x + dx * length, 1, z + dz * length, stairs(ST, direction))


def tree(b, cx, cz, base_y, height, canopy, lean=(0, 0), thick=2, vines=14):
    """Vieil arbre de Sève : tronc penché, racines en contreforts, branches, frondaison et lianes à baies."""
    top = (cx + lean[0], base_y + height, cz + lean[1])
    for ox in range(thick):
        for oz in range(thick):
            h = height - (0 if (ox, oz) == (0, 0) else b.rng.randint(1, 3))
            t = h / height
            b.line((cx + ox, base_y, cz + oz),
                   (cx + ox + round(lean[0] * t), base_y + h, cz + oz + round(lean[1] * t)), log(WOOD))
    # racines
    for d, (dx, dz) in DIRS.items():
        ox, oz = (thick - 1 if dx > 0 else 0), (thick - 1 if dz > 0 else b.rng.randrange(thick))
        reach = b.rng.randint(1, 1 + thick)
        for i in range(1, reach + 1):
            x, z = cx + ox + dx * i, cz + oz + dz * i
            h = max(0, min(base_y + 2, base_y + thick - i + 1))
            for y in range(0, h):
                if b.free(x, y, z):
                    b.put(x, y, z, log(WOOD, "x" if dx else "z"))
            if h <= 0:
                b.put(x, 0, z, log(WOOD, "x" if dx else "z"))
    # branches et frondaison
    clumps = [(top[0], top[1], top[2], canopy, max(2, canopy - 2))]
    for k in range(4 + thick):
        a = 2 * math.pi * k / (4 + thick) + b.rng.uniform(-.3, .3)
        r = canopy - 1 + b.rng.randint(0, 2)
        start_y = base_y + int(height * b.rng.uniform(.6, .85))
        end = (top[0] + round(r * math.cos(a)), top[1] - b.rng.randint(0, 3), top[2] + round(r * math.sin(a)))
        t = (start_y - base_y) / height
        b.line((cx + round(lean[0] * t), start_y, cz + round(lean[1] * t)), end, log(WOOD))
        clumps.append((end[0], end[1], end[2], max(2, canopy // 2), 1 + canopy // 5))
    for x, y, z, rx, ry in clumps:
        b.blob(x, y, z, rx, ry, density=0.72, flowering=0.18)
    hung = 0
    leaves = [k for k, s in b.blocks.items() if "leaves" in s and (k[0] - top[0]) ** 2 + (k[2] - top[2]) ** 2 <= (canopy + 4) ** 2
              and b.free(k[0], k[1] - 1, k[2]) and k[1] > base_y + 3]
    b.rng.shuffle(leaves)
    for x, y, z in leaves:
        if hung >= vines:
            break
        b.cave_vine(x, y, z, b.rng.randint(1, 4))
        hung += 1


def glow(b, cx, cz, y):
    b.put(cx, y, cz, log(GLOW))


def erode_box(b, x0, z0, x1, z1):
    """Cellules d'une face droite, du coin (x0, z0) au coin (x1, z1)."""
    n = max(abs(x1 - x0), abs(z1 - z0))
    return [(round(x0 + (x1 - x0) * i / n), round(z0 + (z1 - z0) * i / n)) for i in range(n + 1)]


# ====================================================================================== petites
def seve_small_1():
    """L'autel au vieil arbre : une estrade à degrés, deux arcs, un arbre qui a soulevé le dallage."""
    b = Build("seve_small_1", "seve", "small", 1101, "BEARD")
    b.clear_disc(0, 0, 5)
    b.disc(0, 0, 0, 5, FLOOR)
    # parvis dallé en croix
    for x, z in [(x, z) for x in range(-1, 2) for z in range(-1, 6)]:
        b.put(x, 0, z, b.pick(PAVE))
    # estrade de l'autel
    b.fill(-2, 1, -3, 2, 1, -1, BRICKS)
    for x in range(-2, 3):
        b.put(x, 1, 0, stairs(ST, "north") if abs(x) < 2 else slab(SL))
    b.put(-3, 1, -2, stairs(MST, "east"))
    b.put(3, 1, -2, slab(MSL))
    b.put(0, 2, -2, CHISEL)
    crystal(b, 0, 3, -2)
    b.candle(-1, 2, -2, 3)
    b.candle(1, 2, -2, 1)
    b.candle(2, 2, -3, 2)
    # portique : deux arcs en façade, celui de droite a perdu sa clé
    for x, h in ((-4, 4), (0, 4)):
        pillar(b, x, 3, h)
    arch_x(b, -4, 0, 4, 3, thick=False)
    for x in (-4, -3, -1, 0):
        b.put(x, 5, 3, b.pick(BRICKS))
    b.put(-2, 5, 3, slab(SL))
    pillar(b, 3, 2, 3, broken=True)
    b.put(1, 4, 3, stairs(ST, "west", top=True))
    fallen_column(b, 4, 0, "north", 2)
    b.vines_on([(-4, 4, 3), (0, 4, 3), (0, 5, 3), (-4, 5, 3)], 0.6, 4)
    # l'arbre : au fond à droite, penché au-dessus de l'autel
    tree(b, 2, -4, 1, 7, 3, lean=(-2, 1), thick=2, vines=8)
    glow(b, 2, -4, 2)
    b.rubble(3, 3, 2, 10, OLD, (MST,), (MSL,), 2)
    b.moss(0, 0, 5, 0.22)
    b.sprinkle(0, 0, 5, 26, PLANTS)
    b.chest(-1, 2, -3, "south")
    return b.finish()


def seve_small_2():
    """La chapelle effondrée : le pignon sud tient encore, le toit est tombé dans le bassin."""
    b = Build("seve_small_2", "seve", "small", 1102, "BEARD")
    b.clear_square(0, 0, 5, 5)
    b.fill(-5, 0, -5, 5, 0, 5, FLOOR)
    b.fill(-3, 0, -4, 3, 0, 3, PAVE)
    # pignon : porte en arc, oculus, rampants
    for x in range(-4, 5):
        h = 9 - abs(x)
        if x == 4:
            h = 3
        b.column(x, 4, 1, h, BRICKS)
        if x not in (0, 4):
            b.put(x, h + 1, 4, stairs(ST, "east" if x < 0 else "west"))
    b.put(0, 10, 4, slab(SL))
    b.air(-1, 1, 4, 1, 3, 4)
    b.put(-1, 3, 4, stairs(ST, "west", top=True))
    b.put(1, 3, 4, stairs(ST, "east", top=True))
    b.put(0, 4, 4, CHISEL)
    for x, y in ((0, 7), (-1, 6), (1, 6), (0, 6)):
        b.put(x, y, 4, state("green_stained_glass_pane", waterlogged=False))
    for x, y in ((0, 8), (-1, 7), (1, 7), (-2, 6), (2, 6), (0, 5)):
        b.put(x, y, 4, CHISEL)
    for x in (-4, 4):
        b.column(x, 5, 1, 2, OLD, slab(MSL))
    # murs latéraux qui descendent vers le fond
    for x, hs in ((-4, (6, 5, 5, 3, 4, 2, 1)), (4, (3, 4, 2, 1, 1, 3, 2))):
        b.ruined_wall([(x, z) for z in range(3, -4, -1)], 1, hs, BRICKS, CAPS, 0.5)
    for z in (1, -2):
        b.air(-4, 2, z, -4, 3, z)
    # abside au fond : une seule baie debout
    b.ruined_wall([(x, -5) for x in range(-3, 4)], 1, (2, 3, 6, 4, 6, 2, 1), BRICKS, CAPS, 0.3)
    b.put(0, 5, -5, stairs(ST, "west", top=True))
    b.put(0, 6, -5, slab(SL))
    # chevrons restants et chevron tombé en travers
    b.line((-4, 6, 2), (-1, 7, 2), log(WOOD, "x"))
    b.line((-3, 1, -2), (2, 3, -1), log(WOOD, "x"))
    b.line((3, 1, -1), (3, 4, -1), log(WOOD))
    # bassin et piédestal de Sève
    b.fill(-2, 0, -3, 0, 0, -1, "minecraft:water[level=0]")
    b.fill(-2, -1, -3, 0, -1, -1, "minecraft:mossy_cobblestone")
    b.put(-1, 0, -2, CHISEL)
    b.put(-1, 1, -2, PILLAR)
    crystal(b, -1, 2, -2)
    b.put(-2, 1, -1, "minecraft:lily_pad")
    # bancs
    for z in (0, 2):
        for x in (-2, 2):
            b.put(x, 1, z, stairs(WOODST, "south"))
    b.put(1, 1, 0, slab("botania:livingwood_slab"))
    b.rubble(2, -3, 2, 12, OLD, (MST,), (MSL,), 2)
    b.vines_on([(-4, y, z) for y in (3, 5) for z in range(-1, 4)] + [(x, 5, 4) for x in range(-3, 4)], 0.3, 4)
    b.blob(-4, 7, 3, 1, 1)
    b.blob(-3, 1, -4, 1, 1)
    b.hang_lantern(0, 4, 3, length=0, soul=False)
    b.moss(0, 0, 5, 0.2)
    b.sprinkle(0, 0, 5, 22, PLANTS)
    b.chest(2, 1, -3, "south")
    return b.finish()


# ====================================================================================== moyenne
def seve_medium():
    """La nef : façade à rosace, clocher brisé, bas-côtés à arcades, bassin, abside scellée et arbre dans l'angle."""
    b = Build("seve_medium_1", "seve", "medium", 1200, "BEARD")
    b.clear_square(0, 0, 11, 11)
    b.fill(-11, 0, -11, 11, 0, 11, FLOOR)
    b.fill(-8, 0, -3, 8, 0, 9, PAVE)
    # murs gouttereaux percés de baies en ogive, contreforts
    for x, side in ((-9, -1), (9, 1)):
        cells = [(x, z) for z in range(-3, 10)]
        heights = [8, 8, 7, 8, 8, 6, 3, 2, 4, 7, 8, 8, 8] if side < 0 else [3, 5, 7, 8, 8, 8, 7, 8, 6, 4, 5, 2, 3]
        b.ruined_wall(cells, 1, heights, BRICKS, CAPS, 0.5)
        for z in (-1, 3, 7):
            for zz in (z, z + 1):
                for y in range(2, 6):
                    if b.solid(x, y + 1, zz):
                        b.put(x, y, zz, AIR)
            if b.solid(x, 6, z):
                b.put(x, 5, z, stairs(ST, "north", top=True))
                b.put(x, 5, z + 1, stairs(ST, "south", top=True))
        for z in (-3, 1, 5, 9):
            b.column(x + side, z, 1, 4, OLD)
            b.put(x + side, 5, z, stairs(ST, "west" if side > 0 else "east"))
    # façade sud : grand portail, rosace, pignon
    for x in range(-9, 10):
        h = 12 - max(0, abs(x) - 1) * 4 // 5
        if x > 4:
            h = max(3, h - (x - 3))
        b.column(x, 10, 1, h, BRICKS)
        if abs(x) > 1 and b.rng.random() < 0.7:
            b.put(x, h + 1, 10, stairs(ST, "east" if x < 0 else "west"))
    b.air(-2, 1, 10, 2, 4, 10)
    b.put(-2, 4, 10, stairs(ST, "west", top=True))
    b.put(2, 4, 10, stairs(ST, "east", top=True))
    b.put(-1, 5, 10, slab(SL, top=True))
    b.put(1, 5, 10, slab(SL, top=True))
    b.air(0, 5, 10, 0, 5, 10)
    for x in range(-3, 4):
        for y in range(6, 13):
            d = math.hypot(x, y - 9)
            if d < 2.3:
                b.put(x, y, 10, state("green_stained_glass_pane", waterlogged=False)
                      if (x + y) % 3 else state("white_stained_glass_pane", waterlogged=False))
            elif d < 3.3 and b.solid(x, y, 10):
                b.put(x, y, 10, CHISEL)
    for x, y in ((1, 9), (2, 10), (1, 10)):
        b.put(x, y, 10, AIR)
    for x in (-4, 4):
        b.column(x, 11, 1, 6, OLD, slab(MSL))
    b.put(0, 13, 10, WALL)
    crystal(b, 0, 14, 10)
    # clocher : tour carrée sud-ouest, éventrée en tête, avec sa chaîne et sa lanterne
    ring = [(x, 11) for x in range(-11, -7)] + [(-8, 10), (-8, 9)] + [(x, 8) for x in range(-9, -12, -1)] + \
           [(-11, 9), (-11, 10)]
    b.ruined_wall(ring, 1, [16, 15, 13, 12, 9, 10, 11, 13, 14, 15, 16], OLD, CAPS, 0.6)
    b.air(-8, 1, 9, -8, 3, 10)
    for y in (5, 9, 13):
        b.put(-11, y, 10, AIR)
        b.put(-10, y, 11, AIR)
    b.fill(-10, 13, 9, -9, 13, 10, slab("botania:livingwood_slab", top=True))
    b.hang_lantern(-10, 13, 10, length=3, soul=True)
    # colonnade et arcades
    for x in (-5, 5):
        for z in (-2, 2, 6):
            broken = (x, z) in ((5, 2), (-5, 6))
            pillar(b, x, z, 3 if broken else 6, broken)
        if x < 0:
            arch_z(b, -2, 2, 6, x)
        else:
            arch_z(b, -2, 2, 6, x, thick=False)
            arch_z(b, 6, 10, 6, x, thick=False)
    # charpente : trois fermes, la dernière tombée
    for z in (-2, 2):
        b.line((-5, 8, z), (0, 10, z), log(WOOD, "x"))
        b.line((0, 10, z), (5 if z == -2 else 3, 8 if z == -2 else 9, z), log(WOOD, "x"))
    b.line((-4, 1, 5), (3, 4, 7), log(WOOD, "x"))
    b.line((0, 10, -2), (0, 10, 2), log(WOOD, "z"))
    for x, z in ((-4, -2), (-3, -2), (-5, -2), (-4, -1), (-4, 0), (-3, -1)):
        b.put(x, 9, z, slab(SL))
        b.put(x, 8, z, slab(SL, top=True))
    b.hang_lantern(0, 10, 0, length=3)
    fallen_column(b, 5, 3, "west", 3)
    # bassin sacré
    b.walls(-3, 0, 0, 3, 0, 6, CHISEL)
    b.fill(-2, 0, 1, 2, 0, 5, "minecraft:water[level=0]")
    b.fill(-2, -1, 1, 2, -1, 5, "minecraft:mossy_stone_bricks")
    b.put(0, 0, 3, CHISEL)
    b.put(0, 1, 3, PILLAR)
    crystal(b, 0, 2, 3)
    for x, z in ((-3, 0), (3, 0), (-3, 6), (3, 6)):
        b.put(x, 1, z, WALL)
        b.lantern(x, 2, z)
    for x, z in ((-1, 2), (2, 4), (-2, 4)):
        b.put(x, 1, z, "minecraft:lily_pad")
    # bancs renversés et rangés
    for z in (7, 8):
        for x in (-3, -2, 2, 3):
            if b.rng.random() < 0.8:
                b.put(x, 1, z, stairs(WOODST, "south"))
    # arbre dans l'angle nord-est : il a avalé le mur
    tree(b, 7, -7, 1, 11, 4, lean=(-1, 2), thick=2, vines=18)
    glow(b, 7, -7, 3)
    # jardin funéraire nord-ouest
    for x, z in ((-9, -8), (-7, -8), (-9, -6), (-7, -6)):
        b.put(x, 1, z, b.pick(OLD))
        b.put(x, 2, z, slab(MSL))
    b.candle(-8, 1, -7, 3, lit=False)
    # abside scellée : la réserve, derrière la porte à Sève (énigme des trois leviers)
    cx, cz = b.vault(-3, -9, 3, -5, 5, BRICKS, CHISEL, code=3)
    for x in range(-4, 5):
        for z in range(-10, -3):
            edge = max(abs(x) - 2, abs(z + 7) - 1)
            if edge <= 0:
                b.put(x, 8, z, b.pick(BRICKS))
                b.put(x, 9, z, slab(SL))
            elif edge == 1:
                b.put(x, 8, z, stairs(ST, "east" if x < -2 else "west" if x > 2 else "south" if z < -7 else "north"))
    for x in (-3, 0, 3):
        b.column(x, -12, 1, 4, OLD)
        b.put(x, 5, -12, stairs(ST, "south"))
    for x in (-2, 2):
        b.put(x, 5, -11, CHISEL)
        b.put(x, 3, -11, CHISEL)
    b.blob(-3, 9, -8, 2, 1)
    b.blob(3, 8, -4, 1, 1)
    b.vines_on([(x, 6, -3) for x in (-5, -4, 4, 5)] + [(x, 5, z) for x in (-5, 5) for z in range(-11, -3)], 0.45, 5)
    for x in (-2, 2):
        b.candle(x, 1, -8, 3)
    b.rubble(7, 7, 3, 26, OLD, (MST, ST), (MSL, SL), 3)
    b.rubble(-7, 1, 2, 12, OLD, (MST,), (MSL,), 2)
    b.vines_on([(x, 6, z) for x in (-9, 9) for z in range(-3, 10, 2)] + [(x, 5, 10) for x in range(-8, 9, 2)], 0.45, 5)
    b.moss(0, 0, 11, 0.16)
    b.sprinkle(0, 0, 11, 80, PLANTS)
    b.chest(cx, 1, cz - 1, "south")
    b.chest(8, 1, 9, "west")
    b.sentinel(-7, 1, 4, "warden")
    b.sentinel(7, 1, 0, "warden")
    return b.finish()


# ====================================================================================== grand complexe
def _outer_wall(b):
    verts = [(round(27 * math.cos(math.pi / 3 * k)), round(27 * math.sin(math.pi / 3 * k))) for k in range(6)]
    for k in range(6):
        (x0, z0), (x1, z1) = verts[k], verts[(k + 1) % 6]
        cells = erode_box(b, x0, z0, x1, z1)
        n = len(cells)
        heights = b.profile(n, 5, 10, 2, breaches=1, breach_low=1)
        b.ruined_wall(cells, 1, heights, BRICKS, CAPS, 0.55)
        for i, (x, z) in enumerate(cells):
            if i % 5 == 2 and heights[i] >= 7:
                b.air(x, 2, z, x, 5, z)
                b.put(x, 6, z, slab(SL, top=True))
                b.put(x, 1, z, WALL)
            elif i % 5 == 0:
                # contrefort tourné vers l'extérieur
                ox, oz = x + round(1.4 * x / 27), z + round(1.4 * z / 27)
                h = min(heights[i], 5)
                b.column(ox, oz, 1, h, OLD, slab(MSL))
        b.vines_on([(x, 6, z) for x, z in cells[::3]], 0.4, 6)
    return verts


def _shrine(b, cx, cz, broken):
    """Petit sanctuaire à quatre piliers abritant un coffre."""
    b.fill(cx - 3, 0, cz - 3, cx + 3, 0, cz + 3, PAVE)
    for dx in (-3, 3):
        for dz in (-3, 3):
            short = broken and dx > 0 and dz < 0
            pillar(b, cx + dx, cz + dz, 3 if short else 5, short)
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 3, cz + 4):
            edge = max(abs(x - cx), abs(z - cz))
            if broken and x - cx > 0 and z - cz < 1:
                continue
            if edge == 3:
                b.put(x, 6, z, b.pick(BRICKS))
            elif edge == 2:
                b.put(x, 7, z, stairs(ST, "east" if x < cx else "west") if abs(x - cx) == 2
                      else stairs(ST, "south" if z < cz else "north"))
                b.put(x, 6, z, slab(SL, top=True))
            else:
                b.put(x, 7, z, b.pick(BRICKS))
    b.put(cx, 8, cz, CHISEL if broken else log(GLOW))
    if not broken:
        crystal(b, cx, 9, cz)
    b.hang_lantern(cx, 7, cz, length=1)


def seve_complex():
    """Le grand sanctuaire : parvis du Gardien ceint d'arcades, enceinte hexagonale, Arbre-Mère au nord."""
    b = Build("seve_complex_1", "seve", "complex", 1300, "BEARD")
    b.clear_disc(0, 0, 30)
    b.disc(0, 0, 0, 30, FLOOR)
    # arène : dallage clair, rosace de mousse et de bois-vivant, bord ciselé
    b.disc(0, 0, 0, 13, PAVE)
    b.ring(0, 0, 0, 12, CHISEL)
    b.ring(0, 0, 0, 7, "minecraft:moss_block", 1)
    for dx, dz in DIRS.values():
        b.trace(3 * dx, 3 * dz, 11 * dx, 11 * dz, log(WOOD, "x" if dx else "z"))
        b.put(7 * dx, 0, 7 * dz, log(GLOW))
    for dx in (-1, 1):
        for dz in (-1, 1):
            b.trace(3 * dx, 3 * dz, 6 * dx, 6 * dz, "minecraft:moss_block")
            b.put(5 * dx, 0, 5 * dz, log(GLOW))
    b.ring(0, 0, 0, 2, CHISEL)
    b.arena_core(0, 0)
    # chemins : porte sud, réserve au nord, sanctuaires est et ouest
    for x0, z0, x1, z1 in ((-2, 13, 2, 29), (-2, -17, 2, -13), (-20, -1, -13, 1), (13, -1, 20, 1)):
        b.fill(x0, 0, z0, x1, 0, z1, PAVE)
    # colonnade annulaire à arcades : les linteaux manquants gisent derrière les colonnes
    ring = [(round(15 * math.cos(2 * math.pi * k / 18)), round(15 * math.sin(2 * math.pi * k / 18))) for k in range(18)]
    fallen = {1, 6, 7, 11, 16}
    for k, (x, z) in enumerate(ring):
        broken = k in (7, 16)
        pillar(b, x, z, b.rng.randint(3, 5) if broken else 9, broken)
        if not broken:
            b.put(x, 10, z, slab(SL))
    for k, (x, z) in enumerate(ring):
        if k in fallen or (k + 1) % 18 in fallen & {7, 16} or k in (4,):
            if k not in (4, 13):
                a = 2 * math.pi * (k + .5) / 18
                b.rubble(round(17 * math.cos(a)), round(17 * math.sin(a)), 1, 7, OLD, (MST,), (MSL,), 2)
            continue
        nx, nz = ring[(k + 1) % 18]
        for p in erode_box(b, x, z, nx, nz)[1:-1]:
            b.put(p[0], 9, p[1], slab(SL, top=True))
        b.line((x, 10, z), (nx, 10, nz), BRICKS)
    for k in (2, 5, 10, 14):
        x, z = ring[k]
        b.vines_on([(x, 8, z)], 0.7, 6)
    for k in (0, 3, 9, 12):
        x, z = round(14 * math.cos(2 * math.pi * k / 18)), round(14 * math.sin(2 * math.pi * k / 18))
        b.put(x, 1, z, WALL)
        b.lantern(x, 2, z)
    # enceinte et tours d'angle
    verts = _outer_wall(b)
    for k, (x, z) in enumerate(verts):
        sx, sz = (x - 1 if x > 0 else x + 1 if x < 0 else x), (z - 1 if z > 0 else z + 1 if z < 0 else z)
        height = (15, 18, 7, 16, 12, 19)[k]
        cells = [(sx + dx, sz + dz) for dx, dz in ((-2, -1), (-2, 0), (-2, 1), (-1, 2), (0, 2), (1, 2), (2, 1),
                                                     (2, 0), (2, -1), (1, -2), (0, -2), (-1, -2))]
        cells = [c for c in cells if c[0] ** 2 + c[1] ** 2 <= 30 * 30 + 30]
        heights = b.profile(len(cells), height - 4, height, 2, breaches=1, breach_low=max(3, height - 8), closed=True)
        b.ruined_wall(cells, 1, heights, BRICKS, CAPS, 0.6)
        for y in range(5, height - 4, 5):
            for c in cells[1::3]:
                b.put(c[0], y, c[1], AIR)
            for c in cells:
                if b.solid(c[0], y + 2, c[1]):
                    b.put(c[0], y + 2, c[1], CHISEL)
        b.fill(sx - 1, height - 4, sz - 1, sx + 1, height - 4, sz + 1, BRICKS)
        for c in cells:
            if not b.solid(c[0], height - 4, c[1]):
                continue
        if k in (1, 5):
            b.put(sx, height - 3, sz, PILLAR)
            crystal(b, sx, height - 2, sz)
        b.vines_on([(c[0], height - 6, c[1]) for c in cells[::2]], 0.6, 7)
        if k == 2:
            b.rubble(sx - 2, sz - 3, 4, 45, OLD, (MST, ST), (MSL, SL), 3)
    # porte sud monumentale
    b.air(-4, 1, 20, 4, 9, 28)
    b.fill(-4, 0, 20, 4, 0, 28, PAVE)
    for x in (-6, -5, 5, 6):
        b.column(x, 23, 1, 11 if x < 0 else 9, BRICKS)
        b.column(x, 24, 1, 11 if x < 0 else 9, BRICKS)
        b.put(x, 5, 24, CHISEL)
    for x in (-6, -5, -4):
        b.put(x, 12, 23, stairs(ST, "east"))
    arch_x(b, -5, 5, 9, 23)
    arch_x(b, -4, 4, 8, 23, thick=False)
    b.put(3, 9, 23, AIR)
    b.put(2, 10, 23, AIR)
    b.put(0, 11, 23, CHISEL)
    crystal(b, 0, 12, 23)
    for x in (-3, 3):
        b.hang_lantern(x, 8, 23, length=1)
    # sanctuaires latéraux
    _shrine(b, -21, 0, broken=False)
    _shrine(b, 21, 0, broken=True)
    # jardins : parterres et arbres de Sève
    for cx, cz, h in ((-18, 11, 6), (18, 11, 8), (-17, -13, 8), (17, -13, 6), (-10, 19, 5), (11, 19, 6)):
        for x, z in [(x, z) for x in range(cx - 2, cx + 3) for z in range(cz - 2, cz + 3)
                     if max(abs(x - cx), abs(z - cz)) == 2]:
            if b.rng.random() < 0.7:
                b.put(x, 1, z, WALL if (x + z) % 2 else slab(MSL))
        b.fill(cx - 1, 0, cz - 1, cx + 1, 0, cz + 1, "minecraft:moss_block")
        tree(b, cx, cz, 1, h, 3, lean=(b.rng.randint(-1, 1), b.rng.randint(-1, 1)), thick=1, vines=4)
    # réserve du nord (cristal sur le socle)
    cx, cz = b.vault(-4, -23, 4, -18, 6, BRICKS, CHISEL)
    # l'Arbre-Mère, au-dessus de la réserve : le repère visible de loin
    tree(b, -1, -26, 1, 22, 5, lean=(1, 2), thick=3, vines=40)
    for y in (4, 9, 14):
        glow(b, 0, -26 + y // 8, y)
    for sx, ex in ((-2, -9), (2, 9), (-1, -6), (1, 6)):
        b.line((sx, 12, -26), (ex // 2, 9, -22), log(WOOD, "x"))
        b.line((ex // 2, 9, -22), (ex, 1, -18 - abs(ex) // 4), log(WOOD))
    b.blob(-5, 10, -22, 3, 1)
    b.blob(5, 11, -21, 3, 2)
    for x in (-3, 3):
        b.candle(x, 1, -22, 3)
    b.sprinkle(0, 0, 29, 320, PLANTS)
    for (x, y, z), s in list(b.blocks.items()):
        if y == 1 and x * x + z * z <= 121 and s != AIR:
            b.drop(x, y, z)
    b.moss(0, 0, 29, 0.05)
    b.air(-1, 1, -15, 1, 3, -13)
    b.chest(cx - 1, 1, cz, "south")
    b.chest(cx + 1, 1, cz, "south")
    b.chest(-21, 1, 0, "east")
    b.chest(21, 1, 0, "west")
    for x, z in ((-18, 0), (18, 0), (0, -14), (0, 17)):
        b.sentinel(x, 1, z, "warden")
    b.sentinel(-8, 1, -15, "sapcaster")
    b.sentinel(8, 1, -15, "sapcaster")
    b.sentinel(0, 1, -6, "colossus")
    return b.finish()


def builds():
    return [seve_small_1(), seve_small_2(), seve_medium(), seve_complex()]
