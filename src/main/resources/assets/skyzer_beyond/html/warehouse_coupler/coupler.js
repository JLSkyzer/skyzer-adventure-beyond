/* Coupleur : seul, à l'entrée ou à la sortie d'une chaîne. Tout se règle tout de suite, la machine reste visible. */
(function () {
  'use strict';
  const { h, icon, lab, gap, head, chip, slots } = Frame, t = (k, ...a) => Kit.t('warehouse.' + k, ...a);
  const ROLES = ['input', 'output', 'fuel', 'unknown'], COLORS = ['#34d399', '#38bdf8', '#fbbf24', '#f87171', '#c084fc', '#fb923c', '#f472b6', '#e5e7eb'];

  // Des faces qui montrent les mêmes cases n'en font qu'une ligne.
  function faces(list) {
    const by = {}, out = [];
    list.forEach(s => (by[s.face] = by[s.face] || []).push(s));
    Object.keys(by).forEach(f => {
      const key = by[f].map(s => s.index + s.role + s.fixed).join(), same = out.find(r => r.key === key);
      if (same) { same.faces.push(f); same.ids.forEach((l, i) => l.push(by[f][i].id)); } else { out.push({ key: key, faces: [f], slots: by[f], ids: by[f].map(s => [s.id]) }); }
    });
    return out;
  }
  const pick = (item, on, tip, act) => h('button', { class: 'pick' + (on ? ' on' : ''), item: item, tip: item ? null : tip, on: { click: act } }, item ? icon(item, 'm') : t('coupler.auto'));

  Frame.page({
    name: 'warehouse.coupler', art: 'mod://skyzer_beyond/kit/art/chaine.webp',
    view(s) {
      const chained = s.mode && s.mode !== 'alone', all = s.slots || [], w = (s.work || [])[0];
      const bad = s.status !== 'ok' ? 'status.' + s.status : !s.found ? 'cause.no_machine' : s.cause !== 'none' ? 'cause.' + s.cause : chained && !s.paired ? 'cause.no_pair' : '';
      const seen = ['input', 'reserved', 'output', 'fuel', 'unknown'].filter(r => all.some(x => x.role === r)), exit = s.mode === 'exit';
      return {
        status: t(bad || (chained ? 'coupler.linked' : all.length ? 'coupler.ok' : 'coupler.mouth')), ok: !bad, bad: !!bad, at: s.mode,
        nav: ['alone', 'entry', 'exit'].map(m => ({ id: m, label: t('coupler.nav.' + m), tip: t('coupler.' + m + '.tip'), do: () => Kit.send('mode', { mode: m }) })),
        live: t(chained ? 'coupler.live_chain' : 'coupler.live'),
        card: [
          head({ icon: icon(s.machine, 'l'), title: s.found ? s.machine.name : t('coupler.none'), sub: t('coupler.' + (s.mode || 'alone') + '.tip') }),
          w ? h('div', { class: 'flow' }, w.in.map(i => icon(i, 'm')), h('i', { class: 'arr' }), icon(w.item, 'm'), h('b', { text: '× ' + w.runs })) : null,
          chained ? [lab(t('coupler.color')), h('div', { class: 'dyes', tip: t('coupler.color.tip') }, COLORS.map((c, i) => h('button', { class: s.color === i ? 'on' : '', style: { background: c }, on: { click: () => Kit.send('color', { color: i }) } })))] : null,
          (s.lines || []).length ? [lab(t('coupler.does')), h('div', { class: 'picks' }, pick(null, !s.does, t('coupler.auto.tip'), () => Kit.send('does', { id: '' })), s.lines.map(x => pick(x.item, x.id === s.does, null, () => Kit.send('does', { id: x.id }))))] : null,
          all.length && !exit ? [lab(t('coupler.slots')), faces(all).map(r => h('div', { class: 'face' }, h('span', { class: 'l', text: r.faces.length >= 6 ? t('face.all') : r.faces.map(f => t('face.' + f)).join(', ') }),
            h('div', { class: 'cases' }, r.slots.map((x, i) => h('button', { class: 'case ' + x.role + (x.fixed ? ' fixed' : ''), text: String(x.index + 1), tip: t('role.' + x.role) + '\n' + t('coupler.role_tip'),
              on: { click: () => { const n = ROLES[(ROLES.indexOf(x.role) + 1) % ROLES.length]; r.ids[i].forEach(id => Kit.send('role', { slot: id, role: n })); }, contextmenu: () => r.ids[i].forEach(id => Kit.send('role', { slot: id, role: '' })) } }))))),
          h('div', { class: 'key' }, seen.map(r => h('span', { class: r }, h('i', {}), t('role.' + r))))] : null,
          !exit && (s.fire || all.some(x => x.role === 'fuel')) && (s.fuels || []).length ? [lab(t('coupler.fuel')), h('div', { class: 'picks' }, s.fuels.map(x => pick(x.item, x.id === s.fuel, null, () => Kit.send('fuel', { item: x.id === s.fuel ? '' : x.id }))))] : null
        ]
      };
    }
  });
})();
