(function () {
  'use strict';
  // La page ne décide de rien : « Envoyer » demande l'expédition du tampon, le serveur répond par l'état complet.
  function $(id) { return document.getElementById(id); }
  function ask(action) { Kit.send(action, {}); }

  function selectTab(t) {
    var tabs = document.querySelectorAll('#tabs .tab');
    for (var i = 0; i < tabs.length; i++) { tabs[i].className = 'tab' + (tabs[i].getAttribute('data-tab') === t ? ' on' : ''); }
  }

  function render(s) {
    $('balance').textContent = Kit.money(s.balance || 0, Kit.lang);
    var m = $('msg');
    if (s.message) { m.textContent = s.message.text; m.className = s.message.ok ? 'ok' : 'err'; } else { m.textContent = ''; m.className = ''; }
    var main = $('main');
    Catalog.clear(main);
    if (s.view === 'status') {
      main.appendChild(window.TermStatus.render(s.status));
      var allow = window.TermStatus.computer(s);
      if (allow) { main.appendChild(allow); }
      return;
    }
    var root = Kit.el('div', { 'class': 'sell' });
    var lines = s.lines || [];
    if (!lines.length) { root.appendChild(Catalog.empty('messenger.terminal.ship_empty')); }
    else {
      var list = Kit.el('div', { 'class': 'lines' });
      lines.forEach(function (l) {
        list.appendChild(Kit.el('div', { 'class': 'line' }, l.item ? Kit.icon(l.item) : null, Kit.el('div', { 'class': 'nm', text: Catalog.nameOf(l) }),
          Kit.el('span', { 'class': 'k', text: '\u00d7 ' + l.count }), Catalog.price(l.unit)));
      });
      root.appendChild(list);
    }
    var fee = s.fee >= 0 ? s.fee : undefined;
    var foot = Kit.el('div', { 'class': 'foot' });
    if (fee === undefined) { foot.appendChild(Kit.el('span', { 'class': 'kit-error', text: Kit.t('messenger.terminal.no_comptoir') })); }
    else {
      foot.appendChild(Kit.el('span', { 'class': 'k', text: Kit.t('messenger.terminal.estimate') }));
      foot.appendChild(Catalog.price(s.estimate || 0, 'big'));
      foot.appendChild(Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.fee_label') }));
      foot.appendChild(Catalog.price(fee));
    }
    var go = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('messenger.terminal.ship') });
    go.disabled = !lines.length || fee === undefined;
    go.addEventListener('click', function () { ask('ship'); });
    foot.appendChild(go);
    root.appendChild(foot);
    main.appendChild(root);
    main.appendChild(window.TermStatus.render(s.status));
  }

  Kit.onState(render);
  Kit.onPatch(function (p, st) { if (p.status) { render(st); } });

  document.addEventListener('DOMContentLoaded', function () {
    var tabs = document.querySelectorAll('#tabs .tab');
    for (var i = 0; i < tabs.length; i++) {
      (function (t) {
        t.addEventListener('click', function () {
          var name = t.getAttribute('data-tab');
          selectTab(name);
          ask(name === 'ship' ? 'state' : 'status');
        });
      })(tabs[i]);
    }
  });
})();
