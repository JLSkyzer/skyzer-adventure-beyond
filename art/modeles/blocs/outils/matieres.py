"""Matières peintes texel par texel (1 texel = 1 unité de bloc), palette d'IDENTITE.md. Aucune texture n'est lue.

Une matière est appelée par paint(face, w, h, ox, oy) : (ox, oy) = position du coin haut gauche de la face dans la
grille 16 x 16 du bloc, ce qui rend les motifs raccordables d'un élément (et d'un bloc) à l'autre.
"""
import math
import zlib

import numpy as np

NUIT = (11, 15, 26)
ENCRE = (22, 27, 44)
ARDOISE = (46, 56, 84)
ARDOISE_C = (78, 94, 130)
ACIER = (122, 140, 176)
GLACE = (188, 214, 242)
TEXTE = (232, 238, 252)
AUBE = (255, 122, 69)
AUBE_F = (162, 66, 56)
AUBE_C = (255, 184, 130)
AURORE = (62, 230, 196)
AURORE_F = (22, 112, 112)
AURORE_C = (186, 255, 234)
BOIS = (94, 62, 84)
BOIS_F = (58, 40, 60)
BOIS_C = (138, 94, 104)
LAITON = (190, 110, 62)
LAITON_C = (232, 158, 96)
PARCHEMIN = (226, 214, 196)
INDIGO = (58, 48, 120)
VIOLET = (142, 112, 236)
VIOLET_C = (204, 188, 255)
RUPTURE = (255, 72, 104)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


class Mat:
    def __init__(self, name, fn, glow=False):
        self.name, self.fn, self.glow = name, fn, glow

    def paint(self, face, w, h, ox, oy):
        rng = np.random.default_rng(zlib.crc32(f"{self.name}:{face}:{ox}:{oy}:{w}:{h}".encode()))
        img = np.zeros((h, w, 4), np.float32)
        img[..., 3] = 255
        self.fn(img, face, w, h, ox, oy, rng)
        np.clip(img, 0, 255, out=img)
        return img.astype(np.uint8)


def fill(img, color):
    img[..., :3] = color


def grain(img, rng, n):
    if n:
        h, w = img.shape[:2]
        img[..., :3] += rng.integers(-n, n + 1, (h, w))[..., None]


def bevel(img, hi=34, lo=34):
    """Arête éclairée en haut et à gauche, ombrée en bas et à droite."""
    h, w = img.shape[:2]
    if hi == 0 and lo == 0:
        return
    if h > 1:
        img[0, :, :3] += hi
        img[-1, :, :3] -= lo
    if w > 1:
        img[1 if h > 1 else 0:, 0, :3] += hi * .5
        img[:-1 if h > 1 else None, -1, :3] -= lo * .6


def vshade(img, oy, amount=14):
    """Dégradé vertical continu sur la hauteur du bloc."""
    for y in range(img.shape[0]):
        img[y, :, :3] += amount * (.5 - (oy + y) / 15.0)


def dot(img, x, y, color, alpha=None):
    h, w = img.shape[:2]
    if 0 <= x < w and 0 <= y < h:
        img[y, x, :3] = color
        if alpha is not None:
            img[y, x, 3] = alpha


# ------------------------------------------------------------------ familles de matières

def metal(color, name=None, rivets=False, hi=36, lo=34, n=4, shade=12):
    def f(img, face, w, h, ox, oy, rng):
        fill(img, color)
        grain(img, rng, n)
        if face not in ("up", "down"):
            vshade(img, oy, shade)
        # rayures discrètes
        for _ in range(int(w * h / 40)):
            x, y = int(rng.integers(w)), int(rng.integers(h))
            for i in range(int(rng.integers(2, 4))):
                if x + i < w:
                    img[y, x + i, :3] += 11
        bevel(img, hi, lo)
        if rivets and w >= 5 and h >= 5:
            for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
                dot(img, x, y, mix(color, TEXTE, .5))
                dot(img, x + 1, y + 1, mix(color, NUIT, .5)) if x + 1 < w - 1 and y + 1 < h - 1 else None
    return Mat(name or f"metal{color}{rivets}", f)


def panneau(color, name=None, trim=None, vents=False, brace=False, n=3):
    """Tôle à cadre : bord sombre, gorge, plat central ; ouïes ou croisillon en option."""
    def f(img, face, w, h, ox, oy, rng):
        fill(img, color)
        grain(img, rng, n)
        vshade(img, oy, 10)
        bevel(img, 30, 36)
        if w >= 6 and h >= 5:
            img[1, 1:w - 1, :3] -= 26
            img[1:h - 1, 1, :3] -= 18
            img[h - 2, 1:w - 1, :3] += 22
            img[2:h - 2, w - 2, :3] += 14
            if trim:
                img[h - 3 if h >= 7 else h - 2, 3:w - 3, :3] = trim
        if vents and w >= 6 and h >= 6:
            for y in range(2, h - 3, 2):
                img[y, 3:w - 3, :3] = mix(color, NUIT, .7)
                img[y + 1, 3:w - 3, :3] += 16
        if brace and w >= 8 and h >= 8:
            for i in range(2, min(w, h) - 2):
                for x in (i, w - 1 - i):
                    dot(img, x, i, mix(color, TEXTE, .22))
                    dot(img, x, i + 1, mix(color, NUIT, .45)) if i + 1 < h - 2 else None
    return Mat(name or f"panneau{color}{trim}{vents}{brace}", f)


