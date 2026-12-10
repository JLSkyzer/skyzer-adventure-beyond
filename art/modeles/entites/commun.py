"""Matières et motifs communs aux modèles des Gardiens, des Sentinelles et du spawn. Chaîne : art/planches/m14."""
import importlib.util
import math
import sys
from pathlib import Path

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
M14 = HERE.parents[1] / "planches/m14"
sys.path.insert(0, str(M14))

from boites import (AMBRE, AUBE, AURORE, NUIT, RUPTURE, TEXTE, Mat, Model, combine, cracks, gear_mark,  # noqa: E402,F401
                    mix, plates, put, ragged, speckles, stripes)


class Rig(Model):
    """Modèle dont chaque boîte est marquée par son os ; les os gardent les noms des animations du jeu."""

    def __init__(self, name):
        super().__init__(name)
        self.bones = {}      # nom -> (parent, pivot), parents d'abord

    def bone(self, name, pivot, parent="root"):
        self.bones[name] = (parent, pivot)
        return name

    def b(self, bone, x, y, z, w, h, d, mat, rot=None, pivot=None):
        self.box(x, y, z, w, h, d, mat, rot, pivot, tag=bone)

    def side(self, s, bone, x, y, z, w, h, d, mat, rot=None, pivot=None):
        """s = +1 : côté gauche de la créature (+x) ; s = -1 : la boîte symétrique."""
        if s < 0:
            x = -x - w
            rot = (rot[0], -rot[1], -rot[2]) if rot else None
            pivot = (-pivot[0], pivot[1], pivot[2]) if pivot else None
        self.box(x, y, z, w, h, d, mat, rot, pivot, tag=bone)

    def both(self, bone, x, y, z, w, h, d, mat, rot=None, pivot=None):
        for s in (1, -1):
            self.side(s, bone, x, y, z, w, h, d, mat, rot, pivot)


# ------------------------------------------------------------------ motifs

def streaks(dark, light, density=.35):
    """Fil du bois : traits verticaux irréguliers."""
    def f(img, glow, face, w, h, rng):
        if face in ("top", "bottom"):
            return
        for x in range(w):
            if rng.random() > density:
                continue
            col = dark if rng.random() < .65 else light
            y0 = int(rng.integers(h))
            for y in range(y0, min(h, y0 + int(rng.integers(3, max(4, h))))):
                put(img, glow, x, y, col)
    return f


def mossy(color, light, depth=.3):
    """Mousse qui coule depuis le haut."""
    def f(img, glow, face, w, h, rng):
        if face == "bottom":
            return
        if face == "top":
            for y in range(h):
                for x in range(w):
                    if rng.random() < .72:
                        put(img, glow, x, y, color if rng.random() < .8 else light)
            return
        cut = int(rng.integers(0, max(1, int(h * depth)) + 1))
        for x in range(w):
            cut = max(0, min(max(1, int(h * depth)) + 1, cut + int(rng.integers(-1, 2))))
            for y in range(min(h, cut)):
                put(img, glow, x, y, color if (y < cut - 1 and rng.random() < .85) else light)
    return f


def frame(color, faces=("front", "back", "left", "right", "top"), emis=0.0, inset=0):
    """Liseré d'un pixel (bronze, glace...)."""
    def f(img, glow, face, w, h, rng):
        if face not in faces or w < 3 + 2 * inset or h < 3 + 2 * inset:
            return
        for x in range(inset, w - inset):
            put(img, glow, x, inset, color, emis)
            put(img, glow, x, h - 1 - inset, color, emis)
        for y in range(inset, h - inset):
            put(img, glow, inset, y, color, emis)
            put(img, glow, w - 1 - inset, y, color, emis)
    return f


def carved(light, dark, faces=("front", "left", "right", "back")):
    """Panneau en creux : ombre en haut et à gauche, lumière en bas et à droite."""
    def f(img, glow, face, w, h, rng):
        if face not in faces or w < 6 or h < 6:
            return
        for x in range(1, w - 1):
            put(img, glow, x, 1, dark)
            put(img, glow, x, h - 2, light)
        for y in range(2, h - 2):
            put(img, glow, 1, y, dark)
            put(img, glow, w - 2, y, light)
    return f


GLYPHES = (("x.x", ".x.", "xxx", ".x.", ".x."), ("xxx", "..x", ".x.", "x..", "xxx"), (".x.", "x.x", ".x.", ".x.", "x.x"),
           ("x..", "xx.", "x.x", "xx.", "x.."), ("xxx", "x.x", "..x", ".x.", ".x."), (".x.", "xxx", "x.x", "...", "x.x"))


def runes(color, faces=("front",), dim=None, emis=.9):
    """Colonne ou ligne de runes skyzéennes."""
    def f(img, glow, face, w, h, rng):
        if face not in faces or w < 3 or h < 5:
            return
        cols, rows = max(1, (w - 1) // 4), max(1, (h - 1) // 7)
        ox, oy = (w - (cols * 4 - 1)) // 2, (h - (rows * 7 - 2)) // 2
        for j in range(rows):
            for i in range(cols):
                g = GLYPHES[int(rng.integers(len(GLYPHES)))]
                lit = rng.random() > .3
                for y, line in enumerate(g):
                    for x, ch in enumerate(line):
                        if ch == "x":
                            put(img, glow, ox + i * 4 + x, oy + j * 7 + y, color if lit else (dim or color),
                                emis if lit else 0.0)
    return f


def dessin(face_name, rows, colors, glow_chars=""):
    """Dessin au pixel centré sur une face ('.' = on garde le fond)."""
    def f(img, glow, face, w, h, rng):
        if face != face_name:
            return
        ox, oy = (w - len(rows[0])) // 2, (h - len(rows)) // 2
        for y, line in enumerate(rows):
            for x, ch in enumerate(line):
                if ch != ".":
                    put(img, glow, ox + x, oy + y, colors[ch], 1.0 if ch in glow_chars else 0.0, 255)
    return f


def line(img, glow, x0, y0, x1, y1, color, emis=0.0):
    n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
    for i in range(n + 1):
        t = i / n
        put(img, glow, int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t)), color, emis, 255)


