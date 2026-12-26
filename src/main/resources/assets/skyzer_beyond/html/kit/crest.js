/* Blason d'Équipage : une image peinte par le mod à partir de {shape, pattern, primary, secondary}, et le choix d'une
 * couleur libre. Rien ne vient d'un joueur, sauf des noms de la liste du serveur et deux codes couleur. */
(function () {
  'use strict';
  var HEX = /^#[0-9a-f]{6}$/i;

  function src(c, size) {
    return 'mod://skyzer_beyond/crest/' + c.shape + '.' + c.pattern + '.' + c.primary.slice(1).toLowerCase() + '.'
      + c.secondary.slice(1).toLowerCase() + '.' + (size > 48 ? 256 : 128) + '.png';
  }

  Kit.crest = function (crest, size) {
    return Kit.el('img', { 'class': 'crest', width: size, height: size, src: src(crest, size), alt: '' });
  };

  /* Change l'image d'un blason déjà affiché sans clignotement : la nouvelle n'arrive qu'une fois peinte, et seule la
   * dernière demandée compte. */
  Kit.crestSet = function (img, crest) {
    img.setAttribute('data-want', src(crest, img.width));
    if (!img.getAttribute('data-busy')) { load(img); }
  };
  function load(img) {
    var url = img.getAttribute('data-want'), next = new Image();
    img.setAttribute('data-busy', '1');
    next.onload = next.onerror = function () {
      img.src = url;
      if (img.getAttribute('data-want') !== url) { load(img); } else { img.removeAttribute('data-busy'); }
    };
    next.src = url;
  }

  function toHsv(hex) {
    var n = parseInt(hex.slice(1), 16), r = (n >> 16) / 255, g = (n >> 8 & 255) / 255, b = (n & 255) / 255;
    var max = Math.max(r, g, b), d = max - Math.min(r, g, b), h = 0;
    if (d) { h = max === r ? (g - b) / d % 6 : max === g ? (b - r) / d + 2 : (r - g) / d + 4; }
    return { h: (h * 60 + 360) % 360, s: max ? d / max : 0, v: max };
  }
  function toHex(c) {
    function f(n) { var k = (n + c.h / 60) % 6; return Math.round(255 * (c.v - c.v * c.s * Math.max(0, Math.min(k, 4 - k, 1)))); }
    return '#' + ((1 << 24) + (f(5) << 16) + (f(3) << 8) + f(1)).toString(16).slice(1);
  }

  /* Texte de cette couleur sur fond sombre : éclaircie juste assez (même règle que Crest.readable). */
  Kit.readable = function (hex) {
    var n = parseInt(hex.slice(1), 16), c = [n >> 16, n >> 8 & 255, n & 255];
    var luma = (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255;
    if (luma >= 0.5) { return hex; }
    var t = (0.5 - luma) / (1 - luma);
    return 'rgb(' + c.map(function (v) { return Math.ceil(v + (255 - v) * t); }).join(',') + ')';
  };

  /* Carré clarté et vivacité, bande des teintes, code, palette. onLive pendant le geste, onDone à la fin.
   * Le champ <input type=color> n'existe pas ici : sa fenêtre système ne s'ouvre pas dans le jeu. */
  Kit.colorPicker = function (value, palette, onLive, onDone) {
    var c = toHsv(value);
    var dot = Kit.el('i', {}), sq = Kit.el('div', { 'class': 'cp-sq' }, dot);
    var bar = Kit.el('i', {}), hue = Kit.el('div', { 'class': 'cp-hue' }, bar);
    var chip = Kit.el('div', { 'class': 'cp-chip' });
    var code = Kit.el('input', { 'class': 'kit-input cp-code', maxlength: 7, spellcheck: 'false', 'aria-label': Kit.t('web.kit.color_hex') });
    var sw = Kit.el('div', { 'class': 'cp-palette' });

    function paint(typing) {
      var hex = toHex(c);
      sq.style.backgroundColor = 'hsl(' + c.h + ',100%,50%)';
      dot.style.left = c.s * 100 + '%'; dot.style.top = (1 - c.v) * 100 + '%'; dot.style.background = hex;
      bar.style.left = c.h / 360 * 100 + '%';
      chip.style.background = hex;
      if (!typing) { code.value = hex; }
      [].forEach.call(sw.children, function (e) { e.className = 'cp-s' + (e.getAttribute('data-c') === hex ? ' on' : ''); });
      return hex;
    }
    function drag(el, move) {
      el.addEventListener('mousedown', function (e) {
        function at(ev) {
          var r = el.getBoundingClientRect();
          move(Math.max(0, Math.min(1, (ev.clientX - r.left) / r.width)), Math.max(0, Math.min(1, (ev.clientY - r.top) / r.height)));
          onLive(paint());
        }
        function up() {
          document.removeEventListener('mousemove', at);
          document.removeEventListener('mouseup', up);
          onDone(toHex(c));
        }
        e.preventDefault();
        document.addEventListener('mousemove', at);
        document.addEventListener('mouseup', up);
        at(e);
      });
    }
    drag(sq, function (x, y) { c.s = x; c.v = 1 - y; });
    drag(hue, function (x) { c.h = x * 359.99; });
    code.addEventListener('input', function () {
      var v = code.value.charAt(0) === '#' ? code.value : '#' + code.value;
      if (HEX.test(v)) { c = toHsv(v); onLive(paint(true)); }
    });
    code.addEventListener('change', function () { onDone(paint()); });
    palette.forEach(function (p) {
      var e = Kit.el('div', { 'data-c': p, style: 'background:' + p });
      e.addEventListener('click', function () { c = toHsv(p); paint(); onDone(p); });
      sw.appendChild(e);
    });
    paint();
    return Kit.el('div', { 'class': 'cp' }, Kit.el('div', { 'class': 'cp-main' }, sq, hue),
      Kit.el('div', { 'class': 'cp-side' }, Kit.el('div', { 'class': 'cp-line' }, chip, code), sw));
  };
})();
