"""Textures peintes au pixel : icônes d'objets, blocs lunaires, corps célestes. Rien n'est lu, tout est tracé ici."""
import math

import numpy as np
from PIL import Image

COULEURS = {
    "k": (11, 15, 26), "K": (34, 40, 62), "d": (58, 66, 94), "m": (104, 116, 150), "l": (160, 174, 205),
    "w": (232, 238, 252), "a": (62, 230, 196), "A": (30, 138, 128), "o": (255, 122, 69), "O": (172, 70, 52),
    "y": (255, 196, 108), "Y": (186, 128, 60), "v": (127, 119, 221), "V": (74, 66, 142), "p": (170, 164, 240),
    "c": (130, 220, 240), "C": (66, 138, 176), "b": (148, 108, 78), "B": (96, 68, 54), "r": (255, 150, 120),
    "u": (138, 107, 255), "U": (62, 44, 122),
}

ICONES = {
    "oxygen_mask": ["................", "................", "...kkkkkkkkkk...", "..kmllllllllmk..",
                    ".kmlcccccccclmk.", ".kdcwwccccccCdk.", "kBdcwcccccccCdBk", "kBdccccccccCCdBk",
                    ".kdCCCCCCCCCCdk.", ".kkdmmmmmmmmdkk.", "..kkdmkaakmdkk..", "....kdkaakdk....",
                    ".....kdmmdk.....", "......kmmk......", ".......kk.......", "................"],
    "oxygen_harness": ["................", "..kk........kk..", ".kbbk......kbbk.", ".kbBk......kBbk.",
                       "..kbBk....kBbk..", "..kbBk....kBbk..", "...kbBkkkkBbk...", "...kbbbmmbbbk...",
                       "...kBBmaamBBk...", "...kbBkmmkBbk...", "...kbBk..kBbk...", "..kbBk....kBbk..",
                       "..kbbkkkkkkbbk..", "..kBBmbbbbmBBk..", "..kkkkkkkkkkkk..", "................"],
    "oxygen_tank": ["......kkkk......", ".....kllmmk.....", "......kmmk......", "....kkkkkkkk....",
                    "...kaaaaaaaAk...", "..kawaaaaaaAAk..", "..kawaaaaaaaAk..", "..kllllllllmmk..",
                    "..kawakkkkaaAk..", "..kawakwakaaAk..", "..kllllllllmmk..", "..kawaaaaaaaAk..",
                    "..kaaaaaaaaAAk..", "...kAAAAAAAAk...", "....kkkkkkkk....", "................"],
    "parachute_module": ["................", ".....kkkkkk.....", "...kkoowwaakk...", "..koooowwaaaak..",
                         ".kooookwwkaaaak.", ".kOOk.kwwk.kAAk.", "..kk..kkkk..kk..", "...m...ml...m...",
                         "....m..ml..m....", ".....m.ml.m.....", "......kkkk......", ".....kmllmk.....",
                         ".....kdmmdk.....", ".....kdaadk.....", ".....kkkkkk.....", "................"],
    "propulsor_module": ["................", "..kkkk....kkkk..", ".kllmmk..kllmmk.", ".klmmdkkkklmmdk.",
                         ".klmmdkmmklmmdk.", ".klwmdkaaklwmdk.", ".klmmdkmmklmmdk.", ".klmmdkkkklmmdk.",
                         "..kKKk....kKKk..", ".kKKKKk..kKKKKk.", "..kyyk....kyyk..", "..kyok....kyok..",
                         "...oo......oo...", "...Oo......oO...", "....O......O....", "................"],
    "thermal_padding_module": ["................", "...kkk....kkk...", "..kyyyk..kyyyk..", ".kyYyyykkyyyYyk.",
                               ".kyyyyyyyyyyyyk.", ".kkyyYyyyyYyykk.", "...kYyyooyyYk...", "...kyyyooyyyk...",
                               "...kYyyyyyyYk...", "...kyyYyyYyyk...", "...kYyyyyyyYk...", "...kyyyYYyyyk...",
                               "...kYYYYYYYYk...", "....kkkkkkkk....", "................", "................"],
    "fusion_suit_helmet": ["................", ".....kkkkkk.....", "...kkvvyyvvkk...", "..kvppvyyvvvVk..",
                           "..kvpvvyyvvvVk..", ".kvvyyyyyyyyvVk.", ".kvyccccccccyVk.", ".kvycwcccccCyVk.",
                           ".kvycccccccCyVk.", ".kVyCCCCCCCCyVk.", ".kVVyyyyyyyyVVk.", "..kVVVkaakVVVk..",
                           "...kKKkkkkKKk...", "....kkk..kkk....", "................", "................"],
    "fusion_suit_chest": ["................", ".kkkk......kkkk.", "kyyyvkkkkkkvyyyk", "kvpvvyyKKyyvvvVk",
                          "kVvvvvvyyvvvvVVk", "kkVkvvyooyvvkVkk", "kvvkvyorroyvkvVk", "kaakvyorroyvkaak",
                          "kVVkvvyooyvvkVVk", "kyykVvvyyvvVkyyk", "kkkkKKyyyyKKkkkk", "...kVvvVVvvVk...",
                          "...kVvVVVVvVk...", "...kyyyooyyyk...", "....kkkkkkkk....", "................"],
    "fusion_suit_legs": ["................", "...kkkkkkkkkk...", "...kyyyooyyyk...", "...kKKKKKKKKk...",
                         "...kvpvVVvvVk...", "...kvvvkkvvVk...", "...kavVk.kvak...", "...kyyyk.kyyk...",
                         "...kvpVk.kvVk...", "...kvvVk.kvVk...", "...kaaVk.kaak...", "...kvvVk.kvVk...",
                         "...kVVVk.kVVk...", "...kKKKk.kKKk...", "...kkkkk.kkkk...", "................"],
    "fusion_suit_boots": ["................", "................", "................", "..kkkk....kkkk..",
                          "..kyyk....kyyk..", "..kvVk....kvVk..", "..kvVk....kvVk..", "..kaak....kaak..",
                          "..kpvk....kpvk..", ".kvvvk....kvvvk.", "kpvvVkk..kkVvvpk", "kyyyyyk..kyyyyyk",
                          "kKaaaKk..kKaaaKk", "kkkkkkk..kkkkkkk", "................", "................"],
    "tier_5_rocket": [".......oo.......", ".......yy.......", "......kyyk......", "......kvVk......",
                      ".....kvpvVk.....", ".....kvaavk.....", ".....kyyyyk.....", ".....kvccVk.....",
                      ".....kvcCVk.....", ".....kyyyyk.....", ".....kvpvVk.....", "...kkkaaaakkk...",
                      "..kVVkvvvvkVVk..", "..kVkkYYYYkkVk..", "..kk..kyyk..kk..", ".......oo......."],
    "regolith_fleece": ["................", "......kkk.......", "....kkwwlkkk....", "...kwwwllwwlk...",
                        "..kwwllwwwllk...", "..kwllwwwwwwlkk.", ".kllwwwwllwwwwlk", ".kwwwwlllwwwllmk",
                        ".kwwllwwwwwlllmk", "..kllwwwwwllwlk.", "..kmllwwllwwlmk.", "...kmmlllwllmk..",
                        "....kkmmmmmkk...", "......kkkkk.....", "................", "................"],
    "skimmer_membrane": ["................", "..kk............", "..kykkk.........", "..kroyykkk......",
                         "..kyrrooyykk....", "..kroryrrooyk...", "..kroryorrrryk..", "..kroryorooorrk.",
                         "..kroOyorrOroOk.", "..kyOOkyrOkroOk.", "..kyk..kyk.kyOk.", "..kk....k...kk..",
                         "................", "................", "................", "................"],
    "umbral_essence": ["................", ".......u........", ".......u....u...", "......uu........",
                       ".....kkkkkk.....", "....kUUUuuUk....", "...kUuuuUUUUk...", "..kUuwwuUUkUUk..",
                       "..kUuwuUUkkkUk..", "..kUuuUUkuukUk..", "..kUUUUUkuwkUk..", "...kUUUUUkkUk...",
                       "....kkUUUUkk....", "......kkkk......", "................", "................"],
    "space_tab": ["................", "......kkkk......", "....kkaaaakk....", "...kaacccccak...",
                  "...kacwwccCak...", "..kaacwcccCaak..", "..kaaccccCCaak..", "...kaCCCCCCak...",
                  "....kaaaaaak....", "...kkkAAAAkkk...", "..kyyk.aa.kyyk..", "..kyoaaaaaaoyk..",
                  "..kkkAAAAAAkkk..", "....kkkkkkkk....", "................", "................"],
}


