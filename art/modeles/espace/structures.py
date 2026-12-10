"""Les quatre structures lunaires proposées : voxels, .schem (art/modeles/espace/schem) et planche.

Les textures des blocs de Minecraft ne sont pas lues : l'aperçu les imite par des aplats peints ici.
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2] / "structures/outils_communs"))

import boites  # noqa: E402
import pixels  # noqa: E402
import rendu_lib  # noqa: E402

AIR = "minecraft:air"
TABLE = "skyzer_beyond:chests/moon_outpost"
REG, STONE = "skyzer_beyond:lunar_regolith", "skyzer_beyond:lunar_stone"
DEEP = "skyzer_beyond:lunar_deepstone"
WRECK, DEBRIS = "skyzer_beyond:messenger_wreck", "skyzer_beyond:messenger_wreck_debris"
FER, DALLE, LISSE = "minecraft:iron_block", "minecraft:smooth_stone_slab", "minecraft:smooth_stone"
VITRE, SOLAIRE = "minecraft:light_gray_stained_glass", "minecraft:blue_stained_glass"
BARREAU, LAMPE, LANTERNE = "minecraft:iron_bars", "minecraft:sea_lantern", "minecraft:soul_lantern"
# cuivre ciré : l'oxydation ne change pas l'épave avec le temps
SOMBRE, CUIVRE = "minecraft:polished_deepslate", "minecraft:waxed_exposed_copper"
CUIVRE_VERT, LAINE = "minecraft:waxed_weathered_cut_copper", "minecraft:orange_concrete"
CUIVRE_DALLE, VERT_DALLE = "minecraft:waxed_exposed_cut_copper_slab", "minecraft:waxed_weathered_cut_copper_slab"
SOMBRE_DALLE = "minecraft:polished_deepslate_slab"


class Chantier:
    def __init__(self, seed):
        self.blocks = {}
        self.markers = []
        self.rng = np.random.default_rng(seed)

    def set(self, x, y, z, state):
        self.blocks[(x, y, z)] = state

    def box(self, x0, y0, z0, x1, y1, z1, state):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, state)

    def sol(self, rx, rz, bruit=True):
        """Dalle de régolithe en ellipse irrégulière, sur la roche."""
        for x in range(-rx, rx + 1):
            for z in range(-rz, rz + 1):
                d = (x / (rx + .5)) ** 2 + (z / (rz + .5)) ** 2
                if d <= 1 - (self.rng.random() * .14 if bruit else 0):
                    self.set(x, -1, z, STONE)
                    self.set(x, 0, z, REG)

    def coffre(self, x, z, face, y=1):
        self.set(x, y, z, f"minecraft:chest[facing={face}]")
        self.markers.append(dict(type="loot_chest", pos=(x, y, z), data={"table": TABLE, "facing": face}))

    def sentinelle(self, x, y, z, kind="warden", count=1):
        self.markers.append(dict(type="sentinel", pos=(x, y, z), data={"kind": kind, "count": count}))

    def creux(self, x0, y0, z0, x1, y1, z1, mur, coin):
        """Salle : murs, montants aux angles, intérieur vide."""
        self.box(x0, y0, z0, x1, y1, z1, mur)
        self.box(x0 + 1, y0, z0 + 1, x1 - 1, y1, z1 - 1, AIR)
        for x in (x0, x1):
            for z in (z0, z1):
                self.box(x, y0, z, x, y1, z, coin)

    def delabrer(self, part, hauteur):
        """Perce des toits et des murs au-dessus d'une hauteur : le temps a passé."""
        for k, st in list(self.blocks.items()):
            if k[1] >= hauteur and st in (FER, VITRE, DALLE) and self.rng.random() < part:
                self.blocks[k] = AIR

    def degager(self, rx, rz, haut, fond):
        """Air au-dessus de la dalle (le relief ne remplit pas les salles) et assise de roche dessous (pas de vide)."""
        for x in range(-rx, rx + 1):
            for z in range(-rz, rz + 1):
                if (x, 0, z) in self.blocks:
                    for y in range(-fond, -1):
                        self.blocks.setdefault((x, y, z), STONE)
                    for y in range(1, haut + 1):
                        self.blocks.setdefault((x, y, z), AIR)

    def ensabler(self, n, rayon):
        for _ in range(n):
            x, z = (int(v) for v in self.rng.integers(-rayon, rayon + 1, 2))
            for y in range(1, 3):
                if self.blocks.get((x, y - 1, z)) not in (None, AIR) and self.blocks.get((x, y, z), AIR) == AIR \
                        and self.rng.random() < (.9 if y == 1 else .06):
                    self.set(x, y, z, REG)


