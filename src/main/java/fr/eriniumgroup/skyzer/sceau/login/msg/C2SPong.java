package fr.eriniumgroup.skyzer.sceau.login.msg;

import net.minecraft.network.FriendlyByteBuf;

public final class C2SPong extends LoginMsg {

    public final int seq;

    public C2SPong(int seq) {
        this.seq = seq;
    }

    public static void encode(C2SPong m, FriendlyByteBuf b) {
        b.writeVarInt(m.seq);
    }

    public static C2SPong decode(FriendlyByteBuf b) {
        return new C2SPong(b.readVarInt());
    }
}
