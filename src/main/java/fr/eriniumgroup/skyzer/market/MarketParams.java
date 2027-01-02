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
 * @param disabled          prix fixes pour cet article, au rachat comme à l'achat
 * @param buyReferenceVolume volume acheté (sur la fenêtre) qui double le prix d'achat
 * @param capBp             plafond du multiplicateur d'achat (10 000 = prix d'achat fixe)
 */
public record MarketParams(long referenceVolume, int recoveryBpPerHour, int floorBp, int windowHours, boolean disabled,
                           long buyReferenceVolume, int capBp) {

    /** Achat réglé comme le rachat, plafonné à 500 %. */
    public MarketParams(long referenceVolume, int recoveryBpPerHour, int floorBp, int windowHours, boolean disabled) {
        this(referenceVolume, recoveryBpPerHour, floorBp, windowHours, disabled, referenceVolume, 50_000);
    }

    /** Surcharges par article (pourcentages entiers du catalogue) ; absent = réglage global. */
    public MarketParams withOverrides(OptionalLong volume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent,
                                      boolean off) {
        return withOverrides(volume, recoveryPercentPerHour, floorPercent, off, OptionalLong.empty(), OptionalInt.empty());
    }

    /** Sans volume d'achat propre, l'article compte ses achats avec son volume de référence. */
    public MarketParams withOverrides(OptionalLong volume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent,
                                      boolean off, OptionalLong buyVolume, OptionalInt buyCapPercent) {
        return new MarketParams(volume.isPresent() ? Math.max(1, volume.getAsLong()) : referenceVolume,
                recoveryPercentPerHour.isPresent() ? recoveryPercentPerHour.getAsInt() * 100 : recoveryBpPerHour,
                floorPercent.isPresent() ? floorPercent.getAsInt() * 100 : floorBp,
                windowHours, disabled || off,
                Math.max(1, buyVolume.orElse(volume.orElse(buyReferenceVolume))),
                buyCapPercent.isPresent() ? buyCapPercent.getAsInt() * 100 : capBp);
    }

    public static MarketParams fromConfig() {
        return new MarketParams(MarketConfig.referenceVolume(), MarketConfig.recoveryPercentPerHour() * 100,
                MarketConfig.floorPercent() * 100, MarketConfig.windowHours(), false,
                MarketConfig.referenceVolume(), MarketConfig.buyCapPercent() * 100);
    }
}
