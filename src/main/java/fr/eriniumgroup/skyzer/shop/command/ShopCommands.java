package fr.eriniumgroup.skyzer.shop.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.LoadReport;
import fr.eriniumgroup.skyzer.shop.web.ShopEditorHandlers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.OptionalLong;

/** {@code /skz shop reload | stock <article> <n|unlimited> | edit} (nœud {@code skyzer_beyond.command.skz.shop}). */
public final class ShopCommands {

    private ShopCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("shop").requires(Perms.command("skz.shop", false))
                .then(Commands.literal("reload").executes(ShopCommands::reload))
                .then(Commands.literal("edit").executes(ShopCommands::edit))
                .then(Commands.literal("stock")
                        .then(Commands.argument("article", StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        ShopService.get(c.getSource().getServer()).catalog().articles().stream()
                                                .map(a -> a.id()).toList(), b))
                                .then(Commands.literal("unlimited").executes(c -> stock(c, OptionalLong.empty())))
                                .then(Commands.argument("n", IntegerArgumentType.integer(0, 1_000_000_000))
                                        .executes(c -> stock(c, OptionalLong.of(IntegerArgumentType.getInteger(c, "n")))))))));
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        ShopService s = ShopService.get(c.getSource().getServer());
        LoadReport r = s.reload();
        ShopEditorHandlers.notifyCatalogChanged(c.getSource().getServer());
        c.getSource().sendSuccess(() -> Texts.tr("shop.command.reloaded", r.catalog().articles().size(), r.warnings().size()), true);
        return r.catalog().articles().size();
    }

    private static int stock(CommandContext<CommandSourceStack> c, OptionalLong remaining) {
        ShopService s = ShopService.get(c.getSource().getServer());
        String id = StringArgumentType.getString(c, "article");
        if (s.catalog().article(id).isEmpty()) {
            c.getSource().sendFailure(Texts.tr("shop.error.unknown"));
            return 0;
        }
        s.setStock(id, remaining);
        ShopEditorHandlers.notifyCatalogChanged(c.getSource().getServer());
        c.getSource().sendSuccess(() -> remaining.isPresent()
                ? Texts.tr("shop.command.stock_set", id, remaining.getAsLong()) : Texts.tr("shop.command.stock_unlimited", id), true);
        return 1;
    }

    private static int edit(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!ShopEditorHandlers.open(p, null)) {
            c.getSource().sendFailure(Texts.tr("shop.comptoir.manage_denied"));
            return 0;
        }
        return 1;
    }
}
