/* Le cadre commun des interfaces en jeu (docs/INTERFACES.md). Une page décrit son contenu ; le cadre le place :
 * à gauche où je suis, au milieu ce que je regarde, à droite ce que je vais faire, l'action orange toujours en bas.
 * Chaque état redessine la description, et seul ce qui a changé est remplacé : le texte en cours de saisie, le défilement et
 * les images restent. Tout texte passe par textContent. Chargé après kit.js. */
(function () {
  'use strict';
  const SVG = 'http' + '://www.w3.org/2000/svg';
  const SVG_TAGS = new Set(['svg', 'g', 'path', 'circle', 'rect', 'line', 'polyline', 'polygon', 'text', 'image', 'defs', 'clipPath', 'ellipse', 'pattern', 'use']);
  const EVENTS = ['click', 'contextmenu', 'input', 'change', 'mousedown', 'keydown', 'dblclick', 'mouseover', 'mouseout', 'wheel'];
  let calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const K = 'web.kit.';
  let page = null, root = null, shown = false, me = {}, layout = null, sure = null, sureTimer = 0, goNow = null, byMouse = false, broken = false, slow = 0;

  // ---------------------------------------------------------------- construire
  function safe(url) { return /^(mod:|data:image\/)/.test(url); }
  function cssUrl(url) { return safe(url) && !/["\\\n]/.test(url) ? 'url("' + url + '")' : 'none'; }

  /* h('button', { class, text, on: { click }, tip, item, key, value, style, disabled }, ...enfants) */
  function h(tag, attrs, ...kids) {
    const e = SVG_TAGS.has(tag) ? document.createElementNS(SVG, tag) : document.createElement(tag);
    const a = attrs || {};
    for (const k in a) {
      const v = a[k];
      if (v === undefined || v === null || v === false) { continue; }
      if (k === 'on') { e._on = v; } else if (k === 'item') { e._item = v; } else if (k === 'key') { e._key = String(v); }
      else if (k === 'keep') { e._keep = true; } else if (k === 'draw') { e._draw = v; }
      else if (k === 'value') { e._value = String(v); e.value = e._value; }
      else if (k === 'text') { e.textContent = String(v); }
      else if (k === 'tip') { e.setAttribute('data-tip', String(v)); }
      else if (k === 'style' && typeof v === 'object') { for (const p in v) { if (p.startsWith('--')) { e.style.setProperty(p, v[p]); } else { e.style[p] = v[p]; } } }
      else if (k.startsWith('on')) { throw new Error('use on: {}'); }
      else if ((k === 'src' || k === 'href') && !safe(String(v))) { continue; }
      else { e.setAttribute(k, v === true ? '' : String(v)); }
    }
    add(e, kids);
    return e;
  }
  function add(e, kids) {
    for (const c of kids) {
      if (c === null || c === undefined || c === false || c === '') { continue; }
      if (Array.isArray(c)) { add(e, c); } else { e.appendChild(c instanceof Node ? c : document.createTextNode(String(c))); }
    }
  }

  // ---------------------------------------------------------------- remplacer seulement ce qui change
  function same(a, b) { return a.nodeType === b.nodeType && a.nodeName === b.nodeName && a._key === b._key; }
  function morph(old, next) {
    if (old.nodeType !== 1) { if (old.nodeValue !== next.nodeValue) { old.nodeValue = next.nodeValue; } return; }
    old._on = next._on; old._item = next._item; old._draw = next._draw;
    for (const a of [...old.attributes]) { if (!next.hasAttribute(a.name) && !(old._keep && a.name === 'style')) { old.removeAttribute(a.name); } }
    for (const a of next.attributes) { if (old.getAttribute(a.name) !== a.value) { old.setAttribute(a.name, a.value); } }
    // un champ où l'on écrit garde sa saisie tant que la page n'en veut pas une autre
    if (next._value !== undefined && old.value !== next._value && (old !== document.activeElement || next._value !== old._value)) { old.value = next._value; }
    old._value = next._value;
    if (old._keep) { return; } // la page le dessine elle-même (carte, plan)
    children(old, next);
  }
  function children(old, next) {
    const keyed = new Map();
    for (const c of old.childNodes) { if (c._key !== undefined) { keyed.set(c.nodeName + c._key, c); } }
    let at = old.firstChild;
    for (const n of [...next.childNodes]) {
      let hit = n._key !== undefined ? keyed.get(n.nodeName + n._key) : null;
      if (!hit && at && same(at, n)) { hit = at; }
      if (hit && same(hit, n)) {
        if (hit === at) { at = at.nextSibling; } else { old.insertBefore(hit, at); }
        morph(hit, n);
      } else { old.insertBefore(n, at); }
    }
    while (at) { const gone = at; at = at.nextSibling; gone.remove(); }
  }

  for (const type of EVENTS) {
    document.addEventListener(type, function (e) {
      for (let n = e.target; n && n !== document; n = n.parentNode) {
        const f = n._on && n._on[type];
        if (!f) { continue; }
        if (n.disabled) { return; }
        if (type === 'click') { Kit.send('kit:click', {}); }
        f(e, n);
        return;
      }
    }, type === 'wheel' ? { passive: true } : undefined);
  }

  // ---------------------------------------------------------------- pièces
  const tr = (key, ...args) => Kit.t(key, ...args);
  const list = v => Array.isArray(v) ? v : v ? [v] : [];

  /* Un montant : les chiffres du serveur, le losange dessiné par le cadre. */
  function price(v, cls) {
    const t = typeof v === 'number' ? Kit.money(v, Kit.lang) : String(v === undefined || v === null ? '' : v);
    return h('span', { class: 'pr ' + (cls || '') }, t.replace(/[\s\u00a0]*\u27e1\s*$/, ''), h('i', { class: 'ec' }));
  }
  /* Une icône d'objet : infobulle du jeu et touches de JEI au survol. */
  function icon(item, size) {
    if (!item) { return h('span', { class: 'ic ' + (size || '') }); }
    return h('img', { class: 'ic ' + (size || ''), src: item.icon, alt: '', item: item });
  }
  function face(avatar, size) {
    const uuid = String((avatar && avatar.uuid) || '').replace(/-/g, '').toLowerCase();
    const frame = avatar && /^[a-z0-9_]{1,24}$/.test(avatar.frame || '') && avatar.frame !== 'none' ? ' f-' + avatar.frame : '';
    return h('img', { class: 'fc ' + (size || '') + frame, src: /^[0-9a-f]{32}$/.test(uuid) ? 'mod://skyzer_beyond/avatar/' + uuid + '.png' : null, alt: '' });
  }
  const kv = (label, value, tip) => h('div', { class: 'kv', tip: tip }, h('span', {}, label), h('span', {}, value));
  const lab = text => h('div', { class: 'lab', text: text });
  const gap = () => h('div', { class: 'gap' });
  const bar = (part, cls) => h('div', { class: 'pg ' + (cls || '') }, h('i', { style: { width: Math.max(0, Math.min(1, part || 0)) * 100 + '%' } }));
  const none = (text, sub) => h('div', { class: 'none' }, h('div', { text: text }), sub ? h('small', { text: sub }) : null);
  function head(o) { return h('div', { class: 'top' }, o.icon || null, h('div', {}, h('h3', { class: 'tt', text: o.title }), o.sub ? h('div', { class: 'sub' }, o.sub) : null)); }

  /* Ligne d'une liste : { icon, name, sub, right, on, due, off, tip, item, key, do, menu } */
  function row(o) {
    return h(o.do ? 'button' : 'div', { class: 'row' + (o.on ? ' on' : '') + (o.off ? ' off' : '') + (o.cls ? ' ' + o.cls : ''), key: o.key, tip: o.tip, item: o.item, on: { click: o.do, contextmenu: o.menu } },
      o.icon, h('div', { class: 'w' }, h('div', { class: 'n' }, o.name), o.sub || o.sub === 0 ? h('div', { class: 's' }, o.sub) : null, o.part !== undefined ? bar(o.part, o.partCls) : null),
      o.right !== undefined && o.right !== null ? h('div', { class: 'r' }, o.right) : null, o.due ? h('i', { class: 'due' }) : null);
  }
  /* Tuile d'une grille : { icon, name, note, on, off, tip, item, key, do, menu } */
  function tile(o) {
    return h('button', { class: 'tile' + (o.on ? ' on' : '') + (o.off ? ' off' : '') + (o.name ? '' : ' mini') + (o.cls ? ' ' + o.cls : ''), key: o.key, tip: o.tip, item: o.item, disabled: o.disabled, on: { click: o.do, contextmenu: o.menu } },
      o.icon, o.name ? h('span', { class: 'n' }, h('span', { text: o.name })) : null, o.note !== undefined && o.note !== null ? h('small', {}, o.note) : null, o.due ? h('i', { class: 'due' }) : null);
  }
  /* Carte illustrée : { img, name, sub, on, key, do } */
  function shot(o) {
    return h('button', { class: 'tile shot' + (o.on ? ' on' : '') + (o.off ? ' off' : ''), key: o.key, on: { click: o.do } },
      h('span', { class: 'art', style: { backgroundImage: cssUrl(o.img) } }), h('span', { class: 't' }, h('span', { class: 'tt n', text: o.name }), o.sub ? h('span', { class: 's' }, o.sub) : null));
  }
  const rows = (...items) => h('div', { class: 'rows' }, items);
  const grid = (n, ...items) => h('div', { class: 'grid', style: { '--n': n } }, items);
  /* Bouton neutre : { on, off, tip, bad } */
  function chip(label, fn, o) {
    const c = o || {};
    const id = 'c' + label, twice = c.sure && sure === id;
    return h('button', { class: 'chip' + (c.on ? ' on' : '') + (c.bad ? ' bad' : '') + (c.cls ? ' ' + c.cls : ''), disabled: c.off, tip: c.tip, key: c.key, on: { click: c.sure ? () => ask(id, fn) : fn } }, twice ? tr(K + 'sure') : label);
  }
  const chips = (...items) => h('div', { class: 'qs' }, items);
  const toggle = (on, fn, o) => h('button', { class: 'tog' + (on ? ' on' : ''), disabled: !fn, tip: (o || {}).tip, role: 'switch', 'aria-checked': on ? 'true' : 'false', on: { click: fn } });
  /* Réglage oui ou non : toute la ligne se clique. */
  const flag = (label, on, fn, sub) => h(fn ? 'button' : 'div', { class: 'row flag', on: { click: fn } }, h('div', { class: 'w' }, h('div', { class: 'n' }, label), sub ? h('div', { class: 's' }, sub) : null), h('i', { class: 'tog' + (on ? ' on' : '') }));

  /* Champ de saisie : son texte vit dans ui.f[nom]. { hint, max, enter, live, cls, type, area } */
  function field(name, o) {
    const c = o || {}, f = page.ui.f;
    const a = { class: 'inp ' + (c.cls || ''), 'data-f': name, 'data-draft': c.area && f[name] && f[name].trim() && f[name] !== c.start ? '1' : null, maxlength: c.max || 64, placeholder: c.hint || '', spellcheck: 'false', key: 'f:' + name, tip: c.tip, disabled: c.off,
      value: f[name] === undefined ? (c.start === undefined ? '' : c.start) : f[name], on: {
        input: (e, el) => { f[name] = el.value; if (c.live) { c.live(el.value); } redraw(); },
        change: c.change ? (e, el) => { const v = el.value; delete f[name]; c.change(v); } : undefined,
        keydown: (e, el) => {
          if (Kit.key(e) !== 13 || c.area) { return; }
          e.preventDefault(); e.stopPropagation();
          if (c.enter) { c.enter(el.value); } else if (c.change) { el.blur(); } else { press(); }
        } } };
    // un grand montant est juste assez large pour son texte
    if (/\bbig\b/.test(a.class)) { a.style = 'width:' + (Math.max(1, String(a.value).length || a.placeholder.length) * .56 + .6) + 'em'; }
    return h(c.area ? 'textarea' : 'input', a);
  }
  const find = (name, hint, live) => field(name, { hint: hint, cls: 'find', live: live, enter: live || (() => {}) }); // Entrée cherche, elle n'agit jamais
  /* Quantité : − valeur + ; Maj saute de 10 ; la valeur se tape aussi. */
  function step(value, set, o) {
    const c = Object.assign({ min: 1, max: 1e9, by: 1 }, o), put = v => set(Math.max(c.min, Math.min(c.max, v)));
    const go = sign => e => put(value + sign * c.by * (e.shiftKey ? 10 : 1));
    return h('div', { class: 'step' }, h('button', { on: { click: go(-1) }, disabled: value <= c.min, 'aria-label': '-' }, '−'),
      c.show ? h('output', {}, c.show) : h('input', { class: 'num', inputmode: 'numeric', maxlength: 9, value: value, key: 'num', on: {
        change: (e, el) => { const n = parseInt(el.value.replace(/\D/g, ''), 10); if (isNaN(n)) { el.value = value; } else { put(n); } },
        keydown: (e, el) => { if (Kit.key(e) === 13) { e.preventDefault(); e.stopPropagation(); el.blur(); } } } }),
      h('button', { on: { click: go(1) }, disabled: value >= c.max, 'aria-label': '+' }, '+'));
  }
  /* Vraies cases du jeu, posées ici. */
  const slots = (id, cols, lines) => h('div', { class: 'cells', 'data-slots': id, style: { '--c': cols, '--l': lines } });
  const bag = () => [lab(tr(K + 'bag')), slots('inventory', 9, 3), h('div', { class: 'hot' }), slots('hotbar', 9, 1)];
  /* Objets montrés comme des cases, sans en être. { n, each(item, i) -> on } */
  function pile(items, o) {
    const c = Object.assign({ n: 9, least: 0 }, o), all = items.slice();
    while (all.length < c.least || all.length % c.n) { all.push(null); }
    return h('div', { class: 'pile', style: { '--n': c.n } }, all.map((it, i) => h(c.each && it ? 'button' : 'div', { class: 'sl' + (c.on && c.on(it, i) ? ' on' : ''), item: it || undefined, on: { click: it && c.each ? () => c.each(it, i) : undefined } },
      it ? icon(it) : null, it && it.count > 1 ? h('span', { class: 'ct', text: short(it.count) }) : null)));
  }
  /* Feuilleter une longue liste : page à partir de 0. */
  const pager = (page, pages, fn) => pages > 1 ? h('div', { class: 'pager' }, chip('‹', () => fn(page - 1), { off: page < 1 }), h('span', { class: 'lab0', text: (page + 1) + ' / ' + pages }), chip('›', () => fn(page + 1), { off: page + 1 >= pages })) : null;
  /* Un instant passé : l'heure s'il est d'aujourd'hui, sinon le jour et l'heure. */
  function when(ms) {
    const d = new Date(ms), l = Kit.lang.replace('_', '-'), hour = d.toLocaleTimeString(l, { hour: '2-digit', minute: '2-digit' });
    return d.toDateString() === new Date().toDateString() ? hour : d.toLocaleDateString(l, { day: 'numeric', month: 'short' }) + ', ' + hour;
  }
  /* Un temps écoulé, en minutes. */
  const ago = m => m < 1 ? tr(K + 'now') : m < 60 ? tr(K + 'ago_m', Math.floor(m)) : m < 1440 ? tr(K + 'ago_h', Math.floor(m / 60)) : tr(K + 'ago_d', Math.floor(m / 1440));
  /* Un nombre à virgule, dans la langue du joueur. */
  const num = n => Number(n).toLocaleString(Kit.lang.replace('_', '-'), { maximumFractionDigits: 2 });
  /* Le même, sans espace : pour un champ où il se retape. */
  const plain = n => /^fr/.test(Kit.lang) ? String(n).replace('.', ',') : String(n);
  /* 12 345 -> 12,3k */
  function short(n) {
    if (n < 1000) { return String(n); }
    const u = n < 1e6 ? [1e3, 'k'] : n < 1e9 ? [1e6, 'M'] : [1e9, 'G'], v = n / u[0];
    return (v < 100 ? Math.floor(v * 10) / 10 : Math.floor(v)).toLocaleString(Kit.lang.replace('_', '-')) + u[1];
  }

  // ---------------------------------------------------------------- le cadre
  function ask(key, fn) {
    clearTimeout(sureTimer);
    if (sure === key) { sure = null; fn(); } else { sure = key; sureTimer = setTimeout(() => { sure = null; redraw(); }, 4000); }
    redraw();
  }
  function press() { if (goNow && !goNow.off) { Kit.send('kit:click', {}); if (goNow.sure) { ask('go', goNow.do); } else { goNow.do(); } } }

  function navRow(v, e) {
    if (e === '-') { return h('hr'); }
    if (e.fold) { return folder(v, e); }
    if (e.head) { return h('div', { class: 'grp', text: e.head, style: e.color ? { color: e.color } : undefined }); }
    return h('button', { key: 'n:' + e.id, class: e.id === v.at ? 'on' : '', disabled: e.off, tip: e.tip, on: { click: () => go(e.id, e.do) } }, e.icon || null,
      h('span', { class: 'l', text: e.label }), e.note !== undefined && e.note !== null && e.note !== '' ? h('b', { class: e.due ? 'due' : '' }, e.note) : e.due ? h('i', { class: 'due' }) : null);
  }
  /* Groupe qu'on replie : { fold, label, color, note, kids }. Une longue liste n'ouvre que le groupe où l'on est. */
  const SHORT = 14;
  let lastAt = null;
  function folder(v, e) {
    const here = e.kids.some(k => k.id === v.at), due = e.kids.some(k => k.due), folds = page.ui.folds;
    const open = e.fold in folds ? folds[e.fold] : here || list(v.nav).reduce((n, x) => n + (x.fold ? x.kids.length : 0), 0) <= SHORT;
    return [h('button', { class: 'grp' + (open ? ' open' : ''), key: 'g:' + e.fold, 'aria-expanded': open ? 'true' : 'false', on: { click: () => { folds[e.fold] = !open; redraw(); } } },
      h('i', { class: 'arw' }), h('span', { class: 'l', text: e.label, style: e.color ? { color: e.color } : undefined }), open ? null : h('b', { class: due ? 'due' : '' }, e.note)), open ? e.kids.map(k => navRow(v, k)) : null];
  }
  /* L'entrée où l'on arrive se voit : son groupe s'ouvre et la liste défile jusqu'à elle. */
  function arrive(v) {
    if (!v.at || v.at === lastAt) { return false; }
    const home = list(v.nav).find(e => e.fold && e.kids.some(k => k.id === v.at));
    lastAt = v.at;
    if (home) { delete page.ui.folds[home.fold]; }
    return true;
  }
  function go(id, fn) {
    sure = null; page.ui.say = null;
    if (fn) { fn(); } else { page.ui.at = id; }
    redraw();
  }

  function artNode(v) {
    const a = v.art !== undefined ? v.art : page.art;
    if (a instanceof Node) { return h('div', { class: 'art own' }, a); }
    return h('div', { class: 'art' + (page.obj ? ' obj' : ''), style: { backgroundImage: cssUrl(String(a || '')) } });
  }

  /* Réponse sous la fiche ; sans fiche, au bas de la page. Une coche ou une croix, pas seulement une couleur. */
  const answer = (say, cls) => h('div', { class: cls + (say && say.bad ? ' no' : ''), role: 'status', key: 'say' }, say ? [h('b', { text: say.bad ? '✕' : '✓' }), h('span', { text: say.text })] : null);

  function build(v) {
    const side = v.card || v.go || v.bag || v.alts, say = page.ui.say || v.say;
    goNow = v.go || null;
    const close = () => Kit.send('kit:close', {}), back = () => { if (drafted) { ask('back', close); } else { close(); } };
    return h('div', { id: 'frame', class: 'scr' + (v.live !== undefined ? ' clear' : '') + (side ? '' : ' wide') + (page.cls ? ' ' + page.cls : '') },
      h('div', { class: 'veil' }),
      h('nav', { class: 'col' },
        h('header', { class: 'place' }, artNode(v), h('div', { class: 'who' }, h('h2', { class: 'tt', text: v.name || tr(page.name) }), h('p', { class: v.ok ? 'ok' : v.bad ? 'bad' : '' }, v.status || ''))),
        h('div', { class: 'ents' }, list(v.nav).map(e => navRow(v, e))),
        h('div', { class: 'foot' }, h('div', { class: 'me' }, me.face ? h('img', { class: 'fc', src: me.face, alt: '' }) : null, h('span', { class: 'l', text: me.name || '' }), me.purse ? price(me.purse) : null),
          h('button', { class: 'back', on: { click: back } }, h('span', { class: 'l', text: tr(K + (sure === 'back' ? 'sure' : Kit.init && Kit.init.from === 'menu' ? 'back_menu' : 'back_game')) }), h('kbd', { text: tr(K + 'esc') })))),
      v.live !== undefined ? (v.live ? h('div', { class: 'live', text: v.live }) : null)
        : h('main', { class: 'mid' + (v.over ? ' over' : '') }, h('div', { class: 'bar' }, h('h3', { class: 'tt', text: v.title || '' }), v.tools || null),
          v.lead ? h('div', { class: 'lead' }, v.lead) : null, h('div', { class: 'body', key: 'b:' + (v.at || '') + ':' + (v.bodyKey || '') }, v.body)),
      side ? h('aside', { class: 'side' }, h('div', { class: 'card', key: 'c:' + (v.at || '') + ':' + (v.cardKey || '') }, v.card || null), v.bag ? h('div', { class: 'bag' }, v.bag === true ? bag() : v.bag) : null,
        answer(say, 'say'),
        list(v.alts).filter(Boolean).length ? h('div', { class: 'alts' }, list(v.alts).filter(Boolean).map((a, i) => h('button', { class: (a.bad ? 'bad' : '') + (a.on ? ' on' : ''), disabled: a.off, tip: a.tip, on: { click: a.sure ? () => ask('a' + i + a.label, a.do) : a.do } }, a.sure && sure === 'a' + i + a.label ? tr(K + 'sure') : a.label))) : null,
        v.go ? h('button', { class: 'go', disabled: v.go.off, tip: v.go.tip, on: { click: v.go.sure ? () => ask('go', v.go.do) : v.go.do } }, h('span', { class: 'l' }, v.go.sure && sure === 'go' ? tr(K + 'sure') : v.go.label), v.go.note !== undefined && v.go.note !== null ? h('span', {}, v.go.note) : null) : null) : say ? answer(say, 'say low') : null);
  }

  /* La page n'a rien à montrer : elle attend le serveur, ou elle est en panne. */
  function notice(text, retry) {
    const box = h('div', { id: 'notice', class: 'wait' }, h('div', { class: 'panel' }, h('p', { text: text }), retry ? h('div', { class: 'qs' }, chip(tr(K + 'retry'), () => location.reload()), chip(tr(K + 'leave'), () => Kit.send('kit:close', {}))) : null));
    const old = document.getElementById('notice');
    if (old) { old.replaceWith(box); } else { document.body.appendChild(box); }
    if (!shown) { shown = true; Kit.send('kit:shown', {}); }
  }
  function arrived() { clearTimeout(slow); const old = document.getElementById('notice'); if (old) { old.remove(); } }

  let queued = false;
  function redraw() { if (!queued) { queued = true; Promise.resolve().then(() => { queued = false; draw(); }); } }
  function draw() {
    if (!page || broken || !Kit.init || !page.ready(Kit.state)) { return; }
    if (!root) { arrived(); }
    const v = page.view(Kit.state || {}, page.ui), moved = arrive(v), next = build(v), first = !root;
    if (first) { root = next; document.body.appendChild(root); } else { morph(root, next); }
    root.querySelectorAll('*').forEach(e => { if (e._draw) { e._draw(e); } });
    if (moved) { const on = root.querySelector('.ents .on'); if (on) { on.scrollIntoView({ block: 'nearest' }); } }
    fit(root.querySelector('.place h2'));
    measure(); draft();
    if (page.after) { page.after(Kit.state || {}, page.ui); }
    if (first) { enter(); document.fonts.ready.then(redraw); }
  }

  /* Un nom long se resserre avant de se couper. */
  function fit(e) {
    const text = document.createRange(), room = e.parentNode.clientWidth;
    text.selectNodeContents(e); e.style.fontSize = '';
    for (let size = 20; size > 11 && text.getBoundingClientRect().width > room; ) { e.style.fontSize = --size + 'px'; }
  }

  /* Ce que le joueur perdrait en fermant : un long texte commencé, ou ce que la page déclare (page.draft). */
  let drafted = false;
  function draft() {
    const on = !!(page.draft ? page.draft(Kit.state || {}, page.ui) : root.querySelector('[data-draft]'));
    if (on !== drafted) { drafted = on; Kit.send('kit:draft', { on: on }); }
  }

  /* La carte cliquée dans le menu Échap devient l'en-tête ; sinon la page apparaît, sans plus. */
  function enter() {
    const fly = Kit.init.fly, place = root.querySelector('.place');
    if (!calm) {
      if (fly && place) {
        const b = place.getBoundingClientRect(), x = fly.x * innerWidth - b.x, y = fly.y * innerHeight - b.y;
        root.querySelector('.col').style.overflow = 'visible'; place.style.zIndex = 9;
        place.animate([{ transformOrigin: '0 0', transform: 'translate(' + x + 'px,' + y + 'px) scale(' + fly.w * innerWidth / b.width + ',' + fly.h * innerHeight / b.height + ')' }, { transformOrigin: '0 0', transform: 'none' }],
          { duration: 320, easing: 'cubic-bezier(.2,.8,.2,1)' }).onfinish = () => { place.style.zIndex = ''; };
      }
      root.querySelectorAll('.mid,.card,.bag').forEach(e => e.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 200, easing: 'ease-out' }));
    }
    requestAnimationFrame(() => requestAnimationFrame(() => { shown = true; Kit.send('kit:shown', {}); }));
  }

  // ---------------------------------------------------------------- vraies cases
  let sentCells = '';
  function measure() {
    if (!root) { return; }
    const at = {};
    root.querySelectorAll('[data-slots]').forEach(e => { const b = e.getBoundingClientRect(); if (b.width) { at[e.getAttribute('data-slots')] = [Math.round(b.x * 100) / 100, Math.round(b.y * 100) / 100]; } });
    const msg = JSON.stringify(at);
    if (msg !== sentCells) { sentCells = msg; Kit.send('kit:slots', { at: at }); }
  }
  addEventListener('resize', () => requestAnimationFrame(measure));
  document.addEventListener('scroll', measure, true);
  Kit.onLayout(l => {
    layout = l;
    if (l.slot) { document.documentElement.style.setProperty('--cell', l.slot + 'px'); }
    requestAnimationFrame(measure);
  });

  // ---------------------------------------------------------------- infobulles
  let tip = null, over = null, said = null;
  /* Texte coupé sous la souris, ou dans la ligne ou la tuile survolée : son contenu entier. */
  function cut(e) {
    const box = e.closest && (e.closest('.row, .tile, .chip, .ents button, .kv, .alts button, .place') || e);
    if (!box || !box.querySelectorAll) { return null; }
    const short = [box, ...box.querySelectorAll('.n, .n > span, .l, .s, .tt')].filter(n => (n.scrollWidth > n.clientWidth + 1 && getComputedStyle(n).textOverflow === 'ellipsis') || (n.parentNode.matches && n.parentNode.matches('.tile .n') && n.scrollHeight > n.clientHeight + 1));
    return short.length ? short.map(n => n.textContent).filter((x, i, a) => a.indexOf(x) === i).join('\n') : null;
  }
  document.addEventListener('mouseover', e => {
    let item = null, text = null, at = null;
    const whole = cut(e.target);
    for (let n = e.target; n && n !== document; n = n.parentNode) {
      if (n._item) { item = n._item; at = n; break; }
      if (n.getAttribute && n.getAttribute('data-tip')) { text = n.getAttribute('data-tip'); at = n; break; }
    }
    if (whole) { text = text ? whole + '\n' + text : whole; at = at || e.target; }
    if (at === over && text === said) { return; }
    over = at; said = text;
    Kit.send('kit:item', { icon: item && item.icon ? item.icon : '' }); // infobulle du jeu, dessinée par le jeu
    if (!text) { if (tip) { tip.remove(); tip = null; } return; }
    if (!tip) { tip = h('div', { class: 'tip', role: 'tooltip' }); document.body.appendChild(tip); }
    tip.textContent = text;
    const b = at.getBoundingClientRect(), w = tip.offsetWidth, t = tip.offsetHeight;
    tip.style.left = Math.max(6, Math.min(innerWidth - w - 6, b.x + b.width / 2 - w / 2)) + 'px';
    tip.style.top = (b.y - t - 6 > 4 ? b.y - t - 6 : b.bottom + 6) + 'px';
  });

  /* Clic là où l'on ne voit que le jeu : un objet porté y tombe. */
  document.addEventListener('mousedown', e => {
    if (e.target.matches && e.target.matches('.veil, .mid, .body, .live')) { Kit.send('kit:outside', { button: e.button === 2 ? 1 : 0 }); }
  });

  document.addEventListener('keydown', e => {
    if (Kit.key(e) === 9) { byMouse = false; }
    const on = e.target ? e.target.tagName : '';
    if (Kit.key(e) !== 13 || on === 'TEXTAREA' || on === 'INPUT' || on === 'BUTTON' && !(byMouse && goNow)) { return; } // un bouton atteint au clavier répond lui-même
    e.preventDefault();
    press();
  });
  document.addEventListener('mousedown', () => { byMouse = true; }, true);

  /* Échap, demandé par le jeu : d'abord quitter le champ, puis prévenir qu'un brouillon sera perdu. */
  Kit._leave = () => { if (document.activeElement) { document.activeElement.blur(); } };
  Kit._warn = () => { if (page) { page.ui.say = { text: tr(K + 'draft'), bad: true }; redraw(); } };
  /* Le serveur a refusé la demande, ou elle a échoué. */
  Kit._no = why => {
    if (page && !root) { notice(tr(K + 'no.' + why), true); return; }
    if (page) { page.ui.wait = null; page.ui.say = { text: tr(K + 'no.' + why), bad: true }; if (page.refused) { page.refused(page.ui); } redraw(); }
  };

  Kit._me = m => { me = Object.assign({}, me, m); redraw(); };

  // ---------------------------------------------------------------- entrée des pages
  Kit.onInit(() => { if (broken || !page) { broken = true; notice(tr(K + 'broken'), true); } });
  function start(def) {
    page = Object.assign({ ready: s => !!s, name: '', ui: {} }, def);
    page.ui = Object.assign({ f: {}, at: null, say: null, folds: {} }, def.ui);
    document.body.classList.add('framed');
    Kit.onInit(a => {
      me = Object.assign({}, me, a.me); calm = calm || !!a.calm; document.body.classList.toggle('calm', calm); redraw();
      if (!root) { slow = setTimeout(() => { if (!root && !broken) { notice(tr(K + 'loading')); slow = setTimeout(() => { if (!root && !broken) { notice(tr(K + 'silent'), true); } }, 7000); } }, 700); }
    });
    Kit.onState(s => { if (page.state) { page.state(s, page.ui); } redraw(); });
    Kit.onPatch((p, s) => { if (page.state) { page.state(s, page.ui, p); } redraw(); });
  }

  window.Frame = {
    page: start, redraw: redraw, h: h, t: tr, price: price, icon: icon, face: face, kv: kv, lab: lab, gap: gap, bar: bar, none: none, head: head, row: row, rows: rows,
    tile: tile, shot: shot, grid: grid, chip: chip, chips: chips, toggle: toggle, flag: flag, field: field, find: find, step: step, slots: slots, bag: bag, pile: pile, short: short, pager: pager, when: when, ago: ago,
    url: cssUrl, go: go, num: num, plain: plain,
    /* Où trouver cet objet : Comptoir, Étals, Achats, Entrepôt. */
    seek: item => item && item.id ? chip(tr(K + 'seek'), () => Kit.send('kit:open', { screen: 'find', item: item.id, from: Kit.init.screen || '' })) : null,
    broken: () => { if (!broken && !root) { broken = true; if (Kit.init) { clearTimeout(slow); notice(tr(K + 'broken'), true); } } },
    /* Retour affiché sous la fiche jusqu'au prochain changement de page. */
    say: (text, bad) => { if (page) { page.ui.say = text ? { text: text, bad: !!bad } : null; redraw(); } },
    /* Réponse du serveur : { message: { ok, text } } dans l'état ou la différence qu'on vient de recevoir. */
    heard: (s, p) => { const m = (p || s || {}).message; if (m && page) { page.ui.say = { text: m.text, bad: !m.ok }; } },
    get ui() { return page.ui; }
  };
})();
