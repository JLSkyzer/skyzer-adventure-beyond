package fr.eriniumgroup.skyzer.contracts.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** Toast d'un Contrat rempli : son libellé (composant JSON) et son icône. */
public record ContractToastPacket(String labelJson, ItemStack icon) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(labelJson, 16_000);
        buf.writeItem(icon);
    }

    public static ContractToastPacket decode(FriendlyByteBuf buf) {
        return new ContractToastPacket(buf.readUtf(16_000), buf.readItem());
    }
}
