package fr.eriniumgroup.skyzer.messenger;

import net.minecraft.network.chat.Component;

/** Résultat d'une commande par terminal. */
public record OrderResult(boolean ok, String orderId, long totalCents, long feeCents, Component message) {}
