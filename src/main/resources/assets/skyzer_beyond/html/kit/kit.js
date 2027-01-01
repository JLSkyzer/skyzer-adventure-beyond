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

  /* « _keep » : les clés que le serveur ne renvoie pas et que la page garde telles quelles. */
  Kit._state = function (s) {
    if (isObj(s) && s._keep) {
      s._keep.forEach(function (k) { if (!(k in s) && Kit.state && k in Kit.state) { s[k] = Kit.state[k]; } });
      delete s._keep;
    }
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
    layoutFns.forEach(function (fn) { fn(l); });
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

  // Les touches se lisent par keyCode : e.key ne suit pas le clavier AZERTY dans Chromium hors écran (note BDC).
  Kit.key = function (e) { return e.keyCode; };

  // ---------------------------------------------------------------- garde-fous du navigateur
  document.addEventListener('contextmenu', function (e) { e.preventDefault(); });
  window.open = function () { return null; };
  document.addEventListener('click', function (e) {
    var a = e.target.closest ? e.target.closest('a') : null;
    if (a && !safeUrl(a.getAttribute('href') || '')) { e.preventDefault(); }
  });

  // ---------------------------------------------------------------- gestes que MCEF ne transmet pas encore
  // Maj et Alt pendant un clic, double-clic : la page les reconstitue depuis le clavier et deux clics rapprochés.
  var held = {}, last = { at: 0, on: null, x: 0, y: 0 };
  ['keydown', 'keyup'].forEach(function (type) {
    addEventListener(type, function (e) { if (e.keyCode === 16) { held.shiftKey = type === 'keydown'; } else if (e.keyCode === 18) { held.altKey = type === 'keydown'; } }, true);
  });
  addEventListener('blur', function () { held = {}; });
  ['mousedown', 'mousemove', 'mouseup', 'click'].forEach(function (type) {
    addEventListener(type, function (e) {
      ['shiftKey', 'altKey'].forEach(function (k) { if (held[k] && !e[k]) { Object.defineProperty(e, k, { value: true }); } });
    }, true);
  });
  addEventListener('click', function (e) {
    var near = Math.abs(e.clientX - last.x) + Math.abs(e.clientY - last.y) < 6, twice = e.detail === 1 && near && e.timeStamp - last.at < 400;
    if (twice && document.contains(e.target)) { e.target.dispatchEvent(new MouseEvent('dblclick', { bubbles: true, clientX: e.clientX, clientY: e.clientY, shiftKey: e.shiftKey, altKey: e.altKey })); }
    last = { at: twice || e.detail !== 1 ? 0 : e.timeStamp, x: e.clientX, y: e.clientY };
  });

  // ---------------------------------------------------------------- panne : le journal du jeu la note, le cadre propose de réessayer
  Kit.failed = function (what) {
    Kit.send('kit:error', { msg: String(what && what.stack || what).slice(0, 600) });
    if (window.Frame && Frame.broken) { Frame.broken(); }
  };
  addEventListener('error', function (e) { if ((e.error || e.message) && !/ResizeObserver/.test(e.message)) { Kit.failed(e.error || e.message); } });
  addEventListener('unhandledrejection', function (e) { Kit.failed(e.reason); });

  function isField(t) { return t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable); }
  document.addEventListener('focusin', function (e) { if (isField(e.target)) { Kit.send('kit:focus', { on: true }); } });
  document.addEventListener('focusout', function (e) { if (isField(e.target)) { Kit.send('kit:focus', { on: false }); } });

  window.Kit = Kit;
  document.addEventListener('DOMContentLoaded', function () { Kit.send('kit:ready', { frame: !!window.Frame, later: !!Kit.later }); });
})();
