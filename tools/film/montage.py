"""Monte un film de développement : choix des passages, légendes, titres, et bande-son refaite d'après les sons joués.

Un script de montage importe ce fichier, choisit ses passages, puis appelle ecrit() :
    f = Film('…/film-entrepot', '…/latest.log'); f.titre('L’Entrepôt', 'Premier trajet'); f.passage('Vue d’ensemble', 6); f.ecrit('sortie')
On assemble ensuite avec MfEncoder.exe <sortie>/images film.mp4 25 1280 784 12000000 <sortie>/son.wav

Le jeu est muet sur une capture : FilmSoundtrack.java note chaque son joué (instant, gain, côté, hauteur) dans sons.csv et on
le rejoue ici. Les .ogg sont lus par la sndfile.dll d'Audacity.
"""
import ctypes, glob, json, os, re, shutil, sys, wave
import numpy as np
from PIL import Image, ImageDraw, ImageFont

RACINE = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
SR, IPS = 48000, 25


class Info(ctypes.Structure): _fields_ = [('frames', ctypes.c_int64)] + [(n, ctypes.c_int) for n in ('samplerate', 'channels', 'format', 'sections', 'seekable')]


class Sons:
    """Lit les .ogg du mod dans le dépôt, ceux de Minecraft dans les ressources installées (jamais copiées ici)."""
    def __init__(self, dll='D:/Audacity', assets=None):
        os.add_dll_directory(dll); L = self.L = ctypes.CDLL(dll + '/sndfile.dll'); L.sf_open.restype = ctypes.c_void_p
        L.sf_open.argtypes = [ctypes.c_char_p, ctypes.c_int, ctypes.POINTER(Info)]; L.sf_close.argtypes = [ctypes.c_void_p]
        L.sf_readf_float.restype = ctypes.c_int64; L.sf_readf_float.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_int64]
        self.assets, self.vus, self.absents, self.index = assets, {}, set(), {}
        if assets: self.index = json.load(open(max(glob.glob(assets + '/indexes/*.json'), key=os.path.getmtime), encoding='utf8'))['objects']
    def chemin(self, nom):
        ns, c = nom.split(':'); p = f'{RACINE}/src/main/resources/assets/{ns}/sounds/{c}.ogg'
        if os.path.exists(p): return p
        h = self.index.get(f'{ns}/sounds/{c}.ogg', {}).get('hash'); return h and f'{self.assets}/objects/{h[:2]}/{h}'
    def __call__(self, nom):
        if nom not in self.vus:
            p = self.chemin(nom); self.vus[nom] = None
            if not p or not os.path.exists(p): self.absents.add(nom); return None
            i = Info(); h = self.L.sf_open(os.fsencode(p), 0x10, ctypes.byref(i)); x = np.zeros((i.frames, i.channels), np.float32)
            n = self.L.sf_readf_float(h, x.ctypes.data, i.frames); self.L.sf_close(h); x = x[:n].mean(1)
            self.vus[nom] = np.interp(np.arange(int(n * SR / i.samplerate)) * i.samplerate / SR, np.arange(n), x)
        return self.vus[nom]


def bande(csv, sons):
    """Toute la bande-son du film, en temps du film. Rend (gauche et droite, {image: ms}, instant de départ, bilan)."""
    images, joues, fin, depart = {}, {}, {}, 0
    for l in open(csv, encoding='utf8'):
        c = l.strip().split(';')
        if c[0] == 'd': depart = int(c[1])
        elif c[0] == 'i': images[int(c[2])] = int(c[1])
        elif c[0] == 'f': fin[int(c[2])] = int(c[1])
        elif c[0] == 's': joues.setdefault(int(c[2]), []).append((int(c[1]), c[3], float(c[4]), float(c[5]), float(c[6]), c[7] == 'true'))
    n = int((max(images.values()) + 3000) / 1000 * SR); S = np.zeros((2, n)); bilan = {}
    def pose(a, x, pan):
        m = min(len(x), n - a)
        if m > 0:
            pan = np.clip(pan, -1, 1) * .7; S[0, a:a + m] += x[:m] * np.sqrt((1 - pan[:m] if np.ndim(pan) else 1 - pan) / 2) * 1.41; S[1, a:a + m] += x[:m] * np.sqrt((1 + pan[:m] if np.ndim(pan) else 1 + pan) / 2) * 1.41
    for k, L in joues.items():
        x = sons(L[0][1])
        bilan.setdefault(L[0][1], [0, 0.]); bilan[L[0][1]][0] += 1; bilan[L[0][1]][1] = max(bilan[L[0][1]][1], max(q[2] for q in L))
        if x is None: continue
        t0, _, g, pan, h, tourne = L[0]
        if len(L) == 1 and not tourne:
            pose(int(t0 / 1000 * SR), np.interp(np.arange(int(len(x) / h)) * h, np.arange(len(x)), x) * g, pan); continue
        T = np.array([q[0] for q in L] + [fin.get(k, L[-1][0] + 50)]) / 1000; G = [q[2] for q in L] + [0]; a = int(T[0] * SR); t = np.arange(a, int(T[-1] * SR)) / SR
        phase = np.cumsum(np.interp(t, T, [q[4] for q in L] + [L[-1][4]]))
        if not tourne: phase = np.minimum(phase, len(x) - 1)
        pose(a, x[phase.astype(int) % len(x)] * np.interp(t, T, G), np.interp(t, T, [q[3] for q in L] + [L[-1][3]]))
    return S, images, depart, bilan


