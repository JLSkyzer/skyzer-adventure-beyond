# Écran de chargement du jeu

Notice réécrite par le mod à chaque démarrage.

Lu par le **client**, au lancement du jeu : mettez les fichiers dans `config/skyzer_beyond/loading/` de chaque
joueur (par le modpack), pas seulement sur le serveur. Aucune commande : relancer le jeu.

- `layers/<nom>.png` : remplace le calque du même nom (`sky.png`, `logo.png`, `ground.png`...). PNG, 4096 pixels de
  côté et 16 Mio au plus.
- `manifest.json` (facultatif) : remplace **toute** la description de la scène.

| champ | valeurs |
|---|---|
| `version` | `1` |
| `size` | `[largeur, hauteur]` de la scène, 1 à 8192 |
| `layers` | 1 à 64 : `id`, `file` (`[a-z0-9_-].png`, présent dans le mod ou dans `layers/`), `z` (ordre), `anim` |
| `anim.type` | `none`, `twinkle`, `pulse`, `rotate`, `drift`, `shooting_star` ; sauf `none`, `period` > 0 (secondes) ; `phase` facultatif |
| selon le type | `twinkle`/`pulse` : `min`, `max` (0 à 1) ; `rotate` : `from` `[x, y]` ; `drift` : `amplitude` (-256 à 256) ; `shooting_star` : `from`, `to`, `duration` |
| `bar` | `y`, `width`, `height` (0 à 1) |
| `quotes` | `y` (0 à 1), `intervalMillis` (1000 au moins) |

<!-- test: manifest -->
```json
{
  "version": 1,
  "size": [2560, 1440],
  "layers": [ { "id": "sky", "file": "sky.png", "z": 0, "anim": { "type": "none" } } ],
  "bar": { "y": 0.86, "width": 0.46, "height": 0.006 },
  "quotes": { "y": 0.92, "intervalMillis": 7000 }
}
```

Pièges : un fichier refusé laisse celui du mod, avec la raison dans `logs/skyzer-earlywindow.log`.

## English summary

Client-side only, read at game start: PNG layer overrides in `layers/`, or a full `manifest.json`. Restart the game.
