"""Fabrique les sons de l'Entrepôt et du Messager par synthèse, sans aucun échantillon extérieur.

Usage : py -I tools/son/entrepot.py [dossier de sndfile.dll] [--ecoute sortie.wav]

Les recettes communes viennent du film de présentation (docs/apercus/entrepot/film/son.py) : le jeu et le film ont les
mêmes bruits. Écrit les .ogg (mono, sinon Minecraft ne les place pas dans l'espace), complète sounds.json et les
sous-titres des deux langues. L'OGG est écrit par libsndfile, prise dans Audacity.
"""
import ctypes, importlib.util, json, os, sys, wave
import numpy as np

ICI = os.path.dirname(os.path.abspath(__file__))
RACINE = os.path.normpath(os.path.join(ICI, '..', '..'))
ASSETS = os.path.join(RACINE, 'src', 'main', 'resources', 'assets', 'skyzer_beyond')
_spec = importlib.util.spec_from_file_location('film_son', os.path.join(RACINE, 'docs', 'apercus', 'entrepot', 'film', 'son.py'))
f = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(f)
SR, B = f.SR, f.BRUITS


# ---------- Boucles : la fin rejoint le début sans clic ----------
def boucle_bruit(d, bas, haut, fondu=.25):
    n, k = int(d * SR), int(fondu * SR)
    x = f.filtre(f.bruit(d + fondu + .2), bas, haut)[int(.2 * SR):][:n + k]
    u = np.linspace(0, np.pi / 2, k); x[:k] = x[:k] * np.sin(u) + x[n:n + k] * np.cos(u)
    return x[:n]
def boucle_note(freq, d, g=1.):
    """Fréquence ramenée au multiple entier le plus proche : la période tombe juste."""
    return np.sin(2 * np.pi * round(freq * d) / d * np.arange(int(d * SR)) / SR) * g
def roulement():
    d = 2.
    return boucle_bruit(d, 70, 420) * 1.1 + boucle_bruit(d, 1200, 3200) * .07 + boucle_note(108, d, .2) + boucle_note(216, d, .05)
def moteur():
    d = 1.; s = boucle_note(170, d) + boucle_note(340, d, .5) + boucle_note(511, d, .28)
    return s * (1 + .2 * boucle_note(31, d)) + .25 * boucle_bruit(d, 900, 3500)
def helices():
    d = 2.; s = sum(boucle_note(195 * k * (1 + .004 * k), d, 1 / k) for k in (1, 2, 3, 4, 6))
    return s * (1 + .3 * boucle_note(47, d)) * (1 + .08 * boucle_note(3, d)) + .5 * boucle_bruit(d, 400, 2500)
def eau():
    d = 2.; s = boucle_bruit(d, 250, 1100) * .5; n = len(s)
    for _ in range(22):
        g = f.sinus(np.linspace(260, f.rng.uniform(520, 900), len(f.temps(.09))), .09) * f.env(.09, .01, .05) * .45
        i = int(f.rng.uniform(0, n)); s[(i + np.arange(len(g))) % n] += g
    return s


# ---------- Bruits propres au jeu ----------
def joint(k):
    c = f.filtre(f.bruit(.05), 500, 2400 + 300 * k) * f.chute(.05, 90)
    return f.somme(.2, (0, c), (.075 + .006 * k, c * .6), (0, f.sinus(150 + 12 * k, .06) * f.chute(.06, 60) * .5))
def cran(k): return f.somme(.08, (0, f.filtre(f.bruit(.03), 1500, 5200 + 500 * k) * f.chute(.03, 160)), (0, f.sinus(620 + 60 * k, .03) * f.chute(.03, 120) * .3))
def bras(sort):
    d = .32; s = B['bras']({'d': d}) + .06 * f.moteur(300, 460, d, .1)
    return s if sort else s[::-1] * f.env(d, .01, .08)
def salut(k):
    L = [(988, 1319), (880, 1175, 1480), (1175, 988, 1319)][k]
    return f.somme(.14 * len(L) + .1, *[(i * .11, f.sinus(np.linspace(a, a * 1.12, len(f.temps(.085))), .085) * f.env(.085, .01, .03)) for i, a in enumerate(L)])
def bloc(k): return f.somme(.3, (0, B['pose']({})), (.012, f.cloche(520 + 45 * k, .25, 22) * .12))
def bloc_casse(k): return f.somme(.32, *[(i * .03, f.filtre(f.bruit(.08), 300, 2600) * f.chute(.08, 40) * (.8 - i * .14)) for i in range(5)], (0, f.cloche(330 + 40 * k, .3, 18) * .2))
def pas(k): return f.somme(.14, (0, f.filtre(f.bruit(.09), 90, 900 + 150 * k) * f.chute(.09, 45)), (0, f.cloche(700 + 80 * k, .1, 45) * .06))
def main(prend):
    s = B['ventouse']({}) if prend else B['pose']({}); return f.somme(.28, (0, B['main']({}) * 1.6), (.05, s))
