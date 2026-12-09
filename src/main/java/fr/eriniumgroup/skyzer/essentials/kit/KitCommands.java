package fr.eriniumgroup.skyzer.essentials.kit;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Durations;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.ItemReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** {@code /kit /kits} et {@code /skz kit save|delete|reload}. */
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
                        .executes(c -> save(c, "0"))
                        .then(Commands.argument("delai", StringArgumentType.word()).executes(c -> save(c, StringArgumentType.getString(c, "delai"))))))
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
            case COOLDOWN -> c.getSource().sendFailure(Texts.tr("essentials.kit.cooldown", id));
            default -> c.getSource().sendFailure(Texts.tr("essentials.kit.unknown", id));
        }
        return r == KitService.ClaimResult.OK ? 1 : 0;
    }

    /** Délai : 0 aucun, "once" une fois, sinon durée (1h, 1d12h…). */
    private static int save(CommandContext<CommandSourceStack> c, String delay) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "id");
        if (!Kit.ID.matcher(id).matches()) {
            c.getSource().sendFailure(Texts.tr("essentials.kit.bad_id"));
            return 0;
        }
        long cooldown;
        if (delay.equals("0")) {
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
        Optional<Kit> old = KitService.kit(id);
        ItemStack icon = new ItemStack(p.getInventory().items.stream().filter(s -> !s.isEmpty()).findFirst().get().getItem());
        Kit k = new Kit(id, old.map(Kit::name).orElse(Map.of("fr_fr", id, "en_us", id)), icon, rewards, cooldown,
                old.map(Kit::defaultAllowed).orElse(true), old.map(Kit::starter).orElse(false), old.map(Kit::order).orElse(100));
        try {
            KitService.put(k);
        } catch (IOException e) {
            c.getSource().sendFailure(Texts.tr("essentials.kit.io"));
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.kit.saved", id, rewards.size()), true);
        return 1;
    }
}
