package fr.eriniumgroup.skyzer.codex;

import javax.annotation.Nullable;
import java.util.Optional;

/** Point de branchement de la recherche d'arène. */
public final class ResonanceCompass {

    private static volatile ResonanceLocator locator;

    private ResonanceCompass() {}

    /** Appelé par M15 à {@code FMLCommonSetupEvent}. */
    public static void setLocator(ResonanceLocator l) {
        locator = l;
    }

    public static Optional<ResonanceLocator> locator() {
        return Optional.ofNullable(locator);
    }

    public static void setLocatorForTest(@Nullable ResonanceLocator l) {
        locator = l;
    }
}
