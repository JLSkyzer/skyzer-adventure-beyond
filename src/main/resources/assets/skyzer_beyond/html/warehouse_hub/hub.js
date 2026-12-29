/* Hub d'échange et Terminal distant : choisir dans le stock, demander, prendre ce qui arrive, déposer.
 * Le Terminal distant montre l'Entrepôt d'une puce : même écran, sans panier, avec la puce et le prix du voyage. */
(function () {
  'use strict';
  const { h, icon, kv, lab, gap, head, row, rows, chip, chips, field, find, step, slots, pile, bar, none, bag } = Frame, { w, full, clock, hex } = Orders, MOST = 18;
  const list = Orders.memo(), shown = Orders.memo(), free = x => Math.max(0, x.n - x.kept), send = Kit.send;
  let cart = {}, asked = false;

  // un fluide ne passe pas par ici : il se prend au seau, à la Cuve
  const all = s => list([s.stock], () => Object.keys(s.stock || {}).filter(k => !Orders.wet(s.stock[k].item)).map(k => Object.assign({ k: k }, s.stock[k])));
  const seen = (s, ui) => shown([s.stock, ui.f.q, ui.byName], () => Orders.sort(all(s), ui.f.q, ui.byName));
  const first = x => Math.max(1, Math.min(x.max, free(x)));
  const items = () => Object.keys(cart).map(k => ({ item: k, count: cart[k].n }));
  const named = l => l.map(x => Object.assign({}, x.item, { count: x.n }));
  function pick(ui, k) { if (ui.item !== k) { ui.n = null; } ui.item = k; Frame.say(null); }

  /* Ce qui arrive et ce qu'on attend, toujours sous le stock. */
  function bins(s, l, far, linked) {
    const coming = (l.queue || []).filter(x => x.item).slice(0, 3), power = (l.robot || {}).energy || 0;
    return h('div', { class: 'bins' }, h('div', {}, h('div', { class: 'top' }, lab(w(far ? 'remote.arrives' : 'ui.output')), far ? null : chip(w('hub.tidy'), () => send('tidy', {}), { tip: w('hub.tidy.tip'), off: l.take === false })), slots('output', 9, far ? 2 : 3)),
      h('div', { class: 'next' }, far ? linked ? [h('div', { class: 'lab' }, h('i', { class: 'tint', style: { background: hex(l.rgb) } }), l.name || w('chip.unnamed')), h('div', { class: 'line' }, slots('chip', 1, 1), h('div', { class: 'power', tip: w('hub.energy', power + ' %') }, bar(power / 100, 'warm'))), h('div', { class: 'sub', text: w('remote.price', full(l.price)) })] : null
        : [lab(coming.length ? w('hub.coming') : ''), coming.map(x => h('div', { class: 'soon' + (x.active ? '' : ' wait'), key: x.id, item: x.item }, icon(x.item), h('span', { class: 'l', text: (x.more || []).length ? '+ ' + x.more.length : '× ' + full(x.n) }), h('b', { text: x.wait < 0 ? '…' : w('ui.seconds', x.wait) })))]));
  }

  const PAGES = {
    stock(s, ui, v, l, far) {
      const linked = !far || l.price > 0, stock = seen(s, ui), x = stock.find(y => y.k === ui.item) || stock[0], take = l.take !== false, ask = (k, n) => { asked = false; send('ask', { item: k, count: n }); };
      v.title = w('panel.stock');
      if (linked && all(s).length) { v.tools = [find('q', w('ui.search')), chip(w(ui.byName ? 'sort.name' : 'sort.count'), () => { ui.byName = !ui.byName; Frame.redraw(); }, { tip: w(ui.byName ? 'panel.by_name' : 'panel.by_count') })]; }
      v.body = h('div', { class: 'depot' }, !linked ? h('div', { class: 'none' }, h('div', { class: 'drop' }, slots('chip', 1, 1)), h('div', { text: w('status.' + (l.status || 'no_chip')) }))
        : stock.length ? Orders.shelf(stock, { on: x.k, at: (ui.f.q || '') + !!ui.byName, pick: k => { pick(ui, k); Frame.redraw(); }, look: y => free(y) ? '' : 'gone', twice: k => { const y = Kit.state.stock[k]; if (take && y && free(y)) { ask(k, Math.min(free(y), y.max)); } } })
          : none(w(ui.f.q ? 'ui.nothing' : l.status === 'no_data' ? 'status.no_data' : 'ui.empty')), bins(s, l, far, linked));
      if (!x || !linked) { return; }
      const n = ui.n === null || ui.n === undefined ? first(x) : ui.n, set = k => { ui.n = k; ui.item = x.k; Frame.redraw(); }, one = Math.min(x.max, free(x)), had = cart[x.k];
      v.cardKey = x.k;
      v.card = [head({ icon: icon(x.item, 'l'), title: x.item.name, sub: w('ui.stocked', full(x.n)) + (x.kept ? ', ' + w('ui.kept', full(x.kept)) : '') })];
      if (!take) { v.say = { text: w('denied.take'), bad: true }; return; }
      v.card.push(step(n, set, { min: 1, max: Math.max(1, free(x)) }), chips(chip(w('ui.stack'), () => set(one), { on: n === one, off: !one }), chip(w('ui.all'), () => set(free(x)), { on: n === free(x) && n !== one, off: !free(x) }),
        far ? null : chip(w('basket.put'), () => { cart[x.k] = { item: x.item, n: (had ? had.n : 0) + n }; Frame.say(w('basket.added', full(cart[x.k].n), x.item.name)); }, { tip: w('basket.add'), on: !!had, off: !free(x) || !had && Object.keys(cart).length >= MOST })));
      v.go = { label: w('ui.ask') + ' ' + full(n), off: !free(x), do: () => ask(x.k, n) };
    },
    cart(s, ui, v, l) {
      const keys = Object.keys(cart), k = cart[ui.put] ? ui.put : keys[0], x = cart[k], name = (ui.f.name || '').trim();
      const keep = () => { if (name) { asked = false; send('keep', { name: name, items: items() }); ui.f.name = ''; Frame.redraw(); } };
      v.title = w('basket');
      v.body = h('div', { class: 'depot' }, keys.length ? h('div', { class: 'scroll' }, rows(keys.map(y => row({ key: y, cls: 'thin', icon: icon(cart[y].item), name: cart[y].item.name, on: y === k, right: '× ' + full(cart[y].n), do: () => { ui.put = y; Frame.redraw(); } })))) : none(w('basket.empty'), w('basket.how')), bins(s, l));
      if (!x) { return; }
      const now = s.stock && s.stock[k];
      v.cardKey = k;
      v.card = [head({ icon: icon(x.item, 'l'), title: x.item.name, sub: now ? w('ui.stocked', full(now.n)) : null }), step(x.n, n => { x.n = n; Frame.redraw(); }, { min: 1, max: Math.max(now ? free(now) : 1, x.n) }),
        chips(chip(w('basket.out'), () => { delete cart[k]; Frame.redraw(); }), chip(w('basket.clear'), () => { cart = {}; Frame.redraw(); })),
        h('div', { class: 'line' }, field('name', { hint: w('basket.title'), max: 16, enter: keep }), chip(w('basket.save'), keep, { off: !name, tip: w('basket.keep') }))];
      v.go = { label: w('basket.ask', keys.length), off: l.take === false, do: () => { asked = true; send('basket', { items: items() }); } };
    },
    kept(s, ui, v, l) {
      const kept = l.kept || [], b = kept.find(x => x.name === ui.kept) || kept[0];
      v.title = w('basket.saved');
      v.body = h('div', { class: 'depot' }, kept.length ? h('div', { class: 'scroll' }, rows(kept.map(x => row({ key: x.name, icon: icon(x.items[0].item, 'm'), name: x.name, on: x === b, right: [x.items.slice(1, 5).map(y => icon(y.item)), x.items.length > 5 ? '+ ' + (x.items.length - 5) : null], do: () => { ui.kept = x.name; Frame.redraw(); } })))) : none(w('basket.none'), w('basket.none.how')), bins(s, l));
      if (!b) { return; }
      v.cardKey = b.name; v.card = [h('h3', { class: 'tt', text: b.name }), gap(), pile(named(b.items), { n: 9 }), gap(), chip(w('basket.forget'), () => send('drop', { name: b.name }), { bad: true, tip: w('basket.drop') })];
      v.go = { label: w('basket.ask', b.items.length), off: l.take === false, do: () => { asked = false; send('again', { name: b.name }); } };
    },
    queue(s, ui, v, l, far) {
      const q = (l.queue || []).filter(x => x.item), x = q.find(y => y.id === ui.trip) || q[0], who = y => y.mine ? w('ui.you') : y.name || w('hub.travels'), wait = y => y.wait < 0 ? '…' : w('ui.seconds', y.wait);
      v.title = w('order.running');
      v.body = h('div', { class: 'depot' }, q.length ? h('div', { class: 'scroll' }, rows(q.map((y, i) => row({ key: y.id || 'q' + i, icon: icon(y.item, 'm'), name: y.item.name, sub: who(y), on: y === x, right: [(y.more || []).length ? '+ ' + y.more.length : '× ' + full(y.n), h('span', { class: y.active ? 'good' : '', text: wait(y) })], do: () => { ui.trip = y.id; Frame.redraw(); } })))) : none(w('hub.quiet')), bins(s, l, far, !far || l.price > 0));
      if (!x) { return; }
      v.card = [head({ icon: icon(x.item, 'l'), title: x.item.name, sub: who(x) }), (x.more || []).length ? pile([x.item].concat(x.more), { n: 9 }) : kv(w('hub.count'), full(x.n)), kv(w('hub.eta'), wait(x))];
      v.go = { label: w('hub.cancel'), off: !x.mine, do: () => send('cancel', { id: x.id }) };
    }
  };

  function status(l, far) {
    const r = l.robot, bad = l.status && l.status !== 'ok' ? 'status.' + l.status : r && r.problem && r.problem !== 'none' ? 'problem.' + r.problem : '';
    if (far && l.status === 'asleep') { return { status: l.seen ? w('away.asleep', clock(l.seen)) : w('status.asleep') }; }
    if (bad) { return { status: w(bad), bad: true }; }
    return far ? { status: w('remote.ready'), ok: true } : !r ? { status: w('status.no_data'), bad: true } : r.slow ? { status: w('robot.slow'), bad: true } : { status: w('hub.free', r.total - (r.busy || 0), r.total), ok: true };
  }

  Frame.page({
    name: 'warehouse.ui.title', art: 'mod://skyzer_beyond/kit/art/entrepot.webp', ui: { at: 'stock' }, ready: s => !!(s && s.live),
    state(s, ui, p) {
      const m = p ? p.message : s.message;
      if (m) { if (asked && m.ok) { cart = {}; } asked = false; Frame.say(m.text, !m.ok); }
    },
    view(s, ui) {
      const l = s.live, far = l.price !== undefined, q = (l.queue || []).filter(x => x.item), n = Object.keys(cart).length;
      const v = Object.assign({ at: ui.at }, status(l, far), {
        nav: [{ id: 'stock', label: w('panel.stock'), note: all(s).length ? full(all(s).length) : null }].concat(far ? [] : [{ id: 'cart', label: w('basket'), note: n || null, due: n > 0 }, { id: 'kept', label: w('basket.saved'), note: (l.kept || []).length || null }],
          [{ id: 'queue', label: w('order.running'), note: q.length || null, due: q.some(x => x.mine) }], far && l.price > 0 ? ['-', { id: 'panel', label: w('order.make'), do: () => send('panel', {}) }] : []),
        go: { label: w('ui.ask'), off: true }, // toujours là : les vraies cases ne sautent pas d'une page à l'autre
        bag: [h('div', { class: 'top' }, lab(w(far ? 'remote.leaves' : 'ui.input')), far ? null : [chip(w('hub.all'), () => send('store', {}), { tip: w('hub.all.tip') }), chip(w('hub.known'), () => send('store', { known: true }), { tip: w('hub.known.tip') })]), slots('input', 9, far ? 2 : 3), gap(), bag()]
      });
      if (far) { v.name = w('title.remote'); v.art = 'mod://skyzer_beyond/kit/art/allee.webp'; }
      PAGES[ui.at](s, ui, v, l, far);
      return v;
    },
    after(s, ui) { const x = ui.item ? null : seen(s, ui)[0]; if (x) { ui.item = x.k; } } // le choix de l'ouverture ne bouge plus quand le stock change
  });
})();
