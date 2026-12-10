"""Planches de validation des blocs : rendu des JSON et PNG exportés.

Usage : python art/modeles/blocs/outils/planches.py <dossier de sortie>   (après generer.py)
"""
import sys
from pathlib import Path

sys.dont_write_bytecode = True

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont  # noqa: E402

import annexes  # noqa: E402
import rendu  # noqa: E402
from matieres import AUBE, AURORE, NUIT, TEXTE  # noqa: E402

REPO = Path(__file__).resolve().parents[4]
CINZEL = REPO / "src/main/resources/assets/skyzer_beyond/html/kit/fonts/cinzel-wght.ttf"
BORD, GRIS = (38, 48, 66), (160, 170, 190)
W = 1600
M, G = 24, 16
DEMI = (W - 2 * M - G) // 2
TIERS = (W - 2 * M - 2 * G) // 3
PLEIN = W - 2 * M
FACE, TQ = (180, 8), (142, 24)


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


def bloc(name, pos=(0, 0, 0), yrot=0):
    return rendu.faces_of(name, offset=tuple(16 * v for v in pos), yrot=yrot)


class Vue:
    def __init__(self, faces, angle=TQ, label="", part=1.0, ombre=True, scale=None, annot=None):
        self.faces, self.angle, self.label, self.part = faces, angle, label, part
        self.ombre, self.scale, self.annot = ombre, scale, annot


def image_vue(v, w, h, scale):
    yaw, pitch = v.angle
    lo, hi = rendu.bounds(v.faces, yaw, pitch)
    center = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
    ss = 3
    img, glow = rendu.render(v.faces, yaw, pitch, scale * ss, w * ss, h * ss, center)
    img = img.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA")
    glow = glow.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (w, h))
    if v.ombre:
        sh = Image.new("L", (w, h))
        base = h / 2 + (hi[1] - lo[1]) / 2 * scale
        half = (hi[0] - lo[0]) * scale * .46
        ImageDraw.Draw(sh).ellipse([w / 2 - half, base - 16, w / 2 + half, base + 10], fill=140)
        out.paste((2, 4, 10, 255), (0, 0), sh.filter(ImageFilter.GaussianBlur(8)))
    halo = img.getchannel("A").filter(ImageFilter.MaxFilter(3)).filter(ImageFilter.GaussianBlur(1))
    ring = Image.new("RGBA", (w, h), (126, 156, 214, 0))
    ring.putalpha(halo.point(lambda a: int(a * .5)))
    out.alpha_composite(ring)
    out.alpha_composite(img)
    if v.annot:
        v.annot(out, lambda p: (w / 2 + (p[0] - center[0]) * scale, h / 2 - (p[1] - center[1]) * scale), scale)
    return out, glow


