package fr.eriniumgroup.skyzer.gametest;

import earth.terrarium.adastra.api.planets.PlanetApi;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Système Skyzer et Lune (M16). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpaceWorldGameTests {

    private SpaceWorldGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "m16Systeme")
    public static void lesQuatreDimensionsEtPlanetesExistent(GameTestHelper h) {
        var server = h.getLevel().getServer();
        for (var dim : java.util.List.of(SkyzerDimensions.SKYZER_MOON, SkyzerDimensions.SKYZER_MOON_ORBIT,
                SkyzerDimensions.FROZEN_CITY, SkyzerDimensions.FROZEN_CITY_ORBIT)) {
            h.assertTrue(server.getLevel(dim) != null, "dimension absente : " + dim.location());
            h.assertTrue(PlanetApi.API.getPlanet(dim) != null, "planète absente : " + dim.location());
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m16Epave")
    public static void uneEpaveNeDonneSonButinQuUneFois(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, SpaceContent.MESSENGER_WRECK.get());
        ServerPlayer p = TestPlayers.join(h, "m16Epave");
        BlockPos abs = h.absolutePos(at);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        h.getLevel().getBlockState(abs).use(h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        AABB around = new AABB(abs).inflate(5);
        int first = h.getLevel().getEntitiesOfClass(ItemEntity.class, around).size();
        h.getLevel().getBlockState(abs).use(h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        int second = h.getLevel().getEntitiesOfClass(ItemEntity.class, around).size();
        h.getLevel().getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
        boolean husk = h.getLevel().getBlockState(abs).is(SpaceContent.MESSENGER_WRECK_DEBRIS.get());
        h.setBlock(at, Blocks.AIR);
        TestPlayers.leave(p);
        h.assertTrue(first >= 1 && second == first && husk, "butin " + first + " puis " + second);
        h.succeed();
    }
}
