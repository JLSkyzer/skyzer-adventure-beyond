'use strict';
/* L'Entrepôt, le film. Outils communs : maths, textures dessinées à la main, icônes d'objets.
   Aucune image extérieure : tout est peint ici, pixel par pixel. */

const TAU = Math.PI * 2;
// Lacets (rotation.y) des quatre directions. L'avant d'un robot est +x quand son lacet vaut 0.
const DIR = { e: 0, n: Math.PI / 2, o: Math.PI, s: -Math.PI / 2 };
const VERS = { e: [1, 0], n: [0, -1], o: [-1, 0], s: [0, 1] };

const borne = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v));
const mel = (a, b, k) => a + (b - a) * k;
const doux = k => { k = borne(k); return k * k * (3 - 2 * k); };
const sort = k => 1 - Math.pow(1 - borne(k), 3);          // départ vif, arrivée douce
const entre = (t, a, b) => borne((t - a) / (b - a));      // 0 avant a, 1 après b
const rebond = k => { k = borne(k); return 1 + 2.2 * Math.pow(k - 1, 3) + 1.2 * Math.pow(k - 1, 2); };
const ecartAngle = (a, b) => ((b - a + Math.PI) % TAU + TAU) % TAU - Math.PI;
const hasard = (g = 7) => () => (g = (g * 16807) % 2147483647) / 2147483647;
const nombre = n => Math.round(n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ' ');

/* ---------- Textures ---------- */
function toile(l, h, f) {
  const c = document.createElement('canvas'); c.width = l; c.height = h;
  const g = c.getContext('2d'); g.imageSmoothingEnabled = false; if (f) f(g, l, h); return c;
}
function texture(c, lisse) {
  if (!lisse && c.width < 128) { const k = Math.ceil(128 / c.width), d = c; c = toile(d.width * k, d.height * k, g => g.drawImage(d, 0, 0, d.width * k, d.height * k)); }   // agrandi net, pour des pixels francs de près
  const t = new THREE.CanvasTexture(c);
  t.magFilter = lisse ? THREE.LinearFilter : THREE.NearestFilter;
  t.minFilter = THREE.LinearMipmapLinearFilter; t.anisotropy = 8; return t;
}
const tx = (l, h, f, lisse) => texture(toile(l, h, f), lisse);

