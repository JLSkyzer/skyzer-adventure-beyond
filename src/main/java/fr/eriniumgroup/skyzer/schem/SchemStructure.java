package fr.eriniumgroup.skyzer.schem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Structure de génération qui pose un ou plusieurs {@code .schem}, découpés par chunk (contrat §3.15). */
public final class SchemStructure extends Structure {

    /** Pièce candidate : fichier, décalage de son ancre, poids du tirage au sein de sa place. */
    public record PieceSpec(String schem, BlockPos offset, int weight, String slot) {
        public static final Codec<PieceSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("schem").forGetter(PieceSpec::schem),
                BlockPos.CODEC.optionalFieldOf("offset", BlockPos.ZERO).forGetter(PieceSpec::offset),
                Codec.INT.optionalFieldOf("weight", 1).forGetter(PieceSpec::weight),
                Codec.STRING.optionalFieldOf("slot", "main").forGetter(PieceSpec::slot)).apply(i, PieceSpec::new));
    }

    /** Hauteur : {@code surface}, {@code fixed} ou {@code below_surface}. */
    public record HeightSpec(String type, int value) {
        public static final Codec<HeightSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("type", "surface").forGetter(HeightSpec::type),
                Codec.INT.optionalFieldOf("value", 0).forGetter(HeightSpec::value)).apply(i, HeightSpec::new));
    }

    /**
     * Distance minimale aux autres structures. {@code sets} nomme des ensembles ({@code espace:nom}) ou des tags
     * d'ensembles ({@code #espace:nom}) : jamais « tous », un seul ensemble très serré d'un autre mod refuserait tout.
     */
    public record AvoidSpec(int radiusChunks, List<String> sets) {
        public static final Codec<AvoidSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("radius_chunks", 0).forGetter(AvoidSpec::radiusChunks),
                Codec.STRING.listOf().optionalFieldOf("sets", List.of()).forGetter(AvoidSpec::sets)).apply(i, AvoidSpec::new));
        public static final AvoidSpec NONE = new AvoidSpec(0, List.of());
    }

    public static final Codec<SchemStructure> CODEC = RecordCodecBuilder.<SchemStructure>mapCodec(i -> i.group(
            settingsCodec(i),
            PieceSpec.CODEC.listOf().fieldOf("pieces").forGetter(SchemStructure::pieces),
            Codec.STRING.optionalFieldOf("rotation", "random").forGetter(SchemStructure::rotation),
            HeightSpec.CODEC.optionalFieldOf("height", new HeightSpec("surface", 0)).forGetter(SchemStructure::height),
            TerrainMode.CODEC.optionalFieldOf("terrain", TerrainMode.NONE).forGetter(SchemStructure::terrain),
            AvoidSpec.CODEC.optionalFieldOf("avoid_other_structures", AvoidSpec.NONE).forGetter(SchemStructure::avoid),
            Codec.STRING.optionalFieldOf("gate", "").forGetter(SchemStructure::gate),
            Codec.INT.optionalFieldOf("max_slope", 0).forGetter(SchemStructure::maxSlope)
    ).apply(i, SchemStructure::new)).codec();

    private final List<PieceSpec> pieces;
    private final String rotation;
    private final HeightSpec height;
    private final TerrainMode terrain;
    private final AvoidSpec avoid;
    private final String gate;
    private final int maxSlope;

    public SchemStructure(StructureSettings settings, List<PieceSpec> pieces, String rotation, HeightSpec height, TerrainMode terrain, AvoidSpec avoid,
                          String gate, int maxSlope) {
        super(settings);
        this.pieces = List.copyOf(pieces);
        this.rotation = rotation;
        this.height = height;
        this.terrain = terrain;
        this.avoid = avoid;
        this.gate = gate;
        this.maxSlope = maxSlope;
    }

    public List<PieceSpec> pieces() { return pieces; }
    public String rotation() { return rotation; }
    public HeightSpec height() { return height; }
    public TerrainMode terrain() { return terrain; }
    public AvoidSpec avoid() { return avoid; }
    /** Contenu qui doit être activé pour que la structure se génère ; vide : toujours. */
    public String gate() { return gate; }

    /** Dénivelé toléré sous l'emprise de la pièce principale, en blocs ; 0 : pas de limite. */
    public int maxSlope() { return maxSlope; }

    @Override
    public StructureType<?> type() {
        return SchemContent.STRUCTURE.get();
    }

    private Rotation pickRotation(GenerationContext ctx) {
        return switch (rotation.toLowerCase(java.util.Locale.ROOT)) {
            case "none" -> Rotation.NONE;
            case "cw90", "clockwise_90" -> Rotation.CLOCKWISE_90;
            case "cw180", "clockwise_180" -> Rotation.CLOCKWISE_180;
            case "ccw90", "counterclockwise_90" -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.getRandom(ctx.random());
        };
    }

    /** Une pièce par place, tirée au hasard selon les poids. */
    private List<PieceSpec> pickPerSlot(GenerationContext ctx) {
        Map<String, List<PieceSpec>> bySlot = new LinkedHashMap<>();
        for (PieceSpec p : pieces) {
            bySlot.computeIfAbsent(p.slot(), k -> new ArrayList<>()).add(p);
        }
        List<PieceSpec> chosen = new ArrayList<>();
        for (List<PieceSpec> candidates : bySlot.values()) {
            int total = candidates.stream().mapToInt(c -> Math.max(0, c.weight())).sum();
            if (total <= 0) {
                continue;
            }
            int r = ctx.random().nextInt(total);
            for (PieceSpec c : candidates) {
                r -= Math.max(0, c.weight());
                if (r < 0) {
                    chosen.add(c);
                    break;
                }
            }
        }
        return chosen;
    }

    private boolean tooCloseToOthers(GenerationContext ctx) {
        if (avoid.radiusChunks() <= 0) {
            return false;
        }
        Optional<ChunkGeneratorStructureState> state = StructureStates.of(ctx.chunkGenerator());
        if (state.isEmpty()) {
            return false;
        }
        ChunkPos c = ctx.chunkPos();
        int r = avoid.radiusChunks();
        for (Holder<StructureSet> set : state.get().possibleStructureSets()) {
            if (!avoided(set)) {
                continue;
            }
            StructurePlacement placement = set.value().placement();
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (placement.isStructureChunk(state.get(), c.x + dx, c.z + dz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean avoided(Holder<StructureSet> set) {
        for (String entry : avoid.sets()) {
            if (entry.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(entry.substring(1));
                if (tag != null && set.is(TagKey.create(Registries.STRUCTURE_SET, tag))) {
                    return true;
                }
            } else if (set.unwrapKey().map(k -> k.location().toString().equals(entry)).orElse(false)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        if (!gate.isEmpty() && !fr.eriniumgroup.skyzer.world.WorldFlags.enabled(gate)) {
            return Optional.empty();
        }
        // les ruines de la Cité ne se posent ni sur les îles des quartiers ni en travers des ponts
        if (fr.eriniumgroup.skyzer.world.WorldFlags.CITY.equals(gate) && CityLayout.reserved(
                ctx.chunkPos().getMiddleBlockX(), ctx.chunkPos().getMiddleBlockZ(), 16)) {
            return Optional.empty();
        }
        List<PieceSpec> chosen = pickPerSlot(ctx);
        if (chosen.isEmpty() || tooCloseToOthers(ctx)) {
            return Optional.empty();
        }
        Rotation rot = pickRotation(ctx);
        Mirror mir = Mirror.NONE;
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ();
        SchemFile main = SchemLibrary.get(chosen.get(0).schem()).orElse(null);
        if (main == null) {
            return Optional.empty();
        }
        // au-dessus du vide il n'y a pas de surface : sans ce refus la pièce tomberait au bas du monde
        if (!"fixed".equals(height.type()) && footprintHeights(ctx, main, cx, cz, rot, mir)[0]
                <= ctx.heightAccessor().getMinBuildHeight()) {
            return Optional.empty();
        }
        int groundY = switch (height.type()) {
            case "fixed" -> height.value();
            case "below_surface" -> surfaceY(ctx, main, cx, cz, rot, mir) - height.value();
            default -> surfaceY(ctx, main, cx, cz, rot, mir);
        };
        if (maxSlope > 0) {
            int[] hs = footprintHeights(ctx, main, cx, cz, rot, mir);
            if (hs[hs.length - 1] - hs[0] > maxSlope) {
                return Optional.empty();
            }
        }
        BlockPos base = new BlockPos(cx, groundY, cz);
        return Optional.of(new GenerationStub(base, builder -> {
            for (PieceSpec spec : chosen) {
                SchemLibrary.get(spec.schem()).ifPresent(f -> builder.addPiece(new SchemPiece(spec.schem(), f,
                        base.offset(SchemTransform.apply(spec.offset(), rot, mir)), rot, mir)));
            }
        }));
    }

    /** Médiane de la hauteur de surface sur les quatre coins et le centre de l'emprise de la pièce principale. */
    private static int surfaceY(GenerationContext ctx, SchemFile f, int cx, int cz, Rotation rot, Mirror mir) {
        int[] hs = footprintHeights(ctx, f, cx, cz, rot, mir);
        return hs[hs.length / 2] - 1;
    }

    /** Hauteurs de surface des quatre coins et du centre, triées. */
    private static int[] footprintHeights(GenerationContext ctx, SchemFile f, int cx, int cz, Rotation rot, Mirror mir) {
        var box = SchemTransform.bounds(f, new BlockPos(cx, 0, cz), rot, mir);
        int[][] pts = {{box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()}, {cx, cz}};
        int[] hs = new int[pts.length];
        for (int k = 0; k < pts.length; k++) {
            hs[k] = ctx.chunkGenerator().getBaseHeight(pts[k][0], pts[k][1], Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        }
        Arrays.sort(hs);
        return hs;
    }
}
