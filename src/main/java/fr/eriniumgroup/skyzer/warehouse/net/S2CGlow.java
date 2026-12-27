package fr.eriniumgroup.skyzer.warehouse.net;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.List;

/** « Où est-ce ? » : ces blocs brillent quelques secondes, à travers les murs, pour ce joueur seulement. */
public record S2CGlow(List<BlockPos> blocks) {

    public static final int MAX = 256;

    public static void encode(S2CGlow m, FriendlyByteBuf buf) {
        buf.writeCollection(m.blocks.size() > MAX ? m.blocks.subList(0, MAX) : m.blocks, FriendlyByteBuf::writeBlockPos);
    }

    public static S2CGlow decode(FriendlyByteBuf buf) {
        return new S2CGlow(buf.readList(FriendlyByteBuf::readBlockPos));
    }
}
