"""Exporte les visuels de M16 sous art/modeles/espace/ et compose les planches à valider.

Usage : py art/modeles/espace/generer.py [dossier_des_planches]   (PIL et numpy ; aucun fichier de src/ modifié)
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
ENTITES = HERE.parent / "entites"
sys.path.insert(0, str(ENTITES))
sys.path.insert(0, str(HERE))

import commun  # noqa: E402
import boites  # noqa: E402
import formes as modeles  # noqa: E402
import pixels  # noqa: E402
import structures  # noqa: E402
import tenue  # noqa: E402

eg = commun.charger("eg", ENTITES / "generer.py")
m14g, m14c = eg.m14g, eg.m14c
W = 1600
SORTIE = Path("D:/Mods Minecraft/skyzer_adventure_beyond/videos/planches_m16")

AURORE, AUBE, TEXTE, VIOLET, OMBRE = boites.AURORE, boites.AUBE, boites.TEXTE, modeles.VIOLET, (164, 140, 255)

EXPORTS = {"regolith_grazer": modeles.brouteur, "crater_skimmer": modeles.rasecratere,
           "umbral_stalker": modeles.rodeur, "fusionite_meteor": modeles.meteore,
           "tier_5_rocket": modeles.fusee, "parachute": modeles.parachute}


def cle(values):
    return {f"{t:.2f}": v for t, v in values}


def boucle(duree, **os_):
    return {"loop": True, "animation_length": duree, "bones": os_}


def balance(duree, axe, amp, dec=1):
    v = lambda k: [k if i == axe else 0 for i in range(3)]
    return {"rotation": cle([(0, v(amp * dec)), (duree / 2, v(-amp * dec)), (duree, v(amp * dec))])}


ANIMATIONS = {
    "regolith_grazer": {
        "idle": boucle(3.0, head={"rotation": cle([(0, [0, 0, 0]), (1.5, [7, 0, 0]), (3, [0, 0, 0])])},
                       toison={"scale": cle([(0, [1, 1, 1]), (1.5, [1.03, 1.04, 1.02]), (3, [1, 1, 1])])}),
        "walk": boucle(1.0, leg_a=balance(1.0, 0, 28), leg_d=balance(1.0, 0, 28), leg_b=balance(1.0, 0, 28, -1),
                       leg_c=balance(1.0, 0, 28, -1),
                       toison={"position": cle([(0, [0, 0, 0]), (.25, [0, .8, 0]), (.5, [0, 0, 0]),
                                                (.75, [0, .8, 0]), (1, [0, 0, 0])])})},
    "crater_skimmer": {
        "idle": boucle(2.0, wing_a=balance(2.0, 2, 4), wing_b=balance(2.0, 2, 4, -1), head=balance(2.0, 1, 6)),
        "walk": boucle(.6, wing_a=balance(.6, 2, 18), wing_b=balance(.6, 2, 18, -1), leg_a=balance(.6, 0, 22),
                       leg_b=balance(.6, 0, 22))},
    "umbral_stalker": {
        "idle": boucle(2.4, arm_a=balance(2.4, 0, 6), arm_b=balance(2.4, 0, 6, -1),
                       head=balance(2.4, 2, 5)),
        "walk": boucle(1.0, leg_a=balance(1.0, 0, 30), leg_b=balance(1.0, 0, 30, -1), arm_a=balance(1.0, 0, 20, -1),
                       arm_b=balance(1.0, 0, 20))},
}


def exporter():
    for sub in ("geo/entity", "textures/entity", "animations/entity", "textures/item", "textures/block",
                "textures/environment", "textures/models/armor", "textures/gui", "schem"):
        (HERE / sub).mkdir(parents=True, exist_ok=True)
    for name, fabrique in {**EXPORTS, "space_gear": lambda: tenue.equipement(False)}.items():
        model = fabrique()
        parts = {}
        for bone, (parent, pivot) in model.bones.items():
            parts[bone] = m14c.bone(parent, pivot, [i for i, c in enumerate(model.cubes) if c[4] == bone])
        for i, c in enumerate(model.cubes):
            if c[4] == "root":
                model.cubes[i] = c[:4] + (None,)
        m14c.MODELS[name] = lambda: model
        m14c.PARTS[name] = parts
        geo, base, mask = m14c.convert(name)
        (HERE / f"geo/entity/{name}.geo.json").write_text(json.dumps(geo, separators=(",", ":")) + "\n",
                                                          encoding="utf-8", newline="\n")
        Image.fromarray(base, "RGBA").save(HERE / f"textures/entity/{name}.png", optimize=True)
        if mask[..., 3].any():
            Image.fromarray(mask, "RGBA").save(HERE / f"textures/entity/{name}_glowmask.png", optimize=True)
        if name in ANIMATIONS:
            bones = {b["name"] for b in geo["minecraft:geometry"][0]["bones"]}
            for key, spec in ANIMATIONS[name].items():
                assert not set(spec["bones"]) - bones, (name, key)
            (HERE / f"animations/entity/{name}.animation.json").write_text(
                json.dumps({"format_version": "1.8.0", "animations": ANIMATIONS[name]}, separators=(",", ":")) + "\n",
                encoding="utf-8", newline="\n")
        # le fichier GeckoLib, recuit, doit redonner l'image du modèle
        faces = [(p, n, t, (g >= m14c.GLOW_MIN).astype(np.float32)) for p, n, t, g in boites.build_faces(fabrique())]
        game = m14c.baked_faces(geo, (base, mask))
        lo, hi = boites.projected_bounds(faces, -38, 20)
        center, scale = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2), 360 / max(hi[0] - lo[0], hi[1] - lo[1])
        a, _ = boites.render(faces, -38, 20, scale, 400, 400, center)
        b, _ = boites.render(game, -38, 20, scale, 400, 400, center)
        ecart = float((np.abs(np.asarray(a, np.float32) - np.asarray(b, np.float32)).max(2) > 40).mean())
        print(f"{name:18s} atlas {base.shape[1]}x{base.shape[0]}  écart de cuisson {ecart:.3%}")
        assert ecart < .01, (name, ecart)
    for name in pixels.ICONES:
        sub = "gui" if name == "space_tab" else "item"
        pixels.icone(name).save(HERE / f"textures/{sub}/{name}.png")
    for name in pixels.BLOCS:
        pixels.bloc(name).save(HERE / f"textures/block/{name}.png")
    pixels.soleil().save(HERE / "textures/environment/skyzer_sun.png", optimize=True)
    pixels.cite().save(HERE / "textures/environment/frozen_city.png", optimize=True)
    pixels.lune().save(HERE / "textures/environment/skyzer_moon.png", optimize=True)
    for n, (sheet, glow) in ((1, tenue.layer1()), (2, tenue.layer2())):
        Image.fromarray(sheet, "RGBA").save(HERE / f"textures/models/armor/fusion_suit_layer_{n}.png")
        lit = sheet.copy()
        lit[~glow] = 0
        Image.fromarray(lit, "RGBA").save(HERE / f"textures/models/armor/fusion_suit_layer_{n}_glowmask.png")
    for name, variantes in pixels.VARIANTES.items():
        for v in range(1, variantes):
            pixels.bloc(name, variante=v).save(HERE / f"textures/block/{name}_{v}.png")


# ------------------------------------------------------------------ planches

def toile(sous_titre, height):
    canvas = m14g.degrade(W, height, (7, 10, 20), boites.NUIT).convert("RGBA")
    d = ImageDraw.Draw(canvas)
    d.text((28, 18), "SKYZER ADVENTURE BEYOND", font=m14g.titre(42, 800), fill=TEXTE)
    d.text((30, 76), sous_titre, font=m14g.texte(24), fill=m14g.GRIS)
    d.text((W - 28, 44), "PROPOSITION À VALIDER — le jeu n'a que des aplats provisoires", font=m14g.texte(22, True),
           fill=AUBE, anchor="rm")
    for i in range(W - 56):
        t = i / (W - 57)
        d.line([(28 + i, 114), (28 + i, 117)], fill=tuple(int(AUBE[k] + (AURORE[k] - AUBE[k]) * t) for k in range(3)))
    return canvas


def cadre(canvas, box, nom, accent, categorie=None):
    x, y, w, h = box
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle([x, y, x + w, y + h], 16, outline=m14g.BORD, width=2)
    d.polygon([(x, y + 24), (x + 12, y + 12), (x + 24, y + 24), (x + 12, y + 36)], fill=accent)
    d.text((x + 34, y + 10), nom, font=m14g.titre(30), fill=TEXTE)
    if categorie:
        fb = m14g.texte(18, True)
        tw = d.textlength(categorie, font=fb)
        d.rounded_rectangle([x + w - tw - 38, y + 14, x + w - 14, y + 46], 16, outline=accent, width=2)
        d.text((x + w - 26, y + 30), categorie, font=fb, fill=accent, anchor="rm")


def paragraphe(canvas, x, y, w, texte, taille=20, couleur=TEXTE):
    d = ImageDraw.Draw(canvas)
    f = m14g.texte(taille)
    for i, line in enumerate(m14g.lignes(d, texte, f, w)):
        d.text((x, y + i * int(taille * 1.35)), line, font=f, fill=couleur)


def sauver(canvas, glowmap, out, nom):
    path = out / nom
    (m14g.lueur(canvas, glowmap) if glowmap else canvas.convert("RGB")).save(path, optimize=True)
    print(path, path.stat().st_size // 1024, "Ko")


def agrandi(img, k):
    return img.resize((img.width * k, img.height * k), Image.NEAREST)


def planche(out, nom, sous_titre, cartes, height):
    canvas = toile(sous_titre, height)
    glowmap = Image.new("RGB", canvas.size)
    for spec, box in cartes:
        eg.carte(canvas, glowmap, spec, *box)
    sauver(canvas, glowmap, out, nom)


def p_creatures(out):
    eg.MODELES.update(EXPORTS)
    cartes = [
        (dict(nom="Brouteur de régolithe", categorie="PAISIBLE", accent=AURORE, modele="regolith_grazer",
              vues=eg.vues3(), pied=130, profil=90,
              role="Boule de toison grise à museau d'ardoise, oreilles tombantes et antennes luisantes. Tondu, il "
                   "donne la toison de régolithe, qui repousse en cinq minutes."), (28, 134, 1544, 600)),
        (dict(nom="Rasecratère", categorie="NEUTRE", accent=AUBE, modele="crater_skimmer",
              vues=[("de face", 0, 10, 1), ("de trois quarts", -38, 26, 1.1), ("de dos", 150, 24, 1)], pied=130,
              profil=90,
              role="Galette cuirassée à grosses cuisses : bondit très loin dans la faible gravité, voiles ouverts. "
                   "Mord si on l'attaque ; donne sa membrane."), (28, 750, 1544, 560)),
        (dict(nom="Rôdeur d'ombre", categorie="HOSTILE · NUIT", accent=OMBRE, modele="umbral_stalker",
              vues=eg.vues3(-34, 12), pied=130,
              role="Silhouette encapuchonnée à trois yeux violets. Au-delà de 16 blocs, seules des volutes la "
                   "trahissent ; le jour la dissout. Donne l'essence d'ombre."), (28, 1326, 1104, 720)),
        (dict(nom="Météore", categorie="ÉVÉNEMENT", accent=AUBE, modele="fusionite_meteor", vole=True, pied=130,
              vues=[("de côté, en chute", 90, 6, 1)], echelle=False, taille=False,
              role="Roche fêlée de braise, cristaux de fusionite, traînée d'aube."), (1148, 1326, 424, 720)),
    ]
    planche(out, "espace_1_creatures.png", "La faune de la Lune skyzéenne et les météores", cartes, 2062)


def p_fusee(out):
    eg.MODELES.update(EXPORTS)
    cartes = [
        (dict(nom="Fusée de rang 5", categorie="VÉHICULE", accent=VIOLET, modele="tier_5_rocket",
              vues=[("de face", 0, 3, 1), ("de trois quarts", -36, 14, 1)], pied=130, echelle=False,
              role="Coque violette de la Cité, anneaux de ciel, filets d'or, tuyère d'ambre. Quatre ailerons."),
         (28, 134, 760, 1300)),
        (dict(nom="Parachute", categorie="MODULE", accent=AUBE, modele="parachute", vole=True, pied=130,
              vues=[("de face", 0, 4, 1), ("de trois quarts", -36, 26, 1)], echelle=False,
              role="Cinq fuseaux aube, blanc et aurore, suspentes jusqu'au harnais. S'ouvre tout seul après quatre "
                   "blocs de chute."), (804, 134, 768, 640)),
        (dict(nom="Équipement porté", categorie="RÉFÉRENCE", accent=AURORE, modele="gear", pied=130,
              vues=[("de face", 0, 5, 1), ("de trois quarts dos", 140, 14, 1)], echelle=False,
              titre_role="Contenu",
              role="Masque, harnais, deux réservoirs, propulseur et doublure sur un mannequin (le jeu ne dessine "
                   "aujourd'hui que le parachute)."), (804, 794, 768, 640)),
    ]
    eg.MODELES["gear"] = tenue.equipement
    planche(out, "espace_2_fusee_equipement.png", "La fusée de rang 5, le parachute et l'équipement", cartes, 1450)


def p_tenue(out):
    height = 1500
    canvas = toile("La combinaison de Fusion : rendu sur mannequin et planches d'armure 64×32", height)
    glowmap = Image.new("RGB", canvas.size)
    cadre(canvas, (28, 134, 1544, 760), "Combinaison de Fusion", VIOLET, "ARMURE · 4 PIÈCES")
    faces = boites.build_faces(tenue.combinaison())
    x = 40
    for label, yaw, pitch in (("de face", 0, 5), ("de trois quarts", -34, 14), ("de côté", 90, 8), ("de dos", 160, 12)):
        m14g.coller(canvas, glowmap, m14g.creature(faces, yaw, pitch, 380, 640, scale=17), (x, 200))
        ImageDraw.Draw(canvas).text((x + 190, 868), label, font=m14g.texte(19), fill=m14g.GRIS, anchor="ms")
        x += 380
    cadre(canvas, (28, 910, 760, 560), "Pièce par pièce", AURORE)
    x = 40
    for label, pieces in (("casque", (1, 0, 0, 0)), ("plastron", (0, 1, 0, 0)), ("jambières", (0, 0, 1, 0)),
                          ("bottes", (0, 0, 0, 1))):
        m14g.coller(canvas, glowmap, m14g.creature(boites.build_faces(tenue.combinaison(*pieces)), -34, 14, 184, 420,
                                                    scale=11.5), (x, 970))
        ImageDraw.Draw(canvas).text((x + 92, 1430), label, font=m14g.texte(19), fill=m14g.GRIS, anchor="ms")
        x += 186
    cadre(canvas, (804, 910, 768, 560), "Planches d'armure", AUBE)
    for i, (n, (sheet, _)) in enumerate(((1, tenue.layer1()), (2, tenue.layer2()))):
        y = 970 + i * 248
        d = ImageDraw.Draw(canvas)
        d.rectangle([860, y, 860 + 448 - 1, y + 224 - 1], fill=(24, 32, 54))
        canvas.alpha_composite(agrandi(Image.fromarray(sheet, "RGBA"), 7), (860, y))
        paragraphe(canvas, 1326, y + 80, 230,
                   "layer_1 : casque, plastron, bras, bottes" if n == 1 else "layer_2 : jambières et ceinture", 19)
    sauver(canvas, glowmap, out, "espace_3_combinaison.png")


NOMS = [("oxygen_mask", "Masque à oxygène"), ("oxygen_harness", "Harnais de réservoirs"),
        ("oxygen_tank", "Réservoir d'oxygène"), ("parachute_module", "Module parachute"),
        ("propulsor_module", "Module propulseur"), ("thermal_padding_module", "Doublure thermique"),
        ("fusion_suit_helmet", "Casque de Fusion"), ("fusion_suit_chest", "Plastron de Fusion"),
        ("fusion_suit_legs", "Jambières de Fusion"), ("fusion_suit_boots", "Bottes de Fusion"),
        ("tier_5_rocket", "Fusée de rang 5"), ("regolith_fleece", "Toison de régolithe"),
        ("skimmer_membrane", "Membrane de rasecratère"), ("umbral_essence", "Essence d'ombre"),
        ("space_tab", "Onglet Équipement")]


def p_objets(out):
    canvas = toile("Les objets de l'espace : icônes 16×16, agrandies et à la taille d'une case", 1100)
    for i, (name, label) in enumerate(NOMS):
        x, y = 28 + (i % 5) * 311, 140 + (i // 5) * 316
        d = ImageDraw.Draw(canvas)
        d.rounded_rectangle([x, y, x + 297, y + 300], 16, outline=m14g.BORD, width=2)
        d.rectangle([x + 52, y + 18, x + 244, y + 210], fill=(30, 42, 70))
        canvas.alpha_composite(agrandi(pixels.icone(name), 12), (x + 52, y + 18))
        d.rectangle([x + 18, y + 226, x + 56, y + 264], fill=(139, 139, 139), outline=(55, 55, 55), width=2)
        canvas.alpha_composite(agrandi(pixels.icone(name), 2), (x + 21, y + 229))
        paragraphe(canvas, x + 68, y + 232, 220, label, 20)
    sauver(canvas, None, out, "espace_4_objets.png")


def cube(texture, glow_rule):
    """Les six faces d'un bloc, avec leur lueur."""
    tex = np.asarray(texture, np.float32)
    glow = glow_rule(tex).astype(np.float32)
    faces = []
    for name, (a, b, c, d, _, _, n) in boites.FACES.items():
        pts = np.array([[16 if k else 0 for k in corner] for corner in (a, b, c, d)], float)
        faces.append((pts, np.array(n, float), tex, glow))
    return faces


