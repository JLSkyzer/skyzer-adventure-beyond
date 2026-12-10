"""Chantier des Ruines skyzéennes : primitives de construction, ruine (érosion, gravats) et contrôles.

Repères : x, z centrés sur l'ancre, y = 0 = couche du sol. Les Ruines enterrées (Engrenage) sont posées « depth » blocs
sous la surface : la surface naturelle est alors à y = depth.
"""
import math
import random

AIR = "minecraft:air"
DIRS = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
OPPOSITE = {"north": "south", "south": "north", "west": "east", "east": "west"}
CLOCKWISE = {"north": "east", "east": "south", "south": "west", "west": "north"}
COUNTER = {v: k for k, v in CLOCKWISE.items()}
# ordre des leviers d'un socle : indices 1 à 6, comme LeverSequence côté Java (L = gauche, F = face, R = droite)
CODES = ["LFR", "LRF", "FLR", "FRL", "RLF", "RFL"]

#: blocs qu'un joueur traverse (le contrôle d'accessibilité les ignore)
PASSABLE = ("air", "carpet", "candle", "lantern", "vine", "azalea_flower", "fern", "grass", "torch", "rail",
            "pressure_plate", "lever", "sap_door", "water", "cobweb", "campfire_none", "spore_blossom", "lily_pad",
            "flower", "dandelion", "poppy", "allium", "bluet", "orchid", "mushroom", "petals", "sapling", "button")
#: blocs qui tombent sans support
GRAVITY = ("minecraft:gravel", "minecraft:sand", "minecraft:red_sand", "minecraft:anvil",
           "minecraft:chipped_anvil", "minecraft:damaged_anvil", "minecraft:suspicious_gravel")


def base_id(state):
    return state.split("[", 1)[0]


def props(state):
    if "[" not in state:
        return {}
    return dict(kv.split("=") for kv in state.split("[", 1)[1][:-1].split(","))


def state(name, **kw):
    name = name if ":" in name else "minecraft:" + name
    if not kw:
        return name
    return name + "[" + ",".join(f"{k}={str(v).lower()}" for k, v in sorted(kw.items())) + "]"


def stairs(name, facing, top=False):
    """facing = côté haut de la marche."""
    return state(name, facing=facing, half="top" if top else "bottom", shape="straight", waterlogged=False)


def slab(name, top=False):
    return state(name, type="top" if top else "bottom", waterlogged=False)


def log(name, axis="y"):
    return state(name, axis=axis)


def is_full(s):
    """Bloc plein au sens des supports (lianes, lanternes, bougies)."""
    n = base_id(s)
    return s != AIR and not any(k in n for k in (
        "stairs", "slab", "_wall", "fence", "bars", "pane", "carpet", "candle", "lantern", "vine", "chain", "trapdoor",
        "cluster", "_bud", "rail", "lever", "torch", "fern", "grass", "azalea", "rod", "water", "girder", "scaffolding",
        "ladder", "cogwheel", "shaft", "campfire", "cobweb", "lily", "plate", "lectern", "grindstone", "stonecutter",
        "anvil", "cauldron", "sap_door", "spore_blossom", "flower", "pot", "mushroom", "dripleaf")) or n in (
        "minecraft:grass_block", "minecraft:flowering_azalea_leaves", "minecraft:azalea_leaves")


def passable(s):
    if s is None or s == AIR:
        return True
    n = base_id(s).split(":", 1)[1]
    if n.endswith("_block") or n.endswith("leaves") or n == "chiseled_stone_bricks" or n in ("sea_lantern", "jack_o_lantern"):
        return False
    return any(k in n for k in PASSABLE)


