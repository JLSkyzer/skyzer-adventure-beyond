/* Réglages du mod côté client : tout s'applique tout de suite, le jeu reste visible. */
(function () {
  'use strict';
  const { h, lab, chip, flag, rows, step } = Frame, t = k => Kit.t('web.settings.' + k);
  const set = (s, value) => Kit.send('settings.set', { id: s.id, value: value });

  /* Une valeur : en pour cent, retour à la valeur d'origine quand on s'en est écarté. */
  function amount(s) {
    const pc = v => Math.round(v * 100), put = v => set(s, Math.min(s.max, Math.max(s.min, v / 100)));
    return [lab(s.label), h('div', { class: 'line', key: s.id }, h('div', { style: { flex: '1' } }, step(pc(s.value), put, { min: pc(s.min), max: pc(s.max), by: pc(s.step), show: pc(s.value) + ' %' })),
      chip('↺', () => Kit.send('settings.reset', { id: s.id }), { off: s.value === s.def, tip: t('reset') }))];
  }

  Frame.page({
    name: 'web.settings.name', art: 'mod://skyzer_beyond/kit/art/observatoire.webp', ready: s => !!(s && s.settings),
    view(s) {
      const bools = s.settings.filter(x => x.kind === 'bool'), others = s.settings.filter(x => x.kind !== 'bool');
      return { status: t('live'), live: '', card: [h('h3', { class: 'tt', text: t('card') }), Frame.gap(), others.map(amount), others.length ? Frame.gap() : null, rows(bools.map(x => flag(x.label, x.value, () => set(x, !x.value))))] };
    }
  });
})();
