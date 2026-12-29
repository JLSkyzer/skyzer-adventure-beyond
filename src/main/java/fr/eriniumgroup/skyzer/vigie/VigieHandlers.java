package fr.eriniumgroup.skyzer.vigie;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.vigie.logic.Condition;
import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import fr.eriniumgroup.skyzer.vigie.logic.Watch;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Optional;

/**
 * Actions de l'écran « vigie ». La Vigie visée est toujours celle de la session ouverte par le serveur, jamais une
 * position venue de la page ; chaque action revérifie distance et droit de gestion.
 */
public final class VigieHandlers {

    public static final String SCREEN = "vigie";

    private static final double REACH = 8.0;
    private static final int MAX_QUERY = 64;
    private static final int MAX_PAGE = 999;
    private static final String ERROR = "skyzer_beyond.vigie.ui.error.";

    private VigieHandlers() {}

    public static void register() {
        WebActionRouter.register(SCREEN, "load", VigieHandlers::load);
        WebActionRouter.register(SCREEN, "search", VigieHandlers::search);
        WebActionRouter.register(SCREEN, "save", VigieHandlers::save);
    }

    /** Ouvre l'écran ; l'appelant a déjà vérifié le droit de gestion. */
    public static void open(ServerPlayer p, VigieBlockEntity be) {
        WebNet.open(p, SCREEN, state(be), be.getBlockPos());
    }

    private static Optional<VigieBlockEntity> target(ServerPlayer p) {
        if (!Guard.realPlayer(p) || !VigieConfig.enabled()
                || !WebSessions.current(p).filter(SCREEN::equals).isPresent()) {
            return Optional.empty();
        }
        Optional<BlockPos> pos = WebSessions.pos(p);
        if (pos.isEmpty() || !Guard.near(p, pos.get(), REACH)) {
            return Optional.empty();
        }
        return p.serverLevel().getBlockEntity(pos.get()) instanceof VigieBlockEntity be && WarehouseAccess.may(p, be, WarehouseRight.MANAGE)
                ? Optional.of(be) : Optional.empty();
    }

    public static void load(ServerPlayer p, JsonObject payload) {
        target(p).ifPresent(be -> WebNet.push(p, SCREEN, state(be)));
    }

    public static void save(ServerPlayer p, JsonObject payload) {
        VigieBlockEntity be = target(p).orElse(null);
        if (be == null) {
            return;
        }
        JsonElement json = payload.get("settings");
        VigieSettings settings = json == null ? null
                : VigieSettings.CODEC.parse(JsonOps.INSTANCE, json).result().orElse(null);
        Optional<String> error = settings == null ? Optional.of(ERROR + "invalid")
                : settings.validate(VigieConfig.maxConditions(), VigieConfig.minIntervalTicks())
                        .or(() -> unknownItem(settings));
        if (error.isPresent()) {
            patchError(p, error.get());
            return;
        }
        be.applySettings(settings);
        // tous ceux qui regardent cette Vigie reçoivent les nouveaux réglages
        for (ServerPlayer viewer : viewers(be)) {
            JsonObject patch = new JsonObject();
            putSettings(patch, be, true);
            patch.add("error", JsonNull.INSTANCE);
            if (viewer == p) {
                patch.addProperty("saved", p.serverLevel().getGameTime());
            }
            patch.add("counts", new JsonArray());
            WebNet.patch(viewer, SCREEN, patch);
        }
    }

    private static Optional<String> unknownItem(VigieSettings s) {
        boolean ok = s.conditions().stream().map(Condition::item).allMatch(VigieHandlers::exists)
                && s.analogItem().map(VigieHandlers::exists).orElse(true);
        return ok ? Optional.empty() : Optional.of(ERROR + "unknown_item");
    }

    private static boolean exists(WatchedItem w) {
        Item item = ForgeRegistries.ITEMS.getValue(Watch.shown(w.item()));
        return item != null && item != Items.AIR;
    }

    public static void search(ServerPlayer p, JsonObject payload) {
        VigieBlockEntity be = target(p).orElse(null);
        if (be == null) {
            return;
        }
        results(be, payload).ifPresent(r -> {
            JsonObject patch = new JsonObject();
            patch.add("results", r);
            WebNet.patch(p, SCREEN, patch);
        });
    }

    /** Résultats d'une recherche, ou vide si la demande est mal formée. */
    public static Optional<JsonObject> results(VigieBlockEntity be, JsonObject payload) {
        String text = string(payload, "text").orElse("");
        String source = string(payload, "source").orElse("");
        int page = integer(payload, "page");
        if (text.length() > MAX_QUERY || (!text.isEmpty() && !Guard.shortString(text, MAX_QUERY))
                || !Guard.between(page, 0, MAX_PAGE)
                || !(source.equals("network") || source.equals("registry"))) {
            return Optional.empty();
        }
        int size = StockPaging.PAGE_SIZE;
        JsonArray entries = new JsonArray(), watches = new JsonArray();
        if (source.equals("network")) {
            StockSource stock = be.stockSource();
            // l'Entrepôt lui-même d'abord ; la page les cherche par leur nom traduit
            boolean online = stock.online();
            for (Watch w : online && page == 0 && text.isEmpty() ? Watch.values() : new Watch[0]) {
                JsonObject o = entry(w.icon, null), start = new JsonObject();
                o.addProperty("id", w.id.toString());
                start.addProperty("op", w.op.key());
                start.addProperty("threshold", w.threshold);
                o.add("start", start);
                watches.add(o);
            }
            List<StockEntry> found = online ? stock.contents(text, page, size) : List.of();
            for (StockEntry e : found) {
                JsonObject o = entry(e.item(), e.nbt().orElse(null));
                if (o != null) {
                    o.addProperty("count", e.count());
                    entries.add(o);
                }
            }
        } else {
            for (ResourceLocation id : ItemNames.search(text, page, size)) {
                Item item = ForgeRegistries.ITEMS.getValue(id);
                if (item != null) {
                    JsonObject o = entry(id, new ItemStack(item).getTag());
                    if (o != null) {
                        entries.add(o);
                    }
                }
            }
        }
        JsonObject out = new JsonObject();
        out.addProperty("seq", integer(payload, "seq"));
        out.addProperty("source", source);
        out.addProperty("text", text);
        out.addProperty("page", page);
        out.addProperty("more", entries.size() >= size);
        watches.addAll(entries);
        out.add("entries", watches);
        return Optional.of(out);
    }

