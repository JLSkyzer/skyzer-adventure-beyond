"""Génère les 9 objets monnaie (16x16) : un .svg source (art/economy/) et le .png du jeu, depuis la même grille de pixels.
Usage : python tools/art/currency.py   (identité : docs/IDENTITE.md)"""
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', '..')
SVG_DIR = os.path.join(ROOT, 'art', 'economy')
PNG_DIR = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'skyzer_beyond', 'textures', 'item')

def hexrgb(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))

def coin(base, light, dark, glint='#ffffff'):
    g = [[None] * 16 for _ in range(16)]
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= 6.6:
                g[y][x] = dark if d > 5.4 else base
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if 5.4 >= d > 4.6 and x + y < 15:
                g[y][x] = light
    # étincelle à quatre branches au centre
    for dx, dy in [(0, 0), (1, 0), (0, 1), (1, 1)]:
        g[7 + dy][7 + dx] = glint
    for dx, dy in [(-1, 0), (-1, 1), (2, 0), (2, 1), (0, -1), (1, -1), (0, 2), (1, 2)]:
        g[7 + dy][7 + dx] = light
    return g

def bill(base, light, dark):
    g = [[None] * 16 for _ in range(16)]
    # cristal-billet : rectangle aux coins taillés, facettes
    for y in range(3, 13):
        for x in range(1, 15):
            cut = (x in (1, 14) and y in (3, 12))
            if not cut:
                g[y][x] = base
    for x in range(1, 15):
        if g[3][x]: g[3][x] = light
        if g[12][x]: g[12][x] = dark
    for y in range(3, 13):
        if g[y][1]: g[y][1] = light
        if g[y][14]: g[y][14] = dark
    for i in range(5):
        if g[4 + i][3 + i]: g[4 + i][3 + i] = light
    for dx, dy in [(0, 0), (1, 0), (0, 1), (1, 1)]:
        g[7 + dy][7 + dx] = '#ffffff'
    for dx, dy in [(-1, 0), (-1, 1), (2, 0), (2, 1), (0, -1), (1, -1), (0, 2), (1, 2)]:
        g[7 + dy][7 + dx] = light
    return g

ITEMS = {
    'coin_10c': coin('#b8734a', '#e0a07a', '#7a4a2e'),
    'coin_50c': coin('#a3794a', '#d4a870', '#6b4a2a'),
    'coin_1': coin('#b6c2cf', '#e8eef5', '#6f7b88'),
    'coin_5': coin('#7fd6c8', '#c4f5ec', '#3f8f84'),
    'coin_10': coin('#ffb15c', '#ffe0b5', '#b86a22'),
    'coin_50': coin('#ff7a45', '#ffc9a8', '#b04418'),
    'bill_100': bill('#3ee6c4', '#b9fbee', '#1d8f7a'),
    'bill_500': bill('#8f7bff', '#d3caff', '#4a3bb0'),
    'bill_1000': bill('#ff7a45', '#ffd0b0', '#a8401a'),
}

os.makedirs(SVG_DIR, exist_ok=True)
os.makedirs(PNG_DIR, exist_ok=True)
for name, grid in ITEMS.items():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    rects = []
    for y in range(16):
        for x in range(16):
            c = grid[y][x]
            if c:
                img.putpixel((x, y), hexrgb(c) + (255,))
                rects.append(f'<rect x="{x}" y="{y}" width="1" height="1" fill="{c}"/>')
    img.save(os.path.join(PNG_DIR, name + '.png'))
    with open(os.path.join(SVG_DIR, name + '.svg'), 'w', encoding='utf-8') as f:
        f.write('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 16 16" shape-rendering="crispEdges">' + ''.join(rects) + '</svg>\n')
print('ok', len(ITEMS))
