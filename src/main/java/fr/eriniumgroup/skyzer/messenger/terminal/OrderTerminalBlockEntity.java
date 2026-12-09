package fr.eriniumgroup.skyzer.messenger.terminal;

import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Terminal de commande : le tampon (extraction seule) reçoit ce que les Messagers rapportent. */
public final class OrderTerminalBlockEntity extends AbstractTerminalBlockEntity {

    public OrderTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(MessengerContent.ORDER_TERMINAL_BE.get(), pos, state);
    }

    @Override
    public TerminalKind kind() {
        return TerminalKind.ORDER;
    }

    @Override
    protected boolean acceptsFromPlayer(ItemStack stack) {
        return false;
    }
}
