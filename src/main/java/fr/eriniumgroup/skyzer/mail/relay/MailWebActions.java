package fr.eriniumgroup.skyzer.mail.relay;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Écran {@code mail}. La boîte est toujours celle du joueur qui agit ; un identifiant inconnu d'elle ne fait rien. */
public final class MailWebActions {

    private static final int PAGE_SIZE = 20;

    private MailWebActions() {}

    public static void register() {
        on("select", (m, c) -> {
            UUID id = uuid(c.in);
            MailService mail = MailService.get(c.p.server);
            if (id != null && mail.get(c.p.getUUID(), id).isPresent()) {
                mail.markRead(c.p.getUUID(), id);
                m.select(id);
            }
        });
        on("list", (m, c) -> m.listPage(num(c.in, "page")));
        on("items_page", (m, c) -> m.itemsPage(num(c.in, "page")));
        on("take_cents", (m, c) -> m.message(takeCents(c.p, uuid(c.in))));
        on("delete", (m, c) -> {
            UUID id = uuid(c.in);
            if (id != null && MailService.get(c.p.server).delete(c.p.getUUID(), id)) {
                m.select(null);
            }
        });
        on("take_all", (m, c) -> m.takeAll(c.p));
        on("delete_read", (m, c) -> {
            MailService mail = MailService.get(c.p.server);
            mail.deleteRead(c.p.getUUID());
            if (m.selected() != null && mail.get(c.p.getUUID(), m.selected()).isEmpty()) {
                m.select(null);
            }
            m.message("read_deleted");
        });
        on("join_crew", (m, c) -> {
            UUID id = uuid(c.in);
            Crew crew = id == null ? null : MailService.get(c.p.server).get(c.p.getUUID(), id).map(x -> invitingCrew(c.p, x)).orElse(null);
            m.message(crew != null && CrewService.get(c.p.server).join(c.p, crew.id()).ok() ? "crew_joined" : "crew_refused");
        });
        on("send", (m, c) -> m.message("send_"
                + MailSend.send(c.p, str(c.in, "to"), str(c.in, "text")).name().toLowerCase(Locale.ROOT)));
    }

    private record Call(ServerPlayer p, JsonObject in) {}

    private static void on(String action, BiConsumer<MailMenu, Call> handler) {
        WebActionRouter.register(MailMenu.SCREEN, action, (p, in) -> {
            if (p.containerMenu instanceof MailMenu menu && menu.stillValid(p)) {
                handler.accept(menu, new Call(p, in));
                menu.broadcastChanges();
                push(p, menu);
            }
        });
    }

    /** L'Équipage de ce courrier d'invitation, si elle tient encore. */
    @Nullable
    private static Crew invitingCrew(ServerPlayer p, Mail m) {
        if (!(m.subject().getContents() instanceof TranslatableContents t) || !t.getKey().equals("skyzer_beyond.crew.mail.invite")) {
            return null;
        }
        return CrewService.get(p.server).invitesFor(p.getUUID()).stream().filter(c -> c.name().equals(m.senderName())).findFirst().orElse(null);
    }

    @Nullable
    static String takeCents(ServerPlayer p, @Nullable UUID id) {
        MailService mail = MailService.get(p.server);
        Mail m = id == null ? null : mail.get(p.getUUID(), id).orElse(null);
        if (m == null || m.cents() <= 0) {
            return null;
        }
        EconomyService eco = EconomyService.get(p.server);
        // Contrôle avant de vider le courrier : un compte au plafond le garde.
        if (eco.balance(p.getUUID()) > Money.MAX_CENTS - m.cents()) {
            return "balance_full";
        }
        long cents = mail.takeCents(p.getUUID(), id);
        eco.credit(p.getUUID(), cents, TxType.REWARD, "mail:" + id);
        return "money_taken";
    }

    public static void push(ServerPlayer p, MailMenu menu) {
        WebNet.push(p, MailMenu.SCREEN, state(p, menu));
    }

    private static String str(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 1024
                ? v.getAsString() : "";
    }

    private static int num(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isNumber() ? v.getAsInt() : 0;
    }

    @Nullable
    private static UUID uuid(JsonObject in) {
        try {
            return UUID.fromString(str(in, "id"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static JsonObject state(ServerPlayer p, @Nullable MailMenu menu) {
        MailService mail = MailService.get(p.server);
        List<Mail> box = mail.inbox(p.getUUID());
        int pages = Math.max(1, (box.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.min(menu == null ? 0 : menu.listPage(), pages - 1);
        long now = System.currentTimeMillis();
        JsonObject o = new JsonObject();
        o.addProperty("page", page);
        o.addProperty("pages", pages);
        o.addProperty("count", box.size());
        o.addProperty("capacity", PostalConfig.capacity());
        o.addProperty("maxLength", PostalConfig.messageMax());
        o.addProperty("loot", box.stream().anyMatch(m -> m.cents() > 0 || !m.items().isEmpty()));
        o.addProperty("old", box.stream().anyMatch(m -> m.cents() == 0 && m.items().isEmpty() && mail.isRead(p.getUUID(), m.id())));
        JsonArray list = new JsonArray();
        for (Mail m : box.subList(Math.min(box.size(), page * PAGE_SIZE), Math.min(box.size(), (page + 1) * PAGE_SIZE))) {
            JsonObject j = new JsonObject();
            j.addProperty("id", m.id().toString());
            j.add("subject", WebJson.text(m.subject()));
            j.addProperty("kind", m.kind().name().toLowerCase(Locale.ROOT));
            j.addProperty("read", mail.isRead(p.getUUID(), m.id()));
            j.addProperty("items", !m.items().isEmpty());
            j.addProperty("money", m.cents() > 0);
            j.addProperty("minutes", Math.max(0, (now - m.createdAt()) / 60_000L));
            list.add(j);
        }
        o.add("mails", list);
        Mail s = menu == null || menu.selected() == null ? null
                : mail.get(p.getUUID(), menu.selected()).orElse(null);
        if (s != null) {
            JsonObject j = new JsonObject();
            j.addProperty("id", s.id().toString());
            j.add("subject", WebJson.text(s.subject()));
            j.add("sender", WebJson.text(Component.literal(s.senderName())));
            j.add("body", WebJson.text(Component.literal(s.body())));
            if (s.cents() > 0) {
                j.addProperty("centsText", Money.format(s.cents(), Money.locale(p)));
            }
            int itemPages = Math.max(1, (s.items().size() + MailViewContainer.SIZE - 1) / MailViewContainer.SIZE);
            if (menu.itemsPage() >= itemPages) {
                menu.itemsPage(itemPages - 1);
            }
            j.addProperty("itemPage", menu.itemsPage());
            j.addProperty("itemPages", itemPages);
            j.addProperty("stacks", s.items().size());
            j.addProperty("crewInvite", invitingCrew(p, s) != null);
            j.addProperty("canDelete", s.items().isEmpty() && s.cents() == 0);
            o.add("selected", j);
        }
        if (menu != null && menu.message() != null) {
            JsonObject m = new JsonObject();
            m.addProperty("key", "skyzer_beyond.mail.ui.msg." + menu.message());
            o.add("message", m);
        }
        return BookTabs.decorate(p, MailMenu.SCREEN, o);
    }
}
