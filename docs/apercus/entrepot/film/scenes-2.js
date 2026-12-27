'use strict';
/* Chapitres 3 à 5 : rails et câbles, le Porteur, demander et voir. */

/* ---- 3. Rails et câbles ---- */
vignette(3, 'Pose tes rails', 'Il sert à gauche, à droite et au bout.', 7.6, { lum: { cible: [0, .5, 0], r: 9 } }, P => {
  P.rails(ligne(-9, 0, 3, 0), { apparait: i => i < 4 ? -9 : .25 + (i - 4) * .16 });
  const A = P.rack(1, 0, -1, 's', { pa: 1, cases: [{ id: 'fer', n: 320 }, { id: 'or', n: 64 }] }), A2 = P.rack(1, 1, -1, 's', { pa: 1, cases: [{ id: 'cuivre', n: 700 }, null, { id: 'charbon', n: 512 }] });
  const B = P.rack(1, 0, 1, 'n', { pa: 2, cases: [{ id: 'buche', n: 640 }] }), C = P.rack(4, 0, 0, 'o', { pa: 3, cases: [{ id: 'pomme', n: 64 }, { id: 'pain', n: 128 }] }), C2 = P.rack(4, 1, 0, 'o', { pa: 3, cases: [{ id: 'pomme', n: 512 }, null, null, { id: 'sucre', n: 256 }] });
  [A, A2, B, C, C2].forEach((r, i) => P.surgit(r.o, 1.75 + i * .16));
  const j = P.joueur({ x: -1.5, z: 1.7, dir: 'e', t: .15, tient: objet3D('carte', .01) }); j.tenus = [[-99, null]]; j.regarde(t => t < 2.4 ? [mel(-4, 3, entre(t, .2, 1.8)), 0, 0] : p.pos(t), 0, 8); for (let k = 0; k < 4; k++) j.jusque(.2 + k * .55).clic(1.1);
  const p = P.porteur({ x: -5, z: 0, t: .95, f: 2, bras: 1.6, charge: ['fer', 'buche', 'pomme'] }); p.va(1, 0); let t = p.pose('n', 1, { i: 0 }); A2.plus(t, 1, 64, 'fer'); P.etiquette('À gauche', [1, 2.05, -.8], t - .5, t + 1); t = p.pose('s', 0, { i: 1 }); B.plus(t, 0, 64); P.etiquette('À droite', [1, 1.05, 1], t - .5, t + 1); p.va(3, 0); t = p.pose('e', 1, { i: 2 }); C2.plus(t, 0, 64); P.etiquette('Au bout', [4, 2.05, 0], t - .5, 7.5);
  return { accel: [[1.7, 7.5, '× 2']], cam: plan([[0, -4.6, 3.3, 4.6, -1.0, .35, .2, 38], [2.6, -3.4, 3.7, 4.6, .8, .5, .2, 36], [7.6, -1.6, 3.2, 3.7, 1.9, .75, 0, 36]]) };
});
vignette(3, 'Un seul câble', 'Les blocs collés se passent les données.', 5, { lum: { cible: [1, 1, 0], r: 11 } }, P => {
  P.rails(ligne(-9, 0, 12, 0)); const c = P.cable([[-10, 1.6], [-4.6, 1.6], [-4.6, -1], [-3.5, -1]], { t0: .1, vit: 6, sous: [[-4.6, 0]] }), F = FAMILLE.tout, r = hasard(77);
  for (let x = -3; x <= 6; x++) for (let y = 0; y < 4; y++) { const q = P.rack(x, y, -1, 's', { pa: [0, 1, 2, 3][y], led: [0, 1], cases: [0, 1, 2, 3].map(() => ({ id: F[r() * F.length | 0], n: 5 + r() * 900 | 0 })), etat: { eteint: .62 } }), t = c.fin + (x + 3) * .24 + y * .16; q.a(t, e => { e.led = [1, 1]; e.eteint = 0; e.cases.forEach(k => k.t = t); }); if (y === 0) P.son(t, 'allume', { k: x + 3 }); }
  return { cam: plan([[0, -4.2, 2.2, 5.6, -2.6, .9, -.6, 38], [2.2, -2.2, 2.4, 6.6, -.4, 1.2, -.6, 38], [5.6, 1.2, 2.6, 7.4, 2, 1.5, -.6, 38]]) };
});
vignette(3, 'Il passe sous le rail', 'Rail et câble tiennent dans le même bloc.', 4.6, { lum: { cible: [1, .5, 0], r: 8 } }, P => {
  P.rails(ligne(-8, 0, 9, 0), { croise: [[1, 0]] }); P.mur(-8, -1, -1, 3, 's', { pa: 1, graine: 61 }); P.cable([[-.5, -1], [1, -1], [1, 2.4], [6, 2.4]], { t0: -3, vit: 4, sous: [[1, 0]] });
  P.bloc('hub', 4, -1, 's'); P.bloc('depot', 5, -1, 's'); const p = P.porteur({ x: -4.6, z: 0, t: .5, couleur: 0x38bdf8, charge: ['verre', 'livre'] }); p.va(7, 0);
  P.etiquette('Données', [1, .15, 1.6], .8, 4.4, { coul: C_.cyan });
  return { cam: plan([[0, 3.9, 1.7, 3.5, .9, .25, .1, 34], [4.6, 3.2, 1.35, 3.1, 1.0, .3, 0, 34]]) };
});
vignette(3, 'Façades', 'Le câble disparaît derrière le mur.', 4.4, { lum: { cible: [0, 1, 0], r: 8 }, libre: 1 }, P => {
  for (let x = -7; x <= 7; x++) for (let y = 0; y < 5; y++) { P.lot.pose(BOITE, matsBloc('brique'), 1, 1, y === 1 ? .4 : 1, x, y + .5, y === 1 ? -1.3 : -1); if (x % 4 === 0 && y !== 1) P.lot.pose(BOITE, matsBloc('buche'), 1.02, 1, 1.06, x, y + .5, -1); }
  P.cable([[-9, 1.5, -.86], [9, 1.5, -.86]], { t0: -9, vit: 4, e: .16 }); const T = [.7, 1.1, 1.5, 1.9, 2.3, 2.7, 3.0];
  T.forEach((t, i) => { const x = -2 + i, m = P.ajoute(new THREE.Mesh(BOITE, matsBloc(x % 4 === 0 ? 'buche' : 'brique'))); m.scale.set(1, 1, .22); m.position.set(x, 1.5, -.61 + (x % 4 === 0 ? .03 : 0)); m.castShadow = m.receiveShadow = true; P.quand(k => { const u = sort(entre(k, t, t + .22)); m.visible = u > 0; m.position.z = -.61 + (1 - u) * .5; }); P.son(t + .15, 'pose'); });
  for (const x of [-3, -4, -5, -6]) { P.lot.pose(BOITE, matsBloc(x % 4 === 0 ? 'buche' : 'brique'), 1, 1, .22, x, 1.5, -.61); }
  const j = P.joueur({ x: -2.3, z: .75, dir: 'n', t: .3, tient: 'brique' }); j.va(3.4, .75, 2.1); T.slice(0, 7).forEach(t => j.clics.push([t, 1.4])); j.yaw = new Canal(1.05); j.regarde(t => [-1.6 + t * 1.9, 1.5, -.8], 0, 5);
  return { cam: plan([[0, 2.2, 2.3, 4.4, .3, 1.35, -.6, 36], [4.4, 3.6, 2.1, 4.2, 1.0, 1.35, -.6, 36]]) };
});
vignette(3, 'Mode construction', "L'aperçu montre ce qui manque.", 5.2, { lum: { cible: [0, .8, 0], r: 9 } }, P => {
  P.rails(ligne(-8, 0, 3, 0)); P.mur(-8, -3, -1, 3, 's', { pa: 2, graine: 71 }); const on = t => doux(entre(t, .7, 1.2)) * (.8 + .2 * Math.sin(t * 4));
  for (let x = -2; x <= 0; x++) for (let y = 0; y < 3; y++) P.fantome(x, y, -1, 0x38bdf8, on, .2);
  P.racks_([[2, 0, -1], [2, 1, -1]], 's', { pa: 0, rail: false }); for (const y of [0, 1]) P.fantome(2, y, -1, 0xff3b3b, on, .42);
  P.racks_([[5, 0, 1], [5, 1, 1]], 's', { pa: 0, rail: false }); P.cable([[-8, 2.4], [5, 2.4], [5, 1.5]], { t0: -9 }); for (const y of [0, 1]) P.fantome(5, y, 1, 0xff8a1f, on, .42);
  P.etiquette('À portée du rail', [-1, 3.05, -1], 1.3, 5.5, { coul: C_.cyan }); P.etiquette('Pas de données', [2, 2.05, -1], 2.1, 5.5, { coul: '#ff5a5a' }); P.etiquette('Pas de rail', [5, 2.05, 1], 2.9, 5.5, { coul: '#ff9b2f' }); P.son(.7, 'scan'); P.son(2.1, 'non'); P.son(2.9, 'non');
  const mini = new THREE.Mesh(BOITE, matsRack(0, 'tout', 1)); mini.scale.setScalar(.3); const j = P.joueur({ x: .7, z: 3.1, dir: 'n', tient: mini }); j.regarde(t => [mel(-1.5, 5, entre(t, 1.5, 4)), 1.2, 0], 0, 6);
  return { cam: plan([[0, .6, 3.4, 9.2, .9, 1.1, 0, 36], [5.6, 1.6, 3.1, 8.6, 1.5, 1.15, 0, 36]]) };
});

