/* Achat automatique : ce qu'on commande, et quand. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, none, head, row, rows, tile, grid, chip, step } = Frame, t = (k, ...a) => Kit.t('messenger.auto.' + k, ...a);
  const TRIGGERS = ['redstone_rising', 'redstone_level', 'storage_threshold', 'computer'], TRIGGER = 'messenger.auto.trigger.', LINES = 9, me = 'auto_order_terminal';
  const q = { text: '', page: 0 };
  let list = null;
  const ask = () => Kit.send('catalog_query', { text: q.text, page: q.page });
  const lines = l => Auto.set({ lines: l });

  function settings(s, ui, v) {
    const d = Auto.draft, all = d.lines, put = (i, n) => lines(all.map((l, j) => j === i ? Object.assign({}, l, { count: n }) : l));
    v.title = t('lines');
    v.body = all.length ? rows(all.map((l, i) => row({ key: l.id, icon: l.item ? icon(l.item, 'm') : h('span', { class: 'ic m' }), name: Catalog.nameOf(l), right: [step(l.count, n => put(i, n), { max: Catalog.MAX }), chip('×', () => lines(all.filter(x => x !== l)), { tip: t('remove'), bad: true })] }))) : none(t('no_lines'), t('no_lines_tip'));
    v.card = [lab(t('trigger_label')), h('div', { class: 'grid tight', style: { '--n': 2 } }, TRIGGERS.map(x => chip(Kit.t(TRIGGER + x), () => Auto.set({ trigger: x }), { on: x === d.trigger }))), d.trigger === 'storage_threshold' ? Auto.threshold() : null, Auto.ends(me, 'outputFace', 'face_out')];
    v.go = Auto.save(s, x => ({ lines: x.lines.map(l => ({ id: l.id, count: l.count })), trigger: x.trigger, outputFace: x.outputFace }));
  }

  function add(s, ui, v) {
    const items = (list && list.items) || [], a = items.find(x => x.id === ui.sel) || items[0], n = ui.n || 16, mine = Auto.draft.lines, had = a && mine.find(l => l.id === a.id);
    v.title = t('tab_add'); v.bodyKey = q.page;
    v.tools = Catalog.seeker(x => { q.text = x; q.page = 0; ask(); });
    v.body = items.length ? [grid(4, items.map(x => tile({ key: x.id, icon: icon(x.item, 'm'), name: Catalog.nameOf(x), note: price(x.buy), on: x === a, do: () => { ui.sel = x.id; ui.n = 16; Frame.redraw(); } }))), Frame.pager(list.page, list.pages, p => { q.page = p; ask(); })] : list ? none(Kit.t('shop.ui.no_results')) : null;
    if (!a) { return; }
    v.cardKey = a.id;
    v.card = [head({ icon: icon(a.item, 'l'), title: Catalog.nameOf(a), sub: a.stock === undefined ? null : Kit.t('shop.ui.left_n', a.stock) }), kv(Kit.t('shop.ui.each'), price(a.buy)), had ? kv(t('already'), String(had.count)) : null, gap(), Catalog.count(n, Catalog.MAX, x => { ui.n = x; Frame.redraw(); }, t('each_time'))];
    const full = !had && mine.length >= LINES;
    v.go = { label: full ? t('full', LINES) : t(had ? 'replace_n' : 'add_n', n), note: full ? null : price(a.buy * n), off: full, do: () => {
      lines(had ? mine.map(l => l === had ? Object.assign({}, l, { count: n }) : l) : mine.concat([{ id: a.id, count: n, name: Catalog.nameOf(a), item: a.item }]));
      ui.n = 16; Frame.go('settings');
    } };
  }

  Frame.page({
    name: 'messenger.auto.title_order', art: 'mod://skyzer_beyond/kit/art/auto_order_terminal.webp', obj: true, ui: { at: 'settings' }, ready: s => !!(s && Auto.draft),
    state(s, ui, patch) {
      if (patch) { return; }
      const first = !Auto.draft;
      Auto.state(s);
      if (s.list) { list = s.list; q.page = s.list.page; }
      if (first && Auto.draft && !Auto.draft.lines.length) { ui.at = 'add'; ask(); } // machine neuve : choisir d'abord quoi commander
    },
    view(s, ui) {
      const v = Object.assign(Auto.head(s), { at: ui.at, nav: [{ id: 'settings', label: t('to_order'), note: Auto.draft.lines.length || null }, { id: 'add', label: t('tab_add'), do: () => { ui.at = 'add'; ask(); } }, '-', Term.nav(s.flights, t('tab_status'))] });
      if (ui.at === 'settings') { settings(s, ui, v); } else if (ui.at === 'add') { add(s, ui, v); } else { Auto.service(s, v, me, 'buffer'); }
      return v;
    }
  });
})();
