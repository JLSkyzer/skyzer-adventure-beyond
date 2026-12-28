(function () {
  'use strict';
  var T = 'warehouse.';
  var chosen = null, amount = null, cells = {}, typed = false, said = null, hide = 0;
  function $(id) { return document.getElementById(id); }
  function empty(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function short(n) {
    if (n < 1000) { return String(n); }
    var k = n < 1e6, v = n / (k ? 1e3 : 1e6), s = v < 10 ? String(Math.floor(v * 10) / 10) : String(Math.floor(v));
    return (Kit.lang.indexOf('fr') === 0 ? s.replace('.', ',') : s) + (k ? 'k' : 'M');
  }
  function full(n) { return Number(n).toLocaleString(Kit.lang.replace('_', '-')); }
  function plain(s) { return s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, ''); }
  // un fluide ne passe pas par le Hub : il se prend à la Cuve
  function stock() {
    var all = (Kit.state && Kit.state.stock) || {}, s = {};
    Object.keys(all).forEach(function (k) { if (all[k].item.id !== 'skyzer_beyond:warehouse_drop') { s[k] = all[k]; } });
    return s;
  }
  function free(e) { return Math.max(0, e.n - e.kept); }

  // Une case par type, gardée d'un envoi à l'autre : la page ne clignote pas et garde sa position.
  function grid() {
    var s = stock(), box = $('grid'), q = plain($('search').value.trim()), shown = 0;
    Object.keys(cells).forEach(function (k) { if (!s[k]) { cells[k].remove(); delete cells[k]; } });
    var keys = Object.keys(s).sort(function (a, b) { return s[b].n - s[a].n || (a < b ? -1 : 1); });
    keys.forEach(function (k, i) {
      var e = s[k], c = cells[k];
      if (!c) {
        var img = Kit.icon(e.item);
        img.setAttribute('loading', 'lazy');
        c = cells[k] = Kit.el('div', { 'class': 'cell' }, img, Kit.el('b', {}));
        c.addEventListener('click', function () { if (chosen !== k) { amount = null; } chosen = k; typed = false; draw(); });
        c.addEventListener('dblclick', function () { ask(Math.min(free(stock()[k]), stock()[k].max)); });
      }
      if (box.children[i] !== c) { box.insertBefore(c, box.children[i] || null); }
      var on = !q || plain(e.item.name).indexOf(q) >= 0;
      c.style.display = on ? '' : 'none';
      shown += on ? 1 : 0;
      c.lastChild.textContent = short(e.n);
      c.className = 'cell' + (k === chosen ? ' on' : '') + (free(e) ? '' : ' gone');
    });
    box.hidden = !shown;
    $('empty').hidden = !!shown;
    $('empty').textContent = Kit.t(T + (keys.length ? 'ui.nothing' : 'ui.empty'));
  }

  function ask(n) {
    if (chosen && n > 0) { Kit.send('ask', { item: chosen, count: n }); }
  }

  function askBar() {
    var box = $('ask'), e = chosen && stock()[chosen];
    if (typed && e && document.activeElement && document.activeElement.id === 'n') { return; }
    empty(box);
    if (!e) { chosen = null; return; }
    if (amount === null) { amount = Math.min(e.max, Math.max(1, free(e))); }
    var name = Kit.el('span', { 'class': 'nm', text: e.item.name });
    name.appendChild(Kit.el('small', { text: full(e.n) + (e.kept ? ' (' + Kit.t(T + 'ui.kept', full(e.kept)) + ')' : '') }));
    var input = Kit.el('input', { 'class': 'kit-input', id: 'n', maxlength: '7', value: String(amount) });
    input.addEventListener('input', function () { typed = true; amount = parseInt(input.value.replace(/\D/g, ''), 10) || 0; });
    input.addEventListener('keydown', function (k) { if (Kit.key(k) === 13) { ask(amount); } });
    function set(v) { return function () { amount = v; input.value = String(v); }; }
    function button(key, cls, fn) { var b = Kit.el('button', { 'class': 'kit-btn ' + cls, text: Kit.t(T + key) }); b.addEventListener('click', fn); return b; }
    [Kit.icon(e.item), name, input, button('ui.stack', '', set(Math.min(e.max, free(e)))), button('ui.all', '', set(free(e))),
      button('ui.ask', 'seve', function () { ask(amount); })].forEach(function (x) { box.appendChild(x); });
  }

  function live() {
    var l = (Kit.state && Kit.state.live) || {}, r = l.robot, bad = l.status !== 'ok' ? 'status.' + l.status : r && r.problem !== 'none' ? 'problem.' + r.problem : null;
    $('robot').className = said ? (said.ok ? 'said' : 'bad') : bad ? 'bad' : r && r.doing !== 'idle' ? 'busy' : '';
    $('doing').textContent = said ? said.text : Kit.t(T + (bad || (r ? (r.slow ? 'robot.slow' : 'robot.' + r.doing) : 'status.no_data'))) + (!said && r && r.total > 1 ? '  ' + r.busy + '/' + r.total : '');
    document.querySelector('.power i').style.width = (r ? r.energy : 0) + '%';
    var q = $('queue'); empty(q);
    (l.queue || []).forEach(function (x) {
      var row = Kit.el('div', { 'class': 'req' + (x.active ? ' active' : '') }, Kit.icon(x.item), Kit.el('span', { 'class': 'n', text: '× ' + full(x.n) }),
        Kit.el('span', { 'class': 'who', text: x.mine ? Kit.t(T + 'ui.you') : x.name }), Kit.el('span', { 'class': 't', text: x.wait < 0 ? '…' : Kit.t(T + 'ui.seconds', x.wait) }));
      if (x.mine && !x.active) {
        var c = Kit.el('span', { 'class': 'x', title: Kit.t(T + 'ui.cancel'), text: '×' });
        c.addEventListener('click', function () { Kit.send('cancel', { id: x.id }); });
        row.appendChild(c);
      }
      q.appendChild(row);
    });
  }

  function draw() { grid(); askBar(); live(); }

  // La réponse à une demande prend quelques secondes la place de l'état du robot.
  function message(m) {
    said = m; live();
    clearTimeout(hide); hide = setTimeout(function () { said = null; live(); }, 4000);
  }

  Kit.onState(draw);
  Kit.onPatch(function (p) {
    if (p.stock) { grid(); askBar(); }
    if (p.live) { live(); }
    if (p.message) { message(p.message); }
  });
  document.addEventListener('DOMContentLoaded', function () { $('search').addEventListener('input', grid); });
})();
