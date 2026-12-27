"""L'Entrepôt, le film. Fabrique toute la bande-son par synthèse, sans aucun échantillon extérieur.

Usage : py -I son.py sons.json son.wav      (sons.json vient de : node rendre.mjs sons)

Deux pistes : une nappe douce à 72 battements par minute, et les bruits, posés à l'instant exact où le film les
montre. Chaque bruit s'arrête en fondu quand le plan change : on n'entend jamais un robot qu'on ne voit plus.
"""
import json, os, sys, wave
import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

SR = 48000
rng = np.random.default_rng(22)


def temps(d): return np.arange(max(1, int(d * SR))) / SR
def bruit(d): return rng.standard_normal(max(1, int(d * SR)))
def filtre(x, bas=None, haut=None, n=2):
    """bas : coupe sous cette fréquence ; haut : coupe au-dessus."""
    if bas: x = sosfilt(butter(n, bas, 'highpass', fs=SR, output='sos'), x)
    if haut: x = sosfilt(butter(n, haut, 'lowpass', fs=SR, output='sos'), x)
    return x
def env(d, a=.005, r=.05):
    """Montée en a secondes, descente en r secondes."""
    t = temps(d); return np.clip(t / a, 0, 1) * np.clip((d - t) / r, 0, 1)
def chute(d, k): return np.exp(-temps(d) * k) * np.clip(temps(d) / .002, 0, 1)
def sinus(f, d):
    """f : fréquence fixe, ou tableau de la même longueur que temps(d)."""
    return np.sin(2 * np.pi * np.cumsum(np.broadcast_to(f, temps(d).shape)) / SR)
def cloche(f, d=.9, k=5): return (sinus(f, d) + .35 * sinus(2.76 * f, d) * chute(d, 9) + .18 * sinus(5.4 * f, d) * chute(d, 16)) * chute(d, k)
def somme(d, *L):
    """Superpose des sons décalés : (instant, son)."""
    s = np.zeros(int(d * SR) + 1)
    for t, x in L:
        i = int(t * SR); x = x[:max(0, len(s) - i)]; s[i:i + len(x)] += x
    return s
def moteur(f0, f1, d, grain=.25):
    """Petit moteur électrique : une note qui glisse, un peu rugueuse."""
    u = temps(d) / d; f = f0 + (f1 - f0) * np.sin(u * np.pi / 2); s = sinus(f, d) + .5 * sinus(2 * f, d) + .28 * sinus(3.01 * f, d)
    return (s * (1 + .2 * sinus(31, d)) + grain * filtre(bruit(d), 900, 3500)) * env(d, min(.08, d / 3), min(.12, d / 3))


# ---------- Bruits. Chacun reçoit l'événement q et rend un son mono. ----------
def roule(q):
    d, ta, vm = q['d'], max(.05, q.get('ta', .4)), q.get('vm', 3); t = temps(d); v = np.clip(np.minimum(t, d - t) / ta, 0, 1); vit = v * min(vm, 9) / 3
    s = filtre(bruit(d), 70, 420) * 1.1 + filtre(bruit(d), 1200, 3200) * .05 + sinus(62 + 46 * v, d) * .22
    s *= np.sqrt(vit) * .5; x = np.cumsum(v * vm) / SR                 # un « clac » à chaque joint de rail
    for i in np.flatnonzero(np.diff(np.floor(x)) > 0)[::max(1, int(vm / 4))]:
        c = filtre(bruit(.05), 500, 2600) * chute(.05, 90) * .33; e = min(len(s), i + len(c)); s[i:e] += c[:e - i]
        e2 = i + int(.075 * SR)
        if e2 + len(c) < len(s): s[e2:e2 + len(c)] += c * .6
    return s * env(d, .04, .06)
def mat(q):
    d, D = q['d'], q.get('D', 2); s = moteur(150, 150 + 34 * min(D, 9), d) * .2
    return s + somme(d, *[(k * d / max(1, round(D)), filtre(bruit(.03), 1500, 6000) * chute(.03, 160) * .3) for k in range(1, max(1, round(D)))])[:len(s)]
