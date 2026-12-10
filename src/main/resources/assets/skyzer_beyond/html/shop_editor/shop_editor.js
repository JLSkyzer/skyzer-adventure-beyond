(function () {
  'use strict';
  // Éditeur du catalogue : la page ne décide de rien, elle envoie des champs de texte ; le serveur valide, écrit, recharge.
  var MSG_PREFIX = 'shop.editor.msg.';
  var NS_PREFIX = 'shop.editor.';
  var REP_ORDERS = ['', 'seve', 'engrenage', 'etoiles'];

  var form = {};            // champs de l'article en cours (textes tels que saisis)
  var query = { text: '', category: '', page: 0 };
  var categories = [];
  var selectedId = '';
  var catRows = [];         // mode catégories
  var inCats = false;
  var inMarket = false;
  var els = {};
  var built = false;

  function $(id) { return document.getElementById(id); }
  function clear(n) { while (n.firstChild) { n.removeChild(n.firstChild); } }

  function centsToText(c) {
    if (c === undefined || c === null) { return ''; }
    var d = String(c % 100); if (d.length < 2) { d = '0' + d; }
    return Math.floor(c / 100) + '.' + d;
  }

  function blankForm() {
    return { id: '', match: 'strict', buy: '', sell: '', stock: '', limit: '', repOrder: '', repTier: '0', category: categories.length ? categories[0].id : '',
      order: '0', nameFr: '', nameEn: '', descFr: '', descEn: '', acceptDamaged: false, acceptEnchanted: false,
      marketRef: '', marketRecovery: '', marketFloor: '', marketDisabled: false };
  }

  function fromArticle(a) {
    return { id: a.id, match: a.match || 'strict', buy: centsToText(a.buy), sell: centsToText(a.sell),
      stock: a.stock === undefined ? '' : String(a.stock), limit: a.limit === undefined ? '' : String(a.limit),
      repOrder: a.repOrder || '', repTier: a.repTier === undefined ? '0' : String(a.repTier), category: a.category,
      order: String(a.order || 0), nameFr: a.nameFr || '', nameEn: a.nameEn || '', descFr: a.descFr || '', descEn: a.descEn || '',
      acceptDamaged: !!a.acceptDamaged, acceptEnchanted: !!a.acceptEnchanted,
      marketRef: a.marketRef === undefined ? '' : String(a.marketRef),
      marketRecovery: a.marketRecovery === undefined ? '' : String(a.marketRecovery),
      marketFloor: a.marketFloor === undefined ? '' : String(a.marketFloor), marketDisabled: !!a.marketDisabled };
  }

  // ---------------------------------------------------------------- éléments de formulaire
  function field(labelText, control, width) {
    var f = Kit.el('div', { 'class': 'f' }, Kit.el('div', { 'class': 'lbl', text: labelText }), control);
    f.style.width = width + 'px';
    return f;
  }

  function textInput(key, max) {
    var i = Kit.el('input', { 'class': 'kit-input', maxlength: String(max), type: 'text' });
    i.value = form[key] || '';
    i.addEventListener('input', function () { form[key] = i.value; });
    return i;
  }

  function cycler(key, options, label) {
    var b = Kit.el('button', { 'class': 'kit-btn cycle' });
    function show() {
      var o = options().filter(function (x) { return x.v === form[key]; })[0];
      b.textContent = o ? label(o) : form[key];
    }
    b.addEventListener('click', function () {
      var list = options();
      var at = 0;
      list.forEach(function (x, i) { if (x.v === form[key]) { at = i; } });
      form[key] = list[(at + 1) % list.length].v;
      show();
    });
    show();
    return b;
  }

  function toggle(key, labelText) {
    var b = Kit.el('button', { 'class': 'kit-btn tog', text: labelText });
    function show() { b.className = 'kit-btn tog' + (form[key] ? ' on' : ''); }
    b.addEventListener('click', function () { form[key] = !form[key]; show(); });
    show();
    return b;
  }

  function row() {
    var r = Kit.el('div', { 'class': 'r' });
    for (var i = 0; i < arguments.length; i++) { r.appendChild(arguments[i]); }
    return r;
  }

  // Réglages du marché vivant pour cet article : une seconde face du formulaire (les 240 unités ne tiennent pas plus).
  function buildMarket(root) {
    root.appendChild(row(
      field(Kit.t('shop.editor.market_ref'), textInput('marketRef', 10), 90),
      field(Kit.t('shop.editor.market_recovery'), textInput('marketRecovery', 3), 60),
      field(Kit.t('shop.editor.market_floor'), textInput('marketFloor', 3), 50),
      field(Kit.t('shop.editor.market_off'), toggle('marketDisabled', Kit.t('shop.editor.market_disabled')), 72)));
    root.appendChild(Kit.el('div', { 'class': 'lbl', text: Kit.t('shop.editor.market_hint') }));
  }

  function buildForm() {
    var root = els.form;
    clear(root);
    $('marketBtn').className = 'kit-btn' + (inMarket ? ' on' : '');
    if (inMarket) { buildMarket(root); return; }
    var catOptions = function () { return categories.map(function (c) { return { v: c.id, n: c.name }; }); };
    var matchOptions = function () { return [{ v: 'strict', n: Kit.t('shop.editor.match_strict') }, { v: 'id', n: Kit.t('shop.editor.match_id') }]; };
    var repOptions = function () {
      return REP_ORDERS.map(function (o) { return { v: o, n: o === '' ? Kit.t('shop.editor.rep_none') : Kit.t(NS_PREFIX + o) }; });
    };
    var name = function (o) { return o.n; };
    root.appendChild(row(
      field(Kit.t('shop.editor.id'), textInput('id', 48), 80),
      field(Kit.t('shop.editor.category'), cycler('category', catOptions, name), 90),
      field(Kit.t('shop.editor.order'), textInput('order', 7), 36),
      field(Kit.t('shop.editor.match'), cycler('match', matchOptions, name), 66)));
    root.appendChild(row(
      field(Kit.t('shop.editor.name_fr'), textInput('nameFr', 64), 140),
      field(Kit.t('shop.editor.name_en'), textInput('nameEn', 64), 140)));
    root.appendChild(row(
      field(Kit.t('shop.editor.desc_fr'), textInput('descFr', 256), 140),
      field(Kit.t('shop.editor.desc_en'), textInput('descEn', 256), 140)));
    root.appendChild(row(
      field(Kit.t('shop.editor.buy'), textInput('buy', 20), 68),
      field(Kit.t('shop.editor.sell'), textInput('sell', 20), 68),
      field(Kit.t('shop.editor.stock'), textInput('stock', 10), 68),
      field(Kit.t('shop.editor.limit'), textInput('limit', 7), 68)));
    root.appendChild(row(
      field(Kit.t('shop.editor.rep_order'), cycler('repOrder', repOptions, name), 80),
      field(Kit.t('shop.editor.rep_tier'), textInput('repTier', 2), 36),
      field(Kit.t('shop.editor.accepts'), toggle('acceptDamaged', Kit.t('shop.editor.damaged')), 78),
      field('\u00a0', toggle('acceptEnchanted', Kit.t('shop.editor.enchanted')), 78)));
  }

  // ---------------------------------------------------------------- liste
  function renderList(list) {
    var rows = els.rows;
    clear(rows);
    var items = (list && list.items) || [];
    if (!items.length) { rows.appendChild(Kit.el('div', { id: 'empty', text: Kit.t('shop.editor.empty') })); }
    items.forEach(function (a) {
      var price = a.buy !== undefined ? Kit.money(a.buy, Kit.lang) : (a.sell !== undefined ? Kit.money(a.sell, Kit.lang) : '');
      var r = Kit.el('div', { 'class': 'row' + (a.id === selectedId ? ' sel' : '') }, a.item ? Kit.icon(a.item) : null,
        Kit.el('div', { 'class': 'nm', text: a.name }), Kit.el('div', { 'class': 'pr', text: price }));
      r.addEventListener('click', function () { els.msg.textContent = ''; selectedId = a.id; Kit.send('load', { id: a.id, text: query.text, category: query.category, page: query.page }); });
      rows.appendChild(r);
    });
    var pages = (list && list.pages) || 1, page = (list && list.page) || 0;
    query.page = page;
    els.pageNo.textContent = (page + 1) + ' / ' + pages;
    els.prev.disabled = page <= 0;
    els.next.disabled = page >= pages - 1;
  }

  function categoryLabel() {
    var c = categories.filter(function (x) { return x.id === query.category; })[0];
    return c ? c.name : Kit.t('shop.editor.all');
  }

  function requestList(resetPage) {
    if (resetPage) { query.page = 0; }
    Kit.send('list', { text: query.text, category: query.category, page: query.page });
  }

  // ---------------------------------------------------------------- catégories
  function renderCats() {
    var root = els.catsform;
    clear(root);
    catRows.forEach(function (c, idx) {
      function inp(k, max, ph) {
        var i = Kit.el('input', { 'class': 'kit-input', maxlength: String(max), type: 'text', title: ph });
        i.value = c[k] === undefined ? '' : String(c[k]);
        i.addEventListener('input', function () { c[k] = i.value; });
        return i;
      }
      var del = Kit.el('button', { 'class': 'kit-btn danger small', text: '\u00d7', title: Kit.t('shop.editor.cat_remove') });
      del.addEventListener('click', function () { catRows.splice(idx, 1); renderCats(); });
      var r = Kit.el('div', { 'class': 'cr' }, inp('id', 48, Kit.t('shop.editor.id')), inp('nameFr', 64, Kit.t('shop.editor.name_fr')),
        inp('nameEn', 64, Kit.t('shop.editor.name_en')), inp('icon', 64, Kit.t('shop.editor.cat_icon')), inp('order', 7, Kit.t('shop.editor.order')), del);
      r.lastChild.style.flex = 'none';
      root.appendChild(r);
    });
    var add = Kit.el('button', { 'class': 'kit-btn small', text: Kit.t('shop.editor.cat_add') });
    add.addEventListener('click', function () { catRows.push({ id: '', nameFr: '', nameEn: '', icon: 'minecraft:chest', order: '0' }); renderCats(); });
    var back = Kit.el('button', { 'class': 'kit-btn small', text: Kit.t('shop.editor.back') });
    back.addEventListener('click', function () { setCatsMode(false); });
    root.appendChild(Kit.el('div', { 'class': 'tools' }, add, back));
  }

  function setCatsMode(on) {
    inCats = on;
    els.form.hidden = on;
    els.catsform.hidden = !on;
    if (on) {
      catRows = categories.map(function (c) { return { id: c.id, nameFr: c.nameFr, nameEn: c.nameEn, icon: c.icon, order: String(c.order) }; });
      renderCats();
    }
  }

  // ---------------------------------------------------------------- état du serveur
  function showMsg(s) {
    if (s.msg) {
      els.msg.textContent = Kit.t(MSG_PREFIX + s.msg);
      els.msg.className = s.msgOk ? '' : 'err';
    }
  }

  function showTemplate(s) {
    var tpl = s.template;
    els.tplName.textContent = tpl && tpl.name ? tpl.name + ' (' + tpl.id + ')' : Kit.t('shop.editor.template_none');
    els.tplName.className = tpl && tpl.name ? '' : 'none';
  }

  function apply(s) {
    categories = s.categories || categories;
    els.catBtn.textContent = categoryLabel();
    var rebuild = !built || !!s.article;
    if (s.article) { form = fromArticle(s.article); selectedId = s.article.id; }
    if (!built && !s.article) { form = blankForm(); }
    if (rebuild && !inCats) { buildForm(); }
    built = true;
    renderList(s.list);
    showTemplate(s);
    showMsg(s);
  }

  Kit.onState(apply);
  Kit.onPatch(function (p, s) {
    if (p.template !== undefined) { showTemplate(s); }
    if (p.catalogVersion !== undefined && !p.categories) { requestList(false); }
  });

  document.addEventListener('DOMContentLoaded', function () {
    els = { form: $('form'), catsform: $('catsform'), rows: $('rows'), pageNo: $('pageNo'), prev: $('prev'), next: $('next'),
      catBtn: $('catBtn'), tplName: $('tplName'), msg: $('msg') };
    form = blankForm();
    els.prev.textContent = '◂';
    els.next.textContent = '▸';
    $('q').addEventListener('input', function () { els.msg.textContent = ''; query.text = $('q').value; requestList(true); });
    els.catBtn.addEventListener('click', function () {
      var ids = [''].concat(categories.map(function (c) { return c.id; }));
      query.category = ids[(ids.indexOf(query.category) + 1) % ids.length];
      els.catBtn.textContent = categoryLabel();
      requestList(true);
    });
    els.prev.addEventListener('click', function () { query.page = Math.max(0, query.page - 1); requestList(false); });
    els.next.addEventListener('click', function () { query.page += 1; requestList(false); });
    $('newBtn').addEventListener('click', function () { els.msg.textContent = ''; selectedId = ''; form = blankForm(); setCatsMode(false); buildForm(); requestList(false); });
    $('save').addEventListener('click', function () {
      if (inCats) {
        Kit.send('save_categories', { categories: catRows.map(function (c) {
          return { id: c.id, nameFr: c.nameFr, nameEn: c.nameEn, icon: c.icon, order: c.order };
        }) });
        return;
      }
      Kit.send('save', { article: form, text: query.text, category: query.category, page: query.page });
    });
    $('del').addEventListener('click', function () {
      if (selectedId) { Kit.send('delete', { id: selectedId, text: query.text, category: query.category, page: query.page }); }
    });
    $('catsBtn').addEventListener('click', function () { setCatsMode(!inCats); });
    $('marketBtn').addEventListener('click', function () {
      inMarket = inCats ? true : !inMarket;
      if (inCats) { setCatsMode(false); }
      buildForm();
    });
  });
})();
