// node --test tools/branding/test_derive_layers.mjs
// Le classement se teste sur un SVG réduit ; les contrôles des sorties lisent art/loading (versionné).
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { classer, elements, fraction, manifest } from './derive_layers.mjs';

const SORTIE = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../art/loading');
const SVG = `<?xml version="1.0"?><svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 680 382"><title>t</title>
<rect width="680" height="382" fill="#0d0d28"/>
<polygon points="0,0 1,1 2,2" fill="#5DCAA5" opacity="0.05"/>
<line x1="408" y1="46" x2="455" y2="26" stroke="white"/>
<g fill="white"><circle cx="1" cy="1" r="1"/><circle cx="2" cy="2" r="1"/><circle cx="3" cy="3" r="1"/><circle cx="4" cy="4" r="1"/></g>
<ellipse cx="568" cy="70" rx="82" ry="18" fill="none" stroke="#7F77DD"/>
<circle cx="568" cy="70" r="52" fill="#100e34"/>
<ellipse cx="568" cy="84" rx="44" ry="8" fill="#1e1c54"/>
<path d="M0,382 L0,228 Z" fill="#0b0b22"/><path d="M0,382 L0,262 Z" fill="#090918"/>
<rect x="105" y="225" width="11" height="69" stroke="#1a1838"/>
<path d="M0,382 L0,292 Z" fill="#070712"/>
<circle cx="280" cy="282" r="55" fill="#1D9E75"/>
<rect y="308" width="680" height="74" fill="#040410"/>
<text x="195" y="128">SKYZER</text></svg>`;

test('classement des éléments', () => {
  const g = classer(SVG);
  assert.equal(g.stars_a.length + g.stars_b.length + g.stars_c.length, 4);
  assert.equal(g.stars_a.length, 2);
  assert.equal(g.ridge_far.length, 1);
  assert.equal(g.ridge_near.length, 1);
  assert.equal(g.planet_ring.length, 1);
  assert.equal(g.planet.length, 2);
  assert.equal(g.seve_glow.length, 1);
  assert.equal(g.seve_light.length, 1);
  assert.equal(g.ruins.length, 1);
  assert.equal(g.ground.length, 1);
  assert.ok(Object.values(g).every((l) => l.every((e) => e.tag !== 'text')));
  assert.equal(elements(SVG).filter((e) => e.tag === 'text').length, 1);
});

test('pivot de la planète en fraction de l’image', () => {
  const [x, y] = fraction(340, 191);
  assert.ok(Math.abs(x - 0.5) < 0.001 && Math.abs(y - 0.5) < 0.001);
});

test('manifeste écrit', () => {
  const m = JSON.parse(fs.readFileSync(path.join(SORTIE, 'manifest.json'), 'utf8'));
  assert.deepEqual(m, manifest());
  assert.equal(m.layers[0].file, 'sky.png');
  for (const l of m.layers) assert.ok(fs.existsSync(path.join(SORTIE, 'layers', l.file)), l.file);
});

test('poids total sous 8 Mio', () => {
  const dir = path.join(SORTIE, 'layers');
  const total = fs.readdirSync(dir).reduce((n, f) => n + fs.statSync(path.join(dir, f)).size, 0);
  assert.ok(total < 8 * 1024 * 1024, String(total));
});
