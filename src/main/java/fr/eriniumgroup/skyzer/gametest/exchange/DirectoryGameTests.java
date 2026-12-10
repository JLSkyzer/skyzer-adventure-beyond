package fr.eriniumgroup.skyzer.gametest.exchange;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryEntry;
import fr.eriniumgroup.skyzer.exchange.directory.DirectorySearch;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryWebActions;
import fr.eriniumgroup.skyzer.exchange.directory.StallDirectory;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.gametest.exchange.Exchanges.need;

/** Annuaire à grande échelle (§17). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DirectoryGameTests {

    private DirectoryGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "m6directory")
    public static void annuaireMilleEtals(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "DirP1");
        StallDirectory directory = StallDirectory.get(p.server);
        String dim = h.getLevel().dimension().location().toString();
        List<DirectoryEntry.Listing> listings = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            listings.add(new DirectoryEntry.Listing("minecraft:iron_ingot", "item.minecraft.iron_ingot", i + 1,
                    100 + i, OfferMode.SELL, 5));
        }
        for (int i = 0; i < 1000; i++) {
            directory.put(new DirectoryEntry(dim, new BlockPos(100_000 + i, 64, 0), UUID.randomUUID(), "Vendeur" + i,
                    "", listings, i));
        }
        var criteria = new DirectorySearch.Criteria("iron", null, "", "", null, null, DirectorySearch.Sort.PRICE_ASC,
                Set.of());
        long start = System.nanoTime();
        DirectorySearch.Page page = null;
        for (int i = 0; i < 100; i++) {
            page = DirectorySearch.search(directory.all(), criteria, 0, 20, key -> key);
        }
        double avg = (System.nanoTime() - start) / 100 / 1_000_000.0;
        int bytes = DirectoryWebActions.state(p, new JsonObject()).toString().getBytes(StandardCharsets.UTF_8).length;
        for (int i = 0; i < 1000; i++) {
            directory.remove(dim, new BlockPos(100_000 + i, 64, 0));
        }
        LogUtils.getLogger().info("DIRECTORY_SEARCH avg={} pageBytes={}", avg, bytes);
        need(h, page.rows().size() == 20 && page.total() >= 12_000, "page : " + page.rows().size());
        need(h, bytes < 262_144, "page trop grosse : " + bytes);
        TestPlayers.leave(p);
        h.succeed();
    }
}
