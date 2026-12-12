// Serveur Forge dédié sur une COPIE du pack (installé par l'installateur officiel).
// Usage : node tools/pack/lancer-serveur.js <dossier serveur>
// Console dans <dossier>/serveur-essais.log ; ajouter une ligne à <dossier>/commandes.txt l'envoie au serveur.
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');

const dir = path.resolve(process.argv[2]);
const java = process.env.JAVA17
    || 'C:/Program Files/Eclipse Adoptium/jdk-17.0.20.101-hotspot/bin/java.exe';
// --etat-neuf : met de côté les données du mod (argent, courrier, échanges) du monde d'essai. Les essais créditent les mêmes
// faux joueurs à chaque passage et le monde du serveur de production garde tout : sans cela, les soldes s'additionnent d'un passage à l'autre.
if (process.argv.includes('--etat-neuf')) {
    const prop = fs.readFileSync(path.join(dir, 'server.properties'), 'utf8').match(/^level-name=(.*)$/m);
    const donnees = path.join(dir, prop ? prop[1].trim() : 'world', 'skyzer_beyond');
    if (fs.existsSync(donnees)) {
        fs.rmSync(donnees + '.avant-essai', { recursive: true, force: true });
        fs.renameSync(donnees, donnees + '.avant-essai');
        console.log('données du mod mises de côté : ' + donnees + '.avant-essai');
    }
}
const commandes = path.join(dir, 'commandes.txt');
fs.writeFileSync(commandes, '');
const journal = fs.createWriteStream(path.join(dir, 'serveur-essais.log'));
const serveur = spawn(java, [
    '@user_jvm_args.txt', '@libraries/net/minecraftforge/forge/1.20.1-47.4.20/win_args.txt', 'nogui',
], { cwd: dir });
console.log('serveur pid ' + serveur.pid);
serveur.stdout.pipe(journal, { end: false });
serveur.stderr.pipe(journal, { end: false });
let lues = 0;
const lecture = setInterval(() => {
    const lignes = fs.readFileSync(commandes, 'utf8').split('\n').slice(0, -1);
    for (; lues < lignes.length; lues++) serveur.stdin.write(lignes[lues].trim() + '\n');
}, 500);
serveur.on('exit', code => {
    clearInterval(lecture);
    journal.end();
    console.log('serveur terminé, code ' + code);
    process.exitCode = code ?? 1;
});
