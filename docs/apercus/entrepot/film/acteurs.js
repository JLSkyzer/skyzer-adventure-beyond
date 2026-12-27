'use strict';
/* L'Entrepôt, le film. Les acteurs : le Porteur (robot), le joueur, le Messager (drone).
   Tout geste est écrit d'avance dans des « canaux » : la pose à l'instant t se calcule sans rejouer le passé,
   donc le film est identique à chaque rendu et l'on peut sauter n'importe où. */

class Canal {
  constructor(v) { this.v = v; this.L = []; }
  fin() { return this.L.length ? this.L[this.L.length - 1].b : this.v; }
  vers(t0, t1, b, e = doux) { this.L.push({ t0, t1, a: this.fin(), b, e }); return this; }
  a(t) { let s = null; for (const q of this.L) { if (q.t0 <= t) s = q; else break; } if (!s) return this.v; return t >= s.t1 ? s.b : mel(s.a, s.b, s.e((t - s.t0) / (s.t1 - s.t0))); }
}
/* Dernière valeur d'une liste [[t, v], …] à l'instant t. */
const dernier = (L, t, d) => { let v = d; for (const [k, w] of L) if (k <= t) v = w; return v; };

const REPOS = .72, BAS = .56;                                       // hauteurs de la tête : mât replié, geste vers la soute
const haut = n => Math.max(.62, n + .41);                           // hauteur de tête pour servir le niveau n
const BLASON = c => tx(32, 16, g => { g.fillStyle = '#1a1d2e'; g.fillRect(0, 0, 32, 16); const h = (r, k) => { g.fillStyle = k; g.beginPath(); for (let i = 0; i < 6; i++) g.lineTo(16 + r * Math.cos(i * TAU / 6), 8 + r * Math.sin(i * TAU / 6)); g.fill(); }; h(7.5, '#fbbf24'); h(5.8, c); h(2.4, '#fff3c8'); });

