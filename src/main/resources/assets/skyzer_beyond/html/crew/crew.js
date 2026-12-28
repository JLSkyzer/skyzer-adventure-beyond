(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var s = null, view = 'members', open = null, sure = null, draft = {};
  var pick = { shape: 'hexagon', pattern: 'chevron', primary: '#ff7a45', secondary: '#3ee6c4' }, crestOf = null, well = 'primary';
  var RANKS = ['recruit', 'member', 'second', 'captain'];
  var RIGHTS = ['open', 'build', 'deposit', 'withdraw', 'invite', 'kick', 'domain', 'manage', 'warehouse_see', 'warehouse_deposit', 'warehouse_take', 'warehouse_craft', 'warehouse_manage'];

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }
  function key(name) { return 'crew.ui.' + name; }
  function tr(name, a, b) { var k = key(name); return Kit.t(k, a, b); }

  function btn(label, cls, fn, disabled) {
    var b = Kit.el('button', { 'class': 'kit-btn ' + (cls || ''), text: label });
    if (disabled) { b.setAttribute('disabled', ''); } else { b.addEventListener('click', fn); }
    return b;
  }

  /* Action qui ne se défait pas : le premier clic demande, le second fait. */
  function risky(id, label, fn) {
    return btn(sure === id ? tr('confirm') : label, 'danger', function () {
      if (sure === id) { sure = null; fn(); } else { sure = id; render(); }
    });
  }

  /* Champ dont le texte survit à une mise à jour venue du serveur. */
  function field(id, placeholder, max, cls) {
    var e = Kit.el('input', { 'class': 'kit-input ' + (cls || ''), maxlength: max, placeholder: placeholder, 'data-f': id });
    e.value = draft[id] || '';
    e.addEventListener('input', function () { draft[id] = e.value; });
    return e;
  }
  function line() { var e = Kit.el('div', { 'class': 'line' }); for (var i = 0; i < arguments.length; i++) { if (arguments[i]) { e.appendChild(arguments[i]); } } return e; }
  function title(name) { return Kit.el('h2', { text: tr(name) }); }
  function none(name) { return Kit.el('div', { 'class': 'none', text: tr(name) }); }

  function rankName(id) {
    var r = s.crew.ranks.filter(function (x) { return x.id === id; })[0];
    return r && r.name ? r.name : tr('rank.' + id);
  }

  function crewRow(c) {
    var e = Kit.el('div', { 'class': 'row' }, Kit.crest(c.crest, 34),
      Kit.el('div', { 'class': 'who', text: c.name + '  [' + c.tag + ']' }));
    for (var i = 1; i < arguments.length; i++) { if (arguments[i]) { e.appendChild(arguments[i]); } }
    return e;
  }

  // ---------------------------------------------------------------- blason
  /* Le grand blason (aperçu ou fanion) suit le geste ; les vignettes attendent qu'il finisse (thumbs). */
  function big(c, size, draws) { var e = Kit.crest(c, size); if (draws) { e.setAttribute('data-live', ''); } return e; }
  function live() {
    [].forEach.call(document.querySelectorAll('img[data-live]'), function (e) { Kit.crestSet(e, pick); });
    colors($('banner'), pick);
  }
  function colors(b, c) { b.style.setProperty('--c1', c.primary); b.style.setProperty('--c1t', Kit.readable(c.primary)); }

  /* Recolore les vignettes sans les recréer : chacune garde son image jusqu'à l'arrivée de la suivante. */
  function thumbs() {
    [].forEach.call(document.querySelectorAll('.pick img'), function (e) {
      Kit.crestSet(e, { shape: e.getAttribute('data-shape'), pattern: e.getAttribute('data-pattern'), primary: pick.primary, secondary: pick.secondary });
    });
  }

  function pickers() {
    var box = Kit.el('div', { 'class': 'crestmaker' }), wells = Kit.el('div', { 'class': 'wells' });
    function group(values, field) {
      var g = Kit.el('div', { 'class': 'pickers' });
      values.forEach(function (v) {
        var c = { shape: pick.shape, pattern: pick.pattern, primary: pick.primary, secondary: pick.secondary };
        c[field] = v;
        var img = Kit.crest(c, 32);
        img.setAttribute('data-shape', c.shape);
        img.setAttribute('data-pattern', c.pattern);
        var e = Kit.el('div', { 'class': 'pick' + (pick[field] === v ? ' on' : '') }, img);
        e.addEventListener('click', function () { pick[field] = v; render(); });
        g.appendChild(e);
      });
      box.appendChild(g);
    }
    group(s.shapes, 'shape');
    group(s.patterns, 'pattern');
    ['primary', 'secondary'].forEach(function (f) {
      var e = Kit.el('div', { 'class': 'well' + (well === f ? ' on' : '') }, Kit.el('i', { id: 'well_' + f, style: 'background:' + pick[f] }),
        Kit.el('span', { text: tr('color.' + f) }));
      e.addEventListener('click', function () { well = f; render(); });
      wells.appendChild(e);
    });
    box.appendChild(Kit.el('div', { 'class': 'colors' }, wells, Kit.colorPicker(pick[well], s.colors, function (hex) {
      pick[well] = hex;
      $('well_' + well).style.background = hex;
      live();
    }, function (hex) {
      pick[well] = hex;
      $('well_' + well).style.background = hex;
      live();
      thumbs();
    })));
    return box;
  }

  // ---------------------------------------------------------------- sans Équipage
  function alone(v) {
    if (s.invites.length) {
      v.appendChild(title('invites'));
      s.invites.forEach(function (c) {
        v.appendChild(crewRow(c, btn(tr('join'), 'seve', function () { Kit.send('join', { id: c.id }); }),
          btn(tr('decline'), '', function () { Kit.send('decline', { id: c.id }); })));
      });
    }
    v.appendChild(title('found_title'));
    var form = Kit.el('div', { 'class': 'form' },
      line(field('name', tr('name'), 24), field('tag', tr('tag'), 5, 'short')), pickers(),
      line(btn(tr('found', s.price), 'seve', function () {
        Kit.send('found', { name: draft.name || '', tag: draft.tag || '', shape: pick.shape, pattern: pick.pattern, primary: pick.primary, secondary: pick.secondary });
      }, !s.canPay)));
    v.appendChild(Kit.el('div', { 'class': 'found' }, Kit.el('div', { 'class': 'preview' }, big(pick, 128, true)), form));
    if (s.open.length) {
      v.appendChild(title('open_crews'));
      s.open.forEach(function (c) {
        v.appendChild(crewRow(c, btn(tr(c.applied ? 'applied' : 'apply'), '', function () { Kit.send('join', { id: c.id }); }, c.applied)));
      });
    }
  }

  // ---------------------------------------------------------------- membres
  function members(v) {
    var c = s.crew;
    if (c.takeOver) { v.appendChild(line(btn(tr('take_over'), 'seve', function () { Kit.send('take_over'); }))); }
    c.members.forEach(function (m) {
      var acts = m.ranks.length || m.kick || (c.me.captain && !m.me);
      var state = m.online ? '' : m.days === undefined ? '' : m.days ? tr('seen', m.days) : tr('seen_today');
      var row = Kit.el('div', { 'class': 'row' + (acts ? ' click' : '') + (m.online ? '' : ' off') },
        Kit.renderAvatar(m.avatar, 28), Kit.el('span', { 'class': 'live' + (m.online ? ' on' : '') }),
        Kit.el('div', { 'class': 'who', text: m.name }), Kit.el('span', { 'class': 'sub', text: state }),
        Kit.el('span', { text: rankName(m.rank) }));
      if (acts) { row.addEventListener('click', function () { open = open === m.id ? null : m.id; sure = null; render(); }); }
      v.appendChild(row);
      if (open !== m.id || !acts) { return; }
      var more = Kit.el('div', { 'class': 'more' });
      m.ranks.forEach(function (r) { more.appendChild(btn(rankName(r), '', function () { Kit.send('rank', { id: m.id, rank: r }); })); });
      if (c.me.captain && !m.me) { more.appendChild(risky('t' + m.id, tr('transfer'), function () { Kit.send('transfer', { id: m.id }); })); }
      if (m.kick) { more.appendChild(risky('k' + m.id, tr('kick'), function () { Kit.send('kick', { id: m.id }); })); }
      v.appendChild(more);
    });
    if (c.applications && c.applications.length) {
      v.appendChild(title('applications'));
      c.applications.forEach(function (a) {
        v.appendChild(Kit.el('div', { 'class': 'row' }, Kit.el('div', { 'class': 'who', text: a.name }),
          btn(tr('accept'), 'seve', function () { Kit.send('accept', { id: a.id }); }),
          btn(tr('refuse'), '', function () { Kit.send('refuse', { id: a.id }); })));
      });
    }
    if (c.me.invite) {
      v.appendChild(line(field('invite', tr('player'), 16), btn(tr('invite'), 'seve', function () {
        Kit.send('invite', { name: draft.invite || '' }); draft.invite = '';
      })));
      c.invited.forEach(function (a) {
        v.appendChild(Kit.el('div', { 'class': 'row off' }, Kit.el('div', { 'class': 'who', text: a.name }),
          Kit.el('span', { 'class': 'sub', text: tr('pending') }),
          btn(tr('cancel'), '', function () { Kit.send('cancel_invite', { id: a.id }); })));
      });
    }
  }

  // ---------------------------------------------------------------- Caisse
  function ago(min) { return min < 60 ? tr('minutes', min) : min < 1440 ? tr('hours', Math.floor(min / 60)) : tr('days', Math.floor(min / 1440)); }

  function vault(v) {
    var c = s.crew;
    function send(action) {
      return function () { Kit.send(action, { amount: draft.amount || '', reason: draft.reason || '' }); draft.amount = draft.reason = ''; };
    }
    if (c.me.deposit || c.me.withdraw) {
      v.appendChild(line(field('amount', tr('amount'), 16, 'short'), field('reason', tr('reason'), 60),
        c.me.deposit ? btn(tr('deposit'), 'seve', send('deposit')) : null,
        c.me.withdraw ? btn(tr('withdraw'), 'engrenage', send('withdraw')) : null));
      v.appendChild(Kit.el('div', { 'class': 'sub', text: tr('own_balance', s.balance) + (c.me.withdraw && c.me.left ? '   ' + tr('left_today', c.me.left) : '') }));
    }
    if (!c.ledger.length) { v.appendChild(none('ledger_empty')); }
    c.ledger.forEach(function (l) {
      v.appendChild(Kit.el('div', { 'class': 'row' },
        Kit.el('div', { 'class': 'who' }, l.who, Kit.el('span', { 'class': 'sub', text: '   ' + (l.reason || tr('ledger.' + l.kind)) })),
        Kit.el('span', { 'class': 'sub', text: ago(l.minutes) }),
        Kit.el('span', { 'class': 'amount' + (l.plus ? ' plus' : ''), text: (l.plus ? '+ ' : '− ') + l.amount })));
    });
  }

  // ---------------------------------------------------------------- Contrat commun
  function contract(v) {
    var c = s.crew.contract;
    if (!c) { v.appendChild(none('contract_none')); return; }
    var bar = Kit.el('i', { style: 'width:' + Math.min(100, 100 * c.progress / c.required) + '%' });
    v.appendChild(Kit.el('div', { 'class': 'contract' }, Kit.icon(c.icon), Kit.el('div', { style: 'flex:1' },
      Kit.el('div', { 'class': 't', text: c.label }),
      Kit.el('div', { 'class': 'bar' }, bar),
      Kit.el('div', { text: c.completed ? tr('contract_done') : c.progress + ' / ' + c.required }))));
    c.rewards.forEach(function (r) { v.appendChild(Kit.el('div', { 'class': 'reward', text: r })); });
    v.appendChild(Kit.el('div', { 'class': 'none', text: tr('contract_mine', c.mine, c.minimum) }));
    if (c.type === 'delivery' && !c.completed) {
      v.appendChild(line(btn(tr('deliver', c.deliverable), 'seve', function () { Kit.send('deliver'); }, !c.deliverable)));
    }
  }

  // ---------------------------------------------------------------- alliances
  function allies(v) {
    var c = s.crew, can = c.me.manage;
    c.allyRequests.forEach(function (a) {
      v.appendChild(crewRow(a, Kit.el('span', { 'class': 'sub', text: tr('ally_asks') }),
        can ? btn(tr('accept'), 'seve', function () { Kit.send('ally', { id: a.id }); }) : null,
        can ? btn(tr('refuse'), '', function () { Kit.send('unally', { id: a.id }); }) : null));
    });
    if (!c.allies.length && !c.allyRequests.length) { v.appendChild(none('allies_empty')); }
    c.allies.forEach(function (a) {
      v.appendChild(crewRow(a, can ? risky('a' + a.id, tr('unally'), function () { Kit.send('unally', { id: a.id }); }) : null));
    });
    if (can) {
      v.appendChild(line(field('ally', tr('crew_name'), 24), btn(tr('ally'), 'seve', function () {
        Kit.send('ally', { name: draft.ally || '' }); draft.ally = '';
      })));
    }
  }

  // ---------------------------------------------------------------- réglages
  function tick(on, can, fn) {
    var e = Kit.el('span', { 'class': 'tick' + (on ? ' on' : '') + (can ? ' can' : '') });
    if (can) { e.addEventListener('click', fn); }
    return e;
  }
  function flag(name, on, can, fn) {
    return Kit.el('div', { 'class': 'row' }, tick(on, can, fn), Kit.el('div', { 'class': 'who', text: tr(name) }));
  }

  function settings(v) {
    var c = s.crew, can = c.me.manage;
    v.appendChild(flag('share', c.me.share, true, function () { Kit.send('share', { on: !c.me.share }); }));
    function flags(over) {
      var f = { open: c.open, friendlyFire: c.friendlyFire, protectAllies: c.protectAllies };
      return function () { f[over] = !f[over]; Kit.send('flags', f); };
    }
    v.appendChild(flag('flag_open', c.open, can, flags('open')));
    v.appendChild(flag('flag_fire', c.friendlyFire, can, flags('friendlyFire')));
    v.appendChild(flag('flag_allies', c.protectAllies, can, flags('protectAllies')));

    v.appendChild(title('rights'));
    var head = Kit.el('tr', {}, Kit.el('th', {}));
    RANKS.forEach(function (r) { head.appendChild(Kit.el('th', { text: rankName(r) })); });
    var table = Kit.el('table', {}, head), captain = c.me.captain;
    RIGHTS.forEach(function (right) {
      if (right === 'warehouse_see') { table.appendChild(Kit.el('tr', { 'class': 'group' }, Kit.el('td', { colspan: '5', text: tr('right.warehouse') }))); }
      var line = Kit.el('tr', {}, Kit.el('td', { text: tr('right.' + right) }));
      c.ranks.forEach(function (r) {
        line.appendChild(Kit.el('td', {}, tick(r.rights[right], captain && r.id !== 'captain', function () {
          Kit.send('right', { rank: r.id, right: right, on: !r.rights[right] });
        })));
      });
      table.appendChild(line);
    });
    var caps = Kit.el('tr', {}, Kit.el('td', { text: tr('cap') }));
    c.ranks.forEach(function (r) {
      if (!captain || r.id === 'captain') { caps.appendChild(Kit.el('td', { text: r.cap || tr('no_cap') })); return; }
      var f = field('cap_' + r.id, r.cap || tr('no_cap'), 14);
      f.addEventListener('change', function () { Kit.send('cap', { rank: r.id, amount: f.value }); draft['cap_' + r.id] = ''; });
      caps.appendChild(Kit.el('td', {}, f));
    });
    table.appendChild(caps);
    if (can) {
      var names = Kit.el('tr', {}, Kit.el('td', { text: tr('rank_names') }));
      c.ranks.forEach(function (r) {
        var f = field('rn_' + r.id, rankName(r.id), 16);
        f.addEventListener('change', function () { Kit.send('rank_name', { rank: r.id, name: f.value }); draft['rn_' + r.id] = ''; });
        names.appendChild(Kit.el('td', {}, f));
      });
      table.appendChild(names);
    }
    v.appendChild(table);

    if (can) {
      v.appendChild(title('identity'));
      v.appendChild(line(field('newName', c.name, 24), field('newTag', c.tag, 5, 'short'), btn(tr('rename'), '', function () {
        Kit.send('rename', { name: draft.newName || c.name, tag: draft.newTag || c.tag }); draft.newName = draft.newTag = '';
      })));
      v.appendChild(pickers());
      v.appendChild(line(btn(tr('save_crest'), 'seve', function () { Kit.send('crest', pick); })));
    }
    v.appendChild(title('leave_title'));
    if (captain) {
      v.appendChild(line(field('dissolve', tr('dissolve_name'), 24), risky('dissolve', tr('dissolve'), function () {
        Kit.send('dissolve', { name: draft.dissolve || '' });
      })));
    } else {
      v.appendChild(line(risky('leave', tr('leave'), function () { Kit.send('leave'); })));
    }
  }

  // ---------------------------------------------------------------- page
  var VIEWS = { members: members, vault: vault, contract: contract, allies: allies, settings: settings };

  function banner() {
    var b = $('banner'), c = s.crew;
    clear(b);
    b.hidden = !c;
    if (!c) { return; }
    var draws = view === 'settings' && c.me.manage, shown = draws ? pick : c.crest;
    colors(b, shown);
    b.appendChild(big(shown, 132, draws));
    b.appendChild(Kit.el('div', { 'class': 'name', text: c.name }));
    b.appendChild(Kit.el('div', { 'class': 'tag', text: '[' + c.tag + ']   ' + c.size + ' / ' + c.max }));
    b.appendChild(Kit.el('div', { 'class': 'vault', text: c.vault }));
  }

  function render() {
    if (!s) { return; }
    var focus = document.activeElement && document.activeElement.getAttribute('data-f');
    var at = focus ? document.activeElement.selectionStart : 0;
    renderBookTabs($('tabs'), s);
    banner();
    var nav = $('views'), v = $('view'), top = v.scrollTop;
    clear(nav); clear(v);
    if (s.crew) {
      Object.keys(VIEWS).forEach(function (id) {
        var e = Kit.el('div', { 'class': 'v' + (id === view ? ' on' : ''), text: tr('view.' + id) });
        var waits = id === 'members' ? (s.crew.applications || []).length : id === 'allies' ? s.crew.allyRequests.length : 0;
        if (waits) { e.appendChild(Kit.el('span', { 'class': 'dot' })); }
        e.addEventListener('click', function () { view = id; sure = open = null; v.scrollTop = 0; $('msg').textContent = ''; render(); });
        nav.appendChild(e);
      });
      VIEWS[view](v);
    } else {
      alone(v);
    }
    v.scrollTop = top;
    if (focus) {
      var again = document.querySelector('[data-f="' + focus + '"]');
      if (again) { again.focus(); again.setSelectionRange(at, at); }
    }
  }

  Kit.onState(function (state) {
    if (!state || !state.colors) { return; }
    var was = s && s.crew ? s.crew.id : null, now = state.crew ? state.crew.id : null;
    s = state;
    if (was !== now) { draft = {}; view = 'members'; open = sure = null; }
    // le brouillon du blason suit le blason réel tant qu'il change côté serveur
    var real = state.crew ? JSON.stringify(state.crew.crest) : null;
    if (real && real !== crestOf) { pick = JSON.parse(real); crestOf = real; }
    if (state.message) {
      $('msg').textContent = Kit.t(state.message.key);
      $('msg').className = state.message.ok ? '' : 'bad';
    }
    render();
  });
})();
