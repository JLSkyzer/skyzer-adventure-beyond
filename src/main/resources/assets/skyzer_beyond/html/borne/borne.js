/* Borne : retirer, déposer, virer, historique. Le serveur compte, la page ne fait qu'annoncer. */
(function () {
  'use strict';
  const { h, t, price, icon, kv, lab, gap, none, head, row, rows, chip, field, slots, pile, go } = Frame, T = 'economy.borne.';
  const ERR = /invalid_amount|not_representable|insufficient_funds|no_space|unknown_player|nothing_to_deposit/;

  /* 12,50 -> 1250 centimes ; null si ce n'est pas un montant. */
  function cents(text) {
    const m = /^(\d{1,12})(?:[.,](\d{1,2}))?$/.exec(String(text || '').replace(/[\s\u00a0\u202f]/g, ''));
    return m ? parseInt(m[1], 10) * 100 + parseInt(((m[2] || '') + '00').slice(0, 2), 10) : null;
  }
  const typed = c => String(Math.floor(c / 100)) + (c % 100 ? Frame.plain('.') + String(c % 100).padStart(2, '0') : '');
  /* Le plus petit nombre de billets et de pièces ; le serveur fait foi. */
  function coins(s, amount) {
    const out = [];
    (s.coins || []).slice().sort((a, b) => b.cents - a.cents).forEach(c => { const n = Math.floor(amount / c.cents); if (n) { out.push(Object.assign({}, c.item, { count: n })); amount -= n * c.cents; } });
    return out;
  }

  function amountBody(s, ui) {
    const now = cents(ui.f.amount) || 0, set = c => { ui.f.amount = c ? typed(Math.max(0, c)) : ''; Frame.redraw(); };
    return [h('div', { class: 'amount' }, field('amount', { hint: '0', max: 20, cls: 'big' }), h('i', { class: 'ec' })),
      h('div', { class: 'grid', style: { '--n': 4 } }, [10, 100, 500, 1000].map(v => chip('+ ' + v, () => set(now + v * 100))), [10, 100].map(v => chip('− ' + v, () => set(now - v * 100), { off: now < v * 100 })),
        chip(t(T + 'clear'), () => set(0), { off: !now }), chip(t(T + 'all'), () => set(s.balance || 0), { off: !s.balance }))];
  }

  Frame.page({
    name: T + 'title', art: 'mod://skyzer_beyond/kit/art/borne.webp', obj: true, ui: { at: 'withdraw' },
    state(s, ui) {
      if (s.message) { Frame.say(t(s.message.key, ...(s.message.args || [])), ERR.test(s.message.key)); if (!ERR.test(s.message.key)) { ui.f.amount = ''; } }
    },
    view(s, ui) {
      const history = s.history || { page: 0, pages: 1, entries: [] }, now = cents(ui.f.amount), left = (s.balance || 0) - (now || 0);
      const v = {
        at: ui.at, status: t(T + 'status'), bag: true,
        nav: [{ id: 'withdraw', label: t(T + 'withdraw') }, { id: 'deposit', label: t(T + 'deposit') }, { id: 'transfer', label: t(T + 'tab_transfer') },
          { id: 'history', label: t(T + 'tab_history'), do: () => { ui.at = 'history'; Kit.send('history', { page: 0 }); } }, '-',
          { id: 'orders', label: t(T + 'open_orders'), do: () => Kit.send('open_orders', {}) }]
      };
      const balance = kv(t(T + 'balance'), price(s.balance || 0));
      if (ui.at === 'withdraw') {
        v.title = t(T + 'withdraw'); v.body = amountBody(s, ui);
        v.card = [h('h3', { class: 'tt', text: t(T + 'receive') }), gap(), pile(now ? coins(s, now) : [], { n: 9, least: 9 }), gap(), balance, now ? kv(t(T + 'left'), h('span', { class: left < 0 ? 'bad' : '' }, price(left))) : null];
        v.go = { label: t(T + 'withdraw'), note: now ? price(now) : null, off: !now || left < 0, do: () => Kit.send('withdraw', { amount: ui.f.amount }) };
      } else if (ui.at === 'deposit') {
        v.title = t(T + 'deposit');
        v.body = h('div', { class: 'none' }, h('div', { class: 'drop' }, slots('deposit', 1, 1)), h('div', { text: t(T + 'drop_here') }), h('small', { text: t(T + 'drop_tip') }));
        v.card = [h('h3', { class: 'tt', text: t(T + 'account') }), gap(), balance];
        v.go = { label: t(T + 'deposit_all'), do: () => Kit.send('deposit_all', {}) };
      } else if (ui.at === 'transfer') {
        const tax = now ? Math.floor(now * (s.taxBp || 0) / 10000) : 0, to = (ui.f.to || '').trim();
        v.title = t(T + 'tab_transfer'); v.body = [lab(t(T + 'player')), field('to', { max: 16 }), gap(), lab(t(T + 'amount')), amountBody(s, ui)];
        v.card = [h('h3', { class: 'tt', text: to || t(T + 'player') }), gap(), balance, s.taxBp ? kv(t(T + 'tax'), Frame.num(s.taxBp / 100) + ' %') : null,
          now ? kv(t(T + 'total'), price(now + tax)) : null, now ? kv(t(T + 'left'), h('span', { class: left - tax < 0 ? 'bad' : '' }, price(left - tax))) : null];
        v.go = { label: t(T + 'transfer'), note: now ? price(now) : null, off: !now || !to || left - tax < 0, sure: true, do: () => Kit.send('transfer', { to: to, amount: ui.f.amount }) };
      } else {
        v.title = t(T + 'tab_history');
        v.tools = Frame.pager(history.page, history.pages, p => Kit.send('history', { page: p }));
        v.body = history.entries.length ? rows(history.entries.map(e => row({ name: t(T + 'tx.' + e.type), sub: (e.counterpart ? e.counterpart + ', ' : '') + Frame.when(e.time), right: price((e.delta > 0 ? '+ ' : '') + e.deltaText.replace(/^-\s*/, '− ')) }))) : none(t(T + 'no_history'));
        v.card = [h('h3', { class: 'tt', text: t(T + 'account') }), gap(), balance];
      }
      return v;
    }
  });
})();
