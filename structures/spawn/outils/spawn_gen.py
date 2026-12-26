"""Générateur du spawn « Le Seuil des Éveillés » (Skyzer Adventure Beyond).

Produit un dictionnaire de blocs {(x, y, z): "id[props]"} et une liste de repères (emplacements des blocs du mod).
Repère : x vers l'est, z vers le sud, y vers le haut ; le sol du spawn est en y = 0, on marche en y = 1 ;
le centre de la place est (0, 0). Les fondations descendent jusqu'en y = -FOUND.
"""
import math
import random

FOUND = 6
R_WALL = 60          # face intérieure de l'enceinte (octogone)
WALL_T = 3           # épaisseur
WALL_H = 9           # hauteur du chemin de ronde
OCT = 1.414          # |x| + |z| <= R * OCT pour un octogone régulier

blocks = {}
markers = []
rng = random.Random(20261209)


# ----------------------------------------------------------------------------------------- primitives
def S(bid, **p):
    if ":" not in bid:
        bid = "minecraft:" + bid
    if not p:
        return bid
    return bid + "[" + ",".join(f"{k}={str(v).lower()}" for k, v in sorted(p.items())) + "]"


def put(x, y, z, st, only_air=False):
    if st is None:
        blocks.pop((x, y, z), None)
        return
    if only_air and (x, y, z) in blocks:
        return
    blocks[(x, y, z)] = st


def get(x, y, z):
    return blocks.get((x, y, z))


def box(x1, y1, z1, x2, y2, z2, st):
    for x in range(min(x1, x2), max(x1, x2) + 1):
        for y in range(min(y1, y2), max(y1, y2) + 1):
            for z in range(min(z1, z2), max(z1, z2) + 1):
                put(x, y, z, st)


def clear(x1, y1, z1, x2, y2, z2):
    box(x1, y1, z1, x2, y2, z2, None)


def in_oct(x, z, r):
    return abs(x) <= r and abs(z) <= r and abs(x) + abs(z) <= round(r * OCT)


def dist(x, z, cx=0, cz=0):
    return math.hypot(x - cx, z - cz)


def disk(cx, cz, y, r, st):
    ri = int(math.ceil(r))
    for x in range(cx - ri, cx + ri + 1):
        for z in range(cz - ri, cz + ri + 1):
            if dist(x, z, cx, cz) <= r + 0.35:
                put(x, y, z, st)


def ring(cx, cz, y, r1, r2, st):
    ri = int(math.ceil(r2))
    for x in range(cx - ri, cx + ri + 1):
        for z in range(cz - ri, cz + ri + 1):
            d = dist(x, z, cx, cz)
            if r1 - 0.35 <= d <= r2 + 0.35:
                put(x, y, z, st)


def sphere(cx, cy, cz, r, fn):
    ri = int(math.ceil(r))
    for x in range(-ri, ri + 1):
        for y in range(-ri, ri + 1):
            for z in range(-ri, ri + 1):
                if x * x + y * y + z * z <= (r + 0.3) ** 2:
                    st = fn(x, y, z)
                    if st:
                        put(cx + x, cy + y, cz + z, st)


FACE = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}
OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}


def stair(bid, facing, half="bottom"):
    return S(bid, facing=facing, half=half, shape="straight", waterlogged="false")


def slab(bid, t="bottom"):
    return S(bid, type=t, waterlogged="false")


def leaves(bid):
    return S(bid, distance=1, persistent="true", waterlogged="false")


def lantern(soul=False, hanging=False):
    return S("soul_lantern" if soul else "lantern", hanging=hanging, waterlogged="false")


def log(bid, axis="y"):
    return S(bid, axis=axis)


def light(kind, axis="y"):
    return S(f"{kind}_froglight", axis=axis)


