package fr.eriniumgroup.skyzer.contracts.draw;

import fr.eriniumgroup.skyzer.contracts.gen.DifficultyConfig;
import fr.eriniumgroup.skyzer.contracts.gen.PoolTarget;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;

/** Difficulté et quantités à partir de la profondeur de recette et de la rareté (§11.2). */
public final class DifficultyScale {

    private DifficultyScale() {}

    public static Difficulty ofDepth(int depth) {
        return depth <= 1 ? Difficulty.EASY : depth <= 3 ? Difficulty.MEDIUM : Difficulty.HARD;
    }

    public static int effectiveDepth(DifficultyConfig c, int depth, String rarity, boolean lootOnly) {
        return depth + Math.max(c.rarityDepthBonus().getOrDefault(rarity, 0), lootOnly ? c.lootOnlyDepthBonus() : 0);
    }

    public static long quantity(DifficultyConfig c, PoolTarget t, ContractType type, ContractPeriod p) {
        if (t.kind() == TargetKind.ENTITY) {
            return t.boss() ? 1 : p == ContractPeriod.DAILY ? c.huntDaily() : c.huntWeekly();
        }
        if (t.kind() != TargetKind.ITEM) {
            return 1;
        }
        Integer override = c.itemOverrides().get(t.id());
        long base = override != null ? override : c.dailyByDepth().get(Math.max(0, Math.min(t.depth(), 4)));
        long scaled = Math.max(1, Math.round(base * c.modMultipliers().getOrDefault(t.namespace(), 1.0)));
        return p == ContractPeriod.WEEKLY ? scaled * c.weeklyMultiplier() : scaled;
    }
}
