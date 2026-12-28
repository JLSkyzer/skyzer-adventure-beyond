/* Terminal d'enregistrement : les puces liées à cet Entrepôt, leur nom, leur couleur. Une puce coupée n'ouvre plus rien. */
(function () {
  'use strict';
  const { h, lab, gap, none, head, row, rows, field } = Frame, w = (k, ...a) => Kit.t('warehouse.' + k, ...a);
  const COLORS = ['#ff7a45', '#fbbf24', '#34d399', '#38bdf8', '#6366f1', '#a855f7', '#f472b6', '#e5e7eb'];
  const chip = (c, big) => h('i', { class: 'puce' + (big ? ' big' : ''), style: { '--tint': COLORS[c.color] } }, h('i', {}));

  Frame.page({
    name: 'warehouse.registrar.title', art: 'mod://skyzer_beyond/kit/art/entrepot.webp', ui: {}, ready: s => !!(s && s.chips),
    state(s, ui, p) {
      const m = p ? p.message : s.message, ids = s.chips.map(c => c.id);
      if (ui.ids && ids.length > ui.ids.length) { ui.on = ids.find(i => !ui.ids.includes(i)); delete ui.f.name; } // la puce qu'on vient de lier : à nommer
      ui.ids = ids;
      if (m) { Frame.say(m.text, !m.ok); }
    },
    view(s, ui) {
      const c = s.chips.find(x => x.id === ui.on) || s.chips[0], fine = !s.status || s.status === 'ok', called = x => x.name || w('chip.unnamed');
      const v = { status: w(fine ? 'status.ok' : 'registrar.off'), ok: fine, bad: !fine, title: w('registrar.chips'), go: { label: w('chip.link'), note: '× ' + (s.blank || 0), off: !s.blank, tip: s.blank ? null : w('chip.none'), do: () => Kit.send('link', {}) } };
      if (!fine) { v.lead = h('p', { class: 'bad', text: w('status.' + s.status) }); }
      v.body = s.chips.length ? rows(s.chips.map(x => row({ key: x.id, icon: chip(x), name: called(x), on: x === c, do: () => { ui.on = x.id; delete ui.f.name; Frame.redraw(); } }))) : none(w('registrar.none'), w('registrar.none.how'));
      if (c) {
        v.cardKey = c.id;
        v.card = [head({ icon: chip(c, true), title: called(c) }), lab(w('chip.name')), field('name', { start: c.name, hint: w('chip.unnamed'), max: 24, change: t => { if (t !== c.name) { Kit.send('name', { id: c.id, name: t }); } } }), gap(),
          lab(w('registrar.color')), h('div', { class: 'pal' }, COLORS.map((x, i) => h('button', { class: i === c.color ? 'on' : '', style: { background: x }, on: { click: () => Kit.send('color', { id: c.id, color: i }) } })))];
        v.alts = [{ label: w('registrar.cut'), bad: true, sure: true, tip: w('registrar.cut.tip'), do: () => Kit.send('revoke', { id: c.id }) }];
      }
      return v;
    }
  });
})();
