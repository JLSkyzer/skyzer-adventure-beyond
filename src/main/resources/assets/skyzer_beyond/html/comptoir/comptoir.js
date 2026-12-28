/* Comptoir : acheter, remplir un panier, vendre ce qu'on porte, revoir ses commandes. */
(function () {
  'use strict';
  const { h, t, price, icon, kv, gap, none, head, row, rows, tile, grid, chip, pile } = Frame, { nameOf, held, trend, count } = Catalog;
  const STATUS = 'shop.ui.status.', CHANNEL = 'shop.ui.channel.', TREND = 'shop.ui.trend.';
  const shop = Catalog.shop({ tab: 'buy', go: n => t('shop.ui.buy_n', n) });
  const at = {}; // derniers objets vendables et dernières commandes reçus
  const when = Frame.when;
  const tone = x => /refunded/.test(x) ? 'bad' : /delivered|sold/.test(x) ? 'good' : 'warm';
  const orders = page => Kit.send('orders', { page: page });

  /* Le cours baisse à chaque objet : seul le serveur sait ce que rapporte une quantité. */
  let quotes = {}, asking = 0;
  function quote(l, n) {
    if (n === l.max) { return l.total; }
    const key = l.id + '/' + n;
    if (quotes[key] === undefined) { clearTimeout(asking); asking = setTimeout(() => Kit.send('sell_quote', { id: l.id, count: n }), 120); }
    return quotes[key];
  }

  function sell(s, ui, v) {
    const all = at.sell || [], l = all.find(x => x.id === ui.mine) || all[0];
    v.title = t('shop.ui.tab_sell');
    if (!l) { v.body = at.sell ? none(t('shop.ui.sell_empty')) : null; return; }
    const n = Math.max(1, Math.min(ui.out || l.max, l.max)), cents = l.max ? quote(l, n) : 0;
    v.body = grid(4, all.map(x => tile({ key: x.id, icon: held(x.item, x.count), name: nameOf(x), note: [trend(x.trend), price(x.unit)], on: x === l, do: () => { ui.mine = x.id; ui.out = 0; ui.say = null; Frame.redraw(); } })));
    v.cardKey = l.id;
    v.card = [head({ icon: icon(l.item, 'l'), title: nameOf(l), sub: t('shop.ui.you_have', l.count) }), kv(t('shop.ui.each'), price(l.unit)), kv(t('shop.ui.sort_trend'), h('span', { class: l.trend === 'up' ? 'good' : l.trend === 'down' ? 'bad' : '' }, Kit.t(TREND + (l.trend || 'flat')))), gap(),
      l.left === undefined ? null : kv(t('shop.ui.sell_left'), h('span', { class: l.left ? '' : 'bad' }, String(l.left))), count(n, Math.max(1, l.max), x => { ui.out = x; Frame.redraw(); })];
    if (all.length > 1) { v.alts = [{ label: t('shop.ui.sell_all'), sure: true, do: () => Kit.send('sell', { lines: all.filter(x => x.max).map(x => ({ id: x.id, count: x.max })) }) }]; }
    v.go = { label: l.max ? t('shop.ui.sell_n', n) : t('shop.ui.sell_full'), off: !l.max, note: l.max ? cents === undefined ? '…' : price(cents) : null, do: () => Kit.send('sell', { lines: [{ id: l.id, count: n }] }) };
  }

  function history(s, ui, v) {
    const o = at.orders || {}, all = o.items || [], r = all.find(x => x.id === ui.order) || all[0], label = x => x.lines.map(l => l.count + ' × ' + nameOf(l)).join(', ');
    v.title = t('shop.ui.tab_orders');
    if (o.page || o.hasMore) { v.tools = [chip('‹', () => orders(o.page - 1), { off: !o.page }), h('span', { class: 'lab0', text: String(o.page + 1) }), chip('›', () => orders(o.page + 1), { off: !o.hasMore })]; }
    if (!r) { v.body = at.orders ? none(t('shop.ui.orders_empty')) : null; return; }
    v.body = rows(all.map(x => row({ key: x.id, icon: icon(x.lines[0] && x.lines[0].item, 'm'), name: label(x), sub: [when(x.at) + ', ', h('span', { class: tone(x.status) }, Kit.t(STATUS + x.status).toLowerCase())], right: price((x.sale ? '+ ' : '− ') + Kit.money(x.total, Kit.lang)), on: x === r, do: () => { ui.order = x.id; Frame.redraw(); } })));
    v.cardKey = r.id;
    v.card = [h('h3', { class: 'tt', text: t(r.sale ? 'shop.ui.order_sale' : 'shop.ui.order_buy') }), h('div', { class: 'sub', text: when(r.at) }), gap(), pile(r.lines.map(l => Object.assign({}, l.item, { count: l.count })), { n: 9, least: 9 }), gap(),
      kv(t('shop.ui.state'), h('span', { class: tone(r.status) }, Kit.t(STATUS + r.status))), kv(t('shop.ui.via'), Kit.t(CHANNEL + r.channel)), r.fee ? kv(t('shop.ui.fee_label'), price(r.fee)) : null, kv(t('shop.ui.total'), price(r.total))];
  }

  Frame.page({
    name: 'shop.ui.title', art: 'mod://skyzer_beyond/kit/art/comptoir.webp', obj: true, ui: { at: 'all' },
    state(s, ui, patch) {
      if (patch) { if (patch.quote) { quotes[patch.quote.id + '/' + patch.quote.count] = patch.quote.cents; } if (patch.catalogVersion !== undefined) { shop.renew(); if (ui.at === 'sell') { Kit.send('sell_list', {}); } } return; }
      if (s.sell) { at.sell = s.sell; quotes = {}; }
      if (s.orders) { at.orders = s.orders; }
      shop.state(s, ui);
    },
    view(s, ui) {
      const v = { at: ui.at, status: shop.total() ? t('shop.ui.articles', shop.total()) : '', nav: shop.nav(s).concat([
        { id: 'sell', label: t('shop.ui.tab_sell'), do: () => { ui.at = 'sell'; Kit.send('sell_list', {}); } }, { id: 'orders', label: t('shop.ui.tab_orders'), do: () => { ui.at = 'orders'; orders(0); } }]) };
      if (ui.at === 'sell') { sell(s, ui, v); } else if (ui.at === 'orders') { history(s, ui, v); } else if (ui.at === 'cart') { shop.cart(s, ui, v); } else { shop.browse(s, ui, v); }
      return v;
    }
  });
})();
