package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.net.WetBin;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraft.server.level.ServerLevel;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Le Coupleur (S8.2), collé à une machine : il y met les ingrédients d'une carte, tour par tour, et en retire ce qui sort. Il
 * ne compte que ce qui est vraiment sorti : une carte fausse ne crée rien.
 */
public final class CouplerBlockEntity extends WorkBlockEntity {

    /** Combustible gardé dans le Coupleur, et temps sans résultat, en ticks, avant de dire que rien ne sort. */
    public static final int FUEL_STOCK = 16, SILENCE = 2400;
    /** Tours engagés d'avance dans la machine : assez pour qu'elle ne s'arrête pas, assez peu pour que l'annulation reste utile. */
    private static final int AHEAD = 8;

    /** Fin d'un tour déjà commencé : ce que la machine n'a pas encore accepté. */
    private final Map<ItemKey, Long> pending = new LinkedHashMap<>();
    /** Tours dont tout est dans la machine, et résultats sortis depuis le dernier tour complet. */
    private long loaded, got;
    private long quietSince = -1;
    /** Lot abandonné : finir ce que la machine tient, n'y rien mettre de plus. Redit par la commande à chaque battement. */
    private boolean closing;
    /** Durée constatée d'un tour, en ticks ; 0 tant que rien n'est sorti. */
    private double pace;
    private long lastRun = -1;
    /** Commande dont la carte n'a rien donné ici : ne pas la reprendre. */
    @Nullable private UUID failed;
    @Nullable private ItemKey fuel = ItemKey.of(new ItemStack(net.minecraft.world.item.Items.COAL));
    /** Corrections du joueur : case → rôle. */
    private final Map<String, SlotProbe.Role> fixes = new HashMap<>();
    private List<SlotProbe.Slot> slots = List.of();
    private long probedAt = -1;
    private String machineId = "";

