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
  const fold = v => String(v || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  const until = {}; // fin de chaque délai, à l'heure de ce poste
  const count = n => n < 10000 ? n : Frame.short(n);

  function span(ms) {
    const m = Math.max(1, Math.ceil(ms / 60000)), hrs = Math.floor(m / 60);
    return hrs >= 24 ? t('time_d', Math.floor(hrs / 24), hrs % 24) : hrs ? t('time_h', hrs, m % 60) : t('time_m', m);
  }
  /* Va à une quête, dans son chapitre s'il le faut. */
  function visit(s, ui, id) {
    const x = (s.index || {})[id];
    if (!x) { return; }
    ui.f.find = ''; ui.only = null;
    if (s.chapter && s.chapter.quests[id]) { ui.sel = id; } else { ui.want = id; Kit.send('chapter.open', { chapter: x.chapter }); }
    Frame.redraw();
  }
  const link = (s, ui) => (kind, id) => { if (kind === 'quest') { visit(s, ui, id); } else { Kit.send('kit:wiki', { page: id }); } };

  /* À l'ouverture : ce qui est à toucher, sinon ce qui est commencé, sinon la suite. */
  function first(c) {
    const all = c.order.map(id => [id, c.quests[id]]).filter(x => x[1]), by = f => (all.find(x => f(x[1])) || [])[0];
    return by(q => q.claimable) || by(q => q.suggested && q.status === 'in_progress') || by(q => q.suggested) || by(active) || (all[0] || [])[0] || null;
  }

  function goal(id, o, i, spare, asked) {
    const label = tx(o.label), done = o.current >= o.required;
    const verb = o.type === 'event' ? null : h('i', { text: t('objective.' + (o.type === 'item' && o.consume ? 'deliver' : o.type)) + ' ' });
    return h('div', { class: 'ob' + (done ? ' did' : ''), key: 'o' + i, tip: o.target && plain(o.target) !== o.target ? o.target : null },
      h('div', { class: 'ot' }, o.icon ? h('button', { class: 'oi', tip: t('recipe'), on: { click: () => Kit.send('kit:recipe', { icon: o.icon.icon }) } }, icon(o.icon)) : null,
        h('span', {}, label || [verb, plain(o.target)]), o.type === 'checkbox' ? null : h('b', { text: count(o.current) + ' / ' + count(o.required) })),
      o.type === 'checkbox' ? null : bar(part(o)), asked ? h('p', { class: 'warm' }, t('special')) : null, spare ? chip(spare.label, spare.do) : null, o.type === 'item' && !done ? Frame.seek(o.icon) : null);
  }

  /* Une récompense : ce qu'elle est, et son contenu en bulle si le sort décide. */
  const words = lot => lot.texts.join(' + ');
  const gift = r => h('div', { tip: r.lots ? r.lots.map(l => (r.choice ? '' : Frame.num(l.chance) + ' %  ') + words(l)).join('\n') : null }, r.icon ? icon(r.icon) : null, /⟡\s*$/.test(r.text) ? price(r.text) : h('span', { text: r.text }));

  function sheet(s, c, id, ui, v) {
    const q = c.quests[id], goals = q.objectives || [], needs = q.needs || [], asked = o => !!ui.ask && ui.ask.quest === id && ui.ask.index === o.index;
    const wait = q.status === 'cooldown' && until[id] ? until[id].at - Date.now() : 0;
    const tags = [wait > 0 ? t('back_in', span(wait)) : t(q.status), q.optional && t('optional'), q.repeatable && t('repeatable')].filter(Boolean);
    // une case à confirmer ou une livraison : la première est l'action orange, les autres gardent leur bouton
    const acts = active(q) ? goals.filter(o => o.current < o.required && (o.type === 'checkbox' || o.consume)).map(o => o.type === 'checkbox'
      ? { o: o, label: t('objective.checkbox'), do: send('objective.check', { quest: id, index: o.index }) }
      : asked(o) ? { o: o, label: t('deliver_anyway'), do: () => { ui.ask = null; Kit.send('objective.deliver', { quest: id, index: o.index, special: true }); Frame.redraw(); } }
        : { o: o, label: t('deliver'), note: o.current + ' / ' + o.required, do: send('objective.deliver', { quest: id, index: o.index }) }) : [];
    const main = q.claimable ? null : acts[0];
    const choices = q.claimable ? q.rewards.filter(r => r.choice) : [], picks = ui.picks && ui.picks.id === id ? ui.picks.at : [];
    const need = q.need >= needs.length ? t('first_all') : q.need === 1 ? t('first_any') : t('first_count', q.need);
    v.cardKey = id;
    v.card = [head({ icon: icon(q.icon, 'l'), title: tx(q.title), sub: h('span', { class: over(q) ? 'good' : '', text: tags.map((x, i) => i ? x.toLowerCase() : x).join(', ') }) }), Riche(tx(q.description), link(s, ui)),
      goals.length ? [lab(t('objectives')), goals.map((o, i) => goal(id, o, i, acts.find(a => a.o === o && a !== main), asked(o)))] : null,
      q.rewards.length > choices.length ? [lab(t('rewards')), h('div', { class: 'gifts' }, q.rewards.filter(r => !choices.includes(r)).map(gift))] : null,
      choices.map((r, n) => [lab(t('choose')), rows((r.lots || []).map((l, i) => row({ key: n + '-' + i, on: picks[n] === i, icon: icon(l.icon), name: words(l), do: () => { const at = picks.slice(); at[n] = i; ui.picks = { id: id, at: at }; Frame.redraw(); } })))]),
      q.status === 'locked' && needs.length ? [lab(need), rows(needs.map((l, i) => row({ key: l.id || 'h' + i, icon: icon(l.icon), name: l.id ? tx(l.title) : h('span', { class: 'sub', text: t('hidden_need') }), sub: l.id && l.chapter !== c.id ? tx(l.in) : null,
        right: l.done ? h('span', { class: 'good', text: '✓' }) : null, do: l.id ? () => visit(s, ui, l.id) : null })))] : null];
    if (active(q)) { const on = s.followed === id; v.alts = [{ label: t(on ? 'unfollow' : 'follow'), on: on, tip: t('follow_tip'), do: send('quest.follow', on ? {} : { quest: id }) }]; }
    if (q.claimable) { v.go = { label: t('claim'), off: choices.some((r, n) => picks[n] === undefined), do: send('quest.claim', { quest: id, picks: picks }) }; } else if (main) { v.go = main; }
  }

  function nav(s, ui) {
    const list = s.chapters || [], groups = s.groups || [], c = s.chapter, out = [];
    const line = x => ({ id: x.id, icon: x.icon ? h('img', { class: 'ic', src: x.icon.icon, alt: '' }) : null, label: tx(x.title), note: x.done + '/' + x.count, due: x.claim > 0, tip: c && c.id === x.id ? tx(c.description) : null,
      do: () => { ui.f.find = ''; ui.only = null; if (!c || c.id !== x.id) { Kit.send('chapter.open', { chapter: x.id }); } } });
    groups.forEach(g => { const mine = list.filter(x => x.group === g.id); if (mine.length) { out.push({ head: tx(g.title), color: tint(g.color) }, ...mine.map(line)); } });
    out.push(...list.filter(x => !groups.some(g => g.id === x.group)).map(line));
    return s.canEdit ? out.concat('-', { id: '@edit', label: t('edit'), do: send('editor.open') }) : out;
  }

  /* Chercher dans tout le livre, ou n'en garder que ce qui est à faire ou à réclamer. */
  function found(s, ui) {
    const w = fold(ui.f.find).split(/\s+/).filter(Boolean), chapters = s.chapters || [], where = id => { const x = chapters.find(y => y.id === id); return x ? tx(x.title) : ''; };
    return Object.keys(s.index || {}).filter(id => { const x = s.index[id], text = fold(tx(x.title) + ' ' + where(x.chapter)); return (!ui.only || (ui.only === 'todo' ? active(x) : x.claimable)) && w.every(y => text.includes(y)); })
      .sort((a, b) => chapters.findIndex(y => y.id === s.index[a].chapter) - chapters.findIndex(y => y.id === s.index[b].chapter))
      .map(id => row({ key: id, name: tx(s.index[id].title), sub: where(s.index[id].chapter), due: s.index[id].claimable, right: h('span', { class: over(s.index[id]) ? 'good' : 'sub', text: t(s.index[id].status) }), do: () => visit(s, ui, id) }));
  }
  const only = (ui, k, label, off) => chip(label, () => { ui.only = ui.only === k ? null : k; Frame.redraw(); }, { on: ui.only === k, off: off && ui.only !== k });

  Frame.page({
    name: 'chronicles.ui.title', art: 'mod://skyzer_beyond/pause/img/chronicles.webp',
    ready: s => !!(s && s.chapters),
    state(s, ui, patch) {
      const c = s.chapter;
      if ((patch || s).ask) { ui.ask = s.ask; }
      Object.entries((c || {}).quests || {}).forEach(([id, q]) => { if (!q.left) { delete until[id]; } else if (!until[id] || until[id].left !== q.left) { until[id] = { left: q.left, at: Date.now() + q.left }; } });
      if (c && ui.want && c.quests[ui.want]) { ui.sel = ui.want; ui.want = null; }
      if (c && !c.quests[ui.sel]) { ui.sel = first(c); }
    },
    view(s, ui) {
      const c = s.chapter, sum = k => s.chapters.reduce((n, x) => n + x[k], 0), q = c && c.quests[ui.sel];
      const v = { at: c && c.id, status: !s.chapters.length ? '' : t('status', ROMAN[s.act] || s.act || 'I', sum('done'), sum('count')), nav: nav(s, ui) };
      const tools = [Frame.find('find', t('search')), only(ui, 'todo', t('todo')), only(ui, 'claim', s.unclaimed ? t('to_claim') + ' (' + s.unclaimed + ')' : t('to_claim'), !s.unclaimed)];
      if (ui.only || (ui.f.find || '').trim()) {
        const list = found(s, ui);
        v.title = ui.only ? t(ui.only === 'todo' ? 'todo' : 'to_claim') : t('title'); v.bodyKey = 'found'; v.at = null;
        v.tools = [ui.only === 'claim' && s.unclaimed ? chip(t('claim_all', s.unclaimed), send('quest.claim_all')) : null, tools]; v.body = list.length ? rows(list) : none(t('nothing')); return v;
      }
      if (!c || !c.order.length) { v.title = c ? tx(c.title) : ''; v.body = none(t('empty')); return v; }
      const map = {};
      c.order.forEach(id => { const x = c.quests[id]; if (x) { map[id] = Object.assign({}, x, { title: tx(x.title), part: x.objectives.length ? x.objectives.reduce((n, o) => n + part(o), 0) / x.objectives.length : 0 }); } });
      v.over = true; v.title = tx(c.title);
      v.tools = tools;
      v.body = h('div', { class: 'cv', keep: true, key: 'map', draw: e => Carte.draw(e, { id: c.id, quests: map, order: c.order, links: c.links, sel: ui.sel, on: { pick: id => { ui.sel = id; Frame.redraw(); } } }) });
      if (q) { sheet(s, c, ui.sel, ui, v); }
      return v;
    }
  });
  setInterval(() => { if (Object.keys(until).length) { Frame.redraw(); } }, 15000); // les délais défilent
})();
