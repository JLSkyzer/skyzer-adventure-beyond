package fr.eriniumgroup.skyzer.essentials.warp;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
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

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** {@code /spawn /setspawn /warp /warps /setwarp /delwarp} et {@code /skz warp reload|image|description}. */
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
                        .executes(c -> setWarp(c, null, null))
                        .then(Commands.argument("cost", StringArgumentType.word())
                                .executes(c -> setWarp(c, StringArgumentType.getString(c, "cost"), null))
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
                }))
                .then(Commands.literal("image").then(warpName().then(Commands.argument("image", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(Warp.SCENES.stream(), Stream.of("none")), b))
                        .executes(WarpCommands::image))))
                .then(Commands.literal("description").then(warpName().then(Commands.argument("lang", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("fr_fr", "en_us"), b))
                        .executes(c -> describe(c, ""))
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(c -> describe(c, StringArgumentType.getString(c, "text")))))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> warpName() {
        return Commands.argument("name", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(WarpService.get().all().stream().map(Warp::name), b));
    }

    private static int image(CommandContext<CommandSourceStack> c) {
        String i = StringArgumentType.getString(c, "image");
        if (!i.equals("none") && !Warp.validImage(i)) {
            c.getSource().sendFailure(Texts.tr("essentials.warp.bad_image", String.join(", ", Warp.SCENES)));
            return 0;
        }
        return change(c, w -> w.withImage(i.equals("none") ? Optional.empty() : Optional.of(i)));
    }

    private static int describe(CommandContext<CommandSourceStack> c, String text) {
        String lang = StringArgumentType.getString(c, "lang");
        if (!lang.matches("[a-z]{2,3}_[a-z]{2,3}") || text.length() > 200) {
            c.getSource().sendFailure(Texts.tr("essentials.warp.bad_description"));
            return 0;
        }
        return change(c, w -> w.withDescription(lang, text));
    }

    private static int change(CommandContext<CommandSourceStack> c, UnaryOperator<Warp> how) {
        String n = StringArgumentType.getString(c, "name");
        Optional<Warp> w = WarpService.get().get(n);
        if (w.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.warp.unknown", n));
            return 0;
        }
        WarpService.get().put(how.apply(w.get()));
        c.getSource().sendSuccess(() -> Texts.tr("essentials.warp.set", n), true);
        return 1;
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

    /** Refaire un warp le déplace : ce qui n'est pas redit (coût, accès, image, description) reste. */
    private static int setWarp(CommandContext<CommandSourceStack> c, @Nullable String cost, @Nullable Boolean isPublic) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String n = StringArgumentType.getString(c, "name");
        if (!Warp.NAME.matcher(n).matches()) {
            c.getSource().sendFailure(Texts.tr("essentials.warp.bad_name"));
            return 0;
        }
        Optional<Warp> old = WarpService.get().get(n);
        OptionalLong cents = cost == null ? OptionalLong.of(old.map(Warp::costCents).orElse(0L)) : "0".equals(cost) ? OptionalLong.of(0) : Money.parse(cost);
        if (cents.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.warp.bad_cost"));
            return 0;
        }
        ItemStack hand = p.getMainHandItem();
        ItemStack icon = hand.isEmpty() ? old.map(Warp::icon).orElseGet(() -> new ItemStack(Items.COMPASS)) : new ItemStack(hand.getItem());
        WarpService.get().put(new Warp(n, TeleportTarget.of(p), icon, old.flatMap(Warp::image), old.map(Warp::description).orElse(Map.of()), cents.getAsLong(),
                isPublic != null ? isPublic : old.map(Warp::isPublic).orElse(true)));
        c.getSource().sendSuccess(() -> Texts.tr("essentials.warp.set", n), true);
        return 1;
    }
}
