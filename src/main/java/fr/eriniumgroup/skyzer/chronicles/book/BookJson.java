package fr.eriniumgroup.skyzer.chronicles.book;

import fr.eriniumgroup.skyzer.chronicles.editor.EditorValidation;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTableEntry;
import fr.eriniumgroup.skyzer.chronicles.objective.EventObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.FluidObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.StatObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ZoneObjective;
import fr.eriniumgroup.skyzer.chronicles.reward.ChoiceReward;
import fr.eriniumgroup.skyzer.core.text.PlaceNames;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraft.tags.ItemTags;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesPermissions;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.editor.StateSize;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.DependencyMode;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.QuestIcon;
import fr.eriniumgroup.skyzer.chronicles.objective.AdvancementObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.BreakObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.CraftObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.KillObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.PlaceObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitBiomeObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitDimensionObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitStructureObjective;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.Util;
import net.minecraft.advancements.Advancement;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Locale;
import javax.annotation.Nullable;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * L'état du livre pour un joueur. Une quête cachée encore verrouillée n'y figure nulle part : ni elle, ni ses liens, ni
 * le compte du chapitre. Aucune valeur {@code null} : elle supprimerait la clé à la fusion des différences.
 */
public final class BookJson {

    private BookJson() {}

    public static JsonObject forPlayer(ServerPlayer p, @Nullable String chapterId) {
        ChroniclesService service = ChroniclesService.get(p.server);
        ChronicleDefinitions defs = ChronicleRepository.get().definitions();
        UUID team = service.teamOf(p.getUUID());
        int act = service.currentAct(p.getUUID());

        JsonObject out = new JsonObject();
        out.addProperty("act", act);
        out.addProperty("canEdit", ChroniclesPermissions.canEdit(p));
        out.addProperty("unclaimed", service.unclaimedCount(p.getUUID()));
        String followed = service.followed(p.getUUID());
        out.addProperty("followed", followed == null ? "" : followed);
        JsonArray groups = new JsonArray();
        for (ChapterGroup g : defs.orderedGroups()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", g.id());
            o.add("title", text(g.title()));
            o.addProperty("color", g.color());
            groups.add(o);
        }
        out.add("groups", groups);
        out.add("chapters", chapters(p, service, team, defs));
        JsonObject index = new JsonObject();
        for (Chapter c : defs.orderedChapters()) {
            if (listed(service, team, defs, c)) {
                visible(service, team, defs, c.id()).forEach(q -> index.add(q.id(), entry(p, service, team, defs, q)));
            }
        }
        out.add("index", index);
        Chapter chapter = chapter(service, team, defs, chapterId, act);
        if (chapter != null) {
            JsonObject c = new JsonObject();
            c.addProperty("id", chapter.id());
            c.add("title", text(chapter.title()));
            c.add("description", text(chapter.description()));
            List<Quest> visible = visible(service, team, defs, chapter.id());
            c.add("order", order(visible));
            JsonObject quests = new JsonObject();
            visible.forEach(q -> quests.add(q.id(), quest(p, service, team, q)));
            c.add("quests", quests);
            c.add("links", links(service, team, visible));
            out.add("chapter", c);
        }
        return fit(out);
    }

    /**
     * Des fichiers écrits à la main peuvent dépasser la taille d'un état : l'envoi échouerait. Les descriptions des
     * quêtes sautent d'abord, puis des quêtes, et le journal le dit.
     */
    private static JsonObject fit(JsonObject out) {
        if (!out.has("chapter") || out.toString().length() <= StateSize.LIMIT) {
            return out;
        }
        JsonObject chapter = out.getAsJsonObject("chapter");
        SkyzerBeyond.LOGGER.error("[Chronicles] book: chapter {} too large, content reduced", chapter.get("id"));
        JsonObject quests = chapter.getAsJsonObject("quests");
        quests.entrySet().forEach(e -> e.getValue().getAsJsonObject().add("description", new JsonObject()));
        JsonArray order = chapter.getAsJsonArray("order");
        while (order.size() > 0 && out.toString().length() > StateSize.LIMIT) {
            for (int n = Math.max(1, order.size() / 8); n > 0; n--) {
                quests.remove(order.remove(order.size() - 1).getAsString());
            }
            JsonArray links = new JsonArray();
            chapter.getAsJsonArray("links").forEach(l -> {
                JsonObject link = l.getAsJsonObject();
                if (quests.has(link.get("from").getAsString()) && quests.has(link.get("to").getAsString())) {
                    links.add(link);
                }
            });
            chapter.add("links", links);
        }
        return out;
    }

