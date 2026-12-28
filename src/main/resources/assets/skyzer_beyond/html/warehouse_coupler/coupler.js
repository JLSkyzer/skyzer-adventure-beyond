(function () {
  'use strict';
  var T = 'warehouse.', ROLES = ['input', 'output', 'fuel', 'unknown'], CSS = { input: 'in', output: 'out', fuel: 'fuel', reserved: 'reserved', unknown: 'unknown' };
  function $(id) { return document.getElementById(id); }
  function empty(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  // Des faces qui montrent les mêmes cases n'en font qu'une ligne.
  function faces(slots) {
    var by = {}, rows = [];
    slots.forEach(function (s) { (by[s.face] = by[s.face] || []).push(s); });
    Object.keys(by).forEach(function (f) {
      var key = by[f].map(function (s) { return s.index + s.role + s.fixed; }).join();
      var same = rows.filter(function (r) { return r.key === key; })[0];
      if (same) { same.faces.push(f); same.ids.forEach(function (l, i) { l.push(by[f][i].id); }); }
      else { rows.push({ key: key, faces: [f], slots: by[f], ids: by[f].map(function (s) { return [s.id]; }) }); }
    });
    return rows;
  }
  var NS = 'http' + '://www.w3.org/2000/svg', COLORS = ['#34d399', '#38bdf8', '#fbbf24', '#f87171', '#c084fc', '#fb923c', '#f472b6', '#e5e7eb'];
  var MODES = { alone: 'M8 3h8v18H8zM2 10h5v4H2zM17 10h5v4h-5z', entry: 'M12 3h9v18h-9zM2 10h4V6l5 6-5 6v-4H2z', exit: 'M3 3h9v18H3zM13 10h4V6l5 6-5 6v-4h-4z' };
  // Seul, au début ou à la fin d'une chaîne ; deux Coupleurs de la même couleur en font les deux bouts.
  function chain(s) {
    var m = $('modes'), c = $('colors'), l = $('lines');
    empty(m); empty(c); empty(l);
    Object.keys(MODES).forEach(function (id) {
      var svg = document.createElementNS(NS, 'svg'), p = document.createElementNS(NS, 'path');
      svg.setAttribute('viewBox', '0 0 24 24'); p.setAttribute('d', MODES[id]); svg.appendChild(p);
      var b = Kit.el('button', { 'class': 'mode' + (s.mode === id ? ' on' : ''), title: Kit.t(T + 'coupler.' + id + '.tip') }, svg, Kit.el('span', { text: Kit.t(T + 'coupler.' + id) }));
      b.addEventListener('click', function () { Kit.send('mode', { mode: id }); });
      m.appendChild(b);
    });
    c.hidden = !s.mode || s.mode === 'alone';
    COLORS.forEach(function (hex, i) {
      var b = Kit.el('button', { 'class': 'dye' + (s.color === i ? ' on' : ''), title: Kit.t(T + 'coupler.color.tip') });
      b.style.background = hex;
      b.addEventListener('click', function () { Kit.send('color', { color: i }); });
      c.appendChild(b);
    });
    l.hidden = !(s.lines || []).length;
    if (l.hidden) { return; }
    l.appendChild(Kit.el('span', { text: Kit.t(T + 'coupler.does') }));
    [{ id: '', item: null }].concat(s.lines).forEach(function (x) {
      var b = Kit.el('button', { 'class': 'f' + (x.id === s.does ? ' on' : ''), title: x.item ? x.item.name : Kit.t(T + 'coupler.auto.tip') }, x.item ? Kit.icon(x.item) : Kit.el('b', { text: 'A' }));
      b.addEventListener('click', function () { Kit.send('does', { id: x.id }); });
      l.appendChild(b);
    });
  }
  function draw() {
    var s = Kit.state || {}, bad = s.status !== 'ok' ? 'status.' + s.status : !s.found ? 'cause.no_machine' : s.cause !== 'none' ? 'cause.' + s.cause : s.mode !== 'alone' && !s.paired ? 'cause.no_pair' : '';
    chain(s);
    empty($('machine')); $('machine').appendChild(Kit.icon(s.machine));
    var st = $('state'); empty(st); st.className = bad ? 'bad' : '';
    if (s.found) { st.appendChild(Kit.el('span', { text: s.machine.name })); }
    st.appendChild(Kit.el('small', { text: Kit.t(T + (bad || (s.mode && s.mode !== 'alone' ? 'coupler.linked' : '') || ((s.slots || []).length ? 'coupler.ok' : 'coupler.mouth'))) }));
    var w = (s.work || [])[0], box = $('work'); empty(box);
    if (w) { w.in.forEach(function (i) { box.appendChild(Kit.icon(i)); }); box.appendChild(Kit.el('span', { text: '→' })); box.appendChild(Kit.icon(w.item)); box.appendChild(Kit.el('b', { text: '× ' + w.runs })); }
    var slots = s.slots || [], legend = $('legend'), list = $('faces'), top = list.scrollTop; empty(legend); empty(list);
    ['input', 'reserved', 'output', 'fuel', 'unknown'].forEach(function (r) {
      if (slots.some(function (x) { return x.role === r; })) { legend.appendChild(Kit.el('span', { 'class': CSS[r] }, Kit.el('i', {}), Kit.el('span', { text: Kit.t(T + 'role.' + r) }))); }
    });
    legend.hidden = list.hidden = s.mode === 'exit'; // la sortie ne fait que ramasser
    (s.mode === 'exit' ? [] : faces(slots)).forEach(function (row) {
      var line = Kit.el('div', {});
      row.slots.forEach(function (x, i) {
        var b = Kit.el('button', { 'class': 'slot ' + CSS[x.role] + (x.fixed ? ' fixed' : ''), text: String(x.index + 1), title: Kit.t(T + 'role.' + x.role) });
        // un clic change le rôle ; clic droit : laisser le Coupleur décider
        b.addEventListener('click', function () { var n = ROLES[(ROLES.indexOf(x.role) + 1) % ROLES.length]; row.ids[i].forEach(function (id) { Kit.send('role', { slot: id, role: n }); }); });
        b.addEventListener('contextmenu', function () { row.ids[i].forEach(function (id) { Kit.send('role', { slot: id, role: '' }); }); });
        line.appendChild(b);
      });
      list.appendChild(Kit.el('div', { 'class': 'face' }, Kit.el('b', { text: row.faces.length >= 6 ? Kit.t(T + 'face.all') : row.faces.map(function (f) { return Kit.t(T + 'face.' + f); }).join(', ') }), line));
    });
    list.scrollTop = top;
    $('fire').hidden = s.mode === 'exit' || !s.fire && !slots.some(function (x) { return x.role === 'fuel'; });
    var f = $('fuels'); empty(f);
    (s.fuels || []).forEach(function (x) {
      var d = Kit.el('div', { 'class': 'f' + (x.id === s.fuel ? ' on' : ''), title: x.item.name + ' × ' + x.n }, Kit.icon(x.item));
      d.addEventListener('click', function () { Kit.send('fuel', { item: x.id === s.fuel ? '' : x.id }); });
      f.appendChild(d);
    });
  }
  Kit.onState(draw);
  Kit.onPatch(draw);
})();
