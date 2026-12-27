/* L'Entrepôt, le film. Conduit la page film.html dans un Microsoft Edge sans fenêtre et range ce qu'elle rend.
   Usage : node rendre.mjs <mission> [clé=valeur …]     (sortie : variable SORTIE, sinon ./sortie)
     apercu                          sert la page, à ouvrir dans un navigateur
     planche v=3-7 pas=1 nom=essai   planches de relecture (v : vignettes ; t=12.5,13 : instants précis ; l=960 col=1 : grand)
     controle                        collisions, robots hors rail, blocs sans rail
     sons                            sons.json, l'instant de chaque bruit (lu par son.py)
     film bornes=0-30 nom=partie-0   H.264 brut, à assembler avec ffmpeg
   Tout tourne en priorité basse et le film est bridé (ips=45 images rendues par seconde au plus). */
import http from 'node:http'; import fs from 'node:fs'; import path from 'node:path'; import os from 'node:os'; import { spawn, execFile } from 'node:child_process'; import { fileURLToPath } from 'node:url';
const ICI = path.dirname(fileURLToPath(import.meta.url)), SORTIE = path.resolve(process.env.SORTIE || path.join(ICI, 'sortie')), [mission, ...R] = process.argv.slice(2);
const o = Object.fromEntries(R.map(r => { const i = r.indexOf('='); return [r.slice(0, i), r.slice(i + 1)]; })), TYPES = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8' };
fs.mkdirSync(SORTIE, { recursive: true }); os.setPriority(0, os.constants.priority.PRIORITY_BELOW_NORMAL);
let edge = null, vu = Date.now(), dossier = null; const vus = new Set();
const srv = http.createServer((q, r) => {
  vu = Date.now(); const u = new URL(q.url, 'http://x'), nom = path.basename(u.searchParams.get('nom') || 'x');
  if (q.method === 'GET') { const f = path.join(ICI, path.basename(u.pathname === '/' ? 'film.html' : u.pathname)); if (!TYPES[path.extname(f)] || !fs.existsSync(f)) { r.writeHead(404).end(); return; } r.writeHead(200, { 'content-type': TYPES[path.extname(f)], 'cache-control': 'no-store' }); fs.createReadStream(f).pipe(r); return; }
  const B = []; q.on('data', d => B.push(d)); q.on('end', () => {
    const b = Buffer.concat(B); r.writeHead(200).end();
    if (u.pathname === '/journal') console.log(b.toString());
    if (u.pathname === '/image') { fs.writeFileSync(path.join(SORTIE, nom), b); console.log('  image', nom); }
    if (u.pathname === '/sons') fs.writeFileSync(path.join(SORTIE, 'sons.json'), b);
    if (u.pathname === '/flux') { const f = path.join(SORTIE, nom + '.h264'); if (!vus.has(f)) { vus.add(f); fs.writeFileSync(f, b); } else fs.appendFileSync(f, b); }
    if (u.pathname === '/fin') ferme(b.toString() === 'ok' ? 0 : 1);
  });
});
function basse() {                                                  // Edge remonte parfois la priorité de ses processus : on la rabaisse
  if (!edge) return; execFile('powershell', ['-NoProfile', '-Command', `$l=Get-CimInstance Win32_Process -Filter "Name='msedge.exe'";$p=@(${edge.pid});for($i=0;$i -lt 4;$i++){$p+=$l|?{$p -contains $_.ParentProcessId}|%{$_.ProcessId}};$p|select -Unique`], { windowsHide: true }, (e, s) => { for (const p of (s || '').split(/\s+/).filter(Boolean)) try { os.setPriority(+p, os.constants.priority.PRIORITY_BELOW_NORMAL); } catch { } });
}
function ferme(c) { if (edge) { const p = edge.pid; edge = null; execFile('taskkill', ['/PID', String(p), '/T', '/F'], { windowsHide: true }, () => setTimeout(() => { try { fs.rmSync(dossier, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 }); } catch { } process.exit(c); }, 400)); } else process.exit(c); }
srv.listen(mission === 'apercu' ? 8317 : 0, '127.0.0.1', () => {
  const base = `http://127.0.0.1:${srv.address().port}/film.html`; if (mission === 'apercu') { console.log(base); return; }
  const exe = ['C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Microsoft/Edge/Application/msedge.exe'].find(f => fs.existsSync(f)); dossier = fs.mkdtempSync(path.join(SORTIE, 'edge-'));
  edge = spawn(exe, ['--headless=new', '--user-data-dir=' + dossier, '--no-first-run', '--disable-extensions', '--disable-sync', '--mute-audio', '--disable-background-timer-throttling', '--disable-renderer-backgrounding', '--ignore-gpu-blocklist', '--window-size=640,400', base + '?' + new URLSearchParams({ mission, ...o })], { stdio: 'ignore', windowsHide: true });
  setTimeout(basse, 2500); setTimeout(basse, 8000); setInterval(() => { if (Date.now() - vu > (+o.delai || 120) * 1000) { console.log('Page muette, arrêt.'); ferme(2); } }, 2000);
});
process.on('SIGINT', () => ferme(3));
