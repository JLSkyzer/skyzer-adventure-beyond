package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Way;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelHandlers;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import fr.eriniumgroup.skyzer.warehouse.panel.StockFeed;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/**
 * Pages de la Station de craft, de la Station d'automatisation et du Terminal de dépôt. Le bloc visé est toujours celui du menu
 * que le serveur a ouvert ; la page dit « cette carte, cette quantité », le serveur relit tout.
 */
public final class CraftHandlers {

    /** Ce qu'un joueur a déjà sous les yeux. */
    private static final class Seen {
        final StockFeed stock = new StockFeed();
        final Map<String, String> parts = new HashMap<>();
        /** Carte ouverte dans la fenêtre de commande. */
        String chosen = "";
        final WishFeed wish = new WishFeed();
        /** Objets de tout le jeu trouvés par la recherche, pour la carte intelligente. */
        List<ItemKey> found = List.of();

        void put(JsonObject out, String key, JsonElement value) {
            String text = value.toString();
            if (!text.equals(parts.put(key, text))) {
                out.add(key, value);
            }
        }
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private CraftHandlers() {}

    private record Ctx(AbstractContainerMenu menu, WarehouseBlockEntity be, @Nullable WarehouseNet net, Seen seen, JsonObject in) {
        AutomationMenu cards() {
            return (AutomationMenu) menu;
        }

        AutomationBlockEntity station() {
            return (AutomationBlockEntity) be;
        }
    }

    public static void register() {
        for (String screen : List.of(StationMenu.SCREEN, AutomationMenu.SCREEN)) {
            reg(screen, "pick", (p, c) -> {
                String token = OrderFeed.string(c.in, "item");
                ItemKey k = StockFeed.find(c.net, token);
                GhostMenu m = (GhostMenu) c.menu;
                if (m instanceof AutomationMenu) {
                    k = k != null ? k : c.seen.found.stream().filter(f -> f.token().equals(token)).findFirst().orElse(null);
                }
                if (m instanceof AutomationMenu a && a.machine.equals(Card.SMART)) {
                    a.setGhost(Card.GRID, k == null ? ItemStack.EMPTY : k.stack(1));
                    return;
                }
                m.setBrush(k == null || k.matches(m.brush()) ? ItemStack.EMPTY : k.stack(1));
            });
            reg(screen, "clear", (p, c) -> ((GhostMenu) c.menu).clearGhosts());
        }
        for (String screen : List.of(StationMenu.SCREEN, AutomationMenu.SCREEN, OutputMenu.SCREEN)) {
            for (String action : OrderFeed.ACTIONS) {
                reg(screen, action, (p, c) -> {
                    if (WarehouseAccess.may(p, c.be, WarehouseRight.CRAFT)) {
                        OrderFeed.act(p, c.net, action, c.in);
                    } else {
                        say(p, screen, Texts.tr("warehouse.denied." + WarehouseRight.CRAFT.id()), false);
                    }
                });
            }
        }
        reg(StationMenu.SCREEN, "order", (p, c) -> order(p, c, table(p, (StationMenu) c.menu)));
        reg(AutomationMenu.SCREEN, "machine", (p, c) -> {
            String id = OrderFeed.string(c.in, "id");
            if (id.equals(Card.SMART) || OrderFeed.ids(c.net).contains(id)) {
                if (id.equals(Card.SMART) != c.cards().machine.equals(Card.SMART)) {
                    c.cards().clearGhosts();
                }
                c.cards().machine = id;
            }
        });
        reg(AutomationMenu.SCREEN, "search", (p, c) -> c.seen.found = PanelHandlers.named(c.in));
        reg(AutomationMenu.SCREEN, "write", (p, c) -> {
            Card<ItemKey> card = c.cards().card(p.level());
            boolean ok = card != null && c.station().write(card);
            say(p, AutomationMenu.SCREEN, Texts.tr(card == null ? "warehouse.card.bad" : ok ? "warehouse.card.written" : c.station().blank() == 0 ? "warehouse.card.none" : "warehouse.card.full"), ok);
            if (ok) {
                c.cards().clearGhosts();
            }
        });
        reg(AutomationMenu.SCREEN, "choose", (p, c) -> {
            c.seen.chosen = OrderFeed.string(c.in, "id");
            Card<ItemKey> card = OrderFeed.find(c.net, c.seen.chosen);
            c.seen.wish.want(card != null && card.smart() ? card.result().key() : null, 1);
        });
        reg(AutomationMenu.SCREEN, "wish", (p, c) -> c.seen.wish.want(c.seen.wish.key(), OrderFeed.count(c.in, "count")));
        reg(AutomationMenu.SCREEN, "make", (p, c) -> c.seen.wish.make(p, c.be, (text, ok) -> say(p, AutomationMenu.SCREEN, text, ok)));
        reg(AutomationMenu.SCREEN, "buy", (p, c) -> c.seen.wish.buy(p, c.be, c.net, OrderFeed.count(c.in, "total"), (text, ok) -> say(p, AutomationMenu.SCREEN, text, ok)));
        reg(AutomationMenu.SCREEN, "order", (p, c) -> order(p, c, OrderFeed.find(c.net, c.seen.chosen)));
        reg(AutomationMenu.SCREEN, "copy", (p, c) -> own(c, w -> c.cards().show(w.card())));
        reg(AutomationMenu.SCREEN, "erase", (p, c) -> own(c, w -> c.station().erase(w.id())));
        reg(AutomationMenu.SCREEN, "take", (p, c) -> own(c, w -> ItemHandlerHelper.giveItemToPlayer(p, c.station().take(w.id()))));
        reg(AutomationMenu.SCREEN, "blank", (p, c) -> {
            if (c.station().blank() > 0) {
                ItemHandlerHelper.giveItemToPlayer(p, c.station().takeBlank());
            }
        });
    }