def matbas(q): return mat(q)[::-1] * .8
def note(L, ec=.09, d=.6, k=6, g=.3): return somme(ec * len(L) + d, *[(i * ec, cloche(f, d, k) * g) for i, f in enumerate(L)])
def titre(q):
    d = 6; s = sum(cloche(f, d, .9) * g for f, g in [(146.8, .35), (220, .28), (349.2, .22), (440, .16), (659.3, .1)])
    return s * .7
def palier(q): f = 293.7 * 2 ** ([0, 2, 5, 7, 9, 12, 14, 17, 19, 21, 24, 26][int(q.get('k', 1)) % 12] / 12); return somme(1.5, (0, filtre(bruit(.12), 200, 1500) * chute(.12, 40) * .5), (0, cloche(f, 1.2, 4) * .36), (.07, cloche(f * 1.5, 1.2, 4) * .24))
def fluide(q):
    d = q.get('d', 2); s = filtre(bruit(d), 250, 1100) * .16 * (1 + .5 * sinus(5, d))
    return (s + somme(d, *[(rng.uniform(0, d - .12), sinus(np.linspace(260, rng.uniform(520, 900), len(temps(.09))), .09) * env(.09, .01, .05) * .2) for _ in range(int(d * 11))])[:len(s)]) * env(d, .1, .25)
def drone(q):
    d = q['d']; t = temps(d); pres = np.interp(t, [0, 1.6, 2.2, 3.0, d], [.03, .75, .8, .6, .02]); f = 175 + 25 * pres + 5 * sinus(3.1, d)
    s = sum(sinus(f * k * (1 + .004 * k), d) / k for k in (1, 2, 3, 4, 6)); return filtre(s * (1 + .3 * sinus(47, d)) + .5 * filtre(bruit(d), 400, 2500), 120, 3200) * pres * .2
