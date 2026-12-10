package fr.eriniumgroup.skyzer.space.equipment;

import fr.eriniumgroup.skyzer.space.SpaceConfig;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Module propulseur : réserve d'énergie (FE) dans le NBT de la pile, rechargée par toute source d'énergie d'objet. */
public class PropulsorModuleItem extends SpaceModuleItem {

    private static final String KEY = "Energy";
    private static final int RECEIVE = 2000;

    public PropulsorModuleItem(Properties properties) {
        super(ModuleKind.PROPULSOR, properties);
    }

    public static int capacity() {
        try {
            return SpaceConfig.PROPULSOR_CAPACITY.get();
        } catch (IllegalStateException e) {
            return 100_000; // configuration serveur pas encore chargée (onglet créatif côté client)
        }
    }

    public static int energy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : Math.max(0, Math.min(capacity(), tag.getInt(KEY)));
    }

    public static void setEnergy(ItemStack stack, int energy) {
        stack.getOrCreateTag().putInt(KEY, Math.max(0, Math.min(capacity(), energy)));
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new ICapabilityProvider() {
            private final LazyOptional<IEnergyStorage> energy = LazyOptional.of(() -> new IEnergyStorage() {
                @Override
                public int receiveEnergy(int max, boolean simulate) {
                    int now = energy(stack);
                    int in = Math.max(0, Math.min(Math.min(max, RECEIVE), capacity() - now));
                    if (!simulate && in > 0) {
                        setEnergy(stack, now + in);
                    }
                    return in;
                }

                @Override
                public int extractEnergy(int max, boolean simulate) {
                    return 0;
                }

                @Override
                public int getEnergyStored() {
                    return energy(stack);
                }

                @Override
                public int getMaxEnergyStored() {
                    return capacity();
                }

                @Override
                public boolean canExtract() {
                    return false;
                }

                @Override
                public boolean canReceive() {
                    return true;
                }
            });

            @Nonnull
            @Override
            public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
                return ForgeCapabilities.ENERGY.orEmpty(cap, energy);
            }
        };
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * energy(stack) / capacity());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x3EE6C4;
    }
}
