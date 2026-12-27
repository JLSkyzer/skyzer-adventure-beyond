(function () {
  'use strict';
  var T = 'warehouse.', said = null, hide = 0, stock, quote, tabs = null;
  function $(id) { return document.getElementById(id); }
  function s() { return Kit.state || {}; }
  function live() {
    var l = s().live || {}, bad = l.status !== 'ok';
    $('robot').className = said ? (said.ok ? 'said' : 'bad') : bad ? 'bad' : '';
    $('doing').textContent = said ? said.text : Kit.t(T + 'status.' + l.status);
    if (tabs.now() === 'stock') { stock.draw(s().stock || {}, l.brush); }
  }
  function made() {
    var q = (s().quote || [])[0], box = $('made');
    Orders.empty(box);
    document.body.classList.toggle('ready', !!q);
    if (q) { box.appendChild(Kit.icon(q.item)); if (q.each > 1) { box.appendChild(Kit.el('b', { text: String(q.each) })); } }
    quote.draw(s().quote);
  }
  // une commande partie se voit dans l'onglet : son nombre y est écrit
  function show() {
    var list = s().orders || [], running = tabs.now() === 'orders';
    tabs.count('orders', list.length);
    $('search').hidden = running; $('orders').hidden = !running || !list.length;
    $('grid').hidden = running; $('empty').hidden = !running || !!list.length;
    $('empty').textContent = Kit.t(T + 'order.nothing');
    Orders.list($('orders'), list);
    live();
  }
  function message(m) {
    said = m; live();
    clearTimeout(hide); hide = setTimeout(function () { said = null; live(); }, 4000);
  }
  document.addEventListener('DOMContentLoaded', function () {
    stock = new Orders.Stock($('grid'), $('search'), $('empty'), function (k) { Kit.send('pick', { item: k }); });
    quote = new Orders.Quote($('quote'), function (n) { Kit.send('order', { count: n }); });
    tabs = Orders.tabs('stock', show);
    $('search').addEventListener('input', live);
    $('clear').addEventListener('click', function () { Kit.send('clear', {}); });
    Kit.onState(function () { made(); show(); });
    Kit.onPatch(function (p) {
      if (p.stock || p.live) { live(); }
      if (p.quote) { made(); }
      if (p.orders) { show(); }
      if (p.message) { message(p.message); }
    });
  });
})();
