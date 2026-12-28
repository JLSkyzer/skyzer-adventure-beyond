/* Les scènes : chacune ne décrit que son contenu. Le cadre (colonne, scène, fiche, action) est posé par maquette.js. */
const G = { money: 12010 };
const fmt = n => n.toLocaleString('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const pr = n => `<span class="pr">${fmt(n)}<i class="ec"></i></span>`;
const big = n => n >= 1000 ? (n / 1000).toFixed(1).replace('.0', '').replace('.', ',') + 'k' : n;

/* ---- petites icônes 16 x 16 dessinées ici ; en jeu ce sont les vraies icônes des objets ---- */
const SHAPES = {
  ingot: ['................', '................', '................', '................', '.........1111...', '......11133331..', '...1113333333 1.'.replace(' ', '3'), '..13333333322241', '..14333322222441', '..14422222244441', '..1444422444411.', '...1444444411...', '....14441111....', '.....111........', '................', '................'],
  gem: ['................', '................', '.....111111.....', '....13322221....', '...1333222441...', '..133332224441..', '..133322222441..', '..132222224441..', '...1222224441...', '....12222441....', '.....122441.....', '......1441......', '.......11.......', '................', '................', '................'],
  dust: ['................', '................', '................', '................', '................', '.......3........', '......323..2....', '....3.2242......', '....23222232....', '...2322422222...', '..222242222242..', '..2422222422222.', '.22224222222422.', '................', '................', '................'],
  rod: ['................', '............11..', '...........1331.', '..........13321.', '.........13321..', '........13321...', '.......13321....', '......13321.....', '.....13321......', '....13321.......', '...13321........', '..13321.........', '..1321..........', '..111...........', '................', '................']
};
const PAL = { fer: ['#4b4f57', '#c9ced6', '#f4f6fa', '#8f97a3'], cuivre: ['#5c2a17', '#d0714a', '#f3a47e', '#9c4a2c'], or: ['#6b4708', '#f0b429', '#ffe58a', '#b87d12'],
  laiton: ['#5a4213', '#d3a24a', '#f4d58d', '#96702a'], diamant: ['#0f5560', '#45d6d6', '#b9fbf5', '#1f98a3'], redstone: ['#5b0808', '#d21c1c', '#ff6a5c', '#8b0f0f'], emeraude: ['#0c4d22', '#2fc45c', '#a2f5b8', '#178a3b'],
  lapis: ['#132a6b', '#2f57c9', '#7ea0ff', '#1d3b93'], charbon: ['#0c0d10', '#2f333b', '#5a616d', '#1a1c21'], baguette: ['#3d2811', '#8c6331', '#c0935a', '#5e4120'],
  planche: '#b58a52', pierre: '#8a8d93', buche: '#6f5230', verre: '#bfe3ee', sable: '#dccf9d', brique: '#9a5442', terre: '#7c5a3c', ardoise: '#4a4c54' };
const MADE = { fer: 'ingot', cuivre: 'ingot', or: 'ingot', laiton: 'ingot', diamant: 'gem', emeraude: 'gem', lapis: 'gem', charbon: 'gem', redstone: 'dust', baguette: 'rod' };
const cache = {};
function shade(hex, k) { const n = parseInt(hex.slice(1), 16); return `rgb(${[n >> 16, n >> 8 & 255, n & 255].map(v => Math.max(0, Math.min(255, v * k | 0))).join()})`; }
function draw(id) {
  if (cache[id]) return cache[id];
  const c = document.createElement('canvas'); c.width = c.height = 16; const x = c.getContext('2d'), p = PAL[id];
  if (MADE[id]) SHAPES[MADE[id]].forEach((l, j) => [...l].forEach((v, i) => { if (v > 0) { x.fillStyle = p[v - 1]; x.fillRect(i, j, 1, 1); } }));
  else for (let j = 0; j < 16; j++) for (let i = 0; i < 16; i++) {
    const u = i - 7.5, top = Math.abs(u) / 2 + Math.abs(j - 4) <= 4, side = j > 4 + (4 - Math.abs(u) / 2) - .1 && j < 12 + (4 - Math.abs(u) / 2) - .5 && Math.abs(u) < 7.6;
    if (!top && !side) continue;
    let k = top ? 1.15 : u < 0 ? .82 : .6; k *= .93 + ((i * 7 + j * 13 + i * j) % 5) * .035;
    if (id === 'planche' && (j % 4 === 0)) k *= .75; if (id === 'brique' && (j % 3 === 0)) k *= 1.35; if (id === 'buche' && !top && i % 3 === 0) k *= .7;
    x.fillStyle = shade(p, k); x.fillRect(i, j, 1, 1);
  }
  return cache[id] = c.toDataURL();
}
const ic = (id, cls = '') => `<i class="ic ${cls}" style="background-image:url(${PAL[id] ? draw(id) : 'it/' + id + '.png'})"></i>`;
function fc(name) {
  const key = 'f' + name; if (!cache[key]) {
    const h = [...(name === 'Orin' ? 'Orin2' : name)].reduce((a, c) => a * 31 + c.charCodeAt(0) >>> 0, 7), hair = ['#3b2414', '#c2562b', '#d8b25a', '#5b3b8c', '#22303f', '#2f8f7f'][h % 6], skin = ['#e8b48c', '#c98d63', '#8a5a3c', '#f1c9a5'][(h >>> 4) % 4];
    const c = document.createElement('canvas'); c.width = c.height = 8; const x = c.getContext('2d');
    x.fillStyle = skin; x.fillRect(0, 0, 8, 8); x.fillStyle = hair; x.fillRect(0, 0, 8, 2); x.fillRect(0, 2, 1, h % 3 + 1); x.fillRect(7, 2, 1, (h >>> 3) % 3 + 1); if (h & 8) x.fillRect(1, 2, 3, 1);
    x.fillStyle = '#fff'; x.fillRect(1, 4, 1, 1); x.fillRect(6, 4, 1, 1); x.fillStyle = ['#2b5fae', '#2f7d4a', '#4a2f22'][h % 3]; x.fillRect(2, 4, 1, 1); x.fillRect(5, 4, 1, 1); x.fillStyle = shade(skin, .7); x.fillRect(3, 6, 2, 1);
    cache[key] = c.toDataURL();
  }
  return `<i class="fc" style="background-image:url(${cache[key]})"></i>`;
}
const crest = (a, b) => `<svg viewBox="0 0 48 60" aria-hidden="true"><path d="M3 3h42v26c0 15-10 23-21 28C13 52 3 44 3 29z" fill="${a}" stroke="${b}" stroke-width="3"/><path d="M3 26 34 3h11v6L3 40z" fill="${b}"/></svg>`;

/* ---- morceaux réutilisés par toutes les scènes ---- */
const row = (a, on, pic, n, s, r = '') => `<button class="row ${on ? 'on' : ''}" data-a="${a}">${pic}<div><div class="n">${n}</div><div class="s">${s}</div></div><div class="r">${r}</div></button>`;
const kv = (k, v) => `<div class="kv"><span>${k}</span><span>${v}</span></div>`;
const bar = (p, c = '') => `<div class="pg ${c}"><i style="width:${p}%"></i></div>`;
const entete = (icon, n, s) => `<div class="top">${icon}<div><h3 class="tt">${n}</h3><div class="sub">${s}</div></div></div>`;
const step = q => `<div class="step"><button data-a="q:-1" aria-label="Moins">−</button><output>${q}</output><button data-a="q:1" aria-label="Plus">+</button></div>`;
const slots = (list, n, total, cls = '') => `<div class="slots ${cls}" style="--n:${n}">${Array.from({ length: total }, (_, i) => `<div class="sl">${list[i] ? ic(list[i][0]) + (list[i][1] > 1 ? `<span class="ct">${list[i][1]}</span>` : '') : ''}</div>`).join('')}</div>`;
const BAG = [['planche', 48], ['fer', 64], ['fer', 12], ['redstone', 37], null, ['sap_crystal', 9], null, null, null, ['pierre', 64], ['pierre', 20], ['charbon', 31]];
const HOT = [['resonance_compass_00', 1], ['tavern_meal', 16], ['coin_10', 4], null, ['diamant', 7], null, null, null, ['chronicles_book', 1]];
const bag = (b = BAG, h = HOT) => `<div class="lab">Ton sac</div>${slots(b, 9, 27)}${slots(h, 9, 9, 'hot')}`;
const soon = t => ({ title: t, body: `<div class="none"><div class="tt" style="font-size:19px">${t}</div><div>Même cadre, contenu pas dessiné dans la maquette.</div></div>`, card: `<p class="sub">La fiche du choix s'affiche ici.</p>` });
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

const NAMES = { fer: 'Lingot de fer', cuivre: 'Lingot de cuivre', or: "Lingot d'or", laiton: 'Lingot de laiton', diamant: 'Diamant', emeraude: 'Émeraude', redstone: 'Redstone', lapis: 'Lapis-lazuli', charbon: 'Charbon', planche: 'Planches', pierre: 'Pierre', buche: 'Bûche', verre: 'Verre', sable: 'Sable', brique: 'Briques', terre: 'Terre', ardoise: 'Ardoise', baguette: 'Bâton', sap_crystal: 'Cristal de Sève', refined_fusionite: 'Fusionite raffinée', raw_fusionite: 'Fusionite brute', stellar_alloy_ingot: 'Alliage stellaire', fusion_alloy_ingot: 'Alliage de Fusion', astral_dust: 'Poussière astrale', brass_chitin: 'Chitine de laiton', seve_moss: 'Mousse de Sève', umbral_essence: 'Essence ombrale', memory_crystal: 'Cristal mémoire', regolith_fleece: 'Toison de régolithe', gear_heart: "Cœur d'Engrenage" };
const SHOP = [['fer', 2.5, 'mat', 340], ['cuivre', 2, 'mat', 512], ['laiton', 4.5, 'tech', 96], ['or', 6, 'mat', 128], ['diamant', 40, 'mat', 24], ['redstone', 1.2, 'tech', 640], ['sap_crystal', 8, 'mag', 64], ['seve_moss', 3, 'mag', 200], ['memory_crystal', 55, 'mag', 6], ['brass_chitin', 9, 'tech', 40], ['astral_dust', 14, 'esp', 48], ['raw_fusionite', 22, 'esp', 30], ['stellar_alloy_ingot', 75, 'esp', 8], ['regolith_fleece', 5, 'esp', 90], ['lapis', 3, 'mat', 180], ['emeraude', 32, 'mat', 40]];
const STOCK = [['fer', 1024], ['or', 1010], ['buche', 992], ['pierre', 960], ['cuivre', 896], ['lapis', 896], ['charbon', 832], ['diamant', 832], ['redstone', 832], ['planche', 830], ['laiton', 704], ['sable', 704], ['verre', 640], ['brique', 512], ['terre', 480], ['ardoise', 384], ['baguette', 320], ['sap_crystal', 256], ['raw_fusionite', 128], ['refined_fusionite', 96], ['astral_dust', 88], ['brass_chitin', 64], ['umbral_essence', 31], ['emeraude', 24]];
const CREW = [['Lyra', 'Capitaine', 1, 'ici'], ['Dev', 'Second', 1, 'à 40 blocs'], ['Orin', 'Équipier', 1, 'sur la lune'], ['Nox', 'Équipier', 0, 'vu hier'], ['Mira', 'Recrue', 0, 'vue il y a 3 jours']];
const stockGrid = (s, list) => `<div class="grid stock">${list.filter(i => NAMES[i[0]].toLowerCase().includes((s.f || '').toLowerCase())).map(i => `<button class="tile2 ${s.sel === i[0] ? 'on' : ''}" data-a="sel:${i[0]}" title="${NAMES[i[0]]}">${ic(i[0])}<span>${big(i[1])}</span></button>`).join('')}</div>`;
const find = s => `<input class="find" data-f placeholder="Chercher" aria-label="Chercher" value="${(s.f || '').replace(/[^\p{L}\p{N} '-]/gu, '')}">`;

/* carte du Domaine : relief inventé, une case = un tronçon */
const mapUrl = () => {
  if (cache.map) return cache.map;
  const w = 452 / 4 | 0, h = 540 / 4, c = document.createElement('canvas'); c.width = w; c.height = h; const x = c.getContext('2d');
  const r = (a, b) => { const v = Math.sin(a * 127.1 + b * 311.7) * 43758.5; return v - Math.floor(v); };
  const n = (a, b) => { const i = Math.floor(a), j = Math.floor(b), f = a - i, g = b - j, u = f * f * (3 - 2 * f), v = g * g * (3 - 2 * g); return (r(i, j) * (1 - u) + r(i + 1, j) * u) * (1 - v) + (r(i, j + 1) * (1 - u) + r(i + 1, j + 1) * u) * v; };
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
    const e = n(i / 26, j / 26) * .65 + n(i / 9, j / 9) * .25 + r(i, j) * .1, up = n(i / 26, (j - 1) / 26) * .65 + n(i / 9, (j - 1) / 9) * .25 + .05;
    const col = e < .3 ? '#2c55b8' : e < .345 ? '#d9cc97' : e < .62 ? '#5f9a3a' : e < .74 ? '#3f7a33' : '#8b8e92';
    x.fillStyle = shade(col, e < .3 ? .85 + e * .5 : .92 + (e - up) * 2.2); x.fillRect(i, j, 1, 1);
  }
  return cache.map = c.toDataURL();
};

