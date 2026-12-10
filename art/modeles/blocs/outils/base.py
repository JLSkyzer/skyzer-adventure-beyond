"""Modèle de bloc en éléments Java, atlas de textures 16/32 et écriture du JSON (1.20.1, extensions Forge)."""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
SORTIE = HERE.parent                      # art/modeles/blocs : même arborescence que assets/skyzer_beyond
NS = "skyzer_beyond"
DIRS = ("north", "south", "west", "east", "up", "down")
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0),
           "down": (0, -1, 0)}
ANGLES = (-45, -22.5, 0, 22.5, 45)


def rotate(p, rot):
    axis, angle, origin = rot
    a = math.radians(angle)
    c, s = math.cos(a), math.sin(a)
    x, y, z = (p[i] - origin[i] for i in range(3))
    if axis == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return [x + origin[0], y + origin[1], z + origin[2]]


def corners(p1, p2, d):
    """Coins [haut gauche, haut droit, bas droit, bas gauche] de la face d, dans la convention de Minecraft."""
    x1, y1, z1 = p1
    x2, y2, z2 = p2
    return {
        "north": [(x2, y2, z1), (x1, y2, z1), (x1, y1, z1), (x2, y1, z1)],
        "south": [(x1, y2, z2), (x2, y2, z2), (x2, y1, z2), (x1, y1, z2)],
        "west": [(x1, y2, z1), (x1, y2, z2), (x1, y1, z2), (x1, y1, z1)],
        "east": [(x2, y2, z2), (x2, y2, z1), (x2, y1, z1), (x2, y1, z2)],
        "up": [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)],
        "down": [(x1, y1, z2), (x2, y1, z2), (x2, y1, z1), (x1, y1, z1)],
    }[d]


def face_geometry(p1, p2, d):
    """(largeur, hauteur, ox, oy) : taille en unités et position dans la grille 16 x 16 de la face."""
    x1, y1, z1 = p1
    x2, y2, z2 = p2
    return {
        "north": (x2 - x1, y2 - y1, 16 - x2, 16 - y2),
        "south": (x2 - x1, y2 - y1, x1, 16 - y2),
        "west": (z2 - z1, y2 - y1, z1, 16 - y2),
        "east": (z2 - z1, y2 - y1, 16 - z2, 16 - y2),
        "up": (x2 - x1, z2 - z1, x1, z1),
        "down": (x2 - x1, z2 - z1, x1, 16 - z2),
    }[d]


class Element:
    def __init__(self, p1, p2, mat, rot, faces, only, group):
        self.p1, self.p2, self.mat, self.rot = p1, p2, mat, rot
        self.faces, self.only, self.group = faces or {}, only, group


class Bloc:
    def __init__(self, name, render_type=None):
        self.name, self.render_type = name, render_type
        self.elements = []
        self.group = "socle"

    def box(self, x1, y1, z1, x2, y2, z2, mat, rot=None, faces=None, only=None, group=None):
        p1, p2 = (x1, y1, z1), (x2, y2, z2)
        assert all(-16 <= v <= 32 for v in p1 + p2), (self.name, p1, p2)
        assert all(p2[i] >= p1[i] for i in range(3)), (self.name, p1, p2)
        if rot:
            assert rot[1] in ANGLES and rot[0] in "xyz", (self.name, rot)
        self.elements.append(Element(p1, p2, mat, rot, faces, only, group or self.group))
        return self.elements[-1]

    def _hidden(self, el, d):
        """Face entièrement collée à l'intérieur d'un autre élément opaque et droit : inutile de la garder."""
        if el.rot:
            return False
        n = NORMALS[d]
        pts = [[c[i] + n[i] * .01 for i in range(3)] for c in corners(el.p1, el.p2, d)]
        for other in self.elements:
            if other is el or other.rot or other.only or other.group != el.group:
                continue
            mat = other.mat
            if getattr(mat, "alpha", False):
                continue
            if all(other.p1[i] - 1e-6 <= p[i] <= other.p2[i] + 1e-6 for p in pts for i in range(3)):
                return True
        return False

    def patches(self):
        """[(élément, face, matière, image du morceau)]"""
        out = []
        for el in self.elements:
            for d in DIRS:
                if el.only is not None and d not in el.only:
                    continue
                w, h, ox, oy = face_geometry(el.p1, el.p2, d)
                if w <= 1e-6 or h <= 1e-6 or self._hidden(el, d):
                    continue
                mat = el.faces.get(d, el.mat)
                pw, ph = max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6))
                out.append((el, d, mat, mat.paint(d, pw, ph, int(math.floor(ox + 1e-6)), int(math.floor(oy + 1e-6)))))
        return out


