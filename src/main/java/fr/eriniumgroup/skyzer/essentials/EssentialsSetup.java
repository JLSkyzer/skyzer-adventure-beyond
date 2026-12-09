package fr.eriniumgroup.skyzer.essentials;

import fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Branchement du système essentials. */
public final class EssentialsSetup {

    /** Racines de commande de ce plan (§6.1, §6.2). */
    public static final String[] ROOTS = ("home sethome delhome homes spawn warp warps tpa tpahere tpaccept tpdeny back rtp msg tell w r "
            + "ignore nick hat craft enderchest trash near seen playtime kit kits mute unmute tempban ban unban kick warn sanctions "
            + "freeze invsee ecsee vanish god fly heal feed setspawn setwarp delwarp broadcast sudo skz").split(" ");

    private EssentialsSetup() {}

    public static void init(IEventBus modBus) {
        EssentialsPermissions.init();
        EssentialsContent.init();
        fr.eriniumgroup.skyzer.essentials.kit.KitScreens.declare();
        fr.eriniumgroup.skyzer.web.WebScreens.declare("trash", "skyzer_beyond.essentials.trash.");
        fr.eriniumgroup.skyzer.web.WebScreens.declare("invsee", "skyzer_beyond.essentials.invsee.");
        fr.eriniumgroup.skyzer.essentials.warp.WarpScreen.declare();
        EriniumCommandMapping.addRoots(ROOTS);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(EriniumCommandMapping::sync));
    }
}
