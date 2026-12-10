"""Blockstates modifiés, icônes d'objet des bourgeons, Messager (boîtes et textures), manifeste pour Blockbench."""
import json

import numpy as np
from PIL import Image

import rendu
from base import NS, SORTIE, write_json
from commun import (ACIER_M, ARETE, COQUE, COQUE_P, L_AUBE, L_AURORE, LAITON_M, NOIR, colis, lumiere)
from commun import AURORE, TEXTE, ETOFFE_AUBE

BOURGEONS = ("small_sap_bud", "medium_sap_bud", "large_sap_bud", "sap_crystal_cluster")
OEIL = lumiere(AURORE, "oeil_messager")
PUPILLE = lumiere(TEXTE, "pupille_messager", core=False)

# (nom, groupe, from, to, matière) — repère Blockbench : y vers le haut, sol à 0, avant = -z
MESSAGER_PIVOTS = {"body": (0, 4, 0), "rotor_left": (6, 11, 0), "rotor_right": (-6, 11, 0)}


def messager():
    c = [("coque", "body", (-3, 4, -3), (3, 10, 3), COQUE_P),
         ("calotte", "body", (-1, 10, -2), (1, 11, 2), LAITON_M),
         ("visiere", "body", (-2, 5, -4), (2, 9, -3), NOIR),
         ("oeil", "body", (-1, 6, -5), (1, 8, -4), OEIL),
         ("reflet", "body", (0, 7, -6), (1, 8, -5), PUPILLE),
         ("antenne", "body", (0, 11, 1), (1, 14, 2), ACIER_M),
         ("balise", "body", (-.5, 14, .5), (1.5, 16, 2.5), L_AUBE),
         ("derive", "body", (0, 6, 3), (1, 10, 5), ETOFFE_AUBE),
         ("colis", "body", (-2, -1, -2), (3, 4, 3), colis(band=AURORE))]
    for s, n in ((-1, "g"), (1, "d")):
        def x(a, b):
            return (min(a * s, b * s), max(a * s, b * s))
        for nom, xs, ys, zs, m in (("bras", (3, 5), (9, 10), (0, 1), ARETE), ("moyeu", (5, 7), (8, 10), (-1, 1), ACIER_M),
                                   ("tuyere", (3, 4), (5, 8), (-1, 2), COQUE), ("feu", (4, 5), (6, 7), (-1, 2), L_AURORE),
                                   ("pince", (3, 4), (1, 5), (0, 1), ACIER_M)):
            x1, x2 = x(*xs)
            c.append((f"{nom}_{n}", "body", (x1, ys[0], zs[0]), (x2, ys[1], zs[1]), m))
        # arceau de protection sous le rotor
        for nom, xs, zs in (("avant", (1.5, 10.5), (-5, -4)), ("arriere", (1.5, 10.5), (4, 5)),
                            ("flanc", (10.5, 11.5), (-4, 4))):
            x1, x2 = x(*xs)
            c.append((f"arceau_{nom}_{n}", "body", (x1, 10, zs[0]), (x2, 11, zs[1]), ARETE))
    for group in ("rotor_left", "rotor_right"):
        px = MESSAGER_PIVOTS[group][0]
        c += [(f"{group}_mat", group, (px - .5, 10, -.5), (px + .5, 11, .5), ACIER_M),
              (f"{group}_pale_a", group, (px - 4, 11, -.5), (px + 4, 12, .5), lumiere((150, 240, 226), "pale", core=False)),
              (f"{group}_pale_b", group, (px - .5, 11, -4), (px + .5, 12, 4), lumiere((150, 240, 226), "pale", core=False)),
              (f"{group}_moyeu", group, (px - 1, 11.5, -1), (px + 1, 12.5, 1), L_AUBE)]
    return c


def box_uv_regions(u, v, w, h, d):
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "east": (u, v + d, d, h), "north": (u + d, v + d, w, h),
            "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def export_messager():
    """Atlas 64 x 64 en UV « boîte », masque lumineux, et description des boîtes pour Blockbench."""
    cubes = messager()
    sheet = np.zeros((64, 64, 4), np.uint8)
    glow = np.zeros((64, 64, 4), np.uint8)
    out, x, y, row, seen = [], 0, 0, 0, {}
    for nom, group, p1, p2, mat in sorted(cubes, key=lambda c: (-(c[3][1] - c[2][1] + c[3][2] - c[2][2]), c[0])):
        w, h, d = (int(round(p2[i] - p1[i])) for i in range(3))
        assert min(w, h, d) >= 1, nom
        key = (w, h, d, mat.name)
        if key not in seen:
            bw, bh = 2 * (w + d), d + h
            if x + bw > 64:
                x, y, row = 0, y + row, 0
            assert y + bh <= 64, "atlas du Messager plein"
            seen[key] = (x, y)
            for face, (fx, fy, fw, fh) in box_uv_regions(x, y, w, h, d).items():
                img = mat.paint(face, fw, fh, 0, 0)
                sheet[fy:fy + fh, fx:fx + fw] = img
                if mat.glow:
                    glow[fy:fy + fh, fx:fx + fw] = img
            x += bw
            row = max(row, bh)
        out.append({"name": nom, "group": group, "from": list(p1), "to": list(p2), "uv": list(seen[key]),
                    "glow": mat.glow})
    tex = SORTIE / "textures/entity"
    tex.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet, "RGBA").save(tex / "messenger.png", optimize=True)
    Image.fromarray(glow, "RGBA").save(tex / "messenger_glowmask.png", optimize=True)
    return out


