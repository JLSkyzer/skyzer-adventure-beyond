"""Modèles en boîtes de M17 (Cité Figée) : les six créatures, avec leurs animations.

16 px = 1 bloc, y = 0 au sol, le sujet regarde vers +z. Tout est généré : aucune texture n'est lue.
"""
import math
import sys
from pathlib import Path

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "entites"))

from commun import (AUBE, AURORE, NUIT, TEXTE, Mat, Rig, combine, cracks, dessin, frame, mix, plates,  # noqa: E402
                    ragged, speckles, stripes)

CIEL = (56, 189, 248)
VIOLET = (168, 85, 247)
VIOLET_NUIT = (127, 119, 221)
PIERRE_SKZ = (46, 52, 80)
GIVRE_BLEU = (170, 208, 240)

# ------------------------------------------------------------------ matières communes

ACIER = Mat((54, 62, 96), 7, -24, combine(plates((34, 40, 66), 6, (120, 138, 186)), speckles((76, 88, 128), .05)))
ACIER_CLAIR = Mat((112, 130, 176), 7, -28, speckles((146, 166, 210), .08))
ACIER_NOIR = Mat((24, 28, 48), 5, -10, speckles((42, 48, 78), .08))
FILET_AUBE = Mat(AUBE, 7, -22)
GLACE = Mat(GIVRE_BLEU, 9, -26, combine(speckles((226, 242, 255), .14), cracks((236, 248, 255), .7, 0)))
GLACE_LUM = Mat((150, 226, 255), 10, -14, speckles(TEXTE, .12, 1.0), emissive=True)
LUEUR_CIEL = Mat(CIEL, 8, 0, emissive=True)
LUEUR_VIOLETTE = Mat((196, 130, 255), 8, 0, emissive=True)
LUEUR_AUBE = Mat(AUBE, 8, 0, emissive=True)
CRISTAL = Mat(VIOLET, 14, -34, speckles((226, 194, 255), .12, 1.0))


def sentinelle():
    """Gardienne lourde de la Cité : pavois de givre (il arrête les traits), hallebarde, heaume à crête."""
    m = Rig("elite_sentinel")
    for s, n in ((1, "leg_a"), (-1, "leg_b")):
        m.bone(n, (s * 4, 18, 0))
        m.side(s, n, 2, 10, -2.5, 5, 8, 5, ACIER)
        m.side(s, n, 1.8, 8, -3, 5.4, 3, 6, ACIER_CLAIR)                 # genouillère
        m.side(s, n, 2.4, 2, -2, 4.2, 6, 4, ACIER_NOIR)
        m.side(s, n, 1.8, 0, -3, 5.4, 3, 7.5, ACIER)
        m.side(s, n, 3.8, 3, 2, 1, 5, .6, LUEUR_CIEL)
    m.bone("body", (0, 18, 0))
    m.b("body", -6, 17, -3, 12, 4, 6, ACIER_NOIR)                          # bassin
    m.b("body", -7, 17.5, -3.5, 14, 2, 7, FILET_AUBE)                      # ceinture
    m.b("body", -3, 9, 2.8, 6, 9, 1, Mat((62, 46, 104), 6, -16, combine(stripes((84, 62, 138), 3), ragged(.35))))
    m.b("body", -5, 21, -3, 10, 5, 6, ACIER)
    m.b("body", -8, 25, -4, 16, 9, 8, ACIER)
    m.b("body", -6, 27, 3.6, 12, 6, 1, ACIER_CLAIR)                        # plastron
    m.b("body", -1.5, 28, 4.4, 3, 4, .6, LUEUR_VIOLETTE)                   # cœur de mémoire
    m.b("body", -2.5, 29.5, 4.4, 5, 1, .5, FILET_AUBE)
    m.b("body", -5, 34, -3, 10, 2, 6, ACIER_NOIR)                          # gorgerin
    m.b("body", -5, 22, -5, 10, 11, 2, ACIER_NOIR)                         # dos
    for x, h in ((-3.5, 5), (-.75, 8), (2, 5)):                            # cristaux dorsaux
        m.b("body", x, 30, -7, 1.5, h, 1.5, GLACE_LUM, rot=(-30, 0, 0), pivot=(x, 30, -6))
    visage = Mat((54, 62, 96), 5, -22, combine(
        dessin("front", ["........", "........", "VVVVVVVV", "VWVVVVWV", "...VV...", "...VV...", "........", "........"],
               {"V": VIOLET, "W": TEXTE}, "VW")))
    m.bone("head", (0, 36, 0))
    m.b("head", -4, 36, -4, 8, 8, 8, visage)
    m.b("head", -4.5, 43, -4.5, 9, 2, 9, ACIER_CLAIR)
    m.b("head", -1, 44.5, -5, 2, 4, 10, ACIER_NOIR)                        # crête
    m.b("head", -.5, 48, -4, 1, 1.5, 8, LUEUR_AUBE)
    for s in (1, -1):
        m.side(s, "head", 4, 38, -2, 1.2, 6, 3, ACIER_CLAIR)
        m.side(s, "head", 4.6, 43, -2, 1, 5, 1.5, GLACE, rot=(0, 0, -24), pivot=(5, 43, -1))
    for s, n in ((1, "arm_a"), (-1, "arm_b")):
        m.bone(n, (s * 10, 32, 0))
        m.side(s, n, 7.5, 29, -4.5, 7, 6, 9, ACIER)                       # spalière
        m.side(s, n, 7.2, 34, -4.8, 7.6, 1.5, 9.6, ACIER_CLAIR)
        for k, (dx, h) in enumerate(((9, 4), (11.5, 6), (13.5, 3))):
            m.side(s, n, dx, 35, -1 - k, 1.4, h, 1.4, GLACE_LUM, rot=(0, 0, -18 - k * 8), pivot=(dx, 35, 0))
        m.side(s, n, 9, 21, -2, 4, 9, 4, ACIER_NOIR)
        m.side(s, n, 8.6, 14, -2.5, 4.8, 8, 5, ACIER)
    # hallebarde dans la main droite (arm_b, côté -x)
    m.b("arm_b", -11.6, 2, 2.2, 1.4, 44, 1.4, ACIER_NOIR)
    m.b("arm_b", -12, 15, 1.8, 2.2, 3, 2.2, FILET_AUBE)
    m.b("arm_b", -11.4, 42, 3.4, 1, 10, 5, GLACE_LUM)
    m.b("arm_b", -11.4, 45, 8, 1, 5, 2, GLACE_LUM)
    m.b("arm_b", -11.4, 44, -.8, 1, 3, 3, ACIER_CLAIR)
    m.b("arm_b", -11.4, 51, 2.4, 1, 6, 1, GLACE_LUM)
    # pavois dans la main gauche (arm_a)
    pavois = Mat((84, 106, 156), 7, -30, combine(frame((190, 220, 250), faces=("front",)), cracks((220, 240, 255), 1, 0)))
    m.b("arm_a", 8, 6, 3, 11, 24, 1.6, pavois)
    m.b("arm_a", 9.5, 3, 3, 8, 3, 1.6, pavois)
    m.b("arm_a", 12.6, 8, 4.4, 1.8, 18, .6, FILET_AUBE)
    m.b("arm_a", 11.5, 17, 4.6, 4, 4, 1, LUEUR_CIEL, rot=(0, 0, 45))
    return m


