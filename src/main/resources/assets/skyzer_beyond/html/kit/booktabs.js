/* Barre d'onglets du livre hub, commune à tous les écrans à onglets.
 * renderBookTabs(conteneur, état) lit état.bookTabs ({id, screen, labelKey}) et état.activeTab. */
(function () {
  'use strict';
  window.renderBookTabs = function (container, state) {
    while (container.firstChild) { container.removeChild(container.firstChild); }
    container.className = 'kit-tabs';
    ((state && state.bookTabs) || []).forEach(function (tab) {
      var label = tab.labelKey;
      var e = Kit.el('div', { 'class': 'tab' + (tab.id === state.activeTab ? ' on' : ''), text: Kit.t(label) });
      e.addEventListener('click', function () {
        if (tab.id !== state.activeTab) { Kit.send('kit:open', { screen: tab.screen }); }
      });
      container.appendChild(e);
    });
  };
})();
