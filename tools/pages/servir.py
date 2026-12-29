"""Banc d'essai des pages en jeu : les ouvre dans un navigateur, avec un état d'exemple et de fausses cases.

    py tools/pages/servir.py            puis http://localhost:8791/

Adresses : /<écran>/            premier état trouvé dans tools/pages/etats/<écran>/
           /<écran>/?etat=nom   état nommé ; &menu : venue du menu Échap ; &lang=en_us
Rien d'ici n'est livré : les icônes de Minecraft sont lues dans le jar local, jamais copiées.
           &clic=sélecteur|sélecteur… : clique dans l'ordre après l'ouverture (« 3@.ents button » = le 4e ; « .inp>>texte » écrit ; « canvas!120,40 » clique à cet endroit)
Dans la console : envois() rend ce que la page a demandé au jeu ; etat({...}) lui donne un autre état.
"""
import hashlib, io, json, os, re, sys, zipfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

RACINE = Path(__file__).resolve().parents[2]
ASSETS = RACINE / 'src/main/resources/assets/skyzer_beyond'
HTML, ETATS = ASSETS / 'html', Path(__file__).parent / 'etats'
JAR = Path.home() / '.gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar'
MC = zipfile.ZipFile(JAR) if JAR.exists() else None
TYPES = {'.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml', '.webp': 'image/webp', '.png': 'image/png', '.json': 'application/json'}


def langue(code):
    t = json.loads((ASSETS / f'lang/{code}.json').read_text('utf8'))
    t = {**json.loads((ASSETS / 'lang/en_us.json').read_text('utf8')), **t}
    for f in sorted((RACINE / 'build/lang').glob('*.json')):  # textes en cours d'écriture : {"clé": ["fr", "en"]}
        for k, v in json.loads(f.read_text('utf8')).items():
            t[k if k.startswith('skyzer_beyond.') else 'skyzer_beyond.' + k] = v[0 if code == 'fr_fr' else 1]
    return t


def noms(code):
    noms = dict(langue(code))
    if MC and 'assets/minecraft/lang/en_us.json' in MC.namelist():
        noms = {**json.loads(MC.read('assets/minecraft/lang/en_us.json')), **noms}
    return noms


def objet(o, t):
    ns, _, chemin = o.get('id', 'minecraft:barrier').partition(':')
    nom = t.get(f'item.{ns}.{chemin}') or t.get(f'block.{ns}.{chemin}') or chemin.replace('_', ' ').capitalize()
    m = re.search(r'Name:\'?"?\{"text":"([^"]+)', o.get('tag', ''))
    nom = m.group(1) if m else nom
    return {'id': o.get('id'), 'count': o.get('count', 1), 'icon': f'mod://skyzer_beyond/icon/{ns}/{chemin}', 'name': nom, 'tooltip': [nom], 'rarity': 'common'}


def texte(v, t):
    if isinstance(v, str):
        return v
    if isinstance(v, list):
        return ''.join(texte(x, t) for x in v)
    if not isinstance(v, dict):
        return str(v)
    s = v.get('text', '')
    if 'translate' in v:
        args = [texte(a, t) for a in v.get('with', [])]
        it = iter(args)
        s = re.sub(r'%(?:(\d+)\$)?s', lambda m: args[int(m[1]) - 1] if m[1] and int(m[1]) <= len(args) else next(it, ''), t.get(v['translate'], v['translate']))
    return s + ''.join(texte(x, t) for x in v.get('extra', []))


def resout(v, t):
    if isinstance(v, list):
        return [resout(x, t) for x in v]
    if isinstance(v, dict):
        if set(v) == {'$item'}:
            return objet(v['$item'], t)
        if set(v) == {'$text'}:
            w = v['$text']
            return texte(json.loads(w) if isinstance(w, str) and w[:1] in '{["' else w, t)
        return {k: resout(x, t) for k, x in v.items()}
    return v


