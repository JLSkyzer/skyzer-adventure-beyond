package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Terminal distant (S9.3) : une puce, une réserve d'énergie, un bac qui part et un bac qui arrive. Aucun robot ne le sert ; il
 * n'échange qu'avec le Terminal d'enregistrement de sa puce, et paie chaque envoi.
 */
public final class RemoteBlockEntity extends WarehouseBlockEntity {

    public static final int SLOTS = 18, CAPACITY = 2_000_000;

    /** Ce qui retient un envoi, montré à l'écran. */
    public enum Hold { NONE, ENERGY, ROOM }

    private class Bin extends ItemStackHandler {
        Bin(int size) {
            super(size);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    }

    private static class Cell extends EnergyStorage {
        Cell() {
            super(CAPACITY, CAPACITY / 20, 0);
        }

        void add(long n) {
            energy = (int) Math.max(0, Math.min(CAPACITY, energy + n));
        }
    }

    private final Bin chip = new Bin(1) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack s) {
            return s.getItem() instanceof ChipItem;
        }
    };
    private final Bin in = new Bin(SLOTS) {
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
    private final Bin out = new Bin(SLOTS);
    private final Cell energy = new Cell() {
        @Override
        public int receiveEnergy(int max, boolean simulate) {
            int n = super.receiveEnergy(max, simulate);
            if (n > 0 && !simulate) {
                setChanged();
            }
            return n;
        }
    };
    private LazyOptional<IEnergyStorage> port = LazyOptional.of(() -> energy);
    /** L'Entrepôt de la puce est dans une autre dimension ; gardé pour rendre le bon prix si une coupure défait un envoi. */
    private boolean far;
    private long touchedAt;
    private Hold hold = Hold.NONE;

    public RemoteBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.REMOTE_BE.get(), pos, state);
        setStatus(BlockStatus.OK);
    }

    @Override
    public boolean wired() {
        return false;
    }

    @Override
    public boolean needsRail() {
        return false;
    }

    public ItemStackHandler chip() {
        return chip;
    }

    public ItemStackHandler in() {
        return in;
    }

    public ItemStackHandler out() {
        return out;
    }

    public long energy() {
        return energy.getEnergyStored();
    }

    /** Pour les essais et le film. */
    public void setEnergy(long n) {
        energy.add(n - energy.getEnergyStored());
        setChanged();
    }

    public Hold hold() {
        return hold;
    }

    public void setHold(Hold h) {
        hold = h;
    }

    public void setFar(boolean on) {
        far = on;
    }

    public long cost(ItemKey key, long n) {
        return Teleport.cost(n, key.maxStack(), !far);
    }

    @Override
    public boolean settled(long now) {
        return now - touchedAt >= 40;
    }

    @Override
    public long takeable(ItemKey key) {
        return Bins.count(in, key);
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return Bins.room(out, key, wanted, java.util.Map.of());
    }

    /** L'énergie suit l'objet : une coupure qui refait ou défait l'un refait ou défait l'autre. */
    @Override
    public long move(ItemKey key, long delta) {
        long left = delta > 0 ? Bins.put(out, key, delta) : -delta - Bins.take(in, key, -delta);
        energy.add(-cost(key, Math.abs(delta) - left));
        return left;
    }

    @Override
    public long undo(ItemKey key, long delta) {
        long left = delta > 0 ? delta - Bins.take(out, key, delta) : Bins.put(in, key, -delta);
        energy.add(cost(key, Math.abs(delta) - left));
        return left;
    }

    /** Un objet passé d'un bac à l'autre depuis l'envoi est encore là : il paie d'abord. */
    @Override
    public void owe(ItemKey key, long n) {
        long left = n - Bins.take(out, key, n);
        super.owe(key, left - Bins.take(in, key, left));
    }

    /** Ce qu'une reprise rend va au bac d'arrivée, sans rendre une énergie qui n'a pas été payée. */
    @Override
    protected long stash(ItemKey key, long n) {
        return Bins.put(out, key, n);
    }

    void dropAll(Consumer<ItemStack> to) {
        for (Bin b : new Bin[] {chip, in, out}) {
            for (int i = 0; i < b.getSlots(); i++) {
                if (!b.getStackInSlot(i).isEmpty()) {
                    to.accept(b.getStackInSlot(i));
                    b.setStackInSlot(i, ItemStack.EMPTY);
                }
            }
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ENERGY && !remove ? port.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        port.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        port = LazyOptional.of(() -> energy);
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("ChipSlot", chip.serializeNBT());
        tag.put("In", in.serializeNBT());
        tag.put("Out", out.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putBoolean("Far", far);
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (tag.contains("In")) {
            chip.deserializeNBT(tag.getCompound("ChipSlot"));
            in.deserializeNBT(tag.getCompound("In"));
            out.deserializeNBT(tag.getCompound("Out"));
            energy.add(tag.getInt("Energy") - (long) energy.getEnergyStored());
            far = tag.getBoolean("Far");
        }
    }

    @Override
    protected void saveClient(CompoundTag tag) {}
}