class Porteur {
  /* o : x, z, y, dir, couleur, nom, f (vitesse × f), bras (vitesse du bras), t (début des gestes), citerne, muet */
  constructor(P, o) {
    this.P = P; this.o = o; this.f = o.f || 1; this.T = o.t || 0; this.muet = o.muet; this.vb = o.bras || 1.3; this.v = o.v || 3;
    const w = DIR[o.dir || 'e'], C = v => new Canal(v);
    Object.assign(this, { x: C(o.x), z: C(o.z), y: C(o.y || 0), yaw: C(w), ay: C(w), pit: C(0), h: C(o.h || REPOS), arm: C(0), roul: C(0), niv: C(o.niveau || 0), salut_: [] });
    this.main = []; this.soute = [[], [], []]; this.coul = [[-99, o.couleur || 0xfbbf24]]; this.corps = []; (o.charge || []).forEach((id, i) => this.soute[i].push([-99, id]));
    const g = this.g = new THREE.Group(), coq = o.coque ? pho(o.coque, 50, 0x5a6080) : M.coque; g.rotation.order = 'YZX'; P.s.add(g);
    this.mc = lum(this.coul[0][1]); const add = (m, sx, sy, sz, x, y, z, p = g, geo = BOITE) => { const q = new THREE.Mesh(geo, m); q.scale.set(sx, sy, sz); q.position.set(x, y, z); q.castShadow = q.receiveShadow = true; p.add(q); return q; };
    add(coq, .86, .2, .7, 0, .19, 0); add(M.or, .9, .035, .74, 0, .295, 0); add(coq, .85, .02, .69, 0, .32, 0); add(coq, .92, .07, .5, 0, .17, 0);
    for (const s of [-.355, .355]) { add(this.mc, .22, .035, .012, .27, .23, s); add(this.mc, .22, .035, .012, -.27, .23, s); add(lam({ map: BLASON(o.blason || '#a855f7') }), .3, .15, .012, 0, .195, s); }
    this.roues = []; for (const i of [-.28, .28]) for (const j of [-.33, .33]) { const r = new THREE.Group(); r.position.set(i, .1, j); g.add(r); const c = add(M.chrome, .1, .07, .1, 0, 0, 0, r, CYL); c.rotation.x = Math.PI / 2; add(M.or, .15, .035, .09, 0, 0, 0, r); this.roues.push(r); }
    add(this.mc, .03, .07, .46, .455, .19, 0); add(lum(0xff3b2f), .02, .05, .1, -.462, .19, .22); add(lum(0xff3b2f), .02, .05, .1, -.462, .19, -.22);
    if (o.citerne) {
      const v = add(M.vitre, .17, .5, .17, -.27, .62, 0, g, CYL); v.castShadow = false; add(M.or, .19, .04, .19, -.27, .35, 0, g, CYL); add(M.or, .19, .04, .19, -.27, .88, 0, g, CYL);
      this.liq = add(lam({ color: o.citerne, emissive: o.citerne, emissiveIntensity: .12 }), .145, .5, .145, -.27, .4, 0, g, CYL);
    } else { add(M.pale, .27, .03, .62, -.28, .345, 0); for (const s of [-.31, .31]) add(M.chrome, .27, .07, .02, -.28, .38, s); add(M.chrome, .02, .07, .62, -.415, .38, 0); }
    if (o.siege) { add(uni(0x7a2f3a), .3, .06, .4, -.28, .4, 0); add(uni(0x7a2f3a), .06, .34, .4, -.44, .55, 0); add(M.or, .07, .03, .42, -.44, .73, 0); }
    this.seg = [0, 1, 2, 3, 4].map(i => add(i % 2 ? M.chrome : M.pale, .15 - i * .022, 1, .15 - i * .022, .1, .5, 0, g, CYL));
    this.bag = [0, 1, 2, 3].map(i => add(M.or, .162 - i * .022, .035, .162 - i * .022, .1, .5, 0, g, CYL));
    const T = this.tete = new THREE.Group(); T.rotation.order = 'YZX'; g.add(T); add(coq, .34, .32, .34, 0, 0, 0, T); add(M.or, .36, .04, .36, 0, .15, 0, T); add(M.or, .36, .03, .36, 0, -.15, 0, T); add(M.noir, .012, .14, .3, .173, .075, 0, T);
    this.yeux = [-.07, .07].map(z => add(this.mc, .012, .08, .065, .181, .08, z, T)); for (const s of [-.18, .18]) { const q = add(M.chrome, .06, .03, .06, 0, .03, s, T, CYL); q.rotation.x = Math.PI / 2; }
    this.t1 = add(M.chrome, .066, 1, .066, 0, -.05, 0, T, CYL); this.t2 = add(M.pale, .05, 1, .05, 0, -.05, 0, T, CYL); this.cup = add(M.ventouse, .082, .07, .082, 0, -.075, 0, T, CYL); this.t1.position.y = this.t2.position.y = -.075; add(M.chrome, .095, .02, .095, .165, -.075, 0, T, CYL).rotation.z = Math.PI / 2; for (const q of [this.t1, this.t2, this.cup]) q.rotation.z = Math.PI / 2;
    this.objs = {}; this.pm = new THREE.Group(); T.add(this.pm); this.ps = [0, 1, 2].map(i => { const q = new THREE.Group(); q.position.set(-.27, .455, (i - 1) * .195); g.add(q); return q; });
    if (o.nom) P.etq.push({ txt: o.nom, p: t => { const q = this.pos(t); return [q[0], q[1] + this.h.a(t) + .62, q[2]]; }, a: o.nomA === undefined ? -9 : o.nomA, b: o.nomB || 999, coul: '#' + new THREE.Color(this.coul[0][1]).getHexString() });
  }
  son(t, n, p) { if (!this.muet) this.P.son(t, n, p); }
  /* ---- gestes ---- */
  attend(s) { this.T += s; return this; }
  jusque(t) { this.T = Math.max(this.T, t); return this; }
  tourne(d) {
    const y = typeof d === 'number' ? d : DIR[d], a = this.yaw.fin(), e = ecartAngle(a, y); if (Math.abs(e) < .02) return this;
    const t0 = this.T + .15 / this.f, t1 = t0 + .6 * Math.max(1, Math.abs(e) / 1.6) / this.f; this.yaw.vers(t0, t1, a + e); const b = this.ay.fin(); this.ay.vers(t0, t1, b + ecartAngle(b, y)); this.son(t0, 'pivot', { d: t1 - t0 }); this.T = t1 + .1 / this.f; return this;
  }
  /* Roule en ligne droite : accélère, file, freine. o.recule : marche arrière. o.y : hauteur d'arrivée (pente). */
  va(x, z, o = {}) {
    const x0 = this.x.fin(), z0 = this.z.fin(), y0 = this.y.fin(), dx = x - x0, dz = z - z0, dy = o.y === undefined ? 0 : o.y - y0, D = Math.hypot(dx, dz, dy); if (D < .01) return this;
    const cap = Math.atan2(-dz, dx); if (!o.recule) this.tourne(cap);
    const v = (o.v || this.v) * this.f, a = 3.4 * this.f, r = Math.min(v * v / a, D) / 2, vm = Math.sqrt(2 * a * r), ta = vm / a, tc = (D - 2 * r) / vm, d = 2 * ta + tc;
    const e = k => { const u = k * d; return (u < ta ? a * u * u / 2 : u < ta + tc ? r + vm * (u - ta) : D - a * (d - u) * (d - u) / 2) / D; }, t0 = this.T, t1 = t0 + d;
    if (dx) this.x.vers(t0, t1, x, e); if (dz) this.z.vers(t0, t1, z, e); if (dy) { this.y.vers(t0, t1, y0 + dy, e); }
    this.roul.vers(t0, t1, this.roul.fin() + (o.recule ? -D : D), e);
    const b = this.ay.fin(), w = this.yaw.fin(); if (Math.abs(ecartAngle(b, w)) > .02) this.ay.vers(t0, Math.min(t1, t0 + .5 / this.f), b + ecartAngle(b, w));
    this.son(t0, 'roule', { d, ta, vm }); this.T = t1; return this;
  }
  vise(d, dur = .35) { const y = typeof d === 'number' ? d : DIR[d], b = this.ay.fin(), e = ecartAngle(b, y); if (Math.abs(e) < .02) return this; const k = dur * Math.max(1, Math.abs(e) / 2.2) / this.f / Math.sqrt(this.vb); this.ay.vers(this.T, this.T + k, b + e); this.T += k; return this; }
  mat(h) { const a = this.h.fin(), D = Math.abs(h - a); if (D < .02) return this; const d = (D / 2 + .3) / this.f * (D < .3 ? .38 : 1); this.h.vers(this.T, this.T + d, h, k => doux(k)); if (D > .3) this.son(this.T, h > a ? 'mat' : 'matbas', { d, D }); this.T += d; return this; }
  _porte(d) { const y = typeof d === 'number' ? d : DIR[d]; return .285 - .1 * Math.cos(y - this.yaw.fin()); }
  _sort(d) { const k = .5 / this.f / this.vb; this.arm.vers(this.T, this.T + k, this._porte(d), sort); this.son(this.T, 'bras', { d: k }); this.T += k; this.son(this.T, 'ventouse'); const t = this.T; this.T += .16 / this.f / this.vb; return t; }
  _rentre() { const k = .5 / this.f / this.vb; this.arm.vers(this.T, this.T + k, 0); this.T += k; }
  _soute(i) { this.vise(this.yaw.fin() + Math.PI + [.55, 0, -.55][i], .3); this.mat(BAS); }
  /* Prend un objet sur un bloc : dir = côté du bloc, n = niveau. Rend l'instant du contact. */
  prend(dir, n, id, o = {}) {
    const i = o.i === undefined ? this.soute.findIndex(s => !dernier(s, 1e9, null)) : o.i; const s = Math.max(0, i);
    this.vise(dir).mat(haut(n)); const t = this._sort(dir); this.main.push([t, id]); this._rentre(); if (!o.leve) this.mat(REPOS); if (!o.garde) { this._soute(s); this.main.push([this.T, null]); this.soute[s].push([this.T, id]); this.son(this.T, 'pose', { v: .5 }); this.mat(REPOS); } return t;
  }
  /* Pose sur un bloc un objet de la soute (ou celui tenu par le bras). Rend l'instant du contact. */
  pose(dir, n, o = {}) {
    if (!dernier(this.main, 1e9, null)) { const i = o.i === undefined ? this.soute.findIndex(s => dernier(s, 1e9, null)) : o.i; const id = dernier(this.soute[i], 1e9, null); this._soute(i); this.soute[i].push([this.T, null]); this.main.push([this.T, id]); this.mat(REPOS); }
    this.vise(dir).mat(haut(n)); const t = this._sort(dir); this.main.push([t + .1 / this.f, null]); this._rentre(); if (!o.leve) this.mat(REPOS); return t;
  }
  /* Branche son bras sans rien déplacer (lire une carte, graver une puce, relever). */
  branche(dir, n = 0, s = .5) { this.vise(dir).mat(haut(n)); const t = this._sort(dir); this.T += s; this._rentre(); this.mat(REPOS); return t; }
  regarde(f, a, b) { this.vue = { f, a, b }; return this; }          // la tête suit une position pendant [a, b]
  salut() { this.salut_.push(this.T); this.son(this.T, 'bip', { k: 1 }); this.T += 1.5; return this; }
  bip(t = this.T, k = 0) { this.son(t, 'bip', { k }); return this; }
  /* Suit un profil : hauteur en fonction de x (pentes), sans s'arrêter aux cassures. */
  profil(f) { this.prof = f; return this; }
  monteCharge(y, v = 2) { const d = Math.abs(y - this.y.fin()) / v + .4; this.y.vers(this.T, this.T + d, y); this.son(this.T, 'monte', { d }); this.T += d + .1; return this; }
  pos(t) { const x = this.x.a(t); return [x, this.prof ? this.prof(x) : this.y.a(t), this.z.a(t)]; }
  maj(t) {
    const g = this.g, p = this.pos(t), yaw = this.yaw.a(t); g.position.set(p[0], p[1] + .14, p[2]); const pi = this.prof ? Math.atan2(this.prof(p[0] + .34) - this.prof(p[0] - .34), .68) * Math.cos(yaw) : this.pit.a(t); g.rotation.set(0, yaw, pi); if (this.prof) g.position.y = (this.prof(p[0] + .34) + this.prof(p[0] - .34)) / 2 + .14; this.mc.color.set(dernier(this.coul, t));
    let h = this.h.a(t), ay = this.ay.a(t), tl = 0, arm = this.arm.a(t), tz = 0;
    if (this.vue) { const { f, a, b } = this.vue, k = doux(entre(t, a, a + .5)) * (1 - doux(entre(t, b - .5, b))); if (k > 0) { const q = f(t), c = Math.atan2(-(q[2] - p[2]), q[0] - p[0]); ay += ecartAngle(ay, c) * k; tz = k * .16; } }
    for (const s of this.salut_) { const u = entre(t, s, s + 1.5); if (u > 0 && u < 1) { const k = Math.sin(u * Math.PI); h += .16 * k; tl = Math.sin(u * TAU * 2) * .26 * k; arm = .06 * k; } }
    const b = .3, L = h - .14 - b; this.seg.forEach((s, i) => { const l = L / 5; s.scale.y = l; s.position.y = b + l * (i + .5); if (i < 4) this.bag[i].position.y = b + l * (i + 1) - .02; this.bag[i] && (this.bag[i].visible = L > .6); });
    this.tete.position.set(.1, h, 0); this.tete.rotation.set(tl, ay - yaw, tz);
    this.t1.scale.y = arm * .55 + .01; this.t1.position.x = .17 + arm * .275; this.t2.scale.y = arm * .55 + .01; this.t2.position.x = .17 + arm * .72; this.cup.position.x = .17 + arm + .01;
    const q = (t * .37 + (this.o.x * 7 + this.o.z * 3) * .13) % 1, cl = q > .965 ? .15 : 1; for (const y of this.yeux) y.scale.y = .08 * cl;
    for (const r of this.roues) r.rotation.z = -this.roul.a(t) / .1;
    if (this.liq) { const n = Math.max(.001, this.niv.a(t)); this.liq.scale.y = .48 * n; this.liq.position.y = .38 + .24 * n; }
    this.pm.position.set(.17 + arm + .045 + .1, -.05, 0); this._met(this.pm, dernier(this.main, t, null), .2); this.ps.forEach((s, i) => this._met(s, dernier(this.soute[i], t, null), .2));
  }
  _met(g, id, k) { if (g.id_ === id) return; g.id_ = id; if (g.children[0]) g.remove(g.children[0]); if (id) { const o = objet3D(id, k); if (OBJ[id]) o.rotation.y = g === this.pm ? Math.PI / 2 : .5; g.add(o); } }
}

