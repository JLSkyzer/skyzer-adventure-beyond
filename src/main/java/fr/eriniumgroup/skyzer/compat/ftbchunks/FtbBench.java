package fr.eriniumgroup.skyzer.compat.ftbchunks;

import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import fr.eriniumgroup.skyzer.gametest.domain.BenchTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

/** FTB Chunks au banc d'essai : l'étalon à égaler (E10). */
public final class FtbBench implements BenchTerritory {

    @Override
    public String name() {
        return "FTB Chunks";
    }

    @Override
    public void protect(ServerPlayer owner, ServerLevel level, BlockPos center) {
        each(owner, level, center, (data, at) -> {
            ClaimResult r = data.claim(owner.createCommandSourceStack().withPermission(4), at, false);
            if (!r.isSuccess()) {
                throw new IllegalStateException("FTB Chunks refuse " + at + " : " + r);
            }
        });
    }

    @Override
    public void release(ServerPlayer owner, ServerLevel level, BlockPos center) {
        each(owner, level, center, (data, at) -> data.unclaim(owner.createCommandSourceStack().withPermission(4), at, false));
    }

    private static void each(ServerPlayer owner, ServerLevel level, BlockPos center, BiConsumer<ChunkTeamData, ChunkDimPos> action) {
        ChunkTeamData data = FTBChunksAPI.api().getManager().getOrCreateData(owner);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                action.accept(data, new ChunkDimPos(level.dimension(), (center.getX() >> 4) + dx, (center.getZ() >> 4) + dz));
            }
        }
    }
}
