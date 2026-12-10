package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Vue en lecture seule des pièces jointes du courrier choisi : des copies relues à chaque accès. Aucune écriture ne
 * passe par elle ; le retrait se fait dans {@link MailMenu#clicked}.
 */
final class MailViewContainer implements Container {

    static final int SIZE = 27;

    private final MinecraftServer server;
    private final UUID owner;
    private final Supplier<UUID> selected;
    private final Supplier<Integer> page;

    MailViewContainer(MinecraftServer server, UUID owner, Supplier<UUID> selected, Supplier<Integer> page) {
        this.server = server;
        this.owner = owner;
        this.selected = selected;
        this.page = page;
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < SIZE; i++) {
            if (!getItem(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        UUID id = selected.get();
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Mail m = MailService.get(server).get(owner, id).orElse(null);
        int index = page.get() * SIZE + slot;
        return m == null || index >= m.items().size() ? ItemStack.EMPTY : m.items().get(index).copy();
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {}

    @Override
    public void setChanged() {}

    @Override
    public boolean stillValid(Player p) {
        return true;
    }

    @Override
    public void clearContent() {}
}
