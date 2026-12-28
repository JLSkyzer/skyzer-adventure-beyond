/* Page d'essai interne : un tampon de vraies cases dans le cadre. */
(function () {
  'use strict';
  const { h, t, slots } = Frame;
  Frame.page({ name: 'web.webtest_hybrid.title', view: () => ({ title: t('web.webtest_hybrid.buffer'), bag: true, body: h('div', { class: 'flow' }, slots('buffer', 3, 3)) }) });
})();
