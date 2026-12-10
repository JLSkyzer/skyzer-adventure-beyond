(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var last = null, rev = null, lockedUntil = 0, timer = null;

  function status(el, st) {
    var key = 'exchange.trade.status_' + st;
    el.textContent = Kit.t(key);
    el.className = 'st ' + st;
  }

  function button() {
    if (!last) { return; }
    var go = $('go'), me = last.me.status, other = last.partner.status;
    var left = Math.max(0, lockedUntil - Date.now()), key, off = false;
    if (left > 0) { key = 'exchange.trade.locked'; off = true; }
    else if (me === 'editing') { key = 'exchange.trade.ready'; }
    else if (me === 'ready' && other !== 'editing') { key = 'exchange.trade.confirm'; }
    else if (me === 'ready') { key = 'exchange.trade.waiting'; off = true; }
    else { key = 'exchange.trade.confirmed'; off = true; }
    go.textContent = Kit.t(key, String(Math.ceil(left / 1000)));
    go.disabled = off;
    clearTimeout(timer);
    if (left > 0) { timer = setTimeout(button, Math.min(left, 250)); }
  }

  Kit.onState(function (s) {
    if (!s || !s.me) { return; }
    last = s;
    if (s.rev !== rev) { rev = s.rev; lockedUntil = Date.now() + (s.lockMillis || 0); }
    $('partner').textContent = s.partnerName || '';
    $('myMoney').textContent = s.me.moneyText;
    $('theirMoney').textContent = s.partner.moneyText;
    status($('myStatus'), s.me.status);
    status($('partnerStatus'), s.partner.status);
    $('msg').textContent = s.message ? Kit.t(s.message.key) : '';
    button();
  });

  function money() { Kit.send('set_money', { amount: $('amount').value }); }
  $('set').addEventListener('click', money);
  $('amount').addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { money(); } });
  $('go').addEventListener('click', function () { if (last) { Kit.send('validate', { rev: last.rev }); } });
  $('cancel').addEventListener('click', function () { Kit.send('cancel', {}); });
})();
