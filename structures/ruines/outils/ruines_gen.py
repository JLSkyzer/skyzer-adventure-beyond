"""Générateur des Ruines skyzéennes (M13) : trois familles, des .schem Sponge v2 et leurs aperçus 3D.

Usage : python -I ruines_gen.py <dossier schem> [<assets_blocs> <dossier aperçus>]

Les .schem ne contiennent aucun asset d'un autre mod (seulement des identifiants de blocs) ; les aperçus HTML et GLB,
eux, embarquent les textures du pack : jamais commités.

Repères du générateur : x, z centrés sur l'ancre, y = 0 = couche du sol (elle remplace la surface du terrain).
Constructions : ruines_seve.py, ruines_engrenage.py, ruines_etoiles.py ; primitives et contrôles : ruines_base.py.
"""
import base64
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(HERE, "..", "..", "outils_communs")))
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True
import rendu_lib  # noqa: E402
import ruines_engrenage  # noqa: E402
import ruines_etoiles  # noqa: E402
import ruines_seve  # noqa: E402


def all_builds():
    return ruines_seve.builds() + ruines_engrenage.builds() + ruines_etoiles.builds()


def schem_path(root, b):
    rank = b.nom.rsplit("_", 1)[1]
    return os.path.join(root, b.family, f"{b.size}_{rank}.schem")


def write_preview(b, assets, out, template):
    glb = os.path.join(out, b.nom + ".glb")
    faces, textures = rendu_lib.write_glb(glb, b.blocks, assets)
    reperes = []
    for m in b.markers:
        x, y, z = m["pos"]
        note = ", ".join(f"{k} = {v}" for k, v in m["data"].items())
        reperes.append(dict(bloc=m["type"] + (":" + m["data"]["kind"] if "kind" in m["data"] else ""),
                            x=x, y=y, z=z, note=note))
    with open(glb, "rb") as f:
        data = base64.b64encode(f.read()).decode()
    title = f"Ruine {b.family} ({b.size}) - {b.nom}"
    html = (template.replace("__GLB__", data).replace("__REPERES__", json.dumps(reperes, ensure_ascii=False))
            .replace("Aperçu du spawn — Le Seuil des Éveillés", title)
            .replace("<h1>Le Seuil des Éveillés</h1>", f"<h1>{title}</h1>")
            .replace("Spawn de l'overworld — 133 × 133 blocs, textures réelles du pack", "Textures réelles du pack")
            .replace("Chargement du spawn…", "Chargement de la Ruine…"))
    top = max(k[1] for k in b.blocks)
    low = min(k[1] for k in b.blocks)
    html = html.replace('min="-6" max="48" value="48"', f'min="{low}" max="{top}" value="{top}"') \
        .replace("v >= 48", f"v >= {top}")
    with open(os.path.join(out, b.nom + ".html"), "w", encoding="utf-8") as f:
        f.write(html)
    return faces


def main(argv):
    root = argv[0]
    assets = argv[1] if len(argv) > 2 else None
    out = argv[2] if len(argv) > 2 else None
    template = None
    if out:
        os.makedirs(out, exist_ok=True)
        with open(os.path.join(HERE, "..", "..", "spawn", "outils", "viewer_template.html"), encoding="utf-8") as f:
            template = f.read()
    builds = all_builds()
    problems = [f"{b.nom} : {p}" for b in builds for p in b.check()]
    if problems:
        print("\n".join(problems))
        raise SystemExit("contrôles en échec : aucun fichier écrit")
    reperes = {}
    for b in builds:
        path = schem_path(root, b)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        info = rendu_lib.write_schem(path, b.blocks, air_rule=b.air_rule,
                                     metadata={"Nom": b.nom, "SkyzerTerrain": b.terrain}, markers=b.markers)
        reperes[b.nom] = dict(taille=info["taille"], origine=info["origine"],
                              reperes=[dict(type=m["type"], pos=list(m["pos"]), data=m["data"]) for m in b.markers])
        line = f"{b.nom}: taille {info['taille']} origine {info['origine']}"
        if out:
            line += f" faces {write_preview(b, assets, out, template)}"
        print(line)
    with open(os.path.join(HERE, "..", "reperes_ruines.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(reperes, f, ensure_ascii=False, indent=1)
        f.write("\n")


if __name__ == "__main__":
    main(sys.argv[1:])
