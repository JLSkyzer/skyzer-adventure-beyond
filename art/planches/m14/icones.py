"""Icônes 16 x 16 des objets et des œufs de M14, à la palette des planches. Usage : py art/planches/m14/icones.py

Dessins neufs (aucune texture reprise) : '.' vide, 'o' contour, 'a' couleur sombre, 'b' base, 'c' clair, 'e' éclat.
"""
import json
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True

from boites import AMBRE, AUBE, AURORE, NUIT, RUPTURE, TEXTE, mix  # noqa: E402

ASSETS = HERE.parents[2] / "src/main/resources/assets/skyzer_beyond"

DESSINS = {
    "seve_moss": ["................", "................", "......oo........", "....oocco.......", "...obbbbco.ooo..",
                  "..obbebbbboocco.", "..obbbbbbbbbbco.", ".oabbbbebbbbbbo.", ".oabbbbbbbbebbo.", "oaabbebbbbbbbbbo",
                  "oaaabbbbbbbbbbao", ".oaaaabbbebbbaao", "..oaaaaaaaaaaao.", "...ooaaaaaaaoo..", ".....ooooooo....",
                  "................"],
    "brass_chitin": ["................", ".......ooooo....", ".....oocccccoo..", "....occcbbbbbco.", "...ocbbbbaabbbo.",
                     "...obbbaaccaabo.", "..obbbbaceecabo.", "..obbbbaceecabo.", ".oabbbbbaccaabo.", ".oabbbbbbaabbbo.",
                     ".oaabbbbbbbbbo..", "..oaabbbbbbbo...", "..oaaaabbboo....", "...oaaaaoo......", "....oooo........",
                     "................"],
    "astral_dust": ["................", "..........e.....", ".........eee....", "..........e.....", "...e............",
                    "................", ".......oo.......", "......occo...e..", ".....ocbbbo.....", "....ocbbebbo....",
                    "...obbbbbbbbo...", "..oabebbbbebao..", ".oaaabbbbbbaaao.", ".oaaaaaaaaaaaao.", "..oooooooooooo..",
                    "................"],
    "rupture_residue": ["................", ".......o........", "......obo.......", "......obbo..oo..", ".....oabbo.obo..",
                        ".....oaebbo bo..", "..oo.oaeebboo...", ".oboooaabeebbo..", ".obboaaaabeebo..",
                        "..obaaaaaabbbo..", "..oaaaaaaaaabo..", "...oaaaaaaaaao..", "....oaaaaaaao...",
                        ".....oooaaaoo...", "........ooo.....", "................"],
    "sap_treat": ["................", "................", ".......ooo......", ".....ooeeeoo....", "....occeeecco...",
                  "...occccccccco..", "..obbbbbbbbbbbo.", "..obbebbbbbebbo.", "..oaaaaaaaaaaao.", "..oabbbbbbbbbao.",
                  "...oabbbbbbbao..", "....oaaaaaaao...", ".....oooooooo...", "................", "................",
                  "................"],
    "glider_harness": ["................", "..oooo....oooo..", "..obbo....obbo..", "...obbo..obbo...",
                       "....obbooobbo...", ".....obbbbbo....", "..ooooabcbaoooo.", ".obbbbbceecbbbbo",
                       ".oaaaaacccaaaaao", "..ooooabbbaoooo.", ".....obbbbbo....", "....obbooobbo...",
                       "...obbo...obbo..", "..oaao.....oaao.", "..oooo.....oooo.", "................"],
    "awakening_core": ["................", ".....oooooo.....", "...oobbbbbboo...", "..obbccccccbbo..",
                       "..obcaaaaaacbo..", ".obcaaeeeeaacbo.", ".obcaeeccceacbo.", ".obcaeecaceacbo.",
                       ".obcaeeccceacbo.", ".obcaaeeeeaacbo.", "..obcaaaaaacbo..", "..obbccccccbbo..",
                       "...oobbbbbboo...", ".....oooooo.....", "................", "................"],
}
# le résidu n'a pas de trou : l'espace d'une ligne est un contour
DESSINS["rupture_residue"][5] = ".....oaebbooo..."