    private static void own(Ctx c, java.util.function.Consumer<AutomationBlockEntity.Written> body) {
        UUID id = OrderFeed.uuid(OrderFeed.string(c.in, "id"));
        AutomationBlockEntity.Written w = id == null ? null : c.station().card(id);
        if (w != null) {
            body.accept(w);
        }
    }

    private static void order(ServerPlayer p, Ctx c, @Nullable Card<ItemKey> card) {
        WarehouseService.Asked a = card == null ? new WarehouseService.Asked(0, Texts.tr("warehouse.order.bad")) : OrderFeed.order(p, c.be, card, c.in);
        say(p, ((fr.eriniumgroup.skyzer.web.HybridMenu) c.menu).webScreen(), a.message(), a.count() > 0);
    }

    /** Ce que la grille du menu fabrique maintenant. */
    @Nullable
    private static Card<ItemKey> table(ServerPlayer p, StationMenu m) {
        return Cards.table(p.level(), IntStream.range(0, Card.GRID).mapToObj(m::ghost).toList());
    }

    /** « + » de JEI : remplit les images. Parmi les variantes d'une case, celle dont l'Entrepôt a le plus. */
    public static void fill(ServerPlayer p, C2SFillCard m) {
        if (!(p.containerMenu instanceof GhostMenu g) || g.containerId != m.menu() || !g.stillValid(p) || !(p.level().getBlockEntity(g.pos()) instanceof WarehouseBlockEntity be)) {
            return;
        }
        WarehouseNet net = net(p, be);
        if (g instanceof AutomationMenu a && a.machine.equals(Card.SMART) && !m.out().isEmpty()) {
            a.setGhost(Card.GRID, m.out().get(0).copyWithCount(1));
            filled(p, g, be);
            return;
        }
        if (g instanceof AutomationMenu a) {
            // le type de la recette désigne la machine exacte ; sans lui, un des blocs que JEI montre à côté
            List<String> all = List.copyOf(OrderFeed.ids(net)), typed = all.stream().filter(x -> m.machines().stream().anyMatch(t -> t.startsWith(C2SFillCard.TYPE) && Machines.does(x, t.substring(C2SFillCard.TYPE.length())))).toList();
            List<String> able = !typed.isEmpty() ? typed : all.stream().filter(x -> m.machines().contains(x) || m.machines().contains(Machines.shown(x))).toList();
            String id = able.contains(a.machine) ? a.machine : able.isEmpty() ? null : able.get(0);
            if (id == null) {
                say(p, AutomationMenu.SCREEN, Texts.tr("warehouse.jei.no_machine"), false);
                return;
            }
            a.machine = id;
            if (!id.isEmpty() && exact(p, a, net, m)) {
                filled(p, g, be);
                return;
            }
        }
        g.clearGhosts();
        for (int i = 0; i < Math.min(Card.GRID, m.in().size()); i++) {
            g.setGhost(i, best(net, m.in().get(i)));
        }
        if (g instanceof AutomationMenu a && !a.machine.isEmpty()) {
            for (int i = 0; i < Math.min(Card.GRID, m.out().size()); i++) {
                g.setGhost(Card.GRID + i, best(net, List.of(m.out().get(i))));
            }
        }
        filled(p, g, be);
    }

    /** La page montre la recette posée, quelle que soit la sous-page d'où le joueur est parti consulter JEI. */
    private static void filled(ServerPlayer p, GhostMenu g, WarehouseBlockEntity be) {
        refresh(p, g, be);
        JsonObject o = new JsonObject();
        o.addProperty("filled", p.level().getGameTime());
        WebNet.patch(p, ((fr.eriniumgroup.skyzer.web.HybridMenu) g).webScreen(), o);
    }

