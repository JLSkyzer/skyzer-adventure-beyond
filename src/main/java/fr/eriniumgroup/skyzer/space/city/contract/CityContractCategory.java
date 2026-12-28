package fr.eriniumgroup.skyzer.space.city.contract;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategory;
import fr.eriniumgroup.skyzer.contracts.category.DrawContext;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.space.city.City;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;

/** Contrats « Cité » : un par jour et un par semaine pour qui a déjà mis le pied dans le système Skyzer. */
public final class CityContractCategory implements ContractCategory {

    @Override
    public String id() {
        return "city";
    }

    @Override
    public boolean unlocked(ServerPlayer player) {
        return City.active() && QuarterProgress.get(player.server).peek(player.getUUID()).visited;
    }

    @Override
    public int count(ContractPeriod period) {
        return 1;
    }

    /** Un seul emplacement : les trois Ordres s'y relaient, le jour et la semaine décalés. */
    @Override
    public SkyzerOrder order(ContractPeriod period, int slot, long periodKey) {
        SkyzerOrder[] all = SkyzerOrder.values();
        return all[(int) Math.floorMod(periodKey + slot + period.ordinal(), (long) all.length)];
    }

    @Override
    public Optional<ContractDraft> draw(DrawContext c) {
        CityContractPools.Target t = CityContractPools.draw(c.period(), c.excludeTargets(), c.random());
        return t == null ? Optional.empty() : Optional.of(new ContractDraft(c.order(), c.period(), t.type(), t.kind(),
                t.id(), CityContractPools.amount(t, c.random()), t.difficulty(), t.boss(), 3));
    }

    @Override
    public LocalizedText title() {
        return new LocalizedText(Optional.of("skyzer_beyond.contracts.category.city"), Map.of());
    }
}
