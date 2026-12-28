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

    /** La configuration n'est pas toujours chargée à l'enregistrement des commandes : actif par défaut. */
    private static boolean enabled() {
        try {
            return EssentialsConfig.ENABLED.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void register(RegisterCommandsEvent e) {
        if (!enabled()) {
            return;
        }
        var d = e.getDispatcher();
        for (String vanilla : new String[]{"msg", "tell", "w", "ban", "kick"}) {
            fr.eriniumgroup.skyzer.essentials.command.CommandNodes.removeRoot(d, vanilla);
        }
        fr.eriniumgroup.skyzer.essentials.home.HomeCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.warp.WarpCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.tpa.TpaCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.teleport.BackCommand.register(d);
        fr.eriniumgroup.skyzer.essentials.rtp.RtpCommand.register(d);
        fr.eriniumgroup.skyzer.essentials.chat.MsgCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.nick.NickCommand.register(d);
        fr.eriniumgroup.skyzer.essentials.util.UtilityCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.kit.KitCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.sanction.SanctionCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.inspect.InspectCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.world.WorldCommands.register(d);
        fr.eriniumgroup.skyzer.essentials.report.ReportCommands.register(d);
        // Les autres sous-paquets branchent ici leur register.
    }
}
