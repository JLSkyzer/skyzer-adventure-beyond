(function () {
  'use strict';
  var list = document.getElementById('list');

  function row(s) {
    var name = Kit.el('span', { 'class': 'name', text: s.label });
    var ctl, val = null;
    if (s.kind === 'bool') {
      ctl = Kit.el('input', { type: 'checkbox' });
      ctl.checked = !!s.value;
      ctl.addEventListener('change', function () { Kit.send('settings.set', { id: s.id, value: ctl.checked }); });
    } else {
      ctl = Kit.el('input', { type: 'range', min: String(s.min), max: String(s.max), step: String(s.step) });
      ctl.value = String(s.value);
      val = Kit.el('span', { 'class': 'val', text: Number(s.value).toFixed(2) });
      ctl.addEventListener('input', function () { val.textContent = Number(ctl.value).toFixed(2); });
      ctl.addEventListener('change', function () { Kit.send('settings.set', { id: s.id, value: Number(ctl.value) }); });
    }
    var reset = Kit.el('button', { 'class': 'kit-btn', text: Kit.t('web.settings.reset') });
    reset.addEventListener('click', function () { Kit.send('settings.reset', { id: s.id }); });
    return Kit.el('div', { 'class': 'opt' }, name, ctl, val, reset);
  }

  Kit.onState(function (state) {
    while (list.firstChild) { list.removeChild(list.firstChild); }
    (state.settings || []).forEach(function (s) { list.appendChild(row(s)); });
  });
})();
