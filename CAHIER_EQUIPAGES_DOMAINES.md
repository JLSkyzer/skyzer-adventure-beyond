# Cahier des charges — Équipages et Domaines

> **Statut : validé par Killian le 2026-12-26.** Les recommandations d'E13 s'appliquent. Reporté dans le cahier
> principal (§2.1, §3.1, §6.1, §9.6, §10.1, §14 ter, §14 quater, §18, §19) ; contrats en `docs/ARCHITECTURE.md` §3.19
> et §3.20 ; plans M18 à M21 dans `docs/superpowers/plans/`.
>
> Complète `CAHIER_DES_CHARGES.md` (le « cahier principal », cité §N) ; les sections de ce document sont notées E1,
> E2… Mêmes marques : **[décidé]** par Killian, **[proposé]** par la rédaction, **[à toi]** pour le développeur.
> Le document entier est **[décidé]** depuis sa validation ; les montants restent des exemples réglables.

---

## E1. Objectif

Remplacer **FTB Teams** par les **Équipages** et **FTB Chunks** par les **Domaines**, dans `skyzer_beyond`, puis
retirer FTB Teams, FTB Chunks et leurs compléments du pack.

Ce qu'on y gagne :
- la terre et la vie de groupe entrent dans l'économie, les Chroniques et le lore, au lieu d'être à part ;
- les écrans suivent notre DA (MCEF) ;
- le pack passe de **11 jars liés à FTB à 3**.

Principe directeur : **ne jamais protéger moins bien que FTB Chunks**. FTB reste installé jusqu'à ce que le banc
d'essai commun (E10) le prouve.

### Lore
Les Skyzer ne possédaient pas la terre : ils la **liaient**. Une **Balise de domaine** accorde un lieu à un Sceau, et
le Réseau s'en souvient. Un **Équipage** est un groupe d'Éveillés dont les Sceaux sont liés entre eux.

| Système | Nom en jeu (fr / en) |
|---|---|
| Équipe | Équipage / Crew |
| Terrain protégé | Domaine / Domain |
| Bloc qui le crée | Balise de domaine / Domain Beacon |
| Partie louée ou vendue | Parcelle / Plot |
| Argent commun | Caisse / Vault |

---

## E2. État des lieux (relevé le 2026-12-26 dans les jars et réglages du pack)

