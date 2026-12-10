"""Compose les planches de M14 (à valider avant toute intégration).

Usage : python art/planches/m14/generer.py   (PIL et numpy ; aucun jeu, aucun fichier de src/ modifié)
"""
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True

import modeles  # noqa: E402
from boites import AUBE, AURORE, NUIT, RUPTURE, TEXTE, build_faces, projected_bounds, render, size_blocks  # noqa: E402

CINZEL = HERE.parents[2] / "src/main/resources/assets/skyzer_beyond/html/kit/fonts/cinzel-wght.ttf"
BORD = (38, 48, 66)
GRIS = (160, 170, 190)


def titre(size, weight=700):
    f = ImageFont.truetype(str(CINZEL), size)
    f.set_variation_by_axes([weight])
    return f


def texte(size, bold=False):
    return ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf" if bold else "C:/Windows/Fonts/segoeui.ttf", size)


def degrade(w, h, top, bottom):
    col = Image.new("RGB", (1, h))
    for y in range(h):
        t = y / max(1, h - 1)
        col.putpixel((0, y), tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)))
    return col.resize((w, h))


def creature(faces, yaw, pitch, w, h, scale=None, fit=.92, floating=False):
    """Image RGBA w x h d'un modèle, avec lueur et ombre au sol."""
    lo, hi = projected_bounds(faces, yaw, pitch)
    if scale is None:
        scale = min(w * fit / (hi[0] - lo[0]), h * fit / (hi[1] - lo[1]))
    ss = 2
    center = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
    img, glow = render(faces, yaw, pitch, scale * ss, w * ss, h * ss, center)
    img = img.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA")
    glow = glow.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (w, h))
    # ombre au sol
    sh = Image.new("L", (w, h))
    base = h / 2 + (hi[1] - lo[1]) / 2 * scale + (14 if floating else 0)
    half = (hi[0] - lo[0]) * scale * (.30 if floating else .42)
    ImageDraw.Draw(sh).ellipse([w / 2 - half, base - 15, w / 2 + half, base + 9], fill=150 if not floating else 105)
    out.paste((2, 4, 10, 255), (0, 0), sh.filter(ImageFilter.GaussianBlur(7)))
    # liseré clair pour détacher les créatures sombres du fond
    halo = img.getchannel("A").filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(1.2))
    ring = Image.new("RGBA", (w, h), (120, 150, 205, 0))
    ring.putalpha(halo.point(lambda a: int(a * .55)))
    out.alpha_composite(ring)
    out.alpha_composite(img)
    return out, glow


def coller(canvas, glowmap, pair, xy):
    img, glow = pair
    canvas.alpha_composite(img, xy)
    layer = Image.new("RGB", canvas.size)
    layer.paste(glow, xy)
    glowmap.paste(ImageChops.add(glowmap, layer))


def lueur(canvas, glowmap):
    soft = ImageChops.add(glowmap.filter(ImageFilter.GaussianBlur(9)), glowmap.filter(ImageFilter.GaussianBlur(24)))
    soft = soft.point(lambda v: int(v * .85))
    return ImageChops.screen(canvas.convert("RGB"), soft)


def lignes(draw, txt, font, width):
    out, cur = [], ""
    for word in txt.split():
        test = (cur + " " + word).strip()
        if draw.textlength(test, font=font) <= width:
            cur = test
        else:
            out.append(cur)
            cur = word
    return out + [cur]


def nombre(v):
    return f"{v:.1f}".replace(".", ",")


def echelle(canvas, faces, x1, y1, angle=0):
    """Vignette : silhouette du joueur (1,8 bloc) à côté de celle de la créature, de profil, à la même échelle."""
    j = build_faces(modeles.joueur())
    lo, hi = projected_bounds(faces, angle, 0)
    w_c, h_c = (hi[0] - lo[0]), (hi[1] - lo[1])
    W, H = 220, 112
    k = min(88 / max(h_c, 28.8), (W - 62) / w_c)
    box = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(box)
    sol = H - 8
    d.line([(4, sol), (W - 4, sol)], fill=BORD + (255,), width=2)
    for fs, color, cx, yw in ((j, (122, 134, 166), 22, 0), (faces, AURORE, 46 + (W - 46) / 2, angle)):
        l, h = projected_bounds(fs, yw, 0)
        ww, hh = int((h[0] - l[0]) * k) + 4, int((h[1] - l[1]) * k) + 4
        img, _ = render(fs, yw, 0, k * 3, ww * 3, hh * 3, ((l[0] + h[0]) / 2, (l[1] + h[1]) / 2))
        alpha = img.getchannel("A").resize((ww, hh), Image.LANCZOS).point(lambda a: 255 if a > 90 else 0)
        flat = Image.new("RGBA", (ww, hh), color + (255,))
        flat.putalpha(alpha)
        box.alpha_composite(flat, (int(cx - ww / 2), sol - hh + 2))
    canvas.alpha_composite(box, (x1 - W, y1 - H))
    d = ImageDraw.Draw(canvas)
    d.text((x1 - W, y1 - H - 6), "échelle : joueur / créature", font=texte(18), fill=GRIS, anchor="ls")


