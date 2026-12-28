package fr.eriniumgroup.skyzer.contracts.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.contracts.ContractHints;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractTargets;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategories;
import fr.eriniumgroup.skyzer.contracts.category.ContractCategory;
import fr.eriniumgroup.skyzer.contracts.category.OrdersCategory;
import fr.eriniumgroup.skyzer.contracts.draw.ResetClock;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.profile.AvatarJson;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticDefinition;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticService;
import fr.eriniumgroup.skyzer.contracts.profile.TitleDefinition;
import fr.eriniumgroup.skyzer.contracts.profile.TitleService;
import fr.eriniumgroup.skyzer.contracts.reputation.ReputationTier;
import fr.eriniumgroup.skyzer.contracts.reputation.TierMath;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.ReputationTiers;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.time.Instant;
import java.util.*;

/** États envoyés aux pages des Contrats. Tout champ est toujours présent (différences fusionnées côté client). */
public final class ContractsViews {

    private ContractsViews() {}

    /** La Plaque d'un Ordre, articles réservés compris. */
    public static JsonObject plaqueState(ServerPlayer p, SkyzerOrder order) {
        return plaque(p, order, PlaqueShop.reserved(p.server, order));
    }

    private static String lang(ServerPlayer p) {
        return "fr".equals(Money.locale(p).getLanguage()) ? "fr_fr" : "en_us";
    }

    static JsonObject card(ServerPlayer p, Contract c) {
        ContractService service = ContractService.get(p.server);
        Locale locale = Money.locale(p);
        JsonObject o = new JsonObject();
        o.addProperty("id", c.id.toString());
        o.addProperty("order", c.order.id());
        o.addProperty("period", c.period.id());
        o.addProperty("type", c.type.id());
        o.add("label", WebJson.text(ContractTargets.label(c)));
        o.add("icon", WebJson.item(ContractTargets.icon(c)));
        hints(o, c);
        o.addProperty("required", c.required);
        o.addProperty("progress", c.progress);
        o.addProperty("completed", c.completed);
        o.addProperty("difficulty", c.difficulty.id());
        o.addProperty("boss", c.boss);
        JsonArray rewards = new JsonArray();
        for (Reward r : c.rewards) {
            rewards.add(WebJson.text(r.describe(locale)));
        }
        o.add("rewards", rewards);
        String category = "";
        if (!c.category.equals(OrdersCategory.ID)) {
            category = ContractCategories.all().stream().filter(x -> x.id().equals(c.category)).findFirst()
                    .map(ContractCategory::title).map(t -> t.toComponent(lang(p)).getString()).orElse(c.category);
        }
        o.addProperty("category", category);
        o.addProperty("deliverable", service.countDeliverable(p, c));
        var warehouse = WarehouseService.get(p.server).contracts();
        o.addProperty("warehouse", warehouse.offer(p, c));
        o.addProperty("coming", warehouse.coming(c.id));
        o.addProperty("canReroll", !c.completed && !(c.type == ContractType.DELIVERY && c.progress > 0));
        return o;
    }

    /** Ce qui compte, son icône, et où aller. */
    public static void hints(JsonObject o, Contract c) {
        o.add("how", WebJson.text(ContractHints.how(c)));
        o.add("howIcon", WebJson.item(ContractHints.icon(c)));
        Component where = ContractHints.where(c);
        o.add("where", where == null ? com.google.gson.JsonNull.INSTANCE : WebJson.text(where));
    }

    /** Contrats triés : quotidiens puis hebdomadaires, par emplacement. */
    public static List<Contract> sorted(ServerPlayer p, SkyzerOrder only) {
        return ContractService.get(p.server).listOf(p.getUUID()).stream()
                .filter(c -> only == null || c.order == only)
                .sorted(Comparator.<Contract, ContractPeriod>comparing(c -> c.period).thenComparing(c -> c.category)
                        .thenComparingInt(c -> c.slot))
                .toList();
    }

    static JsonArray order(List<Contract> contracts) {
        JsonArray a = new JsonArray();
        contracts.forEach(c -> a.add(c.id.toString()));
        return a;
    }

    static JsonObject reroll(ServerPlayer p) {
        JsonObject o = new JsonObject();
        o.addProperty("price", ContractService.get(p.server).nextRerollPrice(p.getUUID()));
        return o;
    }

    static JsonObject reputation(ServerPlayer p, SkyzerOrder order) {
        long value = ReputationService.get(p.server).get(p.getUUID(), order);
        String lang = lang(p);
        JsonObject o = new JsonObject();
        o.addProperty("reputation", value);
        ReputationTier current = null;
        for (ReputationTier t : ContractsFiles.get().reputation().getOrDefault(order, List.of())) {
            if (t.min() <= value) {
                current = t;
            }
        }
        o.addProperty("tier", current == null ? "" : current.id());
        o.addProperty("tierName", current == null ? "" : current.name().toComponent(lang).getString());
        long floor = current == null ? 0 : current.min();
        OptionalLong next = TierMath.nextThreshold(value, ReputationTiers.thresholds(order));
        o.addProperty("floor", floor);
        o.addProperty("next", next.orElse(0));
        return o;
    }

