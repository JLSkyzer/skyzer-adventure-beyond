(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var s = null, on = null, sure = null, draft = {};

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function tr(name, a, b) { var k = 'domain.ui.' + name; return Kit.t(k, a, b); }
  function money(c) { return Kit.money(c, Kit.init && Kit.init.lang); }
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
  function field(id, placeholder, max) {
    var e = Kit.el('input', { 'class': 'kit-input', maxlength: max, placeholder: placeholder, 'data-f': id });
    e.value = draft[id] || '';
    e.addEventListener('input', function () { draft[id] = e.value; });
    return e;
  }
  function line() { var e = Kit.el('div', { 'class': 'line' }); for (var i = 0; i < arguments.length; i++) { if (arguments[i]) { e.appendChild(arguments[i]); } } return e; }
  function pair(label, value, cls) { return Kit.el('div', { 'class': 'pair' }, Kit.el('span', { text: label }), Kit.el('b', { 'class': cls || '', text: value })); }

  /* Le pavé, vu de trois quarts : on reconnaît d'un coup d'œil une boutique d'un terrain. */
  function shape(p) {
    var c = Kit.el('canvas', { width: 320, height: 150 }), g = c.getContext('2d');
    var h = Math.min(p.sy, Math.max(p.sx, p.sz) * 1.200), k = Math.min(300 / (p.sx + p.sz), 130 / ((p.sx + p.sz) / 2 + h)) ;
    var ox = 160 + (p.sz - p.sx) * k / 2, oy = 10 + h * k;
    function at(x, y, z) { return [ox + (x - z) * k, oy + (x + z) * k / 2 - y * k]; }
    function face(color, pts) {
      g.beginPath(); pts.forEach(function (q, i) { var a = at(q[0], q[1], q[2]); if (i) { g.lineTo(a[0], a[1]); } else { g.moveTo(a[0], a[1]); } });
      g.closePath(); g.fillStyle = color; g.fill(); g.strokeStyle = '#f4d06f'; g.lineWidth = 1.500; g.stroke();
    }
    face('rgba(244,208,111,.30)', [[0, 0, 0], [p.sx, 0, 0], [p.sx, 0, p.sz], [0, 0, p.sz]]);
    face('rgba(244,208,111,.14)', [[p.sx, 0, 0], [p.sx, h, 0], [p.sx, h, p.sz], [p.sx, 0, p.sz]]);
    face('rgba(244,208,111,.20)', [[0, 0, p.sz], [p.sx, 0, p.sz], [p.sx, h, p.sz], [0, h, p.sz]]);
    face('rgba(244,208,111,.08)', [[0, h, 0], [p.sx, h, 0], [p.sx, h, p.sz], [0, h, p.sz]]);
    return Kit.el('div', { 'class': 'shape' }, c, Kit.el('span', { text: p.sx + ' × ' + p.sz + ' × ' + p.sy }));
  }

  function offer(v, p) {
    var rent = p.offer === 'rent';
    v.appendChild(pair(tr(rent ? 'plot.rent' : 'plot.price'), rent ? tr('per_week', money(p.price)) : money(p.price)));
    if (rent) {
      v.appendChild(pair(tr('plot.length'), tr('weeks', p.weeks)));
      if (p.deposit) { v.appendChild(pair(tr('plot.deposit'), money(p.deposit))); }
    }
    v.appendChild(pair(tr('balance'), money(s.balance), p.total > s.balance ? 'bad' : ''));
    v.appendChild(btn(tr(rent ? 'plot.sign' : 'plot.buy', money(p.total)), 'seve go', function () {
      Kit.send('sign', { id: p.id, offer: p.offer, total: p.total });
    }, !p.near || p.total > s.balance));
    if (!p.near) { v.appendChild(Kit.el('div', { 'class': 'hint', text: tr('plot.go_there') })); }
  }
  function mine(v, p) {
    if (p.closingIn !== undefined) { v.appendChild(Kit.el('div', { 'class': 'hint bad', text: tr('plot.closing', p.closingIn) })); }
    if (p.phase === 'grace') { v.appendChild(Kit.el('div', { 'class': 'hint bad', text: tr('plot.take_back', p.graceIn) })); return; }
    if (p.phase === 'leased') {
      v.appendChild(pair(tr('plot.rent'), tr('per_week', money(p.rent)), p.late ? 'bad' : ''));
      v.appendChild(pair(tr('plot.next_rent'), p.late ? tr('plot.late') : tr('days_left', p.paidIn), p.late ? 'bad' : ''));
      v.appendChild(pair(tr('plot.lease_end'), tr('days_left', p.endIn)));
      if (p.renewable) { v.appendChild(line(btn(tr('plot.extend'), 'seve', function () { Kit.send('extend', { id: p.id }); }))); }
    }
    v.appendChild(Kit.el('h2', { text: tr('guests') }));
    p.guests.forEach(function (g) {
      v.appendChild(Kit.el('div', { 'class': 'row' }, Kit.el('div', { 'class': 'who', text: g.name }), btn(tr('remove'), '', function () { Kit.send('unguest', { id: p.id, guest: g.id }); })));
    });
    v.appendChild(line(field('guest', tr('player'), 16), btn(tr('allow'), 'seve', function () { Kit.send('guest', { id: p.id, name: draft.guest || '' }); draft.guest = ''; })));
    if (p.phase === 'sold') {
      v.appendChild(Kit.el('h2', { text: tr('plot.resell') }));
      v.appendChild(p.open ? line(Kit.el('b', { 'class': 'num', text: money(p.price) }), btn(tr('plot.withdraw'), '', function () { Kit.send('resell', { id: p.id, price: '' }); }))
        : line(field('price', tr('plot.price_field'), 16), btn(tr('plot.to_sell'), 'seve', function () { Kit.send('resell', { id: p.id, price: draft.price || '?' }); draft.price = ''; })));
    }
    v.appendChild(line(risky('leave', tr(p.phase === 'sold' ? 'plot.give_back' : 'plot.leave'), function () { Kit.send('leave', { id: p.id }); })));
  }

  function render() {
    var list = $('list'), v = $('view');
    clear(list); clear(v);
    var p = s.plots.filter(function (x) { return x.id === on; })[0] || s.plots[0];
    $('name').textContent = p ? p.name : '';
    $('land').textContent = p ? p.land + ', ' + p.x + ', ' + p.y + ', ' + p.z : '';
    if (!p) { v.appendChild(Kit.el('div', { 'class': 'hint', text: tr('plot.nothing') })); return; }
    on = p.id;
    if (s.plots.length > 1) {
      s.plots.forEach(function (x) {
        var e = Kit.el('div', { 'class': 'h' + (x.id === on ? ' on' : ''), text: x.name });
        e.addEventListener('click', function () { on = x.id; sure = null; draft = {}; render(); });
        list.appendChild(e);
      });
    }
    v.appendChild(shape(p));
    if (p.mine) { mine(v, p); } else if (p.open) { offer(v, p); } else { v.appendChild(pair(tr('plot.' + p.phase), p.holder)); }
  }

  Kit.onState(function (state) {
    if (!state || !state.plots) { return; }
    s = state;
    $('msg').textContent = state.message ? state.message.text : '';
    $('msg').className = state.message && !state.message.ok ? 'bad' : '';
    render();
  });
})();
