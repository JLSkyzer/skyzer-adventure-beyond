# M19 — Relevé des mods du pack (Équipages et Domaines)

Relevé du 2026-12-26 dans l'instance « Skyzer Adventure V2 » (lecture seule), par lecture du bytecode (`javap`, index des appels de tous les
jars de `mods/`) et des fichiers de configuration. **Rien n'a été lancé en jeu** : tout ce qui suit est du comportement *lu*, pas *joué*.

**Conventions**
- Une affirmation cite sa classe et sa méthode. « non établi » = cherché ou identifié, mais pas prouvé.
- Classement : **ÉVÉNEMENT** = un événement Forge annulable suffit · **MIXIN** = aucun événement, mixin requis ·
  **LIMITÉ** = le mod se limite déjà seul · **INCERTAIN**.
- « Sans événement » : l'appel finit dans `Level.destroyBlock` (`m_46961_`, `m_7740_`), `removeBlock` (`m_7471_`), `setBlock` (`m_7731_`) ou
  `setBlockAndUpdate` (`m_46597_`), qui n'émettent **aucun** événement Forge (vérifié dans le jar Forge 47.4.20).
- Noms : les méthodes propres aux mods sont telles quelles ; celles héritées de Minecraft portent leur nom SRG dans les jars de production
  (ex. `m_8060_` = `onHitBlock`). Descripteurs abrégés : `Level`, `BlockPos`, `BlockState`… = classes `net/minecraft/…`.

## 0. L'essentiel

1. **Les événements Forge couvrent** : Digital Miner, déployeur de Create, Building Gadgets 2, Construction Wand, marteaux de Mekanism/IE,
   casse par Ultimine, pistons (y compris renforcés), explosions vanilla/TaCZ/Create Big Cannons (obus).
2. **Ils ne couvrent pas** : presque toutes les machines de Create, les liquides (pompes, tuyaux ouverts), les flux d'objets, les
   véhicules MTS, les lentilles et bâtons de Botania, les lasers/champs de MFFS, la carrière d'Electrodynamics, les boulets de Supplementaries.
3. **La règle E5.3 « pas de bloc au contact d'un inventaire » ne suffit pas** : une dizaine d'engins prennent ou déposent **à distance**
   (bras, éjecteur, interface de stockage portable, Modular Routers, Red String, transfert sans fil de Cyclic…). Voir B.3.
4. **Just Hammers est invisible pour Forge** : il n'émet que l'événement d'**Architectury** (B.8).
5. Un Domaine étant fait de chunks entiers, un entonnoir vanilla ne peut pas *aspirer* par-dessus la frontière (il aspire à la verticale, même
   chunk) ; il peut seulement *pousser* de côté.

### Versions réellement présentes

| Mod | Version | Mod | Version |
|---|---|---|---|
| FTB Chunks | **2001.3.9** (pas 2001.3.8) | FTB Teams / Ultimine | 2001.3.2 / 2001.1.8 |
| TaCZ / TaCZ Turrets | 1.2.0-hotfix2 / **4.7.0** | SecurityCraft | 1.10.2.1 |
| Xaero World Map / Minimap | 1.47.0 / 26.6.0 | ftbxaerocompat / XaeroPlus | 1.4.0 / 2.37.4 |
| Create / Create Big Cannons | 6.0.8 / 5.11.4 | Sophisticated Core | 1.5.51.2549 |
| Mekanism | 10.4.16.80 | Immersive Eng. / Petroleum | 10.2.0-183 / 4.3.1-36b |
| Immersive Vehicles (MTS) | 25.0.0 | Botania | 457 |
| Building Gadgets 2 / Constr. Wand | 1.0.8 / 2.11 | Just Hammers | 2.0.3 |
| OC2R / Modular Routers | 2.2.13 / 12.1.1 | MFFS / Cyclic | 5.1.29 / 1.13.7 |
| Quark / Supplementaries | 4.0-462 / 3.1.45 | Wizardry Redux | 0.8.11 |
| Electrodynamics / Nuclear Science | 1.1.1 / 0.10.0 | Ad Astra | 1.15.21 |
| Alex's Mobs / Born in Chaos | 1.22.9 / 1.7.5 | Apotheosis | 7.4.8 |
| Corpse / Waystones | 1.0.23 / 14.1.21 | Mutant Monsters / EnhancedAI | 8.0.8 / 3.3.7.5 |

**Absents du pack** (aucun jar, même si `dumpcontent` ou `defaultconfigs` en gardent des traces) : AE2, Alex's Caves, Industrial Foregoing,
Valkyrien Skies. **Aucun jar Erinium** non plus dans `mods/`.

---

# Partie A — API exactes des ponts

## A.1 SecurityCraft — `net.geforcemods.securitycraft.util`

Interface `TeamHandler` (les 3 méthodes) :

| Méthode | Descripteur |
|---|---|
| `areOnSameTeam` | `(Lnet/geforcemods/securitycraft/api/Owner;Lnet/geforcemods/securitycraft/api/Owner;)Z` |
| `getTeamRepresentation` | `(…/api/Owner;)Lnet/geforcemods/securitycraft/util/TeamUtils$TeamRepresentation;` — record public `(String name, int color)` |
| `getOnlinePlayersFromOwner` | `(Lnet/minecraft/server/MinecraftServer;…/api/Owner;)Ljava/util/Collection;` |

`Owner` : `getUUID()` rend une **String**, `getName()` une String.

- **Enregistrement** : `TeamUtils.setPrecedence(Ljava/util/List;)V`, public static. Il **remplace toute la liste** ; pas d'accesseur de lecture :
  passer `[notreHandler, new VanillaTeamHandler()]` pour garder les équipes vanilla.
- **Préséance** : `TeamUtils.areOnSameTeam` → vrai si propriétaires égaux ; **faux si `ConfigHandler.SERVER.enableTeamOwnership` est faux** ;
  sinon premier handler de la liste qui répond vrai.
- **Quand** : `ConfigHandler.updateTeamPrecedence(ModConfigEvent)`, appelé par `onModConfig` (bus du mod), **réécrit la liste** à chaque chargement ou
  rechargement de la config serveur. Appeler `setPrecedence` une seule fois au démarrage serait donc effacé. Deux voies :
  rappeler après chaque événement de config de SecurityCraft, ou mixin `updateTeamPrecedence(Lnet/minecraftforge/fml/event/config/ModConfigEvent;)V` à `RETURN`.
- **Réglage à changer** : `defaultconfigs/securitycraft-server.toml` l. 34 `enable_team_ownership = false` → un pont par la liste des équipes n'aurait **aucun effet** sans `true`.
  Le pont retenu répond en tête de `areOnSameTeam`, donc avant ce réglage : il marche aussi à `false`.
- Consommateurs lus : `Owner.isTreatedTheSameAs`, `IOwnable.allowsOwnableEntity`, `KeycardReader`, `KeycardLock`, `PortableRadarBlockEntity.tick`,
  `SecureRedstoneInterfaceBlockEntity.tick`, `TrophySystemBlockEntity.tick`, `PlayerUtils.getOwnerComponent`.

## A.2 TaCZ Turrets — `com.entropy.tacz_turrets`

