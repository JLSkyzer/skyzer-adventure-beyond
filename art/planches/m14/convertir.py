"""Convertit les modèles validés (modeles.py) en modèles GeckoLib, textures et animations du jeu.

Usage : py art/planches/m14/convertir.py [--verifier]

Les textures sont peintes par les mêmes fonctions que les planches (même graine), donc au pixel près. Repère des planches :
la créature regarde vers +z ; le fichier GeckoLib attend (x, y, -z) et des angles (rx, -ry, -rz) (GeckoLib inverse x et
les rotations x/y à la lecture, puis le rendu tourne l'entité de 180°). Chaque face reçoit sa région d'atlas sans miroir.
--verifier relit les fichiers produits, refait la cuisson de GeckoLib et compare le rendu à celui des planches.
"""
import json
import math
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True

import boites  # noqa: E402
import modeles  # noqa: E402

ASSETS = HERE.parents[2] / "src/main/resources/assets/skyzer_beyond"
ATLAS_W = 256
GLOW_MIN = 0.5

# face des planches -> face du fichier GeckoLib
GECKO = {"front": "north", "back": "south", "right": "west", "left": "east", "top": "up", "bottom": "down"}


def r(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


# ------------------------------------------------------------------ découpage en os
# nom -> (parent, pivot des planches, indices des boîtes, rotations extérieures absorbées, rotation de repos)

def bone(parent, pivot, cubes=(), strip=0, rest=None):
    return (parent, pivot, list(cubes), strip, rest)


def evens(a, b):
    return list(range(a, b + 1, 2))


PARTS = {
    "sap_grazer": {
        "head": bone("root", (0, 12, 8), [22, 23, 24, 25, 26, 27, 28, 29, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40]),
        "toison": bone("root", (0, 12, 0), range(9, 21)),
        "toison_tete": bone("head", (0, 12, 8), [30]),
        "tail": bone("root", (0, 12.5, -10), [21]),
        "leg_a": bone("root", (4.8, 7.5, 5.2), [5, 7]),
        "leg_b": bone("root", (-4.8, 7.5, 5.2), [6, 8]),
        "leg_c": bone("root", (4.8, 7.5, -6.8), [1, 3]),
        "leg_d": bone("root", (-4.8, 7.5, -6.8), [2, 4]),
    },
    "brass_beetle": {
        "head": bone("root", (0, 6, 8), range(11, 22)),
        "elytra_a": bone("root", (0.4, 11, 4.5), [1, 3, 5]),
        "elytra_b": bone("root", (-0.4, 11, 4.5), [2, 4, 6]),
        "leg_a": bone("root", (5.5, 4.3, 5.8), [22, 24, 26]),
        "leg_b": bone("root", (-5.5, 4.3, 5.8), [23, 25, 27]),
        "leg_c": bone("root", (5.5, 4.3, 0.3), [28, 30, 32]),
        "leg_d": bone("root", (-5.5, 4.3, 0.3), [29, 31, 33]),
        "leg_e": bone("root", (5.5, 4.3, -5.2), [34, 36, 38]),
        "leg_f": bone("root", (-5.5, 4.3, -5.2), [35, 37, 39]),
    },
    "star_moth": {
        "wing_a": bone("root", (2, 12, 0), [17, 19]),
        "wing_b": bone("root", (-2, 12, 0), [18, 20]),
    },
    "rupture_wraith": {
        "rags": bone("root", (0, 17, 0), range(0, 8)),
        "head": bone("root", (0, 27, 0), range(32, 40)),
        "shards": bone("root", (0, 25, 0), range(40, 45)),
        "arm_a": bone("root", (6, 26, 0), evens(18, 30)),
        "arm_b": bone("root", (-6, 26, 0), evens(19, 31)),
    },
    "crystal_prowler": {
        "leg_a": bone("root", (5, 12, 3), [3, 5, 7, 15, 17, 19]),
        "leg_b": bone("root", (-5, 12, 3), [4, 6, 8, 16, 18, 20]),
        "leg_c": bone("root", (5, 12, -11), [9, 11, 13]),
        "leg_d": bone("root", (-5, 12, -11), [10, 12, 14]),
        "head": bone("root", (0, 15, 7), [21, 22, 23, 26, 27, 28, 29, 30, 31, 32, 33]),
        "jaw": bone("head", (0, 11, 12), [24, 25]),
        "tail": bone("root", (0, 15.5, -11), [43, 44, 45]),
    },
    "cog_mite": {
        "wheel_tilt": bone("root", (0, 8, -1), rest=(26, 0, 0)),
        "wheel": bone("wheel_tilt", (0, 8, -1), range(7, 17), strip=1),
        "leg_a": bone("root", (3.2, 3.4, 2.2), [18, 20]),
        "leg_b": bone("root", (-3.2, 3.4, 2.2), [19, 21]),
        "leg_c": bone("root", (3.2, 3.4, -0.6), [22, 24]),
        "leg_d": bone("root", (-3.2, 3.4, -0.6), [23, 25]),
        "leg_e": bone("root", (3.2, 3.4, -3.4), [26, 28]),
        "leg_f": bone("root", (-3.2, 3.4, -3.4), [27, 29]),
    },
    "sky_glider": {
        "wing_a": bone("root", (8, 18, 0), range(16, 22)),
        "wing_b": bone("root", (-8, 18, 0), range(22, 28)),
        "head": bone("root", (0, 17, 9), range(3, 16)),
        "tail": bone("root", (0, 16, -14), range(34, 39)),
        "leg_a": bone("root", (4, 10, -5), [28, 30, 32]),
        "leg_b": bone("root", (-4, 10, -5), [29, 31, 33]),
        "harnais": bone("root", (0, 16, 0), [39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 50, 51]),
        "harnais_cou": bone("head", (0, 20, 18), [49]),
    },
    "gleaner": {
        "rotor": bone("root", (0, 14.7, 0), [11, 12]),
        "rotor_a": bone("root", (6.2, 9.7, 0), [18]),
        "rotor_b": bone("root", (-6.2, 9.7, 0), [19]),
        "claw_a": bone("root", (2.2, 3.5, 1.4), [20, 22]),
        "claw_b": bone("root", (-2.2, 3.5, 1.4), [21, 23]),
    },
    "rupture_bramble": {
        "leg_a": bone("root", (8, 12, 0), [0, 2, 4, 6]),
        "leg_b": bone("root", (-8, 12, 0), [1, 3, 5, 7]),
        "head": bone("root", (0, 30, 2), range(21, 36)),
        "arm_a": bone("root", (13, 32, 0), evens(46, 64)),
        "arm_b": bone("root", (-13, 32, 0), evens(47, 65)),
    },
    "rogue_automaton": {
        "leg_a": bone("root", (6, 21, 0), [0, 2, 4, 6]),
        "leg_b": bone("root", (-6, 21, 0), [1, 3, 5, 7]),
        "head": bone("root", (0, 45, 0), range(30, 36)),
        "arm_a": bone("root", (-14, 41, 0), range(36, 43)),
        "arm_b": bone("root", (13, 41, 0), range(43, 51)),
        "gear_a": bone("root", (3.4, 36, 3.2), [18, 19, 20]),
        "gear_b": bone("root", (6.6, 40.4, 3.2), [21, 22, 23]),
    },
    "rupture_herald": {
        "head": bone("root", (0, 40, 0), range(25, 31)),
        "halo": bone("root", (0, 47, -4.4), range(31, 45)),
        "arm_a": bone("root", (9, 37, 0), evens(13, 23)),
        "arm_b": bone("root", (-9, 37, 0), evens(14, 24)),
        "wing_a": bone("root", (7.5, 36, -6), [45, 47, 49, 51]),
        "wing_b": bone("root", (-7.5, 36, -6), [46, 48, 50, 52]),
    },
}

MODELS = {"sap_grazer": modeles.brouteur, "brass_beetle": modeles.scarabee, "star_moth": modeles.phalene,
          "rupture_wraith": modeles.spectre, "crystal_prowler": modeles.rodeur, "cog_mite": modeles.mite,
          "sky_glider": modeles.planeur, "gleaner": modeles.glaneur, "rupture_bramble": modeles.roncier,
          "rogue_automaton": modeles.automate, "rupture_herald": modeles.heraut}


# ------------------------------------------------------------------ atlas

class Atlas:
    """Rangement en étagères ; deux faces identiques partagent leur région."""

    def __init__(self):
        self.entries = {}   # clé -> [tex, glow, x, y]

    def add(self, tex, glow):
        t = tex.astype(np.uint8)
        g = (glow >= GLOW_MIN)
        key = (t.shape, t.tobytes(), g.tobytes())
        if key not in self.entries:
            self.entries[key] = [t, g, 0, 0]
        return key

    def pack(self):
        x = y = row = 0
        for e in sorted(self.entries.values(), key=lambda e: (-e[0].shape[0], -e[0].shape[1])):
            h, w = e[0].shape[:2]
            if x + w > ATLAS_W:
                x, y, row = 0, y + row, 0
            e[2], e[3] = x, y
            x += w
            row = max(row, h)
        need = y + row
        height = 16
        while height < need:
            height *= 2
        base = np.zeros((height, ATLAS_W, 4), np.uint8)
        mask = np.zeros((height, ATLAS_W, 4), np.uint8)
        for t, g, ex, ey in self.entries.values():
            h, w = t.shape[:2]
            base[ey:ey + h, ex:ex + w] = t
            lit = g & (t[..., 3] > 0)
            region = mask[ey:ey + h, ex:ex + w]
            region[lit] = t[lit]
        return base, mask, height


# ------------------------------------------------------------------ géométrie

def pos(p, s):
    return [r(p[0] * s), r(p[1] * s), r(-p[2] * s)]


def ang(a):
    return [r(a[0]), r(-a[1]), r(-a[2])]


def convert(name):
    model = MODELS[name]()
    assert model.name == name, (model.name, name)
    s = model.scale
    atlas = Atlas()
    parts = PARTS[name]
    owner = {}
    for part, (_, _, cubes, strip, _) in parts.items():
        for i in cubes:
            assert i not in owner, (name, "boîte dans deux os", i)
            assert 0 <= i < len(model.cubes), (name, "boîte inconnue", i)
            owner[i] = (part, strip)

    bones = {"root": {"name": "root", "pivot": [0, 0, 0]}}
    for part, (parent, pivot, _, _, rest) in parts.items():
        b = {"name": part, "parent": parent, "pivot": pos(pivot, s)}
        if rest:
            b["rotation"] = ang(rest)
        bones[part] = b
    static = {}
    cubes = []
    for i, (p0, p1, mat, tr, tag) in enumerate(model.cubes):
        if tag:
            assert i in owner and owner[i][0].startswith(tag), (name, "boîte marquée hors de son os", i, tag)
        part, strip = owner.get(i, ("root", 0))
        chain = tr[:len(tr) - strip]
        # les rotations extérieures deviennent des os fixes, de la plus extérieure à la plus intérieure
        parent = part
        for pivot, rot in reversed(chain[1:]):
            key = (parent, tuple(r(v) for v in pivot), tuple(r(v) for v in rot))
            if key not in static:
                static[key] = f"{parent}_r{len(static)}"
                bones[static[key]] = {"name": static[key], "parent": parent, "pivot": pos(pivot, s),
                                      "rotation": ang(rot)}
            parent = static[key]
        size = [p1[k] - p0[k] for k in range(3)]
        faces = {}
        for fname, (a, b, c, d, au, av, n) in boites.FACES.items():
            w, h = max(1, int(round(size[au] * mat.res))), max(1, int(round(size[av] * mat.res)))
            if size[au] <= .05 or size[av] <= .05:
                continue
            tex, glow = mat.paint(fname, w, h, zlib.crc32(f"{model.name}:{i}:{fname}".encode()))
            if not (tex[..., 3] >= 1).any():
                continue
            faces[GECKO[fname]] = atlas.add(tex, glow)
        cube = {"origin": [r(p0[0] * s), r(p0[1] * s), r(-p1[2] * s)], "size": [r(v * s) for v in size]}
        if chain:
            pivot, rot = chain[0]
            cube["pivot"] = pos(pivot, s)
            cube["rotation"] = ang(rot)
        cubes.append((parent, cube, faces))

    base, mask, height = atlas.pack()
    for parent, cube, faces in cubes:
        uv = {}
        for fname, key in faces.items():
            t, _, x, y = atlas.entries[key]
            uv[fname] = {"uv": [x, y], "uv_size": [t.shape[1], t.shape[0]]}
        cube["uv"] = uv
        bones[parent].setdefault("cubes", []).append(cube)
    extent = max(max(abs(p0[0]), abs(p1[0]), abs(p0[2]), abs(p1[2])) for p0, p1, *_ in model.cubes) * s / 16
    top = max(p1[1] for _, p1, *_ in model.cubes) * s / 16
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.{name}", "texture_width": ATLAS_W, "texture_height": height,
                        "visible_bounds_width": math.ceil(extent * 2) + 1, "visible_bounds_height": math.ceil(top) + 1,
                        "visible_bounds_offset": [0, r(top / 2), 0]},
        "bones": list(bones.values())}]}
    return geo, base, mask