    /**
     * Différence après un changement de {@code changed} (JSON Merge Patch) : les quêtes touchées du chapitre affiché et
     * celles qui en dépendent ; une quête redevenue cachée vaut {@code null}.
     */
    public static JsonObject progressPatch(ServerPlayer p, String chapterId, Collection<String> changed) {
        ChroniclesService service = ChroniclesService.get(p.server);
        ChronicleDefinitions defs = ChronicleRepository.get().definitions();
        UUID team = service.teamOf(p.getUUID());

        JsonObject out = new JsonObject();
        out.addProperty("act", service.currentAct(p.getUUID()));
        out.addProperty("unclaimed", service.unclaimedCount(p.getUUID()));

        Set<String> affected = new LinkedHashSet<>(changed);
        boolean structure = changed.stream().anyMatch(id -> service.completions(team, id) > 0
                || defs.quests().containsKey(id) && service.statusOfTeam(team, defs.quests().get(id)) == QuestStatus.HIDDEN);
        // une remise à zéro (plus de progression) peut aussi recacher la suite
        boolean reset = changed.stream().anyMatch(id -> service.progress(p.getUUID(), id) == null);
        structure |= reset;
        if (structure) {
            defs.quests().values().stream().filter(q -> q.dependencies().quests().stream().anyMatch(changed::contains))
                    .forEach(q -> affected.add(q.id()));
            out.add("chapters", chapters(p, service, team, defs));
        }
        JsonObject index = new JsonObject();
        for (String id : affected) {
            Quest q = defs.quests().get(id);
            if (q != null) {
                Chapter c = defs.chapters().get(defs.chapterOfQuest().get(id));
                boolean shown = c != null && listed(service, team, defs, c) && service.statusOfTeam(team, q) != QuestStatus.HIDDEN;
                index.add(id, shown ? entry(p, service, team, defs, q) : com.google.gson.JsonNull.INSTANCE);
            }
        }
        out.add("index", index);

        JsonObject quests = new JsonObject();
        for (String id : affected) {
            Quest q = defs.quests().get(id);
            if (q == null || !chapterId.equals(defs.chapterOfQuest().get(id))) {
                continue;
            }
            if (service.statusOfTeam(team, q) == QuestStatus.HIDDEN) {
                quests.add(id, com.google.gson.JsonNull.INSTANCE);
            } else {
                quests.add(id, quest(p, service, team, q));
            }
        }
        JsonObject chapter = new JsonObject();
        if (quests.size() > 0) {
            chapter.add("quests", quests);
        }
        if (structure && quests.size() > 0) {
            List<Quest> visible = visible(service, team, defs, chapterId);
            chapter.add("order", order(visible));
            chapter.add("links", links(service, team, visible));
        }
        if (chapter.size() > 0) {
            out.add("chapter", chapter);
        }
        return out;
    }

    private static boolean listed(ChroniclesService service, UUID team, ChronicleDefinitions defs, Chapter c) {
        // un chapitre caché n'apparaît qu'une fois entamé
        return !c.hidden() || defs.questsOfChapter(c.id()).stream().anyMatch(q -> service.completions(team, q.id()) > 0);
    }

    /** Une ligne du sommaire, pour chercher et filtrer dans tout le livre. */
    private static JsonObject entry(ServerPlayer p, ChroniclesService service, UUID team, ChronicleDefinitions defs, Quest q) {
        JsonObject o = new JsonObject();
        o.addProperty("chapter", defs.chapterOfQuest().get(q.id()));
        o.add("title", text(q.title()));
        o.addProperty("status", service.statusOfTeam(team, q).name().toLowerCase(Locale.ROOT));
        o.addProperty("claimable", service.claimable(p.getUUID(), q.id()));
        return o;
    }

