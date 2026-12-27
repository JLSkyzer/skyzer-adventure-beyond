'use strict';
/* L'Entrepôt, le film. Le plateau de tournage : sol, ciel, blocs, racks, rails, câbles.
   Repère : un bloc occupe la case (x, y, z), centrée en (x, y + 0,5, z). */

M.voxel = lam({ vertexColors: true });
M.flanc = lam({ map: tx(32, 32, g => { g.fillStyle = '#343850'; g.fillRect(0, 0, 32, 32); g.fillStyle = '#454a66'; g.fillRect(0, 0, 32, 1); g.fillRect(0, 0, 1, 32); g.fillStyle = '#23263a'; g.fillRect(0, 31, 32, 1); g.fillRect(31, 0, 1, 32); g.fillStyle = '#2b2f45'; g.fillRect(5, 5, 22, 22); g.fillStyle = '#c9850a'; for (const [x, y] of [[3, 3], [28, 3], [3, 28], [28, 28]]) g.fillRect(x, y, 1, 1); }) });
M.acier = pho(0xb9bfce, 60, 0x8890a8); M.trav = uni(0x5a4636); M.ambre = lum(0xfb923c); M.plaque = pho(0x3f4560, 30);
M.coque = pho(0x3b4269, 50, 0x6a7090); M.ventouse = pho(0xe07a22, 40, 0x885522); M.or = pho(0xa36c18, 60, 0x7a5c2a); M.pale = pho(0xe7e9f2, 60, 0x999999); M.chrome = pho(0xaab2c5, 90, 0xffffff);
M.sombre = uni(0x262a3b); M.dalle = uni(0x34314a); M.noir = uni(0x11131f); M.filet = uni(0xa8761c);
M.vitre = new THREE.MeshPhongMaterial({ color: 0xbfe6ff, transparent: true, opacity: .2, shininess: 90, specular: 0xffffff, depthWrite: false });

const _sol = {};
function matSol(genre = 'nuit') {
  if (_sol[genre]) return _sol[genre];
  const r = hasard(7), T = { nuit: ['#34324a', '#3a3852', '#2e2c42', '#26243a'], rouge: ['#a8502f', '#b75c38', '#964426', '#a24a2a'], pre: ['#5aa84a', '#66b554', '#4e9a40', '#55a146'] }[genre];
  const t = tx(32, 32, (g, n) => { g.fillStyle = T[0]; g.fillRect(0, 0, n, n); for (let i = 0; i < 80; i++) { g.fillStyle = r() < .5 ? T[1] : T[2]; g.fillRect(r() * n | 0, r() * n | 0, 1 + r() * 2 | 0, 1); } g.fillStyle = T[3]; g.fillRect(0, 0, n, 1); g.fillRect(0, 0, 1, n); });
  t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(160, 160); return _sol[genre] = lam({ map: t });
}
/* Ciels : la nuit violette de la maquette, avec la Cité Figée (planète annelée) ; la lune rouge ; le jour. */
const _ciel = {};
function matCiel(genre = 'nuit') {
  if (_ciel[genre]) return _ciel[genre];
  const C = { nuit: ['#0a0920', '#15112e', '#241a3f', '#33243f'], rouge: ['#12071c', '#3a1526', '#7a2f2c', '#c8683c'], pre: ['#2b3f8a', '#4a63b0', '#9a8fc8', '#f0b48a'] }[genre];
  const c = toile(4096, 2048, (g, L, H) => {
    g.imageSmoothingEnabled = true;
    const d = g.createLinearGradient(0, 0, 0, H * .56); C.forEach((k, i) => d.addColorStop([0, .4, .78, 1][i], k)); g.fillStyle = d; g.fillRect(0, 0, L, H);
    const r = hasard(31);
    if (genre !== 'pre') for (let i = 0; i < 1500; i++) { const y = Math.pow(r(), 1.3) * H * .47; g.globalAlpha = .25 + r() * .7 * (1 - y / (H * .5)); g.fillStyle = ['#ffffff', '#c9d6ff', '#ffe2bd', '#e2c9ff'][r() * 4 | 0]; const s = r() < .06 ? 4 : r() < .3 ? 3 : 2; g.fillRect(r() * L, y, s, s); }
    g.globalAlpha = 1;
    const planete = (x, y, R, a, b, an) => {
      const anneau = (haut) => { g.save(); g.translate(x, y); g.rotate(-.32); g.beginPath(); g.rect(-R * 3, haut ? -R * 3 : 0, R * 6, R * 3); g.clip(); for (const [k, w, col] of [[1.55, .2, an], [1.9, .1, an], [2.1, .04, '#ffffff']]) { g.globalAlpha = .55; g.strokeStyle = col; g.lineWidth = R * w; g.beginPath(); g.ellipse(0, 0, R * k, R * k * .24, 0, 0, TAU); g.stroke(); } g.restore(); g.globalAlpha = 1; };
      const h = g.createRadialGradient(x, y, R * .8, x, y, R * 2.6); h.addColorStop(0, an + '55'); h.addColorStop(1, an + '00'); g.fillStyle = h; g.fillRect(x - 3 * R, y - 3 * R, 6 * R, 6 * R);
      anneau(true); const e = g.createRadialGradient(x - R * .4, y - R * .4, R * .1, x, y, R * 1.05); e.addColorStop(0, a); e.addColorStop(1, b); g.fillStyle = e; g.beginPath(); g.arc(x, y, R, 0, TAU); g.fill(); anneau(false);
    };
    if (genre === 'nuit') for (const x of [.25, .75]) planete(L * x, H * .41, 52, '#c9a2ff', '#3a1d72', '#a855f7');
    if (genre === 'rouge') for (const x of [.25, .75]) planete(L * x + 190, H * .36, 150, '#d9b8ff', '#40207a', '#a855f7');
  });
  const t = texture(c, true); t.minFilter = THREE.LinearFilter; t.generateMipmaps = false;
  return _ciel[genre] = new THREE.MeshBasicMaterial({ map: t, side: THREE.BackSide, fog: false, depthWrite: false });
}
const CIEL = new THREE.SphereGeometry(380, 48, 24); CIEL.partage = true;
const BRUME = { nuit: 0x241a3b, rouge: 0xa85638, pre: 0xd8a89a };

