"""Comptoir, quatre terminaux, Borne, Étal, Relais postal, Vigie. Face avant = nord."""
from base import Bloc
from commun import *  # noqa: F401,F403

FLECHE_BAS = ["..aa..", "..aa..", "aaaaaa", ".aaaa.", "..aa..", "......", "dddddd"]
FLECHE_HAUT = ["..aa..", ".aaaa.", "aaaaaa", "..aa..", "..aa..", "......", "dddddd"]
CYCLE_BAS = [".aaaa.a.", "a....aaa", "a..dd...", "a.dddd..", "...dd..a", "...dd..a", "aaa....a", ".a.aaaa."]
CYCLE_HAUT = [".aaaa.a.", "a....aaa", "a..dd...", "a..dd...", "..dddd.a", "...dd..a", "aaa....a", ".a.aaaa."]


def comptoir():
    b = Bloc("comptoir")
    marbre = pierre((88, 104, 146), "marbre_comptoir", specks=GLACE, hi=46, lo=44, n=5)
    b.box(1, 0, 1, 15, 2, 15, SOCLE)
    b.box(2, 2, 2.5, 14, 9, 14, BOIS_V)
    for x in (1, 13):
        for z in (1.5, 12.5):
            b.box(x, 2, z, x + 2, 9, z + 2.5, COQUE)
            b.box(x + .5, 3, z - .25 if z < 8 else z + 2.5, x + 1.5, 8, z if z < 8 else z + 2.75, L_AURORE)
    # médaillon à l'étincelle et son orbite inclinée
    b.box(4.5, 2.5, 1.75, 11.5, 8.5, 2.5, COQUE_P)
    etincelle(b, 8, 5.5, 1, 2.5, L_AUBE, .75)
    b.box(3.5, 5.25, 1.3, 12.5, 5.75, 1.75, L_AURORE, rot=("z", 22.5, (8, 5.5, 1.5)))
    b.box(1.5, 9, 1.5, 14.5, 9.75, 14.5, L_AURORE)
    b.box(0, 9.75, 0, 16, 11.5, 16, marbre)
    for x in (0, 14.5):
        b.box(x, 9.5, -.25, x + 1.5, 11.75, 1.25, LAITON_M)
    # balance à deux plateaux
    b.box(9.5, 11.5, 9, 12.5, 12.25, 12, LAITON_M)
    b.box(10.6, 12.25, 10.1, 11.4, 15.25, 10.9, LAITON_V)
    b.box(7, 14.5, 10.15, 15, 15.1, 10.85, LAITON_V)
    for x, y in ((6, 12.5), (13, 13)):
        b.box(x + .8, y + .4, 10.3, x + 1.2, 14.5, 10.7, ACIER_M)
        b.box(x, y, 9.5, x + 2, y + .5, 11.5, LAITON_M)
    b.box(6.4, 13, 10, 7.6, 14.2, 11, L_AURORE, rot=("y", 45, (7, 13, 10.5)))
    b.box(10.4, 15.25, 9.9, 11.6, 16.4, 11.1, L_AUBE, rot=("y", 45, (11, 15, 10.5)))
    # piles d'Éclats, registre, cristal témoin
    for x, z, n in ((2, 3, 3), (4.5, 2, 2), (4, 5, 1)):
        for k in range(n):
            b.box(x, 11.5 + k * .8, z, x + 2, 12.1 + k * .8, z + 2, LAITON_V if k % 2 else LAITON_M)
        b.box(x + .5, 11.5 + n * .8 - .2, z + .5, x + 1.5, 11.55 + n * .8, z + 1.5, L_AUBE)
    reg = ecrit("registre", title=mix(AUBE, NUIT, .2))
    b.box(9, 11.5, 2, 14, 12.25, 6.5, BOIS_S)
    b.box(9.25, 12.25, 2.25, 11.4, 12.6, 6.25, PARCHE, faces={"up": reg})
    b.box(11.6, 12.25, 2.25, 13.75, 12.6, 6.25, PARCHE, faces={"up": reg})
    gemme(b, 3, 13, 12, 1.2, 2, L_GLACE)
    b.box(1.75, 11.5, 10.75, 4.25, 12, 13.25, COQUE)
    return b


