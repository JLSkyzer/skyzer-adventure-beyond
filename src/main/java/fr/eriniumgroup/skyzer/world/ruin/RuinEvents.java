package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

/**
 * Exploration et pillage. Pillent : ouvrir un conteneur d'une Ruine, ou y casser un bloc (faux joueurs compris, sous
 * l'UUID qu'ils portent). Un entonnoir n'est pas un joueur. Priorité la plus basse : une action refusée ailleurs ne
 * compte pas.
 */
public final class RuinEvents {

    private static final int EXPLORE_EVERY = 40;

    private RuinEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseBlock() == Event.Result.DENY || !(event.getEntity() instanceof ServerPlayer p)
                || p.isSpectator() || p.isCreative()) {
            return;
        }
        // accroupi avec un objet en main, le bloc ne s'ouvre pas
        if (p.isSecondaryUseActive() && (!p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty())) {
            return;
        }
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        if (level.getBlockEntity(pos) instanceof Container) {
            RuinKey.at(level, pos).ifPresent(key -> pillage(level, key, p));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || p.isCreative()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        RuinKey.at(level, event.getPos()).ifPresent(key -> pillage(level, key, p));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
                || p.tickCount % EXPLORE_EVERY != 0 || p.isSpectator()) {
            return;
        }
        RuinKey.at(p.serverLevel(), p.blockPosition()).ifPresent(key -> {
            // chaque joueur la découvre pour lui, même déjà explorée par un autre
            if (RuinTracker.get(p.server).discover(key, p.getUUID())) {
                QuestEvents.fire(p, QuestEvent.RUIN_FOUND);
            }
            RuinAwakening.visit(key, p);
        });
    }

    /** Marque le joueur (et son équipe) comme pillard de cette Ruine. */
    public static void pillage(ServerLevel level, RuinKey key, ServerPlayer p) {
        RuinTracker tracker = RuinTracker.get(level.getServer());
        long now = level.getGameTime();
        boolean added = tracker.markPillaged(key, p.getUUID(), now);
        UUID team = TeamResolvers.active().teamOf(p.getUUID());
        if (!team.equals(p.getUUID())) {
            tracker.markPillaged(key, team, now);
        }
        if (added) {
            MinecraftForge.EVENT_BUS.post(new RuinPillagedEvent(level, key, p));
        }
    }

    /** Ce joueur, ou son équipe, a-t-il pillé cette Ruine ? */
    public static boolean isPillager(RuinTracker tracker, RuinKey key, UUID player) {
        return tracker.isPillager(key, player) || tracker.isPillager(key, TeamResolvers.active().teamOf(player));
    }
}
