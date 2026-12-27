package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** L'aspect d'une façade : l'état du bloc posé sur le câble. */
public final class FacadeBlockEntity extends BlockEntity {

    public static final ModelProperty<BlockState> LOOK = new ModelProperty<>();

    @Nullable private BlockState look;

    public FacadeBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.FACADE_BE.get(), pos, state);
    }

    @Nullable
    public BlockState look() {
        return look;
    }

    /** Le bloc à rendre ; vide si son mod n'est plus là. */
    public ItemStack item() {
        return look == null ? ItemStack.EMPTY : new ItemStack(look.getBlock());
    }

    void setLook(BlockState s) {
        look = s;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public ModelData getModelData() {
        return look == null ? ModelData.EMPTY : ModelData.builder().with(LOOK, look).build();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (look != null) {
            tag.put("Look", NbtUtils.writeBlockState(look));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        BlockState s = tag.contains("Look") ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Look")) : null;
        look = s == null || s.isAir() ? null : s;
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