class Carte:
    def __init__(self, nom, tag, accent, vues, role, larg, haut, pitch_scale=.9):
        self.nom, self.tag, self.accent, self.vues, self.role = nom, tag, accent, vues, role
        self.w, self.h = larg, haut

    def peindre(self, canvas, glowmap, x, y):
        d = ImageDraw.Draw(canvas)
        w, h = self.w, self.h
        d.rounded_rectangle([x, y, x + w, y + h], 16, outline=BORD, width=2)
        f_role = texte(20)
        role = lignes(d, self.role, f_role, w - 44)
        bas = 20 + 27 * len(role)
        top = y + 62
        vh = h - 62 - bas
        canvas.paste(degrade(w - 20, vh, (19, 29, 55), (32, 46, 76)), (x + 10, top))
        d = ImageDraw.Draw(canvas)
        d.polygon([(x, y + 22), (x + 11, y + 11), (x + 22, y + 22), (x + 11, y + 33)], fill=self.accent)
        taille = 34
        fb = texte(18, True)
        tw = d.textlength(self.tag, font=fb) if self.tag else 0
        while d.textlength(self.nom, font=titre(taille)) > w - 70 - tw - 20:
            taille -= 1
        d.text((x + 32, y + 33), self.nom, font=titre(taille), fill=TEXTE, anchor="lm")
        if self.tag:
            d.rounded_rectangle([x + w - tw - 40, y + 17, x + w - 14, y + 49], 16, outline=self.accent, width=2)
            d.text((x + w - 27, y + 33), self.tag, font=fb, fill=self.accent, anchor="rm")
        inner = w - 20
        total = sum(v.part for v in self.vues)
        largeurs = [int(inner * v.part / total) for v in self.vues]
        # une seule échelle par carte : les tailles restent comparables
        echelles = []
        for v, vw in zip(self.vues, largeurs):
            lo, hi = rendu.bounds(v.faces, *v.angle)
            echelles.append(min((vw - 28) / (hi[0] - lo[0]), (vh - 64) / (hi[1] - lo[1])))
        commune = min(echelles)
        cx = x + 10
        for v, vw, s in zip(self.vues, largeurs, echelles):
            img, glow = image_vue(v, vw, vh - 34, v.scale or min(s, commune * 1.12))
            canvas.alpha_composite(img, (cx, top + 4))
            layer = Image.new("RGB", canvas.size)
            layer.paste(glow, (cx, top + 4))
            glowmap.paste(ImageChops.add(glowmap, layer))
            d = ImageDraw.Draw(canvas)
            d.text((cx + vw / 2, top + vh - 10), v.label, font=texte(18), fill=GRIS, anchor="ms")
            cx += vw
        for i, line in enumerate(role):
            d.text((x + 22, y + h - bas + 10 + i * 27), line, font=f_role, fill=TEXTE if i >= 0 else GRIS)