### E2.1 Les 11 jars
| Jar | Sort |
|---|---|
| FTB Teams 2001.3.2 | retiré |
| FTB Chunks 2001.3.8 | retiré |
| FTB Chunks - Modded Support | retiré (couleurs de la carte FTB, dont la minicarte est déjà désactivée chez Killian) |
| ftbchunkscompatibility | retiré |
| ftbxaerocompat | retiré, remplacé par notre affichage sur Xaero (E7.2) |
| FTB Teams Offline Enabler | retiré (corrige FTB Teams en mode offline ; notre système y marche d'origine) |
| Teams Friendly Fire | retiré, remplacé par le réglage d'Équipage (E3.5) |
| FTB XMod Compat | retiré : ses modules concernent Quests, Teams, Chunks et des permissions FTB. **À confirmer** par un démarrage du pack sans lui |
| FTB Ultimine, FTB Library, Create Ultimine | **gardés** |

### E2.2 Ce que notre mod a déjà
- `chronicles.team.TeamResolver` : une interface d'équipe dont FTB Teams n'est qu'une implémentation. Utilisée par les
  Chroniques, les Ruines et la Vigie.
- `essentials.rtp.ClaimCheck` : « ce chunk est-il réclamé ? ». Utilisée par `/rtp` et les météores.
- `protection.zone` (spawn, Cité) : casse, pose, seaux, piétinement, pistons, PvP, explosions, feu, liquides, mobs.
- `EconomyService`, `MailService`, le livre et ses onglets, le socle MCEF, le journal des actions.

**Ce qui manque aux zones pour servir aux Domaines** : elles ne filtrent ni l'ouverture des conteneurs, ni les
interactions avec les blocs et entités, ni les objets utilisés ; elles ne connaissent pas de propriétaire ; et elles
sont parcourues une par une, ce qui ne convient pas à des milliers de chunks.

### E2.3 Qui lit FTB dans le pack
| Mod | Lien constaté | Suite |
|---|---|---|
| SecurityCraft 1.10.2.1 | `TeamHandler` (interface), `TeamUtils.setPrecedence` | pont à écrire |
| TaCZ Turrets 4.6.0 | `FTBTeamsCompat.isAlly(UUID, UUID)` | pont à écrire : sans lui, une tourelle peut tirer sur un coéquipier |
| Xaero (carte et minicarte) | position des coéquipiers : `ISyncedPlayerTrackerSystem` | pont à écrire |
| Sophisticated Core | droit de toucher un bloc ou une entité dans un claim | pont à écrire |
| Create 6.0.8 | trains sur la carte FTB | rien : Create a déjà la même chose pour Xaero |
| All The Leaks | corrige un écran de FTB Library | rien |

### E2.4 Données existantes
Le serveur n'est pas ouvert (§0.2) et un seul monde solo de l'instance contient des données FTB. **Pas d'import** des
équipes ni des claims FTB : on repart de zéro.

---

## E3. Équipages

### E3.1 Règles de base
- Un joueur appartient à **un Équipage au plus**. Sans Équipage, il est « seul » : tout marche, avec ses propres
  progression, solde et Domaine.
- Fonder coûte un prix configurable (exemple : 500 ⟡, détruits).
- Taille maximale configurable (exemple : 8), relevable par permission Erinium.
- Nom de 3 à 24 caractères et sigle de 2 à 5, uniques **sans tenir compte de la casse ni des accents**, avec liste de
  mots interdits en config. Changer de nom : délai configurable.
- **Blason** : une forme, un motif et deux couleurs libres (sélecteur ou code `#rrggbb`) [décidé le 2026-12-26]. Pas d'image envoyée
  par un joueur.
- **Formes et motifs ajoutés par le pack** [décidé le 2026-12-26] : PNG déposés dans `config/skyzer_beyond/crests/shapes` et `patterns`,
  peints avec une couleur d'exemple et ses ombres ; le jeu garde les ombres et met la couleur du joueur. Notice et deux modèles dans le
  dossier, `/skz crew crests reload` pour relire. Le serveur envoie ses images aux joueurs.
- Un joueur non authentifié par le Sceau n'agit pas et ne compte pas comme présent.

### E3.2 Rangs et droits
Quatre rangs, renommables par l'Équipage ; leurs droits sont modifiables, sauf ceux du Capitaine.

| Droit (défaut) | Recrue | Équipier | Second | Capitaine |
|---|---|---|---|---|
| Ouvrir portes et conteneurs du Domaine | oui | oui | oui | oui |
| Construire et casser | non | oui | oui | oui |
| Déposer dans la Caisse | oui | oui | oui | oui |
| Retirer de la Caisse (plafond par jour) | non | non | oui | oui |
| Inviter | non | non | oui | oui |
| Exclure un rang inférieur | non | non | oui | oui |
| Étendre ou réduire le Domaine, gérer les Parcelles | non | non | oui | oui |
| Rangs, alliances, nom, blason | non | non | non | oui |
| Dissoudre, transmettre | non | non | non | oui |

La Recrue sert de période d'essai : elle entre, mais ne peut ni casser la base ni vider la Caisse. Un conteneur peut
être réservé à un rang minimal (E5.4).

### E3.3 Vie de l'Équipage
- Invitation valable 7 jours, acceptée depuis l'écran, la commande ou le Relais postal ; candidatures possibles si
  l'Équipage s'affiche « ouvert ».
- **Départ ou exclusion** : effet immédiat sur tous les droits, dans le même tick, écrans et conteneurs ouverts
  compris. L'argent mis en Caisse y reste.
- **Capitaine absent** : après 30 jours sans connexion (configurable), le Second le plus ancien peut reprendre le
  commandement ; à défaut, l'Équipier le plus ancien. Le staff peut toujours transmettre.
- **Dissolution** : double confirmation. La Caisse va au Capitaine, son Domaine devient personnel dans la limite de ce
  qu'un joueur seul peut tenir ; le reste est libéré après 7 jours, avec un courrier à chaque membre.
- **Alliances** : toujours acceptées par les deux côtés, rompues par un seul. Un allié n'a par défaut que le droit
  d'interagir, jamais de construire.

### E3.4 Caisse
- Un compte de l'`EconomyService` au nom de l'Équipage : mêmes règles (`long` de centimes, atomicité, journal §5.4).
- Dépôt et retrait depuis l'écran, avec motif facultatif. **Historique visible par tous les membres** : qui, combien,
  quand, pourquoi.
- Plafond de retrait par jour et par rang.
- Paie l'entretien du Domaine, ses extensions et ses améliorations.
- **N'apparaît pas** dans `/baltop`, ni dans la recherche de joueur de `/pay` ; elle a son propre classement.
- Types de transaction à ajouter **à la fin** de `TxType` : `CREW`, `DOMAIN`, `RENT`.

### E3.5 PvP
- « PvP partout » (§0.2) **ne change pas** : un Domaine n'empêche jamais de se battre.
- Réglage « tirs entre membres » : **désactivé par défaut**, étendu aux alliés au choix du Capitaine. Couvre mêlée,
  projectiles, balles TaCZ, potions néfastes, animaux et montures apprivoisés.

### E3.6 Chroniques et Contrats
Règle actuelle (M7) : la progression suit l'équipe, sans fusion ; chacun réclame ses récompenses. Conséquence : fonder
une équipe repart de zéro, et rejoindre une équipe avancée permet de réclamer tout ce qu'elle a fini. On la précise :
- **Fonder** : l'Équipage reprend la progression du fondateur.
- **Rejoindre** : on voit la progression de l'Équipage ; les quêtes finies **avant** l'arrivée ne se réclament pas.
- **Partir** : on retrouve sa progression personnelle, plus les quêtes réclamées pendant l'Équipage.
- Aucune récompense n'est jamais donnée deux fois au même joueur (règle existante, conservée).
- **Contrat d'Équipage** : un Contrat hebdomadaire commun, tiré par le générateur existant (§11.2) avec des quantités
  adaptées aux membres **actifs** ; la récompense va à la Caisse, plus une part de réputation à chaque participant.
  Seuil minimal de participation, pour qu'un compte inactif ne rapporte rien.

### E3.7 Affichage
- Sigle coloré dans le chat et la liste des joueurs. Vérifier la cohabitation avec les préfixes d'Erinium Rank.
- Discussion d'Équipage : `/c <message>` ou bascule. Le mute du serveur s'y applique ; `/ignore` aussi.
- Classements sur les Plaques du spawn : Caisse et Contrats d'Équipage.

---

## E4. Domaines : acquérir et garder

### E4.1 Balise de domaine
- Bloc `ProtectedBlock` (incassable, §9.6), craftable au début de l'Acte I. La poser crée le Domaine : un **noyau de
  3 × 3 chunks**, gratuit.
- Un Domaine appartient à un joueur **ou** à un Équipage. Toute la colonne est protégée, du bas au sommet du monde.
- Avant la pose, le contour est montré au sol avec le nom de ce qui gêne.
- Rejoindre ou fonder un Équipage ne donne **pas** son Domaine : le propriétaire choisit « apporter mon Domaine ».
- Nombre de Domaines (exemples) : 1 par joueur ; pour un Équipage, 1 principal et 2 avant-postes. Il faut au moins un
  avant-poste possible pour la lune et la Cité Figée.

### E4.2 Où
Refusé, avec la raison affichée :
- toute zone `NO_CLAIM` (spawn, quartiers), les ponts de la Cité ;
- un chunk qui recoupe une Ruine, une arène de Gardien ou un avant-poste skyzéen : ces lieux restent à tous ;
- un chunk déjà lié, ou à moins de 2 chunks d'un Domaine étranger non allié (configurable) ;
- une dimension de la liste noire.

Les îles de la Cité et la lune se lient comme le reste (colonisation, §14 ter).

### E4.3 S'étendre
- On achète chunk par chunk, **collé** au Domaine, en cliquant sur la carte. Sélection multiple avec total avant achat.
- Prix croissant : `prix(n) = base × (1 + pas × n)`, `n` étant le nombre de chunks déjà achetés. Exemple :
  base 100 ⟡, pas 5 %. Argent **détruit** : c'est un puits de monnaie.
- Libérer un chunk rend 50 % de son prix (configurable). Le noyau ne se libère qu'avec la Balise ; une libération qui
  couperait le Domaine en deux est refusée.
- Plafonds d'exemple : 64 chunks pour un joueur, 256 pour un Équipage ; relevables par permission. Pour mémoire, FTB
  Chunks en donne 500 gratuits aujourd'hui.

### E4.4 Entretien
- Prélevé chaque semaine sur la Caisse ou le solde, **seulement au-delà du noyau**. Montant affiché avant tout achat.
- Impayé, un courrier à chaque étape :
  1. de 0 à 7 jours : rien ne change, avertissement ;
  2. ensuite : améliorations suspendues, extension bloquée ;
  3. après 21 jours : un chunk libéré par jour, le dernier acheté d'abord ;
  4. **le noyau n'est jamais perdu pour impayé**.
- Le temps ne compte que **serveur allumé**. Une longue absence se prépare : payer d'avance jusqu'à 3 mois.
- Interrupteur général : entretien désactivable en config, et toujours désactivé en solo.

### E4.5 Inactivité
Libération d'un Domaine dont aucun membre ne s'est connecté depuis N jours : **désactivée par défaut**, comme
aujourd'hui dans FTB Chunks. Si activée : avertissements par courrier, puis libération noyau compris.

### E4.6 Améliorations de la Balise
Achetées en Éclats et en matériaux des trois Ordres, par niveau.

| Amélioration | Effet |
|---|---|
| **Veille** | alerte d'intrusion aux membres (E5.6), puis registre des visites |
| **Ancrage** | garde des chunks chargés (exemples : 0 / 4 / 9 / 16). FTB Chunks en permet 25 par équipe. Actif seulement si un membre est connecté, avec prolongation configurable |
| **Voile** | pas d'apparition naturelle de monstres dans les chunks choisis |
| **Seuil** | messages d'accueil et point d'arrivée des visiteurs autorisés |
| **Avant-poste** | un Domaine de plus |

---

## E5. Domaines : protéger

### E5.1 Règle générale
1. **Refus par défaut** : une action de modification est autorisée si son auteur est identifié **et** en a le droit.
2. Une **machine** agit au nom du lieu où elle se trouve : autorisée dans son propre Domaine et ceux du même
   propriétaire, refusée au-delà de la frontière.
3. Un **faux joueur** porteur de l'identité d'un vrai joueur a les droits de celui-ci. Sans identité, il est traité
   comme une machine.
4. Dans le doute, on refuse et on l'écrit dans le journal de diagnostic, avec le mod en cause.
5. Le serveur décide seul ; la carte et les contours du client ne sont que de l'affichage.

### E5.2 Ce qui est protégé
La colonne « FTB » dit ce que son API ou ses événements couvrent ; la colonne « Zones » ce que notre code fait déjà.

| Action d'un étranger | FTB | Zones | Domaines |
|---|---|---|---|
| Casser, poser un bloc | oui | oui | oui |
| Seaux, liquides posés | oui | oui | oui |
| Piétiner les cultures | oui | oui | oui |
| Conteneurs, portes, leviers, machines | oui | **non** | oui, réglable par type |
| Objet utilisé (seau, laisse, étiquette, potion jetable) | oui | en partie | oui |
| Interagir avec une entité (villageois, coffre roulant) | oui | **non** | oui |
| Frapper une entité non vivante (cadre, support d'armure) | oui | **non** | oui |
| Blesser animaux et villageois | à relever | **non** | oui |
| Explosions sur les blocs | oui | oui | oui |
| Pistons à travers la frontière | oui | oui | oui |
| Dégâts des mobs au terrain | oui | oui | oui |
| Liquide et feu venus de l'extérieur | à relever | oui | oui |
| Engins de Create (foreuse, déployeur, train) | à relever | à relever | oui |
| Aspirer ou pousser des objets par-dessus la frontière | à relever | **non** | oui (E5.3) |

« À relever » : non constaté dans le code lu ; le banc d'essai (E10) le dira.

### E5.3 Cas à traiter un par un
- **Mods du pack capables de modifier le terrain** : Create et ses extensions, Create Big Cannons, Mekanism (Digital
  Miner), Immersive Engineering et Petroleum, Immersive Vehicles, Botania, Building Gadgets 2, Construction Wand, FTB
  Ultimine, TaCZ, OC2R, SecurityCraft, Apotheosis, mobs d'Alex's Mobs et Born in Chaos. La liste complète est la
  **première tâche** de M19.
- **Vol par la frontière** : un étranger ne peut pas poser de bloc **au contact d'un bloc à inventaire** d'un Domaine,
  même depuis l'extérieur (tuyau, entonnoir, bras mécanique). Les engins mobiles ne déposent ni ne prennent rien dans
  un Domaine étranger.
- **Trains de Create** : ils traversent un Domaine étranger sur des rails existants, sans rien casser ni poser.
- **Ultimine** : chaque bloc de la sélection est contrôlé, pas seulement le premier.
- **Pas de garde générale sur `Level.setBlock`** : trop coûteuse et source de pannes. On bloque à l'action, par les
  événements Forge, puis par un mixin ciblé quand un mod n'en émet pas.

### E5.4 Réglages du propriétaire
- Par action (construire, interagir, conteneurs, entités, objets) : personne, membres, alliés, tous.
- Autorisation d'un joueur précis, avec durée facultative (« mon ami construit jusqu'à dimanche »).
- **Verrou de conteneur** : rang minimal, ou une seule personne.
- Toujours permis à tous, sauf refus explicite, comme dans FTB Chunks : table de craft, cloche, présentoirs de
  Create, Waystones ; et toujours, sans réglage : **récupérer son propre cadavre** (Corpse). Nos tags de blocs
  reprennent ces cas : `skyzer_beyond:domain/always_interact`, `domain/never_interact`.
- Un joueur bloqué dans un Domaine étranger peut toujours en sortir : `/home`, `/spawn` et `/domain leave` marchent.

### E5.5 Blocs du mod
La protection du §9.6 (propriétaire et staff) reste **au-dessus** du Domaine : le Capitaine ne casse pas l'Étal d'un
membre. En cas d'exclusion, un membre récupère ses blocs protégés par le Relais postal, contenu compris. Les Étals
sont autorisés dans un Domaine : la règle « pas d'Étal dans une zone » (§9.2) ne vise que les zones du serveur.

### E5.6 Alerte d'intrusion
Avec l'amélioration Veille : message discret aux membres quand un étranger entre, une fois toutes les 5 minutes par
visiteur au plus. Un membre du staff en `/vanish` ne déclenche rien. Le visiteur voit toujours le nom du Domaine en
entrant.

### E5.7 Staff
- Permission `skyzer_beyond.domain.bypass`, **inactive par défaut** même pour qui la possède : elle s'active par
  `/skz domain bypass`, pour ne pas casser une base par erreur. Actions écrites au journal (§6.3).
- `/skz domain info|give|release|transfer|setlimit`, `/skz crew info|rename|transfer|dissolve`. Une libération par le
  staff garde une copie restaurable 30 jours.

---

## E6. Parcelles : louer et vendre

- Une **Parcelle** est un pavé de blocs dans un Domaine, délimité par deux clics ou sur la carte.
- **Location** : loyer hebdomadaire, durée, caution facultative. Le locataire construit et ouvre ses conteneurs dans la
  Parcelle, comme chez lui. **Le bailleur n'y touche pas pendant le bail**.
- **Fin de bail** : 7 jours où le locataire récupère ses affaires, sans pouvoir construire. Ensuite seulement, le
  bailleur retrouve ses droits.
- **Impayé** : 3 jours de délai, puis fin de bail normale. Le bailleur ne peut pas exclure sans ce délai.
- **Vente** : droits définitifs sur la Parcelle, revendable. Tant qu'elle existe, le Domaine ne peut pas libérer ces
  chunks de lui-même.
- **Domaine qui disparaît** (entretien, dissolution, staff) : les chunks contenant une Parcelle louée ou vendue sont
  libérés en dernier ; ses occupants ont 14 jours et un courrier.
- **Aucune taxe** sur ces échanges (§3.2 [décidé]). Annonces dans l'annuaire, à côté des Étals : consultation à
  distance, signature **sur place**.

---

## E7. Écrans et carte

### E7.1 Écrans MCEF
| Écran | Contenu |
|---|---|
| Onglet **Équipage** du livre | accueil (créer, rejoindre), membres et rangs, Caisse, alliances, réglages, blason |
| Écran de la **Balise** (et onglet **Domaine**) | carte, chunks et coût, droits, améliorations, entretien, Parcelles, registre |

- Carte : grille de chunks sur un fond vu de dessus, calculé par le client **à partir des chunks qu'il a déjà
  chargés**. Le serveur n'envoie que les Domaines autour du joueur, jamais la liste complète.
- Les règles du §14 bis s'appliquent. Noms d'Équipage, sigles et motifs sont du texte de joueur : jamais injectés dans
  un script.
- Contour dans le monde : touche pour montrer les frontières proches, plus l'aperçu avant pose.
- **Maquettes à valider par Killian** avant de coder les écrans, comme pour les autres.

### E7.2 Xaero
- Domaines colorés sur la carte et la minicarte, avec le nom au survol. Xaero a une classe prévue pour cela
  (`ChunkHighlighter`) ; l'inscrire demande probablement un mixin, comme le fait `ftbxaerocompat`.
- Position des coéquipiers, via `ISyncedPlayerTrackerSystem`. Chacun peut masquer la sienne.
- Les Domaines étrangers ne s'affichent que si leur propriétaire les a laissés visibles (oui par défaut).
- Xaero absent ou d'une autre version : on perd l'affichage, jamais la protection.

---

## E8. Commandes et permissions

| Commande | Rôle |
|---|---|
| `/crew` | ouvre l'écran ; `create`, `invite`, `join`, `leave`, `kick`, `transfer`, `disband` |
| `/c [message]` | discussion d'Équipage |
| `/domain` | ouvre l'écran ; `info`, `borders`, `plot`, `visit`, `allow`, `revoke`, `lock`, `unlock`, `leave` |

Nœuds `skyzer_beyond.command.<nom>`, plus des `PermissionKey` : `crew.max_members`, `domain.max_chunks`,
`domain.max_domains`, `domain.max_loaded`. La limite d'un Équipage est celle de la config, ou la meilleure de ses
membres [à toi, mais la règle doit rester stable quand un membre se déconnecte].

---

## E9. Technique

### E9.1 Paquets et contrats
- `crew` : `CrewService`, qui fournit une nouvelle implémentation de `TeamResolver`. **Les Chroniques, les Ruines et la
  Vigie ne changent pas**, sauf les règles d'E3.6.
- `domain` : `DomainService` et `DomainRules` (règles pures, testées en JUnit). `ClaimCheck` interroge les Domaines **et**
  FTB Chunks pendant la cohabitation.
- `compat.securitycraft`, `compat.taczturrets`, `compat.xaero`, `compat.sophisticated` : isolés derrière `isLoaded`.
- Les zones du serveur (spawn, Cité) **priment** sur les Domaines. Les deux systèmes partagent les mêmes écouteurs,
  pour ne pas maintenir deux fois la liste des cas.
- Contrats à inscrire dans `docs/ARCHITECTURE.md` au moment du plan.

### E9.2 Données
- `SavedData` `crews` et `domains`, dans `<monde>/skyzer_beyond/`. Identifiant d'Équipage : UUID aléatoire, jamais le
  nom ni l'UUID d'un joueur.
- Achat d'un chunk : débit et attribution dans le même appel, sur le fil du serveur, ou rien (§5.5).
- Fichier illisible : le mod **ne démarre pas « sans protection »**. Il reprend la dernière copie saine ; à défaut, il
  bloque la construction hors staff et prévient dans les logs.

### E9.3 Performances
- Index par dimension et par chunk, en lecture directe : le coût ne dépend pas du nombre de Domaines.
- Explosions et Ultimine : une seule recherche par chunk touché.
- Objectif, **à mesurer** avec Spark : moins de 0,2 ms par tick en moyenne avec 20 joueurs et 5 000 chunks liés.
- Ancrage : plafond global de chunks chargés en config, tous Domaines confondus.

### E9.4 Droits d'auteur
Lire le comportement de FTB pour le comparer est permis ; **recopier son code ne l'est pas**. Tout est écrit de zéro.

---

## E10. Banc d'essai commun (condition du retrait de FTB)

Un même jeu d'essais, lancé deux fois sur la copie du pack : une fois avec FTB Chunks, une fois avec les Domaines.
- Chaque ligne d'E5.2 et chaque mod d'E5.3 devient un essai : un étranger ou sa machine tente l'action ; on vérifie
  que le bloc, le contenu et l'entité n'ont pas bougé.
- Chaque essai a son **témoin** : la même action par le propriétaire doit réussir. Une protection qui bloque tout le
  monde est un échec.
- **Règle de passage** : aucun cas protégé par FTB et pas par nous. Chaque exception est écrite et validée par Killian.
- Ce qui ne s'automatise pas (visée TaCZ, canon, véhicule) se vérifie en jeu, à deux clients.

---

## E11. Critères d'acceptation

Numérotation à la suite du §18.

**Équipages**
59. Deux joueurs fondent un Équipage : la progression du fondateur est reprise, et le second ne réclame pas les quêtes
    finies avant son arrivée.
60. Un membre exclu pendant qu'il a un coffre de la base ouvert : l'écran se ferme et il ne prend plus rien.
61. Un Second qui dépasse son plafond de retrait est refusé ; l'historique montre chaque mouvement ; `/baltop` ne
    montre pas la Caisse.
62. Tirs entre membres coupés : épée, flèche et balle TaCZ ne blessent pas ; une tourelle ne vise pas un coéquipier.
63. Deux noms qui ne diffèrent que par la casse ou les accents : le second est refusé.

**Domaines**
64. Balise posée : 3 × 3 chunks protégés aussitôt, et encore après l'arrêt brutal du serveur.
65. Achat de 5 chunks avec un solde pour 4 : rien n'est acheté, rien n'est débité.
66. Le banc d'essai (E10) passe en entier.
67. Entretien impayé : les étapes se suivent dans l'ordre, le noyau reste. Serveur éteint 10 jours : aucun jour compté.
68. Pose refusée sur le spawn, une Ruine, un pont de la Cité et près d'un Domaine étranger, avec la bonne raison.
69. Location : le bailleur ne peut ni ouvrir ni casser dans la Parcelle pendant le bail ; le locataire récupère ses
    affaires pendant les 7 jours suivants.
70. Carte de Xaero : les Domaines s'affichent. Sans Xaero, le jeu démarre et la protection marche.
71. Membre du staff sans `/skz domain bypass` : bloqué comme un joueur.

**Général**
72. Le pack démarre, serveur et client, avec 3 jars FTB au lieu de 11, sans nouvelle erreur au log.
73. Le mod démarre et protège avec, puis sans FTB Teams et FTB Chunks.
74. Mesure Spark d'E9.3 faite et notée.

---

## E12. Jalons

| # | Jalon | Contenu | Résultat visible |
|---|---|---|---|
| M18 | Équipages | E3, ponts SecurityCraft, tourelles et Xaero (coéquipiers) | vidéo + FTB Teams devient inutile à notre mod |
| M19 | Domaines, protection | relevé des mods, E4.1 à E4.3, E5, banc d'essai sur FTB **puis** sur nous | vidéo + rapport du banc |
| M20 | Domaines, vie | E4.4 à E4.6, E6, carte Xaero | vidéo |
| M21 | Retrait de FTB | essais du pack complet sur la copie, puis pack réel **avec l'accord de Killian** | 8 jars de moins |

FTB Teams ne peut partir qu'**avec** FTB Chunks, qui en dépend : rien ne sort du pack avant M21. Si M19 ne passe pas le
banc, on garde les Équipages et FTB Chunks reste : `CrewService` devra alors recopier ses membres vers FTB Teams, pour
que les deux ne se contredisent pas.

### Hors périmètre
- Guerres, sièges, conquête ou pillage autorisé d'un Domaine.
- Import des données FTB ; remplacement de FTB Ultimine.
- Une minicarte maison : Xaero reste.
- Image de blason envoyée par un joueur.

### Modifications du cahier principal, une fois ce document validé
- §2.1 : FTB Teams n'est plus la source des équipes. §3.1 : deux systèmes de plus.
- §6.1, §9.6, §10.1, §14 ter (colonisation) et §14 quater : « FTB Chunks / Teams » devient « Domaines / Équipages ».
- §18 et §19 : critères 59 à 74, jalons M18 à M21.

---

## E13. Questions tranchées

Validation du 2026-12-26 sans remarque : les recommandations s'appliquent.

| # | Question | Recommandation |
|---|---|---|
| 1 | La terre se paie-t-elle ? | Oui : noyau gratuit, extension payante |
| 2 | Entretien hebdomadaire ? | Oui, sans jamais perdre le noyau |
| 3 | Peut-on piller ou assiéger une base ? | Non : combat partout, bases intouchables |
| 4 | Combien de membres au plus ? | 8 |
| 5 | Location et vente de Parcelles dès le départ ? | Oui, mais en M20 |
| 6 | Noms « Équipage », « Domaine », « Balise » ? | Les garder |

Les montants restent des exemples : l'équilibrage est le travail de Killian (§0.2 bis [décidé : moteur seul]).