def icone(ns, chemin):
    for sorte in ('item', 'block'):
        for fin in ('', '_front', '_top', '_side', '_0'):
            f = f'textures/{sorte}/{chemin}{fin}.png'
            if ns == 'skyzer_beyond' and (ASSETS / f).exists():
                return (ASSETS / f).read_bytes()
            if ns == 'minecraft' and MC and f'assets/minecraft/{f}' in MC.namelist():
                return MC.read(f'assets/minecraft/{f}')
    c = hashlib.md5((ns + chemin).encode()).hexdigest()[:6]
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 16 16"><path fill="#{c}" d="M8 1l7 4v6l-7 4-7-4V5z"/><path fill="#0004" d="M8 8l7-3v6l-7 4z"/></svg>'.encode()


def dessin(chemin):
    if chemin.startswith('avatar/'):
        c = hashlib.md5(chemin.encode()).hexdigest()
        return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 8 8"><path fill="#c69076" d="M0 0h8v8H0z"/><path fill="#{c[:6]}" d="M0 0h8v2H0zM0 2h1v2H0zM7 2h1v2H7z"/><path fill="#fff" d="M1 4h2v1H1zM5 4h2v1H5z"/><path fill="#{c[6:12]}" d="M2 4h1v1H2zM5 4h1v1H5z"/><path fill="#7a4a35" d="M3 6h2v1H3z"/></svg>'
    if chemin.startswith('crest/'):
        a, b = re.findall(r'\.([0-9a-f]{6})', chemin)[:2]
        return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><path fill="#{a}" d="M32 2l26 15v30L32 62 6 47V17z"/><path fill="none" stroke="#{b}" stroke-width="8" d="M10 40l22-14 22 14"/></svg>'
    x, z, n = map(int, re.findall(r'-?\d+', chemin)[:3])
    cases = ''.join(f'<path fill="#{["4f7a3a", "5b8743", "46702f", "6a9150", "3d6a8f"][(x + i * 7 + (z + j) * 13 + i * j) % 5]}" d="M{i} {j}h1v1h-1z"/>' for i in range(n) for j in range(n))
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {n} {n}">{cases}</svg>'


PONT = '''<style>html::before{content:'';position:fixed;inset:0;z-index:-1;background:#0b0f1a url(/kit/art/%(fond)s.webp) center/cover}.faux{position:fixed;z-index:3;border:1px solid #2c3850;background:#0a0f1b}.faux:hover{background:#1c2740}</style><script>
(function(){var D=%(donnees)s,env=[];window.envois=function(){return env};window.etat=function(s){Kit._state(s)};
function cases(at){document.querySelectorAll('.faux').forEach(function(e){e.remove()});for(var z in at){var e=document.querySelector('[data-slots="'+z+'"]');if(!e)continue;var c=27,n=+getComputedStyle(e).getPropertyValue('--c'),l=+getComputedStyle(e).getPropertyValue('--l');
for(var i=0;i<n*l;i++){var d=document.createElement('div');d.className='faux';d.style.cssText='left:'+(at[z][0]+(i%%n)*c)+'px;top:'+(at[z][1]+Math.floor(i/n)*c)+'px;width:'+(c+1)+'px;height:'+(c+1)+'px';document.body.appendChild(d)}}}
window.onerror=function(m,f,l){document.title='ERREUR '+m;env.push({erreur:m+' '+f+':'+l})};
window.skyzerQuery=function(q){var m=JSON.parse(q.request);if(m.a==='kit:ready'){setTimeout(function(){Kit._init(D.init);Kit._layout({slot:27,panel:null,zones:[]});Kit._state(D.state)},20)}else if(m.a==='kit:slots'){cases(m.p.at)}
else if(['kit:item','kit:focus','kit:shown'].indexOf(m.a)<0){env.push(m);console.log('-> jeu',JSON.stringify(m))}};
var suite=%(clics)s;setTimeout(function fais(){var c=suite.shift();if(!c)return;var xy=c.split('!'),eq=xy[0].split('>>'),n=eq[0].split('@'),e=document.querySelectorAll(n[n.length-1])[n.length>1?+n[0]:0];if(!e)console.log('INTROUVABLE '+c);else if(eq.length>1){e.focus();e.value=eq[1];e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}))}else if(xy.length>1){var b=e.getBoundingClientRect(),p=xy[1].split(',');['mousedown','mouseup'].forEach(function(t){e.dispatchEvent(new MouseEvent(t,{bubbles:true,clientX:b.left+ +p[0],clientY:b.top+ +p[1]}))})}else e.click();setTimeout(fais,250)},700)})()</script>'''