# ------------------------------------------------------------------ animations (angles dans le repère des planches)

def wave(length, amp, axis, phase=0.0, steps=8, offset=0.0):
    """Sinusoïde sur un axe de rotation : images clés."""
    out = {}
    for k in range(steps + 1):
        t = length * k / steps
        v = [0.0, 0.0, 0.0]
        v[axis] = offset + amp * math.sin(2 * math.pi * (k / steps + phase))
        out[str(r(t))] = ang(v)
    return out


def keys(*pairs):
    return {str(r(t)): ang(v) for t, v in pairs}


def shift(*pairs):
    return {str(r(t)): [r(v[0]), r(v[1]), r(-v[2])] for t, v in pairs}


def spin(length, axis, turns=1):
    a, b = [0, 0, 0], [0, 0, 0]
    b[axis] = 360 * turns
    return keys((0, a), (length, b))


def anim(length, bones, loop=True):
    out = {"animation_length": r(length), "bones": bones}
    if loop:
        out["loop"] = True
    return out


def rot(**bones):
    return {k: {"rotation": v} for k, v in bones.items()}


def quadruped(length, amp, extra=None):
    b = rot(leg_a=wave(length, amp, 0), leg_b=wave(length, amp, 0, .5), leg_c=wave(length, amp, 0, .5),
            leg_d=wave(length, amp, 0))
    b.update(extra or {})
    return anim(length, b)


