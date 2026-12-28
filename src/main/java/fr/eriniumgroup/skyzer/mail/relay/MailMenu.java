package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Menu hybride du Relais postal : pièces jointes en lecture (0-26), puis l'inventaire du joueur (27-62). */
public final class MailMenu extends AbstractContainerMenu implements HybridMenu {

    public static final String SCREEN = "mail";

    private static final int VIEW = MailViewContainer.SIZE;

    @Nullable
    private final UUID owner;
    @Nullable
    private UUID selected;
    private int itemsPage;
    private int listPage;
    @Nullable
    private String message;

    /** Côté client : cases fictives. */
    public MailMenu(int id, Inventory inv) {
        this(id, inv, null);
    }

    MailMenu(int id, Inventory inv, @Nullable ServerPlayer player) {
        super(PostalContent.MAIL_MENU.get(), id);
        this.owner = player == null ? null : player.getUUID();
        Container view = player == null ? new SimpleContainer(VIEW)
                : new MailViewContainer(player.server, player.getUUID(), () -> selected, () -> itemsPage);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(view, r * 9 + c, 8 + c * 18, 18 + r * 18) {
                    @Override
                    public boolean mayPlace(ItemStack s) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player p) {
                        return false;
                    }
                });
            }
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 84 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 142));
        }
    }

    @Nullable
    public UUID selected() {
        return selected;
    }

    void select(@Nullable UUID mail) {
        selected = mail;
        itemsPage = 0;
        message = null;
    }

    public int itemsPage() {
        return itemsPage;
    }

    void itemsPage(int page) {
        itemsPage = Math.max(0, page);
    }

    public int listPage() {
        return listPage;
    }

    void listPage(int page) {
        listPage = Math.max(0, page);
    }

    @Nullable
    String message() {
        return message;
    }

    void message(@Nullable String m) {
        message = m;
    }

    /** Les cases de la vue ne suivent aucune règle du jeu : seul un clic simple ou majuscule en retire la pile. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot >= 0 && slot < VIEW && type != ClickType.QUICK_CRAFT) {
            if (player instanceof ServerPlayer sp && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE)) {
                take(sp, slot);
            }
            return;
        }
        super.clicked(slot, button, type, player);
    }

    private void take(ServerPlayer p, int slot) {
        if (selected == null || !p.getUUID().equals(owner) || !stillValid(p)) {
            return;
        }
        MailService mail = MailService.get(p.server);
        int index = itemsPage * VIEW + slot;
        ItemStack seen = slots.get(slot).getItem();
        if (seen.isEmpty()) {
            return;
        }
        int room = ExchangeDelivery.roomFor(p.getInventory(), seen);
        if (room <= 0) {
            message = "inventory_full";
            MailWebActions.push(p, this);
            return;
        }
        ItemStack out = MailTaken.take(p, selected, index, Math.min(room, seen.getCount()));
        if (out.isEmpty()) {
            return;
        }
        ExchangeDelivery.give(p, out, MailKind.DELIVERY, Texts.tr("mail.overflow"), "mail:" + selected);
        if (mail.get(p.getUUID(), selected).isEmpty()) {
            select(null);
        }
        message = null;
        broadcastChanges();
        MailWebActions.push(p, this);
    }

    /** Tout l'argent et tous les objets de la boîte, jusqu'à ce que l'inventaire soit plein. */
    void takeAll(ServerPlayer p) {
        MailService mail = MailService.get(p.server);
        String result = "all_taken";
        for (Mail m : mail.inbox(p.getUUID())) {
            if (m.cents() > 0 && "balance_full".equals(MailWebActions.takeCents(p, m.id()))) {
                result = "balance_full";
            }
            int index = 0;
            for (Mail now = m; now != null && index < now.items().size(); now = mail.get(p.getUUID(), m.id()).orElse(null)) {
                ItemStack seen = now.items().get(index);
                int room = Math.min(ExchangeDelivery.roomFor(p.getInventory(), seen), seen.getCount());
                if (room < seen.getCount()) {
                    index++;
                    result = "inventory_full";
                }
                if (room > 0) {
                    ExchangeDelivery.give(p, MailTaken.take(p, m.id(), room < seen.getCount() ? index - 1 : index, room), MailKind.DELIVERY, Texts.tr("mail.overflow"), "mail:" + m.id());
                }
            }
            if (mail.get(p.getUUID(), m.id()).filter(x -> x.items().isEmpty() && x.cents() == 0).isPresent()) {
                mail.markRead(p.getUUID(), m.id());
            }
        }
        if (selected != null && mail.get(p.getUUID(), selected).isEmpty()) {
            select(null);
        }
        message = result;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
        return slot.index >= VIEW && super.canTakeItemForPickAll(carried, slot);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (index < VIEW || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        ItemStack ret = s.copy();
        boolean moved = index < VIEW + 27
                ? moveItemStackTo(s, VIEW + 27, VIEW + 36, false)
                : moveItemStackTo(s, VIEW, VIEW + 27, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (s.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return ret;
    }

    @Override
    public boolean stillValid(Player p) {
        if (!(p instanceof ServerPlayer sp)) {
            return true;
        }
        return Guard.realPlayer(sp) && sp.isAlive() && sp.getUUID().equals(owner);
    }

    @Override
    public String webScreen() {
        return SCREEN;
    }

    @Override
    public List<WebSlotZone> zones() {
        return List.of(
                new WebSlotZone("mail_items", 7, 17, 9, 3),
                new WebSlotZone("inventory", 7, 83, 9, 3),
                new WebSlotZone("hotbar", 7, 141, 9, 1));
    }
}