def _touches(accent):
    def f(img, face, w, h, ox, oy, rng):
        fill(img, ENCRE)
        grain(img, rng, 3)
        bevel(img, 30, 20)
        if face == "up":
            for y in range(1, h - 1, 2):
                for x in range(1, w - 1, 2):
                    img[y, x, :3] = mix(ACIER, accent, .8 if (x + y) % 7 == 0 else .12)
                    if x + 1 < w - 1:
                        img[y, x + 1, :3] = mix(ARDOISE_C, ENCRE, .4)
    return custom(f"touches{accent}", f)


def _terminal(name, accent, lum, pale, entrant, auto):
    b = Bloc(name)
    bord = metal(mix(accent, ARDOISE, .55), f"bord{accent}", hi=44, lo=40)
    b.box(1, 0, 1, 15, 2.5, 15, SOCLE)
    b.box(2, 2.5, 4, 14, 6.5, 14, COQUE_V)
    # liserés lumineux du socle
    b.box(3, 1, .75, 13, 1.75, 1, lum)
    for x in (.75, 15):
        b.box(x, 1, 3, x + .25, 1.75, 13, lum)
    # clavier incliné vers le joueur
    rot_k = ("x", -22.5, (8, 4, 4))
    b.box(2.5, 3, .9, 13.5, 4.2, 5, COQUE, rot=rot_k, faces={"up": _touches(accent)})
    b.box(11, 4.2, 1.4, 12.5, 4.7, 2.6, lum, rot=rot_k)
    b.box(9, 4.2, 1.4, 10.2, 4.55, 2.6, L_AUBE if entrant else L_AURORE, rot=rot_k)
    # écran incliné dans son boîtier
    art = (CYCLE_BAS if entrant else CYCLE_HAUT) if auto else (FLECHE_BAS if entrant else FLECHE_HAUT)
    rot_s = ("x", 22.5, (8, 6, 7))
    b.box(2, 5.5, 7, 14, 16, 9.5, COQUE, rot=rot_s)
    b.box(2.5, 15.5, 6.75, 13.5, 16, 7, lum, rot=rot_s)
    b.box(3, 6, 6.7, 13, 15, 7, NOIR, rot=rot_s, faces={"north": ecran(accent, art, f"ecran_{name}")})
    b.box(5, 16, 6.8, 11, 16.6, 8.5, lum, rot=rot_s)
    b.box(3, 5.5, 8.5, 13, 9.5, 13, COQUE_P)
    if entrant:
        # entonnoir de réception à l'arrière : un colis arrive
        b.box(3.5, 9.5, 12.6, 12.5, 10.2, 15.5, ARETE)
        for x, a in ((2.6, 22.5), (12.4, -22.5)):
            b.box(x, 9.8, 12.6, x + 1, 13.8, 15.5, bord, rot=("z", a, (x + .5, 9.8, 14)))
        b.box(6, 10.2, 12.8, 10, 13.4, 15.2, colis(band=AURORE))
    else:
        # rampe de départ : colis empilés entre deux rails
        for x in (2, 13):
            b.box(x, 8.5, 9, x + 1, 9.75, 15.5, bord)
            b.box(x, 9.75, 14.5, x + 1, 11.5, 15.5, lum)
        b.box(4.5, 9.5, 11.5, 11.5, 13.5, 15.5, colis(band=AUBE))
        b.box(6, 13.5, 12.25, 10, 16, 14.75, colis(band=AUBE))
    if auto:
        # mât de liaison et roue dentée : le terminal travaille seul
        b.box(13.5, 2.5, 12, 15, 15.5, 13.5, ACIER_M)
        b.box(13, 15.5, 11.5, 15.5, 16.2, 14, ARETE)
        gemme(b, 14.25, 17.4, 12.75, 1, 2, lum, pale)
        b.box(13.2, 19, 12.4, 15.3, 19.4, 13.1, ACIER_M, rot=("z", 45, (14.25, 19.2, 12.75)))
        for rot in (None, ("x", 45, (1, 6.5, 8.5))):
            b.box(.25, 4.25, 6.25, 2, 8.75, 10.75, LAITON_M, rot=rot)
        b.box(0, 5.5, 7.5, .5, 7.5, 9.5, lum)
    else:
        b.box(1.25, 3.5, 6, 2, 5.5, 11, ARETE)
        b.box(14, 3.5, 6, 14.75, 5.5, 11, ARETE)
    return b