    /** La recette que JEI montre, retrouvée dans le carnet : ses quantités, ses fluides et ses résultats sont ceux du serveur. */
    private static boolean exact(ServerPlayer p, AutomationMenu a, @Nullable WarehouseNet net, C2SFillCard m) {
        for (ItemStack out : m.out()) {
            ItemKey goal = ItemKey.of(out);
            for (Way<ItemKey> w : WarehouseService.get(p.server).plans().ways(goal)) {
                if (!Machines.cold(w.machine()).equals(a.machine) || !m.in().stream().filter(l -> !l.isEmpty()).allMatch(l -> w.needs().stream().anyMatch(n -> l.stream().anyMatch(s -> n.any().contains(ItemKey.of(s)))))
                        || !w.needs().stream().allMatch(n -> DropItem.is(n.any().get(0)) || m.in().stream().anyMatch(l -> l.stream().anyMatch(s -> n.any().contains(ItemKey.of(s)))))) {
                    continue;
                }
                a.clearGhosts();
                for (int i = 0; i < Math.min(Card.GRID, w.needs().size()); i++) {
                    Way.Need<ItemKey> n = w.needs().get(i);
                    a.setGhost(i, best(net, n.any().stream().map(k -> k.stack(1)).toList()).copyWithCount((int) n.count()));
                }
                List<Card.Part<ItemKey>> gives = new java.util.ArrayList<>(List.of(new Card.Part<>(goal, w.each(goal))));
                w.outputs().stream().filter(o -> !o.key().equals(goal)).limit(Card.GRID - 1).forEach(gives::add);
                for (int i = 0; i < gives.size(); i++) {
                    a.setGhost(Card.GRID + i, gives.get(i).key().stack(gives.get(i).count()));
                }
                return true;
            }
        }
        return false;
    }

    private static ItemStack best(@Nullable WarehouseNet net, List<ItemStack> any) {
        ItemStack best = ItemStack.EMPTY;
        long most = -1;
        for (ItemStack s : any) {
            long n = s.isEmpty() || s.hasTag() && s.getTag().toString().length() > C2SFillCard.MAX_TAG ? -1 : net == null ? 0 : net.stock().getOrDefault(ItemKey.of(s), 0L);
            if (n > most) {
                most = n;
                best = s;
            }
        }
        return best;
    }

    // --- ouverture et suivi ---

    public static void openStation(ServerPlayer p, CraftStationBlockEntity be) {
        open(p, be, StationMenu.SCREEN, new SimpleMenuProvider((id, inv, pl) -> new StationMenu(id, inv, be.getBlockPos()), name(be)));
    }

    public static void openAutomation(ServerPlayer p, AutomationBlockEntity be) {
        open(p, be, AutomationMenu.SCREEN, new SimpleMenuProvider((id, inv, pl) -> new AutomationMenu(id, inv, be.getBlockPos()), name(be)));
    }

    public static void openOutput(ServerPlayer p, OutputBlockEntity be) {
        open(p, be, OutputMenu.SCREEN, new SimpleMenuProvider((id, inv, pl) -> new OutputMenu(id, inv, be.getBlockPos(), be), name(be)));
    }

    private static Component name(WarehouseBlockEntity be) {
        return be.getBlockState().getBlock().getName();
    }

    private static void open(ServerPlayer p, WarehouseBlockEntity be, String screen, SimpleMenuProvider menu) {
        BlockPos pos = be.getBlockPos();
        Seen seen = new Seen();
        WebNet.openMenu(p, menu, buf -> buf.writeBlockPos(pos), screen, state(p, null, screen, be, seen), pos);
        SEEN.put(p.getUUID(), seen);
    }

    public static void tick(MinecraftServer server) {
        if (SEEN.isEmpty() || server.getTickCount() % 10 != 3) {
            return;
        }
        SEEN.keySet().removeIf(id -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            return p == null || pos(p.containerMenu) == null;
        });
        for (UUID id : List.copyOf(SEEN.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p.level().getBlockEntity(pos(p.containerMenu)) instanceof WarehouseBlockEntity be) {
                refresh(p, p.containerMenu, be);
            }
        }
    }

    @Nullable
    private static BlockPos pos(AbstractContainerMenu m) {
        return m instanceof GhostMenu g ? g.pos() : m instanceof OutputMenu o ? o.pos() : null;
    }

    private static void refresh(ServerPlayer p, AbstractContainerMenu m, WarehouseBlockEntity be) {
        Seen seen = SEEN.get(p.getUUID());
        if (seen != null) {
            String screen = ((fr.eriniumgroup.skyzer.web.HybridMenu) m).webScreen();
            WebNet.patch(p, screen, state(p, m, screen, be, seen));
        }
    }

