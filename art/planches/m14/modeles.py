"""Les onze créatures de M14, en boîtes (16 px = 1 bloc). Designs neufs, couleurs d'IDENTITE.md."""
import math

from boites import (AMBRE, AUBE, AURORE, NUIT, RUPTURE, TEXTE, Mat, Model, combine, cracks, gear_mark, mix, plates,
                    ragged, speckles, stripes, wing)

# ---------------------------------------------------------------- matières communes
ECORCE = Mat((86, 74, 84), 8)
CUIR = Mat((52, 46, 66), 7)
OS = Mat(mix(TEXTE, (190, 170, 150), .45), 7)
CORNE = Mat((46, 42, 56), 5)
PIERRE = Mat((66, 72, 92), 11, pattern=speckles((96, 104, 128), .08))
PIERRE_FEND = Mat((60, 64, 84), 11, pattern=cracks(RUPTURE, 1.0, halo=(120, 38, 70)))
BRONZE = Mat(mix(AUBE, (110, 80, 40), .55), 9, -26, plates((112, 62, 40), 6, mix(AUBE, TEXTE, .5)))
BRONZE_LISSE = Mat(mix(AUBE, (120, 90, 40), .45), 7, -22)
BRONZE_SOMBRE = Mat((104, 66, 50), 8, -18)
FER = Mat((68, 74, 90), 7, -20)
FER_SOMBRE = Mat((36, 40, 54), 5)
VIDE = Mat((8, 9, 16), 2, 0)
SEVE = Mat(AURORE, 10, 0, emissive=True)
SEVE_PALE = Mat(mix(AURORE, TEXTE, .55), 6, 0, emissive=True)
FELURE = Mat(RUPTURE, 12, 0, emissive=True)
FELURE_PALE = Mat(mix(RUPTURE, TEXTE, .5), 6, 0, emissive=True)
OEIL_MACHINE = Mat(AMBRE, 6, 0, emissive=True)
OEIL_SEVE = Mat(mix(AURORE, TEXTE, .35), 4, 0, emissive=True)


# ================================================================ passives
def brouteur():
    m = Model("sap_grazer")
    m.scale = 0.82
    peau = Mat((84, 70, 86), 8, pattern=cracks(mix(AURORE, (40, 80, 90), .35), .5, emis=.6, faces=("left", "right", "top")))
    mousse = Mat((30, 142, 124), 20, -14, speckles(mix(AURORE, TEXTE, .2), .09, .9))
    mousse2 = Mat((40, 176, 150), 18, -14, speckles(mix(AURORE, TEXTE, .5), .07, .9))
    # corps et pattes
    m.box(-7, 6, -10, 14, 10, 18, peau)
    for z in (-9, 3):
        m.pair(2.5, 1.5, z, 4.5, 6, 4.5, peau)
        m.pair(2, 0, z - .3, 5.5, 2, 5.5, CORNE)
    # toison (retirée à la tonte)
    for x, y, z, w, h, d, mt in ((-8.5, 11, -11, 17, 7, 19, mousse), (-6, 17.5, -8, 12, 3, 13, mousse2),
                                 (-9.5, 9, -7, 3, 6, 8, mousse2), (6.5, 10, -5, 3, 6, 9, mousse),
                                 (-4, 20, -5, 6, 2, 6, mousse), (2, 19, -1, 5, 2.5, 5, mousse2),
                                 (-7, 15, -12.5, 14, 4, 3, mousse2), (-3, 18, 3, 7, 2, 4, mousse)):
        m.box(x, y, z, w, h, d, mt, tag="toison")
    for x, y, z in ((-5, 20, -7), (3, 21, -2)):
        m.box(x, y, z, 1, 2, 1, ECORCE, tag="toison")
        m.box(x - .5, y + 2, z - .5, 2, 2, 2, SEVE_PALE, tag="toison")
    # queue
    m.box(-1.5, 11, -13.5, 3, 3, 4, peau, rot=(30, 0, 0))
    # tête baissée, museau
    m.box(-5, 7, 8, 10, 9, 8, peau)
    m.box(-3.5, 6, 15, 7, 5, 4, Mat((122, 100, 112), 6))
    m.pair(1, 8.5, 18.6, 1.4, 1.4, .6, VIDE)
    m.pair(2.2, 11.5, 15.8, 2.2, 2.2, .5, OEIL_SEVE)
    m.pair(2.8, 11.5, 16.2, 1, 1.4, .4, VIDE)
    m.box(-5.5, 15, 8, 11, 2.5, 6, mousse, tag="toison")
    # oreilles feuilles et ramures
    m.pair(5, 12, 9, 6, 1.5, 3, Mat((46, 170, 140), 10), rot=(0, 0, -22), pivot=(5, 13, 10))
    m.pair(2.5, 16, 10, 1.6, 7, 1.6, ECORCE, rot=(0, 0, -20), pivot=(3, 16, 11))
    m.pair(4, 20, 10, 5, 1.4, 1.4, ECORCE, rot=(0, 0, 18), pivot=(4, 20, 11))
    m.pair(8, 21, 9.6, 2.2, 2.2, 2.2, SEVE)
    m.pair(4, 22.2, 9.8, 2, 2, 2, SEVE)
    return m