def cable(): return f.somme(.6, (0, B['clic']({}) * 1.4), (.03, B['courant']({'d': .5})))
def depart(): return f.somme(1.1, (0, B['charge_']({'d': .8}) * 1.4), (.72, f.cloche(587.3, .35, 9) * .22))

# id : (fichiers, volume, portée en blocs, sous-titre français, sous-titre anglais). Le son est calculé, puis mis à la même crête.
SONS = {
    'warehouse.porter.roll': ([roulement], .5, 14, 'Robot roule', 'Robot rolls'),
    'warehouse.porter.joint': ([lambda k=k: joint(k) for k in range(4)], .3, 14, 'Robot roule', 'Robot rolls'),
    'warehouse.porter.motor': ([moteur], .22, 12, 'Moteur du robot', 'Robot motor hums'),
    'warehouse.porter.notch': ([lambda k=k: cran(k) for k in range(3)], .3, 12, 'Mât du robot', 'Robot mast clicks'),
    'warehouse.porter.arm_out': ([lambda: bras(True)], .3, 12, 'Bras du robot', 'Robot arm extends'),
    'warehouse.porter.arm_in': ([lambda: bras(False)], .3, 12, 'Bras du robot', 'Robot arm retracts'),
    'warehouse.porter.grab': ([lambda: B['ventouse']({}), lambda: B['ventouse']({})], .55, 16, 'Robot prend un objet', 'Robot grabs an item'),
    'warehouse.porter.drop': ([lambda: B['pose']({}), lambda: B['pose']({})], .55, 16, 'Robot pose un objet', 'Robot stores an item'),
    'warehouse.porter.greet': ([lambda k=k: salut(k) for k in range(3)], .22, 16, 'Robot salue', 'Robot chirps'),
    'warehouse.porter.wait': ([lambda: B['non']({})], .3, 16, 'Robot bloqué', 'Robot is stuck'),
    'warehouse.block.place': ([lambda k=k: bloc(k) for k in range(2)], .7, 16, 'Bloc posé', 'Block placed'),
    'warehouse.block.break': ([lambda k=k: bloc_casse(k) for k in range(2)], .7, 16, 'Bloc cassé', 'Block broken'),
    'warehouse.block.step': ([lambda k=k: pas(k) for k in range(3)], .5, 16, 'Bruits de pas', 'Footsteps'),
    'warehouse.block.hit': ([lambda k=k: pas(k + 2) for k in range(2)], .6, 16, 'Bloc frappé', 'Block breaking'),
    'warehouse.rack.in': ([lambda: main(False)], .6, 16, 'Rack rempli', 'Rack filled'),
    'warehouse.rack.out': ([lambda: main(True)], .6, 16, 'Rack vidé', 'Rack emptied'),
    'warehouse.cable.link': ([cable], .45, 16, 'Câble branché', 'Cable plugged in'),
    'warehouse.garage.start': ([depart], .45, 16, 'Garage alimenté', 'Garage powers up'),
    'warehouse.garage.stop': ([lambda: B['coupure']({})], .55, 16, 'Garage à plat', 'Garage runs out of power'),
    'warehouse.denied': ([lambda: B['non']({})], .4, 16, 'Refus', 'Denied'),
    'warehouse.order': ([lambda: B['coche']({'k': .5})], .35, 16, 'Demande reçue', 'Request accepted'),
    'warehouse.alert.ready': ([lambda: B['alerte']({})], .6, 16, 'Commande prête', 'Order ready'),
    'warehouse.alert.blocked': ([lambda: B['signal']({'k': 0})], .5, 16, 'Entrepôt bloqué', 'Warehouse blocked'),
    'warehouse.locate': ([lambda: B['trouve']({})], .4, 24, 'Rack trouvé', 'Rack located'),
    'warehouse.lift': ([lambda: B['monte']({'d': 2.})], .5, 16, 'Monte-charge', 'Freight lift moves'),
    'warehouse.door': ([lambda: B['porte']({})], .5, 16, 'Porte automatique', 'Automatic door'),
    'warehouse.press': ([lambda: B['presse']({})], .5, 16, 'Presse', 'Press lowers'),
    'warehouse.craft': ([lambda: B['forge']({})], .6, 16, 'Objet fabriqué', 'Item crafted'),
    'warehouse.fluid': ([eau], .35, 14, 'Fluide pompé', 'Fluid pumping'),
    'warehouse.scan': ([lambda: B['lit']({'d': .7})], .35, 14, 'Carte lue', 'Card read'),
    'warehouse.signal.on': ([lambda: B['signal']({'k': 1})], .4, 16, 'Vigie allumée', 'Lookout lights up'),
    'warehouse.signal.off': ([lambda: B['signal']({'k': 0})], .4, 16, 'Vigie éteinte', 'Lookout goes dark'),
    'warehouse.teleport': ([lambda: B['teleport']({})], .6, 24, 'Objet téléporté', 'Item teleported'),
    'warehouse.coin': ([lambda: B['argent']({})], .4, 16, 'Vente', 'Sale'),
    'messenger.hover': ([helices], .4, 24, 'Messager en vol', 'Messenger hovers'),
}


