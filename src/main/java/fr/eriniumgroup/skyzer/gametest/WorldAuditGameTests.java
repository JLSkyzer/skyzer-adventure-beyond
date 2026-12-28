package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import fr.eriniumgroup.skyzer.schem.SchemPiece;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.boss.EchoOfRupture;
import fr.eriniumgroup.skyzer.space.city.boss.FinalBoss;
import fr.eriniumgroup.skyzer.space.city.event.FrostStormEvent;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import fr.eriniumgroup.skyzer.space.equipment.ThermalProtection;
import fr.eriniumgroup.skyzer.space.event.MeteorImpact;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.space.system.SpaceLandings;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaState;
import fr.eriniumgroup.skyzer.world.guardian.compass.GuardianResonanceLocator;
import fr.eriniumgroup.skyzer.world.miniboss.RestoredRuins;
import fr.eriniumgroup.skyzer.world.miniboss.RuinRestorationTracker;
import fr.eriniumgroup.skyzer.world.mount.GliderHarnessItem;
import fr.eriniumgroup.skyzer.world.mount.SkyGlider;
import fr.eriniumgroup.skyzer.world.ruin.RuinAwakening;
import fr.eriniumgroup.skyzer.world.ruin.RuinKey;
import fr.eriniumgroup.skyzer.world.ruin.RuinTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Corrections de l'audit : Ruines, Gardiens, espace et Cité. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorldAuditGameTests {

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private WorldAuditGameTests() {}

    private static ServerPlayer survivor(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        return p;
    }

    /** /tpa et ses semblables ne mènent sur la Lune que celui qui s'y est déjà posé ; un warp du staff y mène toujours. */
    @GameTest(template = "empty3x3x3", batch = "a7Lune", timeoutTicks = 100)
    public static void laLuneSeGagneEnFusee(GameTestHelper h) {
        ServerPlayer p = survivor(h, "a7Lune");
        TeleportService.resetForTests();
        TeleportTarget moon = new TeleportTarget(SkyzerDimensions.SKYZER_MOON, new Vec3(0, 90, 0), 0, 0);
        SpaceLandings landings = SpaceLandings.get(p.server);
        h.runAfterDelay(10, () -> {
            boolean stranger = TeleportService.start(p, moon, "tpa_accept", true);
            TeleportService.resetForTests();
            boolean staff = TeleportService.start(p, moon, "warp", true);
            TeleportService.resetForTests();
            landings.landed(p.getUUID(), SkyzerDimensions.SKYZER_MOON);
            boolean pilot = TeleportService.start(p, moon, "tpa_accept", true);
            boolean orbit = landings.mayJump(p.getUUID(), SkyzerDimensions.SKYZER_MOON_ORBIT);
            TeleportService.resetForTests();
            TestPlayers.leave(p);
            h.assertTrue(!stranger, "la Lune sans fusée");
            h.assertTrue(staff, "warp du staff refusé");
            h.assertTrue(pilot, "refusé à qui s'y est posé");
            h.assertTrue(!orbit, "un atterrissage ouvre une autre dimension");
            h.assertTrue(!SpaceLandings.needsRocket(h.getLevel().dimension()), "le monde normal demande une fusée");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "a7Givre", timeoutTicks = 200)
    public static void laTempeteNeGeleRienSousUnToit(GameTestHelper h) {
        ServerPlayer p = survivor(h, "a7Givre");
        // sans combinaison, c'est le froid d'Ad Astra qui blesse : la tempête s'ajoute à partir d'une combinaison simple
        SpaceEquipment suit = SpaceEquipment.of(p).orElseThrow(() -> new AssertionError("capacité absente"));
        BuiltInRegistries.ITEM.getTagOrEmpty(Space.FREEZE_ARMOR).forEach(item -> {
            for (int slot = 0; slot < suit.items().getSlots(); slot++) {
                if (suit.items().getStackInSlot(slot).isEmpty() && suit.accepts(slot, new ItemStack(item))
                        && !item.value().getDescriptionId().contains("fusion")) {
                    suit.items().setStackInSlot(slot, new ItemStack(item));
                    return;
                }
            }
        });
        BlockPos roof = AT.above(4);
        // trois secondes d'invulnérabilité à l'arrivée
        h.runAfterDelay(80, () -> {
            float full = p.getHealth();
            int cold = ThermalProtection.coldLevel(p);
            h.setBlock(roof, Blocks.STONE);
            FrostStormEvent.chill(p);
            float under = p.getHealth();
            h.setBlock(roof, Blocks.AIR);
            FrostStormEvent.chill(p);
            float outside = p.getHealth();
            TestPlayers.leave(p);
            h.assertTrue(cold == 1, "combinaison simple mal portée : niveau " + cold);
            h.assertTrue(under == full, "gelé sous un toit : " + under);
            h.assertTrue(outside < full, "la tempête ne blesse plus dehors");
            h.succeed();
        });
    }

    /** Hors de l'arène, et sans tireur, les coups ne comptent pas ; dedans, si. */
    @GameTest(template = "empty3x3x3", batch = "a7Bouclier", timeoutTicks = 200)
    public static void lEchoIgnoreCeQuiVientDAilleurs(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h, "a7Bouclier");
        EchoOfRupture echo = CityContent.ECHO_OF_RUPTURE.get().create(level);
        BlockPos at = h.absolutePos(AT);
        echo.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(echo);
        echo.bindArena(at);
        Arrow orphan = new Arrow(level, at.getX(), at.getY() + 1, at.getZ());
        Arrow far = new Arrow(level, p);
        boolean fromNobody = echo.hurt(level.damageSources().arrow(orphan, null), 10);
        p.absMoveTo(at.getX() + EchoOfRupture.ARENA_RADIUS + 5, at.getY(), at.getZ());
        boolean fromFar = echo.hurt(level.damageSources().arrow(far, p), 10);
        p.absMoveTo(at.getX() + 3, at.getY(), at.getZ());
        echo.invulnerableTime = 0;
        boolean fromNear = echo.hurt(level.damageSources().arrow(far, p), 10);
        echo.discard();
        TestPlayers.leave(p);
        h.assertTrue(!fromNobody, "blessé par une flèche sans tireur");
        h.assertTrue(!fromFar, "blessé depuis l'extérieur");
        h.assertTrue(fromNear, "invulnérable dans son arène");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "a7Butin")
    public static void leButinCompletDeLEchoUneFoisParJour(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        UUID id = UUID.randomUUID();
        ResourceLocation first = FinalBoss.lootTable(server, id);
        FinalBoss.defeated(server, id);
        ResourceLocation again = FinalBoss.lootTable(server, id);
        QuarterProgress.get(server).markBossLoot(id, System.currentTimeMillis() - 25 * 3_600_000L);
        ResourceLocation nextDay = FinalBoss.lootTable(server, id);
        h.assertTrue(first.getPath().equals("entities/echo_of_rupture") && nextDay.equals(first), "butin complet : " + first + ", " + nextDay);
        h.assertTrue(again.getPath().equals("entities/echo_of_rupture_repeat"), "second butin : " + again);
        for (ResourceLocation table : List.of(first, again)) {
            h.assertTrue(server.getLootData().getLootTable(table) != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "table absente : " + table);
        }
        h.succeed();
    }

    /** L'arène ne se mine pas, le reste de la Ruine si ; sans cœur, plus rien n'est gardé. */
    @GameTest(template = "empty3x3x3", batch = "a7Arene")
    public static void lAreneNeSeMinePas(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ArenaRegistry registry = ArenaRegistry.get(level.getServer());
        BlockPos core = h.absolutePos(AT);
        ServerPlayer p = survivor(h, "a7Arene");
        registry.register(new ArenaRegistry.ArenaInfo(level.dimension(), core, SkyzerOrder.SEVE, ArenaState.READY, 0));
        BlockPos floor = core.offset(2, -1, 0);
        level.setBlockAndUpdate(floor, Blocks.DIRT.defaultBlockState());
        boolean inside = TerrainGuard.noBuild(level, floor) && TerrainGuard.noBuild(level, core.offset(-12, 8, 3));
        boolean outside = TerrainGuard.noBuild(level, core.offset(17, 0, 0)) || TerrainGuard.noBuild(level, core.offset(0, -8, 0));
        p.absMoveTo(core.getX() + 0.5, core.getY(), core.getZ() + 0.5);
        p.gameMode.destroyBlock(floor);
        boolean held = level.getBlockState(floor).is(Blocks.DIRT);
        registry.remove(level.dimension(), core);
        boolean freed = !TerrainGuard.noBuild(level, floor);
        p.gameMode.destroyBlock(floor);
        boolean broken = level.getBlockState(floor).isAir();
        level.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
        TestPlayers.leave(p);
        h.assertTrue(inside && held, "l'arène se démonte");
        h.assertTrue(!outside, "la garde déborde de l'arène");
        h.assertTrue(freed && broken, "gardée sans son cœur");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "a7Meteore")
    public static void leMeteoreEpargneUneBase(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(AT).above(40);
        var ground = ForgeRegistries.BLOCKS.getValue(SkyzerBeyond.id("lunar_stone")).defaultBlockState();
        List<BlockPos> planks = List.of(at.east(), at.west());
        level.setBlockAndUpdate(at, ground);
        level.setBlockAndUpdate(at.north(), ground);
        planks.forEach(b -> level.setBlockAndUpdate(b, Blocks.OAK_PLANKS.defaultBlockState()));
        MeteorImpact.impact(level, at, level.random);
        boolean kept = planks.stream().allMatch(b -> level.getBlockState(b).is(Blocks.OAK_PLANKS));
        boolean dug = level.getBlockState(at.north()).isAir();
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-3, -3, -3), at.offset(3, 3, 3))) {
            level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
        }
        h.assertTrue(kept, "une base trouée par un météore");
        h.assertTrue(dug, "plus aucun cratère dans le sol lunaire");
        h.succeed();
    }

    /** Tombée toute seule près d'un joueur, une Sentinelle compte pour lui. */
    @GameTest(template = "empty3x3x3", batch = "a7Merite")
    public static void uneSentinelleTombeeSeuleCompte(GameTestHelper h) {
        ServerPlayer p = survivor(h, "a7Merite");
        LivingEntity dead = (LivingEntity) h.spawn(EntityType.IRON_GOLEM, AT);
        ServerPlayer near = RuinRestorationTracker.credited(h.getLevel(), dead, h.getLevel().damageSources().fall());
        dead.moveTo(dead.getX(), dead.getY() + 400, dead.getZ());
        ServerPlayer none = RuinRestorationTracker.credited(h.getLevel(), dead, h.getLevel().damageSources().fall());
        dead.discard();
        TestPlayers.leave(p);
        h.assertTrue(near != null, "personne n'a le mérite");
        h.assertTrue(none == null, "mérite donné à un joueur trop loin");
        h.succeed();
    }

    /** Désertée une semaine, une Ruine retrouve ses Sentinelles et peut être restaurée de nouveau. */
    @GameTest(template = "empty3x3x3", batch = "a7Reveil")
    public static void uneRuineDeserteeSeReveille(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(AT).above(60);
        ChunkPos chunk = new ChunkPos(at);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SkyzerBeyond.id("ruins/seve/medium"));
        SchemPiece piece = new SchemPiece("ruins/seve/medium_1", SchemLibrary.get("ruins/seve/medium_1").orElseThrow(), at, Rotation.NONE, Mirror.NONE);
        StructureStart start = new StructureStart(structure, chunk, 0, new PiecesContainer(List.of(piece)));
        RestoredRuins restored = RestoredRuins.get(level.getServer());
        RuinTracker tracker = new RuinTracker();
        RuinKey key = new RuinKey(level.dimension(), chunk);
        long week = 7 * 86_400_000L, now = System.currentTimeMillis();
        restored.markRestored(level.dimension(), chunk);
        boolean unknown = tracker.deserted(key, now, week);
        tracker.visited(key, now - week);
        boolean due = tracker.deserted(key, now, week);
        tracker.visited(key, now);
        boolean fresh = tracker.deserted(key, now, week);
        boolean woke = RuinAwakening.wake(level, start);
        boolean twice = RuinAwakening.wake(level, start);
        boolean again = restored.markRestored(level.dimension(), chunk);
        restored.forget(level.dimension(), chunk);
        List<LivingEntity> back = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, AABB.of(start.getBoundingBox()).inflate(4),
                e -> e.getType().is(RuinRestorationTracker.SENTINELS)));
        back.forEach(LivingEntity::discard);
        h.assertTrue(!unknown && due && !fresh, "attente mal comptée : " + unknown + " " + due + " " + fresh);
        h.assertTrue(woke && !back.isEmpty(), "aucune Sentinelle revenue");
        h.assertTrue(!twice, "Sentinelles doublées");
        h.assertTrue(again, "la Ruine réveillée ne se restaure plus");
        h.succeed();
    }

    /** Assis et harnaché, le Planeur se range puis ressort ailleurs, une seule fois, avec sa vie. */
    @GameTest(template = "empty3x3x3", batch = "a7Planeur")
    public static void lePlaneurSeRangeEtRessort(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer owner = survivor(h, "a7Planeur");
        SkyGlider glider = h.spawn(FaunaContent.SKY_GLIDER.get(), AT);
        glider.tame(owner);
        glider.equipSaddle(null);
        glider.setHealth(17);
        glider.setOrderedToSit(true);
        UUID id = glider.getUUID();
        owner.interactOn(glider, InteractionHand.MAIN_HAND);
        ItemStack harness = owner.getMainHandItem();
        boolean stored = glider.isRemoved() && GliderHarnessItem.isFilled(harness);
        ItemStack copy = harness.copy();
        BlockPos ground = h.absolutePos(AT).above(20);
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-1, 0, -1), ground.offset(1, 0, 1))) {
            level.setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
        }
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false);
        owner.gameMode.useItemOn(owner, level, harness, InteractionHand.MAIN_HAND, hit);
        SkyGlider out = level.getEntity(id) instanceof SkyGlider g ? g : null;
        boolean same = out != null && out.isSaddled() && !out.isOrderedToSit() && Math.round(out.getHealth()) == 17
                && owner.getUUID().equals(out.getOwnerUUID());
        boolean emptied = owner.getMainHandItem().isEmpty();
        owner.setItemInHand(InteractionHand.MAIN_HAND, copy);
        owner.gameMode.useItemOn(owner, level, copy, InteractionHand.MAIN_HAND, hit);
        int alive = level.getEntitiesOfClass(SkyGlider.class, new AABB(ground).inflate(6)).size();
        level.getEntitiesOfClass(SkyGlider.class, new AABB(ground).inflate(6)).forEach(SkyGlider::discard);
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-1, 0, -1), ground.offset(1, 0, 1))) {
            level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
        }
        TestPlayers.leave(owner);
        h.assertTrue(stored, "Planeur non rangé");
        h.assertTrue(same && emptied, "Planeur perdu ou harnais gardé");
        h.assertTrue(alive == 1, "Planeurs après une copie du harnais : " + alive);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "a7Boussole")
    public static void laBoussoleDitSiLeGardienSeRepose(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h, "a7Boussole");
        ArenaRegistry registry = ArenaRegistry.get(level.getServer());
        BlockPos core = h.absolutePos(AT).offset(5000, 0, 5000);
        GlobalPos near = GlobalPos.of(level.dimension(), core.offset(20, 0, 20));
        GuardianResonanceLocator locator = new GuardianResonanceLocator();
        boolean unknown = locator.describe(p, near).isEmpty();
        registry.register(new ArenaRegistry.ArenaInfo(level.dimension(), core, SkyzerOrder.ENGRENAGE, ArenaState.COOLDOWN, level.getGameTime() + 2400));
        String resting = key(locator, p, near);
        registry.setState(level.dimension(), core, ArenaState.READY, 0);
        String awaits = key(locator, p, near);
        registry.recordVictory(SkyzerOrder.ENGRENAGE, p.getUUID(), "a7Boussole", 1);
        String beaten = key(locator, p, near);
        registry.remove(level.dimension(), core);
        TestPlayers.leave(p);
        h.assertTrue(unknown, "arène inconnue décrite");
        h.assertTrue(resting.endsWith("resting") && awaits.endsWith("awaits") && beaten.endsWith("beaten"), resting + " " + awaits + " " + beaten);
        h.succeed();
    }

    private static String key(GuardianResonanceLocator locator, ServerPlayer p, GlobalPos at) {
        return locator.describe(p, at).map(c -> ((TranslatableContents) c.getContents()).getKey()).orElse("rien");
    }
}
