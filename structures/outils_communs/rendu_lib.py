"""Bibliothèque commune : écriture .schem (Sponge v2) et GLB texturé à partir des vrais modèles de blocs du pack.

Les textures lues viennent des assets extraits du pack (jamais commités) : les GLB et aperçus HTML non plus.
"""
import base64
import gzip
import io
import json
import math
import os
import struct

import numpy as np
from PIL import Image

ASSETS = None


# ===================================================================================== .schem
def parse_state(st):
    if "[" in st:
        bid, rest = st.split("[", 1)
        props = dict(kv.split("=") for kv in rest[:-1].split(","))
    else:
        bid, props = st, {}
    return bid, props


def nbt_str(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def tag(tid, name, payload):
    return bytes([tid]) + nbt_str(name) + payload


def varint(v):
    out = bytearray()
    while True:
        b = v & 0x7F
        v >>= 7
        if v:
            out.append(b | 0x80)
        else:
            out.append(b)
            return bytes(out)


def _value(name, v):
    """Un champ NBT à partir d'une valeur Python (int, str, liste de 3 entiers)."""
    if isinstance(v, bool):
        return tag(1, name, bytes([1 if v else 0]))
    if isinstance(v, int):
        return tag(3, name, struct.pack(">i", v))
    if isinstance(v, str):
        return tag(8, name, nbt_str(v))
    raise TypeError(f"valeur NBT non gérée : {name}={v!r}")


def write_schem(path, blocks, origin_offset=(0, 0, 0), air_rule=None, metadata=None, markers=None):
    """blocks : {(x, y, z): état}. La case (0, 0, 0) du générateur est l'ancre ; Offset = coin bas + origin_offset.

    air_rule(x, y, z) : vrai -> air (dégage le terrain), faux -> structure_void (le monde reste).
    metadata : champs ajoutés à Metadata (SkyzerSolY est posé d'office) ; markers : [{type, pos, data}] en
    coordonnées du générateur (convertis en coordonnées du fichier).
    """
    xs = [k[0] for k in blocks]; ys = [k[1] for k in blocks]; zs = [k[2] for k in blocks]
    x0, y0, z0 = min(xs), min(ys), min(zs)
    W, H, L = max(xs) - x0 + 1, max(ys) - y0 + 1, max(zs) - z0 + 1
    palette = {"minecraft:structure_void": 0, "minecraft:air": 1}
    data = bytearray()
    for y in range(H):
        for z in range(L):
            for x in range(W):
                wx, wy, wz = x + x0, y + y0, z + z0
                st = blocks.get((wx, wy, wz))
                if st is None:
                    st = "minecraft:air" if (air_rule and air_rule(wx, wy, wz)) else "minecraft:structure_void"
                if st not in palette:
                    palette[st] = len(palette)
                data += varint(palette[st])
    pal = b"".join(tag(3, k, struct.pack(">i", v)) for k, v in palette.items()) + b"\x00"
    meta = tag(3, "SkyzerSolY", struct.pack(">i", -y0))
    for k, v in (metadata or {}).items():
        meta += _value(k, v)
    if markers:
        items = bytearray()
        for m in markers:
            px, py, pz = m["pos"]
            items += tag(8, "Type", nbt_str(m["type"]))
            items += tag(11, "Pos", struct.pack(">i", 3) + struct.pack(">iii", px - x0, py - y0, pz - z0))
            items += tag(10, "Data", b"".join(_value(k, v) for k, v in m.get("data", {}).items()) + b"\x00")
            items += b"\x00"
        meta += tag(9, "SkyzerMarqueurs", bytes([10]) + struct.pack(">i", len(markers)) + bytes(items))
    meta += b"\x00"
    off = (x0 + origin_offset[0], y0 + origin_offset[1], z0 + origin_offset[2])
    body = (tag(3, "Version", struct.pack(">i", 2))
            + tag(3, "DataVersion", struct.pack(">i", 3465))
            + tag(2, "Width", struct.pack(">h", W)) + tag(2, "Height", struct.pack(">h", H))
            + tag(2, "Length", struct.pack(">h", L))
            + tag(11, "Offset", struct.pack(">i", 3) + struct.pack(">iii", *off))
            + tag(3, "PaletteMax", struct.pack(">i", len(palette)))
            + tag(10, "Palette", pal)
            + tag(7, "BlockData", struct.pack(">i", len(data)) + bytes(data))
            + tag(9, "BlockEntities", bytes([10]) + struct.pack(">i", 0))
            + tag(10, "Metadata", meta)
            + b"\x00")
    root = tag(10, "Schematic", body)
    # mtime fixé : même contenu, même fichier (git ne voit pas de différence à la régénération)
    with open(path, "wb") as raw:
        with gzip.GzipFile(filename="", mode="wb", fileobj=raw, mtime=0) as f:
            f.write(root)
    return dict(taille=[W, H, L], origine=[x0, y0, z0], palette=len(palette))


# ===================================================================================== modèles
def rl(s, ns="minecraft"):
    return s if ":" in s else ns + ":" + s


_json = {}


def load_json(rel):
    if rel not in _json:
        try:
            with open(os.path.join(ASSETS, rel), encoding="utf-8") as f:
                _json[rel] = json.load(f)
        except Exception:
            _json[rel] = None
    return _json[rel]


_models = {}


def model(name):
    """Renvoie (elements, textures) d'un modèle, parents résolus."""
    name = rl(name)
    if name in _models:
        return _models[name]
    ns, p = name.split(":", 1)
    d = load_json(f"{ns}/models/{p}.json")
    if d is None:
        _models[name] = (None, {})
        return _models[name]
    elements = d.get("elements")
    textures = dict(d.get("textures") or {})
    par = d.get("parent")
    if par and not par.startswith("builtin/"):
        pe, pt = model(par)
        if elements is None:
            elements = pe
        textures = {**pt, **textures}
    _models[name] = (elements, textures)
    return _models[name]


def resolve_tex(t, textures, depth=0):
    while isinstance(t, str) and t.startswith("#") and depth < 10:
        t = textures.get(t[1:])
        depth += 1
    return rl(t) if isinstance(t, str) and not t.startswith("#") else None


def match(cond, props):
    if "OR" in cond:
        return any(match(c, props) for c in cond["OR"])
    if "AND" in cond:
        return all(match(c, props) for c in cond["AND"])
    for k, v in cond.items():
        if str(props.get(k, "")) not in str(v).lower().split("|"):
            return False
    return True


def variants_for(st):
    bid, props = parse_state(st)
    ns, p = bid.split(":", 1)
    d = load_json(f"{ns}/blockstates/{p}.json")
    if d is None:
        return None
    out = []
    if "variants" in d:
        best = None
        for key, v in d["variants"].items():
            conds = dict(kv.split("=") for kv in key.split(",")) if key else {}
            if all(props.get(k) == val for k, val in conds.items()):
                best = v
                break
        if best is None:
            best = next(iter(d["variants"].values()))
        out.append(best[0] if isinstance(best, list) else best)
    for part in d.get("multipart") or []:
        if "when" not in part or match(part["when"], props):
            a = part["apply"]
            out.append(a[0] if isinstance(a, list) else a)
    return out


# ===================================================================================== textures / atlas
TEX = {}


def tex_index(name):
    if name in TEX:
        return TEX[name][0]
    ns, p = name.split(":", 1)
    path = os.path.join(ASSETS, ns, "textures", p + ".png")
    try:
        im = Image.open(path).convert("RGBA")
        w = im.width
        im = im.crop((0, 0, w, w)).resize((16, 16), Image.NEAREST)
    except Exception:
        im = Image.new("RGBA", (16, 16), (255, 0, 255, 255))
    a = np.asarray(im)[:, :, 3]
    TEX[name] = (len(TEX), im, bool((a < 250).any()))
    return TEX[name][0]


# ===================================================================================== maillage
DIRS = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1),
        "west": (-1, 0, 0), "east": (1, 0, 0)}


