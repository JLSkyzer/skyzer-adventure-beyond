/* Connexion : la récompense du jour et le mois devant soi. Le serveur décide de tout. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, head, row, rows } = Frame, t = (k, ...a) => Kit.t('daily.ui.' + k, ...a);
  const COINS = [[5000, 'coin_50'], [1000, 'coin_10'], [500, 'coin_5'], [0, 'coin_1']];
  let deadline = 0, stamp = null, asked = false, waiting = false;

  const cents = text => parseInt(String(text).replace(/\D/g, ''), 10) || 0;
  const coin = e => ({ icon: 'mod://skyzer_beyond/icon/skyzer_beyond/' + COINS.find(c => cents(e.text) >= c[0])[1] });
  const look = e => e.item || (e.kind === 'eclats' ? coin(e) : null);
  const words = e => e.kind === 'eclats' ? price(e.text) : e.text;
  const money = day => (day || []).find(e => e.kind === 'eclats');
  const left = () => { const m = Math.ceil(Math.max(0, deadline - Date.now()) / 60000); return t('hours', Math.floor(m / 60), m % 60); };
  const days = n => t(n === 1 ? 'days_1' : 'days', n);
  const list = day => rows((day || []).map(e => row({ icon: icon(look(e)), name: words(e) })));

  function cell(s, day, i) {
    const last = (i + 1) % s.tierLength === 0, now = i === s.today, done = i < s.today || now && s.claimedToday, best = day.find(e => e.item) || day[0], m = money(day), url = best && look(best);
    return h('div', { class: 'tile day' + (last ? ' wk' : '') + (now ? ' now' : '') + (done ? ' past' : ''), key: i, tip: [t('day', i + 1) + (last ? ', ' + t('milestone').toLowerCase() : '')].concat(day.map(e => e.text)).join('\n') },
      h('span', { class: 'k', text: done ? '✓' : String(i + 1) }), h('img', { class: 'ic m', src: url ? url.icon : null, alt: '' }), m ? h('small', {}, price(m.text)) : null);
  }

  Frame.page({
    name: 'book.tab.daily', art: 'mod://skyzer_beyond/pause/img/daily.webp',
    ready: s => !!(s && s.days),
    state(s, ui, patch) {
      if (stamp !== s.millisToReset) { stamp = s.millisToReset; deadline = Date.now() + s.millisToReset; asked = false; }
      if (waiting && patch) { waiting = false; Frame.say(t(s.claimable ? 'refused' : 'received'), s.claimable); }
    },
    view(s) {
      const day = s.days[s.today] || [], step = s.tierLength || 7, next = Math.floor(s.today / step) * step + step - 1, ahead = next - s.today, m = money(day);
      return {
        status: s.streak ? t('streak_n', days(s.streak)) : t('streak_0'), title: t('month'), body: h('div', { class: 'grid', style: { '--n': 7 } }, s.days.map((d, i) => cell(s, d, i))),
        card: [head({ icon: icon(look(day.find(e => e.item) || day[0] || {}), 'l'), title: t('day', s.today + 1), sub: h('span', { class: s.claimable ? 'warm' : 'good', text: t(s.claimable ? 'today' : 'taken') }) }), list(day),
          ahead > 0 && s.days[next] ? [lab(t('ahead', days(ahead))), list(s.days[next])] : null, lab(t('streak_title')), kv(t('streak_now'), days(s.streak)), kv(t('record'), days(s.best))],
        say: s.claimable && s.broken ? { text: t('broken'), bad: true } : null,
        go: s.claimable ? { label: t('take'), note: m ? price(m.text) : null, do: () => { waiting = true; Kit.send('claim', {}); } } : { label: t('back_in', left()), off: true }
      };
    }
  });
  setInterval(() => {
    const s = Kit.state;
    if (!s || !s.days) { return; }
    if (!s.claimable && Date.now() >= deadline && !asked) { asked = true; Kit.send('init', {}); }
    Frame.redraw();
  }, 30000);
})();
