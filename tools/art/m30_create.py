"""Entrepôt (M30) : textes des recettes au hasard, des chaînes et du feu.

    py -I tools/art/m30_create.py
"""
import importlib.util
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("m25_fabriquer", HERE / "m25_fabriquer.py")
b = importlib.util.module_from_spec(spec)
spec.loader.exec_module(b)
W = "skyzer_beyond.warehouse."
b.TEXTS = {
    W + "order.tries": ("%s de chances : environ %s essais", "%s chance: about %s tries"),
    W + "card.odds": ("Au hasard : %s %% de chances", "Random: %s%% chance"),
    W + "cause.no_pair": ("Aucun Coupleur de cette couleur à l'autre bout", "No Coupler of this color at the other end"),
    W + "cause.cold": ("Le brûleur ne chauffe pas assez", "The burner isn't hot enough"),
    W + "coupler.alone": ("Seul", "Alone"),
    W + "coupler.alone.tip": ("Remplit et vide la même machine", "Fills and empties the same machine"),
    W + "coupler.entry": ("Entrée", "Entry"),
    W + "coupler.entry.tip": ("Remplit le début d'une chaîne", "Fills the start of a line"),
    W + "coupler.exit": ("Sortie", "Exit"),
    W + "coupler.exit.tip": ("Vide la fin d'une chaîne", "Empties the end of a line"),
    W + "coupler.color.tip": ("L'entrée et la sortie d'une chaîne ont la même couleur", "The entry and exit of a line share a color"),
    W + "coupler.linked": ("Relié à l'autre bout", "Linked to the other end"),
    W + "coupler.does": ("La chaîne fait :", "The line does:"),
    W + "coupler.auto.tip": ("Ce que fait la première machine", "Whatever the first machine does"),
}

if __name__ == "__main__":
    b.texts()
    print("ok")
