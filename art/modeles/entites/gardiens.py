"""Les trois Gardiens de la Rupture et le trait stellaire. 16 px = 1 bloc, la créature regarde vers +z."""
import math

from commun import (AMBRE, AUBE, AURORE, BRAISE, BRAISE_PALE, BRONZE, BRONZE_LISSE, BRONZE_SOMBRE, FER, FER_LISSE,
                    FER_SOMBRE, GIVRE, GIVRE_LUM, NUIT, RUPTURE, SEVE, SEVE_PALE, TEXTE, VIDE, Mat, Rig, combine,
                    constellation, cracks, dessin, frame, gear_mark, mix, mossy, plates, ragged, speckles, streaks)


# ================================================================ Vélarbre, Gardien de la Sève
def seve():
    m = Rig("guardian_seve")
    m.scale = .82
    bois = (82, 68, 78)
    ecorce = Mat(bois, 8, -18, streaks((54, 42, 56), (112, 96, 104), .45))
    ecorce_v = Mat(bois, 8, -18, combine(streaks((54, 42, 56), (112, 96, 104), .45),
                                         cracks(mix(AURORE, (40, 110, 120), .25), .55, 1.0, (44, 92, 96),
                                                ("front", "left", "right", "back"))))
    ecorce_m = Mat(bois, 8, -18, combine(streaks((54, 42, 56), (112, 96, 104), .45),
                                         mossy((22, 94, 88), (36, 132, 116), .3)))
    sombre = Mat((54, 42, 56), 7, -14, streaks((36, 28, 40), (80, 66, 76), .4))
    mousse = Mat((24, 100, 92), 15, -14, speckles(mix(AURORE, TEXTE, .2), .03, .9))
    mousse_c = Mat((34, 138, 118), 15, -12, speckles(mix(AURORE, TEXTE, .55), .045, .9))
    fruit = Mat(mix(AUBE, AMBRE, .25), 10, -18, emissive=True)
    masque = Mat((206, 196, 190), 7, -26, streaks((170, 156, 156), (230, 224, 220), .3))
    liane = Mat((34, 150, 128), 12, -8, speckles(mix(AURORE, TEXTE, .3), .1, .8))
    coeur = Mat(mix(AURORE, TEXTE, .1), 16, 0, emissive=True)

    m.bone("leg_right", (-7, 19, 0))
    m.bone("leg_left", (7, 19, 0))
    m.bone("body", (0, 18, 0))
    m.bone("head", (0, 39, 3), "body")
    m.bone("arm_right", (-13, 39, 0), "body")
    m.bone("arm_left", (13, 39, 0), "body")
    m.bone("lianes", (0, 40, 0), "body")

    for s, leg in ((1, "leg_left"), (-1, "leg_right")):
        m.side(s, leg, 3, 9, -3.5, 7, 12, 7, ecorce_v, rot=(0, 0, 5), pivot=(6.5, 19, 0))
        m.side(s, leg, 3.5, 1.5, -4.5, 9, 10, 9, ecorce)
        m.side(s, leg, 3, 9.5, -5, 10, 4, 10, ecorce_m)
        # racines en guise d'orteils
        m.side(s, leg, 4, 0, 3.5, 3.5, 3.4, 7, sombre, rot=(0, 8, 0), pivot=(6, 2, 4))
        m.side(s, leg, 9, 0, 2.5, 3, 3, 6, sombre, rot=(0, 28, 0), pivot=(10, 2, 3))
        m.side(s, leg, 11.5, 0, -3, 6, 2.8, 3.4, sombre, rot=(0, 0, -8), pivot=(12, 2, -1))
        m.side(s, leg, 5, 0, -10, 3.4, 2.6, 6, sombre, rot=(0, -12, 0), pivot=(6, 2, -5))

    # bassin et tronc
    m.b("body", -8, 17, -4.5, 16, 6, 9, ecorce_m)
    m.b("body", -6, 22, -4, 12, 6, 8, ecorce_v)
    m.b("body", -11.5, 27, -7, 23, 15, 7, ecorce_v)
    m.both("body", 5.5, 27.5, 0, 6.5, 12, 6, ecorce)
    m.b("body", -9, 26, -.5, 18, 3.6, 6, sombre)
    m.b("body", -10.5, 38, -.5, 21, 4.5, 6.6, ecorce_m)
    # cage de racines et cœur de Sève
    m.b("body", -5.5, 29.4, 0, 11, 8.8, .6, Mat((10, 30, 36), 3, 0))
    m.b("body", -3.4, 30.4, .6, 6.8, 6.8, 4, coeur, rot=(0, 0, 45))
    m.b("body", -1.7, 32.1, 4.6, 3.4, 3.4, 1.2, SEVE_PALE, rot=(0, 0, 45))
    m.b("body", -8, 35.2, 5, 9, 1.8, 1.8, sombre, rot=(0, 0, -26), pivot=(-6, 36, 6))
    m.b("body", -1, 30.2, 5.4, 9, 1.8, 1.8, sombre, rot=(0, 0, 24), pivot=(6, 31, 6))
    m.b("body", -8, 28.6, 5.2, 7, 1.6, 1.6, sombre, rot=(0, 0, 18), pivot=(-6, 29, 6))
    # ceinture de mousse
    m.b("body", -9, 22.5, -5, 18, 2.5, 10, mousse)
    m.b("body", -3, 17, 4.4, 6, 6, 1.4, liane)

    # épaules : bosquets de mousse et cristaux
    for s in (1, -1):
        m.side(s, "body", 7, 40, -7.5, 11, 5, 13, mousse)
        m.side(s, "body", 9, 44.5, -6, 7, 3, 8, mousse_c)
        m.side(s, "body", 16.5, 37.5, -5, 3, 6, 8, mousse)
        m.side(s, "body", 12.5, 46, -4, 3, 9, 3, SEVE, rot=(-12, 0, -26), pivot=(14, 46, -2.5))
        m.side(s, "body", 10, 46, -6, 2.4, 6.5, 2.4, SEVE_PALE, rot=(-24, 0, -6), pivot=(11, 46, -5))
        m.side(s, "body", 15, 45, .5, 2, 5, 2, SEVE_PALE, rot=(20, 0, -36), pivot=(16, 45, 1.5))
    # dos : grands cristaux de Sève
    for x, y, h, rz, rx in ((-3, 33, 13, 12, -34), (4, 29, 11, -22, -42), (-7, 27, 8, 34, -50)):
        m.b("body", x, y, -10, 3.2, h, 3.2, SEVE, rot=(rx, 0, rz), pivot=(x + 1.6, y, -8.4))
    m.b("body", -8, 41, -9, 16, 4, 5, ecorce_m)

    # bras : le droit en massue, des griffes de racines
    for s, arm in ((1, "arm_left"), (-1, "arm_right")):
        gros = 1.0 if s < 0 else 0.0
        m.side(s, arm, 13, 26, -3.2, 6.4, 14, 6.4, ecorce_v, rot=(0, 0, 20), pivot=(15, 39, 0))
        m.side(s, arm, 18.0, 13, -4.4, 8.5 + gros, 15, 8.8 + gros, ecorce, rot=(0, 0, 3), pivot=(22, 27, 0))
        m.side(s, arm, 17.4, 21.5, -5, 10 + gros, 3, 10 + gros, mousse)
        m.side(s, arm, 17.5, 9, -5, 10 + gros, 6.5, 10 + gros, sombre)
        for k, (fx, fz) in enumerate(((18, 2), (21.6, 2.8), (25, 1.6))):
            m.side(s, arm, fx, 3.5, fz, 2.4, 6.5, 2.4, sombre, rot=(-14, 0, (k - 1) * -9), pivot=(fx + 1.2, 10, fz + 1))
            m.side(s, arm, fx + .5, 1.6, fz + 1.8, 1.4, 3, 1.4, masque, rot=(-30, 0, (k - 1) * -9),
                   pivot=(fx + 1.2, 4, fz + 2))
        m.side(s, arm, 25.5, 24, -1.4, 2.8, 6, 2.8, SEVE, rot=(0, 0, -34), pivot=(26, 24, 0))

    # tête : masque de bois blanc sous une ramure
    m.b("head", -6, 39.5, -2, 12, 10.5, 9, ecorce_m)
    m.b("head", -5.4, 37.6, 7, 10.8, 10.8, 1.6, masque)
    m.b("head", -5.6, 46.6, 6.6, 11.2, 2.6, 3.4, sombre, rot=(12, 0, 0))
    m.both("head", 1.2, 42.8, 8.5, 3.4, 2.2, .6, SEVE_PALE, rot=(0, 0, 14))
    m.b("head", -.8, 40.4, 8.5, 1.6, 3.4, .8, Mat((150, 136, 140), 5))
    m.b("head", -2.6, 38.2, 6.8, 5.2, 1.6, 2.2, sombre)
    m.both("head", 3.6, 37.4, 6.8, 1.4, 4.5, 1.4, masque, rot=(0, 0, 14), pivot=(4, 41, 7.5))
    for s in (1, -1):
        m.side(s, "head", 3.5, 47, -.5, 3, 12, 3, ecorce, rot=(0, 0, -34), pivot=(5, 48, 1))
        m.side(s, "head", 10, 55, -.2, 2.4, 9, 2.4, ecorce, rot=(0, 0, -4), pivot=(11, 56, 1))
        m.side(s, "head", 10, 56, -.2, 9, 2, 2, ecorce, rot=(0, 0, 24), pivot=(11, 57, 1))
        m.side(s, "head", 6, 54, .2, 1.8, 7, 1.8, sombre, rot=(0, 0, 22), pivot=(7, 55, 1))
        m.side(s, "head", 8, 63, -2.2, 6, 4, 6, mousse_c)
        m.side(s, "head", 17, 59, -1.8, 5, 4, 5.4, mousse)
        m.side(s, "head", 2.2, 60.5, -1, 3.6, 3, 3.6, mousse)
        m.side(s, "head", 10.4, 67, -.2, 2, 2.6, 2, SEVE_PALE)
        m.side(s, "head", 19, 63, 0, 1.8, 2.4, 1.8, SEVE)
        m.side(s, "head", 14.5, 52.5, .4, 1.2, 5, 1.2, liane)
        m.side(s, "head", 14.1, 50.8, 0, 2, 2, 2, SEVE_PALE)
    # fruits d'aube dans la ramure
    for x, y, z in ((-15.5, 55.5, 1), (12.5, 59, 2.4), (-8.5, 59.6, 3.2), (20.5, 55, 1)):
        m.b("head", x - 1.4, y - 2.8, z, 2.8, 2.8, 2.8, fruit)
        m.b("head", x - .3, y, z + 1, .6, 1.6, .6, sombre)
    # lianes pendantes
    for x, y, z, h in ((-17, 28, 3.5, 11), (-13.5, 31, 5.2, 8), (15, 30, 4, 9), (17.5, 26, -2, 12), (-9, 30, -9.5, 12),
                       (7, 33, -9, 9)):
        m.b("lianes", x, y, z, 1.4, h, 1.4, liane)
        m.b("lianes", x - .4, y - 2, z - .4, 2.2, 2.2, 2.2, SEVE_PALE)
    return m