def alerte(q): return note([587.3, 880, 1174.7], .13, 1.1, 4.2, .3)
def montee(d, f0, f1, g=.25): u = temps(d) / d; return (sinus(f0 * (f1 / f0) ** u, d) + .5 * sinus(1.5 * f0 * (f1 / f0) ** u, d) + .5 * filtre(bruit(d), 1500, 6000)) * u ** 1.6 * np.clip((d - temps(d)) / .03, 0, 1) * g
def teleport(q): return somme(2, (0, montee(.55, 220, 1300, .22)), (.55, sinus(np.linspace(130, 45, len(temps(.7))), .7) * chute(.7, 6) * .7), (.55, note([1174.7, 1568, 2093], .05, 1.1, 4, .16)))
def grain(d, n, f0, f1, g): return somme(d, *[(rng.uniform(0, d - .04), sinus(rng.uniform(f0, f1), .03) * env(.03, .003, .02) * g) for _ in range(n)])
def feu_(q): return filtre(bruit(1.1), 120, 900) * np.interp(temps(1.1), [0, .06, .35, 1.1], [0, 1, .3, 0]) * .55 + somme(1.1, *[(rng.uniform(.1, 1), filtre(bruit(.02), 900, 4000) * chute(.02, 200) * .12) for _ in range(9)])[:len(temps(1.1))]
BRUITS = {
    'titre': titre, 'roule': roule, 'mat': mat, 'matbas': matbas, 'palier': palier, 'fluide': fluide, 'drone': drone, 'alerte': alerte, 'teleport': teleport, 'feu_': feu_,
    'pivot': lambda q: moteur(120, 150, q['d'], .2) * .17,
    'bras': lambda q: moteur(320, 470, q['d'], .3) * .09 + filtre(bruit(q['d']), 2500, 7000) * env(q['d'], .02, .1) * .05,
    'ventouse': lambda q: somme(.2, (0, sinus(np.linspace(190, 90, len(temps(.09))), .09) * chute(.09, 30) * .75), (.0, filtre(bruit(.05), 700, 2600) * chute(.05, 80) * .35)),
    'pose': lambda q: somme(.25, (0, sinus(np.linspace(170, 95, len(temps(.12))), .12) * chute(.12, 32) * .8), (0, filtre(bruit(.05), 400, 1900) * chute(.05, 75) * .5)),
    'pas': lambda q: filtre(bruit(.09), 90, 900) * chute(.09, 45) * .32, 'main': lambda q: filtre(bruit(.16), 500, 2200) * np.sin(np.linspace(0, np.pi, len(temps(.16)))) ** 2 * .1,
    'saut': lambda q: sinus(np.linspace(180, 420, len(temps(.16))), .16) * env(.16, .02, .09) * .2,
    'coup': lambda q: somme(.2, (0, filtre(bruit(.09), 500, 3200) * chute(.09, 48) * .7), (0, sinus(240, .1) * chute(.1, 40) * .4)),
    'casse': lambda q: somme(.6, *[(i * .035, filtre(bruit(.09), 300, 2600) * chute(.09, 38) * (.7 - i * .06)) for i in range(9)]),
    'clic': lambda q: somme(.09, (0, sinus(1250, .04) * chute(.04, 95) * .32), (0, filtre(bruit(.012), 2500) * chute(.012, 300) * .3)),
    'coche': lambda q: note([783.99 * 2 ** (round(q.get('k', .5) * 5) / 12), 1174.7 * 2 ** (round(q.get('k', .5) * 5) / 12)], .07, .5, 8, .2),
    'courant': lambda q: (sinus(np.linspace(110, 330, len(temps(q['d']))), q['d']) + .4 * sinus(np.linspace(220, 990, len(temps(q['d']))), q['d'])) * env(q['d'], .15, .3) * .14 + filtre(bruit(q['d']), 3000, 8000) * env(q['d'], .1, .3) * .025,
    'allume': lambda q: cloche(440 * 2 ** (q.get('k', 0) % 12 / 12), .4, 10) * .15,
    'scan': lambda q: sinus(700 + 260 * sinus(.92, q.get('d', 1)), q.get('d', 1)) * (.6 + .4 * sinus(9, q.get('d', 1))) * env(q.get('d', 1), .1, .25) * .1,
    'non': lambda q: somme(.4, (0, sinus(247, .13) * env(.13, .01, .05) * .25), (.16, sinus(196, .18) * env(.18, .01, .1) * .25)),
    'porte': lambda q: moteur(95, 130, .5, .9) * .16 + somme(.5, (.43, filtre(bruit(.06), 120, 900) * chute(.06, 60) * .7))[:len(temps(.5))],
    'bip': lambda q: somme(.5, *[(i * .11, sinus(np.linspace(f, f * 1.12, len(temps(.085))), .085) * env(.085, .01, .03) * .17) for i, f in enumerate([880, 1175, 1480] if q.get('k') else [990, 1320])]),
    'trouve': lambda q: note([587.3, 880, 1174.7, 1760], .07, 1, 5, .22), 'feu': lambda q: cloche(660, .3, 14) * .2,
    'monte': lambda q: moteur(75, 105, q['d'], .5) * .28 + somme(q['d'], (.03, filtre(bruit(.08), 150, 1200) * chute(.08, 40) * .6), (max(.1, q['d'] - .12), filtre(bruit(.08), 150, 1200) * chute(.08, 40) * .7))[:len(temps(q['d']))],
    'presse': lambda q: moteur(210, 90, .45, .5) * .25,
    'forge': lambda q: somme(1.4, (0, sinus(np.linspace(140, 55, len(temps(.3))), .3) * chute(.3, 14)), (0, cloche(415, 1.2, 5) * .2), (.03, note([880, 1320, 1760], .05, .9, 5, .14))),
    'lit': lambda q: grain(q.get('d', .7), int(22 * q.get('d', .7)), 900, 2400, .12), 'clavier': lambda q: somme(q.get('d', .4), *[(i * .045, filtre(bruit(.02), 1800, 6000) * chute(.02, 200) * rng.uniform(.18, .34)) for i in range(int(q.get('d', .4) / .045))]),
    'argent': lambda q: note([1318.5, 1760, 2637], .06, .7, 7, .17), 'signal': lambda q: note([392, 587.3] if q.get('k') else [587.3, 880], .11, .7, 6, .26),
    'charge_': lambda q: montee(q['d'], 90, 300, .15), 'coupure': lambda q: sinus(np.geomspace(330, 38, len(temps(1.1))), 1.1) * env(1.1, .01, .4) * .4,
}
GAIN = {'roule': .62, 'mat': .7, 'matbas': .7, 'bras': .8, 'pas': .7, 'pose': .7, 'ventouse': .8}


