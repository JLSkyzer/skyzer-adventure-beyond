package fr.eriniumgroup.skyzer.essentials.sanction;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.List;

/** Un joueur figé est ramené à sa position, ne touche à rien (écrans et objets compris), ne subit rien et ne tape que /msg et /r. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class FreezeHandler {

    private static final List<String> ALLOWED = List.of("msg", "r", "tell", "w");

    private FreezeHandler() {}

    public static boolean frozen(net.minecraft.world.entity.Entity e) {
        return e instanceof ServerPlayer p && SanctionService.get(p.server).isFrozen(p.getUUID());
    }

    /** Coupe ce qu'il faisait : écran ouvert, objet en cours d'usage, monture. */
    public static void stop(ServerPlayer p) {
        WebSessions.current(p).ifPresent(s -> WebNet.close(p, s));
        if (p.containerMenu != p.inventoryMenu) {
            p.closeContainer();
        }
        p.stopUsingItem();
        p.stopRiding();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (e.phase != TickEvent.Phase.END || server == null) {
            return;
        }
        var all = SanctionService.get(server).frozenAll();
        if (all.isEmpty()) {
            return;
        }
        all.forEach((id, at) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            ServerLevel level = server.getLevel(at.dim());
            if (p != null && level != null && (p.level() != level || p.position().distanceToSqr(at.pos()) > 0.0004)) {
                Vec3 v = at.pos();
                p.teleportTo(level, v.x, v.y, v.z, p.getYRot(), p.getXRot());
            }
            if (p != null && (p.containerMenu != p.inventoryMenu || p.isUsingItem() || p.isPassenger() || WebSessions.current(p).isPresent())) {
                stop(p);
            }
        });
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        cancel(e);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) {
        cancel(e);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        cancel(e);
    }

    @SubscribeEvent
    public static void onEntityInteractAt(PlayerInteractEvent.EntityInteractSpecific e) {
        cancel(e);
    }

    /** L'objet a déjà quitté l'inventaire : il y revient. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onToss(ItemTossEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && frozen(p)) {
            e.setCanceled(true);
            ItemStack back = e.getEntity().getItem();
            if (!p.getInventory().add(back) && !back.isEmpty()) {
                // inventaire plein : l'objet jeté venait du curseur, il y retourne
                p.containerMenu.setCarried(back);
            }
            p.containerMenu.sendAllDataToRemote();
        }
    }

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent e) {
        if (frozen(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        cancel(e);
    }

    private static void cancel(PlayerInteractEvent e) {
        if (e.isCancelable() && frozen(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent e) {
        if (frozen(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (frozen(e.getPlayer())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (frozen(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingAttackEvent e) {
        if (frozen(e.getEntity())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent e) {
        if (e.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer p && frozen(p)) {
            String line = e.getParseResults().getReader().getString().strip();
            String root = (line.startsWith("/") ? line.substring(1) : line).split(" ", 2)[0].toLowerCase();
            if (!ALLOWED.contains(root)) {
                p.sendSystemMessage(Texts.tr("essentials.sanction.frozen"));
                e.setCanceled(true);
            }
        }
    }
}
