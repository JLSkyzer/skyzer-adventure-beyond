(function () {
  'use strict';
  var grid = document.getElementById('grid');

  function card(e) {
    var name = (e.name && (e.name[Kit.lang] || e.name.en_us || e.name.fr_fr)) || e.id;
    var parts = [Kit.icon(e.icon), Kit.el('div', { 'class': 'nm', text: name })];
    (e.effects || []).forEach(function (x) {
      parts.push(Kit.el('div', { 'class': 'ef', text: x.name + ' ' + x.level + ' - ' + x.seconds + ' s' }));
    });
    parts.push(Kit.el('div', { 'class': 'pr', text: e.priceText }));
    var buy = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('spawn.taverne.buy') });
    buy.addEventListener('click', function () { Kit.send('buy', { id: e.id, count: 1 }); });
    parts.push(buy);
    return Kit.el.apply(null, ['div', { 'class': 'card' }].concat(parts));
  }

  Kit.onState(function (st) {
    while (grid.firstChild) { grid.removeChild(grid.firstChild); }
    var list = st.entries || [];
    if (!list.length) { grid.appendChild(Kit.el('div', { id: 'empty', text: Kit.t('spawn.taverne.empty') })); return; }
    list.forEach(function (e) { grid.appendChild(card(e)); });
  });
})();
