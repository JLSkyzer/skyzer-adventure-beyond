/* Composant partagé du catalogue (Comptoir et terminaux) : fabrique les éléments, ne parle jamais au serveur.
 * Le texte vient toujours de Kit.t (clés skyzer_beyond.shop.ui.*) ou du serveur (noms du catalogue), inséré par textContent. */
(function () {
  'use strict';
  var TREND_PREFIX = 'shop.ui.trend.';
  var STATUS_PREFIX = 'shop.ui.status.';
  var CHANNEL_PREFIX = 'shop.ui.channel.';
  var ORDER_PREFIX = 'shop.ui.order.';
  var MAX_QTY = 4096;
  var TREND_GLYPH = { up: '\u25b2', down: '\u25bc', flat: '=' };

  var C = {};
  C.MAX_QTY = MAX_QTY;

  function clear(n) { while (n.firstChild) { n.removeChild(n.firstChild); } }
  C.clear = clear;

  C.nameOf = function (a) { return a.name || (a.item && a.item.name) || a.id; };

  C.price = function (cents, extra) { return Kit.el('span', { 'class': 'price' + (extra ? ' ' + extra : ''), text: Kit.money(cents, Kit.lang) }); };

  C.trend = function (t) {
    var key = TREND_GLYPH[t] ? t : 'flat';
    return Kit.el('span', { 'class': 'trend ' + key, text: TREND_GLYPH[key], title: Kit.t(TREND_PREFIX + key) });
  };

  C.empty = function (key) { return Kit.el('div', { 'class': 'empty', text: Kit.t(key) }); };

  C.statusLabel = function (s) { return Kit.t(STATUS_PREFIX + s); };
  C.channelLabel = function (c) { return Kit.t(CHANNEL_PREFIX + c); };
  C.orderLabel = function (o) { return Kit.t(ORDER_PREFIX + o); };

  // ---------------------------------------------------------------- liste
  // mode 'buy' : prix d'achat ; mode 'sell' : prix de rachat
  C.card = function (a, onOpen, mode) {
    var cents = mode === 'sell' ? a.sell : a.buy;
    var info = Kit.el('div', { 'class': 'meta' });
    if (cents !== undefined) {
      info.appendChild(C.price(cents));
      info.appendChild(C.trend(a.trend));
    }
    var extra = Kit.el('div', { 'class': 'extra' });
    if (mode !== 'sell' && a.stock !== undefined) { extra.appendChild(Kit.el('span', { text: Kit.t('shop.ui.stock', a.stock) })); }
    if (mode !== 'sell' && a.limitLeft !== undefined) { extra.appendChild(Kit.el('span', { text: Kit.t('shop.ui.limit_left', a.limitLeft) })); }
    var card = Kit.el('div', { 'class': 'card', tabindex: '0' }, a.item ? Kit.icon(a.item) : null,
      Kit.el('div', { 'class': 'nm', text: C.nameOf(a) }), info, extra);
    card.addEventListener('click', function () { onOpen(a); });
    return card;
  };

  C.grid = function (list, onOpen, mode) {
    var items = (list && list.items) || [];
    if (!items.length) { return C.empty('shop.ui.no_results'); }
    var g = Kit.el('div', { 'class': 'grid' });
    items.forEach(function (a) { g.appendChild(C.card(a, onOpen, mode)); });
    return g;
  };

  // ◂ 1 2 3 ▸ (au plus sept numéros autour de la page courante)
  C.pager = function (page, pages, onPage) {
    var p = Kit.el('div', { 'class': 'kit-pager' });
    if (pages <= 1) { return p; }
    function btn(text, to, on) {
      var b = Kit.el('button', { 'class': 'kit-btn small' + (on ? ' on' : ''), text: text });
      if (to < 0 || to >= pages || to === page) { b.disabled = true; } else { b.addEventListener('click', function () { onPage(to); }); }
      return b;
    }
    p.appendChild(btn('\u25c2', page - 1, false));
    var from = Math.max(0, Math.min(page - 3, pages - 7)), to = Math.min(pages, from + 7);
    for (var i = from; i < to; i++) { p.appendChild(btn(String(i + 1), i, i === page)); }
    p.appendChild(btn('\u25b8', page + 1, false));
    return p;
  };

  // ---------------------------------------------------------------- quantité
  C.clampQty = function (v, max) {
    var n = parseInt(v, 10);
    if (isNaN(n) || n < 1) { n = 1; }
    return Math.min(n, max || MAX_QTY);
  };

  // Sélecteur − [n] + ; onChange(n) à chaque changement ; renvoie {el, get, set}.
  C.qty = function (initial, max, onChange) {
    var limit = max || MAX_QTY;
    var input = Kit.el('input', { 'class': 'kit-input qty', maxlength: '4', inputmode: 'numeric' });
    var value = C.clampQty(initial, limit);
    input.value = String(value);
    function set(n) { value = C.clampQty(n, limit); input.value = String(value); if (onChange) { onChange(value); } }
    var minus = Kit.el('button', { 'class': 'kit-btn small', text: '\u2212' });
    var plus = Kit.el('button', { 'class': 'kit-btn small', text: '+' });
    minus.addEventListener('click', function () { set(value - 1); });
    plus.addEventListener('click', function () { set(value + 1); });
    input.addEventListener('input', function () {
      var raw = input.value.replace(/[^0-9]/g, '');
      if (raw !== '') { value = C.clampQty(raw, limit); if (onChange) { onChange(value); } }
    });
    input.addEventListener('blur', function () { input.value = String(value); });
    var el = Kit.el('div', { 'class': 'qtybox' }, minus, input, plus);
    [10, 64].forEach(function (step) {
      var b = Kit.el('button', { 'class': 'kit-btn small', text: '+' + step });
      b.addEventListener('click', function () { set(value + step); });
      el.appendChild(b);
    });
    return { el: el, get: function () { return value; }, set: set };
  };

  // ---------------------------------------------------------------- fiche produit
  // opts : onBack(), onAdd(count), canBuy (défaut vrai)
  C.product = function (p, opts) {
    var root = Kit.el('div', { 'class': 'product' });
    var back = Kit.el('button', { 'class': 'kit-btn small back', text: '\u25c2 ' + Kit.t('shop.ui.back') });
    back.addEventListener('click', opts.onBack);
    var head = Kit.el('div', { 'class': 'phead' }, p.item ? Kit.icon(p.item) : null,
      Kit.el('div', { 'class': 'ptitle' }, Kit.el('div', { 'class': 'nm', text: C.nameOf(p) }), p.desc ? Kit.el('div', { 'class': 'desc', text: p.desc }) : null));
    var facts = Kit.el('div', { 'class': 'facts' });
    if (p.buy !== undefined) {
      facts.appendChild(Kit.el('div', {}, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.price_buy') }), Kit.el('span', { 'class': 'v' }, C.price(p.buy), C.trend(p.trend))));
    }
    if (p.sell !== undefined) { facts.appendChild(Kit.el('div', {}, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.price_sell') }), C.price(p.sell))); }
    facts.appendChild(Kit.el('div', {}, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.stock_label') }),
      Kit.el('span', { text: p.stock === undefined ? Kit.t('shop.ui.unlimited') : String(p.stock) })));
    if (p.limit !== undefined) {
      facts.appendChild(Kit.el('div', {}, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.limit_label') }),
        Kit.el('span', { text: Kit.t('shop.ui.limit_value', p.limitLeft === undefined ? p.limit : p.limitLeft, p.limit) })));
    }
    if (p.repOrder) {
      facts.appendChild(Kit.el('div', { 'class': p.repOk ? '' : 'kit-error' }, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.rep_label') }),
        Kit.el('span', { text: Kit.t('shop.ui.rep_value', C.orderLabel(p.repOrder), p.repTier) })));
    }
    if (p.fee !== undefined) {
      facts.appendChild(Kit.el('div', {}, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.fee_label') }), C.price(p.fee)));
    }
    root.appendChild(back);
    root.appendChild(head);
    root.appendChild(facts);
    if (p.buy !== undefined && opts.canBuy !== false) {
      var maxQty = p.stock !== undefined ? Math.max(1, Math.min(MAX_QTY, p.stock)) : MAX_QTY;
      var total = Kit.el('span', { 'class': 'price big' });
      var q = C.qty(1, maxQty, function (n) { total.textContent = Kit.money(p.buy * n + (p.fee || 0), Kit.lang); });
      total.textContent = Kit.money(p.buy + (p.fee || 0), Kit.lang);
      var add = Kit.el('button', { 'class': 'kit-btn engrenage', text: Kit.t('shop.ui.add_to_cart') });
      add.addEventListener('click', function () { opts.onAdd(q.get()); });
      root.appendChild(Kit.el('div', { 'class': 'buyrow' }, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.quantity') }), q.el,
        Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.total') }), total, add));
    }
    return root;
  };

  // ---------------------------------------------------------------- panier
  // opts : onSet(id, count), onClear(), onPay(), fee (centimes de port, optionnel)
  C.cart = function (cart, opts) {
    var root = Kit.el('div', { 'class': 'cart' });
    var lines = (cart && cart.lines) || [];
    if (!lines.length) { root.appendChild(C.empty('shop.ui.cart_empty')); return root; }
    var list = Kit.el('div', { 'class': 'lines' });
    lines.forEach(function (l) {
      var q = C.qty(l.count, MAX_QTY, function (n) { opts.onSet(l.id, n); });
      var rm = Kit.el('button', { 'class': 'kit-btn small danger', text: '\u00d7', title: Kit.t('shop.ui.cart_remove') });
      rm.addEventListener('click', function () { opts.onSet(l.id, 0); });
      list.appendChild(Kit.el('div', { 'class': 'line' }, l.item ? Kit.icon(l.item) : null, Kit.el('div', { 'class': 'nm', text: C.nameOf(l) }),
        C.price(l.buy), q.el, C.price(l.cents), rm));
    });
    root.appendChild(list);
    if (cart.error) { root.appendChild(Kit.el('div', { 'class': 'kit-error warn', text: cart.error })); }
    var fee = opts.fee || 0;
    var foot = Kit.el('div', { 'class': 'foot' });
    if (fee) { foot.appendChild(Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.fee_label') })); foot.appendChild(C.price(fee)); }
    foot.appendChild(Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.total') }));
    foot.appendChild(C.price(cart.itemsCents + fee, 'big'));
    var clearBtn = Kit.el('button', { 'class': 'kit-btn', text: Kit.t('shop.ui.cart_clear') });
    clearBtn.addEventListener('click', opts.onClear);
    var pay = Kit.el('button', { 'class': 'kit-btn engrenage', text: Kit.t('shop.ui.cart_pay') });
    pay.addEventListener('click', opts.onPay);
    foot.appendChild(clearBtn);
    foot.appendChild(pay);
    root.appendChild(foot);
    return root;
  };

  // ---------------------------------------------------------------- vente (objets de l'inventaire)
  // opts : onSell([{id,count}])
  C.sellList = function (lines, opts) {
    var root = Kit.el('div', { 'class': 'sell' });
    if (!lines || !lines.length) { root.appendChild(C.empty('shop.ui.sell_empty')); return root; }
    var picks = {};
    var totalEl = Kit.el('span', { 'class': 'price big' });
    function refreshTotal() {
      var sum = 0;
      lines.forEach(function (l) { sum += l.unit * (picks[l.id] || 0); });
      totalEl.textContent = Kit.money(sum, Kit.lang);
    }
    var list = Kit.el('div', { 'class': 'lines' });
    lines.forEach(function (l) {
      picks[l.id] = l.count;
      var q = C.qty(l.count, l.count, function (n) { picks[l.id] = n; refreshTotal(); });
      var one = Kit.el('button', { 'class': 'kit-btn seve small', text: Kit.t('shop.ui.sell_one') });
      one.addEventListener('click', function () { opts.onSell([{ id: l.id, count: q.get() }]); });
      list.appendChild(Kit.el('div', { 'class': 'line' }, l.item ? Kit.icon(l.item) : null, Kit.el('div', { 'class': 'nm', text: C.nameOf(l) }),
        Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.in_inventory', l.count) }), C.price(l.unit), C.trend(l.trend), q.el, one));
    });
    root.appendChild(list);
    refreshTotal();
    var all = Kit.el('button', { 'class': 'kit-btn seve', text: Kit.t('shop.ui.sell_all') });
    all.addEventListener('click', function () {
      opts.onSell(lines.map(function (l) { return { id: l.id, count: picks[l.id] || l.count }; }));
    });
    // le rachat suit le marché : le total affiché est une estimation, le serveur paie au cours moyen de la vente
    root.appendChild(Kit.el('div', { 'class': 'foot' }, Kit.el('span', { 'class': 'k', text: Kit.t('shop.ui.estimate_total') }), totalEl, all));
    return root;
  };

  // ---------------------------------------------------------------- historique
  C.orders = function (o, onPage) {
    var root = Kit.el('div', { 'class': 'orders' });
    var items = (o && o.items) || [];
    if (!items.length) { root.appendChild(C.empty('shop.ui.orders_empty')); return root; }
    items.forEach(function (r) {
      var when = new Date(r.at).toLocaleString(Kit.lang.replace('_', '-'));
      var names = r.lines.map(function (l) { return l.count + ' \u00d7 ' + C.nameOf(l); }).join(', ');
      root.appendChild(Kit.el('div', { 'class': 'order' },
        Kit.el('div', { 'class': 'oh' }, Kit.el('span', { 'class': 'k', text: when }),
          Kit.el('span', { 'class': 'tag', text: r.sale ? Kit.t('shop.ui.order_sale') : Kit.t('shop.ui.order_buy') }),
          Kit.el('span', { 'class': 'tag', text: C.channelLabel(r.channel) }),
          Kit.el('span', { 'class': 'tag st', text: C.statusLabel(r.status) }), C.price(r.total)),
        Kit.el('div', { 'class': 'ol', text: names })));
    });
    var prev = Kit.el('button', { 'class': 'kit-btn small', text: '\u25c2' });
    var next = Kit.el('button', { 'class': 'kit-btn small', text: '\u25b8' });
    prev.disabled = o.page <= 0;
    next.disabled = !o.hasMore;
    prev.addEventListener('click', function () { onPage(o.page - 1); });
    next.addEventListener('click', function () { onPage(o.page + 1); });
    root.appendChild(Kit.el('div', { 'class': 'kit-pager' }, prev, Kit.el('span', { text: String(o.page + 1) }), next));
    return root;
  };

  window.Catalog = C;
})();