/* ---- 4. Le Porteur ---- */
vignette(4, '', '', 6.6, { lum: { cible: [0, .5, 0], r: 9 } }, P => {
  P.rails([...ligne(-4, 0, 1, 0), ...ligne(1, 1, 1, 6)], { relie: [[-5, 0]] }); P.garage(-5, 0, 'e', .1, 2.2); P.mur(-4, 4, -1, 3, 's', { pa: 1, graine: 81, sauf: x => x > 1 }); P.murz(0, 6, 2, 3, 'o', { pa: 2, graine: 83 }); P.mur(-6, -6, 0, 3, 'e', { rail: false });
  P.racks_([[-5, 0, -1], [-5, 1, -1], [-5, 2, -1], [-5, 1, 0], [-5, 2, 0]], 's', { rail: false, pa: 1 });
  const p = P.porteur({ x: -5, z: 0, h: BAS, t: .55, nom: 'Gustave', nomA: 1.8 }); p.va(-3.2, 0, { v: 1.6 }); p.h.vers(p.T - .1, p.T + .4, REPOS); p.va(1, 0); p.va(1, 6);
  return { cam: plan([[0, -1.9, 1.7, 3.6, -4.3, .55, 0, 36], [2, -.7, 1.9, 4.2, -2.6, .6, 0, 36], [4, -.9, 2.1, 5.0, .2, .6, .2, 36], [6.6, -2.2, 2.3, 6.2, .7, .5, 2.4, 36]]), textes: [[.1, 2.9, 'Il sort du Garage', "Pas de Garage, pas de robot."], [3.1, 6.5, "Il s'arrête, pivote, repart", 'Trois blocs par seconde.']] };
});
vignette(4, 'Un mât de 16 blocs', 'Il se déploie doucement, étage par étage.', 8.4, { lum: { cible: [0, 6, 0], r: 14 }, brume: [40, 120] }, P => {
  P.mur(-9, 9, -1, 16, 's', { pa: (x, y) => y >> 1 > 6 ? 6 : y >> 1, graine: 91 }); P.rails(ligne(-9, 0, 9, 0)); for (const x of [-10, 10]) for (let y = 0; y < 17; y++) P.lot.boite(M.flanc, 1, 1, 1, x, y + .5, -1);
  const p = P.porteur({ x: 0, z: 0, t: -1.5, charge: ['or'] }); p.vise('n').mat(haut(15)); const t = p._sort('n'); p.main.push([t, 'emeraude']); p._rentre(); p.f = 3; p.mat(REPOS); const h = t => p.h.a(t);
  const A = t => ({ p: [2.7, h(t) + .75, 3.5], c: [.1, h(t) - .15, -.2], f: 34 }), B = plan([[3.6, 6.2, 6.2, 17.6, .9, 8.1, 0, 51], [9, 4.8, 7.2, 18.4, .9, 8.3, 0, 50]]);
  return {
    accel: [[t + .75, 8.95, '× 3']], cam: t => t < 3.6 ? A(t) : B(t),
    sur: (g, k) => { const a = vaEtVient(k, 3.7, 8.95); if (a <= 0) return; g.globalAlpha = a; const H = h(k) + .3; g.strokeStyle = C_.or; g.lineWidth = 5; const [x0, y0] = projette([1.15, 0, .4]), [x1, y1] = projette([1.15, Math.max(.2, H), .4]); g.beginPath(); g.moveTo(x0, y0); g.lineTo(x1, y1); for (let i = 0; i <= Math.floor(H); i++) { const [x, y] = projette([1.15, i, .4]); g.moveTo(x - 9, y); g.lineTo(x + 9, y); } g.stroke(); const n = borne(Math.round(H + .1), 1, 16), s = n + (n > 1 ? ' blocs' : ' bloc'); g.font = co(48, 700); const l = g.measureText(s).width; boiteT(g, x1 + 24, y1 - 34, l + 40, 70, { bord: C_.or }); texte(g, s, x1 + 44, y1 + 18, { f: co(48, 700), c: C_.or }); },
  };
});
vignette(4, 'Un nom, une couleur, un blason', "Celui de ton Équipage.", 4.6, { lum: { cible: [0, .5, 0], r: 7, dir: [5, 16, 18] } }, P => {
  P.rails(ligne(-7, 0, 7, 0)); P.mur(-7, 7, -1, 4, 's', { pa: 0, graine: 101 });
  [['Gustave', 0xfbbf24, 0x2b3049, '#a855f7'], ['Perle', 0xf9a8d4, 0x5b2447, '#38bdf8'], ['Boulon', 0x38bdf8, 0x173a5e, '#fb923c'], ['Mousse', 0x4ade80, 0x1d4a34, '#f87171']].forEach(([nom, couleur, coque, blason], i) => { const p = P.porteur({ x: -2.7 + i * 1.8, z: 0, couleur, coque, blason, nom, nomA: .1 + i * .18, dir: 'e' }); p.ay = new Canal(DIR.s + .25); p.jusque(.6 + i * .75).salut(); p.o.libre = 1; });
  return { cam: plan([[0, -1.7, 1.25, 4.6, -.9, .75, 0, 34], [5, 1.9, 1.25, 4.6, .9, .75, 0, 34]]) };
});
vignette(4, 'Il te suit du regard', 'Et te salue au passage.', 5, { lum: { cible: [0, 1, 0], r: 8, dir: [4, 18, 16] } }, P => {
  P.rails(ligne(-7, 0, 7, 0)); P.mur(-7, 7, -1, 4, 's', { pa: 3, graine: 111 }); const p = P.porteur({ x: .2, z: 0, t: 2.3 }), j = P.joueur({ x: -3.6, z: 1.55, dir: 'e' }); j.va(1.6, 1.55, 2.1); j.tourne(2.4); j.leve(3.2, 4.7, 2.6);
  p.regarde(t => j.pos(t), -1, 9).salut(); p.bip(3.9, 2); j.regarde(t => [p.pos(t)[0], 1, 0], .6, 9);
  return { cam: plan([[0, -1.2, 1.9, 5.2, -.7, .95, .3, 34], [5, .6, 1.7, 4.8, .7, 1.0, .3, 34]]) };
});
vignette(4, 'Une soute sans limite', 'Toute la commande en une tournée.', 6, { lum: { cible: [0, 1, 0], r: 9 } }, P => {
  P.rails(ligne(-8, 0, 9, 0)); P.mur(-8, 9, -1, 5, 's', { pa: 4, graine: 121 }); const p = P.porteur({ x: -3, z: 0, t: -.9, f: 3, couleur: 0xa855f7 }), C = [[-3, 1, 'fer', 1728], [-2, 2, 'verre', 2304], [0, 1, 'buche', 1152], [1, 2, 'diamant', 640]], T = [];
  C.forEach(([x, y, id, n], i) => { p.va(x, 0); const t = p.prend('n', y, id, { i: Math.min(i, 2), garde: i > 2 }); T.push([t, id, n]); P.eclat(x, y, -1, t, 0xa855f7); }); p.va(9, 0);
  return { accel: [[.1, 5.9]], cam: suivre(p, [2.6, 2.3, 4.8], [2.2, 2.1, 4.4], [.5, 1.15, -.3], [.4, 1.1, -.3], 36, 6, .8), sur: (g, t) => dansFen(g, 1250, 190, 590, 330, '', vaEtVient(t, .1, 5.9), (x, y) => { texte(g, 'Dans la soute', x + 36, y + 60, { f: co(38, 600), c: C_.gris }); let s = 0; T.forEach(([k, id, n], i) => { const u = sort(entre(t, k, k + .25)); s += n * u; if (u > 0) caseO(g, id, court(n), x + 34 + i * 132, y + 84, 122, { alpha: u }); }); texte(g, nombre(s) + ' objets', x + 36, y + 288, { f: co(60, 700), c: C_.or }); }) };
});
vignette(4, 'Améliorations', 'Plus de vitesse, un bras plus rapide.', 5, { lum: { cible: [0, .5, 0], r: 10 } }, P => {
  P.rails(ligne(-9, -1, 5, -1)); P.rails(ligne(-9, 1, 5, 1)); P.racks_([[6, 0, -1], [6, 1, -1], [6, 0, 1], [6, 1, 1]], 'o', { pa: 3 }); P.mur(-9, 5, -2, 4, 's', { pa: 1, graine: 131 });
  const a = P.porteur({ x: -6, z: -1, t: .2, couleur: 0x38bdf8, v: 7, bras: 2.6, charge: ['or', 'diamant'] }), b = P.porteur({ x: -6, z: 1, t: .2, charge: ['or', 'diamant'] }); a.va(5, -1); a.pose('e', 0); b.va(5, 1);
  P.etiquette('Amélioré', t => { const q = a.pos(t); return [q[0], 1.2 + Math.max(0, a.h.a(t) - .72), q[2]]; }, .2, 4.9, { coul: C_.cyan }); P.etiquette('De base', t => { const q = b.pos(t); return [q[0], 1.2 + Math.max(0, b.h.a(t) - .72), q[2]]; }, .2, 4.9, { coul: C_.or });
  return { cam: plan([[0, -3.2, 3.6, 8.2, -1.2, .4, 0, 42], [5, 1.4, 3.1, 7.2, 1.6, .6, 0, 40]]) };
});
vignette(4, 'Monte dessus', 'Visite ton Entrepôt, assis.', 5, { tourneCiel: Math.PI / 2, lum: { cible: [6, 2, 0], r: 14, dir: [-9, 20, 3.2] } }, P => {
  P.rails(ligne(-5, 0, 24, 0)); P.mur(-5, 24, -1, 9, 's', { pa: (x, y) => (x + 8) / 4 | 0, graine: 141 }); P.mur(3, 26, 3, 9, 'n', { pa: (x, y) => (x + 8) / 4 | 0, graine: 143, rail: false }); const p = P.porteur({ x: 0, z: 0, siege: 1, t: 1.7, couleur: 0x4ade80 }); p.va(13, 0, { v: 3.3 });
  const j = P.joueur({ x: -.25, z: 1.1, dir: 'n', t: 0 }); j.assis(p, .7, 99); P.son(.75, 'saut'); j.leve(1.0, 1.5, 1.6); j.regarde(t => [p.pos(t)[0] + 4, 2.6 + Math.sin(t) * 1.5, Math.sin(t * 1.4) * 4], 2.2, 6);
  const c = suivre(p, [3.4, 1.7, 2.1], [2.7, 1.65, 1.7], [-.1, .95, 0], [-.1, 1.05, 0], [38, 42], 6, .5); return { cam: c };
});

