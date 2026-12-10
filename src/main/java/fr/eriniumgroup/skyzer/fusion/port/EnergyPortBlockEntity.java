package fr.eriniumgroup.skyzer.fusion.port;

import fr.eriniumgroup.skyzer.fusion.FusionConfig;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Port d'énergie : reçoit des FE (Create Crafts & Additions, AE2, générateurs…), n'en rend pas. */
public final class EnergyPortBlockEntity extends FusionPortBlockEntity implements IEnergyStorage {

    private int energy;
    private LazyOptional<IEnergyStorage> holder = LazyOptional.of(() -> this);

    public EnergyPortBlockEntity(BlockPos pos, BlockState state) {
        super(FusionContent.ENERGY_PORT_ENTITY.get(), pos, state);
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        int accepted = Math.max(0, Math.min(maxReceive,
                Math.min(FusionConfig.value(FusionConfig.ENERGY_INPUT), getMaxEnergyStored() - energy)));
        if (!simulate && accepted > 0) {
            energy += accepted;
            setChanged();
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return energy;
    }

    @Override
    public int getMaxEnergyStored() {
        return FusionConfig.value(FusionConfig.ENERGY_CAPACITY);
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    /** Prélèvement par le noyau : retire au plus {@code amount}. */
    public long takeEnergy(long amount) {
        int taken = (int) Math.max(0, Math.min(amount, energy));
        if (taken > 0) {
            energy -= taken;
            setChanged();
        }
        return taken;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // port vide : pas de données, pour que l'objet démonté s'empile avec un neuf
        if (energy > 0) {
            tag.putInt("Energy", energy);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy = Math.max(0, tag.getInt("Energy"));
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            return holder.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        holder.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        holder = LazyOptional.of(() -> this);
    }
}
