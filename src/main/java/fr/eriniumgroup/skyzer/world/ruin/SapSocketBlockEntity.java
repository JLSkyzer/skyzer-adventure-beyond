package fr.eriniumgroup.skyzer.world.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Avancement de l'énigme des leviers d'un socle. */
public final class SapSocketBlockEntity extends BlockEntity {

    private LeverSequence.State state = LeverSequence.State.IDLE;
    private boolean signal;

    public SapSocketBlockEntity(BlockPos pos, BlockState block) {
        super(RuinContent.SAP_SOCKET_BE.get(), pos, block);
    }

    /** @return vrai quand le dernier bon levier vient d'être tiré */
    boolean apply(int code, int mask) {
        LeverSequence.Step step = LeverSequence.update(code, state, mask);
        if (!step.state().equals(state)) {
            state = step.state();
            setChanged();
        }
        return step.solved();
    }

    /** @return vrai quand le signal passe d'absent à présent */
    boolean risingEdge(boolean now) {
        boolean rising = now && !signal;
        if (now != signal) {
            signal = now;
            setChanged();
        }
        return rising;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Pressed", state.pressed());
        tag.putInt("Progress", state.progress());
        tag.putBoolean("Signal", signal);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        state = new LeverSequence.State(tag.getInt("Pressed"), tag.getInt("Progress"));
        signal = tag.getBoolean("Signal");
    }
}
