'use strict';
/* Chapitres 0 à 2 : le titre, les racks, les autres racks. */

/* ---- 0. Titre ---- */
vignette(0, '', '', 9.2, { tourneCiel: Math.PI / 2, brume: [26, 80], lum: { cible: [12, 5, 0], r: 22, dir: [-6, 20, 5], hemi: 1, p1: [4, 3.5, 0, 1.1, 0xffb060, 14], p2: [15, 4, 0, 1, 0x9a7bff, 18] } }, P => {
  const pa = x => borne((x + 6) / 3 | 0, 0, 10);
  P.mur(-10, 26, -2, 16, 's', { pa, graine: 3, eteint: .12 }); P.mur(-10, 26, 2, 16, 'n', { pa, graine: 8, eteint: .12 });
  P.rails(ligne(-10, -1, 26, -1)); P.rails(ligne(-10, 1, 26, 1));
  for (let x = -4; x < 27; x += 6) P.lot.boite(M.filet, .5, .012, .5, x, .006, 0, Math.PI / 4);
  const a = P.porteur({ x: -2, z: -1, t: -1.2, couleur: 0xfbbf24, charge: ['or'] }); a.va(6, -1); a.prend('n', 4, 'diamant'); a.va(15, -1);
  const b = P.porteur({ x: 24, z: 1, dir: 'o', t: -1.5, couleur: 0x38bdf8, charge: ['buche', 'pomme', 'fer'] }); b.va(7, 1); b.pose('s', 2, { i: 0 });
  const c = P.porteur({ x: 15, z: 1, dir: 'e', t: 0, couleur: 0xa855f7, muet: 1 }); c.o.libre = 1; c.g.visible = false;
  const d = P.porteur({ x: 21, z: -1, dir: 'o', t: -3, couleur: 0x34d399, muet: 1 }); d.prend('n', 11, 'or');
  P.son(.6, 'titre');
  return {
    onglet: false, cam: plan([[0, -7.5, 1.7, .35, 6, 3.4, 0, 40], [6, -1.6, 2.4, .2, 9, 3.2, 0, 40], [9.6, 1.4, 2.6, .1, 12, 2.9, 0, 40]]),
    sur: (g, t) => {
      const k = vaEtVient(t, .7, 6.3, .7), q = vaEtVient(t, 1.6, 6.3, .7); if (k > 0) {
        g.save(); g.globalAlpha = k; const h = g.createRadialGradient(960, 520, 80, 960, 520, 900); h.addColorStop(0, 'rgba(6,5,18,.82)'); h.addColorStop(.55, 'rgba(6,5,18,.55)'); h.addColorStop(1, 'rgba(6,5,18,0)'); g.fillStyle = h; g.fillRect(0, 0, 1920, 1080);
        texte(g, "L'Entrepôt", 960, 540, { f: ti(190), a: 'center', c: '#fff6e0' }); g.fillStyle = C_.or; const l = 420 * k; g.fillRect(960 - l, 596, 2 * l, 4); losange(g, 960, 598, 14); losange(g, 960 - l, 598, 8); losange(g, 960 + l, 598, 8); g.globalAlpha = q; texte(g, 'Ici, chaque objet se déplace vraiment.', 960, 690, { f: co(52), a: 'center' }); g.restore();
      }
      mention(g, vaEtVient(t, 1.6, 6.3, .7)); const z = vaEtVient(t, 6.4, 9.5, .4); if (z > 0) bandeau(g, 'Des rails, des robots', 'Rien ne se téléporte dans les allées.', z);
    },
  };
});

