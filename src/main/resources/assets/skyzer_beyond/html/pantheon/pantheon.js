/* Panthéon : un classement par entrée de gauche, le podium en grand, la suite en liste. */
(function () {
  'use strict';
  const { h, price, face, none, row, rows } = Frame, t = (k, ...a) => Kit.t('spawn.pantheon.' + k, ...a), me = e => !!(Kit.init.me && Kit.init.me.name === e.name);
  function value(b, e) {
    if (b.format === 'MONEY') { return price(e.value); }
    const d = b.format === 'DATE' ? /^(\d{4})-(\d\d)-(\d\d)$/.exec(e.valueText) : null;
    return d ? new Date(+d[1], d[2] - 1, +d[3]).toLocaleDateString(Kit.lang.replace('_', '-'), { day: 'numeric', month: 'long', year: 'numeric' }) : b.format === 'NUMBER' ? e.value.toLocaleString(Kit.lang.replace('_', '-')) : e.valueText;
  }

  Frame.page({
    name: 'spawn.pantheon.short', art: 'mod://skyzer_beyond/kit/art/palais.webp',
    view(s, ui) {
      const all = s.boards || [], b = all.find(x => x.id === ui.at) || all[0], rank = x => { const i = x.entries.findIndex(me); return i < 0 ? null : '#' + (i + 1); };
      if (!b) { return { title: '', body: none(t('empty')) }; }
      const l = b.entries, mine = rank(b);
      return {
        at: b.id, title: b.label, status: mine ? t('you', mine) : l.length ? t('you_out') : '', nav: all.length > 1 ? all.map(x => ({ id: x.id, label: x.label, note: rank(x), tip: x.label.length > 22 ? x.label : null })) : [],
        lead: l.length ? h('div', { class: 'podium' }, [1, 0, 2].map(i => { const e = l[i]; return h('div', { class: 'p' + (i + 1), key: i }, e ? [face(e.avatar), h('div', { class: 'n', text: e.name }), h('div', { class: 'v' }, value(b, e))] : null, h('b', { class: 'tt', text: String(i + 1) })); })) : null,
        body: l.length ? rows(l.slice(3).map((e, i) => row({ key: e.uuid, cls: 'thin', on: me(e), icon: [h('span', { class: 'rk', text: String(i + 4) }), face(e.avatar)], name: e.name, right: value(b, e) }))) : none(t('empty'))
      };
    }
  });
})();