class Film:
    W, G, H = 1280, 720, 784
    def __init__(self, dossier, journal, sortie, assets=None):
        self.sortie, self.lst = sortie, []; shutil.rmtree(sortie, ignore_errors=True); os.makedirs(sortie + '/images')
        F = dossier + '/frames'; self.sons = Sons(assets=assets); self.S, im, d, self.bilan = bande(F + '/sons.csv', self.sons)
        self.images = [(ms, f'{F}/f{n:05d}.jpg') for n, ms in sorted(im.items()) if os.path.exists(f'{F}/f{n:05d}.jpg')]; self.etapes = []; self.sonL = []; jour = d // 86400000 * 86400000
        for l in open(journal, encoding='utf8', errors='replace'):
            m = re.search(r'(\d\d):(\d\d):(\d\d)\.(\d+)\].*\[film\] étape (\d+)/\d+ : (.*?)\s*$', l)
            if m:
                import time
                j = time.localtime(d / 1000); ms = time.mktime((j.tm_year, j.tm_mon, j.tm_mday, int(m[1]), int(m[2]), int(m[3]), 0, 0, -1)) * 1000 + int(m[4]) - d
                self.etapes.append((ms if ms > -3600000 else ms + 86400000, m[6]))
        self.rang = -1; self.n = 0; P = RACINE + '/src/main/resources/assets/skyzer_beyond/'
        self.fond = Image.open(glob.glob(P + 'textures/gui/menu/*.png')[0]).convert('RGB').resize((self.W, self.G), Image.LANCZOS)
        self.f_titre = ImageFont.truetype(P + 'font/cinzel.ttf', 54); self.f_gras = ImageFont.truetype(r'C:\Windows\Fonts\segoeuib.ttf', 28); self.f = ImageFont.truetype(r'C:\Windows\Fonts\segoeui.ttf', 26)
    def _ajoute(self, im, fois=1):
        for _ in range(fois):
            self.n += 1; im.save(f'{self.sortie}/images/f{self.n:05d}.jpg', quality=93)
    def _son(self, a, duree):
        """Morceau de la bande entre a et a + duree (ms), fondu aux deux bouts ; a = None : silence."""
        n = int(round(duree / 1000 * SR)); x = np.zeros((2, n))
        if a is not None:
            i = int(a / 1000 * SR); y = self.S[:, i:i + n]; x[:, :y.shape[1]] = y; k = min(int(.03 * SR), n // 2); u = np.ones(n); u[:k] = np.linspace(0, 1, k); u[-k:] = np.linspace(1, 0, k); x *= u
        self.sonL.append(x)
    def titre(self, titre, sous, s=2.):
        im = Image.new('RGB', (self.W, self.H), '#0B0F1A'); im.paste(self.fond, (0, 32)); d = ImageDraw.Draw(im); W, H = self.W, self.H
        d.text((W / 2, H / 2 - 26), titre, font=self.f_titre, fill='#FFC9A8', anchor='mm'); d.line((W / 2 - 150, H / 2 + 20, W / 2 + 150, H / 2 + 20), fill='#FF7A45', width=2)
        d.text((W / 2, H / 2 + 54), sous, font=self.f, fill='#E8EEFC', anchor='mm'); self._ajoute(im, int(s * IPS)); self._son(None, int(s * IPS) * 1000 / IPS)
    def passage(self, nom, garde=9e9, saute=0., texte=None, fin=False, encore=False, vitesse=1):
        """L'étape suivante qui porte ce nom. garde : secondes ; saute : au début ; fin : garder la fin plutôt que le début ;
        encore : reprendre la même étape que l'appel précédent ; vitesse : 8 = huit fois plus vite, garde compte alors des
        secondes du film monté, et le son reste à sa vitesse."""
        i = next(k for k in range(self.rang + (0 if encore else 1), len(self.etapes)) if self.etapes[k][1] == nom); self.rang = i
        a = self.etapes[i][0] + saute * 1000; b = self.etapes[i + 1][0] if i + 1 < len(self.etapes) else self.images[-1][0]
        if fin: a = max(a, b - garde * 1000 * vitesse)
        b = min(b, a + garde * 1000 * vitesse); n = int((b - a) / 1000 * IPS / vitesse); k = 0
        for j in range(n):
            t = a + j * 1000 / IPS * vitesse
            while k + 1 < len(self.images) and self.images[k + 1][0] <= t: k += 1
            im = Image.new('RGB', (self.W, self.H), '#0B0F1A'); im.paste(Image.open(self.images[k][1]).convert('RGB').crop((0, 0, self.W, self.G)), (0, 0)); d = ImageDraw.Draw(im)
            d.line((0, self.G, self.W, self.G), fill='#2C3850', width=1); d.polygon([(34, 745), (41, 752), (34, 759), (27, 752)], fill='#FF7A45'); d.text((56, 752), texte or nom, font=self.f_gras, fill='#E8EEFC', anchor='lm'); self._ajoute(im)
        self._son(a, n * 1000 / IPS); print(f'{nom:34} {n / IPS:5.1f} s')
    def ecrit(self, gain=2.2):
        x = np.concatenate(self.sonL, 1) * gain; x = np.where(np.abs(x) > .7, np.sign(x) * (.7 + .22 * np.tanh((np.abs(x) - .7) / .22)), x)
        with wave.open(self.sortie + '/son.wav', 'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x.T * 32767).astype('<i2').tobytes())
        print(f'{self.n} images, {self.n / IPS:.1f} s ; son {x.shape[1] / SR:.1f} s, crête {np.abs(x).max():.2f}, moyen {20 * np.log10(np.sqrt((x ** 2).mean()) + 1e-9):.1f} dB ; sons introuvables : {sorted(self.sons.absents)}')
