"""Fond des menus : la scène de chargement sans logo, assombrie et adoucie pour que le texte se lise.

Usage : py -I tools/fond-menus.py   (depuis la racine du dépôt)
"""
import json
import os

from PIL import Image, ImageEnhance, ImageFilter

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
ART = os.path.join(RACINE, "art", "loading")
SORTIE = os.path.join(RACINE, "src/main/resources/assets/skyzer_beyond/textures/gui/menu/scene.png")
ABSENTS = ("logo", "shooting_star")

m = json.load(open(os.path.join(ART, "manifest.json"), encoding="utf-8"))
img = Image.new("RGBA", tuple(m["size"]), (4, 4, 15, 255))
for c in m["layers"]:
    if c["id"] not in ABSENTS:
        img.alpha_composite(Image.open(os.path.join(ART, "layers", c["file"])).convert("RGBA").resize(img.size))
img = img.convert("RGB").resize((1280, 720), Image.LANCZOS).filter(ImageFilter.GaussianBlur(2.2))
img = ImageEnhance.Brightness(img).enhance(0.62)
img.save(SORTIE, optimize=True)
print(SORTIE, os.path.getsize(SORTIE) // 1024, "Kio")