VOILE = Mat((84, 74, 148), 9, -14, combine(speckles((130, 118, 204), .12), ragged(.55)), alpha=168)
CHAIR = Mat((40, 36, 82), 6, -12, speckles((76, 66, 140), .09), alpha=205)
MASQUE = Mat((196, 214, 246), 5, -24, dessin(
    "front", ["......", "CC..CC", "CW..WC", "......", "..cc..", "......", "......"],
    {"C": CIEL, "W": TEXTE, "c": (110, 130, 190)}, "CW"))


def echo():
    """Habitant resté à moitié là : capuche, masque lisse, robe qui s'effiloche, éclats de mémoire en orbite."""
    m = Rig("echo")
    m.bone("body", (0, 18, 0))
    m.b("body", -4, 17, -2, 8, 8, 4, CHAIR)
    m.b("body", -4.5, 23, -2.5, 9, 3, 5, VOILE)
    m.b("body", -1.2, 19.5, 2, 2.4, 3, .6, LUEUR_VIOLETTE)
    m.b("body", -4, 11, -2.5, 8, 7, 5, VOILE)
    m.b("body", -5, 6, -3, 10, 6, 6, VOILE)
    m.b("body", -3, 2, -2, 2, 5, 2, VOILE)                                # lambeaux
    m.b("body", 1.5, 3, -3, 2, 4, 2, VOILE)
    m.b("body", -.5, .5, 0, 1.5, 6, 1.5, VOILE)
    m.bone("head", (0, 26, 0))
    m.b("head", -3, 26, -3, 6, 6, 5, CHAIR)
    m.b("head", -3, 26.5, 2, 6, 5.5, 1, MASQUE)
    m.b("head", -3.8, 31.4, -3.8, 7.6, 1.4, 7.4, VOILE)
    m.b("head", -3.8, 26, -3.8, 1, 6, 6.6, VOILE)
    m.b("head", 2.8, 26, -3.8, 1, 6, 6.6, VOILE)
    m.b("head", -3, 26, -3.8, 6, 6, 1, VOILE)
    for s, n in ((1, "arm_a"), (-1, "arm_b")):
        m.bone(n, (s * 5, 25, 0))
        m.side(s, n, 4.5, 16, -1.5, 2.6, 9.5, 2.8, VOILE, rot=(0, 0, 9), pivot=(5, 25, 0))
        m.side(s, n, 5.8, 9, -.8, 1.6, 9, 1.6, CHAIR, rot=(-10, 0, 8), pivot=(6, 17, 0))
        for k in (-1, 1):
            m.side(s, n, 6.5, 6, k * .8, .6, 4, .6, LUEUR_CIEL, rot=(-18, 0, 10 + k * 6), pivot=(6.6, 10, 0))
    m.bone("shards", (0, 20, 0))
    for x, y, z, h in ((-9, 24, 1, 3), (8, 28, -3, 2), (7, 12, 5, 3), (-7, 9, -5, 2), (1, 35, -1, 2)):
        m.b("shards", x, y, z, 1, h, 1, LUEUR_VIOLETTE, rot=(25, 40, 20))
    return m


