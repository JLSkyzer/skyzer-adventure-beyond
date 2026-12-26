"""Formes et motifs des blasons d'Équipage : un PNG par dessin, en gris, le jeu pose les couleurs.

Gris moyen = la couleur choisie, plus clair = reflet, plus sombre = ombre. Écrit aussi les deux exemples en couleur
copiés dans config/skyzer_beyond/crests/examples/.

Usage : py -I tools/blasons.py
"""
import math
import os
import re

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
SORTIE = os.path.join(RACINE, "src/main/resources/assets/skyzer_beyond/crests")
EXEMPLES = os.path.join(RACINE, "src/main/resources/defaults/skyzer_beyond/crests/examples")
N, SS = 256, 4
E = N * SS / 100.0

SHAPES = {
    "hexagon": "M50 3 91 26 91 74 50 97 9 74 9 26Z",
    "diamond": "M50 2 96 50 50 98 4 50Z",
    "shield": "M9 7H91V52C91 77 70 91 50 98 30 91 9 77 9 52Z",
    "circle": "O50 50 47",
    "tower": "M11 5H28V18H42V5H58V18H72V5H89V95H11Z",
    "star": "M50 2 63 27 90 22 80 48 98 68 71 72 62 98 50 77 38 98 29 72 2 68 20 48 10 22 37 27Z",
    "banner": "M14 4H86V96L50 76 14 96Z",
    "kite": "M50 2C68 10 82 10 92 8 94 48 76 78 50 98 24 78 6 48 8 8 18 10 32 10 50 2Z",
    "octagon": "M30 3H70L97 30V70L70 97H30L3 70V30Z",
    "flame": "M52 2C56 22 88 34 88 64 88 84 72 98 50 98 28 98 12 84 12 64 12 48 22 40 26 26 34 32 36 38 38 44 48 34 52 20 52 2Z",
}
PATTERNS = {
    "chevron": "M0 70 50 34 100 70V90L50 54 0 90Z",
    "band": "M-4 72 72 -4H100L-4 100Z",
    "cross": "M41 0H59V41H100V59H59V100H41V59H0V41H41Z",
    "split": "M50 0H100V100H50Z",
    "leaf": "M50 16C78 34 80 62 52 82L52 48 48 48 48 82C20 62 22 34 50 16Z",
    "stripes": "M0 20H100V36H0ZM0 52H100V68H0ZM0 84H100V100H0Z",
    "quarters": "M50 0H100V50H50ZM0 50H50V100H0Z",
    "crown": "M20 72V34L36 50 50 24 64 50 80 34V72Z",
    "moon": "O50 50 27 O61 43 22",
    "star": "M50 20 58 41 80 42 63 56 69 78 50 65 31 78 37 56 20 42 42 41Z",
    "comet": "O65 35 14 M55 25 14 86 75 45Z",
    "sword": "M50 8 60 22V60H76V70H57V76H60V88H40V76H43V70H24V60H40V22Z",
}


def points(path):
    """Contours d'un chemin SVG simple (M L H V C Z absolus) ou « O cx cy r » pour un disque."""
    tok = re.findall(r"[MLHVCZO]|-?\d+(?:\.\d+)?", path)
    i, cmd, cur, sub, out = 0, None, (0, 0), [], []

    def num():
        nonlocal i
        i += 1
        return float(tok[i - 1])
    while i < len(tok):
        if tok[i].isalpha():
            cmd = tok[i]
            i += 1
            if cmd == "Z":
                out.append(sub)
                sub = []
                continue
            if cmd == "O":
                x, y, r = num(), num(), num()
                out.append([(x + r * math.cos(a / 90 * math.pi), y + r * math.sin(a / 90 * math.pi)) for a in range(180)])
                continue
        if cmd == "H":
            cur = (num(), cur[1])
        elif cmd == "V":
            cur = (cur[0], num())
        elif cmd == "C":
            p = [cur] + [(num(), num()) for _ in range(3)]
            for k in range(1, 24):
                t = k / 24
                sub.append(tuple((1 - t) ** 3 * p[0][d] + 3 * (1 - t) ** 2 * t * p[1][d] + 3 * (1 - t) * t * t * p[2][d]
                                 + t ** 3 * p[3][d] for d in (0, 1)))
            cur = p[3]
        else:
            cur = (num(), num())
        sub.append(cur)
    return out


