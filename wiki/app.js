/* Moteur du wiki : routes par ancre (#/<article>), langue FR/EN (data/<langue>.json), blocs décrits en JSON.
   Tout texte est inséré par textContent : aucune injection possible depuis les données. */
(function () {
  'use strict';
  var main = document.getElementById('main'), side = document.getElementById('side');
  var D = null, lang = (localStorage.getItem('lang') || (navigator.language || 'fr').slice(0, 2)) === 'en' ? 'en' : 'fr';

  function el(t, c, x) { var e = document.createElement(t); if (c) e.className = c; if (x != null) e.textContent = x; return e; }
  function add(p) { for (var i = 1; i < arguments.length; i++) { if (arguments[i]) p.appendChild(arguments[i]); } return p; }
  function safe(u) { return /^(media\/|#|https:\/\/github\.com\/JLSkyzer\/)/.test(u) ? u : '#'; }

  var B = {
    hero: function (b) {
      var f = el('figure', 'hero');
      if (b.video) { var v = el('video'); v.controls = true; v.preload = 'metadata'; v.src = safe(b.video); f.appendChild(v); }
      else if (b.src) { var i = el('img'); i.src = safe(b.src); i.alt = b.alt || ''; i.loading = 'lazy'; f.appendChild(i); }
      else { f.appendChild(el('div', 'todo', D.ui.shotTodo + (b.todo ? ' : ' + b.todo : ''))); }
      if (b.caption) { f.appendChild(el('figcaption', '', b.caption)); }
      return f;
    },
    steps: function (b) {
      var o = el('ol', 'steps');
      b.items.forEach(function (s) {
        var li = el('li', s.you ? 'you' : '');
        var d = el('div'); d.appendChild(el('b', '', s.t)); if (s.d) { d.appendChild(el('span', '', s.d)); }
        li.appendChild(d); o.appendChild(li);
      });
      return o;
    },
    states: function (b) {
      var g = el('div', 'states');
      b.items.forEach(function (s) { var c = el('div', 'state ' + (s.kind || '')); add(c, el('h3', '', s.t), el('p', '', s.d)); g.appendChild(c); });
      return g;
    },
    numbers: function (b) {
      var g = el('div', 'nums');
      b.items.forEach(function (n) { var c = el('div', 'num'); add(c, el('b', '', n.v), el('span', '', n.l)); g.appendChild(c); });
      return g;
    },
    problems: function (b) {
      var s = el('section'); s.appendChild(el('h2', '', D.ui.stuck));
      b.items.forEach(function (p) { var d = el('div', 'problem'); add(d, el('div', 'msg', p.msg), el('p', '', p.cause)); s.appendChild(d); });
      return s;
    },
    table: function (b) {
      var w = el('div', 'tablewrap'), t = el('table'), h = el('tr');
      (b.head || []).forEach(function (c) { h.appendChild(el('th', '', c)); });
      t.appendChild(el('thead')).appendChild(h);
      var body = el('tbody');
      (b.rows || []).forEach(function (r) {
        var tr = el('tr');
        r.forEach(function (c, i) { tr.appendChild(el('td', i === 0 ? 'k' : '', c)); });
        body.appendChild(tr);
      });
      t.appendChild(body); w.appendChild(t);
      return w;
    },
    text: function (b) { return el('p', '', b.t); },
    h2: function (b) { return el('h2', '', b.t); },
    planned: function (b) {
      var g = el('div', 'planned');
      b.items.forEach(function (p) { var d = el('div'); add(d, el('b', '', p.t), el('span', '', p.d)); g.appendChild(d); });
      return g;
    }
  };

  function statusChip(s) { return el('span', 'chip s-' + s, D.ui.status[s]); }

  function article(a) {
    var f = document.createDocumentFragment();
    f.appendChild(el('h1', '', a.title));
    f.appendChild(el('p', 'lead', a.lead));
    var ch = el('div', 'chips'); ch.appendChild(statusChip(a.status));
    (a.chips || []).forEach(function (c) { ch.appendChild(el('span', 'chip', c)); });
    f.appendChild(ch);
    (a.blocks || []).forEach(function (b) { if (B[b.k]) { f.appendChild(B[b.k](b)); } });
    if (a.staff) { var d = el('details', 'staff'); add(d, el('summary', '', D.ui.staff), el('p', '', a.staff)); f.appendChild(d); }
    var i = D.articles.indexOf(a), nx = D.articles[i + 1];
    if (nx) { var n = el('a', 'next', D.ui.next + ' : ' + nx.title + ' →'); n.href = '#/' + nx.id; f.appendChild(n); }
    return f;
  }

  function home() {
    var f = document.createDocumentFragment();
    f.appendChild(el('h1', '', D.home.title)); f.appendChild(el('p', 'lead', D.home.lead));
    f.appendChild(el('h2', '', D.home.want));
    var g = el('div', 'cards');
    D.articles.forEach(function (a) {
      var c = el('a', 'card'); c.href = '#/' + a.id;
      add(c, el('h3', '', a.title), el('p', '', a.lead), statusChip(a.status)); g.appendChild(c);
    });
    f.appendChild(g);
    return f;
  }

  function render() {
    var id = (location.hash.replace(/^#\/?/, '') || '');
    var a = D.articles.filter(function (x) { return x.id === id; })[0];
    main.textContent = '';
    main.appendChild(a ? article(a) : home());
    document.title = (a ? a.title + ' · ' : '') + D.ui.site;
    side.querySelectorAll('a').forEach(function (l) { l.classList.toggle('on', l.getAttribute('href') === '#/' + id); });
    side.classList.remove('open'); document.getElementById('menu').setAttribute('aria-expanded', 'false');
    window.scrollTo(0, 0); main.focus({ preventScroll: true });
  }

  function nav() {
    side.textContent = '';
    var h = el('a', '', D.ui.home); h.href = '#/'; side.appendChild(h);
    var group = null;
    D.articles.forEach(function (a) {
      if (a.group !== group) { group = a.group; side.appendChild(el('h4', '', group)); }
      var l = el('a'); l.href = '#/' + a.id; l.appendChild(el('span', '', a.title)); side.appendChild(l);
    });
  }

  function load(l) {
    fetch('data/' + l + '.json').then(function (r) { return r.json(); }).then(function (d) {
      D = d; lang = l; localStorage.setItem('lang', l);
      document.documentElement.lang = l;
      document.querySelectorAll('[data-lang]').forEach(function (b) { b.setAttribute('aria-pressed', String(b.dataset.lang === l)); });
      document.querySelector('.skip').textContent = D.ui.skip;
      document.getElementById('foot').textContent = D.ui.foot;
      nav(); render();
    });
  }

  document.querySelectorAll('[data-lang]').forEach(function (b) { b.addEventListener('click', function () { load(b.dataset.lang); }); });
  document.getElementById('menu').addEventListener('click', function () {
    var o = side.classList.toggle('open'); this.setAttribute('aria-expanded', String(o));
  });
  window.addEventListener('hashchange', function () { if (D) { render(); } });
  load(lang);
})();
