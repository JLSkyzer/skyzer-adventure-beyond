package fr.eriniumgroup.skyzer.web.demo;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Contenu et état de la démonstration {@code /skz webtest} (staff). Un compteur et un nom « hostile » par joueur. */
public final class WebTestContent {

    public static final String SCREEN = "webtest";
    public static final String HOSTILE_DEFAULT = "<script>alert(1)</script><img src=x onerror=\"Kit.send('pwned')\">";

    private static final Map<UUID, Integer> COUNTERS = new ConcurrentHashMap<>();
    private static final Map<UUID, String> HOSTILE = new ConcurrentHashMap<>();
    private static final Map<UUID, String> ECHO = new ConcurrentHashMap<>();

    private WebTestContent() {}

    public static int counter(UUID p) {
        return COUNTERS.getOrDefault(p, 0);
    }

    public static int increment(UUID p) {
        return COUNTERS.merge(p, 1, Integer::sum);
    }

    public static void setHostile(UUID p, String name) {
        HOSTILE.put(p, name);
    }

    public static void setEcho(UUID p, String text) {
        ECHO.put(p, text);
    }

    /** Un objet par identifiant, ou son repli vanilla si le mod n'est pas chargé (la démonstration marche partout). */
    private static ItemStack stack(String id, Item fallback) {
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return new ItemStack(it == null || it == Items.AIR ? fallback : it);
    }

    public static JsonObject state(UUID p) {
        JsonObject s = new JsonObject();
        s.addProperty("counter", counter(p));
        s.addProperty("lastEcho", ECHO.getOrDefault(p, ""));
        s.addProperty("hostileName", HOSTILE.getOrDefault(p, HOSTILE_DEFAULT));
        s.add("title", WebJson.text(Texts.tr("web.webtest.server_title")));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(Enchantments.SHARPNESS, 5);
        sword.setHoverName(Component.literal("Lame d'essai <b>"));
        JsonArray items = new JsonArray();
        items.add(WebJson.item(sword));
        items.add(WebJson.item(new ItemStack(Items.DIAMOND)));
        items.add(WebJson.item(stack("create:cogwheel", Items.IRON_INGOT)));
        items.add(WebJson.item(stack("botania:mana_pearl", Items.ENDER_PEARL)));
        s.add("items", items);
        return s;
    }

    public static void forget(UUID p) {
        COUNTERS.remove(p);
        HOSTILE.remove(p);
        ECHO.remove(p);
    }
}
