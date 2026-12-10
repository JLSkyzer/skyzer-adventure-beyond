package fr.eriniumgroup.skyzer.space.equipment;

import net.minecraft.world.entity.EquipmentSlot;

import javax.annotation.Nullable;

public enum EquipmentSlotKind {
    HEAD(EquipmentSlot.HEAD), CHEST(EquipmentSlot.CHEST), LEGS(EquipmentSlot.LEGS), FEET(EquipmentSlot.FEET),
    MASK(null), HARNESS(null), TANK_A(null), TANK_B(null), MODULE_1(null), MODULE_2(null), MODULE_3(null);

    public static final int SIZE = 11;

    private final EquipmentSlot armor;

    EquipmentSlotKind(EquipmentSlot armor) {
        this.armor = armor;
    }

    public int index() {
        return ordinal();
    }

    @Nullable
    public EquipmentSlot armorSlot() {
        return armor;
    }
}
