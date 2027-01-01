package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.objective.EventObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.codex.daily.DailyData;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.UUID;

/** Le mod annonce ici ce qui vient de réussir ; les objectifs « événement » avancent. */
public final class QuestEvents {

    private QuestEvents() {}

    public static void fire(@Nullable ServerPlayer p, QuestEvent event) {
        if (p != null && ChroniclesConfig.enabled()) {
            ChroniclesService.get(p.server).addProgress(p, ObjectiveType.EVENT, event,
                    o -> ((EventObjective) o).event() == event, 1);
        }
    }

    public static void fire(MinecraftServer server, UUID player, QuestEvent event) {
        fire(server.getPlayerList().getPlayer(player), event);
    }

    /** Combien de fois c'est déjà arrivé, pour ce dont le mod garde la trace. */
    static long already(ServerPlayer p, QuestEvent event) {
        UUID id = p.getUUID();
        return switch (event) {
            case CREW_JOINED -> CrewService.get(p.server).of(id).isPresent() ? 1 : 0;
            case DOMAIN_CREATED -> DomainService.get(p.server).homesOf(id).isEmpty() ? 0 : 1;
            case CODEX_READ -> CodexService.get(p.server).readOf(id).size();
            case CONTRACT_DONE -> ContractService.get(p.server).completed(id);
            case DAILY_CLAIMED -> DailyData.get(p.server).entry(id).best() > 0 ? 1 : 0;
            case CITY_QUARTER -> QuarterProgress.get(p.server).peek(id).everDone.size();
            case CITY_BOSS -> QuarterProgress.get(p.server).peek(id).bossDefeats;
            default -> 0;
        };
    }
}
