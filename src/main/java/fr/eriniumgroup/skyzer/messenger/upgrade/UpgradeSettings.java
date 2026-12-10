package fr.eriniumgroup.skyzer.messenger.upgrade;

import fr.eriniumgroup.skyzer.messenger.MessengerConfig;

/** Valeurs des améliorations, lues dans la configuration serveur. */
public record UpgradeSettings(double[] speedMultipliers, int[] cargoStacks, int baseCargoStacks, int swarmMaxMessengers,
                              int dimJumpPercent) {

    public static UpgradeSettings fromConfig() {
        return new UpgradeSettings(MessengerConfig.speedMultipliers(), MessengerConfig.cargoStacks(),
                MessengerConfig.baseCargoStacks(), MessengerConfig.swarmMaxMessengers(), MessengerConfig.dimJumpPercent());
    }
}
