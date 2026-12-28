package fr.eriniumgroup.skyzer.economy.borne;

import fr.eriniumgroup.skyzer.economy.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Case de dépôt : côté serveur, tout Éclat posé est crédité et la case reste vide. Côté client, simple conteneur. */
public final class DepositContainer extends SimpleContainer {

    @Nullable private final ServerPlayer player;
    private final String ref;

    public DepositContainer(@Nullable ServerPlayer player, String ref) {
        super(1);
        this.player = player;
        this.ref = ref;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack s) {
        if (!Currency.isCurrency(s) || !EconomyConfig.enabled()) {
            return false;
        }
        if (player == null) {
            return true;
        }
        return EconomyService.get(player.server).balance(player.getUUID()) <= Money.MAX_CENTS - Currency.valueOf(s);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (player == null || stack.isEmpty() || !Currency.isCurrency(stack)) {
            super.setItem(slot, stack);
            return;
        }
        TxResult r = EconomyService.get(player.server).credit(player.getUUID(), Currency.valueOf(stack), TxType.DEPOSIT, ref);
        if (r.ok()) {
            EconomyService.get(player.server).handled(player, Currency.valueOf(stack));
            super.setItem(slot, ItemStack.EMPTY);
        } else {
            super.setItem(slot, stack); // refusé : la pile reste à la vue, le joueur la reprend
        }
    }
}
