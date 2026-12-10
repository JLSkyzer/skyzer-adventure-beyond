"""Contrats, plaques d'Ordre, les sept blocs du spawn et l'Autel du Codex. Face avant = nord."""
import math

from base import Bloc
from commun import *  # noqa: F401,F403

LIEGE = pierre((112, 80, 86), "liege", specks=(160, 118, 112), n=9, hi=0, lo=20)


def tableau_contrats():
    b = Bloc("tableau_contrats")
    b.box(2, 2, 15, 14, 14, 16, LIEGE)
    for p in ((0, 0, 16, 2), (0, 14, 16, 16)):
        b.box(p[0], p[1], 14, p[2], p[3], 16, BOIS_H)
    for p in ((0, 2, 2, 14), (14, 2, 16, 14)):
        b.box(p[0], p[1], 14, p[2], p[3], 16, BOIS_V)
    for x in (0, 13):
        for y in (0, 13):
            b.box(x, y, 13.6, x + 3, y + 3, 14, LAITON_M)
    # fronton : l'étincelle des Contrats
    b.box(4.5, 13.5, 13, 11.5, 17.5, 14, LAITON_V)
    b.box(5.5, 17.5, 13.25, 10.5, 18.5, 14, LAITON_M)
    etincelle(b, 8, 15.75, 12.5, 1.75, L_AURORE, .5)
    # trois contrats épinglés, sceaux de cire
    f1 = ecrit("contrat_a", title=mix(AUBE, NUIT, .15))
    f2 = ecrit("contrat_b", title=AURORE_F)
    f3 = ecrit("contrat_c", title=mix(VIOLET, NUIT, .2))
    b.box(2.5, 6.5, 14.4, 7.5, 12.75, 15, PARCHE, faces={"north": f1})
    b.box(8.5, 5.5, 14.2, 13.25, 12.25, 15, PARCHE, rot=("z", -22.5, (11, 9, 14.6)), faces={"north": f2})
    b.box(3.75, 2.5, 14.1, 10.5, 6, 14.5, PARCHE, faces={"north": f3})
    for x, y, z in ((4.5, 6.9, 14), (10.2, 6, 13.8), (9.2, 2.9, 13.8)):
        b.box(x, y, z, x + 1, y + 1, z + .4, L_AUBE, rot=("z", 45, (x + .5, y + .5, z)))
    for x, y in ((4.6, 12.1), (10.6, 12)):
        b.box(x, y, 13.7, x + .8, y + .8, 14.4, ACIER_M)
    # lanternes d'angle
    for x in (.25, 13.75):
        b.box(x + .5, 17.5, 14, x + 1.5, 18, 15, NOIR)
        b.box(x, 16.9, 13.25, x + 2, 17.5, 15.25, LAITON_M)
        b.box(x + .25, 15.1, 13.5, x + 1.75, 16.9, 15, L_CREME)
        b.box(x, 14.5, 13.25, x + 2, 15.1, 15.25, LAITON_M)
    return b


def _plaque(order, fond, cadre, lum, pale):
    b = Bloc(f"plaque_ordre_{order}")
    fm = pierre(fond, f"fond_{order}", specks=mix(fond, TEXTE, .25), hi=20, lo=28)
    cm = metal(cadre, f"cadre_{order}", hi=54, lo=48)
    cs = metal(mix(cadre, NUIT, .35), f"cadre_s_{order}", hi=40, lo=34)
    b.box(2.5, 2.5, 15, 13.5, 13.5, 16, fm)
    for p in ((2, 2, 14, 3.5), (2, 12.5, 14, 14), (2, 3.5, 3.5, 12.5), (12.5, 3.5, 14, 12.5)):
        b.box(p[0], p[1], 14.25, p[2], p[3], 16, cm)
    for x in (1.5, 12.5):
        for y in (1.5, 12.5):
            b.box(x, y, 13.75, x + 2, y + 2, 16, cs)
            b.box(x + .5, y + .5, 13.5, x + 1.5, y + 1.5, 13.75, lum)
    return b, cm, cs


