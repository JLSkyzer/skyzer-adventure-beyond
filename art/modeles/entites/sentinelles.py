"""Les quatre Sentinelles des Ruines : automates de pierre taillée, runes d'aurore, bronze et mousse."""
from commun import (AUBE, AURORE, BRAISE, BRONZE, BRONZE_LISSE, BRONZE_SOMBRE, FER_SOMBRE, GIVRE, GIVRE_LUM, NUIT,
                    PIERRE, PIERRE_GRAVEE, PIERRE_MOUSSE, PIERRE_RUNES, PIERRE_SOMBRE, PLAQUE, PLAQUE_LISSE, SEVE,
                    SEVE_PALE, TEXTE, VIDE, Mat, Rig, combine, dessin, frame, mix, orbit_star, ragged, speckles,
                    stripes)

ARDOISE_SOMBRE = (30, 36, 58)


def tabard(trim=True):
    t = (178, 74, 62)
    extra = [stripes(mix(t, NUIT, .28), 4)]
    if trim:
        extra.append(dessin("front", ["..e..", ".e.e.", "e...e", ".e.e.", "..e.."], {"e": mix(TEXTE, AURORE, .4)}, "e"))
    return Mat(t, 8, -16, combine(*extra, ragged(.22)))


# ================================================================ Gardienne : mêlée et grand pavois
def gardienne():
    m = Rig("sentinel_warden")
    m.scale = .9
    visiere = Mat(ARDOISE_SOMBRE, 3, 0, dessin(
        "front", ["aaaaaaa", "aaaaaaa", "...a...", "...a..."], {"a": mix(AURORE, TEXTE, .2)}, "a"))
    pavois = Mat((58, 70, 104), 6, -26, combine(orbit_star(AURORE, mix(AURORE, TEXTE, .45), TEXTE),
                                                frame((190, 208, 240), ("front",), inset=1)), res=2)
    m.bone("body", (0, 14, 0))
    m.bone("head", (0, 28, 0), "body")
    m.bone("right_arm", (-9, 27, 0), "body")
    m.bone("left_arm", (9, 27, 0), "body")
    m.bone("right_leg", (-3.5, 14, 0))
    m.bone("left_leg", (3.5, 14, 0))

    for s, leg in ((1, "left_leg"), (-1, "right_leg")):
        m.side(s, leg, 1.4, 7, -2.6, 4.6, 8, 5.2, PIERRE_SOMBRE)
        m.side(s, leg, .9, 1.5, -3.4, 5.8, 7.5, 6.8, PIERRE_GRAVEE)
        m.side(s, leg, 1.6, 7.4, 2.4, 4.4, 3.4, 1.6, BRONZE_LISSE)
        m.side(s, leg, .6, 0, -3.8, 6.6, 2.4, 9, PLAQUE_LISSE)

    m.b("body", -6, 13.4, -4, 12, 3.2, 8, BRONZE)
    m.b("body", -4.6, 16.4, -3, 9.2, 3, 6, FER_SOMBRE)
    m.b("body", -8.5, 19, -5, 17, 10, 10, PIERRE_GRAVEE)
    m.b("body", -6, 20.4, 5, 12, 7.6, 1.4, PLAQUE)
    m.b("body", -2.2, 21.8, 6.2, 4.4, 4.4, 1, SEVE, rot=(0, 0, 45))
    m.b("body", -9.5, 28, -5.6, 19, 2.6, 11.2, BRONZE_LISSE)
    m.b("body", -6.5, 20, -7.2, 13, 9, 2.6, PIERRE_RUNES)
    m.b("body", -7, 29, -7.6, 8, 3.4, 4, PIERRE_MOUSSE, rot=(0, 8, 6))
    m.b("body", -3.6, 5.5, 4, 7.2, 9.5, .6, tabard(), rot=(-4, 0, 0), pivot=(0, 15, 4.3))

    m.b("head", -4.5, 30, -4.5, 9, 8.5, 9, PIERRE)
    m.b("head", -3.8, 31, 4.5, 7.6, 6.4, .6, visiere)
    m.b("head", -5.2, 36.4, -5.2, 10.4, 2.8, 10.8, PLAQUE)
    m.both("head", 3.9, 30, 2, 1.8, 5.4, 3.8, PLAQUE_LISSE)
    m.b("head", -2.6, 29.2, 4, 5.2, 1.8, 1.8, BRONZE_SOMBRE)
    m.b("head", -1, 39, -5, 2, 3.6, 9, tabard(False))
    m.b("head", -1, 39.2, 3.4, 2, 2.4, 2.2, BRONZE_LISSE)
    m.b("head", -1, 41.6, -5.8, 2, 2.2, 5, tabard(False))

    for s, arm in ((1, "left_arm"), (-1, "right_arm")):
        m.side(s, arm, 8.2, 24.4, -4.4, 7.4, 6.6, 8.8, PLAQUE)
        m.side(s, arm, 9, 31, -3.4, 5.4, 2, 6.8, PIERRE_MOUSSE)
        m.side(s, arm, 9.6, 17, -2.4, 4.4, 8, 4.8, PIERRE_SOMBRE)
        m.side(s, arm, 9, 11.4, -3, 5.6, 7, 6, PIERRE_GRAVEE)
        m.side(s, arm, 8.8, 16.4, -3.3, 6, 1.6, 6.6, BRONZE_LISSE)

    # lance-masse tenue vers l'avant
    m.b("right_arm", -12.8, 12.4, -6, 1.9, 1.9, 20, BRONZE_SOMBRE)
    m.b("right_arm", -13.3, 11.9, -8, 2.9, 2.9, 2, BRONZE_LISSE)
    m.b("right_arm", -14.6, 10.6, 13, 5.5, 5.5, 5, PLAQUE, rot=(0, 0, 45))
    m.b("right_arm", -12.8, 12.4, 17.6, 1.9, 1.9, 5, GIVRE_LUM)
    m.b("right_arm", -12.4, 17, 14.2, 1.1, 3, 1.6, SEVE)
    m.b("right_arm", -12.4, 7.2, 14.2, 1.1, 3, 1.6, SEVE)
    m.b("right_arm", -17.4, 12.8, 14.2, 3, 1.1, 1.6, SEVE)

    # pavois : porté sur le flanc, légèrement tourné vers l'extérieur
    piv = (14, 18, 5)
    ang = (0, 24, 0)
    m.b("left_arm", 8.6, 5.5, 5, 11, 22, 1.8, pavois, rot=ang, pivot=piv)
    m.b("left_arm", 8, 27, 4.7, 12.2, 2.2, 2.4, BRONZE_LISSE, rot=ang, pivot=piv)
    m.b("left_arm", 9.6, 3.4, 4.9, 9, 2.4, 2, BRONZE_LISSE, rot=ang, pivot=piv)
    m.b("left_arm", 11.6, 1.6, 5, 5, 2, 1.8, PLAQUE_LISSE, rot=ang, pivot=piv)
    m.b("left_arm", 11, 29, 5, 6.2, 2.4, 1.8, PLAQUE, rot=ang, pivot=piv)
    m.b("left_arm", 7.8, 7, 4.8, 1.2, 20, 2.2, PLAQUE_LISSE, rot=ang, pivot=piv)
    m.b("left_arm", 19.2, 7, 4.8, 1.2, 20, 2.2, PLAQUE_LISSE, rot=ang, pivot=piv)
    return m


