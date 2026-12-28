package fr.eriniumgroup.skyzer.messenger.terminal;

import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.shop.SaleResult;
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
import java.util.UUID;

/**
 * Terminal d'expédition : le joueur y dépose ce que le Comptoir lui rachète ({@link ShopService#buybackFor}) ; les
 * Messagers y rapportent ce que le Comptoir a refusé.
 */
public final class ShippingTerminalBlockEntity extends AbstractTerminalBlockEntity {

    public ShippingTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(MessengerContent.SHIPPING_TERMINAL_BE.get(), pos, state);
    }

    @Override
    public TerminalKind kind() {
        return TerminalKind.SHIPPING;
    }

    public ShipResult shipBuffer() {
        return shipBuffer(owner());
    }

    /**
     * Vide le tampon vers un voyage ; en cas de refus (frais, file pleine), tout est remis dans le tampon.
     *
     * @param seller paie le port et reçoit l'argent
     */
    public ShipResult shipBuffer(UUID seller) {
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
        SaleResult sale = ShopService.get(sl.getServer()).estimate(seller, taken, sl.getServer().overworld().getGameTime());
        if (sale.sold().isEmpty() && sale.limited()) {
            taken.forEach(this::insertDelivery);
            return new ShipResult(false, "", 0, Component.translatable("skyzer_beyond.shop.error.sell_limit"));
        }
        ShipResult r = MessengerService.get(sl.getServer()).ship(terminalId(), seller, taken);
        if (r.ok()) {
            MessengerService.get(sl.getServer()).moved(this, taken, -1);
        } else {
            taken.forEach(this::insertDelivery);
        }
        return r;
    }

    @Override
    protected boolean acceptsFromPlayer(ItemStack stack) {
        if (!(level instanceof ServerLevel sl)) {
            return true; // côté client : le serveur décide
        }
        return ShopService.get(sl.getServer()).buybackFor(owner(), stack).isPresent();
    }
}
