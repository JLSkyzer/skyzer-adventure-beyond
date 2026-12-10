"""Textures 16×16 de la Cité (blocs, objets) et ciels. Tout est peint ici : aucune texture n'est lue.

``bloc(nom)`` et ``icone(nom)`` rendent une image RGBA ; ``anneaux()`` et ``aurore()`` les deux ciels.
"""
import math

import numpy as np
from PIL import Image, ImageDraw

AUBE = (255, 122, 69)
AUBE_PALE = (255, 190, 140)
CIEL = (56, 189, 248)
VIOLET = (168, 85, 247)
VIOLET_NUIT = (127, 119, 221)
TEXTE = (232, 238, 252)

PIERRE = (46, 52, 82)
PIERRE_HAUTE = (112, 128, 174)
PIERRE_BASSE = (24, 28, 48)


def _base(color, grain, seed, alpha=255):
    rng = np.random.default_rng(seed)
    a = np.zeros((16, 16, 4), np.float32)
    a[..., :3] = color
    a[..., :3] += rng.integers(-grain, grain + 1, (16, 16))[..., None]
    a[..., 3] = alpha
    return a, rng


def _img(a):
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")


def _px(a, x, y, color, alpha=255):
    if 0 <= x < 16 and 0 <= y < 16:
        a[y, x, :3] = color
        a[y, x, 3] = alpha


def _ligne(a, pts, color, alpha=255):
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1):
            _px(a, round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), color, alpha)


def _taches(a, rng, color, n, taille=2):
    for _ in range(n):
        x, y = int(rng.integers(16)), int(rng.integers(16))
        for _ in range(taille):
            _px(a, x % 16, y % 16, color)
            x += int(rng.integers(-1, 2))
            y += int(rng.integers(-1, 2))


def pierre():
    a, rng = _base(PIERRE, 4, 1)
    _taches(a, rng, (58, 66, 98), 14, 4)
    _taches(a, rng, PIERRE_BASSE, 9, 3)
    _taches(a, rng, (112, 150, 204), 3, 1)
    return a


def polie():
    a, rng = _base((86, 100, 142), 2, 2)
    _taches(a, rng, (96, 110, 154), 6, 5)
    a[0, :, :3] = PIERRE_HAUTE
    a[:, 0, :3] = PIERRE_HAUTE
    a[15, :, :3] = PIERRE_BASSE
    a[:, 15, :3] = PIERRE_BASSE
    return a


def briques():
    """Appareil en quinconce : quatre assises de 4 px, joints décalés d'une assise à l'autre."""
    a, rng = _base((66, 76, 114), 3, 3)
    _taches(a, rng, (76, 88, 128), 12, 3)
    _taches(a, rng, (56, 64, 98), 8, 3)
    for rang, joints in enumerate(((7, 15), (3, 11), (7, 15), (3, 11))):
        y0 = rang * 4
        a[y0, :, :3] = np.clip(a[y0, :, :3] + 12, 0, 255)
        a[y0 + 3, :, :3] = PIERRE_BASSE
        for x in joints:
            a[y0:y0 + 3, x, :3] = PIERRE_BASSE
    return a


def briques_fendues():
    a = briques()
    _ligne(a, [(3, 0), (5, 4), (4, 7), (7, 11), (6, 15)], (12, 14, 28))
    _ligne(a, [(5, 4), (9, 5), (11, 3)], (12, 14, 28))
    _ligne(a, [(13, 9), (11, 12), (12, 14)], (12, 14, 28))
    _ligne(a, [(4, 1), (6, 5)], (108, 190, 236))
    return a


def sculptee():
    a = polie()
    for k in range(6):
        for dx, dy in ((k, 6 - k), (-k, 6 - k), (k, k - 6), (-k, k - 6)):
            _px(a, 8 + dx if dx > 0 else 7 + dx, 8 + dy if dy > 0 else 7 + dy, AUBE)
    for x in range(6, 10):
        for y in range(6, 10):
            _px(a, x, y, VIOLET_NUIT if (x, y) not in ((7, 7), (8, 7)) else TEXTE)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        _px(a, x, y, AUBE_PALE)
    return a


