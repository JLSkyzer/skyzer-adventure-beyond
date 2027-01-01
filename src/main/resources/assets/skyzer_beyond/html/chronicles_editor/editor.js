/* Éditeur des Chroniques (staff) : la même carte que le livre, et la fiche devient un formulaire. La page prépare un brouillon, le serveur revalide et écrit tout. */
(function () {
  'use strict';
  const { h, icon, lab, gap, none, row, rows, chip, grid, tile } = Frame, F = Forms, { t, tx } = F;
  const ROMAN = ['–', 'I', 'II', 'III'], copy = v => JSON.parse(JSON.stringify(v));
  const verb = type => F.named('chronicles.ui.objective.' + type, type), prize = type => F.named('chronicles.editor.reward.' + type, type);
  let sel = { kind: 'chapter', id: '' }, draft = null, origin = '', saving = false, was = null, timer = 0;
  // ui.at : chapitre, ou @groups, @tables, @broken ; ui.sec : volet ouvert ; ui.open : ligne ouverte ; ui.kinds : choix d'un type ; ui.mode : place ou link ; ui.pick : choix d'un objet

  // ---------------------------------------------------------------- brouillon
  function stored(s, kind, id) { return kind === 'quest' ? (s.quests || {})[id] || null : ((kind === 'chapter' ? s.chapters : kind === 'group' ? s.groups : s.tables) || []).find(x => x.id === id) || null; }
  function load(s, force) {
    if (draft && draft.isNew && !saving) { return; }
    const now = stored(s, sel.kind, sel.id);
    if (!now) { if (!(draft && draft.isNew)) { draft = null; origin = ''; } return; }
    const clean = copy(now);
    delete clean.iconStack; delete clean.example; delete clean.count;
    const mark = JSON.stringify(clean);
    if (!force && mark === origin) { return; }
    // après notre propre enregistrement, la version du serveur fait foi (il complète les identifiants)
    draft = !force && !saving && draft && origin ? F.merge(JSON.parse(origin), draft, clean) : clean;
    if (saving) { Frame.say(t('saved')); F.reset(); }
    saving = false; origin = mark; F.scope = sel.kind + sel.id;
  }
  function choose(ui, kind, id) {
    if (kind !== sel.kind || !ui.sec) { ui.sec = 'texts'; }
    sel = { kind: kind, id: id }; draft = null; origin = ''; saving = false; ui.open = ui.kinds = ui.mode = ui.pick = ui.say = null; F.reset(); load(Kit.state, true);
  }
  function begin(ui, kind, value) { choose(ui, kind, null); draft = Object.assign(value, { isNew: true }); sel.id = value.id; F.scope = kind + '@new'; }
  const dirty = () => !!draft && (draft.isNew || JSON.stringify(draft) !== origin);
  const fresh = (prefix, list) => { let n = 1; while ((list || []).some(x => x.id === prefix + n)) { n++; } return prefix + n; };

  // ---------------------------------------------------------------- choisir un objet
  function search(query, page) { clearTimeout(timer); timer = setTimeout(() => Kit.send('items.search', { query: query, page: page }), page || !query ? 0 : 150); }
  function pickItem(ui, set) { return () => { ui.pick = { q: '', set: set }; search('', 0); Frame.redraw(); }; }
  function chosen(ui, id, nbt) { const p = ui.pick; ui.pick = null; if (p) { F.reset(); p.set(id, nbt); } Frame.redraw(); }
  const withTag = (obj, prop) => (id, nbt) => { obj[prop] = id; if (nbt) { obj.nbt = nbt; } else { delete obj.nbt; } };
  function picker(s, ui, v) {
    const r = s.search || { items: [], page: 0, pages: 1 }, p = ui.pick;
    v.title = t('pick_item'); v.bodyKey = 'pick';
    v.tools = Frame.pager(r.page, r.pages, n => search(p.q, n));
    v.lead = h('div', { class: 'line' }, h('input', { class: 'inp', key: 'query', maxlength: 64, placeholder: t('search'), spellcheck: 'false', value: p.q, on: { input: (e, el) => { p.q = el.value; search(p.q, 0); Frame.redraw(); } } }),
      chip(t('from_hand'), () => Kit.send('items.from_hand', {})), chip(t('cancel'), () => { ui.pick = null; Frame.redraw(); }));
    v.body = r.items.length ? grid(8, r.items.map(x => tile({ key: x.id, icon: icon(x.icon), do: () => chosen(ui, x.id, '') }))) : none(Kit.t('web.kit.empty'));
  }

  // ---------------------------------------------------------------- objectifs
  const START = { item: { item: 'minecraft:oak_log', count: 1 }, craft: { item: 'minecraft:oak_log', count: 1 }, kill: { entity: 'minecraft:zombie', count: 1 }, place: { block: 'minecraft:stone', count: 1 }, break: { block: 'minecraft:stone', count: 1 },
    visit_biome: { biome: 'minecraft:plains' }, visit_dimension: { dimension: 'minecraft:the_nether' }, visit_structure: { structure: 'minecraft:stronghold' }, advancement: { advancement: 'minecraft:story/mine_stone' }, xp_level: { level: 5 },
    event: { event: 'borne_used', count: 1 }, fluid: { fluid: 'minecraft:water', amount: 1000 }, energy: { amount: 10000 }, zone: { dimension: 'minecraft:overworld', x: 0, y: 64, z: 0, radius: 8 }, stat: { stat: 'minecraft:jump', value: 100 } };
  const TARGET = { item: ['item', 'tag'], craft: ['item', 'tag'], kill: ['entity', 'entity_tag'], place: ['block', 'block_tag'], break: ['block', 'block_tag'], visit_biome: ['biome', 'biome_tag'], visit_structure: ['structure', 'structure_tag'], visit_dimension: ['dimension'], advancement: ['advancement'], fluid: ['fluid', 'fluid_tag'], zone: ['dimension'], stat: ['stat'] };
  const deed = id => F.named('chronicles.event.' + id, id);
  const flip = (ui, k, v) => () => { ui[k] = ui[k] === v ? null : v; if (k !== 'kinds') { ui.kinds = null; } Frame.redraw(); };

  /* Le type se change en un clic ; les choix ne se montrent qu'à la demande. */
  const kindOf = (ui, key, types, now, label, set) => [h('div', { class: 'fl' }, h('span', { text: t('type') }), chip(label(now), flip(ui, 'kinds', key), { on: ui.kinds === key })), ui.kinds === key ? F.picks(null, types.map(x => [x, label(x)]), now, x => { set(x); ui.kinds = null; F.reset(); }) : null];
  const drop = (ui, list, i) => chip(t('remove'), () => { list.splice(i, 1); ui.open = null; F.reset(); Frame.redraw(); }, { bad: true, cls: 'all' });
  const adder = (ui, key, types, label, add) => [chip(t('add'), flip(ui, 'kinds', key), { on: ui.kinds === key, cls: 'all' }), ui.kinds === key ? F.picks(null, types.map(x => [x, label(x)]), null, x => { add(x); ui.kinds = null; }) : null];

  function goals(s, ui, list) {
    return F.folds(list.map((o, i) => {
      const names = TARGET[o.type], tagged = names && names[1] && o[names[1]] !== undefined, prop = names && names[tagged ? 1 : 0], n = 'o' + i;
      return F.fold(n, ui.open === n, flip(ui, 'open', n), { icon: prop === 'item' || prop === 'block' ? icon(F.item(o[prop])) : null, name: tx(o.label) || verb(o.type), sub: o.type === 'event' ? deed(o.event) : prop ? (tagged ? '#' : '') + F.short(o[prop]) : null, right: o.count || o.level || o.amount || o.value || null }, () => [
        kindOf(ui, n, s.objectiveTypes || [], o.type, verb, type => { list[i] = Object.assign({ type: type }, START[type]); }),
        !names ? null : !tagged && prop === 'item' ? F.thing(t('target'), o.item, pickItem(ui, o.type === 'item' ? withTag(o, 'item') : id => { o.item = id; })) : F.text(n, t(tagged ? 'target_tag' : 'target'), o, prop),
        names && names[1] ? Frame.flag(t('is_tag'), tagged, () => { const v = o[prop] || ''; delete o[prop]; o[names[tagged ? 0 : 1]] = v; F.reset(); Frame.redraw(); }) : null,
        o.type === 'event' ? F.picks(null, (s.events || []).map(x => [x, deed(x)]), o.event, x => { o.event = x; }) : null,
        o.type === 'zone' ? [['x', 'y', 'z'].map(k => F.number(n, k.toUpperCase(), o, k)), F.number(n, t('radius'), o, 'radius'), chip(t('here'), () => { ui.here = o; Kit.send('here', {}); }, { cls: 'all' })] : null,
        o.amount !== undefined ? F.number(n, t('amount'), o, 'amount') : null, o.value !== undefined ? F.number(n, t('value'), o, 'value') : null,
        o.type === 'xp_level' ? F.number(n, t('level'), o, 'level') : null, o.count !== undefined ? F.number(n, t('count'), o, 'count') : null,
        o.type === 'item' ? [F.flag(t('consume'), o, 'consume'), F.text(n, t('nbt'), o, 'nbt', true), F.flag(t('strict_nbt'), o, 'strict_nbt')] : null, o.type === 'craft' ? F.flag(t('smelting'), o, 'include_smelting', null, true) : null,
        lab(t('label')), F.both(n, o, 'label', { optional: true }), F.text(n, t('id'), o, 'id', true), drop(ui, list, i)]);
    }), adder(ui, 'goal', s.objectiveTypes || [], verb, type => { list.push(Object.assign({ type: type }, START[type])); ui.open = 'o' + (list.length - 1); }));
  }

  // ---------------------------------------------------------------- récompenses
  const gift = (s, type) => Object.assign({ type: type }, { item: { item: 'minecraft:bread', count: 1 }, eclats: { cents: 100 }, xp: { points: 10, levels: 0 }, command: { command: 'say {player}' }, loot_table: { table: 'minecraft:chests/simple_dungeon', rolls: 1 },
    reward_table: { table: ((s.tables || [])[0] || {}).id || '', rolls: 1 }, choice: { table: ((s.tables || [])[0] || {}).id || '' }, title: { id: '' }, cosmetic: { id: '' }, reputation: { order: 'seve', amount: 10 }, codex_fragment: { collection: '' } }[type]);
  function sum(s, r) {
    if (r.type === 'item') { return { icon: icon(F.item(r.item)), name: F.short(r.item), right: '× ' + r.count }; }
    if (r.type === 'eclats') { return { name: prize(r.type), right: Frame.price(r.cents) }; }
    const table = (r.type === 'reward_table' || r.type === 'choice') && (s.tables || []).find(x => x.id === r.table);
    return { name: prize(r.type), sub: table ? tx(table.title) : r.type === 'xp' ? null : F.short(r.command || r.table || r.id || r.order || r.collection || ''), right: r.type === 'xp' ? r.points || r.levels : null };
  }
  function gifts(s, ui, list, pre, nested) {
    const types = (s.rewardTypes || []).filter(x => !(nested && (x === 'reward_table' || x === 'choice'))), LABEL = { points: 'points', levels: 'levels', command: 'command', rolls: 'rolls', count: 'count', amount: 'count' };
    return F.folds(list.map((r, i) => {
      const n = pre + i;
      return F.fold(n, ui.open === n, flip(ui, 'open', n), sum(s, r), () => [kindOf(ui, n, types, r.type, prize, type => { list[i] = gift(s, type); }),
        r.type === 'item' ? [F.thing(t('target'), r.item, pickItem(ui, withTag(r, 'item'))), F.number(n, t('count'), r, 'count'), F.text(n, t('nbt'), r, 'nbt', true)]
          : r.type === 'reward_table' || r.type === 'choice' ? [F.picks(t('table'), (s.tables || []).map(x => [x.id, tx(x.title)]), r.table, id => { r.table = id; }), r.type === 'choice' ? null : F.step(t('rolls'), r, 'rolls', { min: 1, max: 16, or: 1 })]
          : r.type === 'eclats' ? [F.number(n, prize('eclats'), r, 'cents', 100), F.flag(t('to_crew'), r, 'crew')]
            // les champs qu'elle porte, quel que soit son type : aucun type inconnu n'est abîmé
            : Object.keys(r).filter(k => k !== 'type').map(k => k === 'cents' ? F.number(n, prize('eclats'), r, k, 100) : typeof r[k] === 'number' ? F.number(n, LABEL[k] ? t(LABEL[k]) : k, r, k) : typeof r[k] === 'string' ? F.text(n, LABEL[k] ? t(LABEL[k]) : k, r, k) : null),
        drop(ui, list, i)]);
    }), adder(ui, pre, types, prize, type => { list.push(gift(s, type)); ui.open = pre + (list.length - 1); }));
  }

  // ---------------------------------------------------------------- fiches
  const section = (ui, id, right, inside) => F.fold('s-' + id, ui.sec === id, () => { ui.sec = ui.sec === id ? null : id; ui.open = ui.kinds = ui.mode = null; Frame.redraw(); if (ui.sec) { setTimeout(() => { const e = document.querySelector('.folds > .sec.on'); if (e) { e.scrollIntoView({ block: 'start' }); } }, 60); } }, { name: t('sec.' + id), right: right, cls: 'sec' }, inside);
  function top(ui, title, o) {
    const pic = draft.icon && h('button', { class: 'pick', tip: t('icon'), on: { click: pickItem(ui, (id, nbt) => { draft.icon = nbt ? { item: id, nbt: nbt } : { item: id }; }) } }, icon(F.item(draft.icon.item), 'm'));
    return h('div', { class: 'top' }, pic || null, h('div', {}, h('h3', { class: 'tt', text: title || '…' }), h('div', { class: 'sub', text: draft.id }), (o || {}).example ? h('div', { class: 'sub', text: t('example') }) : null, draft.draft ? h('div', { class: 'sub warm', tip: t('draft_tip'), text: t('draft') }) : null));
  }
  const newId = (s, list) => draft.isNew ? [F.text('', t('id'), draft, 'id'), list.some(x => x.id === draft.id) ? h('p', { class: 'bad', text: t('exists') }) : null] : null;
  const act = (label, prop) => F.picks(label, ROMAN.map((r, i) => [i, r]), draft[prop] || 0, n => { draft[prop] = n; });
  const shapeOf = (kind, now) => h('button', { class: 'pick' + (kind === now ? ' on' : ''), 'aria-label': kind, on: { click: () => { draft.shape = kind; Frame.redraw(); } } }, h('svg', { viewBox: '-15 -15 30 30' }, Carte.shape(kind, 9, {})));

  const CARDS = {
    quest(s, ui, v) {
      const q = draft, real = s.quests[sel.id] || {}, deps = real.dependencies || { mode: 'all', quests: [] };
      q.objectives = q.objectives || []; q.rewards = q.rewards || [];
      const all = s.all || {}, everyone = Object.keys(all), other = id => all[id], users = everyone.filter(x => (all[x].needs || []).includes(sel.id)).length;
      const home = id => { const x = other(id); return x && x.chapter !== s.chapter ? tx((stored(s, 'chapter', x.chapter) || {}).title) : null; };
      const asked = plain(ui.f.need).trim();
      const hits = asked ? everyone.filter(x => x !== sel.id && !deps.quests.includes(x) && (named(all[x]).includes(asked) || x.includes(asked))).slice(0, 6) : [];
      const count = Math.max(1, Math.min(deps.quests.length, deps.count || 1));
      v.card = [top(ui, tx(q.title), real), F.folds(
        section(ui, 'texts', null, () => [lab(t('title_of')), F.both('', q, 'title'), lab(t('desc_of')), F.both('', q, 'description', { area: true }), h('p', { class: 'sub lines', text: t('markup') })]),
        section(ui, 'goals', q.objectives.length, () => goals(s, ui, q.objectives)), section(ui, 'gifts', q.rewards.length, () => gifts(s, ui, q.rewards, 'r')),
        section(ui, 'needs', deps.quests.length, () => [
          deps.quests.length > 1 ? h('div', { class: 'qs' }, ['all', 'any', 'count'].map(m => chip(t('needs_' + m), () => { if (deps.mode !== m) { Kit.send('link.mode', { id: q.id, mode: m, count: Math.min(2, deps.quests.length) }); } }, { on: deps.mode === m, tip: t('mode_' + m) }))) : null,
          deps.mode === 'count' && deps.quests.length ? h('div', { class: 'fl' }, h('span', { text: t('needs_step') }), Frame.step(count, n => Kit.send('link.mode', { id: q.id, mode: 'count', count: n }), { min: 1, max: deps.quests.length, show: count + ' / ' + deps.quests.length })) : null,
          rows(deps.quests.map(d => row({ key: d, icon: s.quests[d] ? icon(s.quests[d].iconStack) : null, name: other(d) ? tx(other(d).title) : h('span', { class: 'bad', text: d }), sub: home(d), right: chip('×', () => Kit.send('link.remove', { from: q.id, to: d }), { tip: t('remove') }) }))),
          Frame.find('need', t('needs_find')), hits.length ? rows(hits.map(x => row({ key: '+' + x, name: tx(all[x].title), sub: home(x), right: '+', do: () => { ui.f.need = ''; Kit.send('link.add', { from: q.id, to: x }); Frame.redraw(); } }))) : null,
          chip(t('on_map'), () => { ui.mode = ui.mode === 'link' ? null : 'link'; ui.say = null; Frame.redraw(); }, { on: ui.mode === 'link', cls: 'all', tip: t('link_hint') })]),
        section(ui, 'look', null, () => [lab(t('shape')), h('div', { class: 'picks shapes' }, (s.shapes || []).map(k => shapeOf(k, q.shape || 'square'))), F.step(t('size'), q, 'size', { min: 0.5, max: 3, by: 0.25, or: 1, show: Frame.num(q.size || 1) }),
          F.color('', t('color'), q, 'color', F.PALETTE[0]), F.color('', t('border_color'), q, 'border_color', F.PALETTE[4])]),
        section(ui, 'place', null, () => [chip(t('copy'), () => { ui.wait = 'quest'; Kit.send('quest.copy', { id: sel.id }); }, { cls: 'all', off: dirty() }),
          F.picks(t('move_to'), (s.chapters || []).filter(c => c.id !== s.chapter).map(c => [c.id, tx(c.title)]), null, id => { ui.wait = 'moved'; Kit.send('quest.chapter', { id: sel.id, chapter: id }); })]),
        section(ui, 'rules', null, () => [F.flag(t('draft'), q, 'draft'), F.flag(t('hidden'), q, 'hidden_until_unlocked'), F.flag(t('optional'), q, 'optional'), F.flag(t('repeatable'), q, 'repeatable', () => { if (q.repeatable && !(q.repeat_cooldown_seconds >= 60)) { q.repeat_cooldown_seconds = 60; } }),
          q.repeatable ? F.number('', t('cooldown'), q, 'repeat_cooldown_seconds') : null, act(t('act_to'), 'sets_act')]))];
      return { save: () => Kit.send('quest.save', { chapter: s.chapter, quest: payload() }), del: ['quest.delete', users ? t('delete_used_tip') : null, users ? t('delete_used', users) : null] };
    },
    chapter(s, ui, v) {
      const c = draft;
      v.card = [top(ui, tx(c.title)), F.folds(section(ui, 'texts', null, () => [lab(t('title_of')), F.both('', c, 'title'), lab(t('desc_of')), F.both('', c, 'description', { area: true })]),
        section(ui, 'rules', null, () => [F.picks(t('group'), (s.groups || []).map(g => [g.id, tx(g.title)]), c.group, id => { c.group = id; }), act(t('act_in'), 'act'), F.step(t('order'), c, 'order', { min: -10000, max: 10000 }), F.flag(t('hidden'), c, 'hidden')]))];
      return { save: () => Kit.send('chapter.save', { chapter: payload() }), del: ['chapter.delete'] };
    },
    group(s, ui, v) {
      const g = draft;
      v.card = [top(ui, tx(g.title)), newId(s, s.groups || []), lab(t('title_of')), F.both('', g, 'title'), gap(), F.step(t('order'), g, 'order', { min: -10000, max: 10000 }), gap(), F.color('', t('color'), g, 'color', F.PALETTE[0])];
      return { save: () => { sel.id = g.id; Kit.send('group.save', { group: payload() }); }, del: ['group.delete'], off: g.isNew && (!g.id || (s.groups || []).some(x => x.id === g.id)) };
    },
    table(s, ui, v) {
      const x = draft, all = (x.entries = x.entries || []).reduce((n, e) => n + (e.weight || 0), 0);
      v.card = [top(ui, tx(x.title)), newId(s, s.tables || []), lab(t('title_of')), F.both('', x, 'title'), lab(t('lots')), F.folds(x.entries.map((e, i) => F.fold('l' + i, ui.lot === i, () => { ui.lot = ui.lot === i ? null : i; ui.open = ui.kinds = null; Frame.redraw(); },
        { icon: e.rewards[0] ? sum(s, e.rewards[0]).icon : null, name: e.rewards.map(r => { const y = sum(s, r); return y.name + (r.type === 'item' ? ' ' + y.right : ''); }).join(', ') || t('entry'), right: all ? Math.round(100 * (e.weight || 0) / all) + ' %' : null, cls: 'sec' },
        () => [F.number('l' + i, t('weight'), e, 'weight'), gifts(s, ui, e.rewards, 'l' + i + 'r', true), chip(t('remove_lot'), () => { x.entries.splice(i, 1); ui.lot = null; F.reset(); Frame.redraw(); }, { bad: true, cls: 'all' })])),
        chip(t('add_lot'), () => { x.entries.push({ weight: 1, rewards: [gift(s, 'item')] }); ui.lot = x.entries.length - 1; Frame.redraw(); }, { cls: 'all' }))];
      return { save: () => { sel.id = x.id; Kit.send('table.save', { table: payload() }); }, del: ['table.delete'], off: x.isNew && (!x.id || (s.tables || []).some(y => y.id === x.id)) };
    }
  };
  function payload() { const out = copy(draft); delete out.isNew; return out; }
  function sheet(s, ui, v) {
    if (!draft) { return; }
    const a = CARDS[sel.kind](s, ui, v), changed = dirty();
    v.cardKey = F.scope;
    const publish = () => { delete draft.draft; saving = true; a.save(); }, hidden = sel.kind === 'quest' && draft.draft;
    v.alts = [draft.isNew ? null : { label: a.del[2] || t('delete'), bad: true, sure: true, tip: a.del[1], do: () => Kit.send(a.del[0], { id: sel.id }) },
      changed ? { label: t('cancel'), do: () => { const id = draft.isNew ? null : sel.id; choose(ui, sel.kind, id || ((sel.kind === 'group' ? s.groups : s.tables)[0] || {}).id); Frame.redraw(); } } : null, hidden && changed ? { label: t('publish'), do: publish } : null];
    if (hidden && !changed) { v.go = { label: t('publish'), do: publish }; return; }
    v.go = { label: t('save'), off: !changed || a.off, do: () => { saving = true; a.save(); } };
  }

  // ---------------------------------------------------------------- milieu
  function map(s, ui, v) {
    const Q = {}, links = [];
    (s.order || []).forEach(id => {
      const q = s.quests[id];
      if (!q) { return; }
      const d = sel.kind === 'quest' && sel.id === id && draft ? draft : q, deps = q.dependencies || {}; // le brouillon se voit tout de suite
      Q[id] = { x: q.x, y: q.y, size: d.size, shape: d.shape, color: d.color, border: d.border_color, optional: d.optional, icon: d === q || (q.icon || {}).item === (d.icon || {}).item ? q.iconStack : F.item(d.icon.item), title: tx(d.title), status: d.draft ? 'locked' : 'available', part: 0 };
      (deps.quests || []).forEach(p => { if (s.quests[p]) { links.push({ from: p, to: id, any: deps.mode === 'any' || deps.mode === 'count' }); } });
    });
    v.over = true; v.title = tx((stored(s, 'chapter', s.chapter) || {}).title);
    v.tools = [back(s), chip(t('chapter'), () => { choose(ui, 'chapter', s.chapter); Frame.redraw(); }, { on: sel.kind === 'chapter' }), chip(t('new_quest'), () => { ui.mode = ui.mode === 'place' ? null : 'place'; ui.say = null; Frame.redraw(); }, { on: ui.mode === 'place' })];
    if (ui.mode) { v.say = { text: t(ui.mode === 'place' ? 'place_hint' : 'needs_hint') }; }
    v.body = h('div', { class: 'cv', keep: true, key: 'map', draw: e => Carte.draw(e, { id: s.chapter, quests: Q, order: s.order || [], links: links, sel: sel.kind === 'quest' ? sel.id : null, edit: true, mode: ui.mode, on: {
      pick: id => {
        if (ui.mode === 'link') { ui.mode = null; if (id !== sel.id) { Kit.send('link.add', { from: sel.id, to: id }); } } else { choose(ui, 'quest', id); }
        Frame.redraw();
      },
      move: (id, x, y) => { const q = s.quests[id]; q.x = x; q.y = y; Kit.send('quest.move', { id: id, x: x, y: y, revision: q.revision }); },
      link: (from, to) => Kit.send('link.add', { from: from, to: to }), unlink: (first, then) => Kit.send('link.remove', { from: then, to: first }),
      place: (x, y) => { ui.mode = null; ui.wait = 'quest'; Kit.send('quest.create', { chapter: s.chapter, x: x, y: y }); Frame.redraw(); } } }) });
  }
  const back = s => chip('↶', () => Kit.send('undo', {}), { off: !s.undo, tip: t('undo') });
  function trash(s, ui, v) {
    const list = s.trash || [];
    v.title = t('trash'); v.lead = h('p', { class: 'sub', text: t('trash_hint') });
    v.body = list.length ? rows(list.map(x => row({ key: x.file, name: tx(x.title), sub: t('trash.' + x.kind) + ', ' + Frame.when(x.at), right: chip(t('restore'), () => {
      if (x.kind === 'table') { ui.at = '@tables'; } else { ui.wait = x.kind; ui.at = x.kind === 'quest' ? s.chapter : '@trash'; }
      Kit.send('trash.restore', { file: x.file });
    }) }))) : none(Kit.t('web.kit.empty'));
  }
  function table(s, ui, v, kind, list, add, line) {
    const all = draft && draft.isNew ? list.concat(draft) : list;
    v.title = t(kind + 's'); v.tools = [back(s), chip(t('new_' + kind), () => { begin(ui, kind, add()); Frame.redraw(); })];
    v.body = all.length ? rows(all.map((x, i) => row(Object.assign({ key: x === draft ? '@new' : x.id, on: x === draft || !(draft || {}).isNew && x.id === sel.id, name: tx(x.title), do: () => { if (x !== draft) { choose(ui, kind, x.id); Frame.redraw(); } } }, line(x))))) : none(Kit.t('web.kit.empty'));
  }

  /* Titre prêt à comparer, préparé une seule fois par quête. */
  const plain = x => String(x || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase(), names = new WeakMap();
  const named = x => { let v = names.get(x); if (v === undefined) { v = plain(tx(x.title)); names.set(x, v); } return v; };

  function nav(s, ui) {
    const list = s.chapters || [], groups = s.groups || [], out = [], open = (id, kind, first) => () => { ui.at = id; choose(ui, kind, first); };
    const line = c => ({ id: c.id, icon: c.iconStack ? h('img', { class: 'ic', src: c.iconStack.icon, alt: '' }) : null, label: tx(c.title), note: c.count, do: () => { ui.at = c.id; choose(ui, 'chapter', c.id); if (c.id !== s.chapter) { Kit.send('chapter.open', { id: c.id }); } } });
    groups.forEach(g => { const mine = list.filter(c => c.group === g.id); if (mine.length) { out.push({ fold: g.id, label: tx(g.title), color: /^#[0-9a-fA-F]{6}$/.test(g.color || '') ? g.color : null, note: mine.reduce((n, c) => n + (c.count || 0), 0), kids: mine.map(line) }); } });
    out.push(...list.filter(c => !groups.some(g => g.id === c.group)).map(line));
    if (groups.length) { const c = stored(s, 'chapter', s.chapter); out.push({ id: '@add', label: '+ ' + t('new_chapter'), do: () => { ui.wait = 'chapter'; Kit.send('chapter.create', { id: fresh('chapitre_', list), group: c ? c.group : groups[0].id }); } }); }
    out.push('-', { id: '@groups', label: t('groups'), note: groups.length || null, do: open('@groups', 'group', (groups[0] || {}).id) }, { id: '@tables', label: t('tables'), note: (s.tables || []).length || null, do: open('@tables', 'table', ((s.tables || [])[0] || {}).id) });
    out.push({ id: '@trash', label: t('trash'), do: () => { ui.at = '@trash'; choose(ui, 'chapter', ''); Kit.send('trash.open', {}); } });
    if ((s.broken || []).length) { out.push({ id: '@broken', label: t('unreadable'), note: s.broken.length, due: true, do: open('@broken', 'chapter', '') }); }
    return out.concat('-', { id: '@book', label: t('back'), do: () => Kit.send('kit:open', { screen: 'book' }) });
  }

  Frame.page({
    name: 'chronicles.editor.title', art: 'mod://skyzer_beyond/pause/img/chronicles.webp', ui: { sec: 'texts', f: {} },
    ready: s => !!(s && s.chapters),
    state(s, ui, patch) {
      if (patch && patch.message) { saving = false; ui.wait = null; Frame.say(Kit.t(patch.message.key) + (patch.message.detail ? ' (' + patch.message.detail + ')' : ''), true); }
      if (patch && patch.here && ui.here) { Object.assign(ui.here, { dimension: s.here.dimension, x: s.here.x, y: s.here.y, z: s.here.z }); ui.here = null; F.reset(); }
      if (patch && patch.hand) { chosen(ui, s.hand.id, s.hand.nbt); }
      if (patch && !patch.chapters) { return; }
      if (ui.wait === 'moved' && s.quests[sel.id] && ui.at !== s.chapter) { ui.wait = null; ui.at = s.chapter; was = new Set(s.order || []); load(s, true); return; }
      const born = ui.wait === 'quest' && was ? (s.order || []).find(id => !was.has(id)) : null, moved = ui.wait === 'chapter' && ui.at !== s.chapter;
      was = new Set(s.order || []);
      if (!ui.at || ui.at[0] !== '@' || moved) {
        ui.at = s.chapter;
        if (born) { ui.wait = null; ui.sec = 'texts'; choose(ui, 'quest', born); return; }
        if (moved || sel.kind === 'quest' ? moved || !s.quests[sel.id] : sel.id !== s.chapter) { if (moved) { ui.wait = null; } choose(ui, 'chapter', s.chapter); return; }
      }
      load(s, false);
      if (!draft && ui.at === '@groups') { choose(ui, 'group', (s.groups[0] || {}).id); }
      if (!draft && ui.at === '@tables') { choose(ui, 'table', (s.tables[0] || {}).id); }
    },
    view(s, ui) {
      const v = { at: ui.at, status: !(s.chapters || []).length ? '' : t('status', (s.chapters || []).length, s.total || 0), nav: nav(s, ui) };
      if (ui.at !== '@broken' && ui.at !== '@trash') { sheet(s, ui, v); }
      if (ui.pick) { picker(s, ui, v); }
      else if (ui.at === '@trash') { trash(s, ui, v); }
      else if (ui.at === '@groups') {
        table(s, ui, v, 'group', s.groups || [], () => ({ id: fresh('groupe_', s.groups), title: { fr_fr: 'Nouveau groupe', en_us: 'New group' }, order: (s.groups || []).length + 1, color: F.PALETTE[0] }),
          g => ({ icon: h('i', { class: 'hueb', style: { background: g.color } }), sub: (s.chapters || []).filter(c => c.group === g.id).map(c => tx(c.title)).join(', ') || null }));
      } else if (ui.at === '@tables') {
        table(s, ui, v, 'table', s.tables || [], () => ({ id: fresh('table_', s.tables), title: { fr_fr: 'Nouvelle table', en_us: 'New table' }, entries: [{ weight: 1, rewards: [gift(s, 'item')] }] }),
          x => ({ sub: x.id, right: h('span', { class: 'line in' }, (x.entries || []).flatMap(e => e.rewards).filter(r => r.item).slice(0, 5).map(r => icon(F.item(r.item)))) }));
      } else if (ui.at === '@broken') { v.title = t('unreadable'); v.lead = h('p', { class: 'sub', text: t('broken') }); v.body = rows((s.broken || []).map(f => row({ key: f, name: h('span', { class: 'bad', text: f }) }))); }
      else if (!s.chapter) { v.body = none(Kit.t('chronicles.ui.empty')); } else { map(s, ui, v); }
      return v;
    }
  });
})();
