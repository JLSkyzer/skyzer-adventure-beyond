package fr.eriniumgroup.skyzer.messenger.terminal;

import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.TerminalBuffer;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.TerminalRef;
import fr.eriniumgroup.skyzer.messenger.TerminalCaps;
import fr.eriniumgroup.skyzer.messenger.upgrade.MessengerUpgrades;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.journal.StoreLog;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import java.util.UUID;

/**
 * Terminal de Messager : identifiant stable (créé à la première pose, gardé dans le NBT de l'objet démonté puis reposé),
 * tampon de 18 cases, inscription auprès de {@link MessengerService}. Sans propriétaire, le terminal est <b>public</b>
 * (posé par le spawn ou par le staff) : pas de tampon, la livraison va au Relais postal de l'acheteur.
 */
public abstract class AbstractTerminalBlockEntity extends OwnedBlockEntity implements TerminalBuffer {

    public static final int BUFFER_SLOTS = 18;
    public static final int UPGRADE_SLOTS = 4;

    private UUID terminalId;
    private boolean publicFlag;
    private boolean allowComputer;
    private boolean shared;
    /** Mouvements avec les Messagers déjà faits par ce tampon, enregistrés avec lui. */
    private final StoreLog<ItemKey> log = new StoreLog<>();
    private final ItemStackHandler buffer;

