/* Scène de chargement rejouée sur un canvas (M10, §13.2), avec les mêmes calques que la fenêtre native.
 * Formules recopiées à l'identique de earlywindow.scene.LayerAnimator et de EarlyScene (cadrage) : toute
 * modification se fait des deux côtés. Les noms de calques sont vérifiés avant d'entrer dans une adresse. */
(function () {
  'use strict';

  var TWO_PI = Math.PI * 2;

  /** Jumeau de LayerAnimator.at : tMillis depuis le début de la scène, tailles en pixels réels. */
  function at(a, tMillis, screenW, screenH, animations) {
    var s = { alpha: 1, offsetX: 0, offsetY: 0, rotationDeg: 0, visible: true };
    var t = (animations ? tMillis : 0) / 1000;
    if (a.type === 'twinkle' || a.type === 'pulse') {
      s.alpha = a.min + (a.max - a.min) * (0.5 + 0.5 * Math.sin(TWO_PI * (t / a.period + (a.phase || 0))));
    } else if (a.type === 'rotate') {
      s.rotationDeg = (360 * (t / a.period)) % 360;
    } else if (a.type === 'drift') {
      s.offsetX = a.amplitude * (screenW / 2560) * Math.sin(TWO_PI * t / a.period);
    } else if (a.type === 'shooting_star') {
      var u = (t % a.period) / a.duration;
      s.visible = animations && u >= 0 && u <= 1;
      if (s.visible) {
        s.offsetX = (a.from[0] + (a.to[0] - a.from[0]) * u) * screenW;
        s.offsetY = (a.from[1] + (a.to[1] - a.from[1]) * u) * screenH;
        s.alpha = Math.sin(Math.PI * u);
        s.rotationDeg = Math.atan2((a.to[1] - a.from[1]) * screenH, (a.to[0] - a.from[0]) * screenW) * 180 / Math.PI;
      } else {
        s.alpha = 0;
      }
    }
    return s;
  }

  var run = null;

  function start(canvas, manifest, base, animations, elapsedMillis) {
    var images = {};
    run = {
      canvas: canvas, manifest: manifest, images: images, animations: !!animations,
      origin: performance.now() - (elapsedMillis || 0), onDraw: null
    };
    (manifest.layers || []).forEach(function (layer) {
      if (!/^[a-z0-9_.-]+\.png$/.test(layer.file)) { return; }
      var img = new Image();
      img.onload = img.onerror = function () { if (run && !run.animations) { draw(); } };
      img.src = base + layer.file;
      images[layer.file] = img;
    });
    window.addEventListener('resize', draw);
    loop();
  }

  function loop() {
    draw();
    if (run && run.animations) { window.requestAnimationFrame(loop); }
  }

  function draw() {
    if (!run) { return; }
    var c = run.canvas, dpr = window.devicePixelRatio || 1;
    var w = Math.max(1, Math.round(window.innerWidth * dpr)), h = Math.max(1, Math.round(window.innerHeight * dpr));
    if (c.width !== w || c.height !== h) { c.width = w; c.height = h; }
    var g = c.getContext('2d'), m = run.manifest, W = m.size[0], H = m.size[1];
    var s = Math.max(w / W, h / H), cw = W * s, ch = H * s, ox = (w - cw) / 2, oy = (h - ch) / 2;
    var t = performance.now() - run.origin;
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.globalAlpha = 1;
    // tant qu'une couche manque, la page reste transparente : le jeu montre la même scène dessous
    if (Object.keys(run.images).some(function (f) { return !run.images[f].complete; })) { g.clearRect(0, 0, w, h); return; }
    g.fillStyle = '#04040f';
    g.fillRect(0, 0, w, h);
    m.layers.forEach(function (layer) {
      var img = run.images[layer.file], a = layer.anim;
      if (!img || !img.complete || !img.naturalWidth) { return; }
      var st = at(a, t, w, h, run.animations);
      if (!st.visible) { return; }
      g.setTransform(1, 0, 0, 1, 0, 0);
      g.globalAlpha = st.alpha;
      if (a.type === 'shooting_star') {
        var sw = img.naturalWidth * w / 2560, sh = img.naturalHeight * w / 2560;
        g.translate(st.offsetX, st.offsetY);
        g.rotate(st.rotationDeg * Math.PI / 180);
        g.drawImage(img, -sw / 2, -sh / 2, sw, sh);
      } else if (a.type === 'rotate') {
        var px = ox + a.from[0] * cw, py = oy + a.from[1] * ch;
        g.translate(px, py);
        g.rotate(st.rotationDeg * Math.PI / 180);
        g.drawImage(img, ox - px, oy - py, cw, ch);
      } else if (a.type === 'drift') {
        // légèrement agrandi autour du bas : la dérive ne découvre jamais les bords
        var k = 1 + 2 * a.amplitude / 2560;
        g.drawImage(img, ox - (k - 1) * cw / 2 + st.offsetX, oy - (k - 1) * ch, cw * k, ch * k);
      } else {
        g.drawImage(img, ox, oy, cw, ch);
      }
    });
  }

  window.skyzerScene = {
    at: at,
    start: start,
    /** Recalage sur la scène native (appelé par le jeu à la première peinture). */
    sync: function (v) {
      if (run && v && typeof v.elapsedMillis === 'number') {
        run.origin = performance.now() - v.elapsedMillis;
        draw();
      }
    }
  };
})();
