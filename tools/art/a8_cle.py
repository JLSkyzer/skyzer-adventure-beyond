"""Clé de réglage de l'Entrepôt. Dessin original.

    py -I tools/art/a8_cle.py
"""
import importlib.util
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("m25", HERE / "m25_fabriquer.py")
b = importlib.util.module_from_spec(spec)
spec.loader.exec_module(b)
m = b.m

im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
# manche en diagonale, bagues dorées
for i in range(7):
    c = m.GOLD if i in (1, 5) else m.NAVY_HI
    m.rect(d, m.INK, (1 + i, 12 - i, 3, 3))
for i in range(7):
    c = m.GOLD if i in (1, 5) else m.NAVY_HI
    m.rect(d, c, (2 + i, 12 - i, 1, 2))
    m.rect(d, m.GOLD_HI if i in (1, 5) else m.NAVY, (2 + i, 13 - i, 1, 1))
# lampe au col : l'outil parle aux blocs
m.rect(d, m.INK, (7, 5, 4, 4))
m.rect(d, m.CYAN, (8, 6, 2, 2))
m.rect(d, (255, 255, 255), (8, 6, 1, 1))
# mâchoire ouverte vers le haut
m.rect(d, m.INK, (7, 1, 4, 5), (10, 5, 5, 4))
m.rect(d, m.STEEL, (8, 2, 2, 4), (10, 6, 4, 2))
m.rect(d, m.STEEL_HI, (8, 2, 1, 4), (10, 6, 4, 1))
m.rect(d, m.CYAN, (9, 2, 1, 1), (13, 7, 1, 1))
im.save(b.ITEMS / "warehouse_tuner.png")