def icone(nom):
    rows = ICONES[nom]
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (nom, [len(r) for r in rows])
    a = np.zeros((16, 16, 4), np.uint8)
    for y, line in enumerate(rows):
        for x, ch in enumerate(line):
            if ch != ".":
                a[y, x] = (*COULEURS[ch], 255)
    return Image.fromarray(a, "RGBA")


# ------------------------------------------------------------------ blocs

def _grain(rng, base, amp, n=16):
    a = np.zeros((n, n, 3), np.float32) + base
    a += rng.integers(-amp, amp + 1, (n, n))[..., None]
    return a


def _px(a, x, y, c):
    a[y % a.shape[0], x % a.shape[1]] = c


def _creux(a, x, y, r, ombre, rebord):
    """Petit cratère : ombre en haut à gauche, lèvre claire en bas à droite ; raccord sur les bords."""
    for dy in range(-r - 1, r + 2):
        for dx in range(-r - 1, r + 2):
            d = math.hypot(dx, dy)
            if d <= r - .4:
                _px(a, x + dx, y + dy, ombre if dx + dy <= 0 else tuple((np.array(ombre) + 14).tolist()))
            elif d <= r + .5 and dx + dy > 0:
                _px(a, x + dx, y + dy, rebord)


def _veine(rng, a, x, y, length, c):
    for _ in range(length):
        _px(a, x, y, c)
        x += int(rng.integers(-1, 2))
        y += 1 if rng.random() < .6 else 0


