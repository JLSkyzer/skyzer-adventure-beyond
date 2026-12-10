package fr.eriniumgroup.skyzer.messenger.terminal;

import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.SlotItemHandler;

/**
 * Case d'un tampon de terminal. Un maj-clic qui fusionne ou retire une partie d'une pile la modifie en place puis
 * n'appelle que {@code setChanged}, que {@link SlotItemHandler} ne répercute pas : sans cela l'entité n'est pas marquée
 * modifiée, et le redémarrage perd ou duplique des objets.
 */
public final class HandlerSlot extends SlotItemHandler {

    public HandlerSlot(IItemHandler handler, int index, int x, int y) {
        super(handler, index, x, y);
    }

    @Override
    public void setChanged() {
        if (getItemHandler() instanceof IItemHandlerModifiable h) {
            h.setStackInSlot(getSlotIndex(), h.getStackInSlot(getSlotIndex())); // déclenche onContentsChanged
        }
    }
}
