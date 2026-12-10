"""Écrit modèles GeckoLib, textures et animations sous art/modeles/entites/, vérifie, compose les planches.

Usage : py art/modeles/entites/generer.py [dossier_des_planches]
Rien n'est écrit sous src/ : les chemins reprennent ceux des assets pour une intégration par simple copie.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

import commun  # noqa: F401  (ajoute art/planches/m14 au chemin)
import boites
import convertir as m14c
m14g = commun.charger("generer_m14", commun.M14 / "generer.py")
import gardiens
import sentinelles
import spawn

HERE = Path(__file__).resolve().parent
SRC = HERE.parents[2] / "src/main/resources/assets/skyzer_beyond"
PLANCHES = HERE.parents[2] / "videos/planches_v2"

MODELES = {
    "guardian_seve": gardiens.seve, "guardian_engrenage": gardiens.engrenage, "guardian_etoiles": gardiens.etoiles,
    "star_bolt": gardiens.trait, "sentinel_warden": sentinelles.gardienne,
    "sentinel_sapcaster": sentinelles.lanceuse, "sentinel_drone": sentinelles.drone,
    "sentinel_colossus": sentinelles.colosse, "sentinelle": spawn.sentinelle, "aubergiste": spawn.aubergiste,
}


# ------------------------------------------------------------------ export

def export(name):
    model = MODELES[name]()
    parts = {}
    for bone, (parent, pivot) in model.bones.items():
        parts[bone] = m14c.bone(parent, pivot, [i for i, c in enumerate(model.cubes) if c[4] == bone])
    for i, c in enumerate(model.cubes):
        if c[4] == "root":      # les boîtes fixes restent sur la racine
            model.cubes[i] = c[:4] + (None,)
    m14c.MODELS[name] = lambda: model
    m14c.PARTS[name] = parts
    geo, base, mask = m14c.convert(name)
    for sub in ("geo/entity", "textures/entity", "animations/entity"):
        (HERE / sub).mkdir(parents=True, exist_ok=True)
    (HERE / f"geo/entity/{name}.geo.json").write_text(json.dumps(geo, separators=(",", ":")) + "\n",
                                                      encoding="utf-8", newline="\n")
    Image.fromarray(base, "RGBA").save(HERE / f"textures/entity/{name}.png", optimize=True)
    if mask[..., 3].any():
        Image.fromarray(mask, "RGBA").save(HERE / f"textures/entity/{name}_glowmask.png", optimize=True)
    anim = animations(name, {b["name"] for b in geo["minecraft:geometry"][0]["bones"]})
    (HERE / f"animations/entity/{name}.animation.json").write_text(
        json.dumps(anim, separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
    return geo, base, mask


def animations(name, bones):
    """Les animations du jeu (mêmes noms, mêmes os), complétées pour les os ajoutés."""
    data = json.loads((SRC / f"animations/entity/{name}.animation.json").read_text(encoding="utf-8"))
    a = data["animations"]
    if name == "guardian_seve":
        a["idle"]["bones"]["lianes"] = {"rotation": {"0.0": [0, 0, 0], "1.5": [2.5, 0, 0], "3.0": [0, 0, 0]}}
        a["walk"]["bones"]["lianes"] = {"rotation": {"0.0": [4, 0, 0], "0.6": [-4, 0, 0], "1.2": [4, 0, 0]}}
    if name == "star_bolt":
        a["idle"]["bones"] = {"etoile": {"rotation": {"0.00": [0, 0, 0], "1.00": [0, 360, 0]}}}
    for key, spec in a.items():
        missing = set(spec.get("bones", {})) - bones
        assert not missing, (name, key, "os absents du modèle", missing)
    return data


def verify(name, model, base, mask):
    """Le fichier GeckoLib, recuit, doit redonner l'image du modèle."""
    geo = json.loads((HERE / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))
    faces = [(p, n, t, (g >= m14c.GLOW_MIN).astype(np.float32)) for p, n, t, g in boites.build_faces(model)]
    game = m14c.baked_faces(geo, (base, mask))
    worst = 0.0
    for yaw, pitch in ((0, 5), (-38, 20), (90, 0), (180, 15)):
        lo, hi = boites.projected_bounds(faces, yaw, pitch)
        center = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
        scale = 360 / max(hi[0] - lo[0], hi[1] - lo[1])
        a, _ = boites.render(faces, yaw, pitch, scale, 400, 400, center)
        b, _ = boites.render(game, yaw, pitch, scale, 400, 400, center)
        diff = np.abs(np.asarray(a, np.float32) - np.asarray(b, np.float32))
        worst = max(worst, float((diff.max(2) > 40).mean()))
    return worst


# ------------------------------------------------------------------ planches

W = 1600


