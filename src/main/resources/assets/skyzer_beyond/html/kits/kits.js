/* Kits : ce qu'il y a dedans, et quand on peut le reprendre. */
(function () {
  'use strict';
  const { h, icon, lab, none, head, row, rows, grid, tile } = Frame, t = (k, ...a) => Kit.t('essentials.kits.' + k, ...a), SHOWN = 5;
  const name = k => (k.name && (k.name[Kit.lang] || k.name.en_us || k.name.fr_fr)) || k.id;
  let since = Date.now(), timer = 0;
  const left = k => Math.max(0, (k.remainingMs || 0) - (Date.now() - since)), ready = k => !k.once && !left(k);
  function wait(k) {
    const s = Math.ceil(left(k) / 1000), d = Math.floor(s / 86400), hr = Math.floor(s % 86400 / 3600), m = Math.floor(s % 3600 / 60);
    return d ? t('dh', d, hr) : hr ? t('hm', hr, m) : m ? t('ms', m, s % 60) : t('s', s);
  }

  Frame.page({
    name: 'essentials.kits.title', art: 'mod://skyzer_beyond/kit/art/comptoir.webp', obj: true,
    state(s, ui, p) { Frame.heard(s, p); since = Date.now(); clearInterval(timer); timer = setInterval(() => { if ((Kit.state.kits || []).some(k => k.remainingMs > 0)) { Frame.redraw(); } }, 1000); },
    view(s, ui) {
      const all = s.kits || [], k = all.find(x => x.id === ui.sel) || all.find(ready) || all[0], n = all.filter(ready).length;
      if (!k) { return { title: t('title'), body: none(t('empty')) }; }
      const say = x => x.once ? t('once') : left(x) ? t('wait', wait(x)) : h('span', { class: 'good', text: t('ready') });
      return {
        title: t('title'), status: n ? t('ready_n', n) : t('ready_0'), ok: n > 0, cardKey: k.id,
        body: rows(all.map(x => row({ key: x.id, icon: icon(x.icon, 'm'), name: name(x), sub: say(x), on: x === k, off: !ready(x) && x !== k, do: () => { ui.sel = x.id; ui.say = null; Frame.redraw(); }, right: [(x.items || []).slice(0, SHOWN).map(i => icon(i)), x.items.length > SHOWN ? '+' + (x.items.length - SHOWN) : null] }))),
        card: [head({ icon: icon(k.icon, 'l'), title: name(k), sub: say(k) }), lab(t('inside')), grid(4, (k.items || []).map((i, at) => tile({ key: at, icon: icon(i), item: i, note: '× ' + i.count })))],
        go: { label: t('claim'), note: left(k) && !k.once ? wait(k) : null, off: !ready(k), do: () => Kit.send('claim', { id: k.id }) }
      };
    }
  });
})();
