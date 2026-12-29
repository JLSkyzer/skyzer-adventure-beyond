package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.craft.Cause;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.Lots;
import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.WorkBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Planner;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.trip.Stop;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les fabrications d'un Entrepôt (S8.5) : partager chaque commande entre les postes libres, faire apporter les ingrédients et
 * remporter ce qui sort. Rien n'est retenu ici : tout se relit dans les commandes, les postes et les tournées.
 */
final class WarehouseOrders {

    static final int WORK_EVERY = 4, PLAN_EVERY = 10;
    /** Commandes en cours par joueur, et résultats par commande. */
    static final int MAX_ORDERS = 32;
    /** Celles en pause comprises. */
    private static final int MAX_KEPT = 4 * MAX_ORDERS;
    /** Objets d'une tournée qui sert plusieurs postes ; au-delà, plusieurs Porteurs se partagent le travail. */
    static final int ROUND = 128;
    static final long MAX_WANTED = 100_000;
    /** Règles d'un Entrepôt, et ticks entre deux regards sur les minimums ou deux calculs pour le même besoin. */
    static final int MAX_RULES = 128, RULES_EVERY = 100, RETRY = 200, RETRY_LONG = 1200;

    private final WarehouseService service;
    private final WarehouseData data;
    private final WarehousePlans plans;
    /** Prochain calcul permis pour une commande bloquée ou un minimum, et ceux en cours. Rien à garder d'un démarrage à l'autre. */
    private final Map<Object, Long> notBefore = new HashMap<>();
    private final Set<Object> searching = new HashSet<>();

    WarehouseOrders(WarehouseService service, WarehouseData data, WarehousePlans plans) {
        this.service = service;
        this.data = data;
        this.plans = plans;
    }

    /** Commandes de cet Entrepôt, la prioritaire d'abord. */
    List<Order> of(WarehouseNet net) {
        return data.orders.stream().filter(o -> net.stores.containsKey(o.store)).toList();
    }

    @Nullable
    private Order find(@Nullable UUID id) {
        return id == null ? null : data.orders.stream().filter(o -> o.id.equals(id)).findFirst().orElse(null);
    }

    // --- demandes d'un joueur ---

    /** Demande de fabriquer au moins {@code wanted} résultats de cette carte. */
    WarehouseService.Asked order(ServerPlayer p, WarehouseBlockEntity from, Card<ItemKey> card, long wanted) {
        WarehouseNet net = service.net(from);
        if (net == null || net.garages.isEmpty()) {
            return new WarehouseService.Asked(0, Texts.tr("warehouse.status." + from.status().id()));
        }
        if (!card.valid(Cards.MAX_COUNT) || wanted <= 0) {
            return new WarehouseService.Asked(0, Texts.tr("warehouse.order.bad"));
        }
        if (tooMany(p.getUUID())) {
            return new WarehouseService.Asked(0, Texts.tr("warehouse.order.many"));
        }
        if (net.works.stream().noneMatch(w -> w.suits(card))) {
            return new WarehouseService.Asked(0, Texts.tr("warehouse.cause.no_place"));
        }
        Order o = new Order(UUID.randomUUID(), p.getUUID(), p.getGameProfile().getName(), from.storeId(), card, card.runsFor(Math.min(wanted, MAX_WANTED)));
        o.output = nearest(net, p.getUUID());
        data.orders.add(o);
        data.setDirty();
        return new WarehouseService.Asked(o.wanted(), Texts.tr("warehouse.order.sent"));
    }

    /** Une demande de ce joueur serait refusée pour l'instant : recherche en cours, ou trop de commandes. */
    boolean busy(UUID player) {
        return searching.contains(player) || tooMany(player);
    }

    private boolean tooMany(UUID player) {
        List<Order> his = data.orders.stream().filter(o -> o.awaited() && !o.cancelled && o.player.equals(player)).toList();
        return his.size() >= MAX_KEPT || his.stream().filter(o -> !o.paused).count() >= MAX_ORDERS;
    }

