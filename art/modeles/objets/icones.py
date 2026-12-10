"""Icônes 16 x 16 des objets du lot M5/M9/M13/M15 et leurs modèles, sous art/modeles/objets/ (rien sous src/).

Usage : py art/modeles/objets/icones.py [dossier_des_planches]
Dessins neufs : chaque lettre est une couleur de la palette ; le contour est ajouté autour, teinté par le voisin.
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent

NUIT = (11, 15, 26)
P = {
    # turquoise d'aurore
    "T": (18, 102, 100), "t": (34, 164, 148), "u": (62, 230, 196), "U": (196, 255, 240),
    # aube
    "A": (142, 54, 46), "a": (204, 88, 58), "o": (255, 122, 69), "O": (255, 170, 98), "y": (255, 214, 140),
    "Y": (255, 242, 208),
    # glace
    "i": (82, 108, 164), "j": (132, 164, 216), "k": (188, 212, 248), "K": (236, 245, 255), "W": (255, 255, 255),
    # ardoise
    "S": (50, 60, 90), "s": (82, 96, 134), "r": (126, 142, 182),
    # nuit violette
    "n": (30, 32, 72), "m": (58, 56, 126), "v": (102, 92, 190), "V": (172, 160, 246),
    # fêlure
    "x": (150, 34, 72), "X": (255, 72, 104), "z": (255, 166, 182),
    # bois
    "b": (74, 46, 52), "B": (124, 80, 60), "w": (174, 124, 82),
}


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


class Grille:
    def __init__(self):
        self.p = {}

    def put(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.p[(x, y)] = c

    def rows(self, rows, x=None, y=None):
        """Colle un dessin ; centré si x/y absents."""
        w, h = max(len(r) for r in rows), len(rows)
        assert w <= 16 and h <= 16, (w, h, rows)
        x = (16 - w) // 2 if x is None else x
        y = (16 - h) // 2 if y is None else y
        for j, r in enumerate(rows):
            for i, c in enumerate(r):
                if c != "." and c != " ":
                    self.put(x + i, y + j, c)
        return self

    def image(self, contour=True):
        img = Image.new("RGBA", (16, 16))
        for (x, y), c in self.p.items():
            img.putpixel((x, y), P[c] + (255,))
        if contour:
            for y in range(16):
                for x in range(16):
                    if (x, y) in self.p:
                        continue
                    vois = [P[self.p[q]] for q in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)) if q in self.p]
                    if vois:
                        sombre = min(vois, key=sum)
                        img.putpixel((x, y), mix(sombre, NUIT, .72) + (255,))
        return img


def art(*rows):
    return Grille().rows(list(rows))


# ------------------------------------------------------------------ les trois cœurs : trois silhouettes
def coeurs():
    return {
        "seve_heart": art(
            "........UUu...",
            "......T.Uut...",
            "..uuu.tT.uuu..",
            ".uUUuuuTuuuut.",
            "uUUuuuuTuuuutt",
            "uUuuuuuTuuuutt",
            "uuuTTuuTuuTTtT",
            "uuuuuTuTuTuutT",
            ".tuuuuTTTuuuT.",
            "..tuuuuTuuuT..",
            "...tuuuTuuT...",
            "....tuuTtT....",
            ".....tuTT.....",
            "......TT......"),
        "gear_heart": art(
            "..yO......Oa..",
            ".yOOOo..oOOOa.",
            "yOyyOOooOOOOaa",
            ".OyOOOOOOOOaa.",
            "yOOOoSSSSooaAA",
            "OOOoSrUUrSoaaA",
            ".OOoSUKUuSoaa.",
            "OOOoSuUutSaaAA",
            ".OOooSttSaaaA.",
            "..OOooSSaaaA..",
            ".aAOoooaaaAAA.",
            "....OooaaA....",
            ".....ooaA.....",
            "......aA......"),
        "stellar_heart": art(
            "......KK......",
            ".o....KV....o.",
            "......KV......",
            ".....kKVv.....",
            ".....KWVv.....",
            "...kkKWWVvv...",
            "kKKKKWWWWVVVvv",
            "jjjkkWWWWvvmmm",
            "...jjkWWvmm...",
            ".....kWVm.....",
            ".....jKvm.....",
            "......Kv......",
            ".o....kv....o.",
            "......jm......"),
    }


# ------------------------------------------------------------------ Fusion
def fusion():
    return {
        "fusion_alloy_ingot": art(
            ".....yyyyyyyy.",
            "....yOOOOOuUo.",
            "...yOOOOuUuOo.",
            "..yOOOuUuOOoa.",
            ".yyyyUUyyyyaa.",
            ".OoouUuooooaA.",
            ".ooUUuoooooaA.",
            ".ouUuoooooaA..",
            ".aTtaaaaaaA..."),
        "stellar_alloy_ingot": art(
            "..........K...",
            ".........KWK..",
            "..kKKKKK..K...",
            ".kKKKKKkj.....",
            ".jjjjjjjii....",
            ".iiiiiiiii....",
            "....kKKKKKKK..",
            "...kKKUuKKkkj.",
            "...jkUuukkkji.",
            "...jjjjjjjjii.",
            "...iiiiiiiii.."),
        "fusion_engine": art(
            "..kk.....kk...",
            "..jr.....jr...",
            "..jr.....jr...",
            ".sSSSSSSSSSSs.",
            ".yOOOOOOOOOOa.",
            ".OOSSrrrrSSOa.",
            ".OSrrsSSsrrSa.",
            ".OSrsuUUusrSa.",
            ".OSrsUWUusrSa.",
            ".oSrsuUutsrSa.",
            ".oSrrsttsrrSA.",
            ".aaSSrrrrSSaA.",
            "..SSS....SSS.."),
        "fusion_tank": art(
            "....sSSs....",
            "...rrrrrr...",
            "..yOOOOOOa..",
            "..aaaaaaaA..",
            "..kKiiiiij..",
            "..kKUUUUuj..",
            "..kKuuuuuj..",
            "..kKuUuutj..",
            "..kKuuuutj..",
            "..kKuuUttj..",
            "..yOOOOOOa..",
            "..aaaaaaaA..",
            "...sS..sS..."),
        "fusion_plating": art(
            ".kkkkkkkkkkk.",
            "kKKKKKKKKKKkj",
            "kKyssssssSyji",
            "kKsrrrrrrsSji",
            "kKsrrrOOrsSji",
            "kKsrrOyuUsSji",
            "kKsrroouusSji",
            "kKssrrttrSSji",
            ".kKsssssssSi.",
            "..kKysssSyi..",
            "...kKssSji...",
            "....kkjji....",
            "......ji....."),
        "messenger_upgrade_speed_ultimate": art(
            "K............K",
            "KK..........KK",
            "kKKK......KKKk",
            "jkKKK....KKKkj",
            ".jkkKKyyKKkkj.",
            "ijjkkOuuOkkjji",
            ".iijjOUUOjjii.",
            "...iiOuuOii...",
            ".....aOOa.....",
            "......aA......"),
        "messenger_upgrade_cargo_ultimate": art(
            "...y..yy..y...",
            "...yy.yy.yy...",
            "...yOyOOyOy...",
            "...aaaaaaaa...",
            ".VVVVVVVVVVVv.",
            "VvvvvvvvvvvvvM".replace("M", "m"),
            "yyyyyyyyyyyyOa",
            "vvvvvyUUyvvvmm",
            "vvvvvyuuyvvmmm",
            "mvvvvvyyvvmmmm",
            "yOOOOOOOOOOOOa",
            ".mm........mm."),
        "messenger_upgrade_dimensional_ultimate": art(
            "......yy......",
            "....yOOOOa....",
            "..yOOnnnnOOa..",
            ".yOnnmvvmnnOa.",
            ".OnmvvKKvvmnO.",
            "yOnvKKWWKKvnOa",
            "yOnvKKWWKKvnOa",
            ".OnmvvKKvvmnO.",
            ".aOnnmvvmnnOA.",
            "..aOOnnnnOOA..",
            "....aOOOOA....",
            "......AA......"),
    }


# ------------------------------------------------------------------ améliorations des Messagers
def messagers():
    out = {}
    for lvl in (1, 2, 3):                          # chevrons pointus : un par niveau
        g = Grille()
        x0 = (16 - (7 + (lvl - 1) * 4)) // 2
        for k in range(lvl):
            for j, off in enumerate((0, 1, 2, 3, 4, 3, 2, 1, 0)):
                x = x0 + k * 4 + off
                for i, c in enumerate("Uut" if j < 5 else "utT"):
                    g.put(x + i, 2 + j, c)
        for k in range(lvl):                      # pastilles de niveau
            x = 8 - (lvl * 3 - 1) // 2 + k * 3
            g.put(x, 13, "y")
            g.put(x + 1, 13, "o")
        out[f"messenger_speed_upgrade_{lvl}"] = g

    def caisse(g, x, y, w, h):
        """Caisse de messager : couvercle clair, planches, ferrures d'aube, serrure d'aurore."""
        for j in range(h):
            for i in range(w):
                if j == 0:
                    c = "y" if i < w - 2 else "O"
                elif j == 1:
                    c = "O" if i < w - 2 else "a"
                elif j == 2 or j == h - 1 or i == w - 1:
                    c = "b"
                elif i in (0, w - 2):
                    c = "o" if i == 0 else "a"
                else:
                    c = "w" if i % 2 else "B"
                g.put(x + i, y + j, c)
        cx = x + (w - 2) // 2
        for i, j, c in ((0, 2, "k"), (1, 2, "j"), (0, 3, "U"), (1, 3, "u")):
            g.put(cx + i, y + j, c)

    g = Grille()
    caisse(g, 3, 5, 11, 10)
    for x, c in ((6, "k"), (7, "k"), (8, "r"), (9, "r")):
        g.put(x, 2, c)
    for x in (6, 9):
        g.put(x, 3, "s")
        g.put(x, 4, "s")
    out["messenger_cargo_upgrade_1"] = g
    g = Grille()
    caisse(g, 7, 1, 8, 8)
    caisse(g, 1, 7, 9, 8)
    out["messenger_cargo_upgrade_2"] = g
    g = Grille()
    caisse(g, 4, 1, 8, 7)
    caisse(g, 1, 8, 7, 7)
    caisse(g, 8, 8, 7, 7)
    out["messenger_cargo_upgrade_3"] = g

    mini = ["k.....k", "kk.r.kk", ".kSSSk.", "..SUS..", "...o..."]
    g = Grille()
    g.rows(mini, 4, 0).rows(mini, 0, 9).rows(mini, 9, 9)
    out["messenger_swarm_upgrade"] = g

    out["messenger_dimensional_jump_upgrade"] = art(
        ".....VVVv.....",
        "....VvmmvM....".replace("M", "m"),
        "...VvmnnmvM...".replace("M", "m"),
        "...Vmn..nmv...",
        "...Vmn..nmvyo.",
        "yoOOOOOOOOOOOo",
        "aaaaaaaaaaaOoa",
        "...Vmn..nmvaA.",
        "...Vmn..nmv...",
        "...vvmnnmvm...",
        "....vvmmmm....",
        ".....vmmm.....")
    return out


# ------------------------------------------------------------------ reliques
def anneau(g, cx, cy, rx, ry, couleurs, ep=2.0):
    clair, moyen, sombre = couleurs
    for y in range(16):
        for x in range(16):
            d = math.hypot((x - cx) / rx, (y - cy) / ry)
            if d <= 1.0 and math.hypot((x - cx) / (rx - ep), (y - cy) / (ry - ep)) > 1.0:
                k = (x - cx) / rx + (y - cy) / ry
                g.put(x, y, clair if k < -.45 else sombre if k > .55 else moyen)


def reliques():
    out = {
        "sap_talisman": art(
            "...BB....BB...",
            "..B........B..",
            "..B........B..",
            "...B......B...",
            "....BB..BB....",
            "......yO......",
            "......aa......",
            "...tT.uU.Tt...",
            "..ttttUUtttT..",
            "...tuUUuuuT...",
            "....uUuuut....",
            "....uuuutt....",
            ".....uutT.....",
            "......tT......"),
        "echo_crown": art(
            "K.....KK.....K",
            "KK....KK....KK",
            "kKk..kKKk..kKk",
            "kKKk.kKKk.kKKj",
            ".kKKkkUukkKKj.",
            ".kKKKKuuKKKKj.",
            ".vVVVVVVVVVVm.",
            ".vuUvvXXvvuUm.",
            ".vVVVVVVVVVvm.",
            ".mmmmmmmmmmmm."),
        "bramble_thorn": art(
            "............XX",
            "..........zXXx",
            ".........BXXx.",
            "........wBBx..",
            ".......wBBb...",
            "z.....wBBb....",
            "Xb...wBBbz....",
            ".Bb.wBBbXX....",
            "..BBwBBbb.....",
            "...wBBb.......",
            "..wBBBBbXz....",
            ".wBbb.........",
            "wBb...........",
            "bb............"),
        "rogue_core": art(
            "....rrr.sss...",
            "..rrrrr.Xsss..",
            ".rOrrrXz.XsOs.",
            ".rrrrXz.XsssS.",
            "rrrrrXz.XsssSS",
            "rrrrXz.XzXsSSS",
            "rrrXz.zYzXsSSS",
            "rrrrXzYzXsSSSS",
            "rrrrrXz.XSSSSS",
            ".rrrrXz.XSSSS.",
            ".rOsXz.XSSSOS.",
            "..sssXz.XSSS..",
            "....sss.SSS...").rows(["x", "x", "x"], 7, 12),
        "herald_plume": art(
            "..........zzXX",
            "........VVzXXx",
            "......VVVVXxx.",
            ".....VVvvXvm..",
            "....VVvvXvmm..",
            "...Vv.vXvvm...",
            "...VvvXvvm....",
            "..VvvXvvmm....",
            "..vvXv.mm.....",
            "..vXvmmm......",
            "..Xmmm........",
            ".yo...........",
            "yo............"),
        "seve_lens": art(
            "....yyOOo.....",
            "..yOOaaaaOo...",
            ".yOaUUuuuaOo..",
            ".OaUUuuuuuaa..",
            "yOaUuuuuutaoa.",
            "yOauuuuuttaoa.",
            ".Oauuuutttaoa.",
            ".oOaututtTao..",
            "..oOaaaaaaa...",
            "....ooooaBB...",
            "..........BBb.",
            "...........Bbb",
            "............bb"),
        "breath_pearl": art(
            "..........kK..",
            ".K........kk..",
            "....kKKKk.....",
            "...kWWKKkj....",
            "...KWKKkkj....",
            "...KKKkkjj....",
            "...kkkkjjj....",
            ".t..jjjjj..t..",
            "tUt.TuuuT.tut.",
            "tuUTuUuUuTuutT",
            ".tuuTuUuTuutT.",
            "..tuuuTuuutT..",
            "...TTTTTTTT..."),
    }
    g = Grille()
    for y in range(16):
        for x in range(16):
            t = ((x - 7.5) - (y - 7.5)) / 1.4142
            c = ((x - 7.5) + (y - 7.5)) / 1.4142
            large = 3.1 + (t + 7) * .12
            if -7.2 <= t <= 6.8 and abs(c) <= large:
                clair = c < -large * .35
                sombre = c > large * .35
                if -5.6 <= t <= -3.9 or 3.6 <= t <= 5.4:
                    g.put(x, y, "k" if clair else "s" if sombre else "r")
                else:
                    g.put(x, y, "O" if clair else "A" if sombre else "a")
    g.rows(["..y.y..", ".yyyyy.", "yyOSOyy", ".ySUSy.", "yyOSOyy", ".yyyyy.", "..y.y.."], 4, 4)
    out["gear_bracer"] = g
    g = Grille()                                   # anneau de l'Éveillé : jonc large, pierre d'aurore
    anneau(g, 7.5, 9.5, 6.2, 5.6, ("y", "O", "a"), 2.2)
    g.rows(["..UU..", ".UUuu.", "UUuutt", ".uutT.", "..tT.."], 5, 1)
    out["wanderer_ring"] = g
    g = Grille()                                   # anneau de Fusion : deux joncs entrelacés
    anneau(g, 5.2, 6.4, 4.8, 4.8, ("y", "o", "a"), 1.7)
    anneau(g, 10.2, 10, 4.8, 4.8, ("U", "u", "t"), 1.7)
    for x, y in ((9, 6), (8, 6), (9, 7)):
        g.put(x, y, "o")
    g.rows([".K.", "KWK", ".K."], 11, 1)
    out["fusion_ring"] = g
    g = Grille()                                   # astrolabe brisé : anneau ouvert, orbite, éclat détaché
    anneau(g, 7, 8.6, 6.4, 6.4, ("y", "O", "a"), 1.6)
    for q in list(g.p):
        if q[0] >= 9 and q[1] <= 5:
            del g.p[q]
    for k in range(48):
        a = 2 * math.pi * k / 48
        ex, ey = math.cos(a) * 5.2, math.sin(a) * 2.0
        c, s = math.cos(-.62), math.sin(-.62)
        g.put(int(round(7 + ex * c - ey * s)), int(round(8.6 + ex * s + ey * c)), "k" if k < 24 else "j")
    g.rows([".K.", "KWK", ".K."], 6, 8)
    g.rows(["yO.", ".Oa", "..a"], 12, 1)
    g.put(6, 1, "y")
    g.put(7, 1, "O")
    out["broken_astrolabe"] = g
    return out


def emplacement():
    """Fond de l'emplacement Curios « relique » : discret, sans contour."""
    img = Image.new("RGBA", (16, 16))
    gris = (96, 106, 134, 255)
    for x, y in ((7, 2), (8, 2), (7, 3), (8, 3), (7, 4), (8, 4), (6, 5), (9, 5), (5, 6), (10, 6), (2, 7), (3, 7), (4, 7),
                 (11, 7), (12, 7), (13, 7), (2, 8), (3, 8), (4, 8), (11, 8), (12, 8), (13, 8), (5, 9), (10, 9), (6, 10),
                 (9, 10), (7, 11), (8, 11), (7, 12), (8, 12), (7, 13), (8, 13)):
        img.putpixel((x, y), gris)
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        img.putpixel((x, y), gris)
    return img


