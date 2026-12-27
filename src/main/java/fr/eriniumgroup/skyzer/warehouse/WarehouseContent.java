package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlock;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlock;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubMenu;
import fr.eriniumgroup.skyzer.warehouse.net.CableBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackItem;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/** Registres de l'Entrepôt. */
public final class WarehouseContent {

    private static final Map<RackTier, RegistryObject<Block>> RACKS = new EnumMap<>(RackTier.class);

    static {
        RACKS.put(RackTier.BASE, block("warehouse_rack", () -> new RackBlock(RackTier.BASE, metal()), b -> new RackItem((RackBlock) b, new Item.Properties())));
    }

    public static final RegistryObject<Block> CABLE = block("warehouse_cable", () -> new CableBlock(metal().strength(0.4F).noOcclusion().sound(WarehouseSounds.CABLE)), WarehouseContent::item);
    public static final RegistryObject<Block> RAIL = block("warehouse_rail", () -> new RailBlock(metal().strength(0.7F).noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> GARAGE = block("warehouse_garage", () -> new GarageBlock(metal().noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> HUB = block("warehouse_hub", () -> new HubBlock(metal().noOcclusion().lightLevel(s -> 7)), WarehouseContent::item);

    public static final RegistryObject<Item> CABLE_ITEM = itemOf("warehouse_cable");
    public static final RegistryObject<Item> RAIL_ITEM = itemOf("warehouse_rail");

    public static final RegistryObject<BlockEntityType<RackBlockEntity>> RACK_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_rack",
            () -> BlockEntityType.Builder.of(RackBlockEntity::new, RACKS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<BlockEntityType<GarageBlockEntity>> GARAGE_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_garage",
            () -> BlockEntityType.Builder.of(GarageBlockEntity::new, GARAGE.get()).build(null));
    public static final RegistryObject<BlockEntityType<HubBlockEntity>> HUB_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_hub",
            () -> BlockEntityType.Builder.of(HubBlockEntity::new, HUB.get()).build(null));

    public static final RegistryObject<MenuType<HubMenu>> HUB_MENU = ModRegistries.MENUS.register("warehouse_hub",
            () -> IForgeMenuType.create((id, inv, buf) -> new HubMenu(id, inv, buf.readBlockPos(), null)));

    private WarehouseContent() {}

    /** Cassable à la main, et toujours récupéré : un bloc de l'Entrepôt ne perd jamais ce qu'il contient. */
    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.6F, 6F).sound(WarehouseSounds.BLOCK);
    }

    private static BlockItem item(Block b) {
        return new BlockItem(b, new Item.Properties());
    }

    private static RegistryObject<Block> block(String id, Supplier<Block> make, Function<Block, Item> item) {
        RegistryObject<Block> b = ModRegistries.BLOCKS.register(id, make);
        ModRegistries.ITEMS.register(id, () -> item.apply(b.get()));
        return b;
    }

    private static RegistryObject<Item> itemOf(String id) {
        return RegistryObject.create(fr.eriniumgroup.skyzer.SkyzerBeyond.id(id), net.minecraftforge.registries.ForgeRegistries.ITEMS);
    }

    public static Block rack(RackTier tier) {
        return RACKS.get(tier).get();
    }

    /** Dans l'ordre de l'onglet créatif. */
    public static List<Block> all() {
        List<Block> out = new java.util.ArrayList<>(List.of(HUB.get(), GARAGE.get(), RAIL.get(), CABLE.get()));
        RACKS.values().forEach(r -> out.add(r.get()));
        return out;
    }

    /** Charge aussi les sons : ils doivent être enregistrés pendant la construction du mod. */
    public static void init() {
        WarehouseSounds.init();
    }
}