def petit_avant_poste():
    c = Chantier(21)
    c.sol(7, 7)
    c.box(-3, 0, -3, 3, 0, 3, LISSE)
    c.creux(-3, 1, -3, 3, 4, 3, FER, SOMBRE)
    c.box(-2, 5, -2, 2, 5, 2, FER)
    for x in range(-3, 4):
        for z in (-3, 3):
            c.set(x, 5, z, DALLE)
            c.set(z, 5, x, DALLE)
    c.box(-1, 6, -1, 1, 6, 1, DALLE)
    c.set(0, 5, 0, LAMPE)
    for x in (-3, 3):
        c.box(x, 2, -1, x, 3, 1, VITRE)
    c.box(-1, 2, -3, 1, 2, -3, VITRE)
    c.box(-1, 1, 3, 0, 3, 3, AIR)
    c.box(-2, 3, 4, 1, 3, 4, DALLE)
    for z in (4, 5, 6):
        c.box(-1, 0, z, 0, 0, z, LISSE)
    c.coffre(-2, -2, "south")
    c.set(2, 1, -2, "minecraft:barrel[facing=up]")
    c.set(2, 1, -1, "minecraft:crafting_table")
    # mât et panneaux
    for y in range(1, 9):
        c.set(-6, y, -4, BARREAU)
    c.set(-6, 9, -4, LAMPE)
    for x in range(-7, -4):
        c.set(x, 6, -4, BARREAU if x != -6 else SOMBRE)
    for z in range(-2, 4):
        c.set(6, 2, z, SOLAIRE)
        c.set(5, 1, z, SOLAIRE)
    for z in (-2, 3):
        c.set(6, 1, z, BARREAU)
    c.sentinelle(0, 1, 6)
    c.delabrer(.09, 3)
    c.ensabler(55, 6)
    c.degager(7, 7, 10, 3)
    return c


def grand_avant_poste():
    c = Chantier(42)
    c.sol(15, 15)
    # hall central octogonal
    for x in range(-7, 8):
        for z in range(-7, 8):
            d = max(abs(x), abs(z), (abs(x) + abs(z)) * .70)
            if d <= 7.2:
                c.set(x, 0, z, LISSE if (abs(x) + abs(z)) % 4 else SOMBRE)
                if d > 6.2:
                    mont = (x % 3 == 0 and z % 3 == 0) or (abs(x) == abs(z))
                    for y in range(1, 6):
                        c.set(x, y, z, SOMBRE if mont else VITRE if y in (2, 3) else FER)
                else:
                    c.set(x, 6, z, FER)
                    if 4.6 < d <= 6.2:
                        c.set(x, 6, z, DALLE)
                    if d <= 3.2:
                        c.set(x, 7, z, VITRE if d > 1.2 else FER)
    c.set(0, 8, 0, LAMPE)
    # couloirs et deux modules
    for s in (1, -1):
        c.box(min(s * 7, s * 9), 1, -2, max(s * 7, s * 9), 3, 2, FER)
        c.box(min(s * 6, s * 10), 1, -1, max(s * 6, s * 10), 2, 1, AIR)
        c.box(min(s * 7, s * 9), 0, -1, max(s * 7, s * 9), 0, 1, LISSE)
        x0, x1 = sorted((s * 9, s * 14))
        c.box(x0, 0, -4, x1, 0, 4, LISSE)
        c.creux(x0, 1, -4, x1, 4, 4, FER, SOMBRE)
        c.box(x0 + 1, 5, -3, x1 - 1, 5, 3, DALLE)
        for z in (-4, 4):
            c.box(x0 + 2, 2, z, x1 - 2, 3, z, VITRE)
        c.box(min(s * 9, s * 9), 1, -1, s * 9, 2, 1, AIR)
        c.set(s * 11, 5, 0, LAMPE)
        c.coffre(s * 13, 0, "west" if s > 0 else "east")
        c.sentinelle(s * 11, 1, 2)
    for z in (-2, 0, 2):
        c.set(-13, 1, z - 1 if z else -3, "minecraft:barrel[facing=up]")
    c.box(10, 1, -3, 12, 1, -3, "minecraft:crafting_table")
    # porte sud, bureau du plan au nord
    c.box(-1, 1, 7, 1, 3, 7, AIR)
    c.box(-2, 4, 8, 2, 4, 8, DALLE)
    c.set(0, 1, -5, "minecraft:lectern[facing=south]")
    c.coffre(3, -4, "south")
    for x in (-2, 2):
        c.set(x, 1, -5, SOMBRE)
        c.set(x, 2, -5, LANTERNE)
    c.sentinelle(0, 1, 3, "sapcaster")
    # aire d'atterrissage au sud
    for x in range(-5, 6):
        for z in range(9, 16):
            d = math.hypot(x, z - 12)
            if d <= 4.4:
                c.set(x, 0, z, LAINE if 2.6 < d <= 3.5 else SOMBRE if d > .8 else LAMPE)
            if z in (9, 15) and abs(x) == 5:
                c.set(x, 1, z, LANTERNE)
                c.set(x, 0, z, SOMBRE)
    # tour d'antenne au nord-ouest, parabole tombée au nord-est
    for y in range(1, 13):
        for dx, dz in ((0, 0), (2, 0), (0, 2), (2, 2)):
            c.set(-12 + dx, y, -12 + dz, BARREAU)
        if y % 4 == 0:
            c.box(-12, y, -12, -10, y, -10, SOMBRE)
    c.set(-11, 13, -11, LAMPE)
    for x in range(7, 14):
        for z in range(-13, -6):
            d = math.hypot(x - 10, z + 10)
            if d <= 3.2:
                c.set(x, 1 + max(0, int(round((x - 10) * .6 + d * .5))), z, LISSE if d > 1 else SOMBRE)
    c.delabrer(.07, 4)
    c.ensabler(260, 14)
    c.degager(15, 15, 13, 4)
    return c


