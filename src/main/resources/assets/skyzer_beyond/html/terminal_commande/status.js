/* Statut des Messagers d'un terminal (partagé par le terminal de commande et celui d'expédition).
 * Les textes viennent de Kit.t (clés skyzer_beyond.messenger.*) ; le serveur n'envoie jamais de position exacte. */
(function () {
  'use strict';
  var PHASE_PREFIX = 'messenger.phase.';
  var KIND_PREFIX = 'messenger.status.';

  function flight(f) {
    var phase = Kit.t(PHASE_PREFIX + f.phase);
    var head = Kit.el('div', { 'class': 'fh' }, Kit.el('span', { 'class': 'tag st', text: Kit.t(KIND_PREFIX + f.kind) }),
      Kit.el('span', { 'class': 'fp', text: phase }));
    if (f.order) { head.appendChild(Kit.el('span', { 'class': 'k', text: f.order })); }
    var el = Kit.el('div', { 'class': 'flight' }, head);
    if (f.phase === 'outbound' || f.phase === 'return') {
      el.appendChild(Kit.el('div', { 'class': 'fw', text: Kit.t('messenger.status.where', f.where, f.seconds) }));
      var fill = Kit.el('i');
      fill.style.width = Math.max(0, Math.min(100, f.progress / 10)) + '%';
      el.appendChild(Kit.el('div', { 'class': 'bar' }, fill));
    }
    if (f.cargo && f.cargo.length) {
      var cargo = Kit.el('div', { 'class': 'cargo' });
      f.cargo.forEach(function (it) { cargo.appendChild(Kit.icon(it)); });
      el.appendChild(cargo);
    }
    return el;
  }

  // case « ordinateur » : visible du seul propriétaire, le serveur revérifie
  function computer(s) {
    if (!s || !s.isOwner) { return null; }
    var box = Kit.el('input', { type: 'checkbox' });
    box.checked = !!s.computer;
    box.addEventListener('change', function () { Kit.send('computer', { allow: box.checked }); });
    return Kit.el('label', { 'class': 'computer' }, box, Kit.el('span', { text: Kit.t('messenger.terminal.computer') }));
  }

  window.TermStatus = {
    computer: computer,
    render: function (status) {
      var root = Kit.el('div', { 'class': 'status' });
      if (!status) { return root; }
      root.appendChild(Kit.el('div', { 'class': 'sumline' }, Kit.el('span', { text: Kit.t('messenger.status.free', status.free) }),
        Kit.el('span', { text: Kit.t('messenger.status.queue', status.queue) })));
      if (!status.flights || !status.flights.length) { root.appendChild(Kit.el('div', { 'class': 'empty', text: Kit.t('messenger.status.none') })); }
      else { status.flights.forEach(function (f) { root.appendChild(flight(f)); }); }
      return root;
    }
  };
})();
