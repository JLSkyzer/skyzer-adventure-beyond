package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chaînes des pages tirées des fichiers {@code lang} du mod (§14 bis : aucun texte en dur dans le HTML). Une page ne
 * reçoit que le kit, ses propres clés et les préfixes que son écran a déclarés, rien d'autre.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WebI18n {

    private static final Logger LOG = LogManager.getLogger("skyzer-web");
    private static final Map<String, Map<String, String>> CACHE = new HashMap<>();

    private WebI18n() {}

    /** Clés commençant par l'un des préfixes ; valeur de la langue courante, sinon celle de l'anglais. */
    public static Map<String, String> select(Map<String, String> english, Map<String, String> current, List<String> prefixes) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : english.entrySet()) {
            if (startsWithAny(e.getKey(), prefixes)) {
                out.put(e.getKey(), e.getValue());
            }
        }
        for (Map.Entry<String, String> e : current.entrySet()) {
            if (startsWithAny(e.getKey(), prefixes)) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    private static boolean startsWithAny(String key, List<String> prefixes) {
        for (String p : prefixes) {
            if (key.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    /** Point d'entrée de {@code WebPageHost} pour {@code Kit._init}. */
    public static synchronized JsonObject select(String screen) {
        String code = Minecraft.getInstance().getLanguageManager().getSelected();
        Map<String, String> english = load("en_us");
        Map<String, String> current = "en_us".equals(code) ? english : load(code);
        JsonObject out = new JsonObject();
        select(english, current, WebScreens.i18nPrefixes(screen)).forEach(out::addProperty);
        return out;
    }

    private static Map<String, String> load(String code) {
        return CACHE.computeIfAbsent(code, c -> {
            Map<String, String> map = new LinkedHashMap<>();
            ResourceLocation rl = new ResourceLocation(SkyzerBeyond.MOD_ID, "lang/" + c + ".json");
            for (Resource r : Minecraft.getInstance().getResourceManager().getResourceStack(rl)) {
                try (Reader reader = r.openAsReader()) {
                    JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                    for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                        map.put(e.getKey(), e.getValue().getAsString());
                    }
                } catch (IOException | RuntimeException e) {
                    LOG.warn("[web] could not read language {}", c, e);
                }
            }
            return map;
        });
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> {
            synchronized (WebI18n.class) {
                CACHE.clear();
            }
        });
    }
}
