/* Courrier : la boîte, la lettre choisie et son colis dans de vraies cases, en écrire une. */
(function () {
  'use strict';
  const { h, price, icon, kv, lab, gap, none, head, row, rows, chip, field, slots } = Frame, t = (k, ...a) => Kit.t('mail.ui.' + k, ...a);
  const KINDS = { message: 'minecraft/paper', order: 'minecraft/chest_minecart', delivery: 'minecraft/chest_minecart', terminal_lost: 'minecraft/ender_eye', reward: 'skyzer_beyond/sap_crystal', sale_notice: 'skyzer_beyond/coin_10', system: 'minecraft/bell' };
  const BAD = /full|refused|send_(?!sent)/;
  let asked = null;

  const image = (kind, size) => h('img', { class: 'ic ' + size, src: 'mod://skyzer_beyond/icon/' + (KINDS[kind] || KINDS.system), alt: '' });

  function box(s, ui, v) {
    const m = s.selected, line = m && s.mails.find(x => x.id === m.id), kind = line ? line.kind : 'system';
    v.tools = [s.loot ? chip(t('take_all'), () => Kit.send('take_all', {})) : null, s.old ? chip(t('delete_read'), () => Kit.send('delete_read', {}), { sure: true }) : null, Frame.pager(s.page, s.pages, p => Kit.send('list', { page: p }))];
    v.body = !s.mails.length ? none(t('empty'), t('empty_sub')) : h('div', { class: 'post' },
      h('div', { class: 'rows', key: 'p' + s.page }, s.mails.map(x => row({ key: x.id, icon: image(x.kind, 'm'), name: x.subject, sub: Frame.ago(x.minutes), due: !x.read, on: !!m && x.id === m.id, right: [x.items ? h('img', { class: 'ic', src: 'mod://skyzer_beyond/icon/minecraft/barrel', alt: '' }) : null, x.money ? h('i', { class: 'ec' }) : null], do: () => Kit.send('select', { id: x.id }) }))),
      m && m.body ? h('div', { class: 'panel txt', key: 't' + m.id, text: m.body }) : null);
    if (!m) { return; }
    v.cardKey = m.id;
    v.card = [head({ icon: image(kind, 'l'), title: m.subject, sub: [m.sender ? t('from', m.sender) : null, line ? Frame.ago(line.minutes) : null].filter(Boolean).join(', ') }),
      m.stacks ? [h('div', { class: 'line parcel' }, h('span', { class: 'lab0', text: t('parcel') }), h('span', { style: { flex: '1' } }), Frame.pager(m.itemPage, m.itemPages, p => Kit.send('items_page', { page: p }))), slots('mail_items', 9, 3)] : null];
    v.alts = [kind === 'message' && m.sender ? { label: t('reply'), do: () => { ui.f.to = m.sender; Frame.go('write'); } } : null, { label: t('delete'), bad: true, sure: true, off: !m.canDelete, tip: m.canDelete ? null : t('delete_tip'), do: () => Kit.send('delete', { id: m.id }) }];
    if (m.centsText) { v.go = { label: t('take'), note: price(m.centsText), do: () => Kit.send('take_cents', { id: m.id }) }; } else if (m.crewInvite) { v.go = { label: t('join_crew'), do: () => Kit.send('join_crew', { id: m.id }) }; }
  }

  function write(s, ui, v) {
    const to = (ui.f.to || '').trim(), text = ui.f.text || '';
    v.body = [lab(t('to')), field('to', { max: 16 }), lab(t('message')), field('text', { area: true, max: s.maxLength, cls: 'letter' })];
    v.card = [h('h3', { class: 'tt', text: to || t('to') }), gap(), kv(t('length'), text.length + ' / ' + s.maxLength)];
    v.go = { label: t('send'), off: !to || !text.trim(), do: () => Kit.send('send', { to: to, text: text }) };
  }

  Frame.page({
    name: 'book.tab.mail', art: 'mod://skyzer_beyond/pause/img/mail.webp', ui: { at: 'box' }, ready: s => !!(s && s.mails),
    state(s, ui) {
      if (s.message) { Frame.say(Kit.t(s.message.key), BAD.test(s.message.key)); if (/send_sent$/.test(s.message.key)) { ui.f.text = ''; } } else { Frame.say(''); }
      // toujours une lettre ouverte : la première non lue, sinon la première
      const next = s.selected || ui.at !== 'box' ? null : s.mails.find(m => !m.read) || s.mails[0];
      if (!next) { asked = null; } else if (asked !== next.id) { asked = next.id; Kit.send('select', { id: next.id }); }
    },
    view(s, ui) {
      const fresh = s.mails.filter(m => !m.read).length, at = ui.at === 'write' ? 'write' : 'box';
      const v = { at: at, bag: true, status: fresh ? t('unread', fresh) : s.count + ' / ' + s.capacity, ok: fresh > 0, title: t(at === 'write' ? 'write' : 'inbox'),
        nav: [{ id: 'box', label: t('inbox'), note: fresh || s.count || null, due: fresh > 0 }, { id: 'write', label: t('write') }] };
      (at === 'write' ? write : box)(s, ui, v);
      return v;
    }
  });
})();
