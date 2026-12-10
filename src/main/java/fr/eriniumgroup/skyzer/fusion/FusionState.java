package fr.eriniumgroup.skyzer.fusion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** État poussé à la page {@code fusion}. */
public final class FusionState {

    private FusionState() {}

    private static String part(PartKind kind) {
        return "skyzer_beyond.fusion.part." + kind.name().toLowerCase(Locale.ROOT);
    }

    public static JsonObject of(FusionCoreBlockEntity core) {
        JsonObject o = new JsonObject();
        boolean formed = core.structure().formed();
        o.addProperty("formed", formed);
        o.addProperty("status", core.status());
        o.addProperty("paused", core.paused());
        JsonArray missing = new JsonArray();
        core.structure().missing().forEach(k -> missing.add(WebJson.text(Component.translatable(part(k)))));
        o.add("missing", missing);
        o.addProperty("wrong", core.structure().wrong().size());
        o.addProperty("mana", core.mana());
        o.addProperty("manaCapacity", core.manaCapacity());
        o.addProperty("energy", core.energy());
        o.addProperty("energyCapacity", core.energyCapacity());
        o.addProperty("rpm", Math.round(core.rpm()));
        FusionRecipe recipe = core.recipe();
        o.addProperty("minRpm", recipe == null ? 0 : recipe.minRpm());
        o.addProperty("progress", core.progress());
        o.addProperty("time", recipe == null ? 0 : recipe.time());
        if (recipe != null) {
            o.add("result", WebJson.item(recipe.result()));
            o.add("resultName", WebJson.text(recipe.result().getHoverName()));
        }
        return o;
    }
}
