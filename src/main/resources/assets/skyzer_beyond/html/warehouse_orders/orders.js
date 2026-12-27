/* Fabriquer : stock à piocher, devis et commandes en cours, communs aux pages de l'Entrepôt. */
var Orders = (function () {
  'use strict';
  var T = 'warehouse.';
  function empty(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function plain(s) { return s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, ''); }
  function full(n) { return Number(n).toLocaleString(Kit.lang.replace('_', '-')); }
  function short(n) {
    if (n < 1000) { return String(n); }
    var k = n < 1e6, v = n / (k ? 1e3 : 1e6), s = v < 10 ? String(Math.floor(v * 10) / 10) : String(Math.floor(v));
    return (Kit.lang.indexOf('fr') === 0 ? s.replace('.', ',') : s) + (k ? 'k' : 'M');
  }
  function time(s) {
    if (s < 60) { return Kit.t(T + 'ui.seconds', Math.max(1, Math.round(s))); }
    return Math.round(s / 60) + ' min';
  }

  // Une case par type, gardée d'un envoi à l'autre : la page ne clignote pas et garde sa position.
  function Stock(box, search, none, onPick) {
    var cells = {};
    this.draw = function (s, chosen) {
      var q = plain(search.value.trim()), shown = 0;
      Object.keys(cells).forEach(function (k) { if (!s[k]) { cells[k].remove(); delete cells[k]; } });
      var keys = Object.keys(s).sort(function (a, b) { return s[b].n - s[a].n || (a < b ? -1 : 1); });
      keys.forEach(function (k, i) {
        var c = cells[k];
        if (!c) {
          var img = Kit.icon(s[k].item);
          img.setAttribute('loading', 'lazy');
          c = cells[k] = Kit.el('div', { 'class': 'cell' }, img, Kit.el('b', {}));
          c.addEventListener('click', function () { onPick(k); });
        }
        if (box.children[i] !== c) { box.insertBefore(c, box.children[i] || null); }
        var on = !q || plain(s[k].item.name).indexOf(q) >= 0;
        c.style.display = on ? '' : 'none';
        shown += on ? 1 : 0;
        c.lastChild.textContent = short(s[k].n);
        c.className = 'cell' + (k === chosen ? ' on' : '');
      });
      box.hidden = !shown;
      none.hidden = !!shown;
      none.textContent = Kit.t(T + (keys.length ? 'ui.nothing' : 'ui.empty'));
    };
  }

  /* Devis : ingrédients (ce qu'il faut, ce qu'on a), quantité, durée, bouton. La saisie survit aux mises à jour. */
  function Quote(box, onOrder) {
    var amount = 0, last = '', q = null, needs, info, input, go;
    function runs() { return Math.ceil(amount / q.each); }
    function chips() {
      empty(needs);
      q.needs.forEach(function (n) {
        var want = n.n * Math.max(1, runs()), ok = n.have >= want;
        needs.appendChild(Kit.el('span', { 'class': 'need' + (ok ? '' : ' lack'), title: n.item.name }, Kit.icon(n.item), Kit.el('b', { text: short(n.have) + '/' + short(want) })));
      });
      var secs = q.ticks < 0 ? '' : '≈ ' + time(q.ticks * runs() / 20);
      empty(info);
      info.appendChild(Kit.icon(q.machine));
      info.appendChild(Kit.el('span', { 'class': q.places ? '' : 'lack', text: '× ' + q.places }));
      if (secs) { info.appendChild(Kit.el('em', { text: secs })); }
      go.classList.toggle('off', !amount || !q.places);
    }
    function set(n) { amount = Math.max(0, Math.min(99999, n)); input.value = String(amount); chips(); }
    function button(text, title, fn) { var b = Kit.el('button', { 'class': 'kit-btn', text: text, title: title }); b.addEventListener('click', fn); return b; }
    this.draw = function (list) {
      q = list && list[0];
      box.hidden = !q;
      if (!q) { last = ''; empty(box); return; }
      var same = q.item.name + '|' + q.each + '|' + q.needs.map(function (n) { return n.item.name + n.n; }).join();
      if (same !== last) {
        last = same;
        empty(box);
        needs = Kit.el('div', { 'class': 'needs' });
        info = Kit.el('div', { 'class': 'info' });
        input = Kit.el('input', { 'class': 'kit-input', maxlength: '5' });
        input.addEventListener('input', function () { amount = parseInt(input.value.replace(/\D/g, ''), 10) || 0; chips(); });
        input.addEventListener('keydown', function (k) { if (Kit.key(k) === 13 && amount) { onOrder(amount); } });
        go = button(Kit.t(T + 'order.make'), '', function () { if (amount) { onOrder(amount); } });
        go.classList.add('seve');
        box.appendChild(Kit.el('div', { 'class': 'line' }, needs, info));
        box.appendChild(Kit.el('div', { 'class': 'bar' }, button('−', '', function () { set(amount - q.each); }), input, button('+', '', function () { set(amount + q.each); }),
          button(Kit.t(T + 'order.max'), Kit.t(T + 'order.max.tip'), function () { set(Math.max(q.each, q.can * q.each)); }), go));
        amount = q.each;
        input.value = String(amount);
      }
      chips();
    };
  }

  /* Onglets d'une page : show(nom) à chaque changement ; count affiche un nombre à côté d'un onglet. */
  function tabs(first, show) {
    var now = first;
    function mark() { document.querySelectorAll('#tabs button').forEach(function (b) { b.classList.toggle('on', b.getAttribute('data-to') === now); }); }
    document.querySelectorAll('#tabs button').forEach(function (b) { b.addEventListener('click', function () { now = b.getAttribute('data-to'); mark(); show(now); }); });
    mark();
    return { now: function () { return now; }, count: function (to, n) { document.querySelector('#tabs button[data-to="' + to + '"]').setAttribute('data-n', n || ''); } };
  }

  var ICONS = {
    pause: 'M4 3h3v10H4zM9 3h3v10H9z', play: 'M4 2l10 6-10 6z', first: 'M8 2l6 7h-4v5H6V9H2z', stop: 'M3 5l2-2 3 3 3-3 2 2-3 3 3 3-2 2-3-3-3 3-2-2 3-3z'
  };
  function act(name, tip, fn) {
    var b = Kit.el('span', { 'class': 'act ' + name, title: Kit.t(T + 'order.' + tip) });
    var svg = document.createElementNS('http' + '://www.w3.org/2000/svg', 'svg'), p = document.createElementNS('http' + '://www.w3.org/2000/svg', 'path');
    svg.setAttribute('viewBox', '0 0 16 16');
    p.setAttribute('d', ICONS[name]);
    svg.appendChild(p);
    b.appendChild(svg);
    b.addEventListener('click', fn);
    return b;
  }

  /* Commandes en cours : l'objet, la barre, ce qui la retient, trois actions en images. */
  function list(box, orders) {
    var top = box.scrollTop;
    empty(box);
    (orders || []).forEach(function (o, i) {
      var bar = Kit.el('i', {});
      bar.style.width = Math.round(100 * o.made / o.n) + '%';
      var why = o.paused ? 'paused' : o.cause === 'none' ? '' : o.cause;
      var text = Kit.el('div', { 'class': 'what' }, Kit.el('span', { 'class': 'n', text: full(o.made) + ' / ' + full(o.n) }),
        why ? Kit.el('small', { text: Kit.t(T + 'cause.' + why) }) : o.places ? Kit.el('small', { 'class': 'at' }, Kit.icon(o.machine), Kit.el('span', { text: '× ' + o.places })) : null);
      o.missing.forEach(function (m) { text.lastChild.appendChild(Kit.icon(m)); });
      var row = Kit.el('div', { 'class': 'order' + (o.paused ? ' paused' : o.alarm ? ' alarm' : why ? ' wait' : ''), title: o.item.name + ' (' + (o.mine ? Kit.t(T + 'ui.you') : o.name) + ')' },
        Kit.icon(o.item), text, Kit.el('span', { 'class': 'gauge' }, bar));
      if (!o.ending) {
        if (i > 0) { row.appendChild(act('first', 'first', function () { Kit.send('first', { id: o.id }); })); }
        row.appendChild(act(o.paused ? 'play' : 'pause', o.paused ? 'resume' : 'pause', function () { Kit.send('pause', { id: o.id, on: !o.paused }); }));
        row.appendChild(act('stop', 'stop', function () { Kit.send('stop', { id: o.id }); }));
      }
      box.appendChild(row);
    });
    box.scrollTop = top;
  }

  return { Stock: Stock, Quote: Quote, list: list, tabs: tabs, short: short, empty: empty };
})();
