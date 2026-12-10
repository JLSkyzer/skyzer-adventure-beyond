package fr.eriniumgroup.skyzer.messenger.upgrade;

import fr.eriniumgroup.skyzer.messenger.TerminalCaps;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Cumul des améliorations (pur) : pour la vitesse, la soute et le saut dimensionnel, seul l'effet de plus haut niveau
 * présent s'applique ; les essaims s'additionnent, plafonnés.
 */
public final class UpgradeMath {

    private UpgradeMath() {}

    public static TerminalCaps caps(List<Map.Entry<UpgradeEffect, Integer>> effectsWithCount, UpgradeSettings s) {
        Map<UpgradeKind, UpgradeEffect> best = new EnumMap<>(UpgradeKind.class);
        double swarm = 0;
        for (Map.Entry<UpgradeEffect, Integer> e : effectsWithCount) {
            UpgradeEffect fx = e.getKey();
            if (e.getValue() <= 0) {
                continue;
            }
            if (fx.kind() == UpgradeKind.SWARM) {
                swarm += fx.amount().applyAsDouble(s) * e.getValue();
            } else {
                UpgradeEffect cur = best.get(fx.kind());
                if (cur == null || fx.level() > cur.level()) {
                    best.put(fx.kind(), fx);
                }
            }
        }
        int messengers = (int) Math.min(Math.max(1, s.swarmMaxMessengers()), 1 + Math.max(0, Math.floor(swarm)));
        UpgradeEffect cargo = best.get(UpgradeKind.CARGO);
        UpgradeEffect speed = best.get(UpgradeKind.SPEED);
        UpgradeEffect jump = best.get(UpgradeKind.DIM_JUMP);
        int stacks = cargo == null ? s.baseCargoStacks() : Math.max(1, (int) cargo.amount().applyAsDouble(s));
        double mult = speed == null ? 1.0 : speed.amount().applyAsDouble(s);
        int percent = jump == null ? 100 : (int) Math.max(0, Math.min(100, jump.amount().applyAsDouble(s)));
        return new TerminalCaps(messengers, stacks, mult > 0 ? mult : 1.0, percent);
    }
}