/* ---------- Le joueur : un Éveillé en veste de nuit et écharpe cyan ---------- */
const PEAU = '#e3ad88', VESTE = '#3a4788', CHEV = '#5b3a86';
const tete_ = f => lam({ map: tx(8, 8, f) }), F = (g, c, ...L) => { g.fillStyle = c; for (const r of L) g.fillRect(...r); };
const TETE = [
  tete_(g => { F(g, PEAU, [0, 0, 8, 8]); F(g, CHEV, [0, 0, 8, 2], [0, 2, 1, 3], [7, 2, 1, 2], [1, 2, 2, 1], [5, 2, 1, 1]); F(g, '#ffffff', [1, 4, 2, 1], [5, 4, 2, 1]); F(g, '#1f8fc4', [2, 4, 1, 1], [5, 4, 1, 1]); F(g, '#cf9270', [3, 5, 2, 1]); F(g, '#a8604f', [3, 6, 2, 1]); }),
  tete_(g => { F(g, CHEV, [0, 0, 8, 8]); F(g, '#6d4a9c', [1, 1, 2, 4], [5, 2, 1, 5]); }), tete_(g => { F(g, CHEV, [0, 0, 8, 8]); F(g, '#6d4a9c', [2, 1, 1, 5], [5, 2, 1, 4]); }), uni(0xd09a78),
  tete_(g => { F(g, PEAU, [0, 0, 8, 8]); F(g, CHEV, [0, 0, 8, 3], [0, 3, 5, 2], [0, 5, 3, 1]); F(g, '#cf9270', [5, 4, 1, 2]); }), tete_(g => { F(g, PEAU, [0, 0, 8, 8]); F(g, CHEV, [0, 0, 8, 3], [3, 3, 5, 2], [5, 5, 3, 1]); F(g, '#cf9270', [2, 4, 1, 2]); }),
];
const torse = lam({ map: tx(8, 12, g => { F(g, VESTE, [0, 0, 8, 12]); F(g, '#4c5aa6', [1, 1, 2, 8], [5, 1, 2, 8]); F(g, '#fbbf24', [3, 0, 1, 10], [4, 0, 1, 10]); F(g, '#5b3a1e', [0, 9, 8, 1]); F(g, '#ffe066', [3, 9, 2, 1]); }) }), dosv = lam({ map: tx(8, 12, g => { F(g, VESTE, [0, 0, 8, 12]); F(g, '#fbbf24', [3, 3, 2, 1], [2, 4, 1, 2], [5, 4, 1, 2], [3, 6, 2, 1]); F(g, '#a855f7', [3, 4, 2, 2]); F(g, '#5b3a1e', [0, 9, 8, 1]); }) });
const bras_ = lam({ map: tx(4, 12, g => { F(g, VESTE, [0, 0, 4, 12]); F(g, '#fbbf24', [0, 7, 4, 1]); F(g, PEAU, [0, 9, 4, 3]); }) }), jambe_ = lam({ map: tx(4, 12, g => { F(g, '#574766', [0, 0, 4, 12]); F(g, '#4a3c58', [1, 1, 1, 7]); F(g, '#7a5128', [0, 8, 4, 4]); F(g, '#5b3a1e', [0, 11, 4, 1]); }) });
class Joueur {
  constructor(P, o) {
    this.P = P; this.o = o; this.T = o.t || 0; const C = v => new Canal(v), w = DIR[o.dir || 'n'];
    Object.assign(this, { x: C(o.x), z: C(o.z), y: C(o.y || 0), yaw: C(w), pas: C(0), ty: C(0), tp: C(0), clics: [], tenus: [[-99, o.tient || null]], levees: [] });
    const g = this.g = new THREE.Group(); P.s.add(g); const add = (m, sx, sy, sz, x, y, z, p) => { const q = new THREE.Mesh(BOITE, m); q.scale.set(sx, sy, sz); q.position.set(x, y, z); q.castShadow = q.receiveShadow = true; p.add(q); return q; };
    const piv = (x, y, z, p = g) => { const q = new THREE.Group(); q.position.set(x, y, z); q.rotation.order = 'YZX'; p.add(q); return q; };
    this.hanche = piv(0, .68, 0); const T = this.tronc = piv(0, 0, 0, this.hanche); add([torse, dosv, uni(0x3a4788), uni(0x3a4788), uni(0x323d76), uni(0x323d76)], .23, .68, .45, 0, .34, 0, T);
    add(uni(0x2fa8dc), .29, .1, .4, 0, .67, 0, T); add(uni(0x2388b8), .05, .34, .12, -.14, .5, .08, T);
    this.t = piv(0, .7, 0, T); add(TETE, .44, .44, .44, 0, .22, 0, this.t);
    this.bd = piv(0, .64, .335, T); add(bras_, .22, .68, .22, 0, -.28, 0, this.bd); this.bg = piv(0, .64, -.335, T); add(bras_, .22, .68, .22, 0, -.28, 0, this.bg);
    this.jd = piv(0, 0, .115, this.hanche); add(jambe_, .22, .68, .22, 0, -.34, 0, this.jd); this.jg = piv(0, 0, -.115, this.hanche); add(jambe_, .22, .68, .22, 0, -.34, 0, this.jg);
    this.mn = piv(.16, -.62, 0, this.bd); this.g.scale.setScalar(.98);
  }
  attend(s) { this.T += s; return this; }
  jusque(t) { this.T = Math.max(this.T, t); return this; }
  tourne(d, k = .25) { const y = typeof d === 'number' ? d : DIR[d], a = this.yaw.fin(); this.yaw.vers(this.T, this.T + k, a + ecartAngle(a, y)); this.T += k; return this; }
  va(x, z, v = 3.2) {
    const x0 = this.x.fin(), z0 = this.z.fin(), D = Math.hypot(x - x0, z - z0); if (D < .01) return this; const a = this.yaw.fin(), t0 = this.T; this.yaw.vers(t0, t0 + .2, a + ecartAngle(a, Math.atan2(-(z - z0), x - x0)));
    const r = .3, d = D / v + r, e = k => { const u = k * d, m = d - r; return (u < r ? u * u / (2 * r) : u < m ? u - r / 2 : m - (d - u) * (d - u) / (2 * r)) / m; };
    this.x.vers(t0, t0 + d, x, e); this.z.vers(t0, t0 + d, z, e); this.pas.vers(t0, t0 + d, this.pas.fin() + D, e); for (let k = 1; k < D / .8; k++) this.P.son(t0 + d * k * .8 / D, 'pas'); this.T += d; return this;
  }
  /* Tend le bras vers un bloc ; rend l'instant du contact. */
  clic(p = 1.35) { const t = this.T + .2; this.clics.push([t, p]); this.P.son(t, 'main'); this.T += .5; return t; }
  tient(t, id) { this.tenus.push([t, id]); return this; }
  leve(a, b, p = 1.1, deux) { this.levees.push([a, b, p, deux]); return this; }   // bras levé pendant [a, b] (tablette, salut)
  regarde(f, a, b) { this.vue = { f, a, b }; return this; }
  assis(p, a, b) { this.siege = { p, a, b }; return this; }           // assis sur un robot pendant [a, b]
  pos(t) { return [this.x.a(t), this.y.a(t), this.z.a(t)]; }
  maj(t) {
    let p = this.pos(t), yaw = this.yaw.a(t), as = 0;
    if (this.siege && t >= this.siege.a && t < this.siege.b) { const r = this.siege.p, q = r.pos(t), w = r.yaw.a(t); const k = doux(entre(t, this.siege.a, this.siege.a + .45)) * (1 - doux(entre(t, this.siege.b - .45, this.siege.b))); const s = [q[0] - .27 * Math.cos(w), q[1] - .1 + .02, q[2] + .27 * Math.sin(w)]; as = k; p = p.map((v, i) => mel(v, s[i], k)); p[1] += Math.sin(k * Math.PI) * .5; yaw += ecartAngle(yaw, w) * k; }
    this.g.position.set(...p); this.g.rotation.y = yaw; const m = this.x, v = Math.min(1, Math.abs(this.pas.a(t + .03) - this.pas.a(t - .03)) / .06 / 2.4), ph = this.pas.a(t) * 3.6, sw = Math.sin(ph) * .75 * v;
    this.hanche.position.y = .68 + Math.abs(Math.cos(ph)) * .03 * v; const id = dernier(this.tenus, t, null); let bd = -sw * .9 + (id ? .32 : 0), bg = sw * .9, r = Math.sin(t * 1.7) * .03;
    for (const [c, k] of this.clics) { const u = t < c ? doux(entre(t, c - .2, c)) : 1 - doux(entre(t, c + .06, c + .3)); bd = mel(bd, k, u); }
    for (const [a, b, k, d] of this.levees) { const u = doux(entre(t, a, a + .3)) * (1 - doux(entre(t, b - .3, b))); bd = mel(bd, k, u); if (d) bg = mel(bg, k, u); }
    this.bd.rotation.set(r, 0, bd); this.bg.rotation.set(-r, 0, bg);
    this.jd.rotation.set(as * .0, -as * .42, sw + as * 1.35); this.jg.rotation.set(0, as * .42, -sw + as * 1.35);
    if (as) { this.bd.rotation.z = mel(bd, .95, as); this.bg.rotation.z = mel(bg, .95, as); }
    let ty = this.ty.a(t), tp = this.tp.a(t); if (this.vue) { const { f, a, b } = this.vue, k = doux(entre(t, a, a + .4)) * (1 - doux(entre(t, b - .4, b))); if (k > 0) { const q = f(t), dx = q[0] - p[0], dz = q[2] - p[2]; ty += borne(ecartAngle(yaw, Math.atan2(-dz, dx)), -1.2, 1.2) * k; tp += borne(Math.atan2(q[1] - p[1] - 1.6, Math.hypot(dx, dz)), -.8, 1) * k; } }
    this.t.rotation.set(0, ty, tp); if (this.mn.id_ !== id) { this.mn.id_ = id; if (this.mn.children[0]) this.mn.remove(this.mn.children[0]); if (id) { const o = typeof id === 'string' ? objet3D(id, .32) : id; if (OBJ[id]) { o.rotation.set(0, 0, -.5); } this.mn.add(o); } }
  }
}