# ------------------------------------------------------------------ Codex
def boussole(i):
    """Image i / 32 : l'aiguille à (i - 16) / 32 de tour dans le sens horaire depuis le haut (même ordre que le modèle)."""
    g = Grille()
    cx, cy = 7.5, 8.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= 6.6:
                k = (x - cx + y - cy) / 6.6
                if d > 4.9:
                    g.put(x, y, "y" if k < -.7 else "O" if k < 0 else "a" if k < .8 else "A")
                else:
                    g.put(x, y, "n")
    for x, y in ((7, 4), (8, 4), (7, 13), (8, 13), (3, 8), (3, 9), (12, 8), (12, 9)):
        g.put(x, y, "v")
    for x in (7, 8):
        g.put(x, 1, "y")
    g.put(6, 0, "O")
    g.put(9, 0, "a")
    g.put(7, 0, "O")
    g.put(8, 0, "a")
    a = 2 * math.pi * (i - 16) / 32
    dx, dy = math.sin(a), -math.cos(a)
    for k in range(1, 9):                          # queue d'aube, pointe d'aurore
        t = k * .3
        g.put(int(math.floor(cx - dx * t + .5)), int(math.floor(cy - dy * t + .5)), "a")
    for k in range(1, 20):
        t = k * .22
        x, y = int(math.floor(cx + dx * t + .5)), int(math.floor(cy + dy * t + .5))
        g.put(x, y, "U" if t > 2.8 else "u")
    for x, y in ((7, 8), (8, 9)):
        g.put(x, y, "K")
    return g


