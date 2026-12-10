"""Écrit le .schem (Sponge v2) et un GLB texturé d'une structure (le spawn par défaut).

Usage : python -I rendu.py <assets_blocs> <dossier sortie> [--gen <module> --nom <nom>]

Un générateur expose build() -> (blocs, repères) et peut exposer air_rule(x, y, z). Sans air_rule, le spawn garde sa
règle : air au-dessus du sol dans l'emprise, structure_void ailleurs.
"""
import importlib
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.normpath(os.path.join(HERE, "..", "..", "outils_communs")))
import rendu_lib  # noqa: E402


def main(argv):
    args = list(argv)
    gen_name, nom = "spawn_gen", "spawn_seuil_des_eveilles"
    if "--gen" in args:
        i = args.index("--gen")
        gen_name = args[i + 1]
        del args[i:i + 2]
    if "--nom" in args:
        i = args.index("--nom")
        nom = args[i + 1]
        del args[i:i + 2]
    assets, out = args[0], args[1]
    os.makedirs(out, exist_ok=True)
    gen = importlib.import_module(gen_name)
    blocks, markers = gen.build()
    if gen_name == "spawn_gen":
        r_in = gen.R_WALL + gen.WALL_T + 5

        def air_rule(x, y, z):
            return y >= 1 and gen.in_oct(x, z, r_in)

        schem_markers = None
    else:
        air_rule = getattr(gen, "air_rule", None)
        schem_markers = markers
    info = rendu_lib.write_schem(os.path.join(out, nom + ".schem"), blocks, air_rule=air_rule,
                                 metadata={"Nom": nom}, markers=schem_markers)
    print("schem :", info)
    glb = os.path.join(out, nom.split("_")[0] + ".glb")
    faces, textures = rendu_lib.write_glb(glb, blocks, assets, os.path.join(out, "atlas.png"))
    print("faces :", faces, "textures :", textures)
    if gen_name == "spawn_gen":
        with open(os.path.join(out, "reperes.json"), "w", encoding="utf-8") as f:
            json.dump(markers, f, ensure_ascii=False, indent=1)
    print("glb Mo :", round(os.path.getsize(glb) / 1e6, 1))


if __name__ == "__main__":
    main(sys.argv[1:])
