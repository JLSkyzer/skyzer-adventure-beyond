package fr.eriniumgroup.skyzer.contracts.category;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.draw.ContractDrawer;
import fr.eriniumgroup.skyzer.contracts.draw.DrawRequest;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** Les Contrats des trois Ordres. */
public final class OrdersCategory implements ContractCategory {

    public static final String ID = "orders";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean unlocked(ServerPlayer player) {
        return true;
    }

    @Override
    public int count(ContractPeriod period) {
        int perOrder = period == ContractPeriod.DAILY ? ContractsConfig.get(ContractsConfig.DAILY_PER_ORDER, 1)
                : ContractsConfig.get(ContractsConfig.WEEKLY_PER_ORDER, 1);
        return perOrder * SkyzerOrder.values().length;
    }

    @Override
    public Optional<ContractDraft> draw(DrawContext c) {
        ContractsFiles.Loaded files = ContractsFiles.get();
        return ContractDrawer.draw(c.pools(), files.difficulty(), new DrawRequest(c.order(), c.period(), c.act(),
                c.excludeTargets(), ContractsConfig.get(ContractsConfig.BOSS_WEEKLY_CHANCE, 0.25),
                files.rewards().typeWeights(c.order())), c.random());
    }

    @Override
    public LocalizedText title() {
        return new LocalizedText(Optional.of("skyzer_beyond.book.tab.contracts"), java.util.Map.of());
    }
}
