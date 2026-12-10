"""Régénère les visuels et structures de M17 puis les copie dans src/main/resources.

Usage : py art/modeles/cite/integrer.py   (PIL et numpy ; aucune planche n'est écrite)
"""
import shutil
import sys
from pathlib import Path

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
RESOURCES = HERE.parents[2] / "src/main/resources"
ASSETS = RESOURCES / "assets/skyzer_beyond"

import generer  # noqa: E402
import structures  # noqa: E402


def copier(dossier, vers):
    for source in sorted(dossier.rglob("*")):
        if source.is_file():
            cible = vers / source.relative_to(dossier)
            cible.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, cible)


def main():
    generer.exporter_creatures()
    generer.exporter_textures()
    generer.exporter_donnees()
    structures.exporter(HERE)
    for dossier in ("geo", "animations", "textures", "schem"):
        copier(HERE / dossier, ASSETS / dossier)
    copier(HERE / "a_integrer", RESOURCES)


if __name__ == "__main__":
    main()
