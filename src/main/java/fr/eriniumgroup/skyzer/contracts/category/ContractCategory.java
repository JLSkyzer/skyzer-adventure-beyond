package fr.eriniumgroup.skyzer.contracts.category;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** Famille de Contrats : les trois Ordres de base, et de futurs ajouts (événements, Reliques…). */
public interface ContractCategory {

    String id();

    boolean unlocked(ServerPlayer player);

    int count(ContractPeriod period);

    Optional<ContractDraft> draw(DrawContext context);

    LocalizedText title();
}
