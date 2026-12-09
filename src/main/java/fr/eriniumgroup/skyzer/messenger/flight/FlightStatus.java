package fr.eriniumgroup.skyzer.messenger.flight;

import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.List;

/**
 * État affichable d'un voyage. Les coordonnées sont arrondies à 16 blocs ({@code Formats.approxPos}) : le statut ne livre
 * jamais la position exacte du Messager.
 */
public record FlightStatus(UUID flightId, FlightKind kind, FlightPhase phase, long departedTicks, String approxPos,
                           String dimension, double remainingBlocks, long remainingTicks, int progressPermille,
                           List<ItemStack> cargo, @Nullable GlobalPos targetComptoir, String orderId) {}