# ================================================================ Lanceuse de Sève : tireuse
def lanceuse():
    m = Rig("sentinel_sapcaster")
    m.scale = .85
    verre = Mat((46, 200, 176), 10, 0, speckles(mix(AURORE, TEXTE, .65), .09, 1.0), emissive=True, alpha=215)
    capuche = Mat((52, 62, 94), 7, -22, speckles((78, 90, 128), .05))
    m.bone("body", (0, 12, 0))
    m.bone("head", (0, 24, 0), "body")
    m.bone("right_arm", (-6, 22, 0), "body")
    m.bone("left_arm", (6, 22, 0), "body")
    m.bone("right_leg", (-2.5, 12, 0))
    m.bone("left_leg", (2.5, 12, 0))

    for s, leg in ((1, "left_leg"), (-1, "right_leg")):
        m.side(s, leg, 1, 6.6, -1.4, 2.8, 6.6, 3, PIERRE_SOMBRE, rot=(-20, 0, 0), pivot=(2.4, 12.6, 0))
        m.side(s, leg, 1.2, 1, -.4, 2.4, 7, 2.4, BRONZE_SOMBRE, rot=(14, 0, 0), pivot=(2.4, 7, .8))
        m.side(s, leg, .8, 4.6, .6, 3.2, 3, 3.2, PLAQUE)
        m.side(s, leg, .6, 0, -2.4, 3.8, 1.6, 6, PLAQUE_LISSE)

    m.b("body", -3.6, 11.4, -2.4, 7.2, 2.8, 4.8, BRONZE)
    m.b("body", -2.4, 14, -1.8, 4.8, 4.4, 3.6, FER_SOMBRE)
    m.b("body", -5, 17.6, -3.2, 10, 6.8, 6.4, PIERRE_GRAVEE)
    m.b("body", -1.6, 19, 3.2, 3.2, 3.2, 1, SEVE, rot=(0, 0, 45))
    m.b("body", -5.6, 23.4, -3.6, 11.2, 1.8, 7.2, BRONZE_LISSE)
    m.b("body", -2.8, 3.4, 2.5, 5.6, 9, .5, tabard(), rot=(-5, 0, 0), pivot=(0, 12.4, 2.8))
    m.b("body", -3.2, 5, -2.9, 6.4, 7.4, .5, tabard(False), rot=(8, 0, 0), pivot=(0, 12.4, -2.6))
    # réservoir dorsal
    m.b("body", -3.8, 15.6, -9, 7.6, 10, 5.4, verre)
    m.b("body", -4.4, 14, -9.6, 8.8, 2, 6.6, BRONZE)
    m.b("body", -4.4, 25.2, -9.6, 8.8, 2, 6.6, BRONZE)
    m.both("body", 3.4, 15.8, -9.4, 1, 9.6, 1, BRONZE_LISSE)
    m.b("body", -1.2, 27, -7.4, 2.4, 2.4, 2.4, SEVE_PALE, rot=(0, 45, 0))
    m.b("body", 3.8, 17, -5, 3.4, 1.4, 1.4, BRONZE_SOMBRE, rot=(0, -24, 0))

    m.b("head", -3.6, 25.6, -3.6, 7.2, 7, 7.2, PIERRE_SOMBRE)
    m.b("head", -2.8, 26.4, 3.6, 5.6, 5.4, .8, Mat((24, 30, 50), 3, -10, combine(
        dessin("front", [".ooo.", "oaaao", "oaeao", "oaaao", ".ooo."],
               {"o": (190, 130, 80), "a": mix(AURORE, TEXTE, .1), "e": TEXTE}, "ae"))))
    m.b("head", -4.4, 31.6, -4.6, 8.8, 2.4, 9.8, capuche)
    m.both("head", 3.4, 26, -4.4, 1.4, 6.4, 8, capuche)
    m.b("head", -3.4, 33.8, -3.6, 6.8, 1.8, 6, capuche)
    m.b("head", -1.2, 34.6, -6.4, 2.4, 2.4, 5, capuche, rot=(18, 0, 0))
    m.both("head", 3.4, 33, -1, .8, 6, .8, BRONZE_SOMBRE, rot=(0, 0, -26), pivot=(3.8, 33, -.6))
    m.both("head", 5.4, 38.2, -1.6, 2, 2, 2, SEVE)
    m.b("head", -2.2, 24.6, 2, 4.4, 1.4, 2.2, BRONZE_SOMBRE)

    # bras droit : fin, griffu
    m.side(-1, "right_arm", 5.2, 20.6, -2.4, 4.4, 4, 4.8, PLAQUE)
    m.side(-1, "right_arm", 6.2, 14.6, -1.2, 2.4, 6.4, 2.4, BRONZE_SOMBRE, rot=(0, 0, 8), pivot=(7, 21, 0))
    m.side(-1, "right_arm", 6.4, 9, -.8, 3, 6.4, 3, PIERRE_GRAVEE, rot=(-14, 0, 0), pivot=(7.8, 15, 0))
    for x, z in ((6.2, 2.4), (8.4, 2.4), (7.3, -.2)):
        m.side(-1, "right_arm", x, 5.8, z, 1, 3.6, 1, GIVRE, rot=(-14, 0, 0), pivot=(7.8, 15, 0))

    # bras gauche : le canon à Sève
    m.side(1, "left_arm", 5, 20, -3, 5.4, 5, 6, PLAQUE)
    m.side(1, "left_arm", 6.4, 16, -1.4, 2.8, 5, 2.8, BRONZE_SOMBRE)
    m.side(1, "left_arm", 5.4, 11.6, -5, 5.6, 5.6, 11, BRONZE)
    m.side(1, "left_arm", 6.2, 17.2, -3.4, 4, 3, 6, verre)
    for z in (-1.2, 2, 5.2):
        m.side(1, "left_arm", 5, 11.2, z, 6.4, 6.4, 1.2, BRONZE_LISSE)
    m.side(1, "left_arm", 6.4, 12.6, 6, 3.6, 3.6, 4, FER_SOMBRE)
    m.side(1, "left_arm", 5.6, 11.8, 9.6, 5.2, 5.2, 2.4, PLAQUE)
    m.side(1, "left_arm", 6.8, 13, 12, 2.8, 2.8, .6, SEVE_PALE)
    m.side(1, "left_arm", 7.2, 13.4, 13.6, 2, 2, 2, SEVE, rot=(45, 45, 0))
    return m


