package fr.eriniumgroup.skyzer.fusion.port;

import fr.eriniumgroup.skyzer.fusion.FusionConfig;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import vazkii.botania.api.BotaniaForgeCapabilities;
import vazkii.botania.api.mana.ManaReceiver;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Port de mana : cible des éjecteurs Botania. */
public final class ManaPortBlockEntity extends FusionPortBlockEntity implements ManaReceiver {

    private int mana;
    private LazyOptional<ManaReceiver> holder = LazyOptional.of(() -> this);

    public ManaPortBlockEntity(BlockPos pos, BlockState state) {
        super(FusionContent.MANA_PORT_ENTITY.get(), pos, state);
    }

    public static int capacity() {
        return FusionConfig.value(FusionConfig.MANA_CAPACITY);
    }

    @Override
    public Level getManaReceiverLevel() {
        return level;
    }

    @Override
    public BlockPos getManaReceiverPos() {
        return worldPosition;
    }

    @Override
    public int getCurrentMana() {
        return mana;
    }

    @Override
    public boolean isFull() {
        return mana >= capacity();
    }

    @Override
    public void receiveMana(int amount) {
        mana = (int) Math.max(0, Math.min((long) capacity(), (long) mana + amount));
        setChanged();
    }

    @Override
    public boolean canReceiveManaFromBursts() {
        return !isFull();
    }

    /** Retire au plus {@code amount} et renvoie ce qui a été retiré. */
    public long takeMana(long amount) {
        int taken = (int) Math.max(0, Math.min(amount, mana));
        if (taken > 0) {
            mana -= taken;
            setChanged();
        }
        return taken;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // port vide : pas de données, pour que l'objet démonté s'empile avec un neuf
        if (mana > 0) {
            tag.putInt("Mana", mana);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        mana = Math.max(0, tag.getInt("Mana"));
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == BotaniaForgeCapabilities.MANA_RECEIVER) {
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
