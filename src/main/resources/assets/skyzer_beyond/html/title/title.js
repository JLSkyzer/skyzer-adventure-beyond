/* Accueil : la page ne connaît ni adresse ni lien, elle renvoie des actions et des indices. */
(function () {
  'use strict';
  var menu = document.getElementById('menu');
  var mods = document.getElementById('mods');
  var server = document.getElementById('server');
  var started = false;

  function showMods(on) { mods.hidden = !on; menu.hidden = on; }

  document.querySelectorAll('[data-action]').forEach(function (b) {
    b.addEventListener('click', function () { Kit.send(b.getAttribute('data-action'), {}); });
  });
  document.getElementById('modsOpen').addEventListener('click', function () { showMods(true); });
  document.getElementById('modsBack').addEventListener('click', function () { showMods(false); });

  function indexed(box, labels, action) {
    while (box.firstChild) { box.removeChild(box.firstChild); }
    (labels || []).forEach(function (label, i) {
      var b = Kit.el('button', { 'class': 'kit-btn', text: String(label) });
      b.addEventListener('click', function () { Kit.send(action, { index: i }); });
      box.appendChild(b);
    });
  }

  Kit.onInit(function (a) {
    var v = a.init || {};
    server.hidden = !v.serverVisible;
    server.textContent = Kit.t('screens.title.server', v.serverName || '');
    indexed(document.getElementById('modButtons'), v.modButtons, 'title.modButton');
    indexed(document.getElementById('links'), v.links, 'title.link');
    Array.from(document.getElementById('links').children).forEach(function (link, i) {
      var copy = Kit.el('button', { 'class': 'kit-btn', text: Kit.t('screens.title.copy') });
      copy.addEventListener('click', function () {
        Kit.send('title.copy', { index: i });
        copy.textContent = Kit.t('screens.title.copied');
        setTimeout(function () { copy.textContent = Kit.t('screens.title.copy'); }, 1500);
      });
      link.after(copy);
    });
    if (!started && v.manifest && v.manifest.layers) {
      started = true;
      window.skyzerScene.start(document.getElementById('scene'), v.manifest, 'mod://skyzer_beyond/title/layers/',
        v.animations, Date.now() - v.sceneStartEpochMillis);
    }
  });
})();