def plaque_ordre_seve():
    b, cm, cs = _plaque("seve", (22, 62, 70), (46, 150, 128), L_AURORE, PAL)
    feuille = metal((52, 190, 150), "feuille", hi=60, lo=40, n=8)
    # pousse de cristal : trois lames, deux feuilles, une terre
    b.box(5, 3.5, 13.75, 11, 5, 15, cs)
    b.box(7, 4.5, 13.5, 9, 10, 15, L_AURORE)
    b.box(7.5, 10, 13.6, 8.5, 11.75, 15, PAL)
    for x, a in ((5.4, 22.5), (9.2, -22.5)):
        b.box(x, 4.5, 14, x + 1.4, 8.75, 15, L_AURORE, rot=("z", a, (x + .7, 4.5, 14.5)))
    b.box(3.75, 8.5, 14.25, 6.75, 10, 15, feuille, rot=("z", -22.5, (6.75, 9, 14.5)))
    b.box(9.25, 8.5, 14.25, 12.25, 10, 15, feuille, rot=("z", 22.5, (9.25, 9, 14.5)))
    return b


def plaque_ordre_engrenage():
    b, cm, cs = _plaque("engrenage", (66, 38, 46), (192, 104, 60), L_AUBE, PAL_AUBE)
    dent = metal((236, 150, 88), "dent", hi=40, lo=56)
    roue = metal((208, 118, 66), "roue", hi=50, lo=50)
    for p in ((7, 3.75, 9, 5.5), (7, 10.5, 9, 12.25), (3.75, 7, 5.5, 9), (10.5, 7, 12.25, 9)):
        b.box(p[0], p[1], 14.25, p[2], p[3], 15, dent)
    for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        cx, cy = 8 + dx * 2.85, 8 + dy * 2.85
        b.box(cx - .9, cy - .9, 14.3, cx + .9, cy + .9, 15, dent, rot=("z", 45, (cx, cy, 14.5)))
    b.box(5, 5, 14, 11, 11, 15, roue)
    b.box(5, 5, 14.02, 11, 11, 14.98, roue, rot=("z", 45, (8, 8, 14.5)))
    b.box(6.5, 6.5, 13.75, 9.5, 9.5, 14, cs)
    b.box(7.1, 7.1, 13.4, 8.9, 8.9, 13.75, L_AUBE, rot=("z", 45, (8, 8, 13.5)))
    return b


def plaque_ordre_etoiles():
    b, cm, cs = _plaque("etoiles", (34, 36, 86), (150, 172, 232), L_GLACE, PAL)
    etoile = lumiere((190, 218, 255), "etoile_glace", core=False)
    b.box(7.25, 3.75, 14, 8.75, 12.25, 15, etoile)
    b.box(3.75, 7.25, 14, 12.25, 8.75, 15, etoile)
    b.box(6.25, 6.25, 13.9, 9.75, 9.75, 15, etoile)
    for a in (22.5, -22.5):
        b.box(7.6, 4.75, 14.5, 8.4, 11.25, 15, L_VIOLET, rot=("z", a * 2, (8, 8, 14.75)))
    b.box(7, 7, 13.5, 9, 9, 13.9, L_AUBE, rot=("z", 45, (8, 8, 13.7)))
    for x, y in ((4.5, 10.5), (10.8, 4.4), (11, 11), (4.2, 4.6)):
        b.box(x, y, 14.7, x + .8, y + .8, 15, etoile)
    return b


# ------------------------------------------------------------------ spawn

def _voile(core):
    etoiles = {(3, 2): 170}

    def f(img, face, w, h, ox, oy, rng):
        for y in range(h):
            for x in range(w):
                X, Y = (ox + x) % 16, (oy + y) % 16
                u, v = 2 * math.pi * X / 16, 2 * math.pi * Y / 16
                t = .5 + .3 * math.sin(u + 1.6 * math.sin(v)) + .2 * math.sin(u + 2 * v + math.sin(u))  # voiles raccordables
                s = .5 + .5 * math.sin(v - u + 1.4 * math.sin(u))
                c = mix((24, 70, 108), AURORE, t * t)
                c = mix(c, (200, 255, 240), max(0, t - .86) * 4)
                c = mix(c, AUBE, max(0, s - .8) * 2.4 * (1 - t))
                a = int(66 + 96 * t * t + 22 * s)
                if (X, Y) in etoiles:
                    c, a = TEXTE, etoiles[(X, Y)]
                img[y, x] = (*c, min(a, 220))
    m = custom("voile", f, glow=True)
    m.alpha = True
    return m


