// Le Java 17 installé, quelle que soit sa mise à jour : son dossier change de nom à chaque version. JAVA17 l'emporte.
const fs = require('fs');
const path = require('path');

const racine = 'C:/Program Files/Eclipse Adoptium';

function java17() {
    if (process.env.JAVA17) {
        return process.env.JAVA17;
    }
    const trouves = fs.readdirSync(racine).filter(d => d.startsWith('jdk-17.'))
        .sort((a, b) => a.localeCompare(b, 'en', { numeric: true }))
        .map(d => path.join(racine, d, 'bin', 'java.exe')).filter(f => fs.existsSync(f));
    if (!trouves.length) {
        throw new Error('Aucun Java 17 dans ' + racine + ' : donner son java.exe par la variable JAVA17.');
    }
    return trouves.pop();
}

module.exports = java17();
