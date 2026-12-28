/* Menu Échap. La page renvoie l'indice d'un bouton du jeu ou l'écran d'un onglet : le jeu et le serveur décident. */
(function () {
  'use strict';
  var ART = { chronicles: 1, domain: 1, contracts: 'item', codex: 1, orders: 'item', etals: 'item', mail: 'item', daily: 'item' };
  var TAB = 'book.tab.';
  var SMALL = { feedback: 1, bugs: 1 };
  var by = function (id) { return document.getElementById(id); };

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function entries(list) {
    [by('entries'), by('small'), by('leave')].forEach(clear);
    (list || []).forEach(function (v) {
      var b = Kit.el('button', { 'class': v.id === 'back' ? 'back' : '', text: String(v.label) });
      b.disabled = !v.active;
      b.addEventListener('click', function () { Kit.send('pause.press', { index: v.index }); });
      by(v.id === 'leave' ? 'leave' : SMALL[v.id] ? 'small' : 'entries').appendChild(b);
    });
  }

  function tiles(state) {
    var box = by('book'), live = state.live || {};
    clear(box);
    (state.tabs || []).forEach(function (tab, i) {
      var info = (live.tabs || {})[tab.id] || {}, art = ART[tab.id];
      var t = Kit.el('button', { 'class': 'tile' + (i === 0 ? ' hero' : '') + (art === 'item' ? ' item' : '') + (info.due ? ' due' : '') });
      var a = Kit.el('div', { 'class': 'art' });
      if (art) { a.style.backgroundImage = 'url("mod://skyzer_beyond/pause/img/' + tab.id + '.webp")'; }
      t.appendChild(a);
      if (tab.id === 'crew') {
        t.appendChild(Kit.crest(live.crest || { shape: 'shield', pattern: 'comet', primary: '#263042', secondary: '#8b949e' }, 100));
      }
      t.appendChild(Kit.el('div', { 'class': 'txt' }, Kit.el('div', { 'class': 'nm', text: Kit.t(TAB + tab.id) }),
        Kit.el('div', { 'class': 'st', text: info.text || '' })));
      t.addEventListener('click', function () { var b = t.getBoundingClientRect(); Kit.send('pause.tab', { screen: tab.screen, at: { x: b.x / innerWidth, y: b.y / innerHeight, w: b.width / innerWidth, h: b.height / innerHeight } }); });
      box.appendChild(t);
    });
  }

  var told = false;
  Kit.later = true; // la page se montre une fois remplie

  function show() {
    var s = Kit.state || {};
    by('name').textContent = s.name || '';
    if (s.face && by('face').getAttribute('src') !== s.face && /^mod:/.test(s.face)) { by('face').setAttribute('src', s.face); }
    by('purse').textContent = (s.live || {}).balance || '';
    document.documentElement.style.setProperty('--strip', (s.strip || 0) * 100 + 'vh');
    entries(s.entries);
    tiles(s);
    if (s.entries) {
      document.body.className = 'ready';
      if (!told) { told = true; requestAnimationFrame(function () { requestAnimationFrame(function () { Kit.send('kit:shown', {}); }); }); }
    }
  }

  by('wiki').addEventListener('click', function () { Kit.send('pause.wiki'); });
  Kit.onState(show);
  Kit.onPatch(show);
})();