DOS_RAIE = Mat((30, 40, 82), 8, -18, combine(speckles((66, 84, 150), .10), speckles(CIEL, .014, 1.0)))
VENTRE_RAIE = Mat((120, 140, 196), 7, -16, speckles((158, 178, 228), .09))
BORD_RAIE = Mat((46, 60, 116), 6, -14, speckles((96, 118, 192), .12))


def raie():
    """Grande raie du vide : ailes en deux segments, cornes céphaliques, longue queue à dard de givre."""
    m = Rig("void_ray")
    m.bone("body", (0, 4, 0))
    m.b("body", -5, 2.5, -7, 10, 4, 14, DOS_RAIE)
    m.b("body", -3.5, 6, -5, 7, 1.6, 9, DOS_RAIE)
    m.b("body", -4, 1.5, -6, 8, 1.2, 12, VENTRE_RAIE)
    m.b("body", -.5, 7.4, -4, 1, 1.4, 7, LUEUR_CIEL)
    gueule = Mat((30, 40, 82), 6, -16, dessin(
        "front", ["VV....VV", "VW....WV", "........", ".mmmmmm."],
        {"V": CIEL, "W": TEXTE, "m": (6, 8, 18)}, "VW"))
    m.b("body", -4, 2.5, 7, 8, 4, 3, gueule)
    for s in (1, -1):
        m.side(s, "body", 3, 2.5, 9, 2, 2, 6, BORD_RAIE, rot=(8, 12, 0), pivot=(4, 3.5, 9))     # cornes
        m.side(s, "body", 3.4, 3, 14, 1.2, 1, 2, LUEUR_CIEL, rot=(8, 12, 0), pivot=(4, 3.5, 9))
        a, b = ("wing_a", "tip_a") if s > 0 else ("wing_b", "tip_b")
        m.bone(a, (s * 5, 4.5, 0))
        m.side(s, a, 5, 3.6, -6, 7, 1.8, 12, DOS_RAIE)
        m.side(s, a, 5, 3.4, 6, 7, 1.4, 2, BORD_RAIE)
        m.side(s, a, 5, 3.2, -8, 6, 1.2, 2, BORD_RAIE)
        for z in (-3, 0, 3):
            m.side(s, a, 7, 5.3, z, 2, .5, 1.4, LUEUR_CIEL)
        m.bone(b, (s * 12, 4.5, 0), a)
        m.side(s, b, 12, 3.8, -5, 5, 1.2, 9, DOS_RAIE)
        m.side(s, b, 17, 4, -4.5, 4, 1, 6, BORD_RAIE)
        m.side(s, b, 21, 4.1, -4, 3, .8, 3, BORD_RAIE)
        m.side(s, b, 23.5, 4.2, -3.8, 1.6, .8, 1.6, LUEUR_CIEL)
    m.bone("tail", (0, 4, -7))
    m.b("tail", -1.5, 3, -14, 3, 2.4, 7, DOS_RAIE)
    m.b("tail", -1, 3.4, -22, 2, 1.6, 8, BORD_RAIE)
    m.b("tail", -.6, 3.6, -29, 1.2, 1.2, 7, BORD_RAIE)
    m.b("tail", -1.4, 3.2, -33, 2.8, 2, 4, GLACE_LUM, rot=(0, 0, 45))
    return m


PELAGE = Mat((196, 214, 240), 9, -22, combine(speckles((230, 240, 255), .15), speckles((158, 180, 220), .12)))
PELAGE_OMBRE = Mat((140, 160, 206), 8, -18, speckles((176, 196, 232), .12))
MUSEAU = Mat((72, 84, 132), 6, -14)


