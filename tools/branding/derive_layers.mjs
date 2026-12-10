// Dérive les calques PNG de la scène de chargement depuis les SVG du pack (M10, §13.1).
// Usage : node tools/branding/derive_layers.mjs "<dossier branding du pack>" art/loading
// Prérequis : ImageMagick 7 (délégué RSVG) et Microsoft Edge (logo en Cinzel). Aucun accès réseau.
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

export const SIZE = [2560, 1440];
const VIEW = [680, 382];
const EDGE = 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe';
const FONT = path.resolve(path.dirname(fileURLToPath(import.meta.url)),
  '../../src/main/resources/assets/skyzer_beyond/html/kit/fonts/cinzel-wght.ttf');

/** Éléments de premier niveau du SVG, dans l'ordre du document ; le groupe d'étoiles est déplié. */
export function elements(svg) {
  const body = svg.replace(/<\?xml[^>]*>/, '').replace(/<!--[\s\S]*?-->/g, '')
    .replace(/<title>[\s\S]*?<\/title>/, '').replace(/^[\s\S]*?<svg[^>]*>/, '').replace(/<\/svg>\s*$/, '');
  const out = [];
  const re = /<g fill="white">([\s\S]*?)<\/g>|<text[\s\S]*?<\/text>|<(\w+)\s[^>]*\/>/g;
  let m;
  while ((m = re.exec(body)) !== null) {
    if (m[1] !== undefined) {
      for (const c of m[1].match(/<circle\s[^>]*\/>/g) || []) out.push({ tag: 'circle', star: true, src: c });
    } else if (m[2] !== undefined) {
      out.push({ tag: m[2], src: m[0] });
    } else {
      out.push({ tag: 'text', src: m[0] });
    }
  }
  return out;
}

const attr = (e, name) => { const m = e.src.match(new RegExp('\\s' + name + '="([^"]*)"')); return m ? m[1] : null; };
const num = (e, name) => parseFloat(attr(e, name) ?? '0');
const isGlow = (c) => /^#(5dcaa5|1d9e75|7f77dd|afa9ec|c9b8ff)$/i.test(c || '');

/** Classe chaque élément dans un calque. Les textes (filigrane) sont exclus : le logo est un calque à part. */
export function classer(svg) {
  const g = {
    sky: [], seve_glow: [], stars_a: [], stars_b: [], stars_c: [], planet_ring: [], planet: [],
    ridge_far: [], ridge_mid: [], ruins: [], ridge_near: [], seve_light: [], ground: [], shooting_star: [],
  };
  let star = 0;
  let rects = 0;
  let ridge = 0;
  for (const e of elements(svg)) {
    if (e.tag === 'text') continue;
    if (e.star) { g[['stars_a', 'stars_b', 'stars_c'][star++ % 3]].push(e); continue; }
    if (e.tag === 'rect' && rects < 3 && attr(e, 'width') === '680' && attr(e, 'y') !== '308') { rects++; g.sky.push(e); continue; }
    if (e.tag === 'polygon' && isGlow(attr(e, 'fill'))) { g.seve_glow.push(e); continue; }
    // Les traînées fixes du ciel restent dans le fond (fidélité) ; la plus longue donne l'étoile filante.
    if (e.tag === 'line' && attr(e, 'stroke') === 'white') { g.sky.push(e); g.shooting_star.push(e); continue; }
    if (e.tag === 'ellipse' && attr(e, 'rx') === '82') { g.planet_ring.push(e); continue; }
    if ((e.tag === 'ellipse' || e.tag === 'circle') && Math.abs(num(e, 'cx') - 568) <= 30 && num(e, 'cy') < 100) {
      g.planet.push(e);
      continue;
    }
    if (e.tag === 'path' && /^M0,382 L0,/.test(attr(e, 'd') || '')) {
      g[['ridge_far', 'ridge_mid', 'ridge_near'][ridge++]].push(e);
      continue;
    }
    if (e.tag === 'circle' && isGlow(attr(e, 'fill'))) { g.seve_light.push(e); continue; }
    if (e.tag === 'rect' && attr(e, 'y') === '308') { g.ground.push(e); continue; }
    if (e.tag === 'rect' || e.tag === 'path') { g.ruins.push(e); continue; }
    throw new Error('élément non classé : ' + e.src);
  }
  return g;
}

