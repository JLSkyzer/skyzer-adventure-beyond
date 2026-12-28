package fr.eriniumgroup.skyzer.chronicles.objective;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleCodecs;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Codec des objectifs : le champ {@code type} choisit la forme, les bornes sont vérifiées à la lecture. */
public final class ObjectiveCodecs {

    public static final long MAX_COUNT = 1_000_000L;
    public static final int MAX_LEVEL = 10_000;

    /** Énergie et statistiques montent bien plus haut qu'un nombre d'objets. */
    private static final long MAX_LARGE = 1_000_000_000_000L;
    private static final Codec<Integer> COORDINATE = Codec.intRange(-30_000_000, 30_000_000);
    private static final Codec<Long> COUNT = ChronicleCodecs.longRange(1, MAX_COUNT);

    private static MapCodec<Optional<String>> id() {
        return ChronicleCodecs.opt(ChronicleCodecs.ID, "id");
    }

    private static MapCodec<Optional<LocalizedText>> label() {
        return ChronicleCodecs.opt(LocalizedText.CODEC, "label");
    }

    private static MapCodec<Optional<ResourceLocation>> rl(String name) {
        return ChronicleCodecs.opt(ResourceLocation.CODEC, name);
    }

    private static MapCodec<Long> count() {
        return ChronicleCodecs.def(COUNT, "count", 1L);
    }

    private static <T> DataResult<T> oneOf(T o, Optional<?> a, Optional<?> b, String names) {
        return a.isPresent() != b.isPresent() ? DataResult.success(o)
                : DataResult.error(() -> "exactly one field among " + names);
    }

    private static final Codec<ItemObjective> ITEM = RecordCodecBuilder.<ItemObjective>mapCodec(i -> i.group(
            id().forGetter(ItemObjective::id), label().forGetter(ItemObjective::label),
            rl("item").forGetter(ItemObjective::item), rl("tag").forGetter(ItemObjective::tag),
            ChronicleCodecs.opt(ChronicleCodecs.SNBT, "nbt").forGetter(ItemObjective::nbt),
            ChronicleCodecs.def(Codec.BOOL, "strict_nbt", false).forGetter(ItemObjective::strictNbt),
            count().forGetter(ItemObjective::count),
            ChronicleCodecs.def(Codec.BOOL, "consume", false).forGetter(ItemObjective::consume)).apply(i, ItemObjective::new))
            .flatXmap(o -> oneOf(o, o.item(), o.tag(), "item, tag"), DataResult::success).codec();

    private static final Codec<CraftObjective> CRAFT = RecordCodecBuilder.<CraftObjective>mapCodec(i -> i.group(
            id().forGetter(CraftObjective::id), label().forGetter(CraftObjective::label),
            rl("item").forGetter(CraftObjective::item), rl("tag").forGetter(CraftObjective::tag),
            count().forGetter(CraftObjective::count),
            ChronicleCodecs.def(Codec.BOOL, "include_smelting", true).forGetter(CraftObjective::includeSmelting))
            .apply(i, CraftObjective::new))
            .flatXmap(o -> oneOf(o, o.item(), o.tag(), "item, tag"), DataResult::success).codec();

    private static final Codec<KillObjective> KILL = RecordCodecBuilder.<KillObjective>mapCodec(i -> i.group(
            id().forGetter(KillObjective::id), label().forGetter(KillObjective::label),
            rl("entity").forGetter(KillObjective::entity), rl("entity_tag").forGetter(KillObjective::entityTag),
            count().forGetter(KillObjective::count)).apply(i, KillObjective::new))
            .flatXmap(o -> oneOf(o, o.entity(), o.entityTag(), "entity, entity_tag"), DataResult::success).codec();

    private static final Codec<VisitBiomeObjective> VISIT_BIOME = RecordCodecBuilder.<VisitBiomeObjective>mapCodec(i -> i.group(
            id().forGetter(VisitBiomeObjective::id), label().forGetter(VisitBiomeObjective::label),
            rl("biome").forGetter(VisitBiomeObjective::biome), rl("biome_tag").forGetter(VisitBiomeObjective::biomeTag))
            .apply(i, VisitBiomeObjective::new))
            .flatXmap(o -> oneOf(o, o.biome(), o.biomeTag(), "biome, biome_tag"), DataResult::success).codec();

