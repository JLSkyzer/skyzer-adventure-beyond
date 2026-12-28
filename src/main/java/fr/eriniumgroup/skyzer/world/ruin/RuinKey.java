package fr.eriniumgroup.skyzer.world.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Optional;

/** Une Ruine du monde : sa dimension et le chunk de départ de sa structure. */
public record RuinKey(ResourceKey<Level> dim, ChunkPos start) {

    public static final TagKey<Structure> RUINS = TagKey.create(Registries.STRUCTURE, SkyzerBeyond.id("ruins"));

    public static final Codec<RuinKey> CODEC = RecordCodecBuilder.create(i -> i.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dim").forGetter(RuinKey::dim),
            Codec.LONG.xmap(ChunkPos::new, ChunkPos::toLong).fieldOf("start").forGetter(RuinKey::start)
    ).apply(i, RuinKey::new));

    /** Écriture courte, relue par {@link #parse}. */
    public String id() {
        return dim.location() + "@" + start.x + "," + start.z;
    }

    public static Optional<RuinKey> parse(String id) {
        int at = id.indexOf('@'), comma = id.indexOf(',', at + 1);
        ResourceLocation dim = at < 0 || comma < 0 ? null : ResourceLocation.tryParse(id.substring(0, at));
        try {
            return dim == null ? Optional.empty() : Optional.of(new RuinKey(ResourceKey.create(Registries.DIMENSION, dim),
                    new ChunkPos(Integer.parseInt(id.substring(at + 1, comma)), Integer.parseInt(id.substring(comma + 1)))));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** La Ruine dont une pièce contient cette case. La consultation des références du chunk écarte presque tout. */
    public static Optional<RuinKey> at(ServerLevel level, BlockPos pos) {
        StructureManager structures = level.structureManager();
        if (!level.hasChunkAt(pos) || !structures.hasAnyStructureAt(pos)) {
            return Optional.empty();
        }
        StructureStart start = structures.getStructureWithPieceAt(pos, RUINS);
        return start.isValid() ? Optional.of(new RuinKey(level.dimension(), start.getChunkPos())) : Optional.empty();
    }
}