    boolean cancel(WarehouseNet net, UUID id) {
        return edit(net, id, l -> l.forEach(o -> o.cancelled = true));
    }

    boolean pause(WarehouseNet net, UUID id, boolean on) {
        return edit(net, id, l -> l.forEach(o -> o.paused = on));
    }

    /** Machines écartées comprises : la commande et ses étapes repartent maintenant. */
    boolean retry(WarehouseNet net, UUID id) {
        return edit(net, id, l -> l.forEach(o -> {
            net.works.forEach(w -> {
                if (w instanceof CouplerBlockEntity c) {
                    c.retry(o.id);
                }
            });
            notBefore.remove(o.id);
            o.cause = Cause.NONE;
            o.alarmed = null;
        }));
    }

    boolean first(WarehouseNet net, UUID id) {
        return edit(net, id, l -> {
            data.orders.removeAll(l);
            data.orders.addAll(0, l);
        });
    }

    /** Une commande et les étapes qui travaillent pour elle, dans l'ordre. */
    List<Order> group(UUID head) {
        return data.orders.stream().filter(o -> o.id.equals(head) || head.equals(o.group)).toList();
    }

    private boolean edit(WarehouseNet net, UUID id, java.util.function.Consumer<List<Order>> change) {
        Order o = find(id);
        if (o == null || o.group != null || !net.stores.containsKey(o.store)) {
            return false;
        }
        change.accept(group(id));
        data.setDirty();
        return true;
    }

    // --- l'Entrepôt trouve tout seul ---

    /** Cherche un chemin vers cet objet et lance ses étapes ; ce qui manque est attendu. */
    CompletableFuture<WarehouseService.Asked> make(UUID who, String name, WarehouseBlockEntity from, ItemKey key, long wanted) {
        WarehouseNet net = service.net(from);
        if (net == null || net.garages.isEmpty()) {
            return answer(0, Texts.tr("warehouse.status." + from.status().id()));
        }
        if (wanted <= 0) {
            return answer(0, Texts.tr("warehouse.order.bad"));
        }
        if (tooMany(who)) {
            return answer(0, Texts.tr("warehouse.order.many"));
        }
        if (!searching.add(who)) {
            return answer(0, Texts.tr("warehouse.plan.busy"));
        }
        long n = Math.min(wanted, MAX_WANTED);
        UUID store = from.storeId();
        return service.plan(net, key, n).handle((plan, error) -> {
            searching.remove(who);
            if (error != null || plan.steps().isEmpty()) {
                return new WarehouseService.Asked(0, Texts.tr(error == null && plan.outcome() == Planner.Outcome.TOO_LONG ? "warehouse.plan.too_long" : "warehouse.plan.no_way"));
            }
            Order head = launch(plan, UUID.randomUUID(), who, name, store, n, false);
            return new WarehouseService.Asked(head.wanted(), Texts.tr(plan.outcome() == Planner.Outcome.OK ? "warehouse.order.sent" : "warehouse.plan.waits"));
        });
    }

    private static CompletableFuture<WarehouseService.Asked> answer(long n, net.minecraft.network.chat.Component text) {
        return CompletableFuture.completedFuture(new WarehouseService.Asked(n, text));
    }

    /** Le Terminal de dépôt le plus proche de ce joueur, s'il est dans le même monde. */
    @Nullable
    private UUID nearest(@Nullable WarehouseNet net, UUID player) {
        ServerPlayer p = service.online(player);
        return p == null || net == null ? null : net.outputs.stream().filter(t -> t.getLevel() == p.level() && !net.access(t.storeId()).isEmpty())
                .min(Comparator.comparingDouble(t -> t.getBlockPos().distSqr(p.blockPosition()))).map(OutputBlockEntity::storeId).orElse(null);
    }