def brouteur():
    """Cerf trapu des jardins gelés : bois de cristal violet, grappes de mémoire sur l'échine."""
    m = Rig("crystal_grazer")
    for n, x, z in (("leg_a", 3.5, 5), ("leg_b", -3.5, 5), ("leg_c", 3.5, -5), ("leg_d", -3.5, -5)):
        m.bone(n, (x, 8, z))
        m.b(n, x - 1.4, 4, z - 1.6, 2.8, 5, 3.2, PELAGE_OMBRE)
        m.b(n, x - 1, 1, z - 1, 2, 4, 2, MUSEAU)
        m.b(n, x - 1.4, 0, z - 1.4, 2.8, 1.4, 3, ACIER_NOIR)
    m.bone("body", (0, 10, 0))
    m.b("body", -5, 7, -8, 10, 7, 15, PELAGE)
    m.b("body", -5.5, 9, 1, 11, 6, 6, PELAGE)
    m.b("body", -4, 6, -6, 8, 1.5, 11, PELAGE_OMBRE)
    m.b("body", -1.5, 12, -10, 3, 3, 2.5, PELAGE)
    for x, y, z, h, rz in ((-3, 13, -5, 4, 18), (0, 13.5, -3, 6, -6), (2, 13, -6, 3.5, -24), (-1, 14, 0, 3.5, 8),
                           (3, 13.5, -1, 2.5, -30)):
        m.b("body", x, y, z, 1.8, h, 1.8, CRISTAL, rot=(-12, 20, rz), pivot=(x + 1, y, z + 1))
    m.bone("head", (0, 13, 7), "body")
    m.b("head", -2.5, 11, 6, 5, 7, 4, PELAGE)                               # encolure
    face = Mat((196, 214, 240), 7, -20, dessin(
        "front", ["......", "V....V", "VW..WV", "......", "......"], {"V": VIOLET, "W": TEXTE}, "VW"))
    m.b("head", -3, 16, 8, 6, 5, 5, face)
    m.b("head", -2, 15.5, 13, 4, 3, 3, MUSEAU)
    for s in (1, -1):
        m.side(s, "head", 2.8, 19, 8.5, 3.5, 1.4, 2, PELAGE_OMBRE, rot=(0, 0, 24), pivot=(3, 20, 9))
        m.side(s, "head", 1.2, 20.5, 8.5, 1.2, 6, 1.2, CRISTAL, rot=(-10, 0, -22), pivot=(1.8, 21, 9))
        m.side(s, "head", 3.2, 23.5, 8, 1, 4, 1, CRISTAL, rot=(14, 0, -52), pivot=(3.6, 24, 8.5))
        m.side(s, "head", 3.6, 26, 8.2, 1, 4.5, 1, LUEUR_VIOLETTE, rot=(0, 0, -8), pivot=(4, 26, 8.7))
    return m


ECORCE = Mat((72, 66, 108), 9, -24, combine(stripes((52, 46, 84), 3), cracks((120, 200, 240), .5, .8)))
ECORCE_SOMBRE = Mat((46, 40, 74), 7, -14, stripes((32, 28, 54), 2))
RONCE = Mat((92, 104, 156), 8, -20, speckles(GIVRE_BLEU, .16))
FLEUR = Mat((216, 190, 255), 8, -18, speckles(TEXTE, .2, 1.0), emissive=True)


