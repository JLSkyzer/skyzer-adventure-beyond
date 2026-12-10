package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitBiomeObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitDimensionObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitStructureObjective;
import fr.eriniumgroup.skyzer.core.network.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Objectifs de visite : biome, dimension, pièce de structure à la position (aucun chunk n'est chargé). */
public final class VisitTicker {

    private VisitTicker() {}

    public static void tick(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(VisitTicker::check);
    }

    public static void check(ServerPlayer p) {
        if (!ChroniclesConfig.enabled() || !Guard.realPlayer(p) || p.isSpectator()) {
            return;
        }
        ChroniclesService service = ChroniclesService.get(p.server);
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        if (!level.hasChunkAt(pos)) {
            return;
        }
        service.addProgress(p, ObjectiveType.VISIT_DIMENSION,
                o -> ((VisitDimensionObjective) o).dimension().equals(level.dimension().location()), 1);
        service.addProgress(p, ObjectiveType.VISIT_BIOME, o -> {
            VisitBiomeObjective b = (VisitBiomeObjective) o;
            var holder = level.getBiome(pos);
            return b.biome().map(id -> holder.is(ResourceKey.create(Registries.BIOME, id))).orElse(false)
                    || b.biomeTag().map(tag -> holder.is(TagKey.create(Registries.BIOME, tag))).orElse(false);
        }, 1);
        service.addProgress(p, ObjectiveType.VISIT_STRUCTURE, o -> inStructure(level, pos, (VisitStructureObjective) o), 1);
    }

    private static boolean inStructure(ServerLevel level, BlockPos pos, VisitStructureObjective o) {
        if (o.structure().isPresent()) {
            StructureStart s = level.structureManager()
                    .getStructureWithPieceAt(pos, ResourceKey.create(Registries.STRUCTURE, o.structure().get()));
            return s.isValid();
        }
        return o.structureTag().map(tag -> level.structureManager()
                .getStructureWithPieceAt(pos, TagKey.create(Registries.STRUCTURE, tag)).isValid()).orElse(false);
    }
}
