/* Terminal de dépôt : ce que l'Entrepôt a fabriqué attend ici, et ce qui arrive encore. */
(function () {
  'use strict';
  const { h, none, slots } = Frame, { w } = Orders;

  Frame.page({
    name: 'warehouse.title.output', art: 'mod://skyzer_beyond/kit/art/entrepot.webp',
    view(s, ui) {
      const live = s.live || {}, orders = s.orders || [], bad = live.status !== 'ok', o = orders.find(x => x.id === ui.order) || orders[0];
      const v = {
        status: w('status.' + live.status), ok: !bad, bad: bad, say: bad ? { text: w('status.' + live.status), bad: true } : null, title: w('output.made'), bag: true,
        lead: [h('div', { class: 'panel flow' }, slots('output', 9, 3)), h('div', { class: 'lab next', text: w('order.running') })],
        body: o ? Orders.rows(orders, o.id, id => { ui.order = id; Frame.redraw(); }) : none(w('order.nothing'))
      };
      return o ? Object.assign(v, { cardKey: o.id }, Orders.card(o, orders[0] !== o)) : v;
    }
  });
})();
