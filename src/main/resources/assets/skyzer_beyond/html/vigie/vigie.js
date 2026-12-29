/* Vigie : elle compte le stock de l'Entrepôt et en fait un signal. La page propose, le serveur valide ou refuse en entier. */
(function () {
  'use strict';
  const { h, icon, lab, gap, none, head, row, rows, grid, tile, chip, chips, flag, field, find, short } = Frame, t = (k, ...a) => Kit.t('vigie.ui.' + k, ...a);
  const OPS = ['lt', 'le', 'eq', 'ge', 'gt'], MAX_NETWORK_PAGES = 10, PAGE_SIZE = 30, digits = v => String(v).replace(/\D/g, '').slice(0, 15), norm = s => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
  const num = v => Number(v || 0), nice = v => num(v).toLocaleString(Kit.lang.replace('_', '-'));
  const HOLDS = { lt: (a, b) => a < b, le: (a, b) => a <= b, eq: (a, b) => a === b, ge: (a, b) => a >= b, gt: (a, b) => a > b };
  // l'Entrepôt lui-même se surveille comme un objet : racks et énergie en pour cent, fabrications bloquées
  const watch = id => /^skyzer_beyond:watch\//.test(id) ? id.slice(20) : '', called = (id, ic) => watch(id) ? t('watch.' + watch(id)) : (ic && ic.name) || id;
  const said = (id, n) => watch(id) ? nice(n) + (watch(id) === 'stuck' ? '' : ' %') : nice(n), counted = (id, n) => watch(id) ? t('now', said(id, n)) : t('count', nice(n));
  let draft = null, dirty = false, timer = 0;
  const search = { source: 'network', seq: 0, text: '', page: 0, found: [], seen: {}, serverText: false, more: false };

  function load(s, ui) {
    const c = JSON.parse(JSON.stringify(s.settings || {})), or = (v, d) => String(v === undefined ? d : v);
    draft = { conditions: (c.conditions || []).map((x, i) => ({ item: x.item, op: x.op, threshold: String(x.threshold), icon: (s.icons || [])[i] || null })), combinator: c.combinator || 'and', mode: c.mode || 'binary',
      analogItem: c.analogItem || null, analogIcon: s.analogIcon || null, analogMin: or(c.analogMin, 0), analogMax: or(c.analogMax, 1000), intervalTicks: or(c.intervalTicks, 20) };
    dirty = false; ui.f = {};
  }
  function payload() {
    const set = { conditions: draft.conditions.map(c => ({ item: c.item, op: c.op, threshold: num(c.threshold) })), combinator: draft.combinator, mode: draft.mode, analogMin: num(draft.analogMin), analogMax: num(draft.analogMax), intervalTicks: num(draft.intervalTicks) };
    if (draft.analogItem) { set.analogItem = draft.analogItem; }
    return { settings: set };
  }
  const change = f => () => { f(); dirty = true; Frame.say(''); Frame.redraw(); };
  const number = (name, value, set, o) => field(name, Object.assign({ start: value, max: 15, live: v => { const d = digits(v); if (d !== v) { Frame.ui.f[name] = d; } set(d); dirty = true; Frame.ui.say = null; } }, o));

  // ---------------------------------------------------------------- choisir un objet
  function ask(page) { Kit.send('search', { seq: search.seq, source: search.source, text: search.source === 'network' && !search.serverText ? '' : search.text, page: page }); }
  function run() {
    clearTimeout(timer);
    Object.assign(search, { seq: search.seq + 1, text: (Frame.ui.f.q || '').slice(0, 64), page: 0, found: [], seen: {}, serverText: false, more: false, busy: true });
    ask(0); Frame.redraw();
  }
  function open(ui, target) { ui.pick = target; ui.f.q = ''; run(); }
  function shut(ui) { clearTimeout(timer); search.seq++; ui.pick = null; delete ui.f.q; Frame.redraw(); }
  /* Réseau : le serveur ne connaît que les noms anglais, la page filtre donc elle-même sur les noms traduits reçus. */
  function results(r, ui) {
    if (r.seq !== search.seq || ui.pick === null) { return; }
    const needle = norm(search.text), local = r.source === 'network' && !search.serverText;
    (r.entries || []).forEach(e => {
      const key = e.id + ' ' + (e.nbt || '');
      if (search.seen[key] || local && needle && norm(called(e.id, e.icon) + ' ' + (watch(e.id) ? '' : e.id)).indexOf(needle) < 0) { return; }
      search.seen[key] = true; search.found.push(e);
    });
    search.page = r.page; search.busy = false;
    if (local && needle && search.found.length < PAGE_SIZE) {
      if (r.more && r.page + 1 < MAX_NETWORK_PAGES) { ask(r.page + 1); return; }
      if (!search.found.length) { search.serverText = true; ask(0); return; }
    }
    search.more = !!r.more && !(local && needle);
  }
  function choose(e, ui) {
    const item = { item: e.id, strict: false }, at = ui.pick;
    if (e.nbt) { item.nbt = e.nbt; }
    const old = at === 'analog' ? draft.analogItem : draft.conditions[at] && draft.conditions[at].item;
    if (old) { item.strict = !!old.strict; }
    if (e.tooBig) { item.strict = false; item.tooBig = true; } // trop de données : « toutes variantes » seulement
    if (at === 'analog') { draft.analogItem = item; draft.analogIcon = e.icon; if (watch(e.id) && watch(e.id) !== 'stuck') { draft.analogMin = '0'; draft.analogMax = '100'; delete ui.f.min; delete ui.f.max; } } else if (old) { draft.conditions[at].item = item; draft.conditions[at].icon = e.icon; } else { draft.conditions.push({ item: item, op: e.start ? e.start.op : 'lt', threshold: String(e.start ? e.start.threshold : 64), icon: e.icon }); }
    ui.sel = at; dirty = true; Frame.say(''); shut(ui);
  }
  function picker(ui, v) {
    const from = s => () => { search.source = s; run(); };
    v.title = t('pick'); v.bodyKey = 'pick' + search.seq;
    v.lead = h('div', { class: 'from' }, chip(t('tab.network'), from('network'), { on: search.source === 'network' }), chip(t('tab.registry'), from('registry'), { on: search.source === 'registry' }), find('q', t('search'), () => { clearTimeout(timer); search.seq++; timer = setTimeout(run, 300); }));
    v.body = search.found.length ? [grid(4, search.found.map(e => tile({ key: e.id + (e.nbt || ''), icon: icon(e.icon, 'm'), name: called(e.id, e.icon), cls: watch(e.id) ? 'watch' : '', note: e.count === undefined ? null : short(e.count), item: e.icon, do: () => choose(e, ui) }))),
      search.more ? h('div', { class: 'qs' }, chip(t('more'), () => { search.more = false; ask(search.page + 1); Frame.redraw(); })) : null] : none(search.busy ? '…' : t('results.empty'), !search.busy && search.source === 'network' && !search.text ? t('results.offline') : null);
  }

  // ---------------------------------------------------------------- l'écran
  function condition(s, ui, c, i, v) {
    const set = op => change(() => { c.op = op; }), put = n => change(() => { c.threshold = String(n); delete ui.f['n' + i]; }), n = stock(s, i);
    v.cardKey = 'c' + i;
    v.card = [head({ icon: icon(c.icon, 'l'), title: called(c.item.item, c.icon), sub: n === null ? null : counted(c.item.item, n) }), chips(chip(t('swap'), () => open(ui, i))), gap(),
      lab(t(watch(c.item.item) ? 'when.watch' : 'when')), h('div', { class: 'ops' }, OPS.map(o => chip(t('op.' + o), set(o), { on: c.op === o, tip: t('say.' + o, '…') }))), gap(), number('n' + i, c.threshold, x => { c.threshold = x; }), chips((watch(c.item.item) === 'stuck' ? [1, 2, 5] : watch(c.item.item) ? [10, 20, 50, 90] : [0, 64, 1000, 10000]).map(x => chip(short(x), put(x), { on: num(c.threshold) === x }))), gap(), watch(c.item.item) ? null : variant(c.item)];
    v.alts = [ui.pick !== null ? { label: t('back'), do: () => shut(ui) } : { label: t('remove'), bad: true, do: change(() => { draft.conditions.splice(i, 1); ui.sel = null; ui.f = {}; }) }];
  }
  const variant = item => flag(t('match.strict'), !!item.strict, item.tooBig ? null : change(() => { item.strict = !item.strict; }), t(item.tooBig ? 'match.big' : 'match.tip'));
  /* Les quantités suivent les réglages enregistrés : elles disparaissent dès que le brouillon diffère. */
  const stock = (s, i) => !dirty && s.online && (s.counts || [])[i] !== undefined ? s.counts[i] : null;

  function measure(s, ui, v) {
    v.cardKey = 'analog';
    const n = stock(s, draft.conditions.length);
    v.card = [draft.analogItem ? head({ icon: icon(draft.analogIcon, 'l'), title: called(draft.analogItem.item, draft.analogIcon), sub: n === null ? null : counted(draft.analogItem.item, n) }) : h('h3', { class: 'tt', text: t('analog.item') }),
      chips(chip(t(draft.analogItem ? 'swap' : 'pick'), () => open(ui, 'analog'))), gap(), lab(t('analog.min')), number('min', draft.analogMin, x => { draft.analogMin = x; }), lab(t('analog.max')), number('max', draft.analogMax, x => { draft.analogMax = x; }), gap(), draft.analogItem && !watch(draft.analogItem.item) ? variant(draft.analogItem) : null];
    if (ui.pick !== null) { v.alts = [{ label: t('back'), do: () => shut(ui) }]; }
  }
  function gauge(s, ui, on) {
    const n = stock(s, draft.conditions.length);
    return h('button', { class: 'tile meter' + (on ? ' on' : ''), key: 'meter', on: { click: () => { ui.sel = 'analog'; Frame.redraw(); } } }, icon(draft.analogIcon, 'l'), h('div', { class: 'w' }, h('div', { class: 'big' }, n === null ? '—' : nice(n)),
      h('div', { class: 'cells15' }, Array.from({ length: 15 }, (_, i) => h('i', { class: !dirty && i < (s.signal || 0) ? 'on' : '' }))), h('div', { class: 'ends' }, h('span', { text: nice(draft.analogMin) }), h('span', { text: nice(draft.analogMax) }))));
  }

  Frame.page({
    name: 'vigie.ui.title', art: 'mod://skyzer_beyond/kit/art/entrepot.webp', ui: { sel: null, pick: null }, ready: s => !!(s && draft),
    state(s, ui, p) {
      if (!p || p.settings) {
        const first = !draft; load(s, ui);
        if (first && !draft.conditions.length && draft.mode === 'binary' || first && draft.mode === 'analog' && !draft.analogItem) { open(ui, draft.mode === 'analog' ? 'analog' : 0); } // une Vigie neuve : que surveiller ?
      }
      if (!p) { return; }
      if (p.results) { results(p.results, ui); }
      if (p.saved !== undefined) { Frame.say(t('saved')); }
      if (p.errorAt !== undefined || p.error) { Frame.say(s.error ? Kit.t(s.error) : '', true); }
    },
    view(s, ui) {
      const l = draft.conditions, analog = draft.mode === 'analog', at = ui.pick !== null ? ui.pick : ui.sel === 'analog' && analog || typeof ui.sel === 'number' && l[ui.sel] ? ui.sel : analog ? 'analog' : l.length ? 0 : null;
      const mode = m => change(() => { draft.mode = m; ui.sel = m === 'analog' ? 'analog' : 0; if (ui.pick !== null) { shut(ui); } if (m === 'analog' && !draft.analogItem) { open(ui, 'analog'); } }), both = c => change(() => { draft.combinator = c; });
      const v = {
        at: draft.mode, status: t(s.online ? 'online' : 'offline') + ', ' + t('signal', s.signal || 0).toLowerCase(), ok: !!s.online, bad: !s.online, title: t('mode.' + draft.mode),
        nav: [{ id: 'binary', label: t('mode.binary'), tip: t('mode.binary.tip'), do: analog ? mode('binary') : () => {} }, { id: 'analog', label: t('mode.analog'), tip: t('mode.analog.tip'), do: analog ? () => {} : mode('analog') }]
      };
      if (ui.pick !== null) { picker(ui, v); } else {
        if (l.length < (s.maxConditions || 8)) { v.tools = chip(t('add'), () => open(ui, l.length)); }
        const met = (c, i) => { const n = stock(s, i); return n === null ? null : HOLDS[c.op](n, num(c.threshold)); };
        v.body = [analog ? [gauge(s, ui, at === 'analog'), h('div', { class: 'gap' })] : null,
          l.length ? [h('div', { class: 'both' }, h('span', { class: 'lab0', text: t(analog ? 'only_if' : 'emits_if') }), l.length > 1 ? [chip(t('and'), both('and'), { on: draft.combinator === 'and' }), chip(t('or'), both('or'), { on: draft.combinator === 'or' })] : null),
            rows(l.map((c, i) => { const ok = met(c, i), n = stock(s, i); return row({ key: 'c' + i, icon: icon(c.icon, 'm'), name: called(c.item.item, c.icon), sub: n === null ? null : counted(c.item.item, n), on: at === i, do: () => { ui.sel = i; Frame.redraw(); },
              right: [h('span', { class: 'warm', text: t('say.' + c.op, said(c.item.item, c.threshold)) }), h('i', { class: 'met' + (ok === null ? '' : ok ? ' yes' : ' no') })] }); }))] : analog ? null : none(t('hint.empty')),
          h('div', { class: 'every' }, h('span', { class: 'lab0', text: t('interval') }), number('every', draft.intervalTicks, x => { draft.intervalTicks = x; }, { cls: 'short', max: 4, tip: t('interval.min', s.minInterval || 5) }), h('span', { class: 'lab0', text: t('seconds', (num(draft.intervalTicks) / 20).toLocaleString(Kit.lang.replace('_', '-'), { maximumFractionDigits: 2 })) }))];
      }
      if (at === 'analog') { measure(s, ui, v); } else if (l[at]) { condition(s, ui, l[at], at, v); } else {
        v.card = [h('h3', { class: 'tt', text: t('new') }), h('div', { class: 'sub', text: t('new.tip') })];
        if (ui.pick !== null && (l.length || analog)) { v.alts = [{ label: t('back'), do: () => shut(ui) }]; }
      }
      v.go = { label: t('save'), off: !dirty, do: () => { Frame.say(''); Kit.send('save', payload()); } };
      return v;
    }
  });
})();