/* Les lumières sont uniques et passent d'une scène à l'autre : une seule carte d'ombres en mémoire. */
const LUM = { hemi: new THREE.HemisphereLight(0xcfcaff, 0x4a3438, .92), soleil: new THREE.DirectionalLight(0xffe6c8, .95), contre: new THREE.DirectionalLight(0x8f7bff, .38), p1: new THREE.PointLight(0xffb060, 0, 9, 2), p2: new THREE.PointLight(0x60c8ff, 0, 9, 2) };
LUM.soleil.castShadow = true; LUM.soleil.shadow.mapSize.set(2048, 2048); LUM.soleil.shadow.bias = -.0006; LUM.soleil.shadow.normalBias = .02;

/* Regroupe toutes les boîtes fixes d'une scène par matière : très peu d'appels de dessin. */
class Lot {
  constructor(s) { this.s = s; this.m = new Map(); this.o = new THREE.Object3D(); }
  pose(geo, mat, sx, sy, sz, x, y, z, ry = 0, rz = 0, rx = 0) {
    const k = geo; if (!this.m.has(k)) this.m.set(k, new Map()); const q = this.m.get(k); if (!q.has(mat)) q.set(mat, []);
    const o = this.o; o.position.set(x, y, z); o.rotation.set(rx, ry, rz, 'YXZ'); o.scale.set(sx, sy, sz); o.updateMatrix(); q.get(mat).push(o.matrix.clone());
  }
  boite(mat, w, h, d, x, y, z, ry, rz, rx) { this.pose(BOITE, mat, w, h, d, x, y, z, ry, rz, rx); }
  fini() { for (const [geo, q] of this.m) for (const [mat, L] of q) { const i = new THREE.InstancedMesh(geo, mat, L.length); L.forEach((m, n) => i.setMatrixAt(n, m)); i.castShadow = !(mat.transparent || mat.isMeshBasicMaterial); i.receiveShadow = true; i.frustumCulled = false; this.s.add(i); } this.m.clear(); }
}