/* Tablette tenue à deux mains : une dalle sombre dont l'écran est dessiné par f(g, t). */
function tablette(P, f, res = 256) {
  const g = new THREE.Group(), c = toile(res * 1.5, res), t = texture(c, true), d = new THREE.Mesh(BOITE, M.coque), e = new THREE.Mesh(BOITE, M.or), m = new THREE.Mesh(new THREE.PlaneGeometry(.66, .44), new THREE.MeshBasicMaterial({ map: t }));
  d.scale.set(.74, .52, .04); e.scale.set(.76, .54, .02); e.position.z = -.012; m.position.z = .022; g.add(d, e, m); d.castShadow = true;
  let der = -1; P.quand(k => { const n = Math.floor(k * 20); if (n === der) return; der = n; const x = c.getContext('2d'); f(x, k, res * 1.5, res); t.needsUpdate = true; }); return g;
}

/* Messager : petit drone à quatre hélices, une caisse sous le ventre. pos(t) donne sa place. */
class Messager {
  constructor(P, pos, o = {}) {
    this.pos = pos; const g = this.g = new THREE.Group(); P.s.add(g); const add = (m, sx, sy, sz, x, y, z, p = g, geo = BOITE) => { const q = new THREE.Mesh(geo, m); q.scale.set(sx, sy, sz); q.position.set(x, y, z); q.castShadow = true; p.add(q); return q; };
    add(M.coque, .5, .18, .36, 0, 0, 0); add(M.or, .52, .03, .38, 0, .05, 0); add(lum(0x38bdf8), .02, .07, .22, .26, 0, 0); this.h = [];
    for (const i of [-1, 1]) for (const j of [-1, 1]) { const b = add(M.chrome, .34, .04, .05, i * .3, .06, j * .26); b.rotation.y = -i * j * .7; add(M.coque, .04, .1, .04, i * .42, .1, j * .38, g, CYL); const h = new THREE.Group(); h.position.set(i * .42, .16, j * .38); g.add(h); add(M.pale, .4, .012, .05, 0, 0, 0, h); this.h.push(h); }
    this.caisse = new THREE.Group(); this.caisse.position.y = -.27; g.add(this.caisse); const cc = add(matBloc('planche'), .34, .3, .34, 0, 0, 0, this.caisse); add(M.or, .36, .04, .36, 0, 0, 0, this.caisse); this.lache = o.lache === undefined ? 1e9 : o.lache; P.quand(t => this.maj(t));
  }
  maj(t) { const p = this.pos(t), a = this.pos(t - .05), b = this.pos(t + .05), vx = (b[0] - a[0]) * 10, vz = (b[2] - a[2]) * 10; this.g.position.set(p[0], p[1] + Math.sin(t * 3.1) * .03, p[2]); this.g.rotation.set(borne(vz * .05, -.35, .35), 0, borne(-vx * .05, -.35, .35)); this.h.forEach((h, i) => h.rotation.y = t * (i % 3 ? 47 : -47)); this.caisse.visible = t < this.lache; }
}
