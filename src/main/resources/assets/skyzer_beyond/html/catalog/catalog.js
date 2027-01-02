/* Le catalogue partagé (Comptoir, terminaux, Étal) : grille d'articles, fiche avec quantité, panier, boussole des faces.
 * Il demande au serveur et montre sa réponse : prix, frais et stocks viennent de lui. Chargé après kit/frame.js. */
(function () {
  'use strict';
  const { h, t, price, icon, kv, lab, gap, none, head, row, rows, tile, grid, chip, chips, field, step, short } = Frame;
  const SORT = 'shop.ui.sort_', TREND = 'shop.ui.trend.', ORDER = 'shop.ui.order.', SORTS = ['name', 'price_asc', 'price_desc', 'trend'], MAX = 4096;
  let typing = 0;
  const nameOf = a => a.name || (a.item && a.item.name) || a.id;
  const again = f => (...a) => { f(...a); Frame.redraw(); };

  // ---------------------------------------------------------------- pièces
  /* ‹ 2 / 5 › sous une grille ; rien s'il n'y a qu'une page. */
  /* Une quantité : pas à pas, tapée, ou d'un clic. */
  const count = (n, max, set, label) => [lab(label || t('shop.ui.how_many')), step(n, set, { max: Math.max(1, max) }), chips([1, 16, 64].map(q => chip(String(q), () => set(q), { on: n === q, off: q > max })), max < MAX && ![1, 16, 64].includes(max) ? chip(t('shop.ui.max'), () => set(max), { on: n === max, off: max < 1 }) : null)];
  /* Une hausse arrange qui vend (vert) et gêne qui achète (rouge) : buying inverse les couleurs. */
  const trend = (x, buying) => h('span', { class: x === (buying ? 'down' : 'up') ? 'good' : x === 'up' || x === 'down' ? 'bad' : '', text: { up: '▲ ', down: '▼ ' }[x] || '', tip: Kit.t(TREND + (x || 'flat')) });
  /* Une icône et son nombre, comme dans le sac. */
  const held = (item, n) => h('span', { class: 'held' }, icon(item, 'm'), n > 1 ? h('span', { class: 'ct', text: short(n) }) : null);
  /* Chercher en tapant. Entrée cherche tout de suite : elle ne doit jamais déclencher l'achat affiché à côté. */
  const seeker = (fn, hint) => field('q', { hint: hint || t('shop.ui.find'), cls: 'find', live: x => { clearTimeout(typing); typing = setTimeout(() => fn(x), 200); }, enter: x => { clearTimeout(typing); fn(x); } });
  /* Les six faces d'un bloc, vues de dessus. name(face) : son libellé ; o.off(face). */
  function compass(now, pick, name, o) {
    const c = o || {};
    return h('div', { class: 'compass' }, ['up', 'north', '', 'west', null, 'east', 'down', 'south', ''].map(f => f ? chip(name(f), () => pick(f), { on: f === now, off: c.off && c.off(f) }) : h('span', {}, f === null && c.icon ? h('img', { class: 'ic', src: c.icon, alt: '' }) : null)));
  }

  // ---------------------------------------------------------------- catalogue et panier
  /* o : { tab } ajouté à la recherche ; go(n) : libellé de l'achat ; closed(s) : pourquoi rien ne s'achète, sinon null. */
  function shop(o) {
    const q = { text: '', category: '', sort: 'name', page: 0 }, d = { list: null, cart: null, total: null }, more = {};
    let want = {}, asked = null, direct = null, counting = 0, quotes = {}, asking = 0;

    const ask = () => Kit.send('query', Object.assign({}, q, o.tab ? { tab: o.tab } : {}));
    const seek = part => { Object.assign(q, { page: 0 }, part); ask(); };
    const readCart = () => Kit.send('cart_set', { id: '', count: 0 });
    const lines = () => (d.cart ? d.cart.lines : []).map(l => want[l.id] === undefined ? l : Object.assign({}, l, { count: want[l.id] })).filter(l => l.count > 0);
    const chosen = ui => { const all = (d.list && d.list.items) || []; return all.find(a => a.id === ui.sel) || all[0] || null; };
    function detail(a) { if (a && !more[a.id] && asked !== a.id) { asked = a.id; Kit.send('product', { id: a.id }); } }
    /* Le prix monte à chaque objet acheté : seul le serveur sait ce que coûte une quantité. undefined = pas encore reçu. */
    function cost(a, n) {
      const key = a.id + '/' + n;
      if (n === 1) { return a.buy; }
      if (quotes[key] === undefined) { clearTimeout(asking); asking = setTimeout(() => Kit.send('buy_quote', { id: a.id, count: n }), 120); }
      return quotes[key];
    }
    const sumOf = l => want[l.id] === undefined ? l.cents : cost(l, l.count), money = x => x === undefined ? '…' : price(x), each = (c, n) => c === undefined ? undefined : Math.round(c / n);
    function flush() { clearTimeout(counting); counting = 0; Object.keys(want).forEach(id => Kit.send('cart_set', { id: id, count: want[id] })); }
    function setCount(id, n) { want[id] = n; clearTimeout(counting); counting = setTimeout(flush, 250); Frame.redraw(); }

    return {
      browsing: ui => ui.at === 'all' || ui.at.startsWith('c:'),
      total: () => d.total,
      /* Le catalogue a changé côté serveur : ce qu'on savait est périmé. */
      patch(p) { if (p.buyQuote) { quotes[p.buyQuote.id + '/' + p.buyQuote.count] = p.buyQuote.cents; } if (p.catalogVersion !== undefined) { this.renew(); } },
      renew() { quotes = {}; Object.keys(more).forEach(k => delete more[k]); asked = null; ask(); },

      state(s, ui) {
        if (s.view === 'list' && s.list && (!s.query || s.query.category === q.category)) { d.list = s.list; q.page = s.list.page; if (!q.text && !q.category) { d.total = s.list.total; } }
        if (s.product) { more[s.product.id] = s.product; }
        if (s.cart) { d.cart = s.cart; quotes = {}; if (!counting) { want = {}; } }
        if (s.cartCount && !d.cart) { readCart(); }
        if (s.message) {
          Frame.say(s.message.text, !s.message.ok);
          if (direct && !s.message.ok) { Kit.send('cart_set', { id: direct, count: 0 }); } // un achat direct refusé ne reste pas au panier
          this.renew(); // payé ou refusé, les prix ont pu bouger
          direct = null;
        }
        if (this.browsing(ui)) { detail(chosen(ui)); }
      },

      nav: s => [{ id: 'all', label: t('shop.ui.everything'), do: () => { Frame.ui.at = 'all'; seek({ category: '' }); } }]
        .concat((s.categories || []).map(c => ({ id: 'c:' + c.id, label: c.name, do: () => { Frame.ui.at = 'c:' + c.id; seek({ category: c.id }); } })),
          ['-', { id: 'cart', label: t('shop.ui.cart'), note: s.cartCount || null, due: s.cartCount > 0, do: () => { Frame.ui.at = 'cart'; readCart(); } }]),

      browse(s, ui, v) {
        const items = (d.list && d.list.items) || [], cat = (s.categories || []).find(c => 'c:' + c.id === ui.at), a = chosen(ui);
        v.title = cat ? cat.name : t('shop.ui.everything');
        v.tools = [seeker(x => { q.text = x; q.page = 0; ask(); }),
          chip(Kit.t(SORT + q.sort), again(() => seek({ sort: SORTS[(SORTS.indexOf(q.sort) + 1) % SORTS.length] })), { tip: t('shop.ui.sort') })];
        v.bodyKey = q.page;
        v.body = items.length ? [grid(4, items.map(x => tile({ key: x.id, icon: icon(x.item, 'm'), name: nameOf(x), note: x.buy === undefined ? null : [trend(x.buyTrend, true), price(x.buy)], on: x === a, off: x.stock === 0 || x.limitLeft === 0,
          do: again(() => { ui.sel = x.id; ui.n = 1; ui.say = null; detail(x); }) }))), Frame.pager(d.list.page, d.list.pages, p => { q.page = p; ask(); })] : d.list ? none(t(q.text ? 'shop.ui.no_results' : 'shop.ui.nothing')) : null;
        if (!a) { return; }
        const p = Object.assign({}, more[a.id], a), max = Math.min(MAX, p.stock === undefined ? MAX : p.stock, p.limitLeft === undefined ? MAX : p.limitLeft), n = Math.max(1, Math.min(ui.n || 1, max));
        const fee = s.fee > 0 ? s.fee : 0, sum = p.buy === undefined ? 0 : cost(p, n), had = lines().find(l => l.id === a.id), free = !s.cartCount, left = (s.balance || 0) - sum - (free ? fee : 0), closed = o.closed && o.closed(s);
        const put = () => Kit.send('cart_set', { id: a.id, count: Math.min(MAX, n + (had ? had.count : 0)) });
        v.cardKey = a.id;
        v.card = [head({ icon: icon(p.item, 'l'), title: nameOf(p), sub: p.stock === undefined ? null : p.stock ? t('shop.ui.left_n', p.stock) : t('shop.ui.sold_out') }), p.desc ? h('p', { class: 'sub desc', text: p.desc }) : null,
          p.buy === undefined ? null : kv(t('shop.ui.each'), [trend(p.buyTrend, true), price(each(sum, n) || p.buy)]), p.base === undefined || a.base === undefined ? null : kv(t('shop.ui.usual'), price(p.base)), p.sell === undefined ? null : kv(t('shop.ui.buyback'), [trend(p.trend), price(p.sell)]),
          p.limitLeft === undefined ? null : kv(t('shop.ui.limit_label'), p.limit === undefined ? String(p.limitLeft) : p.limitLeft + ' / ' + p.limit),
          p.repOrder ? kv(t('shop.ui.rep_short'), h('span', { class: p.repOk ? 'good' : 'bad' }, t('shop.ui.rep_value', Kit.t(ORDER + p.repOrder), p.repTier))) : null,
          s.fee === undefined || s.fee < 0 ? null : kv(t('shop.ui.fee_label'), price(s.fee)), had ? kv(t('shop.ui.in_cart'), String(had.count)) : null,
          p.buy === undefined || max < 1 ? null : [gap(), count(n, max, again(x => { ui.n = x; })), gap(), free ? kv(t('shop.ui.after'), h('span', { class: left < 0 ? 'bad' : '' }, sum === undefined ? '…' : price(left))) : null]];
        if (p.buy === undefined) { return; }
        if (max < 1) { v.go = { label: t(p.stock === 0 ? 'shop.ui.sold_out' : 'shop.ui.limit_hit'), off: true }; return; }
        // le panier n'est pas vide : l'article le rejoint, tout se paie ensemble
        if (!free) { v.go = { label: t('shop.ui.add_n', n), note: money(sum), do: put }; return; }
        v.alts = [{ label: t('shop.ui.add_to_cart'), do: put }];
        v.go = closed ? { label: closed, off: true } : { label: left < 0 ? t('shop.ui.too_poor') : o.go(n), note: sum === undefined ? '…' : price(sum + fee), off: sum === undefined || left < 0, do: () => { direct = a.id; Kit.send('cart_set', { id: a.id, count: n }); Kit.send('checkout', { accepted: sum + fee }); } };
      },

      cart(s, ui, v) {
        const all = lines(), l = all.find(x => x.id === ui.line) || all[0], fee = s.fee > 0 ? s.fee : 0, sum = all.reduce((n, x) => { const c = sumOf(x); return n === undefined || c === undefined ? undefined : n + c; }, 0), left = (s.balance || 0) - sum - fee, closed = o.closed && o.closed(s);
        v.title = t('shop.ui.cart');
        if (!l) { v.body = none(t('shop.ui.cart_empty')); return; }
        v.body = rows(all.map(x => row({ key: x.id, icon: icon(x.item, 'm'), name: nameOf(x), sub: [x.count + ' × ', money(each(sumOf(x), x.count))], right: money(sumOf(x)), on: x === l, do: again(() => { ui.line = x.id; }) })));
        v.cardKey = l.id;
        v.card = [head({ icon: icon(l.item, 'l'), title: nameOf(l), sub: l.stock === undefined ? null : t('shop.ui.left_n', l.stock) }), count(l.count, Math.max(l.count, Math.min(MAX, l.stock === undefined ? MAX : l.stock, l.limitLeft === undefined ? MAX : l.limitLeft)), n => setCount(l.id, n)), gap(),
          fee ? [kv(t('shop.ui.goods'), money(sum)), kv(t('shop.ui.fee_label'), price(fee))] : null, kv(t('shop.ui.after'), h('span', { class: left < 0 ? 'bad' : '' }, sum === undefined ? '…' : price(left)))];
        if (d.cart.error && !counting) { v.say = { text: d.cart.error, bad: true }; }
        v.alts = [{ label: t('shop.ui.remove'), do: () => { clearTimeout(counting); counting = 0; delete want[l.id]; Kit.send('cart_set', { id: l.id, count: 0 }); } }, { label: t('shop.ui.cart_clear'), bad: true, sure: true, do: () => { clearTimeout(counting); counting = 0; want = {}; Kit.send('cart_clear', {}); } }];
        v.go = closed ? { label: closed, off: true } : { label: left < 0 ? t('shop.ui.too_poor') : t('shop.ui.cart_pay'), note: sum === undefined ? '…' : price(sum + fee), off: sum === undefined || left < 0, sure: true, do: () => { if (counting) { flush(); } Kit.send('checkout', { accepted: sum + fee }); } };
      }
    };
  }

  window.Catalog = { MAX: MAX, shop: shop, seeker: seeker, count: count, trend: trend, held: held, compass: compass, nameOf: nameOf };
})();
