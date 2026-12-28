package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.spawn.tavern.Rumor;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorSource;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorText;
import fr.eriniumgroup.skyzer.spawn.tavern.TavernConfig;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import fr.eriniumgroup.skyzer.world.guardian.compass.GuardianResonanceLocator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repaire de chaque Gardien, vaincu ou non : direction et distance approximatives depuis le spawn, jamais de coordonnées. */
public final class GuardianRumors implements RumorSource {

    private final Map<SkyzerOrder, Optional<BlockPos>> searched = new EnumMap<>(SkyzerOrder.class);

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
            BlockPos lair = known(registry, level, order).or(() -> searched.getOrDefault(order, Optional.empty())).orElse(null);
            if (lair == null) {
                continue;
            }
            double dx = lair.getX() - spawn.getX(), dz = lair.getZ() - spawn.getZ();
            long distance = Math.max(250, ApproxDirection.roundDistance(Math.sqrt(dx * dx + dz * dz), 250));
            var name = Texts.tr("guardian.name." + order.id());
            out.add(new Rumor(id(), Texts.tr(registry.everDefeated(order) ? "guardian.rumor.defeated" : "guardian.rumor.undefeated",
                    name, distance, Component.translatable(ApproxDirection.eightWind(dx, dz))),
                    Texts.tr("guardian.rumor.precise", name, RumorText.bearing((int) dx, (int) dz, 15),
                            Math.max(50, ApproxDirection.roundDistance(Math.sqrt(dx * dx + dz * dz), 50))),
                    TavernConfig.RUMOR_PRECISE_COST.get()));
        }
        return out;
    }

    private static Optional<BlockPos> known(ArenaRegistry registry, ServerLevel level, SkyzerOrder order) {
        BlockPos spawn = level.getSharedSpawnPos();
        return registry.all().stream().filter(a -> a.order() == order && a.dim() == level.dimension())
                .map(ArenaRegistry.ArenaInfo::pos).min((a, b) -> Double.compare(a.distSqr(spawn), b.distSqr(spawn)));
    }

    /** Cherche les repaires encore inconnus ; vrai quand les trois réponses sont là. */
    @Override
    public boolean ready(ServerLevel level, BlockPos board) {
        if (!WorldFlags.enabled(WorldFlags.GUARDIANS)) {
            return true;
        }
        ArenaRegistry registry = ArenaRegistry.get(level.getServer());
        searched.clear();
        int wanted = 0;
        for (SkyzerOrder order : SkyzerOrder.values()) {
            if (known(registry, level, order).isEmpty()) {
                wanted++;
                GuardianResonanceLocator.find(level, order.id(), level.getSharedSpawnPos(), found -> searched.put(order, found));
            }
        }
        return searched.size() == wanted;
    }
}