const S = {};

S.echap = { name: 'Menu Échap', pause: 1, world: 'img/w-spawn.webp' };

const CH = [["L'Éveil de la Sève", '2/7'], ['Le Réseau', '0/6'], ["Les cités d'Engrenage", '', 1], ['Au-delà du ciel', '', 1], ['Le Noyau', '', 1]];
S.chroniques = {
  name: 'Chroniques', art: 'img/chronicles.webp', world: 'img/w-spawn.webp', from: 'menu', init: { sec: 0, sel: 2 },
  view(s) {
    const Q = [['chronicles_book', 'Le réveil', 60, 285, 1], ['tavern_meal', 'Un repas chaud', 160, 175, 1], ['coin_10', 'Premier Éclat', 160, 385, 0, 60], ['sap_crystal', 'La Sève', 262, 130, 0, 0], ['warehouse_chip', 'La Borne', 262, 285, 0, 0], ['gear_heart', "L'Engrenage", 262, 430, 2], ['awakening_core', "L'Éveil", 362, 285, 2]];
    const L = [[0, 1], [0, 2], [1, 3], [1, 4], [2, 4], [2, 5], [3, 6], [4, 6], [5, 6]], q = Q[s.sel], done = q[4] === 1;
    if (s.sec) return { status: 'Acte I, 2 quêtes sur 24', secs: CH, ...soon(CH[s.sec][0]) };
    return {
      status: 'Acte I, 2 quêtes sur 24', secs: CH,
      title: "L'Éveil de la Sève", body: `<div class="tree"><svg viewBox="0 0 412 470" preserveAspectRatio="none">${L.map(([a, b]) => `<path d="M${Q[a][2]} ${Q[a][3] - 34}L${Q[b][2]} ${Q[b][3] - 34}" stroke="${Q[a][4] === 1 ? '#3ee6c4' : '#3a4862'}" stroke-width="2" ${Q[a][4] === 1 ? '' : 'stroke-dasharray="4 5"'}/>`).join('')}</svg>${Q.map((n, i) => `<button class="nd ${i === s.sel ? 'on' : ''} ${n[4] === 1 ? 'ok' : n[4] === 2 ? 'off' : ''}" style="left:${n[2] / 4.12}%;top:${n[3] - 34}px" data-a="sel:${i}">${ic(n[0], 'm')}<span>${n[1]}</span></button>`).join('')}</div>`,
      card: entete(ic(q[0], 'l'), q[1], done ? 'Terminée' : q[4] === 2 ? 'Verrouillée' : 'En cours') + `<p>${done ? 'Le Sceau t’a reconnu. La suite t’attend.' : q[4] === 2 ? 'Termine d’abord les quêtes reliées.' : 'Gagne ta première monnaie skyzer, puis dépose-la dans une Borne.'}</p><div class="gap"></div>${kv('Gagner 10 Éclats', done ? '10 / 10' : (q[5] || 0) / 10 + ' / 10')}<div class="gap" style="height:7px"></div>${bar(done ? 100 : q[5] || 0)}<div class="gap"></div><div class="lab">Récompense</div><div class="top">${ic('coin_50')}<span>50 Éclats</span>${ic('sap_crystal')}<span>4 Cristaux</span></div>`,
      alts: q[4] === 0 ? [['nav', 'Montrer où']] : null, go: done ? ['x', 'Récompense prise', '', 1] : q[4] === 2 ? ['x', 'Verrouillée', '', 1] : ['suivre', s.suivi === s.sel ? 'Quête suivie' : 'Suivre cette quête', '', s.suivi === s.sel], say: s.say
    };
  }, on(s, a) { if (a === 'suivre') { s.suivi = s.sel; s.say = "Suivie : elle s'affiche en haut de l'écran."; } if (a === 'nav') s.say = 'La boussole pointe vers la Borne.'; }
};

