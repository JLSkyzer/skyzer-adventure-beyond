/* Éditeur des Chroniques : la page prépare des brouillons, le serveur revalide et écrit tout. */
(function () {
  'use strict';
  var side = document.getElementById('side');
  var form = document.getElementById('form');
  var menu = document.getElementById('menu');
  var picker = document.getElementById('picker');
  var query = document.getElementById('query');
  var results = document.getElementById('results');
  var message = document.getElementById('message');

  var PALETTE = ['#1D9E75', '#fb923c', '#a855f7', '#38bdf8', '#ff7a45', '#fac775', '#ef4444', '#8b949e'];

  var state = null;
  var sel = { kind: 'chapter', id: '' };
  var draft = null, origin = '', saving = false;
  var onItem = null, shownChapter = null, confirming = '';

  var canvas = createCanvas(document.getElementById('canvas'), {
    editable: true,
    onSelect: function (id) { select('quest', id); },
    onMove: function (id, x, y) {
      var q = state.quests[id];
      Kit.send('quest.move', { id: id, x: x, y: y, revision: q.revision });
    },
    onLink: function (from, to) { Kit.send('link.add', { from: from, to: to }); },
    onUnlink: function (prerequisite, dependent) { Kit.send('link.remove', { from: dependent, to: prerequisite }); },
    onContext: openMenu
  });

  function t(key) { return Kit.t(key); }

  function tx(v) {
    if (!v) { return ''; }
    if (typeof v === 'string') { return v; }
    return v[Kit.lang] || v.en_us || v.fr_fr || '';
  }

  function copy(v) { return JSON.parse(JSON.stringify(v)); }

  function stored(kind, id) {
    if (!state) { return null; }
    if (kind === 'quest') { return (state.quests || {})[id] || null; }
    var list = kind === 'chapter' ? state.chapters : kind === 'group' ? state.groups : state.tables;
    return (list || []).filter(function (x) { return x.id === id; })[0] || null;
  }

  /* Le brouillon est gardé tant que l'élément n'a pas changé côté serveur. */
  function sync(force) {
    var current = stored(sel.kind, sel.id);
    if (!current) {
      if (draft && draft.isNew) { return false; }
      if (sel.kind === 'quest') { sel = { kind: 'chapter', id: state.chapter }; return sync(true); }
      if (sel.kind === 'chapter' && sel.id !== state.chapter) { sel.id = state.chapter; return sync(true); }
      draft = null;
      origin = '';
      return true;
    }
    var clean = copy(current);
    delete clean.iconStack;
    delete clean.example;
    delete clean.count;
    var signature = JSON.stringify(clean);
    if (!force && signature === origin) { return false; }
    // après notre propre enregistrement, la version du serveur fait foi (il complète les identifiants)
    draft = !force && !saving && draft && origin ? Forms.merge(JSON.parse(origin), draft, clean) : clean;
    saving = false;
    origin = signature;
    return true;
  }

  function select(kind, id) {
    sel = { kind: kind, id: id };
    confirming = '';
    message.textContent = '';
    sync(true);
    renderSide();
    renderForm();
    renderCanvas();
  }

  // ---------------------------------------------------------------- listes

  function listItem(kind, id, label, icon) {
    var e = Kit.el('div', { 'class': 'item' + (sel.kind === kind && sel.id === id ? ' on' : '') },
      icon ? Kit.icon(icon) : null, Kit.el('span', { text: label }));
    e.addEventListener('click', function () {
      if (kind === 'chapter') { Kit.send('chapter.open', { id: id }); }
      select(kind, id);
    });
    side.appendChild(e);
  }

  function freshId(prefix, list) {
    var n = 1;
    function taken(id) { return (list || []).some(function (x) { return x.id === id; }); }
    while (taken(prefix + n)) { n++; }
    return prefix + n;
  }

  function newDraft(kind, value) {
    sel = { kind: kind, id: value.id };
    draft = value;
    draft.isNew = true;
    origin = '';
    renderSide();
    renderForm();
  }

  function renderSide() {
    Forms.clear(side);
    Forms.section(side, 'chapters');
    (state.chapters || []).forEach(function (c) {
      listItem('chapter', c.id, tx(c.title) + ' (' + c.count + ')', c.iconStack);
    });
    side.appendChild(Forms.button(t('chronicles.editor.new_chapter'), '', function () {
      var group = (state.groups || [])[0];
      if (group) { Kit.send('chapter.create', { id: freshId('chapitre_', state.chapters), group: group.id }); }
    }));
    Forms.section(side, 'groups');
    (state.groups || []).forEach(function (g) { listItem('group', g.id, tx(g.title)); });
    side.appendChild(Forms.button(t('chronicles.editor.new_group'), '', function () {
      newDraft('group', { id: freshId('groupe_', state.groups), title: { fr_fr: 'Nouveau groupe', en_us: 'New group' },
        order: (state.groups || []).length + 1, color: PALETTE[0] });
    }));
    Forms.section(side, 'tables');
    (state.tables || []).forEach(function (x) { listItem('table', x.id, tx(x.title)); });
    side.appendChild(Forms.button(t('chronicles.editor.new_table'), '', function () {
      newDraft('table', { id: freshId('table_', state.tables), title: { fr_fr: 'Nouvelle table', en_us: 'New table' },
        entries: [{ weight: 1, rewards: [{ type: 'item', item: 'minecraft:bread', count: 1 }] }] });
    }));
    if ((state.broken || []).length) {
      Forms.section(side, 'broken');
      state.broken.forEach(function (f) { side.appendChild(Kit.el('div', { 'class': 'broken', text: f })); });
    }
  }

  // ---------------------------------------------------------------- canevas

  function renderCanvas() {
    var quests = state.quests || {}, links = [], view = {};
    Object.keys(quests).forEach(function (id) {
      var q = quests[id];
      view[id] = { x: q.x, y: q.y, size: q.size, shape: q.shape, color: q.color, border: q.border_color,
        iconStack: q.iconStack, status: 'available', objectives: [] };
      var deps = q.dependencies || {};
      (deps.quests || []).forEach(function (d) {
        if (quests[d]) { links.push({ from: d, to: id, done: true, any: deps.mode === 'any' }); }
      });
    });
    canvas.set({ quests: view, order: state.order || [], links: links, selected: sel.kind === 'quest' ? sel.id : null });
    if (state.chapter !== shownChapter) { shownChapter = state.chapter; canvas.recenter(); }
  }

  function openMenu(at) {
    Forms.clear(menu);
    if (at.id) {
      menu.appendChild(Forms.button(t('chronicles.editor.delete'), 'danger', function () {
        menu.hidden = true;
        Kit.send('quest.delete', { id: at.id });
      }));
    } else if (state.chapter) {
      menu.appendChild(Forms.button(t('chronicles.editor.new_quest'), 'seve', function () {
        menu.hidden = true;
        Kit.send('quest.create', { chapter: state.chapter, x: at.x, y: at.y });
      }));
    }
    menu.appendChild(Forms.button(t('chronicles.editor.cancel'), '', function () { menu.hidden = true; }));
    menu.style.left = at.sx + 'px';
    menu.style.top = at.sy + 'px';
    menu.hidden = false;
  }

  // ---------------------------------------------------------------- sélecteur d'objets

  function search(page) { Kit.send('items.search', { query: query.value, page: page }); }

  function pickItem(callback) {
    onItem = callback;
    picker.hidden = false;
    search(0);
  }

  function chosen(id, nbt) {
    picker.hidden = true;
    if (onItem) { onItem(id, nbt); }
    onItem = null;
    renderForm();
  }

  function renderResults(found) {
    Forms.clear(results);
    (found.items || []).forEach(function (it) {
      var cell = Kit.el('div', {}, Kit.icon(it.icon));
      cell.title = it.id;
      cell.addEventListener('click', function () { chosen(it.id, ''); });
      results.appendChild(cell);
    });
    document.getElementById('page').textContent = Kit.t('chronicles.editor.page', found.page + 1, found.pages);
    document.getElementById('prev').disabled = found.page <= 0;
    document.getElementById('next').disabled = found.page + 1 >= found.pages;
  }

  function itemField(parent, labelKey, obj, prop, nbtTarget) {
    var b = Forms.button(obj[prop] || t('chronicles.editor.pick_item'), '', function () {
      pickItem(function (id, nbt) {
        obj[prop] = id;
        if (nbtTarget) {
          if (nbt) { nbtTarget.nbt = nbt; } else { delete nbtTarget.nbt; }
        }
      });
    });
    Forms.row(parent, labelKey, b);
  }

  // ---------------------------------------------------------------- objectifs et récompenses

  /* Forme de départ de chaque type d'objectif. */
  function blankObjective(type) {
    var o = { type: type };
    if (type === 'item' || type === 'craft') { o.item = 'minecraft:oak_log'; o.count = 1; }
    if (type === 'kill') { o.entity = 'minecraft:zombie'; o.count = 1; }
    if (type === 'place' || type === 'break') { o.block = 'minecraft:stone'; o.count = 1; }
    if (type === 'visit_biome') { o.biome = 'minecraft:plains'; }
    if (type === 'visit_dimension') { o.dimension = 'minecraft:the_nether'; }
    if (type === 'visit_structure') { o.structure = 'minecraft:stronghold'; }
    if (type === 'advancement') { o.advancement = 'minecraft:story/mine_stone'; }
    if (type === 'xp_level') { o.level = 5; }
    return o;
  }

  var TARGETS = { item: ['item', 'tag'], craft: ['item', 'tag'], kill: ['entity', 'entity_tag'], place: ['block', 'block_tag'],
    break: ['block', 'block_tag'], visit_biome: ['biome', 'biome_tag'], visit_structure: ['structure', 'structure_tag'],
    visit_dimension: ['dimension'], advancement: ['advancement'] };

  function targetFields(parent, o) {
    var names = TARGETS[o.type];
    if (!names) { return; }
    var tagged = names.length > 1 && o[names[1]] !== undefined;
    var prop = tagged ? names[1] : names[0];
    if (names.length > 1) {
      parent.appendChild(Kit.el('div', { 'class': 'row' }, Forms.button(t('chronicles.editor.target_tag'), tagged ? 'on' : '',
        function () {
          var value = o[prop] || '';
          delete o[names[0]];
          delete o[names[1]];
          o[tagged ? names[0] : names[1]] = value;
          renderForm();
        })));
    }
    if (!tagged && (o.type === 'item' || o.type === 'craft')) {
      itemField(parent, 'target', o, prop, o.type === 'item' ? o : null);
    } else {
      Forms.text(parent, tagged ? 'target_tag' : 'target', o, prop);
    }
  }

  function objectiveBlock(list, index) {
    var o = list[index];
    var box = Kit.el('div', { 'class': 'block' });
    Forms.cycle(box, 'type', state.objectiveTypes, o.type, function (type) { list[index] = blankObjective(type); renderForm(); });
    targetFields(box, o);
    if (o.type === 'xp_level') { Forms.number(box, 'level', o, 'level'); }
    if (o.count !== undefined) { Forms.number(box, 'count', o, 'count'); }
    if (o.type === 'item') {
      Forms.toggle(box, 'consume', o, 'consume');
      Forms.text(box, 'nbt', o, 'nbt', true);
      Forms.toggle(box, 'strict_nbt', o, 'strict_nbt');
    }
    if (o.type === 'craft') {
      if (o.include_smelting === undefined) { o.include_smelting = true; }
      Forms.toggle(box, 'smelting', o, 'include_smelting');
    }
    Forms.text(box, 'objective_id', o, 'id', true);
    Forms.label(box, o);
    box.appendChild(Forms.button(t('chronicles.editor.remove'), 'danger', function () { list.splice(index, 1); renderForm(); }));
    return box;
  }

  function blankReward(type) {
    if (type === 'item') { return { type: type, item: 'minecraft:bread', count: 1 }; }
    if (type === 'eclats') { return { type: type, cents: 100 }; }
    if (type === 'xp') { return { type: type, points: 10 }; }
    if (type === 'command') { return { type: type, command: 'say {player}' }; }
    if (type === 'loot_table') { return { type: type, table: 'minecraft:chests/simple_dungeon' }; }
    if (type === 'reward_table') { return { type: type, table: ((state.tables || [])[0] || {}).id || '', rolls: 1 }; }
    return { type: type };
  }

  /* Champs d'une récompense : ceux qu'elle porte, quel que soit son type (aucun type inconnu n'est abîmé). */
  function rewardBlock(list, index, insideTable) {
    var r = list[index];
    var box = Kit.el('div', { 'class': 'block' });
    var types = (state.rewardTypes || []).filter(function (x) { return !(insideTable && x === 'reward_table'); });
    Forms.cycle(box, 'type', types, r.type, function (type) { list[index] = blankReward(type); renderForm(); });
    if (r.type === 'item') {
      itemField(box, 'target', r, 'item', r);
      Forms.number(box, 'count', r, 'count');
      Forms.text(box, 'nbt', r, 'nbt', true);
    } else if (r.type === 'reward_table') {
      Forms.cycle(box, 'table', (state.tables || []).map(function (x) { return x.id; }), r.table,
        function (id) { r.table = id; renderForm(); });
      if (r.rolls === undefined) { r.rolls = 1; }
      Forms.number(box, 'rolls', r, 'rolls');
    } else {
      Object.keys(r).forEach(function (k) {
        if (k === 'type') { return; }
        var label = k === 'table' ? 'loot_table' : k;
        var known = ['cents', 'points', 'levels', 'command', 'loot_table', 'rolls', 'count'].indexOf(label) >= 0;
        if (typeof r[k] === 'number') { Forms.number(box, known ? label : 'json', r, k); }
        else if (typeof r[k] === 'string') { Forms.text(box, known ? label : 'json', r, k); }
      });
    }
    box.appendChild(Forms.button(t('chronicles.editor.remove'), 'danger', function () { list.splice(index, 1); renderForm(); }));
    return box;
  }

  function rewardList(parent, list, insideTable) {
    list.forEach(function (r, i) { parent.appendChild(rewardBlock(list, i, insideTable)); });
    parent.appendChild(Forms.button(t('chronicles.editor.add'), 'seve', function () {
      list.push(blankReward('item'));
      renderForm();
    }));
  }

  // ---------------------------------------------------------------- formulaires

  function iconField(parent, obj) {
    if (!obj.icon) { obj.icon = { item: 'minecraft:book' }; }
    itemField(parent, 'icon', obj.icon, 'item', obj.icon);
  }

  function colorField(parent, labelKey, obj, prop, fallback) {
    if (obj[prop] === undefined) { obj[prop] = fallback; }
    Forms.text(parent, labelKey, obj, prop);
    var row = Kit.el('div', { 'class': 'row' });
    PALETTE.forEach(function (c) {
      var s = Kit.el('div', { 'class': 'swatch' });
      s.style.background = c;
      s.addEventListener('click', function () { obj[prop] = c; renderForm(); });
      row.appendChild(s);
    });
    parent.appendChild(row);
  }

  function actions(onSave, deleteAction, deletePayload, example) {
    var row = Kit.el('div', { 'class': 'row' }, Forms.button(t('chronicles.editor.save'), 'seve', onSave));
    if (!draft.isNew) {
      var key = deleteAction + sel.id;
      var label = confirming === key ? 'chronicles.editor.confirm_delete' : 'chronicles.editor.delete';
      row.appendChild(Forms.button(Kit.t(label), 'danger', function () {
        if (confirming !== key) { confirming = key; renderForm(); return; }
        confirming = '';
        Kit.send(deleteAction, deletePayload);
      }));
    }
    if (example) { form.appendChild(Kit.el('div', { 'class': 'warn', text: t('chronicles.editor.demo_delete') })); }
    form.appendChild(row);
  }

  function payload() {
    var out = copy(draft);
    delete out.isNew;
    return out;
  }

  function questForm() {
    var q = draft, original = state.quests[sel.id] || {};
    Forms.row(form, 'id', Kit.el('span', { text: q.id }));
    Forms.bilingual(form, q, 'title', ['title_fr', 'title_en']);
    Forms.bilingual(form, q, 'description', ['desc_fr', 'desc_en'], true);
    iconField(form, q);
    Forms.cycle(form, 'shape', state.shapes, q.shape || 'square', function (s) { q.shape = s; renderForm(); });
    Forms.number(form, 'size', q, 'size');
    colorField(form, 'color', q, 'color', PALETTE[0]);
    colorField(form, 'border_color', q, 'border_color', PALETTE[4]);
    Forms.toggle(form, 'hidden', q, 'hidden_until_unlocked');
    Forms.toggle(form, 'optional', q, 'optional');
    Forms.toggle(form, 'repeatable', q, 'repeatable', function () {
      if (q.repeatable && !(q.repeat_cooldown_seconds >= 60)) { q.repeat_cooldown_seconds = 60; }
      renderForm();
    });
    if (q.repeatable) { Forms.number(form, 'cooldown', q, 'repeat_cooldown_seconds'); }
    Forms.number(form, 'sets_act', q, 'sets_act');

    Forms.section(form, 'dependencies');
    var deps = original.dependencies || { mode: 'all', quests: [] };
    form.appendChild(Kit.el('div', { 'class': 'row' }, Forms.button(
      t(deps.mode === 'any' ? 'chronicles.editor.mode_any' : 'chronicles.editor.mode_all'), '', function () {
        Kit.send('link.mode', { id: q.id, mode: deps.mode === 'any' ? 'all' : 'any' });
      })));
    (deps.quests || []).forEach(function (d) {
      var other = (state.allQuests || []).filter(function (x) { return x.id === d; })[0];
      form.appendChild(Kit.el('div', { 'class': 'row' }, Kit.el('span', { text: d + (other ? ' — ' + tx(other.title) : '') }),
        Forms.button(t('chronicles.editor.remove'), 'danger', function () { Kit.send('link.remove', { from: q.id, to: d }); })));
    });

    Forms.section(form, 'objectives');
    q.objectives = q.objectives || [];
    q.objectives.forEach(function (o, i) { form.appendChild(objectiveBlock(q.objectives, i)); });
    form.appendChild(Forms.button(t('chronicles.editor.add'), 'seve', function () {
      q.objectives.push(blankObjective('checkbox'));
      renderForm();
    }));
    Forms.section(form, 'rewards');
    q.rewards = q.rewards || [];
    rewardList(form, q.rewards, false);

    actions(function () { saving = true; Kit.send('quest.save', { chapter: state.chapter, quest: payload() }); },
      'quest.delete', { id: q.id }, original.example);
  }

  function chapterForm() {
    var c = draft;
    Forms.row(form, 'id', Kit.el('span', { text: c.id }));
    Forms.bilingual(form, c, 'title', ['title_fr', 'title_en']);
    Forms.bilingual(form, c, 'description', ['desc_fr', 'desc_en'], true);
    iconField(form, c);
    Forms.cycle(form, 'group', (state.groups || []).map(function (g) { return g.id; }), c.group,
      function (id) { c.group = id; renderForm(); });
    Forms.number(form, 'act', c, 'act');
    Forms.number(form, 'order', c, 'order');
    Forms.toggle(form, 'hidden', c, 'hidden');
    actions(function () { saving = true; Kit.send('chapter.save', { chapter: payload() }); }, 'chapter.delete', { id: c.id });
  }

  function groupForm() {
    var g = draft;
    if (g.isNew) { Forms.text(form, 'id', g, 'id'); } else { Forms.row(form, 'id', Kit.el('span', { text: g.id })); }
    Forms.bilingual(form, g, 'title', ['title_fr', 'title_en']);
    Forms.number(form, 'order', g, 'order');
    colorField(form, 'color', g, 'color', PALETTE[0]);
    actions(function () {
      saving = true;
      Kit.send('group.save', { group: payload() });
      sel.id = g.id;
      delete draft.isNew;
    }, 'group.delete', { id: g.id });
  }

  function tableForm() {
    var x = draft;
    if (x.isNew) { Forms.text(form, 'id', x, 'id'); } else { Forms.row(form, 'id', Kit.el('span', { text: x.id })); }
    Forms.bilingual(form, x, 'title', ['title_fr', 'title_en']);
    x.entries = x.entries || [];
    x.entries.forEach(function (entry, i) {
      Forms.section(form, 'entry');
      Forms.number(form, 'weight', entry, 'weight');
      rewardList(form, entry.rewards, true);
      form.appendChild(Forms.button(t('chronicles.editor.remove'), 'danger', function () { x.entries.splice(i, 1); renderForm(); }));
    });
    form.appendChild(Kit.el('div', { 'class': 'row' }, Forms.button(t('chronicles.editor.add'), 'seve', function () {
      x.entries.push({ weight: 1, rewards: [blankReward('item')] });
      renderForm();
    })));
    actions(function () {
      saving = true;
      Kit.send('table.save', { table: payload() });
      sel.id = x.id;
      delete draft.isNew;
    }, 'table.delete', { id: x.id });
  }

  function renderForm() {
    var scroll = form.scrollTop;
    Forms.clear(form);
    if (!draft) { return; }
    if (sel.kind === 'quest') { questForm(); }
    else if (sel.kind === 'chapter') { chapterForm(); }
    else if (sel.kind === 'group') { groupForm(); }
    else { tableForm(); }
    form.scrollTop = scroll;
  }

  // ---------------------------------------------------------------- état

  function render(next) {
    if (!next || !next.chapters) { return; }
    var previousChapter = state ? state.chapter : null;
    state = next;
    if (!sel.id || (previousChapter !== state.chapter && sel.kind !== 'group' && sel.kind !== 'table')) {
      sel = { kind: 'chapter', id: state.chapter };
      origin = '';
      draft = null;
    }
    var changed = sync(false);
    renderSide();
    if (changed) { renderForm(); }
    renderCanvas();
    if (state.tooBig) { message.textContent = Kit.t('chronicles.editor.too_big'); }
  }

  Kit.onState(render);
  Kit.onPatch(function (patch, next) {
    if (patch.message) {
      saving = false;
      var key = patch.message.key;
      message.textContent = Kit.t(key) + (patch.message.detail ? ' (' + patch.message.detail + ')' : '');
      message.title = message.textContent;
    }
    if (patch.search) { renderResults(next.search); }
    if (patch.hand) { chosen(next.hand.id, next.hand.nbt); }
  });

  query.addEventListener('input', function () { search(0); });
  document.getElementById('hand').addEventListener('click', function () { Kit.send('items.from_hand', {}); });
  document.getElementById('closePicker').addEventListener('click', function () { picker.hidden = true; onItem = null; });
  document.getElementById('prev').addEventListener('click', function () { search(state.search.page - 1); });
  document.getElementById('next').addEventListener('click', function () { search(state.search.page + 1); });
  document.getElementById('recenter').addEventListener('click', function () { canvas.recenter(); });
  document.getElementById('back').addEventListener('click', function () { Kit.send('kit:open', { screen: 'book' }); });
})();
