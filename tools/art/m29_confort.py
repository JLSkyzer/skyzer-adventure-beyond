"""Entrepôt (M29) : gyrophare du Garage, textes du confort et des droits. Dessins originaux.

    py -I tools/art/m29_confort.py [textes]
"""
import importlib.util
import json
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent


def load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


b = load("m25_fabriquer")
m = b.m
LIT = {"forge_data": {"block_light": 15, "sky_light": 15}}
# éteint, orange qui respire, rouge qui claque
GLASS = {"off": ((44, 52, 70),), "waiting": ((255, 176, 46), (196, 112, 18)), "stuck": ((255, 74, 58), (110, 18, 20))}
PACE = {"waiting": 16, "stuck": 7}


def textures():
    folder = m.ASSETS / "textures/block"
    for name, tones in GLASS.items():
        im = Image.new("RGBA", (8, 8 * len(tones)))
        for i, c in enumerate(tones):
            for y in range(8):
                for x in range(8):
                    k = 1.25 if x in (1, 2) and y < 6 else .72 if x == 7 or y == 7 else 1
                    im.putpixel((x, i * 8 + y), tuple(min(255, int(v * k)) for v in c) + (255,))
        im.save(folder / f"warehouse_beacon_{name}.png")
        if len(tones) > 1:
            (folder / f"warehouse_beacon_{name}.png.mcmeta").write_text(json.dumps({"animation": {"frametime": PACE[name], "interpolate": name == "waiting"}}), "utf-8")


def models():
    base = json.loads((m.MODELS / "warehouse_garage.json").read_text("utf-8"))
    for name in GLASS:
        lit = LIT if name != "off" else {}
        glass = {**m.f("beacon"), **lit}
        model = {"parent": m.NS + "warehouse_garage", "textures": {"beacon": m.NS + f"warehouse_beacon_{name}"}, "elements": json.loads(json.dumps(base["elements"]))}
        if name != "off":  # le liseré au-dessus de la porte prend la même couleur : il se voit même sous un rack
            model["elements"][-1]["faces"]["north"] = dict(glass)
        model["elements"] += [m.el([11, 16, 1], [15, 16.8, 5], {s: m.f("steel") for s in ("north", "south", "east", "west", "up")}),
                              m.el([11.7, 16.8, 1.7], [14.3, 19.4, 4.3], {s: {**glass, "uv": [0, 0, 16, 16]} for s in ("north", "south", "east", "west", "up")})]
        (m.MODELS / f"warehouse_garage_{name}.json").write_text(json.dumps(model, indent=1), "utf-8")
    m.state("warehouse_garage", {"variants": {f"beacon={name},facing={d}": m.rotated(f"warehouse_garage_{name}", d) for name in GLASS for d in m.ROT}})
    m.item("warehouse_garage", "warehouse_garage_off")


