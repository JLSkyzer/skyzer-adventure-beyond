/* Ce que les quatre terminaux ont en commun : la bande des cases, les voyages des Messagers, l'état du service. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, none, row, rows, slots, flag, head } = Frame, PHASE = 'messenger.phase.', KIND = 'messenger.status.', SHOWN = 4, BLOCK = 'mod://skyzer_beyond/icon/skyzer_beyond/';
  const t = (k, ...a) => Kit.t('messenger.status.' + k, ...a);
  const moving = f => f.phase === 'outbound' || f.phase === 'return';

  /* Le tampon à gauche, les améliorations à droite : au même endroit partout. */
  const band = (buffer, upgrades, lines) => h('div', { class: 'band' }, h('div', {}, lab(buffer), slots('buffer', 9, lines)), h('div', {}, lab(upgrades), slots('upgrades', 4, 1)));

  function flights(list) {
    if (!list || !list.length) { return none(t('none')); }
    return rows(list.map(f => {
      const c = f.cargo || [], more = c.length - 1 - SHOWN;
      return row({ key: f.id, icon: icon(c[0], 'm'), name: Kit.t(PHASE + f.phase), sub: moving(f) ? t('near', f.where, f.seconds) : Kit.t(KIND + f.kind) + (f.order ? ' ' + f.order : ''), part: moving(f) ? f.progress / 1000 : undefined, partCls: 'warm',
        due: f.phase === 'awaiting_pickup', right: c.length > 1 ? [c.slice(1, 1 + SHOWN).map(i => icon(i)), more > 0 ? '+ ' + more : null] : null });
    }));
  }
  /* La fiche des Messagers : libres, en file, port ; puis ce que la page ajoute. */
  const card = (s, block, title, ...more) => [head({ icon: h('img', { class: 'ic l', src: BLOCK + block, alt: '' }), title: title }),
    kv(t('idle'), String(s.free || 0)), kv(t('waiting'), String(s.queue || 0)), s.fee >= 0 ? kv(t('fee'), price(s.fee)) : null, more];
  const nav = (list, label) => ({ id: 'status', label: label, note: (list || []).length || null, due: (list || []).some(f => f.phase === 'awaiting_pickup') });

  window.Term = { band: band, flights: flights, card: card, nav: nav,
    /* Pilotage par ordinateur : le propriétaire seul le règle, le serveur revérifie. */
    computer: (label, on, fn) => h('div', { class: 'last' }, flag(label, on, fn)),
    /* Les réglages du propriétaire : ordinateur, et partage s'il a un Équipage. */
    owner: s => !s.isOwner ? null : h('div', { class: 'last' }, s.inCrew || s.shared ? flag(Kit.t('messenger.terminal.share'), s.shared, () => Kit.send('share', { allow: !s.shared }), Kit.t('messenger.terminal.share_tip')) : null,
      flag(Kit.t('messenger.terminal.computer'), s.computer, () => Kit.send('computer', { allow: !s.computer }))) };
})();
