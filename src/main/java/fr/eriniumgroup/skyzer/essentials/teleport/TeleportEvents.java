package fr.eriniumgroup.skyzer.essentials.teleport;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class TeleportEvents {

    private TeleportEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            TeleportService.tick(net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer());
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        // le froid n'empêche pas de fuir
        if (e.getEntity() instanceof ServerPlayer p && e.getAmount() > 0 && !e.getSource().is(DamageTypeTags.IS_FREEZING) && TeleportService.isPending(p.getUUID())) {
            TeleportService.cancel(p, Texts.tr("essentials.teleport.cancelled_damage"));
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TeleportService.forget(p.getUUID());
            PlayerRecords.get(p.server).setBack(p.getUUID(), GlobalPos.of(p.level().dimension(), p.blockPosition()), p.getYRot(), p.getXRot());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        TeleportService.forget(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && TeleportService.isPending(p.getUUID())) {
            TeleportService.cancel(p, Texts.tr("essentials.teleport.cancelled_move"));
        }
    }
}