# ---------- La nappe ---------- (accords en demi-tons au-dessus de ré, deux mesures chacun)
CAL = 60 / 72
SUITE = [[0, 7, 12, 15, 22], [-4, 3, 12, 15, 19], [3, 10, 15, 19, 26], [-2, 5, 14, 17, 22], [-7, 5, 8, 15, 20], [-4, 3, 8, 15, 19], [-2, 5, 10, 14, 22], [0, 7, 12, 14, 19]]
RE = 146.83


def musique(duree, chap):
    """chap : [(numéro, début)]. Le relief suit les chapitres : nappe seule, puis arpège, puis pouls discret."""
    n = int(duree * SR) + 1; G, D, fin = np.zeros(n), np.zeros(n), [t for _, t in chap[1:]] + [duree]
    force = {0: (0, 0), 1: (.7, 0), 2: (.8, .3), 3: (.8, .5), 4: (1, .6), 5: (.8, .5), 6: (1, .8), 7: (1, .9), 8: (.9, .7), 9: (1, .8), 10: (.9, .7), 11: (.55, 0), 12: (.3, 0), 13: (.8, .5), 14: (1, .5)}
    def niveau(t, k): return next((force[c][k] for (c, a), b in zip(chap, fin) if a <= t < b), 0)
    def ajoute(t, x, g, pan):
        i = int(t * SR); m = min(len(x), n - i)
        if m > 0: G[i:i + m] += x[:m] * g * np.sqrt((1 - pan) / 2); D[i:i + m] += x[:m] * g * np.sqrt((1 + pan) / 2)
    pas, L = 8 * CAL, 8 * CAL + 2.6; e = np.interp(temps(L), [0, 1.9, pas, L], [0, 1, .85, 0]) ** 1.4; clair = .5 + .5 * np.sin(temps(L) * .5)
    for m in range(int(duree / pas) + 1):
        A, t0 = SUITE[m % 8], m * pas
        for j, s in enumerate(A):
            f = RE * 2 ** (s / 12)
            for q, pan in ((-.0022, -.7), (.0021, .7)):               # deux voix légèrement désaccordées, une par côté
                x = sum(sinus(f * (1 + q) * h, L) * a for h, a in ((1, 1), (2, .33), (3, .13))) + sinus(f * (1 + q) * 4, L) * .06 * clair; ajoute(t0, x * e, .05 / (1 + .16 * j), pan)
        ajoute(t0, sinus(RE / 2 * 2 ** (A[0] / 12) if A[0] > -3 else RE * 2 ** (A[0] / 12), L) * e, .062, 0)
        for k in range(16):                                            # arpège de cristal, avec deux échos
            t = t0 + k * CAL / 2; a = niveau(t, 0)
            if a and (k * 5 + m) % 8 not in (3, 6):
                f = RE * 4 * 2 ** (A[[0, 2, 3, 4, 2, 3, 1, 4][k % 8]] / 12) / (2 if A[-1] > 24 else 1); x = cloche(f, 1.3, 4.5) * a * (.7 + .3 * (k % 4 == 0))
                for r, (g, p) in enumerate(((.05, -.35 if k % 2 else .35), (.024, .7 if k % 2 else -.7), (.011, -.8))): ajoute(t + r * CAL * .75, x, g, p)
        for k in range(8):                                             # pouls feutré
            t = t0 + k * CAL; b = niveau(t, 1)
            if b: ajoute(t, sinus(np.geomspace(105, 46, len(temps(.26))), .26) * chute(.26, 13), .15 * b * (1 if k % 4 == 0 else .55), 0); ajoute(t + CAL / 2, filtre(bruit(.06), 6000) * chute(.06, 70), .016 * b, .3 if k % 2 else -.3)
    return np.stack([G, D])


