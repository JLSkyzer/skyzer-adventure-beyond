/* Le wiki du site, en jeu : app.js, style.css, images et textes viennent du dossier wiki/ du dépôt à la construction. */
window.WikiGame = {
  root: 'mod://skyzer_beyond/wiki/',
  data: {},
  start: function (load) { Kit.onInit(function (a) { window.WikiGame.page = (a.init || {}).page || ''; load(/^fr/.test(a.lang || '') ? 'fr' : 'en'); }); },
  // Échap ferme la recherche si elle est ouverte, le wiki sinon : c'est le jeu qui reçoit la touche
  searching: function (on) { Kit.send('wiki.searching', { on: on }); }
};
Kit.onPatch(function (p) { if (p.closeSearch) { document.getElementById('search').close(); } });
document.getElementById('leave').addEventListener('click', function () { Kit.send('kit:close'); });