def arche_voyage(coeur=False):
    b = Bloc("arche_voyage_coeur" if coeur else "arche_voyage", render_type="minecraft:translucent")
    b.box(0, 0, 0, 16, 16, 16, _voile(coeur))
    if coeur:
        b.group = "coeur"
        for z in (-.25, 15.25):
            etincelle(b, 8, 8, z, 7.5, lumiere(TEXTE, "eclat_coeur", core=False), 1)
            etincelle(b, 8, 8, z - .25 if z < 8 else z + .75, 3.5, L_AUBE, .5)
        gemme(b, 8, 6.5, 8, 2.2, 3, L_AUBE, PAL_AUBE)
    return b


def arche_voyage_coeur():
    return arche_voyage(True)


def _paroi(face, w, h, ox, oy, img, rng):
    fill(img, (19, 24, 44))
    for y in range(h):
        for x in range(w):
            u, v = 2 * math.pi * (ox + x) / 16, 2 * math.pi * (oy + y) / 16
            img[y, x, :3] += 3 * math.sin(u + math.sin(v)) + 2 * math.sin(v * 2 + u)
    grain(img, rng, 2)
    if face != "north":
        return
    # deux petites constellations par dalle, discrètes derrière le texte
    for (ax, ay), (bx, by) in (((3, 3), (6, 5)), ((6, 5), (9, 3)), ((10, 12), (13, 10))):
        n = max(abs(bx - ax), abs(by - ay))
        for k in range(n + 1):
            dot(img, round(ax + (bx - ax) * k / n) - ox, round(ay + (by - ay) * k / n) - oy, (30, 42, 70))
    for x, y, c in ((3, 3, (84, 112, 160)), (6, 5, (130, 164, 214)), (9, 3, (84, 112, 160)), (10, 12, (110, 142, 192)),
                    (13, 10, (84, 112, 160)), (4, 11, (52, 70, 108))):
        dot(img, x - ox, y - oy, c)


def pantheon():
    """Dalle de mémoire : face lisse à z = 12 (le jeu écrit les classements devant), chaperons et contreforts derrière."""
    b = Bloc("pantheon")
    paroi = custom("paroi_pantheon", lambda img, face, w, h, ox, oy, rng: _paroi(face, w, h, ox, oy, img, rng))
    b.box(0, 0, 12, 16, 16, 16, paroi, faces={"south": DALLE_J, "up": ARETE, "down": SOCLE})
    return b


def presentoir_kits():
    b = Bloc("presentoir_kits")
    b.box(1, 0, 1, 15, 2, 15, SOCLE)
    b.box(2.5, 2, 2.5, 13.5, 3.5, 13.5, ARETE)
    b.box(4.5, 3.5, 4.5, 11.5, 9, 11.5, COQUE_P)
    for x in (3.5, 11):
        for z in (3.5, 11):
            b.box(x, 3.5, z, x + 1.5, 9.5, z + 1.5, LAITON_M)
    b.box(6.5, 4.5, 4, 9.5, 8, 4.5, L_AURORE, rot=("z", 45, (8, 6.25, 4.25)))
    b.box(2.5, 9, 2.5, 13.5, 10.5, 13.5, LAITON_M)
    b.box(1.5, 10.5, 1.5, 14.5, 12, 14.5, ARETE)
    for p in ((1, 1, 15, 3), (1, 13, 15, 15), (1, 3, 3, 13), (13, 3, 15, 13)):
        b.box(p[0], 12, p[1], p[2], 13.25, p[3], COQUE)
    plateau = sprite(lumiere(AURORE_F, "fond_plateau"), ["....a....", "....a....", "...aca...", "..acccA..",
                                                        "aacccccaa", "..accca..", "...aca...", "....a....",
                                                        "....a...."],
                     {"a": AURORE, "c": AURORE_C, "A": AURORE}, "plateau_kits", glow=True)
    b.box(3, 12, 3, 13, 12.4, 13, plateau)
    for x in (1, 13):
        for z in (1, 13):
            b.box(x, 13.25, z, x + 2, 14.25, z + 2, LAITON_V)
            b.box(x + .4, 14.25, z + .4, x + 1.6, 16, z + 1.6, L_AUBE)
    # bannière de drap sur le devant
    b.box(5, 5.5, 1.2, 11, 12, 1.8, ETOFFE_AUBE)
    b.box(5, 4, 1.2, 7, 5.5, 1.8, ETOFFE_AUBE)
    b.box(9, 4, 1.2, 11, 5.5, 1.8, ETOFFE_AUBE)
    etincelle(b, 8, 8.75, .8, 2, PAL_AUBE, .4)
    return b