/* ---- 5. Demander et voir ---- */
/* Le coin du Hub : rail en cul-de-sac à l'ouest du Hub, le joueur devant, les racks derrière le rail. */
function coinHub(P, o = {}) { P.rails(ligne(-10, 0, -1, 0)); P.mur(-10, -1, -1, 5, 's', { pa: o.pa === undefined ? 2 : o.pa, graine: o.graine || 151, sauf: o.sauf }); P.mur(0, 4, -1, 5, 's', { pa: o.pa === undefined ? 2 : o.pa, graine: 152, rail: false }); P.bloc('hub', 0, 0, 's', { versRail: 'o' }); P.poteau(2.4, 0, 2.2); }
function grille(g, x, y, cas, k = 60, col = 9, n = 27) { for (let i = 0; i < n; i++) caseO(g, cas[i], undefined, x + (i % col) * k, y + (i / col | 0) * k, k - 5); }
vignette(5, 'Dépose au Hub', 'Un robot vient vider et range.', 5.6, { lum: { cible: [-1, 1, 0], r: 8 } }, P => {
  coinHub(P); const O = ['fer', 'pomme', 'livre', 'buche'], T = [.75, 1.2, 1.65, 2.1], j = P.joueur({ x: 1.05, z: .1, dir: 'o', t: .5, tient: O[0] }); T.forEach((t, i) => { j.jusque(t - .2).clic(1.0); j.tient(t, null); if (O[i + 1]) j.tient(t + .14, O[i + 1]); P.son(t, 'pose'); });
  const p = P.porteur({ x: -5, z: 0, t: .2 }); p.va(-1, 0); const A = p.prend('e', 0, 'fer'), B = p.prend('e', 0, 'pomme'); p.va(-6, 0, { recule: true }); j.regarde(t => t < 2.3 ? [0, .8, 0] : [p.pos(t)[0], 1, 0], .3, 9);
  return { cam: plan([[0, .9, 2.5, 5.8, .75, .95, 0, 36], [5.6, .5, 2.3, 5.4, .65, .95, 0, 36]]), sur: (g, t) => dansFen(g, 1230, 150, 612, 352, 'Déposer', vaEtVient(t, .3, 5.7), (x, y) => { const c = O.map((id, i) => t >= T[i] && !(i === 0 && t >= A) && !(i === 1 && t >= B) ? id : null); grille(g, x + 36, y + 124, c); }, { t: 46 }) };
});
vignette(5, 'Demande un objet', 'Un robot te le rapporte.', 6.2, { lum: { cible: [-2, 1, 0], r: 9 } }, P => {
  coinHub(P, { graine: 155, sauf: (x, y) => x === -4 && y === 2 }); const r = P.rack(-4, 2, -1, 's', { pa: 2, cases: [{ id: 'verre', n: 896 }, { id: 'sable', n: 300 }, { id: 'pierre', n: 900 }] });
  const j = P.joueur({ x: 1.05, z: .1, dir: 'o', t: .7 }); const c = 1.35; j.jusque(c - .2).clic(1.0); const p = P.porteur({ x: -6, z: 0, t: 1.1, f: 3, couleur: 0x38bdf8 }); p.va(-4, 0); const A = p.prend('n', 2, 'verre'); r.plus(A, 0, -64); p.va(-1, 0); const B = p.pose('e', 0); p.va(-5, 0, { recule: true }); const D = j.jusque(Math.max(B + .35, 0)).clic(1.0); j.tient(D, 'verre'); P.son(D, 'pose'); j.tourne(-1.1, .4); j.regarde(t => [p.pos(t)[0], 1.2 + p.h.a(t) * .5, 0], 1.6, D - .1);
  return {
    accel: [[1.3, B + .1, '× 3']], cam: plan([[0, .6, 2.7, 6.6, .5, 1.05, 0, 38], [2.6, -.2, 2.8, 7.4, -.3, 1.25, 0, 38], [6.2, .9, 2.2, 5.4, .8, .95, 0, 36]]),
    sur: (g, t) => dansFen(g, 1290, 150, 552, 392, 'Demander', vaEtVient(t, .15, 6.1), (x, y) => { caseO(g, 'verre', undefined, x + 40, y + 124, 116); texte(g, 'Verre', x + 180, y + 168, { f: co(42, 600) }); texte(g, '× 64', x + 180, y + 224, { f: co(48, 700), c: C_.or }); const s = Math.ceil(B - t); if (t < c + .1) bouton(g, 'Demander', x + 40, y + 280, 472, 78, C_.vert, t > c - .1 ? 1 : 0); else if (t < B) texte(g, `Il arrive dans ${Math.max(1, s * 3)} s`, x + 40, y + 332, { f: co(40, 600), c: '#7fdcff' }); else { coche(g, x + 44, y + 298, 40); texte(g, 'Livré au Hub', x + 104, y + 332, { f: co(40, 600), c: C_.vert }); } if (t < c + .7) curseur(g, mel(x + 480, x + 300, doux(entre(t, .3, c - .15))), mel(y + 440, y + 318, doux(entre(t, .3, c - .15))), entre(t, c - .1, c + .4)); }, { t: 46 }),
  };
});
vignette(5, 'Où est-ce ?', 'Un clic, et son rack se met à briller.', 5.2, { lum: { cible: [-1, 2, 0], r: 11 } }, P => {
  P.rails(ligne(-11, 0, 8, 0)); P.mur(-11, 8, -1, 6, 's', { pa: 1, graine: 161, sauf: (x, y) => (x === 3 && y === 1) || (x === -3 && y === 3) }); P.bloc('panneau', 3, -1, 's', { y: 1 }); const r = P.rack(-3, 3, -1, 's', { pa: 1, cases: [{ id: 'fleur', n: 40 }, { id: 'epee', n: 2 }, { id: 'diamant', n: 577 }, { id: 'pain', n: 128 }] });
  const c = 1.7, on = t => t < c ? 0 : .55 + .45 * Math.cos((t - c) * 5), j = P.joueur({ x: 3.1, z: 1.0, dir: 'n', t: .1 }); j.jusque(c - .2).clic(1.45); j.tourne(2.5, .4); j.regarde(() => [-3, 3.5, -1], c + .1, 9); P.son(c, 'clic'); P.son(c + .1, 'trouve'); P.contour(-3, 3, -1, on, 0xfff0a0); for (let k = 0; k < 5; k++) P.eclat(-3, 3, -1, c + k * .8, 0xfbbf24, .8); r.vivant = (e, t) => { e.cases[2].eclat = Math.round(on(t) * 8) / 8; };
  const L = ['fer', 'or', 'diamant', 'redstone', 'buche', 'verre', 'pomme', 'epee', 'livre', 'fleur', 'circuit', 'charbon'], q = ['1,2k', '640', '577', '3,1k', '9,8k', '896', '256', '6', '12', '40', '88', '1,5k'];
  return {
    cam: plan([[0, 6.4, 2.6, 5.4, 2.3, 1.6, -.5, 38], [1.8, 5.2, 2.8, 6.2, 1.2, 1.9, -.5, 38], [3.2, -.6, 3.3, 5.4, -2.2, 3.1, -.6, 36], [5.6, -1.6, 3.4, 3.6, -2.75, 3.3, -.8, 34]]),
    sur: (g, t) => dansFen(g, 1170, 170, 672, 540, 'Stock', vaEtVient(t, .15, 2.6), (x, y) => { L.forEach((id, i) => { const X = x + 40 + (i % 4) * 150, Y = y + 122 + (i / 4 | 0) * 130; caseO(g, id, q[i], X, Y, 122, { bord: i === 2 && t > c - .3 ? C_.or : undefined, ep: i === 2 && t > c - .3 ? 5 : 2 }); }); curseur(g, mel(x + 620, x + 410, doux(entre(t, .3, c - .2))), mel(y + 480, y + 190, doux(entre(t, .3, c - .2))), entre(t, c - .05, c + .5)); }, { t: 46 }),
  };
});
vignette(5, 'Le plan en direct', 'Tout ton Entrepôt, vu de dessus.', 4.6, { lum: { cible: [0, 0, 0], r: 13 } }, P => {
  P.rails(chemin([-6, -3], [6, -3], [6, 3], [-6, 3], [-6, -3])); P.rails(ligne(0, -2, 0, 2), { relie: [[0, -3], [0, 3]] }); P.mur(-6, 6, -4, 3, 's', { pa: 2, graine: 171 }); P.mur(-6, 6, 4, 1, 'n', { pa: 1, graine: 172 }); P.mur(-5, -1, -2, 2, 'n', { pa: 3, graine: 173 }); P.mur(1, 5, -2, 2, 'n', { pa: 3, graine: 174 }); P.mur(-5, -1, 2, 1, 's', { pa: 4, graine: 175 }); P.mur(1, 5, 2, 1, 's', { pa: 4, graine: 176 });
  const a = P.porteur({ x: -5, z: -3, t: -.5 }), b = P.porteur({ x: 5, z: 3, dir: 'o', t: -.3, couleur: 0x38bdf8, charge: ['or'] }), c = P.porteur({ x: 0, z: 2, dir: 'n', t: -.2, couleur: 0xf472b6 }); a.va(-1.9999, -3); a.x.L[0].b = -2; a.prend('n', 1, 'fer'); a.va(-1, -3); b.va(-6, 3); b.va(-6, -1); c.va(0, -1); c.branche('e', 0, .2); c.va(0, 1, { recule: true });
  return { cam: plan([[0, -4.2, 11.5, 9.0, 3.6, 0, .7, 38], [5.2, -3.0, 11.8, 9.0, 3.7, 0, .7, 38]]), sur: (g, t) => dansFen(g, 1020, 170, 820, 620, 'Plan', vaEtVient(t, .2, 5.1), (x, y) => { planVue(g, P, t, x + 40, y + 120, 740, 460, [-7.2, -4.9, 7.2, 4.9]); }, { t: 46 }) };
});
vignette(5, 'Historique et statistiques', 'Qui prend quoi, et ce qui va manquer.', 4.7, { lum: { cible: [-1, 1, 0], r: 9 } }, P => {
  coinHub(P, { graine: 181, pa: 3 }); const p = P.porteur({ x: -9, z: 0, t: -.4, charge: ['pomme'] }); p.va(-1, 0); p.pose('e', 0);
  const H = [['14 h 02', 'Toi', '- 64', 'verre'], ['13 h 58', 'Gustave', '+ 512', 'pierre'], ['13 h 51', 'Toi', '- 12', 'livre'], ['13 h 40', 'Perle', '+ 128', 'pomme']], S = [['fer', .86, 'Entre', C_.vert], ['charbon', .52, 'Sort', C_.cyan], ['verre', .12, 'Va manquer', C_.rouge]];
  return {
    cam: plan([[0, 3.6, 3.4, 7.4, -1.2, .2, 0, 38], [5.6, 2.9, 3.2, 6.8, -1.2, .2, 0, 38]]), sur: (g, t) => {
      dansFen(g, 100, 160, 860, 480, 'Historique', vaEtVient(t, .15, 4.95), (x, y) => H.forEach((h, i) => { const k = sort(entre(t, .4 + i * .22, .75 + i * .22)), Y = y + 164 + i * 80; g.save(); g.globalAlpha *= k; g.translate((1 - k) * 40, 0); texte(g, h[0], x + 40, Y, { f: co(36), c: C_.gris }); texte(g, h[1], x + 220, Y, { f: co(38, 600) }); texte(g, h[2], x + 640, Y, { f: co(40, 700), c: h[2][0] === '+' ? C_.vert : C_.ambre, a: 'right' }); icone(g, h[3], x + 690, Y - 46, 62); g.restore(); }), { t: 46 });
      dansFen(g, 1010, 160, 830, 480, 'Statistiques', vaEtVient(t, .5, 4.95), (x, y) => S.forEach((s, i) => { const k = sort(entre(t, .9 + i * .25, 1.9 + i * .25)), Y = y + 130 + i * 112; icone(g, s[0], x + 40, Y, 84); texte(g, s[2], x + 150, Y + 34, { f: co(36, 600), c: s[3] }); jauge(g, x + 150, Y + 50, 630, 34, s[1] * k, s[3]); }), { t: 46 });
    },
  };
});
vignette(5, "L'écran mural", "Jusqu'à 5 × 3 blocs, au choix.", 4.6, { lum: { cible: [0, 2, 0], r: 10, p2: [0, 2.6, .6, 1.1, 0x60c8ff, 7] } }, P => {
  P.rails(ligne(-9, 0, 9, 0)); P.mur(-9, -3, -1, 6, 's', { pa: 1, graine: 191 }); P.mur(3, 9, -1, 6, 's', { pa: 1, graine: 192 }); P.mur(-2, 2, -1, 1, 's', { pa: 2, graine: 193 }); P.mur(-2, 2, -1, 6, 's', { pa: 2, graine: 194, y0: 4 });
  for (let x = -2; x <= 2; x++) for (let y = 1; y < 4; y++) { P.lot.boite(M.coque, 1, 1, .8, x, y + .5, -1.1); P.bloque(x, y, -1, 'écran', 's'); } P.lot.boite(M.or, 5.0, .06, .1, 0, 1.03, -.68); P.lot.boite(M.or, 5.0, .06, .1, 0, 3.97, -.68); for (const s of [-2.47, 2.47]) P.lot.boite(M.or, .06, 3, .1, s, 2.5, -.68);
  const p = P.porteur({ x: -8, z: 0, t: .3, couleur: 0xa855f7, charge: ['or'] }); p.va(-3.4, 0); p.va(-8, 0, { recule: true }); const I = ['fer', 'or', 'buche', 'verre', 'pierre', 'diamant'], n = ['12 480', '3 072', '9 812', '896', '10 000', '577'];
  P.ecran(4.86, 2.86, 0, 2.5, -.69, 's', (g, t, L, H) => {
    g.fillStyle = '#0a1020'; g.fillRect(0, 0, L, H); const k = t < 2.5; texte(g, k ? 'Stock' : 'Fabrications', 24, 44, { f: ti(36), c: '#fff' }); g.fillStyle = '#c9850a'; g.fillRect(20, 58, L - 40, 3); g.fillStyle = k ? C_.or : C_.vert; g.fillRect(L - 60, 22, 34, 22);
    if (k) I.forEach((id, i) => { const X = 24 + (i % 3) * 152, Y = 74 + (i / 3 | 0) * 102; icone(g, id, X, Y, 58); texte(g, n[i], X + 2, Y + 86, { f: co(26, 700) }); });
    else [['verre', 'Verre', .3 + (t - 2.5) * .2], ['livre', 'Livres', .1 + (t - 2.5) * .12], ['circuit', 'Circuits', .72]].forEach(([id, s, q], i) => { const Y = 74 + i * 68; icone(g, id, 24, Y, 54); texte(g, s, 92, Y + 36, { f: co(27, 600) }); jauge(g, 230, Y + 16, 230, 24, q, [C_.cyan, C_.violet, C_.vert][i]); });
  }, 220); P.son(2.5, 'clic');
  const j = P.joueur({ x: 4.2, z: 2.0, dir: 'o', t: .2 }); j.va(2.7, 1.6, 2); j.tourne(1.9); j.regarde(() => [0, 2.6, -1], 0, 9);
  return { cam: plan([[0, -2.6, 2.1, 7.0, -.1, 2.05, -.6, 38], [5, -1.4, 2.1, 6.2, .1, 2.1, -.6, 38]]) };
});
