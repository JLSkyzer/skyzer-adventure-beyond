/* Page d'essai interne : échanges avec le serveur, texte hostile, et preuve qu'aucune requête ne sort. */
(function () {
  'use strict';
  const { h, t, icon, kv, field, chip, rows, row, gap } = Frame, T = 'web.webtest.';
  let proof = '', violations = 0;
  const line = (name, key, send) => h('div', { class: 'line' }, field(name, { hint: t(T + key + '.placeholder'), max: 256, enter: send }), chip(t(T + key + '.button'), () => send(Frame.ui.f[name] || '')));

  Frame.page({
    name: T + 'title',
    view: s => ({
      title: s.title || '',
      body: [line('echo', 'echo', text => Kit.send('echo', { text: text })), line('num', 'number', text => Kit.send('echo', { text: 'num:' + text })), gap(),
        rows((s.items || []).map((it, i) => row({ key: i, icon: icon(it), name: it.name || it.id, item: it })))],
      card: [h('p', { class: 'txt', text: t(T + 'hint') }), gap(), kv(t(T + 'counter'), String(s.counter || 0)), kv(t(T + 'echo.last'), s.lastEcho || ''),
        kv(t(T + 'hostile'), s.hostileName || ''), kv(t(T + 'selftest'), proof)],
      go: { label: t(T + 'ping'), do: () => Kit.send('ping', {}) }
    })
  });

  // Autotest de sécurité (critère 40) : aucune requête externe ne doit aboutir.
  document.addEventListener('securitypolicyviolation', () => { violations++; });
  Kit.onInit(() => {
    const result = { fetch: 'allowed', img: 'allowed', csp: 0, timing: Math.round(performance.now()) };
    let pending = 2;
    function done() {
      if (--pending > 0) { return; }
      result.csp = violations; proof = 'fetch ' + result.fetch + ' / img ' + result.img + ' / csp ' + result.csp;
      Kit.send('selftest', result); Frame.redraw();
    }
    try { fetch('https://example.com').then(done, () => { result.fetch = 'blocked'; done(); }); } catch (e) { result.fetch = 'blocked'; done(); }
    const img = new Image();
    img.onload = done; img.onerror = () => { result.img = 'blocked'; done(); };
    img.src = 'https://example.com/x.png';
  });
})();
