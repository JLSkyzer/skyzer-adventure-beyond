/* Destinations : des lieux en images, un prix, on part. */
(function () {
  'use strict';
  const { h, price, kv, gap, none, grid, shot } = Frame, t = (k, ...a) => Kit.t('essentials.warps.' + k, ...a), ART = 'mod://skyzer_beyond/kit/art/';
  // une image choisie par le serveur, sinon celle du lieu que le nom évoque
  const SCENES = [['march|market|etal', 'marche'], ['observ', 'observatoire'], ['jardin|garden', 'jardins'], ['palais|palace|cite|city', 'palais'], ['tavern|auberge', 'taverne'], ['lune|moon', 'lune'], ['borne|banque|bank', 'borne'], ['entrepot|warehouse', 'entrepot'], ['atelier|forge|workshop', 'atelier']];
  const PLACES = ['spawn', 'marche', 'observatoire', 'jardins', 'palais', 'taverne', 'entrepot', 'atelier', 'lune'];
  const plain = n => n.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  function image(w) {
    if (w.image && /^[\w-]+$/.test(w.image)) { return ART + w.image + '.webp'; }
    if (w.image && /^[\w.-]+$/.test(w.image)) { return 'mod://skyzer_beyond/warps/img/' + w.image; }
    if (/spawn|accueil|depart/.test(plain(w.name))) { return 'mod://skyzer_beyond/pause/img/chronicles.webp'; }
    const s = SCENES.find(x => new RegExp(x[0]).test(plain(w.name))); return ART + (s ? s[1] : 'pont') + '.webp';
  }
  const name = w => { const known = PLACES.find(x => x === plain(w.name)); if (known) { return t('place.' + known); } const n = w.name.replace(/[_-]+/g, ' ').trim(); return n.charAt(0).toUpperCase() + n.slice(1); }, about = w => (w.description && (w.description[Kit.lang] || w.description.en_us || w.description.fr_fr)) || '';

  Frame.page({
    name: 'essentials.warps.title', art: ART + 'pont.webp', state: (s, ui, p) => Frame.heard(s, p),
    view(s, ui) {
      const all = s.warps || [], w = all.find(x => x.name === ui.sel) || all[0];
      if (!w) { return { title: t('all'), body: none(t('empty')) }; }
      const poor = w.costCents > 0 && s.balance < w.costCents;
      return {
        title: t('all'), status: t('open_n', all.length), cardKey: w.name,
        body: grid(2, all.map(x => shot({ key: x.name, img: image(x), name: name(x), sub: x.costCents > 0 ? price(x.costCents) : null, on: x === w, do: () => { ui.sel = x.name; ui.say = null; Frame.redraw(); } }))),
        card: [h('div', { class: 'pic', style: { backgroundImage: Frame.url(image(w)) } }), h('h3', { class: 'tt', text: name(w) }), about(w) ? h('div', { class: 'sub', text: about(w) }) : null, gap(), kv(t('trip'), w.costCents > 0 ? price(w.costCents) : h('span', { class: 'good', text: t('free') }))],
        say: poor ? { text: t('poor'), bad: true } : null,
        go: { label: t('go'), note: w.costCents > 0 ? price(w.costCents) : null, off: poor, do: () => Kit.send('travel', { name: w.name }) }
      };
    }
  });
})();