def rot_y(v, a):
    c, s = round(math.cos(math.radians(a))), round(math.sin(math.radians(a)))
    x, y, z = v
    return (x * c - z * s, y, x * s + z * c)


def rot_x(v, a):
    c, s = round(math.cos(math.radians(a))), round(math.sin(math.radians(a)))
    x, y, z = v
    return (x, y * c + z * s, -y * s + z * c)


def face_quad(f, t, d):
    (x0, y0, z0), (x1, y1, z1) = f, t
    return {
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
    }[d]


def default_uv(f, t, d):
    (x0, y0, z0), (x1, y1, z1) = f, t
    return {"down": [x0, 16 - z1, x1, 16 - z0], "up": [x0, z0, x1, z1],
            "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0],
            "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[d]


TINT_GRASS = (124, 189, 107)
TINT_FOLIAGE = (89, 174, 48)
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def tint_for(bid):
    if "leaves" in bid and "azalea" not in bid:
        return TINT_FOLIAGE
    if bid in ("minecraft:grass_block", "minecraft:grass", "minecraft:tall_grass", "minecraft:fern"):
        return TINT_GRASS
    if bid == "minecraft:lily_pad":
        return (32, 128, 48)
    return (255, 255, 255)


_cache = {}


def baked(st):
    """Faces d'un état, en coordonnées bloc 0..1 : [(quad4, uv4, tex, shade_dir, cull_dir, tint)] + plein opaque ?"""
    if st in _cache:
        return _cache[st]
    bid, props = parse_state(st)
    faces = []
    full = False
    vs = variants_for(st) or []
    for v in vs:
        elements, textures = model(v.get("model", ""))
        if not elements:
            continue
        rx, ry = v.get("x", 0), v.get("y", 0)
        seen = []
        for el in elements:
            f, t = el["from"], el["to"]
            k = sum(1 for s in seen if s == (tuple(f), tuple(t)))
            seen.append((tuple(f), tuple(t)))
            eps = 0.01 * k
            ff = [c - eps for c in f]; tt = [c + eps for c in t]
            er = el.get("rotation")
            for d, fd in (el.get("faces") or {}).items():
                tex = resolve_tex(fd.get("texture"), textures)
                if not tex:
                    continue
                quad = face_quad(ff, tt, d)
                uv = fd.get("uv") or default_uv(f, t, d)
                dfl = default_uv(f, t, d)
                # coordonnées uv par sommet : interpolation dans le rectangle par défaut
                uvs = []
                for q in quad:
                    du = {"up": q[0], "down": q[0], "north": 16 - q[0], "south": q[0],
                          "west": q[2], "east": 16 - q[2]}[d]
                    dv = {"up": q[2], "down": 16 - q[2]}.get(d, 16 - q[1])
                    su = (du - dfl[0]) / ((dfl[2] - dfl[0]) or 1)
                    sv = (dv - dfl[1]) / ((dfl[3] - dfl[1]) or 1)
                    r = fd.get("rotation", 0)
                    for _ in range(r // 90):
                        su, sv = sv, 1 - su
                    uvs.append((uv[0] + su * (uv[2] - uv[0]), uv[1] + sv * (uv[3] - uv[1])))
                pts = []
                for q in quad:
                    p = [c - 8 for c in q]
                    if er:
                        o = [c - 8 for c in er["origin"]]
                        a = math.radians(er["angle"])
                        p = [p[0] - o[0], p[1] - o[1], p[2] - o[2]]
                        c, s = math.cos(a), math.sin(a)
                        if er["axis"] == "y":
                            p = [p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c]
                        elif er["axis"] == "x":
                            p = [p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c]
                        else:
                            p = [p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2]]
                        p = [p[0] + o[0], p[1] + o[1], p[2] + o[2]]
                    p = rot_x(p, rx) if rx else p
                    p = rot_y(p, ry) if ry else p
                    pts.append(tuple((c + 8) / 16 for c in p))
                nd = DIRS[d]
                nd = rot_x(nd, rx) if rx else nd
                nd = rot_y(nd, ry) if ry else nd
                ndir = next(k2 for k2, v2 in DIRS.items() if v2 == tuple(nd))
                cull = None
                if fd.get("cullface"):
                    cd = DIRS[fd["cullface"]]
                    cd = rot_x(cd, rx) if rx else cd
                    cd = rot_y(cd, ry) if ry else cd
                    cull = next(k2 for k2, v2 in DIRS.items() if v2 == tuple(cd))
                tint = tint_for(bid) if "tintindex" in fd else (255, 255, 255)
                faces.append((pts, uvs, tex, ndir, cull, tint))
            if f == [0, 0, 0] and t == [16, 16, 16]:
                full = True
    if not faces and bid not in ("minecraft:water", "minecraft:air", "minecraft:structure_void"):
        print("sans modèle :", st)
    translucent = "stained_glass" in bid or bid == "minecraft:water"
    opaque = full and not translucent and not any(tex_trans(fc[2]) for fc in faces) \
        and "leaves" not in bid and "glass" not in bid
    _cache[st] = (faces, opaque, translucent)
    return _cache[st]


def tex_trans(name):
    tex_index(name)
    return TEX[name][2]


def build_mesh(blocks):
    groups = {False: ([], [], [], []), True: ([], [], [], [])}   # pos, uv(tex,u,v), col, idx
    opaque_at = {}
    for k, st in blocks.items():
        if parse_state(st)[0] == "minecraft:water":
            opaque_at[k] = False
        else:
            opaque_at[k] = baked(st)[1]
    for (x, y, z), st in blocks.items():
        bid = parse_state(st)[0]
        if bid == "minecraft:water":
            if blocks.get((x, y + 1, z), "").startswith("minecraft:water"):
                continue
            pts = [(0, .875, 0), (1, .875, 0), (1, .875, 1), (0, .875, 1)]
            faces = [(pts, [(0, 0), (16, 0), (16, 16), (0, 16)], "minecraft:block/water_still", "up", None,
                      (63, 118, 228))]
            translucent = True
        else:
            faces, _, translucent = baked(st)
        pos, uvl, col, idx = groups[translucent]
        for pts, uvs, tex, ndir, cull, tint in faces:
            if cull:
                dx, dy, dz = DIRS[cull]
                if opaque_at.get((x + dx, y + dy, z + dz)):
                    continue
            ti = tex_index(tex)
            sh = SHADE[ndir]
            base = len(pos)
            for p, u in zip(pts, uvs):
                pos.append((x + p[0], y + p[1], z + p[2]))
                uvl.append((ti, u[0], u[1]))
                col.append((tint[0] * sh / 255, tint[1] * sh / 255, tint[2] * sh / 255))
            idx += [base, base + 1, base + 2, base, base + 2, base + 3]
    return groups


def _write_glb(groups, path, atlas_path=None):
    n = len(TEX)
    cols = math.ceil(math.sqrt(n))
    rows = math.ceil(n / cols)
    cell = 18   # 16 + 1 px de bord répété
    atlas = Image.new("RGBA", (cols * cell, rows * cell))
    for name, (i, im, _) in TEX.items():
        cx, cy = (i % cols) * cell, (i // cols) * cell
        padded = Image.new("RGBA", (18, 18))
        padded.paste(im.resize((18, 18), Image.NEAREST))
        padded.paste(im, (1, 1))
        atlas.paste(padded, (cx, cy))
    AW, AH = atlas.size
    buf = io.BytesIO()
    atlas.save(buf, "PNG")
    png = buf.getvalue()
    if atlas_path:
        atlas.save(atlas_path)

    bin_ = bytearray()
    views, accessors, prims = [], [], []

    def add_view(data, target=None):
        while len(bin_) % 4:
            bin_.append(0)
        off = len(bin_)
        bin_.extend(data)
        v = {"buffer": 0, "byteOffset": off, "byteLength": len(data)}
        if target:
            v["target"] = target
        views.append(v)
        return len(views) - 1

    add_view(png)
    for translucent in (False, True):
        pos, uvl, col, idx = groups[translucent]
        if not pos:
            continue
        P = np.asarray(pos, np.float32)
        U = np.asarray(uvl, np.float32)
        ti = U[:, 0].astype(int)
        u = ((ti % cols) * cell + 1 + U[:, 1]) / AW
        v = ((ti // cols) * cell + 1 + U[:, 2]) / AH
        UV = np.stack([u, v], 1).astype(np.float32)
        C = (np.clip(np.asarray(col, np.float32), 0, 1) * 255).astype(np.uint8)
        C = np.concatenate([C, np.full((len(C), 1), 255, np.uint8)], 1)
        I = np.asarray(idx, np.uint32)
        a0 = len(accessors)
        accessors += [
            {"bufferView": add_view(P.tobytes(), 34962), "componentType": 5126, "count": len(P), "type": "VEC3",
             "min": P.min(0).tolist(), "max": P.max(0).tolist()},
            {"bufferView": add_view(UV.tobytes(), 34962), "componentType": 5126, "count": len(UV), "type": "VEC2"},
            {"bufferView": add_view(C.tobytes(), 34962), "componentType": 5121, "normalized": True,
             "count": len(C), "type": "VEC4"},
            {"bufferView": add_view(I.tobytes(), 34963), "componentType": 5125, "count": len(I), "type": "SCALAR"},
        ]
        prims.append({"attributes": {"POSITION": a0, "TEXCOORD_0": a0 + 1, "COLOR_0": a0 + 2},
                      "indices": a0 + 3, "material": 1 if translucent else 0})
    gltf = {
        "asset": {"version": "2.0", "generator": "skyzer rendu_lib.py"},
        "extensionsUsed": ["KHR_materials_unlit"],
        "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"mesh": 0, "name": "structure"}],
        "meshes": [{"primitives": prims}],
        "materials": [
            {"name": "opaque", "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0},
             "alphaMode": "MASK", "alphaCutoff": 0.5, "doubleSided": True, "extensions": {"KHR_materials_unlit": {}}},
            {"name": "translucide", "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0},
             "alphaMode": "BLEND", "doubleSided": True, "extensions": {"KHR_materials_unlit": {}}}],
        "textures": [{"source": 0, "sampler": 0}],
        "samplers": [{"magFilter": 9728, "minFilter": 9728}],
        "images": [{"bufferView": 0, "mimeType": "image/png"}],
        "bufferViews": views, "accessors": accessors, "buffers": [{"byteLength": len(bin_)}],
    }
    js = json.dumps(gltf).encode()
    while len(js) % 4:
        js += b" "
    while len(bin_) % 4:
        bin_.append(0)
    total = 12 + 8 + len(js) + 8 + len(bin_)
    with open(path, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total))
        f.write(struct.pack("<II", len(js), 0x4E4F534A) + js)
        f.write(struct.pack("<II", len(bin_), 0x004E4942) + bytes(bin_))
    return sum(len(groups[t][3]) // 6 for t in groups)


def write_glb(path, blocks, assets_dir, atlas_path=None):
    """Écrit le GLB texturé des blocs ; renvoie (nombre de faces, nombre de textures)."""
    global ASSETS
    ASSETS = assets_dir
    TEX.clear()
    _cache.clear()
    _json.clear()
    _models.clear()
    faces = _write_glb(build_mesh(blocks), path, atlas_path)
    return faces, len(TEX)
