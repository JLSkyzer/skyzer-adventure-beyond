/* Chroniques : les chapitres à gauche, leur carte au milieu, la quête choisie à droite. Le serveur dit tout ce qui est permis. */
(function () {
  'use strict';
  const { h, price, icon, lab, bar, none, head, row, rows, chip } = Frame, t = (k, ...a) => Kit.t('chronicles.ui.' + k, ...a);
  const ROMAN = ['0', 'I', 'II', 'III'];
  const tx = v => !v ? '' : typeof v === 'string' ? v : v[Kit.lang] || v.en_us || v.fr_fr || '';
  const tint = c => /^#[0-9a-fA-F]{6}$/.test(c || '') ? c : null;
  const active = q => q.status === 'available' || q.status === 'in_progress';
  const over = q => q.status === 'complete' || q.status === 'cooldown';
  /* « #minecraft:oak_logs » -> « oak logs » : le serveur n'a pas de nom pour une étiquette ou un lieu. */
  const plain = id => /^#?[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(id || '') ? id.replace(/^.*[:/]/, '').replace(/_/g, ' ') : id || '';
  const part = o => o.required ? Math.min(1, (o.current || 0) / o.required) : 0;
  const send = (a, p) => () => Kit.send(a, p || {});

  /* À l'ouverture : ce qui est à toucher, sinon ce qui est commencé, sinon la suite. */
  function first(c) {
    const all = c.order.map(id => [id, c.quests[id]]).filter(x => x[1]), by = f => (all.find(x => f(x[1])) || [])[0];
    return by(q => q.claimable) || by(q => q.suggested && q.status === 'in_progress') || by(q => q.suggested) || by(active) || (all[0] || [])[0] || null;
  }

  function goal(id, o, i, spare) {
    const label = tx(o.label), done = o.current >= o.required;
    return h('div', { class: 'ob' + (done ? ' did' : ''), key: 'o' + i, tip: o.target && plain(o.target) !== o.target ? o.target : null },
      h('div', { class: 'ot' }, h('span', {}, label || [h('i', { text: t('objective.' + (o.type === 'item' && o.consume ? 'deliver' : o.type)) + ' ' }), plain(o.target)]), o.type === 'checkbox' ? null : h('b', { text: o.current + ' / ' + o.required })),
      o.type === 'checkbox' ? null : bar(part(o)), spare ? chip(spare.label, spare.do) : null);
  }

  function sheet(s, c, id, ui, v) {
    const q = c.quests[id], goals = q.objectives || [], needs = c.links.filter(l => l.to === id);
    const tags = [t(q.status), q.optional && t('optional'), q.repeatable && t('repeatable')].filter(Boolean);
    // une case à confirmer ou une livraison : la première est l'action orange, les autres gardent leur bouton
    const acts = active(q) ? goals.filter(o => o.current < o.required && (o.type === 'checkbox' || o.consume)).map(o => o.type === 'checkbox'
      ? { o: o, label: t('objective.checkbox'), do: send('objective.check', { quest: id, index: o.index }) }
      : { o: o, label: t('deliver'), note: o.current + ' / ' + o.required, do: send('objective.deliver', { quest: id, index: o.index }) }) : [];
    const main = q.claimable ? null : acts[0];
    v.cardKey = id;
    v.card = [head({ icon: icon(q.icon, 'l'), title: tx(q.title), sub: h('span', { class: over(q) ? 'good' : '', text: tags.map((x, i) => i ? x.toLowerCase() : x).join(', ') }) }), h('p', { class: 'txt lines', text: tx(q.description) }),
      goals.length ? [lab(t('objectives')), goals.map((o, i) => goal(id, o, i, acts.find(a => a.o === o && a !== main)))] : null,
      q.rewards.length ? [lab(t('rewards')), h('div', { class: 'gifts' }, q.rewards.map(r => h('div', {}, r.icon ? icon(r.icon) : null, /⟡\s*$/.test(r.text) ? price(r.text) : h('span', { text: r.text }))))] : null,
      q.status === 'locked' && needs.length ? [lab(t(needs[0].any && needs.length > 1 ? 'first_any' : 'first_all')), rows(needs.map(l => row({ key: l.from, icon: icon(c.quests[l.from].icon), name: tx(c.quests[l.from].title), right: l.done ? h('span', { class: 'good', text: '✓' }) : null, do: () => { ui.sel = l.from; Frame.redraw(); } })))] : null];
    if (q.claimable) { v.go = { label: t('claim'), do: send('quest.claim', { quest: id }) }; } else if (main) { v.go = main; }
  }

  function nav(s) {
    const list = s.chapters || [], groups = s.groups || [], c = s.chapter, out = [];
    const line = x => ({ id: x.id, icon: x.icon ? h('img', { class: 'ic', src: x.icon.icon, alt: '' }) : null, label: tx(x.title), note: x.done + '/' + x.count, tip: c && c.id === x.id ? tx(c.description) : null,
      do: () => { if (!c || c.id !== x.id) { Kit.send('chapter.open', { chapter: x.id }); } } });
    groups.forEach(g => { const mine = list.filter(x => x.group === g.id); if (mine.length) { out.push({ head: tx(g.title), color: tint(g.color) }, ...mine.map(line)); } });
    out.push(...list.filter(x => !groups.some(g => g.id === x.group)).map(line));
    return s.canEdit ? out.concat('-', { id: '@edit', label: t('edit'), do: send('editor.open') }) : out;
  }

  Frame.page({
    name: 'chronicles.ui.title', art: 'mod://skyzer_beyond/pause/img/chronicles.webp',
    ready: s => !!(s && s.chapters),
    state(s, ui) { const c = s.chapter; if (c && !c.quests[ui.sel]) { ui.sel = first(c); } },
    view(s, ui) {
      const c = s.chapter, sum = k => s.chapters.reduce((n, x) => n + x[k], 0), q = c && c.quests[ui.sel];
      const v = { at: c && c.id, status: !s.chapters.length ? '' : t('status', ROMAN[s.act] || s.act || 'I', sum('done'), sum('count')), nav: nav(s) };
      if (!c || !c.order.length) { v.title = c ? tx(c.title) : ''; v.body = none(t('empty')); return v; }
      const map = {};
      c.order.forEach(id => { const x = c.quests[id]; if (x) { map[id] = Object.assign({}, x, { title: tx(x.title), part: x.objectives.length ? x.objectives.reduce((n, o) => n + part(o), 0) / x.objectives.length : 0 }); } });
      v.over = true; v.title = tx(c.title);
      v.tools = s.unclaimed > (q && q.claimable ? 1 : 0) ? chip(t('claim_all', s.unclaimed), send('quest.claim_all')) : null;
      v.body = h('div', { class: 'cv', keep: true, key: 'map', draw: e => Carte.draw(e, { id: c.id, quests: map, order: c.order, links: c.links, sel: ui.sel, on: { pick: id => { ui.sel = id; Frame.redraw(); } } }) });
      if (q) { sheet(s, c, ui.sel, ui, v); }
      return v;
    }
  });
})();
