package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import fr.eriniumgroup.skyzer.essentials.warp.Warp;
import fr.eriniumgroup.skyzer.essentials.warp.WarpService;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryEntry;
import fr.eriniumgroup.skyzer.exchange.directory.StallDirectory;
import fr.eriniumgroup.skyzer.exchange.find.FindScreen;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.exchange.trade.TradeService;
import fr.eriniumgroup.skyzer.spawn.tavern.TavernCatalog;
import fr.eriniumgroup.skyzer.spawn.tavern.TavernConfig;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Ce qu'une page apprend du serveur : refus, réponses, demandes d'échange, où trouver un objet. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScreenAnswerGameTests {

    private ScreenAnswerGameTests() {}

    private static void need(GameTestHelper h, boolean ok, String what) {
        if (!ok) {
            h.fail(what);
        }
    }

    /** Envoie l'action comme la page le ferait, et rend ce qu'elle reçoit. */
    private static String send(ServerPlayer p, String screen, String action, String json) {
        TestPlayers.webTraffic(p);
        WebActionRouter.dispatch(p, new C2SWebAction(screen, action, json));
        return TestPlayers.webTraffic(p);
    }

    @GameTest(template = "empty3x3x3", batch = "ecrans_reponses", timeoutTicks = 100)
    public static void refusDit(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "EcrRefus");
        String closed = send(p, "taverne", "buy", "{\"id\":\"x\",\"count\":1}");
        need(h, closed.contains("gone"), "page jamais ouverte : " + closed);
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        var entries = TavernCatalog.entries(TavernConfig.maxEffectTicks());
        String buy = "{\"id\":\"" + entries.get(0).id() + "\",\"count\":1}";
        WebSessions.open(p, "taverne", at);
        String poor = send(p, "taverne", "buy", buy);
        need(h, poor.contains("taverne.not_enough_money") && poor.contains("\"balance\""), "sans argent : " + poor);
        EconomyService.get(p.server).credit(p.getUUID(), 100_000, TxType.REWARD, "test:ecrans");
        String served = send(p, "taverne", "buy", buy);
        need(h, served.contains("taverne.bought") && served.contains("\"ok\":true"), "servi : " + served);
        WebSessions.open(p, "taverne", at.above(40));
        String far = send(p, "taverne", "buy", buy);
        need(h, far.contains("far"), "trop loin : " + far);
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "ecrans_reponses_warp", timeoutTicks = 100)
    public static void voyageRefuse(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "EcrWarp");
        WarpService.get().put(new Warp("essai_ecran", TeleportTarget.of(p), new ItemStack(Items.COMPASS), Optional.empty(), Map.of(), 5_000, true));
        try {
            String open = send(p, "warps", "kit:open", "{}");
            need(h, open.contains("essai_ecran") && open.contains("\"balance\""), "ouverture : " + open);
            String poor = send(p, "warps", "travel", "{\"name\":\"essai_ecran\"}");
            need(h, poor.contains("warps.poor"), "sans argent : " + poor);
            need(h, send(p, "warps", "travel", "{\"name\":\"nulle_part\"}").contains("warp.unknown"), "destination inconnue");
            EconomyService.get(p.server).credit(p.getUUID(), 10_000, TxType.REWARD, "test:ecrans");
            send(p, "warps", "travel", "{\"name\":\"essai_ecran\"}");
            need(h, WebSessions.current(p).isEmpty(), "la page se ferme quand le voyage part");
            need(h, send(p, "kits", "kit:open", "{}").contains("kits"), "les Kits s'ouvrent depuis l'inventaire");
        } finally {
            WarpService.get().remove("essai_ecran");
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "ecrans_echanger", timeoutTicks = 100)
    public static void demandeEchange(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "EcrEchA"), b = TestPlayers.join(h, "EcrEchB");
        String open = send(b, "trades", "kit:open", "{}");
        need(h, open.contains("EcrEchA") && !open.contains("\"asks\":true"), "liste de B : " + open);
        send(a, "trades", "kit:open", "{}");
        TestPlayers.webTraffic(b);
        String sent = send(a, "trades", "ask", "{\"id\":\"" + b.getUUID() + "\"}");
        need(h, sent.contains("trade.sent"), "demande partie : " + sent);
        String told = TestPlayers.webTraffic(b);
        need(h, told.contains("\"asks\":true"), "la page ouverte de B montre la demande : " + told);
        need(h, TradeService.get(b.server).waiting(b.getUUID()).equals(List.of(a.getUUID())), "demande en attente");
        need(h, send(a, "trades", "ask", "{\"id\":\"" + UUID.randomUUID() + "\"}").contains("trades.left"), "joueur inventé");
        need(h, send(a, "trades", "accept", "{\"id\":\"" + b.getUUID() + "\"}").contains("trade.no_request"), "A n'a rien à accepter");
        String both = send(b, "trades", "accept", "{\"id\":\"" + a.getUUID() + "\"}");
        need(h, !both.contains("no_request") && TradeService.get(b.server).waiting(b.getUUID()).isEmpty(), "échange ouvert : " + both);
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "ecrans_trouver", timeoutTicks = 100)
    public static void ouLeTrouver(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "EcrOu");
        StallDirectory directory = StallDirectory.get(p.server);
        String dim = h.getLevel().dimension().location().toString();
        BlockPos near = new BlockPos(200_000, 64, 7), dear = near.above(), empty = dear.above();
        directory.put(entry(dim, dear, "Chere", 4, 4_000, OfferMode.SELL, 2));
        directory.put(entry(dim, near, "Bonne", 8, 4_000, OfferMode.SELL, 2));
        directory.put(entry(dim, empty, "Vide", 64, 100, OfferMode.SELL, 0));
        try {
            JsonObject s = FindScreen.state(p, Items.HEART_OF_THE_SEA);
            JsonObject stalls = s.getAsJsonObject("stalls");
            need(h, stalls.get("count").getAsInt() == 2 && stalls.toString().contains("Bonne"), "la moins chère à la pièce, sans les ventes vides : " + stalls);
            need(h, s.get("stored").getAsLong() == 0 && !s.get("tablet").getAsBoolean(), "ni Entrepôt ni Tablette : " + s);
            String open = send(p, "book", "kit:open", "{\"screen\":\"find\",\"item\":\"minecraft:heart_of_the_sea\",\"from\":\"book\"}");
            need(h, open.contains("find") && open.contains("heart_of_the_sea") && open.contains("\"from\":\"book\""), "ouverture : " + open);
            need(h, send(p, "find", "kit:open", "{\"item\":\"n_existe:pas\"}").isEmpty(), "objet inventé");
            String stallsPage = send(p, "find", "kit:open", "{\"screen\":\"etals\",\"item\":\"minecraft:heart_of_the_sea\"}");
            need(h, stallsPage.contains("\"look\"") && stallsPage.contains("Bonne"), "annuaire filtré : " + stallsPage);
            need(h, send(p, "find", "kit:open", "{\"screen\":\"orders\",\"item\":\"minecraft:heart_of_the_sea\"}").contains("\"look\""), "demande préparée");
        } finally {
            directory.remove(dim, near);
            directory.remove(dim, dear);
            directory.remove(dim, empty);
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    private static DirectoryEntry entry(String dim, BlockPos pos, String owner, int lot, long price, OfferMode mode, int stock) {
        return new DirectoryEntry(dim, pos, UUID.randomUUID(), owner, "",
                List.of(new DirectoryEntry.Listing("minecraft:heart_of_the_sea", "item.minecraft.heart_of_the_sea", lot, price, mode, stock)), 1);
    }
}
