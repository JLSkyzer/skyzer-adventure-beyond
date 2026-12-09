package fr.eriniumgroup.skyzer.messenger.terminal;

import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.shop.Buyback;
import fr.eriniumgroup.skyzer.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Terminal d'expédition : le joueur y dépose ce que le Comptoir rachète ({@link ShopService#buybackArticle} puis
 * {@link Buyback#accepts}) ; les Messagers y rapportent ce que le Comptoir a refusé.
 */
public final class ShippingTerminalBlockEntity extends AbstractTerminalBlockEntity {

    public ShippingTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(MessengerContent.SHIPPING_TERMINAL_BE.get(), pos, state);
    }

    @Override
    public TerminalKind kind() {
        return TerminalKind.SHIPPING;
    }

    @Override
    protected boolean acceptsFromPlayer(ItemStack stack) {
        if (!(level instanceof ServerLevel sl)) {
            return true; // côté client : le serveur décide
        }
        return ShopService.get(sl.getServer()).buybackArticle(stack).filter(a -> Buyback.accepts(a, stack)).isPresent();
    }
}
