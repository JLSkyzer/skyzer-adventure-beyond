package fr.eriniumgroup.skyzer.crew.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.contracts.ContractTargets;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import fr.eriniumgroup.skyzer.contracts.web.ContractsViews;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewChat;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.crew.CrewConfig;
import fr.eriniumgroup.skyzer.crew.CrewEvent;
import fr.eriniumgroup.skyzer.crew.CrewMember;
import fr.eriniumgroup.skyzer.crew.CrewPermissions;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.CrewResult;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import fr.eriniumgroup.skyzer.crew.CrewRules;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.crew.contract.CrewContractMath;
import fr.eriniumgroup.skyzer.crew.contract.CrewContracts;
import fr.eriniumgroup.skyzer.crew.crest.CrestLibrary;
import fr.eriniumgroup.skyzer.essentials.tpa.TpaCommands;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.BiFunction;

/** Écran {@code crew}. L'état envoyé dit ce que le joueur peut faire ; {@link CrewService} revérifie tout. */
public final class CrewScreen {

    public static final String SCREEN = "crew";
    private static final int OPEN_CREWS = 30;
    private static final int LEDGER = 60;
    private static final int ACTS = 100;

    private CrewScreen() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, payload) -> open(p));
        on("found", (p, in) -> service(p).found(p, str(in, "name"), str(in, "tag"), crest(in)));
        on("join", (p, in) -> withId(in, id -> service(p).join(p, id)));
        on("decline", (p, in) -> withId(in, id -> service(p).declineInvite(p, id)));
        on("leave", (p, in) -> service(p).leave(p));
        on("dissolve", (p, in) -> service(p).dissolve(p, str(in, "name")));
        on("invite", (p, in) -> {
            GameProfile to = PlayerLookup.resolve(p.server, str(in, "name").strip()).orElse(null);
            return to == null ? CrewResult.fail("unknown_player") : service(p).invite(p, to.getId(), to.getName());
        });
        on("cancel_invite", (p, in) -> withId(in, id -> service(p).cancelInvite(p, id)));
        on("accept", (p, in) -> withId(in, id -> service(p).acceptApplication(p, id)));
        on("refuse", (p, in) -> withId(in, id -> service(p).refuseApplication(p, id)));
        on("kick", (p, in) -> withId(in, id -> service(p).kick(p, id)));
        on("rank", (p, in) -> withId(in, id -> service(p).setRank(p, id, CrewRank.byId(str(in, "rank")))));
        on("transfer", (p, in) -> withId(in, id -> service(p).transfer(p, id)));
        on("take_over", (p, in) -> service(p).takeOver(p));
        on("deposit", (p, in) -> withMoney(in, cents -> service(p).deposit(p, cents, str(in, "reason"))));
        on("withdraw", (p, in) -> withMoney(in, cents -> service(p).withdraw(p, cents, str(in, "reason"))));
        on("meet", (p, in) -> withId(in, id -> {
            ServerPlayer to = p.server.getPlayerList().getPlayer(id);
            boolean mate = service(p).of(p.getUUID()).map(c -> c.member(id).isPresent()).orElse(false);
            return mate && to != null && TpaCommands.allowed(p) && TpaCommands.ask(p, to, false) == TpaCommands.Asked.SENT ? CrewResult.ok("meet_sent") : CrewResult.fail("meet_no");
        }));
        on("rename", (p, in) -> service(p).rename(p, str(in, "name"), str(in, "tag")));
        on("crest", (p, in) -> service(p).setCrest(p, crest(in)));
        on("flags", (p, in) -> service(p).setFlags(p, bool(in, "open"), bool(in, "friendlyFire"), bool(in, "protectAllies")));
        on("right", (p, in) -> service(p).setRight(p, CrewRank.byId(str(in, "rank")), CrewRight.byId(str(in, "right")), bool(in, "on")));
        on("cap", (p, in) -> str(in, "amount").isBlank()
                ? service(p).setCap(p, CrewRank.byId(str(in, "rank")), CrewRules.UNLIMITED)
                : withMoney(in, cents -> service(p).setCap(p, CrewRank.byId(str(in, "rank")), cents)));
        on("rank_name", (p, in) -> service(p).setRankName(p, CrewRank.byId(str(in, "rank")), str(in, "name")));
        on("share", (p, in) -> service(p).setShareLocation(p, bool(in, "on")));
        on("ally", (p, in) -> {
            Crew other = in.has("id") ? null : service(p).byName(str(in, "name")).orElse(null);
            return in.has("id") ? withId(in, id -> service(p).ally(p, id))
                    : other == null ? CrewResult.fail("unknown_crew") : service(p).ally(p, other.id());
        });
        on("unally", (p, in) -> withId(in, id -> service(p).unally(p, id)));
        on("ally_right", (p, in) -> withId(in, id -> {
            DomainAction a = DomainAction.byId(str(in, "action"));
            return service(p).setAllyRight(p, id, a == null ? java.util.Set.of() : java.util.Set.of(a), bool(in, "on"));
        }));
        WebActionRouter.register(SCREEN, "say", (p, in) -> {
            if (Guard.realPlayer(p) && CrewConfig.enabled()) {
                if (bool(in, "allies")) {
                    CrewChat.sendAllies(p, str(in, "text"));
                } else {
                    CrewChat.send(p, str(in, "text"));
                }
            }
        });
        on("deliver", (p, in) -> CrewContracts.get(p.server).deliver(p) > 0 ? CrewResult.ok("delivered") : CrewResult.fail("nothing_to_deliver"));
        on("contract_change", (p, in) -> CrewContracts.get(p.server).change(p));
    }

    private static CrewService service(ServerPlayer p) {
        return CrewService.get(p.server);
    }

    private static void on(String action, BiFunction<ServerPlayer, JsonObject, CrewResult> handler) {
        WebActionRouter.register(SCREEN, action, (p, in) -> {
            if (Guard.realPlayer(p) && CrewConfig.enabled()) {
                push(p, handler.apply(p, in));
            }
        });
    }

    public static void open(ServerPlayer p) {
        if (Guard.realPlayer(p) && CrewConfig.enabled()) {
            WebNet.open(p, SCREEN, state(p, null), null);
        }
    }

    private static void push(ServerPlayer p, @Nullable CrewResult message) {
        WebNet.push(p, SCREEN, state(p, message));
    }

    /** Un message arrive : les écrans ouverts de cet Équipage suivent. */
    public static void refresh(net.minecraft.server.MinecraftServer server, Crew crew) {
        CrewService.get(server).online(crew).stream().filter(p -> WebSessions.current(p).filter(SCREEN::equals).isPresent()).forEach(p -> push(p, null));
    }

    /** Un Équipage change : l'écran ouvert de chaque joueur concerné suit. */
    public static void onCrewEvent(CrewEvent e, net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean concerned = e.crew().member(p.getUUID()).isPresent() || p.getUUID().equals(e.player())
                    || e.crew().invites().containsKey(p.getUUID());
            if (concerned && WebSessions.current(p).filter(SCREEN::equals).isPresent()) {
                push(p, null);
            }
        }
    }

    // ---------------------------------------------------------------- lecture des demandes

    private static String str(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 128 ? v.getAsString() : "";
    }

    private static boolean bool(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isBoolean() && v.getAsBoolean();
    }

    private static Crest crest(JsonObject in) {
        return CrestLibrary.SERVER.checked(new Crest(str(in, "shape"), str(in, "pattern"),
                color(in, "primary", Crest.DEFAULT.primary()), color(in, "secondary", Crest.DEFAULT.secondary())));
    }

    private static int color(JsonObject in, String key, int otherwise) {
        String s = str(in, key);
        return s.matches("#[0-9a-fA-F]{6}") ? Integer.parseInt(s.substring(1), 16) : otherwise;
    }

    private static CrewResult withId(JsonObject in, java.util.function.Function<UUID, CrewResult> action) {
        try {
            return action.apply(UUID.fromString(str(in, "id")));
        } catch (IllegalArgumentException e) {
            return CrewResult.fail("unknown_member");
        }
    }

    private static CrewResult withMoney(JsonObject in, java.util.function.LongFunction<CrewResult> action) {
        OptionalLong cents = Money.parse(str(in, "amount").strip());
        return cents.isEmpty() ? CrewResult.fail("invalid_amount") : action.apply(cents.getAsLong());
    }

    // ---------------------------------------------------------------- état

    public static JsonObject state(ServerPlayer p, @Nullable CrewResult message) {
        CrewService crews = service(p);
        Locale locale = Money.locale(p);
        JsonObject o = new JsonObject();
        o.addProperty("balance", Money.format(EconomyService.get(p.server).balance(p.getUUID()), locale));
        o.add("shapes", strings(CrestLibrary.SERVER.names(CrestLibrary.Kind.SHAPE)));
        o.add("patterns", strings(CrestLibrary.SERVER.names(CrestLibrary.Kind.PATTERN)));
        JsonArray colors = new JsonArray();
        Crest.COLORS.forEach(c -> colors.add(hex(c)));
        o.add("colors", colors);
        Crew crew = crews.of(p.getUUID()).orElse(null);
        if (crew == null) {
            o.addProperty("price", Money.format(CrewConfig.foundCents(), locale));
            o.addProperty("canPay", EconomyService.get(p.server).balance(p.getUUID()) >= CrewConfig.foundCents());
            JsonArray invites = new JsonArray();
            crews.invitesFor(p.getUUID()).forEach(c -> invites.add(brief(c)));
            o.add("invites", invites);
            JsonArray open = new JsonArray();
            crews.all().stream().filter(c -> c.open() && !c.invites().containsKey(p.getUUID()))
                    .sorted(Comparator.comparing(Crew::name)).limit(OPEN_CREWS).forEach(c -> {
                        JsonObject j = brief(c);
                        j.addProperty("applied", c.applications().containsKey(p.getUUID()));
                        open.add(j);
                    });
            o.add("open", open);
        } else {
            o.add("crew", crew(p, crews, crew, locale));
        }
        if (message != null) {
            JsonObject m = new JsonObject();
            m.addProperty("key", "skyzer_beyond.crew.ui.msg." + message.key());
            m.addProperty("ok", message.ok());
            o.add("message", m);
        }
        return BookTabs.decorate(p, SCREEN, o);
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06x", rgb & 0xFFFFFF);
    }

    private static JsonArray strings(List<String> l) {
        JsonArray a = new JsonArray();
        l.forEach(a::add);
        return a;
    }

    private static JsonObject brief(Crew c) {
        JsonObject j = new JsonObject();
        j.addProperty("id", c.id().toString());
        j.addProperty("name", c.name());
        j.addProperty("tag", c.tag());
        j.addProperty("size", c.members().size());
        j.add("crest", json(c.crest()));
        return j;
    }

    public static JsonObject json(Crest c) {
        JsonObject o = new JsonObject();
        o.addProperty("shape", c.shape());
        o.addProperty("pattern", c.pattern());
        o.addProperty("primary", hex(c.primary()));
        o.addProperty("secondary", hex(c.secondary()));
        return o;
    }

    private static JsonObject crew(ServerPlayer p, CrewService crews, Crew crew, Locale locale) {
        CrewMember me = crew.member(p.getUUID()).orElseThrow();
        boolean captain = me.rank() == CrewRank.CAPTAIN;
        JsonObject j = brief(crew);
        j.addProperty("max", CrewPermissions.maxMembers(crew));
        j.addProperty("open", crew.open());
        j.addProperty("friendlyFire", crew.friendlyFire());
        j.addProperty("protectAllies", crew.protectAllies());
        j.addProperty("vault", Money.format(crews.vault(crew), locale));
        j.addProperty("takeOver", crews.canTakeOver(crew, p.getUUID()));

        JsonObject self = new JsonObject();
        self.addProperty("captain", captain);
        self.addProperty("share", me.shareLocation());
        for (CrewRight r : CrewRight.values()) {
            self.addProperty(r.id(), crew.has(me.rank(), r));
        }
        long left = CrewRules.remaining(crew.cap(me.rank()), me.withdrawnOn(CrewService.today()));
        if (left != CrewRules.UNLIMITED) {
            self.addProperty("left", Money.format(left, locale));
        }
        self.addProperty("unclaimed", ChroniclesConfig.enabled() ? ChroniclesService.get(p.server).unclaimedCount(p.getUUID()) : 0);
        j.add("me", self);

        PlayerRecords records = PlayerRecords.get(p.server);
        long now = System.currentTimeMillis();
        JsonArray members = new JsonArray();
        crew.members().stream().sorted(Comparator.comparing(CrewMember::rank).reversed().thenComparingLong(CrewMember::joinedAt)).forEach(m -> {
            JsonObject e = new JsonObject();
            e.addProperty("id", m.id().toString());
            e.add("avatar", AvatarJson.of(p.server, m.id()));
            e.addProperty("name", m.name());
            e.addProperty("rank", m.rank().id());
            boolean online = p.server.getPlayerList().getPlayer(m.id()) != null;
            e.addProperty("online", online);
            if (!online) {
                records.byId(m.id()).ifPresent(r -> e.addProperty("days", Math.max(0, (now - r.lastSeen()) / 86_400_000L)));
            }
            boolean other = !m.id().equals(p.getUUID());
            e.addProperty("me", !other);
            e.addProperty("kick", other && me.rank().above(m.rank()) && crew.has(me.rank(), CrewRight.KICK));
            JsonArray to = new JsonArray();
            if (other && crew.has(me.rank(), CrewRight.MANAGE)) {
                for (CrewRank r : CrewRank.values()) {
                    if (r != m.rank() && CrewRules.canSetRank(me.rank(), m.rank(), r)) {
                        to.add(r.id());
                    }
                }
            }
            e.add("ranks", to);
            members.add(e);
        });
        j.add("members", members);

        JsonArray ranks = new JsonArray();
        for (CrewRank r : CrewRank.values()) {
            JsonObject e = new JsonObject();
            e.addProperty("id", r.id());
            if (crew.rankName(r) != null) {
                e.addProperty("name", crew.rankName(r));
            }
            JsonObject rights = new JsonObject();
            for (CrewRight right : CrewRight.values()) {
                rights.addProperty(right.id(), crew.has(r, right));
            }
            e.add("rights", rights);
            if (crew.cap(r) != CrewRules.UNLIMITED) {
                e.addProperty("cap", Money.format(crew.cap(r), locale));
            }
            ranks.add(e);
        }
        j.add("ranks", ranks);

        if (crew.has(me.rank(), CrewRight.INVITE)) {
            j.add("invited", pending(crew.invites()));
            j.add("applications", pending(crew.applications()));
        }
        JsonArray allies = crewList(crews, crew.allies());
        allies.forEach(a -> {
            java.util.Set<DomainAction> denied = crew.allyDenied().getOrDefault(UUID.fromString(a.getAsJsonObject().get("id").getAsString()), java.util.Set.of());
            JsonObject may = new JsonObject();
            for (DomainAction x : DomainAction.values()) {
                may.addProperty(x.id(), !denied.contains(x));
            }
            a.getAsJsonObject().add("may", may);
        });
        j.add("allies", allies);
        j.add("allyRequests", crewList(crews, crew.allyRequests()));

        JsonArray ledger = new JsonArray();
        crew.ledger().stream().limit(LEDGER).forEach(l -> {
            JsonObject e = new JsonObject();
            e.addProperty("minutes", Math.max(0, (CrewService.now() - l.time()) / 60_000L));
            e.addProperty("who", l.who());
            e.addProperty("kind", l.kind());
            e.addProperty("plus", l.delta() > 0);
            e.addProperty("amount", Money.format(Math.abs(l.delta()), locale));
            e.addProperty("reason", l.reason());
            ledger.add(e);
        });
        j.add("ledger", ledger);

        JsonArray acts = new JsonArray();
        crew.acts().stream().limit(ACTS).forEach(a -> {
            JsonObject e = new JsonObject();
            e.addProperty("minutes", Math.max(0, (CrewService.now() - a.time()) / 60_000L));
            e.addProperty("who", a.who());
            e.add("text", WebJson.text(a.text()));
            acts.add(e);
        });
        j.add("acts", acts);
        JsonArray chat = new JsonArray();
        CrewChat.recent(p, crew.id()).forEach(l -> {
            JsonObject e = new JsonObject();
            e.addProperty("minutes", Math.max(0, (CrewService.now() - l.time()) / 60_000L));
            e.addProperty("who", l.who());
            e.addProperty("text", l.text());
            if (l.from() != null) {
                e.addProperty("from", l.from());
            }
            chat.add(e);
        });
        j.add("chat", chat);

        CrewContracts contracts = CrewContracts.get(p.server);
        Contract c = contracts.current(crew);
        if (c != null) {
            JsonObject e = new JsonObject();
            e.addProperty("type", c.type.id());
            e.addProperty("order", c.order.id());
            e.add("label", WebJson.text(ContractTargets.label(c)));
            e.add("icon", WebJson.item(ContractTargets.icon(c)));
            ContractsViews.hints(e, c);
            e.addProperty("change", contracts.changeable(crew));
            e.addProperty("changeCost", CrewConfig.contractChangeCents());
            e.addProperty("required", c.required);
            e.addProperty("progress", c.progress);
            e.addProperty("completed", c.completed);
            e.addProperty("mine", contracts.part(crew, p.getUUID()));
            e.addProperty("minimum", CrewContractMath.minimum(c.required, CrewConfig.contractMinShare()));
            e.addProperty("deliverable", ContractService.get(p.server).countDeliverable(p, c));
            JsonArray rewards = new JsonArray();
            for (Reward r : c.rewards) {
                rewards.add(WebJson.text(r.describe(locale)));
            }
            e.add("rewards", rewards);
            j.add("contract", e);
        }
        return j;
    }

    private static JsonArray pending(java.util.Map<UUID, Crew.Pending> m) {
        JsonArray a = new JsonArray();
        m.forEach((id, x) -> {
            JsonObject e = new JsonObject();
            e.addProperty("id", id.toString());
            e.addProperty("name", x.name());
            a.add(e);
        });
        return a;
    }

    private static JsonArray crewList(CrewService crews, java.util.Set<UUID> ids) {
        JsonArray a = new JsonArray();
        ids.forEach(id -> crews.byId(id).ifPresent(c -> a.add(brief(c))));
        return a;
    }

}
