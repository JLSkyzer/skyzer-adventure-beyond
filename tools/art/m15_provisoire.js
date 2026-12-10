// Visuels PROVISOIRES de M15 (en attente de validation de Killian) : textures, modèles GeckoLib et animations des
// Gardiens. Tout est dessiné ici, rien n'est extrait d'un autre mod. Sans dépendance : node tools/art/m15_provisoire.js
// PÉRIMÉ : les visuels des entités et des objets (art/modeles/) sont validés par Killian le 2026-12-10.
// Le script n'écrit plus que les fichiers absents : il n'écrase jamais rien.
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const ASSETS = path.resolve(__dirname, '../../src/main/resources/assets/skyzer_beyond');

// ---------------------------------------------------------------- PNG
const CRC = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
function crc(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = CRC[(c ^ b) & 255] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const body = Buffer.concat([Buffer.from(type), data]);
  const out = Buffer.alloc(body.length + 8);
  out.writeUInt32BE(data.length, 0);
  body.copy(out, 4);
  out.writeUInt32BE(crc(body), body.length + 4);
  return out;
}
class Image {
  constructor(size) { this.size = size; this.data = Buffer.alloc(size * size * 4); }
  set(x, y, c, a = 255) {
    if (x < 0 || y < 0 || x >= this.size || y >= this.size) return;
    this.data.set([c[0], c[1], c[2], a], (y * this.size + x) * 4);
  }
  rect(x, y, w, h, c, a) { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) this.set(i, j, c, a); }
  shape(test, c) { for (let y = 0; y < this.size; y++) for (let x = 0; x < this.size; x++) if (test(x + 0.5, y + 0.5)) this.set(x, y, c); }
  save(file) {
    // les textures de blocs sont définitives (art/modeles/blocs/) : ne jamais en recréer
    if (fs.existsSync(file) || path.basename(path.dirname(file)) === 'block') return;
    const head = Buffer.alloc(13);
    head.writeUInt32BE(this.size, 0);
    head.writeUInt32BE(this.size, 4);
    head.set([8, 6, 0, 0, 0], 8);
    const raw = Buffer.alloc((this.size * 4 + 1) * this.size);
    for (let y = 0; y < this.size; y++) this.data.copy(raw, y * (this.size * 4 + 1) + 1, y * this.size * 4, (y + 1) * this.size * 4);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head),
      chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
  }
}
let seed = 7;
const rnd = n => { seed = (seed * 1103515245 + 12345) % 2147483648; return Math.floor(seed / 2147483648 * n); };
const shade = (c, d) => c.map(v => Math.max(0, Math.min(255, v + d)));
function grain(img, x, y, w, h, c, amp, a) {
  for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) img.set(i, j, shade(c, rnd(amp * 2 + 1) - amp), a);
}

const SAP = [29, 158, 117], SAP_LIGHT = [126, 224, 184], BARK = [74, 58, 42], BRASS = [201, 133, 10], BRASS_LIGHT = [251, 191, 36];
const IRON = [96, 100, 108], DEEP = [46, 46, 54], FUSION = [139, 92, 246], SKY = [120, 205, 235], NIGHT = [30, 30, 66], WHITE = [236, 240, 255];

