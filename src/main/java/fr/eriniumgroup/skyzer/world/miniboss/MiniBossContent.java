package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.RegistryObject;

/** Les trois mini-boss (aucun œuf : {@code /skz miniboss spawn}). */
public final class MiniBossContent {

    public static final RegistryObject<EntityType<RuptureBramble>> BRAMBLE = entity("rupture_bramble",
            EntityType.Builder.of(RuptureBramble::new, MobCategory.MISC).sized(1.8f, 2.6f).fireImmune()
                    .clientTrackingRange(10));
    public static final RegistryObject<EntityType<RogueAutomaton>> AUTOMATON = entity("rogue_automaton",
            EntityType.Builder.of(RogueAutomaton::new, MobCategory.MISC).sized(1.8f, 3.0f).fireImmune()
                    .clientTrackingRange(10));
    public static final RegistryObject<EntityType<RuptureHerald>> HERALD = entity("rupture_herald",
            EntityType.Builder.of(RuptureHerald::new, MobCategory.MISC).sized(1.2f, 2.6f).fireImmune()
                    .clientTrackingRange(10));

    private MiniBossContent() {}

    private static <T extends MiniBossEntity> RegistryObject<EntityType<T>> entity(String name,
                                                                                EntityType.Builder<T> builder) {
        return ModRegistries.ENTITY_TYPES.register(name, () -> builder.build("skyzer_beyond:" + name));
    }

    public static EntityType<? extends MiniBossEntity> type(MiniBossKind kind) {
        return switch (kind) {
            case RUPTURE_BRAMBLE -> BRAMBLE.get();
            case ROGUE_AUTOMATON -> AUTOMATON.get();
            case RUPTURE_HERALD -> HERALD.get();
        };
    }

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