def scarabee():
    m = Model("brass_beetle")
    m.scale = 0.68
    elytre = Mat(mix(AUBE, (120, 90, 40), .4), 9, -34, speckles(mix(AUBE, TEXTE, .45), .03))
    grave = Mat(mix(AUBE, (120, 90, 40), .3), 7, -30,
                gear_mark(mix(AMBRE, TEXTE, .35), (90, 50, 30)), res=3)
    # abdomen : dôme en deux élytres séparés par une rainure
    m.box(-6, 3, -9, 12, 3, 14, FER_SOMBRE)
    m.pair(.4, 5, -9.5, 7, 3.5, 14, elytre)
    m.pair(.4, 8.5, -8, 5.8, 2, 11.5, elytre)
    m.box(.6, 10.4, -7.5, 5.8, 1, 8, grave)
    m.box(-5.7, 10.4, -7, 5, 1, 9, elytre)
    m.box(-.4, 5, -9, .8, 5, 13.5, SEVE)
    m.pair(1.5, 5.5, -10.4, 4, 2, 1, BRONZE_SOMBRE)
    # thorax et tête
    m.box(-5, 4, 4.5, 10, 5.5, 4, BRONZE)
    m.box(-3.5, 3.5, 8, 7, 4.5, 3.5, FER)
    m.pair(1.6, 5.4, 11.2, 2, 2, .8, OEIL_MACHINE)
    # mandibules
    m.pair(1.6, 3.6, 10.5, 1.4, 1.4, 3, BRONZE_LISSE, rot=(0, 14, 0), pivot=(2.3, 4.3, 10.5))
    m.pair(1.4, 3.6, 12.6, 2, 1.4, 1.2, BRONZE_LISSE)
    # antennes
    m.pair(2, 7.5, 10, .8, 5, .8, CORNE, rot=(30, 0, -28), pivot=(2.4, 7.8, 10.4))
    m.pair(4.2, 11.6, 11.8, 1.8, 1.8, 1.8, BRONZE_LISSE)
    # six pattes coudées
    for z, ry in ((5, 25), (-.5, 0), (-6, -25)):
        m.pair(5.5, 3.6, z, 4.6, 1.5, 1.6, FER, rot=(0, -ry, 18), pivot=(5.5, 4.3, z + .8))
        dz = math.sin(math.radians(ry)) * 4.4
        dx = math.cos(math.radians(ry)) * 4.2
        m.pair(5.5 + dx - .4, 0, z + dz, 1.5, 5.6, 1.5, FER, rot=(0, 0, 12), pivot=(5.5 + dx + .3, 5.4, z + dz + .7))
        m.pair(5.5 + dx + .1, 0, z + dz - .1, 2.4, 1, 1.8, CORNE)
    return m


def phalene():
    m = Model("star_moth")
    m.scale = 0.58
    duvet = Mat(mix(TEXTE, (150, 160, 200), .35), 16, -10)
    ventre = Mat((52, 58, 110), 7, -12, stripes(AURORE, 3, .7))
    # corps
    m.box(-2.5, 9, -2, 5, 5, 5, duvet)
    m.box(-3, 12, -1.5, 6, 2.5, 3.5, duvet)
    m.box(-1.8, 3.5, -2.5, 3.6, 6, 3.6, ventre, rot=(18, 0, 0), pivot=(0, 9.5, -.5))
    m.box(-1, 1.5, -3, 2, 2.5, 2, SEVE, rot=(18, 0, 0), pivot=(0, 9.5, -.5))
    m.box(-2, 12.5, 2, 4, 3.8, 3, duvet)
    m.pair(.9, 13, 4.6, 1.8, 1.8, 1, VIDE)
    m.pair(1.8, 14.2, 5.4, .7, .7, .4, OEIL_SEVE)
    # antennes plumeuses
    m.pair(1, 16, 3.5, .7, 7, .7, OS, rot=(0, 0, -32), pivot=(1.3, 16, 3.8))
    for k in (1.5, 3.2, 4.9):
        m.pair(1, 16 + k, 3.4, 2.8, .6, .6, OS, rot=(0, 0, -32), pivot=(1.3, 16, 3.8))

    # ailes
    def haut(u, v):
        top = .42 - .42 * min(1, u * 1.35)
        bottom = .70 + .30 * math.sin(min(1, u) * math.pi * .75)
        tip = 1 - max(0, v - .18) ** 2 * .65
        return u <= tip and top <= v <= bottom - .04 * abs(math.sin(u * 14))

    def bas(u, v):
        top = .0 + .25 * u * u
        bottom = .45 + .50 * math.sin(min(1, u * 1.05) * math.pi * .72)
        return u <= .98 - max(0, .3 - v) and top <= v <= bottom - .05 * abs(math.sin(u * 12))

    for flip, x0, sgn in ((False, 2, 1), (True, -17, -1)):
        a = Mat((60, 60, 140), 0, 0, wing(haut, (44, 40, 112), (92, 80, 190), mix(AURORE, TEXTE, .15), flip=flip,
                                          spot=(.66, .36, 2.8, AUBE), star=TEXTE))
        m.box(x0, 10, -.2, 15, 15, .4, a, rot=(0, 24 * sgn, 7 * sgn), pivot=(2 * sgn, 12, 0))
    for flip, x0, sgn in ((False, 2, 1), (True, -13, -1)):
        b = Mat((60, 60, 140), 0, 0, wing(bas, (46, 56, 128), (46, 190, 190), mix(AURORE, TEXTE, .15), flip=flip,
                                          spot=(.60, .55, 1.9, AUBE), star=TEXTE))
        m.box(x0, 1.5, -1, 11, 10, .4, b, rot=(0, 24 * sgn, -4 * sgn), pivot=(2 * sgn, 10, -.8))
    return m


