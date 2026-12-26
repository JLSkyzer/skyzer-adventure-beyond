package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mesure du critère 74 (E9.3) sur la copie du pack : 5 000 chunks liés, 20 joueurs qui bâtissent chez eux, chacun entouré
 * d'entonnoirs, d'eau et de bêtes. Spark enregistre 90 s dans un fichier local. Lancer : {@code /skzpacktests domain_charge}.
 */
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
public final class DomainLoad {

    private static final int BASE = 9000 * 16 + 8, SIDE = 24, PLAYERS = 20, GROUND = -60;

    private DomainLoad() {}

    @GameTest(templateNamespace = "skyzer_beyond", template = "empty3x3x3", batch = "domain_charge", timeoutTicks = 12_000)
    public static void domain_charge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        DomainService domains = DomainService.get(level.getServer());
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < PLAYERS; i++) {
            ServerPlayer p = TestPlayers.join(h, "Charge" + i);
            p.setGameMode(GameType.SURVIVAL);
            p.setInvulnerable(true);
            players.add(p);
        }
        int made = 0;
        for (int i = 0; i < 556; i++) {
            BlockPos at = new BlockPos(BASE + i % SIDE * 80, 100, BASE - (4 + i / SIDE) * 80);
            // les joueurs habitent des Domaines espacés : leurs vues ne se recouvrent presque pas
            boolean home = i % 27 == 0 && i / 27 < PLAYERS;
            UUID owner = home ? players.get(i / 27).getUUID() : new UUID(7, i);
            if (domains.staffGive(DomainOwner.player(owner), level, at).ok()) {
                made++;
            }
            if (home) {
                ServerPlayer p = players.get(i / 27);
                p.teleportTo(level, at.getX() + .5, GROUND, at.getZ() + .5, 0, 45);
                furnish(level, new BlockPos(at.getX(), GROUND, at.getZ()));
            }
        }
        int chunks = domains.all().stream().mapToInt(Domain::size).sum();
        if (made != 556 || chunks < 5_000) {
            throw new GameTestAssertException("chunks liés : " + chunks + " en " + made + " Domaines");
        }
        for (int t = 1; t <= 3_000; t++) {
            int tick = t;
            h.runAfterDelay(t, () -> live(level, players, tick));
        }
        h.runAfterDelay(1_000, () -> command(level, "spark profiler start --interval 1"));
        h.runAfterDelay(2_800, () -> command(level, "spark profiler stop --save-to-file"));
        h.runAfterDelay(2_801, () -> command(level, "spark tps"));
        h.runAfterDelay(3_100, () -> {
            players.forEach(TestPlayers::leave);
            domains.clearForTest();
            h.succeed();
        });
    }

    private static void command(ServerLevel level, String c) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(), c);
    }

    /** Une petite base : une ligne d'entonnoirs pleins, une source d'eau, six vaches. */
    private static void furnish(ServerLevel level, BlockPos o) {
        for (int i = 0; i < 12; i++) {
            level.setBlock(o.offset(i - 6, 1, 6), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST), 3);
        }
        if (level.getBlockEntity(o.offset(-6, 1, 6)) instanceof net.minecraft.world.Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                c.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            }
        }
        level.setBlock(o.offset(-8, 2, -6), Blocks.WATER.defaultBlockState(), 3);
        for (int i = 0; i < 6; i++) {
            EntityType.COW.spawn(level, o.offset(i - 3, 0, -3), net.minecraft.world.entity.MobSpawnType.COMMAND);
        }
    }

    /** Chaque joueur marche, pose un bloc puis le casse : cinq actions par seconde, plus qu'un vrai bâtisseur. */
    private static void live(ServerLevel level, List<ServerPlayer> players, int tick) {
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer p = players.get(i);
            int k = (tick + i) % 8;
            BlockPos at = BlockPos.containing(p.position()).offset(2, 0, 0);
            if (k == 0) {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 64));
                p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at.below()).add(0, .5, 0), Direction.UP, at.below(), false));
            } else if (k == 4) {
                p.gameMode.destroyBlock(at);
            }
        }
    }
}
