"""Modèles en boîtes de M16 (espace) : faune lunaire, météore, fusée de rang 5, parachute, tenues.

16 px = 1 bloc, y = 0 au sol, le sujet regarde vers +z. Tout est généré : aucune texture n'est lue.
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "entites"))

from commun import (AMBRE, AUBE, AURORE, NUIT, TEXTE, Mat, Rig, combine, cracks, dessin, frame, lens,  # noqa: E402
                    mix, plates, put, ragged, speckles, stripes)

VIOLET = (127, 119, 221)
OMBRE = (138, 107, 255)

# ------------------------------------------------------------------ faune

TOISON = Mat((188, 197, 214), 10, -22, combine(speckles((222, 229, 240), .16), speckles((148, 158, 182), .12)))
TOISON_OMBRE = Mat((150, 160, 186), 9, -20, speckles((188, 197, 214), .14))
PEAU = Mat((62, 68, 94), 7, -16, speckles((86, 94, 126), .06))
CORNE = Mat((222, 196, 150), 6, -20, stripes((190, 160, 116), 2))
SABOT = Mat((40, 42, 60), 4, -8)
LUEUR = Mat(AURORE, 6, 0, emissive=True)
LUEUR_AUBE = Mat(AUBE, 8, 0, emissive=True)


def brouteur():
    """Brouteur de régolithe : boule de toison sur quatre pattes courtes, oreilles tombantes, deux antennes."""
    m = Rig("regolith_grazer")
    m.bone("head", (0, 11, 7))
    for n, x, z in (("leg_a", 4.5, 5), ("leg_b", -4.5, 5), ("leg_c", 4.5, -5), ("leg_d", -4.5, -5)):
        m.bone(n, (x, 5, z))
        m.b(n, x - 1.5, 1, z - 1.5, 3, 4, 3, PEAU)
        m.b(n, x - 2, 0, z - 2, 4, 2, 4, SABOT)
    m.bone("toison", (0, 9, 0))
    m.b("toison", -6, 4, -7, 12, 9, 14, TOISON)
    m.b("toison", -5, 12, -6, 10, 3, 11, TOISON)
    m.b("toison", -7, 6, -5, 14, 5, 10, TOISON)
    m.b("toison", -4, 14, -4, 8, 2, 6, TOISON)
    m.b("toison", -5, 5, -9, 10, 7, 2, TOISON_OMBRE)
    m.b("toison", -2, 9, -11, 4, 4, 2, TOISON)               # queue en houppe
    visage = Mat((62, 68, 94), 6, -14, combine(
        dessin("front", ["........", ".OO..OO.", ".Oo..oO.", "........", "...nn...", "..mmmm..", "........"],
               {"O": AURORE, "o": TEXTE, "n": (120, 126, 160), "m": (96, 100, 132)}, "Oo")))
    m.b("head", -4, 7, 7, 8, 7, 6, visage)
    m.b("head", -3, 7, 13, 6, 4, 2, PEAU)
    m.b("head", -4.5, 13, 6.5, 9, 3, 5, TOISON)              # toupet
    for s in (1, -1):
        m.side(s, "head", 4, 7, 8, 2, 6, 3, PEAU, rot=(0, 0, 24), pivot=(4, 13, 9))
        m.side(s, "head", 4.5, 7.2, 8.5, 1, 3, 2, Mat((214, 150, 150), 5, 0), rot=(0, 0, 24), pivot=(4, 13, 9))
        m.side(s, "head", 2, 15, 8, 1, 5, 1, CORNE, rot=(0, 0, -16), pivot=(2.5, 15, 8.5))
        m.side(s, "head", 2.8, 19.4, 7.5, 2, 2, 2, LUEUR)
    return m


CARAPACE = Mat((78, 86, 118), 8, -26, combine(plates((52, 58, 84), 4), speckles((104, 114, 150), .07)))
CARAPACE_CLAIRE = Mat((112, 122, 158), 7, -22, speckles((142, 152, 188), .06))
VENTRE = Mat((196, 168, 140), 7, -16, stripes((166, 138, 114), 2))
GRIFFE = Mat((232, 222, 204), 4, -14)


def _membrane(img, glow, face, w, h, rng):
    """Voile tendu entre trois nervures, bord festonné (faces du dessus et du dessous)."""
    if face not in ("top", "bottom"):
        img[..., 3] = 0
        return
    bord = (222, 100, 66)
    for x in range(w):
        creux = int(round(abs(math.sin(x * math.pi / 4)) * 1.6))
        if creux:
            img[:creux, x, 3] = 0
        put(img, glow, x, creux, bord)
    for k in (0, .45, 1):
        for i in range(w * 3):
            u = i / (w * 3 - 1)
            put(img, glow, int(u * (w - 1)), int((h - 1) * (1 - u * (1 - k))), (255, 224, 196), .35, 255)
    for y in range(h):
        put(img, glow, w - 1, y, bord)


MEMBRANE = Mat(AUBE, 5, 0, _membrane, alpha=225)


def rasecratere():
    """Rasecratère : galette cuirassée à grosses cuisses de sauteur et voiles latéraux."""
    m = Rig("crater_skimmer")
    m.bone("head", (0, 7, 5))
    m.b("root", -5, 4, -6, 10, 4, 11, CARAPACE)
    m.b("root", -4, 8, -5, 8, 2, 8, CARAPACE)
    m.b("root", -2, 10, -4, 4, 1, 5, CARAPACE_CLAIRE)
    m.b("root", -4, 3, -5, 8, 1, 9, VENTRE)
    for i, z in enumerate((-4, -1, 2)):                       # arête dorsale
        m.b("root", -.5, 10 if i < 2 else 9.5, z, 1, 1.4, 1.5, LUEUR_AUBE)
    m.b("root", -1, 5, -10, 2, 2, 4, CARAPACE)
    m.b("root", -3, 5, -12, 6, 1, 3, MEMBRANE)
    visage = Mat((78, 86, 118), 7, -20, combine(
        dessin("front", ["..........", "OOO....OOO", "OWO....OWO", "OOO....OOO", ".........."],
               {"O": AMBRE, "W": TEXTE}, "OW")))
    m.b("head", -5, 5, 5, 10, 5, 4, visage)
    m.b("head", -3, 4, 8, 6, 2, 2, VENTRE)
    for s in (1, -1):
        m.side(s, "head", 3, 9.5, 5.5, 1, 4, 1, CARAPACE_CLAIRE, rot=(-20, 0, -28), pivot=(3.5, 10, 6))
        m.side(s, "head", 4.4, 12.8, 4.6, 1.5, 1.5, 1.5, LUEUR_AUBE)
        n = "leg_a" if s > 0 else "leg_b"
        m.bone(n, (s * 5, 6, -3))
        m.side(s, n, 5, 3, -6, 3, 8, 5, CARAPACE_CLAIRE, rot=(32, 0, 0), pivot=(6, 6, -3))
        m.side(s, n, 5.5, 1, -7, 2, 6, 2, CARAPACE, rot=(-38, 0, 0), pivot=(6, 4, -6))
        m.side(s, n, 5, 0, -6, 3, 1, 7, GRIFFE)
        m.side(s, "root", 4, 1, 3, 2, 4, 2, CARAPACE)
        m.side(s, "root", 3.5, 0, 3, 3, 1, 4, GRIFFE)
        w = "wing_a" if s > 0 else "wing_b"
        m.bone(w, (s * 5, 7, 0))
        m.side(s, w, 5, 7, -6, 11, .5, 11, MEMBRANE, rot=(0, 0, 24), pivot=(5, 7, 0))
        m.side(s, w, 5, 7.2, 4, 11, .8, 1, CARAPACE_CLAIRE, rot=(0, 0, 24), pivot=(5, 7, 0))
    return m


VOILE = Mat((34, 26, 62), 8, -12, combine(speckles((70, 52, 128), .10), speckles(OMBRE, .012, 1.0), ragged(.5)))
CHAIR_OMBRE = Mat((24, 20, 44), 5, -10, speckles((56, 42, 104), .08))
OS_OMBRE = Mat((118, 104, 176), 6, -22)
OEIL_OMBRE = Mat((186, 160, 255), 4, 0, emissive=True)


def rodeur():
    """Rôdeur d'ombre : haute silhouette encapuchonnée, longs bras griffus, trois yeux violets."""
    m = Rig("umbral_stalker")
    for s in (1, -1):
        n = "leg_a" if s > 0 else "leg_b"
        m.bone(n, (s * 2.5, 15, 0))
        m.side(s, n, 1, 7, -1.5, 3, 8, 3, CHAIR_OMBRE, rot=(-10, 0, 0), pivot=(2.5, 15, 0))
        m.side(s, n, 1.5, 0, -.5, 2, 9, 2, CHAIR_OMBRE, rot=(8, 0, 0), pivot=(2.5, 8, 1))
        m.side(s, n, 1, 0, 0, 3, 1, 4, OS_OMBRE)
    m.b("root", -4, 14, -2, 8, 6, 4, CHAIR_OMBRE)
    m.b("root", -5, 19, -3, 10, 7, 6, VOILE)
    m.b("root", -6, 24, -3.5, 12, 3, 7, VOILE)
    m.b("root", -5.5, 8, -4, 11, 17, 1, VOILE)                  # cape dorsale
    m.b("root", -4.5, 11, 2.5, 3, 9, 1, VOILE)
    m.b("root", 1.5, 13, 2.5, 3, 7, 1, VOILE)
    for i, y in enumerate((16, 18.5, 21)):                      # côtes
        m.b("root", -2.5 - i * .5, y, 3, 5 + i, 1, .5, OS_OMBRE)
    m.b("root", -.5, 19.5, 3.2, 1.5, 2.5, .5, OEIL_OMBRE)
    m.bone("head", (0, 27, 0))
    m.b("head", -3, 27, -2.5, 6, 6, 5.5, CHAIR_OMBRE)
    m.b("head", -4, 32, -4, 8, 2, 8, VOILE)                     # capuche
    m.b("head", -4, 27, -4, 1, 6, 7, VOILE)
    m.b("head", 3, 27, -4, 1, 6, 7, VOILE)
    m.b("head", -3, 27, -4, 6, 6, 1, VOILE)
    m.b("head", -2.5, 30, 3, 2, 1, .5, OEIL_OMBRE)
    m.b("head", .5, 30, 3, 2, 1, .5, OEIL_OMBRE)
    m.b("head", -.5, 31.4, 3, 1, 1, .5, OEIL_OMBRE)
    for s in (1, -1):
        m.side(s, "head", 3, 33, -2, 1, 5, 1, OS_OMBRE, rot=(0, 0, -30), pivot=(3.5, 33, -1.5))
        n = "arm_a" if s > 0 else "arm_b"
        m.bone(n, (s * 6.5, 25, 0))
        m.side(s, n, 6, 16, -1, 2.5, 10, 2.5, CHAIR_OMBRE, rot=(0, 0, 14), pivot=(6.5, 25, 0))
        m.side(s, n, 8, 7, -.5, 2, 11, 2, CHAIR_OMBRE, rot=(-16, 0, 4), pivot=(9, 17, 0))
        for k, dz in enumerate((-1, .6, 2.2)):
            m.side(s, n, 8.2, 3, dz + 1.5, .8, 5, .8, OS_OMBRE, rot=(-26 - k * 4, 0, 6), pivot=(9, 8, dz + 2))
    for x, y, z in ((-9, 30, -3), (8, 12, -5), (-8, 6, 2), (6, 34, 1)):   # lambeaux d'ombre
        m.b("root", x, y, z, 1, 1, 1, OEIL_OMBRE, rot=(30, 45, 0))
    return m


