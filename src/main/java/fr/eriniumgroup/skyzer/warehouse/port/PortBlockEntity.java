package fr.eriniumgroup.skyzer.warehouse.port;

import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.auto.AbstractAutoTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WetBin;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Neuf cases entre un inventaire collé et les Porteurs. L'Importeur y tire ce qu'il trouve, un Porteur vient le ranger ;
 * l'Exporteur y reçoit ce qu'un Porteur apporte, et le pousse.
 */
public final class PortBlockEntity extends WarehouseBlockEntity {

    public static final int SLOTS = 9;
    public static final long MAX_KEEP = 1_000_000_000L;
    /** Objets déplacés par passage, et cases de l'inventaire collé regardées : un très grand inventaire se lit en plusieurs fois. */
    private static final int MOVE = 64, SCAN = 128;
    /** Un Porteur ne se déplace pas pour quelques objets : il attend un lot, ou ce temps en ticks. */
    private static final int BATCH = 16, PATIENCE = 100;
    /** Millièmes de seau déplacés par passage. */
    private static final int DRAW = 4000;

    private final WetBin buffer = new WetBin(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Un exemplaire par case : l'objet choisi, jamais une vraie pile. */
    private final ItemStackHandler filter = new ItemStackHandler(SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            how[slot] = "";
            setChanged();
        }
    };
    /** Comment chaque case reconnaît un objet : vide, le même exactement ; « = », sans ses détails ; « #groupe » ; « @mod ». */
    private final String[] how = new String[SLOTS];
    private static final int MAX_HOW = 128;
    private long keep;
    /** Quantité à ne pas dépasser, dans l'inventaire collé pour l'Exporteur, dans l'Entrepôt pour l'Importeur ; 0 : pas de limite. */
    private long upTo;
    /** « Tout sauf » les objets choisis, et « peu importe l'usure ». */
    private boolean except, anyWear;
    /** Ce que l'Entrepôt a déjà de chaque objet, Porteurs compris ; connu au premier passage. */
    private java.util.function.ToLongFunction<ItemKey> held = k -> 0;
    private PortMode mode = PortMode.ALWAYS;
    private PortState state = PortState.OK;
    private int cursor;
    /** Depuis quand le tampon attend un Porteur, et dernier service de l'Exporteur. */
    private long waitingSince = -1, servedAt;
    private LazyOptional<IItemHandler> intake = LazyOptional.empty();

