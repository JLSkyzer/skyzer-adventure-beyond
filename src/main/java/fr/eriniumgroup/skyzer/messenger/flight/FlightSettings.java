package fr.eriniumgroup.skyzer.messenger.flight;

import fr.eriniumgroup.skyzer.messenger.MessengerConfig;

/** Réglages de vol lus une fois (config serveur) : vitesse, plafond, frais, soute, file, pas de simulation. */
public record FlightSettings(double speedBlocksPerSecond, long maxLegTicks, long feeFixedCents, long feeCentsPer100Blocks,
                             InterDimRules interDim, int baseCargoStacks, int maxQueue, int stepIntervalTicks,
                             int trackRadius) {

    public static FlightSettings fromConfig() {
        return new FlightSettings(
                MessengerConfig.speed(),
                MessengerConfig.maxLegSeconds() * 20L,
                MessengerConfig.feeFixedCents(),
                MessengerConfig.feeCentsPer100Blocks(),
                InterDimRules.parse(MessengerConfig.interDimPairs(), MessengerConfig.interDimExtraSeconds(),
                        MessengerConfig.interDimFeeCents()),
                MessengerConfig.baseCargoStacks(),
                MessengerConfig.maxQueuePerTerminal(),
                MessengerConfig.stepIntervalTicks(),
                MessengerConfig.trackRadiusBlocks());
    }
}
