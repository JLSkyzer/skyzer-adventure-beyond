/* Station de craft : dessiner une recette de grille avec le stock, puis en commander autant qu'on veut. */
(function () {
  'use strict';
  const { h, icon, find, head, none, slots } = Frame, { w } = Orders, look = Orders.memo();
  /* La fiche est courte à côté du sac : ce qui manque passe devant. */
  const lackFirst = (q, n) => Object.assign({}, q, { needs: q.needs.slice().sort((a, b) => (a.have >= a.n * n / q.each) - (b.have >= b.n * n / q.each)) });

  Frame.page({
    name: 'warehouse.title.craft', art: 'mod://skyzer_beyond/kit/art/atelier.webp', ui: { at: 'make' },
    state(s, ui, patch) {
      if (patch && patch.filled) { ui.at = 'make'; } // recette posée depuis JEI
      if (patch && patch.message) { Frame.say(patch.message.text, !patch.message.ok); }
    },
    view(s, ui) {
      const live = s.live || {}, orders = s.orders || [], bad = live.status !== 'ok', stock = s.stock || {}, alarm = orders.some(o => o.alarm);
      const v = {
        at: ui.at, status: w('status.' + live.status), ok: !bad, bad: bad, say: bad && ui.at !== 'make' ? { text: w('status.' + live.status), bad: true } : null,
        nav: [{ id: 'make', label: w('order.make') }, { id: 'orders', label: w('order.running'), note: orders.length || null, due: alarm }]
      };
      if (ui.at === 'orders') {
        const o = orders.find(x => x.id === ui.order) || orders[0];
        v.title = w('order.running');
        v.body = o ? Orders.rows(orders, o.id, id => { ui.order = id; Frame.say(''); }) : none(w('order.nothing'));
        return o ? Object.assign(v, { cardKey: o.id }, Orders.card(o, orders[0] !== o)) : v;
      }
      const q = (s.quote || [])[0], same = q && q.item.name + q.each + q.needs.map(n => n.item.name + n.n), n = q ? ui.for === same ? ui.n : q.each : 0;
      const list = look([s.stock, ui.f.q], () => Orders.sort(Object.keys(stock).map(k => ({ k: k, item: stock[k].item, n: stock[k].n })), ui.f.q)), brush = stock[live.brush];
      v.title = w('order.make'); v.tools = find('q', w('ui.search')); v.bag = true;
      v.lead = h('div', { class: 'panel' }, h('div', { class: 'flow draw' }, slots('grid', 3, 3), h('i', { class: 'arr' }), h('div', { class: 'made1', item: q && q.item }, q ? icon(q.item, 'l') : null, q && q.each > 1 ? h('span', { class: 'ct', text: String(q.each) }) : null)),
        h('div', { class: 'hint' }, brush ? [icon(brush.item), h('span', { class: 'warm', text: w('order.place_it') })] : q ? null : h('span', { text: w('order.pick') })));
      v.body = list.length ? h('div', { class: 'depot' }, Orders.shelf(list, { on: live.brush, at: ui.f.q, pick: k => Kit.send('pick', { item: k }) })) : none(bad ? w('status.' + live.status) : w(Object.keys(stock).length ? 'ui.nothing' : 'ui.empty'));
      v.card = q ? [head({ icon: icon(q.item, 'm'), title: q.item.name }), Orders.quote(lackFirst(q, n), n, x => { ui.for = same; ui.n = x; Frame.redraw(); })] : none(w('order.draw'), w('order.jei'));
      v.alts = [{ label: w('order.clear'), do: () => Kit.send('clear', {}) }];
      v.go = { label: w('order.make'), note: q ? Orders.full(n) : null, off: !q || !n || !q.places, do: () => Kit.send('order', { count: n }) };
      return v;
    }
  });
})();