    public PortBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.PORT_BE.get(), pos, state);
        java.util.Arrays.fill(how, "");
    }

    public boolean exporter() {
        return getBlockState().getBlock() instanceof PortBlock b && b.exporter();
    }

    public ItemStackHandler buffer() {
        return buffer;
    }

    public ItemStackHandler filter() {
        return filter;
    }

    public long keep() {
        return keep;
    }

    public void setKeep(long n) {
        keep = Math.max(0, Math.min(MAX_KEEP, n));
        setChanged();
    }

    public long upTo() {
        return upTo;
    }

    public void setUpTo(long n) {
        upTo = Math.max(0, Math.min(MAX_KEEP, n));
        setChanged();
    }

    public boolean except() {
        return except;
    }

    public void setExcept(boolean on) {
        except = on;
        setChanged();
    }

    public boolean anyWear() {
        return anyWear;
    }

    public void setAnyWear(boolean on) {
        anyWear = on;
        setChanged();
    }

    public PortMode mode() {
        return mode;
    }

    public void setMode(PortMode m) {
        mode = m;
        setChanged();
    }

    /** Aucun rack n'a de place pour ce qui attend ici. */
    public void full() {
        state = PortState.FULL;
    }

    public PortState state() {
        return state;
    }

    // --- filtre ---

    public String how(int slot) {
        return how[slot];
    }

    /** Refusé s'il ne reconnaîtrait pas l'objet de sa propre case. */
    public void setHow(int slot, String h) {
        if (slot >= 0 && slot < SLOTS && valid(h) && !filter.getStackInSlot(slot).isEmpty() && matches(h, filter.getStackInSlot(slot), filter.getStackInSlot(slot))) {
            how[slot] = h;
            setChanged();
        }
    }

    private static boolean valid(String h) {
        return h.isEmpty() || h.equals("=") || h.length() <= MAX_HOW && (h.charAt(0) == '@' || h.charAt(0) == '#' && ResourceLocation.tryParse(h.substring(1)) != null);
    }

    private boolean matches(String h, ItemStack wanted, ItemStack s) {
        return h.isEmpty() ? same(wanted, s) : switch (h.charAt(0)) {
            case '#' -> s.is(TagKey.create(Registries.ITEM, new ResourceLocation(h.substring(1))));
            case '@' -> ForgeRegistries.ITEMS.getKey(s.getItem()).getNamespace().equals(h.substring(1));
            default -> s.is(wanted.getItem());
        };
    }

    /** Une case au moins vaut pour plusieurs objets : le port regarde alors tout le stock. */
    private boolean loose() {
        return except || anyWear || java.util.Arrays.stream(how).anyMatch(h -> !h.isEmpty());
    }

    /** Tout ce qui se règle sur ce port, sans ce qu'il contient. */
    public CompoundTag settings() {
        CompoundTag tag = new CompoundTag();
        tag.put("Filter", filter.serializeNBT());
        ListTag l = new ListTag();
        for (String h : how) {
            l.add(StringTag.valueOf(h));
        }
        tag.put("How", l);
        tag.putLong("Keep", keep);
        tag.putLong("UpTo", upTo);
        tag.putBoolean("Except", except);
        tag.putBoolean("AnyWear", anyWear);
        tag.putByte("Mode", (byte) mode.ordinal());
        return tag;
    }

    public void applySettings(CompoundTag tag) {
        ItemStackHandler read = new ItemStackHandler(SLOTS);
        read.deserializeNBT(tag.getCompound("Filter"));
        ListTag l = tag.getList("How", Tag.TAG_STRING);
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = i < read.getSlots() ? read.getStackInSlot(i) : ItemStack.EMPTY;
            filter.setStackInSlot(i, s.isEmpty() ? s : s.copyWithCount(1));
            how[i] = valid(l.getString(i)) ? l.getString(i) : "";
        }
        keep = Math.max(0, Math.min(MAX_KEEP, tag.getLong("Keep")));
        upTo = Math.max(0, Math.min(MAX_KEEP, tag.getLong("UpTo")));
        except = tag.getBoolean("Except");
        anyWear = tag.getBoolean("AnyWear");
        mode = PortMode.at(tag.getByte("Mode"));
        setChanged();
    }

    /** Types choisis ; pour l'Importeur, aucun choix veut dire tout. Un seau plein devant un réservoir désigne son fluide. */
    public Set<ItemKey> chosen() {
        Set<ItemKey> out = new java.util.LinkedHashSet<>();
        IFluidHandler tank = tank();
        for (ItemKey k : Bins.content(filter).keySet()) {
            ItemKey drop = tank == null ? null : drop(k);
            out.add(drop == null ? k : drop);
        }
        return out;
    }

    @Nullable
    private static ItemKey drop(ItemKey bucket) {
        return bucket.stack(1).getItem() instanceof BucketItem ? FluidUtil.getFluidContained(bucket.stack(1)).map(DropItem::key).orElse(null) : null;
    }

    private boolean filtered(ItemStack s) {
        for (int i = 0; i < SLOTS; i++) {
            if (!filter.getStackInSlot(i).isEmpty() && matches(how[i], filter.getStackInSlot(i), s)) {
                return true;
            }
        }
        return false;
    }

    /** Le même objet, sans regarder l'usure si c'est réglé ainsi. */
    private boolean same(ItemStack a, ItemStack b) {
        return anyWear && a.isDamageableItem() && a.is(b.getItem()) ? ItemStack.isSameItemSameTags(unworn(a), unworn(b)) : ItemStack.isSameItemSameTags(a, b);
    }

    private static ItemStack unworn(ItemStack s) {
        ItemStack c = s.copy();
        c.setDamageValue(0);
        if (c.getTag() != null) {
            c.removeTagKey(ItemStack.TAG_DAMAGE); // le dernier tag parti, la pile redevient sans tag
        }
        return c;
    }

    /** Vrai si le réglage laisse passer cet objet. */
    private boolean passes(ItemKey k, Set<ItemKey> chosen) {
        return (chosen.contains(k) || !DropItem.is(k) && filtered(k.stack(1))) != except;
    }

    /** Combien il y en a là-dedans, toutes usures confondues si c'est réglé ainsi. */
    private long count(Map<ItemKey, Long> in, ItemKey k) {
        return !anyWear || !k.stack(1).isDamageableItem() ? in.getOrDefault(k, 0L)
                : in.entrySet().stream().filter(e -> same(e.getKey().stack(1), k.stack(1))).mapToLong(Map.Entry::getValue).sum();
    }

    /** Ce que l'inventaire collé a déjà de cet objet. */
    private long there(@Nullable IItemHandler h, ItemKey k) {
        long n = 0;
        if (DropItem.is(k)) {
            IFluidHandler tank = tank();
            for (int i = 0; tank != null && i < tank.getTanks(); i++) {
                n += !tank.getFluidInTank(i).isEmpty() && DropItem.key(tank.getFluidInTank(i)).equals(k) ? tank.getFluidInTank(i).getAmount() : 0;
            }
            return n;
        }
        ItemStack one = k.stack(1);
        for (int i = 0; h != null && i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            n += !s.isEmpty() && same(s, one) ? s.getCount() : 0;
        }
        return n;
    }

    /** Les quantités réglées se comptent en objets, ou en seaux pour un fluide. */
    private static long scaled(ItemKey k, long n) {
        return DropItem.is(k) ? n * FluidType.BUCKET_VOLUME : n;
    }

    public long keep(ItemKey k) {
        return scaled(k, keep);
    }

    /** Ce que l'Importeur peut encore faire entrer. */
    private long wants(ItemKey k) {
        return upTo == 0 ? Long.MAX_VALUE : Math.max(0, scaled(k, upTo) - held.applyAsLong(k) - count(Bins.content(buffer), k));
    }

    /** Un rack plein ne se range pas dans un rack : il reste où il est. */
    private boolean pulls(ItemStack s) {
        return !s.isEmpty() && !ShelfItem.hasContent(s) && (except ? !filtered(s) : filtered(s) || chosen().isEmpty());
    }

    /** Ajoute un objet au filtre, dans la première case libre ; faux s'il y est déjà ou s'il n'y a plus de place. */
    public boolean choose(ItemStack s) {
        if (s.isEmpty() || filtered(s)) {
            return false;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (filter.getStackInSlot(i).isEmpty()) {
                filter.setStackInSlot(i, s.copyWithCount(1));
                return true;
            }
        }
        return false;
    }

    // --- inventaire collé ---

    public Direction to() {
        return getBlockState().getValue(PortBlock.TO);
    }

    @Nullable
    private BlockEntity neighbour() {
        BlockPos at = worldPosition.relative(to());
        // l'autre moitié d'un grand coffre peut être dans le chunk d'à côté : la lire le chargerait
        return level == null || !level.isAreaLoaded(at, 1) ? null : level.getBlockEntity(at);
    }

    /** L'inventaire d'un autre joueur, ou de l'autre côté d'une limite de Domaine, n'est ni lu ni rempli. */
    private boolean foreign(BlockEntity be) {
        return TerrainGuard.crosses(level, worldPosition, be.getBlockPos()) || TerrainGuard.crosses(level, be.getBlockPos(), worldPosition)
                || be instanceof OwnedBlockEntity o && o.owner() != null && !Objects.equals(o.owner(), owner()) && !(owner() != null && CrewIndex.sameCrew(o.owner(), owner()));
    }

    /** Vrai si ce port a le droit de se servir du bloc collé. */
    public boolean allowed() {
        BlockEntity be = neighbour();
        return be != null && !foreign(be);
    }

    /** Les deux moitiés d'un grand coffre sont le même inventaire. */
    private static BlockPos root(BlockEntity be) {
        BlockState s = be.getBlockState();
        return s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) == ChestType.LEFT ? be.getBlockPos().relative(ChestBlock.getConnectedDirection(s)) : be.getBlockPos();
    }

    /** Un Importeur du même Entrepôt reprendrait aussitôt cet objet ici. */
    private boolean loops(WarehouseNet net, BlockEntity target, ItemKey key) {
        return net.ports.stream().anyMatch(p -> !p.exporter() && p.pulls(key.stack(1)) && p.neighbour() != null && root(p.neighbour()).equals(root(target)));
    }

    /** La redstone se lit jusqu'à deux blocs : au bord d'un chunk voisin déchargé, le port attend plutôt que de le charger. */
    private boolean runs() {
        return mode == PortMode.ALWAYS || level != null && level.isAreaLoaded(worldPosition, 2) && mode.runs(level.hasNeighborSignal(worldPosition));
    }

    @Nullable
    private IItemHandler inventory() {
        BlockEntity be = neighbour();
        if (be instanceof AbstractTerminalBlockEntity t && !(t instanceof AbstractAutoTerminalBlockEntity)) {
            // un terminal simple n'ouvre ses cases à aucune machine : seul un port du même propriétaire vide ses achats ou remplit ses envois
            return t.isPublic() || t.kind() != (exporter() ? TerminalKind.SHIPPING : TerminalKind.ORDER) ? null : t.buffer();
        }
        if (be instanceof StallBlockEntity stall) {
            // l'Étal ne range rien lui-même : l'Exporteur remplit le stockage où il vend, jamais un bloc de l'Entrepôt
            return !exporter() || level.getBlockEntity(stall.getBlockPos().relative(stall.linkFace())) instanceof WarehouseBlockEntity ? null : stall.linkedHandler().orElse(null);
        }
        return be == null || be instanceof WarehouseBlockEntity ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, to().getOpposite()).resolve().orElse(null);
    }

    /** Le réservoir collé, s'il y en a un. */
    @Nullable
    private IFluidHandler tank() {
        BlockEntity be = neighbour();
        return be == null || be instanceof WarehouseBlockEntity ? null : be.getCapability(ForgeCapabilities.FLUID_HANDLER, to().getOpposite()).resolve().orElse(null);
    }

    private PortState check(WarehouseNet net, @Nullable IItemHandler h) {
        BlockEntity be = neighbour();
        return h == null && tank() == null ? PortState.NO_INVENTORY : foreign(be) ? PortState.FOREIGN : !runs() ? PortState.PAUSED
                : exporter() && !except && chosen().isEmpty() ? PortState.NO_FILTER : exporter() && !loose() && chosen().stream().allMatch(k -> loops(net, be, k)) ? PortState.LOOP : PortState.OK;
    }

    /** Un passage : tirer de l'inventaire, ou y pousser. */
    public void work(WarehouseNet net, java.util.function.ToLongFunction<ItemKey> aboard) {
        held = k -> count(net.stock(), k) + aboard.applyAsLong(k);
        repay();
        IItemHandler h = inventory();
        state = check(net, h);
        // en pause, l'Exporteur ne demande plus rien, mais ce qui lui est déjà livré part : sinon une Vigie, dont le signal
        // s'éteint dès que le surplus quitte les racks, le laisserait bloqué ici
        if (state != PortState.OK && !(exporter() && state == PortState.PAUSED)) {
            return;
        }
        if (exporter()) {
            boolean held = h != null && push(net, h), full = pour(tank());
            if ((held || full) && state == PortState.OK) {
                state = PortState.BLOCKED;
            }
        } else {
            if (h != null) {
                pull(h);
            }
            draw(net, tank());
            repay();
        }
    }

    /** Aspire les fluides choisis, seulement s'il existe une Cuve pour les recevoir. */
    private void draw(WarehouseNet net, @Nullable IFluidHandler h) {
        Set<ItemKey> chosen = h == null ? Set.of() : chosen();
        for (int i = 0; h != null && i < Math.min(SLOTS, h.getTanks()); i++) {
            FluidStack in = h.getFluidInTank(i);
            ItemKey k = in.isEmpty() ? null : DropItem.key(in);
            long n = k == null || !(!except && chosen.isEmpty()) && !passes(k, chosen) || net.racks.stream().noneMatch(r -> r.room(k, 1) > 0) ? 0 : Bins.room(buffer, k, Math.min(Math.min(DRAW, wants(k)), in.getAmount()), Map.of());
            if (n > 0) {
                FluidStack out = h.drain(DropItem.fluid(k, n), IFluidHandler.FluidAction.EXECUTE);
                if (!out.isEmpty()) {
                    Bins.put(buffer, DropItem.key(out), out.getAmount());
                }
            }
        }
    }

    /** Verse les fluides choisis dans le réservoir ; vrai si rien n'y entre plus. */
    private boolean pour(@Nullable IFluidHandler h) {
        boolean held = false, moved = false;
        Set<ItemKey> chosen = h == null ? Set.of() : chosen();
        for (ItemKey k : h == null ? Set.<ItemKey>of() : Bins.content(buffer).keySet()) {
            long have = DropItem.is(k) && passes(k, chosen) ? Math.min(Math.min(DRAW, more(null, k)), Bins.count(buffer, k)) : 0;
            int in = have == 0 ? 0 : h.fill(DropItem.fluid(k, have), IFluidHandler.FluidAction.EXECUTE);
            Bins.take(buffer, k, in);
            held |= have > 0 && in == 0;
            moved |= in > 0;
        }
        return held && !moved;
    }

    /** Ce que l'Exporteur peut encore mettre dans l'inventaire collé. */
    private long more(@Nullable IItemHandler h, ItemKey k) {
        return upTo == 0 ? Long.MAX_VALUE : Math.max(0, scaled(k, upTo) - there(h, k));
    }

    /** Ce qui repasse par le tampon paie aussi la dette, sans attendre un robot. */
    private void repay() {
        debts().forEach((k, n) -> settle(k, Bins.take(buffer, k, n)));
    }

    private void pull(IItemHandler h) {
        int slots = h.getSlots(), left = MOVE;
        for (int i = 0; i < Math.min(SCAN, slots) && left > 0; i++) {
            cursor = (cursor + 1) % slots;
            ItemStack s = h.getStackInSlot(cursor);
            if (!pulls(s)) {
                continue;
            }
            int n = (int) Bins.room(buffer, ItemKey.of(s), Math.min(Math.min(left, wants(ItemKey.of(s))), s.getCount()), Map.of());
            ItemStack out = n <= 0 ? ItemStack.EMPTY : h.extractItem(cursor, n, false);
            if (!out.isEmpty()) {
                left -= out.getCount();
                ItemKey key = ItemKey.of(out);
                long over = Bins.put(buffer, key, out.getCount());
                if (over > 0) { // un inventaire a donné autre chose que ce qu'il montrait
                    Block.popResource(level, worldPosition, key.stack(over));
                }
            }
        }
    }

    /** Vrai si rien n'entre plus. */
    private boolean push(WarehouseNet net, IItemHandler h) {
        BlockEntity target = neighbour();
        int left = MOVE;
        boolean held = false, moved = false;
        Set<ItemKey> chosen = chosen();
        for (int i = 0; i < SLOTS && left > 0; i++) {
            ItemStack s = buffer.getStackInSlot(i);
            if (s.isEmpty() || DropItem.is(ItemKey.of(s)) || !passes(ItemKey.of(s), chosen) || loops(net, target, ItemKey.of(s))) {
                continue;
            }
            int n = (int) Math.min(Math.min(left, s.getCount()), more(h, ItemKey.of(s)));
            if (n == 0) {
                continue;
            }
            ItemStack rest = ItemHandlerHelper.insertItem(h, s.copyWithCount(n), false);
            int gone = n - rest.getCount();
            held |= gone == 0;
            moved |= gone > 0;
            left -= gone;
            if (gone > 0) {
                buffer.setStackInSlot(i, s.copyWithCount(s.getCount() - gone));
            }
        }
        return held && !moved;
    }

    /**
     * Ce qu'un Porteur doit apporter : de quoi remplir l'inventaire collé, plus une pile d'avance.
     *
     * @param free stock disponible de chaque objet, sans ce qui est promis ailleurs
     */
    public Map<ItemKey, Long> wanted(WarehouseNet net, Map<ItemKey, Long> coming, java.util.function.ToLongFunction<ItemKey> free, long now) {
        Map<ItemKey, Long> out = new LinkedHashMap<>();
        IItemHandler h = exporter() ? inventory() : null;
        if (check(net, h) != PortState.OK) {
            return out;
        }
        Set<ItemKey> chosen = targets(net, h);
        Map<ItemKey, Long> promised = new LinkedHashMap<>(coming), here = Bins.content(buffer);
        for (ItemKey k : chosen) {
            boolean wet = DropItem.is(k);
            long pile = wet ? DropItem.PILE : k.maxStack(), cap = wet ? WetBin.STACK : Math.max(1, SLOTS / chosen.size()) * pile;
            long have = Bins.count(buffer, k) + coming.getOrDefault(k, 0L);
            long takes = wet ? tank().fill(DropItem.fluid(k, cap), IFluidHandler.FluidAction.SIMULATE) : h == null ? 0 : accepts(h, k, cap);
            long n = Math.min(Math.min(cap, takes + pile) - have, free.applyAsLong(k) - keep(k));
            if (loose() && takes == 0) {
                n = 0; // plusieurs objets possibles : inutile de garder d'avance ce qui n'entre pas ici
            }
            if (upTo > 0) {
                n = Math.min(n, scaled(k, upTo) - there(h, k) - count(here, k) - count(promised, k));
            }
            n = n <= 0 || loops(net, neighbour(), k) ? 0 : Bins.room(buffer, k, n, promised);
            if (n >= (wet ? FluidType.BUCKET_VOLUME : Math.min(BATCH, k.maxStack())) || n > 0 && have == 0 && now - servedAt >= PATIENCE) {
                out.put(k, n);
                promised.merge(k, n, Long::sum);
            }
        }
        return out;
    }

    /** Objets à apporter : ceux qu'on a choisis, ou neuf à la fois parmi tout ce que le réglage laisse passer. */
    private Set<ItemKey> targets(WarehouseNet net, @Nullable IItemHandler h) {
        Set<ItemKey> chosen = chosen();
        if (!loose()) {
            return chosen;
        }
        boolean tank = tank() != null;
        java.util.List<ItemKey> all = net.stock().keySet().stream().filter(k -> (DropItem.is(k) ? tank : h != null) && passes(k, chosen) && !ShelfItem.hasContent(k.stack(1))).toList();
        Set<ItemKey> out = new java.util.LinkedHashSet<>();
        for (int i = 0; i < Math.min(SLOTS, all.size()); i++) {
            out.add(all.get((int) Math.floorMod((long) cursor + i, (long) all.size())));
        }
        cursor = all.isEmpty() ? 0 : (cursor + SLOTS) % all.size();
        return out;
    }

    public void served(long now) {
        servedAt = now;
    }

    private static long accepts(IItemHandler h, ItemKey key, long limit) {
        long n = 0;
        for (int i = 0; i < Math.min(SCAN, h.getSlots()) && n < limit; i++) {
            ItemStack s = key.stack(key.maxStack());
            n += s.getCount() - h.insertItem(i, s, true).getCount();
        }
        return Math.min(n, limit);
    }

    // --- dépôt : ce qu'un Porteur vient chercher ---

    /** L'Importeur donne tout ; l'Exporteur rend ce qui n'est plus dans son filtre. */
    @Override
    public Map<ItemKey, Long> deposited() {
        Map<ItemKey, Long> m = Bins.content(buffer);
        if (exporter()) {
            Set<ItemKey> chosen = chosen();
            m.keySet().removeIf(k -> passes(k, chosen));
        }
        if (m.isEmpty()) {
            waitingSince = -1;
        }
        return m;
    }

    @Override
    public boolean settled(long now) {
        if (waitingSince < 0) {
            waitingSince = now;
        }
        int used = Bins.content(buffer).entrySet().stream().anyMatch(x -> DropItem.is(x.getKey()) && x.getValue() >= WetBin.STACK / 2) ? SLOTS : 0;
        for (int i = 0; i < SLOTS; i++) {
            used += buffer.getStackInSlot(i).isEmpty() ? 0 : 1;
        }
        if (used < SLOTS / 2 && now - waitingSince < PATIENCE) {
            return false;
        }
        return true;
    }

    /** Un Porteur vient de se charger de ce lot : le suivant aura de nouveau le temps de se former. */
    public void collected() {
        waitingSince = -1;
    }

    @Override
    public long takeable(ItemKey key) {
        return Math.max(0, Bins.count(buffer, key) - owed(key));
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return exporter() ? Bins.room(buffer, key, wanted, Map.of()) : 0;
    }

    @Override
    public long move(ItemKey key, long delta) {
        return delta > 0 ? Bins.put(buffer, key, delta) : -delta - Bins.take(buffer, key, -delta);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        return delta > 0 ? delta - Bins.take(buffer, key, delta) : Bins.put(buffer, key, -delta);
    }

    void dropAll(Consumer<ItemStack> to) {
        for (int i = 0; i < SLOTS; i++) {
            if (!buffer.getStackInSlot(i).isEmpty()) {
                to.accept(buffer.getStackInSlot(i));
                buffer.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    // --- tuyaux, entonnoirs et tapis poussent dans l'Importeur ---

    private final class Intake implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @NotNull
        @Override
        public ItemStack getStackInSlot(int slot) {
            return buffer.getStackInSlot(slot);
        }

        @NotNull
        @Override
        public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            long n = pulls(stack) && runs() ? Math.min(stack.getCount(), wants(ItemKey.of(stack))) : 0;
            if (n <= 0) {
                return stack;
            }
            ItemStack rest = buffer.insertItem(slot, stack.copyWithCount((int) n), simulate);
            return n == stack.getCount() ? rest : stack.copyWithCount(stack.getCount() - (int) n + rest.getCount());
        }

        @NotNull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return buffer.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return pulls(stack);
        }
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && !isRemoved() && !exporter()) {
            if (!intake.isPresent()) {
                Intake i = new Intake();
                intake = LazyOptional.of(() -> i);
            }
            return intake.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        intake.invalidate();
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("Buffer", buffer.serializeNBT());
        tag.merge(settings());
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (!tag.contains("Buffer")) {
            return;
        }
        buffer.deserializeNBT(tag.getCompound("Buffer"));
        applySettings(tag);
    }

    /** Le client voit le contenu dans le menu ouvert, pas ici. */
    @Override
    protected void saveClient(CompoundTag tag) {}
}
