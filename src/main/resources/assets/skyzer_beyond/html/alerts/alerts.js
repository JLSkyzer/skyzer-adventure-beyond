/* Alertes : les vingt dernières bulles et lignes, pour ce qu'on a manqué. Page sans serveur. */
(function () {
  'use strict';
  const { h, icon, none, row, rows } = Frame, t = (k, ...a) => Kit.t('web.alerts.' + k, ...a);
  setInterval(() => { if (Kit.state) { Frame.redraw(); } }, 30000);

  Frame.page({
    name: 'web.alerts.title', art: 'mod://skyzer_beyond/kit/art/observatoire.webp', ready: s => !!(s && s.alerts),
    view: s => ({ title: t('last'), body: s.alerts.length ? rows(s.alerts.map((a, i) => row({ key: a.at + '-' + i, cls: 'told', icon: a.item ? icon(a.item, 'm') : h('span', { class: 'ic m' }), name: a.title || a.text, sub: a.title ? a.text : null, right: Frame.ago((Date.now() - a.at) / 60000) }))) : none(t('none')) })
  });
})();
