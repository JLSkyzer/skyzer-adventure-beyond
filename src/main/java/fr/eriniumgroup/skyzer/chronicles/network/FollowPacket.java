package fr.eriniumgroup.skyzer.chronicles.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/** La quête suivie, pour le rappel à l'écran. Titre absent : plus rien à suivre. */
public record FollowPacket(@Nullable Component title, ItemStack icon, List<Line> lines, boolean claimable) {

    public static final FollowPacket NONE = new FollowPacket(null, ItemStack.EMPTY, List.of(), false);

    public record Line(Component text, long current, long required) {}

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(title != null);
        if (title == null) {
            return;
        }
        buf.writeComponent(title);
        buf.writeItem(icon);
        buf.writeCollection(lines, (b, l) -> {
            b.writeComponent(l.text());
            b.writeVarLong(l.current());
            b.writeVarLong(l.required());
        });
        buf.writeBoolean(claimable);
    }

    public static FollowPacket decode(FriendlyByteBuf buf) {
        return buf.readBoolean() ? new FollowPacket(buf.readComponent(), buf.readItem(),
                buf.readList(b -> new Line(b.readComponent(), b.readVarLong(), b.readVarLong())), buf.readBoolean()) : NONE;
    }
}
