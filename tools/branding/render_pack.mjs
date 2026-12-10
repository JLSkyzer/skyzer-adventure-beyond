// Déclinaisons de la scène pour le pack (art/pack) : fond 4K, titre, icône, bannière. Rien n'est installé dans l'instance.
// Usage : node tools/branding/render_pack.mjs   (ImageMagick « magick » dans le PATH)
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { renderLayers, root } from './render_scene.mjs';

const out = path.join(root, 'art', 'pack');
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'skyzer-pack-'));
const images = renderLayers(1.5);
const file = (id) => path.join(tmp, id + '.png');
for (const [id, url] of Object.entries(images)) {
  if (url.startsWith('data:')) fs.writeFileSync(file(id), Buffer.from(url.split(',')[1], 'base64'));
}
const magick = (...args) => execFileSync('magick', args);
const scene = ['sky', 'stars_a', 'stars_b', 'stars_c', 'orbit', 'spark', 'limb_glow', 'world', 'isles_far',
  'arch_light', 'arch', 'debris', 'isle_left'];

fs.mkdirSync(out, { recursive: true });
const background = path.join(out, 'background_4k.png');
magick(file(scene[0]), ...scene.slice(1).flatMap((id) => [file(id), '-composite']), '-strip', background);
magick(file('logo'), '-trim', '+repage', '-resize', '3550x840', '-background', 'none', '-gravity', 'center',
  '-extent', '3750x938', '-strip', path.join(out, 'title.png'));
magick('-background', 'none', '-density', '600', path.join(root, 'branding', 'logo.svg'), '-resize', '400x400', '-strip',
  path.join(out, 'logo.png'));
// bannière verticale : l'Arche et l'étincelle, le titre dans le ciel au-dessus
magick(background, '-crop', '1082x2160+2720+0', '+repage', '-resize', '860x1717!',
  '(', path.join(out, 'title.png'), '-resize', '800x', ')', '-gravity', 'north', '-geometry', '+0+150', '-composite',
  '-strip', path.join(out, 'banner.png'));
fs.rmSync(tmp, { recursive: true, force: true });
console.log('art/pack : ' + fs.readdirSync(out).join(', '));