/* Façades des blocs de l'Entrepôt : fond sombre, filet doré, un dessin. */
const cadre = (g, c = '#c9850a') => { g.fillStyle = '#1d2033'; g.fillRect(0, 0, 32, 32); g.fillStyle = c; g.fillRect(0, 0, 32, 2); g.fillRect(0, 30, 32, 2); g.fillRect(0, 0, 2, 32); g.fillRect(30, 0, 2, 32); g.fillStyle = '#ffd98a'; for (const [x, y] of [[0, 0], [30, 0], [0, 30], [30, 30]]) g.fillRect(x, y, 2, 2); };
const px = (g, c, ...L) => { g.fillStyle = c; for (const r of L) g.fillRect(...r); };
const FACE = {
  hub: g => { cadre(g); px(g, '#34d399', [6, 9, 8, 5], [14, 7, 2, 9], [16, 9, 1, 5]); px(g, '#38bdf8', [18, 19, 8, 5], [16, 17, 2, 9], [15, 19, 1, 5]); px(g, '#fbbf24', [8, 21, 5, 2], [19, 10, 6, 2]); },
  station: g => { cadre(g); for (let i = 0; i < 9; i++) px(g, i % 2 ? '#fbbf24' : '#4b526e', [6 + (i % 3) * 7, 6 + (i / 3 | 0) * 7, 6, 6]); },
  coupleur: g => { cadre(g); px(g, '#fb923c', [12, 5, 8, 22], [5, 12, 22, 8]); px(g, '#1d2033', [12, 12, 8, 8]); px(g, '#ffd98a', [14, 14, 4, 4]); },
  depot: g => { cadre(g); px(g, '#a855f7', [6, 19, 20, 7], [13, 5, 6, 7], [10, 11, 12, 3], [12, 14, 8, 2], [14, 16, 4, 1]); px(g, '#1d2033', [9, 21, 14, 3]); },
  auto: g => { cadre(g); px(g, '#fb923c', [8, 6, 16, 11]); px(g, '#f7e7bd', [10, 8, 12, 7]); px(g, '#a98a55', [12, 10, 8, 1], [12, 12, 6, 1]); px(g, '#4b526e', [6, 20, 20, 6]); px(g, '#fbbf24', [8, 22, 4, 2], [14, 22, 4, 2], [20, 22, 4, 2]); },
  enreg: g => { cadre(g); px(g, '#38bdf8', [9, 9, 14, 14]); px(g, '#0f1830', [11, 11, 10, 10]); px(g, '#7fdcff', [14, 14, 4, 4]); for (const k of [11, 15, 19]) px(g, '#c9850a', [k, 6, 2, 3], [k, 23, 2, 3], [6, k, 3, 2], [23, k, 3, 2]); },
  distant: g => { cadre(g, '#a855f7'); px(g, '#38bdf8', [15, 12, 2, 14]); px(g, '#e9c8ff', [13, 8, 6, 5]); px(g, '#a855f7', [8, 6, 2, 9], [22, 6, 2, 9], [5, 4, 2, 13], [25, 4, 2, 13]); px(g, '#4b526e', [9, 25, 14, 2]); },
  vigie: g => { cadre(g); px(g, '#38bdf8', [8, 10, 16, 2], [8, 20, 16, 2], [5, 12, 3, 3], [24, 12, 3, 3], [4, 14, 2, 4], [26, 14, 2, 4], [5, 17, 3, 3], [24, 17, 3, 3]); px(g, '#eaf7ff', [12, 12, 8, 8]); px(g, '#0f1830', [14, 14, 4, 4]); },
  import: g => { cadre(g); px(g, '#34d399', [13, 5, 6, 11], [9, 14, 14, 3], [11, 17, 10, 2], [13, 19, 6, 2], [15, 21, 2, 1]); px(g, '#4b526e', [7, 24, 18, 3]); },
  export: g => { cadre(g); px(g, '#fb923c', [13, 11, 6, 11], [9, 10, 14, 3], [11, 8, 10, 2], [13, 6, 6, 2], [15, 5, 2, 1]); px(g, '#4b526e', [7, 24, 18, 3]); },
  expedition: g => { cadre(g, '#d97706'); px(g, '#b98a50', [8, 12, 16, 13]); px(g, '#8a6334', [8, 17, 16, 1], [15, 12, 2, 13]); px(g, '#fbbf24', [14, 5, 4, 2], [12, 7, 8, 2], [15, 9, 2, 2]); },
  commande: g => { cadre(g, '#d97706'); px(g, '#b98a50', [8, 12, 16, 13]); px(g, '#8a6334', [8, 17, 16, 1], [15, 12, 2, 13]); px(g, '#38bdf8', [15, 4, 2, 3], [12, 7, 8, 2], [14, 9, 4, 2]); },
  panneau: g => { cadre(g); px(g, '#0d2438', [4, 4, 24, 24]); px(g, '#38bdf8', [6, 6, 20, 3]); for (let i = 0; i < 9; i++) px(g, ['#fbbf24', '#34d399', '#a855f7'][(i * 2) % 3], [6 + (i % 3) * 7, 11 + (i / 3 | 0) * 5, 6, 4]); },
  balise: g => { cadre(g, '#7F77DD'); px(g, '#38bdf8', [14, 5, 4, 22], [5, 14, 22, 4]); px(g, '#eaf7ff', [12, 12, 8, 8]); },
  compact: g => { cadre(g); },
  coffre: g => { px(g, '#9a6a34', [0, 0, 32, 32]); px(g, '#6b4722', [0, 0, 32, 2], [0, 30, 32, 2], [0, 0, 2, 32], [30, 0, 2, 32], [0, 12, 32, 2]); px(g, '#fbbf24', [13, 9, 6, 8]); px(g, '#5b3a05', [15, 12, 2, 3]); },
  four: g => { FACE.fourc(g); px(g, '#23252e', [7, 14, 18, 13]); px(g, '#3a3d49', [7, 13, 18, 1], [9, 5, 14, 4]); },
  fourf: g => { FACE.four(g); px(g, '#ff7a2a', [8, 19, 16, 8]); px(g, '#ffc14a', [10, 21, 4, 6], [17, 20, 5, 7]); px(g, '#fff0a0', [11, 24, 2, 3], [19, 23, 2, 4]); },
  fourc: g => { px(g, '#7f828d', [0, 0, 32, 32]); g.fillStyle = '#5f626d'; for (let y = 0; y < 4; y++) for (let x = -1; x < 4; x++) g.fillRect(x * 8 + (y % 2) * 4, y * 8 + 7, 8, 1), g.fillRect(x * 8 + (y % 2) * 4 + 7, y * 8, 1, 8); },
  dessus: g => { px(g, '#2b3049', [0, 0, 32, 32]); px(g, '#3a4060', [2, 2, 28, 28]); px(g, '#2b3049', [6, 6, 20, 20]); px(g, '#c9850a', [2, 2, 2, 2], [28, 2, 2, 2], [2, 28, 2, 2], [28, 28, 2, 2]); },
  feuv: g => { cadre(g); px(g, '#3b1015', [11, 5, 10, 9]); px(g, '#4dffae', [11, 18, 10, 9]); },
  feur: g => { cadre(g); px(g, '#ff4545', [11, 5, 10, 9]); px(g, '#0d3b2c', [11, 18, 10, 9]); },
  ordi: g => { px(g, '#cfd3dd', [0, 0, 32, 32]); px(g, '#8d93a3', [0, 30, 32, 2], [30, 0, 2, 32]); px(g, '#0a140e', [4, 4, 24, 18]); px(g, '#34d399', [6, 7, 10, 1], [6, 10, 14, 1], [6, 13, 7, 1]); px(g, '#8d93a3', [5, 25, 14, 2]); px(g, '#34d399', [24, 25, 3, 2]); },
  puits: g => { cadre(g); },
};
const _face = {}; const matFace = n => _face[n] || (_face[n] = lam({ map: tx(32, 32, FACE[n]) }));
const _bm = {};
function matsBlocE(n) {                                            // six faces d'un bloc : la façade est vers +z
  if (_bm[n]) return _bm[n];
  const c = n === 'coffre' ? lam({ map: tx(32, 32, g => { px(g, '#9a6a34', [0, 0, 32, 32]); px(g, '#6b4722', [0, 0, 32, 2], [0, 30, 32, 2], [0, 0, 2, 32], [30, 0, 2, 32]); }) }) : n.startsWith('four') ? matFace('fourc') : n === 'ordi' ? uni(0xb4b9c6) : M.flanc;
  const h = n === 'coffre' || n === 'ordi' ? c : n.startsWith('four') ? matFace('fourc') : matFace('dessus');
  return _bm[n] = [c, c, h, c, matFace(n), c];
}
const ROT = { s: 0, e: Math.PI / 2, n: Math.PI, o: -Math.PI / 2 };  // façade vers…

