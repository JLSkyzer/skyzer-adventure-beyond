package fr.eriniumgroup.skyzer.actionlog.capture;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.PlayerArmorInvWrapper;
import net.minecraftforge.items.wrapper.PlayerInvWrapper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Conteneurs de bloc : un instantané des cases à l'ouverture, la différence à la fermeture (déconnexion comprise,
 * {@code Player.remove} ferme le menu). Un menu ouvert sans clic sur un bloc (sac à dos, {@code /enderchest},
 * {@code /invsee}, entité) n'est pas suivi : il n'a pas de position.
 *
 * <p>Quand plusieurs joueurs regardent le même conteneur, la différence seule accuserait l'un des gestes de l'autre :
 * le mixin {@code ContainerClickMixin} reporte chaque clic dans l'instantané des autres.
 *
 * <p>Fil du serveur uniquement.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class ContainerTracker {

    private record ItemKey(Item item, boolean tagged, int tagHash) {
        static ItemKey of(ItemStack stack) {
            return new ItemKey(stack.getItem(), stack.hasTag(), stack.hasTag() ? stack.getTag().hashCode() : 0);
        }
    }

    private record Click(ResourceKey<Level> dimension, BlockPos pos, int tick) {}

    private record Session(ServerPlayer player, AbstractContainerMenu menu, ResourceKey<Level> dimension, BlockPos pos,
                           BlockPos shared, Map<ItemKey, Integer> baseline) {}

    private static final Map<UUID, Click> CLICKS = new HashMap<>();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    @Nullable
    private static Map<ItemKey, Integer> beforeClick;

    private ContainerTracker() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getUseBlock() == Event.Result.DENY) {
            return;
        }
        if (e.getLevel().getBlockEntity(e.getPos()) == null) {
            CLICKS.remove(p.getUUID());
            return;
        }
        CLICKS.put(p.getUUID(), new Click(e.getLevel().dimension(), e.getPos().immutable(), p.server.getTickCount()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        Click click = CLICKS.remove(p.getUUID());
        if (click == null || p.server.getTickCount() - click.tick() > 1
                || !click.dimension().equals(p.level().dimension())) {
            return;
        }
        ActionLogService.get(p.server).ifPresent(log -> {
            long start = System.nanoTime();
            BlockPos other = otherHalf(p.level(), click.pos());
            BlockPos shared = other != null && other.asLong() < click.pos().asLong() ? other : click.pos();
            SESSIONS.put(p.getUUID(), new Session(p, e.getContainer(), click.dimension(), click.pos(), shared,
                    snapshot(e.getContainer(), p)));
            BlockState state = p.level().getBlockState(click.pos());
            write(log, p, click.dimension(), click.pos(), ActionType.CONTAINER_OPEN,
                    BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1, "");
            log.metrics().add(System.nanoTime() - start);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        Session session = SESSIONS.get(p.getUUID());
        if (session != null && session.menu() == e.getContainer()) {
            SESSIONS.remove(p.getUUID());
            settle(session);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        // La session reste : la fermeture du menu suit la déconnexion.
        CLICKS.remove(e.getEntity().getUUID());
    }

    /** Solde les conteneurs encore ouverts (arrêt du serveur). */
    public static void settleAll(MinecraftServer server) {
        List<Session> open = new ArrayList<>(SESSIONS.values());
        SESSIONS.clear();
        open.stream().filter(s -> s.player().server == server).forEach(ContainerTracker::settle);
    }

    public static void clear() {
        SESSIONS.clear();
        CLICKS.clear();
        beforeClick = null;
    }

    /** L'autre moitié d'un coffre double, ou {@code null}. */
    @Nullable
    public static BlockPos otherHalf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return pos.relative(ChestBlock.getConnectedDirection(state));
        }
        return null;
    }

    /** Appelé par le mixin avant chaque clic de menu ; ne coûte rien tant qu'un conteneur n'est pas partagé. */
    public static void beforeClick(AbstractContainerMenu menu, Player player) {
        beforeClick = null;
        if (SESSIONS.size() < 2 || !(player instanceof ServerPlayer p)) {
            return;
        }
        Session own = SESSIONS.get(p.getUUID());
        if (own != null && own.menu() == menu && SESSIONS.values().stream().anyMatch(s -> sameContainer(own, s))) {
            beforeClick = snapshot(menu, p);
        }
    }

    /** Appelé par le mixin après le clic : le geste est retiré de ce que les autres spectateurs se verront attribuer. */
    public static void afterClick(AbstractContainerMenu menu, Player player) {
        Map<ItemKey, Integer> before = beforeClick;
        beforeClick = null;
        if (before == null || !(player instanceof ServerPlayer p)) {
            return;
        }
        Session own = SESSIONS.get(p.getUUID());
        if (own == null || own.menu() != menu) {
            return;
        }
        Map<ItemKey, Integer> after = snapshot(menu, p);
        Set<ItemKey> keys = new HashSet<>(before.keySet());
        keys.addAll(after.keySet());
        for (ItemKey key : keys) {
            int delta = after.getOrDefault(key, 0) - before.getOrDefault(key, 0);
            if (delta != 0) {
                for (Session other : SESSIONS.values()) {
                    if (sameContainer(own, other)) {
                        other.baseline().merge(key, delta, Integer::sum);
                    }
                }
            }
        }
    }

    private static boolean sameContainer(Session own, Session other) {
        return own != other && own.dimension().equals(other.dimension()) && own.shared().equals(other.shared());
    }

    private static void settle(Session session) {
        ServerPlayer p = session.player();
        ActionLogService.get(p.server).ifPresent(log -> {
            long start = System.nanoTime();
            Map<ItemKey, Integer> now = snapshot(session.menu(), p);
            Set<ItemKey> keys = new HashSet<>(session.baseline().keySet());
            keys.addAll(now.keySet());
            for (ItemKey key : keys) {
                int delta = now.getOrDefault(key, 0) - session.baseline().getOrDefault(key, 0);
                if (delta != 0) {
                    write(log, p, session.dimension(), session.pos(), delta < 0 ? ActionType.ITEM_TAKE : ActionType.ITEM_PUT,
                            BuiltInRegistries.ITEM.getKey(key.item()).toString(), Math.abs(delta),
                            key.tagged() ? "nbt" : "");
                }
            }
            log.metrics().add(System.nanoTime() - start);
        });
    }

    private static void write(ActionLogService log, ServerPlayer p, ResourceKey<Level> dimension, BlockPos pos,
                              ActionType type, String target, int count, String extra) {
        Actors.Actor actor = Actors.of(p);
        log.record(dimension, new ActionRecord(System.currentTimeMillis(), type, pos.getX(), pos.getY(), pos.getZ(),
                actor.id(), actor.name(), target, count, actor.fake() ? "fake" : extra));
    }

    /** Contenu des cases du menu qui ne sont pas celles du joueur (inventaire et coffre de l'End personnel). */
    private static Map<ItemKey, Integer> snapshot(AbstractContainerMenu menu, ServerPlayer p) {
        Map<ItemKey, Integer> out = new HashMap<>();
        for (Slot slot : menu.slots) {
            if (slot.container == p.getInventory() || slot.container == p.getEnderChestInventory() || ofPlayer(slot, p)) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) {
                out.merge(ItemKey.of(stack), stack.getCount(), Integer::sum);
            }
        }
        return out;
    }

    /** Les menus de mods exposent parfois l'inventaire du joueur par un {@code IItemHandler}. */
    private static boolean ofPlayer(Slot slot, ServerPlayer p) {
        if (!(slot instanceof SlotItemHandler s)) {
            return false;
        }
        IItemHandler handler = s.getItemHandler();
        return handler instanceof PlayerMainInvWrapper || handler instanceof PlayerInvWrapper
                || handler instanceof PlayerArmorInvWrapper
                || handler instanceof InvWrapper w && w.getInv() == p.getInventory();
    }
}
