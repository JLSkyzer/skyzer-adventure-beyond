'use strict';
/* L'Entrepôt, le film. Le moteur : liste des vignettes, rendu, aperçu, planches de relecture, encodage.
   film.html                aperçu : lecture, curseur, ?t=125 pour partir d'un instant
   film.html?mission=…      conduit par rendre.mjs (planches, contrôle, sons, film) */
const LARG = 1920, HAUT = 1080, IPS = 60;
const CHAPITRES = ["L'Entrepôt", 'Les racks', 'Les autres racks', 'Rails et câbles', 'Le Porteur', "Demander et voir", 'Circuler', 'Ranger tout seul', 'Fabriquer', 'Automatiser', 'Le trop-plein', 'À distance', "L'énergie", 'Tout est relié', "L'Entrepôt"];
const VIGNETTES = [];
/* ch : chapitre. d : durée en s. o : réglages du plateau. f(P) construit et rend { cam(t), sur(g, t) }. */
function vignette(ch, titre, phrase, d, o, f) { const p = VIGNETTES[VIGNETTES.length - 1]; VIGNETTES.push({ ch, titre, phrase, d, o, f, t0: p ? p.t0 + p.d : 0, n: VIGNETTES.length }); }
const duree = () => { const v = VIGNETTES[VIGNETTES.length - 1]; return v.t0 + v.d; };

/* ---------- Caméra ---------- */
/* plan([[t, px, py, pz, cx, cy, cz, focale], …]) : passage doux par toutes les poses, sans à-coup. */
function plan(K, molle = .55) {
  const n = K.length, dim = 8, V = K.map(k => { const q = k.slice(0, dim); while (q.length < dim) q.push(34); return q; });
  const pente = (i, j) => { if (n < 2) return 0; const s = a => (V[a + 1][j] - V[a][j]) / (V[a + 1][0] - V[a][0]); if (i === 0) return s(0) * molle; if (i === n - 1) return s(n - 2) * molle; const a = s(i - 1), b = s(i); return a * b <= 0 ? 0 : 2 * a * b / (a + b); };
  return t => {
    let i = 0; while (i < n - 2 && t > V[i + 1][0]) i++; const j = Math.min(i + 1, n - 1), h = V[j][0] - V[i][0] || 1, u = borne((t - V[i][0]) / h), r = [];
    for (let k = 1; k < dim; k++) r.push(i === j ? V[i][k] : (2 * u ** 3 - 3 * u * u + 1) * V[i][k] + (u ** 3 - 2 * u * u + u) * h * pente(i, k) + (3 * u * u - 2 * u ** 3) * V[j][k] + (u ** 3 - u * u) * h * pente(j, k)); return { p: r.slice(0, 3), c: r.slice(3, 6), f: r[6] };
  };
}
/* Position d'un acteur lissée sur une demi-seconde de part et d'autre : la caméra n'épouse pas les à-coups. */
const lisse = (f, t, w = .5) => { const s = [0, 0, 0]; let q = 0; for (let i = -6; i <= 6; i++) { const k = 1 - Math.abs(i) / 7, p = f(t + i / 6 * w); q += k; for (let j = 0; j < 3; j++) s[j] += p[j] * k; } return s.map(v => v / q); };
/* Suit un acteur : décalage de la caméra et du regard, qui peuvent glisser de d0 à d1. */
const suivre = (a, d0, d1, c0 = [0, .8, 0], c1 = c0, f = 34, T = 5, w = .5) => t => { const p = lisse(k => a.pos(k), t, w), k = doux(t / T); return { p: p.map((v, i) => v + mel(d0[i], d1[i], k)), c: p.map((v, i) => v + mel(c0[i], c1[i], k)), f: Array.isArray(f) ? mel(f[0], f[1], k) : f }; };