def codex():
    return {
        "codex_plan": art(
            "kKKKKKKKKKKKKk",
            "jkkkkkkkkkkkkj",
            ".iiiiiiiiiiii.",
            ".mvvvvvvvvvvm.",
            ".mvKKKKKvvvvm.",
            ".mvKvvvKvvuvm.",
            ".mvKvvvKKKKvm.",
            ".mvKKKKKvvKvm.",
            ".mvvvKvvooKvm.",
            ".mvvvKKKooKvm.",
            ".mmmmmmmmmmmm.",
            "kKKKKKKKKKKKKk",
            "jjjjjjjjjjjjjj"),
        "codex_fragment_seve": art(
            "....r.........",
            "...rrr..rr....",
            "..rrssrrssr...",
            ".rrsssssUUsS..",
            ".rsssssUUusS..",
            ".rsssUUuutsSS.",
            "rsssUuuTutsSS.",
            "rssUuuTuutsSS.",
            "rssuuTuutsSSS.",
            ".ssuTuutsssSS.",
            ".ssTttsssssS..",
            "..TsssssssSS..",
            "...SSSsssSS...",
            ".....SSSS....."),
        "codex_fragment_engrenage": art(
            ".rrrrrrrrr....",
            "rrsssssssssr..",
            "rsssOsyOssssS.",
            "rssOyyyyyOsS..",
            "rsssyOOOysssS.",
            "rsOyOSSSOyOsSS",
            "rsssyOSOysssS.",
            "rsssyOOOysSS..",
            "rssOyyyyyOsSS.",
            "rsssOsOsOsssSS",
            "SsssssssssSSS.",
            ".SSssSSsSSS...",
            "...SS..SS....."),
        "codex_fragment_etoiles": art(
            "......rr......",
            ".....rsss.....",
            ".....rsKsS....",
            "....rssKssS...",
            "....rsVWVsS...",
            "...rKKWWWKKS..",
            "...rssVWVssS..",
            "..rsssvKvsssS.",
            "..rssssKssssS.",
            ".rsssssvssssSS",
            ".rssssssssssSS",
            "rsssssssSSSSSS",
            ".SSSSSSSS....."),
        "codex_fragment_neutre": art(
            "....rrrrr.....",
            "..rrsssssrr...",
            ".rssssssssss..",
            ".rsKKKsKKssS..",
            "rsssssssssssS.",
            "rsKKsKKKKsKSS.",
            "rsssssssssSS..",
            "rsKKKKsKKssSS.",
            "rsssssssssssSS",
            ".sKKsKKsssSSS.",
            ".SssssssSSSS..",
            "..SSSSSSSS...."),
        "chronicles_book": art(
            "..VvvvvvvvvVm.",
            ".nVyvvvvvvyvm.",
            ".nvvvvvKvvvvm.",
            ".nvvvvvKvvoom.",
            ".nvvvoKWKovvm.",
            ".nvooKKWKKvvm.",
            ".nvovvKWKvvvm.",
            ".nvvvvvKvvvvm.",
            ".nvyvvvKvvyvm.",
            ".nmmmmmmmmmmm.",
            ".nKKKKKKKKKKk.",
            ".nkkkkkkkkkkj.",
            "..mmmmoommmm..",
            "......oa......"),
    }


