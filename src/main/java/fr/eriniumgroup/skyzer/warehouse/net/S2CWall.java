package fr.eriniumgroup.skyzer.warehouse.net;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/** Ce que montre un écran mural, pour les joueurs proches. {@code pos} : son bloc en bas à gauche. */
public record S2CWall(BlockPos pos, CompoundTag view) {

    public static void encode(S2CWall m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeNbt(m.view);
    }

    public static S2CWall decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        CompoundTag view = buf.readNbt();
        return new S2CWall(pos, view == null ? new CompoundTag() : view);
    }
}
