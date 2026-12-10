(function () {
  'use strict';
  // La page ne décide de rien : elle propose des réglages, le serveur les vérifie et renvoie ceux qu'il a gardés.
  var TRIGGERS = ['redstone_rising', 'redstone_level', 'storage_threshold', 'computer'];
  var TRIGGER_PREFIX = 'messenger.auto.trigger.';
  var MAX_LINES = 9;
  var tab = 'settings';
  var draft = null;     // réglages en cours de saisie, jamais écrasés par un simple rafraîchissement
  var live = {};
  var list = null;
  var info = { balance: undefined, isOwner: false };
  var query = { text: '', page: 0 };

  function $(id) { return document.getElementById(id); }
  function ask(action, payload) { Kit.send(action, payload || {}); }
  function askList() { ask('catalog_query', { text: query.text, page: query.page }); }

  function addLine(a) {
    if (!draft) { return; }
    var found = draft.lines.filter(function (l) { return l.id === a.id; })[0];
    if (!found && draft.lines.length < MAX_LINES) { draft.lines.push({ id: a.id, count: 16, name: Catalog.nameOf(a), item: a.item }); }
    show('settings');
  }

  function save() {
    ask('settings_save', {
      lines: draft.lines.map(function (l) { return { id: l.id, count: l.count }; }),
      trigger: draft.trigger, threshold: draft.threshold, outputFace: draft.outputFace, allowComputer: !!draft.allowComputer
    });
  }

  function settings() {
    var root = Kit.el('div', {});
    if (!draft) { return root; }
    var lines = Kit.el('div', { 'class': 'lines' });
    if (!draft.lines.length) { lines.appendChild(Catalog.empty('messenger.auto.no_lines')); }
    draft.lines.forEach(function (l, i) {
      var q = Catalog.qty(l.count, Catalog.MAX_QTY, function (n) { l.count = n; });
      var rm = Kit.el('button', { 'class': 'kit-btn small danger', text: '\u00d7', title: Kit.t('messenger.auto.remove') });
      rm.addEventListener('click', function () { draft.lines.splice(i, 1); render(); });
      lines.appendChild(Kit.el('div', { 'class': 'line' }, l.item ? Kit.icon(l.item) : null,
        Kit.el('div', { 'class': 'nm', text: Catalog.nameOf(l) }), q.el, rm));
    });
    root.appendChild(AutoPage.option('messenger.auto.lines', lines));
    root.appendChild(AutoPage.option('messenger.auto.trigger_label', AutoPage.choices(TRIGGERS, TRIGGER_PREFIX, draft.trigger,
      function (v) { draft.trigger = v; render(); })));
    if (draft.trigger === 'storage_threshold') {
      root.appendChild(AutoPage.option('messenger.auto.threshold', AutoPage.number(draft.threshold, function (n) { draft.threshold = n; })));
    }
    root.appendChild(AutoPage.option('messenger.auto.face_out', AutoPage.faces(draft.outputFace,
      function (v) { draft.outputFace = v; render(); })));
    return root;
  }

  // Toujours visible, quelle que soit la hauteur des réglages.
  function footer() {
    var ok = Kit.el('button', { 'class': 'kit-btn engrenage', text: Kit.t('messenger.auto.save') });
    ok.addEventListener('click', save);
    AutoPage.foot(tab === 'settings' && draft ? [AutoPage.check(draft.allowComputer, info.isOwner,
      function (v) { draft.allowComputer = v; }), ok] : []);
  }

  function render() {
    AutoPage.selectTab(tab);
    $('sbar').hidden = tab !== 'add';
    if (live.status) { AutoPage.head(live, info.balance); }
    var main = $('main');
    Catalog.clear(main);
    footer();
    if (tab === 'settings') { main.appendChild(settings()); }
    else if (tab === 'status') { main.appendChild(window.TermStatus.render(live)); }
    else if (list) {
      main.appendChild(Catalog.grid(list, addLine, 'buy'));
      main.appendChild(Catalog.pager(list.page, list.pages, function (pg) { query.page = pg; askList(); }));
    }
  }

  function show(t) {
    tab = t;
    if (t === 'add') { askList(); }
    render();
  }

  Kit.onState(function (s) {
    live = s;
    if (s.balance !== undefined) { info.balance = s.balance; info.isOwner = !!s.isOwner; }
    if (s.settings) { draft = JSON.parse(JSON.stringify(s.settings)); }
    if (s.list) { list = s.list; query.page = s.list.page; }
    AutoPage.message(s);
    render();
  });
  // Rafraîchissement : l'en-tête et le statut seulement, jamais une saisie en cours.
  Kit.onPatch(function (p, st) {
    live = st;
    if (tab === 'status') { render(); } else if (st.status) { AutoPage.head(st, info.balance); }
  });

  document.addEventListener('DOMContentLoaded', function () {
    AutoPage.onTabs(show);
    var timer = null;
    $('q').addEventListener('input', function () {
      query.text = $('q').value;
      query.page = 0;
      if (timer) { clearTimeout(timer); }
      timer = setTimeout(askList, 200);
    });
  });
})();