ROCHE_METEORE = Mat((52, 44, 62), 11, -20, combine(speckles((86, 72, 96), .14), cracks(AUBE, 1.4, 1.0, (150, 60, 40))))
CRISTAL = Mat(AURORE, 12, -30, emissive=True)
FLAMME = Mat(AUBE, 16, 0, emissive=True, alpha=150)
FLAMME_COEUR = Mat((255, 214, 150), 10, 0, emissive=True, alpha=215)


def meteore():
    m = Rig("fusionite_meteor")
    m.bone("trail", (0, 8, 0))
    m.b("root", -6, 2, -6, 12, 12, 12, ROCHE_METEORE, rot=(18, 28, 8))
    m.b("root", -8, 5, -3, 5, 6, 7, ROCHE_METEORE, rot=(-12, 10, 20))
    m.b("root", 3, 3, -5, 6, 7, 6, ROCHE_METEORE, rot=(25, -20, -14))
    m.b("root", -3, 0, 1, 7, 5, 7, ROCHE_METEORE, rot=(8, 40, -10))
    for x, y, z, rz, h in ((-7, 8, 2, 40, 6), (5, 10, 3, -35, 7), (1, 12, -2, -8, 6), (6, 3, 4, -70, 5)):
        m.b("root", x, y, z, 2.5, h, 2.5, CRISTAL, rot=(14, 30, rz))
    # traînée continue, qui s'amincit : derrière et au-dessus de la chute
    for i, (c, mat) in enumerate(((11, FLAMME), (9.5, FLAMME), (8, FLAMME), (6.5, FLAMME), (5, FLAMME),
                                   (3.5, FLAMME), (2.2, FLAMME), (1.2, FLAMME))):
        m.b("trail", -c / 2, 12 + i * 4.2 - c / 2, -7 - i * 4.2 - c / 2, c, c, c, mat, rot=(45, 0, 0))
    for i, c in enumerate((7, 5.5, 4, 2.6)):
        m.b("trail", -c / 2, 11 + i * 4.4 - c / 2, -7 - i * 4.4 - c / 2, c, c, c, FLAMME_COEUR, rot=(45, 0, 0))
    return m


