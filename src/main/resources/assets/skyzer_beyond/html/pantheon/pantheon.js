(function () {
  'use strict';
  var PAGE = 10, PODIUM = 3;
  var tabs = document.getElementById('tabs'), list = document.getElementById('list'), pager = document.getElementById('pager');
  var boards = [], current = 0, page = 0;

  function clear(n) { while (n.firstChild) { n.removeChild(n.firstChild); } }

  function render() {
    clear(tabs); clear(list); clear(pager);
    boards.forEach(function (b, i) {
      var btn = Kit.el('button', { 'class': 'kit-btn' + (i === current ? ' on' : ''), text: b.label });
      btn.addEventListener('click', function () { current = i; page = 0; render(); });
      tabs.appendChild(btn);
    });
    var b = boards[current];
    var entries = b ? b.entries : [];
    if (!entries.length) { list.appendChild(Kit.el('div', { id: 'empty', text: Kit.t('spawn.pantheon.empty') })); return; }
    list.style.counterReset = 'rang ' + page * PAGE;      // le rang affiché suit la page
    entries.slice(page * PAGE, page * PAGE + PAGE).forEach(function (e, i) {
      var row = Kit.el('li', {});
      if (page * PAGE + i < PODIUM) {
        var head = Kit.renderAvatar(e.avatar, 20);
        if (head) { row.className = 'podium'; row.appendChild(head); }
      }
      row.appendChild(Kit.el('span', { 'class': 'nm', text: e.name }));
      row.appendChild(Kit.el('span', { 'class': 'vl', text: e.valueText }));
      list.appendChild(row);
    });
    if (page > 0) { var prev = Kit.el('button', { 'class': 'kit-btn', text: '<' }); prev.addEventListener('click', function () { page--; render(); }); pager.appendChild(prev); }
    if ((page + 1) * PAGE < entries.length) { var next = Kit.el('button', { 'class': 'kit-btn', text: '>' }); next.addEventListener('click', function () { page++; render(); }); pager.appendChild(next); }
  }

  Kit.onState(function (init) { boards = init.boards || []; current = 0; page = 0; render(); });
})();
