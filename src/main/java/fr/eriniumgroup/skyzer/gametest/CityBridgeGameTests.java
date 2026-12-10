package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.bridge.BridgeService;
import fr.eriniumgroup.skyzer.space.city.layout.BridgeSpan;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import fr.eriniumgroup.skyzer.space.city.quarter.CityState;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Cité Figée (M17) : ponts de lumière. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CityBridgeGameTests {

    private CityBridgeGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "m17Pont")
    public static void pontIncassableEtSansCollisionEteint(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, CityContent.LIGHT_BRIDGE_SEGMENT.get());
        BlockPos abs = h.absolutePos(at);
        ServerPlayer p = TestPlayers.join(h, "m17Pont");
        p.setGameMode(GameType.SURVIVAL);
        BlockState off = h.getLevel().getBlockState(abs);
        boolean empty = off.getCollisionShape(h.getLevel(), abs).isEmpty();
        float speed = off.getDestroyProgress(p, h.getLevel(), abs);
        h.setBlock(at, Blocks.AIR);
        TestPlayers.leave(p);
        h.assertTrue(empty, "un pont éteint porte");
        h.assertTrue(speed == 0, "pont cassable");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m17PontEtat")
    public static void pontAllumePersisteSansChargerDeChunk(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ServerLevel city = server.getLevel(SkyzerDimensions.FROZEN_CITY);
        h.assertTrue(city != null, "la Cité n'existe pas");
        BridgeSpan span = CityLayout.BRIDGES.get(0);
        boolean loaded = city.hasChunk(span.maxX() >> 4, span.maxZ() >> 4);
        BridgeService.light(server, span.id());
        CityState state = CityState.get(server);
        boolean kept = CityState.load(state.save(new CompoundTag())).isLit(span.id());
        boolean stillSame = city.hasChunk(span.maxX() >> 4, span.maxZ() >> 4) == loaded;
        BridgeService.unlight(server, span.id());
        h.assertTrue(kept, "l'état du pont ne survit pas à la sauvegarde");
        h.assertTrue(stillSame, "chunk chargé de force");
        h.succeed();
    }
}
