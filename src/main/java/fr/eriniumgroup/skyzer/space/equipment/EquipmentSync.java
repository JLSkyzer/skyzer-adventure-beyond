package fr.eriniumgroup.skyzer.space.equipment;

import fr.eriniumgroup.skyzer.space.SpaceNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Le propriétaire reçoit les onze cases ; ceux qui le voient, les quatre pièces et l'apparence seulement. */
public final class EquipmentSync {

    private EquipmentSync() {}

    private static SpaceNetwork.S2CEquipment packet(ServerPlayer owner, SpaceEquipment eq, boolean full) {
        int size = full ? EquipmentSlotKind.SIZE : 4;
        List<ItemStack> stacks = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            stacks.add(eq.items().getStackInSlot(i).copy());
        }
        return new SpaceNetwork.S2CEquipment(owner.getId(), full, stacks, eq.appearance(), (byte) MobilityServer.flags(eq),
                (byte) eq.gear());
    }

    public static void sendFull(ServerPlayer owner) {
        SpaceEquipment.of(owner).ifPresent(eq -> SpaceNetwork.REGISTRAR.send(owner, packet(owner, eq, true)));
    }

    public static void sendVisible(ServerPlayer owner, ServerPlayer viewer) {
        SpaceEquipment.of(owner).ifPresent(eq -> SpaceNetwork.REGISTRAR.send(viewer, packet(owner, eq, false)));
    }

    public static void sendVisibleToTracking(ServerPlayer owner) {
        SpaceEquipment.of(owner).ifPresent(eq -> SpaceNetwork.sendTracking(owner, packet(owner, eq, false)));
    }

    public static void tick(ServerPlayer p, SpaceEquipment eq) {
        int flags = MobilityServer.flags(eq);
        if (!eq.changed() && flags == eq.sentFlags) {
            return;
        }
        eq.clearChanged();
        eq.sentFlags = flags;
        SpaceNetwork.REGISTRAR.send(p, packet(p, eq, true));
        SpaceNetwork.sendTracking(p, packet(p, eq, false));
    }
}
