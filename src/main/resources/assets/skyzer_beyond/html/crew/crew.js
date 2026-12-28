/* Équipage : membres, caisse, contrat, alliés, rangs, réglages ; sans Équipage, le fonder ou en rejoindre un. */
(function () {
  'use strict';
  const { h, price, icon, face, kv, lab, gap, bar, none, head, row, rows, chip, chips, flag, field, toggle, go } = Frame;
  const RANKS = ['recruit', 'member', 'second', 'captain'];
  const RIGHTS = [['open', 'build', 'deposit', 'withdraw', 'invite', 'kick', 'domain', 'manage'], ['warehouse_see', 'warehouse_deposit', 'warehouse_take', 'warehouse_craft', 'warehouse_manage']];
  const t = (k, ...a) => Kit.t('crew.ui.' + k, ...a);
  let pick = { shape: 'hexagon', pattern: 'chevron', primary: '#ff7a45', secondary: '#3ee6c4' }, was = null, well = 'primary', crewId;

  const rankName = (c, id) => { const r = c.ranks.find(x => x.id === id); return r && r.name ? r.name : t('rank.' + id); };
  const crest = (c, size, cls) => { const e = Kit.crest(c, size); e.className = 'crest ' + (cls || ''); e.setAttribute('style', 'width:' + size + 'px;height:' + size + 'px'); return e; };
  const crewRow = (c, ui, key, right) => row({ key: key + c.id, icon: crest(c.crest, 34), name: c.name, sub: '[' + c.tag + ']', right: right, on: ui.sel === key + c.id, do: () => { ui.sel = key + c.id; Frame.redraw(); } });
  const find = (list, ui, key) => list.find(c => ui.sel === key + (c.id)) || null;
  const send = (a, p) => () => Kit.send(a, p || {});

  // ---------------------------------------------------------------- blason
  function live() { document.querySelectorAll('img[data-live]').forEach(e => Kit.crestSet(e, pick)); }
  function thumbs() { document.querySelectorAll('[data-shape]').forEach(e => Kit.crestSet(e, { shape: e.getAttribute('data-shape'), pattern: e.getAttribute('data-pattern'), primary: pick.primary, secondary: pick.secondary })); }
  function wear(hex) { pick = Object.assign({}, pick, { [well]: hex }); const i = document.getElementById('well_' + well); if (i) { i.style.background = hex; } live(); }
  function maker(s) {
    const group = (values, f) => h('div', { class: 'picks' }, values.map(v => {
      const c = Object.assign({}, pick, { [f]: v }), img = crest(c, 32);
      img.setAttribute('data-shape', c.shape); img.setAttribute('data-pattern', c.pattern);
      return h('button', { class: 'pick' + (pick[f] === v ? ' on' : ''), on: { click: () => { pick = c; Frame.redraw(); } } }, img);
    }));
    // le nuancier garde son geste : il n'est refait que si l'on change de couleur à régler
    const wheel = h('div', { keep: true, key: 'cp' + well, class: 'cpbox' }, Kit.colorPicker(pick[well], s.colors, wear, hex => { wear(hex); thumbs(); }));
    return h('div', { class: 'maker' }, h('div', {}, group(s.shapes, 'shape'), gap(), group(s.patterns, 'pattern')),
      h('div', {}, chips(['primary', 'secondary'].map(f => chip([h('i', { class: 'wl', id: 'well_' + f, style: { background: pick[f] } }), t('color.' + f)], () => { well = f; Frame.redraw(); }, { on: well === f }))), gap(), wheel));
  }
  function bigCrest(c, draws) { const e = crest(c, 96); if (draws) { e.setAttribute('data-live', ''); } return e; }

  // ---------------------------------------------------------------- sans Équipage
  function alone(s, ui) {
    const at = ui.at || (s.invites.length ? 'join' : 'found'), all = s.invites.map(c => Object.assign({ asked: true }, c)).concat(s.open);
    const v = { at: at, name: t('alone'), status: t('alone_sub'), nav: [{ id: 'found', label: t('found_title') }, { id: 'join', label: t('open_crews'), note: all.length || null, due: s.invites.length > 0 }] };
    if (at === 'found') {
      v.art = bigCrest(pick, true); v.title = t('found_title'); v.body = maker(s);
      v.card = [h('h3', { class: 'tt', text: ui.f.name || t('name') }), h('div', { class: 'sub', text: ui.f.tag ? '[' + ui.f.tag + ']' : t('tag') }), gap(), lab(t('name')), field('name', { max: 24 }), gap(), lab(t('tag')), field('tag', { max: 5 })];
      v.go = { label: t('found_go'), note: price(s.price), off: !s.canPay || !ui.f.name || !ui.f.tag, do: () => Kit.send('found', Object.assign({ name: ui.f.name, tag: ui.f.tag }, pick)) };
      return v;
    }
    const c = find(all, ui, 'j') || all[0];
    v.art = 'mod://skyzer_beyond/kit/art/palais.webp'; v.title = t('open_crews');
    v.body = all.length ? rows(all.map(x => crewRow(x, Object.assign({}, ui, { sel: 'j' + c.id }), 'j', x.asked ? h('span', { class: 'warm', text: t('asks_you') }) : x.applied ? t('applied') : null))) : none(t('no_open'), t('no_open_sub'));
    if (c) {
      v.card = [head({ icon: crest(c.crest, 48), title: c.name, sub: '[' + c.tag + ']' }), kv(t('view.members'), String(c.size))];
      if (c.asked) { v.alts = [{ label: t('decline'), bad: true, do: send('decline', { id: c.id }) }]; }
      v.go = { label: t(c.asked ? 'join' : c.applied ? 'applied' : 'apply'), off: c.applied, do: send('join', { id: c.id }) };
    }
    return v;
  }

  // ---------------------------------------------------------------- pages
  const VIEWS = {
    members(s, c, ui, v) {
      const inviting = ui.sel === 'invite' && c.me.invite, m = c.members.find(x => x.id === ui.sel) || c.members.find(x => !x.me) || c.members[0], asks = c.applications || [];
      const a = asks.find(x => x.id === ui.sel);
      const state = x => x.online ? t('online') : x.days === undefined ? null : x.days ? t('seen', x.days) : t('seen_today');
      if (c.me.invite) { v.tools = chip(t('invite_player'), () => { ui.sel = 'invite'; Frame.redraw(); }, { on: inviting }); }
      v.body = [asks.length ? [lab(t('applications')), rows(asks.map(x => row({ key: x.id, name: x.name, due: true, on: a === x, do: () => { ui.sel = x.id; Frame.redraw(); } }))), lab(t('view.members'))] : null,
        rows(c.members.map(x => row({ key: x.id, icon: face(x.avatar, 'm'), name: x.name, sub: state(x), off: false, on: !inviting && !a && x === m, right: h('span', { class: x.online ? 'good' : '', text: rankName(c, x.rank) }), do: () => { ui.sel = x.id; Frame.redraw(); } })))];
      if (inviting) {
        v.card = [h('h3', { class: 'tt', text: t('invite_player') }), gap(), field('invite', { hint: t('player'), max: 16 }), gap(),
          c.invited.length ? [lab(t('pending_list')), rows(c.invited.map(x => row({ name: x.name, right: chip(t('cancel'), send('cancel_invite', { id: x.id })) })))] : null];
        v.go = { label: t('invite'), off: !ui.f.invite, do: () => { Kit.send('invite', { name: ui.f.invite }); ui.f.invite = ''; } };
      } else if (a) {
        v.card = [h('h3', { class: 'tt', text: a.name }), h('div', { class: 'sub', text: t('wants_in') })];
        v.alts = [{ label: t('refuse'), bad: true, do: send('refuse', { id: a.id }) }]; v.go = { label: t('accept'), do: send('accept', { id: a.id }) };
      } else {
        v.cardKey = m.id;
        v.card = [head({ icon: face(m.avatar, 'l'), title: m.name, sub: state(m) }), kv(t('rank'), rankName(c, m.rank)),
          m.ranks.length ? [gap(), lab(t('change_rank')), h('div', { class: 'picks' }, RANKS.slice(0, 3).filter(r => r === m.rank || m.ranks.includes(r)).map(r => chip(rankName(c, r), send('rank', { id: m.id, rank: r }), { on: r === m.rank })))] : null];
        v.alts = [m.kick && { label: t('kick'), bad: true, sure: true, do: send('kick', { id: m.id }) }, c.me.captain && !m.me && { label: t('make_captain'), sure: true, do: send('transfer', { id: m.id }) }];
        if (!m.me) { v.go = { label: t('meet'), off: !m.online, do: send('meet', { id: m.id }) }; } else if (c.takeOver) { v.go = { label: t('take_over'), sure: true, do: send('take_over') }; }
      }
    },
    vault(s, c, ui, v) {
      const out = ui.out && c.me.withdraw || !c.me.deposit, act = out ? 'withdraw' : 'deposit';
      v.body = [h('div', { class: 'sum' }, price(c.vault)), c.ledger.length ? rows(c.ledger.map((l, i) => row({ name: l.who, sub: (l.reason || t('ledger.' + l.kind)) + ', ' + Frame.ago(l.minutes), right: price((l.plus ? '+ ' : '− ') + l.amount) }))) : none(t('ledger_empty'))];
      if (!c.me.deposit && !c.me.withdraw) { return; }
      v.card = [c.me.deposit && c.me.withdraw ? h('div', { class: 'qs', style: { marginTop: 0 } }, chip(t('deposit'), () => { ui.out = false; Frame.redraw(); }, { on: !out }), chip(t('withdraw'), () => { ui.out = true; Frame.redraw(); }, { on: out })) : h('h3', { class: 'tt', text: t(act) }), gap(),
        lab(t('amount')), field('amount', { max: 16 }), gap(), lab(t('reason')), field('reason', { max: 60 }), gap(), kv(t('mine'), price(s.balance)), out && c.me.left ? kv(t('left_label'), price(c.me.left)) : null];
      v.go = { label: t(act), off: !ui.f.amount, do: () => { Kit.send(act, { amount: ui.f.amount, reason: ui.f.reason || '' }); ui.f.amount = ui.f.reason = ''; } };
    },
    journal(s, c, ui, v) {
      v.body = c.acts.length ? rows(c.acts.map((a, i) => row({ key: 'j' + i + a.who, cls: 'thin', name: a.text, sub: (a.who ? a.who + ', ' : '') + Frame.ago(a.minutes) }))) : none(t('journal_empty'));
    },
    chat(s, c, ui, v) {
      const all = ui.wide && c.allies.length > 0, say = () => { if (ui.f.say) { Kit.send('say', { text: ui.f.say, allies: all }); ui.f.say = ''; Frame.redraw(); } };
      v.body = c.chat.length ? rows(c.chat.map((l, i) => row({ key: 'm' + (c.chat.length - i) + l.who, cls: 'thin', name: l.text, sub: l.who + (l.from ? ' [' + l.from + '], ' + t('alliance') : '') + ', ' + Frame.ago(l.minutes) }))) : none(t('chat_empty'));
      v.card = [h('h3', { class: 'tt', text: t('say_to') }), gap(), c.allies.length ? h('div', { class: 'qs', style: { marginTop: 0 } }, chip(t('say_crew'), () => { ui.wide = false; Frame.redraw(); }, { on: !all }), chip(t('alliance'), () => { ui.wide = true; Frame.redraw(); }, { on: all })) : null, gap(),
        field('say', { max: 120, enter: say }), h('p', { class: 'sub', text: t(all ? 'say_tip_allies' : 'say_tip') })];
      v.go = { label: t('say_go'), off: !ui.f.say, do: say };
    },
    contract(s, c, ui, v) {
      const k = c.contract;
      if (!k) { v.body = none(t('contract_none')); return; }
      v.body = h('div', { class: 'big1' }, icon(k.icon, 'l'), h('div', { class: 'tt', text: k.label }), bar(k.progress / k.required, k.completed ? '' : 'warm'), h('div', { class: k.completed ? 'good' : 'soft', text: k.completed ? t('contract_done') : k.progress + ' / ' + k.required }));
      v.card = [h('div', { class: 'how', style: { marginTop: 0 } }, icon(k.howIcon, 's'), h('p', { class: 'sub', text: k.how })), k.where ? kv(t('contract_where'), k.where) : null, gap(), h('h3', { class: 'tt', text: t('rewards') }), gap(), k.rewards.map(r => h('div', { class: 'kv' }, h('span', { class: 'warm', text: r }))), gap(), kv(t('my_part'), k.mine + ' / ' + k.minimum), h('p', { class: 'sub', text: t('my_part_tip') })];
      if (k.type === 'delivery' && !k.completed) { v.go = { label: t('deliver_go'), note: k.deliverable, off: !k.deliverable, do: send('deliver') }; }
      if (c.me.manage && k.change) { v.alts = [{ label: [t('contract_change') + ' ', k.changeCost > 0 ? price(k.changeCost) : t('contract_free')], tip: t('contract_change_tip'), sure: true, do: send('contract_change') }]; }
    },
    allies(s, c, ui, v) {
      const all = c.allyRequests.map(a => Object.assign({ asks: true }, a)).concat(c.allies), adding = ui.sel === 'ally' && c.me.manage, a = adding ? null : find(all, ui, 'a') || all[0];
      if (c.me.manage) { v.tools = chip(t('ally_new'), () => { ui.sel = 'ally'; Frame.redraw(); }, { on: adding }); }
      v.body = all.length ? rows(all.map(x => crewRow(x, { sel: a ? 'a' + a.id : null }, 'a', null)).map((e, i) => { if (all[i].asks) { e.appendChild(h('i', { class: 'due' })); } return e; }).map((e, i) => (e._on = { click: () => { ui.sel = 'a' + all[i].id; Frame.redraw(); } }, e))) : none(t('allies_empty'));
      if (adding) {
        v.card = [h('h3', { class: 'tt', text: t('ally_new') }), gap(), field('ally', { hint: t('crew_name'), max: 24 })];
        v.go = { label: t('ally'), off: !ui.f.ally, do: () => { Kit.send('ally', { name: ui.f.ally }); ui.f.ally = ''; } };
      } else if (a) {
        v.card = [head({ icon: crest(a.crest, 48), title: a.name, sub: '[' + a.tag + ']' }), kv(t('view.members'), String(a.size)), a.asks ? h('p', { class: 'sub', text: t('ally_asks') }) : [gap(), h('div', { tip: t('ally_may_tip') }, lab(t('ally_may'))),
          rows(['build', 'interact', 'container', 'entity', 'item'].map(x => flag(Kit.t('domain.ui.action.' + x), a.may[x], c.me.manage ? send('ally_right', { id: a.id, action: x, on: !a.may[x] }) : null)))]];
        if (c.me.manage) {
          v.alts = [{ label: t(a.asks ? 'refuse' : 'unally'), bad: true, sure: !a.asks, do: send('unally', { id: a.id }) }];
          if (a.asks) { v.go = { label: t('accept'), do: send('ally', { id: a.id }) }; }
        }
      }
    },
    ranks(s, c, ui, v) {
      const cap = c.me.captain;
      const line = (label, cell, key) => h('div', { class: 'perm', key: key }, h('span', { class: 'l', text: label }), c.ranks.map(cell));
      const right = r => line(t('right.' + r), k => toggle(k.rights[r], cap && k.id !== 'captain' ? send('right', { rank: k.id, right: r, on: !k.rights[r] }) : null), r);
      v.body = [h('div', { class: 'perms' }, h('div', { class: 'perm th' }, h('span', {}), c.ranks.map(k => h('span', { class: 'l', text: rankName(c, k.id) }))), RIGHTS[0].map(right)), lab(t('right.warehouse')), h('div', { class: 'perms' }, RIGHTS[1].map(right)),
        lab(t('cap_title')), h('div', { class: 'perms' }, line(t('cap'), k => cap && k.id !== 'captain' ? field('cap_' + k.id, { start: '', hint: k.cap ? k.cap.replace(/\s*⟡/, '') : '∞', max: 14, tip: k.cap || t('no_cap'), change: x => Kit.send('cap', { rank: k.id, amount: x }) }) : h('span', { class: 'l', text: k.cap || '∞', tip: k.cap || t('no_cap') })),
          c.me.manage ? line(t('rank_names'), k => field('rn_' + k.id, { hint: rankName(c, k.id), max: 16, change: x => Kit.send('rank_name', { rank: k.id, name: x }) })) : null)];
    },
    settings(s, c, ui, v) {
      const can = c.me.manage, now = { open: c.open, friendlyFire: c.friendlyFire, protectAllies: c.protectAllies }, flip = k => can ? () => Kit.send('flags', Object.assign({}, now, { [k]: !now[k] })) : null;
      v.body = [rows(flag(t('share'), c.me.share, send('share', { on: !c.me.share })), flag(t('flag_open'), c.open, flip('open')), flag(t('flag_fire'), c.friendlyFire, flip('friendlyFire')), flag(t('flag_allies'), c.protectAllies, flip('protectAllies'))),
        can ? [lab(t('crest')), maker(s)] : null];
      const name = ui.f.newName || c.name, tag = ui.f.newTag || c.tag, renamed = name !== c.name || tag !== c.tag, drawn = JSON.stringify(pick) !== JSON.stringify(c.crest);
      v.card = [h('h3', { class: 'tt', text: name }), h('div', { class: 'sub', text: '[' + tag + ']' }), gap(), can ? [lab(t('name')), field('newName', { start: c.name, max: 24 }), gap(), lab(t('tag')), field('newTag', { start: c.tag, max: 5 })] : null,
        c.me.captain ? [gap(), lab(t('dissolve_name')), field('dissolve', { hint: c.name, max: 24 })] : null, c.me.unclaimed ? h('p', { class: 'warm', text: t('quests_left', c.me.unclaimed) }) : null];
      v.alts = [c.me.captain ? { label: t('dissolve'), bad: true, sure: true, off: ui.f.dissolve !== c.name, do: () => Kit.send('dissolve', { name: ui.f.dissolve }) } : { label: t('leave'), bad: true, sure: true, do: send('leave') }];
      if (can) { v.go = { label: t('save'), off: !renamed && !drawn, do: () => { if (renamed) { Kit.send('rename', { name: name, tag: tag }); delete ui.f.newName; delete ui.f.newTag; } if (drawn) { Kit.send('crest', pick); } } }; }
      v.art = bigCrest(can ? pick : c.crest, can);
    }
  };

  Frame.page({
    ready: s => !!(s && s.colors),
    state(s, ui) {
      const id = s.crew ? s.crew.id : null, real = s.crew ? JSON.stringify(s.crew.crest) : null;
      if (id !== crewId) { crewId = id; ui.f = {}; ui.at = ui.sel = null; }
      if (real && real !== was) { pick = JSON.parse(real); was = real; } // le brouillon suit le vrai blason quand il change
      if (s.message) { Frame.say(Kit.t(s.message.key), !s.message.ok); }
    },
    view(s, ui) {
      const c = s.crew;
      if (!c) { return alone(s, ui); }
      const at = VIEWS[ui.at] ? ui.at : 'members', on = c.members.filter(m => m.online).length;
      const v = {
        at: at, name: c.name, status: '[' + c.tag + '], ' + t('online_n', on), art: bigCrest(c.crest), title: t('view.' + at),
        nav: [{ id: 'members', label: t('view.members'), note: c.size + '/' + c.max, due: (c.applications || []).length > 0 }, { id: 'vault', label: t('view.vault') }, { id: 'journal', label: t('view.journal') }, { id: 'chat', label: t('view.chat'), note: c.chat.length || null }, { id: 'contract', label: t('view.contract'), note: c.contract && !c.contract.completed ? Math.floor(100 * c.contract.progress / c.contract.required) + ' %' : null },
          { id: 'allies', label: t('view.allies'), note: c.allies.length || null, due: c.allyRequests.length > 0 }, { id: 'ranks', label: t('view.ranks') }, { id: 'settings', label: t('view.settings') }]
      };
      VIEWS[at](s, c, ui, v);
      return v;
    }
  });
})();
