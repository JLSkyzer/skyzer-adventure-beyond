/* Corbeille : ce qu'on y laisse est détruit à la fermeture. */
(function () {
  'use strict';
  const { h, slots, gap } = Frame;
  const t = (k, ...a) => Kit.t('essentials.trash.' + k, ...a);
  const bin = () => h('svg', { viewBox: '0 0 48 48', width: 66, height: 66, fill: 'none', stroke: '#b9c3d6', 'stroke-width': 2.6 },
    h('path', { d: 'M12 15h24l-2.4 27H14.4zM8 15h32M18 15V8h12v7' }), h('path', { stroke: '#ff7a45', d: 'M19.5 21l1 15M28.5 21l-1 15M24 21v15' }));

  Frame.page({
    name: 'essentials.trash.title',
    view: () => ({
      art: bin(), status: t('status'), title: t('drop'), bag: true,
      body: [h('div', { class: 'panel flow' }, slots('trash', 9, 3)), gap(), h('div', { class: 'warm', text: t('hint') })],
      card: [h('h3', { class: 'tt', text: t('title') }), h('p', { class: 'sub', text: t('lost') })],
      go: { label: t('empty'), sure: true, do: () => Kit.send('kit:close', {}) }
    })
  });
})();