S.equipage = {
  name: 'Les Veilleurs', art: 'crest', world: 'img/w-spawn.webp', from: 'menu', init: { sec: 0, sel: 1 },
  view(s) {
    const secs = [['Membres', '5/8'], ['Caisse', '12k'], ['Contrat', '1', 0, 1], ['Alliés', '2'], ['Rangs et droits'], ['Réglages']], b = { status: '[VEIL], 3 en ligne', secs, say: s.say };
    if (s.sec === 1) return { ...b, title: 'Caisse', body: `<div class="amt">12 000,00<i class="ec"></i></div><div class="rows">${[['Lyra', 'a versé', 500], ['Entretien du Domaine', 'cette semaine', -15], ['Orin', 'a versé', 120]].map((r, i) => row('x', 0, i === 1 ? ic('chronicles_book') : fc(r[0]), r[0], r[1], pr(r[2]))).join('')}</div>`, card: `<h3 class="tt">Verser</h3><div class="gap"></div>${step(s.q || 100)}<div class="gap"></div>${kv('Il te restera', pr(G.money - (s.q || 100)))}`, go: ['verser', 'Verser', pr(s.q || 100)] };
    if (s.sec > 1) return { ...b, ...soon(secs[s.sec][0]) };
    const m = CREW[s.sel], me = s.sel === 0, R = ['Recrue', 'Équipier', 'Second'];
    return {
      ...b, title: 'Membres', tools: `<button class="chip" data-a="inviter">Inviter un joueur</button>`,
      body: `<div class="rows">${CREW.map((c, i) => row('sel:' + i, i === s.sel, fc(c[0]), c[0], c[3], `<span style="color:${c[2] ? '#3ee6c4' : '#8b97ad'}">${(s.rk || {})[i] || c[1]}</span>`)).join('')}</div>`,
      card: entete(fc(m[0]).replace('class="fc"', 'class="fc" data-l').replace('style="', 'style="width:48px;height:48px;'), m[0], m[2] ? 'En ligne, ' + m[3] : m[3]) + kv('Rang', (s.rk || {})[s.sel] || m[1]) + kv('Contrats de la semaine', [4, 2, 3, 0, 1][s.sel]) + kv('Versé à la caisse', pr([500, 80, 120, 0, 10][s.sel])) + (me ? '' : `<div class="gap"></div><div class="lab">Changer son rang</div><div class="qs" style="margin:0">${R.map(r => `<button class="chip ${((s.rk || {})[s.sel] || m[1]) === r ? 'on' : ''}" data-a="rang:${r}">${r}</button>`).join('')}</div>`),
      alts: me ? null : [['exclure', 'Exclure', 1], ['chef', 'Nommer capitaine']], go: me ? null : ['tp', 'Le rejoindre', '', !m[2]]
    };
  }, on(s, a, v) { if (a === 'rang') { (s.rk = s.rk || {})[s.sel] = v; s.say = `${CREW[s.sel][0]} est maintenant ${v}.`; } if (a === 'inviter') s.say = 'Choisis un joueur en ligne.'; if (a === 'tp') s.say = 'Demande envoyée.'; if (a === 'exclure') { s.say = 'Clique encore pour confirmer.'; s.no = 1; } if (a === 'chef') { s.say = 'Clique encore pour confirmer.'; s.no = 1; } if (a === 'q') s.q = clamp((s.q || 100) + v * 50, 50, 5000); if (a === 'verser') { G.money -= s.q || 100; s.say = 'Versé dans la caisse.'; } }
};

const MINE = ['2,4', '3,4', '4,4', '2,5', '3,5', '4,5', '2,6', '3,6', '4,6', '3,7', '4,7', '3,3'], OTHER = ['8,8', '9,8', '8,9', '9,9'];
S.domaine = {
  name: 'Domaine', art: 'img/domain.webp', world: 'img/w-spawn.webp', from: 'menu', init: { sec: 0, pick: ['5,4', '5,5', '5,6'] },
  view(s) {
    const secs = [['Terre', '12/256'], ['Accès'], ['Balise', '3 effets'], ['Parcelles', '1'], ['Autres Domaines', '1']], b = { status: 'Les Veilleurs', secs, say: s.say };
    if (s.sec === 1) { const P = ['Construire, casser', 'Portes, boutons', 'Coffres, machines', 'Animaux, cadres', 'Utiliser des objets'], t = s.t || (s.t = { '0,0': 1, '0,1': 1, '1,0': 1, '1,1': 1, '1,2': 1, '1,3': 1, '2,0': 1, '3,0': 1, '3,1': 1, '4,0': 1, '4,1': 1 });
      return { ...b, title: 'Accès', body: `<div><div class="perm"><span></span><span>Équipage</span><span>Alliés</span><span>Invités</span><span>Tous</span></div>${P.map((p, i) => `<div class="perm"><span>${p}</span>${[0, 1, 2, 3].map(j => `<button class="tog ${t[i + ',' + j] ? 'on' : ''}" data-a="tog:${i},${j}" aria-label="${p}"></button>`).join('')}</div>`).join('')}</div>`, card: `<h3 class="tt">Invités</h3><p class="sub">Un droit pour quelques jours, sans rejoindre l'Équipage.</p><div class="gap"></div><div class="rows">${row('x', 0, fc('Sora'), 'Sora', 'encore 3 jours')}${row('x', 0, fc('Kael'), 'Kael', 'sans limite')}</div>`, go: ['inviter', 'Inviter un joueur'] }; }
    if (s.sec > 1) return { ...b, ...soon(secs[s.sec][0]) };
    const W = 11, H = 13, cells = []; for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) { const k = i + ',' + j, c = MINE.concat(s.got || []).includes(k) ? 'mine' : OTHER.includes(k) ? 'other' : s.pick.includes(k) ? 'pick' : ''; cells.push(`<button class="cl ${c}" data-a="cell:${k}" style="left:${i / W * 100}%;top:${j / H * 100}%;width:${100 / W}%;height:${100 / H}%" aria-label="Terre ${k}"></button>`); }
    const n = s.pick.length, cost = n * 105;
    return {
      ...b, title: 'Terre', over: 1, body: `<div class="map"><div class="mp" style="background-image:url(${mapUrl()})"></div>${cells.join('')}</div>`,
      card: `<h3 class="tt">${n ? n + (n > 1 ? ' terres choisies' : ' terre choisie') : 'Choisis des terres'}</h3><p class="sub">Touche les cases autour des tiennes.</p><div class="gap"></div>${kv('Terres liées', 12 + (s.got || []).length + ' / 256')}<div class="gap" style="height:7px"></div>${bar(4.7 + (s.got || []).length / 2.56)}<div class="gap" style="height:5px"></div>${kv('Caisse', pr(12000))}${kv('Entretien par semaine', pr(15 + (s.got || []).length + n))}<div class="gap"></div><div class="top" style="gap:8px;font-size:12px;color:#b9c3d6"><i style="width:12px;height:12px;background:#3ee6c4"></i>À toi<i style="width:12px;height:12px;background:#a882ff;margin-left:8px"></i>Nox</div>`,
      alts: n ? [['vider', 'Tout enlever']] : null, go: ['lier', n > 1 ? 'Lier ces terres' : 'Lier cette terre', n ? pr(cost) : '', !n]
    };
  }, on(s, a, v) { if (a === 'cell' && !MINE.concat(s.got || [], OTHER).includes(v)) { s.pick = s.pick.includes(v) ? s.pick.filter(p => p !== v) : s.pick.concat(v); s.say = ''; } if (a === 'cell' && OTHER.includes(v)) { s.say = 'Cette terre est à Nox.'; s.no = 1; } if (a === 'vider') s.pick = []; if (a === 'lier') { s.got = (s.got || []).concat(s.pick); s.say = 'Terres liées.'; s.pick = []; } if (a === 'tog') s.t[v] = !s.t[v]; if (a === 'inviter') s.say = 'Choisis un joueur en ligne.'; }
};