/* Rack vivant : ses cases changent dans le temps. Le dessin ne se refait que si l'état change. */
class Rack {
  constructor(P, x, y, z, dir, o = {}) {
    this.P = P; this.x = x; this.y = y; this.z = z; this.dir = dir; this.L = o.L || 256; this.c = toile(this.L, this.L); this.t = texture(this.c); this.m = lam({ map: this.t });
    this.base = { pa: o.pa || 0, cases: (o.cases || []).map(c => c && { ...c }), led: o.led || [1, 1], eteint: 0 }; while (this.base.cases.length < 4) this.base.cases.push(null);
    this.pas = []; this.cle = ''; this.dessin = o.dessin; Object.assign(this.base, o.etat); const f = [M.flanc, M.flanc, M.flanc, M.flanc, this.m, M.flanc];
    this.o = new THREE.Mesh(BOITE, f); this.o.position.set(x, y + .5, z); this.o.rotation.y = ROT[dir]; this.o.castShadow = this.o.receiveShadow = true; P.s.add(this.o);
    if (!o.libre) P.bloque(x, y, z, 'rack', dir);
  }
  /* à l'instant t : f modifie l'état. Exemple : rack.a(2, e => e.cases[0].n += 64) */
  a(t, f) { this.pas.push([t, f]); return this; }
  plus(t, q, n, id) { return this.a(t, e => { if (!e.cases[q]) e.cases[q] = { id, n: 0 }; const c = e.cases[q]; if (id) c.id = id; c.n = Math.max(0, c.n + n); c.t = t; }); }
  maj(t) {
    const e = { ...this.base, cases: this.base.cases.map(c => c && { ...c }), led: [...this.base.led] };
    for (const [k, f] of this.pas.slice().sort((a, b) => a[0] - b[0])) if (t >= k) f(e, t);
    if (this.vivant) this.vivant(e, t);
    for (const c of e.cases) if (c) { c.eclat = c.t !== undefined ? Math.round(borne(1 - (t - c.t) / .7) * 8) / 8 : c.eclat || 0; delete c.t; }
    const k = JSON.stringify(e); if (k === this.cle) return; this.cle = k;
    const g = this.c.getContext('2d'); g.imageSmoothingEnabled = false; (this.dessin || dessineFacade)(g, this.L, e.pa, e.cases, e); this.t.needsUpdate = true;
  }
}
/* Façade fixe tirée au sort dans une famille, partagée par tous les racks identiques. */
const _fac = {};
function matsRack(pa, fam, v, led = [1, 1], eteint = 0) {
  const k = pa + fam + v + led + eteint; if (_fac[k]) return _fac[k];
  const r = hasard(97 * (v + 1) + pa * 13 + fam.length * 7), F = FAMILLE[fam] || FAMILLE.tout; for (let i = 0; i < 5; i++) r();
  const cs = [0, 1, 2, 3].map(() => r() < .93 ? { id: F[r() * F.length | 0], n: Math.round(Math.pow(r(), 1.4) * PALIER[pa][3] / 4 * 64) + 3 } : null);
  const f = lam({ map: tx(256, 256, g => dessineFacade(g, 256, pa, cs, { led, eteint })) });
  return _fac[k] = [M.flanc, M.flanc, M.flanc, M.flanc, f, M.flanc];
}

