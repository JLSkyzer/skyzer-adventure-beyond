// Lance un vrai client Forge (installation CurseForge, lue seulement) sur une COPIE du pack, hors ligne.
// Usage : node tools/pack/lancer-client.js <dossier client> [--xmx 10G] [--pseudo Testeur] [--monde <dossier de saves>] [-Dcle=valeur ...]
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');

const argv = process.argv.slice(2);
const gameDir = path.resolve(argv.shift());
const option = (nom, defaut) => {
    const i = argv.indexOf(nom);
    return i < 0 ? defaut : argv.splice(i, 2)[1];
};
const xmx = option('--xmx', '10G');
const pseudo = option('--pseudo', 'Testeur');
const monde = option('--monde', null);
const proprietes = argv.filter(a => a.startsWith('-D') || a.startsWith('-X'));

const install = process.env.MC_INSTALL
    || path.join(process.env.USERPROFILE, 'curseforge', 'minecraft', 'Install');
const java = require('./java17');
const lire = id => JSON.parse(fs.readFileSync(path.join(install, 'versions', id, id + '.json'), 'utf8'));
// MC_FORGE : une autre version de Forge déjà installée, pour un essai de compatibilité.
const forge = lire('forge-' + (process.env.MC_FORGE || '47.4.20'));
const base = lire(forge.inheritsFrom);

const permis = regles => !regles || regles.reduce((ok, r) => {
    if (r.features) return ok;
    const concerne = !r.os || ((!r.os.name || r.os.name === 'windows') && (!r.os.arch || r.os.arch === 'x64'));
    return concerne ? r.action === 'allow' : ok;
}, false);

const libs = path.join(install, 'libraries');
const classpath = new Map();
for (const lib of [...forge.libraries, ...base.libraries]) {
    if (!permis(lib.rules)) continue;
    const [groupe, nom, version, classe] = lib.name.split(':');
    const cle = groupe + ':' + nom + ':' + (classe || '');
    if (classpath.has(cle)) continue; // Forge passe avant la version vanilla
    const relatif = lib.downloads?.artifact?.path
        || `${groupe.replace(/\./g, '/')}/${nom}/${version}/${nom}-${version}${classe ? '-' + classe : ''}.jar`;
    const fichier = path.join(libs, relatif);
    if (fs.existsSync(fichier)) classpath.set(cle, fichier);
    else if (!relatif.includes('forge-' + forge.id)) console.warn('[pack] bibliothèque absente : ' + relatif);
}
const jarForge = path.join(install, 'versions', forge.id, forge.id + '.jar');
const cp = [...classpath.values(), jarForge].join(path.delimiter);

const natives = path.join(gameDir, 'natives-essais');
fs.mkdirSync(natives, { recursive: true });
const variables = {
    natives_directory: natives, launcher_name: 'essais', launcher_version: '1', classpath: cp,
    classpath_separator: path.delimiter, library_directory: libs, version_name: forge.id,
    auth_player_name: pseudo, game_directory: gameDir, assets_root: path.join(install, 'assets'),
    assets_index_name: base.assetIndex.id, auth_uuid: '00000000000000000000000000000000',
    auth_access_token: '0', clientid: '0', auth_xuid: '0', user_type: 'legacy', version_type: 'release',
    resolution_width: '1280', resolution_height: '720',
};
const remplir = s => s.replace(/\$\{(\w+)\}/g, (_, k) => variables[k] ?? '');
const developper = liste => liste.flatMap(a => typeof a === 'string' ? [remplir(a)]
    : permis(a.rules) && !(a.rules || []).some(r => r.features) ? [].concat(a.value).map(remplir) : []);

const args = [
    `-Xmx${xmx}`, '-XX:+UseG1GC', ...proprietes,
    ...developper(base.arguments.jvm), ...developper(forge.arguments.jvm),
    forge.mainClass,
    ...developper(base.arguments.game), ...developper(forge.arguments.game),
    '--width', '1280', '--height', '720',
    ...(monde ? ['--quickPlaySingleplayer', monde] : []),
];
// Un chemin avec espaces et un classpath très long : les arguments passent par un fichier.
const fichierArgs = path.join(gameDir, 'args-essais.txt');
fs.writeFileSync(fichierArgs, args.map(a => '"' + a.replace(/\\/g, '\\\\').replace(/"/g, '\\"') + '"').join('\n'));
const r = spawnSync(java, ['@' + fichierArgs], { cwd: gameDir, stdio: 'inherit' });
process.exit(r.status ?? 1);
