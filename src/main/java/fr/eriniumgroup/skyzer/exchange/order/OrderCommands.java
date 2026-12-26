package fr.eriniumgroup.skyzer.exchange.order;

import com.mojang.brigadier.CommandDispatcher;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** {@code /orders} : les ordres d'achat. */
public final class OrderCommands {

    private OrderCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("orders").requires(Perms.command("orders", true)).executes(c -> {
            OrderWebActions.open(c.getSource().getPlayerOrException());
            return 1;
        }));
    }
}
