"""Combinaison de Fusion (planches d'armure 64x32, disposition standard) et équipement porté, sur un mannequin."""
import math
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "entites"))

from commun import AMBRE, AUBE, AURORE, NUIT, TEXTE, Mat, Rig, combine, mix, plates, put, speckles, stripes  # noqa: E402

PLAQUE = (112, 104, 190)
SOMBRE = (52, 46, 96)
OR = (255, 196, 108)

# régions (u, v, largeur, hauteur, profondeur)
TETE, TORSE, BRAS, JAMBE = (0, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)


def rects(region):
    u, v, w, h, d = region
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "left": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "right": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def fill(sheet, glow, region, face, rows):
    """Peint une face depuis un dessin : une chaîne par ligne, une lettre par pixel ('.' = vide)."""
    colors = {"P": PLAQUE, "p": mix(PLAQUE, TEXTE, .25), "s": mix(PLAQUE, NUIT, .3), "S": SOMBRE,
              "K": mix(SOMBRE, NUIT, .45), "G": OR, "g": mix(OR, NUIT, .3), "A": AURORE, "a": mix(AURORE, NUIT, .35),
              "V": (150, 236, 255), "v": (70, 150, 200), "W": (240, 252, 255), "O": AUBE, "o": AMBRE}
    x, y, w, h = rects(region)[face]
    assert len(rows) == h and all(len(r) == w for r in rows), (region, face, [len(r) for r in rows])
    rng = np.random.default_rng(zlib.crc32(f"{region}{face}".encode()))
    for j, line in enumerate(rows):
        for i, ch in enumerate(line):
            if ch == ".":
                continue
            n = 0 if ch in "AVWOo" else int(rng.integers(-5, 6))
            sheet[y + j, x + i, :3] = np.clip(np.array(colors[ch]) + n, 0, 255)
            sheet[y + j, x + i, 3] = 255
            glow[y + j, x + i] = ch in "AOoVW"


def layer1():
    """Casque, plastron, bras et bottes."""
    s, g = np.zeros((32, 64, 4), np.uint8), np.zeros((32, 64), bool)
    fill(s, g, TETE, "front", ["sPPGGPPs", "PGGGGGGP", "GvVVVVvG", "gVWVVVVg", "gVVVVVVg", "gvVVVVvg", "PsGGGGsP",
                                "SSKAAKSS"])
    for face in ("left", "right"):
        fill(s, g, TETE, face, ["sPPPPPPs", "PPpPPPPP", "PPPGGPPP", "PPGKKGPP", "PPGKAGPP", "PPPGGPPP", "sPPPPPPs",
                                 "SSSSSSSS"])
    fill(s, g, TETE, "back", ["sPPGGPPs", "PPPGGPPP", "PsPGGPsP", "PsPOOPsP", "PsPOOPsP", "PPPPPPPP", "sssPPsss",
                               "SSSSSSSS"])
    fill(s, g, TETE, "top", ["sPPGGPPs", "PPPGGPPP", "PPPGGPPP", "PPPGGPPP", "PPPGGPPP", "PPPGGPPP", "PPPGGPPP",
                              "sPPGGPPs"])
    fill(s, g, TORSE, "front", ["GGKSSKGG", "pPGKKGPp", "PPPGGPPP", "PpGOOGpP", "PGOooOGP", "PGOooOGP", "PsGOOGsP",
                                 "sPsGGsPs", "SSAPPASS", "KSAssASK", "SSSSSSSS", "gGGOOGGg"])
    fill(s, g, TORSE, "back", ["GGPPPPGG", "PsKKKKsP", "PKAKKAKP", "PKAKKAKP", "PKAKKAKP", "PKAKKAKP", "PsKKKKsP",
                                "PPGGGGPP", "SSsPPsSS", "SSSSSSSS", "SSSSSSSS", "gGGGGGGg"])
    for face in ("left", "right"):
        fill(s, g, TORSE, face, ["GGGG", "PPPP", "PssP", "PssP", "PssP", "PPPP", "sAAs", "SAAS", "SSSS", "SSSS", "SSSS",
                                  "gGGg"])
    for face in ("front", "back", "left", "right"):
        fill(s, g, BRAS, face, ["GGGG", "pPPp", "PPPP", "GGGG", "SSSS", "SAAS", "SSSS", "PPPP", "PssP", "GGGG", "KSSK",
                                 "KKKK"])
        fill(s, g, JAMBE, face, ["....", "....", "....", "....", "....", "....", "....", "GGGG", "PpPP", "PAAP", "sPPs",
                                  "gggg"])
    fill(s, g, BRAS, "top", ["GGGG", "GPPG", "GPPG", "GGGG"])
    fill(s, g, BRAS, "bottom", ["KKKK", "KKKK", "KKKK", "KKKK"])
    fill(s, g, JAMBE, "bottom", ["gggg", "gKKg", "gKKg", "gggg"])
    return s, g


def layer2():
    """Jambières : jambes et ceinture."""
    s, g = np.zeros((32, 64, 4), np.uint8), np.zeros((32, 64), bool)
    for face in ("front", "left", "right"):
        fill(s, g, JAMBE, face, ["SSSS", "PPPP", "PpPP", "PPPP", "PAsP", "GAAG", "KGGK", "PPPP", "PssP", "PPPP", "SSSS",
                                  "SSSS"])
    fill(s, g, JAMBE, "back", ["SSSS", "PPPP", "PssP", "PssP", "PPPP", "SSSS", "KSSK", "PPPP", "PPPP", "PssP", "SSSS",
                                "SSSS"])
    for face, w in (("front", 8), ("back", 8), ("left", 4), ("right", 4)):
        belt = ["." * w] * 8 + ["K" * w, ("GGGOOGGG" if face == "front" else "G" * w)[:w], "S" * w, "S" * w]
        fill(s, g, TORSE, face, belt)
    return s, g