def _cristal(a, x, y, big):
    shape = [".w.", "waA", "aaA", ".A."] if big else ["wa", "aA"]
    for j, line in enumerate(shape):
        for i, ch in enumerate(line):
            if ch != ".":
                _px(a, x + i, y + j, COULEURS[ch])
    for i in range(len(shape[0])):
        _px(a, x + i, y + len(shape), COULEURS["K"])


# nombre de textures de chaque sol (la première est celle de la planche validée)
VARIANTES = {"lunar_regolith": 4, "lunar_stone": 3, "lunar_deepstone": 3}
CRATERES = (((4, 4, 2), (12, 11, 2), (11, 2, 1), (3, 13, 1)), ((9, 6, 2), (2, 12, 1)), (),
            ((6, 10, 1), (13, 3, 1), (1, 2, 1)))


def bloc(nom, seed=7, variante=0):
    rng = np.random.default_rng(seed + sum(map(ord, nom)) + 101 * variante)
    if nom == "lunar_regolith":
        a = _grain(rng, (142, 152, 168), 9)
        for _ in range(16):
            _px(a, int(rng.integers(16)), int(rng.integers(16)), (172, 182, 198) if rng.random() < .5 else (112, 120, 138))
        for x, y, r in CRATERES[variante]:
            _creux(a, x, y, r, (112, 120, 138), (180, 190, 206))
    elif nom in ("lunar_stone", "lunar_fusionite_ore"):
        a = _grain(rng, (95, 104, 120), 5)
        for teinte, taches, pas in (((80, 89, 105), 5, 9), ((110, 120, 138), 4, 7)):
            for _ in range(taches):                           # plaques irrégulières, raccordées aux bords
                x, y = int(rng.integers(16)), int(rng.integers(16))
                for _ in range(pas):
                    _px(a, x, y, teinte)
                    _px(a, x + 1, y, teinte)
                    x += int(rng.integers(-1, 2))
                    y += int(rng.integers(-1, 2))
        if nom == "lunar_fusionite_ore":
            for x, y, big in ((2, 2, True), (10, 4, False), (5, 10, False), (11, 10, True)):
                _cristal(a, x, y, big)
    elif nom == "lunar_deepstone":
        a = _grain(rng, (60, 66, 82), 5)
        for y in (2, 7, 12):
            for x in range(16):
                yy = y + int(round(math.sin(x * math.pi / 8 + y)))
                _px(a, x, yy, (42, 46, 62))
                _px(a, x, yy + 1, (76, 84, 104))
        for _ in range(5):
            _px(a, int(rng.integers(16)), int(rng.integers(16)), (104, 112, 140))
    elif nom == "fusionite_meteorite":
        a = _grain(rng, (46, 38, 54), 8)
        for x, y, n in ((1, 0, 12), (9, 3, 11), (13, 10, 8), (3, 9, 8)):
            _veine(rng, a, x, y, n, (196, 90, 52))
        for x, y in ((3, 3), (9, 9), (12, 1)):
            _cristal(a, x, y, True)
        _creux(a, 4, 13, 2, (30, 24, 38), (82, 70, 94))
    else:
        debris = nom.endswith("debris")
        base = (92, 86, 84) if debris else (176, 128, 82)
        a = _grain(rng, base, 7)
        edge, light = tuple(int(c * .6) for c in base), tuple(min(255, int(c * 1.28)) for c in base)
        for i in range(16):
            _px(a, i, 0, light)
            _px(a, 0, i, light)
            _px(a, i, 15, edge)
            _px(a, 15, i, edge)
            _px(a, i, 8, edge)
            _px(a, i, 9, light)
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13), (2, 6), (13, 11)):
            _px(a, x, y, (232, 214, 180) if not debris else (140, 132, 130))
            _px(a, x + 1, y + 1, edge)
        if debris:
            for x, y, n in ((6, 1, 9), (10, 6, 9)):
                _veine(rng, a, x, y, n, (20, 18, 26))
            for x in range(4, 12):
                for y in range(10, 13):
                    if rng.random() < .7:
                        _px(a, x, y, (30, 26, 34))
        else:
            for x in range(5, 11):
                for y in range(2, 7):
                    d = math.hypot(x - 7.5, y - 4)
                    if d < 2.9:
                        _px(a, x, y, COULEURS["k"] if d > 2 else COULEURS["a"] if d > .8 else COULEURS["w"])
            for x in range(4, 12, 2):
                _px(a, x, 11, (255, 122, 69))
                _px(a, x, 12, (172, 70, 52))
    out = np.dstack([np.clip(a, 0, 255), np.full((16, 16), 255)]).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


