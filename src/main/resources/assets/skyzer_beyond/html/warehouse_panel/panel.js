/* Panneau de contrôle : plan en direct, stock à faire fabriquer, Porteurs, commandes, favoris, journal, accès.
 * La Tablette et le Terminal distant ouvrent la même page de loin (state.away) : stock et commandes seulement. */
(function () {
  'use strict';
  const { h, icon, face, kv, lab, gap, bar, none, head, row, rows, chip, chips, flag, field, find } = Frame, { w, full, clock, line } = Orders;
  const RIGHTS = ['see', 'deposit', 'take', 'craft', 'manage'], FAMILIES = ['ores', 'building', 'nature', 'food', 'tools', 'machines', 'magic', 'other'], NOTHING = [];
  const DOING = { fetch: 'delivering', store: 'storing', sort: 'sorting', export: 'delivering', supply: 'supplying', harvest: 'harvesting' };
  const entries = Orders.memo(), shown = Orders.memo(), send = Kit.send;
  let sent = { choose: '', wish: '', count: 1, journal: false, access: false }, later = 0, finding = 0, asked = '';

  const may = (s, r) => !s.can || s.can.includes(r), cardsOf = (s, k) => (s.cards || NOTHING).filter(c => c.token === k), ruleOf = (s, k) => (s.rules || NOTHING).find(r => r.token === k);
  const stop = () => { Plan.painting = false; };

  // ---------------------------------------------------------------- stock : ce qu'on a, et ce qu'on sait faire même s'il n'y en a plus
  function stock(s, ui) {
    const looking = !!(ui.f.q || '').trim();
    return entries([s.stock, s.cards, s.rules, s.wanted, looking, ui.held], () => {
      const all = new Map(), add = c => { if (!all.has(c.token)) { all.set(c.token, { k: c.token, item: c.item, n: 0 }); } };
      Object.keys(s.stock || {}).forEach(k => all.set(k, Object.assign({ k: k }, s.stock[k])));
      (s.cards || NOTHING).forEach(add); (s.rules || NOTHING).forEach(r => { if (r.min || r.banned || r.again) { add(r); } });
      if (looking) { (s.wanted || NOTHING).forEach(add); }
      if (ui.held) { add(ui.held); } // l'objet choisi reste là quand la recherche change
      return Array.from(all.values());
    });
  }
  const seen = (s, ui) => shown([stock(s, ui), ui.f.q, ui.byName, ui.made], () => Orders.sort(ui.made ? stock(s, ui).filter(x => cardsOf(s, x.k).length) : stock(s, ui), ui.f.q, ui.byName));
  const chosen = (s, ui) => { const l = seen(s, ui); return l.find(x => x.k === ui.item) || l[0]; };
  const cardOf = (s, ui, x) => { const all = x ? cardsOf(s, x.k) : NOTHING; return all.find(c => c.id === ui.card) || all[0]; };
  const unit = x => x && Orders.wet(x.item) ? 1000 : 1;

  function pick(s, ui, k) {
    const x = stock(s, ui).find(y => y.k === k);
    ui.item = k; ui.n = null; ui.card = null; ui.held = x ? { token: k, item: x.item } : null; delete ui.f.min; delete ui.f.batch;
    ui.wish = x && !x.n && !cardsOf(s, k).some(c => !c.smart) ? k : null; // rien en rayon et pas de carte : on cherche tout de suite comment le faire
    Frame.say(null); Frame.redraw();
  }
  function search(text) { clearTimeout(finding); finding = setTimeout(() => send('search', { item: text.trim() }), 250); }

  /* Dit au serveur ce que la page regarde : carte dont on veut le devis, objet voulu, journal, accès. Seulement quand ça change. */
  function sync(s, ui) {
    const at = ui.at, x = at === 'stock' ? chosen(s, ui) : null, c = cardOf(s, ui, x), craft = may(s, 'craft');
    if (x && !ui.item && !ui.f.q) { ui.item = x.k; } // le choix de l'ouverture ne bouge plus quand le stock change
    const choose = c && craft ? c.id : at === 'stock' ? '' : sent.choose, wish = x && craft && ui.wish === x.k ? x.k : '', count = wish ? ui.n || unit(x) : 1;
    if (choose !== sent.choose) { sent.choose = choose; send('choose', { id: choose }); }
    if (wish !== sent.wish) { clearTimeout(later); sent.wish = wish; sent.count = count; send('wish', { item: wish, count: count }); } else if (wish && count !== sent.count) {
      sent.count = count; clearTimeout(later); later = setTimeout(() => send('wish', { item: wish, count: count }), 250);
    }
    if (!s.away) { ['journal', 'access'].forEach(k => { if ((at === k) !== sent[k]) { sent[k] = at === k; send(k, { on: at === k }); } }); }
  }

  const star = (s, token, n) => { const on = !!(ruleOf(s, token) || {}).again; return may(s, 'craft') ? flag(w('panel.fav'), on, () => send('star', { item: token, count: on ? 0 : n })) : null; };
  function order(name, o) { asked = name; send(name, o); }

  function stockPage(s, ui, v) {
    const list = seen(s, ui), x = chosen(s, ui), far = s.away, craft = may(s, 'craft'), redo = f => () => { f(); Frame.redraw(); };
    v.title = w('panel.stock');
    v.tools = [find('q', w('ui.search'), search), chip(w(ui.byName ? 'sort.name' : 'sort.count'), redo(() => { ui.byName = !ui.byName; }), { tip: w(ui.byName ? 'panel.by_name' : 'panel.by_count') }),
      (s.cards || NOTHING).length ? chip(w('sort.made'), redo(() => { ui.made = !ui.made; }), { on: ui.made, tip: w('sort.made.tip') }) : null];
    v.body = h('div', { class: 'depot' }, list.length ? Orders.shelf(list, { on: x.k, at: (ui.f.q || '') + !!ui.byName + !!ui.made, pick: k => pick(Kit.state, ui, k), look: y => {
      const r = ruleOf(s, y.k); return (y.n ? '' : 'gone ') + (r ? (r.banned ? 'banned ' : '') + (r.low ? 'low' : '') : '');
    } }) : none(w(ui.f.q || ui.made ? 'ui.nothing' : 'ui.empty')));
    if (!x) { return; }
    const own = cardsOf(s, x.k), c = cardOf(s, ui, x), q = (s.quote || NOTHING)[0], fits = c && !c.smart && q && q.item.id === x.item.id ? q : null, wished = ui.wish === x.k, answer = wished ? (s.wish || NOTHING).find(y => y.token === x.k) : null;
    const n = ui.n || (wished || !fits ? unit(x) : fits.each), set = k => { ui.item = x.k; ui.n = k; Frame.redraw(); }, r = ruleOf(s, x.k), whole = on => redo(() => { ui.item = x.k; ui.wish = on ? x.k : null; ui.n = null; });
    v.cardKey = x.k;
    v.card = [head({ icon: icon(x.item, 'l'), title: x.item.name, sub: x.n ? w('ui.stocked', Orders.said(x.item, x.n)) : w('panel.gone') })];
    if (craft) {
      if (fits) { v.card.push(h('div', { class: 'ways' }, chips(chip(w('panel.this_card'), whole(false), { on: !wished }), chip(w('panel.all_steps'), whole(true), { on: wished, tip: w('card.smart') })))); }
      if (fits && !wished && own.length > 1) { v.card.push(h('div', { class: 'picks ways' }, own.map(y => h('button', { class: 'pick' + (y === c ? ' on' : ''), key: y.id, item: y.machine, on: { click: redo(() => { ui.item = x.k; ui.card = y.id; ui.n = null; }) } }, icon(y.machine))))); }
      if (wished) {
        const acts = Orders.wishActs(answer, n, order);
        v.card.push(Orders.wish(answer, n, set)); v.go = acts.go; v.alts = acts.alts;
      } else if (fits) { v.card.push(Orders.quote(fits, n, set)); v.go = { label: w('order.make'), note: Orders.qty(x.item, n), off: !fits.places, do: () => order('order', { count: n }) }; } else { v.go = { label: w('order.make'), do: whole(true) }; }
    }
    if (!x.mb) {
      const min = r && r.min || 0, ban = !!r && r.banned, lot = r && r.batch || 0, keep = (a, b, c) => send('rule', { item: x.k, min: a, banned: b, batch: c }), count = t => parseInt(t.replace(/\D/g, ''), 10) || 0;
      v.card.push(gap(), !far && may(s, 'manage') ? [h('div', { class: 'keep' }, h('span', { class: 'l', text: w('panel.keep') }), field('min', { start: min || '', hint: '0', max: 6, cls: 'short', change: t => keep(count(t), ban, lot) })), min ? h('div', { class: 'keep', tip: w('panel.lots.tip') }, h('span', { class: 'l', text: w('panel.lots') }), field('batch', { start: lot || '', hint: '0', max: 6, cls: 'short', change: t => keep(min, ban, count(t)) })) : null, flag(w('panel.ban'), ban, () => keep(min, !ban, lot))] : null, star(s, x.k, n));
    }
    if (!x.n && !x.mb) { v.card.push(gap(), Frame.seek(x.item)); }
    if (!v.alts && x.n && !far) {
      v.alts = [{ label: w('panel.on_plan'), do: () => { send('find', { item: x.k }); ui.found = x.item; Plan.robot = Plan.aisle = null; Frame.go('plan'); } }, { label: w('panel.show'), tip: w('panel.show.tip'), do: () => send('show', { item: x.k }) }];
    }
  }

  // ---------------------------------------------------------------- Porteurs
  const doing = r => w(r.problem !== 'none' ? 'problem.' + r.problem : r.slow ? 'panel.slow' : 'panel.' + (DOING[r.doing] || r.doing));
  const dot = (r, big) => h('i', { class: 'bot' + (big ? ' big' : ''), style: { background: Plan.colorOf(r.id) } });
  const pips = n => h('span', { class: 'pips' }, [0, 1, 2].map(i => h('i', { class: i < n ? 'on' : '' })));
  function robotCard(s, ui, v, r) {
    const edit = may(s, 'manage'), job = k => chip(w('panel.' + k), () => send('jobs', { id: r.id, fetch: k === 'fetch' ? !r.fetch : r.fetch, store: k === 'store' ? !r.store : r.store, sort: k === 'sort' ? !r.sort : r.sort }), { on: r[k], off: !edit });
    v.cardKey = r.id;
    v.card = [head({ icon: dot(r, true), title: Plan.nameOf(r), sub: h('span', { class: r.problem !== 'none' || r.slow ? 'bad' : '', text: doing(r) }) }), edit ? [lab(w('panel.name')), field('nick', { start: r.name, hint: Plan.nameOf(r), max: 16, change: t => { if (t !== r.name) { send('rename', { id: r.id, name: t }); } } }), gap()] : null,
      lab(w('panel.jobs')), h('div', { class: 'ways' }, chips(job('fetch'), job('store'), job('sort'))),
      lab(w('panel.where')), h('div', { class: 'ways' }, chips(chip(w('panel.everywhere'), () => { stop(); send('zone', { id: r.id, clear: true }); Frame.redraw(); }, { on: !r.zone && !Plan.painting, off: !edit }),
        chip(w('panel.zone'), () => { Plan.robot = r.id; Plan.painting = true; if (r.floor >= 0) { Plan.floor(r.floor); } ui.at = 'plan'; Frame.redraw(); }, { on: !!r.zone || Plan.painting, off: !edit }))),
      kv(w('panel.speed'), pips(r.speed)), kv(w('panel.arm'), pips(r.arm))];
  }

  // ---------------------------------------------------------------- plan
  function aisleCard(s, v) {
    const all = (s.racks || NOTHING).filter(r => r[6] === Plan.aisle), mine = all[0], edit = may(s, 'manage');
    if (!mine) { return; }
    const taken = all.reduce((a, r) => a + r[4], 0), room = all.reduce((a, r) => a + r[5], 0);
    v.cardKey = 'a' + Plan.aisle;
    v.card = [head({ title: w('panel.aisle', Plan.aisle + 1), sub: w('plan.rack', full(taken), full(room)) }), bar(room ? taken / room : 0, 'gold'), gap(), lab(w('panel.family')),
      h('div', { class: 'families' }, [''].concat(FAMILIES).map(f => {
        const i = FAMILIES.indexOf(f), on = f ? !!mine[8] && mine[7] === i : !mine[8];
        return chip([h('i', { class: 'tint', style: { background: Plan.families[f ? i : mine[7]] || '#8fa3c4' } }), w('family.' + (f || 'auto'))], () => send('family', { aisle: Plan.aisle, family: f }), { on: on, off: !edit });
      })), gap(), lab(w('panel.fill')), h('div', { class: 'ways' }, chips([1, 0, -1].map(n => chip(w('panel.fill.' + (n > 0 ? 'first' : n ? 'last' : 'any')), () => send('priority', { aisle: Plan.aisle, n: n }), { on: (mine[9] || 0) === n, off: !edit, tip: w('panel.fill.tip') }))))];
  }
  function planPage(s, ui, v) {
    const floors = (s.map || {}).floors || NOTHING, r = (s.robots || NOTHING).find(x => x.id === Plan.robot), f = Plan.floor(), sorting = (s.robots || NOTHING).some(x => x.sort), to = n => () => { Plan.floor(n); Frame.redraw(); };
    v.title = w('panel.plan');
    if (!floors.length) { v.body = none(w('panel.no_plan')); return; }
    v.over = true;
    v.tools = [ui.found && !Plan.painting ? chip([icon(ui.found), h('span', { text: '×' })], () => { ui.found = null; send('find', { item: '' }); Frame.redraw(); }, { cls: 'has', tip: ui.found.name }) : null,
      floors.length > 1 ? h('div', { class: 'floors' }, chip('‹', to(f - 1), { off: f <= 0 }), h('span', { class: 'inp', text: w('panel.floor', f), tip: 'Y ' + floors[f] }), chip('›', to(f + 1), { off: f >= floors.length - 1 })) : null,
      Plan.moved() ? chip(w('panel.whole'), () => { Plan.whole(); Frame.redraw(); }) : null, may(s, 'manage') && s.robots.length ? chip(w('panel.sort'), () => send('sort', { on: !sorting }), { on: sorting, tip: w('panel.sort.tip') }) : null];
    const gauge = (name, n, cls) => h('div', { class: 'gauge' }, h('span', { text: name }), h('b', { text: n + ' %' }), bar(n / 100, cls));
    v.body = [Plan.node(), h('div', { class: 'under' }, Plan.painting ? h('div', { class: 'paint', text: w('panel.paint') }) : [
      h('div', { class: 'faults' }, (s.problems || NOTHING).map(p => p.n ? h('button', { key: p.id, tip: w('panel.show.tip'), on: { click: () => send('problem', { id: p.id }) } }, h('b', { text: p.n }), w('status.' + p.id)) : h('div', { key: p.id }, w('problem.' + p.id)))),
      h('div', { class: 'gauges' }, gauge(w('panel.energy'), s.energy || 0, s.energy < 20 ? 'bad' : ''), gauge(w('panel.racks'), s.fill || 0, s.fill >= 90 ? 'bad' : 'gold'))])];
    if (r) { robotCard(s, ui, v, r); if (Plan.painting) { v.go = { label: w('panel.done'), do: () => { stop(); Frame.redraw(); } }; } } else if (Plan.aisle !== null) { aisleCard(s, v); }
    if (v.card && !Plan.painting) { v.alts = [{ label: w('panel.close'), do: () => { Plan.robot = Plan.aisle = null; Frame.redraw(); } }]; }
  }

  // ---------------------------------------------------------------- les autres pages
  const lasts = min => min < 60 ? w('journal.min', Math.max(1, min)) : min < 2880 ? w('journal.h', Math.round(min / 60)) : w('journal.d', Math.round(min / 1440));
  const PAGES = {
    plan: planPage, stock: stockPage,
    robots(s, ui, v) {
      const all = s.robots || NOTHING, r = all.find(x => x.id === Plan.robot) || all[0];
      v.title = w('panel.robots');
      v.body = all.length ? rows(all.map(x => row({ key: x.id, icon: dot(x), name: Plan.nameOf(x), sub: h('span', { class: x.problem !== 'none' || x.slow ? 'bad' : '', text: doing(x) }), right: x.load ? w('panel.load', full(x.load)) : null, on: x === r, do: () => { Plan.robot = x.id; delete ui.f.nick; Frame.redraw(); } }))) : none(w('panel.no_robot'));
      if (r) { robotCard(s, ui, v, r); v.alts = [{ label: w('panel.on_plan'), do: () => { Plan.robot = r.id; Plan.aisle = null; if (r.floor >= 0) { Plan.floor(r.floor); } Frame.go('plan'); } }]; }
    },
    orders(s, ui, v) {
      const all = s.orders || NOTHING, i = Math.max(0, all.findIndex(o => o.id === ui.order)), o = all[i];
      v.title = w('order.running');
      v.body = all.length ? Orders.rows(all, o.id, id => { ui.order = id; Frame.redraw(); }) : none(w('order.nothing'), may(s, 'craft') ? w('panel.make_how') : null);
      if (!o) { return; }
      const c = Orders.card(o, i > 0, o.token ? star(s, o.token, o.n) : null);
      v.cardKey = o.id; v.card = c.card;
      if (may(s, 'craft')) { v.alts = c.alts; v.go = c.go; }
    },
    favs(s, ui, v) {
      const all = (s.rules || NOTHING).filter(r => r.again), r = all.find(x => x.token === ui.fav) || all[0], have = r && (s.stock || {})[r.token];
      v.title = w('panel.favs');
      v.body = all.length ? rows(all.map(x => row({ key: x.token, icon: icon(x.item, 'm'), name: x.item.name, right: '× ' + Orders.qty(x.item, x.again), on: x === r, do: () => { ui.fav = x.token; Frame.redraw(); } }))) : none(w('panel.no_fav'), w('panel.no_fav.how'));
      if (!r) { return; }
      v.card = [head({ icon: icon(r.item, 'l'), title: r.item.name, sub: have ? w('ui.stocked', Orders.said(r.item, have.n)) : w('panel.gone') })];
      v.alts = [{ label: w('basket.out'), tip: w('order.unstar'), do: () => send('star', { item: r.token, count: 0 }) }];
      v.go = { label: w('panel.again'), note: Orders.qty(r.item, r.again), do: () => order('again', { item: r.token }) };
    },
    journal(s, ui, v) {
      const j = s.journal || { soon: [], more: [], lines: [] }, q = Orders.plain((ui.f.who || '').trim()), lines = j.lines.filter(l => !q || Orders.plain(l.who + ' ' + l.item.name).includes(q)), sign = { put: '+ ', take: '− ', craft: '× ' };
      v.title = w('journal');
      if (j.lines.length) { v.tools = find('who', w('journal.find')); }
      v.body = lines.length ? rows(lines.map(l => row({ cls: 'thin', icon: icon(l.item), name: l.item.name, sub: w('journal.did.' + l.act, l.who) + ', ' + Frame.when(l.at), right: h('span', { class: l.act === 'put' ? 'good' : l.act === 'craft' ? 'warm' : '', text: sign[l.act] + Orders.qty(l.item, l.n) }) }))) : none(j.lines.length ? w('ui.nothing') : w('journal.none'));
      if (j.soon.length || j.more.length) { v.card = [j.soon.length ? [h('h3', { class: 'tt', text: w('journal.soon') }), gap(), j.soon.map(x => line(x.item, lasts(x.minutes), x.minutes < 1440 ? 'bad' : '')), gap(), gap()] : null, j.more.length ? [h('h3', { class: 'tt', text: w('journal.more') }), gap(), j.more.map(x => line(x.item, '+ ' + Orders.qty(x.item, x.n), 'good'))] : null]; }
    },
    access(s, ui, v) {
      const a = s.access, edit = a && a.mode === 'list' && may(s, 'manage'), rights = x => RIGHTS.filter(r => x.rights[r]).map(r => w('right.' + r)).join(', ');
      v.title = w('access');
      if (!a) { return; }
      if (a.mode === 'open') { v.body = none(w('access.open')); return; }
      const crew = a.mode === 'crew', all = crew ? a.ranks.slice().reverse() : a.guests, adding = edit && (ui.guest === 'add' || !all.length), g = adding ? null : all.find(x => x.id === ui.guest) || all[0], called = x => x.name || w('rank.' + x.id), choose = k => () => { ui.guest = k; Frame.redraw(); };
      if (edit) { v.tools = chip(w('access.add'), choose('add'), { on: adding }); }
      if (crew) { const c = Kit.crest(a.crest, 34); c.setAttribute('style', 'width:34px;height:34px'); v.lead = row({ icon: c, name: a.name, sub: w('access.ranks') }); } else { v.lead = row({ icon: face(a.owner, 'm'), name: a.owner.name, sub: w('access.owner') }); }
      v.body = all.length ? rows(all.map(x => row({ key: x.id, icon: crew ? null : face(x.avatar, 'm'), name: called(x), sub: rights(x), on: x === g, do: choose(x.id) }))) : none(w('access.none'));
      if (adding) {
        const add = name => { send('invite', { name: name }); ui.f.guest = ''; Frame.redraw(); }, name = (ui.f.guest || '').trim();
        v.card = [h('h3', { class: 'tt', text: w('access.title') }), gap(), field('guest', { hint: w('access.name'), max: 16 }), a.near.length ? [gap(), lab(w('access.near')), rows(a.near.map(x => row({ key: x.name, icon: face(x.avatar), name: x.name, do: () => add(x.name) })))] : null];
        v.go = { label: w('access.add'), off: !name, do: () => add(name) };
      } else if (g) {
        v.cardKey = g.id;
        v.card = [head({ icon: crew ? null : face(g.avatar, 'l'), title: called(g) }), RIGHTS.map(r => flag(w('right.' + r), g.rights[r], edit && r !== 'see' ? () => send('right', { id: g.id, right: r, on: !g.rights[r] }) : null)), crew ? h('p', { class: 'sub note', text: w('access.crew') }) : null];
        if (edit) { v.alts = [{ label: w('access.expel'), bad: true, sure: true, do: () => send('expel', { id: g.id }) }]; }
      }
    }
  };

  // ---------------------------------------------------------------- la page
  function status(s) {
    const a = s.away, p = (s.problems || NOTHING)[0];
    if (a) { return a.why ? { status: w('status.' + a.why), bad: true } : a.asleep ? { status: a.seen ? w('away.asleep', clock(a.seen)) : w('status.asleep') } : { status: w('remote.ready'), ok: true }; }
    return p ? { status: w((p.n ? 'status.' : 'problem.') + p.id), bad: true } : { status: w('panel.power', (s.energy || 0) + ' %'), ok: s.energy >= 20, bad: s.energy < 20 };
  }
  function nav(s) {
    const a = s.away, n = Object.keys(s.stock || {}).length, busy = (s.orders || NOTHING), craft = may(s, 'craft'), favs = (s.rules || NOTHING).filter(r => r.again).length, stuck = (s.robots || NOTHING).some(r => r.problem !== 'none');
    const make = [{ id: 'orders', label: w('order.running'), note: busy.length || null, due: busy.some(o => o.alarm) }, craft ? { id: 'favs', label: w('panel.favs'), note: favs || null } : null], store = { id: 'stock', label: w('panel.stock'), note: n ? full(n) : null };
    if (!a) { return [{ id: 'plan', label: w('panel.plan') }, store, { id: 'robots', label: w('panel.robots'), note: (s.robots || NOTHING).length || null, due: stuck }].concat(make, [{ id: 'journal', label: w('journal') }, { id: 'access', label: w('access') }]).filter(Boolean); }
    const swap = a.chips.map(c => ({ id: 'c' + c.id, label: c.name || w('chip.unnamed'), icon: h('i', { class: 'tint', style: { background: Orders.hex(c.rgb) } }), tip: w('away.swap'), do: () => send('chip', { id: c.id }) }));
    return (a.why ? [] : [store].concat(make).filter(Boolean)).concat(swap.length ? [{ head: w('away.chips') }].concat(swap) : []);
  }

  Frame.page({
    name: 'warehouse.panel.title', art: 'mod://skyzer_beyond/kit/art/allee.webp', ui: {}, ready: s => !!(s && s.orders),
    state(s, ui, p) {
      const m = p ? p.message : s.message, a = s.away;
      if (!ui.at) { ui.at = a ? 'stock' : 'plan'; if (s.look) { ui.f.q = s.look.name; } }
      if (a && a.name + a.rgb !== ui.chip) { ui.chip = a.name + a.rgb; ui.item = ui.held = ui.wish = null; } // une autre puce : un autre Entrepôt
      if (m) {
        if (m.ok && (asked === 'make' || asked === 'buy')) { ui.wish = null; ui.n = null; }
        if (m.ok && asked === 'buy') { ui.at = 'orders'; } // jamais deux achats de suite pour la même chose
        asked = ''; Frame.say(m.text, !m.ok);
      }
    },
    view(s, ui) {
      if (ui.at !== 'plan') { stop(); }
      const v = Object.assign({ at: ui.at, nav: nav(s) }, status(s)), a = s.away;
      if (a) { v.name = a.name || w(a.why ? 'away.tablet' : 'chip.unnamed'); }
      if (a && a.why) { v.title = w('panel.stock'); v.body = none(w('status.' + a.why)); return v; }
      PAGES[ui.at](s, ui, v);
      return v;
    },
    after(s, ui) { sync(s, ui); }
  });
  Plan.onPick = id => { stop(); Plan.robot = Plan.robot === id ? null : id; Plan.aisle = null; delete Frame.ui.f.nick; Frame.redraw(); };
  Plan.onAisle = i => { Plan.aisle = i; Plan.robot = null; Frame.redraw(); };
  Plan.onPaint = (r, on) => send('zone', { id: Plan.robot, floor: Plan.floor(), x0: r.x0, z0: r.z0, x1: r.x1, z1: r.z1, on: on });
})();
