package fr.eriniumgroup.skyzer.contracts.category;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** Famille de Contrats : les trois Ordres de base, et de futurs ajouts (événements, Reliques…). */
public interface ContractCategory {

    String id();

    boolean unlocked(ServerPlayer player);

    int count(ContractPeriod period);

    /** L'Ordre servi par un emplacement ; {@code periodKey} change à chaque période. */
    default SkyzerOrder order(ContractPeriod period, int slot, long periodKey) {
        return SkyzerOrder.values()[slot % SkyzerOrder.values().length];
    }

    Optional<ContractDraft> draw(DrawContext context);

    LocalizedText title();
}