# ================================================================ Forgeaxe, Gardien de l'Engrenage
def engrenage():
    m = Rig("guardian_engrenage")
    m.scale = .9
    cuivre = mix(AUBE, (110, 78, 52), .44)
    laiton = Mat(cuivre, 8, -28, plates(mix(cuivre, NUIT, .45), 7, mix(AMBRE, TEXTE, .4)))
    laiton_f = Mat(cuivre, 8, -28, combine(plates(mix(cuivre, NUIT, .45), 7, mix(AMBRE, TEXTE, .4)),
                                           frame(mix(AMBRE, cuivre, .45))))
    roue = Mat(mix(AUBE, (110, 90, 60), .5), 7, -24, gear_mark(mix(AMBRE, TEXTE, .3), (70, 44, 36), "back"))
    acier = Mat((168, 184, 214), 7, -30, speckles((206, 220, 246), .07))
    foyer = Mat((232, 92, 48), 22, 0, combine(speckles(AMBRE, .22, 1.0), speckles((255, 236, 190), .08, 1.0),
                                              speckles((150, 40, 40), .1, 1.0)), emissive=True)
    soute = Mat((16, 10, 14), 3, 0)

    m.bone("leg_right", (-7, 19, 0))
    m.bone("leg_left", (7, 19, 0))
    m.bone("body", (0, 19, 0))
    m.bone("gear", (0, 35, -10), "body")
    m.bone("head", (0, 44, 2), "body")
    m.bone("arm_right", (-15, 40, 0), "body")
    m.bone("arm_left", (15, 40, 0), "body")

    for s, leg in ((1, "leg_left"), (-1, "leg_right")):
        m.side(s, leg, 3.2, 10, -3.5, 7.5, 10, 7, FER)
        m.side(s, leg, 10.4, 9, -1.5, 2, 9, 3, GIVRE)
        m.side(s, leg, 10, 16, -2.2, 3, 3, 4.4, BRONZE_SOMBRE)
        m.side(s, leg, 2.6, 2.5, -5.5, 10.4, 10, 11, laiton_f)
        m.side(s, leg, 3.6, 9, 4.8, 8, 5.5, 2.4, laiton)
        m.side(s, leg, 6.4, 10.6, 7, 2.6, 2.6, .8, BRAISE)
        m.side(s, leg, 1.8, 0, -7, 12.4, 3.4, 15, FER)
        m.side(s, leg, 2.6, 0, 7.8, 3.2, 3, 2.6, acier)
        m.side(s, leg, 6.4, 0, 7.8, 3.2, 3, 2.6, acier)
        m.side(s, leg, 10.2, 0, 7.8, 3.2, 3, 2.6, acier)

    m.b("body", -9.5, 18, -6, 19, 5.5, 12, FER)
    m.b("body", -10.5, 22.6, -6.8, 21, 2.4, 13.6, BRONZE_LISSE)
    m.b("body", -2.6, 17, 6, 5.2, 6.8, 1.4, roue)
    m.b("body", -7.5, 25, -5.5, 15, 3.4, 11, Mat((36, 40, 58), 4, 0, plates((90, 100, 130), 2)))
    m.b("body", -12.5, 28, -8, 25, 15, 14, laiton_f)
    # foyer grillagé
    m.b("body", -8.4, 28.8, 6, 16.8, 13, 1.6, FER_LISSE)
    m.b("body", -6.4, 30.4, 7.6, 12.8, 10, .4, foyer)
    for x in (-4.2, -.7, 2.8):
        m.b("body", x, 30, 7.9, 1.4, 11, 1.2, FER_SOMBRE)
    m.b("body", -7.4, 39.6, 7.4, 14.8, 2.4, 2.2, BRONZE_LISSE)
    m.b("body", -7.4, 28.6, 7.4, 14.8, 2.4, 2.8, BRONZE_LISSE)
    for x in (-6.8, 5.4):
        for y in (29.2, 40.2):
            m.b("body", x, y, 9.4, 1.4, 1.4, 1, GIVRE)
    m.both("body", 9, 31, 6, 3, 8, .8, Mat((30, 34, 50), 4, 0, plates((255, 150, 80), 3)))
    # col et cheminées
    m.b("body", -13.5, 42.4, -8.5, 27, 3, 15.5, FER)
    for s in (1, -1):
        m.side(s, "body", 5.5, 44, -9.5, 5, 11, 5, FER)
        m.side(s, "body", 5, 49, -10, 6, 2, 6, BRONZE_LISSE)
        m.side(s, "body", 5, 55, -10, 6, 2.4, 6, BRONZE_SOMBRE)
        m.side(s, "body", 6.4, 57.4, -8.6, 3.2, .6, 3.2, BRAISE)
        m.side(s, "body", 6.8, 59, -8.4, 2.4, 2.4, 2.4, BRAISE_PALE, rot=(20, 30, 0))
    # grand engrenage du dos
    for ang in (0, 45):
        m.b("gear", -8.5, 26.5, -11.4 - ang / 90, 17, 17, 2.4, roue, rot=(0, 0, ang), pivot=(0, 35, -10))
    for k in range(8):
        m.b("gear", -2.4, 44.4, -11.2, 4.8, 4.4, 2, BRONZE_LISSE, rot=(0, 0, k * 45 + 22.5), pivot=(0, 35, -10))
    m.b("gear", -2.5, 32.5, -13.6, 5, 5, 2, SEVE, rot=(0, 0, 45))
    m.b("body", -3, 32, -10, 6, 6, 3, FER_SOMBRE)

    # heaume
    m.b("head", -5.5, 45, -3, 11, 8.5, 10.5, FER)
    m.b("head", -4.6, 49, 7.5, 9.2, 1.8, .6, Mat(AMBRE, 8, 0, emissive=True))
    m.b("head", -1, 46, 7.5, 2, 3, .6, Mat(AMBRE, 8, 0, emissive=True))
    m.b("head", -6.4, 51, -3.8, 12.8, 3.6, 12.6, laiton_f)
    m.b("head", -4, 54.4, -2.6, 8, 2.2, 9, BRONZE_LISSE)
    m.b("head", -1.2, 54, -5, 2.4, 6.5, 12, BRONZE_SOMBRE)
    m.both("head", 5.2, 45, 3, 1.8, 6, 5.5, laiton)
    m.b("head", -4, 43.8, 6, 8, 2.4, 2.6, BRONZE_SOMBRE)
    m.both("head", 6.4, 52, -1, 2, 3, 3, BRONZE_LISSE)
    m.both("head", 7.6, 54, -.6, 1.6, 7, 2, acier, rot=(0, 0, -26), pivot=(8.2, 54.5, .4))

    # épaules
    for s, arm in ((1, "arm_left"), (-1, "arm_right")):
        m.side(s, arm, 12.5, 38, -7.5, 12, 9, 15, laiton_f)
        m.side(s, arm, 13.5, 46.6, -6, 10, 2.8, 12, BRONZE_LISSE)
        m.side(s, arm, 23.6, 40, -4, 1.4, 5, 8, roue)
        m.side(s, arm, 18, 49, -1.6, 3.2, 4.4, 3.2, acier, rot=(0, 45, -14), pivot=(19.6, 49, 0))
        m.side(s, arm, 15.5, 28, -3.5, 6.5, 11, 7, FER)
        m.side(s, arm, 14.8, 26, -4.4, 8, 4, 8.8, BRONZE_SOMBRE)
        m.side(s, arm, 22.4, 26.8, -1.4, 1.2, 2.4, 2.8, acier)

    # bras droit : la hache de forge
    m.side(-1, "arm_right", 14.4, 16, -5, 9, 11, 10, laiton_f)
    m.side(-1, "arm_right", 14, 14, -5.6, 10, 3.4, 11.2, FER)
    ax = lambda x, y, z, w, h, d, mt: m.side(-1, "arm_right", x, y, z, w, h, d, mt)
    ax(16.8, 1, -.4, 3.4, 15, 3.4, FER_SOMBRE)
    ax(15, 9.4, -2.4, 7, 5.4, 7.2, FER)
    ax(15.6, 13.6, -1.8, 5.8, 1.6, 6, BRONZE_LISSE)
    ax(16.2, .4, -1, 4.6, 2, 4.6, BRONZE_LISSE)
    ax(20, 5, 0, 4, 9, 2.6, FER_LISSE)
    ax(23.4, 2.4, .1, 4, 14.4, 2.4, acier)
    ax(26.8, .6, .2, 3.6, 18.4, 2.2, acier)
    ax(30, -.4, .3, 1.8, 20.6, 2, BRAISE)
    ax(27, 18.8, .3, 3.4, 2.6, 2, acier)
    ax(24, 6.6, -.2, 2.6, 5.8, 3, BRAISE)
    ax(12.6, 7, .1, 4.4, 5, 2.4, acier)
    ax(10, 8.2, .2, 2.8, 2.6, 2.2, acier)
    # bras gauche : le marteau-pilon
    m.side(1, "arm_left", 14, 17, -5.5, 10.5, 10, 11, laiton_f)
    m.side(1, "arm_left", 15.4, 26, 3.8, 2, 11, 2, acier)
    m.side(1, "arm_left", 20.6, 26, 3.8, 2, 11, 2, acier)
    m.side(1, "arm_left", 13, 13, -7, 12.5, 5, 14, BRONZE_SOMBRE)
    m.side(1, "arm_left", 13.5, 5, -6.5, 11.5, 8.4, 13, FER)
    m.side(1, "arm_left", 14.5, 7, 6.4, 9.5, 5, 1.4, laiton)
    for x in (14.2, 18, 21.8):
        m.side(1, "arm_left", x, 2.4, -3, 2.8, 3, 8, acier)
    m.side(1, "arm_left", 24.8, 7, -3, 1.2, 4, 6, BRAISE)
    return m


