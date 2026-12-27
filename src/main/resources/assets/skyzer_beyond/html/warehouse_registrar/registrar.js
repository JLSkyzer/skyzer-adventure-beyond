(function () {
  'use strict';
  var T = 'warehouse.', COLORS = ['#ff7a45', '#fbbf24', '#34d399', '#38bdf8', '#6366f1', '#a855f7', '#f472b6', '#e5e7eb'];
  var open = null, sure = null, typing = false, hide = 0;
  function $(id) { return document.getElementById(id); }
  function state() { return Kit.state || {}; }

  function row(c) {
    var chip = Kit.el('i', { 'class': 'chip', title: Kit.t(T + 'chip.color') });
    chip.addEventListener('click', function () { open = open === c.id ? null : c.id; draw(); });
    var input = Kit.el('input', { 'class': 'kit-input', maxlength: '24', value: c.name, placeholder: Kit.t(T + 'chip.name') });
    input.addEventListener('focus', function () { typing = true; });
    input.addEventListener('blur', function () { typing = false; if (input.value !== c.name) { Kit.send('name', { id: c.id, name: input.value }); } });
    input.addEventListener('keydown', function (k) { if (Kit.key(k) === 13) { input.blur(); } });
    // couper une puce ne se rattrape pas : deux clics
    var cut = Kit.el('button', { 'class': 'kit-btn' + (sure === c.id ? ' sure' : ''), text: Kit.t(T + (sure === c.id ? 'chip.sure' : 'chip.revoke')) });
    cut.addEventListener('click', function () {
      if (sure === c.id) { sure = null; Kit.send('revoke', { id: c.id }); } else { sure = c.id; draw(); }
    });
    var r = Kit.el('div', { 'class': 'row' }, chip, input, cut);
    r.style.setProperty('--tint', COLORS[c.color]);
    if (open === c.id) {
      var pal = Kit.el('div', { 'class': 'pal' });
      COLORS.forEach(function (x, i) {
        var s = Kit.el('i', { 'class': i === c.color ? 'on' : '' });
        s.style.setProperty('--c', x);
        s.addEventListener('click', function () { open = null; Kit.send('color', { id: c.id, color: i }); });
        pal.appendChild(s);
      });
      r.appendChild(pal);
    }
    return r;
  }

  function draw() {
    var s = state(), list = s.chips || [], box = $('chips');
    $('bad').textContent = s.status && s.status !== 'ok' ? Kit.t(T + 'status.' + s.status) : '';
    $('blank').textContent = '× ' + (s.blank || 0);
    $('new').className = s.blank ? '' : 'off';
    $('none').hidden = !!list.length;
    if (typing) { return; }
    var top = box.scrollTop;
    while (box.firstChild) { box.removeChild(box.firstChild); }
    list.forEach(function (c) { box.appendChild(row(c)); });
    box.hidden = !list.length; box.scrollTop = top;
  }

  Kit.onState(draw);
  Kit.onPatch(function (p) {
    if (p.message) {
      $('said').textContent = p.message.text; $('said').className = p.message.ok ? '' : 'no';
      clearTimeout(hide); hide = setTimeout(function () { $('said').textContent = ''; }, 4000);
    }
    draw();
  });
  document.addEventListener('DOMContentLoaded', function () { $('link').addEventListener('click', function () { Kit.send('link', {}); }); });
})();