# ================================================================ hostiles
def spectre():
    m = Model("rupture_wraith")
    m.scale = 0.8
    voile = Mat((52, 46, 82), 7, -12, ragged(.5))
    voile2 = Mat((34, 30, 58), 6, -10, ragged(.7))
    capuche = Mat((62, 54, 96), 7, -16)
    # lambeaux
    for x, y, z, w, h, d, mt in ((-6, 5, -3, 4, 13, 1.5, voile), (-2, 2, -3.5, 4, 16, 1.5, voile2),
                                 (2, 6, -3, 4, 12, 1.5, voile), (-6.5, 8, -1.5, 1.5, 10, 4, voile2),
                                 (5, 7, -1.5, 1.5, 11, 4, voile2), (-5, 9, 2, 3, 9, 1.2, voile),
                                 (2, 7, 2, 3, 11, 1.2, voile), (-1.5, 4, -1, 3, 14, 1.5, voile2)):
        m.box(x, y, z, w, h, d, mt)
    # torse ouvert : côtes et cœur fêlé
    m.box(-6, 17, -3, 12, 10, 4, capuche)
    m.pair(3, 17, 1, 3, 10, 2, capuche)
    m.box(-3, 18, .8, 6, 8, .6, VIDE)
    m.box(-1.8, 20, 1.4, 3.6, 3.6, 2, FELURE, rot=(0, 0, 45))
    m.box(-.35, 19, 3.5, .7, 5.5, .3, VIDE, rot=(0, 0, 14))
    for y in (18.4, 24.2):
        m.pair(1.4, y, 2.6, 3.4, 1, 1, OS, rot=(0, 0, 14), pivot=(3, y, 3))
    # épaules, bras, griffes
    m.pair(5.5, 24, -3, 5, 4, 6, capuche, rot=(0, 0, -14), pivot=(6, 26, 0))
    m.pair(8, 16, -1.5, 3, 9, 3, voile, rot=(0, 0, 18), pivot=(9, 25, 0))
    m.pair(10.2, 8.5, -.8, 2.6, 9, 2.6, capuche, rot=(-20, 0, 10), pivot=(11, 17, 0))
    m.pair(10.6, 8, -.4, 1.8, 2, 1.8, OS, rot=(-20, 0, 10), pivot=(11, 17, 0))
    for k, dx in enumerate((-1.2, .4, 2)):
        m.pair(11.6 + dx, 6 - k % 2, 2, .8, 3, .8, FELURE_PALE, rot=(-26, 0, 8 + dx * 5), pivot=(12 + dx, 9, 2.4))
    # tête encapuchonnée
    m.box(-4.5, 27, -4, 9, 9, 7, capuche)
    m.pair(3, 27, 3, 1.8, 9, 2, capuche)
    m.box(-4.5, 34.5, 3, 9, 2.5, 2.5, capuche)
    m.box(-3, 27.5, 2.8, 6, 7, .6, VIDE)
    m.pair(.8, 31, 3.4, 1.8, 1.2, .4, FELURE, rot=(0, 0, 18), pivot=(1.7, 31.6, 3.5))
    m.box(-2, 36, -3, 4, 3, 4, capuche, rot=(-18, 0, 0))
    # éclats en orbite
    for x, y, z, s, r in ((-17, 28, -2, 2.4, 30), (15, 33, -3, 1.8, -25), (14, 19, 4, 1.4, 50), (-15, 13, 2, 1.8, -40),
                          (-9, 39, 0, 1.4, 20)):
        m.box(x, y, z, s, s * 2.2, s, Mat((70, 60, 120), 8, -14, cracks(RUPTURE, 3)), rot=(r * .4, r, r))
    return m


