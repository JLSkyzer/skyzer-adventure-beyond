"""Silhouettes grises des cases vides de l'Équipement spatial, tirées des objets du mod.

Usage : py -I tools/silhouettes-cases.py   (depuis n'importe où)
"""
import os

from PIL import Image

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
ITEMS = os.path.join(RACINE, "src/main/resources/assets/skyzer_beyond/textures/item")
CASES = {
    "suit_head": "fusion_suit_helmet", "suit_chest": "fusion_suit_chest", "suit_legs": "fusion_suit_legs",
    "suit_feet": "fusion_suit_boots", "mask": "oxygen_mask", "harness": "oxygen_harness", "tank": "oxygen_tank",
    "parachute": "parachute_module", "propulsor": "propulsor_module", "thermal": "thermal_padding_module",
}
os.makedirs(os.path.join(ITEMS, "slot"), exist_ok=True)
for case, objet in CASES.items():
    img = Image.open(os.path.join(ITEMS, objet + ".png")).convert("RGBA")
    gris = [round(0.3 * r + 0.59 * g + 0.11 * b) for r, g, b, a in img.getdata() if a > 40]
    bas, haut = min(gris), max(gris)
    out = Image.new("RGBA", img.size)
    px = []
    for r, g, b, a in img.getdata():
        v = (0.3 * r + 0.59 * g + 0.11 * b - bas) / max(1, haut - bas)
        n = round(58 + 74 * max(0.0, min(1.0, v)))
        px.append((n, n, n, 255 if a > 40 else 0))
    out.putdata(px)
    out.save(os.path.join(ITEMS, "slot", case + ".png"), optimize=True)
print(len(CASES), "silhouettes")
