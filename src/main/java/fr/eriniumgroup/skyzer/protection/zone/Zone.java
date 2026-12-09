package fr.eriniumgroup.skyzer.protection.zone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.EnumSet;
import java.util.Set;

/** Zone rectangulaire d'une dimension, avec ses règles. */
public record Zone(String id, ResourceKey<Level> dim, BoundingBox box, Set<ZoneFlag> flags) {

    private static final Codec<ResourceKey<Level>> DIM_CODEC = ResourceLocation.CODEC.xmap(rl -> ResourceKey.create(Registries.DIMENSION, rl), ResourceKey::location);

    public static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Zone::id),
            DIM_CODEC.fieldOf("dim").forGetter(Zone::dim),
            BoundingBox.CODEC.fieldOf("box").forGetter(Zone::box),
            ZoneFlag.CODEC.listOf().xmap(l -> (Set<ZoneFlag>) (l.isEmpty() ? EnumSet.noneOf(ZoneFlag.class) : EnumSet.copyOf(l)),
                    s -> s.stream().sorted().toList()).fieldOf("flags").forGetter(Zone::flags)
    ).apply(i, Zone::new));

    public Zone {
        flags = Set.copyOf(flags.isEmpty() ? EnumSet.noneOf(ZoneFlag.class) : EnumSet.copyOf(flags));
    }

    public boolean has(ZoneFlag flag) {
        return flags.contains(flag);
    }
}
