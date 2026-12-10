/* Codex : collections, fragments lus, pages de lore, récompenses. Le texte d'un fragment non lu n'arrive jamais ici. */
(function () {
  'use strict';
  var view = 'f:0';        // page affichée : f:<index>, l:<index> (lore) ou r (récompenses)
  var shown = null;        // collection affichée
  var seenFocus = null;

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function chip(label, on, extra, action) {
    var b = Kit.el('button', { 'class': 'chip' + (on ? ' on' : '') + (extra ? ' ' + extra : ''), text: label });
    b.addEventListener('click', action);
    return b;
  }

  function select(next) {
    view = next;
    document.getElementById('reader').scrollTop = 0;
    render(Kit.state);
  }

  function collections(state) {
    var box = document.getElementById('collections');
    clear(box);
    Object.keys(state.collections || {}).forEach(function (id) {
      var c = state.collections[id];
      box.appendChild(chip(c.title + ' ' + c.read + '/' + c.total, id === state.open,
        'theme-' + String(c.theme).replace(/[^a-z]/g, ''), function () { Kit.send('collection.open', { id: id }); }));
    });
  }

  function paragraph(reader, title, text) {
    reader.appendChild(Kit.el('h2', { text: title }));
    reader.appendChild(Kit.el('p', { text: text }));
  }

  function rewards(reader, state) {
    reader.appendChild(Kit.el('h2', { text: Kit.t('codex.ui.rewards') }));
    var row = Kit.el('div', { 'class': 'rewards' });
    (state.rewards || []).forEach(function (r) {
      if (typeof r === 'string') {
        row.appendChild(Kit.el('div', { 'class': 'reward', text: r }));
      } else {
        var name = (r.count > 1 ? r.count + ' × ' : '') + (r.name || r.id);
        row.appendChild(Kit.el('div', { 'class': 'reward' }, Kit.icon(r), Kit.el('span', { text: name })));
      }
    });
    reader.appendChild(row);
  }

  function render(state) {
    if (!state || !state.collections) { return; }
    renderBookTabs(document.getElementById('tabs'), state);
    var open = state.collections[state.open];
    if (state.focus && state.focus !== seenFocus) {
      seenFocus = state.focus;
      var at = state.focus.indexOf('#');
      shown = state.focus.substring(0, at);
      view = 'f:' + state.focus.substring(at + 1);
    }
    if (state.open !== shown) { shown = state.open; view = 'f:0'; }
    collections(state);
    var progress = document.getElementById('progress');
    var pages = document.getElementById('pages');
    var reader = document.getElementById('reader');
    clear(progress); clear(pages); clear(reader);
    if (!open) {
      reader.appendChild(Kit.el('p', { 'class': 'hint', text: Kit.t('codex.ui.empty') }));
      return;
    }
    progress.appendChild(Kit.el('span', { text: Kit.t('codex.ui.read', open.read, open.total) }));
    if (open.complete) { progress.appendChild(Kit.el('span', { 'class': 'done', text: Kit.t('codex.ui.complete') })); }

    var fragments = state.fragments || {};
    Object.keys(fragments).forEach(function (i) {
      pages.appendChild(chip(String(Number(i) + 1), view === 'f:' + i, fragments[i].read ? 'read' : 'unread',
        function () { select('f:' + i); }));
    });
    var lore = state.lorePages || {};
    Object.keys(lore).forEach(function (i) {
      pages.appendChild(chip(Kit.t('codex.ui.lore') + (Object.keys(lore).length > 1 ? ' ' + (Number(i) + 1) : ''),
        view === 'l:' + i, 'read', function () { select('l:' + i); }));
    });
    pages.appendChild(chip(Kit.t('codex.ui.rewards'), view === 'r', '', function () { select('r'); }));

    var index = view.substring(2);
    if (view === 'r') {
      rewards(reader, state);
    } else if (view.charAt(0) === 'l' && lore[index]) {
      paragraph(reader, lore[index].title, lore[index].text);
    } else if (fragments[index] && fragments[index].read) {
      paragraph(reader, fragments[index].title, fragments[index].text);
    } else {
      reader.appendChild(Kit.el('h2', { 'class': 'unread', text: '???  ' + Kit.t('codex.ui.unknown') }));
      reader.appendChild(Kit.el('p', { 'class': 'hint', text: Kit.t('codex.ui.unread') }));
    }
  }

  Kit.onState(render);
  Kit.onInit(function (a) {
    if (a.init) { renderBookTabs(document.getElementById('tabs'), a.init); }
    Kit.send('init', {});
  });
})();
