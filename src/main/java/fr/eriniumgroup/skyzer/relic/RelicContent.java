package fr.eriniumgroup.skyzer.relic;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Les onze objets reliques. */
public final class RelicContent {

    private static final Map<RelicType, RegistryObject<Item>> ITEMS = new EnumMap<>(RelicType.class);

    static {
        for (RelicType type : RelicType.values()) {
            ITEMS.put(type, ModRegistries.ITEMS.register(type.id(), () -> new RelicItem(type)));
        }
    }

    private RelicContent() {}

    public static Item item(RelicType type) {
        return ITEMS.get(type).get();
    }

    public static List<Item> all() {
        return ITEMS.values().stream().map(RegistryObject::get).toList();
    }

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