def faces_messager(cubes):
    """Faces du Messager pour le rendu, lues dans les PNG écrits (face avant = nord)."""
    from base import corners
    tex = np.array(Image.open(SORTIE / "textures/entity/messenger.png").convert("RGBA")).astype(np.float32)
    out = []
    for c in cubes:
        w, h, d = (int(round(c["to"][i] - c["from"][i])) for i in range(3))
        for face, (fx, fy, fw, fh) in box_uv_regions(*c["uv"], w, h, d).items():
            pts = np.array(corners(c["from"], c["to"], face), float) + (8, 0, 8)
            out.append((pts, tex[fy:fy + fh, fx:fx + fw], c["glow"]))
    return out


def blockstates():
    facing = None
    write_json(SORTIE / "blockstates/pylone.json", {"variants": {
        "mood=calm": {"model": f"{NS}:block/pylone"},
        "mood=imminent": {"model": f"{NS}:block/pylone_imminent"},
        "mood=running": {"model": f"{NS}:block/pylone_running"}}})
    write_json(SORTIE / "blockstates/arche_voyage.json", {"variants": {
        "core=true": {"model": f"{NS}:block/arche_voyage_coeur"},
        "core=false": {"model": f"{NS}:block/arche_voyage"}}})
    return facing


def icones():
    """Icônes 16 x 16 des cristaux de Sève : la vue de face du modèle, cernée d'un contour."""
    tex = SORTIE / "textures/item"
    tex.mkdir(parents=True, exist_ok=True)
    for name in BOURGEONS:
        faces = rendu.faces_of(name)
        img, _ = rendu.render(faces, 180, 0, 1.0, 16, 16, (-8, 8 if name != "small_sap_bud" else 5.5))
        a = np.array(img).astype(np.uint8)
        solid = a[..., 3] > 127
        a[..., 3] = np.where(solid, 255, 0)
        p = np.pad(solid, 1)
        ring = (p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]) & ~solid
        a[ring] = (14, 52, 62, 255)
        Image.fromarray(a, "RGBA").save(tex / f"{name}.png", optimize=True)
        write_json(SORTIE / f"models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{name}"}})


def manifeste_autel(bloc):
    """Cubes de l'Autel rangés par os (socle, cristal, eclats), UV en pixels de l'atlas 64 : repris par Blockbench."""
    cubes = []
    for group, el in bloc.exported:
        a, b = el["from"], el["to"]
        cube = {"group": group, "from": [a[0] - 8, a[1], a[2] - 8], "to": [b[0] - 8, b[1], b[2] - 8],
                "glow": [d for d, f in el["faces"].items() if "forge_data" in el or "forge_data" in f],
                "faces": {d: [v * 4 for v in f["uv"]] for d, f in el["faces"].items()}}
        rot = el.get("rotation")
        if rot:
            angles = [0, 0, 0]
            angles["xyz".index(rot["axis"])] = rot["angle"]
            o = rot["origin"]
            cube["rotation"], cube["origin"] = angles, [o[0] - 8, o[1], o[2] - 8]
        cubes.append(cube)
    atlas = np.array(Image.open(SORTIE / "textures/block/autel_recompenses.png").convert("RGBA"))
    glow = np.zeros_like(atlas)
    for c in cubes:
        for d in c["glow"]:
            u1, v1, u2, v2 = (int(round(v)) for v in c["faces"][d])
            glow[v1:v2, u1:u2] = atlas[v1:v2, u1:u2]
    Image.fromarray(glow, "RGBA").save(SORTIE / "textures/block/autel_recompenses_glowmask.png", optimize=True)
    manifest = SORTIE / "bbmodel/manifeste_autel.json"
    manifest.parent.mkdir(parents=True, exist_ok=True)
    manifest.write_text(json.dumps(cubes, indent=1), encoding="utf-8")


def main():
    blockstates()
    icones()
    cubes = export_messager()
    manifest = SORTIE / "bbmodel/manifeste_messager.json"
    manifest.parent.mkdir(parents=True, exist_ok=True)
    manifest.write_text(json.dumps({"pivots": MESSAGER_PIVOTS, "cubes": cubes}, indent=1), encoding="utf-8")
