(function () {
  'use strict';
  var T = 'warehouse.', cells = {}, timer = 0;
  function $(id) { return document.getElementById(id); }
  function live() { return (Kit.state && Kit.state.live) || {}; }
  function stock() { return (Kit.state && Kit.state.stock) || {}; }
  function plain(s) { return s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, ''); }
  function short(n) {
    if (n < 1000) { return String(n); }
    var k = n < 1e6, v = n / (k ? 1e3 : 1e6), s = v < 10 ? String(Math.floor(v * 10) / 10) : String(Math.floor(v));
    return (Kit.lang.indexOf('fr') === 0 ? s.replace('.', ',') : s) + (k ? 'k' : 'M');
  }

  // boucle sans fin, torche allumée, torche barrée.


  function settings() {
    var l = live();
    document.body.className = l.exporter ? 'exporter' : 'importer';
    $('title').textContent = Kit.t(T + (l.exporter ? 'port.exporter' : 'port.importer'));
    $('all').hidden = l.except ? false : !l.all || !!l.exporter;
    $('all').textContent = Kit.t(T + (l.except && !l.all ? 'port.but' : 'port.everything'));
    ['except', 'wear'].forEach(function (k) { $(k).className = l[k] ? 'on' : ''; $(k).title = Kit.t(T + 'port.' + k + '.tip'); });
    $('most').title = Kit.t(T + (l.exporter ? 'port.up_to.out' : 'port.up_to.in'));
    if (document.activeElement !== $('m')) { $('m').value = l.upTo ? String(l.upTo) : ''; }
    $('keep').hidden = !l.exporter;
    if (document.activeElement !== $('n')) { $('n').value = String(l.keep || 0); }
    Array.prototype.forEach.call($('modes').children, function (b, i) { b.title = Kit.t(T + 'port.mode.' + i); b.className = i === l.mode ? 'on' : ''; });
    var fine = l.status === 'ok' && l.state === 'ok';
    $('robot').className = fine ? '' : l.status === 'ok' && l.state === 'paused' ? 'busy' : 'bad';
    $('doing').textContent = Kit.t(T + (l.status === 'ok' ? 'port.state.' + l.state : 'status.' + l.status));
  }

  // Une case par type, gardée d'un envoi à l'autre. Un clic l'ajoute aux objets choisis.
  function grid() {
    var s = stock(), box = $('grid'), q = plain($('search').value.trim()), shown = 0;
    Object.keys(cells).forEach(function (k) { if (!s[k]) { cells[k].remove(); delete cells[k]; } });
    var keys = Object.keys(s).sort(function (a, b) { return s[b].n - s[a].n || (a < b ? -1 : 1); });
    keys.forEach(function (k, i) {
      var c = cells[k];
      if (!c) {
        var img = Kit.icon(s[k].item);
        img.setAttribute('loading', 'lazy');
        c = cells[k] = Kit.el('div', { 'class': 'cell' }, img, Kit.el('b', {}));
        c.addEventListener('click', function () { Kit.send('filter', { item: k }); });
      }
      if (box.children[i] !== c) { box.insertBefore(c, box.children[i] || null); }
      var on = !q || plain(s[k].item.name).indexOf(q) >= 0;
      c.style.display = on ? '' : 'none';
      shown += on ? 1 : 0;
      c.lastChild.textContent = short(s[k].n);
    });
    box.hidden = !shown;
    $('empty').hidden = !!shown;
    $('empty').textContent = Kit.t(T + (keys.length ? 'ui.nothing' : 'ui.empty'));
  }

  function keep() {
    clearTimeout(timer);
    var v = parseInt($('n').value.replace(/\D/g, ''), 10) || 0;
    if (v !== live().keep) { Kit.send('keep', { n: v }); }
  }

  function most() {
    clearTimeout(timer);
    var v = parseInt($('m').value.replace(/\D/g, ''), 10) || 0;
    if (v !== live().upTo) { Kit.send('up_to', { n: v }); }
  }

  Kit.onState(function () { settings(); grid(); });
  Kit.onPatch(function (p) {
    if (p.stock) { grid(); }
    if (p.live) { settings(); }
  });
  document.addEventListener('DOMContentLoaded', function () {
    Array.prototype.forEach.call($('modes').children, function (b, i) { b.addEventListener('click', function () { Kit.send('mode', { mode: i }); }); });
    $('search').addEventListener('input', grid);
    ['except', 'wear'].forEach(function (k) { $(k).addEventListener('click', function () { Kit.send(k, { on: !live()[k] }); }); });
    $('m').addEventListener('input', function () { clearTimeout(timer); timer = setTimeout(most, 600); });
    $('m').addEventListener('blur', most);
    $('m').addEventListener('keydown', function (k) { if (Kit.key(k) === 13) { $('m').blur(); } });
    $('n').addEventListener('input', function () { clearTimeout(timer); timer = setTimeout(keep, 600); });
    $('n').addEventListener('blur', keep);
    $('n').addEventListener('keydown', function (k) { if (Kit.key(k) === 13) { $('n').blur(); } });
  });
})();