// ---------------------------------------------------------------- blocs
function block(name, base, draw, alpha) {
  const img = new Image(16);
  grain(img, 0, 0, 16, 16, base, 8, alpha);
  img.rect(0, 0, 16, 1, shade(base, 24)); img.rect(0, 0, 1, 16, shade(base, 24));
  img.rect(0, 15, 16, 1, shade(base, -24)); img.rect(15, 0, 1, 16, shade(base, -24));
  if (draw) draw(img);
  img.save(path.join(ASSETS, 'textures/block', name + '.png'));
}
const rivets = img => { for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) img.set(x, y, BRASS_LIGHT); };
const port = c => img => { rivets(img); img.rect(4, 4, 8, 8, DEEP); img.rect(6, 6, 4, 4, c); img.rect(7, 7, 2, 2, shade(c, 60)); };
block('fusion_casing', DEEP, img => { rivets(img); img.rect(4, 7, 8, 2, IRON); });
block('fusion_mana_port', DEEP, port(SKY));
block('fusion_energy_port', DEEP, port([220, 60, 60]));
block('fusion_item_port', DEEP, port(BRASS));
block('fusion_kinetic_port', DEEP, img => { rivets(img); img.rect(2, 7, 12, 2, BRASS); });
block('fusion_kinetic_port_end', DEEP, img => { rivets(img); img.rect(4, 4, 8, 8, IRON); img.rect(5, 5, 6, 6, [16, 16, 20]); });
const front = glow => img => { rivets(img); img.shape((x, y) => Math.hypot(x - 8, y - 8) < 5, IRON); img.shape((x, y) => Math.hypot(x - 8, y - 8) < 3.4, glow); img.shape((x, y) => Math.hypot(x - 8, y - 8) < 1.5, shade(glow, 80)); };
block('fusion_core_front', DEEP, front([80, 60, 110]));
block('fusion_core_front_formed', DEEP, front(FUSION));
{
  const img = new Image(16);
  img.rect(0, 0, 16, 16, FUSION, 40);
  for (let i = 0; i < 16; i++) { for (const [x, y] of [[i, 0], [i, 15], [0, i], [15, i]]) img.set(x, y, IRON); }
  for (let i = 2; i < 7; i++) img.set(i, 8 - i, WHITE, 150);
  img.save(path.join(ASSETS, 'textures/block/fusion_frame.png'));
}
for (const [family, glow] of [['seve', SAP_LIGHT], ['engrenage', BRASS_LIGHT], ['etoiles', SKY]]) {
  block('arena_core_' + family, [52, 50, 56], img => {
    img.shape((x, y) => Math.abs(x - 8) + Math.abs(y - 8) < 6, shade(glow, -90));
    img.shape((x, y) => Math.abs(x - 8) + Math.abs(y - 8) < 4, glow);
    img.shape((x, y) => Math.abs(x - 8) + Math.abs(y - 8) < 1.5, WHITE);
  });
}