class Plateau {
  constructor(o = {}) {
    this.o = o; const s = this.s = new THREE.Scene(), ci = o.ciel || 'nuit'; this.lot = new Lot(s);
    this.occ = new Map(); this.voie = new Set(); this.robots = []; this.gens = []; this.majs = []; this.etq = []; this.sons = []; this.racks = []; this.besoins = [];
    s.fog = new THREE.Fog(BRUME[ci], (o.brume || [32, 95])[0], (o.brume || [32, 95])[1]);
    this.ciel = new THREE.Mesh(CIEL, matCiel(ci)); this.ciel.rotation.y = o.tourneCiel || 0; this.ciel.frustumCulled = false; s.add(this.ciel);
    if (o.sol !== false) { const m = new THREE.Mesh(BOITE, matSol(o.sol || 'nuit')); m.scale.set(160, 1, 160); m.position.set(0, -.5, 0); m.receiveShadow = true; s.add(m); }
    this.lum = { cible: [0, 1, 0], r: 13, dir: [-8, 20, 15], hemi: .84, soleil: .95, contre: .38, ...o.lum };
    if (ci === 'pre') Object.assign(this.lum, { hemi: 1.0, soleil: 1.0 }, o.lum);
  }
  ajoute(m) { this.s.add(m); return m; }
  boite(mat, w, h, d, x, y, z) { const m = new THREE.Mesh(BOITE, mat); m.scale.set(w, h, d); m.position.set(x, y, z); m.castShadow = !mat.transparent && !mat.isMeshBasicMaterial; m.receiveShadow = true; this.s.add(m); return m; }
  bloque(x, y, z, quoi = 'bloc', dir) { this.occ.set([x, y, z].join(), quoi); if (dir) this.besoins.push([x, y, z, dir, quoi]); }
  quand(f) { this.majs.push(f); return this; }                       // f(t) à chaque image
  son(t, n, p = {}) { this.sons.push({ t, n, ...p }); }
  etiquette(txt, p, a = 0, b = 99, o = {}) { this.etq.push({ txt, p, a, b, ...o }); }

  /* Un bloc de l'Entrepôt, façade vers dir. rail:false si le bloc n'a pas besoin de rail. */
  bloc(n, x, z, dir = 's', o = {}) {
    const y = o.y || 0, m = new THREE.Mesh(BOITE, o.mats || matsBlocE(n)); m.position.set(x, y + .5, z); m.rotation.y = ROT[dir]; m.castShadow = m.receiveShadow = true; this.s.add(m);
    this.bloque(x, y, z, n, o.rail === false ? null : (o.versRail || dir)); return m;
  }
  plein(id, x, y, z) { this.lot.pose(BOITE, matsBloc(id), 1, 1, 1, x, y + .5, z); this.bloque(x, y, z, id); }
  rack(x, y, z, dir, o) { const r = new Rack(this, x, y, z, dir, o); this.racks.push(r); return r; }
  /* Mur de racks fixes : cellules [x, y, z]. */
  racks_(L, dir, o = {}) {
    const r = hasard(o.graine || 5);
    for (const [x, y, z] of L) { const pa = typeof o.pa === 'function' ? o.pa(x, y, z) : o.pa || 0; this.lot.pose(BOITE, matsRack(pa, typeof o.fam === 'function' ? o.fam(x, y, z) : o.fam || 'tout', r() * (o.var || 7) | 0, [1, 1], o.eteint === undefined ? .3 : o.eteint), 1, 1, 1, x, y + .5, z, ROT[dir]); this.bloque(x, y, z, 'rack', o.rail === false ? null : dir); }
  }
  mur(x0, x1, z, y1, dir, o = {}) { const L = []; for (let x = x0; x <= x1; x++) for (let y = o.y0 || 0; y < y1; y++) if (!o.sauf || !o.sauf(x, y)) L.push([x, y, z]); this.racks_(L, dir, o); }
  murz(z0, z1, x, y1, dir, o = {}) { const L = []; for (let z = z0; z <= z1; z++) for (let y = o.y0 || 0; y < y1; y++) if (!o.sauf || !o.sauf(z, y)) L.push([x, y, z]); this.racks_(L, dir, o); }

