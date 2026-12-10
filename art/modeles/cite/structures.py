"""Les huit structures de la Cité Figée : voxels, repères et .schem (art/modeles/cite/schem/city).

Repère du générateur = repère du monde relatif à l'ancre du quartier : (0, 0, 0) est la case centrale au niveau
du dessus de l'île (y = 100 en jeu) ; on marche à y = 1. Les cases non écrites gardent le terrain.
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "structures/outils_communs"))

import rendu_lib  # noqa: E402

M = "skyzer_beyond:"
V = "minecraft:"
AIR = V + "air"
TABLE = M + "chests/city_ruin"

STONE, POLI, BRIQUE = M + "skyzer_stone", M + "polished_skyzer_stone", M + "skyzer_bricks"
FENDUE, SCULPTE = M + "cracked_skyzer_bricks", M + "chiseled_skyzer_stone"
ESCALIER, DALLE, MUR = M + "skyzer_brick_stairs", M + "skyzer_brick_slab", M + "skyzer_brick_wall"
GIVRE, VERRE, VITRE = M + "eternal_frost", M + "fusion_glass", M + "fusion_glass_pane"
HERBE, FOUGERE, FLEUR = M + "crystal_grass", M + "crystal_fern", M + "frozen_bloom"
CRISTAL = M + "memory_crystal_cluster[facing=up,waterlogged=false]"
LAMPE = M + "city_lamp[lit=false]"
NEIGE, NEIGE_C, GLACE = V + "snow_block", V + "snow", V + "packed_ice"
GLACE_BLEUE, BARREAUX, CHAINE = V + "blue_ice", V + "iron_bars", V + "chain[axis=y,waterlogged=false]"
LUTRIN = V + "lectern[facing=south,has_book=false,powered=false]"
ENCLUME = V + "anvil[facing=east]"
BIBLIO = V + "bookshelf"
ETABLI, FOURNEAU = V + "smithing_table", V + "blast_furnace[facing=south,lit=false]"
LANTERNE = V + "soul_lantern[hanging=true,waterlogged=false]"
TONNEAU = V + "barrel[facing=up,open=false]"
LAINE_AUBE, LAINE_BLANCHE = V + "orange_wool", V + "white_wool"
LAINE_CIEL, LAINE_VIOLETTE = V + "cyan_wool", V + "purple_wool"
CUIVRE, CUIVRE_LISSE = V + "waxed_cut_copper", V + "waxed_copper_block"
# accents des maisons et des ruines : pierre claire (chaînages), bois brun (charpente), cuivre bleu-vert (toits)
CALCITE = V + "calcite"
TOIT = V + "waxed_oxidized_cut_copper"


def poutre(axe):
    return f"{V}stripped_spruce_log[axis={axe}]"


def toit_escalier(facing, half="bottom"):
    return f"{TOIT}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def toit_dalle(haut=False):
    return f"{TOIT}_slab[type={'top' if haut else 'bottom'},waterlogged=false]"


def bois_dalle(haut=False):
    return f"{V}spruce_slab[type={'top' if haut else 'bottom'},waterlogged=false]"


def chaise(facing):
    return f"{V}spruce_stairs[facing={facing},half=bottom,shape=straight,waterlogged=false]"


def tapis(couleur):
    return f"{V}{couleur}_carpet"

DIRS = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}


def escalier(facing, half="bottom"):
    return f"{ESCALIER}[facing={facing},half={half},shape=straight,waterlogged=false]"


def dalle(haut=False):
    return f"{DALLE}[type={'top' if haut else 'bottom'},waterlogged=false]"


def neige(n):
    return f"{NEIGE_C}[layers={n}]"


def base(state):
    return state.split("[")[0]


class Chantier:
    def __init__(self, seed):
        self.blocks = {}
        self.markers = []
        self.rng = np.random.default_rng(seed)

    def set(self, x, y, z, state):
        self.blocks[(int(x), int(y), int(z))] = state

    def get(self, x, y, z):
        return self.blocks.get((x, y, z))

    def libre(self, x, y, z):
        return self.blocks.get((x, y, z), AIR) == AIR

    def box(self, x0, y0, z0, x1, y1, z1, state):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, state)

    def vide(self, x0, y0, z0, x1, y1, z1):
        self.box(x0, y0, z0, x1, y1, z1, AIR)

    def disque(self, y, r, state, r0=-1.0, cx=0, cz=0):
        n = int(r) + 1
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                d = math.hypot(x, z)
                if r0 < d <= r + .35:
                    self.set(cx + x, y, cz + z, state() if callable(state) else state)

    def degager(self, r, haut, cx=0, cz=0):
        """Air au-dessus d'une place : le relief et la neige de l'île ne l'envahissent pas."""
        n = int(r) + 1
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                if math.hypot(x, z) <= r + .35:
                    for y in range(1, haut + 1):
                        self.blocks.setdefault((cx + x, y, cz + z), AIR)

    def pave(self, *choix):
        """Tirage pondéré (état, poids)."""
        etats, poids = zip(*choix)
        p = np.array(poids, float)
        return etats[int(self.rng.choice(len(etats), p=p / p.sum()))]

    def colonne(self, x, z, h, state=BRIQUE, socle=True, chapiteau=True):
        self.box(x, 1, z, x, h, z, state)
        if socle:
            for f, (dx, dz) in DIRS.items():
                if self.libre(x + dx, 1, z + dz):
                    self.set(x + dx, 1, z + dz, escalier(_oppose(f)))
        if chapiteau:
            for f, (dx, dz) in DIRS.items():
                if self.libre(x + dx, h, z + dz):
                    self.set(x + dx, h, z + dz, escalier(_oppose(f), "top"))

    def lampadaire(self, x, z, h=4, y=1):
        self.set(x, y, z, SCULPTE)
        self.box(x, y + 1, z, x, y + h - 1, z, MUR)
        self.set(x, y + h, z, LAMPE)
        self.set(x, y + h + 1, z, dalle())

    def cristaux(self, n, r, cx=0, cz=0, r0=0):
        poses = 0
        for _ in range(n * 6):
            if poses >= n:
                break
            a, d = self.rng.random() * math.tau, r0 + self.rng.random() * (r - r0)
            x, z = cx + int(round(math.cos(a) * d)), cz + int(round(math.sin(a) * d))
            if self.libre(x, 1, z) and base(self.get(x, 0, z) or AIR) in (STONE, POLI, BRIQUE, FENDUE, NEIGE):
                self.set(x, 1, z, CRISTAL)
                poses += 1

    def enneiger(self, part, r, cx=0, cz=0):
        """Congères : nappes de neige groupées (bruit basse fréquence), seulement à ciel ouvert."""
        n = int(r) + 1
        pas = 7
        grille = self.rng.random((2 * n // pas + 3, 2 * n // pas + 3))
        couvert = {(x, z) for (x, y, z), s in self.blocks.items() if y > 1 and s != AIR}
        cases = []
        for x in range(cx - n, cx + n + 1):
            for z in range(cz - n, cz + n + 1):
                if math.hypot(x - cx, z - cz) > r or (x, z) in couvert or not self.libre(x, 1, z):
                    continue
                if base(self.get(x, 0, z) or AIR) not in (STONE, POLI, BRIQUE, FENDUE, NEIGE):
                    continue
                u, v = (x - cx + n) / pas, (z - cz + n) / pas
                i, k = int(u), int(v)
                a, b = u - i, v - k
                bruit = (grille[i, k] * (1 - a) + grille[i + 1, k] * a) * (1 - b) \
                    + (grille[i, k + 1] * (1 - a) + grille[i + 1, k + 1] * a) * b
                cases.append((bruit + .08 * self.rng.random(), x, z))
        cases.sort(reverse=True)
        for rang, (_, x, z) in enumerate(cases[:int(len(cases) * part)]):
            self.set(x, 1, z, neige(2 if rang < len(cases) * part * .25 else 1))

    def stalactites(self, part, ymin=4):
        for (x, y, z), s in list(self.blocks.items()):
            if y >= ymin and base(s) in (BRIQUE, POLI, DALLE, FENDUE) and self.libre(x, y - 1, z) \
                    and (x, y - 1, z) in self.blocks and self.rng.random() < part:
                self.set(x, y - 1, z, GIVRE)
                if self.rng.random() < .3 and self.libre(x, y - 2, z):
                    self.set(x, y - 2, z, VITRE)

    def coffre(self, x, z, face, y=1):
        self.set(x, y, z, f"{V}chest[facing={face},type=single,waterlogged=false]")
        self.markers.append(dict(type="loot_chest", pos=(x, y, z), data={"table": TABLE, "facing": face}))

    def point(self, kind, x, y, z):
        self.markers.append(dict(type="city_point", pos=(x, y, z), data={"kind": kind}))

    def raccorder(self):
        """Raccords des murets, des vitres et des barreaux (le lecteur de schéma pose les états tels quels)."""
        lies = {MUR, VITRE, BARREAUX}
        pleins = {STONE, POLI, BRIQUE, FENDUE, SCULPTE, GIVRE, VERRE, NEIGE, GLACE, GLACE_BLEUE, LAMPE.split("[")[0],
                  CALCITE, TOIT, base(poutre("x"))}
        for (x, y, z), s in list(self.blocks.items()):
            bid = base(s)
            if bid not in lies:
                continue
            cotes = {f: base(self.get(x + dx, y, z + dz) or AIR) in lies | pleins for f, (dx, dz) in DIRS.items()}
            if bid == MUR:
                droit = (cotes["north"] and cotes["south"] and not cotes["east"] and not cotes["west"]) or \
                        (cotes["east"] and cotes["west"] and not cotes["north"] and not cotes["south"])
                up = not droit or not self.libre(x, y + 1, z)
                props = {f: ("low" if v else "none") for f, v in cotes.items()}
                self.set(x, y, z, f"{MUR}[east={props['east']},north={props['north']},south={props['south']},"
                                  f"up={'true' if up else 'false'},waterlogged=false,west={props['west']}]")
            else:
                p = {f: "true" if v else "false" for f, v in cotes.items()}
                self.set(x, y, z, f"{bid}[east={p['east']},north={p['north']},south={p['south']},waterlogged=false,"
                                  f"west={p['west']}]")


def _oppose(f):
    return {"north": "south", "south": "north", "west": "east", "east": "west"}[f]


def _sol_ville(c, r, accent_rayons=(), lignes=True):
    """Parvis : pierre polie, anneaux de briques, quatre voies et leurs filets sculptés."""
    n = int(r) + 1
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = math.hypot(x, z)
            if d > r + .35:
                continue
            s = POLI
            if d > r - 2:
                s = BRIQUE
            elif any(abs(d - a) < .6 for a in accent_rayons):
                s = SCULPTE if (x + z) % 4 == 0 else BRIQUE
            elif lignes and (abs(x) <= 3 or abs(z) <= 3):
                s = BRIQUE if max(abs(x) if abs(x) <= 3 else 0, abs(z) if abs(z) <= 3 else 0) == 3 else POLI
            elif c.rng.random() < .09:
                s = c.pave((STONE, 3), (FENDUE, 1))
            c.set(x, 0, z, s)
            c.set(x, -1, z, STONE)


def _phare(c, quartier):
    c.disque(1, 2.2, dalle())
    c.box(-1, 1, -1, 1, 1, 1, SCULPTE)
    c.set(0, 2, 0, f"{M}quarter_beacon[quarter={quartier}]")
    for x, z in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        c.box(x, 1, z, x, 2, z, MUR)
        c.set(x, 3, z, LAMPE)


def _muraille(c, r, h, portes=True, ruine=.25):
    """Garde-corps crénelé au bord du parvis, ouvert aux quatre ponts."""
    pas = int(2 * math.pi * r * 2)
    vus = set()
    for i in range(pas):
        a = i / pas * math.tau
        x, z = int(round(math.cos(a) * r)), int(round(math.sin(a) * r))
        if (x, z) in vus or (portes and (abs(x) <= 5 or abs(z) <= 5)):
            continue
        vus.add((x, z))
        if c.rng.random() < ruine:
            if c.rng.random() < .5:
                c.set(x, 1, z, FENDUE)
            continue
        c.box(x, 1, z, x, h - 1, z, BRIQUE)
        c.set(x, h, z, MUR if len(vus) % 3 else BRIQUE)


def _porte_monumentale(c, axe, signe, r, h):
    """Deux pylônes et un linteau au débouché d'un pont."""
    def p(a, y, b, s):
        x, z = (a, signe * b) if axe == "z" else (signe * b, a)
        c.set(x, y, z, s)

    for s in (-1, 1):
        for a in range(5, 9):
            for b in range(r - 2, r + 1):
                for y in range(1, h + 1 - (a - 5) * 2):
                    p(s * a, y, b, SCULPTE if y in (1, h - 4) else BRIQUE)
        p(s * 5, h + 1, r - 1, MUR)
        p(s * 5, h + 2, r - 1, LAMPE)
        for y in range(3, h - 2):
            p(s * 6, y, r + 1 if y % 4 == 0 else r, VERRE if y % 4 else SCULPTE)
    for a in range(-4, 5):
        for y in (h - 2, h - 1):
            p(a, y, r - 1, BRIQUE if abs(a) > 1 else SCULPTE)
        if abs(a) == 4:
            p(a, h - 3, r - 1, GIVRE)
        if a % 2 == 0:
            p(a, h - 3, r - 1, GIVRE if abs(a) < 4 else BRIQUE)
        p(a, h, r - 1, dalle())


def _tour(c, cx, cz, rayon, h, fleche=True):
    """Tour ronde à baies de verre de fusion, corniches et flèche."""
    c.disque(0, rayon + 1, BRIQUE, cx=cx, cz=cz)
    for y in range(1, h + 1):
        r = rayon if y < h * .7 else rayon - 1
        c.disque(y, r, BRIQUE if y % 9 else SCULPTE, r0=r - 1, cx=cx, cz=cz)
        c.disque(y, r - 1, AIR, cx=cx, cz=cz)
        if y % 9 == 0:
            c.disque(y, r + 1, dalle(True), r0=r, cx=cx, cz=cz)
            c.disque(y, r - 1, POLI, cx=cx, cz=cz)
        if 2 <= y % 9 <= 6:
            for dx, dz in ((r, 0), (-r, 0), (0, r), (0, -r)):
                c.set(cx + dx, y, cz + dz, VERRE)
    for dx, dz in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        d = int(round((rayon - 1) * .72))
        c.set(cx + dx * d, h + 1, cz + dz * d, LAMPE if (dx, dz) == (1, 1) else MUR)
    c.vide(cx - 1, 1, cz + (rayon - 1 if cz < 0 else -rayon), cx + 1, 3, cz + (rayon if cz < 0 else -rayon + 1))
    if fleche:
        r = rayon - 1
        y = h + 1
        while r >= 1:
            for k in range(3):
                c.disque(y + k, r, BRIQUE if k else SCULPTE, r0=r - 1, cx=cx, cz=cz)
            c.disque(y + 3, r, neige(1), r0=r - 1, cx=cx, cz=cz)
            y += 3
            r -= 1
        c.box(cx, y, cz, cx, y + 3, cz, MUR)
        c.set(cx, y + 4, cz, VERRE)
        c.set(cx, y + 5, cz, CRISTAL)


# ------------------------------------------------------------------ Palais

def palais():
    c = Chantier(101)
    _sol_ville(c, 47, accent_rayons=(11, 22, 34))
    c.degager(47, 6)
    for x in range(-22, 23):
        for z in range(-22, 23):
            d = math.hypot(x, z)
            if d > 21.4:
                continue
            a = math.atan2(z, x) / math.tau * 16
            rayon = abs(a - round(a)) * math.tau / 16 * d < .75
            if any(abs(d - r) < .75 for r in (9, 15, 21)):
                s = SCULPTE
            elif rayon and d > 9:
                s = POLI
            else:
                s = STONE if 9 < d < 15 else BRIQUE
            c.set(x, 0, z, s)
    _muraille(c, 46, 4)
    for axe in ("x", "z"):
        for s in (-1, 1):
            _porte_monumentale(c, axe, s, 46, 14)
    for sx in (-1, 1):
        for sz in (-1, 1):
            _tour(c, sx * 28, sz * 28, 6, 27 if sz < 0 else 21)
            for i, (x, z) in enumerate(((sx * 17, sz * 40), (sx * 40, sz * 17), (sx * 9, sz * 38), (sx * 38, sz * 9))):
                c.lampadaire(x, z, 5 if i < 2 else 4)
    # rotonde : colonnade du combat, en partie effondrée, et nervures d'une coupole brisée
    for k in range(16):
        a = (k + .5) / 16 * math.tau
        x, z = int(round(math.cos(a) * 22)), int(round(math.sin(a) * 22))
        brisee = k in (2, 7, 12)
        h = 7 + k % 3 * 2 if brisee else 17
        c.colonne(x, z, h, BRIQUE, chapiteau=not brisee)
        c.set(x, min(h, 9), z, SCULPTE)
        if brisee:
            c.set(x, h + 1, z, escalier("south"))
            for j in range(1, 5):          # fût couché
                xx, zz = int(round(math.cos(a) * (22 - j - 1))), int(round(math.sin(a) * (22 - j - 1)))
                c.set(xx, 1, zz, BRIQUE if j < 4 else FENDUE)
        else:
            c.set(x, h + 1, z, SCULPTE)
            portee = 11 if k % 4 in (0, 1) else 7
            for j in range(1, portee):
                rr = 22 - j * 1.25
                y = int(round(18 + 17 * math.sin(j / 11 * math.pi / 2)))
                xx, zz = int(round(math.cos(a) * rr)), int(round(math.sin(a) * rr))
                c.set(xx, y, zz, BRIQUE)
                c.set(xx, y - 1, zz, BRIQUE if j < portee - 2 else GIVRE)
    c.disque(18, 22.6, BRIQUE, r0=21.2)
    c.disque(19, 22.8, dalle(), r0=21)
    # anneau suspendu : la coupole arrêtée au moment de tomber
    for i in range(130):
        a, d = c.rng.random() * math.tau, 3 + c.rng.random() * 9
        y = int(29 + c.rng.random() * 10)
        x, z = int(round(math.cos(a) * d)), int(round(math.sin(a) * d))
        c.set(x, y, z, c.pave((BRIQUE, 4), (VERRE, 3), (dalle(), 2), (GIVRE, 1)))
    # estrade et autel de la Rupture
    c.disque(1, 5.5, dalle())
    c.disque(1, 3.5, SCULPTE)
    c.disque(1, 2.2, POLI)
    c.set(0, 2, 0, M + "rupture_altar")
    for x, z in ((-4, 0), (4, 0), (0, 4), (0, -4)):
        c.set(x, 2, z, CRISTAL)
    for x, z in ((-6, -6), (6, -6), (-6, 6), (6, 6)):
        c.box(x, 1, z, x, 6, z, MUR)
        c.set(x, 7, z, LAMPE)
        c.set(x, 8, z, VERRE)
    c.point("boss", 0, 1, -9)
    _sanctuaire(c)
    c.cristaux(46, 44, r0=25)
    c.enneiger(.12, 44, 0, 0)
    c.stalactites(.07, 8)
    c.degager(21, 14)
    c.raccorder()
    return c


def _sanctuaire(c):
    """Le sanctuaire de l'Écho au nord : façade à pignon, porte scellée au sud, salle de 11 × 7 × 11."""
    zd = -27                                   # la porte ; la salle est au nord (z < zd)
    c.box(-10, 0, -40, 10, 0, zd + 1, SCULPTE)
    c.box(-9, 0, -39, 9, 0, zd - 1, POLI)
    # coque
    c.box(-8, 1, zd - 12, 8, 11, zd, BRIQUE)
    c.vide(-5, 1, zd - 11, 5, 7, zd - 1)
    # vitraux de la salle, sur trois côtés
    for z in range(zd - 9, zd - 2, 3):
        for x in (-8, -7, -6, 6, 7, 8):
            c.box(x, 3, z, x, 6, z, VERRE if abs(x) in (6, 8) else AIR)
    for x in (-3, 0, 3):
        c.box(x, 3, zd - 12, x, 6, zd - 12, VERRE)
    # pignon en gradins et contreforts
    for k in range(8):
        c.box(-8 + k, 12 + k, zd - 12, 8 - k, 12 + k, zd, BRIQUE)
        c.set(-8 + k, 12 + k, zd, escalier("east"))
        c.set(8 - k, 12 + k, zd, escalier("west"))
    c.set(0, 20, zd, CRISTAL)
    for x in (-9, 9):
        for z in (zd, zd - 6, zd - 12):
            c.box(x, 1, z, x, 9, z, POLI)
            c.set(x, 10, z, escalier("east" if x < 0 else "west"))
    # façade : rosace, filets et porte
    for x in range(-4, 5):
        for y in range(10, 18):
            d = math.hypot(x, y - 13.5)
            if d <= 3.6:
                c.set(x, y, zd, SCULPTE if d > 2.7 else VERRE)
    c.set(0, 13, zd, CRISTAL.replace("facing=up", "facing=south"))
    for x in (-4, 4):
        c.box(x, 1, zd + 1, x, 8, zd + 1, POLI)
        c.set(x, 9, zd + 1, LAMPE)
    c.box(-2, 1, zd, 2, 5, zd, SCULPTE)
    c.box(-1, 1, zd, 1, 3, zd, M + "sanctum_door")
    for x in (-1, 0, 1):
        c.set(x, 5, zd + 1, escalier("north", "top"))
        c.set(x, 1, zd + 1, AIR)
        c.set(x, 0, zd + 1, SCULPTE)
    # intérieur : le coffre vide, le pupitre de la dernière note, les cristaux qui gardent la voix
    c.set(0, 1, zd - 10, f"{V}chest[facing=south,type=single,waterlogged=false]")
    c.set(0, 1, zd - 8, LUTRIN)
    for x in (-4, 4):
        for z in (zd - 10, zd - 6, zd - 2):
            c.set(x, 1, z, SCULPTE)
            c.set(x, 2, z, CRISTAL)
    for x in (-5, 5):
        c.box(x, 1, zd - 11, x, 7, zd - 11, POLI)
        c.set(x, 7, zd - 6, LAMPE)
    for z in range(zd - 10, zd):
        c.set(0, 0, z, SCULPTE)
        c.set(-1, 0, z, BRIQUE)
        c.set(1, 0, z, BRIQUE)
    for z in range(zd - 9, zd - 2, 3):
        for x in (-5, 5):
            c.box(x, 1, z, x, 2, z + 1, BIBLIO)
            c.set(x, 3, z, dalle())
    for x, z in ((-3, zd - 11), (3, zd - 11), (-2, zd - 11)):
        c.set(x, 1, z, TONNEAU)
    for x in (-2, 2):
        c.set(x, 1, zd - 8, escalier("north"))
    for x in (-2, 2):
        c.set(x, 7, zd - 9, LANTERNE)
        c.set(x, 7, zd - 3, LANTERNE)
    c.point("sanctum", 0, 1, zd - 3)


# ------------------------------------------------------------------ Marché

def _etal(c, x, z, face, teinte, toile):
    """Étal figé : comptoir, quatre perches, auvent rayé en pente, marchandises."""
    dx, dz = DIRS[face]
    lx, lz = (1, 0) if dz else (0, 1)             # axe du comptoir
    for u in (-2, 2):
        for v, h in ((1, 2), (-1, 3)):
            px, pz = x + lx * u + dx * v, z + lz * u + dz * v
            c.box(px, 1, pz, px, h, pz, MUR)
    for u in range(-2, 3):
        c.set(x + lx * u + dx, 1, z + lz * u + dz, bois_dalle(True))
        if u % 2 == 0:
            c.set(x + lx * u + dx, 2, z + lz * u + dz, teinte)
        for v, y in ((2, 3), (1, 3), (0, 4), (-1, 4)):
            c.set(x + lx * u + dx * v, y, z + lz * u + dz * v, toile if u % 2 == 0 else LAINE_BLANCHE)
    c.set(x - dx + lx, 1, z - dz + lz, TONNEAU)
    c.set(x - dx - lx, 1, z - dz - lz, BIBLIO)
    c.set(x + lx * 3, 1, z + lz * 3, TONNEAU)


def _facade(c, cote, longueur, recul, h):
    """Front de maisons à arcades bordant la place."""
    def p(u, v, y, s):
        x, z = {"north": (u, -recul + v), "south": (-u, recul - v),
                "west": (-recul + v, -u), "east": (recul - v, u)}[cote]
        c.set(x, y, z, s)

    axe = "x" if cote in ("north", "south") else "z"
    for u in range(-longueur, longueur + 1):
        if abs(u) <= 4:
            continue
        haut = h + ((u // 7) % 3) - 1
        pilier = abs(u) % 5 == 0 or abs(u) == longueur
        for y in range(1, haut + 1):
            s = POLI if pilier else BRIQUE
            if y > 5 and abs(u) % 5 in (2, 3) and 7 <= y <= 8:
                s = VITRE
            elif y == haut:
                s = poutre(axe)
            elif y == 6 and abs(u) % 5 in (2, 3):
                s = CALCITE
            p(u, 0, y, s)
        if pilier:
            p(u, 2, 1, CALCITE)
            for y in range(2, 4):
                p(u, 2, y, MUR)
            p(u, 2, 4, CALCITE)
            p(u, 2, 5, SCULPTE)
        else:
            if abs(u) % 5 in (1, 4):
                p(u, 2, 4, escalier("east" if (abs(u) % 5 == 4) == (u > 0) else "west", "top"))
            p(u, 0, 1, AIR if abs(u) % 5 in (2, 3) else BRIQUE)
            p(u, 0, 2, AIR if abs(u) % 5 in (2, 3) else BRIQUE)
        for v in (1, 2):
            p(u, v, 5, dalle(True) if v == 1 else BRIQUE)
        # toit à une pente derrière la façade, et mur du fond
        for v in range(0, 5):
            p(u, 1 - v, haut + 1 + min(v, 4 - v), toit_dalle(v % 2 == 0) if v else toit_escalier(cote))
        if abs(u) % 7 == 3:
            p(u, -2, haut + 4, MUR)
            p(u, -2, haut + 3, BRIQUE)
        for y in range(1, haut + 1):
            p(u, -3, y, VITRE if y in (3, 4) and abs(u) % 5 == 2 else BRIQUE)
        if abs(u) == longueur or abs(u) == 5:
            for v in (-2, -1):
                for y in range(1, haut + 2):
                    p(u, v, y, BRIQUE)


def marche():
    c = Chantier(202)
    _sol_ville(c, 30, accent_rayons=(9, 19))
    c.degager(30, 12)
    for cote in DIRS:
        _facade(c, cote, 17, 21, 7)
    _phare(c, "market")
    for x, z, face, t, toile in ((-11, -11, "south", FLEUR, LAINE_AUBE), (0, -13, "south", CRISTAL, LAINE_VIOLETTE),
                                 (11, -11, "south", FOUGERE, LAINE_CIEL), (-11, 11, "north", CRISTAL, LAINE_CIEL),
                                 (0, 13, "north", FLEUR, LAINE_AUBE), (11, 11, "north", HERBE, LAINE_VIOLETTE),
                                 (-13, 0, "east", FOUGERE, LAINE_VIOLETTE), (13, 0, "west", CRISTAL, LAINE_AUBE)):
        _etal(c, x, z, face, t, toile)
    for x, z in ((-7, -7), (7, -7), (-7, 7), (7, 7), (-17, -5), (17, 5), (-5, 17), (5, -17)):
        c.lampadaire(x, z, 4)
    c.set(-5, 1, -4, LUTRIN)
    # charrette renversée
    c.box(5, 1, 3, 7, 1, 4, dalle(True))
    for x, z in ((5, 2), (7, 2), (5, 5), (7, 5)):
        c.set(x, 1, z, BARREAUX)
    c.set(6, 2, 3, TONNEAU)
    c.set(8, 1, 4, TONNEAU)
    c.enneiger(.1, 29)
    c.cristaux(14, 28, r0=15)
    c.stalactites(.12, 4)
    c.raccorder()
    return c


# ------------------------------------------------------------------ Atelier

def atelier():
    c = Chantier(303)
    _sol_ville(c, 30, accent_rayons=(), lignes=False)
    c.degager(30, 14)
    # dalle d'épreuve 21 × 21
    c.box(-10, 0, -10, 10, 0, 10, POLI)
    for k in range(-10, 11):
        for x, z in ((k, -10), (k, 10), (-10, k), (10, k)):
            c.set(x, 0, z, SCULPTE)
        if abs(k) <= 4:
            c.set(k, 0, k, BRIQUE)
            c.set(k, 0, -k, BRIQUE)
    # grande halle : murs à contreforts, baies hautes, fermes de toiture
    for u in range(-18, 19):
        for x, z in ((u, -18), (u, 18), (-18, u), (18, u)):
            if abs(u) <= 3:
                continue
            h = 11 if abs(z) == 18 else 9
            for y in range(1, h + 1):
                s = BRIQUE
                if 5 <= y <= 8 and abs(u) % 6 in (2, 3, 4):
                    s = VITRE
                c.set(x, y, z, POLI if abs(u) % 6 == 0 else s)
            c.set(x, h + 1, z, dalle())
        if abs(u) % 6 == 0:
            for x, z, f in ((u, -19, "south"), (u, 19, "north"), (-19, u, "east"), (19, u, "west")):
                c.box(x, 1, z, x, 6, z, POLI)
                c.set(x, 7, z, escalier(f))
    for u in (-4, 4):
        for x, z in ((u, -18), (u, 18), (-18, u), (18, u)):
            c.box(x, 1, z, x, 12, z, POLI)
            c.set(x, 13, z, LAMPE)
    for x, z in ((-3, -18), (-3, 18)):
        c.box(x, 8, z, x + 6, 9, z, SCULPTE)
    for z in (-12, 12):
        for x in range(-17, 18):
            y = 12 + (17 - abs(x)) // 4
            if z == 12 and x > 6:
                continue                              # ferme rompue
            c.set(x, y, z, BRIQUE)
            if x % 6 == 0:
                c.box(x, 12, z, x, y, z, MUR)
        for x in (-17, 17):
            c.box(x, 1, z, x, 12, z, POLI)
    # appentis couvert de la forge, au nord
    for x in range(-17, 18):
        for k in range(6):
            if abs(x) not in (4,) and c.rng.random() > .04 * k:
                c.set(x, 13 - k // 2, -17 + k, f"{V}waxed_cut_copper_slab[type={'top' if k % 2 else 'bottom'},waterlogged=false]")
    # deux cuves de fusion et leurs conduites
    for cx in (-14, 14):
        for y in range(1, 15):
            if y in (1, 5, 10, 14):
                c.disque(y, 3, CUIVRE, cx=cx, cz=0)
            else:
                c.disque(y, 2.6, VERRE, r0=1.6, cx=cx, cz=0)
                c.set(cx, y, 0, GIVRE if y < 8 else CRISTAL if y == 8 else AIR)
        c.disque(15, 1.6, CUIVRE_LISSE, cx=cx, cz=0)
        c.box(cx, 16, 0, cx, 18, 0, CUIVRE)
        s = 1 if cx < 0 else -1
        for k in range(0, 8):
            c.set(cx + s * k, 18, 0, CUIVRE) if k < 5 else None
        c.box(cx + s * 4, 18, -16, cx + s * 4, 18, 0, CUIVRE)
    # pont roulant et marteau pilon suspendu
    for z in range(-11, 12):
        c.set(-13, 10, z, POLI)
        c.set(13, 10, z, POLI)
    for x in range(-12, 13):
        c.set(x, 10, -11, POLI)
    c.box(5, 7, -11, 5, 9, -11, CHAINE)
    c.box(4, 5, -12, 6, 6, -10, STONE)
    # postes de travail le long des murs
    for z in (-14, -9, 9, 14):
        for s in (-1, 1):
            x = 15 * s
            c.set(x, 1, z, ENCLUME)
            c.set(x + s, 1, z - 1, FOURNEAU)
            c.box(x + s, 2, z - 1, x + s, 8, z - 1, MUR)
            c.set(x + s, 1, z + 1, ETABLI)
            c.set(x, 1, z + 2, TONNEAU)
    # forge centrale du nord et ses cheminées
    c.box(-5, 1, -17, 5, 3, -15, STONE)
    c.vide(-3, 1, -15, 3, 2, -15)
    for x in (-2, 0, 2):
        c.set(x, 1, -16, GIVRE)
    for x in (-5, 5):
        c.box(x, 4, -17, x, 17, -17, BRIQUE)
        c.set(x, 18, -17, SCULPTE)
        c.set(x, 19, -17, MUR)
    # engrenages brisés : deux roues dressées contre les murs
    for cx, r, zz in ((-10, 5, 17), (10, 4, 17), (21, 6, 8)):
        for dx in range(-r - 1, r + 2):
            for dy in range(-r - 1, r + 2):
                d, a = math.hypot(dx, dy), math.atan2(dy, dx)
                if r - 1.3 < d <= r + .3 or (d <= r + 1.4 and d > r and math.cos(a * 8) > .6) or d < 1.2 \
                        or (d < r and (dx == 0 or dy == 0)):
                    c.set(cx + dx, r + 2 + dy, zz, SCULPTE if d < 1.2 else CUIVRE)
    _phare(c, "workshop")
    for x, z in ((-11, -11), (11, -11), (-11, 11), (11, 11)):
        c.box(x, 1, z, x, 3, z, MUR)
        c.set(x, 4, z, LAMPE)
    for x, z in ((-8, -8), (8, -8), (-8, 8), (8, 8), (0, -9), (0, 9), (-9, 0), (9, 0)):
        c.point("wave", x, 1, z)
    c.enneiger(.07, 29)
    c.cristaux(12, 28, r0=21)
    c.stalactites(.1, 7)
    c.raccorder()
    return c


# ------------------------------------------------------------------ Observatoire

def observatoire():
    c = Chantier(404)
    _sol_ville(c, 24, accent_rayons=(7,))
    c.degager(24, 10)
    R = 16
    for y in range(1, 13):
        c.disque(y, R, BRIQUE, r0=R - 1.2)
        c.disque(y, R - 1.2, AIR)
        for k in range(16):
            a = (k + .5) / 16 * math.tau
            x, z = int(round(math.cos(a) * R)), int(round(math.sin(a) * R))
            if 3 <= y <= 8:
                c.set(x, y, z, VERRE)
            x2, z2 = int(round(math.cos(k / 16 * math.tau) * (R + 1))), int(round(math.sin(k / 16 * math.tau) * (R + 1)))
            if k % 4:
                c.set(x2, y, z2, POLI if y < 11 else escalier("south"))
    c.disque(13, R + 1, SCULPTE, r0=R - 1.2)
    c.disque(14, R + 1, dalle(), r0=R)
    # coupole nervurée, fendue par la lunette
    for y in range(14, 30):
        r = math.sqrt(max(0, R * R - ((y - 13) * 1.0) ** 2))
        n = int(r) + 1
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                d = math.hypot(x, z)
                if not (r - 1.25 < d <= r + .35):
                    continue
                if z > 0 and abs(x) <= 3 and y > 15:
                    continue                       # la fente
                a = math.atan2(z, x)
                nervure = abs(math.sin(a * 4)) < 3.0 / max(3, d * 2.2) or y % 5 == 0
                trou = (c.rng.random() < .05)
                c.set(x, y, z, AIR if trou else BRIQUE if nervure else VERRE)
    c.disque(29, 3, SCULPTE)
    c.box(0, 30, 0, 0, 32, 0, MUR)
    c.set(0, 33, 0, CRISTAL)
    for s in (-4, 4):
        for z in range(2, R):
            y = int(13 + math.sqrt(max(0, R * R - 16 - z * z)))
            c.set(s, y, z, POLI)
    # la grande lunette, sur son berceau, pointée par la fente
    for t in range(0, 34):
        u = t / 33
        y, z = int(round(8 + u * 19)), int(round(-3 + u * 22))
        r = 2 if u > .78 else 1.45 if u > .25 else 1.1
        for dx in range(-3, 4):
            for dy in range(-3, 4):
                if math.hypot(dx, dy) <= r:
                    c.set(dx, y + dy, z, SCULPTE if t in (5, 17, 27, 33) else CUIVRE_LISSE)
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if math.hypot(dx, dy) <= 1.6:
                c.set(dx, 27 + dy, 20, VERRE)
    for x in (-3, 3):
        c.box(x, 1, -2, x, 12, -1, POLI)
        c.box(x, 1, -4, x, 5, -3, POLI)
        c.set(x, 6, -4, escalier("south"))
        c.set(x, 13, -2, SCULPTE)
    c.box(-2, 11, -1, 2, 11, -1, MUR)
    # carte du ciel au sol : six étoiles reliées
    etoiles = [(-9, -5), (-4, -11), (6, -10), (10, 0), (5, 9), (-8, 7)]
    for (x0, z0), (x1, z1) in zip(etoiles, etoiles[1:] + etoiles[:1]):
        n = max(abs(x1 - x0), abs(z1 - z0))
        for i in range(n + 1):
            c.set(round(x0 + (x1 - x0) * i / n), 0, round(z0 + (z1 - z0) * i / n), BRIQUE)
    for x, z in etoiles:
        c.box(x - 1, 0, z, x + 1, 0, z, SCULPTE)
        c.box(x, 0, z - 1, x, 0, z + 1, SCULPTE)
    _phare(c, "observatory")
    c.set(5, 1, 3, LUTRIN)
    # mezzanine de bibliothèques et escalier
    c.disque(7, R - 1.3, POLI, r0=R - 4)
    for z in range(-R + 5, R - 4):
        c.vide(R - 5, 7, z, R - 5, 7, z) if False else None
    for k in range(60):
        a = k / 60 * math.tau
        x, z = int(round(math.cos(a) * (R - 2))), int(round(math.sin(a) * (R - 2)))
        if abs(x) > 3:
            if k % 5:
                c.box(x, 8, z, x, 9 + (k % 2), z, BIBLIO)
            xi, zi = int(round(math.cos(a) * (R - 4))), int(round(math.sin(a) * (R - 4)))
            c.set(xi, 8, zi, MUR)
        if k % 10 == 5:
            c.set(x, 11, z, LAMPE)
    for i in range(7):
        c.box(-12, 1, 4 - i, -11, 1 + i, 4 - i, BRIQUE)
        c.box(-12, 2 + i, 4 - i, -11, 2 + i, 4 - i, escalier("north"))
        c.vide(-12, 3 + i, 4 - i, -11, 4 + i, 4 - i)
    # entrée sud
    c.vide(-2, 1, R - 2, 2, 5, R + 1)
    for x in (-3, 3):
        c.box(x, 1, R + 1, x, 7, R + 1, POLI)
        c.set(x, 8, R + 1, LAMPE)
    for x in range(-2, 3):
        c.set(x, 6, R, SCULPTE)
        c.set(x, 7, R + 1, dalle(True))
    for x, z in ((-20, -8), (20, -8), (-20, 8), (20, 8), (-8, -20), (8, -20)):
        c.lampadaire(x, z, 4)
    c.enneiger(.12, 23)
    c.cristaux(14, 22, r0=18)
    c.stalactites(.09, 8)
    c.raccorder()
    return c


# ------------------------------------------------------------------ Jardins

def _arbre(c, x, z, h, y0=0):
    """Grand arbre de verre figé : fût à contreforts, deux étages de branches, couronne de givre et de verre."""
    c.box(x, y0 + 1, z, x, y0 + h, z, BRIQUE)
    for f, (dx, dz) in DIRS.items():
        c.set(x + dx, y0 + 1, z + dz, BRIQUE)
        c.set(x + dx, y0 + 2, z + dz, MUR)
        c.set(x + 2 * dx, y0 + 1, z + 2 * dz, escalier(_oppose(f)))
    bouts = [(x, y0 + h + 1, z)]
    for nombre, hauteur, portee in ((4, h - 7, 4), (5, h - 3, 3)):
        depart = c.rng.random() * math.tau
        for k in range(nombre):
            a = depart + k / nombre * math.tau
            y = y0 + hauteur + int(c.rng.integers(0, 2))
            px, py, pz = x, y, z
            for j in range(1, portee + 1):
                px, py, pz = x + int(round(math.cos(a) * j)), y + j // 2, z + int(round(math.sin(a) * j))
                c.set(px, py, pz, MUR)
            bouts.append((px, py + 1, pz))
            c.set(px, py - 1, pz, VITRE)                 # larme de verre sous la branche
    for bx, by, bz in bouts:
        for dx in range(-2, 3):
            for dy in range(-1, 4):
                for dz in range(-2, 3):
                    d = math.sqrt(dx * dx + dy * dy * 1.4 + dz * dz)
                    if d <= 2.4 and c.libre(bx + dx, by + dy, bz + dz) and c.rng.random() < (.7 if d < 1.6 else .38):
                        c.set(bx + dx, by + dy, bz + dz, c.pave((VERRE, 5), (GIVRE, 2), (NEIGE, 1)))
    c.set(x, y0 + h + 4, z, CRISTAL)
    c.set(x, y0 + h + 3, z, VERRE)


ARBRES = tuple((sx * 25, sz * 11, 14 + (sx + sz) % 3) for sx in (-1, 1) for sz in (-1, 1)) \
    + tuple((sx * 23, sz * 23, 12 + (sx * sz) % 3) for sx in (-1, 1) for sz in (-1, 1))
BASSINS = tuple((sx * 11, sz * 25) for sx in (-1, 1) for sz in (-1, 1))


def _relief(c, R):
    """Hauteur de neige par case : buttes sous les arbres et vallonnement, plat sur l'arène, les allées droites,
    les bassins et la gloriette ; jamais plus d'une marche entre deux cases voisines."""
    pas = 8
    n = R + 1
    grille = c.rng.random((2 * n // pas + 3, 2 * n // pas + 3))
    h = {}
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = math.hypot(x, z)
            plat = min([d - 15.5, abs(x) - 3, abs(z) - 3, R - d, math.hypot(x - 14, z + 14) - 6]
                       + [math.hypot(x - bx, z - bz) - 5.5 for bx, bz in BASSINS])
            if plat <= 0:
                h[(x, z)] = 0
                continue
            u, v = (x + n) / pas, (z + n) / pas
            i, k = int(u), int(v)
            a, b = u - i, v - k
            bruit = (grille[i, k] * (1 - a) + grille[i + 1, k] * a) * (1 - b) \
                + (grille[i, k + 1] * (1 - a) + grille[i + 1, k + 1] * a) * b
            butte = max(4.6 - math.hypot(x - tx, z - tz) * .55 for tx, tz, _ in ARBRES)
            haut = max(bruit * 7 - 1.5, butte)
            h[(x, z)] = max(0, min(5, int(round(haut)), int(plat + .5)))
    change = True
    while change:
        change = False
        for (x, z), v in h.items():
            plafond = min(h.get((x + dx, z + dz), 0) for dx, dz in DIRS.values()) + 1
            if v > plafond:
                h[(x, z)] = plafond
                change = True
    return h


def jardins():
    c = Chantier(505)
    R = 35
    c.degager(R, 24)
    sol = _relief(c, R)
    allee = set()
    for x in range(-R - 1, R + 2):
        for z in range(-R - 1, R + 2):
            d = math.hypot(x, z)
            if d > R + .35:
                continue
            chemin = (abs(x) <= 2 or abs(z) <= 2) or abs(d - 17) < 1.6 or abs(d - 28) < 1.1
            h = sol[(x, z)]
            haut = (POLI if c.rng.random() > .12 else FENDUE) if chemin else NEIGE
            if chemin:
                allee.add((x, z))
            elif h >= 3 and c.rng.random() < .12:
                haut = c.pave((STONE, 2), (GLACE, 3))        # affleurements au sommet des buttes
            c.set(x, h, z, haut)
            for y in range(0, h):
                c.set(x, y, z, NEIGE if y else STONE)
            c.set(x, -1, z, STONE)
    # cercle d'épreuve (rayon 14)
    c.disque(0, 14, lambda: c.pave((NEIGE, 8), (POLI, 1)))
    c.disque(0, 14, SCULPTE, r0=13)
    c.disque(0, 7, BRIQUE, r0=6)
    for k in range(8):
        a = (k + .5) / 8 * math.tau
        x, z = int(round(math.cos(a) * 15)), int(round(math.sin(a) * 15))
        c.box(x, 1, z, x, 3, z, MUR)
        c.set(x, 4, z, LAMPE)
        c.set(x, 5, z, dalle())
    c.point("warden", 0, 1, -7)
    _phare(c, "gardens")
    # haies de ronces gelées autour du cercle
    for i in range(520):
        a = i / 520 * math.tau
        for r in (20, 21):
            x, z = int(round(math.cos(a) * r)), int(round(math.sin(a) * r))
            if abs(x) <= 3 or abs(z) <= 3:
                continue
            haut = 1 + int(c.rng.random() * 2) + (r == 21)
            h = sol[(x, z)]
            c.box(x, h + 1, z, x, h + haut, z, c.pave((GIVRE, 3), (VERRE, 1)))
    # quatre bassins gelés, leurs fontaines à deux vasques, et les arbres de verre
    for cx, cz in BASSINS:
        c.disque(0, 4, GIVRE, cx=cx, cz=cz)
        c.disque(1, 5, dalle(), r0=4, cx=cx, cz=cz)
        c.box(cx, 1, cz, cx, 5, cz, MUR)
        for y, bras in ((4, 2), (6, 1)):
            c.set(cx, y, cz, GIVRE)
            for dx, dz in DIRS.values():
                for j in range(1, bras + 1):
                    c.set(cx + dx * j, y, cz + dz * j, VITRE)
        c.set(cx, 7, cz, CRISTAL)
    for x, z, h in ARBRES:
        _arbre(c, x, z, h, sol[(x, z)])
    # pergolas sur les quatre allées
    for f, (dx, dz) in DIRS.items():
        lx, lz = abs(dz), abs(dx)
        for t in range(22, 33, 3):
            for s in (-3, 3):
                x, z = dx * t + lx * s, dz * t + lz * s
                c.box(x, 1, z, x, 4, z, MUR)
            for s in range(-3, 4):
                c.set(dx * t + lx * s, 5, dz * t + lz * s, dalle() if abs(s) != 3 else BRIQUE)
        for t in range(22, 32):
            for s in (-3, 3):
                c.set(dx * t + lx * s, 5, dz * t + lz * s, dalle())
        for t in (24, 30):
            c.set(dx * t, 4, dz * t, LANTERNE)
    # gloriette de la jardinière, au nord-est
    gx, gz = 14, -14
    c.disque(0, 5, SCULPTE, cx=gx, cz=gz)
    c.vide(gx - 5, 1, gz - 5, gx + 5, 8, gz + 5)
    for k in range(6):
        a = k / 6 * math.tau
        x, z = gx + int(round(math.cos(a) * 4)), gz + int(round(math.sin(a) * 4))
        c.colonne(x, z, 5, POLI, socle=False)
    c.disque(6, 5, dalle(True), r0=3, cx=gx, cz=gz)
    c.disque(7, 3.4, BRIQUE, r0=1.5, cx=gx, cz=gz)
    c.disque(8, 1.5, VERRE, cx=gx, cz=gz)
    c.set(gx, 9, gz, CRISTAL)
    c.set(gx, 1, gz, LUTRIN)
    c.set(gx + 2, 1, gz, escalier("west"))
    c.set(gx - 2, 1, gz, TONNEAU)
    # parterres, puis amas de mémoire, posés sur le relief
    for _ in range(1300):
        a, d = c.rng.random() * math.tau, c.rng.random() * R
        x, z = int(round(math.cos(a) * d)), int(round(math.sin(a) * d))
        h = sol[(x, z)]
        if base(c.get(x, h, z) or AIR) == NEIGE and c.libre(x, h + 1, z) and (d > 9 or c.rng.random() < .15):
            c.set(x, h + 1, z, c.pave((HERBE, 9), (FOUGERE, 4), (FLEUR, 2)))
    poses = 0
    while poses < 26:
        a, d = c.rng.random() * math.tau, 15 + c.rng.random() * 18
        x, z = int(round(math.cos(a) * d)), int(round(math.sin(a) * d))
        h = sol[(x, z)]
        if (x, z) not in allee and c.libre(x, h + 1, z) and base(c.get(x, h, z) or AIR) in (NEIGE, STONE, GLACE):
            c.set(x, h + 1, z, CRISTAL)
            poses += 1
    c.raccorder()
    return c


# ------------------------------------------------------------------ ruines

def _chainage(c, x, z, h):
    """Chaînage d'angle : une assise claire sur deux."""
    for y in range(1, h + 1, 2):
        if not c.libre(x, y, z):
            c.set(x, y, z, CALCITE)


def _debris(c, rx, rz, n):
    for _ in range(n):
        x, z = int(c.rng.integers(-rx, rx + 1)), int(c.rng.integers(-rz, rz + 1))
        for y in range(1, 3):
            if c.libre(x, y, z) and not c.libre(x, y - 1, z):
                c.set(x, y, z, c.pave((BRIQUE, 3), (FENDUE, 3), (dalle(), 2), (toit_dalle(), 2), (toit_escalier("east"), 1),
                                      (CALCITE, 1), (neige(2), 4)))
                break


def _socle(c, rx, rz, fond=3):
    for x in range(-rx - 1, rx + 2):
        for z in range(-rz - 1, rz + 2):
            if (x / (rx + 1.6)) ** 2 + (z / (rz + 1.6)) ** 2 > 1.25:
                continue
            c.set(x, 0, z, c.pave((STONE, 6), (FENDUE, 1)))
            for y in range(-fond, 0):
                c.set(x, y, z, STONE)


def petite_ruine_a():
    """Maison effondrée : deux pans de murs, la cheminée debout, le toit tombé dans la pièce."""
    c = Chantier(611)
    _socle(c, 6, 5)
    c.box(-5, 0, -4, 5, 0, 4, BRIQUE)
    c.box(-4, 0, -3, 4, 0, 3, POLI)
    c.vide(-4, 1, -3, 4, 7, 3)
    for x in range(-5, 6):
        for z in range(-4, 5):
            if abs(x) != 5 and abs(z) != 4:
                continue
            h = int(max(1, 5.5 - (x + 5) * .38 - max(0, z) * .45 + c.rng.random()))
            for y in range(1, h + 1):
                s = POLI if abs(x) == 5 and abs(z) == 4 else FENDUE if c.rng.random() < .2 else BRIQUE
                c.set(x, y, z, s)
    for x in (-5, 5):
        for z in (-4, 4):
            _chainage(c, x, z, 7)
    c.vide(-1, 1, 4, 0, 3, 4)
    c.set(-1, 3, 4, escalier("west", "top"))
    for x in (-2, 1):                              # montants et linteau de la porte
        c.box(x, 1, 4, x, 3, 4, poutre("y"))
    c.box(-2, 4, 4, 1, 4, 4, poutre("x"))
    c.box(-4, 4, -2, 0, 4, -2, poutre("x"))        # poutres restées en l'air
    c.box(-4, 3, 1, -2, 3, 1, poutre("x"))
    c.vide(-5, 2, -2, -5, 3, 0)
    c.set(-5, 2, -1, VITRE)
    # cheminée
    c.box(-4, 1, -3, -2, 3, -3, STONE)
    c.set(-3, 1, -3, GIVRE)
    c.box(-3, 4, -3, -3, 8, -3, BRIQUE)
    c.set(-3, 8, -3, CALCITE)
    c.set(-3, 9, -3, MUR)
    # toit en pente tombé à l'est
    for i in range(6):
        for z in range(-2, 3):
            if c.rng.random() < .8:
                c.set(4 - i, max(1, 4 - i), z, toit_dalle(i % 2 == 0))
    c.set(-3, 1, 2, TONNEAU)
    c.set(-2, 1, 2, BIBLIO)
    c.set(0, 1, -2, CRISTAL)
    c.coffre(3, -3, "south")
    _debris(c, 6, 5, 45)
    c.enneiger(.45, 9)
    c.stalactites(.18, 3)
    c.raccorder()
    return c


def petite_ruine_b():
    """Tour de guet éventrée avec son escalier intérieur."""
    c = Chantier(622)
    _socle(c, 6, 6)
    c.disque(0, 5, BRIQUE)
    for y in range(1, 13):
        c.disque(y, 5, AIR)
        for x in range(-6, 7):
            for z in range(-6, 7):
                d = math.hypot(x, z)
                if not 4 < d <= 5.35:
                    continue
                a = math.atan2(z, x)
                limite = 12 - max(0, math.cos(a - .7)) * 10 + c.rng.random() * 1.5
                if y <= limite:
                    angle = abs(abs(x) - abs(z)) <= 1 and min(abs(x), abs(z)) >= 3
                    c.set(x, y, z, SCULPTE if y == 6 else CALCITE if angle and y % 2 else
                          FENDUE if c.rng.random() < .15 else BRIQUE)
                    if y == 11:
                        c.set(x, y, z, TOIT)       # reste de la couronne de cuivre
    c.vide(-1, 1, 4, 1, 3, 5)
    for x in (-1, 0, 1):
        c.set(x, 4, 5, SCULPTE)
    for x in (-2, 2):
        c.box(x, 1, 5, x, 3, 5, poutre("y"))
    for x, z in ((-5, 0), (0, -5)):
        for y in (3, 4, 8, 9):
            c.set(x, y, z, VITRE)
    for i in range(14):
        a = math.pi * .75 + i * .36
        x, z = int(round(math.cos(a) * 3)), int(round(math.sin(a) * 3))
        c.set(x, 1 + i // 2, z, dalle(i % 2 == 1))
    c.box(0, 1, 0, 0, 8, 0, MUR)
    for x in range(-4, 1):
        for z in range(-4, 2):
            if math.hypot(x, z) <= 4 and (x, z) != (0, 0) and x + z < -1 and c.rng.random() < .85:
                c.set(x, 8, z, bois_dalle(True))
    c.box(-4, 7, -1, -1, 7, -1, poutre("x"))
    c.set(-3, 9, -2, LAMPE)
    c.set(-2, 9, -3, BIBLIO)
    c.coffre(-3, 0, "east")
    c.coffre(-1, -3, "south", y=9)
    _debris(c, 6, 6, 55)
    c.enneiger(.45, 9)
    c.cristaux(3, 6, r0=5)
    c.stalactites(.2, 4)
    c.raccorder()
    return c


def maison_figee():
    """Maison restée entière, le repas interrompu : toit à deux pentes, foyer, table, lit, bibliothèque."""
    c = Chantier(633)
    _socle(c, 8, 6)
    c.box(-6, 0, -5, 6, 0, 5, BRIQUE)
    c.box(-5, 0, -4, 5, 0, 4, POLI)
    c.box(-6, 1, -5, 6, 5, 5, BRIQUE)
    c.vide(-5, 1, -4, 5, 6, 4)
    for x in (-6, 0, 6):
        for z in (-5, 5):
            c.box(x, 1, z, x, 5, z, POLI)
    for x in (-4, -3, 3, 4):
        for z in (-5, 5):
            c.box(x, 2, z, x, 3, z, VITRE)
    for z in (-2, -1, 1, 2):
        for x in (-6, 6):
            c.box(x, 2, z, x, 3, z, VITRE)
    # chaînages clairs, sablière, linteaux et appuis de fenêtres
    for x in (-6, 6):
        for z in (-5, 5):
            _chainage(c, x, z, 5)
    for z in (-5, 5):
        c.box(-5, 5, z, 5, 5, z, poutre("x"))
        for x in (-4, -3, 3, 4):
            c.set(x, 4, z, poutre("x"))
            c.set(x, 1, z, CALCITE)
        for x in (-1, 2):
            c.box(x, 1, z, x, 4, z, poutre("y"))
    for x in (-6, 6):
        c.box(x, 5, -4, x, 5, 4, poutre("z"))
        for z in (-2, -1, 1, 2):
            c.set(x, 4, z, poutre("z"))
            c.set(x, 1, z, CALCITE)
    c.vide(0, 1, 5, 1, 3, 5)
    for x in (0, 1):
        c.set(x, 4, 5, SCULPTE)
        c.set(x, 4, 6, escalier("north", "top"))
        c.set(x, 0, 6, POLI)
    c.set(2, 3, 6, LAMPE)
    # toit à deux pentes et pignons
    for k in range(6):
        for x in range(-7, 8):
            c.set(x, 6 + k, -6 + k, toit_escalier("south"))
            c.set(x, 6 + k, 6 - k, toit_escalier("north"))
        for z in range(-5 + k, 6 - k):
            for x in (-6, 6):
                c.set(x, 6 + k, z, VERRE if (z, k) in ((0, 1), (0, 2)) else BRIQUE)
            for x in range(-5, 6):
                c.set(x, 6 + k, z, AIR) if abs(z) < 5 - k else None
    for x in range(-7, 8):
        c.set(x, 12, 0, toit_dalle())
        c.set(x, 11, 0, toit_dalle(True))
    for x in (-6, 6):                             # colombage des pignons
        c.box(x, 6, 0, x, 10, 0, poutre("y"))
        c.box(x, 8, -2, x, 8, 2, poutre("z"))
    c.box(-4, 1, -4, -2, 1, -4, STONE)
    c.set(-3, 1, -4, GIVRE)
    c.box(-3, 2, -4, -3, 13, -4, BRIQUE)
    c.set(-3, 13, -4, CALCITE)
    c.set(-3, 14, -4, MUR)
    # la table et les deux chaises
    for x in range(-3, 3):
        for z in range(-2, 3):
            c.set(x, 1, z, tapis("orange" if x in (-3, 2) or z in (-2, 2) else "purple"))
    c.set(-1, 1, 0, bois_dalle(True))
    c.set(0, 1, 0, bois_dalle(True))
    c.set(-1, 1, -1, chaise("north"))
    c.set(0, 1, 1, chaise("south"))
    c.set(-2, 1, 0, chaise("west"))
    c.set(2, 1, 1, chaise("east"))          # chaise tirée, restée de travers
    for x in range(2, 6):
        c.set(x, 1, -4, BIBLIO)
        c.set(x, 2, -4, BIBLIO if x != 4 else CRISTAL)
    c.box(2, 1, 3, 4, 1, 4, LAINE_CIEL)          # lit
    c.box(5, 1, 3, 5, 1, 4, LAINE_BLANCHE)
    c.set(5, 1, 2, TONNEAU)
    c.set(-5, 1, 3, TONNEAU)
    c.set(-5, 2, 3, FLEUR)
    c.set(-5, 1, 2, TONNEAU)
    for x in (-3, 3):
        c.set(x, 5, 0, LANTERNE)
        c.box(x, 6, 0, x, 10, 0, CHAINE)
    c.coffre(-5, -1, "east")
    c.coffre(5, 0, "west")
    for x, z in ((-8, 4), (8, -3), (-7, -6), (7, 5)):
        c.set(x, 1, z, neige(3))
    for x in range(-7, 8):
        for k in (0, 2, 4):
            if c.rng.random() < .35 and c.libre(x, 5 + k, 6 - k):
                c.set(x, 5 + k, 6 - k, GIVRE if k == 0 else AIR)
    c.enneiger(.45, 11)
    c.cristaux(3, 8, r0=7)
    c.raccorder()
    return c


STRUCTURES = {"palace": palais, "market": marche, "workshop": atelier, "observatory": observatoire,
              "gardens": jardins, "ruin_small_a": petite_ruine_a, "ruin_small_b": petite_ruine_b,
              "frozen_house": maison_figee}


def exporter(art):
    """Écrit les .schem et rend {nom: (chantier, résumé)}."""
    construits = {}
    (art / "schem/city").mkdir(parents=True, exist_ok=True)
    for nom, fabrique in STRUCTURES.items():
        c = fabrique()
        info = rendu_lib.write_schem(str(art / "schem/city" / f"{nom}.schem"), c.blocks, metadata={"Nom": nom},
                                     markers=c.markers)
        print(nom, info)
        construits[nom] = (c, info)
    return construits
