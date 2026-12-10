package fr.eriniumgroup.skyzer.codex;

import com.mojang.serialization.Codec;
import fr.eriniumgroup.skyzer.codex.daily.AutelRecompensesBlock;
import fr.eriniumgroup.skyzer.codex.daily.AutelRecompensesBlockEntity;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootModifier;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.registries.RegistryObject;

/** Objets, Autel et loot modifier du Codex. */
public final class CodexContent {

    public static final RegistryObject<Item> FRAGMENT = ModRegistries.ITEMS.register("codex_fragment",
            () -> new CodexFragmentItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> PLAN = ModRegistries.ITEMS.register("codex_plan",
            () -> new CodexPlanItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RESONANCE_COMPASS = ModRegistries.ITEMS.register("resonance_compass",
            () -> new ResonanceCompassItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Block> AUTEL = ModRegistries.BLOCKS.register("autel_recompenses",
            AutelRecompensesBlock::create);
    public static final RegistryObject<Item> AUTEL_ITEM = ModRegistries.ITEMS.register("autel_recompenses",
            () -> new BlockItem(AUTEL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<AutelRecompensesBlockEntity>> AUTEL_BE =
            ModRegistries.BLOCK_ENTITIES.register("autel_recompenses", () -> BlockEntityType.Builder
                    .of(AutelRecompensesBlockEntity::new, AUTEL.get()).build(null));

    public static final RegistryObject<Codec<? extends IGlobalLootModifier>> FRAGMENT_MODIFIER =
            ModRegistries.LOOT_MODIFIERS.register("codex_fragments", () -> CodexLootModifier.CODEC);

    private CodexContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
