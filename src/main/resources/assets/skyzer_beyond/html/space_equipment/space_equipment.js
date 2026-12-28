/* Équipement spatial : ce qu'il faut pour respirer dehors, et ce qui manque. */
(function () {
  'use strict';
  const { h, kv, lab, bar, head, chip, chips, slots } = Frame;
  const t = (k, ...a) => Kit.t('space.equipment.' + k, ...a);
  const names = keys => h('div', { class: 'names' }, keys.map(k => h('span', { text: t('part.' + k) })));
  const mark = (ok, yes, no) => h('span', { class: ok ? 'good' : 'bad', text: ok ? yes : no });
  const tank = (label, n, cap) => h('div', { class: 'tank' }, h('span', { text: label }), h('span', { class: 'lab0', text: cap > 0 ? n + ' / ' + cap : '-' }), bar(cap > 0 ? n / cap : 0, 'sky'));

  Frame.page({
    name: 'space.equipment.title', art: 'mod://skyzer_beyond/kit/art/lune.webp',
    view(s) {
      const lack = s.missing || [], look = s.appearance || 'SUIT', cold = s.cold || 0;
      return {
        status: t(s.breathing ? 'breathing' : 'no_breathing'), ok: s.breathing, bad: !s.breathing, title: t('worn'), bag: true,
        body: h('div', { class: 'worn' },
          h('div', { class: 'panel', tip: t('help.suit') }, lab(t('part.suit')), h('div', { class: 'set' }, slots('suit', 1, 4), names(['head', 'chest', 'legs', 'feet']))),
          h('div', { class: 'panel' }, lab(t('part.air')), h('div', { class: 'set' }, slots('mask', 1, 2), names(['mask', 'harness']))),
          h('div', { class: 'panel', tip: t('help.fill') }, lab(t('tanks')), slots('tanks', 2, 1), tank(t('tank_a'), s.tankA, s.capA), tank(t('tank_b'), s.tankB, s.capB)),
          h('div', { class: 'panel', tip: t('help.move') }, lab(t('modules')), slots('modules', 3, 1),
            kv(t('cold'), h('span', { class: cold > 1 ? 'good' : cold ? 'warm' : 'bad', text: t('cold_level.' + cold) })), kv(t('hot'), mark(s.heat, t('safe'), t('exposed'))),
            s.propulsor >= 0 ? kv(t('fuel'), s.propulsor + ' %') : null)),
        card: [head({ title: t(s.breathing ? 'breathing' : 'no_breathing'), sub: t('duration', Math.floor((s.seconds || 0) / 60)) }),
          ['suit', 'mask', 'harness', 'tank'].map(k => kv(t('part.' + (k === 'tank' ? 'oxygen' : k)), mark(!lack.includes(k), t('here'), t('lacks')))),
          lab(t('look')), chips(['SUIT', 'ARMOR'].map(a => chip(t('look.' + a), () => { if (a !== look) { Kit.send('toggle_appearance', {}); } }, { on: a === look })))]
      };
    }
  });
})();
