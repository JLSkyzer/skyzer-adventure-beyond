package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.spawn.tavern.Rumor;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorSource;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorText;
import fr.eriniumgroup.skyzer.spawn.tavern.TavernConfig;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/** Rumeur du Tableau : la Ruine non explorée la plus proche, par secteur et distance, jamais par coordonnées. */
public final class RuinRumorSource implements RumorSource {

    private final BiFunction<ServerLevel, BlockPos, Optional<RuinLocator.Found>> locator;

    public RuinRumorSource() {
        this(RuinLocator::nearestUnexplored);
    }

    public RuinRumorSource(BiFunction<ServerLevel, BlockPos, Optional<RuinLocator.Found>> locator) {
        this.locator = locator;
    }

    @Override
    public String id() {
        return "ruin";
    }

    @Override
    public List<Rumor> rumors(ServerLevel level, BlockPos board, RandomSource random) {
        if (!WorldFlags.enabled(WorldFlags.RUINS)) {
            return List.of();
        }
        return locator.apply(level, board).map(found -> {
            int dx = found.pos().getX() - board.getX(), dz = found.pos().getZ() - board.getZ();
            int distance = (int) Math.sqrt((double) dx * dx + (double) dz * dz);
            var vague = Texts.tr("rumor.ruin", Texts.tr("rumor.ruin.family." + found.family()),
                    Texts.tr("rumor.sector." + RumorText.sector(dx, dz)), Math.max(250, RumorText.roundTo(distance, 250)));
            var precise = Texts.tr("rumor.ruin.precise", RumorText.bearing(dx, dz, 15), Math.max(50, RumorText.roundTo(distance, 50)));
            return List.of(new Rumor(id(), vague, precise, TavernConfig.RUMOR_PRECISE_COST.get()));
        }).orElse(List.of());
    }
}