S.contrats = {
  name: 'Contrats', art: 'img/contracts.webp', obj: 1, world: 'img/w-spawn.webp', from: 'menu', init: { sec: 0, sel: 0 },
  view(s) {
    const D = [['seve_moss', 'Récolter de la mousse de Sève', 'Ordre de la Sève', 32, 32, 20, 40, '#3ee6c4'], ['brass_chitin', 'Chasser des Scarabées de laiton', "Ordre de l'Engrenage", 6, 10, 18, 20, '#ff7a45'], ['astral_dust', 'Rapporter de la poussière astrale', 'Ordre des Étoiles', 0, 16, 35, 60, '#a882ff'], ['fer', 'Livrer du fer au Comptoir', "Ordre de l'Engrenage", 40, 64, 24, 30, '#ff7a45']];
    const secs = [['Du jour', '4', 0, 1], ['De la semaine', '2'], ["De l'Équipage", '1'], ['Les trois Ordres'], ['Mon profil']], b = { status: 'Nouveaux dans 19 h', secs, say: s.say };
    if (s.sec === 3) return { ...b, title: 'Les trois Ordres', body: `<div class="rows">${[['seve_heart', 'Ordre de la Sève', 'Initié', 62, ''], ['gear_heart', "Ordre de l'Engrenage", 'Compagnon', 35, 'or'], ['stellar_heart', 'Ordre des Étoiles', 'Inconnu', 10, 'bl']].map(o => `<div class="panel" style="display:flex;gap:14px;align-items:center">${ic(o[0], 'l')}<div style="flex:1"><div class="tt" style="font-size:16px">${o[1]}</div><div style="color:#8b97ad;font-size:12px;margin-bottom:7px">${o[2]}</div>${bar(o[3], o[4])}</div></div>`).join('')}</div>`, card: `<h3 class="tt">Réputation</h3><p class="sub">Chaque contrat rempli rapproche de l'Ordre qui l'a commandé.</p>` };
    if (s.sec) return { ...b, ...soon(secs[s.sec][0]) };
    const c = D[s.sel], full = c[3] >= c[4], done = (s.done || []).includes(s.sel);
    return {
      ...b, title: 'Contrats du jour', body: `<div class="rows">${D.map((d, i) => `<button class="row ${i === s.sel ? 'on' : ''}" style="min-height:74px" data-a="sel:${i}">${ic(d[0], 'm')}<div style="flex:1"><div class="n">${d[1]}</div><div class="s" style="margin-bottom:7px">${d[2]}</div>${bar(d[3] / d[4] * 100, d[7] === '#ff7a45' ? 'or' : d[7] === '#a882ff' ? 'bl' : '')}</div><div class="r">${(s.done || []).includes(i) ? 'Rempli' : `${d[3]} / ${d[4]}<br>${pr(d[5])}`}</div></button>`).join('')}</div>`,
      card: entete(ic(c[0], 'l'), c[1], c[2]) + kv('Avancement', `${c[3]} / ${c[4]}`) + kv('Éclats', pr(c[5])) + kv('Expérience', c[6]) + kv('Réputation', '+' + c[6] / 2),
      alts: full ? null : [['changer', 'Changer ce contrat, gratuit']], go: full ? ['prendre', done ? 'Récompense prise' : 'Prendre la récompense', done ? '' : pr(c[5]), done] : ['suivre', 'Suivre ce contrat']
    };
  }, on(s, a) { if (a === 'prendre') { s.done = (s.done || []).concat(s.sel); G.money += 20; s.say = 'Récompense reçue.'; } if (a === 'suivre') s.say = "Suivi : il s'affiche en haut de l'écran."; if (a === 'changer') s.say = 'Un autre contrat arrive.'; }
};

S.codex = {
  name: 'Codex', art: 'img/codex.webp', world: 'img/w-observatoire.webp', from: 'menu', init: { sec: 0, sel: 2 },
  view(s) {
    const F = [["L'Aube", 1], ['Les trois Ordres', 1], ['Le Réseau', 1], ['', 0], ['', 0]], f = F[s.sel], secs = [['Archives des Skyzer', '3/5'], ['La Sève', '0/8'], ["L'Engrenage", '1/8'], ['Les Étoiles', '0/7'], ['Récompenses']];
    if (s.sec) return { status: '4 fragments sur 28', secs, ...soon(secs[s.sec][0]) };
    return {
      status: '4 fragments sur 28', secs, title: 'Archives des Skyzer',
      body: `<div class="grid" style="--n:5;margin-bottom:24px">${F.map((x, i) => `<button class="tile2 ${i === s.sel ? 'on' : ''}" data-a="sel:${i}" style="${x[1] ? '' : 'opacity:.4'}">${ic('codex_fragment_' + ['neutre', 'seve', 'engrenage', 'etoiles', 'neutre'][i], 'm')}</button>`).join('')}</div>${f[1] ? `<div class="read"><span class="tt">${f[0]}</span>${s.sel === 2 ? "Les Comptoirs ne dormaient jamais. Les Messagers volaient de l'un à l'autre, petits automates portant l'Éclat d'une cité à l'autre." : s.sel ? 'La Sève nourrit, l’Engrenage façonne, les Étoiles guident. Trois mains pour un seul monde.' : 'Avant la Rupture, le ciel portait des villes entières.'}</div>` : `<div class="read"><span class="tt">Fragment illisible</span>Il attend quelque part dans une ruine.</div>`}`,
      card: `<h3 class="tt">Collection</h3><p class="sub">Trouve les 5 fragments pour la récompense.</p><div class="gap"></div>${bar(60)}<div class="gap"></div>${kv('Trouvés', '3 / 5')}${kv('Récompense', 'Lentille de Sève')}`, go: ['suiv', 'Fragment suivant', '', s.sel >= 4]
    };
  }, on(s, a) { if (a === 'suiv') s.sel++; }
};