# ================================================================ Drone
def drone():
    m = Rig("sentinel_drone")
    m.scale = .65
    coque = Mat(PIERRE.color, 8, -26, speckles((110, 126, 164), .06), res=2)
    plaque = Mat((156, 174, 212), 6, -34, res=2)
    bronze = Mat(BRONZE_LISSE.color, 7, -26, res=2)
    oeil = Mat((22, 28, 46), 3, -8, dessin(
        "front", ["..oooo..", ".oaaaao.", "oaaeaaao", "oaaeeaao", "oaaeeaao", "oaaaeaao", ".oaaaao.", "..oooo.."],
        {"o": (232, 142, 88), "a": (46, 204, 184), "e": (216, 255, 246)}, "ae"), res=2)
    lame = Mat((180, 214, 248), 6, -30, res=2)
    pointe = Mat(mix(AURORE, TEXTE, .2), 8, 0, emissive=True, res=2)
    m.bone("body", (0, 4, 0))
    m.bone("right_wing", (-3.4, 5, 0), "body")
    m.bone("left_wing", (3.4, 5, 0), "body")

    m.b("body", -3.2, 1.4, -3, 6.4, 6, 6, coque)
    m.b("body", -2.4, 2, 3, 4.8, 4.8, .6, oeil)
    m.b("body", -3.8, 6.8, -3.4, 7.6, 1.4, 7.6, plaque)
    m.b("body", -3.6, 1, -3.4, 7.2, 1, 7.2, bronze)
    m.b("body", -2, 8.2, -2, 4, 1.2, 4, bronze)
    m.b("body", -.5, 9.4, -.5, 1, 2.6, 1, bronze)
    m.b("body", -.9, 11.6, -.9, 1.8, 1.8, 1.8, pointe, rot=(0, 45, 0))
    m.b("body", -1.4, -.6, -1.4, 2.8, 1.6, 2.8, bronze)
    m.b("body", -.9, -2.2, -.9, 1.8, 1.8, 1.8, pointe, rot=(45, 0, 45))
    m.b("body", -.5, 3, -6.2, 1, 2.8, 3.4, plaque, rot=(14, 0, 0))
    m.b("body", -.4, 5.4, -8, .8, 1.4, 2.6, pointe, rot=(30, 0, 0))
    m.both("body", 1.6, 1.4, 3.1, 1.2, .8, .8, bronze)
    for s, wing in ((1, "left_wing"), (-1, "right_wing")):
        m.side(s, wing, 3.2, 3.8, -1.2, 2.2, 2.4, 2.4, bronze)
        m.side(s, wing, 5, 5, -.8, 7.4, 1, 2.6, lame, rot=(0, 10, 18), pivot=(5, 5.4, 0))
        m.side(s, wing, 11.6, 7, -2, 3.6, .8, 1.8, pointe, rot=(0, 20, 28), pivot=(11.8, 7.4, -1))
        m.side(s, wing, 5, 4.2, -3.6, 6, .8, 2.4, lame, rot=(0, 26, 4), pivot=(5, 4.6, -1))
        m.side(s, wing, 10, 4.4, -5.6, 3, .6, 1.4, pointe, rot=(0, 34, 6), pivot=(10, 4.6, -4))
        m.side(s, wing, 4.8, 2.8, .8, 4.4, .8, 1.6, plaque, rot=(0, -16, -18), pivot=(5, 3.4, 1.4))
    return m


