package fr.eriniumgroup.skyzer.world.guardian.compass;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.ResonanceLocator;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.guardian.GuardianConfig;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/** Boussole de résonance : le grand complexe le plus proche de la famille choisie, dans la dimension du joueur. */
public final class GuardianResonanceLocator implements ResonanceLocator {

    private static final List<String> FILTERS = List.of("all", "seve", "engrenage", "etoiles");

    /** La recherche vanilla coûte cher et ne trouve rien tant que les Ruines ne se génèrent pas. */
    private static final StructureLocator VANILLA = (level, tag, from, radius) -> {
        BlockPos born = WorldFlags.enabled(WorldFlags.RUINS) ? level.findNearestMapStructure(tag, from, radius, false) : null;
        BlockPos known = knownArena(level, tag, from);
        return known == null || born != null && flat(born, from) <= flat(known, from) ? born : known;
    };

    /** Un complexe posé par le staff n'est pas sur la grille du monde : son arène, elle, est inscrite au registre. */
    @Nullable
    private static BlockPos knownArena(ServerLevel level, TagKey<Structure> tag, BlockPos from) {
        return ArenaRegistry.get(level.getServer()).all().stream()
                .filter(a -> a.dim().equals(level.dimension()) && (tag.equals(tag("all")) || tag.equals(tag(a.order().id()))))
                .map(ArenaRegistry.ArenaInfo::pos).min(java.util.Comparator.comparingDouble(p -> flat(p, from))).orElse(null);
    }

    private static double flat(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static volatile StructureLocator structures = VANILLA;

    /** {@code null} rétablit la recherche vanilla. */
    public static void structureLocatorForTest(@Nullable StructureLocator l) {
        structures = l == null ? VANILLA : l;
    }

    public static TagKey<Structure> tag(String filter) {
        String path = "all".equals(filter) ? "guardian_complexes" : "guardian_complexes/" + filter;
        return TagKey.create(Registries.STRUCTURE, SkyzerBeyond.id(path));
    }

    @Nullable
    public static BlockPos find(ServerLevel level, String filter, BlockPos from) {
        String known = FILTERS.contains(filter) ? filter : "all";
        return structures.find(level, tag(known), from, GuardianConfig.COMPASS_RADIUS_CHUNKS.get());
    }

    @Override
    public Optional<GlobalPos> locate(ServerPlayer player, ItemStack compass, String filter) {
        ServerLevel level = player.serverLevel();
        BlockPos found = find(level, filter, player.blockPosition());
        return found == null ? Optional.empty() : Optional.of(GlobalPos.of(level.dimension(), found));
    }

    @Override
    public List<String> filters() {
        return FILTERS;
    }
}
