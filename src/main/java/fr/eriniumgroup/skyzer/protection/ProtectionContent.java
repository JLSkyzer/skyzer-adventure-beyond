package fr.eriniumgroup.skyzer.protection;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.protection.dev.TestProtectedBlock;
import fr.eriniumgroup.skyzer.protection.dev.TestProtectedBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegistryObject;

/** Contenu de développement : le bloc d'essai n'existe pas dans le jar livré (écart E11). */
public final class ProtectionContent {

    public static RegistryObject<Block> TEST_PROTECTED;
    public static RegistryObject<Item> TEST_PROTECTED_ITEM;
    public static RegistryObject<BlockEntityType<TestProtectedBlockEntity>> TEST_PROTECTED_BE;

    private ProtectionContent() {}

    static void register() {
        if (FMLEnvironment.production) {
            return;
        }
        TEST_PROTECTED = ModRegistries.BLOCKS.register("test_protected", TestProtectedBlock::create);
        TEST_PROTECTED_ITEM = ModRegistries.ITEMS.register("test_protected",
                () -> new BlockItem(TEST_PROTECTED.get(), new Item.Properties()));
        TEST_PROTECTED_BE = ModRegistries.BLOCK_ENTITIES.register("test_protected", () ->
                BlockEntityType.Builder.of(TestProtectedBlockEntity::new, TEST_PROTECTED.get()).build(null));
    }
}
