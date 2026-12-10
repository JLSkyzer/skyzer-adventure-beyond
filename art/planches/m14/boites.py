"""Modèles en boîtes (16 px = 1 bloc) : textures peintes ici, rendu 3D hors jeu (numpy + PIL).

Repère : y vers le haut, y = 0 au sol, la créature regarde vers +z. Aucune texture n'est lue : tout est généré.
"""
import math
import zlib

import numpy as np
from PIL import Image

# Palette d'IDENTITE.md et ses déclinaisons
NUIT = (11, 15, 26)
AUBE = (255, 122, 69)
AURORE = (62, 230, 196)
TEXTE = (232, 238, 252)
RUPTURE = (255, 72, 104)      # aube poussée vers le rouge : la fêlure
AMBRE = (255, 190, 85)        # aube éclaircie : les yeux des machines


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


class Mat:
    """Matière : couleur de base + grain + motif, peinte face par face."""

    def __init__(self, color, grain=9, edge=-16, pattern=None, emissive=False, alpha=255, top=None, res=1):
        self.color, self.grain, self.edge = color, grain, edge
        self.pattern, self.emissive, self.alpha, self.top = pattern, emissive, alpha, top
        self.res = res

    def paint(self, face, w, h, seed):
        rng = np.random.default_rng(seed)
        img = np.zeros((h, w, 4), np.float32)
        base = self.top if (self.top and face == "top") else self.color
        img[..., :3] = base
        img[..., 3] = self.alpha
        glow = np.full((h, w), 1.0 if self.emissive else 0.0, np.float32)
        if self.grain:
            img[..., :3] += rng.integers(-self.grain, self.grain + 1, (h, w))[..., None]
        if self.edge and w > 2 and h > 2:
            img[0, :, :3] -= self.edge * 0.6
            img[:, 0, :3] += self.edge * 0.2
            img[-1, :, :3] += self.edge
            img[:, -1, :3] += self.edge * 0.7
        if self.pattern:
            self.pattern(img, glow, face, w, h, rng)
        np.clip(img, 0, 255, out=img)
        return img, glow


def put(img, glow, x, y, color, emis=0.0, alpha=None):
    h, w = glow.shape
    if 0 <= x < w and 0 <= y < h:
        img[y, x, :3] = color
        if alpha is not None:
            img[y, x, 3] = alpha
        glow[y, x] = emis


# ------------------------------------------------------------------ motifs

def speckles(color, density, emis=0.0, faces=None):
    def f(img, glow, face, w, h, rng):
        if faces and face not in faces:
            return
        for _ in range(int(w * h * density + rng.random())):
            put(img, glow, int(rng.integers(w)), int(rng.integers(h)), color, emis)
    return f


def cracks(color, n=1, emis=1.0, halo=None, faces=None):
    """Fêlures en ligne brisée."""
    def f(img, glow, face, w, h, rng):
        if faces and face not in faces:
            return
        if w < 3 or h < 3:
            return
        for _ in range(max(1, int(n * w * h / 80))):
            x, y = int(rng.integers(w)), 0 if rng.random() < .5 else int(rng.integers(h))
            for _ in range(int(max(w, h) * .9)):
                if halo:
                    put(img, glow, x + 1, y, halo, 0.0)
                put(img, glow, x, y, color, emis)
                x += int(rng.integers(-1, 2))
                y += 1 if rng.random() < .75 else 0
    return f


def plates(dark, step=5, rivet=None, faces=None):
    """Tôles rivetées."""
    def f(img, glow, face, w, h, rng):
        if faces and face not in faces:
            return
        for y in range(step - 1, h - 1, step):
            img[y, :, :3] = dark
        if rivet and w > 3 and h > 3:
            for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
                put(img, glow, x, y, rivet)
    return f


def stripes(color, step=3, emis=0.0, faces=None):
    def f(img, glow, face, w, h, rng):
        if faces and face not in faces:
            return
        for y in range(1, h, step):
            img[y, :, :3] = color
            glow[y, :] = emis
    return f


def gear_mark(light, dark, face_name="top"):
    """Engrenage gravé."""
    def f(img, glow, face, w, h, rng):
        if face != face_name:
            return
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = min(w, h) / 2 - .6
        for y in range(h):
            for x in range(w):
                dx, dy = x - cx, y - cy
                d = math.hypot(dx, dy)
                a = math.atan2(dy, dx)
                outer = r if math.cos(a * 8) > 0 else r * .76
                if r * .30 < d <= outer * .98:
                    put(img, glow, x, y, light, 0.35)
                elif d <= r * .30:
                    put(img, glow, x, y, dark)
    return f