S.achats = {
  name: 'Achats', art: 'img/orders.webp', obj: 1, world: 'img/w-marche.webp', from: 'menu', init: { sec: 0, sel: 0, q: 16 },
  view(s) {
    const O = [['fer', 'Orin', 64, 2.8], ['sap_crystal', 'Nox', 20, 9], ['diamant', 'Mira', 8, 42], ['laiton', 'Kael', 128, 4.6], ['astral_dust', 'Sora', 32, 15]], o = O[s.sel], secs = [['On cherche', '5'], ['Mes demandes', '1'], ['À retirer', '2', 0, 1]];
    if (s.sec) return { status: '5 demandes ouvertes', secs, ...soon(secs[s.sec][0]) };
    const have = { fer: 76, diamant: 7, sap_crystal: 9 }[o[0]] || 0, q = Math.min(s.q, have, o[2]);
    return { status: '5 demandes ouvertes', secs, title: 'On cherche', tools: `<button class="chip" data-a="neuf">Demander un objet</button>`, say: s.say,
      body: `<div class="rows">${O.map((r, i) => row('sel:' + i, i === s.sel, ic(r[0], 'm'), NAMES[r[0]], r[1] + ' en veut ' + r[2], pr(r[3]) + '<br><small>pièce</small>')).join('')}</div>`,
      card: entete(ic(o[0], 'l'), NAMES[o[0]], 'Pour ' + o[1]) + kv('Tu en as', have) + kv('Prix pièce', pr(o[3])) + `<div class="gap"></div>${step(q)}`, go: ['livrer', q ? 'Livrer ' + q : 'Tu n’en as pas', q ? pr(q * o[3]) : '', !q] };
  }, on(s, a, v) { if (a === 'q') s.q = clamp(s.q + v * 4, 4, 128); if (a === 'livrer') s.say = 'Livré, les Éclats sont sur ton compte.'; if (a === 'neuf') s.say = "Choisis l'objet que tu cherches."; if (a === 'sel') s.say = ''; }
};

S.etals = {
  name: 'Étals', art: 'img/etals.webp', obj: 1, world: 'img/w-marche.webp', from: 'menu', init: { sec: 0, sel: 0 },
  view(s) {
    const E = [['Chez Lyra', 'Lyra', ['fer', 'redstone', 'planche'], 120], ['La Forge', 'Orin', ['laiton', 'cuivre', 'or'], 340], ['Poussières', 'Sora', ['astral_dust', 'umbral_essence'], 1200], ['Tout pour bâtir', 'Kael', ['pierre', 'brique', 'verre'], 86]], e = E[s.sel], secs = [['Tous les Étals', '4'], ['Favoris', '1'], ['Mon Étal', '3 offres']];
    if (s.sec) return { status: '4 ouverts en ce moment', secs, ...soon(secs[s.sec][0]) };
    return { status: '4 ouverts en ce moment', secs, title: 'Tous les Étals', tools: find(s), say: s.say,
      body: `<div class="rows">${E.map((r, i) => (r[0] + r[1] + r[2].map(n => NAMES[n])).toLowerCase().includes((s.f || '').toLowerCase()) ? row('sel:' + i, i === s.sel, fc(r[1]), r[0], 'à ' + r[3] + ' blocs', r[2].map(n => ic(n)).join(' ')) : '').join('')}</div>`,
      card: entete(fc(e[1]).replace('style="', 'style="width:48px;height:48px;'), e[0], 'Tenu par ' + e[1]) + `<div class="lab">En vente</div><div class="rows">${e[2].map(n => `<div class="kv" style="align-items:center">${ic(n)}<span style="flex:1;color:#e8eefc">${NAMES[n]}</span>${pr((SHOP.find(i => i[0] === n) || [0, 1.5])[1])}</div>`).join('')}</div>`,
      alts: [['fav', 'Garder en favori']], go: ['chemin', 'Montrer le chemin'] };
  }, on(s, a) { if (a === 'chemin') s.say = "La boussole pointe vers l'Étal."; if (a === 'fav') s.say = 'Gardé dans tes favoris.'; }
};

S.courrier = {
  name: 'Courrier', art: 'img/mail.webp', obj: 1, world: 'img/w-spawn.webp', from: 'menu', init: { sec: 0, sel: 0 },
  view(s) {
    const M = [['Orin', 'Pour ton entrepôt', 'il y a 2 h', [['laiton', 32], ['redstone', 64], ['warehouse_motor', 1]], 'Trois fois rien, ça me débarrasse. Passe voir la Forge !'], ['Comptoir', 'Ta commande', 'hier', [['diamant', 8]], 'Livrée par Messager.'], ['Nox', 'Bail de la parcelle', 'il y a 3 jours', [], "Je garde l'Atelier un mois de plus."]], m = M[s.sel], got = (s.got || []).includes(s.sel) || !m[3].length, secs = [['Reçus', '3', 0, 1], ['Envoyés', '7'], ['Écrire']];
    if (s.sec) return { status: '2 colis à ouvrir', secs, bag: bag(), ...soon(secs[s.sec][0]) };
    return { status: '2 colis à ouvrir', secs, title: 'Reçus', say: s.say, bag: bag(got && m[3].length ? BAG.concat(m[3]) : BAG),
      body: `<div class="rows" style="margin-bottom:18px">${M.map((r, i) => row('sel:' + i, i === s.sel, fc(r[0]), r[1], 'de ' + r[0] + ', ' + r[2], r[3].length && !(s.got || []).includes(i) ? `<i class="ec" style="background:#ff7a45;border-color:#ff7a45"></i>` : '')).join('')}</div><div class="read">${m[4]}</div>`,
      card: entete(fc(m[0]).replace('style="', 'style="width:48px;height:48px;'), m[1], 'de ' + m[0]) + (m[3].length ? `<div class="lab">Dans le colis</div>${slots(got ? [] : m[3], 9, 9)}` : '<p class="sub">Une lettre, sans colis.</p>'),
      alts: [['rep', 'Répondre'], ['jeter', 'Jeter', 1]], go: ['prendre', m[3].length ? got ? 'Colis vidé' : 'Tout prendre' : 'Rien à prendre', '', got] };
  }, on(s, a) { if (a === 'prendre') { s.got = (s.got || []).concat(s.sel); s.say = 'Tout est dans ton sac.'; } if (a === 'sel') s.say = ''; if (a === 'jeter') { s.say = 'Clique encore pour confirmer.'; s.no = 1; } }
};

S.connexion = {
  name: 'Connexion', art: 'img/daily.webp', obj: 1, world: 'img/w-spawn.webp', from: 'menu', init: { sec: 0 },
  view(s) {
    const got = s.got;
    return { status: '5 jours d’affilée', secs: [['Ce mois-ci', '5/28', 0, !got], ['Mes records']], title: 'Récompenses du mois', say: s.say,
      body: `<div class="grid days">${Array.from({ length: 28 }, (_, i) => { const w = i % 7 === 6, past = i < 4 || (i === 4 && got); return `<div class="tile2 day ${w ? 'wk7' : ''} ${past ? 'past' : i === 4 ? 'now' : ''}"><span class="k">${i + 1}</span>${ic(w ? ['sap_crystal', 'memory_crystal', 'refined_fusionite', 'awakening_core'][i / 7 | 0] : i % 3 ? 'coin_1' : 'coin_5', 'm')}</div>`; }).join('')}</div>`,
      card: entete(ic('coin_5', 'l'), 'Jour 5', got ? 'Déjà prise' : "À prendre aujourd'hui") + kv('Récompense', pr(5)) + kv('Dans 2 jours', 'Cristal de Sève') + kv('Record', '12 jours'), go: ['prendre', got ? 'Reviens demain' : 'Prendre la récompense', got ? '' : pr(5), got] };
  }, on(s, a) { if (a === 'prendre') { s.got = 1; G.money += 5; s.say = 'Reçue. À demain !'; } }
};

