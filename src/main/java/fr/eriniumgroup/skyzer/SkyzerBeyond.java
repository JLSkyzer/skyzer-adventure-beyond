package fr.eriniumgroup.skyzer;

import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.core.CoreSetup;
import fr.eriniumgroup.skyzer.mail.MailSetup;
import fr.eriniumgroup.skyzer.protection.ProtectionSetup;
import fr.eriniumgroup.skyzer.web.WebSetup;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Point d'entrée de Skyzer Adventure Beyond.
 *
 * <p>Le constructeur ne fait que brancher les systèmes : chaque système s'enregistre lui-même depuis son paquet
 * (registres, configuration, réseau, événements). Voir {@code docs/ARCHITECTURE.md}.
 */
@Mod(SkyzerBeyond.MOD_ID)
public final class SkyzerBeyond {

    /** Doit être identique à {@code mod_id} de {@code gradle.properties}. */
    public static final String MOD_ID = "skyzer_beyond";

    public static final Logger LOGGER = LogUtils.getLogger();

    public SkyzerBeyond() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        // Les systèmes se branchent ici, un appel par système (plans de docs/superpowers/plans/).
        CoreSetup.init(modBus);
        ProtectionSetup.init(modBus);
        MailSetup.init(modBus);
        WebSetup.init(modBus);
        fr.eriniumgroup.skyzer.sceau.SceauSetup.init(modBus);
        fr.eriniumgroup.skyzer.economy.EconomySetup.init(modBus);
        fr.eriniumgroup.skyzer.essentials.EssentialsSetup.init(modBus);
        fr.eriniumgroup.skyzer.schem.SchemSetup.init(modBus);
        fr.eriniumgroup.skyzer.shop.ShopSetup.init(modBus);
        fr.eriniumgroup.skyzer.messenger.MessengerSetup.init(modBus);
        fr.eriniumgroup.skyzer.market.MarketSetup.init(modBus);
        fr.eriniumgroup.skyzer.spawn.SpawnSetup.init(modBus);
        fr.eriniumgroup.skyzer.actionlog.ActionLogSetup.init(modBus);
        fr.eriniumgroup.skyzer.chronicles.ChroniclesSetup.init(modBus);
        fr.eriniumgroup.skyzer.contracts.ContractsSetup.init(modBus);
        fr.eriniumgroup.skyzer.exchange.ExchangeSetup.init(modBus);
        fr.eriniumgroup.skyzer.mail.relay.PostalSetup.init(modBus);
        fr.eriniumgroup.skyzer.vigie.VigieSetup.init(modBus);
        fr.eriniumgroup.skyzer.codex.CodexSetup.init(modBus);
        fr.eriniumgroup.skyzer.screens.ScreensSetup.init(modBus);
        fr.eriniumgroup.skyzer.world.WorldSetup.init(modBus);
        fr.eriniumgroup.skyzer.world.guardian.GuardianSetup.init(modBus);
        fr.eriniumgroup.skyzer.relic.RelicSetup.init(modBus);
        fr.eriniumgroup.skyzer.fusion.FusionSetup.init(modBus);
        fr.eriniumgroup.skyzer.world.fauna.FaunaSetup.init(modBus);
        fr.eriniumgroup.skyzer.space.SpaceSetup.init(modBus);
        fr.eriniumgroup.skyzer.space.city.CitySetup.init(modBus);
        fr.eriniumgroup.skyzer.crew.CrewSetup.init(modBus);
        fr.eriniumgroup.skyzer.domain.DomainSetup.init(modBus);
        fr.eriniumgroup.skyzer.warehouse.WarehouseSetup.init(modBus);
        LOGGER.info("Skyzer Adventure Beyond: loading (mod bus {})", modBus.getClass().getSimpleName());
    }

    /** Identifiant {@code skyzer_beyond:<chemin>}. */
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
