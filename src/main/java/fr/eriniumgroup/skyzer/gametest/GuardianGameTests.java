package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexCollections;
import fr.eriniumgroup.skyzer.codex.ResonanceCompassItem;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.schem.PlaceSettings;
import fr.eriniumgroup.skyzer.schem.PlacementTask;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import fr.eriniumgroup.skyzer.schem.SchemMarkers;
import fr.eriniumgroup.skyzer.schem.SchemPlacer;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.guardian.GuardianBoards;
import fr.eriniumgroup.skyzer.world.guardian.GuardianConfig;
import fr.eriniumgroup.skyzer.world.guardian.GuardianContent;
import fr.eriniumgroup.skyzer.world.guardian.GuardianEntity;
import fr.eriniumgroup.skyzer.world.guardian.GuardianFight;
import fr.eriniumgroup.skyzer.world.guardian.GuardianLoot;
import fr.eriniumgroup.skyzer.world.guardian.HeartItem;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaCoreBlockEntity;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaState;
import fr.eriniumgroup.skyzer.world.guardian.compass.GuardianResonanceLocator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.Tags;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Gardiens, arènes, butin et boussole (M15). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuardianGameTests {

    private static final BlockPos CORE = new BlockPos(1, 1, 1);

    private GuardianGameTests() {}

    private static ServerPlayer fighter(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        return p;
    }

    private static ArenaCoreBlockEntity core(GameTestHelper h) {
        return (ArenaCoreBlockEntity) h.getBlockEntity(CORE);
    }

    private static ArenaState state(GameTestHelper h) {
        return ArenaRegistry.get(h.getLevel().getServer()).get(h.getLevel().dimension(), h.absolutePos(CORE))
                .map(ArenaRegistry.ArenaInfo::state).orElse(null);
    }

    private static boolean holds(ServerPlayer p, Item item) {
        return p.getInventory().items.stream().anyMatch(s -> s.is(item));
    }

    private static boolean mailed(GameTestHelper h, UUID id, Item item) {
        return MailService.get(h.getLevel().getServer()).inbox(id).stream()
                .anyMatch(m -> m.items().stream().anyMatch(s -> s.is(item)));
    }

    private static GuardianEntity spawn(GameTestHelper h, SkyzerOrder order) {
        EntityType<? extends GuardianEntity> type = GuardianContent.type(order);
        GuardianEntity g = type.create(h.getLevel());
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        g.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        g.applyConfig();
        h.getLevel().addFreshEntity(g);
        return g;
    }

    /** Un coup sans armure, crédité au joueur. */
    private static void hit(GuardianEntity g, ServerPlayer p, float amount) {
        g.invulnerableTime = 0;
        g.hurt(p.damageSources().indirectMagic(p, p), amount);
    }

    private static void remove(GameTestHelper h) {
        h.setBlock(CORE, Blocks.AIR);
        h.getLevel().getEntitiesOfClass(GuardianEntity.class, new AABB(h.absolutePos(CORE)).inflate(32))
                .forEach(GuardianEntity::discard);
    }

    @GameTest(template = "empty3x3x3", batch = "m15Eveil", timeoutTicks = 200)
    public static void joueurReveilleLeGardien(GameTestHelper h) {
        WorldFlags.AWAKEN_GUARDIANS.set(true);
        h.setBlock(CORE, GuardianContent.ARENA_CORE.get());
        ServerPlayer p = fighter(h, "m15Eveil");
        h.runAfterDelay(45, () -> {
            boolean awake = core(h).guardian() != null && state(h) == ArenaState.ACTIVE;
            remove(h);
            TestPlayers.leave(p);
            WorldFlags.AWAKEN_GUARDIANS.set(false);
            h.assertTrue(awake, "Gardien non réveillé");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Sommeil", timeoutTicks = 400)
    public static void sansJoueurLeGardienDortPuisSeRetire(GameTestHelper h) {
        int reset = GuardianConfig.RESET_AFTER_EMPTY_TICKS.get();
        WorldFlags.AWAKEN_GUARDIANS.set(true);
        GuardianConfig.RESET_AFTER_EMPTY_TICKS.set(100);
        h.setBlock(CORE, GuardianContent.ARENA_CORE.get());
        ServerPlayer p = fighter(h, "m15Sommeil");
        h.runAfterDelay(45, () -> {
            TestPlayers.leave(p);
            h.runAfterDelay(45, () -> {
                GuardianEntity g = core(h).guardian();
                h.assertTrue(g != null && g.isNoAi(), "Gardien non endormi");
                h.runAfterDelay(120, () -> {
                    boolean gone = core(h).guardian() == null && g.isRemoved() && state(h) == ArenaState.READY;
                    remove(h);
                    WorldFlags.AWAKEN_GUARDIANS.set(false);
                    GuardianConfig.RESET_AFTER_EMPTY_TICKS.set(reset);
                    h.assertTrue(gone, "Gardien non retiré");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Victoire", timeoutTicks = 200)
    public static void victoireArmeLeDelaiEtRecompense(GameTestHelper h) {
        double chance = GuardianConfig.RELIC_CHANCE.get();
        WorldFlags.AWAKEN_GUARDIANS.set(true);
        GuardianConfig.RELIC_CHANCE.set(1.0);
        h.setBlock(CORE, GuardianContent.ARENA_CORE.get());
        ServerPlayer p = fighter(h, "m15Victoire");
        h.runAfterDelay(45, () -> {
            GuardianEntity g = core(h).guardian();
            h.assertTrue(g != null, "Gardien non réveillé");
            hit(g, p, 100_000);
            boolean cooling = state(h) == ArenaState.COOLDOWN;
            boolean heart = holds(p, HeartItem.of(SkyzerOrder.SEVE));
            boolean fragment = holds(p, CodexContent.FRAGMENT.get());
            boolean recorded = ArenaRegistry.get(h.getLevel().getServer()).everDefeated(SkyzerOrder.SEVE);
            remove(h);
            TestPlayers.leave(p);
            WorldFlags.AWAKEN_GUARDIANS.set(false);
            GuardianConfig.RELIC_CHANCE.set(chance);
            h.assertTrue(cooling, "arène sans délai de réarmement");
            h.assertTrue(heart && fragment, "butin incomplet : cœur " + heart + ", fragment " + fragment);
            h.assertTrue(recorded, "victoire non inscrite");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Reprise")
    public static void arenaActiveRevientPreteApresRechargement(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ArenaRegistry.get(level.getServer()).register(new ArenaRegistry.ArenaInfo(level.dimension(),
                h.absolutePos(CORE), SkyzerOrder.SEVE, ArenaState.ACTIVE, 0));
        h.setBlock(CORE, GuardianContent.ARENA_CORE.get());
        h.runAfterDelay(30, () -> {
            ArenaState after = state(h);
            remove(h);
            h.assertTrue(after == ArenaState.READY, "état : " + after);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Souffle")
    public static void explosionNeCassePasLeCoeur(GameTestHelper h) {
        h.setBlock(CORE, GuardianContent.ARENA_CORE.get());
        BlockPos at = h.absolutePos(CORE);
        h.getLevel().explode(null, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 4f, Level.ExplosionInteraction.TNT);
        h.assertTrue(h.getBlockState(CORE).is(GuardianContent.ARENA_CORE.get()), "cœur soufflé");
        remove(h);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Dormant")
    public static void gardienDormantInvulnerableEtNonSauvegarde(GameTestHelper h) {
        GuardianEntity g = spawn(h, SkyzerOrder.SEVE);
        g.setDormant(true);
        float health = g.getHealth();
        boolean hurt = g.hurt(h.getLevel().damageSources().magic(), 50);
        h.assertTrue(!hurt && g.getHealth() == health, "Gardien dormant blessé");
        h.assertTrue(!g.shouldBeSaved(), "Gardien sauvegardé");
        g.discard();
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Phases")
    public static void phasesSuiventLaVie(GameTestHelper h) {
        GuardianEntity g = spawn(h, SkyzerOrder.ENGRENAGE);
        g.setHealth(g.getMaxHealth() * 0.5f);
        h.runAfterDelay(3, () -> {
            h.assertTrue(g.phase() == 1, "phase à 50 % : " + g.phase());
            g.setHealth(g.getMaxHealth() * 0.3f);
            h.runAfterDelay(3, () -> {
                int phase = g.phase();
                g.discard();
                h.assertTrue(phase == 2, "phase à 30 % : " + phase);
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Mort")
    public static void pasDeButinAuSol(GameTestHelper h) {
        AABB zone = new AABB(h.absolutePos(CORE)).inflate(8);
        h.getLevel().getEntitiesOfClass(ItemEntity.class, zone).forEach(ItemEntity::discard);
        GuardianEntity g = spawn(h, SkyzerOrder.SEVE);
        g.kill();
        h.runAfterDelay(30, () -> {
            h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, zone).isEmpty(), "objets au sol");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void gardiensDansForgeBosses(GameTestHelper h) {
        for (SkyzerOrder order : SkyzerOrder.values()) {
            h.assertTrue(GuardianContent.type(order).is(Tags.EntityTypes.BOSSES), order + " absent de forge:bosses");
        }
        h.succeed();
    }

    /** A inflige 99 %, C 1 % puis le dernier coup : A seul est participant. */
    @GameTest(template = "empty3x3x3", batch = "m15Voleur")
    public static void voleurDeDernierCoupSansButin(GameTestHelper h) {
        ServerPlayer a = fighter(h, "m15VolA"), c = fighter(h, "m15VolC");
        GuardianEntity g = spawn(h, SkyzerOrder.SEVE);
        GuardianFight fight = new GuardianFight(g, GuardianLoot.settings(g));
        fight.tick(h.getLevel(), h.absolutePos(CORE));
        float effective = g.getMaxHealth() * 1.6f;
        hit(g, a, effective * 0.99f);
        hit(g, c, 100_000);
        List<UUID> rewarded = fight.finish(h.getLevel());
        boolean second = fight.finish(h.getLevel()).isEmpty();
        g.discard();
        TestPlayers.leave(a);
        TestPlayers.leave(c);
        h.assertTrue(rewarded.equals(List.of(a.getUUID())), "participants : " + rewarded);
        h.assertTrue(second, "butin distribué deux fois");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Absorbe")
    public static void coupAbsorbeNeCompteePas(GameTestHelper h) {
        ServerPlayer a = fighter(h, "m15Absorbe");
        GuardianEntity g = spawn(h, SkyzerOrder.SEVE);
        GuardianFight fight = new GuardianFight(g, GuardianLoot.settings(g));
        fight.tick(h.getLevel(), h.absolutePos(CORE));
        g.setAbsorptionAmount(1000);
        hit(g, a, g.getMaxHealth());
        boolean counted = fight.participants().contains(a.getUUID());
        fight.discard();
        g.discard();
        TestPlayers.leave(a);
        h.assertTrue(!counted, "dégâts absorbés comptés");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Paisible", timeoutTicks = 200)
    public static void pasDEveilEnPaisible(GameTestHelper h) {
        var server = h.getLevel().getServer();
        Difficulty difficulty = h.getLevel().getDifficulty();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        WorldFlags.AWAKEN_GUARDIANS.set(true);
        h.setBlock(CORE, GuardianContent.ARENA_CORE.get());
        ServerPlayer p = fighter(h, "m15Paisible");
        h.runAfterDelay(45, () -> {
            boolean asleep = core(h).guardian() == null;
            remove(h);
            TestPlayers.leave(p);
            WorldFlags.AWAKEN_GUARDIANS.set(false);
            server.setDifficulty(difficulty, true);
            h.assertTrue(asleep, "Gardien réveillé en Paisible");
            h.succeed();
        });
    }

    /** Joueur muré : le Gardien de mêlée finit par le frapper à travers l'abri. */
    @GameTest(template = "empty3x3x3", batch = "m15Abri", timeoutTicks = 500)
    public static void abriNeProtegePasDeLaRiposte(GameTestHelper h) {
        ServerPlayer p = fighter(h, "m15Abri");
        BlockPos feet = new BlockPos(1, 2, 1);
        BlockPos[] walls = {feet.north(), feet.south(), feet.east(), feet.west(), feet.north().above(),
                feet.south().above(), feet.east().above(), feet.west().above(), feet.above(2), feet.below()};
        for (BlockPos w : walls) {
            h.setBlock(w, Blocks.OBSIDIAN);
        }
        GuardianEntity g = spawn(h, SkyzerOrder.ENGRENAGE);
        BlockPos out = h.absolutePos(new BlockPos(4, 2, 1));
        g.moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 0, 0);
        float health = p.getHealth();
        h.succeedWhen(() -> {
            h.assertTrue(p.getHealth() < health, "joueur muré jamais touché");
            g.discard();
            TestPlayers.leave(p);
            for (BlockPos w : walls) {
                h.setBlock(w, Blocks.AIR);
            }
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Echelle")
    public static void echelleAppliqueeADeuxJoueurs(GameTestHelper h) {
        ServerPlayer a = fighter(h, "m15EchA"), b = fighter(h, "m15EchB");
        GuardianEntity g = spawn(h, SkyzerOrder.SEVE);
        GuardianFight fight = new GuardianFight(g, GuardianLoot.settings(g));
        fight.tick(h.getLevel(), h.absolutePos(CORE));
        float before = g.getHealth();
        hit(g, a, 10);
        float lost = before - g.getHealth();
        fight.discard();
        g.discard();
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.assertTrue(Math.abs(lost - 10 / 1.6f) < 0.05f, "perte : " + lost);
        h.succeed();
    }

    /** Un participant parti et un inventaire plein reçoivent leur butin au courrier. */
    @GameTest(template = "empty3x3x3", batch = "m15Courrier")
    public static void butinAuCourrierSiAbsentOuInventairePlein(GameTestHelper h) {
        ServerPlayer gone = fighter(h, "m15Parti"), full = fighter(h, "m15Plein");
        for (int i = 0; i < full.getInventory().items.size(); i++) {
            full.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
        }
        GuardianEntity g = spawn(h, SkyzerOrder.ENGRENAGE);
        GuardianFight fight = new GuardianFight(g, GuardianLoot.settings(g));
        fight.tick(h.getLevel(), h.absolutePos(CORE));
        float effective = g.getMaxHealth() * 1.6f;
        hit(g, gone, effective * 0.4f);
        hit(g, full, effective * 0.4f);
        TestPlayers.leave(gone);
        fight.finish(h.getLevel());
        g.discard();
        TestPlayers.leave(full);
        Item heart = HeartItem.of(SkyzerOrder.ENGRENAGE);
        h.assertTrue(mailed(h, gone.getUUID(), heart), "butin du déconnecté perdu");
        h.assertTrue(mailed(h, full.getUUID(), heart), "butin perdu avec un inventaire plein");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void marqueurEnregistreAuSetupCommun(GameTestHelper h) {
        h.assertTrue(SchemMarkers.isRegistered("arena_core"), "marqueur arena_core absent");
        for (SkyzerOrder order : SkyzerOrder.values()) {
            SchemFile file = SchemLibrary.get("ruins/" + order.id() + "/complex_1").orElseThrow();
            h.assertTrue(file.markers().stream().anyMatch(m -> m.type().equals("arena_core")
                    && m.data().getString("family").equals(order.id())), "complexe sans cœur : " + order.id());
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Complexe", timeoutTicks = 1200)
    public static void grandComplexeContientUnCoeurDArene(GameTestHelper h) {
        SchemFile file = SchemLibrary.get("ruins/seve/complex_1").orElseThrow();
        BlockPos origin = h.absolutePos(new BlockPos(0, 60, 0));
        PlacementTask task = SchemPlacer.place(h.getLevel(), file, origin, PlaceSettings.DEFAULT);
        h.succeedWhen(() -> {
            h.assertTrue(task.future().isDone(), "pose en cours");
            // la pose peut décaler l'origine : on cherche large
            int reach = Math.max(file.width(), file.length()) + 8;
            long cores = BlockPos.betweenClosedStream(origin.offset(-reach, -48, -reach), origin.offset(reach, 48, reach))
                    .filter(pos -> h.getLevel().getBlockState(pos).is(GuardianContent.ARENA_CORE.get())).count();
            h.assertTrue(cores == 1, "cœurs posés : " + cores);
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Boussole")
    public static void boussoleEcritLaCibleTrouvee(GameTestHelper h) {
        BlockPos found = new BlockPos(1234, 70, -567);
        GuardianResonanceLocator.structureLocatorForTest((level, tag, from, radius) -> found);
        ServerPlayer p = fighter(h, "m15Boussole");
        ItemStack compass = new ItemStack(CodexContent.RESONANCE_COMPASS.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, compass);
        compass.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        GuardianResonanceLocator.structureLocatorForTest(null);
        TestPlayers.leave(p);
        h.assertTrue(ResonanceCompassItem.target(compass) != null
                && ResonanceCompassItem.target(compass).pos().equals(found), "cible non écrite");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void collectionsDeM15Chargees(GameTestHelper h) {
        for (String id : new String[]{"resonance", GuardianLoot.CODEX_COLLECTION, "reliques_seve_lens",
                "reliques_breath_pearl", "reliques_wanderer_ring"}) {
            var collection = CodexCollections.get(id);
            h.assertTrue(collection.isPresent() && collection.get().fragments().size() == 3, "collection absente : " + id);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Pantheon")
    public static void pantheonListeLesPremiersVainqueurs(GameTestHelper h) {
        UUID first = UUID.randomUUID();
        ArenaRegistry registry = ArenaRegistry.get(h.getLevel().getServer());
        registry.recordVictory(SkyzerOrder.ETOILES, first, "m15Premier", 1_000);
        registry.recordVictory(SkyzerOrder.ETOILES, first, "m15Premier", 9_000);
        var top = GuardianBoards.top(h.getLevel().getServer(), SkyzerOrder.ETOILES, 10);
        h.assertTrue(!top.isEmpty() && top.get(0).player().equals(first) && top.get(0).value() == 1_000,
                "classement : " + top);
        h.assertTrue(top.stream().filter(e -> e.player().equals(first)).count() == 1, "doublon au classement");
        h.succeed();
    }
}
