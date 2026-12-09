package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.TerminalRef;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Mesure (pas une preuve de performance) : coût d'un pas de simulation des Messagers avec 1 000 vols en cours, tous à des
 * positions jamais chargées. Le résultat est écrit dans le log ({@code messenger.step : ...}) et relevé dans tasks/todo.md.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MessengerPerfGameTests {

    private static final long T0 = 1_000_000L;
    private static final int FLIGHTS = 1000;
    private static final int STEPS = 20;
    private static final long ALERT_MICROS = 2000;

    private MessengerPerfGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "messenger_mesuredupasavecmillevols")
    public static void mesureDuPasAvecMilleVols(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        MessengerService svc = MessengerService.get(server);
        ShopService shop = ShopService.get(server);
        try {
            shop.resetStateForTests();
            Article fer = new Article("fer", BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), Optional.empty(), ItemMatch.ID,
                    OptionalLong.of(250), OptionalLong.of(120), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                    "test", 0, CatalogText.of("fer", "fer"), CatalogText.EMPTY, false, false);
            shop.reloadFrom(new ShopCatalog(List.of(), List.of(fer)));
            for (GlobalPos g : shop.comptoirs()) {
                shop.unregisterComptoir(g);
            }
            svc.resetStateForTests();
            shop.registerComptoir(GlobalPos.of(h.getLevel().dimension(), new BlockPos(0, 64, 0)));
            UUID owner = UUID.randomUUID();
            EconomyService.get(server).credit(owner, 1_000_000_000L, TxType.ADMIN, "mesure");
            for (int i = 0; i < FLIGHTS; i++) {
                TerminalRef t = new TerminalRef(UUID.randomUUID(),
                        GlobalPos.of(h.getLevel().dimension(), new BlockPos(5000 + i * 3, 64, 100)), owner, TerminalKind.ORDER);
                svc.registerTerminal(t);
                if (!svc.placeOrder(t.id(), owner, List.of(new CartLine("fer", 1))).ok()) {
                    h.fail("commande " + i + " refusée");
                    return;
                }
            }
            svc.step(server, T0); // départs : les 1 000 vols passent en l'air
            if (svc.flightCount() != FLIGHTS) {
                h.fail(FLIGHTS + " vols attendus en cours, lus " + svc.flightCount());
                return;
            }
            long total = 0;
            long max = 0;
            for (int k = 1; k <= STEPS; k++) {
                long a = System.nanoTime();
                svc.step(server, T0 + k * 20L);
                long d = System.nanoTime() - a;
                total += d;
                max = Math.max(max, d);
            }
            long avgMicros = total / STEPS / 1000;
            long maxMicros = max / 1000;
            SkyzerBeyond.LOGGER.info("messenger.step : {} vols, moyenne {} µs, max {} µs ({} pas)", FLIGHTS, avgMicros, maxMicros, STEPS);
            if (avgMicros > ALERT_MICROS) {
                SkyzerBeyond.LOGGER.warn("messenger.step : moyenne {} µs au-dessus du seuil d'alerte de {} µs", avgMicros, ALERT_MICROS);
            }
            h.succeed();
        } finally {
            for (GlobalPos g : shop.comptoirs()) {
                shop.unregisterComptoir(g);
            }
            svc.resetStateForTests();
        }
    }
}