def wing(shape, inner, outer, vein, spot=None, flip=False, alpha=255, star=None):
    """Aile découpée par alpha. shape(u, v) -> bool, u = 0 à la racine, v = 0 en haut."""
    def f(img, glow, face, w, h, rng):
        if face not in ("front", "back"):
            img[..., 3] = 0
            return
        mirror = flip != (face == "back")
        for y in range(h):
            for x in range(w):
                u = (x + .5) / w
                if mirror:
                    u = 1 - u
                v = (y + .5) / h
                if not shape(u, v):
                    img[y, x, 3] = 0
                    continue
                c = mix(inner, outer, min(1, u * 1.1))
                img[y, x, :3] = np.array(c) + rng.integers(-6, 7)
                img[y, x, 3] = alpha
                edge = not (shape(u + 1.2 / w, v) and shape(u, v + 1.2 / h) and shape(u, v - 1.2 / h))
                if edge:
                    img[y, x, :3] = vein
                    img[y, x, 3] = 255
                    glow[y, x] = .35
        for k in (.18, .52, .86):
            for i in range(w * 2):
                u = i / (w * 2)
                v = .45 + (k - .45) * u
                if shape(u, v):
                    x = int((1 - u if mirror else u) * w)
                    put(img, glow, min(w - 1, x), int(v * h), vein, .15, 255)
        if spot:
            (su, sv, r, col) = spot
            for y in range(h):
                for x in range(w):
                    u = (x + .5) / w
                    if mirror:
                        u = 1 - u
                    d = math.hypot((u - su) * w, ((y + .5) / h - sv) * h)
                    if d < r * .5:
                        put(img, glow, x, y, TEXTE, .8, 255)
                    elif d < r:
                        put(img, glow, x, y, col, .8, 255)
        if star:
            for _ in range(int(w * h * .035)):
                x, y = int(rng.integers(w)), int(rng.integers(h))
                if img[y, x, 3]:
                    put(img, glow, x, y, star, 1.0, 255)
    return f


def ragged(depth=.45):
    """Bas déchiré d'une étoffe (alpha)."""
    def f(img, glow, face, w, h, rng):
        if face in ("top", "bottom"):
            return
        cut = int(rng.integers(0, max(1, int(h * depth))))
        for x in range(w):
            cut = int(np.clip(cut + rng.integers(-3, 4), 0, h * depth))
            if cut:
                img[h - cut:, x, 3] = 0
    return f


def combine(*fs):
    def f(*a):
        for g in fs:
            g(*a)
    return f


# ------------------------------------------------------------------ géométrie

class Model:
    def __init__(self, name):
        self.name = name
        self.cubes = []       # (p0, p1, mat, transforms, tag)
        self.scale = 1.0

    def box(self, x, y, z, w, h, d, mat, rot=None, pivot=None, tag=None):
        """Boîte de coin (x,y,z) et de taille (w,h,d) ; rot = (rx,ry,rz) en degrés autour de pivot."""
        tr = []
        if rot:
            tr.append((pivot or (x + w / 2, y + h / 2, z + d / 2), rot))
        self.cubes.append(((x, y, z), (x + w, y + h, z + d), mat, tr, tag))

    def pair(self, x, y, z, w, h, d, mat, rot=None, pivot=None, tag=None):
        """La boîte et sa symétrique par rapport au plan x = 0."""
        self.box(x, y, z, w, h, d, mat, rot, pivot, tag)
        mrot = (rot[0], -rot[1], -rot[2]) if rot else None
        mpiv = (-pivot[0], pivot[1], pivot[2]) if pivot else None
        self.box(-x - w, y, z, w, h, d, mat, mrot, mpiv, tag)


def rot_matrix(rx, ry, rz):
    rx, ry, rz = (math.radians(a) for a in (rx, ry, rz))
    mx = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]])
    my = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
    mz = np.array([[math.cos(rz), -math.sin(rz), 0], [math.sin(rz), math.cos(rz), 0], [0, 0, 1]])
    return mz @ my @ mx


FACES = {
    "front": ((0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1), 0, 1, (0, 0, 1)),
    "back": ((1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0), 0, 1, (0, 0, -1)),
    "right": ((1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1), 2, 1, (1, 0, 0)),
    "left": ((0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0), 2, 1, (-1, 0, 0)),
    "top": ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1), 0, 2, (0, 1, 0)),
    "bottom": ((0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0), 0, 2, (0, -1, 0)),
}


def build_faces(model, skip=()):
    faces = []
    for i, (p0, p1, mat, tr, tag) in enumerate(model.cubes):
        if tag in skip:
            continue
        size = [p1[k] - p0[k] for k in range(3)]
        for name, (a, b, c, d, au, av, n) in FACES.items():
            w, h = max(1, int(round(size[au] * mat.res))), max(1, int(round(size[av] * mat.res)))
            if size[au] <= .05 or size[av] <= .05:
                continue
            pts = np.array([[p1[k] if corner[k] else p0[k] for k in range(3)] for corner in (a, b, c, d)], float)
            nrm = np.array(n, float)
            for pivot, rot in tr:
                m = rot_matrix(*rot)
                pts = (pts - pivot) @ m.T + pivot
                nrm = m @ nrm
            seed = zlib.crc32(f"{model.name}:{i}:{name}".encode())
            tex, glow = mat.paint(name, w, h, seed)
            faces.append((pts * model.scale, nrm, tex, glow))
    return faces