    /** @param m {@code null} à l'ouverture : les cases sont encore vides */
    private static JsonObject state(ServerPlayer p, @Nullable AbstractContainerMenu m, String screen, WarehouseBlockEntity be, Seen seen) {
        WarehouseService service = WarehouseService.get(p.server);
        WarehouseNet net = net(p, be);
        JsonObject o = new JsonObject(), live = new JsonObject();
        live.addProperty("status", (net == null ? BlockStatus.NO_DATA : be.status()).id());
        seen.put(o, "orders", OrderFeed.orders(service, net, p));
        if (!screen.equals(OutputMenu.SCREEN)) {
            JsonObject stock = seen.stock.diff(service, net);
            if (stock.size() > 0) {
                o.add("stock", stock);
            }
            ItemStack brush = m == null ? ItemStack.EMPTY : ((GhostMenu) m).brush();
            live.addProperty("brush", brush.isEmpty() ? "" : ItemKey.of(brush).token());
        }
        if (screen.equals(StationMenu.SCREEN)) {
            seen.put(o, "quote", whole(OrderFeed.quote(service, net, m == null ? null : table(p, (StationMenu) m))));
        }
        if (be instanceof AutomationBlockEntity a) {
            AutomationMenu am = (AutomationMenu) m;
            live.addProperty("blank", a.blank());
            live.addProperty("machine", am == null ? "" : am.machine);
            Card<ItemKey> drawn = am == null ? null : am.card(p.level());
            live.addProperty("ready", drawn != null);
            if (drawn != null && (drawn.grid() || drawn.smart())) {
                live.add("result", StockFeed.item(drawn.result().key()));
                live.addProperty("resultCount", drawn.result().count());
            }
            live.addProperty("odds", drawn == null ? 1 : drawn.odds());
            live.addProperty("wet", am == null ? "" : IntStream.range(0, 2 * Card.GRID).filter(am::drop)
                    .mapToObj(i -> am.ghost(i).stack(1).getHoverName().getString() + " " + am.count(i) + " mB").distinct().collect(java.util.stream.Collectors.joining(", ")));
            seen.put(o, "machines", OrderFeed.machines(net));
            com.google.gson.JsonArray found = new com.google.gson.JsonArray();
            seen.found.forEach(k -> {
                JsonObject x = new JsonObject();
                x.addProperty("token", k.token());
                x.add("item", StockFeed.item(k));
                found.add(x);
            });
            seen.put(o, "found", found);
            com.google.gson.JsonArray cards = new com.google.gson.JsonArray();
            a.cards().forEach(w -> cards.add(OrderFeed.card(w)));
            seen.put(o, "cards", cards);
            seen.put(o, "quote", whole(OrderFeed.quote(service, net, OrderFeed.find(net, seen.chosen))));
            seen.put(o, "wish", whole(seen.wish.json(p, service, net)));
        }
        seen.put(o, "live", live);
        return o;
    }

    /** Une page fusionne ce qu'elle reçoit : un devis va dans une liste, qui est toujours remplacée en entier. */
    public static com.google.gson.JsonArray whole(JsonObject quote) {
        com.google.gson.JsonArray a = new com.google.gson.JsonArray();
        if (quote.size() > 0) {
            a.add(quote);
        }
        return a;
    }

    @Nullable
    private static WarehouseNet net(ServerPlayer p, WarehouseBlockEntity be) {
        return WarehouseService.get(p.server).net(be);
    }

    public static void say(ServerPlayer p, String screen, Component text, boolean ok) {
        JsonObject m = new JsonObject();
        m.add("text", WebJson.text(text));
        m.addProperty("ok", ok);
        m.addProperty("at", p.level().getGameTime());
        JsonObject o = new JsonObject();
        o.add("message", m);
        WebNet.patch(p, screen, o);
        p.playNotifySound((ok ? WarehouseSounds.ORDER : WarehouseSounds.DENIED).get(), SoundSource.BLOCKS, 1F, 1F);
    }

    private static void reg(String screen, String action, BiConsumer<ServerPlayer, Ctx> body) {
        WebActionRouter.register(screen, action, (p, in) -> {
            AbstractContainerMenu m = p.containerMenu;
            Seen seen = SEEN.get(p.getUUID());
            if (seen != null && Guard.realPlayer(p) && m instanceof fr.eriniumgroup.skyzer.web.HybridMenu h && h.webScreen().equals(screen) && m.stillValid(p)
                    && pos(m) != null && p.level().getBlockEntity(pos(m)) instanceof WarehouseBlockEntity be) {
                body.accept(p, new Ctx(m, be, net(p, be), seen, in));
                refresh(p, m, be);
            }
        });
    }

    public static void forget(UUID player) {
        SEEN.remove(player);
    }

    public static void clear() {
        SEEN.clear();
    }
}