    /** Une commande par étape. La dernière donne l'objet voulu ; les autres travaillent pour elle. */
    private Order launch(Planner.Plan<ItemKey> plan, UUID id, UUID player, String name, UUID store, long wanted, boolean quiet) {
        Planner.Step<ItemKey> last = plan.steps().get(plan.steps().size() - 1);
        for (Planner.Step<ItemKey> s : plan.steps().subList(0, plan.steps().size() - 1)) {
            Order o = new Order(UUID.randomUUID(), player, name, store, s.card(), s.runs());
            o.group = id;
            o.quiet = quiet;
            data.orders.add(o);
        }
        Order head = new Order(id, player, name, store, last.card(), last.card().runsFor(wanted));
        head.smart = true;
        head.quiet = quiet;
        head.output = quiet ? null : nearest(service.netOf(store), player);
        data.orders.add(head);
        data.setDirty();
        return head;
    }

    /** Rien n'avance plus pour cette commande : on a retiré un ingrédient, ou une machine. Cherche un autre chemin. */
    private void unblock(WarehouseNet net, Order head, long now) {
        List<Order> group = group(head.id);
        if (head.paused || head.cancelled || head.done() || now < notBefore.getOrDefault(head.id, 0L) || group.stream().anyMatch(o -> !stuck(net, o)) || !searching.add(head.id)) {
            return;
        }
        long left = head.wanted() - head.made;
        service.plan(net, head.card.result().key(), left).whenComplete((plan, error) -> {
            searching.remove(head.id);
            notBefore.put(head.id, service.now() + RETRY);
            // tout a pu changer pendant le calcul
            if (error != null || plan.outcome() != Planner.Outcome.OK || find(head.id) != head || head.paused || head.cancelled || group(head.id).stream().anyMatch(o -> !stuck(net, o))) {
                return;
            }
            data.orders.removeAll(group(head.id));
            launch(plan, head.id, head.player, head.playerName, head.store, left, head.quiet);
        });
    }

    /** Personne n'y travaille, rien n'est en route, et elle attend quelque chose. */
    private boolean stuck(WarehouseNet net, Order o) {
        return o.cause != Cause.NONE && o.cause != Cause.BUSY && net.works.stream().noneMatch(w -> o.id.equals(w.order())) && service.trips().stream().noneMatch(t -> o.id.equals(t.order));
    }

    // --- minimums et interdits ---

    List<Rule> rules(WarehouseNet net) {
        return data.rules.stream().filter(r -> net.stores.containsKey(r.store())).toList();
    }

    Set<ItemKey> banned(WarehouseNet net) {
        return rules(net).stream().filter(Rule::banned).map(Rule::key).collect(java.util.stream.Collectors.toSet());
    }

    boolean rule(ServerPlayer p, WarehouseBlockEntity from, ItemKey key, long min, long batch, boolean banned) {
        return change(p, from, key, old -> new Rule(old.store(), old.player(), old.playerName(), key, Math.max(0, Math.min(MAX_WANTED, min)), banned, old.again(), Math.max(0, Math.min(MAX_WANTED, batch))));
    }

    /** Garde cet objet en favori, avec la quantité à refaire ; 0 l'enlève. */
    boolean favourite(ServerPlayer p, WarehouseBlockEntity from, ItemKey key, long again) {
        return change(p, from, key, old -> new Rule(old.store(), old.player(), old.playerName(), key, old.min(), old.banned(), Math.max(0, Math.min(MAX_WANTED, again)), old.batch()));
    }

    private boolean change(ServerPlayer p, WarehouseBlockEntity from, ItemKey key, java.util.function.UnaryOperator<Rule> edit) {
        WarehouseNet net = service.net(from);
        if (net == null) {
            return false;
        }
        List<Rule> now = rules(net);
        Rule old = now.stream().filter(r -> r.key().equals(key)).findFirst().orElse(null);
        if (old == null && now.size() >= MAX_RULES) {
            return false;
        }
        data.rules.removeAll(now.stream().filter(r -> r.key().equals(key)).toList());
        Rule next = edit.apply(new Rule(from.storeId(), p.getUUID(), p.getGameProfile().getName(), key, old == null ? 0 : old.min(), old != null && old.banned(), old == null ? 0 : old.again(), old == null ? 0 : old.batch()));
        if (!next.empty()) {
            data.rules.add(next);
        }
        data.setDirty();
        return true;
    }

