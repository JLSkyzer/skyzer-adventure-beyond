"""Borne du Réseau v2 : atlas 32x32 + modèle de bloc. Usage : python tools/art/borne_v2.py (écrit dans src/main/resources)."""
import json, os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "skyzer_beyond")
NAVY, NAVY2, NAVY3 = (34, 46, 74), (52, 68, 106), (92, 112, 160)
ORANGE, ORANGE_D = (255, 122, 69), (201, 84, 40)
TEAL, TEAL_D = (62, 230, 196), (13, 148, 136)

def atlas():
    im = Image.new("RGBA", (32, 32), NAVY + (255,))
    d = ImageDraw.Draw(im)
    # A (0,0)-(15,15) : coque sombre, joints, rivets
    d.rectangle([0, 0, 15, 15], fill=NAVY)
    d.rectangle([0, 0, 15, 15], outline=NAVY3)
    d.line([0, 8, 15, 8], fill=NAVY2)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        d.point((x, y), fill=(150, 170, 210))
    d.line([3, 15, 12, 15], fill=ORANGE_D)
    # B (16,0)-(31,15) : dessus plus clair, quadrillage
    d.rectangle([16, 0, 31, 15], fill=NAVY2, outline=NAVY3)
    for i in range(18, 31, 4):
        d.line([i, 1, i, 14], fill=NAVY3); d.line([17, i - 16, 30, i - 16], fill=NAVY3)
    # C (0,16)-(15,31) : écran
    d.rectangle([0, 16, 15, 31], fill=(10, 70, 76))
    for y in range(17, 31):
        d.line([0, y, 15, y], fill=(10 + (y - 17) * 2, 70 + (y - 17) * 3, 76 + (y - 17) * 3))
    d.rectangle([1, 17, 14, 19], fill=(8, 40, 46))
    d.rectangle([2, 18, 6, 18], fill=(210, 255, 245))
    for i, w in enumerate((11, 8, 10, 6)):
        d.rectangle([2, 21 + i * 2, 2 + w, 21 + i * 2], fill=(190, 255, 240) if i % 2 == 0 else TEAL)
    d.regular_polygon((12, 27, 2.6), 6, fill=ORANGE)
    for y in range(17, 31, 2):
        d.line([0, y, 15, y], fill=(0, 0, 0, 28))
    d.rectangle([0, 16, 15, 31], outline=TEAL)
    # D (16,16)-(31,31) : orange / filet teal / grille
    d.rectangle([16, 16, 31, 21], fill=ORANGE)
    d.line([16, 21, 31, 21], fill=ORANGE_D)
    d.rectangle([16, 22, 31, 23], fill=TEAL)
    d.rectangle([16, 24, 31, 31], fill=NAVY)
    for x in range(17, 31, 3):
        d.rectangle([x, 25, x + 1, 30], fill=TEAL_D)
    return im

def uv(x0, y0, x1, y1):  # pixels de l'atlas -> unités de modèle (0-16)
    return [x0 / 2, y0 / 2, x1 / 2, y1 / 2]

A, B, C, D = uv(0, 0, 16, 16), uv(16, 0, 32, 16), uv(0, 16, 16, 32), uv(16, 16, 32, 22)
TEALU, GRILLE = uv(16, 22, 32, 24), uv(16, 24, 32, 32)

def f(tex_uv, tex="#t"):
    return {"texture": tex, "uv": tex_uv}

def box(frm, to, n, s, e, w, u, dn, rot=None):
    el = {"from": frm, "to": to, "faces": {"north": f(n), "south": f(s), "east": f(e), "west": f(w), "up": f(u), "down": f(dn)}}
    if rot:
        el["rotation"] = rot
    return el

TILT = {"angle": -22.5, "axis": "x", "origin": [8, 12, 6]}
elements = [
    box([1, 0, 1], [15, 2, 15], A, A, A, A, B, A),
    box([1.5, 2, 1.5], [14.5, 2.6, 14.5], D, D, D, D, D, D),
    box([3, 2.6, 3], [13, 4.6, 13], A, A, A, A, B, A),
    box([4, 3.9, 2.4], [12, 4.5, 3], TEALU, TEALU, TEALU, TEALU, TEALU, TEALU),
    box([5, 4.6, 5], [11, 9, 11], A, A, A, A, B, A),
    box([3.4, 4.6, 6], [5, 7.6, 10], A, A, A, A, B, A),
    box([11, 4.6, 6], [12.6, 7.6, 10], A, A, A, A, B, A),
    box([6, 5.6, 4.5], [10, 8, 5], GRILLE, A, A, A, B, A),
    box([2, 9, 3], [14, 16, 9], A, A, A, A, B, A, TILT),
    box([3, 10, 2.55], [13, 15, 3], C, C, C, C, C, C, TILT),
    box([2, 15.5, 2.8], [14, 16.2, 9], D, D, D, D, D, D, TILT),
]
model = {"textures": {"t": "skyzer_beyond:block/borne", "particle": "skyzer_beyond:block/borne"}, "elements": elements,
         "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.62, 0.62, 0.62]}, "fixed": {"scale": [0.62, 0.62, 0.62]},
                     "thirdperson_righthand": {"scale": [0.3, 0.3, 0.3]}, "firstperson_righthand": {"scale": [0.4, 0.4, 0.4]},
                     "ground": {"scale": [0.4, 0.4, 0.4]}}}
if __name__ == "__main__":
    tex = os.path.join(ROOT, "textures", "block")
    atlas().save(os.path.join(tex, "borne.png"))
    json.dump(model, open(os.path.join(ROOT, "models", "block", "borne.json"), "w"), indent=2)
    print("ok")
