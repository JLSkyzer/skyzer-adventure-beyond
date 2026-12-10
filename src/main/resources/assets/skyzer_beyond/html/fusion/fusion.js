(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function statusKey(code) { return 'fusion.screen.status.' + code; }
  function ratio(a, b) { return b > 0 ? Math.max(0, Math.min(100, 100 * a / b)) + '%' : '0%'; }
  function amount(v) {
    if (v >= 1000000) { return (Math.floor(v / 100000) / 10) + ' M'; }
    if (v >= 1000) { return (Math.floor(v / 100) / 10) + ' k'; }
    return String(v);
  }

  function render(s) {
    $('fill').style.width = ratio(s.progress, s.time);
    var result = $('result'); clear(result);
    if (s.result) {
      var icon = Kit.icon(s.result);
      if (s.resultName) { icon.title = s.resultName; }
      result.appendChild(icon);
    }
    var status = $('status');
    status.textContent = Kit.t(statusKey(s.status));
    status.className = s.status === 'running' ? 'ok' : (s.status === 'idle' ? '' : 'err');
    $('manaNum').textContent = amount(s.mana) + ' / ' + amount(s.manaCapacity);
    $('energyNum').textContent = amount(s.energy) + ' / ' + amount(s.energyCapacity);
    $('manaBar').style.width = ratio(s.mana, s.manaCapacity);
    $('energyBar').style.width = ratio(s.energy, s.energyCapacity);
    $('rpmNum').textContent = Kit.t('fusion.screen.rpm', s.rpm, s.minRpm);
    var problems = $('problems'); clear(problems);
    if (!s.formed) {
      if ((s.missing || []).length) {
        problems.appendChild(Kit.el('div', { 'class': 'h', text: Kit.t('fusion.screen.missing') }));
        s.missing.forEach(function (m) { problems.appendChild(Kit.el('div', { 'class': 'row', text: m })); });
      }
      if (s.wrong) { problems.appendChild(Kit.el('div', { 'class': 'row', text: Kit.t('fusion.screen.wrong', s.wrong) })); }
    }
    $('pause').textContent = Kit.t(s.paused ? 'fusion.screen.resume' : 'fusion.screen.pause');
  }
  Kit.onState(render);
  $('pause').addEventListener('click', function () { Kit.send('toggle_pause', {}); });
})();