    private static JsonArray chapters(ServerPlayer p, ChroniclesService service, UUID team, ChronicleDefinitions defs) {
        JsonArray out = new JsonArray();
        for (Chapter c : defs.orderedChapters()) {
            if (!listed(service, team, defs, c)) {
                continue;
            }
            List<Quest> visible = visible(service, team, defs, c.id());
            JsonObject o = new JsonObject();
            o.addProperty("id", c.id());
            o.add("title", text(c.title()));
            o.add("icon", icon(c.icon()));
            o.addProperty("group", c.group());
            o.addProperty("act", c.act());
            o.addProperty("count", visible.size());
            o.addProperty("claim", service.unclaimedIn(p.getUUID(), c.id()));
            o.addProperty("done", visible.stream().filter(q -> service.completions(team, q.id()) > 0).count());
            out.add(o);
        }
        return out;
    }

    /** Le chapitre demandé, sinon le premier de l'Acte courant, sinon le premier. */
    @Nullable
    private static Chapter chapter(ChroniclesService service, UUID team, ChronicleDefinitions defs, @Nullable String id, int act) {
        List<Chapter> listed = defs.orderedChapters().stream().filter(c -> listed(service, team, defs, c)).toList();
        if (id != null) {
            Optional<Chapter> asked = listed.stream().filter(c -> c.id().equals(id)).findFirst();
            if (asked.isPresent()) {
                return asked.get();
            }
        }
        return listed.stream().filter(c -> c.act() == act).findFirst().orElse(listed.stream().findFirst().orElse(null));
    }

    public static List<Quest> visible(ChroniclesService service, UUID team, ChronicleDefinitions defs, String chapterId) {
        return defs.questsOfChapter(chapterId).stream().filter(q -> service.statusOfTeam(team, q) != QuestStatus.HIDDEN)
                .limit(ChroniclesConfig.BOOK_PAGE_SIZE.get()).toList();
    }

    private static JsonArray order(List<Quest> visible) {
        JsonArray order = new JsonArray();
        visible.forEach(q -> order.add(q.id()));
        return order;
    }

    private static JsonArray links(ChroniclesService service, UUID team, List<Quest> visible) {
        Set<String> ids = new LinkedHashSet<>();
        visible.forEach(q -> ids.add(q.id()));
        JsonArray out = new JsonArray();
        for (Quest q : visible) {
            for (String d : q.dependencies().quests()) {
                if (ids.contains(d)) {
                    JsonObject l = new JsonObject();
                    l.addProperty("from", d);
                    l.addProperty("to", q.id());
                    l.addProperty("done", service.completions(team, d) > 0);
                    l.addProperty("any", q.dependencies().mode() != DependencyMode.ALL);
                    out.add(l);
                }
            }
        }
        return out;
    }

    private static JsonObject quest(ServerPlayer p, ChroniclesService service, UUID team, Quest q) {
        QuestStatus status = service.statusOfTeam(team, q);
        JsonObject o = new JsonObject();
        o.add("title", text(q.title()));
        o.add("description", text(q.description()));
        o.add("icon", icon(q.icon()));
        o.addProperty("shape", q.shape().id());
        o.addProperty("size", q.size());
        o.addProperty("color", q.color());
        o.addProperty("border", q.borderColor());
        o.addProperty("x", q.x());
        o.addProperty("y", q.y());
        o.addProperty("optional", q.optional());
        o.addProperty("repeatable", q.repeatable());
        o.addProperty("status", status.name().toLowerCase(java.util.Locale.ROOT));
        o.addProperty("suggested", status.active() && !q.optional()
                && q.dependencies().quests().stream().allMatch(d -> service.completions(team, d) > 0));
        o.addProperty("claimable", service.claimable(p.getUUID(), q.id()));
        // toujours présents : une différence ne retire pas une clé
        o.add("needs", status == QuestStatus.LOCKED ? needs(service, team, q) : new JsonArray());
        o.addProperty("need", q.dependencies().need());

        QuestProgress progress = service.progress(p.getUUID(), q.id());
        o.addProperty("left", status != QuestStatus.COOLDOWN || progress == null ? 0
                : Math.max(0, progress.lastCompletedAt + q.effectiveCooldownSeconds() * 1000 - service.now()));
        // une quête répétable dont le délai est passé repart de zéro, même avant le prochain passage du serveur
        boolean restarted = progress != null && progress.complete && status.active();
        JsonArray objectives = new JsonArray();
        for (int i = 0; i < q.objectives().size(); i++) {
            Objective obj = q.objectives().get(i);
            JsonObject j = new JsonObject();
            j.addProperty("index", i);
            j.addProperty("type", obj.type().serializedName());
            j.addProperty("current", progress == null || restarted ? 0 : progress.counter(i));
            j.addProperty("required", obj.required());
            j.addProperty("consume", obj instanceof ItemObjective item && item.consume());
            j.add("label", obj.label().<JsonElement>map(BookJson::text).orElseGet(() -> WebJson.text(Component.empty())));
            j.add("target", WebJson.text(target(p, obj)));
            ItemStack shown = shown(obj);
            if (!shown.isEmpty()) {
                j.add("icon", WebJson.item(shown));
            }
            objectives.add(j);
        }
        o.add("objectives", objectives);
        JsonArray rewards = new JsonArray();
        q.rewards().forEach(r -> {
            JsonObject j = new JsonObject();
            j.add("icon", WebJson.item(r.icon()));
            j.add("text", WebJson.text(r.describe(Money.locale(p))));
            lots(p, r, j);
            rewards.add(j);
        });
        o.add("rewards", rewards);
        return o;
    }