BLOCS = ["lunar_regolith", "lunar_stone", "lunar_deepstone", "lunar_fusionite_ore", "fusionite_meteorite",
         "messenger_wreck", "messenger_wreck_debris"]


# ------------------------------------------------------------------ corps célestes (256 px)

def _bruit(rng, n, taille):
    petit = Image.fromarray((rng.random((taille, taille)) * 255).astype(np.uint8))
    return np.asarray(petit.resize((n, n), Image.BICUBIC), np.float32) / 255.0


def _fractal(seed, n):
    rng = np.random.default_rng(seed)
    return sum(_bruit(rng, n, t) * w for t, w in ((6, .5), (14, .27), (32, .15), (72, .08)))


def _grille(n):
    y, x = np.mgrid[0:n, 0:n].astype(np.float32)
    return x - (n - 1) / 2, y - (n - 1) / 2


def _lerp(a, b, t):
    t = np.clip(t, 0, 1)[..., None]
    return np.array(a, np.float32) * (1 - t) + np.array(b, np.float32) * t


def soleil(n=256):
    x, y = _grille(n)
    r = np.hypot(x, y) / (n / 2)
    ang = np.arctan2(y, x)
    bruit = _fractal(3, n)
    coeur = .46
    rgb = _lerp((255, 244, 214), (255, 176, 88), (r / coeur) ** 3 + (bruit - .5) * .9)
    couronne = np.clip(1 - (r - coeur) / (1 - coeur), 0, 1) ** 2.2
    rayons = .75 + .25 * np.sin(ang * 12) * np.sin(ang * 5 + 1.7)
    alpha = np.where(r <= coeur, 1.0, couronne * rayons * .9)
    rgb = np.where((r <= coeur)[..., None], rgb, _lerp((255, 122, 69), (255, 196, 108), couronne))
    return Image.fromarray(np.dstack([rgb, alpha * 255]).astype(np.uint8), "RGBA")


