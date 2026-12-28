/* Moteur du wiki. Routes par ancre : #/ (accueil), #/t/<sujet>, #/<article>. Langue FR/EN (data/<langue>.json).
   Peu de texte à la fois : la première partie d'un article est ouverte, chaque titre (h2) suivant devient un
   volet replié, et les étapes longues gardent leur première phrase (le reste va dans un volet).
   Tout texte est inséré par textContent : aucune injection possible depuis les données.
   Le mod embarque ces mêmes fichiers (menu Échap) : window.WikiGame donne alors la langue, les données et la racine des
   images, et la route reste en mémoire (en jeu, l'adresse de la page ne change jamais). */
(function () {
  'use strict';
  var STEP_MAX = 130, TEXT_MAX = 240;
  var $ = function (id) { return document.getElementById(id); };
  var main = $('main'), dlg = $('search'), q = $('q'), hits = $('hits');
  var game = window.WikiGame || null, at = '';
  var D = null, lang = game ? 'en' : (localStorage.getItem('lang') || (navigator.language || 'fr').slice(0, 2)) === 'en' ? 'en' : 'fr';

  function el(t, c, x) { var e = document.createElement(t); if (c) e.className = c; if (x != null) e.textContent = x; return e; }
  function add(p) { for (var i = 1; i < arguments.length; i++) { if (arguments[i]) p.appendChild(arguments[i]); } return p; }
  function link(c, href) { var a = el('a', c); a.href = href; return a; }
  function safe(u) { return /^media\/[\w.-]+$/.test(u) ? u : ''; }
  function img(src, alt, now) { var i = el('img'); i.loading = now ? 'eager' : 'lazy'; i.decoding = 'async'; i.alt = alt || ''; i.src = (game ? game.root : '') + safe(src); return i; }
  function sentences(t) { return t.replace(/([.!?…][»”")]*)\s+(?=[A-ZÀ-Ý«“"\/])/g, '$1\n').split('\n'); }
  function fold(title, open) { var d = el('details', 'fold'); d.open = !!open; add(d, el('summary', '', title)); return d; }

  var B = {
    hero: function (b) {
      var f = el('figure', 'shot'), w = el('div', 'frame');
      if (b.src) { w.appendChild(img(b.src, b.alt, b.now)); }
      else { w.appendChild(el('div', 'todo', D.ui.shotTodo + (b.todo ? ' : ' + b.todo : ''))); }
      (b.marks || []).forEach(function (m, i) { var s = el('span', 'mark', String(i + 1)); s.style.left = m[0] + '%'; s.style.top = m[1] + '%'; w.appendChild(s); });
      return add(f, w, b.caption && el('figcaption', '', b.caption));
    },
    steps: function (b) {
      var box = el('div'), o = el('ol', 'steps'), more = [];
      b.items.forEach(function (s) {
        var d = s.d || '';
        if (d.length > STEP_MAX) {
          var p = sentences(d), short = p.shift();
          while (p.length && (short + ' ' + p[0]).length <= STEP_MAX) { short += ' ' + p.shift(); }
          if (p.join(' ').length > 50) { more.push([s.t, p.join(' ')]); d = short; }
        }
        o.appendChild(add(el('li'), add(el('div'), el('b', '', s.t), d && el('span', '', d))));
      });
      box.appendChild(o);
      if (more.length) {
        var f = fold(D.ui.details); f.className += ' small';
        more.forEach(function (m) { add(f, el('h3', '', m[0]), B.text({ t: m[1] })); });
        box.appendChild(f);
      }
      return box;
    },
    tiles: function (b) {
      var g = el('ul', 'tiles' + (b.small ? ' icons' : ''));
      b.items.forEach(function (t) { g.appendChild(add(el('li'), img(t.src), add(el('div'), el('b', '', t.t), el('span', '', t.d), t.s && el('small', '', t.s)))); });
      return g;
    },
    states: function (b) {
      var g = el('ul', 'states');
      b.items.forEach(function (s) { g.appendChild(add(el('li', s.kind || ''), el('b', '', s.t), el('span', '', s.d))); });
      return g;
    },
    numbers: function (b) {
      var g = el('dl', 'nums');
      b.items.forEach(function (n) { g.appendChild(add(el('div'), el('dt', '', n.v), el('dd', '', n.l))); });
      return g;
    },
    problems: function (b) {
      var s = fold(D.ui.stuck);
      b.items.forEach(function (p) { add(s, el('h3', 'msg', p.msg), el('p', '', p.cause)); });
      return s;
    },
    table: function (b) {
      var w = el('div', 'tablewrap'), t = el('table'), h = el('tr'), body = el('tbody');
      w.tabIndex = 0;
      (b.head || []).forEach(function (c) { var th = el('th', '', c); th.scope = 'col'; h.appendChild(th); });
      (b.rows || []).forEach(function (r) { var tr = el('tr'); r.forEach(function (c) { tr.appendChild(el('td', '', c)); }); body.appendChild(tr); });
      return add(w, add(t, add(el('thead'), h), body));
    },
    text: function (b) {
      if (b.t.length <= TEXT_MAX) { return el('p', '', b.t); }
      var u = el('ul', 'lines'); sentences(b.t).forEach(function (s) { u.appendChild(el('li', '', s)); }); return u;
    }
  };

  function tile(href, title, short, cover) {
    return add(link('tile', href), cover && img(cover, '', true), add(el('div'), el('b', '', title), short && el('span', '', short)));
  }
  function of(topic) { return D.articles.filter(function (a) { return a.topic === topic; }); }
  function by(list, id) { return list.filter(function (x) { return x.id === id; })[0]; }

  function home() {
    var f = document.createDocumentFragment(), h = el('div', 'hello'), g = el('nav', 'topics');
    var s = el('button', 'field', D.ui.searchHint); s.type = 'button'; s.addEventListener('click', openSearch);
    add(h, img(D.home.cover, D.home.alt, true), add(el('div'), el('h1', '', D.home.title), s));
    D.topics.forEach(function (t) { if (t.cover) { g.appendChild(tile('#/t/' + t.id, t.title, '', t.cover)); } });
    return add(f, h, g);
  }

  function topic(t) {
    var f = el('div', 'page wide'), g = el('nav', t.cover ? 'topics list' : 'rows');
    of(t.id).forEach(function (a) { g.appendChild(tile('#/' + a.id, a.title, a.short, t.cover && a.cover)); });
    return add(f, back('#/', D.ui.home), el('h1', '', t.title), g);
  }

  function back(href, label) { var a = link('back', href); a.textContent = label; return a; }

  function article(a) {
    var f = el('article', 'page'), t = by(D.topics, a.topic), box = f, seen = false;
    add(f, back('#/t/' + t.id, t.title), el('h1', '', a.title), el('p', 'lead', a.lead));
    if (a.cover) { f.appendChild(B.hero({ now: true, src: a.cover, alt: a.caption, caption: a.caption })); }
    a.blocks.forEach(function (b, i) {
      if (b.k === 'h2') {
        if (i === 0) { f.appendChild(el('h2', '', b.t)); return; }
        box = fold(b.t, b.open); f.appendChild(box);
      } else if (b.k === 'problems') { f.appendChild(B.problems(b)); box = f; }
      else if (B[b.k]) { box.appendChild(B[b.k](b)); }
    });
    if (a.staff) { var d = fold(D.ui.staff); d.appendChild(B.text({ t: a.staff })); f.appendChild(d); }
    var l = of(a.topic), nx = l[l.indexOf(a) + 1];
    if (nx) { var n = tile('#/' + nx.id, nx.title, nx.short, nx.cover); n.className = 'next'; f.appendChild(el('h2', 'after', D.ui.next)); f.appendChild(n); }
    return f;
  }

  function go(href) { if (game) { at = href; render(); } else { location.hash = href; } }

  function render() {
    var p = (game ? at : location.hash).replace(/^#\/?/, ''), t = /^t\//.test(p) && by(D.topics, p.slice(2)), a = !t && by(D.articles, p);
    if (dlg.open) { dlg.close(); }
    main.textContent = '';
    main.appendChild(a ? article(a) : t ? topic(t) : home());
    document.title = (a || t ? (a || t).title + ' · ' : '') + D.ui.site;
    window.scrollTo(0, 0); main.focus({ preventScroll: true });
  }

  /* Recherche : accents et majuscules ignorés ; un mot du titre passe avant un mot du texte. */
  function plain(s) { return s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/’/g, "'").replace(/\u00a0/g, ' ').toLowerCase(); }
  function words(o) { return typeof o === 'string' ? o : o && typeof o === 'object' ? Object.keys(o).map(function (k) { return k === 'src' || k === 'k' ? '' : words(o[k]); }).join(' ') : ''; }
  function find() {
    var w = plain(q.value).split(/\s+/).filter(Boolean), r = [];
    hits.textContent = '';
    if (!w.length) { return; }
    D.articles.forEach(function (a) {
      var n = 0, all = w.every(function (x) {
        var s = (a._t.indexOf(x) >= 0 ? 100 : 0) + (a._l.indexOf(x) >= 0 ? 20 : 0) + Math.min(9, a._b.split(x).length - 1); n += s; return s;
      });
      if (all) { r.push([n - (a.topic === 'staff' ? 900 : 0), a]); }
    });
    r.sort(function (x, y) { return y[0] - x[0]; }).slice(0, 6).forEach(function (x) { hits.appendChild(tile('#/' + x[1].id, x[1].title, x[1].short, x[1].cover)); });
    if (!r.length) { hits.appendChild(el('p', '', D.ui.none)); }
  }
  function openSearch() { q.value = ''; hits.textContent = ''; dlg.showModal(); q.focus(); if (game) { game.searching(true); } }

  function load(l) {
    (game ? Promise.resolve(game.data[l]) : fetch('data/' + l + '.json').then(function (r) { return r.json(); })).then(function (d) {
      D = d; lang = l; if (!game) { localStorage.setItem('lang', l); } else if (game.page) { at = '#/' + game.page; game.page = ''; }
      document.documentElement.lang = l;
      D.articles.forEach(function (a) { a._t = plain(a.title); a._l = plain(a.short + ' ' + a.lead); a._b = plain(words(a.blocks) + ' ' + (a.staff || '')); });
      document.querySelectorAll('[data-lang]').forEach(function (b) { b.setAttribute('aria-pressed', String(b.dataset.lang === l)); });
      if (!game) { document.querySelector('.lang').setAttribute('aria-label', D.ui.lang); }
      document.querySelector('.skip').textContent = D.ui.skip;
      $('find').querySelector('span').textContent = D.ui.search;
      q.placeholder = D.ui.searchHint; q.setAttribute('aria-label', D.ui.search); dlg.setAttribute('aria-label', D.ui.search);
      dlg.querySelector('button').textContent = D.ui.close;
      var s = link('', '#/t/staff'); s.textContent = D.ui.staff;
      $('foot').textContent = ''; add($('foot'), el('span', '', D.ui.foot), s);
      render();
    });
  }

  document.querySelectorAll('[data-lang]').forEach(function (b) { b.addEventListener('click', function () { load(b.dataset.lang); }); });
  document.querySelector('.skip').addEventListener('click', function (e) { e.preventDefault(); main.focus(); });
  $('find').addEventListener('click', openSearch);
  q.addEventListener('input', find);
  q.addEventListener('keydown', function (e) { if (e.key === 'Enter') { e.preventDefault(); var f = hits.querySelector('a'); if (f) { go(f.getAttribute('href')); dlg.close(); } } });
  dlg.addEventListener('click', function (e) { if (e.target === dlg || (e.target.closest && e.target.closest('a'))) { dlg.close(); } });
  window.addEventListener('hashchange', function () { if (D) { render(); } });
  if (game) {
    document.addEventListener('click', function (e) {
      var a = e.target.closest && e.target.closest('a[href^="#"]');
      if (a && !a.classList.contains('skip')) { e.preventDefault(); go(a.getAttribute('href')); }
    });
    dlg.addEventListener('close', function () { game.searching(false); });
    game.start(load);
  } else { load(lang); }
})();
