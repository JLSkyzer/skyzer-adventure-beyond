(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var NS = 'http' + '://www.w3.org/2000/svg';
  var s = null, view = 'land', sure = null, draft = {};
  var picked = {}, mode = null, hover = null, shot = '', drag = null;
  var open = null, plot = null, weeks = 1;
  var ICONS = {
    watch: 'M12 5C6 5 2.500 10 1.500 12 2.500 14 6 19 12 19s9.500-5 10.500-7C21.500 10 18 5 12 5Zm0 11a4 4 0 1 1 0-8 4 4 0 0 1 0 8Zm0-2.200a1.800 1.800 0 1 0 0-3.600 1.800 1.800 0 0 0 0 3.600Z',
    anchor: 'M12 2a3 3 0 0 0-1.300 5.700V9H7v2.300h3.700v8C7.800 18.800 5.700 17 5.300 14.700L7 15l-3-4-3 4h1.800C3.300 19.300 7.300 22 12 22s8.700-2.700 9.200-7H23l-3-4-3 4 1.700-.3c-.4 2.300-2.500 4.100-5.400 4.600v-8H17V9h-3.700V7.700A3 3 0 0 0 12 2Zm0 1.900a1.100 1.100 0 1 1 0 2.200 1.100 1.100 0 0 1 0-2.200Z',
    veil: 'M20.500 14.500A9 9 0 0 1 9.500 3.500 9 9 0 1 0 20.500 14.500ZM17 3l.9 2.100L20 6l-2.100.9L17 9l-.9-2.100L14 6l2.100-.9Z',
    threshold: 'M5 21V8a7 7 0 0 1 14 0v13h-3V8a4 4 0 0 0-8 0v13Zm5 0v-9h4v9Z',
    outpost: 'M5 2v20h2.200v-8H20l-3.500-4.500L20 5H7.200V2Z'
  };
  var ACTIONS = ['build', 'interact', 'container', 'entity', 'item'], LEVELS = ['nobody', 'members', 'allies', 'everyone'];
  var FACES = {
    nobody: 'M12 3a4 4 0 0 0-4 4v3H6v10h12V10h-2V7a4 4 0 0 0-4-4Zm-2 7V7a2 2 0 0 1 4 0v3Z',
    members: 'M8 5a3 3 0 1 1 0 6 3 3 0 0 1 0-6Zm8 0a3 3 0 1 1 0 6 3 3 0 0 1 0-6ZM2 19c0-4 2-6 6-6s6 2 6 6Zm13.5 0c0-2.5-.6-4.300-1.700-5.600.6-.3 1.300-.4 2.200-.4 4 0 6 2 6 6Z',
    allies: 'M12 2 3 6v6c0 5 4 8 9 10 5-2 9-5 9-10V6Zm-1 14-4-4 1.5-1.5L11 13l5-5 1.5 1.5Z',
    everyone: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Zm0 2c1.5 0 3 3 3.400 7H8.600C9 7 10.5 4 12 4ZM4.300 11h2.300c.1-2 .5-3.800 1.100-5.200A8 8 0 0 0 4.300 11Zm0 2a8 8 0 0 0 3.400 5.200C7.100 16.800 6.700 15 6.600 13Zm4.300 0h6.800c-.4 4-1.900 7-3.400 7s-3-3-3.400-7Zm8.800 0c-.1 2-.5 3.800-1.100 5.200a8 8 0 0 0 3.400-5.200Zm2.300-2a8 8 0 0 0-3.400-5.200c.6 1.400 1 3.200 1.100 5.200Z'
  };

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function tr(name, a, b) { var k = 'domain.ui.' + name; return Kit.t(k, a, b); }
  function money(c) { return Kit.money(c, Kit.init && Kit.init.lang); }
  function key(x, z) { return x + ',' + z; }
  function btn(label, cls, fn, disabled) {
    var b = Kit.el('button', { 'class': 'kit-btn ' + (cls || ''), text: label });
    if (disabled) { b.setAttribute('disabled', ''); } else { b.addEventListener('click', fn); }
    return b;
  }
  function risky(id, label, fn) {
    return btn(sure === id ? tr('confirm') : label, 'danger', function () {
      if (sure === id) { sure = null; fn(); } else { sure = id; render(); }
    });
  }
  function field(id, placeholder, max, cls) {
    var e = Kit.el('input', { 'class': 'kit-input ' + (cls || ''), maxlength: max, placeholder: placeholder, 'data-f': id });
    e.value = draft[id] || '';
    e.addEventListener('input', function () { draft[id] = e.value; });
    return e;
  }
  function line() { var e = Kit.el('div', { 'class': 'line' }); for (var i = 0; i < arguments.length; i++) { if (arguments[i]) { e.appendChild(arguments[i]); } } return e; }
  function title(name) { return Kit.el('h2', { text: tr(name) }); }
  function pair(label, value, cls) { return Kit.el('div', { 'class': 'pair' }, Kit.el('span', { text: label }), Kit.el('b', { 'class': cls || '', text: value })); }
  function glyph(path) {
    var svg = document.createElementNS(NS, 'svg'), p = document.createElementNS(NS, 'path');
    svg.setAttribute('viewBox', '0 0 24 24'); p.setAttribute('d', path); svg.appendChild(p);
    return svg;
  }

  function pips(n, max) {
    var e = Kit.el('span', { 'class': 'pips' });
    for (var i = 0; i < max; i++) { e.appendChild(Kit.el('i', { 'class': i < n ? 'on' : '' })); }
    return e;
  }
  /* Ce que fait un clic sur sa propre terre : choisir des chunks à garder chargés, à voiler, ou une Parcelle. */
  function tool() {
    var d = s.domain;
    if (!d.manage) { return null; }
    if (view === 'plots') { return open === 'draw' ? 'plot' : null; }
    return view !== 'beacon' ? null : open === 'veil' && level('veil') ? 'veil' : open === 'anchor' && d.loadable ? 'anchor' : null;
  }
  function level(id) { return s.domain.upgrades.filter(function (u) { return u.id === id; })[0].level; }

  // ---------------------------------------------------------------- carte
  function table(list, step) { var m = {}; for (var i = 0; i < (list || []).length; i += step) { m[key(list[i], list[i + 1])] = step > 2 ? list[i + 2] : true; } return m; }
  var own = {}, taken = {}, blocked = {}, bought = {};
  function index() {
    own = {}; taken = {};
    s.map.areas.forEach(function (a) {
      for (var i = 0; i < a.cells.length; i += 2) { var k = key(a.cells[i], a.cells[i + 1]); taken[k] = a; if (a.mine) { own[k] = true; } }
    });
    blocked = table(s.map.blocked, 2);
    bought = table(s.map.bought, 3);
  }
  function count() { return Object.keys(picked).length; }
  function flat() { var l = []; Object.keys(picked).forEach(function (k) { var p = k.split(','); l.push(+p[0], +p[1]); }); return l; }
  function marks(list, color, path) {
    var g = $('map').getContext('2d'), m = s.map, w = $('map').width / (2 * m.r + 1);
    for (var i = 0; i < list.length; i += 2) {
      var x = (list[i] - m.x + m.r) * w, z = (list[i + 1] - m.z + m.r) * w;
      if (x < 0 || z < 0 || x >= $('map').width || z >= $('map').height) { continue; }
      g.fillStyle = 'rgba(8,10,16,.55)'; g.fillRect(x + 2, z + 2, w - 4, w - 4);
      g.save(); g.translate(x + 3, z + 3); g.scale((w - 6) / 24, (w - 6) / 24); g.fillStyle = color; g.fill(new Path2D(path)); g.restore();
    }
  }
  function plots() {
    var g = $('map').getContext('2d'), m = s.map, w = $('map').width / (2 * m.r + 1);
    (s.domain.plots || []).forEach(function (p) {
      var x = (p.x / 16 - m.x + m.r) * w, z = (p.z / 16 - m.z + m.r) * w, sx = Math.max(4, p.sx / 16 * w), sz = Math.max(4, p.sz / 16 * w);
      g.fillStyle = PHASES[p.open ? 'open' : p.phase]; g.globalAlpha = view === 'plots' ? .55 : .25; g.fillRect(x, z, sx, sz);
      g.globalAlpha = 1; g.lineWidth = plot === p.id && view === 'plots' ? 3 : 1.5; g.strokeStyle = plot === p.id && view === 'plots' ? '#ffffff' : PHASES[p.open ? 'open' : p.phase];
      g.strokeRect(x, z, sx, sz);
    });
  }
  var PHASES = { open: '#f4d06f', free: '#9aa7bd', leased: '#4fa8ff', grace: '#e0604a', sold: '#9b7ede' };
  function near(x, z) {
    return [[1, 0], [-1, 0], [0, 1], [0, -1]].some(function (d) { var k = key(x + d[0], z + d[1]); return own[k] || mode !== 'release' && picked[k]; });
  }
  function can(x, z) {
    var k = key(x, z);
    if (!s.domain.manage) { return null; }
    if (tool()) { return own[k] ? tool() : null; }
    if (own[k]) { return bought[k] !== undefined && mode !== 'buy' ? 'release' : null; }
    return !taken[k] && !blocked[k] && mode !== 'release' && near(x, z) ? 'buy' : null;
  }
  function draw() {
    var c = $('map'), g = c.getContext('2d'), m = s.map, n = 2 * m.r + 1, w = c.width / n;
    function at(x, z) { return [(x - m.x + m.r) * w, (z - m.z + m.r) * w]; }
    g.clearRect(0, 0, c.width, c.height);
    g.lineWidth = 1; g.strokeStyle = 'rgba(255,255,255,.07)';
    for (var i = 1; i < n; i++) { g.beginPath(); g.moveTo(i * w, 0); g.lineTo(i * w, c.height); g.moveTo(0, i * w); g.lineTo(c.width, i * w); g.stroke(); }
    Object.keys(blocked).forEach(function (k) {
      var p = k.split(','), a = at(+p[0], +p[1]);
      g.fillStyle = 'rgba(8,10,16,.45)'; g.fillRect(a[0], a[1], w, w);
      g.strokeStyle = 'rgba(255,255,255,.10)'; g.beginPath(); g.moveTo(a[0], a[1] + w); g.lineTo(a[0] + w, a[1]); g.stroke();
    });
    m.areas.forEach(function (a) {
      var inside = {}, j;
      for (j = 0; j < a.cells.length; j += 2) { inside[key(a.cells[j], a.cells[j + 1])] = true; }
      g.fillStyle = a.color;
      g.strokeStyle = a.color;
      for (j = 0; j < a.cells.length; j += 2) {
        var x = a.cells[j], z = a.cells[j + 1], p = at(x, z);
        g.globalAlpha = a.mine ? .38 : .26; g.fillRect(p[0], p[1], w, w);
        g.globalAlpha = 1; g.lineWidth = a.mine ? 3 : 2;
        [[0, -1, 0, 0, 1, 0], [0, 1, 0, 1, 1, 1], [-1, 0, 0, 0, 0, 1], [1, 0, 1, 0, 1, 1]].forEach(function (e) {
          if (inside[key(x + e[0], z + e[1])]) { return; }
          g.beginPath(); g.moveTo(p[0] + e[2] * w, p[1] + e[3] * w); g.lineTo(p[0] + e[4] * w, p[1] + e[5] * w); g.stroke();
        });
      }
    });
    if (s.domain.manage) {
      plots();
      if (view === 'beacon' && open === 'anchor') { marks(s.domain.anchored, '#8fd1ff', ICONS.anchor); }
      if (view === 'beacon' && open === 'veil') { marks(s.domain.veiled, '#c9b6ff', ICONS.veil); }
    }
    Object.keys(picked).forEach(function (k) {
      var p = k.split(','), a = at(+p[0], +p[1]);
      g.fillStyle = mode === 'release' ? 'rgba(224,96,74,.55)' : 'rgba(244,208,111,.55)'; g.fillRect(a[0] + 1, a[1] + 1, w - 2, w - 2);
      g.strokeStyle = mode === 'release' ? '#ff9b8f' : '#f4d06f'; g.lineWidth = 2; g.strokeRect(a[0] + 2, a[1] + 2, w - 4, w - 4);
    });
    if (hover) {
      var h = at(hover[0], hover[1]);
      g.strokeStyle = picked[key(hover[0], hover[1])] || can(hover[0], hover[1]) ? '#ffffff' : 'rgba(255,255,255,.3)';
      g.lineWidth = 2; g.strokeRect(h[0] + 1, h[1] + 1, w - 2, w - 2);
    }
    // la Balise, puis le joueur
    var b = at(m.bx, m.bz), cx = b[0] + w / 2, cz = b[1] + w / 2;
    g.fillStyle = '#ffffff'; g.beginPath(); g.moveTo(cx, cz - 8); g.lineTo(cx + 6, cz); g.lineTo(cx, cz + 8); g.lineTo(cx - 6, cz); g.closePath(); g.fill();
    g.strokeStyle = '#0a0f19'; g.lineWidth = 1.5; g.stroke();
    if (m.here) {
      var me = at(m.px, m.pz);
      g.fillStyle = '#3ee6c4'; g.beginPath(); g.arc(me[0] + w / 2, me[1] + w / 2, 4.5, 0, 7); g.fill(); g.stroke();
    }
  }
  function cell(e) {
    var r = $('map').getBoundingClientRect(), n = 2 * s.map.r + 1;
    return [Math.floor((e.clientX - r.left) / r.width * n) - s.map.r + s.map.x, Math.floor((e.clientY - r.top) / r.height * n) - s.map.r + s.map.z];
  }
  /* Retirer une case peut en laisser d'autres sans attache : elles partent avec elle. */
  function prune() {
    var changed = true;
    while (changed && mode === 'buy') {
      changed = false;
      var reach = {}, todo = Object.keys(picked).filter(function (k) {
        var p = k.split(','); return [[1, 0], [-1, 0], [0, 1], [0, -1]].some(function (d) { return own[key(+p[0] + d[0], +p[1] + d[1])]; });
      });
      todo.forEach(function (k) { reach[k] = true; });
      while (todo.length) {
        var q = todo.pop().split(',');
        [[1, 0], [-1, 0], [0, 1], [0, -1]].forEach(function (d) { var k = key(+q[0] + d[0], +q[1] + d[1]); if (picked[k] && !reach[k]) { reach[k] = true; todo.push(k); } });
      }
      Object.keys(picked).forEach(function (k) { if (!reach[k]) { delete picked[k]; changed = true; } });
    }
    if (!count()) { mode = null; }
  }
  /* Une Parcelle est un rectangle : tout ce qui est entre les deux coins vient avec. */
  function rect(a, b) {
    picked = {};
    for (var x = Math.min(a[0], b[0]); x <= Math.max(a[0], b[0]); x++) {
      for (var z = Math.min(a[1], b[1]); z <= Math.max(a[1], b[1]); z++) { if (!own[key(x, z)]) { picked = {}; return; } picked[key(x, z)] = true; }
    }
    mode = 'plot';
  }
  function toggle(x, z, adding) {
    var k = key(x, z), kind;
    if (picked[k]) { if (!adding) { delete picked[k]; prune(); } return; }
    kind = can(x, z);
    if (kind && count() < 128) { mode = kind; picked[k] = true; }
  }
  var map = $('map');
  map.addEventListener('mousedown', function (e) {
    if (!s || !s.map) { return; }
    if (e.button === 2) { drag = { pan: true, x: e.clientX, y: e.clientY }; map.className = 'pan'; return; }
    var c = cell(e), had = picked[key(c[0], c[1])], t = tool();
    $('msg').textContent = '';
    if (t) {
      picked = {}; mode = t;
      drag = { last: key(c[0], c[1]), from: c };
      if (own[key(c[0], c[1])]) { picked[key(c[0], c[1])] = true; }
      render();
      return;
    }
    if (view === 'plots') {
      var on = s.domain.plots.filter(function (p) { return c[0] >= p.x >> 4 && c[0] <= p.x + p.sx - 1 >> 4 && c[1] >= p.z >> 4 && c[1] <= p.z + p.sz - 1 >> 4; });
      if (on.length) { plot = on[(on.map(function (p) { return p.id; }).indexOf(plot) + 1) % on.length].id; render(); return; }
    }
    view = 'land';
    toggle(c[0], c[1], false);
    drag = had ? null : { last: key(c[0], c[1]) };
    render();
  });
  map.addEventListener('mousemove', function (e) {
    if (!s || !s.map || drag && drag.pan) { return; }
    var c = cell(e), k = key(c[0], c[1]);
    if (hover && key(hover[0], hover[1]) === k) { return; }
    hover = c;
    if (drag && drag.last !== k) {
      drag.last = k;
      if (mode === 'plot') { rect(drag.from, c); } else if (drag.from) { if (own[k]) { picked[k] = true; } } else { toggle(c[0], c[1], true); }
      render();
    } else { draw(); }
    var a = taken[k];
    map.title = a ? a.title : blocked[k] ? tr('blocked') : '';
  });
  map.addEventListener('mouseleave', function () { hover = null; if (s && s.map) { draw(); } });
  window.addEventListener('mouseup', function (e) {
    if (drag && drag.pan) {
      var r = map.getBoundingClientRect(), n = 2 * s.map.r + 1;
      var dx = Math.round((drag.x - e.clientX) / r.width * n), dz = Math.round((drag.y - e.clientY) / r.height * n);
      if (dx || dz) { Kit.send('pan', { x: s.map.x + dx, z: s.map.z + dz }); }
    } else if (drag && drag.from && count() && mode !== 'plot') {
      Kit.send('mark', { id: mode, chunks: flat() });
      picked = {}; mode = null;
    }
    drag = null; map.className = '';
  });

  // ---------------------------------------------------------------- terre
  function land(v) {
    var d = s.domain, n = count();
    if (!d.manage) { v.appendChild(pair(tr('size'), String(d.size))); return; }
    var after = d.total + (mode === 'buy' ? n : mode === 'release' ? -n : 0);
    v.appendChild(pair(tr('size'), after + ' / ' + d.max, after > d.max ? 'bad' : ''));
    var g = Kit.el('div', { 'class': 'gauge' }), full = Kit.el('i', {});
    full.style.width = Math.min(100, d.total / d.max * 100) + '%';
    g.appendChild(full);
    if (mode === 'buy' && n) {
      var more = Kit.el('u', {});
      more.style.left = Math.min(100, d.total / d.max * 100) + '%'; more.style.width = Math.max(0, Math.min(100 - d.total / d.max * 100, n / d.max * 100)) + '%';
      g.appendChild(more);
    }
    v.appendChild(g);
    v.appendChild(pair(tr(d.crew ? 'vault' : 'balance'), money(d.balance)));
    if (d.upkeep.on && d.upkeep.weekly + (mode === 'buy' ? n : 0) > 0) {
      var more = mode === 'buy' ? n : mode === 'release' ? -n : 0;
      v.appendChild(pair(tr('upkeep'), tr('per_week', money(d.upkeep.weekly + more * d.upkeep.each))));
      if (d.upkeep.weekly) {
        var late = d.upkeep.stage !== 'paid';
        v.appendChild(pair(tr('paid'), late ? tr('stage.' + d.upkeep.stage) : tr('days_left', d.upkeep.paidIn), late ? 'bad' : ''));
      }
    }
    if (d.endsIn !== undefined) { v.appendChild(Kit.el('div', { 'class': 'hint', text: tr('ending', d.endsIn) })); }
    if (n && mode === 'buy') {
      var total = d.prices[n - 1], poor = total > d.balance;
      v.appendChild(pair(tr('cost', n), money(total), poor ? 'bad' : ''));
      v.appendChild(btn(tr('buy'), 'seve go', function () { Kit.send('buy', { chunks: flat(), total: total }); }, poor || after > d.max));
    } else if (n) {
      var back = Object.keys(picked).reduce(function (t, k) { return t + bought[k]; }, 0);
      v.appendChild(pair(tr('refund', n), money(back), 'good'));
      v.appendChild(btn(tr('release'), 'danger go', function () { Kit.send('release', { chunks: flat() }); }));
    } else {
      v.appendChild(pair(tr('next'), money(d.prices[0])));
      v.appendChild(Kit.el('div', { 'class': 'hint', text: tr('hint') }));
      if (d.upkeep.weekly && d.upkeep.payable) {
        weeks = Math.max(1, Math.min(weeks, d.upkeep.payable));
        var sum = weeks * d.upkeep.weekly;
        v.appendChild(title('ahead'));
        v.appendChild(line(btn('−', 'step', function () { weeks--; render(); }, weeks <= 1),
          Kit.el('b', { 'class': 'num', text: tr('weeks', weeks) }),
          btn('+', 'step', function () { weeks++; render(); }, weeks >= d.upkeep.payable),
          btn(tr('pay', money(sum)), 'seve', function () { Kit.send('pay', { weeks: weeks, total: sum }); }, sum > d.balance)));
      }
    }
    var l = Kit.el('div', { 'class': 'legend' });
    s.map.areas.forEach(function (a) { var i = Kit.el('i', {}); i.style.background = a.color; l.appendChild(Kit.el('span', {}, i, a.title)); });
    v.appendChild(l);
  }

  // ---------------------------------------------------------------- accès
  function access(v) {
    var d = s.domain, g = Kit.el('div', { 'class': 'lv' }, Kit.el('span', {}));
    function level(l) { return tr('level.' + (l === 'nobody' && d.crew ? 'captain' : l)); }
    LEVELS.forEach(function (l) {
      var c = Kit.el('span', { 'class': 'c', title: level(l) }); c.appendChild(glyph(FACES[l])); g.appendChild(c);
    });
    ACTIONS.forEach(function (a) {
      var now = LEVELS.indexOf(d.levels[a]);
      g.appendChild(Kit.el('span', { text: tr('action.' + a) }));
      LEVELS.forEach(function (l, i) {
        var dot = Kit.el('span', { 'class': 'dot' + (i === now ? ' on' : i < now ? ' in' : ''), title: level(l) });
        dot.addEventListener('click', function () { Kit.send('level', { action: a, level: l }); });
        g.appendChild(Kit.el('span', { 'class': 'c' }, dot));
      });
    });
    v.appendChild(g);
    v.appendChild(title('guests'));
    d.grants.forEach(function (x) {
      v.appendChild(Kit.el('div', { 'class': 'row' }, Kit.el('div', { 'class': 'who', text: x.name }),
        Kit.el('span', { 'class': 'sub', text: x.days ? tr('days_left', x.days) : tr('forever') }),
        btn(tr('remove'), '', function () { Kit.send('revoke', { id: x.id }); })));
    });
    v.appendChild(line(field('guest', tr('player'), 16), field('days', tr('days'), 3, 'short'), btn(tr('allow'), 'seve', function () {
      Kit.send('grant', { name: draft.guest || '', days: parseInt(draft.days, 10) || 0 }); draft.guest = draft.days = '';
    })));
    if (d.locks.length) {
      v.appendChild(title('locks'));
      d.locks.forEach(function (x) {
        v.appendChild(Kit.el('div', { 'class': 'row' }, Kit.el('div', { 'class': 'who', text: x.name || tr('rank.' + x.rank) }),
          Kit.el('span', { 'class': 'sub', text: x.x + ', ' + x.y + ', ' + x.z }),
          btn(tr('unlock'), '', function () { Kit.send('unlock', { x: x.x, y: x.y, z: x.z }); })));
      });
    }
  }

  // ---------------------------------------------------------------- améliorations de la Balise
  function beacon(v) {
    var d = s.domain;
    if (d.suspended) { v.appendChild(Kit.el('div', { 'class': 'hint bad', text: tr('suspended') })); }
    d.upgrades.forEach(function (u) {
      var on = open === u.id;
      var head = Kit.el('div', { 'class': 'up' + (on ? ' on' : '') + (u.level ? ' has' : '') }, glyph(ICONS[u.id]),
        Kit.el('div', { 'class': 'who' }, Kit.el('b', { text: tr('up.' + u.id) }), Kit.el('span', { text: tr('up.' + u.id + '.does') })), pips(u.level, u.max));
      head.addEventListener('click', function () { open = on ? null : u.id; picked = {}; mode = null; render(); });
      v.appendChild(head);
      if (!on) { return; }
      var box = Kit.el('div', { 'class': 'panel' });
      if (u.id === 'anchor' && d.loadable) { box.appendChild(pair(tr('kept'), d.anchored.length / 2 + ' / ' + d.loadable)); }
      if (tool()) { box.appendChild(Kit.el('div', { 'class': 'hint', text: tr('mark') })); }
      if (u.id === 'threshold' && u.level) {
        if (draft.welcome === undefined) { draft.welcome = d.welcome; }
        box.appendChild(line(field('welcome', tr('welcome'), 120), btn(tr('save'), '', function () { Kit.send('welcome', { text: draft.welcome || '' }); })));
        box.appendChild(line(btn(tr(d.arrival ? 'arrival_move' : 'arrival_set'), '', function () { Kit.send('arrival'); }), d.arrival ? Kit.el('span', { 'class': 'sub', text: d.arrival }) : null));
      }
      if (u.id === 'watch' && u.level > 1) {
        if (!d.visits.length) { box.appendChild(Kit.el('div', { 'class': 'hint', text: tr('no_visit') })); }
        d.visits.forEach(function (x) {
          box.appendChild(pair(x.name, x.ago < 60 ? tr('min_ago', x.ago) : x.ago < 1440 ? tr('hours_ago', Math.floor(x.ago / 60)) : tr('days_ago', Math.floor(x.ago / 1440))));
        });
      }
      if (u.parts) {
        var lack = u.cents > d.balance;
        var parts = Kit.el('div', { 'class': 'parts' });
        u.parts.forEach(function (p) {
          if (p.have < p.count) { lack = true; }
          parts.appendChild(Kit.el('div', { 'class': p.have < p.count ? 'bad' : '', title: p.item.name }, Kit.icon(p.item), Kit.el('span', { text: p.have + ' / ' + p.count })));
        });
        box.appendChild(parts);
        box.appendChild(btn(tr(u.level ? 'up.better' : 'up.buy', money(u.cents)), 'seve go', function () { Kit.send('upgrade', { id: u.id }); }, lack || d.suspended));
      }
      v.appendChild(box);
    });
  }

  // ---------------------------------------------------------------- Parcelles
  function parcels(v) {
    var d = s.domain, list = d.plots;
    if (open === 'draw') {
      v.appendChild(Kit.el('div', { 'class': 'hint', text: tr('plot.drag') }));
      v.appendChild(line(field('plotname', tr('plot.name'), 24), btn(tr('plot.create'), 'seve', function () {
        Kit.send('plot_map', { chunks: flat(), name: draft.plotname || '' }); draft.plotname = ''; open = null;
      }, mode !== 'plot' || !count())));
      v.appendChild(line(btn(tr('back'), '', function () { open = null; picked = {}; mode = null; render(); })));
      return;
    }
    if (!list.length) { v.appendChild(Kit.el('div', { 'class': 'hint', text: tr('plot.none') })); }
    list.forEach(function (p) {
      var on = plot === p.id, state = p.open ? 'open' : p.phase, dot = Kit.el('i', { 'class': 'key' });
      dot.style.background = PHASES[state];
      var r = Kit.el('div', { 'class': 'row pick' + (on ? ' on' : '') }, dot, Kit.el('div', { 'class': 'who', text: p.name }),
        Kit.el('span', { 'class': 'sub', text: p.holder || (p.open ? money(p.price) : tr('plot.' + p.phase)) }));
      r.addEventListener('click', function () { plot = on ? null : p.id; draft = {}; sure = null; render(); });
      v.appendChild(r);
      if (on) { v.appendChild(parcel(p)); }
    });
    v.appendChild(title('plot.new'));
    v.appendChild(line(btn(tr('plot.on_map'), '', function () { open = 'draw'; picked = {}; mode = null; render(); }),
      btn(tr('plot.in_world'), '', function () { Kit.send('plot_draw'); })));
  }
  function parcel(p) {
    var box = Kit.el('div', { 'class': 'panel' });
    box.appendChild(pair(tr('plot.size'), p.sx + ' × ' + p.sz + ' × ' + p.sy));
    if (p.phase === 'leased') {
      box.appendChild(pair(tr('plot.rent'), tr('per_week', money(p.rent)), p.late ? 'bad' : ''));
      box.appendChild(pair(tr('plot.lease_end'), tr('days_left', p.endIn)));
      box.appendChild(line(btn(tr(p.renewable ? 'plot.no_renew' : 'plot.renew'), '', function () { Kit.send('plot_renew', { id: p.id, on: !p.renewable }); })));
      return box;
    }
    if (p.phase === 'grace') { box.appendChild(pair(tr('plot.grace'), tr('days_left', p.graceIn), 'bad')); return box; }
    if (p.phase === 'sold') { box.appendChild(pair(tr('plot.sold'), p.holder)); return box; }
    if (p.open) {
      box.appendChild(pair(tr(p.offer === 'rent' ? 'plot.rent' : 'plot.price'), p.offer === 'rent' ? tr('per_week', money(p.price)) : money(p.price)));
      if (p.offer === 'rent') {
        box.appendChild(pair(tr('plot.length'), tr('weeks', p.weeks)));
        if (p.deposit) { box.appendChild(pair(tr('plot.deposit'), money(p.deposit))); }
      }
      box.appendChild(line(btn(tr('plot.withdraw'), '', function () { Kit.send('plot_offer', { id: p.id, offer: 'none' }); })));
      return box;
    }
    box.appendChild(line(field('price', tr('plot.price_field'), 16), field('weeks', tr('plot.weeks_field'), 2, 'short'), field('deposit', tr('plot.deposit'), 16)));
    function offer(kind) { return function () { Kit.send('plot_offer', { id: p.id, offer: kind, price: draft.price || '', weeks: parseInt(draft.weeks, 10) || 4, deposit: draft.deposit || '' }); }; }
    box.appendChild(line(btn(tr('plot.to_rent'), 'seve', offer('rent')), btn(tr('plot.to_sell'), 'seve', offer('sale')),
      risky('del' + p.id, tr('remove'), function () { Kit.send('plot_delete', { id: p.id }); })));
    return box;
  }

  // ---------------------------------------------------------------- réglages
  function more(v) {
    var d = s.domain;
    var f = Kit.el('div', { 'class': 'flag' }, Kit.el('span', { 'class': 'tick' + (d.visible ? ' on' : '') }), Kit.el('span', { text: tr('visible') }));
    f.addEventListener('click', function () { Kit.send('visible', { on: !d.visible }); });
    v.appendChild(f);
    v.appendChild(line(btn(tr('borders'), '', function () { Kit.send('borders'); })));
    if (d.bring) { v.appendChild(line(risky('bring', tr('bring'), function () { Kit.send('bring'); }))); }
    if (s.map.bought && s.map.bought.length) {
      var back = d.upkeep.prepaid; Object.keys(bought).forEach(function (k) { back += bought[k]; });
      v.appendChild(line(risky('all', tr('release_all', money(back)), function () { Kit.send('release_all'); })));
    }
  }

  // ---------------------------------------------------------------- page
  var VIEWS = { land: land, access: access, beacon: beacon, plots: parcels, more: more };

  function start(v) {
    var box = Kit.el('div', { 'class': 'start' });
    box.appendChild(Kit.el('div', {}, Kit.el('img', { src: 'mod://skyzer_beyond/domain/beacon.png', alt: '' }), tr('start.craft')));
    [['place', 'M2 2h6v6H2Zm7 0h6v6H9Zm7 0h6v6h-6ZM2 9h6v6H2Zm14 0h6v6h-6ZM2 16h6v6H2Zm7 0h6v6H9Zm7 0h6v6h-6ZM12 9l3 3-3 3-3-3Z', '#8fd16a'],
      ['grow', 'M2 9h13v13H2Zm15 0h5v5h-5ZM2 2h5v5H2Zm7 0h13v5H9Zm8 14h5v6h-5Z', '#4fa8ff']].forEach(function (x) {
      var g = glyph(x[1]); g.style.fill = x[2];
      box.appendChild(Kit.el('div', {}, g, tr('start.' + x[0])));
    });
    v.appendChild(box);
  }

  function render() {
    if (!s) { return; }
    var focus = document.activeElement && document.activeElement.getAttribute('data-f');
    var at = focus ? document.activeElement.selectionStart : 0;
    renderBookTabs($('tabs'), s);
    var homes = $('homes'), nav = $('views'), v = $('view'), top = v.scrollTop, d = s.domain;
    clear(homes); clear(nav); clear(v);
    $('root').classList.toggle('empty', !d);
    $('mapbox').hidden = !d;
    $('title').hidden = !d;
    if (!d) { start(v); return; }
    $('root').style.setProperty('--c1', d.color);
    $('title').textContent = d.title;
    if (s.homes.length > 1) {
      s.homes.forEach(function (h) {
        var e = Kit.el('div', { 'class': 'h' + (h.id === d.id ? ' on' : ''), text: h.at, title: h.title });
        e.addEventListener('click', function () { Kit.send('show', { id: h.id }); });
        homes.appendChild(e);
      });
    }
    if (d.manage) {
      Object.keys(VIEWS).forEach(function (id) {
        var e = Kit.el('div', { 'class': 'v' + (id === view ? ' on' : ''), text: tr('view.' + id) });
        e.addEventListener('click', function () { view = id; sure = null; open = null; if (mode !== 'buy' && mode !== 'release') { picked = {}; mode = null; } v.scrollTop = 0; $('msg').textContent = ''; render(); });
        nav.appendChild(e);
      });
    }
    (d.manage ? VIEWS[view] : land)(v);
    v.scrollTop = top;
    draw();
    if (focus) {
      var again = document.querySelector('[data-f="' + focus + '"]');
      if (again) { again.focus(); again.setSelectionRange(at, at); }
    }
  }

  Kit.onState(function (state) {
    if (!state || !state.homes) { return; }
    var was = s && s.domain ? s.domain.id : null, now = state.domain ? state.domain.id : null;
    s = state;
    if (was !== now) { picked = {}; mode = null; sure = null; view = 'land'; draft = {}; open = plot = null; }
    if (state.view && state.domain && state.domain.manage) {
      view = state.view; open = null;
      if (view === 'plots' && state.message && state.message.ok && state.domain.plots.length) { plot = state.domain.plots[state.domain.plots.length - 1].id; }
      delete state.view;
    }
    if (state.message) {
      $('msg').textContent = state.message.text;
      $('msg').className = state.message.ok ? '' : 'bad';
      if (state.message.ok) { picked = {}; mode = null; }
    }
    if (state.map) {
      index();
      Object.keys(picked).forEach(function (k) { if (mode !== 'buy' && mode !== 'release' ? !own[k] : mode === 'buy' ? taken[k] || blocked[k] : bought[k] === undefined) { delete picked[k]; } });
      prune();
      var m = state.map, url = m.here ? 'mod://skyzer_beyond/terrain/' + (m.x - m.r) + '_' + (m.z - m.r) + '_' + (2 * m.r + 1) + '.png' : '';
      if (url !== shot) { shot = url; if (url) { $('ground').src = url + '?v=' + Date.now(); } $('ground').hidden = !url; }
    }
    render();
  });
})();
