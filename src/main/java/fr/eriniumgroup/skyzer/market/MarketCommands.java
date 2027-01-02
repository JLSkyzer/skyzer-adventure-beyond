package fr.eriniumgroup.skyzer.market;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.web.CatalogJson;
import fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;

/** {@code /skz market <objet>} : prix d'achat et de rachat courants, historique du rachat (nœud {@code skyzer_beyond.command.skz.market}). */
public final class MarketCommands {

    private static final int SHOWN_HOURS = 24;

    private MarketCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d, CommandBuildContext ctx) {
        d.register(SkzRoot.literal().then(Commands.literal("market").requires(Perms.command("skz.market", false))
                .then(Commands.argument("item", ItemArgument.item(ctx)).executes(MarketCommands::show))));
    }

    private static String percent(int bp) {
        return (bp % 100 == 0 ? Integer.toString(bp / 100) : String.format(Locale.ROOT, "%.2f", bp / 100.0)) + " %";
    }

    /** Nom du catalogue dans la langue du demandeur, sinon celui de l'objet. */
    private static Component displayName(CommandSourceStack src, Article a) {
        String name = a.name().resolve(src.getEntity() instanceof ServerPlayer p ? ComptoirHandlers.locale(p) : "en_us");
        return name.isEmpty() ? CatalogJson.stack(a).getHoverName() : Component.literal(name);
    }

    private static int show(CommandContext<CommandSourceStack> c) {
        CommandSourceStack src = c.getSource();
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(ItemArgument.getItem(c, "item").getItem());
        List<Article> articles = ShopService.get(src.getServer()).catalog().articles().stream()
                .filter(a -> (a.sellable() || a.buyable()) && a.item().equals(item)).toList();
        if (articles.isEmpty()) {
            src.sendFailure(Texts.tr("market.command.none", BuiltInRegistries.ITEM.get(item).getDescription()));
            return 0;
        }
        long now = src.getServer().overworld().getGameTime();
        LivingMarket m = LivingMarket.get(src.getServer());
        for (Article a : articles) {
            Component name = displayName(src, a);
            if (a.buyable()) {
                src.sendSuccess(() -> Texts.tr("market.command.buy", name, Money.format(a.buyPrice().getAsLong(), Locale.ENGLISH),
                        percent(m.buyMultiplierBp(a, now)), m.boughtVolume(a, now),
                        Texts.tr("shop.ui.trend." + m.buyTrend(a, now).name().toLowerCase(Locale.ROOT))), false);
            }
            if (!a.sellable()) {
                continue;
            }
            String base = Money.format(ShopService.get(src.getServer()).catalog().buyback(a).sellPrice().getAsLong(),
                    Locale.ENGLISH);
            src.sendSuccess(() -> Texts.tr("market.command.article", name, base, percent(m.multiplierBp(a, now)),
                    percent(m.targetBp(a, now)), m.windowVolume(a, now),
                    Texts.tr("shop.ui.trend." + m.trend(a, now).name().toLowerCase(Locale.ROOT))), false);
            List<LivingMarket.Snapshot> h = m.history(a.id());
            for (LivingMarket.Snapshot s : h.subList(Math.max(0, h.size() - SHOWN_HOURS), h.size())) {
                src.sendSuccess(() -> Texts.tr("market.command.hour", s.hour(), percent(s.multiplierBp()), s.volume()), false);
            }
        }
        return articles.size();
    }
}
