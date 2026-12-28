/* Accueil : une rubrique à la fois. Le staff corrige le titre et le texte sur place. */
(function () {
  'use strict';
  const { h, t, lab, kv, gap, none } = Frame, K = 'spawn.welcome.';

  /* « 1. … » devient une étape numérotée. */
  const line = text => { const m = /^\s*(\d{1,2})[.)]\s+(.*)$/.exec(text); return m ? h('div', { class: 'num1' }, h('b', { text: m[1] }), h('span', { text: m[2] })) : text.trim() ? h('p', { text: text }) : gap(); };
  const field = (ui, x, prop, area) => h(area ? 'textarea' : 'input', { class: 'inp' + (area ? ' tall' : ''), key: prop + ui.at, maxlength: 4000, spellcheck: 'false', value: x[prop], on: { input: (e, el) => { x[prop] = el.value; Frame.redraw(); } } });

  Frame.page({
    name: K + 'title', art: 'mod://skyzer_beyond/pause/img/chronicles.webp', ui: { at: 0 },
    ready: s => !!(s && s.page),
    state(s, ui, patch) {
      if (!patch || patch.saved === undefined) { return; }
      if (patch.saved) { ui.draft = null; }
      Frame.say(t(K + (patch.saved ? 'saved' : 'refused')), !patch.saved);
    },
    view(s, ui) {
      const page = ui.draft || s.page, list = page.sections || [], x = list[ui.at] || list[0], v = { at: list.indexOf(x), nav: list.map((q, i) => ({ id: i, label: q.title })) };
      if (!x) { v.body = none(t('web.kit.empty')); }
      else if (ui.draft) { v.title = t(K + 'edit'); v.body = [lab(t(K + 'heading')), field(ui, x, 'title'), lab(t(K + 'text')), field(ui, x, 'body', true)]; }
      else { v.title = x.title; v.body = h('div', { class: 'read' }, String(x.body || '').split('\n').map(line)); }
      v.card = [h('div', { class: 'pic', style: { backgroundImage: Frame.url('mod://skyzer_beyond/kit/art/taverne.webp') } }), h('h3', { class: 'tt', text: page.title || '' }), gap(), (page.links || []).map(l => kv(l.label, h('span', { class: 'link', text: l.url })))];
      if (ui.draft) {
        v.alts = [{ label: t('web.kit.cancel'), do: () => { ui.draft = null; Frame.redraw(); } }];
        v.go = { label: t(K + 'save'), off: JSON.stringify(ui.draft) === JSON.stringify(s.page), do: () => Kit.send('save', { lang: s.lang, page: ui.draft }) };
      } else {
        if (s.staff && x) { v.alts = [{ label: t(K + 'edit'), do: () => { ui.draft = JSON.parse(JSON.stringify(s.page)); Frame.say(''); } }]; }
        if (s.bookAvailable) { v.go = { label: t(K + 'act1'), do: () => Kit.send('kit:open', { screen: 'book' }) }; }
      }
      return v;
    }
  });
})();
