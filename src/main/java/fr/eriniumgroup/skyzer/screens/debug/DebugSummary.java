package fr.eriniumgroup.skyzer.screens.debug;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Arrays;

/**
 * Ce que la carte Skyzer du F3 affiche. {@code -1} : valeur non fournie. {@code reputation} et {@code tiers} suivent
 * l'ordre de {@code SkyzerOrder.values()}.
 */
public record DebugSummary(long balanceCents, int contractsActive, int messengersInFlight, long[] reputation,
                           int[] tiers) {

    private static final int MAX_ORDERS = 8;

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarLong(balanceCents);
        buf.writeVarInt(contractsActive);
        buf.writeVarInt(messengersInFlight);
        int n = Math.min(MAX_ORDERS, Math.min(reputation.length, tiers.length));
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeVarLong(reputation[i]);
            buf.writeVarInt(tiers[i]);
        }
    }

    public static DebugSummary decode(FriendlyByteBuf buf) {
        long balance = buf.readVarLong();
        int contracts = buf.readVarInt();
        int messengers = buf.readVarInt();
        int n = Math.max(0, Math.min(MAX_ORDERS, buf.readVarInt()));
        long[] reputation = new long[n];
        int[] tiers = new int[n];
        for (int i = 0; i < n; i++) {
            reputation[i] = buf.readVarLong();
            tiers[i] = buf.readVarInt();
        }
        return new DebugSummary(balance, contracts, messengers, reputation, tiers);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DebugSummary d && d.balanceCents == balanceCents && d.contractsActive == contractsActive
                && d.messengersInFlight == messengersInFlight && Arrays.equals(d.reputation, reputation)
                && Arrays.equals(d.tiers, tiers);
    }

    @Override
    public int hashCode() {
        return Long.hashCode(balanceCents) * 31 + contractsActive * 7 + messengersInFlight;
    }
}
