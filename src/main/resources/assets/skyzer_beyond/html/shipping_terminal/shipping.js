/* Terminal d'expédition : poser ce que le Comptoir rachète, puis l'envoyer. */
(function () {
  'use strict';
  const { h, price, icon, kv, none, row, rows } = Frame, t = (k, ...a) => Kit.t('messenger.terminal.' + k, ...a);
  const at = { lines: [], estimate: 0 };
  const read = () => Kit.send('state', {});

  Frame.page({
    name: 'messenger.terminal.shipping_title', art: 'mod://skyzer_beyond/kit/art/shipping_terminal.webp', obj: true, ui: { at: 'ship' },
    state(s, ui, patch) {
      if (s.lines) { at.lines = s.lines; at.estimate = s.estimate || 0; }
      if (!patch && s.message) { Frame.say(s.message.text, !s.message.ok); }
    },
    view(s, ui) {
      const st = s.status || {}, off = s.fee < 0, left = at.estimate - Math.max(0, s.fee || 0);
      const v = { at: ui.at, status: off ? t('no_link') : Kit.t('messenger.status.free', st.free || 0), ok: !off && st.free > 0, bad: off, bag: true, title: t(ui.at === 'ship' ? 'tab_ship' : 'tab_status'),
        nav: [{ id: 'ship', label: t('tab_ship'), do: () => { ui.at = 'ship'; read(); } }, Object.assign(Term.nav(st.flights, t('tab_status')), { do: () => { ui.at = 'status'; Kit.send('status', {}); } })],
        lead: Term.band(t('buffer_ship'), t('upgrades'), 2) };
      if (ui.at !== 'ship') {
        v.body = Term.flights(st.flights);
        v.card = Term.card(st, 'shipping_terminal', t('service'), s.isOwner ? Term.computer(t('computer'), s.computer, () => Kit.send('computer', { allow: !s.computer })) : null);
        return v;
      }
      v.body = at.lines.length ? rows(at.lines.map(l => row({ key: l.id, icon: icon(l.item, 'm'), name: l.name || l.item.name, sub: [l.count + ' × ', price(l.unit)], right: price(l.unit * l.count) }))) : none(t('ship_empty'), t('ship_tip'));
      v.card = [h('h3', { class: 'tt', text: t('sale') }), h('div', { class: 'gap' }), kv(t('estimate'), price(at.estimate), t('estimate_tip')), off ? null : kv(t('fee'), price(s.fee)), at.lines.length && !off ? kv(t('gain'), h('span', { class: left < 0 ? 'bad' : '' }, price(left))) : null];
      v.go = { label: off ? t('no_link') : t('ship'), note: at.lines.length && !off ? h('span', {}, '≈ ', price(at.estimate)) : null, off: off || !at.lines.length, do: () => Kit.send('ship', {}) };
      return v;
    }
  });
})();