class Pages(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def rend(self, corps, genre='text/html'):
        corps = corps.encode() if isinstance(corps, str) else corps
        self.send_response(200)
        self.send_header('Content-Type', genre + ('; charset=utf-8' if genre.startswith('text') else ''))
        self.send_header('Cache-Control', 'no-store')
        self.end_headers()
        self.wfile.write(corps)

    def do_GET(self):
        u = urlparse(self.path)
        q, chemin = parse_qs(u.query, keep_blank_values=True), u.path.strip('/')
        if not chemin:
            liens = ''.join(f'<li>{e.name} : ' + ' '.join(f'<a href="/{e.name}/?etat={f.stem}">{f.stem}</a>' for f in sorted(e.glob('*.json'))) for e in sorted(ETATS.iterdir()) if e.is_dir())
            return self.rend(f'<meta charset=utf-8><ul>{liens}</ul>')
        if chemin.startswith('icon/'):
            _, ns, reste = chemin.split('/', 2)
            d = icone(ns, reste)
            return self.rend(d, 'image/svg+xml' if d[:4] == b'<svg' else 'image/png')
        if chemin.split('/')[0] in ('avatar', 'crest', 'terrain'):
            return self.rend(dessin(chemin), 'image/svg+xml')
        if '/' not in chemin and (HTML / chemin / 'index.html').is_file():
            return self.page(chemin, q)
        f = (HTML / chemin).resolve()
        if HTML not in f.parents or not f.is_file():
            self.send_error(404)
            return None
        d = f.read_bytes()
        if f.suffix in ('.js', '.css'):
            d = d.decode('utf8').replace('mod://skyzer_beyond/', '/').replace('/^(mod:', '/^(\\/|mod:').encode()
        return self.rend(d, TYPES.get(f.suffix, 'application/octet-stream'))

    def page(self, ecran, q):
        code = q.get('lang', ['fr_fr'])[0]
        t, etats = noms(code), sorted((ETATS / ecran).glob('*.json'))
        choix = [e for e in etats if e.stem == q.get('etat', [''])[0]] or etats
        brut = json.loads(choix[0].read_text('utf8')) if choix else {}
        init = {'screen': ecran, 'lang': code, 'i18n': langue(code), 'pos': None, 'init': {}, 'me': {'name': 'JLSkyzer', 'face': 'mod://skyzer_beyond/avatar/0.png', 'purse': '12 480,00 ⟡'}}
        if 'menu' in q:
            init |= {'from': 'menu', 'fly': {'x': .52, 'y': .36, 'w': .17, 'h': .28}}
        donnees = json.dumps({'init': init, 'state': resout(brut, t)}, ensure_ascii=False).replace('mod://skyzer_beyond/', '/').replace('</', '<\\/')
        s = (HTML / ecran / 'index.html').read_text('utf8')
        s = re.sub(r'<meta http-equiv="Content-Security-Policy"[^>]*>', '', s).replace('mod://skyzer_beyond/', '/')
        s = s.replace('<head>', '<head>' + PONT % {'donnees': donnees, 'clics': json.dumps([c for c in q.get('clic', [''])[0].split('|') if c]), 'fond': q.get('fond', ['allee'])[0]}, 1)
        return self.rend(s)


if __name__ == '__main__':
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8791
    print(f'http://localhost:{port}/')
    ThreadingHTTPServer(('127.0.0.1', port), Pages).serve_forever()
