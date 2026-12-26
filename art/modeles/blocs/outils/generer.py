"""Exporte modèles, textures, blockstates et fichiers associés sous art/modeles/blocs/ (aucun fichier de src/ modifié).

Usage : python art/modeles/blocs/outils/generer.py
"""
import sys

sys.dont_write_bytecode = True

import mod_domaine  # noqa: E402
import mod_matiere  # noqa: E402
import mod_reseau  # noqa: E402
import mod_spawn  # noqa: E402
import annexes  # noqa: E402
from base import SORTIE, export_bloc  # noqa: E402

TOUS = mod_reseau.MODELES + mod_spawn.MODELES + mod_matiere.MODELES + mod_domaine.MODELES


def main():
    for old in (SORTIE / "textures/block").glob("*.png"):
        old.unlink()
    for fn in TOUS:
        bloc = fn()
        model = export_bloc(bloc, 64 if bloc.name == "autel_recompenses" else None)
        n = len([k for k in model["textures"] if k != "particle"])
        if bloc.name == "autel_recompenses":
            annexes.manifeste_autel(bloc)
        print(f"{bloc.name:28s} {len(model['elements']):3d} elements  {n} texture(s)")
    annexes.main()


if __name__ == "__main__":
    main()
