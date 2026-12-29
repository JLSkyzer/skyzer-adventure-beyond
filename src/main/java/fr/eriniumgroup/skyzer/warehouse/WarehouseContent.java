package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.garage.GarageUpgradeItem;
import fr.eriniumgroup.skyzer.warehouse.craft.*;
import fr.eriniumgroup.skyzer.warehouse.net.TunerItem;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelBlock;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelBlockEntity;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlock;
import fr.eriniumgroup.skyzer.warehouse.garage.GarageBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlock;
import fr.eriniumgroup.skyzer.warehouse.hub.HubBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.hub.HubMenu;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlock;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.port.PortMenu;
import fr.eriniumgroup.skyzer.warehouse.net.CableBlock;
import fr.eriniumgroup.skyzer.warehouse.net.FacadeBlock;
import fr.eriniumgroup.skyzer.warehouse.net.FacadeBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import fr.eriniumgroup.skyzer.warehouse.rack.SpecialShelfBlock;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.LockerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.TankBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.CompactorBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackKitItem;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import fr.eriniumgroup.skyzer.warehouse.rail.LiftBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.PorterDoorBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.RailBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.SlopeBlock;
import fr.eriniumgroup.skyzer.warehouse.rail.StraightRailBlock;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import fr.eriniumgroup.skyzer.warehouse.remote.ChipItem;
import fr.eriniumgroup.skyzer.warehouse.porter.SeatEntity;
import fr.eriniumgroup.skyzer.warehouse.screen.ScreenBlock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import fr.eriniumgroup.skyzer.warehouse.screen.ScreenBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlock;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlock;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteMenu;
import fr.eriniumgroup.skyzer.warehouse.remote.TabletItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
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

    private static final Map<RackTier, RegistryObject<Item>> KITS = new EnumMap<>(RackTier.class);

    static {
        for (RackTier t : RackTier.values()) {
            RACKS.put(t, block(t == RackTier.BASE ? "warehouse_rack" : "warehouse_rack_" + t.id(), () -> new RackBlock(t, metal()), WarehouseContent::shelf));
            if (t != RackTier.BASE) {
                KITS.put(t, ModRegistries.ITEMS.register("warehouse_kit_" + t.id(), () -> new RackKitItem(t, new Item.Properties().stacksTo(16))));
            }
        }
    }

    public static final RegistryObject<Block> LOCKER = block("warehouse_locker", () -> new SpecialShelfBlock(SpecialShelfBlock.Kind.LOCKER, metal()), WarehouseContent::shelf);
    public static final RegistryObject<Block> COMPACTOR = block("warehouse_compactor", () -> new SpecialShelfBlock(SpecialShelfBlock.Kind.COMPACTOR, metal()), WarehouseContent::shelf);
    public static final RegistryObject<Block> TANK = block("warehouse_tank", () -> new SpecialShelfBlock(SpecialShelfBlock.Kind.TANK, metal()), WarehouseContent::shelf);
    /** Hors de tout onglet : un fluide rangé n'est jamais un objet entre les mains de quelqu'un. */
    public static final RegistryObject<Item> DROP = ModRegistries.ITEMS.register("warehouse_drop", () -> new DropItem(new Item.Properties()));
    public static final RegistryObject<Block> CABLE = block("warehouse_cable", () -> new CableBlock(metal().strength(0.4F).noOcclusion().sound(WarehouseSounds.CABLE)), WarehouseContent::item);
    /** Câble derrière une façade : sans objet à lui, il rend le câble et le bloc. */
    public static final RegistryObject<Block> FACADE = ModRegistries.BLOCKS.register("warehouse_facade", () -> new FacadeBlock(metal().noLootTable()));
    public static final RegistryObject<BlockEntityType<FacadeBlockEntity>> FACADE_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_facade",
            () -> BlockEntityType.Builder.of(FacadeBlockEntity::new, FACADE.get()).build(null));
    public static final RegistryObject<Block> RAIL = block("warehouse_rail", () -> new RailBlock(metal().strength(0.7F).noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> SLOPE = block("warehouse_slope", () -> new SlopeBlock(metal().strength(0.7F).noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> LIFT = block("warehouse_lift", () -> new LiftBlock(metal().noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> ONE_WAY = block("warehouse_one_way", () -> new StraightRailBlock(false, metal().strength(0.7F).noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> SIGNAL = block("warehouse_signal", () -> new StraightRailBlock(true, metal().strength(0.7F).noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> DOOR = block("warehouse_door", () -> new PorterDoorBlock(metal().noOcclusion()), b -> new DoubleHighBlockItem(b, new Item.Properties()));
    public static final RegistryObject<Block> GARAGE = block("warehouse_garage", () -> new GarageBlock(metal().noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> HUB = block("warehouse_hub", () -> new HubBlock(metal().noOcclusion().lightLevel(s -> 7)), WarehouseContent::item);

    public static final RegistryObject<Block> PANEL = block("warehouse_panel", () -> new PanelBlock(metal().noOcclusion().lightLevel(s -> 5)), WarehouseContent::item);

    public static final RegistryObject<Block> SCREEN = block("warehouse_wall_screen", () -> new ScreenBlock(metal().noOcclusion().lightLevel(s -> 6)), WarehouseContent::item);
    public static final RegistryObject<BlockEntityType<ScreenBlockEntity>> SCREEN_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_wall_screen",
            () -> BlockEntityType.Builder.of(ScreenBlockEntity::new, SCREEN.get()).build(null));

    /** Place d'un joueur sur un Porteur. */
    public static final RegistryObject<EntityType<SeatEntity>> SEAT = ModRegistries.ENTITY_TYPES.register("warehouse_seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.4F, 0.1F).clientTrackingRange(10).updateInterval(10).fireImmune().noSave().noSummon()
                    .build("warehouse_seat"));

    public static final RegistryObject<Block> IMPORTER = block("warehouse_importer", () -> new PortBlock(false, metal().noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> EXPORTER = block("warehouse_exporter", () -> new PortBlock(true, metal().noOcclusion()), WarehouseContent::item);

    public static final RegistryObject<Block> CRAFT_STATION = block("warehouse_craft_station", () -> new CraftStationBlock(metal().noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> COUPLER = block("warehouse_coupler", () -> new CouplerBlock(metal().noOcclusion()), WarehouseContent::item);
    public static final RegistryObject<Block> OUTPUT = block("warehouse_output", () -> new OutputBlock(metal()), WarehouseContent::item);
    public static final RegistryObject<Block> AUTOMATION = block("warehouse_automation", () -> new AutomationBlock(metal()), WarehouseContent::item);
    public static final RegistryObject<Block> REGISTRAR = block("warehouse_registrar", () -> new RegistrarBlock(metal().noOcclusion().lightLevel(s -> 6)), WarehouseContent::item);
    public static final RegistryObject<Block> REMOTE = block("warehouse_remote", () -> new RemoteBlock(metal().noOcclusion().lightLevel(s -> 9)), WarehouseContent::item);
    public static final RegistryObject<Item> CHIP = ModRegistries.ITEMS.register("warehouse_chip", () -> new ChipItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> TABLET = ModRegistries.ITEMS.register("warehouse_tablet", () -> new TabletItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TUNER = ModRegistries.ITEMS.register("warehouse_tuner", () -> new TunerItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RECIPE_CARD = ModRegistries.ITEMS.register("recipe_card", () -> new RecipeCardItem(new Item.Properties()));

    public static final RegistryObject<Item> MOTOR = upgrade("warehouse_motor", GarageUpgradeItem.Kind.SPEED), ARM = upgrade("warehouse_arm", GarageUpgradeItem.Kind.ARM);
    public static final RegistryObject<Item> CABLE_ITEM = itemOf("warehouse_cable");
    public static final RegistryObject<Item> RAIL_ITEM = itemOf("warehouse_rail");

    public static final RegistryObject<BlockEntityType<RackBlockEntity>> RACK_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_rack",
            () -> BlockEntityType.Builder.of(RackBlockEntity::new, RACKS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<BlockEntityType<LockerBlockEntity>> LOCKER_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_locker",
            () -> BlockEntityType.Builder.of(LockerBlockEntity::new, LOCKER.get()).build(null));
    public static final RegistryObject<BlockEntityType<CompactorBlockEntity>> COMPACTOR_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_compactor",
            () -> BlockEntityType.Builder.of(CompactorBlockEntity::new, COMPACTOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<TankBlockEntity>> TANK_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_tank",
            () -> BlockEntityType.Builder.of(TankBlockEntity::new, TANK.get()).build(null));
    public static final RegistryObject<BlockEntityType<GarageBlockEntity>> GARAGE_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_garage",
            () -> BlockEntityType.Builder.of(GarageBlockEntity::new, GARAGE.get()).build(null));
    public static final RegistryObject<BlockEntityType<HubBlockEntity>> HUB_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_hub",
            () -> BlockEntityType.Builder.of(HubBlockEntity::new, HUB.get()).build(null));

    public static final RegistryObject<BlockEntityType<PanelBlockEntity>> PANEL_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_panel",
            () -> BlockEntityType.Builder.of(PanelBlockEntity::new, PANEL.get()).build(null));

    public static final RegistryObject<MenuType<HubMenu>> HUB_MENU = ModRegistries.MENUS.register("warehouse_hub",
            () -> IForgeMenuType.create((id, inv, buf) -> new HubMenu(id, inv, buf.readBlockPos(), null)));

    public static final RegistryObject<BlockEntityType<PortBlockEntity>> PORT_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_port",
            () -> BlockEntityType.Builder.of(PortBlockEntity::new, IMPORTER.get(), EXPORTER.get()).build(null));
    public static final RegistryObject<MenuType<PortMenu>> PORT_MENU = ModRegistries.MENUS.register("warehouse_port",
            () -> IForgeMenuType.create((id, inv, buf) -> new PortMenu(id, inv, buf.readBlockPos(), null)));

    public static final RegistryObject<BlockEntityType<CraftStationBlockEntity>> CRAFT_STATION_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_craft_station",
            () -> BlockEntityType.Builder.of(CraftStationBlockEntity::new, CRAFT_STATION.get()).build(null));
    public static final RegistryObject<BlockEntityType<CouplerBlockEntity>> COUPLER_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_coupler",
            () -> BlockEntityType.Builder.of(CouplerBlockEntity::new, COUPLER.get()).build(null));
    public static final RegistryObject<BlockEntityType<OutputBlockEntity>> OUTPUT_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_output",
            () -> BlockEntityType.Builder.of(OutputBlockEntity::new, OUTPUT.get()).build(null));
    public static final RegistryObject<BlockEntityType<AutomationBlockEntity>> AUTOMATION_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_automation",
            () -> BlockEntityType.Builder.of(AutomationBlockEntity::new, AUTOMATION.get()).build(null));
    public static final RegistryObject<BlockEntityType<RegistrarBlockEntity>> REGISTRAR_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_registrar",
            () -> BlockEntityType.Builder.of(RegistrarBlockEntity::new, REGISTRAR.get()).build(null));
    public static final RegistryObject<BlockEntityType<RemoteBlockEntity>> REMOTE_BE = ModRegistries.BLOCK_ENTITIES.register("warehouse_remote",
            () -> BlockEntityType.Builder.of(RemoteBlockEntity::new, REMOTE.get()).build(null));
    public static final RegistryObject<MenuType<RemoteMenu>> REMOTE_MENU = ModRegistries.MENUS.register("warehouse_remote",
            () -> IForgeMenuType.create((id, inv, buf) -> new RemoteMenu(id, inv, buf.readBlockPos(), null)));
    public static final RegistryObject<MenuType<StationMenu>> STATION_MENU = ModRegistries.MENUS.register("warehouse_craft",
            () -> IForgeMenuType.create((id, inv, buf) -> new StationMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<MenuType<AutomationMenu>> AUTOMATION_MENU = ModRegistries.MENUS.register("warehouse_automation",
            () -> IForgeMenuType.create((id, inv, buf) -> new AutomationMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<MenuType<OutputMenu>> OUTPUT_MENU = ModRegistries.MENUS.register("warehouse_output",
            () -> IForgeMenuType.create((id, inv, buf) -> new OutputMenu(id, inv, buf.readBlockPos(), null)));

    private WarehouseContent() {}

    /** Cassable à la main, et toujours récupéré : un bloc de l'Entrepôt ne perd jamais ce qu'il contient. */
    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.6F, 6F).sound(WarehouseSounds.BLOCK);
    }

    private static Item shelf(Block b) {
        return new ShelfItem((ShelfBlock) b, new Item.Properties());
    }

    private static BlockItem item(Block b) {
        return new BlockItem(b, new Item.Properties());
    }

    private static RegistryObject<Block> block(String id, Supplier<Block> make, Function<Block, Item> item) {
        RegistryObject<Block> b = ModRegistries.BLOCKS.register(id, make);
        ModRegistries.ITEMS.register(id, () -> item.apply(b.get()));
        return b;
    }

    private static RegistryObject<Item> upgrade(String id, GarageUpgradeItem.Kind kind) {
        return ModRegistries.ITEMS.register(id, () -> new GarageUpgradeItem(kind, new Item.Properties().stacksTo(16)));
    }

    private static RegistryObject<Item> itemOf(String id) {
        return RegistryObject.create(fr.eriniumgroup.skyzer.SkyzerBeyond.id(id), net.minecraftforge.registries.ForgeRegistries.ITEMS);
    }

    public static Block rack(RackTier tier) {
        return RACKS.get(tier).get();
    }

    /** Kit qui mène à ce palier ; aucun pour le rack normal. */
    public static Item kit(RackTier tier) {
        return KITS.get(tier).get();
    }

    /** Dans l'ordre de l'onglet créatif. */
    public static List<ItemLike> all() {
        List<ItemLike> out = new java.util.ArrayList<>(List.of(HUB.get(), IMPORTER.get(), EXPORTER.get(), PANEL.get(), SCREEN.get(), CRAFT_STATION.get(), COUPLER.get(), OUTPUT.get(), AUTOMATION.get(), RECIPE_CARD.get(), REGISTRAR.get(), CHIP.get(), TABLET.get(), REMOTE.get(), GARAGE.get(), MOTOR.get(), ARM.get(), RAIL.get(), SLOPE.get(), LIFT.get(), DOOR.get(), ONE_WAY.get(), SIGNAL.get(), CABLE.get(), TUNER.get()));
        RACKS.values().forEach(r -> out.add(r.get()));
        out.addAll(List.of(LOCKER.get(), COMPACTOR.get(), TANK.get()));
        KITS.values().forEach(k -> out.add(k.get()));
        return out;
    }

    /** Charge aussi les sons : ils doivent être enregistrés pendant la construction du mod. */
    public static void init() {
        WarehouseSounds.init();
    }
}
