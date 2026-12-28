package fr.eriniumgroup.skyzer.space.city.boss;

import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.relic.RelicContent;
import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.space.city.CityNetwork;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterRewards;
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

    public static void defeated(MinecraftServer server, UUID id) {
        QuarterProgress progress = QuarterProgress.get(server);
        boolean first = progress.recordBossDefeat(id, System.currentTimeMillis());
        @Nullable ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p == null) {
            progress.addPending(id, "chronicle:" + QUEST);
            return;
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
