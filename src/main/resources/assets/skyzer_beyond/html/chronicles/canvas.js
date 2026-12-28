/* Carte des quêtes, partagée par le livre et l'éditeur : Carte.draw(nœud, données) à chaque dessin de la page.
 * Positions en cases ; une case vaut CELL px au zoom 1. Chargé après frame.js.
 * données : { id, quests, order, links, sel, edit, mode, on: { pick, move, link, unlink, place } }
 *   quests[id] : { x, y, size, shape, color, border, icon, title, status, part, claimable, optional }
 *   mode : 'place' (le prochain clic pose une quête) ou 'link' (le prochain clic désigne une quête). */
(function () {
  'use strict';
  const { h } = Frame, CELL = 56, R = 27, MIN = 0.35, MAX = 2, COMFORT = 0.62, PLAIN = { color: '#1d9e75', border: '#ff7a45' };
  const views = {}; // une carte retrouvée garde sa place
  let drag = null;

  // ---------------------------------------------------------------- formes
  function ring(n, r, inner) {
    const out = [], all = inner ? n * 2 : n;
    for (let i = 0; i < all; i++) { const a = -Math.PI / 2 + i * 2 * Math.PI / all, d = inner && i % 2 ? inner : r; out.push((Math.cos(a) * d).toFixed(1) + ',' + (Math.sin(a) * d).toFixed(1)); }
    return out.join(' ');
  }
  function teeth(r) {
    const out = [];
    for (let i = 0; i < 32; i++) { const a = (i + 0.5) * Math.PI / 16, d = i % 4 < 2 ? r : r * 0.8; out.push((Math.cos(a) * d).toFixed(1) + ',' + (Math.sin(a) * d).toFixed(1)); }
    return out.join(' ');
  }
  function shape(kind, r, a) {
    if (kind === 'circle') { return h('circle', Object.assign({ r: r }, a)); }
    const points = { diamond: () => ring(4, r * 1.3), hexagon: () => ring(6, r * 1.14), gear: () => teeth(r * 1.16), star: () => ring(5, r * 1.42, r * 0.86), triangle: () => ring(3, r * 1.5) }[kind];
    return points ? h('polygon', Object.assign({ points: points() }, a)) : h('rect', Object.assign({ x: -r, y: -r, width: 2 * r, height: 2 * r }, a));
  }
  const paint = (v, plain) => /^#[0-9a-fA-F]{6}$/.test(v || '') && v.toLowerCase() !== plain ? v : null;

  // ---------------------------------------------------------------- une quête
  function node(m, id, q, r) {
    const b = r * 1.7, wide = Math.max(66, Math.min(120, 2 * CELL * m.view.k - 6)), done = q.status === 'complete' || q.status === 'cooldown', named = m.view.k >= 0.5;
    return h('button', { class: 'cv-n st-' + q.status + (q.optional ? ' opt' : ''), tip: named ? null : q.title, 'aria-label': q.title, on: {
      click: () => { if (!m.skip) { m.data.on.pick(id); } }, contextmenu: () => m.data.on.pick(id) }, style: { width: 2 * r + 'px', height: 2 * r + 'px', margin: -r + 'px' } },
      h('svg', { viewBox: [-b, -b, 2 * b, 2 * b].join(' '), style: { width: 2 * b + 'px', height: 2 * b + 'px', left: r - b + 'px', top: r - b + 'px' } },
        shape(q.shape, r, { class: 'glow' }), shape(q.shape, r, { class: 'face' }), paint(q.color, PLAIN.color) ? shape(q.shape, r, { fill: q.color, opacity: 0.3 }) : null,
        shape(q.shape, r, { class: 'edge', style: paint(q.border, PLAIN.border) ? { stroke: q.border } : null }),
        q.part > 0 && !done ? shape(q.shape, r, { class: 'part', pathLength: 100, 'stroke-dasharray': Math.round(q.part * 100) + ' 100' }) : null,
        q.icon ? h('image', { href: q.icon.icon, x: -r * 0.6, y: -r * 0.6, width: r * 1.2, height: r * 1.2 }) : null),
      done ? h('svg', { class: 'ok', viewBox: '0 0 14 14' }, h('rect', { width: 14, height: 14 }), h('path', { d: 'M3 7.2 6 10l5-6' })) : null, q.claimable ? h('i', { class: 'win' }) : null,
      named ? h('span', { class: 'cv-l', text: q.title, style: { width: wide + 'px', left: r - wide / 2 + 'px', top: r * (q.shape === 'square' || q.shape === 'circle' ? 2 : 2.15) + 4 + 'px' } }) : null);
  }

  // ---------------------------------------------------------------- dessin
  const place = (m, e, q) => { const s = CELL * m.view.k; e.style.left = q.x * s + 'px'; e.style.top = q.y * s + 'px'; };
  function lines(m) {
    const s = CELL * m.view.k, Q = m.data.quests, out = [];
    m.data.links.forEach(l => {
      const a = Q[l.from], b = Q[l.to];
      if (!a || !b) { return; }
      const at = { x1: a.x * s, y1: a.y * s, x2: b.x * s, y2: b.y * s };
      out.push(h('line', Object.assign({ class: (l.done ? 'done' : '') + (l.any ? ' any' : '') }, at)));
      if (m.data.edit) {
        const turn = Math.atan2(at.y2 - at.y1, at.x2 - at.x1) * 180 / Math.PI;
        out.push(h('path', { class: 'tick', d: 'M-4 -5 4 0-4 5', transform: 'translate(' + (at.x1 + at.x2) / 2 + ' ' + (at.y1 + at.y2) / 2 + ') rotate(' + turn + ')' }),
          h('line', Object.assign({ class: 'hit', on: { contextmenu: () => m.data.on.unlink(l.from, l.to) } }, at)));
      }
    });
    m.links.replaceChildren(...out, m.ghost);
  }
  function move(m) {
    m.world.style.transform = 'translate(' + Math.round(m.view.x) + 'px,' + Math.round(m.view.y) + 'px)';
    if (m.data.edit) { const s = CELL * m.view.k; m.e.style.backgroundSize = s + 'px ' + s + 'px'; m.e.style.backgroundPosition = (m.view.x - s / 2) + 'px ' + (m.view.y - s / 2) + 'px'; }
  }
  function render(m) {
    const seen = {}, d = m.data;
    d.order.forEach(id => {
      const q = d.quests[id];
      if (!q) { return; }
      const r = R * Math.max(0.5, Math.min(3, q.size || 1)) * m.view.k, mark = JSON.stringify([r, q.shape, q.color, q.border, q.status, q.part, q.claimable, q.optional, q.title, q.icon && q.icon.icon]);
      let n = m.nodes[id];
      if (!n || n.mark !== mark) { const e = node(m, id, q, r); if (n) { n.e.replaceWith(e); } else { m.world.appendChild(e); } n = m.nodes[id] = { e: e, mark: mark }; }
      place(m, n.e, q); n.e.classList.toggle('on', id === d.sel); seen[id] = 1;
    });
    Object.keys(m.nodes).forEach(id => { if (!seen[id]) { m.nodes[id].e.remove(); delete m.nodes[id]; } });
    m.e.classList.toggle('edit', !!d.edit); m.e.classList.toggle('aim', !!d.mode);
    if (d.mode !== 'place') { m.spot.hidden = true; }
    lines(m); move(m);
  }

  // ---------------------------------------------------------------- vue
  function box(m) {
    const all = m.data.order.map(id => m.data.quests[id]).filter(Boolean), xs = all.map(q => q.x), ys = all.map(q => q.y);
    return all.length ? { x0: Math.min(...xs), x1: Math.max(...xs), y0: Math.min(...ys), y1: Math.max(...ys) } : { x0: 0, x1: 0, y0: 0, y1: 0 };
  }
  /* Tout montrer si cela reste lisible ; sinon la taille lisible, autour de la quête choisie. */
  function fit(m) {
    const W = m.e.clientWidth, H = m.e.clientHeight, b = box(m), top = 66, foot = 62;
    const k = Math.max(COMFORT, Math.min(1.3, (W - 20) / (CELL * (b.x1 - b.x0) + 90), (H - top - foot - R * 2) / (CELL * Math.max(0.1, b.y1 - b.y0)))), s = CELL * k, side = 10 + 45 * k, q = m.data.quests[m.data.sel];
    const axis = (lo, hi, from, to, want) => (hi - lo) * s <= to - from ? (from + to) / 2 - (lo + hi) / 2 * s : Math.max(to - hi * s, Math.min(from - lo * s, (from + to) / 2 - want * s));
    m.view = { k: k, x: axis(b.x0, b.x1, side, W - side, q ? q.x : b.x0), y: axis(b.y0, b.y1, top + R, H - foot - R, q ? q.y : b.y0), own: false };
    views[m.data.id] = m.view; render(m);
  }
  function zoom(m, by, cx, cy) {
    const v = m.view, k = Math.max(MIN, Math.min(MAX, v.k * by)), x = cx === undefined ? m.e.clientWidth / 2 : cx, y = cy === undefined ? m.e.clientHeight / 2 : cy;
    v.x = x - (x - v.x) * k / v.k; v.y = y - (y - v.y) * k / v.k; v.k = k; v.own = true; render(m);
  }
  /* La quête choisie reste en vue. */
  function reveal(m) {
    const q = m.data.quests[m.data.sel], v = m.view, s = CELL * v.k;
    if (!q) { return; }
    const x = q.x * s + v.x, y = q.y * s + v.y, dx = Math.max(56 - x, Math.min(0, m.e.clientWidth - 56 - x)), dy = Math.max(84 - y, Math.min(0, m.e.clientHeight - 84 - y));
    if (dx || dy) { v.x += dx; v.y += dy; move(m); }
  }

  // ---------------------------------------------------------------- souris
  const snap = (v, free) => free ? Math.round(v * 100) / 100 : Math.round(v * 2) / 2;
  function point(m, e) { const b = m.e.getBoundingClientRect(), x = e.clientX - b.left, y = e.clientY - b.top, s = CELL * m.view.k; return { x: x, y: y, cx: (x - m.view.x) / s, cy: (y - m.view.y) / s }; }
  function idAt(m, t) { const n = t && t.closest ? t.closest('.cv-n') : null; return n ? Object.keys(m.nodes).find(id => m.nodes[id].e === n) || null : null; }

  function mount(e) {
    const m = e._map = { e: e, nodes: {}, data: null, view: null, skip: false, ghost: h('line', { class: 'ghost', visibility: 'hidden' }), links: h('svg', { class: 'cv-s' }), spot: h('i', { class: 'spot', hidden: true }) };
    m.world = h('div', { class: 'cv-w' }, m.links, m.spot);
    const b = (sign, tip, fn) => h('button', { class: 'chip', tip: tip, on: { click: fn } }, sign);
    e.append(m.world, h('div', { class: 'cv-t' }, b('−', null, () => zoom(m, 1 / 1.25)), b('+', null, () => zoom(m, 1.25)),
      b(h('svg', { viewBox: '0 0 14 14' }, h('path', { d: 'M1 4.5V1h3.5M9.5 1H13v3.5M13 9.5V13H9.5M4.5 13H1V9.5M5.5 7h3M7 5.5v3' })), Frame.t('chronicles.ui.recenter'), () => fit(m))));
    e.addEventListener('mousedown', ev => {
      if (ev.button !== 0 || ev.target.closest('.cv-t')) { return; }
      const id = idAt(m, ev.target);
      m.skip = false;
      drag = { m: m, id: id, kind: m.data.edit && id && !m.data.mode ? ev.shiftKey ? 'link' : 'node' : 'pan', at: point(m, ev), x: m.view.x, y: m.view.y, moved: false };
    });
    e.addEventListener('mousemove', ev => {
      if (m.data.mode !== 'place') { return; }
      const p = point(m, ev), r = R * m.view.k;
      m.spot.hidden = false; m.spot.style.cssText = 'width:' + 2 * r + 'px;height:' + 2 * r + 'px;margin:' + -r + 'px'; place(m, m.spot, { x: snap(p.cx, ev.altKey), y: snap(p.cy, ev.altKey) });
    });
    e.addEventListener('click', ev => {
      if (m.skip || m.data.mode !== 'place' || ev.target.closest('.cv-t,.cv-n')) { return; }
      const p = point(m, ev); m.data.on.place(snap(p.cx, ev.altKey), snap(p.cy, ev.altKey));
    });
    e.addEventListener('wheel', ev => { const p = point(m, ev); zoom(m, ev.deltaY < 0 ? 1.15 : 1 / 1.15, p.x, p.y); }, { passive: true });
    new ResizeObserver(() => { if (m.view && !m.view.own && e.clientWidth) { fit(m); } }).observe(e);
    return m;
  }
  addEventListener('mousemove', ev => {
    if (!drag) { return; }
    const m = drag.m, p = point(m, ev), dx = p.x - drag.at.x, dy = p.y - drag.at.y;
    if (!drag.moved && Math.abs(dx) + Math.abs(dy) < 5) { return; }
    drag.moved = true;
    if (drag.kind === 'pan') {
      const s = CELL * m.view.k, b = box(m), hold = (v, lo, hi, size) => Math.max(60 - hi * s, Math.min(size - 60 - lo * s, v));
      m.view.x = hold(drag.x + dx, b.x0, b.x1, m.e.clientWidth); m.view.y = hold(drag.y + dy, b.y0, b.y1, m.e.clientHeight); m.view.own = true; move(m);
    } else if (drag.kind === 'node') {
      const q = m.data.quests[drag.id]; q.x = snap(p.cx, ev.altKey); q.y = snap(p.cy, ev.altKey); place(m, m.nodes[drag.id].e, q); lines(m);
    } else {
      const q = m.data.quests[drag.id], s = CELL * m.view.k;
      Object.entries({ x1: q.x * s, y1: q.y * s, x2: p.cx * s, y2: p.cy * s, visibility: 'visible' }).forEach(([k, v]) => m.ghost.setAttribute(k, v));
    }
  });
  addEventListener('mouseup', ev => {
    if (!drag) { return; }
    const d = drag, m = d.m;
    drag = null; m.skip = d.moved; m.ghost.setAttribute('visibility', 'hidden');
    if (!d.moved) { return; }
    if (d.kind === 'node') { const q = m.data.quests[d.id]; m.data.on.move(d.id, q.x, q.y); }
    else if (d.kind === 'link') { const to = idAt(m, ev.target); if (to && to !== d.id) { m.data.on.link(d.id, to); } }
  });

  window.Carte = {
    shape: shape,
    draw(e, data) {
      const m = e._map || mount(e), was = m.data;
      if (drag && drag.m === m && drag.kind === 'node') { return; } // la quête tenue suit la souris
      m.data = data;
      if (!was || was.id !== data.id) { m.view = views[data.id] || null; if (!m.view) { fit(m); return; } }
      render(m);
      if (was && was.sel !== data.sel) { reveal(m); }
    }
  };
})();
