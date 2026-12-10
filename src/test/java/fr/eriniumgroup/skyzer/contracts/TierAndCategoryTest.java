package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategories;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategory;
import fr.eriniumgroup.skyzer.contracts.category.DrawContext;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.reputation.TierMath;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class TierAndCategoryTest {

    @Test
    void seuils() {
        long[] t = TierMath.thresholdsOf(List.of(0L, 500L, 2000L));
        assertArrayEquals(new long[]{500, 2000}, t);
        assertEquals(OptionalLong.of(500), TierMath.nextThreshold(0, t));
        assertEquals(OptionalLong.of(2000), TierMath.nextThreshold(500, t));
        assertEquals(OptionalLong.empty(), TierMath.nextThreshold(2000, t));
        assertThrows(IllegalArgumentException.class, () -> TierMath.thresholdsOf(List.of(10L)));
        assertThrows(IllegalArgumentException.class, () -> TierMath.thresholdsOf(List.of(0L, 5L, 5L)));
    }

    @Test
    void doublonRefuse() {
        ContractCategory c = new ContractCategory() {
            public String id() {
                return "essai_unitaire";
            }

            public boolean unlocked(ServerPlayer player) {
                return false;
            }

            public int count(ContractPeriod period) {
                return 0;
            }

            public Optional<ContractDraft> draw(DrawContext context) {
                return Optional.empty();
            }

            public LocalizedText title() {
                return LocalizedText.literal("Essai", "Test");
            }
        };
        ContractCategories.register(c);
        assertThrows(IllegalArgumentException.class, () -> ContractCategories.register(c));
    }
}
