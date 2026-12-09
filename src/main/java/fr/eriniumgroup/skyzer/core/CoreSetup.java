package fr.eriniumgroup.skyzer.core;

import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.config.SkyzerServerConfig;
import fr.eriniumgroup.skyzer.core.permission.SkyzerPermissions;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Branchement du socle : registres, configuration serveur, permissions, fichiers d'exemple. */
public final class CoreSetup {

    private CoreSetup() {}

    public static void init(IEventBus modBus) {
        ModRegistries.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SkyzerServerConfig.SPEC);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            SkyzerPermissions.init();
            DataDir.installDefaults();
        }));
    }
}
