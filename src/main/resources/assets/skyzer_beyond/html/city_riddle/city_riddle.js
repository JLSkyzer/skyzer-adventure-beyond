/* Énigmes de la Cité : le jeu reste visible, la fiche pose la question. La page n'a jamais la réponse, le serveur juge. */
(function () {
  'use strict';
  const { h, t, chip, field } = Frame, ART = { palace: 'palais', market: 'marche', workshop: 'atelier', observatory: 'observatoire', gardens: 'jardins' };
  const art = s => 'mod://skyzer_beyond/kit/art/' + (ART[s.quarterId] || 'palais') + '.webp';
  let was = null;

  Frame.page({
    name: 'city.riddle.answer', ui: { picked: [] },
    ready: s => !!(s && s.question),
    state(s, ui) {
      if (was && was.question === s.question && was.left === s.attemptsLeft) { return; }
      const again = was && was.question === s.question && s.attemptsLeft < was.left;
      was = { question: s.question, left: s.attemptsLeft };
      ui.picked = []; ui.f.answer = ''; ui.say = again ? { text: t('city.riddle.wrong'), bad: true } : null;
    },
    view(s, ui) {
      const order = s.kind === 'sequence', v = { live: '', name: s.quarter, art: art(s), status: t('city.riddle.attempts', s.attemptsLeft), bad: s.attemptsLeft <= 1 };
      v.card = [h('p', { class: 'ask', text: s.question.replace(/ ([?!:;»])/g, '\u00a0$1') })];
      if (order) {
        const p = ui.picked, full = p.length >= s.length;
        v.card.push(h('div', { class: 'seq' }, Array.from({ length: s.length }, (_, i) => h('div', { class: 'stp' + (i < p.length ? ' on' : i === p.length ? ' now' : '') }, h('b', { text: i + 1 }), h('span', { text: i < p.length ? s.choices[p[i]] : '' })))),
          h('div', { class: 'opts' }, (s.choices || []).map((name, i) => chip(name, () => { p.push(i); Frame.redraw(); }, { off: full, key: 'c' + i }))));
        v.alts = [{ label: t('city.riddle.clear'), off: !p.length, do: () => { ui.picked = []; Frame.redraw(); } }];
        v.go = { label: t('city.riddle.answer'), off: !full, do: () => Kit.send('answer', { sequence: p.slice() }) };
      } else {
        v.card.push(field('answer', { hint: t('city.riddle.hint') }));
        v.go = { label: t('city.riddle.answer'), off: !(ui.f.answer || '').trim(), do: () => Kit.send('answer', { text: ui.f.answer }) };
      }
      return v;
    },
    /* On peut écrire tout de suite. */
    after() { const e = document.querySelector('.card .inp'); if (e && document.activeElement === document.body) { e.focus(); } }
  });
})();