- `compat.FTBTeamsCompat.isAlly(Ljava/util/UUID;Ljava/util/UUID;)Z` (public static) a **un seul appelant** : `turret.TurretEntity.isPartyAlly`, derrière le
  booléen statique `FTB_TEAMS` = `ModList.isLoaded("ftbteams")` calculé dans `<clinit>`. **FTB Teams absent → jamais appelé** : ne pas cibler cette classe
  (elle référence aussi l'API de FTB).
- Chaîne : `isValidTarget` / `isProtectedFromFire` / `canInteract` → `isAlliedWithOwner(LivingEntity)Z` (public) → `isTeammate(LivingEntity)Z` (privé ; faux d'office
  si l'option `RESPECT_TEAMS` est fausse, si propriétaire ou serveur nul, ou si la cible n'est pas un joueur) → `isPartyAlly`.
- **Point le plus propre** : `com.entropy.tacz_turrets.turret.TurretEntity.isPartyAlly(Lnet/minecraft/server/MinecraftServer;Ljava/util/UUID;)Z` (privé),
  `@Inject(HEAD, cancellable)` ou `@ModifyReturnValue` : `true` = allié. Propriétaire : champ public `owner:Ljava/util/UUID;` ; le paramètre UUID est la cible.
- Sans mixin : `util.TurretAllies` (`SavedData`) : `get(MinecraftServer)`, `addAlly(UUID,UUID)Z`, `removeAlly`, `isAlly`. Mais il faudrait synchroniser cette liste : à éviter.
- À savoir : les tourelles `isSentry` attaquent tout le monde. `ALLIES_HAVE_PERMS` ouvre l'interaction aux alliés, `ALLIES_CANNOT_BE_DAMAGED` les protège.

## A.3 TaCZ — `com.tacz.guns`

Événements postés sur `MinecraftForge.EVENT_BUS` :

| Événement | Annulable | Où / contenu |
|---|---|---|
| `api.event.common.EntityHurtByGunEvent$Pre` | **oui** | `entity.EntityKineticBullet.onHitEntity` (serveur). `getBullet()`, `getHurtEntity()`, `getAttacker()`, `getGunId()`. Concerne aussi les entités **non vivantes** (cadres, supports). Les `ITargetEntity` sortent avant. |
| `EntityHurtByGunEvent$Post`, `EntityKillByGunEvent` | non | après coup |
| `api.event.server.AmmoHitBlockEvent` | **oui** (`isCancelable()` rend `true`, sans l'annotation) | `EntityKineticBullet.onHitBlock`, **avant** explosion et feu. `getLevel()`, `getHitResult()`, `getState()`, `getAmmo()` |
| `GunFireEvent`, `GunShootEvent`, `GunMeleeEvent`, `GunFireSelectEvent` | oui | tir, mêlée |

| Effet sur les blocs | Chemin | Classement |
|---|---|---|
| Verre brisé | `event.ammo.DestroyGlassBlock.onAmmoHitBlock` écoute `AmmoHitBlockEvent` puis `Level.destroyBlock` : **pas de BreakEvent** | ÉVÉNEMENT : annuler `AmmoHitBlockEvent` en priorité haute |
| Cloche | `BellRing`, même événement | ÉVÉNEMENT |
| Feu (munition incendiaire) | `EntityKineticBullet.onHitBlock`, `Level.setBlock`, après `AmmoHitBlockEvent` | ÉVÉNEMENT (même annulation) |
| Explosif | `util.ExplodeUtil.createExplosion` → `util.block.ProjectileExplosion`, poste Start et Detonate | ÉVÉNEMENT : `ExplosionEvent` (Detonate : filtrer blocs **et entités**) |

Attention : annuler `AmmoHitBlockEvent` supprime aussi l'explosion de l'impact (le retour précède `createExplosion`). Pour un explosif, préférer ne pas annuler et filtrer `Detonate`.
Les dégâts passent ensuite par `Entity.hurt` → `LivingAttackEvent` pour les vivants.

## A.4 Xaero

### Surbrillance des chunks (client) : **mixin requis pour l'enregistrement**

World Map, `xaero.map.highlight.ChunkHighlighter extends AbstractHighlighter`, constructeur `protected (Z)V` :

| À implémenter | Signature |
|---|---|
| `getColors` | `protected abstract int[] (ResourceKey<Level>, int chunkX, int chunkZ)` |
| `getChunkHighlightSubtleTooltip` / `…BluntTooltip` | `public abstract Component (ResourceKey<Level>, int, int)` |
| `calculateRegionHash` | `public abstract int (ResourceKey<Level>, int, int)` |
| `regionHasHighlights`, `chunkIsHighlit` | `public abstract boolean (ResourceKey<Level>, int, int)` |
| `addMinimapBlockHighlightTooltips` | `public abstract void (List<Component>, ResourceKey<Level>, int, int, int)` |

Aides : `setResult(int,int,int)`, `getBlend(int,int)`, champ `protected int[] resultStore`.
Minimap, `xaero.common.minimap.highlight.ChunkHighlighter` : même idée **sans** `calculateRegionHash` ; infobulle par
`addChunkHighlightTooltips(xaero.hud.minimap.info.render.compile.InfoDisplayCompiler, ResourceKey<Level>, int, int, int)`.

- Registre `HighlighterRegistry` (un par mod) : `register(…/AbstractHighlighter;)V` public, puis `end()V` fige la liste. Il est créé et fermé **localement** dans
  `xaero.map.WorldMapSession.init(Lnet/minecraft/client/multiplayer/ClientPacketListener;J)V` et `xaero.hud.minimap.module.MinimapSession.<init>` : aucun accès public avant `end()`.
- **Mixin** : injecter avant `INVOKE …HighlighterRegistry;end()V` en capturant le registre local.
- Idée de `ftbxaerocompat` : exactement cela pour World Map ; pour la minimap, il s'accroche à `xaero.map.mods.SupportXaeroMinimap.registerMinimapHighlighters(Ljava/lang/Object;)V`
  (méthode vide que la minimap appelle quand World Map est là). Il complète aussi le menu du clic droit de `GuiMap` et invalide l'empreinte de région quand un chunk change.

### Joueurs suivis (serveur) : **API publique, aucun mixin**

- `ISyncedPlayerTrackerSystem`, en deux exemplaires (`xaero.map.server.radar.tracker` et `xaero.common.server.radar.tracker`) :
  `int getTrackingLevel(Player suiveur, Player suivi)` (0 = non, >0 = suivi) ; `boolean isPartySystem()`.
- `xaero.map.server.MinecraftServerData.get(MinecraftServer).getSyncedPlayerTrackerSystemManager().register(String, ISyncedPlayerTrackerSystem)`, et de même sous `xaero.common.server`.
  Les données naissent à `ServerStartingEvent` → s'enregistrer à `ServerStartedEvent`. Les deux mods sont à servir. Nom déjà pris = erreur au journal (« ftb_teams » et « argonauts » utilisés).
- L'option serveur `EVERYONE_TRACKS_EVERYONE` court-circuite les systèmes : la laisser fausse.

## A.5 Sophisticated Core : **API publique, aucun mixin**

`net.p3pp3rf1y.sophisticatedcore.util.WorldHelper` (public static, `true` = **autorisé**) :

| Méthode | Descripteur |
|---|---|
| `addAdditionalInteractionCheck` (`BiPredicate<Player,BlockPos>`) | `(Ljava/util/function/BiPredicate;)V` |
| `addAdditionalEntityInteractionCheck` (`BiPredicate<Player,Entity>`) | `(Ljava/util/function/BiPredicate;)V` |
| `playerMayInteract` (consultation) | `(Player;Level;BlockPos)Z`, `(Player;BlockPos)Z`, `(Player;Entity)Z` |

Le mod s'enregistre lui-même pour FTB Chunks dans `compat.ftbchunks.FTBChunksCompat.setup()` : faire pareil dans `FMLCommonSetupEvent`.
Consommateurs lus : pompe (`PumpUpgradeWrapper.placeFluidInWorld`, `fillFromBlock`, `interactWithAttachedFluidHandlers`), dépôt du sac dans un coffre (`InventoryInteractionHelper.tryInventoryInteraction`),
sac de couchage (`SleepingBagService`). L'**aimant** n'en fait pas partie : `MagnetUpgradeWrapper.addMagnetPreventionChecker(…/IMagnetPreventionChecker;)V` est public (`isBlocked(Entity)`).

## A.6 Ce qu'il faut laisser passer

| Mod | Identifiants | Remarque |
|---|---|---|
| Corpse | entité `corpse:corpse` | `CorpseEntity.getCorpseUUID()Ljava/util/Optional;` = le mort. **`defaultconfigs/corpse-server.toml` : `only_owner = false` → n'importe qui vide n'importe quel cadavre.** Notre règle doit comparer l'UUID, ou passer l'option à `true` |
| Waystones | `#waystones:waystone` (6 blocs), `#waystones:sharestone` (17) | Non couverts par ces tags : `waystones:warp_plate`, `waystones:portstone` (dans `#waystones:is_teleport_target`) |
| Create, présentoirs | `#create:table_cloths` (16 couleurs + andésite, laiton, cuivre) | à laisser passer pour l'achat |
| Create, autres | `create:depot`, `stock_ticker`, `stock_link`, `package_frogport`, `<couleur>_postbox`, `display_board`, `track_station`, `<couleur>_seat`, `<couleur>_toolbox` | à décider bloc par bloc ; `toolbox`, `depot`, `postbox` et `package_frogport` contiennent des objets |
| Create, entités | `create:carriage_contraption` (train), `contraption`, `gantry_contraption`, `stationary_contraption`, `seat`, `package`, `crafting_blueprint`, `super_glue` | laisser monter dans `carriage_contraption` |
| Erinium | aucun bloc ni entité (dossier `erinium_rank_renewed` relu, aucun jar dans le pack) | rien à prévoir |

---

# Partie B — Mods capables de modifier le terrain, prendre ou blesser à distance

Rappel des portes Forge vérifiées : `ServerPlayerGameMode.destroyBlock` et `ForgeHooks.onBlockBreakEvent` → `BreakEvent` ; `ItemStack.useOn` → `EntityPlaceEvent` / `EntityMultiPlaceEvent`
(par instantanés ; **appeler directement `Item.useOn` ou `BlockItem.place` la contourne**) ; `Level.explode` → `ExplosionEvent` ; `LivingEntity.hurt` → `LivingAttackEvent`.

## B.1 Create 6.0.8 — `com.simibubi.create` (MC = `content.contraptions.behaviour.MovementContext`)

| Action | Classe.méthode et descripteur | Événement, joueur | Classement et refus |
|---|---|---|---|
| Point commun de casse | `foundation.utility.BlockHelper.destroyBlockAs` | BreakEvent **seulement si joueur non nul** ; les machines passent `null` | repère : l'origine y est inconnue |
| Foreuse, scie fixes | `content.kinetics.base.BlockBreakingKineticBlockEntity.canBreak(BlockState;F)Z` (redéfini par `content.kinetics.saw.SawBlockEntity`) | aucun | **MIXIN** → `false` (les deux classes ; champ `breakingPos`) |
| Scie : arbre entier | `foundation.utility.AbstractBlockBreakQueue.makeCallbackFor(Level;F;ItemStack;Player;BiConsumer;)Consumer;` | aucun | **MIXIN** : filtrer chaque position (l'arbre traverse la frontière) |
| Foreuse, scie, charrue mobiles | `content.kinetics.base.BlockBreakingMovementBehaviour.visitNewPosition(MC;BlockPos)V` et `destroyBlock(MC;BlockPos)V` | aucun | **MIXIN** HEAD annulé ; origine : `context.contraption.anchor` |
| Moissonneuse mobile | `content.contraptions.actors.harvester.HarvesterMovementBehaviour.visitNewPosition(MC;BlockPos)V` | aucun | **MIXIN** annulé |
| Charrue mobile | `content.contraptions.actors.plough.PloughMovementBehaviour.visitNewPosition(MC;BlockPos)V` | labour par `PloughBlock$PloughFakePlayer` (anonyme) ; casse sans événement | **MIXIN** annulé |
| Rouleau | `content.contraptions.actors.roller.RollerMovementBehaviour.tryFill(MC;BlockPos;BlockState)…$PaveResult;`, `destroyBlock(MC;BlockPos)V` | aucun | **MIXIN** : `PaveResult.FAIL`, annulé. Voir aussi `content.trains.track.TrackPaver.placeBlockIfFree` |
| Assemblage (arrache des blocs) | `content.contraptions.Contraption.movementAllowed(BlockState;Level;BlockPos)Z` (redéfini par `MountedContraption`) | aucun | **MIXIN** → `false` = assemblage refusé. API publique `api.contraption.BlockMovementChecks.registerMovementAllowedCheck`, mais **sans l'origine** |
| Démontage (repose les blocs, écrase) | `content.contraptions.Contraption.addBlocksToWorld(Level;StructureTransform;)V` ; par bloc : `customBlockPlacement(LevelAccessor;BlockPos;BlockState)Z` | aucun | **MIXIN** : refuser le démontage ; sinon `true` = bloc sauté (**à rendre en objet, sinon perdu**) |
| Canon à schémas | `content.schematics.cannon.SchematicannonBlockEntity.shouldPlace(BlockPos;BlockState;BlockEntity;BlockState;BlockState;Z)Z` | aucun | **MIXIN** → `false` ; entités et tapis par `LaunchedItem$ForEntity/$ForBelt.place` |
| Déployeur fixe et mobile | `content.kinetics.deployer.DeployerHandler.activateInner`, `tryHarvestBlock` | événements normaux ; `DeployerFakePlayer.getUUID()` = **poseur** | ÉVÉNEMENT |
| Tuyau ouvert | `content.fluids.OpenEndedPipe.provideFluidToSpace(FluidStack;Z)Z`, `removeFluidFromSpace(Z)FluidStack;` | aucun | **MIXIN** → `false` / `FluidStack.EMPTY` (champs `pos`, `outputPos`) |
| Poulie à tuyau (vide ou remplit une zone) | `content.fluids.transfer.FluidFillingBehaviour.getAtPos(Level;BlockPos;Fluid)…$SpaceType;` et `tryDeposit` ; `FluidDrainingBehaviour.pullNext(BlockPos;Z)Z` | aucun | **MIXIN** : `SpaceType.BLOCKING` par position ; `pullNext` → `false` |
| Colle | `content.contraptions.glue.SuperGlueSelectionPacket.lambda$handle$0(NetworkEvent$Context;)V` : portée et 25 blocs seulement | aucun (paquet) | **MIXIN** annulé |
| Baguette de symétrie, casse | `content.equipment.symmetryWand.SymmetryWandItem.remove(Level;ItemStack;Player;BlockPos)V` (static) | aucun pour les positions miroir | **MIXIN** par position |
| Baguette de symétrie, pose | `SymmetryWandItem.apply` : `ForgeEventFactory.onBlockPlace` puis restauration si refus | EntityPlace, vrai joueur (créatif : aucun) | ÉVÉNEMENT |
| Canon à patates (plante, pose) | `content.equipment.potatoCannon.AllPotatoProjectileBlockHitActions$PlaceBlockOnGround.execute(LevelAccessor;ItemStack;BlockHitResult)Z`, `$PlantCrop` | aucun | **MIXIN** → `false` |
| Tapis, rails | `BeltConnectorItem.useOn`, `TrackPlacement.tryConnect` | par `ItemStack.useOn` : MultiPlace, contrôler **chaque** instantané | ÉVÉNEMENT |
| Trains | `Train.crash`, `collideWithOtherTrains` : aucune casse de bloc vue | — | LIMITÉ (les machines embarquées sont couvertes plus haut) |
| Ventilateur (pousse entités et objets) | `content.kinetics.fan.AirCurrent.tickAffectedEntities(Level)V` | aucun | **MIXIN** facultatif |
| Pose de schéma instantanée | `SchematicPlacePacket` exige le mode créatif | — | LIMITÉ |
| Worldshaper | `WorldshaperItem.activate` → `TerrainTools.run`, sans événement | — | INCERTAIN (objet de créatif) |

Non établi : effets du liquide sur les blocs autour d'un tuyau (`impl.effect`), engrais d'arbre, démontage à la clé.

## B.2 Extensions de Create

| Mod | Action, classe.méthode | Événement | Classement et refus |
|---|---|---|---|
| **Create Big Cannons** (`rbasamoyai.createbigcannons`) | Explosion d'obus : `CreateBigCannons.handleCustomExplosion` | Start et Detonate | ÉVÉNEMENT |
| | **Boulet qui perce** : `munitions.big_cannon.AbstractBigCannonProjectile.calculateBlockPenetration(ProjectileContext;BlockState;BlockHitResult)…$ImpactResult;` | aucun | **MIXIN** : faire rendre `NO_DAMAGE` à `ProjectileContext.griefState()…CBCCfgMunitions$GriefState;` pour ce bloc |
| | Canon automatique, éclats : `base.PartialBlockDamageManager.damageBlock(BlockPos;F;BlockState;Level;)Z` et la version `…BiConsumer;)Z` | aucun | **MIXIN** → `false` |
| | Obus liquide : `munitions.big_cannon.fluid_shell.DefaultFluidCompat.spawnFire` / `douseFire(BlockPos;FluidBlobBurst;Level)V` | aucun | **MIXIN** annulé |
| | Entités touchées : `Entity.hurt` | LivingAttack | ÉVÉNEMENT |
| Diesel Generators | `ChemicalSprayerProjectileEntity.onHitBlock` (feu) | aucun | **MIXIN** annulé |
| Advanced Electricity | `MastLightning.damage` (casse), `CreateLink.set`, `ControlDevices.press` (action à distance) | aucun | INCERTAIN |
| Connected, Additions, Radar, Enchantment Industry, Power Grid | leurs propres blocs ; `ThermalBehaviour.explode` = `Level.explode` | — | LIMITÉ / ÉVÉNEMENT |

## B.3 Vol et dépôt par-dessus la frontière

Aucun de ces transferts n'émet d'événement. « Contact » : la règle E5.3 suffit pour les poses faites **après** la création du Domaine ; un tuyau posé **avant** reste actif.

| Engin | Portée | Point de contrôle | Classement et refus |
|---|---|---|---|
| **Bras mécanique** | à distance (`getRange()`) | `content.kinetics.mechanicalArm.ArmBlockEntity.initInteractionPoints()V` à RETURN : retirer les points étrangers. `ArmPlacementPacket.lambda$handle$1(NetworkEvent$Context;)V` accepte **tout bras chargé, sans portée ni propriétaire** | **MIXIN** (les deux) |
| **Éjecteur** | à distance | `content.logistics.depot.EjectorBlockEntity.setTarget(II)V` et `getTargetOpenInv()…DirectBeltInputBehaviour;` → `null` ; paquet `EjectorPlacementPacket` sans contrôle | **MIXIN** |
| **Interface de stockage portable** (un train vide un Domaine) | mobile | `content.contraptions.actors.psi.PortableStorageInterfaceMovement.findInterface(MC;BlockPos)Z` → `false` | **MIXIN** |
| Convoyeur à chaîne | à distance | `content.kinetics.chainConveyor.ChainConveyorConnectionPacket.applySettings(ServerPlayer;ChainConveyorBlockEntity;)V` : distance seule | **MIXIN** annulé |
| Port à colis | à distance | `content.logistics.packagePort.PackagePortPlacementPacket.lambda$handle$0` : portée seule | **MIXIN** annulé |
| Entonnoirs, empaqueteur de Create | contact | `foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase.findNewCapability()V` : laisser `targetCapability` vide | contact ; **MIXIN** pour l'existant |
| Goulotte de Create | contact | `content.logistics.chute.ChuteBlockEntity.grabCapability(Direction)LazyOptional;` → vide | vertical surtout ; facultatif |
| **Modular Routers** (envoi, extraction ; portée étendue ou autre dimension) | à distance | `me.desht.modularrouters.logic.ModuleTarget.getItemHandler()LazyOptional;` → vide (origine absente) ou `CompiledPullerModule1.execute` et `CompiledSenderModule1.findTargetInventory` (routeur connu) | **MIXIN**. La cible se choisit par clic (`TargetedModule.useOn`, donc RightClickBlock), mais reste valable après la création du Domaine |
| **Red String** (Botania) | 8 blocs en ligne | `common.block.block_entity.red_string.RedStringBlockEntity.setBinding(BlockPos)V` : passer `null` | **MIXIN** |
| **Cyclic sans fil** | à distance, autre dimension si l'option le permet | `block.TileBlockEntityCyclic.moveItemsDimensional(BlockPosDim;I;IItemHandler;I)Z`, `moveItems(Direction;BlockPos;I;IItemHandler;I)Z` → `false` ; `moveFluidsDimensional` annulé | **MIXIN** |
| Robot OC2R | mobile | `li.cil.oc2.common.bus.device.rpc.item.InventoryOperationsModuleDevice.getItemStackHandlersInDirection(Direction)Stream;` → `Stream.empty()` | **MIXIN** |
| Mekanism : tuyaux, câbles | contact | `common.content.network.transmitter.Transmitter.getPossibleAcceptorConnection(Direction)Z` → `false` (couvre objets, liquides, énergie) | contact ; **MIXIN** pour l'existant |
| Mekanism : porte quantique | fréquence | relie deux blocs de même fréquence, posés par quelqu'un de chaque côté | LIMITÉ |
| Entonnoir vanilla | contact, **pousse** de côté | `HopperBlockEntity.ejectItems` `m_155562_(Level;BlockPos;BlockState;Container)Z` → `false` (couvre aussi le crochet Forge `insertHook`) | contact ; **MIXIN** pour l'existant |
| Chariot à entonnoir | mobile, sur rails | `HopperBlockEntity.suckInItems` `m_155552_(Level;Hopper)Z` → `false` si `Hopper` est une entité étrangère | **MIXIN** (propriétaire du chariot inconnu : refuser à toute entité dont l'origine n'est pas prouvée) |
| Convoyeurs et tuyaux d'IE, PackagedAuto | contact | méthode exacte **non établie** | INCERTAIN |
| Raton laveur (Alex's Mobs) | il marche | `entity.ai.AnimalAILootChests.canUse` : mobGriefing puis vide les coffres | ÉVÉNEMENT (`EntityMobGriefingEvent`) |

**Objets au sol aspirés de l'extérieur**

| Engin | Méthode | Refus |
|---|---|---|
| Hopperhock (Botania) | `HopperhockBlockEntity.tickFlower()V` | **MIXIN** : filtrer les `ItemEntity` |
| Électroaimant (IE, 6 blocs) | `ElectromagnetBlockEntity.tickServer()V` | **MIXIN** filtre |
| Entonnoir d'absorption (Mob Grinding Utils) | `TileEntityAbsorptionHopper.getCaptureItems()Ljava/util/List;` | **MIXIN** : retirer de la liste |
| Collecteur, aimant (Cyclic) | `TileItemCollector.tick`, `TileInsertingMagnet.serverTick` | **MIXIN** filtre |
| Aimant de sac (Sophisticated) | `MagnetUpgradeWrapper.pickupItems` | API `addMagnetPreventionChecker` (A.5) |

`PreventRemoteMovement`, clé des données persistantes d'un `ItemEntity`, est respectée au moins par Sophisticated (`canNotPickup`) ; les autres : non établi.

## B.4 Mekanism, Immersive Engineering, Immersive Petroleum

| Action | Classe.méthode | Événement, joueur | Classement et refus |
|---|---|---|---|
| **Digital Miner** | `mekanism.common.tile.machine.TileEntityDigitalMiner.canMine(BlockState;BlockPos)Z` | BreakEvent, `MekFakePlayer` avec l'**UUID du propriétaire** | ÉVÉNEMENT |
| Laser | `tile.laser.TileEntityBasicLaser.lambda$onUpdateServer$1` | BreakEvent, UUID du propriétaire ; blesse sans attaquant | ÉVÉNEMENT (dégâts : `LivingAttackEvent`, source `LASER`) |
| **Pompe électrique** | `tile.machine.TileEntityElectricPump.suck(BlockPos;ZZ)Z` | aucun | **MIXIN** → `false` |
| **Remplisseur de fluide** | `tile.machine.TileEntityFluidicPlenisher.canReplace(BlockPos;ZZ)Z` | aucun | **MIXIN** → `false` |
| Lance-flammes | `entity.EntityFlame.smeltBlock`, `tryPlace` | BreakEvent, Place | ÉVÉNEMENT (`onHitBlock` → `removeBlock` : INCERTAIN) |
| Boîte en carton, veine du Meka-Tool | `BlockCardboardBox.canReplace`, `MekanismUtils.veinMineArea` | BreakEvent | ÉVÉNEMENT |
| Meka-Tool : labour et tonte en zone | `ModuleFarmingUnit.useAOE`, `ModuleShearingUnit.tryShearBlock` | premier bloc seulement | **MIXIN** par position |
| Fusion du réacteur | `Meltdown.createExplosion` | Start | ÉVÉNEMENT |
| **Excavatrice IE** | `blusunrize.immersiveengineering.common.blocks.multiblocks.logic.ExcavatorLogic.digBlock(BlockPos;IMultiblockLevel;)ItemStack;` | faux joueur anonyme, **pas de BreakEvent** | **MIXIN** → `ItemStack.EMPTY` (position par `IMultiblockLevel.toAbsolute`) |
| **Pompe à fluide IE** | `blocks.metal.FluidPumpBlockEntity.tickServer()V`, `prepareAreaCheck()V` | aucun | **MIXIN** par position |
| **Lance-produits** (feu, béton, herbicide) | `entities.ChemthrowerShotEntity.m_6532_(HitResult)V` (`onHit`) | aucun | **MIXIN** annulé pour un bloc |
| Foret, scie circulaire | `DrillItem.onBlockStartBreak`, `BuzzsawItem.breakFromList` | BreakEvent | ÉVÉNEMENT |
| Balle éclairante | `RevolvershotFlareEntity.onHit` (feu) | aucun | **MIXIN** annulé |
| Tourelles IE | `blocks.metal.TurretBlockEntity.isValidTarget(LivingEntity;Z)Z` ; pas de notion d'équipe lue | identité du tireur non établie | **MIXIN** → `false` si la cible est dans un Domaine étranger |
| Bobine Tesla | blesse à 6 blocs | LivingAttack, sans joueur | ÉVÉNEMENT |
| Molotov (IP) | `flaxbeard.immersivepetroleum.common.entity.MolotovItemEntity.placeFire(BlockPos)V` | aucun | **MIXIN** annulé |
| Napalm (IP) | `fluids.NapalmFluid.processFire` | aucun | **MIXIN** |

## B.5 Immersive Vehicles (MTS) — aucun événement, aucun joueur

Tout passe par `mcinterface1201.WrapperWorld` (P3 = `minecrafttransportsimulator/baseclasses/Point3D`) :

| Action | Méthode | Refus |
|---|---|---|
| Véhicule ou balle qui casse | `destroyBlock(P3;Z)V`, `destroyBlockQuietly(P3;Z)V` | annulé |
| **Explosion maison, sans `ExplosionEvent`** | `minecrafttransportsimulator.baseclasses.Explosion.doBlockDamage()V` | annulé, ou filtre par bloc |
| Feu, extinction | `setToFire(P3;ABlockBase$Axis;)V`, `extinguish(P3;)V` | annulé |
| Moisson, plantation, labour | `harvestBlock(P3;List)Z`, `plantBlock(P3;IWrapperItemStack;)Z`, `plowBlock(P3;)Z` | `false` |

Tous **MIXIN**. Appelants lus : `EntityBullet.performBlockHitLogic`, `AEntityVehicleD_Moving.correctCollidingMovement`, `PartEffector.update`. Dans `WrapperWorld`, l'origine est inconnue :
garde simple « casse interdite dans tout Domaine », ou contexte pris chez l'appelant. `spawnExplosion` → `Level.explode` : ÉVÉNEMENT. Dégâts : `Entity.hurt`.

## B.6 Botania — `vazkii.botania.common`

| Action | Classe.méthode | Événement | Classement et refus |
|---|---|---|---|
| **Lentilles** (perceuse, éclair, peinture, poids, force, feu) | point central : `entity.ManaBurstEntity.m_8060_(BlockHitResult)V` (`onHitBlock`) ; ex. `item.lens.BoreLens.collideBurst(ManaBurst;HitResult;ZZ;ItemStack)Z` | seulement `Projectile.mayInteract` : inopérant si un joueur est propriétaire | **MIXIN** annulé si bloc étranger ; en refus, `BoreLens` rend `true` (la salve meurt) |
| Lentilles explosives | `Level.explode` | Explosion | ÉVÉNEMENT |
| Bâton de permutation | `item.rod.ShiftingCrustRodItem.exchange(Level;Player;BlockPos;ItemStack;Item)I` | aucun | **MIXIN** → `0` |
| Bâton de terraformation (rayon 16 et plus) | `item.rod.TerraFirmaRodItem.terraform(ItemStack;Level;Player)V` | aucun | **MIXIN** par position |
| Cors (herbe, feuilles, neige, rayon ~12) | `item.HornItem.breakGrass(Level;ItemStack;BlockPos;LivingEntity)V` (static) | aucun | **MIXIN** par position |
| **Éclat de Laputa** (soulève le terrain, rayon ≥ 14) | `item.LaputaShardItem.spawnNextBurst(Level;BlockPos;ItemStack;ZD)V` | aucun | **MIXIN** par position |
| Fleurs qui changent les blocs | `OrechidBlockEntity.getCoordsToPut()BlockPos;` → `null` ; Kekimurus, Munchdew, Clayconia, Rafflowsia, Jaded Amaranthus, Bubbell, Dandelifeon | aucun | **MIXIN** fleur par fleur (portée de quelques blocs) |
| Pelles et pioches de mana | `ToolCommons.removeBlockWithDrops` → `ServerPlayerGameMode.destroyBlock` | BreakEvent | ÉVÉNEMENT |
| Talisman du trou noir | `BlackHoleTalismanItem.useOn` | RightClickBlock | ÉVÉNEMENT |

## B.7 Robots, champs de force, carrières, automates

| Mod | Action, classe.méthode | Événement, joueur | Classement et refus |
|---|---|---|---|
| **OC2R** | Casse : `BlockOperationsModuleDevice.excavate` | BreakEvent, faux joueur **anonyme** « [oc2r] » placé au robot | ÉVÉNEMENT (à traiter en machine) |
| | **Pose** : `BlockOperationsModuleDevice.place(RobotOperationSide;)Z` appelle `BlockItem.place` directement | aucun | **MIXIN** → `false` |
| **Modular Routers** | Casse, pose, activation : `util.BlockUtil.tryBreakBlock`, `tryPlaceAsBlock` | Break et Place, profil du **propriétaire** | ÉVÉNEMENT |
| | Liquides : `logic.compiled.CompiledFluidModule1.tryPickupFluid` / `tryPourOutFluid(LazyOptional;Level;BlockPos;Z)Z` | aucun | **MIXIN** → `false` |
| **MFFS** | Champ de force : `dev.su5ed.mffs.blockentity.ProjectorBlockEntity.canProjectPos(BlockPos)Pair;` | aucun | **MIXIN** → second élément `false` |
| | Désintégration : `util.module.DisintegrationModule.onProject(Projector;BlockPos)…$ProjectAction;` | aucun | couvert si `canProjectPos` refuse (ordre des appels : non établi) |
| | Matrice d'interdiction (tue, **confisque les inventaires**) : `onDefend(InterdictionMatrix;LivingEntity)Z` | aucun pour la confiscation | **MIXIN** → `false` si la cible est dans un Domaine étranger |
| **Electrodynamics** | **Carrière** : `common.tile.machines.quarry.TileQuarry.mineBlock(BlockPos;BlockState;F;Level;ItemStack;ComponentInventory;Player)Z`, `clearArea()V`, `lambda$cleanRing$1(Level;BlockPos)V` | `Level.destroyBlock` avec le faux joueur du poseur : **aucun événement**, l'option `BYPASS_CLAIMS` n'y change rien | **MIXIN** → `false`, annulés ; poseur : `placedBy:UUID` |
| | Canon électrique : `common.entity.projectile.types.EntityMetalRod.m_8060_` | aucun | **MIXIN** annulé |
| | Bidon : `ItemCanister.useCanister` ramasse une source | pas de `FillBucketEvent` | **MIXIN** |
| Nuclear Science | `TileFissionReactorCore.meltdown()V`, `ItemAntimatter` | Explosion (en partie) ; retombées (`BlockIrradiated.randomTick`) sans événement | ÉVÉNEMENT + INCERTAIN |
| **Cyclic** | Utilisateur, mineur, forestier : `block.TileBlockEntityCyclic.tryHarvestBlock`, `interactUseOnBlock` | événements ; `FakePlayerUtil.initFakePlayer` (bibliothèque `flib`) : **UUID fixe**, anonyme | ÉVÉNEMENT (à traiter en machine) |
| | Casseur, poseur, liquides : `TileBreaker.tick`, `TilePlacer.tick`, `TilePlacerFluid.tick`, `TileFluidCollect.tick` (zone) | aucun | **MIXIN** |
| | Moissonneuse en zone : `util.HarvestUtil.tryHarvestSingle(Level;BlockPos)Z` ; faux : `harvestByScytheType(Level;Player;BlockPos;ScytheType;)Z` | aucun | **MIXIN** → `false` |
| | **Sac à coffre** : `item.transporter.TileTransporterEmptyItem.gatherTileEntity(BlockPos;Player;Level;BlockEntity)V` emporte un coffre **avec son contenu** ; déclenché par `PacketChestSack`, aucun contrôle serveur lu | aucun | **MIXIN** annulé |
| | Échange de blocs : `item.builder.PacketSwapBlock.lambda$handle$0`, `item.random.PacketRandomize.lambda$handle$0` | aucun | **MIXIN** annulé |
| Little Logistics | `VesselEntity.travel` casse les nénuphars | aucun | INCERTAIN, mineur |
| Mystical Agriculture | Moissonneuse `HarvesterTileEntity.tick` ; labour et chemin en zone `TillingAOEAugment.tryTill`, `PathingAOEAugment.tryPath` ; minage en zone par `ForgeHooks.onBlockBreakEvent` (Cucumber) | aucun, sauf minage | **MIXIN** pour les deux `try…` → `false` et pour la moissonneuse ; minage : ÉVÉNEMENT |

## B.8 Outils de joueur

| Mod | Classe.méthode | Événement | Classement et refus |
|---|---|---|---|
| **Just Hammers** | `pro.mikey.justhammers.HammerItem.findAndBreakNearBlocks(BlockHitResult;BlockPos;ItemStack;Level;LivingEntity)V` | seulement `BlockEvent.BREAK` d'**Architectury**, puis `Level.destroyBlock` | **pas de BreakEvent Forge** : écouter aussi Architectury, ou MIXIN |
| Building Gadgets 2 | `util.EventHelpers.mayPlace`, `canBreak` | Break, Place, vrai joueur, mais à une **position relative** (constaté le 26/12) | **MIXIN** (pose, échange, annulation) |
| Construction Wand | `basics.WandUtil.placeBlock`, `removeBlock` | Break, Place | ÉVÉNEMENT (annulation sans événement, mineur) |
| FTB Ultimine, casse | `FTBUltimine.blockBroken` → `ServerPlayerGameMode.destroyBlock` par bloc | BreakEvent par bloc | ÉVÉNEMENT (branche feuilles inactive : mod « acceleratedd… » absent) |
| **FTB Ultimine, clic droit** | `RightClickHandlers.axeStripping`, `shovelFlattening`, `farmlandConversion`, `cropHarvesting` | aucun par bloc | **MIXIN** : filtrer `FTBUltiminePlayerData.cachedPositions()Ljava/util/Collection;` ou à la fin de `updateBlocks` |
| Apotheosis | `util.BlockUtil.breakExtraBlock(ServerLevel;BlockPos;ItemStack;UUID)Z` | BreakEvent, UUID réel | ÉVÉNEMENT |
| Quark, pickarang | `AbstractPickarang.onHitBlock` | BreakEvent | ÉVÉNEMENT |
| Quark, aimants et flèche-torche | `MagnetBlock.triggerEvent`, `TorchArrow.onHitBlock` | aucun | **MIXIN** |
| **Supplementaries, canon** | `common.misc.explosion.CannonBallExplosion.m_46061_()V` / `m_46075_(Z)V` | **ni Start ni Detonate** | **MIXIN** : `destroyBlockNoEffects(…)Z` → `false` |
| Supplementaries, fronde, brique, flèche-corde | `SlingshotProjectileEntity.m_8060_`, `ThrowableBrickEntity.breakGlass(BlockPos;I;Player)V`, `RopeArrowEntity.m_8060_` | contrôle de Flan seulement | **MIXIN** annulé |
| Supplementaries, bombe, poudre | `BombExplosion`, `GunpowderExplosion` | Detonate | ÉVÉNEMENT |
| **Wizardry Redux** | casse : `com.binaris.wizardry.api.content.util.BlockUtil.canBreak` ; pose : `canPlaceBlock(LivingEntity;Level;BlockPos)Z` | BreakEvent ; pose : aucun | casse : ÉVÉNEMENT ; pose : **MIXIN** → `false` |
| | hors de ce point : `MagicFireballEntity.onHitBlock`, `IceChargeEntity.freezeNearbyBlocks`, `Cobwebs`, `ConjureBlock`, `SpectralPathway` | aucun | **MIXIN** un par un, priorité basse |
| Rebouche-trous (`hole_filler_mod`) | `entities.EntityThrowableHoleFillerBase.m_8060_(BlockHitResult)V`, variantes Dark, Light, BalancedSlice ; propagation `TileHoleFillerBase` | aucun | **MIXIN** annulé, et par position (`TakeAndPlace`) |
| Rechiseled | `ChiselItem.canChiselBlock` | BreakEvent | ÉVÉNEMENT |
| Block Swapper, Mowzie's (géomancie) | agissent dans `RightClickBlock` | clic | ÉVÉNEMENT, à condition d'annuler en priorité **HIGHEST** (`SwapperInteraction.swapperMainHandInteraction` est lui-même un écouteur) |
| Enhanced Enchanting | `procedures.BlockBrokenProcedure` (casse voisine), `ExplosiveFallDoProcedure` (`Level.explode`) | casse : aucun | INCERTAIN |
| SecurityCraft | mines : `Level.explode` ; pistons renforcés : `ReinforcedPistonBaseBlock.triggerEvent` poste `PistonEvent.Pre` ; démonteur : ses propres blocs | oui | ÉVÉNEMENT (`UniversalBlockReinforcerItem.convertBlock` : INCERTAIN) |
| WorldEdit, BuildEdit, CustomNPCs | outils d'administration | — | hors sujet : réserver aux opérateurs |

## B.9 Monstres

`EntityMobGriefingEvent` suffit quand le mod l'interroge. Lire seulement la règle de jeu `mobGriefing` ne poste **rien**.

| Mod | Avec événement | Sans événement |
|---|---|---|
| Alex's Mobs | Bison, Cachalot, Laviathan, VoidWorm, WarpedMosco, éléphant, gorille, grizzly, fourmi, tamanoir, raton (coffres) | `RockyRoller.earthquake`, `CrowAICircleCrops.destroyCrop` (règle seule), `Orca.breakBlock`, **`MantisShrimpAIBreakBlocks.breakBlock` (sur ordre d'un joueur)**, `Mungus`, `EndergradeAIBreakFlowers` |
| Mutant Monsters | golem de neige, araignée-cochon, enderman, blocs lancés | **`fuzs.mutantmonsters.core.SeismicWave.affectBlocks(Level;Entity)V`** (règle seule), `SkullSpirit.tick` |
| EnhancedAI | poissons d'argent | **`modules.mobs.miner.MineTowardsTargetGoal.m_8036_()Z`** (`canUse`) : des mobs **creusent vers leur cible**, règle seule → **MIXIN** `false`, et filtre dans `m_8037_()V` (`tick`) ; toiles `ThrowingWeb.applyWeb` |
| Fossil | — | `Prehistoric.breakBlock` (règle seule), `EatBlockGoal.tick` |
| Illager Invasion | — | `Inquisitor.aiStep` (règle seule), feu `SetMagicFireUtil.trySetFire` |
| Monster Expansion | `RakothRollGoal` | `IgnathosFuelGoal.breakAndGrabBlock`, `SupercooledOrbEntity.freezeGround` |
| Born in Chaos | explosions (`Level.explode`) | flaques, neige, toiles : dizaines de `*Procedure.execute`, aucun point central |
| ArPhEx | explosions ; `ExtraProceduresSupport.prepareShapedBlockBlast` (Start et Detonate) | `MothTick`, `LocustTick`, `CrabConstrictor`, `SpiderInfestor`, `SolfTick` (règle seule) |
| Mowzie's Mobs | — | `EntityBlockSwapper.swapBlock` : remplacement **temporaire**, restauré ; mineur |

Fait : **MIXIN** pour EnhancedAI, SeismicWave et la crevette-mante ; depuis le 26/12, la règle `mobGriefing` répond selon le Domaine, et 52 classes qui
n'interrogent rien sont gardées par leur nom (détail : `m19-banc.md`).

## B.10 Vanilla et Forge

| Cas | Porte | Classement et refus |
|---|---|---|
| Pistons | `ForgeEventFactory.onPistonMovePre` → `PistonEvent.Pre` **annulable**, `getStructureHelper()` donne `getToPush()` et `getToDestroy()` après `resolve()` | ÉVÉNEMENT : **pas besoin du mixin de FTB**. Exception : la lentille de force de Botania appelle le déplacement directement (B.6) |
| **Eau et liquides moddés** | `FlowingFluid.canSpreadTo` `m_75977_(BlockGetter;BlockPos source;BlockState;Direction;BlockPos cible;BlockState;FluidState;Fluid)Z`, appelé avant chaque `spreadTo` | **MIXIN** → `false` |
| Lave | `LavaFluid.spreadTo` et `randomTick` : `FluidPlaceBlockEvent` seulement pour la pierre et le feu créés ; l'écoulement lui-même n'en a pas | **MIXIN** ci-dessus, et événement pour le feu |
| Feu | `FireBlock.tryCatchFire` et `tick` : aucun événement. Le pack coupe `doFireTick` : `nofirespread` exécute `gamerule doFireTick false` au chargement | LIMITÉ tant que la règle reste fausse ; sinon **MIXIN** |
| Foudre | `LightningBolt.spawnFire` `m_20870_(I)V` | mineur |
| Distributeur (seau, briquet, TNT…), dropper | `DispenserBlock.dispenseFrom` `m_5824_(ServerLevel;BlockPos)V` : aucun événement ni joueur ; redéfini par `DropperBlock`, qui **insère dans l'inventaire voisin** (`dropperInsertHook`) : viser les deux classes | **MIXIN** annulé si la case visée est étrangère |
| Bloc qui tombe (canon à sable) | `FallingBlockEntity.tick` `m_8119_()V` → `Level.setBlock`, sans événement | **MIXIN** facultatif |
| Canne à pêche (tire animaux et objets) | `FishingHook.pullEntity` `m_150155_(Entity)V` | **MIXIN** annulé |
| Perle de l'Ender | `EntityTeleportEvent.EnderPearl` | ÉVÉNEMENT |
| Poudre d'os | `BonemealEvent` | ÉVÉNEMENT |
| Projectiles contre cadres et supports | `Entity.hurt` d'une entité non vivante : pas de `LivingAttackEvent` | `ProjectileImpactEvent` (non vérifié ici) ou MIXIN |
| Animaux et villageois | `LivingAttackEvent`, `AttackEntityEvent` | ÉVÉNEMENT |

---

# Partie C — Ce que FTB Chunks 2001.3.9 protège vraiment

Comportement décrit, aucun code repris.

## C.1 Écoute

- Par Architectury (`FTBChunks.<init>`) : clic gauche et droit sur un bloc, clic droit d'un objet, interaction avec une entité, piétinement, casse, pose, seau rempli, attaque d'entité, dégâts
  vivants (JcJ seulement), explosion (Detonate), apparition d'entité, changement de section ou de dimension.
- Par Forge (`FTBChunksForge`) : `EntityInteractSpecific`, `EntityMobGriefingEvent`.
- Mixins serveur : `PistonBaseBlock`, `ArmorStand`, `ChunkMap`, `Biome`, `BlockState`. Client : `ClientPacketListener`, `Gui`, `Util`.

## C.2 Règles

| Sujet | Comportement |
|---|---|
| Décision | `ClaimedChunkManagerImpl.shouldPreventInteraction` : **autorise d'office si l'acteur n'est pas un `ServerPlayer`** (machine, mob, `null`) |
| Faux joueurs | réglage global `fake_players` (pack : `check`), puis par équipe : tous, même UUID qu'un joueur autorisé (vrai par défaut), ou liste de noms |
| Objet utilisé en l'air | refuse seulement le tag d'interdits, **à la position des yeux du joueur, pas à celle de la cible** |
| Entités | attaque : **non vivantes seulement**. Animaux et villageois **non protégés** |
| Explosions | retire les blocs protégés ; **les entités restent blessées**. Source inconnue protégée (`protect_unknown_explosions: true`) |
| Dégâts des mobs | seulement les types du tag `ftbchunks:entity_mob_griefing_blacklist` (= `minecraft:enderman`), selon le chunk **de l'entité**, pas du bloc |
| Pistons | compare l'équipe du piston à celle de chaque bloc poussé, détruit, et de l'arrivée |
| JcJ | `pvp_mode: "always"` dans le pack → aucun effet |

## C.3 Réglages du pack (`defaultconfigs/ftbchunks-world.snbt`)

`fake_players: check`, `max_claimed_chunks: 500`, `max_force_loaded_chunks: 25`, `piston_protection: true`, `protect_unknown_explosions: true`, `pvp_mode: always`, `no_wilderness: false`,
`max_idle_days_before_unclaim: 0`. Équipe par défaut : explosions refusées, mobs refusés, blocs, interactions et entités aux **alliés**, faux joueurs par UUID oui, `fake_players` non, chunks publics visibles.
Un second fichier, `defaultconfigs/ftbchunks/ftbchunks-world.snbt`, est un gabarit vide ; lequel est lu : **non établi** (le monde « New World » porte les valeurs du premier).

## C.4 Tags toujours autorisés ou interdits

| Tag `ftbchunks:` | Contenu |
|---|---|
| bloc `interact_whitelist` | établi, cloche, `#create:table_cloths`, `#tombstone:graves`, `#waystones:waystone`, `#waystones:sharestone`, `fwaystones…` ; Lootr ajoute `#lootr:interact_whitelist_blocks` |
| bloc `edit_whitelist` | `gravestone:gravestone` |
| entité `entity_interact_whitelist` | `corpse:corpse` |
| objet `right_click_blacklist` | seaux vide, d'eau et de lave, laisse, étiquette, potions jetable et persistante |
| objet `right_click_whitelist` | bouclier, fusée, carte |

→ À reprendre dans `skyzer_beyond:domain/always_interact` : **Lootr** (`#lootr:interact_whitelist_blocks`) serait sinon oublié.

## C.5 Ce que FTB Chunks ne protège **pas** (réponses aux « à relever » d'E5.2)

| Ligne d'E5.2 | FTB Chunks |
|---|---|
| Blesser animaux et villageois | **non** |
| Liquide et feu venus de l'extérieur | **non** |
| Engins de Create | déployeur : oui (faux joueur au nom du poseur) ; foreuse, scie, charrue, rouleau, assemblage, train : **non** |
| Aspirer ou pousser des objets | **non** |

S'y ajoutent : distributeurs, toute machine sans joueur, projectiles, entités prises dans une explosion, boulets de Create Big Cannons et de Supplementaries, MTS, Botania.

## C.6 Mods compagnons à retirer ou remplacer avec FTB

| Jar | Rôle lu |
|---|---|
| `ftbchunkscompatibility` 1.0.1 | un seul mixin, sur la fronde de Supplementaries (notre B.8 le remplace) |
| `Teams-Friendly-Fire` 0.2.0 | tir ami, dépend de FTB Teams |
| `FTB-Teams-Offline-Enabler` 1.0.0, `ftb-xmod-compat` 2.1.3, `ftbxaerocompat` 1.4.0 | dépendent de FTB |
| `nofirespread` 1.0.0 | **à garder** : pose `doFireTick false` |

---

# Points non établis

- Rien n'a été joué : le banc d'essai (E10) doit confirmer chaque ligne MIXIN et ÉVÉNEMENT retenue.
- IE (convoyeurs, tuyaux) et PackagedAuto : méthode exacte de transfert à un voisin.
- Identité transmise par les tourelles d'IE et la sentinelle de SecurityCraft lorsqu'elles blessent.
- MFFS : ordre entre `canProjectPos` et `onProject`.
- Retombées de Nuclear Science et retrait rapide de blocs par Voltaic (`WorldUtils.fastRemoveBlockExplosion`) : lien avec `ExplosionEvent`.
- Mods balayés par script seulement, sans lecture fine : Born in Chaos, ArPhEx, Fossil, Monster Expansion, Enhanced Enchanting, extensions mineures de Create.
