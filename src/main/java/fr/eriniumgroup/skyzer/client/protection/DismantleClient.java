package fr.eriniumgroup.skyzer.client.protection;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.protection.DismantlePacket;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.protection.ProtectionSetup;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Clic gauche accroupi sur un bloc protégé : envoie l'intention de démontage (au plus un envoi par 300 ms ; le clic maintenu ne renvoie que CLIENT_HOLD, jamais START, une fois la cible visée). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class DismantleClient {

    private static long last;

    private DismantleClient() {}

    @SubscribeEvent
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock e) {
        if (!e.getLevel().isClientSide || e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.ABORT
                || !e.getEntity().isShiftKeyDown()
                || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof ProtectedBlock)) {
            return;
        }
        e.setCanceled(true);
        long now = System.currentTimeMillis();
        if (now - last >= 300) {
            last = now;
            ProtectionSetup.PACKETS.sendToServer(new DismantlePacket(e.getPos()));
        }
    }
}
