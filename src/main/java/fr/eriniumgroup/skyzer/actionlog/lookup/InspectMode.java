package fr.eriniumgroup.skyzer.actionlog.lookup;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogConfig;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.actionlog.Regions;
import fr.eriniumgroup.skyzer.actionlog.capture.ContainerTracker;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import fr.eriniumgroup.skyzer.core.text.Texts;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * {@code /skz inspect} : le clic d'un membre du staff ne touche plus au monde, il affiche l'historique. Clic gauche :
 * le bloc visé. Clic droit : le conteneur (les deux moitiés d'un coffre double), ou le bloc posé contre la face visée.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class InspectMode {

    private record Last(BlockPos pos, int tick) {}

    private static final Set<UUID> ACTIVE = new HashSet<>();
    private static final Map<UUID, Last> LAST = new HashMap<>();

    private static final Set<ActionType> BLOCK = EnumSet.of(ActionType.BLOCK_PLACE, ActionType.BLOCK_BREAK, ActionType.EXPLOSION);
    private static final Set<ActionType> CONTAINER = EnumSet.of(ActionType.CONTAINER_OPEN, ActionType.ITEM_TAKE, ActionType.ITEM_PUT);

    private InspectMode() {}

    /** Bascule le mode ; rend {@code true} s'il est maintenant actif. */
    public static boolean toggle(UUID player) {
        LAST.remove(player);
        if (ACTIVE.remove(player)) {
            return false;
        }
        ACTIVE.add(player);
        return true;
    }

    public static boolean isActive(UUID player) {
        return ACTIVE.contains(player);
    }

    public static void clear() {
        ACTIVE.clear();
        LAST.clear();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ACTIVE.contains(p.getUUID())) {
            return;
        }
        e.setCanceled(true);
        if (e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) {
            show(p, e.getPos(), null, BLOCK);
        }
    }

    /** Filet : un cassage qui n'est pas passé par le clic (mods) est refusé aussi. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && ACTIVE.contains(p.getUUID())) {
            e.setCanceled(true);
            show(p, e.getPos(), null, BLOCK);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ACTIVE.contains(p.getUUID())) {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        if (level.getBlockEntity(pos) != null) {
            show(p, pos, ContainerTracker.otherHalf(level, pos), CONTAINER);
        } else if (e.getFace() != null) {
            show(p, pos.relative(e.getFace()), null, BLOCK);
        }
    }

    /** Un seau (ou tout objet utilisé « en l'air » ou sur un liquide) agirait encore sur le monde. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ACTIVE.contains(p.getUUID())) {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        // Le client a pu prévoir l'effet (seau vidé) : lui renvoyer son inventaire.
        p.containerMenu.sendAllDataToRemote();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.getEntity().getUUID();
        ACTIVE.remove(id);
        LAST.remove(id);
        LookupPages.forget(id);
    }

    private static void show(ServerPlayer p, BlockPos pos, @Nullable BlockPos otherHalf, Set<ActionType> types) {
        int tick = p.server.getTickCount();
        Last last = LAST.get(p.getUUID());
        // Un bouton maintenu renvoie le même clic : une seule réponse par demi-seconde.
        if (last != null && last.pos().equals(pos) && tick - last.tick() < 10) {
            return;
        }
        BlockPos at = pos.immutable();
        BlockPos other = otherHalf == null ? at : otherHalf.immutable();
        LAST.put(p.getUUID(), new Last(at, tick));
        LongOpenHashSet regions = new LongOpenHashSet();
        regions.add(Regions.key(at.getX(), at.getZ()));
        regions.add(Regions.key(other.getX(), other.getZ()));
        long now = System.currentTimeMillis();
        long from = now - ActionLogConfig.RETENTION_DAYS.get() * 86_400_000L;
        StoreQuery query = new StoreQuery(p.level().dimension().location().toString(), from, now + 60_000, regions,
                r -> types.contains(r.type()) && (here(at, r.x(), r.y(), r.z()) || here(other, r.x(), r.y(), r.z())));
        LookupCommands.run(p.createCommandSourceStack(), query,
                Texts.tr("actionlog.inspect.no_history", at.getX(), at.getY(), at.getZ()));
    }

    private static boolean here(BlockPos pos, int x, int y, int z) {
        return pos.getX() == x && pos.getY() == y && pos.getZ() == z;
    }
}
