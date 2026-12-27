package fr.eriniumgroup.skyzer.core.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Fichier {@code skyzer_beyond-server.toml}. Chaque système ajoute une ligne {@code XxxConfig.define(b)}. */
public final class SkyzerServerConfig {

    public static final ForgeConfigSpec SPEC;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        CoreConfig.define(b);
        fr.eriniumgroup.skyzer.actionlog.ActionLogConfig.define(b);
        fr.eriniumgroup.skyzer.sceau.SceauConfig.define(b);
        fr.eriniumgroup.skyzer.economy.EconomyConfig.define(b);
        fr.eriniumgroup.skyzer.essentials.EssentialsConfig.define(b);
        fr.eriniumgroup.skyzer.messenger.MessengerConfig.define(b);
        fr.eriniumgroup.skyzer.market.MarketConfig.define(b);
        fr.eriniumgroup.skyzer.schem.SchemConfig.define(b);
        fr.eriniumgroup.skyzer.shop.ShopConfig.define(b);
        fr.eriniumgroup.skyzer.spawn.SpawnConfig.define(b);
        fr.eriniumgroup.skyzer.spawn.tavern.TavernConfig.define(b);
        fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig.define(b);
        fr.eriniumgroup.skyzer.contracts.ContractsConfig.define(b);
        fr.eriniumgroup.skyzer.exchange.ExchangeConfig.define(b);
        fr.eriniumgroup.skyzer.mail.relay.PostalConfig.define(b);
        fr.eriniumgroup.skyzer.vigie.VigieConfig.define(b);
        fr.eriniumgroup.skyzer.codex.CodexConfig.define(b);
        fr.eriniumgroup.skyzer.screens.ScreensServerConfig.define(b);
        fr.eriniumgroup.skyzer.world.WorldConfig.define(b);
        fr.eriniumgroup.skyzer.world.guardian.GuardianConfig.define(b);
        fr.eriniumgroup.skyzer.fusion.FusionConfig.define(b);
        fr.eriniumgroup.skyzer.relic.RelicConfig.define(b);
        fr.eriniumgroup.skyzer.world.fauna.FaunaConfig.define(b);
        fr.eriniumgroup.skyzer.world.mount.MountConfig.define(b);
        fr.eriniumgroup.skyzer.world.miniboss.MiniBossConfig.define(b);
        fr.eriniumgroup.skyzer.space.SpaceConfig.define(b);
        fr.eriniumgroup.skyzer.space.city.CityConfig.define(b);
        fr.eriniumgroup.skyzer.crew.CrewConfig.define(b);
        fr.eriniumgroup.skyzer.domain.DomainConfig.define(b);
        fr.eriniumgroup.skyzer.warehouse.WarehouseConfig.define(b);
        SPEC = b.build();
    }

    private SkyzerServerConfig() {}
}
