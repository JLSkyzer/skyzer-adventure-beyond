package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.boss.FinalBoss;
import fr.eriniumgroup.skyzer.space.city.boss.RuptureAltarBlockEntity;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Cité Figée (M17) : l'Écho de la Rupture. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CityBossGameTests {

    private CityBossGameTests() {}

    private static boolean tagged(EntityType<?> type, String namespace, String path) {
        return type.is(TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(namespace, path)));
    }

    @GameTest(template = "empty3x3x3", batch = "m17Boss")
    public static void laCouronneSeulementALaPremiereDefaite(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ServerPlayer p = TestPlayers.join(h, "m17Boss1");
        QuarterProgress.get(server).resetBoss(p.getUUID());
        int first = FinalBoss.extraLoot(server, p.getUUID()).size();
        FinalBoss.defeated(server, p.getUUID());
        int second = FinalBoss.extraLoot(server, p.getUUID()).size();
        TestPlayers.leave(p);
        EntityType<?> boss = CityContent.ECHO_OF_RUPTURE.get();
        h.assertTrue(first == 1 && second == 0, "couronne " + first + " puis " + second);
        h.assertTrue(tagged(boss, "forge", "bosses"), "pas dans forge:bosses");
        h.assertTrue(tagged(boss, "ad_astra", "lives_without_oxygen"), "l'Écho étouffe");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m17Autel")
    public static void autelFermeSansLesQuartiers(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, CityContent.RUPTURE_ALTAR.get());
        ServerPlayer p = TestPlayers.join(h, "m17Boss2");
        p.setGameMode(GameType.SURVIVAL);
        BlockPos abs = h.absolutePos(at);
        p.teleportTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5);
        WorldFlags.ENABLE_SPACE.set(true);
        WorldFlags.ENABLE_CITY.set(true);
        boolean summoned;
        try {
            RuptureAltarBlockEntity altar = (RuptureAltarBlockEntity) h.getBlockEntity(at);
            summoned = altar.summon(p);
        } finally {
            WorldFlags.ENABLE_CITY.set(false);
            WorldFlags.ENABLE_SPACE.set(false);
            h.setBlock(at, Blocks.AIR);
            TestPlayers.leave(p);
        }
        h.assertTrue(!summoned, "autel ouvert sans les quatre quartiers");
        h.succeed();
    }
}