# ---------- OGG ----------
class Info(ctypes.Structure): _fields_ = [('frames', ctypes.c_int64)] + [(n, ctypes.c_int) for n in ('samplerate', 'channels', 'format', 'sections', 'seekable')]
def charge(dossier):
    os.add_dll_directory(dossier); L = ctypes.CDLL(os.path.join(dossier, 'sndfile.dll'))
    L.sf_open.restype = ctypes.c_void_p; L.sf_open.argtypes = [ctypes.c_char_p, ctypes.c_int, ctypes.POINTER(Info)]
    L.sf_command.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_void_p, ctypes.c_int]; L.sf_close.argtypes = [ctypes.c_void_p]
    for n in ('sf_writef_float', 'sf_readf_float'):
        g = getattr(L, n); g.restype = ctypes.c_int64; g.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_int64]
    return L
def ecrit(L, chemin, x):
    i = Info(samplerate=SR, channels=1, format=0x200000 | 0x0060); h = L.sf_open(os.fsencode(chemin), 0x20, ctypes.byref(i))
    if not h: raise OSError('sndfile refuse ' + chemin)
    q = ctypes.c_double(.45); L.sf_command(h, 0x1300, ctypes.byref(q), 8)
    x = np.ascontiguousarray(x, dtype=np.float32)
    for a in range(0, len(x), 4096):                                    # par petits blocs : l'encodeur Vorbis déborde de la pile sinon
        m = x[a:a + 4096].copy(); assert L.sf_writef_float(h, m.ctypes.data, len(m)) == len(m)
    L.sf_close(h)
def relit(L, chemin):
    i = Info(); h = L.sf_open(os.fsencode(chemin), 0x10, ctypes.byref(i)); x = np.zeros(i.frames, np.float32)
    n = L.sf_readf_float(h, x.ctypes.data, i.frames); L.sf_close(h); return x[:n], i


def json_maj(nom, ajoute, crlf):
    p = os.path.join(ASSETS, nom); d = json.load(open(p, encoding='utf8')); ajoute(d)
    with open(p, 'w', encoding='utf8', newline='\r\n' if crlf else '\n') as o: o.write(json.dumps(d, ensure_ascii=False, indent=2) + '\n')


def fabrique(dossier, ecoute):
    L = charge(dossier); bande, total, boucles = [], 0, {roulement, moteur, helices, eau}; decl = {}
    for nom, (recettes, vol, portee, fr, en) in SONS.items():
        sons = []
        for k, r in enumerate(recettes):
            x = r(); x = x - x.mean()
            if r not in boucles: x = x * np.clip((len(x) - np.arange(len(x))) / (.008 * SR), 0, 1)
            x = x / np.abs(x).max() * .85                                 # même crête pour tous : le volume se règle dans sounds.json
            rel = nom.replace('.', '/') + (str(k + 1) if len(recettes) > 1 else ''); p = os.path.join(ASSETS, 'sounds', *rel.split('/')) + '.ogg'
            os.makedirs(os.path.dirname(p), exist_ok=True); ecrit(L, p, x); y, i = relit(L, p); total += os.path.getsize(p)
            assert len(y) == len(x) and i.channels == 1 and i.samplerate == SR, (nom, len(x), len(y))
            saut = abs(float(y[0] - y[-1])) / (np.abs(np.diff(y)).max() + 1e-9) if r in boucles else 0
            assert np.abs(y).max() <= 1.0 and saut < 1.5, (nom, np.abs(y).max(), saut)
            print(f'{rel:32} {len(x) / SR:5.2f} s  {os.path.getsize(p) / 1024:5.1f} Ko  crête {np.abs(y).max():.2f}  moyen {20 * np.log10(np.sqrt((y ** 2).mean())):6.1f} dB' + (f'  raccord {saut:.2f}' if r in boucles else ''))
            e = {'name': 'skyzer_beyond:' + rel, 'volume': vol}
            if portee != 16: e['attenuation_distance'] = portee
            sons.append(e); bande += [np.tile(y, 2) * vol if r in boucles else y * vol, np.zeros(int(.35 * SR))]
        decl[nom] = {'subtitle': 'skyzer_beyond.subtitle.' + nom, 'sounds': sons}
    json_maj('sounds.json', lambda d: d.update(decl), True)
    for langue, c in (('fr_fr', 3), ('en_us', 4)):
        json_maj(f'lang/{langue}.json', lambda d: d.update({'skyzer_beyond.subtitle.' + n: v[c] for n, v in SONS.items()}), False)
    print(f'{sum(len(v[0]) for v in SONS.values())} fichiers, {total / 1024:.0f} Ko')
    if ecoute:
        with wave.open(ecoute, 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.concatenate(bande) * 32767).astype('<i2').tobytes())


if __name__ == '__main__':
    a = sys.argv[1:]; e = a[a.index('--ecoute') + 1] if '--ecoute' in a else None
    fabrique(a[0] if a and not a[0].startswith('--') else 'D:/Audacity', e)