def carte(canvas, glowmap, spec, x, y, w, h):
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle([x, y, x + w, y + h], 18, outline=BORD, width=2)
    canvas.paste(degrade(w - 24, h - 252, (17, 26, 49), (28, 40, 68)), (x + 12, y + 108))
    d = ImageDraw.Draw(canvas)
    accent = spec["accent"]
    d.polygon([(x, y + 26), (x + 14, y + 12), (x + 28, y + 26), (x + 14, y + 40)], fill=accent)
    d.text((x + 38, y + 14), spec["nom"], font=titre(44), fill=TEXTE)
    fb = texte(23, True)
    tag = spec["categorie"]
    tw = d.textlength(tag, font=fb)
    d.rounded_rectangle([x + w - tw - 46, y + 22, x + w - 16, y + 62], 20, outline=accent, width=2)
    d.text((x + w - 31, y + 42), tag, font=fb, fill=accent, anchor="rm")

    m = spec["modele"]()
    faces = build_faces(m, skip=("harnais",))
    sx, sy, sz = size_blocks(faces)
    d.text((x + 38, y + 70), f"Taille : {nombre(sx)} large × {nombre(sy)} haut × {nombre(sz)} long (blocs)",
           font=texte(26, True), fill=AURORE)

    vh = h - 252
    views = spec["vues"]
    inner = w - 24
    cx = x + 12
    total = sum(v[3] for v in views)
    for label, yaw, pitch, part, skip in views:
        vw = int(inner * part / total)
        fs = build_faces(m, skip=skip)
        coller(canvas, glowmap, creature(fs, yaw, pitch, vw, vh - 40, floating=spec.get("vole", False)),
               (cx, y + 112))
        d = ImageDraw.Draw(canvas)
        d.text((cx + vw / 2, y + 108 + vh - 10), label, font=texte(22), fill=GRIS, anchor="ms")
        cx += vw

    ty = y + h - 132
    f = texte(25)
    d.text((x + 24, ty - 4), "Rôle", font=texte(27, True), fill=AUBE)
    f = texte(26)
    lg = lignes(d, spec["role"], f, w - 48 - 250)
    assert len(lg) <= 3, (spec["nom"], len(lg))
    for i, line in enumerate(lg):
        d.text((x + 24, ty + 30 + i * 32), line, font=f, fill=TEXTE)
    echelle(canvas, faces, x + w - 18, y + h - 8, spec.get("profil", 0))


