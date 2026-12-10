package fr.eriniumgroup.skyzer.exchange.order;

import com.mojang.brigadier.CommandDispatcher;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** {@code /ordres} : les ordres d'achat. */
public final class OrderCommands {

    private OrderCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("ordres").requires(Perms.command("ordres", true)).executes(c -> {
            OrderWebActions.open(c.getSource().getPlayerOrException());
            return 1;
        }));
    }
}
