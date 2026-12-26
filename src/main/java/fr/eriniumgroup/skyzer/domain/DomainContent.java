package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.domain.beacon.DomainBeaconBlock;
import fr.eriniumgroup.skyzer.domain.beacon.DomainBeaconBlockEntity;
import fr.eriniumgroup.skyzer.domain.beacon.DomainBeaconItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.RegistryObject;

/** Registres des Domaines. */
public final class DomainContent {

    public static final RegistryObject<Block> BEACON = ModRegistries.BLOCKS.register("domain_beacon", DomainBeaconBlock::create);
    public static final RegistryObject<Item> BEACON_ITEM = ModRegistries.ITEMS.register("domain_beacon",
            () -> new DomainBeaconItem(BEACON.get(), new Item.Properties().stacksTo(1)));
    public static final RegistryObject<BlockEntityType<DomainBeaconBlockEntity>> BEACON_BE = ModRegistries.BLOCK_ENTITIES.register("domain_beacon",
            () -> BlockEntityType.Builder.of(DomainBeaconBlockEntity::new, BEACON.get()).build(null));

    private DomainContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
