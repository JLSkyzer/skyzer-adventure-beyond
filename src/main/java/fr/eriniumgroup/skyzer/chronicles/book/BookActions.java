package fr.eriniumgroup.skyzer.chronicles.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.editor.EditorActions;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleIds;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.network.ChroniclesNetwork;
import fr.eriniumgroup.skyzer.chronicles.objective.CheckboxObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.chronicles.tracking.ItemMatch;
import fr.eriniumgroup.skyzer.chronicles.tracking.PossessionTicker;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Actions de la page {@code book} : des demandes, que le serveur revalide toutes (§16). */
public final class BookActions implements ChroniclesService.Listener {

    public static final String SCREEN = "book";

    /** Chapitre affiché par joueur (pour n'envoyer que ses différences). */
    private static final Map<UUID, String> VIEWING = new ConcurrentHashMap<>();
    private static final IndexFeed INDEX = new IndexFeed(SCREEN, "index", BookJson::index);
    /** Quêtes changées depuis la dernière différence envoyée : cent changements d'un coup n'en font qu'une. */
    private static final Map<UUID, Set<String>> CHANGED = new ConcurrentHashMap<>();
    /** Au-delà, la page est redonnée en entier. */
    private static final int MANY = 500;

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, payload) -> openBook(p));
        WebActionRouter.register(SCREEN, "init", (p, in) -> show(p, VIEWING.get(p.getUUID()), true));
        WebActionRouter.register(SCREEN, "chapter.open", (p, in) -> show(p, id(in, "chapter"), false));
        WebActionRouter.register(SCREEN, "quest.claim", (p, in) -> {
            String quest = id(in, "quest");
            if (enabled(p) && quest != null) {
                ChroniclesService.get(p.server).claim(p, quest, picks(in));
                flush(p);
            }
        });
        WebActionRouter.register(SCREEN, "quest.claim_all", (p, in) -> {
            if (enabled(p)) {
                ChroniclesService.get(p.server).claimAll(p);
                flush(p);
            }
        });
        WebActionRouter.register(SCREEN, "objective.check", (p, in) -> {
            if (enabled(p)) {
                check(p, id(in, "quest"), index(in));
                flush(p);
            }
        });
        WebActionRouter.register(SCREEN, "objective.deliver", (p, in) -> {
            if (enabled(p)) {
                deliver(p, id(in, "quest"), index(in), in.has("special") && in.get("special").getAsBoolean());
                flush(p);
            }
        });
        WebActionRouter.register(SCREEN, "quest.follow", (p, in) -> {
            if (enabled(p)) {
                follow(p, id(in, "quest"));
            }
        });
        WebActionRouter.register(SCREEN, "editor.open", (p, in) -> EditorActions.open(p));
        ChroniclesService.addListener(new BookActions());
    }

    public static boolean openBook(ServerPlayer p) {
        if (!Guard.realPlayer(p) || !enabled(p)) {
            return false;
        }
        refreshState(p);
        JsonObject state = BookJson.forPlayer(p, ChroniclesService.get(p.server).lastChapter(p.getUUID()));
        remember(p, state);
        WebNet.open(p, SCREEN, BookTabs.decorate(p, SCREEN, state), null);
        INDEX.start(p, VIEWING.get(p.getUUID()));
        return true;
    }

    private static boolean enabled(ServerPlayer p) {
        if (ChroniclesConfig.enabled()) {
            return true;
        }
        p.sendSystemMessage(Texts.tr("chronicles.disabled"));
        return false;
    }

    /** Les objectifs d'état sont relus avant d'afficher le livre. */
    private static void refreshState(ServerPlayer p) {
        UUID team = ChroniclesService.get(p.server).teamOf(p.getUUID());
        List<ServerPlayer> members = List.copyOf(TeamResolvers.active().onlineMembers(p.server, team));
        PossessionTicker.evaluate(p.server, team, members.isEmpty() ? List.of(p) : members);
    }

    /** {@code all} : le sommaire repart aussi ; sinon la page garde celui qu'elle a. */
    private static void show(ServerPlayer p, @Nullable String chapter, boolean all) {
        if (!enabled(p)) {
            return;
        }
        refreshState(p);
        push(p, chapter, all);
    }

    private static void push(ServerPlayer p, @Nullable String chapter, boolean all) {
        JsonObject state = BookJson.forPlayer(p, chapter);
        remember(p, state);
        if (all) {
            CHANGED.remove(p.getUUID());
            WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, state));
            INDEX.start(p, VIEWING.get(p.getUUID()));
        } else {
            WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, state), "index");
        }
    }

    private static void remember(ServerPlayer p, JsonObject state) {
        if (state.has("chapter")) {
            String chapter = state.getAsJsonObject("chapter").get("id").getAsString();
            VIEWING.put(p.getUUID(), chapter);
            ChroniclesService.get(p.server).readChapter(p.getUUID(), chapter);
        } else {
            VIEWING.remove(p.getUUID());
        }
    }

    @Nullable
    private static Quest activeQuest(ServerPlayer p, @Nullable String questId, int index) {
        Quest q = questId == null ? null : ChronicleRepository.get().definitions().quests().get(questId);
        if (q == null || index < 0 || index >= q.objectives().size()) {
            return null;
        }
        return ChroniclesService.get(p.server).status(p.getUUID(), questId).active() ? q : null;
    }

    /** Case à cocher d'une quête disponible. */
    public static void check(ServerPlayer p, @Nullable String questId, int index) {
        Quest q = activeQuest(p, questId, index);
        if (q == null || !(q.objectives().get(index) instanceof CheckboxObjective box)) {
            return;
        }
        ChroniclesService service = ChroniclesService.get(p.server);
        if (ChroniclesConfig.enabled() && Guard.realPlayer(p)) {
            service.setProgress(service.teamOf(p.getUUID()), q.id(), index, box.required());
        }
    }

    /** Suit cette quête, ou n'en suit plus aucune ({@code null}). */
    public static void follow(ServerPlayer p, @Nullable String questId) {
        ChroniclesService service = ChroniclesService.get(p.server);
        if (questId != null && !service.status(p.getUUID(), questId).active()) {
            return;
        }
        service.follow(p.getUUID(), questId);
        ChroniclesNetwork.follow(p);
        JsonObject patch = new JsonObject();
        patch.addProperty("followed", questId == null ? "" : questId);
        WebNet.patch(p, SCREEN, patch);
    }

    private static List<Integer> picks(JsonObject in) {
        List<Integer> out = new ArrayList<>();
        if (in.get("picks") instanceof JsonArray a) {
            for (int i = 0; i < Math.min(a.size(), Quest.MAX_REWARDS); i++) {
                out.add(a.get(i).isJsonPrimitive() && a.get(i).getAsJsonPrimitive().isNumber() ? a.get(i).getAsInt() : -1);
            }
        }
        return out;
    }

    /** Nommé, enchanté ou portant des données que l'objectif ne demande pas : pas donné sans l'accord du joueur. */
    private static boolean special(ItemObjective item, ItemStack s) {
        if (s.hasCustomHoverName() || s.isEnchanted()) {
            return true;
        }
        return item.nbt().isEmpty() && s.hasTag() && s.getTag().getAllKeys().stream().anyMatch(k -> !k.equals(ItemStack.TAG_DAMAGE));
    }

    public static void deliver(ServerPlayer p, @Nullable String questId, int index) {
        deliver(p, questId, index, false);
    }

    /**
     * Livraison : retire au plus ce qui manque et l'ajoute au compteur, dans le même appel. Les objets simples partent
     * d'abord ; s'il ne reste que des objets particuliers, la page demande avant de les prendre ({@code special}).
     */
    public static void deliver(ServerPlayer p, @Nullable String questId, int index, boolean special) {
        Quest q = activeQuest(p, questId, index);
        if (q == null || !ChroniclesConfig.enabled() || !Guard.realPlayer(p)
                || !(q.objectives().get(index) instanceof ItemObjective item) || !item.consume()) {
            return;
        }
        ChroniclesService service = ChroniclesService.get(p.server);
        QuestProgress progress = service.progress(p.getUUID(), q.id());
        long current = progress == null || progress.complete ? 0 : progress.counter(index);
        long need = item.required() - current;
        long taken = 0;
        List<ItemStack> kept = new ArrayList<>();
        var inventory = p.getInventory();
        for (boolean particular : new boolean[]{false, true}) {
            for (int i = 0; i < inventory.getContainerSize() && taken < need; i++) {
                if (i >= 36 && i < 40) {
                    continue; // l'armure portée n'est pas livrée
                }
                ItemStack s = inventory.getItem(i);
                if (!ItemMatch.matches(item, s) || special(item, s) != particular) {
                    continue;
                }
                if (particular && !special) {
                    kept.add(s);
                    continue;
                }
                int n = (int) Math.min(s.getCount(), need - taken);
                s.shrink(n);
                taken += n;
            }
        }
        if (!kept.isEmpty()) {
            JsonObject ask = new JsonObject();
            ask.addProperty("quest", q.id());
            ask.addProperty("index", index);
            JsonArray items = new JsonArray();
            kept.stream().limit(4).forEach(s -> items.add(WebJson.item(s)));
            ask.add("items", items);
            JsonObject patch = new JsonObject();
            patch.add("ask", ask);
            WebNet.patch(p, SCREEN, patch);
        }
        if (taken > 0) {
            inventory.setChanged();
            p.containerMenu.broadcastChanges();
            service.setProgress(service.teamOf(p.getUUID()), q.id(), index, current + taken);
        }
    }

    @Override
    public void changed(MinecraftServer server, UUID teamKey, Set<String> quests) {
        for (ServerPlayer p : TeamResolvers.active().onlineMembers(server, teamKey)) {
            if (WebSessions.current(p).filter(SCREEN::equals).isEmpty()) {
                continue;
            }
            CHANGED.computeIfAbsent(p.getUUID(), k -> new LinkedHashSet<>()).addAll(quests);
        }
    }

    /** Chaque tick : ce qui a changé, puis la suite du sommaire. */
    public static void tick(MinecraftServer server) {
        for (UUID id : List.copyOf(CHANGED.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                CHANGED.remove(id);
            } else {
                flush(p);
            }
        }
        INDEX.tick(server);
    }

    /** Envoie tout de suite ce qui attend pour ce joueur : il vient d'agir et regarde la page. */
    private static void flush(ServerPlayer p) {
        Set<String> quests = CHANGED.remove(p.getUUID());
        String chapter = VIEWING.get(p.getUUID());
        if (quests == null || chapter == null || WebSessions.current(p).filter(SCREEN::equals).isEmpty()) {
            return;
        }
        if (quests.size() > MANY) {
            push(p, chapter, true);
        } else {
            WebNet.patch(p, SCREEN, BookJson.progressPatch(p, chapter, quests));
        }
    }

    /**
     * Après une modification des définitions. {@code quests} : les seules quêtes touchées, le reste du sommaire ne repart
     * pas ; {@code null} : tout.
     */
    public static void refreshViewers(MinecraftServer server, @Nullable Set<String> quests) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ChroniclesNetwork.follow(p);
            if (WebSessions.current(p).filter(SCREEN::equals).isEmpty()) {
                continue;
            }
            push(p, VIEWING.get(p.getUUID()), quests == null);
            if (quests != null) {
                CHANGED.computeIfAbsent(p.getUUID(), k -> new LinkedHashSet<>()).addAll(quests);
            }
        }
    }

    public static void forget(UUID player) {
        VIEWING.remove(player);
        CHANGED.remove(player);
        INDEX.forget(player);
    }

    @Nullable
    private static String id(JsonObject in, String name) {
        if (!in.has(name) || !in.get(name).isJsonPrimitive()) {
            return null;
        }
        String v = in.get(name).getAsString();
        return ChronicleIds.valid(v) ? v : null;
    }

    private static int index(JsonObject in) {
        if (!in.has("index") || !in.get("index").isJsonPrimitive() || !in.getAsJsonPrimitive("index").isNumber()) {
            return -1;
        }
        return in.get("index").getAsInt();
    }
}
