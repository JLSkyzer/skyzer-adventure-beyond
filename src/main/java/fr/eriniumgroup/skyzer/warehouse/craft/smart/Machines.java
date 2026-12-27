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
 * champs ou méthodes de la recette ; absents, ceux de Minecraft servent.
 */
public final class Machines extends SimpleJsonResourceReloadListener {

    /** Entre le bloc et son outil, dans l'identifiant d'une machine. */
    public static final char TOOL = '|';
    private static final int TOOL_UP = 2;

    public record Entry(String type, List<String> machines, List<String> inputs, List<String> outputs) {}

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
        String tool = GsonHelper.getAsString(o, "tool", "");
        return new Entry(GsonHelper.getAsString(o, "type"), names(o, "blocks").stream().map(b -> tool.isEmpty() ? b : b + TOOL + tool).toList(), names(o, "inputs"), names(o, "outputs"));
    }

    private static List<String> names(JsonObject o, String key) {
        return StreamSupport.stream(GsonHelper.getAsJsonArray(o, key, new JsonArray()).spliterator(), false).map(JsonElement::getAsString).toList();
    }

    /** Identifiant de la machine posée là, avec son outil si elle en a un. */
    public static String id(Level level, BlockPos pos) {
        String block = block(level, pos), prefix = block + TOOL;
        if (entries.stream().noneMatch(e -> e.machines().stream().anyMatch(m -> m.startsWith(prefix)))) {
            return block;
        }
        String with = prefix + block(level, pos.above(TOOL_UP));
        return entries.stream().anyMatch(e -> e.machines().contains(with)) ? with : block;
    }

    private static String block(Level level, BlockPos pos) {
        return String.valueOf(ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock()));
    }

    /** Le bloc à montrer pour cette machine : l'outil dit mieux ce qu'elle fait. */
    public static String shown(String machine) {
        return machine.substring(machine.indexOf(TOOL) + 1);
    }
}
