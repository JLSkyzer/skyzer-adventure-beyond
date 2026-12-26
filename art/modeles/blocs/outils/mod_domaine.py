"""Balise de domaine : neuf dalles gravées (le noyau de 3 × 3 chunks), quatre bornes d'angle, un cristal dressé."""
from base import Bloc
from commun import *  # noqa: F401,F403


def domain_beacon():
    b = Bloc("domain_beacon")
    b.box(1, 0, 1, 15, 2, 15, SOCLE)
    # le plan du noyau : huit dalles autour de la Balise
    for i in range(3):
        for j in range(3):
            if (i, j) != (1, 1):
                x, z = 1.75 + 4.25 * i, 1.75 + 4.25 * j
                b.box(x, 2, z, x + 4, 2.75, z + 4, DALLE if (i + j) % 2 else PIERRE_CL)
    b.box(5.75, 2, 5.75, 10.25, 2.4, 10.25, L_AURORE)
    # bornes d'arpenteur aux quatre coins, tournées vers le dehors
    for x in (1.25, 12.75):
        for z in (1.25, 12.75):
            b.box(x, 2, z, x + 2, 6, z + 2, ARETE)
            b.box(x - .25, 6, z - .25, x + 2.25, 6.75, z + 2.25, LAITON_M)
            b.box(x + .5, 6.75, z + .5, x + 1.5, 8, z + 1.5, L_AUBE)
    # berceau : quatre griffes de laiton autour du cristal
    b.box(6, 2.4, 6, 10, 4.5, 10, COQUE)
    b.box(5.5, 4.5, 5.5, 10.5, 5.25, 10.5, LAITON_M)
    for x, z, axe, a in ((7.4, 5, "x", 22.5), (7.4, 9.8, "x", -22.5), (5, 7.4, "z", -22.5), (9.8, 7.4, "z", 22.5)):
        b.box(x, 5.25, z, x + 1.2, 9, z + 1.2, LAITON_V, rot=(axe, -a, (x + .6, 5.25, z + .6)))
    # le cristal lié : fuseau à deux tours
    b.box(6.75, 6, 6.75, 9.25, 13.5, 9.25, L_AURORE)
    b.box(6.75, 6.5, 6.75, 9.25, 13, 9.25, L_AURORE, rot=("y", 45, (8, 8, 8)))
    b.box(7.25, 13.5, 7.25, 8.75, 15.25, 8.75, PAL, rot=("y", 45, (8, 8, 8)))
    b.box(7.6, 15.25, 7.6, 8.4, 16, 8.4, PAL)
    return b


MODELES = [domain_beacon]