def rodeur():
    m = Model("crystal_prowler")
    m.scale = 0.76
    robe = Mat((58, 54, 92), 9, -16, speckles((84, 78, 128), .07))
    ventre = Mat((88, 80, 116), 8)
    cristal = Mat(mix(AURORE, (40, 120, 150), .25), 22, -34, speckles(mix(AURORE, TEXTE, .7), .06, 1),
                  alpha=240)
    # corps : poitrail haut, croupe basse
    m.box(-6, 10, -2, 12, 11, 10, robe)
    m.box(-5, 9, -13, 10, 9, 12, robe)
    m.box(-4, 8.5, -10, 8, 2, 16, ventre)
    # pattes avant et arrière
    m.pair(5, 8, 2, 4, 9, 5, robe, rot=(10, 0, 0))
    m.pair(5.3, 0, 3, 3.4, 9, 3.4, robe, rot=(-8, 0, 0))
    m.pair(4.7, 0, 3.5, 4.6, 2, 5.5, CORNE)
    m.pair(4, 7, -13, 4, 9, 6, robe, rot=(-24, 0, 0))
    m.pair(4.3, 0, -14, 3.2, 8, 3, robe, rot=(14, 0, 0))
    m.pair(3.8, 0, -13.5, 4.2, 1.8, 5, CORNE)
    for x in (4.8, 6.8, 8.4):
        m.pair(x, 0, 9, .9, 1.2, 1.8, OS)
    # cou et tête basse
    m.box(-4, 12, 6, 8, 8, 6, robe)
    m.box(-4.5, 12, 11, 9, 7, 7, robe)
    m.box(-3, 12.5, 17.5, 6, 3.5, 4.5, robe)
    m.box(-3, 8.5, 12, 6, 2.5, 9, ventre, rot=(14, 0, 0), pivot=(0, 11, 12))
    m.box(-2.5, 10, 17, 5, 2.5, 4.5, VIDE)
    m.pair(1.4, 10.5, 21, 1, 2.2, 1, OS)
    m.pair(.1, 9.5, 20.6, .8, 1.3, .8, OS)
    m.pair(2, 16, 17.7, 2.2, 1.3, .5, OEIL_SEVE, rot=(0, 0, 18), pivot=(3, 16.6, 18))
    m.pair(3, 18.5, 11, 2.2, 5, 2, robe, rot=(-30, 0, -22), pivot=(4, 18.5, 12))
    # hérissement d'éclats de Sève cristallisée
    for x, y, z, s, h, rx, rz in ((-1.5, 19.5, 3, 3, 12, -28, 0), (3.6, 18, -1, 2.4, 10, -30, 40), (-6, 18, -1, 2.4, 10, -28, -42),
                                  (-1.2, 16.5, -5, 2.4, 11, -40, 4), (1.8, 16, -9, 2, 8, -46, 20), (-3.8, 16, -9, 2, 7, -48, -20),
                                  (-1, 18, 8, 2, 7, -22, 0)):
        m.box(x, y, z, s, h, s, cristal, rot=(rx, 0, rz), pivot=(x + s / 2, y, z + s / 2))
    m.pair(5.5, 18, 2, 1.8, 7, 1.8, cristal, rot=(-25, 0, 42), pivot=(6, 18, 3))
    # queue et pointe cristalline
    m.box(-1.6, 14, -20, 3.2, 3.2, 9, robe, rot=(22, 0, 0), pivot=(0, 15.5, -11))
    m.box(-1.2, 17, -26, 2.4, 2.4, 7, robe, rot=(6, 0, 0))
    m.box(-2, 16.2, -30, 4, 4, 5, cristal, rot=(10, 0, 45))
    return m


def mite():
    m = Model("cog_mite")
    m.scale = 0.66
    rouille = Mat((150, 78, 52), 24, -28, speckles((92, 108, 112), .10))
    # corps
    m.box(-3.5, 2, -4, 7, 4, 7, rouille)
    m.box(-2.5, 6, -3.5, 5, 1, 5, rouille)
    m.box(-2.5, 2.2, 3, 5, 3.4, 2.4, FER)
    m.pair(.5, 3.4, 5.2, 1.5, 1.5, .5, OEIL_MACHINE)
    m.pair(.8, 1.4, 4.8, .8, 1, 2.2, BRONZE_LISSE, rot=(0, -16, 0))
    # roue dentée dressée sur le dos
    roue = Mat(mix(AUBE, (130, 100, 60), .45), 12, -22)
    tilt, piv = (26, 0, 0), (0, 8, -1)
    for ang in (0, 45):
        m.box(-2.2, 7.4 + ang / 450, -3.2, 4.4, 1.4, 4.4, roue, rot=(0, ang, 0), pivot=(0, 8, -1))
        c = m.cubes[-1]
        m.cubes[-1] = (c[0], c[1], c[2], c[3] + [(piv, tilt)], None)
    for ang in range(0, 360, 45):
        m.box(-.7, 7.5, .9, 1.4, 1.2, 1.7, roue, rot=(0, ang, 0), pivot=(0, 8, -1))
        c = m.cubes[-1]
        m.cubes[-1] = (c[0], c[1], c[2], c[3] + [(piv, tilt)], None)
    m.box(-.8, 8.4, -1.8, 1.6, 1.1, 1.6, FER_SOMBRE, rot=tilt, pivot=piv)
    # pattes
    for z, ry in ((1.8, 28), (-1, 0), (-3.8, -28)):
        m.pair(3.2, 3, z, 3.2, .8, .9, FER, rot=(0, -ry, 22), pivot=(3.2, 3.4, z + .4))
        x = 3.2 + math.cos(math.radians(ry)) * 2.9
        zz = z + math.sin(math.radians(ry)) * 3
        m.pair(x - .2, 0, zz, .9, 4.4, .9, FER, rot=(0, 0, 10), pivot=(x + .2, 4.2, zz + .4))
    return m