def gardienne():
    """La jardinière restée avec ses fleurs : tronc pris par le givre, robe de ronces, couronne de branches."""
    m = Rig("frost_warden")
    m.bone("body", (0, 22, 0))
    # robe : évasée en trois étages, ourlée de pointes
    m.b("body", -9, 0, -7, 18, 8, 14, RONCE)
    m.b("body", -7, 7, -5.5, 14, 8, 11, RONCE)
    m.b("body", -5.5, 14, -4, 11, 8, 8, ECORCE)
    for i in range(8):
        a = i * math.pi / 4
        x, z = math.sin(a) * 10, math.cos(a) * 8
        m.b("body", x - 1, 0, z - 1, 2, 7 + (i % 3) * 2, 2, GLACE,
            rot=(math.cos(a) * -18, 0, math.sin(a) * 18), pivot=(x, 0, z))
    for y, w in ((7, 15), (14, 12)):
        m.b("body", -w / 2, y, -w / 2 + 1.5, w, 1, w - 3, ECORCE_SOMBRE)
    m.b("body", -4, 22, -3, 8, 7, 6, ECORCE_SOMBRE)                        # taille
    m.b("body", -6.5, 28, -4, 13, 9, 8, ECORCE)
    m.b("body", -2.5, 30, 3.5, 5, 5, 1, ACIER_NOIR)
    m.b("body", -1.5, 31, 4.2, 3, 3, 1, LUEUR_CIEL, rot=(0, 0, 45))        # cœur
    for s in (1, -1):
        m.side(s, "body", 2, 29, 4, 4.5, 1, .8, GLACE, rot=(0, 0, 38), pivot=(4, 30, 4))
        m.side(s, "body", 2, 35, 4, 4.5, 1, .8, GLACE, rot=(0, 0, -38), pivot=(4, 35, 4))
    for x, y in ((-8, 36), (-9.5, 34), (-6, 38)):                          # parterre sur l'épaule
        m.b("body", x, y, -1, 2, 2, 2, FLEUR, rot=(0, 45, 20))
    m.bone("head", (0, 38, 0), "body")
    face = Mat((176, 196, 236), 6, -26, dessin(
        "front", ["......", "......", "CC..CC", ".C..C.", "......", "..dd..", "......"],
        {"C": CIEL, "d": (92, 108, 164)}, "C"))
    m.b("head", -3, 38, -3, 6, 7, 6, face)
    m.b("head", -3.6, 38, -4, 7.2, 8, 1.6, ECORCE_SOMBRE)
    m.b("head", -3.6, 44, -3.5, 7.2, 1.6, 7, ECORCE_SOMBRE)
    for x, rz, h in ((-3.5, 34, 8), (-1.8, 12, 10), (.6, -10, 9), (2.4, -32, 8), (-.5, 2, 6)):
        m.b("head", x, 45, -1.5, 1.2, h, 1.2, ECORCE, rot=(-8, 0, rz), pivot=(x + .6, 45, -1))
        tip = (x - math.sin(math.radians(rz)) * h, 45 + math.cos(math.radians(rz)) * h)
        m.b("head", tip[0] - .6, tip[1] - 1, -1.8, 2.2, 2.2, 2.2, FLEUR, rot=(45, 0, 45))
    for s, n in ((1, "arm_a"), (-1, "arm_b")):
        m.bone(n, (s * 8, 35, 0), "body")
        m.side(s, n, 6, 32, -3, 5, 5, 6, ECORCE)
        m.side(s, n, 8.5, 22, -1.5, 3, 12, 3, ECORCE_SOMBRE, rot=(0, 0, 12), pivot=(9, 34, 0))
        m.side(s, n, 10.5, 11, -1, 2.6, 12, 2.6, ECORCE, rot=(-14, 0, 8), pivot=(11, 23, 0))
        for k, dz in enumerate((-1.6, .2, 2)):
            m.side(s, n, 12, 3, dz + 1.5, .9, 9, .9, GLACE_LUM if k == 1 else GLACE,
                   rot=(-20 - k * 5, 0, 8 + k * 3), pivot=(12, 12, dz + 1.5))
        m.side(s, n, 9, 37, -2, 1.6, 6, 1.6, RONCE, rot=(0, 0, -30), pivot=(9.8, 37, -1))
    return m


PIERRE = Mat(PIERRE_SKZ, 9, -24, combine(speckles((70, 80, 118), .07), cracks(AUBE, .45, 1.0, (120, 54, 52))))
PIERRE_SOMBRE = Mat((26, 28, 50), 6, -12, speckles((48, 52, 84), .08))
NEANT = Mat((70, 30, 112), 18, 0, combine(speckles(VIOLET, .25, 1.0), speckles(TEXTE, .03, 1.0)), emissive=True)


