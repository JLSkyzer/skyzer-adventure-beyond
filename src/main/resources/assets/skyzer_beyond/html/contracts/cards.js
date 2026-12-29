/* Contrats : liste, fiche et comptes à rebours, communs au tableau des Contrats et à la Plaque d'Ordre.
 * La page ne demande que ce que le serveur permet ; il revérifie tout. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, bar, none, head, row, rows } = Frame, t = (k, ...a) => Kit.t('contracts.ui.' + k, ...a);
  const ORDERS = { seve: { bar: '', heart: 'seve_heart', art: 'jardins' }, engrenage: { bar: 'warm', heart: 'gear_heart', art: 'atelier' }, etoiles: { bar: 'sky', heart: 'stellar_heart', art: 'observatoire' } };
  let received = 0, seen = 0;

  const orderName = id => { const key = 'order.' + id; return Kit.t(key); };
  const look = id => ORDERS[id] || ORDERS.seve;
  const heart = (id, size) => icon({ icon: 'mod://skyzer_beyond/icon/skyzer_beyond/' + look(id).heart }, size);
  /* Une récompense : le texte du serveur, son montant dessiné par le cadre. */
  const reward = text => /\u27e1\s*$/.test(text) ? price(text) : text;
  const ready = c => !c.completed && (c.deliverable > 0 || c.warehouse > 0);
  const ofPeriod = (s, period) => (s.order || []).map(id => (s.contracts || {})[id]).filter(c => c && (!period || c.period === period));

  /* Le temps restant se compte à partir de l'heure du serveur, pas de celle du poste. */
  function left(s, at) {
    const min = Math.max(0, Math.ceil((at - s.now - (Date.now() - received)) / 60000)), d = Math.floor(min / 1440), hrs = Math.floor(min / 60) % 24;
    return d > 0 ? t('duration_dh', d, hrs) : t('duration_hm', hrs, min % 60);
  }
  const renewed = (s, period) => t('new_in', left(s, period === 'weekly' ? s.weeklyReset : s.dailyReset));

  /* À chaque état : l'heure du serveur, et sa réponse à la dernière demande. */
  function receive(s, ui, patch) {
    if (!patch) { received = Date.now(); }
    const n = s.notice;
    if (n && n.seq !== seen) { seen = n.seq; Frame.say(Kit.t(n.key), !n.good); }
  }

  function line(c, on, pick, one, mark) {
    return row({
      key: c.id, icon: icon(c.icon, 'm'), name: c.label, sub: [one ? Kit.t('contracts.ui.difficulty.' + c.difficulty) : orderName(c.order), c.boss ? t('boss') : null, c.category || null].filter(Boolean).join(', '), part: c.progress / Math.max(1, c.required), partCls: look(c.order).bar, on: on,
      right: [h('div', { style: { minWidth: '64px' } }, h('div', { class: c.completed ? 'good' : '', text: c.completed ? t('done') : c.progress + ' / ' + c.required }), (c.rewards || []).length ? h('div', {}, reward(c.rewards[0])) : null), mark ? h('i', { class: ready(c) ? 'due' : '', style: { width: '7px' } }) : null], do: pick
    });
  }

  /* Ce qui compte et où aller. */
  const how = c => c.how ? [h('div', { class: 'how' }, icon(c.howIcon, 's'), h('p', { class: 'sub', text: c.how })), c.where ? kv(t('where'), c.where) : null] : null;

  /* Le Contrat choisi, sinon celui qui a pris sa place, sinon le plus pressant. */
  const chosen = (list, ui) => list.find(c => c.id === ui.sel) || (ui.sel && list[ui.slot]) || list.find(ready) || list.find(c => !c.completed) || list[0];

  /* Liste et fiche ; sections = [{ title, list }] ; one : tous du même Ordre, inutile de le répéter. */
  function board(s, ui, v, sections, one) {
    const list = sections.reduce((a, x) => a.concat(x.list), []), c = chosen(list, ui), mark = list.some(ready);
    if (!c) { v.body = none(t('none')); return; }
    const pick = x => { ui.sel = x.id; ui.slot = list.indexOf(x); Frame.redraw(); };
    v.body = sections.filter(x => x.list.length).map(x => [x.title ? lab(x.title) : null, rows(x.list.map(k => line(k, k === c, () => pick(k), one, mark)))]);
    const send = action => () => { pick(c); Kit.send(action, { contract: c.id }); }, cost = s.reroll ? s.reroll.price : 0;
    v.cardKey = c.id;
    v.card = [head({ icon: icon(c.icon, 'l'), title: c.label, sub: orderName(c.order) }), how(c),
      kv(t('progress'), h('span', { class: c.completed ? 'good' : '', text: c.completed ? t('done') : c.progress + ' / ' + c.required })), kv(t('level'), Kit.t('contracts.ui.difficulty.' + c.difficulty) + (c.boss ? ', ' + t('boss') : '')),
      c.coming > 0 && !c.completed ? kv(t('porter'), h('span', { class: 'good', text: t('warehouse.coming', c.coming) })) : null,
      lab(t('rewards')), (c.rewards || []).map(r => h('div', { class: 'kv' }, h('span', { class: 'warm' }, reward(r))))];
    if (c.completed) { return; }
    if (c.type === 'delivery') { v.card.push(gap(), Frame.seek(c.icon)); }
    const give = c.deliverable > 0 ? { label: t('deliver', c.deliverable), do: send('deliver') } : null, porter = c.warehouse > 0 ? { label: t('by_porter', c.warehouse), tip: t('by_porter_tip'), do: send('warehouse') } : null;
    v.go = give || (porter && Object.assign(porter, { label: t('from_warehouse', c.warehouse) })) || (c.type === 'delivery' ? { label: t('nothing_to_give'), off: true } : null);
    v.alts = [give && porter, c.canReroll && { label: cost > 0 ? [t('change') + ' ', price(cost)] : t('change_free'), tip: t('change_tip'), sure: true, do: send('reroll') }];
  }

  /* Où l'on en est avec un Ordre. */
  function standing(id, r) {
    return [kv(t('rank'), r.tierName || t('no_rank')), kv(t('points'), String(r.reputation)), r.next > 0 ? kv(t('to_next'), String(r.next - r.reputation)) : null, bar(part(r), look(id).bar)];
  }
  const part = r => r.next > 0 ? (r.reputation - r.floor) / Math.max(1, r.next - r.floor) : 1;

  setInterval(() => { if (Kit.state) { Frame.redraw(); } }, 30000);
  Kit.onInit(() => Kit.send('init', {})); // la page s'ouvre avant ses Contrats : les demander
  window.Contracts = { how: how, ORDERS: ORDERS, t: t, orderName: orderName, look: look, heart: heart, ofPeriod: ofPeriod, ready: ready, renewed: renewed, receive: receive, board: board, standing: standing, part: part };
})();
