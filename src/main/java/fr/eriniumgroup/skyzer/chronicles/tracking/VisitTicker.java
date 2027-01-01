package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitBiomeObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitDimensionObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitStructureObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ZoneObjective;
import fr.eriniumgroup.skyzer.core.network.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
        service.reachAct(p, ChroniclesConfig.actOf(level.dimension().location()));
        BlockPos pos = p.blockPosition();
        if (!level.hasChunkAt(pos)) {
            return;
        }
        service.addProgress(p, ObjectiveType.VISIT_DIMENSION, level.dimension().location(), o -> matches(p, o), 1);
        service.addProgress(p, ObjectiveType.VISIT_BIOME, level.getBiome(pos).unwrapKey().map(ResourceKey::location).orElse(null),
                o -> matches(p, o), 1);
        // plusieurs quêtes peuvent viser la même structure : on ne la cherche qu'une fois
        Map<Object, Boolean> looked = new HashMap<>();
        service.addProgress(p, ObjectiveType.VISIT_STRUCTURE, null, o -> {
            VisitStructureObjective s = (VisitStructureObjective) o;
            return looked.computeIfAbsent(List.of(s.structure(), s.structureTag()), k -> matches(p, o));
        }, 1);
        service.addProgress(p, ObjectiveType.ZONE, null, o -> matches(p, o), 1);
    }

    /** Le joueur est-il à l'endroit demandé ? */
    static boolean matches(ServerPlayer p, Objective objective) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        if (objective instanceof VisitDimensionObjective d) {
            return d.dimension().equals(level.dimension().location());
        }
        if (objective instanceof VisitBiomeObjective b) {
            var holder = level.getBiome(pos);
            return b.biome().map(id -> holder.is(ResourceKey.create(Registries.BIOME, id))).orElse(false)
                    || b.biomeTag().map(tag -> holder.is(TagKey.create(Registries.BIOME, tag))).orElse(false);
        }
        if (objective instanceof ZoneObjective z) {
            return z.dimension().equals(level.dimension().location())
                    && p.distanceToSqr(z.x() + 0.5, z.y() + 0.5, z.z() + 0.5) <= (double) z.radius() * z.radius();
        }
        return objective instanceof VisitStructureObjective s && inStructure(level, pos, s);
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
