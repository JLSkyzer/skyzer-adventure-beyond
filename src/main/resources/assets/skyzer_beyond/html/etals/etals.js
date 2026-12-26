(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var last = null, dim = '', sort = 'price_asc', land = false;
  var SORTS = ['price_asc', 'price_desc', 'distance', 'recent'];

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function dimName(id) { return id.substring(id.indexOf(':') + 1).replace(/_/g, ' '); }

  function labels() {
    $('dim').textContent = dim ? dimName(dim) : Kit.t('exchange.etals.all_dims');
    var key = 'exchange.etals.sort_' + sort;
    $('sort').textContent = Kit.t(key);
  }

  function search(page) {
    Kit.send('search', { item: $('item').value, owner: $('owner').value, maxPrice: $('maxPrice').value,
      radius: parseInt($('radius').value, 10) || 0, dim: dim, sort: sort, page: page });
  }

  function row(r) {
    var buy = r.mode === 'buy';
    var kindKey = buy ? 'exchange.etals.buys' : 'exchange.etals.sells';
    var stock = buy ? '' : ' — ' + Kit.t('exchange.etals.stock', String(r.stock));
    var where = r.x + ' ' + r.y + ' ' + r.z + ' · ' + dimName(r.dim)
      + (r.distance === undefined ? '' : ' · ' + r.distance + ' m');
    var seen = r.loaded ? '' : Kit.t('exchange.etals.seen', String(Math.max(0, Math.round((last.now - r.updated) / 60000))));
    return Kit.el('div', { 'class': 'row' }, Kit.icon(r.item),
      Kit.el('div', { 'class': 'info' },
        Kit.el('div', { 'class': 'n', text: Kit.t(kindKey) + ' ' + r.lot + ' × ' + r.item.name }),
        Kit.el('div', {}, Kit.el('span', { 'class': 'p', text: r.priceText }), Kit.el('span', { text: stock }))),
      Kit.el('div', { 'class': 'where' },
        Kit.el('div', { text: (r.stall ? r.stall + ' — ' : '') + r.owner }),
        Kit.el('div', { text: where }),
        Kit.el('div', { text: seen })));
  }

  function plot(p) {
    // de bas en haut du monde : l'altitude du coin ne dirait rien
    var at = p.x + (p.sy < 256 ? ' ' + p.y : '') + ' ' + p.z;
    var rent = p.offer === 'rent', price = Kit.money(p.total - p.deposit, Kit.init && Kit.init.lang);
    return Kit.el('div', { 'class': 'row' }, Kit.el('div', { 'class': 'land' + (rent ? ' rent' : '') }),
      Kit.el('div', { 'class': 'info' },
        Kit.el('div', { 'class': 'n', text: Kit.t(rent ? 'exchange.etals.plot_rent' : 'exchange.etals.plot_sale') + ' ' + p.name }),
        Kit.el('div', {}, Kit.el('span', { 'class': 'p', text: price }), Kit.el('span', { text: ' — ' + p.sx + ' × ' + p.sz + ' × ' + p.sy }))),
      Kit.el('div', { 'class': 'where' }, Kit.el('div', { text: p.land }), Kit.el('div', { text: at + ' · ' + dimName(p.dim) })));
  }

  Kit.onState(function (s) {
    if (!s || !s.rows) { return; }
    last = s;
    renderBookTabs($('tabs'), s);
    var rows = $('rows'); clear(rows);
    var plots = s.plots || [];
    land = land && plots.length > 0;
    $('plots').hidden = !plots.length;
    $('plots').className = 'kit-btn' + (land ? ' seve' : '');
    $('plots').textContent = Kit.t('exchange.etals.plots', String(plots.length));
    if (land) {
      plots.forEach(function (p) { rows.appendChild(plot(p)); });
      $('pageInfo').textContent = '1 / 1 (' + plots.length + ')';
      labels();
      return;
    }
    if (!s.rows.length) { rows.appendChild(Kit.el('div', { 'class': 'empty', text: Kit.t('exchange.etals.empty') })); }
    s.rows.forEach(function (r) { rows.appendChild(row(r)); });
    $('pageInfo').textContent = (s.page + 1) + ' / ' + s.pages + ' (' + s.total + ')';
    labels();
  });

  $('prev').textContent = '‹'; $('next').textContent = '›';
  $('prev').addEventListener('click', function () { if (last) { search(last.page - 1); } });
  $('next').addEventListener('click', function () { if (last) { search(last.page + 1); } });
  $('search').addEventListener('click', function () { land = false; search(0); });
  $('plots').addEventListener('click', function () { land = !land; search(0); });
  $('dim').addEventListener('click', function () {
    var list = [''].concat(last ? last.dims : []);
    dim = list[(list.indexOf(dim) + 1) % list.length];
    labels(); search(0);
  });
  $('sort').addEventListener('click', function () {
    sort = SORTS[(SORTS.indexOf(sort) + 1) % SORTS.length];
    labels(); search(0);
  });
  ['item', 'owner', 'maxPrice', 'radius'].forEach(function (id) {
    $(id).addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { search(0); } });
  });
})();
