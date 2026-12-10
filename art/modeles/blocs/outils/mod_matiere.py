"""Sève et Fusionite (blocs, bourgeons, porte, socle), blocs de Fusion, cœurs d'arène."""
import math

from base import Bloc
from commun import *  # noqa: F401,F403

SEVE = (44, 200, 164)
SEVE_C = (168, 255, 226)
FUSIO = (136, 104, 232)
FUSIO_C = (190, 214, 255)

C_SEVE = cristal(SEVE, "c_seve")
C_SEVE_G = cristal(SEVE, "c_seve_lum", glow=True)
C_SEVE_P = cristal((120, 240, 204), "c_seve_pale", glow=True, facets=4)
C_SEVE_B = cristal(mix(SEVE, NUIT, .24), "c_seve_bourgeon", glow=True)
C_FUSIO = cristal(FUSIO, "c_fusio", glow=True)
C_FUSIO_P = cristal(FUSIO_C, "c_fusio_pale", glow=True, facets=4)


# ------------------------------------------------------------------ Sève

def _taille(name, col, glow=False, table=0):
    """Face taillée comme une gemme : quatre pans (clair en haut, sombre en bas), table centrale, arête claire."""
    tons = {"haut": mix(col, TEXTE, .42), "gauche": mix(col, TEXTE, .14), "droite": mix(col, NUIT, .24),
            "bas": mix(col, NUIT, .46)}

    def f(img, face, w, h, ox, oy, rng):
        for y in range(h):
            for x in range(w):
                X, Y = ox + x - 7.5, oy + y - 7.5
                if abs(Y) >= abs(X):
                    c = tons["haut" if Y < 0 else "bas"]
                else:
                    c = tons["gauche" if X < 0 else "droite"]
                if abs(abs(X) - abs(Y)) < .5:
                    c = mix(c, TEXTE, .3)
                img[y, x, :3] = c
        grain(img, rng, 3)
        bevel(img, 38, 40)
    return custom(name, f, glow=glow)


