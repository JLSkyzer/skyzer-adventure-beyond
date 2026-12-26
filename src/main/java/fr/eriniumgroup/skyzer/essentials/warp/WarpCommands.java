package fr.eriniumgroup.skyzer.essentials.warp;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** {@code /spawn /setspawn /warp /warps /setwarp /delwarp} et {@code /skz warp reload}. */
public final class WarpCommands {

    private WarpCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("spawn").requires(Perms.command("spawn", true)).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            return TeleportService.start(p, SpawnPoint.get(p.server), "spawn", true) ? 1 : 0;
        }));
        d.register(Commands.literal("setspawn").requires(Perms.command("setspawn", false)).executes(WarpCommands::setSpawn));
        d.register(Commands.literal("warp").requires(Perms.command("warp", true))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, b) -> c.getSource().getEntity() instanceof ServerPlayer p
                                ? SharedSuggestionProvider.suggest(WarpService.get().visibleTo(p).stream().map(Warp::name), b) : b.buildFuture())
                        .executes(WarpCommands::warp)));
        d.register(Commands.literal("warps").requires(Perms.command("warps", true)).executes(c -> {
            WarpScreen.open(c.getSource().getPlayerOrException(), null);
            return 1;
        }));
        d.register(Commands.literal("setwarp").requires(Perms.command("setwarp", false))
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> setWarp(c, "0", true))
                        .then(Commands.argument("cost", StringArgumentType.word())
                                .executes(c -> setWarp(c, StringArgumentType.getString(c, "cost"), true))
                                .then(Commands.argument("public", BoolArgumentType.bool())
                                        .executes(c -> setWarp(c, StringArgumentType.getString(c, "cost"), BoolArgumentType.getBool(c, "public")))))));
        d.register(Commands.literal("delwarp").requires(Perms.command("delwarp", false))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(WarpService.get().all().stream().map(Warp::name), b))
                        .executes(c -> {
                            String n = StringArgumentType.getString(c, "name");
                            if (WarpService.get().remove(n)) {
                                c.getSource().sendSuccess(() -> Texts.tr("essentials.warp.deleted", n), true);
                                return 1;
                            }
                            c.getSource().sendFailure(Texts.tr("essentials.warp.unknown", n));
                            return 0;
                        })));
        d.register(SkzRoot.literal().then(Commands.literal("warp").requires(Perms.command("skz.warp", false))
                .then(Commands.literal("reload").executes(c -> {
                    int n = WarpService.get().reload();
                    c.getSource().sendSuccess(() -> Texts.tr("essentials.warp.reloaded", n), true);
                    return n;
                }))));
    }

    private static int setSpawn(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        SpawnPoint.data(p.server).set(TeleportTarget.of(p));
        if (p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            p.serverLevel().setDefaultSpawnPos(p.blockPosition(), p.getYRot());
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.warp.spawn_set"), true);
        return 1;
    }

    private static int warp(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!Guard.realPlayer(p)) {
            return 0;
        }
        String n = StringArgumentType.getString(c, "name");
        WarpService.TravelResult r = WarpService.get().travel(p, n, true);
        switch (r) {
            case UNKNOWN, NO_PERMISSION -> c.getSource().sendFailure(Texts.tr("essentials.warp.unknown", n));
            case NOT_ENOUGH_MONEY -> c.getSource().sendFailure(Texts.tr("essentials.warp.not_enough_money",
                    WarpService.get().get(n).map(w -> Money.format(w.costCents(), java.util.Locale.FRANCE)).orElse("")));
            default -> { }
        }
        return r == WarpService.TravelResult.STARTED ? 1 : 0;
    }

    private static int setWarp(CommandContext<CommandSourceStack> c, String cost, boolean isPublic) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String n = StringArgumentType.getString(c, "name");
        if (!Warp.NAME.matcher(n).matches()) {
            c.getSource().sendFailure(Texts.tr("essentials.warp.bad_name"));
            return 0;
        }
        OptionalLong cents = "0".equals(cost) ? OptionalLong.of(0) : Money.parse(cost);
        if (cents.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.warp.bad_cost"));
            return 0;
        }
        ItemStack hand = p.getMainHandItem();
        ItemStack icon = hand.isEmpty() ? new ItemStack(Items.COMPASS) : new ItemStack(hand.getItem());
        WarpService.get().put(new Warp(n, TeleportTarget.of(p), icon, Optional.empty(), Map.of(), cents.getAsLong(), isPublic));
        c.getSource().sendSuccess(() -> Texts.tr("essentials.warp.set", n), true);
        return 1;
    }
}
