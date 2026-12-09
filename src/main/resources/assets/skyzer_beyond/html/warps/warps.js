(function () {
  'use strict';
  var grid = document.getElementById('grid');

  function card(w) {
    var desc = (w.description && (w.description[Kit.lang] || w.description.en_us || w.description.fr_fr)) || '';
    var parts = [];
    if (w.image) { parts.push(Kit.el('img', { 'class': 'pic', src: 'mod://skyzer_beyond/warps/img/' + w.image, alt: '' })); }
    else if (w.icon) { parts.push(Kit.icon(w.icon)); }
    parts.push(Kit.el('div', { 'class': 'nm', text: w.name }));
    parts.push(Kit.el('div', { 'class': 'ds', text: desc }));
    parts.push(Kit.el('div', { 'class': 'pr', text: w.costCents > 0 ? Kit.money(w.costCents, Kit.lang) : Kit.t('essentials.warps.free') }));
    var go = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('essentials.warps.go') });
    go.addEventListener('click', function () { Kit.send('travel', { name: w.name }); });
    parts.push(go);
    return Kit.el.apply(null, ['div', { 'class': 'card' }].concat(parts));
  }

  Kit.onState(function (init) {
    while (grid.firstChild) { grid.removeChild(grid.firstChild); }
    var list = init.warps || [];
    if (!list.length) { grid.appendChild(Kit.el('div', { id: 'empty', text: Kit.t('essentials.warps.empty') })); return; }
    list.forEach(function (w) { grid.appendChild(card(w)); });
  });
})();
