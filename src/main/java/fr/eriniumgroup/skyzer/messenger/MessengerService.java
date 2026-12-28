package fr.eriniumgroup.skyzer.messenger;

import com.mojang.datafixers.util.Either;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxResult;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.messenger.flight.ComptoirPicker;
import fr.eriniumgroup.skyzer.messenger.flight.Flight;
import fr.eriniumgroup.skyzer.messenger.flight.FlightKind;
import fr.eriniumgroup.skyzer.messenger.flight.FlightMath;
import fr.eriniumgroup.skyzer.messenger.flight.FlightPhase;
import fr.eriniumgroup.skyzer.messenger.flight.FlightSettings;
import fr.eriniumgroup.skyzer.messenger.flight.FlightStatus;
import fr.eriniumgroup.skyzer.messenger.flight.InterDimRule;
import fr.eriniumgroup.skyzer.messenger.flight.Leg;
import fr.eriniumgroup.skyzer.messenger.flight.LegKind;
import fr.eriniumgroup.skyzer.messenger.flight.Waypoint;
import fr.eriniumgroup.skyzer.messenger.net.MessengerNet;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.OrderChannel;
import fr.eriniumgroup.skyzer.shop.OrderLine;
import fr.eriniumgroup.skyzer.shop.OrderStatus;
import fr.eriniumgroup.skyzer.shop.Quote;
import fr.eriniumgroup.skyzer.shop.Reservation;
import fr.eriniumgroup.skyzer.shop.SaleResult;
import fr.eriniumgroup.skyzer.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Les Messagers : terminaux, files d'attente, vols et livraisons en attente, tenus dans une {@link SavedData}
 * ({@code skyzer_beyond/messenger.dat}). Aucun chunk n'est jamais chargé ni forcé : le vol est une simple date
 * (voir {@link FlightMath}), et la seule lecture du monde est le dépôt d'une livraison dans le tampon d'un terminal
 * dont le chunk est <b>déjà</b> chargé. Fil serveur seulement.
 *
 * <p>Le temps est le temps de jeu ({@code overworld.getGameTime()}) : figé serveur arrêté (décision 2 du plan M4).
 */
public final class MessengerService extends SavedData {

    /** Reçoit les ventes arrivées au Comptoir (statut des terminaux automatiques). */
    public interface ArrivalListener {
        void onSaleArrived(UUID terminalId, UUID owner, SaleResult result, long now);
    }

    private static final List<ArrivalListener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final String RANDOM_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz";

    /** Livraison déposée par un Messager, qui attend le chargement (ou la place) du tampon de son terminal. */
    private static final class PendingBatch {
        final String orderId;
        final UUID owner;
        final FlightKind kind;
        final List<ItemStack> stacks;

        PendingBatch(String orderId, UUID owner, FlightKind kind, List<ItemStack> stacks) {
            this.orderId = orderId;
            this.owner = owner;
            this.kind = kind;
            this.stacks = new ArrayList<>(stacks);
        }
    }

    private final Map<UUID, TerminalRef> terminals = new LinkedHashMap<>();
    private final Map<UUID, TerminalCaps> caps = new HashMap<>();
    private final Map<UUID, Deque<QueuedJob>> queues = new LinkedHashMap<>();
    private final Map<UUID, Flight> flights = new LinkedHashMap<>();
    private final Map<UUID, List<Flight>> byOwner = new HashMap<>();
    private final Map<UUID, Integer> airborne = new HashMap<>();
    private final Map<UUID, List<PendingBatch>> pending = new LinkedHashMap<>();
    /** Terminaux d'expédition dont un voyage a été entièrement refusé. */
    private final Set<UUID> suspended = new HashSet<>();
    /** Terminaux absents qui ont encore une file ou des livraisons : depuis quel instant. */
    private final Map<UUID, Long> orphanedSince = new HashMap<>();
    private final CargoJournal journal = new CargoJournal();
    private MinecraftServer server;

    private static long stepNanos;
    private static long stepCount;

    public static MessengerService get(MinecraftServer server) {
        MessengerService s = SkyzerData.getDoubled(server, "messenger", MessengerService::load, MessengerService::new, MessengerService::new);
        s.server = server;
        return s;
    }

    public static void addArrivalListener(ArrivalListener l) {
        LISTENERS.add(l);
    }

    /** Pour les tests : rattache une instance rechargée depuis la sauvegarde au serveur en cours. */
    public MessengerService attach(MinecraftServer s) {
        this.server = s;
        return this;
    }

    /** Pour les GameTests : repart d'un état vierge (terminaux, files, vols, livraisons). */
    public void resetStateForTests() {
        terminals.clear();
        caps.clear();
        queues.clear();
        flights.clear();
        byOwner.clear();
        airborne.clear();
        pending.clear();
        suspended.clear();
        orphanedSince.clear();
        setDirty();
    }

    // --- staff ---

    /** Un voyage et son propriétaire. */
    public record OwnedTrip(UUID owner, FlightStatus status) {}

    /** Voyages en l'air et en file, tous propriétaires confondus ({@code null}) ou d'un seul. */
    public List<OwnedTrip> trips(@Nullable UUID owner, long now) {
        List<OwnedTrip> out = new ArrayList<>();
        for (Flight f : flights.values()) {
            if (owner == null || f.owner.equals(owner)) {
                out.add(new OwnedTrip(f.owner, statusOfFlight(f, now)));
            }
        }
        queues.forEach((terminal, q) -> q.stream().filter(j -> owner == null || j.owner().equals(owner)).forEach(j -> {
            TerminalRef t = terminals.get(terminal);
            out.add(new OwnedTrip(j.owner(), new FlightStatus(j.id(), j.kind(), FlightPhase.QUEUED, 0, t == null ? "" : approx(t.pos().pos()),
                    t == null ? "" : t.pos().dimension().location().toString(), 0, 0, 0, copies(j.goods()), null, j.orderId())));
        }));
        return out;
    }

