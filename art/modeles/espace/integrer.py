"""Régénère les visuels et structures de M16 puis les copie dans src/main/resources.

Usage : py art/modeles/espace/integrer.py   (PIL et numpy)
"""
import shutil
import sys
from pathlib import Path

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
ASSETS = HERE.parents[2] / "src/main/resources/assets/skyzer_beyond"

import generer  # noqa: E402
import structures  # noqa: E402


def destination(rel):
    """Chemin dans les ressources d'un fichier de cette chaîne."""
    parts = rel.parts
    if parts[0] == "schem":
        return ASSETS / "schem/moon" / rel.name
    if parts[:2] == ("textures", "entity") and rel.name.startswith("tier_5_rocket"):
        return ASSETS / "textures/entity/rocket" / rel.name
    return ASSETS / rel


def main():
    generer.exporter()
    structures.exporter(HERE)
    for dossier in ("geo", "animations", "textures", "schem"):
        for source in sorted((HERE / dossier).rglob("*")):
            if source.is_file():
                cible = destination(source.relative_to(HERE))
                cible.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(source, cible)


if __name__ == "__main__":
    main()