/* ---------- Rendu ---------- */
let gl, cam, toileFin, ctx, cible, flou = [], passe, pBrill, pFlou, pFin, ECH = 1, courant = null;
function prepare(ech = 1) {
  ECH = ech; gl = new THREE.WebGLRenderer({ antialias: false, powerPreference: 'high-performance', preserveDrawingBuffer: true }); gl.setPixelRatio(1); gl.setSize(LARG * Math.min(1, ech), HAUT * Math.min(1, ech), false);
  gl.shadowMap.enabled = true; gl.shadowMap.type = THREE.PCFSoftShadowMap; cam = new THREE.PerspectiveCamera(34, LARG / HAUT, .08, 900);
  toileFin = document.getElementById('image'); toileFin.width = LARG; toileFin.height = HAUT; ctx = toileFin.getContext('2d', { alpha: false });
  const w = Math.round(LARG * ech), h = Math.round(HAUT * ech); cible = new THREE.WebGLMultisampleRenderTarget(w, h, { minFilter: THREE.LinearFilter, magFilter: THREE.LinearFilter, format: THREE.RGBAFormat }); cible.samples = 4;
  for (const d of [4, 4, 12, 12]) flou.push(new THREE.WebGLRenderTarget(LARG / d, HAUT / d, { minFilter: THREE.LinearFilter, magFilter: THREE.LinearFilter, depthBuffer: false }));
  const vs = 'varying vec2 u;void main(){u=uv;gl_Position=vec4(position.xy,0.,1.);}', ps = (f, un) => new THREE.ShaderMaterial({ vertexShader: vs, fragmentShader: 'varying vec2 u;' + f, uniforms: un, depthTest: false, depthWrite: false });
  // Halo : ne garde que ce qui est à la fois vif et coloré (lampes, écrans, yeux des robots).
  pBrill = ps('uniform sampler2D a;void main(){vec3 c=texture2D(a,u).rgb;float m=max(c.r,max(c.g,c.b)),n=min(c.r,min(c.g,c.b));float k=smoothstep(.82,1.,m)*smoothstep(.35,.75,(m-n)/max(m,.001));gl_FragColor=vec4(c*k,1.);}', { a: { value: null } });
  pFlou = ps('uniform sampler2D a;uniform vec2 d;void main(){vec3 s=texture2D(a,u).rgb*.227;s+=(texture2D(a,u+d*1.385).rgb+texture2D(a,u-d*1.385).rgb)*.316;s+=(texture2D(a,u+d*3.231).rgb+texture2D(a,u-d*3.231).rgb)*.0703;gl_FragColor=vec4(s,1.);}', { a: { value: null }, d: { value: new THREE.Vector2() } });
  pFin = ps('uniform sampler2D a,b,c;void main(){vec3 x=texture2D(a,u).rgb;x+=texture2D(b,u).rgb*.38+texture2D(c,u).rgb*.42;vec2 v=u-.5;x*=1.-dot(v,v)*.42;x=mix(vec3(dot(x,vec3(.3,.59,.11))),x,1.08);gl_FragColor=vec4(x,1.);}', { a: { value: null }, b: { value: null }, c: { value: null } });
  passe = { s: new THREE.Scene(), c: new THREE.OrthographicCamera(-1, 1, 1, -1, 0, 1), m: new THREE.Mesh(new THREE.PlaneGeometry(2, 2), pFin) }; passe.m.frustumCulled = false; passe.s.add(passe.m);
}
const tire = (m, vers) => { passe.m.material = m; gl.setRenderTarget(vers); gl.render(passe.s, passe.c); };
function entreEnScene(v) {
  if (courant && courant.v === v) return courant; if (courant) courant.P.jette();
  const P = new Plateau(v.o), r = v.f(P) || {}; P.fini(); const q = P.lum, s = LUM.soleil, n = new THREE.Vector3(...q.dir).normalize().multiplyScalar(45);
  LUM.hemi.intensity = q.hemi; s.intensity = q.soleil; LUM.contre.intensity = q.contre; s.position.set(q.cible[0] + n.x, q.cible[1] + n.y, q.cible[2] + n.z); s.target.position.set(...q.cible); LUM.contre.position.set(-n.x, 14, -n.z);
  Object.assign(s.shadow.camera, { left: -q.r, right: q.r, top: q.r, bottom: -q.r, near: 1, far: 110 }); s.shadow.camera.updateProjectionMatrix(); LUM.p1.intensity = LUM.p2.intensity = 0;
  for (const [l, k] of [[LUM.p1, q.p1], [LUM.p2, q.p2]]) if (k) { l.position.set(k[0], k[1], k[2]); l.intensity = k[3]; l.color.set(k[4]); l.distance = k[5] || 9; } P.s.add(LUM.hemi, s, s.target, LUM.contre, LUM.p1, LUM.p2);
  return courant = { v, P, r };
}
const _v = new THREE.Vector3();
const projette = p => { _v.set(...p).project(cam); return [(_v.x * .5 + .5) * LARG, (-_v.y * .5 + .5) * HAUT, _v.z < 1 && _v.z > -1]; };
function image(T) {
  T = borne(T, 0, duree() - 1e-4); const v = VIGNETTES.find(q => T < q.t0 + q.d), t = T - v.t0, { P, r } = entreEnScene(v);
  if (r.avant) r.avant(t); P.maj(t); const k = r.cam(t); cam.position.set(...k.p); cam.up.set(0, 1, 0); if (k.haut) cam.up.set(...k.haut); cam.lookAt(...k.c); if (cam.fov !== k.f) { cam.fov = k.f; cam.updateProjectionMatrix(); } P.ciel.position.set(...k.p); cam.updateMatrixWorld();
  gl.setRenderTarget(cible); gl.render(P.s, cam); pBrill.uniforms.a.value = cible.texture; tire(pBrill, flou[0]);
  const f = (a, b, x, y) => { pFlou.uniforms.a.value = flou[a].texture; pFlou.uniforms.d.value.set(x, y); tire(pFlou, flou[b]); }; f(0, 1, 4 / LARG, 0); f(1, 0, 0, 4 / HAUT); f(0, 2, 12 / LARG, 0); f(2, 3, 0, 12 / HAUT); f(3, 2, 20 / LARG, 0); f(2, 3, 0, 20 / HAUT);
  pFin.uniforms.a.value = cible.texture; pFin.uniforms.b.value = flou[0].texture; pFin.uniforms.c.value = flou[3].texture; tire(pFin, null);
  const g = ctx; g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = 1; g.imageSmoothingEnabled = true; g.drawImage(gl.domElement, 0, 0, LARG, HAUT);
  for (const e of P.etq) { const a = doux(entre(t, e.a, e.a + .25)) * (1 - doux(entre(t, e.b - .25, e.b))); if (a <= 0) continue; const [x, y, ok] = projette(typeof e.p === 'function' ? e.p(t) : e.p); if (ok && x > -60 && x < LARG + 60 && y > 0 && y < HAUT) etiquette(g, e.txt, x, y, a, e.coul); }
  if (r.sur) { g.save(); r.sur(g, t); g.restore(); }
  for (const [a, b, s] of r.accel || []) badge(g, s || '× 3', vaEtVient(t, a, b, .2));
  const L = r.textes || (v.titre ? [[.1, v.d, v.titre, v.phrase]] : []); for (const [a, b, x, y] of L) bandeau(g, x, y, vaEtVient(t, a, b, .28));
  if (r.onglet !== false) { const av = VIGNETTES[v.n - 1], ap = VIGNETTES[v.n + 1]; onglet(g, v.ch + ' · ' + CHAPITRES[v.ch], (av && av.ch === v.ch ? 1 : sort(entre(t, .15, .5)))); }
  const av = VIGNETTES[v.n - 1], ap = VIGNETTES[v.n + 1]; let n = 0; if (!av || av.ch !== v.ch || v.o.ouvre) n = 1 - doux(t / .35); if (!ap || ap.ch !== v.ch || ap.o.ouvre) n = Math.max(n, doux((t - v.d + .3) / .3)); if (r.noir) n = Math.max(n, r.noir(t));
  if (n > 0) { g.fillStyle = `rgba(5,5,15,${n})`; g.fillRect(0, 0, LARG, HAUT); }
}

