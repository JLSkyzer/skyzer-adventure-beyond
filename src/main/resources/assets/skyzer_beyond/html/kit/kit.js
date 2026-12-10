/* Kit de pages Skyzer (M0b, §14 bis). Objet global Kit.
 * Jeu -> page : Kit._init, Kit._state, Kit._patch, Kit._layout (appelés par le jeu via WebScript).
 * Page -> jeu : Kit.send(action, payload) -> {"a": action, "p": payload} validé par le jeu puis par le serveur.
 * Règles : texte inséré par textContent seulement (jamais innerHTML), aucune adresse externe, touches lues par keyCode. */
(function () {
  'use strict';

  var Kit = {
    state: null,
    init: null,
    i18n: {},
    lang: 'en_us',
    mock: []
  };

  var initFns = [], stateFns = [], patchFns = [], layoutFns = [];
  var lastLayout = null;

  Kit.onInit = function (fn) { initFns.push(fn); if (Kit.init) { fn(Kit.init); } };
  Kit.onState = function (fn) { stateFns.push(fn); if (Kit.state) { fn(Kit.state); } };
  Kit.onPatch = function (fn) { patchFns.push(fn); };
  Kit.onLayout = function (fn) { layoutFns.push(fn); if (lastLayout) { fn(lastLayout); } };

  // ---------------------------------------------------------------- JSON Merge Patch (RFC 7386)
  // Même algorithme que web.WebJsonMergePatch côté jeu : tableaux remplacés, null supprime la clé.
  function isObj(v) { return v !== null && typeof v === 'object' && !Array.isArray(v); }
  Kit._applyPatch = function (target, patch) {
    if (!isObj(patch)) { return patch; }
    var out = {};
    if (isObj(target)) {
      Object.keys(target).forEach(function (k) { out[k] = target[k]; });
    }
    Object.keys(patch).forEach(function (k) {
      if (patch[k] === null) { delete out[k]; } else { out[k] = Kit._applyPatch(out[k], patch[k]); }
    });
    return out;
  };

  // ---------------------------------------------------------------- jeu -> page
  Kit._init = function (a) {
    Kit.init = a;
    Kit.i18n = a.i18n || {};
    Kit.lang = a.lang || 'en_us';
    document.documentElement.setAttribute('lang', Kit.lang.split('_')[0]);
    Kit.i18nDom(document);
    initFns.forEach(function (fn) { fn(a); });
  };

  Kit._state = function (s) {
    Kit.state = s;
    stateFns.forEach(function (fn) { fn(s); });
  };

  Kit._patch = function (p) {
    Kit.state = Kit._applyPatch(Kit.state, p);
    if (patchFns.length === 0) {
      stateFns.forEach(function (fn) { fn(Kit.state); });
    } else {
      patchFns.forEach(function (fn) { fn(p, Kit.state); });
    }
  };

  Kit._layout = function (l) {
    lastLayout = l;
    Kit.u = (l.cell || 18) / 18;
    Kit.zones();
    Kit.place(l);
    layoutFns.forEach(function (fn) { fn(l); });
  };

  // ---------------------------------------------------------------- mise en page déclarative (écrans hybrides)
  // Toutes les valeurs sont en UNITÉS D'INTERFACE du jeu (jamais en pixels) : le Kit applique l'échelle (zoom = Kit.u).
  //   #panel                      : cadre du conteneur, placé sur le cadre du jeu
  //   data-at="x,y,w,h"           : position/taille dans le cadre (0 ou absent = automatique)
  //   data-anchor="idZone"        : colle l'élément à une zone de cases ; data-side = left|right|above|below (défaut right),
  //                                 data-gap = écart (défaut 4), data-w / data-h = taille (h défaut 18 pour left/right)
  //   data-font="n"               : corps du texte en unités
  //   data-kit="side"             : panneau latéral (à gauche du cadre s'il y a la place, sinon à droite, réduit au besoin)
  // La zone de cases est dessinée sur la cellule de 18 (l'origine d'une case est celle de son objet, 1 unité plus loin).
  // En jeu, le panneau latéral reste caché tant que le jeu n'a pas donné sa place (sinon il clignote en haut à gauche).
  if (typeof window.skyzerQuery === 'function') {
    document.querySelectorAll('[data-kit="side"]').forEach(function (e) { e.style.visibility = 'hidden'; });
  }
  Kit.place = function (l) {
    var u = Kit.u || 1, panel = document.getElementById('panel'), zones = {};
    (l.zones || []).forEach(function (z) { zones[z.id] = z; });
    if (panel && l.panel) {
      panel.style.left = l.panel.x + 'px'; panel.style.top = l.panel.y + 'px';
      panel.style.width = l.panel.w + 'px'; panel.style.height = l.panel.h + 'px';
    }
    function num(e, k, d) { var v = parseFloat(e.getAttribute(k)); return isNaN(v) ? d : v; }
    document.querySelectorAll('[data-at],[data-anchor]').forEach(function (e) {
      e.style.position = 'absolute'; e.style.zoom = u;
      var f = num(e, 'data-font', 0); if (f) { e.style.fontSize = f + 'px'; }
      var at = (e.getAttribute('data-at') || '').split(',').map(parseFloat);
      var x = at[0] || 0, y = at[1] || 0, w = at[2] || num(e, 'data-w', 0), h = at[3] || num(e, 'data-h', 0);
      var a = e.getAttribute('data-anchor');
      if (a && zones[a] && l.panel) {
        var z = zones[a], zx = (z.x - l.panel.x) / u, zy = (z.y - l.panel.y) / u, zw = z.w / u, zh = z.h / u;
        var gap = num(e, 'data-gap', 4), side = e.getAttribute('data-side') || 'right';
        if (side === 'left' || side === 'right') { h = h || 18; y = zy; x = side === 'left' ? zx - gap - w : zx + Math.min(zw, 18) + gap; }
        else { x = zx; y = side === 'above' ? zy - gap - h : zy + zh + gap; }
      }
      // les enfants en absolu partent de l'intérieur de la bordure du cadre : on retire cette bordure (px CSS -> unités)
      var bx = panel ? panel.clientLeft / u : 0, by = panel ? panel.clientTop / u : 0;
      e.style.left = (x - bx) + 'px'; e.style.top = (y - by) + 'px';
      if (w) { e.style.width = w + 'px'; }
      if (h) { e.style.height = h + 'px'; }
    });
    var side = document.querySelector('[data-kit="side"]');
    if (side && l.side) {
      var zm = l.side.zoom || 1;
      side.style.position = 'absolute'; side.style.zoom = zm; side.style.visibility = '';
      side.style.left = (l.side.x / zm) + 'px'; side.style.top = (l.side.y / zm) + 'px';
      // jamais plus bas que la fenêtre : au-delà, le contenu défile
      side.style.boxSizing = 'border-box'; side.style.overflow = 'hidden auto';
      side.style.maxHeight = (l.side.h / zm) + 'px';
    }
  };

  // ---------------------------------------------------------------- page -> jeu
  Kit.send = function (action, payload) {
    var msg = JSON.stringify({ a: action, p: payload || {} });
    if (location.hash === '#mock' || typeof window.skyzerQuery !== 'function') {
      Kit.mock.push(msg);
      if (window.console) { console.log('[mock] ' + msg); }
      return;
    }
    window.skyzerQuery({ request: msg, onSuccess: function () {}, onFailure: function () {} });
  };


  // Montants en centimes, même règle que Money.format côté serveur (fr : U+00A0 entre groupes et devant ⟡, virgule ;
  // sinon format en). Vecteurs de contrôle (voir MoneyTest) : 123450 fr -> "1 234,50 ⟡", 5 fr -> "0,05 ⟡",
  // 123450 en -> "1,234.50 ⟡", -1050 fr -> "-10,50 ⟡" (espaces = U+00A0).
  Kit.money = function (cents, lang) {
    var fr = String(lang || '').indexOf('fr') === 0, neg = cents < 0, abs = Math.abs(cents);
    var whole = String(Math.floor(abs / 100)), out = '', i, group = fr ? '\u00a0' : ',';
    for (i = 0; i < whole.length; i++) {
      if (i > 0 && (whole.length - i) % 3 === 0) { out += group; }
      out += whole.charAt(i);
    }
    var dec = String(abs % 100); if (dec.length < 2) { dec = '0' + dec; }
    return (neg ? '-' : '') + out + (fr ? ',' : '.') + dec + '\u00a0\u27e1';
  };

  // ---------------------------------------------------------------- traduction
  // %s et %n$s, comme les fichiers lang du jeu.
  Kit.t = function (key) {
    var args = Array.prototype.slice.call(arguments, 1);
    var full = key.indexOf('skyzer_beyond.') === 0 ? key : 'skyzer_beyond.' + key;
    var s = Object.prototype.hasOwnProperty.call(Kit.i18n, full) ? Kit.i18n[full] : full;
    var next = 0;
    return s.replace(/%(?:(\d+)\$)?s/g, function (m, n) {
      var i = n ? parseInt(n, 10) - 1 : next++;
      return i < args.length ? String(args[i]) : '';
    });
  };

  Kit.i18nDom = function (root) {
    root.querySelectorAll('[data-i18n]').forEach(function (e) { e.textContent = Kit.t(e.getAttribute('data-i18n')); });
    root.querySelectorAll('[data-i18n-placeholder]').forEach(function (e) {
      e.setAttribute('placeholder', Kit.t(e.getAttribute('data-i18n-placeholder')));
    });
  };

  // ---------------------------------------------------------------- DOM sans injection
  function safeUrl(v) { return /^(mod:|data:)/.test(v); }
  Kit.el = function (tag, attrs) {
    var e = document.createElement(tag);
    if (attrs) {
      Object.keys(attrs).forEach(function (k) {
        var v = attrs[k];
        if (k.indexOf('on') === 0) { return; }                 // jamais de gestionnaire en attribut
        if ((k === 'href' || k === 'src') && !safeUrl(String(v))) { return; }
        if (k === 'class') { e.className = v; } else if (k === 'text') { e.textContent = v; } else { e.setAttribute(k, v); }
      });
    }
    for (var i = 2; i < arguments.length; i++) {
      var c = arguments[i];
      if (c === null || c === undefined) { continue; }
      e.appendChild(typeof c === 'string' ? document.createTextNode(c) : c);
    }
    return e;
  };

  Kit.icon = function (item) {
    var img = Kit.el('img', { 'class': 'kit-icon', src: item.icon, alt: item.name || '' });
    if (item.name) { img.title = item.name; }
    return img;
  };

  // Les touches se lisent par keyCode : e.key ne suit pas le clavier AZERTY dans Chromium hors écran (note BDC).
  Kit.key = function (e) { return e.keyCode; };

  // Zones de cases (écrans hybrides) : une .kit-zone[data-zone] par zone du Kit._layout, en pixels CSS = unités d'interface.
  Kit.zones = function () {
    if (!lastLayout) { return; }
    var seen = {};
    (lastLayout.zones || []).forEach(function (z) {
      seen[z.id] = true;
      var e = document.querySelector('.kit-zone[data-zone="' + z.id.replace(/[^a-z0-9_]/g, '') + '"]');
      if (!e) {
        e = Kit.el('div', { 'class': 'kit-zone', 'data-zone': z.id.replace(/[^a-z0-9_]/g, '') });
        document.body.appendChild(e);
      }
      e.style.left = z.x + 'px'; e.style.top = z.y + 'px'; e.style.width = z.w + 'px'; e.style.height = z.h + 'px';
      var c = (lastLayout.cell || 18) + 'px ' + (lastLayout.cell || 18) + 'px';
      e.style.backgroundSize = c + ', ' + c + ', auto';
    });
    document.querySelectorAll('.kit-zone').forEach(function (e) {
      if (!seen[e.getAttribute('data-zone')]) { e.remove(); }
    });
  };

  // ---------------------------------------------------------------- garde-fous du navigateur
  document.addEventListener('contextmenu', function (e) { e.preventDefault(); });
  window.open = function () { return null; };
  document.addEventListener('click', function (e) {
    var a = e.target.closest ? e.target.closest('a') : null;
    if (a && !safeUrl(a.getAttribute('href') || '')) { e.preventDefault(); }
  });

  function isField(t) { return t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable); }
  document.addEventListener('focusin', function (e) { if (isField(e.target)) { Kit.send('kit:focus', { on: true }); } });
  document.addEventListener('focusout', function (e) { if (isField(e.target)) { Kit.send('kit:focus', { on: false }); } });

  window.Kit = Kit;
  document.addEventListener('DOMContentLoaded', function () { Kit.send('kit:ready', {}); });
})();