/* ---------- Icônes 12 × 12 ---------- */
const SPR = {
  lingot: `............|............|............|......aaaa..|....aabbbba.|..aabbbbbca.|.abbbbbccda.|.abbbccddda.|.accccddda..|.adddddaa...|..aaaaa.....|............`,
  gemme: `............|............|..aaaaaaaa..|.abbcccccda.|abbcccccddda|.abcccccdda.|..abccccda..|...abccda...|....abda....|.....aa.....|............|............`,
  hexa: `....aaaa....|...abbcca...|..abbcccda..|..abbcccda..|..abbcccda..|..abbcccda..|..abbcccda..|..abbcccda..|..abccccda..|...abccda...|....aaaa....|............`,
  pomme: `......gg....|.....tgg....|.....t......|..aaa.aaa...|.abbbabcca..|.abbbccccda.|.abbcccccda.|.abcccccdda.|..acccccda..|..acccddda..|...aa.aaa...|............`,
  pain: `............|............|.......aaa..|.....aabbba.|....abbcbca.|...abcbbcca.|..abbbcccda.|.abcbbccda..|.abbcccda...|.acccdda....|..aaaaa.....|............`,
  epee: `.........aaa|........abba|.......abbca|......abbca.|.....abbca..|.a..abbca...|.gaabbca....|..ggcca.....|..hgga......|.h..gg......|hh....g.....|h...........`,
  pioche: `...aaaaa....|..abbbbba...|...aaabbbta.|......atbba.|.....ht.abba|....ht..abba|...ht...abba|..ht....abba|.ht......aa.|ht..........|h...........|............`,
  casque: `............|............|..aaaaaaaa..|.abbbbbbbca.|.abbcccccca.|.abcccccdda.|.abccddddda.|.abca..adda.|.aba....ada.|.aaa....aaa.|............|............`,
  livre: `............|.aaaaaaaaa..|.abbbbbbbba.|.abggggbbca.|.abgeegbbca.|.abggggbbca.|.abbbbbbbca.|.abbbbbbcca.|.appppppppa.|.awwwwwwwwa.|..aaaaaaaa..|............`,
  charbon: `............|............|....aaaaa...|...abcbbba..|..abbbbbcba.|.abcbbdbbba.|.abbbbbbdba.|.abdbbcbbba.|..abbbbdba..|...aabbaa...|.....aa.....|............`,
  poudre: `............|............|............|.....bb.....|....bccb....|...bccdcb...|..bcdccccb..|.bccccdcccb.|bccdccccdccb|.bbbbbbbbbb.|............|............`,
  pepite: `............|............|............|.....aaa....|....abbca...|...abbccda..|...abccdda..|....acdda...|.....aaa....|............|............|............`,
  fleur: `....pp......|...pppp.pp..|..ppyyppppp.|..ppyypppp..|...pppp.p...|....pp......|.....v......|..vv.v......|...vvv.vv...|.....vvv....|.....v......|.....v......`,
  fiole: `............|....aaaa....|....abba....|.....aa.....|....abba....|...abbbba...|..abccccba..|.abccccecca.|.acccecccda.|.accccccdda.|..accccdda..|...aaaaaa...`,
  engrenage: `....abba....|.aa.abba.aa.|.abbbbbbbba.|..abbccbba..|aabbc..cbbaa|bbbc....cbbb|bbbc....cbbb|aabbc..cbbaa|..abbccbba..|.abbbbbbbba.|.aa.abba.aa.|....abba....`,
  circuit: `............|.aaaaaaaaaa.|.agggggggga.|.agyyggrgga.|.aggyggrgga.|.aggykkkgga.|.agyykkkyya.|.aggykkkgga.|.agrggyggga.|.agrggyygga.|.aaaaaaaaaa.|............`,
  carte: `............|.aaaaaaaaaa.|.abbbbbbbba.|.abccbbbbba.|.abccbdddba.|.abbbbbbbba.|.abddddddba.|.abbbbbbbba.|.abddddbbba.|.abbbbbbbba.|.aaaaaaaaaa.|............`,
  puce: `............|..a..a..a...|.aaaaaaaaaa.|.abbbbbbbba.|aabccccccbaa|.abcddddcba.|.abcddddcba.|aabccccccbaa|.abbbbbbbba.|.aaaaaaaaaa.|..a..a..a...|............`,
  goutte: `.....aa.....|.....aa.....|....abba....|....abba....|...abbbca...|..abbbbcca..|..abwbccca..|.abwbbcccda.|.abbbbcccda.|..abbcccda..|...aaddaa...|.....aa.....`,
};
const pal = (a, b, c, d, x) => ({ a, b, c, d, ...x });
/* id : [dessin, palette, nom affiché] ; les blocs sont dans TEXBLOC */
const OBJ = {
  fer: ['lingot', pal('#5d636e', '#ffffff', '#d5dae3', '#a2a9b6'), 'Lingot de fer'],
  or: ['lingot', pal('#7a4b08', '#fff3a0', '#fbc531', '#d18a12'), "Lingot d'or"],
  cuivre: ['lingot', pal('#6b3219', '#ffc29a', '#e08655', '#b35a34'), 'Lingot de cuivre'],
  netherite: ['lingot', pal('#1d171c', '#8b7a86', '#5a4a55', '#3b3038'), 'Lingot de netherite'],
  terrasteel: ['lingot', pal('#14532d', '#c9ffb8', '#5ddf5b', '#2a9a3c'), 'Terrasteel'],
  atomique: ['lingot', pal('#7c2d12', '#ffe1a8', '#fb923c', '#d9560f'), 'Alliage atomique'],
  calorite: ['lingot', pal('#5b1020', '#ffb3a6', '#e0503f', '#a82a38'), 'Calorite'],
  fusionite: ['lingot', pal('#3b0f7a', '#f0d9ff', '#b36bff', '#38bdf8'), 'Fusionite raffinée'],
  diamant: ['gemme', pal('#0f5f66', '#e2fffd', '#5fe3e0', '#2aa6ad'), 'Diamant'],
  emeraude: ['hexa', pal('#0b5a30', '#c4ffd9', '#2fd07a', '#17964f'), 'Émeraude'],
  pomme: ['pomme', pal('#6b1210', '#ff9a86', '#e5382d', '#a81f1c', { g: '#4cc04a', t: '#6b4422' }), 'Pomme'],
  pain: ['pain', pal('#6b4015', '#f2c474', '#d7953d', '#a86a25'), 'Pain'],
  epee: ['epee', pal('#0f5f66', '#d8fffd', '#5fe3e0', '#2aa6ad', { g: '#8a5a2b', h: '#5f3a19' }), 'Épée'],
  epeefer: ['epee', pal('#5d636e', '#ffffff', '#c6ccd6', '#a2a9b6', { g: '#8a5a2b', h: '#5f3a19' }), 'Épée de fer'],
  pioche: ['pioche', pal('#0f5f66', '#5fe3e0', '#5fe3e0', '#2aa6ad', { h: '#5f3a19', t: '#8a5a2b' }), 'Pioche'],
  pioched: ['pioche', pal('#7a4b08', '#fbc531', '#fbc531', '#d18a12', { h: '#5f3a19', t: '#8a5a2b' }), "Pioche d'or"],
  casque: ['casque', pal('#5d636e', '#ffffff', '#d5dae3', '#a2a9b6'), 'Casque'],
  casqued: ['casque', pal('#0f5f66', '#d8fffd', '#5fe3e0', '#2aa6ad'), 'Casque de diamant'],
  livre: ['livre', pal('#3b0f5a', '#a855f7', '#7a35c4', '#5b21a6', { g: '#fbbf24', e: '#fff3a0', p: '#3b0f5a', w: '#f3ead2' }), 'Livre enchanté'],
  livreb: ['livre', pal('#0b3a5a', '#38bdf8', '#1f83b8', '#155e86', { g: '#fbbf24', e: '#fff3a0', p: '#0b3a5a', w: '#f3ead2' }), 'Livre enchanté'],
  charbon: ['charbon', pal('#0c0d12', '#363a46', '#5e6474', '#20232c'), 'Charbon'],
  redstone: ['poudre', pal('', '#7a0c0c', '#e0261c', '#ff6a55'), 'Redstone'],
  lapis: ['poudre', pal('', '#142a7a', '#3d6fe0', '#8fb2ff'), 'Lapis'],
  sucre: ['poudre', pal('', '#a9afc0', '#eef0fa', '#ffffff'), 'Sucre'],
  pepite: ['pepite', pal('#5d636e', '#ffffff', '#d5dae3', '#a2a9b6'), 'Pépite de fer'],
  fleur: ['fleur', { p: '#f06bd0', y: '#ffe066', v: '#3fa34d' }, 'Fleur mystique'],
  fleurb: ['fleur', { p: '#5bb8ff', y: '#fff3a0', v: '#3fa34d' }, 'Fleur mystique'],
  fiole: ['fiole', pal('#4b2a7a', '#d9c5ff', '#a26bf0', '#7038c8', { e: '#ffffff' }), 'Fiole de mana'],
  fioler: ['fiole', pal('#6b1210', '#ffd0c5', '#ef5b4c', '#b32a24', { e: '#ffffff' }), 'Fiole'],
  engrenage: ['engrenage', pal('#6b3d08', '#f0b13a', '#b8751a', '#8a5210'), 'Engrenage'],
  engrenagef: ['engrenage', pal('#4b515c', '#c6ccd6', '#8d93a3', '#6a707e'), 'Engrenage de fer'],
  circuit: ['circuit', pal('#123b24', '', '', '', { g: '#1d8f4e', y: '#fbc531', r: '#ff6a55', k: '#11131f' }), 'Circuit'],
  carte: ['carte', pal('#8a5210', '#f7e7bd', '#fb923c', '#a98a55'), 'Carte de recette'],
  puce: ['puce', pal('#c9850a', '#1b2a4a', '#0f1830', '#38bdf8'), 'Puce'],
  puceb: ['puce', pal('#c9850a', '#1b2a4a', '#0f1830', '#fb923c'), 'Puce'],
  pucec: ['puce', pal('#c9850a', '#1b2a4a', '#0f1830', '#34d399'), 'Puce'],
  goutte: ['goutte', pal('#123a8a', '#6fb1ff', '#3d7fe8', '#2a5cc0', { w: '#ffffff' }), 'Eau'],
};
for (const [k, s] of Object.entries(SPR)) { const r = s.split('|'); if (r.length !== 12 || r.some(l => l.length !== 12)) throw Error('icône mal dessinée : ' + k); }