    /**
     * Annule un voyage : ce qui n'est pas encore acheté ou vendu est remboursé, port compris ; les objets à bord vont au
     * Relais postal du propriétaire.
     */
    public boolean cancelTrip(UUID id) {
        Flight f = flights.get(id);
        if (f != null) {
            boolean out = f.phase == FlightPhase.OUTBOUND;
            removeFlight(f);
            cancelled(f.kind, f.owner, f.orderId, out ? f.reservation : null, out && f.kind == FlightKind.SALE ? f.feeCents : 0,
                    out && f.kind == FlightKind.PURCHASE ? List.of() : f.cargo);
            return true;
        }
        for (Deque<QueuedJob> q : queues.values()) {
            for (QueuedJob j : q) {
                if (j.id().equals(id)) {
                    q.remove(j);
                    setDirty();
                    cancelled(j.kind(), j.owner(), j.orderId(), j.reservation(), j.kind() == FlightKind.SALE ? j.feeCents() : 0, j.cargo());
                    return true;
                }
            }
        }
        return false;
    }

    private void cancelled(FlightKind kind, UUID owner, String orderId, @Nullable Reservation r, long fee, List<ItemStack> goods) {
        long back = fee;
        if (fee > 0) {
            EconomyService.get(server).credit(owner, fee, TxType.FEE, "refund:" + orderId);
        }
        if (r != null) {
            ShopService.get(server).refund(r);
            back += r.itemsCents() + r.feeCents();
            if (othersOf(orderId, new UUID(0, 0)) > 0) {
                ShopService.get(server).setOrderStatus(owner, orderId, OrderStatus.IN_FLIGHT);
            }
        } else {
            settled(kind, owner, orderId, OrderStatus.MAILED, null);
        }
        MailService.get(server).deliver(owner, Mail.create(MailKind.TERMINAL_LOST, "Skyzer",
                Texts.tr("messenger.mail.cancelled", Money.format(back, Locale.ENGLISH)), "", copies(goods), 0));
    }

    // --- reprise après un arrêt brutal ---

    /** À appeler dès que des objets passent du tampon d'un terminal aux Messagers, ou l'inverse. */
    public void moved(AbstractTerminalBlockEntity be, List<ItemStack> goods, int sign) {
        journal.moved(be, goods, sign);
        setDirty();
    }

    /** Un terminal vient d'être chargé : le remet d'accord avec les Messagers. */
    public void reconcile(AbstractTerminalBlockEntity be) {
        List<ItemStack> spare = journal.reconcile(be);
        if (!spare.isEmpty() && be.owner() != null) {
            addPending(be.terminalId(), new PendingBatch("", be.owner(), FlightKind.SALE, spare));
        }
    }

    public void chunkSaved(LevelChunk chunk) {
        journal.chunkSaved(chunk, server.overworld().getGameTime());
    }

    @Override
    public void setDirty(boolean dirty) {
        if (!dirty) {
            journal.written();
        }
        super.setDirty(dirty);
    }

    // --- mesure (Task 12) ---

    public static long stepNanosTotal() {
        return stepNanos;
    }

    public static long stepCountTotal() {
        return stepCount;
    }

    // --- terminaux ---

    /** Ajout, ou déplacement si l'{@code id} est déjà connu (terminal démonté puis reposé). */
    public void registerTerminal(TerminalRef t) {
        TerminalRef old = terminals.put(t.id(), t);
        boolean back = orphanedSince.remove(t.id()) != null;
        if (back || !t.equals(old)) {
            setDirty();
        }
    }

    /**
     * Le terminal n'existe plus (démonté, détruit). Ses files restent : un terminal reposé avec le même id les reprend,
     * sinon {@link #retireTerminal} les solde après le délai {@code removedTerminalGraceSeconds}.
     */
    public void markTerminalRemoved(UUID terminalId) {
        boolean dropped = journal.drop(terminalId);
        if (terminals.remove(terminalId) != null || dropped) {
            setDirty();
        }
    }

    /**
     * Retire définitivement un terminal (autre propriétaire, ou jamais reposé : objet détruit). Voyages en file : achat
     * remboursé, expédition rendue avec ses frais ; livraisons en attente et cargaisons : Relais postal de leur
     * propriétaire. Les Messagers en l'air finissent leur vol et, le terminal inconnu, vont au Relais postal.
     */
    public void retireTerminal(UUID terminalId) {
        terminals.remove(terminalId);
        caps.remove(terminalId);
        suspended.remove(terminalId);
        orphanedSince.remove(terminalId);
        Deque<QueuedJob> q = queues.remove(terminalId);
        List<PendingBatch> batches = pending.remove(terminalId);
        setDirty();
        Map<UUID, List<ItemStack>> goods = new LinkedHashMap<>();
        Map<UUID, Long> refunded = new LinkedHashMap<>();
        if (q != null) {
            for (QueuedJob j : q) {
                if (j.kind() == FlightKind.PURCHASE && j.reservation() != null) {
                    ShopService.get(server).refund(j.reservation());
                    refunded.merge(j.owner(), j.reservation().itemsCents() + j.reservation().feeCents(), Long::sum);
                    if (othersOf(j.orderId(), j.id()) > 0) {
                        ShopService.get(server).setOrderStatus(j.owner(), j.orderId(), OrderStatus.IN_FLIGHT);
                    }
                } else {
                    if (j.feeCents() > 0) {
                        EconomyService.get(server).credit(j.owner(), j.feeCents(), TxType.FEE, "refund:" + j.orderId());
                        refunded.merge(j.owner(), j.feeCents(), Long::sum);
                    }
                    goods.computeIfAbsent(j.owner(), k -> new ArrayList<>()).addAll(copies(j.cargo()));
                }
            }
        }
        if (batches != null) {
            for (PendingBatch b : batches) {
                goods.computeIfAbsent(b.owner, k -> new ArrayList<>()).addAll(copies(b.stacks));
                settled(b.kind, b.owner, b.orderId, OrderStatus.MAILED, null);
            }
        }
        Set<UUID> owners = new LinkedHashSet<>(goods.keySet());
        owners.addAll(refunded.keySet());
        for (UUID owner : owners) {
            mailLost(owner, goods.getOrDefault(owner, List.of()), refunded.getOrDefault(owner, 0L));
        }
    }

