(function () {
  'use strict';
  // La page ne décide de rien : elle propose des réglages, le serveur les valide ou les refuse en entier.
  var OP_PREFIX = 'vigie.ui.op.';
  var OPS = ['lt', 'le', 'eq', 'ge', 'gt'];
  var MAX_NETWORK_PAGES = 10;
  var PAGE_SIZE = 30;

  var server = {};      // dernier état reçu
  var draft = null;     // réglages en cours de saisie (avec leurs icônes)
  var dirty = false;
  var search = { target: null, source: 'network', seq: 0, text: '', page: 0, found: [], seen: {}, serverText: false };
  var timer = null;

  function $(id) { return document.getElementById(id); }
  function clear(n) { while (n.firstChild) { n.removeChild(n.firstChild); } }
  function clone(o) { return JSON.parse(JSON.stringify(o)); }
  function norm(s) { return String(s || '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim(); }
  function digits(v) { return String(v).replace(/[^0-9]/g, '').slice(0, 15); }

  // ---------------------------------------------------------------- brouillon
  function load(s) {
    var set = s.settings || {};
    draft = {
      conditions: (set.conditions || []).map(function (c, i) {
        return { item: clone(c.item), op: c.op, threshold: String(c.threshold), icon: (s.icons || [])[i] || null };
      }),
      combinator: set.combinator || 'and', mode: set.mode || 'binary',
      analogItem: set.analogItem ? clone(set.analogItem) : null, analogIcon: s.analogIcon || null,
      analogMin: String(set.analogMin === undefined ? 0 : set.analogMin),
      analogMax: String(set.analogMax === undefined ? 1000 : set.analogMax),
      intervalTicks: String(set.intervalTicks === undefined ? 20 : set.intervalTicks)
    };
    dirty = false;
  }

  function payload() {
    var set = {
      conditions: draft.conditions.map(function (c) {
        return { item: c.item, op: c.op, threshold: Number(c.threshold || 0) };
      }),
      combinator: draft.combinator, mode: draft.mode,
      analogMin: Number(draft.analogMin || 0), analogMax: Number(draft.analogMax || 0),
      intervalTicks: Number(draft.intervalTicks || 0)
    };
    if (draft.analogItem) { set.analogItem = draft.analogItem; }
    return { settings: set };
  }

  function changed() { dirty = true; message('', false); renderCounts(); }

  // ---------------------------------------------------------------- écran principal
  function button(text, cls, onClick) {
    var b = Kit.el('button', { 'class': 'kit-btn ' + (cls || ''), text: text });
    b.addEventListener('click', onClick);
    return b;
  }

  function number(value, cls, set) {
    var i = Kit.el('input', { 'class': 'kit-input num ' + (cls || ''), type: 'text', inputmode: 'numeric', maxlength: '15' });
    i.value = value;
    i.addEventListener('input', function () { var v = digits(i.value); if (v !== i.value) { i.value = v; } set(v); changed(); });
    i.addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { save(); } });
    return i;
  }

  function itemButton(item, icon, target) {
    var b = Kit.el('button', { 'class': 'kit-btn pick' });
    if (icon) { b.appendChild(Kit.icon(icon)); }
    b.appendChild(Kit.el('span', { 'class': 'nm', text: item ? (icon && icon.name) || item.item : Kit.t('vigie.ui.pick') }));
    b.addEventListener('click', function () { openPicker(target); });
    return b;
  }

  function matchButton(item) {
    var strict = !!item.strict;
    var b = button(strict ? Kit.t('vigie.ui.match.strict') : Kit.t('vigie.ui.match.id'), strict ? 'on' : '', function () {
      item.strict = !strict;
      changed();
      renderEditor();
    });
    b.disabled = !!item.tooBig;
    return b;
  }

  function conditionRow(c, i) {
    var op = button(Kit.t(OP_PREFIX + c.op), 'op', function () {
      c.op = OPS[(OPS.indexOf(c.op) + 1) % OPS.length];
      changed();
      renderEditor();
    });
    var remove = button(Kit.t('vigie.ui.remove'), 'danger', function () {
      draft.conditions.splice(i, 1);
      changed();
      renderEditor();
    });
    return Kit.el('div', { 'class': 'cond' }, itemButton(c.item, c.icon, i), matchButton(c.item), op,
      number(c.threshold, '', function (v) { c.threshold = v; }), remove,
      Kit.el('div', { 'class': 'stock', id: 'stock' + i }));
  }

  function line(label) {
    var l = Kit.el('div', { 'class': 'line' }, Kit.el('span', { 'class': 'lbl', text: label }));
    for (var i = 1; i < arguments.length; i++) { if (arguments[i]) { l.appendChild(arguments[i]); } }
    return l;
  }

  function renderEditor() {
    if (!draft) { return; }
    var root = $('editor');
    clear(root);
    var analog = draft.mode === 'analog';
    root.appendChild(line(Kit.t('vigie.ui.mode'),
      button(Kit.t('vigie.ui.mode.binary'), analog ? '' : 'on', function () { draft.mode = 'binary'; changed(); renderEditor(); }),
      button(Kit.t('vigie.ui.mode.analog'), analog ? 'on' : '', function () { draft.mode = 'analog'; changed(); renderEditor(); })));
    if (analog) {
      var a = draft.analogItem;
      root.appendChild(line(Kit.t('vigie.ui.analog.item'), itemButton(a, draft.analogIcon, 'analog'), a ? matchButton(a) : null,
        Kit.el('div', { 'class': 'stock', id: 'stockAnalog' })));
      root.appendChild(line(Kit.t('vigie.ui.analog.min'), number(draft.analogMin, '', function (v) { draft.analogMin = v; }),
        Kit.el('span', { 'class': 'lbl', text: Kit.t('vigie.ui.analog.max') }),
        number(draft.analogMax, '', function (v) { draft.analogMax = v; })));
    }
    root.appendChild(line(Kit.t('vigie.ui.conditions'),
      button(draft.combinator === 'and' ? Kit.t('vigie.ui.and') : Kit.t('vigie.ui.or'), 'on', function () {
        draft.combinator = draft.combinator === 'and' ? 'or' : 'and';
        changed();
        renderEditor();
      })));
    if (!draft.conditions.length) {
      root.appendChild(Kit.el('p', { 'class': 'hint', text: analog ? Kit.t('vigie.ui.hint.analog') : Kit.t('vigie.ui.hint.empty') }));
    }
    draft.conditions.forEach(function (c, i) { root.appendChild(conditionRow(c, i)); });
    if (draft.conditions.length < (server.maxConditions || 8)) {
      root.appendChild(line('', button(Kit.t('vigie.ui.add'), 'seve', function () { openPicker(draft.conditions.length); })));
    }
    root.appendChild(line(Kit.t('vigie.ui.interval'),
      number(draft.intervalTicks, 'small', function (v) { draft.intervalTicks = v; }),
      Kit.el('span', { 'class': 'lbl', text: Kit.t('vigie.ui.interval.min', server.minInterval || 5) })));
    renderCounts();
  }

  // Les quantités suivent les réglages enregistrés : elles disparaissent dès que le brouillon diffère.
  function renderCounts() {
    if (!draft) { return; }
    var counts = server.counts || [];
    function show(id, i) {
      var e = $(id);
      if (e) { e.textContent = !dirty && server.online && counts[i] !== undefined ? Kit.t('vigie.ui.count', counts[i]) : ''; }
    }
    draft.conditions.forEach(function (c, i) { show('stock' + i, i); });
    show('stockAnalog', draft.conditions.length);
  }

  function renderStatus() {
    var o = $('online');
    o.textContent = server.online ? Kit.t('vigie.ui.online') : Kit.t('vigie.ui.offline');
    o.className = server.online ? 'on' : 'off';
    $('signal').textContent = Kit.t('vigie.ui.signal', server.signal || 0);
  }

  function message(text, error) {
    var m = $('msg');
    m.textContent = text;
    m.className = error ? 'err' : '';
  }

  function save() {
    message('', false);
    Kit.send('save', payload());
  }

  // ---------------------------------------------------------------- sélecteur d'objet
  function openPicker(target) {
    search.target = target;
    $('main').hidden = true;
    $('picker').hidden = false;
    $('q').value = '';
    runSearch();
    $('q').focus();
  }

  function closePicker() {
    clearTimeout(timer);
    search.seq++;
    $('picker').hidden = true;
    $('main').hidden = false;
    renderEditor();
  }

  function runSearch() {
    search.seq++;
    search.text = $('q').value.slice(0, 64);
    search.page = 0;
    search.found = [];
    search.seen = {};
    search.serverText = false;
    $('tabNetwork').className = 'kit-btn' + (search.source === 'network' ? ' on' : '');
    $('tabRegistry').className = 'kit-btn' + (search.source === 'registry' ? ' on' : '');
    renderResults(false);
    ask(0);
  }

  // Réseau : le serveur ne connaît que les noms anglais, la page filtre donc elle-même sur les noms traduits reçus.
  function ask(page) {
    var local = search.source === 'network' && !search.serverText;
    Kit.send('search', { seq: search.seq, source: search.source, text: local ? '' : search.text, page: page });
  }

  function onResults(r) {
    if (r.seq !== search.seq || $('picker').hidden) { return; }
    var needle = norm(search.text);
    var local = r.source === 'network' && !search.serverText;
    (r.entries || []).forEach(function (e) {
      var key = e.id + ' ' + (e.nbt || '');
      if (search.seen[key]) { return; }
      if (local && needle && norm(((e.icon && e.icon.name) || '') + ' ' + e.id).indexOf(needle) < 0) { return; }
      search.seen[key] = true;
      search.found.push(e);
    });
    search.page = r.page;
    var more = !!r.more;
    if (local && needle && search.found.length < PAGE_SIZE) {
      if (more && r.page + 1 < MAX_NETWORK_PAGES) { ask(r.page + 1); renderResults(false); return; }
      if (!search.found.length) { search.serverText = true; ask(0); return; }
    }
    renderResults(more && !(local && needle));
  }

  function renderResults(more) {
    var root = $('results');
    clear(root);
    search.found.forEach(function (e) {
      var b = Kit.el('button', { 'class': 'kit-btn res' }, e.icon ? Kit.icon(e.icon) : null,
        Kit.el('span', { 'class': 'nm', text: (e.icon && e.icon.name) || e.id }),
        e.count !== undefined ? Kit.el('span', { 'class': 'ct', text: String(e.count) }) : null);
      b.addEventListener('click', function () { choose(e); });
      root.appendChild(b);
    });
    if (!search.found.length) {
      root.appendChild(Kit.el('div', { 'class': 'empty', text: Kit.t('vigie.ui.results.empty') }));
    }
    $('more').hidden = !more;
    $('count').textContent = String(search.found.length);
  }

  function choose(e) {
    var item = { item: e.id, strict: false };
    if (e.nbt) { item.nbt = e.nbt; }
    if (search.target === 'analog') {
      if (draft.analogItem) { item.strict = draft.analogItem.strict; }
      draft.analogItem = item;
      draft.analogIcon = e.icon;
    } else if (search.target < draft.conditions.length) {
      var c = draft.conditions[search.target];
      item.strict = c.item.strict;
      c.item = item;
      c.icon = e.icon;
    } else {
      draft.conditions.push({ item: item, op: 'gt', threshold: '0', icon: e.icon });
    }
    // un objet au NBT trop gros ne peut être suivi qu'en « toutes variantes »
    if (e.tooBig) { item.strict = false; item.tooBig = true; }
    dirty = true;
    closePicker();
  }

  // ---------------------------------------------------------------- jeu -> page
  function apply(s) {
    server = s;
    load(s);
    renderStatus();
    renderEditor();
  }

  Kit.onState(apply);

  Kit.onPatch(function (p, s) {
    server = s;
    if (p.settings) {
      load(s);
      if ($('picker').hidden) { renderEditor(); }
    }
    if (p.results) { onResults(p.results); }
    if (p.saved !== undefined) { message(Kit.t('vigie.ui.saved'), false); }
    if (p.errorAt !== undefined || p.error) { message(s.error ? Kit.t(s.error) : '', true); }
    renderStatus();
    renderCounts();
  });

  $('save').addEventListener('click', save);
  $('close').addEventListener('click', function () { Kit.send('kit:close', {}); });
  $('back').addEventListener('click', closePicker);
  $('more').addEventListener('click', function () { $('more').hidden = true; ask(search.page + 1); });
  $('tabNetwork').addEventListener('click', function () { search.source = 'network'; runSearch(); });
  $('tabRegistry').addEventListener('click', function () { search.source = 'registry'; runSearch(); });
  $('q').addEventListener('input', function () { clearTimeout(timer); search.seq++; timer = setTimeout(runSearch, 300); });
})();
