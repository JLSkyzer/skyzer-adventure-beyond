// Remet les mods d'une COPIE du pack au niveau de l'instance (lue seulement).
// Usage : node tools/pack/synchroniser.js <dossier copie> [--serveur] [--sans-ftb] [--essai]
//   --serveur  : laisse de côté les mods de client, d'après <copie>/clientonly-ecartes
//   --sans-ftb : retire les huit jars FTB que nos Équipages et nos Domaines remplacent
//   --essai    : dit ce qui changerait, sans rien toucher
// Nos jars, Erinium Rank Renewed (dont notre mod a besoin) et Spark (mesures) ne bougent pas : l'instance ne les a pas.
const fs = require('fs');
const path = require('path');

const dir = path.resolve(process.argv[2]);
const veut = o => process.argv.includes(o);
const instance = process.env.PACK
    || path.join(process.env.USERPROFILE, 'curseforge', 'minecraft', 'Instances', 'Skyzer Adventure V2');
if (dir.toLowerCase().startsWith(instance.toLowerCase())) throw new Error("c'est l'instance, pas une copie");

// webdisplays et mc3dprint : écartés avec Killian le 11 décembre
const FTB = ['ftb-teams-forge', 'ftb-chunks-forge', 'ftb-chunks-modded', 'ftbchunkscompatibility-forge', 'ftbxaerocompat-forge',
    'ftb-teams-offline-enabler-forge', 'teams-friendly-fire-forge', 'ftb-xmod-compat-forge'];
const souche = n => n.toLowerCase().replace(/\.jar$/, '').replace(/[-_ +]+v?\d.*$/, '');
const ajoute = n => /^(skyzer_beyond|erinium_rank_renewed|spark-)/.test(n);
const jars = d => fs.existsSync(d) ? fs.readdirSync(d).filter(n => n.endsWith('.jar')) : [];

const ecartes = new Set(['webdisplays', 'mc3dprint', ...(veut('--sans-ftb') ? FTB : [])]);
if (veut('--serveur')) jars(path.join(dir, 'clientonly-ecartes')).forEach(n => ecartes.add(souche(n)));

const source = path.join(instance, 'mods'), mods = path.join(dir, 'mods');
const voulus = jars(source).filter(n => !ecartes.has(souche(n)) && !ajoute(n));
const presents = jars(mods).filter(n => !ajoute(n));
const dehors = presents.filter(n => !voulus.includes(n)), dedans = voulus.filter(n => !presents.includes(n));
dehors.forEach(n => { console.log('- ' + n); if (!veut('--essai')) fs.rmSync(path.join(mods, n)); });
dedans.forEach(n => { console.log('+ ' + n); if (!veut('--essai')) fs.copyFileSync(path.join(source, n), path.join(mods, n)); });
console.log(`${voulus.length} mods, ${dehors.length} retirés, ${dedans.length} ajoutés`);