// ---------------------------------------------------------------- objets
function item(name, folder, draw) {
  const img = new Image(16);
  draw(img);
  // contour sombre
  const solid = (x, y) => x >= 0 && y >= 0 && x < 16 && y < 16 && img.data[(y * 16 + x) * 4 + 3] === 255;
  const edge = [];
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    if (!solid(x, y) && (solid(x - 1, y) || solid(x + 1, y) || solid(x, y - 1) || solid(x, y + 1))) edge.push([x, y]);
  }
  for (const [x, y] of edge) img.set(x, y, [24, 20, 32], 254);
  img.save(path.join(ASSETS, 'textures', folder, name + '.png'));
}
const disc = (img, cx, cy, r, c) => img.shape((x, y) => Math.hypot(x - cx, y - cy) < r, c);
const ring = (img, cx, cy, r, t, c) => img.shape((x, y) => { const d = Math.hypot(x - cx, y - cy); return d < r && d > r - t; }, c);
const diamond = (img, cx, cy, rx, ry, c) => img.shape((x, y) => Math.abs(x - cx) / rx + Math.abs(y - cy) / ry < 1, c);
for (const [name, c] of [['seve_heart', SAP], ['gear_heart', BRASS], ['stellar_heart', FUSION]]) {
  item(name, 'item', img => {
    disc(img, 5.5, 6, 3.6, c); disc(img, 10.5, 6, 3.6, c);
    img.shape((x, y) => y > 6 && y < 14 && Math.abs(x - 8) < (14 - y) * 0.85, c);
    disc(img, 5.5, 5, 1.4, shade(c, 80)); diamond(img, 8, 8, 2, 3, shade(c, 50));
  });
}
for (const [name, c] of [['fusion_alloy_ingot', [150, 120, 210]], ['stellar_alloy_ingot', [150, 210, 250]]]) {
  item(name, 'item', img => {
    img.shape((x, y) => y > 5 && y < 12 && x > 2 + (11 - y) * 0.5 && x < 13 + (11 - y) * 0.5, c);
    img.rect(5, 6, 8, 1, shade(c, 60)); img.rect(3, 10, 10, 1, shade(c, -50));
  });
}
item('fusion_engine', 'item', img => {
  ring(img, 8, 8, 6.5, 2.5, IRON); for (const [x, y] of [[7, 0], [7, 14], [0, 7], [14, 7]]) img.rect(x, y, 2, 2, IRON);
  disc(img, 8, 8, 3, FUSION); disc(img, 8, 8, 1.5, WHITE);
});
item('fusion_tank', 'item', img => {
  img.rect(5, 2, 6, 12, IRON); img.rect(4, 4, 8, 2, BRASS); img.rect(4, 11, 8, 2, BRASS); img.rect(6, 6, 4, 5, FUSION); img.rect(6, 6, 1, 5, WHITE);
});
item('fusion_plating', 'item', img => {
  img.rect(3, 3, 10, 10, [120, 118, 150]); img.rect(3, 3, 10, 1, WHITE); img.rect(5, 5, 6, 6, [90, 86, 120]);
  for (const [x, y] of [[4, 4], [11, 4], [4, 11], [11, 11]]) img.set(x, y, BRASS_LIGHT);
});
for (const [name, c] of [['messenger_upgrade_speed_ultimate', SKY], ['messenger_upgrade_cargo_ultimate', BRASS_LIGHT], ['messenger_upgrade_dimensional_ultimate', [200, 120, 250]]]) {
  item(name, 'item', img => {
    img.rect(3, 3, 10, 10, DEEP); img.rect(3, 3, 10, 1, FUSION); img.rect(3, 12, 10, 1, FUSION);
    for (const dy of [0, 3]) for (let i = 0; i < 4; i++) { img.set(8 - i - 1, 5 + dy + i, c); img.set(8 + i, 5 + dy + i, c); }
  });
}
item('sap_talisman', 'item', img => { ring(img, 8, 4, 3, 1, BRASS); diamond(img, 8, 10, 4, 5, SAP); diamond(img, 7, 9, 1.5, 2, SAP_LIGHT); });
item('gear_bracer', 'item', img => { img.rect(4, 3, 8, 10, BRASS); img.rect(4, 5, 8, 1, BRASS_LIGHT); disc(img, 8, 9, 3, IRON); disc(img, 8, 9, 1.2, BRASS_LIGHT); });
item('broken_astrolabe', 'item', img => { ring(img, 8, 8, 6.5, 1.6, BRASS_LIGHT); ring(img, 8, 8, 3.5, 1.2, BRASS); img.rect(2, 7, 12, 1, BRASS); img.shape((x, y) => x > 9 && y < 6, [0, 0, 0]); img.shape((x, y) => x > 9 && y < 6, [24, 20, 32]); });
item('echo_crown', 'item', img => { img.rect(3, 9, 10, 4, BRASS_LIGHT); for (const x of [3, 7, 11]) { img.rect(x, 5, 2, 4, BRASS_LIGHT); img.set(x, 4, FUSION); } img.rect(7, 10, 2, 2, FUSION); });
item('bramble_thorn', 'item', img => { for (let i = 0; i < 11; i++) img.rect(3 + i, 12 - i, 2, 2, BARK); for (const [x, y] of [[4, 8], [9, 3], [10, 10], [12, 6]]) img.rect(x, y, 2, 2, SAP_LIGHT); });
item('rogue_core', 'item', img => { diamond(img, 8, 8, 6, 6, IRON); diamond(img, 8, 8, 3.5, 3.5, [200, 60, 60]); diamond(img, 8, 8, 1.5, 1.5, BRASS_LIGHT); });
item('herald_plume', 'item', img => { img.shape((x, y) => Math.abs((x - 8) + (y - 8)) < 3.5 * (1 - Math.abs(x - y) / 14) && Math.abs(x - y) < 12, WHITE); for (let i = 0; i < 12; i++) img.set(2 + i, 13 - i, BRASS); });
item('seve_lens', 'item', img => { ring(img, 7, 7, 5.5, 1.6, BRASS); disc(img, 7, 7, 3.9, SAP); disc(img, 5.5, 5.5, 1.3, SAP_LIGHT); for (let i = 0; i < 4; i++) img.rect(10 + i, 10 + i, 2, 2, BARK); });
item('breath_pearl', 'item', img => { disc(img, 8, 8, 5.5, [180, 220, 235]); disc(img, 6, 6, 2, WHITE); disc(img, 10, 10, 1.5, SKY); });
item('wanderer_ring', 'item', img => { ring(img, 8, 9, 5.5, 2, BRASS_LIGHT); diamond(img, 8, 3.5, 2.5, 2.5, SAP_LIGHT); });
item('fusion_ring', 'item', img => { ring(img, 8, 9, 5.5, 2, [150, 210, 250]); diamond(img, 8, 3.5, 3, 3, FUSION); img.set(8, 3, WHITE); });
{
  const img = new Image(16);
  ring(img, 8, 8, 6, 1.2, [85, 85, 85]); diamond(img, 8, 8, 2.5, 2.5, [85, 85, 85]);
  img.save(path.join(ASSETS, 'textures/slot/empty_relic_slot.png'));
}

