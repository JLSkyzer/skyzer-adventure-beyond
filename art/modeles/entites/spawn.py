"""La grande Sentinelle du spawn (10 blocs) et l'Aubergiste de la Taverne des Éveillés."""
import math

from commun import (AMBRE, AUBE, AURORE, BRAISE, BRONZE, BRONZE_LISSE, BRONZE_SOMBRE, FER_SOMBRE, GIVRE_LUM, NUIT,
                    PIERRE, PIERRE_GRAVEE, PIERRE_MOUSSE, PIERRE_RUNES, PIERRE_SOMBRE, PLAQUE, PLAQUE_LISSE, SEVE,
                    SEVE_PALE, TEXTE, Mat, Rig, combine, cracks, dessin, frame, mix, orbit_star, plates, put, ragged,
                    runes, speckles, streaks, stripes)


# ================================================================ Sentinelle du spawn
def sentinelle():
    m = Rig("sentinelle")
    banniere = Mat((46, 52, 112), 6, -14, combine(frame(mix(AUBE, AMBRE, .2), ("front", "back"), inset=1),
                                                  orbit_star(AURORE, mix(AURORE, TEXTE, .45), TEXTE), ragged(.1)))
    lame = Mat((158, 184, 224), 6, -34, combine(speckles((200, 220, 250), .03),
                                                runes((40, 214, 196), ("front", "back"), (92, 132, 170))))
    fond = Mat((18, 22, 40), 4, -8)
    coeur = Mat((26, 34, 58), 4, -10, orbit_star(AURORE, mix(AURORE, TEXTE, .45), TEXTE), res=2)
    oeil = Mat((20, 26, 44), 3, 0, dessin(
        "front", ["...oooooo...", ".ooaaaaaaoo.", "oaaaaeeaaaao", "oaaaeeeeaaao", "oaaaaeeaaaao", ".ooaaaaaaoo.",
                  "...oooooo..."], {"o": (255, 140, 82), "a": (255, 196, 110), "e": (255, 246, 222)}, "oae"))

    m.bone("legs", (0, 0, 0))
    m.bone("body", (0, 56, 0))
    m.bone("head", (0, 136, 0), "body")
    m.bone("eye", (0, 148, 12), "head")

    for s in (1, -1):
        m.side(s, "legs", 3, 0, -11, 18, 8, 25, PIERRE_GRAVEE)
        m.side(s, "legs", 5, 0, 13.4, 14, 5, 4, PLAQUE)
        m.side(s, "legs", 5, 8, -8, 14, 24, 16, PIERRE)
        m.side(s, "legs", 4, 10, -9, 16, 4, 18, BRONZE)
        m.side(s, "legs", 6, 15, 7.4, 12, 15, 2.4, PLAQUE)
        m.side(s, "legs", 3.6, 30, -9.4, 16.8, 9, 19.6, PLAQUE)
        m.side(s, "legs", 9.4, 32, 10, 5, 5, 1.2, SEVE, rot=(0, 0, 45))
        m.side(s, "legs", 5.4, 39, -8, 13.4, 19, 16, PIERRE_RUNES)
        m.side(s, "legs", 20, 6, -5, 2, 22, 9, PIERRE_MOUSSE)

    # hanches et abdomen
    m.b("body", -20, 54, -11, 40, 11, 22, PIERRE_GRAVEE)
    m.b("body", -21, 62, -12, 42, 5, 24, BRONZE)
    for s in (1, -1):
        m.side(s, "body", 12, 34, -10, 11, 24, 4, PLAQUE, rot=(0, 0, 9), pivot=(14, 58, 0))
        m.side(s, "body", 17, 36, -6, 5, 22, 14, PIERRE_GRAVEE, rot=(0, 0, 10), pivot=(18, 58, 0))
    m.b("body", -13, 12, 9.5, 26, 52, 1.6, banniere)
    m.b("body", -12, 61, 10.5, 24, 5, 2.4, BRONZE_LISSE)
    m.b("body", -15, 66, -9, 30, 18, 18, PIERRE_SOMBRE)
    m.b("body", -12, 70, 8.6, 24, 4, 2, PLAQUE_LISSE)
    m.b("body", -10, 76, 8.6, 20, 4, 2, PLAQUE_LISSE)
    # torse
    m.b("body", -25, 82, -14, 50, 34, 27, PIERRE_GRAVEE)
    m.b("body", -19, 86, 12.6, 38, 28, 2.6, PLAQUE)
    m.b("body", -13, 88, 15, 26, 24, .8, coeur)
    m.both("body", 19.6, 85, 12.8, 5, 28, 1.4, PIERRE_RUNES)
    m.b("body", -22, 80, -15, 44, 5, 29, BRONZE)
    m.b("body", -18, 90, -17.4, 36, 24, 3.6, PIERRE_RUNES)
    m.b("body", -22, 115, -15, 44, 8, 29, PLAQUE)
    m.b("body", -13, 122, -11, 26, 9, 22, PIERRE_SOMBRE)
    m.b("body", -16, 126, -13, 32, 5, 26, BRONZE_LISSE)
    # épaulières et flèches de givre
    for s in (1, -1):
        m.side(s, "body", 23, 106, -15, 20, 20, 30, PLAQUE)
        m.side(s, "body", 25, 125, -12, 15, 7, 24, PIERRE_MOUSSE)
        m.side(s, "body", 24, 103, -16, 22, 4, 32, BRONZE)
        m.side(s, "body", 42.6, 110, -8, 2, 11, 16, PIERRE_RUNES)
        m.side(s, "body", 31, 130, -7, 7, 24, 7, PIERRE_GRAVEE, rot=(0, 0, -14), pivot=(34, 130, -3))
        m.side(s, "body", 36.6, 152, -5.4, 4, 13, 4, GIVRE_LUM, rot=(0, 0, -14), pivot=(34, 130, -3))
        # bras : du coude aux mains jointes sur le pommeau
        m.side(s, "body", 27, 80, -6, 12, 28, 13, PIERRE_SOMBRE)
        m.side(s, "body", 25.6, 74, -7.4, 15, 12, 16, PLAQUE)
        m.side(s, "body", 6, 70, 9, 30, 11, 10, PIERRE_GRAVEE, rot=(0, 31, 0), pivot=(32, 75, 5))
        m.side(s, "body", 1.2, 68, 17, 10, 14, 12, PLAQUE)
        m.side(s, "body", 2, 78, 16.6, 10.6, 3, 13, BRONZE_LISSE)
    # l'espadon planté devant elle
    m.b("body", -3.4, 64, 20, 6.8, 22, 6.8, BRONZE_SOMBRE)
    m.b("body", -5, 85, 18.6, 10, 10, 9.6, BRONZE, rot=(0, 0, 45))
    m.b("body", -3, 87, 28, 6, 6, 1.4, SEVE, rot=(0, 0, 45))
    m.b("body", -20, 58, 19, 40, 7, 9, BRONZE)
    m.both("body", 18, 56, 18.4, 6, 11, 10, PLAQUE)
    m.b("body", -4, 57.5, 27.6, 8, 8, 1.6, SEVE_PALE, rot=(0, 0, 45))
    m.b("body", -6, 12, 21, 12, 46, 4.4, lame)
    m.b("body", -4.2, 6, 21.4, 8.4, 6.4, 3.6, lame)
    m.b("body", -2.2, 1, 21.8, 4.4, 5.4, 2.8, lame)
    m.both("body", 6, 16, 22, 1.2, 40, 2.4, GIVRE_LUM)

    # tête : un seul œil sous la visière
    m.b("head", -12, 134, -11, 24, 24, 22, PIERRE)
    m.b("head", -9, 140, 10.6, 18, 15, 1, fond)
    m.b("eye", -6, 144.5, 11.4, 12, 7, 1.6, oeil)
    m.b("head", -14, 154, -13, 28, 8, 29, PLAQUE)
    m.b("head", -10, 161.6, -11, 20, 5, 23, PIERRE_GRAVEE)
    for s in (1, -1):
        m.side(s, "head", 9, 132, 4, 6, 23, 11, PLAQUE_LISSE)
        m.side(s, "head", 13.6, 140, -4, 3, 18, 8, BRONZE)
        m.side(s, "head", 13, 156, -2, 4, 22, 5, PLAQUE, rot=(0, 0, -24), pivot=(15, 157, 0))
        m.side(s, "head", 14, 177, -1, 2.4, 9, 3, GIVRE_LUM, rot=(0, 0, -24), pivot=(15, 157, 0))
    m.b("head", -7, 131, 8, 14, 9, 6, BRONZE_SOMBRE)
    m.b("head", -2.4, 160, -9, 4.8, 15, 20, BRONZE_LISSE)
    m.b("head", -1.6, 174, -4, 3.2, 8, 8, SEVE, rot=(0, 45, 0))

    # la grande orbite inclinée derrière les épaules, et son étincelle
    cx, cy, rx, ry = 0.0, 140.0, 46.0, 21.0
    tilt = math.radians(26)
    pts = []
    for k in range(29):
        a = 2 * math.pi * k / 28
        ex, ey = math.cos(a) * rx, math.sin(a) * ry
        pts.append((cx + ex * math.cos(tilt) - ey * math.sin(tilt), cy + ex * math.sin(tilt) + ey * math.cos(tilt)))
    for k, ((x0, y0), (x1, y1)) in enumerate(zip(pts, pts[1:])):
        mx, my, ln = (x0 + x1) / 2, (y0 + y1) / 2, math.hypot(x1 - x0, y1 - y0) + .8
        ang = math.degrees(math.atan2(y1 - y0, x1 - x0))
        mat = Mat(AURORE if mx < 0 else mix(AUBE, AMBRE, .25), 8, 0, emissive=True)
        m.b("body", mx - ln / 2, my - 1.2, -20 - (k % 2) * .2, ln, 2.4, 1.6, mat, rot=(0, 0, ang), pivot=(mx, my, -19))
    ex, ey = pts[2]
    star = Mat(mix(TEXTE, AURORE, .3), 8, 0, emissive=True)
    for w, h, d, z in ((1.2, 24, 1.4, -20.2), (3, 13, 2.2, -20.6), (18, 1.2, 1.4, -20.3), (10, 3, 2.2, -20.7)):
        m.b("body", ex - w / 2, ey - h / 2, z, w, h, d, star)
    m.b("body", ex - 3, ey - 3, -21, 6, 6, 3.2, star, rot=(0, 0, 45))
    return m