    private static final Codec<VisitDimensionObjective> VISIT_DIMENSION =
            RecordCodecBuilder.<VisitDimensionObjective>mapCodec(i -> i.group(
                    id().forGetter(VisitDimensionObjective::id), label().forGetter(VisitDimensionObjective::label),
                    ResourceLocation.CODEC.fieldOf("dimension").forGetter(VisitDimensionObjective::dimension))
                    .apply(i, VisitDimensionObjective::new)).codec();

    private static final Codec<VisitStructureObjective> VISIT_STRUCTURE =
            RecordCodecBuilder.<VisitStructureObjective>mapCodec(i -> i.group(
                    id().forGetter(VisitStructureObjective::id), label().forGetter(VisitStructureObjective::label),
                    rl("structure").forGetter(VisitStructureObjective::structure),
                    rl("structure_tag").forGetter(VisitStructureObjective::structureTag))
                    .apply(i, VisitStructureObjective::new))
                    .flatXmap(o -> oneOf(o, o.structure(), o.structureTag(), "structure, structure_tag"), DataResult::success)
                    .codec();

    private static final Codec<PlaceObjective> PLACE = RecordCodecBuilder.<PlaceObjective>mapCodec(i -> i.group(
            id().forGetter(PlaceObjective::id), label().forGetter(PlaceObjective::label),
            rl("block").forGetter(PlaceObjective::block), rl("block_tag").forGetter(PlaceObjective::blockTag),
            count().forGetter(PlaceObjective::count)).apply(i, PlaceObjective::new))
            .flatXmap(o -> oneOf(o, o.block(), o.blockTag(), "block, block_tag"), DataResult::success).codec();

    private static final Codec<BreakObjective> BREAK = RecordCodecBuilder.<BreakObjective>mapCodec(i -> i.group(
            id().forGetter(BreakObjective::id), label().forGetter(BreakObjective::label),
            rl("block").forGetter(BreakObjective::block), rl("block_tag").forGetter(BreakObjective::blockTag),
            count().forGetter(BreakObjective::count)).apply(i, BreakObjective::new))
            .flatXmap(o -> oneOf(o, o.block(), o.blockTag(), "block, block_tag"), DataResult::success).codec();

    private static final Codec<AdvancementObjective> ADVANCEMENT = RecordCodecBuilder.<AdvancementObjective>mapCodec(i -> i.group(
            id().forGetter(AdvancementObjective::id), label().forGetter(AdvancementObjective::label),
            ResourceLocation.CODEC.fieldOf("advancement").forGetter(AdvancementObjective::advancement))
            .apply(i, AdvancementObjective::new)).codec();

    private static final Codec<XpLevelObjective> XP_LEVEL = RecordCodecBuilder.<XpLevelObjective>mapCodec(i -> i.group(
            id().forGetter(XpLevelObjective::id), label().forGetter(XpLevelObjective::label),
            Codec.intRange(1, MAX_LEVEL).fieldOf("level").forGetter(XpLevelObjective::level))
            .apply(i, XpLevelObjective::new)).codec();

    private static final Codec<CheckboxObjective> CHECKBOX = RecordCodecBuilder.<CheckboxObjective>mapCodec(i -> i.group(
            id().forGetter(CheckboxObjective::id), label().forGetter(CheckboxObjective::label))
            .apply(i, CheckboxObjective::new)).codec();

    private static final Codec<CommandObjective> COMMAND = RecordCodecBuilder.<CommandObjective>mapCodec(i -> i.group(
            id().forGetter(CommandObjective::id), label().forGetter(CommandObjective::label))
            .apply(i, CommandObjective::new)).codec();

    private static final Codec<EventObjective> EVENT = RecordCodecBuilder.<EventObjective>mapCodec(i -> i.group(
            id().forGetter(EventObjective::id), label().forGetter(EventObjective::label),
            QuestEvent.CODEC.fieldOf("event").forGetter(EventObjective::event), count().forGetter(EventObjective::count))
            .apply(i, EventObjective::new)).codec();

