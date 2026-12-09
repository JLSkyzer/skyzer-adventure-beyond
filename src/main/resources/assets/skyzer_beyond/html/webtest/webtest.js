(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };

  function render(s) {
    $('counter').textContent = String(s.counter == null ? 0 : s.counter);
    $('lastEcho').textContent = s.lastEcho || '';
    // Texte hostile du joueur : affiché tel quel, par textContent seulement.
    $('hostile').textContent = s.hostileName || '';
    var items = $('items');
    while (items.firstChild) { items.removeChild(items.firstChild); }
    (s.items || []).forEach(function (it) {
      items.appendChild(Kit.el('div', { 'class': 'kit-card item', title: (it.tooltip || []).join('\n') },
        Kit.icon(it), Kit.el('span', { text: it.name || it.id })));
    });
  }

  Kit.onState(render);
  Kit.onPatch(function (patch, state) { render(state); });

  $('echoBtn').addEventListener('click', function () { Kit.send('echo', { text: $('echo').value }); });
  $('numBtn').addEventListener('click', function () { Kit.send('echo', { text: 'num:' + $('num').value }); });
  $('ping').addEventListener('click', function () { Kit.send('ping', {}); });
  $('echo').addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { Kit.send('echo', { text: $('echo').value }); } });
  $('num').addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { Kit.send('echo', { text: 'num:' + $('num').value }); } });

  // Autotest de sécurité (critère 40) : aucune requête externe ne doit aboutir.
  var violations = 0;
  document.addEventListener('securitypolicyviolation', function () { violations++; });
  Kit.onInit(function () {
    var result = { fetch: 'allowed', img: 'allowed', csp: 0, timing: Math.round(performance.now()) };
    var pending = 2;
    function done() {
      if (--pending > 0) { return; }
      result.csp = violations;
      $('selftest').textContent = 'fetch ' + result.fetch + ' / img ' + result.img + ' / csp ' + result.csp;
      Kit.send('selftest', result);
    }
    try {
      fetch('https://example.com').then(function () { result.fetch = 'allowed'; done(); }, function () { result.fetch = 'blocked'; done(); });
    } catch (e) { result.fetch = 'blocked'; done(); }
    var img = new Image();
    img.onload = function () { result.img = 'allowed'; done(); };
    img.onerror = function () { result.img = 'blocked'; done(); };
    img.src = 'https://example.com/x.png';
  });
})();