# ------------------------------------------------------------------ ressources et taverne
def divers():
    return {
        "sap_crystal": art(
            "......UU......",
            ".....UUut.....",
            ".....UuutT....",
            ".....Uuutt....",
            "..U..UuuttT...",
            ".UUt.UuutT.U..",
            ".UutTUuutTUUt.",
            ".uuttUuutTUut.",
            "..utTUutTUutT.",
            "..uttuutTuttT.",
            "...utuutTutT..",
            "..BwutttTtTB..",
            ".bBBwBBBBBBbb.",
            "..bbbbbbbbbb.."),
        "raw_fusionite": art(
            "......VV......",
            "....vVVmm.....",
            "...vVmmmOm.vV.",
            "..vVmmmOyovVmm",
            "..vmuummOmvmmn",
            ".vVuUUummmmmnn",
            "VvmmuummmmOOn.",
            "vmmmmmmooOyoon",
            "vmmnmmooOmmnnn",
            ".nmmmmmmuUnnnn",
            ".nnnnmmnuunnn.",
            "...nnn.nnnnn.."),
        "refined_fusionite": art(
            "....YYyyuu....",
            "...YyOOtuUu...",
            "..yyOOOttuuu..",
            ".yOOOOOtttttt.",
            "yyyyyYKKUUUUUu",
            "OOOOoyWKuuuutt",
            ".oOOooKUttttt.",
            "..ooooyutttT..",
            "...aooauttT...",
            "....aaaTTT....",
            ".....aATT.....",
            "......AT......"),
        "tavern_drink": art(
            "...KK.KKK.....",
            "..KWWKWWWK....",
            ".KWWWWWWWKk...",
            ".kKWKkKKkkj...",
            ".kwwwwwwwjBBB.",
            ".swSSSSSSsS.Bb",
            ".kwBwBBwBb..Bb",
            "..wBwBBwBb..Bb",
            "..wBwBBwBb..bb",
            "..wBwBBwBbBbb.",
            ".sSSSSSSSSS...",
            "..BBBBBBbb....",
            "..bbbbbbbb...."),
        "tavern_meal": art(
            "....k....k....",
            ".....k....k...",
            "....k....k....",
            "..........yO..",
            "...ooyuu.yOOa.",
            ".kkaOOooOOOaKk",
            "kOOoouUooBBooj",
            "jkaooooyyooajj",
            ".jjkkkkkkkkji.",
            ".sjjjjjjjjjiS.",
            "..ssjuUujiss..",
            "...ssssssSS...",
            "....SSSSSS...."),
    }