# ================================================================ Colosse
def colosse():
    m = Rig("sentinel_colossus")
    m.scale = .93
    visiere = Mat(ARDOISE_SOMBRE, 3, 0, dessin(
        "front", ["aaa.....aaa", "aaaa...aaaa", "..aaa.aaa..", "...........", ".....a.....", ".....a....."],
        {"a": mix(AURORE, TEXTE, .2)}, "a"))
    coeur = Mat((26, 34, 56), 4, -10, orbit_star(AURORE, mix(AURORE, TEXTE, .4), TEXTE), res=2)
    m.bone("body", (0, 30, 0))
    m.bone("head", (0, 60, 2), "body")
    m.bone("right_arm", (-18, 57, 0), "body")
    m.bone("left_arm", (18, 57, 0), "body")
    m.bone("right_leg", (-7, 30, 0))
    m.bone("left_leg", (7, 30, 0))

    for s, leg in ((1, "left_leg"), (-1, "right_leg")):
        m.side(s, leg, 3.5, 15, -5, 9.5, 17, 10, PIERRE_SOMBRE)
        m.side(s, leg, 2.5, 3, -6.5, 12.5, 15, 13, PIERRE_GRAVEE)
        m.side(s, leg, 4, 14, 5.6, 9.5, 8, 3, PLAQUE)
        m.side(s, leg, 2, 6, -7, 13.5, 2.6, 14, BRONZE)
        m.side(s, leg, 1.5, 0, -8, 14.5, 4.4, 18, PIERRE_MOUSSE)

    m.b("body", -12, 28, -7, 24, 7, 14, PIERRE_GRAVEE)
    m.b("body", -13, 33.4, -7.8, 26, 3, 15.6, BRONZE)
    m.b("body", -9, 36, -6, 18, 7, 12, Mat((24, 30, 50), 4, 0, stripes((46, 190, 170), 3, .9)))
    m.b("body", -11, 36, -3, 22, 7, 6, FER_SOMBRE)
    m.b("body", -17, 42, -10, 34, 21, 20, PIERRE_GRAVEE)
    m.b("body", -11, 43.5, 9.8, 22, 17, 2, PLAQUE)
    m.b("body", -8, 44.6, 11.6, 16, 15, .8, coeur)
    m.both("body", 11.4, 44, 9.8, 4.6, 16, 1, PIERRE_RUNES)
    m.b("body", -19, 61, -11, 38, 4.4, 21, PLAQUE_LISSE)
    m.b("body", -13, 47, -12.8, 26, 14, 3, PIERRE_RUNES)
    # ruine sur son dos : tronçons de colonnes et végétation
    m.b("body", -15, 64, -10, 8, 15, 8, PIERRE_RUNES, rot=(-6, 12, 7))
    m.b("body", -16.5, 77, -11, 10, 3, 10, PIERRE_MOUSSE, rot=(-6, 12, 7), pivot=(-11, 72, -6))
    m.b("body", 7, 64, -11, 7, 10, 7, PIERRE_GRAVEE, rot=(-10, -8, -12))
    m.b("body", -5, 64.6, -9, 9, 4, 7, PIERRE_MOUSSE, rot=(0, 24, 0))
    m.b("body", 9.4, 74, -9.4, 2.6, 5, 2.6, SEVE, rot=(-10, 20, -20))
    m.b("body", -12, 80, -7, 2.6, 5, 2.6, SEVE, rot=(0, 45, 14))
    # grand tabard déchiré
    m.b("body", -7, 10, 8.4, 14, 25, .8, tabard(), rot=(-4, 0, 0), pivot=(0, 34, 8.8))
    m.b("body", -7.6, 31.6, 8, 15.2, 2.4, 1.8, BRONZE_LISSE)

    m.b("head", -7.5, 62, -2, 15, 13, 13, PIERRE)
    m.b("head", -6.5, 63.4, 11, 13, 9, .6, visiere)
    m.b("head", -9, 72.4, -3, 18, 4.4, 15.6, PLAQUE)
    m.both("head", 6.6, 61, 5, 3.2, 11, 7.6, PLAQUE_LISSE)
    m.b("head", -5, 60, 8, 10, 4, 4.4, BRONZE)
    m.b("head", -2, 76.6, -2, 4, 4, 11, BRONZE_LISSE)
    m.both("head", 8.4, 72, 0, 3, 11, 3.4, PIERRE_GRAVEE, rot=(0, 0, -30), pivot=(9, 73, 1.5))
    m.both("head", 12.6, 80.6, .6, 2, 5, 2.2, GIVRE_LUM, rot=(0, 0, -12), pivot=(13.6, 81, 1.7))

    for s, arm in ((1, "left_arm"), (-1, "right_arm")):
        m.side(s, arm, 17, 52, -9, 14, 14, 18, PLAQUE)
        m.side(s, arm, 18, 65.6, -7, 11, 3.4, 14, PIERRE_MOUSSE)
        m.side(s, arm, 30.6, 55, -5, 1.4, 8, 10, PIERRE_RUNES)
        m.side(s, arm, 20, 38, -4.5, 8.5, 15, 9, PIERRE_SOMBRE)
        m.side(s, arm, 18.4, 20, -6.5, 12, 20, 13, PIERRE_GRAVEE)
        m.side(s, arm, 17.8, 35, -7.2, 13.2, 3, 14.4, BRONZE)
        m.side(s, arm, 17.8, 22, -7.2, 13.2, 3, 14.4, BRONZE_LISSE)
    # poing droit : un bloc d'ancre ; bras gauche : la lame de balayage
    m.side(-1, "right_arm", 17, 6, -8, 15, 15, 16, PIERRE_RUNES)
    for x in (17.8, 22.6, 27.4):
        m.side(-1, "right_arm", x, 8, 7.6, 3.6, 10, 2.4, PLAQUE)
    m.side(-1, "right_arm", 31.6, 10, -4, 2.2, 7, 8, SEVE)
    m.side(1, "left_arm", 18, 9, -6, 12, 12, 12, PIERRE_GRAVEE)
    m.side(1, "left_arm", 30, 12, -2.4, 3.4, 34, 6.4, PLAQUE)
    m.side(1, "left_arm", 30.6, 2, -1.4, 2.2, 11, 4.4, PLAQUE_LISSE)
    m.side(1, "left_arm", 31, 4, 3.4, 1.4, 40, 2.2, GIVRE_LUM)
    m.side(1, "left_arm", 33.2, 24, -.6, .6, 16, 2.8, SEVE)
    return m
