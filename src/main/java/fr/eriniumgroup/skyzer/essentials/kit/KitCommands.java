package fr.eriniumgroup.skyzer.essentials.kit;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Durations;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.ItemReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** {@code /kit /kits} et {@code /skz kit save|delete|public|reload}. */
public final class KitCommands {

    private KitCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("kit").requires(Perms.command("kit", true))
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> c.getSource().getEntity() instanceof ServerPlayer p
                                ? SharedSuggestionProvider.suggest(KitService.get(p.server).allowedFor(p).stream().map(Kit::id), b) : b.buildFuture())
                        .executes(KitCommands::claim)));
        d.register(Commands.literal("kits").requires(Perms.command("kits", true)).executes(c -> {
            KitScreens.open(c.getSource().getPlayerOrException(), null);
            return 1;
        }));
        d.register(SkzRoot.literal().then(Commands.literal("kit").requires(Perms.command("skz.kit", false))
                .then(Commands.literal("save").then(Commands.argument("id", StringArgumentType.word())
                        .executes(c -> save(c, null))
                        .then(Commands.argument("delay", StringArgumentType.word()).executes(c -> save(c, StringArgumentType.getString(c, "delay"))))))
                .then(Commands.literal("delete").then(Commands.argument("id", StringArgumentType.word()).executes(c -> {
                    try {
                        boolean ok = KitService.delete(StringArgumentType.getString(c, "id"));
                        c.getSource().sendSuccess(() -> Texts.tr(ok ? "essentials.kit.deleted" : "essentials.kit.unknown", StringArgumentType.getString(c, "id")), true);
                        return ok ? 1 : 0;
                    } catch (IOException e) {
                        c.getSource().sendFailure(Texts.tr("essentials.kit.io"));
                        return 0;
                    }
                })))
                .then(Commands.literal("public").then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(KitService.all().stream().map(Kit::id), b))
                        .then(Commands.argument("public", BoolArgumentType.bool()).executes(KitCommands::setPublic))))
                .then(Commands.literal("reload").executes(c -> {
                    int n = KitService.reload();
                    c.getSource().sendSuccess(() -> Texts.tr("essentials.kit.reloaded", n), true);
                    return n;
                }))));
    }

    private static int claim(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "id");
        KitService.ClaimResult r = KitService.get(p.server).claim(p, id);
        switch (r) {
            case OK -> c.getSource().sendSuccess(() -> Texts.tr("essentials.kit.claimed", id), false);
            case COOLDOWN -> {
                c.getSource().sendFailure(waiting(p, id));
            }
            default -> c.getSource().sendFailure(Texts.tr("essentials.kit.unknown", id));
        }
        return r == KitService.ClaimResult.OK ? 1 : 0;
    }

    /** Pourquoi ce kit ne se reprend pas maintenant. */
    static Component waiting(ServerPlayer p, String id) {
        Kit k = KitService.kit(id).orElseThrow();
        return k.cooldownSeconds() < 0 ? Texts.tr("essentials.kit.once", id)
                : Texts.tr("essentials.kit.cooldown", id, Formats.duration(KitService.get(p.server).remainingMillis(p.getUUID(), k)));
    }

    /** Délai : 0 aucun, "once" une fois, sinon durée (1h, 1d12h…). Absent : celui du kit déjà réglé. Un nouveau kit est privé. */
    private static int save(CommandContext<CommandSourceStack> c, @Nullable String delay) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "id");
        if (!Kit.ID.matcher(id).matches()) {
            c.getSource().sendFailure(Texts.tr("essentials.kit.bad_id"));
            return 0;
        }
        Optional<Kit> old = KitService.kit(id);
        long cooldown;
        if (delay == null) {
            cooldown = old.map(Kit::cooldownSeconds).orElse(0L);
        } else if (delay.equals("0")) {
            cooldown = 0;
        } else if (delay.equalsIgnoreCase("once")) {
            cooldown = -1;
        } else {
            var ms = Durations.parse(delay);
            if (ms.isEmpty()) {
                c.getSource().sendFailure(Texts.tr("essentials.kit.bad_delay"));
                return 0;
            }
            cooldown = ms.getAsLong() / 1000;
        }
        List<Reward> rewards = new ArrayList<>();
        for (ItemStack s : p.getInventory().items) {
            if (!s.isEmpty()) {
                var key = ForgeRegistries.ITEMS.getKey(s.getItem());
                rewards.add(new ItemReward(key, s.getCount(), Optional.ofNullable(s.getTag()).map(Object::toString)));
            }
        }
        if (rewards.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.kit.empty"));
            return 0;
        }
        ItemStack icon = new ItemStack(p.getInventory().items.stream().filter(s -> !s.isEmpty()).findFirst().get().getItem());
        Kit k = new Kit(id, old.map(Kit::name).orElse(Map.of("fr_fr", id, "en_us", id)), icon, rewards, cooldown,
                old.map(Kit::defaultAllowed).orElse(false), old.map(Kit::starter).orElse(false), old.map(Kit::order).orElse(100));
        try {
            KitService.put(k);
        } catch (IOException e) {
            c.getSource().sendFailure(Texts.tr("essentials.kit.io"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.kit.saved", id, rewards.size()), true);
        if (!k.defaultAllowed()) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.kit.is_private", id), false);
        }
        return 1;
    }

    private static int setPublic(CommandContext<CommandSourceStack> c) {
        String id = StringArgumentType.getString(c, "id");
        boolean open = BoolArgumentType.getBool(c, "public");
        Optional<Kit> old = KitService.kit(id);
        if (old.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.kit.unknown", id));
            return 0;
        }
        Kit k = old.get();
        try {
            KitService.put(new Kit(k.id(), k.name(), k.icon(), k.rewards(), k.cooldownSeconds(), open, k.starter(), k.order()));
        } catch (IOException e) {
            c.getSource().sendFailure(Texts.tr("essentials.kit.io"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr(open ? "essentials.kit.now_public" : "essentials.kit.now_private", id), true);
        return 1;
    }
}
