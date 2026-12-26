"""Vérifie le spawn généré : rien ne flotte, rien n'est enfoncé dans un mur, chaque repère mural a son mur.

Usage : py -I verif.py   (sortie 1 s'il reste un défaut)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import spawn_gen as g  # noqa: E402

# faces et arêtes : une rangée de toit ne touche la suivante que par une arête
VOISINS = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if 1 <= abs(a) + abs(b) + abs(c) <= 2]
# décor volontairement en l'air : anneaux et planète du Pylône
VOULU = lambda x, y, z: abs(x) <= 10 and abs(z) <= 10 and y >= 16  # noqa: E731
MURAUX = ("plaque_ordre", "tableau_contrats", "tableau_rumeurs", "enseigne_taverne")
AU_SOL = ("comptoir", "borne", "aubergiste", "autel_recompenses", "terminal_commande", "relais_postal", "presentoir_kits",
          "arche_voyage", "pupitre_accueil", "sentinelle", "point_apparition")
DESSOUS = ("minecraft:lantern[hanging=false", "minecraft:soul_lantern[hanging=false", "pressure_plate", "mystical_flower", "flower_pot",
           "potted_", "minecraft:grass", "carpet", "campfire", "brewing_stand", "azure_bluet", "allium", "cornflower", "_door[")


def verifier(blocks, markers):
    fautes = []
    # ce qui tient au sol, de proche en proche
    vus = {p for p in blocks if p[1] <= 0}
    pile = list(vus)
    while pile:
        x, y, z = pile.pop()
        for dx, dy, dz in VOISINS:
            n = (x + dx, y + dy, z + dz)
            if n in blocks and n not in vus:
                vus.add(n)
                pile.append(n)
    for p, st in sorted(blocks.items()):
        if p not in vus and not VOULU(*p) and "leaves" not in st:
            fautes.append(("flotte", p, st))
    for p, st in sorted(blocks.items()):
        x, y, z = p
        haut, bas = blocks.get((x, y + 1, z)), blocks.get((x, y - 1, z))
        if "lantern[hanging=true" in st and not haut:
            fautes.append(("lanterne sans plafond", p, st))
        if any(d in st for d in DESSOUS) and not bas:
            fautes.append(("sans support", p, st))
    for m in markers:
        nom, p = m["bloc"].split(":")[-1], (m["x"], m["y"], m["z"])
        x, y, z = p
        dedans = blocks.get(p)
        if dedans and "lodestone" not in dedans and "pressure_plate" not in dedans and "jukebox" not in dedans and "deepslate_bricks" not in dedans:
            fautes.append(("repère dans un bloc", p, nom + " / " + dedans))
        if nom in MURAUX:
            dx, dz = g.FACE[m.get("facing", "north")]
            mur = blocks.get((x - dx, y, z - dz))
            if not g.is_solid(mur) or "pane" in mur or "glass" in mur:
                fautes.append(("panneau sans mur", p, nom + " / " + str(mur)))
            if blocks.get((x + dx, y, z + dz)):
                fautes.append(("panneau bouché", p, nom + " / " + blocks[(x + dx, y, z + dz)]))
        if nom in AU_SOL and not blocks.get((x, y - 1, z)):
            fautes.append(("repère en l'air", p, nom))
    return fautes


if __name__ == "__main__":
    b, m = g.build()
    f = verifier(b, m)
    for ligne in f[:200]:
        print(*ligne)
    print(len(f), "défaut(s)")
    sys.exit(1 if f else 0)
