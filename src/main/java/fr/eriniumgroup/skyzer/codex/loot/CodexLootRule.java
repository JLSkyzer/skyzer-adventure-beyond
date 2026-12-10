package fr.eriniumgroup.skyzer.codex.loot;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * Une règle de {@code codex_loot.json} : vraie si la table correspond à un motif <b>ou</b> si l'origine est dans une
 * pièce d'une structure listée ({@code #tag} admis) ; {@code only_chests} exige une table de coffre.
 */
public record CodexLootRule(List<String> tables, List<String> structures, boolean onlyChests, double chance,
                            Map<String, Integer> collections) {

    public boolean allows(ResourceLocation table) {
        return !onlyChests || isChest(table);
    }

    public boolean matchesTable(ResourceLocation table) {
        if (!allows(table)) {
            return false;
        }
        for (String pattern : tables) {
            if (LootGlob.matches(pattern, table)) {
                return true;
            }
        }
        return false;
    }

    static boolean isChest(ResourceLocation table) {
        String path = table.getPath();
        return path.startsWith("chests/") || path.contains("/chests/");
    }
}