def _table(img, face, w, h, ox, oy, rng):
    for y in range(h):
        for x in range(w):
            t = (x + y) / max(1, w + h - 2)
            img[y, x, :3] = mix((150, 250, 220), (30, 160, 140), t)
    grain(img, rng, 3)
    bevel(img, 40, 30)
    for i in range(1, min(w, h) // 2 + 1):
        dot(img, i, min(w, h) // 2 + 1 - i, TEXTE)


def sap_crystal_block():
    b = Bloc("sap_crystal_block")
    b.box(.5, .5, .5, 15.5, 15.5, 15.5, _taille("seve_taillee", SEVE))
    aretes(b, 1, metal((120, 224, 196), "seve_arete", hi=50, lo=60, n=4))
    table = custom("seve_table", _table, glow=True)
    for f in FACES6:
        face_box(b, f, 4.5, 4.5, 11.5, 11.5, 0, .5, table)
    return b


def budding_sap_crystal():
    b = Bloc("budding_sap_crystal")
    ecorce = pierre((18, 58, 62), "ecorce_seve", specks=(40, 118, 108), n=9, hi=30, lo=34)
    b.box(1, 1, 1, 15, 15, 15, ecorce)
    aretes(b, 2, metal((26, 82, 80), "seve_racine", hi=34, lo=34, n=7))
    for f in FACES6:
        # œil bourgeonnant : fissure en étoile et quatre germes
        face_box(b, f, 6, 6, 10, 10, .4, 1, C_SEVE_P)
        for u1, v1, u2, v2 in ((7.25, 3, 8.75, 6), (7.25, 10, 8.75, 13), (3, 7.25, 6, 8.75), (10, 7.25, 13, 8.75)):
            face_box(b, f, u1, v1, u2, v2, .8, 1, L_AURORE)
        for u, v in ((3.5, 3.5), (11, 4), (4, 11), (11, 11)):
            face_box(b, f, u, v, u + 1.5, v + 1.5, .2, 1, C_SEVE)
    return b


def _lame(b, x, z, w, h, axis=None, angle=0, mat=C_SEVE_B, tip=C_SEVE_P):
    """Un prisme de cristal planté dans le sol, pointe en deux ressauts, incliné autour de son pied."""
    rot = (axis, angle, (x, 0, z)) if axis else None
    r = w / 2
    b.box(x - r, 0, z - r, x + r, h * .72, z + r, mat, rot=rot)
    s = r * .66
    b.box(x - s, h * .72, z - s, x + s, h * .9, z + s, tip, rot=rot)
    t = r * .33
    b.box(x - t, h * .9, z - t, x + t, h, z + t, tip, rot=rot)


def _bourgeon(name, lames, geode):
    b = Bloc(name)
    b.box(8 - geode, 0, 8 - geode, 8 + geode, 1, 8 + geode,
          pierre((20, 66, 68), "pied_seve", specks=SEVE, n=8))
    for args in lames:
        _lame(b, *args)
    return b


def small_sap_bud():
    return _bourgeon("small_sap_bud", [(8, 8, 2.6, 6), (5.8, 9.2, 1.8, 3.8, "z", 22.5), (10.2, 6.8, 1.8, 3.4, "z", -22.5),
                                       (8.8, 10.4, 1.4, 2.8, "x", 22.5)], 3.5)


def medium_sap_bud():
    return _bourgeon("medium_sap_bud", [(8, 8, 3.2, 9), (5.4, 9, 2.4, 6.5, "z", 22.5), (10.8, 7, 2.4, 5.8, "z", -22.5),
                                        (8.6, 11, 2, 4.8, "x", 22.5), (7, 5, 1.8, 4, "x", -22.5)], 4.5)


def large_sap_bud():
    return _bourgeon("large_sap_bud", [(8, 8, 4, 12.5), (4.8, 8.6, 2.8, 8.8, "z", 22.5), (11.4, 7.4, 3, 8, "z", -22.5),
                                       (8.8, 11.6, 2.4, 7, "x", 22.5), (6.8, 4.4, 2.4, 6, "x", -22.5),
                                       (11.5, 11.5, 1.8, 4)], 5.5)


def sap_crystal_cluster():
    return _bourgeon("sap_crystal_cluster",
                     [(8, 8, 4.6, 16), (4.4, 8.4, 3.4, 12, "z", 22.5), (11.8, 7.6, 3.6, 11, "z", -22.5),
                      (9, 12, 3, 10, "x", 22.5), (6.8, 4, 2.8, 8.4, "x", -22.5), (11.8, 11.8, 2.4, 6.5),
                      (4, 4.2, 2, 4.8), (3.8, 12, 1.8, 4, "x", 22.5)], 6.5)


# ------------------------------------------------------------------ Fusionite

def _roche_fusio():
    return pierre((44, 44, 68), "roche_fusio", specks=(78, 76, 112), n=9, hi=14, lo=18)


AXE = {"north": "z", "south": "z", "west": "x", "east": "x", "up": "y", "down": "y"}


def _eclat(b, f, u, v, r, mat, depth=.5, out=True):
    """Éclat en losange posé sur la face (boîte tournée à 45° autour de la normale)."""
    el = face_box(b, f, u - r, v - r, u + r, v + r, -depth if out else .25, .02 if out else depth, mat)
    c = tuple((el.p1[i] + el.p2[i]) / 2 for i in range(3))
    el.rot = (AXE[f], 45, c)
    return el


def fusionite_ore():
    b = Bloc("fusionite_ore")
    b.box(0, 0, 0, 16, 16, 16, _roche_fusio())
    halo = metal((70, 52, 128), "gangue", hi=12, lo=14, n=12)
    for f in FACES6:
        for u, v, r in ((4.5, 4.5, 1.9), (11.5, 7, 1.5), (6, 11.5, 1.4), (12, 12.5, 1.0)):
            _eclat(b, f, u, v, r + .8, halo, .12)
            _eclat(b, f, u, v, r, C_FUSIO, .4)
            _eclat(b, f, u - .3, v - .3, r * .45, C_FUSIO_P, .65)
    return b


def raw_fusionite_block():
    b = Bloc("raw_fusionite_block")
    b.box(1.5, 1.5, 1.5, 14.5, 14.5, 14.5, pierre((46, 34, 86), "brute_fond", specks=(100, 78, 170), n=10))
    gros = [pierre(c, f"brute_{i}", specks=FUSIO_C, n=7, hi=52, lo=48) for i, c in
            enumerate(((104, 80, 188), (134, 102, 214), (74, 58, 140)))]
    for i, f in enumerate(FACES6):
        face_box(b, f, 0, 0, 7, 8, 0, 1.5, gros[i % 3])
        face_box(b, f, 7, 0, 16, 6, .5, 1.5, gros[(i + 2) % 3])
        face_box(b, f, 7, 6, 16, 16, 0, 1.5, gros[(i + 1) % 3])
        face_box(b, f, 0, 8, 7, 16, .7, 1.5, gros[(i + 2) % 3])
        _eclat(b, f, 7, 8, 2.1, C_FUSIO, .35)
        _eclat(b, f, 6.7, 7.7, 1, C_FUSIO_P, .6)
        _eclat(b, f, 12, 3, 1, C_FUSIO_P, .1)
        _eclat(b, f, 3.5, 12, 1, C_FUSIO, .1)
    return b


def fusionite_block():
    b = Bloc("fusionite_block")
    cadre = metal((110, 96, 206), "fusio_cadre", hi=62, lo=52, n=4)
    plat = panneau((150, 176, 238), "fusio_plat")
    b.box(1, 1, 1, 15, 15, 15, metal((62, 54, 130), "fusio_gorge", hi=10, lo=10))
    aretes(b, 2, cadre, coin=metal((190, 214, 255), "fusio_coin", hi=40, lo=60), c=3)
    for f in FACES6:
        face_box(b, f, 3, 3, 13, 13, .5, 1, plat)
        face_box(b, f, 7, 4.5, 9, 11.5, .1, .5, C_FUSIO_P)
        face_box(b, f, 4.5, 7, 11.5, 9, .15, .5, C_FUSIO_P)
        face_box(b, f, 6.5, 6.5, 9.5, 9.5, 0, .5, L_VIOLET)
    return b


# ------------------------------------------------------------------ porte et socle à Sève

PIERRE_PORTE = pierre((58, 66, 94), "pierre_porte", specks=(96, 112, 150), n=7, hi=34, lo=40)
PIERRE_PORTE_S = pierre((38, 44, 70), "pierre_porte_s", n=6, hi=26, lo=30)


def sap_door():
    b = Bloc("sap_door")
    maconnerie = pierre((58, 66, 94), "maconnerie_porte", specks=(96, 112, 150), joints=True, n=7, hi=20, lo=26)
    b.box(0, 0, 6, 16, 16, 10, PIERRE_PORTE_S)
    for z1, z2, sens in ((5, 6, -1), (10, 11, 1)):
        b.box(0, 0, z1, 16, 16, z2, maconnerie)

        def saillie(x1, y1, x2, y2, mat, h=.3, rot=None):
            za, zb = (z1 - h, z1) if sens < 0 else (z2, z2 + h)
            b.box(x1, y1, za, x2, y2, zb, mat, rot=rot)

        # la liane entre et sort en x = 7..9 : continue sur toute la hauteur de la porte
        for x1, y1, x2, y2 in ((7, 0, 9, 3), (8, 2, 10, 7), (7, 6, 9, 9), (6, 8, 8, 13), (7, 12, 9, 16)):
            saillie(x1, y1, x2, y2, L_AURORE, .4 if y1 % 4 else .3)
        for x, y, a, lg in ((10.5, 6.5, 45, 4), (5, 12, -45, 4.5), (11, 12.5, 22.5, 3), (4.5, 4, 22.5, 3.5)):
            saillie(x - lg / 2, y - .4, x + lg / 2, y + .4, C_SEVE_G, .2, rot=("z", a, (x, y, 8)))
        for x, y in ((12.2, 7.8), (3, 13.6), (2.8, 3.2)):
            saillie(x, y, x + 1.4, y + 1.4, C_SEVE_P, .5, rot=("z", 45, (x + .7, y + .7, 8)))
        saillie(6.25, 6.25, 9.75, 9.75, C_SEVE_P, .7, rot=("z", 45, (8, 8, 8)))
    return b


def sap_door_open():
    b = Bloc("sap_door_open")
    for x, y, z, r in ((2, 13, 7, 1.2), (12, 11, 8.5, 1), (5, 7.5, 8, .8), (10, 4, 7, 1.2), (3, 2, 8.5, .8),
                       (13.5, 1, 7.5, .7), (7.5, 14.5, 8, .7), (8.5, 9.5, 7.5, .6)):
        b.box(x - r / 2, y - r, z - r / 2, x + r / 2, y + r, z + r / 2, C_SEVE_P, rot=("z", 45, (x, y, z)))
    return b


def _socle(charge):
    b = Bloc("sap_socket_charged" if charge else "sap_socket")
    veine = L_AURORE if charge else metal((30, 74, 78), "veine_eteinte", hi=10, lo=16)
    face = pierre((84, 96, 132), "pierre_socle", specks=(130, 148, 188), n=6, hi=34, lo=40)
    cote = pierre((66, 76, 108), "pierre_socle_c", joints=True, n=6, hi=24, lo=30)
    b.box(1, 1, 3, 15, 15, 15, PIERRE_PORTE_S)
    # côtés, arrière, dessus : bandeaux de pierre et rigoles de sève
    for f in ("south", "west", "east", "up", "down"):
        u1 = 0
        face_box(b, f, 0, 0, 7, 16, 0, 1, cote)
        face_box(b, f, 9, 0, 16, 16, 0, 1, cote)
        face_box(b, f, 7, 0, 9, 16, .5, 1, veine)
    b.box(0, 12, 0, 16, 16, 3, face)
    b.box(0, 0, 0, 16, 4, 3, face)
    for x1, x2 in ((0, 4), (12, 16)):
        b.box(x1, 4, 0, x2, 12, 3, face)
    b.box(4, 4, 2.5, 12, 12, 3, NOIR)
    # collerette de laiton et griffes qui tiennent le cristal
    for p in ((4, 11, 12, 12), (4, 4, 12, 5), (4, 5, 5, 11), (11, 5, 12, 11)):
        b.box(p[0], p[1], .5, p[2], p[3], 2.5, LAITON_M)
    for x, y in ((5, 5), (9.5, 5), (5, 9.5), (9.5, 9.5)):
        b.box(x, y, 1.5, x + 1.5, y + 1.5, 2.5, LAITON_V)
    if charge:
        b.box(6.5, 6.5, -.5, 9.5, 9.5, 2.5, C_SEVE_G, rot=("z", 45, (8, 8, 1)))
        b.box(7.25, 7.25, -1.25, 8.75, 8.75, -.5, C_SEVE_P, rot=("z", 45, (8, 8, 1)))
    else:
        b.box(6.5, 6.5, 2.2, 9.5, 9.5, 2.5, metal((14, 40, 48), "logement", hi=8, lo=8), rot=("z", 45, (8, 8, 2.3)))
    for x in (7.5,):
        b.box(x, 12.5, -.25, x + 1, 15.5, 0, veine)
        b.box(x, .5, -.25, x + 1, 3.5, 0, veine)
    for x1 in (.75, 12.25):
        b.box(x1, 7.5, -.25, x1 + 3, 8.5, 0, veine)
    return b


def sap_socket():
    return _socle(False)


def sap_socket_charged():
    return _socle(True)


# ------------------------------------------------------------------ Fusion

F_CADRE = metal((74, 84, 122), "f_cadre", hi=46, lo=40, n=4)
F_COIN = metal((140, 158, 206), "f_coin", hi=60, lo=44, n=4)
F_PLAQUE = panneau((46, 54, 86), "f_plaque", vents=False)
F_OUIE = panneau((46, 54, 86), "f_ouie", vents=True)
F_CROIX = panneau((54, 64, 100), "f_croix", brace=True)
F_FOND = metal((24, 28, 50), "f_fond", hi=8, lo=8, n=3)


def _chassis(b, corps=True):
    if corps:
        b.box(1.5, 1.5, 1.5, 14.5, 14.5, 14.5, F_FOND)
    aretes(b, 2, F_CADRE, coin=F_COIN, c=3)


def fusion_casing():
    b = Bloc("fusion_casing")
    _chassis(b)
    for f in FACES6:
        face_box(b, f, 3, 3, 13, 13, .75, 1.5, F_CROIX)
        for u, v in ((3.5, 3.5), (11, 3.5), (3.5, 11), (11, 11)):
            face_box(b, f, u, v, u + 1.5, v + 1.5, .35, .75, F_COIN)
        _eclat(b, f, 8, 8, 1.6, F_CADRE, .75, out=False)
        face_box(b, f, 7.25, 7.25, 8.75, 8.75, 0, .3, L_VIOLET)
    return b


def _core(formed):
    b = Bloc("fusion_core_formed" if formed else "fusion_core")
    _chassis(b)
    for f in ("south", "west", "east", "up", "down"):
        face_box(b, f, 3, 3, 13, 13, .75, 1.5, F_PLAQUE)
        face_box(b, f, 6, 6, 10, 10, .25, .75, F_CADRE)
        face_box(b, f, 7, 7, 9, 9, 0, .25, L_VIOLET if formed else metal((52, 44, 96), "oeil_eteint", hi=20, lo=20))
    # hublot octogonal à l'avant et plasma
    anneau = metal((190, 110, 62), "f_anneau", hi=52, lo=46, n=5)
    for p in ((5, 2.5, 11, 4), (5, 12, 11, 13.5), (2.5, 5, 4, 11), (12, 5, 13.5, 11)):
        b.box(p[0], p[1], 0, p[2], p[3], 1.5, anneau)
    for x, y in ((3.5, 3.5), (10.5, 3.5), (3.5, 10.5), (10.5, 10.5)):
        b.box(x, y, 0, x + 2, y + 2, 1.5, anneau)
    verre = lumiere(VIOLET, "plasma_bord") if formed else metal((40, 34, 82), "verre_eteint", hi=26, lo=14)
    b.box(4, 5, 1, 12, 11, 1.5, verre)
    b.box(5, 4, 1, 11, 12, 1.5, verre)
    if formed:
        b.box(5.5, 5.5, .5, 10.5, 10.5, 1, L_AUBE)
        b.box(6.5, 6.5, .1, 9.5, 9.5, .5, lumiere((255, 226, 190), "plasma_coeur", core=False),
              rot=("z", 45, (8, 8, .3)))
        b.box(7.6, 4.25, .75, 8.4, 11.75, 1, PAL)
        b.box(4.25, 7.6, .75, 11.75, 8.4, 1, PAL)
    else:
        b.box(6.5, 6.5, .6, 9.5, 9.5, 1, metal((78, 62, 140), "noyau_dormant", hi=36, lo=30), rot=("z", 45, (8, 8, .8)))
        b.box(5, 9.5, .85, 6, 10.5, 1, PAL)
    return b


def fusion_core():
    return _core(False)


def fusion_core_formed():
    return _core(True)


def _verre():
    def f(img, face, w, h, ox, oy, rng):
        for y in range(h):
            for x in range(w):
                X, Y = ox + x, oy + y
                c, a = (120, 108, 224), 62
                if (X + Y) % 16 in (7, 8) and 3 < X < 13:
                    c, a = (210, 220, 255), 150
                if (X + Y) % 16 == 11 and 4 < X < 10:
                    c, a = (190, 200, 255), 120
                if x in (0, w - 1) or y in (0, h - 1):
                    c, a = (150, 140, 240), 150
                img[y, x] = (*c, a)
    m = custom("verre_fusion", f)
    m.alpha = True
    return m


def fusion_frame():
    b = Bloc("fusion_frame", render_type="minecraft:translucent")
    _chassis(b, corps=False)
    v = _verre()
    for f in FACES6:
        face_box(b, f, 2, 2, 14, 14, .75, 1, v, only=(f,))
    return b


def _port(name, embleme):
    b = Bloc(name)
    _chassis(b)
    for f in FACES6:
        face_box(b, f, 3, 3, 13, 13, 1, 1.5, F_PLAQUE)
        embleme(b, f)
    return b


def fusion_mana_port():
    anneau = metal((44, 148, 146), "mana_anneau", hi=54, lo=46)

    def e(b, f):
        for p in ((5.5, 3.5, 10.5, 5), (5.5, 11, 10.5, 12.5), (3.5, 5.5, 5, 10.5), (11, 5.5, 12.5, 10.5),
                  (4.5, 4.5, 6, 6), (10, 4.5, 11.5, 6), (4.5, 10, 6, 11.5), (10, 10, 11.5, 11.5)):
            face_box(b, f, *p, 0, 1, anneau)
        face_box(b, f, 5.5, 6.5, 10.5, 9.5, .4, 1, L_AURORE)
        face_box(b, f, 6.5, 5.5, 9.5, 10.5, .4, 1, L_AURORE)
        face_box(b, f, 7, 7, 9, 9, .1, .4, PAL)
    return _port("fusion_mana_port", e)


def fusion_energy_port():
    iso = metal((178, 72, 56), "energie_iso", hi=48, lo=40)

    def e(b, f):
        for u in (3.5, 11):
            face_box(b, f, u, 4, u + 1.5, 12, 0, 1, iso)
        # éclair en trois ressauts
        face_box(b, f, 8, 3.5, 10, 7, .3, 1, L_AUBE)
        face_box(b, f, 6, 7, 10, 9, .15, 1, lumiere((255, 220, 150), "eclair", core=False))
        face_box(b, f, 6, 9, 8, 12.5, .3, 1, L_AUBE)
    return _port("fusion_energy_port", e)


def fusion_item_port():
    trappe = metal((190, 110, 62), "trappe", hi=52, lo=46)

    def e(b, f):
        for p in ((4, 3.5, 12, 5.5), (4, 10.5, 12, 12.5), (4, 5.5, 6, 10.5), (10, 5.5, 12, 10.5)):
            face_box(b, f, *p, 0, 1, trappe)
        face_box(b, f, 6, 5.5, 10, 10.5, .75, 1, NOIR)
        face_box(b, f, 6.5, 6.5, 9.5, 7.25, .4, .75, L_AUBE)
        face_box(b, f, 6.5, 8.75, 9.5, 9.5, .4, .75, L_AUBE)
    return _port("fusion_item_port", e)


def fusion_kinetic_port():
    """Percé selon y : l'arbre de Create (dessiné par le jeu) traverse le bloc."""
    b = Bloc("fusion_kinetic_port")
    aretes(b, 2, F_CADRE, coin=F_COIN, c=3)
    for f in ("north", "south", "west", "east"):
        face_box(b, f, 2, 2, 14, 14, 1, 5, F_PLAQUE) if f in ("north", "south") else \
            face_box(b, f, 5, 2, 11, 14, 1, 5, F_PLAQUE)
        for p in ((6, 4, 10, 5.5), (6, 10.5, 10, 12), (4, 6, 5.5, 10), (10.5, 6, 12, 10), (5, 5, 11, 11)):
            face_box(b, f, *p, .25 if p != (5, 5, 11, 11) else .5, 1, LAITON_M)
        face_box(b, f, 6.5, 6.5, 9.5, 9.5, 0, .5, L_AUBE)
    collier = metal((190, 110, 62), "collier", hi=52, lo=46)
    for y1, y2 in ((14, 16), (0, 2)):
        for p in ((4, 4, 12, 5), (4, 11, 12, 12), (4, 5, 5, 11), (11, 5, 12, 11)):
            b.box(p[0], y1, p[1], p[2], y2, p[3], collier)
        yy = (14.25, 14.75) if y1 == 14 else (1.25, 1.75)
        for p in ((2, 2, 14, 4), (2, 12, 14, 14), (2, 4, 4, 12), (12, 4, 14, 12)):
            b.box(p[0], yy[0], p[1], p[2], yy[1], p[3], F_OUIE)
    return b


# ------------------------------------------------------------------ cœurs d'arène

def _arene(fam, col, pale, dark):
    b = Bloc(f"arena_core_{fam}")
    lum = lumiere(col, f"arene_{fam}")
    cr = cristal(col, f"arene_cristal_{fam}", glow=True)
    pm = lumiere(pale, f"arene_pale_{fam}", core=False)
    mm = metal(dark, f"arene_metal_{fam}", hi=48, lo=40, n=5)
    st = pierre((34, 38, 62), "arene_pierre", specks=(66, 76, 114), n=7, hi=30, lo=34)
    b.box(0, 0, 0, 16, 2.5, 16, st)
    b.box(1.5, 2.5, 1.5, 14.5, 3.5, 14.5, mm)
    b.box(5, 3.5, 5, 11, 4.25, 11, lum)
    for x in (0, 12.5):
        for z in (0, 12.5):
            b.box(x, 2.5, z, x + 3.5, 13.5, z + 3.5, st)
            b.box(x - .25 if x == 0 else x + .25, 6.5, z - .25 if z == 0 else z + .25,
                  x + 3.5 if x == 0 else x + 3.75, 8.5, z + 3.5 if z == 0 else z + 3.75, mm)
    # traverses ouvertes en haut
    for p in ((0, 0, 16, 2.5), (0, 13.5, 16, 16), (0, 2.5, 2.5, 13.5), (13.5, 2.5, 16, 13.5)):
        b.box(p[0], 13.5, p[1], p[2], 16, p[3], mm)
    for x, z in ((6.5, .0), (6.5, 14.5), (0, 6.5), (14.5, 6.5)):
        b.box(x if z in (0, 14.5) else x - .2, 14, z - .2 if z in (0, 14.5) else z,
              x + (3 if z in (0, 14.5) else 1.7), 15.5, z + (1.7 if z in (0, 14.5) else 3), lum)
    # cœur flottant
    gemme(b, 8, 7, 8, 3, 4, cr, pm)
    for x, z in ((3.75, 8), (12.25, 8), (8, 3.75), (8, 12.25)):
        b.box(x - .6, 8, z - .6, x + .6, 10, z + .6, lum, rot=("y", 45, (x, 9, z)))
    for x in (.75, 13.25):
        for z in (.75, 13.25):
            cx, cz = x + 1, z + 1
            if fam == "seve":
                b.box(cx - .8, 16, cz - .8, cx + .8, 19, cz + .8, cr, rot=("y", 45, (cx, 16, cz)))
                b.box(cx - .4, 19, cz - .4, cx + .4, 20.25, cz + .4, pm, rot=("y", 45, (cx, 16, cz)))
            elif fam == "engrenage":
                lm = metal((226, 142, 80), "arene_dent", hi=46, lo=54)
                b.box(cx - 1.75, 16, cz - 1.75, cx + 1.75, 17.25, cz + 1.75, lm)
                b.box(cx - 1.75, 16.02, cz - 1.75, cx + 1.75, 17.23, cz + 1.75, lm, rot=("y", 45, (cx, 16, cz)))
                b.box(cx - .6, 17.25, cz - .6, cx + .6, 18.25, cz + .6, lum)
            else:
                b.box(cx - .35, 16, cz - .35, cx + .35, 20.5, cz + .35, pm)
                b.box(cx - 1.5, 17.75, cz - .3, cx + 1.5, 18.45, cz + .3, lum)
                b.box(cx - .3, 17.75, cz - 1.5, cx + .3, 18.45, cz + 1.5, lum)
    return b


def arena_core_seve():
    return _arene("seve", (62, 230, 196), (196, 255, 234), (30, 106, 100))


def arena_core_engrenage():
    return _arene("engrenage", (255, 140, 66), (255, 214, 160), (160, 88, 58))


def arena_core_etoiles():
    return _arene("etoiles", (150, 164, 255), (226, 236, 255), (82, 84, 164))


MODELES = [sap_crystal_block, budding_sap_crystal, small_sap_bud, medium_sap_bud, large_sap_bud, sap_crystal_cluster,
           fusionite_ore, raw_fusionite_block, fusionite_block, sap_door, sap_door_open, sap_socket,
           sap_socket_charged, fusion_casing, fusion_core, fusion_core_formed, fusion_frame, fusion_mana_port,
           fusion_energy_port, fusion_item_port, fusion_kinetic_port, arena_core_seve, arena_core_engrenage,
           arena_core_etoiles]
