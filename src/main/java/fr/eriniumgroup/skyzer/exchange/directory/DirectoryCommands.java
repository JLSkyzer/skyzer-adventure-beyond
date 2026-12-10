package fr.eriniumgroup.skyzer.exchange.directory;

import com.mojang.brigadier.CommandDispatcher;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** {@code /etals} : l'annuaire des Étals. */
public final class DirectoryCommands {

    private DirectoryCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("etals").requires(Perms.command("etals", true)).executes(c -> {
            DirectoryWebActions.open(c.getSource().getPlayerOrException());
            return 1;
        }));
    }
}
