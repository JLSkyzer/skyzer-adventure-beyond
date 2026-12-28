/* Carte d'un Contrat et compte à rebours, communs à la page des Contrats et à la Plaque d'Ordre.
 * La page n'affiche et ne demande que ce que le serveur permet ; il revérifie tout. */
(function () {
  'use strict';
  var COLORS = { seve: '#14b8a6', engrenage: '#fb923c', etoiles: '#a855f7' };
  var received = 0, lastNotice = 0, noticeTimer = null;

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function button(label, cls, fn) {
    var b = Kit.el('button', { 'class': 'kit-btn small ' + cls, text: label });
    b.addEventListener('click', fn);
    return b;
  }

  function orderName(id) {
    var key = 'order.' + id;
    return Kit.t(key);
  }

  function card(state, c) {
    var box = Kit.el('div', { 'class': 'card' + (c.completed ? ' done' : '') });
    box.style.setProperty('--order', COLORS[c.order] || '#ff7a45');
    var line = Kit.el('div', { 'class': 'line' },
      c.icon ? Kit.icon(c.icon) : null,
      Kit.el('span', { 'class': 'name', text: c.label }));
    if (c.completed) {
      line.appendChild(Kit.el('span', { text: Kit.t('contracts.ui.done') }));
    } else {
      if (c.deliverable > 0) {
        line.appendChild(button(Kit.t('contracts.ui.deliver', c.deliverable), 'seve', function () {
          Kit.send('deliver', { contract: c.id });
        }));
      }
      if (c.canReroll) {
        var price = state.reroll ? state.reroll.price : 0;
        var label = price > 0 ? Kit.t('contracts.ui.reroll_paid', Kit.money(price, Kit.lang))
          : Kit.t('contracts.ui.reroll_free');
        line.appendChild(button(label, 'engrenage', function () { Kit.send('reroll', { contract: c.id }); }));
      }
    }
    box.appendChild(line);
    var difficulty = 'contracts.ui.difficulty.' + c.difficulty;
    var tags = [orderName(c.order), Kit.t(difficulty)];
    if (c.boss) { tags.push(Kit.t('contracts.ui.boss')); }
    if (c.category) { tags.push(c.category); }
    box.appendChild(Kit.el('div', { 'class': 'tags', text: tags.join(' · ') }));
    var fill = Kit.el('span');
    fill.style.width = Math.max(0, Math.min(100, c.progress * 100 / Math.max(1, c.required))) + '%';
    box.appendChild(Kit.el('div', { 'class': 'bar' }, fill));
    box.appendChild(Kit.el('div', { 'class': 'foot' },
      Kit.el('span', { 'class': 'rewards', text: (c.rewards || []).join(' · ') }),
      Kit.el('span', { 'class': 'num', text: c.progress + ' / ' + c.required })));
    if (!c.completed && (c.warehouse > 0 || c.coming > 0)) {
      var send = c.warehouse > 0 ? button(Kit.t('contracts.ui.warehouse', c.warehouse), 'warehouse', function () {
        Kit.send('warehouse', { contract: c.id });
      }) : Kit.el('span', { text: Kit.t('contracts.ui.warehouse.coming', c.coming) });
      send.style.marginTop = '7px';
      if (c.warehouse > 0) { send.style.borderColor = COLORS.etoiles; }
      box.appendChild(Kit.el('div', { 'class': 'line' }, send));
    }
    return box;
  }

  function list(parent, state, period) {
    var grid = Kit.el('div', { 'class': 'cards' });
    (state.order || []).forEach(function (id) {
      var c = (state.contracts || {})[id];
      if (c && c.period === period) { grid.appendChild(card(state, c)); }
    });
    if (!grid.firstChild) {
      parent.appendChild(Kit.el('div', { 'class': 'hint', text: Kit.t('contracts.ui.none') }));
    } else {
      parent.appendChild(grid);
    }
  }

  function remaining(ms) {
    var minutes = Math.max(0, Math.ceil(ms / 60000));
    var days = Math.floor(minutes / 1440), hours = Math.floor(minutes / 60) % 24;
    return days > 0 ? Kit.t('contracts.ui.duration_dh', days, hours)
      : Kit.t('contracts.ui.duration_hm', hours, minutes % 60);
  }

  /* Le temps restant se compte à partir de l'heure du serveur, pas de celle du poste. */
  function countdown(el, state) {
    if (!el || !state || !state.now) { return; }
    var elapsed = Date.now() - received;
    el.textContent = Kit.t('contracts.ui.reset_daily', remaining(state.dailyReset - state.now - elapsed)) + '\n'
      + Kit.t('contracts.ui.reset_weekly', remaining(state.weeklyReset - state.now - elapsed));
  }

  function notice(el, state) {
    var n = state.notice;
    if (!n || n.seq === lastNotice) { return; }
    lastNotice = n.seq;
    var key = n.key;
    el.textContent = Kit.t(key);
    el.classList.toggle('good', !!n.good);
    if (noticeTimer) { clearTimeout(noticeTimer); }
    noticeTimer = setTimeout(function () { el.textContent = ''; }, 5000);
  }

  window.Contracts = {
    colors: COLORS,
    clear: clear,
    button: button,
    orderName: orderName,
    list: list,
    countdown: countdown,
    notice: notice,
    stamp: function () { received = Date.now(); }
  };
})();
