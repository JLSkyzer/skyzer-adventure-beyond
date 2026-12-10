package fr.eriniumgroup.skyzer.exchange.order;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Ordre d'achat. {@code heldCents} est la somme bloquée à la création, diminuée à chaque livraison ; {@code mailId} est
 * le courrier où s'accumulent les objets reçus.
 */
public record BuyOrder(UUID id, UUID buyer, String buyerName, ItemStack template, boolean matchNbt, int quantity,
                       int remaining, long unitPriceCents, long heldCents, long createdAt, long expiresAt,
                       @Nullable UUID mailId) {

    BuyOrder filled(int qty, long paid, UUID mail) {
        return new BuyOrder(id, buyer, buyerName, template, matchNbt, quantity, remaining - qty, unitPriceCents,
                heldCents - paid, createdAt, expiresAt, mail);
    }
}