# ================================================================ Astréon, Gardien des Étoiles
def etoiles():
    m = Rig("guardian_etoiles")
    m.scale = .8
    indigo = (52, 54, 122)
    nuit = Mat(indigo, 8, -20, constellation(mix(TEXTE, AURORE, .15), (96, 110, 200), .022))
    nuit_s = Mat((32, 34, 84), 6, -14, constellation(TEXTE, (66, 76, 150), .016))
    porcelaine = Mat((214, 228, 248), 5, -34, speckles((178, 200, 234), .05))
    givre = Mat((150, 190, 238), 6, -30, speckles((220, 236, 255), .08))
    etoffe = Mat((44, 42, 106), 6, -12, combine(constellation(TEXTE, (74, 84, 168), .02), ragged(.5)))
    or_aube = Mat(AUBE, 8, -22)
    aurore = Mat(mix(AURORE, TEXTE, .15), 10, 0, emissive=True)
    glace_l = Mat(mix(TEXTE, AURORE, .22), 6, 0, emissive=True)
    violet = Mat((122, 108, 214), 8, -22, speckles((190, 180, 250), .06, .8))

    m.bone("body", (0, 20, 0))
    m.bone("head", (0, 38, 0), "body")
    m.bone("halo", (0, 44, -7), "body")
    m.bone("arm_right", (-11, 36, 0), "body")
    m.bone("arm_left", (11, 36, 0), "body")
    m.bone("shards", (0, 24, 0))

    # buste et emblème
    m.b("body", -8, 28, -4.5, 16, 9, 9, nuit)
    m.b("body", -9.5, 35, -5.5, 19, 3.4, 11, porcelaine)
    m.b("body", -3, 36.6, 4.6, 6, 2, 1.6, or_aube)
    m.both("body", 3.4, 28.5, 4.2, 4.2, 6, 1, porcelaine, rot=(0, 0, 18), pivot=(5.5, 31, 5))
    m.b("body", -1.1, 25.5, 5, 2.2, 13, 1, glace_l)
    m.b("body", -5.5, 30.9, 5.1, 11, 2.2, 1, glace_l)
    m.b("body", -2.5, 29.5, 5.6, 5, 5, 1.2, aurore, rot=(0, 0, 45))
    m.b("body", -1.1, 30.9, 6.7, 2.2, 2.2, .6, BRAISE, rot=(0, 0, 45))
    m.b("body", -4.5, 24, -3, 9, 4.4, 6, nuit_s)
    m.b("body", -6, 21.6, -4, 12, 3, 8, or_aube)
    m.b("body", -1.6, 20.4, 3.8, 3.2, 3.2, 1, aurore, rot=(0, 0, 45))
    # traîne : plus de jambes, une comète
    m.b("body", -4.5, 14, -3, 9, 8, 6, nuit)
    m.b("body", -3, 8.5, -2.4, 6, 6.5, 4.8, nuit_s, rot=(-8, 0, 0))
    m.b("body", -1.8, 4, -2.8, 3.6, 5.4, 3.6, violet, rot=(-16, 0, 0))
    m.b("body", -1.2, .6, -3.8, 2.4, 3.8, 2.4, aurore, rot=(-24, 45, 0))
    # pans d'étoffe
    m.b("body", -5.6, 7, 3.4, 11.2, 15, .6, etoffe, rot=(-9, 0, 0), pivot=(0, 22, 3.6))
    m.b("body", -7, 5, -5, 14, 17, .6, etoffe, rot=(14, 0, 0), pivot=(0, 22, -4.6))
    for s in (1, -1):
        m.side(s, "body", 6, 9, -3.5, .6, 13, 7, etoffe, rot=(0, 0, 14), pivot=(6, 22, 0))
        m.side(s, "body", 2.2, 10, 4, 2, 12, .8, porcelaine, rot=(-9, 0, 6), pivot=(3, 22, 4))
        m.side(s, "body", 2.2, 8.4, 5.6, 2, 2, 1, aurore, rot=(-9, 0, 45), pivot=(3.2, 9.4, 6))

    # tête : masque de porcelaine et croissant
    m.b("head", -4.5, 39, -4.5, 9, 9.5, 8.5, nuit_s)
    masque = Mat((220, 232, 250), 4, -28, dessin(
        "front", ["...e...", "..eee..", "...e...", "aa...aa", ".aa.aa.", ".......", "...s...", "...s...", "......."],
        {"e": mix(TEXTE, AUBE, .55), "a": (30, 220, 200), "s": (170, 190, 226)}, "ea"))
    m.b("head", -3.8, 39, 4, 7.6, 9.2, 1.2, masque)
    m.b("head", -2.4, 37.6, 3.4, 4.8, 1.6, 1.4, porcelaine)
    for s in (1, -1):
        m.side(s, "head", 3.8, 43, -2, 2.4, 9, 3, givre, rot=(0, 0, -24), pivot=(5, 44, 0))
        m.side(s, "head", 7, 50, -1.6, 2, 7, 2.2, porcelaine, rot=(0, 0, 4), pivot=(8, 51, 0))
        m.side(s, "head", 5.8, 55.6, -1.2, 1.4, 4.6, 1.4, aurore, rot=(0, 0, 30), pivot=(7, 56, 0))
        m.side(s, "head", 4.2, 40, -1, 1.2, 4, 2, aurore)
    m.b("head", -1, 48.5, 2, 2, 3.6, 1.6, aurore, rot=(0, 0, 45))

    # grand halo : l'orbite et ses quatre branches
    cy, r = 44, 14.5
    for k in range(16):
        a = k * 22.5 + 11.25
        m.b("halo", -2.7, cy + r - .9, -8, 5.4, 1.8, 1.2, aurore if k % 2 else violet, rot=(0, 0, a), pivot=(0, cy, -7.4))
    for k in range(4):
        m.b("halo", -1.4, cy + r + .6, -8.2, 2.8, 7.5, 1.6, porcelaine, rot=(0, 0, k * 90), pivot=(0, cy, -7.4))
        m.b("halo", -.8, cy + r + 8, -8, 1.6, 4.5, 1.2, glace_l, rot=(0, 0, k * 90), pivot=(0, cy, -7.4))
        m.b("halo", -1.2, cy + r + .8, -8, 2.4, 2.4, 1.2, BRAISE_PALE, rot=(0, 0, k * 90 + 45), pivot=(0, cy, -7.4))

    # bras déliés, mains en lames de cristal
    for s, arm in ((1, "arm_left"), (-1, "arm_right")):
        m.side(s, arm, 9, 33.5, -4, 7.5, 6, 8, porcelaine, rot=(0, 0, 14), pivot=(11, 36, 0))
        m.side(s, arm, 13.5, 37, -1.8, 3.6, 8, 3.6, givre, rot=(0, 0, -34), pivot=(15, 38, 0))
        m.side(s, arm, 11, 25, -2.4, 4.6, 10, 4.8, nuit, rot=(0, 0, 13), pivot=(13, 35, 0))
        m.side(s, arm, 12.8, 17, -3, 5.4, 9, 6, nuit_s, rot=(-10, 0, 4), pivot=(15, 25, 0))
        m.side(s, arm, 12.4, 22.5, -3.5, 6.4, 2.2, 7, or_aube)
        m.side(s, arm, 13.6, 15, -1.8, 4.2, 2.6, 4.6, porcelaine)
        for k, (dx, ln) in enumerate(((13, 7), (15.3, 9), (17.6, 6.4))):
            m.side(s, arm, dx, 13.4 - ln, .2, 1.5, ln, 1.5, aurore if k == 1 else glace_l,
                   rot=(-8, 0, (k - 1) * -12), pivot=(dx + .7, 14, 1))

    # éclats en orbite
    for k in range(6):
        a = math.radians(k * 60 + 30)
        x, z = math.sin(a) * 20, math.cos(a) * 14
        y = 17 + (k % 3) * 7
        m.b("shards", x - 1.4, y, z - 1.4, 2.8, 6.2, 2.8, givre if k % 2 else violet, rot=(14, 45, 18 if k % 2 else -18))
        m.b("shards", x - .8, y - 3.2, z - .8, 1.6, 1.8, 1.6, aurore, rot=(45, 45, 0))
    return m


