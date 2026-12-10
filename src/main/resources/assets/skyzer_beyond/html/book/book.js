/* Livre des Chroniques. L'état vient du serveur ; la page n'affiche et ne demande que ce qu'il permet. */
(function () {
  'use strict';
  var chaptersEl = document.getElementById('chapters');
  var sheet = document.getElementById('sheet');
  var claimAll = document.getElementById('claimAll');
  var edit = document.getElementById('edit');
  var selected = null, shownChapter = null;
  var canvas = createCanvas(document.getElementById('canvas'), {
    onSelect: function (id) { selected = id; renderSheet(Kit.state); }
  });

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function tx(v) {
    if (!v) { return ''; }
    if (typeof v === 'string') { return v; }
    return v[Kit.lang] || v.en_us || v.fr_fr || '';
  }

  function colorOf(v) { return /^#[0-9a-fA-F]{6}$/.test(v || '') ? v : '#c9850a'; }

  function actColor(act) { return act === 3 ? '#a855f7' : act === 2 ? '#fb923c' : '#1D9E75'; }

  function chapterRow(state, c) {
    var current = state.chapter && state.chapter.id === c.id;
    var row = Kit.el('div', { 'class': 'chapter' + (current ? ' on' : '') },
      c.icon ? Kit.icon(c.icon) : null,
      Kit.el('span', { 'class': 'name', text: tx(c.title) }),
      Kit.el('span', { 'class': 'count', text: c.done + '/' + c.count }));
    row.addEventListener('click', function () { selected = null; Kit.send('chapter.open', { chapter: c.id }); });
    return row;
  }

  function renderChapters(state) {
    clear(chaptersEl);
    var list = state.chapters || [], shown = {};
    (state.groups || []).forEach(function (g) {
      var inside = list.filter(function (c) { return c.group === g.id; });
      if (!inside.length) { return; }
      var head = Kit.el('div', { 'class': 'group', text: tx(g.title) });
      head.style.color = colorOf(g.color);
      chaptersEl.appendChild(head);
      inside.forEach(function (c) { shown[c.id] = true; chaptersEl.appendChild(chapterRow(state, c)); });
    });
    list.forEach(function (c) { if (!shown[c.id]) { chaptersEl.appendChild(chapterRow(state, c)); } });
    if (!list.length) { chaptersEl.appendChild(Kit.el('div', { 'class': 'hint', text: Kit.t('chronicles.ui.empty') })); }
  }

  function active(q) { return q.status === 'available' || q.status === 'in_progress'; }

  function button(label, cls, fn) {
    var b = Kit.el('button', { 'class': 'kit-btn ' + cls, text: label });
    b.addEventListener('click', fn);
    return b;
  }

  function objectiveRow(id, q, o) {
    var done = o.current >= o.required;
    var verb = 'chronicles.ui.objective.' + (o.type === 'item' && o.consume ? 'deliver' : o.type);
    var what = o.label || (Kit.t(verb) + (o.target ? ' : ' + o.target : ''));
    if (typeof what !== 'string') { what = tx(what); }
    var row = Kit.el('div', { 'class': 'objective' + (done ? ' done' : '') },
      Kit.el('span', { 'class': 'what', text: what }),
      Kit.el('span', { 'class': 'num', text: o.current + '/' + o.required }));
    if (active(q) && !done && o.type === 'checkbox') {
      row.appendChild(button(Kit.t('chronicles.ui.check'), 'seve', function () {
        Kit.send('objective.check', { quest: id, index: o.index });
      }));
    }
    if (active(q) && !done && o.consume) {
      row.appendChild(button(Kit.t('chronicles.ui.deliver'), 'seve', function () {
        Kit.send('objective.deliver', { quest: id, index: o.index });
      }));
    }
    return row;
  }

  function renderSheet(state) {
    clear(sheet);
    var q = state && state.chapter && selected ? (state.chapter.quests || {})[selected] : null;
    if (!q) {
      if (state && state.chapter) {
        sheet.appendChild(Kit.el('h2', { text: tx(state.chapter.title) }));
        sheet.appendChild(Kit.el('div', { 'class': 'desc', text: tx(state.chapter.description) }));
      }
      sheet.appendChild(Kit.el('div', { 'class': 'hint', text: Kit.t('chronicles.ui.pick') }));
      return;
    }
    var id = selected, status = 'chronicles.ui.' + q.status, tags = [Kit.t(status)];
    if (q.suggested) { tags.push(Kit.t('chronicles.ui.suggested')); }
    if (q.optional) { tags.push(Kit.t('chronicles.ui.optional')); }
    if (q.repeatable) { tags.push(Kit.t('chronicles.ui.repeatable')); }
    sheet.appendChild(Kit.el('h2', { text: tx(q.title) }));
    sheet.appendChild(Kit.el('div', { 'class': 'state', text: tags.join(' · ') }));
    sheet.appendChild(Kit.el('div', { 'class': 'desc', text: tx(q.description) }));
    sheet.appendChild(Kit.el('h3', { text: Kit.t('chronicles.ui.objectives') }));
    (q.objectives || []).forEach(function (o) { sheet.appendChild(objectiveRow(id, q, o)); });
    if ((q.rewards || []).length) {
      sheet.appendChild(Kit.el('h3', { text: Kit.t('chronicles.ui.rewards') }));
      q.rewards.forEach(function (r) {
        sheet.appendChild(Kit.el('div', { 'class': 'reward' }, r.icon ? Kit.icon(r.icon) : null,
          Kit.el('span', { 'class': 'what', text: r.text })));
      });
    }
    if (q.claimable) {
      var claim = button(Kit.t('chronicles.ui.claim'), 'engrenage', function () { Kit.send('quest.claim', { quest: id }); });
      claim.id = 'claim';
      sheet.appendChild(claim);
    }
  }

  function render(state) {
    if (!state) { return; }
    renderBookTabs(document.getElementById('tabs'), state);
    document.getElementById('act').textContent = Kit.t('chronicles.ui.act', state.act || 1);
    claimAll.hidden = !(state.unclaimed > 0);
    claimAll.textContent = Kit.t('chronicles.ui.claim_all', state.unclaimed || 0);
    edit.hidden = !state.canEdit;
    renderChapters(state);
    var chapter = state.chapter || { quests: {}, order: [], links: [] };
    if (selected && !(chapter.quests || {})[selected]) { selected = null; }
    canvas.set({ quests: chapter.quests || {}, order: chapter.order || [], links: chapter.links || [], selected: selected,
      accent: actColor(state.act) });
    if (chapter.id !== shownChapter) { shownChapter = chapter.id; canvas.recenter(); }
    renderSheet(state);
  }

  claimAll.addEventListener('click', function () { Kit.send('quest.claim_all', {}); });
  edit.addEventListener('click', function () { Kit.send('editor.open', {}); });
  document.getElementById('recenter').addEventListener('click', function () { canvas.recenter(); });
  Kit.onState(render);
  Kit.onPatch(function (patch, state) { render(state); });
})();
