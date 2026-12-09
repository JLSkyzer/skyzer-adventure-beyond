(function () {
  'use strict';
  var panel = document.getElementById('panel'), label = document.getElementById('bufferLabel');
  Kit.onLayout(function (l) {
    if (!l.panel) { return; }
    panel.style.left = l.panel.x + 'px'; panel.style.top = l.panel.y + 'px';
    panel.style.width = l.panel.w + 'px'; panel.style.height = l.panel.h + 'px';
    var buf = (l.zones || []).filter(function (z) { return z.id === 'buffer'; })[0];
    if (buf) { label.style.left = (buf.x - l.panel.x + buf.w + 10) + 'px'; label.style.top = (buf.y - l.panel.y + 6) + 'px'; }
  });
})();
