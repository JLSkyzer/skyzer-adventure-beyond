"""Générateur des Ruines skyzéennes (M13) : trois familles, des .schem Sponge v2 et leurs aperçus 3D.

Usage : python -I ruines_gen.py <dossier schem> [<assets_blocs> <dossier aperçus>]

Les .schem ne contiennent aucun asset d'un autre mod (seulement des identifiants de blocs) ; les aperçus HTML et GLB,
eux, embarquent les textures du pack : jamais commités.

Repères du générateur : x, z centrés sur l'ancre, y = 0 = couche du sol (elle remplace la surface du terrain).
"""
import base64
import json
import math
import os
import random
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(HERE, "..", "..", "outils_communs")))
import rendu_lib  # noqa: E402

AIR = "minecraft:air"
DIRS = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
OPPOSITE = {"north": "south", "south": "north", "west": "east", "east": "west"}
CLOCKWISE = {"north": "east", "east": "south", "south": "west", "west": "north"}
COUNTER = {v: k for k, v in CLOCKWISE.items()}
# ordre des leviers d'un socle : indices 1 à 6, comme LeverSequence côté Java (L = gauche, F = face, R = droite)
CODES = ["LFR", "LRF", "FLR", "FRL", "RLF", "RFL"]


def mc(name):
    return name if ":" in name else "minecraft:" + name


