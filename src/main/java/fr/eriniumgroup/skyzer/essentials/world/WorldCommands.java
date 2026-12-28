package fr.eriniumgroup.skyzer.essentials.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.permission.StaffShield;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.nick.NickFormat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;

/** {@code /broadcast} et {@code /sudo} (commandes seulement : pas de chat forcé, le chat signé ne se fabrique pas). */
public final class WorldCommands {

    private static final int STARS = 0xA855F7;

    private WorldCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("broadcast").requires(Perms.command("broadcast", false))
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(c -> {
                    String raw = StringArgumentType.getString(c, "message");
                    var parsed = parseFree(raw);
                    MutableComponent msg = Texts.tr("essentials.broadcast.prefix").withStyle(s -> s.withColor(TextColor.fromRgb(STARS)).withBold(true))
                            .append(Component.literal(" ")).append(parsed);
                    var server = c.getSource().getServer();
                    server.getPlayerList().broadcastSystemMessage(msg, false);
                    MinecraftForge.EVENT_BUS.post(new BroadcastEvent(msg, c.getSource().getTextName(), server.overworld().getGameTime()));
                    return 1;
                })));
        d.register(Commands.literal("sudo").requires(Perms.command("sudo", false))
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("command", StringArgumentType.greedyString()).executes(c -> {
                            ServerPlayer t = EntityArgument.getPlayer(c, "player");
                            CommandSourceStack src = c.getSource();
                            boolean self = src.getEntity() == t;
                            if (!self && (Perms.get(t, EssentialsPermissions.SUDO_EXEMPT) || StaffShield.blocks(src, t.getGameProfile()))) {
                                c.getSource().sendFailure(Texts.tr("essentials.broadcast.sudo_exempt"));
                                return 0;
                            }
                            String cmd = StringArgumentType.getString(c, "command");
                            if (!src.hasPermission(4) && beyond(src, t.createCommandSourceStack(), cmd)) {
                                src.sendFailure(Texts.tr("essentials.broadcast.sudo_beyond"));
                                return 0;
                            }
                            c.getSource().getServer().getCommands().performPrefixedCommand(t.createCommandSourceStack(), cmd);
                            c.getSource().sendSuccess(() -> Texts.tr("essentials.broadcast.sudo_done", t.getGameProfile().getName(), cmd), true);
                            return 1;
                        }))));
    }

    /** Vrai si la cible a droit à cette commande et pas l'auteur : passer par elle serait prendre ses droits. */
    private static boolean beyond(CommandSourceStack author, CommandSourceStack target, String command) {
        String line = command.startsWith("/") ? command.substring(1) : command;
        CommandDispatcher<CommandSourceStack> d = author.getServer().getCommands().getDispatcher();
        return accepts(d, line, target) && !accepts(d, line, author);
    }

    private static boolean accepts(CommandDispatcher<CommandSourceStack> d, String line, CommandSourceStack src) {
        var parsed = d.parse(line, src);
        return !parsed.getReader().canRead() && parsed.getExceptions().isEmpty();
    }

    /** Texte libre du staff avec codes &couleur et &style (tous permis) ; sans règle de caractères d'un pseudo. */
    private static Component parseFree(String raw) {
        MutableComponent out = Component.empty();
        net.minecraft.network.chat.Style style = net.minecraft.network.chat.Style.EMPTY;
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '&' && i + 1 < raw.length()) {
                var f = net.minecraft.ChatFormatting.getByCode(Character.toLowerCase(raw.charAt(i + 1)));
                if (f != null) {
                    if (run.length() > 0) {
                        out.append(Component.literal(run.toString()).withStyle(style));
                        run.setLength(0);
                    }
                    style = f == net.minecraft.ChatFormatting.RESET ? net.minecraft.network.chat.Style.EMPTY : style.applyFormat(f);
                    i++;
                    continue;
                }
            }
            run.append(ch);
        }
        if (run.length() > 0) {
            out.append(Component.literal(run.toString()).withStyle(style));
        }
        return out;
    }

    @SuppressWarnings("unused")
    private static void unused(NickFormat n) {}
}