class Build:
    """Un chantier : blocs, repères et emprise au sol (pour dégager le terrain)."""

    def __init__(self, nom, family, size, seed, terrain, surface=True, depth=0):
        self.nom, self.family, self.size, self.terrain, self.surface = nom, family, size, terrain, surface
        self.depth = depth
        self.rng = random.Random(seed)
        self.blocks = {}
        self.markers = []
        self.cleared = set()   # colonnes (x, z) dont l'air est posé au-dessus du sol

    # ------------------------------------------------------------------ primitives
    def put(self, x, y, z, s):
        self.blocks[(x, y, z)] = s if ":" in s.split("[")[0] else "minecraft:" + s

    def get(self, x, y, z):
        return self.blocks.get((x, y, z))

    def solid(self, x, y, z):
        s = self.blocks.get((x, y, z))
        return s is not None and s != AIR

    def free(self, x, y, z):
        return not self.solid(x, y, z)

    def drop(self, x, y, z):
        self.blocks.pop((x, y, z), None)

    def pick(self, mix):
        if isinstance(mix, str):
            return mix
        total = sum(w for _, w in mix)
        r = self.rng.uniform(0, total)
        for s, w in mix:
            r -= w
            if r <= 0:
                return s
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

    def ring_cells(self, cx, cz, r, width=1):
        out = []
        for x in range(cx - r - 1, cx + r + 2):
            for z in range(cz - r - 1, cz + r + 2):
                d = math.sqrt((x - cx) ** 2 + (z - cz) ** 2)
                if r - width + 0.5 <= d < r + 0.5:
                    out.append((x, z))
        out.sort(key=lambda c: math.atan2(c[1] - cz, c[0] - cx))
        return out

    def ring(self, cx, y, cz, r, mix, width=1):
        for x, z in self.ring_cells(cx, cz, r, width):
            self.put(x, y, z, self.pick(mix))

    def column(self, x, z, y0, height, mix, cap=None):
        for y in range(y0, y0 + height):
            self.put(x, y, z, self.pick(mix))
        if cap:
            self.put(x, y0 + height, z, cap)

    def line(self, p0, p1, mix):
        """Ligne 3D continue en 6-connexité (poutres, branches, haubans)."""
        x, y, z = p0
        self.put(x, y, z, self.pick(mix))
        n = max(abs(p1[0] - x), abs(p1[1] - y), abs(p1[2] - z))
        prev = p0
        for i in range(1, n + 1):
            t = i / n
            cur = tuple(round(a + (b - a) * t) for a, b in zip(p0, p1))
            c = list(prev)
            for axis in (1, 0, 2):
                if c[axis] != cur[axis]:
                    c[axis] = cur[axis]
                    self.put(c[0], c[1], c[2], self.pick(mix))
            prev = cur

    def trace(self, x0, z0, x1, z1, s, y=0):
        """Trait fin d'une incrustation au sol (les diagonales ne sont pas épaissies, contrairement à line)."""
        n = max(abs(x1 - x0), abs(z1 - z0), 1)
        for i in range(n + 1):
            self.put(round(x0 + (x1 - x0) * i / n), y, round(z0 + (z1 - z0) * i / n), s)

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

    # ------------------------------------------------------------------ ruine
    def profile(self, n, low, high, step=2, breaches=1, breach_low=1, closed=False):
        """Hauteurs d'un mur éboulé : marche aléatoire en dents de scie avec des brèches ; jamais de bloc en l'air."""
        h = self.rng.randint(low, high)
        out = []
        for _ in range(n):
            h = max(low, min(high, h + self.rng.randint(-step, step)))
            out.append(h)
        for _ in range(breaches):
            c = self.rng.randrange(n)
            w = self.rng.randint(1, max(1, n // 10))
            for i in range(c - w - 1, c + w + 2):
                j = i % n if closed else i
                if 0 <= j < n:
                    edge = abs(i - c) > w
                    out[j] = min(out[j], (low + breach_low) // 2 + 1 if edge else breach_low)
        return out

    def ruined_wall(self, cells, y0, heights, mix, cap=None, cap_chance=0.35):
        """Monte chaque colonne jusqu'à sa hauteur ; l'arête cassée reçoit parfois une marche ou une dalle."""
        for (x, z), h in zip(cells, heights):
            for y in range(y0, y0 + h):
                self.put(x, y, z, self.pick(mix))
            if cap and h > 0 and self.rng.random() < cap_chance:
                kind = self.rng.choice(cap)
                if kind.endswith("stairs"):
                    self.put(x, y0 + h, z, stairs(kind, self.rng.choice(list(DIRS))))
                elif kind.endswith("slab"):
                    self.put(x, y0 + h, z, slab(kind))
                else:
                    self.put(x, y0 + h, z, state(kind))

    def top_of(self, x, z, limit=60):
        for y in range(limit, -1, -1):
            if self.solid(x, y, z):
                return y
        return None

    def rubble(self, cx, cz, r, count, blocks, stairs_kinds=(), slab_kinds=(), max_y=3):
        """Éboulis posés sur ce qui existe : tas plus hauts au centre."""
        for _ in range(count):
            x = cx + int(round(self.rng.gauss(0, r / 2)))
            z = cz + int(round(self.rng.gauss(0, r / 2)))
            if max(abs(x - cx), abs(z - cz)) > r:
                continue
            y = 1
            while self.solid(x, y, z):
                y += 1
            if y > max_y or not self.solid(x, y - 1, z) or not is_full(self.get(x, y - 1, z)):
                continue
            roll = self.rng.random()
            if stairs_kinds and roll < 0.3:
                self.put(x, y, z, stairs(self.rng.choice(stairs_kinds), self.rng.choice(list(DIRS))))
            elif slab_kinds and roll < 0.55:
                self.put(x, y, z, slab(self.rng.choice(slab_kinds)))
            else:
                self.put(x, y, z, self.pick(blocks))

    # ------------------------------------------------------------------ décor
    def candle(self, x, y, z, count=1, lit=True):
        self.put(x, y, z, state("candle", candles=count, lit=lit, waterlogged=False))

    def lantern(self, x, y, z, soul=False, hanging=False):
        self.put(x, y, z, state("soul_lantern" if soul else "lantern", hanging=hanging, waterlogged=False))

    def chain(self, x, y0, z, y1, axis="y"):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            self.put(x, y, z, state("chain", axis=axis, waterlogged=False))

    def hang_lantern(self, x, y_top, z, length=1, soul=False):
        """Lanterne pendue sous le bloc (x, y_top, z) au bout d'une chaîne."""
        if length > 0:
            self.chain(x, y_top - 1, z, y_top - length)
        self.lantern(x, y_top - length - 1, z, soul=soul, hanging=True)

    def leaves(self, x, y, z, flowering=0.25):
        kind = "flowering_azalea_leaves" if self.rng.random() < flowering else "azalea_leaves"
        self.put(x, y, z, state(kind, distance=1, persistent=True, waterlogged=False))

    def blob(self, cx, cy, cz, rx, ry, density=0.9, flowering=0.2):
        for x in range(cx - rx, cx + rx + 1):
            for z in range(cz - rx, cz + rx + 1):
                for y in range(cy - ry, cy + ry + 1):
                    d = ((x - cx) / (rx + .3)) ** 2 + ((y - cy) / (ry + .3)) ** 2 + ((z - cz) / (rx + .3)) ** 2
                    if d <= 1 and not self.solid(x, y, z) and self.rng.random() < density + (d < 0.4):
                        self.leaves(x, y, z, flowering)

    def cave_vine(self, x, y_support, z, length):
        """Liane à baies pendue sous le bloc (x, y_support, z)."""
        cells = []
        for k in range(1, length + 1):
            if y_support - k < 1 or self.solid(x, y_support - k, z):
                break
            cells.append(y_support - k)
        for i, y in enumerate(cells):
            if i == len(cells) - 1:
                self.put(x, y, z, state("cave_vines", age=0, berries=self.rng.random() < 0.7))
            else:
                self.put(x, y, z, state("cave_vines_plant", berries=self.rng.random() < 0.15))

    def vines_on(self, positions, chance=0.25, length=3):
        """Lianes accrochées aux faces libres des blocs donnés."""
        for (x, y, z) in positions:
            if not self.solid(x, y, z) or not is_full(self.get(x, y, z)):
                continue
            for d, (dx, dz) in DIRS.items():
                vx, vz = x + dx, z + dz
                if self.solid(vx, y, vz) or self.rng.random() > chance:
                    continue
                face = OPPOSITE[d]
                kw = {f: f == face for f in ("east", "north", "south", "up", "west")}
                for k in range(self.rng.randint(1, length)):
                    if y - k < 1 or self.solid(vx, y - k, vz):
                        break
                    self.put(vx, y - k, vz, state("vine", **kw))

    def moss(self, cx, cz, r, chance):
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                s = self.get(x, 0, z)
                if s and s != AIR and is_full(s) and (x, 1, z) not in self.blocks and self.rng.random() < chance:
                    self.put(x, 1, z, "minecraft:moss_carpet")

    def sprinkle(self, cx, cz, r, count, plants, soil=("moss_block", "rooted_dirt", "dirt", "grass_block")):
        for _ in range(count):
            x, z = cx + self.rng.randint(-r, r), cz + self.rng.randint(-r, r)
            s = self.get(x, 0, z)
            if s and base_id(s).split(":")[1] in soil and (x, 1, z) not in self.blocks:
                self.put(x, 1, z, self.pick(plants))

    def cobweb(self, positions):
        for x, y, z in positions:
            if not self.solid(x, y, z):
                self.put(x, y, z, "minecraft:cobweb")

    # ------------------------------------------------------------------ pièces de jeu (à poser en dernier)
    def chest(self, x, y, z, facing, loot=None):
        """Repère de coffre : la case reste vide (le mod y pose le coffre et sa table)."""
        self.put(x, y, z, AIR)
        self.put(x, y + 1, z, AIR)
        below = self.get(x, y - 1, z)
        if below is None or below == AIR or not is_full(below):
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
                below = self.get(x + dx, y - 1, z + dz)
                if kind != "drone" and (below is None or below == AIR):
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
        for yy in range(1, y):
            self.put(x, yy, z, "minecraft:chiseled_stone_bricks")
        if code == 0:
            return
        faces = {"L": CLOCKWISE[facing], "F": facing, "R": COUNTER[facing]}
        for side, d in faces.items():
            dx, dz = DIRS[d]
            self.put(x + dx, y, z + dz, state("lever", face="wall", facing=d, powered=False))
            if not self.solid(x + dx, y - 2, z + dz):
                self.put(x + dx, y - 2, z + dz, "minecraft:chiseled_stone_bricks")
            self.candle(x + dx, y - 1, z + dz, CODES[code - 1].index(side) + 1)

    def vault(self, x0, z0, x1, z1, height, mix, trim, code=0):
        """Chambre close au sud par une porte à Sève : coque en ardoise renforcée cachée entre le parement intérieur
        et un parement extérieur de la famille. Renvoie (centre x, centre z)."""
        shell = "minecraft:reinforced_deepslate"
        self.walls(x0 - 1, 1, z0 - 1, x1 + 1, height + 1, z1 + 1, shell)
        self.fill(x0 - 1, height + 1, z0 - 1, x1 + 1, height + 1, z1 + 1, shell)
        self.walls(x0 - 2, 1, z0 - 2, x1 + 2, height + 1, z1 + 2, mix)
        self.fill(x0 - 2, height + 2, z0 - 2, x1 + 2, height + 2, z1 + 2, mix)
        self.fill(x0 - 2, 0, z0 - 2, x1 + 2, 0, z1 + 2, mix)
        self.walls(x0, 1, z0, x1, height, z1, mix)
        self.air(x0 + 1, 1, z0 + 1, x1 - 1, height, z1 - 1)
        cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
        for w in (z1, z1 + 1, z1 + 2):
            self.sap_door(cx, 1, w, "x")
        front = z1 + 2
        # encadrement du portail : piédroits, linteau et frise
        for y in range(1, 6):
            for x in (cx - 2, cx + 2):
                self.put(x, y, front, trim)
        for x in range(cx - 2, cx + 3):
            self.put(x, 5, front, trim)
        # corniche et angles marqués : le toit ne se lit plus comme un cube
        for x in range(x0 - 2, x1 + 3):
            for z in range(z0 - 2, z1 + 3):
                if x in (x0 - 2, x1 + 2) or z in (z0 - 2, z1 + 2):
                    self.put(x, height + 2, z, trim)
        for x in (x0 - 2, x1 + 2):
            for z in (z0 - 2, z1 + 2):
                self.column(x, z, 1, height + 3, trim)
        self.air(cx - 1, 1, front + 1, cx + 1, 3, front + 1)
        # le socle est à portée (3 blocs) de la porte, à côté du passage
        self.socket(cx + 3, 2, z1 + 3, "south", code)
        self.lantern(cx, height, cz, soul=True, hanging=True)
        return cx, cz

    # ------------------------------------------------------------------ finitions
    def connect(self):
        """Raccorde murets, barrières, barreaux, vitres et poutrelles (le monde les pose tels quels)."""
        def joins(kind, x, y, z):
            s = self.get(x, y, z)
            if s is None or s == AIR:
                return False
            n = base_id(s)
            if kind == "bars":
                return n.endswith("_wall") or n.endswith("bars") or n.endswith("pane") or is_full(s)
            if kind == "fence":
                return "fence" in n or is_full(s)
            if kind == "girder":
                return "girder" in n or is_full(s)
            return n.endswith("_wall") or n.endswith("bars") or n.endswith("pane") or is_full(s)

        for (x, y, z), s in list(self.blocks.items()):
            n = base_id(s)
            if n.endswith("_wall"):
                kind = "wall"
            elif n.endswith("bars") or n.endswith("pane"):
                kind = "bars"
            elif n.endswith("_fence"):
                kind = "fence"
            elif n.endswith("girder"):
                kind = "girder"
            else:
                continue
            side = {d: joins(kind, x + dx, y, z + dz) for d, (dx, dz) in DIRS.items()}
            if kind == "wall":
                above = self.get(x, y + 1, z)
                tall = bool(above and above != AIR and (is_full(above) or base_id(above).endswith("_wall")))
                straight = (side["north"] and side["south"] and not side["east"] and not side["west"]) or \
                           (side["east"] and side["west"] and not side["north"] and not side["south"])
                kw = {d: ("tall" if tall else "low") if v else "none" for d, v in side.items()}
                self.blocks[(x, y, z)] = state(n, up=not straight or tall, waterlogged=False, **kw)
            elif kind == "girder":
                along_x, along_z = side["east"] or side["west"], side["north"] or side["south"]
                self.blocks[(x, y, z)] = state(n, x=along_x, z=along_z, top=self.solid(x, y + 1, z),
                                               bottom=self.solid(x, y - 1, z), axis="x" if along_x else "z",
                                               waterlogged=False)
            else:
                self.blocks[(x, y, z)] = state(n, waterlogged=False, **side)

    def _grounded(self, x, y, z):
        """Case posée contre le terrain naturel (case non écrite sous la surface) ou dans le sol de la Ruine."""
        if y <= 0:
            return True
        if not self.surface and y <= self.depth:
            return any((x + dx, y + dy, z + dz) not in self.blocks
                       for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))
        return False

    def prune(self):
        """Retire ce qui flotte (érosion) puis les décors sans support."""
        n6 = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
        solids = {k for k, s in self.blocks.items() if s != AIR}
        seen = {k for k in solids if self._grounded(*k)}
        queue = list(seen)
        while queue:
            x, y, z = queue.pop()
            for dx, dy, dz in n6:
                k = (x + dx, y + dy, z + dz)
                if k in solids and k not in seen:
                    seen.add(k)
                    queue.append(k)
        keep_doors = ("sap_socket", "sap_door", "lever", "reinforced")
        lost = [k for k in solids - seen]
        for k in lost:
            assert not any(w in self.blocks[k] for w in keep_doors), f"{self.nom} : pièce de jeu en l'air {k}"
            del self.blocks[k]
        removed = len(lost)
        changed = True
        while changed:
            changed = False
            for (x, y, z), s in list(self.blocks.items()):
                if s != AIR and not self._supported(x, y, z, s):
                    del self.blocks[(x, y, z)]
                    changed = True
        return removed

    def _supported(self, x, y, z, s):
        n, p = base_id(s), props(s)

        def full(dx, dy, dz):
            k = (x + dx, y + dy, z + dz)
            o = self.blocks.get(k)
            if o is None:
                return k[1] <= (0 if self.surface else self.depth)   # terrain naturel
            return o != AIR and is_full(o)

        def anything(dx, dy, dz):
            return self.solid(x + dx, y + dy, z + dz) or full(dx, dy, dz)

        def top_ok():
            o = self.blocks.get((x, y - 1, z))
            if o is None:
                return full(0, -1, 0)
            return o != AIR and (is_full(o) or "type=top" in o or "half=top" in o or "leaves" in o)

        if n in GRAVITY:
            return top_ok()
        if n.endswith("candle") or n.endswith("carpet") or n.endswith("pressure_plate") or n.endswith("rail"):
            return top_ok()
        if n.endswith("lantern") and n != "minecraft:sea_lantern" and n != "minecraft:jack_o_lantern":
            if p.get("hanging") == "true":
                above = self.get(x, y + 1, z)
                return bool(above and above != AIR)
            return anything(0, -1, 0)
        if n.endswith("campfire"):
            return anything(0, -1, 0)
        if n == "minecraft:vine":
            for d, (dx, dz) in DIRS.items():
                if p.get(d) == "true" and full(dx, 0, dz):
                    return True
            above = self.get(x, y + 1, z)
            return bool(above and base_id(above) == "minecraft:vine")
        if n.startswith("minecraft:cave_vines"):
            above = self.get(x, y + 1, z)
            return bool(above and above != AIR)
        if n in ("minecraft:fern", "minecraft:grass", "minecraft:azalea", "minecraft:flowering_azalea") \
                or n.endswith("mushroom") or n.endswith("flower") or n in ("minecraft:allium", "minecraft:poppy"):
            o = self.blocks.get((x, y - 1, z))
            return o is not None and base_id(o).split(":")[1] in ("moss_block", "rooted_dirt", "dirt", "grass_block",
                                                                  "coarse_dirt", "podzol", "mud")
        if n == "minecraft:lily_pad":
            o = self.blocks.get((x, y - 1, z))
            return o is not None and base_id(o) == "minecraft:water"
        return True

    def finish(self):
        self.prune()
        self.connect()
        return self

    # ------------------------------------------------------------------ contrôles
    def reachable(self, margin=3):
        """Cases (pieds) atteignables à pied depuis l'extérieur, portes à Sève ouvertes : saut d'un bloc, chute de
        trois, échelles."""
        xs = [k[0] for k in self.blocks]
        zs = [k[2] for k in self.blocks]
        top = max(k[1] for k in self.blocks) + 3
        x0, x1, z0, z1 = min(xs) - margin, max(xs) + margin, min(zs) - margin, max(zs) + margin
        ground = 0 if self.surface else self.depth

        def cell(x, y, z):
            s = self.blocks.get((x, y, z))
            if s is None:
                return "minecraft:stone" if y <= ground else AIR
            return s

        def open_(x, y, z):
            return passable(cell(x, y, z))

        def climb(x, y, z):
            s = cell(x, y, z)
            return "ladder" in s or "scaffolding" in s or "vine" in s or "water" in s

        def stand(x, y, z):
            if not (open_(x, y, z) or climb(x, y, z)) or not (open_(x, y + 1, z) or climb(x, y + 1, z)):
                return False
            b = cell(x, y - 1, z)
            return climb(x, y, z) or not passable(b) or "sap_door" in b

        start = [(x, ground + 1, z) for x in (x0, x1) for z in range(z0, z1 + 1)]
        start += [(x, ground + 1, z) for z in (z0, z1) for x in range(x0, x1 + 1)]
        seen = {c for c in start if stand(*c)}
        queue = list(seen)
        while queue:
            x, y, z = queue.pop()
            moves = []
            for dx, dz in DIRS.values():
                nx, nz = x + dx, z + dz
                if not (x0 <= nx <= x1 and z0 <= nz <= z1):
                    continue
                if y + 1 <= top and open_(x, y + 2, z) and stand(nx, y + 1, nz):
                    moves.append((nx, y + 1, nz))
                if open_(nx, y + 1, nz):
                    for fall in range(0, 4):
                        if not (open_(nx, y - fall, nz) or climb(nx, y - fall, nz)):
                            break
                        if stand(nx, y - fall, nz):
                            moves.append((nx, y - fall, nz))
                            break
            if climb(x, y, z) or climb(x, y - 1, z):
                for ny in (y + 1, y - 1):
                    if stand(x, ny, z):
                        moves.append((x, ny, z))
            for m in moves:
                if m not in seen:
                    seen.add(m)
                    queue.append(m)
        return seen

    def check(self):
        """Contrôles de jeu : coffres, socles et cœurs accessibles ; Sentinelles à l'air libre ; arène dégagée."""
        seen = self.reachable()

        def near(x, y, z, r=1):
            return any((x + dx, y + dy, z + dz) in seen for dx in range(-r, r + 1) for dz in range(-r, r + 1)
                       for dy in (-1, 0, 1))

        problems = []
        for m in self.markers:
            x, y, z = m["pos"]
            if m["type"] == "loot_chest" and not near(x, y, z, 2):
                problems.append(f"coffre inaccessible {m['pos']}")
            if m["type"] == "sentinel" and m["data"]["kind"] != "drone":
                if not near(x, y, z, 2):
                    problems.append(f"Sentinelle enfermée {m['pos']}")
                if self.solid(x, y, z) or self.solid(x, y + 1, z):
                    problems.append(f"Sentinelle dans un bloc {m['pos']}")
            if m["type"] == "arena_core":
                if not near(x, 1, z, 3):
                    problems.append("cœur d'arène inaccessible")
                for (bx, by, bz), s in self.blocks.items():
                    if 1 <= by <= 8 and (bx - x) ** 2 + (bz - z) ** 2 <= 121 and not passable(s):
                        problems.append(f"arène encombrée {(bx, by, bz)} {s}")
                        break
        for k, s in self.blocks.items():
            if "sap_socket" in s and not near(*k, 2):
                problems.append(f"socle inaccessible {k}")
        return problems
