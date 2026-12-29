/* Étals : l'annuaire des ventes et rachats du serveur, par monde, et les Parcelles à prendre. On achète sur place. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, none, head, row, rows, chip, field, find } = Frame, t = (k, ...a) => Kit.t('exchange.etals.' + k, ...a);
  const SORTS = ['price_asc', 'price_desc', 'distance', 'recent'], SIGN = { icon: 'mod://skyzer_beyond/icon/minecraft/oak_sign' };
  const n = (k, v) => t(v === 1 ? k + '_1' : k, v);
  let typing = 0;

  /* Nom d'un monde : celui du mod s'il est connu, sinon l'identifiant rendu lisible. */
  function world(id) {
    const key = 'skyzer_beyond.dimension.' + id.replace(/[:/]/g, '.'), bare = id.slice(id.indexOf(':') + 1).replace(/[_/]/g, ' ');
    return Object.prototype.hasOwnProperty.call(Kit.i18n, key) ? Kit.i18n[key] : bare.charAt(0).toUpperCase() + bare.slice(1);
  }
  const cents = text => parseInt(String(text).replace(/\D/g, ''), 10) || 0;
  function search(ui, page) {
    clearTimeout(typing);
    Kit.send('search', { item: ui.f.item || '', owner: ui.f.owner || '', maxPrice: ui.f.maxPrice || '', radius: parseInt(ui.f.radius, 10) || 0, dim: ui.dim, sort: ui.sort, page: page || 0 });
  }
  const soon = ui => () => { clearTimeout(typing); typing = setTimeout(() => search(ui), 350); };
  const same = (a, b) => a.x === b.x && a.y === b.y && a.z === b.z && a.dim === b.dim;
  const key = r => [r.dim, r.x, r.y, r.z, r.mode, r.item.icon, r.lot, r.priceText].join();
  const lot = r => (r.lot > 1 ? r.lot + ' × ' : '') + r.item.name;
  const away = r => r.distance === undefined ? null : t('blocks', r.distance);

  function offers(s, ui, v) {
    const list = s.rows, r = list.find(x => key(x) === ui.sel) || list[0], filtered = ['owner', 'maxPrice', 'radius'].some(k => ui.f[k]), more = ui.more || filtered;
    const small = (k, max) => field(k, { hint: t(k === 'maxPrice' ? 'max_price' : k), tip: ui.f[k] ? t(k === 'maxPrice' ? 'max_price' : k) : null, max: max, live: soon(ui), enter: () => search(ui) });
    v.tools = [find('item', t('item'), soon(ui)), chip(t('filters'), () => { ui.more = !more; if (!ui.more) { ['owner', 'maxPrice', 'radius'].forEach(k => delete ui.f[k]); if (filtered) { search(ui); } } Frame.redraw(); }, { on: more })];
    v.lead = [more ? h('div', { class: 'line', style: { margin: '0 0 8px' } }, small('owner', 16), small('maxPrice', 20), small('radius', 8)) : null,
      h('div', { class: 'line', style: { margin: 0 } }, chip(t('sort_' + ui.sort), () => { ui.sort = SORTS[(SORTS.indexOf(ui.sort) + 1) % SORTS.length]; search(ui); Frame.redraw(); }, { tip: t('sort_tip') }), h('span', { style: { flex: '1' } }),
        Frame.pager(s.page, s.pages, p => search(ui, p)))];
    v.body = list.length ? rows(list.map(x => row({ key: key(x), icon: icon(x.item, 'm'), name: lot(x), sub: [x.stall || x.owner, away(x) || world(x.dim)].join(', '), right: [x.mode === 'buy' ? h('span', { class: 'good', text: t('buys') }) : null, price(x.priceText)], off: x.mode !== 'buy' && !x.stock, on: x === r, do: () => { ui.sel = key(x); Frame.redraw(); } })))
      : ui.f.item || filtered || ui.dim ? none(t('empty')) : none(t('none_yet'), t('empty_sub'));
    if (!r) { return; }
    const others = list.filter(x => x !== r && same(x, r)), buy = r.mode === 'buy';
    v.cardKey = key(r);
    v.card = [head({ icon: icon(r.item, 'l'), title: r.item.name, sub: buy ? h('span', { class: 'good', text: t('buys_here') }) : null }), kv(r.lot > 1 ? t('lot_price', r.lot) : t('price'), price(r.priceText)), r.lot > 1 ? kv(t('piece'), price(Math.round(cents(r.priceText) / r.lot))) : null,
      buy ? null : kv(t('in_stock'), h('span', { class: r.stock ? '' : 'bad', text: r.stock ? n('lots', r.stock) : t('sold_out') })),
      lab(r.stall || t('stall')), kv(t('held_by'), r.owner), kv(world(r.dim), r.x + ' ' + r.y + ' ' + r.z), away(r) ? kv(t('distance'), away(r)) : null, r.loaded ? null : kv(t('seen_title'), Frame.ago((s.now - r.updated) / 60000)),
      others.length ? [lab(t('also')), rows(others.map(x => row({ key: key(x), icon: icon(x.item), name: lot(x), right: price(x.priceText), do: () => { ui.sel = key(x); Frame.redraw(); } })))] : null];
  }

  function plots(s, ui, v) {
    const list = s.plots || [], p = list.find(x => x.id === ui.plot) || list[0], rent = x => x.offer === 'rent';
    v.body = rows(list.map(x => row({ key: x.id, icon: icon(SIGN, 'm'), name: x.name, sub: x.land + ', ' + x.sx + ' × ' + x.sz, right: h('div', {}, price(x.price), h('div', { text: rent(x) ? n('every', x.weeks) : t('to_buy') })), on: x === p, do: () => { ui.plot = x.id; Frame.redraw(); } })));
    if (!p) { return; }
    v.cardKey = p.id;
    v.card = [head({ icon: icon(SIGN, 'l'), title: p.name, sub: p.land }), rent(p) ? [kv(t('rent'), price(p.price)), kv(t('period'), n('weeks', p.weeks)), p.deposit ? kv(t('deposit'), price(p.deposit)) : null, kv(t('to_sign'), price(p.total))] : kv(t('price'), price(p.price)),
      lab(t('place')), kv(t('size'), p.sx + ' × ' + p.sz + (p.sy < 256 ? ' × ' + p.sy : '')), kv(world(p.dim), p.x + (p.sy < 256 ? ' ' + p.y : '') + ' ' + p.z), Frame.gap(), h('p', { class: 'sub', text: t('sign_there') })];
  }

  Frame.page({
    name: 'book.tab.etals', art: 'mod://skyzer_beyond/pause/img/etals.webp', ui: { at: 'w:', dim: '', sort: 'price_asc' }, ready: s => !!(s && s.rows),
    state(s, ui) { if (s.look && ui.f.item === undefined) { ui.f.item = s.look.name; } }, // venu de « Où le trouver »
    view(s, ui) {
      const land = ui.at === 'plots' && (s.plots || []).length > 0, at = land ? 'plots' : 'w:' + ui.dim, go = id => () => { ui.at = 'w:' + id; ui.dim = id; ui.sel = null; search(ui); };
      const v = { at: at, status: t('status', s.total), title: land ? t('plots_title') : ui.dim ? world(ui.dim) : t('everywhere'), bodyKey: s.page,
        nav: [{ id: 'w:', label: t('everywhere'), do: go('') }].concat((s.dims || []).length > 1 || ui.dim ? s.dims.map(d => ({ id: 'w:' + d, label: world(d), do: go(d) })) : [], (s.plots || []).length ? ['-', { id: 'plots', label: t('plots_title'), note: s.plots.length }] : []) };
      if (v.nav.length < 2) { v.nav = []; }
      (land ? plots : offers)(s, ui, v);
      return v;
    }
  });
})();
