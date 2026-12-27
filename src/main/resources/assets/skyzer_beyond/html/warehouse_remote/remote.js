(function () {
  'use strict';
  /* S'ajoute à hub.js, qui dessine le stock, la demande et la file. */
  var T = 'warehouse.';
  function $(id) { return document.getElementById(id); }
  function draw() {
    var l = (Kit.state && Kit.state.live) || {}, linked = l.price > 0, asleep = l.status === 'asleep';
    $('link').hidden = !linked;
    $('link').style.setProperty('--tint', '#' + ('000000' + (l.rgb || 0).toString(16)).slice(-6));
    document.querySelector('#link b').textContent = l.name || Kit.t(T + 'chip.unnamed');
    document.querySelector('#link span').textContent = asleep && l.seen ? Kit.t(T + 'away.seen', new Date(l.seen).toLocaleTimeString(Kit.lang.replace('_', '-'), { hour: '2-digit', minute: '2-digit' }))
      : Kit.t(T + 'remote.price', Number(l.price).toLocaleString(Kit.lang.replace('_', '-')));
    $('side').classList.toggle('asleep', asleep);
    if (!$('robot').className) { $('doing').textContent = Kit.t(T + 'remote.ready'); }
    if (!linked) { $('empty').textContent = Kit.t(T + 'status.' + (l.status || 'no_chip')); }
    $('make').hidden = $('bar').hidden = !linked;
  }
  Kit.onState(draw);
  Kit.onPatch(draw);
  document.addEventListener('DOMContentLoaded', function () {
    $('search').addEventListener('input', draw);
    $('make').addEventListener('click', function () { Kit.send('panel', {}); });
  });
})();
