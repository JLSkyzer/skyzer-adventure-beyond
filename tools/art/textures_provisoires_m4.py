"""Textures PROVISOIRES du jalon M4 (Comptoir), en attendant les modèles Blockbench validés par Killian (plan M4, tâche 3).

Génère un PNG 16 x 16 par bloc, à la DA : pierre sombre, filets dorés #c9850a, point de lueur cyan #38bdf8.
Usage : python tools/art/textures_provisoires_m4.py   (écrit dans src/main/resources/assets/skyzer_beyond/textures/block/)

PÉRIMÉ : script gardé pour mémoire. Il n'écrit plus que les fichiers absents et n'écrase jamais rien.
"""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/skyzer_beyond/textures/block"
STONE = [(22, 27, 34, 255), (27, 33, 41, 255), (18, 22, 29, 255), (31, 38, 48, 255)]
GOLD = (201, 133, 10, 255)
CYAN = (56, 189, 248, 255)


def comptoir():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = STONE[(x * 7 + y * 13 + (x * y) % 5) % 4]
    for i in range(16):  # cadre doré
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            px[x, y] = GOLD
    for x in range(3, 13):  # filet horizontal sous le plateau
        px[x, 4] = GOLD
    # hexagone double, losange central doré et point cyan
    hexa = [(6, 7), (7, 6), (8, 6), (9, 7), (9, 8), (8, 9), (7, 9), (6, 8)]
    for (x, y) in hexa:
        px[x, y] = GOLD
    px[7, 7] = px[8, 7] = px[7, 8] = px[8, 8] = CYAN
    for x in range(3, 13):
        px[x, 12] = GOLD
    return im


def terminal(accent):
    """Terminal de Messager : pierre sombre, cadre doré, écran cyan (commande) ou ambre (expédition)."""
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = STONE[(x * 5 + y * 11 + (x * y) % 3) % 4]
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            px[x, y] = GOLD
    for y in range(3, 9):  # écran : fond sombre, trois « lignes de texte » à la couleur du terminal
        for x in range(3, 13):
            px[x, y] = (10, 24, 36, 255)
    for y, fin in ((4, 11), (5, 8), (7, 10)):
        for x in range(4, fin):
            px[x, y] = accent
    for x in range(3, 13):
        px[x, 10] = GOLD
    return im


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for nom, image in (("comptoir", comptoir()), ("terminal_commande", terminal(CYAN)), ("shipping_terminal", terminal(GOLD))):
        if not (OUT / f"{nom}.png").exists():
            image.save(OUT / f"{nom}.png")
            print("écrit :", OUT / f"{nom}.png")
