/* Page des Contrats : quotidiens, hebdomadaires, Ordres et profil (titres, cosmétiques). */
(function () {
  'use strict';
  var body = document.getElementById('body');
  var view = 'daily';

  function reputationLine(r) {
    if (!r) { return ''; }
    var next = r.next > 0 ? Kit.t('contracts.ui.next', r.next) : Kit.t('contracts.ui.max');
    return [r.tierName, Kit.t('contracts.ui.reputation', r.reputation), next].join(' · ');
  }

  function orders(state) {
    Object.keys(Contracts.colors).forEach(function (id) {
      var r = (state.orders || {})[id];
      if (!r) { return; }
      var box = Kit.el('div', { 'class': 'order' });
      box.style.setProperty('--order', Contracts.colors[id]);
      box.appendChild(Kit.el('h2', { text: Contracts.orderName(id) }));
      box.appendChild(Kit.el('div', { text: reputationLine(r) }));
      var fill = Kit.el('span');
      var span = r.next > 0 ? (r.reputation - r.floor) * 100 / Math.max(1, r.next - r.floor) : 100;
      fill.style.width = Math.max(0, Math.min(100, span)) + '%';
      box.appendChild(Kit.el('div', { 'class': 'bar' }, fill));
      body.appendChild(box);
    });
  }

  /* Une rangée de choix : « Aucun » puis ce que le joueur a débloqué. */
  function pick(title, entries, action) {
    body.appendChild(Kit.el('div', { 'class': 'section', text: title }));
    if (!entries.length) {
      body.appendChild(Kit.el('div', { 'class': 'hint', text: Kit.t('contracts.ui.none_unlocked') }));
      return;
    }
    var row = Kit.el('div', { 'class': 'pick' });
    var any = entries.some(function (e) { return e.active; });
    var none = Contracts.button(Kit.t('contracts.ui.nothing'), any ? '' : 'on', function () {
      Kit.send(action, { id: null });
    });
    row.appendChild(none);
    entries.forEach(function (e) {
      var b = Contracts.button(e.name, e.active ? 'on' : '', function () { Kit.send(action, { id: e.id }); });
      if (/^#[0-9a-fA-F]{6}$/.test(e.color || '')) { b.style.color = e.color; }
      row.appendChild(b);
    });
    body.appendChild(row);
  }

  function profile(state) {
    var p = state.profile || {};
    var who = Kit.el('div', { 'class': 'who' });
    var avatar = Kit.renderAvatar(p.avatar, 48);
    if (avatar) {
      who.appendChild(avatar);
      who.appendChild(Kit.el('span', { 'class': 'name', text: p.avatar.name }));
    }
    body.appendChild(who);
    pick(Kit.t('contracts.ui.titles'), p.titles || [], 'title.set');
    pick(Kit.t('contracts.ui.particles'), p.particles || [], 'particle.set');
    pick(Kit.t('contracts.ui.frames'), p.frames || [], 'frame.set');
  }

  function render(state) {
    if (!state || !state.contracts) { return; }
    renderBookTabs(document.getElementById('tabs'), state);
    var scroll = body.scrollTop;
    Contracts.clear(body);
    if (view === 'orders') { orders(state); }
    else if (view === 'profile') { profile(state); }
    else { Contracts.list(body, state, view); }
    body.scrollTop = scroll;
    var price = state.reroll ? state.reroll.price : 0;
    document.getElementById('price').textContent = price > 0
      ? Kit.t('contracts.ui.reroll_paid', Kit.money(price, Kit.lang)) : Kit.t('contracts.ui.reroll_free');
    Contracts.countdown(document.getElementById('resets'), state);
    Contracts.notice(document.getElementById('notice'), state);
  }

  document.querySelectorAll('#views button').forEach(function (b) {
    b.addEventListener('click', function () {
      view = b.getAttribute('data-view');
      document.querySelectorAll('#views button').forEach(function (o) { o.classList.toggle('on', o === b); });
      body.scrollTop = 0;
      render(Kit.state);
    });
  });
  Kit.onState(function (state) { Contracts.stamp(); render(state); });
  Kit.onPatch(function (patch, state) { render(state); });
  Kit.onInit(function (a) {
    // les onglets s'affichent avant la réponse du serveur
    if (a.init) { renderBookTabs(document.getElementById('tabs'), a.init); }
    Kit.send('init', {});
  });
  setInterval(function () { Contracts.countdown(document.getElementById('resets'), Kit.state); }, 30000);
})();
