package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.auto.AutoContent;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderSettings;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode;
import fr.eriniumgroup.skyzer.messenger.auto.TerminalApi;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.RepRequirement;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Consumer;

/** Règles de l'accès par ordinateur aux terminaux (M5), vérifiées sans OC2R. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TerminalApiGameTests {

    private static final BlockPos AT = new BlockPos(1, 1, 1);
    private static final long FUNDS = 100_000;

    private TerminalApiGameTests() {}

    private static void need(GameTestHelper h, boolean cond, String msg) {
        if (!cond) {
            h.fail(msg);
        }
    }

    private static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    private static long balance(GameTestHelper h, UUID u) {
        return EconomyService.get(server(h)).balance(u);
    }

    private static Article article(String id, Optional<RepRequirement> rep) {
        return new Article(id, BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID,
                OptionalLong.of(250), OptionalLong.of(120), OptionalLong.empty(), OptionalInt.empty(), rep, "test", 0,
                CatalogText.of(id, id), CatalogText.EMPTY, false, false);
    }

    /** Pose un terminal à un propriétaire connecté et financé, exécute le test, puis remet tout à zéro. */
    private static void run(GameTestHelper h, String name, Block block, Consumer<ServerPlayer> body) {
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        shop.reloadFrom(new ShopCatalog(List.of(), List.of(article("fer", Optional.empty()),
                article("rare", Optional.of(new RepRequirement(SkyzerOrder.SEVE, 2))))));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        MessengerService.get(server(h)).resetStateForTests();
        shop.registerComptoir(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(AT).east(10)));
        ServerPlayer p = TestPlayers.join(h, name);
        try {
            EconomyService.get(server(h)).credit(p.getUUID(), FUNDS, TxType.ADMIN, "test");
            h.setBlock(AT, block.defaultBlockState());
            ((AbstractTerminalBlockEntity) h.getBlockEntity(AT)).setOwner(p);
            body.accept(p);
            h.succeed();
        } finally {
            h.setBlock(AT, Blocks.AIR);
            for (GlobalPos g : shop.comptoirs()) {
                shop.unregisterComptoir(g);
            }
            MessengerService.get(server(h)).resetStateForTests();
            TestPlayers.leave(p);
        }
    }

    private static AbstractTerminalBlockEntity terminal(GameTestHelper h) {
        return (AbstractTerminalBlockEntity) h.getBlockEntity(AT);
    }

    private static AutoOrderTerminalBlockEntity computer(GameTestHelper h, ServerPlayer p, boolean allow) {
        AutoOrderTerminalBlockEntity be = (AutoOrderTerminalBlockEntity) h.getBlockEntity(AT);
        be.applySettings(p, new AutoOrderSettings(List.of(new CartLine("fer", 4)), AutoTriggerMode.COMPUTER, 1,
                Direction.DOWN, allow));
        be.energy().setStored(10_000);
        return be;
    }

    private static boolean ok(Map<String, Object> r) {
        return Boolean.TRUE.equals(r.get("ok"));
    }

    @GameTest(template = "empty3x3x3", batch = "api_refus")
    public static void apiRefuseSiOrdinateurNonAutorise(GameTestHelper h) {
        run(h, "ApiRefus", MessengerContent.ORDER_TERMINAL.get(), p -> {
            var t = terminal(h);
            need(h, !ok(TerminalApi.buy(t, "fer", 4)), "achat refusé par défaut");
            need(h, TerminalApi.balance(t) == -1 && TerminalApi.catalog(t).isEmpty(), "ni solde ni catalogue");
            need(h, balance(h, p.getUUID()) == FUNDS, "aucun débit");
        });
    }

    @GameTest(template = "empty3x3x3", batch = "api_bornes")
    public static void apiBorneLesQuantites(GameTestHelper h) {
        run(h, "ApiBornes", MessengerContent.ORDER_TERMINAL.get(), p -> {
            var t = terminal(h);
            t.setAllowComputer(true);
            need(h, !ok(TerminalApi.buy(t, "fer", 0)) && !ok(TerminalApi.buy(t, "fer", 5000)), "quantités bornées");
            need(h, balance(h, p.getUUID()) == FUNDS, "aucun débit");
        });
    }

    @GameTest(template = "empty3x3x3", batch = "api_paie")
    public static void apiBuyPaieAvecLeCompteDuProprietaire(GameTestHelper h) {
        run(h, "ApiPaie", MessengerContent.ORDER_TERMINAL.get(), p -> {
            var t = terminal(h);
            t.setAllowComputer(true);
            UUID other = UUID.randomUUID();
            EconomyService.get(server(h)).credit(other, FUNDS, TxType.ADMIN, "test");
            need(h, ok(TerminalApi.buy(t, "minecraft:iron_ingot", 4)), "achat par identifiant d'objet");
            need(h, balance(h, p.getUUID()) < FUNDS && balance(h, other) == FUNDS, "seul le propriétaire paie");
        });
    }

    @GameTest(template = "empty3x3x3", batch = "api_genre")
    public static void apiSellSurTerminalDeCommandeRefuse(GameTestHelper h) {
        run(h, "ApiGenre", MessengerContent.ORDER_TERMINAL.get(), p -> {
            var t = terminal(h);
            t.setAllowComputer(true);
            need(h, "wrong_terminal".equals(TerminalApi.sell(t).get("error")), "pas d'expédition sur un terminal de commande");
        });
    }

    @GameTest(template = "empty3x3x3", batch = "api_reserve")
    public static void apiCatalogueMasqueLesArticlesReserves(GameTestHelper h) {
        run(h, "ApiReserve", MessengerContent.ORDER_TERMINAL.get(), p -> {
            var t = terminal(h);
            t.setAllowComputer(true);
            var ids = TerminalApi.catalog(t).stream().map(m -> m.get("id")).toList();
            need(h, ids.equals(List.of("fer")), "l'article réservé reste caché : " + ids);
            need(h, !ok(TerminalApi.buy(t, "rare", 1)), "ni achetable");
        });
    }

    @GameTest(template = "empty3x3x3", batch = "api_mode")
    public static void modeOrdinateurNeDeclencheQueParBuy(GameTestHelper h) {
        run(h, "ApiMode", AutoContent.ORDER_TERMINAL.get(), p -> {
            AutoOrderTerminalBlockEntity be = computer(h, p, true);
            be.onNeighborSignal(true);
            be.step();
            need(h, be.pendingTriggers() == 0 && balance(h, p.getUUID()) == FUNDS, "la redstone ne déclenche rien");
            need(h, ok(TerminalApi.buy(be, "fer", 4)) && be.pendingTriggers() == 1, "buy met un achat en file");
            be.step();
            need(h, be.pendingTriggers() == 0 && balance(h, p.getUUID()) < FUNDS, "le pas suivant fait partir l'achat");
        });
    }
}
