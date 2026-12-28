"""En-têtes des pages de terminaux : le modèle du bloc sur le fond des autres vignettes.

    py tools/art/entetes_terminaux.py
"""
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

R = Path(__file__).resolve().parents[2]
H = R / "src/main/resources/assets/skyzer_beyond/html"
back = Image.open(H / "pause/img/orders.webp").convert("RGB")
W, T = back.size
sky = Image.new("RGB", (W, T))
for y in range(T):
    sky.paste(back.getpixel((2, y)), (0, y, W, y + 1))
for name in ("shipping_terminal", "auto_order_terminal", "auto_shipping_terminal"):
    with tempfile.TemporaryDirectory() as d:
        subprocess.run([sys.executable, str(R / "tools/art/voir_modeles.py"), f"{d}/v.png", name + ":0"], check=True, capture_output=True)
        shot = Image.open(f"{d}/v.png").convert("RGB")
    flat = Image.new("RGB", shot.size, shot.getpixel((2, 2)))
    mask = ImageChops.difference(shot, flat).convert("L").point(lambda v: 255 if v > 3 else 0)
    box = mask.getbbox()
    k = 196 / (box[3] - box[1])
    size = (round((box[2] - box[0]) * k), 196)
    x, y = (W - size[0]) // 2, 22
    layer, hole = Image.new("RGB", (W, T)), Image.new("L", (W, T))
    layer.paste(shot.crop(box).resize(size, Image.LANCZOS), (x, y))
    hole.paste(mask.crop(box).resize(size, Image.LANCZOS), (x, y))
    out, dark = sky.copy(), Image.new("L", (W, T))
    ImageDraw.Draw(dark).ellipse((x, y + 172, x + size[0], y + 206), fill=150)
    out.paste((4, 7, 14), (0, 0), dark.filter(ImageFilter.GaussianBlur(7)))
    out.paste(layer, (0, 0), hole)
    # les parties lumineuses débordent un peu
    hot = Image.composite(layer, Image.new("RGB", (W, T)), hole).convert("HSV").split()
    lit = ImageChops.multiply(hot[1].point(lambda v: 255 if v > 90 else 0), hot[2].point(lambda v: 255 if v > 215 else 0))
    glow = Image.composite(layer, Image.new("RGB", (W, T)), ImageChops.multiply(lit, hole)).filter(ImageFilter.GaussianBlur(6))
    ImageChops.screen(out, glow.point(lambda v: min(255, int(v * .8)))).save(H / f"kit/art/{name}.webp", quality=88, method=6)
