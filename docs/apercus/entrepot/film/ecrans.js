'use strict';
/* L'Entrepôt, le film. Tout ce qui est écrit à l'écran : bandeaux, étiquettes, fenêtres du mod.
   Corps de texte : 34 px au moins en 1080p, pour rester lisible sur un téléphone. */
const C_ = { fond: 'rgba(11,10,28,.90)', bord: '#3a3e5c', encre: '#f2f3fb', gris: '#b4b9d0', or: '#fbbf24', ambre: '#fb923c', cyan: '#38bdf8', vert: '#34d399', violet: '#a855f7', rouge: '#f87171' };
const ti = (n, p = 600) => `${p} ${n}px Cinzel, Georgia, serif`, co = (n, p = 500) => `${p} ${n}px Inter, "Segoe UI", sans-serif`;
function rond(g, x, y, l, h, r = 8) { g.beginPath(); g.moveTo(x + r, y); g.arcTo(x + l, y, x + l, y + h, r); g.arcTo(x + l, y + h, x, y + h, r); g.arcTo(x, y + h, x, y, r); g.arcTo(x, y, x + l, y, r); g.closePath(); }
function boiteT(g, x, y, l, h, o = {}) { rond(g, x, y, l, h, o.r === undefined ? 8 : o.r); g.fillStyle = o.fond || C_.fond; g.fill(); if (o.bord !== null) { g.strokeStyle = o.bord || C_.bord; g.lineWidth = o.ep || 2; g.stroke(); } }
function texte(g, s, x, y, o = {}) { g.font = o.f || co(36); g.fillStyle = o.c || C_.encre; g.textAlign = o.a || 'left'; g.textBaseline = o.b || 'alphabetic'; g.fillText(s, x, y); return g.measureText(s).width; }
function losange(g, x, y, r, c = C_.or) { g.fillStyle = c; g.beginPath(); g.moveTo(x, y - r); g.lineTo(x + r, y); g.lineTo(x, y + r); g.lineTo(x - r, y); g.fill(); }