def biped(length, amp, extra=None):
    b = rot(leg_a=wave(length, amp, 0), leg_b=wave(length, amp, 0, .5))
    b.update(extra or {})
    return anim(length, b)


def tripods(length, amp):
    # trépieds alternés : le balayage se fait autour de l'axe vertical, le lever autour de z
    out = {}
    for part, phase, side in (("leg_a", 0, 1), ("leg_b", .5, -1), ("leg_c", .5, 1), ("leg_d", 0, -1),
                              ("leg_e", 0, 1), ("leg_f", .5, -1)):
        out[part] = {"rotation": wave(length, amp * side, 1, phase if side > 0 else phase + .5)}
    return out


def flap(length, amp, axis, offset=0.0):
    return rot(wing_a=wave(length, amp, axis, offset=offset), wing_b=wave(length, -amp, axis, offset=-offset))


def animations(name):
    a = {}
    if name == "sap_grazer":
        a["idle"] = anim(3.0, rot(head=wave(3.0, 3, 0), tail=wave(3.0, 12, 1)))
        a["walk"] = quadruped(1.0, 28, rot(head=wave(1.0, 3, 0, steps=8), tail=wave(1.0, 10, 1)))
        a["graze"] = anim(2.0, rot(head=keys((0, (0, 0, 0)), (.4, (28, 0, 0)), (.8, (20, 0, 0)), (1.2, (28, 0, 0)),
                                             (1.6, (22, 0, 0)), (2.0, (0, 0, 0)))), loop=False)
    elif name == "brass_beetle":
        a["idle"] = anim(2.5, rot(head=wave(2.5, 4, 1)))
        a["walk"] = anim(.6, tripods(.6, 16))
        a["shed"] = anim(1.4, rot(elytra_a=keys((0, (0, 0, 0)), (.4, (0, 0, 40)), (1.0, (0, 0, 34)), (1.4, (0, 0, 0))),
                                  elytra_b=keys((0, (0, 0, 0)), (.4, (0, 0, -40)), (1.0, (0, 0, -34)),
                                                (1.4, (0, 0, 0)))), loop=False)
    elif name == "star_moth":
        a["idle"] = anim(.5, flap(.5, 38, 1))
        a["fly"] = anim(.35, flap(.35, 46, 1))
    elif name == "rupture_wraith":
        base = rot(rags=wave(2.0, 7, 0), shards=spin(6.0, 1), arm_a=wave(2.0, 5, 0), arm_b=wave(2.0, 5, 0, .5),
                   head=wave(4.0, 6, 1))
        a["idle"] = anim(6.0, rot(rags=wave(6.0, 7, 0, steps=24), shards=spin(6.0, 1),
                                  arm_a=wave(6.0, 5, 0, steps=24), arm_b=wave(6.0, 5, 0, .5, steps=24)))
        a["idle"]["bones"]["root"] = {"position": shift((0, (0, 0, 0)), (1.5, (0, 1.5, 0)), (3.0, (0, 0, 0)),
                                                        (4.5, (0, -1, 0)), (6.0, (0, 0, 0)))}
        a["fly"] = anim(6.0, dict(base, rags={"rotation": keys((0, (22, 0, 0)), (3.0, (28, 0, 0)), (6.0, (22, 0, 0)))},
                                  arm_a={"rotation": keys((0, (14, 0, 0)), (6.0, (14, 0, 0)))},
                                  arm_b={"rotation": keys((0, (14, 0, 0)), (6.0, (14, 0, 0)))}, head={"rotation": keys(
                                      (0, (0, 0, 0)), (6.0, (0, 0, 0)))}))
        a["attack"] = anim(.5, rot(arm_a=keys((0, (0, 0, 0)), (.2, (-75, 0, 0)), (.5, (0, 0, 0))),
                                   arm_b=keys((0, (0, 0, 0)), (.2, (-75, 0, 0)), (.5, (0, 0, 0)))), loop=False)
    elif name == "crystal_prowler":
        a["idle"] = anim(3.0, rot(head=wave(3.0, 5, 1), tail=wave(3.0, 8, 1, .25), jaw=wave(3.0, 3, 0, offset=3)))
        a["walk"] = quadruped(.8, 30, rot(tail=wave(.8, 10, 1), head=wave(.8, 3, 0)))
        a["attack"] = anim(.5, rot(head=keys((0, (0, 0, 0)), (.15, (-18, 0, 0)), (.3, (14, 0, 0)), (.5, (0, 0, 0))),
                                   jaw=keys((0, (0, 0, 0)), (.15, (32, 0, 0)), (.3, (0, 0, 0)), (.5, (0, 0, 0)))),
                           loop=False)
    elif name == "cog_mite":
        a["idle"] = anim(4.0, rot(wheel=spin(4.0, 1)))
        a["walk"] = anim(.4, dict(tripods(.4, 24), wheel={"rotation": spin(.4, 1)}))
        a["attack"] = anim(.35, {"root": {"position": shift((0, (0, 0, 0)), (.12, (0, 1.5, 3)), (.35, (0, 0, 0)))}},
                           loop=False)
    elif name == "sky_glider":
        a["idle"] = anim(4.0, dict(flap(4.0, 4, 2), head={"rotation": wave(4.0, 4, 1)},
                                   tail={"rotation": wave(4.0, 4, 0)}))
        a["walk"] = biped(1.0, 24, dict(flap(1.0, 5, 2), head={"rotation": wave(1.0, 3, 0)}))
        a["glide"] = anim(3.0, dict(flap(3.0, 3, 2, offset=2),
                                    leg_a={"rotation": keys((0, (55, 0, 0)), (3.0, (55, 0, 0)))},
                                    leg_b={"rotation": keys((0, (55, 0, 0)), (3.0, (55, 0, 0)))},
                                    tail={"rotation": wave(3.0, 3, 0)}))
        a["flap"] = anim(.6, dict(rot(wing_a=keys((0, (0, 0, 0)), (.18, (0, 0, 28)), (.4, (0, 0, -30)),
                                                  (.6, (0, 0, 0))),
                                      wing_b=keys((0, (0, 0, 0)), (.18, (0, 0, -28)), (.4, (0, 0, 30)),
                                                  (.6, (0, 0, 0))))), loop=False)
        sit = rot(leg_a=keys((0, (-70, 0, 0))), leg_b=keys((0, (-70, 0, 0))), wing_a=keys((0, (0, 0, -10))),
                  wing_b=keys((0, (0, 0, 10))))
        sit["root"] = {"position": shift((0, (0, -4, 0)))}
        a["sit"] = anim(1.0, sit)
    elif name == "gleaner":
        rotors = rot(rotor=spin(1.0, 1, 3), rotor_a=spin(1.0, 1, 4), rotor_b=spin(1.0, 1, -4))
        idle = dict(rotors, root={"position": shift((0, (0, 0, 0)), (.5, (0, 1, 0)), (1.0, (0, 0, 0)))})
        a["idle"] = anim(1.0, idle)
        a["fly"] = anim(1.0, dict(rotors, claw_a={"rotation": keys((0, (25, 0, 0)))},
                                  claw_b={"rotation": keys((0, (25, 0, 0)))}))
        a["grab"] = anim(.5, rot(claw_a=keys((0, (0, 0, 0)), (.2, (0, 0, 30)), (.35, (-25, 0, -10)), (.5, (0, 0, 0))),
                                 claw_b=keys((0, (0, 0, 0)), (.2, (0, 0, -30)), (.35, (-25, 0, 10)),
                                             (.5, (0, 0, 0)))), loop=False)
        a["sit"] = anim(1.0, rot(rotor=spin(1.0, 1, 0), claw_a=keys((0, (0, 0, 20))), claw_b=keys((0, (0, 0, -20)))))
        a["sit"]["bones"]["root"] = {"position": shift((0, (0, -1, 0)))}
    elif name == "rupture_bramble":
        a["idle"] = anim(4.0, rot(head=wave(4.0, 5, 1), arm_a=wave(4.0, 3, 2), arm_b=wave(4.0, -3, 2)))
        a["walk"] = biped(1.6, 22, rot(arm_a=wave(1.6, 16, 0, .5), arm_b=wave(1.6, 16, 0)))
        a["attack"] = anim(.8, rot(arm_a=keys((0, (0, 0, 0)), (.3, (-110, 0, 0)), (.5, (-30, 0, 0)), (.8, (0, 0, 0))),
                                   arm_b=keys((0, (0, 0, 0)), (.3, (-110, 0, 0)), (.5, (-30, 0, 0)), (.8, (0, 0, 0)))),
                           loop=False)
        a["ability"] = anim(1.2, rot(arm_a=keys((0, (0, 0, 0)), (.4, (0, 0, 70)), (.9, (0, 0, 60)), (1.2, (0, 0, 0))),
                                     arm_b=keys((0, (0, 0, 0)), (.4, (0, 0, -70)), (.9, (0, 0, -60)),
                                                (1.2, (0, 0, 0))),
                                     head=keys((0, (0, 0, 0)), (.4, (-20, 0, 0)), (1.2, (0, 0, 0)))), loop=False)
    elif name == "rogue_automaton":
        gears = {"gear_a": {"rotation": spin(4.0, 2)}, "gear_b": {"rotation": spin(4.0, 2, -2)}}
        a["idle"] = anim(4.0, dict(rot(head=wave(4.0, 10, 1)), **gears))
        a["walk"] = anim(4.0 / 3, dict(rot(leg_a=wave(4.0 / 3, 24, 0), leg_b=wave(4.0 / 3, 24, 0, .5),
                                           arm_a=wave(4.0 / 3, 10, 0, .5), arm_b=wave(4.0 / 3, 14, 0)),
                                       gear_a={"rotation": spin(4.0 / 3, 2)}, gear_b={"rotation": spin(4.0 / 3, 2, -1)}))
        a["attack"] = anim(.8, rot(arm_a=keys((0, (0, 0, 0)), (.35, (-120, 0, 0)), (.5, (-20, 0, 0)),
                                              (.8, (0, 0, 0)))), loop=False)
        a["ability"] = anim(1.0, rot(arm_a=keys((0, (0, 0, 0)), (.3, (45, 0, 0)), (.7, (45, 0, 0)), (1.0, (0, 0, 0))),
                                     arm_b=keys((0, (0, 0, 0)), (.3, (45, 0, 0)), (.7, (45, 0, 0)), (1.0, (0, 0, 0))),
                                     head=keys((0, (0, 0, 0)), (.3, (18, 0, 0)), (1.0, (0, 0, 0)))), loop=False)
    elif name == "rupture_herald":
        base = rot(wing_a=wave(3.0, 7, 1, steps=12), wing_b=wave(3.0, -7, 1, steps=12), halo=spin(12.0, 2))
        base["halo"] = {"rotation": keys((0, (0, 0, 0)), (1.5, (0, 0, 9)), (3.0, (0, 0, 0)))}
        idle = dict(base, root={"position": shift((0, (0, 0, 0)), (1.5, (0, 2, 0)), (3.0, (0, 0, 0)))})
        a["idle"] = anim(3.0, idle)
        a["fly"] = anim(3.0, dict(base, arm_a={"rotation": keys((0, (18, 0, 0)))},
                                  arm_b={"rotation": keys((0, (18, 0, 0)))}))
        a["attack"] = anim(.6, rot(arm_a=keys((0, (0, 0, 0)), (.25, (-95, 0, 0)), (.6, (0, 0, 0))),
                                   arm_b=keys((0, (0, 0, 0)), (.25, (-95, 0, 0)), (.6, (0, 0, 0)))), loop=False)
        a["ability"] = anim(1.4, rot(wing_a=keys((0, (0, 0, 0)), (.5, (0, -35, 0)), (1.4, (0, 0, 0))),
                                     wing_b=keys((0, (0, 0, 0)), (.5, (0, 35, 0)), (1.4, (0, 0, 0))),
                                     arm_a=keys((0, (0, 0, 0)), (.5, (0, 0, 80)), (1.4, (0, 0, 0))),
                                     arm_b=keys((0, (0, 0, 0)), (.5, (0, 0, -80)), (1.4, (0, 0, 0)))), loop=False)
    known = set(PARTS[name]) | {"root"}
    for n, spec in a.items():
        assert set(spec["bones"]) <= known, (name, n, set(spec["bones"]) - known)
    return {"format_version": "1.8.0", "animations": a}


