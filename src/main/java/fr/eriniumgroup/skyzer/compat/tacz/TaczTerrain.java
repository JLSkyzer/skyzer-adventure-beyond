package fr.eriniumgroup.skyzer.compat.tacz;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.GuardEvents;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.function.Consumer;

/** TaCZ et les Domaines : vitres, cloches, feu, cadres et supports d'armure. Ses classes ne sont lues que par leur nom. */
public final class TaczTerrain {

    private TaczTerrain() {}

    public static void init() {
        listen("com.tacz.guns.api.event.server.AmmoHitBlockEvent", TaczTerrain::hitBlock);
        listen("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre", TaczTerrain::hitEntity);
    }

    @SuppressWarnings("unchecked")
    private static void listen(String event, Consumer<Event> then) {
        try {
            Class<Event> type = (Class<Event>) Class.forName(event);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, type, then);
        } catch (ClassNotFoundException | ClassCastException e) {
            SkyzerBeyond.LOGGER.warn("[Domaines] événement de TaCZ absent : {}", event);
        }
    }

    private static void hitBlock(Event e) {
        if (ModBridge.call(e, "getLevel") instanceof Level level && ModBridge.call(e, "getHitResult") instanceof BlockHitResult hit
                && ModBridge.call(e, "getAmmo") instanceof Entity ammo && !TerrainGuard.free(level, hit.getBlockPos())
                // annuler effacerait aussi l'explosion, que l'on filtre déjà bloc par bloc
                && !Boolean.TRUE.equals(ModBridge.field(ammo, "explosion"))
                && !TerrainGuard.allows(level, hit.getBlockPos(), Actor.of(ammo), DomainAction.BUILD)) {
            e.setCanceled(true);
        }
    }

    private static void hitEntity(Event e) {
        if (ModBridge.call(e, "getHurtEntity") instanceof Entity target && ModBridge.call(e, "getAttacker") instanceof Entity by && !GuardEvents.mayHurt(target, by)) {
            e.setCanceled(true);
        }
    }
}
