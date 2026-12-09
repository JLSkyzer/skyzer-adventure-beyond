"""Textures de la Borne du Réseau (16x16) : flanc métal sombre à liseré aube, écran aurore, dessus. Sources SVG dans art/economy/."""
import os
from PIL import Image
ROOT = os.path.join(os.path.dirname(__file__), '..', '..')
PNG = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'skyzer_beyond', 'textures', 'block')
SVG = os.path.join(ROOT, 'art', 'economy')
os.makedirs(PNG, exist_ok=True)
def rgb(h): h=h.lstrip('#'); return tuple(int(h[i:i+2],16) for i in (0,2,4))
def save(name, grid):
    img = Image.new('RGBA', (16,16), (0,0,0,0)); rects=[]
    for y in range(16):
        for x in range(16):
            c = grid[y][x]
            if c:
                img.putpixel((x,y), rgb(c)+(255,)); rects.append(f'<rect x="{x}" y="{y}" width="1" height="1" fill="{c}"/>')
    img.save(os.path.join(PNG, name+'.png'))
    open(os.path.join(SVG, name+'.svg'),'w',encoding='utf-8').write('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 16 16" shape-rendering="crispEdges">'+''.join(rects)+'</svg>\n')
def blank(c): return [[c]*16 for _ in range(16)]
# flanc
g = blank('#141a28')
for i in range(16):
    g[0][i]=g[15][i]='#263042'; g[i][0]=g[i][15]='#263042'
for i in range(2,14): g[2][i]='#1c2436'; g[13][i]='#0b0f1a'
for y in (4,8,12):
    for x in range(3,13): g[y][x]='#ff7a45' if y==8 else '#1c2436'
save('borne_side', g)
# écran : fond nuit, cadre aurore, losange ⟡ au centre
g = blank('#0b0f1a')
for i in range(16):
    g[0][i]=g[15][i]=g[i][0]=g[i][15]='#3ee6c4'
for y in range(16):
    for x in range(16):
        d = abs(x-7.5)+abs(y-7.5)
        if d<=5.5 and d>4: g[y][x]='#3ee6c4'
        if d<=2: g[y][x]='#ff7a45'
for x in range(3,13): g[3][x]='#1d8f7a'; g[12][x]='#1d8f7a'
save('borne_screen', g)
# dessus
g = blank('#1c2436')
for i in range(16):
    g[0][i]=g[15][i]=g[i][0]=g[i][15]='#263042'
for y in range(5,11):
    for x in range(5,11): g[y][x]='#0b0f1a'
for x in range(6,10): g[7][x]=g[8][x]='#ff7a45'
save('borne_top', g)