/* ---------- Contrôle : les règles du monde, vérifiées par le calcul ---------- */
function controle(v) {
  const { P } = entreEnScene(v), D = [], dit = (t, s) => { const k = `${v.n} « ${v.titre || CHAPITRES[v.ch]} » ` + s; if (!D.some(d => d.k === k)) D.push({ k, t: +t.toFixed(2) }); };
  if (v.o.libre) return D;
  for (const q of P.sons) if (['ventouse', 'main', 'palier', 'alerte'].includes(q.n) && q.t > v.d) dit(v.d, `un geste (${q.n}) tombe à ${q.t.toFixed(2)} s, après la fin (${v.d} s)`);
  for (const [x, y, z, d, q] of P.besoins) { const [a, b] = VERS[d]; let ok = false; for (let n = 0; n <= 15 && !ok; n++) ok = P.voie.has([x + a, y - n, z + b].join()); if (!ok) dit(0, `${q} en ${x},${y},${z} sans rail vers ${d}`); }
  for (let t = 0; t < v.d; t += .05) {
    P.robots.forEach((r, i) => {
      if (r.o.libre) return; const [x, y, z] = r.pos(t), h = r.h.a(t);
      for (const [a, b] of [[Math.floor(x + .02), Math.floor(z + .02)], [Math.ceil(x - .02), Math.ceil(z - .02)]]) if (!P.voie.has([a, Math.round(y), b].join()) && !P.voie.has([a, 'p', b].join()) && !(r.o.ascenseur && r.o.ascenseur(a, y, b))) dit(t, `robot ${i} hors rail en ${x.toFixed(1)},${y.toFixed(1)},${z.toFixed(1)}`);
      for (let n = 0; n <= Math.ceil(h + .3) - 1; n++) { const q = P.occ.get([Math.round(x), Math.round(y) + n, Math.round(z)].join()); if (q && q !== 'garage' && q !== 'porte') dit(t, `robot ${i} dans un ${q}`); }
      if (h > REPOS + .3 && Math.hypot(...r.pos(t + .02).map((k, j) => k - r.pos(t - .02)[j])) > .012 && !r.o.ascenseur) dit(t, `robot ${i} roule mât levé`);
      P.robots.forEach((s, j) => { if (j > i && !s.o.libre) { const q = s.pos(t), d = Math.max(Math.abs(q[0] - x), Math.abs(q[2] - z)); if (Math.abs(q[1] - y) < 1 && d < .92) dit(t, `robots ${i} et ${j} se touchent (${d.toFixed(2)})`); } });
      P.gens.forEach(j => { if (j.siege) return; const q = j.pos(t); if (Math.abs(q[1] - y) < 1.5 && Math.hypot(q[0] - x, q[2] - z) < .68) dit(t, `robot ${i} touche le joueur`); });
    });
    for (const j of P.gens) { if (j.siege && t >= j.siege.a && t < j.siege.b) continue; const [x, y, z] = j.pos(t); for (const a of [-.22, .22]) for (const b of [-.22, .22]) for (const n of [0, 1]) { const q = P.occ.get([Math.round(x + a), Math.round(y) + n, Math.round(z + b)].join()); if (q) dit(t, `joueur dans un ${q} en ${x.toFixed(1)},${z.toFixed(1)}`); } }
  } return D;
}

