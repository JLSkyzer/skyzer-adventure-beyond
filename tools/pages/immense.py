"""Fabrique un livre de 100 chapitres et 10 000 quêtes pour le banc d'essai des pages : book/?etat=immense

Le fichier pèse plus d'un mégaoctet : il est ignoré par git, relancer ce script pour l'avoir.
"""
import json
from pathlib import Path

ETATS = Path(__file__).parent / 'etats/book'
MOTS = ['Réseau', 'Sève', 'Forge', 'Givre', 'Comptoir', 'Écho', 'Atelier', 'Ruine', 'Orbite', 'Racine']
ICONES = ['oak_log', 'iron_ingot', 'redstone', 'compass', 'blaze_rod', 'ender_pearl', 'book', 'bucket', 'diamond', 'clock']
COULEURS = ['#ff7a45', '#3ee6c4', '#fbbf24', '#38bdf8', '#a855f7']
icone = lambda i: {'$item': {'id': 'minecraft:' + ICONES[i % 10], 'count': 1}}


def statut(chapitre, q):
    fini = 60 - chapitre * 3
    return 'complete' if q < fini else 'in_progress' if q < fini + 2 and fini >= 0 else 'available' if q < fini + 4 and fini >= 0 else 'locked'


s = {'act': 1, 'canEdit': True, 'unclaimed': 2, 'followed': '',
     'groups': [{'id': f'g{i}', 'title': f'Acte {i + 1} : {MOTS[i]}', 'color': COULEURS[i % 5]} for i in range(10)], 'chapters': [], 'index': {}}
for c in range(100):
    etats = [statut(c, q) for q in range(100)]
    s['chapters'].append({'id': f'c{c}', 'title': f'{MOTS[c % 10]} {c + 1}', 'icon': icone(c), 'group': f'g{c // 10}', 'act': 1, 'count': 100, 'done': etats.count('complete'), 'claim': 2 if c == 12 else 0})
    for q in range(100):
        s['index'][f'q{c}_{q}'] = {'chapter': f'c{c}', 'title': f'{MOTS[q % 10]} de {MOTS[(q // 10 + c) % 10].lower()} n° {q + 1}', 'status': etats[q], 'claimable': c == 12 and q < 2}
c = 4
s['chapter'] = {'id': f'c{c}', 'title': s['chapters'][c]['title'], 'description': '', 'order': [f'q{c}_{q}' for q in range(100)], 'quests': {
    f'q{c}_{q}': {'title': s['index'][f'q{c}_{q}']['title'], 'description': 'Une étape du grand Réseau. ' * 12, 'icon': icone(q), 'shape': ['square', 'circle', 'hexagon', 'gear', 'diamond'][q // 20], 'size': 1, 'x': q // 10 * 2, 'y': q % 10 * 1.5,
                  'optional': False, 'repeatable': False, 'status': statut(c, q), 'suggested': False, 'claimable': False, 'objectives': [{'index': 0, 'type': 'item', 'current': 3, 'required': 16, 'consume': False, 'label': '', 'target': ICONES[q % 10], 'icon': icone(q)}],
                  'rewards': [], 'needs': [], 'need': 0, 'left': 0} for q in range(100)}, 'links': [{'from': f'q{c}_{q}', 'to': f'q{c}_{q + 10}', 'done': q < 40} for q in range(90)]}
(ETATS / 'immense.json').write_text(json.dumps(s, ensure_ascii=False), encoding='utf8')
print('10 000 quêtes dans 100 chapitres')
