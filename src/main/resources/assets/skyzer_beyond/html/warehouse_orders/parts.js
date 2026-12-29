/* Pièces des écrans de l'Entrepôt, posées dans le cadre : grille du stock, devis, chemin de fabrication, commandes en cours.
 * Chargé après frame.js, avec parts.css. Aucune ne garde d'état : la page donne la quantité et ce qu'il faut faire d'un clic. */
window.Orders = (function () {
  'use strict';
  const { h, icon, price, kv, lab, gap, bar, head, row, rows, chip, chips, step } = Frame, w = (k, ...a) => Kit.t('warehouse.' + k, ...a);
  const LOW = 46, GAP = 4, LEAST = 44, MOST = 99999;

  // ---------------------------------------------------------------- nombres et mots
  const lang = () => Kit.lang.replace('_', '-');
  const full = n => Number(n).toLocaleString(lang());
  const plain = s => String(s).toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  const wet = item => !!item && item.id === 'skyzer_beyond:warehouse_drop'; // un fluide se compte en millièmes de seau
  const qty = (item, n) => !wet(item) ? Frame.short(n) : n < 1e6 ? (n / 1000).toLocaleString(lang(), { maximumFractionDigits: 1 }) : Frame.short(Math.floor(n / 1000));
  const said = (item, n) => wet(item) ? w('tank.buckets', qty(item, n)) : full(n);
  const time = s => '≈ ' + (s < 60 ? w('ui.seconds', Math.max(1, Math.round(s))) : Math.round(s / 60) + ' min');
  const chance = odds => Math.max(1, Math.round(odds * 100)) + ' %';
  const clock = at => new Date(at).toLocaleTimeString(lang(), { hour: '2-digit', minute: '2-digit' });
  const hex = n => '#' + ('000000' + (n || 0).toString(16)).slice(-6);

  /* Garde un calcul tant que rien de ce qui le nourrit n'a changé. */
  function memo() {
    let was = null, out;
    return (d0, make) => { const deps = d0.concat(Kit.state && Kit.state.tagged); if (!was || deps.some((d, i) => d !== was[i])) { was = deps; out = make(); } return out; };
  }
  /* « #logs » : le jeu dit quels objets sont dans un groupe de ce nom ; en attendant sa réponse, rien. */
  let askedTags = '', tagsAt = null, tagsOf = null;
  function group(q) {
    const t = Kit.state && Kit.state.tagged;
    if (q !== askedTags) { askedTags = q; if (q) { Kit.send('kit:tags', { q: q }); } }
    if (!t || t.q !== q) { return new Set(); }
    if (tagsAt !== t) { tagsAt = t; tagsOf = new Set(t.ids.split(' ')); }
    return tagsOf;
  }
  /* Tri du stock : le nom exact d'abord, puis ce qui commence pareil ; « @create » cherche dans un mod, « #logs » dans un groupe. */
  function sort(list, text, byName) {
    const q = plain((text || '').trim()), tags = q[0] === '#' ? group(q.slice(1)) : null, mod = q[0] === '@' ? q.slice(1) : tags ? '' : null, names = new Intl.Collator(lang());
    const found = [];
    list.forEach(x => {
      const name = plain(x.item.name), at = tags ? (tags.has(x.item.id) ? 0 : -1) : mod !== null ? (String(x.item.id).split(':')[0].includes(mod) ? 0 : -1) : q ? name.indexOf(q) : 0;
      if (at >= 0) { found.push([!q || mod !== null || name === q ? 0 : at === 0 ? 1 : 2, x]); }
    });
    return found.sort((a, b) => a[0] - b[0] || (byName ? names.compare(a[1].item.name, b[1].item.name) : b[1].n - a[1].n) || (a[1].k < b[1].k ? -1 : 1)).map(x => x[1]);
  }

  // ---------------------------------------------------------------- le stock
  /* Des milliers d'objets, et seulement les tuiles visibles. liste : [{ k, item, n }] ; o : { on, pick, twice, look(x) -> classes, at } */
  function shelf(list, o) { return h('div', { class: 'shelf', key: 'shelf', keep: true, draw: e => { e._list = list; e._o = o; fill(e); } }); }
  function fill(e) {
    const list = e._list, o = e._o;
    if (!e._cells) {
      e._cells = new Map(); e._in = e.appendChild(document.createElement('div'));
      e.addEventListener('scroll', () => fill(e)); new ResizeObserver(() => fill(e)).observe(e);
    }
    if (e._at !== o.at) { e._at = o.at; e.scrollTop = 0; }
    const wide = e._in.clientWidth, n = Math.max(1, Math.floor((wide + GAP) / (LEAST + GAP))), side = (wide + GAP) / n, line = LOW + GAP;
    e._in.style.height = Math.ceil(list.length / n) * line - GAP + 'px';
    const from = Math.max(0, Math.floor(e.scrollTop / line) - 1) * n, to = Math.min(list.length, (Math.ceil((e.scrollTop + e.clientHeight) / line) + 1) * n), seen = new Set();
    for (let i = from; i < to; i++) {
      const x = list[i]; let c = e._cells.get(x.k);
      seen.add(x.k);
      if (!c) { c = h('button', {}, icon(x.item), h('small', {})); e._cells.set(x.k, c); e._in.appendChild(c); }
      c._item = x.item; c._on = { click: () => o.pick(x.k), dblclick: o.twice ? () => o.twice(x.k) : undefined };
      c.className = 'cell ' + (x.k === o.on ? 'on ' : '') + (o.look ? o.look(x) : '');
      c.lastChild.textContent = x.n ? qty(x.item, x.n) : '+';
      c.style.cssText = 'width:' + (side - GAP) + 'px;transform:translate(' + i % n * side + 'px,' + Math.floor(i / n) * line + 'px)';
    }
    e._cells.forEach((c, k) => { if (!seen.has(k)) { c.remove(); e._cells.delete(k); } });
  }

  // ---------------------------------------------------------------- devis et chemin
  const line = (item, right, cls, tip) => h('div', { class: 'need', item: tip ? null : item, tip: tip }, icon(item), h('span', { class: 'l', text: item.name }), h('b', { class: cls || '' }, right));
  const counts = (n, set, list) => chips(list.map(x => chip(x[0], () => set(x[1]), { on: n === x[1], off: x[1] < 1, tip: x[2] })));
  const runs = (q, n) => Math.ceil(n / (q.each * (q.odds || 1)) - 1e-9);

  /* Devis d'une carte : combien, ce qu'il faut et ce qu'on a, la machine, la durée. */
  function quote(q, n, set) {
    const r = Math.max(1, runs(q, n)), all = x => (x.once || 0) + x.n * r, most = Math.min(MOST, Math.floor(q.can * q.each * (q.odds || 1) + 1e-6));
    return [step(n, set, { min: 1, max: MOST, by: q.each }), counts(n, set, [[full(q.each), q.each], [full(q.each * 16), q.each * 16], [w('order.max'), most, w('order.max.tip')]]), gap(),
      lab(w('order.needs')), q.needs.map(x => line(x.item, qty(x.item, x.have) + ' / ' + qty(x.item, all(x)), x.have >= all(x) ? 'good' : 'bad')),
      gap(), h('div', { class: 'need', item: q.machine }, icon(q.machine), h('span', { class: 'l', text: q.machine.name }), h('b', { class: q.places ? '' : 'bad', text: '× ' + q.places })),
      q.ticks >= 0 ? kv(w('order.time'), time(q.ticks * r / 20)) : null, q.odds < 1 ? h('p', { class: 'sub', text: w('order.tries', chance(q.odds), full(r)) }) : null];
  }
  const can = x => !!x && (x.state === 'ok' || x.state === 'missing' || x.state === 'asleep');
  /* L'objet voulu : ce qui manque, ce qui sera pris, les étapes. x : state.wish[0], ou rien tant que le serveur cherche. */
  function wish(x, n, set) {
    const some = (title, list, cls) => (list || []).length ? [lab(title), list.map(y => line(y.item, qty(y.item, y.n), cls)), gap()] : null;
    const unit = x && wet(x.item) ? 1000 : 1; // un fluide se demande par seaux
    return [step(n, set, { min: 1, max: MOST, by: unit }), counts(n, set, (unit > 1 ? [1, 4, 16, 64] : [1, 16, 64, 256]).map(v => [String(v), v * unit])), gap(),
      !can(x) ? h('p', { class: x && x.state !== 'searching' ? 'bad' : 'sub', text: w('wish.' + (x ? x.state : 'searching')) }) : null,
      x && (x.lack || []).length ? [lab(w('order.place')), x.lack.map(m => line(m, null)), gap()] : null,
      can(x) ? [some(w('order.missing'), x.missing, 'bad'), some(w('order.taken'), x.taken),
        x.steps.length ? [lab(w('order.steps')), x.steps.map(s => h('div', { class: 'need', item: s.item }, icon(s.machine), h('i', { class: 'to' }), icon(s.item), h('span', { class: 'l', text: s.item.name }),
          s.odds < 1 ? h('span', { class: 'sub', text: chance(s.odds), tip: w('order.tries', chance(s.odds), full(s.runs)) }) : null, h('b', { text: (s.odds < 1 ? '≈ ' : '') + qty(s.item, s.n) }))), gap()] : null,
        x.ticks > 0 ? kv(w('order.time'), time(x.ticks / 20)) : null, x.offer && x.offer.why ? h('p', { class: 'sub', text: x.offer.why }) : null] : null];
  }
  /* Les deux actions d'un chemin : lancer, et acheter ce qui manque. Rien ne part tant que le serveur n'a pas compté la même quantité. */
  function wishActs(x, n, send) {
    const ready = can(x) && x.n === n, cost = ready && x.offer && !x.offer.why ? x.offer.total : -1;
    return { go: { label: w(!can(x) || x.state === 'ok' ? 'order.make' : x.state === 'missing' ? 'wish.wait' : 'wish.asleep'), note: x ? qty(x.item, n) : null, off: !ready, do: () => send('make', {}) },
      alts: cost >= 0 ? [{ label: [w('order.buy'), ' ', price(cost)], sure: true, do: () => send('buy', { total: cost }) }] : null };
  }

  // ---------------------------------------------------------------- commandes en cours
  const why = o => o.paused ? 'paused' : o.cause === 'none' ? '' : o.cause;
  const by = o => o.auto ? w('order.auto') : w('order.by', o.mine ? w('ui.you') : o.name);
  const done = o => wet(o.item) ? qty(o.item, o.made) + ' / ' + qty(o.item, o.n) : full(o.made) + ' / ' + full(o.n);
  function list(orders, sel, pick) {
    return rows(orders.map(o => row({ key: o.id, icon: icon(o.item, 'm'), name: o.item.name, sub: why(o) ? h('span', { class: o.alarm ? 'bad' : 'warm', text: w('cause.' + why(o)) }) : by(o), part: o.made / o.n, partCls: o.alarm ? 'bad' : why(o) ? 'gold' : '',
      right: [(o.missing || []).slice(0, 3).map(m => icon(m)), h('span', { text: done(o) })], on: o.id === sel, do: () => pick(o.id) })));
  }
  /* Fiche d'une commande ; first : une autre passe avant elle. star : réglage « favori » de la page, s'il y en a un. */
  function card(o, first, star) {
    const stop = o.ending ? null : { label: w('order.stop'), bad: true, sure: true, do: () => Kit.send('stop', { id: o.id }) }, free = !o.ending && o.cause !== 'asleep';
    const hold = on => () => Kit.send('pause', { id: o.id, on: on });
    return {
      card: [head({ icon: icon(o.item, 'l'), title: o.item.name, sub: by(o) }), h('div', { class: 'made' }, h('b', { text: done(o) }), o.odds < 1 ? h('span', { class: 'sub', text: chance(o.odds) }) : null), bar(o.made / o.n, o.alarm ? 'bad' : why(o) ? 'gold' : ''), gap(),
        why(o) ? h('p', { class: o.alarm ? 'bad' : 'warm', text: w('cause.' + why(o)) }) : null, (o.missing || []).map(m => line(m, null)),
        o.places ? h('div', { class: 'need', item: o.machine }, icon(o.machine), h('span', { class: 'l', text: o.machine.name }), h('b', { text: '× ' + o.places })) : null,
        (o.steps || []).length ? [gap(), lab(w('order.steps')), o.steps.map(s => line(s.item, qty(s.item, s.made) + ' / ' + qty(s.item, s.n), s.on ? 'good' : ''))] : null, star ? [gap(), star] : null],
      alts: [free && !o.paused ? { label: w('order.hold'), do: hold(true) } : null, stop],
      go: !free ? null : o.paused ? { label: w('order.resume'), do: hold(false) } : o.alarm ? { label: w('order.retry'), do: () => Kit.send('retry', { id: o.id }) } : first ? { label: w('order.first'), do: () => Kit.send('first', { id: o.id }) } : null
    };
  }

  return { w, full, plain, wet, qty, said, chance, clock, hex, memo, sort, shelf, line, quote, wish, wishActs, can, rows: list, card };
})();