# ================================================================ monture et compagnon
def planeur():
    m = Model("sky_glider")
    plume = Mat((96, 104, 160), 9, -16, speckles((130, 142, 198), .08))
    ventre = Mat(mix(TEXTE, (150, 150, 190), .35), 8, -14)
    os_ = Mat(mix(TEXTE, (200, 180, 160), .3), 6, -14)
    # corps
    m.box(-8, 10, -14, 16, 10, 24, plume)
    m.box(-6, 8.5, -12, 12, 2.5, 22, ventre)
    m.box(-6, 20, -10, 12, 2, 16, plume)
    # cou, tête, crête
    m.box(-4.5, 14, 8, 9, 9, 9, plume, rot=(-30, 0, 0))
    m.box(-4, 19, 14, 8, 9, 7, plume, rot=(-14, 0, 0))
    m.box(-5, 23, 18, 10, 9, 10, plume)
    m.box(-3, 23, 27, 6, 5, 7, os_)
    m.box(-2, 21.5, 32, 4, 3, 3, os_)
    m.pair(5.05, 26.5, 22, .6, 3, 3.4, OEIL_SEVE)
    m.pair(2.2, 27, 28, .8, 2.4, .6, OEIL_SEVE)
    m.pair(1.5, 31, 17, 1.6, 12, 2, os_, rot=(-52, 0, -14), pivot=(2.2, 31, 18))
    m.pair(3.2, 30, 19, .8, 7, 6, Mat(AURORE, 8, 0, alpha=170, emissive=True), rot=(-52, 0, -26), pivot=(3.5, 31, 20))
    # ailes : os d'attaque, doigts, membranes translucides
    def forme(u, v):
        bord = .98 - .50 * u - .16 * abs(math.sin(u * math.pi * 3.5))
        return v <= max(.16, bord) and u <= .99

    for flip, sgn in ((False, 1), (True, -1)):
        memb = Mat((70, 120, 190), 0, 0, wing(forme, (104, 92, 200), (50, 218, 196), mix(AURORE, TEXTE, .3), flip=flip,
                                              alpha=205, star=TEXTE))
        piv = (8 * sgn, 18, 0)
        # membrane à plat : boîte verticale basculée vers l'arrière
        x0 = 7 if sgn > 0 else -47
        m.box(x0, -8, -.2, 40, 26, .4, memb, rot=(90, 0, 0), pivot=(0, 18, 0), tag=None)
        m.cubes[-1] = (m.cubes[-1][0], m.cubes[-1][1], memb,
                       [((0, 18, 0), (90, 0, 0)), (piv, (0, 8 * sgn, 15 * sgn))], None)
        bx = 7 if sgn > 0 else -47
        m.box(bx, 17, -1.2, 40, 2.4, 2.6, os_, rot=(0, 8 * sgn, 15 * sgn), pivot=piv)
        for k, (px, ln, a) in enumerate(((20, 18, 6), (32, 14, 14), (45, 9, 24))):
            m.box(px * sgn - .5, 17.4, -ln, 1, 1, ln, os_, rot=(0, a * sgn * .6, 0), pivot=(px * sgn, 18, 0))
            c, tr = m.cubes[-1], [((px * sgn, 18, 0), (0, -a * sgn * .5, 0)), (piv, (0, 8 * sgn, 15 * sgn))]
            m.cubes[-1] = (c[0], c[1], c[2], tr, None)
        # griffe du poignet
        m.box(46 * sgn - 1.2, 15, -1, 2.4, 2, 5, CORNE, rot=(0, 8 * sgn, 15 * sgn), pivot=piv)
    # pattes
    m.pair(3.5, 3, -5, 4.5, 8, 5.5, plume, rot=(-8, 0, 0))
    m.pair(4, 0, -4, 3.4, 5, 3.4, os_)
    m.pair(3.2, 0, -3, 5, 1.8, 7, CORNE)
    # queue et empennage
    m.box(-4, 13, -25, 8, 6, 12, plume, rot=(6, 0, 0))
    m.box(-2.2, 14.5, -39, 4.4, 3.6, 15, plume)
    m.box(-1, 15.5, -50, 2, 2, 12, os_)
    for flip, x0 in ((False, 0), (True, -12)):
        queue = Mat((70, 120, 190), 0, 0, wing(lambda u, v: v <= .95 - .8 * u * u and v >= .05 * u,
                                               (104, 92, 200), (50, 218, 196), mix(AURORE, TEXTE, .3), flip=flip,
                                               alpha=215))
        m.box(x0, 6.5, -.2, 12, 14, .4, queue, rot=(90, 0, 0), pivot=(0, 16.5, 0))
        c = m.cubes[-1]
        m.cubes[-1] = (c[0], c[1], c[2], [((0, 16.5, 0), (90, 0, 0)), ((0, 16.5, 0), (0, 0, 0))], None)
        m.cubes[-1] = ((c[0][0], c[0][1], c[0][2] - 40), (c[1][0], c[1][1], c[1][2] - 40), c[2],
                       [((0, 16.5, -40), (90, 0, 0))], None)
    # harnais (visible seulement sellé)
    sangle = Mat(mix(AUBE, AMBRE, .35), 8, -26, plates((150, 80, 40), 4))
    selle = Mat((128, 62, 48), 7, -22)
    for z in (-7, 4):
        m.box(-8.6, 9.8, z, 17.2, 12.6, 2.2, sangle, tag="harnais")
    m.box(-6, 22, -8, 12, 2, 15, selle, tag="harnais")
    m.box(-6, 23.5, -9, 12, 3.5, 3, selle, tag="harnais")
    m.box(-3, 23.5, 5, 6, 2.5, 2.5, selle, tag="harnais")
    m.box(-1, 25.5, 5.4, 2, 2, 1.8, OEIL_MACHINE, tag="harnais")
    m.pair(8.4, 12, -4, 1.4, 8, 7, selle, tag="harnais")
    m.pair(9.6, 13, -2, 1, 3, 3, sangle, tag="harnais")
    m.box(-5.4, 19.5, 17.6, 10.8, 1.8, 1.8, sangle, tag="harnais")
    m.pair(5, 19.5, 6, .9, 1, 13, sangle, tag="harnais")
    return m


