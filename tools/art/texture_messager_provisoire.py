"""Texture PROVISOIRE du Messager (64 x 32), en attendant le modèle Blockbench validé par Killian (plan M4, tâche 3).

Disposition des UV de MessengerModel : corps (0,0) 6x6x6 ; rotor gauche (0,12) 6x1x6 ; rotor droit (0,19) 6x1x6.
Pierre sombre, filets dorés #c9850a, oeil cyan #38bdf8, pales violettes #a855f7 en croix.
Usage : python tools/art/texture_messager_provisoire.py

PÉRIMÉ : script gardé pour mémoire. Il n'écrit plus que les fichiers absents et n'écrase jamais rien.
"""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/skyzer_beyond/textures/entity/messenger.png"
STONE = [(22, 27, 34, 255), (27, 33, 41, 255), (18, 22, 29, 255), (31, 38, 48, 255)]
GOLD = (201, 133, 10, 255)
CYAN = (56, 189, 248, 255)
VIOLET = (168, 85, 247, 255)
VIOLET_DARK = (108, 50, 170, 255)


def fill(px, x0, y0, w, h, pick):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = pick(x, y)


def main():
    im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    px = im.load()
    # corps : 24 x 12 (dépliage d'un cube 6x6x6) en pierre, liseré doré sur le pourtour des faces
    fill(px, 0, 0, 24, 12, lambda x, y: STONE[(x * 5 + y * 11 + (x * y) % 3) % 4])
    for x in range(0, 24):
        px[x, 6] = GOLD
    # oeil cyan sur la face avant (face « north » du dépliage : x 6..11, y 6..11)
    fill(px, 8, 8, 2, 2, lambda x, y: CYAN)
    # rotors : dépliage 24 x 7
    for y0 in (12, 19):
        fill(px, 0, y0, 24, 7, lambda x, y: STONE[(x * 7 + y * 3) % 4])
        # dessus et dessous : deux pales violettes en croix, moyeu doré ; tranches : filet violet
        for x0 in (6, 12):
            for i in range(6):
                for (x, y) in ((x0 + i, y0 + 2), (x0 + i, y0 + 3), (x0 + 2, y0 + i), (x0 + 3, y0 + i)):
                    px[x, y] = VIOLET if i in (0, 5) else VIOLET_DARK
            fill(px, x0 + 2, y0 + 2, 2, 2, lambda x, y: GOLD)
        for x in range(0, 24):
            px[x, y0 + 6] = VIOLET_DARK
    OUT.parent.mkdir(parents=True, exist_ok=True)
    if not OUT.exists():
        im.save(OUT)
        print("écrit :", OUT)


if __name__ == "__main__":
    main()
