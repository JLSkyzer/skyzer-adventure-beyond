package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines;
import fr.eriniumgroup.skyzer.warehouse.craft.smart.Contraptions;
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
 *
 * <p>Une chaîne de plusieurs machines a deux Coupleurs de la même couleur : l'un ne fait que mettre, l'autre que retirer.</p>
 */
public final class CouplerBlockEntity extends WorkBlockEntity {

    /** Combustible gardé dans le Coupleur, et temps sans résultat, en ticks, avant de dire que rien ne sort. */
    public static final int FUEL_STOCK = 16, SILENCE = 2400;
    /** Tours engagés d'avance dans la machine : assez pour qu'elle ne s'arrête pas, assez peu pour que l'annulation reste utile. */
    private static final int AHEAD = 8, TRIES_AHEAD = 16, LINE_AHEAD = 32;
    /** Ticks sans rien voir bouger avant de dire que les essais engagés n'ont rien donné : dans une machine, dans une chaîne. */
    private static final int SETTLE = 100, LINE_SETTLE = 600;
    /** Une chaîne d'assemblage fait plusieurs tours avant de rendre sa première pièce. */
    private static final int LINE_SILENCE = 6000;
    /** Essais ratés d'affilée, en nombre d'essais moyens, avant de ne plus y croire : une chance sur cent soixante mille. */
    private static final int UNLUCKY = 12;
    /** Après une commande, temps où le Coupleur ramasse encore ce que la machine finit. */
    private static final int SWEEP = 600;
    public static final int COLORS = 8;

    /** Seul, au début ou à la fin d'une chaîne. */
    public enum Mode {
        ALONE, ENTRY, EXIT;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private Mode mode = Mode.ALONE;
    private int color;
    /** Ce que fait la chaîne, choisi par le joueur ; vide : ce que fait la première machine. */
    private String does = "";
    private long misses, sweepUntil;
    @Nullable private Card<ItemKey> last;
    /** Ce que l'Entrepôt a mis dans le filtre de la machine, à retirer ensuite ; vide : rien. */
    private ItemStack aimed = ItemStack.EMPTY;
    /** Dernière carte dont on a cherché le premier résultat : la recherche lit toutes les recettes. */
    @Nullable private Card<ItemKey> sought;
    private ItemStack found = ItemStack.EMPTY;

    /** Fin d'un tour déjà commencé : ce que la machine n'a pas encore accepté. */
    private final Map<ItemKey, Long> pending = new LinkedHashMap<>();
    /** Tours dont tout est dans la machine, et résultats sortis depuis le dernier tour complet. */
    private long loaded, got;
    /** Tours auxquels servent les ingrédients de {@code pending}. */
    private long batch = 1;
    private long quietSince = -1;
    /** Lot abandonné : finir ce que la machine tient, n'y rien mettre de plus. Redit par la commande à chaque battement. */
    private boolean closing;
    /** Durée constatée d'un tour, en ticks ; 0 tant que rien n'est sorti. */
    private double pace;
    private long lastRun = -1;
    /** Attente avant de redonner à la machine une commande qui n'a rien donné : le courant est peut-être revenu. */
    private static final int FAIL_WAIT = 2400, FAIL_WAIT_MAX = 24_000;
    /** Commande dont la carte n'a rien donné ici : ne pas la reprendre avant {@link #failedUntil}. */
    @Nullable private UUID failed;
    private long failedUntil;
    /** Échecs de suite : l'attente double à chaque fois. */
    private int failures;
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

    /** Ce que fait la machine, ou la chaîne ; vide s'il n'y en a pas. */
    public String machineId() {
        BlockEntity be = machine();
        return be == null || mode == Mode.EXIT ? "" : mode == Mode.ENTRY && !does.isEmpty() ? does : Machines.id(level, be.getBlockPos());
    }

    /** Toutes les machines dont ce Coupleur peut servir les cartes. */
    public List<String> able() {
        String id = machineId();
        return id.isEmpty() ? List.of() : mode == Mode.ENTRY && !does.isEmpty() ? List.of(id) : Machines.able(level, machine().getBlockPos(), id);
    }

    public Mode mode() {
        return mode;
    }

    public int color() {
        return color;
    }

    public String does() {
        return does;
    }

    /** Change le rôle du Coupleur ; {@code does} ne sert qu'à l'entrée d'une chaîne. */
    public void link(Mode m, int c, String what) {
        mode = m;
        color = Math.floorMod(c, COLORS);
        does = m == Mode.ENTRY ? what : "";
        probedAt = -1;
        setChanged();
        sync();
    }