    /** Ce qui manque à une quête verrouillée ; une quête que le joueur ne voit pas encore garde son nom pour elle. */
    private static JsonArray needs(ChroniclesService service, UUID team, Quest q) {
        ChronicleDefinitions defs = ChronicleRepository.get().definitions();
        JsonArray out = new JsonArray();
        for (String id : q.dependencies().quests()) {
            JsonObject o = new JsonObject();
            Quest needed = defs.quests().get(id);
            Chapter chapter = needed == null ? null : defs.chapters().get(defs.chapterOfQuest().get(id));
            o.addProperty("done", service.completions(team, id) > 0);
            if (chapter != null && listed(service, team, defs, chapter) && service.statusOfTeam(team, needed) != QuestStatus.HIDDEN) {
                o.addProperty("id", id);
                o.add("title", text(needed.title()));
                o.add("icon", icon(needed.icon()));
                o.addProperty("chapter", chapter.id());
                o.add("in", text(chapter.title()));
            }
            out.add(o);
        }
        return out;
    }

    /** Le contenu d'une table : ses chances si le sort décide, ses choix si c'est le joueur. */
    private static void lots(ServerPlayer p, Reward r, JsonObject j) {
        RewardTable table = ChronicleRepository.get().definitions().rewardTables().get(String.valueOf(EditorValidation.tableOf(r)));
        if (table == null) {
            return;
        }
        long total = table.entries().stream().mapToLong(RewardTableEntry::weight).sum();
        JsonArray lots = new JsonArray();
        for (RewardTableEntry e : table.entries()) {
            JsonObject o = new JsonObject();
            JsonArray texts = new JsonArray();
            e.rewards().forEach(x -> texts.add(WebJson.text(x.describe(Money.locale(p)))));
            o.add("texts", texts);
            o.add("icon", WebJson.item(e.rewards().isEmpty() ? r.icon() : e.rewards().get(0).icon()));
            o.addProperty("chance", Math.round(1000.0 * e.weight() / total) / 10.0);
            lots.add(o);
        }
        j.add("lots", lots);
        j.addProperty("choice", r instanceof ChoiceReward);
    }

    /** L'objet à montrer pour cet objectif, vide s'il n'y en a pas. */
    private static ItemStack shown(Objective o) {
        Optional<ResourceLocation> id = Optional.empty(), tag = Optional.empty();
        if (o instanceof ItemObjective i) {
            id = i.item();
            tag = i.tag();
        } else if (o instanceof CraftObjective c) {
            id = c.item();
            tag = c.tag();
        } else if (o instanceof PlaceObjective b) {
            id = b.block();
            tag = b.blockTag();
        } else if (o instanceof BreakObjective b) {
            id = b.block();
            tag = b.blockTag();
        }
        Item item = id.map(ForgeRegistries.ITEMS::getValue).orElse(Items.AIR);
        if (item == Items.AIR && tag.isPresent()) {
            item = ForgeRegistries.ITEMS.tags().getTag(ItemTags.create(tag.get())).stream().findFirst().orElse(Items.AIR);
        }
        return new ItemStack(item);
    }

    /** Ce que l'objectif demande, en une ligne. */
    public static Component goal(ServerPlayer p, Objective o) {
        if (o.label().isPresent()) {
            return o.label().get().toComponent(ChroniclesService.lang(p));
        }
        String type = o instanceof ItemObjective i && i.consume() ? "deliver" : o.type().serializedName();
        return Texts.tr("chronicles.ui.objective." + type).append(" ").append(target(p, o));
    }