/* Textures de blocs 16 × 16. alea fixe : même dessin à chaque rendu. */
function bruit(g, base, tons, n = 70, l = 2, graine = 11) {
  const r = hasard(graine); g.fillStyle = base; g.fillRect(0, 0, 16, 16);
  for (let i = 0; i < n; i++) { g.fillStyle = tons[r() * tons.length | 0]; g.fillRect(r() * 16 | 0, r() * 16 | 0, 1 + (r() * l | 0), 1); }
}
const TEXBLOC = {
  pierre: g => bruit(g, '#8a8d98', ['#7a7d88', '#999ca7', '#717480', '#a4a7b1'], 80, 4),
  terre: g => bruit(g, '#8a5f3c', ['#74502f', '#a07349', '#66452a'], 80),
  herbe: g => bruit(g, '#5aa84a', ['#4b9640', '#6bbb58', '#458a3a'], 90),
  sable: g => bruit(g, '#e8d9a0', ['#dccb8c', '#f3e7b8', '#d3c080'], 60),
  sablerouge: g => bruit(g, '#c9693a', ['#b55a2f', '#d97c4b', '#a64f29'], 80, 3),
  brique: g => { g.fillStyle = '#b9b3a8'; g.fillRect(0, 0, 16, 16); for (let y = 0; y < 4; y++) for (let x = -1; x < 3; x++) { g.fillStyle = (x + y) % 2 ? '#a8503c' : '#96432f'; g.fillRect(x * 8 + (y % 2) * 4, y * 4, 7, 3); } },
  buche: g => { bruit(g, '#6b4a2a', ['#5a3d22', '#7d5834', '#4e341c'], 0); for (let x = 0; x < 16; x += 2) { g.fillStyle = x % 4 ? '#7d5834' : '#553920'; g.fillRect(x, 0, 1, 16); } g.fillStyle = '#4e341c'; g.fillRect(3, 4, 1, 5); g.fillRect(10, 8, 1, 6); },
  buchet: g => { g.fillStyle = '#6b4a2a'; g.fillRect(0, 0, 16, 16); for (const [i, c] of [[1, '#d9b077'], [3, '#b98a50'], [4, '#d9b077'], [6, '#b98a50'], [7, '#d9b077']]) { g.fillStyle = c; g.fillRect(i, i, 16 - 2 * i, 16 - 2 * i); } },
  planche: g => { for (let y = 0; y < 4; y++) { g.fillStyle = y % 2 ? '#c89a5c' : '#bd8e50'; g.fillRect(0, y * 4, 16, 3); g.fillStyle = '#8a6334'; g.fillRect(0, y * 4 + 3, 16, 1); g.fillRect(y % 2 ? 4 : 11, y * 4, 1, 3); } },
  verre: g => { g.clearRect(0, 0, 16, 16); g.fillStyle = 'rgba(190,232,255,.30)'; g.fillRect(0, 0, 16, 16); g.fillStyle = '#e6f8ff'; g.fillRect(0, 0, 16, 1); g.fillRect(0, 15, 16, 1); g.fillRect(0, 0, 1, 16); g.fillRect(15, 0, 1, 16); for (const [x, y, n] of [[3, 7, 5], [5, 9, 5], [10, 12, 2]]) for (let i = 0; i < n; i++) g.fillRect(x + i, y - i, 1, 1); },
  minfer: g => { TEXBLOC.pierre(g); minerai(g, '#e2b79a', '#c48f6d'); },
  minor: g => { TEXBLOC.pierre(g); minerai(g, '#ffe066', '#e0a81c'); },
  mindia: g => { TEXBLOC.pierre(g); minerai(g, '#9ffaf6', '#3cc7c6'); },
  minred: g => { TEXBLOC.pierre(g); minerai(g, '#ff6a55', '#c01c14'); },
  blocfer: g => metal(g, '#e4e8ee', '#ffffff', '#b4bac5'),
  blocor: g => metal(g, '#fbc531', '#fff0a0', '#cf8f12'),
  biblio: g => { TEXBLOC.planche(g); for (let l = 0; l < 2; l++) { g.fillStyle = '#4e341c'; g.fillRect(1, 1 + l * 8, 14, 6); ['#a83c32', '#3d6fe0', '#2f8f4e', '#c9a227', '#7a35c4', '#a83c32', '#1f83b8'].forEach((c, i) => { g.fillStyle = c; const h = 4 + ((i * 3 + l) % 3); g.fillRect(1 + i * 2, 7 + l * 8 - h, 2, h); g.fillStyle = '#ffffff44'; g.fillRect(1 + i * 2, 7 + l * 8 - h, 1, h); }); } },
  machine: g => { metal(g, '#6b7488', '#8d97ad', '#464d5e'); g.fillStyle = '#34d399'; g.fillRect(5, 5, 6, 2); g.fillStyle = '#2a2f3d'; g.fillRect(4, 9, 8, 3); },
};
function minerai(g, a, b) { for (const [x, y] of [[3, 3], [10, 2], [6, 8], [12, 9], [3, 12], [9, 13]]) { g.fillStyle = b; g.fillRect(x - 1, y, 3, 2); g.fillStyle = a; g.fillRect(x, y - 1, 2, 2); } }
function metal(g, m, c, s) { g.fillStyle = m; g.fillRect(0, 0, 16, 16); g.fillStyle = c; g.fillRect(0, 0, 16, 1); g.fillRect(0, 0, 1, 16); for (let y = 4; y < 15; y += 4) { g.fillStyle = s; g.fillRect(1, y, 14, 1); } g.fillStyle = s; g.fillRect(0, 15, 16, 1); g.fillRect(15, 0, 1, 16); }
const NOMBLOC = { pierre: 'Pierre', terre: 'Terre', sable: 'Sable', buche: 'Bûche', planche: 'Planches', verre: 'Verre', minfer: 'Minerai de fer', minor: "Minerai d'or", mindia: 'Minerai de diamant', minred: 'Minerai de redstone', blocfer: 'Bloc de fer', blocor: "Bloc d'or", machine: 'Machine', biblio: 'Bibliothèque', brique: 'Briques', sablerouge: 'Sable rouge' };
const nomObjet = id => OBJ[id] ? OBJ[id][2] : NOMBLOC[id] || id;

