/* Terminal de commande : le catalogue du Comptoir, livré par Messager ; les livraisons s'y retirent. */
(function () {
  'use strict';
  const t = (k, ...a) => Kit.t('messenger.terminal.' + k, ...a);
  const shop = Catalog.shop({ go: n => t('order_n', n), closed: s => s.fee < 0 ? t('no_link') : null });

  Frame.page({
    name: 'messenger.terminal.order_title', art: 'mod://skyzer_beyond/pause/img/orders.webp', obj: true, ui: { at: 'all' },
    state(s, ui, patch) { if (!patch) { shop.state(s, ui); } else if (patch.catalogVersion !== undefined) { shop.renew(); } },
    view(s, ui) {
      const st = s.status || {}, off = s.fee < 0;
      const v = { at: ui.at, status: off ? t('no_link') : Kit.t('messenger.status.free', st.free || 0), ok: !off && st.free > 0, bad: off,
        nav: shop.nav(s).concat([Object.assign(Term.nav(st.flights, t('tab_status')), { do: () => { ui.at = 'status'; Kit.send('status', {}); } })]) };
      if (ui.at === 'cart') { shop.cart(s, ui, v); } else if (shop.browsing(ui)) { shop.browse(s, ui, v); } else {
        v.title = t('tab_status'); v.body = Term.flights(st.flights);
        v.card = Term.card(st, 'terminal_commande', t('service'), s.isOwner ? Term.computer(t('computer'), s.computer, () => Kit.send('computer', { allow: !s.computer })) : null);
        if (s.hasBuffer) { v.lead = Term.band(t('buffer'), t('upgrades'), 2); v.bag = true; }
      }
      return v;
    }
  });
})();