  /* Rails. cellules [x, z] ou [x, z, y] ; se raccordent seuls. o.apparait(i) : instant de pose de chaque pièce. */
  rails(L, o = {}) {
    const cle = (x, z, y = 0) => [x, y, z].join(), E = new Set(L.map(c => cle(...c)));
    for (const c of L) this.voie.add(cle(...c)); for (const c of o.relie || []) E.add(cle(...c));
    L.forEach(([x, z, y = 0], i) => {
      const v = Object.keys(VERS).filter(d => E.has(cle(x + VERS[d][0], z + VERS[d][1], y))), g = o.apparait ? new THREE.Group() : null;
      const B = (m, w, h, d, a, b, c, r = 0) => { if (!g) return this.lot.boite(m, w, h, d, x + a, y + b, z + c, r); const q = new THREE.Mesh(BOITE, m); q.scale.set(w, h, d); q.position.set(a, b, c); q.rotation.y = r; q.castShadow = q.receiveShadow = true; g.add(q); };
      const droitX = v.every(d => d === 'e' || d === 'o'), droitZ = v.every(d => d === 'n' || d === 's'), croise = (o.croise || []).some(c => c[0] === x && c[1] === z);
      if (!o.nu) B(M.dalle, 1, .02, 1, 0, .01, 0);
      if (v.length && (droitX || droitZ) || !v.length) {
        const ax = !v.length ? o.axe === 'z' : droitZ; const D = (m, w, h, d, a, b, c) => ax ? B(m, d, h, w, c, b, a) : B(m, w, h, d, a, b, c);
        for (const s of [-.3, .3]) D(M.acier, 1, .07, .08, 0, .125, s);
        for (const s of croise ? [-.38, .38] : [-.33, 0, .33]) D(M.trav, .14, .07, .86, s, .055, 0);
        if (v.length === 1 && o.butoir !== false) { const k = v[0] === 'e' || v[0] === 's' ? -1 : 1; D(M.or, .06, .12, .8, k * .46, .12, 0); }
      } else {
        B(M.plaque, .94, .09, .94, 0, .065, 0); for (const d of v) { const [a, b] = VERS[d]; for (const s of [-.3, .3]) B(M.acier, a ? .2 : .08, .07, b ? .2 : .08, a * .4 + (b ? s : 0), .125, b * .4 + (a ? s : 0)); }
        if (g) { const c = new THREE.Mesh(CYL, M.ambre); c.scale.set(.27, .03, .27); c.position.y = .115; g.add(c); } else this.lot.pose(CYL, M.ambre, .27, .03, .27, x, y + .115, z);
      }
      if (g) { g.position.set(x, y, z); this.s.add(g); const t0 = o.apparait(i); this.son(t0 + .12, 'pose'); this.quand(t => { const k = entre(t, t0, t0 + .28); g.visible = k > 0; g.position.y = y + (1 - sort(k)) * .9; g.scale.setScalar(.6 + .4 * sort(k)); }); }
    });
  }
  /* Rail en pente, le long de x, de (x0, y0) à (x1, y1), avec son soutien en escalier. */
  pente(x0, y0, x1, y1, z) {
    const L = Math.hypot(x1 - x0, y1 - y0), a = Math.atan2(y1 - y0, x1 - x0), cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, n = Math.round(L * 3);
    for (const s of [-.3, .3]) this.lot.boite(M.acier, L + .06, .07, .08, cx, cy + .125, z + s, 0, a);
    for (let i = 0; i < n; i++) { const k = (i + .5) / n; this.lot.boite(M.trav, .14, .07, .86, mel(x0, x1, k), mel(y0, y1, k) + .055, z, 0, a); }
    this.lot.boite(M.dalle, L, .1, 1, cx, cy - .04, z, 0, a);
    for (let x = Math.ceil(x0); x <= Math.floor(x1); x++) { const h = mel(y0, y1, (x - x0) / (x1 - x0)) - .1; if (h > .15) for (const s of [-.4, .4]) this.lot.boite(M.flanc, .16, h, .16, x, h / 2, z + s); }
    for (let k = 0; k <= 60; k++) { const x = mel(x0, x1, k / 60); this.voie.add([Math.round(x), 'p', z].join()); }
  }
  /* Câble au sol : suite de points [x, z] ou [x, y, z]. on(d) : instant où le courant de données atteint la distance d. */
  cable(P, o = {}) {
    P = P.map(p => p.length === 2 ? [p[0], .07, p[1]] : p); const e = o.e || .13; let d = 0; const seg = [], cou = new THREE.Color();
    for (let i = 1; i < P.length; i++) {
      const [a, b] = [P[i - 1], P[i]], L = Math.hypot(b[0] - a[0], b[1] - a[1], b[2] - a[2]), n = Math.max(1, Math.round(L / .25));
      for (let k = 0; k < n; k++) {
        const u = (k + .5) / n, x = mel(a[0], b[0], u), y = mel(a[1], b[1], u), z = mel(a[2], b[2], u), l = L / n + .002 + (k === n - 1 || k === 0 ? e * .5 : 0);
        const plat = (o.sous || []).some(c => Math.abs(x - c[0]) < .5 && Math.abs(z - c[1]) < .5), m = new THREE.Mesh(BOITE, new THREE.MeshLambertMaterial({ color: 0x2f6f8f, emissive: 0x000000 }));
        const w = i => Math.abs(b[i] - a[i]) > .001 ? l : e; m.scale.set(w(0), Math.abs(b[1] - a[1]) > .001 ? l : plat ? .05 : e, w(2)); m.position.set(x, plat ? .035 : y, z); m.castShadow = m.receiveShadow = true; this.s.add(m); seg.push([m, d + L * u]);
      } d += L;
    }
    const vit = o.vit || 5, t0 = o.t0 === undefined ? -99 : o.t0;
    if (o.t0 !== undefined) this.son(t0, 'courant', { d: d / vit });
    this.quand(t => { for (const [m, q] of seg) { const on = entre(t, t0 + q / vit, t0 + q / vit + .15) * (o.actif ? o.actif(t) : 1), f = Math.pow(Math.max(0, Math.cos((q - t * vit) * 1.6)), 12) * on; m.material.color.setRGB(mel(.16, .15, on), mel(.27, .55, on), mel(.36, .75, on)); m.material.emissive.setRGB(f * .6 + on * .02, f * .75 + on * .22, f * .7 + on * .34); } });
    return { fin: t0 + d / vit, L: d };
  }
  dalle(x0, z0, x1, z1, y, mat = M.dalle, ep = .3) { this.lot.boite(mat, x1 - x0 + 1, ep, z1 - z0 + 1, (x0 + x1) / 2, y - ep / 2, (z0 + z1) / 2); this.lot.boite(M.filet, x1 - x0 + 1.06, .06, z1 - z0 + 1.06, (x0 + x1) / 2, y - ep + .02, (z0 + z1) / 2); }
  lanterne(x, y, z) { this.lot.boite(M.coque, .3, .06, .3, x, y + .2, z); this.lot.boite(M.ambre, .2, .3, .2, x, y, z); this.lot.boite(M.coque, .3, .06, .3, x, y - .18, z); }
  poteau(x, z, h = 3) { this.lot.boite(M.coque, .5, .16, .5, x, .08, z); this.lot.boite(M.flanc, .18, h, .18, x, h / 2, z); this.lot.boite(M.or, .24, .06, .24, x, h, z); this.lanterne(x, h + .26, z); }
  /* Four : le feu brûle quand feu(t) est vrai. */
  four(x, z, dir, feu, o = {}) { const y = o.y || 0, a = this.bloc('four', x, z, dir, { rail: false, y }), b = this.bloc('fourf', x, z, dir, { rail: false, y }); let der = false; this.quand(t => { const f = !!feu(t); a.visible = !f; b.visible = f; der = f; }); return a; }
  /* Feu de circulation : vert(t) vrai = passage libre. */
  feu(x, z, dir, vert) { this.lot.boite(M.flanc, .09, 1.25, .09, x, .62, z); const g = new THREE.Group(); g.position.set(x, 1.45, z); g.rotation.y = ROT[dir]; this.s.add(g); const q = (m, w, h, d, i, j, k) => { const c = new THREE.Mesh(BOITE, m); c.scale.set(w, h, d); c.position.set(i, j, k); g.add(c); return c; }; q(M.coque, .3, .58, .16, 0, 0, 0).castShadow = true; q(M.or, .32, .03, .18, 0, .29, 0); const r = q(lum(0xff3b3b), .19, .19, .03, 0, .14, .085), v = q(lum(0x34ff9a), .19, .19, .03, 0, -.13, .085); this.quand(t => { const k = vert(t); r.material.color.set(k ? 0x3a1216 : 0xff4545); v.material.color.set(k ? 0x34ff9a : 0x0e3524); }); }
  /* Petit objet posé quelque part, avec visibilité dans le temps. */
  objet(id, x, y, z, taille = .24, a = -99, b = 999, rx = 0, ry = 0) { const o = objet3D(id, taille); o.position.set(x, y, z); o.rotation.set(rx, ry, 0); this.s.add(o); this.quand(t => o.visible = t >= a && t < b); return o; }
  /* Écran : une toile dessinée, plaquée sur un rectangle. f(g, t) redessine, à dix images par seconde au plus. */
  ecran(l, h, x, y, z, dir, f, res = 200) {
    const c = toile(Math.round(l * res), Math.round(h * res)), t = texture(c, true), m = new THREE.Mesh(new THREE.PlaneGeometry(l, h), new THREE.MeshBasicMaterial({ map: t })); m.position.set(x, y, z); m.rotation.y = ROT[dir]; this.s.add(m);
    let der = -1; this.quand(k => { const n = Math.floor(k * 20); if (n === der) return; der = n; const g = c.getContext('2d'); g.save(); g.scale(res / 100, res / 100); f(g, k, l * 100, h * 100); g.restore(); t.needsUpdate = true; }); return m;
  }
  /* Fait surgir un bloc à l'instant t0, avec un petit rebond. */
  surgit(m, t0) { const s = m.scale.clone(), y = m.position.y; this.son(t0 + .1, 'pose'); this.quand(t => { const k = entre(t, t0, t0 + .3); m.visible = k > 0; m.scale.copy(s).multiplyScalar(.5 + .5 * sort(k)); m.position.y = y + .5 * (1 - sort(k)); }); return m; }
  /* Fantôme translucide d'un bloc. */
  fantome(x, y, z, c, on = () => 1, a = .3) { const m = new THREE.Mesh(BOITE, new THREE.MeshBasicMaterial({ color: c, transparent: true, depthWrite: false })); m.scale.setScalar(.985); m.position.set(x, y + .5, z); this.s.add(m); this.quand(t => { const k = on(t); m.visible = k > .01; m.material.opacity = a * k; }); this.contour(x, y, z, t => on(t) * .9, c); return m; }
  /* Garage : une niche d'un bloc, ouverte vers dir, dont la porte se lève pendant [a, b]. */
  garage(x, z, dir, a, b, c = 0x38bdf8) {
    const g = new THREE.Group(); g.position.set(x, 0, z); g.rotation.y = DIR[dir]; this.s.add(g); const add = (m, w, h, d, i, j, k) => { const q = new THREE.Mesh(BOITE, m); q.scale.set(w, h, d); q.position.set(i, j, k); q.castShadow = q.receiveShadow = !m.isMeshBasicMaterial; g.add(q); return q; };
    for (const s of [-.475, .475]) { add(M.flanc, 1, 1, .05, 0, .5, s); add(M.or, .05, 1, .06, .48, .5, s); } add(M.flanc, 1, .05, 1, 0, .975, 0); add(M.flanc, .05, 1, .9, -.475, .5, 0); add(M.or, .05, .06, 1, .48, .97, 0); add(lum(c), .02, .03, .5, .51, .97, 0); add(lum(0xffc27a), .3, .015, .3, -.1, .945, 0);
    const p = add(M.plaque, .03, .92, .9, .47, .46, 0), l = add(lum(c), .012, .06, .5, .49, .5, 0); this.quand(t => { const k = doux(entre(t, a, a + .5)) * (1 - doux(entre(t, b, b + .5))); p.scale.y = .92 * (1 - k) + .02; p.position.y = .94 - p.scale.y / 2; l.visible = k < .1; });
    this.son(a, 'porte'); if (b < 90) this.son(b, 'porte'); this.bloque(x, 0, z, 'garage'); this.voie.add([x, 0, z].join()); const [i, j] = VERS[dir]; for (const s of [-.3, .3]) this.boite(M.acier, i ? .96 : .08, .07, i ? .08 : .96, x + (i ? 0 : s), .125, z + (i ? s : 0)); return g;
  }
  porteur(o) { const p = new Porteur(this, o); this.robots.push(p); return p; }
  /* Éclat de lumière autour d'un bloc. */
  eclat(x, y, z, t, c = 0xfbbf24, d = .6) { const m = new THREE.Mesh(BOITE, new THREE.MeshBasicMaterial({ color: c, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending })); m.position.set(x, y + .5, z); this.s.add(m); this.quand(k => { const u = entre(k, t, t + d); m.visible = u > 0 && u < 1; m.scale.setScalar(1.02 + .22 * sort(u)); m.material.opacity = .55 * (1 - u) * (1 - u); }); }
  /* Contour lumineux d'un bloc : on(t) entre 0 et 1. */
  contour(x, y, z, on, c = 0xfbbf24, l = 1, h = 1, p = 1) { const g = new THREE.Group(), m = new THREE.MeshBasicMaterial({ color: c, transparent: true }), e = .045; g.position.set(x, y + h / 2, z); const a = (w, q, d, i, j, k) => { const b = new THREE.Mesh(BOITE, m); b.scale.set(w, q, d); b.position.set(i, j, k); g.add(b); }; const L = l / 2 + .02, H = h / 2 + .02, D = p / 2 + .02; for (const i of [-1, 1]) for (const j of [-1, 1]) { a(2 * L, e, e, 0, i * H, j * D); a(e, 2 * H, e, i * L, 0, j * D); a(e, e, 2 * D, i * L, j * H, 0); } this.s.add(g); this.quand(t => { const k = on(t); g.visible = k > .01; m.opacity = k; }); return g; }
  joueur(o) { const j = new Joueur(this, o); this.gens.push(j); return j; }
  fini() { this.lot.fini(); }
  maj(t) { for (const r of this.racks) r.maj(t); for (const p of this.robots) p.maj(t); for (const j of this.gens) j.maj(t); for (const f of this.majs) f(t); }
  jette() {                                                         // libère la mémoire graphique propre à cette scène
    for (const l of Object.values(LUM)) { this.s.remove(l); if (l.target) this.s.remove(l.target); }
    this.s.traverse(o => { if (o.isInstancedMesh) o.dispose(); if (o.geometry && !o.geometry.partage) o.geometry.dispose(); }); for (const r of this.racks) { r.t.dispose(); r.m.dispose(); }
  }
}
const ligne = (x0, z0, x1, z1, y) => { const L = [], n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)); for (let i = 0; i <= n; i++) { const c = [x0 + Math.sign(x1 - x0) * i, z0 + Math.sign(z1 - z0) * i]; if (y) c.push(y); L.push(c); } return L; };
const chemin = (...P) => { const L = [], vu = new Set(); for (let i = 1; i < P.length; i++) for (const c of ligne(...P[i - 1], ...P[i])) { const k = c.join(); if (!vu.has(k)) { vu.add(k); L.push(c); } } return L; };
