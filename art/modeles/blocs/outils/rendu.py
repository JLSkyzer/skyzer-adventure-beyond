"""Rend les JSON et les PNG réellement exportés (UV, rotations, faces émissives Forge), hors jeu (numpy + PIL)."""
import json
import math

import numpy as np
from PIL import Image

from base import NS, SORTIE, corners, rotate

LIGHT = np.array([-.45, .75, .65])
LIGHT /= np.linalg.norm(LIGHT)
_TEX = {}


def texture(ref):
    if ref not in _TEX:
        path = SORTIE / "textures" / (ref.split(":", 1)[1] + ".png")
        _TEX[ref] = np.array(Image.open(path).convert("RGBA")).astype(np.float32)
    return _TEX[ref]


def faces_of(name, offset=(0, 0, 0), yrot=0, only_elements=None):
    """[(4 points, morceau de texture, émissif)] d'un modèle exporté."""
    model = json.loads((SORTIE / f"models/block/{name}.json").read_text(encoding="utf-8"))
    out = []
    for i, el in enumerate(model["elements"]):
        if only_elements is not None and i not in only_elements:
            continue
        rot = el.get("rotation")
        for d, face in el["faces"].items():
            tex = texture(model["textures"][face["texture"][1:]])
            th, tw = tex.shape[:2]
            u1, v1, u2, v2 = face["uv"]
            x1, y1 = int(round(u1 * tw / 16)), int(round(v1 * th / 16))
            x2, y2 = int(round(u2 * tw / 16)), int(round(v2 * th / 16))
            patch = tex[y1:y2, x1:x2]
            pts = []
            for p in corners(el["from"], el["to"], d):
                if rot:
                    p = rotate(p, (rot["axis"], rot["angle"], rot["origin"]))
                if yrot:
                    p = rotate(p, ("y", yrot, (8, 8, 8)))
                pts.append([p[k] + offset[k] for k in range(3)])
            glow = "forge_data" in el or "forge_data" in face
            out.append((np.array(pts, float), patch, glow))
    return out


def view_matrix(yaw, pitch):
    a, b = math.radians(yaw), math.radians(pitch)
    my = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    mx = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]])
    return mx @ my


def bounds(faces, yaw, pitch):
    v = view_matrix(yaw, pitch)
    p = np.concatenate([f[0] for f in faces]) @ v.T
    return p.min(0), p.max(0)


def render(faces, yaw, pitch, scale, W, H, center):
    v = view_matrix(yaw, pitch)
    col = np.zeros((H, W, 3), np.float32)
    cov = np.zeros((H, W), np.float32)
    zb = np.full((H, W), -1e9, np.float32)
    em = np.zeros((H, W, 3), np.float32)
    prepared = []
    for pts, tex, glow in faces:
        nrm = np.cross(pts[3] - pts[0], pts[1] - pts[0])
        length = np.linalg.norm(nrm)
        if length < 1e-9 or not tex.size:
            continue
        n = v @ (nrm / length)
        if n[2] <= 1e-4:
            continue
        p = pts @ v.T
        s = np.empty((4, 3))
        s[:, 0] = W / 2 + (p[:, 0] - center[0]) * scale
        s[:, 1] = H / 2 - (p[:, 1] - center[1]) * scale
        s[:, 2] = p[:, 2]
        translucent = bool(((tex[..., 3] > 0) & (tex[..., 3] < 250)).any())
        shade = .52 + .62 * max(0.0, float(n @ LIGHT))
        prepared.append((translucent, s[:, 2].mean(), s, tex, glow, shade))
    prepared.sort(key=lambda f: (f[0], f[1]))
    uv = np.array([[0, 0], [1, 0], [1, 1], [0, 1]], float)
    for translucent, _, s, tex, glow, shade in prepared:
        th, tw = tex.shape[:2]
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
            a = sample[..., 3] / 255.0
            ys, xs = slice(y0, y1), slice(x0, x1)
            ok = inside & (a > 0) & (z > zb[ys, xs] + 1e-4)
            if not ok.any():
                continue
            lit = 1.04 if glow else shade
            rgb = np.clip(sample[..., :3] * lit, 0, 255)
            aa = np.where(ok, a, 0)[..., None]
            col[ys, xs] = col[ys, xs] * (1 - aa) + rgb * aa
            cov[ys, xs] = cov[ys, xs] + (1 - cov[ys, xs]) * aa[..., 0]
            em[ys, xs] = em[ys, xs] * (1 - aa) + (sample[..., :3] * ((sample[..., :3].max(-1) / 255.0) ** 4)[..., None] * aa if glow else 0)
            if not translucent:
                zb[ys, xs] = np.where(ok, z, zb[ys, xs])
    straight = col / np.maximum(cov, 1e-4)[..., None]
    rgba = np.dstack([np.clip(straight, 0, 255), cov * 255]).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA"), Image.fromarray(np.clip(em, 0, 255).astype(np.uint8), "RGB")
