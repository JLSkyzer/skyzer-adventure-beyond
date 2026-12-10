package fr.eriniumgroup.skyzer.chronicles;

import java.util.List;

/** Bilan d'un chargement des définitions. */
public record LoadReport(int groups, int chapters, int quests, int rewardTables, List<String> errors, List<String> warnings) {
}
