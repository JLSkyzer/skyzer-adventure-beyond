package fr.eriniumgroup.skyzer.spawn.entity;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

/** Entités du spawn. */
public final class SpawnEntities {

    public static final RegistryObject<EntityType<SpawnSentinel>> SENTINELLE = ModRegistries.ENTITY_TYPES.register("sentinelle",
            () -> EntityType.Builder.of(SpawnSentinel::new, MobCategory.MISC).sized(2.4f, 12f).clientTrackingRange(16).fireImmune()
                    .build("skyzer_beyond:sentinelle"));

    public static final RegistryObject<EntityType<fr.eriniumgroup.skyzer.spawn.tavern.Aubergiste>> AUBERGISTE = ModRegistries.ENTITY_TYPES.register("aubergiste",
            () -> EntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.tavern.Aubergiste::new, MobCategory.MISC).sized(0.7f, 1.9f).clientTrackingRange(10)
                    .build("skyzer_beyond:aubergiste"));

    private SpawnEntities() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(SENTINELLE.get(), SpawnSentinel.attributes().build()));
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(AUBERGISTE.get(), fr.eriniumgroup.skyzer.spawn.tavern.Aubergiste.attributes().build()));
        MinecraftForge.EVENT_BUS.register(SpawnSentinel.class);
    }
}
