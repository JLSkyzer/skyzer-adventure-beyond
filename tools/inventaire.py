"""Textures de l'inventaire (survie et créatif) : dessin propre au mod, aux coordonnées qu'attend Minecraft.

Usage : py -I tools/inventaire.py
"""
import os
import random

from PIL import Image

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
SORTIE = os.path.join(RACINE, "src/main/resources/assets/skyzer_beyond/textures/gui/inventory")

OUTLINE, RIM = (44, 56, 80), (30, 40, 60)
TOP, BOTTOM = (24, 32, 50), (14, 19, 31)
SLOT, SLOT_TOP, SLOT_EDGE = (9, 13, 22), (5, 8, 14), (41, 53, 77)
BAR_EDGE = (92, 62, 54)
DAWN, DAWN_DIM, PEACH = (255, 122, 69), (150, 76, 50), (255, 201, 168)
MINT = (62, 230, 196)


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


class Sheet:
    def __init__(self):
        self.im = Image.new("RGBA", (256, 256))
        self.px = self.im.load()

    def put(self, x, y, c, a=255):
        self.px[x, y] = tuple(c) + (a,)

    def rect(self, x, y, w, h, c, a=255):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.put(i, j, c, a)

    def frame(self, x, y, w, h, c):
        self.rect(x, y, w, 1, c)
        self.rect(x, y + h - 1, w, 1, c)
        self.rect(x, y, 1, h, c)
        self.rect(x + w - 1, y, 1, h, c)

    def diamond(self, cx, cy, r, c, clip=None):
        for j in range(-r, r + 1):
            for i in range(-(r - abs(j)), r - abs(j) + 1):
                if clip is None or (clip[0] <= cx + i < clip[2] and clip[1] <= cy + j < clip[3]):
                    self.put(cx + i, cy + j, c)

    def panel(self, x, y, w, h, corners=True):
        """Le panneau : dégradé de nuit, filet, deux coins de cuivre (les losanges de l'identité, gardés dans le cadre)."""
        for j in range(h):
            self.rect(x, y + j, w, 1, mix(TOP, BOTTOM, j / (h - 1)))
        self.frame(x, y, w, h, OUTLINE)
        self.frame(x + 1, y + 1, w - 2, h - 2, mix(RIM, TOP, 0.4))
        for px, py in ((x, y), (x + w - 1, y), (x, y + h - 1), (x + w - 1, y + h - 1)):
            self.put(px, py, (0, 0, 0), 0)
        if corners:
            clip = (x, y, x + w, y + h)
            self.diamond(x + 1, y + 1, 3, DAWN, clip)
            self.diamond(x + w - 2, y + h - 2, 3, DAWN, clip)

    def slot(self, x, y, edge=SLOT_EDGE, w=18, h=18):
        self.rect(x, y, w, h, SLOT)
        self.rect(x + 1, y + 1, w - 2, 1, SLOT_TOP)
        self.rect(x + 1, y + 1, 1, h - 2, SLOT_TOP)
        self.frame(x, y, w, h, edge)
        for px, py in ((x, y), (x + w - 1, y), (x, y + h - 1), (x + w - 1, y + h - 1)):
            self.put(px, py, mix(edge, SLOT, 0.55))

    def grid(self, x, y, cols, rows, edge=SLOT_EDGE):
        for r in range(rows):
            for c in range(cols):
                self.slot(x + c * 18, y + r * 18, edge)

    def portrait(self, x, y, w, h):
        """Derrière le personnage : une aube sur des crêtes, quelques étoiles."""
        rnd = random.Random(7)
        horizon = h * 0.72
        for j in range(h):
            t = min(1.0, j / horizon)
            sky = mix((9, 12, 26), (46, 34, 66), min(1, t * 1.5)) if t < 0.66 else mix((46, 34, 66), (214, 104, 72), (t - 0.66) / 0.34)
            self.rect(x, y + j, w, 1, sky)
        for _ in range(w * h // 150):
            self.put(x + rnd.randrange(2, w - 2), y + rnd.randrange(2, int(h * 0.42)), mix((90, 105, 150), (232, 238, 252), rnd.random()))

        def ridge(base, rough, color, seed):
            r = random.Random(seed)
            level, target = base, base
            for i in range(w):
                if i % 5 == 0:
                    target = base + r.uniform(-rough, rough)
                level += (target - level) * 0.34
                top = int(level)
                self.rect(x + i, y + top, 1, h - top, color)
        ridge(h * 0.70, h * 0.10, (92, 54, 78), 3)
        ridge(h * 0.80, h * 0.07, (40, 32, 58), 11)
        ridge(h * 0.90, h * 0.03, (13, 17, 30), 5)
        self.frame(x, y, w, h, SLOT_EDGE)
        self.diamond(x + w // 2, y, 1, DAWN, (x, y, x + w, y + h))

    def arrow(self, x, y):
        self.rect(x, y + 3, 10, 2, DAWN_DIM)
        for k in range(5):
            self.rect(x + 9 + k, y - 1 + k, 1, 10 - 2 * k, mix(DAWN, PEACH, k / 5))

    def cross(self, x, y, c):
        for k in range(8):
            for d in (0, 1):
                self.put(x + k + d, y + k, c)
                self.put(x + 7 - k + d, y + k, c)

    def save(self, name):
        os.makedirs(SORTIE, exist_ok=True)
        self.im.save(os.path.join(SORTIE, name + ".png"), optimize=True)


def survival():
    s = Sheet()
    s.panel(0, 0, 176, 166)
    s.portrait(25, 7, 51, 72)
    s.grid(7, 7, 1, 4)
    s.slot(76, 61)
    s.grid(97, 17, 2, 2)
    s.arrow(136, 32)  # même milieu que la case du résultat (y 27 à 45)
    s.slot(153, 27, DAWN_DIM)
    s.grid(7, 83, 9, 3)
    s.grid(7, 141, 9, 1, BAR_EDGE)
    # effets actifs : large, puis réduit
    for x, y, w, h in ((0, 166, 120, 32), (0, 198, 32, 32)):
        s.panel(x, y, w, h, corners=False)
        s.rect(x + 1, y + 4, 2, h - 8, MINT)
    for x, c in ((141, OUTLINE), (165, (20, 140, 122))):
        s.rect(x, 166, 24, 24, BOTTOM)
        s.frame(x, 166, 24, 24, c)
    # bouton du livre de recettes : normal, survolé
    for y, c in ((0, OUTLINE), (19, DAWN)):
        s.rect(178, y, 20, 18, mix(TOP, BOTTOM, 0.4))
        s.frame(178, y, 20, 18, c)
        s.rect(182, y + 4, 5, 10, (32, 150, 128))
        s.rect(189, y + 4, 5, 10, (32, 150, 128))
        s.rect(183, y + 5, 4, 8, (232, 238, 252))
        s.rect(189, y + 5, 4, 8, (200, 210, 232))
        s.rect(187, y + 4, 2, 11, (20, 96, 84))
    s.save("inventory")


def creative_base():
    s = Sheet()
    s.panel(0, 0, 195, 136, corners=False)
    return s


def creative():
    for name in ("tab_items", "tab_item_search"):
        s = creative_base()
        s.grid(8, 17, 9, 5)
        s.grid(8, 111, 9, 1, BAR_EDGE)
        s.slot(174, 17, w=14, h=112)
        if name == "tab_item_search":
            s.slot(80, 4, w=90, h=12)
        s.save(name)
    s = creative_base()
    s.portrait(72, 5, 34, 45)
    for x, y in ((53, 5), (53, 32), (107, 5), (107, 32), (34, 19)):
        s.slot(x, y)
    s.grid(8, 53, 9, 3)
    s.grid(8, 111, 9, 1, BAR_EDGE)
    s.slot(172, 111, (120, 52, 52))
    s.cross(177, 116, (224, 92, 82))
    s.save("tab_inventory")

    s = Sheet()
    for col in range(7):
        x = col * 26
        # l'onglet choisi se fond dans le panneau : même teinte que le bord qu'il touche
        for y, chosen, top in ((0, False, True), (32, True, True), (64, False, False), (96, True, False)):
            joint = TOP if top else BOTTOM
            h0, h1 = (0, 28) if top else (4, 32)
            for j in range(32):
                inside = h0 <= j < h1
                if not inside and not chosen:
                    continue
                t = (j / 28 if top else (31 - j) / 28)
                body = mix(mix(joint, (40, 50, 74), 0.35), joint, min(1, t)) if chosen else mix((13, 18, 30), (17, 23, 38), t if t < 1 else 1)
                if chosen or inside:
                    s.rect(x, y + j, 26, 1, body)
            # filets : côtés, puis l'arête du dehors
            low, high = (0, 32) if chosen else (h0, h1)
            edge = OUTLINE if chosen else RIM
            s.rect(x, y + low, 1, high - low, edge)
            s.rect(x + 25, y + low, 1, high - low, edge)
            rim = y if top else y + 31
            s.rect(x, rim, 26, 1, edge)
            for px in (x, x + 25):
                s.put(px, rim, (0, 0, 0), 0)
            if chosen:
                s.rect(x + 2, rim + (1 if top else -1), 22, 2 if top else 1, DAWN)
                if not top:
                    s.rect(x + 2, rim - 2, 22, 1, DAWN)
                # raccord avec le filet du panneau, sauf contre son bord extérieur
                joint_y = y + 28 if top else y + 3
                if col != 0:
                    s.put(x, y + (30 if top else 1), mix(OUTLINE, joint, 0.5))
                    s.put(x, y + (31 if top else 0), joint)
                if col != 6:
                    s.put(x + 25, y + (30 if top else 1), mix(OUTLINE, joint, 0.5))
                    s.put(x + 25, y + (31 if top else 0), joint)
                del joint_y
    # curseur : actif, puis sans rien à faire défiler
    for x, c, e in ((232, (199, 94, 53), PEACH), (244, (34, 44, 66), OUTLINE)):
        s.rect(x, 0, 12, 15, c)
        s.frame(x, 0, 12, 15, e)
        s.diamond(x + 5, 7, 2, (11, 15, 26))
        s.diamond(x + 6, 7, 2, (11, 15, 26))
    s.save("tabs")


survival()
creative()