# ================================================================ Aubergiste
PEAU = (214, 158, 124)
ROUX = (196, 92, 52)


def aubergiste():
    m = Rig("aubergiste")
    m.scale = .9

    def mat(color, grain=6, edge=-16, pattern=None, **kw):
        return Mat(color, grain, edge, pattern, res=2, **kw)

    peau = mat(PEAU, 4, -14)
    visage = mat(PEAU, 3, -12, combine(
        dessin("front", [
            "................",
            "................",
            "................",
            "................",
            "................",
            "..bbbbb..bbbbb..",
            "..bbbb....bbbb..",
            "...wik....kiw...",
            "...wkk....kkw...",
            "................",
            ".rr..........rr.",
            ".rrr........rrr.",
            "................",
            "................",
            "................",
            "................"],
            {"b": mix(ROUX, NUIT, .25), "w": (244, 246, 252), "i": (80, 240, 214), "k": (34, 40, 70),
             "r": (226, 128, 108)})))
    poil = mat(ROUX, 12, -14, streaks(mix(ROUX, NUIT, .28), mix(ROUX, AMBRE, .6), .55))
    chemise = mat((38, 116, 118), 7, -14, stripes((52, 140, 138), 5))
    pantalon = mat((46, 44, 74), 5, -14)
    botte = mat((74, 48, 46), 6, -22, frame((112, 76, 62), ("front",)))
    cuir = mat((150, 86, 56), 7, -24, frame((196, 132, 82)))
    tablier = mat((222, 226, 240), 5, -26, combine(speckles((196, 192, 204), .03),
                                                   frame((170, 178, 204), ("front",), inset=1)))
    poche = mat((206, 212, 232), 4, -30, frame((150, 158, 190), ("front",)))
    laiton = mat(mix(AMBRE, (170, 110, 60), .3), 6, -34)
    torchon = mat((232, 112, 76), 6, -20, stripes((244, 226, 216), 4))
    bandeau = mat((40, 196, 170), 6, -22, speckles(TEXTE, .05))
    bois = mat((126, 78, 56), 5, -20, streaks((96, 56, 42), (156, 104, 70), .6))
    cercle = mat((92, 104, 138), 5, -24)
    mousse = mat((240, 244, 255), 7, -16)

    m.bone("body", (0, 12, 0))
    m.bone("head", (0, 24, 0), "body")
    m.bone("arm_r", (-5.5, 22, 0), "body")
    m.bone("arm_l", (5.5, 22, 0), "body")

    for s in (1, -1):
        m.side(s, "root", .4, 3, -2, 3.8, 9.2, 4, pantalon)
        m.side(s, "root", .2, 0, -2.3, 4.2, 3.6, 4.8, botte)

    m.b("body", -5, 12, -2.8, 10, 12, 5.6, chemise)
    m.b("body", -5.3, 12, -3, 10.6, 5.4, 6.6, chemise)
    m.b("body", -2, 22, 2.7, 4, 2, .4, mat(PEAU, 4, 0))
    m.b("body", -3.6, 17, 3.5, 7.2, 4.6, .5, tablier)
    m.b("body", -4.6, 5, 3.6, 9.2, 12, .6, tablier)
    m.both("body", 2.4, 21.4, 2.8, 1, 2.8, .6, cuir)
    m.b("body", -5.6, 15.8, -3.2, 11.2, 1.6, 7.2, cuir)
    m.b("body", -1.2, 15.6, 4, 2.4, 2, .6, laiton)
    m.b("body", -2.6, 9.4, 4.2, 5.2, 3.6, .4, poche)
    m.b("body", .2, 12.4, 4.3, .8, 2.6, .4, bois, rot=(0, 0, -16))
    m.b("body", .4, 14.6, 4.2, 1.8, 1.4, .6, bois, rot=(0, 0, -16))
    m.b("body", 4.2, 12, 3.2, 2, 3.4, 1.4, mat((70, 190, 176), 6, -30))
    m.b("body", 4.7, 15.4, 3.4, 1, 1, 1, laiton)
    # torchon sur l'épaule gauche
    m.b("body", 1.8, 24, -3.4, 3.2, .8, 6.8, torchon)
    m.b("body", 1.8, 18.5, 3.1, 3.2, 6, .8, torchon)
    m.b("body", 1.8, 19.5, -3.6, 3.2, 5, .8, torchon)

    m.b("head", -4, 24.2, -4, 8, 8, 8, visage)
    m.b("head", -1, 26.6, 4, 2, 2.4, 1.2, mat((206, 140, 110), 3, -14))
    m.both("head", .2, 25.4, 3.8, 3.4, 1.6, 1, poil, rot=(0, 0, -14), pivot=(.4, 26.6, 4.3))
    m.b("head", -3.6, 21.8, 2.6, 7.2, 2.4, 2, poil)
    m.b("head", -2.4, 20.2, 2.9, 4.8, 1.8, 1.6, poil)
    m.both("head", 3.4, 23.6, .4, 1.2, 4.6, 3.8, poil)
    m.b("head", -4.4, 30.8, -4.4, 8.8, 2.4, 8.6, poil)
    m.b("head", -4.5, 26, -4.5, 9, 5.4, 3, poil)
    m.b("head", -4.6, 29.8, -4.6, 9.2, 1.4, 9.2, bandeau)
    m.b("head", -3, 33, -2.6, 5, 1.2, 5.4, poil, rot=(0, 0, -6))
    m.both("head", 4, 26.6, -1, .8, 2, 1.8, peau)
    m.b("head", 4.3, 25.4, -.6, .8, 1.2, 1, laiton)
    m.b("head", -2, 28.6, -6.4, 4, 3, 2.2, poil)

    for s, arm in ((1, "arm_l"), (-1, "arm_r")):
        m.side(s, arm, 5, 17.8, -2.2, 3.6, 6.4, 4.4, chemise)
        m.side(s, arm, 4.8, 17, -2.5, 4.1, 1.8, 5, tablier)
        m.side(s, arm, 5.2, 12.8, -1.8, 3.2, 4.4, 3.6, peau)
        m.side(s, arm, 5.1, 14.2, -1.9, 3.4, 1.4, 3.8, cuir)
        m.side(s, arm, 5.2, 11, -1.8, 3.2, 2, 3.6, peau)
    # la chope, tenue dans la main droite
    m.b("arm_r", -9.2, 9.6, 1, 4.4, 5.4, 4.4, bois)
    for y in (10.4, 13.4):
        m.b("arm_r", -9.4, y, .8, 4.8, .8, 4.8, cercle)
    m.b("arm_r", -9, 15, 1.2, 4, 1.2, 4, mousse)
    m.b("arm_r", -8, 16, 2, 2.2, .8, 2, mousse)
    m.b("arm_r", -5.8, 14.2, 4.2, 1, 1.2, 1.4, mousse)
    return m
