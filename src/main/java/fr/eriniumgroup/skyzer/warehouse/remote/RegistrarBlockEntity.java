package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Terminal d'enregistrement (S9.2, S9.3) : il lie les puces, et ses 18 cases sont le quai des envois. Les neuf premières
 * reçoivent ce qui arrive de loin, qu'un robot vient ranger ; les neuf autres gardent ce qu'un robot a apporté jusqu'à ce que
 * son Terminal distant puisse payer.
 */
public final class RegistrarBlockEntity extends WarehouseBlockEntity {

    private static final int SLOTS = 18, HALF = SLOTS / 2;

    private final ItemStackHandler bin = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Case → Terminal distant qui l'attend ; {@code null} : à ranger dans les racks. */
    private final UUID[] to = new UUID[SLOTS];
    /** À qui est destiné le prochain mouvement, posé juste avant {@link #move}. */
    @Nullable private UUID recipient;

    public RegistrarBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.REGISTRAR_BE.get(), pos, state);
    }

    public void deliverTo(@Nullable UUID remote) {
        recipient = remote;
    }

    /** Piles qui attendent leur départ, avec leur destination. */
    public void departures(BiConsumer<UUID, ItemStack> each) {
        for (int i = 0; i < SLOTS; i++) {
            if (to[i] != null && !bin.getStackInSlot(i).isEmpty()) {
                each.accept(to[i], bin.getStackInSlot(i).copy());
            }
        }
    }

    /** Ce Terminal distant ne viendra plus : ce qu'il attendait retourne dans les racks. */
    public void release(UUID remote) {
        for (int i = 0; i < SLOTS; i++) {
            if (remote.equals(to[i])) {
                to[i] = null;
                setChanged();
            }
        }
    }

    /** Place au départ une fois arrivé ce que les robots apportent déjà ; chaque type a ses cases. */
    public long departureRoom(ItemKey key, long wanted, Map<ItemKey, Long> coming) {
        long free = 0;
        for (int i = HALF; i < SLOTS; i++) {
            free += bin.getStackInSlot(i).isEmpty() ? 1 : 0;
        }
        for (Map.Entry<ItemKey, Long> e : coming.entrySet()) {
            free -= (e.getValue() + e.getKey().maxStack() - 1) / e.getKey().maxStack();
        }
        return Math.min(wanted, Math.max(0, free) * key.maxStack());
    }

    /** Place pour ce qui arrive de loin. */
    public long arrivalRoom(ItemKey key, long wanted) {
        return Math.min(wanted, free(key, 0, HALF, null));
    }

    private long free(ItemKey key, int from, int end, @Nullable UUID who) {
        long n = 0;
        for (int i = from; i < end; i++) {
            ItemStack s = bin.getStackInSlot(i);
            n += s.isEmpty() ? key.maxStack() : key.matches(s) && java.util.Objects.equals(to[i], who) ? key.maxStack() - s.getCount() : 0;
        }
        return n;
    }

    @Override
    public Map<ItemKey, Long> deposited() {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = bin.getStackInSlot(i);
            if (to[i] == null && !s.isEmpty()) {
                m.merge(ItemKey.of(s), (long) s.getCount(), Long::sum);
            }
        }
        return m;
    }

    @Override
    public long takeable(ItemKey key) {
        return deposited().getOrDefault(key, 0L);
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return recipient == null ? arrivalRoom(key, wanted) : Math.min(wanted, free(key, HALF, SLOTS, recipient));
    }

    @Override
    public long move(ItemKey key, long delta) {
        return delta > 0 ? put(key, delta, recipient) : -delta - take(key, -delta, false);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        return delta > 0 ? delta - take(key, delta, true) : put(key, -delta, null);
    }

    /** Le bloc relu peut encore garder, pour un Terminal distant, ce qui lui est déjà parti : ces piles paient d'abord. */
    @Override
    public void owe(ItemKey key, long n) {
        super.owe(key, n - take(key, n, true));
    }

    private long put(ItemKey key, long n, @Nullable UUID who) {
        long left = n;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = who == null ? 0 : HALF; i < SLOTS && left > 0; i++) {
                ItemStack s = bin.getStackInSlot(i);
                if (pass == 0 ? key.matches(s) && java.util.Objects.equals(to[i], who) && s.getCount() < key.maxStack() : s.isEmpty()) {
                    int add = (int) Math.min(left, key.maxStack() - s.getCount());
                    to[i] = who;
                    bin.setStackInSlot(i, key.stack(s.getCount() + add));
                    left -= add;
                }
            }
        }
        return left;
    }

    /** @param any prendre aussi ce qui attend quelqu'un d'autre : seulement pour défaire un mouvement */
    private long take(ItemKey key, long n, boolean any) {
        long left = n;
        for (int pass = 0; pass < (any ? 2 : 1); pass++) {
            for (int i = SLOTS - 1; i >= 0 && left > 0; i--) {
                ItemStack s = bin.getStackInSlot(i);
                if (key.matches(s) && (pass == 1 || java.util.Objects.equals(to[i], recipient))) {
                    int out = (int) Math.min(left, s.getCount());
                    boolean last = out == s.getCount();
                    to[i] = last ? null : to[i];
                    bin.setStackInSlot(i, last ? ItemStack.EMPTY : key.stack(s.getCount() - out));
                    left -= out;
                }
            }
        }
        return n - left;
    }

    void dropAll(Consumer<ItemStack> out) {
        for (int i = 0; i < SLOTS; i++) {
            if (!bin.getStackInSlot(i).isEmpty()) {
                out.accept(bin.getStackInSlot(i));
                bin.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    /** Pour les essais : tout ce que le quai contient. */
    public Map<ItemKey, Long> content() {
        return Bins.content(bin);
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("Bin", bin.serializeNBT());
        for (int i = 0; i < SLOTS; i++) {
            if (to[i] != null) {
                tag.putUUID("To" + i, to[i]);
            }
        }
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (!tag.contains("Bin")) {
            return;
        }
        bin.deserializeNBT(tag.getCompound("Bin"));
        Arrays.fill(to, null);
        for (int i = 0; i < SLOTS; i++) {
            to[i] = tag.hasUUID("To" + i) ? tag.getUUID("To" + i) : null;
        }
    }

    @Override
    protected void saveClient(CompoundTag tag) {}
}
