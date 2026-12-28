package fr.eriniumgroup.skyzer.world.fauna;

import com.mojang.serialization.Codec;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.world.companion.Gleaner;
import fr.eriniumgroup.skyzer.world.mount.GliderHarnessItem;
import fr.eriniumgroup.skyzer.world.mount.SkyGlider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Entités et objets de la faune, de la monture et du compagnon. */
public final class FaunaContent {

    public static final DeferredRegister<Codec<? extends BiomeModifier>> BIOME_MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, SkyzerBeyond.MOD_ID);
    public static final RegistryObject<Codec<GatedSpawnModifier>> SPAWNS_CODEC =
            BIOME_MODIFIERS.register("fauna_spawns", () -> GatedSpawnModifier.CODEC);

    private static final List<RegistryObject<Item>> ITEMS_SHOWN = new ArrayList<>();

    public static final RegistryObject<EntityType<SapGrazer>> SAP_GRAZER = entity("sap_grazer",
            EntityType.Builder.of(SapGrazer::new, MobCategory.CREATURE).sized(0.9f, 1.1f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<BrassBeetle>> BRASS_BEETLE = entity("brass_beetle",
            EntityType.Builder.of(BrassBeetle::new, MobCategory.CREATURE).sized(0.7f, 0.5f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<StarMoth>> STAR_MOTH = entity("star_moth",
            EntityType.Builder.of(StarMoth::new, MobCategory.AMBIENT).sized(0.6f, 0.6f).clientTrackingRange(5));
    public static final RegistryObject<EntityType<RuptureWraith>> RUPTURE_WRAITH = entity("rupture_wraith",
            EntityType.Builder.of(RuptureWraith::new, MobCategory.MONSTER).sized(0.8f, 1.9f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<CrystalProwler>> CRYSTAL_PROWLER = entity("crystal_prowler",
            EntityType.Builder.of(CrystalProwler::new, MobCategory.MONSTER).sized(1.1f, 1.2f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<CogMite>> COG_MITE = entity("cog_mite",
            EntityType.Builder.of(CogMite::new, MobCategory.MONSTER).sized(0.5f, 0.5f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<SkyGlider>> SKY_GLIDER = entity("sky_glider",
            EntityType.Builder.of(SkyGlider::new, MobCategory.CREATURE).sized(1.6f, 1.4f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<Gleaner>> GLEANER = entity("gleaner",
            EntityType.Builder.of(Gleaner::new, MobCategory.CREATURE).sized(0.6f, 0.6f).clientTrackingRange(8));

    public static final RegistryObject<Item> SEVE_MOSS = item("seve_moss");
    public static final RegistryObject<Item> BRASS_CHITIN = item("brass_chitin");
    public static final RegistryObject<Item> ASTRAL_DUST = item("astral_dust");
    public static final RegistryObject<Item> RUPTURE_RESIDUE = item("rupture_residue");
    public static final RegistryObject<Item> SAP_TREAT = item("sap_treat");
    public static final RegistryObject<Item> GLIDER_HARNESS = shown(ModRegistries.ITEMS.register("glider_harness",
            () -> new GliderHarnessItem(new Item.Properties())));
    public static final RegistryObject<Item> AWAKENING_CORE = item("awakening_core");

    static {
        egg("sap_grazer", SAP_GRAZER);
        egg("brass_beetle", BRASS_BEETLE);
        egg("star_moth", STAR_MOTH);
        egg("rupture_wraith", RUPTURE_WRAITH);
        egg("crystal_prowler", CRYSTAL_PROWLER);
        egg("cog_mite", COG_MITE);
        egg("sky_glider", SKY_GLIDER);
        egg("gleaner", GLEANER);
    }

    private FaunaContent() {}

    private static <T extends Entity> RegistryObject<EntityType<T>> entity(String name, EntityType.Builder<T> builder) {
        return ModRegistries.ENTITY_TYPES.register(name, () -> builder.build("skyzer_beyond:" + name));
    }

    private static RegistryObject<Item> item(String name) {
        return shown(ModRegistries.ITEMS.register(name, () -> new Item(new Item.Properties())));
    }

    /** L'icône est la nôtre : aucune teinte (blanc). */
    private static void egg(String name, Supplier<? extends EntityType<? extends Mob>> type) {
        shown(ModRegistries.ITEMS.register(name + "_spawn_egg",
                () -> new ForgeSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties())));
    }

    private static RegistryObject<Item> shown(RegistryObject<Item> item) {
        ITEMS_SHOWN.add(item);
        return item;
    }

    /** Objets de l'onglet créatif. */
    public static List<RegistryObject<Item>> items() {
        return List.copyOf(ITEMS_SHOWN);
    }
}
