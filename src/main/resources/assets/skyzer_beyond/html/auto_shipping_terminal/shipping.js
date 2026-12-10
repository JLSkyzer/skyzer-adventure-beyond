(function () {
  'use strict';
  // Réglages proposés par la page, vérifiés et conservés par le serveur.
  var MODES = ['asap', 'item_threshold', 'total_threshold'];
  var MODE_PREFIX = 'messenger.auto.mode.';
  var tab = 'settings';
  var draft = null;
  var live = {};
  var info = { balance: undefined, isOwner: false };

  function save() {
    Kit.send('settings_save', { mode: draft.mode, threshold: draft.threshold, inputFace: draft.inputFace, allowComputer: !!draft.allowComputer });
  }

  function settings() {
    var root = Kit.el('div', {});
    if (!draft) { return root; }
    root.appendChild(AutoPage.option('messenger.auto.mode_label', AutoPage.choices(MODES, MODE_PREFIX, draft.mode,
      function (v) { draft.mode = v; render(); })));
    if (draft.mode !== 'asap') {
      root.appendChild(AutoPage.option('messenger.auto.threshold', AutoPage.number(draft.threshold, function (n) { draft.threshold = n; })));
    }
    root.appendChild(AutoPage.option('messenger.auto.face_in', AutoPage.faces(draft.inputFace,
      function (v) { draft.inputFace = v; render(); })));
    return root;
  }

  // Toujours visible, quelle que soit la hauteur des réglages.
  function footer() {
    var ok = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('messenger.auto.save') });
    ok.addEventListener('click', save);
    AutoPage.foot(tab === 'settings' && draft ? [AutoPage.check(draft.allowComputer, info.isOwner,
      function (v) { draft.allowComputer = v; }), ok] : []);
  }

  function render() {
    AutoPage.selectTab(tab);
    if (live.status) { AutoPage.head(live, info.balance); }
    var main = document.getElementById('main');
    while (main.firstChild) { main.removeChild(main.firstChild); }
    footer();
    main.appendChild(tab === 'settings' ? settings() : window.TermStatus.render(live));
  }

  Kit.onState(function (s) {
    live = s;
    if (s.balance !== undefined) { info.balance = s.balance; info.isOwner = !!s.isOwner; }
    if (s.settings) { draft = JSON.parse(JSON.stringify(s.settings)); }
    AutoPage.message(s);
    render();
  });
  Kit.onPatch(function (p, st) {
    live = st;
    if (tab === 'status') { render(); } else if (st.status) { AutoPage.head(st, info.balance); }
  });

  document.addEventListener('DOMContentLoaded', function () {
    AutoPage.onTabs(function (t) { tab = t; render(); });
  });
})();
