"""Observatoires des Étoiles : fûts de calcite clairs, nervures d'ardoise, coupoles de cuivre vert, lunettes
braquées vers le ciel. Le contraste clair / sombre garde la silhouette lisible de loin, jour et nuit.
"""
import math

from ruines_base import AIR, DIRS, Build, slab, stairs, state

BASE = [("minecraft:polished_deepslate", 2), ("minecraft:deepslate_bricks", 4), ("minecraft:cracked_deepslate_bricks", 1)]
SHAFT = [("minecraft:calcite", 6), ("minecraft:polished_diorite", 2), ("minecraft:diorite", 2)]
RIB = [("minecraft:deepslate_tiles", 4), ("minecraft:cracked_deepslate_tiles", 1)]
FLOOR = [("minecraft:polished_deepslate", 4), ("minecraft:deepslate_tiles", 2), ("minecraft:blackstone", 1)]
DEBRIS = [("minecraft:cobbled_deepslate", 3), ("minecraft:calcite", 2), ("minecraft:diorite", 1), ("minecraft:tuff", 1)]
COPPER = [("minecraft:waxed_oxidized_cut_copper", 12), ("minecraft:waxed_weathered_cut_copper", 1),
          ("minecraft:waxed_oxidized_copper", 2)]
TRIM = "minecraft:waxed_oxidized_cut_copper"
TUBE = "minecraft:waxed_cut_copper"
BAND = "minecraft:waxed_weathered_cut_copper"
GLASS = "minecraft:purple_stained_glass"
PANE = "minecraft:purple_stained_glass_pane"
DST, DSL = "minecraft:deepslate_brick_stairs", "minecraft:deepslate_brick_slab"
CST, CSL = "minecraft:waxed_oxidized_cut_copper_stairs", "minecraft:waxed_oxidized_cut_copper_slab"
OST, OSL = "minecraft:diorite_stairs", "minecraft:diorite_slab"


def ore(b, x, y, z):
    b.put(x, y, z, "skyzer_beyond:fusionite_ore")


def end_rod(b, x, y, z, facing="up"):
    b.put(x, y, z, state("end_rod", facing=facing))


def pane(b, x, y, z):
    b.put(x, y, z, state(PANE, waterlogged=False))


def drum(b, cx, cz, r, heights, buttresses, base_h=2, windows=(), window_y=(4, 9), width=1):
    """Fût circulaire : soubassement sombre, parement clair, pilastres d'ardoise, hautes baies violettes.

    heights : fonction (angle) -> hauteur du mur ; buttresses : nombre de pilastres ; windows : indices des travées.
    """
    cells = b.ring_cells(cx, cz, r, width)
    for x, z in cells:
        a = math.atan2(z - cz, x - cx) % (2 * math.pi)
        h = heights(a)
        bay = int(a / (2 * math.pi) * buttresses) % buttresses
        centre = (bay + .5) * 2 * math.pi / buttresses
        off = abs(a - centre) * r
        for y in range(1, h + 1):
            if y <= base_h:
                b.put(x, y, z, b.pick(BASE))
            else:
                b.put(x, y, z, b.pick(SHAFT))
        if bay in windows and off <= 1.6:
            lo, hi = window_y
            for y in range(lo, min(hi, h - 1) + 1):
                if off <= .9 or y < hi:
                    pane(b, x, y, z)
            if hi + 1 < h:
                b.put(x, hi + 1, z, TRIM)
        if h > base_h and b.rng.random() < .25:
            b.put(x, h + 1, z, slab(OSL))