    /** Un choix d'objet : identifiant, NBT s'il reste petit (sinon seule la correspondance « toutes variantes »). */
    private static JsonObject entry(ResourceLocation id, CompoundTag tag) {
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) {
            return null;
        }
        JsonObject o = new JsonObject();
        o.addProperty("id", id.toString());
        ItemStack stack = new ItemStack(item);
        if (tag != null && !tag.isEmpty()) {
            if (tag.toString().length() <= WatchedItem.MAX_NBT_CHARS) {
                stack.setTag(tag.copy());
                o.addProperty("nbt", tag.toString());
            } else {
                o.addProperty("tooBig", true);
            }
        }
        o.add("icon", WebJson.item(stack));
        return o;
    }

    /** État complet envoyé à l'ouverture. */
    public static JsonObject state(VigieBlockEntity be) {
        JsonObject o = new JsonObject();
        putSettings(o, be, false);
        o.addProperty("signal", be.signal());
        o.addProperty("online", be.online());
        o.add("counts", counts(be));
        o.addProperty("maxConditions", VigieConfig.maxConditions());
        o.addProperty("minInterval", VigieConfig.minIntervalTicks());
        return o;
    }

    /**
     * Réglages et icônes. En différence (merge patch), un objet analogique absent doit être envoyé à {@code null},
     * sinon la page garderait l'ancien.
     */
    private static void putSettings(JsonObject out, VigieBlockEntity be, boolean patch) {
        VigieSettings s = be.settings();
        JsonObject json = VigieSettings.CODEC.encodeStart(JsonOps.INSTANCE, s).result()
                .map(JsonElement::getAsJsonObject).orElseGet(JsonObject::new);
        if (patch && s.analogItem().isEmpty()) {
            json.add("analogItem", JsonNull.INSTANCE);
        }
        if (patch && json.get("analogItem") instanceof JsonObject item) {
            // le codec omet les valeurs par défaut et un merge patch fusionne : sans cela la page garderait
            // le NBT et le mode strict de l'objet précédent, puis les enregistrerait sur le nouveau
            if (!item.has("nbt")) {
                item.add("nbt", JsonNull.INSTANCE);
            }
            if (!item.has("strict")) {
                item.addProperty("strict", false);
            }
        }
        out.add("settings", json);
        JsonArray icons = new JsonArray();
        for (Condition c : s.conditions()) {
            icons.add(icon(c.item()));
        }
        out.add("icons", icons);
        if (s.analogItem().isPresent()) {
            out.add("analogIcon", icon(s.analogItem().get()));
        } else if (patch) {
            out.add("analogIcon", JsonNull.INSTANCE);
        }
    }

    private static JsonObject icon(WatchedItem w) {
        Item item = ForgeRegistries.ITEMS.getValue(Watch.shown(w.item()));
        ItemStack stack = new ItemStack(item == null || item == Items.AIR ? Items.BARRIER : item);
        w.nbt().ifPresent(t -> stack.setTag(t.copy()));
        return WebJson.item(stack);
    }

    private static JsonArray counts(VigieBlockEntity be) {
        JsonArray a = new JsonArray();
        for (long c : be.displayCounts()) {
            a.add(new JsonPrimitive(c));
        }
        return a;
    }

    private static List<ServerPlayer> viewers(VigieBlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level)) {
            return List.of();
        }
        return level.players().stream()
                .filter(p -> WebSessions.current(p).filter(SCREEN::equals).isPresent()
                        && WebSessions.pos(p).filter(be.getBlockPos()::equals).isPresent()
                        && WarehouseAccess.may(p, be, WarehouseRight.MANAGE)
                        && Guard.near(p, be.getBlockPos(), REACH))
                .toList();
    }

    /** Signal, état du réseau et quantités, aux écrans ouverts sur cette Vigie. */
    static void pushLive(VigieBlockEntity be) {
        List<ServerPlayer> viewers = viewers(be);
        if (viewers.isEmpty()) {
            return;
        }
        JsonObject patch = new JsonObject();
        patch.addProperty("signal", be.signal());
        patch.addProperty("online", be.online());
        patch.add("counts", counts(be));
        viewers.forEach(p -> WebNet.patch(p, SCREEN, patch));
    }

    private static void patchError(ServerPlayer p, String key) {
        // le numéro fait revoir à la page une erreur identique à la précédente (une différence vide ne la signalerait pas)
        JsonObject patch = new JsonObject();
        patch.addProperty("error", key);
        patch.addProperty("errorAt", p.serverLevel().getGameTime());
        WebNet.patch(p, SCREEN, patch);
    }

    private static Optional<String> string(JsonObject o, String key) {
        return o.get(key) instanceof JsonPrimitive p && p.isString() ? Optional.of(p.getAsString()) : Optional.empty();
    }

    private static int integer(JsonObject o, String key) {
        if (o.get(key) instanceof JsonPrimitive p && p.isNumber()) {
            return p.getAsInt();
        }
        return 0;
    }
}