OEUF = ["....kkkk....", "...kssssk...", "..kssssssk..", "..sssssssS..", ".kssssssssS.", ".ssssssssSS.",
        "kssssssssssS", "kssssssssssS", "ssssssssssSS", "ssssssssssSS", "ssssssssssSS", ".sssssssSSS.",
        "..SSSsSSSS..", "....SSSS...."]


def oeufs():
    """Les quatre Sentinelles : même coquille d'ardoise, un emblème de métier chacune."""
    motifs = {
        "sentinel_warden_spawn_egg": (["oOOOOa", "OuuuuO", "OuUUtO", "OuUutO", ".OutO.", "..OO.."], 5, 6),
        "sentinel_sapcaster_spawn_egg": (["..U..", "..U..", ".Uut.", "UUutt", "Uuutt", ".uut."], 5, 5),
        "sentinel_drone_spawn_egg": (["k..yy..k", "kkyUUakk", ".kOUuak.", "k..aa..k"], 4, 6),
        "sentinel_colossus_spawn_egg": (["...yy...", "yOOOOOOa", "yOOUUOOa", "Oa.OO.Oa", "Oa.OO.Oa", "..Oa.Oa.",
                                         ".yOa.yOa"], 4, 4),
    }
    out = {}
    for name, (rows, x, y) in motifs.items():
        g = Grille().rows(OEUF, 2, 1)
        for j, r in enumerate(rows):               # creux sombre autour de l'emblème
            for i, c in enumerate(r):
                if c != ".":
                    for q in ((x + i + 1, y + j), (x + i, y + j + 1)):
                        if q in g.p:
                            g.put(*q, "n")
        out[name] = g.rows(rows, x, y)
    return out


