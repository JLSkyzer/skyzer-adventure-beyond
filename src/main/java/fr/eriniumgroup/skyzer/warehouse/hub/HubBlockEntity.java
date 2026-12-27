package fr.eriniumgroup.skyzer.warehouse.hub;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Deux bacs de 27 cases : le dépôt, qu'un robot vient vider, et le retrait, qu'il remplit au nom de celui qui a demandé.
 */
public final class HubBlockEntity extends WarehouseBlockEntity {

    public static final int SLOTS = 27;

    private class Bin extends ItemStackHandler {
        Bin() {
            super(SLOTS);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    }

    private final Bin input = new Bin() {
        @Override
        protected void onContentsChanged(int slot) {
            super.onContentsChanged(slot);
            touchedAt = level == null ? 0 : level.getGameTime();
        }
    };
    /** Dernier changement du dépôt : le robot laisse au joueur le temps de finir de vider ses poches. */
    private long touchedAt;
    private final Bin output = new Bin();
    /** Case de retrait → à qui elle est promise, et jusqu'à quel tick. */
    private final UUID[] promised = new UUID[SLOTS];
    private final long[] promisedUntil = new long[SLOTS];
    /** Destinataire de la livraison en cours, posé par le service juste avant {@link #move}. */
    @Nullable private UUID recipient;
    private long recipientUntil;

    public HubBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.HUB_BE.get(), pos, state);
    }

    public ItemStackHandler input() {
        return input;
    }

    public ItemStackHandler output() {
        return output;
    }

    public void deliverTo(@Nullable UUID player, long until) {
        recipient = player;
        recipientUntil = until;
    }

    /** Vrai si cette case de retrait attend quelqu'un d'autre. */
    public boolean keptFrom(int slot, UUID player, long now) {
        return promised[slot] != null && now < promisedUntil[slot] && !promised[slot].equals(player);
    }

    public boolean settled(long now) {
        return now - touchedAt >= 40;
    }

    /** Ce que le dépôt contient, par type. */
    public Map<ItemKey, Long> deposited() {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = input.getStackInSlot(i);
            if (!s.isEmpty()) {
                m.merge(ItemKey.of(s), (long) s.getCount(), Long::sum);
            }
        }
        return m;
    }

    @Override
    public long takeable(ItemKey key) {
        long n = 0;
        for (int i = 0; i < SLOTS; i++) {
            n += key.matches(input.getStackInSlot(i)) ? input.getStackInSlot(i).getCount() : 0;
        }
        return n;
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return room(key, wanted, Map.of());
    }

    /** Place au retrait une fois arrivé ce qui est déjà promis. */
    public long room(ItemKey key, long wanted, Map<ItemKey, Long> coming) {
        int free = 0;
        long partial = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = output.getStackInSlot(i);
            free += s.isEmpty() ? 1 : 0;
            partial += key.matches(s) ? Math.max(0, key.maxStack() - s.getCount()) : 0;
        }
        for (Map.Entry<ItemKey, Long> e : coming.entrySet()) {
            long n = e.getValue();
            if (e.getKey().equals(key)) {
                long into = Math.min(n, partial);
                partial -= into;
                n -= into;
            }
            long slots = (n + e.getKey().maxStack() - 1) / e.getKey().maxStack();
            free -= (int) slots;
            partial += e.getKey().equals(key) ? slots * key.maxStack() - n : 0;
        }
        return Math.min(wanted, Math.max(0, partial + (long) Math.max(0, free) * key.maxStack()));
    }

    @Override
    public long move(ItemKey key, long delta) {
        return delta > 0 ? put(output, key, delta) : -delta - take(input, key, -delta);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        return delta > 0 ? delta - take(output, key, delta) : put(input, key, -delta);
    }

    private long put(Bin bin, ItemKey key, long n) {
        long left = n;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < SLOTS && left > 0; i++) {
                ItemStack s = bin.getStackInSlot(i);
                boolean same = !s.isEmpty() && key.matches(s) && (bin != output || java.util.Objects.equals(promised[i], recipient));
                if (pass == 0 ? same && s.getCount() < key.maxStack() : s.isEmpty()) {
                    int add = (int) Math.min(left, key.maxStack() - s.getCount());
                    bin.setStackInSlot(i, key.stack(s.getCount() + add));
                    if (bin == output) {
                        promised[i] = recipient;
                        promisedUntil[i] = recipientUntil;
                    }
                    left -= add;
                }
            }
        }
        // rien de libre pour ce destinataire : compléter les piles d'un autre plutôt que de refuser
        for (int i = 0; i < SLOTS && left > 0; i++) {
            ItemStack s = bin.getStackInSlot(i);
            if (key.matches(s) && s.getCount() < key.maxStack()) {
                int add = (int) Math.min(left, key.maxStack() - s.getCount());
                bin.setStackInSlot(i, key.stack(s.getCount() + add));
                left -= add;
            }
        }
        return left;
    }

    private long take(Bin bin, ItemKey key, long n) {
        long left = n;
        for (int i = SLOTS - 1; i >= 0 && left > 0; i--) {
            ItemStack s = bin.getStackInSlot(i);
            if (key.matches(s)) {
                int out = (int) Math.min(left, s.getCount());
                bin.setStackInSlot(i, out == s.getCount() ? ItemStack.EMPTY : key.stack(s.getCount() - out));
                left -= out;
            }
        }
        return n - left;
    }

    void dropAll(Consumer<ItemStack> to) {
        for (Bin b : new Bin[] {input, output}) {
            for (int i = 0; i < SLOTS; i++) {
                if (!b.getStackInSlot(i).isEmpty()) {
                    to.accept(b.getStackInSlot(i));
                    b.setStackInSlot(i, ItemStack.EMPTY);
                }
            }
        }
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("Input", input.serializeNBT());
        tag.put("Output", output.serializeNBT());
        for (int i = 0; i < SLOTS; i++) {
            if (promised[i] != null && !output.getStackInSlot(i).isEmpty()) {
                tag.putUUID("For" + i, promised[i]);
                tag.putLong("Until" + i, promisedUntil[i]);
            }
        }
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (!tag.contains("Input")) {
            return;
        }
        input.deserializeNBT(tag.getCompound("Input"));
        output.deserializeNBT(tag.getCompound("Output"));
        Arrays.fill(promised, null);
        for (int i = 0; i < SLOTS; i++) {
            if (tag.hasUUID("For" + i)) {
                promised[i] = tag.getUUID("For" + i);
                promisedUntil[i] = tag.getLong("Until" + i);
            }
        }
    }

    /** Le client voit le contenu dans le menu ouvert, pas ici. */
    @Override
    protected void saveClient(CompoundTag tag) {}
}
