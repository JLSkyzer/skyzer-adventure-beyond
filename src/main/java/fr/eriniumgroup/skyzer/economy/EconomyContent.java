package fr.eriniumgroup.skyzer.economy;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

import fr.eriniumgroup.skyzer.economy.borne.*;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;

import java.util.EnumMap;
import java.util.Map;

/** Registres de l'économie : les 9 objets monnaie. */
public final class EconomyContent {

    public static final Map<Denomination, RegistryObject<CurrencyItem>> CURRENCY = new EnumMap<>(Denomination.class);
    public static final TagKey<Item> CURRENCY_TAG = TagKey.create(Registries.ITEM, SkyzerBeyond.id("currency"));

    public static final RegistryObject<Block> BORNE = ModRegistries.BLOCKS.register("borne", BorneBlock::create);
    public static final RegistryObject<Item> BORNE_ITEM = ModRegistries.ITEMS.register("borne",
            () -> new BlockItem(BORNE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<BorneBlockEntity>> BORNE_BE = ModRegistries.BLOCK_ENTITIES.register("borne",
            () -> BlockEntityType.Builder.of(BorneBlockEntity::new, BORNE.get()).build(null));
    public static final RegistryObject<MenuType<BorneMenu>> BORNE_MENU = ModRegistries.MENUS.register("borne",
            () -> IForgeMenuType.create((id, inv, buf) -> new BorneMenu(id, inv, buf.readBlockPos())));

    static {
        for (Denomination d : Denomination.values()) {
            CURRENCY.put(d, ModRegistries.ITEMS.register(d.id(), () -> new CurrencyItem(d)));
        }
    }

    private EconomyContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
