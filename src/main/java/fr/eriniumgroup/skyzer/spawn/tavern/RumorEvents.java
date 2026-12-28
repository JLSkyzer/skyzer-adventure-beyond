package fr.eriniumgroup.skyzer.spawn.tavern;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Prépare les rumeurs du jour, et rafraîchit le Tableau de ceux qui le regardent quand elles arrivent. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class RumorEvents {

    private RumorEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.getServer().getTickCount() % 20 == 7 && RumorBoard.get(e.getServer()).prepare(e.getServer())) {
            RumorScreen.refresh(e.getServer());
        }
    }
}
