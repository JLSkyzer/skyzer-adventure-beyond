/* Éditeur du catalogue (staff) : la grille du Comptoir, l'essentiel d'un article dans la fiche, tous ses champs au milieu.
 * La page n'envoie que des textes de champs ; le serveur valide, écrit et recharge. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, none, head, row, rows, tile, grid, chip, chips, flag, field, slots } = Frame, t = (k, ...a) => Kit.t('shop.editor.' + k, ...a);
  const MSG = 'shop.editor.msg.', REP = 'shop.editor.', REPS = ['', 'seve', 'engrenage', 'etoiles'];
  const BLANK = { id: '', match: 'strict', buy: '', sell: '', stock: '', limit: '', repOrder: '', repTier: '0', category: '', order: '0', nameFr: '', nameEn: '', descFr: '', descEn: '', acceptDamaged: false, acceptEnchanted: false, marketRef: '', marketRecovery: '', marketFloor: '', marketBuyRef: '', marketCap: '', marketDisabled: false, restock: '', sellLimit: '' };
  const q = { text: '', category: '', page: 0 };
  let form = null, kept = '', origin = '', item = null, cats = null, keptCats = '', asked = null, version;

  const text = v => v === undefined || v === null ? '' : String(v), money = c => c === undefined || c === null ? '' : Math.floor(c / 100) + (Kit.lang.startsWith('fr') ? ',' : '.') + String(c % 100).padStart(2, '0');
  const list = () => Kit.send('list', Object.assign({}, q));
  const load = id => { asked = id; Kit.send('load', Object.assign({ id: id }, q)); };
  const dirty = () => JSON.stringify(form) !== kept;
  const put = part => { Object.assign(form, part); Frame.redraw(); };
  /* Ouvre un article dans les champs : leurs textes vivent dans ui.f, sous « a_ ». */
  function take(ui, values, it) {
    form = values; kept = JSON.stringify(values); origin = values.id; item = it || null;
    Object.keys(ui.f).filter(k => k.startsWith('a_')).forEach(k => delete ui.f[k]);
  }
  const close = () => { form = null; asked = null; };
  const named = () => (Kit.lang === 'fr_fr' ? form.nameFr : form.nameEn) || form.id;
  /* L'objet vendu : celui de la case modèle s'il y en a un, sinon celui de l'article. */
  const top = (s, title) => { const it = s.template || item; return head({ icon: it ? icon(it, 'l') : h('span', { class: 'ic l' }), title: title || (it ? it.name : t('no_item')), sub: s.template ? t('new_item') : item ? (title ? form.id : t('same_item')) : null }); };
  function from(a) {
    const o = Object.assign({}, BLANK);
    Object.keys(BLANK).forEach(k => { o[k] = typeof BLANK[k] === 'boolean' ? !!a[k] : k === 'buy' || k === 'sell' ? money(a[k]) : a[k] === undefined ? BLANK[k] : text(a[k]); });
    return o;
  }
  const input = (k, max, hint) => field('a_' + k, { start: form[k], max: max, hint: hint || '', live: v => { form[k] = v; } });
  const cell = (label, node, wide) => h('div', { class: wide ? 'wide' : '' }, lab(label), node);
  const picks = (k, values) => h('div', { class: 'picks' }, values.map(([v, label]) => chip(label, () => put({ [k]: v }), { on: form[k] === v })));

  // ---------------------------------------------------------------- pages
  const essentials = () => h('div', { class: 'fields two' }, cell(t('buy'), input('buy', 20, t('never'))), cell(t('sell'), input('sell', 20, t('never'))), cell(t('stock'), input('stock', 10, '∞')), cell(t('limit'), input('limit', 7, '∞')));

  function actions(s, ui, v) {
    const known = ui.at !== 'new';
    v.alts = [known && { label: t(ui.full ? 'less' : 'all_fields'), do: () => { ui.full = !ui.full; Frame.redraw(); } }, known && { label: t('delete'), bad: true, sure: true, do: () => Kit.send('delete', Object.assign({ id: origin }, q)) }];
    v.go = { label: t('save'), off: !form.id || known && !dirty() && !s.template, do: () => Kit.send('save', Object.assign({ article: form }, q)) };
  }

  function browse(s, ui, v) {
    const l = s.list || {}, items = l.items || [];
    v.tools = Catalog.seeker(x => { q.text = x; q.page = 0; list(); }, t('search'));
    v.bodyKey = 'l' + q.page;
    v.body = items.length ? [grid(4, items.map(a => tile({ key: a.id, icon: icon(a.item, 'm'), name: a.name, note: a.buy !== undefined ? price(a.buy) : a.sell !== undefined ? [t('sell_short') + ' ', price(a.sell)] : '–', on: form && a.id === origin, do: () => { ui.say = null; load(a.id); } }))), Frame.pager(l.page, l.pages, p => { q.page = p; list(); })] : none(t('empty'), q.text ? null : t('empty_tip'));
    if (!form) { return; }
    const cat = (s.categories || []).find(c => c.id === form.category);
    v.cardKey = origin;
    v.card = [top(s, named()), essentials(), gap(), s.article && s.article.id === origin && s.article.left !== undefined ? kv(t('left'), String(s.article.left)) : null, kv(t('category'), cat ? cat.name : '–'), form.repOrder ? kv(t('rep_order'), Kit.t(REP + form.repOrder) + ' ' + form.repTier) : null];
    actions(s, ui, v);
  }

  function full(s, ui, v) {
    const fresh = ui.at === 'new';
    v.title = fresh ? t('new') : named();
    v.tools = fresh ? null : chip(t('back'), () => { ui.full = false; Frame.redraw(); });
    v.bodyKey = 'f' + origin;
    v.body = h('div', { class: 'fields four' },
      cell(t('name_fr'), input('nameFr', 64), true), cell(t('name_en'), input('nameEn', 64), true),
      cell(t('desc_fr'), input('descFr', 256), true), cell(t('desc_en'), input('descEn', 256), true),
      cell(t('buy'), input('buy', 20, t('never'))), cell(t('sell'), input('sell', 20, t('never'))), cell(t('stock'), input('stock', 10, '∞')), cell(t('limit'), input('limit', 7, '∞')),
      cell(t('id'), input('id', 48, t('required')), true), cell(t('order'), input('order', 7)), cell(t('rep_tier'), input('repTier', 2)),
      h('div', { class: 'all' }, lab(t('category')), picks('category', (s.categories || []).map(c => [c.id, c.name]))),
      h('div', { class: 'all' }, lab(t('rep_order')), picks('repOrder', REPS.map(r => [r, r ? Kit.t(REP + r) : t('rep_none')]))),
      cell(t('match'), picks('match', [['id', t('match_id')], ['strict', t('match_strict')]]), true),
      cell(t('accepts'), h('div', { class: 'picks' }, chip(t('damaged'), () => put({ acceptDamaged: !form.acceptDamaged }), { on: form.acceptDamaged }), chip(t('enchanted'), () => put({ acceptEnchanted: !form.acceptEnchanted }), { on: form.acceptEnchanted })), true),
      cell(t('restock'), input('restock', 7, t('auto'))), cell(t('sell_limit'), input('sellLimit', 7, t('auto'))),
      cell(t('market_ref'), input('marketRef', 10, t('auto'))), cell(t('market_recovery'), input('marketRecovery', 3, t('auto'))), cell(t('market_floor'), input('marketFloor', 3, t('auto'))),
      cell(t('market_buy_ref'), input('marketBuyRef', 10, t('auto'))), cell(t('market_cap'), input('marketCap', 5, t('auto'))),
      cell(t('market_off'), chip(t('market_disabled'), () => put({ marketDisabled: !form.marketDisabled }), { on: form.marketDisabled })));
    v.cardKey = 'f' + origin;
    v.card = top(s);
    v.bag = [h('div', { class: 'model' }, slots('template', 1, 1), h('span', { class: 'sub', text: t('template') })), slots('inventory', 9, 4)];
    actions(s, ui, v);
  }

  function categories(s, ui, v) {
    const c = cats[ui.cat] || cats[0], i = cats.indexOf(c), pic = id => /^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(id) ? h('img', { class: 'ic m', src: 'mod://skyzer_beyond/icon/' + id.replace(':', '/'), alt: '' }) : h('span', { class: 'ic m' });
    const edit = (k, max) => h('input', { class: 'inp', key: k + i, maxlength: max, spellcheck: 'false', value: c[k], on: { input: (e, el) => { c[k] = el.value; Frame.redraw(); } } });
    v.title = t('categories');
    v.tools = chip(t('cat_add'), () => { cats.push({ id: '', nameFr: '', nameEn: '', icon: 'minecraft:chest', order: String(cats.length + 1) }); ui.cat = cats.length - 1; Frame.redraw(); });
    v.body = cats.length ? rows(cats.map((x, j) => row({ key: j, icon: pic(x.icon), name: (Kit.lang === 'fr_fr' ? x.nameFr : x.nameEn) || x.id || t('unnamed'), sub: x.id, right: x.order, on: x === c, do: () => { ui.cat = j; Frame.redraw(); } }))) : none(t('no_cats'));
    v.go = { label: t('save'), off: cats.some(x => !x.id) || JSON.stringify(cats) === keptCats, do: () => Kit.send('save_categories', { categories: cats.map(x => ({ id: x.id, nameFr: x.nameFr, nameEn: x.nameEn, icon: x.icon, order: x.order })) }) };
    if (!c) { return; }
    v.cardKey = i;
    v.card = [lab(t('name_fr')), edit('nameFr', 64), lab(t('name_en')), edit('nameEn', 64), lab(t('id')), edit('id', 48), lab(t('cat_icon')), edit('icon', 64), lab(t('order')), edit('order', 7)];
    v.alts = [{ label: t('cat_remove'), bad: true, do: () => { cats.splice(i, 1); ui.cat = Math.max(0, i - 1); Frame.redraw(); } }];
  }
  const readCats = s => { cats = (s.categories || []).map(c => ({ id: c.id, nameFr: text(c.nameFr), nameEn: text(c.nameEn), icon: text(c.icon), order: text(c.order) })); keptCats = JSON.stringify(cats); };

  Frame.page({
    name: 'shop.editor.title', art: 'mod://skyzer_beyond/kit/art/comptoir.webp', obj: true, ui: { at: 'c:' }, ready: s => !!(s && s.list),
    state(s, ui, patch) {
      if (patch) { // la case « modèle » a changé, ou quelqu'un d'autre a modifié le catalogue
        if (patch.catalogVersion !== undefined && patch.catalogVersion !== version && !patch.categories) { version = patch.catalogVersion; list(); }
        return;
      }
      version = s.catalogVersion; q.page = s.list.page;
      if (s.msg) { Frame.say(Kit.t(MSG + s.msg), !s.msgOk); }
      if (s.msgOk && s.msg === 'categories_saved') { readCats(s); }
      if (s.article) {
        if (!form || !s.msg || s.msgOk) { take(ui, from(s.article), s.article.item); } // refusé : garder ce qui a été tapé
        if (s.msgOk && ui.at === 'new') { ui.at = 'c:' + s.article.category; q.category = s.article.category; ui.full = false; list(); }
      } else if (s.msg === 'deleted') { close(); ui.full = false; }
      const items = s.list.items || [];
      if (ui.at.startsWith('c:') && !ui.full && items.length && !form && asked !== items[0].id) { load(items[0].id); }
    },
    view(s, ui) {
      const show = (id, fn) => () => { ui.at = id; ui.full = false; fn(); }, all = s.categories || [];
      const v = { at: ui.at, status: t('articles', s.list.total), title: ui.at === 'c:' ? t('all') : (all.find(c => 'c:' + c.id === ui.at) || {}).name,
        nav: [{ id: 'c:', label: t('all'), do: show('c:', () => { q.category = ''; q.page = 0; close(); list(); }) }].concat(all.map(c => ({ id: 'c:' + c.id, label: c.name, do: show('c:' + c.id, () => { q.category = c.id; q.page = 0; close(); list(); }) })),
          ['-', { id: 'new', label: t('new'), do: show('new', () => take(ui, Object.assign({}, BLANK, { category: q.category || (all[0] ? all[0].id : '') }), null)) }, { id: 'cats', label: t('categories'), do: show('cats', () => { readCats(s); ui.cat = 0; }) }]) };
      if (ui.at === 'cats') { categories(s, ui, v); } else if (ui.at === 'new' || ui.full && form) { full(s, ui, v); } else { browse(s, ui, v); }
      return v;
    }
  });
})();