const _bloc = {}, _spr = {};
const imgBloc = id => _bloc[id] || (_bloc[id] = toile(16, 16, TEXBLOC[id]));
function imgSprite(id) {
  if (_spr[id]) return _spr[id];
  const [d, p] = OBJ[id], r = SPR[d].split('|');
  return _spr[id] = toile(12, 12, g => r.forEach((l, y) => [...l].forEach((c, x) => { if (c !== '.' && p[c]) { g.fillStyle = p[c]; g.fillRect(x, y, 1, 1); } })));
}
/* Icône d'inventaire : objet plat, ou bloc vu en trois faces. */
function icone(g, id, x, y, s, alpha = 1) {
  g.save(); g.globalAlpha *= alpha; g.imageSmoothingEnabled = false;
  if (OBJ[id]) g.drawImage(imgSprite(id), x, y, s, s);
  else {
    const im = imgBloc(id), ha = imgBloc(id === 'buche' ? 'buchet' : id), w = s * .45, q = w / 2, h = s * .5, cx = x + s / 2, cy = y + s * .02;
    const f = (i, a, b, c, d, e, k, o) => { g.save(); g.transform(a / 16, b / 16, c / 16, d / 16, e, k); g.drawImage(i, 0, 0); if (o) { g.globalCompositeOperation = 'source-atop'; g.fillStyle = `rgba(8,8,30,${o})`; g.fillRect(0, 0, 16, 16); } g.restore(); };
    f(ha, w, q, -w, q, cx, cy, 0);
    if (id === 'verre') { f(im, w, q, 0, h, cx - w, cy + q, 0); f(im, w, -q, 0, h, cx, cy + 2 * q, 0); }
    else { f(im, w, q, 0, h, cx - w, cy + q, .22); f(im, w, -q, 0, h, cx, cy + 2 * q, .42); }
  }
  g.restore();
}