# ------------------------------------------------------------------ vérification : cuisson façon GeckoLib 4

def baked_faces(geo, tex, skip_bones=()):
    """Refait GeckoLib (x et rotations x/y inversés, sommets des quads), puis la rotation de 180° du rendu."""
    desc = geo["minecraft:geometry"][0]
    bones = {b["name"]: b for b in desc["bones"]}

    def transform(pts, pivot, rotation):
        p = np.array([-pivot[0], pivot[1], pivot[2]], float)
        m = boites.rot_matrix(-rotation[0], -rotation[1], rotation[2])
        return (pts - p) @ m.T + p, m

    faces = []
    for b in bones.values():
        chain = []
        cur = b
        hidden = False
        while cur:
            hidden |= cur["name"] in skip_bones
            if "rotation" in cur:
                chain.append((cur["pivot"], cur["rotation"]))
            cur = bones.get(cur.get("parent"))
        if hidden:
            continue
        for c in b.get("cubes", []):
            o, s = c["origin"], c["size"]
            x0, x1 = -(o[0] + s[0]), -o[0]
            y0, y1 = o[1], o[1] + s[1]
            z0, z1 = o[2], o[2] + s[2]
            quads = {  # sommets haut-gauche, haut-droit, bas-droit, bas-gauche de l'image
                "north": (((x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)), (0, 0, -1)),
                "south": (((x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)), (0, 0, 1)),
                "east": (((x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)), (1, 0, 0)),
                "west": (((x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)), (-1, 0, 0)),
                "up": (((x1, y1, z1), (x0, y1, z1), (x0, y1, z0), (x1, y1, z0)), (0, 1, 0)),
                "down": (((x1, y0, z0), (x0, y0, z0), (x0, y0, z1), (x1, y0, z1)), (0, -1, 0)),
            }
            for fname, uv in c["uv"].items():
                corners, normal = quads[fname]
                pts = np.array(corners, float)
                nrm = np.array(normal, float)
                for pivot, rotation in ([(c["pivot"], c["rotation"])] if "rotation" in c else []) + chain:
                    pts, m = transform(pts, pivot, rotation)
                    nrm = m @ nrm
                turn = np.array([-1, 1, -1])
                (u, v), (w, h) = uv["uv"], uv["uv_size"]
                img = tex[0][v:v + h, u:u + w].astype(np.float32)
                glow = (tex[1][v:v + h, u:u + w, 3] > 0).astype(np.float32)
                faces.append((pts * turn, nrm * turn, img, glow))
    return faces