def terminal_commande():
    return _terminal("terminal_commande", AURORE, L_AURORE, PAL, True, False)


def shipping_terminal():
    return _terminal("shipping_terminal", AUBE, L_AUBE, PAL_AUBE, False, False)


def auto_order_terminal():
    return _terminal("auto_order_terminal", AURORE, L_AURORE, PAL, True, True)


def auto_shipping_terminal():
    return _terminal("auto_shipping_terminal", AUBE, L_AUBE, PAL_AUBE, False, True)


def borne():
    b = Bloc("borne")
    b.box(2, 0, 2, 14, 1.5, 14, SOCLE)
    b.box(3, 1.5, 3, 13, 3, 13, ARETE)
    b.box(5, 3, 6, 11, 8, 12, COQUE_V)
    for x in (4, 11):
        b.box(x, 3, 9, x + 1, 8, 11, ACIER_M)
    b.box(4.5, 4, 5.5, 11.5, 4.8, 12.5, L_AURORE)
    b.box(2, 8, 4, 14, 14.5, 12, COQUE_P)
    ec = ecran(AURORE, [".oo.......", "oooo.cccc.", "oooo......", ".oo..aaaa.", "..........", "aaaaaaaa..",
                        "..........", "cccc...ooo"], "ecran_borne")
    b.box(3.5, 8.75, 3.6, 12.5, 14, 4, NOIR, faces={"north": ec})
    for x in (2, 12.5):
        b.box(x, 8, 3, x + 1.5, 14.5, 4, ARETE)
    b.box(3.5, 8, 3, 12.5, 8.75, 4, ARETE)
    # casquette
    b.box(1.5, 14.5, 2.5, 14.5, 15.75, 12.5, SOCLE)
    b.box(2, 14, 2.4, 14, 14.5, 3, L_AUBE)
    # pupitre : fente à Éclats et réceptacle
    b.box(3.5, 6.5, 2, 12.5, 8, 6, ARETE)
    b.box(4.5, 8, 3, 9, 8.3, 3.6, L_AUBE)
    b.box(10, 8, 2.5, 11.75, 8.8, 4, LAITON_V)
    b.box(10.4, 8.8, 2.9, 11.35, 9, 3.6, L_AUBE)
    # ailettes latérales
    for x in (.75, 14):
        b.box(x, 9, 6, x + 1.25, 13.5, 10, COQUE)
        b.box(x - .25 if x < 8 else x + 1.25, 9.75, 7, x if x < 8 else x + 1.5, 12.75, 9, L_AURORE)
    # enseigne : l'étincelle du Réseau et son anneau
    b.box(7.25, 15.75, 8, 8.75, 16.5, 9, ACIER_M)
    etincelle(b, 8, 19.5, 8.1, 3, L_AUBE, .8)
    b.box(4.5, 19.25, 8.3, 11.5, 19.75, 8.7, L_AURORE, rot=("z", 22.5, (8, 19.5, 8.5)))
    return b