def _pylone(mood, col, pale):
    b = Bloc("pylone" if mood == "calm" else f"pylone_{mood}")
    lum = lumiere(col, f"pylone_{mood}")
    tip = lumiere(pale, f"pylone_pale_{mood}", core=False)
    b.box(2.5, 0, 2.5, 13.5, 2, 13.5, DALLE)
    b.box(4, 2, 4, 12, 4, 12, ARETE)
    b.box(5, 4, 5, 11, 9, 11, COQUE)
    b.box(5.5, 9, 5.5, 10.5, 12.5, 10.5, COQUE_P)
    b.box(4.5, 12.5, 4.5, 11.5, 13.5, 11.5, LAITON_M)
    for face_z in ((4.7, 5), (11, 11.3)):
        b.box(7.4, 4.75, face_z[0], 8.6, 11.5, face_z[1], lum)
        b.box(6.5, 7.5, face_z[0], 9.5, 8.5, face_z[1], lum)
    for x in ((4.7, 5), (11, 11.3)):
        b.box(x[0], 4.75, 7.4, x[1], 11.5, 8.6, lum)
        b.box(x[0], 7.5, 6.5, x[1], 8.5, 9.5, lum)
    # quatre griffes qui enserrent le cristal
    for x, a in ((2.6, 22.5), (11.9, -22.5)):
        b.box(x, 9, 7, x + 1.5, 17.5, 9, ARETE, rot=("z", -a, (x + .75, 9, 8)))
    for z, a in ((2.6, -22.5), (11.9, 22.5)):
        b.box(7, 9, z, 9, 17.5, z + 1.5, ARETE, rot=("x", -a, (8, 9, z + .75)))
    b.box(3.5, 3, 3.5, 5, 5, 5, lum, rot=("y", 45, (4.25, 4, 4.25)))
    b.box(11, 3, 11, 12.5, 5, 12.5, lum, rot=("y", 45, (11.75, 4, 11.75)))
    gemme(b, 8, 18, 8, 2.5, 3.5, lum, tip)
    b.box(7.25, 26, 7.25, 8.75, 27.5, 8.75, tip, rot=("y", 45, (8, 28, 8)))
    return b


def pylone():
    return _pylone("calm", AURORE, AURORE_C)


def pylone_imminent():
    return _pylone("imminent", AUBE, AUBE_C)


def pylone_running():
    return _pylone("running", RUPTURE, (255, 180, 190))


def pupitre_accueil():
    b = Bloc("pupitre_accueil")
    b.box(2.5, 0, 2.5, 13.5, 1.5, 13.5, SOCLE)
    b.box(4, 1.5, 4, 12, 2.75, 12, BOIS_H)
    b.box(6, 2.75, 7, 10, 9.5, 11, BOIS_V)
    b.box(5.5, 3.25, 6.5, 10.5, 4.25, 11.5, LAITON_M)
    b.box(5.5, 8, 6.5, 10.5, 9, 11.5, LAITON_M)
    b.box(6.5, 4.75, 6.6, 9.5, 7.5, 7, L_AURORE, rot=("z", 45, (8, 6.1, 6.8)))
    rot = ("x", -22.5, (8, 10.75, 8))
    b.box(1.5, 9.75, 2, 14.5, 11.25, 14, BOIS_H, rot=rot)
    b.box(1.5, 11.25, 1.75, 14.5, 12.5, 3, LAITON_M, rot=rot)
    b.box(2.25, 11.25, 3.25, 13.75, 11.8, 13, metal(AURORE_F, "reliure", hi=40, lo=34), rot=rot)
    page_g = ecrit("page_g", title=mix(AUBE, NUIT, .1), ink=(110, 92, 120))
    page_d = ecrit("page_d", ink=(110, 92, 120))
    b.box(2.9, 11.8, 3.6, 7.7, 12.8, 12.5, PARCHE, rot=rot, faces={"up": page_g})
    b.box(8.3, 11.8, 3.6, 13.1, 12.8, 12.5, PARCHE, rot=rot, faces={"up": page_d})
    b.box(7.7, 11.8, 3.6, 8.3, 12.2, 12.5, BOIS_S, rot=rot)
    b.box(9.5, 12.8, 2.2, 10.7, 13.1, 8, ETOFFE_AUBE, rot=rot)
    # étincelle de bienvenue qui veille au-dessus du livre
    gemme(b, 8, 17.5, 11, 1.2, 2, L_AUBE, PAL_AUBE)
    b.box(5.5, 18.25, 10.75, 10.5, 18.75, 11.25, L_AURORE, rot=("z", 22.5, (8, 18.5, 11)))
    return b


