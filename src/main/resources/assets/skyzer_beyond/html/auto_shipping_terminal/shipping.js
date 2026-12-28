/* Expédition automatique : quand faire partir ce que la machine a reçu. */
(function () {
  'use strict';
  const { h, kv, price, gap, row, rows } = Frame, t = (k, ...a) => Kit.t('messenger.auto.' + k, ...a);
  const MODES = { asap: 'feather', item_threshold: 'iron_ingot', total_threshold: 'chest' }, MODE = 'messenger.auto.mode.', TIP = 'messenger.auto.mode_tip.', me = 'auto_shipping_terminal';
  const pic = x => h('img', { class: 'ic m', src: 'mod://skyzer_beyond/icon/minecraft/' + x, alt: '' });

  Frame.page({
    name: 'messenger.auto.title_shipping', art: 'mod://skyzer_beyond/kit/art/auto_shipping_terminal.webp', obj: true, ui: { at: 'settings' }, ready: s => !!(s && Auto.draft),
    state(s, ui, patch) { if (!patch) { Auto.state(s); } },
    view(s, ui) {
      const d = Auto.draft, v = Object.assign(Auto.head(s), { at: ui.at, nav: [{ id: 'settings', label: t('mode_label') }, Term.nav(s.flights, t('tab_status'))] });
      if (ui.at !== 'settings') { Auto.service(s, v, me, 'buffer_ship'); return v; }
      v.title = t('mode_label');
      v.body = [rows(Object.keys(MODES).map(m => row({ key: m, icon: pic(MODES[m]), name: Kit.t(MODE + m), sub: Kit.t(TIP + m), on: m === d.mode, do: () => Auto.set({ mode: m }) }))), d.mode === 'asap' ? null : h('div', { class: 'level' }, Auto.threshold())];
      v.card = [Auto.ends(me, 'inputFace', 'face_in'), s.lastSale > 0 ? [gap(), kv(t('sold_last'), price(s.lastSale))] : null];
      v.go = Auto.save(s, x => ({ mode: x.mode, inputFace: x.inputFace }));
      return v;
    }
  });
})();
