(function () {
  'use strict';
  // La page ne décide de rien : elle demande (recherche, panier, commande) et affiche l'état renvoyé par le serveur.
  var tab = 'buy';
  var query = { text: '', category: '', sort: 'name', page: 0 };

  function $(id) { return document.getElementById(id); }
  function ask(action, payload) { Kit.send(action, payload || {}); }
  function askList() { ask('query', { text: query.text, category: query.category, sort: query.sort, page: query.page }); }

  function selectTab(t) {
    tab = t;
    var tabs = document.querySelectorAll('#tabs .tab');
    for (var i = 0; i < tabs.length; i++) { tabs[i].className = 'tab' + (tabs[i].getAttribute('data-tab') === t ? ' on' : ''); }
    $('sbar').hidden = t !== 'buy';
  }

  function setTab(t) {
    selectTab(t);
    if (t === 'buy') { query.page = 0; askList(); }
    else if (t === 'cart') { ask('cart_set', { id: '', count: 0 }); }
    else { ask('status', {}); }
  }

  function render(s) {
    $('balance').textContent = Kit.money(s.balance || 0, Kit.lang);
    $('tabCart').textContent = Kit.t('shop.ui.tab_cart', s.cartCount || 0);
    $('bufLabel').hidden = !s.hasBuffer;
    var m = $('msg');
    if (s.message) { m.textContent = s.message.text; m.className = s.message.ok ? 'ok' : 'err'; } else { m.textContent = ''; m.className = ''; }
    var main = $('main');
    Catalog.clear(main);
    var fee = s.fee >= 0 ? s.fee : undefined;
    if (s.view === 'list') {
      if (s.query) { query.text = s.query.text; query.category = s.query.category; query.sort = s.query.sort; }
      if (fee === undefined) { main.appendChild(Kit.el('div', { 'class': 'kit-error warn', text: Kit.t('messenger.terminal.no_comptoir') })); }
      main.appendChild(Catalog.grid(s.list, function (a) { ask('product', { id: a.id }); }, 'buy'));
      main.appendChild(Catalog.pager(s.list.page, s.list.pages, function (pg) { query.page = pg; askList(); }));
      query.page = s.list.page;
    } else if (s.view === 'product') {
      main.appendChild(Catalog.product(s.product, {
        onBack: function () { setTab('buy'); },
        onAdd: function (n) { selectTab('cart'); ask('cart_set', { id: s.product.id, count: n }); }
      }));
    } else if (s.view === 'cart') {
      main.appendChild(Catalog.cart(s.cart, {
        fee: s.cart ? s.cart.feeCents : 0,
        onSet: function (id, n) { ask('cart_set', { id: id, count: n }); },
        onClear: function () { ask('cart_clear', {}); },
        onPay: function () { ask('checkout', {}); }
      }));
      main.appendChild(window.TermStatus.render(s.status));
    } else if (s.view === 'status') {
      main.appendChild(window.TermStatus.render(s.status));
      var allow = window.TermStatus.computer(s);
      if (allow) { main.appendChild(allow); }
    }
  }

  Kit.onState(render);
  // Patch du statut (toutes les secondes) : on ne redessine que l'onglet Statut, jamais une saisie en cours.
  Kit.onPatch(function (p, st) { if (p.status && st.view === 'status') { render(st); } });

  document.addEventListener('DOMContentLoaded', function () {
    var tabs = document.querySelectorAll('#tabs .tab');
    for (var i = 0; i < tabs.length; i++) {
      (function (t) { t.addEventListener('click', function () { setTab(t.getAttribute('data-tab')); }); })(tabs[i]);
    }
    var timer = null;
    $('q').addEventListener('input', function () {
      query.text = $('q').value;
      query.page = 0;
      if (timer) { clearTimeout(timer); }
      timer = setTimeout(askList, 200);
    });
  });
})();
