/* Étal : ce qu'il vend, ce qu'il rachète ; pour qui le tient, une offre de plus et ses réglages. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, none, head, tile, grid, chip, chips, flag, field, step, pile, row, rows, ago } = Frame, t = (k, ...a) => Kit.t('exchange.stall.' + k, ...a);
  const GOOD = /\.(bought|sold)$/, FACE = 'exchange.stall.face_';
  let count = -1, mine = false, opened = false;

  /* Vendre et racheter se lisent pareil : une grille, une fiche, des lots. */
  function deals(s, ui, v) {
    const sell = ui.at === 'sell', all = s.offers.filter(o => (o.mode === 'sell') === sell), o = all.find(x => x.index === ui.sel) || all.find(x => x.lots > 0) || all[0];
    v.title = t(sell ? 'on_sale' : 'wants');
    v.tools = chip('⟳', () => Kit.send('refresh', {}), { tip: t('refresh') });
    if (!o) { v.body = none(t('empty')); return; }
    v.body = grid(4, all.map(x => tile({ key: x.index, icon: Catalog.held(x.item, x.lot), name: x.item.name, note: price(x.priceCents), on: x === o, off: x.lots < 1, do: () => { ui.sel = x.index; ui.n = 1; ui.say = null; Frame.redraw(); } })));
    const most = Math.min(s.maxLots, o.lots, sell ? s.maxLots : Math.floor((o.have || 0) / o.lot)), n = Math.max(1, Math.min(ui.n || 1, most)), sum = o.priceCents * n, poor = sell && sum > s.balanceCents;
    v.cardKey = o.index;
    v.card = [head({ icon: icon(o.item, 'l'), title: o.item.name, sub: o.matchNbt ? t('exact_short') : null }), kv(o.lot > 1 ? t('for_n', o.lot) : Kit.t('exchange.stall.for_one'), price(o.priceCents)), kv(t(sell ? 'left' : 'still_wants'), String(o.left === undefined ? o.lots * o.lot : o.left)), sell || mine ? null : kv(t('you_have'), String(o.have || 0))];
    if (s.manage && o.doneItems) { v.card.push(kv(t(sell ? 'done_sold' : 'done_bought'), String(o.doneItems)), kv(t(sell ? 'done_earned' : 'done_spent'), price(o.doneCents))); }
    if (s.manage) { v.alts = [{ label: t('remove'), bad: true, sure: true, do: () => Kit.send('remove_offer', { index: o.index, rev: s.rev }) }]; }
    if (mine) { return; } // on n'achète pas à son propre Étal
    if (most > 0) {
      const put = x => { ui.n = Math.max(1, Math.min(most, Math.round(x / o.lot))); Frame.redraw(); }, quick = [1, 4, 16].filter(q => q < most).concat(most);
      v.card.push(gap(), lab(t('how_many')), step(n * o.lot, put, { min: o.lot, max: most * o.lot, by: o.lot }), most > 1 ? chips(quick.map(q => chip(String(q * o.lot), () => put(q * o.lot), { on: q === n }))) : null, gap());
      if (sell) { v.card.push(kv(t('after'), h('span', { class: poor ? 'bad' : '' }, price(s.balanceCents - sum)))); }
    }
    const broke = !sell && !o.funds;
    v.go = { label: o.lots < 1 ? t(sell ? 'sold_out' : o.stop || 'no_room') : broke ? t('broke') : most < 1 ? t('none_on_you') : poor ? t('too_poor') : t(sell ? 'buy_n' : 'sell_n', n * o.lot), note: most > 0 && !broke ? price(sum) : null, off: most < 1 || broke || poor,
      do: () => { Kit.send(sell ? 'buy' : 'sell', { index: o.index, lots: n, rev: s.rev }); ui.n = 1; } };
  }

  function fresh(s, ui, v) {
    const goods = (s.hand ? [{ hand: true, item: s.hand }] : []).concat(s.storage || []), key = x => x.hand ? 'hand' : x.slot, it = goods.find(x => key(x) === ui.from) || goods[0], sell = ui.mode !== 'buy', lot = Math.max(1, Math.min(ui.lot || 1, s.maxLot));
    v.title = t('new_offer');
    if (!it) { v.body = none(t('nothing_here'), t('nothing_tip')); return; }
    const one = x => tile({ key: key(x), icon: icon(x.item, 'm'), on: x === it, tip: x.item.name, do: () => { ui.from = key(x); Frame.redraw(); } });
    v.body = [goods[0].hand ? [lab(t('in_hand')), grid(7, one(goods[0]))] : null, (s.storage || []).length ? [lab(t('in_storage')), grid(7, s.storage.map(one))] : null];
    v.card = [head({ icon: icon(it.item, 'l'), title: it.item.name }), h('div', { class: 'grid', style: { '--n': 2 } }, ['sell', 'buy'].map(m => chip(t(m === 'sell' ? 'mode_sell' : 'mode_buy'), () => { ui.mode = m; Frame.redraw(); }, { on: (m === 'sell') === sell }))),
      lab(t('lot')), step(lot, x => { ui.lot = x; Frame.redraw(); }, { max: s.maxLot }), chips([1, 16, 64].map(q => chip(String(q), () => { ui.lot = q; Frame.redraw(); }, { on: q === lot, off: q > s.maxLot }))), lab(t('price')), field('price', { hint: '0,00', max: 20 }), sell ? null : [lab(t('max')), field('max', { hint: t('no_max'), max: 9 })], gap(),
      flag(h('span', { tip: t('exact_tip') }, t('exact_on')), !!ui.exact, () => { ui.exact = !ui.exact; Frame.redraw(); })];
    v.go = { label: t('add'), off: !ui.f.price || !sell && !!ui.f.max && !/^\d+$/.test(ui.f.max.trim()), do: () => Kit.send('add_offer', { max: !sell && ui.f.max ? parseInt(ui.f.max, 10) : -1, source: it.hand ? 'hand' : 'storage', slot: it.slot, matchNbt: !!ui.exact, lotSize: lot, price: ui.f.price, mode: sell ? 'sell' : 'buy' }) };
  }

  function history(s, ui, v) {
    v.title = t('history');
    v.body = s.deals.length ? rows(s.deals.map((d, i) => row({ key: i, icon: icon(d.item, 'm'), name: Math.abs(d.n) + ' × ' + d.item.name, sub: t(d.n > 0 ? 'bought_by' : 'sold_by', d.who), right: h('div', {}, h('div', { class: d.n > 0 ? 'good' : '' }, d.n > 0 ? '+' : '−', price(d.cents)), h('div', { class: 'sub', text: ago(d.minutes) })) }))) : none(t('no_history'));
  }

  function settings(s, ui, v) {
    const f = face => (s.faces || []).find(x => x.face === face) || {}, on = (s.faces || []).find(x => x.on);
    v.title = t('settings');
    v.card = [lab(t('budget')), field('budget', { start: s.budgetCents ? String(s.budgetCents / 100).replace('.', ',') : '', hint: t('no_max'), max: 20, change: x => Kit.send('budget', { budget: x }) }), kv(t('spent'), price(s.spentCents))];
    v.body = [lab(t('name')), field('name', { start: s.nameValue, hint: t('title'), max: 64, cls: 'named', change: x => { if (x !== s.nameValue) { Kit.send('rename', { name: x }); } } }),
      lab(t('link')), Catalog.compass(on && on.face, x => Kit.send('link', { face: x }), x => Kit.t(FACE + x), { off: x => !f(x).ok && !f(x).on, icon: 'mod://skyzer_beyond/icon/skyzer_beyond/stall' }),
      s.connected ? [lab(t('in_storage')), (s.storage || []).length ? pile(s.storage.map(x => x.item), { n: 9 }) : h('div', { class: 'sub', text: t('storage_empty') })] : h('p', { class: 'txt unlinked', text: t('link_tip') })];
  }

  Frame.page({
    name: 'exchange.stall.title', art: 'mod://skyzer_beyond/pause/img/etals.webp', obj: true, ready: s => !!(s && s.offers),
    state(s, ui) {
      if (!s.offers) { return; }
      const has = m => s.offers.some(o => o.mode === m);
      mine = !!(s.manage && Kit.init && Kit.init.me && s.owner === Kit.init.me.name);
      if (!opened) { opened = true; ui.at = has('sell') || !s.manage && !has('buy') ? 'sell' : has('buy') ? 'buy' : s.connected ? 'new' : 'settings'; }
      if (s.message) { Frame.say(Kit.t(s.message.key), !GOOD.test(s.message.key)); }
      else if (count >= 0 && s.offers.length > count && ui.at === 'new') { // l'offre est en place : la montrer
        const o = s.offers[s.offers.length - 1]; ui.f.price = ''; ui.exact = false; ui.sel = o.index; ui.at = o.mode; ui.say = null;
      }
      count = s.offers.length;
    },
    view(s, ui) {
      const n = m => s.offers.filter(o => o.mode === m).length;
      const v = { at: ui.at, name: s.name || t('title'), status: s.connected ? t('owner', s.owner) : t(s.manage ? 'unlinked' : 'closed'), bad: !s.connected,
        nav: [{ id: 'sell', label: t('on_sale'), note: n('sell') || null }, { id: 'buy', label: t('wants'), note: n('buy') || null }].concat(s.manage ? ['-', { id: 'new', label: t('new_offer') }, { id: 'history', label: t('history') }, { id: 'settings', label: t('settings'), due: !s.connected }] : []) };
      (ui.at === 'new' ? fresh : ui.at === 'history' ? history : ui.at === 'settings' ? settings : deals)(s, ui, v);
      return v;
    }
  });
})();
