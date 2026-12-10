package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.chronicles.editor.EditorValidation;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTableEntry;
import fr.eriniumgroup.skyzer.chronicles.objective.CheckboxObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.CommandObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveKeys;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.economy.reward.CommandReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.XpReward;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ChronicleSafetyTest {

    private static ChronicleDefinitions withTable(Reward reward) {
        RewardTable t = new RewardTable("t", LocalizedText.literal("t", "t"),
                List.of(new RewardTableEntry(1, List.of(reward))));
        return new ChronicleDefinitions(Map.of(), Map.of(), Map.of(), Map.of(), Map.of("t", t));
    }

    @Test
    void sansEtreOperateurAucuneEcritureAutourDUneCommande() {
        List<Reward> command = List.of(new CommandReward("op x"));
        List<Reward> table = List.of(new RewardTableReward("t", 1));
        List<Reward> xp = List.of(new XpReward(1, 0));
        ChronicleDefinitions defs = withTable(new CommandReward("op x"));
        // inchangée, retirée, par une table, par une table absente
        for (List<Reward> before : List.of(command, table, List.<Reward>of(new RewardTableReward("absente", 1)))) {
            assertThrows(EditorValidation.Refusal.class, () -> EditorValidation.commands(false, defs, before, before));
            assertThrows(EditorValidation.Refusal.class, () -> EditorValidation.commands(false, defs, before, xp));
            assertThrows(EditorValidation.Refusal.class, () -> EditorValidation.commands(false, defs, xp, before));
            assertDoesNotThrow(() -> EditorValidation.commands(true, defs, before, before));
        }
        assertDoesNotThrow(() -> EditorValidation.commands(false, withTable(new XpReward(1, 0)), table, xp));
    }

    @Test
    void lesCompteursSuiventLeursObjectifs() {
        Objective a = new CheckboxObjective(Optional.of("a"), Optional.empty());
        Objective b = new CommandObjective(Optional.empty(), Optional.empty());
        QuestProgress p = new QuestProgress();
        // données d'avant les clés : lues par rang
        p.counters = new long[] {1, 0};
        p.align(ObjectiveKeys.of(List.of(a, b)));
        p.hold(0);
        p.align(ObjectiveKeys.of(List.of(b, a)));
        assertArrayEquals(new long[] {0, 1}, p.counters);
        assertTrue(p.held(1));
        p.rename(Map.of("a", "z"));
        p.align(List.of("z", "neuf"));
        assertArrayEquals(new long[] {1, 0}, p.counters);
        assertTrue(p.held(0));
    }

    @Test
    void deuxObjectifsIdentiquesGardentDesClesDistinctes() {
        Objective box = new CheckboxObjective(Optional.empty(), Optional.empty());
        assertEquals(2, ObjectiveKeys.of(List.of(box, box)).stream().distinct().count());
    }
}