def glaneur():
    m = Model("gleaner")
    m.scale = 0.64
    # coque : boule en trois tranches
    m.box(-4, 4, -4, 8, 7, 8, BRONZE)
    m.box(-3, 11, -3, 6, 1.2, 6, BRONZE_LISSE)
    m.box(-3, 2.8, -3, 6, 1.2, 6, BRONZE_SOMBRE)
    # œil unique
    m.box(-3, 4.8, 3.8, 6, 5.6, .8, FER_SOMBRE)
    m.box(-2, 5.6, 4.4, 4, 4, .7, Mat(mix(AMBRE, AUBE, .3), 6, 0, emissive=True))
    m.box(-.9, 6.7, 4.9, 1.8, 1.8, .4, FER_SOMBRE)
    m.box(.1, 7.7, 5.2, .7, .7, .3, Mat(TEXTE, 2, 0, emissive=True))
    m.pair(4, 5, -3, 1.2, 5, 6, BRONZE_LISSE)
    m.box(-3, 10, 3.8, 6, 1, 1.6, BRONZE_SOMBRE)
    # mât et hélice
    m.box(-.6, 12, -.6, 1.2, 2.8, 1.2, FER)
    pale = Mat(mix(TEXTE, AURORE, .3), 5, -12)
    for a in (22, 112):
        m.box(-7.5, 14.4, -1, 15, .5, 2, pale, rot=(0, a, 0))
    m.box(-1, 14.2, -1, 2, 1.6, 2, SEVE)
    # petites hélices latérales
    m.pair(4, 7, -1, 2.4, 1.4, 2, FER)
    m.pair(5.8, 8.2, -.4, .8, 1.4, .8, FER)
    m.pair(4.2, 9.5, -.7, 4, .4, 1.4, pale, rot=(0, 30, 0))
    # pinces pendantes et besace
    m.pair(1.8, .8, 1, .9, 3, .9, FER, rot=(0, 0, 14), pivot=(2.2, 3.5, 1.4))
    m.pair(1.3, 0, 1, 2, .9, .9, BRONZE_LISSE)
    m.box(-2.5, 2.2, -5.2, 5, 4, 2, Mat((112, 70, 62), 8, -20, stripes((82, 48, 46), 4)))
    m.box(-1, 4.6, -5.6, 2, 1, .5, SEVE)
    return m


# ================================================================ mini-boss
def roncier():
    m = Model("rupture_bramble")
    m.scale = 0.84
    liane = Mat((78, 52, 66), 9, -18, speckles((110, 72, 80), .10))
    epine = Mat(mix(OS.color, AUBE, .15), 6)
    # jambes de pierre et racines
    m.pair(4, 0, -4, 8, 12, 9, PIERRE_FEND)
    m.pair(3, 0, -5, 10, 3, 12, PIERRE)
    m.pair(11, 0, 3, 7, 2, 3, liane, rot=(0, -30, 0))
    m.pair(10, 0, -7, 7, 2, 2.4, liane, rot=(0, 35, 0))
    # buste de blocs fendus autour d'un cœur
    m.box(-9, 11, -6, 18, 7, 12, PIERRE_FEND)
    m.pair(3.5, 18, -7, 11, 13, 13, PIERRE_FEND, rot=(0, 0, -7), pivot=(4, 18, 0))
    m.box(-4, 18, -5, 8, 12, 9, VIDE)
    m.box(-2.8, 21, 2.6, 5.6, 5.6, 3, FELURE, rot=(0, 0, 45))
    for y, a in ((19.5, 24), (27.5, -20)):
        m.box(-7, y, 5, 14, 1.8, 1.8, liane, rot=(0, 0, a))
        for x in (-5, -1, 3):
            m.box(x, y + 1.4, 5.4, 1, 2.4, 1, epine, rot=(20, 0, a * 1.6))
    # tête enfoncée
    m.box(-5, 30, -1, 10, 8, 9, PIERRE)
    m.box(-5.5, 36, -1, 11, 2.5, 9.5, liane)
    m.pair(1, 32.8, 7.8, 3, 1.6, .6, FELURE, rot=(0, 0, 16), pivot=(2.5, 33.5, 8))
    m.box(-3, 30.4, 7.8, 6, 1, .5, VIDE)
    # couronne et dos d'épines
    for x, z, a, ln in ((-5, 0, -38, 9), (-2, -1, -12, 7), (1.5, 0, 16, 10), (4, 1, 40, 8), (-3, 5, -24, 5)):
        m.box(x, 37, z, 2, ln, 2, liane, rot=(0, 0, -a), pivot=(x + 1, 37, z + 1))
        m.box(x + .5, 36.5 + ln, z + .5, 1, 3.5, 1, epine, rot=(0, 0, -a), pivot=(x + 1, 37, z + 1))
    for x, y, rx, rz in ((-9, 28, -45, -28), (6, 29, -50, 24), (-3, 31, -60, 0), (1, 22, -70, 12), (-7, 20, -75, -18)):
        m.box(x, y, -8, 2.6, 11, 2.6, liane, rot=(rx, 0, -rz), pivot=(x + 1.3, y, -7))
        m.box(x + .8, y + 11, -7.2, 1, 3, 1, epine, rot=(rx, 0, -rz), pivot=(x + 1.3, y, -7))
    # bras : lianes torsadées, poings de pierre
    m.pair(12, 26, -5, 9, 9, 10, PIERRE, rot=(0, 0, -12), pivot=(13, 30, 0))
    m.pair(15, 15, -2, 4, 13, 4, liane, rot=(0, 0, 14), pivot=(17, 28, 0))
    m.pair(17.5, 13, 0, 2.6, 12, 2.6, liane, rot=(-14, 0, 20), pivot=(19, 25, 1))
    m.pair(16, 3, -3, 10, 11, 11, PIERRE_FEND, rot=(0, 0, 4))
    for x, y, z, rz in ((26, 11, 0, -60), (26, 6, 4, -90), (20, 0, 2, 180), (21, 6, 8, 0), (19, 33, 0, -20), (16, 35, -3, 5)):
        m.pair(x, y, z, 1.4, 3.8, 1.4, epine, rot=(25 if z > 5 else 0, 0, rz), pivot=(x + .7, y + 1, z + .7))
    # bourgeons de Sève corrompue
    for x, y, z in ((-16, 35.5, 0), (13, 36, -3), (7, 38, 2), (-9, 17, 5.5)):
        m.box(x, y, z, 2.6, 2.6, 2.6, SEVE, rot=(20, 30, 20))
    return m


