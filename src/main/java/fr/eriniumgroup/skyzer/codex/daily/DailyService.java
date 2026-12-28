package fr.eriniumgroup.skyzer.codex.daily;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.codex.CodexNetwork;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.reward.EclatsReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** La récompense de connexion : décidée ici, sur le thread serveur. */
public final class DailyService {

    public enum DailyResult { OK, ALREADY_CLAIMED, CLOCK_BACK, DISABLED, UNAVAILABLE }

    private static volatile Clock clock = Clock.systemUTC();

    private final MinecraftServer server;

    private DailyService(MinecraftServer server) {
        this.server = server;
    }

    public static DailyService get(MinecraftServer server) {
        return new DailyService(server);
    }

    public static void setClockForTest(@Nullable Clock test) {
        clock = test == null ? Clock.systemUTC() : test;
    }

    private static long today(Instant now) {
        return DailyPeriod.dayKey(now, DailyConfig.zone(), DailyConfig.resetTime());
    }

    private static long nextReset(Instant now) {
        return DailyPeriod.nextReset(now, DailyConfig.zone(), DailyConfig.resetTime()).toEpochMilli();
    }

    /** Le prochain changement de jour, ou la fin du verrou de la dernière réclamation si elle est plus tardive. */
    private long millisToReset(UUID player, Instant now) {
        long next = Math.max(nextReset(now), DailyData.get(server).entry(player).nextReset());
        return Math.max(1_000, next - now.toEpochMilli());
    }

    private ClaimPlan plan(UUID player, Instant now) {
        DailyRewards r = DailyConfig.rewards();
        DailyData.Entry entry = DailyData.get(server).entry(player);
        ClaimPlan plan = DailyStreak.plan(entry.state(), today(now), r.cycle(), r.missPolicy(), r.tierLength());
        return DailyStreak.locked(plan, entry.state(), r.cycle(), now.toEpochMilli(), entry.nextReset());
    }

    public boolean claimable(UUID player) {
        return CodexConfig.dailyEnabled() && plan(player, clock.instant()).outcome() == ClaimOutcome.OK;
    }

    /** État enregistré puis récompenses remises, dans le même appel : jamais deux fois le même jour. */
    public DailyResult claim(ServerPlayer p) {
        if (!CodexConfig.dailyEnabled() || !Guard.realPlayer(p) || !p.isAlive()) {
            return DailyResult.DISABLED;
        }
        Instant now = clock.instant();
        long today = today(now);
        DailyData data = DailyData.get(server);
        DailyData.Entry entry = data.entry(p.getUUID());
        ClaimPlan plan = plan(p.getUUID(), now);
        if (plan.outcome() != ClaimOutcome.OK) {
            return plan.outcome() == ClaimOutcome.CLOCK_BACK ? DailyResult.CLOCK_BACK : DailyResult.ALREADY_CLAIMED;
        }
        List<Reward> rewards = DailyConfig.rewards().days().get(plan.index());
        for (Reward r : rewards) {
            if (!r.available(server)) {
                SkyzerBeyond.LOGGER.error("[Daily] day {}: reward '{}' unavailable", plan.index() + 1,
                        r.type());
                return DailyResult.UNAVAILABLE;
            }
        }
        int streak = entry.state().equals(StreakState.NONE) || plan.streakBroken() ? 1 : entry.streak() + 1;
        data.put(p.getUUID(), new DailyData.Entry(new StreakState(today, plan.index()), streak,
                Math.max(streak, entry.best()), nextReset(now)));
        RewardGranter.grant(p, rewards, "daily:" + today);
        sendStatus(p, false);
        QuestEvents.fire(p, QuestEvent.DAILY_CLAIMED);
        return DailyResult.OK;
    }

    /** Essais (critère 30) : la dernière réclamation date d'il y a {@code daysAgo} jours de jeu. */
    public void setLastClaimDaysAgo(UUID player, int daysAgo) {
        DailyData data = DailyData.get(server);
        DailyData.Entry e = data.entry(player);
        int index = Math.max(0, e.state().lastIndex());
        data.put(player, new DailyData.Entry(new StreakState(today(clock.instant()) - daysAgo, index),
                Math.max(1, e.streak()), Math.max(1, e.best())));
    }

    /** Prévient le client (Autel, toast). */
    public void sendStatus(ServerPlayer p, boolean toast) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        boolean enabled = CodexConfig.dailyEnabled();
        CodexNetwork.dailyStatus(p, claimable(p.getUUID()), enabled ? millisToReset(p.getUUID(), clock.instant()) : 0,
                toast);
    }

    /** Ce qui change après une réclamation (aussi dans la vue complète). */
    public JsonObject progress(UUID player) {
        Instant now = clock.instant();
        long today = today(now);
        DailyData.Entry entry = DailyData.get(server).entry(player);
        ClaimPlan plan = plan(player, now);
        boolean current = !entry.state().equals(StreakState.NONE)
                && (entry.state().lastClaimDay() >= today - 1 || now.toEpochMilli() < entry.nextReset());
        JsonObject o = new JsonObject();
        o.addProperty("claimable", CodexConfig.dailyEnabled() && plan.outcome() == ClaimOutcome.OK);
        o.addProperty("claimedToday", plan.outcome() != ClaimOutcome.OK);
        o.addProperty("streak", current ? entry.streak() : 0);
        o.addProperty("best", entry.best());
        o.addProperty("today", plan.index());
        o.addProperty("broken", plan.streakBroken());
        o.addProperty("millisToReset", millisToReset(player, now));
        return o;
    }

    /** État d'ouverture de l'écran : la progression et tout le cycle (56 jours au plus). */
    public JsonObject view(ServerPlayer p) {
        JsonObject o = progress(p.getUUID());
        DailyRewards rewards = DailyConfig.rewards();
        o.addProperty("tierLength", rewards.tierLength());
        o.addProperty("missPolicy", rewards.missPolicy().name().toLowerCase(Locale.ROOT));
        Locale locale = Money.locale(p);
        JsonArray days = new JsonArray();
        for (int i = 0; i < rewards.cycle(); i++) {
            JsonArray day = new JsonArray();
            for (Reward r : rewards.days().get(i)) {
                day.add(entry(r, locale));
            }
            days.add(day);
        }
        o.add("days", days);
        return o;
    }

    private static JsonObject entry(Reward r, Locale locale) {
        JsonObject o = new JsonObject();
        ItemStack icon = r.icon();
        Component text = r.describe(locale);
        if (!(r instanceof EclatsReward) && !icon.isEmpty()) {
            o.add("item", WebJson.item(icon));
        }
        o.add("text", WebJson.text(text));
        o.addProperty("kind", r.type());
        return o;
    }
}
