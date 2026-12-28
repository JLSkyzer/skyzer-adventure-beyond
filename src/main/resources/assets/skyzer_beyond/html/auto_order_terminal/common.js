/* Les deux terminaux automatiques : brouillon des réglages, état de la machine, faces, page des Messagers.
 * Les réglages s'enregistrent d'un coup : appliqués un à un, ils pourraient lancer un achat à moitié réglé. */
(function () {
  'use strict';
  const { h, price, kv, lab, step, bar } = Frame, t = (k, ...a) => Kit.t('messenger.auto.' + k, ...a);
  const STATUS = 'messenger.auto.status.', FACE = 'messenger.auto.face.', BLOCK = 'mod://skyzer_beyond/icon/skyzer_beyond/', MAX = 1000000;
  const BAD = /no_energy|insufficient_funds|no_comptoir|output_blocked|order_refused|queue_full|computer_disabled|below_cost|daily_limit|too_large|unreadable_output|suspended/;
  const a = { draft: null, saved: '', owner: false };

  window.Auto = {
    get draft() { return a.draft; },
    set: part => { Object.assign(a.draft, part); Frame.redraw(); },
    state(s) {
      if (s.balance !== undefined) { a.owner = !!s.isOwner; }
      if (s.settings) { a.draft = JSON.parse(JSON.stringify(s.settings)); a.saved = JSON.stringify(s.settings); }
      if (s.message) { Frame.say(s.message.text, !s.message.ok); }
    },
    head: s => ({ status: Kit.t(STATUS + (s.status || 'idle')), bad: BAD.test(s.status), ok: /in_flight|queued/.test(s.status) }),
    threshold: () => [lab(t('threshold')), step(a.draft.threshold, n => Auto.set({ threshold: n }), { max: MAX, by: 16, min: 1 })],
    /* Face reliée et pilotage : en bas de la fiche, sur les deux terminaux. */
    ends: (block, field, label) => [lab(t(label)), Catalog.compass(a.draft[field], f => Auto.set({ [field]: f }), f => Kit.t(FACE + f), { icon: BLOCK + block }), Term.computer(t('computer'), a.draft.allowComputer, a.owner ? () => Auto.set({ allowComputer: !a.draft.allowComputer }) : null)],
    /* Suspendu : enregistrer relance, même sans rien changer. */
    save(s, pack) {
      const stuck = s.status === 'suspended', dirty = JSON.stringify(a.draft) !== a.saved;
      return { label: t(stuck && !dirty ? 'resume' : dirty ? 'save' : 'up_to_date'), off: !dirty && !stuck, do: () => Kit.send('settings_save', Object.assign(pack(a.draft), { threshold: a.draft.threshold, allowComputer: !!a.draft.allowComputer })) };
    },
    /* Cases, voyages, énergie. */
    service(s, v, block, buffer) {
      v.title = t('tab_status'); v.bag = true; v.lead = Term.band(t(buffer), t('upgrades'), 1); v.body = Term.flights(s.flights);
      v.card = Term.card(s, block, t('machine'), h('div', { class: 'power', tip: t('energy', s.energy, s.capacity) }, kv(t('power'), Frame.short(s.energy || 0) + ' / ' + Frame.short(s.capacity || 0) + ' FE'), bar(s.capacity > 0 ? s.energy / s.capacity : 0, s.status === 'no_energy' ? 'bad' : '')),
        s.pending > 0 ? kv(t('orders_due'), String(s.pending)) : null, s.lastSale > 0 ? kv(t('sold_last'), price(s.lastSale)) : null);
    }
  };
})();
