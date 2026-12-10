package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossContent;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossDirector;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossEntity;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossRegistry;
import fr.eriniumgroup.skyzer.world.miniboss.RestoredRuins;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Mini-boss errants (M14). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MiniBossGameTests {

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private MiniBossGameTests() {}

    private static MiniBossEntity spawn(GameTestHelper h) {
        h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        MiniBossEntity boss = MiniBossContent.AUTOMATON.get().create(h.getLevel());
        BlockPos at = h.absolutePos(AT);
        boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        boss.setNoAi(true);
        h.getLevel().addFreshEntity(boss);
        return boss;
    }

    @GameTest(template = "empty3x3x3", batch = "m14MiniMort", timeoutTicks = 200)
    public static void inscritAuRegistrePuisRetireALaMortSansRienAuSol(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "m14Mini");
        p.setGameMode(GameType.SURVIVAL);
        MiniBossEntity boss = spawn(h);
        MiniBossRegistry registry = MiniBossRegistry.get(h.getLevel().getServer());
        boolean registered = registry.contains(boss.getUUID());
        boss.invulnerableTime = 0;
        boss.hurt(p.damageSources().indirectMagic(p, p), 100_000);
        h.runAfterDelay(40, () -> {
            boolean gone = !registry.contains(boss.getUUID());
            int onGround = h.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(h.absolutePos(AT)).inflate(8)).size();
            TestPlayers.leave(p);
            h.assertTrue(registered, "mini-boss absent du registre");
            h.assertTrue(gone, "mini-boss resté au registre");
            h.assertTrue(onGround == 0, "butin au sol : " + onGround);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m14MiniAbandon")
    public static void unAbandonneEstRetire(GameTestHelper h) {
        MiniBossDirector.resetForTests();
        MiniBossEntity boss = spawn(h);
        long now = h.getLevel().getServer().overworld().getGameTime();
        // les joueurs factices des essais précédents restent à portée : spectateurs le temps de l'essai
        java.util.Map<net.minecraft.server.level.ServerPlayer, GameType> modes = new java.util.HashMap<>();
        for (net.minecraft.server.level.ServerPlayer p : java.util.List.copyOf(h.getLevel().players())) {
            modes.put(p, p.gameMode.getGameModeForPlayer());
            p.setGameMode(GameType.SPECTATOR);
        }
        MiniBossDirector.housekeeping(h.getLevel().getServer(), now);
        MiniBossDirector.housekeeping(h.getLevel().getServer(), now + 10_000);
        boolean removed = boss.isRemoved();
        modes.forEach(net.minecraft.server.level.ServerPlayer::setGameMode);
        boss.discard();
        MiniBossDirector.resetForTests();
        h.assertTrue(removed, "mini-boss sans spectateur conservé");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m14Restauration")
    public static void uneRuineNeSeRestaureQuUneFois(GameTestHelper h) {
        RestoredRuins ruins = RestoredRuins.get(h.getLevel().getServer());
        ChunkPos chunk = new ChunkPos(h.absolutePos(AT).offset(4096, 0, 4096));
        boolean first = ruins.markRestored(h.getLevel().dimension(), chunk);
        boolean second = ruins.markRestored(h.getLevel().dimension(), chunk);
        h.assertTrue(first && !second, "double restauration");
        h.succeed();
    }
}