def pilasters(b, cx, cz, r, count, heights, phase=0.0):
    """Contreforts d'ardoise à ressauts, coiffés d'une tige lumineuse quand ils sont entiers."""
    for k in range(count):
        a = phase + 2 * math.pi * k / count
        x, z = cx + round((r + .6) * math.cos(a)), cz + round((r + .6) * math.sin(a))
        h = heights[k % len(heights)]
        if h <= 0:
            continue
        b.column(x, z, 1, h, RIB)
        fx, fz = cx + round((r + 1.7) * math.cos(a)), cz + round((r + 1.7) * math.sin(a))
        b.column(fx, fz, 1, max(1, h // 3), BASE, slab(DSL))
        if h >= max(heights) - 1:
            end_rod(b, x, h + 1, z)
        else:
            b.put(x, h + 1, z, slab(DSL))


def cornice(b, cx, y, cz, r, gaps=None):
    for x, z in b.ring_cells(cx, cz, r, 2):
        a = math.atan2(z - cz, x - cx) % (2 * math.pi)
        if gaps and gaps(a):
            continue
        b.put(x, y, z, b.pick(COPPER))


def dome(b, cx, y0, cz, r, broken, glass_every=8, thickness=1.35, squash=1.0):
    """Coupole de cuivre à nervures ; broken(dx, dy, dz) retire la partie effondrée."""
    for x in range(cx - r - 1, cx + r + 2):
        for z in range(cz - r - 1, cz + r + 2):
            for y in range(0, int(r * squash + .5) + 1):
                dx, dz = x - cx, z - cz
                d = math.sqrt(dx * dx + dz * dz + (y / squash) ** 2)
                if not (r - thickness + .4 <= d < r + .45) or broken(dx, y, dz):
                    continue
                a = math.atan2(dz, dx) % (2 * math.pi)
                step = 2 * math.pi / glass_every
                off = abs((a + step / 2) % step - step / 2) * math.hypot(dx, dz)
                if off <= .7:
                    m = BAND
                elif 3 <= y <= r * .72 and off >= r * .2:
                    m = GLASS
                else:
                    m = b.pick(COPPER)
                b.put(x, y0 + y, z, m)


def telescope(b, x, y, z, dz, dy, length, wide=True):
    """Lunette oblique : tube de cuivre bagué, objectif de verre. dz, dy : pas par bloc de longueur."""
    cells = []
    for i in range(length):
        px, py, pz = x, y + round(i * dy), z + round(i * dz)
        cells.append((px, py, pz))
    prev = cells[0]
    for i, c in enumerate(cells):
        m = BAND if i % 4 == 3 else TUBE
        b.line(prev, c, m)
        if wide and i > 1:
            b.put(c[0] - 1, c[1], c[2], m)
            b.put(c[0], c[1] - 1, c[2], m)
            b.put(c[0] - 1, c[1] - 1, c[2], m)
        prev = c
    ex, ey, ez = cells[-1]
    for ox in ((-1, 0) if wide else (0,)):
        for oy in ((-1, 0) if wide else (0,)):
            b.put(ex + ox, ey + oy, ez, "minecraft:light_blue_stained_glass")
    return cells


def star_chart(b, r_out, r_in):
    """Carte du ciel au sol : deux orbites et des constellations de calcite."""
    b.ring(0, 0, 0, r_out, "minecraft:purple_concrete")
    b.ring(0, 0, 0, r_in, "minecraft:cyan_concrete")
    for pts in (((-5, -2), (-3, -4), (-1, -3)), ((2, 3), (4, 4), (5, 2), (6, 4)), ((-4, 3), (-2, 5), (0, 4))):
        for p, q in zip(pts, pts[1:]):
            if p[0] ** 2 + p[1] ** 2 < r_out ** 2 and q[0] ** 2 + q[1] ** 2 < r_out ** 2:
                b.trace(p[0], p[1], q[0], q[1], "minecraft:calcite")
                b.put(p[0], 0, p[1], "minecraft:crying_obsidian")
                b.put(q[0], 0, q[1], "minecraft:crying_obsidian")


# ====================================================================================== petites
def etoiles_small_1():
    """La lunette : tourelle intacte jusqu'à la corniche, demi-coupole fendue, lunette braquée au sud."""
    b = Build("etoiles_small_1", "etoiles", "small", 3101, "BEARD")
    b.clear_disc(0, 0, 5)
    b.disc(0, 0, 0, 5, FLOOR)
    drum(b, 0, 0, 4, lambda a: 9, 8, base_h=3, windows=(0, 3, 4, 7), window_y=(4, 6))
    pilasters(b, 0, 0, 4, 4, (9, 9, 6, 9), phase=math.pi / 4)
    # porte au sud
    b.air(-1, 1, 3, 1, 3, 5)
    b.put(-1, 3, 4, stairs(DST, "west", top=True))
    b.put(1, 3, 4, stairs(DST, "east", top=True))
    for x in (-2, 2):
        b.column(x, 4, 1, 4, RIB, slab(DSL))
    cornice(b, 0, 10, 0, 4)
    dome(b, 0, 11, 0, 4, lambda dx, y, dz: (abs(dx) <= 1 and dz >= -1) or (dx > 1 and dz < -1 and y > 0), glass_every=4,
         squash=.7)
    # plancher d'observation et échelle
    for x, z in [(x, z) for x in range(-3, 4) for z in range(-3, 4) if x * x + z * z <= 11]:
        if not (x >= 1 and z >= 0):
            b.put(x, 5, z, slab("minecraft:dark_oak_slab", top=True))
    b.column(-3, 0, 1, 5, state("ladder", facing="east", waterlogged=False))
    # la lunette, sortie par la fente
    b.column(0, -1, 1, 8, state("polished_deepslate_wall"))
    telescope(b, 1, 10, -1, 0.9, 0.75, 9, wide=True)
    b.put(1, 9, -1, TUBE)
    b.put(0, 9, -1, TUBE)
    b.put(-2, 6, -2, state("lectern", facing="south", has_book=False, powered=False))
    b.put(2, 1, -2, "minecraft:bookshelf")
    b.put(2, 2, -2, state("candle", candles=2, lit=True, waterlogged=False))
    b.put(0, 0, 0, "minecraft:crying_obsidian")
    for x, z in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        b.put(x, 0, z, "minecraft:smooth_quartz")
    b.hang_lantern(0, 5, -2, length=0, soul=True)
    ore(b, -4, 1, 3)
    ore(b, 4, 1, -3)
    ore(b, -3, 0, 2)
    b.rubble(4, 3, 2, 12, DEBRIS, (DST, OST), (DSL, OSL), 2)
    b.chest(0, 1, -2, "south")
    return b.finish()


def etoiles_small_2():
    """La coupole tombée : un moignon de tour d'un côté, sa coupole échouée de l'autre, la lunette au sol."""
    b = Build("etoiles_small_2", "etoiles", "small", 3102, "BEARD")
    b.clear_square(0, 0, 6, 6)
    b.disc(0, 0, 0, 6, FLOOR)
    # moignon : haut au fond, arasé du côté où la coupole est partie
    cx, cz = -2, -2

    def height(a):
        d = abs((a - math.radians(225) + math.pi) % (2 * math.pi) - math.pi)
        return max(2, int(9.5 - d * 2.4))

    drum(b, cx, cz, 3, height, 6, base_h=2, windows=(3,), window_y=(3, 5), width=1.5)
    pilasters(b, cx, cz, 3, 4, (2, 3, 6, 2), phase=math.pi / 4)
    b.air(cx + 2, 1, cz, cx + 3, 3, cz + 1)
    b.column(cx, cz, 1, 2, state("polished_deepslate_wall"))
    b.put(cx, 3, cz, TUBE)
    # escalier brisé qui ne mène plus nulle part
    for i, (x, z) in enumerate(((-3, -4), (-2, -4), (-1, -4), (0, -3), (0, -2))):
        b.column(x, z, 1, i + 1, BASE)
    # la coupole couchée : une conque ouverte vers la tour, où l'on entre
    ox, oz = 2, 2
    for x in range(-2, 7):
        for z in range(-2, 7):
            for y in range(1, 6):
                dx, dz, dy = x - ox, z - oz, y - 1
                d = math.sqrt(dx * dx + dz * dz + dy * dy)
                if not (3.0 <= d < 4.45) or dx + dz < -1:
                    continue
                rib = dx == 0 or dz == 0 or dx == dz
                b.put(x, y, z, BAND if rib else GLASS if (dy in (2, 3) and abs(dx - dz) >= 2) else b.pick(COPPER))
    for x, z in [(x, z) for x in range(0, 5) for z in range(0, 5)]:
        if math.hypot(x - ox, z - oz) < 3:
            b.air(x, 1, z, x, 2, z)
    # lunette brisée en deux tronçons
    for x, z in ((-5, 3), (-4, 3), (-3, 4), (-2, 4), (-3, 3), (-2, 3)):
        b.put(x, 1, z, BAND if x == -4 else TUBE)
    b.put(-1, 1, 5, TUBE)
    b.put(0, 1, 5, "minecraft:light_blue_stained_glass")
    # cratère d'impact et filon mis au jour
    for x, y, z in ((4, 0, -3), (5, 0, -2), (4, 0, -2), (3, 0, -3)):
        b.put(x, y, z, "minecraft:blackstone")
    ore(b, 4, 1, -3)
    ore(b, 5, 1, -2)
    ore(b, 4, 0, -2)
    ore(b, 3, 0, -3)
    end_rod(b, -5, 1, -3)
    b.lantern(3, 1, 4, soul=True)
    b.rubble(1, -4, 2, 16, DEBRIS, (DST, OST), (DSL, OSL), 2)
    b.rubble(-4, 1, 2, 8, DEBRIS, (OST,), (OSL,), 2)
    b.chest(2, 1, 3, "north")
    return b.finish()


# ====================================================================================== moyenne
def etoiles_medium():
    """L'observatoire : coupole crevée au nord-est, grande lunette sortant par la brèche, planétaire suspendu."""
    b = Build("etoiles_medium_1", "etoiles", "medium", 3200, "BEARD")
    b.clear_disc(0, 0, 11)
    b.disc(0, 0, 0, 10, FLOOR)
    star_chart(b, 7, 4)

    def wall(a):
        d = abs((a - math.radians(315) + math.pi) % (2 * math.pi) - math.pi)   # brèche au nord-est
        return 13 if d > .75 else max(4, int(4 + d * 12) + b.rng.randint(-1, 1))

    drum(b, 0, 0, 9, wall, 8, base_h=3, windows=(0, 1, 2, 3, 4, 5, 6, 7), window_y=(5, 10))
    pilasters(b, 0, 0, 9, 8, (15, 15, 15, 15, 15, 13, 5, 9), phase=0)

    def gap(a):
        return abs((a - math.radians(315) + math.pi) % (2 * math.pi) - math.pi) < .7

    cornice(b, 0, 14, 0, 9, gap)
    jag = {}

    def broken(dx, y, dz):
        k = (dx, dz)
        jag.setdefault(k, b.rng.uniform(-1.6, 1.6))
        return (dx - dz) + jag[k] + y * .6 > 6 or (abs(dx) <= 1 and dz > 1 and y > 3)

    dome(b, 0, 15, 0, 9, broken)
    b.put(0, 25, 0, TRIM)
    end_rod(b, 0, 26, 0)
    # porte monumentale au sud
    b.air(-2, 1, 7, 2, 4, 11)
    b.put(-2, 4, 9, stairs(DST, "west", top=True))
    b.put(2, 4, 9, stairs(DST, "east", top=True))
    for x in (-3, 3):
        b.column(x, 9, 1, 6, RIB, slab(DSL))
        b.column(x, 10, 1, 4, RIB, state("soul_lantern", hanging=False, waterlogged=False))
    for x in range(-2, 3):
        b.put(x, 5, 9, b.pick(RIB))
        b.put(x, 6, 9, slab(DSL))
    # galerie à mi-hauteur : on y monte par un escalier le long du mur ouest
    for x in range(-8, 9):
        for z in range(-8, 9):
            d = math.hypot(x, z)
            if 5.6 <= d < 8.6 and not (x > 3 and z < -2) and not (abs(x) <= 3 and z > 3):
                b.put(x, 7, z, slab("minecraft:deepslate_tile_slab", top=True))
            if 5.6 <= d < 6.4 and x < -2 and z < 1:
                b.put(x, 8, z, state("iron_bars", waterlogged=False))
    stair = [(-7, 4), (-7, 3), (-7, 2), (-7, 1), (-7, 0), (-7, -1), (-7, -2)]
    for i, (x, z) in enumerate(stair):
        b.column(x, z, 1, i, BASE)
        b.put(x, i + 1, z, stairs(DST, "north"))
        b.air(x, i + 2, z, x, i + 4, z)
        b.put(x - 0, 8, z, AIR) if i >= 4 else None
    # la grande lunette sur son affût, braquée vers la brèche
    b.fill(-2, 1, 1, 1, 1, 4, slab("minecraft:deepslate_tile_slab"))
    for x in (-2, 1):
        b.column(x, 2, 1, 5, state("polished_deepslate_wall"))
        b.put(x, 6, 2, TRIM)
    b.fill(-1, 6, 2, 0, 6, 2, TRIM)
    b.column(0, 3, 1, 5, "minecraft:polished_deepslate")
    telescope(b, 0, 7, 3, -0.8, 0.85, 19, wide=True)
    b.put(0, 6, 3, TUBE)
    # planétaire : un soleil et trois mondes pendus à la coupole
    b.chain(-4, 17, 1, 22)
    for x, y, z, m in ((-4, 16, 1, "minecraft:shroomlight"), (-2, 16, 1, "minecraft:cyan_concrete"),
                       (-6, 16, 1, "minecraft:red_concrete"), (-4, 16, 4, "minecraft:purple_concrete")):
        b.put(x, y, z, m)
    b.put(-3, 16, 1, state("chain", axis="x", waterlogged=False))
    b.put(-5, 16, 1, state("chain", axis="x", waterlogged=False))
    for z in (2, 3):
        b.put(-4, 16, z, state("chain", axis="z", waterlogged=False))
    b.put(-4, 23, 1, TRIM)
    # pupitres et archives
    b.put(5, 1, 3, state("lectern", facing="west", has_book=False, powered=False))
    b.put(-4, 1, 6, state("cartography_table"))
    for x, z in ((6, 4), (7, 3), (6, 3)):
        b.put(x, 1, z, "minecraft:bookshelf")
    b.put(6, 2, 3, state("candle", candles=3, lit=True, waterlogged=False))
    # la coupole tombée dehors et le filon sous la brèche
    b.rubble(8, -8, 3, 40, COPPER, (CST,), (CSL,), 3)
    b.rubble(6, -5, 3, 24, DEBRIS, (DST, OST), (DSL, OSL), 2)
    for x, y, z in ((-10, 2, 0), (-9, 3, 3), (9, 2, -2), (8, 1, -6), (7, 1, -7), (6, 1, -5), (9, 1, -4),
                    (-2, 0, 7), (3, 0, 5)):
        ore(b, x, y, z)
    # réserve du fond : énigme des constellations (leviers dans l'ordre des bougies)
    cx, cz = b.vault(-3, -8, 3, -5, 5, BASE, TRIM, code=5)
    b.hang_lantern(5, 7, 5, length=2, soul=True)
    b.hang_lantern(-6, 7, -4, length=2, soul=True)
    b.chest(cx, 1, cz, "south")
    b.chest(-6, 1, 5, "east")
    b.sentinel(-4, 1, -1, "sapcaster")
    b.sentinel(5, 1, -1, "sapcaster")
    return b.finish()


# ====================================================================================== grand complexe
def _tower(b, tx, tz, top, kind):
    drum(b, tx, tz, 4, lambda a: top if kind != "broken" else
         max(5, int(top - 9 * max(0, math.cos(a + math.pi / 4)) - b.rng.randint(0, 3))), 4, base_h=4,
         windows=(0, 1, 2, 3), window_y=(8, 12))
    pilasters(b, tx, tz, 4, 4, (top - 6, top - 2) if kind != "broken" else (14, 9), phase=0)
    for y in (6, 14, 22):
        for x, z in b.ring_cells(tx, tz, 4, 1):
            if b.solid(x, y, z):
                b.put(x, y, z, BAND)
    if kind == "broken":
        b.rubble(tx + 3, tz + 1, 4, 60, DEBRIS, (DST, OST), (DSL, OSL), 4)
    else:
        cornice(b, tx, top + 1, tz, 4)
        if kind == "dome":
            dome(b, tx, top + 2, tz, 4, lambda dx, y, dz: False, glass_every=4)
            end_rod(b, tx, top + 7, tz)
        elif kind == "spire":
            for h in range(1, 11):
                b.disc(tx, top + 1 + h, tz, max(0, 3 - (h + 1) // 3), b.pick(COPPER) if h % 3 else BAND)
            b.column(tx, tz, top + 12, 3, state("end_rod", facing="up"))
        else:   # tour d'observation : terrasse et lunette
            b.disc(tx, top + 1, tz, 4, FLOOR)
            for x, z in b.ring_cells(tx, tz, 4, 1)[::2]:
                b.put(x, top + 2, z, state("polished_deepslate_wall"))
            b.column(tx, tz, top + 2, 3, state("polished_deepslate_wall"))
            telescope(b, tx, top + 5, tz, 0.7, 0.8, 8, wide=True)
    # porte tournée vers l'observatoire
    face = tz - 4 if tz > 0 else tz + 4
    b.air(tx - 1, 1, face - 1, tx + 1, 3, face + 1)
    b.put(tx - 1, 3, face, stairs(DST, "west", top=True))
    b.put(tx + 1, 3, face, stairs(DST, "east", top=True))


def etoiles_complex():
    """Le grand observatoire : parvis du Gardien sous une coupole éventrée et son planétaire, quatre tours inégales."""
    b = Build("etoiles_complex_1", "etoiles", "complex", 3300, "BEARD")
    b.clear_disc(0, 0, 27)
    b.disc(0, 0, 0, 27, FLOOR)
    # arène : carte du ciel
    b.disc(0, 0, 0, 12, [("minecraft:polished_blackstone", 4), ("minecraft:deepslate_tiles", 2)])
    b.ring(0, 0, 0, 12, "minecraft:purple_concrete")
    b.ring(0, 0, 0, 8, "minecraft:cyan_concrete")
    b.ring(0, 0, 0, 3, "minecraft:smooth_quartz")
    for k in range(8):
        a = 2 * math.pi * k / 8 + .2
        r = (10, 6, 11, 7, 10, 5, 9, 11)[k]
        a2 = 2 * math.pi * (k + 1) / 8 + .2
        r2 = (10, 6, 11, 7, 10, 5, 9, 11)[(k + 1) % 8]
        b.trace(round(r * math.cos(a)), round(r * math.sin(a)), round(r2 * math.cos(a2)), round(r2 * math.sin(a2)),
                "minecraft:calcite")
        b.put(round(r * math.cos(a)), 0, round(r * math.sin(a)), "minecraft:crying_obsidian")
    b.arena_core(0, 0)
    breach = math.radians(320)

    def from_breach(a):
        return abs((a - breach + math.pi) % (2 * math.pi) - math.pi)

    def wall(a):
        d = from_breach(a)
        return 14 if d > .65 else max(3, int(3 + d * 15) + b.rng.randint(-2, 1))

    drum(b, 0, 0, 20, wall, 12, base_h=4, windows=range(12), window_y=(6, 11))
    pilasters(b, 0, 0, 20, 12, (19, 19, 19, 19, 19, 19, 19, 19, 19, 17, 6, 11), phase=0)
    cornice(b, 0, 15, 0, 20, lambda a: from_breach(a) < .62)
    jag = {}

    def broken(dx, y, dz):
        jag.setdefault((dx, dz), b.rng.uniform(-3, 3))
        # la grande brèche du nord-est, et une seconde, plus petite, au sud-est
        if (dx - 12) ** 2 + (dz - 11) ** 2 + (y - 10) ** 2 < 62 + jag[(dx, dz)] * 6:
            return True
        return (dx - dz) * .75 + jag[(dx, dz)] + y * .6 > 11

    dome(b, 0, 16, 0, 20, broken, glass_every=12)
    b.disc(-1, 36, 1, 3, [(TRIM, 1)])
    end_rod(b, -1, 37, 1)
    # planétaire sous la clé de voûte
    b.chain(-1, 23, 1, 35)
    b.fill(-2, 20, 0, 0, 22, 2, "minecraft:shroomlight")
    for x, z in ((-2, 0), (0, 0), (-2, 2), (0, 2)):
        b.put(x, 20, z, TRIM)
        b.put(x, 22, z, TRIM)
    for i in range(1, 9):
        for x, z, axis in ((-2 - i, 1, "x"), (0 + i, 1, "x"), (-1, 0 - i, "z"), (-1, 2 + i, "z")):
            b.put(x, 21, z, state("chain", axis=axis, waterlogged=False))
    for x, z, m in ((-11, 1, "minecraft:cyan_concrete"), (9, 1, "minecraft:red_concrete"),
                    (-1, -9, "minecraft:purple_concrete"), (-1, 11, "minecraft:orange_concrete")):
        b.put(x, 21, z, m)
        for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            if dy:
                b.put(x + dx, 21 + dy, z + dz, m)
    for x, z in b.ring_cells(-1, 1, 10, 2)[::1]:
        if not (3 < x < 11 and -9 < z < -2):
            b.put(x, 21, z, BAND)
    # portique sud
    b.air(-3, 1, 17, 3, 7, 22)
    for x in (-8, -5, 5, 8):
        h = 11 if abs(x) == 5 else 8
        b.fill(x - 1 if x > 0 else x, 1, 23, x if x > 0 else x + 1, 1, 24, BASE)
        b.column(x, 23, 1, h, SHAFT, TRIM)
    for x in range(-5, 6):
        y = 13 + (5 - abs(x)) // 2
        if x != 2:
            b.put(x, 12, 23, b.pick(RIB))
            for yy in range(13, y):
                b.put(x, yy, 23, b.pick(SHAFT))
            b.put(x, y, 23, stairs(CST, "east" if x < 0 else "west") if x else TRIM)
    end_rod(b, 0, 16, 23)
    for x in (-3, 3):
        b.hang_lantern(x, 12, 23, length=2, soul=True)
    # tours inégales et leurs arcs-boutants
    towers = ((-18, -18, 30, "scope"), (18, -18, 24, "broken"), (-18, 18, 22, "dome"), (18, 18, 20, "spire"))
    for tx, tz, top, kind in towers:
        _tower(b, tx, tz, top, kind)
        if kind != "broken":
            sx, sz = (1 if tx < 0 else -1), (1 if tz < 0 else -1)
            b.line((tx + 3 * sx, 20, tz + 3 * sz), (tx + 5 * sx, 17, tz + 5 * sz), TRIM)
    # pans de coupole tombés et filon de Fusionite sous la brèche
    for px, pz in ((20, -11), (15, -17), (22, -4)):
        b.rubble(px, pz, 3, 45, COPPER, (CST,), (CSL,), 3)
        b.rubble(px, pz, 4, 20, DEBRIS, (DST, OST), (DSL, OSL), 2)
    for x, y, z in ((19, 4, -6), (20, 5, -3)):
        b.put(x, y - 1, z, b.pick(DEBRIS))
    veins = [(18, 1, -6), (19, 2, -7), (17, 1, -8), (19, 1, -5), (16, 1, -10), (18, 3, -8), (15, 0, -9), (17, 0, -5),
             (19, 4, -6), (13, 0, -10), (14, 1, -12), (16, 2, -11), (20, 1, -4), (12, 0, -14), (11, 1, -15),
             (20, 5, -3)]
    for x, y, z in veins:
        for yy in range(1, y):
            if not b.solid(x, yy, z):
                b.put(x, yy, z, b.pick(DEBRIS))
        ore(b, x, y, z)
    # galerie des archives le long du mur ouest
    for z in range(-9, 10, 3):
        b.put(-18, 1, z, "minecraft:bookshelf")
        b.put(-18, 2, z, "minecraft:bookshelf")
        b.put(-18, 3, z, slab("minecraft:dark_oak_slab"))
        if z % 2:
            b.put(-17, 1, z, state("lectern", facing="east", has_book=False, powered=False))
    for x, z in ((-13, -8), (13, 8), (-13, 8), (8, 13), (-8, 13), (-8, -13)):
        b.put(x, 1, z, state("polished_deepslate_wall"))
        b.lantern(x, 2, z, soul=True)
    # trésor nord derrière la porte à Sève
    cx, cz = b.vault(-4, -19, 4, -15, 6, BASE, TRIM)
    for x, z in ((-1, -9), (0, -9), (1, -9)):
        b.air(x, 1, z, x, 3, z)
    b.chest(cx - 1, 1, cz, "south")
    b.chest(cx + 1, 1, cz, "south")
    b.chest(-18, 1, 18, "east")
    b.chest(18, 1, 18, "west")
    for x, z in ((-15, 0), (15, 0), (0, 15)):
        b.sentinel(x, 1, z, "sapcaster")
    b.sentinel(0, 10, 8, "drone", 4)
    b.sentinel(0, 1, -7, "colossus")
    return b.finish()


def builds():
    return [etoiles_small_1(), etoiles_small_2(), etoiles_medium(), etoiles_complex()]
