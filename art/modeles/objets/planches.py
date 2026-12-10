"""Planches des icônes : grand format, et dans une case à la taille du jeu."""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ART = Path(__file__).resolve().parents[2]
CINZEL = ART.parent / "src/main/resources/assets/skyzer_beyond/html/kit/fonts/cinzel-wght.ttf"
NUIT, AUBE, AURORE, TEXTE = (11, 15, 26), (255, 122, 69), (62, 230, 196), (232, 238, 252)
BORD, GRIS = (38, 48, 66), (160, 170, 190)
W = 1600


def titre(size, weight=700):
    f = ImageFont.truetype(str(CINZEL), size)
    f.set_variation_by_axes([weight])
    return f


def texte(size, bold=False):
    return ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf" if bold else "C:/Windows/Fonts/segoeui.ttf", size)


def agrandi(img, k):
    return img.resize((16 * k, 16 * k), Image.NEAREST)


def case(canvas, img, x, y, k=3):
    """Une case d'inventaire (dessinée ici) à l'échelle k."""
    d = ImageDraw.Draw(canvas)
    c = 18 * k
    d.rectangle([x, y, x + c - 1, y + c - 1], fill=(54, 63, 88), outline=(24, 30, 48), width=k)
    d.line([(x + k, y + c - k), (x + c - k, y + c - k), (x + c - k, y + k)], fill=(116, 130, 168), width=k)
    canvas.alpha_composite(agrandi(img, k), (x + k, y + k))


def fond(height, sous_titre):
    canvas = Image.new("RGBA", (W, height), NUIT + (255,))
    d = ImageDraw.Draw(canvas)
    d.text((28, 18), "SKYZER ADVENTURE BEYOND", font=titre(42, 800), fill=TEXTE)
    d.text((30, 76), sous_titre, font=texte(24), fill=GRIS)
    d.text((W - 28, 44), "PROPOSITION À VALIDER — rien n'est intégré au jeu", font=texte(22, True), fill=AUBE,
           anchor="rm")
    for i in range(W - 56):
        t = i / (W - 57)
        d.line([(28 + i, 114), (28 + i, 117)], fill=tuple(int(AUBE[k] + (AURORE[k] - AUBE[k]) * t) for k in range(3)))
    return canvas


def section(canvas, y, nom, accent):
    d = ImageDraw.Draw(canvas)
    d.polygon([(28, y + 18), (38, y + 8), (48, y + 18), (38, y + 28)], fill=accent)
    d.text((60, y - 2), nom, font=titre(30), fill=TEXTE)


