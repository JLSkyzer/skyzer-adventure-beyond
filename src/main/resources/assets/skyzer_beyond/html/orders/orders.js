(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var last = null, view = 'all', source = 'hand', item = null, itemName = '', exact = false, counts = {};

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function query(extra) {
    var p = { view: view, text: $('text').value, page: last ? last.page : 0 };
    Object.keys(extra || {}).forEach(function (k) { p[k] = extra[k]; });
    return p;
  }
  function list(page) { Kit.send('list', query({ page: page })); }

  function show(v) {
    view = v;
    $('vAll').classList.toggle('on', v === 'all');
    $('vMine').classList.toggle('on', v === 'mine');
    $('vNew').classList.toggle('on', v === 'create');
    $('create').hidden = v !== 'create';
    $('rows').hidden = v === 'create';
    $('pager').hidden = v === 'create';
    $('searchLine').hidden = v === 'mine';
    $('text').value = '';
    list(0);
  }

  function row(o) {
    var info = Kit.el('div', { 'class': 'info' },
      Kit.el('div', { 'class': 'n', text: o.remaining + ' / ' + o.quantity + ' × ' + o.item.name + (o.matchNbt ? ' *' : '') }),
      Kit.el('div', {}, Kit.el('span', { 'class': 'p', text: Kit.t('exchange.orders.each', o.unitText) }),
        Kit.el('span', { text: ' — ' + o.buyer + ' — ' + Kit.t('exchange.orders.hours_left', String(o.hoursLeft)) })));
    var e = Kit.el('div', { 'class': 'row' }, Kit.icon(o.item), info);
    var b;
    if (o.mine) {
      b = Kit.el('button', { 'class': 'kit-btn danger', text: Kit.t('exchange.orders.cancel') });
      b.addEventListener('click', function () { Kit.send('cancel', query({ id: o.id })); });
      e.appendChild(b);
      return e;
    }
    info.appendChild(Kit.el('div', { text: Kit.t('exchange.orders.have', String(o.have)) }));
    var input = Kit.el('input', { 'class': 'kit-input', maxlength: '7', inputmode: 'numeric' });
    input.value = counts[o.id] || String(Math.min(o.have, o.remaining));
    input.addEventListener('input', function () { counts[o.id] = input.value; });
    b = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('exchange.orders.fill') });
    b.disabled = o.have < 1;
    b.addEventListener('click', function () {
      var n = parseInt(input.value, 10);
      delete counts[o.id];
      if (n >= 1) { Kit.send('fill', query({ id: o.id, qty: n })); }
    });
    e.appendChild(input);
    e.appendChild(b);
    return e;
  }

  function total() {
    var m = /^(\d{1,9})(?:[.,](\d{1,2}))?$/.exec($('unit').value.replace(/\s/g, ''));
    var q = parseInt($('qty').value, 10);
    if (!m || !(q > 0)) { $('total').textContent = ''; return; }
    var d = m[2] ? (m[2].length === 1 ? m[2] + '0' : m[2]) : '00';
    var cents = (parseInt(m[1], 10) * 100 + parseInt(d, 10)) * q;
    $('total').textContent = Kit.t('exchange.orders.total', Kit.money(cents, Kit.lang));
  }

  function chosen() {
    if (!last) { return; }
    var hand = $('fromHand');
    hand.textContent = Kit.t('exchange.orders.from_hand', last.hand ? last.hand.name : '-');
    hand.className = 'kit-btn' + (source === 'hand' ? ' on' : '');
    var exactKey = exact ? 'exchange.orders.exact_on' : 'exchange.orders.exact_off';
    $('exact').textContent = Kit.t(exactKey);
    $('exact').disabled = source !== 'hand';
    var name = source === 'hand' ? (last.hand ? last.hand.name : '') : itemName;
    $('chosen').textContent = name ? Kit.t('exchange.orders.chosen', name) : '';
    total();
  }

  Kit.onState(function (s) {
    if (!s || !s.orders) { return; }
    last = s;
    renderBookTabs($('tabs'), s);
    $('balance').textContent = s.balance;
    $('count').textContent = Kit.t('exchange.orders.count', String(s.count), String(s.max));
    $('msg').textContent = s.message ? Kit.t(s.message.key) : '';
    var rows = $('rows'); clear(rows);
    if (!s.orders.length) { rows.appendChild(Kit.el('div', { 'class': 'empty', text: Kit.t('exchange.orders.empty') })); }
    s.orders.forEach(function (o) { rows.appendChild(row(o)); });
    $('pageInfo').textContent = (s.page + 1) + ' / ' + s.pages;
    var suggest = $('suggest'); clear(suggest);
    (s.suggest || []).forEach(function (it) {
      var e = Kit.el('div', { 'class': 'pick' + (source === 'id' && item === it.id ? ' on' : '') }, Kit.icon(it.item));
      e.addEventListener('click', function () { source = 'id'; item = it.id; itemName = it.item.name; chosen(); });
      suggest.appendChild(e);
    });
    chosen();
  });

  $('prev').textContent = '‹'; $('next').textContent = '›';
  $('vAll').addEventListener('click', function () { show('all'); });
  $('vMine').addEventListener('click', function () { show('mine'); });
  $('vNew').addEventListener('click', function () { show('create'); });
  $('prev').addEventListener('click', function () { if (last) { list(last.page - 1); } });
  $('next').addEventListener('click', function () { if (last) { list(last.page + 1); } });
  $('search').addEventListener('click', function () { list(0); });
  $('text').addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { list(0); } });
  $('fromHand').addEventListener('click', function () { source = 'hand'; chosen(); });
  $('exact').addEventListener('click', function () { exact = !exact; chosen(); });
  $('qty').addEventListener('input', total);
  $('unit').addEventListener('input', total);
  $('make').addEventListener('click', function () {
    Kit.send('create', query({ source: source, item: item, matchNbt: exact,
      quantity: parseInt($('qty').value, 10) || 0, unitPrice: $('unit').value }));
  });
  $('vAll').classList.add('on');
})();
