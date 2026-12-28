/* Contrats : du jour, de la semaine, les trois Ordres, et ce que le joueur montre de lui (titre, particules, cadre). */
(function () {
  'use strict';
  const { h, face, kv, lab, none, head, row, rows, chip, tile, grid } = Frame, C = Contracts, t = C.t;

  const VIEWS = {
    day(s, ui, v) { C.board(s, ui, v, [{ list: C.ofPeriod(s, 'daily') }]); },
    week(s, ui, v) { v.status = C.renewed(s, 'weekly'); C.board(s, ui, v, [{ list: C.ofPeriod(s, 'weekly') }]); },
    orders(s, ui, v) {
      const ids = Object.keys(C.ORDERS).filter(id => (s.orders || {})[id]), at = ids.includes(ui.order) ? ui.order : ids[0];
      v.body = rows(ids.map(id => { const r = s.orders[id]; return row({ key: id, cls: 'tall', icon: C.heart(id, 'l'), name: C.orderName(id), sub: r.tierName || t('no_rank'), part: C.part(r), partCls: C.look(id).bar, right: r.next > 0 ? r.reputation + ' / ' + r.next : t('top'), on: id === at, do: () => { ui.order = id; Frame.redraw(); } }); }));
      if (!at) { return; }
      const mine = C.ofPeriod(s).filter(c => c.order === at && !c.completed);
      v.cardKey = at;
      v.card = [head({ icon: C.heart(at, 'l'), title: C.orderName(at) }), C.standing(at, s.orders[at]), mine.length ? [lab(t('asked')), rows(mine.map(c => row({ key: c.id, icon: Frame.icon(c.icon), name: c.label, right: Math.floor(100 * c.progress / Math.max(1, c.required)) + ' %',
        do: () => { ui.sel = c.id; Frame.go(c.period === 'weekly' ? 'week' : 'day'); } })))] : null];
    },
    profile(s, ui, v) {
      const p = s.profile || {}, set = (action, id) => () => Kit.send(action, { id: id }), active = list => (list || []).find(e => e.active);
      const colored = e => h('span', { style: /^#[0-9a-fA-F]{6}$/.test(e.color || '') ? { color: e.color } : undefined, text: e.name });
      const words = (list, action, title) => (list || []).length ? [lab(title), h('div', { class: 'picks' }, chip(t('nothing'), set(action, null), { on: !active(list) }), list.map(e => chip(colored(e), set(action, e.id), { on: e.active, key: e.id })))] : null;
      const bare = Object.assign({}, p.avatar, { frame: 'none' }), framed = e => Object.assign({}, p.avatar, { frame: e.id.replace(/^frame_/, '') });
      const any = (p.titles || []).length + (p.particles || []).length + (p.frames || []).length;
      v.body = any ? [words(p.titles, 'title.set', t('titles')), words(p.particles, 'particle.set', t('particles')),
        (p.frames || []).length ? [lab(t('frames')), grid(4, tile({ icon: h('div', { style: { marginBottom: '5px' } }, face(bare, 'l')), name: t('nothing'), on: !active(p.frames), do: set('frame.set', null) }), p.frames.map(e => tile({ key: e.id, icon: h('div', { style: { marginBottom: '5px' } }, face(framed(e), 'l')), name: e.name, on: e.active, do: set('frame.set', e.id) })))] : null] : none(t('none_unlocked'), t('none_unlocked_sub'));
      const title = active(p.titles), aura = active(p.particles);
      v.card = [head({ icon: face(p.avatar, 'l'), title: (p.avatar || {}).name || '', sub: title ? colored(title) : null }), aura ? kv(t('particles'), aura.name) : null,
        Object.keys(C.ORDERS).filter(id => (s.orders || {})[id]).map(id => kv(C.orderName(id), s.orders[id].tierName || t('no_rank')))];
    }
  };

  Frame.page({
    name: 'contracts.ui.title', art: 'mod://skyzer_beyond/pause/img/contracts.webp', ui: { at: 'day' },
    ready: s => !!(s && s.contracts), state: C.receive,
    view(s, ui) {
      const at = VIEWS[ui.at] ? ui.at : 'day', count = period => { const l = C.ofPeriod(s, period); return { note: l.length ? l.filter(c => c.completed).length + '/' + l.length : null, due: l.some(C.ready) }; };
      const v = {
        at: at, title: t('view.' + at), status: C.renewed(s, 'daily'),
        nav: [Object.assign({ id: 'day', label: t('day') }, count('daily')), Object.assign({ id: 'week', label: t('week') }, count('weekly')), '-', { id: 'orders', label: t('view.orders') }, { id: 'profile', label: t('view.profile') }]
      };
      VIEWS[at](s, ui, v);
      return v;
    }
  });
})();
