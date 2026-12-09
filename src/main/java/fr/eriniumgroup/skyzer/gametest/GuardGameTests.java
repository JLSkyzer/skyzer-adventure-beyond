package fr.eriniumgroup.skyzer.gametest;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuardGameTests {

    private GuardGameTests() {}

    @GameTest(template = "empty3x3x3")
    public static void procheDansLaPortee(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "GuardProche");
        if (!Guard.near(p, h.absolutePos(new BlockPos(1, 2, 3)), 8.0)) {
            h.fail("bloc proche refusé");
        }
        if (Guard.near(p, h.absolutePos(new BlockPos(1, 2, 21)), 8.0)) {
            h.fail("bloc à 20 blocs accepté");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void autreDimensionRefusee(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "GuardDim");
        if (Guard.near(p, Level.NETHER, h.absolutePos(new BlockPos(1, 2, 1)), 8.0)) {
            h.fail("autre dimension acceptée");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void chunkNonChargeRefuseSansLeCharger(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "GuardChunk");
        BlockPos far = new BlockPos(3_000_000, 64, 3_000_000);
        if (Guard.near(p, far, 8.0)) {
            h.fail("chunk non chargé accepté");
        }
        if (p.serverLevel().hasChunkAt(far)) {
            h.fail("le garde a chargé le chunk");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void fauxJoueurRefuse(GameTestHelper h) {
        ServerPlayer real = TestPlayers.join(h, "GuardReel");
        var fake = FakePlayerFactory.get(h.getLevel(), new GameProfile(real.getUUID(), "GuardReel"));
        if (Guard.realPlayer(fake)) {
            h.fail("faux joueur accepté");
        }
        if (!Guard.realPlayer(real)) {
            h.fail("vrai joueur refusé");
        }
        TestPlayers.leave(real);
        h.succeed();
    }
}
