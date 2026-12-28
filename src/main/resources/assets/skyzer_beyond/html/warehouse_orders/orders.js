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
  // un fluide se compte en millièmes de seau et s'affiche en seaux
  function qty(item, n) {
    if (item.id !== 'skyzer_beyond:warehouse_drop') { return short(n); }
    return n < 1e6 ? Number((n / 1000).toFixed(1)).toLocaleString(Kit.lang.replace('_', '-')) : short(Math.floor(n / 1000));
  }
  function time(s) {
    if (s < 60) { return Kit.t(T + 'ui.seconds', Math.max(1, Math.round(s))); }
    return Math.round(s / 60) + ' min';
  }

  function chance(o) { return Math.max(1, Math.round(o * 100)) + ' %'; }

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
        c.lastChild.textContent = qty(s[k].item, s[k].n);
        c.className = 'cell' + (k === chosen ? ' on' : '');
      });
      box.hidden = !shown;
      none.hidden = !!shown;
      none.textContent = Kit.t(T + (keys.length ? 'ui.nothing' : 'ui.empty'));
    };
  }

  /* Devis : ingrédients (ce qu'il faut, ce qu'on a), quantité, durée, bouton. La saisie survit aux mises à jour. */
  function Quote(box, onOrder) {
    var amount = 0, last = '', q = null, needs, info, input, go, luck;
    function runs() { return Math.ceil(amount / (q.each * (q.odds || 1)) - 1e-9); }
    function chips() {
      empty(needs);
      q.needs.forEach(function (n) {
        var want = n.n * Math.max(1, runs()), ok = n.have >= want;
        needs.appendChild(Kit.el('span', { 'class': 'need' + (ok ? '' : ' lack'), title: n.item.name }, Kit.icon(n.item), Kit.el('b', { text: qty(n.item, n.have) + '/' + qty(n.item, want) })));
      });
      var secs = q.ticks < 0 ? '' : '≈ ' + time(q.ticks * runs() / 20);
      empty(info);
      info.appendChild(Kit.icon(q.machine));
      info.appendChild(Kit.el('span', { 'class': q.places ? '' : 'lack', text: '× ' + q.places }));
      if (secs) { info.appendChild(Kit.el('em', { text: secs })); }
      luck.hidden = !(q.odds < 1); luck.textContent = Kit.t(T + 'order.tries', chance(q.odds), full(Math.max(1, runs())));
      go.classList.toggle('off', !amount || !q.places);
    }
    function set(n) { amount = Math.max(0, Math.min(99999, n)); input.value = String(amount); chips(); }
    function button(text, title, fn) { var b = Kit.el('button', { 'class': 'kit-btn', text: text, title: title }); b.addEventListener('click', fn); return b; }
    this.draw = function (list) {
      q = list && list[0];
      box.hidden = !q;
      if (!q) { last = ''; empty(box); return; }
      var same = q.item.name + '|' + q.each + '|' + q.odds + '|' + q.needs.map(function (n) { return n.item.name + n.n; }).join();
      if (same !== last) {
        last = same;
        empty(box);
        needs = Kit.el('div', { 'class': 'needs' });
        info = Kit.el('div', { 'class': 'info' });
        luck = Kit.el('div', { 'class': 'luck' });
        input = Kit.el('input', { 'class': 'kit-input', maxlength: '5' });
        input.addEventListener('input', function () { amount = parseInt(input.value.replace(/\D/g, ''), 10) || 0; chips(); });
        input.addEventListener('keydown', function (k) { if (Kit.key(k) === 13 && amount) { onOrder(amount); } });
        go = button(Kit.t(T + 'order.make'), '', function () { if (amount) { onOrder(amount); } });
        go.classList.add('seve');
        box.appendChild(Kit.el('div', { 'class': 'line' }, needs, info));
        box.appendChild(luck);
        box.appendChild(Kit.el('div', { 'class': 'bar' }, button('−', '', function () { set(amount - q.each); }), input, button('+', '', function () { set(amount + q.each); }),
          button(Kit.t(T + 'order.max'), Kit.t(T + 'order.max.tip'), function () { set(Math.max(q.each, Math.floor(q.can * q.each * (q.odds || 1) + 1e-6))); }), go));
        amount = q.each;
        input.value = String(amount);
      }
      chips();
    };
  }

  /* L'objet voulu : les étapes en images, ce qui sera pris, ce qui manque, puis on lance. */
  function Wish(box, send) {
    var last = '', w = null, amount = 1, input, body, go, buy, wait = 0;
    function chip(x, lack) { return Kit.el('span', { 'class': 'need' + (lack ? ' lack' : ''), title: x.item.name }, Kit.icon(x.item), Kit.el('b', { text: qty(x.item, x.n) })); }
    function set(n) {
      amount = Math.max(1, Math.min(99999, n)); input.value = String(amount);
      clearTimeout(wait); wait = setTimeout(function () { send('wish', { item: w.token, count: amount }); }, 250);
    }
    function button(text, fn) { var b = Kit.el('button', { 'class': 'kit-btn', text: text }); b.addEventListener('click', fn); return b; }
    function fill() {
      var way = Kit.el('div', { 'class': 'way' }), needs = Kit.el('div', { 'class': 'needs' }), can = w.state === 'ok' || w.state === 'missing' || w.state === 'asleep';
      empty(body);
      if (!can) { body.appendChild(Kit.el('div', { 'class': 'note' + (w.state === 'searching' ? '' : ' lack'), text: Kit.t(T + 'wish.' + w.state) })); }
      (can ? w.steps : []).forEach(function (s) {
        var by = Kit.icon(s.machine); by.classList.add('by');
        way.appendChild(Kit.el('span', { 'class': 'step', title: s.item.name + ' (' + s.machine.name + ')' }, Kit.icon(s.item), by, Kit.el('b', { text: (s.odds < 1 ? '≈ ' : '') + qty(s.item, s.n) }),
          s.odds < 1 ? Kit.el('i', { title: Kit.t(T + 'order.tries', chance(s.odds), full(s.runs)), text: chance(s.odds) }) : null));
      });
      if ((w.lack || []).length) {
        var lack = Kit.el('div', { 'class': 'place' }, Kit.el('span', { text: Kit.t(T + 'wish.place') }));
        w.lack.forEach(function (m) { lack.appendChild(Kit.el('span', { 'class': 'one' }, Kit.icon(m), Kit.el('b', { text: m.name }))); });
        body.appendChild(lack);
      }
      if (can) {
        w.missing.forEach(function (x) { needs.appendChild(chip(x, true)); });
        w.taken.forEach(function (x) { needs.appendChild(chip(x, false)); });
        body.appendChild(needs); body.appendChild(way);
        if (w.ticks > 0) { body.appendChild(Kit.el('div', { 'class': 'info' }, Kit.el('em', { text: '≈ ' + time(w.ticks / 20) }))); }
        if (w.offer && w.offer.why) { body.appendChild(Kit.el('div', { 'class': 'note', text: w.offer.why })); }
      }
      go.classList.toggle('off', !can);
      go.textContent = Kit.t(T + (w.state === 'missing' ? 'wish.wait' : w.state === 'asleep' ? 'wish.asleep' : 'order.make'));
      go.title = w.state === 'missing' ? Kit.t(T + 'wish.wait.tip') : '';
      var price = w.offer && !w.offer.why ? w.offer.total : -1;
      buy.hidden = price < 0;
      if (price >= 0) { buy.textContent = Kit.t(T + 'wish.buy', Kit.money(price, Kit.lang)); }
    }
    this.draw = function (list) {
      w = list && list[0]; box.hidden = !w;
      if (!w) { last = ''; empty(box); return; }
      if (w.token !== last) {
        last = w.token; empty(box); amount = w.n;
        input = Kit.el('input', { 'class': 'kit-input', maxlength: '5', value: String(amount) });
        input.addEventListener('input', function () { var n = parseInt(input.value.replace(/\D/g, ''), 10); if (n) { set(n); } });
        body = Kit.el('div', { 'class': 'found' });
        go = button('', function () { if (w && amount === w.n && (w.state === 'ok' || w.state === 'missing' || w.state === 'asleep')) { send('make', {}); } });
        go.classList.add('seve');
        buy = button('', function () { if (w && amount === w.n && w.offer && !w.offer.why) { send('buy', { total: w.offer.total }); } });
        buy.classList.add('buy');
        box.appendChild(body);
        box.appendChild(Kit.el('div', { 'class': 'bar' }, button('−', function () { set(amount - 1); }), input, button('+', function () { set(amount + 1); }), go));
        box.appendChild(buy);
      }
      fill();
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
    pause: 'M4 3h3v10H4zM9 3h3v10H9z', play: 'M4 2l10 6-10 6z', star: 'M8 1l2.1 4.6 5 .6-3.7 3.4 1 5L8 12.1 3.6 14.6l1-5L.9 6.2l5-.6z', first: 'M8 2l6 7h-4v5H6V9H2z', stop: 'M3 5l2-2 3 3 3-3 2 2-3 3 3 3-2 2-3-3-3 3-2-2 3-3z'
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
  function list(box, orders, star) {
    var top = box.scrollTop;
    empty(box);
    (orders || []).forEach(function (o, i) {
      var bar = Kit.el('i', {});
      bar.style.width = Math.round(100 * o.made / o.n) + '%';
      var why = o.paused ? 'paused' : o.cause === 'none' ? '' : o.cause;
      var text = Kit.el('div', { 'class': 'what' }, Kit.el('span', { 'class': 'n', text: (o.item.id === 'skyzer_beyond:warehouse_drop' ? qty(o.item, o.made) + ' / ' + qty(o.item, o.n) : full(o.made) + ' / ' + full(o.n)) }),
        why ? Kit.el('small', { text: Kit.t(T + 'cause.' + why) }) : o.odds < 1 && o.places ? Kit.el('small', { 'class': 'at' }, Kit.icon(o.machine), Kit.el('span', { text: '× ' + o.places }), Kit.el('i', { 'class': 'odds', text: chance(o.odds) })) : o.places ? Kit.el('small', { 'class': 'at' }, Kit.icon(o.machine), Kit.el('span', { text: '× ' + o.places })) : null);
      o.missing.forEach(function (m) { text.lastChild.appendChild(Kit.icon(m)); });
      var row = Kit.el('div', { 'class': 'order' + (o.paused ? ' paused' : o.alarm ? ' alarm' : why ? ' wait' : ''), title: o.item.name + ' (' + (o.auto ? Kit.t(T + 'rule.min') : o.mine ? Kit.t(T + 'ui.you') : o.name) + ')' },
        Kit.icon(o.item), text, Kit.el('span', { 'class': 'gauge' }, bar));
      if ((o.steps || []).length) {
        var chain = Kit.el('div', { 'class': 'chain' });
        o.steps.forEach(function (s) {
          chain.appendChild(Kit.el('span', { 'class': s.on ? 'on' : '', title: s.item.name + ' ' + qty(s.item, s.made) + ' / ' + qty(s.item, s.n) }, Kit.icon(s.item), Kit.el('b', { text: qty(s.item, s.n - s.made) })));
        });
        text.appendChild(chain);
      }
      if (star) { row.appendChild(star(o)); }
      if (!o.ending) {
        if (i > 0 && o.cause !== 'asleep') { row.appendChild(act('first', 'first', function () { Kit.send('first', { id: o.id }); })); }
        if (o.cause !== 'asleep') { row.appendChild(act(o.paused ? 'play' : 'pause', o.paused ? 'resume' : 'pause', function () { Kit.send('pause', { id: o.id, on: !o.paused }); })); }
        row.appendChild(act('stop', 'stop', function () { Kit.send('stop', { id: o.id }); }));
      }
      box.appendChild(row);
    });
    box.scrollTop = top;
  }

  return { Stock: Stock, Quote: Quote, Wish: Wish, list: list, act: act, tabs: tabs, short: short, chance: chance, empty: empty };
})();
