package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.CityNetwork;
import fr.eriniumgroup.skyzer.space.city.bridge.BridgeService;
import fr.eriniumgroup.skyzer.space.city.event.ResonanceEvent;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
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
        QuarterProgress progress = QuarterProgress.get(p.server);
        long now = System.currentTimeMillis();
        QuarterProgress.Entry e = progress.peek(p.getUUID());
        return now >= e.lockedUntil(q)
                && QuarterRules.available(now, e.lastSuccess(q), cooldownMs(), bonusUnused(progress, p.getUUID(), q));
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
        if (first) {
            completeQuest(p, "cite_" + q.id());
        }
        light(p.server.getLevel(SkyzerDimensions.FROZEN_CITY), q);
        CityNetwork.toast(p, Texts.tr("city.toast.quarter"), Texts.tr("city.quarter." + q.id()),
                new ItemStack(Items.LANTERN));
        p.sendSystemMessage(Texts.tr("city.quarter.done", Texts.tr("city.quarter." + q.id())));
    }

    public static void completeQuest(ServerPlayer p, String quest) {
        ChroniclesService.get(p.server).completeCommandObjective(p, quest, "0");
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