/* Chiffres en 3 × 5, pour les façades. */
const CHIF = { 0: '111101101101111', 1: '010110010010111', 2: '111001111100111', 3: '111001111001111', 4: '101101111001001', 5: '111100111001111', 6: '111100111101111', 7: '111001001010010', 8: '111101111101111', 9: '111101111001111', k: '101110100110101', ',': '000000000010100', ' ': null };
function chiffres(g, s, cx, y, p, coul = '#eef0fa') {
  const larg = [...s].reduce((a, c) => a + (c === ' ' ? 2 : 4), -1) * p; let x = Math.round(cx - larg / 2);
  for (const c of s) {
    if (c !== ' ') { const m = CHIF[c]; for (const [d, k] of [[p * .5, '#05060d'], [0, coul]]) { g.fillStyle = k; for (let i = 0; i < 15; i++) if (m[i] === '1') g.fillRect(x + (i % 3) * p + d, y + (i / 3 | 0) * p + d, p, p); } }
    x += (c === ' ' ? 2 : 4) * p;
  }
}
const court = n => n < 10000 ? nombre(n) : n < 100000 ? (Math.floor(n / 100) / 10).toString().replace('.', ',') + 'k' : Math.floor(n / 1000) + 'k';

/* ---------- Objets en volume ---------- */
const M = {};                                                       // matériaux partagés
const lam = o => new THREE.MeshLambertMaterial(o), uni = c => lam({ color: c }), lum = c => new THREE.MeshBasicMaterial({ color: c });
const pho = (c, s = 40, k = 0x666666) => new THREE.MeshPhongMaterial({ color: c, shininess: s, specular: k });
const _mlum = {}; const mlum = c => _mlum[c] || (_mlum[c] = lum(c));
const _geo = {};
function geoSprite(id) {                                            // un petit cube par pixel, faces cachées retirées
  if (_geo[id]) return _geo[id];
  const [d, p] = OBJ[id], r = SPR[d].split('|'), P = [], C = [], Nn = [], u = 1 / 12, e = u * .75, col = new THREE.Color();
  const q = (x, y) => y >= 0 && y < 12 && x >= 0 && x < 12 && r[y][x] !== '.' && p[r[y][x]];
  const face = (a, b, c, f, n) => { for (const v of [a, b, c, a, c, f]) { P.push(...v); Nn.push(...n); C.push(col.r, col.g, col.b); } };
  for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) {
    const c = q(x, y); if (!c) continue; col.set(c);
    const x0 = x * u - .5, x1 = x0 + u, y1 = .5 - y * u, y0 = y1 - u;
    face([x0, y0, e], [x1, y0, e], [x1, y1, e], [x0, y1, e], [0, 0, 1]); face([x1, y0, -e], [x0, y0, -e], [x0, y1, -e], [x1, y1, -e], [0, 0, -1]);
    if (!q(x - 1, y)) face([x0, y0, -e], [x0, y0, e], [x0, y1, e], [x0, y1, -e], [-1, 0, 0]);
    if (!q(x + 1, y)) face([x1, y0, e], [x1, y0, -e], [x1, y1, -e], [x1, y1, e], [1, 0, 0]);
    if (!q(x, y - 1)) face([x0, y1, e], [x1, y1, e], [x1, y1, -e], [x0, y1, -e], [0, 1, 0]);
    if (!q(x, y + 1)) face([x0, y0, -e], [x1, y0, -e], [x1, y0, e], [x0, y0, e], [0, -1, 0]);
  }
  const g = new THREE.BufferGeometry(); for (const [n, a] of [['position', P], ['normal', Nn], ['color', C]]) g.setAttribute(n, new THREE.Float32BufferAttribute(a, 3));
  g.partage = true; return _geo[id] = g;
}
const _mb = {};
function matBloc(id) { return _mb[id] || (_mb[id] = lam({ map: texture(imgBloc(id)), transparent: id === 'verre', depthWrite: id !== 'verre' })); }
const matsBloc = id => id === 'buche' ? ['buche', 'buche', 'buchet', 'buchet', 'buche', 'buche'].map(matBloc) : matBloc(id);
const BOITE = new THREE.BoxGeometry(1, 1, 1); BOITE.partage = true;
const CYL = new THREE.CylinderGeometry(1, 1, 1, 16); CYL.partage = true;
/* Un objet en 3D, de « taille » bloc. Les blocs sont un peu plus petits que les objets plats. */
function objet3D(id, taille = .24) {
  const plat = !!OBJ[id], o = new THREE.Mesh(plat ? geoSprite(id) : BOITE, plat ? M.voxel : matsBloc(id));
  o.scale.setScalar(plat ? taille * 1.15 : taille * .92); o.castShadow = id !== 'verre'; o.receiveShadow = true; return o;
}