    @Override
    public boolean suits(Card<ItemKey> card) {
        return !card.grid() && able().contains(card.machine()) && (mode == Mode.ALONE || paired()) && (line() || Contraptions.lets(machine(), () -> first(card), aimed)) && card.needs().keySet().stream().filter(DropItem::is).allMatch(this::holdsFluid) && slots(level.getGameTime()).stream().anyMatch(s -> !fixes.containsKey(s.key())
                || s.role() == SlotProbe.Role.INPUT || s.role() == SlotProbe.Role.RESERVED);
    }

    // --- filtre de la machine ---

    private ItemStack first(Card<ItemKey> card) {
        if (!card.equals(sought)) {
            found = Contraptions.first(level, card);
            sought = card;
        }
        return found;
    }

    /** Sans filtre, une scie ou un bassin enchaîne toutes ses recettes : le régler le temps de la commande, puis le vider. */
    private void aim(@Nullable BlockEntity m, @Nullable Card<ItemKey> card) {
        if (card == null ? aimed.isEmpty() : !Contraptions.picks(m)) {
            return;
        }
        ItemStack want = card == null || line() ? ItemStack.EMPTY : first(card);
        if (Contraptions.aim(m, want, aimed)) {
            aimed = want.copy();
            setChanged();
        } else if (card == null) {
            aimed = ItemStack.EMPTY; // un joueur y a mis autre chose : c'est le sien
            setChanged();
        }
    }