# ------------------------------------------------------------------ fusée et parachute

COQUE = Mat(VIOLET, 6, -24, plates(mix(VIOLET, NUIT, .35), 8, mix(VIOLET, TEXTE, .55)))
COQUE_SOMBRE = Mat(mix(VIOLET, NUIT, .45), 6, -18, plates(mix(VIOLET, NUIT, .65), 6))
OR = Mat((255, 196, 108), 8, -34)
ANNEAU = Mat((56, 189, 248), 6, 0, emissive=True)
TUYERE = Mat((120, 78, 52), 8, -30, stripes((84, 54, 40), 2))
HUBLOT = Mat(VIOLET, 5, -20, lens((255, 196, 108), (150, 230, 255), (232, 250, 255)))


def _fut(m, bone, y, h, r, mat):
    """Tronçon octogonal approché : deux boîtes croisées et une troisième tournée à 45 degrés."""
    m.b(bone, -r, y, -r * .62, r * 2, h, r * 1.24, mat)
    m.b(bone, -r * .62, y, -r, r * 1.24, h, r * 2, mat)
    m.b(bone, -r * .84, y + .02, -r * .84, r * 1.68, h - .04, r * 1.68, mat, rot=(0, 45, 0))


def fusee():
    m = Rig("tier_5_rocket")
    _fut(m, "root", 4, 5, 6, TUYERE)
    _fut(m, "root", 1, 3, 7.4, TUYERE)
    m.b("root", -4, 0, -4, 8, 2, 8, LUEUR_AUBE)
    _fut(m, "root", 9, 3, 8.6, OR)
    _fut(m, "root", 12, 62, 8, COQUE)
    _fut(m, "root", 12, 12, 8.4, COQUE_SOMBRE)
    for y in (26, 48, 70):
        _fut(m, "root", y, 1.6, 8.6, ANNEAU)
    for y in (24, 28, 46, 50, 68, 72):
        _fut(m, "root", y, .8, 8.5, OR)
    _fut(m, "root", 74, 6, 7.4, COQUE_SOMBRE)
    _fut(m, "root", 80, 9, 6.4, COQUE)
    _fut(m, "root", 89, 8, 4.8, COQUE)
    _fut(m, "root", 97, 6, 3.2, COQUE_SOMBRE)
    _fut(m, "root", 103, 2, 3.4, OR)
    m.b("root", -1, 105, -1, 2, 5, 2, OR)
    m.b("root", -1.5, 110, -1.5, 3, 3, 3, LUEUR_AUBE)
    m.b("root", -4.5, 55, 6.8, 9, 9, 2, HUBLOT)
    m.b("root", -2.5, 38, 7.4, 5, 5, 1, HUBLOT)
    # quatre ailerons en flèche, en croix
    for yaw in (0, 90, 180, 270):
        c, s = round(math.cos(math.radians(yaw))), round(math.sin(math.radians(yaw)))
        for r0, y0, w, h, mat in ((8, 8, 4, 30, COQUE_SOMBRE), (12, 5, 3, 22, COQUE_SOMBRE), (15, 0, 3, 17, COQUE),
                                  (15.4, 17, 2.2, 1.4, OR), (16, 1, 2.4, 5, ANNEAU)):
            x, z = r0 * c, r0 * s
            sx, sz = (w, 1.6) if c else (1.6, w)
            m.b("root", x if c > 0 else x - w if c < 0 else -.8, y0, z if s > 0 else z - w if s < 0 else -.8, sx, h, sz,
                mat)
    return m


