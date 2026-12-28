/* Noyau de Fusion : ce qui entre, ce qui sort, et ce qui l'alimente. */
(function () {
  'use strict';
  const { h, icon, kv, lab, gap, bar, head, slots, short } = Frame;
  const t = (k, ...a) => Kit.t('fusion.screen.' + k, ...a);
  const clock = ticks => { const s = Math.max(0, Math.ceil(ticks / 20)); return s < 60 ? t('seconds', s) : t('minutes', Math.floor(s / 60), String(s % 60).padStart(2, '0')); };
  const gauge = (label, value, part, cls, low) => h('div', { class: 'panel gauge' }, h('div', { class: 'duo' }, h('span', { text: label }), h('span', { class: low ? 'bad' : 'lab0', text: value })), bar(part, low ? 'bad' : cls));

  Frame.page({
    name: 'fusion.screen.title', art: 'mod://skyzer_beyond/kit/art/fusion.webp', obj: true,
    view(s) {
      const running = s.status === 'running', calm = running || s.status === 'idle' || s.status === 'paused', part = s.time ? s.progress / s.time : 0;
      const pause = { label: t(s.paused ? 'resume' : 'pause'), do: () => Kit.send('toggle_pause', {}) };
      const abandon = { label: t('abandon'), sure: true, tip: t('abandon_text'), do: () => Kit.send('abandon', {}) };
      return {
        status: t('status.' + s.status), ok: running, bad: !calm, bag: true, title: t('view'),
        body: [
          h('div', { class: 'panel flow core' }, h('div', {}, slots('inputs', 3, 2), h('div', { class: 'lab hearts', text: t('hearts') }), slots('hearts', 3, 1)),
            h('i', { class: 'arr' }, h('i', { style: { width: Math.min(100, part * 100) + '%' } })), slots('outputs', 2, 2)),
          s.formed ? h('div', { class: 'rows gauges' },
            gauge(t('mana'), t('of', short(s.mana), short(s.manaCapacity)), s.mana / (s.manaCapacity || 1), 'sky', s.status === 'mana'),
            gauge(t('energy'), t('of', short(s.energy), short(s.energyCapacity)), s.energy / (s.energyCapacity || 1), 'gold', s.status === 'energy'),
            gauge(t('rotation'), s.minRpm ? t('rpm_need', s.rpm, s.minRpm) : t('rpm_now', s.rpm), s.minRpm ? s.rpm / s.minRpm : s.rpm ? 1 : 0, '', s.status === 'rotation')) : null
        ],
        card: !s.formed ? [h('h3', { class: 'tt', text: t('status.unformed') }), gap(),
          (s.missing || []).length ? [lab(t('missing')), s.missing.map(m => h('div', { class: 'kv' }, h('span', { class: 'lack', text: m })))] : null,
          s.wrong ? [gap(), h('div', { class: 'bad', text: t('wrong', s.wrong) })] : null]
          : s.result ? [head({ icon: icon(s.result, 'l'), title: s.resultName || s.result.name, sub: running ? t('left', clock(s.time - s.progress)) : h('span', { class: calm ? '' : 'bad', text: t('status.' + s.status) }) }),
            kv(t('progress'), Math.floor(part * 100) + ' %'), kv(t('duration'), clock(s.time)), s.result.count > 1 ? kv(t('gives'), String(s.result.count)) : null]
            : [h('h3', { class: 'tt', text: t('status.' + s.status) }), h('p', { class: 'sub', text: t('fill') })],
        alts: s.formed ? (s.progress > 0 ? [abandon] : null) : [pause], go: s.formed ? pause : null
      };
    }
  });
})();