def planche(sortie, nom, sous_titre, rangees):
    """rangees = [[Carte, …], …] ; chaque rangée a la hauteur de sa première carte."""
    H = 150 + sum(r[0].h + G for r in rangees) + 8
    canvas = degrade(W, H, (7, 10, 20), NUIT).convert("RGBA")
    glowmap = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(canvas)
    d.text((M, 18), "SKYZER ADVENTURE BEYOND", font=titre(44, 800), fill=TEXTE)
    d.text((M + 2, 80), sous_titre, font=texte(24), fill=GRIS)
    d.text((W - M, 44), "PROPOSITION À VALIDER — rien n'est intégré au jeu", font=texte(21, True), fill=AUBE,
           anchor="rm")
    d.text((W - M, 94), "Rendu des modèles JSON et des textures réels · 1 bloc = 16 unités", font=texte(18), fill=GRIS,
           anchor="rm")
    for i in range(W - 2 * M):
        t = i / (W - 2 * M - 1)
        d.line([(M + i, 124), (M + i, 127)], fill=tuple(int(AUBE[k] + (AURORE[k] - AUBE[k]) * t) for k in range(3)))
    y = 142
    for r in rangees:
        x = M
        for c in r:
            c.peindre(canvas, glowmap, x, y)
            x += c.w + G
        y += r[0].h + G
    soft = ImageChops.add(glowmap.filter(ImageFilter.GaussianBlur(7)), glowmap.filter(ImageFilter.GaussianBlur(20)))
    out = ImageChops.screen(canvas.convert("RGB"), soft.point(lambda v: int(v * .42)))
    out.save(sortie / nom, optimize=True)
    print(nom, out.size, (sortie / nom).stat().st_size // 1024, "Ko")


def duo(name, extra=None, face_angle=FACE, tq=TQ):
    vues = [Vue(bloc(name), face_angle, "de face", .85), Vue(bloc(name), tq, "de trois quarts", 1.15)]
    return vues + (extra or [])


# ------------------------------------------------------------------ assemblages

def mur(name, nx, ny, centre=None, nom_centre=None):
    faces = []
    for i in range(nx):
        for j in range(ny):
            faces += bloc(nom_centre if centre == (i, j) else name, (i - (nx - 1) / 2, j, 0))
    return faces


def texte_pantheon(img, proj, scale):
    """Ce que le jeu écrit devant la dalle (PantheonRenderer) : valeurs d'exemple."""
    d = ImageDraw.Draw(img)
    px = .011 * 16
    f = ImageFont.truetype("C:/Windows/Fonts/consolab.ttf", max(10, int(8 * px * scale)))
    colonnes = [("RICHESSE", [("Aelys", "12 480"), ("Brann", "9 310"), ("Cyra", "7 002"), ("Doran", "5 870")]),
                ("RUINES", [("Cyra", "31"), ("Aelys", "27"), ("Eryn", "19"), ("Brann", "12")]),
                ("GARDIENS", [("Brann", "14"), ("Doran", "11"), ("Aelys", "9"), ("Eryn", "4")])]
    for k, (titre_col, rows) in enumerate(colonnes):
        centre = 8 + (k - 1) * 124 * px
        d.text(proj((centre, 24 + 34 * px)), titre_col, font=f, fill=(255, 176, 96), anchor="mt")
        for i, (n, v) in enumerate(rows):
            yy = 24 + (22 - i * 10) * px
            d.text(proj((centre - 56 * px, yy)), f"{i + 1}. {n}", font=f, fill=TEXTE, anchor="lt")
            d.text(proj((centre + 56 * px, yy)), v, font=f, fill=(255, 190, 110), anchor="rt")


def porte(ouverte):
    nom = "sap_door_open" if ouverte else "sap_door"
    faces = []
    for i in range(3):
        for j in range(3):
            faces += bloc(nom, (i - 1, j, 0))
    return faces


def fusion():
    faces = []
    for x in range(3):
        for y in range(3):
            for z in range(3):
                if (x, y, z) == (1, 1, 1):
                    continue
                bords = sum(v != 1 for v in (x, y, z))
                if bords == 3:
                    n = "fusion_frame"
                elif bords == 2:
                    n = "fusion_casing"
                elif z == 0:
                    n = "fusion_core_formed"
                elif x == 0:
                    n = "fusion_mana_port"
                elif x == 2:
                    n = "fusion_energy_port"
                elif y == 2:
                    n = "fusion_kinetic_port"
                else:
                    n = "fusion_item_port"
                faces += bloc(n, (x - 1, y, z - 1))
    return faces


# ------------------------------------------------------------------ planches

def commerce(s):
    h = 500
    rg = [[Carte("Comptoir", "BOUTIQUE", AUBE, duo("comptoir"),
                 "Pierre polie sur bois de nuit, balance, registre et piles d'Éclats ; l'étincelle et son orbite en "
                 "façade. 16 × 16 × 16.", DEMI, h),
           Carte("Borne du Réseau", "ÉCONOMIE", AURORE, duo("borne"),
                 "Guichet à écran, fente à Éclats, réceptacle à monnaie, casquette et enseigne à quatre branches.",
                 DEMI, h)]]
    for a, b in ((("Terminal de commande", "RÉCEPTION", AURORE, "terminal_commande",
                   "Clavier incliné, écran « arrivée », entonnoir de réception et colis à l'arrière."),
                  ("Terminal d'expédition", "ENVOI", AUBE, "shipping_terminal",
                   "Même châssis en aube : écran « départ », rampe à rails et colis empilés.")),
                 (("Achat automatique", "AUTO", AURORE, "auto_order_terminal",
                   "Ajoute le mât à balise, la roue dentée latérale et l'écran à cycle : il commande seul."),
                  ("Expédition automatique", "AUTO", AUBE, "auto_shipping_terminal",
                   "Ajoute le mât à balise, la roue dentée latérale et l'écran à cycle : il expédie seul."))):
        rg.append([Carte(n, t, c, [Vue(bloc(m), FACE, "de face", .85), Vue(bloc(m), TQ, "de trois quarts", 1.1),
                                   Vue(bloc(m), (222, 26), "côté", 1.0)], r, DEMI, 460) for n, t, c, m, r in (a, b)])
    planche(s, "blocs_01_comptoir_terminaux_borne.png", "Blocs · Comptoir, Borne et les quatre terminaux", rg)


def reseau(s, cubes):
    msg = annexes.faces_messager(cubes)
    rg = [[Carte("Étal", "JOUEURS", AUBE, duo("stall", [Vue(bloc("stall"), (222, 20), "côté", 1.0)]),
                 "Comptoir de bois, auvent à lés aube et aurore, caisse de cristaux, fruits, fioles et lanterne.",
                 DEMI, 600),
           Carte("Relais postal", "COURRIER", AURORE, duo("relais_postal", [Vue(bloc("relais_postal"), (222, 22),
                                                                                "drapeau", 1.0)]),
                 "Boîte émaillée sur pied, toit à deux pans, fente éclairée, enveloppe scellée et drapeau levé.",
                 DEMI, 600)],
          [Carte("Vigie", "STOCKS", AURORE, duo("stock_watcher"),
                 "Poste de guet : écran encadré (le jeu y dessine l'objet et le compte), longue-vue et antenne.",
                 DEMI, 600),
           Carte("Messager", "DRONE", AUBE, [Vue(msg, FACE, "de face", 1.0, False),
                                             Vue(msg, (142, 30), "de trois quarts", 1.35, False)],
                 "Drone postier à deux rotors, œil d'aurore, balise d'aube et colis sanglé. Mêmes pièces animées "
                 "qu'aujourd'hui (corps, rotor gauche, rotor droit).", DEMI, 600)]]
    planche(s, "blocs_02_etal_relais_vigie_messager.png", "Blocs · Étal, Relais postal, Vigie et le drone Messager", rg)


def contrats(s):
    plaques = [Vue(bloc("plaque_ordre_seve"), (160, 12), "Sève"),
               Vue(bloc("plaque_ordre_engrenage"), (160, 12), "Engrenage"),
               Vue(bloc("plaque_ordre_etoiles"), (160, 12), "Étoiles")]
    autel = [Vue(bloc("autel_recompenses"), FACE, "de face"), Vue(bloc("autel_recompenses"), TQ, "de trois quarts", 1.2),
             Vue(bloc("autel_recompenses"), (155, 52), "de dessus")]
    rg = [[Carte("Plaques d'Ordre", "MURAL", AURORE, plaques,
                 "Trois blasons en relief, un par Ordre : pousse de cristal, roue dentée, étoile à quatre branches. "
                 "Épaisseur : 2 unités.", PLEIN, 420)],
          [Carte("Tableau des Contrats", "MURAL", AUBE, duo("tableau_contrats", face_angle=(180, 0), tq=(150, 14)),
                 "Cadre de bois ferré, fronton à l'étincelle, trois contrats scellés de cire et deux lanternes.",
                 DEMI, 640),
           Carte("Autel du Codex", "ANIMÉ", AURORE, [Vue(bloc("autel_recompenses"), FACE, "de face"),
                                                     Vue(bloc("autel_recompenses"), TQ, "de trois quarts", 1.15)],
                 "Socle runique à griffes, livre ouvert, cristal flottant et quatre éclats en orbite (os cristal et "
                 "eclats : les animations actuelles restent valables).", DEMI, 640)]]
    del autel
    planche(s, "blocs_03_contrats_ordres_codex.png", "Blocs · Contrats, plaques d'Ordre et Autel du Codex", rg)


def spawn(s):
    arche = mur("arche_voyage", 3, 3, (1, 1), "arche_voyage_coeur")
    pan = mur("pantheon", 5, 3)
    rg = [[Carte("Panthéon", "CLASSEMENTS", AUBE,
                 [Vue(pan, (180, 0), "mur de 5 × 3, avec le texte que le jeu écrit devant (exemple)", 2.4,
                      annot=texte_pantheon), Vue(pan, (150, 18), "de trois quarts", 1.0)],
                 "Dalle de pierre de nuit à constellations, volontairement calme pour que les noms restent lisibles.",
                 PLEIN, 600)],
          [Carte("Arche de voyage", "TRAVERSABLE", AURORE,
                 [Vue(arche, (180, 0), "voile de 3 × 3, cœur au centre", 1.0, False),
                  Vue(bloc("arche_voyage"), TQ, "un bloc", .75, False)],
                 "Voile translucide de volutes d'aurore et d'aube ; le cœur porte l'étincelle.", DEMI, 520),
           Carte("Pylône", "ÉVÉNEMENT", AURORE,
                 [Vue(bloc("pylone"), TQ, "calme"), Vue(bloc("pylone_imminent"), TQ, "imminent"),
                  Vue(bloc("pylone_running"), TQ, "en cours")],
                 "Griffes de métal autour d'un cristal : sa couleur annonce l'état de l'événement.", DEMI, 520)],
          [Carte("Présentoir à kits", "KITS", AUBE, duo("presentoir_kits"),
                 "Vasque à plateau lumineux : les objets du kit tournent au-dessus.", DEMI, 520),
           Carte("Pupitre d'accueil", "ACCUEIL", AURORE, duo("pupitre_accueil", [Vue(bloc("pupitre_accueil"),
                                                                                     (232, 18), "profil", .9)]),
                 "Lutrin incliné, livre ouvert à marque-page et étincelle de bienvenue.", DEMI, 520)],
          [Carte("Tableau des rumeurs", "TAVERNE", AURORE, duo("tableau_rumeurs", face_angle=(180, 0), tq=(148, 16)),
                 "Liège sous un auvent de tuiles aurore, billets épinglés et lanterne.", DEMI, 500),
           Carte("Enseigne de la taverne", "TAVERNE", AUBE, duo("enseigne_taverne", face_angle=(180, 0),
                                                               tq=(148, 14)),
                 "Chope d'aube en relief sous sa mousse de givre, potence forgée et deux lanternes.", DEMI, 500)]]
    planche(s, "blocs_04_spawn.png", "Blocs · Les sept blocs du spawn", rg)


def seve(s):
    stades = [Vue(bloc(n), TQ, lab) for n, lab in (("small_sap_bud", "petit"), ("medium_sap_bud", "moyen"),
                                                     ("large_sap_bud", "grand"), ("sap_crystal_cluster", "amas"))]
    for v in stades:
        v.scale = 13
    rg = [[Carte("Bourgeons et amas de Sève", "CROISSANCE", AURORE, stades,
                 "De vrais prismes inclinés et lumineux (fini les deux plans croisés) : quatre tailles qui se "
                 "reconnaissent d'un coup d'œil.", PLEIN, 400)],
          [Carte("Sève cristallisée", "BLOC", AURORE, [Vue(bloc("sap_crystal_block"), TQ, "")],
                 "Gemme taillée à table lumineuse.", TIERS, 430),
           Carte("Sève bourgeonnante", "BLOC", AURORE, [Vue(bloc("budding_sap_crystal"), TQ, "")],
                 "Cage de racines, germes qui percent.", TIERS, 430),
           Carte("Minerai de Fusionite", "BLOC", AUBE, [Vue(bloc("fusionite_ore"), TQ, "")],
                 "Roche sombre, cristaux affleurants.", TIERS, 430)],
          [Carte("Fusionite brute", "BLOC", AUBE, [Vue(bloc("raw_fusionite_block"), TQ, "")],
                 "Amas de blocs rocheux et cristaux.", TIERS, 430),
           Carte("Bloc de Fusionite", "BLOC", AURORE, [Vue(bloc("fusionite_block"), TQ, "")],
                 "Raffinée : châssis violet, étoile sertie.", TIERS, 430),
           Carte("Socle à Sève", "MÉCANISME", AUBE, [Vue(bloc("sap_socket"), (156, 20), "éteint"),
                                                     Vue(bloc("sap_socket_charged"), (156, 20), "chargé")],
                 "Le cristal se loge dans la collerette de laiton.", TIERS, 430)],
          [Carte("Porte à Sève", "RUINES", AURORE,
                 [Vue(porte(False), (180, 0), "fermée (3 × 3)", ombre=False),
                  Vue(porte(False), TQ, "de trois quarts", 1.1), Vue(porte(True), (180, 0), "ouverte : éclats", .8,
                                                                      False)],
                 "Vantaux de pierre scellés par un nœud de sève ; ouverte, il ne reste que des éclats en suspension.",
                 PLEIN, 520)]]
    planche(s, "blocs_05_seve_fusionite.png", "Blocs · Sève, Fusionite, porte et socle", rg)


def machines(s):
    def un(nom, titre_c, accent, role, largeur=(W - 2 * M - 3 * G) // 4):
        return Carte(titre_c, "", accent, [Vue(bloc(nom), TQ, "")], role, largeur, 390)
    quart = (W - 2 * M - 3 * G) // 4
    ass = fusion()
    rg = [[Carte("Cœur de fusion", "NOYAU", AUBE,
                 [Vue(bloc("fusion_core"), (160, 18), "éteint"), Vue(bloc("fusion_core_formed"), (160, 18), "assemblé")],
                 "Hublot cerclé de laiton : le plasma s'allume quand la structure est complète.", DEMI, 390),
           un("fusion_casing", "Carcasse", AURORE, "Tôle à croisillon, goujon violet.", quart - 0),
           un("fusion_frame", "Cadre", AURORE, "Arêtes d'acier, vitres violettes.", PLEIN - DEMI - quart - 2 * G)],
          [un("fusion_mana_port", "Port de mana", AURORE, "Lentille aurore."),
           un("fusion_energy_port", "Port d'énergie", AUBE, "Bornes et éclair."),
           un("fusion_item_port", "Port d'objets", AUBE, "Trappe de laiton."),
           un("fusion_kinetic_port", "Port cinétique", AUBE, "Percé : l'arbre de Create le traverse.")],
          [Carte("Structure assemblée", "3 × 3 × 3", AUBE,
                 [Vue(ass, (180, 8), "façade"), Vue(ass, (142, 28), "de trois quarts", 1.2),
                  Vue(ass, (222, 28), "autre côté", 1.2)],
                 "Les cadres aux coins, la carcasse sur les arêtes, le cœur en façade et les ports sur les autres faces.",
                 PLEIN, 540)],
          [Carte(f"Cœur d'arène · {n}", "", c,
                 [Vue(bloc(f"arena_core_{k}"), (154, 22), "")], r, TIERS, 470)
           for k, n, c, r in (("seve", "Sève", AURORE, "Cage à pousses de cristal."),
                              ("engrenage", "Engrenage", AUBE, "Cage à roues dentées."),
                              ("etoiles", "Étoiles", (150, 164, 255), "Cage à étoiles."))]]
    planche(s, "blocs_06_fusion_arenes.png", "Blocs · Machine de Fusion et cœurs d'arène", rg)


def main():
    sortie = Path(sys.argv[1])
    sortie.mkdir(parents=True, exist_ok=True)
    cubes = annexes.export_messager()
    quoi = sys.argv[2:] or ["commerce", "reseau", "contrats", "spawn", "seve", "machines"]
    for q in quoi:
        {"commerce": commerce, "reseau": lambda s: reseau(s, cubes), "contrats": contrats, "spawn": spawn,
         "seve": seve, "machines": machines}[q](sortie)


if __name__ == "__main__":
    main()