def _rotor(c, x, y, z, debout=True):
    """Un moteur en bout d'aile : mât et pales en croix de deux blocs ; tombé, la croix est à plat au sol."""
    if debout:
        c.set(x, y, z, SOMBRE)
        c.set(x, y + 1, z, BARREAU)
        y += 2
    c.set(x, y, z, SOMBRE)
    for d in (1, 2):
        for dx, dz in ((d, 0), (-d, 0), (0, d), (0, -d)):
            c.set(x + dx, y, z + dz, SOMBRE_DALLE)


def _nez(c, x, y, z):
    """La proue : lentille de laiton entre deux joues de cuivre, mâchoire sombre dessous."""
    c.set(x, y, z, WRECK)
    c.set(x - 1, y, z, CUIVRE_DALLE)
    c.set(x + 1, y, z, CUIVRE_DALLE)
    c.set(x, y - 1, z, SOMBRE)


def _derive(c, x, y, z):
    """La queue : une dérive en gradin, ses empennages et sa balise, ce qu'on voit de loin."""
    c.box(x, y, z, x, y + 2, z, CUIVRE_VERT)
    c.box(x, y, z + 1, x, y + 1, z + 1, CUIVRE_VERT)
    c.set(x, y + 3, z, LANTERNE)
    for dx in (-2, -1, 1, 2):
        c.set(x + dx, y, z, VERT_DALLE)


def epave(variante):
    c = Chantier(7 if variante == "a" else 13)
    c.sol(8, 9, bruit=False)
    for z in range(-9, -3):                                   # sillon de la chute
        for x in (-1, 0, 1):
            c.set(x, 0, z, DEEP)
    if variante == "a":
        c.box(-1, 1, -1, 1, 2, 2, CUIVRE)                     # coque
        c.box(0, 3, -1, 0, 3, 1, CUIVRE)
        _nez(c, 0, 2, 3)
        c.box(0, 1, -4, 0, 1, -2, CUIVRE)                     # poutre de queue
        _derive(c, 0, 2, -4)
        c.box(-4, 2, 0, -2, 2, 1, VERT_DALLE)                 # aile tendue, moteur debout
        _rotor(c, -5, 1, 0)
        c.box(2, 1, 0, 3, 1, 1, VERT_DALLE)                   # aile rompue, moteur à plat
        _rotor(c, 6, 1, 2, debout=False)
        c.set(2, 1, -5, DEBRIS)
        c.set(-2, 1, -7, DEBRIS)
        c.set(3, 1, -2, SOMBRE_DALLE)
    else:
        c.box(-1, 1, 3, 1, 2, 5, CUIVRE)                      # moitié avant
        c.box(0, 3, 3, 0, 3, 4, CUIVRE)
        _nez(c, 0, 2, 6)
        c.box(2, 2, 3, 3, 2, 4, VERT_DALLE)
        _rotor(c, 5, 1, 3)
        c.box(-1, 1, -5, 1, 2, -3, CUIVRE)                    # moitié arrière, déportée
        _derive(c, 0, 3, -5)
        c.box(-3, 1, -4, -2, 1, -3, VERT_DALLE)
        _rotor(c, -5, 1, -2, debout=False)
        c.set(0, 1, 0, DEBRIS)
        c.set(-1, 1, 1, DEBRIS)
        c.set(1, 1, -1, SOMBRE_DALLE)
        for z in range(-2, 3):                                # la déchirure
            c.set(0, 0, z, DEEP)
    c.ensabler(6, 3)
    c.degager(8, 9, 7, 2)
    return c