def lune(n=256):
    x, y = _grille(n)
    R = n * .42
    r = np.hypot(x, y) / R
    rgb = _lerp((112, 122, 144), (178, 188, 208), _fractal(11, n) * 1.5 - .25)
    rng = np.random.default_rng(5)
    for _ in range(46):
        cx, cy = rng.uniform(-R, R), rng.uniform(-R, R)
        cr = rng.uniform(.025, .13) * R * (1 if rng.random() > .12 else 2)
        d = np.hypot(x - cx, y - cy) / cr
        side = ((x - cx) + (y - cy)) / (cr * 1.4)
        rgb = np.where((d < 1)[..., None], rgb * (.78 + .2 * np.clip(side, -1, 1))[..., None], rgb)
        rgb = np.where(((d >= 1) & (d < 1.22))[..., None], rgb * (1.12 - .12 * np.clip(side, -1, 1))[..., None], rgb)
    veine = np.clip(1 - np.abs(_fractal(23, n) - .5) * 55, 0, 1) * (_fractal(29, n) > .52)
    rgb = rgb * (1 - veine[..., None] * .75) + np.array((62, 230, 196)) * veine[..., None] * .75
    ombre = np.clip(((x * .75 + y * .66) / R + .55), 0, 1)[..., None]
    rgb = rgb * (1.1 - ombre * .72)
    alpha = np.clip((1 - r) * R, 0, 1)
    return Image.fromarray(np.dstack([np.clip(rgb, 0, 255), alpha * 255]).astype(np.uint8), "RGBA")


def cite(n=256):
    """La Cité Figée : planète violette prise dans les glaces, villes éteintes sauf quelques feux, anneau."""
    x, y = _grille(n)
    R = n * .30
    r = np.hypot(x, y) / R
    bruit = _fractal(41, n)
    rgb = _lerp((66, 54, 128), (150, 140, 232), bruit * 1.7 - .35)
    glace = np.clip((np.abs(y) / R - .55) * 3 + (bruit - .5) * 2, 0, 1)[..., None]
    rgb = rgb * (1 - glace) + np.array((214, 226, 250)) * glace
    fissure = np.clip(1 - np.abs(_fractal(43, n) - .5) * 42, 0, 1)[..., None]
    rgb = rgb * (1 - fissure * .7) + np.array((190, 236, 255)) * fissure * .7
    ombre = np.clip(((x * .8 + y * .6) / R + .35), 0, 1)
    rgb = rgb * (1.12 - ombre[..., None] * .82)
    rng = np.random.default_rng(9)
    feux = (rng.random((n, n)) < .035) & (_fractal(47, n) > .56) & (ombre > .55)
    rgb = np.where(feux[..., None], np.array((255, 180, 100), np.float32), rgb)
    planete = np.clip((1 - r) * R, 0, 1)
    out = np.dstack([np.clip(rgb, 0, 255), planete * 255])
    # anneau incliné : devant la planète en bas, derrière en haut
    c, s = math.cos(math.radians(-16)), math.sin(math.radians(-16))
    u, v = x * c + y * s, -x * s + y * c
    e = np.hypot(u, v / .27) / R
    bandes = ((e > 1.28) & (e < 1.46)) * .9 + ((e > 1.50) & (e < 1.66)) * .55 + ((e > 1.18) & (e < 1.23)) * .45
    devant = (v > 0) | (r > 1)
    a = bandes * devant
    teinte = _lerp((185, 174, 245), (232, 238, 252), (e - 1.2) * 2.2)
    fond = out[..., 3] / 255.0
    na = a + fond * (1 - a)
    col = (teinte * a[..., None] + out[..., :3] * (fond * (1 - a))[..., None]) / np.maximum(na, 1e-4)[..., None]
    return Image.fromarray(np.dstack([np.clip(col, 0, 255), na * 255]).astype(np.uint8), "RGBA")
