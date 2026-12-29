/* Échanges : avec qui échanger, et qui le demande. */
(function () {
  'use strict';
  const { face, gap, none, head, row, rows, lab, h } = Frame, t = (k, ...a) => Kit.t('exchange.trades.' + k, ...a);

  Frame.page({
    name: 'exchange.trades.title', art: 'mod://skyzer_beyond/kit/art/marche.webp', ready: s => !!(s && s.players), state: (s, ui, p) => Frame.heard(s, p),
    view(s, ui) {
      const all = s.players.slice().sort((a, b) => b.asks - a.asks), p = all.find(x => x.uuid === ui.sel) || all[0], send = (name, id) => () => Kit.send(name, { id: id });
      const v = { title: t('players'), status: t('online', all.length), body: all.length ? rows(all.map(x => row({ key: x.uuid, icon: face(x, 'm'), name: x.name, sub: x.asks ? h('span', { class: 'warm', text: t('asks') }) : x.why || null, due: x.asks, on: x === p, off: !!x.why && x !== p, do: () => { ui.sel = x.uuid; ui.say = null; Frame.redraw(); } }))) : none(t('alone')) };
      if (!p) { return v; }
      v.cardKey = p.uuid;
      v.card = [head({ icon: face(p, 'l'), title: p.name, sub: p.asks ? h('span', { class: 'warm', text: t('asks') }) : null }), gap(), lab(t('how')), h('p', { class: 'txt', text: t('how_1') }), h('p', { class: 'txt', text: t('how_2') })];
      if (p.why) { v.say = { text: p.why, bad: true }; }
      if (p.asks) { v.go = { label: t('accept'), off: !!p.why, do: send('accept', p.uuid) }; v.alts = [{ label: t('deny'), do: send('deny', p.uuid) }]; } else { v.go = { label: t('ask'), off: !!p.why, do: send('ask', p.uuid) }; }
      return v;
    }
  });
})();
