// Part d'un ensemble de classes dans un enregistrement Spark local (.sparkprofile), sans rien envoyer en ligne.
// Usage : node tools/pack/lire-spark.js <fichier> [motif] [ticks enregistrés]   (motif par défaut : la garde et les Domaines)
//         node tools/pack/lire-spark.js <fichier> --arbre   (les branches de plus de 3 % du temps)
const fs = require('fs');
const zlib = require('zlib');

let b = fs.readFileSync(process.argv[2]);
if (b[0] === 0x1f && b[1] === 0x8b) b = zlib.gunzipSync(b);
const arbre = process.argv[3] === '--arbre', ticks = +process.argv[4] || 0;
const motif = new RegExp(!arbre && process.argv[3] || 'fr\\.eriniumgroup\\.skyzer\\.(domain|protection)\\.|skyzer\\$');

function champs(buf) {
    const out = [];
    let i = 0;
    const varint = () => {
        let r = 0, m = 1, o;
        do { o = buf[i++]; r += (o & 127) * m; m *= 128; } while (o & 128);
        return r;
    };
    while (i < buf.length) {
        const t = varint(), n = Math.floor(t / 8), w = t & 7;
        if (w === 0) out.push([n, varint()]);
        else if (w === 1) { out.push([n, buf.readDoubleLE(i)]); i += 8; }
        else if (w === 5) { out.push([n, buf.readFloatLE(i)]); i += 4; }
        else { const l = varint(); out.push([n, buf.subarray(i, i + l)]); i += l; }
    }
    return out;
}
const doubles = x => { let s = 0; for (let i = 0; i < x.length; i += 8) s += x.readDoubleLE(i); return s; };
function entiers(buf) {
    const out = [];
    for (let i = 0; i < buf.length;) { let r = 0, m = 1, o; do { o = buf[i++]; r += (o & 127) * m; m *= 128; } while (o & 128); out.push(r); }
    return out;
}

for (const [n, fil] of champs(b)) {
    if (n !== 2) continue;
    const f = champs(fil), nom = f.find(c => c[0] === 1)[1].toString();
    const noeuds = f.filter(c => c[0] === 3).map(c => {
        const x = champs(c[1]), v = k => x.filter(y => y[0] === k).map(y => y[1]);
        return { nom: v(3)[0] + '.' + v(4)[0], t: v(8).reduce((s, y) => s + (typeof y === 'number' ? y : doubles(y)), 0), fils: v(9).flatMap(y => typeof y === 'number' ? [y] : entiers(y)) };
    });
    const racines = f.filter(c => c[0] === 5).flatMap(c => typeof c[1] === 'number' ? [c[1]] : entiers(c[1]));
    const total = racines.reduce((s, r) => s + noeuds[r].t, 0);
    if (arbre) {
        const suivre = (r, n) => {
            if (noeuds[r].t < total * .03 || n > 60) return;
            console.log(' '.repeat(n) + (noeuds[r].t / total * 100).toFixed(1) + ' % ' + noeuds[r].nom.slice(-110));
            [...noeuds[r].fils].sort((a, b) => noeuds[b].t - noeuds[a].t).forEach(x => suivre(x, n + 1));
        };
        console.log(nom);
        racines.forEach(r => suivre(r, 0));
        continue;
    }
    let attente = 0;
    const parts = new Map();
    const visiter = r => {
        const x = noeuds[r];
        if (motif.test(x.nom)) { parts.set(x.nom, (parts.get(x.nom) || 0) + x.t); return; }
        if (/waitUntilNextTick|m_5667_|m_18701_|managedBlock/.test(x.nom)) { attente += x.t; return; }
        x.fils.forEach(visiter);
    };
    racines.forEach(visiter);
    const nous = [...parts.values()].reduce((s, x) => s + x, 0);
    console.log(`${nom} : ${(total / 1000).toFixed(1)} s, dont ${(attente / total * 100).toFixed(1)} % d'attente ; motif ${(nous / total * 100).toFixed(3)} % du temps${ticks ? ` = ${(nous / ticks).toFixed(3)} ms par tick` : ''}`);
    [...parts].sort((x, y) => y[1] - x[1]).slice(0, 15).forEach(([k, t]) => console.log(`  ${(t / total * 100).toFixed(4)} %  ${k}`));
}
