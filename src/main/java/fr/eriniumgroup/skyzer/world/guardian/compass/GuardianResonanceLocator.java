package fr.eriniumgroup.skyzer.world.guardian.compass;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.ResonanceLocator;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.guardian.GuardianConfig;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Boussole de résonance : le grand complexe le plus proche de la famille choisie, dans la dimension du joueur. */
public final class GuardianResonanceLocator implements ResonanceLocator {

    /** Un complexe et son arène se touchent. */
    private static final double SAME_COMPLEX = 96;
    private static final List<String> FILTERS = List.of("all", "seve", "engrenage", "etoiles");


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

    /** Réponse des essais, sinon {@code null}. */
    @Nullable
    private static volatile StructureLocator forTest;

    /** {@code null} rétablit la vraie recherche. */
    public static void structureLocatorForTest(@Nullable StructureLocator l) {
        forTest = l;
    }

    public static TagKey<Structure> tag(String filter) {
        String path = "all".equals(filter) ? "guardian_complexes" : "guardian_complexes/" + filter;
        return TagKey.create(Registries.STRUCTURE, SkyzerBeyond.id(path));
    }

    /** {@code then} reçoit la réponse tout de suite si elle est connue, sinon quelques instants plus tard. */
    public static void find(ServerLevel level, String filter, BlockPos from, Consumer<Optional<BlockPos>> then) {
        TagKey<Structure> tag = tag(FILTERS.contains(filter) ? filter : "all");
        int radius = GuardianConfig.COMPASS_RADIUS_CHUNKS.get();
        StructureLocator test = forTest;
        if (test != null) {
            then.accept(Optional.ofNullable(test.find(level, tag, from, radius)));
            return;
        }
        Consumer<Optional<BlockPos>> nearest = born -> {
            BlockPos known = knownArena(level, tag, from);
            then.accept(known == null || born.isPresent() && flat(born.get(), from) <= flat(known, from) ? born : Optional.of(known));
        };
        // rien à chercher tant que les Ruines ne se génèrent pas
        if (WorldFlags.enabled(WorldFlags.RUINS)) {
            ComplexSearch.find(level, tag, from, radius, nearest);
        } else {
            nearest.accept(Optional.empty());
        }
    }

    @Override
    public void locate(ServerPlayer player, ItemStack compass, String filter, Consumer<Optional<GlobalPos>> then) {
        ServerLevel level = player.serverLevel();
        find(level, filter, player.blockPosition(), found -> then.accept(found.map(p -> GlobalPos.of(level.dimension(), p))));
    }

    /** Une arène déjà visitée est connue : son Gardien se repose-t-il, ce joueur l'a-t-il déjà vaincu ? */
    @Override
    public Optional<Component> describe(ServerPlayer player, GlobalPos found) {
        ArenaRegistry registry = ArenaRegistry.get(player.server);
        ArenaRegistry.ArenaInfo arena = registry.all().stream()
                .filter(a -> a.dim().equals(found.dimension()) && flat(a.pos(), found.pos()) <= SAME_COMPLEX * SAME_COMPLEX)
                .min(java.util.Comparator.comparingDouble(a -> flat(a.pos(), found.pos()))).orElse(null);
        if (arena == null) {
            return Optional.empty();
        }
        Component name = Texts.tr("guardian.name." + arena.order().id());
        long rest = arena.cooldownUntil() - player.server.overworld().getGameTime();
        if (arena.state() == ArenaState.COOLDOWN && rest > 0) {
            return Optional.of(Texts.tr("codex.compass.resting", name, Formats.duration(rest * 50)));
        }
        boolean beaten = registry.firstVictories(arena.order()).stream().anyMatch(v -> v.player().equals(player.getUUID()));
        return Optional.of(Texts.tr(beaten ? "codex.compass.beaten" : "codex.compass.awaits", name));
    }

    @Override
    public List<String> filters() {
        return FILTERS;
    }
}
