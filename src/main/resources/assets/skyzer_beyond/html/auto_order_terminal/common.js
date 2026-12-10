/* Parties communes aux deux pages automatiques : en-tête (état, énergie, solde), choix à boutons, faces. */
(function () {
  'use strict';
  var STATUS_PREFIX = 'messenger.auto.status.';
  var FACE_PREFIX = 'messenger.auto.face.';
  var ERRORS = { no_energy: 1, insufficient_funds: 1, no_comptoir: 1, output_blocked: 1, order_refused: 1, queue_full: 1, computer_disabled: 1, too_large: 1, unreadable_output: 1, suspended: 1 };
  var FACES = ['down', 'up', 'north', 'south', 'west', 'east'];
  var A = {};

  function head(live, balance) {
    var root = document.getElementById('head');
    while (root.firstChild) { root.removeChild(root.firstChild); }
    var state = Kit.el('span', { 'class': 'state' + (ERRORS[live.status] ? ' err' : ''), text: Kit.t(STATUS_PREFIX + live.status) });
    var row = Kit.el('div', { 'class': 'row' }, state);
    if (balance !== undefined) { row.appendChild(Kit.el('span', { 'class': 'price', text: Kit.money(balance, Kit.lang) })); }
    root.appendChild(row);
    var fill = Kit.el('i');
    fill.style.width = (live.capacity > 0 ? Math.min(100, live.energy * 100 / live.capacity) : 0) + '%';
    root.appendChild(Kit.el('div', { 'class': 'energy' }, fill));
    var info = Kit.el('div', { 'class': 'row' }, Kit.el('span', { 'class': 'k', text: Kit.t('messenger.auto.energy', live.energy, live.capacity) }));
    if (live.pending > 0) { info.appendChild(Kit.el('span', { 'class': 'k', text: Kit.t('messenger.auto.pending', live.pending) })); }
    if (live.lastSale > 0) { info.appendChild(Kit.el('span', { 'class': 'k', text: Kit.t('messenger.auto.last_sale', Kit.money(live.lastSale, Kit.lang)) })); }
    root.appendChild(info);
    if (live.fee < 0) { root.appendChild(Kit.el('div', { 'class': 'kit-error', text: Kit.t('messenger.auto.no_comptoir') })); }
  }
  A.head = head;

  A.message = function (s) {
    var m = document.getElementById('msg');
    if (s.message) { m.textContent = s.message.text; m.className = s.message.ok ? 'ok' : 'err'; } else { m.textContent = ''; m.className = ''; }
  };

  A.option = function (labelKey, node) {
    return Kit.el('div', { 'class': 'opt' }, Kit.el('span', { 'class': 'k', text: Kit.t(labelKey) }), node);
  };

  // un bouton par valeur ; prefix + valeur = clé du libellé
  A.choices = function (values, prefix, current, onPick) {
    var box = Kit.el('div', { 'class': 'choices' });
    values.forEach(function (v) {
      var b = Kit.el('button', { 'class': 'kit-btn small' + (v === current ? ' on' : ''), text: Kit.t(prefix + v) });
      b.addEventListener('click', function () { onPick(v); });
      box.appendChild(b);
    });
    return box;
  };

  A.faces = function (current, onPick) { return A.choices(FACES, FACE_PREFIX, current, onPick); };

  A.number = function (value, onChange) {
    var input = Kit.el('input', { 'class': 'kit-input num', maxlength: '7', inputmode: 'numeric' });
    input.value = String(value);
    input.addEventListener('input', function () {
      var raw = input.value.replace(/[^0-9]/g, '');
      if (raw !== input.value) { input.value = raw; }
      onChange(parseInt(raw, 10) || 0);
    });
    return input;
  };

  A.check = function (value, enabled, onChange) {
    var box = Kit.el('input', { type: 'checkbox' });
    box.checked = !!value;
    box.disabled = !enabled;
    box.addEventListener('change', function () { onChange(box.checked); });
    return Kit.el('label', {}, box, Kit.el('span', { text: Kit.t('messenger.auto.computer') }));
  };

  A.foot = function (nodes) {
    var f = document.getElementById('foot');
    while (f.firstChild) { f.removeChild(f.firstChild); }
    nodes.forEach(function (n) { f.appendChild(n); });
  };

  A.selectTab = function (t) {
    var tabs = document.querySelectorAll('#tabs .tab');
    for (var i = 0; i < tabs.length; i++) { tabs[i].className = 'tab' + (tabs[i].getAttribute('data-tab') === t ? ' on' : ''); }
  };

  A.onTabs = function (fn) {
    var tabs = document.querySelectorAll('#tabs .tab');
    for (var i = 0; i < tabs.length; i++) {
      (function (t) { t.addEventListener('click', function () { fn(t.getAttribute('data-tab')); }); })(tabs[i]);
    }
  };

  window.AutoPage = A;
})();