def grille(canvas, images, items, y, cols):
    d = ImageDraw.Draw(canvas)
    gap = 14
    cw = (W - 56 - gap * (cols - 1)) // cols
    ch = 292
    for n, (key, nom) in enumerate(items):
        x = 28 + (n % cols) * (cw + gap)
        yy = y + (n // cols) * (ch + gap)
        d.rounded_rectangle([x, yy, x + cw, yy + ch], 12, outline=BORD, width=2)
        d.rounded_rectangle([x + 8, yy + 8, x + cw - 8, yy + ch - 52], 8, fill=(27, 37, 62))
        k = 13
        canvas.alpha_composite(agrandi(images[key], k), (x + (cw - 16 * k) // 2, yy + 16))
        case(canvas, images[key], x + cw - 8 - 56 - 2, yy + ch - 52 - 56 - 2, 3)
        d = ImageDraw.Draw(canvas)
        size = 22
        while d.textlength(nom, font=texte(size, True)) > cw - 16:
            size -= 1
        d.text((x + cw / 2, yy + ch - 26), nom, font=texte(size, True), fill=TEXTE, anchor="mm")
    return y + ((len(items) + cols - 1) // cols) * (ch + gap)


def barre(canvas, images, keys, y, label):
    """Toutes les icônes à la taille du jeu, côte à côte : les silhouettes doivent se distinguer."""
    d = ImageDraw.Draw(canvas)
    d.text((30, y), label, font=texte(21, True), fill=AURORE)
    for n, key in enumerate(keys):
        case(canvas, images[key], 28 + (n % 28) * 55, y + 34 + (n // 28) * 55, 3)
    return y + 34 + ((len(keys) + 27) // 28) * 55 + 14


def planche(images, out, fichier, sous_titre, sections, extra=None, extra_h=0):
    keys = [k for _, _, items, _ in sections for k, _ in items]
    h = 136 + sum(54 + ((len(i) + c - 1) // c) * 306 for _, _, i, c in sections) \
        + 48 + ((len(keys) + 27) // 28) * 55 + extra_h + 16
    canvas = fond(h, sous_titre)
    y = 136
    for nom, accent, items, cols in sections:
        section(canvas, y, nom, accent)
        y = grille(canvas, images, items, y + 48, cols) + 6
    y = barre(canvas, images, keys, y, "À la taille du jeu")
    if extra:
        extra(canvas, y)
    path = out / fichier
    canvas.convert("RGB").save(path, optimize=True)
    print(path, canvas.size, path.stat().st_size // 1024, "Ko")


def composer(images, roses, out):
    out.mkdir(parents=True, exist_ok=True)
    violet = (172, 160, 246)
    planche(images, out, "objets_1_coeurs_reliques.png", "Les trois Cœurs des Gardiens et les onze reliques", [
        ("Cœurs", AURORE, [("seve_heart", "Cœur de Sève"), ("gear_heart", "Cœur d'Engrenage"),
                           ("stellar_heart", "Cœur stellaire")], 5),
        ("Reliques", violet, [
            ("sap_talisman", "Talisman de la Sève"), ("gear_bracer", "Brassard de l'Engrenage"),
            ("broken_astrolabe", "Astrolabe brisé"), ("echo_crown", "Couronne de l'Écho"),
            ("bramble_thorn", "Épine du Roncier"), ("rogue_core", "Noyau dévoyé"),
            ("herald_plume", "Plume du Héraut"), ("seve_lens", "Lentille de Sève"),
            ("breath_pearl", "Perle d'apnée"), ("wanderer_ring", "Anneau de l'Éveillé"),
            ("fusion_ring", "Anneau de Fusion"), ("empty_relic_slot", "Emplacement vide (Curios)")], 6)])
    planche(images, out, "objets_2_fusion_messagers.png", "Fusion et améliorations des Messagers", [
        ("Fusion", AUBE, [
            ("fusion_alloy_ingot", "Alliage de fusion"), ("stellar_alloy_ingot", "Alliage stellaire"),
            ("fusion_engine", "Moteur de Fusion"), ("fusion_tank", "Réservoir de Fusion"),
            ("fusion_plating", "Blindage de Fusion"), ("messenger_upgrade_speed_ultimate", "Ultime : vitesse"),
            ("messenger_upgrade_cargo_ultimate", "Ultime : soute"),
            ("messenger_upgrade_dimensional_ultimate", "Ultime : saut dimensionnel")], 4),
        ("Messagers", AURORE, [
            ("messenger_speed_upgrade_1", "Vitesse I"), ("messenger_speed_upgrade_2", "Vitesse II"),
            ("messenger_speed_upgrade_3", "Vitesse III"), ("messenger_swarm_upgrade", "Essaim"),
            ("messenger_cargo_upgrade_1", "Soute I"), ("messenger_cargo_upgrade_2", "Soute II"),
            ("messenger_cargo_upgrade_3", "Soute III"),
            ("messenger_dimensional_jump_upgrade", "Saut dimensionnel")], 4)])

    def rose(canvas, y):
        d = ImageDraw.Draw(canvas)
        d.text((30, y), "Boussole de résonance : les 32 positions de l'aiguille", font=texte(21, True), fill=AURORE)
        for n in range(32):
            case(canvas, roses[(16 + n) % 32], 28 + (n % 16) * 97, y + 34 + (n // 16) * 62, 3)

    planche(images, out, "objets_3_codex_divers.png", "Codex, ressources, taverne et œufs des Sentinelles", [
        ("Codex", violet, [
            ("resonance_compass", "Boussole de résonance"), ("codex_plan", "Plan"), ("chronicles_book", "Chroniques"),
            ("codex_fragment_seve", "Fragment : Sève"), ("codex_fragment_engrenage", "Fragment : Engrenage"),
            ("codex_fragment_etoiles", "Fragment : Étoiles"), ("codex_fragment_neutre", "Fragment : neutre")], 4),
        ("Ressources et taverne", AUBE, [
            ("sap_crystal", "Sève cristallisée"), ("raw_fusionite", "Fusionite brute"),
            ("refined_fusionite", "Fusionite raffinée"), ("tavern_drink", "Boisson de la taverne"),
            ("tavern_meal", "Plat de la taverne")], 5),
        ("Œufs d'apparition", AURORE, [
            ("sentinel_warden_spawn_egg", "Œuf : gardienne"), ("sentinel_sapcaster_spawn_egg", "Œuf : à Sève"),
            ("sentinel_drone_spawn_egg", "Œuf : drone"), ("sentinel_colossus_spawn_egg", "Œuf : colosse")], 5)],
        extra=rose, extra_h=166)


if __name__ == "__main__":
    import icones
    composer(*icones.ecrire(), Path(sys.argv[1]))
