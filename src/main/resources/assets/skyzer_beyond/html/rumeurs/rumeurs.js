(function () {
  'use strict';
  var list = document.getElementById('list');

  Kit.onState(function (st) {
    while (list.firstChild) { list.removeChild(list.firstChild); }
    var rumors = st.rumors || [];
    if (!rumors.length) { list.appendChild(Kit.el('div', { id: 'empty', text: Kit.t('spawn.rumeurs.empty') })); return; }
    rumors.forEach(function (r) {
      var box = Kit.el('div', { 'class': 'rumor' }, Kit.el('div', { 'class': 'tx', text: r.text }));
      if (r.precise) {
        box.appendChild(Kit.el('div', { 'class': 'pr', text: r.precise }));
      } else if (r.hasPrecise) {
        var b = Kit.el('button', { 'class': 'kit-btn', text: Kit.t('spawn.rumeurs.buy') + ' (' + r.costText + ')' });
        b.addEventListener('click', function () { Kit.send('buy', { index: r.index }); });
        box.appendChild(b);
      }
      list.appendChild(box);
    });
  });
})();
