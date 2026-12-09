"""Borne du Réseau v3 : atlas 64x64 (4 px par unité de modèle) + modèle de bloc sans rotation. Usage : python tools/art/borne_v2.py"""
import json, os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "skyzer_beyond")
S0, S1, S2, S3, S4 = (22, 30, 50), (32, 43, 70), (46, 61, 96), (74, 94, 138), (122, 145, 190)
OR, OR_D, OR_L = (255, 122, 69), (196, 82, 38), (255, 176, 128)
TL, TL_D, TL_L = (62, 230, 196), (13, 148, 136), (190, 255, 240)
SCR0, SCR1 = (6, 34, 40), (12, 70, 74)

def shell(d, x0, y0, w, h, top=False):
    base = S2 if top else S1
    d.rectangle([x0, y0, x0 + w - 1, y0 + h - 1], fill=base)
    d.rectangle([x0, y0, x0 + w - 1, y0 + h - 1], outline=S0)
    d.line([x0 + 1, y0 + 1, x0 + w - 2, y0 + 1], fill=S3)           # arête haute éclairée
    d.line([x0 + 1, y0 + 1, x0 + 1, y0 + h - 2], fill=S2 if not top else S3)
    d.line([x0 + 1, y0 + h - 2, x0 + w - 2, y0 + h - 2], fill=S0)   # ombre basse
    for fx in (0.5,):                                                 # joint central
        d.line([x0 + 2, y0 + int(h * fx), x0 + w - 3, y0 + int(h * fx)], fill=S0)
    for (rx, ry) in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
        d.point((x0 + rx, y0 + ry), fill=S4)
    if top:
        for i in range(6, w - 4, 8):
            d.line([x0 + i, y0 + 3, x0 + i, y0 + h - 4], fill=S3)

def atlas():
    im = Image.new("RGBA", (64, 64), S1 + (255,))
    d = ImageDraw.Draw(im)
    # écran 40x16 : px (0,0)-(39,15)
    for y in range(16):
        c = tuple(int(SCR0[i] + (SCR1[i] - SCR0[i]) * y / 15) for i in range(3))
        d.line([0, y, 39, y], fill=c)
    d.rectangle([0, 0, 39, 15], outline=TL_D)
    d.rectangle([1, 1, 38, 4], fill=(4, 22, 28))                      # bandeau d'état
    d.rectangle([3, 2, 12, 3], fill=TL_L)
    d.rectangle([30, 2, 36, 3], fill=OR)
    d.regular_polygon((9, 10, 3.6), 6, fill=OR, outline=OR_L)         # hexagone du Réseau
    for i, (w, col) in enumerate(((20, TL), (14, TL_D), (17, TL))):
        d.rectangle([16, 7 + i * 3, 16 + w, 8 + i * 3], fill=col)
    for y in range(5, 15, 2):
        d.line([1, y, 38, y], fill=(5, 38, 44))
    d.line([1, 5, 38, 5], fill=TL_D)
    # coque 32x32 (px 0,16) et dessus 32x32 (px 32,16)
    shell(d, 0, 16, 32, 32)
    shell(d, 32, 16, 32, 32, top=True)
    # accents : orange (40,0)-(63,7), filet teal (40,8)-(63,11), grille (40,12)-(63,15)
    d.rectangle([40, 0, 63, 7], fill=OR)
    d.line([40, 0, 63, 0], fill=OR_L)
    d.line([40, 7, 63, 7], fill=OR_D)
    d.rectangle([40, 8, 63, 11], fill=TL)
    d.line([40, 8, 63, 8], fill=TL_L)
    d.rectangle([40, 12, 63, 15], fill=S0)
    for x in range(42, 62, 4):
        d.rectangle([x, 13, x + 1, 14], fill=TL_D)
    return im

U = lambda x0, y0, x1, y1: [x0 / 4, y0 / 4, x1 / 4, y1 / 4]
SHELL, TOPU = U(0, 16, 32, 48), U(32, 16, 64, 48)
ORANGE, TEALU, GRILLE = U(40, 0, 64, 8), U(40, 8, 64, 12), U(40, 12, 64, 16)
SCREEN = U(0, 0, 40, 16)

def f(uv): return {"texture": "#t", "uv": uv}
def box(frm, to, n=SHELL, s=SHELL, e=SHELL, w=SHELL, u=TOPU, d=SHELL):
    return {"from": frm, "to": to, "faces": {"north": f(n), "south": f(s), "east": f(e), "west": f(w), "up": f(u), "down": f(d)}}
def solid(frm, to, uv): return box(frm, to, uv, uv, uv, uv, uv, uv)

elements = [
    box([1, 0, 1], [15, 3, 15]),                                # socle
    solid([0.8, 1.2, 0.8], [15.2, 1.9, 15.2], ORANGE),           # bandeau orange autour du socle
    box([3, 3.5, 3], [13, 5, 13]),                              # gradin
    box([5.5, 5, 5.5], [10.5, 8.5, 10.5]),                      # fût
    box([2.5, 5, 6.5], [4.5, 8, 9.5]), box([11.5, 5, 6.5], [13.5, 8, 9.5]),   # ailerons
    box([6.5, 5.6, 5.1], [9.5, 7.4, 5.5], n=GRILLE, s=SHELL),   # fente de dépôt
    solid([4, 3.5, 2.6], [12, 4.1, 3], TEALU),                  # filet teal au pied
    box([2, 8.5, 3], [14, 15, 11]),                             # tête
    box([2.4, 8.2, 2.4], [13.6, 9.4, 3], n=SHELL),              # menton
    solid([3, 10, 2.6], [13, 14, 3], SCREEN),                   # écran (net, sans rotation)
    solid([3, 14.2, 2.6], [13, 14.6, 3], TEALU),                # filet haut de l'écran
    solid([5, 15, 5], [11, 15.8, 9], ORANGE),                    # couronne
]
# l'écran ne doit afficher l'atlas d'écran que sur sa face avant
elements[10]["faces"] = {"north": f(SCREEN), "south": f(SHELL), "east": f(SHELL), "west": f(SHELL), "up": f(SHELL), "down": f(SHELL)}
model = {"textures": {"t": "skyzer_beyond:block/borne", "particle": "skyzer_beyond:block/borne"}, "elements": elements,
         "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.62, 0.62, 0.62]}, "fixed": {"scale": [0.62, 0.62, 0.62]},
                     "thirdperson_righthand": {"scale": [0.3, 0.3, 0.3]}, "firstperson_righthand": {"scale": [0.4, 0.4, 0.4]},
                     "ground": {"scale": [0.4, 0.4, 0.4]}}}
if __name__ == "__main__":
    atlas().save(os.path.join(ROOT, "textures", "block", "borne.png"))
    json.dump(model, open(os.path.join(ROOT, "models", "block", "borne.json"), "w"), indent=2)
    atlas().resize((256, 256), Image.NEAREST).save(os.path.join(os.path.dirname(__file__), "borne_atlas_preview.png"))
    print("ok")
