(function () {
  'use strict';
  var list = document.getElementById('list');

  function row(k) {
    var name = (k.name && (k.name[Kit.lang] || k.name.en_us || k.name.fr_fr)) || k.id;
    var its = Kit.el('div', { 'class': 'its' });
    (k.items || []).forEach(function (i) { its.appendChild(Kit.icon(i)); });
    var status = k.once ? Kit.t('essentials.kits.once') : (k.remainingText || '');
    var btn = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('essentials.kits.claim') });
    if (k.once || k.remainingMs > 0) { btn.disabled = true; }
    btn.addEventListener('click', function () { Kit.send('claim', { id: k.id }); });
    return Kit.el('div', { 'class': 'kitrow' }, k.icon ? Kit.icon(k.icon) : null, Kit.el('div', { 'class': 'nm', text: name }), its,
      Kit.el('div', { 'class': 'st', text: status }), btn);
  }

  function render(s) {
    while (list.firstChild) { list.removeChild(list.firstChild); }
    var kits = (s && s.kits) || [];
    if (!kits.length) { list.appendChild(Kit.el('div', { id: 'empty', text: Kit.t('essentials.kits.empty') })); return; }
    kits.forEach(function (k) { list.appendChild(row(k)); });
  }
  Kit.onInit(render);
  Kit.onState(render);
})();
