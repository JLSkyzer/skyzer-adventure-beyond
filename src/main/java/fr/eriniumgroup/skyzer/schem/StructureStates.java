package fr.eriniumgroup.skyzer.schem;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** Association générateur de chunks → état de structures du monde, pour que la génération sache où vanilla pose ses structures. */
public final class StructureStates {

    private static final Map<ChunkGenerator, ChunkGeneratorStructureState> STATES = Collections.synchronizedMap(new WeakHashMap<>());

    private StructureStates() {}

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            capture(level);
        }
    }

    public static void capture(ServerLevel level) {
        STATES.put(level.getChunkSource().getGenerator(), level.getChunkSource().getGeneratorState());
    }

    public static Optional<ChunkGeneratorStructureState> of(ChunkGenerator generator) {
        return Optional.ofNullable(STATES.get(generator));
    }
}
