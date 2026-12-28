package fr.eriniumgroup.skyzer.essentials.afk;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Joueurs loin de leur clavier : un signe dans la liste des joueurs. Tourner la tête suffit à revenir ; se faire porter par l'eau, non. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class AfkService {

    private static final class State {
        float yaw, pitch;
        int slot;
        long activeTick;
        boolean away;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private AfkService() {}

    public static boolean isAway(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.away;
    }

    private static void set(ServerPlayer p, State s, boolean away) {
        if (s.away != away) {
            s.away = away;
            p.refreshTabListName();
            p.sendSystemMessage(Texts.tr(away ? "essentials.afk.on" : "essentials.afk.off"));
        }
    }

    private static State state(ServerPlayer p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> {
            State s = new State();
            s.activeTick = p.server.getTickCount();
            look(p, s);
            return s;
        });
    }

    private static boolean look(ServerPlayer p, State s) {
        boolean moved = s.yaw != p.getYRot() || s.pitch != p.getXRot() || s.slot != p.getInventory().selected;
        s.yaw = p.getYRot();
        s.pitch = p.getXRot();
        s.slot = p.getInventory().selected;
        return moved;
    }

    /** Ce joueur vient de faire quelque chose. */
    public static void active(ServerPlayer p) {
        State s = state(p);
        s.activeTick = p.server.getTickCount();
        set(p, s, false);
    }

    /** Appelé à chaque seconde ; {@code limit} en ticks, 0 : jamais absent tout seul. */
    public static void check(ServerPlayer p, long limit) {
        State s = state(p);
        if (look(p, s)) {
            active(p);
        } else if (limit > 0 && !s.away && p.server.getTickCount() - s.activeTick >= limit) {
            set(p, s, true);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.getServer().getTickCount() % 20 == 0) {
            long limit = EssentialsConfig.AFK_MINUTES.get() * 1200L;
            e.getServer().getPlayerList().getPlayers().forEach(p -> check(p, limit));
        }
    }

    @SubscribeEvent
    public static void onChat(ServerChatEvent e) {
        active(e.getPlayer());
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.connection != null && isAway(p)) {
            active(p);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        STATES.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTab(PlayerEvent.TabListNameFormat e) {
        if (e.getEntity() instanceof ServerPlayer p && isAway(p)) {
            Component name = e.getDisplayName() == null ? p.getDisplayName() : e.getDisplayName();
            e.setDisplayName(Component.empty().append(name).append(" ").append(Texts.tr("essentials.afk.tag").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("afk").requires(Perms.command("afk", true)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            State s = state(p);
            look(p, s);
            s.activeTick = p.server.getTickCount();
            set(p, s, !s.away);
            return 1;
        }));
    }
}
