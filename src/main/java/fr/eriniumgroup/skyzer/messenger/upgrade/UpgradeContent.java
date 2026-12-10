package fr.eriniumgroup.skyzer.messenger.upgrade;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Les huit objets d'amélioration des Messagers. */
public final class UpgradeContent {

    public static final RegistryObject<Item> SPEED_1 = upgrade("messenger_speed_upgrade_1", UpgradeKind.SPEED, 1, 1);
    public static final RegistryObject<Item> SPEED_2 = upgrade("messenger_speed_upgrade_2", UpgradeKind.SPEED, 2, 1);
    public static final RegistryObject<Item> SPEED_3 = upgrade("messenger_speed_upgrade_3", UpgradeKind.SPEED, 3, 1);
    public static final RegistryObject<Item> CARGO_1 = upgrade("messenger_cargo_upgrade_1", UpgradeKind.CARGO, 1, 1);
    public static final RegistryObject<Item> CARGO_2 = upgrade("messenger_cargo_upgrade_2", UpgradeKind.CARGO, 2, 1);
    public static final RegistryObject<Item> CARGO_3 = upgrade("messenger_cargo_upgrade_3", UpgradeKind.CARGO, 3, 1);
    public static final RegistryObject<Item> SWARM = upgrade("messenger_swarm_upgrade", UpgradeKind.SWARM, 1, 16);
    public static final RegistryObject<Item> DIM_JUMP = upgrade("messenger_dimensional_jump_upgrade", UpgradeKind.DIM_JUMP, 1, 1);

    private UpgradeContent() {}

    public static List<RegistryObject<Item>> all() {
        return List.of(SPEED_1, SPEED_2, SPEED_3, CARGO_1, CARGO_2, CARGO_3, SWARM, DIM_JUMP);
    }

    private static RegistryObject<Item> upgrade(String id, UpgradeKind kind, int level, int stack) {
        RegistryObject<Item> item = ModRegistries.ITEMS.register(id,
                () -> new UpgradeItem(kind, new Item.Properties().stacksTo(stack)));
        MessengerUpgrades.register(item, UpgradeEffect.tier(kind, level));
        return item;
    }

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
