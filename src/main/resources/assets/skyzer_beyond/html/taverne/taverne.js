/* Taverne : un plat ou une boisson, ses effets, combien. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, none, head, grid, tile, step } = Frame, t = (k, ...a) => Kit.t('spawn.taverne.' + k, ...a), MAX = 16;
  const name = e => (e.name && (e.name[Kit.lang] || e.name.en_us || e.name.fr_fr)) || e.id, roman = n => ['', '', ' II', ' III', ' IV', ' V'][n] || (n > 1 ? ' ' + n : '');
  const time = s => Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0');

  Frame.page({
    name: 'spawn.taverne.title', art: 'mod://skyzer_beyond/kit/art/taverne.webp', ui: { n: 1 },
    view(s, ui) {
      const all = s.entries || [], e = all.find(x => x.id === ui.sel) || all[0];
      if (!e) { return { title: t('menu'), body: none(t('empty')) }; }
      const shelf = kind => { const l = all.filter(x => (x.kind === 'drink') === (kind === 'drinks')); return l.length ? [lab(t(kind)), grid(3, l.map(x => tile({ key: x.id, icon: icon(x.icon, 'l'), name: name(x), note: price(x.priceCents), on: x === e, do: () => { ui.sel = x.id; ui.n = 1; Frame.redraw(); } })))] : null; };
      return {
        title: t('menu'), body: [shelf('meals'), shelf('drinks')], cardKey: e.id,
        card: [head({ icon: icon(e.icon, 'l'), title: name(e), sub: t(e.kind === 'drink' ? 'drink' : 'meal') }), (e.effects || []).map(x => kv(x.name + roman(x.level), time(x.seconds))), gap(), lab(t('count')), step(ui.n, n => { ui.n = n; Frame.redraw(); }, { max: MAX })],
        go: { label: t('buy'), note: price(e.priceCents * ui.n), do: () => Kit.send('buy', { id: e.id, count: ui.n }) }
      };
    }
  });
})();