def salle(x, d, k, g):
    """Réverbération : un bruit qui s'éteint, différent à gauche et à droite."""
    r = np.stack([filtre(bruit(d), 250, 5200) * np.exp(-temps(d) * k) for _ in range(2)]); r /= np.sqrt((r ** 2).sum(1, keepdims=True)); return x + g * np.stack([fftconvolve(x[i], r[i])[:x.shape[1]] for i in range(2)])


def main(entree, sortie):
    try: import ctypes; ctypes.windll.kernel32.SetPriorityClass(ctypes.windll.kernel32.GetCurrentProcess(), 0x4000)      # priorité basse
    except Exception: pass
    J = json.load(open(entree, encoding='utf8')); duree = J['duree']; n = int(duree * SR) + 1; B = np.zeros((2, n)); inconnus = set()
    for i, q in enumerate(sorted(J['sons'], key=lambda q: q['t'])):
        if q['n'] not in BRUITS: inconnus.add(q['n']); continue
        x = BRUITS[q['n']](q) * q.get('v', 1) * q['g'] * GAIN.get(q['n'], 1); t, fin = q['t'], q['fin'] + (.5 if q['n'] in ('alerte', 'palier', 'coche', 'titre', 'argent', 'signal', 'forge', 'teleport', 'trouve') else .05)
        if t < 0: x, t = x[int(-t * SR):], 0
        debut = next(v['t'] for v in reversed(J['vignettes']) if v['t'] + v['d'] <= q['fin'] + .01)
        if t < debut: x, t = x[int((debut - t) * SR):], debut           # le geste a commencé avant le plan : on l'attrape en route
        a, m = int(t * SR), min(len(x), int((fin - t) * SR), n - int(t * SR))
        if m <= 0: continue
        x = x[:m] * np.clip((m - np.arange(m)) / (.06 * SR), 0, 1) * np.clip(np.arange(m) / (.004 * SR), 0, 1); pan = .22 * np.sin(i * 2.4); B[0, a:a + m] += x * np.sqrt((1 - pan) / 2) * 1.41; B[1, a:a + m] += x * np.sqrt((1 + pan) / 2) * 1.41
    if inconnus: print('Bruits sans recette :', inconnus)
    B = salle(B * .42, 1.3, 5, .22); M = salle(musique(duree, [(c['ch'], c['t']) for c in J['chapitres']]), 3.2, 2.1, .4)
    force = fftconvolve(np.abs(B).sum(0), np.ones(int(.25 * SR)) / (.25 * SR), 'same'); M *= 1 - .3 * np.clip(force / .12, 0, 1)      # la musique s'efface un peu sous les bruits
    S = M * 1.0 + B; t = np.arange(n) / SR; S *= np.clip(t / .5, 0, 1) * np.clip((duree - t) / 2.6, 0, 1) ** 1.3
    S *= float(os.environ.get('GAIN_FILM', 1.55)); S = np.where(np.abs(S) > .6, np.sign(S) * (.6 + .22 * np.tanh((np.abs(S) - .6) / .22)), S)      # plafond doux à 0,82
    for nom, x in (('nappe', M), ('bruits', B), ('tout', S)): print(f'{nom:7} niveau moyen {20 * np.log10(np.sqrt((x ** 2).mean()) + 1e-9):6.1f} dB, crête {np.abs(x).max():.3f}')
    with wave.open(sortie, 'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(S.T, -1, 1) * 32767).astype('<i2').tobytes())


if __name__ == '__main__': main(sys.argv[1], sys.argv[2])
