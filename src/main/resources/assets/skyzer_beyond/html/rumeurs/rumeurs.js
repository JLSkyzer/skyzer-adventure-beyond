/* Tableau des rumeurs : des billets épinglés ; certains cachent un indice à acheter. */
(function () {
  'use strict';
  const { h, price, gap, none } = Frame, t = (k, ...a) => Kit.t('spawn.rumeurs.' + k, ...a);
  /* Un cap en degrés (0 = nord) se montre sur une rose des vents. */
  function rose(text) {
    const m = /(\d{1,3})\s*°/.exec(text); if (!m) { return null; }
    return h('svg', { class: 'rose', viewBox: '0 0 120 120' }, h('circle', { cx: 60, cy: 60, r: 46 }), Array.from({ length: 24 }, (_, i) => h('line', { x1: 60, y1: 14, x2: 60, y2: i % 6 ? 18 : 23, transform: 'rotate(' + i * 15 + ' 60 60)' })),
      h('text', { x: 60, y: 10, text: t('north') }), h('path', { d: 'M60 22 68 62 60 56 52 62Z', transform: 'rotate(' + +m[1] % 360 + ' 60 60)' }));
  }

  Frame.page({
    name: 'spawn.rumeurs.title', art: 'mod://skyzer_beyond/kit/art/taverne.webp', state: (s, ui, p) => Frame.heard(s, p),
    view(s, ui) {
      const all = s.rumors || [], r = all.find(x => x.index === ui.sel) || all.find(x => x.hasPrecise && !x.precise) || all.find(x => x.precise) || all[0];
      if (!r) { return { title: t('board'), body: none(t('empty')) }; }
      const v = {
        title: t('board'), cardKey: r.index,
        body: h('div', { class: 'grid', style: { '--n': 2 } }, all.map(x => h('button', { key: x.index, class: 'tile note' + (x === r ? ' on' : ''), on: { click: () => { ui.sel = x.index; ui.say = null; Frame.redraw(); } } }, h('span', { text: x.text }),
          x.precise ? h('small', { class: 'good', text: t('known') }) : x.hasPrecise ? h('small', { class: 'warm', text: t('hidden') }) : null))),
        card: [h('p', { class: 'txt', text: r.text }), gap(), r.precise ? [rose(r.precise), h('p', { class: 'found', text: r.precise })] : null]
      };
      if (r.hasPrecise && !r.precise) { const poor = s.balance < r.cost; if (poor) { v.say = { text: t('not_enough_money'), bad: true }; } v.go = { label: t('buy'), note: price(r.cost), off: poor, do: () => Kit.send('buy', { index: r.index }) }; }
      return v;
    }
  });
})();
