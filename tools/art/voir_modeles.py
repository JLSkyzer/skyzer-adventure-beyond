"""Planche des modèles de blocs du mod, sans lancer le jeu (projection isométrique, tampon de profondeur).

    py tools/art/voir_modeles.py sortie.png modele[:rotationY[:x,y,z]][+modele...] ...

Chaque argument est une vignette ; « + » superpose plusieurs modèles, décalés en blocs par x,y,z.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

A = Path(__file__).resolve().parents[2] / "src/main/resources/assets/skyzer_beyond"
S, W = 11, 420
LIGHT = {"up": 1.0, "down": .5, "north": .8, "south": .8, "east": .62, "west": .62}
TEX = {}


def tex(ref):
    if ref not in TEX:
        TEX[ref] = np.asarray(Image.open(A / "textures" / (ref.split(":")[1] + ".png")).convert("RGBA"), float)
    return TEX[ref]


def corners(a, b, side):
    """Quatre coins dans l'ordre (u0,v0) (u1,v0) (u1,v1) (u0,v1) et UV par défaut, comme le jeu."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    return {
        "north": ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], [16 - x1, 16 - y1, 16 - x0, 16 - y0]),
        "south": ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], [x0, 16 - y1, x1, 16 - y0]),
        "west": ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], [z0, 16 - y1, z1, 16 - y0]),
        "east": ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], [16 - z1, 16 - y1, 16 - z0, 16 - y0]),
        "up": ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], [x0, z0, x1, z1]),
        "down": ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], [x0, 16 - z1, x1, 16 - z0]),
    }[side]


def turned(e, p):
    """Rotation propre à une pièce, comme le jeu ; « rescale » l'étire pour remplir son bloc."""
    r = e.get("rotation")
    if not r:
        return p
    a = math.radians(r["angle"])
    k = 1 / math.cos(a) if r.get("rescale") else 1
    o, i = r["origin"], "xyz".index(r["axis"])
    j, l = (i + 1) % 3, (i + 2) % 3
    u, v = p[j] - o[j], p[l] - o[l]
    q = list(p)
    q[j], q[l] = o[j] + (u * math.cos(a) - v * math.sin(a)) * k, o[l] + (u * math.sin(a) + v * math.cos(a)) * k
    return q


def draw(img, zb, name, ry, off):
    m = json.loads((A / "models/block" / f"{name}.json").read_text("utf-8"))
    c, s = round(math.cos(math.radians(ry))), round(math.sin(math.radians(ry)))
    for e in m["elements"]:
        for side, face in e["faces"].items():
            pts, uv = corners(e["from"], e["to"], side)
            uv = face.get("uv", uv)
            out = []
            for x, y, z in (turned(e, q) for q in pts):
                x, z = x - 8, z - 8
                x, z = x * c - z * s, x * s + z * c
                x, y, z = x + off[0] * 16, y - 8 + off[1] * 16, z + off[2] * 16
                # caméra au nord-ouest, au-dessus : le nord (façade) à gauche, l'ouest à droite
                out.append(((-x + z) * .7071, y * .866 + (x + z) * .7071 * .5, (x + z) * .7071 * .866 - y * .5))
            p = np.array(out)
            q = np.stack([p[:, 0] * S * W / 420 * SC + W / 2, W * CY - p[:, 1] * S * W / 420 * SC, p[:, 2]], 1)
            o, eu, ev = q[0], q[1] - q[0], q[3] - q[0]
            det = eu[0] * ev[1] - eu[1] * ev[0]
            if det <= 1e-6:
                continue  # face arrière
            x0, x1 = int(max(0, q[:, 0].min())), int(min(W - 1, q[:, 0].max() + 1))
            y0, y1 = int(max(0, q[:, 1].min())), int(min(W - 1, q[:, 1].max() + 1))
            if x1 < x0 or y1 < y0:
                continue  # hors de la vignette
            X, Y = np.meshgrid(np.arange(x0, x1 + 1), np.arange(y0, y1 + 1))
            dx, dy = X + .5 - o[0], Y + .5 - o[1]
            u, v = (dx * ev[1] - dy * ev[0]) / det, (dy * eu[0] - dx * eu[1]) / det
            t = tex(m["textures"][face["texture"][1:]])
            fu, fv = u, v
            if face.get("rotation") == 90:
                fu, fv = v, 1 - u
            tx = np.clip(((uv[0] + (uv[2] - uv[0]) * fu) / 16 * t.shape[1]).astype(int), 0, t.shape[1] - 1)
            ty = np.clip(((uv[1] + (uv[3] - uv[1]) * fv) / 16 * t.shape[0]).astype(int), 0, t.shape[0] - 1)
            col, d = t[ty, tx], o[2] + eu[2] * u + ev[2] * v
            ok = (u >= 0) & (u < 1) & (v >= 0) & (v < 1) & (col[..., 3] > 20) & (d < zb[y0:y1 + 1, x0:x1 + 1])
            img[y0:y1 + 1, x0:x1 + 1][ok] = col[ok][:, :3] * (1 if "forge_data" in face else LIGHT[side])
            zb[y0:y1 + 1, x0:x1 + 1][ok] = d[ok]


args = sys.argv[2:]
cols = min(4, len(args))
sheet = Image.new("RGB", (cols * W, (len(args) + cols - 1) // cols * W))
for i, a in enumerate(args):
    parts = [p.split(":") for p in a.split("+")]
    offs = [tuple(map(float, p[2].split(","))) if len(p) > 2 else (0, 0, 0) for p in parts]
    big = max(max(o) - min(o) for o in zip(*offs))
    SC, CY = 1.35 / (1 + big * .75), .52 + .06 * (big > 0)
    img, zb = np.full((W, W, 3), (104., 124, 150)), np.full((W, W), 1e9)
    mid = [sum(o[k] for o in offs) / len(offs) for k in range(3)]
    for p, o in zip(parts, offs):
        draw(img, zb, p[0], int(p[1]) if len(p) > 1 and p[1] else 0, [o[k] - mid[k] for k in range(3)])
    sheet.paste(Image.fromarray(img.clip(0, 255).astype("uint8")), (i % cols * W, i // cols * W))
sheet.save(sys.argv[1])