def hip_roof(x1, z1, x2, z2, y, mat_stair, mat_full, cap=None):
    """Toit en croupe : couches qui rétrécissent, marches tournées vers l'extérieur."""
    lvl = 0
    while x1 + lvl <= x2 - lvl and z1 + lvl <= z2 - lvl:
        a, b, c, d = x1 + lvl, z1 + lvl, x2 - lvl, z2 - lvl
        yy = y + lvl
        if a == c or b == d:
            box(a, yy, b, c, yy, d, mat_full)
            lvl += 1
            break
        for x in range(a, c + 1):
            put(x, yy, b, stair(mat_stair, "south"))
            put(x, yy, d, stair(mat_stair, "north"))
        for z in range(b, d + 1):
            put(a, yy, z, stair(mat_stair, "east"))
            put(c, yy, z, stair(mat_stair, "west"))
        for (cx, cz) in ((a, b), (a, d), (c, b), (c, d)):
            put(cx, yy, cz, mat_full)
        lvl += 1
    if cap:
        put((x1 + x2) // 2, y + lvl, (z1 + z2) // 2, cap)


def lamp_post(x, z, y=1, h=3, soul=False, wall="polished_blackstone_wall"):
    for i in range(h):
        put(x, y + i, z, S(wall, up="true", north="none", east="none", south="none", west="none",
                         waterlogged="false"))
    put(x, y + h, z, lantern(soul))


def marker(kind, x, y, z, note="", facing=None):
    """facing : côté regardé par le bloc ; absent, le mod le tourne vers la place centrale."""
    m = {"bloc": kind, "x": x, "y": y, "z": z, "note": note}
    if facing:
        m["facing"] = facing
    markers.append(m)


def wall_lantern(x, y, z, out):
    """Lanterne accrochée à un mur : une potence de clôture côté extérieur (out), la lanterne dessous."""
    put(x, y + 1, z, S("dark_oak_fence", waterlogged="false", **{f: "true" if f == OPP[out] else "false" for f in FACE}))
    put(x, y, z, lantern(hanging=True))


def pane(bid, along_x):
    return S(bid, north=not along_x, south=not along_x, east=along_x, west=along_x, waterlogged="false")


# ----------------------------------------------------------------------------------------- terrain de base
def base():
    R = R_WALL + WALL_T + 6
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            if not in_oct(x, z, R_WALL + WALL_T - 1):
                continue
            for y in range(-FOUND, -1):
                put(x, y, z, S("stone"))
            put(x, -1, z, S("dirt"))
            put(x, 0, z, S("grass_block", snowy="false"))


def paved(x, z):
    """Motif de pavage : losanges de tuiles sombres, liseré clair."""
    m = (x + z) % 6
    n = (x - z) % 6
    if m == 0 or n == 0:
        return S("polished_deepslate")
    if (x * 7 + z * 13) % 11 == 0:
        return S("cracked_deepslate_tiles")
    return S("deepslate_tiles")


def stone_mix(x, y, z):
    h = (x * 73856093 ^ y * 19349663 ^ z * 83492791) % 23
    if h < 2:
        return S("cracked_stone_bricks")
    if h < 5:
        return S("mossy_stone_bricks")
    if h < 7:
        return S("andesite")
    return S("stone_bricks")


# ----------------------------------------------------------------------------------------- enceinte
def wall():
    Rin, Rout = R_WALL, R_WALL + WALL_T - 1
    gates = {"north": 5, "south": 7, "east": 5, "west": 5}   # demi-largeur des portes
    R = Rout + 1
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            if in_oct(x, z, Rout) and not in_oct(x, z, Rin - 1):
                # porte ?
                gate = None
                if z < -Rin + 4 and abs(x) <= gates["north"]:
                    gate = "north"
                elif z > Rin - 4 and abs(x) <= gates["south"]:
                    gate = "south"
                elif x > Rin - 4 and abs(z) <= gates["east"]:
                    gate = "east"
                elif x < -Rin + 4 and abs(z) <= gates["west"]:
                    gate = "west"
                for y in range(-FOUND, 1):
                    put(x, y, z, S("deepslate_bricks") if y > -FOUND + 1 else S("polished_blackstone_bricks"))
                outer = not in_oct(x, z, Rout - 1)
                for y in range(1, WALL_H + 1):
                    if gate:
                        hw = gates[gate]
                        lat = abs(x) if gate in ("north", "south") else abs(z)
                        top = 7 if gate != "south" else 10
                        # arc : plus haut au centre
                        arch = top - max(0, lat - (hw - 3)) * 1
                        if y <= arch:
                            continue
                    if y == WALL_H - 3:
                        st = S("waxed_cut_copper")
                    elif y == 1:
                        st = S("polished_blackstone_bricks")
                    else:
                        st = stone_mix(x, y, z)
                    put(x, y, z, st)
                # chemin de ronde + créneaux
                if outer and not gate:
                    if (x + z) % 2 == 0:
                        put(x, WALL_H + 1, z, S("deepslate_brick_wall", up="true", north="none", east="none",
                                                 south="none", west="none", waterlogged="false"))
                elif not gate:
                    put(x, WALL_H, z, S("polished_deepslate"))
    # lumières régulières sur la face intérieure
    for a in range(0, 360, 6):
        t = math.radians(a)
        x, z = round((Rin - 1) * math.cos(t)), round((Rin - 1) * math.sin(t))
        for xx, zz in ((x, z),):
            if in_oct(xx, zz, Rin - 1) and not in_oct(xx, zz, Rin - 2):
                pass
    # tours aux 8 sommets de l'octogone
    v = R_WALL + 1
    d = round(v * (OCT - 1))
    for (tx, tz) in ((d, -v), (v, -d), (v, d), (d, v), (-d, v), (-v, d), (-v, -d), (-d, -v)):
        tower(tx, tz)
    gatehouse_south()
    gate_trim()


def tower(cx, cz, r=4.5, h=17):
    for y in range(-FOUND, h + 1):
        for x in range(cx - 5, cx + 6):
            for z in range(cz - 5, cz + 6):
                dd = dist(x, z, cx, cz)
                if dd <= r + 0.3:
                    if dd >= r - 0.9 or y <= 0 or y == WALL_H or y == h:
                        if y == WALL_H - 3:
                            st = S("waxed_cut_copper")
                        elif y in (WALL_H + 3, WALL_H + 4) and dd >= r - 0.9 and (x + z) % 3 == 0:
                            st = S("purple_stained_glass")
                        else:
                            st = S("polished_blackstone_bricks") if y % 6 == 0 or y <= 1 else stone_mix(x, y, z)
                        put(x, y, z, st)
                    else:
                        put(x, y, z, None)
    # toit conique en tuiles + couronne
    for i in range(0, 7):
        rr = r + 1 - i * 0.85
        if rr <= 0.4:
            break
        ring(cx, cz, h + 1 + i, max(0, rr - 1.1), rr, S("deepslate_tiles"))
    yt = h + 8
    box(cx, h + 1, cz, cx, yt - 1, cz, S("deepslate_tiles"))
    put(cx, yt, cz, light("pearlescent"))
    put(cx, yt + 1, cz, S("end_rod", facing="up"))
    put(cx, yt + 2, cz, S("end_rod", facing="up"))


def gatehouse_south():
    # tours rondes de part et d'autre de la grande porte
    zg = R_WALL + 1
    for sx in (-10, 10):
        tower(sx, zg, r=3.6, h=15)
    # arc entre les deux tours, au-dessus du passage
    for x in range(-7, 8):
        spring = 10 - max(0, abs(x) - 4)
        for z in range(R_WALL, R_WALL + WALL_T):
            for y in range(spring + 1, 14):
                st = (S("polished_blackstone_bricks") if y in (spring + 1, 13) else S("waxed_cut_copper") if y == 12
                      else stone_mix(x, y, z))
                put(x, y, z, st)
            if x % 2 == 0 and z != R_WALL + 1:
                put(x, 14, z, S("deepslate_brick_wall", up="true", north="none", east="none", south="none", west="none",
                                waterlogged="false"))


def gate_trim():
    # linteaux dorés et lumières aux portes
    for gx, gz, axis in ((0, -R_WALL - 1, "x"), (R_WALL + 1, 0, "z"), (-R_WALL - 1, 0, "z")):
        for k in (-5, 5):
            for e in (-1, 1):      # sur les deux faces du mur, pas dans son épaisseur
                x, z = (gx + k, gz + e) if axis == "x" else (gx + e, gz + k)
                put(x, 8, z, light("ochre"))
    for z in (R_WALL, R_WALL + WALL_T - 1):
        put(0, 11, z, light("pearlescent"))
        for k in (-7, 7):
            put(k, 9, z, light("ochre"))


# ----------------------------------------------------------------------------------------- voirie
def roads():
    lim = R_WALL - 1
    for x in range(-lim, lim + 1):
        for z in range(-lim, lim + 1):
            if not in_oct(x, z, lim):
                continue
            d = dist(x, z)
            avenue = (abs(x) <= 3 or abs(z) <= 3) and d >= 16
            ring_road = 21 <= d <= 25
            if avenue or ring_road:
                put(x, 0, z, paved(x, z))
                if avenue and (abs(x) == 0 or abs(z) == 0) and d > 26:
                    put(x, 0, z, S("polished_deepslate"))
            elif d < 21:
                pass
    # liseré clair des avenues
    for k in range(17, lim + 1):
        for s in (-1, 1):
            for (x, z) in ((4 * s, k), (4 * s, -k), (k, 4 * s), (-k, 4 * s)):
                if in_oct(x, z, lim) and dist(x, z) > 25:
                    put(x, 0, z, S("calcite"))
    # réverbères le long des avenues
    for k in range(28, lim - 3, 7):
        for (x, z) in ((5, k), (-5, k), (5, -k), (-5, -k), (k, 5), (k, -5), (-k, 5), (-k, -5)):
            lamp_post(x, z)


# ----------------------------------------------------------------------------------------- place centrale
def plaza():
    R = 17
    for x in range(-R - 1, R + 2):
        for z in range(-R - 1, R + 2):
            d = dist(x, z)
            if d <= R + 0.4:
                # mosaïque hexagonale approximée : cellules en quinconce
                q = (2 * x + (z % 2)) // 3
                cell = (q + z // 2) % 3
                st = (S("polished_blackstone"), S("deepslate_tiles"), S("polished_deepslate"))[cell]
                if abs(d - 15.5) < 0.6:
                    st = S("waxed_cut_copper")
                if abs(d - 11) < 0.5:
                    st = S("calcite")
                put(x, 0, z, st)
    # lumières encastrées sur l'anneau de cuivre
    for a in range(0, 360, 15):
        t = math.radians(a)
        put(round(15.5 * math.cos(t)), 0, round(15.5 * math.sin(t)), light("ochre"))
    # bassin circulaire (douves de la place) avec ponts sur les avenues
    for x in range(-21, 22):
        for z in range(-21, 22):
            d = dist(x, z)
            if 18 <= d <= 19.8 and not (abs(x) <= 3 or abs(z) <= 3):
                put(x, -1, z, S("dark_prismarine"))
                put(x, 0, z, S("water", level=0))
            elif (17.3 <= d < 18 or 19.8 < d <= 20.6) and not (abs(x) <= 3 or abs(z) <= 3):
                put(x, 0, z, S("polished_deepslate"))
                put(x, 1, z, slab("polished_deepslate_slab"))
    for (x, z) in ((3, 19), (-3, 19), (3, -19), (-3, -19), (19, 3), (19, -3), (-19, 3), (-19, -3)):
        lamp_post(x, z, h=2, soul=True)
    pylon()
    obelisk(45, "seve")
    obelisk(135, "engrenage")
    obelisk(-45, "etoiles")
    fountain(-135)
    # point d'apparition
    put(0, 1, 10, S("light_weighted_pressure_plate", power=0))
    marker("point_apparition", 0, 1, 10, "Point de réapparition du monde, face au nord (au Pylône)")


def pylon():
    marker("skyzer_beyond:pylone", 0, 3, 0, "Pylône actif : cœur du bloc multiple, la flèche y = 3..43 est son décor")
    # estrade en deux marches
    disk(0, 0, 1, 7, slab("polished_deepslate_slab"))
    disk(0, 0, 1, 6, S("polished_deepslate"))
    disk(0, 0, 2, 5, slab("deepslate_tile_slab"))
    disk(0, 0, 2, 4.2, S("deepslate_tiles"))
    ring(0, 0, 2, 4.2, 4.2, S("waxed_cut_copper"))
    top = 34
    for y in range(3, top + 1):
        for x in range(-1, 2):
            for z in range(-1, 2):
                if y % 7 == 0:
                    st = S("chiseled_deepslate")
                elif x == 0 or z == 0:
                    st = S("deepslate_bricks") if (x, z) != (0, 0) else S("deepslate_bricks")
                else:
                    st = S("polished_blackstone_bricks")
                put(x, y, z, st)
        # veine de Fusion lumineuse au milieu de chaque face
        for (x, z, ax) in ((0, -2, "z"), (0, 2, "z"), (2, 0, "x"), (-2, 0, "x")):
            if 4 <= y <= top - 2:
                put(x, y, z, S("warped_planks") if y % 7 else light("pearlescent"))
    # contreforts
    for (fx, fz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for i in range(1, 5):
            hgt = 14 - i * 3
            for y in range(3, 3 + hgt):
                x, z = fx * (2 + i), fz * (2 + i)
                for s in (-1, 1):
                    xx, zz = (x, z + s) if fx else (x + s, z)
                    put(xx, y, zz, S("deepslate_bricks"))
            x, z = fx * (2 + i), fz * (2 + i)
            for s in (-1, 1):
                xx, zz = (x, z + s) if fx else (x + s, z)
                put(xx, 3 + hgt, zz, stair("deepslate_brick_stairs", "north" if fz > 0 else "south" if fz < 0 else
                                         ("west" if fx > 0 else "east")))
    # anneau flottant de cuivre (Engrenage) et anneau d'améthyste (Étoiles)
    ring(0, 0, 17, 6.6, 7.2, S("waxed_cut_copper"))
    for a in range(0, 360, 30):
        t = math.radians(a)
        put(round(6.9 * math.cos(t)), 18, round(6.9 * math.sin(t)), S("end_rod", facing="up"))
    ring(0, 0, 25, 4.6, 5.2, S("amethyst_block"))
    for a in range(0, 360, 45):
        t = math.radians(a)
        put(round(4.9 * math.cos(t)), 24, round(4.9 * math.sin(t)), S("end_rod", facing="down"))
    # berceau puis planète annelée
    for (x, z) in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
        for y in range(top + 1, top + 4):
            put(x * 2, y, z * 2, S("end_rod", facing="up"))
    cy = top + 9

    def planet(x, y, z):
        band = (y + 2 * x // 5) % 4
        if abs(y) == 2 and band in (0, 1):
            return S("amethyst_block")
        return S("crying_obsidian") if (x * 3 + z + y) % 5 else S("purple_concrete")
    sphere(0, cy, 0, 4.6, planet)
    # anneau incliné
    tilt = math.radians(22)
    for a in range(0, 3600, 7):
        t = math.radians(a / 10)
        for rr in (7.5, 8.3, 9.0):
            x = rr * math.cos(t)
            z = rr * math.sin(t)
            y = z * math.sin(tilt)
            z2 = z * math.cos(tilt)
            px, py, pz = round(x), cy + round(y), round(z2)
            if (px, py, pz) not in blocks:
                put(px, py, pz, S("cyan_stained_glass") if rr != 8.3 else S("light_blue_stained_glass"))
    for a in range(0, 360, 40):
        t = math.radians(a)
        z = 8.3 * math.sin(t)
        put(round(8.3 * math.cos(t)), cy + round(z * math.sin(tilt)), round(z * math.cos(tilt)),
            light("pearlescent"))


ORDRES = {
    "seve": dict(base="mossy_stone_bricks", body="moss_block", trim="mossy_stone_brick_wall",
                 light="verdant", accent="emerald_block", flower="botania:lime_mystical_flower"),
    "engrenage": dict(base="waxed_cut_copper", body="waxed_copper_block", trim="polished_blackstone_wall",
                      light="ochre", accent="create:brass_casing", flower="botania:orange_mystical_flower"),
    "etoiles": dict(base="purpur_block", body="purpur_pillar", trim="end_stone_brick_wall",
                    light="pearlescent", accent="amethyst_block", flower="botania:purple_mystical_flower"),
}


def obelisk(angle, ordre, r=12):
    o = ORDRES[ordre]
    t = math.radians(angle)
    cx, cz = round(r * math.cos(t)), round(r * math.sin(t))
    for x in range(cx - 2, cx + 3):
        for z in range(cz - 2, cz + 3):
            put(x, 1, z, S(o["base"]))
    for y in range(2, 13):
        w = 1 if y < 9 else 0
        for x in range(cx - w, cx + w + 1):
            for z in range(cz - w, cz + w + 1):
                if o["body"] == "purpur_pillar":
                    put(x, y, z, S("purpur_pillar", axis="y"))
                else:
                    put(x, y, z, S(o["body"]) if (x, z) != (cx, cz) or y % 4 else S(o["accent"]))
        if y == 5:
            for (dx, dz) in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
                put(cx + dx, y, cz + dz, S(o["accent"]))
    put(cx, 13, cz, light(o["light"]))
    put(cx, 14, cz, S("end_rod", facing="up"))
    for (dx, dz) in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        put(cx + dx, 2, cz + dz, S(o["flower"]))
    for (dx, dz) in ((2, 2), (2, -2), (-2, 2), (-2, -2)):
        put(cx + dx, 2, cz + dz, light(o["light"]))
    marker("skyzer_beyond:plaque_ordre", cx, 3, cz + 2 if cz < 0 else cz - 2, f"Plaque de l'Ordre ({ordre}) : nom et réputation",
           "south" if cz < 0 else "north")


def fountain(angle, r=12):
    t = math.radians(angle)
    cx, cz = round(r * math.cos(t)), round(r * math.sin(t))
    disk(cx, cz, 1, 3.4, S("polished_deepslate"))
    disk(cx, cz, 1, 2.4, S("water", level=0))
    for x in range(cx - 1, cx + 2):
        for z in range(cz - 1, cz + 2):
            put(x, 0, z, S("dark_prismarine"))
    put(cx, 1, cz, S("polished_deepslate"))
    put(cx, 2, cz, S("polished_deepslate"))
    put(cx, 3, cz, light("pearlescent"))
    put(cx, 4, cz, S("water", level=0))


# ----------------------------------------------------------------------------------------- bâtiments
def hall(x1, z1, x2, z2, h, wall_mat="timber", glass="purple_stained_glass", door_side="south",
         roof_stair="deepslate_tile_stairs", roof_full="deepslate_tiles", floor="polished_deepslate",
         cap=None, open_front=False):
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            put(x, 0, z, S(floor))
            edge = x in (x1, x2) or z in (z1, z2)
            corner = x in (x1, x2) and z in (z1, z2)
            for y in range(1, h + 1):
                if not edge:
                    put(x, y, z, None)
                    continue
                along = (x - x1) if z in (z1, z2) else (z - z1)
                if wall_mat == "timber":
                    mid = h // 2 + 1
                    if corner or (along % 4 == 0 and y > 1):
                        st = S("stripped_dark_oak_log", axis="y")
                    elif y <= 1:
                        st = stone_mix(x, y, z)
                    elif y in (mid, h):
                        st = S("stripped_dark_oak_log", axis="x" if z in (z1, z2) else "z")
                    elif along % 4 == 2 and y in (2, 3, mid + 1, mid + 2) and y < h:
                        st = S(glass)
                    else:
                        st = S("calcite")
                    put(x, y, z, st)
                elif corner:
                    put(x, y, z, S("polished_blackstone_bricks"))
                elif y == h:
                    put(x, y, z, S("waxed_cut_copper"))
                elif 2 <= y <= h - 2 and along % 3 == 0:
                    put(x, y, z, S(glass))
                else:
                    put(x, y, z, S(wall_mat))
    # porte
    mx, mz = (x1 + x2) // 2, (z1 + z2) // 2
    w = 2 if not open_front else ((x2 - x1) // 2 - 1 if door_side in ("north", "south") else (z2 - z1) // 2 - 1)
    for y in range(1, 4 if not open_front else h - 1):
        for k in range(-w, w + 1):
            if door_side == "south":
                put(mx + k, y, z2, None)
            elif door_side == "north":
                put(mx + k, y, z1, None)
            elif door_side == "east":
                put(x2, y, mz + k, None)
            else:
                put(x1, y, mz + k, None)
    if wall_mat == "timber" and not open_front:
        fx = door_side in ("north", "south")
        ez = {"south": z2, "north": z1, "east": x2, "west": x1}[door_side]
        for k in range(-w - 1, w + 2):
            for y in range(1, 5):
                if abs(k) == w + 1 or y == 4:
                    px, pz = (mx + k, ez) if fx else (ez, mz + k)
                    put(px, y, pz, S("stripped_dark_oak_log", axis="y" if abs(k) == w + 1 else "x" if fx else "z"))
    hip_roof(x1 - 1, z1 - 1, x2 + 1, z2 + 1, h + 1, roof_stair, S(roof_full), cap)
    # poutres d'un mur à l'autre, et leurs lanternes
    for x in range(x1 + 2, x2 - 1, 4):
        box(x, h + 1, z1, x, h + 1, z2, S("stripped_dark_oak_log", axis="z"))
        for z in range(z1 + 2, z2 - 1, 4):
            put(x, h, z, lantern(hanging=True))
    return mx, mz


def comptoir_pavilion():
    # pavillon à coupole sur l'avenue nord
    x1, z1, x2, z2 = -10, -48, 10, -32
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            put(x, 0, z, paved(x, z))
    # colonnade
    for x in range(x1, x2 + 1, 4):
        for z in (z1, z2):
            for y in range(1, 9):
                put(x, y, z, S("polished_blackstone_bricks") if y not in (1, 8) else S("chiseled_polished_blackstone"))
    for z in range(z1, z2 + 1, 4):
        for x in (x1, x2):
            for y in range(1, 9):
                put(x, y, z, S("polished_blackstone_bricks") if y not in (1, 8) else S("chiseled_polished_blackstone"))
    # entablement
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if x in (x1, x2) or z in (z1, z2):
                put(x, 9, z, S("waxed_cut_copper"))
                put(x, 10, z, S("deepslate_tiles"))
    # coupole en cuivre oxydé (turquoise)
    cx, cz = 0, (z1 + z2) // 2
    rayon = [math.sqrt(max(0, 9.5 ** 2 - (y * 1.15) ** 2)) for y in range(0, 9)]
    for y, r in enumerate(rayon):
        haut = rayon[y + 1] if y < 8 else 0      # chaque anneau passe sous le suivant : pas de jour dans la coupole
        ring(cx, cz, 11 + y, max(0, min(r - 1.2, haut)), r, S("waxed_oxidized_cut_copper"))
    disk(cx, cz, 20, 1.2, S("waxed_oxidized_cut_copper"))
    put(cx, 21, cz, light("ochre"))
    for y in range(10, 20):
        put(cx, y, cz, S("chain", axis="y", waterlogged="false"))
    put(cx, 22, cz, S("lightning_rod", facing="up", powered="false", waterlogged="false"))
    # Comptoir au centre, sur une estrade
    disk(cx, cz, 1, 3, S("polished_deepslate"))
    put(cx, 2, cz, S("lodestone"))
    marker("skyzer_beyond:comptoir", cx, 2, cz, "Comptoir skyzéen (admin shop), incassable")
    put(cx, 9, cz, lantern(hanging=True))
    for (bx, bz) in ((x1 + 2, cz - 3), (x1 + 2, cz + 3), (x2 - 2, cz - 3), (x2 - 2, cz + 3)):
        put(bx, 1, bz, S("lodestone"))
        marker("skyzer_beyond:borne", bx, 1, bz, "Borne du Réseau (ATM)")
    # lumières de chapiteau, contre les colonnes d'angle
    for x in (x1 + 1, x2 - 1):
        for z in (z1, z2):
            put(x, 8, z, light("ochre"))


def tavern():
    """Taverne des Éveillés (quart nord-ouest) : salle commune, comptoir de l'aubergiste, mezzanine, terrasse."""
    x1, z1, x2, z2 = -42, -40, -24, -26
    h = 10
    # parvis pavé et terrasse côté place (est)
    for x in range(x1 - 2, x2 + 8):
        for z in range(z1 - 2, z2 + 3):
            if in_oct(x, z, R_WALL - 3) and dist(x, z) > 26:
                put(x, 0, z, S("polished_andesite") if (x * 3 + z) % 5 else S("stone_bricks"))
    hall(x1, z1, x2, z2, h, glass="orange_stained_glass", door_side="east", roof_stair="dark_oak_stairs",
         roof_full="dark_oak_planks", floor="spruce_planks", cap=lantern())
    # enseigne et lanternes de façade
    for z in (z1 + 3, z2 - 3):
        wall_lantern(x2 + 1, 4, z, "east")
    marker("skyzer_beyond:enseigne_taverne", x2 + 1, 6, (z1 + z2) // 2, "Enseigne de la Taverne des Éveillés", "east")
    # comptoir de l'aubergiste (fond ouest)
    bx = x1 + 3
    for z in range(z1 + 3, z2 - 2):
        put(bx, 1, z, S("dark_oak_planks"))
        put(bx, 2, z, slab("dark_oak_slab", "bottom"))
    for z in range(z1 + 2, z2 - 1, 2):
        put(x1 + 1, 1, z, S("barrel", facing="east", open="false"))
        put(x1 + 1, 2, z, S("barrel", facing="east", open="false"))
    put(x1 + 2, 1, (z1 + z2) // 2, S("lodestone"))
    marker("skyzer_beyond:aubergiste", x1 + 2, 1, (z1 + z2) // 2,
           "Aubergiste (PNJ) : nourriture et boissons à effets contre Éclats")
    put(x1 + 2, 1, z1 + 2, S("smoker", facing="east", lit="true"))
    put(x1 + 2, 1, z2 - 2, S("brewing_stand", has_bottle_0="true", has_bottle_1="false", has_bottle_2="true"))
    # tables et chaises de la salle
    for tx in range(x1 + 7, x2 - 1, 5):
        for tz in (z1 + 4, z2 - 4):
            put(tx, 1, tz, S("dark_oak_fence", north="false", south="false", east="false", west="false",
                             waterlogged="false"))
            put(tx, 2, tz, S("dark_oak_pressure_plate", powered="false"))
            put(tx - 1, 1, tz, stair("spruce_stairs", "west"))
            put(tx + 1, 1, tz, stair("spruce_stairs", "east"))
    # cheminée (mur nord)
    cx = (x1 + x2) // 2
    put(cx, 1, z1 + 1, S("campfire", facing="south", lit="true", signal_fire="false", waterlogged="false"))
    for y in range(1, h + 6):
        for dx in (-1, 1):
            put(cx + dx, y, z1, S("bricks"))
        if y > 1:
            put(cx, y, z1, S("bricks"))
    # mezzanine (étage partiel, côté ouest) avec garde-corps
    my = 5
    for x in range(x1 + 1, x1 + 7):
        for z in range(z1 + 1, z2):
            put(x, my, z, S("spruce_planks"))
    for z in range(z1 + 1, z2 - 1):      # la dernière case reste ouverte : l'escalier y arrive
        put(x1 + 6, my + 1, z, S("spruce_fence", north=z > z1 + 1, south=z < z2 - 2, east="false", west="false",
                                 waterlogged="false"))
    for i in range(my):
        put(x1 + 6 + my - i, 1 + i, z2 - 1, stair("spruce_stairs", "west"))
    # tableau des rumeurs (mur sud, intérieur)
    put(x2 - 2, 2, z2 - 1, S("lodestone"))
    marker("skyzer_beyond:tableau_rumeurs", x2 - 2, 2, z2 - 1,
           "Tableau des rumeurs : indices sur ruines, Gardiens et événements proches", "north")
    put(cx + 3, 1, z2 - 1, S("jukebox", has_record="false"))
    marker("musique_taverne", cx + 3, 1, z2 - 1, "Musique d'ambiance de la taverne")
    # lustres
    for x in range(x1 + 6, x2 - 1, 4):
        for y in (h - 1, h):
            put(x, y, (z1 + z2) // 2, S("chain", axis="y", waterlogged="false"))
        put(x, h - 2, (z1 + z2) // 2, lantern(hanging=True))
    # terrasse : tables sous auvents
    for tz in (z1 + 1, (z1 + z2) // 2, z2 - 1):
        tx = x2 + 4
        if not in_oct(tx + 2, tz, R_WALL - 3):
            continue
        put(tx, 1, tz, S("dark_oak_fence", north="false", south="false", east="false", west="false",
                         waterlogged="false"))
        put(tx, 2, tz, S("dark_oak_pressure_plate", powered="false"))
        put(tx, 1, tz - 1, stair("spruce_stairs", "south"))
        put(tx, 1, tz + 1, stair("spruce_stairs", "north"))
        for dz in (-1, 0, 1):
            put(tx, 4, tz + dz, S("blocksyouneed_luna:awning_orange", facing="east"))
        put(tx - 1, 4, tz, S("dark_oak_planks"))
        for y in range(1, 4):
            put(tx - 1, y, tz, S("dark_oak_fence", north="false", south="false", east="false",
                                     west="false", waterlogged="false"))


def square_nw():
    """Placette du quart nord-ouest : fontaine, arbres, bancs. Les Étals sont aux bases des joueurs, jamais ici."""
    cx, cz = -34, -34
    for x in range(cx - 8, cx + 9):
        for z in range(cz - 8, cz + 9):
            d = dist(x, z, cx, cz)
            if d <= 8.4:
                put(x, 0, z, S("polished_andesite") if (x + z) % 3 else S("stone_bricks"))
            if 6.5 <= d <= 7.4:
                put(x, 0, z, S("waxed_cut_copper"))
    fountain(-135, r=48)
    for (dx, dz) in ((6, 0), (-6, 0), (0, 6), (0, -6)):
        tree(cx + dx * 2 // 1 + (2 if dx > 0 else -2 if dx < 0 else 0), cz + dz + (2 if dz > 0 else -2 if dz < 0 else 0))
    for (dx, dz, f) in ((5, 3, "west"), (5, -3, "west"), (-5, 3, "east"), (-5, -3, "east"),
                        (3, 5, "north"), (-3, 5, "north"), (3, -5, "south"), (-3, -5, "south")):
        put(cx + dx, 1, cz + dz, stair("spruce_stairs", OPP[f]))
    for (dx, dz) in ((5, 5), (5, -5), (-5, 5), (-5, -5)):
        lamp_post(cx + dx, cz + dz)


def market():
    # Marché des Éveillés (quart nord-ouest) : allées d'étals
    colors = ["purple", "cyan", "orange", "magenta", "light_blue", "yellow"]
    i = 0
    for sx in range(-50, -12, 8):
        for sz in range(-50, -12, 8):
            if dist(sx + 2, sz + 2) < 28 or not in_oct(sx - 2, sz - 2, R_WALL - 3):
                continue
            stall(sx, sz, colors[i % len(colors)])
            i += 1
    # sol du marché
    for x in range(-56, -6):
        for z in range(-56, -6):
            if in_oct(x, z, R_WALL - 2) and dist(x, z) > 26 and get(x, 0, z) == S("grass_block", snowy="false"):
                put(x, 0, z, S("polished_andesite") if (x + z) % 4 else S("andesite"))


def stall(x, z, color):
    # étal 5x5 : comptoir, poteaux, auvent rayé
    for (px, pz) in ((x, z), (x + 4, z), (x, z + 4), (x + 4, z + 4)):
        for y in range(1, 4):
            put(px, y, pz, S("stripped_dark_oak_log", axis="y"))
    for k in range(5):
        put(x + k, 4, z, S(f"blocksyouneed_luna:awning_{color}", facing="north"))
        put(x + k, 4, z + 4, S(f"blocksyouneed_luna:awning_{color}", facing="south"))
    for xx in range(x, x + 5):
        for zz in range(z + 1, z + 4):
            put(xx, 4, zz, S(f"{color}_wool"))
    for k in range(1, 4):
        put(x + k, 1, z + 3, S("barrel", facing="up", open="false") if k == 2 else slab("dark_oak_slab", "top"))
    marker("skyzer_beyond:etal", x + 2, 1, z + 3, "Étal (distributeur de vente joueur), emplacement à louer")
    put(x + 2, 3, z + 2, lantern(hanging=True))


def ordres_hall():
    # Hall des Ordres (quart nord-est)
    mx, mz = hall(20, -44, 36, -30, 8, glass="cyan_stained_glass", door_side="west", cap=light("pearlescent"))
    for i, (z, col) in enumerate(((-41, "verdant"), (-37, "ochre"), (-33, "pearlescent"))):
        put(34, 1, z, S("lectern", facing="west", has_book="false", powered="false"))
        put(35, 3, z, light(col))
    marker("skyzer_beyond:tableau_contrats", 28, 2, -43, "Tableau des Contrats (intérieur du Hall)", "south")
    marker("skyzer_beyond:tableau_contrats", 32, 2, -29, "Tableau des Contrats (extérieur, sur la place)", "south")
    put(32, 2, -29, S("lodestone"))
    put(28, 2, -43, S("lodestone"))
    # Panthéon : mur d'honneur (classements) face à la place
    for x in range(14, 27):
        for y in range(1, 8):
            put(x, y, -28, S("polished_blackstone_bricks") if y in (1, 7) or x in (14, 26) else S("blackstone"))
    for x in range(15, 26, 2):
        put(x, 5, -27, light("ochre"))
    marker("skyzer_beyond:pantheon", 20, 4, -27, "Panthéon : panneaux de classement (baltop, Contrats, Gardiens)", "south")
    for x in range(14, 27):
        put(x, 8, -28, stair("deepslate_tile_stairs", "north"))


def gardens():
    # Jardins de la Sève (quart sud-est)
    for x in range(8, 58):
        for z in range(8, 58):
            if not in_oct(x, z, R_WALL - 2) or dist(x, z) < 27:
                continue
            if get(x, 0, z) == S("grass_block", snowy="false"):
                r = rng.random()
                if r < 0.10:
                    put(x, 1, z, S("grass"))
                elif r < 0.14:
                    put(x, 1, z, S(rng.choice(["botania:lime_mystical_flower", "botania:cyan_mystical_flower",
                                               "botania:purple_mystical_flower", "botania:orange_mystical_flower",
                                               "allium", "azure_bluet", "cornflower"])))
    # allée sinueuse
    for t in range(0, 200):
        u = t / 200
        x = round(30 + 18 * math.sin(u * 3.2))
        z = round(28 + u * 24)
        for dx in (-1, 0, 1):
            if in_oct(x + dx, z, R_WALL - 3):
                put(x + dx, 0, z, S("dirt_path"))
                put(x + dx, 1, z, None)
    # étang avec nénuphars
    for x in range(36, 50):
        for z in range(14, 26):
            if ((x - 43) / 7) ** 2 + ((z - 20) / 5) ** 2 <= 1:
                put(x, -1, z, S("clay"))
                put(x, 0, z, S("water", level=0))
                put(x, 1, z, S("lily_pad") if rng.random() < 0.12 else None)
    # arbres de Sève
    for (x, z) in ((20, 36), (26, 46), (44, 34), (50, 44), (16, 52), (38, 52), (54, 22), (32, 12)):
        if in_oct(x, z, R_WALL - 5):
            tree(x, z)
    # sanctuaire restauré + autel des récompenses
    for x in range(24, 33):
        for z in range(24, 33):
            put(x, 0, z, S("botania:livingrock_bricks"))
    for (px, pz) in ((24, 24), (32, 24), (24, 32), (32, 32), (28, 24), (24, 28), (32, 28), (28, 32)):
        for y in range(1, 6):
            put(px, y, pz, S("botania:livingrock_bricks") if y < 5 else S("botania:chiseled_livingrock_bricks"))
    ring(28, 28, 6, 3.6, 4.3, S("botania:livingrock_bricks_slab", type="bottom", waterlogged="false"))
    put(28, 1, 28, S("botania:polished_livingrock"))
    put(28, 2, 28, S("lodestone"))
    marker("skyzer_beyond:autel_recompenses", 28, 2, 28, "Autel des récompenses de connexion")
    for (dx, dz) in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        put(28 + dx, 1, 28 + dz, light("verdant"))


def tree(x, z):
    h = rng.randint(6, 8)
    for y in range(1, h + 1):
        put(x, y, z, log("oak_log"))
    for dx in range(-3, 4):
        for dy in range(-2, 3):
            for dz in range(-3, 4):
                if dx * dx + (dy * 1.4) ** 2 + dz * dz <= 10 and (dx, dz) != (0, 0) or (dx, dz) == (0, 0) and dy > 0:
                    if rng.random() < 0.92:
                        put(x + dx, h + dy, z + dz,
                            leaves("flowering_azalea_leaves" if rng.random() < 0.35 else "azalea_leaves"),
                            only_air=True)


def atelier():
    # Atelier de l'Engrenage (quart sud-ouest) : hangar des Messagers + relais postal + kits
    mx, mz = hall(-42, 24, -28, 40, 9, wall_mat="create:andesite_casing", glass="orange_stained_glass",
                  door_side="east", roof_stair="deepslate_tile_stairs", cap=light("ochre"), open_front=True)
    # aire d'appontage des Messagers sur le toit-terrasse voisin
    for x in range(-26, -15):
        for z in range(44, 54):
            put(x, 0, z, S("create:brass_casing") if (x + z) % 2 else S("create:copper_casing"))
    ring(-21, 49, 1, 4, 4.5, S("ochre_froglight", axis="y"))
    marker("skyzer_beyond:terminal_commande", -21, 1, 49, "Démonstration : terminal + aire d'atterrissage des Messagers")
    put(-21, 1, 49, S("lodestone"))
    # roue à eau décorative de Create
    for z in range(44, 49):
        put(-36, 0, z, S("water", level=0))
    for x in (-38, -34):
        box(x, 0, 46, x, 2, 46, S("create:andesite_casing"))
        put(x + (1 if x < -36 else -1), 2, 46, S("create:shaft", axis="x", waterlogged="false"))
    put(-36, 2, 46, S("create:large_water_wheel", axis="x"))
    # relais postal
    hall(-48, 14, -38, 24, 6, wall_mat="deepslate_bricks", glass="orange_stained_glass", door_side="east",
         cap=light("ochre"))
    put(-40, 1, 19, S("lodestone"))
    marker("skyzer_beyond:relais_postal", -40, 1, 19, "Relais postal")
    marker("skyzer_beyond:presentoir_kits", -35, 1, 36, "Présentoir à kits (pavillon des kits, Atelier)", "east")
    put(-35, 1, 36, S("lodestone"))


def gate_plaza():
    # Porte des Voyageurs (sud) : waystone, arches de voyage, panneaux d'information
    for x in range(-14, 15):
        for z in range(40, 58):
            if in_oct(x, z, R_WALL - 1):
                put(x, 0, z, paved(x, z))
    put(0, 1, 48, S("waystones:waystone", facing="north", half="lower", waterlogged="false"))
    put(0, 2, 48, S("waystones:waystone", facing="north", half="upper", waterlogged="false"))
    disk(0, 48, 0, 2.5, S("chiseled_deepslate"))
    for i, x in enumerate((-10, 10)):
        arch(x, 46)
        marker("skyzer_beyond:arche_voyage", x, 1, 46, "Arche de voyage (warp) — proposée au CDC")
    for x in (-6, 6):
        for y in range(1, 4):
            put(x, y, 54, S("polished_blackstone_bricks"))
        put(x, 4, 54, light("ochre"))
    marker("skyzer_beyond:pupitre_accueil", -6, 1, 53, "Pupitre d'accueil (règles, Discord, guide, Acte I)", "north")
    marker("skyzer_beyond:pupitre_accueil", 6, 1, 53, "Pupitre d'accueil (règles, Discord, guide, Acte I)", "north")


def arch(cx, cz):
    for y in range(1, 9):
        put(cx - 3, y, cz, S("deepslate_bricks"))
        put(cx + 3, y, cz, S("deepslate_bricks"))
    for x in range(cx - 3, cx + 4):
        put(x, 9, cz, S("waxed_cut_copper"))
    for x in range(cx - 2, cx + 3):
        put(x, 8, cz, stair("deepslate_brick_stairs", "east", "top") if x < cx else
            stair("deepslate_brick_stairs", "west", "top") if x > cx else S("chiseled_deepslate"))
    for y in range(1, 8):
        for x in range(cx - 2, cx + 3):
            if abs(x - cx) <= 1 or y <= 6:
                put(x, y, cz, S("purple_stained_glass_pane", north="false", south="false",
                                east="true", west="true", waterlogged="false") if False else None)
    put(cx, 10, cz, light("pearlescent"))
    for y in range(2, 8):
        put(cx - 2, y, cz, S("end_rod", facing="up"))
        put(cx + 2, y, cz, S("end_rod", facing="up"))


def statues():
    # Sentinelles colossales qui gardent les portes est et ouest
    for gx, f in ((R_WALL - 6, -1), (-R_WALL + 6, 1)):
        for gz in (-7, 7):
            sentinel(gx, gz, f)


def sentinel(cx, cz, f):
    """Un socle au ras du sol ; le colosse est une entité, posée par le mod. Aucun bloc debout : ils s'imbriqueraient."""
    marker("skyzer_beyond:sentinelle", cx, 1, cz, "Sentinelle animée, seule sur son socle", "west" if f < 0 else "east")
    for x in range(cx - 2, cx + 3):
        for z in range(cz - 3, cz + 4):
            edge = abs(x - cx) == 2 or abs(z - cz) == 3
            put(x, 0, z, S("waxed_cut_copper") if edge else S("polished_blackstone_bricks"))
    for dx in (-2, 2):
        for dz in (-3, 3):
            put(cx + dx, 0, cz + dz, light("pearlescent"))


# ----------------------------------------------------------------------------------------- finitions
CONNECT_WALL = ("_wall",)
CONNECT_FENCE = ("_fence",)
CONNECT_PANE = ("_pane", "iron_bars")


def is_solid(st):
    if not st:
        return False
    for bad in ("water", "grass[", "minecraft:grass", "flower", "lantern", "end_rod", "lily_pad", "_slab",
                "stairs", "pressure_plate", "lectern", "leaves", "awning", "waystone", "lightning_rod", "carpet"):
        if bad in st:
            return False
    return True


def finish_connections():
    for (x, y, z), st in list(blocks.items()):
        bid = st.split("[")[0]
        if bid.endswith("_wall"):
            sides = {}
            for d, (dx, dz) in FACE.items():
                n = get(x + dx, y, z + dz)
                ok = n and (n.split("[")[0].endswith("_wall") or is_solid(n))
                sides[d] = "low" if ok else "none"
            straight = (sides["north"] != "none" and sides["south"] != "none" and sides["east"] == "none"
                        and sides["west"] == "none") or (sides["east"] != "none" and sides["west"] != "none"
                                                         and sides["north"] == "none" and sides["south"] == "none")
            above = get(x, y + 1, z)
            up = "false" if straight and not above else "true"
            blocks[(x, y, z)] = S(bid, up=up, waterlogged="false", **sides)


ROOFS = [("dark_oak_stairs", "dark_oak_planks"), ("spruce_stairs", "spruce_planks"),
         ("deepslate_tile_stairs", "deepslate_tiles"), ("mangrove_stairs", "mangrove_planks")]


def lot_free(x1, z1, x2, z2):
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            if not in_oct(x, z, R_WALL - 4) or dist(x, z) < 27:
                return False
            if get(x, 0, z) != S("grass_block", snowy="false") and get(x, 0, z) != S("calcite"):
                return False
            for y in range(1, 12):
                if get(x, y, z) is not None:
                    return False
    return True


def facade(n, h, k, y, door, glass, along_x):
    """Bloc d'une façade de maison, symétrique : k = distance au milieu, n = distance de l'angle au milieu."""
    post, beam = S("stripped_dark_oak_log", axis="y"), S("stripped_dark_oak_log", axis="x" if along_x else "z")
    floor2 = h >= 8
    if k == n or (door and k == 1 and y <= 3):
        return post
    if y == h or (floor2 and y == 5) or (door and k == 0 and y == 3):
        return beam
    if y == 1:
        return None                          # soubassement de pierre
    level = y if y < 5 else y - 4 if floor2 else 0
    if level in (2, 3):
        if door and y < 5:
            window = 2 <= k < n              # de part et d'autre de la porte
        else:
            window = k <= 1 if n <= 3 else k in (0, 1, 3) and k < n
        if window:
            return pane(glass, along_x)
    return S("calcite")


def house(x1, z1, w, d):
    """Maison à colombages : une vraie porte au milieu, des fenêtres symétriques, un intérieur meublé."""
    x2, z2 = x1 + w - 1, z1 + d - 1
    face = "south" if z1 < 0 else "north"
    h = rng.choice((5, 5, 6, 9))
    rs, rf = rng.choice(ROOFS)
    glass = rng.choice(["glass", "purple_stained_glass", "cyan_stained_glass"]) + "_pane"
    mx, mz = (x1 + x2) // 2, (z1 + z2) // 2
    front = z2 if face == "south" else z1
    out = 1 if face == "south" else -1
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            put(x, 0, z, S("spruce_planks"))
            if x in (x1, x2) or z in (z1, z2):
                along_x = z in (z1, z2)
                k, n = (abs(x - mx), x2 - mx) if along_x else (abs(z - mz), z2 - mz)
                for y in range(1, h + 1):
                    put(x, y, z, facade(n, h, k, y, z == front, glass, along_x) or stone_mix(x, y, z))
            else:
                box(x, 1, z, x, h, z, None)
    for y, half in ((1, "lower"), (2, "upper")):
        put(mx, y, front, S("dark_oak_door", facing=OPP[face], half=half, hinge="left", open="false", powered="false"))
    hip_roof(x1 - 1, z1 - 1, x2 + 1, z2 + 1, h + 1, rs, S(rf))
    if h >= 8:                                # plancher de l'étage, trémie dans l'angle libre
        box(x1 + 1, 5, z1 + 1, x2 - 1, 5, z2 - 1, S("spruce_planks"))
        for y in range(1, 6):
            put(x2 - 1, y, mz, S("ladder", facing="west", waterlogged="false"))
        put(x2, 1, mz, S("stripped_dark_oak_log", axis="y"))
        for y in (2, 3, 4):
            put(x2, y, mz, S("stripped_dark_oak_log", axis="y"))
        put(mx, 4, mz, lantern(hanging=True))
    box(mx, h + 1, z1, mx, h + 1, z2, S("stripped_dark_oak_log", axis="z"))
    put(mx, h, mz, lantern(hanging=True))
    # cheminée dans l'angle, foyer au pied ; meubles contre les murs
    back = z1 + 1 if face == "south" else z2 - 1
    cx = x1 + 1
    top = h + w // 2 + 2
    box(cx, 2, back, cx, top, back, S("bricks"))
    put(cx, 1, back, S("furnace", facing=face, lit="true"))
    put(cx, top + 1, back, S("campfire", facing="north", lit="true", signal_fire="false", waterlogged="false"))
    put(x2 - 1, 1, back, S("bookshelf"))
    put(x2 - 1, 2, back, S("bookshelf"))
    if w > 5:
        put(x2 - 2, 1, back, S("barrel", facing=face, open="false"))
        put(mx, 1, mz, S("dark_oak_fence", north="false", south="false", east="false", west="false", waterlogged="false"))
        put(mx, 2, mz, S("dark_oak_pressure_plate", powered="false"))
        put(mx - 1, 1, mz, stair("spruce_stairs", "west"))
    # devant la porte : un pas de pierre, deux pots fleuris, une lanterne
    dz = front + out
    pots = ("potted_azure_bluet", "potted_allium", "potted_cornflower", "potted_orange_tulip")
    for i, k in enumerate((-2, 2)):
        put(mx + k, 1, dz, S(pots[abs(x1 * 3 + z1 + i) % 4]))
    wall_lantern(mx + 1, 3, dz, face)
    for x in range(mx - 1, mx + 2):
        for z in range(dz, dz + 3 * out, out):
            if get(x, 0, z) == S("grass_block", snowy="false"):
                put(x, 0, z, S("dirt_path"))


def residences():
    placed = 0
    for _ in range(12000):
        w, d = rng.choice(((9, 7), (7, 7), (11, 7), (7, 9), (7, 5), (5, 7)))
        x1 = rng.randint(-R_WALL + 4, R_WALL - 4 - w)
        z1 = rng.randint(-R_WALL + 4, R_WALL - 4 - d)
        if x1 > 0 and z1 > 0:          # quartier des jardins : on le laisse aux jardins
            continue
        if lot_free(x1 - 1, z1 - 1, x1 + w, z1 + d):
            house(x1, z1, w, d)
            placed += 1
    return placed


def ground_paths():
    # pavés irréguliers entre les bâtiments (hors jardins)
    for x in range(-R_WALL + 1, R_WALL):
        for z in range(-R_WALL + 1, R_WALL):
            if x > 6 and z > 6:
                continue
            if get(x, 0, z) == S("grass_block", snowy="false") and in_oct(x, z, R_WALL - 1):
                h = (x * 341 + z * 787) % 17
                if h < 9:
                    put(x, 0, z, S(("cobblestone", "andesite", "gravel", "stone", "mossy_cobblestone",
                                    "polished_andesite", "cobblestone", "andesite", "coarse_dirt")[h]))


def build():
    base()
    roads()
    plaza()
    comptoir_pavilion()
    tavern()
    ordres_hall()
    gardens()
    atelier()
    gate_plaza()
    statues()
    print("maisons :", residences())
    ground_paths()
    wall()
    finish_connections()
    return blocks, markers


if __name__ == "__main__":
    b, m = build()
    xs = [k[0] for k in b]; ys = [k[1] for k in b]; zs = [k[2] for k in b]
    print(len(b), "blocs ;", "x", min(xs), max(xs), "y", min(ys), max(ys), "z", min(zs), max(zs), ";", len(m), "repères")