def constellation(star, thread, density=.014, faces=None):
    """Points d'étoiles reliés par des fils."""
    def f(img, glow, face, w, h, rng):
        if faces and face not in faces:
            return
        if w < 4 or h < 4:
            return
        pts = [(int(rng.integers(w)), int(rng.integers(h))) for _ in range(max(2, int(w * h * density)))]
        for a, b in zip(pts, pts[1:]):
            if abs(a[0] - b[0]) + abs(a[1] - b[1]) < 12:
                line(img, glow, *a, *b, thread, .15)
        for x, y in pts:
            put(img, glow, x, y, star, 1.0, 255)
    return f


def orbit_star(ring, star, core, face_name="front"):
    """L'emblème : une orbite inclinée autour d'une étincelle à quatre branches."""
    def f(img, glow, face, w, h, rng):
        if face != face_name:
            return
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = min(w, h) / 2 - 1
        c, s = math.cos(math.radians(-28)), math.sin(math.radians(-28))
        for i in range(260):
            a = 2 * math.pi * i / 260
            ex, ey = math.cos(a) * r, math.sin(a) * r * .46
            put(img, glow, int(round(cx + ex * c - ey * s)), int(round(cy + ex * s + ey * c)), ring, .8, 255)
        for y in range(h):
            for x in range(w):
                dx, dy = abs(x - cx), abs(y - cy)
                arm = r * .92
                if (dx / arm) ** .6 + (dy / arm) ** .6 <= 1:
                    put(img, glow, x, y, core if dx + dy < r * .22 else star, 1.0, 255)
    return f


def lens(outer, inner, core, face_name="front"):
    """Lentille ou œil rond sur une face."""
    def f(img, glow, face, w, h, rng):
        if face != face_name:
            return
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = min(w, h) / 2
        for y in range(h):
            for x in range(w):
                d = math.hypot(x - cx, y - cy)
                if d < r * .30:
                    put(img, glow, x, y, core, 1.0, 255)
                elif d < r * .66:
                    put(img, glow, x, y, inner, 1.0, 255)
                elif d < r * .95:
                    put(img, glow, x, y, outer, .6, 255)
        put(img, glow, int(cx - r * .3), int(cy - r * .3), TEXTE, 1.0, 255)
    return f


# ------------------------------------------------------------------ matières

GLACE = (176, 208, 240)
ARDOISE = (74, 86, 116)
BRONZE_C = mix(AUBE, (110, 80, 50), .48)

BRONZE = Mat(BRONZE_C, 8, -26, plates(mix(BRONZE_C, NUIT, .42), 6, mix(AUBE, TEXTE, .5)))
BRONZE_LISSE = Mat(mix(AUBE, (120, 90, 50), .38), 7, -24)
BRONZE_SOMBRE = Mat((104, 66, 52), 8, -18)
FER = Mat((62, 70, 94), 7, -22, plates((42, 48, 68), 5, (120, 134, 170)))
FER_LISSE = Mat((70, 80, 106), 6, -20)
FER_SOMBRE = Mat((34, 39, 56), 5, -8)
VIDE = Mat((8, 9, 16), 2, 0)
SEVE = Mat(AURORE, 10, 0, emissive=True)
SEVE_PALE = Mat(mix(AURORE, TEXTE, .55), 6, 0, emissive=True)
GIVRE = Mat(mix(TEXTE, GLACE, .4), 6, -14)
GIVRE_LUM = Mat(mix(TEXTE, AURORE, .18), 5, 0, emissive=True)
BRAISE = Mat(AUBE, 12, 0, emissive=True)
BRAISE_PALE = Mat(mix(AMBRE, TEXTE, .35), 8, 0, emissive=True)

# pierre taillée des Sentinelles
PIERRE = Mat(ARDOISE, 9, -22, speckles((100, 114, 150), .06))
PIERRE_SOMBRE = Mat((48, 56, 82), 8, -16, speckles((72, 84, 118), .05))
PIERRE_GRAVEE = Mat(ARDOISE, 8, -22, carved((112, 128, 168), (42, 50, 76)))
PIERRE_RUNES = Mat(ARDOISE, 8, -22, combine(carved((112, 128, 168), (42, 50, 76)),
                                             runes(AURORE, ("front", "back"), (50, 120, 124))))
PIERRE_MOUSSE = Mat(ARDOISE, 9, -22, combine(speckles((100, 114, 150), .06),
                                              mossy((28, 128, 112), mix(AURORE, NUIT, .2), .32)))
PLAQUE = Mat((150, 168, 206), 7, -30, combine(carved((196, 212, 240), (98, 112, 150)),
                                              speckles((120, 138, 178), .04)))
PLAQUE_LISSE = Mat((160, 178, 214), 6, -28)


def charger(nom, chemin):
    """Charge un script de la chaîne M14 sous un autre nom (les nôtres s'appellent pareil)."""
    spec = importlib.util.spec_from_file_location(nom, chemin)
    mod = importlib.util.module_from_spec(spec)
    sys.modules[nom] = mod
    spec.loader.exec_module(mod)
    return mod