/* Bandeau du bas : un titre et une phrase courte. */
function bandeau(g, titre, phrase, k) {
  if (k <= 0) return; g.save(); g.globalAlpha = k; g.translate((1 - k) * -40, 0);
  g.font = ti(58); const a = g.measureText(titre).width; g.font = co(38); const b = phrase ? g.measureText(phrase).width : 0, l = Math.max(a, b) + 84, h = phrase ? 164 : 104, x = 72, y = 1080 - 64 - h;
  boiteT(g, x, y, l, h); g.fillStyle = C_.or; g.fillRect(x, y + 8, 6, h - 16); losange(g, x + l, y, 9); losange(g, x + l, y + h, 9);
  texte(g, titre, x + 40, y + 72, { f: ti(58) }); if (phrase) texte(g, phrase, x + 41, y + 130, { f: co(38), c: '#d5d9ec' }); g.restore();
}
function onglet(g, s, k) {
  if (k <= 0) return; g.save(); g.globalAlpha = k; g.font = co(34, 600); const l = g.measureText(s).width + 74; boiteT(g, 72, 52, l, 62, { fond: 'rgba(11,10,28,.82)' }); losange(g, 100, 83, 10, C_.ambre); texte(g, s, 124, 95, { f: co(34, 600), c: '#ffe3b0' }); g.restore();
}
function badge(g, s, k = 1) { if (k <= 0) return; g.save(); g.globalAlpha = k; g.font = co(52, 700); const l = g.measureText(s).width + 56; boiteT(g, 1848 - l, 48, l, 80, { bord: C_.or, fond: 'rgba(11,10,28,.9)' }); texte(g, s, 1848 - l / 2, 107, { f: co(52, 700), a: 'center', c: C_.or }); g.restore(); }
function mention(g, k) { if (k <= 0) return; g.save(); g.globalAlpha = k; g.font = co(34); const s = 'Maquette 3D, le jeu final sera différent', l = g.measureText(s).width + 48; boiteT(g, 960 - l / 2, 984, l, 60, { fond: 'rgba(7,7,19,.72)', bord: null }); texte(g, s, 960, 1026, { f: co(34), a: 'center', c: '#c9cde0' }); g.restore(); }
/* Étiquette accrochée à un point de la scène. */
function etiquette(g, s, x, y, k, coul) {
  if (k <= 0) return; g.save(); g.globalAlpha = k; g.font = co(34, 600); const l = g.measureText(s).width + 40, X = borne(x, l / 2 + 40, 1880 - l / 2), Y = borne(y - 34, 200, 1000);
  g.strokeStyle = coul || '#fff'; g.lineWidth = 3; g.beginPath(); g.moveTo(X, Y); g.lineTo(x, y); g.stroke(); boiteT(g, X - l / 2, Y - 54, l, 54, { bord: coul || C_.bord, fond: 'rgba(11,10,28,.9)' }); texte(g, s, X, Y - 15, { f: co(34, 600), a: 'center' }); g.restore();
}
/* Fenêtre du mod : fond sombre, titre Cinzel, filet doré, coins en losange. */
function fenetre(g, x, y, l, h, titre, k = 1, o = {}) {
  g.globalAlpha = k; const d = (1 - k) * 30; g.translate(0, d); boiteT(g, x, y, l, h, { fond: 'rgba(13,17,30,.95)', bord: '#3a3e5c' }); for (const [a, b] of [[x, y], [x + l, y], [x, y + h], [x + l, y + h]]) losange(g, a, b, 10);
  if (titre) { texte(g, titre, x + 40, y + 66, { f: ti(o.t || 44) }); g.fillStyle = '#c9850a'; g.fillRect(x + 36, y + 90, l - 72, 3); losange(g, x + l / 2, y + 91, 8); }
}
const dansFen = (g, x, y, l, h, titre, k, f, o) => { if (k <= 0) return; g.save(); fenetre(g, x, y, l, h, titre, k, o); f(x, y); g.restore(); };
const vaEtVient = (t, a, b, d = .3) => sort(entre(t, a, a + d)) * (1 - doux(entre(t, b - d, b)));
function caseO(g, id, n, x, y, s = 96, o = {}) {                    // case d'inventaire
  boiteT(g, x, y, s, s, { fond: o.fond || '#1b1f33', bord: o.bord || '#3a3e5c', r: 6, ep: o.ep || 2 }); if (id) icone(g, id, x + s * .14, y + s * (n !== undefined ? .06 : .14), s * .72, o.alpha === undefined ? 1 : o.alpha);
  if (n !== undefined && n !== null) { g.save(); g.lineWidth = 7; g.strokeStyle = '#0a0b16'; g.lineJoin = 'round'; g.font = co(o.pn || 34, 700); g.textAlign = 'right'; g.textBaseline = 'alphabetic'; g.strokeText(n, x + s - 7, y + s - 9); g.fillStyle = o.cn || '#fff'; g.fillText(n, x + s - 7, y + s - 9); g.restore(); }
}
function curseur(g, x, y, clic = 0) { g.save(); g.translate(x, y); if (clic > 0 && clic < 1) { g.strokeStyle = C_.or; g.lineWidth = 5; g.globalAlpha *= 1 - clic; g.beginPath(); g.arc(0, 0, 12 + clic * 44, 0, TAU); g.stroke(); g.globalAlpha = 1; } g.fillStyle = '#fff'; g.strokeStyle = '#0a0b16'; g.lineWidth = 4; g.beginPath(); g.moveTo(0, 0); g.lineTo(0, 44); g.lineTo(11, 34); g.lineTo(19, 52); g.lineTo(28, 48); g.lineTo(20, 31); g.lineTo(34, 30); g.closePath(); g.stroke(); g.fill(); g.restore(); }
function bouton(g, s, x, y, l, h, c = C_.vert, plein = 0) { boiteT(g, x, y, l, h, { fond: plein ? c : '#181c30', bord: c, r: 6, ep: 3 }); texte(g, s, x + l / 2, y + h / 2 + 13, { f: co(36, 600), a: 'center', c: plein ? '#08110c' : C_.encre }); }
function coche(g, x, y, s, c = C_.vert) { g.strokeStyle = c; g.lineWidth = s * .2; g.lineCap = 'round'; g.beginPath(); g.moveTo(x, y + s * .5); g.lineTo(x + s * .35, y + s * .85); g.lineTo(x + s, y + s * .1); g.stroke(); }
function jauge(g, x, y, l, h, k, c) { boiteT(g, x, y, l, h, { fond: '#0c0f1d', r: h / 2 }); if (k > .02) { rond(g, x + 3, y + 3, Math.max(h - 6, (l - 6) * k), h - 6, (h - 6) / 2); g.fillStyle = c; g.fill(); } }
function toast(g, s, id, k) { if (k <= 0) return; g.save(); g.translate(0, (1 - k) * -120); g.font = co(38, 600); const l = g.measureText(s).width + 150; boiteT(g, 960 - l / 2, 48, l, 96, { bord: C_.or }); icone(g, id, 960 - l / 2 + 26, 64, 64); texte(g, s, 960 - l / 2 + 112, 109, { f: co(38, 600) }); g.restore(); }

/* Plan vu de dessus, dessiné d'après les vraies positions des robots d'un plateau. */
function planVue(g, P, t, x, y, l, h, b) {                          // b : [x0, z0, x1, z1] en blocs
  const e = Math.min(l / (b[2] - b[0]), h / (b[3] - b[1])), X = v => x + (v - b[0]) * e, Z = v => y + (v - b[1]) * e; const vu = new Set();
  g.fillStyle = '#0a0e1c'; g.fillRect(x, y, l, h); g.save(); g.beginPath(); g.rect(x, y, l, h); g.clip();
  for (const k of P.voie) { const [a, , c] = k.split(',').map(Number); g.fillStyle = '#5b6488'; g.fillRect(X(a - .5), Z(c - .5), e + 1, e + 1); g.fillStyle = '#8f99c4'; g.fillRect(X(a) - e * .1, Z(c) - e * .1, e * .2, e * .2); }
  for (const [k, q] of P.occ) { const [a, , c] = k.split(',').map(Number), m = a + ',' + c; if (vu.has(m)) continue; vu.add(m); g.fillStyle = q === 'rack' ? '#c9850a' : '#7c5cf0'; g.fillRect(X(a - .44), Z(c - .44), e * .88, e * .88); g.fillStyle = q === 'rack' ? '#fbc95a' : '#b9a2ff'; g.fillRect(X(a - .44), Z(c - .44), e * .88, e * .14); }
  for (const r of P.robots) { const p = r.pos(t); g.fillStyle = '#05060d'; g.beginPath(); g.arc(X(p[0]), Z(p[2]), e * .56, 0, TAU); g.fill(); g.fillStyle = '#' + r.mc.color.getHexString(); g.beginPath(); g.arc(X(p[0]), Z(p[2]), e * .42, 0, TAU); g.fill(); } g.restore();
}
