package fr.eriniumgroup.skyzer.market;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;

/** {@code /skz market <objet>} : prix de rachat courant et historique (nœud {@code skyzer_beyond.command.skz.market}). */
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

    private static int show(CommandContext<CommandSourceStack> c) {
        CommandSourceStack src = c.getSource();
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(ItemArgument.getItem(c, "item").getItem());
        List<Article> articles = ShopService.get(src.getServer()).catalog().articles().stream()
                .filter(a -> a.sellable() && a.item().equals(item)).toList();
        if (articles.isEmpty()) {
            src.sendFailure(Texts.tr("market.command.none", item.toString()));
            return 0;
        }
        long now = src.getServer().overworld().getGameTime();
        LivingMarket m = LivingMarket.get(src.getServer());
        for (Article a : articles) {
            String base = Money.format(a.sellPrice().getAsLong(), Locale.ENGLISH);
            src.sendSuccess(() -> Texts.tr("market.command.article", a.id(), base, percent(m.multiplierBp(a, now)),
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