    public CouplerBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.COUPLER_BE.get(), pos, state, 9, 9);
    }

    // --- machine ---

    public Direction to() {
        return getBlockState().getValue(CouplerBlock.TO);
    }

    /** La machine collée, si elle est chargée, du même Domaine et du même propriétaire. */
    @Nullable
    public BlockEntity machine() {
        BlockPos at = worldPosition.relative(to());
        BlockEntity be = level == null || !level.isAreaLoaded(at, 1) ? null : level.getBlockEntity(at);
        return be == null || be instanceof WarehouseBlockEntity || TerrainGuard.crosses(level, worldPosition, at) || TerrainGuard.crosses(level, at, worldPosition)
                || be instanceof OwnedBlockEntity o && o.owner() != null && !o.owner().equals(owner()) && !(owner() != null && CrewIndex.sameCrew(o.owner(), owner())) ? null : be;
    }

    /** Identifiant du bloc de la machine ; vide s'il n'y en a pas. */
    public String machineId() {
        BlockEntity be = machine();
        return be == null ? "" : fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines.id(level, be.getBlockPos());
    }

    @Override
    public boolean suits(Card<ItemKey> card) {
        return !card.grid() && card.machine().equals(machineId()) && card.needs().keySet().stream().filter(DropItem::is).allMatch(this::holdsFluid) && slots(level.getGameTime()).stream().anyMatch(s -> !fixes.containsKey(s.key())
                || s.role() == SlotProbe.Role.INPUT || s.role() == SlotProbe.Role.RESERVED);
    }

    // --- réservoirs de la machine ---

    /** Les réservoirs que montre la machine, une face après l'autre, sans doublon. */
    private static List<IFluidHandler> tanks(@Nullable BlockEntity m) {
        return m == null ? List.of() : SlotProbe.faces().stream().map(f -> m.getCapability(ForgeCapabilities.FLUID_HANDLER, f).resolve().orElse(null))
                .filter(java.util.Objects::nonNull).distinct().toList();
    }

    /** La machine a-t-elle un réservoir où ce fluide est permis ? */
    private boolean holdsFluid(ItemKey drop) {
        FluidStack f = DropItem.fluid(drop, 1);
        return tanks(machine()).stream().anyMatch(h -> java.util.stream.IntStream.range(0, h.getTanks()).anyMatch(i -> h.isFluidValid(i, f)));
    }

    /** Verse d'un coup, ou ne verse rien : un réservoir à moitié servi fausserait le tour. */
    private static long fill(BlockEntity m, ItemKey drop, long n, boolean simulate) {
        FluidStack f = DropItem.fluid(drop, n);
        for (IFluidHandler h : tanks(m)) {
            if (h.fill(f, IFluidHandler.FluidAction.SIMULATE) >= n) {
                return simulate ? n : h.fill(f, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        return 0;
    }

    /** Retire jusqu'à {@code n} de ce fluide. */
    private static long drain(BlockEntity m, ItemKey drop, long n) {
        for (IFluidHandler h : n <= 0 ? List.<IFluidHandler>of() : tanks(m)) {
            FluidStack out = h.drain(DropItem.fluid(drop, n), IFluidHandler.FluidAction.EXECUTE);
            if (!out.isEmpty()) {
                return out.getAmount();
            }
        }
        return 0;
    }

    public boolean failed(UUID order) {
        return order.equals(failed);
    }

    @Override
    public double pace() {
        return pace;
    }

    @Override
    protected boolean committed() {
        return loaded > 0 || !pending.isEmpty();
    }

    /** Cases de la machine, relues toutes les 5 s ou quand la machine change. */
    public List<SlotProbe.Slot> slots(long now) {
        BlockEntity m = machine();
        String id = machineId();
        if (m == null) {
            slots = List.of();
        } else if (probedAt < 0 || now - probedAt >= 100 || !id.equals(machineId)) {
            List<ItemStack> samples = new ArrayList<>();
            if (ticket() != null) {
                ticket().card().needs().keySet().stream().filter(k -> !DropItem.is(k)).forEach(k -> samples.add(k.stack(1)));
            }
            slots = SlotProbe.probe(m, samples).stream().map(s -> fixes.containsKey(s.key()) ? new SlotProbe.Slot(s.face(), s.index(), fixes.get(s.key())) : s).toList();
            probedAt = now;
        }
        machineId = id;
        return slots;
    }

    /** Ce rôle a-t-il été corrigé par le joueur ? */
    public boolean fixed(String slot) {
        return fixes.containsKey(slot);
    }

    public void fix(String slot, @Nullable SlotProbe.Role role) {
        if (role == null) {
            fixes.remove(slot);
        } else if (fixes.size() < 7 * SlotProbe.MAX_SLOTS) {
            fixes.put(slot, role);
        }
        probedAt = -1;
        setChanged();
    }

    // --- combustible ---

    @Nullable
    public ItemKey fuel() {
        return fuel;
    }

    /** Faux si cet objet ne brûle pas. */
    public boolean setFuel(@Nullable ItemStack s) {
        if (s != null && !s.isEmpty() && ForgeHooks.getBurnTime(s, null) <= 0) {
            return false;
        }
        fuel = s == null || s.isEmpty() ? null : ItemKey.of(s);
        setChanged();
        return true;
    }

    /** Combustible à faire apporter. */
    public long wantsFuel(long coming, long now) {
        if (fuel == null || ticket() == null || slots(now).stream().noneMatch(s -> s.role() == SlotProbe.Role.FUEL)) {
            return 0;
        }
        long have = spareFuel() + coming - ticket().card().needs().getOrDefault(fuel, 0L) * Math.max(0, ticket().runs() - loaded);
        return have >= FUEL_STOCK / 2 ? 0 : room(fuel, FUEL_STOCK - Math.max(0, have));
    }

    private long spareFuel() {
        return fuel == null ? 0 : super.surplus().getOrDefault(fuel, 0L);
    }

    /** Les tours engagés ne sont plus dans le bac ; un peu de combustible y reste. */
    @Override
    protected Map<ItemKey, Long> surplus() {
        Ticket t = ticket();
        Map<ItemKey, Long> m = Bins.content(input);
        if (t != null) {
            long waiting = Math.max(0, t.runs() - loaded - (pending.isEmpty() ? 0 : 1));
            t.card().needs().forEach((k, n) -> m.computeIfPresent(k, (x, had) -> had - n * waiting - pending.getOrDefault(k, 0L)));
            if (fuel != null) {
                m.computeIfPresent(fuel, (k, had) -> had - FUEL_STOCK);
            }
        }
        m.values().removeIf(n -> n <= 0);
        return m;
    }

    // --- travail ---

    @Override
    public void work(WarehouseNet net, long now) {
        repay();
        BlockEntity m = machine();
        Ticket t = ticket();
        if (m == null) {
            because(t == null ? Cause.NONE : Cause.NO_MACHINE);
            return;
        }
        if (t == null) {
            because(Cause.NONE);
            return;
        }
        List<SlotProbe.Slot> all = slots(now);
        boolean out = pull(m, all, t.card());
        t = ticket();
        if (t == null || t.runs() <= 0) {
            loaded = 0;
            pending.clear();
            return;
        }
        feed(m, all);
        boolean in = push(m, all, t);
        if (out || in || !committed()) {
            quietSince = now;
        }
        if (cause() == Cause.OUTPUT_FULL || cause() == Cause.REFUSED && loaded == 0) {
            return;
        }
        because(committed() && now - quietSince >= SILENCE ? Cause.NO_OUTPUT : cause() == Cause.REFUSED && loaded > 0 ? Cause.NONE : cause());
        if (cause() == Cause.NO_OUTPUT) {
            failed = t.order();
            reclaim(m, all, t.card());
        }
    }

    /** Retire ce qui sort. Une case d'entrée ne rend que les résultats annoncés, jamais un ingrédient. */
    private boolean pull(BlockEntity m, List<SlotProbe.Slot> all, Card<ItemKey> card) {
        boolean moved = false, full = false;
        for (SlotProbe.Slot s : all) {
            IItemHandler h = s.role() == SlotProbe.Role.FUEL ? null : SlotProbe.handler(m, s.face());
            ItemStack seen = h == null || s.index() >= h.getSlots() ? ItemStack.EMPTY : h.extractItem(s.index(), 64, true);
            if (seen.isEmpty()) {
                continue;
            }
            ItemKey k = ItemKey.of(seen);
            if (s.role() != SlotProbe.Role.OUTPUT && (!card.gives().containsKey(k) || card.needs().containsKey(k))) {
                continue;
            }
            int n = (int) Bins.room(output, k, seen.getCount(), Map.of());
            full |= n < seen.getCount();
            ItemStack took = n <= 0 ? ItemStack.EMPTY : h.extractItem(s.index(), n, false);
            if (!took.isEmpty()) {
                moved = true;
                ItemKey real = ItemKey.of(took);
                long over = Bins.put(output, real, took.getCount());
                if (over > 0) { // une machine a donné autre chose que ce qu'elle montrait
                    net.minecraft.world.level.block.Block.popResource(level, worldPosition, real.stack(over));
                }
                count(card, real, took.getCount());
            }
        }
        for (Map.Entry<ItemKey, Long> e : card.gives().entrySet()) {
            if (DropItem.is(e.getKey()) && !card.needs().containsKey(e.getKey())) {
                long n = drain(m, e.getKey(), Bins.room(output, e.getKey(), WetBin.STACK, Map.of()));
                if (n > 0) {
                    moved = true;
                    Bins.put(output, e.getKey(), n);
                    count(card, e.getKey(), n);
                }
            }
        }
        because(full ? Cause.OUTPUT_FULL : cause() == Cause.OUTPUT_FULL ? Cause.NONE : cause());
        return moved;
    }

    private void count(Card<ItemKey> card, ItemKey k, long n) {
        if (ticket() == null || !k.equals(card.result().key())) {
            return;
        }
        long each = card.gives().get(k);
        got += n;
        long runs = got / each;
        got %= each;
        loaded = Math.max(0, loaded - runs);
        if (runs > 0) {
            long now = level.getGameTime();
            if (lastRun >= 0) {
                double took = Math.max(1, now - lastRun) / (double) runs;
                pace = pace <= 0 ? took : pace * .8 + took * .2;
            }
            lastRun = now;
            finished(runs);
        }
        setChanged();
    }

    // --- machines qui poussent leur résultat au lieu de le laisser prendre (concasseur d'Immersive Engineering) ---

    /** Ouvert à la seule machine : rien ne s'en retire, tout s'y pose. */
    private final class Mouth implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack.isEmpty() ? ItemStack.EMPTY : receive(stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return true;
        }
    }

    private final Mouth mouth = new Mouth();
    private LazyOptional<IItemHandler> opening = LazyOptional.empty();

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable net.minecraft.core.Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && !isRemoved() && side == to() && machine() != null) {
            if (!opening.isPresent()) {
                opening = LazyOptional.of(() -> mouth);
            }
            return opening.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        opening.invalidate();
    }

    /**
     * Un résultat attendu va au Coupleur qui a nourri cette machine, celui-ci ou un autre : c'est lui qui tient la commande. Le
     * reste est gardé ici et un robot le range. Rend ce qui n'a pas trouvé de place.
     */
    private ItemStack receive(ItemStack stack, boolean simulate) {
        ItemKey k = ItemKey.of(stack);
        CouplerBlockEntity by = feeder(k);
        long n = stack.getCount(), there = by == null ? 0 : Bins.room(by.output, k, n, Map.of()), here = by == this ? 0 : Bins.room(output, k, n - there, Map.of());
        if (!simulate && there + here > 0) {
            Bins.put(output, k, here);
            if (by != null) {
                Bins.put(by.output, k, there);
                by.quietSince = level.getGameTime();
                by.count(by.ticket().card(), k, there + here);
            }
            setChanged();
        }
        return there + here >= n ? ItemStack.EMPTY : stack.copyWithCount((int) (n - there - here));
    }

    @Nullable
    private CouplerBlockEntity feeder(ItemKey k) {
        if (expects(k)) {
            return this;
        }
        WarehouseNet net = level instanceof ServerLevel l ? WarehouseService.get(l.getServer()).net(this) : null;
        String id = machineId();
        return net == null ? null : net.works.stream().filter(w -> w instanceof CouplerBlockEntity c && c != this && c.level == level && c.expects(k) && c.machineId().equals(id))
                .map(w -> (CouplerBlockEntity) w).filter(c -> touches(worldPosition.relative(to()), c.worldPosition.relative(c.to()))).findFirst().orElse(null);
    }

    private boolean expects(ItemKey k) {
        return ticket() != null && loaded > 0 && ticket().card().result().key().equals(k);
    }

    /** Deux blocs de la même machine, de proche en proche : une grosse machine en compte des dizaines. */
    private boolean touches(BlockPos a, BlockPos b) {
        net.minecraft.world.level.block.Block kind = level.getBlockState(a).getBlock();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>(List.of(a));
        java.util.ArrayDeque<BlockPos> next = new java.util.ArrayDeque<>(seen);
        while (!next.isEmpty() && seen.size() < 256) {
            BlockPos p = next.poll();
            if (p.equals(b)) {
                return true;
            }
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos q = p.relative(d);
                if (!seen.contains(q) && level.isLoaded(q) && level.getBlockState(q).is(kind)) {
                    seen.add(q);
                    next.add(q);
                }
            }
        }
        return seen.contains(b);
    }

    /** Rien n'est sorti : reprend les ingrédients que la machine n'a pas touchés, sinon ils boucheraient la recette suivante. */
    private void reclaim(BlockEntity m, List<SlotProbe.Slot> all, Card<ItemKey> card) {
        for (Map.Entry<ItemKey, Long> e : card.needs().entrySet()) {
            long left = Bins.room(input, e.getKey(), e.getValue() * loaded, Map.of());
            if (DropItem.is(e.getKey())) {
                Bins.put(input, e.getKey(), drain(m, e.getKey(), left));
                continue;
            }
            for (SlotProbe.Slot s : all) {
                IItemHandler h = s.role() == SlotProbe.Role.INPUT || s.role() == SlotProbe.Role.RESERVED ? SlotProbe.handler(m, s.face()) : null;
                if (left > 0 && h != null && s.index() < h.getSlots() && e.getKey().matches(h.extractItem(s.index(), (int) left, true))) {
                    int n = h.extractItem(s.index(), (int) left, false).getCount();
                    Bins.put(input, e.getKey(), n);
                    left -= n;
                }
            }
        }
    }

    private void feed(BlockEntity m, List<SlotProbe.Slot> all) {
        long inside = 0; // une même case peut se montrer par plusieurs faces
        for (SlotProbe.Slot s : all) {
            IItemHandler h = s.role() == SlotProbe.Role.FUEL ? SlotProbe.handler(m, s.face()) : null;
            inside = h == null || s.index() >= h.getSlots() || fuel == null || !fuel.matches(h.getStackInSlot(s.index())) ? inside : Math.max(inside, h.getStackInSlot(s.index()).getCount());
        }
        long n = Math.min(spareFuel(), FUEL_STOCK / 2 - inside);
        if (n > 0) {
            Bins.take(input, fuel, insert(m, all, fuel, n, SlotProbe.Role.FUEL, false));
        }
    }

    /** Engage des tours entiers : jamais un seul ingrédient d'une recette qui en demande deux. */
    private boolean push(BlockEntity m, List<SlotProbe.Slot> all, Ticket t) {
        boolean moved = settlePending(m, all);
        while (!closing && pending.isEmpty() && loaded < Math.min(AHEAD, t.runs()) && Lots.possible(Bins.content(input), t.card().needs()) > 0) {
            for (Map.Entry<ItemKey, Long> e : t.card().needs().entrySet()) {
                if (insert(m, all, e.getKey(), e.getValue(), SlotProbe.Role.INPUT, true) < e.getValue()) {
                    if (loaded == 0) {
                        because(Cause.REFUSED);
                    }
                    return moved;
                }
            }
            because(Cause.NONE);
            pending.putAll(t.card().needs());
            moved |= settlePending(m, all);
        }
        return moved;
    }

    private boolean settlePending(BlockEntity m, List<SlotProbe.Slot> all) {
        if (pending.isEmpty()) {
            return false;
        }
        boolean moved = false;
        for (Map.Entry<ItemKey, Long> e : Map.copyOf(pending).entrySet()) {
            long n = insert(m, all, e.getKey(), Math.min(e.getValue(), Bins.count(input, e.getKey())), SlotProbe.Role.INPUT, false);
            if (n > 0) {
                Bins.take(input, e.getKey(), n);
                pending.computeIfPresent(e.getKey(), (k, had) -> had == n ? null : had - n);
                moved = true;
            }
        }
        if (pending.isEmpty()) {
            loaded++;
        }
        setChanged();
        return moved;
    }

    /** Pose dans les cases de ce rôle, une même case n'étant essayée qu'à travers une face à la fois ; rend ce qui est entré. */
    private static long insert(BlockEntity m, List<SlotProbe.Slot> all, ItemKey key, long n, SlotProbe.Role role, boolean simulate) {
        if (DropItem.is(key)) {
            return fill(m, key, n, simulate);
        }
        long left = n;
        net.minecraft.core.Direction only = null;
        boolean chosen = false;
        for (SlotProbe.Slot s : all) {
            boolean fits = s.role() == role || role == SlotProbe.Role.INPUT && s.role() == SlotProbe.Role.RESERVED;
            if (!fits || left <= 0 || simulate && chosen && s.face() != only) {
                continue;
            }
            IItemHandler h = SlotProbe.handler(m, s.face());
            if (h == null || s.index() >= h.getSlots()) {
                continue;
            }
            int give = (int) Math.min(left, key.maxStack());
            int in = give - h.insertItem(s.index(), key.stack(give), simulate).getCount();
            if (in > 0) {
                left -= in;
                only = s.face();
                chosen = true;
            }
        }
        return n - left;
    }

    /** Machine enlevée ou carte sans effet : ce qui est encore ici repart au stock, ce que la machine a gardé lui reste. */
    @Override
    public void release() {
        closing = true;
        if (cause() == Cause.NO_MACHINE || cause() == Cause.NO_OUTPUT) {
            loaded = 0;
            pending.clear();
            got = 0;
        }
        super.release();
    }

    @Override
    protected void setTicket(@Nullable Ticket t) {
        if (t == null || ticket() == null) {
            closing = false;
            loaded = 0;
            got = 0;
            pending.clear();
            quietSince = level == null ? 0 : level.getGameTime();
            lastRun = -1;
            probedAt = -1;
        }
        super.setTicket(t);
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        super.saveContent(tag);
        tag.putLong("Loaded", loaded);
        tag.putLong("Got", got);
        tag.putDouble("Pace", pace);
        ListTag p = new ListTag();
        pending.forEach((k, n) -> p.add(k.save(n)));
        tag.put("Pending", p);
        tag.put("Fuel", fuel == null ? new CompoundTag() : fuel.save(1));
        CompoundTag f = new CompoundTag();
        fixes.forEach((k, r) -> f.putString(k, r.name()));
        tag.put("Fixes", f);
        if (failed != null) {
            tag.putUUID("Failed", failed);
        }
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        super.loadContent(tag);
        if (!tag.contains("Fixes")) {
            return;
        }
        loaded = tag.getLong("Loaded");
        got = tag.getLong("Got");
        pace = tag.getDouble("Pace");
        pending.clear();
        for (Tag t : tag.getList("Pending", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) t);
            if (k != null) {
                pending.put(k, ((CompoundTag) t).getLong("Count"));
            }
        }
        fuel = tag.getCompound("Fuel").isEmpty() ? null : ItemKey.load(tag.getCompound("Fuel"));
        fixes.clear();
        CompoundTag f = tag.getCompound("Fixes");
        for (String k : f.getAllKeys()) {
            try {
                fixes.put(k, SlotProbe.Role.valueOf(f.getString(k)));
            } catch (IllegalArgumentException ignored) {
                // rôle d'une autre version : la détection décide
            }
        }
        failed = tag.hasUUID("Failed") ? tag.getUUID("Failed") : null;
    }
}