    /** Un stock est passé sous son minimum : une seule fabrication à la fois pour cet objet. */
    private void refill(WarehouseNet net, long now) {
        if (net.cut) {
            return; // une partie dort : ses racks passeraient pour vides
        }
        for (Rule r : rules(net)) {
            long lack = r.min() - net.stock().getOrDefault(r.key(), 0L);
            if (r.min() <= 0 || lack <= 0 || now < notBefore.getOrDefault(r, 0L) || of(net).stream().anyMatch(o -> !o.cancelled && (!o.paused || o.quiet) && o.card.gives().containsKey(r.key())) || !searching.add(r)) {
                continue;
            }
            long wanted = Math.max(lack, r.batch());
            service.plan(net, r.key(), wanted).whenComplete((plan, error) -> {
                searching.remove(r);
                boolean go = error == null && plan.outcome() == Planner.Outcome.OK && data.rules.contains(r);
                notBefore.put(r, service.now() + (go ? RETRY : RETRY_LONG));
                if (go) {
                    launch(plan, UUID.randomUUID(), r.player(), r.playerName(), r.store(), wanted, true);
                }
            });
        }
    }

    /** Le bloc où la commande a été passée disparaît : un voisin du même Entrepôt la garde. */
    void moved(WarehouseBlockEntity gone, @Nullable WarehouseNet net) {
        for (int i = 0; i < data.orders.size(); i++) {
            Order o = data.orders.get(i);
            if (o.store.equals(gone.storeId())) {
                UUID to = net == null ? null : net.stores.keySet().stream().filter(id -> !id.equals(gone.storeId())).findFirst().orElse(null);
                if (to == null) {
                    data.orders.remove(i--);
                } else {
                    data.orders.set(i, o.at(to));
                }
                data.setDirty();
            }
        }
        for (int i = 0; i < data.rules.size(); i++) {
            Rule r = data.rules.get(i);
            if (r.store().equals(gone.storeId())) {
                UUID to = net == null ? null : net.stores.keySet().stream().filter(id -> !id.equals(gone.storeId())).findFirst().orElse(null);
                if (to == null) {
                    data.rules.remove(i--);
                } else {
                    data.rules.set(i, r.at(to));
                }
                data.setDirty();
            }
        }
    }

    // --- battement ---

    void tick(WarehouseNet net, long now) {
        if (net.works.isEmpty() && of(net).isEmpty()) { // sans poste, une commande doit encore dire ce qui la retient
            return;
        }
        for (WorkBlockEntity w : net.works) {
            if (Math.floorMod(w.getBlockPos().hashCode() + now, WORK_EVERY) == 0) {
                service.isolated(w, () -> w.work(net, now));
            }
        }
        if (now % PLAN_EVERY == 0) {
            plan(net, now);
        }
        if (now % RULES_EVERY == 0) {
            refill(net, now);
        }
    }

