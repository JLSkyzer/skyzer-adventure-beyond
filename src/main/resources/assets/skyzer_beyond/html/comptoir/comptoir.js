(function () {
  'use strict';
  // La page ne décide de rien : elle demande (recherche, panier, paiement, vente) et affiche l'état renvoyé par le serveur.
  var SORT_PREFIX = 'shop.ui.sort_';
  var SORTS = ['name', 'price_asc', 'price_desc', 'trend'];

  var tab = 'buy';                      // onglet courant
  var query = { text: '', category: '', sort: 'name', page: 0 };
  var last = null;                      // dernière demande, rejouée quand le catalogue change
  var cats = [];

  function $(id) { return document.getElementById(id); }

  function ask(action, payload) {
    last = { a: action, p: payload || {} };
    Kit.send(action, payload || {});
  }

  function askList() {
    ask('query', { text: query.text, category: query.category, sort: query.sort, page: query.page, tab: tab === 'sell' ? 'sell' : 'buy' });
  }

  function openProduct(a) { ask('product', { id: a.id }); }

  function selectTab(t) {
    tab = t;
    var tabs = document.querySelectorAll('#tabs .tab');
    for (var i = 0; i < tabs.length; i++) { tabs[i].className = 'tab' + (tabs[i].getAttribute('data-tab') === t ? ' on' : ''); }
    $('side').hidden = t !== 'buy';
    $('q').parentNode.style.visibility = t === 'buy' ? 'visible' : 'hidden';
  }

  function setTab(t) {
    selectTab(t);
    if (t === 'buy') { query.page = 0; askList(); }
    else if (t === 'sell') { ask('sell_list', {}); }
    else if (t === 'cart') { ask('cart_set', { id: '', count: 0 }); }
    else { ask('orders', { page: 0 }); }
  }

  function renderSide() {
    var box = $('cats');
    Catalog.clear(box);
    function entry(id, label, icon) {
      var e = Kit.el('div', { 'class': 'cat' + (query.category === id ? ' on' : '') }, icon ? Kit.icon(icon) : null, Kit.el('span', { text: label }));
      e.addEventListener('click', function () { query.category = id; query.page = 0; askList(); });
      return e;
    }
    box.appendChild(entry('', Kit.t('shop.ui.all_categories'), null));
    cats.forEach(function (c) { box.appendChild(entry(c.id, c.name, c.icon)); });
    var sorts = $('sorts');
    Catalog.clear(sorts);
    SORTS.forEach(function (s) {
      var b = Kit.el('div', { 'class': 'cat sortopt' + (query.sort === s ? ' on' : ''), text: Kit.t(SORT_PREFIX + s) });
      b.addEventListener('click', function () { query.sort = s; query.page = 0; askList(); });
      sorts.appendChild(b);
    });
  }

  function showMessage(s) {
    var m = $('msg');
    if (s.message) { m.textContent = s.message.text; m.className = s.message.ok ? 'ok' : 'err'; } else { m.textContent = ''; m.className = ''; }
  }

  function render(s) {
    cats = s.categories || cats;
    $('balance').textContent = Kit.money(s.balance || 0, Kit.lang);
    $('tabCart').textContent = Kit.t('shop.ui.tab_cart', s.cartCount || 0);
    renderSide();
    showMessage(s);
    var main = $('main');
    Catalog.clear(main);
    if (s.view === 'list') {
      if (s.query) { query.text = s.query.text; query.category = s.query.category; query.sort = s.query.sort; }
      main.appendChild(Catalog.grid(s.list, openProduct, tab === 'sell' ? 'sell' : 'buy'));
      main.appendChild(Catalog.pager(s.list.page, s.list.pages, function (pg) { query.page = pg; askList(); }));
      query.page = s.list.page;
    } else if (s.view === 'product') {
      main.appendChild(Catalog.product(s.product, {
        onBack: function () { setTab('buy'); },
        onAdd: function (n) { selectTab('cart'); ask('cart_set', { id: s.product.id, count: n }); }
      }));
    } else if (s.view === 'cart') {
      main.appendChild(Catalog.cart(s.cart, {
        onSet: function (id, n) { ask('cart_set', { id: id, count: n }); },
        onClear: function () { ask('cart_clear', {}); },
        onPay: function () { ask('checkout', {}); }
      }));
    } else if (s.view === 'sell') {
      main.appendChild(Catalog.sellList(s.sell, { onSell: function (lines) { ask('sell', { lines: lines }); } }));
    } else if (s.view === 'orders') {
      main.appendChild(Catalog.orders(s.orders, function (pg) { ask('orders', { page: pg }); }));
    }
  }

  Kit.onState(render);
  Kit.onPatch(function (p) { if (p.catalogVersion !== undefined && last) { Kit.send(last.a, last.p); } });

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
