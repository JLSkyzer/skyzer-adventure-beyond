(function () {
  'use strict';
  // Ni journal, ni formulaire : le mot de passe ne doit laisser aucune trace (Chromium, journaux).
  var $ = function (id) { return document.getElementById(id); };
  var st = { mode: 'login', minLength: 6, busy: false };
  var deadlineAt = 0, focused = false;

  function errorText(key) {
    switch (key) {
      case 'wrong_password': return Kit.t('sceau.page.err.wrong_password');
      case 'wrong_code': return Kit.t('sceau.page.err.wrong_code');
      case 'mismatch': return Kit.t('sceau.page.err.mismatch');
      case 'too_short': return Kit.t('sceau.page.err.too_short', st.minLength);
      case 'timeout': return Kit.t('sceau.page.err.timeout');
      case 'server_signature_mismatch': return Kit.t('sceau.page.err.server_signature_mismatch');
      case 'busy': return Kit.t('sceau.page.err.busy');
      default: return '';
    }
  }

  function render(s) {
    st = s;
    var change = s.mode === 'change', reset = s.mode === 'reset', reg = reset || s.mode === 'register';
    $('hint').textContent = reset ? Kit.t('sceau.page.hint.reset') : reg ? Kit.t('sceau.page.hint.register') : change ? Kit.t('sceau.page.hint.change') : Kit.t('sceau.page.hint.login');
    $('name').textContent = s.name || '';
    $('current').hidden = !change;
    $('code').hidden = !reset;
    $('confirm').hidden = !(reg || change);
    $('password').setAttribute('autocomplete', (reg || change) ? 'new-password' : 'current-password');
    $('password').setAttribute('placeholder', change ? Kit.t('sceau.page.new') : Kit.t('sceau.page.password'));
    $('cancel').textContent = change ? Kit.t('sceau.page.cancel') : Kit.t('sceau.page.disconnect');
    $('submit').disabled = !!s.busy;
    $('error').textContent = s.busy ? Kit.t('sceau.page.computing') : errorText(s.messageKey || '');
    deadlineAt = typeof s.deadlineMillis === 'number' ? Date.now() + s.deadlineMillis : 0;
    tick();
    if (!focused) { focused = true; $(reset ? 'code' : 'password').focus(); }
  }

  function tick() {
    var parts = [];
    if (st.attemptsLeft != null && (st.mode === 'login' || st.mode === 'reset')) { parts.push(Kit.t('sceau.page.attempts', st.attemptsLeft)); }
    if (deadlineAt) { parts.push(Kit.t('sceau.page.time', Math.max(0, Math.round((deadlineAt - Date.now()) / 1000)))); }
    $('meta').textContent = parts.join('  ·  ');
  }
  setInterval(tick, 1000);

  function localError(key) { $('error').textContent = errorText(key); }

  function submit() {
    if (st.busy) { return; }
    var pw = $('password').value, cf = $('confirm').value, cur = $('current').value;
    if (st.mode !== 'login' && pw.length < st.minLength) { localError('too_short'); return; }
    if (st.mode !== 'login' && pw !== cf) { localError('mismatch'); return; }
    var payload = { password: pw };
    if (st.mode !== 'login') { payload.confirm = cf; }
    if (st.mode === 'change') { payload.current = cur; }
    if (st.mode === 'reset') { payload.code = $('code').value; }
    Kit.send('submit', payload);
    $('password').value = ''; $('confirm').value = ''; $('current').value = '';   // vidés dès l'envoi
  }

  $('submit').addEventListener('click', submit);
  $('cancel').addEventListener('click', function () { Kit.send(st.mode === 'change' ? 'cancel' : 'disconnect', {}); });
  document.addEventListener('keydown', function (e) { if (Kit.key(e) === 13) { e.preventDefault(); submit(); } });

  Kit.onState(render);
})();
