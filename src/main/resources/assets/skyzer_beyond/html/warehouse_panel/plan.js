/* Plan de l'Entrepôt vu de dessus : rails, racks remplis selon leur contenu, Porteurs en direct, zones. Il remplit le milieu de la page.
 * Plan.node() : le canevas à poser ; Plan.robot, Plan.aisle : le choix ; Plan.painting : on trace la zone de ce Porteur. */
window.Plan = (function () {
  'use strict';
  const w = (k, ...a) => Kit.t('warehouse.' + k, ...a), TOP = 62, FOOT = 74, SIDE = 22, DIR = [[0, 1], [-1, 0], [0, -1], [1, 0]]; // sud, ouest, nord, est
  const RACK = '#33406a', FULL = '#fbbf24', RAIL = '#8fa3c4', BED = '#18233c', GRID = 'rgba(90,120,180,.12)', FOUND = '#ff7a45', FLOOR = '#0b101c';
  const NAMES = ['hub', 'garage', 'importer', 'exporter', 'station', 'coupler', 'output', 'registrar'];
  let canvas = null, g = null, W = 0, H = 0, view = { x: 0, z: 0, s: 16 }, touched = false, fitted = '', floor = 0, drag = null, seen = {}, asked = false, under = null;
  const P = { colors: ['#38bdf8', '#34d399', '#e879f9', '#facc15', '#fb7185', '#a3e635', '#818cf8', '#2dd4bf'], families: ['#d08a5b', '#9aa6b8', '#5fcf73', '#f0807a', '#6aa8f7', '#3fd0bd', '#c58bfa', '#66738c'],
    robot: null, aisle: null, painting: false, onPaint() {}, onPick() {}, onAisle() {} };

  const s = () => Kit.state || {}, map = () => s().map || { floors: [], rails: [], blocks: [] }, here = i => t => t[i] === floor;
  P.floor = f => { if (f !== undefined && f !== floor) { floor = f; P.draw(); } return floor; };
  P.colorOf = id => P.colors[Math.max(0, (s().robots || []).findIndex(r => r.id === id)) % P.colors.length];

  // Tout l'Entrepôt tient entre le titre et les jauges, tant qu'on n'a pas zoomé soi-même.
  function fit() {
    const all = map().rails.concat(map().blocks, s().racks || []);
    if (!all.length || !W) { return; }
    const xs = all.map(t => t[0]), zs = all.map(t => t[1]), low = l => l.reduce((a, b) => Math.min(a, b), 1e9), high = l => l.reduce((a, b) => Math.max(a, b), -1e9) + 1;
    const x0 = low(xs), x1 = high(xs), z0 = low(zs), z1 = high(zs), size = Math.max(3, Math.min(46, (W - 2 * SIDE) / (x1 - x0), (H - TOP - FOOT) / (z1 - z0)));
    view = { x: (x0 + x1) / 2, z: (z0 + z1) / 2 - (TOP - FOOT) / 2 / size, s: size };
  }
  const px = x => (x - view.x) * view.s + W / 2, pz = z => (z - view.z) * view.s + H / 2;
  function box(x, z, m, c) { g.fillStyle = c; g.fillRect(px(x + m), pz(z + m), (1 - 2 * m) * view.s, (1 - 2 * m) * view.s); }
  function edge(x, z, m, c, wide) { g.strokeStyle = c; g.lineWidth = wide; g.strokeRect(px(x + m), pz(z + m), (1 - 2 * m) * view.s, (1 - 2 * m) * view.s); }

  function rails() {
    const at = new Set(), list = map().rails.filter(here(2));
    list.concat(map().blocks.filter(here(2))).forEach(t => at.add(t[0] + ',' + t[1]));
    list.forEach(t => box(t[0], t[1], 0, BED));
    g.strokeStyle = RAIL; g.lineWidth = Math.max(1, view.s * .07);
    list.forEach(t => {
      const x = t[0] + .5, z = t[1] + .5; let any = false;
      DIR.forEach(d => {
        if (!at.has((t[0] + d[0]) + ',' + (t[1] + d[1]))) { return; }
        any = true;
        [-.22, .22].forEach(o => { g.beginPath(); g.moveTo(px(x + d[1] * o), pz(z + d[0] * o)); g.lineTo(px(x + d[0] * .5 + d[1] * o), pz(z + d[1] * .5 + d[0] * o)); g.stroke(); });
      });
      if (!any) { edge(t[0], t[1], .28, RAIL, 1); }
    });
    list.forEach(t => { if (t[3]) { sign(t, t[0] + .5, t[1] + .5); } });
  }
  // 1 pente, 2 monte-charge, 3 sens unique, 4 feu, 5 porte
  function sign(t, x, z) {
    const u = view.s, k = t[3];
    if (k === 2) { box(t[0], t[1], .16, '#26345c'); edge(t[0], t[1], .16, FULL, Math.max(1, u * .06)); }
    if (k === 5) { g.fillStyle = FULL; g.fillRect(px(x - .5), pz(z - .5), u, u * .1); g.fillRect(px(x - .5), pz(z + .4), u, u * .1); }
    if (k === 4) { [['#ef4444', -.2], ['#34d399', .2]].forEach(l => { g.fillStyle = l[0]; g.beginPath(); g.arc(px(x + l[1]), pz(z), u * .13, 0, 7); g.fill(); }); }
    if (k === 1 || k === 3) {
      const d = DIR[t[4]] || DIR[0]; g.fillStyle = k === 1 ? FULL : '#38bdf8'; g.beginPath();
      g.moveTo(px(x + d[0] * .32), pz(z + d[1] * .32)); g.lineTo(px(x - d[0] * .18 + d[1] * .3), pz(z - d[1] * .18 + d[0] * .3)); g.lineTo(px(x - d[0] * .18 - d[1] * .3), pz(z - d[1] * .18 - d[0] * .3)); g.fill();
    }
  }

  function racks(now) {
    const list = (s().racks || []).filter(here(2)), i = .16, side = 1 - 2 * i;
    list.forEach(r => {
      const part = r[5] ? r[4] / r[5] : 0;
      box(r[0], r[1], .04, P.families[r[7]] || RACK); box(r[0], r[1], i, '#111930');
      g.fillStyle = FULL; g.fillRect(px(r[0] + i), pz(r[1] + i + side * (1 - part)), side * view.s, side * part * view.s);
    });
    if (P.aisle !== null) { list.forEach(r => { if (r[6] === P.aisle) { edge(r[0], r[1], .02, '#fff', Math.max(1, view.s * .08)); } }); }
    (s().found || []).filter(here(2)).forEach(r => edge(r[0], r[1], -.04, FOUND, Math.max(2, view.s * (.12 + .06 * Math.sin(now / 200)))));
  }

  // la zone se lit sur les racks : ceux qui touchent ses rails prennent sa couleur
  function zones() {
    const all = s().zones || {};
    (s().robots || []).forEach(r => {
      const mine = r.id === P.robot, cells = (all[r.id] || []).filter(here(2)), c = P.colorOf(r.id);
      if (!cells.length || P.robot && !mine) { return; }
      const at = new Set(cells.map(x => x[0] + ',' + x[1]));
      g.globalAlpha = mine ? .42 : .2;
      cells.forEach(x => box(x[0], x[1], 0, c));
      (s().racks || []).filter(here(2)).forEach(k => { if (DIR.some(d => at.has((k[0] + d[0]) + ',' + (k[1] + d[1])))) { box(k[0], k[1], 0, c); } });
      g.globalAlpha = 1;
    });
  }

  // dans l'ordre de NAMES : fond, trait, signe
  const arrow = d => [[0, .3], [-.24, .02], [-.09, .02], [-.09, -.28], [.09, -.28], [.09, .02], [.24, .02]].map(p => [p[0], p[1] * d]);
  const KIND = [['#123c44', '#3ee6c4', [[-.26, 0], [-.08, -.2], [-.08, -.07], [.08, -.07], [.08, -.2], [.26, 0], [.08, .2], [.08, .07], [-.08, .07], [-.08, .2]]],
    ['#4b2c1c', '#fb923c', [[.08, -.32], [-.2, .06], [-.02, .06], [-.08, .32], [.2, -.08], [.02, -.08]]], ['#16345a', '#60a5fa', arrow(1)], ['#43204f', '#e879f9', arrow(-1)],
    ['#3a2a12', '#fbbf24', [[-.32, -.22], [.32, -.22], [.18, 0], [.1, 0], [.1, .16], [.24, .28], [-.24, .28], [-.1, .16], [-.1, 0], [-.18, 0]]],
    ['#2b1b3d', '#c084fc', [[-.3, -.1], [-.18, -.1], [-.18, -.3], [-.08, -.3], [-.08, -.1], [.08, -.1], [.08, -.3], [.18, -.3], [.18, -.1], [.3, -.1], [.2, .14], [.06, .2], [.06, .32], [-.06, .32], [-.06, .2], [-.2, .14]]],
    ['#0f3340', '#38bdf8', [[-.3, -.06], [-.12, -.06], [-.06, .06], [.06, .06], [.12, -.06], [.3, -.06], [.3, .28], [-.3, .28]]],
    ['#153a2c', '#34d399', [[-.05, .3], [-.05, .02], [-.26, -.2], [-.18, -.28], [0, -.1], [.18, -.28], [.26, -.2], [.05, .02], [.05, .3]]]];
  function block(t) {
    const k = KIND[t[3]] || KIND[0], x = px(t[0] + .5), z = pz(t[1] + .5), u = view.s;
    box(t[0], t[1], .04, k[0]); edge(t[0], t[1], .04, k[1], Math.max(1, u * .07));
    if (u < 11) { return; }
    g.fillStyle = k[1]; g.beginPath(); k[2].forEach(p => g.lineTo(x + p[0] * u, z + p[1] * u)); g.fill();
  }

  // Entre deux envois du serveur (un quart de seconde), le Porteur glisse.
  function robots(now) {
    let moving = false;
    (s().robots || []).forEach(r => {
      const key = r.x + ',' + r.z + ',' + r.yaw, o = seen[r.id] || (seen[r.id] = { x: r.x, z: r.z, yaw: r.yaw, fx: r.x, fz: r.z, fy: r.yaw, at: now, key: key });
      if (key !== o.key) { o.key = key; o.fx = o.x; o.fz = o.z; o.fy = o.yaw; o.at = now; }
      const turn = (r.yaw - o.fy + 540) % 360 - 180, k = Math.abs(r.x - o.fx) + Math.abs(r.z - o.fz) > 4 ? 1 : Math.min(1, (now - o.at) / 260);
      o.x = o.fx + (r.x - o.fx) * k; o.z = o.fz + (r.z - o.fz) * k; o.yaw = o.fy + turn * k; moving = moving || k < 1;
      if (r.floor !== floor) { return; }
      const u = Math.max(view.s, 15), bad = r.problem !== 'none';
      g.save(); g.translate(px(o.x), pz(o.z)); g.rotate((o.yaw + 180) * Math.PI / 180);
      g.fillStyle = '#060a14'; g.fillRect(-u * .42, -u * .46, u * .84, u * .92); g.fillStyle = P.colorOf(r.id); g.fillRect(-u * .33, -u * .37, u * .66, u * .74);
      g.fillStyle = '#060a14'; g.beginPath(); g.moveTo(0, -u * .27); g.lineTo(u * .2, u * .02); g.lineTo(-u * .2, u * .02); g.fill();
      if (r.load) { g.fillStyle = '#fff3c8'; g.fillRect(-u * .16, u * .1, u * .32, u * .18); }
      g.restore();
      if (r.id === P.robot || bad) { g.strokeStyle = bad ? '#ef4444' : '#fff'; g.lineWidth = 2; g.beginPath(); g.arc(px(o.x), pz(o.z), u * .72, 0, 7); g.stroke(); }
    });
    return moving;
  }

  // ce qu'on survole dit son nom
  const robotAt = p => (s().robots || []).find(r => r.floor === floor && Math.abs(r.x - p.x) < Math.max(.7, 9 / view.s) && Math.abs(r.z - p.z) < Math.max(.7, 9 / view.s));
  const at = (list, p) => (list || []).find(t => t[0] === Math.floor(p.x) && t[1] === Math.floor(p.z) && t[2] === floor);
  P.nameOf = r => r.name || w('panel.robot', (s().robots || []).indexOf(r) + 1);
  function label() {
    if (!under || drag) { return; }
    const r = robotAt(under), b = r ? null : at(map().blocks, under), k = r || b ? null : at(s().racks, under), text = r ? P.nameOf(r) : b ? w('plan.' + NAMES[b[3]]) : k ? w('plan.rack', k[4], k[5]) : '';
    if (!text) { return; }
    g.font = "12.5px 'Segoe UI', system-ui, sans-serif";
    const wide = g.measureText(text).width + 16, x = Math.max(4, Math.min(W - wide - 4, px(under.x) - wide / 2)), y = Math.max(4, pz(r ? r.z - .5 : Math.floor(under.z)) - 28);
    g.fillStyle = '#060911'; g.fillRect(x, y, wide, 22); g.strokeStyle = FOUND; g.lineWidth = 1; g.strokeRect(x + .5, y + .5, wide - 1, 21); g.fillStyle = '#e8eefc'; g.textBaseline = 'middle'; g.fillText(text, x + 8, y + 11.5);
  }

  function paint(now) {
    asked = false;
    if (!g || !W || !canvas.isConnected) { return; }
    g.fillStyle = FLOOR; g.fillRect(0, 0, W, H);
    if (view.s >= 8) {
      g.strokeStyle = GRID; g.lineWidth = 1; g.beginPath();
      for (let x = Math.ceil(view.x - W / 2 / view.s); px(x) < W; x++) { g.moveTo(px(x), 0); g.lineTo(px(x), H); }
      for (let z = Math.ceil(view.z - H / 2 / view.s); pz(z) < H; z++) { g.moveTo(0, pz(z)); g.lineTo(W, pz(z)); }
      g.stroke();
    }
    rails(); racks(now); zones(); map().blocks.filter(here(2)).forEach(block);
    const moving = robots(now);
    if (drag && drag.zone) {
      const a = rect(drag);
      g.fillStyle = drag.on ? P.colorOf(P.robot) : '#ef4444'; g.globalAlpha = .3; g.fillRect(px(a.x0), pz(a.z0), (a.x1 - a.x0 + 1) * view.s, (a.z1 - a.z0 + 1) * view.s); g.globalAlpha = 1;
    }
    label();
    if (moving || (s().found || []).length) { P.draw(); }
  }
  P.draw = () => { if (!asked) { asked = true; requestAnimationFrame(paint); } };

  // ---------------------------------------------------------------- souris
  const rect = d => ({ x0: Math.min(d.x, d.tx), z0: Math.min(d.z, d.tz), x1: Math.max(d.x, d.tx), z1: Math.max(d.z, d.tz) });
  function cell(e) { const b = canvas.getBoundingClientRect(); return { x: (e.clientX - b.left - W / 2) / view.s + view.x, z: (e.clientY - b.top - H / 2) / view.s + view.z }; }
  function size() {
    if (!canvas || !canvas.isConnected) { return; }
    const r = window.devicePixelRatio || 1, b = canvas.parentNode.getBoundingClientRect();
    if (!b.width || b.width === W && b.height === H && canvas.width === Math.round(W * r)) { return; }
    W = b.width; H = b.height; canvas.width = Math.round(W * r); canvas.height = Math.round(H * r); g.setTransform(r, 0, 0, r, 0, 0);
    if (!touched) { fit(); }
    paint(performance.now()); // tout de suite : sinon le plan clignote quand la fiche s'ouvre
  }
  function start(e) {
    if (canvas && canvas.parentNode === e) { return; }
    canvas = e.appendChild(document.createElement('canvas')); g = canvas.getContext('2d'); W = 0; new ResizeObserver(size).observe(e);
    canvas.addEventListener('mousedown', m => {
      const p = cell(m), x = Math.floor(p.x), z = Math.floor(p.z);
      drag = P.painting ? { zone: true, on: m.button !== 2, x: x, z: z, tx: x, tz: z } : { px: m.clientX, pz: m.clientY, x: view.x, z: view.z, at: p };
      P.draw();
    });
    canvas.addEventListener('mousemove', m => { under = cell(m); canvas.style.cursor = P.painting ? 'crosshair' : robotAt(under) || at(s().racks, under) ? 'pointer' : 'grab'; P.draw(); });
    canvas.addEventListener('mouseleave', () => { under = null; P.draw(); });
    canvas.addEventListener('wheel', m => {
      m.preventDefault(); touched = true;
      const a = cell(m), n = Math.max(3, Math.min(64, view.s * (m.deltaY < 0 ? 1.18 : 1 / 1.18)));
      view = { x: a.x - (a.x - view.x) * view.s / n, z: a.z - (a.z - view.z) * view.s / n, s: n }; P.draw();
    }, { passive: false });
    size();
  }
  window.addEventListener('mousemove', e => {
    if (!drag) { return; }
    if (drag.zone) { const p = cell(e); drag.tx = Math.floor(p.x); drag.tz = Math.floor(p.z); } else {
      const dx = e.clientX - drag.px, dz = e.clientY - drag.pz;
      if (Math.abs(dx) + Math.abs(dz) > 4) { drag.moved = touched = true; }
      if (drag.moved) { view.x = drag.x - dx / view.s; view.z = drag.z - dz / view.s; }
    }
    P.draw();
  });
  window.addEventListener('mouseup', () => {
    const d = drag; drag = null;
    if (d && d.zone) { P.onPaint(rect(d), d.on); } else if (d && !d.moved) {
      const hit = robotAt(d.at), rack = hit ? null : at(s().racks, d.at);
      if (hit) { P.onPick(hit.id); } else { P.onAisle(rack && rack[6] >= 0 && rack[6] !== P.aisle ? rack[6] : null); }
    }
    P.draw();
  });

  /* Tout revoir : l'Entrepôt entier dans la page. */
  P.whole = () => { touched = false; fit(); P.draw(); };
  P.moved = () => touched;
  P.node = () => Frame.h('div', { class: 'plan', key: 'plan', keep: true, draw: e => {
    floor = Math.max(0, Math.min(floor, map().floors.length - 1));
    start(e);
    const key = map().rails.length + ',' + (s().racks || []).length;
    if (!touched && key !== fitted) { fitted = key; fit(); }
    P.draw();
  } });
  return P;
})();
