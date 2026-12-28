"""Capture une page du banc d'essai sans fenêtre (Edge ou Chrome du PC).

    py tools/pages/voir.py sortie.png "crew/?menu&etat=equipage&clic=1@.ents button" [largeur hauteur [échelle]]

Lance son propre serveur sur un port libre : plusieurs captures peuvent tourner en même temps.
"""
import shutil, subprocess, sys, tempfile, threading
from http.server import ThreadingHTTPServer
from pathlib import Path
from urllib.parse import quote

sys.path.insert(0, str(Path(__file__).parent))
from servir import Pages

NAVIGATEURS = [r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe', r'C:\Program Files\Google\Chrome\Application\chrome.exe']
sortie, adresse = Path(sys.argv[1]).resolve(), sys.argv[2]
l, h = sys.argv[3:5] if len(sys.argv) > 4 else ('960', '540')
serveur = ThreadingHTTPServer(('127.0.0.1', 0), Pages)
threading.Thread(target=serveur.serve_forever, daemon=True).start()
profil = tempfile.mkdtemp()
r = subprocess.run([next(n for n in NAVIGATEURS if Path(n).exists()), '--headless=new', '--disable-gpu', '--hide-scrollbars', '--no-first-run', f'--user-data-dir={profil}', '--enable-logging=stderr',
                    f'--window-size={l},{h}', f'--force-device-scale-factor={sys.argv[5] if len(sys.argv) > 5 else 1}', '--virtual-time-budget=6000', f'--screenshot={sortie}', f'http://127.0.0.1:{serveur.server_port}/' + quote(adresse, safe='/?&=')], capture_output=True, text=True, encoding='utf8', errors='replace', timeout=90)
shutil.rmtree(profil, ignore_errors=True)
for ligne in r.stderr.splitlines():
    if 'CONSOLE' in ligne and 'chrome-extension' not in ligne and 'kit:click' not in ligne:
        print(ligne.split('CONSOLE', 1)[1][:400])
print(sortie, 'écrite' if sortie.exists() else 'ABSENTE')