W = "skyzer_beyond.warehouse."
R = "skyzer_beyond.crew.ui.right."
b.TEXTS = {
    W + "denied.see": ("Tu n'as pas accès à cet Entrepôt.", "You don't have access to this Warehouse."),
    W + "denied.deposit": ("Tu ne peux rien déposer ici.", "You can't deposit anything here."),
    W + "denied.take": ("Tu ne peux rien prendre ici.", "You can't take anything here."),
    W + "denied.craft": ("Tu ne peux rien faire fabriquer ici.", "You can't have anything made here."),
    W + "denied.manage": ("Tu ne peux rien régler ici.", "You can't change settings here."),
    W + "right.see": ("Voir", "See"),
    W + "right.deposit": ("Déposer", "Deposit"),
    W + "right.take": ("Prendre", "Take"),
    W + "right.craft": ("Fabriquer", "Craft"),
    W + "right.manage": ("Régler", "Manage"),
    R + "warehouse": ("Entrepôt", "Warehouse"),
    R + "warehouse_see": ("Voir", "See"),
    R + "warehouse_deposit": ("Déposer", "Deposit"),
    R + "warehouse_take": ("Prendre", "Take"),
    R + "warehouse_craft": ("Fabriquer", "Craft"),
    R + "warehouse_manage": ("Régler", "Manage"),
    W + "rank.recruit": ("Recrue", "Recruit"),
    W + "rank.member": ("Équipier", "Member"),
    W + "rank.second": ("Second", "Second"),
    W + "rank.captain": ("Capitaine", "Captain"),
    W + "access": ("Accès", "Access"),
    W + "access.crew": ("Les rangs de l'Équipage décident. Ça se règle dans sa page, au chapitre Droits.", "Crew ranks decide. Change them on the crew page, under Rights."),
    W + "access.open": ("Cet Entrepôt n'est à personne : tout le monde peut s'en servir.", "This Warehouse belongs to no one: anyone can use it."),
    W + "access.none": ("Personne d'autre que toi.", "Nobody but you."),
    W + "access.name": ("Pseudo", "Player name"),
    W + "access.add": ("Ajouter", "Add"),
    W + "access.expel": ("Retirer", "Remove"),
    W + "access.unknown": ("Joueur inconnu.", "Unknown player."),
    W + "access.many": ("La liste est pleine.", "The list is full."),
    W + "basket.add": ("Mettre au panier", "Add to basket"),
    W + "basket.remove": ("enlever", "remove"),
    W + "basket.keep": ("Garder ce panier", "Keep this basket"),
    W + "basket.ask": ("Demander (%s)", "Request (%s)"),
    W + "basket.name": ("Nom, puis Entrée", "Name, then Enter"),
    W + "basket.drop": ("Oublier ce panier", "Forget this basket"),
    W + "basket.kept": ("Panier gardé.", "Basket kept."),
    W + "basket.many": ("Huit paniers au plus : oublies-en un.", "Eight baskets at most: forget one."),
    W + "basket.full": ("Le Hub n'a pas la place pour tout : une partie arrive.", "The Hub can't hold it all: part of it is on the way."),
    W + "basket.partial": ("Il en manque : le reste arrive.", "Some is missing: the rest is on the way."),
    W + "alert.basket": ("%s objets différents t'attendent au Hub.", "%s different items are waiting at the Hub."),
    W + "alert.away": ("Fabriqué en ton absence", "Made while you were away"),
    W + "alert.away.more": ("%s × %s, et %s autres objets", "%s × %s, and %s other items"),
    W + "alert.soon": ("Bientôt vide", "Running out"),
    W + "alert.soon.item": ("%s : moins d'un jour", "%s: less than a day"),
    W + "alert.crowded": ("Racks presque pleins", "Racks almost full"),
    W + "alert.crowded.now": ("%s %% des cases sont prises.", "%s%% of the slots are taken."),
    W + "panel.fill": ("Racks remplis : %s", "Racks filled: %s"),
    W + "port.state.full": ("Plus de place dans les racks.", "No room left in the racks."),
    W + "port.except": ("Sauf", "Except"),
    W + "port.except.tip": ("Tout, sauf les objets choisis", "Everything except the chosen items"),
    W + "port.wear": ("Usés", "Worn"),
    W + "port.wear.tip": ("Peu importe l'usure des outils et armures", "Ignore wear on tools and armor"),
    W + "port.up_to": ("Au plus", "At most"),
    W + "port.up_to.out": ("Ne pas dépasser cette quantité dans l'inventaire collé", "Don't go over this amount in the attached inventory"),
    W + "port.up_to.in": ("Ne pas dépasser cette quantité dans l'Entrepôt", "Don't go over this amount in the Warehouse"),
    W + "port.but": ("tout sauf ça", "everything but these"),
    W + "wish.place": ("À poser :", "To place:"),
}


if __name__ == "__main__":
    if "textes" not in sys.argv:
        textures()
        models()
    b.texts()
    print("ok")
