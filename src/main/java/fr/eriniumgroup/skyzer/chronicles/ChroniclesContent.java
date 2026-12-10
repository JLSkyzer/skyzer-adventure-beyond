package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.chronicles.book.ChroniclesBookItem;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

/** Objets des Chroniques. */
public final class ChroniclesContent {

    public static final RegistryObject<Item> CHRONICLES_BOOK = ModRegistries.ITEMS.register("chronicles_book",
            () -> new ChroniclesBookItem(new Item.Properties().stacksTo(1)));

    private ChroniclesContent() {}

    public static void init() {}
}