    private static JsonObject common(ServerPlayer p) {
        ResetClock clock = ContractsConfig.clock();
        Instant now = Instant.now();
        JsonObject o = new JsonObject();
        o.addProperty("now", now.toEpochMilli());
        o.addProperty("dailyReset", clock.nextReset(ContractPeriod.DAILY, now).toInstant().toEpochMilli());
        o.addProperty("weeklyReset", clock.nextReset(ContractPeriod.WEEKLY, now).toInstant().toEpochMilli());
        o.add("reroll", reroll(p));
        return o;
    }

    private static JsonObject cards(ServerPlayer p, List<Contract> contracts) {
        JsonObject o = new JsonObject();
        contracts.forEach(c -> o.add(c.id.toString(), card(p, c)));
        return o;
    }

    static JsonObject profile(ServerPlayer p) {
        String lang = lang(p);
        JsonObject o = new JsonObject();
        o.add("avatar", AvatarJson.of(p.server, p.getUUID()));

        TitleService titles = TitleService.get(p.server);
        Set<String> unlockedTitles = titles.unlocked(p.getUUID());
        String activeTitle = titles.activeTitle(p.getUUID()).map(TitleDefinition::id).orElse("");
        JsonArray list = new JsonArray();
        ContractsFiles.get().titles().values().forEach(t -> {
            if (unlockedTitles.contains(t.id())) {
                JsonObject e = new JsonObject();
                e.addProperty("id", t.id());
                e.addProperty("name", t.text().toComponent(lang).getString());
                e.addProperty("color", t.color());
                e.addProperty("active", t.id().equals(activeTitle));
                list.add(e);
            }
        });
        o.add("titles", list);

        CosmeticService cosmetics = CosmeticService.get(p.server);
        Set<String> unlocked = cosmetics.unlocked(p.getUUID());
        String particle = cosmetics.activeParticle(p.getUUID()).map(CosmeticDefinition::id).orElse("");
        String frame = cosmetics.activeFrameId(p.getUUID()).orElse("");
        JsonArray particles = new JsonArray();
        JsonArray frames = new JsonArray();
        ContractsFiles.get().cosmetics().values().forEach(c -> {
            if (unlocked.contains(c.id())) {
                boolean isFrame = c.kind() == CosmeticDefinition.Kind.FRAME;
                JsonObject e = new JsonObject();
                e.addProperty("id", c.id());
                e.addProperty("name", c.name().toComponent(lang).getString());
                e.addProperty("active", c.id().equals(isFrame ? frame : particle));
                (isFrame ? frames : particles).add(e);
            }
        });
        o.add("particles", particles);
        o.add("frames", frames);
        return o;
    }

    public static JsonObject contracts(ServerPlayer p) {
        JsonObject o = common(p);
        List<Contract> list = sorted(p, null);
        o.add("contracts", cards(p, list));
        o.add("order", order(list));
        JsonObject orders = new JsonObject();
        for (SkyzerOrder s : SkyzerOrder.values()) {
            orders.add(s.id(), reputation(p, s));
        }
        o.add("orders", orders);
        o.add("profile", profile(p));
        return o;
    }

    static JsonObject plaque(ServerPlayer p, SkyzerOrder order, List<PlaqueShop.Line> shop) {
        JsonObject o = common(p);
        o.addProperty("plaque", order.id());
        List<Contract> list = sorted(p, order);
        o.add("contracts", cards(p, list));
        o.add("order", order(list));
        JsonObject orders = new JsonObject();
        orders.add(order.id(), reputation(p, order));
        o.add("orders", orders);
        o.add("avatar", AvatarJson.of(p.server, p.getUUID()));

        String lang = lang(p);
        long value = ReputationService.get(p.server).get(p.getUUID(), order);
        JsonArray tiers = new JsonArray();
        for (ReputationTier t : ContractsFiles.get().reputation().getOrDefault(order, List.of())) {
            JsonObject e = new JsonObject();
            e.addProperty("name", t.name().toComponent(lang).getString());
            e.addProperty("min", t.min());
            e.addProperty("reached", t.min() <= value);
            JsonArray unlocks = new JsonArray();
            t.titles().forEach(id -> Optional.ofNullable(ContractsFiles.get().titles().get(id))
                    .ifPresent(d -> unlocks.add(d.text().toComponent(lang).getString())));
            t.cosmetics().forEach(id -> Optional.ofNullable(ContractsFiles.get().cosmetics().get(id))
                    .ifPresent(d -> unlocks.add(d.name().toComponent(lang).getString())));
            e.add("unlocks", unlocks);
            tiers.add(e);
        }
        o.add("tiers", tiers);
        JsonArray articles = new JsonArray();
        for (PlaqueShop.Line line : shop) {
            JsonObject e = new JsonObject();
            e.add("icon", WebJson.item(line.stack()));
            e.add("name", WebJson.text(line.stack().getHoverName()));
            e.addProperty("tier", line.tier());
            articles.add(e);
        }
        o.add("articles", articles);
        return o;
    }
}
