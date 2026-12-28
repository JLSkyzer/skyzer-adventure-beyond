/* Plaque d'un Ordre : ses Contrats, ses paliers, ce qu'il réserve au Comptoir. */
(function () {
  'use strict';
  const { icon, none, head, row, rows, tile, grid } = Frame, C = Contracts, t = C.t;

  Frame.page({
    ui: { at: 'board' }, ready: s => !!(s && s.plaque), state: C.receive,
    view(s, ui) {
      const id = s.plaque, r = (s.orders || {})[id], tiers = s.tiers || [], shop = s.articles || [], all = C.ofPeriod(s), at = ui.at === 'shop' && !shop.length ? 'board' : ui.at, reached = tiers.filter(x => x.reached).length;
      const v = {
        at: at, name: t('short.' + id), art: 'mod://skyzer_beyond/kit/art/' + C.look(id).art + '.webp', status: r ? r.tierName || t('no_rank') : '', title: t('view.' + at),
        nav: [{ id: 'board', label: t('title'), note: all.length ? all.filter(c => c.completed).length + '/' + all.length : null, due: all.some(C.ready) }, { id: 'tiers', label: t('tiers'), note: tiers.length ? reached + '/' + tiers.length : null },
          shop.length ? { id: 'shop', label: t('shop_nav'), note: shop.length } : null].filter(Boolean)
      };
      if (at === 'board') {
        C.board(s, ui, v, [{ title: t('day') + ', ' + C.renewed(s, 'daily').toLowerCase(), list: C.ofPeriod(s, 'daily') }, { title: t('week') + ', ' + C.renewed(s, 'weekly').toLowerCase(), list: C.ofPeriod(s, 'weekly') }], true);
        return v;
      }
      v.card = r ? [head({ icon: C.heart(id, 'l'), title: C.orderName(id) }), C.standing(id, r)] : null;
      if (at === 'tiers') {
        v.body = tiers.length ? rows(tiers.map((x, i) => row({ key: i, name: x.name, sub: (x.unlocks || []).join(', ') || null, right: Frame.h('span', { class: x.reached ? 'good' : '', text: x.reached ? t('reached') : String(x.min) }) }))) : none(t('top'));
      } else {
        v.body = grid(4, shop.map((a, i) => tile({ key: i, icon: icon(a.icon, 'm'), name: a.name, note: (tiers[a.tier] || {}).name || t('shop_tier', a.tier), off: a.tier >= reached, item: a.icon })));
      }
      return v;
    }
  });
})();