def planche(nom, sous_titre, cartes, taille):
    W, H = taille
    canvas = degrade(W, H, (7, 10, 20), NUIT).convert("RGBA")
    glowmap = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(canvas)
    d.text((40, 24), "SKYZER ADVENTURE BEYOND", font=titre(56, 800), fill=TEXTE)
    d.text((42, 98), sous_titre, font=texte(30), fill=GRIS)
    d.text((W - 40, 58), "PROPOSITION À VALIDER — rien n'est intégré au jeu", font=texte(28, True), fill=AUBE,
           anchor="rm")
    for i in range(W - 80):
        t = i / (W - 81)
        d.line([(40 + i, 146), (40 + i, 150)], fill=tuple(int(AUBE[k] + (AURORE[k] - AUBE[k]) * t) for k in range(3)))
    for spec, box in cartes:
        carte(canvas, glowmap, spec, *box)
    out = HERE / nom
    lueur(canvas, glowmap).save(out, optimize=True)
    print(out, out.stat().st_size // 1024, "Ko")


def vues(face_part=1.0, trois_part=1.25, yaw=-38, pitch=20, skip=("harnais",)):
    return [("de face", 0, 5, face_part, skip), ("de trois quarts", yaw, pitch, trois_part, skip)]


FAUNE = [
    dict(nom="Brouteur de Sève", categorie="PASSIF", accent=AURORE, modele=modeles.brouteur, profil=90,
         vues=vues(1, 1.35) + [("tondu", -62, 14, .9, ("harnais", "toison"))],
         role="Herbivore des forêts, en petits groupes. Cisailles : Mousse de Sève, qui repousse. "
              "Se reproduit avec des baies."),
    dict(nom="Scarabée d'airain", categorie="PASSIF", accent=AURORE, modele=modeles.scarabee,
         vues=vues(1, 1.3, -40, 34),
         role="Plaines, savanes et badlands. Sa mue laisse de la Chitine d'airain. Engrenage gravé sur un élytre. "
              "Se reproduit avec du cuivre brut."),
    dict(nom="Phalène astrale", categorie="PASSIF · NUIT", accent=AURORE, modele=modeles.phalene, vole=True,
         vues=vues(1.1, 1, -34, 12),
         role="Papillon de nuit des plaines et forêts. Une fiole vide recueille sa Poussière astrale "
              "(la fiole est gardée)."),
    dict(nom="Spectre de la Rupture", categorie="HOSTILE", accent=RUPTURE, modele=modeles.spectre, vole=True,
         vues=vues(1, 1, -34, 10),
         role="Silhouette déchirée qui vole à ciel ouvert, la nuit. Son coup affaiblit. 16 PV. "
              "Butin : Résidu de Rupture."),
    dict(nom="Rôdeur cristallin", categorie="HOSTILE", accent=RUPTURE, modele=modeles.rodeur, profil=90,
         vues=vues(.8, 1.5, -58, 16),
         role="Prédateur des forêts, jungles et taïgas, qui bondit sur sa proie. 24 PV. "
              "Butin : Résidu de Rupture, parfois Sève cristallisée."),
    dict(nom="Mite d'engrenage", categorie="HOSTILE · GROTTES", accent=RUPTURE, modele=modeles.mite,
         vues=vues(1, 1.15, -50, 22),
         role="Petite bête rouillée des grottes de montagne, rapide, par 2 ou 3. 6 PV. "
              "Butin : pépites de fer, rarement Chitine d'airain."),
]

PLANEUR = dict(
    nom="Planeur skyzéen", categorie="MONTURE", accent=AUBE, modele=modeles.planeur, profil=90,
    vues=[("de face", 0, 20, 1.05, ("harnais",)), ("de trois quarts (sauvage)", -36, 30, 1.2, ("harnais",)),
          ("de trois quarts (sellé : Harnais de vol)", -58, 26, 1.2, ())],
    role="Grand planeur vivant des montagnes. S'apprivoise avec une Friandise de Sève ; une fois sellé, seul son "
         "propriétaire le monte. Vol plané et battements d'ailes limités, sans dégâts de chute.")

AUTRES = [
    dict(nom="Glaneur", categorie="COMPAGNON", accent=AUBE, modele=modeles.glaneur, vole=True,
         vues=vues(1, 1.15, -38, 22),
         role="Petit automate volant éveillé par un Noyau d'éveil. Ramasse les objets autour de son maître. "
              "10 PV ; accroupi + clic : assis ou debout."),
    dict(nom="Roncier de la Rupture", categorie="MINI-BOSS", accent=RUPTURE, modele=modeles.roncier,
         vues=vues(1, 1.15, -36, 16),
         role="Erre la nuit en forêt. 120 PV. Ronces qui blessent et ralentissent ; à mi-vie, attire les joueurs. "
              "Butin : Mousse, Sève cristallisée, Épine du Roncier."),
    dict(nom="Automate dévoyé", categorie="MINI-BOSS", accent=RUPTURE, modele=modeles.automate,
         vues=vues(1, 1.15, 34, 14),
         role="Montagnes et badlands. 160 PV, très blindé. Charge en ligne droite ; à mi-vie, surtension qui "
              "projette. Butin : Chitine, laiton, Noyau dévoyé."),
    dict(nom="Héraut de la Rupture", categorie="MINI-BOSS", accent=RUPTURE, modele=modeles.heraut, vole=True,
         vues=vues(1.1, 1, -34, 10),
         role="Paraît après la restauration d'une ruine. 140 PV, vole et tire des traits ; à mi-vie, appelle "
              "2 Spectres. Butin : Poussière astrale, Plume du Héraut."),
]


def main():
    grille = [(s, (40 + (i % 2) * 1170, 176 + (i // 2) * 664, 1150, 644)) for i, s in enumerate(FAUNE)]
    planche("planche_m14_1_faune.png", "M14 · Faune : trois créatures passives, trois hostiles", grille, (2400, 2180))
    grille = [(PLANEUR, (40, 176, 2320, 700))]
    grille += [(s, (40 + (i % 2) * 1170, 896 + (i // 2) * 724, 1150, 704)) for i, s in enumerate(AUTRES)]
    planche("planche_m14_2_monture_compagnon_miniboss.png",
            "M14 · Monture, compagnon et les trois mini-boss errants", grille, (2400, 2340))


if __name__ == "__main__":
    main()