S.comptoir = {
  name: 'Comptoir', art: 'img/w-comptoir.webp', obj: 1, world: 'img/w-spawn.webp', from: 'bloc', init: { sec: 0, sel: 'sap_crystal', q: 8 },
  view(s) {
    const C = [0, 'mat', 'mag', 'tech', 'esp'], n = c => SHOP.filter(i => !c || i[2] === c).length, secs = [['Tout', n()], ['Matériaux', n('mat')], ['Magie', n('mag')], ['Technique', n('tech')], ['Espace', n('esp')], '-', ['Vendre'], ['Mes commandes', '1']], b = { status: 'Livraison par Messager', secs, say: s.say };
    if (s.sec > 5) return { ...b, ...soon(secs[s.sec][0]) };
    const it = SHOP.find(i => i[0] === s.sel), L = SHOP.filter(i => (!C[s.sec] || i[2] === C[s.sec]) && NAMES[i[0]].toLowerCase().includes((s.f || '').toLowerCase())), tot = it[1] * s.q;
    return { ...b, title: secs[s.sec][0], tools: find(s) + `<button class="chip" data-a="tri">${s.tri ? 'Prix' : 'Nom'}</button>`,
      body: L.length ? `<div class="grid">${L.sort((a, c) => s.tri ? a[1] - c[1] : NAMES[a[0]].localeCompare(NAMES[c[0]])).map(i => `<button class="tile2 ${i[0] === s.sel ? 'on' : ''}" data-a="sel:${i[0]}">${ic(i[0], 'm')}<span class="n">${NAMES[i[0]]}</span>${pr(i[1])}</button>`).join('')}</div>` : `<div class="none">Rien à ce nom ici.</div>`,
      card: entete(ic(it[0], 'l'), NAMES[it[0]], 'Reste ' + it[3]) + kv('Prix pièce', pr(it[1])) + kv('Cette semaine', '<span style="color:#3ee6c4">en baisse de 4 %</span>') + `<div class="gap"></div><div class="lab">Combien ?</div>${step(s.q)}<div class="qs">${[1, 16, 64].map(q => `<button class="chip ${s.q === q ? 'on' : ''}" data-a="fix:${q}">${q}</button>`).join('')}</div><div class="gap"></div>${kv('Il te restera', pr(Math.max(0, G.money - tot)))}`,
      alts: [['panier', 'Ajouter au panier']], go: ['acheter', tot > G.money ? 'Pas assez d’Éclats' : 'Acheter ' + s.q, pr(tot), tot > G.money] };
  }, on(s, a, v) { if (a === 'q') s.q = clamp(s.q + v, 1, 640); if (a === 'fix') s.q = +v; if (a === 'tri') s.tri = !s.tri; if (a === 'sel') s.say = ''; if (a === 'panier') s.say = 'Ajouté au panier.'; if (a === 'acheter') { G.money -= SHOP.find(i => i[0] === s.sel)[1] * s.q; s.say = 'Un Messager part te livrer.'; } }
};

S.borne = {
  name: 'Borne', art: 'img/w-borne.webp', obj: 1, world: 'img/w-spawn.webp', from: 'bloc', init: { sec: 0, q: 155.6 },
  view(s) {
    const secs = [['Retirer'], ['Déposer'], ['Virer à un joueur'], ['Historique', '18']], b = { status: 'Ton compte, partout', secs, bag: bag(BAG, HOT), say: s.say };
    if (s.sec === 3) return { ...b, title: 'Historique', body: `<div class="rows">${[['coin_50', 'Retrait', 'à l’instant', -155.6], ['fer', 'Vente au Comptoir', 'il y a 1 h', 80], ['seve_moss', 'Contrat rempli', 'hier', 20], ['diamant', 'Achat à Mira', 'hier', -42]].map(r => row('x', 0, ic(r[0], 'm'), r[1], r[2], pr(r[3]))).join('')}</div>`, card: `<h3 class="tt">Ton compte</h3><div class="gap"></div>${kv('Solde', pr(G.money))}` };
    if (s.sec) return { ...b, ...soon(secs[s.sec][0]) };
    const co = []; let r = Math.round(s.q * 100); [['bill_1000', 1e5], ['bill_500', 5e4], ['bill_100', 1e4], ['coin_50', 5e3], ['coin_10', 1e3], ['coin_5', 500], ['coin_1', 100], ['coin_50c', 50], ['coin_10c', 10]].forEach(([n, v]) => { const k = r / v | 0; if (k) { co.push([n, k]); r -= k * v; } });
    return { ...b, title: 'Retirer', body: `<div class="amt">${fmt(s.q)}<i class="ec"></i></div><div class="keys">${[10, 100, 500, 1000].map(k => `<button class="chip" data-a="add:${k}">+ ${k}</button>`).join('')}${[-10, -100].map(k => `<button class="chip" data-a="add:${k}">− ${-k}</button>`).join('')}<button class="chip" data-a="zero">Effacer</button><button class="chip" data-a="tout">Tout</button></div>`,
      card: `<h3 class="tt">Tu recevras</h3><div class="gap"></div>${slots(co, 9, 9)}<div class="gap"></div>${kv('Solde', pr(G.money))}${kv('Il te restera', pr(G.money - s.q))}`, go: ['ret', 'Retirer', pr(s.q), !s.q] };
  }, on(s, a, v) { if (a === 'add') s.q = clamp(s.q + +v, 0, G.money); if (a === 'zero') s.q = 0; if (a === 'tout') s.q = G.money; if (a === 'ret') { G.money -= s.q; s.say = fmt(s.q) + ' retirés.'; s.q = 0; } }
};

S.hub = {
  name: "Hub d'Échange", art: 'img/w-entrepot.webp', world: 'img/w-entrepot-allee.webp', from: 'bloc', init: { sec: 0, sel: 'diamant', q: 64 },
  view(s) {
    const it = STOCK.find(i => i[0] === s.sel), secs = [['Stock', '24'], ['Fabricables', '61'], ['Favoris', '3'], ['En cours', s.run ? 2 : 1, 0, 1], ['Mon panier', s.cart || '']];
    const b = { status: '4 Porteurs libres', ok: 1, secs, bag: bag(), say: s.say }; if (s.sec) return { ...b, ...soon(secs[s.sec][0]) };
    return { ...b, title: 'Stock', tools: find(s) + `<button class="chip" data-a="tri">Quantité</button>`,
      body: stockGrid(s, STOCK) + `<div style="display:flex;justify-content:space-between;margin-top:18px"><div><div class="lab">Retrait</div>${slots(s.run ? [['fer', 64], ['diamant', 64]] : [['fer', 64]], 7, 14)}</div><div><div class="lab">Dépôt</div>${slots([['pierre', 64], ['pierre', 48], ['charbon', 12]], 7, 14)}</div></div>`,
      card: entete(ic(it[0], 'l'), NAMES[it[0]], big(it[1]) + ' en stock') + step(s.q) + `<div class="qs">${[['Pile', 64], ['Tout', it[1]]].map(q => `<button class="chip ${s.q === q[1] ? 'on' : ''}" data-a="fix:${q[1]}">${q[0]}</button>`).join('')}<button class="chip" data-a="panier">Panier</button></div><div class="gap"></div>${kv('Arrive dans', 'environ 8 s')}`,
      go: ['demander', 'Demander ' + s.q] };
  }, on(s, a, v) { if (a === 'q') s.q = clamp(s.q + v * 16, 1, 1024); if (a === 'fix') s.q = +v; if (a === 'sel') s.say = ''; if (a === 'panier') { s.cart = (s.cart || 0) + 1; s.say = 'Ajouté au panier.'; } if (a === 'demander') { s.run = 1; s.say = 'Un Porteur est en route.'; } }
};

