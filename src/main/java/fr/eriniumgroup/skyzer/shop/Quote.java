package fr.eriniumgroup.skyzer.shop;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

/** Devis d'un panier : montants en centimes, lignes cumulées par article, ou la raison du refus. */
public record Quote(long itemsCents, long feeCents, long totalCents, List<OrderLine> lines, Optional<Component> error) {

    public static Quote refused(Component error) {
        return new Quote(0, 0, 0, List.of(), Optional.of(error));
    }

    public boolean ok() {
        return error.isEmpty();
    }
}
