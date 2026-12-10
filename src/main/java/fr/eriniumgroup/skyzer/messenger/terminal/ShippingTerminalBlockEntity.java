package fr.eriniumgroup.skyzer.messenger.terminal;

import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.shop.Buyback;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.ShipResult;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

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

    /** Vide le tampon vers un voyage ; en cas de refus (frais, file pleine), tout est remis dans le tampon. */
    public ShipResult shipBuffer() {
        if (!(level instanceof ServerLevel sl) || owner() == null) {
            return new ShipResult(false, "", 0, Component.translatable("skyzer_beyond.messenger.error.disabled"));
        }
        List<ItemStack> taken = new ArrayList<>();
        for (int i = 0; i < buffer().getSlots(); i++) {
            ItemStack st = buffer().getStackInSlot(i);
            if (!st.isEmpty()) {
                taken.add(st.copy());
                buffer().setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        ShipResult r = MessengerService.get(sl.getServer()).ship(terminalId(), owner(), taken);
        if (!r.ok()) {
            taken.forEach(this::insertDelivery);
        }
        return r;
    }

    @Override
    protected boolean acceptsFromPlayer(ItemStack stack) {
        if (!(level instanceof ServerLevel sl)) {
            return true; // côté client : le serveur décide
        }
        return ShopService.get(sl.getServer()).buybackArticle(stack).filter(a -> Buyback.accepts(a, stack)).isPresent();
    }
}
