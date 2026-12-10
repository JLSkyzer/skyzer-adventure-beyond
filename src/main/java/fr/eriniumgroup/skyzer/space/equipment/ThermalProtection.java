package fr.eriniumgroup.skyzer.space.equipment;

import fr.eriniumgroup.skyzer.space.Space;
import net.minecraft.world.entity.player.Player;

/** Protection thermique donnée par l'Équipement (lue aussi par la tempête de givre de M17). */
public final class ThermalProtection {

    private ThermalProtection() {}

    /** 0 à 3. */
    public static int coldLevel(Player p) {
        return SpaceEquipment.of(p).map(eq -> EquipmentRules.coldLevel(freezeProtected(eq),
                eq.hasModule(ModuleKind.THERMAL), eq.fullSuit(Space.FUSION_SUIT))).orElse(0);
    }

    public static boolean freezeProtected(SpaceEquipment eq) {
        return eq.fullSuit(Space.FREEZE_ARMOR) || (eq.fullSuit(Space.SUITS) && eq.hasModule(ModuleKind.THERMAL));
    }

    public static boolean heatProtected(SpaceEquipment eq) {
        return EquipmentRules.heatProtected(eq.fullSuit(Space.HEAT_ARMOR), eq.fullSuit(Space.SUITS),
                eq.hasModule(ModuleKind.THERMAL));
    }
}
