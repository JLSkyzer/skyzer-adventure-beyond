/* Achats : ce que les joueurs cherchent, ses propres demandes, en faire une. L'argent d'une demande est bloqué par le serveur. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, none, head, row, rows, chip, chips, tile, grid, flag, field, find, step } = Frame, t = (k, ...a) => Kit.t('exchange.orders.' + k, ...a);
  const GOOD = /\.(created|filled|cancelled)$/, MAX = 9999999, SORTS = ['price', 'new', 'ends'];
  let typing = 0;

  const cents = text => parseInt(String(text).replace(/\D/g, ''), 10) || 0; // « 2,80 ⟡ » : toujours deux décimales
  /* Montant tapé, en centimes ; null si ce n'en est pas un. */
  function typed(text) { const m = /^(\d{1,9})(?:[.,](\d{1,2}))?$/.exec(String(text || '').replace(/[\s\u00a0\u202f]/g, '')); return m ? parseInt(m[1], 10) * 100 + parseInt(((m[2] || '') + '00').slice(0, 2), 10) : null; }
  const life = n => n >= 48 ? t('days_left', Math.floor(n / 24)) : t('hours_left', n);
  const query = (s, ui, more) => Object.assign({ view: ui.at, text: ui.at === 'mine' ? '' : ui.f['q_' + ui.at] || '', page: s ? s.page : 0, can: ui.at === 'all' && !!ui.can, sort: ui.sort }, more);
  const ask = (ui, more) => { clearTimeout(typing); Kit.send('list', query(null, ui, more)); };
  const search = ui => () => { clearTimeout(typing); typing = setTimeout(() => ask(ui), 350); };
  const pager = (s, ui) => Frame.pager(s.page, s.pages, p => ask(ui, { page: p }));

  function all(s, ui, v, list) {
    const o = list.find(x => x.id === ui.sel) || list.find(x => x.have > 0) || list[0], text = ui.f.q_all, mark = list.some(x => x.have > 0);
    v.tools = [chip(t('can'), () => { ui.can = !ui.can; ask(ui); Frame.redraw(); }, { on: !!ui.can, tip: t('can_tip') }), chip(t('sort_' + ui.sort), () => { ui.sort = SORTS[(SORTS.indexOf(ui.sort) + 1) % SORTS.length]; ask(ui); Frame.redraw(); }, { tip: t('sort_tip') }), pager(s, ui), find('q_all', t('find'), search(ui))];
    v.body = list.length ? rows(list.map(x => row({ key: x.id, icon: icon(x.item, 'm'), name: x.item.name, sub: x.mine ? t('yours', x.remaining) : t('wants', x.buyer, x.remaining), right: [price(x.unitText), mark ? h('i', { class: x.have > 0 ? 'due' : '', style: { width: '7px' } }) : null], on: x === o, do: () => { ui.sel = x.id; Frame.redraw(); } })))
      : none(text ? t('no_match') : ui.can ? t('can_none') : t('empty'), text || ui.can ? null : t('empty_sub'));
    if (o && o.mine) { own(s, ui, v, o); } else if (o) {
      const most = Math.min(o.have, o.remaining), n = Math.max(1, Math.min(most, ui.n[o.id] || most)), set = x => { ui.n[o.id] = x; Frame.redraw(); };
      v.cardKey = o.id;
      v.card = [head({ icon: icon(o.item, 'l'), title: o.item.name, sub: t('for', o.buyer) }), kv(t('piece'), price(o.unitText)), kv(t('wanted'), String(o.remaining)), kv(t('you_have'), h('span', { class: o.have ? 'good' : '', text: String(o.have) })), kv(t('ends'), life(o.hoursLeft)), o.matchNbt ? kv(t('state'), t('exact_short'), t('exact_tip')) : null,
        most > 0 ? [gap(), step(n, set, { min: 1, max: most }), chips(chip('1', () => set(1)), chip('½', () => set(Math.max(1, Math.floor(most / 2)))), chip(t('max'), () => set(most)))] : null];
      v.go = most > 0 ? { label: t('give', n), note: price(cents(o.unitText) * n), do: () => { ui.sel = o.id; delete ui.n[o.id]; Kit.send('fill', query(s, ui, { id: o.id, qty: n })); } } : { label: t('have_none'), off: true };
    }
  }

  /* Une de ses demandes : où elle en est, et l'annuler. */
  function own(s, ui, v, o) {
    const got = o.quantity - o.remaining;
    v.cardKey = o.id;
    v.card = [head({ icon: icon(o.item, 'l'), title: o.item.name, sub: t('mine_one') }), kv(t('received'), got + ' / ' + o.quantity), Frame.bar(got / Math.max(1, o.quantity)), gap(), kv(t('piece'), price(o.unitText)), kv(t('held'), price(cents(o.unitText) * o.remaining)), kv(t('ends'), life(o.hoursLeft)), o.matchNbt ? kv(t('state'), t('exact_short'), t('exact_tip')) : null];
    v.card.push(gap(), Frame.seek(o.item));
    v.alts = [{ label: t('withdraw'), bad: true, sure: true, tip: t('withdraw_tip'), do: () => Kit.send('cancel', query(s, ui, { id: o.id })) }];
  }

  function mine(s, ui, v, list) {
    const o = list.find(x => x.id === ui.sel) || list[0];
    v.tools = pager(s, ui);
    v.body = list.length ? rows(list.map(x => row({ key: x.id, icon: icon(x.item, 'm'), name: x.item.name, part: (x.quantity - x.remaining) / Math.max(1, x.quantity), right: h('div', {}, h('div', { text: (x.quantity - x.remaining) + ' / ' + x.quantity }), h('div', {}, price(x.unitText))), on: x === o, do: () => { ui.sel = x.id; Frame.redraw(); } })))
      : none(t('mine_empty'), t('mine_empty_sub'));
    if (o) { own(s, ui, v, o); }
  }

  function create(s, ui, v) {
    const item = ui.item ? ui.item.item : s.hand, hand = !ui.item, n = ui.qty, unit = typed(ui.f.unit), sum = unit ? unit * n : 0, full = s.count >= s.max, poor = sum > cents(s.balance);
    const put = x => { ui.qty = x; Frame.redraw(); };
    v.tools = find('q_create', t('find'), search(ui));
    v.body = [s.hand || (s.suggest || []).length ? grid(4, s.hand ? tile({ key: 'hand', icon: icon(s.hand, 'm'), name: s.hand.name, note: t('in_hand'), on: hand, do: () => { ui.item = null; Frame.redraw(); } }) : null,
      (s.suggest || []).map(x => tile({ key: x.id, icon: icon(x.item, 'm'), name: x.item.name, on: !hand && ui.item.id === x.id, do: () => { ui.item = x; Frame.redraw(); } }))) : none(t(ui.f.q_create ? 'no_match' : 'choose'))];
    if (!item) { return; }
    v.cardKey = hand ? 'hand' : ui.item.id;
    v.card = [head({ icon: icon(item, 'l'), title: item.name, sub: hand ? t('in_hand') : null }), lab(t('quantity')), step(n, put, { min: 1, max: MAX }), chips([1, 16, 64, 256].map(x => chip(String(x), () => put(x), { on: n === x }))),
      lab(t('unit_price')), field('unit', { hint: '0,00', max: 20 }), hand ? [gap(), rows(flag(t('exact_short'), ui.exact, () => { ui.exact = !ui.exact; Frame.redraw(); }, t('exact_tip')))] : null, gap(), kv(t('purse'), price(s.balance))];
    if (full || poor) { v.say = { text: t(full ? 'msg.too_many' : 'msg.no_funds'), bad: true }; }
    v.go = { label: t('ask'), note: sum ? price(sum) : null, off: !sum || full || poor, do: () => Kit.send('create', query(s, ui, { source: hand ? 'hand' : 'id', item: hand ? null : ui.item.id, matchNbt: hand && !!ui.exact, quantity: n, unitPrice: ui.f.unit })) };
  }

  Frame.page({
    name: 'book.tab.orders', art: 'mod://skyzer_beyond/pause/img/orders.webp', ui: { n: {}, qty: 64, sort: 'price' }, ready: s => !!(s && s.orders),
    state(s, ui) {
      if (!ui.at && s.look) { ui.at = 'create'; ui.item = { id: s.look.id, item: s.look }; } // venu de « Où le trouver »
      if (!ui.at) { ui.at = s.view === 'mine' ? 'mine' : 'all'; }
      if (!s.message) { return; }
      if (/\.created$/.test(s.message.key) && ui.at === 'create') { ui.at = 'mine'; ui.sel = ui.item = null; ui.f = {}; ask(ui); } // la voir dans ses demandes
      Frame.say(Kit.t(s.message.key), !GOOD.test(s.message.key));
    },
    view(s, ui) {
      const at = ui.at || 'all', open = id => () => { ui.at = id; ui.sel = null; ask(ui); };
      const v = { at: at, status: t('status', s.count, s.max), title: t('view.' + at), bodyKey: s.page,
        nav: [{ id: 'all', label: t('view.all'), do: open('all') }, { id: 'mine', label: t('view.mine'), note: s.count + '/' + s.max, do: open('mine') }, '-', { id: 'create', label: t('view.create'), do: open('create') }] };
      if (at === 'create') { create(s, ui, v); } else if (s.view === at) { (at === 'mine' ? mine : all)(s, ui, v, s.orders); } else { v.card = []; } // la liste demandée arrive
      return v;
    }
  });
})();
