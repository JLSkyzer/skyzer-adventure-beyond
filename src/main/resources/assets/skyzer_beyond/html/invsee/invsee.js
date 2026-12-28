/* Inventaire d'un joueur, vu par l'équipe. Sans le droit de modifier, le serveur refuse tout geste. */
(function () {
  'use strict';
  const { h, face, bar, lab, slots, grid, tile, icon } = Frame;
  const t = (k, ...a) => Kit.t('essentials.invsee.' + k, ...a);
  const body = () => h('svg', { viewBox: '0 0 48 48', width: 66, height: 66, fill: '#22304a', stroke: '#b9c3d6', 'stroke-width': 2 }, h('path', { d: 'M17 3h14v13H17zM17 16h14v15H17zM10 16h7v15h-7zM31 16h7v15h-7zM17 31h7v14h-7zM24 31h7v14h-7z' }));
  const stat = (label, n, cls) => h('div', { class: 'stat' }, h('div', { class: 'kv' }, h('span', {}, label), h('span', { text: n + ' / 20' })), bar(n / 20, cls));

  Frame.page({
    view: s => ({
      name: s.name || '', art: s.avatar ? face(s.avatar, 'l') : body(), status: t(s.absent ? 'absent' : s.modify ? 'edit' : 'readonly'), ok: !!s.modify, title: t('target'),
      body: h('div', { class: 'panel flow worn' }, slots('target_main', 9, 4), h('div', {}, slots('target_armor', 1, 4), h('div', { class: 'hot' }), slots('target_offhand', 1, 1))),
      card: [h('h3', { class: 'tt', text: s.name || '' }), stat(t('health'), s.health || 0, 'bad'), stat(t('food'), s.food || 0, 'gold'), ...((s.worn || []).length ? [lab(t('worn')), grid(4, s.worn.map((i, at) => tile({ key: at, icon: icon(i), item: i })))] : [])],
      bag: [lab(t('mine')), slots('inventory', 9, 4)]
    })
  });
})();
