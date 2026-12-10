package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.market.LivingMarket;
import fr.eriniumgroup.skyzer.market.MarketConfig;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.auto.AbstractAutoTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoContent;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderSettings;
import fr.eriniumgroup.skyzer.messenger.auto.AutoOrderTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * Mesures de coût (§17) : les temps sont écrits au journal, pas comparés à un objectif. La borne vérifiée est large et ne
 * sert qu'à signaler une dérive grossière.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AutoPerfGameTests {

    private static final int TERMINALS = 100;
    private static final int PASSES = 20;

    private AutoPerfGameTests() {}

    private static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    private static Article article(String id) {
        return new Article(id, BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID,
                OptionalLong.of(250), OptionalLong.of(120), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                "test", 0, CatalogText.of(id, id), CatalogText.EMPTY, false, false);
    }

    /** Position du terminal {@code i} : grille 10 x 10, haute au-dessus des structures d'essai. */
    private static BlockPos at(int i) {
        return new BlockPos((i % 10) * 3, 30, (i / 10) * 2);
    }

    @GameTest(template = "empty3x3x3", batch = "perf_auto", timeoutTicks = 1200)
    public static void centTerminauxAutomatiques(GameTestHelper h) {
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        shop.reloadFrom(new ShopCatalog(List.of(), List.of(article("fer"))));
        for (GlobalPos g : shop.comptoirs()) {
            shop.unregisterComptoir(g);
        }
        MessengerService.get(server(h)).resetStateForTests();
        shop.registerComptoir(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(at(0)).east(10)));
        ServerPlayer p = TestPlayers.join(h, "AutoPerf");
        EconomyService.get(server(h)).credit(p.getUUID(), 100_000_000L, TxType.ADMIN, "test");
        List<AbstractAutoTerminalBlockEntity> terminals = new ArrayList<>();
        for (int i = 0; i < TERMINALS; i++) {
            boolean order = i % 2 == 0;
            h.setBlock(at(i).east(), Blocks.CHEST);
            h.setBlock(at(i), (order ? AutoContent.ORDER_TERMINAL : AutoContent.SHIPPING_TERMINAL).get().defaultBlockState());
            AbstractAutoTerminalBlockEntity be = (AbstractAutoTerminalBlockEntity) h.getBlockEntity(at(i));
            be.setOwner(p);
            be.energy().setStored(100_000);
            if (be instanceof AutoOrderTerminalBlockEntity a) {
                a.applySettings(p, new AutoOrderSettings(List.of(new CartLine("fer", 16)),
                        AutoTriggerMode.STORAGE_THRESHOLD, 1_000, Direction.EAST, false));
            } else {
                ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(at(i).east());
                for (int s = 0; s < chest.getContainerSize(); s++) {
                    chest.setItem(s, new ItemStack(Items.IRON_INGOT, 64));
                }
            }
            terminals.add(be);
        }
        long[] total = new long[1];
        long[] worst = new long[1];
        for (int pass = 0; pass < PASSES; pass++) {
            h.runAtTickTime(5 + pass * 20L, () -> {
                long t0 = System.nanoTime();
                terminals.forEach(AbstractAutoTerminalBlockEntity::step);
                long d = System.nanoTime() - t0;
                total[0] += d;
                worst[0] = Math.max(worst[0], d);
            });
        }
        h.runAtTickTime(5 + PASSES * 20L, () -> {
            long perTickUs = total[0] / PASSES / 20 / 1000;
            SkyzerBeyond.LOGGER.info("[skyzer_beyond] auto.step : {} terminaux, moyenne {} µs/tick, pire passe {} µs",
                    TERMINALS, perTickUs, worst[0] / 1000);
            for (int i = 0; i < TERMINALS; i++) {
                h.setBlock(at(i), Blocks.AIR);
                ((ChestBlockEntity) h.getBlockEntity(at(i).east())).clearContent();
                h.setBlock(at(i).east(), Blocks.AIR);
            }
            for (GlobalPos g : shop.comptoirs()) {
                shop.unregisterComptoir(g);
            }
            MessengerService.get(server(h)).resetStateForTests();
            TestPlayers.leave(p);
            if (perTickUs > 10_000) {
                h.fail("terminaux automatiques : " + perTickUs + " µs/tick");
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "perf_marche")
    public static void releveDeMilleArticles(GameTestHelper h) {
        ShopService shop = ShopService.get(server(h));
        shop.resetStateForTests();
        List<Article> articles = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            articles.add(article("fer" + i));
        }
        shop.reloadFrom(new ShopCatalog(List.of(), articles));
        LivingMarket m = LivingMarket.get(server(h));
        m.resetForTests();
        long now = server(h).overworld().getGameTime();
        articles.forEach(a -> m.commit(a, 64, now));
        long later = now + MarketConfig.marketHourTicks();
        long t0 = System.nanoTime();
        m.snapshotPass(later);
        long us = (System.nanoTime() - t0) / 1000;
        SkyzerBeyond.LOGGER.info("[skyzer_beyond] market.snapshotPass : 1000 articles, {} µs", us);
        m.resetForTests();
        shop.resetStateForTests();
        h.succeed();
    }
}
