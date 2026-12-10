package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.TerminalRef;
import fr.eriniumgroup.skyzer.messenger.flight.FlightPhase;
import fr.eriniumgroup.skyzer.messenger.flight.FlightSettings;
import fr.eriniumgroup.skyzer.messenger.flight.FlightStatus;
import fr.eriniumgroup.skyzer.messenger.flight.InterDimRule;
import fr.eriniumgroup.skyzer.messenger.upgrade.MessengerUpgrades;
import fr.eriniumgroup.skyzer.messenger.upgrade.UpgradeContent;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/** Effets des améliorations sur les vols (M5). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UpgradeGameTests {

    private static final long T0 = 2_000_000L;

    private UpgradeGameTests() {}

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    private static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    private static MessengerService svc(GameTestHelper h) {
        return MessengerService.get(server(h));
    }

    private static void setup(GameTestHelper h) {
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        shop.reloadFrom(new ShopCatalog(List.of(), List.of(new Article("fer",
                BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID, OptionalLong.of(250),
                OptionalLong.of(120), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(), "test", 0,
                CatalogText.of("fer", "fer"), CatalogText.EMPTY, false, false))));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
        shop.registerComptoir(GlobalPos.of(h.getLevel().dimension(), new BlockPos(0, 64, 0)));
    }

    private static void cleanup(GameTestHelper h) {
        ShopService shop = ShopService.get(server(h));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        svc(h).resetStateForTests();
    }

    private static TerminalRef terminal(GameTestHelper h, ResourceKey<Level> dim, int x, UUID owner) {
        TerminalRef t = new TerminalRef(UUID.randomUUID(), GlobalPos.of(dim, new BlockPos(x, 64, 0)), owner, TerminalKind.ORDER);
        svc(h).registerTerminal(t);
        return t;
    }

    private static UUID funded(GameTestHelper h) {
        UUID u = UUID.randomUUID();
        EconomyService.get(server(h)).credit(u, 1_000_000, TxType.ADMIN, "test");
        return u;
    }

    /** Pose le contenu des cases d'amélioration, comme le fait le terminal. */
    private static void upgrades(GameTestHelper h, TerminalRef t, Item... items) {
        ItemStackHandler slots = new ItemStackHandler(4);
        for (int i = 0; i < items.length; i++) {
            slots.setStackInSlot(i, new ItemStack(items[i]));
        }
        svc(h).setCaps(t.id(), MessengerUpgrades.capsFor(slots));
    }

    private static void order(GameTestHelper h, TerminalRef t, UUID owner) {
        var r = svc(h).placeOrder(t.id(), owner, List.of(new CartLine("fer", 1)));
        need(h, r.ok(), "commande refusée : " + r.message().getString());
    }

    private static long outbound(GameTestHelper h, TerminalRef t, long now) {
        return svc(h).statusOf(t.id(), now).stream().filter(s -> s.phase() == FlightPhase.OUTBOUND).count();
    }

    @GameTest(template = "empty3x3x3", batch = "upgrade_essaim")
    public static void essaimFaitPartirDeuxMessagers(GameTestHelper h) {
        try {
            setup(h);
            UUID owner = funded(h);
            TerminalRef t = terminal(h, h.getLevel().dimension(), 800, owner);
            upgrades(h, t, UpgradeContent.SWARM.get());
            order(h, t, owner);
            order(h, t, owner);
            svc(h).step(server(h), T0);
            need(h, outbound(h, t, T0) == 2, "deux vols attendus, lu " + outbound(h, t, T0));
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "upgrade_vitesse")
    public static void vitesseRaccourcitLeVol(GameTestHelper h) {
        try {
            setup(h);
            UUID owner = funded(h);
            TerminalRef t = terminal(h, h.getLevel().dimension(), 800, owner);
            upgrades(h, t, UpgradeContent.SPEED_2.get());
            order(h, t, owner);
            svc(h).step(server(h), T0);
            FlightStatus f = svc(h).statusOf(t.id(), T0).get(0);
            need(h, f.remainingTicks() == 1000, "800 blocs à 16 blocs/s : 1000 ticks, lu " + f.remainingTicks());
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "upgrade_retrait")
    public static void retirerLEssaimNAnnulePasLesVols(GameTestHelper h) {
        try {
            setup(h);
            UUID owner = funded(h);
            TerminalRef t = terminal(h, h.getLevel().dimension(), 800, owner);
            upgrades(h, t, UpgradeContent.SWARM.get());
            order(h, t, owner);
            order(h, t, owner);
            svc(h).step(server(h), T0);
            upgrades(h, t);
            order(h, t, owner);
            svc(h).step(server(h), T0 + 20);
            need(h, outbound(h, t, T0 + 20) == 2, "les deux vols continuent, la troisième commande attend");
            need(h, svc(h).queueSize(t.id()) == 1, "une commande en file, lu " + svc(h).queueSize(t.id()));
            h.succeed();
        } finally {
            cleanup(h);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "upgrade_dimension")
    public static void sautDimensionnelReduitLaPenalite(GameTestHelper h) {
        try {
            setup(h);
            UUID owner = funded(h);
            TerminalRef t = terminal(h, Level.NETHER, 100, owner);
            InterDimRule rule = FlightSettings.fromConfig().interDim()
                    .resolve(Level.NETHER.location().toString(), h.getLevel().dimension().location().toString());
            long fee = svc(h).quoteFee(t.id());
            upgrades(h, t, UpgradeContent.DIM_JUMP.get());
            need(h, svc(h).quoteFee(t.id()) == fee - rule.extraCents() / 2, "supplément de frais divisé par deux");
            order(h, t, owner);
            svc(h).step(server(h), T0);
            long ticks = svc(h).statusOf(t.id(), T0).get(0).remainingTicks();
            need(h, ticks == 2000 + rule.extraTicks() / 2, "supplément de durée divisé par deux, ALLER " + ticks);
            h.succeed();
        } finally {
            cleanup(h);
        }
    }
}
