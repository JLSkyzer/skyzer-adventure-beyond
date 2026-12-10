package fr.eriniumgroup.skyzer.messenger.upgrade;

import fr.eriniumgroup.skyzer.messenger.TerminalCaps;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UpgradeMathTest {

    private static final UpgradeSettings S =
            new UpgradeSettings(new double[]{1.5, 2.0, 3.0}, new int[]{18, 27, 36}, 9, 4, 50);

    private static Map.Entry<UpgradeEffect, Integer> one(UpgradeKind k, int level) {
        return Map.entry(UpgradeEffect.tier(k, level), 1);
    }

    @Test
    void sansAmelioration() {
        assertEquals(new TerminalCaps(1, 9, 1.0, 100), UpgradeMath.caps(List.of(), S));
    }

    @Test
    void vitesseLePlusHautPalier() {
        assertEquals(3.0, UpgradeMath.caps(List.of(one(UpgradeKind.SPEED, 1), one(UpgradeKind.SPEED, 3)), S).speedMultiplier());
    }

    @Test
    void soutePalier2() {
        assertEquals(27, UpgradeMath.caps(List.of(one(UpgradeKind.CARGO, 2)), S).cargoStacks());
    }

    @Test
    void essaimPlafonne() {
        UpgradeEffect swarm = UpgradeEffect.tier(UpgradeKind.SWARM, 1);
        assertEquals(4, UpgradeMath.caps(List.of(Map.entry(swarm, 5)), S).messengers());
        assertEquals(3, UpgradeMath.caps(List.of(Map.entry(swarm, 1), Map.entry(swarm, 1)), S).messengers());
    }

    @Test
    void sautDimensionnel() {
        assertEquals(50, UpgradeMath.caps(List.of(one(UpgradeKind.DIM_JUMP, 1)), S).interDimPercent());
    }

    @Test
    void ultimesDeM15() {
        UpgradeEffect speed = new UpgradeEffect(UpgradeKind.SPEED, 4, s -> s.speedMultipliers()[2] * 1.5);
        UpgradeEffect cargo = new UpgradeEffect(UpgradeKind.CARGO, 4, s -> s.cargoStacks()[2] + 9);
        UpgradeEffect jump = new UpgradeEffect(UpgradeKind.DIM_JUMP, 4, s -> 0);
        TerminalCaps c = UpgradeMath.caps(List.of(one(UpgradeKind.SPEED, 3), Map.entry(speed, 1), Map.entry(cargo, 1),
                one(UpgradeKind.DIM_JUMP, 1), Map.entry(jump, 1)), S);
        assertEquals(new TerminalCaps(1, 45, 4.5, 0), c);
    }

    @Test
    void plusHautNiveauGagne() {
        UpgradeEffect cargo = new UpgradeEffect(UpgradeKind.CARGO, 4, s -> s.cargoStacks()[2] + 9);
        assertEquals(45, UpgradeMath.caps(List.of(Map.entry(cargo, 1), one(UpgradeKind.CARGO, 1)), S).cargoStacks());
    }
}