def stall():
    b = Bloc("stall")
    b.box(1, 0, 3, 15, 8, 14, BOIS_V)
    for x in (1, 13.5):
        b.box(x, 0, 2.5, x + 1.5, 8, 3.5, BOIS_S)
    b.box(2.5, 1.5, 2.6, 13.5, 6.5, 3, BOIS_CL)
    etincelle(b, 8, 4, 2.1, 1.75, L_AURORE, .5)
    b.box(0, 8, 1, 16, 9.5, 14.5, BOIS_CL)
    for x in (.25, 14.25):
        b.box(x, 9.5, 12, x + 1.5, 23, 13.5, BOIS_S)
        b.box(x, 9.5, 2, x + 1.5, 18, 3.5, BOIS_S)
    # auvent à lés alternés, en pente vers le client, avec festons
    rot = ("x", -22.5, (8, 20.5, 8))
    for i in range(8):
        x = i * 2
        clair = i % 2 == 0
        b.box(x, 20, .5, x + 2, 21, 15.5, ETOFFE_AUBE if clair else ETOFFE_AURORE, rot=rot)
        b.box(x, 18.25 if i % 2 == 0 else 19, .1, x + 2, 21, .7,
              ETOFFE_AUBE_F if clair else ETOFFE_AURORE_F, rot=rot)
    b.box(0, 21, 14, 16, 21.7, 15, BOIS_S, rot=rot)
    # marchandises : caisse de cristaux, fruits d'aube, fioles
    b.box(1.5, 9.5, 4, 7, 11.5, 10, BOIS_H)
    for x, z, h, a in ((2.5, 5, 3, 22.5), (4, 7, 4, 0), (5, 5.5, 2.5, -22.5)):
        b.box(x, 11, z, x + 1.4, 11 + h, z + 1.4, L_AURORE, rot=("z", a, (x + .7, 11, z + .7)) if a else None)
    for x, z, y in ((8.5, 4, 9.5), (10.2, 5, 9.5), (9.2, 6, 11)):
        b.box(x, y, z, x + 1.7, y + 1.7, z + 1.7, ETOFFE_AUBE)
    for x, z, m in ((12, 4.5, L_GLACE), (13.5, 6.5, L_VIOLET)):
        b.box(x, 9.5, z, x + 1.5, 11.75, z + 1.5, m)
        b.box(x + .4, 11.75, z + .4, x + 1.1, 13, z + 1.1, ACIER_M)
    b.box(9, 9.5, 9, 14, 12, 13, colis(band=AURORE))
    # lanterne pendue
    b.box(12.9, 13, 2.4, 13.3, 18, 2.8, NOIR)
    b.box(12.2, 12.5, 1.7, 14, 13.1, 3.5, LAITON_M)
    b.box(12.4, 10.9, 1.9, 13.8, 12.5, 3.3, L_CREME)
    return b


