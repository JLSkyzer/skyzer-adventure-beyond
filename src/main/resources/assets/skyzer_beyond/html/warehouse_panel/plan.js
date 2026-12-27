// Plan de l'Entrepôt vu de dessus : rails, racks remplis selon leur contenu, Porteurs en direct, zones.
var Plan = (function () {
  'use strict';
  var RACK = '#33406a', FULL = '#fbbf24', RAIL = '#8fa3c4', BED = '#18233c', GRID = 'rgba(70, 100, 160, .13)', FOUND = '#ff7a45';
  var canvas, g, W = 0, H = 0, view = { x: 0, z: 0, s: 16 }, touched = false, fitted = '', floor = 0, drag = null, seen = {}, asked = false;
  var P = { colors: ['#38bdf8', '#34d399', '#e879f9', '#facc15', '#fb7185', '#a3e635', '#818cf8', '#2dd4bf'], families: ['#d08a5b', '#9aa6b8', '#5fcf73', '#f0807a', '#6aa8f7', '#3fd0bd', '#c58bfa', '#66738c'],
    state: null, robot: null, aisle: null, painting: false, onPaint: null, onPick: null, onAisle: null };

  function s() { return P.state || {}; }
  function map() { return s().map || { floors: [], rails: [], blocks: [] }; }
  function here(i) { return function (t) { return t[i] === floor; }; }
  P.floor = function (f) { if (f !== undefined && f !== floor) { floor = f; P.draw(); } return floor; };
  P.colorOf = function (id) {
    var i = (s().robots || []).map(function (r) { return r.id; }).indexOf(id);
    return P.colors[Math.max(0, i) % P.colors.length];
  };

  // Tout l'étage tient dans le cadre, tant qu'on n'a pas zoomé soi-même.
  function fit() {
    var all = map().rails.concat(map().blocks, s().racks || []);
    if (!all.length || !W) { return; }
    var x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
    all.forEach(function (t) { x0 = Math.min(x0, t[0]); x1 = Math.max(x1, t[0] + 1); z0 = Math.min(z0, t[1]); z1 = Math.max(z1, t[1] + 1); });
    var size = Math.min(W / (x1 - x0 + 2), H / (z1 - z0 + 2));
    view = { x: (x0 + x1) / 2, z: (z0 + z1) / 2, s: Math.max(3, Math.min(46, size)) };
  }

  function px(x) { return (x - view.x) * view.s + W / 2; }
  function pz(z) { return (z - view.z) * view.s + H / 2; }
  function box(x, z, m, c) { g.fillStyle = c; g.fillRect(px(x + m), pz(z + m), (1 - 2 * m) * view.s, (1 - 2 * m) * view.s); }
  function edge(x, z, m, c, w) { g.strokeStyle = c; g.lineWidth = w; g.strokeRect(px(x + m), pz(z + m), (1 - 2 * m) * view.s, (1 - 2 * m) * view.s); }
  var DIR = [[0, 1], [-1, 0], [0, -1], [1, 0]];                 // sud, ouest, nord, est

  function rails() {
    var at = {}, list = map().rails.filter(here(2)), dock = map().blocks.filter(here(2));
    list.concat(dock).forEach(function (t) { at[t[0] + ',' + t[1]] = true; });
    list.forEach(function (t) { box(t[0], t[1], 0, BED); });
    g.strokeStyle = RAIL; g.lineWidth = Math.max(1, view.s * .07);
    list.forEach(function (t) {
      var x = t[0] + .5, z = t[1] + .5, any = false;
      DIR.forEach(function (d) {
        if (!at[(t[0] + d[0]) + ',' + (t[1] + d[1])]) { return; }
        any = true;
        [-.22, .22].forEach(function (o) {
          g.beginPath();
          g.moveTo(px(x + d[1] * o), pz(z + d[0] * o)); g.lineTo(px(x + d[0] * .5 + d[1] * o), pz(z + d[1] * .5 + d[0] * o)); g.stroke();
        });
      });
      if (!any) { edge(t[0], t[1], .28, RAIL, 1); }
    });
    list.forEach(function (t) { if (t[3]) { sign(t, t[0] + .5, t[1] + .5); } });
  }

  // 1 pente, 2 monte-charge, 3 sens unique, 4 feu, 5 porte
  function sign(t, x, z) {
    var u = view.s, k = t[3];
    if (k === 2) { box(t[0], t[1], .16, '#26345c'); edge(t[0], t[1], .16, FULL, Math.max(1, u * .06)); }
    if (k === 5) { g.fillStyle = FULL; g.fillRect(px(x - .5), pz(z - .5), u, u * .1); g.fillRect(px(x - .5), pz(z + .4), u, u * .1); }
    if (k === 4) { [['#ef4444', -.2], ['#34d399', .2]].forEach(function (l) { g.fillStyle = l[0]; g.beginPath(); g.arc(px(x + l[1]), pz(z), u * .13, 0, 7); g.fill(); }); }
    if (k === 1 || k === 3) {
      var d = DIR[t[4]] || DIR[0]; g.fillStyle = k === 1 ? FULL : '#38bdf8'; g.beginPath();
      g.moveTo(px(x + d[0] * .32), pz(z + d[1] * .32)); g.lineTo(px(x - d[0] * .18 + d[1] * .3), pz(z - d[1] * .18 + d[0] * .3));
      g.lineTo(px(x - d[0] * .18 - d[1] * .3), pz(z - d[1] * .18 - d[0] * .3)); g.fill();
    }
  }

  function racks(now) {
    (s().racks || []).filter(here(2)).forEach(function (r) {
      box(r[0], r[1], .05, P.families[r[7]] || RACK);
      var h = r[5] ? r[4] / r[5] : 0, i = .18, w = 1 - 2 * i;
      g.fillStyle = '#131b31'; g.fillRect(px(r[0] + i), pz(r[1] + i), w * view.s, w * view.s);
      g.fillStyle = FULL; g.fillRect(px(r[0] + i), pz(r[1] + i + w * (1 - h)), w * view.s, w * h * view.s);
    });
    if (P.aisle !== null) { (s().racks || []).filter(here(2)).forEach(function (r) { if (r[6] === P.aisle) { edge(r[0], r[1], .02, '#fff', Math.max(1, view.s * .08)); } }); }
    (s().found || []).filter(here(2)).forEach(function (r) { edge(r[0], r[1], -.04, FOUND, Math.max(2, view.s * (.1 + .05 * Math.sin(now / 200)))); });
  }

  function zones() {
    var z = s().zones || {};
    (s().robots || []).forEach(function (r) {
      var mine = r.id === P.robot, cells = (z[r.id] || []).filter(here(2));
      if (!cells.length || (P.robot && !mine)) { return; }
      g.globalAlpha = mine ? .42 : .2;
      // la zone se lit sur les racks : ceux qui touchent ses rails prennent sa couleur
      var at = {};
      cells.forEach(function (c) { at[c[0] + ',' + c[1]] = true; box(c[0], c[1], 0, P.colorOf(r.id)); });
      (s().racks || []).filter(here(2)).forEach(function (k) {
        if (DIR.some(function (d) { return at[(k[0] + d[0]) + ',' + (k[1] + d[1])]; })) { box(k[0], k[1], 0, P.colorOf(r.id)); }
      });
      g.globalAlpha = 1;
    });
  }

  // 0 Hub, 1 Garage, 2 Importeur, 3 Exporteur, 4 Station, 5 Coupleur, 6 Terminal, 7 enregistrement : fond, trait, signe
  var DOUBLE = [[-.26, 0], [-.08, -.2], [-.08, -.07], [.08, -.07], [.08, -.2], [.26, 0], [.08, .2], [.08, .07], [-.08, .07], [-.08, .2]];
  var BOLT = [[.08, -.32], [-.2, .06], [-.02, .06], [-.08, .32], [.2, -.08], [.02, -.08]];
  function arrow(d) { return [[0, .3], [-.24, .02], [-.09, .02], [-.09, -.28], [.09, -.28], [.09, .02], [.24, .02]].map(function (p) { return [p[0], p[1] * d]; }); }
  var KIND = [['#123c44', '#3ee6c4', DOUBLE], ['#4b2c1c', '#fb923c', BOLT], ['#16345a', '#60a5fa', arrow(1)], ['#43204f', '#e879f9', arrow(-1)],
    ['#3a2a12', '#fbbf24', [[-.32, -.22], [.32, -.22], [.18, 0], [.1, 0], [.1, .16], [.24, .28], [-.24, .28], [-.1, .16], [-.1, 0], [-.18, 0]]],
    ['#2b1b3d', '#c084fc', [[-.3, -.1], [-.18, -.1], [-.18, -.3], [-.08, -.3], [-.08, -.1], [.08, -.1], [.08, -.3], [.18, -.3], [.18, -.1], [.3, -.1], [.2, .14], [.06, .2], [.06, .32], [-.06, .32], [-.06, .2], [-.2, .14]]],
    ['#0f3340', '#38bdf8', [[-.3, -.06], [-.12, -.06], [-.06, .06], [.06, .06], [.12, -.06], [.3, -.06], [.3, .28], [-.3, .28]]],
    ['#153a2c', '#34d399', [[-.05, .3], [-.05, .02], [-.26, -.2], [-.18, -.28], [0, -.1], [.18, -.28], [.26, -.2], [.05, .02], [.05, .3]]]];
  function block(t) {
    var k = KIND[t[3]] || KIND[0];
    box(t[0], t[1], .04, k[0]); edge(t[0], t[1], .04, k[1], Math.max(1, view.s * .07));
    if (view.s < 11) { return; }
    var x = px(t[0] + .5), z = pz(t[1] + .5), u = view.s; g.fillStyle = k[1]; g.beginPath();
    k[2].forEach(function (p) { g.lineTo(x + p[0] * u, z + p[1] * u); });
    g.fill();
  }

  // Entre deux envois du serveur (un quart de seconde), le Porteur glisse.
  function robots(now) {
    var moving = false;
    (s().robots || []).forEach(function (r) {
      var o = seen[r.id];
      if (!o) { o = seen[r.id] = { x: r.x, z: r.z, yaw: r.yaw, fx: r.x, fz: r.z, fy: r.yaw, at: now, key: '' }; }
      var key = r.x + ',' + r.z + ',' + r.yaw;
      if (key !== o.key) { o.key = key; o.fx = o.x; o.fz = o.z; o.fy = o.yaw; o.at = now; }
      var k = Math.min(1, (now - o.at) / 260), turn = ((r.yaw - o.fy + 540) % 360) - 180;
      if (Math.abs(r.x - o.fx) + Math.abs(r.z - o.fz) > 4) { k = 1; }
      o.x = o.fx + (r.x - o.fx) * k; o.z = o.fz + (r.z - o.fz) * k; o.yaw = o.fy + turn * k;
      moving = moving || k < 1;
      if (r.floor !== floor) { return; }
      var u = Math.max(view.s, 11), c = P.colorOf(r.id);
      g.save(); g.translate(px(o.x), pz(o.z)); g.rotate((o.yaw + 180) * Math.PI / 180);
      g.fillStyle = '#060a14'; g.fillRect(-u * .4, -u * .44, u * .8, u * .88);
      g.fillStyle = c; g.fillRect(-u * .33, -u * .37, u * .66, u * .74);
      g.fillStyle = '#060a14'; g.beginPath(); g.moveTo(0, -u * .27); g.lineTo(u * .2, u * .02); g.lineTo(-u * .2, u * .02); g.fill();
      if (r.load) { g.fillStyle = '#fff3c8'; g.fillRect(-u * .16, u * .1, u * .32, u * .18); }
      g.restore();
      if (r.id === P.robot || r.problem !== 'none') {
        g.strokeStyle = r.problem !== 'none' ? '#ef4444' : '#fff'; g.lineWidth = 2; g.beginPath(); g.arc(px(o.x), pz(o.z), u * .68, 0, 7); g.stroke();
      }
    });
    return moving;
  }

  function paint(now) {
    asked = false;
    if (!g || !W) { return; }
    g.clearRect(0, 0, W, H);
    if (view.s >= 8) {
      g.strokeStyle = GRID; g.lineWidth = 1; g.beginPath();
      for (var x = Math.ceil(view.x - W / 2 / view.s); px(x) < W; x++) { g.moveTo(px(x), 0); g.lineTo(px(x), H); }
      for (var z = Math.ceil(view.z - H / 2 / view.s); pz(z) < H; z++) { g.moveTo(0, pz(z)); g.lineTo(W, pz(z)); }
      g.stroke();
    }
    rails(); racks(now); zones(); map().blocks.filter(here(2)).forEach(block);
    var moving = robots(now);
    if (drag && drag.zone) {
      var c = P.colorOf(P.robot), a = rect(drag);
      g.fillStyle = drag.on ? c : '#ef4444'; g.globalAlpha = .3;
      g.fillRect(px(a.x0), pz(a.z0), (a.x1 - a.x0 + 1) * view.s, (a.z1 - a.z0 + 1) * view.s); g.globalAlpha = 1;
    }
    if (moving || (s().found || []).length) { P.draw(); }
  }
  P.draw = function () { if (!asked) { asked = true; requestAnimationFrame(paint); } };

  function rect(d) { return { x0: Math.min(d.x, d.tx), z0: Math.min(d.z, d.tz), x1: Math.max(d.x, d.tx), z1: Math.max(d.z, d.tz) }; }
  function cell(e) {
    var b = canvas.getBoundingClientRect(), x = e.clientX - b.left, z = e.clientY - b.top;
    return { x: (x - W / 2) / view.s + view.x, z: (z - H / 2) / view.s + view.z };
  }

  P.size = function () {
    var r = window.devicePixelRatio || 1, b = canvas.parentNode.getBoundingClientRect();
    if (!b.width) { return; }
    W = b.width; H = b.height; canvas.width = W * r; canvas.height = H * r; g.setTransform(r, 0, 0, r, 0, 0);
    if (!touched) { fit(); }
    P.draw();
  };
  P.changed = function () {
    var f = map().floors.length;
    if (floor >= f) { floor = Math.max(0, f - 1); }
    var key = map().rails.length + ',' + (s().racks || []).length;
    if (!touched && key !== fitted) { fitted = key; fit(); }
    P.draw();
  };
  P.start = function (c) {
    canvas = c; g = c.getContext('2d');
    c.addEventListener('contextmenu', function (e) { e.preventDefault(); });
    c.addEventListener('mousedown', function (e) {
      var p = cell(e), x = Math.floor(p.x), z = Math.floor(p.z);
      drag = P.painting ? { zone: true, on: e.button !== 2, x: x, z: z, tx: x, tz: z } : { px: e.clientX, pz: e.clientY, x: view.x, z: view.z, at: p };
      P.draw();
    });
    window.addEventListener('mousemove', function (e) {
      if (!drag) { return; }
      if (drag.zone) { var p = cell(e); drag.tx = Math.floor(p.x); drag.tz = Math.floor(p.z); }
      else {
        var dx = e.clientX - drag.px, dz = e.clientY - drag.pz;
        if (Math.abs(dx) + Math.abs(dz) > 4) { drag.moved = touched = true; }
        if (drag.moved) { view.x = drag.x - dx / view.s; view.z = drag.z - dz / view.s; }
      }
      P.draw();
    });
    window.addEventListener('mouseup', function () {
      var d = drag; drag = null;
      if (d && d.zone) { P.onPaint(rect(d), d.on); }
      else if (d && !d.moved) {
        var hit = (s().robots || []).filter(function (r) { return r.floor === floor && Math.abs(r.x - d.at.x) < .7 && Math.abs(r.z - d.at.z) < .7; })[0];
        if (hit) { P.onPick(hit.id); }
        else {
          var x = Math.floor(d.at.x), z = Math.floor(d.at.z), rack = (s().racks || []).filter(function (r) { return r[0] === x && r[1] === z && r[2] === floor; })[0];
          P.aisle = rack && rack[6] >= 0 && rack[6] !== P.aisle ? rack[6] : null; P.onAisle();
        }
      }
      P.draw();
    });
    c.addEventListener('wheel', function (e) {
      e.preventDefault(); touched = true;
      var a = cell(e), n = Math.max(3, Math.min(64, view.s * (e.deltaY < 0 ? 1.18 : 1 / 1.18)));
      view.x = a.x - (a.x - view.x) * view.s / n; view.z = a.z - (a.z - view.z) * view.s / n; view.s = n; P.draw();
    });
    window.addEventListener('resize', P.size);
    P.size();
  };
  return P;
})();