def tableau_rumeurs():
    b = Bloc("tableau_rumeurs")
    b.box(1.5, 1.5, 15, 14.5, 13.5, 16, LIEGE)
    b.box(0, 0, 14, 16, 1.5, 16, BOIS_H)
    for x in (0, 14.5):
        b.box(x, 1.5, 14, x + 1.5, 14, 16, BOIS_V)
    # auvent de tuiles en saillie
    b.box(0, 13.5, 13.5, 16, 15, 16, BOIS_S)
    tuile = metal(AURORE_F, "tuile", hi=46, lo=44, n=8)
    tuile2 = metal((30, 140, 134), "tuile2", hi=46, lo=44, n=8)
    for i in range(8):
        b.box(i * 2 - .02, 14.75, 12, i * 2 + 2, 16.25, 16, tuile if i % 2 else tuile2, rot=("x", -22.5, (8, 15.5, 15)))
    notes = ((2.2, 7, 5, 5.5, 0, mix(AUBE, NUIT, .1)), (8, 8.25, 5.5, 4.5, -22.5, AURORE_F),
             (3, 2.2, 6, 4, 22.5, None), (10, 2.5, 3.75, 4.75, 0, mix(VIOLET, NUIT, .2)))
    for i, (x, y, w, h, a, t) in enumerate(notes):
        z = 14.2 + i * .12
        face = ecrit(f"rumeur{i}", title=t, base=PARCHEMIN if i != 2 else (240, 206, 170))
        b.box(x, y, z, x + w, y + h, 15, PARCHE, faces={"north": face},
              rot=("z", a, (x + w / 2, y + h / 2, z)) if a else None)
        b.box(x + w / 2 - .5, y + h - 1.2, z - .45, x + w / 2 + .5, y + h - .2, z, L_AUBE if i % 2 else L_AURORE)
    b.box(.4, 9.5, 12.4, .9, 14, 12.9, NOIR)
    b.box(-.5, 9, 11.5, 1.75, 9.75, 13.75, LAITON_M)
    b.box(-.25, 6.5, 11.75, 1.5, 9, 13.5, L_CREME)
    b.box(-.5, 5.75, 11.5, 1.75, 6.5, 13.75, LAITON_M)
    return b


def enseigne_taverne():
    b = Bloc("enseigne_taverne")
    fer = metal((42, 48, 72), "fer_forge", hi=50, lo=24)
    b.box(0, 13.5, 13.75, 16, 15, 15.25, fer)
    for x in (0, 14):
        b.box(x, 12, 15, x + 2, 16.5, 16, fer)
    for x in (3, 12):
        b.box(x, 12.5, 14.1, x + 1, 13.5, 14.9, ACIER_M)
        b.box(x + .2, 11.5, 14.3, x + .8, 12.5, 14.7, ACIER_M)
    b.box(.5, 2.5, 14, 15.5, 11.5, 15.5, BOIS_H)
    for p in ((.5, 10.5, 15.5, 11.75), (.5, 2.25, 15.5, 3.5), (.5, 3.5, 1.75, 10.5), (14.25, 3.5, 15.5, 10.5)):
        b.box(p[0], p[1], 13.6, p[2], p[3], 14, LAITON_M)
    # chope en relief : verre d'aube, mousse de givre, anse
    biere = lumiere(AUBE, "biere")
    mousse = metal(TEXTE, "mousse", hi=20, lo=46, n=6)
    b.box(5.25, 4.25, 12.75, 9.75, 9, 14, biere)
    for x in (6, 7.9):
        b.box(x, 4.75, 12.6, x + .5, 8.25, 12.75, PAL_AUBE)
    b.box(4.9, 8.75, 12.5, 10.1, 10.25, 14, mousse)
    b.box(5.5, 10.25, 12.75, 7.5, 11.25, 14, mousse)
    b.box(8, 10.25, 13, 9.5, 10.75, 14, mousse)
    b.box(9.75, 7.5, 13, 11.5, 8.5, 14, ACIER_M)
    b.box(10.75, 5.75, 13, 11.5, 7.5, 14, ACIER_M)
    b.box(9.75, 4.75, 13, 11.5, 5.75, 14, ACIER_M)
    etincelle(b, 3.25, 7.5, 13.5, 1.25, L_AURORE, .5, diag=False)
    etincelle(b, 13, 5.5, 13.5, 1, L_AURORE, .5, diag=False)
    for x in (-.25, 14.25):
        b.box(x + .75, 1.5, 13, x + 1.25, 13.5, 13.5, NOIR)
        b.box(x, .9, 12.25, x + 2, 1.6, 14.25, LAITON_V)
        b.box(x + .25, -1.5, 12.5, x + 1.75, .9, 14, L_CREME)
        b.box(x, -2.2, 12.25, x + 2, -1.5, 14.25, LAITON_V)
    return b