def automate():
    m = Model("rogue_automaton")
    m.scale = 0.8
    veine = Mat((104, 68, 56), 8, -20, combine(plates((70, 44, 42), 6, (190, 130, 90)), cracks(RUPTURE, .9)))
    laiton = Mat(mix(AUBE, (110, 84, 48), .55), 9, -28, plates((116, 68, 40), 7, mix(AUBE, TEXTE, .5)))
    # jambes
    m.pair(3, 13, -3, 6, 8, 6, FER)
    m.pair(2.5, 10, -4, 7, 4, 8, laiton)
    m.pair(3.5, 3, -3, 5, 8, 5, FER_SOMBRE)
    m.pair(2.2, 0, -4, 8, 4.5, 11, laiton)
    # bassin et taille à pistons
    m.box(-7, 20, -4.5, 14, 5, 9, veine)
    m.box(-3.5, 24, -3, 7, 5, 6, FER_SOMBRE)
    m.pair(4.2, 23.5, -1, 1.6, 7, 1.6, OS)
    # torse, plaque arrachée à droite de l'image : rouages à nu
    m.box(-11, 28, -6, 22, 5, 12, laiton)
    m.box(-11, 33, -6, 22, 12, 8, veine)
    m.box(-11, 33, 2, 11, 12, 4, laiton)
    m.box(9, 33, 2, 2, 12, 4, laiton)
    m.box(0, 43, 2, 9, 2, 4, laiton)
    m.box(.3, 33, 2, 8.4, 10, .5, VIDE)
    for cx, cy, r, mt in ((3.4, 36, 2.6, BRONZE_LISSE), (6.6, 40.4, 1.8, FER)):
        for a in (0, 45):
            m.box(cx - r, cy - r, 2.6, 2 * r, 2 * r, 1.2 + a / 100, mt, rot=(0, 0, a))
        m.box(cx - .7, cy - .7, 3.4, 1.4, 1.4, 1.4, FELURE)
    m.box(6.5, 31, 5.5, 5, 8, .8, laiton, rot=(0, 0, -34))
    m.box(-7.5, 36.5, 5.6, 4.5, 4.5, 1, FELURE, rot=(0, 0, 45))
    # cheminées
    for x, h in ((-9, 12), (-5, 8)):
        m.box(x, 42, -9, 3, h, 3, FER_SOMBRE, rot=(-12, 0, 0))
        m.box(x - .4, 42 + h, -9.4 - h * .2, 3.8, 1.4, 3.8, laiton, rot=(-12, 0, 0))
    # tête basse à fente
    m.box(-5, 45, -3, 10, 8, 9, FER)
    m.box(-5.6, 51, -3.4, 11.2, 3, 10, laiton)
    m.box(-4, 47.5, 5.8, 8, 2, .6, VIDE)
    m.box(.6, 47.4, 6.1, 3, 2.2, .6, FELURE)
    m.box(-3, 45, 5.5, 6, 1.5, 1, FER_SOMBRE)
    m.box(3.5, 53.5, 0, 1.2, 6, 1.2, FER, rot=(0, 0, -28))
    # épaule et marteau-piston (à gauche de l'image)
    m.box(-21, 36, -6, 11, 11, 12, laiton, rot=(0, 0, 10))
    m.box(-20, 27, -3, 6, 11, 6, FER)
    m.box(-22, 14, -5, 10, 14, 10, veine)
    m.box(-19.5, 9, -2.5, 5, 6, 5, OS)
    m.box(-23.5, 1, -6.5, 13, 9, 13, FER)
    m.box(-24, 3.5, -7, 14, 2.5, 14, laiton)
    m.box(-18.2, 3.8, 7, 2.4, 2, .6, FELURE)
    # bras droit nu : tringles et pince
    m.box(11, 37, -4, 7, 7, 8, veine, rot=(0, 0, -8))
    m.box(13.5, 27, -2, 3, 11, 3, FER)
    m.box(16.5, 28, 0, 1.2, 10, 1.2, OS)
    m.box(13, 16, -3, 6, 12, 6, laiton)
    m.box(12.5, 12, -3, 7, 4, 6, FER_SOMBRE)
    for dx, rz in ((12, -16), (18, 16)):
        m.box(dx, 4, -1.5, 2, 9, 3, OS, rot=(0, 0, rz), pivot=(dx + 1, 12.5, 0))
    m.box(15, 5, 1, 2, 7, 2, OS, rot=(-18, 0, 0))
    # plaque dorsale pendante
    m.box(2, 24, -8.5, 8, 11, 1.2, veine, rot=(12, 0, -16))
    return m