/* ---- 1. Le rack ---- */
vignette(1, 'Un bloc, quatre objets', 'La quantité se lit sur la façade.', 5.2, { lum: { cible: [1, 1, 0], r: 9 } }, P => {
  P.mur(-8, 10, -1, 6, 's', { pa: (x, y) => [0, 0, 1, 2][(x + 8 + y) % 4], sauf: (x, y) => x === 1 && y === 1, graine: 4 }); P.rails(ligne(-8, 0, 10, 0));
  const r = P.rack(1, 1, -1, 's', { pa: 1, L: 512, cases: [{ id: 'fer', n: 640 }, { id: 'diamant', n: 128 }, { id: 'buche', n: 896 }, { id: 'pomme', n: 256 }] });
  const p = P.porteur({ x: 1, z: 0, t: -.9, charge: ['diamant', 'fer'] }); let t = p.pose('n', 1, { i: 0 }); r.plus(t, 1, 64); t = p.pose('n', 1, { i: 1 }); r.plus(t, 0, 64); p.va(8, 0);
  P.contour(1, 1, -1, t => vaEtVient(t, .1, 5.1) * (.75 + .25 * Math.sin(t * 5)));
  return { cam: plan([[0, 3.1, 3.5, 2.7, .8, 1.25, -.35, 34], [5.2, 2.7, 3.3, 2.3, .85, 1.35, -.4, 34]]) };
});
vignette(1, 'À la main aussi', 'Dépose une pile, reprends-en une.', 4.6, { lum: { cible: [0, 1, 0], r: 8 } }, P => {
  P.mur(-7, 8, -1, 5, 's', { pa: 1, sauf: (x, y) => x === 0 && y === 1, graine: 9 }); P.rails(ligne(-7, 0, 8, 0));
  const r = P.rack(0, 1, -1, 's', { pa: 1, L: 512, cases: [{ id: 'fer', n: 704 }, { id: 'diamant', n: 192 }, { id: 'buche', n: 896 }, { id: 'pomme', n: 256 }] });
  const j = P.joueur({ x: 2.6, z: 1.3, dir: 'o', tient: 'fer', t: -.3 }); j.va(.5, .82).tourne(1.9); let t = j.jusque(1.2).clic(1.5); j.tient(t, null); r.plus(t, 0, 64); P.son(t, 'pose'); t = j.jusque(2.8).clic(1.6); j.tient(t, 'diamant'); r.plus(t, 1, -64); P.son(t, 'pose'); j.tourne('s', .4);
  j.regarde(() => [0, 1.6, -.5], .8, 4);
  return { cam: plan([[0, -2.5, 2.2, 2.5, .15, 1.35, -.3, 36], [5, -1.9, 2.0, 2.2, .2, 1.4, -.3, 36]]) };
});
vignette(1, '', '', 11.6, { lum: { cible: [0, 1, 0], r: 8, p1: [1.5, 2.5, 1.5, .5, 0xffffff, 7] } }, P => {
  P.mur(-7, 8, -1, 4, 's', { pa: 0, sauf: (x, y) => x === 0 && y === 1, graine: 12 }); P.rails(ligne(-7, 0, 8, 0));
  const r = P.rack(0, 1, -1, 's', { pa: 0, L: 512, cases: [{ id: 'fer', n: 512 }, { id: 'diamant', n: 448 }, { id: 'buche', n: 500 }, { id: 'redstone', n: 512 }] });
  const T = [0, 1.2, 1.9, 2.6, 3.3, 4.0, 4.7, 6.1, 7.4, 8.7, 10.0], j = P.joueur({ x: -1.15, z: .8, dir: 'n', t: 0, tient: 'cuivre' }); j.tourne(.95, .1); j.regarde(() => [0, 1.6, -.5], 0, 13);
  for (let i = 1; i < 11; i++) { j.tient(T[i] - .42, PALIER[i][2]); j.jusque(T[i] - .2).clic(1.45); r.a(T[i], e => e.pa = i); P.eclat(0, 1, -1, T[i], new THREE.Color(PALIER[i][4]), i > 6 ? .9 : .55); P.son(T[i], 'palier', { k: i }); }
  return {
    cam: plan([[0, 1.5, 2.1, 3.7, .35, 1.3, -.5, 34], [6, 1.3, 2.0, 3.4, .38, 1.32, -.5, 34], [12, 1.0, 1.85, 3.0, .45, 1.38, -.5, 34]]),
    textes: [[.1, 5.6, 'Il grandit sur place', 'Un kit suffit, le contenu reste dedans.'], [5.8, 11.5, 'Quatre paliers du pack', 'Chacun double le précédent.']],
    sur: (g, t) => {
      let i = 0; while (i < 10 && t >= T[i + 1]) i++; const k = sort(entre(t, T[i], T[i] + .3)), q = PALIER[i], a = i ? 1 : sort(entre(t, .2, .6)); dansFen(g, 1230, 250, 610, 400, '', a, (x, y) => {
        g.fillStyle = q[4]; g.fillRect(x, y, 610, 12); icone(g, i ? q[2] : 'fer', x + 40, y + 56, 104); texte(g, q[0], x + 172, y + 104, { f: ti(58), c: q[5] }); texte(g, q[1].split(',')[0], x + 172, y + 154, { f: co(34), c: C_.gris });
        const p = PALIER[Math.max(0, i - 1)][3], n = Math.round(mel(i ? p : 32, q[3], k)); texte(g, nombre(n), x + 40, y + 282, { f: co(110, 700), c: '#fff' }); const w = g.measureText(nombre(n)).width; texte(g, 'piles', x + 62 + w, y + 282, { f: co(46), c: C_.gris }); jauge(g, x + 40, y + 312, 530, 30, Math.log2(n / 16) / Math.log2(6144 / 16), q[4]);
        if (q[1].includes(',')) { texte(g, q[1].split(', ')[1], x + 570, y + 386, { f: co(34, 600), c: C_.ambre, a: 'right' }); }
      });
    },
  };
});
vignette(1, 'Cassé, il garde tout', 'Repose-le : ses quatre objets sont là.', 5, { lum: { cible: [0, 1, 0], r: 8 } }, P => {
  P.mur(-7, 8, -1, 4, 's', { pa: 2, sauf: (x, y) => (x === 0 || x === 2) && y === 1, graine: 21 }); P.rails(ligne(-7, 0, 8, 0));
  const cs = [{ id: 'emeraude', n: 640 }, { id: 'or', n: 1200 }, { id: 'epee', n: 6 }, { id: 'verre', n: 896 }], r = P.rack(0, 1, -1, 's', { pa: 4, L: 512, cases: cs });
  const j = P.joueur({ x: .15, z: .85, dir: 'n', t: .1, tient: 'pioche' }); let t = 0; for (const a of [.45, .85, 1.25]) { j.jusque(a - .2); t = j.clic(1.5); P.son(t, 'coup'); } const casse = t, pr = casse + .5; j.tient(casse + .3, null);
  const mini = new THREE.Mesh(BOITE, r.o.material); mini.scale.setScalar(.38); j.tient(pr, mini); P.son(casse, 'casse'); P.son(pr, 'pose'); const chute = P.ajoute(new THREE.Mesh(BOITE, r.o.material)); chute.scale.setScalar(.3); chute.castShadow = true;
  j.jusque(2.1).va(1.7, .85, 2.4).tourne('n'); const po = j.jusque(3.6).clic(1.5); j.tient(po, null); P.son(po, 'pose'); P.eclat(2, 1, -1, po, 0x5fe3e0);
  P.quand(t => { const u = entre(t, casse, casse + .3), sec = t > 0 && t < casse ? Math.max(0, ...[.45, .85].map(a => 1 - Math.abs(t - a) / .12)) : 0; r.o.visible = t < casse || t >= po; r.o.position.set(t >= po ? 2 : Math.sin(t * 90) * .02 * sec, 1.5, -1); chute.visible = t >= casse && t < pr; chute.position.set(.08, mel(1.5, 1.32, u), mel(-1, .28, sort(entre(t, casse, pr)))); chute.rotation.y = (t - casse) * 5; });
  return { cam: plan([[0, 3.6, 2.2, 3.1, 1.0, 1.25, -.4, 34], [5.4, 4.2, 2.1, 2.6, 1.3, 1.3, -.4, 34]]), sur: (g, t) => dansFen(g, 1330, 170, 510, 236, '', vaEtVient(t, pr + .15, po + .2), (x, y) => { texte(g, 'Rack de diamant', x + 34, y + 60, { f: co(38, 600), c: '#8ff5f0' }); cs.forEach((c, i) => caseO(g, c.id, court(c.n), x + 30 + i * 114, y + 92, 106, { pn: 34 })); }) };
});
vignette(1, 'Case réservée', 'Même vide, elle attend son objet.', 4, { lum: { cible: [0, 1, 0], r: 8 } }, P => {
  P.mur(-7, 8, -1, 5, 's', { pa: 3, sauf: (x, y) => x === 0 && y === 1, graine: 14 }); P.rails(ligne(-7, 0, 8, 0));
  const r = P.rack(0, 1, -1, 's', { pa: 3, L: 512, cases: [{ id: 'or', n: 1312 }, { id: 'pomme', n: 64, serre: 1 }, { id: 'planche', n: 2048 }, { id: 'charbon', n: 900 }] });
  const p = P.porteur({ x: 0, z: 0, t: -.75, couleur: 0x34d399 }); const t = p.prend('n', 1, 'pomme'); r.plus(t, 1, -64); p.va(-6, 0);
  P.etiquette('Vide, mais gardée', [.24, 1.98, -.5], 1.35, 4.35, { coul: C_.or });
  return { cam: plan([[0, 3.4, 2.2, 1.9, .1, 1.35, -.5, 32], [2.2, 2.6, 2.1, 1.9, .05, 1.4, -.5, 32], [4.4, 1.1, 1.85, 2.0, 0, 1.4, -.5, 32]]) };
});

