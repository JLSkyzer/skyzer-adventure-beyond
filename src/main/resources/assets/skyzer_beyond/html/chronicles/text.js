/* Texte d'une quête : gras, italique, liste, images du mod, liens vers une quête ou une fiche du wiki. Rien d'autre
 * n'est interprété : tout est posé en texte, jamais en HTML.
 *   **gras**  *italique*  - liste  [texte](quest:id)  [texte](wiki:fiche)  ![](img:codex) */
(function () {
  'use strict';
  const { h } = Frame, IMAGES = ['chronicles', 'codex', 'contracts', 'daily', 'domain', 'etals', 'mail', 'orders'];
  const MARK = /\*\*([^*]+)\*\*|\*([^*\s][^*]*)\*|\[([^\]]+)\]\((quest|wiki):([a-z0-9_-]{1,64})\)/g;

  function line(text, open) {
    const out = [];
    let at = 0;
    for (const m of text.matchAll(MARK)) {
      if (m.index > at) { out.push(text.slice(at, m.index)); }
      out.push(m[1] ? h('strong', { text: m[1] }) : m[2] ? h('em', { text: m[2] }) : h('button', { class: 'lk', text: m[3], on: { click: () => open(m[4], m[5]) } }));
      at = m.index + m[0].length;
    }
    if (at < text.length) { out.push(text.slice(at)); }
    return out;
  }
  /* open(genre, id) : le lien cliqué ; genre vaut quest ou wiki. */
  window.Riche = (text, open) => h('div', { class: 'txt rich' }, String(text || '').split('\n').map(l => {
    const image = /^\s*!\[[^\]]*\]\(img:([a-z]+)\)\s*$/.exec(l), item = /^\s*- (.*)$/.exec(l);
    return image && IMAGES.includes(image[1]) ? h('img', { src: 'mod://skyzer_beyond/pause/img/' + image[1] + '.webp', alt: '' }) : h('p', { class: item ? 'li' : '' }, line(item ? item[1] : l, open));
  }));
})();