class Build:
    """Un chantier : blocs, repères et emprise au sol (pour dégager le terrain)."""

    def __init__(self, nom, family, size, seed, terrain, surface=True):
        self.nom, self.family, self.size, self.terrain, self.surface = nom, family, size, terrain, surface
        self.rng = random.Random(seed)
        self.blocks = {}
        self.markers = []
        self.cleared = set()   # colonnes (x, z) dont l'air est posé au-dessus du sol

    # ------------------------------------------------------------------ primitives
    def put(self, x, y, z, state):
        self.blocks[(x, y, z)] = state if ":" in state.split("[")[0] else "minecraft:" + state

    def get(self, x, y, z):
        return self.blocks.get((x, y, z))

    def solid(self, x, y, z):
        s = self.blocks.get((x, y, z))
        return s is not None and s != AIR

    def pick(self, mix):
        if isinstance(mix, str):
            return mix
        total = sum(w for _, w in mix)
        r = self.rng.uniform(0, total)
        for state, w in mix:
            r -= w
            if r <= 0:
                return state
        return mix[-1][0]

    def fill(self, x0, y0, z0, x1, y1, z1, mix):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for x in range(min(x0, x1), max(x0, x1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.put(x, y, z, self.pick(mix))

    def air(self, x0, y0, z0, x1, y1, z1):
        self.fill(x0, y0, z0, x1, y1, z1, AIR)

    def walls(self, x0, y0, z0, x1, y1, z1, mix):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if x in (x0, x1) or z in (z0, z1):
                        self.put(x, y, z, self.pick(mix))

    def disc(self, cx, y, cz, r, mix):
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                if (x - cx) ** 2 + (z - cz) ** 2 <= r * r + r * 0.6:
                    self.put(x, y, z, self.pick(mix))

    def ring(self, cx, y, cz, r, mix, width=1):
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                d = math.sqrt((x - cx) ** 2 + (z - cz) ** 2)
                if r - width + 0.5 <= d < r + 0.5:
                    self.put(x, y, z, self.pick(mix))

    def column(self, x, z, y0, height, mix, cap=None):
        for y in range(y0, y0 + height):
            self.put(x, y, z, self.pick(mix))
        if cap:
            self.put(x, y0 + height, z, cap)

    def decay(self, x0, y0, z0, x1, y1, z1, base, slope, keep=()):
        """Ronge le haut : probabilité de disparition croissante avec la hauteur."""
        for y in range(y0, y1 + 1):
            p = base + slope * (y - y0)
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if (x, y, z) in self.blocks and (x, y, z) not in keep and self.rng.random() < p:
                        del self.blocks[(x, y, z)]
        # rien ne reste en l'air au-dessus d'un trou
        for y in range(y0 + 1, y1 + 1):
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if (x, y, z) in self.blocks and (x, y - 1, z) not in self.blocks and self.rng.random() < 0.65:
                        del self.blocks[(x, y, z)]

    def clear_square(self, cx, cz, hx, hz):
        for x in range(cx - hx, cx + hx + 1):
            for z in range(cz - hz, cz + hz + 1):
                self.cleared.add((x, z))

    def clear_disc(self, cx, cz, r):
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                if (x - cx) ** 2 + (z - cz) ** 2 <= r * r + r:
                    self.cleared.add((x, z))

    def air_rule(self, x, y, z):
        return self.surface and y >= 1 and (x, z) in self.cleared

    # ------------------------------------------------------------------ décor
    def candle(self, x, y, z, count=1):
        self.put(x, y, z, f"minecraft:candle[candles={count},lit=true,waterlogged=false]")

    def lantern(self, x, y, z, soul=False, hanging=False):
        name = "soul_lantern" if soul else "lantern"
        self.put(x, y, z, f"minecraft:{name}[hanging={'true' if hanging else 'false'},waterlogged=false]")

    def leaves(self, x, y, z):
        kind = "azalea_leaves" if self.rng.random() < 0.7 else "flowering_azalea_leaves"
        self.put(x, y, z, f"minecraft:{kind}[distance=1,persistent=true,waterlogged=false]")

    def vines_on(self, positions, chance=0.25, length=3):
        """Lianes accrochées aux faces libres des blocs donnés."""
        for (x, y, z) in positions:
            for d, (dx, dz) in DIRS.items():
                vx, vz = x + dx, z + dz
                if self.solid(vx, y, vz) or self.rng.random() > chance:
                    continue
                face = OPPOSITE[d]
                props = ",".join(f"{f}={'true' if f == face else 'false'}" for f in ("east", "north", "south", "up", "west"))
                for k in range(self.rng.randint(1, length)):
                    if y - k < 1 or self.solid(vx, y - k, vz):
                        break
                    self.put(vx, y - k, vz, f"minecraft:vine[{props}]")

    def moss(self, cx, cz, r, chance):
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                if self.solid(x, 0, z) and not self.solid(x, 1, z) and self.rng.random() < chance \
                        and (x, 1, z) not in self.blocks:
                    self.put(x, 1, z, "minecraft:moss_carpet")

    # ------------------------------------------------------------------ pièces de jeu
    def chest(self, x, y, z, facing, loot=None):
        """Repère de coffre : la case reste vide (le mod y pose le coffre et sa table)."""
        self.put(x, y, z, AIR)
        if not self.solid(x, y - 1, z):
            self.put(x, y - 1, z, "minecraft:chiseled_stone_bricks")
        table = f"skyzer_beyond:chests/ruins/{self.family}/{loot or self.size}"
        self.markers.append(dict(type="loot_chest", pos=(x, y, z), data={"table": table, "facing": facing}))

    def sentinel(self, x, y, z, kind, count=1):
        height = {"colossus": 6, "warden": 3, "sapcaster": 3, "drone": 2}[kind]
        half = 1 if kind == "colossus" else 0
        for dx in range(-half, half + 1):
            for dz in range(-half, half + 1):
                for dy in range(height):
                    self.put(x + dx, y + dy, z + dz, AIR)
                if kind != "drone" and not self.solid(x + dx, y - 1, z + dz):
                    self.put(x + dx, y - 1, z + dz, "minecraft:polished_andesite")
        self.markers.append(dict(type="sentinel", pos=(x, y, z), data={"kind": kind, "count": count}))

    def arena_core(self, x, z, y=0):
        self.put(x, y, z, "minecraft:lodestone")
        self.markers.append(dict(type="arena_core", pos=(x, y, z), data={"family": self.family}))

    def sap_door(self, cx, y0, cz, axis):
        """Porte à Sève de 3 x 4 ; axis = axe sur lequel s'étend la porte."""
        for k in (-1, 0, 1):
            for h in range(4):
                x, z = (cx + k, cz) if axis == "x" else (cx, cz + k)
                self.put(x, y0 + h, z, f"skyzer_beyond:sap_door[axis={axis},natural=true,open=false]")

    def socket(self, x, y, z, facing, code=0):
        """Socle à Sève. Sans code : un cristal l'active. Avec code (1 à 6) : trois leviers à tirer dans l'ordre,
        indiqué par le nombre de bougies sous chacun."""
        self.put(x, y, z, f"skyzer_beyond:sap_socket[charged=false,code={code},facing={facing},natural=true]")
        if not self.solid(x, y - 1, z):
            self.put(x, y - 1, z, "minecraft:chiseled_stone_bricks")
        if code == 0:
            return
        faces = {"L": CLOCKWISE[facing], "F": facing, "R": COUNTER[facing]}
        for side, d in faces.items():
            dx, dz = DIRS[d]
            self.put(x + dx, y, z + dz, f"minecraft:lever[face=wall,facing={d},powered=false]")
            if not self.solid(x + dx, y - 2, z + dz):
                self.put(x + dx, y - 2, z + dz, "minecraft:chiseled_stone_bricks")
            self.candle(x + dx, y - 1, z + dz, CODES[code - 1].index(side) + 1)

    def treasury(self, x0, z0, x1, z1, height, door_side, mix, code=0, family_light=False):
        """Salle close (coque en ardoise renforcée) derrière une porte à Sève ; renvoie le centre."""
        shell = "minecraft:reinforced_deepslate"
        self.walls(x0 - 1, 1, z0 - 1, x1 + 1, height + 1, z1 + 1, shell)
        self.fill(x0 - 1, height + 1, z0 - 1, x1 + 1, height + 1, z1 + 1, shell)
        self.walls(x0, 1, z0, x1, height, z1, mix)
        self.fill(x0, 0, z0, x1, 0, z1, mix)
        self.air(x0 + 1, 1, z0 + 1, x1 - 1, height, z1 - 1)
        cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
        dx, dz = DIRS[door_side]
        if dx:
            wx = x1 if dx > 0 else x0
            for w in (wx, wx + dx):
                self.sap_door(w, 1, cz, "z")
            front = (wx + 3 * dx, cz)
            beside = (wx + 2 * dx, cz + 2)
        else:
            wz = z1 if dz > 0 else z0
            for w in (wz, wz + dz):
                self.sap_door(cx, 1, w, "x")
            front = (cx, wz + 3 * dz)
            beside = (cx + 2, wz + 2 * dz)
        # le socle est à portée (3 blocs) de la porte, à côté du passage
        self.socket(beside[0], 2, beside[1], door_side, code)
        self.lantern(cx, 1, cz, soul=True)
        return cx, cz, front

    def stairs_spiral(self, cx, cz, y0, y1, mix, radius=2):
        """Escalier en spirale praticable autour d'un noyau, dans une cheminée d'air."""
        for y in range(y0, y1 + 1):
            for x in range(cx - radius, cx + radius + 1):
                for z in range(cz - radius, cz + radius + 1):
                    if y > y0:
                        self.put(x, y, z, AIR)
        steps = []
        for x in range(-radius, radius + 1):
            steps.append((x, -radius))
        for z in range(-radius + 1, radius + 1):
            steps.append((radius, z))
        for x in range(radius - 1, -radius - 1, -1):
            steps.append((x, radius))
        for z in range(radius - 1, -radius, -1):
            steps.append((-radius, z))
        for i, y in enumerate(range(y0 + 1, y1 + 1)):
            for k in range(2):
                dx, dz = steps[(2 * i + k) % len(steps)]
                self.put(cx + dx, y, cz + dz, self.pick(mix))
                for w in range(1, radius):
                    self.put(cx + dx - (w if dx > 0 else -w if dx < 0 else 0), y,
                             cz + dz - (w if dz > 0 else -w if dz < 0 else 0), self.pick(mix))
        self.column(cx, cz, y0, y1 - y0 + 1, mix)


# ====================================================================================== Sève
SEVE_STONE = [("minecraft:mossy_stone_bricks", 4), ("botania:mossy_livingrock_bricks", 3), ("botania:livingrock_bricks", 3),
              ("minecraft:cracked_stone_bricks", 1)]
SEVE_FLOOR = [("minecraft:moss_block", 3), ("minecraft:mossy_cobblestone", 2), ("botania:livingrock", 2),
              ("minecraft:rooted_dirt", 1)]


def seve_small(variant):
    b = Build(f"seve_small_{variant}", "seve", "small", 1100 + variant, "BEARD")
    b.clear_disc(0, 0, 5)
    b.disc(0, 0, 0, 5, SEVE_FLOOR)
    if variant == 1:
        for x, z in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
            h = b.rng.randint(3, 7)
            b.column(x, z, 1, h, SEVE_STONE, "botania:chiseled_livingrock_bricks")
            b.vines_on([(x, h, z)], 0.5, 3)
        b.put(0, 1, -1, "botania:chiseled_livingrock_bricks")
        b.put(0, 2, -1, "minecraft:sea_lantern")
        b.put(0, 3, -1, "skyzer_beyond:sap_crystal_cluster[facing=up,waterlogged=false]")
        b.chest(0, 1, 1, "south")
        for x, z in ((-1, -1), (1, -1)):
            b.put(x, 1, z, "minecraft:mossy_stone_brick_slab[type=bottom,waterlogged=false]")
    else:
        b.ring(0, 1, 0, 4, SEVE_STONE)
        for y in (2, 3, 4):
            b.ring(0, y, 0, 4, SEVE_STONE)
        b.air(-1, 1, 3, 1, 3, 5)
        b.decay(-5, 2, -5, 5, 4, 5, 0.18, 0.2)
        b.put(0, 1, -2, "botania:chiseled_livingrock_bricks")
        b.put(0, 2, -2, "skyzer_beyond:sap_crystal_cluster[facing=up,waterlogged=false]")
        b.chest(0, 1, -1, "south")
        b.lantern(-2, 1, -2)
        for _ in range(14):
            x, z = b.rng.randint(-4, 4), b.rng.randint(-5, 0)
            y = max([py for (px, py, pz) in b.blocks if px == x and pz == z], default=0) + 1
            if 2 <= y <= 7:
                b.leaves(x, y, z)
    b.moss(0, 0, 5, 0.25)
    # canopée et cime de la ruine (la hauteur de 9 blocs du cahier)
    for dx, dz in ((0, -4), (1, -4), (-1, -4)):
        b.column(dx, dz, 1, 6 + (dx == 0) * 2, "minecraft:mossy_stone_bricks")
    b.vines_on([(0, 8, -4), (1, 6, -4), (-1, 6, -4)], 0.7, 5)
    return b


def seve_medium():
    b = Build("seve_medium_1", "seve", "medium", 1200, "BEARD")
    b.clear_square(0, 0, 11, 11)
    b.fill(-11, 0, -11, 11, 0, 11, SEVE_FLOOR)
    # nef : murs, colonnade, bassin
    b.walls(-9, 1, -6, 9, 8, 11, SEVE_STONE)
    b.air(-2, 1, 11, 2, 5, 11)
    for z in (-3, 1, 5, 8):
        for x in (-5, 5):
            b.column(x, z, 1, 9, SEVE_STONE, "botania:chiseled_livingrock_bricks")
            b.vines_on([(x, 8, z)], 0.35, 4)
    b.decay(-9, 4, -6, 9, 10, 11, 0.06, 0.09)
    b.fill(-2, -1, 0, 2, -1, 6, "minecraft:mossy_stone_bricks")
    b.walls(-3, 0, -1, 3, 0, 7, "botania:chiseled_livingrock_bricks")
    b.fill(-2, 0, 0, 2, 0, 6, "minecraft:water[level=0]")
    b.put(0, 0, 3, "botania:chiseled_livingrock_bricks")
    b.put(0, 1, 3, "skyzer_beyond:sap_crystal_cluster[facing=up,waterlogged=false]")
    # toit végétal partiel
    for x in range(-9, 10):
        for z in range(-6, 12):
            if b.rng.random() < 0.16 and (abs(x) > 5 or z < -2 or z > 8):
                b.leaves(x, 10 + (b.rng.random() < 0.3), z)
    # sanctuaire du fond : salle close, porte à Sève ouverte par l'énigme des trois leviers
    cx, cz, front = b.treasury(-3, -10, 3, -6, 5, "south", SEVE_STONE, code=3)
    b.chest(cx, 1, cz - 1, "south")
    b.chest(8, 1, 10, "west")
    b.sentinel(-7, 1, 4, "warden")
    b.sentinel(7, 1, 0, "warden")
    for x in (-7, 7):
        b.lantern(x, 1, 10)
    b.moss(0, 0, 11, 0.18)
    b.vines_on([(x, 6, z) for x in (-9, 9) for z in range(-5, 11, 2) if b.solid(x, 6, z)], 0.5, 5)
    return b


def seve_complex():
    b = Build("seve_complex_1", "seve", "complex", 1300, "BEARD")
    b.clear_disc(0, 0, 30)
    b.disc(0, 0, 0, 30, SEVE_FLOOR)
    # arène circulaire de 25 blocs de diamètre au centre
    b.disc(0, 0, 0, 12, [("botania:livingrock_bricks", 5), ("botania:mossy_livingrock_bricks", 3),
                          ("minecraft:mossy_stone_bricks", 2)])
    b.ring(0, 0, 0, 12, "botania:chiseled_livingrock_bricks")
    b.ring(0, 0, 0, 6, "minecraft:emerald_block", 1)
    b.arena_core(0, 0)
    # colonnade autour de l'arène
    for k in range(18):
        a = 2 * math.pi * k / 18
        x, z = round(14 * math.cos(a)), round(14 * math.sin(a))
        b.column(x, z, 1, 10, SEVE_STONE, "botania:chiseled_livingrock_bricks")
        b.lantern(x, 12, z)
        b.vines_on([(x, 9, z)], 0.3, 5)
    # grand hexagone extérieur du temple
    verts = [(round(27 * math.cos(math.pi / 3 * k)), round(27 * math.sin(math.pi / 3 * k))) for k in range(6)]
    for k in range(6):
        (x0, z0), (x1, z1) = verts[k], verts[(k + 1) % 6]
        n = max(abs(x1 - x0), abs(z1 - z0))
        for i in range(n + 1):
            x, z = round(x0 + (x1 - x0) * i / n), round(z0 + (z1 - z0) * i / n)
            for y in range(1, 9):
                b.put(x, y, z, b.pick(SEVE_STONE))
        b.column(x0, z0, 1, 16, SEVE_STONE, "minecraft:sea_lantern")
        b.column(x0 + (1 if x0 <= 0 else -1), z0, 1, 14, SEVE_STONE)
        b.vines_on([(x0, 15, z0)], 0.8, 9)
    b.air(-3, 1, 21, 3, 6, 27)                     # entrée sud
    for x in (-4, 4):
        b.column(x, 24, 1, 9, SEVE_STONE, "botania:chiseled_livingrock_bricks")
    b.decay(-28, 5, -28, 28, 9, 28, 0.05, 0.12)
    # jardins : haies et arbres de Sève
    for cx, cz in ((-19, 10), (19, 10), (-19, -10), (19, -10), (-10, 19), (10, 19)):
        b.column(cx, cz, 1, 6, "botania:livingwood_log[axis=y]")
        for dx in range(-3, 4):
            for dy in range(-1, 3):
                for dz in range(-3, 4):
                    if dx * dx + dy * dy * 2 + dz * dz <= 10 and not b.solid(cx + dx, 7 + dy, cz + dz) \
                            and b.rng.random() < 0.85:
                        b.leaves(cx + dx, 7 + dy, cz + dz)
        b.put(cx + 1, 1, cz, "minecraft:flowering_azalea")
    # trésor du nord derrière la porte à Sève (cristal sur le socle)
    cx, cz, front = b.treasury(-4, -23, 4, -18, 6, "south", SEVE_STONE)
    b.chest(cx - 1, 1, cz, "south")
    b.chest(cx + 1, 1, cz, "south")
    b.chest(-21, 1, 0, "east")
    b.chest(21, 1, 0, "west")
    for x, z in ((-17, 0), (17, 0), (0, -15), (0, 17)):
        b.sentinel(x, 1, z, "warden")
    b.sentinel(-8, 1, -15, "sapcaster")
    b.sentinel(8, 1, -15, "sapcaster")
    b.sentinel(0, 1, -6, "colossus")
    for _ in range(22):
        x, z = b.rng.randint(-24, 24), b.rng.randint(-24, 24)
        if x * x + z * z > 17 * 17 and not b.solid(x, 1, z) and (x, 1, z) not in b.blocks:
            b.put(x, 1, z, b.pick([("minecraft:azalea", 3), ("minecraft:fern", 4), ("minecraft:grass", 4)])
                  if b.get(x, 0, z) == "minecraft:moss_block" else "minecraft:moss_carpet")
    # flèche centrale du portail nord (hauteur du temple)
    b.column(0, -27, 1, 28, SEVE_STONE, "skyzer_beyond:sap_crystal_cluster[facing=up,waterlogged=false]")
    return b


# ====================================================================================== Engrenage
GEAR_WALL = [("create:andesite_casing", 4), ("minecraft:stone_bricks", 3), ("minecraft:cracked_stone_bricks", 2),
             ("minecraft:cobbled_deepslate", 1)]
GEAR_FLOOR = [("minecraft:polished_andesite", 4), ("minecraft:andesite", 2), ("minecraft:cobblestone", 1)]
GEAR_COPPER = [("minecraft:oxidized_cut_copper", 3), ("minecraft:weathered_cut_copper", 2), ("create:copper_casing", 1)]


def cog(b, x, y, z, axis="y"):
    b.put(x, y, z, f"create:cogwheel[axis={axis},waterlogged=false]")


def shaft(b, x, y, z, axis):
    b.put(x, y, z, f"create:shaft[axis={axis},waterlogged=false]")


def engrenage_small(variant):
    b = Build(f"engrenage_small_{variant}", "engrenage", "small", 2100 + variant, "BURIED", surface=False)
    b.fill(-6, 0, -6, 6, 0, 6, GEAR_FLOOR)
    b.walls(-6, 1, -6, 6, 6, 6, GEAR_WALL)
    b.air(-5, 1, -5, 5, 6, 5)
    b.fill(-6, 7, -6, 6, 7, 6, GEAR_COPPER)
    hole_x = -3 if variant == 1 else 2
    b.air(hole_x - 1, 7, -1, hole_x + 2, 7, 2)
    # éboulis en gradins jusqu'au trou du toit : on entre et on ressort sans bloc en main
    for step in range(6):
        for w in (0, 1):
            x, z = hole_x + w, 5 - step
            b.fill(x, 1, z, x, step + 1, z, [("minecraft:cobblestone", 3), ("minecraft:gravel", 1),
                                              ("minecraft:cobbled_deepslate", 2)])
            b.air(x, step + 2, z, x, 7, z)
    for x, z in ((-4, -4), (4, -4), (-4, 4)):
        b.column(x, z, 1, 6, "create:andesite_casing")
    for x in range(-3, 4):
        shaft(b, x, 5, -5, "x")
    cog(b, -4, 5, -5, "x")
    cog(b, 4, 5, -5, "x")
    side = 1 if variant == 1 else -1
    b.fill(side * 4, 1, -3, side * 4, 1, 0, "create:andesite_casing")
    cog(b, side * 4, 2, -3)
    cog(b, side * 4, 2, -1)
    b.put(side * 4, 1, 2, "minecraft:blast_furnace[facing=%s,lit=false]" % ("west" if side > 0 else "east"))
    b.put(side * 4, 1, 3, "minecraft:anvil[facing=north]")
    b.lantern(-4, 6, 0, soul=True, hanging=True)
    b.put(-4, 7, 0, "minecraft:chain[axis=y,waterlogged=false]")
    b.chest(0, 1, -4, "south")
    return b


def engrenage_medium():
    b = Build("engrenage_medium_1", "engrenage", "medium", 2200, "BURIED", surface=False)
    b.fill(-12, 0, -12, 12, 0, 12, GEAR_FLOOR)
    b.walls(-12, 1, -12, 12, 10, 12, GEAR_WALL)
    b.air(-11, 1, -11, 11, 10, 11)
    b.fill(-12, 11, -12, 12, 11, 12, GEAR_COPPER)
    # piliers et poutres
    for x in (-8, 0, 8):
        for z in (-8, 8):
            b.column(x, z, 1, 10, "create:andesite_casing")
        b.fill(x, 10, -11, x, 10, 11, "create:andesite_casing")
    # arbres de transmission décoratifs, non alimentés
    for z in range(-10, 11):
        shaft(b, -11, 6, z, "z")
        shaft(b, 11, 6, z, "z")
    for z in (-7, -3, 3, 7):
        cog(b, -11, 6, z, "z")
        cog(b, 11, 6, z, "z")
    for x in (-6, 6):
        b.fill(x - 1, 1, -2, x + 1, 2, 2, "create:andesite_casing")
        b.fill(x - 1, 3, -2, x + 1, 3, 2, [("create:brass_casing", 1), ("create:andesite_casing", 3)])
        for z in (-1, 1):
            cog(b, x, 4, z)
        shaft(b, x, 4, 0, "y")
    # passerelle en dalles
    for x in range(-11, 12):
        for z in (-11, -10):
            if b.rng.random() < 0.85:
                b.put(x, 5, z, "minecraft:smooth_stone_slab[type=top,waterlogged=false]")
    # piège : la plaque ouvre la trappe voisine au-dessus d'une fosse à toiles (aucun courant permanent)
    for x, z in ((-3, 5), (3, -5)):
        b.fill(x - 1, -3, z - 1, x + 2, -1, z + 1, "minecraft:cobbled_deepslate")
        b.air(x + 1, -2, z, x + 1, -1, z)
        b.put(x + 1, -2, z, "minecraft:cobweb")
        b.put(x + 1, 0, z, "minecraft:iron_trapdoor[facing=east,half=top,open=false,powered=false,waterlogged=false]")
        b.put(x, 1, z, "minecraft:polished_blackstone_pressure_plate[powered=false]")
    # puits d'accès jusqu'à la surface (profondeur 12)
    b.stairs_spiral(9, 9, 0, 15, GEAR_FLOOR, radius=2)
    b.walls(6, 12, 6, 12, 14, 12, GEAR_WALL)
    b.air(6, 13, 8, 6, 14, 10)
    b.air(7, 1, 7, 7, 3, 11)
    b.chest(-10, 1, -10, "south")
    b.chest(10, 1, -10, "south")
    for x, z in ((-8, 4), (8, -4), (0, -8)):
        b.lantern(x, 9, z, soul=True, hanging=True)
        b.put(x, 10, z, "minecraft:chain[axis=y,waterlogged=false]")
    b.sentinel(0, 4, 0, "drone", 4)
    return b


def engrenage_complex():
    b = Build("engrenage_complex_1", "engrenage", "complex", 2300, "BURIED", surface=False)
    b.fill(-28, 0, -28, 28, 0, 28, GEAR_FLOOR)
    b.walls(-28, 1, -28, 28, 12, 28, GEAR_WALL)
    b.air(-27, 1, -27, 27, 12, 27)
    b.fill(-28, 13, -28, 28, 13, 28, GEAR_COPPER)
    # arène carrée 25 x 25
    b.walls(-13, 0, -13, 13, 0, 13, "create:brass_casing")
    b.fill(-12, 0, -12, 12, 0, 12, [("minecraft:polished_deepslate", 5), ("minecraft:deepslate_tiles", 3)])
    b.walls(-6, 0, -6, 6, 0, 6, "minecraft:cut_copper")
    b.arena_core(0, 0)
    for x in (-14, 14):
        for z in (-14, -7, 0, 7, 14):
            b.column(x, z, 1, 12, "create:andesite_casing")
            b.lantern(x + (1 if x < 0 else -1), 9, z, soul=True, hanging=False)
    for z in (-14, 14):
        for x in (-7, 7):
            b.column(x, z, 1, 12, "create:andesite_casing")
    # passerelles hautes et arbres de transmission
    for x in range(-27, 28):
        for z in (-21, -20, 20, 21):
            b.put(x, 6, z, "minecraft:smooth_stone_slab[type=top,waterlogged=false]")
        shaft(b, x, 10, -27, "x")
        shaft(b, x, 10, 27, "x")
    for x in range(-24, 25, 6):
        cog(b, x, 10, -27, "x")
        cog(b, x, 10, 27, "x")
    # fours de la forge à l'ouest, machines à l'est
    for z in range(-15, 16, 5):
        b.put(-27, 1, z, "minecraft:blast_furnace[facing=east,lit=false]")
        b.put(-27, 2, z, "minecraft:magma_block")
        b.fill(-27, 3, z, -27, 12, z, "minecraft:bricks")
        b.fill(20, 1, z - 1, 22, 3, z + 1, "create:andesite_casing")
        cog(b, 21, 4, z)
        shaft(b, 21, 5, z, "y")
        cog(b, 21, 6, z)
    # trésor nord derrière la porte à Sève
    cx, cz, front = b.treasury(-4, -27, 4, -21, 5, "south", GEAR_WALL)
    b.chest(cx - 2, 1, cz - 1, "south")
    b.chest(cx + 2, 1, cz - 1, "south")
    b.chest(-24, 1, 24, "north")
    b.chest(24, 1, -24, "south")
    for x, z in ((-18, -8), (-18, 8), (18, 0)):
        b.sentinel(x, 1, z, "warden")
    b.sentinel(-8, 7, 17, "drone", 4)
    b.sentinel(8, 7, -17, "drone", 4)
    b.sentinel(0, 1, -7, "colossus")
    # grande tour d'accès jusqu'à la surface (profondeur 28)
    b.stairs_spiral(23, 23, 0, 33, GEAR_FLOOR, radius=3)
    b.walls(19, 28, 19, 27, 32, 27, GEAR_WALL)
    b.air(19, 29, 21, 19, 31, 25)
    for y in range(14, 29):
        b.walls(19, y, 19, 27, y, 27, GEAR_WALL)
    b.air(19, 1, 21, 19, 4, 25)
    return b


# ====================================================================================== Étoiles
STAR_WALL = [("minecraft:deepslate_bricks", 4), ("minecraft:deepslate_tiles", 3), ("minecraft:cracked_deepslate_bricks", 2),
             ("minecraft:cracked_deepslate_tiles", 1)]
STAR_FLOOR = [("minecraft:polished_deepslate", 4), ("minecraft:deepslate_tiles", 2), ("minecraft:blackstone", 1)]


def ore(b, x, y, z):
    b.put(x, y, z, "skyzer_beyond:fusionite_ore")


def dome(b, cx, y0, cz, r, hole=0.0):
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            for y in range(0, r + 1):
                d = math.sqrt((x - cx) ** 2 + (z - cz) ** 2 + y * y)
                if r - 0.8 <= d < r + 0.4:
                    # brèche : la coupole est effondrée du côté nord-est
                    if (x - cx) - (z - cz) > r * (1 - hole * 2) and y > 1:
                        continue
                    glass = (x - cx) % 5 == 0 or (z - cz) % 5 == 0
                    b.put(x, y0 + y, z, "minecraft:purple_stained_glass" if glass else b.pick(STAR_WALL))


def etoiles_small(variant):
    b = Build(f"etoiles_small_{variant}", "etoiles", "small", 3100 + variant, "BEARD")
    b.clear_disc(0, 0, 4)
    b.disc(0, 0, 0, 4, STAR_FLOOR)
    for y in range(1, 11):
        b.ring(0, y, 0, 4, STAR_WALL)
        b.disc(0, y, 0, 3, AIR)
    b.air(0, 1, 4, 0, 2, 4)
    b.air(-1, 1, 3, 1, 3, 4)
    b.put(-1, 3, 4, "minecraft:deepslate_brick_stairs[facing=west,half=top,shape=straight,waterlogged=false]")
    b.put(1, 3, 4, "minecraft:deepslate_brick_stairs[facing=east,half=top,shape=straight,waterlogged=false]")
    b.decay(-4, 6, -4, 4, 10, 4, 0.1 + 0.05 * variant, 0.14)
    for y in (4, 7):
        b.air(-4 if variant == 1 else 4, y, 0, -4 if variant == 1 else 4, y, 0)
    # lunette brisée : une colonne de laiton oblique et son verre violet
    if variant == 1:
        for i, (x, y, z) in enumerate(((0, 8, -1), (0, 9, -2), (0, 10, -3), (0, 11, -4), (0, 12, -5))):
            b.put(x, y, z, "minecraft:purple_stained_glass" if i == 4 else "create:brass_casing")
        for y in range(1, 8):
            b.put(0, y, -1, "create:brass_casing" if y > 5 else "minecraft:polished_blackstone_wall")
    else:
        b.fill(-1, 1, -1, 0, 1, -1, "create:brass_casing")
        b.put(1, 1, 0, "minecraft:tinted_glass")
        b.put(2, 1, 1, "minecraft:purple_stained_glass")
    b.chest(0, 1, -2, "south")
    spots = [(-4, 2, 0), (3, 1, -2), (-2, 0, 2), (4, 3, 1)]
    b.rng.shuffle(spots)
    for x, y, z in spots[:2 + variant]:
        ore(b, x, y, z)
    b.lantern(-2, 1, -1, soul=True)
    b.column(3, 2, 1, 13 - 2 * variant, STAR_WALL, "minecraft:amethyst_block")
    return b


def etoiles_medium():
    b = Build("etoiles_medium_1", "etoiles", "medium", 3200, "BEARD")
    b.clear_disc(0, 0, 10)
    b.disc(0, 0, 0, 10, STAR_FLOOR)
    # cadran stellaire au sol
    for r, state in ((7, "minecraft:purple_concrete"), (4, "minecraft:cyan_concrete")):
        b.ring(0, 0, 0, r, state)
    for k in range(12):
        a = 2 * math.pi * k / 12
        b.put(round(5.5 * math.cos(a)), 0, round(5.5 * math.sin(a)), "minecraft:gold_block" if k % 3 == 0
              else "minecraft:crying_obsidian")
    for y in range(1, 15):
        b.ring(0, y, 0, 10, STAR_WALL)
    b.air(-2, 1, 8, 2, 4, 10)
    for k in range(8):
        a = 2 * math.pi * (k + 0.5) / 8
        x, z = round(9 * math.cos(a)), round(9 * math.sin(a))
        b.column(x, z, 1, 14, "minecraft:polished_blackstone_bricks", "minecraft:sea_lantern")
        b.air(round(10 * math.cos(a)), 6, round(10 * math.sin(a)), round(10 * math.cos(a)), 9,
              round(10 * math.sin(a)))
    dome(b, 0, 15, 0, 10, hole=0.3)
    # réserve de l'observatoire : énigme des « constellations » (leviers dans l'ordre des bougies)
    cx, cz, front = b.treasury(-3, -8, 3, -4, 5, "south", STAR_WALL, code=5)
    b.chest(cx, 1, cz - 1, "south")
    b.chest(-7, 1, 3, "east")
    # lunette au centre
    b.fill(-1, 1, 3, 1, 1, 3, "create:brass_casing")
    for i in range(1, 8):
        b.put(0, 1 + i, 3 - i // 2, "create:brass_casing")
    b.put(0, 9, -1, "minecraft:tinted_glass")
    b.sentinel(-5, 1, -1, "sapcaster")
    b.sentinel(5, 1, -1, "sapcaster")
    for x, y, z in ((-10, 2, 0), (-9, 3, 3), (9, 2, -2), (8, 1, -6), (6, 4, 8), (-7, 5, -7), (7, 7, 7),
                    (-2, 0, 7), (3, 0, 5)):
        ore(b, x, y, z)
    b.decay(-10, 11, -10, 10, 14, 10, 0.02, 0.06)
    return b


def etoiles_complex():
    b = Build("etoiles_complex_1", "etoiles", "complex", 3300, "BEARD")
    b.clear_disc(0, 0, 27)
    b.disc(0, 0, 0, 27, STAR_FLOOR)
    # arène sous la coupole, diamètre 25
    b.disc(0, 0, 0, 12, [("minecraft:polished_blackstone", 4), ("minecraft:deepslate_tiles", 2)])
    b.ring(0, 0, 0, 12, "minecraft:purple_concrete")
    b.ring(0, 0, 0, 8, "minecraft:cyan_concrete")
    for k in range(24):
        a = 2 * math.pi * k / 24
        b.put(round(10 * math.cos(a)), 0, round(10 * math.sin(a)), "minecraft:crying_obsidian")
    b.arena_core(0, 0)
    for y in range(1, 15):
        b.ring(0, y, 0, 20, STAR_WALL)
    b.air(-3, 1, 17, 3, 6, 21)
    for k in range(12):
        a = 2 * math.pi * (k + 0.5) / 12
        x, z = round(18 * math.cos(a)), round(18 * math.sin(a))
        b.column(x, z, 1, 14, "minecraft:polished_blackstone_bricks", "minecraft:sea_lantern")
        wx, wz = round(20 * math.cos(a)), round(20 * math.sin(a))
        b.air(wx, 6, wz, wx, 10, wz)
    dome(b, 0, 15, 0, 20, hole=0.42)
    # quatre tours d'angle
    for tx, tz in ((-18, -18), (18, -18), (-18, 18), (18, 18)):
        for y in range(1, 33 if tz < 0 else 27):
            b.ring(tx, y, tz, 4, STAR_WALL)
        top = 33 if tz < 0 else 27
        b.disc(tx, top, tz, 4, STAR_WALL)
        for h in range(1, 9):
            b.disc(tx, top + h, tz, max(0, 3 - h // 2), "minecraft:purple_stained_glass" if h % 2 else
                   "minecraft:deepslate_tiles")
        b.decay(tx - 4, top - 6, tz - 4, tx + 4, top + 8, tz + 4, 0.0, 0.02)
        b.air(tx - 1, 1, tz - 4 if tz > 0 else tz + 4, tx + 1, 3, tz - 4 if tz > 0 else tz + 4)
    # trésor nord derrière la porte à Sève
    cx, cz, front = b.treasury(-4, -19, 4, -14, 6, "south", STAR_WALL)
    b.chest(cx - 1, 1, cz, "south")
    b.chest(cx + 1, 1, cz, "south")
    b.chest(-18, 1, 18, "east")
    b.chest(18, 1, 18, "west")
    for x, z in ((-15, 0), (15, 0), (0, 15)):
        b.sentinel(x, 1, z, "sapcaster")
    b.sentinel(0, 10, 8, "drone", 4)
    b.sentinel(0, 1, -7, "colossus")
    # filon de Fusionite sous la brèche
    veins = [(18, 1, -6), (19, 2, -7), (17, 1, -8), (19, 1, -5), (16, 1, -10), (18, 3, -8), (15, 0, -9), (17, 0, -5),
             (19, 4, -6), (13, 0, -10), (14, 1, -12), (16, 2, -11), (20, 1, -4), (12, 0, -14), (11, 1, -15),
             (20, 5, -3)]
    for x, y, z in veins:
        ore(b, x, y, z)
    b.decay(-20, 9, -20, 20, 14, 20, 0.0, 0.03)
    return b


# ====================================================================================== sortie
def all_builds():
    return [
        seve_small(1), seve_small(2), seve_medium(), seve_complex(),
        engrenage_small(1), engrenage_small(2), engrenage_medium(), engrenage_complex(),
        etoiles_small(1), etoiles_small(2), etoiles_medium(), etoiles_complex(),
    ]


def schem_path(root, b):
    rank = b.nom.rsplit("_", 1)[1]
    return os.path.join(root, b.family, f"{b.size}_{rank}.schem")


def write_preview(b, assets, out, template):
    glb = os.path.join(out, b.nom + ".glb")
    faces, textures = rendu_lib.write_glb(glb, b.blocks, assets)
    reperes = []
    for m in b.markers:
        x, y, z = m["pos"]
        note = ", ".join(f"{k} = {v}" for k, v in m["data"].items())
        reperes.append(dict(bloc=m["type"] + (":" + m["data"]["kind"] if "kind" in m["data"] else ""),
                            x=x, y=y, z=z, note=note))
    with open(glb, "rb") as f:
        data = base64.b64encode(f.read()).decode()
    title = f"Ruine {b.family} ({b.size}) - {b.nom}"
    html = (template.replace("__GLB__", data).replace("__REPERES__", json.dumps(reperes, ensure_ascii=False))
            .replace("Aperçu du spawn — Le Seuil des Éveillés", title)
            .replace("<h1>Le Seuil des Éveillés</h1>", f"<h1>{title}</h1>")
            .replace("Spawn de l'overworld — 133 × 133 blocs, textures réelles du pack", "Textures réelles du pack")
            .replace("Chargement du spawn…", "Chargement de la Ruine…"))
    top = max(k[1] for k in b.blocks)
    low = min(k[1] for k in b.blocks)
    html = html.replace('min="-6" max="48" value="48"', f'min="{low}" max="{top}" value="{top}"') \
        .replace("v >= 48", f"v >= {top}")
    with open(os.path.join(out, b.nom + ".html"), "w", encoding="utf-8") as f:
        f.write(html)
    return faces


def main(argv):
    root = argv[0]
    assets = argv[1] if len(argv) > 2 else None
    out = argv[2] if len(argv) > 2 else None
    template = None
    if out:
        os.makedirs(out, exist_ok=True)
        with open(os.path.join(HERE, "..", "..", "spawn", "outils", "viewer_template.html"), encoding="utf-8") as f:
            template = f.read()
    reperes = {}
    for b in all_builds():
        path = schem_path(root, b)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        info = rendu_lib.write_schem(path, b.blocks, air_rule=b.air_rule,
                                     metadata={"Nom": b.nom, "SkyzerTerrain": b.terrain}, markers=b.markers)
        reperes[b.nom] = dict(taille=info["taille"], origine=info["origine"],
                              reperes=[dict(type=m["type"], pos=list(m["pos"]), data=m["data"]) for m in b.markers])
        line = f"{b.nom}: taille {info['taille']} origine {info['origine']}"
        if out:
            line += f" faces {write_preview(b, assets, out, template)}"
        print(line)
    with open(os.path.join(HERE, "..", "reperes_ruines.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(reperes, f, ensure_ascii=False, indent=1)
        f.write("\n")


if __name__ == "__main__":
    main(sys.argv[1:])