    private void mailLost(UUID owner, List<ItemStack> goods, long refundedCents) {
        if (goods.isEmpty() && refundedCents <= 0) {
            return;
        }
        MailService.get(server).deliver(owner, Mail.create(MailKind.TERMINAL_LOST, "Skyzer",
                Texts.tr("messenger.mail.terminal_lost", Money.format(refundedCents, Locale.ENGLISH)), "", goods, 0));
    }

    /** Solde les files des terminaux absents depuis plus longtemps que le délai de repose. */
    private void retireOrphans(long now) {
        if (queues.isEmpty() && pending.isEmpty()) {
            if (!orphanedSince.isEmpty()) {
                orphanedSince.clear();
                setDirty();
            }
            return;
        }
        Set<UUID> orphans = new LinkedHashSet<>(queues.keySet());
        orphans.addAll(pending.keySet());
        orphans.removeAll(terminals.keySet());
        if (orphanedSince.keySet().retainAll(orphans)) {
            setDirty();
        }
        long grace = MessengerConfig.removedTerminalGraceTicks();
        for (UUID id : orphans) {
            Long since = orphanedSince.putIfAbsent(id, now);
            if (since == null) {
                setDirty();
            } else if (now - since >= grace) {
                retireTerminal(id);
            }
        }
    }

    /** Terminal d'expédition automatique arrêté après un voyage entièrement refusé. */
    public boolean suspended(UUID terminalId) {
        return suspended.contains(terminalId);
    }

    public void resume(UUID terminalId) {
        if (suspended.remove(terminalId)) {
            setDirty();
        }
    }

    public Optional<TerminalRef> terminal(UUID id) {
        return Optional.ofNullable(terminals.get(id));
    }

    public void setCaps(UUID terminalId, TerminalCaps c) {
        caps.put(terminalId, c);
        setDirty();
    }

    public TerminalCaps caps(UUID terminalId) {
        TerminalCaps c = caps.get(terminalId);
        return c != null ? c : TerminalCaps.base();
    }

    // --- géométrie ---

    private static Waypoint wp(GlobalPos p) {
        BlockPos b = p.pos();
        return new Waypoint(p.dimension().location().toString(), b.getX(), b.getY(), b.getZ());
    }

    private double scaleOf(String dim) {
        ResourceLocation rl = ResourceLocation.tryParse(dim);
        if (rl == null) {
            return 1.0;
        }
        ServerLevel l = server.getLevel(ResourceKey.create(Registries.DIMENSION, rl));
        return l == null ? 1.0 : l.dimensionType().coordinateScale();
    }

    private Map<Waypoint, GlobalPos> comptoirMap() {
        Map<Waypoint, GlobalPos> m = new LinkedHashMap<>();
        for (GlobalPos g : ShopService.get(server).comptoirs()) {
            m.put(wp(g), g);
        }
        return m;
    }

    private Optional<GlobalPos> nearestComptoir(Waypoint from, Map<Waypoint, GlobalPos> comptoirs) {
        return ComptoirPicker.nearest(from, scaleOf(from.dim()), comptoirs.keySet(), this::scaleOf).map(comptoirs::get);
    }

    private Leg newLeg(LegKind kind, Waypoint from, Waypoint to, long start, TerminalCaps c, FlightSettings st) {
        double sFrom = scaleOf(from.dim());
        double sTo = scaleOf(to.dim());
        double distance = FlightMath.distance(from, sFrom, to, sTo);
        long extra = 0;
        if (!from.dim().equals(to.dim())) {
            InterDimRule r = st.interDim().resolve(from.dim(), to.dim());
            extra = r.extraTicks() * c.interDimPercent() / 100;
        }
        long ticks = FlightMath.legTicks(distance, st.speedBlocksPerSecond() * c.speedMultiplier(), st.maxLegTicks(), extra);
        return new Leg(kind, from, to, sFrom, sTo, start, ticks, distance);
    }

    /** Port d'un vol depuis ce terminal vers le Comptoir qui serait choisi maintenant ; {@code -1} s'il n'y en a aucun. */
    public long quoteFee(UUID terminalId) {
        TerminalRef t = terminals.get(terminalId);
        if (t == null) {
            return -1;
        }
        FlightSettings st = FlightSettings.fromConfig();
        Waypoint from = wp(t.pos());
        Map<Waypoint, GlobalPos> comptoirs = comptoirMap();
        Optional<GlobalPos> c = nearestComptoir(from, comptoirs);
        if (c.isEmpty()) {
            return -1;
        }
        Waypoint to = wp(c.get());
        double distance = FlightMath.distance(from, scaleOf(from.dim()), to, scaleOf(to.dim()));
        long interDim = from.dim().equals(to.dim()) ? 0
                : st.interDim().resolve(from.dim(), to.dim()).extraCents() * caps(terminalId).interDimPercent() / 100;
        return FlightMath.shippingFee(distance, st.feeFixedCents(), st.feeCentsPer100Blocks(), interDim);
    }

    // --- commande et expédition ---

    private String newOrderId(String prefix) {
        StringBuilder sb = new StringBuilder(prefix).append(Long.toString(server.overworld().getGameTime(), 36)).append('-');
        for (int i = 0; i < 4; i++) {
            sb.append(RANDOM_CHARS.charAt(ThreadLocalRandom.current().nextInt(RANDOM_CHARS.length())));
        }
        return sb.toString();
    }

    private static OrderResult refusedOrder(String key) {
        return new OrderResult(false, "", 0, 0, Texts.tr(key));
    }

    private int queued(UUID terminalId) {
        Deque<QueuedJob> q = queues.get(terminalId);
        return q == null ? 0 : q.size();
    }

    private static int stacksOf(List<OrderLine> lines) {
        int n = 0;
        for (OrderLine l : lines) {
            int max = Math.max(1, new ItemStack(BuiltInRegistries.ITEM.get(l.item())).getMaxStackSize());
            n += (l.count() + max - 1) / max;
        }
        return n;
    }

