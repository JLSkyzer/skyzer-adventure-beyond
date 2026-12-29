package fr.eriniumgroup.skyzer.spawn.tavern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.economy.reward.ItemDelivery;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Écran de l'Aubergiste : catalogue, prix, effets lisibles ; achat atomique (débit puis remise dans le même appel). */
public final class TavernScreen {

    public static final String SCREEN = "taverne";
    public static final int MAX_COUNT = 16;

    private TavernScreen() {}

    public static void declare() {
        WebScreens.declare("taverne", "skyzer_beyond.spawn.taverne.");
        WebActionRouter.register(SCREEN, "buy", TavernScreen::onBuy);
    }

    public static void open(ServerPlayer p, BlockPos pos) {
        WebNet.open(p, SCREEN, state(p), pos);
    }

    static JsonObject state(ServerPlayer p) {
        JsonObject out = new JsonObject();
        JsonArray list = new JsonArray();
        for (TavernEntry e : TavernCatalog.entries(TavernConfig.maxEffectTicks())) {
            JsonObject o = new JsonObject();
            o.addProperty("id", e.id());
            o.addProperty("kind", e.kind());
            JsonObject names = new JsonObject();
            e.name().forEach(names::addProperty);
            o.add("name", names);
            o.addProperty("priceText", Money.format(e.priceCents(), Locale.ENGLISH));
            o.addProperty("priceCents", e.priceCents());
            o.add("icon", WebJson.item(new ItemStack(e.drink() ? SpawnBlocks.TAVERN_DRINK.get() : SpawnBlocks.TAVERN_MEAL.get())));
            JsonArray effects = new JsonArray();
            for (TavernEntry.EffectSpec s : e.effects()) {
                var eff = BuiltInRegistries.MOB_EFFECT.get(s.effect());
                if (eff != null) {
                    JsonObject x = new JsonObject();
                    x.add("name", WebJson.text(eff.getDisplayName()));
                    x.addProperty("level", s.amplifier() + 1);
                    x.addProperty("seconds", s.durationTicks() / 20);
                    effects.add(x);
                }
            }
            o.add("effects", effects);
            list.add(o);
        }
        out.add("entries", list);
        out.addProperty("balance", EconomyService.get(p.server).balance(p.getUUID()));
        out.addProperty("staff", Guard.realPlayer(p) && Perms.isStaff(p));
        return out;
    }

    /** Achat : valide l'entrée, débite, remet ; solde insuffisant → rien donné. Renvoie vrai si l'achat a eu lieu. */
    public static boolean buy(ServerPlayer p, String id, int count) {
        if (count < 1 || count > MAX_COUNT) {
            return false;
        }
        Optional<TavernEntry> entry = TavernCatalog.entries(TavernConfig.maxEffectTicks()).stream().filter(e -> e.id().equals(id)).findFirst();
        if (entry.isEmpty()) {
            return false;
        }
        TavernEntry e = entry.get();
        var result = EconomyService.get(p.server).debit(p.getUUID(), e.priceCents() * count, TxType.SHOP_BUY, "tavern:" + e.id());
        if (!result.ok()) {
            return false;
        }
        EconomyService.get(p.server).handled(p, -e.priceCents() * count);
        ItemStack stack = TavernItem.stack(e.drink() ? SpawnBlocks.TAVERN_DRINK.get() : SpawnBlocks.TAVERN_MEAL.get(), e, count);
        ItemDelivery.giveOrMail(p, List.of(stack), MailKind.REWARD, Component.translatable("skyzer_beyond.spawn.taverne.mail_subject"), "tavern:" + e.id());
        return true;
    }

    private static void onBuy(ServerPlayer p, JsonObject in) {
        var pos = WebSessions.pos(p);
        if (!Guard.realPlayer(p) || pos.isEmpty() || !in.has("id") || !in.has("count") || !in.get("id").isJsonPrimitive() || !in.get("count").isJsonPrimitive()) {
            return;
        }
        if (!Guard.near(p, p.level().dimension(), pos.get(), 8)) {
            return;
        }
        boolean ok = buy(p, in.get("id").getAsString(), in.get("count").getAsInt());
        JsonObject o = new JsonObject();
        o.addProperty("balance", EconomyService.get(p.server).balance(p.getUUID()));
        o.add("message", WebJson.answer(ok, Texts.tr(ok ? "spawn.taverne.bought" : "spawn.taverne.not_enough_money")));
        WebNet.patch(p, SCREEN, o);
    }
}
