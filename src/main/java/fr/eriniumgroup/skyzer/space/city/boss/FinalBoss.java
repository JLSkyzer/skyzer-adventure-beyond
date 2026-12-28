package fr.eriniumgroup.skyzer.space.city.boss;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.relic.RelicContent;
import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.CityNetwork;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterRewards;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** Défaite personnelle de l'Écho : couronne la première fois, fin des Chroniques, classement. */
public final class FinalBoss {

    public static final String QUEST = "cite_echo";

    private FinalBoss() {}

    /** Appelé par {@code GuardianFight.finish} avant l'enregistrement de la défaite. */
    public static List<ItemStack> extraLoot(MinecraftServer server, UUID player) {
        return QuarterProgress.get(server).peek(player).bossFirstDefeat == 0
                ? List.of(new ItemStack(RelicContent.item(RelicType.ECHO_CROWN))) : List.of();
    }

    /** Attente avant un nouveau butin complet, en millisecondes ; 0 : il est dû. */
    public static long untilFullLoot(MinecraftServer server, UUID player) {
        long last = QuarterProgress.get(server).peek(player).bossLoot;
        return last == 0 ? 0 : Math.max(0, last + CityConfig.BOSS_LOOT_HOURS.get() * 3_600_000L - System.currentTimeMillis());
    }

    /** La table de ce participant : complète une fois par période, réduite ensuite. */
    public static ResourceLocation lootTable(MinecraftServer server, UUID player) {
        return SkyzerBeyond.id(untilFullLoot(server, player) == 0 ? "entities/echo_of_rupture" : "entities/echo_of_rupture_repeat");
    }

    public static void defeated(MinecraftServer server, UUID id) {
        QuarterProgress progress = QuarterProgress.get(server);
        long wait = untilFullLoot(server, id);
        if (wait == 0) {
            progress.markBossLoot(id, System.currentTimeMillis());
        }
        boolean first = progress.recordBossDefeat(id, System.currentTimeMillis());
        @Nullable ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p == null) {
            progress.addPending(id, "chronicle:" + QUEST);
            return;
        }
        if (wait > 0) {
            p.sendSystemMessage(Texts.tr("city.boss.reduced", Formats.duration(wait)));
        }
        QuarterRewards.completeQuest(p, QUEST);
        QuestEvents.fire(p, QuestEvent.CITY_BOSS);
        CityNetwork.toast(p, Texts.tr("city.toast.boss"), net.minecraft.network.chat.Component.translatable("entity.skyzer_beyond.echo_of_rupture"),
                first ? new ItemStack(RelicContent.item(RelicType.ECHO_CROWN)) : ItemStack.EMPTY);
        if (first) {
            server.getPlayerList().broadcastSystemMessage(Texts.tr("city.boss.defeated", p.getDisplayName()), false);
        }
    }
}
