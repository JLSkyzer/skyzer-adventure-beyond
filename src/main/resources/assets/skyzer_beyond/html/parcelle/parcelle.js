/* Plaque de Parcelle : celle où l'on se tient, puis celles que l'on occupe. On signe, on invite, on revend, on rend. */
(function () {
  'use strict';
  const { h, price, kv, lab, gap, none, row, rows, chip, field } = Frame, t = (k, ...a) => Kit.t('domain.ui.' + k, ...a), send = (a, p) => () => Kit.send(a, p);

  /* Le volume, vu de trois quarts, avec quelqu'un dedans pour l'échelle. */
  function shape(box, p) {
    if (!box.firstChild) { box.appendChild(h('canvas')); }
    const c = box.firstChild, dpr = window.devicePixelRatio || 1, W = c.clientWidth, H = c.clientHeight, g = c.getContext('2d'); if (!W || !H) { return; }
    c.width = Math.round(W * dpr); c.height = Math.round(H * dpr); g.setTransform(dpr, 0, 0, dpr, 0, 0);
    const high = Math.min(p.sy, Math.max(p.sx, p.sz) * 1.2), k = Math.min((W - 60) / (p.sx + p.sz), (H - 56) / ((p.sx + p.sz) / 2 + high), 22);
    const ox = W / 2 + (p.sz - p.sx) * k / 2, oy = (H - ((p.sx + p.sz) / 2 + high) * k) / 2 + high * k - 6, hue = p.mine ? '62,230,196' : p.open ? '251,191,36' : '139,151,173';
    const at = (x, y, z) => [ox + (x - z) * k, oy + (x + z) * k / 2 - y * k], path = pts => { g.beginPath(); pts.forEach((q, i) => { const a = at(...q); if (i) { g.lineTo(a[0], a[1]); } else { g.moveTo(a[0], a[1]); } }); };
    const face = (alpha, pts) => { path(pts); g.closePath(); g.fillStyle = 'rgba(' + hue + ',' + alpha + ')'; g.fill(); g.strokeStyle = 'rgba(' + hue + ',.9)'; g.lineWidth = 1.5; g.stroke(); };
    const { sx, sz } = p, by = k > 5 ? 1 : 16;
    face(.22, [[0, 0, 0], [sx, 0, 0], [sx, 0, sz], [0, 0, sz]]);
    g.strokeStyle = 'rgba(' + hue + ',.22)'; g.lineWidth = 1;
    for (let x = by; x < sx; x += by) { path([[x, 0, 0], [x, 0, sz]]); g.stroke(); } for (let z = by; z < sz; z += by) { path([[0, 0, z], [sx, 0, z]]); g.stroke(); }
    const mx = sx / 2, mz = sz / 2, solid = (color, x0, x1, y0, y1, z0, z1) => [[1, [[x1, y0, z0], [x1, y1, z0], [x1, y1, z1], [x1, y0, z1]]], [.8, [[x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]]], [1.2, [[x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1]]]].forEach(f => { path(f[1]); g.closePath(); g.fillStyle = 'rgb(' + color.map(v => Math.min(255, v * f[0])).join() + ')'; g.fill(); });
    solid([58, 84, 140], mx - .25, mx + .25, 0, .75, mz - .15, mz + .15); solid([255, 122, 69], mx - .3, mx + .3, .75, 1.4, mz - .2, mz + .2); solid([198, 144, 118], mx - .25, mx + .25, 1.4, 1.9, mz - .25, mz + .25);
    face(.05, [[sx, 0, 0], [sx, high, 0], [sx, high, sz], [sx, 0, sz]]); face(.1, [[0, 0, sz], [sx, 0, sz], [sx, high, sz], [0, high, sz]]); face(.05, [[0, high, 0], [sx, high, 0], [sx, high, sz], [0, high, sz]]);
    g.font = "13px 'Segoe UI', system-ui, sans-serif"; g.fillStyle = '#e8eefc'; g.textAlign = 'center';
    const a = at(sx / 2, 0, sz), b = at(sx, 0, sz / 2), e = at(0, high / 2, sz); g.fillText(String(sx), a[0] - 8, a[1] + 18); g.fillText(String(sz), b[0] + 12, b[1] + 16); g.textAlign = 'right'; g.fillText(String(p.sy), e[0] - 9, e[1] + 4);
  }
  const week = c => h('span', {}, price(c), h('span', { class: 'lab0', text: ' ' + t('a_week') }));

  function offer(s, p, v) {
    const rent = p.offer === 'rent', poor = p.total > s.balance;
    v.card.push(kv(t(rent ? 'plot.rent' : 'plot.price'), rent ? week(p.price) : price(p.price)), rent ? kv(t('plot.length'), t('weeks', p.weeks)) : null, rent && p.deposit ? h('div', { tip: t('plot.deposit_tip') }, kv(t('plot.deposit'), price(p.deposit))) : null,
      gap(), kv(t('balance'), h('span', { class: poor ? 'bad' : '' }, price(s.balance))));
    if (!p.near) { v.say = { text: t('plot.go_there'), bad: true }; } else if (poor) { v.say = { text: t('msg.too_poor'), bad: true }; }
    v.go = { label: t(rent ? 'plot.sign_go' : 'plot.buy_go'), note: price(p.total), off: !p.near || poor, sure: !rent, do: send('sign', { id: p.id, offer: p.offer, total: p.total }) };
  }
  function mine(p, v, ui) {
    const invite = () => { if (ui.f.guest) { Kit.send('guest', { id: p.id, name: ui.f.guest }); ui.f.guest = ''; Frame.redraw(); } };
    if (p.closingIn !== undefined) { v.card.push(gap(), h('p', { class: 'bad', text: t('plot.closing', p.closingIn) }), gap()); }
    if (p.phase === 'grace') { v.card.push(gap(), h('p', { class: 'bad', text: t('plot.take_back', p.graceIn) })); return; }
    v.lead = h('div', { class: 'iso', keep: true, key: p.id, draw: e => shape(e, p) });
    v.body = [lab(t('guests')), p.guests.length ? rows(p.guests.map(g => row({ key: g.id, cls: 'thin', name: g.name, right: chip(t('remove'), send('unguest', { id: p.id, guest: g.id })) }))) : h('div', { class: 'txt', text: t('plot.guests_none') }),
      h('div', { class: 'line' }, field('guest', { hint: t('player'), max: 16, enter: invite }), chip(t('allow'), invite, { off: !ui.f.guest }))];
    if (p.phase === 'leased') {
      v.card.push(kv(t('plot.rent'), week(p.rent)), kv(t('plot.next_rent'), h('span', { class: p.late ? 'bad' : '' }, p.late ? t('plot.late') : t('days_left', p.paidIn))), kv(t('plot.lease_end'), t('days_left', p.endIn)));
      if (p.renewable) { v.go = { label: t('plot.extend'), do: send('extend', { id: p.id }) }; }
    } else if (p.phase === 'lent') { v.card.push(gap(), h('p', { class: 'txt', text: t('plot.lent_you') })); } else if (p.phase === 'sold' && p.open) { v.card.push(kv(t('plot.for_sale'), price(p.price))); } else if (p.phase === 'sold') {
      v.card.push(lab(t('plot.resell_price')), field('price', { max: 16 }));
      v.go = { label: t('plot.resell'), off: !ui.f.price, do: () => { Kit.send('resell', { id: p.id, price: ui.f.price }); ui.f.price = ''; } };
    }
    v.alts = [p.phase === 'sold' && p.open ? { label: t('plot.withdraw'), do: send('resell', { id: p.id, price: '' }) } : null, { label: t(p.phase === 'sold' ? 'plot.give_back' : 'plot.leave'), bad: true, sure: true, do: send('leave', { id: p.id }) }];
  }

  Frame.page({
    name: 'domain.ui.plot.title', art: 'mod://skyzer_beyond/pause/img/domain.webp', ready: s => !!(s && s.plots),
    state(s) { if (s.message) { Frame.say(s.message.text, !s.message.ok); } },
    view(s, ui) {
      const p = s.plots.find(x => x.id === ui.at) || s.plots[0];
      if (!p) { return { title: '', body: none(t('plot.nothing'), t('plot.find')) }; }
      const state = x => x.mine ? t('plot.yours') : x.open ? t(x.offer === 'rent' ? 'plot.for_rent' : 'plot.for_sale') : t('plot.' + x.phase), alert = x => x.mine && (x.late || x.phase === 'grace' || x.closingIn !== undefined);
      const v = {
        at: p.id, title: p.name, status: state(p), ok: p.mine && !alert(p), bad: alert(p), cardKey: p.id, bodyKey: p.id,
        nav: s.plots.length > 1 ? s.plots.map(x => ({ id: x.id, label: x.name, due: alert(x), do: () => { ui.at = x.id; ui.f = {}; } })) : [],
        card: [h('h3', { class: 'tt', text: p.land }), gap(), kv(t('plot.size'), p.sx + ' × ' + p.sz + ' × ' + p.sy), kv(t('plot.at'), p.x + ', ' + p.y + ', ' + p.z)]
      };
      v.body = h('div', { class: 'iso full', keep: true, key: p.id, draw: e => shape(e, p) });
      if (p.mine) { mine(p, v, ui); } else if (p.open) { offer(s, p, v); } else { v.card.push(kv(t('plot.' + p.phase), p.holder)); }
      return v;
    }
  });
  addEventListener('resize', () => Frame.redraw());
})();
