package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/** Récupérer son propre cadavre (mod Corpse) reste possible partout, sans réglage (E5.4). */
final class OwnCorpse {

    private static final ResourceLocation TYPE = new ResourceLocation("corpse", "corpse");
    private static volatile boolean broken;

    private OwnCorpse() {}

    static boolean isOwn(Entity e, UUID player) {
        if (broken || !BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).equals(TYPE)) {
            return false;
        }
        try {
            Method m = e.getClass().getMethod("getCorpseUUID");
            return m.invoke(e) instanceof Optional<?> o && o.isPresent() && player.equals(o.get());
        } catch (ReflectiveOperationException ex) {
            broken = true;
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] Corpse has changed: a player's own corpse is no longer recognized in someone else's Domain", ex);
            return false;
        }
    }
}
