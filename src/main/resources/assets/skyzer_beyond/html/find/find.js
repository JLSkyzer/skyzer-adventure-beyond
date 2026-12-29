/* Où trouver cet objet : Comptoir, Étals, Achats, Entrepôt ; chaque ligne mène à l'écran déjà réglé sur lui. */
(function () {
  'use strict';
  const { icon, price, kv, gap, head, row, rows, h, chip, chips } = Frame, t = (k, ...a) => Kit.t('exchange.find.' + k, ...a), ICON = 'mod://skyzer_beyond/icon/skyzer_beyond/';
  const open = (screen, s) => () => Kit.send('kit:open', { screen: screen, item: s.item.id });
  const PLACES = {
    warehouse: { icon: 'warehouse_hub', has: s => s.stored > 0, sub: s => s.stored ? t('stored', Frame.short(s.stored)) : t('stored_0'), card: () => h('p', { class: 'txt', text: t('warehouse_how') }),
      go: s => ({ label: t('warehouse_go'), off: !s.tablet, tip: s.tablet ? null : t('tablet'), do: () => Kit.send('warehouse', { item: s.item.id }) }), say: s => s.tablet ? null : { text: t('tablet'), bad: true } },
    shop: { icon: 'comptoir', has: s => !!s.shop && s.shop.buy !== undefined, sub: s => s.shop ? t(s.shop.buy === undefined ? 'shop_sell' : 'shop_buy') : t('shop_0'), right: s => s.shop && s.shop.buy !== undefined ? price(s.shop.buy) : null,
      card: s => [s.shop && s.shop.buy !== undefined ? kv(t('buy'), price(s.shop.buy)) : null, s.shop && s.shop.sell !== undefined ? kv(t('sell'), price(s.shop.sell)) : null, gap(), h('p', { class: 'txt', text: t('shop_how') })] },
    stalls: { icon: 'stall', on: s => !!s.stalls, has: s => s.stalls.count > 0, sub: s => s.stalls.count ? t('stalls', s.stalls.count) : t('stalls_0'), right: s => s.stalls.priceText ? price(s.stalls.priceText) : null,
      card: s => s.stalls.count ? [kv(t('best'), price(s.stalls.priceText)), kv(t('held_by'), s.stalls.owner)] : h('p', { class: 'txt', text: t('stalls_how') }), go: s => ({ label: t('stalls_go'), off: !s.stalls.count, do: open('etals', s) }) },
    orders: { icon: 'terminal_commande', on: s => s.wanted !== undefined, has: () => false, sub: s => s.wanted ? t('orders', Frame.short(s.wanted)) : t('orders_0'), card: () => h('p', { class: 'txt', text: t('orders_how') }), go: s => ({ label: t('orders_go'), do: open('orders', s) }) }
  };

  Frame.page({
    name: 'exchange.find.title', art: 'mod://skyzer_beyond/kit/art/marche.webp', ready: s => !!(s && s.item),
    view(s, ui) {
      const ids = Object.keys(PLACES).filter(id => !PLACES[id].on || PLACES[id].on(s)), at = ids.includes(ui.place) ? ui.place : ids.find(id => PLACES[id].has(s)) || ids[ids.length - 1], p = PLACES[at], tab = s.from === 'book' ? 'chronicles' : s.from;
      const back = s.from && Object.prototype.hasOwnProperty.call(Kit.i18n, 'skyzer_beyond.book.tab.' + tab) ? [{ id: 'from', label: t('back', Kit.t('book.tab.' + tab)), do: () => Kit.send('kit:open', { screen: s.from }) }] : [];
      return {
        title: s.item.name, nav: back, cardKey: at,
        lead: h('div', { class: 'line' }, icon(s.item, 'l'), h('span', { style: { flex: '1' } }), chips(chip(t('recipe'), () => Kit.send('kit:recipe', { icon: s.item.icon })))),
        body: rows(ids.map(id => row({ key: id, icon: icon({ icon: ICON + PLACES[id].icon }, 'm'), name: t('at_' + id), sub: h('span', { class: PLACES[id].has(s) ? 'good' : '' }, PLACES[id].sub(s)), right: PLACES[id].right ? PLACES[id].right(s) : null, on: id === at, do: () => { ui.place = id; Frame.redraw(); } }))),
        card: [head({ icon: icon({ icon: ICON + p.icon }, 'l'), title: t('at_' + at), sub: p.sub(s) }), gap(), p.card(s)], go: p.go ? p.go(s) : null, say: p.say ? p.say(s) : null
      };
    }
  });
})();
