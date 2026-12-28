/* Automate : écrire des cartes de recette, puis fabriquer avec. */
(function () {
  'use strict';
  const { h, icon, find, head, none, lab, row, tile, chip, chips, slots } = Frame, { w } = Orders, look = Orders.memo();
  const CARD = 'mod://skyzer_beyond/warehouse_automation/card.png', SMART = '*';
  let looking = 0, asking = 0, sureTimer = 0;

  const send = (a, p) => () => Kit.send(a, p || {});
  /* Le stock ; pour la carte intelligente, une recherche regarde tous les objets du jeu. */
  function items(s, text, smart) {
    const all = Object.keys(s.stock || {}).map(k => ({ k: k, item: s.stock[k].item, n: s.stock[k].n }));
    if (smart && (text || '').trim()) { (s.found || []).forEach(f => { if (!s.stock || !s.stock[f.token]) { all.push({ k: f.token, item: f.item, n: 0 }); } }); }
    return Orders.sort(all, text);
  }
  function choose(ui, id) { ui.card = id; ui.erase = false; ui.n = ui.want = null; clearTimeout(asking); Kit.send('choose', { id: id }); }

  const VIEWS = {
    write(s, live, ui, v) {
      const smart = live.machine === SMART, table = !live.machine, all = s.machines || [], m = all.find(x => x.id === (live.machine || '')) || all[0], blank = live.blank || 0;
      const list = look([s.stock, s.found, ui.f.q, smart], () => items(s, ui.f.q, smart)), brush = !smart && s.stock && s.stock[live.brush];
      const made = h('div', { class: 'made1', item: live.result }, live.result ? icon(live.result, 'l') : null, live.resultCount > 1 ? h('span', { class: 'ct', text: String(live.resultCount) }) : null);
      v.title = w('card.new'); v.bag = true;
      v.tools = find('q', w('ui.search'), text => { if (smart) { clearTimeout(looking); looking = setTimeout(() => Kit.send('search', { item: text.trim() }), 250); } });
      v.lead = h('div', { class: 'panel' }, h('div', { class: 'flow draw' + (smart ? ' smart' : '') }, smart ? icon(m && m.item, 'l') : slots('in', 3, 3),
        smart ? h('i', { class: 'arr' }) : h('div', { class: 'by' }, m ? icon(m.item, 'm') : null, h('i', { class: 'arr' }), live.odds < 1 ? h('small', { class: 'warm', text: Orders.chance(live.odds) }) : null), smart || table ? made : slots('out', 3, 3)),
        h('div', { class: 'hint' }, brush ? [icon(brush.item), h('span', { class: 'warm', text: w('order.place_it') })] : live.wet ? h('span', { class: 'l', text: live.wet }) : live.ready ? null : h('span', { text: w(smart ? 'card.goal' : 'order.pick') })));
      v.body = list.length ? h('div', { class: 'depot' }, Orders.shelf(list, { on: smart ? null : live.brush, at: (ui.f.q || '') + smart, pick: k => Kit.send('pick', { item: k }) }))
        : none(live.status !== 'ok' ? w('status.' + live.status) : w(Object.keys(s.stock || {}).length || smart && ui.f.q ? 'ui.nothing' : 'ui.empty'));
      v.card = [m ? head({ icon: icon(m.item, 'l'), title: smart ? w('card.auto') : m.item.name, sub: w(smart ? 'card.smart' : 'card.from_jei') }) : null,
        lab(w('card.blank_n')), row({ icon: h('img', { class: 'ic', src: CARD, alt: '' }), name: '× ' + blank, sub: blank ? null : h('span', { class: 'bad', text: w('card.bring') }), right: blank ? w('card.take') : null, tip: blank ? w('card.blanks') : null, do: blank ? send('blank') : null }),
        h('div', { class: 'picks makers' }, all.map(x => h('button', { class: 'pick' + (x === m ? ' on' : ''), key: x.id, item: x.id === SMART ? null : x.item, tip: x.id === SMART ? w('card.smart') : null, on: { click: () => {
          Kit.send('machine', { id: x.id });
          if (x.id === SMART) { requestAnimationFrame(() => document.querySelector('.inp.find').focus()); } else if (x.id) { Kit.send('recipes', { id: x.id, show: x.show }); }
        } } }, icon(x.item, 'm'))))];
      v.alts = [{ label: w('order.clear'), do: send('clear') }];
      v.go = { label: w('card.write'), off: !live.ready || !blank, do: send('write') };
    },

    cards(s, live, ui, v) {
      const cards = s.cards || [], c = cards.find(x => x.id === ui.card), mine = z => z.item.name === c.item.name, q = c && (s.quote || []).find(mine), x = c && (s.wish || []).find(mine);
      v.title = w('card.cards');
      v.body = cards.length ? h('div', { class: 'grid cards' }, cards.map(k => tile({ key: k.id, item: k.item, on: k === c, due: k.flagged, icon: [icon(k.item, 'm'), h('span', { class: 'on1' }, icon(k.machine))], name: k.item.name, do: () => { choose(ui, k.id); Frame.say(''); } }))) : none(w('card.nothing'));
      if (!c) { return; }
      v.cardKey = c.id;
      const erase = () => {
        clearTimeout(sureTimer);
        if (ui.erase) { ui.erase = false; Kit.send('erase', { id: c.id }); } else { ui.erase = true; sureTimer = setTimeout(() => { ui.erase = false; Frame.redraw(); }, 4000); }
        Frame.redraw();
      };
      const top = [head({ icon: icon(c.item, 'l'), title: c.item.name, sub: c.smart ? w('card.auto') : c.machine.name }), c.flagged ? h('p', { class: 'bad flagged', text: w('card.flagged') }) : null];
      v.bag = [lab(w('card.this')), chips(chip(w('card.copy'), () => { Kit.send('copy', { id: c.id }); ui.at = 'write'; Frame.redraw(); }, { tip: w('card.copy.tip') }), chip(w('card.take'), send('take', { id: c.id }), { tip: w('card.take.tip') }), chip(w(ui.erase ? 'chip.sure' : 'card.erase'), erase, { bad: true, tip: w('card.erase.tip') }))];
      if (c.smart) {
        const n = ui.want || (x ? x.n : 1);
        const acts = Orders.wishActs(x, n, Kit.send);
        v.card = [top, Orders.wish(x, n, k => { ui.want = k; clearTimeout(asking); if (x) { asking = setTimeout(() => Kit.send('wish', { item: x.token, count: k }), 250); } Frame.redraw(); })];
        v.go = acts.go; v.alts = acts.alts;
        return;
      }
      const n = ui.n || (q ? q.each : 1);
      v.card = [top, q ? Orders.quote(q, n, k => { ui.n = k; Frame.redraw(); }) : null];
      v.go = { label: w('order.make'), note: q ? Orders.full(n) : null, off: !q || !q.places, do: () => Kit.send('order', { count: n }) };
    },

    orders(s, live, ui, v) {
      const orders = s.orders || [], o = orders.find(x => x.id === ui.order) || orders[0];
      v.title = w('order.running');
      v.body = o ? Orders.rows(orders, o.id, id => { ui.order = id; Frame.say(''); }) : none(w('order.nothing'));
      if (o) { Object.assign(v, { cardKey: o.id }, Orders.card(o, orders[0] !== o)); }
    }
  };

  Frame.page({
    name: 'warehouse.title.automation', art: 'mod://skyzer_beyond/kit/art/chaine.webp',
    state(s, ui, patch) {
      const cards = s.cards || [];
      if (!ui.at) { ui.at = cards.length ? 'cards' : 'write'; }
      // une carte est toujours ouverte : la première, ou la voisine de celle qui vient de partir
      if (!cards.some(c => c.id === ui.card) && (cards.length || ui.card)) { choose(ui, cards.length ? cards[0].id : ''); }
      if (patch && patch.filled) { ui.at = 'write'; } // recette posée depuis JEI
      if (patch && patch.message) { Frame.say(patch.message.text, !patch.message.ok); }
    },
    view(s, ui) {
      const live = s.live || {}, bad = live.status !== 'ok', orders = s.orders || [], cards = s.cards || [];
      const v = {
        at: ui.at, status: w('status.' + live.status), ok: !bad, bad: bad, say: bad && ui.at !== 'write' ? { text: w('status.' + live.status), bad: true } : null,
        nav: [{ id: 'cards', label: w('card.cards'), note: cards.length || null, due: cards.some(c => c.flagged) }, { id: 'write', label: w('card.new') }, { id: 'orders', label: w('order.running'), note: orders.length || null, due: orders.some(o => o.alarm) }]
      };
      VIEWS[ui.at](s, live, ui, v);
      return v;
    }
  });
})();