    /**
     * Commande par terminal : prix et port débités tout de suite, la commande est mise en file (une grosse commande en
     * plusieurs voyages). Rien n'est débité si la file ne peut pas la prendre.
     */
    public OrderResult placeOrder(UUID terminalId, UUID buyer, List<CartLine> lines) {
        if (!MessengerConfig.enabled()) {
            return refusedOrder("messenger.error.disabled");
        }
        TerminalRef t = terminals.get(terminalId);
        if (t == null || (t.kind() != TerminalKind.ORDER && t.kind() != TerminalKind.AUTO_ORDER)) {
            return refusedOrder("messenger.error.terminal_unknown");
        }
        long fee = quoteFee(terminalId);
        if (fee < 0) {
            return refusedOrder("messenger.error.no_comptoir");
        }
        ShopService shop = ShopService.get(server);
        Quote q = shop.quote(buyer, lines, fee);
        if (q.error().isPresent()) {
            return new OrderResult(false, "", 0, 0, q.error().get());
        }
        FlightSettings st = FlightSettings.fromConfig();
        int cargo = caps(terminalId).cargoStacks();
        int trips = (stacksOf(q.lines()) + cargo - 1) / cargo;
        if (queued(terminalId) + trips > st.maxQueue()) {
            return refusedOrder("messenger.error.queue_full");
        }
        Either<Reservation, Component> r = shop.reserve(buyer, lines, fee);
        if (r.right().isPresent()) {
            return new OrderResult(false, "", 0, 0, r.right().get());
        }
        Reservation res = r.left().get();
        Deque<QueuedJob> queue = queues.computeIfAbsent(terminalId, k -> new ArrayDeque<>());
        for (Reservation trip : split(res, cargo)) {
            queue.addLast(new QueuedJob(UUID.randomUUID(), FlightKind.PURCHASE, res.orderId(), buyer, trip, List.of(), 0));
        }
        setDirty();
        return new OrderResult(true, res.orderId(), res.itemsCents() + res.feeCents(), res.feeCents(),
                Texts.tr("messenger.order.ok", Money.format(res.itemsCents() + res.feeCents(), Locale.ENGLISH)));
    }

    /**
     * Expédition : les frais sont débités au départ (solde insuffisant : refus), la cargaison est mise en file, vendue à
     * l'arrivée au Comptoir au prix du moment. {@code goods} appartient désormais au service : l'appelant l'a retiré.
     */
    public ShipResult ship(UUID terminalId, UUID owner, List<ItemStack> goods) {
        if (!MessengerConfig.enabled()) {
            return new ShipResult(false, "", 0, Texts.tr("messenger.error.disabled"));
        }
        TerminalRef t = terminals.get(terminalId);
        if (t == null || (t.kind() != TerminalKind.SHIPPING && t.kind() != TerminalKind.AUTO_SHIPPING)) {
            return new ShipResult(false, "", 0, Texts.tr("messenger.error.terminal_unknown"));
        }
        List<ItemStack> cargo = new ArrayList<>();
        for (ItemStack s : goods) {
            if (!s.isEmpty()) {
                cargo.add(s.copy());
            }
        }
        if (cargo.isEmpty()) {
            return new ShipResult(false, "", 0, Texts.tr("messenger.error.nothing_to_ship"));
        }
        long fee = quoteFee(terminalId);
        if (fee < 0) {
            return new ShipResult(false, "", 0, Texts.tr("messenger.error.no_comptoir"));
        }
        int per = caps(terminalId).cargoStacks();
        int trips = (cargo.size() + per - 1) / per;
        if (queued(terminalId) + trips > FlightSettings.fromConfig().maxQueue()) {
            return new ShipResult(false, "", 0, Texts.tr("messenger.error.queue_full"));
        }
        EconomyService eco = EconomyService.get(server);
        if (eco.balance(owner) < fee) {
            return new ShipResult(false, "", 0, Texts.tr("shop.error.insufficient"));
        }
        String id = newOrderId("S");
        if (fee > 0) {
            TxResult r = eco.destroy(owner, fee, TxType.FEE, "ship:" + id);
            if (!r.ok()) {
                return new ShipResult(false, "", 0, r.error() != null ? r.error() : Texts.tr("shop.error.insufficient"));
            }
        }
        long total = cargo.stream().mapToLong(ItemStack::getCount).sum();
        long allocated = 0;
        Deque<QueuedJob> queue = queues.computeIfAbsent(terminalId, k -> new ArrayDeque<>());
        for (int i = 0; i < trips; i++) {
            List<ItemStack> part = cargo.subList(i * per, Math.min(cargo.size(), (i + 1) * per));
            long partItems = part.stream().mapToLong(ItemStack::getCount).sum();
            long share = i == trips - 1 ? fee - allocated : fee * partItems / Math.max(1, total);
            allocated += share;
            queue.addLast(new QueuedJob(UUID.randomUUID(), FlightKind.SALE, id, owner, null, part, share));
        }
        setDirty();
        return new ShipResult(true, id, fee, Texts.tr("messenger.ship.ok", total));
    }

