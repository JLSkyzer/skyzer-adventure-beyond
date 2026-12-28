package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.CityNetwork;
import fr.eriniumgroup.skyzer.space.city.bridge.BridgeService;
import fr.eriniumgroup.skyzer.space.city.event.ResonanceEvent;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Seul point d'entrée d'une réussite de quartier : récompense et progression dans le même tick. */
public final class QuarterRewards {

    private QuarterRewards() {}

    public static long cooldownMs() {
        return CityConfig.QUARTER_COOLDOWN_MINUTES.get() * 60_000L;
    }

    /** Le bonus de la Résonance en cours sur ce quartier, pas encore pris par ce joueur. */
    public static boolean bonusUnused(QuarterProgress progress, UUID player, Quarter q) {
        String id = ResonanceEvent.currentFor(q);
        return id != null && !id.equals(progress.peek(player).resonanceUsed);
    }

    /** Vrai si le joueur peut tenter le quartier maintenant. */
    public static boolean available(ServerPlayer p, Quarter q) {
        return available(p.server, p.getUUID(), q);
    }

    /** Même question pour un joueur absent. */
    public static boolean available(MinecraftServer server, UUID player, Quarter q) {
        QuarterProgress progress = QuarterProgress.get(server);
        long now = System.currentTimeMillis();
        QuarterProgress.Entry e = progress.peek(player);
        return now >= e.lockedUntil(q)
                && QuarterRules.available(now, e.lastSuccess(q), cooldownMs(), bonusUnused(progress, player, q));
    }

    public static void succeed(ServerPlayer p, Quarter q) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        QuarterProgress progress = QuarterProgress.get(p.server);
        boolean bonus = bonusUnused(progress, p.getUUID(), q);
        // garde-fou commun : jamais deux récompenses dans le même délai, quel que soit le défi qui appelle
        if (!QuarterRules.available(System.currentTimeMillis(), progress.peek(p.getUUID()).lastSuccess(q), cooldownMs(),
                bonus)) {
            return;
        }
        boolean first = !progress.peek(p.getUUID()).everDone.contains(q);
        progress.succeed(p.getUUID(), q, System.currentTimeMillis(), bonus ? ResonanceEvent.currentFor(q) : null);
        CityFiles.Rewards rewards = CityFiles.rewards(q);
        List<Reward> give = new ArrayList<>(first ? rewards.first() : rewards.repeat());
        if (bonus) {
            give.addAll(CityFiles.resonanceBonus());
        }
        RewardGranter.grant(p, give, "city:" + q.id());
        completeQuest(p, "cite_" + q.id());
        QuestEvents.fire(p, QuestEvent.CITY_QUARTER);
        light(p.server.getLevel(SkyzerDimensions.FROZEN_CITY), q);
        CityNetwork.toast(p, Texts.tr("city.toast.quarter"), Texts.tr("city.quarter." + q.id()),
                new ItemStack(Items.LANTERN));
        p.sendSystemMessage(Texts.tr("city.quarter.done", Texts.tr("city.quarter." + q.id())));
    }

    public static void completeQuest(ServerPlayer p, String quest) {
        ChroniclesService.get(p.server).completeCommandObjective(p, quest, "0");
    }

    /**
     * Ce que ce joueur a déjà réussi compte dans les Chroniques de son équipe du moment : changer d'Équipage ne bloque
     * pas la suite.
     */
    public static void refresh(ServerPlayer p) {
        QuarterProgress.Entry done = QuarterProgress.get(p.server).peek(p.getUUID());
        for (Quarter q : done.everDone) {
            completeQuest(p, "cite_" + q.id());
        }
        if (done.bossDefeats > 0) {
            completeQuest(p, "cite_echo");
        }
    }

    /** Au changement d'équipe, et quand l'équipe ouvre la suite en arrivant dans la Cité. */
    public static void follow() {
        ChroniclesService.addListener(new ChroniclesService.Listener() {
            @Override
            public void teamChanged(MinecraftServer server, UUID player) {
                ServerPlayer p = server.getPlayerList().getPlayer(player);
                if (p != null) {
                    refresh(p);
                }
            }

            @Override
            public void completed(MinecraftServer server, UUID teamKey, Quest quest) {
                if (quest.id().equals("cite_arrivee")) {
                    TeamResolvers.active().onlineMembers(server, teamKey).forEach(QuarterRewards::refresh);
                }
            }
        });
    }

    /** Lanternes du quartier allumées pour tous pendant {@code lamps_lit_minutes}. */
    public static void light(@Nullable ServerLevel city, Quarter q) {
        if (city == null) {
            return;
        }
        CityState.get(city.getServer()).setLampsLitUntil(q,
                System.currentTimeMillis() + CityConfig.LAMPS_LIT_MINUTES.get() * 60_000L);
        BridgeService.refreshLamps(city, q, true);
    }
}