class Sheet(Mat):
    """Matière qui recopie la face correspondante d'une planche d'armure."""

    def __init__(self, sheet, glow, region, mirror=False):
        super().__init__((0, 0, 0), 0, 0)
        self.sheet, self.glow, self.region, self.mirror = sheet, glow, region, mirror

    def paint(self, face, w, h, seed):
        f = face
        if self.mirror and face in ("left", "right"):
            f = "right" if face == "left" else "left"
        x, y, tw, th = rects(self.region)[f]
        img = self.sheet[y:y + th, x:x + tw].astype(np.float32)
        glow = self.glow[y:y + th, x:x + tw].astype(np.float32)
        if self.mirror:
            img, glow = img[:, ::-1], glow[:, ::-1]
        return img.copy(), glow.copy()


MANNEQUIN = Mat((120, 130, 156), 4, -14)


def _corps(m, boots_only=False):
    m.b("root", -4, 24, -4, 8, 8, 8, MANNEQUIN)
    m.b("root", -4, 12, -2, 8, 12, 4, MANNEQUIN)
    for s in (1, -1):
        m.side(s, "root", 4, 12, -2, 4, 12, 4, MANNEQUIN)
        m.side(s, "root", 0, 0, -2, 4, 12, 4, MANNEQUIN)


def combinaison(casque=True, plastron=True, jambes=True, bottes=True):
    m = Rig("fusion_suit_" + "".join("1" if x else "0" for x in (casque, plastron, jambes, bottes)))
    _corps(m)
    s1, g1 = layer1()
    s2, g2 = layer2()
    e = .55
    if casque:
        m.b("root", -4 - e, 24 - e, -4 - e, 8 + 2 * e, 8 + 2 * e, 8 + 2 * e, Sheet(s1, g1, TETE))
    if plastron:
        m.b("root", -4 - e, 12 - e, -2 - e, 8 + 2 * e, 12 + 2 * e, 4 + 2 * e, Sheet(s1, g1, TORSE))
        for s in (1, -1):
            m.side(s, "root", 4 - e + .35, 12 - e - .1, -2 - e - .12, 4 + 2 * e, 12 + 2 * e + .22, 4 + 2 * e + .24,
                   Sheet(s1, g1, BRAS, s < 0))
    for s in (1, -1):
        if jambes:
            m.side(s, "root", 0 if s > 0 else .02, -.25, -2.25, 4.28, 12.5, 4.5, Sheet(s2, g2, JAMBE, s < 0))
        if bottes:
            m.side(s, "root", 0, -e, -2 - e, 4 + e, 12 + 2 * e, 4 + 2 * e, Sheet(s1, g1, JAMBE, s < 0))
    if jambes:
        m.b("root", -4.3, 11.7, -2.3, 8.6, 12.5, 4.6, Sheet(s2, g2, TORSE))
    return m


def equipement(mannequin=True):
    """Ce que montrent les modules : masque, harnais à deux réservoirs, propulseur et doublure.

    Un os par pièce : le jeu n'affiche que celles qui sont équipées.
    """
    m = Rig("space_gear")
    if mannequin:
        _corps(m)
    for os_ in ("mask", "harness", "hose", "tank_a", "tank_b", "propulsor", "collar", "cuff_left", "cuff_right"):
        m.bone(os_, (0, 0, 0))
    verre = Mat((130, 220, 240), 4, -20, alpha=150)
    noir = Mat((40, 44, 62), 6, -14)
    cuir = Mat((128, 96, 70), 8, -18, stripes((100, 74, 56), 3))
    cuve = Mat((62, 230, 196), 6, -34, plates((38, 150, 134), 5, (232, 238, 252)))
    metal = Mat((160, 170, 196), 7, -30)
    feu = Mat(AUBE, 12, 0, emissive=True)
    # masque
    m.b("mask", -3.5, 24.5, 3.9, 7, 4, 1.2, noir)
    m.b("mask", -2.5, 25.5, 5, 5, 2, 1, verre)
    m.b("mask", -4.4, 26, -2, .6, 1.5, 6, cuir)
    m.b("mask", 3.8, 26, -2, .6, 1.5, 6, cuir)
    m.b("mask", -1, 22.5, 3.5, 2, 3, 1.5, metal)
    # harnais
    for x in (-3.5, 1.8):
        m.b("harness", x, 13, 1.9, 1.7, 11.3, .6, cuir)
    m.b("harness", -4.3, 15, 1.9, 8.6, 1.6, .7, cuir)
    m.b("harness", -1.2, 14.6, 2.5, 2.4, 2.4, .6, metal)
    # deux réservoirs dans le dos
    for os_, x in (("tank_a", -4), ("tank_b", .6)):
        m.b(os_, x, 13, -5.6, 3.4, 10, 3.4, cuve)
        m.b(os_, x + .7, 23, -4.9, 2, 1.5, 2, metal)
    m.b("hose", -3, 24, -4.4, 6, .8, .8, noir)
    # propulseurs sous les réservoirs
    for x in (-3.6, 1):
        m.b("propulsor", x, 10.5, -5.2, 2.6, 2.5, 2.6, noir)
        m.b("propulsor", x + .4, 7.5, -4.8, 1.8, 3, 1.8, feu)
    # doublure thermique : cols et manchettes ambre
    laine = Mat((201, 162, 74), 12, -16, speckles((232, 202, 130), .18))
    m.b("collar", -4.5, 22.6, -2.5, 9, 1.8, 5, laine)
    for s in (1, -1):
        m.side(s, "cuff_left" if s > 0 else "cuff_right", 3.9, 14, -2.3, 4.3, 2, 4.6, laine)
    return m
