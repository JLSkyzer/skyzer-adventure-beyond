package fr.eriniumgroup.skyzer.market;

import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * Réglages du marché vivant appliqués à un article. Les parts sont en points de base (10 000 = 100 %).
 *
 * @param referenceVolume volume vendu (sur la fenêtre) qui divise le prix par deux
 * @param recoveryBpPerHour remontée maximale par heure de marché
 * @param floorBp           plancher du multiplicateur
 * @param windowHours       largeur de la fenêtre glissante, en heures de marché
 * @param disabled          prix fixe pour cet article
 */
public record MarketParams(long referenceVolume, int recoveryBpPerHour, int floorBp, int windowHours, boolean disabled) {

    /** Surcharges par article (pourcentages entiers du catalogue) ; absent = réglage global. */
    public MarketParams withOverrides(OptionalLong volume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent,
                                      boolean off) {
        return new MarketParams(volume.isPresent() ? Math.max(1, volume.getAsLong()) : referenceVolume,
                recoveryPercentPerHour.isPresent() ? recoveryPercentPerHour.getAsInt() * 100 : recoveryBpPerHour,
                floorPercent.isPresent() ? floorPercent.getAsInt() * 100 : floorBp,
                windowHours, disabled || off);
    }

    public static MarketParams fromConfig() {
        return new MarketParams(MarketConfig.referenceVolume(), MarketConfig.recoveryPercentPerHour() * 100,
                MarketConfig.floorPercent() * 100, MarketConfig.windowHours(), false);
    }
}