// ---------------------------------------------------------------- Gardiens (GeckoLib, UV par face)
// Atlas de 64 : huit pastilles de 16 (deux rangées).
function atlas(name, colors) {
  const img = new Image(64);
  colors.forEach((c, i) => grain(img, (i % 4) * 16, Math.floor(i / 4) * 16, 16, 16, c, i % 4 === 2 ? 4 : 10, 255));
  img.save(path.join(ASSETS, 'textures/entity', name + '.png'));
}
function cube(x, y, z, w, h, d, tone) {
  const u = (tone % 4) * 16, v = Math.floor(tone / 4) * 16, uv = {};
  for (const [face, fw, fh] of [['north', w, h], ['south', w, h], ['east', d, h], ['west', d, h], ['up', w, d], ['down', w, d]]) {
    uv[face] = { uv: [u, v], uv_size: [Math.max(1, Math.min(16, fw)), Math.max(1, Math.min(16, fh))] };
  }
  return { origin: [x, y, z], size: [w, h, d], uv };
}
const bone = (name, parent, pivot, cubes) => Object.assign({ name, pivot }, parent ? { parent } : {}, cubes ? { cubes } : {});
const json = (file, data) => { if (fs.existsSync(file)) return; fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, JSON.stringify(data, null, 2) + '\n'); };
function geo(name, bones, height) {
  json(path.join(ASSETS, 'geo/entity', name + '.geo.json'), { format_version: '1.12.0', 'minecraft:geometry': [{
    description: { identifier: 'geometry.' + name, texture_width: 64, texture_height: 64, visible_bounds_width: 5, visible_bounds_height: 5, visible_bounds_offset: [0, height / 32, 0] },
    bones }] });
}
const frames = list => { const o = {}; for (const [t, v] of list) o[t.toFixed(2)] = v; return o; };
const rot = list => ({ rotation: frames(list) });
const pos = list => ({ position: frames(list) });
const swing = (t, a) => rot([[0, [a, 0, 0]], [t / 2, [-a, 0, 0]], [t, [a, 0, 0]]]);
const strike = rot([[0, [0, 0, 0]], [0.2, [-130, 0, 0]], [0.4, [-20, 0, 0]], [0.6, [0, 0, 0]]]);
const raise = side => rot([[0, [0, 0, 0]], [0.3, [-160, 0, side * 20]], [0.8, [-160, 0, side * 20]], [1.1, [0, 0, 0]]]);
const loop = (len, bones) => ({ loop: true, animation_length: len, bones });
const once = (len, bones) => ({ animation_length: len, bones });
function animations(name, extra) {
  const list = Object.assign({
    idle: loop(3, { body: pos([[0, [0, 0, 0]], [1.5, [0, 0.6, 0]], [3, [0, 0, 0]]]), head: rot([[0, [0, 0, 0]], [1.5, [3, 0, 0]], [3, [0, 0, 0]]]) }),
    attack: once(0.6, { arm_right: strike }),
    ability_1: once(1.1, { arm_right: raise(1), arm_left: raise(-1) }),
    ability_2: once(0.9, { body: rot([[0, [0, 0, 0]], [0.3, [25, 0, 0]], [0.6, [-10, 0, 0]], [0.9, [0, 0, 0]]]), arm_right: raise(1), arm_left: raise(-1) }),
    ability_3: once(1.2, { body: rot([[0, [0, 0, 0]], [0.6, [0, 180, 0]], [1.2, [0, 360, 0]]]) }),
    phase_change: once(1.5, { root: { scale: frames([[0, [1, 1, 1]], [0.4, [1.12, 0.92, 1.12]], [0.8, [0.95, 1.1, 0.95]], [1.5, [1, 1, 1]]]) } }),
    death: { loop: 'hold_on_last_frame', animation_length: 1, bones: { root: { rotation: frames([[0, [0, 0, 0]], [1, [-90, 0, 0]]]) } } }
  }, extra);
  json(path.join(ASSETS, 'animations/entity', name + '.animation.json'), { format_version: '1.8.0', animations: list });
}