def rupture():
    """L'Écho de la Rupture : un colosse fendu en deux, le néant au milieu, masque brisé et couronne d'éclats."""
    m = Rig("echo_of_rupture")
    m.bone("body", (0, 34, 0))
    # traîne : blocs de la Cité arrachés, de plus en plus petits
    m.bone("trail", (0, 22, 0), "body")
    for x, y, z, s, a in ((-6, 17, -2, 9, 12), (1, 11, 0, 7, -22), (-5, 6, 1, 5, 34), (1, 3, -2, 4, -14),
                          (-2, .5, 1, 2.5, 45), (6, 18, -4, 3, 28), (-11, 12, 3, 3, -36)):
        m.b("trail", x, y, z - s / 2, s, s, s, PIERRE, rot=(a, a * 2, a), pivot=(x + s / 2, y + s / 2, z))
    m.b("body", -7, 26, -4, 14, 6, 8, PIERRE_SOMBRE)
    m.b("body", -2.5, 30, -1.5, 5, 20, 3, NEANT)                           # la fêlure
    for s in (1, -1):
        m.side(s, "body", 2.5, 31, -5, 9, 9, 10, PIERRE, rot=(0, 0, -5), pivot=(3, 31, 0))
        m.side(s, "body", 3, 39, -6, 12, 14, 12, PIERRE, rot=(0, 0, -9), pivot=(4, 40, 0))
        m.side(s, "body", 4, 43, 5.6, 8, 1.2, .8, LUEUR_AUBE, rot=(0, 0, -9), pivot=(4, 40, 0))
        m.side(s, "body", 4, 47, 5.6, 6, 1, .8, LUEUR_AUBE, rot=(0, 0, -9), pivot=(4, 40, 0))
        for k, (dx, h) in enumerate(((7, 9), (11, 13), (14, 7))):
            m.side(s, "body", dx, 50, -3 - k, 2.4, h, 2.4, CRISTAL, rot=(-14, 0, -16 - k * 12), pivot=(dx, 51, -2))
    m.b("body", -2, 37, 1.2, 4, 4, 2, LUEUR_VIOLETTE, rot=(0, 0, 45))
    m.bone("head", (0, 54, 0), "body")
    gauche = Mat((190, 204, 240), 6, -30, dessin(
        "front", ["....", "....", "CCC.", "CWC.", "....", ".c..", "....", "..c.", "....", "...."],
        {"C": CIEL, "W": TEXTE, "c": (96, 110, 170)}, "CW"))
    droite = Mat((150, 160, 206), 7, -30, dessin(
        "front", ["....", "....", ".AAA", ".AWA", "...A", "..A.", ".A..", "..A.", "....", "...."],
        {"A": AUBE, "W": TEXTE}, "AW"))
    m.b("head", -4.6, 53, -2, 4, 10, 5, gauche)
    m.b("head", .8, 52, -2, 4, 10, 5, droite)
    m.b("head", -.8, 54, -1, 1.6, 8, 2, NEANT)
    m.b("head", -5, 61, -3, 10, 2.4, 5, PIERRE_SOMBRE)
    for x, rz, h in ((-5, 28, 7), (-2.2, 10, 9), (1, -12, 8), (3.6, -30, 6)):
        m.b("head", x, 63, -2, 1.6, h, 1.6, PIERRE, rot=(-10, 0, rz), pivot=(x + .8, 63, -1))
    m.bone("halo", (0, 56, -7), "body")
    for i in range(12):
        a = i * math.tau / 12
        x, y = math.sin(a) * 18, 56 + math.cos(a) * 18
        s = 3.4 if i % 3 == 0 else 2.2
        m.b("halo", x - s / 2, y - s / 2, -8, s, s, 1.6, LUEUR_VIOLETTE if i % 3 == 0 else PIERRE,
            rot=(0, 0, -math.degrees(a)), pivot=(x, y, -7))
    # bras dissemblables : le gauche entier et massif, le droit en morceaux qui lévitent
    m.bone("arm_a", (15, 50, 0), "body")
    m.b("arm_a", 13, 44, -5, 10, 10, 10, PIERRE)
    m.b("arm_a", 16, 31, -3.5, 7, 14, 7, PIERRE_SOMBRE)
    m.b("arm_a", 15, 15, -5, 10, 17, 10, PIERRE)
    m.b("arm_a", 14.6, 24, -5.4, 10.8, 2, 10.8, FILET_AUBE)
    for z in (-3.5, 0, 3.5):
        m.b("arm_a", 18, 7, z - 1.2, 2.4, 9, 2.4, CRISTAL, rot=(-8, 0, 6), pivot=(19, 15, z))
    m.bone("arm_b", (-15, 50, 0), "body")
    m.b("arm_b", -22, 45, -4, 8, 8, 8, PIERRE)
    m.b("arm_b", -22.5, 34, -2.5, 5, 7, 5, PIERRE_SOMBRE, rot=(12, 20, -8), pivot=(-20, 37, 0))
    m.b("arm_b", -23.5, 22, -3, 6, 8, 6, PIERRE, rot=(-8, -24, 10), pivot=(-20, 26, 0))
    for y in (31.5, 42):
        m.b("arm_b", -20.5, y, -1, 2, 2, 2, NEANT, rot=(45, 0, 45))
    for z, rz in ((-3, 14), (0, 0), (3, -14)):
        m.b("arm_b", -21.4, 11, z - .8, 1.6, 12, 1.6, GLACE_LUM, rot=(-12, 0, rz), pivot=(-20.6, 22, z))
    return m


MODELES = {"elite_sentinel": sentinelle, "echo": echo, "void_ray": raie, "crystal_grazer": brouteur,
           "frost_warden": gardienne, "echo_of_rupture": rupture}


# ------------------------------------------------------------------ animations (noms appelés par le code)

def _cle(values):
    return {f"{t:.2f}": [round(c, 2) for c in v] for t, v in values}


def _anim(duree, boucle, bones):
    out = {"animation_length": duree, "bones": bones}
    if boucle:
        out["loop"] = True
    return out


def _b(duree, axe, amp, signe=1):
    v = lambda k: [k if i == axe else 0 for i in range(3)]
    return {"rotation": _cle([(0, v(amp * signe)), (duree / 2, v(-amp * signe)), (duree, v(amp * signe))])}