# ================================================================ trait stellaire
def trait():
    m = Rig("star_bolt")
    m.scale = .75
    coeur = Mat(mix(TEXTE, AURORE, .22), 10, 0, emissive=True)
    pointe = Mat(mix(AURORE, TEXTE, .3), 10, 0, emissive=True)
    bout = Mat(AURORE, 10, 0, emissive=True)
    chaud = Mat(mix(AUBE, AMBRE, .3), 10, 0, emissive=True)
    m.bone("etoile", (0, 4, 0))
    m.b("etoile", -1.6, 2.4, -1.6, 3.2, 3.2, 3.2, coeur, rot=(45, 0, 45))
    for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
        for start, length, thick, mat in ((1.4, 2.8, 1.6, pointe), (4.2, 2.6, .8, bout)):
            c = (dx * (start + length / 2), 4 + dy * (start + length / 2), dz * (start + length / 2))
            sz = [length if d else thick for d in (dx, dy, dz)]
            m.b("etoile", c[0] - sz[0] / 2, c[1] - sz[1] / 2, c[2] - sz[2] / 2, *sz, mat)
    for sx in (-1, 1):
        for sy in (-1, 1):
            m.b("etoile", sx * 2.6 - .6, 4 + sy * 2.6 - .6, -.6, 1.2, 1.2, 1.2, chaud, rot=(0, 0, 45))
    return m
