package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaCoreBlock;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaCoreBlockEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Entités, Cœurs et cœur d'arène. */
public final class GuardianContent {

    public static final RegistryObject<EntityType<SeveGuardian>> SEVE = entity("guardian_seve",
            EntityType.Builder.of(SeveGuardian::new, MobCategory.MISC).sized(1.4f, 3.5f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<GearGuardian>> ENGRENAGE = entity("guardian_engrenage",
            EntityType.Builder.of(GearGuardian::new, MobCategory.MISC).sized(1.6f, 3.5f).clientTrackingRange(10).fireImmune());
    public static final RegistryObject<EntityType<StarGuardian>> ETOILES = entity("guardian_etoiles",
            EntityType.Builder.of(StarGuardian::new, MobCategory.MISC).sized(1.4f, 3.5f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<StarBolt>> STAR_BOLT = entity("star_bolt",
            EntityType.Builder.<StarBolt>of(StarBolt::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(6)
                    .updateInterval(2));

    public static final RegistryObject<Item> SEVE_HEART = heart("seve_heart", SkyzerOrder.SEVE);
    public static final RegistryObject<Item> GEAR_HEART = heart("gear_heart", SkyzerOrder.ENGRENAGE);
    public static final RegistryObject<Item> STELLAR_HEART = heart("stellar_heart", SkyzerOrder.ETOILES);

    public static final RegistryObject<Block> ARENA_CORE = ModRegistries.BLOCKS.register("arena_core",
            () -> new ArenaCoreBlock(BlockBehaviour.Properties.of().noOcclusion().mapColor(MapColor.COLOR_GRAY).sound(SoundType.DEEPSLATE)
                    .lightLevel(s -> 8)));
    public static final RegistryObject<Item> ARENA_CORE_ITEM = ModRegistries.ITEMS.register("arena_core",
            () -> new BlockItem(ARENA_CORE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ArenaCoreBlockEntity>> ARENA_CORE_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("arena_core",
                    () -> BlockEntityType.Builder.of(ArenaCoreBlockEntity::new, ARENA_CORE.get()).build(null));

    private GuardianContent() {}

    private static <T extends net.minecraft.world.entity.Entity> RegistryObject<EntityType<T>> entity(
            String name, EntityType.Builder<T> builder) {
        return ModRegistries.ENTITY_TYPES.register(name, () -> builder.build("skyzer_beyond:" + name));
    }

    private static RegistryObject<Item> heart(String name, SkyzerOrder order) {
        return ModRegistries.ITEMS.register(name, () -> new HeartItem(order));
    }

    public static EntityType<? extends GuardianEntity> type(SkyzerOrder order) {
        return switch (order) {
            case SEVE -> SEVE.get();
            case ENGRENAGE -> ENGRENAGE.get();
            case ETOILES -> ETOILES.get();
        };
    }

    public static List<Item> items() {
        return List.of(SEVE_HEART.get(), GEAR_HEART.get(), STELLAR_HEART.get(), ARENA_CORE_ITEM.get());
    }

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