def view_matrix(yaw, pitch):
    return rot_matrix(pitch, 0, 0) @ rot_matrix(0, yaw, 0)


def projected_bounds(faces, yaw, pitch):
    v = view_matrix(yaw, pitch)
    p = np.concatenate([f[0] for f in faces]) @ v.T
    return p.min(0), p.max(0)


def size_blocks(faces):
    p = np.concatenate([f[0] for f in faces])
    return (p.max(0) - p.min(0)) / 16.0


LIGHT = np.array([-.45, .75, .65])
LIGHT /= np.linalg.norm(LIGHT)


def render(faces, yaw, pitch, scale, W, H, center):
    """Rend sur une toile transparente W x H ; center = point de vue (x, y) placé au milieu."""
    v = view_matrix(yaw, pitch)
    col = np.zeros((H, W, 3), np.float32)
    cov = np.zeros((H, W), np.float32)
    zb = np.full((H, W), -1e9, np.float32)
    em = np.zeros((H, W, 3), np.float32)

    prepared = []
    for pts, nrm, tex, glow in faces:
        n = v @ nrm
        if n[2] <= 1e-4:
            continue
        p = pts @ v.T
        s = np.empty((4, 3))
        s[:, 0] = W / 2 + (p[:, 0] - center[0]) * scale
        s[:, 1] = H / 2 - (p[:, 1] - center[1]) * scale
        s[:, 2] = p[:, 2]
        translucent = bool(((tex[..., 3] > 0) & (tex[..., 3] < 250)).any())
        shade = .50 + .62 * max(0.0, float(n @ LIGHT))
        rim = max(0.0, 1 - n[2]) ** 2
        prepared.append((translucent, s[:, 2].mean(), s, tex, glow, shade, rim))
    prepared.sort(key=lambda f: (f[0], f[1]))

    uv = np.array([[0, 0], [1, 0], [1, 1], [0, 1]], float)
    for translucent, _, s, tex, glow, shade, rim in prepared:
        th, tw = glow.shape
        for tri in ((0, 1, 2), (0, 2, 3)):
            q = s[list(tri)]
            x0, y0 = np.floor(q[:, :2].min(0)).astype(int)
            x1, y1 = np.ceil(q[:, :2].max(0)).astype(int)
            x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, W), min(y1, H)
            if x0 >= x1 or y0 >= y1:
                continue
            (ax, ay), (bx, by), (cx, cy) = q[:, :2]
            den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
            if abs(den) < 1e-6:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
            l0 = ((by - cy) * (gx - cx) + (cx - bx) * (gy - cy)) / den
            l1 = ((cy - ay) * (gx - cx) + (ax - cx) * (gy - cy)) / den
            l2 = 1 - l0 - l1
            inside = (l0 >= -1e-5) & (l1 >= -1e-5) & (l2 >= -1e-5)
            if not inside.any():
                continue
            z = l0 * q[0, 2] + l1 * q[1, 2] + l2 * q[2, 2]
            t = uv[list(tri)]
            u = l0 * t[0, 0] + l1 * t[1, 0] + l2 * t[2, 0]
            vv = l0 * t[0, 1] + l1 * t[1, 1] + l2 * t[2, 1]
            ix = np.clip((u * tw).astype(int), 0, tw - 1)
            iy = np.clip((vv * th).astype(int), 0, th - 1)
            sample = tex[iy, ix]
            g = glow[iy, ix]
            a = sample[..., 3] / 255.0
            ys, xs = slice(y0, y1), slice(x0, x1)
            ok = inside & (a > 0) & (z > zb[ys, xs] + (0 if not translucent else -1e-3))
            if not ok.any():
                continue
            lit = shade + (1.08 - shade) * g
            rgb = sample[..., :3] * lit[..., None] + np.array(AURORE, np.float32) * (rim * .16) * (1 - g)[..., None]
            rgb = np.clip(rgb, 0, 255)
            aa = np.where(ok, a, 0)[..., None]
            col[ys, xs] = col[ys, xs] * (1 - aa) + rgb * aa
            cov[ys, xs] = cov[ys, xs] + (1 - cov[ys, xs]) * aa[..., 0]
            em[ys, xs] = em[ys, xs] * (1 - aa) + sample[..., :3] * g[..., None] * aa
            if not translucent:
                zb[ys, xs] = np.where(ok, z, zb[ys, xs])

    # col est prémultiplié par la couverture
    straight = col / np.maximum(cov, 1e-4)[..., None]
    rgba = np.dstack([np.clip(straight, 0, 255), cov * 255]).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA"), Image.fromarray(np.clip(em, 0, 255).astype(np.uint8), "RGB")
