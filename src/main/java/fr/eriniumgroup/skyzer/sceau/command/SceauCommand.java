package fr.eriniumgroup.skyzer.sceau.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.permission.StaffShield;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.sceau.SceauConfig;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;
import fr.eriniumgroup.skyzer.sceau.crypto.ResetCode;
import fr.eriniumgroup.skyzer.sceau.policy.IpGuard;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** {@code /seal reset|unregister|info <player>} (staff). Aucune commande ne montre d'octets des identifiants. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SceauCommand {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final SuggestionProvider<CommandSourceStack> NAMES = (c, b) ->
            SharedSuggestionProvider.suggest(SceauState.get().accounts().all().stream().map(SceauAccount::name), b);

    private SceauCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("seal").requires(Perms.command("seal", true))
                .then(Commands.literal("password").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (!fr.eriniumgroup.skyzer.sceau.net.SceauNet.beginChange(p)) {
                        c.getSource().sendFailure(Texts.tr("sceau.cmd.inactive"));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("reset").requires(Perms.command("seal.reset", false))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(NAMES).executes(SceauCommand::reset)))
                .then(Commands.literal("unregister").requires(Perms.command("seal.unregister", false))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(NAMES).executes(SceauCommand::unregister)))
                .then(Commands.literal("info").requires(Perms.command("seal.info", false))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(NAMES).executes(SceauCommand::info))));
    }

    private static Optional<SceauAccount> account(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "player");
        Optional<SceauAccount> a = SceauState.get().accounts().byName(name);
        if (a.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("sceau.cmd.unknown", name));
        }
        return a;
    }

    /** Rouvrir un compte, c'est pouvoir le prendre : celui d'un administrateur ne se touche que de la console. */
    private static boolean shielded(CommandContext<CommandSourceStack> c, SceauAccount a) {
        GameProfile p = new GameProfile(a.uuid(), a.name());
        boolean admin = StaffShield.admin(c.getSource().getServer(), p);
        if (admin ? StaffShield.console(c.getSource()) : !StaffShield.blocks(c.getSource(), p)) {
            return false;
        }
        c.getSource().sendFailure(Texts.tr(admin ? "sceau.cmd.console_only" : "sceau.cmd.shielded", a.name()));
        return true;
    }

    private static void kick(CommandContext<CommandSourceStack> c, SceauAccount a, String key) {
        ServerPlayer online = c.getSource().getServer().getPlayerList().getPlayerByName(a.name());
        if (online != null) {
            online.connection.disconnect(Texts.tr(key));
        }
    }

    private static int reset(CommandContext<CommandSourceStack> c) {
        Optional<SceauAccount> a = account(c);
        if (a.isEmpty()) {
            return 0;
        }
        if (shielded(c, a.get())) {
            return 0;
        }
        // Les identifiants disparaissent, le pseudo reste verrouillé ; plus de session possible (identifiants absents).
        String code = ResetCode.create();
        SceauState.get().accounts().put(a.get().withoutCredentials(ResetCode.hash(code)));
        SceauState.get().unlock(a.get().name());
        kick(c, a.get(), "sceau.kick.reset");
        // le code n'est montré qu'à l'auteur, jamais aux autres membres du staff
        c.getSource().sendSuccess(() -> Texts.tr("sceau.cmd.reset.code", a.get().name(), Component.literal(code).withStyle(s -> s.withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, code)))), false);
        c.getSource().sendSuccess(() -> Texts.tr("sceau.cmd.reset.done", a.get().name()), true);
        return 1;
    }

    private static int unregister(CommandContext<CommandSourceStack> c) {
        Optional<SceauAccount> a = account(c);
        if (a.isEmpty()) {
            return 0;
        }
        if (shielded(c, a.get())) {
            return 0;
        }
        SceauState.get().accounts().remove(a.get().name());
        kick(c, a.get(), "sceau.kick.unregistered");
        c.getSource().sendSuccess(() -> Texts.tr("sceau.cmd.unregister.done", a.get().name()), true);
        return 1;
    }

    private static String date(long ms) {
        return ms <= 0 ? "-" : DATE.format(Instant.ofEpochMilli(ms));
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        Optional<SceauAccount> o = account(c);
        if (o.isEmpty()) {
            return 0;
        }
        SceauAccount a = o.get();
        SceauState st = SceauState.get();
        IpGuard.Status lock = st.ipGuard().status(a.lastIp());
        long sessionUntil = Math.max(a.lastAuthAt(), a.lastSeenAt()) + SceauConfig.rules().sessionMillis();
        var src = c.getSource();
        src.sendSuccess(() -> Texts.tr("sceau.cmd.info.head", a.name(), a.credentials().isPresent() ? "✔" : "✘"), false);
        src.sendSuccess(() -> Texts.tr("sceau.cmd.info.registered", date(a.registeredAt()), a.registrationIp()), false);
        src.sendSuccess(() -> Texts.tr("sceau.cmd.info.last", date(a.lastAuthAt()), a.lastIp()), false);
        src.sendSuccess(() -> Texts.tr("sceau.cmd.info.session", date(sessionUntil)), false);
        src.sendSuccess(() -> Texts.tr("sceau.cmd.info.ip", st.accounts().countByRegistrationIp(a.registrationIp()),
                lock.locked() ? lock.remainingMillis() / 1000 + " s" : "-"), false);
        return 1;
    }
}