def carte(canvas, glowmap, spec, x, y, w, h):
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle([x, y, x + w, y + h], 16, outline=m14g.BORD, width=2)
    pied = spec.get("pied", 132)
    vh = h - 96 - pied
    canvas.paste(m14g.degrade(w - 20, vh, (17, 26, 49), (30, 43, 72)), (x + 10, y + 96))
    d = ImageDraw.Draw(canvas)
    accent = spec["accent"]
    d.polygon([(x, y + 24), (x + 12, y + 12), (x + 24, y + 24), (x + 12, y + 36)], fill=accent)
    d.text((x + 34, y + 12), spec["nom"], font=m14g.titre(36), fill=boites.TEXTE)
    fb = m14g.texte(19, True)
    tw = d.textlength(spec["categorie"], font=fb)
    d.rounded_rectangle([x + w - tw - 38, y + 18, x + w - 14, y + 52], 17, outline=accent, width=2)
    d.text((x + w - 26, y + 35), spec["categorie"], font=fb, fill=accent, anchor="rm")
    model = MODELES[spec["modele"]]()
    faces = boites.build_faces(model)
    sx, sy, sz = boites.size_blocks(faces)
    if spec.get("taille", True):
        d.text((x + 34, y + 60), f"Taille : {m14g.nombre(sx)} large × {m14g.nombre(sy)} haut × {m14g.nombre(sz)} long (blocs)",
           font=m14g.texte(21, True), fill=boites.AURORE)

    inner = w - 20
    total = sum(v[3] for v in spec["vues"])
    # même échelle pour toutes les vues d'une carte
    scale = min(min(inner * v[3] / total * .94 / (hi[0] - lo[0]), (vh - 52) * .94 / (hi[1] - lo[1]))
                for v in spec["vues"] for lo, hi in [boites.projected_bounds(faces, v[1], v[2])])
    cx = x + 10
    for label, yaw, pitch, part in spec["vues"]:
        vw = int(inner * part / total)
        m14g.coller(canvas, glowmap, m14g.creature(faces, yaw, pitch, vw, vh - 36, scale=scale,
                                                   floating=spec.get("vole", False)), (cx, y + 100))
        d = ImageDraw.Draw(canvas)
        d.text((cx + vw / 2, y + 96 + vh - 10), label, font=m14g.texte(19), fill=m14g.GRIS, anchor="ms")
        cx += vw

    ty = y + 96 + vh + 14
    d.text((x + 22, ty - 4), spec.get("titre_role", "Rôle"), font=m14g.texte(22, True), fill=boites.AUBE)
    f = m14g.texte(21)
    echelle = spec.get("echelle", True)
    lg = m14g.lignes(d, spec["role"], f, w - 44 - (240 if echelle else 0))
    assert 30 + len(lg) * 27 <= pied - 8, (spec["nom"], len(lg))
    for i, line in enumerate(lg):
        d.text((x + 22, ty + 26 + i * 27), line, font=f, fill=boites.TEXTE)
    if echelle:
        m14g.echelle(canvas, faces, x + w - 14, y + h - 6, spec.get("profil", 0))


