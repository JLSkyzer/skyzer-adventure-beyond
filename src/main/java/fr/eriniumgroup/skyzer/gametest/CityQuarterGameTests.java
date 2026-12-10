package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.space.city.quarter.Challenges;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterRewards;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;

/** Cité Figée (M17) : quartiers, récompenses et protection. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CityQuarterGameTests {

    private CityQuarterGameTests() {}

    private static ServerPlayer visitor(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        QuarterProgress.get(p.server).resetQuarter(p.getUUID(), Quarter.MARKET);
        return p;
    }

    @GameTest(template = "empty3x3x3", batch = "m17Recompense")
    public static void uneRecompenseParDelaiEtParJoueur(GameTestHelper h) {
        ServerPlayer a = visitor(h, "m17Quartier1");
        ServerPlayer b = visitor(h, "m17Quartier2");
        WorldFlags.ENABLE_SPACE.set(true);
        WorldFlags.ENABLE_CITY.set(true);
        long first;
        long again;
        boolean both;
        boolean saved;
        try {
            QuarterProgress progress = QuarterProgress.get(a.server);
            QuarterRewards.succeed(a, Quarter.MARKET);
            first = progress.peek(a.getUUID()).lastSuccess(Quarter.MARKET);
            QuarterRewards.succeed(a, Quarter.MARKET);
            again = progress.peek(a.getUUID()).lastSuccess(Quarter.MARKET);
            QuarterRewards.succeed(b, Quarter.MARKET);
            both = progress.peek(a.getUUID()).everDone.contains(Quarter.MARKET)
                    && progress.peek(b.getUUID()).everDone.contains(Quarter.MARKET)
                    && !QuarterRewards.available(a, Quarter.MARKET);
            saved = QuarterProgress.load(progress.save(new CompoundTag())).peek(a.getUUID()).everDone
                    .contains(Quarter.MARKET);
        } finally {
            WorldFlags.ENABLE_CITY.set(false);
            WorldFlags.ENABLE_SPACE.set(false);
            TestPlayers.leave(a);
            TestPlayers.leave(b);
        }
        h.assertTrue(first > 0 && again == first, "deux récompenses pendant le délai");
        h.assertTrue(both, "chaque joueur doit avoir la sienne");
        h.assertTrue(saved, "progression perdue à la sauvegarde");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m17Session")
    public static void reponseSansEcranOuvertIgnoree(GameTestHelper h) {
        ServerPlayer p = visitor(h, "m17Quartier3");
        WorldFlags.ENABLE_SPACE.set(true);
        WorldFlags.ENABLE_CITY.set(true);
        boolean done;
        try {
            JsonObject payload = new JsonObject();
            payload.addProperty("text", "réponse");
            Challenges.answer(p, payload);
            done = QuarterProgress.get(p.server).peek(p.getUUID()).everDone.contains(Quarter.MARKET);
        } finally {
            WorldFlags.ENABLE_CITY.set(false);
            WorldFlags.ENABLE_SPACE.set(false);
            TestPlayers.leave(p);
        }
        h.assertTrue(!done, "récompense sans écran ouvert");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m17Zone")
    public static void quartierNonModifiable(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, Blocks.STONE);
        BlockPos abs = h.absolutePos(at);
        ZoneService zones = ZoneService.get(h.getLevel().getServer());
        zones.put(new Zone("city_gametest", h.getLevel().dimension(), new BoundingBox(abs),
                EnumSet.of(ZoneFlag.NO_BUILD, ZoneFlag.NO_EXPLOSION)));
        ServerPlayer p = visitor(h, "m17Quartier4");
        boolean broke = p.gameMode.destroyBlock(abs);
        zones.remove("city_gametest");
        boolean kept = h.getLevel().getBlockState(abs).is(Blocks.STONE);
        h.setBlock(at, Blocks.AIR);
        TestPlayers.leave(p);
        h.assertTrue(!broke && kept, "le quartier se casse");
        h.succeed();
    }
}