    private ItemStackHandler newBuffer(int size) {
        return new ItemStackHandler(size) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return acceptsFromPlayer(stack);
        }
        };
    }

    private final ItemStackHandler upgrades = new ItemStackHandler(UPGRADE_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            pushCaps();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return MessengerUpgrades.effectOf(stack).isPresent();
        }
    };

    protected AbstractTerminalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        this(type, pos, state, BUFFER_SLOTS);
    }

    protected AbstractTerminalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int bufferSlots) {
        super(type, pos, state);
        this.buffer = newBuffer(bufferSlots);
    }

    public abstract TerminalKind kind();

    /** Ce que le joueur peut déposer lui-même dans le tampon (la livraison d'un Messager ne passe pas par ce filtre). */
    protected abstract boolean acceptsFromPlayer(ItemStack stack);

    @Override
    public UUID terminalId() {
        if (terminalId == null) {
            terminalId = UUID.randomUUID();
            setChanged();
        }
        return terminalId;
    }

    public ItemStackHandler buffer() {
        return buffer;
    }

    /** Le propriétaire a-t-il ouvert ce terminal aux ordinateurs (OC2R) ? Non par défaut. */
    public boolean allowComputer() {
        return allowComputer;
    }

    public void setAllowComputer(boolean allow) {
        if (allowComputer != allow) {
            allowComputer = allow;
            setChanged();
        }
    }

    /** Ouvert aux membres de l'Équipage du propriétaire ? Non par défaut. */
    public boolean shared() {
        return shared;
    }

    public void setShared(boolean share) {
        if (shared != share) {
            shared = share;
            setChanged();
        }
    }

    public StoreLog<ItemKey> log() {
        return log;
    }

    /** Retire jusqu'à {@code n} objets de ce type (reprise après un arrêt brutal). @return ce qui n'y était pas */
    public long removeGoods(ItemKey key, long n) {
        return removeFrom(buffer, key, n);
    }

    protected static long removeFrom(IItemHandler h, ItemKey key, long n) {
        long left = n;
        for (int i = 0; i < h.getSlots() && left > 0; i++) {
            if (key.matches(h.getStackInSlot(i))) {
                left -= h.extractItem(i, (int) Math.min(left, h.getStackInSlot(i).getCount()), false).getCount();
            }
        }
        return left;
    }

    public ItemStackHandler upgrades() {
        return upgrades;
    }

    /** Reporte l'effet des améliorations sur le service ; sans effet si rien n'a changé. */
    public void pushCaps() {
        if (level instanceof ServerLevel sl && sl.getServer().isSameThread() && !isRemoved()) {
            MessengerService svc = MessengerService.get(sl.getServer());
            TerminalCaps next = MessengerUpgrades.capsFor(upgrades);
            if (!next.equals(svc.caps(terminalId()))) {
                svc.setCaps(terminalId(), next);
            }
        }
    }

    /** Sans propriétaire : utilisable par tous (terminal de commande seulement). */
    public boolean isPublic() {
        return owner() == null;
    }

    /** Objet posé par le staff avec {@code BlockEntityTag.Public = 1} : le poseur ne devient pas propriétaire. */
    public boolean publicFlag() {
        return publicFlag;
    }

    /** Dépose une livraison dans le tampon (fusion puis cases vides) ; rend ce qui n'a pas pu entrer. */
    @Override
    public ItemStack insertDelivery(ItemStack in) {
        ItemStack rest = in.copy();
        for (int i = 0; i < buffer.getSlots() && !rest.isEmpty(); i++) {
            ItemStack cur = buffer.getStackInSlot(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameTags(cur, rest)) {
                int room = Math.min(cur.getMaxStackSize(), buffer.getSlotLimit(i)) - cur.getCount();
                if (room > 0) {
                    int n = Math.min(room, rest.getCount());
                    ItemStack merged = cur.copy();
                    merged.grow(n);
                    buffer.setStackInSlot(i, merged);
                    rest.shrink(n);
                }
            }
        }
        for (int i = 0; i < buffer.getSlots() && !rest.isEmpty(); i++) {
            if (buffer.getStackInSlot(i).isEmpty()) {
                int n = Math.min(rest.getMaxStackSize(), rest.getCount());
                ItemStack placed = rest.copy();
                placed.setCount(n);
                buffer.setStackInSlot(i, placed);
                rest.shrink(n);
            }
        }
        return rest;
    }

    // --- inscription auprès du service ---

    /** Inscrit (ou déplace) ce terminal. Sur un autre fil que celui du serveur, reporté au tick suivant. */
    public void refreshRegistration() {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        Runnable r = () -> {
            if (!isRemoved()) {
                MessengerService.get(sl.getServer()).registerTerminal(
                        new TerminalRef(terminalId(), GlobalPos.of(sl.dimension(), worldPosition), owner(), kind()));
                pushCaps();
            }
        };
        if (sl.getServer().isSameThread()) {
            r.run();
        } else {
            sl.getServer().execute(r);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshRegistration();
        if (level instanceof ServerLevel sl) {
            // au tick suivant : le chunk et ses autres blocs sont alors tous là
            sl.getServer().tell(new TickTask(sl.getServer().getTickCount(), () -> {
                if (!isRemoved() && level == sl) {
                    MessengerService.get(sl.getServer()).reconcile(this);
                }
            }));
        }
    }

    /**
     * Le propriétaire est posé après la création de l'entité (pose par un joueur) : on réinscrit. Un terminal démonté puis
     * reposé par un <b>autre</b> joueur ({@code BlockEntityTag} de l'ancien déjà lu) repart à neuf.
     */
    @Override
    public void setOwner(ServerPlayer p) {
        if (owner() != null && !owner().equals(p.getUUID())) {
            handOver();
        }
        super.setOwner(p);
        refreshRegistration();
    }

    /**
     * Changement de mains : l'ancien identifiant est retiré du service (l'ancien propriétaire récupère son argent et ses
     * objets, aucun voyage ne passe au nouveau), le terminal en prend un neuf avec les réglages par défaut.
     */
    private void handOver() {
        if (level instanceof ServerLevel sl) {
            MessengerService.get(sl.getServer()).retireTerminal(terminalId());
        }
        terminalId = UUID.randomUUID();
        log.clear();
        resetForNewOwner();
        setChanged();
    }

    /** Remet à leur valeur par défaut les réglages propres au propriétaire. */
    protected void resetForNewOwner() {
        allowComputer = false;
        shared = false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putUUID("TerminalId", terminalId());
        if (publicFlag) {
            tag.putBoolean("Public", true);
        }
        tag.put("Buffer", buffer.serializeNBT());
        tag.putBoolean("AllowComputer", allowComputer);
        tag.put("Upgrades", upgrades.serializeNBT());
        tag.putBoolean("Shared", shared);
        ListTag ops = new ListTag();
        log.all().forEach(op -> ops.add(WarehouseBlockEntity.saveOp(op)));
        tag.put("Cargo", ops);
    }

    @Override
    public void load(CompoundTag tag) {
        UUID before = terminalId;
        super.load(tag);
        if (tag.hasUUID("TerminalId")) {
            terminalId = tag.getUUID("TerminalId");
        }
        publicFlag = tag.getBoolean("Public");
        allowComputer = tag.getBoolean("AllowComputer");
        shared = tag.getBoolean("Shared");
        log.clear();
        for (Tag t : tag.getList("Cargo", Tag.TAG_COMPOUND)) {
            Op<ItemKey> op = terminalId == null ? null : WarehouseBlockEntity.loadOp((CompoundTag) t, terminalId);
            if (op != null) {
                log.add(op);
            }
        }
        if (tag.contains("Buffer")) {
            buffer.deserializeNBT(tag.getCompound("Buffer"));
        }
        if (tag.contains("Upgrades")) {
            upgrades.deserializeNBT(tag.getCompound("Upgrades"));
        }
        // Objet posé : l'entité est créée (et inscrite sous un identifiant neuf) avant que le NBT de l'objet ne soit lu.
        if (level instanceof ServerLevel sl && before != null && !before.equals(terminalId)) {
            Runnable r = () -> MessengerService.get(sl.getServer()).markTerminalRemoved(before);
            if (sl.getServer().isSameThread()) {
                r.run();
            } else {
                sl.getServer().execute(r);
            }
            refreshRegistration();
        }
    }
}