    @Override
    public void dropAll(java.util.function.Consumer<ItemStack> to) {
        aim(machine(), null);
        super.dropAll(to);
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
        BlockEntity m = machine();
        return tanks(m != null && fed() ? tool(m) : m).stream().anyMatch(h -> java.util.stream.IntStream.range(0, h.getTanks()).anyMatch(i -> h.isFluidValid(i, f)));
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

    // --- chaîne ---

    /** L'autre bout de la chaîne : même couleur, même Entrepôt. */
    private java.util.stream.Stream<CouplerBlockEntity> ends(Mode m) {
        WarehouseNet net = level instanceof ServerLevel l ? WarehouseService.get(l.getServer()).net(this) : null;
        return net == null ? java.util.stream.Stream.empty() : net.works.stream().filter(w -> w instanceof CouplerBlockEntity c && c != this && c.mode == m && c.color == color).map(w -> (CouplerBlockEntity) w);
    }

    public boolean paired() {
        return mode == Mode.ALONE || ends(mode == Mode.ENTRY ? Mode.EXIT : Mode.ENTRY).findAny().isPresent();
    }

    /** Une chaîne où chaque pièce posée finit par rendre quelque chose : réussite ou déchet. */
    private boolean line() {
        return mode == Mode.ENTRY && Machines.trait(machineId()).line();
    }

    @Override
    protected boolean more() {
        return mode != Mode.EXIT ? super.more() : ticket() != null && ends(Mode.ENTRY).anyMatch(e -> ticket().order().equals(e.order()) && e.ticket().runs() > 0);
    }

    /** Le second ingrédient et le fluide vont-ils dans l'outil, au-dessus ? */
    private boolean fed() {
        return mode == Mode.ALONE && Machines.trait(machineId()).fed();
    }

    @Nullable
    private BlockEntity tool(BlockEntity m) {
        return level.getBlockEntity(Machines.tool(m.getBlockPos()));
    }

    /** Où va cet ingrédient : la machine, ou l'outil au-dessus d'elle. */
    @Nullable
    private BlockEntity into(BlockEntity m, Card<ItemKey> card, ItemKey k) {
        return fed() && (DropItem.is(k) || !k.equals(card.inputs().get(0).key())) ? tool(m) : m;
    }

    public boolean failed(UUID order) {
        return order.equals(failed) && level != null && level.getGameTime() < failedUntil;
    }

    private void fail(UUID order) {
        failures = order.equals(failed) ? failures + 1 : 1;
        failed = order;
        failedUntil = level.getGameTime() + Math.min(FAIL_WAIT_MAX, (long) FAIL_WAIT << Math.min(8, failures - 1));
        setChanged();
    }

    /** On lui redonne cette commande tout de suite ; {@code null} : la machine a bien répondu. */
    public void retry(@Nullable UUID order) {
        if (failed != null && (order == null || order.equals(failed))) {
            failed = null;
            failures = 0;
            setChanged();
        }
    }

    @Override
    public double pace() {
        return pace;
    }

    @Override
    protected boolean committed() {
        return loaded > 0 || !pending.isEmpty();
    }

    /** Une machine sans aucune entrée est peut-être seulement occupée : la scie de Create ne dit accepter que vide. La relire vite. */
    private long probeEvery() {
        return ticket() != null && slots.stream().noneMatch(s -> s.role() == SlotProbe.Role.INPUT || s.role() == SlotProbe.Role.RESERVED) ? 5 : 100;
    }

    /** Cases de la machine, relues toutes les 5 s ou quand la machine change. */
    public List<SlotProbe.Slot> slots(long now) {
        BlockEntity m = machine();
        String id = machineId();
        if (m == null) {
            slots = List.of();
        } else if (probedAt < 0 || now - probedAt >= probeEvery() || !id.equals(machineId)) {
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

    /** Le combustible de la commande en cours : un feu surchauffé ne veut que des gâteaux de blaze. */
    @Nullable
    public ItemKey burns() {
        return ticket() != null && ticket().card().machine().endsWith(Machines.SUPERHEATED) ? ItemKey.of(com.simibubi.create.AllItems.BLAZE_CAKE.asStack()) : fuel;
    }

    private boolean heated() {
        return ticket() != null && ticket().card().machine().indexOf(Machines.HEAT) >= 0;
    }

    /** Combustible à faire apporter. */
    public long wantsFuel(long coming, long now) {
        ItemKey fuel = burns();
        if (fuel == null || ticket() == null || !heated() && slots(now).stream().noneMatch(s -> s.role() == SlotProbe.Role.FUEL)) {
            return 0;
        }
        long have = spareFuel() + coming - ticket().card().needs().getOrDefault(fuel, 0L) * Math.max(0, ticket().runs() - loaded);
        return have >= FUEL_STOCK / 2 ? 0 : room(fuel, FUEL_STOCK - Math.max(0, have));
    }

    private long spareFuel() {
        ItemKey fuel = burns();
        return fuel == null ? 0 : super.surplus().getOrDefault(fuel, 0L);
    }

    /** Les tours engagés ne sont plus dans le bac ; un peu de combustible y reste. */
    @Override
    protected Map<ItemKey, Long> surplus() {
        Ticket t = ticket();
        Map<ItemKey, Long> m = Bins.content(input);
        if (t != null) {
            long waiting = Math.max(0, t.runs() - loaded - (pending.isEmpty() ? 0 : batch));
            t.card().needs().forEach((k, n) -> m.computeIfPresent(k, (x, had) -> had - n * waiting - pending.getOrDefault(k, 0L)));
            if (burns() != null) {
                m.computeIfPresent(burns(), (k, had) -> had - FUEL_STOCK);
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
        if (mode == Mode.EXIT) {
            aim(m, null);
            because(collect(m, slots(now)) ? Cause.OUTPUT_FULL : paired() ? Cause.NONE : Cause.NO_PAIR);
            return;
        }
        if (t == null) {
            because(Cause.NONE);
            if (last != null && mode == Mode.ALONE && now < sweepUntil && pull(m, slots(now), last)) {
                sweepUntil = now + SWEEP; // la machine finit encore ce qu'on lui a donné
            }
            if (loaded <= 0) {
                aim(m, null);
            }
            return;
        }
        List<SlotProbe.Slot> all = slots(now);
        boolean out = mode == Mode.ALONE && pull(m, all, t.card());
        t = ticket();
        if (t == null || t.runs() <= 0) {
            loaded = 0;
            pending.clear();
            return;
        }
        if (failed(t.order())) {
            because(Cause.NO_OUTPUT);
            return;
        }
        aim(m, t.card());
        feed(m, all);
        boolean in = Contraptions.crafter(m) ? assemble(m, t) : push(m, all, t);
        if (out || in || !committed() || cause() == Cause.COLD) {
            quietSince = now;
        }
        if (t.card().random() && tried(m, t.card(), now)) {
            return;
        }
        if (cause() == Cause.OUTPUT_FULL || cause() == Cause.REFUSED && loaded == 0) {
            return;
        }
        because(committed() && now - quietSince >= (line() ? LINE_SILENCE : SILENCE) ? Cause.NO_OUTPUT : cause() == Cause.REFUSED && loaded > 0 ? Cause.NONE : cause());
        if (cause() == Cause.NO_OUTPUT) {
            fail(t.order());
            reclaim(m, all, t.card());
        }
    }

    /**
     * Recette au hasard : un essai qui n'a rien donné ne se voit pas. Ses ingrédients ont quitté les cases, et plus rien ne bouge :
     * il est fini. Rend vrai si la machine ne tient plus rien de ce lot.
     */
    private boolean tried(BlockEntity m, Card<ItemKey> card, long now) {
        if (loaded <= 0 || line() || now - quietSince < (mode == Mode.ENTRY ? LINE_SETTLE : SETTLE)) {
            return false;
        }
        missed(loaded - (mode == Mode.ENTRY ? 0 : waiting(m, card)));
        return ticket() == null || ticket().runs() <= 0;
    }

    /** Ces essais n'ont rien donné. */
    private void missed(long n) {
        long over = Math.min(n, loaded);
        if (over <= 0) {
            return;
        }
        loaded -= over;
        misses += over;
        quietSince = level.getGameTime();
        if (misses * ticket().card().odds() >= UNLUCKY) {
            fail(ticket().order());
        }
        finished(over);
    }

    /** Tours dont le premier ingrédient est encore, intact, dans une case de la machine. */
    private static long waiting(BlockEntity m, Card<ItemKey> card) {
        Map.Entry<ItemKey, Long> first = card.needs().entrySet().iterator().next();
        long inside = 0;
        for (Direction face : SlotProbe.faces()) {
            IItemHandler h = SlotProbe.handler(m, face);
            long here = 0;
            for (int i = 0; h != null && i < Math.min(SlotProbe.MAX_SLOTS, h.getSlots()); i++) {
                here += first.getKey().matches(h.getStackInSlot(i)) ? h.getStackInSlot(i).getCount() : 0;
            }
            inside = Math.max(inside, here);
        }
        return DropItem.is(first.getKey()) ? 0 : (inside + first.getValue() - 1) / first.getValue();
    }

    /** Bout de chaîne : tout ce qui s'y présente sort, sauf une pièce encore en travail. Rend vrai si la place manque. */
    private boolean collect(BlockEntity m, List<SlotProbe.Slot> all) {
        boolean full = false;
        for (SlotProbe.Slot s : all) {
            IItemHandler h = SlotProbe.handler(m, s.face());
            ItemStack seen = h == null || s.index() >= h.getSlots() ? ItemStack.EMPTY : h.extractItem(s.index(), 64, true);
            if (seen.isEmpty() || seen.getTagElement("SequencedAssembly") != null) {
                continue;
            }
            int n = (int) land(ItemKey.of(seen), seen.getCount(), true);
            full |= n < seen.getCount();
            ItemStack took = n <= 0 ? ItemStack.EMPTY : h.extractItem(s.index(), n, false);
            long over = took.isEmpty() ? 0 : took.getCount() - land(ItemKey.of(took), took.getCount(), false);
            if (over > 0) { // la machine a donné autre chose que ce qu'elle montrait
                net.minecraft.world.level.block.Block.popResource(level, worldPosition, took.copyWithCount((int) over));
            }
        }
        for (IFluidHandler h : tanks(m)) {
            FluidStack f = h.drain(WetBin.STACK, IFluidHandler.FluidAction.SIMULATE);
            long n = f.isEmpty() ? 0 : land(DropItem.key(f), f.getAmount(), true);
            full |= n < f.getAmount();
            if (n > 0) {
                land(DropItem.key(f), h.drain((int) n, IFluidHandler.FluidAction.EXECUTE).getAmount(), false);
            }
        }
        return full;
    }

    /**
     * Pose au bout de la chaîne ce qui en sort. Un résultat attendu appartient à la commande de l'entrée : la sortie la porte
     * aussi, le temps qu'un robot vienne le chercher ici. Rend ce qui est entré.
     */
    private long land(ItemKey k, long n, boolean simulate) {
        CouplerBlockEntity by = feeder(k);
        if (by != null && ticket() != null && !ticket().order().equals(by.order())) {
            return 0; // deux commandes par la même sortie : chacune son tour
        }
        long in = Bins.room(output, k, n, Map.of());
        if (!simulate && in > 0) {
            if (by != null && ticket() == null) {
                assign(by.order(), by.ticket().card(), 0);
            }
            Bins.put(output, k, in);
            if (by != null) {
                by.arrived(k, in);
            } else {
                ends(Mode.ENTRY).forEach(e -> e.passed(in));
            }
            setChanged();
        }
        return in;
    }

    /** Autre chose que le résultat est sorti de la chaîne : elle avance, et pour un assemblage c'est un raté. */
    private void passed(long n) {
        quietSince = level.getGameTime();
        if (ticket() != null && line() && ticket().card().random()) {
            missed(n);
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
            // sur un dépôt, un sous-produit resté à la place des ingrédients bloquerait tout
            boolean result = card.gives().containsKey(k) || Contraptions.stand(m) && seen.getTagElement("SequencedAssembly") == null;
            if (s.role() != SlotProbe.Role.OUTPUT && (!result || card.needs().containsKey(k))) {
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
        misses = 0;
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
            retry(null);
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
        if (mode == Mode.EXIT) {
            return stack.copyWithCount((int) (stack.getCount() - land(k, stack.getCount(), simulate)));
        }
        CouplerBlockEntity by = feeder(k);
        long n = stack.getCount(), there = by == null ? 0 : Bins.room(by.output, k, n, Map.of()), here = by == this ? 0 : Bins.room(output, k, n - there, Map.of());
        if (!simulate && there + here > 0) {
            Bins.put(output, k, here);
            if (by != null) {
                Bins.put(by.output, k, there);
                by.arrived(k, there + here);
            }
            setChanged();
        }
        return there + here >= n ? ItemStack.EMPTY : stack.copyWithCount((int) (n - there - here));
    }

    /** Un résultat de ce Coupleur est sorti par un autre. */
    private void arrived(ItemKey k, long n) {
        quietSince = level.getGameTime();
        count(ticket().card(), k, n);
    }

    @Nullable
    private CouplerBlockEntity feeder(ItemKey k) {
        if (mode == Mode.EXIT) {
            return ends(Mode.ENTRY).filter(c -> c.expects(k)).findFirst().orElse(null);
        }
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
        if (mode != Mode.ALONE) {
            return; // ce qui roule sur une chaîne finit par en sortir
        }
        for (Map.Entry<ItemKey, Long> e : card.needs().entrySet()) {
            long left = Bins.room(input, e.getKey(), e.getValue() * loaded, Map.of());
            if (DropItem.is(e.getKey())) {
                Bins.put(input, e.getKey(), drain(into(m, card, e.getKey()), e.getKey(), left));
                continue;
            }
            BlockEntity in = into(m, card, e.getKey());
            if (in != null && in != m) {
                IItemHandler h = SlotProbe.handler(in, null);
                for (int i = 0; h != null && i < h.getSlots() && left > 0; i++) {
                    if (e.getKey().matches(h.extractItem(i, (int) left, true))) {
                        int n = h.extractItem(i, (int) left, false).getCount();
                        Bins.put(input, e.getKey(), n);
                        left -= n;
                    }
                }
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
        ItemKey fuel = burns();
        if (heated()) {
            if (fuel != null && spareFuel() > 0 && Contraptions.stoke(level, m.getBlockPos(), fuel.stack(1))) {
                Bins.take(input, fuel, 1);
            }
            return;
        }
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

    /** Assembleurs mécaniques : une grille à la fois, chaque objet dans sa case. */
    private boolean assemble(BlockEntity m, Ticket t) {
        if (loaded > 0) {
            Contraptions.start(m); // arrêtés faute de rotation, ils repartent quand elle revient
            return false;
        }
        if (closing || Lots.possible(Bins.content(input), t.card().needs()) <= 0) {
            return false;
        }
        if (!Contraptions.lay(level, m, t.card(), false)) {
            because(Cause.REFUSED);
            return false;
        }
        because(Cause.NONE);
        t.card().needs().forEach((k, n) -> Bins.take(input, k, n));
        loaded = 1;
        setChanged();
        return true;
    }

    /** Engage des tours entiers : jamais un seul ingrédient d'une recette qui en demande deux. */
    private boolean push(BlockEntity m, List<SlotProbe.Slot> all, Ticket t) {
        boolean moved = settlePending(m, all);
        if (heated() && !Contraptions.hot(level, m.getBlockPos(), t.card().machine())) {
            because(Cause.COLD);
            return moved;
        }
        if (cause() == Cause.COLD) {
            because(Cause.NONE);
        }
        long ahead = mode == Mode.ENTRY ? LINE_AHEAD : t.card().random() ? TRIES_AHEAD : AHEAD;
        while (!closing && pending.isEmpty() && loaded < Math.min(ahead, t.runs()) && Lots.possible(Bins.content(input), t.card().needs()) > 0) {
            // un dépôt ne se remplit qu'une fois vide : tout le lot d'un coup, sinon il travaillerait objet par objet
            long n = loaded == 0 && mode == Mode.ALONE && Contraptions.stand(m) ? Math.min(Math.min(ahead, t.runs()), Lots.possible(Bins.content(input), t.card().needs())) : 1;
            while (n > 1 && !takes(m, all, t.card(), n)) {
                n /= 2;
            }
            if (!takes(m, all, t.card(), n)) {
                if (loaded == 0) {
                    because(Cause.REFUSED);
                }
                return moved;
            }
            because(Cause.NONE);
            batch = n;
            t.card().needs().forEach((k, each) -> pending.put(k, each * batch));
            moved |= settlePending(m, all);
        }
        return moved;
    }

    /** La machine a-t-elle la place pour les ingrédients de {@code runs} tours ? */
    private boolean takes(BlockEntity m, List<SlotProbe.Slot> all, Card<ItemKey> card, long runs) {
        return card.needs().entrySet().stream().allMatch(e -> give(m, all, card, e.getKey(), e.getValue() * runs, true) >= e.getValue() * runs);
    }

    private boolean settlePending(BlockEntity m, List<SlotProbe.Slot> all) {
        if (pending.isEmpty()) {
            return false;
        }
        boolean moved = false;
        for (Map.Entry<ItemKey, Long> e : Map.copyOf(pending).entrySet()) {
            long n = give(m, all, ticket().card(), e.getKey(), Math.min(e.getValue(), Bins.count(input, e.getKey())), false);
            if (n > 0) {
                Bins.take(input, e.getKey(), n);
                pending.computeIfPresent(e.getKey(), (k, had) -> had == n ? null : had - n);
                moved = true;
            }
        }
        if (pending.isEmpty()) {
            loaded += batch;
        }
        setChanged();
        return moved;
    }

    /** Donne un ingrédient à la machine, ou à l'outil qui l'attend ; rend ce qui est entré. */
    private long give(BlockEntity m, List<SlotProbe.Slot> all, Card<ItemKey> card, ItemKey k, long n, boolean simulate) {
        BlockEntity to = into(m, card, k);
        if (to == null || to == m || DropItem.is(k)) {
            return to == null ? 0 : insert(to, all, k, n, SlotProbe.Role.INPUT, simulate);
        }
        IItemHandler h = SlotProbe.handler(to, null);
        return h == null ? 0 : n - net.minecraftforge.items.ItemHandlerHelper.insertItem(h, k.stack(n), simulate).getCount();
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
            if (ticket() != null && level != null) {
                last = ticket().card();
                sweepUntil = level.getGameTime() + SWEEP;
            }
            misses = 0;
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
        tag.putLong("Batch", batch);
        tag.putDouble("Pace", pace);
        saveClient(tag);
        ListTag p = new ListTag();
        pending.forEach((k, n) -> p.add(k.save(n)));
        tag.put("Pending", p);
        tag.put("Fuel", fuel == null ? new CompoundTag() : fuel.save(1));
        CompoundTag f = new CompoundTag();
        fixes.forEach((k, r) -> f.putString(k, r.name()));
        tag.put("Fixes", f);
        tag.put("Aimed", aimed.save(new CompoundTag()));
        if (failed != null) {
            tag.putUUID("Failed", failed);
            tag.putLong("FailedUntil", failedUntil);
            tag.putInt("Failures", failures);
        }
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        super.loadContent(tag);
        try {
            mode = tag.contains("Mode") ? Mode.valueOf(tag.getString("Mode")) : Mode.ALONE;
        } catch (IllegalArgumentException e) {
            mode = Mode.ALONE;
        }
        color = Math.floorMod(tag.getInt("Color"), COLORS);
        does = tag.getString("Does");
        if (!tag.contains("Fixes")) {
            return;
        }
        loaded = tag.getLong("Loaded");
        got = tag.getLong("Got");
        batch = Math.max(1, tag.getLong("Batch"));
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
        aimed = ItemStack.of(tag.getCompound("Aimed"));
        failed = tag.hasUUID("Failed") ? tag.getUUID("Failed") : null;
        failedUntil = tag.getLong("FailedUntil");
        failures = tag.getInt("Failures");
    }

    @Override
    protected void saveClient(CompoundTag tag) {
        super.saveClient(tag);
        tag.putString("Mode", mode.name());
        tag.putInt("Color", color);
        tag.putString("Does", does);
    }
}
