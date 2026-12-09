package fr.eriniumgroup.skyzer.spawn;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.spawn.block.ArcheVoyageBlock;
import fr.eriniumgroup.skyzer.spawn.block.ArcheVoyageBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.RegistryObject;

/** Blocs du spawn (staff seulement : posés par les repères du {@code .schem}). */
public final class SpawnBlocks {

    public static final RegistryObject<Block> ARCHE = ModRegistries.BLOCKS.register("arche_voyage", ArcheVoyageBlock::create);
    public static final RegistryObject<Item> ARCHE_ITEM = ModRegistries.ITEMS.register("arche_voyage", () -> new BlockItem(ARCHE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ArcheVoyageBlockEntity>> ARCHE_BE = ModRegistries.BLOCK_ENTITIES.register("arche_voyage",
            () -> BlockEntityType.Builder.of(ArcheVoyageBlockEntity::new, ARCHE.get()).build(null));

    public static final RegistryObject<Block> PANTHEON = ModRegistries.BLOCKS.register("pantheon", fr.eriniumgroup.skyzer.spawn.board.PantheonBlock::create);
    public static final RegistryObject<Item> PANTHEON_ITEM = ModRegistries.ITEMS.register("pantheon", () -> new BlockItem(PANTHEON.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<fr.eriniumgroup.skyzer.spawn.board.PantheonBlockEntity>> PANTHEON_BE = ModRegistries.BLOCK_ENTITIES.register("pantheon",
            () -> BlockEntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.board.PantheonBlockEntity::new, PANTHEON.get()).build(null));

    public static final RegistryObject<Block> PRESENTOIR = ModRegistries.BLOCKS.register("presentoir_kits", fr.eriniumgroup.skyzer.spawn.block.PresentoirKitsBlock::create);
    public static final RegistryObject<Item> PRESENTOIR_ITEM = ModRegistries.ITEMS.register("presentoir_kits", () -> new BlockItem(PRESENTOIR.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<fr.eriniumgroup.skyzer.spawn.block.PresentoirKitsBlockEntity>> PRESENTOIR_BE = ModRegistries.BLOCK_ENTITIES.register("presentoir_kits",
            () -> BlockEntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.block.PresentoirKitsBlockEntity::new, PRESENTOIR.get()).build(null));

    public static final RegistryObject<Block> PYLONE = ModRegistries.BLOCKS.register("pylone", fr.eriniumgroup.skyzer.spawn.event.PylonBlock::create);
    public static final RegistryObject<Item> PYLONE_ITEM = ModRegistries.ITEMS.register("pylone", () -> new BlockItem(PYLONE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<fr.eriniumgroup.skyzer.spawn.event.PylonBlockEntity>> PYLONE_BE = ModRegistries.BLOCK_ENTITIES.register("pylone",
            () -> BlockEntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.event.PylonBlockEntity::new, PYLONE.get()).build(null));

    public static final RegistryObject<Block> RUMEURS = ModRegistries.BLOCKS.register("tableau_rumeurs", fr.eriniumgroup.skyzer.spawn.tavern.RumorBoardBlock::create);
    public static final RegistryObject<Item> RUMEURS_ITEM = ModRegistries.ITEMS.register("tableau_rumeurs", () -> new BlockItem(RUMEURS.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<fr.eriniumgroup.skyzer.spawn.tavern.RumorBoardBlockEntity>> RUMEURS_BE = ModRegistries.BLOCK_ENTITIES.register("tableau_rumeurs",
            () -> BlockEntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.tavern.RumorBoardBlockEntity::new, RUMEURS.get()).build(null));

    public static final RegistryObject<Block> PUPITRE = ModRegistries.BLOCKS.register("pupitre_accueil", fr.eriniumgroup.skyzer.spawn.welcome.PupitreBlock::create);
    public static final RegistryObject<Item> PUPITRE_ITEM = ModRegistries.ITEMS.register("pupitre_accueil", () -> new BlockItem(PUPITRE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<fr.eriniumgroup.skyzer.spawn.welcome.PupitreBlockEntity>> PUPITRE_BE = ModRegistries.BLOCK_ENTITIES.register("pupitre_accueil",
            () -> BlockEntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.welcome.PupitreBlockEntity::new, PUPITRE.get()).build(null));

    public static final RegistryObject<Block> ENSEIGNE = ModRegistries.BLOCKS.register("enseigne_taverne", fr.eriniumgroup.skyzer.spawn.tavern.EnseigneBlock::create);
    public static final RegistryObject<Item> ENSEIGNE_ITEM = ModRegistries.ITEMS.register("enseigne_taverne", () -> new BlockItem(ENSEIGNE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<fr.eriniumgroup.skyzer.spawn.tavern.EnseigneBlockEntity>> ENSEIGNE_BE = ModRegistries.BLOCK_ENTITIES.register("enseigne_taverne",
            () -> BlockEntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.tavern.EnseigneBlockEntity::new, ENSEIGNE.get()).build(null));

    public static final RegistryObject<Item> TAVERN_DRINK = ModRegistries.ITEMS.register("tavern_drink", () -> new fr.eriniumgroup.skyzer.spawn.tavern.TavernItem(true));
    public static final RegistryObject<Item> TAVERN_MEAL = ModRegistries.ITEMS.register("tavern_meal", () -> new fr.eriniumgroup.skyzer.spawn.tavern.TavernItem(false));

    private SpawnBlocks() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
