(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var last = null, source = { source: 'hand' }, mode = 'sell', exact = false, lots = {};

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function button(label, fn, cls) {
    var b = Kit.el('button', { 'class': 'kit-btn ' + (cls || ''), text: label });
    b.addEventListener('click', fn);
    return b;
  }

  function offer(o) {
    var sell = o.mode === 'sell';
    var stockKey = sell ? 'exchange.stall.stock' : 'exchange.stall.wanted';
    var detail = Kit.t(stockKey, String(o.lots));
    if (!sell) { detail += ' — ' + Kit.t('exchange.stall.have', String(o.have)); }
    var info = Kit.el('div', { 'class': 'info' },
      Kit.el('div', { 'class': 'n', text: o.lot + ' × ' + o.item.name + (o.matchNbt ? ' *' : '') }),
      Kit.el('div', {}, Kit.el('span', { 'class': 'p', text: o.priceText + '  ' }), Kit.el('span', { text: detail })));
    var row = Kit.el('div', { 'class': 'offer' }, Kit.icon(o.item), info);
    if (!sell && !o.funds) { info.appendChild(Kit.el('div', { 'class': 'kit-error', text: Kit.t('exchange.stall.owner_broke') })); }
    if (last.manage) {
      row.appendChild(button(Kit.t('exchange.stall.remove'), function () {
        Kit.send('remove_offer', { index: o.index, rev: last.rev });
      }, 'danger'));
    }
    var count = Kit.el('input', { 'class': 'kit-input', maxlength: '2', inputmode: 'numeric' });
    count.value = lots[o.index] || '1';
    count.addEventListener('input', function () { lots[o.index] = count.value; });
    var go = button(Kit.t(sell ? 'exchange.stall.buy' : 'exchange.stall.sell'), function () {
      var n = parseInt(count.value, 10);
      if (n >= 1 && n <= last.maxLots) { Kit.send(sell ? 'buy' : 'sell', { index: o.index, lots: n, rev: last.rev }); }
    }, 'seve');
    go.disabled = o.lots < 1;
    row.appendChild(count);
    row.appendChild(go);
    return row;
  }

  function config(s) {
    if (document.activeElement !== $('name')) { $('name').value = s.nameValue; }
    var faces = $('faces'); clear(faces);
    (s.faces || []).forEach(function (f) {
      var key = 'exchange.stall.face_' + f.face;
      var b = button(Kit.t(key), function () { Kit.send('link', { face: f.face }); }, f.on ? 'on' : '');
      b.disabled = !f.ok && !f.on;
      faces.appendChild(b);
    });
    var hand = $('fromHand');
    hand.textContent = Kit.t('exchange.stall.from_hand', s.hand ? s.hand.name : '-');
    hand.className = 'kit-btn' + (source.source === 'hand' ? ' on' : '');
    var storage = $('storage'); clear(storage);
    (s.storage || []).forEach(function (it) {
      var e = Kit.el('div', { 'class': 'pick' + (source.slot === it.slot ? ' on' : '') }, Kit.icon(it.item));
      e.addEventListener('click', function () { source = { source: 'storage', slot: it.slot }; config(last); });
      storage.appendChild(e);
    });
    var modeKey = 'exchange.stall.mode_' + mode;
    $('mode').textContent = Kit.t(modeKey);
    var exactKey = exact ? 'exchange.stall.exact_on' : 'exchange.stall.exact_off';
    $('exact').textContent = Kit.t(exactKey);
  }

  Kit.onState(function (s) {
    if (!s || !s.offers) { return; }
    last = s;
    $('title').textContent = s.name || Kit.t('exchange.stall.title');
    $('owner').textContent = Kit.t('exchange.stall.owner', s.owner);
    $('balance').textContent = s.balance;
    $('warn').hidden = s.connected;
    $('msg').textContent = s.message ? Kit.t(s.message.key) : '';
    var list = $('offers'); clear(list);
    if (!s.offers.length) { list.appendChild(Kit.el('div', { 'class': 'empty', text: Kit.t('exchange.stall.empty') })); }
    s.offers.forEach(function (o) { list.appendChild(offer(o)); });
    $('manage').hidden = !s.manage;
    if (s.manage) { config(s); }
  });

  $('rename').addEventListener('click', function () { Kit.send('rename', { name: $('name').value }); });
  $('fromHand').addEventListener('click', function () { source = { source: 'hand' }; config(last); });
  $('mode').addEventListener('click', function () { mode = mode === 'sell' ? 'buy' : 'sell'; config(last); });
  $('exact').addEventListener('click', function () { exact = !exact; config(last); });
  $('add').addEventListener('click', function () {
    Kit.send('add_offer', { source: source.source, slot: source.slot, matchNbt: exact,
      lotSize: parseInt($('lot').value, 10) || 0, price: $('price').value, mode: mode });
  });
  $('refresh').addEventListener('click', function () { Kit.send('refresh', {}); });
})();
