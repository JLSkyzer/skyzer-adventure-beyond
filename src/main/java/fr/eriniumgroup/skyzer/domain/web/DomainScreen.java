package fr.eriniumgroup.skyzer.domain.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.domain.AccessLevel;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAccess;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainCommands;
import fr.eriniumgroup.skyzer.domain.DomainConfig;
import fr.eriniumgroup.skyzer.domain.DomainPlaces;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainRules;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.Relation;
import fr.eriniumgroup.skyzer.domain.net.DomainNetwork;
import fr.eriniumgroup.skyzer.domain.net.DomainTracker;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Écran {@code domain}. L'état dit ce qu'on peut faire ; {@link DomainService} revérifie tout. */
public final class DomainScreen {

    public static final String SCREEN = "domain";
    /** La carte montre 21 × 21 chunks. */
    public static final int RADIUS = 10;
    /** Jusqu'où l'on fait glisser la carte depuis la Balise. */
    private static final int MAX_PAN = 24;

    private record View(UUID domain, int x, int z) {}

    private static final Map<UUID, View> VIEWS = new HashMap<>();

    @FunctionalInterface
    private interface Action {
        DomainResult run(ServerPlayer p, Domain d, JsonObject in);
    }

    private DomainScreen() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, payload) -> open(p, DomainCommands.current(p)));
        WebActionRouter.register(SCREEN, "show", (p, in) -> withId(p, str(in, "id"), d -> {
            if (DomainService.get(p.server).homesOf(p.getUUID()).contains(d)) {
                VIEWS.put(p.getUUID(), home(d));
                push(p, null);
            }
        }));
        WebActionRouter.register(SCREEN, "pan", (p, in) -> {
            Domain d = viewed(p);
            if (d != null) {
                int bx = d.beacon().getX() >> 4, bz = d.beacon().getZ() >> 4;
                VIEWS.put(p.getUUID(), new View(d.id(), clamp(num(in, "x"), bx), clamp(num(in, "z"), bz)));
                push(p, null);
            }
        });
        WebActionRouter.register(SCREEN, "borders", (p, in) -> DomainNetwork.toggleBorders(p));
        on("buy", (p, d, in) -> DomainService.get(p.server).buy(p, d, chunks(in), cents(in)));
        on("release", (p, d, in) -> DomainService.get(p.server).release(p, d, chunks(in)));
        on("release_all", (p, d, in) -> DomainService.get(p.server).release(p, d, new ArrayList<>(d.bought().keySet())));
        on("level", (p, d, in) -> {
            DomainAction a = DomainAction.byId(str(in, "action"));
            AccessLevel l = AccessLevel.byId(str(in, "level"));
            return a == null || l == null ? DomainResult.fail("bad_selection") : DomainService.get(p.server).setLevel(p, d, a, l);
        });
        on("visible", (p, d, in) -> DomainService.get(p.server).setVisible(p, d, bool(in, "on")));
        on("grant", (p, d, in) -> {
            GameProfile to = PlayerLookup.resolve(p.server, str(in, "name").strip()).orElse(null);
            return to == null ? DomainResult.fail("unknown_player") : DomainService.get(p.server).grant(p, d, to.getId(), to.getName(),
                    EnumSet.allOf(DomainAction.class), num(in, "days"));
        });
        on("revoke", (p, d, in) -> {
            UUID id = uuid(str(in, "id"));
            return id == null ? DomainResult.fail("bad_selection") : DomainService.get(p.server).revoke(p, d, id);
        });
        on("unlock", (p, d, in) -> DomainService.get(p.server).setLock(p, d, List.of(new BlockPos(num(in, "x"), num(in, "y"), num(in, "z"))), null));
        on("bring", (p, d, in) -> DomainService.get(p.server).bringToCrew(p, d));
    }

    private static void on(String name, Action action) {
        WebActionRouter.register(SCREEN, name, (p, in) -> {
            Domain d = viewed(p);
            if (Guard.realPlayer(p) && d != null) {
                push(p, action.run(p, d, in));
            }
        });
    }

    private static View home(Domain d) {
        return new View(d.id(), d.beacon().getX() >> 4, d.beacon().getZ() >> 4);
    }

    public static void open(ServerPlayer p, @Nullable Domain d) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        if (d == null) {
            VIEWS.remove(p.getUUID());
        } else {
            VIEWS.put(p.getUUID(), home(d));
        }
        WebNet.open(p, SCREEN, state(p, null), null);
    }

    private static void push(ServerPlayer p, @Nullable DomainResult message) {
        WebNet.push(p, SCREEN, state(p, message));
    }

    @Nullable
    private static Domain viewed(ServerPlayer p) {
        View v = VIEWS.get(p.getUUID());
        return v == null ? null : DomainService.get(p.server).byId(v.domain()).orElse(null);
    }

    /** Un Domaine change : les écrans qui le montrent suivent. */
    public static void refresh(MinecraftServer server, Domain d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            View v = VIEWS.get(p.getUUID());
            if (v != null && v.domain().equals(d.id()) && WebSessions.current(p).filter(SCREEN::equals).isPresent()) {
                push(p, null);
            }
        }
    }

    public static void forget(UUID player) {
        VIEWS.remove(player);
    }

    // ---------------------------------------------------------------- lecture des demandes

    private static int clamp(int v, int around) {
        return Math.max(around - MAX_PAN, Math.min(around + MAX_PAN, v));
    }

    private static String str(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 64 ? v.getAsString() : "";
    }

    private static boolean bool(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isBoolean() && v.getAsBoolean();
    }

    private static int num(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isNumber() ? v.getAsInt() : 0;
    }

    private static long cents(JsonObject in) {
        return in.get("total") instanceof JsonPrimitive v && v.isNumber() ? v.getAsLong() : -1;
    }

    @Nullable
    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Sélection : liste plate {@code [x, z, x, z…]}. */
    private static Set<Long> chunks(JsonObject in) {
        Set<Long> s = new HashSet<>();
        if (in.get("chunks") instanceof JsonArray a && a.size() % 2 == 0 && a.size() <= 2 * DomainService.BATCH_MAX) {
            for (int i = 0; i < a.size(); i += 2) {
                JsonElement x = a.get(i), z = a.get(i + 1);
                if (x instanceof JsonPrimitive px && px.isNumber() && z instanceof JsonPrimitive pz && pz.isNumber()) {
                    s.add(ChunkPos.asLong(px.getAsInt(), pz.getAsInt()));
                }
            }
        }
        return s;
    }

    private static void withId(ServerPlayer p, String id, java.util.function.Consumer<Domain> action) {
        UUID u = uuid(id);
        if (u != null) {
            DomainService.get(p.server).byId(u).ifPresent(action);
        }
    }

    // ---------------------------------------------------------------- état

    public static JsonObject state(ServerPlayer p, @Nullable DomainResult message) {
        DomainService s = DomainService.get(p.server);
        JsonObject o = new JsonObject();
        JsonArray homes = new JsonArray();
        s.homesOf(p.getUUID()).forEach(d -> {
            JsonObject j = new JsonObject();
            j.addProperty("id", d.id().toString());
            j.add("title", WebJson.text(DomainService.title(d)));
            j.addProperty("at", d.beacon().getX() + ", " + d.beacon().getZ());
            homes.add(j);
        });
        o.add("homes", homes);
        Domain d = viewed(p);
        ServerLevel level = d == null ? null : p.server.getLevel(d.dim());
        if (level != null) {
            o.add("domain", domain(p, s, d));
            o.add("map", map(p, s, d, level, VIEWS.get(p.getUUID())));
        }
        if (message != null) {
            JsonObject m = new JsonObject();
            m.add("text", WebJson.text(message.text()));
            m.addProperty("ok", message.ok());
            o.add("message", m);
        }
        return BookTabs.decorate(p, SCREEN, o);
    }

    private static JsonObject domain(ServerPlayer p, DomainService s, Domain d) {
        JsonObject j = new JsonObject();
        boolean manage = DomainAccess.canManage(d, p.getUUID());
        j.addProperty("id", d.id().toString());
        j.add("title", WebJson.text(DomainService.title(d)));
        j.addProperty("color", String.format("#%06x", DomainTracker.color(d)));
        j.addProperty("crew", d.owner().crew());
        j.addProperty("manage", manage);
        j.addProperty("size", d.size());
        if (d.endsAt() != 0) {
            j.addProperty("endsIn", Math.max(0, (d.endsAt() - DomainService.now()) / 86_400_000L));
        }
        if (!manage) {
            return j;
        }
        j.addProperty("total", s.chunksOf(d.owner()));
        j.addProperty("max", s.maxChunks(d.owner()));
        j.addProperty("balance", s.balance(d.owner()));
        j.addProperty("visible", d.visible());
        j.addProperty("bring", !d.owner().crew() && CrewIndex.crewOf(p.getUUID()) != null && s.ownerFor(p, true) != null);
        JsonArray prices = new JsonArray();
        long sum = 0;
        for (int i = 0; i < DomainService.BATCH_MAX; i++) {
            sum += DomainRules.price(DomainConfig.baseCents(), DomainConfig.step(), d.bought().size() + i);
            prices.add(sum);
        }
        j.add("prices", prices);
        JsonObject levels = new JsonObject();
        for (DomainAction a : DomainAction.values()) {
            levels.addProperty(a.id(), d.level(a).id());
        }
        j.add("levels", levels);
        JsonArray grants = new JsonArray();
        d.grants().forEach((id, g) -> {
            JsonObject e = new JsonObject();
            e.addProperty("id", id.toString());
            e.addProperty("name", g.name());
            if (g.until() != 0) {
                e.addProperty("days", Math.max(1, (g.until() - DomainService.now() + 86_399_999L) / 86_400_000L));
            }
            grants.add(e);
        });
        j.add("grants", grants);
        JsonArray locks = new JsonArray();
        d.locks().forEach((pos, l) -> {
            BlockPos at = BlockPos.of(pos);
            JsonObject e = new JsonObject();
            e.addProperty("x", at.getX());
            e.addProperty("y", at.getY());
            e.addProperty("z", at.getZ());
            e.addProperty("name", l.name());
            if (l.rank() != null) {
                e.addProperty("rank", l.rank());
            }
            locks.add(e);
        });
        j.add("locks", locks);
        return j;
    }

    private static JsonObject map(ServerPlayer p, DomainService s, Domain d, ServerLevel level, View v) {
        JsonObject m = new JsonObject();
        m.addProperty("x", v.x());
        m.addProperty("z", v.z());
        m.addProperty("r", RADIUS);
        m.addProperty("bx", d.beacon().getX() >> 4);
        m.addProperty("bz", d.beacon().getZ() >> 4);
        m.addProperty("here", level == p.level());
        m.addProperty("px", p.chunkPosition().x);
        m.addProperty("pz", p.chunkPosition().z);
        JsonArray areas = new JsonArray();
        Set<Long> taken = new HashSet<>();
        for (Domain x : s.all()) {
            Relation r = DomainAccess.relation(x, p.getUUID());
            if (x.dim() != d.dim() || x != d && !x.visible() && r == Relation.STRANGER) {
                continue;
            }
            JsonArray cells = new JsonArray();
            for (long c : x.chunks()) {
                int cx = ChunkPos.getX(c), cz = ChunkPos.getZ(c);
                if (Math.abs(cx - v.x()) <= RADIUS && Math.abs(cz - v.z()) <= RADIUS) {
                    cells.add(cx);
                    cells.add(cz);
                    taken.add(c);
                }
            }
            if (!cells.isEmpty()) {
                JsonObject a = new JsonObject();
                a.add("title", WebJson.text(DomainService.title(x)));
                a.addProperty("color", String.format("#%06x", DomainTracker.color(x)));
                a.addProperty("mine", x == d);
                a.add("cells", cells);
                areas.add(a);
            }
        }
        m.add("areas", areas);
        if (DomainAccess.canManage(d, p.getUUID())) {
            // où l'on ne peut pas s'étendre : la carte grise ces cases avant qu'on les choisisse
            JsonArray blocked = new JsonArray();
            for (int x = v.x() - RADIUS; x <= v.x() + RADIUS; x++) {
                for (int z = v.z() - RADIUS; z <= v.z() + RADIUS; z++) {
                    long c = ChunkPos.asLong(x, z);
                    if (!taken.contains(c) && (DomainPlaces.whyNotCheap(level, c, d.owner(), d) != null || level.hasChunk(x, z) && DomainPlaces.inSharedPlace(level, c))) {
                        blocked.add(x);
                        blocked.add(z);
                    }
                }
            }
            m.add("blocked", blocked);
            JsonArray bought = new JsonArray();
            d.bought().forEach((c, paid) -> {
                bought.add(ChunkPos.getX(c));
                bought.add(ChunkPos.getZ(c));
                bought.add(DomainRules.refund(paid, DomainConfig.refundShare()));
            });
            m.add("bought", bought);
        }
        return m;
    }
}