/* ---- 2. Les autres racks ---- */
function facadeCasier(g, L, pa, cases, e) {                         // 27 petites cases
  const u = L / 32, R = (x, y, w, h, c) => { g.fillStyle = c; g.fillRect(x * u, y * u, w * u, h * u); }; R(0, 0, 32, 32, '#6b4fd0'); R(0, 0, 32, .7, '#a48cff'); R(1.4, 1.4, 29.2, 29.2, '#11131f'); R(12.6, .3, 2.2, .8, '#34e0ff'); R(17.2, .3, 2.2, .8, '#34d399');
  for (let i = 0; i < 27; i++) { const x = 1.9 + (i % 5.4 | 0) * 0, c = i % 6, l = i / 6 | 0; const X = 2 + c * 4.72, Y = 2 + l * 5.66; R(X, Y, 4.35, 5.2, '#262b40'); if (e.obj[i]) { if (e.neuf === i) R(X, Y, 4.35, 5.2, `rgba(251,191,36,${e.k})`); icone(g, e.obj[i], (X + .3) * u, (Y + .7) * u, 3.8 * u); } }
}
vignette(2, 'Le Casier', '27 cases pour armures, outils et livres.', 5, { lum: { cible: [0, 1, 0], r: 8 } }, P => {
  P.mur(-7, 8, -1, 5, 's', { pa: 2, sauf: (x, y) => x >= -1 && x <= 1 && y >= 0 && y <= 2, graine: 31 }); P.rails(ligne(-7, 0, 8, 0));
  const L = ['epee', 'casque', 'livre', 'pioche', 'epeefer', 'casqued', 'livreb', 'pioched'], r = hasard(5), mk = (v) => Array.from({ length: 27 }, (_, i) => i < v ? L[r() * 8 | 0] : null); let H; const no = [22, 27, 25, 14, 17, 27, 26, 20, 24];
  for (let y = 0; y < 3; y++) for (let x = -1; x < 2; x++) { const q = P.rack(x, y, -1, 's', { L: 512, dessin: facadeCasier, etat: { obj: mk(no[y * 3 + x + 1]), k: 0 } }); if (x === 0 && y === 1) H = q; }
  const p = P.porteur({ x: 0, z: 0, t: -.8, couleur: 0xa855f7, charge: ['epee', 'livre'] }); let t = p.pose('n', 1, { i: 0 }); H.a(t, e => { e.obj = [...e.obj]; e.obj[17] = 'epee'; e.neuf = 17; }); const t2 = p.pose('n', 1, { i: 1 }); H.a(t2, e => { e.obj = [...e.obj]; e.obj[18] = 'livre'; e.neuf = 18; }); H.vivant = (e, k) => e.k = Math.round(8 * (1 - entre(k, k >= t2 ? t2 : t, (k >= t2 ? t2 : t) + .8))) / 8;
  p.va(-6, 0);
  return { cam: plan([[0, 3.6, 2.2, 2.2, .15, 1.4, -.5, 32], [5, 2.7, 1.95, 1.6, .1, 1.45, -.5, 32]]) };
});
function facadeCompact(g, L, pa, cases, e) {
  const u = L / 32, R = (x, y, w, h, c) => { g.fillStyle = c; g.fillRect(x * u, y * u, w * u, h * u); }; R(0, 0, 32, 32, '#c0461f'); R(0, 0, 32, .8, '#ffb48a'); R(2, 2, 28, 28, '#11131f'); R(12.6, .55, 2.2, 1, '#34e0ff'); R(17.2, .55, 2.2, 1, '#34d399');
  [['blocfer', Math.floor(e.n / 9)], ['fer', e.n], ['pepite', e.n * 9]].forEach(([id, n], i) => { const y = 3 + i * 9; R(3, y, 26, 8.2, '#262b40'); if (e.k) R(3, y, 26, 8.2, `rgba(251,146,60,${e.k * .5})`); icone(g, id, 4.2 * u, (y + .4) * u, 7.4 * u); chiffres(g, nombre(n), 20.5 * u, (y + 2.4) * u, u * .72, '#fff'); if (i) { R(7.6, y - .9, 1, 1, '#fb923c'); } });
}
vignette(2, 'Le rack compacteur', 'Un seul métal : blocs, lingots et pépites.', 5.2, { lum: { cible: [0, 1, 0], r: 8 } }, P => {
  P.mur(-7, 8, -1, 5, 's', { pa: 1, sauf: (x, y) => x === 0 && y === 1, graine: 41 }); P.rails(ligne(-7, 0, 8, 0));
  const r = P.rack(0, 1, -1, 's', { L: 512, dessin: facadeCompact, etat: { n: 900, k: 0 } }), p = P.porteur({ x: 0, z: 0, t: -.8, charge: ['blocfer'] }); const t = p.pose('n', 1), t2 = p.prend('n', 1, 'fer');
  r.vivant = (e, k) => { e.n = 900 + Math.round(9 * entre(k, t, t + .5)) - Math.round(64 * entre(k, t2, t2 + .5)); e.k = Math.round(8 * Math.max(k > t ? 1 - entre(k, t + .3, t + 1) : 0, k > t2 ? 1 - entre(k, t2 + .3, t2 + 1) : 0)) / 8; };
  P.etiquette('+ 1 bloc', [.05, 2.05, -.5], t, t + 1.4, { coul: C_.vert }); P.etiquette('- 64 lingots', [.05, 2.05, -.5], t2, 5.1, { coul: C_.ambre });
  return { cam: plan([[0, 3.3, 2.1, 2.0, .2, 1.4, -.5, 32], [5.2, 2.9, 1.9, 1.6, .15, 1.45, -.5, 32]]) };
});
function cuve(P, x, y, z, N) {                                      // cuve vitrée à quatre fluides, N : [couleur, niveau(t)]
  for (const a of [-.47, .47]) for (const b of [-.47, .47]) P.lot.boite(M.or, .07, 1, .07, x + a, y + .5, z + b); for (const h of [.03, .97]) P.lot.boite(M.coque, 1, .06, 1, x, y + h, z); P.boite(M.vitre, .94, .9, .94, x, y + .5, z); P.bloque(x, y, z, 'cuve', 's');
  N.forEach(([c, f], i) => { const m = P.boite(lam({ color: c, emissive: c, emissiveIntensity: .06 }), .43, 1, .43, x + (i % 2 ? .22 : -.22), y, z + (i > 1 ? -.22 : .22)); P.quand(t => { const k = Math.max(.02, f(t)); m.scale.y = .86 * k; m.position.y = y + .06 + .43 * k; }); });
}
vignette(2, 'La Cuve', 'Un rack à fluides, et son robot citerne.', 5, { lum: { cible: [0, 1, 0], r: 8 } }, P => {
  P.mur(-7, 8, -1, 4, 's', { pa: 4, sauf: (x, y) => x >= -1 && x <= 1 && y < 3, graine: 51 }); P.rails(ligne(-7, 0, 8, 0));
  const p = P.porteur({ x: -4, z: 0, t: -1.5, couleur: 0x38bdf8, citerne: 0x3d8bff, niveau: .06 }); p.va(0, 0); const t = p.branche('n', 1, 1.8); p.niv.vers(t + .1, t + 1.8, .95, k => k); P.son(t, 'fluide', { d: 1.8 }); p.va(6, 0);
  const c = [[0x3d8bff, 0xd9560f, 0xc9ccd6, 0x2fa04a], [0xd9560f, 0x3d8bff, 0x2fa04a, 0x8a52d8], [0xc9ccd6, 0x3d8bff, 0xd9560f, 0x8a52d8]]; for (let x = -1; x < 2; x++) for (let y = 0; y < 3; y++) { const f = c[(x + 1 + y) % 3]; cuve(P, x, y, -1, f.map((q, i) => [q, x === 0 && y === 1 && q === 0x3d8bff ? k => mel(.95, .42, entre(k, t + .1, t + 1.8)) : () => .35 + ((x * 3 + y * 5 + i * 7 + 20) % 6) / 10])); }
  return { cam: plan([[0, 3.7, 2.3, 2.9, .1, 1.15, -.4, 36], [5, 3.2, 1.9, 2.4, .1, 1.2, -.4, 34]]) };
});
