/* Importeur et Exporteur : quels objets, quand, et jusqu'à combien. Tout s'applique tout de suite. */
(function () {
  'use strict';
  const { h, icon, find, none, lab, gap, chip, chips, field, slots } = Frame, { w } = Orders, look = Orders.memo(), timers = {};
  let finding = 0;

  /* Un nombre tapé part après une courte pause, ou dès qu'on quitte le champ. */
  function number(name, action, now, hint) {
    const send = text => { clearTimeout(timers[name]); const n = parseInt(String(text).replace(/\D/g, ''), 10) || 0; if (n !== now()) { Kit.send(action, { n: n }); } };
    return field(name, { hint: hint, max: 10, start: now() ? String(now()) : '', live: text => { clearTimeout(timers[name]); timers[name] = setTimeout(() => send(text), 600); }, change: send });
  }

  /* Le stock, puis tout ce qui porte ce nom dans le jeu : on règle un port avant d'avoir l'objet. */
  function items(s, text) {
    const all = Object.keys(s.stock || {}).map(k => ({ k: k, item: s.stock[k].item, n: s.stock[k].n }));
    if ((text || '').trim()) { (s.found || []).forEach(f => { if (!s.stock || !s.stock[f.token]) { all.push({ k: f.token, item: f.item, n: 0 }); } }); }
    return Orders.sort(all, text);
  }
  const search = text => { clearTimeout(finding); finding = setTimeout(() => Kit.send('search', { item: text.trim() }), 250); };
  const short = tag => '#' + tag.replace(/^(forge|minecraft):/, '');

  /* Une case peut valoir pour toute une famille d'objets : sous chaque case, son signe ; un clic ouvre les choix. */
  function ways(l, ui) {
    const all = l.slots || [], at = all[ui.slot] && all[ui.slot].item ? ui.slot : -1, x = all[at];
    if (!all.some(y => y.item)) { return null; }
    const set = how => () => { Kit.send('how', { slot: at, how: how }); }, one = (how, label, tip) => chip(label, set(how), { on: x.how === how, tip: tip });
    return [h('div', { class: 'signs' }, all.map((y, i) => y.item ? h('button', { key: 's' + i, class: (i === at ? 'on ' : '') + (y.how ? 'loose' : ''), tip: w('port.how.' + (y.how ? { '=': 'any', '#': 'tag', '@': 'mod' }[y.how[0]] : 'exact')), on: { click: () => { ui.slot = i === at ? -1 : i; Frame.redraw(); } } }, h('span', { text: y.how ? y.how[0] === '=' ? '≈' : y.how[0] : '=' })) : h('i', { key: 's' + i }))),
      x ? h('div', { class: 'how' }, h('span', { class: 'who' }, icon(x.item), h('span', { class: 'l', text: x.item.name })), h('div', { class: 'opts' }, one('', w('port.how.exact'), w('port.how.exact.tip')), one('=', w('port.how.any'), w('port.how.any.tip')), one('@' + x.mod, '@' + x.mod, w('port.how.mod')), (x.tags || []).map(t => one('#' + t, short(t), w('port.how.tag'))))) : null];
  }

  Frame.page({
    art: 'mod://skyzer_beyond/kit/art/allee.webp',
    view(s, ui) {
      const l = s.live || {}, stock = s.stock || {}, linked = l.status === 'ok', fine = linked && l.state === 'ok', paused = linked && l.state === 'paused', text = w(linked ? 'port.state.' + l.state : 'status.' + l.status);
      const list = look([s.stock, s.found, ui.f.q], () => items(s, ui.f.q));
      const what = l.except && !l.all ? 'port.but' : l.all && !l.exporter ? 'port.everything' : l.all ? 'port.state.no_filter' : 'port.only';
      const flip = k => () => Kit.send(k, { on: !l[k] }), live = () => (Kit.state && Kit.state.live) || {};
      return {
        name: w(l.exporter ? 'port.exporter' : 'port.importer'), status: text, ok: fine, bad: !fine && !paused, title: w('port.filter'), tools: find('q', w('ui.search'), search),
        lead: h('div', { class: 'panel choice' }, slots('filter', 9, 1), h('span', { class: 'warm', text: w(what) }), ways(l, ui),
          h('div', { class: 'two' }, chip(w('port.all_but'), flip('except'), { on: l.except, tip: w('port.except.tip') }), chip(w('port.any_wear'), flip('wear'), { on: l.wear, tip: w('port.wear.tip') }))),
        body: list.length ? h('div', { class: 'depot' }, Orders.shelf(list, { at: ui.f.q, pick: k => Kit.send('filter', { item: k }) })) : none(linked ? w(Object.keys(stock).length || ui.f.q ? 'ui.nothing' : 'ui.empty') : text, linked && !ui.f.q ? w('port.find') : null),
        card: [h('h3', { class: 'tt', text: w('port.settings') }), gap(), lab(w('port.runs')), chips([0, 1, 2].map(i => chip(w('port.when.' + i), () => Kit.send('mode', { mode: i }), { on: i === l.mode, tip: w('port.mode.' + i) }))),
          h('div', { class: 'limits' }, l.exporter ? h('div', {}, lab(w('port.keep')), number('keep', 'keep', () => live().keep || 0, '0')) : null,
            h('div', { tip: w(l.exporter ? 'port.up_to.out' : 'port.up_to.in') }, lab(w('port.up_to')), number('most', 'up_to', () => live().upTo || 0, '∞')))],
        bag: [lab(w('port.buffer')), slots('buffer', 9, 1), gap(), Frame.bag()],
        say: fine || paused || !linked ? null : { text: text, bad: true }
      };
    }
  });
})();
