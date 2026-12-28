/* Champs de l'éditeur des Chroniques. Chaque champ écrit dans le brouillon ; Forms.scope change quand le brouillon change. */
(function () {
  'use strict';
  const { h, icon, row, rows, chip, flag, step } = Frame;
  const t = (k, ...a) => Kit.t('chronicles.editor.' + k, ...a), named = (k, id) => { const v = Kit.t(k); return v.startsWith('skyzer_beyond.') ? id : v; };
  const PALETTE = ['#1D9E75', '#fb923c', '#a855f7', '#38bdf8', '#ff7a45', '#fac775', '#ef4444', '#8b949e'];
  let raw = {}; // texte en cours de frappe, tel quel (« 1, » n'est pas encore un nombre)

  const Forms = {
    t: t, named: named, PALETTE: PALETTE, scope: '',
    reset() { raw = {}; },
    tx: v => !v ? '' : typeof v === 'string' ? v : v[Kit.lang] || v.en_us || v.fr_fr || '',
    item: id => /^[a-z0-9_.-]+:[a-z0-9_./-]+$/.test(id || '') ? { icon: 'mod://skyzer_beyond/icon/' + id.replace(':', '/') } : null,
    short: id => String(id || '').replace(/^#?[^:]*:/, '')
  };
  const line = Forms.line = (label, control, tip) => h('label', { class: 'fl', tip: tip }, h('span', { text: label }), control);

  function input(name, value, set, o) {
    const c = o || {}, k = Forms.scope + '/' + name;
    return h(c.area ? 'textarea' : 'input', { class: 'inp', key: k, maxlength: c.max || 4000, spellcheck: 'false', placeholder: c.hint || '', value: raw[k] !== undefined ? raw[k] : value === undefined || value === null ? '' : value, on: {
      input: (e, el) => { raw[k] = el.value; set(el.value); Frame.redraw(); }, change: () => { delete raw[k]; Frame.redraw(); },
      keydown: (e, el) => { if (Kit.key(e) === 13 && !c.area) { e.preventDefault(); e.stopPropagation(); el.blur(); } } } });
  }
  Forms.input = input;
  /* Un champ facultatif vidé retire la propriété. */
  Forms.text = (name, label, obj, prop, optional) => line(label, input(name + prop, obj[prop], v => { if (optional && v === '') { delete obj[prop]; } else { obj[prop] = v; } }));
  Forms.number = (name, label, obj, prop, by) => line(label, input(name + prop, obj[prop] === undefined ? '' : obj[prop] / (by || 1), v => { const n = Number(v.replace(',', '.')); if (v !== '' && isFinite(n)) { obj[prop] = by ? Math.round(n * by) : n; } }));
  Forms.step = (label, obj, prop, o) => h('div', { class: 'fl' }, h('span', { text: label }), step(obj[prop] === undefined ? (o || {}).or || 0 : obj[prop], v => { obj[prop] = v; Frame.redraw(); }, o));
  Forms.flag = (label, obj, prop, then, or) => { const on = obj[prop] === undefined ? !!or : !!obj[prop]; return flag(label, on, () => { obj[prop] = !on; if (then) { then(); } Frame.redraw(); }); };
  Forms.picks = (label, values, now, set) => h('div', {}, label ? h('div', { class: 'lab', text: label }) : null, h('div', { class: 'kinds' }, values.map(v => chip(v[1], () => { set(v[0]); Frame.redraw(); }, { on: v[0] === now, key: v[0] }))));

  /* Texte bilingue : une clé de traduction (chaîne), ou un texte par langue. Facultatif : vidé dans les deux langues, il disparaît. */
  Forms.both = function (name, obj, prop, o) {
    const c = o || {}, v = obj[prop];
    if (typeof v === 'string') { return line(t('lang_key'), input(name + prop, v, x => { if (c.optional && x === '') { delete obj[prop]; } else { obj[prop] = x; } })); }
    const put = lang => x => { const n = Object.assign({ fr_fr: '', en_us: '' }, obj[prop], { [lang]: x }); if (c.optional && !n.fr_fr && !n.en_us) { delete obj[prop]; } else { obj[prop] = n; } };
    return [['fr_fr', 'FR'], ['en_us', 'EN']].map(([lang, tag]) => h('label', { class: 'fl both' }, h('span', { text: tag }), input(name + prop + lang, v && v[lang], put(lang), { area: c.area, max: c.max, hint: c.hint })));
  };

  Forms.color = (name, label, obj, prop, or) => {
    const now = String(obj[prop] || or);
    return h('div', {}, h('div', { class: 'lab', text: label }), h('div', { class: 'hue' }, h('div', { class: 'dots' }, PALETTE.map(c => h('button', { class: 'dot' + (c.toLowerCase() === now.toLowerCase() ? ' on' : ''), 'aria-label': c, style: { background: c }, on: { click: () => { obj[prop] = c; Forms.reset(); Frame.redraw(); } } }))),
      input(name + prop, now, v => { obj[prop] = v; }, { max: 7 })));
  };

  /* Bouton qui ouvre le choix d'un objet ; ses données (NBT) suivent s'il en porte. */
  Forms.thing = (label, id, choose) => h('div', { class: 'fl' }, h('span', { text: label }), h('button', { class: 'chip thing', tip: id, on: { click: choose } }, icon(Forms.item(id)), h('span', { class: 'l', text: Forms.short(id) || t('pick_item') })));

  /* Volet : une ligne qui s'ouvre. */
  Forms.fold = (key, on, toggle, o, inside) => [row(Object.assign({ key: 'v' + key, on: on, do: toggle }, o)), on ? h('div', { class: 'fold', key: 'w' + key }, inside()) : null];
  Forms.folds = (...items) => h('div', { class: 'folds' }, items);

  /*
   * L'élément a changé côté serveur pendant que le brouillon était ouvert (lien, mode, déplacement, autre membre du
   * staff) : les champs modifiés ici sont gardés, les autres suivent le serveur. Si le même champ a changé des deux
   * côtés, le brouillon garde son ancienne révision : l'enregistrement sera refusé au lieu d'écraser.
   */
  Forms.merge = function (base, mine, theirs) {
    const out = JSON.parse(JSON.stringify(theirs));
    let clash = false;
    new Set([base, mine, theirs].flatMap(Object.keys)).forEach(k => {
      const was = JSON.stringify(base[k]), kept = JSON.stringify(mine[k]), now = JSON.stringify(theirs[k]);
      if (k === 'revision' || kept === was) { return; }
      if (now !== was && now !== kept) { clash = true; }
      if (mine[k] === undefined) { delete out[k]; } else { out[k] = mine[k]; }
    });
    if (clash && base.revision !== undefined) { out.revision = base.revision; }
    return out;
  };

  window.Forms = Forms;
})();
