package fr.eriniumgroup.skyzer.world.sentinel;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/** Les quatre Sentinelles. Aucune règle d'apparition : seuls les repères des Ruines (et le staff) en créent. */
public final class SentinelEntities {

    public static final RegistryObject<EntityType<SentinelWarden>> WARDEN = register("sentinel_warden",
            EntityType.Builder.of(SentinelWarden::new, MobCategory.MISC).sized(1.1f, 2.4f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<SentinelSapcaster>> SAPCASTER = register("sentinel_sapcaster",
            EntityType.Builder.of(SentinelSapcaster::new, MobCategory.MISC).sized(0.9f, 2.0f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<SentinelDrone>> DRONE = register("sentinel_drone",
            EntityType.Builder.of(SentinelDrone::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<SentinelColossus>> COLOSSUS = register("sentinel_colossus",
            EntityType.Builder.of(SentinelColossus::new, MobCategory.MISC).sized(2.6f, 5.0f).clientTrackingRange(10).fireImmune());

    private static final java.util.List<RegistryObject<Item>> EGGS = new java.util.ArrayList<>();

    static {
        egg("sentinel_warden", WARDEN);
        egg("sentinel_sapcaster", SAPCASTER);
        egg("sentinel_drone", DRONE);
        egg("sentinel_colossus", COLOSSUS);
    }

    private SentinelEntities() {}

    private static <T extends SentinelBase> RegistryObject<EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        return ModRegistries.ENTITY_TYPES.register(name, () -> builder.build("skyzer_beyond:" + name));
    }

    /** Blanc : l'icône est dessinée en entier, aucune teinte à appliquer. */
    private static <T extends SentinelBase> void egg(String name, RegistryObject<EntityType<T>> type) {
        EGGS.add(ModRegistries.ITEMS.register(name + "_spawn_egg",
                () -> new ForgeSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, new Item.Properties())));
    }

    public static java.util.List<RegistryObject<Item>> eggs() {
        return java.util.List.copyOf(EGGS);
    }

    @Nullable
    public static EntityType<? extends SentinelBase> byKind(String kind) {
        return switch (kind) {
            case "warden" -> WARDEN.get();
            case "sapcaster" -> SAPCASTER.get();
            case "drone" -> DRONE.get();
            case "colossus" -> COLOSSUS.get();
            default -> null;
        };
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(WARDEN.get(), SentinelWarden.attributes().build());
            e.put(SAPCASTER.get(), SentinelSapcaster.attributes().build());
            e.put(DRONE.get(), SentinelDrone.attributes().build());
            e.put(COLOSSUS.get(), SentinelColossus.attributes().build());
        });
        MinecraftForge.EVENT_BUS.addListener((MobSpawnEvent.FinalizeSpawn e) -> {
            if (e.getEntity() instanceof SentinelBase
                    && !(e.getEntity() instanceof fr.eriniumgroup.skyzer.space.city.mob.EliteSentinel)
                    && (e.getSpawnType() == MobSpawnType.NATURAL || e.getSpawnType() == MobSpawnType.CHUNK_GENERATION)) {
                e.setSpawnCancelled(true);
            }
        });
    }
}