    private void plan(WarehouseNet net, long now) {
        for (WorkBlockEntity w : net.works) {
            Order o = find(w.order());
            if (w.ticket() == null) {
                continue;
            }
            if (o == null || o.cancelled) {
                w.release();
            } else if (w.cause() == Cause.NO_MACHINE || w.cause() == Cause.NO_RECIPE || w.cause() == Cause.NO_OUTPUT) {
                if (w.cause() == Cause.NO_OUTPUT) {
                    net.automations.forEach(a -> a.flag(o.card, true));
                }
                o.cause = w.cause();
                w.release();
            } else if (o.card.random() && o.made + net.works.stream().mapToLong(x -> x.ready(o)).sum() >= o.wanted()) {
                w.release(); // la chance a souri plus tôt que prévu : inutile d'user d'autres ingrédients
            } else {
                w.trim(service.coming(w.storeId()));
            }
        }
        for (Order o : of(net)) {
            Cause c = advance(net, o);
            if (c == null) {
                data.orders.remove(o);
                notBefore.remove(o.id);
                data.setDirty();
                // ce que les étapes faisaient encore pour elle ne sert plus
                group(o.id).forEach(x -> x.cancelled = true);
                continue;
            }
            o.cause = c;
            if (c != o.told) {
                o.told = c;
                if (o.alarm()) {
                    service.alert(o.player, false, Texts.tr("warehouse.alert.blocked"), Texts.tr("warehouse.cause." + c.id()), o.card.result().key().stack(1));
                }
            }
        }
        of(net).stream().filter(o -> o.smart).forEach(o -> unblock(net, o, now));
        for (WorkBlockEntity w : net.works) {
            if (w instanceof CouplerBlockEntity c && c.burns() != null && !net.access(c.storeId()).isEmpty()) {
                long n = c.wantsFuel(service.coming(c.storeId()).getOrDefault(c.burns(), 0L), now);
                supply(net, c, Map.of(c.burns(), Math.min(n, service.spare(net, c.burns(), List.of()))), null);
            }
        }
    }

    /** Fait avancer une commande ; rend ce qui la retient, ou {@code null} quand elle est finie. */
    @Nullable
    private Cause advance(WarehouseNet net, Order o) {
        long held = net.works.stream().mapToLong(w -> w.held(o)).sum();
        boolean moving = service.trips().stream().anyMatch(t -> o.id.equals(t.order));
        boolean engaged = net.works.stream().anyMatch(w -> o.id.equals(w.order()));
        if (o.cancelled || o.done()) {
            // ce qui est encore en route arrive et se range : la commande ne s'efface qu'après
            return moving || engaged ? Cause.NONE : null;
        }
        long left = o.left(held);
        if (o.paused) {
            return Cause.PAUSED;
        }
        if (left <= 0) {
            return net.works.stream().filter(w -> o.id.equals(w.order())).map(WorkBlockEntity::cause).filter(c -> c != Cause.NONE).findFirst().orElse(Cause.NONE);
        }
        List<WorkBlockEntity> able = net.works.stream().filter(w -> w.suits(o.card) && !net.access(w.storeId()).isEmpty()).toList();
        if (able.isEmpty()) {
            return o.cause == Cause.NO_MACHINE ? o.cause : Cause.NO_PLACE;
        }
        able = able.stream().filter(w -> !(w instanceof CouplerBlockEntity c && c.failed(o.id))).toList();
        if (able.isEmpty()) {
            return Cause.NO_OUTPUT;
        }
        if (o.cause == Cause.NO_RECIPE && !recipe(net, o)) {
            return Cause.NO_RECIPE;
        }
        List<WorkBlockEntity> free = able.stream().filter(WorkBlockEntity::free).toList();
        if (free.isEmpty()) {
            return engaged ? Cause.NONE : Cause.BUSY;
        }
        int places = free.size();
        boolean more = fed(o);
        for (WorkBlockEntity w : free) {
            long share = Lots.share(left, places--, w.holds(o.card), w.pace()), runs = Math.min(share, Lots.possible(stock(net, o.card), o.card));
            if (more && runs < share && Lots.crumb(runs, w.pace())) {
                continue; // le reste arrive : un seul lot, au lieu d'un second voyage pour quelques objets
            }
            runs = launch(net, w, o, runs);
            left -= runs;
            engaged |= runs > 0;
        }
        return engaged ? Cause.NONE : Cause.MISSING;
    }

    /** Une étape d'avant fait-elle encore un ingrédient de celle-ci, sans rien qui la retienne ? */
    private boolean fed(Order o) {
        return group(o.group == null ? o.id : o.group).stream()
                .anyMatch(x -> x != o && !x.paused && !x.cancelled && x.cause == Cause.NONE && x.card.gives().keySet().stream().anyMatch(o.card.needs()::containsKey));
    }