# ------------------------------------------------------------------ Autel du Codex

def autel_recompenses():
    b = Bloc("autel_recompenses")
    rune = sprite(pierre((40, 46, 74), "rune_fond", hi=30, lo=30),
                  ["..aa..", ".a..a.", "a.aa.a", ".a..a.", "..aa..", "..aa.."], {"a": AURORE}, "rune_autel")
    b.group = "socle"
    b.box(0, 0, 0, 16, 2, 16, DALLE_J)
    b.box(1.5, 2, 1.5, 14.5, 3.5, 14.5, ARETE)
    b.box(4, 3.5, 4, 12, 8.5, 12, ROCHE, faces={d: rune for d in ("north", "south", "west", "east")})
    for x in (3, 11.5):
        for z in (3, 11.5):
            b.box(x, 3.5, z, x + 1.5, 8.5, z + 1.5, LAITON_M)
    b.box(2.5, 8.5, 2.5, 13.5, 9.75, 13.5, LAITON_M)
    b.box(1, 9.75, 1, 15, 11.25, 15, DALLE)
    cercle = sprite(pierre((34, 40, 68), "plateau_autel", hi=20, lo=20),
                    ["...aaaa...", ".aa....aa.", ".a......a.", "a........a", "a...bb...a", "a...bb...a",
                     "a........a", ".a......a.", ".aa....aa.", "...aaaa..."], {"a": AURORE, "b": AUBE},
                    "cercle_autel", glow=False)
    b.box(3, 11.25, 3, 13, 11.6, 13, cercle)
    for p in ((6, 2.6), (6, 12.6)):
        b.box(p[0], 11.25, p[1], p[0] + 4, 11.75, p[1] + .8, L_AURORE)
        b.box(p[1], 11.25, p[0], p[1] + .8, 11.75, p[0] + 4, L_AURORE)
    # quatre griffes aux angles, inclinées vers le cristal
    for x in (.5, 13.5):
        for z in (.5, 13.5):
            b.box(x, 11.25, z, x + 2, 14.5, z + 2, ARETE)
            dx, dz = (1 if x < 8 else -1), (1 if z < 8 else -1)
            b.box(x + dx * .75 + .25, 14.5, z + dz * .75 + .25, x + dx * .75 + 1.75, 16.5, z + dz * .75 + 1.75, LAITON_M)
            b.box(x + dx * 1.25 + .5, 16.5, z + dz * 1.25 + .5, x + dx * 1.25 + 1.5, 17.5, z + dz * 1.25 + 1.5, L_AUBE)
    # pupitre du Codex sur la face avant
    page = ecrit("page_codex", ink=(96, 80, 120))
    b.box(3.5, 4.25, 2.25, 12.5, 8.25, 3, BOIS_S)
    b.box(4, 4.75, 1.75, 7.75, 7.75, 2.25, PARCHE, faces={"north": page})
    b.box(8.25, 4.75, 1.75, 12, 7.75, 2.25, PARCHE, faces={"north": page})
    b.box(7.75, 4.5, 1.9, 8.25, 8, 2.25, ETOFFE_AUBE)
    b.group = "cristal"
    gemme(b, 8, 16.5, 8, 2.25, 5, cristal(mix(AURORE, NUIT, .28), "cristal_autel", glow=True), L_AURORE)
    b.group = "eclats"
    for x, z in ((1.75, 8), (14.25, 8)):
        gemme(b, x, 18, z, 1, 2, L_AUBE, PAL_AUBE)
    for x, z in ((8, 1.75), (8, 14.25)):
        gemme(b, x, 16, z, .8, 1.5, L_AURORE, PAL)
    b.group = "socle"
    return b


MODELES = [tableau_contrats, plaque_ordre_seve, plaque_ordre_engrenage, plaque_ordre_etoiles, arche_voyage,
           arche_voyage_coeur, pantheon, presentoir_kits, pylone, pylone_imminent, pylone_running, pupitre_accueil,
           tableau_rumeurs, enseigne_taverne, autel_recompenses]
