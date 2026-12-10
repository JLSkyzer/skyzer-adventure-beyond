package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.RegistryObject;

/** Blocs des énigmes des Ruines. */
public final class RuinContent {

    public static final RegistryObject<Block> SAP_DOOR = ModRegistries.BLOCKS.register("sap_door",
            () -> new SapDoorBlock(stone().noOcclusion().isViewBlocking((s, l, p) -> false)));
    public static final RegistryObject<Block> SAP_SOCKET = ModRegistries.BLOCKS.register("sap_socket",
            () -> new SapSocketBlock(stone().noOcclusion().lightLevel(s -> s.getValue(SapSocketBlock.CHARGED) ? 10 : 3)));
    public static final RegistryObject<Item> SAP_DOOR_ITEM = ModRegistries.ITEMS.register("sap_door",
            () -> new BlockItem(SAP_DOOR.get(), new Item.Properties()));
    public static final RegistryObject<Item> SAP_SOCKET_ITEM = ModRegistries.ITEMS.register("sap_socket",
            () -> new BlockItem(SAP_SOCKET.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<SapSocketBlockEntity>> SAP_SOCKET_BE =
            ModRegistries.BLOCK_ENTITIES.register("sap_socket", () -> BlockEntityType.Builder
                    .of(SapSocketBlockEntity::new, SAP_SOCKET.get()).build(null));

    private RuinContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}

    /**
     * Dureté -1 et résistance énorme : les outils d'autres mods les voient comme la bedrock. Les tables de butin ne
     * rendent le bloc que s'il a été posé par un joueur ({@code natural=false}).
     */
    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).sound(SoundType.STONE)
                .strength(-1.0F, 3_600_000.0F).pushReaction(PushReaction.BLOCK);
    }
}
