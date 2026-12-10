/* Énigmes de la Cité : la page n'a jamais la réponse, le serveur juge. */
(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var data = null;
  var picked = [];

  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } }

  function drawPicked() {
    var box = $('picked');
    clear(box);
    if (!data || data.kind !== 'sequence') { return; }
    for (var i = 0; i !== data.length; i++) {
      var name = picked.length > i ? data.choices[picked[i]] : '·';
      box.appendChild(Kit.el('span', { 'class': 'slot' + (picked.length > i ? ' on' : ''), text: name }));
    }
  }

  function render(s) {
    if (!s || !s.question) { return; }
    var changed = !data || data.question !== s.question || data.attemptsLeft !== s.attemptsLeft;
    data = s;
    $('title').textContent = s.quarter || '';
    $('question').textContent = s.question;
    $('attempts').textContent = Kit.t('city.riddle.attempts', s.attemptsLeft);
    var sequence = s.kind === 'sequence';
    $('text').style.display = sequence ? 'none' : '';
    $('clear').style.display = sequence ? '' : 'none';
    if (!changed) { return; }
    picked = [];
    $('answer').value = '';
    var stars = $('stars');
    clear(stars);
    (sequence ? s.choices : []).forEach(function (name, i) {
      var b = Kit.el('button', { 'class': 'kit-btn star', text: name });
      b.addEventListener('click', function () {
        if (data.length > picked.length) { picked.push(i); drawPicked(); }
      });
      stars.appendChild(b);
    });
    drawPicked();
  }

  function submit() {
    if (!data) { return; }
    if (data.kind === 'sequence') {
      if (picked.length === data.length) { Kit.send('answer', { sequence: picked }); }
    } else if ($('answer').value.trim() !== '') {
      Kit.send('answer', { text: $('answer').value });
    }
  }

  Kit.onInit(function (a) { render(a.init); });
  Kit.onState(render);
  $('send').addEventListener('click', submit);
  $('clear').addEventListener('click', function () { picked = []; drawPicked(); });
  $('answer').addEventListener('keydown', function (e) { if (e.keyCode === 13) { submit(); } });
})();