def lumineux(tex):
    r, g, b = tex[..., 0], tex[..., 1], tex[..., 2]
    return ((g > 200) & (r < 120) & (b > 170)) | ((r > 230) & (g > 230) & (b > 240))


BLOCS_TXT = [("lunar_regolith", "Régolithe lunaire", "Le sol : poussière grise piquée de petits impacts."),
             ("lunar_stone", "Roche lunaire", "La masse de la Lune."),
             ("lunar_deepstone", "Roche profonde", "Sous Y 24, litée et sombre."),
             ("lunar_fusionite_ore", "Fusionite lunaire", "Cristaux d'aurore, sous les cratères riches."),
             ("fusionite_meteorite", "Météorite", "Laissée par la pluie : croûte fondue et cristaux."),
             ("messenger_wreck", "Épave de Messager", "Laiton et lentille : à fouiller une fois."),
             ("messenger_wreck_debris", "Carcasse vidée", "Ce qui reste après la fouille.")]


def p_blocs(out):
    canvas = toile("Les blocs de la Lune : rendu 3D et texture répétée sur 3×3", 1150)
    glowmap = Image.new("RGB", canvas.size)
    for i, (name, label, role) in enumerate(BLOCS_TXT):
        x, y = 28 + (i % 4) * 389, 134 + (i // 4) * 506
        cadre(canvas, (x, y, 377, 492), label, AURORE)
        tex = pixels.bloc(name)
        m14g.coller(canvas, glowmap, m14g.creature(cube(tex, lumineux), -45, 30, 240, 240), (x + 68, y + 56))
        mur = Image.new("RGBA", (48, 48))
        for a in range(3):
            for b in range(3):
                mur.paste(tex, (a * 16, b * 16))
        canvas.alpha_composite(agrandi(mur, 3), (x + 18, y + 312))
        paragraphe(canvas, x + 178, y + 316, 184, role, 19)
    sauver(canvas, glowmap, out, "espace_5_blocs.png")


def ciel(w, h, astres, sol=True, etoiles=700, seed=4):
    img = m14g.degrade(w, h, (4, 4, 15), (14, 14, 44)).convert("RGBA")
    rng = np.random.default_rng(seed)
    d = ImageDraw.Draw(img)
    for _ in range(etoiles):
        x, y = rng.integers(w), rng.integers(h)
        c = [(255, 255, 255), (190, 222, 255), (255, 183, 150)][int(rng.choice(3, p=(.7, .2, .1)))]
        v = rng.uniform(.25, 1)
        s = 1 if rng.random() < .94 else 2
        d.rectangle([x, y, x + s - 1, y + s - 1], fill=tuple(int(k * v) for k in c))
    for tex, cx, cy, size in astres:
        a = tex.resize((size, size), Image.LANCZOS)
        img.alpha_composite(a, (cx - size // 2, cy - size // 2))
    if sol:
        # horizon : un mur de blocs de régolithe vu de face, qui ondule
        sol_tex = agrandi(pixels.bloc("lunar_regolith"), 2)
        for i in range(w // 32 + 1):
            top = h - 62 + int(14 * np.sin(i * .35) + 7 * np.sin(i * .9))
            top -= top % 8
            for j, y in enumerate(range(top, h, 32)):
                shade = max(.22, .8 - j * .16)
                a = np.asarray(sol_tex, np.float32).copy()
                a[..., :3] *= shade
                img.paste(Image.fromarray(a.astype(np.uint8), "RGBA"), (i * 32, y))
    return img


def p_ciels(out):
    soleil, cite, lune = pixels.soleil(), pixels.cite(), pixels.lune()
    canvas = toile("Les corps célestes du système Skyzer et les ciels (composition, pas une capture du jeu)", 1560)
    for i, (tex, nom, role, accent) in enumerate((
            (soleil, "Soleil Skyzer", "Or d'aube, couronne à douze rayons.", AUBE),
            (cite, "La Cité Figée", "Violette, calottes de glace, feux dans la nuit, anneau.", VIOLET),
            (lune, "La Lune skyzéenne", "Cratères et veines de fusionite.", AURORE))):
        x = 28 + i * 520
        cadre(canvas, (x, 134, 504, 500), nom, accent)
        fond = ciel(470, 360, [], sol=False, etoiles=90, seed=i)
        fond.alpha_composite(tex.resize((340, 340), Image.LANCZOS), (65, 10))
        canvas.alpha_composite(fond, (x + 17, 196))
        paragraphe(canvas, x + 18, 570, 470, role, 20)
    vues = (("Ciel de la Lune : la Cité Figée et le soleil", [(soleil, 250, 96, 110), (cite, 1030, 120, 380)], True),
            ("Ciel de la Cité Figée : sa lune", [(soleil, 1330, 96, 90), (lune, 420, 112, 220)], True),
            ("En orbite : le monde quitté remplit le bas de la vue", [(soleil, 220, 96, 90), (cite, 860, 330, 820)],
             False))
    for i, (titre, astres, sol) in enumerate(vues):
        y = 650 + i * 300
        canvas.alpha_composite(ciel(1544, 284, astres, sol, seed=10 + i), (28, y))
        ImageDraw.Draw(canvas).text((44, y + 10), titre, font=m14g.texte(22, True), fill=TEXTE)
    sauver(canvas, None, out, "espace_6_ciels.png")


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else SORTIE
    out.mkdir(parents=True, exist_ok=True)
    exporter()
    structures.exporter(HERE)
    p_creatures(out)
    p_fusee(out)
    p_tenue(out)
    p_objets(out)
    p_blocs(out)
    p_ciels(out)
    structures.planche(out, HERE, toile, cadre, paragraphe, sauver)


if __name__ == "__main__":
    main()
