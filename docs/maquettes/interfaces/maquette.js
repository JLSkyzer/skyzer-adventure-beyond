/* Le cadre et la navigation. Une scène ne choisit ni sa taille, ni la place de ses boutons. */
(() => {
  const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const $ = q => document.querySelector(q);
  const TABS = ['chroniques', 'equipage', 'domaine', 'contrats', 'codex', 'achats', 'etals', 'courrier', 'connexion'];
  const BLOCS = ['comptoir', 'borne', 'hub', 'panneau', 'station', 'coupleur', 'fusion', 'echange', 'voyage'];
  const SUB = { chroniques: 'Acte I', equipage: 'Les Veilleurs, 3 en ligne', domaine: '12 terres sur 256', contrats: 'Un contrat à toucher', codex: 'Fragments lus : 4 sur 28', achats: '2 objets à retirer', etals: '4 Étals ouverts', courrier: '2 colis à ouvrir', connexion: 'Récompense prête' };
  const DUE = { contrats: 1, courrier: 1, connexion: 1 };
  const label = { equipage: 'Équipage', panneau: "Panneau d'Entrepôt" };
  const art = d => d.art === 'crest' ? '' : `style="background-image:url(${d.art})"`;
  const CREST = crest('#3ee6c4', '#e56bb0');

  function pause() {
    return `<div class="world" style="background-image:url(${S.echap.world})"></div><div class="veil"></div>
    <nav class="col"><div class="who">${fc('Lyra')}<div><div class="tt">Lyra</div>${pr(G.money)}</div></div><button class="res" data-a="none">Reprendre la partie</button>
    <div class="ents">${['Options...', 'Mods', 'Progrès', 'Statistiques', 'Ouvrir au LAN'].map(t => `<button data-a="none">${t}</button>`).join('')}</div>
    <button class="wk" data-a="none"><span class="tt">Wiki</span><span>Comment ça marche ?</span></button><button class="quit" data-a="none">Sauvegarder et quitter la partie</button></nav>
    <main class="book">${TABS.map((t, i) => `<button class="pt ${i ? '' : 'big'} ${S[t].obj ? 'obj' : ''} ${DUE[t] ? 'due' : ''}" data-a="open:${t}"><span class="art" ${art(S[t])}></span>${S[t].art === 'crest' ? CREST : ''}<span class="t"><span class="tt" style="display:block">${label[t] || S[t].name}</span><span class="s">${SUB[t]}</span></span></button>`).join('')}</main>`;
  }

  function frame(id, s) {
    const d = S[id]; if (d.pause) return pause();
    const v = d.view(s), hasSide = v.card || v.go || v.bag;
    return `<div class="world" style="background-image:url(${d.world})"></div><div class="veil"></div>
    <nav class="col"><header class="place ${d.obj ? 'obj' : ''}" ${art(d)}>${d.art === 'crest' ? CREST.replace('<svg', '<svg style="position:absolute;left:50%;top:8px;height:60px;transform:translateX(-50%)"') : ''}<div><h2 class="tt">${d.name}</h2><p class="${v.ok ? 'ok' : ''}">${v.status}</p></div></header>
    <div class="ents">${v.secs.map((e, i) => e === '-' ? '<hr>' : `<button class="${i === s.sec ? 'on' : ''}" data-a="sec:${i}" ${e[2] ? 'disabled' : ''}>${e[0]}<b class="${e[3] ? 'due' : ''}">${e[1] || ''}</b></button>`).join('')}</div>
    <div class="foot"><div class="me">${fc('Lyra')}<span>Lyra</span><span>${pr(G.money)}</span></div><button class="back" data-a="back">${d.from === 'menu' ? 'Retour au menu' : 'Revenir au jeu'}<kbd>Échap</kbd></button></div></nav>
    ${v.live ? `<div class="live">${v.live}</div>` : `<main class="mid"><div class="bar ${v.over ? 'over' : ''}"><h3 class="tt">${v.title}</h3>${v.tools || ''}</div><div class="body" ${v.over ? 'style="overflow:visible"' : ''}>${v.body}</div></main>`}
    ${hasSide ? `<aside class="side"><div class="card">${v.card || ''}</div>${v.bag ? `<div class="bag">${v.bag}</div>` : ''}<div class="say ${s.no ? 'no' : ''}" role="status">${v.say || ''}</div>${v.alts ? `<div class="alts">${v.alts.map(a => `<button class="${a[2] ? 'bad' : ''}" data-a="${a[0]}${a[3] !== undefined ? ':' + a[3] : ''}">${a[1]}</button>`).join('')}</div>` : ''}${v.go ? `<button class="go" data-a="${v.go[0]}" ${v.go[3] ? 'disabled' : ''}><span>${v.go[1]}</span><span>${(v.go[2] || '').replace('class="pr"', '')}</span></button>` : ''}</aside>` : ''}`;
  }
  const cls = (id, s) => `scr ${S[id].pause ? 'pause' : ''} ${S[id].clear ? 'clear' : ''} ${!S[id].pause && S[id].view(s).wide ? 'wide' : ''}`;
  const fresh = id => structuredClone(S[id].init || {});

  /* ---- la grande scène ---- */
  const scr = $('#scr'), st = {}; let cur = 'echap';
  function paint() {
    const keep = ['.body', '.ents', '.card'].map(q => (scr.querySelector(q) || {}).scrollTop || 0);
    scr.className = cls(cur, st[cur]); scr.innerHTML = frame(cur, st[cur]);
    ['.body', '.ents', '.card'].forEach((q, i) => { const e = scr.querySelector(q); if (e) e.scrollTop = keep[i]; });
    document.querySelectorAll('[data-go]').forEach(b => b.setAttribute('aria-current', b.dataset.go === cur));
    $('#nom').textContent = label[cur] || S[cur].name;
  }
  /* la carte cliquée devient l'en-tête de la page, et y retourne : c'est ce qui relie les interfaces entre elles */
  function box(e) { let x = 0, y = 0, n = e; while (n && n !== scr) { x += n.offsetLeft; y += n.offsetTop; n = n.offsetParent; } return { x, y, w: e.offsetWidth, h: e.offsetHeight }; }
  function fly(el, from) { const to = box(el); el.style.zIndex = 9; el.animate([{ transformOrigin: '0 0', transform: `translate(${from.x - to.x}px,${from.y - to.y}px) scale(${from.w / to.w},${from.h / to.h})` }, { transformOrigin: '0 0', transform: 'none' }], { duration: 340, easing: 'cubic-bezier(.2,.8,.2,1)' }).onfinish = () => { el.style.zIndex = ''; }; }
  function open(id, from) {
    const prev = cur; cur = id; st[id] = st[id] || fresh(id); st[id].say = ''; paint();
    ['.body', '.card'].forEach(q => { const e = scr.querySelector(q); if (e) e.scrollTop = 0; });
    if (calm) return;
    const inn = (q, x) => { const e = scr.querySelector(q); if (e) e.animate([{ opacity: 0, transform: `translateX(${x}px)` }, { opacity: 1, transform: 'none' }], { duration: 260, easing: 'ease-out' }); };
    if (id === 'echap') { const t = from && scr.querySelector(`[data-a="open:${prev}"]`); if (t) fly(t, from); return; }
    if (from) { scr.querySelector('.col').style.overflow = 'visible'; fly(scr.querySelector('.place'), from); }
    inn('.mid', 0); inn('.side', 40);
  }
  function back() { if (cur === 'echap') return; const p = scr.querySelector('.place'); open('echap', S[cur].from === 'menu' && p ? box(p) : null); }
  function act(raw, el) {
    const i = raw.indexOf(':'), a = i < 0 ? raw : raw.slice(0, i), v = i < 0 ? '' : raw.slice(i + 1), s = st[cur];
    if (a === 'open') return open(v, box(el)); if (a === 'back') return back(); if (a === 'none') return;
    s.no = 0; if (a === 'sec') { s.sec = +v; s.say = ''; s.f = ''; } else if (a === 'sel') s.sel = isNaN(+v) ? v : +v;
    if (S[cur].on) S[cur].on(s, a, a === 'q' ? +v : v);
    paint();
  }
  scr.addEventListener('click', e => { const b = e.target.closest('[data-a]'); if (b && !b.disabled) act(b.dataset.a, b); });
  scr.addEventListener('input', e => { if (!e.target.matches('[data-f]')) return; st[cur].f = e.target.value; const p = e.target.selectionStart; paint(); const f = scr.querySelector('[data-f]'); f.focus(); f.setSelectionRange(p, p); });
  addEventListener('keydown', e => { if (e.key !== 'Escape') return; if (cur !== 'echap') back(); else big(false); });

  /* ---- taille : la scène garde sa composition 960 x 540 à toute échelle ---- */
  const stage = $('#stage'), hold = $('#hold'); let isBig = false;
  function fit() {
    if (!isBig) { const k = hold.clientWidth / 960; stage.style.cssText = `height:${540 * k}px`; scr.style.transform = `scale(${k})`; return; }
    const W = innerWidth, H = innerHeight, turn = H > W, a = turn ? H : W, b = turn ? W : H, k1 = Math.min((a - 92) / 960, b / 540), k2 = Math.min(a / 960, (b - 56) / 540), k = Math.max(k1, k2), w = 960 * k, h = 540 * k;
    /* une bande reste libre pour « Fermer » : rien ne recouvre la scène */
    stage.style.cssText = ''; scr.style.transform = turn ? `translate(${(W + h) / 2}px,0) rotate(90deg) scale(${k})` : k1 > k2 ? `translate(0,${(H - h) / 2}px) scale(${k})` : `translate(${(W - w) / 2}px,0) scale(${k})`;
  }
  function big(on) { isBig = on; document.body.classList.toggle('big', on); fit(); $('#close').hidden = !on; }
  const ro = new ResizeObserver(fit); ro.observe(hold); addEventListener('resize', fit);
  $('#grand').addEventListener('click', () => big(true)); $('#close').addEventListener('click', () => big(false));
  /* sur un téléphone tenu droit la scène est trop petite pour être touchée : le premier appui l'agrandit */
  scr.addEventListener('click', e => { if (!isBig && hold.clientWidth < 560) { e.stopPropagation(); e.preventDefault(); big(true); } }, true);

  /* ---- toutes les scènes, en petit et pour de vrai ---- */
  const mini = id => `<div class="mini"><div class="fr" aria-hidden="true" inert><div class="${cls(id, fresh(id))}">${frame(id, fresh(id))}</div></div><button data-go="${id}">${label[id] || S[id].name}</button></div>`;
  $('#menu').innerHTML = TABS.map(mini).join(''); $('#blocs').innerHTML = BLOCS.map(mini).join('');
  const sizes = () => document.querySelectorAll('.mini .fr').forEach(f => { f.firstChild.style.transform = `scale(${f.clientWidth / 960})`; });
  const ro2 = new ResizeObserver(sizes); ro2.observe($('#menu')); sizes();
  document.addEventListener('click', e => { const b = e.target.closest('[data-go]'); if (!b) return; open(b.dataset.go); if (hold.clientWidth < 560) big(true); else $('#hold').scrollIntoView({ behavior: calm ? 'auto' : 'smooth', block: 'start' }); });
  st.echap = {}; paint(); fit();
})();