    private static final Codec<FluidObjective> FLUID = RecordCodecBuilder.<FluidObjective>mapCodec(i -> i.group(
            id().forGetter(FluidObjective::id), label().forGetter(FluidObjective::label),
            rl("fluid").forGetter(FluidObjective::fluid), rl("fluid_tag").forGetter(FluidObjective::fluidTag),
            ChronicleCodecs.def(COUNT, "amount", 1000L).forGetter(FluidObjective::amount)).apply(i, FluidObjective::new))
            .flatXmap(o -> oneOf(o, o.fluid(), o.fluidTag(), "fluid, fluid_tag"), DataResult::success).codec();

    private static final Codec<EnergyObjective> ENERGY = RecordCodecBuilder.<EnergyObjective>mapCodec(i -> i.group(
            id().forGetter(EnergyObjective::id), label().forGetter(EnergyObjective::label),
            ChronicleCodecs.longRange(1, MAX_LARGE).fieldOf("amount").forGetter(EnergyObjective::amount))
            .apply(i, EnergyObjective::new)).codec();

    private static final Codec<ZoneObjective> ZONE = RecordCodecBuilder.<ZoneObjective>mapCodec(i -> i.group(
            id().forGetter(ZoneObjective::id), label().forGetter(ZoneObjective::label),
            ResourceLocation.CODEC.fieldOf("dimension").forGetter(ZoneObjective::dimension),
            COORDINATE.fieldOf("x").forGetter(ZoneObjective::x), COORDINATE.fieldOf("y").forGetter(ZoneObjective::y),
            COORDINATE.fieldOf("z").forGetter(ZoneObjective::z),
            ChronicleCodecs.def(Codec.intRange(1, 512), "radius", 8).forGetter(ZoneObjective::radius))
            .apply(i, ZoneObjective::new)).codec();

    private static final Codec<StatObjective> STAT = RecordCodecBuilder.<StatObjective>mapCodec(i -> i.group(
            id().forGetter(StatObjective::id), label().forGetter(StatObjective::label),
            ResourceLocation.CODEC.fieldOf("stat").forGetter(StatObjective::stat),
            ChronicleCodecs.longRange(1, MAX_LARGE).fieldOf("value").forGetter(StatObjective::value))
            .apply(i, StatObjective::new)).codec();

    public static final Codec<Objective> CODEC = Codec.STRING.dispatch("type", o -> o.type().serializedName(),
            ObjectiveCodecs::codecOf);

    private ObjectiveCodecs() {}

    /** Le même objectif avec cet identifiant. */
    public static Objective withId(Objective o, String id) {
        var json = CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, o).result().orElseThrow().getAsJsonObject();
        json.addProperty("id", id);
        return CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).result().orElseThrow();
    }

    private static Codec<? extends Objective> codecOf(String type) {
        for (ObjectiveType t : ObjectiveType.values()) {
            if (t.serializedName().equals(type)) {
                return switch (t) {
                    case ITEM -> ITEM;
                    case CRAFT -> CRAFT;
                    case KILL -> KILL;
                    case VISIT_BIOME -> VISIT_BIOME;
                    case VISIT_DIMENSION -> VISIT_DIMENSION;
                    case VISIT_STRUCTURE -> VISIT_STRUCTURE;
                    case PLACE -> PLACE;
                    case BREAK -> BREAK;
                    case ADVANCEMENT -> ADVANCEMENT;
                    case XP_LEVEL -> XP_LEVEL;
                    case CHECKBOX -> CHECKBOX;
                    case COMMAND -> COMMAND;
                    case EVENT -> EVENT;
                    case FLUID -> FLUID;
                    case ENERGY -> ENERGY;
                    case ZONE -> ZONE;
                    case STAT -> STAT;
                };
            }
        }
        String msg = "unknown objective type: " + type;
        return Codec.of(Encoder.error(msg), Decoder.error(msg));
    }
}
