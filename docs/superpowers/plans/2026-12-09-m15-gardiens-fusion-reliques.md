# M15 — Gardiens de la Rupture, Noyau de Fusion, reliques : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ajouter les trois Gardiens de la Rupture (arènes qui se réarment, butin par participant, Boussole de résonance), le Noyau de Fusion (multibloc mana Botania + FE + rotation Create, recettes `skyzer_beyond:fusion` visibles dans JEI) et 11 reliques Curios plafonnées et désactivables.

**Architecture:** `world.guardian` porte le contrat commun `GuardianFight` (participants, mise à l'échelle, barre de boss, butin par participant), les trois entités GeckoLib, le bloc `arena_core` et le registre des arènes (`SavedData`). `fusion` porte le multibloc (contrôleur + bordure + ports), le type de recette, le processus pur et l'écran MCEF hybride ; `compat.jei` la catégorie JEI. `relic` porte l'emplacement Curios `relic`, l'objet `RelicItem` et les effets pilotés par la config.

**Tech Stack:** Forge 47.4.20 (Minecraft 1.20.1, mappings officiels, Java 17), GeckoLib 4.8.6, Curios 5.14.1, Botania 1.20.1-456, Create 6.0.8, JEI 15 (optionnel), MCEF 2.1.6 via le socle M0b, JUnit 5, GameTests Forge.

**Spec:** `CAHIER_DES_CHARGES.md` §14 ter (« Les trois Gardiens de la Rupture », « La Fusion — Noyau de Fusion », « Reliques », et la phrase « Un grand complexe par famille abrite l'arène de son Gardien… Boussole de résonance » de « Ruines skyzéennes »), §14 bis, §15, §16, §17 ; contrat `docs/ARCHITECTURE.md` (§3.17 `GuardianFight`, `FusionRecipe`).

**Dépendances :** M2 (`economy.reward.ItemDelivery.giveOrMail`) ; M0a (`core.command.SkzRoot`, `DataDir.installDefaults` et `defaults/skyzer_beyond/index.txt`, `SkyzerServerConfig`, `ModRegistries`, `SkyzerNetwork`/`PacketRegistrar`/`Guard`, `SkyzerData`, `Perms`, `Texts`, `MailService`/`Mail`/`MailKind`, `SkyzerOrder`, `ProtectedBlock`) ; M0b (`WebScreens.declare`, `WebNet.openMenu/push/close`, `WebActionRouter.register`, `WebSessions`, `web.HybridMenu`, `WebSlotZone`, `WebJson`, `client.web.HybridWebScreen`, `client.web.WebScreenRegistry`, kit de pages, `WebI18n`) ; M5 (point d'extension des améliorations de Messager) ; M8 (fichier d'exemple `defaults/skyzer_beyond/titles/titles.json`, type de récompense `title`) ; M9 (`codex.CodexItems.fragment(String, int)`, format des collections du Codex, `codex.ResonanceLocator`, `codex.ResonanceCompass.setLocator`, objet `resonance_compass`) ; M12bis (`Leaderboards`, `LeaderboardProvider`, `LeaderboardEntry`, `RumorSources`, `RumorSource`, `SchemPlacer` pour les GameTests, `world.entity.SkyzerGeoEntity` et `world.entity.ai.TickThrottle` (Tâche 16)) ; M13 (`world.SkyzerMaterials`, grands complexes des trois familles, tags `guardian_complexes*`). **M15 s'exécute avant M14** : M14 consomme `GuardianFight` et les reliques des mini-boss définis ici.

**Critères §18 :** 42, 43, 46.

## Global Constraints

- Minecraft 1.20.1, Forge **47.4.20** exactement, Java 17, mappings `official` ; aucune signature 1.21 ni NeoForge (§16).
- `mod_id` `skyzer_beyond`, paquet `fr.eriniumgroup.skyzer` ; identifiants de code en anglais, commentaires, Javadoc et commits en français (ARCHITECTURE §1).
- Tout texte visible par clé de traduction présente dans `en_us.json` **et** `fr_fr.json` (§2).
- Tout écran ouvert = page MCEF ; écran avec cases = `HybridWebScreen` (§14 bis). Restent natifs : HUD, barre de boss, rendu dans le monde.
- Serveur autoritaire : chaque paquet / action de page validé côté serveur (`Guard.near` 8.0, `Guard.realPlayer`) (§16).
- Aucune classe `net.minecraft.client.*` hors de `client.*` ; JEI nommé seulement dans `compat.jei` (garde `IsolationTest`).
- Montants et quantités (mana, FE, progression) jamais dans une `DataSlot` : état poussé par `WebNet.push` (§16).
- Objets remis hors inventaire : `MailService.deliver` (jamais `Inventory.add` sans contrôle, note BDC « Inventory.add en mode créatif détruit ce qui ne rentre pas »).
- Toute fréquence et tout délai configurables (§14 ter) ; section de config avec `enabled` (ARCHITECTURE §3.1).
- Visuels : Blockbench (skills `blockbench-*`), DA de `LORE_ET_DA.md` (Sève `#1D9E75`/`#34d399`, Engrenage `#fb923c`/`#fbbf24`, Étoiles `#a855f7`/`#38bdf8`, ornement `#c9850a`), **aperçu validé par Killian avant intégration** (§0.2 bis). Si le serveur MCP Blockbench ne répond pas : s'arrêter et le signaler, ne pas produire d'images d'une autre façon.
- Tout lancement de Minecraft (`runGameTestServer`, `runServer`, `runClient`) suit `docs/LANCER.md` (verrou, heure de fin, rappel). Lire la ligne `All N required tests passed` dans `run-gametest/logs/latest.log` (note BDC : le code de sortie ne suffit pas).
- Gardiens inactifs quand aucun joueur n'est dans l'arène ; IA sans recherche de chemin à chaque tick (§17).
- Commandes : sous-commandes ajoutées à la racine commune `SkzRoot.literal().then(...)` dans le `RegisterCommandsEvent` du système, jamais de racine `skz` propre ; nœud `skyzer_beyond.command.skz.<sous-commande>` par `Perms.command("skz.<sous>", false)`.
- Fichiers d'exemple de config (collections du Codex…) : dans `src/main/resources/defaults/skyzer_beyond/<chemin>` **et** une ligne par fichier dans `src/main/resources/defaults/skyzer_beyond/index.txt` ; `DataDir.installDefaults()` (M0a) les copie sans écraser.
- `SaveOnStop` (M0a) ne fait que marquer sales les `SavedData` : `ArenaRegistry` appelle `setDirty()` à **chaque** changement et reste cohérente à tout instant (§5.5).
- Commits en français, seulement les fichiers modifiés ; **commit puis `git push origin master` après chaque tâche vérifiée** (dépôt public `origin`, `https://github.com/JLSkyzer/skyzer-adventure-beyond`, branche `master`) : chaque étape « Commit » ci-dessous est suivie du push.

## Review Focus

1. **Un joueur qui se déconnecte en plein combat** : s'il a participé, il reçoit son butin au Relais postal (`MailKind.REWARD`), il n'est ni oublié ni payé deux fois → GameTest `participantDeconnecteRecoitSonButinAuCourrier` (Tâche 2).
2. **Un tiers qui achève le Gardien après une seule flèche** : il n'est participant que s'il a infligé ≥ 2 % de la vie effective ; les vrais participants gardent leur butin → JUnit `ParticipationTest.tiersSousLeSeuilNEstPasParticipant` (Tâche 1) et GameTest `voleurDeDernierCoupSansButin` (Tâche 2).
3. **Arrêt du serveur en plein combat** : au redémarrage l'arène repasse `READY`, le Gardien (non sauvegardé) n'est pas dupliqué, aucun butin n'est donné → GameTest `arenaActiveRevientPreteApresRechargement` (Tâche 5).
4. **Noyau de Fusion dont la rotation tombe ou dont le mana manque en cours de recette** : la recette se met en pause sans rien perdre ni consommer d'ingrédient, puis reprend → JUnit `FusionProcessTest.pauseSansPerteQuandUneEntreeManque` (Tâche 10).
5. **Deux reliques identiques équipées / config qui désactive une relique déjà portée** : la seconde est refusée ; l'effet s'arrête sans déséquiper → GameTests `memeReliqueRefuseeDeuxFois`, `reliqueDesactiveeSansEffet` (Tâche 16).

## Écarts au contrat (à signaler)

- **`GuardianFight` détaillé ici** (ARCHITECTURE §3.17 n'en donne que le rôle) : signatures exactes en Tâche 2, à reprendre telles quelles par M14 (mini-boss) et M17 (défis de quartier, boss final).
- **`world.entity.ai.TickThrottle`** et **`world.entity.SkyzerGeoEntity`** : propriétaire unique M12bis (Tâche 16) ; consommés ici, jamais recréés.
- **Arène dans les grands complexes de M13** : ARCHITECTURE ne dit pas comment M15 trouve le centre de l'arène. Choix : bloc `skyzer_beyond:arena_core` posé par la poignée du marqueur `arena_core` que M13 met au centre de l'arène de chaque grand complexe (Tâche 6) ; tags de structure `skyzer_beyond:guardian_complexes[/seve|/engrenage|/etoiles]` fournis par M13. La poignée est enregistrée **globalement** au setup commun (`FMLCommonSetupEvent`), car la génération du monde ne lit que le registre global de `SchemMarkers` ; un GameTest passe par `/place structure` pour couvrir ce chemin.
- **i18n des pages (contrat M0b)** : l'écran `fusion` est déclaré par `WebScreens.declare("fusion", "skyzer_beyond.fusion.screen.", "skyzer_beyond.fusion.part.")` (Tâche 14).
- **Composants de la fusée tier 5** : ids fixés ici `skyzer_beyond:fusion_engine`, `fusion_tank`, `fusion_plating` ; M16 les consomme dans sa recette de fusée.
- **Améliorations ultimes des Messagers** : objets `skyzer_beyond:messenger_upgrade_speed_ultimate`, `messenger_upgrade_cargo_ultimate`, `messenger_upgrade_dimensional_ultimate`, branchés sur le point d'extension de M5 (non décrit dans ARCHITECTURE) ; M17 ajoutera Givre éternel / Cristal de mémoire à leurs recettes (`data/skyzer_beyond/recipes/fusion/messenger_upgrade_*.json`).
- **Relique ultime du boss final** : objet `skyzer_beyond:echo_crown` défini ici ; M17 le donne en butin.
- **Reliques des mini-boss** : `bramble_thorn`, `rogue_core`, `herald_plume` définies ici ; M14 les met dans le butin.
- **Boussole de résonance** : objet possédé par M9 (`codex.ResonanceCompassItem`) ; M15 ne fournit que `GuardianResonanceLocator` installé par `ResonanceCompass.setLocator` (Tâche 7).
- **Panthéon** : `LeaderboardEntry.value` des classements `guardian_<id>` = horodatage (epoch ms) de la première victoire du joueur, rang = ordre chronologique. M12bis les affiche en date grâce à `ValueFormat.DATE` (enregistrement à trois arguments).

## Décisions prises ici ([à toi] et [proposé] du cahier)

| Sujet | Décision | Raison |
|---|---|---|
| Mise à l'échelle de la vie selon les joueurs [proposé] | La vie de base reste ≤ 1024 ; la vie effective est multipliée en **divisant les dégâts reçus** par `hpMultiplier(n)` ; dégâts infligés × `damageMultiplier(n)` | `Attributes.MAX_HEALTH` est plafonné à 1024 (lu par javap : `RangedAttribute(…, 20.0, 1.0, 1024.0)`) ; AttributeFix du pack lève ce plafond mais le mod ne doit pas en dépendre |
| Participant [proposé] | Joueur réel ayant infligé ≥ `minDamageShare` (2 %) de la vie effective, par lui-même, ses projectiles ou ses animaux apprivoisés | Empêche le vol de victoire (cahier) sans payer les spectateurs |
| Butin [proposé] | Chaque participant : son Cœur (100 %), la relique du Gardien (`relicChance` 25 %), 1 fragment du Codex (collection `rupture`), plus la table de loot `skyzer_beyond:entities/guardian_<ordre>` tirée pour lui | « Cœur + reliques et fragments » ; une relique garantie à chaque combat inonderait le serveur |
| Délai de réarmement | 36 000 ticks de jeu (30 min) par défaut ; compté en temps de jeu (ne court pas serveur éteint) | Configurable (§14 ter) ; reprise prévisible après arrêt |
| Cœurs dans la Fusion | Catalyseurs **non consommés** : 3 cases « Cœur » du Noyau ; une recette `requires_hearts` exige les trois | Lore « avec les trois Cœurs, il permet de bâtir » ; évite de refaire 3 Gardiens par objet |
| Emplacement des reliques | Un type d'emplacement Curios propre `relic`, **3 cases**, une même relique une seule fois | Plafond PvP simple (§14 ter) ; les emplacements de Curios ne sont pas actifs sur le joueur sans fichier `entities` |
| Nombre de reliques [proposé 8-12] | 11 (tableau Tâche 16) | Couvre toutes les sources du cahier |

## Carte des fichiers

```
src/main/java/fr/eriniumgroup/skyzer/
  (world/entity/ai/TickThrottle.java : fourni par M12bis, consommé)
  world/guardian/ScalingRule.java  GuardianPhases.java  AbilityClock.java  Participation.java   (T1)
  world/guardian/GuardianFight.java  FightSettings.java  LootDelivery.java  GuardianFightHooks.java (T2)
  world/guardian/GuardianConfig.java  GuardianSetup.java  GuardianContent.java                  (T2, T4)
  world/guardian/GuardianEntity.java  SeveGuardian.java  GearGuardian.java  StarGuardian.java  StarBolt.java (T4)
  world/guardian/HeartItem.java                                                                 (T4)
  world/guardian/arena/ArenaCoreBlock.java  ArenaCoreBlockEntity.java  ArenaRegistry.java  ArenaState.java  ArenaFamily.java (T5)
  world/guardian/compass/GuardianResonanceLocator.java  StructureLocator.java                    (T7)
  world/guardian/GuardianBoards.java  GuardianRumors.java  ApproxDirection.java  GuardianCommands.java (T8)
  fusion/FusionRecipe.java  FusionRecipeSerializer.java  CountedIngredient.java  FusionMatcher.java  (T9)
  fusion/FusionProcess.java                                                                     (T10)
  fusion/FusionStructure.java  PartKind.java  FusionCoreBlock.java  FusionCoreBlockEntity.java
  fusion/FusionCasingBlock.java  FusionConfig.java  FusionSetup.java  FusionContent.java          (T11)
  fusion/port/FusionPortBlockEntity.java  ManaPortBlockEntity.java  EnergyPortBlockEntity.java
  fusion/port/KineticPortBlock.java  KineticPortBlockEntity.java  ItemPortBlockEntity.java      (T13)
  fusion/FusionMenu.java  FusionWebActions.java                                                 (T14)
  fusion/upgrade/UltimateUpgrades.java                                                          (T15)
  compat/jei/SkyzerJeiPlugin.java  FusionRecipeCategory.java                                    (T15)
  relic/RelicType.java  RelicItem.java  RelicConfig.java  RelicEffects.java  RelicSetup.java  RelicContent.java (T16)
  client/guardian/GuardianRenderers.java  CompassProperties.java                               (T4, T7)
  client/fusion/FusionScreen.java  FusionClientRecipes.java  KineticPortRenderer.java           (T13, T14, T15)
  gametest/GuardianGameTests.java  FusionGameTests.java  RelicGameTests.java
src/main/resources/
  assets/skyzer_beyond/{geo,animations,textures}/entity/guardian_*.{geo.json,animation.json,png}
  assets/skyzer_beyond/html/fusion/{index.html,fusion.css,fusion.js}
  data/skyzer_beyond/recipes/fusion/*.json  data/skyzer_beyond/loot_tables/entities/guardian_*.json
  (tags de structure guardian_complexes*.json : fournis par M13, consommés)
  data/skyzer_beyond/curios/slots/relic.json  data/skyzer_beyond/curios/entities/relic.json
  data/curios/tags/items/relic.json  data/forge/tags/entity_types/bosses.json
src/test/java/fr/eriniumgroup/skyzer/  world/guardian/*Test.java  fusion/*Test.java  relic/*Test.java
```

---

### Task 1: Logique pure du combat (échelle, phases, cadence, participation)

**Files:**
- **Ne pas créer** `world/entity/ai/TickThrottle.java` : fourni par M12bis (Tâche 16, propriétaire unique), consommé ici.
- Create: `src/main/java/fr/eriniumgroup/skyzer/world/guardian/{ScalingRule,GuardianPhases,AbilityClock,Participation}.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/guardian/{ScalingRuleTest,GuardianPhasesTest,AbilityClockTest,ParticipationTest}.java`

**Interfaces:**
- Consumes: rien (Java pur, aucune classe Minecraft). `TickThrottle` (M12bis : `TickThrottle(int intervalTicks)`, `boolean ready(long gameTime)`, `void reset()`) est utilisé par les tâches suivantes.
- Produces:
  - `record ScalingRule(double hpPerExtraPlayer, double damagePerExtraPlayer, int maxPlayers)` ; `double hpMultiplier(int players)` = `1 + hpPerExtraPlayer × (clamp(players,1,maxPlayers) − 1)` ; `double damageMultiplier(int players)` idem.
  - `GuardianPhases.phaseFor(float hpFraction, float[] thresholdsDescending)` → `int` (0 = première phase ; une phase de plus par seuil franchi, seuil atteint inclus).
  - `AbilityClock(int cooldownTicks)` ; `boolean tryUse(long gameTime, double cooldownFactor)` ; `long nextUse()`.
  - `Participation` : `void recordDamage(UUID player, double effectiveDamage)` ; `Set<UUID> participants(double effectiveMaxHealth, double minShare)` ; `double damageOf(UUID)`.

- [ ] **Step 1: Écrire les tests qui échouent**

```java
// ScalingRuleTest
@Test void unJoueurMultiplicateurUn() { var r = new ScalingRule(0.6, 0.2, 8);
  assertEquals(1.0, r.hpMultiplier(1), 1e-9); assertEquals(1.0, r.damageMultiplier(1), 1e-9); }
@Test void quatreJoueurs() { var r = new ScalingRule(0.6, 0.2, 8);
  assertEquals(2.8, r.hpMultiplier(4), 1e-9); assertEquals(1.6, r.damageMultiplier(4), 1e-9); }
@Test void plafonneAMaxPlayers() { var r = new ScalingRule(0.6, 0.2, 8);
  assertEquals(r.hpMultiplier(8), r.hpMultiplier(20), 1e-9); }
@Test void zeroJoueurCommeUn() { assertEquals(1.0, new ScalingRule(0.6, 0.2, 8).hpMultiplier(0), 1e-9); }
// GuardianPhasesTest
@Test void seuilsSeve() { float[] t = {0.5f};
  assertEquals(0, GuardianPhases.phaseFor(1.0f, t)); assertEquals(0, GuardianPhases.phaseFor(0.51f, t));
  assertEquals(1, GuardianPhases.phaseFor(0.5f, t)); assertEquals(1, GuardianPhases.phaseFor(0.0f, t)); }
@Test void seuilsEngrenage() { float[] t = {0.66f, 0.33f};
  assertEquals(0, GuardianPhases.phaseFor(0.9f, t)); assertEquals(1, GuardianPhases.phaseFor(0.5f, t));
  assertEquals(2, GuardianPhases.phaseFor(0.33f, t)); }
// AbilityClockTest
@Test void recharge() { var c = new AbilityClock(160);
  assertTrue(c.tryUse(1000, 1.0)); assertFalse(c.tryUse(1159, 1.0)); assertTrue(c.tryUse(1160, 1.0)); }
@Test void facteurDeSurchauffe() { var c = new AbilityClock(100); c.tryUse(0, 0.7);
  assertFalse(c.tryUse(69, 0.7)); assertTrue(c.tryUse(70, 0.7)); }
// ParticipationTest (vie effective 1000, seuil 0.02 → 20)
@Test void tiersSousLeSeuilNEstPasParticipant() { var p = new Participation();
  p.recordDamage(A, 600); p.recordDamage(B, 380); p.recordDamage(C, 19.9);
  assertEquals(Set.of(A, B), p.participants(1000, 0.02)); }
@Test void degatsCumules() { var p = new Participation(); p.recordDamage(A, 10); p.recordDamage(A, 10);
  assertEquals(Set.of(A), p.participants(1000, 0.02)); }
```

- [ ] **Step 2: Lancer et constater l'échec** — Run: `./gradlew test --tests 'fr.eriniumgroup.skyzer.world.*'` ; Expected: FAIL (classes absentes).
- [ ] **Step 3: Implémenter les quatre classes** avec les signatures ci-dessus. `AbilityClock.tryUse` : prêt si `gameTime >= nextUse` ; alors `nextUse = gameTime + round(cooldownTicks × cooldownFactor)`. `Participation` : `HashMap<UUID, Double>`, ignore les montants ≤ 0.
- [ ] **Step 4: Relancer** — même commande ; Expected: PASS.
- [ ] **Step 5: Commit** — `git add` des fichiers ci-dessus ; `git commit -m "M15 : logique pure des combats (échelle, phases, cadence, participation)"`.

---

### Task 2: Contrat `GuardianFight` (barre de boss, échelle appliquée, butin par participant)

**Files:**
- Create: `src/main/java/fr/eriniumgroup/skyzer/world/guardian/{GuardianFight,FightSettings,LootDelivery,GuardianFightHooks,GuardianConfig,GuardianSetup}.java`
- Modify: `src/main/java/fr/eriniumgroup/skyzer/core/config/SkyzerServerConfig.java` (appel `GuardianConfig.define(b)`), `src/main/java/fr/eriniumgroup/skyzer/SkyzerBeyond.java` (`GuardianSetup.init(modBus)`), `src/main/resources/assets/skyzer_beyond/lang/{en_us,fr_fr}.json`
- Test: `src/main/java/fr/eriniumgroup/skyzer/gametest/GuardianGameTests.java`

**Interfaces:**
- Consumes: T1 ; `MailService.get(server).deliver(UUID, Mail)`, `Mail(UUID id, long createdAt, MailKind kind, String senderName, Component subject, String body, List<ItemStack> items, long cents)`, `MailKind.REWARD` ; `Guard.realPlayer(Player)` ; `Texts.tr`.
- Produces (contrat repris par M14 et M17 — ne pas changer sans mettre à jour ARCHITECTURE et ces plans) :
  - `record FightSettings(Component title, BossEvent.BossBarColor color, double radius, ScalingRule scaling, double minDamageShare, @Nullable ResourceLocation lootTable, BiFunction<ServerPlayer, RandomSource, List<ItemStack>> extraLoot)`.
  - `GuardianFight(LivingEntity boss, FightSettings settings)` ;
    - `void tick(ServerLevel level, BlockPos center)` — à appeler tous les 20 ticks : compte les joueurs réels (non spectateurs, non créatifs) dans `radius` autour de `center`, met à jour `players()`, la barre (ajoute les joueurs à `radius + 16`, retire les autres), la progression `boss.getHealth() / boss.getMaxHealth()` ;
    - `float adjustIncomingDamage(DamageSource source, float amount)` → `amount / hpMultiplier(players)` et enregistre la part du joueur responsable (`Participation.recordDamage` en dégâts effectifs = `amount`) ;
    - `float adjustOutgoingDamage(float amount)` → `amount × damageMultiplier(players)` ;
    - `int players()` ; `Set<UUID> participants()` (seuil appliqué sur la vie effective `maxHealth × hpMultiplier(pic de joueurs)`) ;
    - `List<UUID> finish(ServerLevel level)` — à la mort : pour chaque participant, tire `lootTable` (si non nul) avec `LootParams` (`THIS_ENTITY` = boss, `ORIGIN`, `DAMAGE_SOURCE` = dernière source, `KILLER_ENTITY`/`LAST_DAMAGE_PLAYER` = le participant s'il est en ligne) + `extraLoot`, puis `LootDelivery.give` ; retire la barre ; rend les participants récompensés ;
    - `void discard()` — retire la barre, aucun butin.
  - `LootDelivery.give(MinecraftServer server, UUID player, List<ItemStack> items, Component subject)` : joueur en ligne → `economy.reward.ItemDelivery.giveOrMail(p, items, MailKind.REWARD, subject, "guardian")` (M2, propriétaire de la livraison inventaire puis courrier) ; hors ligne → tout en un courrier `MailKind.REWARD` (`MailService.deliver`). Expéditeur `Texts.tr("guardian.mail.sender")`.
  - `static @Nullable GuardianFight GuardianFight.of(Entity e)` : combats actifs indexés par l'UUID du boss (inscrit au constructeur, retiré par `finish`/`discard`) — n'importe quelle `LivingEntity` peut porter un combat (Gardien, mini-boss de M14, boss de M17, zombie d'un GameTest).
  - `GuardianFightHooks` (bus Forge) : `LivingHurtEvent` priorité `HIGH` → si `GuardianFight.of(blessé)` existe, `setAmount(fight.adjustIncomingDamage(...))` ; si `GuardianFight.of(source.getEntity())` existe, `setAmount(fight.adjustOutgoingDamage(...))` ; `LivingDeathEvent` d'un boss sans propriétaire de combat (mini-boss) : rien ici, le porteur appelle `finish`.
  - Attribution d'un dégât : `source.getEntity()` ; si c'est un `TamableAnimal` apprivoisé → son propriétaire ; si c'est un `Projectile` → `getOwner()` ; ne compte que les `ServerPlayer` réels.
  - `GuardianConfig` (section `guardian`) : `enabled` (true), `minDamageShare` (0.02, 0.0–0.5), `hpPerExtraPlayer` (0.6, 0–2), `damagePerExtraPlayer` (0.2, 0–1), `maxScalePlayers` (8, 1–32), puis par Gardien (T4/T5) ses propres valeurs.

- [ ] **Step 1: GameTests qui échouent** (gabarit vide fourni par M0a ; joueurs simulés : `gametest.TestPlayers.join(GameTestHelper, String)` de M0a). Boss de test : un `Zombie` auquel on associe un `GuardianFight` (`new GuardianFight(zombie, settings)`).
  - `deuxJoueursChacunSonButin` : `FightSettings` avec `extraLoot = (p, r) -> List.of(new ItemStack(Items.DIAMOND))`, A et B infligent chacun 30 % → `finish` rend `[A, B]`, chacun a 1 diamant dans l'inventaire.
  - `voleurDeDernierCoupSansButin` : A inflige 95 %, C 1 % puis le coup fatal → seul A reçoit le diamant.
  - `participantDeconnecteRecoitSonButinAuCourrier` : B participe puis est retiré du serveur avant `finish` → `MailService.get(server).inbox(B)` contient 1 courrier `REWARD` avec le diamant.
  - `echelleAppliqueeADeuxJoueurs` : 2 joueurs dans le rayon, `tick` puis un coup de 10 → le boss perd `10 / 1.6` PV (règle 0.6/0.2).
  - `inventairePleinVaAuCourrier` : inventaire de A rempli de pierre → le diamant arrive au courrier.
- [ ] **Step 2: Lancer** — `./gradlew runGameTestServer` (verrou, `docs/LANCER.md`) ; Expected: les 5 tests échouent (classes absentes → compilation : d'abord écrire des squelettes vides pour compiler, les tests doivent échouer sur leurs assertions).
- [ ] **Step 3: Implémenter** les classes aux signatures ci-dessus ; `ServerBossEvent(title, color, BossBarOverlay.NOTCHED_10)` (constructeur lu par javap).
- [ ] **Step 4: Relancer** ; Expected: `All N required tests passed` avec N incluant ces 5 tests.
- [ ] **Step 5: Commit** — `git commit -m "M15 : contrat GuardianFight (barre de boss, échelle, butin par participant)"`.

---

### Task 3: Visuels des Gardiens, des Cœurs et du cœur d'arène (Blockbench, validation bloquante)

**Files:**
- Create: `assets/skyzer_beyond/geo/entity/guardian_{seve,engrenage,etoiles}.geo.json`, `animations/entity/guardian_*.animation.json`, `textures/entity/guardian_*.png`, `geo/entity/star_bolt.geo.json` + texture ; textures d'objets `textures/item/{seve_heart,gear_heart,stellar_heart}.png` (les textures de `resonance_compass` appartiennent à M9) ; modèle + texture de bloc `arena_core` ; sources `.bbmodel` dans `assets_src/m15/` (non chargé par le jeu, commité)
- Create: `docs/apercus/m15-gardiens.md` (captures + liste à valider)

**Interfaces:**
- Produces: chemins GeckoLib vérifiés par javap sur `DefaultedGeoModel` : `geo/entity/<id>.geo.json`, `animations/entity/<id>.animation.json`, `textures/entity/<id>.png` ; animations nommées `idle`, `walk` (ou `fly` pour Étoiles), `attack`, `ability_1`, `ability_2`, `ability_3`, `phase_change`, `death` (contrôleurs de la Tâche 4).

- [ ] **Step 1: Lire les skills** `blockbench-mcp`, `blockbench-modeling`, `blockbench-texturing`, `blockbench-animation`, `blockbench-minecraft-java` (format « GeckoLib Animated Model »).
- [ ] **Step 2: Produire** à la DA (LORE_ET_DA §2) :
  - **Vélarbre, Gardien de la Sève** : colosse végétal de pierre skyzéenne envahie de racines, lueurs `#34d399`, ~3 blocs de haut ;
  - **Forgeaxe, Gardien de l'Engrenage** : automate massif bronze/or `#d97706`/`#fbbf24`, engrenages visibles qui tournent (os animé), ~3,5 blocs ;
  - **Astréon, Gardien des Étoiles** : entité volante de cristal violet `#a855f7` et halo cyan `#38bdf8`, anneau autour du torse, ~3 blocs ;
  - `star_bolt` (projectile), trois Cœurs (Sève vert, Engrenage ambre, stellaire violet-cyan, forme hexagonale avec point doré), `arena_core` (dalle hexagonale de pierre skyzéenne, filets dorés, gemme qui prend la couleur de l'Ordre — état `family`).
- [ ] **Step 3: Aperçu** — captures Blockbench de chaque modèle (face, profil, animation clé) dans `docs/apercus/m15-gardiens.md`.
- [ ] **Step 4: BLOQUANT — validation de Killian** : présenter l'aperçu, attendre son accord écrit ; appliquer ses retours ; ne rien intégrer avant.
- [ ] **Step 5: Commit** — `git commit -m "M15 : modèles, textures et animations des Gardiens, Cœurs, cœur d'arène (validés par Killian)"`.

---

### Task 4: Entités des trois Gardiens et Cœurs

**Files:**
- Create: `world/guardian/{GuardianEntity,SeveGuardian,GearGuardian,StarGuardian,StarBolt,HeartItem,GuardianContent}.java`, `client/guardian/GuardianRenderers.java`
- Create: `data/skyzer_beyond/loot_tables/entities/guardian_{seve,engrenage,etoiles}.json`, `data/forge/tags/entity_types/bosses.json` (`"replace": false`), lang
- Modify: `GuardianConfig.java` (valeurs par Gardien)
- Test: `gametest/GuardianGameTests.java`

**Interfaces:**
- Consumes: T1, T2 ; `world.entity.SkyzerGeoEntity` (M12bis Tâche 16 : `abstract class SkyzerGeoEntity extends PathfinderMob implements GeoEntity`, `createAttributes()` avec `ATTACK_DAMAGE` et `FOLLOW_RANGE` ; `GuardianEntity` l'étend) ; GeckoLib : `GeoEntity`, `GeckoLibUtil.createInstanceCache(this)`, `AnimationController(T, String, int, AnimationStateHandler)`, `RawAnimation.begin()`, `triggerableAnim(String, RawAnimation)`, `GeoEntityRenderer(Context, GeoModel)`, `DefaultedEntityGeoModel(ResourceLocation)` (tous lus par javap).
- Produces:
  - `abstract class GuardianEntity extends SkyzerGeoEntity` : `abstract SkyzerOrder order()` ; `abstract float[] phaseThresholds()` ; `int phase()` (synchronisé par `EntityDataAccessor<Integer>`) ; `void bindArena(BlockPos core)` ; `@Nullable BlockPos arena()` ; `void setDormant(boolean)` (`setNoAi`) ; `shouldBeSaved()` → `false` ; `shouldDropLoot()` → `false` (la table `entities/guardian_<ordre>` n'est tirée que par `GuardianFight.finish`, une fois par participant — sinon elle tomberait aussi au sol) ; `removeWhenFarAway` → `false` ; `checkDespawn` sans effet ; immunisé à la chute, au feu (Engrenage), à la suffocation.
  - Ids d'entité : `skyzer_beyond:guardian_seve`, `guardian_engrenage`, `guardian_etoiles`, `star_bolt` ; ajoutés à `forge:bosses` (vérifié : `data/forge/tags/entity_types/bosses.json` existe dans Forge 47).
  - Objets : `skyzer_beyond:seve_heart`, `gear_heart`, `stellar_heart` (`HeartItem(SkyzerOrder)`, rareté `EPIC`, pile de 16, résistant au feu) ; `HeartItem.of(SkyzerOrder)` → `Item`.

Valeurs (config `guardian.<ordre>.*`, [proposé]) :

| | `maxHealth` | `attackDamage` | `armor` | vitesse | seuils de phase | barre |
|---|---|---|---|---|---|---|
| Sève (Acte I) | 300 | 8 | 6 | 0.25 | `{0.5}` | `GREEN` |
| Engrenage (Acte II) | 500 | 12 | 12 | 0.22 | `{0.66, 0.33}` | `YELLOW` |
| Étoiles (Acte III) | 800 | 16 | 16 | vol 0.28 | `{0.6, 0.25}` | `PURPLE` |

Capacités (cadence par `AbilityClock`, jamais de recherche de chemin : déplacement par `getMoveControl().setWantedPosition` vers la cible, cible relue tous les 20 ticks via `TickThrottle`) :
- **Sève** — phase 0 : mêlée ; *Racines* toutes les 160 ticks : particules 20 ticks sous un joueur visé, puis 4 dégâts + Lenteur II 60 ticks aux joueurs à ≤ 3 blocs. Phase 1 (+) : *Pollen* toutes les 240 ticks : `AreaEffectCloud` Poison I, rayon 4, 120 ticks, sur un joueur au hasard.
- **Engrenage** — phase 0 : mêlée ; *Charge* toutes les 200 ticks : vecteur droit vers la cible à 0,9 bloc/tick pendant ≤ 30 ticks, 10 dégâts + recul 1.5 au contact, arrêt sur collision. Phase 1 (+) : *Onde de choc* toutes les 240 ticks : 8 dégâts et poussée verticale 0.6 aux joueurs à ≤ 7 blocs. Phase 2 (+) : *Surchauffe* : armure +8 (modificateur fixe), cadences × 0.7.
- **Étoiles** — vole à 4 blocs du sol (pas de gravité, `NoGravity`). Phase 0 : *Trait stellaire* (`StarBolt`, 8 dégâts) toutes les 60 ticks. Phase 1 (+) : *Pluie d'étoiles* toutes les 300 ticks : 5 points marqués 30 ticks puis 12 dégâts à ≤ 2 blocs ; *Saut* toutes les 400 ticks vers un point aléatoire de l'arène. Phase 2 (+) : *Gravité inversée* toutes les 400 ticks : Lévitation II 40 ticks à tous les joueurs de l'arène.
- Changement de phase : animation `phase_change` déclenchée (`triggerAnim`), message `skyzer_beyond.guardian.phase` aux joueurs de la barre.

- [ ] **Step 1: GameTests qui échouent** :
  - `phasesSuiventLaVie` : Gardien de l'Engrenage invoqué, `setHealth(0.5 × max)` → `phase() == 1` après 1 tick ; `0.3 × max` → `2`.
  - `gardienDormantNeBougePas` : `setDormant(true)`, joueur à 4 blocs pendant 100 ticks → position inchangée (± 0,01) et aucun dégât reçu par le joueur.
  - `gardienNonSauvegarde` : `shouldBeSaved()` est faux.
  - `pasDeButinAuSol` : Gardien tué hors combat (`/kill`) → aucune `ItemEntity` dans un rayon de 8 blocs.
  - `coeursDansForgeBosses` : les trois types sont dans `Tags.EntityTypes.BOSSES`.
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter** entités, attributs (`EntityAttributeCreationEvent.put`), objets, tables de loot (Sève : 2-5 `minecraft:emerald`, matériaux M13 selon les ids lus dans `SkyzerMaterials` ; Engrenage : 4-8 `create:brass_ingot` ; Étoiles : 1-3 Fusionite brute de M13), rendus `GeoEntityRenderer` + `DefaultedEntityGeoModel(SkyzerBeyond.id("guardian_seve"))` enregistrés par `EntityRenderersEvent.RegisterRenderers` dans `client.guardian`, clés `entity.skyzer_beyond.guardian_*` (fr : « Vélarbre, Gardien de la Sève », « Forgeaxe, Gardien de l'Engrenage », « Astréon, Gardien des Étoiles »), `item.skyzer_beyond.*_heart` (« Cœur de Sève », « Cœur d'Engrenage », « Cœur stellaire »).
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : entités des trois Gardiens, capacités par phases, Cœurs"`.

---

### Task 5: Arène — bloc `arena_core`, registre, activation, inactivité, réarmement

**Files:**
- Create: `world/guardian/arena/{ArenaCoreBlock,ArenaCoreBlockEntity,ArenaRegistry,ArenaState}.java`
- Modify: `GuardianContent.java`, `GuardianConfig.java`, lang, blockstate/modèle `arena_core`
- Test: `gametest/GuardianGameTests.java`

**Interfaces:**
- Consumes: T2, T4 ; `ProtectedBlock` (M0a : dureté -1, explosions) ; `SkyzerData.get(server, "arenas", ArenaRegistry::load, ArenaRegistry::new)`.
- Produces:
  - `enum ArenaState { READY, ACTIVE, COOLDOWN }`.
  - `enum ArenaFamily implements StringRepresentable { SEVE, ENGRENAGE, ETOILES }` (`getSerializedName` = `seve|engrenage|etoiles`, `SkyzerOrder order()`) — `SkyzerOrder` de M0a n'est pas forcément `StringRepresentable`.
  - `ArenaCoreBlock extends ProtectedBlock` avec propriété `EnumProperty<ArenaFamily> FAMILY` (`family`) ; `staffOnly()` → vrai (point d'extension de `ProtectedBlock`, M0a) : pose et démontage réservés au staff.
  - `ArenaRegistry` (`SavedData` `skyzer_beyond_arenas`, `setDirty()` à chaque mutation) : `record ArenaInfo(ResourceKey<Level> dim, BlockPos pos, SkyzerOrder order, ArenaState state, long cooldownUntil)` ; `void register(ArenaInfo)` ; `Optional<ArenaInfo> get(ResourceKey<Level>, BlockPos)` ; `List<ArenaInfo> all()` ; `void setState(ResourceKey<Level>, BlockPos, ArenaState, long cooldownUntil)` ; victoires : `void recordVictory(SkyzerOrder, UUID, String name, long epochMillis)` (garde la **première** victoire de chaque joueur, ordre chronologique) ; `List<Victory> firstVictories(SkyzerOrder)` ; `boolean everDefeated(SkyzerOrder)`.
  - `ArenaCoreBlockEntity` (ticker serveur, travail tous les 20 ticks via `TickThrottle(20)`) :
    - `onLoad` → `register` si absent ; si l'état lu est `ACTIVE` (serveur redémarré en plein combat) → `READY` ;
    - `READY` + ≥ 1 joueur réel non spectateur à ≤ `arenaRadius` (24) → invoque le Gardien à `pos.above(2)` (Étoiles : `above(5)`), `bindArena`, crée son `GuardianFight`, état `ACTIVE`, son `skyzer_beyond.guardian.awaken` ;
    - `ACTIVE` : `fight.tick(level, pos)` ; si 0 joueur dans l'arène → `setDormant(true)` ; au-delà de `resetAfterEmptyTicks` (1 200) sans joueur → `fight.discard()`, Gardien retiré, état `READY` (vie pleine au prochain réveil) ; un joueur revient avant → `setDormant(false)` ;
    - mort du Gardien (`LivingDeathEvent` côté entité → notifie le cœur) → `fight.finish`, `recordVictory` pour chaque participant, état `COOLDOWN` jusqu'à `gameTime + rearmDelayTicks` (36 000) ;
    - `COOLDOWN` et délai écoulé → `READY` ; particules d'attente (couleur de l'Ordre) seulement si un joueur est à ≤ 32 blocs.
  - Config `guardian.arenaRadius` (24, 8–64), `guardian.resetAfterEmptyTicks` (1 200), `guardian.rearmDelayTicks` (36 000, 0–1 728 000).

- [ ] **Step 1: GameTests qui échouent** :
  - `joueurReveilleLeGardien` : cœur `seve` posé, joueur simulé à 6 blocs → au tick 40, un `guardian_seve` existe et l'état est `ACTIVE`.
  - `sansJoueurLeGardienDortPuisSeRetire` : réveil puis joueur retiré → `isNoAi()` vrai au plus tard 40 ticks après ; après 1 200 ticks (config de test 100) le Gardien a disparu et l'état est `READY`.
  - `victoireArmeLeDelai` : Gardien tué par le joueur (dégâts suffisants) → état `COOLDOWN`, `firstVictories(SEVE)` contient le joueur ; après `rearmDelayTicks` (config de test 200) → `READY`.
  - `arenaActiveRevientPreteApresRechargement` : `ArenaRegistry` avec une arène `ACTIVE`, `onLoad` du cœur → `READY` ; aucun Gardien en double.
  - `explosionNeCassePasLeCoeur` : TNT à 2 blocs → le bloc reste.
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter** ; textes `skyzer_beyond.guardian.awaken`, `.defeated` (« %s a été vaincu »), `.rearmed`.
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : arènes des Gardiens (réveil, inactivité, réarmement, registre)"`.

---

### Task 6: L'arène au cœur du grand complexe de chaque famille (M13)

**Files:**
- Create: `world/guardian/arena/ArenaCoreMarker.java` (poignée du marqueur `arena_core`)
- **Ne pas créer** les tags de structure `guardian_complexes*` ni modifier les `.schem` : ils appartiennent à **M13** (Tâches 6 et 9), qui place déjà dans chaque `complex_1` un marqueur `SkyzerMarqueurs` de type `arena_core` `{family}` (avec une lodestone à cette case).
- Test: `gametest/GuardianGameTests.java`

**Interfaces:**
- Consumes: M13 (tags `skyzer_beyond:guardian_complexes[/seve|/engrenage|/etoiles]`, marqueur `arena_core` `{family: "seve"|"engrenage"|"etoiles"}` des `.schem` `complex_1`) ; M12bis (`SchemMarkers.register(String type, SchemMarkerHandler h)`, `interface SchemMarkerHandler { void apply(WorldGenLevel level, BlockPos worldPos, Rotation rotation, CompoundTag data, RandomSource random); }`, `SchemReader.read`, `SchemPlacer.place`).
- Produces: `SchemMarkers.register("arena_core", new ArenaCoreMarker())` — enregistrement **global**, une fois, dans l'écouteur `FMLCommonSetupEvent` de `GuardianSetup` (`event.enqueueWork(...)`), **pas** par `PlaceSettings.markers` d'une pose particulière : la génération du monde (`SchemPiece.postProcess` de M12bis) ne consulte que le registre global. Pose `skyzer_beyond:arena_core[family=<data.family>]` à `worldPos` (remplace la lodestone) ; `family` inconnue → avertissement unique, lodestone laissée. Chaque grand complexe posé — par `SchemPlacer` **ou** par la génération du monde — contient alors exactement un `arena_core` de sa famille au centre de son arène.
- Consumes aussi : `PlaceCommand` vanilla (`/place structure <id> <pos>`, chemin de génération réel `Structure.generate` → `StructureStart.placeInChunk` → `SchemPiece.postProcess` ; vérifier par `javap` que le prédicat de biome de la commande accepte tout biome en 1.20.1).

- [ ] **Step 1: Vérifier l'entrée** : les trois `.schem` `complex_1` de M13 portent un marqueur `arena_core` (lecture de `SkyzerMarqueurs` par `SchemReader`). Absent → **STOP**, le signaler (correction côté M13, pas ici).
- [ ] **Step 2: GameTests qui échouent** :
  - `grandComplexeContientUnCoeurDArene` : pour chacune des trois familles, poser le `.schem` du grand complexe par `SchemPlacer` **sans** `PlaceSettings.markers` dans le gabarit, attendre `future()`, parcourir la boîte → exactement un `arena_core` de la bonne famille, aucune lodestone restante à cette case.
  - `complexeGenereParLeMondeContientUnCoeur` (chemin worldgen) : pour chacune des trois familles, exécuter `place structure skyzer_beyond:ruins/<famille>/complex <x> <y> <z>` dans le niveau de test, à une position éloignée du gabarit (chunks de la zone chargés par `level.getChunk` avant la commande) ; attendre 20 ticks ; retrouver le départ par `level.structureManager().getStructureWithPieceAt(pos, tag skyzer_beyond:guardian_complexes/<famille>)` → `isValid()` ; parcourir sa `getBoundingBox()` → exactement un bloc `skyzer_beyond:arena_core` avec `family=<famille>` ; nettoyer la zone (`fill … air`) en fin de test.
  - `marqueurEnregistreAuSetupCommun` : après le démarrage du serveur de test, `SchemMarkers` connaît le type `arena_core` (accesseur de M12bis `SchemMarkers.isRegistered(String)` s'il existe, sinon pose d'un `.schem` de test à un seul marqueur `arena_core` sans `PlaceSettings.markers` → bloc posé).
- [ ] **Step 3: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 4: Implémenter** `ArenaCoreMarker` et son enregistrement global dans `GuardianSetup` (écouteur `FMLCommonSetupEvent`).
- [ ] **Step 5: Relancer** ; Expected: PASS.
- [ ] **Step 6: Commit** — `git commit -m "M15 : cœur d'arène posé par le marqueur des grands complexes"`.

---

### Task 7: Boussole de résonance — localisateur d'arène (l'objet appartient à M9)

**Files:**
- Create: `world/guardian/compass/GuardianResonanceLocator.java` (implémente `codex.ResonanceLocator` de M9), `world/guardian/compass/StructureLocator.java`
- Create: collection de Codex `resonance` au format de M9 : `src/main/resources/defaults/skyzer_beyond/codex/resonance.json` + ligne `codex/resonance.json` dans `defaults/skyzer_beyond/index.txt`
- Test: `gametest/GuardianGameTests.java`
- **Ne pas créer** d'objet `resonance_compass`, de propriété client `angle` ni de textures de boussole : l'objet `skyzer_beyond:resonance_compass` (`codex.ResonanceCompassItem`, NBT `Target`/`Filter`, refroidissement, aiguille client, messages `skyzer_beyond.codex.compass.*`) appartient à **M9** (Tâche 6), seul enregistrement de cet id.

**Interfaces:**
- Consumes: M9 `codex.ResonanceLocator` (`Optional<GlobalPos> locate(ServerPlayer player, ItemStack compass, String filter)`, `default List<String> filters()`), `codex.ResonanceCompass.setLocator(ResonanceLocator)`, `ResonanceCompass.setLocatorForTest(@Nullable ResonanceLocator)`, `codex.ResonanceCompassItem.target(ItemStack)` ; `ServerLevel.findNearestMapStructure(TagKey<Structure>, BlockPos, int, boolean)` (javap) ; tags de structure `guardian_complexes[/seve|/engrenage|/etoiles]` (M13).
- Produces:
  - `GuardianResonanceLocator implements ResonanceLocator` : `filters()` → `List.of("all", "seve", "engrenage", "etoiles")` ; `locate(p, compass, filter)` cherche, dans la dimension du joueur, la structure la plus proche du tag `skyzer_beyond:guardian_complexes` (filtre `all`) ou du sous-tag `guardian_complexes/<filtre>` dans un rayon de `guardian.compassSearchRadiusChunks` (100) → `Optional.of(GlobalPos.of(p.level().dimension(), pos))`, sinon vide. La recherche passe par `interface StructureLocator { @Nullable BlockPos find(ServerLevel, TagKey<Structure>, BlockPos, int); }` (défaut : `ServerLevel::findNearestMapStructure`), remplaçable par les tests (`GuardianResonanceLocator.structureLocatorForTest`).
  - Installation : `ResonanceCompass.setLocator(new GuardianResonanceLocator())` à `FMLCommonSetupEvent` (depuis `GuardianSetup`).
  - Clés de langue des filtres (format de M9) : `skyzer_beyond.codex.compass.filter.{all,seve,engrenage,etoiles}` (FR/EN).
  - Codex : collection `resonance` de 3 fragments (index 0 = seve, 1 = engrenage, 2 = etoiles), distribuée dans les coffres des Ruines de M13 : dans le fichier d'exemple de M9 `src/main/resources/defaults/skyzer_beyond/codex_loot.json`, ajouter `"resonance": 1` aux `collections` de la règle par défaut (`skyzer_beyond:chests/**`) **et** de la règle `skyzer_beyond:chests/ruins/*/complex` ajoutée par M13 (M9 applique la **première** règle qui correspond) ; **les quatre familles de récompense exigées par M9** : `lore_pages` (1 page de démonstration), `title` `chercheur_de_resonance` (entrée ajoutée au fichier d'exemple `defaults/skyzer_beyond/titles/titles.json` de M8), `plan` `{ "item": "skyzer_beyond:resonance_compass", "count": 1 }`, `eclats` 2000 et `xp` 50. Textes de lore : **chantier de contenu de Killian** ; fournir un texte de démonstration d'une phrase par fragment.
- [ ] **Step 1: GameTest qui échoue** `boussoleEcritLaCibleTrouvee` : `structureLocatorForTest` qui rend `(100, 64, -200)` — une structure posée à la main n'est pas trouvée par `findNearestMapStructure`, qui suit la grille de placement → `locate(p, stack, "all")` = cette position dans la dimension du joueur, et `use` de l'objet de M9 → `ResonanceCompassItem.target(stack)` = cette position ; localisateur qui rend `null` → `Optional.empty()` (message `skyzer_beyond.codex.compass.silent` de M9). `collectionResonanceChargee` : `CodexCollections` contient `resonance` à 3 fragments, sans erreur de chargement. La vraie recherche est vérifiée en jeu (Tâche 18).
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter** localisateur, installation, collection.
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : Boussole de résonance et collection du Codex"`.

---

### Task 8: Panthéon, rumeur « Gardien invaincu », commandes staff

**Files:**
- Create: `world/guardian/{GuardianBoards,GuardianRumors,ApproxDirection,GuardianCommands}.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/world/guardian/ApproxDirectionTest.java`, `gametest/GuardianGameTests.java`

**Interfaces:**
- Consumes: `Leaderboards.register(String, LeaderboardProvider, ValueFormat)`, `LeaderboardProvider.top(MinecraftServer, int)`, `LeaderboardEntry(UUID, String, long)` ; `RumorSources.register(RumorSource)`, `RumorSource.rumors(ServerLevel spawnLevel, BlockPos boardPos, RandomSource)` → `List<Rumor>`, `Rumor(String sourceId, Component vague, @Nullable Component precise, long preciseCostCents)` (M12bis Tâche 23) ; `ArenaRegistry` ; `Perms.command`.
- Produces:
  - Classements `guardian_seve`, `guardian_engrenage`, `guardian_etoiles` : `Leaderboards.register("guardian_<ordre>", provider, Leaderboards.ValueFormat.DATE)` ; `top(n)` = `firstVictories(order)` dans l'ordre chronologique, `value` = epoch ms.
  - Rumeur : pour chaque Ordre sans victoire (`everDefeated == false`), texte `skyzer_beyond.guardian.rumor.undefeated` (« On murmure que %1$s n'a jamais été vaincu ; son repaire serait à environ %2$s blocs vers %3$s du spawn. ») ; repaire = arène connue la plus proche du point d'apparition du monde, sinon `findNearestMapStructure` depuis le spawn (une fois par renouvellement quotidien des rumeurs) ; jamais de coordonnées exactes.
  - `ApproxDirection` : `static String eightWind(double dx, double dz)` → clé `skyzer_beyond.direction.<n|ne|e|se|s|sw|w|nw>` ; `static long roundDistance(double d, int step)`. (propriétaire M15 ; M14 le consomme. M13 utilise `RumorText` de M12bis, distinct.)
  - Commandes : `SkzRoot.literal().then(Commands.literal("guardian").requires(Perms.command("skz.guardian", false))…)` dans le `RegisterCommandsEvent` de `GuardianCommands` (nœud `skyzer_beyond.command.skz.guardian`) : `list` (arènes connues : dimension, position, état, délai restant), `reset <x y z>` (retire le Gardien actif sans butin, état `READY`), `rearm <x y z>` (fin du délai).
- [ ] **Step 1: Tests qui échouent** — JUnit : `assertEquals("skyzer_beyond.direction.ne", eightWind(100, -100))` (nord = −z) ; `eightWind(0, 50)` → `…s` ; `roundDistance(1874, 250) == 2000` ; GameTest `pantheonListeLesPremiersVainqueurs` : deux victoires enregistrées (A puis B) → `top(10)` = `[A, B]`.
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : classements des Gardiens, rumeur, commandes staff"`.

---

### Task 9: Type de recette `skyzer_beyond:fusion`

**Files:**
- Create: `fusion/{FusionRecipe,FusionRecipeSerializer,CountedIngredient,FusionMatcher,FusionContent,FusionSetup,FusionConfig}.java`
- Modify: `SkyzerServerConfig.java`, `SkyzerBeyond.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/fusion/FusionMatcherTest.java`, `gametest/FusionGameTests.java`

**Interfaces:**
- Consumes: `ModRegistries.RECIPE_TYPES`, `ModRegistries.RECIPE_SERIALIZERS`.
- Produces:
  - `record CountedIngredient(Ingredient ingredient, int count)`.
  - `FusionRecipe implements Recipe<Container>` : `ResourceLocation id`, `List<CountedIngredient> inputs` (1 à 6), `boolean requiresHearts`, `int mana`, `int energy`, `int minRpm`, `int time`, `ItemStack result` ; `getType()` → `FusionContent.RECIPE_TYPE` (`skyzer_beyond:fusion`) ; `matches` = `FusionMatcher` sur les 6 cases d'entrée **et**, si `requiresHearts`, les 3 cases Cœur remplies par `seve_heart`, `gear_heart`, `stellar_heart` (cases 6, 7, 8 du conteneur).
  - JSON : `{"type":"skyzer_beyond:fusion","inputs":[{"ingredient":{…},"count":2}],"requires_hearts":false,"mana":20000,"energy":40000,"min_rpm":32,"time":200,"result":{"item":"…","count":1}}` ; bornes refusées au chargement (log, recette ignorée) : `inputs` 1–6, `count` 1–64, `mana`/`energy` 0–100 000 000, `min_rpm` 0–256, `time` 1–72 000.
  - `FusionMatcher.match(List<S> slots, ToIntFunction<S> count, List<Predicate<S>> required, int[] requiredCounts)` → `Optional<int[][]>` (pour chaque exigence, les quantités à prendre dans chaque case), Java pur, testable sans Minecraft ; une case ne sert pas deux exigences au-delà de son contenu.
- [ ] **Step 1: Tests qui échouent** — JUnit (cases = `String` répétées) : `["a×3","b×1"]` contre `a:2,b:1` → présent, prend 2 de la case 0 ; `["a×1","a×1"]` contre `a:2` → présent (deux cases) ; `["a×1"]` contre `a:2` → vide ; `["a×1","b×1"]` contre `a:1,a:1` → vide. GameTest `recetteDeDemoChargee` : `level.getRecipeManager().getAllRecipesFor(FusionContent.RECIPE_TYPE.get())` contient `skyzer_beyond:fusion/refined_fusionite`.
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter** (codec JSON via `JsonObject` comme les sérialiseurs vanilla ; réseau `fromNetwork`/`toNetwork`). Ajouter `data/skyzer_beyond/recipes/fusion/refined_fusionite.json` (contenu en Tâche 15) pour le test.
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : type de recette skyzer_beyond:fusion"`.

---

### Task 10: Processus de Fusion (pur)

**Files:**
- Create: `fusion/FusionProcess.java`
- Test: `src/test/java/fr/eriniumgroup/skyzer/fusion/FusionProcessTest.java`

**Interfaces:**
- Produces:
  - `record Requirement(long mana, long energy, int minRpm, int time)` (imbriqué) ;
  - `FusionProcess(Requirement r)` ; `long manaPerTick()` = `ceil(mana / time)` ; `long energyPerTick()` idem ;
  - `TickResult tick(long manaAvailable, long energyAvailable, float rpm, boolean overstressed, boolean outputHasRoom)` → `enum TickResult { PROGRESSED, STALLED_MANA, STALLED_ENERGY, STALLED_ROTATION, STALLED_OUTPUT, DONE }` ; les montants à consommer ce tick : `long manaToConsume()`, `long energyToConsume()` (0 si bloqué ; le dernier tick ne prend que le reste exact, total = `mana` et `energy` exactement) ;
  - `int progress()` ; `void restore(int progress)` (NBT).
- [ ] **Step 1: Tests qui échouent** :
  - `consommeExactementLeTotal` : `Requirement(1000, 3000, 32, 7)`, 7 ticks avec tout disponible → somme des `manaToConsume` = 1000, `energy` = 3000, 7ᵉ résultat `DONE`.
  - `pauseSansPerteQuandUneEntreeManque` : au 3ᵉ tick `manaAvailable = 0` → `STALLED_MANA`, `manaToConsume() == 0`, `progress()` inchangé ; reprise → finit en 8 appels au total.
  - `rotationInsuffisante` : `rpm = 16` pour `minRpm = 32` → `STALLED_ROTATION` ; `overstressed = true` → `STALLED_ROTATION`.
  - `sortiePleine` : dernier tick avec `outputHasRoom = false` → `STALLED_OUTPUT`, rien consommé.
- [ ] **Step 2: Lancer** `./gradlew test --tests 'fr.eriniumgroup.skyzer.fusion.FusionProcessTest'` ; Expected: FAIL.
- [ ] **Step 3: Implémenter.** Ordre des contrôles : sortie (au dernier tick seulement), rotation, mana, énergie.
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : processus pur du Noyau de Fusion"`.

---

### Task 11: Multibloc du Noyau de Fusion (structure, contrôleur, bordure)

**Files:**
- Create: `fusion/{FusionStructure,PartKind,FusionCoreBlock,FusionCoreBlockEntity,FusionCasingBlock}.java`
- Modify: `FusionContent.java`, `FusionConfig.java`, lang, blockstates
- Test: `src/test/java/fr/eriniumgroup/skyzer/fusion/FusionStructureTest.java`, `gametest/FusionGameTests.java`

**Interfaces:**
- Produces:
  - Blocs : `skyzer_beyond:fusion_core` (« Noyau de Fusion », contrôleur, `HorizontalDirectionalBlock`, propriété `formed`), `fusion_casing` (« Carcasse de Fusion »), `fusion_frame` (« Cadre de Fusion », translucide) ; ports en Tâche 13 (`fusion_mana_port`, `fusion_energy_port`, `fusion_kinetic_port`, `fusion_item_port`).
  - `enum PartKind { CORE, CASING, FRAME, MANA_PORT, ENERGY_PORT, KINETIC_PORT, ITEM_PORT, AIR, OTHER }`.
  - Gabarit (cube 3 × 3 × 3) : contrôleur au centre d'une face verticale, tourné vers l'extérieur ; centre du cube `AIR` ; 8 coins et 12 arêtes `CASING` ou `FRAME` ; les 5 autres centres de face : `CASING`, `FRAME` ou un port ; formé si ≥ 1 `MANA_PORT`, ≥ 1 `ENERGY_PORT`, ≥ 1 `KINETIC_PORT`, ≤ 2 `ITEM_PORT`.
  - `FusionStructure.validate(Function<BlockPos, PartKind> at, BlockPos core, Direction facing)` → `record Result(boolean formed, List<BlockPos> wrong, Set<PartKind> missing, List<BlockPos> ports)` (pur, testable avec une `Map`).
  - `FusionCoreBlockEntity` : revalide tous les 40 ticks (`TickThrottle`) et à `neighborChanged` ; met `formed` ; donne aux ports la position du contrôleur ; inventaires `ItemStackHandler` : entrées 6, Cœurs 3 (chaque case n'accepte que son Cœur), sorties 4 ; NBT `Progress`, `Recipe`.
- [ ] **Step 1: Tests qui échouent** — JUnit : gabarit complet → `formed` ; sans port d'énergie → `missing == {ENERGY_PORT}` ; un coin en pierre → `wrong` contient ce coin ; centre plein → `wrong` contient le centre ; 3 ports d'objets → non formé. GameTest `noyauSeForme` : poser le gabarit complet (ports de la Tâche 13 : les enregistrer dès cette tâche comme blocs simples, leurs block entities arrivent en Tâche 13) → `formed=true` en ≤ 40 ticks ; casser un coin → `formed=false`.
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : multibloc du Noyau de Fusion"`.

---

### Task 12: Visuels de la Fusion, des produits et des reliques (Blockbench, validation bloquante)

**Files:**
- Create: modèles et textures de bloc `fusion_core` (deux états `formed`), `fusion_casing`, `fusion_frame`, `fusion_mana_port`, `fusion_energy_port`, `fusion_kinetic_port` (bout d'arbre visible côté axe), `fusion_item_port` ; textures d'objets des produits (Tâche 15 : `fusion_alloy_ingot`, `stellar_alloy_ingot`, `fusion_engine`, `fusion_tank`, `fusion_plating`, 3 améliorations ultimes) et des 11 reliques (Tâche 16) ; icône d'emplacement `textures/slot/empty_relic_slot.png` ; sources dans `assets_src/m15/`
- Create: `docs/apercus/m15-fusion-reliques.md`

- [ ] **Step 1: Produire** à la DA : pierre skyzéenne sombre, filets dorés `#c9850a`, lueurs aux couleurs des entrées (mana Sève `#34d399`, FE Engrenage `#fbbf24`, rotation or `#d97706`) ; le contrôleur formé montre la chambre lumineuse au dégradé signature `#a855f7 → #38bdf8 → #fb923c` ; reliques en icônes 16×16 lisibles, hexagone et point doré récurrents.
- [ ] **Step 2: Aperçu** dans `docs/apercus/m15-fusion-reliques.md`.
- [ ] **Step 3: BLOQUANT — validation de Killian**, retours appliqués.
- [ ] **Step 4: Commit** — `git commit -m "M15 : visuels du Noyau de Fusion, des produits et des reliques (validés par Killian)"`.

---

### Task 13: Ports d'entrée — mana Botania, FE, rotation Create, objets

**Files:**
- Create: `fusion/port/{FusionPortBlockEntity,ManaPortBlockEntity,EnergyPortBlockEntity,KineticPortBlock,KineticPortBlockEntity,ItemPortBlockEntity}.java`, `client/fusion/KineticPortRenderer.java`
- Modify: `FusionContent.java`, `FusionConfig.java`, `FusionCoreBlockEntity.java` (lecture des ports, boucle de recette)
- Test: `gametest/FusionGameTests.java`

**Interfaces:**
- Consumes (lus par javap) : Botania `vazkii.botania.api.mana.ManaReceiver` (`getManaReceiverLevel()`, `getManaReceiverPos()`, `getCurrentMana()`, `isFull()`, `receiveMana(int)`, `canReceiveManaFromBursts()`), `BotaniaForgeCapabilities.MANA_RECEIVER` (Botania Forge trouve un récepteur par cette capability : `ForgeXplatImpl.findManaReceiver` → `CapabilityUtil.findCapability`) ; Forge `ForgeCapabilities.ENERGY`, `EnergyStorage(int capacity, int maxReceive, int maxExtract)`, `ForgeCapabilities.ITEM_HANDLER` ; Create `RotatedPillarKineticBlock(Properties)`, `IBE<T>` (`getBlockEntityClass()`, `getBlockEntityType()`), `KineticBlockEntity(BlockEntityType, BlockPos, BlockState)`, `getSpeed()`, `isOverStressed()`, `calculateStressApplied()`, `BlockStressValues.IMPACTS.register(Block, DoubleSupplier)`, `KineticBlockEntityRenderer` (client), `AllBlocks.SHAFT` (**vérifier par javap avant d'écrire** comment obtenir l'état de bloc d'un `BlockEntry` de Registrate embarqué : `AllBlocks.SHAFT.get().defaultBlockState()` attendu).
- Produces:
  - `ManaPortBlockEntity implements ManaReceiver`, exposé par `getCapability(BotaniaForgeCapabilities.MANA_RECEIVER, side)` ; réserve `fusion.manaCapacity` (1 000 000) ; `receiveMana` borne à la capacité ; `long takeMana(long)`.
  - `EnergyPortBlockEntity` : `EnergyStorage(fusion.energyCapacity = 2 000 000, fusion.energyMaxReceive = 20 000, 0)` ; `long takeEnergy(long)`.
  - `KineticPortBlock extends RotatedPillarKineticBlock implements IBE<KineticPortBlockEntity>` ; impact `fusion.kineticStressImpact` (16.0 su par tr/min) enregistré dans `FMLCommonSetupEvent.enqueueWork` ; `float rpm()` = `|getSpeed()|`, `boolean overstressed()`.
  - `ItemPortBlockEntity` : expose un `IItemHandler` du contrôleur — insertion seulement dans les entrées (jamais les Cœurs), extraction seulement depuis les sorties.
  - Contrôleur : chaque tick serveur, s'il est formé : recette = première `FusionRecipe` qui correspond (cache invalidé à chaque changement d'entrée) ; mana/énergie disponibles = somme des ports ; rpm = **minimum** des ports cinétiques ; `FusionProcess.tick(...)` ; à `DONE` : retire les entrées selon le plan du `FusionMatcher`, ajoute `result` aux sorties ; Cœurs jamais consommés.
  - Rendu client : `KineticPortRenderer extends KineticBlockEntityRenderer` qui rend l'arbre de Create (`getRenderedBlockState` → arbre orienté selon `AXIS`).
- [ ] **Step 1: GameTests qui échouent** :
  - `portDeManaRecoitParCapability` : `be.getCapability(BotaniaForgeCapabilities.MANA_RECEIVER).resolve().get().receiveMana(500)` → `getCurrentMana() == 500` ; `receiveMana(2_000_000)` → plafonné à 1 000 000 et `isFull()`.
  - `portDEnergieRecoitDesFE` : `receiveEnergy(50_000, false)` → 20 000 acceptés.
  - `portCinetiqueLitLaVitesse` : `create:creative_motor` (vitesse 64) contre le port → `rpm() == 64` après 20 ticks.
  - `recetteCompleteAvecLesTroisEntrees` : Noyau formé, 1 Fusionite brute en entrée, mana 5 000 + FE 10 000 injectés, moteur 64 tr/min → au tick `time + 20`, 1 Fusionite raffinée en sortie, mana et FE diminués exactement de 5 000 et 10 000.
  - `sansRotationRienNeSort` : même chose sans moteur → aucune sortie, entrées intactes.
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : ports de mana Botania, FE, rotation Create et objets du Noyau"`.

---

### Task 14: Écran MCEF hybride du Noyau de Fusion

**Files:**
- Create: `fusion/{FusionMenu,FusionWebActions}.java`, `client/fusion/FusionScreen.java`, `assets/skyzer_beyond/html/fusion/{index.html,fusion.css,fusion.js}`
- Modify: `FusionContent.java` (`MenuType` par `IForgeMenuType.create`), `FusionSetup.java` (`WebScreens.declare("fusion", "skyzer_beyond.fusion.screen.", "skyzer_beyond.fusion.part.")`), `FusionCoreBlock.java` (`use` → `WebNet.openMenu(...)`), lang
- Test: `gametest/FusionGameTests.java` ; vérification en jeu (Tâche 18)

**Interfaces:**
- Consumes: M0b `WebScreens.declare(String id, String... i18nPrefixes)`, `WebScreens.i18nPrefixes(String)`, `WebNet.openMenu(...)` (signature exacte lue dans `web/WebNet.java`), `WebNet.push(ServerPlayer, String, JsonObject)`, `WebNet.close`, `WebActionRouter.register(String screen, String action, (ServerPlayer p, JsonObject payload) -> …)`, `WebSessions.current(p)` / `WebSessions.pos(p)`, `web.HybridMenu { String webScreen(); int panelWidth(); int panelHeight(); List<WebSlotZone> zones(); }`, `record WebSlotZone(String id, int x, int y, int columns, int rows)`, `WebJson.item(ItemStack)`, `WebJson.text(Component)`, client `HybridWebScreen<M extends AbstractContainerMenu & HybridMenu>`, `client.web.WebScreenRegistry.register(screen, factory)`, `WebI18n`, kit `html/kit/`.
- Produces:
  - Écran `"fusion"` déclaré par `WebScreens.declare("fusion", "skyzer_beyond.fusion.screen.", "skyzer_beyond.fusion.part.")` dans `FusionSetup` : `WebI18n.select("fusion")` envoie alors `skyzer_beyond.web.kit.*`, `skyzer_beyond.web.fusion.*` et ces deux préfixes (`fusion.part.*` = noms des `PartKind` listés dans `missing`). `FusionMenu extends AbstractContainerMenu implements HybridMenu` : `webScreen()` = `"fusion"` ; 6 entrées, 3 Cœurs, 4 sorties (prise seulement), inventaire du joueur ; Maj+clic vers les entrées / Cœurs selon l'objet ; `zones()` = `WebSlotZone("inputs", …, 3, 2)`, `("hearts", …, 3, 1)`, `("outputs", …, 2, 2)`, `("player", …, 9, 4)` (positions alignées sur la page). Client : `WebScreenRegistry.register("fusion", …)` → `FusionScreen extends HybridWebScreen<FusionMenu>`.
  - État poussé toutes les 10 ticks tant que le menu est ouvert (`WebNet.push(player, "fusion", state)`) : `formed`, `missing` (liste de clés de `PartKind`), `wrong` (positions), `mana`/`manaCapacity`, `energy`/`energyCapacity`, `rpm`, `minRpm`, `progress`/`time`, `status` (nom de `TickResult`), `recipe` (id + `WebJson.item(result)`), `paused` ; textes calculés côté serveur par `WebJson.text(Component)`. État ≤ 262 144 caractères.
  - Action `toggle_pause` (`WebActionRouter.register("fusion", "toggle_pause", …)`) acceptée seulement si `WebSessions.current(p)` est `fusion` pour ce joueur, `WebSessions.pos(p)` est ce Noyau et `Guard.near(p, level.dimension(), corePos, 8.0)` ; rien d'autre ne vient du client.
  - Page : en-tête Cinzel « NOYAU DE FUSION » + filet doré ; trois jauges (mana vert, FE ambre, rotation or) ; barre de progression au dégradé signature ; liste des blocs manquants si non formé ; textes par `WebI18n` (clés `skyzer_beyond.fusion.screen.*` et `skyzer_beyond.fusion.part.*`, toutes présentes dans `en_us.json` et `fr_fr.json`).
- [ ] **Step 0: Test de couverture i18n** : `WebResourcesTest` (M0b) couvre la page `html/fusion/` — toute clé `data-i18n` ou `t('…')` de `index.html`/`fusion.js` commence par un préfixe envoyé à l'écran `fusion` et existe en `en_us` et `fr_fr` ; il doit échouer tant que la page ou les clés manquent, puis passer (`./gradlew test`).
- [ ] **Step 1: GameTest qui échoue** `actionLointaineRefusee` : `toggle_pause` d'un joueur à 20 blocs → `paused` inchangé ; à 3 blocs avec la session `fusion` ouverte sur ce Noyau → basculé ; même joueur sans session ouverte → inchangé.
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter** menu, actions, page, écran client.
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : écran MCEF hybride du Noyau de Fusion"`.

---

### Task 15: Recettes de démonstration, produits, améliorations ultimes, catégorie JEI

**Files:**
- Create: `data/skyzer_beyond/recipes/fusion/*.json` (tableau), `data/skyzer_beyond/recipes/*.json` (atelier : blocs du Noyau), objets produits dans `FusionContent`, `fusion/upgrade/UltimateUpgrades.java`, `compat/jei/{SkyzerJeiPlugin,FusionRecipeCategory}.java`, `client/fusion/FusionClientRecipes.java`
- Test: `gametest/FusionGameTests.java`

**Interfaces:**
- Consumes: ids de M13 lus dans `SkyzerMaterials` (Fusionite brute, Fusionite raffinée, Sève cristallisée) — les recettes utilisent ses tags `forge:raw_materials/…`, `forge:gems/…` ; Botania `botania:manasteel_ingot`, `botania:terrasteel_ingot`, `botania:mana_diamond` ; Create `create:brass_ingot`, `create:precision_mechanism` ; Ad Astra `ad_astra:calorite_ingot`, `ad_astra:ostrum_engine`, `ad_astra:calorite_tank` (ids lus dans `.pourclaude/dumpcontent`) ; M5 point d'extension des améliorations ; JEI : `@JeiPlugin`, `IModPlugin.getPluginUid/registerCategories/registerRecipes/registerRecipeCatalysts`, `IRecipeCategory` (`getRecipeType`, `getTitle`, `getIcon`, `getWidth`, `getHeight`, `setRecipe`, `createRecipeExtras`), `IRecipeExtrasBuilder.addText`, `addAnimatedRecipeArrow`, `RecipeType.create(String, String, Class)`, `IRecipeCatalystRegistration.addRecipeCatalyst(ItemLike, RecipeType...)` (tous lus par javap sur JEI 15).
- Produces: objets `fusion_alloy_ingot` (« Alliage de fusion »), `stellar_alloy_ingot` (« Alliage stellaire »), `fusion_engine` (« Moteur de Fusion »), `fusion_tank` (« Réservoir de Fusion »), `fusion_plating` (« Blindage de Fusion »), `messenger_upgrade_speed_ultimate`, `messenger_upgrade_cargo_ultimate`, `messenger_upgrade_dimensional_ultimate` ; catégorie JEI `skyzer_beyond:fusion`.

Recettes de démonstration ([proposé], équilibrage = travail de Killian) :

| Fichier | Entrées | Cœurs | mana | FE | tr/min | ticks | Résultat |
|---|---|---|---|---|---|---|---|
| `refined_fusionite` | Fusionite brute ×1 | non | 5 000 | 10 000 | 16 | 100 | Fusionite raffinée ×1 |
| `fusion_alloy_ingot` | Fusionite raffinée ×2, manasteel ×1, laiton Create ×1 | non | 20 000 | 40 000 | 32 | 200 | Alliage de fusion ×1 |
| `stellar_alloy_ingot` | Alliage de fusion ×2, terrasteel ×1, calorite ×1 | **oui** | 100 000 | 200 000 | 128 | 400 | Alliage stellaire ×1 |
| `fusion_engine` | Alliage stellaire ×4, `ad_astra:ostrum_engine` ×1, mécanisme de précision ×2 | **oui** | 250 000 | 500 000 | 128 | 600 | Moteur de Fusion |
| `fusion_tank` | Alliage stellaire ×3, `ad_astra:calorite_tank` ×1 | **oui** | 150 000 | 300 000 | 96 | 400 | Réservoir de Fusion |
| `fusion_plating` | Alliage stellaire ×2, Alliage de fusion ×4 | **oui** | 100 000 | 200 000 | 96 | 300 | Blindage de Fusion ×2 |
| `messenger_upgrade_speed_ultimate` | Alliage stellaire ×2, amélioration Vitesse III de M5 ×1 | **oui** | 200 000 | 400 000 | 128 | 400 | amélioration ultime de vitesse |
| `messenger_upgrade_cargo_ultimate` | Alliage stellaire ×2, Soute III de M5 ×1 | **oui** | 200 000 | 400 000 | 128 | 400 | amélioration ultime de soute |
| `messenger_upgrade_dimensional_ultimate` | Alliage stellaire ×2, Saut dimensionnel de M5 ×1, diamant de mana ×1 | **oui** | 300 000 | 600 000 | 128 | 600 | saut dimensionnel ultime |
| `fusion_ring` | Alliage stellaire ×2, diamant de mana ×1 | **oui** | 300 000 | 600 000 | 128 | 600 | relique `fusion_ring` (Tâche 16) |

Améliorations ultimes — branchement **exact** sur le point d'extension de M5 (Tâche 3, `messenger.upgrade`) ; rien d'autre de M5 n'est modifié :
- `fusion/upgrade/UltimateUpgrades.register()` (appelé depuis `FusionSetup.init`) :
  - `MessengerUpgrades.register(FusionContent.MESSENGER_UPGRADE_SPEED_ULTIMATE, new UpgradeEffect(UpgradeKind.SPEED, 4, s -> s.speedMultipliers()[2] * 1.5))` ;
  - `MessengerUpgrades.register(FusionContent.MESSENGER_UPGRADE_CARGO_ULTIMATE, new UpgradeEffect(UpgradeKind.CARGO, 4, s -> s.cargoStacks()[2] + 9))` ;
  - `MessengerUpgrades.register(FusionContent.MESSENGER_UPGRADE_DIMENSIONAL_ULTIMATE, new UpgradeEffect(UpgradeKind.DIM_JUMP, 4, s -> 0))`.
  Signature : `MessengerUpgrades.register(Supplier<? extends Item>, UpgradeEffect)`, `record UpgradeEffect(UpgradeKind kind, int level, ToDoubleFunction<UpgradeSettings> amount)`, `enum UpgradeKind { SPEED, CARGO, SWARM, DIM_JUMP }`.
- Entrées des recettes (objets de M5) : `skyzer_beyond:messenger_speed_upgrade_3`, `skyzer_beyond:messenger_cargo_upgrade_3`, `skyzer_beyond:messenger_dimensional_jump_upgrade`.
- Le test du calcul est déjà dans M5 (`UpgradeMathTest.ultimesDeM15`) ; il doit passer avec ces enregistrements.

JEI : `SkyzerJeiPlugin` (`@JeiPlugin`, uid `skyzer_beyond:jei`) ; `FusionRecipeCategory` sans `draw` (aucune classe `net.minecraft.client` dans `compat.jei`, garde `IsolationTest`) : 6 cases d'entrée (2 × 3), 3 cases Cœur affichées si `requiresHearts`, 1 sortie, flèche animée (`time` ticks), textes `addText` : mana, FE, tr/min minimal, durée ; catalyseur `fusion_core`. Les recettes viennent de `client.fusion.FusionClientRecipes.all()` (lit le `RecipeManager` du niveau client) : `compat.jei` n'appelle qu'une classe du mod, pas `net.minecraft.client`.

- [ ] **Step 1: GameTests qui échouent** : `toutesLesRecettesDeDemoChargees` (les 10 ids ci-dessus présents) ; `recetteActeIIIExigeLesTroisCoeurs` : entrées de `fusion_ring` sans Cœurs → `matches` faux ; avec les trois → vrai.
- [ ] **Step 2: Lancer** (verrou) ; Expected: FAIL.
- [ ] **Step 3: Implémenter** objets, recettes, améliorations ultimes (`UltimateUpgrades`), JEI, recettes d'atelier des blocs du Noyau (Carcasse : 4 laiton + 4 pierre skyzéenne de M13 ou `minecraft:polished_deepslate` si M13 n'en a pas + 1 Sève cristallisée → 4 ; ports : Carcasse + `botania:mana_spreader` / `create:shaft` / `minecraft:redstone_block` / `minecraft:hopper` ; Noyau : Carcasse ×4 + diamant de mana + mécanisme de précision + Sève cristallisée).
- [ ] **Step 4: Relancer** ; Expected: PASS ; `./gradlew test` (IsolationTest) PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : recettes de Fusion, produits, améliorations ultimes, catégorie JEI"`.

---

### Task 16: Reliques (Curios)

**Files:**
- Create: `relic/{RelicType,RelicItem,RelicConfig,RelicEffects,RelicSetup,RelicContent}.java`
- Create: `data/skyzer_beyond/curios/slots/relic.json` (`{"size":3,"order":300,"icon":"skyzer_beyond:slot/empty_relic_slot","validators":["curios:tag"]}`), `data/skyzer_beyond/curios/entities/relic.json` (`{"entities":["minecraft:player"],"slots":["relic"]}`), `data/curios/tags/items/relic.json` (les 11 reliques)
- Modify: `SkyzerServerConfig.java`, `SkyzerBeyond.java`, lang (nom, infobulle d'effet avec la valeur de config, mention « désactivée »)
- Test: `src/test/java/fr/eriniumgroup/skyzer/relic/RelicMathTest.java`, `gametest/RelicGameTests.java`

**Interfaces:**
- Consumes (javap Curios 5.14.1) : `ICurioItem` (`curioTick(SlotContext, ItemStack)`, `canEquip(SlotContext, ItemStack)`, `getAttributeModifiers(SlotContext, UUID, ItemStack)`), attachement automatique de la capability aux objets qui implémentent `ICurioItem` (`CuriosEventHandler` : `instanceof ICurioItem` → `ItemizedCurioCapability`), `CuriosApi.getCuriosInventory(LivingEntity)` → `LazyOptional<ICuriosItemHandler>`, `ICuriosItemHandler.isEquipped(Item)`, `findCurios(Item)` ; format des fichiers `curios/slots` (`size`, `order`, `icon`, `validators`) et `curios/entities` (`entities`, `slots`) lu dans `CuriosSlotManager` / `CuriosEntityManager` ; Forge : `LivingHurtEvent`, `LivingFallEvent.setDamageMultiplier`, `PlayerEvent.BreakSpeed.setNewSpeed`, `PlayerXpEvent.PickupXp.getOrb`, `LivingBreatheEvent.setConsumeAirAmount`, `MobEffectEvent.Applicable`.
- Produces:
  - `enum RelicType` (id, source) ; `RelicItem(RelicType)` extends `Item implements ICurioItem` ; `static boolean RelicItem.active(LivingEntity, RelicType)` = config `relic.enabled` **et** `relic.<id>.enabled` **et** équipée.
  - `canEquip` faux si la même relique est déjà dans un autre emplacement `relic`.
  - Les attributs passent par `getAttributeModifiers` (UUID fourni par Curios), valeurs lues dans la config (rien si désactivée) ; les autres effets par `RelicEffects` (bus Forge).

Les 11 reliques ([proposé] ; chaque valeur est une config `relic.<id>.*` dont le **maximum de la plage** est le plafond PvP) :

| id | Nom (fr) | Effet | Défaut | Plage (plafond) | Source |
|---|---|---|---|---|---|
| `sap_talisman` | Talisman de la Sève | +`heal` PV toutes les 100 ticks si aucun dégât reçu depuis 160 ticks | 1.0 | 0–2 | Gardien I (T5) |
| `gear_bracer` | Brassard de l'Engrenage | vitesse de minage × (1 + `bonus`) | 0.2 | 0–0.5 | Gardien II |
| `broken_astrolabe` | Astrolabe brisé | dégâts de chute × `factor` | 0.5 | 0.25–1 | Gardien III |
| `echo_crown` | Couronne de l'Écho | +`health` PV max ; immunité Wither | 4 | 0–8 | boss final (M17) |
| `bramble_thorn` | Épine du Roncier | renvoie `share` des dégâts de mêlée reçus, au plus `max` par coup | 0.15 / 3 | 0–0.3 / 0–6 | mini-boss Roncier (M14) |
| `rogue_core` | Noyau dévoyé | +`resistance` résistance au recul | 0.3 | 0–0.5 | mini-boss Automate dévoyé (M14) |
| `herald_plume` | Plume du Héraut | vitesse +`bonus` (multiplicatif) | 0.1 | 0–0.2 | mini-boss Héraut (M14) |
| `seve_lens` | Lentille de Sève | Vision nocturne (rafraîchie à 260 ticks, sans particules) | — | — | Codex |
| `breath_pearl` | Perle d'apnée | air consommé × `factor` (arrondi bas, 1 sur 2 ticks) | 0.5 | 0.25–1 | Codex ; Fusion (M17 T18, `fusion/breath_pearl.json`) |
| `wanderer_ring` | Anneau de l'Éveillé | XP ramassée × (1 + `bonus`) | 0.15 | 0–0.5 | Codex |
| `fusion_ring` | Anneau de Fusion | +`armor` armure, +`toughness` robustesse | 2 / 1 | 0–4 / 0–2 | Fusion (T15) |

  - Remise : `sap_talisman`/`gear_bracer`/`broken_astrolabe` par l'`extraLoot` des Gardiens (`relicChance` 0.25, config `guardian.relicChance` 0–1) ; reliques du Codex : trois collections de démonstration au format de M9, créées ici (`src/main/resources/defaults/skyzer_beyond/codex/{reliques_seve_lens,reliques_breath_pearl,reliques_wanderer_ring}.json` + lignes `codex/<id>.json` dans `defaults/skyzer_beyond/index.txt`), la relique étant la récompense `plan` (`{"item": "skyzer_beyond:<relique>", "count": 1}`), avec les trois autres familles exigées par M9 (`lore_pages`, `title` ou `cosmetic`, `eclats`/`xp`) ; lore = chantier de Killian ; `echo_crown` et les trois reliques de mini-boss : remis par M17 et M14.
- [ ] **Step 1: Tests qui échouent** — JUnit `RelicMathTest` (fonctions pures de `RelicEffects`) : `thornsReturn(10f, 0.15, 3) == 1.5f` ; `thornsReturn(40f, 0.15, 3) == 3f` ; `breathConsumed(1, 0.5, tick pair) == 0` et `(…, tick impair) == 1`. GameTests : `memeReliqueRefuseeDeuxFois` (deux `gear_bracer` → le second `canEquip` faux) ; `reliqueDesactiveeSansEffet` (`relic.gear_bracer.enabled=false` via `ConfigValue.set` — note BDC : réécrit le toml, restaurer à la fin — → `BreakSpeed` inchangé) ; `astrolabeDivisePourDeux` (chute de 10 blocs → dégâts ≈ moitié de ceux sans relique) ; `emplacementRelicPresent` (`CuriosApi.getCuriosInventory(player)` a l'emplacement `relic` de taille 3).
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : onze reliques Curios plafonnées et désactivables"`.

---

### Task 17: Brancher reliques et fragments dans le butin des Gardiens

**Files:**
- Modify: `world/guardian/arena/ArenaCoreBlockEntity.java` (construction des `FightSettings`), `GuardianConfig.java`
- Create: collection de Codex `rupture` (3 fragments, un par Gardien : index 0 = seve, 1 = engrenage, 2 = etoiles) au format de M9, texte de démonstration, fichier d'exemple `src/main/resources/defaults/skyzer_beyond/codex/rupture.json` + ligne `codex/rupture.json` dans `defaults/skyzer_beyond/index.txt` ; quatre familles de récompense exigées par M9 : `lore_pages`, `title` `vainqueur_de_la_rupture` (entrée ajoutée à `defaults/skyzer_beyond/titles/titles.json` de M8), `plan` (`skyzer_beyond:stellar_alloy_ingot` ×1), `eclats`/`xp`
- Test: `gametest/GuardianGameTests.java`

**Interfaces:**
- Consumes: T2, T5, T16 ; `CodexItems.fragment(String collection, int index)`.
- Produces: `extraLoot` des Gardiens = `[HeartItem(order)×1]` + relique de l'Ordre avec `guardian.relicChance` + `CodexItems.fragment("rupture", index de l'Ordre : seve 0, engrenage 1, etoiles 2)` ; table de loot `entities/guardian_<ordre>` par participant.
- [ ] **Step 1: GameTest qui échoue** `chaqueParticipantRecoitSonCoeurEtSonFragment` : deux joueurs participent, `relicChance = 1.0` → chacun reçoit `seve_heart`, `sap_talisman` et le fragment `rupture`/0.
- [ ] **Step 2: Lancer** ; Expected: FAIL.
- [ ] **Step 3: Implémenter.**
- [ ] **Step 4: Relancer** ; Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "M15 : Cœurs, reliques et fragments dans le butin des Gardiens"`.

---

### Task 18: Vérification en jeu (critères §18 n° 42, 43, 46)

Procédure `docs/LANCER.md` : prendre le verrou, annoncer une fin estimée (≈ 90 min), programmer le rappel, libérer le verrou à la fin (réussite ou échec).

- [ ] **Step 1: `./gradlew runServer`** — Expected: `Done (…)!`, aucune erreur venant de `fr.eriniumgroup.skyzer` (§18 n° 36 pour ce périmètre). Copier les lignes.
- [ ] **Step 2: Critère 42, pour les trois Gardiens** — `runClient` + `runClient2` (deux joueurs, monde de test **généré**, pas de complexe posé à la main). Pour **chacune** des trois familles (Sève, Engrenage, Étoiles), dans cet ordre :
  1. **Localiser** : Boussole de résonance (`/give`), filtre de la Boussole réglé sur la famille (`seve`, `engrenage` ou `etoiles`, filtres de la Tâche 7), clic droit → message et aiguille vers le grand complexe de **cette** famille le plus proche ; suivre l'aiguille ; `/tp` autorisé pour les trajets longs, mais la position d'arrivée doit être celle désignée par la Boussole (noter coordonnées indiquées et coordonnées réelles du `arena_core`).
  2. **Cœur d'arène** : le `arena_core` de la bonne famille est au centre de l'arène du complexe **généré par le monde** (preuve du chemin worldgen de la Tâche 6), sans lodestone restante.
  3. **Combattre à deux** : entrer dans l'arène → réveil, barre de boss ; la vie effective suit l'échelle à 2 joueurs (valeur lue sur la barre ou par `/data get entity`) ; victoire.
  4. **Butin par participant** : **chaque** joueur reçoit le Cœur de son Ordre (`seve_heart`, `gear_heart`, `stellar_heart` selon la famille) — capture de l'inventaire des deux ; un joueur à l'inventaire plein le reçoit au Relais postal.
  5. **Réarmement** : `/skz guardian list` montre `COOLDOWN` pour cette arène ; `/skz guardian rearm` (ou config d'essai `rearmDelayTicks=200`) → `READY`.
  Preuves dans `docs/verifications/m15-gardiens.md` : un tableau à trois lignes (famille, coordonnées Boussole / réelles, joueurs, Cœurs reçus, réarmement) + captures + lignes de log `skyzer_beyond.guardian.defeated` des trois combats. Un seul Gardien vérifié ne valide **pas** le critère 42.
- [ ] **Step 3: Critère 43** — construire le Noyau (gabarit de la Tâche 11), y relier un diffuseur de mana Botania alimenté par une réserve, une source FE (créative de Create Crafts & Additions ou Mekanism) et un moteur Create → l'écran MCEF montre `formed`, les trois jauges, la progression ; la recette `refined_fusionite` produit sa sortie ; JEI (touche U sur la Fusionite raffinée) affiche la catégorie « Fusion ». Preuves : captures écran du Noyau et de JEI.
- [ ] **Step 4: Critère 46** — ouvrir Curios : 3 emplacements « Relique » ; équiper `gear_bracer` → minage plus rapide ; `/config` ou édition du toml `relic.gear_bracer.enabled=false` puis rechargement → plus d'effet, relique toujours équipée. Preuves : captures + extrait du toml.
- [ ] **Step 5: Écrans** — Fusion : Maj+clic, glisser-déposer, JEI au survol des cases (§18 n° 38) ; saisie clavier non requise.
- [ ] **Step 6: Libérer le verrou** et prévenir la session suivante de la file.

### Task 19: Mesures de performance (§17)

- [ ] **Step 1:** Monde de test, une arène sans joueur à ≤ 128 blocs mais chargée (`/forceload`), `/debug start` 60 s puis `/debug stop` : dans `debug/profile-results-*.txt`, aucune ligne `skyzer_beyond:guardian_*` (le Gardien n'existe pas en `READY`) et le bloc `arena_core` ≤ 0,01 ms/tick. Puis Gardien réveillé et joueur parti (dormant) : temps de l'entité `skyzer_beyond:guardian_*` relevé (le profileur de `ServerLevel.tickNonPassenger` pousse l'id du type d'entité, lu par javap).
- [ ] **Step 2:** Noyau de Fusion en marche : temps de `fusion_core` et des ports dans le même rapport.
- [ ] **Step 3:** Boussole : durée d'un clic (`findNearestMapStructure`, rayon 100 chunks) mesurée par un `System.nanoTime` journalisé en DEBUG pendant l'essai, puis retiré.
- [ ] **Step 4:** Reporter les chiffres **mesurés** (date, machine, conditions) dans `tasks/todo.md` ; rien d'estimé présenté comme mesuré.

### Task 20: Suivi, leçons, base de connaissances

- [ ] **Step 1:** `tasks/todo.md` : cocher M15, noter les suites retenues (Tâche 6, Tâche 15) et les mesures.
- [ ] **Step 2:** `tasks/lessons.md` si un piège a coûté du temps (format `[date] | quoi | cause | règle`).
- [ ] **Step 3:** `D:\BDC` (lire `Accueil.md` puis `Conventions.md`, chercher avant de créer) : forme générale réutilisable, par exemple « un bloc Forge reçoit le mana de Botania 1.20.1 en exposant la capability `MANA_RECEIVER` » ou « la vie maximale vanilla est plafonnée à 1024 », avec la preuve (javap, GameTest) ; `python D:\BDC\outils\verifier.py` avant de commiter la BDC.
- [ ] **Step 4: Commit final** — `git status`, ajouter seulement les fichiers du périmètre, `git commit -m "M15 : vérification en jeu, mesures, suivi"` puis `git push origin master`.

---

## Couverture du cahier

| Exigence (§) | Tâche |
|---|---|
| Un Gardien par Acte, dans l'Overworld (§14 ter Gardiens) | 4, 6 |
| Au cœur du grand complexe de sa famille de Ruines | 6 |
| Difficulté croissante Acte I → III | 4 (tableau des valeurs) |
| Mécaniques par phases | 1, 4 |
| Barre de boss | 2 |
| Adapté au multijoueur et au PvP : vie et dégâts selon les joueurs proches | 1, 2 |
| Butin à chaque joueur ayant participé (anti-vol) | 1, 2, 17 |
| Butin : le Cœur de son Ordre (Sève, Engrenage, stellaire) | 4, 17 |
| … plus reliques et fragments | 16, 17 |
| Réapparition : l'arène se réarme après un délai configurable | 5 |
| Chaque joueur doit pouvoir obtenir son Cœur | 2, 5 (réarmement), 17 |
| Gardiens inactifs quand aucun joueur n'est dans l'arène (§17) | 5, 19 |
| Premiers vainqueurs au Panthéon `guardian_<id>` (§14 quater, ARCHITECTURE §3.16) | 5, 8 |
| Rumeur « Gardien invaincu » (§14 quater Taverne) | 8 |
| Boussole de résonance, objet du Codex, direction de l'arène la plus proche (§14 ter Ruines) | 7 |
| Noyau de Fusion : multibloc contrôleur + bordure (§14 ter Fusion) | 11 |
| Le contrôleur ouvre un écran MCEF | 14 |
| Entrée mana Botania (récepteur de mana, API Botania) | 13 |
| Entrée énergie FE | 13 |
| Entrée rotation Create (bloc cinétique, API Create) | 13 |
| Plus les matériaux | 9, 11, 13 |
| Sortie Fusionite raffinée | 15 |
| Sortie alliages de fusion | 15 |
| Sortie composants de la fusée tier 5 | 15 (consommés par M16) |
| Sortie reliques | 15, 16 |
| Sortie améliorations ultimes des Messagers (point d'extension M5) | 15 |
| Les trois Cœurs nécessaires aux recettes de l'Acte III | 9, 15 |
| Recettes en données, type de recette propre au mod | 9, 15 |
| Visibles dans JEI (catégorie JEI) | 15 |
| Fil rouge magie + technique | 13 (mana + FE + rotation dans une même recette) |
| Reliques : emplacements Curios, effets passifs uniques, 8 à 12 | 16 |
| Sources : Codex, Gardiens, boss final, mini-boss | 16, 17 ; boss final → M17 ; mini-boss → M14 |
| Équilibrage PvP : effets plafonnés et désactivables par config | 16 |
| Visuels : mobs, Gardiens, reliques par Blockbench, validés par Killian (§0.2 bis) | 3, 12 |
| GeckoLib pour les entités animées (§14 ter) | 3, 4 |
| Fréquences et délais configurables (§14 ter) | 2, 5, 7, 16 |
| Écran avec cases = hybride, JEI au survol (§14 bis) | 14, 18 |
| Serveur autoritaire, actions validées (§16) | 14 |
| Pas de `DataSlot` pour montants (§16) | 14 |
| Mesurer avant de déclarer terminé (§17) | 19 |
| Critère §18 n° 42 (les trois Gardiens localisés et combattus) | 5, 6 (marqueur global + GameTest worldgen), 7, 17, 18 (trois familles) |
| Textes des pages MCEF couverts par les préfixes déclarés (§14 bis, contrat i18n M0b) | 14 |
| Critère §18 n° 43 | 11, 13, 14, 15, 18 |
| Critère §18 n° 46 | 16, 18 |
| Critère §18 n° 36 (pour ce périmètre) | 18 |
