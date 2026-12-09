package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.function.Function;

/**
 * Résout les valeurs spéciales d'un état avant de le donner à la page : {@code {"$item":…}} devient icône, nom et
 * infobulle traduits ; {@code {"$text":…}} devient une chaîne traduite. La page ne reçoit jamais de NBT.
 */
public final class WebStateResolver {

    private static final int MAX_DEPTH = 64;

    private WebStateResolver() {}

    /** Copie récursive (profondeur ≤ 64) : un objet dont la seule clé est {@code $item} ou {@code $text} est remplacé. */
    public static JsonElement resolve(JsonElement in, Function<JsonObject, JsonObject> item, Function<JsonElement, String> text) {
        return resolve(in, item, text, 0);
    }

    private static JsonElement resolve(JsonElement in, Function<JsonObject, JsonObject> item, Function<JsonElement, String> text,
                                       int depth) {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException("état trop profond");
        }
        if (in.isJsonObject()) {
            JsonObject o = in.getAsJsonObject();
            if (o.size() == 1 && o.has("$item") && o.get("$item").isJsonObject()) {
                return item.apply(o.getAsJsonObject("$item"));
            }
            if (o.size() == 1 && o.has("$text")) {
                return new com.google.gson.JsonPrimitive(text.apply(o.get("$text")));
            }
            JsonObject out = new JsonObject();
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                out.add(e.getKey(), resolve(e.getValue(), item, text, depth + 1));
            }
            return out;
        }
        if (in.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement x : in.getAsJsonArray()) {
                out.add(resolve(x, item, text, depth + 1));
            }
            return out;
        }
        return in.deepCopy();
    }

    /** Résolveur du jeu : icônes, noms et infobulles de la langue du joueur. */
    public static JsonElement resolveForClient(JsonElement in) {
        return resolve(in, WebStateResolver::clientItem, WebStateResolver::clientText);
    }

    private static String clientText(JsonElement json) {
        Component c = Component.Serializer.fromJson(json);
        return c == null ? "" : c.getString();
    }

    private static JsonObject clientItem(JsonObject src) {
        String id = src.has("id") ? src.get("id").getAsString() : "minecraft:barrier";
        int count = src.has("count") ? src.get("count").getAsInt() : 1;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        var item = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        ItemStack stack = new ItemStack(item == null || item == Items.AIR ? Items.BARRIER : item, Math.max(1, count));
        if (src.has("tag")) {
            try {
                CompoundTag tag = TagParser.parseTag(src.get("tag").getAsString());
                stack.setTag(tag);
            } catch (Exception ignored) {
                // NBT illisible : l'objet s'affiche sans données.
            }
        }
        JsonObject out = new JsonObject();
        out.addProperty("id", id);
        out.addProperty("count", count);
        out.addProperty("icon", ItemIcons.register(stack));
        out.addProperty("name", stack.getHoverName().getString());
        JsonArray tip = new JsonArray();
        Minecraft mc = Minecraft.getInstance();
        for (Component line : stack.getTooltipLines(mc.player, TooltipFlag.NORMAL)) {
            tip.add(line.getString());
        }
        out.add("tooltip", tip);
        out.addProperty("rarity", stack.getRarity().name().toLowerCase(java.util.Locale.ROOT));
        return out;
    }
}