def _geste(duree, *etapes, axe="rotation"):
    """Repos -> étapes (fraction, [x, y, z]) -> repos."""
    return {axe: _cle([(0, [0, 0, 0] if axe != "scale" else [1, 1, 1])] + [(duree * f, v) for f, v in etapes]
                      + [(duree, [0, 0, 0] if axe != "scale" else [1, 1, 1])])}


def _souffle(duree, h):
    return {"position": _cle([(0, [0, 0, 0]), (duree / 2, [0, h, 0]), (duree, [0, 0, 0])])}


ANIMATIONS = {
    "elite_sentinel": {
        "idle": _anim(3.0, True, {"body": _souffle(3.0, .5), "head": _b(3.0, 1, 8)}),
        "walk": _anim(1.2, True, {"leg_a": _b(1.2, 0, 26), "leg_b": _b(1.2, 0, 26, -1), "arm_b": _b(1.2, 0, 12),
                                  "body": _b(1.2, 1, 4)}),
        "dormant": _anim(1.0, True, {"head": {"rotation": [24, 0, 0]}, "body": {"position": [0, -2, 0]},
                                     "arm_b": {"rotation": [10, 0, 0]}}),
        "wake": _anim(1.0, False, {"head": {"rotation": _cle([(0, [24, 0, 0]), (.7, [-10, 0, 0]), (1, [0, 0, 0])])},
                                   "body": {"position": _cle([(0, [0, -2, 0]), (.7, [0, 1, 0]), (1, [0, 0, 0])])}}),
        "attack": _anim(.8, False, {"arm_b": _geste(.8, (.35, [-120, 0, 0]), (.6, [-35, 0, 0])),
                                    "body": _geste(.8, (.35, [-6, 18, 0]), (.6, [8, -14, 0]))}),
    },
    "echo": {
        "idle": _anim(2.6, True, {"body": _souffle(2.6, 1.4), "arm_a": _b(2.6, 2, 6), "arm_b": _b(2.6, 2, 6, -1),
                                  "shards": {"rotation": _cle([(0, [0, 0, 0]), (2.6, [0, 360, 0])])},
                                  "head": _b(2.6, 2, 5)}),
        "walk": _anim(1.0, True, {"body": {"rotation": [14, 0, 0]}, "arm_a": _b(1.0, 0, 24),
                                  "arm_b": _b(1.0, 0, 24, -1),
                                  "shards": {"rotation": _cle([(0, [0, 0, 0]), (1.0, [0, 180, 0])])}}),
        "attack": _anim(.6, False, {"arm_a": _geste(.6, (.4, [-100, -20, 0])),
                                    "arm_b": _geste(.6, (.4, [-100, 20, 0]))}),
        "blink": _anim(.5, False, {"body": _geste(.5, (.3, [.2, 1.5, .2]), (.6, [1.3, .8, 1.3]), axe="scale")}),
    },
    "void_ray": {
        "fly": _anim(2.0, True, {"wing_a": _b(2.0, 2, 18), "wing_b": _b(2.0, 2, 18, -1),
                                 "tip_a": _b(2.0, 2, 24), "tip_b": _b(2.0, 2, 24, -1), "tail": _b(2.0, 1, 10)}),
        "dive": _anim(.9, False, {"body": _geste(.9, (.35, [28, 0, 0]), (.7, [-18, 0, 0])),
                                  "wing_a": _geste(.9, (.35, [0, 20, 34]), (.7, [0, 0, -14])),
                                  "wing_b": _geste(.9, (.35, [0, -20, -34]), (.7, [0, 0, 14])),
                                  "tail": _geste(.9, (.5, [-24, 0, 0]))}),
    },
    "crystal_grazer": {
        "idle": _anim(3.0, True, {"body": _souffle(3.0, .4), "head": _geste(3.0, (.4, [28, 0, 0]), (.7, [28, 8, 0]))}),
        "walk": _anim(1.0, True, {"leg_a": _b(1.0, 0, 26), "leg_d": _b(1.0, 0, 26), "leg_b": _b(1.0, 0, 26, -1),
                                  "leg_c": _b(1.0, 0, 26, -1)}),
        "attack": _anim(.7, False, {"head": _geste(.7, (.35, [42, 0, 0]), (.6, [-18, 0, 0]))}),
    },
    "frost_warden": {
        "idle": _anim(3.2, True, {"body": _b(3.2, 2, 1.5), "head": _b(3.2, 1, 9), "arm_a": _b(3.2, 2, 4),
                                  "arm_b": _b(3.2, 2, 4, -1)}),
        "walk": _anim(1.6, True, {"body": _b(1.6, 2, 4), "arm_a": _b(1.6, 0, 16), "arm_b": _b(1.6, 0, 16, -1)}),
        "attack": _anim(.8, False, {"arm_a": _geste(.8, (.35, [-110, 0, 20]), (.6, [-30, 0, -10])),
                                    "arm_b": _geste(.8, (.35, [-40, 0, 0])), "body": _geste(.8, (.5, [12, 0, 0]))}),
        # ronces : les bras plongent vers le sol
        "ability_1": _anim(1.2, False, {"body": _geste(1.2, (.4, [22, 0, 0]), (.7, [22, 0, 0])),
                                        "arm_a": _geste(1.2, (.4, [-52, 0, 18]), (.7, [-52, 0, 18])),
                                        "arm_b": _geste(1.2, (.4, [-52, 0, -18]), (.7, [-52, 0, -18]))}),
        # pluie d'éclats : bras levés
        "ability_2": _anim(1.4, False, {"head": _geste(1.4, (.4, [-28, 0, 0]), (.7, [-28, 0, 0])),
                                        "arm_a": _geste(1.4, (.4, [-165, 0, 18]), (.7, [-165, 0, 18])),
                                        "arm_b": _geste(1.4, (.4, [-165, 0, -18]), (.7, [-165, 0, -18]))}),
        # appel : bras écartés
        "ability_3": _anim(1.4, False, {"body": _geste(1.4, (.45, [-10, 0, 0])),
                                        "arm_a": _geste(1.4, (.45, [-20, 0, -75]), (.7, [-20, 0, -75])),
                                        "arm_b": _geste(1.4, (.45, [-20, 0, 75]), (.7, [-20, 0, 75]))}),
    },
    "echo_of_rupture": {
        "idle": _anim(4.0, True, {"body": _souffle(4.0, 2), "arm_a": _b(4.0, 2, 3), "arm_b": _b(4.0, 2, 6, -1),
                                  "halo": {"rotation": _cle([(0, [0, 0, 0]), (4.0, [0, 0, 90])])},
                                  "trail": {"rotation": _cle([(0, [0, -14, 0]), (2.0, [0, 14, 0]),
                                                              (4.0, [0, -14, 0])])}}),
        "float": _anim(2.0, True, {"body": {"rotation": [10, 0, 0], **_souffle(2.0, 1)}, "arm_a": _b(2.0, 0, 10),
                                   "arm_b": _b(2.0, 0, 10, -1),
                                   "halo": {"rotation": _cle([(0, [0, 0, 0]), (2.0, [0, 0, 90])])}}),
        "attack": _anim(1.0, False, {"arm_a": _geste(1.0, (.4, [-125, 0, 0]), (.62, [-30, 0, 0])),
                                     "body": _geste(1.0, (.4, [-8, 20, 0]), (.62, [14, -14, 0]))}),
        # rayon de mémoire : le halo s'emballe, le masque se penche
        "ability_1": _anim(1.6, False, {"head": _geste(1.6, (.35, [-18, 0, 0]), (.6, [14, 0, 0])),
                                        "halo": {"rotation": _cle([(0, [0, 0, 0]), (1.6, [0, 0, 360])]),
                                                 "scale": _cle([(0, [1, 1, 1]), (.8, [1.35, 1.35, 1]),
                                                                (1.6, [1, 1, 1])])}}),
        # appel des Échos
        "ability_2": _anim(1.6, False, {"arm_a": _geste(1.6, (.45, [-30, 0, -70]), (.75, [-30, 0, -70])),
                                        "arm_b": _geste(1.6, (.45, [-30, 0, 70]), (.75, [-30, 0, 70])),
                                        "trail": _geste(1.6, (.5, [0, 140, 0]))}),
        # onde : les deux bras s'abattent
        "ability_3": _anim(1.4, False, {"arm_a": _geste(1.4, (.55, [-170, 0, 0]), (.72, [-25, 0, 0])),
                                        "arm_b": _geste(1.4, (.55, [-170, 0, 0]), (.72, [-25, 0, 0])),
                                        "body": _geste(1.4, (.55, [0, 6, 0]), (.72, [0, -8, 0]), axe="position")}),
        "phase_change": _anim(2.0, False, {"body": _geste(2.0, (.5, [1.12, 1.12, 1.12]), axe="scale"),
                                           "head": _geste(2.0, (.5, [-32, 0, 0])),
                                           "halo": {"rotation": _cle([(0, [0, 0, 0]), (2.0, [0, 0, 720])])}}),
        "death": _anim(1.0, False, {"body": {"rotation": _cle([(0, [0, 0, 0]), (1.0, [18, 0, 8])]),
                                             "position": _cle([(0, [0, 0, 0]), (1.0, [0, -10, 0])])},
                                    "halo": {"scale": _cle([(0, [1, 1, 1]), (1.0, [2.2, 2.2, 1])])},
                                    "arm_b": {"position": _cle([(0, [0, 0, 0]), (1.0, [-10, -14, 0])])}}),
    },
}