S.panneau = {
  name: 'Entrepôt', art: 'img/w-entrepot-allee.webp', world: 'img/w-entrepot-allee.webp', from: 'bloc', init: { sec: 0, sel: -1 },
  view(s) {
    const B = [['Porteur 1', 'livre 64 diamants', '#38bdf8', 210, 178], ['Porteur 2', 'range du fer', '#3ee6c4', 420, 178], ['Porteur 3', 'attend', '#d68bff', 560, 330], ['Porteur 4', 'recharge', '#fbbf24', 96, 330]], b = B[s.sel], secs = [['Plan'], ['Stock', '24'], ['Porteurs', '4'], ['En cours', '2', 0, 1], ['Journal'], ['Accès']];
    const base = { status: 'Énergie 99 %', ok: 1, secs, say: s.say };
    if (s.sec === 1) return { ...S.hub.view({ ...s, sec: 0, sel: s.it || 'fer', q: s.q || 64 }), ...base, bag: '' };
    if (s.sec > 2) return { ...base, ...soon(secs[s.sec][0]) };
    const cols = [...Array(15).keys()], shelf = y => cols.map(i => `<rect class="rk" x="${118 + i * 30}" y="${y}" width="27" height="27"/><rect x="${121 + i * 30}" y="${y + 24 - (i * 7 % 5 + 1) * 4}" width="21" height="${(i * 7 % 5 + 1) * 4}" fill="${['#2b6f68', '#8a4a30', '#5d4a8f'][i % 3]}"/>`).join('');
    const plan = `<div class="plan"><svg viewBox="0 0 684 460" role="img" aria-label="Plan de l'entrepôt"><g stroke="#22304a" stroke-width="1">${[...Array(23).keys()].map(i => `<path d="M${i * 30} 0V460"/>`).join('')}${[...Array(16).keys()].map(i => `<path d="M0 ${i * 30}H684"/>`).join('')}</g><path d="M80 178H600V330H80z" fill="none" stroke="#5b79b8" stroke-width="7"/><path d="M80 178H600V330H80z" fill="none" stroke="#0b0f1a" stroke-width="3" stroke-dasharray="3 7"/>${shelf(142)}${shelf(188)}${shelf(294)}${shelf(340)}<g font-size="12" fill="#b9c3d6" font-family="Segoe UI, system-ui, sans-serif"><rect x="626" y="238" width="34" height="34" fill="#101728" stroke="#3ee6c4" stroke-width="2"/><path d="M600 255H626" stroke="#5b79b8" stroke-width="7"/><text x="643" y="292" text-anchor="middle">Hub</text><rect x="22" y="238" width="34" height="34" fill="#101728" stroke="#fbbf24" stroke-width="2"/><path d="M56 255H80" stroke="#5b79b8" stroke-width="7"/><text x="39" y="292" text-anchor="middle">Borne</text></g>${B.map((p, i) => `<g class="bot" data-a="bot:${i}"><circle cx="${p[3]}" cy="${p[4]}" r="22" fill="transparent"/><circle cx="${p[3]}" cy="${p[4]}" r="${i === s.sel ? 15 : 11}" fill="#0b0f1a" stroke="${p[2]}" stroke-width="3"/><text x="${p[3]}" y="${p[4] + 4}" text-anchor="middle" font-size="12" font-weight="700" fill="${p[2]}" font-family="Segoe UI, system-ui, sans-serif">${i + 1}</text></g>`).join('')}</svg></div>`;
    const list = `<div class="rows">${B.map((p, i) => row('bot:' + i, i === s.sel, `<i style="width:12px;height:12px;flex:none;border-radius:50%;background:${p[2]}"></i>`, p[0], p[1])).join('')}</div>`, T = s.t || (s.t = { Livrer: 1, Ranger: 1 });
    return { ...base, title: s.sec ? 'Porteurs' : 'Plan', tools: s.sec ? '' : `<button class="chip" data-a="etage">Étage 0</button><button class="chip" data-a="trier">Trier</button>`, body: s.sec ? list : plan, wide: !b,
      card: b ? entete(`<i style="width:20px;height:20px;flex:none;border-radius:50%;border:4px solid ${b[2]}"></i>`, b[0], b[1]) + `<div class="lab">Il sait</div><div class="qs" style="margin:0">${['Livrer', 'Ranger', 'Trier'].map(k => `<button class="chip ${T[k] ? 'on' : ''}" data-a="job:${k}">${k}</button>`).join('')}</div><div class="gap"></div><div class="lab">Où il travaille</div><div class="qs" style="margin:0">${['Partout', 'Sa zone'].map((k, i) => `<button class="chip ${!!s.zone === !!i ? 'on' : ''}" data-a="zone:${i || ''}">${k}</button>`).join('')}</div><div class="gap"></div><div class="lab">Améliorations</div>${slots([['warehouse_motor', 1], ['warehouse_arm', 1]], 4, 4)}` : '',
      say: s.say || (b ? 'Réglé tout de suite, rien à enregistrer.' : ''), alts: b ? [['bot', 'Fermer la fiche', 0, -1]] : null };
  }, on(s, a, v) { if (a === 'bot') { s.sel = +v; s.say = ''; } if (a === 'job') s.t[v] = !s.t[v]; if (a === 'zone') s.zone = v; if (a === 'sel') s.it = v; if (a === 'q') s.q = clamp((s.q || 64) + v * 16, 1, 999); if (a === 'fix') s.q = +v; if (a === 'demander') s.say = 'Un Porteur est en route.'; }
};

S.station = {
  name: 'Station de craft', art: 'img/w-create-atelier.webp', world: 'img/w-create-atelier.webp', from: 'bloc', init: { sec: 0, sel: 'laiton', q: 32 },
  view(s) {
    const R = [['laiton', 704], ['verre', 640], ['brique', 512], ['baguette', 320], ['planche', 830], ['refined_fusionite', 96], ['stellar_alloy_ingot', 0], ['fusion_alloy_ingot', 0], ['recipe_card', 4], ['warehouse_motor', 2], ['warehouse_arm', 1], ['glider_harness', 0]], N = { ...NAMES, recipe_card: 'Carte de recette', warehouse_motor: 'Moteur', warehouse_arm: 'Bras', glider_harness: 'Planeur' };
    const need = [['cuivre', 1, 896], ['fer', 1, 1024], ['charbon', .25, 832]], secs = [['Fabriquer', '61'], ['En cours', s.run ? 1 : '', 0, s.run], ['Mes recettes', '8']];
    const b = { status: 'Reliée à l’Entrepôt', ok: 1, secs, bag: bag(), say: s.say };
    if (s.sec === 1 && s.run) return { ...b, title: 'En cours', body: `<div class="rows">${row('x', 1, ic(s.sel, 'm'), N[s.sel], 'étape 2 sur 3', '12 / ' + s.q)}</div><div class="gap"></div>${bar(37)}`, card: `<h3 class="tt">Lancé par toi</h3><div class="gap"></div>${kv('Fini dans', 'environ 9 s')}`, alts: [['stop', 'Arrêter', 1]] };
    if (s.sec) return { ...b, ...soon(secs[s.sec][0]) };
    return { ...b, title: 'Fabriquer', tools: find(s), body: `<div class="grid stock" style="--n:6">${R.filter(i => N[i[0]].toLowerCase().includes((s.f || '').toLowerCase())).map(i => `<button class="tile2 ${s.sel === i[0] ? 'on' : ''}" data-a="sel:${i[0]}" title="${N[i[0]]}">${ic(i[0])}<span>${i[1] || '+'}</span></button>`).join('')}</div><div class="flow" style="margin-top:22px">${slots([['cuivre', 1], ['fer', 1], null, ['cuivre', 1], ['fer', 1], null, ['charbon', 1]], 3, 9)}<div class="arr"><i style="width:${s.run ? 40 : 0}%"></i></div><div class="sl big">${ic(s.sel, 'm')}</div></div>`,
      card: entete(ic(s.sel, 'l'), N[s.sel], (R.find(i => i[0] === s.sel) || [0, 0])[1] + ' en stock') + step(s.q) + `<div class="gap"></div><div class="lab">Il faut</div>${need.map(n => `<div class="kv" style="align-items:center">${ic(n[0])}<span style="flex:1;color:#e8eefc">${NAMES[n[0]]}</span><span style="color:${n[1] * s.q > n[2] ? '#ff9c9c' : '#3ee6c4'}">${Math.ceil(n[1] * s.q)}</span></div>`).join('')}`,
      go: ['fab', 'Fabriquer ' + s.q, 'environ 14 s'] };
  }, on(s, a, v) { if (a === 'q') s.q = clamp(s.q + v * 8, 8, 640); if (a === 'fab') { s.run = 1; s.say = 'Les Porteurs apportent tout.'; } if (a === 'stop') { s.run = 0; s.sec = 0; s.say = 'Arrêté, tout est rangé.'; } if (a === 'sel') s.say = ''; }
};

