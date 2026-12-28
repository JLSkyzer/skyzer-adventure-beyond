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

    /** Un monstre ordinaire : ses points de vie, plus un cran s'il apparaît rarement. */
    public static Difficulty ofMonster(DifficultyConfig c, double health, double share) {
        int step = health >= c.huntHardHealth() ? 2 : health >= c.huntMediumHealth() ? 1 : 0;
        return Difficulty.values()[Math.min(2, step + (share < c.huntRareShare() ? 1 : 0))];
    }

    public static int effectiveDepth(DifficultyConfig c, int depth, String rarity, boolean lootOnly) {
        return depth + Math.max(c.rarityDepthBonus().getOrDefault(rarity, 0), lootOnly ? c.lootOnlyDepthBonus() : 0);
    }

    public static long quantity(DifficultyConfig c, PoolTarget t, ContractType type, ContractPeriod p) {
        if (t.kind() == TargetKind.ENTITY) {
            int full = p == ContractPeriod.DAILY ? c.huntDaily() : c.huntWeekly();
            return t.boss() ? 1 : switch (t.difficulty()) {
                case EASY -> full;
                case MEDIUM -> Math.max(1, full / 2);
                case HARD -> Math.max(1, full / 5);
            };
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