// Vélarbre : écorce, Sève, ramure de cristaux
atlas('guardian_seve', [BARK, shade(BARK, -22), SAP_LIGHT, SAP, shade(BARK, 18), [90, 116, 52], WHITE, DEEP]);
geo('guardian_seve', [
  bone('root', null, [0, 0, 0]),
  bone('leg_right', 'root', [-4, 18, 0], [cube(-7, 0, -3, 6, 18, 6, 1), cube(-8, 0, -5, 8, 3, 9, 0)]),
  bone('leg_left', 'root', [4, 18, 0], [cube(1, 0, -3, 6, 18, 6, 1), cube(0, 0, -5, 8, 3, 9, 0)]),
  bone('body', 'root', [0, 18, 0], [cube(-7, 18, -4, 14, 16, 9, 0), cube(-3, 23, -5, 6, 6, 1, 2), cube(-9, 30, -5, 18, 6, 11, 4), cube(-6, 18, -5, 12, 3, 11, 5)]),
  bone('head', 'body', [0, 36, 0], [cube(-5, 36, -5, 10, 9, 9, 1), cube(-3, 40, -6, 2, 2, 1, 2), cube(1, 40, -6, 2, 2, 1, 2),
    cube(-7, 44, -1, 2, 6, 2, 3), cube(5, 44, -1, 2, 6, 2, 3), cube(-10, 47, -1, 3, 2, 2, 2), cube(7, 47, -1, 3, 2, 2, 2), cube(-1, 45, -1, 2, 4, 2, 5)]),
  bone('arm_right', 'body', [-10, 33, 0], [cube(-14, 12, -3, 5, 23, 6, 4), cube(-15, 8, -4, 7, 6, 8, 1)]),
  bone('arm_left', 'body', [10, 33, 0], [cube(9, 12, -3, 5, 23, 6, 4), cube(8, 8, -4, 7, 6, 8, 1)])], 50);
animations('guardian_seve', { walk: loop(1.2, { leg_right: swing(1.2, 25), leg_left: swing(1.2, -25), arm_right: swing(1.2, -15), arm_left: swing(1.2, 15) }) });

// Forgeaxe : fer, laiton, engrenage dorsal
atlas('guardian_engrenage', [IRON, DEEP, BRASS_LIGHT, BRASS, shade(IRON, 26), [150, 80, 40], [255, 110, 40], [20, 20, 24]]);
geo('guardian_engrenage', [
  bone('root', null, [0, 0, 0]),
  bone('leg_right', 'root', [-6, 19, 0], [cube(-10, 0, -4, 8, 19, 8, 1), cube(-11, 0, -6, 10, 5, 12, 0), cube(-10, 10, -5, 8, 3, 1, 3)]),
  bone('leg_left', 'root', [6, 19, 0], [cube(2, 0, -4, 8, 19, 8, 1), cube(1, 0, -6, 10, 5, 12, 0), cube(2, 10, -5, 8, 3, 1, 3)]),
  bone('body', 'root', [0, 19, 0], [cube(-8, 19, -5, 16, 6, 10, 1), cube(-11, 25, -7, 22, 18, 14, 0), cube(-4, 29, -8, 8, 8, 1, 6), cube(-11, 40, -8, 22, 3, 1, 3)]),
  bone('gear', 'body', [0, 34, 9], [cube(-9, 31, 7, 18, 6, 3, 3), cube(-3, 25, 7, 6, 18, 3, 3), cube(-7, 27, 8, 14, 14, 1, 5), cube(-2, 32, 10, 4, 4, 2, 2)]),
  bone('head', 'body', [0, 43, -2], [cube(-5, 43, -7, 10, 9, 10, 4), cube(-4, 47, -8, 8, 2, 1, 6), cube(-6, 51, -8, 12, 2, 12, 3)]),
  bone('arm_right', 'body', [-14, 40, 0], [cube(-19, 36, -6, 8, 9, 12, 3), cube(-18, 18, -4, 7, 19, 8, 0), cube(-21, 8, -6, 12, 11, 12, 1)]),
  bone('arm_left', 'body', [14, 40, 0], [cube(11, 36, -6, 8, 9, 12, 3), cube(11, 18, -4, 7, 19, 8, 0), cube(9, 8, -6, 12, 11, 12, 1)])], 56);