def bois(color, name=None, horizontal=True, plank=4, n=4, nails=False):
    def f(img, face, w, h, ox, oy, rng):
        fill(img, color)
        grain(img, rng, n)
        for y in range(h):
            for x in range(w):
                along, across = (ox + x, oy + y) if horizontal else (oy + y, ox + x)
                board = across // plank
                img[y, x, :3] += ((board * 37) % 5 - 2) * 5
                if across % plank == plank - 1:
                    img[y, x, :3] -= 34
                elif across % plank == 0:
                    img[y, x, :3] += 13
                if (along * 3 + board * 11) % 13 < 3 and across % plank == 1 + board % 2:
                    img[y, x, :3] -= 15
                if (along + board * 7) % 16 == 0:
                    img[y, x, :3] -= 18
        if nails and w > 6 and h > 3:
            for x, y in ((1, 1), (w - 2, 1)):
                dot(img, x, y, mix(color, TEXTE, .45))
        bevel(img, 22, 30)
    return Mat(name or f"bois{color}{horizontal}{plank}", f)


def pierre(color, name=None, specks=None, joints=False, n=6, hi=24, lo=30):
    def f(img, face, w, h, ox, oy, rng):
        fill(img, color)
        for y in range(h):
            for x in range(w):
                X, Y = ox + x, oy + y
                blot = math.sin(X * 1.7 + Y * .6) + math.sin(X * .45 - Y * 1.3 + 2) + math.sin((X + Y) * .8)
                img[y, x, :3] += blot * 4.5
                if joints and (Y % 8 == 7 or (X + (Y // 8) * 5) % 11 == 10):
                    img[y, x, :3] -= 22
        grain(img, rng, n)
        if specks:
            for _ in range(int(w * h * .03 + rng.random())):
                dot(img, int(rng.integers(w)), int(rng.integers(h)), specks)
        bevel(img, hi, lo)
    return Mat(name or f"pierre{color}{specks}{joints}", f)


def lumiere(color, name=None, core=True, n=5):
    """Matière émissive : cœur clair, bords saturés."""
    def f(img, face, w, h, ox, oy, rng):
        fill(img, color)
        if core and w >= 3 and h >= 3:
            for y in range(h):
                for x in range(w):
                    d = max(abs(x - (w - 1) / 2) / (w / 2), abs(y - (h - 1) / 2) / (h / 2))
                    img[y, x, :3] = mix(mix(color, TEXTE, .55), color, min(1, d * 1.15))
        elif w * h > 1:
            img[0, :, :3] = mix(color, TEXTE, .45)
        grain(img, rng, n)
    return Mat(name or f"lum{color}{core}", f, glow=True)


def cristal(color, name=None, glow=False, facets=5):
    """Facettes obliques, arête claire, éclat."""
    def f(img, face, w, h, ox, oy, rng):
        dark, light = mix(color, NUIT, .42), mix(color, TEXTE, .55)
        for y in range(h):
            for x in range(w):
                X, Y = ox + x, oy + y
                k = (X * 2 + Y) // facets
                tone = (k * 3 + (X - Y + 32) // (facets + 2) * 2) % 5
                img[y, x, :3] = (dark, mix(color, NUIT, .2), color, mix(color, TEXTE, .2), color)[tone]
                if (X * 2 + Y) % facets == 0:
                    img[y, x, :3] = mix(color, TEXTE, .38)
        grain(img, rng, 4)
        if h >= 3:
            img[0, :, :3] = light
        if w >= 3:
            img[:, 0, :3] = mix(color, TEXTE, .3)
            img[1:, -1, :3] = dark
        dot(img, min(1, w - 1), min(1, h - 1), TEXTE)
    return Mat(name or f"cristal{color}{glow}{facets}", f, glow=glow)


def sprite(base, art, pal, name, glow=False, stretch=False):
    """Dessin en caractères posé au centre d'une matière ('.' laisse voir le fond)."""
    def f(img, face, w, h, ox, oy, rng):
        base.fn(img, face, w, h, ox, oy, rng)
        ah, aw = len(art), len(art[0])
        x0, y0 = (w - aw) // 2, (h - ah) // 2
        for j, row in enumerate(art):
            for i, c in enumerate(row):
                if c != ".":
                    dot(img, x0 + i, y0 + j, pal[c])
    return Mat(name, f, glow=glow)


def ecran(accent, art, name):
    """Écran allumé : fond profond, balayage, liseré, dessin."""
    def f(img, face, w, h, ox, oy, rng):
        bg = mix(NUIT, accent, .07)
        fill(img, bg)
        img[1::2, :, :3] += 5
        edge = mix(NUIT, accent, .42)
        img[0, :, :3] = edge
        img[-1, :, :3] = edge
        img[:, 0, :3] = edge
        img[:, -1, :3] = edge
        ah, aw = len(art), len(art[0])
        x0, y0 = (w - aw) // 2, (h - ah) // 2
        pal = {"a": accent, "c": mix(accent, TEXTE, .65), "d": mix(accent, NUIT, .35), "o": AUBE, "g": AURORE}
        for j, row in enumerate(art):
            for i, c in enumerate(row):
                if c != ".":
                    dot(img, x0 + i, y0 + j, pal[c])
    return Mat(name, f, glow=True)


def custom(name, fn, glow=False):
    return Mat(name, fn, glow=glow)