/* ---------- Missions confiées par rendre.mjs ---------- */
const Q = new URLSearchParams(location.search), envoie = (u, b) => fetch(u, { method: 'POST', body: b }), dit = s => envoie('/journal', typeof s === 'string' ? s : JSON.stringify(s));
const pause = ms => new Promise(r => setTimeout(r, ms));
async function planche(L, nom, col = 4, l = 480) {
  const h = l * 9 / 16, n = 20; for (let p = 0; p * n < L.length; p++) {
    const S = L.slice(p * n, (p + 1) * n), c = toile(col * l, Math.ceil(S.length / col) * h), g = c.getContext('2d'); g.imageSmoothingEnabled = true; g.imageSmoothingQuality = 'high';
    for (let i = 0; i < S.length; i++) { image(S[i]); const x = i % col * l, y = (i / col | 0) * h; g.drawImage(toileFin, x, y, l, h); g.fillStyle = '#000c'; g.fillRect(x, y + h - 20, 92, 20); g.fillStyle = '#ff0'; g.font = '15px monospace'; g.fillText(S[i].toFixed(2), x + 4, y + h - 5); await pause(+Q.get('pause') || 30); }
    await envoie(`/image?nom=${nom}-${String(p).padStart(2, '0')}.jpg`, await new Promise(r => c.toBlob(r, 'image/jpeg', .9)));
  }
}
async function filme(a, b, nom) {                                   // encode [a, b[ en H.264 brut et l'envoie au serveur
  let tas = [], poids = 0, envoi = Promise.resolve(), erreur = null, recu = 0; const vide = () => { const B = new Blob(tas); tas = []; poids = 0; envoi = envoi.then(() => envoie('/flux?nom=' + nom, B)); };
  const enc = new VideoEncoder({ output: c => { const u = new Uint8Array(c.byteLength); c.copyTo(u); tas.push(u); poids += u.length; recu++; if (poids > 6e6) vide(); }, error: e => erreur = e });
  const cf = { codec: 'avc1.64002a', width: LARG, height: HAUT, bitrate: 26e6, framerate: IPS, avc: { format: 'annexb' }, hardwareAcceleration: Q.get('enc') || 'prefer-hardware', latencyMode: 'quality' }; let s = null; for (const [acc, c] of [[cf.hardwareAcceleration, cf.codec], ['prefer-software', cf.codec], ['prefer-software', 'avc1.42002a'], ['no-preference', 'avc1.42002a']]) { Object.assign(cf, { hardwareAcceleration: acc, codec: c }); s = await VideoEncoder.isConfigSupported(cf); if (s.supported) break; }
  if (!s.supported) throw Error('encodeur H.264 refusé'); await dit(`encodeur ${cf.codec} ${cf.hardwareAcceleration}`); enc.configure(cf);
  const n0 = Math.round(a * IPS), n1 = Math.round(b * IPS), pas = 1000 / (+Q.get('ips') || 45); let der = performance.now(); const t0 = der;
  for (let n = n0; n < n1; n++) {
    image((n + .001) / IPS); const f = new VideoFrame(toileFin, { timestamp: (n - n0) * 1e6 / IPS, duration: 1e6 / IPS }); enc.encode(f, { keyFrame: (n - n0) % 120 === 0 }); f.close(); if (erreur) throw erreur;
    while (enc.encodeQueueSize > 6) await pause(4); const now = performance.now(), r = pas - (now - der); await pause(Math.max(0, r)); der = performance.now(); if (n % 600 === 0) dit(`${nom} ${((n - n0) / (n1 - n0) * 100).toFixed(0)} % (${((n - n0) / ((der - t0) / 1000)).toFixed(0)} i/s)`);
  }
  await enc.flush(); vide(); await envoi; if (recu !== n1 - n0) throw Error(`${recu} images encodées sur ${n1 - n0}`); await dit(`${nom} fini : ${recu} images`);
}
function sonsDuFilm() {
  const S = []; for (const v of VIGNETTES) { const { P } = entreEnScene(v), g = v.o.volume === undefined ? 1 : v.o.volume; for (const s of P.sons) if (s.t < v.d && s.t + (s.d || 0) > 0) { const q = { ...s, t: +(v.t0 + s.t).toFixed(3), fin: +(v.t0 + v.d).toFixed(3), g }; S.push(q); } }
  return { duree: duree(), chapitres: VIGNETTES.filter((v, i) => !i || VIGNETTES[i - 1].ch !== v.ch).map(v => ({ ch: v.ch, nom: CHAPITRES[v.ch], t: v.t0 })), vignettes: VIGNETTES.map(v => ({ n: v.n, ch: v.ch, titre: v.titre, t: v.t0, d: v.d })), sons: S };
}
async function polices() { await Promise.all(['600 40px Cinzel', '500 40px Inter', '600 40px Inter', '700 40px Inter'].map(f => document.fonts.load(f, 'éàçœÉ⟡×'))); await document.fonts.ready; if (!document.fonts.check('600 40px Cinzel') || !document.fonts.check('500 40px Inter')) throw Error('polices absentes'); }
async function mission() {
  await polices(); prepare(+Q.get('ech') || 1); const i = gl.getContext().getExtension('WEBGL_debug_renderer_info'); await dit('Carte : ' + gl.getContext().getParameter(i.UNMASKED_RENDERER_WEBGL) + ' ; durée ' + duree().toFixed(1) + ' s');
  const m = Q.get('mission'), V = Q.get('v') ? Q.get('v').split(',').flatMap(s => { const [a, b] = s.split('-').map(Number); return VIGNETTES.slice(a, (b === undefined ? a : b) + 1); }) : VIGNETTES;
  if (m === 'planche') { const L = Q.get('t') ? Q.get('t').split(',').map(Number) : []; if (!L.length) for (const v of V) { const p = +Q.get('pas') || 1; for (let t = Math.min(.5, p / 2); t < v.d; t += p) L.push(v.t0 + t); } await planche(L, Q.get('nom') || 'planche', +Q.get('col') || 4, +Q.get('l') || 480); }
  if (m === 'controle') { let n = 0; for (const v of V) { const D = controle(v); n += D.length; for (const d of D) await dit(`  ! t=${d.t} (film ${(v.t0 + d.t).toFixed(1)}) ${d.k}`); } await dit(`Contrôle : ${n} défaut(s) sur ${V.length} vignettes`); }
  if (m === 'sons') await envoie('/sons', JSON.stringify(sonsDuFilm()));
  if (m === 'film') { const [a, b] = Q.get('bornes').split('-').map(Number); await filme(a, b, Q.get('nom')); }
  await envoie('/fin', 'ok');
}
async function apercu() {
  await polices(); prepare(1); const b = document.getElementById('barre'), h = document.getElementById('heure'), j = document.getElementById('jouer'); document.getElementById('commandes').hidden = false; b.max = duree(); let t = +Q.get('t') || 0, joue = false, der = 0;
  const v = () => { image(t); b.value = t; const q = VIGNETTES.find(k => t < k.t0 + k.d); h.textContent = `${t.toFixed(2)} s, vignette ${q ? q.n : ''}`; }; b.oninput = () => { t = +b.value; v(); }; j.onclick = () => { joue = !joue; j.textContent = joue ? 'Pause' : 'Lire'; der = performance.now(); if (joue) requestAnimationFrame(boucle); };
  const boucle = n => { if (!joue) return; t += Math.min(.1, (n - der) / 1000); der = n; if (t >= duree()) t = 0; v(); requestAnimationFrame(boucle); }; v();
}
window.addEventListener('load', () => { (Q.get('mission') ? mission() : apercu()).catch(async e => { console.error(e); await dit('ERREUR ' + (e.stack || e)); await envoie('/fin', 'erreur'); }); });