const MI = ['A', '<path d="M6 3h12v5H6zM10 8h4v6h-4zM4 18h16v3H4z"/>', '<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="2.5"/>', '<path d="M4 9h16l-2 12H6zM8 3v6M16 3v6"/>', '<circle cx="12" cy="12" r="5"/><path d="M12 2v4M12 18v4M2 12h4M18 12h4M5 5l3 3M16 16l3 3M19 5l-3 3M8 16l-3 3"/>', '<path d="M12 3c4 5 6 8 6 11a6 6 0 0 1-12 0c0-3 2-6 6-11z"/>', '<path d="M4 6h16M4 12h16M4 18h16"/>', '<path d="M3 16l5-10 5 10 3-6 5 6z"/>'];
const MN = ['Automatique', 'Presse', 'Meule', 'Mélangeur', 'Scie', 'Bec verseur', 'Rouleaux', 'Assembleurs'];
S.coupleur = {
  name: 'Coupleur', art: 'img/w-create-chaine.webp', world: 'img/w-create-chaine.webp', from: 'bloc', clear: 1, init: { sec: 1, col: 0, m: 7 },
  view(s) {
    const C = ['#ff7a45', '#3ee6c4', '#38bdf8', '#fbbf24', '#d68bff', '#e05a6b', '#c5cde0'];
    return { status: 'Relié à l’autre bout', ok: 1, secs: [['Seul'], ["Entrée d'une chaîne"], ["Sortie d'une chaîne"]], live: 'Ta chaîne tourne pendant que tu règles.',
      card: entete(ic('gear_heart', 'l'), "Cœur d'Engrenage", 'Fabriqué par cette chaîne') + `<div class="lab">Couleur commune aux deux bouts</div><div class="sw">${C.map((c, i) => `<button style="background:${c}" class="${i === s.col ? 'on' : ''}" data-a="col:${i}" aria-label="Couleur ${i + 1}"></button>`).join('')}</div><div class="gap" style="height:18px"></div><div class="lab">Ce que fait la chaîne : ${MN[s.m]}</div><div class="mach" style="grid-template-columns:repeat(4,1fr)">${MI.map((p, i) => `<button class="${i === s.m ? 'on' : ''}" data-a="m:${i}" aria-label="${MN[i]}">${i ? `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">${p}</svg>` : 'Auto'}</button>`).join('')}</div>`,
      say: 'Réglé tout de suite, rien à enregistrer.' };
  }, on(s, a, v) { if (a === 'col') s.col = +v; if (a === 'm') s.m = +v; }
};

S.fusion = {
  name: 'Noyau de Fusion', art: 'img/w-fusion.webp', obj: 1, world: 'img/w-palais.webp', from: 'bloc', init: { sec: 0 },
  view(s) {
    return { status: s.stop ? 'En pause' : 'Fusion en cours', ok: !s.stop, secs: [['Fusion'], ['Recettes', '9'], ['Améliorations']], bag: bag(), say: s.say, ...(s.sec ? soon(['', 'Recettes', 'Améliorations'][s.sec]) : {
      title: 'Fusion', body: `<div class="panel flow" style="padding:30px 0">${slots([['refined_fusionite', 2], ['stellar_alloy_ingot', 1], ['or', 4], ['sap_crystal', 8]], 3, 6)}<div class="arr"><i style="width:38%"></i></div>${slots([['fusion_alloy_ingot', 1]], 2, 4)}</div><div class="gap"></div><div class="rows">${[['Mana', '93,8k sur 1M', 9, 'bl'], ['Énergie', '187k sur 2M', 9.4, 'go2'], ['Rotation', '64 tr/min, il en faut 32', 100, '']].map(r => `<div class="panel" style="padding:11px 14px"><div style="display:flex;justify-content:space-between;margin-bottom:7px"><span>${r[0]}</span><span style="color:#8b97ad">${r[1]}</span></div>${bar(r[2], r[3])}</div>`).join('')}</div>`,
      card: entete(ic('fusion_alloy_ingot', 'l'), 'Alliage de Fusion', 'Reste 1 min 12') + kv('Mana', '40k') + kv('Énergie', '100k') + kv('Fait par cycle', '1'), go: ['pause', s.stop ? 'Reprendre la fusion' : 'Mettre en pause'] }) };
  }, on(s, a) { if (a === 'pause') { s.stop = !s.stop; s.say = s.stop ? 'Rien n’est perdu, la fusion attend.' : ''; } }
};

S.echange = {
  name: 'Échange', art: 'img/w-taverne.webp', world: 'img/w-taverne.webp', from: 'bloc', init: { sec: 0, q: 25 },
  view(s) {
    const side = (n, l, m, ok) => `<div class="panel"><div class="hd">${fc(n)}<span>${n === 'Lyra' ? 'Toi' : n}</span></div>${slots(l, 6, 24)}<div class="gap"></div>${kv('Éclats', pr(m))}<div style="padding-top:9px;font-size:12.5px;color:${ok ? '#3ee6c4' : '#8b97ad'}">${ok ? 'Prêt' : 'Modifie son offre'}</div></div>`;
    return { status: 'avec Orin', secs: [['Offres']], title: 'Offres', body: `<div class="two">${side('Lyra', [['diamant', 4], ['sap_crystal', 8]], s.q, s.ok)}${side('Orin', [['laiton', 64], ['warehouse_motor', 1], ['redstone', 32]], 0, 1)}</div>`, bag: bag(), say: s.say || 'Touche un objet du sac pour le proposer.',
      card: `<h3 class="tt">Ajouter des Éclats</h3><div class="gap"></div>${step(s.q)}<div class="gap"></div>${kv('Tu donnes', '12 objets')}${kv('Tu reçois', '97 objets')}`, alts: [['non', 'Annuler', 1]], go: ['ok', s.ok ? 'Prêt, on attend Orin' : "Accepter l'échange", '', s.ok] };
  }, on(s, a, v) { if (a === 'q') { s.q = clamp(s.q + v * 5, 0, 500); s.ok = 0; s.say = ''; } if (a === 'ok') { s.ok = 1; s.say = 'Échange fait dès que vous êtes deux.'; } if (a === 'non') { s.ok = 0; s.say = 'Rien n’a bougé.'; } }
};

S.voyage = {
  name: 'Destinations', art: 'img/w-pont.webp', world: 'img/w-pont.webp', from: 'bloc', init: { sec: 0, sel: 1 },
  view(s) {
    const D = [['Le Spawn', 'img/chronicles.webp', 0, 'Là où tout commence'], ['Le Marché', 'img/w-marche.webp', 10, 'Les Étals des joueurs'], ["L'Observatoire", 'img/w-observatoire.webp', 25, 'Au bord du vide'], ['Les Jardins', 'img/w-jardins.webp', 25, 'La Sève y chante encore'], ['Le Palais', 'img/w-palais.webp', 40, 'Le cœur de la Cité Figée'], ['La Taverne', 'img/w-taverne.webp', 0, 'Repas chaud, feu allumé']], d = D[s.sel];
    return { status: '6 lieux ouverts', secs: [['Tous les lieux', '6'], ['Mes maisons', '2']], title: 'Tous les lieux', ...(s.sec ? soon('Mes maisons') : {
      body: `<div class="grid" style="--n:2">${D.map((x, i) => `<button class="tile2 shot ${i === s.sel ? 'on' : ''}" data-a="sel:${i}"><span class="art" style="background-image:url(${x[1]})"></span><span class="t"><span class="tt">${x[0]}</span></span></button>`).join('')}</div>`,
      card: `<div class="pic" style="background-image:url(${d[1]})"></div><h3 class="tt">${d[0]}</h3><p class="sub">${d[3]}</p><div class="gap"></div>${kv('Voyage', d[2] ? pr(d[2]) : 'Gratuit')}${kv('Départ', 'reste immobile 3 s')}`, say: s.say, go: ['partir', 'Voyager', d[2] ? pr(d[2]) : ''] }) };
  }, on(s, a) { if (a === 'partir') s.say = 'Départ dans 3 s, ne bouge pas.'; if (a === 'sel') s.say = ''; }
};
