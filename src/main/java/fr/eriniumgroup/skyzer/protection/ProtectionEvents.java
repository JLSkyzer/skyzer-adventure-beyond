package fr.eriniumgroup.skyzer.protection;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Explosions et casse normale : les blocs protégés restent. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class ProtectionEvents {

    private ProtectionEvents() {}

    @SubscribeEvent
    public static void onDetonate(ExplosionEvent.Detonate e) {
        Level level = e.getLevel();
        e.getAffectedBlocks().removeIf(pos -> level.getBlockState(pos).getBlock() instanceof ProtectedBlock);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getState().getBlock() instanceof ProtectedBlock)) {
            return;
        }
        // Seul un staff réel en créatif peut nettoyer un bloc protégé (cassage normal annulé pour tous les autres).
        if (e.getPlayer() instanceof ServerPlayer sp && Guard.realPlayer(sp) && Perms.isStaff(sp) && sp.isCreative()) {
            return;
        }
        e.setCanceled(true);
    }
}
