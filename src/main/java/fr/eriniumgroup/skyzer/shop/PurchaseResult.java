package fr.eriniumgroup.skyzer.shop;

import net.minecraft.network.chat.Component;

/** Résultat d'un achat direct. */
public record PurchaseResult(boolean ok, String orderId, long totalCents, Component message) {

    public static PurchaseResult refused(Component message) {
        return new PurchaseResult(false, "", 0, message);
    }
}
