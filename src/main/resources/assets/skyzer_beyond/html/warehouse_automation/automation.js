(function () {
  'use strict';
  var NS = 'http' + '://www.w3.org/2000/svg', T = 'warehouse.', said = null, hide = 0, tabs = null, tab = 'cards', chosen = '', stock, quote, wish;
  function $(id) { return document.getElementById(id); }
  function s() { return Kit.state || {}; }
  function live() {
    var l = s().live || {}, bad = l.status !== 'ok', list = s().machines || [], box = $('machines');
    $('robot').className = said ? (said.ok ? 'said' : 'bad') : bad ? 'bad' : '';
    $('doing').textContent = said ? said.text : Kit.t(T + 'status.' + l.status);
    document.body.className = (l.ready ? 'ready ' : '') + (l.machine === '*' ? 'table smart' : l.machine ? '' : 'table');
    // la machine : un clic passe à la suivante
    Orders.empty(box);
    var at = Math.max(0, list.map(function (m) { return m.id; }).indexOf(l.machine)), m = list[at];
    if (m) {
      var b = Kit.el('button', { 'class': 'now', title: m.item.name }, Kit.icon(m.item));
      b.addEventListener('click', function () { Kit.send('machine', { id: list[(at + 1) % list.length].id }); });
      var dots = Kit.el('div', { 'class': 'turn' });
      if (list.length > 1) { list.forEach(function (x, i) { dots.appendChild(Kit.el('i', { 'class': i === at ? 'on' : '' })); }); }
      var svg = document.createElementNS(NS, 'svg'), p = document.createElementNS(NS, 'path');
      svg.setAttribute('viewBox', '0 0 24 12'); p.setAttribute('d', 'M1 4h13V0l9 6-9 6V8H1z'); svg.appendChild(p);
      box.appendChild(b); box.appendChild(dots); box.appendChild(svg);
    }
    var r = $('result'); Orders.empty(r);
    if (l.result) { r.appendChild(Kit.icon(l.result)); if (l.resultCount > 1) { r.appendChild(Kit.el('b', { text: String(l.resultCount) })); } }
    $('write').classList.toggle('off', !l.ready || !l.blank);
    var k = $('blank'); Orders.empty(k);
    k.appendChild(Kit.el('img', { 'class': 'kit-icon', src: 'mod://skyzer_beyond/warehouse_automation/card.png' })); k.appendChild(Kit.el('b', { text: '× ' + (l.blank || 0) }));
    k.title = Kit.t(T + 'card.blanks');
    if (tab === 'stock') { stock.draw(s().stock || {}, l.brush); }
  }
  function cards() {
    var box = $('cards'), all = s().cards || [], tools = $('tools'), mine = all.filter(function (c) { return c.id === chosen; })[0];
    Orders.empty(box); Orders.empty(tools);
    all.forEach(function (c) {
      var by = Kit.icon(c.machine); by.classList.add('by');
      var d = Kit.el('div', { 'class': 'card' + (c.id === chosen ? ' on' : '') + (c.flagged ? ' flagged' : ''), title: c.item.name + (c.flagged ? ' : ' + Kit.t(T + 'card.flagged') : '') }, Kit.icon(c.item), by);
      d.addEventListener('click', function () { choose(chosen === c.id ? '' : c.id); });
      box.appendChild(d);
    });
    if (tab !== 'cards') { return; }
    if (mine) {
      tools.appendChild(Kit.el('span', { 'class': 'nm', text: mine.item.name }));
      ['copy', 'erase', 'take'].forEach(function (a) {
        var b = Kit.el('button', { 'class': 'kit-btn', text: Kit.t(T + 'card.' + a), title: Kit.t(T + 'card.' + a + '.tip') });
        b.addEventListener('click', function () { Kit.send(a, { id: mine.id }); });
        tools.appendChild(b);
      });
    } else if (chosen) { choose(''); }
  }
  function choose(id) { chosen = id; Kit.send('choose', { id: id }); cards(); }
  function show() {
    tabs.count('orders', (s().orders || []).length);
    $('cards').hidden = tab !== 'cards'; $('tools').hidden = tab !== 'cards';
    $('search').hidden = tab !== 'stock'; $('orders').hidden = tab !== 'orders';
    $('grid').hidden = true; $('empty').hidden = true;
    var none = tab === 'cards' && !(s().cards || []).length ? 'card.empty' : tab === 'orders' && !(s().orders || []).length ? 'order.nothing' : '';
    if (none) { $('empty').hidden = false; $('empty').textContent = Kit.t(T + none); $(tab).hidden = true; }
    live(); cards();
    Orders.list($('orders'), s().orders);
    quote.draw(tab === 'cards' ? s().quote : null); wish.draw(tab === 'cards' ? s().wish : null);
  }
  function message(m) {
    said = m; live();
    clearTimeout(hide); hide = setTimeout(function () { said = null; live(); }, 4000);
  }
  document.addEventListener('DOMContentLoaded', function () {
    stock = new Orders.Stock($('grid'), $('search'), $('empty'), function (k) { Kit.send('pick', { item: k }); });
    quote = new Orders.Quote($('quote'), function (n) { Kit.send('order', { count: n }); });
    wish = new Orders.Wish($('wish'), function (action, data) { Kit.send(action, data); });
    $('search').addEventListener('input', live);
    $('clear').addEventListener('click', function () { Kit.send('clear', {}); });
    $('write').addEventListener('click', function () { Kit.send('write', {}); });
    $('blank').addEventListener('click', function () { Kit.send('blank', {}); });
    tabs = Orders.tabs(tab, function (t) { tab = t; show(); });
    Kit.onState(show);
    Kit.onPatch(function (p) {
      if (p.message) { message(p.message); }
      if (p.cards || p.orders) { show(); return; }
      if (p.live || p.stock) { live(); }
      if (p.wish) { wish.draw(tab === 'cards' ? s().wish : null); }
      if (p.quote) { quote.draw(tab === 'cards' ? s().quote : null); }
    });
  });
})();
