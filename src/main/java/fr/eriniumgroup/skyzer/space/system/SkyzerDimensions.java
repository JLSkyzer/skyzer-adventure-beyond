package fr.eriniumgroup.skyzer.space.system;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** Clés du système Skyzer (aussi consommées par M17). */
public final class SkyzerDimensions {

    public static final ResourceLocation SKYZER_SYSTEM = SkyzerBeyond.id("skyzer_system");
    public static final ResourceKey<Level> SKYZER_MOON = key("skyzer_moon");
    public static final ResourceKey<Level> SKYZER_MOON_ORBIT = key("skyzer_moon_orbit");
    public static final ResourceKey<Level> FROZEN_CITY = key("frozen_city");
    public static final ResourceKey<Level> FROZEN_CITY_ORBIT = key("frozen_city_orbit");

    private SkyzerDimensions() {}

    public static boolean isSkyzer(ResourceKey<Level> dim) {
        return dim == SKYZER_MOON || dim == SKYZER_MOON_ORBIT || dim == FROZEN_CITY || dim == FROZEN_CITY_ORBIT;
    }

    private static ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION, SkyzerBeyond.id(path));
    }
}