def heraut():
    m = Model("rupture_herald")
    m.scale = 0.78
    sombre = Mat((54, 44, 92), 10, -30, speckles((104, 88, 164), .08))
    noir = Mat((30, 24, 54), 7, -18)
    lame = Mat((92, 66, 140), 14, -40, cracks(RUPTURE, .7), alpha=238)
    masque = Mat(mix(TEXTE, (170, 160, 200), .35), 5, -14, cracks((60, 40, 80), .5, emis=0))
    # fuseau inférieur : pointe de cristal
    m.box(-4, 17, -3, 8, 8, 6, sombre)
    m.box(-3, 11, -2.2, 6, 7, 4.4, noir, rot=(0, 45, 0))
    m.box(-2, 6, -1.5, 4, 6, 3, sombre, rot=(0, 45, 0))
    m.box(-.9, 2, -.8, 1.8, 5, 1.6, lame)
    m.pair(3.5, 8, -1, 3, 15, 1.6, lame, rot=(0, 0, 14), pivot=(4, 23, 0))
    # taille, torse en V
    m.box(-3, 24, -2.5, 6, 5, 5, noir)
    m.box(-6, 28, -4, 12, 7, 8, sombre)
    m.box(-9, 33, -4.5, 18, 7, 9, sombre)
    m.box(-2.4, 32, 3.6, 4.8, 4.8, 1.6, FELURE, rot=(0, 0, 45))
    m.box(-.4, 26, 4.4, .8, 8, .4, FELURE)
    m.pair(2.5, 36, 4.4, 5, .8, .4, FELURE, rot=(0, 0, 24))
    # épaulières et bras longs
    m.pair(8, 36, -3.5, 7, 4.5, 7, lame, rot=(0, 0, 20), pivot=(8, 38, 0))
    m.pair(13, 40, -1.5, 2.4, 8, 2.4, lame, rot=(0, 0, -34), pivot=(14, 40, 0))
    m.pair(10, 26, -1.5, 3, 11, 3, noir, rot=(0, 0, 16), pivot=(11, 36, 0))
    m.pair(12.4, 16, -2, 3.6, 12, 4, sombre, rot=(-14, 0, 8), pivot=(14, 27, 0))
    for dx, a in ((0, -8), (2, 8)):
        m.pair(12.6 + dx, 9.5, 1, 1, 8, 1, FELURE_PALE, rot=(-14, 0, 8 + a), pivot=(13.5 + dx, 17, 1.5))
    # tête-masque et cornes
    m.box(-3.5, 40, -3, 7, 9, 6, noir)
    m.box(-3, 41, 3, 6, 8, 1, masque)
    m.box(-2, 39.5, 3, 4, 2, 1, masque)
    m.box(-.7, 42, 4, 1.4, 6, .4, FELURE)
    m.pair(2.6, 47, -1, 1.8, 8, 1.8, sombre, rot=(0, 0, -26), pivot=(3, 47, 0))
    # auréole fêlée (un secteur manque)
    for k in range(14):
        a = math.radians(k * 360 / 14 + 8)
        if k in (1,):
            continue
        cx, cy = 10.5 * math.cos(a), 47 + 10.5 * math.sin(a)
        mt = FELURE_PALE if k % 5 == 3 else Mat(mix(AUBE, AMBRE, .3), 10, 0, emissive=True)
        m.box(cx - 2.4, cy - .8, -5, 4.8, 1.6, 1.2, mt, rot=(0, 0, math.degrees(a) + 90))
    m.box(11.5, 54.5, -4, 3.6, 1.5, 1.2, Mat(mix(AUBE, AMBRE, .3), 10, 0, emissive=True), rot=(20, 20, -18))
    # ailes d'éclats en éventail : lames effilées découpées par alpha
    def lame_forme(u, v):
        return abs(v - .5) <= .5 * min(1, .45 + u * 2.2) * (1 - max(0, u - .45) / .55 * .92)

    def pointes(left):
        def f(img, glow, face, w, h, rng):
            if face not in ("front", "back"):
                return
            mirror = left != (face == "back")
            tip = int(w * .24)
            cols = slice(0, tip) if mirror else slice(w - tip, w)
            img[:, cols, :3] = RUPTURE
            glow[:, cols] = .8
        return f

    for k, (ang, ln, w) in enumerate(((60, 24, 7), (31, 31, 8), (3, 33, 8), (-25, 24, 7))):
        for s in (1, -1):
            bx, by = 7.5 * s, 36
            plume = Mat((90, 66, 140), 0, 0, combine(wing(lame_forme, (50, 40, 92), (112, 78, 160), (150, 112, 200), flip=s < 0, alpha=240),
                                                pointes(s < 0)))
            m.box(bx if s > 0 else bx - ln, by - w / 2, -6.5 - k * .3, ln, w, .3, plume,
                  rot=(0, 14 * s, ang * s), pivot=(bx, by, -6))
    # éclats détachés
    for x, y, s, r in ((-8, 8, 1.8, 30), (9, 5, 2.2, -35), (6, 15, 1.2, 15)):
        m.box(x, y, 1, s, s * 2, s, lame, rot=(r, r, r))
    return m


def joueur():
    """Silhouette neutre de 1,8 bloc, pour l'échelle."""
    m = Model("joueur")
    g = Mat((126, 138, 170), 0, 0)
    m.pair(.2, 0, -2, 3.6, 11, 4, g)
    m.box(-4, 11, -2, 8, 10.4, 4, g)
    m.pair(4.4, 11.5, -2, 3.4, 9.9, 4, g)
    m.box(-3.7, 21.8, -3.7, 7.4, 7, 7.4, g)
    return m
