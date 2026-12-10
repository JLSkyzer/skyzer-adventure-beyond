(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var P = 'space.equipment.';

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function row(parent, text, cls) { parent.appendChild(Kit.el('div', { 'class': cls, text: text })); }
  function ratio(a, b) { return b > 0 ? Math.max(0, Math.min(100, 100 * a / b)) + '%' : '0%'; }

  function render(s) {
    var air = $('air');
    air.textContent = Kit.t(s.breathing ? P + 'breathing' : P + 'no_breathing');
    air.className = s.breathing ? 'ok' : 'err';
    var missing = $('missing'); clear(missing);
    if ((s.missing || []).length) {
      row(missing, Kit.t(P + 'need'), 'h');
      s.missing.forEach(function (m) { row(missing, Kit.t(P + 'missing.' + m), 'row'); });
    }
    $('numA').textContent = s.capA > 0 ? s.tankA + ' / ' + s.capA : '-';
    $('numB').textContent = s.capB > 0 ? s.tankB + ' / ' + s.capB : '-';
    $('barA').style.width = ratio(s.tankA, s.capA);
    $('barB').style.width = ratio(s.tankB, s.capB);
    var info = $('info'); clear(info);
    row(info, Kit.t(P + 'duration', Math.floor((s.seconds || 0) / 60)), 'line');
    row(info, Kit.t(P + 'cold.' + (s.cold || 0)), 'line');
    row(info, Kit.t(P + (s.heat ? 'heat.yes' : 'heat.no')), 'line');
    if (s.propulsor >= 0) { row(info, Kit.t(P + 'propulsor', s.propulsor), 'line'); }
    $('look').textContent = Kit.t(P + 'appearance.' + (s.appearance || 'SUIT'));
  }
  Kit.onState(render);
  $('look').addEventListener('click', function () { Kit.send('toggle_appearance', {}); });
})();
