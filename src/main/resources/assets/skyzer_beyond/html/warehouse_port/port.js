/* Importeur et Exporteur : quels objets, quand, et jusqu'à combien. Tout s'applique tout de suite. */
(function () {
  'use strict';
  const { h, find, none, lab, gap, chip, chips, field, slots } = Frame, { w } = Orders, look = Orders.memo(), timers = {};

  /* Un nombre tapé part après une courte pause, ou dès qu'on quitte le champ. */
  function number(name, action, now, hint) {
    const send = text => { clearTimeout(timers[name]); const n = parseInt(String(text).replace(/\D/g, ''), 10) || 0; if (n !== now()) { Kit.send(action, { n: n }); } };
    return field(name, { hint: hint, max: 10, start: now() ? String(now()) : '', live: text => { clearTimeout(timers[name]); timers[name] = setTimeout(() => send(text), 600); }, change: send });
  }

  Frame.page({
    art: 'mod://skyzer_beyond/kit/art/allee.webp',
    view(s, ui) {
      const l = s.live || {}, stock = s.stock || {}, linked = l.status === 'ok', fine = linked && l.state === 'ok', paused = linked && l.state === 'paused', text = w(linked ? 'port.state.' + l.state : 'status.' + l.status);
      const list = look([s.stock, ui.f.q], () => Orders.sort(Object.keys(stock).map(k => ({ k: k, item: stock[k].item, n: stock[k].n })), ui.f.q));
      const what = l.except && !l.all ? 'port.but' : l.all && !l.exporter ? 'port.everything' : l.all ? 'port.state.no_filter' : 'port.only';
      const flip = k => () => Kit.send(k, { on: !l[k] }), live = () => (Kit.state && Kit.state.live) || {};
      return {
        name: w(l.exporter ? 'port.exporter' : 'port.importer'), status: text, ok: fine, bad: !fine && !paused, title: w('port.filter'), tools: find('q', w('ui.search')),
        lead: h('div', { class: 'panel choice' }, slots('filter', 9, 1), h('span', { class: 'warm', text: w(what) }),
          h('div', { class: 'two' }, chip(w('port.all_but'), flip('except'), { on: l.except, tip: w('port.except.tip') }), chip(w('port.any_wear'), flip('wear'), { on: l.wear, tip: w('port.wear.tip') }))),
        body: list.length ? h('div', { class: 'depot' }, Orders.shelf(list, { at: ui.f.q, pick: k => Kit.send('filter', { item: k }) })) : none(linked ? w(Object.keys(stock).length ? 'ui.nothing' : 'ui.empty') : text),
        card: [h('h3', { class: 'tt', text: w('port.settings') }), gap(), lab(w('port.runs')), chips([0, 1, 2].map(i => chip(w('port.when.' + i), () => Kit.send('mode', { mode: i }), { on: i === l.mode, tip: w('port.mode.' + i) }))),
          h('div', { class: 'limits' }, l.exporter ? h('div', {}, lab(w('port.keep')), number('keep', 'keep', () => live().keep || 0, '0')) : null,
            h('div', { tip: w(l.exporter ? 'port.up_to.out' : 'port.up_to.in') }, lab(w('port.up_to')), number('most', 'up_to', () => live().upTo || 0, '∞')))],
        bag: [lab(w('port.buffer')), slots('buffer', 9, 1), gap(), Frame.bag()],
        say: fine || paused || !linked ? null : { text: text, bad: true }
      };
    }
  });
})();
