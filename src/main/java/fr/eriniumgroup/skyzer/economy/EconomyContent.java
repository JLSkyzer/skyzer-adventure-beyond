package fr.eriniumgroup.skyzer.economy;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/** Registres de l'économie : les 9 objets monnaie. */
public final class EconomyContent {

    public static final Map<Denomination, RegistryObject<CurrencyItem>> CURRENCY = new EnumMap<>(Denomination.class);
    public static final TagKey<Item> CURRENCY_TAG = TagKey.create(Registries.ITEM, SkyzerBeyond.id("currency"));

    static {
        for (Denomination d : Denomination.values()) {
            CURRENCY.put(d, ModRegistries.ITEMS.register(d.id(), () -> new CurrencyItem(d)));
        }
    }

    private EconomyContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