const svgDoc = (inner, w, h) => `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" `
  + `viewBox="0 0 ${VIEW[0]} ${VIEW[1]}" preserveAspectRatio="xMidYMid slice">${inner}</svg>`;

/** Position en fraction de l'image d'un point du viewBox (cadrage « slice » centré). */
export function fraction(x, y) {
  const s = Math.max(SIZE[0] / VIEW[0], SIZE[1] / VIEW[1]);
  const ox = (SIZE[0] - VIEW[0] * s) / 2;
  const oy = (SIZE[1] - VIEW[1] * s) / 2;
  const r = (v) => Math.round(v * 10000) / 10000;
  return [r((x * s + ox) / SIZE[0]), r((y * s + oy) / SIZE[1])];
}

export function manifest() {
  const layer = (id, z, anim) => ({ id, file: id + '.png', z, anim: anim || { type: 'none' } });
  const twinkle = (period, phase) => ({ type: 'twinkle', period, phase, min: 0.45, max: 1.0 });
  const pulse = { type: 'pulse', period: 6, phase: 0, min: 0.6, max: 1.0 };
  const drift = (amplitude, period) => ({ type: 'drift', amplitude, period });
  return {
    version: 1,
    size: SIZE,
    layers: [
      layer('sky', 0), layer('seve_glow', 1, pulse),
      layer('stars_a', 2, twinkle(3.1, 0)), layer('stars_b', 3, twinkle(4.3, 0.33)),
      layer('stars_c', 4, twinkle(5.7, 0.66)),
      layer('planet_ring', 5), layer('planet', 6, { type: 'rotate', period: 600, from: fraction(568, 70) }),
      layer('ridge_far', 7, drift(6, 90)), layer('ridge_mid', 8, drift(10, 70)), layer('ruins', 9),
      layer('ridge_near', 10, drift(16, 50)), layer('seve_light', 11, pulse), layer('ground', 12),
      layer('shooting_star', 13,
        { type: 'shooting_star', period: 14, duration: 1.2, from: [0.62, 0.06], to: [0.40, 0.20] }),
      layer('logo', 14),
    ],
    bar: { y: 0.86, width: 0.46, height: 0.006 },
    quotes: { y: 0.92, intervalMillis: 7000 },
  };
}

const magick = (args) => execFileSync('magick', args, { stdio: ['ignore', 'pipe', 'pipe'] });
const OPTIM = ['-strip', '-define', 'png:compression-level=9'];

function rasteriser(svg, out, tmp) {
  const f = path.join(tmp, path.basename(out, '.png') + '.svg');
  fs.writeFileSync(f, svg);
  magick(['-background', 'none', f, ...OPTIM, 'PNG32:' + out]);
}

/** Traînée horizontale 256 × 16, tête à droite (le rendu la tourne dans le sens du trajet). */
function etoileFilante(out, tmp) {
  rasteriser('<svg xmlns="http://www.w3.org/2000/svg" width="256" height="16" viewBox="0 0 256 16">'
    + '<defs><linearGradient id="t" gradientUnits="userSpaceOnUse" x1="4" y1="8" x2="250" y2="8">'
    + '<stop offset="0" stop-color="white" stop-opacity="0"/><stop offset="1" stop-color="white" stop-opacity="0.9"/>'
    + '</linearGradient></defs><path d="M4,8 L250,5 L250,11 Z" fill="url(#t)"/>'
    + '<circle cx="249" cy="8" r="4" fill="white"/></svg>', out, tmp);
}

