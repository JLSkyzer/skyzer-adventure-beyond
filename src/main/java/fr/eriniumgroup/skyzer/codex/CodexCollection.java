package fr.eriniumgroup.skyzer.codex;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Une collection du Codex, lue dans {@code config/skyzer_beyond/codex/<id>.json}. Les quatre familles de récompense
 * sont exigées (§12.1) ; un champ inconnu est une erreur. La lecture ne touche à aucun registre (testable en JUnit) :
 * l'existence de l'objet du plan est vérifiée au chargement par {@link CodexCollections}.
 */
public record CodexCollection(String id, LocalizedText title, CodexTheme theme, List<CodexFragmentDef> fragments,
                              List<CodexFragmentDef> lorePages, Optional<String> titleReward,
                              Optional<String> cosmeticReward, PlanSpec plan, long eclats, int xp,
                              List<Reward> extraRewards, boolean ownDoublesOnly) {

    public static final int MAX_FRAGMENTS = 64;
    public static final int MAX_LORE_PAGES = 16;
    public static final int MAX_EXTRA = 16;
    public static final int MAX_TITLE_CHARS = 96;
    public static final int MAX_TEXT_CHARS = 2_000;
    private static final long MAX_ECLATS = 1_000_000_000_000L;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{1,48}");

    /** Ce que rend le plan : objet, quantité, données en SNBT. */
    public record PlanSpec(String item, int count, Optional<String> nbt) {
    }

    /** La pile que le plan donne ; vide si l'objet n'existe pas. */
    public ItemStack planResult() {
        ResourceLocation rl = ResourceLocation.tryParse(plan.item());
        Item item = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item, plan.count());
        if (plan.nbt().isPresent()) {
            CompoundTag tag = parseTag(plan.nbt().get());
            if (!tag.isEmpty()) {
                stack.setTag(tag);
            }
        }
        return stack;
    }

    private static CompoundTag parseTag(String snbt) {
        try {
            return TagParser.parseTag(snbt);
        } catch (Exception e) {
            throw new IllegalArgumentException("unreadable plan.nbt: " + e.getMessage());
        }
    }

    public static CodexCollection parse(JsonElement root, String expectedId) {
        JsonObject o = object(root, "root");
        only(o, "root", Set.of("id", "title", "theme", "fragments", "rewards", "own_doubles_only"));
        String id = ident(o.get("id"), "id");
        if (!id.equals(expectedId)) {
            throw bad("id '" + id + "' differs from the file name '" + expectedId + "'");
        }
        LocalizedText title = text(o.get("title"), "title", MAX_TITLE_CHARS);
        String themeId = string(o.get("theme"), "theme");
        CodexTheme theme = CodexTheme.byId(themeId).orElseThrow(() -> bad("unknown theme: " + themeId));
        List<CodexFragmentDef> fragments = pages(o.get("fragments"), "fragments", MAX_FRAGMENTS);

        JsonObject r = object(o.get("rewards"), "rewards");
        only(r, "rewards", Set.of("lore_pages", "title", "cosmetic", "plan", "eclats", "xp", "extra"));
        List<CodexFragmentDef> lore = pages(r.get("lore_pages"), "rewards.lore_pages", MAX_LORE_PAGES);
        Optional<String> titleReward = r.has("title") ? Optional.of(ident(r.get("title"), "rewards.title")) : Optional.empty();
        Optional<String> cosmetic = r.has("cosmetic")
                ? Optional.of(ident(r.get("cosmetic"), "rewards.cosmetic")) : Optional.empty();
        if (titleReward.isEmpty() && cosmetic.isEmpty()) {
            throw bad("rewards: a 'title' or a 'cosmetic' is required");
        }
        JsonObject p = object(r.get("plan"), "rewards.plan");
        only(p, "rewards.plan", Set.of("item", "count", "nbt"));
        String item = string(p.get("item"), "rewards.plan.item");
        if (ResourceLocation.tryParse(item) == null || item.indexOf(':') < 0) {
            throw bad("invalid rewards.plan.item: " + item);
        }
        int count = p.has("count") ? (int) integer(p.get("count"), "rewards.plan.count", 1, 64) : 1;
        Optional<String> nbt = p.has("nbt") ? Optional.of(string(p.get("nbt"), "rewards.plan.nbt")) : Optional.empty();
        nbt.ifPresent(CodexCollection::parseTag);
        long eclats = r.has("eclats") ? integer(r.get("eclats"), "rewards.eclats", 0, MAX_ECLATS) : 0;
        int xp = r.has("xp") ? (int) integer(r.get("xp"), "rewards.xp", 0, 1_000_000) : 0;
        if (eclats == 0 && xp == 0) {
            throw bad("rewards: 'eclats' or 'xp' must be positive");
        }
        List<Reward> extra = new ArrayList<>();
        if (r.has("extra")) {
            JsonArray a = array(r.get("extra"), "rewards.extra", 0, MAX_EXTRA);
            for (JsonElement e : a) {
                extra.add(Reward.CODEC.parse(JsonOps.INSTANCE, e).result()
                        .orElseThrow(() -> bad("rewards.extra: invalid reward: " + e)));
            }
        }
        return new CodexCollection(id, title, theme, fragments, lore, titleReward, cosmetic,
                new PlanSpec(item, count, nbt), eclats, xp, List.copyOf(extra),
                o.has("own_doubles_only") && o.get("own_doubles_only").getAsBoolean());
    }

    private static List<CodexFragmentDef> pages(@Nullable JsonElement e, String where, int max) {
        List<CodexFragmentDef> out = new ArrayList<>();
        for (JsonElement x : array(e, where, 1, max)) {
            JsonObject o = object(x, where);
            only(o, where, Set.of("title", "text"));
            out.add(new CodexFragmentDef(text(o.get("title"), where + ".title", MAX_TITLE_CHARS),
                    text(o.get("text"), where + ".text", MAX_TEXT_CHARS)));
        }
        return List.copyOf(out);
    }

    private static LocalizedText text(@Nullable JsonElement e, String where, int max) {
        if (e == null) {
            throw bad(where + ": text expected");
        }
        LocalizedText t = LocalizedText.CODEC.parse(JsonOps.INSTANCE, e).result()
                .orElseThrow(() -> bad(where + ": invalid text"));
        if (t.byLocale().values().stream().anyMatch(v -> v.length() > max)) {
            throw bad(where + ": more than " + max + " characters");
        }
        return t;
    }

    private static IllegalArgumentException bad(String message) {
        return new IllegalArgumentException(message);
    }

    private static JsonObject object(@Nullable JsonElement e, String where) {
        if (e == null || !e.isJsonObject()) {
            throw bad(where + ": object expected");
        }
        return e.getAsJsonObject();
    }

    private static JsonArray array(@Nullable JsonElement e, String where, int min, int max) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() < min || e.getAsJsonArray().size() > max) {
            throw bad(where + ": list of " + min + " to " + max + " entries expected");
        }
        return e.getAsJsonArray();
    }

    private static void only(JsonObject o, String where, Set<String> allowed) {
        for (String key : o.keySet()) {
            if (!allowed.contains(key)) {
                throw bad(where + ": unknown field '" + key + "'");
            }
        }
    }

    private static String string(@Nullable JsonElement e, String where) {
        if (e instanceof JsonPrimitive p && p.isString()) {
            return p.getAsString();
        }
        throw bad(where + ": string expected");
    }

    private static String ident(@Nullable JsonElement e, String where) {
        String s = string(e, where);
        if (!ID.matcher(s).matches()) {
            throw bad(where + ": [a-z0-9_] id expected: " + s);
        }
        return s;
    }

    private static long integer(@Nullable JsonElement e, String where, long min, long max) {
        if (e instanceof JsonPrimitive p && p.isNumber()) {
            try {
                long v = p.getAsBigDecimal().longValueExact();
                if (v >= min && v <= max) {
                    return v;
                }
            } catch (ArithmeticException ignored) {
                // décimal ou hors limites : refusé ci-dessous
            }
        }
        throw bad(where + ": integer from " + min + " to " + max + " expected");
    }
}