COULEURS = {
    "seve_moss": (mix(AURORE, NUIT, .55), mix(AURORE, NUIT, .25), mix(AURORE, TEXTE, .25), mix(AURORE, TEXTE, .75)),
    "brass_chitin": (mix(AUBE, NUIT, .45), mix(AUBE, (120, 90, 40), .4), mix(AMBRE, TEXTE, .2), mix(AMBRE, TEXTE, .65)),
    "astral_dust": ((92, 58, 160), (150, 100, 230), mix((168, 85, 247), TEXTE, .4), TEXTE),
    "rupture_residue": ((46, 36, 70), (84, 60, 120), mix(RUPTURE, NUIT, .2), mix(RUPTURE, TEXTE, .35)),
    "sap_treat": (mix(AUBE, NUIT, .4), mix(AUBE, AMBRE, .45), mix(AURORE, NUIT, .15), mix(AURORE, TEXTE, .55)),
    "glider_harness": ((96, 44, 34), mix(AUBE, AMBRE, .3), mix(AMBRE, TEXTE, .3), TEXTE),
    "awakening_core": ((36, 40, 54), mix(AUBE, (110, 80, 40), .5), mix(AMBRE, TEXTE, .2), mix(AMBRE, AUBE, .35)),
}

# œufs : coquille, taches, éclat
OEUFS = {
    "sap_grazer": ((84, 70, 86), (40, 176, 150), mix(AURORE, TEXTE, .5)),
    "brass_beetle": (mix(AUBE, (120, 90, 40), .45), (104, 66, 50), AMBRE),
    "star_moth": ((92, 80, 190), mix(TEXTE, (150, 160, 200), .35), AUBE),
    "rupture_wraith": ((52, 46, 82), RUPTURE, mix(RUPTURE, TEXTE, .5)),
    "crystal_prowler": ((58, 54, 92), mix(AURORE, (40, 120, 150), .25), mix(AURORE, TEXTE, .7)),
    "cog_mite": ((150, 78, 52), (92, 108, 112), AMBRE),
    "sky_glider": ((96, 104, 160), (50, 218, 196), mix(AUBE, AMBRE, .35)),
    "gleaner": (mix(AUBE, (110, 80, 40), .55), (36, 40, 54), AMBRE),
}
OEUF = ["................", "......oooo......", ".....obbbbo.....", "....obbbbbbo....", "...obbcbbbbbo...",
        "...obccbbssbo...", "..obbcbbbssbbo..", "..obbbbbbbbbbo..", "..obssbbbbbbbo..", "..obssbbbeebbo..",
        "..obbbbbbeebbo..", "...obbbssbbbo...", "...obbbssbbbo...", "....obbbbbbo....", ".....oooooo.....",
        "................"]


def image(rows, colors):
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, row)
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), tuple(colors[ch]) + (255,))
    assert len(rows) == 16
    return img


def save(name, img):
    img.save(ASSETS / f"textures/item/{name}.png", optimize=True)
    (ASSETS / f"models/item/{name}.json").write_text(
        json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"skyzer_beyond:item/{name}"}},
                   indent=2) + "\n", encoding="utf-8", newline="\n")


def main():
    for name, rows in DESSINS.items():
        a, b, c, e = COULEURS[name]
        save(name, image(rows, {"o": mix(a, NUIT, .6), "a": a, "b": b, "c": c, "e": e}))
    for name, (shell, spot, shine) in OEUFS.items():
        save(f"{name}_spawn_egg", image(OEUF, {"o": mix(shell, NUIT, .6), "b": shell, "s": spot,
                                                "c": mix(shell, TEXTE, .4), "e": shine}))
    print(len(DESSINS) + len(OEUFS), "icônes")


if __name__ == "__main__":
    main()
