package fr.eriniumgroup.skyzer.fusion.upgrade;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.messenger.upgrade.MessengerUpgrades;
import fr.eriniumgroup.skyzer.messenger.upgrade.UpgradeEffect;
import fr.eriniumgroup.skyzer.messenger.upgrade.UpgradeItem;
import fr.eriniumgroup.skyzer.messenger.upgrade.UpgradeKind;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Améliorations ultimes des Messagers, sorties de la Fusion : un palier 4 au-dessus des trois d'établi. */
public final class UltimateUpgrades {

    public static final RegistryObject<Item> SPEED = item("messenger_upgrade_speed_ultimate", UpgradeKind.SPEED);
    public static final RegistryObject<Item> CARGO = item("messenger_upgrade_cargo_ultimate", UpgradeKind.CARGO);
    public static final RegistryObject<Item> DIMENSIONAL =
            item("messenger_upgrade_dimensional_ultimate", UpgradeKind.DIM_JUMP);

    private UltimateUpgrades() {}

    private static RegistryObject<Item> item(String name, UpgradeKind kind) {
        return ModRegistries.ITEMS.register(name,
                () -> new UpgradeItem(kind, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    }

    public static void register() {
        MessengerUpgrades.register(SPEED, new UpgradeEffect(UpgradeKind.SPEED, 4, s -> s.speedMultipliers()[2] * 1.5));
        MessengerUpgrades.register(CARGO, new UpgradeEffect(UpgradeKind.CARGO, 4, s -> s.cargoStacks()[2] + 9));
        // saut dimensionnel instantané
        MessengerUpgrades.register(DIMENSIONAL, new UpgradeEffect(UpgradeKind.DIM_JUMP, 4, s -> 0));
    }

    public static List<Item> items() {
        return List.of(SPEED.get(), CARGO.get(), DIMENSIONAL.get());
    }
}
