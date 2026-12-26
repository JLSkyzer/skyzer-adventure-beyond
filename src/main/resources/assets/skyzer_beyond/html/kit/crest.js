/* Blason d'Équipage : dessiné en SVG à partir de {shape, pattern, primary, secondary} et de la palette envoyée par le
 * serveur. Rien ne vient d'un joueur, sauf des choix dans ces listes. */
(function () {
  'use strict';
  var NS = 'http' + '://www.w3.org/2000/svg';
  var SHAPES = {
    hexagon: 'M50 4 90 27 90 73 50 96 10 73 10 27Z',
    diamond: 'M50 3 95 50 50 97 5 50Z',
    shield: 'M10 8H90V52C90 76 70 90 50 97 30 90 10 76 10 52Z',
    circle: 'M50 5A45 45 0 1 1 49.9 5Z',
    tower: 'M12 6H28V18H42V6H58V18H72V6H88V94H12Z',
    star: 'M50 3 63 27 90 22 80 48 97 68 71 72 62 97 50 76 38 97 29 72 3 68 20 48 10 22 37 27Z'
  };
  var PATTERNS = {
    plain: '',
    chevron: 'M10 66 50 34 90 66V84L50 52 10 84Z',
    band: 'M-4 70 70 -4H98L-4 98Z',
    cross: 'M41 0H59V41H100V59H59V100H41V59H0V41H41Z',
    split: 'M50 0H100V100H50Z',
    gear: 'M44 20h12l2 9 7 3 8-5 8 8-5 8 3 7 9 2v12l-9 2-3 7 5 8-8 8-8-5-7 3-2 9H44l-2-9-7-3-8 5-8-8 5-8-3-7-9-2V52l9-2 3-7-5-8 8-8 8 5 7-3ZM50 45a12 12 0 1 0 .1 0Z',
    leaf: 'M50 16C78 34 80 62 52 82L52 48 48 48 48 82C20 62 22 34 50 16Z',
    comet: 'M66 22A13 13 0 1 1 53 41L16 84 34 47 24 50 46 27A13 13 0 0 1 66 22Z'
  };
  var seq = 0;

  function svg(tag, attrs) {
    var e = document.createElementNS(NS, tag);
    Object.keys(attrs).forEach(function (k) { e.setAttribute(k, attrs[k]); });
    return e;
  }

  Kit.CREST_SHAPES = Object.keys(SHAPES);

  Kit.crest = function (crest, colors, size) {
    var c = crest || {}, shape = SHAPES[c.shape] || SHAPES.hexagon, pattern = PATTERNS[c.pattern] || '';
    var one = colors[c.primary] || '#ff7a45', two = colors[c.secondary] || '#3ee6c4', id = 'crest' + (++seq);
    var root = svg('svg', { viewBox: '-4 -4 108 108', width: size, height: size, 'class': 'crest' });
    var clip = svg('clipPath', { id: id });
    clip.appendChild(svg('path', { d: shape }));
    root.appendChild(clip);
    root.appendChild(svg('path', { d: shape, fill: one }));
    if (pattern) { root.appendChild(svg('path', { d: pattern, fill: two, 'fill-rule': 'evenodd', 'clip-path': 'url(#' + id + ')' })); }
    root.appendChild(svg('path', { d: shape, fill: 'none', stroke: '#0b0f1a', 'stroke-width': 7 }));
    root.appendChild(svg('path', { d: shape, fill: 'none', stroke: two, 'stroke-width': 3 }));
    return root;
  };
})();
