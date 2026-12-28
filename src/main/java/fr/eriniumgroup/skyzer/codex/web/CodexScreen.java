package fr.eriniumgroup.skyzer.codex.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.codex.CodexCollection;
import fr.eriniumgroup.skyzer.codex.CodexCollections;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.codex.CodexService;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Onglet Codex du livre. Le texte d'un fragment non lu n'est jamais envoyé. État complet à l'ouverture, différences
 * ensuite.
 */
public final class CodexScreen {

    public static final String SCREEN = "codex";
    /** Collection regardée par joueur : une chaîne, effacée à la déconnexion. */
    private static final Map<UUID, String> OPEN = new ConcurrentHashMap<>();

    private CodexScreen() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, in) -> open(p));
        WebActionRouter.register(SCREEN, "init", (p, in) -> {
            if (usable(p)) {
                claimPending(p);
                WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, state(p, null)));
            }
        });
        WebActionRouter.register(SCREEN, "trade", CodexScreen::trade);
        WebActionRouter.register(SCREEN, "collection.open", (p, in) -> {
            if (usable(p) && in.get("id") instanceof JsonPrimitive v && v.isString()
                    && CodexCollections.all().containsKey(v.getAsString())) {
                OPEN.put(p.getUUID(), v.getAsString());
                WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, state(p, null)));
            }
        });
    }

    private static void trade(ServerPlayer p, JsonObject in) {
        if (usable(p) && in.get("id") instanceof JsonPrimitive v && v.isString()
                && CodexService.get(p.server).trade(p, v.getAsString())) {
            WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, state(p, null)));
        }
    }

    public static void forget(UUID player) {
        OPEN.remove(player);
    }

    private static boolean usable(ServerPlayer p) {
        return CodexConfig.enabled() && Guard.realPlayer(p);
    }

    /**
     * Un menu de coffre ou d'inventaire est ouvert : l'écran le fermerait. Un écran hybride du mod est admis ici, le
     * joueur y a cliqué un onglet du livre (Courrier).
     */
    private static boolean busy(ServerPlayer p) {
        return p.containerMenu != p.inventoryMenu && !(p.containerMenu instanceof HybridMenu);
    }

    public static void open(ServerPlayer p) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        if (!CodexConfig.enabled()) {
            p.sendSystemMessage(Texts.tr("codex.disabled"));
            return;
        }
        if (!busy(p)) {
            WebNet.open(p, SCREEN, BookTabs.decorate(p, SCREEN, new JsonObject()), null);
        }
    }

    /** Après une lecture : ouvre l'onglet sur le fragment, ou le met à jour si un menu est ouvert. */
    public static void show(ServerPlayer p, String fragmentRef) {
        if (!usable(p)) {
            return;
        }
        if (p.containerMenu == p.inventoryMenu) {
            WebNet.open(p, SCREEN, BookTabs.decorate(p, SCREEN, state(p, fragmentRef)), null);
        } else if (WebSessions.current(p).filter(SCREEN::equals).isPresent()) {
            WebNet.patch(p, SCREEN, patchFor(p, fragmentRef));
        }
    }

    /** Une récompense restée en attente (titre défini depuis) est retentée à l'ouverture de l'onglet. */
    private static void claimPending(ServerPlayer p) {
        CodexService service = CodexService.get(p.server);
        CodexCollections.all().keySet().forEach(id -> service.checkCollection(p, id));
    }

    @Nullable
    private static String openCollection(UUID player) {
        String id = OPEN.get(player);
        if (id != null && CodexCollections.all().containsKey(id)) {
            return id;
        }
        return CodexCollections.all().keySet().stream().findFirst().orElse(null);
    }

    public static JsonObject state(ServerPlayer p, @Nullable String focus) {
        if (focus != null && focus.indexOf('#') > 0) {
            OPEN.put(p.getUUID(), focus.substring(0, focus.indexOf('#')));
        }
        String open = openCollection(p.getUUID());
        JsonObject state = new JsonObject();
        JsonObject collections = new JsonObject();
        CodexCollections.all().values().forEach(c -> collections.add(c.id(), summary(p, c)));
        state.add("collections", collections);
        if (focus != null) {
            state.addProperty("focus", focus);
        }
        CodexCollection c = open == null ? null : CodexCollections.all().get(open);
        if (c == null) {
            return state;
        }
        state.addProperty("open", c.id());
        state.addProperty("doubles", CodexService.get(p.server).doubles(p, c));
        state.addProperty("trade", CodexService.TRADE);
        Set<String> read = CodexService.get(p.server).readOf(p.getUUID());
        JsonObject fragments = new JsonObject();
        for (int i = 0; i < c.fragments().size(); i++) {
            fragments.add(Integer.toString(i), fragment(p, c, i, read.contains(c.id() + "#" + i)));
        }
        state.add("fragments", fragments);
        if (loreUnlocked(p, c)) {
            state.add("lorePages", lore(p, c));
        }
        state.add("rewards", announced(p, c));
        return state;
    }

    /** Ce qui change à la lecture d'un fragment. */
    public static JsonObject patchFor(ServerPlayer p, String fragmentRef) {
        JsonObject patch = new JsonObject();
        int sharp = fragmentRef.indexOf('#');
        CodexCollection c = sharp < 0 ? null : CodexCollections.all().get(fragmentRef.substring(0, sharp));
        if (c == null) {
            return patch;
        }
        JsonObject collections = new JsonObject();
        collections.add(c.id(), summary(p, c));
        patch.add("collections", collections);
        if (c.id().equals(openCollection(p.getUUID()))) {
            String index = fragmentRef.substring(sharp + 1);
            JsonObject fragments = new JsonObject();
            fragments.add(index, fragment(p, c, Integer.parseInt(index), true));
            patch.add("fragments", fragments);
            if (loreUnlocked(p, c)) {
                patch.add("lorePages", lore(p, c));
            }
        }
        return patch;
    }

    private static boolean loreUnlocked(ServerPlayer p, CodexCollection c) {
        CodexService service = CodexService.get(p.server);
        // une récompense déjà donnée reste visible même si la collection s'est agrandie depuis
        return service.isComplete(p.getUUID(), c.id()) || service.rewardedOf(p.getUUID()).contains(c.id());
    }

    private static JsonObject summary(ServerPlayer p, CodexCollection c) {
        CodexService service = CodexService.get(p.server);
        JsonObject o = new JsonObject();
        o.add("title", text(p, c.title()));
        o.addProperty("theme", c.theme().id());
        o.addProperty("read", service.readCount(p.getUUID(), c));
        o.addProperty("total", c.fragments().size());
        o.addProperty("complete", service.isComplete(p.getUUID(), c.id()));
        o.addProperty("rewarded", service.rewardedOf(p.getUUID()).contains(c.id()));
        return o;
    }

    private static JsonObject fragment(ServerPlayer p, CodexCollection c, int i, boolean read) {
        JsonObject o = new JsonObject();
        o.addProperty("read", read);
        if (read) {
            o.add("title", text(p, c.fragments().get(i).title()));
            o.add("text", text(p, c.fragments().get(i).text()));
        }
        return o;
    }

    private static JsonObject lore(ServerPlayer p, CodexCollection c) {
        JsonObject pages = new JsonObject();
        for (int i = 0; i < c.lorePages().size(); i++) {
            JsonObject o = new JsonObject();
            o.add("title", text(p, c.lorePages().get(i).title()));
            o.add("text", text(p, c.lorePages().get(i).text()));
            pages.add(Integer.toString(i), o);
        }
        return pages;
    }

    private static JsonArray announced(ServerPlayer p, CodexCollection c) {
        JsonArray out = new JsonArray();
        out.add(WebJson.item(c.planResult()));
        if (c.eclats() > 0) {
            out.add(Money.format(c.eclats(), Money.locale(p)));
        }
        if (c.xp() > 0) {
            out.add(WebJson.text(Component.translatable("skyzer_beyond.economy.reward.xp_points", c.xp())));
        }
        c.titleReward().map(ContractsFiles.get().titles()::get).ifPresent(t -> out.add(WebJson.text(
                Component.translatable("skyzer_beyond.contracts.reward.title", t.text().toComponent(p.getLanguage())))));
        c.cosmeticReward().map(ContractsFiles.get().cosmetics()::get).ifPresent(x -> out.add(WebJson.text(
                Component.translatable("skyzer_beyond.contracts.reward.cosmetic", x.name().toComponent(p.getLanguage())))));
        return out;
    }

    private static JsonObject text(ServerPlayer p, LocalizedText t) {
        // le texte en ligne suit la langue du joueur ; une clé est traduite par son client
        return WebJson.text(t.toComponent(p.getLanguage()));
    }
}
