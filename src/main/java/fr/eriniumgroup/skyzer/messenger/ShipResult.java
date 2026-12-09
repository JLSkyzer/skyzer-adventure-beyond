package fr.eriniumgroup.skyzer.messenger;

import net.minecraft.network.chat.Component;

/** Résultat d'une expédition par terminal. */
public record ShipResult(boolean ok, String orderId, long feeCents, Component message) {}
