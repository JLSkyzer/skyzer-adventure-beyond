/* Canevas des Chroniques, partagé par le livre et l'éditeur. window.createCanvas(svg, options) -> { set, recenter }.
 * Les positions des quêtes sont en cases ; une case vaut CELL pixels au zoom 1.
 * L'espace de noms SVG est lu sur l'élément <svg> de la page. */
(function () {
  'use strict';
  var CELL = 56, RADIUS = 20, GOLD = '#c9850a', GREY = '#484f58';

  window.createCanvas = function (svg, options) {
    var opt = options || {};
    var NS = svg.namespaceURI;
    var view = { x: 0, y: 0, k: 1 };
    var data = { quests: {}, order: [], links: [], selected: null, accent: '#1D9E75' };
    var drag = null;

    function el(tag, attrs, parent) {
      var e = document.createElementNS(NS, tag);
      Object.keys(attrs || {}).forEach(function (k) { e.setAttribute(k, attrs[k]); });
      if (parent) { parent.appendChild(e); }
      return e;
    }

    var world = el('g', {}, svg);
    var linkLayer = el('g', {}, world);
    var nodeLayer = el('g', {}, world);
    var ghost = el('line', { 'class': 'cv-ghost', visibility: 'hidden' }, world);

    function transform() {
      world.setAttribute('transform', 'translate(' + view.x + ',' + view.y + ') scale(' + view.k + ')');
    }

    function point(e) {
      var r = svg.getBoundingClientRect();
      return { sx: e.clientX - r.left, sy: e.clientY - r.top,
        wx: (e.clientX - r.left - view.x) / view.k, wy: (e.clientY - r.top - view.y) / view.k };
    }

    function polygon(n, radius, inner, turn) {
      var pts = [], total = inner ? n * 2 : n, i, a, rr;
      for (i = 0; i < total; i++) {
        a = -Math.PI / 2 + (turn || 0) + i * 2 * Math.PI / total;
        rr = inner && i % 2 ? inner : radius;
        pts.push((Math.cos(a) * rr).toFixed(1) + ',' + (Math.sin(a) * rr).toFixed(1));
      }
      return pts.join(' ');
    }

    function gear(r) {
      var pts = [], teeth = 8, i, a, rr;
      for (i = 0; i < teeth * 4; i++) {
        a = i * 2 * Math.PI / (teeth * 4);
        rr = (i % 4 < 2) ? r : r * 0.78;
        pts.push((Math.cos(a) * rr).toFixed(1) + ',' + (Math.sin(a) * rr).toFixed(1));
      }
      return pts.join(' ');
    }

    function shape(kind, r, parent) {
      if (kind === 'circle') { return el('circle', { r: r }, parent); }
      if (kind === 'diamond') { return el('polygon', { points: polygon(4, r * 1.2) }, parent); }
      if (kind === 'hexagon') { return el('polygon', { points: polygon(6, r * 1.12) }, parent); }
      if (kind === 'gear') { return el('polygon', { points: gear(r * 1.15) }, parent); }
      if (kind === 'star') { return el('polygon', { points: polygon(5, r * 1.35, r * 0.8) }, parent); }
      if (kind === 'triangle') { return el('polygon', { points: polygon(3, r * 1.4) }, parent); }
      return el('rect', { x: -r, y: -r, width: 2 * r, height: 2 * r, rx: 3 }, parent);
    }

    function progressOf(q) {
      var done = 0, all = 0;
      (q.objectives || []).forEach(function (o) {
        if (o.required) { all += 1; done += Math.min(1, (o.current || 0) / o.required); }
      });
      return all ? done / all : 0;
    }

    function colorOf(v, fallback) { return /^#[0-9a-fA-F]{6}$/.test(v || '') ? v : fallback; }

    function node(id, q) {
      var size = Math.max(0.5, Math.min(3, q.size || 1)), r = RADIUS * size, status = q.status || 'available';
      var g = el('g', { 'class': 'cv-node st-' + status + (q.claimable ? ' claimable' : '') + (data.selected === id ? ' sel' : ''),
        transform: 'translate(' + (q.x * CELL) + ',' + (q.y * CELL) + ')' }, nodeLayer);
      g.setAttribute('data-id', id);
      if (q.suggested) {
        el('circle', { 'class': 'cv-halo', r: r * 1.65, fill: 'none', stroke: data.accent }, g);
      }
      var body = shape(q.shape, r, g);
      body.setAttribute('class', 'cv-body');
      body.setAttribute('fill', colorOf(q.color, '#1D9E75'));
      body.setAttribute('stroke', colorOf(q.border || q.border_color, GOLD));
      var icon = (q.icon && q.icon.icon) || (q.iconStack && q.iconStack.icon);
      if (typeof icon === 'string' && /^(mod:|data:)/.test(icon)) {
        el('image', { href: icon, x: -r * 0.6, y: -r * 0.6, width: r * 1.2, height: r * 1.2 }, g);
      }
      if (status === 'in_progress') {
        var radius = r * 1.4, len = 2 * Math.PI * radius;
        el('circle', { 'class': 'cv-ring', r: radius, fill: 'none', 'stroke-dasharray': (len * progressOf(q)) + ' ' + len,
          transform: 'rotate(-90)' }, g);
      }
      if (status === 'complete' || status === 'cooldown') {
        el('polyline', { 'class': 'cv-check', points: (r * 0.25) + ',' + (r * 0.7) + ' ' + (r * 0.55) + ',' + (r) + ' '
          + (r * 1.05) + ',' + (r * 0.35), fill: 'none' }, g);
      }
      if (status === 'locked') {
        var lock = el('g', { 'class': 'cv-lock', transform: 'translate(' + (r * 0.7) + ',' + (r * 0.7) + ')' }, g);
        el('path', { d: 'M -3 0 v -3 a 3 3 0 0 1 6 0 v 3', fill: 'none' }, lock);
        el('rect', { x: -5, y: 0, width: 10, height: 8, rx: 1 }, lock);
      }
    }

    function render() {
      while (linkLayer.firstChild) { linkLayer.removeChild(linkLayer.firstChild); }
      while (nodeLayer.firstChild) { nodeLayer.removeChild(nodeLayer.firstChild); }
      (data.links || []).forEach(function (l) {
        var a = data.quests[l.from], b = data.quests[l.to];
        if (!a || !b) { return; }
        var line = el('line', { 'class': 'cv-link' + (l.any ? ' any' : ''), x1: a.x * CELL, y1: a.y * CELL, x2: b.x * CELL,
          y2: b.y * CELL, stroke: l.done ? GOLD : GREY }, linkLayer);
        if (opt.editable) {
          var hit = el('line', { 'class': 'cv-hit', x1: a.x * CELL, y1: a.y * CELL, x2: b.x * CELL, y2: b.y * CELL }, linkLayer);
          hit.addEventListener('contextmenu', function (e) {
            e.preventDefault();
            e.stopPropagation();
            if (opt.onUnlink) { opt.onUnlink(l.from, l.to); }
          });
          line.setAttribute('data-from', l.from);
        }
      });
      (data.order || []).forEach(function (id) { if (data.quests[id]) { node(id, data.quests[id]); } });
    }

    function nodeId(target) {
      while (target && target !== svg) {
        if (target.getAttribute && target.getAttribute('data-id')) { return target.getAttribute('data-id'); }
        target = target.parentNode;
      }
      return null;
    }

    function snap(v, free) { return free ? Math.round(v * 100) / 100 : Math.round(v * 2) / 2; }

    svg.addEventListener('mousedown', function (e) {
      if (e.button !== 0) { return; }
      var p = point(e), id = nodeId(e.target);
      if (id && opt.editable) {
        drag = { type: e.shiftKey ? 'link' : 'node', id: id, start: p, moved: false };
      } else if (id) {
        drag = { type: 'click', id: id, start: p, moved: false };
      } else {
        drag = { type: 'pan', start: p, ox: view.x, oy: view.y, moved: false };
      }
    });

    window.addEventListener('mousemove', function (e) {
      if (!drag) { return; }
      var p = point(e);
      if (Math.abs(p.sx - drag.start.sx) + Math.abs(p.sy - drag.start.sy) > 4) { drag.moved = true; }
      if (!drag.moved) { return; }
      if (drag.type === 'pan' || drag.type === 'click') {
        if (drag.type === 'click') { return; }
        view.x = drag.ox + p.sx - drag.start.sx;
        view.y = drag.oy + p.sy - drag.start.sy;
        transform();
      } else if (drag.type === 'node') {
        var q = data.quests[drag.id];
        q.x = snap(p.wx / CELL, e.altKey);
        q.y = snap(p.wy / CELL, e.altKey);
        render();
      } else {
        var s = data.quests[drag.id];
        ghost.setAttribute('x1', s.x * CELL);
        ghost.setAttribute('y1', s.y * CELL);
        ghost.setAttribute('x2', p.wx);
        ghost.setAttribute('y2', p.wy);
        ghost.setAttribute('visibility', 'visible');
      }
    });

    window.addEventListener('mouseup', function (e) {
      if (!drag) { return; }
      var d = drag;
      drag = null;
      ghost.setAttribute('visibility', 'hidden');
      if (d.type === 'node' && d.moved) {
        if (opt.onMove) { opt.onMove(d.id, data.quests[d.id].x, data.quests[d.id].y); }
      } else if (d.type === 'link' && d.moved) {
        var target = nodeId(e.target);
        if (target && target !== d.id && opt.onLink) { opt.onLink(d.id, target); }
      } else if (d.id && !d.moved) {
        data.selected = d.id;
        render();
        if (opt.onSelect) { opt.onSelect(d.id); }
      }
    });

    svg.addEventListener('contextmenu', function (e) {
      e.preventDefault();
      if (opt.editable && opt.onContext) {
        var p = point(e);
        opt.onContext({ id: nodeId(e.target), sx: p.sx, sy: p.sy, x: snap(p.wx / CELL), y: snap(p.wy / CELL) });
      }
    });

    svg.addEventListener('wheel', function (e) {
      e.preventDefault();
      var p = point(e);
      var k = Math.max(0.25, Math.min(4, view.k * (e.deltaY < 0 ? 1.15 : 1 / 1.15)));
      view.x = p.sx - p.wx * k;
      view.y = p.sy - p.wy * k;
      view.k = k;
      transform();
    }, { passive: false });

    function recenter() {
      var ids = Object.keys(data.quests), r = svg.getBoundingClientRect();
      var minX = 0, maxX = 0, minY = 0, maxY = 0;
      ids.forEach(function (id, i) {
        var q = data.quests[id];
        if (i === 0) { minX = maxX = q.x; minY = maxY = q.y; }
        minX = Math.min(minX, q.x); maxX = Math.max(maxX, q.x);
        minY = Math.min(minY, q.y); maxY = Math.max(maxY, q.y);
      });
      var w = (maxX - minX + 3) * CELL, h = (maxY - minY + 3) * CELL;
      view.k = Math.max(0.25, Math.min(1.25, Math.min(r.width / w, r.height / h) || 1));
      view.x = r.width / 2 - (minX + maxX) / 2 * CELL * view.k;
      view.y = r.height / 2 - (minY + maxY) / 2 * CELL * view.k;
      transform();
    }

    return {
      set: function (next) {
        Object.keys(next).forEach(function (k) { data[k] = next[k]; });
        render();
      },
      recenter: recenter
    };
  };
})();