    /**
     * Découpe une réservation en voyages d'au plus {@code maxStacks} piles. Les montants se répartissent à l'unité près
     * (le dernier voyage touché par une ligne reçoit le reliquat) : la somme des parts égale toujours le total.
     */
    static List<Reservation> split(Reservation r, int maxStacks) {
        List<ItemStack> goods = r.goods();
        if (goods.size() <= maxStacks) {
            return List.of(r);
        }
        List<OrderLine> lines = r.lines();
        int[] lineOf = new int[goods.size()];
        int li = 0;
        long remaining = lines.isEmpty() ? 0 : lines.get(0).count();
        for (int i = 0; i < goods.size(); i++) {
            while (li < lines.size() - 1 && remaining <= 0) {
                li++;
                remaining = lines.get(li).count();
            }
            lineOf[i] = li;
            remaining -= goods.get(i).getCount();
        }
        int chunks = (goods.size() + maxStacks - 1) / maxStacks;
        int[] lastChunk = new int[lines.size()];
        for (int i = 0; i < goods.size(); i++) {
            lastChunk[lineOf[i]] = i / maxStacks;
        }
        long[] allocated = new long[lines.size()];
        long totalItems = goods.stream().mapToLong(ItemStack::getCount).sum();
        long feeAllocated = 0;
        List<Reservation> out = new ArrayList<>();
        for (int c = 0; c < chunks; c++) {
            int from = c * maxStacks;
            int to = Math.min(goods.size(), from + maxStacks);
            Map<Integer, Integer> counts = new LinkedHashMap<>();
            long chunkItems = 0;
            for (int i = from; i < to; i++) {
                counts.merge(lineOf[i], goods.get(i).getCount(), Integer::sum);
                chunkItems += goods.get(i).getCount();
            }
            List<OrderLine> sub = new ArrayList<>();
            long itemsCents = 0;
            for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
                OrderLine l = lines.get(e.getKey());
                long cents = lastChunk[e.getKey()] == c ? l.cents() - allocated[e.getKey()]
                        : BigInteger.valueOf(l.cents()).multiply(BigInteger.valueOf(e.getValue()))
                                .divide(BigInteger.valueOf(Math.max(1, l.count()))).longValue();
                allocated[e.getKey()] += cents;
                itemsCents += cents;
                sub.add(new OrderLine(l.articleId(), l.item(), e.getValue(), cents));
            }
            long fee = c == chunks - 1 ? r.feeCents() - feeAllocated
                    : BigInteger.valueOf(r.feeCents()).multiply(BigInteger.valueOf(chunkItems))
                            .divide(BigInteger.valueOf(Math.max(1, totalItems))).longValue();
            feeAllocated += fee;
            out.add(new Reservation(r.orderId(), r.buyer(), sub, goods.subList(from, to), itemsCents, fee));
        }
        return out;
    }

    // --- état ---

    public int queueSize(UUID terminalId) {
        return queued(terminalId);
    }

    public int freeMessengers(UUID terminalId) {
        return Math.max(0, caps(terminalId).messengers() - airborne.getOrDefault(terminalId, 0));
    }

    public int flightCount() {
        return flights.size();
    }

    private static String approx(BlockPos p) {
        BlockPos ap = Formats.approxPos(p, 16);
        return ap.getX() + ", " + ap.getZ(); // sans l'altitude : seule la position au sol parle au joueur
    }

    private FlightStatus statusOfFlight(Flight f, long now) {
        Waypoint p = FlightMath.position(f.leg, now);
        return new FlightStatus(f.id, f.kind, f.phase, Math.max(0, now - f.departTick),
                approx(BlockPos.containing(p.x(), p.y(), p.z())), p.dim(), FlightMath.remainingDistance(f.leg, now),
                FlightMath.remainingTicks(f.leg, now), FlightMath.progressPermille(f.leg, now), copies(f.cargo), f.target, f.orderId);
    }

    private static List<ItemStack> copies(List<ItemStack> l) {
        List<ItemStack> out = new ArrayList<>();
        l.forEach(s -> out.add(s.copy()));
        return out;
    }

    /** Vols en l'air du terminal, puis voyages en file, puis livraisons en attente de tampon. */
    public List<FlightStatus> statusOf(UUID terminalId, long now) {
        List<FlightStatus> out = new ArrayList<>();
        for (Flight f : flights.values()) {
            if (f.terminalId.equals(terminalId)) {
                out.add(statusOfFlight(f, now));
            }
        }
        TerminalRef t = terminals.get(terminalId);
        String where = t == null ? "" : approx(t.pos().pos());
        String dim = t == null ? "" : t.pos().dimension().location().toString();
        Deque<QueuedJob> q = queues.get(terminalId);
        if (q != null) {
            for (QueuedJob j : q) {
                out.add(new FlightStatus(j.id(), j.kind(), FlightPhase.QUEUED, 0, where, dim, 0, 0, 0, copies(j.goods()), null, j.orderId()));
            }
        }
        List<PendingBatch> pb = pending.get(terminalId);
        if (pb != null && t != null) {
            for (PendingBatch b : pb) {
                out.add(new FlightStatus(UUID.nameUUIDFromBytes((terminalId + b.orderId).getBytes()), b.kind,
                        FlightPhase.AWAITING_PICKUP, 0, where, dim, 0, 0, 1000, copies(b.stacks), null, b.orderId));
            }
        }
        return out;
    }

    /**
     * Vols <b>en l'air</b> (aller ou retour) dont ce joueur est l'acheteur ou le propriétaire expéditeur, tous terminaux
     * confondus. Index par propriétaire : coût proportionnel à ses vols seulement (consommé par le F3 de M10).
     */
    public List<FlightStatus> flightsOf(UUID owner, long now) {
        List<Flight> l = byOwner.get(owner);
        if (l == null) {
            return List.of();
        }
        List<FlightStatus> out = new ArrayList<>(l.size());
        for (Flight f : l) {
            out.add(statusOfFlight(f, now));
        }
        return out;
    }

    /** Ce que ce joueur a déjà envoyé au Comptoir et qui n'y est pas encore vendu. */
    public List<ItemStack> beingSold(UUID owner) {
        List<ItemStack> out = new ArrayList<>();
        queues.values().forEach(q -> q.stream().filter(j -> j.kind() == FlightKind.SALE && j.owner().equals(owner)).forEach(j -> out.addAll(j.cargo())));
        byOwner.getOrDefault(owner, List.of()).stream().filter(f -> f.kind == FlightKind.SALE && f.phase == FlightPhase.OUTBOUND)
                .forEach(f -> out.addAll(f.cargo));
        return out;
    }

    /** Jambe courante de chaque vol en l'air (aller ou retour), par identifiant de vol : source des trajectoires envoyées aux clients. */
    public Map<UUID, fr.eriniumgroup.skyzer.messenger.flight.Leg> airLegs() {
        Map<UUID, fr.eriniumgroup.skyzer.messenger.flight.Leg> out = new HashMap<>(flights.size() * 2);
        for (Flight f : flights.values()) {
            out.put(f.id, f.leg);
        }
        return out;
    }

    /** Piles en attente de tampon pour ce terminal, sans les retirer. */
    public int pendingStacks(UUID terminalId) {
        return pending.getOrDefault(terminalId, List.of()).stream().mapToInt(b -> b.stacks.size()).sum();
    }

    /** Retire et rend jusqu'à {@code maxStacks} piles en attente pour ce terminal. */
    public List<ItemStack> takePendingDelivery(UUID terminalId, int maxStacks) {
        List<ItemStack> out = new ArrayList<>();
        List<PendingBatch> batches = pending.get(terminalId);
        if (batches == null) {
            return out;
        }
        for (PendingBatch b : new ArrayList<>(batches)) {
            while (!b.stacks.isEmpty() && out.size() < maxStacks) {
                out.add(b.stacks.remove(0));
            }
            if (b.stacks.isEmpty()) {
                batches.remove(b);
                settled(b.kind, b.owner, b.orderId, OrderStatus.DELIVERED, null);
            }
        }
        if (batches.isEmpty()) {
            pending.remove(terminalId);
        }
        if (!out.isEmpty()) {
            setDirty();
        }
        return out;
    }

    // --- boucle de simulation ---

    /**
     * Fait avancer tous les vols jusqu'à {@code now} (ticks de jeu) : fins de jambes, redirections, livraisons, départs
     * de la file, dépôt des livraisons dans les tampons des chunks déjà chargés. Ne lit le monde que par
     * {@code hasChunk} puis {@code getBlockEntity} d'un chunk présent. Appelé toutes les {@code stepIntervalTicks}.
     */
    public void step(MinecraftServer srv, long now) {
        long t0 = System.nanoTime();
        this.server = srv;
        FlightSettings st = FlightSettings.fromConfig();
        Map<Waypoint, GlobalPos> comptoirs = comptoirMap();
        for (Flight f : new ArrayList<>(flights.values())) {
            if (advance(f, now, st, comptoirs)) {
                removeFlight(f);
            }
        }
        if (journal.tick(now)) {
            setDirty();
        }
        retireOrphans(now);
        launchPass(now, st, comptoirs);
        flushPending();
        stepNanos += System.nanoTime() - t0;
        stepCount++;
    }

    private void addFlight(Flight f) {
        flights.put(f.id, f);
        byOwner.computeIfAbsent(f.owner, k -> new ArrayList<>()).add(f);
        airborne.merge(f.terminalId, 1, Integer::sum);
        setDirty();
    }

    private void removeFlight(Flight f) {
        flights.remove(f.id);
        List<Flight> l = byOwner.get(f.owner);
        if (l != null) {
            l.remove(f);
            if (l.isEmpty()) {
                byOwner.remove(f.owner);
            }
        }
        airborne.merge(f.terminalId, -1, Integer::sum);
        if (airborne.getOrDefault(f.terminalId, 0) <= 0) {
            airborne.remove(f.terminalId);
        }
        setDirty();
    }

    private void launchPass(long now, FlightSettings st, Map<Waypoint, GlobalPos> comptoirs) {
        for (Map.Entry<UUID, Deque<QueuedJob>> e : new ArrayList<>(queues.entrySet())) {
            TerminalRef t = terminals.get(e.getKey());
            if (t == null) {
                continue;
            }
            Deque<QueuedJob> q = e.getValue();
            while (!q.isEmpty() && freeMessengers(t.id()) > 0) {
                launch(t, q.pollFirst(), now, st, comptoirs);
                setDirty();
            }
            if (q.isEmpty()) {
                queues.remove(e.getKey());
            }
        }
    }

    private void launch(TerminalRef t, QueuedJob job, long now, FlightSettings st, Map<Waypoint, GlobalPos> comptoirs) {
        Waypoint origin = wp(t.pos());
        Optional<GlobalPos> target = nearestComptoir(origin, comptoirs);
        if (target.isEmpty()) {
            // Plus aucun Comptoir : achat remboursé, expédition rendue au tampon avec ses frais.
            if (job.kind() == FlightKind.PURCHASE) {
                ShopService.get(server).refund(job.reservation());
                if (othersOf(job.orderId(), job.id()) > 0) {
                    ShopService.get(server).setOrderStatus(job.owner(), job.orderId(), OrderStatus.IN_FLIGHT);
                }
            } else {
                if (job.feeCents() > 0) {
                    EconomyService.get(server).credit(job.owner(), job.feeCents(), TxType.FEE, "refund:" + job.orderId());
                }
                addPending(t.id(), new PendingBatch(job.orderId(), job.owner(), FlightKind.SALE, job.cargo()));
            }
            return;
        }
        Leg leg = newLeg(LegKind.OUTBOUND, origin, wp(target.get()), now, caps(t.id()), st);
        Flight f = new Flight(UUID.randomUUID(), job.kind(), t.id(), job.owner(), job.orderId(), now, job.feeCents(), origin, leg,
                target.get(), job.goods(), job.reservation());
        addFlight(f);
        if (job.kind() == FlightKind.PURCHASE) {
            ShopService.get(server).setOrderStatus(job.owner(), job.orderId(), OrderStatus.IN_FLIGHT);
        }
    }

    /** Voyages de la même commande encore en file, en l'air ou en attente de tampon (hors celui-ci). */
    private int othersOf(String orderId, UUID exceptId) {
        return othersOf(orderId, exceptId, true);
    }

    private int othersOf(String orderId, UUID exceptId, boolean includePending) {
        int n = 0;
        for (Deque<QueuedJob> q : queues.values()) {
            for (QueuedJob j : q) {
                if (j.orderId().equals(orderId) && !j.id().equals(exceptId)) {
                    n++;
                }
            }
        }
        for (Flight f : flights.values()) {
            if (f.orderId.equals(orderId) && !f.id.equals(exceptId)) {
                n++;
            }
        }
        if (includePending) {
            for (List<PendingBatch> l : pending.values()) {
                for (PendingBatch b : l) {
                    if (b.orderId.equals(orderId)) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /**
     * Fixe le statut d'un achat quand plus aucun autre voyage de la commande n'est en cours. Les livraisons déjà déposées
     * n'empêchent pas « en attente de retrait », mais empêchent « livré » tant qu'il en reste une.
     */
    private void settled(FlightKind kind, UUID owner, String orderId, OrderStatus status, UUID exceptId) {
        boolean includePending = status == OrderStatus.DELIVERED;
        if (kind == FlightKind.PURCHASE && othersOf(orderId, exceptId == null ? new UUID(0, 0) : exceptId, includePending) == 0) {
            ShopService.get(server).setOrderStatus(owner, orderId, status);
        }
    }

    private void addPending(UUID terminalId, PendingBatch b) {
        pending.computeIfAbsent(terminalId, k -> new ArrayList<>()).add(b);
        setDirty();
    }

    /** @return vrai si le vol est terminé et doit être retiré. */
    private boolean advance(Flight f, long now, FlightSettings st, Map<Waypoint, GlobalPos> comptoirs) {
        if (f.phase == FlightPhase.OUTBOUND && !comptoirs.containsValue(f.target)) {
            long at = Math.min(now, f.leg.endTick());
            redirect(f, FlightMath.position(f.leg, at), at, st, comptoirs);
        }
        while (now >= f.leg.endTick()) {
            if (f.phase == FlightPhase.OUTBOUND) {
                arriveAtComptoir(f, st);
            } else {
                complete(f);
                return true;
            }
            setDirty();
        }
        return false;
    }

    private Waypoint returnTarget(Flight f) {
        TerminalRef t = terminals.get(f.terminalId);
        return t != null ? wp(t.pos()) : f.origin;
    }

    /** Le Comptoir visé a disparu : un autre, sans frais en plus ; sinon retour (achat remboursé, vente gardée). */
    private void redirect(Flight f, Waypoint at, long startTick, FlightSettings st, Map<Waypoint, GlobalPos> comptoirs) {
        TerminalCaps c = caps(f.terminalId);
        Optional<GlobalPos> t = nearestComptoir(at, comptoirs);
        if (t.isPresent()) {
            f.target = t.get();
            f.leg = newLeg(LegKind.OUTBOUND, at, wp(t.get()), startTick, c, st);
        } else {
            if (f.kind == FlightKind.PURCHASE && f.reservation != null) {
                ShopService.get(server).refund(f.reservation);
                f.refundedCents = f.reservation.itemsCents() + f.reservation.feeCents();
                f.reservation = null;
                f.cargo = new ArrayList<>();
                if (othersOf(f.orderId, f.id) > 0) {
                    ShopService.get(server).setOrderStatus(f.owner, f.orderId, OrderStatus.IN_FLIGHT);
                }
            }
            f.phase = FlightPhase.RETURN;
            f.leg = newLeg(LegKind.RETURN, at, returnTarget(f), startTick, c, st);
        }
        setDirty();
    }

    private void arriveAtComptoir(Flight f, FlightSettings st) {
        long end = f.leg.endTick();
        if (f.kind == FlightKind.SALE) {
            SaleResult r = ShopService.get(server).sell(f.owner, f.cargo, end, OrderChannel.TERMINAL);
            f.cargo = new ArrayList<>(r.rejected());
            TerminalRef from = terminals.get(f.terminalId);
            if (r.sold().isEmpty() && !r.rejected().isEmpty() && !r.limited() && from != null && from.kind() == TerminalKind.AUTO_SHIPPING) {
                suspended.add(f.terminalId); // sinon la cargaison refusée repart sans fin, port débité à chaque tour
            }
            if (r.creditedCents() > 0 && (from == null || from.kind() == TerminalKind.SHIPPING)) {
                MessengerNet.arrived(server, f.owner, Texts.tr("messenger.arrival.sale"), r.sold(), r.creditedCents());
            }
            for (ArrivalListener l : LISTENERS) {
                l.onSaleArrived(f.terminalId, f.owner, r, end);
            }
        }
        f.phase = FlightPhase.RETURN;
        f.leg = newLeg(LegKind.RETURN, f.leg.to(), returnTarget(f), end, caps(f.terminalId), st);
    }

    private void complete(Flight f) {
        TerminalRef t = terminals.get(f.terminalId);
        List<ItemStack> goods = f.cargo;
        if (t == null) {
            // Terminal disparu : le Relais postal garde la cargaison et dit ce qui a été rendu.
            mailLost(f.owner, goods, f.refundedCents);
            settled(f.kind, f.owner, f.orderId, goods.isEmpty() ? OrderStatus.REFUNDED : OrderStatus.MAILED, f.id);
            return;
        }
        if (goods.isEmpty()) {
            return;
        }
        if (t.owner() == null) {
            // Terminal public : jamais de tampon commun, la livraison va au Relais postal de l'acheteur.
            MailService.get(server).deliver(f.owner, Mail.create(MailKind.DELIVERY, "Skyzer",
                    Texts.tr("messenger.mail.delivery"), "", goods, 0));
            settled(f.kind, f.owner, f.orderId, OrderStatus.MAILED, f.id);
            return;
        }
        addPending(t.id(), new PendingBatch(f.orderId, f.owner, f.kind, goods));
        if (t.kind() == TerminalKind.ORDER || t.kind() == TerminalKind.SHIPPING) {
            MessengerNet.arrived(server, f.owner, Texts.tr(f.kind == FlightKind.PURCHASE ? "messenger.arrival.delivery" : "messenger.arrival.returned"), goods);
        }
        if (f.kind == FlightKind.PURCHASE) {
            QuestEvents.fire(server, f.owner, QuestEvent.MESSENGER_RECEIVED);
        }
        settled(f.kind, f.owner, f.orderId, OrderStatus.AWAITING_PICKUP, f.id);
    }

    /** Dépose les livraisons dans les tampons des terminaux dont le chunk est déjà chargé ; le reste attend. */
    private void flushPending() {
        if (pending.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, List<PendingBatch>> e : new ArrayList<>(pending.entrySet())) {
            TerminalRef t = terminals.get(e.getKey());
            if (t == null) {
                continue;
            }
            ServerLevel level = server.getLevel(t.pos().dimension());
            BlockPos bp = t.pos().pos();
            if (level == null || !level.hasChunk(bp.getX() >> 4, bp.getZ() >> 4)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(bp);
            if (!(be instanceof TerminalBuffer tb) || !t.id().equals(tb.terminalId())) {
                continue;
            }
            List<ItemStack> landed = new ArrayList<>();
            for (PendingBatch b : new ArrayList<>(e.getValue())) {
                for (int i = 0; i < b.stacks.size(); ) {
                    ItemStack left = tb.insertDelivery(b.stacks.get(i).copy());
                    if (left.getCount() < b.stacks.get(i).getCount()) {
                        landed.add(b.stacks.get(i).copyWithCount(b.stacks.get(i).getCount() - left.getCount()));
                    }
                    if (left.isEmpty()) {
                        b.stacks.remove(i);
                        setDirty();
                    } else {
                        if (left.getCount() != b.stacks.get(i).getCount()) {
                            b.stacks.set(i, left);
                            setDirty();
                        }
                        i++;
                    }
                }
                if (b.stacks.isEmpty()) {
                    e.getValue().remove(b);
                    settled(b.kind, b.owner, b.orderId, OrderStatus.DELIVERED, null);
                }
            }
            if (!landed.isEmpty() && be instanceof AbstractTerminalBlockEntity terminal) {
                moved(terminal, landed, 1);
            }
            if (e.getValue().isEmpty()) {
                pending.remove(e.getKey());
            }
        }
    }

    // --- sauvegarde ---

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag ts = new ListTag();
        terminals.values().forEach(t -> ts.add(t.toTag()));
        tag.put("Terminals", ts);
        ListTag cs = new ListTag();
        caps.forEach((id, c) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Id", id);
            e.putInt("Messengers", c.messengers());
            e.putInt("Cargo", c.cargoStacks());
            e.putDouble("Speed", c.speedMultiplier());
            e.putInt("InterDim", c.interDimPercent());
            cs.add(e);
        });
        tag.put("Caps", cs);
        ListTag qs = new ListTag();
        queues.forEach((id, q) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Terminal", id);
            ListTag jobs = new ListTag();
            q.forEach(j -> jobs.add(j.toTag()));
            e.put("Jobs", jobs);
            qs.add(e);
        });
        tag.put("Queues", qs);
        ListTag fs = new ListTag();
        flights.values().forEach(f -> fs.add(f.toTag()));
        tag.put("Flights", fs);
        ListTag ps = new ListTag();
        pending.forEach((id, list) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Terminal", id);
            ListTag bl = new ListTag();
            for (PendingBatch b : list) {
                CompoundTag bt = new CompoundTag();
                bt.putString("Order", b.orderId);
                bt.putUUID("Owner", b.owner);
                bt.putString("Kind", b.kind.name());
                ListTag st = new ListTag();
                b.stacks.forEach(s -> st.add(s.save(new CompoundTag())));
                bt.put("Stacks", st);
                bl.add(bt);
            }
            e.put("Batches", bl);
            ps.add(e);
        });
        tag.put("Pending", ps);
        ListTag su = new ListTag();
        suspended.forEach(id -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Id", id);
            su.add(e);
        });
        tag.put("Suspended", su);
        ListTag os = new ListTag();
        orphanedSince.forEach((id, since) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Id", id);
            e.putLong("Since", since);
            os.add(e);
        });
        tag.put("Orphans", os);
        journal.save(tag);
        return tag;
    }

    public static MessengerService load(CompoundTag tag) {
        MessengerService s = new MessengerService();
        s.journal.load(tag);
        ListTag ts = tag.getList("Terminals", Tag.TAG_COMPOUND);
        for (int i = 0; i < ts.size(); i++) {
            TerminalRef t = TerminalRef.fromTag(ts.getCompound(i));
            if (t != null) {
                s.terminals.put(t.id(), t);
            }
        }
        ListTag cs = tag.getList("Caps", Tag.TAG_COMPOUND);
        for (int i = 0; i < cs.size(); i++) {
            CompoundTag e = cs.getCompound(i);
            s.caps.put(e.getUUID("Id"), new TerminalCaps(e.getInt("Messengers"), e.getInt("Cargo"), e.getDouble("Speed"), e.getInt("InterDim")));
        }
        ListTag qs = tag.getList("Queues", Tag.TAG_COMPOUND);
        for (int i = 0; i < qs.size(); i++) {
            CompoundTag e = qs.getCompound(i);
            Deque<QueuedJob> q = new ArrayDeque<>();
            ListTag jobs = e.getList("Jobs", Tag.TAG_COMPOUND);
            for (int j = 0; j < jobs.size(); j++) {
                q.addLast(QueuedJob.fromTag(jobs.getCompound(j)));
            }
            if (!q.isEmpty()) {
                s.queues.put(e.getUUID("Terminal"), q);
            }
        }
        ListTag fs = tag.getList("Flights", Tag.TAG_COMPOUND);
        for (int i = 0; i < fs.size(); i++) {
            Flight f = Flight.fromTag(fs.getCompound(i));
            if (f != null) {
                s.flights.put(f.id, f);
                s.byOwner.computeIfAbsent(f.owner, k -> new ArrayList<>()).add(f);
                s.airborne.merge(f.terminalId, 1, Integer::sum);
            }
        }
        ListTag ps = tag.getList("Pending", Tag.TAG_COMPOUND);
        for (int i = 0; i < ps.size(); i++) {
            CompoundTag e = ps.getCompound(i);
            List<PendingBatch> list = new ArrayList<>();
            ListTag bl = e.getList("Batches", Tag.TAG_COMPOUND);
            for (int j = 0; j < bl.size(); j++) {
                CompoundTag bt = bl.getCompound(j);
                List<ItemStack> stacks = new ArrayList<>();
                ListTag st = bt.getList("Stacks", Tag.TAG_COMPOUND);
                for (int k = 0; k < st.size(); k++) {
                    stacks.add(ItemStack.of(st.getCompound(k)));
                }
                list.add(new PendingBatch(bt.getString("Order"), bt.getUUID("Owner"), FlightKind.valueOf(bt.getString("Kind")), stacks));
            }
            if (!list.isEmpty()) {
                s.pending.put(e.getUUID("Terminal"), list);
            }
        }
        ListTag su = tag.getList("Suspended", Tag.TAG_COMPOUND);
        for (int i = 0; i < su.size(); i++) {
            s.suspended.add(su.getCompound(i).getUUID("Id"));
        }
        ListTag os = tag.getList("Orphans", Tag.TAG_COMPOUND);
        for (int i = 0; i < os.size(); i++) {
            s.orphanedSince.put(os.getCompound(i).getUUID("Id"), os.getCompound(i).getLong("Since"));
        }
        return s;
    }
}
