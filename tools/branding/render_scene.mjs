// Rend la scène d'accueil et de chargement (tools/branding/scene.html) vers art/loading, avec Edge sans fenêtre.
// Usage : node tools/branding/render_scene.mjs
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
export const root = path.join(here, '..', '..');
const outDir = path.join(root, 'art', 'loading');
const edge = process.env.SKYZER_EDGE ?? 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe';

const still = { type: 'none' };
const pulse = (period, min) => ({ type: 'pulse', period, phase: 0, min, max: 1 });
const twinkle = (period, phase) => ({ type: 'twinkle', period, phase, min: 0.45, max: 1 });
const drift = (amplitude, period) => ({ type: 'drift', amplitude, period });
// ordre d'empilement : du fond vers le premier plan
const layers = [
  ['sky', still], ['stars_a', twinkle(3.1, 0)], ['stars_b', twinkle(4.3, 0.33)], ['stars_c', twinkle(5.7, 0.66)],
  ['orbit', still], ['spark', pulse(5, 0.7)], ['limb_glow', pulse(9, 0.75)], ['world', still],
  ['isles_far', drift(5, 100)], ['arch_light', pulse(6, 0.55)], ['arch', still], ['debris', drift(9, 64)],
  ['isle_left', drift(8, 80)],
  ['shooting_star', { type: 'shooting_star', period: 14, duration: 1.2, from: [0.62, 0.06], to: [0.4, 0.2] }],
  ['logo', still],
];

/** Rend tous les calques de scene.html à l'échelle voulue ; rend { id: data:URL }. */
export function renderLayers(scale = 1) {
  const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'skyzer-scene-'));
  const dom = execFileSync(edge, [
    '--headless=new', '--disable-gpu', '--allow-file-access-from-files', `--user-data-dir=${profile}`,
    '--virtual-time-budget=20000', '--dump-dom', pathToFileURL(path.join(here, 'scene.html')).href + '#' + scale,
  ], { encoding: 'utf8', maxBuffer: 512 * 1024 * 1024, timeout: 180000, stdio: ['ignore', 'pipe', 'ignore'] });
  const json = /<pre id="out">(\{[\s\S]*\})<\/pre>/.exec(dom);
  if (!json) throw new Error('la page n’a rien rendu');
  const images = JSON.parse(json[1]);
  if (images.cinzel !== 'ok') throw new Error('police Cinzel absente');
  return images;
}

function main() {
const images = renderLayers();
const layerDir = path.join(outDir, 'layers');
fs.rmSync(layerDir, { recursive: true, force: true });
fs.mkdirSync(layerDir, { recursive: true });
for (const [id] of layers) {
  if (!images[id]) throw new Error(`calque manquant : ${id}`);
  fs.writeFileSync(path.join(layerDir, `${id}.png`), Buffer.from(images[id].split(',')[1], 'base64'));
}
const manifest = {
  version: 1,
  size: [2560, 1440],
  layers: layers.map(([id, anim], z) => ({ id, file: `${id}.png`, z, anim })),
  bar: { y: 0.86, width: 0.46, height: 0.006 },
  quotes: { y: 0.945, intervalMillis: 7000 },
};
fs.writeFileSync(path.join(outDir, 'manifest.json'), JSON.stringify(manifest, null, 2) + '\n');
fs.writeFileSync(path.join(outDir, 'apercu.html'), `<!DOCTYPE html><meta charset="utf-8"><title>Aperçu de la scène</title>
<style>html,body{margin:0;background:#04040f}canvas{display:block}</style><canvas id="c"></canvas>
<script>var M=${JSON.stringify(manifest)};</script>
<script src="../../src/main/resources/assets/skyzer_beyond/html/title/scene.js"></script>
<script>skyzerScene.start(document.getElementById('c'), M, 'layers/', true, 0);</script>
`);
const bytes = fs.readdirSync(layerDir).reduce((n, f) => n + fs.statSync(path.join(layerDir, f)).size, 0);
console.log(`${layers.length} calques, ${(bytes / 1048576).toFixed(2)} Mio`);
}

if (process.argv[1] === fileURLToPath(import.meta.url)) main();