/** Logo du pack, rendu avec la Cinzel du kit (le SVG la demandait à un service distant : retiré). */
function logo(brandingDir, out, tmp) {
  const svg = fs.readFileSync(path.join(brandingDir, 'title.svg'), 'utf8')
    .replace(/<\?xml[^>]*>/, '').replace(/<style>[\s\S]*?<\/style>/g, '')
    .replace(/width="1200" height="300"/, 'width="1400" height="350"');
  const html = '<!DOCTYPE html><meta charset="utf-8"><style>@font-face{font-family:\'Cinzel\';src:url(\''
    + pathToFileURL(FONT).href + '\');font-weight:400 900}html,body{margin:0;background:transparent;overflow:hidden}'
    + 'svg{display:block}</style>' + svg;
  const page = path.join(tmp, 'logo.html');
  fs.writeFileSync(page, html);
  const shot = path.join(tmp, 'logo-1400.png');
  execFileSync(EDGE, ['--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1',
    '--user-data-dir=' + path.join(tmp, 'edge'), '--host-resolver-rules=MAP * ~NOTFOUND',
    '--default-background-color=00000000', '--virtual-time-budget=3000', '--window-size=1400,350',
    '--screenshot=' + shot, pathToFileURL(page).href], { stdio: 'ignore', timeout: 60000 });
  // centre du logo à 27 % de la hauteur de la scène
  const y = Math.round(SIZE[1] * 0.27 - 175);
  magick(['-size', SIZE.join('x'), 'xc:none', shot, '-geometry', `+${(SIZE[0] - 1400) / 2}+${y}`, '-composite',
    ...OPTIM, 'PNG32:' + out]);
}

function apercu(out) {
  const m = JSON.stringify(manifest());
  fs.writeFileSync(out, `<!DOCTYPE html><meta charset="utf-8"><title>Aperçu de la scène (provisoire)</title>
<style>html,body{margin:0;background:#04040f}canvas{display:block}</style><canvas id="c"></canvas>
<script>var M=${m};</script>
<script src="../../src/main/resources/assets/skyzer_beyond/html/title/scene.js"></script>
<script>skyzerScene.start(document.getElementById('c'), M, 'layers/', true, 0);</script>
`);
}

export function main(brandingDir, outDir) {
  const svg = fs.readFileSync(path.join(brandingDir, 'background_4k.svg'), 'utf8');
  const groups = classer(svg);
  const layers = path.join(outDir, 'layers');
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'skyzer-layers-'));
  fs.mkdirSync(layers, { recursive: true });
  for (const [id, list] of Object.entries(groups)) {
    if (id === 'shooting_star') continue;
    let inner = list.map((e) => e.src).join('');
    if (id.startsWith('stars_')) inner = `<g fill="white">${inner}</g>`;
    rasteriser(svgDoc(inner, SIZE[0], SIZE[1]), path.join(layers, id + '.png'), tmp);
  }
  etoileFilante(path.join(layers, 'shooting_star.png'), tmp);
  logo(brandingDir, path.join(layers, 'logo.png'), tmp);
  fs.writeFileSync(path.join(outDir, 'manifest.json'), JSON.stringify(manifest(), null, 2) + '\n');
  apercu(path.join(outDir, 'apercu.html'));
  const ecart = fidelite(brandingDir, outDir, tmp);
  console.log(`écart RMSE normalisé avec background_4k.png : ${ecart}`);
  if (!(ecart <= 0.03)) throw new Error('calques infidèles (RMSE > 0,03) : ne pas les livrer');
}

/** Recompose les calques (sans logo ni étoile filante) et les compare au fond du pack. */
export function fidelite(brandingDir, outDir, tmp) {
  const composed = path.join(tmp, 'recomposition.png');
  const args = ['-size', SIZE.join('x'), 'xc:#04040f'];
  for (const l of manifest().layers) {
    if (l.id === 'logo' || l.id === 'shooting_star') continue;
    args.push(path.join(outDir, 'layers', l.file), '-composite');
  }
  magick([...args, composed]);
  const ref = path.join(tmp, 'reference.png');
  magick([path.join(brandingDir, 'background_4k.png'), '-resize', SIZE.join('x') + '!', ref]);
  let text;
  try {
    text = execFileSync('magick', ['compare', '-metric', 'RMSE', ref, composed, 'null:'],
      { stdio: ['ignore', 'pipe', 'pipe'] }).toString();
  } catch (e) {
    text = e.stderr.toString(); // compare sort en 1 dès que les images diffèrent
  }
  const m = text.match(/\(([\d.e-]+)\)/);
  if (!m) throw new Error('comparaison illisible : ' + text);
  return parseFloat(m[1]);
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const [brandingDir, outDir] = process.argv.slice(2);
  if (!brandingDir || !outDir) {
    console.error('usage : node derive_layers.mjs <dossier branding> <dossier de sortie>');
    process.exit(2);
  }
  main(brandingDir, outDir);
}
