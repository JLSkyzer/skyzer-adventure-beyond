(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var panel = $('panel');

  Kit.onState(function (init) {
    $('title').textContent = init.name || '';
    $('stats').textContent = Kit.t('essentials.invsee.stats', init.health, init.food);
    $('ro').hidden = !!init.modify;
  });

  Kit.onLayout(function (l) {
    if (!l.panel) { return; }
    panel.style.left = l.panel.x + 'px'; panel.style.top = l.panel.y + 'px';
    panel.style.width = l.panel.w + 'px'; panel.style.height = l.panel.h + 'px';
    var t = (l.zones || []).filter(function (z) { return z.id === 'target_main'; })[0];
    var m = (l.zones || []).filter(function (z) { return z.id === 'inventory'; })[0];
    if (t) { $('lblTarget').style.left = (t.x - l.panel.x) + 'px'; $('lblTarget').style.top = (t.y - l.panel.y - 9) + 'px'; $('stats').style.left = (t.x - l.panel.x + 90) + 'px'; $('stats').style.top = (t.y - l.panel.y - 9) + 'px'; }
    if (m) { $('lblMine').style.left = (m.x - l.panel.x) + 'px'; $('lblMine').style.top = (m.y - l.panel.y - 9) + 'px'; }
  });
})();
