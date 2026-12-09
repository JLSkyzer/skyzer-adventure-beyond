"""Écrit mini_v2.schem et mini_v3.schem (3x3x3, même contenu) pour les tests du lecteur.
Usage : python -I structures/outils_communs/schem_fixtures.py <dossier de sortie>"""
import gzip, struct, sys, os

def s(x): b = x.encode("utf-8"); return struct.pack(">H", len(b)) + b
def tag(t, name, payload): return bytes([t]) + s(name) + payload
def byte(n, v): return tag(1, n, struct.pack(">b", v))
def int_(n, v): return tag(3, n, struct.pack(">i", v))
def str_(n, v): return tag(8, n, s(v))
def ints(n, a): return tag(11, n, struct.pack(">i", len(a)) + b"".join(struct.pack(">i", x) for x in a))
def bytes_(n, b): return tag(7, n, struct.pack(">i", len(b)) + b)
def comp(n, *kids): return tag(10, n, b"".join(kids) + b"\x00")
def lst(n, t, items): return tag(9, n, bytes([t]) + struct.pack(">i", len(items)) + b"".join(items))
def cbody(*kids): return b"".join(kids) + b"\x00"
def dbl(v): return struct.pack(">d", v)

PAL = ["minecraft:air", "minecraft:stone", "minecraft:lodestone",
       "minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]",
       "minecraft:chest[facing=north,type=single,waterlogged=false]",
       "waystones:waystone[facing=north,half=lower,waterlogged=false]", "minecraft:structure_void"]

def cells():
    c = {}
    for y in range(3):
        for z in range(3):
            for x in range(3):
                c[(x, y, z)] = 1 if y == 0 else (6 if y == 2 else 0)
    c[(1, 0, 1)] = 2; c[(0, 1, 0)] = 3; c[(2, 1, 0)] = 4; c[(0, 1, 2)] = 5; c[(2, 1, 2)] = 6
    return bytes(c[(x, y, z)] for y in range(3) for z in range(3) for x in range(3))  # indices < 128 : un octet

def palette(): return comp("Palette", *[int_(k, i) for i, k in enumerate(PAL)])
def meta(): return comp("Metadata", lst("SkyzerMarqueurs", 10, [cbody(str_("Type", "test"), ints("Pos", [1, 1, 1]), comp("Data", str_("k", "v")))]))
def items(): return lst("Items", 10, [cbody(byte("Slot", 0), str_("id", "minecraft:diamond"), byte("Count", 1))])
def pos3(): return lst("Pos", 6, [dbl(1.5), dbl(1.0), dbl(1.5)])

def v2():
    be = lst("BlockEntities", 10, [cbody(str_("Id", "minecraft:chest"), ints("Pos", [2, 1, 0]), items())])
    en = lst("Entities", 10, [cbody(str_("Id", "minecraft:armor_stand"), pos3())])
    return tag(10, "Schematic", comp_body(int_("Version", 2), int_("DataVersion", 3465), int_("Width", 3), int_("Height", 3), int_("Length", 3),
               ints("Offset", [-1, 0, -1]), meta(), palette(), bytes_("BlockData", cells()), be, en))

def comp_body(*kids): return cbody(*kids)

def v3():
    be = lst("BlockEntities", 10, [cbody(str_("Id", "minecraft:chest"), ints("Pos", [2, 1, 0]), comp("Data", items()))])
    en = lst("Entities", 10, [cbody(str_("Id", "minecraft:armor_stand"), pos3(), comp("Data"))])
    blocks = comp("Blocks", palette(), bytes_("Data", cells()), be)
    inner = comp("Schematic", int_("Version", 3), int_("DataVersion", 3465), int_("Width", 3), int_("Height", 3), int_("Length", 3),
                 ints("Offset", [-1, 0, -1]), meta(), blocks, en)
    return tag(10, "", cbody(inner))

if __name__ == "__main__":
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    for name, data in (("mini_v2.schem", v2()), ("mini_v3.schem", v3())):
        open(os.path.join(out, name), "wb").write(gzip.compress(data, mtime=0))
