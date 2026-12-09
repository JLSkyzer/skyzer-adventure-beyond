(function () {
  'use strict';
  var secs = document.getElementById('sections'), links = document.getElementById('links'), actions = document.getElementById('actions'), title = document.getElementById('title');
  var page = null, staff = false;

  function clear(n) { while (n.firstChild) { n.removeChild(n.firstChild); } }

  function render() {
    clear(secs); clear(links); clear(actions);
    title.textContent = page.title || '';
    (page.sections || []).forEach(function (s, i) {
      var box = Kit.el('div', { 'class': 'sec' });
      box.appendChild(Kit.el('h2', { text: s.title }));
      if (staff) {
        var ta = Kit.el('textarea', {});
        ta.value = s.body;
        ta.addEventListener('input', function () { page.sections[i].body = ta.value; });
        box.appendChild(ta);
      } else {
        box.appendChild(Kit.el('p', { text: s.body }));
      }
      secs.appendChild(box);
    });
    (page.links || []).forEach(function (l) {
      links.appendChild(Kit.el('span', { 'class': 'kit-btn', text: l.label + ' : ' + l.url }));
    });
    if (Kit.init && Kit.init.bookAvailable) {
      var go = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('spawn.welcome.act1') });
      go.addEventListener('click', function () { Kit.send('kit:open', { screen: 'book' }); });
      actions.appendChild(go);
    }
    if (staff) {
      var save = Kit.el('button', { 'class': 'kit-btn', text: Kit.t('spawn.welcome.save') });
      save.addEventListener('click', function () { Kit.send('save', { lang: Kit.state.lang, page: page }); });
      actions.appendChild(save);
    }
  }

  Kit.onState(function (init) { page = JSON.parse(JSON.stringify(init.page || {})); staff = !!init.staff; render(); });
})();
