/* Récompense de connexion : série, récompense du jour, frise du cycle. Le serveur décide de tout. */
(function () {
  'use strict';
  var deadline = 0;
  var stamp = null;
  var asked = false;

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function icon(entry) {
    if (entry.item) { return Kit.icon(entry.item); }
    return Kit.el('span', { 'class': 'coin', text: '⟡' });
  }

  function wait(state) {
    var box = document.getElementById('wait');
    clear(box);
    if (state.claimable) {
      if (state.broken) { box.textContent = Kit.t('daily.ui.broken'); }
      return;
    }
    var left = Math.max(0, deadline - Date.now());
    if (left === 0 && !asked) { asked = true; Kit.send('init', {}); }
    var minutes = Math.ceil(left / 60000);
    box.textContent = Kit.t('daily.ui.claimed', Kit.t('daily.ui.hours', Math.floor(minutes / 60), minutes % 60));
  }

  function today(state) {
    var box = document.getElementById('reward');
    clear(box);
    box.appendChild(Kit.el('span', { 'class': 'label', text: Kit.t('daily.ui.day', state.today + 1) }));
    (state.days[state.today] || []).forEach(function (entry) {
      box.appendChild(Kit.el('span', { 'class': 'entry' }, entry.item ? Kit.icon(entry.item) : null, Kit.el('span', { text: entry.text })));
    });
  }

  function days(state) {
    var box = document.getElementById('days');
    var at = box.scrollTop;
    clear(box);
    state.days.forEach(function (rewards, i) {
      var milestone = (i + 1) % state.tierLength === 0;
      var done = i < state.today || (i === state.today && state.claimedToday);
      var cell = Kit.el('div', { 'class': 'day' + (i === state.today ? ' now' : '') + (done ? ' done' : '')
        + (milestone ? ' milestone' : '') });
      cell.appendChild(Kit.el('span', { 'class': 'n', text: String(i + 1) }));
      rewards.forEach(function (entry) { cell.appendChild(icon(entry)); });
      var title = Kit.t('daily.ui.day', i + 1) + (milestone ? ' · ' + Kit.t('daily.ui.milestone') : '');
      cell.title = [title].concat(rewards.map(function (e) { return e.text; })).join('\n');
      box.appendChild(cell);
    });
    box.scrollTop = at;
  }

  function render(state) {
    if (!state || !state.days) { return; }
    renderBookTabs(document.getElementById('tabs'), state);
    if (stamp !== state.millisToReset) {
      stamp = state.millisToReset;
      deadline = Date.now() + state.millisToReset;
      asked = false;
    }
    document.getElementById('streak').textContent = Kit.t('daily.ui.streak', state.streak);
    document.getElementById('best').textContent = Kit.t('daily.ui.best', state.best);
    document.getElementById('claim').disabled = !state.claimable;
    today(state);
    wait(state);
    days(state);
  }

  document.getElementById('claim').addEventListener('click', function () {
    if (Kit.state && Kit.state.claimable) { Kit.send('claim', {}); }
  });
  Kit.onState(render);
  Kit.onInit(function (a) {
    if (a.init) { renderBookTabs(document.getElementById('tabs'), a.init); render(a.init); }
    Kit.send('init', {});
  });
  setInterval(function () { if (Kit.state && Kit.state.days) { wait(Kit.state); } }, 30000);
})();
