# M21 — Retrait de FTB : plan d'implémentation

**But :** prouver, sur la copie du pack, que huit jars FTB peuvent partir ; préparer le geste sur le pack réel.

**Spec :** `CAHIER_EQUIPAGES_DOMAINES.md` E2.1, E10, E12, E11 (66, 72, 73).

## Contraintes
- L'instance réelle n'est jamais modifiée sans l'accord explicite de Killian.
- Rien ne se retire tant que la règle de passage d'E10 n'est pas remplie.

## Tâches
### 1. Banc sur la copie du pack
- [x] Le banc de M19, avec FTB Chunks puis avec les Domaines ; écarts écrits dans `docs/verifications/m19-banc.md`.
### 2. Copie sans les huit jars
- [x] FTB Teams, FTB Chunks, Modded Support, ftbchunkscompatibility, ftbxaerocompat, Teams Offline Enabler, Teams Friendly Fire, XMod Compat.
- [ ] Serveur puis client : critère 72 (comparaison des erreurs des deux journaux), critère 73.
### 3. Dépendances du mod
- [x] FTB Teams et FTB Chunks restent optionnels dans `mods.toml` : le mod marche avec et sans.
### 4. Pack réel
- [x] `docs/PACK_RETRAIT_FTB.md` : liste exacte, sauvegarde, retour arrière. Exécution **avec l'accord de Killian**.
