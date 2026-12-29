package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Bac où un robot pose au nom de quelqu'un : pendant un moment, lui seul peut y prendre ses piles. */
public final class PromisedBin extends ItemStackHandler {

    private final Runnable changed;
    private final LongSupplier clock;
    /** Case → à qui elle est promise, jusqu'à quel tick, et depuis quand elle n'a pas bougé. */
    private final UUID[] promised;
    private final long[] until, since;
    /** Destinataire de la livraison en cours, posé juste avant {@link #put}. */
    @Nullable private UUID recipient;
    private long recipientUntil;

    public PromisedBin(int slots, Runnable changed, LongSupplier clock) {
        super(slots);
        this.changed = changed;
        this.clock = clock;
        promised = new UUID[slots];
        until = new long[slots];
        since = new long[slots];
    }

    @Override
    protected void onContentsChanged(int slot) {
        since[slot] = clock.getAsLong();
        changed.run();
    }

    public void deliverTo(@Nullable UUID player, long until) {
        recipient = player;
        recipientUntil = until;
    }

    /** Vrai si cette case attend quelqu'un d'autre. */
    public boolean keptFrom(int slot, UUID player, long now) {
        return promised[slot] != null && now < until[slot] && !promised[slot].equals(player);
    }

    /** Oubliée là : plus promise à personne, et intacte depuis ce délai. */
    public boolean stale(int slot, long now, long delay) {
        return !getStackInSlot(slot).isEmpty() && now - since[slot] >= delay && (promised[slot] == null || now >= until[slot]);
    }

    /** Les piles d'un destinataire ne se mêlent pas à celles d'un autre tant qu'il y a de la place. Rend ce qui n'entre pas. */
    public long put(ItemKey key, long n) {
        long left = n;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < getSlots() && left > 0; i++) {
                ItemStack s = getStackInSlot(i);
                boolean same = !s.isEmpty() && key.matches(s) && Objects.equals(promised[i], recipient);
                if (pass == 0 ? same && s.getCount() < key.maxStack() : s.isEmpty()) {
                    int add = (int) Math.min(left, key.maxStack() - s.getCount());
                    setStackInSlot(i, key.stack(s.getCount() + add));
                    promised[i] = recipient;
                    until[i] = recipientUntil;
                    left -= add;
                }
            }
        }
        // rien de libre pour ce destinataire : compléter les piles d'un autre plutôt que de refuser
        return Bins.put(this, key, left);
    }

    public void savePromises(CompoundTag tag) {
        for (int i = 0; i < getSlots(); i++) {
            if (promised[i] != null && !getStackInSlot(i).isEmpty()) {
                tag.putUUID("For" + i, promised[i]);
                tag.putLong("Until" + i, until[i]);
            }
        }
        tag.putLongArray("Since", since);
    }

    /** @param since0 depuis quand compter une case dont on ne sait rien */
    public void loadPromises(CompoundTag tag, long since0) {
        long[] read = tag.getLongArray("Since");
        Arrays.fill(promised, null);
        for (int i = 0; i < getSlots(); i++) {
            since[i] = i < read.length ? read[i] : since0;
            if (tag.hasUUID("For" + i)) {
                promised[i] = tag.getUUID("For" + i);
                until[i] = tag.getLong("Until" + i);
            }
        }
    }
}
