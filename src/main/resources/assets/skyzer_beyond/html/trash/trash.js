(function () {
  'use strict';
  var panel = document.getElementById('panel'), warn = document.getElementById('warn');
  Kit.onLayout(function (l) {
    if (!l.panel) { return; }
    panel.style.left = l.panel.x + 'px'; panel.style.top = l.panel.y + 'px';
    panel.style.width = l.panel.w + 'px'; panel.style.height = l.panel.h + 'px';
    var z = (l.zones || []).filter(function (q) { return q.id === 'trash'; })[0];
    if (z) { warn.style.top = (z.y - l.panel.y + z.h + 6) + 'px'; }
  });
})();
