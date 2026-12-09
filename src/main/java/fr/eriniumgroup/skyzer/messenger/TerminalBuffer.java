package fr.eriniumgroup.skyzer.messenger;

import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Tampon d'un terminal posé dans un chunk chargé : le service y dépose les livraisons en attente. */
public interface TerminalBuffer {

    UUID terminalId();

    /** Insère la pile et renvoie ce qui n'a pas pu entrer (vide si tout est entré). */
    ItemStack insertDelivery(ItemStack stack);
}
