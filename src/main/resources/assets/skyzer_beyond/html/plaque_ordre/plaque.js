/* Plaque d'un Ordre : réputation, Contrats de l'Ordre, paliers et articles réservés. */
(function () {
  'use strict';
  var body = document.getElementById('body');

  function section(text) { body.appendChild(Kit.el('div', { 'class': 'section', text: text })); }

  function reputation(state) {
    var r = (state.orders || {})[state.plaque];
    if (!r) { return; }
    var next = r.next > 0 ? Kit.t('contracts.ui.next', r.next) : Kit.t('contracts.ui.max');
    body.appendChild(Kit.el('div', { text: [r.tierName, Kit.t('contracts.ui.reputation', r.reputation), next].join(' · ') }));
    var fill = Kit.el('span');
    var span = r.next > 0 ? (r.reputation - r.floor) * 100 / Math.max(1, r.next - r.floor) : 100;
    fill.style.width = Math.max(0, Math.min(100, span)) + '%';
    body.appendChild(Kit.el('div', { 'class': 'bar' }, fill));
  }

  function tiers(state) {
    section(Kit.t('contracts.ui.tiers'));
    (state.tiers || []).forEach(function (t) {
      body.appendChild(Kit.el('div', { 'class': 'tier' + (t.reached ? '' : ' locked') },
        Kit.el('span', { 'class': 'name', text: t.name }),
        Kit.el('span', { text: String(t.min) }),
        Kit.el('span', { text: (t.unlocks || []).join(' · ') })));
    });
  }

  function articles(state) {
    if (!(state.articles || []).length) { return; }
    section(Kit.t('contracts.ui.shop'));
    var row = Kit.el('div', { 'class': 'articles' });
    state.articles.forEach(function (a) {
      row.appendChild(Kit.el('div', { 'class': 'article' },
        a.icon ? Kit.icon(a.icon) : null,
        Kit.el('span', { text: a.name + ' — ' + Kit.t('contracts.ui.shop_tier', a.tier) })));
    });
    body.appendChild(row);
  }

  function render(state) {
    if (!state || !state.plaque) { return; }
    var color = Contracts.colors[state.plaque] || '#ff7a45';
    document.getElementById('root').style.setProperty('--order', color);
    var name = document.getElementById('name');
    name.textContent = Contracts.orderName(state.plaque);
    name.style.color = color;
    var avatar = document.getElementById('avatar');
    Contracts.clear(avatar);
    var drawn = Kit.renderAvatar(state.avatar, 28);
    if (drawn) { avatar.appendChild(drawn); }
    var scroll = body.scrollTop;
    Contracts.clear(body);
    reputation(state);
    section(Kit.t('contracts.ui.daily'));
    Contracts.list(body, state, 'daily');
    section(Kit.t('contracts.ui.weekly'));
    Contracts.list(body, state, 'weekly');
    tiers(state);
    articles(state);
    body.scrollTop = scroll;
    Contracts.countdown(document.getElementById('resets'), state);
    Contracts.notice(document.getElementById('notice'), state);
  }

  Kit.onState(function (state) { Contracts.stamp(); render(state); });
  Kit.onPatch(function (patch, state) { render(state); });
  Kit.onInit(function () { Kit.send('init', {}); });
  setInterval(function () { Contracts.countdown(document.getElementById('resets'), Kit.state); }, 30000);
})();
