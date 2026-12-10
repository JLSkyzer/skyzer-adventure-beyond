package fr.eriniumgroup.skyzer.client.space;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceNetwork;
import fr.eriniumgroup.skyzer.space.equipment.Appearance;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ce que le client sait de l'Équipement : le sien en entier, celui des joueurs visibles en quatre pièces. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class ClientEquipmentCache {

    public record Entry(List<ItemStack> stacks, Appearance appearance, byte flags) {}

    private static final Map<Integer, Entry> ENTRIES = new HashMap<>();

    private ClientEquipmentCache() {}

    @Nullable
    public static Entry get(int entityId) {
        return ENTRIES.get(entityId);
    }

    public static void state(boolean active) {
        Space.clientActive = active;
    }

    public static void accept(SpaceNetwork.S2CEquipment m) {
        ENTRIES.put(m.entityId(), new Entry(m.stacks(), m.appearance(), m.flags()));
        LocalPlayer self = Minecraft.getInstance().player;
        if (m.full() && self != null && self.getId() == m.entityId()) {
            // les mixins lisent la même capacité des deux côtés
            SpaceEquipment.of(self).ifPresent(eq -> {
                for (int i = 0; i < Math.min(m.stacks().size(), eq.items().getSlots()); i++) {
                    eq.items().setStackInSlot(i, m.stacks().get(i));
                }
                eq.setAppearance(m.appearance());
            });
        }
    }

    @SubscribeEvent
    public static void leftServer(ClientPlayerNetworkEvent.LoggingOut e) {
        ENTRIES.clear();
        Space.clientActive = false;
    }

    @SubscribeEvent
    public static void entityGone(EntityLeaveLevelEvent e) {
        if (e.getLevel().isClientSide && e.getEntity() != Minecraft.getInstance().player) {
            ENTRIES.remove(e.getEntity().getId());
        }
    }
}
