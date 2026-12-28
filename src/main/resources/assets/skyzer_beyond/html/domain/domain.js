/* Domaine : sa terre sur la carte, qui y entre, la Balise, les Parcelles. Le serveur revérifie tout ce qu'on demande ici. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, head, row, rows, chip, chips, flag, field, step } = Frame;
  const t = (k, ...a) => Kit.t('domain.ui.' + k, ...a), send = (a, p) => () => Kit.send(a, p || {}), key = (x, z) => x + ',' + z;
  const ICONS = {
    watch: 'M12 5C6 5 2.5 10 1.5 12 2.5 14 6 19 12 19s9.500-5 10.500-7C21.500 10 18 5 12 5Zm0 11a4 4 0 1 1 0-8 4 4 0 0 1 0 8Zm0-2.200a1.800 1.800 0 1 0 0-3.600 1.800 1.800 0 0 0 0 3.600Z',
    anchor: 'M12 2a3 3 0 0 0-1.300 5.700V9H7v2.300h3.700v8C7.800 18.800 5.700 17 5.300 14.700L7 15l-3-4-3 4h1.800C3.300 19.300 7.300 22 12 22s8.700-2.700 9.200-7H23l-3-4-3 4 1.700-.3c-.4 2.300-2.500 4.100-5.400 4.600v-8H17V9h-3.700V7.700A3 3 0 0 0 12 2Zm0 1.900a1.100 1.100 0 1 1 0 2.200 1.100 1.100 0 0 1 0-2.200Z',
    veil: 'M20.500 14.500A9 9 0 0 1 9.500 3.500 9 9 0 1 0 20.500 14.500ZM17 3l.9 2.100L20 6l-2.100.9L17 9l-.9-2.100L14 6l2.100-.9Z',
    threshold: 'M5 21V8a7 7 0 0 1 14 0v13h-3V8a4 4 0 0 0-8 0v13Zm5 0v-9h4v9Z',
    outpost: 'M5 2v20h2.200v-8H20l-3.500-4.500L20 5H7.200V2Z',
    center: 'M11 1h2v4.100A7 7 0 0 1 18.900 11H23v2h-4.100A7 7 0 0 1 13 18.900V23h-2v-4.100A7 7 0 0 1 5.100 13H1v-2h4.100A7 7 0 0 1 11 5.100ZM12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10Zm0 3a2 2 0 1 1 0 4 2 2 0 0 1 0-4Z',
    place: 'M1 1h6.600v6.600H1Zm7.700 0h6.600v6.600H8.700Zm7.700 0H23v6.600h-6.600ZM1 8.700h6.600v6.600H1Zm15.400 0H23v6.600h-6.600ZM1 16.400h6.600V23H1Zm7.700 0h6.600V23H8.700Zm7.700 0H23V23h-6.600ZM12 9l3 3-3 3-3-3Z',
    grow: 'M1 9h14v14H1Zm15.500 0H23v6.500h-6.500ZM1 1h6.500v6.500H1Zm8 0h14v6.500H9Z'
  };
  const ACTIONS = ['build', 'interact', 'container', 'entity', 'item'], LEVELS = ['nobody', 'members', 'allies', 'everyone'], SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];
  const PHASES = { open: '#fbbf24', free: '#9aa7bd', leased: '#38bdf8', lent: '#34d399', grace: '#ef4444', sold: '#a78bfa' }, phase = p => p.open ? 'open' : p.phase;
  const glyph = (id, cls) => h('svg', { viewBox: '0 0 24 24', class: 'gl ' + (cls || '') }, h('path', { d: ICONS[id] }));
  const pips = (n, max) => h('span', { class: 'pips' }, Array.from({ length: max }, (_, i) => h('i', { class: i < n ? 'on' : '' })));

  let s = null, ui = null, picked = {}, mode = null, hover = null, drag = null, was = null, chosen = null;
  let own = {}, taken = {}, blocked = {}, bought = {}, canvas = null;
  const cam = { x: 0, z: 0, zoom: 1 }, grounds = [];

  // ---------------------------------------------------------------- choix sur la carte
  const count = () => Object.keys(picked).length, flat = () => Object.keys(picked).flatMap(k => k.split(',').map(Number));
  const unpick = () => { picked = {}; mode = null; };
  /* Ce que fait un clic sur sa propre terre : la garder en marche, la voiler, y tracer une Parcelle. */
  const tool = () => !s.domain.manage || !ui.map || ui.map === 'all' ? null : ui.map === 'draw' ? 'plot' : ui.map;
  function index(m) {
    own = {}; taken = {}; blocked = {}; bought = {};
    m.areas.forEach(a => { for (let i = 0; i < a.cells.length; i += 2) { const k = key(a.cells[i], a.cells[i + 1]); taken[k] = a; if (a.mine) { own[k] = true; } } });
    for (let i = 0; i < (m.blocked || []).length; i += 2) { blocked[key(m.blocked[i], m.blocked[i + 1])] = true; }
    for (let i = 0; i < (m.bought || []).length; i += 3) { bought[key(m.bought[i], m.bought[i + 1])] = m.bought[i + 2]; }
  }
  function can(x, z) {
    const k = key(x, z);
    if (!s.domain.manage) { return null; }
    if (tool()) { return own[k] ? tool() : null; }
    if (ui.at !== 'land') { return null; }
    if (own[k]) { return bought[k] !== undefined && mode !== 'buy' ? 'release' : null; }
    return !taken[k] && !blocked[k] && mode !== 'release' && SIDES.some(d => { const n = key(x + d[0], z + d[1]); return own[n] || picked[n]; }) ? 'buy' : null;
  }
  /* Retirer une case peut en laisser d'autres sans attache : elles partent avec elle. */
  function prune() {
    if (mode === 'buy') {
      const reach = {}, around = k => { const p = k.split(','); return SIDES.map(d => key(+p[0] + d[0], +p[1] + d[1])); };
      const todo = Object.keys(picked).filter(k => around(k).some(n => own[n]));
      todo.forEach(k => { reach[k] = true; });
      while (todo.length) { around(todo.pop()).forEach(n => { if (picked[n] && !reach[n]) { reach[n] = true; todo.push(n); } }); }
      picked = reach;
    }
    if (!count()) { mode = null; }
  }
  function toggle(x, z, adding) {
    const k = key(x, z);
    if (picked[k]) { if (!adding) { delete picked[k]; prune(); } return; }
    const kind = can(x, z);
    if (kind && count() < 128) { mode = kind; picked[k] = true; }
  }
  /* Une Parcelle est un rectangle : tout ce qui est entre les deux coins vient avec. */
  function rect(a, b) {
    picked = {}; mode = 'plot';
    for (let x = Math.min(a[0], b[0]); x <= Math.max(a[0], b[0]); x++) { for (let z = Math.min(a[1], b[1]); z <= Math.max(a[1], b[1]); z++) { if (!own[key(x, z)]) { unpick(); return; } picked[key(x, z)] = true; } }
  }
  function why(x, z) {
    const k = key(x, z), a = taken[k];
    if (ui.map === 'all') { return; }
    if (tool()) { Frame.say(t('mark'), true); return; }
    if (own[k]) { if (!count()) { Frame.say(t('core')); } } else { Frame.say(a ? a.title : t(blocked[k] ? 'blocked' : 'msg.not_touching'), true); }
  }

  // ---------------------------------------------------------------- la carte
  const scale = (w, hh) => Math.max(w, hh) / (2 * s.map.r + 1) * cam.zoom;
  function clamp() {
    if (!canvas || !canvas.clientWidth) { return; }
    const m = s.map, k = scale(canvas.clientWidth, canvas.clientHeight), keep = (v, c, half) => Math.max(c - m.r + half, Math.min(c + m.r + 1 - half, v));
    cam.x = keep(cam.x, m.x, canvas.clientWidth / 2 / k); cam.z = keep(cam.z, m.z, canvas.clientHeight / 2 / k);
  }
  function look(x, z, zoom) { cam.x = x; cam.z = z; cam.zoom = zoom || cam.zoom; clamp(); }
  function zoom(f, px, pz) {
    const w = canvas.clientWidth, hh = canvas.clientHeight, a = scale(w, hh), dx = (px === undefined ? w / 2 : px) - w / 2, dz = (pz === undefined ? hh / 2 : pz) - hh / 2;
    cam.zoom = Math.max(1, Math.min(5, cam.zoom * f));
    const b = scale(w, hh); cam.x += dx / a - dx / b; cam.z += dz / a - dz / b; clamp(); paint();
  }
  /* Le serveur ne montre qu'une fenêtre autour du centre : en sortir en demande une autre. */
  function settle() {
    const x = Math.floor(cam.x), z = Math.floor(cam.z);
    if (x !== s.map.x || z !== s.map.z) { Kit.send('pan', { x: x, z: z }); } else { clamp(); paint(); }
  }
  function ground(m) {
    const n = 2 * m.r + 1, url = m.here ? 'mod://skyzer_beyond/terrain/' + (m.x - m.r) + '_' + (m.z - m.r) + '_' + n + '.png' : '', last = grounds[grounds.length - 1];
    if (last && last.url === url) { return; }
    if (!url) { grounds.length = 0; return; }
    const g = { url: url, x: m.x - m.r, z: m.z - m.r, n: n, img: new Image() };
    g.img.onload = () => { g.ok = true; while (grounds.length && grounds[0] !== g) { grounds.shift(); } paint(); minis(); };
    g.img.src = url + '?v=' + Date.now(); grounds.push(g); // l'ancienne vue reste dessous le temps du chargement
  }

  function draw(cv, x0, z0, k, o) {
    const dpr = window.devicePixelRatio || 1, w = cv.clientWidth, hh = cv.clientHeight, g = cv.getContext('2d'), m = s.map, d = s.domain;
    if (!w || !hh) { return; }
    if (cv.width !== Math.round(w * dpr) || cv.height !== Math.round(hh * dpr)) { cv.width = Math.round(w * dpr); cv.height = Math.round(hh * dpr); }
    g.setTransform(dpr, 0, 0, dpr, 0, 0); g.clearRect(0, 0, w, hh); g.globalAlpha = 1;
    const X = x => (x - x0) * k + w / 2, Z = z => (z - z0) * k + hh / 2;
    g.imageSmoothingEnabled = false;
    grounds.forEach(a => { if (a.ok) { g.drawImage(a.img, X(a.x), Z(a.z), a.n * k, a.n * k); } });
    const left = Math.floor(x0 - w / 2 / k), right = Math.ceil(x0 + w / 2 / k), top = Math.floor(z0 - hh / 2 / k), low = Math.ceil(z0 + hh / 2 / k), seen = (x, z) => x >= left && x <= right && z >= top && z <= low;
    g.lineWidth = 1; g.strokeStyle = 'rgba(8,12,22,.28)'; g.beginPath();
    for (let x = left; x <= right; x++) { const p = Math.round(X(x)) + .5; g.moveTo(p, 0); g.lineTo(p, hh); }
    for (let z = top; z <= low; z++) { const p = Math.round(Z(z)) + .5; g.moveTo(0, p); g.lineTo(w, p); }
    g.stroke();
    Object.keys(blocked).forEach(b => {
      const p = b.split(','); if (!seen(+p[0], +p[1])) { return; }
      const a = X(+p[0]), c = Z(+p[1]);
      g.fillStyle = 'rgba(8,10,16,.5)'; g.fillRect(a, c, k, k); g.strokeStyle = 'rgba(255,255,255,.16)'; g.beginPath(); g.moveTo(a, c + k); g.lineTo(a + k, c); g.stroke();
    });
    m.areas.forEach(a => {
      const inside = new Set(); let sx = 0, n = 0, high = 1e9;
      for (let i = 0; i < a.cells.length; i += 2) { inside.add(key(a.cells[i], a.cells[i + 1])); }
      g.fillStyle = g.strokeStyle = a.color;
      for (let i = 0; i < a.cells.length; i += 2) {
        const x = a.cells[i], z = a.cells[i + 1], p = X(x), q = Z(z);
        sx += x + .5; n++; high = Math.min(high, z);
        g.globalAlpha = a.mine ? .42 : .34; g.fillRect(p, q, k + .5, k + .5);
        g.globalAlpha = 1; g.lineWidth = a.mine ? 3 : 2; g.beginPath();
        [[0, -1, 0, 0, 1, 0], [0, 1, 0, 1, 1, 1], [-1, 0, 0, 0, 0, 1], [1, 0, 1, 0, 1, 1]].forEach(e => { if (!inside.has(key(x + e[0], z + e[1]))) { g.moveTo(p + e[2] * k, q + e[3] * k); g.lineTo(p + e[4] * k, q + e[5] * k); } });
        g.stroke();
      }
      if (!a.mine && !o.mini) { words(g, a.title, X(sx / n), Z(high) - 8); }
    });
    if (d.manage) {
      d.plots.forEach(p => {
        const on = o.plot === p.id, a = X(p.x / 16), b = Z(p.z / 16), pw = Math.max(5, p.sx / 16 * k), pz = Math.max(5, p.sz / 16 * k);
        g.fillStyle = PHASES[phase(p)]; g.globalAlpha = o.plots ? .55 : .3; g.fillRect(a, b, pw, pz);
        g.globalAlpha = 1; g.lineWidth = on ? 3 : 1.5; g.strokeStyle = on ? '#fff' : PHASES[phase(p)]; g.strokeRect(a, b, pw, pz);
        if (o.plots && !o.mini && pw > 18) { words(g, p.name, a + pw / 2, pw > 90 ? b + pz / 2 + 4 : b + pz + 13); } // trop petite : son nom dessous
      });
      const marks = o.mark === 'anchor' ? d.anchored : o.mark === 'veil' ? d.veiled : [];
      for (let i = 0; i < marks.length; i += 2) {
        g.fillStyle = 'rgba(8,10,16,.6)'; g.fillRect(X(marks[i]) + 2, Z(marks[i + 1]) + 2, k - 4, k - 4);
        g.save(); g.translate(X(marks[i]) + k * .16, Z(marks[i + 1]) + k * .16); g.scale(k * .68 / 24, k * .68 / 24); g.fillStyle = '#ffc9a8'; g.fill(new Path2D(ICONS[o.mark])); g.restore();
      }
    }
    if (!o.mini) {
      const bad = mode === 'release';
      Object.keys(picked).forEach(c => { const p = c.split(','), a = X(+p[0]), b = Z(+p[1]); g.fillStyle = bad ? 'rgba(239,68,68,.55)' : 'rgba(255,122,69,.6)'; g.fillRect(a + 1, b + 1, k - 2, k - 2); g.strokeStyle = bad ? '#ff9c9c' : '#ffc9a8'; g.lineWidth = 2; g.strokeRect(a + 2, b + 2, k - 4, k - 4); });
      if (hover && !(drag && drag.pan)) { g.strokeStyle = picked[key(hover[0], hover[1])] || can(hover[0], hover[1]) ? '#fff' : 'rgba(255,255,255,.35)'; g.lineWidth = 2; g.strokeRect(X(hover[0]) + 1, Z(hover[1]) + 1, k - 2, k - 2); }
    }
    // la Balise, puis le joueur
    const bx = X(m.bx + .5), bz = Z(m.bz + .5);
    g.fillStyle = '#fff'; g.strokeStyle = '#0b0f1a'; g.lineWidth = 2; g.beginPath(); g.moveTo(bx, bz - 9); g.lineTo(bx + 7, bz); g.lineTo(bx, bz + 9); g.lineTo(bx - 7, bz); g.closePath(); g.stroke(); g.fill();
    if (m.here) { g.fillStyle = '#3ee6c4'; g.beginPath(); g.arc(X(m.px + .5), Z(m.pz + .5), 5, 0, 7); g.stroke(); g.fill(); }
    if (!o.mini) {
      const a = hover && taken[key(hover[0], hover[1])], text = hover && !(drag && drag.pan) ? a && !a.mine ? a.title : blocked[key(hover[0], hover[1])] ? t('blocked') : '' : '';
      if (text) { g.font = "12.5px 'Segoe UI', system-ui, sans-serif"; const tw = Math.min(w - 40, g.measureText(text).width); g.fillStyle = 'rgba(6,9,17,.92)'; g.fillRect(12, hh - 36, tw + 18, 24); g.fillStyle = '#e8eefc'; g.textAlign = 'left'; g.fillText(text, 21, hh - 19.5, w - 40); }
      g.font = '600 12px Cinzel, Georgia, serif'; g.textAlign = 'center'; g.fillStyle = '#ffc9a8'; g.strokeStyle = 'rgba(6,9,17,.8)'; g.lineWidth = 3;
      g.strokeText(t('north'), w - 20, hh - 14); g.fillText(t('north'), w - 20, hh - 14); g.beginPath(); g.moveTo(w - 20, hh - 40); g.lineTo(w - 15, hh - 28); g.lineTo(w - 25, hh - 28); g.closePath(); g.stroke(); g.fill();
    }
  }
  function words(g, text, x, y) {
    g.font = "600 12px 'Segoe UI', system-ui, sans-serif"; g.textAlign = 'center'; g.lineWidth = 3; g.strokeStyle = 'rgba(6,9,17,.85)'; g.fillStyle = '#fff';
    g.strokeText(text, x, y); g.fillText(text, x, y);
  }
  function paint() {
    if (!canvas || !canvas.isConnected || !s.map) { return; }
    draw(canvas, cam.x, cam.z, scale(canvas.clientWidth, canvas.clientHeight), { mark: ui.map, plots: ui.map === 'all', plot: ui.map === 'all' ? chosen : null });
  }
  function minis() {
    document.querySelectorAll('.mini canvas').forEach(c => {
      const p = s.domain && s.domain.plots.find(x => x.id === chosen); if (!p) { return; }
      const k = Math.max(9, Math.min(80, c.clientWidth / (p.sx / 16 + 3), c.clientHeight / (p.sz / 16 + 1.4)));
      draw(c, (p.x + p.sx / 2) / 16, (p.z + p.sz / 2) / 16, k, { mini: true, plots: true, plot: p.id });
    });
  }

  function cell(e) {
    const b = canvas.getBoundingClientRect(), k = scale(b.width, b.height);
    return [Math.floor((e.clientX - b.left - b.width / 2) / k + cam.x), Math.floor((e.clientY - b.top - b.height / 2) / k + cam.z)];
  }
  function down(e) {
    if (!s || !s.map) { return; }
    const c = cell(e), k = key(c[0], c[1]), kind = e.button ? null : can(c[0], c[1]), pan = { pan: true, x: e.clientX, y: e.clientY, cx: cam.x, cz: cam.z, at: c, button: e.button };
    Frame.say('');
    if (kind && tool()) { picked = { [k]: true }; mode = kind; drag = { last: k, from: c }; } // une Parcelle, ou des chunks à marquer
    else if (!e.button && picked[k] && ui.at === 'land') { toggle(c[0], c[1], false); drag = null; }
    else if (kind) { toggle(c[0], c[1], true); drag = { last: k }; }
    else { drag = pan; }
    Frame.redraw();
  }
  function move(e) {
    if (!canvas || !canvas.isConnected || !s || !s.map) { return; }
    if (drag && drag.pan) {
      const k = scale(canvas.clientWidth, canvas.clientHeight), dx = e.clientX - drag.x, dz = e.clientY - drag.y;
      if (drag.moved || Math.abs(dx) + Math.abs(dz) > 4) { drag.moved = true; canvas.classList.add('pan'); cam.x = drag.cx - dx / k; cam.z = drag.cz - dz / k; paint(); }
      return;
    }
    if (e.target !== canvas) { if (hover) { hover = null; paint(); } return; }
    const c = cell(e), k = key(c[0], c[1]);
    if (hover && key(hover[0], hover[1]) === k) { return; }
    hover = c; canvas.style.cursor = picked[k] || can(c[0], c[1]) ? 'pointer' : '';
    if (!drag || drag.last === k) { paint(); return; }
    drag.last = k;
    if (drag.from && tool() === 'plot') { rect(drag.from, c); } else if (drag.from) { if (own[k]) { picked[k] = true; } } else { toggle(c[0], c[1], true); }
    Frame.redraw();
  }
  function up() {
    const d = drag; drag = null;
    if (!d || !canvas) { return; }
    canvas.classList.remove('pan');
    if (d.moved) { settle(); return; }
    if (d.pan) {
      if (d.button) { return; }
      const x = d.at[0], z = d.at[1], on = ui.at === 'plots' && ui.map === 'all' ? s.domain.plots.filter(p => x >= p.x >> 4 && x <= p.x + p.sx - 1 >> 4 && z >= p.z >> 4 && z <= p.z + p.sz - 1 >> 4) : [];
      if (on.length) { choose(on[(on.findIndex(p => p.id === chosen) + 1) % on.length].id); } else if (s.domain.manage) { why(x, z); }
    } else if (d.from && count() && mode !== 'plot') { Kit.send('mark', { id: mode, chunks: flat() }); unpick(); Frame.redraw(); }
  }
  function mount(box) {
    if (!box.firstChild) {
      const c = h('canvas', { id: 'map' });
      c.addEventListener('mousedown', down);
      c.addEventListener('wheel', e => { const b = c.getBoundingClientRect(); zoom(e.deltaY < 0 ? 1.25 : .8, e.clientX - b.left, e.clientY - b.top); }, { passive: true });
      c.addEventListener('mouseleave', () => { hover = null; paint(); });
      box.appendChild(c); canvas = c; clamp();
    }
    canvas = box.firstChild; paint();
  }
  addEventListener('mousemove', move); addEventListener('mouseup', up);
  addEventListener('resize', () => { if (s && s.map) { clamp(); paint(); minis(); } });

  function onMap(v) {
    const m = s.map;
    v.over = true; v.body = h('div', { class: 'map', keep: true, key: 'map', draw: mount });
    v.tools = [v.tools || null, chip('−', () => zoom(.7), { tip: t('zoom_out'), cls: 'sq' }), chip('+', () => zoom(1.4), { tip: t('zoom_in'), cls: 'sq' }),
      chip(glyph('center'), () => { cam.zoom = 1; cam.x = m.bx + .5; cam.z = m.bz + .5; settle(); }, { tip: t('center'), cls: 'sq' })];
  }

  // ---------------------------------------------------------------- terre
  function land(d, v) {
    onMap(v);
    if (!d.manage) { v.card = [h('h3', { class: 'tt', text: d.title }), gap(), kv(t('size'), String(d.size))]; return; }
    const n = count(), add = mode === 'buy' ? n : mode === 'release' ? -n : 0, after = d.total + add, u = d.upkeep, part = x => Math.max(0, Math.min(100, x / d.max * 100)) + '%', weekly = u.weekly + add * u.each;
    v.card = [h('h3', { class: 'tt', text: n ? t(n > 1 ? 'picked_n' : 'picked_1', n) : t('pick_land') }), n ? null : h('div', { class: 'sub', text: t('hint') }), gap(),
      kv(t('size'), h('span', { class: after > d.max ? 'bad' : '' }, after + ' / ' + d.max)),
      h('div', { class: 'gauge' }, h('i', { style: { width: part(Math.min(d.total, after)) } }), n ? h('u', { class: add < 0 ? 'less' : '', style: { width: part(n) } }) : null),
      kv(t(d.crew ? 'vault' : 'balance'), price(d.balance)), n ? null : kv(t('next'), price(d.prices[0])),
      u.on && weekly > 0 ? kv(t('upkeep_week'), price(weekly)) : null, u.on && u.weekly && !n && u.stage === 'paid' ? kv(t('paid'), t('days_left', u.paidIn)) : null];
    if (!n) { v.card.push(gap(), kv(t('here_n'), String(d.size)), kv(t('beacons'), d.beacons + ' / ' + d.maxBeacons)); }
    if (n) { v.alts = [{ label: t('unpick'), do: () => { unpick(); Frame.redraw(); } }]; }
    if (n && mode === 'buy') {
      const total = d.prices[n - 1];
      v.go = { label: t(n > 1 ? 'buy_n' : 'buy'), note: price(total), off: total > d.balance || after > d.max, do: () => Kit.send('buy', { chunks: flat(), total: total }) };
      if (total > d.balance) { v.say = { text: t(d.crew ? 'msg.vault_poor' : 'msg.too_poor'), bad: true }; } else if (after > d.max) { v.say = { text: t('msg.too_big', d.max), bad: true }; }
    } else if (n) {
      v.card.push(kv(t('refunded'), price(Object.keys(picked).reduce((a, k) => a + bought[k], 0))));
      v.go = { label: t('release'), sure: true, do: () => Kit.send('release', { chunks: flat() }) };
    } else if (u.weekly && u.payable) {
      const w = Math.max(1, Math.min(ui.weeks || 1, u.payable)), sum = w * u.weekly;
      v.card.push(lab(t(u.stage === 'paid' ? 'ahead' : 'late')), step(w, x => { ui.weeks = x; Frame.redraw(); }, { max: u.payable, show: t('weeks', w) }));
      v.go = { label: t('pay_upkeep'), note: price(sum), off: sum > d.balance, do: () => Kit.send('pay', { weeks: w, total: sum }) };
    } else { v.go = { label: t('buy'), off: true }; }
  }

  // ---------------------------------------------------------------- accès
  /* Un coffre se verrouille en le regardant : l'écran s'ouvre par-dessus, le regard reste. */
  function locks(d) {
    const look = d.manage && d.crew ? [['me', {}]].concat(['member', 'second', 'captain'].map(r => ['rank.' + r, { rank: r }])) : [['me', {}]];
    return [d.manage ? lab(t('locks')) : null, d.locks.length ? rows(d.locks.map(x => row({ key: x.x + ',' + x.y + ',' + x.z, cls: 'thin', name: x.name || t('rank.' + x.rank), sub: x.x + ', ' + x.y + ', ' + x.z, right: chip(t('unlock'), send('unlock', { x: x.x, y: x.y, z: x.z })) }))) : null,
      gap(), lab(t('lock_look')), chips(look.map(l => chip(l[0] === 'me' ? t('lock_me') : t(l[0]), send('lock', l[1]))))];
  }
  function access(d, v) {
    const names = [d.crew ? 'captain' : 'me', 'members', 'allies', 'everyone'], put = (a, i) => () => Kit.send('level', { action: a, level: LEVELS[i] });
    v.body = [h('div', { class: 'who4' }, h('div', { class: 'line4 th' }, h('span', {}), names.map(n => h('span', { text: t('col.' + n) }))),
      ACTIONS.map(a => { const now = LEVELS.indexOf(d.levels[a]);
        // la dernière case cochée se décoche ; toute autre devient le nouveau niveau
        return h('div', { class: 'line4', key: a }, h('span', { text: t('action.' + a) }), LEVELS.map((l, i) => h('button', { class: 'tog' + (i <= now ? ' on' : ''), disabled: !i && !now, role: 'switch', 'aria-checked': i <= now ? 'true' : 'false', 'aria-label': t('col.' + names[i]), on: { click: put(a, i === now ? i - 1 : i) } })));
      })),
      locks(d)];
    const who = d.grants.find(x => x.id === ui.guest), may = who ? who.may : ui.may || ACTIONS;
    const flip = a => () => { const next = ACTIONS.filter(b => b === a ? !may.includes(b) : may.includes(b)); if (!next.length) { return; } if (who) { Kit.send('grant_may', { id: who.id, actions: next }); } else { ui.may = next; Frame.redraw(); } };
    const rights = rows(ACTIONS.map(a => flag(t('action.' + a), may.includes(a), flip(a))));
    v.cardKey = who ? who.id : 'guests';
    v.card = [h('h3', { class: 'tt', text: t('guests') }), gap(),
      d.grants.length ? rows(d.grants.map(x => row({ key: x.id, name: x.name, sub: x.days ? t('days_left', x.days) : t('forever'), on: x === who, do: () => { ui.guest = x === who ? null : x.id; Frame.redraw(); }, right: chip(t('remove'), send('revoke', { id: x.id })) }))) : h('div', { class: 'sub', text: t('no_guest') })];
    if (who) { v.card.push(gap(), lab(t('guest_may')), rights); v.alts = [{ label: t('back'), do: () => { ui.guest = null; Frame.redraw(); } }]; return; }
    v.card.push(
      gap(), lab(t('invite_new')), h('div', { class: 'line' }, field('guest', { hint: t('player'), max: 16 }), field('days', { hint: t('days'), max: 3, cls: 'short', tip: t('days_tip') })), gap(), rights);
    v.go = { label: t('allow'), off: !ui.f.guest, do: () => { Kit.send('grant', { name: ui.f.guest || '', days: parseInt(ui.f.days, 10) || 0, actions: may }); ui.f.guest = ui.f.days = ''; } };
  }

  // ---------------------------------------------------------------- Balise
  function beacon(d, v) {
    const u = d.upgrades.find(x => x.id === ui.up) || d.upgrades.find(x => x.level < x.max) || d.upgrades[0], top = head({ icon: glyph(u.id, 'l' + (u.level ? ' has' : '')), title: t('up.' + u.id), sub: pips(u.level, u.max) });
    const open = id => () => { ui.map = id; unpick(); Frame.redraw(); };
    v.cardKey = u.id;
    if (ui.map) {
      v.title = t('up.' + ui.map); onMap(v);
      v.card = [top, h('p', { class: 'txt', text: t('mark') }), gap(), kv(t(ui.map === 'anchor' ? 'kept' : 'veiled'), ui.map === 'anchor' ? d.anchored.length / 2 + ' / ' + d.loadable : String(d.veiled.length / 2))];
      v.alts = [{ label: t('back'), do: open(null) }];
      return;
    }
    if (d.suspended) { v.say = { text: t('suspended'), bad: true }; }
    v.body = rows(d.upgrades.map(x => row({ key: x.id, icon: glyph(x.id, x.level ? 'has' : ''), name: t('up.' + x.id), sub: t('up.' + x.id + '.does'), right: pips(x.level, x.max), on: x === u, do: () => { ui.up = x.id; Frame.redraw(); } })));
    v.card = [top,
      u.id === 'anchor' && d.loadable ? [kv(t('kept'), d.anchored.length / 2 + ' / ' + d.loadable), kv(t('running'), String(d.loaded)), chips(chip(t('choose_map'), open('anchor')))] : null,
      u.id === 'veil' && u.level ? [kv(t('veiled'), String(d.veiled.length / 2)), chips(chip(t('choose_map'), open('veil')))] : null,
      u.id === 'threshold' && u.level ? [lab(t('welcome')), field('welcome', { start: d.welcome, max: 120, area: true }), chips(chip(t('save'), () => Kit.send('welcome', { text: ui.f.welcome === undefined ? d.welcome : ui.f.welcome }), { off: ui.f.welcome === undefined || ui.f.welcome === d.welcome })), gap(),
        d.arrival ? kv(t('arrival'), d.arrival) : null, chips(chip(t(d.arrival ? 'arrival_move' : 'arrival_set'), send('arrival')))] : null,
      u.id === 'watch' && u.level > 1 ? [lab(t('visits')), d.visits.length ? d.visits.map(x => kv(x.name, Frame.ago(x.ago))) : h('div', { class: 'sub', text: t('no_visit') })] : null];
    if (!u.parts) { v.card.push(gap(), h('p', { class: 'good', text: t('msg.upgrade_max') })); return; }
    v.card.push(gap(), lab(t('up.needs')), rows(u.parts.map(p => row({ key: p.item.id, icon: icon(p.item), item: p.item, name: p.item.name, right: h('span', { class: p.have < p.count ? 'bad' : 'good', text: p.have + ' / ' + p.count }) }))));
    v.go = { label: t(u.level ? 'up.raise' : 'up.get'), note: price(u.cents), off: d.suspended || u.cents > d.balance || u.parts.some(p => p.have < p.count), do: send('upgrade', { id: u.id }) };
  }

  // ---------------------------------------------------------------- Parcelles
  function choose(id) { chosen = id; ui.kind = null; ui.f = {}; Frame.redraw(); }
  function plots(d, v) {
    const p = d.plots.find(x => x.id === chosen) || d.plots.find(x => x.late || x.phase === 'grace') || d.plots[0], open = m => () => { ui.map = m; unpick(); if (m === 'all' && p) { look((p.x + p.sx / 2) / 16, (p.z + p.sz / 2) / 16, Math.max(cam.zoom, 2)); } Frame.redraw(); };
    chosen = p ? p.id : null;
    if (!p) { ui.map = 'draw'; } // rien à montrer : on trace la première
    if (ui.map === 'draw') {
      const xs = Object.keys(picked).map(k => +k.split(',')[0]), zs = Object.keys(picked).map(k => +k.split(',')[1]), side = l => (Math.max(...l) - Math.min(...l) + 1) * 16, ok = mode === 'plot' && count();
      v.title = t('plot.new'); onMap(v);
      v.card = [h('h3', { class: 'tt', text: ui.f.plotname || t('plot.new') }), h('div', { class: 'sub', text: (p ? '' : t('plot.none') + ' ') + t('plot.drag') }), gap(), kv(t('plot.size'), ok ? side(xs) + ' × ' + side(zs) : '—'), gap(), lab(t('plot.name')), field('plotname', { max: 24 }), gap(), lab(t('plot.smaller')), chips(chip(t('plot.in_world'), send('plot_draw')))];
      v.alts = p ? [{ label: t('back'), do: open(null) }] : null;
      v.go = { label: t('plot.create'), off: !ok, do: () => { Kit.send('plot_map', { chunks: flat(), name: ui.f.plotname || '' }); ui.f.plotname = ''; ui.map = null; unpick(); } };
      return;
    }
    const all = ui.map === 'all', what = x => x.open ? t(x.offer === 'rent' ? 'plot.for_rent' : 'plot.for_sale') : t('plot.' + x.phase) + (x.holder ? ', ' + x.holder : '');
    v.tools = [chip(t(all ? 'plot.list' : 'plot.map'), open(all ? null : 'all')), all ? null : chip(t('plot.new'), open('draw'))];
    if (all) { onMap(v); } else {
      v.body = rows(d.plots.map(x => row({ key: x.id, icon: h('i', { class: 'key', style: { background: PHASES[phase(x)] } }), name: x.name, sub: what(x), on: x === p, due: x.late || x.phase === 'grace', do: () => choose(x.id),
        right: x.open ? price(x.price) : x.phase === 'leased' ? price(x.rent) : null })));
    }
    parcel(p, v, what(p));
    if (!all) { v.card.unshift(h('div', { class: 'pic mini', keep: true, key: 'm' + p.id, tip: t('plot.map'), on: { click: open('all') }, draw: e => { if (!e.firstChild) { e.appendChild(h('canvas')); } minis(); } })); }
  }
  function parcel(p, v, what) {
    const free = !p.open && p.phase === 'free', size = p.sx + ' × ' + p.sz + ' × ' + p.sy;
    const week = c => h('span', {}, price(c), h('span', { class: 'lab0', text: ' ' + t('a_week') }));
    v.cardKey = p.id; v.card = [h('h3', { class: 'tt', text: p.name }), h('div', { class: 'sub', text: free ? what + ', ' + size : what }), gap(), free ? null : kv(t('plot.size'), size)];
    if (p.phase === 'leased') {
      v.card.push(kv(t('plot.rent'), week(p.rent)), p.late ? kv(t('plot.next_rent'), h('span', { class: 'bad', text: t('plot.late') })) : null, kv(t('plot.lease_end'), t('days_left', p.endIn)), gap(),
        flag(t('plot.renew'), p.renewable, send('plot_renew', { id: p.id, on: !p.renewable })));
    } else if (p.phase === 'lent') { v.card.push(h('p', { class: 'txt', text: t('plot.lent_tip') })); v.alts = [{ label: t('plot.take_back_go'), sure: true, do: send('plot_take', { id: p.id }) }];
    } else if (p.phase === 'grace') { v.card.push(kv(t('plot.grace'), h('span', { class: 'bad', text: t('days_left', p.graceIn) }))); }
    else if (p.phase === 'sold') { v.card.push(kv(t('plot.owner'), p.holder)); }
    else if (p.open) {
      const rent = p.offer === 'rent';
      v.card.push(kv(t(rent ? 'plot.rent' : 'plot.price'), rent ? week(p.price) : price(p.price)), rent ? kv(t('plot.length'), t('weeks', p.weeks)) : null, rent && p.deposit ? kv(t('plot.deposit'), price(p.deposit)) : null);
      v.alts = [{ label: t('plot.withdraw'), do: send('plot_offer', { id: p.id, offer: 'none' }) }];
    } else {
      const sale = ui.kind === 'sale', lend = ui.kind === 'lend', kind = k => () => { ui.kind = k; Frame.redraw(); }, weeks = ui.lease || 4;
      v.card.push(chips(chip(t('plot.to_rent'), kind('rent'), { on: !sale && !lend }), chip(t('plot.to_sell'), kind('sale'), { on: sale }), chip(t('plot.to_lend'), kind('lend'), { on: lend })));
      v.alts = [{ label: t('remove'), bad: true, sure: true, do: send('plot_delete', { id: p.id }) }];
      if (lend) {
        v.card.push(lab(t('player')), field('lendto', { max: 16 }), h('p', { class: 'txt', text: t('plot.lent_tip') }));
        v.go = { label: t('plot.to_lend'), off: !ui.f.lendto, do: () => { Kit.send('plot_lend', { id: p.id, name: ui.f.lendto }); ui.f.lendto = ''; } };
        return;
      }
      v.card.push(lab(t(sale ? 'plot.price' : 'plot.rent_week')), field('price', { max: 16 }),
        sale ? null : [lab(t('plot.length')), step(weeks, x => { ui.lease = x; Frame.redraw(); }, { max: 52, show: t('weeks', weeks) }), lab(t('plot.deposit')), field('deposit', { hint: '0', max: 16, tip: t('plot.deposit_tip') })]);
      v.go = { label: t(sale ? 'plot.to_sell' : 'plot.to_rent'), off: !ui.f.price, do: send('plot_offer', { id: p.id, offer: sale ? 'sale' : 'rent', price: ui.f.price || '', weeks: weeks, deposit: sale ? '' : ui.f.deposit || '' }) };
    }
  }

  // ---------------------------------------------------------------- réglages
  function more(d, v) {
    const some = Object.keys(bought).length, back = d.upkeep.prepaid + Object.keys(bought).reduce((a, k) => a + bought[k], 0);
    v.body = rows(flag(t('visible'), d.visible, send('visible', { on: !d.visible })), row({ name: t('borders'), do: send('borders') }));
    const name = ui.f.name === undefined ? d.name : ui.f.name;
    v.card = [h('h3', { class: 'tt', text: name || d.title }), gap(), lab(t('name')), field('name', { start: d.name, hint: d.ownerName, max: 24 }), gap(), kv(t('size'), String(d.size)), some ? [kv(t('bought_n'), String(some)), kv(t('refund_all'), price(back))] : null];
    v.alts = [some ? { label: t('free_all'), bad: true, sure: true, do: send('release_all') } : null, d.bring ? { label: t('bring'), sure: true, do: send('bring') } : null,
      d.giveBack ? { label: t('give_back', d.giveBack), sure: true, do: send('give_back') } : null];
    v.go = { label: t('save'), off: name === d.name, do: () => { Kit.send('name', { name: name }); delete ui.f.name; } };
  }

  // ---------------------------------------------------------------- page
  const mine = (d, v) => { v.body = locks(d); };
  const VIEWS = { land: land, access: access, beacon: beacon, plots: plots, more: more };
  const start = () => h('div', { class: 'start' }, [['craft', h('img', { src: 'mod://skyzer_beyond/domain/beacon.png', alt: '' })], ['place', glyph('place', 'land')], ['grow', glyph('grow', 'land')]].map((x, i) =>
    h('div', { class: 'panel' }, x[1], h('div', { class: 'tt', text: String(i + 1) }), h('div', { class: 'txt', text: t('start.' + x[0]) }))));

  Frame.page({
    art: 'mod://skyzer_beyond/pause/img/domain.webp', ui: { at: 'land', map: null },
    ready: x => !!(x && x.homes),
    state(x, u) {
      s = x; ui = u;
      const now = x.domain ? x.domain.id : null;
      if (was !== now) { unpick(); was = now; u.at = 'land'; u.map = u.up = u.kind = null; u.f = {}; chosen = null; cam.zoom = 1; if (x.map) { cam.x = x.map.x + .5; cam.z = x.map.z + .5; } }
      if (x.view && VIEWS[x.view] && x.domain && x.domain.manage) {
        u.at = x.view; u.map = null;
        if (x.view === 'plots' && x.message && x.message.ok && x.domain.plots.length) { chosen = x.domain.plots[x.domain.plots.length - 1].id; }
        delete x.view;
      }
      if (x.message) { Frame.say(x.message.text, !x.message.ok); if (x.message.ok) { unpick(); } }
      if (!x.map) { return; }
      index(x.map); ground(x.map);
      Object.keys(picked).forEach(k => { if (mode === 'buy' ? taken[k] || blocked[k] : mode === 'release' ? bought[k] === undefined : !own[k]) { delete picked[k]; } });
      prune();
      if (!(drag && drag.pan)) { clamp(); }
    },
    view(x, u) {
      const d = x.domain, name = Kit.t('book.tab.domain');
      if (!d) { return { name: name, title: t('start.title'), body: start() }; }
      const up = d.upkeep, late = d.manage && up.weekly && up.stage !== 'paid', at = d.manage && VIEWS[u.at] ? u.at : d.locks && u.at === 'locks' ? 'locks' : 'land', others = x.homes.filter(o => o.id !== d.id), twice = o => x.homes.filter(y => y.title === o.title).length > 1;
      const to = id => () => { u.at = id; u.map = null; if (mode !== 'buy' && mode !== 'release') { unpick(); } };
      const v = {
        name: name, at: at, title: at === 'locks' ? t('locks') : t('view.' + at), bad: !!late || d.endsIn !== undefined, status: d.endsIn !== undefined ? t('ends', d.endsIn) : late ? t('stage.' + up.stage) : d.title,
        nav: (d.manage ? [{ id: 'land', label: t('view.land'), note: d.total + '/' + d.max, due: !!late }, { id: 'access', label: t('view.access'), note: d.grants.length || null },
          { id: 'beacon', label: t('view.beacon'), note: d.upgrades.filter(o => o.level).length + '/' + d.upgrades.length }, { id: 'plots', label: t('view.plots'), note: d.plots.length || null, due: d.plots.some(p => p.late) }, { id: 'more', label: t('view.more') }] : d.locks ? [{ id: 'land', label: t('view.land') }, { id: 'locks', label: t('locks'), note: d.locks.length || null }] : [])
          .map(e => Object.assign(e, { do: to(e.id) })).concat(others.length ? [{ head: t('homes') }] : [], others.map(o => ({ id: o.id, label: twice(o) ? o.at : o.title, tip: twice(o) ? o.title : o.at, do: send('show', { id: o.id }) })))
      };
      (at === 'locks' ? mine : VIEWS[at])(d, v);
      return v;
    }
  });
})();
