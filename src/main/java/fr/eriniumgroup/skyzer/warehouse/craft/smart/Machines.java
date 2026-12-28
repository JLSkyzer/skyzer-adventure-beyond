package fr.eriniumgroup.skyzer.warehouse.craft.smart;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

/**
 * Quelle machine fait quel type de recette, et où y lire ce qui entre et ce qui sort : {@code data/<espace>/warehouse_machines/}.
 * Un mod de plus se décrit dans un fichier, sans code.
 *
 * <pre>[{"type": "minecraft:smelting", "blocks": ["minecraft:furnace"], "tool": "…", "inputs": ["…"], "outputs": ["…"]}]</pre>
 *
 * {@code tool} : bloc à trouver deux blocs au-dessus (presse ou mélangeur d'un bassin). {@code inputs} et {@code outputs} : noms des
 * champs ou méthodes de la recette ; absents, ceux de Minecraft servent. {@code fed} : le second ingrédient, ou le fluide, va dans
 * l'outil. {@code heat} : un brûleur dessous ouvre les recettes à chaud. {@code wind} : l'outil est un ventilateur qui souffle à
 * travers ce traitement. {@code line} : une chaîne entière, que seul un Coupleur d'entrée peut servir. {@code icon} : objet à montrer.
 */
public final class Machines extends SimpleJsonResourceReloadListener {

    /** Entre le bloc et son outil, dans l'identifiant d'une machine. */
    public static final char TOOL = '|', HEAT = '+';
    public static final String HEATED = HEAT + "heated", SUPERHEATED = HEAT + "superheated";
    private static final int TOOL_UP = 2;

    /** Ce qu'une machine a de particulier. */
    public record Traits(boolean fed, boolean heat, boolean line, String wind, String icon) {
        static final Traits NONE = new Traits(false, false, false, "", "");
    }

    public record Entry(String type, List<String> machines, List<String> inputs, List<String> outputs, Traits traits) {
        public Entry(String type, List<String> machines, List<String> inputs, List<String> outputs) {
            this(type, machines, inputs, outputs, Traits.NONE);
        }
    }

    private static volatile List<Entry> entries = List.of();

    public Machines() {
        super(new Gson(), "warehouse_machines");
    }

    public static List<Entry> entries() {
        return entries;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Entry> all = new ArrayList<>();
        files.forEach((id, json) -> {
            try {
                json.getAsJsonArray().forEach(e -> all.add(read(e.getAsJsonObject())));
            } catch (RuntimeException ex) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] Warehouse: bad machine file {}", id, ex);
            }
        });
        entries = List.copyOf(all);
    }

    private static Entry read(JsonObject o) {
        String tool = GsonHelper.getAsString(o, "tool", ""), wind = GsonHelper.getAsString(o, "wind", "");
        Traits t = new Traits(GsonHelper.getAsBoolean(o, "fed", false), GsonHelper.getAsBoolean(o, "heat", false), GsonHelper.getAsBoolean(o, "line", false), wind, GsonHelper.getAsString(o, "icon", ""));
        return new Entry(GsonHelper.getAsString(o, "type"), names(o, "blocks").stream().map(b -> tool.isEmpty() ? b : b + TOOL + tool + (wind.isEmpty() ? "" : TOOL + wind)).toList(),
                names(o, "inputs"), names(o, "outputs"), t);
    }

    private static List<String> names(JsonObject o, String key) {
        return StreamSupport.stream(GsonHelper.getAsJsonArray(o, key, new JsonArray()).spliterator(), false).map(JsonElement::getAsString).toList();
    }

    /** Identifiant de la machine posée là, avec son outil si elle en a un. */
    public static String id(Level level, BlockPos pos) {
        String block = block(level, pos), prefix = block + TOOL;
        List<Entry> tooled = entries.stream().filter(e -> e.machines().stream().anyMatch(m -> m.startsWith(prefix))).toList();
        if (tooled.isEmpty()) {
            return block;
        }
        String with = prefix + block(level, pos.above(TOOL_UP));
        if (tooled.stream().anyMatch(e -> e.machines().contains(with))) {
            return with;
        }
        String wind = tooled.stream().allMatch(e -> e.traits().wind().isEmpty()) ? "" : Contraptions.wind(level, pos);
        return wind.isEmpty() ? block : tooled.stream().filter(e -> e.traits().wind().equals(wind)).flatMap(e -> e.machines().stream()).filter(m -> m.startsWith(prefix)).findFirst().orElse(block);
    }

    /** Tout ce que la machine posée là sait faire : la même avec un brûleur fait aussi les recettes à chaud. */
    public static List<String> able(Level level, BlockPos pos, String id) {
        return trait(id).heat() && Contraptions.burner(level, pos) ? List.of(id, id + HEATED, id + SUPERHEATED) : List.of(id);
    }

    /** L'outil de cette machine reçoit-il le second ingrédient, ou le fluide ? */
    public static BlockPos tool(BlockPos machine) {
        return machine.above(TOOL_UP);
    }

    /** Sans le brûleur. */
    public static String cold(String machine) {
        int i = machine.indexOf(HEAT);
        return i < 0 ? machine : machine.substring(0, i);
    }

    public static Traits trait(String machine) {
        String cold = cold(machine);
        return entries.stream().filter(e -> e.machines().contains(cold)).map(Entry::traits).findFirst().orElse(Traits.NONE);
    }

    private static String block(Level level, BlockPos pos) {
        return String.valueOf(ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock()));
    }

    /** Cette machine fait-elle ce type de recette ? */
    public static boolean does(String machine, String type) {
        String cold = cold(machine);
        return entries.stream().anyMatch(e -> e.type().equals(type) && e.machines().contains(cold));
    }

    /** Ce qu'une chaîne peut faire : tout ce que les machines de Create appliquent à un objet qui passe. */
    public static List<String> lines() {
        return entries.stream().filter(e -> e.type().startsWith("create:") && !e.traits().fed() && !e.traits().heat()).flatMap(e -> e.machines().stream()).distinct().toList();
    }

    /** L'objet à montrer pour cette machine : l'outil dit mieux ce qu'elle fait. */
    public static String shown(String machine) {
        String cold = cold(machine), icon = trait(cold).icon();
        return icon.isEmpty() ? cold.substring(cold.indexOf(TOOL) + 1) : icon;
    }
}