    /** Clé : traduite par le client ; texte saisi : la page choisit sa langue. */
    public static JsonElement text(LocalizedText t) {
        if (t.key().isPresent()) {
            return WebJson.text(Component.translatable(t.key().get()));
        }
        JsonObject o = new JsonObject();
        t.byLocale().forEach((locale, value) -> o.addProperty(locale, value.replace("§", "")));
        return o;
    }

    public static JsonObject icon(QuestIcon icon) {
        Item item = ForgeRegistries.ITEMS.getValue(icon.item());
        ItemStack stack = new ItemStack(item == null || item == Items.AIR ? Items.BARRIER : item);
        icon.nbt().ifPresent(n -> stack.setTag(n.copy()));
        return WebJson.item(stack);
    }

    private static Component itemName(Optional<ResourceLocation> item, Optional<ResourceLocation> tag) {
        if (item.isPresent()) {
            Item i = ForgeRegistries.ITEMS.getValue(item.get());
            return i == null || i == Items.AIR ? Component.literal(item.get().toString()) : new ItemStack(i).getHoverName();
        }
        var items = tag.map(t -> ForgeRegistries.ITEMS.tags().getTag(ItemTags.create(t)).stream().limit(2).toList()).orElse(List.of());
        return items.size() == 1 ? new ItemStack(items.get(0)).getHoverName() : tag(tag);
    }

    private static Component tag(Optional<ResourceLocation> tag) {
        return Component.literal(tag.map(PlaceNames::pretty).orElse(""));
    }

    private static Component target(ServerPlayer p, Objective o) {
        if (o instanceof ItemObjective i) {
            return itemName(i.item(), i.tag());
        }
        if (o instanceof CraftObjective c) {
            return itemName(c.item(), c.tag());
        }
        if (o instanceof KillObjective k) {
            if (k.entity().isPresent()) {
                var type = ForgeRegistries.ENTITY_TYPES.getValue(k.entity().get());
                return type == null ? Component.literal(k.entity().get().toString()) : type.getDescription();
            }
            return tag(k.entityTag());
        }
        if (o instanceof EventObjective e) {
            return Texts.tr("chronicles.event." + e.event().id());
        }
        if (o instanceof FluidObjective f) {
            var fluid = f.fluid().map(ForgeRegistries.FLUIDS::getValue).orElse(null);
            return f.fluid().isEmpty() ? tag(f.fluidTag()) : fluid == null ? Component.literal(f.fluid().get().toString())
                    : fluid.getFluidType().getDescription();
        }
        if (o instanceof ZoneObjective z) {
            return PlaceNames.dimension(z.dimension()).copy().append(" (" + z.x() + ", " + z.y() + ", " + z.z() + ")");
        }
        if (o instanceof StatObjective s) {
            return Component.translatable("stat." + s.stat().toString().replace(':', '.'));
        }
        if (o instanceof PlaceObjective b) {
            return blockName(b.block(), b.blockTag());
        }
        if (o instanceof BreakObjective b) {
            return blockName(b.block(), b.blockTag());
        }
        if (o instanceof VisitBiomeObjective b) {
            return b.biome().<Component>map(id -> Component.translatable(Util.makeDescriptionId("biome", id)))
                    .orElseGet(() -> tag(b.biomeTag()));
        }
        if (o instanceof VisitDimensionObjective d) {
            return PlaceNames.dimension(d.dimension());
        }
        if (o instanceof VisitStructureObjective s) {
            return s.structure().<Component>map(PlaceNames::structure).orElseGet(() -> tag(s.structureTag()));
        }
        if (o instanceof AdvancementObjective a) {
            Advancement adv = p.server.getAdvancements().getAdvancement(a.advancement());
            return adv != null && adv.getDisplay() != null ? adv.getDisplay().getTitle()
                    : Component.literal(a.advancement().toString());
        }
        return Component.empty();
    }

    private static Component blockName(Optional<ResourceLocation> block, Optional<ResourceLocation> tag) {
        if (block.isPresent()) {
            var b = ForgeRegistries.BLOCKS.getValue(block.get());
            return b == null ? Component.literal(block.get().toString()) : b.getName();
        }
        return tag(tag);
    }
}
