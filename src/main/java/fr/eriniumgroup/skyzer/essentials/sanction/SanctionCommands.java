package fr.eriniumgroup.skyzer.essentials.sanction;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import fr.eriniumgroup.api.RankAPI;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.permission.StaffShield;
import fr.eriniumgroup.skyzer.core.text.Durations;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.IpBanListEntry;
import net.minecraft.server.players.UserBanListEntry;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/** Modération : mute, unmute, warn, sanctions, freeze, kick, ban, tempban, unban. */
public final class SanctionCommands {

    private SanctionCommands() {}

    private static RequiredArgumentBuilder<CommandSourceStack, String> player() {
        return Commands.argument("player", StringArgumentType.word()).suggests((c, b) ->
                SharedSuggestionProvider.suggest(PlayerRecords.get(c.getSource().getServer()).all().stream().map(r -> r.name()), b));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> staff(String name) {
        return Commands.literal(name).requires(Perms.command(name, false));
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(staff("mute").then(player().executes(c -> mute(c, "", "")).then(Commands.argument("text", StringArgumentType.greedyString())
                .executes(c -> mute(c, "", StringArgumentType.getString(c, "text"))))));
        d.register(staff("unmute").then(player().executes(SanctionCommands::unmute)));
        d.register(staff("warn").then(player().then(Commands.argument("reason", StringArgumentType.greedyString()).executes(SanctionCommands::warn))));
        d.register(staff("sanctions").then(player().executes(c -> sanctions(c, 1))
                .then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(c -> sanctions(c, IntegerArgumentType.getInteger(c, "page"))))));
        d.register(staff("freeze").then(player().executes(SanctionCommands::freeze)));
        d.register(staff("kick").then(player().executes(c -> kick(c, "")).then(Commands.argument("reason", StringArgumentType.greedyString())
                .executes(c -> kick(c, StringArgumentType.getString(c, "reason"))))));
        d.register(staff("ban").then(player().executes(c -> ban(c, "")).then(Commands.argument("text", StringArgumentType.greedyString())
                .executes(c -> ban(c, StringArgumentType.getString(c, "text"))))));
        d.register(staff("tempban").then(player().then(Commands.argument("duration", StringArgumentType.word()).executes(c -> tempban(c, ""))
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(c -> tempban(c, StringArgumentType.getString(c, "text")))))));
        d.register(staff("unban").then(player().executes(SanctionCommands::unban)));
    }

    // ----- utilitaires -----

    /** Cible valide : connue, pas soi-même, pas exemptée (sauf console). */
    private static Optional<GameProfile> target(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "player");
        var server = c.getSource().getServer();
        Optional<GameProfile> p = PlayerLookup.resolve(server, name);
        if (p.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.sanction.unknown", name));
            return Optional.empty();
        }
        if (c.getSource().getEntity() instanceof ServerPlayer self) {
            if (self.getUUID().equals(p.get().getId())) {
                c.getSource().sendFailure(Texts.tr("essentials.sanction.self"));
                return Optional.empty();
            }
            // une cible déconnectée garde ses droits : on les lit par identifiant
            if (RankAPI.get(p.get().getId(), EssentialsPermissions.SANCTIONS_EXEMPT) || StaffShield.blocks(c.getSource(), p.get())) {
                c.getSource().sendFailure(Texts.tr("essentials.sanction.exempt"));
                return Optional.empty();
            }
        }
        return p;
    }

    private static String staffName(CommandContext<CommandSourceStack> c) {
        return c.getSource().getTextName();
    }

    private static String reasonOrDefault(String r) {
        return r.isBlank() ? "-" : r.strip();
    }

    /** « 2 h » ou « pour toujours ». */
    private static Component lengthOf(long expires) {
        return expires == 0 ? Texts.tr("essentials.sanction.forever")
                : Texts.tr("essentials.sanction.for_time", Formats.duration(expires - System.currentTimeMillis() + 500));
    }

    private static void notifyStaff(CommandContext<CommandSourceStack> c, Component msg) {
        c.getSource().sendSuccess(() -> msg, true);
    }

    // ----- mute -----

    /** Format : [durée] [motif]. Un premier mot qui commence par un chiffre est une durée : illisible, rien n'est fait. */
    private static int mute(CommandContext<CommandSourceStack> c, String unused, String rest) {
        Optional<GameProfile> t = target(c);
        if (t.isEmpty()) {
            return 0;
        }
        String[] parts = rest.strip().split(" ", 2);
        long expires = 0;
        String reason = rest;
        if (!rest.isBlank()) {
            OptionalLong ms = Durations.parse(parts[0]);
            if (ms.isPresent()) {
                expires = System.currentTimeMillis() + ms.getAsLong();
                reason = parts.length > 1 ? parts[1] : "";
            } else if (Character.isDigit(parts[0].charAt(0))) {
                c.getSource().sendFailure(Texts.tr("essentials.sanction.bad_duration"));
                return 0;
            }
        }
        Component length = lengthOf(expires);
        var svc = SanctionService.get(c.getSource().getServer());
        svc.deactivate(t.get().getId(), SanctionType.MUTE);
        svc.add(SanctionType.MUTE, t.get().getId(), t.get().getName(), staffName(c), reasonOrDefault(reason), expires, null);
        ServerPlayer online = c.getSource().getServer().getPlayerList().getPlayer(t.get().getId());
        if (online != null) {
            online.sendSystemMessage(Texts.tr("essentials.sanction.you_muted", length, reasonOrDefault(reason)));
        }
        notifyStaff(c, Texts.tr("essentials.sanction.muted_done", t.get().getName(), length));
        return 1;
    }

    private static int unmute(CommandContext<CommandSourceStack> c) {
        Optional<GameProfile> t = target(c);
        if (t.isEmpty()) {
            return 0;
        }
        var svc = SanctionService.get(c.getSource().getServer());
        if (svc.deactivate(t.get().getId(), SanctionType.MUTE).isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.sanction.not_muted", t.get().getName()));
            return 0;
        }
        svc.add(SanctionType.UNMUTE, t.get().getId(), t.get().getName(), staffName(c), "-", 0, null);
        notifyStaff(c, Texts.tr("essentials.sanction.unmuted_done", t.get().getName()));
        return 1;
    }

    // ----- warn, sanctions -----

    private static int warn(CommandContext<CommandSourceStack> c) {
        Optional<GameProfile> t = target(c);
        if (t.isEmpty()) {
            return 0;
        }
        String reason = reasonOrDefault(StringArgumentType.getString(c, "reason"));
        var server = c.getSource().getServer();
        SanctionService.get(server).add(SanctionType.WARN, t.get().getId(), t.get().getName(), staffName(c), reason, 0, null);
        ServerPlayer online = server.getPlayerList().getPlayer(t.get().getId());
        if (online != null) {
            online.sendSystemMessage(Texts.tr("essentials.sanction.you_warned", reason));
        } else {
            MailService.get(server).deliver(t.get().getId(), Mail.create(MailKind.SYSTEM, staffName(c), Texts.tr("essentials.sanction.warn_subject"),
                    reason, List.of(), 0));
        }
        notifyStaff(c, Texts.tr("essentials.sanction.warned_done", t.get().getName()));
        return 1;
    }

    private static int sanctions(CommandContext<CommandSourceStack> c, int page) {
        String name = StringArgumentType.getString(c, "player");
        var server = c.getSource().getServer();
        var p = PlayerLookup.resolve(server, name);
        if (p.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.sanction.unknown", name));
            return 0;
        }
        List<Sanction> all = SanctionService.get(server).history(p.get().getId());
        int pages = Math.max(1, (all.size() + 9) / 10);
        int pg = Math.min(page, pages);
        c.getSource().sendSuccess(() -> Texts.tr("essentials.sanction.history", p.get().getName(), pg, pages), false);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        for (Sanction s : all.subList((pg - 1) * 10, Math.min(all.size(), pg * 10))) {
            String line = fmt.format(new Date(s.createdAt())) + " " + s.type() + " (" + s.staffName() + ") " + s.reason()
                    + (s.expiresAt() > 0 ? " → " + fmt.format(new Date(s.expiresAt())) : "");
            c.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return all.size();
    }

    // ----- freeze, kick -----

    private static int freeze(CommandContext<CommandSourceStack> c) {
        Optional<GameProfile> t = target(c);
        if (t.isEmpty()) {
            return 0;
        }
        var server = c.getSource().getServer();
        var svc = SanctionService.get(server);
        ServerPlayer online = server.getPlayerList().getPlayer(t.get().getId());
        if (svc.isFrozen(t.get().getId())) {
            svc.unfreeze(t.get().getId());
            svc.add(SanctionType.UNFREEZE, t.get().getId(), t.get().getName(), staffName(c), "-", 0, null);
            if (online != null) {
                online.sendSystemMessage(Texts.tr("essentials.sanction.you_unfrozen"));
            }
            notifyStaff(c, Texts.tr("essentials.sanction.unfrozen_done", t.get().getName()));
            return 1;
        }
        if (online == null) {
            c.getSource().sendFailure(Texts.tr("essentials.sanction.offline"));
            return 0;
        }
        svc.freeze(t.get().getId(), TeleportTarget.of(online));
        FreezeHandler.stop(online);
        svc.add(SanctionType.FREEZE, t.get().getId(), t.get().getName(), staffName(c), "-", 0, null);
        online.sendSystemMessage(Texts.tr("essentials.sanction.you_frozen"));
        notifyStaff(c, Texts.tr("essentials.sanction.frozen_done", t.get().getName()));
        return 1;
    }

    private static int kick(CommandContext<CommandSourceStack> c, String reason) {
        Optional<GameProfile> t = target(c);
        if (t.isEmpty()) {
            return 0;
        }
        var server = c.getSource().getServer();
        ServerPlayer online = server.getPlayerList().getPlayer(t.get().getId());
        if (online == null) {
            c.getSource().sendFailure(Texts.tr("essentials.sanction.offline"));
            return 0;
        }
        String r = reasonOrDefault(reason);
        SanctionService.get(server).add(SanctionType.KICK, t.get().getId(), t.get().getName(), staffName(c), r, 0, null);
        online.connection.disconnect(Texts.tr("essentials.sanction.kicked", r));
        notifyStaff(c, Texts.tr("essentials.sanction.kicked_done", t.get().getName()));
        return 1;
    }

    // ----- ban, tempban, unban -----

    private static int ban(CommandContext<CommandSourceStack> c, String rest) {
        return applyBan(c, 0, rest);
    }

    private static int tempban(CommandContext<CommandSourceStack> c, String rest) {
        OptionalLong ms = Durations.parse(StringArgumentType.getString(c, "duration"));
        if (ms.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.sanction.bad_duration"));
            return 0;
        }
        return applyBan(c, System.currentTimeMillis() + ms.getAsLong(), rest);
    }

    /** {@code rest} : "[ip] [motif]" ; limite connue : un motif commençant par le mot « ip » est pris pour le littéral. */
    private static int applyBan(CommandContext<CommandSourceStack> c, long expires, String rest) {
        Optional<GameProfile> t = target(c);
        if (t.isEmpty()) {
            return 0;
        }
        var server = c.getSource().getServer();
        String[] parts = rest.strip().split(" ", 2);
        boolean ip = EssentialsConfig.BAN_IP_BY_DEFAULT.get();
        String reason = rest;
        if (!rest.isBlank() && parts[0].equalsIgnoreCase("ip")) {
            ip = true;
            reason = parts.length > 1 ? parts[1] : "";
        }
        String r = reasonOrDefault(reason);
        Date until = expires == 0 ? null : new Date(expires);
        String who = staffName(c);
        server.getPlayerList().getBans().add(new UserBanListEntry(t.get(), new Date(), who, until, r));
        String lastIp = null;
        if (ip) {
            lastIp = PlayerRecords.get(server).byId(t.get().getId()).map(x -> x.lastIp()).filter(x -> !x.isEmpty()).orElse(null);
            if (lastIp != null) {
                server.getPlayerList().getIpBans().add(new IpBanListEntry(lastIp, new Date(), who, until, r));
            }
        }
        SanctionService.get(server).add(expires == 0 ? SanctionType.BAN : SanctionType.TEMPBAN, t.get().getId(), t.get().getName(), who, r, expires, lastIp);
        ServerPlayer online = server.getPlayerList().getPlayer(t.get().getId());
        if (online != null) {
            online.connection.disconnect(Texts.tr("essentials.sanction.banned", lengthOf(expires), r));
        }
        notifyStaff(c, Texts.tr("essentials.sanction.banned_done", t.get().getName(), lengthOf(expires)));
        return 1;
    }

    private static int unban(CommandContext<CommandSourceStack> c) {
        Optional<GameProfile> t = target(c);
        if (t.isEmpty()) {
            return 0;
        }
        var server = c.getSource().getServer();
        boolean was = server.getPlayerList().getBans().isBanned(t.get());
        if (was) {
            server.getPlayerList().getBans().remove(t.get());
        }
        var svc = SanctionService.get(server);
        for (Sanction s : svc.deactivate(t.get().getId(), SanctionType.BAN, SanctionType.TEMPBAN)) {
            if (s.ip() != null) {
                server.getPlayerList().getIpBans().remove(s.ip());
            }
            was = true;
        }
        if (!was) {
            c.getSource().sendFailure(Texts.tr("essentials.sanction.not_banned", t.get().getName()));
            return 0;
        }
        svc.add(SanctionType.UNBAN, t.get().getId(), t.get().getName(), staffName(c), "-", 0, null);
        notifyStaff(c, Texts.tr("essentials.sanction.unbanned_done", t.get().getName()));
        return 1;
    }
}
