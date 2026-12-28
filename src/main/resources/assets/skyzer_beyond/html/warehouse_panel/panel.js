(function () {
  'use strict';
  var T = 'warehouse.', cells = {}, chosen = null, typing = false, byName = false, card = '', quote, wish, tabs, hide = 0, held = null, asked = '', finding = 0;
  function $(id) { return document.getElementById(id); }
  function empty(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function state() { return Kit.state || {}; }
  /** Le stock, et ce qu'une carte sait fabriquer même s'il n'y en a plus. */
  function stock() {
    var s = Object.assign({}, state().stock);
    function add(c) { if (!s[c.token]) { s[c.token] = { item: c.item, n: 0 }; } }
    cards().forEach(add); (state().rules || []).forEach(function (r) { if (r.min || r.banned || !far()) { add(r); } });
    if ($('search').value.trim()) { (state().wanted || []).forEach(add); }
    // l'objet choisi reste là même quand la recherche change
    if (chosen && s[chosen]) { held = { token: chosen, item: s[chosen].item }; } else if (chosen && held && held.token === chosen) { add(held); }
    return s;
  }
  function cards() { return state().cards || []; }
  function cardsOf(k) { return cards().filter(function (c) { return c.token === k; }); }
  function full(n) { return Number(n).toLocaleString(Kit.lang.replace('_', '-')); }
  function plain(s) { return s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, ''); }
  function short(n) {
    if (n < 1000) { return String(n); }
    var k = n < 1e6, v = n / (k ? 1e3 : 1e6), s = v < 10 ? String(Math.floor(v * 10) / 10) : String(Math.floor(v));
    return (Kit.lang.indexOf('fr') === 0 ? s.replace('.', ',') : s) + (k ? 'k' : 'M');
  }
  // un fluide se compte en seaux
  function amount(e, n) { return e.mb ? (n < 1e6 ? Number((n / 1000).toFixed(1)).toLocaleString(Kit.lang.replace('_', '-')) : short(Math.floor(n / 1000))) : short(n); }
  function button(key, cls, fn) {
    var b = Kit.el('button', { 'class': 'kit-btn ' + cls, text: Kit.t(T + key), title: Kit.t(T + key) });
    b.addEventListener('click', fn); return b;
  }

  // ---- vu de loin : la puce, l'heure du dernier état connu, les autres puces à portée de main
  function far() { return state().away; }
  function hex(n) { return '#' + ('000000' + (n || 0).toString(16)).slice(-6); }
  function away() {
    var a = far(); $('away').hidden = !a; $('root').classList.toggle('away', !!a);
    if (!a) { return; }
    if ($('root').getAttribute('data-view') === 'plan') { $('root').setAttribute('data-view', 'stock'); views(); }
    $('root').classList.toggle('asleep', a.asleep); $('root').classList.toggle('cut', !!a.why);
    $('away').style.setProperty('--tint', hex(a.rgb));
    document.querySelector('#away b').textContent = Kit.t(T + (a.why ? 'status.' + a.why : a.name ? 'away.plain' : 'chip.unnamed'), a.name);
    document.querySelector('#away span').textContent = a.asleep ? Kit.t(T + (a.seen ? 'away.asleep' : 'status.asleep'),
      new Date(a.seen).toLocaleTimeString(Kit.lang.replace('_', '-'), { hour: '2-digit', minute: '2-digit' })) : '';
    var box = document.querySelector('#away nav'); empty(box);
    a.chips.forEach(function (c) {
      var b = Kit.el('button', { 'class': 'kit-btn', title: Kit.t(T + 'away.swap') }, Kit.el('i', { 'class': 'chip' }), Kit.el('span', { text: c.name || Kit.t(T + 'chip.unnamed') }));
      b.style.setProperty('--tint', hex(c.rgb));
      b.addEventListener('click', function () { choose(null); Kit.send('chip', { id: c.id }); }); box.appendChild(b);
    });
  }

  // ---- stock
  function grid() {
    var s = stock(), box = $('grid'), q = plain($('search').value.trim()), shown = 0;
    Object.keys(cells).forEach(function (k) { if (!s[k]) { cells[k].remove(); delete cells[k]; } });
    if (chosen && !s[chosen]) { choose(null); }
    var rule = {}; (state().rules || []).forEach(function (r) { rule[r.token] = r; });
    var made = {}; cards().forEach(function (c) { made[c.token] = true; });
    // le nom exact d'abord, puis ce qui commence pareil
    function near(k) { var n = plain(s[k].item.name); return !q || n === q ? 0 : n.indexOf(q) === 0 ? 1 : 2; }
    var keys = Object.keys(s).sort(function (a, b) {
      return near(a) - near(b) || (byName ? s[a].item.name.localeCompare(s[b].item.name) : s[b].n - s[a].n) || (a < b ? -1 : 1);
    });
    keys.forEach(function (k, i) {
      var e = s[k], c = cells[k];
      if (!c) {
        var img = Kit.icon(e.item); img.setAttribute('loading', 'lazy');
        c = cells[k] = Kit.el('div', { 'class': 'cell' }, img, Kit.el('b', {}));
        c.addEventListener('click', function () { choose(chosen === k ? null : k); });
      }
      if (box.children[i] !== c) { box.insertBefore(c, box.children[i] || null); }
      var on = !q || plain(e.item.name).indexOf(q) >= 0;
      c.style.display = on ? '' : 'none'; shown += on ? 1 : 0;
      c.lastChild.textContent = amount(e, e.n);
      c.className = 'cell' + (k === chosen ? ' on' : '') + (made[k] ? ' made' : '') + (e.n ? '' : ' none') + (rule[k] ? (rule[k].banned ? ' banned' : ' kept') + (rule[k].low ? ' low' : '') : '');
    });
    box.hidden = !shown; $('empty').hidden = !!shown;
    $('empty').textContent = Kit.t(T + (keys.length ? 'ui.nothing' : 'ui.empty'));
    var bar = $('chosen'), e = chosen && s[chosen]; empty(bar);
    if (e) {
      var name = Kit.el('span', { 'class': 'nm', text: e.item.name }); name.appendChild(Kit.el('small', { text: e.mb ? Kit.t(T + 'tank.buckets', amount(e, e.n)) : full(e.n) }));
      bar.appendChild(Kit.icon(e.item)); bar.appendChild(name);
      if (e.n && !e.mb && !wished()) { bar.appendChild(button('order.make', '', function () { want(chosen); })); }
      if (e.n && !far()) { bar.appendChild(button('panel.show', cardsOf(chosen).length ? '' : 'seve', function () { Kit.send('show', { item: chosen }); })); }
    }
    machines(); rules(rule[chosen]);
  }
  // ---- favoris : une étoile pour garder, un clic pour refaire
  function kept(k) { return (state().rules || []).filter(function (r) { return r.token === k && r.again; })[0]; }
  function star(o) {
    var on = !!kept(o.token), b = Orders.act('star', on ? 'unstar' : 'star', function () { Kit.send('star', { item: o.token, count: on ? 0 : o.n }); });
    b.classList.toggle('on', on); return b;
  }
  function favourites() {
    var box = $('again'), list = (state().rules || []).filter(function (r) { return r.again; }); empty(box);
    box.hidden = !list.length || (!far() && tabs.now() !== 'orders');
    list.forEach(function (r) {
      var b = Kit.el('button', { title: Kit.t(T + 'order.again', full(r.again), r.item.name) }, Kit.icon(r.item), Kit.el('b', { text: short(r.again) }));
      b.addEventListener('click', function () { Kit.send('again', { item: r.token }); }); box.appendChild(b);
    });
  }
  function wished() { var w = (state().wish || [])[0]; return !!w && w.token === chosen; }
  function want(k) { asked = k; Kit.send('wish', { item: k || '', count: 1 }); }
  // garder un minimum, ne jamais utiliser
  function rules(r) {
    $('rule').hidden = !chosen || !!far() || !!((state().stock || {})[chosen] || {}).mb;
    if (document.activeElement !== $('min')) { $('min').value = r && r.min ? String(r.min) : ''; }
    $('ban').classList.toggle('on', !!r && r.banned);
    var old = $('rule').querySelector('.act'); if (old) { old.remove(); }
    if (chosen) { $('rule').appendChild(star({ token: chosen, n: wished() ? state().wish[0].n : 1 })); }
  }
  function rule(min, banned) { if (chosen) { Kit.send('rule', { item: chosen, min: min, banned: banned }); } }
  function least() { return parseInt($('min').value.replace(/\D/g, ''), 10) || 0; }
  // plusieurs cartes pour le même objet : on choisit la machine
  function machines() {
    var box = $('by'), all = chosen ? cardsOf(chosen) : []; empty(box);
    if (all.length && !all.some(function (c) { return c.id === card; })) { pickCard(all[0].id); }
    if (!all.length && card) { pickCard(''); }
    if (all.length > 1) {
      all.forEach(function (c) {
        var b = Kit.el('button', { 'class': c.id === card ? 'on' : '', title: c.machine.name }, Kit.icon(c.machine));
        b.addEventListener('click', function () { pickCard(c.id); machines(); }); box.appendChild(b);
      });
    }
    quote.draw(card && !wished() ? state().quote : null);
    wish.draw(wished() ? state().wish : null);
  }
  function pickCard(id) { card = id; Kit.send('choose', { id: id }); }
  function message(m) {
    var d = $('said'); d.textContent = m.text; d.className = m.ok ? '' : 'no';
    clearTimeout(hide); hide = setTimeout(function () { d.textContent = ''; }, 4000);
  }
  function sorted() { $('sort').textContent = byName ? 'A-Z' : '9-1'; $('sort').title = Kit.t(T + (byName ? 'panel.by_name' : 'panel.by_count')); }
  function choose(k) {
    var none = k && !(state().stock || {})[k] && !cardsOf(k).length;
    chosen = k; Kit.send('find', { item: k || '' });
    if (none) { want(k); } else if (asked) { want(''); }
    if (k) { grid(); }
  }
  // la recherche regarde aussi les objets que l'Entrepôt n'a pas
  function find() {
    grid(); clearTimeout(finding);
    finding = setTimeout(function () { Kit.send('search', { item: $('search').value.trim() }); }, 250);
  }

  // ---- fabrications en cours
  function orders() {
    var list = state().orders || [], on = !!far() || tabs.now() === 'orders';
    tabs.count('orders', list.length);
    var read = !far() && tabs.now() === 'journal';
    if (read !== reading) { reading = read; Kit.send('journal', { on: read }); }
    var who = !far() && tabs.now() === 'access';
    if (who !== guarding) { guarding = who; Kit.send('access', { on: who }); }
    $('robots').hidden = on || read || who; $('access').hidden = !who; $('orders').hidden = !on; $('idle').hidden = !on || !!list.length; $('journal').hidden = !read;
    Orders.list($('orders'), list, function (o) { return star(o); }); favourites();
  }

  // ---- droits : ce que je ne peux pas faire ne se montre pas ; la liste blanche, ou les rangs de l'Équipage
  var guarding = false, RIGHTS = ['see', 'deposit', 'take', 'craft', 'manage'], SIGNS = {
    see: 'M8 3C4 3 1.5 6 .5 8 1.5 10 4 13 8 13s6.5-3 7.5-5C14.5 6 12 3 8 3zm0 2a3 3 0 1 1 0 6 3 3 0 0 1 0-6z', deposit: 'M6 1h4v5h3L8 11 3 6h3zM1 10h2v3h10v-3h2v5H1z',
    take: 'M8 1l5 5h-3v5H6V6H3zM1 10h2v3h10v-3h2v5H1z', craft: 'M2 2h9l3 3-2 2-2-2v2L4 14l-2-2 6-6H2z', manage: 'M7 1h2l.4 2 1.500.7L12.700 2.500l1.400 1.400-1.200 1.700.7 1.500 2 .4v2l-2 .4-.7 1.500 1.200 1.700-1.400 1.400-1.700-1.200-1.500.7L9 15H7l-.4-2-1.500-.7-1.700 1.200-1.400-1.400 1.200-1.700-.7-1.500L.5 9V7l2-.4.7-1.500L2 3.400 3.400 2l1.700 1.200L6.600 2.500zM8 5.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0-5z' };
  function can() { RIGHTS.forEach(function (r) { $('root').classList.toggle('no-' + r, !!state().can && state().can.indexOf(r) < 0); }); }
  function may(r) { return !state().can || state().can.indexOf(r) >= 0; }
  function sign(r, on, fn) {
    var svg = document.createElementNS('http' + '://www.w3.org/2000/svg', 'svg'), p = document.createElementNS('http' + '://www.w3.org/2000/svg', 'path');
    svg.setAttribute('viewBox', '0 0 16 16'); p.setAttribute('d', SIGNS[r]); p.setAttribute('fill-rule', 'evenodd'); svg.appendChild(p);
    var b = Kit.el(fn ? 'button' : 'span', { 'class': 'sign' + (on ? ' on' : ''), title: Kit.t(T + 'right.' + r) }, svg);
    if (fn) { b.addEventListener('click', fn); }
    return b;
  }
  function access() {
    var a = state().access, box = $('access'), top = box.scrollTop, edit = may('manage'); 
    if (!a || document.activeElement && document.activeElement.id === 'who') { return; }
    empty(box);
    if (a.mode === 'crew') {
      box.appendChild(Kit.el('div', { 'class': 'head' }, Kit.crest(a.crest, 40), Kit.el('b', { text: a.name })));
      a.ranks.slice().reverse().forEach(function (r) {
        var row = Kit.el('div', { 'class': 'guest' }, Kit.el('span', { 'class': 'who', text: r.name || Kit.t(T + 'rank.' + r.id) }));
        RIGHTS.forEach(function (x) { row.appendChild(sign(x, r.rights[x])); }); box.appendChild(row);
      });
      box.appendChild(Kit.el('small', { text: Kit.t(T + 'access.crew') }));
      return;
    }
    if (a.mode === 'open') { box.appendChild(Kit.el('small', { text: Kit.t(T + 'access.open') })); return; }
    box.appendChild(Kit.el('div', { 'class': 'head' }, Kit.renderAvatar(a.owner, 32), Kit.el('b', { text: a.owner.name })));
    a.guests.forEach(function (g) {
      var row = Kit.el('div', { 'class': 'guest' }, Kit.renderAvatar(g.avatar, 24), Kit.el('span', { 'class': 'who', text: g.name }));
      RIGHTS.forEach(function (x) { row.appendChild(sign(x, g.rights[x], edit && x !== 'see' ? function () { Kit.send('right', { id: g.id, right: x, on: !g.rights[x] }); } : null)); });
      if (edit) { row.appendChild(Orders.act('stop', 'stop', function () { Kit.send('expel', { id: g.id }); })); row.lastChild.title = Kit.t(T + 'access.expel'); }
      box.appendChild(row);
    });
    if (!a.guests.length) { box.appendChild(Kit.el('small', { text: Kit.t(T + 'access.none') })); }
    if (edit) {
      var input = Kit.el('input', { 'class': 'kit-input', id: 'who', maxlength: '16', placeholder: Kit.t(T + 'access.name') });
      function add() { var n = input.value.trim(); input.blur(); if (n) { Kit.send('invite', { name: n }); } }
      input.addEventListener('keydown', function (k) { if (Kit.key(k) === 13) { add(); } });
      box.appendChild(Kit.el('div', { 'class': 'add' }, input, button('access.add', 'seve', add)));
      var near = Kit.el('nav', {});
      a.near.forEach(function (x) { var b = Kit.el('button', { title: x.name }, Kit.renderAvatar(x.avatar, 28)); b.addEventListener('click', function () { Kit.send('invite', { name: x.name }); }); near.appendChild(b); });
      box.appendChild(near);
    }
    box.scrollTop = top;
  }

  // ---- journal : ce qui va manquer, ce qui monte, qui a pris quoi
  var reading = false, ARROWS = { take: 'M8 2l5 6H10v6H6V8H3z', put: 'M8 14l5-6H10V2H6v6H3z', craft: 'M2 3h8v3H7v8H5V6H2zM11 2h3v5h-3z' };
  function lasts(min) { return min < 60 ? Kit.t(T + 'journal.min', Math.max(1, min)) : min < 2880 ? Kit.t(T + 'journal.h', Math.round(min / 60)) : Kit.t(T + 'journal.d', Math.round(min / 1440)); }
  function when(at) {
    var d = new Date(at), lang = Kit.lang.replace('_', '-'), h = d.toLocaleTimeString(lang, { hour: '2-digit', minute: '2-digit' });
    return d.toDateString() === new Date().toDateString() ? h : d.toLocaleDateString(lang, { day: '2-digit', month: '2-digit' }) + ' ' + h;
  }
  function trend(id, list, text) {
    var box = document.querySelector('#' + id + ' nav'); empty(box); $(id).hidden = !list.length;
    list.forEach(function (x) { box.appendChild(Kit.el('span', { title: x.item.name }, Kit.icon(x.item), Kit.el('b', { text: text(x) }))); });
  }
  function journal() {
    var j = state().journal || { soon: [], more: [], lines: [] }, box = $('lines'), top = box.scrollTop; empty(box);
    trend('soon', j.soon, function (x) { return lasts(x.minutes); });
    trend('more', j.more, function (x) { return '+' + amount(x, x.n); });
    j.lines.forEach(function (l) {
      var svg = document.createElementNS('http' + '://www.w3.org/2000/svg', 'svg'), p = document.createElementNS('http' + '://www.w3.org/2000/svg', 'path');
      svg.setAttribute('viewBox', '0 0 16 16'); p.setAttribute('d', ARROWS[l.act]); svg.appendChild(p);
      var who = Kit.el('span', { 'class': 'who', text: l.who }); who.appendChild(Kit.el('small', { text: when(l.at) }));
      box.appendChild(Kit.el('div', { 'class': 'line ' + l.act, title: Kit.t(T + 'journal.' + l.act, l.who, amount(l, l.n), l.item.name) }, svg, Kit.icon(l.item), Kit.el('b', { text: amount(l, l.n) }), who));
    });
    if (!j.lines.length) { box.appendChild(Kit.el('div', { 'class': 'none', text: Kit.t(T + 'journal.none') })); }
    box.scrollTop = top;
  }

  // ---- Porteurs
  function pick(id) { Plan.robot = Plan.robot === id ? null : id; Plan.painting = false; typing = false; robots(); hint(); follow(); Plan.draw(); }
  function follow() {
    var r = (state().robots || []).filter(function (x) { return x.id === Plan.robot; })[0];
    if (r && r.floor >= 0) { Plan.floor(r.floor); floors(); }
  }
  function name(r, i) { return r.name || Kit.t(T + 'panel.robot', i + 1); }
  function row() { var d = Kit.el('div', { 'class': 'row' }); for (var i = 0; i < arguments.length; i++) { d.appendChild(arguments[i]); } return d; }
  function level(key, n) {
    var d = Kit.el('div', { 'class': 'up' }, Kit.el('span', { text: Kit.t(T + key) }));
    for (var i = 0; i < 3; i++) { d.appendChild(Kit.el('i', { 'class': i < n ? 'on' : '' })); }
    return d;
  }
  function settings(r, i) {
    var input = Kit.el('input', { 'class': 'kit-input', maxlength: '16', value: r.name, placeholder: name(r, i) });
    input.addEventListener('focus', function () { typing = true; });
    input.addEventListener('blur', function () { typing = false; if (input.value !== r.name) { Kit.send('rename', { id: r.id, name: input.value }); } });
    input.addEventListener('keydown', function (k) { if (Kit.key(k) === 13) { input.blur(); } });
    function job(k) {
      return button('panel.' + k, r[k] ? 'on' : '', function () { Kit.send('jobs', { id: r.id, fetch: k === 'fetch' ? !r.fetch : r.fetch, store: k === 'store' ? !r.store : r.store, sort: k === 'sort' ? !r.sort : r.sort }); });
    }
    return Kit.el('div', { 'class': 'set' }, input, row(job('fetch'), job('store'), job('sort')),
      row(button('panel.everywhere', r.zone || Plan.painting ? '' : 'on', function () { Plan.painting = false; Kit.send('zone', { id: r.id, clear: true }); hint(); robots(); }),
        button('panel.zone', Plan.painting || r.zone ? 'on' : '', function () { Plan.painting = !Plan.painting; $('root').setAttribute('data-view', 'plan'); views(); hint(); robots(); })),
      level('panel.speed', r.speed), level('panel.arm', r.arm));
  }
  var last = '';
  function robots() {
    var list = state().robots || [];
    // la place change tout le temps : la liste ne se redessine que si ce qu'elle montre a changé
    var key = JSON.stringify([Plan.robot, Plan.painting, list.map(function (r) { return [r.id, r.name, r.doing, r.problem, r.slow, r.fetch, r.store, r.sort, r.zone, r.speed, r.arm]; })]);
    if (typing || key === last) { return; }
    last = key;
    var box = $('robots'), top = box.scrollTop; empty(box);
    list.forEach(function (r, i) {
      var stuck = r.problem !== 'none', on = r.id === Plan.robot;
      var head = Kit.el('div', { 'class': 'top' }, Kit.el('span', { 'class': 'tag' }), Kit.el('span', { 'class': 'who', text: name(r, i) }));
      head.lastChild.appendChild(Kit.el('small', { text: Kit.t(T + (stuck ? 'problem.' + r.problem : r.slow ? 'panel.slow' : 'panel.' + ({ fetch: 'delivering', store: 'storing', sort: 'sorting', export: 'delivering', supply: 'supplying', harvest: 'harvesting', ridden: 'ridden' }[r.doing] || r.doing))) }));
      head.addEventListener('click', function () { pick(r.id); });
      var card = Kit.el('div', { 'class': 'robot' + (on ? ' on' : '') + (stuck ? ' stuck' : '') }, head, on ? settings(r, i) : null);
      card.style.setProperty('--mine', Plan.colorOf(r.id));
      box.appendChild(card);
    });
    if (!list.length) { box.appendChild(Kit.el('div', { text: Kit.t(T + 'status.no_data') })); }
    box.scrollTop = top;
  }
  function problems() {
    var box = $('problems'); empty(box);
    (state().problems || []).forEach(function (p) {
      var d = Kit.el('div', { 'class': 'bad' + (p.n ? ' go' : '') }, p.n ? Kit.el('b', { text: String(p.n) }) : null, Kit.el('span', { text: Kit.t(T + (p.n ? 'status.' : 'problem.') + p.id) }));
      if (p.n) { d.title = Kit.t(T + 'panel.show'); d.addEventListener('click', function () { Kit.send('problem', { id: p.id }); }); }
      box.appendChild(d);
    });
  }
  function energy() {
    var e = state().energy || 0;
    document.querySelector('#energy i').style.width = e + '%'; document.querySelector('#energy b').textContent = e + '\u00a0%';
  }

  function fill() {
    var n = state().fill; $('fill').hidden = n === undefined || !!far(); if (n === undefined) { return; }
    $('fill').className = n >= 90 ? 'full' : n >= 75 ? 'soon' : ''; $('fill').title = Kit.t(T + 'panel.fill', n + '\u00a0%');
    document.querySelector('#fill i').style.width = n + '%'; document.querySelector('#fill b').textContent = n + '\u00a0%';
  }

  // ---- plan
  function floors() {
    var box = $('floors'), all = (state().map || { floors: [] }).floors; empty(box);
    if (all.length < 2) { return; }
    all.forEach(function (y, i) {
      var b = Kit.el('button', { 'class': 'kit-btn' + (i === Plan.floor() ? ' on' : ''), text: String(i), title: 'Y ' + y });
      b.addEventListener('click', function () { Plan.floor(i); floors(); }); box.appendChild(b);
    });
  }
  var FAMILIES = ['ores', 'building', 'nature', 'food', 'tools', 'machines', 'magic', 'other'];
  function families() {
    var box = $('families'), mine = (state().racks || []).filter(function (r) { return r[6] === Plan.aisle; })[0]; empty(box);
    if (!mine || Plan.painting) { return; }
    FAMILIES.concat('').forEach(function (f, i) {
      var on = f ? mine[8] && mine[7] === i : !mine[8];
      var b = Kit.el('button', { 'class': 'kit-btn' + (on ? ' on' : '') }, f ? Kit.el('i', {}) : null, Kit.el('span', { text: Kit.t(T + 'family.' + (f || 'auto')) }));
      b.style.setProperty('--mine', Plan.families[f ? i : mine[7]] || '#8fa3c4');
      b.addEventListener('click', function () { Kit.send('family', { aisle: Plan.aisle, family: f }); }); box.appendChild(b);
    });
  }
  function tidying() { return (state().robots || []).some(function (r) { return r.sort; }); }
  function hint() { $('plan').className = Plan.painting ? 'paint' : ''; $('hint').textContent = Plan.painting ? Kit.t(T + 'panel.paint') : ''; families(); }
  function views() {
    var v = $('root').getAttribute('data-view');
    document.querySelectorAll('#views button').forEach(function (b) { b.classList.toggle('on', b.getAttribute('data-to') === v); });
    Plan.size();
  }

  function all() { Plan.state = state(); can(); away(); sorted(); grid(); energy(); fill(); problems(); Plan.changed(); floors(); robots(); orders(); journal(); access(); families(); $('tidy').classList.toggle('on', tidying()); }
  document.addEventListener('DOMContentLoaded', function () {
    Plan.onPick = pick; Plan.onAisle = families;
    $('tidy').addEventListener('click', function () { Kit.send('sort', { on: !tidying() }); });
    Plan.onPaint = function (r, on) { Kit.send('zone', { id: Plan.robot, floor: Plan.floor(), x0: r.x0, z0: r.z0, x1: r.x1, z1: r.z1, on: on }); };
    Plan.start($('map'));
    quote = new Orders.Quote($('quote'), function (n) { Kit.send('order', { count: n }); });
    wish = new Orders.Wish($('wish'), function (action, data) { Kit.send(action, data); });
    $('min').addEventListener('keydown', function (k) { if (Kit.key(k) === 13) { $('min').blur(); } });
    $('min').addEventListener('blur', function () { rule(least(), $('ban').classList.contains('on')); });
    $('ban').addEventListener('click', function () { rule(least(), !$('ban').classList.contains('on')); });
    tabs = Orders.tabs('robots', orders);
    $('search').addEventListener('input', find);
    $('sort').addEventListener('click', function () { byName = !byName; sorted(); grid(); });
    sorted();
    document.querySelectorAll('#views button').forEach(function (b) { b.addEventListener('click', function () { $('root').setAttribute('data-view', b.getAttribute('data-to')); views(); }); });
    views();
    Kit.onState(all);
    Kit.onPatch(function (p) {
      Plan.state = state();
      if (p.away) { away(); }
      if (p.can) { can(); }
      if (p.access || p.can) { access(); }
      if (p.stock || p.cards || p.rules || p.wanted || p.wish) { grid(); } else if (p.quote) { machines(); }
      if (p.orders || p.rules) { orders(); }
      if (p.journal) { journal(); }
      if (p.message) { message(p.message); }
      if (p.energy !== undefined) { energy(); }
      if (p.fill !== undefined) { fill(); }
      if (p.problems) { problems(); }
      if (p.map) { floors(); }
      if (p.racks) { families(); }
      if (p.robots) { robots(); $('tidy').classList.toggle('on', tidying()); }
      Plan.changed();
    });
  });
})();
