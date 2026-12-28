package fr.eriniumgroup.skyzer.warehouse.hub;

import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.sort.Family;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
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
        /** Une goutte n'est pas un objet : elle ne vit que dans une Cuve, un bocal ou un réservoir. */
        @Override
        public boolean isItemValid(int slot, ItemStack s) {
            return !(s.getItem() instanceof DropItem);
        }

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
    private final Map<Family, Long> asked = new EnumMap<>(Family.class);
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

    @Override
    public boolean settled(long now) {
        return now - touchedAt >= 40;
    }

    @Override
    public Map<ItemKey, Long> deposited() {
        return Bins.content(input);
    }

    @Override
    public long takeable(ItemKey key) {
        return Bins.count(input, key);
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return room(key, wanted, Map.of());
    }

    /** Place au retrait une fois arrivé ce qui est déjà promis. */
    public long room(ItemKey key, long wanted, Map<ItemKey, Long> coming) {
        return Bins.room(output, key, wanted, coming);
    }

    @Override
    public long move(ItemKey key, long delta) {
        return delta > 0 ? put(key, delta) : -delta - Bins.take(input, key, -delta);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        return delta > 0 ? delta - Bins.take(output, key, delta) : Bins.put(input, key, -delta);
    }

    /** Un objet passé du retrait au dépôt depuis la livraison est encore là : il paie d'abord. */
    @Override
    public void owe(ItemKey key, long n) {
        long left = n - Bins.take(output, key, n);
        super.owe(key, left - Bins.take(input, key, left));
    }

    /** Au retrait, les piles d'un destinataire ne se mêlent pas à celles d'un autre tant qu'il y a de la place. */
    private long put(ItemKey key, long n) {
        long left = n;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < SLOTS && left > 0; i++) {
                ItemStack s = output.getStackInSlot(i);
                boolean same = !s.isEmpty() && key.matches(s) && java.util.Objects.equals(promised[i], recipient);
                if (pass == 0 ? same && s.getCount() < key.maxStack() : s.isEmpty()) {
                    int add = (int) Math.min(left, key.maxStack() - s.getCount());
                    output.setStackInSlot(i, key.stack(s.getCount() + add));
                    promised[i] = recipient;
                    promisedUntil[i] = recipientUntil;
                    left -= add;
                }
            }
        }
        // rien de libre pour ce destinataire : compléter les piles d'un autre plutôt que de refuser
        return Bins.put(output, key, left);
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

    /** Une demande de plus pour cette famille : le tri rapproche du Hub celles qu'on demande le plus. */
    public void asked(Family f) {
        asked.merge(f, 1L, Long::sum);
        setChanged();
    }

    public long asks(Family f) {
        return asked.getOrDefault(f, 0L);
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("Input", input.serializeNBT());
        tag.put("Output", output.serializeNBT());
        CompoundTag asks = new CompoundTag();
        asked.forEach((f, n) -> asks.putLong(f.id(), n));
        tag.put("Asked", asks);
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
        for (Family f : Family.values()) {
            asked.put(f, tag.getCompound("Asked").getLong(f.id()));
        }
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
