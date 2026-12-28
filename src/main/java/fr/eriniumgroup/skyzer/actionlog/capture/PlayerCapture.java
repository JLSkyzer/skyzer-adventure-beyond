package fr.eriniumgroup.skyzer.actionlog.capture;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Objets jetés et ramassés, arrivées et départs. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class PlayerCapture {

    private PlayerCapture() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onToss(ItemTossEvent e) {
        item(e.getPlayer(), ActionType.ITEM_DROP, e.getEntity().getItem(), e.getEntity().getItem().getCount());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPickup(PlayerEvent.ItemPickupEvent e) {
        item(e.getEntity(), ActionType.ITEM_PICKUP, e.getStack(), e.getStack().getCount());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        record(e.getEntity(), ActionType.LOGIN, "", 1, "");
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        record(e.getEntity(), ActionType.LOGOUT, "", 1, "");
    }

    private static void item(Entity who, ActionType type, ItemStack stack, int count) {
        if (count > 0) {
            record(who, type, String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())), count, stack.hasTag() ? "nbt" : "");
        }
    }

    private static void record(Entity who, ActionType type, String target, int count, String extra) {
        if (!(who instanceof ServerPlayer p) || p instanceof FakePlayer) {
            return;
        }
        ActionLogService.get(p.server).ifPresent(log -> {
            long start = System.nanoTime();
            BlockPos at = p.blockPosition();
            log.record(p.level().dimension(), new ActionRecord(System.currentTimeMillis(), type, at.getX(), at.getY(), at.getZ(),
                    p.getUUID(), p.getGameProfile().getName(), target, count, extra));
            log.metrics().add(System.nanoTime() - start);
        });
    }
}
