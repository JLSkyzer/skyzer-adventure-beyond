/* Codex : les collections à gauche, leurs fragments au milieu, l'avancement et la récompense à droite. Le texte d'un fragment non lu n'arrive jamais ici. */
(function () {
  'use strict';
  const { h, t, icon, tile, grid, row, rows, bar, lab, gap, none, price } = Frame, IMG = 'mod://skyzer_beyond/codex/img/';
  const book = { icon: 'mod://skyzer_beyond/icon/minecraft/written_book' };
  const shard = (theme, size) => h('img', { class: 'ic ' + (size || ''), src: IMG + (/^(seve|engrenage|etoiles)$/.test(theme) ? theme : 'neutre') + '.png', alt: '' });
  let seen = null; // un fragment désigné par le jeu ne s'ouvre qu'une fois

  /* Les pages d'une collection, dans l'ordre : fragments puis pages de lore. */
  const pages = s => Object.keys(s.fragments || {}).map(i => Object.assign({ key: 'f' + i }, s.fragments[i])).concat(Object.keys(s.lorePages || {}).map(i => Object.assign({ key: 'l' + i, read: true, lore: true }, s.lorePages[i])));
  function gift(r) {
    if (typeof r !== 'string') { return row({ icon: icon(r), item: r, name: r.name || r.id, right: r.count > 1 ? '× ' + r.count : null }); }
    return row({ name: /\u27e1\s*$/.test(r) ? price(r) : r });
  }

  Kit.onInit(() => Kit.send('init', {}));
  Frame.page({
    name: 'codex.ui.title', art: 'mod://skyzer_beyond/pause/img/codex.webp',
    ready: s => !!(s && s.collections),
    state(s, ui) {
      if (!s.collections) { return; }
      const first = () => { const all = pages(s); return (all.find(p => p.read) || all[0] || {}).key; };
      if (ui.at !== s.open) { ui.at = s.open; ui.sel = first(); }
      if (s.focus && s.focus !== seen) {
        seen = s.focus;
        const cut = s.focus.indexOf('#');
        if (s.focus.slice(0, cut) === s.open) { ui.sel = 'f' + s.focus.slice(cut + 1); }
      }
      if (!pages(s).some(p => p.key === ui.sel)) { ui.sel = first(); }
    },
    view(s, ui) {
      const ids = Object.keys(s.collections), c = s.collections[s.open], sum = k => ids.reduce((n, id) => n + s.collections[id][k], 0);
      const v = { at: s.open, status: ids.length ? t('codex.ui.status', sum('read'), sum('total')) : '',
        nav: ids.map(id => { const x = s.collections[id]; return { id: id, icon: shard(x.theme), label: x.title, tip: x.title.length > 18 ? x.title : null, note: x.read + '/' + x.total, do: () => { if (id !== s.open) { Kit.send('collection.open', { id: id }); } } }; }) };
      if (!c) { v.body = none(t('codex.ui.empty')); return v; }
      const all = pages(s), p = all.find(x => x.key === ui.sel) || {}, open = all.filter(x => x.read), next = open[(open.indexOf(p) + 1) % open.length];
      const see = x => () => { ui.sel = x.key; Frame.redraw(); };
      v.title = c.title;
      v.lead = grid(Math.max(5, Math.min(8, all.length)), all.map(x => tile({ key: x.key, icon: x.lore ? icon(book, 'm') : shard(c.theme, 'm'), on: x === p, cls: x.read ? '' : 'veiled', tip: x.read ? x.title : t('codex.ui.unknown'), do: see(x) })));
      v.bodyKey = ui.sel;
      v.body = h('div', { class: 'read' }, h('span', { class: 'tt', text: p.read ? p.title : t('codex.ui.unknown') }), h('p', { class: p.read ? 'page' : 'sub', text: p.read ? p.text : t('codex.ui.unread') }));
      v.card = [h('h3', { class: 'tt', text: t('codex.ui.collection') }), h('p', { class: c.complete ? 'good' : 'sub', text: c.complete ? t('codex.ui.complete') : t('codex.ui.found', c.read, c.total) }), gap(), bar(c.read / Math.max(1, c.total)),
        (s.rewards || []).length ? [lab(t('codex.ui.rewards')), rows(s.rewards.map(gift))] : null];
      if (!c.complete && s.doubles > 0) { v.alts = [{ label: t('codex.ui.trade') + ' ' + Math.min(s.doubles, s.trade) + '/' + s.trade, tip: t('codex.ui.trade_tip', s.trade), off: s.doubles < s.trade, sure: true, do: () => Kit.send('trade', { id: s.open }) }]; }
      if (open.length > 1) { v.go = { label: t('codex.ui.next'), do: see(next || open[0]) }; }
      return v;
    }
  });
})();