def verify():
    worst = 0.0
    for name, factory in MODELS.items():
        geo = json.loads((ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))
        base = np.array(Image.open(ASSETS / f"textures/entity/{name}.png").convert("RGBA"))
        mask = np.array(Image.open(ASSETS / f"textures/entity/{name}_glowmask.png").convert("RGBA"))
        model = factory()
        model_faces = boites.build_faces(model)
        # les planches ont une émission partielle sur quelques reflets : le jeu n'a que deux états
        model_faces = [(p, n, t, (g >= GLOW_MIN).astype(np.float32)) for p, n, t, g in model_faces]
        game = baked_faces(geo, (base, mask))
        for yaw, pitch in ((0, 5), (-38, 20), (90, 0), (180, 15)):
            lo, hi = boites.projected_bounds(model_faces, yaw, pitch)
            center = ((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2)
            scale = 360 / max(hi[0] - lo[0], hi[1] - lo[1])
            a, _ = boites.render(model_faces, yaw, pitch, scale, 400, 400, center)
            b, _ = boites.render(game, yaw, pitch, scale, 400, 400, center)
            diff = np.abs(np.asarray(a, np.float32) - np.asarray(b, np.float32))
            share = float((diff.max(2) > 40).mean())
            worst = max(worst, share)
            if share > .004:
                print(f"{name} vue {yaw}/{pitch} : {share:.2%} de pixels différents")
    print(f"pire écart : {worst:.3%}")
    return worst


def main():
    for name in MODELS:
        geo, base, mask = convert(name)
        (ASSETS / "geo/entity").mkdir(parents=True, exist_ok=True)
        (ASSETS / f"geo/entity/{name}.geo.json").write_text(json.dumps(geo, separators=(",", ":")) + "\n",
                                                            encoding="utf-8", newline="\n")
        (ASSETS / f"animations/entity/{name}.animation.json").write_text(
            json.dumps(animations(name), separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
        Image.fromarray(base, "RGBA").save(ASSETS / f"textures/entity/{name}.png", optimize=True)
        Image.fromarray(mask, "RGBA").save(ASSETS / f"textures/entity/{name}_glowmask.png", optimize=True)
        print(name, base.shape[1], "x", base.shape[0])


if __name__ == "__main__":
    main()
    if "--verifier" in sys.argv:
        verify()