def mask(path, mode="xor"):
    im = Image.new("1", (N * SS, N * SS))
    for sub in points(path):
        one = Image.new("1", im.size)
        ImageDraw.Draw(one).polygon([(x * E, y * E) for x, y in sub], fill=1)
        im = ImageChops.logical_xor(im, one) if mode == "xor" else ImageChops.logical_or(im, one) if mode == "or" \
            else ImageChops.logical_xor(im, ImageChops.logical_and(im, one)) if im.getbbox() else one
    return im.convert("L").resize((N, N), Image.LANCZOS)


def gear():
    im = Image.new("L", (N * SS, N * SS))
    d = ImageDraw.Draw(im)
    pts = []
    for k in range(8):
        for da, r in ((-15, 25), (-9, 35), (9, 35), (15, 25)):
            a = math.radians(k * 45 + da)
            pts.append(((50 + r * math.cos(a)) * E, (50 + r * math.sin(a)) * E))
    d.polygon(pts, fill=255)
    d.ellipse([39 * E, 39 * E, 61 * E, 61 * E], fill=0)
    return im.resize((N, N), Image.LANCZOS)


def shade(alpha, bevel, depth):
    """Relief : l'arête éclairée en haut à gauche, un dégradé doux du haut vers le bas."""
    a = np.asarray(alpha, dtype=float) / 255
    h = np.asarray(alpha.filter(ImageFilter.GaussianBlur(bevel)), dtype=float) / 255
    gy, gx = np.gradient(h)
    light = -(gx * 0.55 + gy * 0.85) * -bevel * 2.2
    y = np.linspace(0, 1, N)[:, None]
    v = 128 + light * depth + (0.5 - y) * 62
    out = np.zeros((N, N, 4), dtype=np.uint8)
    out[..., 0] = out[..., 1] = out[..., 2] = np.clip(v, 40, 215).round()
    out[..., 3] = (a * 255).round()
    return out


def save(kind, name, alpha, bevel, depth):
    os.makedirs(os.path.join(SORTIE, kind), exist_ok=True)
    rgba = shade(alpha, bevel, depth)
    Image.fromarray(np.dstack([rgba[..., 0], rgba[..., 3]]), "LA").save(os.path.join(SORTIE, kind, name + ".png"), optimize=True)
    return rgba


def colored(rgba, rgb, path):
    """Le même dessin peint : gris moyen → la couleur, comme le fera le jeu."""
    v = rgba[..., :1].astype(float)
    c = np.array(rgb, dtype=float)
    col = np.where(v <= 128, c * v / 128, c + (255 - c) * (v - 128) / 127)
    Image.fromarray(np.dstack([col, rgba[..., 3:]]).round().astype(np.uint8), "RGBA").save(path, optimize=True)


for n, p in SHAPES.items():
    r = save("shapes", n, mask(p), 9, 66)
    if n == "banner":
        os.makedirs(EXEMPLES, exist_ok=True)
        colored(r, (255, 122, 69), os.path.join(EXEMPLES, "shape_example.png"))
for n, p in PATTERNS.items():
    r = save("patterns", n, mask(p, "sub" if n == "moon" else "or" if n == "comet" else "xor"), 5, 58)
    if n == "sword":
        colored(r, (62, 230, 196), os.path.join(EXEMPLES, "pattern_example.png"))
save("patterns", "gear", gear(), 5, 58)
print(sum(os.path.getsize(os.path.join(d, f)) for d, _, fs in os.walk(SORTIE) for f in fs) // 1024, "Kio")
