package fr.eriniumgroup.skyzer.screens.pause;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.codex.CodexCollections;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.codex.daily.DailyService;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.exchange.directory.StallDirectory;
import fr.eriniumgroup.skyzer.exchange.order.OrderData;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ce que les cartes du menu Échap affichent : une ligne par onglet du livre, allumée quand quelque chose attend le joueur.
 * Le menu s'ouvre sans attendre : cet état arrive ensuite, et rien d'autre que l'affichage n'en dépend.
 */
public final class PauseStatus {

    public static final String SCREEN = "pause";

    private record Line(Component text, boolean due) {}

    private PauseStatus() {}

    public static void register() {
        WebScreens.declare("pause", "skyzer_beyond.screens.pause.", "skyzer_beyond.book.tab.");
        WebScreens.declare("wiki", "skyzer_beyond.screens.wiki."); // page sans serveur, ouverte depuis ce menu
        WebActionRouter.registerOpen(SCREEN, (p, payload) -> {
            WebSessions.open(p, SCREEN, null);
            JsonObject state = new JsonObject();
            state.add("live", of(p));
            WebNet.push(p, SCREEN, state);
        });
    }

    public static JsonObject of(ServerPlayer p) {
        UUID id = p.getUUID();
        JsonObject o = new JsonObject();
        o.addProperty("balance", Money.format(EconomyService.get(p.server).balance(id), Money.locale(p)));
        JsonObject tabs = new JsonObject();
        add(tabs, "chronicles", () -> chronicles(p));
        add(tabs, "crew", () -> crew(p));
        add(tabs, "domain", () -> domain(p));
        add(tabs, "contracts", () -> count("contracts", ContractService.get(p.server).summary(id).active()));
        add(tabs, "codex", () -> codex(p));
        add(tabs, "orders", () -> count("orders", OrderData.get(p.server).all().stream().filter(x -> x.buyer().equals(id)).count()));
        add(tabs, "etals", () -> count("etals", StallDirectory.get(p.server).all().size()));
        add(tabs, "mail", () -> {
            int unread = MailService.get(p.server).unread(id);
            return unread > 0 ? new Line(tr("mail.unread", unread), true) : new Line(tr("mail.none"), false);
        });
        add(tabs, "daily", () -> DailyService.get(p.server).claimable(id) ? new Line(tr("daily.ready"), true)
                : new Line(tr("daily.taken"), false));
        o.add("tabs", tabs);
        CrewService.get(p.server).of(id).ifPresent(c -> {
            JsonObject crest = new JsonObject();
            crest.addProperty("shape", c.crest().shape());
            crest.addProperty("pattern", c.crest().pattern());
            crest.addProperty("primary", c.crest().primary());
            crest.addProperty("secondary", c.crest().secondary());
            o.add("crest", crest);
            JsonArray colors = new JsonArray();
            Crest.COLORS.forEach(rgb -> colors.add(String.format("#%06x", rgb & 0xFFFFFF)));
            o.add("crestColors", colors);
        });
        return o;
    }

    private static Line chronicles(ServerPlayer p) {
        ChroniclesService s = ChroniclesService.get(p.server);
        int due = s.unclaimedCount(p.getUUID());
        return due > 0 ? new Line(tr("chronicles.due", due), true) : new Line(tr("chronicles.act", s.currentAct(p.getUUID())), false);
    }

    private static Line crew(ServerPlayer p) {
        CrewService s = CrewService.get(p.server);
        Crew c = s.of(p.getUUID()).orElse(null);
        if (c != null) {
            return new Line(tr("crew.online", c.name(), s.online(c).size()), false);
        }
        int invites = s.invitesFor(p.getUUID()).size();
        return invites > 0 ? new Line(tr("crew.invites", invites), true) : new Line(tr("crew.none"), false);
    }

    private static Line domain(ServerPlayer p) {
        List<Domain> mine = DomainService.get(p.server).homesOf(p.getUUID());
        return mine.isEmpty() ? new Line(tr("domain.none"), false)
                : new Line(tr("domain.size", mine.stream().mapToInt(Domain::size).sum()), false);
    }

    private static Line codex(ServerPlayer p) {
        CodexService s = CodexService.get(p.server);
        int read = 0, total = 0;
        for (var c : CodexCollections.all().values()) {
            read += s.readCount(p.getUUID(), c);
            total += c.fragments().size();
        }
        return new Line(tr("codex.read", read, total), false);
    }

    private static Line count(String key, long n) {
        return new Line(n > 0 ? tr(key + ".some", n) : tr(key + ".none"), false);
    }

    private static Component tr(String key, Object... args) {
        return Texts.tr("screens.pause." + key, args);
    }

    /** Un système coupé ou en erreur laisse sa carte sans ligne : le menu Échap doit toujours s'ouvrir. */
    private static void add(JsonObject tabs, String id, Supplier<Line> line) {
        try {
            Line l = line.get();
            JsonObject o = new JsonObject();
            o.add("text", WebJson.text(l.text()));
            o.addProperty("due", l.due());
            tabs.add(id, o);
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] pause menu: could not read {}", id, e);
        }
    }
}
