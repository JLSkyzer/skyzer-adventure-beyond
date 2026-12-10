package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.vigie.StockEntry;
import fr.eriniumgroup.skyzer.vigie.StockSource;
import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import fr.eriniumgroup.skyzer.vigie.logic.Combinator;
import fr.eriniumgroup.skyzer.vigie.logic.Comparison;
import fr.eriniumgroup.skyzer.vigie.logic.Condition;
import fr.eriniumgroup.skyzer.vigie.logic.OutputMode;
import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Coût du pas des Vigies (§17), hors coût propre d'AE2 (recalcul de son inventaire) qui se mesure en jeu par
 * {@code /forge tps}. Pas de {@code @GameTestHolder} : voir {@link VigieGameTests}.
 */
@PrefixGameTestTemplate(false)
public final class VigiePerfGameTests {

    private VigiePerfGameTests() {}

    private static final int VIGIES = 100;
    private static final int KEYS = 10_000;
    private static final int TICKS = 400;

    @GameTest(templateNamespace = "skyzer_beyond", template = "empty3x3x3", batch = "vigie_charge")
    public static void centVigiesSurUnReseau(GameTestHelper h) {
        Map<ResourceLocation, Long> inventory = new HashMap<>();
        for (int i = 0; i < KEYS; i++) {
            inventory.put(new ResourceLocation("skyzer_beyond", "k" + i), (long) i);
        }
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, VigieContent.STOCK_WATCHER.get());
        List<Condition> conditions = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            conditions.add(new Condition(new WatchedItem(new ResourceLocation("skyzer_beyond", "k" + i * 1000),
                    Optional.empty(), false), Comparison.GE, i));
        }
        VigieSettings settings = new VigieSettings(conditions, Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000, 20);
        List<VigieBlockEntity> vigies = new ArrayList<>();
        for (int i = 0; i < VIGIES; i++) {
            VigieBlockEntity be = new VigieBlockEntity(h.absolutePos(at), h.getBlockState(at));
            be.setLevel(h.getLevel());
            int phase = i;
            be.useStockSource(new StockSource() {
                @Override
                public boolean online() {
                    return true;
                }

                @Override
                public long count(WatchedItem w) {
                    return inventory.getOrDefault(w.item(), 0L);
                }

                @Override
                public List<StockEntry> contents(String filter, int page, int pageSize) {
                    return List.of();
                }

                @Override
                public int phase() {
                    return phase;
                }
            });
            be.applySettings(settings);
            vigies.add(be);
        }
        long start = System.nanoTime();
        for (int tick = 0; tick < TICKS; tick++) {
            for (VigieBlockEntity be : vigies) {
                be.step(tick);
            }
        }
        double micros = (System.nanoTime() - start) / 1000.0 / TICKS;
        SkyzerBeyond.LOGGER.info("vigie.step : {} Vigies, moyenne {} µs/tick", VIGIES, String.format("%.1f", micros));
        if (vigies.stream().anyMatch(v -> v.signal() != 15)) {
            h.fail("signal attendu sur toutes les Vigies");
        }
        h.succeed();
    }
}
