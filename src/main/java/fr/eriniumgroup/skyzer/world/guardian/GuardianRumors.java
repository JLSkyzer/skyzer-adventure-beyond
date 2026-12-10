package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.spawn.tavern.Rumor;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorSource;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import fr.eriniumgroup.skyzer.world.guardian.compass.GuardianResonanceLocator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Rumeur « Gardien invaincu » : direction et distance approximatives depuis le spawn, jamais de coordonnées. */
public final class GuardianRumors implements RumorSource {

    /** Le repaire cherché dans le monde n'est recalculé qu'une fois par jour de jeu. */
    private record Lair(long day, @Nullable BlockPos pos) {
    }

    private final Map<SkyzerOrder, Lair> searched = new EnumMap<>(SkyzerOrder.class);

    @Override
    public String id() {
        return "guardian";
    }

    @Override
    public List<Rumor> rumors(ServerLevel level, BlockPos board, RandomSource random) {
        if (!WorldFlags.enabled(WorldFlags.GUARDIANS)) {
            return List.of();
        }
        ArenaRegistry registry = ArenaRegistry.get(level.getServer());
        BlockPos spawn = level.getSharedSpawnPos();
        List<Rumor> out = new ArrayList<>();
        for (SkyzerOrder order : SkyzerOrder.values()) {
            if (registry.everDefeated(order)) {
                continue;
            }
            Optional<BlockPos> known = registry.all().stream()
                    .filter(a -> a.order() == order && a.dim() == level.dimension())
                    .map(ArenaRegistry.ArenaInfo::pos)
                    .min((a, b) -> Double.compare(a.distSqr(spawn), b.distSqr(spawn)));
            BlockPos lair = known.orElseGet(() -> search(level, order, spawn));
            if (lair == null) {
                continue;
            }
            double dx = lair.getX() - spawn.getX(), dz = lair.getZ() - spawn.getZ();
            long distance = Math.max(250, ApproxDirection.roundDistance(Math.sqrt(dx * dx + dz * dz), 250));
            out.add(new Rumor(id(), Texts.tr("guardian.rumor.undefeated",
                    Texts.tr("guardian.name." + order.id()), distance,
                    net.minecraft.network.chat.Component.translatable(ApproxDirection.eightWind(dx, dz))), null, 0));
        }
        return out;
    }

    @Nullable
    private BlockPos search(ServerLevel level, SkyzerOrder order, BlockPos spawn) {
        long day = level.getGameTime() / 24_000;
        Lair cached = searched.get(order);
        if (cached == null || cached.day() != day) {
            cached = new Lair(day, GuardianResonanceLocator.find(level, order.id(), spawn));
            searched.put(order, cached);
        }
        return cached.pos();
    }
}
