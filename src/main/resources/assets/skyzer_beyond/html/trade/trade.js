/* Échange entre deux joueurs : deux offres face à face. Toute modification annule les accords, le serveur compte. */
(function () {
  'use strict';
  const { h, t, price, face, kv, chip, chips, field, slots, gap } = Frame, T = 'exchange.trade.';
  let rev = null, until = 0, timer = 0;
  const left = () => Math.max(0, until - Date.now());
  const typed = c => String(Math.floor(c / 100)) + (c % 100 ? ',' + String(c % 100).padStart(2, '0') : '');
  const offer = (name, side, zone) => h('div', { class: 'panel offer' + (side.status === 'editing' ? '' : ' set') },
    h('div', { class: 'hd' }, face(side.avatar), h('span', { class: 'l', text: name })), slots(zone, 4, 3),
    h('div', { class: 'money' }, price(side.moneyText)), h('div', { class: side.status === 'editing' ? 'lab0' : 'good', text: t(T + 'status_' + side.status) }));

  /* Le compte à rebours du verrou se relit chaque quart de seconde. */
  function tick() { clearTimeout(timer); if (left()) { timer = setTimeout(tick, 250); } Frame.redraw(); }
  function step(s) {
    const me = s.me.status, other = s.partner.status, wait = Math.ceil(left() / 1000);
    if (wait) { return ['locked', true, wait]; }
    if (me === 'editing') { return ['ready', false]; }
    if (me === 'ready') { return other === 'editing' ? ['waiting', true] : ['confirm', false]; }
    return ['confirmed', true];
  }

  Frame.page({
    name: T + 'title', art: 'mod://skyzer_beyond/kit/art/taverne.webp', ready: s => !!(s && s.me && s.partner),
    state(s) { if (s.rev !== rev) { rev = s.rev; until = Date.now() + (s.lockMillis || 0); tick(); } },
    view(s, ui) {
      const put = amount => { Kit.send('set_money', { amount: amount }); ui.f.amount = ''; Frame.redraw(); }, money = s.me.money || 0, now = step(s);
      return {
        status: t(T + 'with', s.partnerName || ''), title: t(T + 'offers'), bag: true,
        body: h('div', { class: 'offers' }, offer(t(T + 'mine'), s.me, 'my_offer'), offer(s.partnerName || '', s.partner, 'their_offer')),
        card: [h('h3', { class: 'tt', text: t(T + 'my_money') }), gap(),
          h('div', { class: 'line' }, field('amount', { hint: typed(money), max: 20, enter: put }), chip(t(T + 'set'), () => put(ui.f.amount), { off: !ui.f.amount })),
          chips([10, 100, 1000].map(v => chip('+ ' + v, () => put(typed(money + v * 100)))), chip('0', () => put('0'), { off: !money })), gap(),
          kv(t(T + 'give'), price(s.me.moneyText)), kv(t(T + 'get'), price(s.partner.moneyText))],
        say: s.message ? { text: Kit.t(s.message.key), bad: true } : null,
        alts: [{ label: t(T + 'cancel'), bad: true, do: () => Kit.send('cancel', {}) }],
        go: { label: t(T + now[0], now[2]), off: now[1], do: () => Kit.send('validate', { rev: s.rev }) }
      };
    }
  });
})();
