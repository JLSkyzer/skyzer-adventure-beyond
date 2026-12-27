(function () {
  'use strict';
  var T = 'warehouse.';
  function $(id) { return document.getElementById(id); }
  function draw() {
    var s = Kit.state || {}, l = s.live || {}, list = s.orders || [];
    $('robot').className = l.status === 'ok' ? '' : 'bad';
    $('doing').textContent = Kit.t(T + 'status.' + l.status);
    Orders.list($('orders'), list);
    $('empty').hidden = !!list.length;
  }
  Kit.onState(draw);
  Kit.onPatch(draw);
})();
