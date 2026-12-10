package fr.eriniumgroup.skyzer.messenger.auto;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.messenger.MessengerConfig;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.OrderResult;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.flight.FlightStatus;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.Quote;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Terminal d'achat automatique : commande ses lignes sur redstone, seuil de stock ou ordinateur, et paie le propriétaire. */
public final class AutoOrderTerminalBlockEntity extends AbstractAutoTerminalBlockEntity {

    /** Un déclenchement en attente d'un Messager. */
    private record QueuedTrigger(List<CartLine> lines, String source) {}

    private static int queueLimitForTests = -1;

    private AutoOrderSettings settings = AutoOrderSettings.DEFAULT;
    private final Deque<QueuedTrigger> pending = new ArrayDeque<>();
    private boolean powered;
    /** Dernier achat annulé (mode à événement), affiché jusqu'au prochain déclenchement. */
    private AutoStatus lastError;

    public AutoOrderTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(AutoContent.ORDER_BE.get(), pos, state);
    }

    /** Pour les GameTests : borne de la file des déclenchements ({@code -1} = réglage du serveur). */
    public static void queueLimitForTests(int max) {
        queueLimitForTests = max;
    }

    private static int queueLimit() {
        return queueLimitForTests >= 0 ? queueLimitForTests : MessengerConfig.maxQueuePerTerminal();
    }

    @Override
    public TerminalKind kind() {
        return TerminalKind.AUTO_ORDER;
    }

    @Override
    protected boolean acceptsFromPlayer(ItemStack stack) {
        return false; // le tampon ne reçoit que les livraisons
    }

    public AutoOrderSettings settings() {
        return settings;
    }

    @Override
    public boolean allowComputer() {
        return settings.allowComputer();
    }

    public int pendingTriggers() {
        return pending.size();
    }

    @Override
    protected void resetForNewOwner() {
        super.resetForNewOwner();
        settings = AutoOrderSettings.DEFAULT;
        pending.clear();
        lastError = null;
    }

    /**
     * Applique des réglages demandés par un joueur. Faux : refusés (pas le droit ou valeurs hors bornes). Seul le
     * propriétaire change l'autorisation donnée aux ordinateurs.
     */
    public boolean applySettings(ServerPlayer actor, AutoOrderSettings s) {
        if (!canManage(actor) || s == null || !s.valid()) {
            return false;
        }
        boolean allow = actor.getUUID().equals(owner()) ? s.allowComputer() : settings.allowComputer();
        if (s.trigger() != settings.trigger() || !s.lines().equals(settings.lines())) {
            pending.clear();
        }
        settings = new AutoOrderSettings(s.lines(), s.trigger(), s.threshold(), s.outputFace(), allow);
        lastError = null;
        setChanged();
        return true;
    }

    /** Met un achat en file (front montant ou ordinateur). Faux si la file est pleine. */
    public boolean trigger(List<CartLine> lines, String source) {
        if (lines.isEmpty() || AutoLogic.enqueue(pending.size(), queueLimit()) <= pending.size()) {
            setStatus(AutoStatus.QUEUE_FULL);
            return false;
        }
        pending.addLast(new QueuedTrigger(List.copyOf(lines), source));
        lastError = null;
        setStatus(AutoStatus.QUEUED);
        setChanged();
        return true;
    }

    @Override
    public void onNeighborSignal(boolean now) {
        if (AutoLogic.risingEdge(now, powered) && settings.trigger() == AutoTriggerMode.REDSTONE_RISING
                && !settings.lines().isEmpty()) {
            trigger(settings.lines(), "redstone");
        }
        if (now != powered) {
            powered = now;
            setChanged();
        }
    }

    @Override
    public void step() {
        if (!(level instanceof ServerLevel sl) || owner() == null || !MessengerConfig.enabled()) {
            return;
        }
        MessengerService svc = service(sl);
        if (pushOutput(svc)) {
            setStatus(AutoStatus.OUTPUT_BLOCKED);
            return;
        }
        AutoTriggerMode mode = settings.trigger();
        // Sans case à compter en sortie (rien, ou une entrée aveugle), le stock paraîtrait toujours bas : achat sans fin.
        if (mode == AutoTriggerMode.STORAGE_THRESHOLD && !settings.lines().isEmpty()
                && neighbor(settings.outputFace()).filter(h -> h.getSlots() > 0).isEmpty()) {
            setStatus(AutoStatus.UNREADABLE_OUTPUT);
            return;
        }
        boolean discrete = AutoLogic.isDiscrete(mode);
        boolean want = discrete ? !pending.isEmpty()
                : !settings.lines().isEmpty() && AutoLogic.shouldOrder(mode, sl.hasNeighborSignal(worldPosition), powered,
                        mode == AutoTriggerMode.STORAGE_THRESHOLD ? stored(sl, svc) : 0, settings.threshold(), true);
        boolean flying = !svc.statusOf(terminalId(), sl.getGameTime()).isEmpty();
        if (!want) {
            if (flying) {
                setStatus(AutoStatus.IN_FLIGHT);
            } else if (discrete && lastError != null) {
                setStatus(lastError);
            } else if (settings.lines().isEmpty() && pending.isEmpty()) {
                setStatus(AutoStatus.IDLE);
            } else {
                setStatus(mode == AutoTriggerMode.STORAGE_THRESHOLD ? AutoStatus.IDLE : AutoStatus.WAITING_TRIGGER);
            }
            return;
        }
        if (!messengerFree(svc)) {
            setStatus(!discrete ? AutoStatus.IN_FLIGHT
                    : pending.size() >= queueLimit() ? AutoStatus.QUEUE_FULL : AutoStatus.QUEUED);
            return;
        }
        List<CartLine> lines = discrete ? pending.peekFirst().lines() : settings.lines();
        AutoStatus outcome = depart(sl, svc, lines).status();
        if (discrete && outcome != AutoStatus.NO_ENERGY) {
            pending.removeFirst();
            lastError = outcome == AutoStatus.IN_FLIGHT ? null : outcome;
            setChanged();
        }
        setStatus(outcome);
    }

    private record Departure(AutoStatus status, OrderResult result) {}

    private static Departure refused(AutoStatus s) {
        return new Departure(s, new OrderResult(false, "", 0, 0, Component.translatable(s.key())));
    }

    /** Passe la commande si tout est réuni. L'énergie n'est retirée que si la commande est acceptée. */
    private Departure depart(ServerLevel sl, MessengerService svc, List<CartLine> lines) {
        long fee = svc.quoteFee(terminalId());
        if (fee < 0) {
            return refused(AutoStatus.NO_COMPTOIR);
        }
        ShopService shop = ShopService.get(sl.getServer());
        Quote q = shop.quote(owner(), lines, fee);
        if (q.error().isPresent()) {
            return new Departure(AutoStatus.ORDER_REFUSED, new OrderResult(false, "", 0, 0, q.error().get()));
        }
        int stacks = 0;
        for (CartLine l : lines) {
            int max = shop.catalog().article(l.articleId()).map(a -> BuiltInRegistries.ITEM.get(a.item()).getMaxStackSize())
                    .orElse(64);
            stacks += (l.count() + max - 1) / max;
        }
        int per = Math.max(1, svc.caps(terminalId()).cargoStacks());
        int trips = (stacks + per - 1) / per;
        long needed = (long) trips * MessengerConfig.autoEnergyPerTrip();
        // Jamais réalisable : plus d'énergie que la réserve, ou plus de voyages que la file. Attendre ne servirait à rien.
        if (needed > energy().getMaxEnergyStored() || trips > MessengerConfig.maxQueuePerTerminal()) {
            return refused(AutoStatus.TOO_LARGE);
        }
        if (energy().getEnergyStored() < needed) {
            return refused(AutoStatus.NO_ENERGY);
        }
        if (EconomyService.get(sl.getServer()).balance(owner()) < q.totalCents()) {
            return refused(AutoStatus.INSUFFICIENT_FUNDS);
        }
        OrderResult r = svc.placeOrder(terminalId(), owner(), lines);
        if (!r.ok()) {
            return new Departure(AutoStatus.ORDER_REFUSED, r);
        }
        energy().tryConsume((int) needed);
        return new Departure(AutoStatus.IN_FLIGHT, r);
    }

    /** Commande immédiate des lignes réglées (ordinateur). */
    public OrderResult orderNow(String source) {
        if (!(level instanceof ServerLevel sl) || owner() == null) {
            return new OrderResult(false, "", 0, 0, Component.translatable("skyzer_beyond.messenger.error.disabled"));
        }
        if (settings.lines().isEmpty()) {
            return refused(AutoStatus.IDLE).result();
        }
        Departure d = depart(sl, service(sl), settings.lines());
        SkyzerBeyond.LOGGER.debug("[skyzer_beyond] commande immédiate ({}) : {}", source, d.status());
        setStatus(d.status());
        return d.result();
    }

    /** Pousse le tampon vers la sortie. Vrai si des objets ne peuvent plus partir (on ne commande plus). */
    private boolean pushOutput(MessengerService svc) {
        var out = neighbor(settings.outputFace());
        if (out.isPresent()) {
            boolean left = false;
            IItemHandler target = out.get();
            for (int i = 0; i < buffer().getSlots(); i++) {
                ItemStack st = buffer().getStackInSlot(i);
                if (st.isEmpty()) {
                    continue;
                }
                ItemStack rest = ItemHandlerHelper.insertItem(target, st.copy(), false);
                if (rest.getCount() != st.getCount()) {
                    buffer().setStackInSlot(i, rest);
                }
                left |= !rest.isEmpty();
            }
            return left;
        }
        for (int i = 0; i < buffer().getSlots(); i++) {
            if (buffer().getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Unités des objets commandés déjà là : sortie, tampon et tout ce qui est en route. */
    private long stored(ServerLevel sl, MessengerService svc) {
        Set<Item> wanted = new HashSet<>();
        ShopService shop = ShopService.get(sl.getServer());
        for (CartLine l : settings.lines()) {
            shop.catalog().article(l.articleId()).map(Article::item).ifPresent(id -> wanted.add(BuiltInRegistries.ITEM.get(id)));
        }
        long n = count(buffer(), wanted);
        var out = neighbor(settings.outputFace());
        if (out.isPresent()) {
            n += count(out.get(), wanted);
        }
        for (FlightStatus f : svc.statusOf(terminalId(), sl.getGameTime())) {
            for (ItemStack s : f.cargo()) {
                if (wanted.contains(s.getItem())) {
                    n += s.getCount();
                }
            }
        }
        return n;
    }

    private static long count(IItemHandler h, Set<Item> wanted) {
        long n = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (wanted.contains(s.getItem())) {
                n += s.getCount();
            }
        }
        return n;
    }

    @Override
    protected IItemHandler exposedBuffer() {
        return new OneWayItems(buffer(), false);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        AutoOrderSettings.CODEC.encodeStart(NbtOps.INSTANCE, settings).result().ifPresent(t -> tag.put("Settings", t));
        ListTag queue = new ListTag();
        for (QueuedTrigger q : pending) {
            CompoundTag t = new CompoundTag();
            AutoOrderSettings.LINE.listOf().encodeStart(NbtOps.INSTANCE, q.lines()).result().ifPresent(l -> t.put("Lines", l));
            t.putString("Source", q.source());
            queue.add(t);
        }
        tag.put("Pending", queue);
        tag.putBoolean("Powered", powered);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Settings")) {
            AutoOrderSettings.CODEC.parse(NbtOps.INSTANCE, tag.get("Settings"))
                    .resultOrPartial(e -> SkyzerBeyond.LOGGER.warn("[skyzer_beyond] réglages de terminal illisibles : {}", e))
                    .ifPresent(s -> settings = s);
        }
        pending.clear();
        ListTag queue = tag.getList("Pending", Tag.TAG_COMPOUND);
        for (int i = 0; i < queue.size(); i++) {
            CompoundTag t = queue.getCompound(i);
            List<CartLine> lines = new ArrayList<>();
            AutoOrderSettings.LINE.listOf().parse(NbtOps.INSTANCE, t.getList("Lines", Tag.TAG_COMPOUND)).result()
                    .ifPresent(lines::addAll);
            if (!lines.isEmpty()) {
                pending.addLast(new QueuedTrigger(lines, t.getString("Source")));
            }
        }
        powered = tag.getBoolean("Powered");
    }
}