def relais_postal():
    b = Bloc("relais_postal")
    email = panneau((38, 78, 112), "email_poste", trim=AUBE)
    email_v = metal((38, 78, 112), "email_poste_u", hi=40, lo=40)
    b.box(3.5, 0, 3.5, 12.5, 1.25, 12.5, DALLE)
    b.box(6, 1.25, 6, 10, 2.25, 10, ACIER_M)
    b.box(6.75, 2.25, 6.75, 9.25, 5.5, 9.25, COQUE)
    b.box(3, 5.5, 4, 13, 13.5, 13, email)
    for x in (2.5, 12.5):
        b.box(x, 5, 3.5, x + 1, 13.5, 4.5, ARETE)
        b.box(x, 5, 12.5, x + 1, 13.5, 13.5, ARETE)
    b.box(3, 5, 3.5, 13, 6, 13.5, ARETE)
    # toit à deux pans et faîtage
    b.box(1.5, 14.75, 2.75, 8.25, 16, 14.25, ETOFFE_AURORE_F, rot=("z", 22.5, (8, 16, 8.5)))
    b.box(7.75, 14.75, 2.75, 14.5, 16, 14.25, ETOFFE_AURORE_F, rot=("z", -22.5, (8, 16, 8.5)))
    b.box(4, 13.5, 4.25, 12, 14.75, 12.75, email_v)
    b.box(7.25, 15.25, 2.25, 8.75, 16.5, 14.75, LAITON_M)
    # fente à courrier éclairée et enveloppe en relief
    b.box(4.5, 11, 3, 11.5, 12.75, 4, ACIER_M)
    b.box(5.25, 11.5, 2.75, 10.75, 12.25, 3, L_AURORE)
    # enveloppe : corps clair, rabat en V en relief, cachet d'aube
    b.box(4, 5.75, 3.4, 12, 10.75, 4, PARCHE)
    rabat = metal((176, 160, 164), "rabat_lettre", hi=22, lo=22, n=3)
    for x1, y1, x2, y2 in ((4.4, 9.75, 11.6, 10.5), (5.4, 9, 10.6, 9.75), (6.4, 8.25, 9.6, 9)):
        b.box(x1, y1, 3.2, x2, y2, 3.4, rabat)
    b.box(7.25, 7.5, 3, 8.75, 9, 3.2, L_AUBE, rot=("z", 45, (8, 8.25, 3.1)))
    # drapeau levé et lanterne de faîte
    b.box(13, 8, 8, 14, 17, 9, ACIER_M)
    b.box(13.25, 13.5, 9, 13.75, 17, 13, ETOFFE_AUBE)
    b.box(12.6, 7.6, 7.6, 14.4, 9.4, 9.4, LAITON_V)
    b.box(7, 16.5, 7.5, 9, 17.25, 9.5, ACIER_M)
    gemme(b, 8, 18, 8.5, 1, 1.75, L_AURORE)
    return b


def stock_watcher():
    b = Bloc("stock_watcher")
    b.box(0, 0, 1, 16, 15, 16, COQUE_V, faces={"up": panneau(ARDOISE, "vigie_toit", trim=None)})
    # cadre autour de l'écran 12 x 10 que dessine le jeu (x 2..14, y 3..13)
    b.box(0, 0, 0, 16, 3, 1, ARETE)
    b.box(0, 13, 0, 16, 15, 1, ARETE)
    b.box(0, 3, 0, 2, 13, 1, ARETE)
    b.box(14, 3, 0, 16, 13, 1, ARETE)
    b.box(2, 3, .5, 14, 13, 1, NOIR, only=("north",), faces={"north": ecran(AURORE, ["..aaaa..", ".a.cc.a.",
                                                                                      "a.cccc.a", ".a.cc.a.",
                                                                                      "..aaaa.."], "vigie_veille")})
    for x in (.5, 14.5):
        for y in (.75, 13.5):
            b.box(x, y, -.25, x + 1, y + 1, 0, LAITON_V)
    b.box(6.5, .9, -.25, 9.5, 2.1, 0, L_AURORE)
    # casquette au-dessus de l'écran
    b.box(1, 15, -.5, 15, 16, 3, SOCLE)
    # longue-vue sur tourelle
    b.box(4.5, 15, 6, 11.5, 17, 13, ARETE)
    b.box(6.5, 17, 8.5, 9.5, 18, 11.5, ACIER_M)
    rot = ("x", 22.5, (8, 19.5, 9))
    b.box(6, 18, 4.5, 10, 22, 11, LAITON_M, rot=rot)
    b.box(5.5, 17.5, 2.5, 10.5, 22.5, 4.5, LAITON_V, rot=rot)
    b.box(6.5, 18.5, 2.2, 9.5, 21.5, 2.5, L_AURORE, rot=rot)
    b.box(7, 19, 11, 9, 21, 13.5, ACIER_M, rot=rot)
    # antenne et balise
    b.box(13, 15, 13, 14, 23, 14, ACIER_M)
    b.box(11.5, 20.5, 13.2, 15.5, 21, 13.8, ARETE)
    b.box(12.5, 23, 12.5, 14.5, 25, 14.5, L_AUBE, rot=("y", 45, (13.5, 23, 13.5)))
    return b


MODELES = [comptoir, terminal_commande, shipping_terminal, auto_order_terminal, auto_shipping_terminal, borne, stall,
           relais_postal, stock_watcher]
