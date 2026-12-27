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
  function draw() {
    var s = Kit.state || {}, bad = s.status !== 'ok' ? 'status.' + s.status : !s.found ? 'cause.no_machine' : s.cause !== 'none' ? 'cause.' + s.cause : '';
    empty($('machine')); $('machine').appendChild(Kit.icon(s.machine));
    var st = $('state'); empty(st); st.className = bad ? 'bad' : '';
    if (s.found) { st.appendChild(Kit.el('span', { text: s.machine.name })); }
    st.appendChild(Kit.el('small', { text: Kit.t(T + (bad || ((s.slots || []).length ? 'coupler.ok' : 'coupler.mouth'))) }));
    var w = (s.work || [])[0], box = $('work'); empty(box);
    if (w) { w.in.forEach(function (i) { box.appendChild(Kit.icon(i)); }); box.appendChild(Kit.el('span', { text: '→' })); box.appendChild(Kit.icon(w.item)); box.appendChild(Kit.el('b', { text: '× ' + w.runs })); }
    var slots = s.slots || [], legend = $('legend'), list = $('faces'), top = list.scrollTop; empty(legend); empty(list);
    ['input', 'reserved', 'output', 'fuel', 'unknown'].forEach(function (r) {
      if (slots.some(function (x) { return x.role === r; })) { legend.appendChild(Kit.el('span', { 'class': CSS[r] }, Kit.el('i', {}), Kit.el('span', { text: Kit.t(T + 'role.' + r) }))); }
    });
    faces(slots).forEach(function (row) {
      var line = Kit.el('div', {});
      row.slots.forEach(function (x, i) {
        var b = Kit.el('button', { 'class': 'slot ' + CSS[x.role] + (x.fixed ? ' fixed' : ''), text: String(x.index + 1), title: Kit.t(T + 'role.' + x.role) });
        // un clic change le rôle ; clic droit : laisser le Coupleur décider
        b.addEventListener('click', function () { var n = ROLES[(ROLES.indexOf(x.role) + 1) % ROLES.length]; row.ids[i].forEach(function (id) { Kit.send('role', { slot: id, role: n }); }); });
        b.addEventListener('contextmenu', function () { row.ids[i].forEach(function (id) { Kit.send('role', { slot: id, role: '' }); }); });
        line.appendChild(b);
      });
      list.appendChild(Kit.el('div', { 'class': 'face' }, Kit.el('b', { text: row.faces.length === 6 ? Kit.t(T + 'face.all') : row.faces.map(function (f) { return Kit.t(T + 'face.' + f); }).join(', ') }), line));
    });
    list.scrollTop = top;
    $('fire').hidden = !slots.some(function (x) { return x.role === 'fuel'; });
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