# ------------------------------------------------------------------ écriture

def seuils():
    return [0] + [round(1 / 64 + k / 32, 6) for k in range(32)]


def modele(textures, extra=None):
    d = {"parent": "minecraft:item/generated", "textures": textures}
    d.update(extra or {})
    return json.dumps(d, indent=2) + "\n"


def ecrire():
    tex, mod, slot = HERE / "textures/item", HERE / "models/item", HERE / "textures/slot"
    for d in (tex, mod, slot):
        d.mkdir(parents=True, exist_ok=True)
    images = {}
    for groupe in (coeurs, fusion, messagers, reliques, codex, divers, oeufs):
        for name, g in groupe().items():
            images[name] = g.image()
    for name, img in images.items():
        img.save(tex / f"{name}.png", optimize=True)
        (mod / f"{name}.json").write_text(modele({"layer0": f"skyzer_beyond:item/{name}"}), encoding="utf-8", newline="\n")
    # fragment du Codex : même table d'aiguillage qu'en jeu, image par défaut neutre
    themes = [{"predicate": {"skyzer_beyond:theme": v}, "model": f"skyzer_beyond:item/codex_fragment_{t}"}
              for v, t in ((0, "seve"), (0.25, "engrenage"), (0.5, "etoiles"), (0.75, "neutre"))]
    (mod / "codex_fragment.json").write_text(
        modele({"layer0": "skyzer_beyond:item/codex_fragment_neutre"}, {"overrides": themes}),
        encoding="utf-8", newline="\n")
    # boussole : 32 images, mêmes seuils d'angle que le modèle actuel
    roses = [boussole(i).image() for i in range(32)]
    for i, img in enumerate(roses):
        img.save(tex / f"resonance_compass_{i:02d}.png", optimize=True)
        (mod / f"resonance_compass_{i:02d}.json").write_text(
            modele({"layer0": f"skyzer_beyond:item/resonance_compass_{i:02d}"}), encoding="utf-8", newline="\n")
    ordre = [(16 + k) % 32 for k in range(32)] + [16]
    over = [{"predicate": {"angle": s}, "model": f"skyzer_beyond:item/resonance_compass_{i:02d}"}
            for s, i in zip(seuils(), ordre)]
    (mod / "resonance_compass.json").write_text(
        modele({"layer0": "skyzer_beyond:item/resonance_compass_16"}, {"overrides": over}), encoding="utf-8", newline="\n")
    images["resonance_compass"] = roses[19]
    images["empty_relic_slot"] = emplacement()
    images["empty_relic_slot"].save(slot / "empty_relic_slot.png", optimize=True)
    return images, roses


if __name__ == "__main__":
    images, roses = ecrire()
    print(len(images), "icônes,", len(roses), "images de boussole")
    if len(sys.argv) > 1:
        import planches
        planches.composer(images, roses, Path(sys.argv[1]))
