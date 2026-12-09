package fr.eriniumgroup.skyzer.spawn.tavern;

import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.spawn.event.WorldEventRegistry;
import fr.eriniumgroup.skyzer.spawn.event.WorldEventStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** Rumeur « prochain événement » : nom et délai du plus proche événement prévu. */
public final class NextEventRumor implements RumorSource {

    @Override
    public String id() {
        return "next_event";
    }

    @Override
    public List<Rumor> rumors(ServerLevel level, BlockPos boardPos, RandomSource random) {
        List<Rumor> out = new ArrayList<>();
        WorldEventRegistry.statuses(level.getServer()).stream()
                .filter(s -> s.state() != WorldEventStatus.State.RUNNING && s.ticksUntilStart() > 0)
                .min(java.util.Comparator.comparingLong(WorldEventStatus::ticksUntilStart))
                .ifPresent(s -> {
                    Component name = Component.translatable("skyzer_beyond.event." + s.id().substring(s.id().indexOf(':') + 1));
                    out.add(new Rumor(id(), Texts.tr("rumor.next_event", name, Formats.duration(s.ticksUntilStart() * 50)), null, 0));
                });
        return out;
    }
}