animations('guardian_engrenage', {
  idle: loop(3, { body: pos([[0, [0, 0, 0]], [1.5, [0, 0.4, 0]], [3, [0, 0, 0]]]), gear: rot([[0, [0, 0, 0]], [3, [0, 0, 90]]]) }),
  walk: loop(1.6, { leg_right: swing(1.6, 20), leg_left: swing(1.6, -20), arm_right: swing(1.6, -10), arm_left: swing(1.6, 10), gear: rot([[0, [0, 0, 0]], [1.6, [0, 0, 90]]]) })
});

// Astréon : robe de nuit, halo, éclats en orbite
atlas('guardian_etoiles', [NIGHT, shade(NIGHT, -12), WHITE, FUSION, [60, 60, 120], SKY, BRASS_LIGHT, DEEP]);
geo('guardian_etoiles', [
  bone('root', null, [0, 0, 0]),
  bone('body', 'root', [0, 20, 0], [cube(-4, 4, -2, 8, 8, 5, 1), cube(-5, 12, -3, 10, 8, 7, 4), cube(-7, 20, -4, 14, 14, 9, 0), cube(-2, 25, -5, 4, 4, 1, 2), cube(-9, 33, -5, 18, 3, 11, 3)]),
  bone('head', 'body', [0, 36, 0], [cube(-4, 36, -4, 8, 9, 8, 1), cube(-3, 40, -5, 2, 1, 1, 5), cube(1, 40, -5, 2, 1, 1, 5), cube(-1, 45, -1, 2, 5, 2, 6)]),
  bone('halo', 'body', [0, 41, 4], [cube(-10, 49, 3, 20, 2, 2, 6), cube(-10, 31, 3, 20, 2, 2, 6), cube(-12, 33, 3, 2, 16, 2, 6), cube(10, 33, 3, 2, 16, 2, 6)]),
  bone('arm_right', 'body', [-10, 32, 0], [cube(-13, 16, -2, 4, 18, 4, 4), cube(-13, 11, -2, 4, 4, 4, 5)]),
  bone('arm_left', 'body', [10, 32, 0], [cube(9, 16, -2, 4, 18, 4, 4), cube(9, 11, -2, 4, 4, 4, 5)]),
  bone('shards', 'root', [0, 20, 0], [cube(-16, 16, -1, 3, 7, 2, 3), cube(13, 22, -1, 3, 7, 2, 3), cube(-1, 12, 13, 2, 7, 3, 5), cube(-1, 26, -15, 2, 7, 3, 5)])], 50);
const orbit = len => rot([[0, [0, 0, 0]], [len / 2, [0, 180, 0]], [len, [0, 360, 0]]]);
animations('guardian_etoiles', {
  idle: loop(4, { body: pos([[0, [0, 0, 0]], [2, [0, 2, 0]], [4, [0, 0, 0]]]), shards: orbit(4), halo: rot([[0, [0, 0, 0]], [4, [0, 0, 90]]]) }),
  fly: loop(2, { body: rot([[0, [12, 0, 0]], [1, [18, 0, 0]], [2, [12, 0, 0]]]), shards: orbit(2), halo: rot([[0, [0, 0, 0]], [2, [0, 0, 90]]]) })
});

atlas('star_bolt', [FUSION, NIGHT, WHITE, SKY, FUSION, SKY, WHITE, DEEP]);
geo('star_bolt', [bone('root', null, [0, 4, 0], [cube(-2, 2, -2, 4, 4, 4, 2), cube(-3, 3, -1, 6, 2, 2, 3), cube(-1, 1, -1, 2, 6, 2, 3), cube(-1, 3, -3, 2, 2, 6, 3)])], 8);
json(path.join(ASSETS, 'animations/entity/star_bolt.animation.json'), { format_version: '1.8.0', animations: { idle: loop(1, { root: rot([[0, [0, 0, 0]], [1, [0, 360, 0]]]) }) } });
console.log('visuels M15 écrits');