def pack(images, size):
    """Range des morceaux dans des feuilles size x size ; renvoie (feuilles, position de chaque morceau)."""
    order = sorted(range(len(images)), key=lambda i: (-images[i].shape[0], -images[i].shape[1], i))
    sheets, shelves, where, seen = [], [], [None] * len(images), {}
    for i in order:
        img = images[i]
        h, w = img.shape[:2]
        key = (w, h, img.tobytes())
        if key in seen:
            where[i] = seen[key]
            continue
        assert w <= size and h <= size, (w, h)
        for shelf in shelves:
            s, y, sh, x = shelf
            if h <= sh and x + w <= size:
                shelf[3] += w
                break
        else:
            for s in range(len(sheets) + 1):
                if s == len(sheets):
                    sheets.append(np.zeros((size, size, 4), np.uint8))
                    top = 0
                else:
                    top = sum(sf[2] for sf in shelves if sf[0] == s)
                if top + h <= size:
                    break
            shelf = [s, top, h, w]
            shelves.append(shelf)
            x = 0
        sheets[shelf[0]][shelf[1]:shelf[1] + h, x:x + w] = img
        where[i] = seen[key] = (shelf[0], x, shelf[1], w, h)
    return sheets, where


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def num(v):
    return int(v) if float(v).is_integer() else round(float(v), 4)


def export_bloc(bloc, force_size=None):
    patches = bloc.patches()
    images = [p[3] for p in patches]
    area = sum(i.shape[0] * i.shape[1] for i in images)
    size = 16 if area <= 256 and max(max(i.shape[:2]) for i in images) <= 16 else 32
    size = force_size or size
    sheets, where = pack(images, size)
    if force_size:
        assert len(sheets) == 1, (bloc.name, len(sheets))
    tex_dir = SORTIE / "textures/block"
    tex_dir.mkdir(parents=True, exist_ok=True)
    textures = {}
    for k, sheet in enumerate(sheets):
        name = bloc.name if k == 0 else f"{bloc.name}_{k + 1}"
        Image.fromarray(sheet, "RGBA").save(tex_dir / f"{name}.png", optimize=True)
        textures[str(k)] = f"{NS}:block/{name}"
    textures["particle"] = textures["0"]

    elements = []
    bloc.exported = []
    for el in bloc.elements:
        faces = {}
        glow = []
        for (e, d, mat, img), pos in zip(patches, where):
            if e is not el:
                continue
            s, x, y, w, h = pos
            k = 16 / size
            face = {"uv": [num(x * k), num(y * k), num((x + w) * k), num((y + h) * k)], "texture": f"#{s}"}
            on_edge = {"north": el.p1[2] == 0, "south": el.p2[2] == 16, "west": el.p1[0] == 0,
                       "east": el.p2[0] == 16, "up": el.p2[1] == 16, "down": el.p1[1] == 0}[d]
            if on_edge and not el.rot:
                face["cullface"] = d
            faces[d] = face
            glow.append(mat.glow)
        if not faces:
            continue
        data = {"from": [num(v) for v in el.p1], "to": [num(v) for v in el.p2]}
        if el.rot:
            axis, angle, origin = el.rot
            data["rotation"] = {"angle": angle, "axis": axis, "origin": [num(v) for v in origin]}
        full = {"block_light": 15, "sky_light": 15}
        if all(glow):
            data["shade"] = False
            data["forge_data"] = full
        else:
            for face, g in zip(faces.values(), glow):
                if g:
                    face["forge_data"] = full
        data["faces"] = faces
        elements.append(data)
        bloc.exported.append((el.group, data))

    model = {"parent": "minecraft:block/block"}
    alphas = set()
    for img in images:
        alphas.update(np.unique(img[..., 3]).tolist())
    if bloc.render_type or any(0 < a < 255 for a in alphas):
        model["render_type"] = bloc.render_type or "minecraft:translucent"
    elif 0 in alphas:
        model["render_type"] = "minecraft:cutout"
    model["textures"] = textures
    model["elements"] = elements
    write_json(SORTIE / f"models/block/{bloc.name}.json", model)
    return model
