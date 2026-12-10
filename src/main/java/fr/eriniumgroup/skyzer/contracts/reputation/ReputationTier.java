package fr.eriniumgroup.skyzer.contracts.reputation;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.List;

/** Un palier : à partir de {@code min} points, il débloque ses titres et cosmétiques. */
public record ReputationTier(String id, LocalizedText name, long min, List<String> titles, List<String> cosmetics) {}