def givre():
    a, rng = _base((150, 200, 236), 6, 4)
    for pts in ([(0, 3), (5, 6), (7, 12), (11, 15)], [(5, 6), (11, 4), (15, 7)], [(7, 12), (2, 14)],
                [(11, 4), (12, 0)]):
        _ligne(a, pts, (226, 244, 255))
    _taches(a, rng, (108, 156, 214), 8, 3)
    for x, y in ((3, 9), (12, 10), (9, 2)):
        _px(a, x, y, (255, 255, 255))
    return a


def verre():
    a, _ = _base((156, 128, 236), 0, 5, 56)
    for x in range(16):
        for y in (0, 15):
            _px(a, x, y, (150, 130, 230), 230)
            _px(a, y, x, (150, 130, 230), 230)
    _ligne(a, [(3, 9), (9, 3)], TEXTE, 200)
    _ligne(a, [(4, 12), (12, 4)], (200, 188, 255), 150)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        _px(a, x, y, AUBE_PALE)
    return a


def _plante(brins, graine):
    a = np.zeros((16, 16, 4), np.float32)
    for pts, sombre, clair in brins:
        _ligne(a, pts, sombre)
        _px(a, *pts[-1], clair)
        _px(a, pts[-2][0], pts[-2][1], clair)
    return a


def herbe():
    s, c = (96, 150, 206), (206, 240, 255)
    return _plante([([(3, 15), (3, 11), (1, 7)], s, c), ([(5, 15), (6, 10), (5, 5)], (120, 176, 224), c),
                    ([(8, 15), (8, 9), (10, 3)], s, c), ([(10, 15), (11, 11), (13, 8)], (120, 176, 224), c),
                    ([(12, 15), (12, 12), (11, 9)], s, c)], 0)


