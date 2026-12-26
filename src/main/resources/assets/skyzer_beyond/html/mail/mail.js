(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var last = null, writing = false;

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function mode(w) {
    writing = w;
    $('box').hidden = w;
    $('write').hidden = !w;
    $('mBox').classList.toggle('on', !w);
    $('mWrite').classList.toggle('on', w);
  }

  function row(m, selected) {
    var cls = 'mrow' + (m.read ? '' : ' unread') + (m.id === selected ? ' on' : '');
    var mark = (m.items ? '▣' : '') + (m.money ? '⟡' : '');
    var e = Kit.el('div', { 'class': cls },
      Kit.el('span', { 'class': 's', text: m.subject }),
      Kit.el('span', { 'class': 'a', text: mark }));
    e.addEventListener('click', function () { Kit.send('select', { id: m.id }); });
    return e;
  }

  Kit.onState(function (s) {
    if (!s || !s.mails) { return; }
    last = s;
    renderBookTabs($('tabs'), s);
    $('count').textContent = s.count + ' / ' + s.capacity;
    var list = $('list'), top = list.scrollTop, sel = s.selected;
    clear(list);
    if (!s.mails.length) { list.appendChild(Kit.el('div', { text: Kit.t('mail.ui.empty') })); }
    s.mails.forEach(function (m) { list.appendChild(row(m, sel && sel.id)); });
    list.scrollTop = top;
    $('pInfo').textContent = (s.page + 1) + ' / ' + s.pages;
    $('subject').textContent = sel ? sel.subject : '';
    $('sender').textContent = sel ? sel.sender : '';
    $('body').textContent = sel ? sel.body : '';
    $('money').hidden = !(sel && sel.centsText);
    if (sel && sel.centsText) { $('money').textContent = Kit.t('mail.ui.take_money', sel.centsText); }
    $('join').hidden = !(sel && sel.crewInvite);
    $('del').hidden = !(sel && sel.canDelete);
    $('items').style.visibility = sel && sel.itemPages > 1 ? 'visible' : 'hidden';
    $('iInfo').textContent = sel ? (sel.itemPage + 1) + ' / ' + sel.itemPages : '';
    $('text').setAttribute('maxlength', s.maxLength);
    $('msg').textContent = s.message ? Kit.t(s.message.key) : '';
    if (s.message && s.message.key === 'skyzer_beyond.mail.ui.msg.send_sent') { $('text').value = ''; }
  });

  $('iPrev').textContent = '‹'; $('iNext').textContent = '›';
  $('pPrev').textContent = '‹'; $('pNext').textContent = '›';
  $('mBox').addEventListener('click', function () { mode(false); });
  $('mWrite').addEventListener('click', function () { mode(true); });
  $('pPrev').addEventListener('click', function () { if (last) { Kit.send('list', { page: last.page - 1 }); } });
  $('pNext').addEventListener('click', function () { if (last) { Kit.send('list', { page: last.page + 1 }); } });
  function items(d) { if (last && last.selected) { Kit.send('items_page', { page: last.selected.itemPage + d }); } }
  $('iPrev').addEventListener('click', function () { items(-1); });
  $('iNext').addEventListener('click', function () { items(1); });
  $('money').addEventListener('click', function () { if (last && last.selected) { Kit.send('take_cents', { id: last.selected.id }); } });
  $('join').addEventListener('click', function () { if (last && last.selected) { Kit.send('join_crew', { id: last.selected.id }); } });
  $('del').addEventListener('click', function () { if (last && last.selected) { Kit.send('delete', { id: last.selected.id }); } });
  $('send').addEventListener('click', function () { Kit.send('send', { to: $('to').value, text: $('text').value }); });
  mode(writing);
})();