    private static boolean recipe(WarehouseNet net, Order o) {
        Card<ItemKey> now = Cards.table(net.works.get(0).getLevel(), o.card.inputs().stream().map(p -> p == null ? null : p.key()).toList());
        return now != null && now.result().equals(o.card.result());
    }

    /** Ce qui reste libre de chaque ingrédient. */
    Map<ItemKey, Long> stock(WarehouseNet net, Card<ItemKey> card) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        card.needs().keySet().forEach(k -> m.put(k, service.spare(net, k, List.of())));
        return m;
    }

    /** Confie des tours à ce poste et envoie chercher leurs ingrédients ; rend les tours vraiment lancés. */
    private long launch(WarehouseNet net, WorkBlockEntity w, Order o, long runs) {
        long n = runs;
        while (n > 0) {
            Map<ItemKey, Long> want = o.card.needs(n);
            Map<ItemKey, Long> got = reach(net, w, want);
            long can = Lots.possible(got, o.card);
            if (can >= n) {
                w.assign(o.id, o.card, n);
                supply(net, w, withFuel(net, w, want), o.id);
                return n;
            }
            n = can; // une partie du stock n'est pas joignable d'ici
        }
        return 0;
    }

    /** Le combustible part avec le premier lot : une machine froide n'attend pas un second voyage. */
    private Map<ItemKey, Long> withFuel(WarehouseNet net, WorkBlockEntity w, Map<ItemKey, Long> want) {
        if (!(w instanceof CouplerBlockEntity c) || c.burns() == null || want.containsKey(c.burns())) {
            return want;
        }
        Map<ItemKey, Long> all = new LinkedHashMap<>();
        all.put(c.burns(), Math.min(c.wantsFuel(service.coming(c.storeId()).getOrDefault(c.burns(), 0L), service.now()), service.spare(net, c.burns(), List.of())));
        all.putAll(want);
        return all;
    }

    private Map<ItemKey, Long> reach(WarehouseNet net, WorkBlockEntity w, Map<ItemKey, Long> want) {
        Map<ItemKey, Long> got = new HashMap<>();
        List<Stop> stops = new ArrayList<>();
        want.forEach((k, n) -> {
            List<Stop> takes = service.gather(net, net.access(w.storeId()).get(0).cell(), k, n, stops);
            stops.addAll(takes);
            got.put(k, takes.stream().mapToLong(Stop::count).sum());
        });
        return got;
    }

    private void supply(WarehouseNet net, WorkBlockEntity w, Map<ItemKey, Long> want, @Nullable UUID order) {
        List<Stop> stops = new ArrayList<>(), puts = new ArrayList<>();
        want.forEach((k, n) -> {
            List<Stop> takes = n <= 0 ? List.of() : service.gather(net, net.access(w.storeId()).get(0).cell(), k, n, stops);
            long got = takes.stream().mapToLong(Stop::count).sum();
            if (got > 0) {
                stops.addAll(takes);
                puts.add(new Stop(w.storeId(), k, got, false));
            }
        });
        if (stops.isEmpty()) {
            return;
        }
        stops.addAll(puts);
        Trip waiting = order == null ? null : data.queue.stream().filter(t -> t.kind == Trip.Kind.SUPPLY && order.equals(t.order) && Trip.items(t.stops) + Trip.items(stops) <= ROUND
                && t.stops.stream().allMatch(s -> net.stores.containsKey(s.store()))).findFirst().orElse(null);
        if (waiting != null) { // les petits lots d'une commande : une seule tournée sert tous les postes, dans l'ordre du trajet
            Cell from = net.access(stops.get(0).store()).get(0).cell();
            waiting.join(stops, Comparator.comparingDouble(s -> net.best(from, s.store()) == null ? Double.MAX_VALUE : net.cost(from, net.best(from, s.store()))));
        } else {
            data.queue.add(Trip.craft(Trip.Kind.SUPPLY, stops, order));
        }
        data.setDirty();
    }

    // --- récolte ---

    /** Vider le bac d'un poste : le résultat au Terminal de dépôt, le reste dans les racks. */
    @Nullable
    Trip harvest(Porter p, WarehouseNet net, List<GarageBlockEntity> crew) {
        long now = service.now();
        for (WorkBlockEntity w : net.works) {
            Map<ItemKey, Long> in = net.access(w.storeId()).isEmpty() || net.later(List.of(w.storeId(), p.id), now) ? Map.of() : service.unclaimed(w);
            if (in.isEmpty() || !w.settled(now, in) || service.othersCloser(p, net, crew, w.storeId(), now)) {
                continue;
            }
            Order o = find(w.order());
            List<Stop> stops = new ArrayList<>();
            WarehouseService.Room room = service.room(net, net.access(w.storeId()).get(0).cell());
            in.forEach((k, n) -> {
                List<Stop> puts = new ArrayList<>();
                if (o != null && o.awaited() && !o.cancelled && k.equals(o.card.result().key())) {
                    puts.addAll(outputs(net, w, k, n, o.output));
                }
                long placed = puts.stream().mapToLong(Stop::count).sum();
                if (placed < n) {
                    puts.addAll(room.place(k, n - placed));
                }
                long total = puts.stream().mapToLong(Stop::count).sum();
                if (total > 0) {
                    stops.add(new Stop(w.storeId(), k, total, true));
                    stops.addAll(puts);
                }
            });
            if (!stops.isEmpty()) {
                w.claimed(now);
                return Trip.craft(Trip.Kind.HARVEST, stops, w.order());
            }
            net.postpone(List.of(w.storeId(), p.id), now + 40);
        }
        return null;
    }

    private List<Stop> outputs(WarehouseNet net, WorkBlockEntity w, ItemKey key, long n, @Nullable UUID first) {
        List<Stop> out = new ArrayList<>();
        long left = n;
        var from = net.access(w.storeId()).get(0).cell();
        for (OutputBlockEntity t : net.outputs.stream().filter(t -> net.best(from, t.storeId()) != null)
                .sorted(Comparator.comparingDouble(t -> t.storeId().equals(first) ? -1 : net.cost(from, net.best(from, t.storeId())))).toList()) {
            long fits = left <= 0 ? 0 : t.room(key, left, service.coming(t.storeId()));
            if (fits > 0) {
                out.add(new Stop(t.storeId(), key, fits, false));
                left -= fits;
            }
        }
        return out;
    }

    /** Un robot prend dans un poste, juste avant que le bac ne change : seul endroit où une commande avance. */
    void taking(Trip t, WorkBlockEntity w, ItemKey key, long n) {
        Order o = t.order != null && t.order.equals(w.order()) ? find(t.order) : null;
        if (o != null) {
            long got = w.taken(key, n);
            boolean before = o.done();
            o.made += got;
            WarehouseNet net = got > 0 ? service.net(w) : null;
            if (net != null) {
                if (!before && o.done()) {
                    service.note(net, o.playerName, fr.eriniumgroup.skyzer.warehouse.panel.History.Act.CRAFT, o.card.result().key(), o.wanted());
                }
                net.automations.forEach(a -> a.flag(o.card, false));
            }
        }
    }

    /** À qui garder ce que pose cette tournée ; {@code null} : à personne, comme un stock minimum. */
    @Nullable
    UUID recipient(Trip t) {
        Order o = find(t.order);
        return o == null ? t.player : o.quiet ? null : o.player;
    }

    /** Une tournée de récolte est finie : si c'était la dernière, le joueur est prévenu. */
    void finished(Trip t) {
        Order o = t.kind == Trip.Kind.HARVEST ? find(t.order) : null;
        if (o != null && o.awaited() && !o.cancelled && o.done() && service.trips().stream().noneMatch(x -> x != t && x.kind == Trip.Kind.HARVEST && o.id.equals(x.order))) {
            service.made(o, t);
            service.alert(o.player, true, Texts.tr("warehouse.alert.made"), Texts.tr("warehouse.alert.items", o.wanted(), o.card.result().key().stack(1).getHoverName()), o.card.result().key().stack(1));
        }
    }
}