def fougere():
    a = np.zeros((16, 16, 4), np.float32)
    _ligne(a, [(8, 15), (8, 8), (7, 2)], (60, 120, 190))
    for y, l in ((12, 6), (9, 5), (6, 4), (4, 2)):
        for s in (-1, 1):
            _ligne(a, [(8, y), (8 + s * l, y - 3)], (104, 190, 236))
            _px(a, 8 + s * l, y - 3, (214, 244, 255))
            _px(a, 8 + s * (l // 2), y - 3, (140, 214, 250))
    _px(a, 7, 1, TEXTE)
    return a


def fleur():
    a = np.zeros((16, 16, 4), np.float32)
    _ligne(a, [(8, 15), (8, 11), (7, 8)], (86, 120, 170))
    _ligne(a, [(8, 12), (11, 10), (12, 11)], (110, 160, 206))
    for dx, dy in ((0, -4), (4, -1), (-4, -1), (2, 3), (-2, 3)):
        _ligne(a, [(7, 6), (7 + dx, 6 + dy)], (196, 150, 255))
        _px(a, 7 + dx, 6 + dy, (232, 214, 255))
        _px(a, 7 + dx // 2 + (1 if dx == 0 else 0), 6 + dy // 2, (216, 186, 255))
    for x, y in ((7, 6), (8, 6), (7, 5)):
        _px(a, x, y, AUBE_PALE)
    return a


def amas():
    a = np.zeros((16, 16, 4), np.float32)
    im = _img(a)
    d = ImageDraw.Draw(im)
    for poly, c in (([(2, 15), (1, 9), (3, 7), (6, 15)], (118, 62, 190)),
                    ([(5, 15), (5, 4), (8, 1), (10, 5), (10, 15)], VIOLET),
                    ([(10, 15), (11, 8), (14, 6), (14, 10), (13, 15)], (140, 76, 220))):
        d.polygon(poly, fill=c + (255,), outline=(72, 34, 128, 255))
    for x0, y0, x1, y1 in ((7, 3, 7, 13), (3, 10, 4, 14), (12, 9, 12, 13)):
        d.line([(x0, y0), (x1, y1)], fill=(226, 196, 255, 255))
    d.point((8, 2), fill=(255, 255, 255, 255))
    return np.asarray(im, np.float32).copy()


def lanterne(allumee):
    a = polie()
    coeur, halo = ((200, 244, 255), CIEL) if allumee else ((44, 56, 92), (34, 42, 70))
    for y in range(3, 13):
        for x in range(3, 13):
            d = abs(x - 7.5) + abs(y - 7.5)
            _px(a, x, y, coeur if d < 3 else halo if d < 5.5 else PIERRE_BASSE)
    for x in range(3, 13):
        _px(a, x, 7, PIERRE_BASSE)
        _px(a, x, 8, PIERRE_BASSE) if x in (3, 12) else None
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        _px(a, x, y, AUBE if allumee else (96, 62, 60))
    return a


def pont(allume):
    couleur, alpha = ((92, 206, 250), 150) if allume else ((80, 100, 150), 46)
    a, _ = _base(couleur, 4 if allume else 2, 7, alpha)
    for i in range(16):
        for j in (0, 15):
            _px(a, i, j, (214, 246, 255) if allume else (110, 132, 186), 235 if allume else 120)
    for y in range(2, 14):
        if allume and (y % 4) in (0, 1):
            for x in range(4, 12):
                if abs(x - 7.5) < 4 - (y % 4):
                    _px(a, x, y, TEXTE, 220)
        elif not allume and y % 4 == 0:
            for x in (7, 8):
                _px(a, x, y, (130, 150, 205), 130)
    return a


def ancre():
    a = polie()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if 4 <= d < 6:
                _px(a, x, y, AUBE)
            elif d < 4:
                _px(a, x, y, PIERRE_BASSE)
    for x, y in ((7, 5), (8, 5), (7, 6), (8, 6), (6, 7), (9, 7), (7, 7), (8, 7), (7, 8), (8, 8), (7, 9), (8, 9)):
        _px(a, x, y, CIEL)
    _px(a, 7, 6, TEXTE)
    return a


def phare():
    a = sculptee()
    for y in range(4, 12):
        for x in range(4, 12):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d < 5:
                _px(a, x, y, TEXTE if d < 2 else AUBE_PALE if d < 3.5 else AUBE)
    return a


def autel():
    a = pierre()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if 5.5 <= d < 7:
                _px(a, x, y, VIOLET)
            elif d < 3:
                _px(a, x, y, (60, 22, 96))
    _ligne(a, [(7, 2), (8, 5), (6, 8), (9, 10), (8, 13)], AUBE)
    _ligne(a, [(7, 7), (7, 8)], TEXTE)
    return a


def porte():
    a = briques()
    for y in range(1, 15):
        for x in range(3, 13):
            _px(a, x, y, (34, 30, 58))
        _px(a, 7, y, VIOLET_NUIT)
        _px(a, 8, y, (60, 50, 110))
    for x in range(3, 13):
        _px(a, x, 1, AUBE)
        _px(a, x, 14, AUBE)
    for y in range(1, 15):
        _px(a, 2, y, AUBE)
        _px(a, 13, y, AUBE)
    for x, y in ((6, 7), (9, 7), (7, 6), (8, 6), (7, 9), (8, 9), (6, 8), (9, 8)):
        _px(a, x, y, CIEL)
    return a


BLOCS = {
    "skyzer_stone": pierre, "polished_skyzer_stone": polie, "skyzer_bricks": briques,
    "cracked_skyzer_bricks": briques_fendues, "chiseled_skyzer_stone": sculptee, "eternal_frost": givre,
    "fusion_glass": verre, "crystal_grass": herbe, "crystal_fern": fougere, "frozen_bloom": fleur,
    "memory_crystal_cluster": amas, "city_lamp": lambda: lanterne(False), "city_lamp_lit": lambda: lanterne(True),
    "light_bridge_segment": lambda: pont(True), "light_bridge_segment_off": lambda: pont(False),
    "light_bridge_anchor": ancre, "quarter_beacon": phare, "rupture_altar": autel, "sanctum_door": porte,
}
# couleurs qui luisent (pour les planches)
LUISANTS = {"city_lamp_lit", "light_bridge_segment", "frozen_bloom", "memory_crystal_cluster"}


def bloc(nom):
    return _img(BLOCS[nom]())


def icone(nom):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    if nom == "eternal_frost_shard":
        d.polygon([(3, 14), (5, 8), (11, 1), (13, 2), (10, 10), (5, 15)], fill=(150, 210, 246, 255),
                  outline=(56, 100, 160, 255))
        d.line([(5, 12), (11, 3)], fill=(236, 250, 255, 255))
        d.polygon([(10, 14), (11, 10), (14, 8), (13, 13)], fill=(188, 228, 252, 255), outline=(56, 100, 160, 255))
    else:
        d.polygon([(8, 0), (13, 5), (11, 12), (8, 15), (4, 11), (3, 5)], fill=(168, 85, 247, 255),
                  outline=(66, 28, 118, 255))
        d.polygon([(8, 2), (10, 6), (8, 12), (6, 6)], fill=(212, 164, 255, 255))
        d.line([(8, 4), (8, 9)], fill=(255, 255, 255, 255))
        d.point((12, 2), fill=(255, 190, 140, 255))
        d.point((2, 13), fill=(56, 189, 248, 255))
    return im


def anneaux(taille=256):
    """Anneaux de débris de la Cité, vus de biais, fond transparent."""
    rng = np.random.default_rng(17)
    a = np.zeros((taille, taille, 4), np.float32)
    y, x = np.mgrid[0:taille, 0:taille]
    c = (taille - 1) / 2
    d = np.hypot(x - c, (y - c) / .34) / c
    for r0, r1, color, alpha in ((.55, .62, VIOLET_NUIT, 200), (.64, .78, (150, 180, 255), 150),
                                 (.80, .83, AUBE_PALE, 190), (.86, .96, VIOLET, 110)):
        m = (d >= r0) & (d < r1)
        a[m, :3] = color
        a[m, 3] = alpha * (0.65 + 0.35 * np.sin(d[m] * 190))
    for _ in range(260):
        ang, r = rng.random() * math.tau, .55 + rng.random() * .43
        px, py = int(c + math.cos(ang) * r * c), int(c + math.sin(ang) * r * c * .34)
        s = int(rng.integers(1, 3))
        a[max(0, py - s // 2):py + s, max(0, px - s // 2):px + s] = (236, 242, 255, 235)
    return _img(a)


def aurore(w=256, h=96):
    """Rubans d'aurore violette et cyan, fond transparent."""
    a = np.zeros((h, w, 4), np.float32)
    xs = np.arange(w)
    for k, (c0, c1, base, amp, f, haut) in enumerate(((VIOLET, CIEL, 46, 13, 1.6, 40), (CIEL, (62, 230, 196), 66, 9, 2.7, 30),
                                                      (VIOLET_NUIT, VIOLET, 30, 8, 3.8, 24))):
        pied = base + amp * np.sin(xs / w * math.tau * f + k * 2)
        for x in range(w):
            bord = min(1.0, min(x, w - 1 - x) / 48)
            strie = .62 + .38 * math.sin(x * .55 + k * 4) * math.sin(x * .17 + k)
            for y in range(h):
                t = (pied[x] - y) / haut
                if 0 <= t <= 1:
                    alpha = 190 * (1 - t) ** 1.6 * strie * bord
                    if alpha > a[y, x, 3]:
                        a[y, x, :3] = [c0[i] + (c1[i] - c0[i]) * t for i in range(3)]
                        a[y, x, 3] = alpha
    return _img(a)
