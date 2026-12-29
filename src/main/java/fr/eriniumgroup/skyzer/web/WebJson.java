package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Valeurs spéciales d'un état : le client les résout (icône, nom traduit) avant de les donner à la page. */
public final class WebJson {

    private WebJson() {}

    /** {@code {"$item":{"id":"ns:path","count":n[,"tag":"<SNBT>"]}}}. */
    public static JsonObject item(ItemStack stack) {
        JsonObject inner = new JsonObject();
        var key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        inner.addProperty("id", key == null ? "minecraft:air" : key.toString());
        inner.addProperty("count", stack.getCount());
        if (stack.hasTag()) {
            inner.addProperty("tag", stack.getTag().toString());
        }
        JsonObject out = new JsonObject();
        out.add("$item", inner);
        return out;
    }

    /** Réponse à une demande, montrée par la page ({@code Frame.heard}). */
    public static JsonObject answer(boolean ok, Component text) {
        JsonObject o = new JsonObject();
        o.addProperty("ok", ok);
        o.add("text", text(text));
        return o;
    }

    /** {@code {"$text":<composant JSON>}}. */
    public static JsonObject text(Component c) {
        JsonObject out = new JsonObject();
        out.add("$text", JsonParser.parseString(Component.Serializer.toJson(c)));
        return out;
    }
}