STRUCTURES = {"outpost_small": petit_avant_poste, "outpost_large": grand_avant_poste,
              "messenger_wreck_a": lambda: epave("a"), "messenger_wreck_b": lambda: epave("b")}


# ------------------------------------------------------------------ aperçu

def _aplat(color, grain=6, motif=None, alpha=255):
    rng = np.random.default_rng(sum(color))
    a = np.zeros((16, 16, 4), np.float32)
    a[..., :3] = color
    a[..., :3] += rng.integers(-grain, grain + 1, (16, 16))[..., None]
    a[..., 3] = alpha
    if motif:
        motif(a)
    np.clip(a, 0, 255, out=a)
    return a


def _cadre(k):
    def f(a):
        for line in (a[0, :], a[:, 0]):
            line[..., :3] *= 1 + k
        for line in (a[15, :], a[:, 15]):
            line[..., :3] *= 1 - k
    return f


def _joints(step):
    def f(a):
        for y in range(step - 1, 16, step):
            a[y, :, :3] *= .72
            for x in range((y // step) % 2 * 4 + 3, 16, 8):
                a[y - step + 1:y, x, :3] *= .76
    return f


def _grille(a):
    a[3::4, :, :3] = (150, 180, 230)
    a[:, 3::4, :3] = (150, 180, 230)


def _vitre(a):
    _cadre(.35)(a)
    a[1:15, 1:15, 3] = 90
    for i in range(3, 9):
        a[i, 11 - i, :] = (255, 255, 255, 190)


def _bois(a):
    _joints(5)(a)
    a[6:10, 6:10, :3] = (255, 196, 108)


def textures():
    mod = {n: np.asarray(pixels.bloc(n.split(":")[1]), np.float32) for n in (REG, STONE, DEEP, WRECK, DEBRIS)}
    mc = {
        FER: _aplat((196, 202, 214), 4, _cadre(.22)), DALLE: _aplat((150, 154, 164), 5, _cadre(.2)),
        LISSE: _aplat((150, 154, 164), 5, _cadre(.14)), SOMBRE: _aplat((66, 68, 80), 4, _cadre(.28)),
        VITRE: _aplat((190, 206, 226), 3, _vitre), SOLAIRE: _aplat((40, 70, 150), 4, _grille),
        CUIVRE_DALLE: _aplat((178, 112, 86), 7, _joints(4)), VERT_DALLE: _aplat((108, 146, 116), 8, _joints(4)),
        SOMBRE_DALLE: _aplat((66, 68, 80), 4, _cadre(.28)),
        BARREAU: _aplat((120, 128, 146), 6), LAMPE: _aplat((214, 244, 248), 12, _cadre(.18)),
        LANTERNE: _aplat((62, 230, 196), 10, _cadre(.3)), CUIVRE: _aplat((178, 112, 86), 7, _joints(4)),
        CUIVRE_VERT: _aplat((108, 146, 116), 8, _joints(4)), LAINE: _aplat((224, 118, 52), 4),
        "minecraft:chest": _aplat((150, 106, 52), 6, _bois), "minecraft:barrel": _aplat((128, 96, 58), 6, _joints(4)),
        "minecraft:crafting_table": _aplat((158, 118, 70), 8, _joints(4)),
        "minecraft:lectern": _aplat((170, 130, 76), 6, _cadre(.25)),
    }
    return {**mod, **mc}


FORMES = {DALLE: (0, 0, 0, 16, 8, 16), CUIVRE_DALLE: (0, 0, 0, 16, 8, 16), VERT_DALLE: (0, 0, 0, 16, 8, 16),
          SOMBRE_DALLE: (0, 0, 0, 16, 5, 16), BARREAU: (7, 0, 7, 9, 16, 9), LANTERNE: (5, 0, 5, 11, 8, 11),
          "minecraft:chest": (1, 0, 1, 15, 14, 15), "minecraft:lectern": (3, 0, 3, 13, 15, 13)}
BRILLE = {LAMPE, LANTERNE}


def faces_de(blocks, tex):
    plein = {k for k, s in blocks.items() if s != AIR and s.split("[")[0] not in FORMES and s != VITRE}
    out = []
    for (x, y, z), state in blocks.items():
        bid = state.split("[")[0]
        if bid == AIR:
            continue
        t = tex[bid]
        glow = np.full((16, 16), 1.0 if bid in BRILLE else 0.0, np.float32)
        if bid in (WRECK, REG, STONE, DEEP, DEBRIS):
            glow = ((t[..., 1] > 200) & (t[..., 0] < 120)).astype(np.float32)
        x0, y0, z0, x1, y1, z1 = FORMES.get(bid, (0, 0, 0, 16, 16, 16))
        low, high = (x * 16 + x0, y * 16 + y0, z * 16 + z0), (x * 16 + x1, y * 16 + y1, z * 16 + z1)
        for name, (a, b, c, d, _, _, n) in boites.FACES.items():
            nb = (x + n[0], y + n[1], z + n[2])
            if bid not in FORMES and (nb in plein or (bid == VITRE and blocks.get(nb) == VITRE)):
                continue
            pts = np.array([[high[k] if corner[k] else low[k] for k in range(3)] for corner in (a, b, c, d)], float)
            out.append((pts, np.array(n, float), t, glow))
    return out


def vue(faces, yaw, pitch, w, h):
    lo, hi = boites.projected_bounds(faces, yaw, pitch)
    scale = min(w * .96 / (hi[0] - lo[0]), h * .96 / (hi[1] - lo[1]))
    center = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
    img, glow = boites.render(faces, yaw, pitch, scale * 2, w * 2, h * 2, center)
    return img.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA"), glow.resize((w, h), Image.LANCZOS)


def exporter(art):
    """Écrit les .schem et rend {nom: (chantier, résumé)}."""
    construits = {}
    for nom, fabrique in STRUCTURES.items():
        c = fabrique()
        info = rendu_lib.write_schem(str(art / "schem" / f"{nom}.schem"), c.blocks, metadata={"Nom": nom},
                                     markers=c.markers)
        print(nom, info)
        construits[nom] = (c, info)
    return construits


def planche(out, art, toile, cadre, paragraphe, sauver):
    tex = textures()
    construits = exporter(art)

    def fiche(canvas, glowmap, nom, titre, role, box, vh):
        c, info = construits[nom]
        x, y, w, h = box
        lx, ly, lz = info["taille"]
        cadre(canvas, box, titre, boites.AURORE, f"{lx} × {ly} × {lz} blocs")
        faces = faces_de(c.blocks, tex)
        plan = {k: v for k, v in c.blocks.items() if k[1] <= 3}
        vw = (w - 30) // 3
        for i, (label, f, yaw, pitch) in enumerate((("sud-est", faces, -42, 28), ("nord-ouest", faces, 138, 28),
                                                    ("coupe vue de haut", faces_de(plan, tex), 0, 90))):
            img, glow = vue(f, yaw, pitch, vw, vh)
            from eg import m14g
            m14g.coller(canvas, glowmap, (img, glow), (x + 15 + i * vw, y + 58))
            ImageDraw.Draw(canvas).text((x + 15 + i * vw + vw // 2, y + 76 + vh), label, font=m14g.texte(19),
                                        fill=m14g.GRIS, anchor="ms")
        coffres = sum(m["type"] == "loot_chest" for m in c.markers)
        gardes = sum(m["type"] == "sentinel" for m in c.markers)
        extra = f"  Coffres : {coffres}. Sentinelles : {gardes}." if coffres or gardes else ""
        paragraphe(canvas, x + 20, y + h - 64, w - 40, role + extra, 20)

    canvas = toile("Les avant-postes de la Lune (aperçu : blocs du jeu imités par des aplats)", 1480)
    glowmap = Image.new("RGB", canvas.size)
    fiche(canvas, glowmap, "outpost_small", "Petit avant-poste",
          "Un abri pressurisé abandonné, son mât et ses panneaux, à demi ensablé.", (28, 134, 1544, 560), 400)
    fiche(canvas, glowmap, "outpost_large", "Grand avant-poste",
          "Hall à verrière, deux modules, pupitre du plan, aire d'atterrissage, tour d'antenne et parabole tombée.",
          (28, 710, 1544, 750), 590)
    sauver(canvas, glowmap, out, "espace_7_avant_postes.png")

    canvas = toile("Les épaves de Messager (aperçu : blocs du jeu imités par des aplats)", 1070)
    glowmap = Image.new("RGB", canvas.size)
    fiche(canvas, glowmap, "messenger_wreck_a", "Épave A", "Messager planté dans son sillon : un rotor encore debout, l'autre aile pliée au sol.",
          (28, 134, 1544, 450), 300)
    fiche(canvas, glowmap, "messenger_wreck_b", "Épave B", "Messager rompu en deux à l'impact.",
          (28, 600, 1544, 450), 300)
    sauver(canvas, glowmap, out, "espace_8_epaves.png")