/* ---------- Paliers des racks ---------- */
const PALIER = [
  // nom, matière, objet du kit, piles par rack, couleur, reflet, ombre
  ['Normal', 'Le premier rack', 'fer', 32, '#8d93a3', '#b9bfce', '#5f6575'],
  ['Cuivre', 'Lingot de cuivre', 'cuivre', 64, '#d98254', '#ffb48a', '#94502e'],
  ['Fer', 'Lingot de fer', 'fer', 96, '#dfe3ea', '#ffffff', '#9aa1af'],
  ['Or', "Lingot d'or", 'or', 128, '#fbc531', '#fff0a0', '#b57a10'],
  ['Diamant', 'Diamant', 'diamant', 192, '#5fe3e0', '#d8fffd', '#2a9a9e'],
  ['Netherite', 'Lingot de netherite', 'netherite', 256, '#5d4c58', '#8b7a86', '#33282f'],
  ['Émeraude', 'Émeraude', 'emeraude', 384, '#2fd07a', '#b4ffd2', '#148a48'],
  ['Sève', 'Terrasteel, Botania', 'terrasteel', 768, '#4fdc52', '#d5ffc4', '#1d7a2f'],
  ['Engrenage', 'Alliage atomique, Mekanism', 'atomique', 1536, '#fb923c', '#ffe1a8', '#a8430c'],
  ['Étoiles', 'Calorite, Ad Astra', 'calorite', 3072, '#e0503f', '#ffb3a6', '#8c1f2c'],
  ['Fusion', 'Fusionite raffinée', 'fusionite', 6144, '#a855f7', '#e9c8ff', '#38bdf8'],
];
/* Façade d'un rack. cases : [{id, n, serre}] ou null. led : [données, rail]. */
function dessineFacade(g, L, pa, cases, o = {}) {
  const u = L / 32, [, , , , c, r, s] = PALIER[pa], R = (x, y, w, h, k) => { g.fillStyle = k; g.fillRect(x * u, y * u, w * u, h * u); };
  R(0, 0, 32, 32, c); R(0, 0, 32, .7, r); R(0, 0, .7, 32, r); R(0, 31.3, 32, .7, s); R(31.3, 0, .7, 32, s);
  if (pa >= 7) { for (const [x, y] of [[0, 0], [28, 0], [0, 28], [28, 28]]) { R(x, y, 4, 4, s); R(x + 1, y + 1, 2, 2, r); } R(14, 0, 4, 2, r); R(14, 30, 4, 2, r); }
  R(2, 2, 28, 28, '#11131f');
  for (let q = 0; q < 4; q++) {
    const x = 3 + (q % 2) * 14, y = 3 + (q >> 1) * 14, k = cases[q];
    R(x, y, 12, 12, '#262b40'); R(x, y, 12, .5, '#161a29'); R(x, y, .5, 12, '#161a29');
    if (k && k.id) {
      if (k.eclat) { g.fillStyle = `rgba(251,191,36,${.65 * k.eclat})`; g.fillRect(x * u, y * u, 12 * u, 12 * u); }
      icone(g, k.id, (x + 2) * u, (y + .4) * u, 8 * u, k.n > 0 ? 1 : .35);
      chiffres(g, court(k.n), (x + 6) * u, (y + 9.1) * u, u * .5, k.n > 0 ? '#ffffff' : '#a3a9c2');
      if (k.serre) { R(x + 9.2, y + 1.6, 2.4, 2.2, '#fbbf24'); R(x + 9.6, y + .5, .5, 1.3, '#fbbf24'); R(x + 10.7, y + .5, .5, 1.3, '#fbbf24'); R(x + 9.6, y + .4, 1.6, .5, '#fbbf24'); R(x + 10.2, y + 2.3, .5, .9, '#5b3a05'); }
    }
  }
  const led = o.led || [1, 1]; R(12.6, .55, 2.2, 1, led[0] ? '#34e0ff' : '#ff3b3b'); R(17.2, .55, 2.2, 1, led[1] ? '#34d399' : '#ff9b2f');
  if (o.eteint) { g.fillStyle = `rgba(6,6,18,${o.eteint})`; g.fillRect(0, 0, L, L); }
}
/* Familles d'objets, pour des murs de racks crédibles. */
const FAMILLE = {
  minerais: ['minfer', 'minor', 'mindia', 'minred', 'fer', 'or', 'cuivre', 'charbon', 'diamant', 'redstone', 'lapis', 'emeraude'],
  bois: ['buche', 'planche', 'pierre', 'sable', 'verre', 'brique', 'terre'],
  nourriture: ['pomme', 'pain', 'sucre', 'pomme', 'pain'],
  magie: ['fleur', 'fleurb', 'fiole', 'livre', 'terrasteel', 'fioler', 'livreb'],
  machines: ['engrenage', 'circuit', 'engrenagef', 'machine', 'atomique', 'redstone'],
};
FAMILLE.tout = [...FAMILLE.minerais, ...FAMILLE.bois, ...FAMILLE.nourriture, ...FAMILLE.magie, ...FAMILLE.machines];