def parachute():
    """Voile en arc, cinq fuseaux, suspentes jusqu'au harnais."""
    m = Rig("parachute")
    pan = [Mat(c, 5, -20, stripes(mix(c, NUIT, .18), 4)) for c in (AUBE, TEXTE, AURORE)]
    ordre = (2, 0, 1, 0, 2)
    for i, k in enumerate(ordre):
        a = (i - 2) * 17
        x = math.sin(math.radians(a)) * 30
        y = 22 + math.cos(math.radians(a)) * 30
        m.b("root", x - 4.7, y, -10, 9.4, 2, 20, pan[k], rot=(0, 0, -a), pivot=(x, y + 1, 0))
        m.b("root", x - 4.7, y - 2, -10.5, 9.4, 2, 1.5, pan[k], rot=(0, 0, -a), pivot=(x, y + 1, 0))
        m.b("root", x - 4.7, y - 2, 9, 9.4, 2, 1.5, pan[k], rot=(0, 0, -a), pivot=(x, y + 1, 0))
    fil = Mat((200, 206, 224), 3, 0)
    for sx in (-1, 1):
        for sz in (-1, 1):
            for tx, ty in ((22, 42), (9, 49)):
                dx, dy, dz = sx * tx - sx * 3, ty - 20, sz * 8.5
                length = math.sqrt(dx * dx + dy * dy + dz * dz)
                rz = -math.degrees(math.atan2(dx, math.hypot(dy, dz)))
                rx = math.degrees(math.atan2(dz, dy))
                m.b("root", sx * 3 - .2, 20, -.2, .4, length, .4, fil, rot=(rx, 0, rz), pivot=(sx * 3, 20, 0))
    return m
