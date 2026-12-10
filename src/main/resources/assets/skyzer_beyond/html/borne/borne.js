(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var panel = $('panel'), side = $('side'), tab = 'withdraw', page = 0, last = null;
  var ERR = /invalid_amount|not_representable|insufficient_funds|no_space|unknown_player|nothing_to_deposit/;

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function txKey(t) { return 'economy.borne.tx.' + t; }
  function money(c) { return Kit.money(c, Kit.lang); }

  function show(name) {
    tab = name;
    ['withdraw', 'transfer', 'history'].forEach(function (n) { $('pane-' + n).hidden = n !== name; });
    document.querySelectorAll('#tabs .tab').forEach(function (t) { t.classList.toggle('on', t.getAttribute('data-tab') === name); });
    if (name === 'history') { Kit.send('history', { page: page }); }
  }
  document.querySelectorAll('#tabs .tab').forEach(function (t) {
    t.addEventListener('click', function () { show(t.getAttribute('data-tab')); });
  });

  function render(s) {
    last = s;
    $('balanceNum').textContent = s.balanceText || money(s.balance || 0);
    var msg = $('msg');
    if (s.message) {
      msg.textContent = Kit.t.apply(null, [s.message.key].concat(s.message.args || []));
      msg.className = ERR.test(s.message.key) ? 'err' : '';
    } else { msg.textContent = ''; msg.className = ''; }
    var coins = $('coins'); clear(coins);
    (s.coins || []).forEach(function (c) {
      coins.appendChild(Kit.el('div', { 'class': 'c', title: c.text }, Kit.icon(c.item), Kit.el('span', { text: c.text })));
    });
    var hist = $('hist'); clear(hist);
    var h = s.history || { page: 0, pages: 1, entries: [] };
    page = h.page;
    h.entries.forEach(function (e) {
      hist.appendChild(Kit.el('div', { 'class': 'row' },
        Kit.el('span', { 'class': 't', text: Kit.t(txKey(e.type)) }),
        Kit.el('span', { 'class': 'd ' + (e.delta >= 0 ? 'pos' : 'neg'), text: (e.delta >= 0 ? '+' : '') + e.deltaText }),
        Kit.el('span', { 'class': 'w', text: e.counterpart || e.ref || '' })));
    });
    $('hPage').textContent = (h.page + 1) + ' / ' + h.pages;
    updateTax();
  }
  Kit.onState(render);

  $('hPrev').textContent = '‹'; $('hNext').textContent = '›';
  var quick = $('quick');
  ['10', '100', '1000'].forEach(function (v) {
    var b = Kit.el('button', { 'class': 'kit-btn', text: v });
    b.addEventListener('click', function () { Kit.send('withdraw', { amount: v }); });
    quick.appendChild(b);
  });
  $('wGo').addEventListener('click', function () { Kit.send('withdraw', { amount: $('wAmount').value }); });
  $('orders').addEventListener('click', function () { Kit.send('open_orders', {}); });
  $('depositAll').addEventListener('click', function () { Kit.send('deposit_all', {}); });
  $('tGo').addEventListener('click', function () { Kit.send('transfer', { to: $('tTo').value, amount: $('tAmount').value }); });
  $('hPrev').addEventListener('click', function () { Kit.send('history', { page: Math.max(0, page - 1) }); });
  $('hNext').addEventListener('click', function () { Kit.send('history', { page: Math.min(4, page + 1) }); });
  [['wAmount', function () { Kit.send('withdraw', { amount: $('wAmount').value }); }],
   ['tAmount', function () { Kit.send('transfer', { to: $('tTo').value, amount: $('tAmount').value }); }]].forEach(function (p) {
    $(p[0]).addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { p[1](); } });
  });

  // Aperçu local de la taxe annoncée (le serveur recalcule et fait foi).
  function parse(t) {
    var m = /^(\d{1,12})(?:[.,](\d{1,2}))?$/.exec(String(t).replace(/[\s\u00a0\u202f]/g, ''));
    if (!m) { return null; }
    var d = m[2] ? (m[2].length === 1 ? m[2] + '0' : m[2]) : '00';
    return parseInt(m[1], 10) * 100 + parseInt(d, 10);
  }
  function updateTax() {
    var c = parse($('tAmount').value), bp = last ? last.taxBp || 0 : 0, n = $('taxNote');
    if (c === null || c <= 0) { n.textContent = bp > 0 ? Kit.t('economy.borne.tax_rate', String(bp / 100)) : ''; return; }
    var tax = Math.floor(c * bp / 10000);
    n.textContent = Kit.t('economy.borne.tax_note', money(tax), money(c + tax));
  }
  $('tAmount').addEventListener('input', updateTax);
})();
