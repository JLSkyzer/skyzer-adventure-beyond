"""Matières et pièces partagées par les modèles."""
from matieres import (ACIER, ARDOISE, ARDOISE_C, AUBE, AUBE_C, AUBE_F, AURORE, AURORE_C, AURORE_F, BOIS, BOIS_C,
                      BOIS_F, ENCRE, GLACE, INDIGO, LAITON, LAITON_C, NUIT, PARCHEMIN, RUPTURE, TEXTE, VIOLET,
                      VIOLET_C, bevel, bois, cristal, custom, dot, ecran, fill, grain, lumiere, metal, mix, panneau,
                      pierre, sprite)

SOCLE = metal(ENCRE, "socle", rivets=True)
COQUE = metal(ARDOISE, "coque")
COQUE_P = panneau(ARDOISE, "coque_p")
COQUE_V = panneau(ARDOISE, "coque_v", vents=True)
ARETE = metal(ARDOISE_C, "arete")
ACIER_M = metal(ACIER, "acier", hi=42, lo=40)
NOIR = metal(NUIT, "noir", hi=22, lo=6, n=3)
LAITON_M = metal(LAITON, "laiton", hi=52, lo=46, n=6)
LAITON_V = metal(LAITON_C, "laiton_c", hi=48, lo=50, n=4)
BOIS_H = bois(BOIS, "bois_h")
BOIS_V = bois(BOIS, "bois_vert", horizontal=False)
BOIS_S = bois(BOIS_F, "bois_sombre", horizontal=False)
BOIS_CL = bois(BOIS_C, "bois_clair")
DALLE = pierre((54, 62, 90), "dalle", specks=(104, 128, 168))
DALLE_J = pierre((46, 52, 78), "dalle_j", joints=True)
ROCHE = pierre((34, 38, 58), "roche", specks=(70, 82, 118), n=8)
GIVRE = pierre((150, 172, 208), "givre", specks=TEXTE, hi=44, lo=44)
PIERRE_CL = pierre((96, 108, 144), "pierre_claire", specks=GLACE, hi=34, lo=40)

L_AURORE = lumiere(AURORE, "l_aurore")
L_AUBE = lumiere(AUBE, "l_aube")
L_GLACE = lumiere((150, 200, 255), "l_glace")
L_VIOLET = lumiere(VIOLET, "l_violet")
L_RUPTURE = lumiere(RUPTURE, "l_rupture")
L_CREME = lumiere((255, 214, 150), "l_creme")
PAL = lumiere(AURORE_C, "pale_aurore", core=False)
PAL_AUBE = lumiere(AUBE_C, "pale_aube", core=False)

ETOFFE_AUBE = metal(AUBE, "etoffe_aube", hi=40, lo=40, n=7, shade=24)
ETOFFE_AUBE_F = metal(AUBE_F, "etoffe_aube_f", hi=30, lo=34, n=7, shade=20)
ETOFFE_AURORE = metal((34, 168, 150), "etoffe_aurore", hi=44, lo=40, n=7, shade=24)
ETOFFE_AURORE_F = metal(AURORE_F, "etoffe_aurore_f", hi=30, lo=30, n=7, shade=20)

PARCHE = metal(PARCHEMIN, "parchemin", hi=18, lo=34, n=6, shade=8)


def ecrit(name, lines=True, seal=None, base=PARCHEMIN, ink=(104, 86, 112), title=None):
    """Feuille écrite."""
    def f(img, face, w, h, ox, oy, rng):
        fill(img, base)
        grain(img, rng, 5)
        bevel(img, 14, 30)
        if face in ("north", "up") and w >= 3:
            top = 1
            if title and h > 3:
                img[1, 1:w - 1, :3] = title
                top = 3
            if lines:
                for y in range(top, h - 1, 2):
                    end = w - 1 - int(rng.integers(0, max(1, w // 3)))
                    for x in range(1, end):
                        if rng.random() < .86:
                            img[y, x, :3] = ink
    return custom(name, f)


def colis(name="colis", band=AURORE):
    def f(img, face, w, h, ox, oy, rng):
        base = (178, 128, 96)
        fill(img, base)
        grain(img, rng, 8)
        bevel(img, 34, 40)
        if w >= 4:
            m = w // 2
            img[:, m - 1:m + 1 if w % 2 == 0 else m, :3] = band
        if h >= 5 and face not in ("up", "down"):
            img[h // 2, :, :3] = mix(band, NUIT, .25)
    return custom(f"{name}{band}", f)


def etincelle(b, cx, cy, z, r, mat=L_AUBE, depth=.6, diag=True):
    """Étincelle à quatre branches effilées (le signe de l'identité), en relief sur une face nord."""
    for k, long, large in ((0, r, max(.25, r * .09)), (.1, r * .56, max(.5, r * .2))):
        b.box(cx - large, cy - long, z + k, cx + large, cy + long, z + depth, mat)
        b.box(cx - long * .82, cy - large, z + k, cx + long * .82, cy + large, z + depth, mat)
    if diag:
        a = r * .26
        b.box(cx - a, cy - a, z + .05, cx + a, cy + a, z + depth, mat, rot=("z", 45, (cx, cy, z)))


def gemme(b, cx, y1, cz, r, h, mat, tip=PAL, group=None):
    """Cristal en losange (boîtes tournées à 45°) à pointes en deux ressauts."""
    rot = ("y", 45, (cx, y1, cz))
    for k, ya, yb, m in ((1.0, y1, y1 + h, mat), (.66, y1 + h, y1 + h + r * .6, mat), (.32, y1 + h + r * .6, y1 + h + r * 1.2, tip),
                         (.66, y1 - r * .6, y1, mat), (.32, y1 - r * 1.2, y1 - r * .6, tip)):
        s = r * k
        b.box(cx - s, ya, cz - s, cx + s, yb, cz + s, m, rot=rot, group=group)


def face_box(b, face, u1, v1, u2, v2, d1, d2, mat, **kw):
    """Boîte posée sur la face `face` d'un bloc plein : (u, v) dans le plan de la face, d = profondeur depuis le bord."""
    x = {"north": (u1, v1, d1, u2, v2, d2), "south": (u1, v1, 16 - d2, u2, v2, 16 - d1),
         "west": (d1, v1, u1, d2, v2, u2), "east": (16 - d2, v1, u1, 16 - d1, v2, u2),
         "down": (u1, d1, v1, u2, d2, v2), "up": (u1, 16 - d2, v1, u2, 16 - d1, v2)}[face]
    return b.box(*x, mat, **kw)


def aretes(b, t, mat, coin=None, c=0):
    """Les douze arêtes d'un bloc plein (poutres de t x t), et des coins de c unités si demandé."""
    for y in (0, 16 - t):
        for z in (0, 16 - t):
            b.box(t, y, z, 16 - t, y + t, z + t, mat)
        for x in (0, 16 - t):
            b.box(x, y, t, x + t, y + t, 16 - t, mat)
    for x in (0, 16 - t):
        for z in (0, 16 - t):
            b.box(x, t, z, x + t, 16 - t, z + t, mat)
    k = c or t
    for x in (0, 16 - k):
        for y in (0, 16 - k):
            for z in (0, 16 - k):
                if c or True:
                    b.box(x, y, z, x + k, y + k, z + k, coin or mat)


FACES6 = ("north", "south", "west", "east", "up", "down")
