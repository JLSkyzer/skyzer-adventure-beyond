package fr.eriniumgroup.skyzer.essentials;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Enregistrement des commandes essentials (avant le wrapper d'Erinium, en LOWEST). Chaque sous-paquet s'y ajoute. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class EssentialsCommands {

    private EssentialsCommands() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void register(RegisterCommandsEvent e) {
        // Les sous-paquets branchent ici leurs XxxCommands.register(e.getDispatcher(), e.getBuildContext()).
    }
}
