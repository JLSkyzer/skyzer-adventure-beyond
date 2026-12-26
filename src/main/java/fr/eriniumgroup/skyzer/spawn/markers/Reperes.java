package fr.eriniumgroup.skyzer.spawn.markers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Repères du spawn : position (relative au centre, sol à y = 0) et bloc ou entité du mod à y poser. */
public final class Reperes {

    /** @param bloc {@code point_apparition}, {@code musique_taverne} ou un identifiant {@code skyzer_beyond:<id>}. */
    /** {@code facing} : côté regardé par le bloc, ou {@code null} pour le tourner vers la place centrale. */
    public record Repere(String bloc, BlockPos pos, String note, @Nullable Direction facing) {

        public Repere(String bloc, BlockPos pos, String note) {
            this(bloc, pos, note, null);
        }
    }

    private Reperes() {}

    public static List<Repere> load(InputStream in) throws IOException {
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonArray array = JsonParser.parseReader(reader).getAsJsonArray();
            List<Repere> out = new ArrayList<>();
            for (JsonElement e : array) {
                var o = e.getAsJsonObject();
                out.add(new Repere(o.get("bloc").getAsString(), new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt()),
                        o.has("note") ? o.get("note").getAsString() : "",
                        o.has("facing") ? Direction.byName(o.get("facing").getAsString()) : null));
            }
            return List.copyOf(out);
        }
    }

    /** Les repères livrés avec le mod. */
    public static List<Repere> bundled() {
        try (InputStream in = Reperes.class.getResourceAsStream("/data/skyzer_beyond/spawn/reperes.json")) {
            if (in == null) {
                throw new IllegalStateException("reperes.json missing from resources");
            }
            return load(in);
        } catch (IOException e) {
            throw new IllegalStateException("reperes.json illisible", e);
        }
    }
}
