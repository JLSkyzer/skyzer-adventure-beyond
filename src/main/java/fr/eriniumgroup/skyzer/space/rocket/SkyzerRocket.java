package fr.eriniumgroup.skyzer.space.rocket;

import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Fusée de rang 5 : une {@code Rocket} d'Ad Astra avec ses propres propriétés. {@code ROCKET_TO_PROPERTIES} est un
 * {@code Map.of} immuable, et javac refuse de sous-classer {@code Vehicle} (deux {@code getParts()} incompatibles) :
 * on passe donc par le constructeur public.
 */
public final class SkyzerRocket {

    private static Rocket.RocketProperties properties;

    private SkyzerRocket() {}

    public static Rocket create(EntityType<Rocket> type, Level level) {
        return new Rocket(type, level, properties());
    }

    private static synchronized Rocket.RocketProperties properties() {
        if (properties == null) {
            properties = new Rocket.RocketProperties(5, SpaceContent.TIER_5_ROCKET_ITEM.get(), 1.7f,
                    FluidTags.create(SkyzerBeyond.id("tier_5_rocket_fuel")));
        }
        return properties;
    }
}