def planche(out, nom, sous_titre, cartes, height):
    canvas = m14g.degrade(W, height, (7, 10, 20), boites.NUIT).convert("RGBA")
    glowmap = Image.new("RGB", (W, height))
    d = ImageDraw.Draw(canvas)
    d.text((28, 18), "SKYZER ADVENTURE BEYOND", font=m14g.titre(42, 800), fill=boites.TEXTE)
    d.text((30, 76), sous_titre, font=m14g.texte(24), fill=m14g.GRIS)
    d.text((W - 28, 44), "PROPOSITION À VALIDER — rien n'est intégré au jeu", font=m14g.texte(22, True),
           fill=boites.AUBE, anchor="rm")
    for i in range(W - 56):
        t = i / (W - 57)
        d.line([(28 + i, 114), (28 + i, 117)],
               fill=tuple(int(boites.AUBE[k] + (boites.AURORE[k] - boites.AUBE[k]) * t) for k in range(3)))
    for spec, box in cartes:
        carte(canvas, glowmap, spec, *box)
    path = out / nom
    m14g.lueur(canvas, glowmap).save(path, optimize=True)
    print(path, path.stat().st_size // 1024, "Ko")


def vues3(yaw=-38, pitch=18, dos=150):
    return [("de face", 0, 5, 1), ("de trois quarts", yaw, pitch, 1.1), ("de dos", dos, 14, 1)]


G, E, S, R = boites.AURORE, boites.AUBE, boites.TEXTE, boites.RUPTURE

GARDIENS = [
    dict(nom="Vélarbre, Gardien de la Sève", categorie="GARDIEN · ACTE I", accent=G, modele="guardian_seve",
         vues=vues3(), pied=150,
         role="Colosse d'écorce vivante : cœur de Sève en cage de racines, masque de bois blanc sous une ramure "
              "en fleurs, griffes et lianes. Frappe, racines, régénération ; trois phases."),
    dict(nom="Forgeaxe, Gardien de l'Engrenage", categorie="GARDIEN · ACTE II", accent=E, modele="guardian_engrenage",
         vues=vues3(34, 16, 208), pied=150,
         role="Forge ambulante : foyer grillagé, cheminées, grand engrenage qui tourne dans le dos. Hache de forge "
              "au fil incandescent à droite, marteau-pilon à gauche."),
    dict(nom="Astréon, Gardien des Étoiles", categorie="GARDIEN · ACTE III", accent=(164, 148, 255),
         modele="guardian_etoiles", vues=vues3(-34, 12), pied=150, vole=True,
         role="Être céleste sans jambes : traîne de comète, masque de porcelaine, étoile à quatre branches sur le "
              "torse et grand halo en orbite. Tire des traits stellaires entre des éclats tournants."),
]
TRAIT = dict(nom="Trait stellaire", categorie="PROJECTILE", accent=(164, 148, 255), modele="star_bolt", vole=True,
             vues=[("de face", 0, 8, 1), ("de trois quarts", -36, 24, 1), ("de côté", 90, 8, 1)], pied=90,
             echelle=False, titre_role="Rôle",
             role="Projectile d'Astréon : étoile à six branches qui tournoie et brille dans la nuit.")

SENTINELLES = [
    dict(nom="Sentinelle gardienne", categorie="MÊLÉE", accent=G, modele="sentinel_warden", profil=90, pied=150,
         vues=[("de face", 0, 5, 1), ("de trois quarts", -34, 16, 1.1)],
         role="Pierre taillée et bronze : heaume à visière en T, pavois frappé de l'orbite, lance-masse. "
              "Dort dans les Ruines tant qu'on ne pille pas."),
    dict(nom="Sentinelle à Sève", categorie="TIREUSE", accent=G, modele="sentinel_sapcaster", profil=90, pied=150,
         vues=[("de face", 0, 5, 1), ("de trois quarts", 40, 14, 1.1), ("de dos", 145, 14, .9)],
         role="Longue et nerveuse : œil unique, réservoir de Sève dans le dos, canon à anneaux au bras gauche "
              "qui se charge avant de tirer."),
    dict(nom="Drone sentinelle", categorie="ESSAIM · VOL", accent=G, modele="sentinel_drone", vole=True, pied=150,
         vues=[("de face", 0, 14, 1.15), ("de trois quarts", -34, 28, 1)],
         role="Petite lentille volante à ailes de cristal ; vient en essaim et pique sur sa proie."),
    dict(nom="Colosse sentinelle", categorie="RARE", accent=E, modele="sentinel_colossus", pied=150,
         vues=[("de face", 0, 5, 1), ("de trois quarts", -34, 14, 1.05)],
         role="Un morceau de ruine qui se relève : colonnes et mousse sur le dos, emblème au torse, poing-ancre "
              "et lame de balayage."),
]

GEANTE = dict(nom="Sentinelle du spawn", categorie="VEILLE · INVULNÉRABLE", accent=G, modele="sentinelle", profil=0,
              vues=[("de face", 0, 3, 1.15), ("de trois quarts", -34, 8, 1)], pied=170,
              role="Dix blocs de haut aux portes de la cité : les mains sur son espadon, un œil d'aube qui suit les "
                   "joueurs, l'orbite skyzéenne derrière les épaules. Repousse les monstres.")
DOS_GEANTE = dict(nom="De dos", categorie="DÉTAIL", accent=G, modele="sentinelle", echelle=False, pied=96, taille=False,
                  vues=[("de dos", 160, 8, 1)], role="Runes dorsales et orbite complète.")
AUB = dict(nom="Aubergiste", categorie="PNJ · TAVERNE", accent=E, modele="aubergiste", pied=150,
           vues=[("de face", 0, 5, 1), ("de trois quarts", -34, 14, 1), ("de côté", 82, 8, 1)],
           role="Un Éveillé roux et jovial : bandeau d'aurore, tablier, torchon sur l'épaule, chope à la main (elle "
                "monte quand il sert).")


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else PLANCHES
    out.mkdir(parents=True, exist_ok=True)
    for name in MODELES:
        geo, base, mask = export(name)
        w = verify(name, MODELES[name](), base, mask)
        print(f"{name:20s} atlas {base.shape[1]}x{base.shape[0]}  écart de cuisson {w:.3%}")
        assert w < .006, (name, w)
    if "--sans-planches" in sys.argv:
        return
    cartes = [(s, (28, 134 + i * 684, 1544, 668)) for i, s in enumerate(GARDIENS)]
    cartes.append((TRAIT, (28, 134 + 3 * 684, 1544, 420)))
    planche(out, "entites_1_gardiens.png", "Les trois Gardiens de la Rupture et le trait stellaire", cartes,
            134 + 3 * 684 + 436)
    cartes = [(SENTINELLES[0], (28, 134, 700, 720)), (SENTINELLES[1], (744, 134, 828, 720)),
              (SENTINELLES[2], (28, 870, 700, 720)), (SENTINELLES[3], (744, 870, 828, 720))]
    planche(out, "entites_2_sentinelles.png", "Les quatre Sentinelles des Ruines", cartes, 1606)
    cartes = [(GEANTE, (28, 134, 1096, 1240)), (DOS_GEANTE, (1140, 134, 432, 1240)),
              (AUB, (28, 1390, 1544, 720))]
    planche(out, "entites_3_spawn.png", "Le spawn : la grande Sentinelle et l'Aubergiste", cartes, 2126)


if __name__ == "__main__":
    main()
